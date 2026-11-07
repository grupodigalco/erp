---
id: purchase-delete-purchase-note
module: purchase
title: "Eliminar el albarán de compra del ERP externo: DELETE /api/purchase-notes/{exercise}/{number}"
status: closed
updated: 2026-11-07
rf: RF-8c
---

# Feature: purchase-delete-purchase-note

## Objective

Cerrar la **RF-8c** del módulo `purchase`: eliminar el albarán de compra del ERP externo mediante
`DELETE /api/purchase-notes/{exercise}/{number}`, con los guards de negocio previos al borrado
(404 antes que 409) y el borrado limpio de líneas y cabecera en una única transacción.

Es la contrapartida en `purchase` de la **RF-7c** de `sales`
([`sales-note-delete`](sales-note-delete.md), ADR-036).

## Problem

El módulo `purchase` tiene el dominio, la capa de aplicación (`SyncPurchaseNoteUseCase` con el
error sellado `PurchaseNoteSyncError`), la infraestructura JPA (`WingestPurchaseNoteGateway`) y el
adaptador primario HTTP (`POST /api/purchase-notes/sync`) cerrados en
[`purchase-sync-usecase-ports`](purchase-sync-usecase-ports.md),
[`purchase-sync-infrastructure-jpa`](purchase-sync-infrastructure-jpa.md) y
[`purchase-sync-http-endpoint`](purchase-sync-http-endpoint.md).

Lo que **no existe** es la eliminación. Hoy el único camino para deshacer un albarán de compra es
un `sync` con el mismo ejercicio y número, que **reescribe** el documento en lugar de borrarlo: las
líneas que el payload ya no lleva se eliminan, pero la cabecera sobrevive con su `IDCOMPRA`, su
`SERFAC` y su estado de facturación. Datom no tiene forma de retirar del ERP Externo un albarán de
compra que ya no debe existir.

Falta, por tanto, la pieza entera: comando de aplicación, error sellado, métodos de existencia y
borrado en el puerto, caso de uso con los guards, adaptador JPA que borra en cascada, endpoint HTTP
y su cobertura de tests.

## Scope

### In

- `purchase/src/main/java/com/digalco/erp/purchase/application/dto/DeletePurchaseNoteCommand.java`
  — comando inmutable con el ejercicio y el número del albarán.
- `purchase/src/main/java/com/digalco/erp/purchase/application/error/PurchaseNoteDeleteError.java`
  — error sellado `NotFound` / `AlreadyInvoiced`.
- `purchase/src/main/java/com/digalco/erp/purchase/application/ports/ErpPurchaseNoteGateway.java`
  — dos métodos nuevos: `boolean exists(PurchaseNoteId id)` y `void delete(PurchaseNoteId id)`.
- `purchase/src/main/java/com/digalco/erp/purchase/application/usecase/DeletePurchaseNoteUseCase.java`
  — caso de uso que devuelve `Result<Void, PurchaseNoteDeleteError>`.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/gateway/WingestPurchaseNoteGateway.java`
  — implementación de `exists` y `delete` sobre `albfaccp` / `albfaclp`.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/repository/PurchaseNoteBillingStatus.java`
  — `isInvoicedNumber(Integer)`: la definición única de la regla de facturación del módulo.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/config/PurchaseNoteDeleteConfiguration.java`
  — publica el bean del caso de uso cuando el adaptador Wingest existe.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http/controller/PurchaseNoteDeleteController.java`
  — `DELETE /api/purchase-notes/{exercise}/{number}` con contrato Swagger.
- `purchase/src/test/java/com/digalco/erp/purchase/application/usecase/DeletePurchaseNoteUseCaseTest.java`
- `purchase/src/test/java/com/digalco/erp/purchase/infrastructure/http/controller/PurchaseNoteDeleteControllerTest.java`
- `purchase/src/test/java/com/digalco/erp/purchase/infrastructure/erp/wingest/gateway/WingestPurchaseNoteGatewayTest.java`
  y `WingestPurchaseNoteGatewaySliceTest.java` — cobertura del borrado y de la detección de
  facturación.
- `odd/README.md` — fila nueva en la sección `purchase`.
- `docs/architecture/adr/ADR-044-eliminacion-albaran-compra-wingest.md` — la decisión de
  arquitectura, espejo de ADR-036 para el módulo `purchase`.

### Out

- **Rehidratación del albarán eliminado**: la respuesta es 204 sin cuerpo.
- **ITs contra SQL Server real**: la cobertura de esta feature es de unitarios y de slice (H2). El
  IT de cascada real sobre la BD de Wingest es un feature propio (la capa `purchase` todavía no
  tiene IT, a diferencia de `sales`).
- **Modificación de `SecurityConfig`**: `/api/purchase-notes/**` ya está autorizado
  (`SecurityConfig` lo declara con `.requestMatchers("/api/purchase-notes/**").authenticated()`, y
  todo lo demás cae en `.anyRequest().denyAll()`), así que el endpoint DELETE queda cubierto por el
  filtro de token real sin tocar la configuración.
- **Los adaptadores de referencia** (`WingestProviderReferenceGateway`,
  `WingestPaymentMethodReferenceGateway`, `WingestProductReferenceGateway`): siguen pendientes y no
  son necesarios para el borrado.
- **Cualquier `commit`**: el owner decide (AGENTS.md §9). El enunciado de la sesión prohíbe
  explícitamente commitar.

## Constraints

- **Java 25** (`JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home` — usar el
  symlink `opt`, nunca `Cellar`).
- **Sin Lombok** (AGENTS.md §3, §10). Records para comandos, errores y DTOs.
- **Sin Javadoc**; sólo comentarios `//` que expliquen un *porqué* no evidente.
- **Inyección por constructor**, sin `@Autowired` en campos.
- **Clean Architecture**: el controller y la configuración viven en `infrastructure/`; la capa
  `application` no importa nada de `infrastructure` (guard `ApplicationLayerDependencyTest`).
- **Swagger obligatorio** (skill `swagger-contracts`): `@Tag`, `@Operation`, `@ApiResponses`.
- **TDD estricto** (skill `tdd-strict`): rojo observado por aserción antes del código de
  producción; un test por comportamiento; el SUT corre de verdad.
- **Wire contract en inglés** (ADR-024, ADR-042): los tokens del contrato son ingleses; el español
  sólo en descripciones Swagger.
- **Normalización del ejercicio** (ADR-037): el VO `Exercise` conserva el valor tal cual (2 o 4
  dígitos) y un único punto de la infraestructura —`PurchaseNoteIdentificationMapper.toStoredExercise`—
  lo convierte a la forma de dos dígitos con que Wingest lo almacena.
- **Guard de facturación** (ADR-025 para `sales`; aquí `NUMFAC > 0` en `albfaccp`): `IDCOMPRA` es un
  identificador técnico interno de Wingest y **nunca** es una señal de facturación.

## Design decisions

1. **Error sellado en lugar de excepción**, a diferencia de `sales`. El módulo `purchase` ya fijó
   ese idioma en `PurchaseNoteSyncError` ([`purchase-sync-usecase-ports`](purchase-sync-usecase-ports.md)):
   la capa de aplicación devuelve `Result<T, E>` y el adaptador HTTP traduce el error a status
   HTTP. `RF-8c` hereda ese idioma; no se abre una segunda vía de signalling en el mismo módulo.
2. **`Result<Void, PurchaseNoteDeleteError>`**: el borrado no tiene contenido de retorno, así que el
   valor del camino feliz es `Void`. El `ResultMapper` de `shared` —que ya tiene una sobrecarga con
   `Supplier` para el cuerpo del camino feliz— sirve el 204 sin cuerpo.
3. **Los guards se aplican en el orden NotFound → AlreadyInvoiced → delete.** El orden no es
   arbitrario: `isAlreadyInvoiced` devuelve `false` para una fila ausente (no hay `NUMFAC` que
   leer), de modo que un 409 sobre una nota inexistente sería un error de diagnóstico. La
   comprobación de existencia va primero y el 404 precede al 409, igual que en `sales`
   (ADR-036 §2.6).
4. **La facturación se lee con la proyección existente `PurchaseNoteBillingStatus`.** No hay una
   segunda proyección ni una segunda consulta: `NUMFAC > 0` significa "facturado" en un único
   sitio (`PurchaseNoteBillingStatus::invoiced`), reutilizado tanto por el guard del caso de uso
   (`isAlreadyInvoiced`) como por la revalidación dentro de la transacción del adaptador.
5. **La revalidación dentro de la transacción es obligatoria.** El caso de uso comprueba el estado
   de facturación y después el adaptador abre su propia transacción: entre ambas, otra sesión
   podría facturar la nota. El adaptador vuelve a leer el estado de facturación con la fila ya
   cargada y aborta con `PurchaseNoteAlreadyInvoicedException` si la nota ya está facturada. Es el
   patrón de `WingestSalesNoteGateway.delete` (ADR-036 §2.4).
6. **Las líneas se borran antes que la cabecera, y con un `flush` intermedio.** La tabla de líneas
   `albfaclp` tiene una FK `(CAN, EJEALB, NUMALB)` hacia `albfaccp` con `ON DELETE CASCADE` en el
   DDL real de Wingest, pero la cascada es una red de seguridad del esquema, no el mecanismo del
   adaptador: el borrado explícito de las líneas dentro de la transacción garantiza que el
   documento desaparece completo y en orden determinista, y el `flush` garantiza que las filas de
   línea llegan a la base de datos antes de que se elimine la cabecera.
7. **`delete` es idempotente en el adaptador y estricto en el caso de uso.** Si la fila ya no está
   cuando el adaptador borra, no hace nada (la carrera se resuelve con un no-op); el 404 lo decide
   el caso de uso, que es el que conoce la política de error.
8. **El borrado no toca los contadores.** `IDCOMPRA` es un identificador técnico de Wingest
   (ADR-026) y `NUMALBCLI`/`NUMALBPRO` son contadores de dominio propiedad de Datom: eliminar un
   albarán no libera ni avanza ningún contador, igual que en `sales`.
9. **Configuración separada (`PurchaseNoteDeleteConfiguration`).** `PurchaseNoteConfiguration` está
   condicionada a los **cuatro** puertos ERP (los tres de referencia todavía no tienen adaptador),
   así que publicaría el caso de uso de borrado en un bean dormido. El borrado sólo necesita
   `ErpPurchaseNoteGateway`, de modo que su bean y su controller se condicionan a ese único puerto y
   despiertan en cuanto el adaptador Wingest existe —igual que `SalesNoteConfiguration` en
   `sales`.
10. **El controller devuelve 400 por ejercicio o número malformados.** `Exercise.create` lanza
    `InvalidExerciseException` y `PurchaseNoteNumber.create` lanza `IllegalArgumentException`; un
    valor de path variable sintácticamente inválido es un 400, no un 422. Un ejercicio sintácticamente
    válido cuya nota no existe es un 404, nunca un 400 (ADR-037 §4).
11. **El mensaje del 409 reutiliza `PurchaseNoteAlreadyInvoicedException`.** Así el texto del 409
    de borrado y el del 409 de sincronización son idénticos, como exige ADR-038 para `sales`.

## Task checklist

- [x] **T1** — Feature document (`odd/tasks/purchase-delete-purchase-note.md`) + índice ODD
      (`odd/README.md` §purchase).
- [x] **T2** — Capa de aplicación: `DeletePurchaseNoteCommand`, `PurchaseNoteDeleteError`, métodos
      `exists` / `delete` en `ErpPurchaseNoteGateway`, `DeletePurchaseNoteUseCase`.
- [x] **T3** — Tests de la capa de aplicación (`DeletePurchaseNoteUseCaseTest`), en rojo antes del
      código de producción.
- [x] **T4** — Infraestructura JPA: `exists` y `delete` en `WingestPurchaseNoteGateway`, con la
      revalidación de facturación y el borrado en cascada de líneas y cabecera.
- [x] **T5** — Tests del adaptador: unitarios con mocks y slice `@DataJpaTest` (H2) del borrado y de
      la detección de facturación.
- [x] **T6** — Capa HTTP: `PurchaseNoteDeleteController` (204 / 400 / 401 / 404 / 409) y
      `PurchaseNoteDeleteConfiguration`.
- [x] **T7** — Tests de slice `@WebMvcTest` del controller.
- [x] **T8** — ADR-044 (decisión de arquitectura) + fila en la tabla de ADRs de `AGENTS.md`.
- [x] **T9** — Verificación: `./mvnw clean test -pl purchase` en verde + higiene del código.

## Acceptance criteria

- [x] `DeletePurchaseNoteCommand` y `PurchaseNoteDeleteError` en `com.digalco.erp.purchase.application`,
      como `record` inmutable y tipo sellado.
- [x] `ErpPurchaseNoteGateway` declara `boolean exists(PurchaseNoteId id)` y `void delete(PurchaseNoteId id)`.
- [x] `DeletePurchaseNoteUseCase.execute` devuelve `Result<Void, PurchaseNoteDeleteError>` y aplica
      los guards en el orden NotFound → AlreadyInvoiced → delete.
- [x] Una nota que no existe → `NotFound`; el adaptador **no** se invoca para borrar.
- [x] Una nota facturada (`NUMFAC > 0`) → `AlreadyInvoiced`; el adaptador **no** se invoca para borrar.
- [x] Una nota existente y no facturada → el adaptador borra y el caso de uso devuelve el camino feliz.
- [x] El adaptador borra las líneas antes que la cabecera, dentro de una transacción, con `flush`
      intermedio.
- [x] El adaptador revalida el estado de facturación dentro de la transacción y aborta con
      `PurchaseNoteAlreadyInvoicedException` si la nota ya está facturada.
- [x] El ejercicio se normaliza a dos dígitos en la infraestructura (ADR-037): un ejercicio de cuatro
      dígitos busca la fila con `ejebalb = valor % 100`.
- [x] `DELETE /api/purchase-notes/{exercise}/{number}` → 204 sin cuerpo en el camino feliz.
- [x] `NotFound` → 404 `{"error":"not_found", ...}`; `AlreadyInvoiced` → 409
      `{"error":"already_invoiced", ...}`.
- [x] Ejercicio o número inválidos → 400 `{"error":"validation", ...}`, y el caso de uso **no** se
      invoca.
- [x] Sin token Bearer → 401.
- [x] `grep -rn 'lombok' purchase/src` → vacío.
- [x] `grep -rn '/\*\*' purchase/src/main/java/com/digalco/erp/purchase` → vacío.
- [x] El guard `ApplicationLayerDependencyTest` de `purchase` sigue en verde.
- [x] `./mvnw clean test -pl purchase` en verde.

## Applicable checks

- `./mvnw clean test -pl purchase` (unit + slice; no requiere Docker).
- Guard de arquitectura: `purchase/.../architecture/ApplicationLayerDependencyTest`.

## Verification evidence

Verificación ejecutada por el orquestador (no sólo por el escritor):

```
./mvnw clean test -pl purchase  → Tests run: 111, Failures: 0, Errors: 0, Skipped: 0  (BUILD SUCCESS)
```

Los 111 casos se contaron sobre los `<testcase>` de `purchase/target/surefire-reports/TEST-*.xml`
(el contador `tests=` del XML de una clase con `@Nested` vale 0: los casos viven en las clases
anidadas).

Desglose por clase:

| Clase | Tests |
|---|---|
| `ApplicationLayerDependencyTest` | 4 |
| `SyncPurchaseNoteUseCaseTest` | 10 |
| `DeletePurchaseNoteUseCaseTest` | 7 |
| `PurchaseNoteDeleteControllerTest` | 10 |
| `PurchaseNoteSyncControllerTest` | 11 |
| `PurchaseNoteHeaderColumnContractTest` | 5 |
| `PurchaseNoteLineColumnContractTest` | 4 |
| `WingestPurchaseNoteGatewayTest` | 25 |
| `WingestPurchaseNoteGatewaySliceTest` | 11 |
| `PurchaseNoteTest` | 24 |
| **Total** | **111** |

Higiene:

```
grep -rn 'lombok' purchase/src                                                                     → vacío
grep -rn '/\*\*' purchase/src/main/java/com/digalco/erp/purchase                                    → vacío
grep -rn 'org.springframework\|jakarta.persistence' purchase/.../purchase/application                → vacío
grep -rn 'com.digalco.erp.purchase.infrastructure' purchase/.../purchase/application                 → vacío
```

### TDD evidence (RED observado por el escritor)

El rojo se observó **por aserción**, no por error de compilación: se escribió la superficie de
API como stub (el caso de uso devolvía `Ok` siempre, `exists` devolvía `false`, `delete` no
hacía nada, el controller devolvía 204 pelado) para que los tests compilasen y fallaran por
comportamiento.

```
[ERROR] Tests run: 110, Failures: 14, Errors: 3, Skipped: 0
```

| Unidad | Rojo observado |
|---|---|
| Caso de uso | `Expecting actual: Ok[value=null] to be an instance of: Result.Error`; `verify(gateway, never()).delete(...)` incumplido |
| Gateway (mocks) | `Expecting value to be true but was false`; `Wanted but not invoked: ...deleteAll(...)`; `Expecting code to raise a throwable` |
| Gateway (slice JPA) | `Expecting value to be true but was false`; `Expecting an empty Optional but was containing value: PurchaseNoteEntity@...` |
| Controller | `Status expected:<404> but was:<204>`; `Status expected:<409> but was:<204>`; `Servlet Request processing failed: InvalidExerciseException` |

### La FK sí existe en el slice

Comprobado empíricamente (el escritor lo dio por falso en su informe):

```
./mvnw test -pl purchase -Dtest=WingestPurchaseNoteGatewaySliceTest \
    -Dlogging.level.org.hibernate.tool.hbm2ddl=DEBUG

    create table albfaccp (
    create table albfaclp (
    alter table if exists albfaclp
       add constraint FKlyfed94j5te7ab2yiq0afd1r4
       foreign key (can, ejealb, numalb)
```

El slice JPA **sí** genera la FK `(can, ejealb, numalb)` de `albfaclp` hacia
`albfaccp`, de modo que el borrado ordenado (líneas → `flush` → cabecera) está
verificado también contra la integridad referencial, no sólo contra el orden de
emisión de los `DELETE`. Lo que el slice **no** prueba es el `ON DELETE CASCADE`
del DDL real de SQL Server, que es una diferencia de motor, no de orden.

### Verificación independiente (tier `high`, RDD apagado)

`gentle-ai review assess --cwd <repo> --json` clasificó el candidato como **`high`**. Con RDD apagado
(`receipt-driven development: off`, decisión `clone_local`), la ruta es la de **verificación propia +
verificador independiente**: un verificador read-only recorrió 15 puntos del contrato, el DDL real de
Wingest y el resultado del build.

El verificador dio **PASS** en 11 de los 15 puntos y **CONCERN** en 4, con 11 hallazgos menores. Los
que tocaban al código se corrigieron:

| Hallazgo | Severidad | Resolución |
|---|---|---|
| La regla de facturación no tenía una única definición: `update` comparaba `NUMFAC > 0` en línea, contra la exclusividad que proclamaba ADR-044 §2.6 | minor | `PurchaseNoteBillingStatus.isInvoicedNumber(Integer)` es ahora la **única** definición; `invoiced()` y el `update` del adaptador pasan por ella. Comportamiento de `update` intacto (sus dos tests siguen verdes) |
| El test de mocks del borrado **no afirmaba el orden** (tres `verify` independientes): una implementación que borrara la cabecera primero también habría pasado | minor | `InOrder` sobre `deleteAll → flush → delete`, conservando el `ArgumentCaptor` que prueba *qué* líneas se borran |
| La aserción de seguridad de contadores no cubría `nextLineIds` (la tercera familia) | minor | Añadido `verify(counterService, never()).nextLineIds(anyString(), anyInt())` |
| El 422 declarado en `@ApiResponses` no tenía ningún test que lo ejercitara | minor | Test espejo del de `sales`: una `DomainException` del caso de uso → 422 `validation` |

Los hallazgos que **no** se corrigieron, y por qué:

| Hallazgo | Severidad | Por qué no se corrige |
|---|---|---|
| El cableado condicional (`@ConditionalOnBean(ErpPurchaseNoteGateway.class)` en la configuración y en el controller) no lo ejercita ningún test: `purchase/` no tiene `@SpringBootTest` y el slice registra el controller a mano | minor | **Resuelto** por [`purchase-wire-module-into-app`](purchase-wire-module-into-app.md): `app/src/test/java/com/digalco/erp/app/PurchaseModuleWiringTest.java` carga el contexto real de `app` y afirma que `DeletePurchaseNoteUseCase`, `PurchaseNoteAuditor` y los dos controllers de compra están publicados |
| La atomicidad del borrado ("o se borra todo o no se borra nada") se afirma de forma estructural (`@Transactional`), no conductual | minor | El slice es una única transacción de `@DataJpaTest` y no hay IT: hace falta la capa de IT de `purchase` |
| El `sales` tiene **la misma** duplicación de la regla de facturación que se acaba de corregir en `purchase` (dos comparaciones `> 0` en línea junto a `SalesNoteBillingStatus.invoiced()`) | minor | `sales/` está fuera del alcance de esta feature; queda como limpieza propia |
| El escritor afirmó dos veces que el DDL de H2 no genera la FK `albfaclp → albfaccp` | — | **Falso**, y corregido en este documento: ver "La FK sí existe en el slice" |

## Deviations and open decisions

1. **La configuración del caso de uso de borrado va en una clase aparte.** `PurchaseNoteConfiguration`
   está condicionada a los cuatro puertos ERP, y tres de ellos no tienen adaptador: publicar ahí el
   caso de uso de borrado lo dejaría dormido sin necesidad.
2. **Sin IT contra SQL Server real.** A diferencia de `sales`, el módulo `purchase` no tiene todavía
   capa de IT; el borrado en cascada queda verificado por el DDL real (`ON DELETE CASCADE` en
   `schema-purchase.sql`), por el slice JPA (que genera la FK) y por los unitarios con mocks, pero
   no por un IT end-to-end.
3. **`delete` no libera contadores.** `IDCOMPRA` es un identificador técnico de Wingest (ADR-026) y
   los contadores de dominio son de Datom: eliminarlos no tiene sentido.
4. **El idioma del signalling es `Result` + error sellado, no excepciones.** Es una divergencia
   consciente respecto de `sales` (ADR-036 usa excepciones), impuesta por el idioma que el módulo
   `purchase` ya fijó en RF-8. La excepción `PurchaseNoteAlreadyInvoicedException` sobrevive sólo
   como guard defensivo del adaptador, y el controller la traduce a 409 con el mismo texto que el
   409 del camino `Result`.
5. **422 añadido al contrato OpenAPI.** El enunciado de la sesión listaba 204/400/401/404/409, pero
   el controller tiene una rama viva `catch (DomainException) → 422`. El skill `swagger-contracts`
   exige declarar toda rama alcanzable y `SalesNoteDeleteController` ya declara su 422: se añadió.
6. **`Result.Ok<Void, PurchaseNoteDeleteError>(null)` con argumentos de tipo explícitos.** La forma
   con diamante (`new Result.Ok<>(null)`) infiere `Result.Ok<Object, Object>` y rompe el tipo de
   retorno `Result<Void, …>`; el compilador exige los argumentos explícitos en ese punto.
7. **Sin commit.** El enunciado de la sesión lo prohíbe explícitamente y el owner decide (AGENTS.md
   §9): el trabajo queda íntegro en el working tree.

## Next steps

1. Capa de IT de `purchase` contra SQL Server real, con el borrado en cascada verificado sobre la
   FK `(CAN, EJEALB, NUMALB)` de `albfaclp` con `ON DELETE CASCADE`. El `@SpringBootTest` que
   ejercita el cableado condicional de `PurchaseNoteDeleteConfiguration` ya existe en `app/`
   ([`purchase-wire-module-into-app`](purchase-wire-module-into-app.md)).
2. Adaptadores de referencia del módulo `purchase`, que despiertan el `POST /api/purchase-notes/sync`.
3. ~~Cableado de `app/pom.xml`: declara `erp-bridge-purchasing` (línea 45) y el artefacto del módulo
   `purchase` es `erp-bridge-purchase` (`purchase/pom.xml:13`).~~ **Cerrado** por
   [`purchase-wire-module-into-app`](purchase-wire-module-into-app.md): la dependencia ya es
   `erp-bridge-purchase`, el módulo está en `@EntityScan` y `@EnableJpaRepositories`, y el endpoint
   es alcanzable desde la aplicación.
4. Limpieza de la misma duplicación de la regla de facturación que se corrigió aquí en `purchase`:
   `WingestSalesNoteGateway` compara `NUMFAC > 0` en línea en dos sitios, junto a
   `SalesNoteBillingStatus.invoiced()`.

## Relevant files

- `purchase/src/main/java/com/digalco/erp/purchase/application/usecase/DeletePurchaseNoteUseCase.java`
  — nuevo: guards en orden y borrado.
- `purchase/src/main/java/com/digalco/erp/purchase/application/error/PurchaseNoteDeleteError.java`
  — nuevo: error sellado `NotFound` / `AlreadyInvoiced`.
- `purchase/src/main/java/com/digalco/erp/purchase/application/dto/DeletePurchaseNoteCommand.java`
  — nuevo: comando de aplicación.
- `purchase/src/main/java/com/digalco/erp/purchase/application/ports/ErpPurchaseNoteGateway.java`
  — dos métodos nuevos: `exists` y `delete`.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/gateway/WingestPurchaseNoteGateway.java`
  — implementación de `exists` y `delete`.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http/controller/PurchaseNoteDeleteController.java`
  — nuevo: endpoint DELETE.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/config/PurchaseNoteDeleteConfiguration.java`
  — nuevo: bean del caso de uso.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/repository/PurchaseNoteBillingStatus.java`
  — proyección reutilizada; `isInvoicedNumber(Integer)` es ahora la única definición de la regla de
  facturación del módulo (la compara también el `update` del adaptador).
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/mapper/identification/PurchaseNoteIdentificationMapper.java`
  — normalización del ejercicio (no se toca).
- `sales/src/main/java/com/digalco/erp/sales/note/application/usecase/DeleteSalesNoteUseCase.java`
  — patrón a espejar en la semántica de los guards.
- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/http/controller/SalesNoteDeleteController.java`
  — patrón a espejar en la capa HTTP.
