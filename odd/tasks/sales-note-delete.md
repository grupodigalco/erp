---
id: sales-note-delete
module: sales
title: "Eliminación del albarán de venta en Wingest (RF-7c)"
status: closed
updated: 2026-11-05
rf: RF-7c
---

# Feature: sales-note-delete

## Objective

Eliminar un albarán de venta del ERP externo (Wingest) cuando Datom lo
elimina, identificado por su clave natural `(exercise, number)`. La
eliminación debe revalidar el estado de facturación en el ERP externo
(**409 `already_invoiced`**), rechazar la eliminación de un albarán
inexistente (**404 `not_found`**) y borrar las líneas (`albfacli`) antes que
la cabecera (`albfacca`).

Decisión de arquitectura: **[ADR-036](../../../docs/architecture/adr/ADR-036-eliminacion-albaran-venta-wingest.md)**.

## Problem

- `RF-7c` (`docs/requirements/SPEC.md:346-355`) no está implementado: el
  bridge sólo sabe **sincronizar** albaranes (`POST /api/sales-notes/sync`,
  RF-7).
- El repositorio **no contiene ninguna eliminación** de cabecera ni de
  líneas: el único `delete` de filas es `lineRepository.deleteAll(removed)`
  dentro de la reconciliación de líneas de ADR-029
  (`sales/.../gateway/WingestSalesNoteGateway.java:156`).
- El modelo JPA de Wingest **no tiene cascada**: `SalesNoteEntity`
  (`albfacca`) no declara ninguna colección, y `SalesNoteLineEntity`
  (`albfacli`) apunta a la cabecera con un `@ManyToOne` de sólo lectura
  (`insertable = false, updatable = false`). En SQL Server existe una
  FK real de `albfacli` a `ALBFACCA`, así que el borrado de las líneas debe
  preceder **y** vaciarse antes del borrado de la cabecera.
- El guard de facturación ya existe y está probado: `findNoteStatus` proyecta
  `NUMFAC`/`EJEFAC`/`TOTFAC` y `SalesNoteBillingStatus.invoiced()` es cierto
  **sólo** si `NUMFAC > 0` (ADR-025). La comprobación vive en
  `SyncSalesNoteUseCase` (`sales/.../application/usecase/SyncSalesNoteUseCase.java:44-49`),
  no en el adaptador.

## Why

- Datom necesita propagate su eliminación al ERP externo; sin `RF-7c` el
  albarán queda huérfano en Wingest y conserva sus líneas.
- `RF-7b` (validación previa) es **indicativa**: la especificación exige
  revalidar en `RF-7c` antes de borrar para evitar carreras
  (`docs/requirements/SPEC.md:344`).
- Un albarán facturado no se puede deshacer: borrarlo destruiría el estado
  de la factura. El 409 es la traducción directa del AC2 de `RF-7c`.
- Es la **primera eliminación del bridge**: fija la convención que RF-4c,
  RF-5c y RF-6c deberán seguir (endpoint, guard de facturación, orden de
  borrado en cascada, códigos de error).

## Scope

**Dentro:**

- `sales/`: nuevo caso de uso `DeleteSalesNoteUseCase` en
  `sales/note/application/usecase/`.
- `sales/`: `SalesNoteNotFoundException` (404) y el segundo constructor de
  `SalesNoteAlreadyInvoicedException` (409) para la identidad `(exercise,
  number)`, que no incluye la serie de facturación porque la serie **no** es
  parte de la identidad de la fila.
- `sales/`: método `delete(Exercise, NoteNumber)` en el puerto
  `ErpSalesNoteGateway` e implementación en `WingestSalesNoteGateway`
  (líneas primero, `flush`, después cabecera).
- `sales/`: bean `deleteSalesNoteUseCase` en `SalesNoteConfiguration`.
- `sales/`: `SalesNoteDeleteController` con
  `DELETE /api/sales-notes/{exercise}/{number}` → 204, 400, 401, 404, 409, 422.
- Tests: unitarios de `DeleteSalesNoteUseCase`, slice `@WebMvcTest` del
  controlador, IT de MSSQL del borrado en `WingestSalesNoteGatewayIT`.
- Docs: ADR-036, `AGENTS.md` §7, `README.md` §"Estado", índice
  `odd/README.md`.

**Fuera:**

- No se implementa `RF-7b` (validación previa): el guard de `RF-7c` ya
  revalida en el momento del borrado.
- No se toca el esquema de Wingest ni el de Datom.
- No se replica el patrón `Result<T,E>` de `customer`/`provider`/`catalog`:
  `sales` ya establece su convención propia (excepción → cuerpo
  `{error, message}`), y esta feature la mantiene.
- No se elimina ningún otro documento (RF-4c, RF-5c, RF-6c).
- No se toca el contrato de `shared/`.

## Constraints

- Clean Architecture estricta: `domain` sin Spring ni JPA; la capa
  `application` no referencia `infrastructure` (guard
  `ApplicationLayerDependencyTest`); `app/` no conoce negocio.
- TDD estricto: un test por comportamiento, RED → GREEN → REFACTOR.
- Sin Lombok; DTOs y VOs como `record`; inyección por constructor; código,
  identificadores, comentarios y nombres de test en inglés; sin Javadoc.
- La serie de facturación (`SERFAC`) es un **atributo** de la fila, nunca
  parte de su identidad (ADR-025 / `ErpSalesNoteGateway.java:14-16`).
- El canal de las ventas es `CAN = "B"` (`SalesNoteDefaults.CHANNEL`).
- Swagger obligatorio en todo endpoint (`swagger-contracts`).
- ITs: una base de datos por módulo (`erp_bridge_it_sales`) en el único
  contenedor MSSQL (ADR-019/ADR-020); requiere Docker.
- `JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`
  (Java 25); los goals con `-pl` resuelven los hermanos desde el repositorio
  local, por lo que se usa `-am` (reactor) en lugar de `-pl` aislado.

## Tasks

- [x] **T1 — Regla en el caso de uso** (comportamiento)
  - [x] T1.1 Test RED: albarán existente y no facturado → `gateway.delete(...)` invocado
  - [x] T1.2 Test RED: albarán facturado → `SalesNoteAlreadyInvoicedException` y **cero** borrado
  - [x] T1.3 Test RED: albarán inexistente → `SalesNoteNotFoundException` y **cero** borrado
  - [x] T1.4 `DeleteSalesNoteUseCase` (final, `application/usecase`)
  - [x] T1.5 `SalesNoteNotFoundException extends DomainException`
  - [x] T1.6 `SalesNoteAlreadyInvoicedException`: factoría `(exercise, number)`

- [x] **T2 — Puerto y adaptador Wingest** (persistencia)
  - [x] T2.1 `ErpSalesNoteGateway.delete(Exercise, NoteNumber)`
  - [x] T2.2 `WingestSalesNoteGateway.delete`: líneas → `flush` → cabecera
  - [x] T2.3 Test unitario del gateway con repositorios mockeados

- [x] **T3 — Contrato HTTP** (transporte)
  - [x] T3.1 `SalesNoteDeleteController`: `DELETE /api/sales-notes/{exercise}/{number}` → 204
  - [x] T3.2 409 `already_invoiced` / 404 `not_found` / 400 `validation`
  - [x] T3.3 Anotaciones Swagger (`@Tag`, `@Operation`, `@ApiResponses`)
  - [x] T3.4 Test de contrato (`@WebMvcTest`): 204, 409, 404, 400, 401

- [x] **T4 — IT contra SQL Server** (persistencia real)
  - [x] T4.1 Caso positivo: albarán con líneas → cabecera y líneas ausentes
  - [x] T4.2 Caso negativo: albarán facturado → filas intactas

- [x] **T5 — Cableado y documentación**
  - [x] T5.1 `SalesNoteConfiguration`: bean `deleteSalesNoteUseCase`
  - [x] T5.2 ADR-036
  - [x] T5.3 `AGENTS.md` §7: fila ADR-036
  - [x] T5.4 `README.md` §"Estado"
  - [x] T5.5 `odd/README.md`: fila del índice

- [x] **T6 — Ronda de corrección tras verificación independiente** (2026-11-05)
  - [x] T6.1 Guard de facturación re-leído **dentro** de la transacción de
        borrado (`WingestSalesNoteGateway.delete`): un albarán facturado no se
        borra ni desde la vía del caso de uso ni desde la vía del adaptador
  - [x] T6.2 Test unitario del guard del adaptador (RED de fase de
        comportamiento) + IT contra SQL Server real
  - [x] T6.3 El borrado aísla la nota: la nota hermana conserva su cabecera y
        sus líneas (IT)
  - [x] T6.4 El test unitario del gateway afirma **qué** líneas se borran
        (`ArgumentCaptor`)
  - [x] T6.5 El contrato Swagger declara el 422 y el test de 204 afirma los
        valores que llegan al caso de uso
  - [x] T6.6 ADR-036: fila 422, guard defensivo del adaptador y trazabilidad
        sin sobreafirmar el orden de los guards
  - [x] T6.7 Índice y frontmatter: estado `closed`

- [x] **T7 — Ronda de micro-corrección tras verificación independiente** (2026-11-05)
  - [x] T7.1 Test de contrato del **422**: un `DomainException` no previsto
        (ni 404, ni 409, ni `InvalidExerciseException`, ni
        `InvalidSalesNoteValueException`) responde 422 con `error = validation`
        y su mensaje. Es un test de **cobertura**: el mapeo ya existía en
        `SalesNoteDeleteController`, no hubo RED
  - [x] T7.2 ADR-036 §1.4: nombra los **dos** adaptadores (`update` y
        `delete`) como revalidadores del estado facturado dentro de su propia
        transacción
  - [x] T7.3 ADR-036 §1.5 y §2.7: la revalidación **reduce** la ventana de
        carrera, no la cierra; se declara la ventana residual (una factura
        confirmada entre el `SELECT` del guard y el `DELETE`) y el bloqueo
        explícito queda **fuera del alcance**
  - [x] T7.4 ADR-036 §5: la fila del contrato HTTP incluye el 422 y se añade
        una fila propia para el caso 422

## Acceptance criteria

1. `DELETE /api/sales-notes/{exercise}/{number}` sobre un albarán existente y
   no facturado responde **204** y borra la fila de `albfacca` **y** todas
   sus filas de `albfacli`.
2. Un albarán ya facturado responde **409** con `error = already_invoiced` y
   **no** borra ni la cabecera ni las líneas.
3. Un albarán inexistente responde **404** con `error = not_found` y no
   escribe nada.
4. Un `exercise` o `number` inválido responde **400** con
   `error = validation` y no borra nada.
5. Sin token Bearer la petición responde **401** (ruta autenticada por
   `SecurityConfig`).
6. El borrado de las líneas precede al de la cabecera y ambos se vacían
   dentro de la misma transacción (la FK `albfacli → ALBFACCA` lo exige).
7. La serie de facturación no interviene ni en la búsqueda ni en el borrado.

## Applicable checks

| Check | Alcance | Cuándo |
|---|---|---|
| `./mvnw -pl sales -am test` | Unitarios + slice de `sales` (sin Docker) | T1, T2, T3 |
| `./mvnw -pl sales -am verify` | + IT de MSSQL de `sales` (requiere Docker) | T4 |
| `./mvnw -pl app -am test` | Contexto único de `app` (wiring + guard de arquitectura) | T5 |
| Guard `ApplicationLayerDependencyTest` | `sales` | T1, T5 |

## Progress

Implementación **completa** (2026-11-05). Ruta delegada: **delegated direct**
— un único escritor (`gentle-ai-worker`) para los 15 archivos de código,
tests y documentación; la exploración y el diseño se hicieron en el
orquestador (mapa de `sales/note` + precedents de ADR-029, ADR-025).

Ronda de corrección posterior a una **verificación independiente** (2026-11-05,
T6): el guard de facturación del adaptador ahora se aplica **dentro** de su
propia transacción de borrado, el contrato Swagger declara el 422, el borrado
demuestra que aísla la nota y la trazabilidad del ADR-036 ya no sobreafirma el
orden de los guards.

Ronda de **micro-corrección** posterior a una segunda verificación
independiente (2026-11-05, T7): la rama 422 del controlador —que ya estaba
mapeada— queda cubierta por un test de contrato; el ADR-036 nombra los dos
adaptadores (`update` y `delete`) como revalidadores defensivos, deja de
sobreafirmar que la revalidación cierra la carrera de facturación y declara la
ventana residual; y la trazabilidad del ADR-036 incluye el 422.

### RED observado

El RED fue de **fase de compilación**: los tests se escribieron antes que el
código de producción, de modo que la primera ejecución falló al compilar el
`testCompile` de `erp-bridge-sales` (`cannot find symbol` sobre las cinco
entidades nuevas: `DeleteSalesNoteUseCase`, `SalesNoteNotFoundException`,
`SalesNoteDeleteController`, `ErpSalesNoteGateway.delete(...)` y
`SalesNoteAlreadyInvoicedException.forNoteWithoutSeries(...)`).

Comando y resultado observados:

```
$ ./mvnw -pl sales -am test
[INFO] --- compiler:3.15.0:testCompile (default-testCompile) @ erp-bridge-sales ---
[INFO] Compiling 73 source files with javac [debug parameters release 25] to target/test-classes
[ERROR] COMPILATION ERROR :
[ERROR] .../DeleteSalesNoteUseCaseTest.java:[32,19] cannot find symbol
  symbol:   class DeleteSalesNoteUseCase
[ERROR] .../WingestSalesNoteGatewayIT.java:[5,54] cannot find symbol
  symbol:   class DeleteSalesNoteUseCase
[ERROR] .../SalesNoteDeleteControllerTest.java:[3,54] cannot find symbol
  symbol:   class DeleteSalesNoteUseCase
[ERROR] .../SalesNoteDeleteControllerTest.java:[5,54] cannot find symbol
  symbol:   class SalesNoteNotFoundException
[ERROR] .../SalesNoteDeleteControllerTest.java:[46,5] cannot find symbol
  symbol:   class SalesNoteDeleteController
[ERROR] .../WingestSalesNoteGatewayTest.java:[367,20] cannot find symbol
  symbol:   method delete(com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise,com.digalco.erp.sales.note.domain.valueobjects.NoteNumber)
[INFO] ERP Bridge Sales ................................... FAILURE [  2.144 s]
[INFO] BUILD FAILURE
```

50 símbolos no encontrados; ningún test llegó a ejecutarse, así que **no** hay
línea `Tests run:` en el RED (fallo de compilación, no de aserción).

#### RED de la ronda de corrección (T6)

El RED de T6.1 (guard del adaptador) fue de **fase de comportamiento**: el test
`delete_refuses_an_invoiced_note_and_deletes_nothing` se escribió antes que la
corrección del adaptador y falló porque el borrado **no** lanzaba excepción.

```
$ ./mvnw -pl sales -am test
[ERROR] Failures:
[ERROR]   WingestSalesNoteGatewayTest.delete_refuses_an_invoiced_note_and_deletes_nothing
Expecting code to raise a throwable.
[INFO] Tests run: 664, Failures: 1, Errors: 0, Skipped: 0
[INFO] ERP Bridge Sales ................................... FAILURE [  9.342 s]
[INFO] BUILD FAILURE
```

El RED de T6.3 (aislamiento de la nota) **no** se observó: el IT nuevo
(`deleteRemovesOnlyTheNote`) pasó a la primera porque el borrado ya se
localizaba por la clave natural. Es un test de **cobertura** que fija un
comportamiento que ya se cumplía, no una corrección de código; queda registrado
como tal, sin inventar un RED.

### GREEN observado
```
$ ./mvnw -pl sales -am test
[INFO] ERP Bridge Test Support ... SUCCESS   Tests run: 21,  Failures: 0,  Errors: 0,  Skipped: 0
[INFO] ERP Bridge Shared ....... SUCCESS   Tests run: 898, Failures: 0,  Errors: 0,  Skipped: 0
[INFO] ERP Bridge Customer ..... SUCCESS   Tests run: 547, Failures: 0,  Errors: 0,  Skipped: 0
[INFO] ERP Bridge Catalog ...... SUCCESS   Tests run: 139, Failures: 0,  Errors: 0,  Skipped: 0
[INFO] ERP Bridge Sales ........ SUCCESS   Tests run: 664, Failures: 0,  Errors: 0,  Skipped: 0
[INFO] BUILD SUCCESS
```

Casos nuevos dentro de `sales` (665 casos, 0 fallos tras la ronda T7):

| Clase | Casos |
|---|---|
| `DeleteSalesNoteUseCase` (`ExistingNotInvoiced` 1, `AlreadyInvoiced` 2, `NotFound` 2) | 5 |
| `SalesNoteDeleteController.delete` (`happy path` 1, `error branches` 5, `security` 1) | 7 |
| `SalesNoteAlreadyInvoicedExceptionTest` | 2 |
| `WingestSalesNoteGatewayTest` (`Delete`) | 5 |
| `sales.architecture.ApplicationLayerDependencyTest` | 6 |

```
$ ./mvnw -pl sales -am verify            (Docker disponible: contenedor MSSQL real)
[INFO] ERP Bridge Sales ........ SUCCESS
[INFO] Tests run: 33, Failures: 0, Errors: 0, Skipped: 0      ← ITs de sales
[INFO]   ... in delete (the cascade against SQL Server)  Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

```
$ ./mvnw -pl app -am test
[INFO] ERP Bridge App ........ SUCCESS
[INFO] Tests run: 23, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

#### GREEN de la ronda de micro-corrección (T7)

El único caso nuevo es el test de contrato del **422**
(`SalesNoteDeleteControllerTest.error branches.unexpectedDomainError_returns422`).
**No hubo RED**: el mapeo a 422 ya existía en `SalesNoteDeleteController`, de
modo que el test es de **cobertura** y fija un comportamiento ya correcto
(queda registrado como tal, sin inventar un RED).

Para comprobar que la aserción **muerde** — que no es un adorno — se invirtió
temporalmente el estado esperado en el **fichero de test** (de 422 a 500) y se
observó el fallo real:

```
[ERROR] SalesNoteDeleteControllerTest.unexpectedDomainError_returns422
        Status expected:<500> but was:<422>
[ERROR] Tests run: 7, Failures: 1, Errors: 0, Skipped: 0
```

Números observados tras la ronda T7 (el único cambio de código es el test
nuevo; la producción no se tocó):

```
$ ./mvnw -pl sales -am test
[INFO] ERP Bridge Test Support ... SUCCESS   Tests run: 21,  Failures: 0, Errors: 0,  Skipped: 0
[INFO] ERP Bridge Shared ....... SUCCESS   Tests run: 898, Failures: 0, Errors: 0,  Skipped: 0
[INFO] ERP Bridge Customer ..... SUCCESS   Tests run: 547, Failures: 0, Errors: 0,  Skipped: 0
[INFO] ERP Bridge Catalog ...... SUCCESS   Tests run: 139, Failures: 0, Errors: 0,  Skipped: 0
[INFO] ERP Bridge Sales ........ SUCCESS   Tests run: 665, Failures: 0, Errors: 0,  Skipped: 0
[INFO] BUILD SUCCESS
```

`sales` pasa de **664** a **665** casos: exactamente el test nuevo del 422.

```
$ ./mvnw -pl app -am test
[INFO] ERP Bridge Provider ..... SUCCESS   Tests run: 467, Failures: 0, Errors: 0,  Skipped: 0
[INFO] ERP Bridge Sales ........ SUCCESS   Tests run: 665, Failures: 0, Errors: 0,  Skipped: 0
[INFO] ERP Bridge App .......... SUCCESS   Tests run: 23,  Failures: 0, Errors: 0,  Skipped: 0
[INFO] BUILD SUCCESS
```

`app` sigue en **23** casos, sin cambios.

La capa IT tampoco se vio afectada (no se tocó producción en esta ronda):

```
$ ./mvnw -pl sales -am verify            (Docker disponible: contenedor MSSQL real)
[INFO] ERP Bridge Sales ........ SUCCESS   Tests run: 665, Failures: 0, Errors: 0, Skipped: 0
[INFO] Tests run: 33, Failures: 0, Errors: 0, Skipped: 0      ← ITs de sales
[INFO] BUILD SUCCESS
```


### Notas de implementación

- El módulo `sales` traduce las excepciones de negocio a cuerpos
  `{error, message}`; `customer`/`provider`/`catalog` usan
  `Result<T,E>` + `ResultMapper`. La feature mantiene la convención de
  `sales` (coherencia intra-módulo) y no introduce `Result` en `sales`.
- `SalesNoteAlreadyInvoicedException` conserva su constructor preexistente
  `(exercise, series, number)` —usado por el sync, que conoce la serie que
  viaja en el payload— y añade la **factoría estática**
  `forNoteWithoutSeries(exercise, number)` para el borrado, donde la serie no
  forma parte de la identidad de la fila. Se prefirió una factoría a un segundo
  constructor porque dos constructores de dos `Integer` serían ambiguos para el
  compilador, y el constructor público de tres argumentos debe conservar su
  firma (hay un test que la fija).
- El adaptador reutiliza los *derived queries* existentes
  (`findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalb…`
  y `findByIdCanAndIdEjealbAndIdNumalb`): el borrado **no** requiere
  consultas masivas `@Modifying`, y el orden lo fija el `flush` intermedio.
- El `flush` de las líneas no es decorativo: sin él, Hibernate puede emitir el
  `DELETE` de `albfacca` antes que el de `albfacli` y la FK real
  `albfacli → ALBFACCA` lo rechaza.
- El guard de facturación vive en el caso de uso, **y** el adaptador lo revalida
  dentro de su propia transacción de borrado: `delete` relee el `NUMFAC` de la
  cabecera que acaba de cargar y lanza
  `SalesNoteAlreadyInvoicedException.forNoteWithoutSeries(...)` **antes** de
  tocar línea alguna, si el albarán está facturado. Es el mismo guarda
  defensivo que ya luce `update` en el mismo adaptador. Los dos conviven: el
  del caso de uso produce el 409 del contrato HTTP y el del adaptador impide
  el borrado por la vía que no pasa por él. El IT comprueba el comportamiento
  sobre SQL Server real —un albarán con `NUMFAC > 0` conserva su cabecera y sus
  dos líneas— por las dos vías.
- La revalidación del adaptador **reduce** la ventana de carrera de la
  facturación, pero **no la cierra**: la relectura de `NUMFAC` es un `SELECT`
  sin `@Lock` ni pista de aislamiento (READ COMMITTED por defecto), de modo que
  una factura confirmada entre ese `SELECT` y el `DELETE` todavía puede pasar
  inadvertida. Cerrarla exigiría un bloqueo explícito (`@Lock` o
  `WITH (UPDLOCK)`), que queda **fuera del alcance** de esta feature (ADR-036
  §1.5 y §2.7).
- El borrado es **aislado**: el IT persiste dos albaranes del mismo ejercicio
  (números distintos), borra uno y comprueba que el otro conserva su cabecera
  (`albfacca`) y sus líneas (`albfacli`).
- `Exercise.create` y `NoteNumber.create` se construyen **en la frontera
  HTTP**: sus excepciones (`InvalidExerciseException`,
  `InvalidSalesNoteValueException`) se capturan **antes** del `catch
  (DomainException)` genérico y se traducen a **400 `validation`**; el resto de
  `DomainException` sigue yendo a 422, como en `SalesNoteSyncController`.
- El caso de uso es `final` y no lleva `@Service`: el bean se declara a mano
  en `SalesNoteConfiguration`, que es `@ConditionalOnBean(ErpSalesNoteGateway.class)`.

## Next step

Feature **cerrada** (`status: closed`): implementada y verificada (unitarios,
slice, IT contra SQL Server real y contexto de `app` en verde), con las rondas
de corrección T6 y T7 aplicadas. Queda pendiente sólo la revisión del owner y la
publicación del ADR-036.
