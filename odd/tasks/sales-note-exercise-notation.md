---
id: sales-note-exercise-notation
module: sales
title: "Notación del ejercicio fiscal (2 o 4 dígitos) en el albarán de venta"
status: closed
updated: 2026-11-05
rf: "RF-7, RF-7c"
---

# Feature: sales-note-exercise-notation

## Objective

Que el bridge acepte el ejercicio fiscal escrito **con dos dígitos** (`26`) o
**con cuatro** (`2026`) y lo **normalice a la forma física de Wingest** —dos
dígitos— en cada lectura y en cada escritura contra `albfacca` / `albfacli` /
`newcontador`.

Un ejercicio sintácticamente válido que no exista en el ERP externo debe
responder **404 `not_found`**, nunca un error de validación de sintaxis.

Decisión de arquitectura: **[ADR-037](../../../docs/architecture/adr/ADR-037-notacion-ejercicio-fiscal-wingest.md)**.

## Problem

- `Exercise.create` (VO compartido) rechaza todo lo que no esté entre 1900 y
  2100 (`shared/.../fiscal/Exercise.java:5-16`). Un `DELETE
  /api/sales-notes/26/42` respondía **400 `validation`** — *"Invalid exercise
  '26': must be between 1900 and 2100"* — antes de tocar el ERP.
- El DTO de Datom declara el ejercicio con `example = "2026"`
  (`SalesNoteDto.java:13`), pero **Wingest es un sistema externo cerrado**: la
  columna `EJEALB` es `numeric(2,0)`, **siempre dos dígitos** (decisión del
  propietario, ADR-037 §2.1).
- El código escribía el ejercicio **tal cual**
  (`SalesNoteIdentificationMapper.java:23`,
  `SalesNoteLineIdentificationMapper.java:20`), es decir 2026: un valor que
  **no cabe** en `numeric(2,0)`. Ningún test lo detectaba: Hibernate **ignora
  `precision`/`scale` en un `Integer`**, de modo que el DDL generado por los ITs
  es `int` y no `numeric(2,0)` (`NewContadorEntityId.java:33` lo documenta, y
  su IT persiste 2024 contra un SQL Server real). El IT de `sales` sólo asserta
  **nombres** de columna (`WingestSalesNoteGatewayIT.java:668-672`), nunca
  tipos.
- El contador `newcontador.EJE` seguía el mismo camino: se avanzaba con el
  ejercicio de cuatro dígitos, de modo que la fila del contador llevaba la
  cuenta de un ejercicio que ningún albarán usaba.

## Why

- Datom puede enviar el ejercicio con dos dígitos; el bridge no puede
  rechazar un ejercicio por su notación, sólo por su formato.
- La distinción es **sintaxis vs. existencia**: un ejercicio bien formado que
  no está en el ERP es un **404**, no un 400.
- La normalización ocurre **de camino a la base de datos**: el SQL consulta
  siempre a Wingest con sus dos dígitos. **No hay búsqueda de reserva**: una
  consulta es una consulta.
- La nota y su contador deben compartir el ejercicio: si la nota se guarda con
  `26` y el contador se avanza con `2026`, el contador lleva la cuenta de una
  fila a la que no corresponde ningún albarán.
- La búsqueda del albarán es la **misma** operación en el sync (RF-7) y en el
  borrado (RF-7c): el guard de facturación y el borrado deben apuntar
  **siempre a la misma fila**.

## Scope

**Dentro:**

- `shared/`: `Exercise.create` acepta dos o cuatro dígitos y conserva el valor
  **tal cual** (sin ninguna lógica de notación del ERP); mensaje de error
  nuevo. La clave física del contador (`NewContadorEntityId.forSalesNote` /
  `forPurchaseNote`) guarda el ejercicio en su forma de dos dígitos.
- `sales/`: **un único punto de normalización** en la infraestructura
  (`SalesNoteIdentificationMapper.toStoredExercise(...)`), aplicado a la
  cabecera, a las líneas y a las tres consultas del adaptador
  (`findNoteStatus`, `update`, `delete`, `rehydrate`).
- Tests: VO (ambos formatos), mapper (cabecera y línea), adaptador (consultas y
  contador), contador, controlador del borrado (400/404) e IT contra SQL
  Server (la fila persistida lleva `EJEALB = 26`).
- Docs: ADR-037, `AGENTS.md` §7, `odd/README.md`, índice y documentos de
  diseño de `sales`.

**Fuera:**

- No se cambia el contrato HTTP del borrado: 204 / 400 / 401 / 404 / 409 / 422.
- No se replica `Result<T,E>` en `sales`.
- No se tocan `customer`, `provider`, `catalog` ni `purchasing`: el VO
  `Exercise` sólo lo consume `sales` (ADR-005 §6 lo mantiene en `shared`
  porque es compartido con el contador).
- No se toca la **columna `EJEFAC`** (el ejercicio de la factura): el bridge
  la escribe siempre a `0` —el valor por defecto del DDL, "no facturado"—.

## Constraints

- ADR-007 (dos vías de construcción): `create(...)` valida, el constructor
  canónico es el bypass. **Prohibido un tercer factory** (`fromStorage`,
  `rehydrate`…): la rehidratación sigue siendo `new Exercise(raw)`.
- El VO es **agnóstico del ERP**: conoce la sintaxis admitida del ejercicio
  (dos o cuatro dígitos), no la anchura de una columna concreta ni la
  notación con la que el ERP lo guarda.
- La **conversión a la forma física** es de la **infraestructura**, no del
  dominio ni de la capa de aplicación; y hay **una** definición por módulo
  dueño de sus tablas.
- TDD estricto: un test por comportamiento, RED → GREEN → REFACTOR.
- Sin Lombok; `record`; inyección por constructor; sin Javadoc; código y
  nombres de test en inglés; Swagger en español.
- `albfacca.EJEALB` forma parte de la clave natural `(CAN, EJEALB, NUMALB)`
  junto con `SERFAC` como atributo (ADR-025, ADR-035, ADR-036).
- ITs: contenedor MSSQL real; `JAVA_HOME` a Java 25; `-am` en los goals con
  `-pl` (AGENTS.md §6.3).

## Tasks

- [x] **T1 — VO `Exercise`** (dominio compartido)
  - [x] T1.1 Test RED: `create(26)` y `create(2026)` aceptados y conservados
    tal cual; `create(123)`, `create(7)`, `create(20260)` y `create(-1)`
    rechazados con el mensaje nuevo
  - [x] T1.2 `Exercise.create`: sintaxis de dos o cuatro dígitos; valor **tal cual**
  - [x] T1.3 El VO **no** lleva ninguna lógica de notación del ERP (sin
    accessor de notación alternativa)

- [x] **T2 — Normalización en la infraestructura de `sales`**
  - [x] T2.1 Test RED: la cabecera y las líneas se persisten con el ejercicio
    de dos dígitos
  - [x] T2.2 `SalesNoteIdentificationMapper.toStoredExercise(...)`: **un único**
    punto de normalización
  - [x] T2.3 `SalesNoteLineIdentificationMapper` usa ese mismo punto
  - [x] T2.4 `findNoteStatus`, `update`, `rehydrate` y `delete` consultan con el
    ejercicio de dos dígitos, **una** consulta cada una, sin búsqueda de reserva

- [x] **T3 — Contrato HTTP** (transporte)
  - [x] T3.1 Test RED: `DELETE /api/sales-notes/26/42` con un albarán
        inexistente → **404** `not_found` (no 400)
  - [x] T3.2 Test RED: `DELETE /api/sales-notes/123/42` → 400 `validation`
  - [x] T3.3 Test RED: `DELETE /api/sales-notes/2026/42` → 404 cuando no existe
  - [x] T3.4 Ajustar el caso existente de 1800 (ahora es válido → 404)

- [x] **T4 — Contador** (`shared`)
  - [x] T4.1 Test RED: la clave del contador de albarán guarda el ejercicio en
    su forma de dos dígitos
  - [x] T4.2 `NewContadorEntityId.forSalesNote` / `forPurchaseNote` normalizan
    el ejercicio; las demás claves quedan intactas
  - [x] T4.3 El adaptador avanza el contador con el ejercicio de dos dígitos

- [x] **T5 — IT contra SQL Server** (persistencia real)
  - [x] T5.1 La fila persistida lleva `EJEALB = 26` en `albfacca` y en
    `albfacli` (SQL crudo)
  - [x] T5.2 El albarán se encuentra con el ejercicio de cuatro y con el de
    dos dígitos
  - [x] T5.3 El borrado quita cabecera y líneas; el albarán hermano sobrevive

- [x] **T7 — Ronda de cierre (verificación independiente)**
  - [x] T7.1 Inventario de ficheros completo en este documento
  - [x] T7.2 Tests de los **límites** del conjunto aceptado del VO (`10`, `99`,
    `1000`, `9999` se guardan; `0`, `9`, `100`, `999`, `10000` se rechazan)
  - [x] T7.3 Precedente de la duplicación por módulo citado en ADR-037 §2.4
  - [x] T7.4 Estado de `EJEALB` en la tabla de evidencia de ADR-037 §1.2
    coherente con la decisión D0
  - [x] T7.5 Caso parametrizado del contador ciego a la normalización
    (`forSalesNote(7)` → `forSalesNote(2024)`)

- [x] **T6 — Documentación**
  - [x] T6.1 ADR-037 (reescrito con la decisión del propietario)
  - [x] T6.2 `AGENTS.md` §7: fila ADR-037
  - [x] T6.3 `odd/README.md`: fila del índice
  - [x] T6.4 `docs/design/sales/`: actualizar la invariante del VO
  - [x] T6.5 `README.md` §"Estado"

## Acceptance criteria

1. `Exercise.create(26)` y `Exercise.create(2026)` son válidos; el valor se
   conserva **tal cual** (no hay normalización en el dominio) y el VO no
   expone ninguna noción de notación del ERP.
2. `Exercise.create(123)`, `create(7)`, `create(20260)` y `create(-1)` se
   rechazan con `InvalidExerciseException` y el mensaje *"must have 2 or 4
   digits"*.
3. `DELETE /api/sales-notes/{exercise}/{number}` con un ejercicio
   sintácticamente válido y un albarán inexistente responde **404**
   `not_found`; con un ejercicio mal formado responde **400** `validation`.
4. La cabecera y las líneas se persisten con el ejercicio de **dos dígitos**,
   y las tres consultas del adaptador usan ese mismo valor: **una** consulta
   cada una, sin búsqueda de reserva.
5. La clave del contador del albarán (`newcontador.EJE`) lleva el mismo
   ejercicio de dos dígitos que la nota.
6. El guard de facturación y el borrado resuelven **la misma fila**, y el
   borrado quita la cabecera y las líneas del albarán sin tocar las de otro.
7. La respuesta rehidratada (RF-7) lleva el ejercicio que el ERP guarda, es
   decir **dos dígitos**, aunque Datom haya enviado cuatro.

## Applicable checks

| Check | Alcance | Cuándo |
|---|---|---|
| `./mvnw -pl shared -am test` | VO `Exercise` y su test | T1 |
| `./mvnw -pl sales -am test` | Unitarios + slice de `sales` | T2, T3 |
| `./mvnw -pl sales -am verify` | + IT de MSSQL (requiere Docker) | T4, T5 |
| `./mvnw -pl app -am test` | Contexto único de `app` | T6 |

## Progress

Implementado y verificado (2026-11-05). Ruta: **delegated direct** (un escritor
único). La primera versión de este feature resolvía la fila *probando las dos
notaciones* (búsqueda de reserva); el propietario la **rechazó** y fijó el
hecho que la simplifica: **Wingest es un sistema externo cerrado y el
ejercicio se almacena siempre con dos dígitos**. Esta versión implementa esa
decisión (ADR-037 §2.1).

Ficheros tocados:

- `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/fiscal/Exercise.java`
- `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/fiscal/ExerciseTest.java`
  — se añaden los **límites** del conjunto aceptado (`10`, `99`, `1000`, `9999`
  se guardan tal cual; `0`, `9`, `100`, `999` y `10000` se rechazan): una
  aserción de rango, no una debilitación.
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/counter/entity/NewContadorEntityId.java`
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/erp/wingest/counter/entity/NewContadorEntityMappingIT.java`
  — los casos de la prueba parametrizada pasan de `forSalesNote(7)` (ciego: `7 % 100 == 7`) a `forSalesNote(2024)` → `EJE = 24`: una aserción de normalización, no una debilitación.
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/erp/wingest/counter/service/WingestCounterServiceIT.java`
- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/mapper/identification/SalesNoteIdentificationMapper.java`
- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/mapper/line/SalesNoteLineIdentificationMapper.java`
- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/gateway/WingestSalesNoteGateway.java`
- `sales/src/test/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/gateway/WingestSalesNoteGatewayTest.java`
- `sales/src/test/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/gateway/WingestSalesNoteGatewayIT.java`
- `sales/src/test/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/gateway/SalesNoteMother.java`
- `sales/src/test/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/mapper/SalesNoteEntityMapperTest.java`
- `sales/src/test/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/mapper/SalesNoteLineEntityMapperTest.java`
- `sales/src/test/java/com/digalco/erp/sales/note/infrastructure/http/controller/SalesNoteDeleteControllerTest.java`
- `sales/src/test/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/gateway/WingestSalesNoteGatewaySliceTest.java` — las consultas por la clave **persistida** pasan de `2026` a `26`: consecuencia directa de la forma física de dos dígitos (ADR-037 D2), no una aserción debilitada.
- `sales/src/test/java/com/digalco/erp/sales/note/application/usecase/SyncSalesNoteUseCaseIT.java` — la clave persistida `2026 → 26` y la respuesta rehidratada `2026 → 26` (ADR-037 D4): consecuencia de la forma física, no una aserción debilitada.
- `app/src/test/java/com/digalco/erp/app/ErpBridgeApplicationSmokeTest.java` — la respuesta rehidratada del sync lleva `26` en lugar de `2026` (ADR-037 D4): consecuencia de la forma física, no una aserción debilitada.
- `app/src/test/java/com/digalco/erp/app/ErpSalesNoteAdapterWiringTest.java` — el cableado del caso de uso de borrado del albarán (RF-7c, ADR-036) que comparte el árbol de trabajo; se listan aquí por completitud del inventario de los ficheros modificados.
- `docs/architecture/adr/ADR-037-notacion-ejercicio-fiscal-wingest.md` (reescrito)
- `AGENTS.md`, `odd/README.md`, `README.md`,
  `docs/design/sales/sales-note-domain-design.md`,
  `docs/design/sales/sales-note-aggregate-root-spec.md`

### RED observado

**C2/C3/C5 — normalización en la infraestructura de `sales`**
(`./mvnw -pl sales -am test`, fase de comportamiento):

```
[ERROR] Tests run: 15, Failures: 1, Errors: 0, Skipped: 0 -- in updateEntity: the in-place mutation of a persisted header
[ERROR] SalesNoteEntityMapperTest.update_keeps_the_same_natural_key -- FAILURE!
[ERROR] Tests run: 3, Failures: 1, Errors: 0, Skipped: 0 -- in toEntity: natural key and identification
[ERROR] SalesNoteEntityMapperTest.toEntity_writes_the_natural_key -- FAILURE!
[ERROR] Tests run: 13, Failures: 1, Errors: 0, Skipped: 0 -- in toDomain: the header rehydrated into the aggregate
[ERROR] SalesNoteEntityMapperTest.to_domain_rehydrates_the_identification -- FAILURE!
[ERROR] Tests run: 3, Failures: 1, Errors: 0, Skipped: 0 -- in withLines: the composition of the header and the lines
[ERROR] SalesNoteEntityMapperTest.with_lines_keeps_every_field_of_the_header -- FAILURE!
[ERROR] Tests run: 4, Failures: 1, Errors: 0, Skipped: 0 -- in toEntity: the identification group
[ERROR] SalesNoteLineEntityMapperTest.to_entity_writes_the_natural_key_of_the_header -- FAILURE!
[ERROR] Tests run: 26, Failures: 2, Errors: 0, Skipped: 0 -- in delete (the cascade of the note)
[ERROR] WingestSalesNoteGatewayTest.create_advances_the_sales_note_counter_with_the_exercise_and_the_number -- FAILURE!
[ERROR] WingestSalesNoteGatewayTest.create_persists_the_header_and_every_line -- FAILURE!
[ERROR] Tests run: 7, Failures: 4, Errors: 0, Skipped: 0 -- in the physical exercise of Wingest (two digits)
[ERROR] WingestSalesNoteGatewayTest.create_advances_the_counter_with_the_two_digit_exercise -- FAILURE!
[ERROR] WingestSalesNoteGatewayTest.create_persists_the_two_digit_exercise -- FAILURE!
[ERROR] WingestSalesNoteGatewayTest.create_persists_the_two_digit_exercise_in_the_lines -- FAILURE!
[ERROR] WingestSalesNoteGatewayTest.findNoteStatus_queries_the_two_digit_exercise -- FAILURE!
[ERROR] Tests run: 675, Failures: 11, Errors: 0, Skipped: 0
[INFO] BUILD FAILURE
```

Mensaje de aserción repetido en los once fallos:

```
expected: 26
 but was: 2026
```

**C4 — contador** (fase de IT, `./mvnw -pl sales -am verify`): los dos tests
nuevos (`NewContadorEntityMappingIT.noteCounterKeysStoreTheFiscalExerciseInItsTwoDigitForm`
y `WingestCounterServiceIT.advanceSalesNoteStoresTheRowUnderTheTwoDigitFiscalExercise`)
fallan con la clave del contador en `2024` en lugar de `24`.

**T1 — retirada del accessor de notación**: la eliminación de
`alternativeNotation()` y de sus tests **no** produce un rojo propio (es una
retirada, no un comportamiento nuevo); su rojo es el del VO antiguo, que
rechazaba `26` con un 400.

**Ronda de cierre — los límites del conjunto aceptado (T1) y el caso ciego del
contador (T4).** Los tests nuevos y reforzados **no** introducen
comportamiento nuevo, así que no tienen un rojo propio: para demostrar que
muerden se hizo una **mutación temporal** de la implementación, ejecutada y
**revertida a continuación** (el fichero de producción quedó byte a byte como
la ronda anterior lo dejó).

*Mutación 1 — el límite inferior de los dos dígitos (`>= 10` → `> 10`):*

```
[ERROR] ExerciseTest.create_with_the_boundaries_of_the_accepted_formats_keeps_the_value_as_it_was_written:26 » InvalidExercise Invalid exercise '10': must have 2 or 4 digits
[ERROR] Tests run: 903, Failures: 0, Errors: 1, Skipped: 0
```

*Mutación 2 — la normalización de la clave del contador (`eje % 100` → `eje`):*

```
[ERROR] NewContadorEntityMappingIT.noteCounterKeysStoreTheFiscalExerciseInItsTwoDigitForm -- FAILURE!
[ERROR] NewContadorEntityMappingIT.counterKeyFactoriesResolveExpectedTriples(String, String, int, String)[1] -- FAILURE!
[ERROR] NewContadorEntityMappingIT.counterKeyFactoriesResolveExpectedTriples(String, String, int, String)[2] -- FAILURE!
[ERROR] NewContadorEntityMappingIT.counterKeyFactoriesResolveExpectedTriples:185
[ERROR] NewContadorEntityMappingIT.noteCounterKeysStoreTheFiscalExerciseInItsTwoDigitForm:159 [the counter key carries the exercise the way Wingest stores it]
[ERROR] WingestCounterServiceIT.advanceSalesNoteStoresTheRowUnderTheTwoDigitFiscalExercise:61 [the counter row is keyed by the exercise the way Wingest stores it]
```

El caso `[1]` y el `[2]` de la prueba parametrizada son los que la ronda
anterior dejaba ciegos (`forSalesNote(7)` → `7 % 100 == 7`): con el ejercicio
`2024` → `24` detectan la regresión.

### GREEN observado

| Comando | Módulo | Tests | Fallos | Errores | Skip |
|---|---|---|---|---|---|
| `./mvnw -pl shared -am test` | `erp-bridge-test-support` | 21 | 0 | 0 | 0 |
| `./mvnw -pl shared -am test` | `erp-bridge-shared` | 903 | 0 | 0 | 0 |
| `./mvnw -pl sales -am test` | `erp-bridge-customer` | 547 | 0 | 0 | 0 |
| `./mvnw -pl sales -am test` | `erp-bridge-catalog` | 139 | 0 | 0 | 0 |
| `./mvnw -pl sales -am test` | `erp-bridge-sales` | 675 | 0 | 0 | 0 |
| `./mvnw -pl sales -am verify` | `erp-bridge-shared` (failsafe, IT) | 59 | 0 | 0 | 0 |
| `./mvnw -pl sales -am verify` | `erp-bridge-catalog` (failsafe, IT) | 34 | 0 | 0 | 0 |
| `./mvnw -pl sales -am verify` | `erp-bridge-sales` (failsafe, IT) | 36 | 0 | 0 | 0 |
| `./mvnw -pl app -am test` | `erp-bridge-app` | 23 | 0 | 0 | 0 |

Todos los comandos terminan en `BUILD SUCCESS`. Detalle del IT de `sales`:

```
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 -- in the physical exercise of Wingest (two digits)
[INFO] Tests run: 36, Failures: 0, Errors: 0, Skipped: 0
```

### Notas de implementación

- **Un punto de normalización por módulo dueño de sus tablas.** La conversión
  de `albfacca` / `albfacli` vive en
  `SalesNoteIdentificationMapper.toStoredExercise(...)` (infraestructura de
  `sales`), y la de la clave `newcontador` en
  `NewContadorEntityId.forSalesNote/forPurchaseNote` (infraestructura de
  `shared`). **No pueden ser la misma definición**: `shared` es el módulo base
  y no puede importar `sales` (ADR-002 §5). Lo que sí se garantiza es que
  **no hay una tercera copia**: ni el dominio ni la capa de aplicación la
  tienen (ADR-037 §2.4).
- **El adaptador perdió la maquinaria de reserva.** `exerciseNotations(...)`,
  `findHeader(...)` y `findBillingStatus(...)` **desaparecen** del gateway:
  cada búsqueda es una llamada única al repositorio con el ejercicio de dos
  dígitos.
- **La lectura ya no necesita el "ejercicio almacenado en la fila"**: todo
  vive en el espacio de dos dígitos, de modo que la consulta de las líneas usa
  el mismo valor normalizado que la consulta de la cabecera.
- **El camino de lectura informa de lo que el ERP guarda** (ADR-037 §2.5):
  la fila guarda `26`, así que el `Exercise` rehidratado vale `26` y **la
  respuesta del sync lleva `26`** aunque Datom haya enviado `2026`. Es la
  consecuencia explícita de la confrontación de campos de ADR-035 §2, y la
  asertan `SalesNoteEntityMapperTest`, `SyncSalesNoteUseCaseIT` y el smoke
  test de `app`.
- **El IT no puede probar la anchura de la columna.** Hibernate ignora
  `precision`/`scale` sobre un `Integer`, de modo que el DDL generado en el
  contenedor es `int`: el IT prueba la **forma que el bridge escribe** (26) y
  la resolución de las consultas, no el `numeric(2,0)` real. El desborde
  queda cerrado por la normalización, no por el test.
- **La columna `EJEFAC` queda fuera**: el bridge la escribe siempre a `0`
  ("no facturado"), de modo que no hay nada que normalizar ahí.

## Next step

Cerrado. No queda ninguna pregunta abierta para el propietario: la
representación física del ejercicio en Wingest (`numeric(2,0)`, dos dígitos
siempre) está decidida y aplicada en el único punto de normalización de cada
módulo.
