---
id: sales-note-header-update-mutation
module: sales
title: "Mutación segura de la cabecera del albarán (`albfacca`) para la operación de actualización"
status: closed
updated: 2026-11-01
rf: RF-7
---

# Feature: sales-note-header-update-mutation

## Objective

Añadir la operación de **actualización** de la cabecera del albarán de venta en Wingest
(`albfacca`): un método `updateEntity` en la fachada `SalesNoteEntityMapper` que muta una
entidad JPA **ya persistida** con el contenido de un nuevo agregado `SalesNote`, sin recrear
la clave natural ni perder los invariantes de persistencia de la fila.

## Problem

Hoy sólo existe el camino de **creación**: `SalesNoteEntityMapper.toEntity(note, …)` construye
una entidad nueva y la escribe con los defaults del adaptador (`EJEFAC = NUMFAC = 0`,
`IDVENTA = 0`, clave natural `(CAN, EJEALB, NUMALB)` recién creada).

Una actualización necesita lo contrario: la fila ya existe en `albfacca` y **sólo** su
contenido de negocio cambia (fechas, condiciones comerciales, envío, referencias, configuración
fiscal, totales, importes en divisa). Si se reutiliza `toEntity` sobre la entidad existente:

- la clave natural se recrea (nuevo `SalesNoteEntityId`), con lo que la fila deja de ser la
  misma fila;
- `EJEFAC` / `NUMFAC` se pondrían a `0`, borrando el estado de facturación real de la fila
  (ADR-025: factura ⇔ `NUMFAC > 0`);
- `IDVENTA` se pondría a `0`, destruyendo el identificador interno que la propia fila ya
  tiene asignado.

Ninguna de esas tres cosas es una actualización: son pérdida de datos.

## Why

- El invariante de facturación (ADR-025) sólo es correcto si la actualización **no** toca
  `EJEFAC` / `NUMFAC`: un albarán ya facturado no puede dejar de estarlo porque Datom lo
  reenvió.
- `IDVENTA` es un identificador técnico interno de Wingest (ADR-026): lo asigna el ERP, no el
  bridge. Un update que lo resetee a `0` desvincula la fila de su historial de venta.
- La clave natural `(CAN, EJEALB, NUMALB)` identifica la fila: recrearla no es "actualizar",
  es borrar y crear otra.

## Scope

### In

- `SalesNoteEntityMapper.updateEntity(target, note, …)` con las tres sobrecargas que replica
  la convención de `toEntity` (sin código de forma de pago, con `String forpagCode`, con
  `PaymentMethodProjection`).
- Métodos `updateEntity` en los sub-mappers de grupo que participan en la actualización:
  auditoría, fechas, condiciones comerciales, envío, referencias, configuración fiscal,
  totales y divisa.
- Tests unitarios exhaustivos de `updateEntity` en `SalesNoteEntityMapperTest`.

### Out

- El gateway `WingestSalesNoteGateway` y su política de escritura/borrado de líneas.
- La rehidratación completa del agregado con líneas (trabajo del gateway).
- La escritura de las **líneas** (`albfacli`): aquí sólo se toca la cabecera.
- Cualquier ADR nuevo: las decisiones que se toman son la lectura de escritura de los invariantes
  ya documentados (ADR-025, ADR-026) y la convención de mappers ya cerrados en
  `sales-note-wingest-entity-mappers`.

## Constraints

- Java 25, Spring Boot 4.1, sin Lombok, sin Javadoc (ADR-024): identificadores, comentarios y
  nombres de test en inglés; sólo comentarios `//` que expliquen un *porqué*.
- Mappers estáticos: `final class` + constructor privado + métodos `static`.
- TDD estricto (skill `tdd-strict`): un test por comportamiento, RED → GREEN → REFACTOR, sin
  mocks del SUT, tests unitarios sin contexto de Spring.
- DRY: la escritura de un grupo que es idéntica en creación y actualización se extrae a un
  método privado compartido; no se duplica la lógica de mapeo.
- Sin cambios de comportamiento en el camino de creación: `toEntity` mantiene exactamente sus
  resultados actuales.

## Design decisions

| # | Decisión | Razonamiento |
|---|---|---|
| D1 | `updateEntity` muta la entidad recibida: no crea entidad ni clave nueva | La fila ya existe; su identidad (`@EmbeddedId`) es inmutable para la operación |
| D2 | La clave natural (`CAN`, `EJEALB`, `NUMALB`), el bloque de facturación (`EJEFAC`, `NUMFAC`) y `IDVENTA` **nunca** se escriben en una actualización | Son invariantes de persistencia: el estado de facturación y el identificador interno los posee la fila, no el agregado (ADR-025, ADR-026) |
| D3 | La identificación (`CODCLI`, `SERFAC`) no se actualiza | Cliente y serie identifican *a quién* pertenece el documento; reasignar el cliente de un albarán existente es una decisión de negocio, no una mutación de contenido |
| D4 | `FORPAG` sólo se escribe cuando el llamante resuelve un código no vacío; si no se resuelve, la columna **se conserva** | El código lo resuelve el gateway con la proyección del catálogo (ADR-028). Una resolución fallida no es una petición de borrar la forma de pago de la fila: destruirla sería peor que dejarla |
| D5 | `SEMANA` y `WEBNUM` sí se recalculan desde el nuevo agregado; el resto del bloque de auditoría se conserva | Son datos derivados del documento: dejarlos obsoletos tras cambiar las fechas o la referencia web dejaría la fila incoherente. `IDVENTA` y las constantes del adaptador (`CODUSU`, `CODOPE`, `COMUNICA`, `IMPPORMAN`) se conservan |
| D6 | Si el nuevo agregado no tiene detalles de envío, el bloque de envío se **limpia** a los defaults documentados (código postal vacío, transportista `0`, tracking vacío, peso `0`) | Un envío ausente es un dato, no una ausencia de dato: mantener los valores de la versión anterior dejaría un envío fantasma en la fila |
| D7 | Si el nuevo agregado no tiene divisa extranjera (EUR o `null`), las columnas `*div` se ponen a `null` (se limpian) | En creación las columnas nacen vacías; en actualización habría que limpiarlas explícitamente o la fila guardaría importes en divisa de una versión anterior del documento |
| D8 | El resto de grupos (fechas, configuración fiscal, totales, referencias, condiciones comerciales) se reescribe desde el agregado exactamente igual que en la creación | El contenido del documento es laprojection de la versión nueva; no hay estado residual que conservar |
| D9 | Cada sub-mapper expone `updateEntity` y delega la escritura común en un método privado compartido con `toEntity` | Evita duplicar la lógica de mapeo (DRY) y mantiene visible la diferencia real entre crear y actualizar |

## Column map — actualización de la cabecera (`albfacca`)

| Grupo | Columnas escritas en la actualización | Columnas preservadas |
|---|---|---|
| Clave natural | — | `CAN`, `EJEALB`, `NUMALB` (D2) |
| Identificación | — | `CODCLI`, `SERFAC` (D3) |
| Facturación | — | `EJEFAC`, `NUMFAC` (D2) |
| Auditoría | `SEMANA`, `WEBNUM` | `IDVENTA`, `CODUSU`, `USUARIO`, `CODOPE`, `COMUNICA`, `IMPPORMAN` (D2, D5) |
| Fechas | `FISCALB`, `FECENT`, `FECPED` | — |
| Condiciones comerciales | `FORPAG` (sólo si se resuelve), `TIPFAC`, `NUMPAG`, `PRIPAG`, `ENTPAG`, `DIAPAG1`, `DIAPAG2`, `TARCLI`, `CODREP` | — |
| Envío | `CODPOSENV`, `CODZONENV`, `USUPROP`, `FIRCLI4`, `CODTRA`, `TIPPOR`, `IMPPOR`, `TRACKING`, `WEBTRACKING`, `PESO` | — |
| Referencias | `SUPED`, `OBSERVA`, `OBSINT`, `ULTLIN` | — |
| Configuración fiscal | `REGIVA`, `IVAOBS`, `TPCIVA1..5`, `TPCREC1..5`, `ESIMPBAS1..4`, `CODDIV`, `ULTVAL` | — |
| Totales | `NETO`, `TOTCOS`, `IMPDESPRO`, `IMPBAS1..5`, `IMPIVA1..5`, `IMPREC1..5`, `TANIRPF`, `IMPBASIRPF`, `IMPIRPF`, `TOTFAC` | — |
| Divisa | `*div` cuando el documento tiene divisa extranjera; `null` cuando no la tiene (D7) | — |

## Task checklist

- [x] T1 — Feature document con las decisiones de diseño y el mapa de columnas.
- [x] T2 — RED: tests de `updateEntity` en `SalesNoteEntityMapperTest` (invariantes de
      persistencia + actualización de cada grupo).
- [x] T3 — GREEN: `SalesNoteEntityMapper.updateEntity` + métodos `updateEntity` de los
      sub-mappers de grupo.
- [x] T4 — Verificar: `./mvnw -pl sales test` en verde.
- [x] T5 — Evaluación de riesgo nativa (review declinado por el owner) y cierre del feature
      document.

## Acceptance criteria

- Una cabecera existente con `IDVENTA = 12345`, `NUMFAC = 54321` y `EJEFAC = 26` conserva
  **exactamente** esos valores tras `updateEntity`.
- La clave natural `(CAN, EJEALB, NUMALB)` no se recrea: la entidad conserva su clave.
- Fechas, importes, referencias, condiciones de pago y agente comercial se actualizan con los
  valores del nuevo `SalesNote`.
- `CODCLI` / `SERFAC` no se tocan.
- `FORPAG` se escribe con el código resuelto y se conserva cuando no se resuelve.
- El bloque de envío se limpia cuando el nuevo agregado no tiene detalles de envío.
- Las columnas `*div` se limpian cuando el nuevo agregado no tiene divisa extranjera.
- `sales` compila y la suite del módulo pasa, incluido `ApplicationLayerDependencyTest`.

## Applicable checks

- `./mvnw -pl sales test`

## Verification evidence

- RED observado por el writer: tras escribir los tests y antes de la producción,
  `./mvnw -pl sales test -Dtest=SalesNoteEntityMapperTest` falló con 15 errores de compilación
  (`cannot find symbol: method updateEntity(SalesNoteEntity, SalesNote, String)`), uno por
  cada comportamiento nuevo.
- GREEN observado por el padre: `./mvnw -pl sales test` → `Tests run: 492, Failures: 0,
  Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Incluye `SalesNoteEntityMapperTest` (85 casos, de
  los cuales 15 son del nuevo `@Nested UpdateEntity`) y el guard
  `ApplicationLayerDependencyTest` (6 casos).
- Relectura del diff por el padre: `updateEntity` no escribe `target.getId()`,
  `target.getBilling()` ni `target.getAudit().getIdventa()`; no existe método `updateEntity` en
  `SalesNoteBillingMapper` ni en `SalesNoteIdentificationMapper`. Cada sub-mapper de grupo
  tiene **un** método privado de escritura compartido por `toEntity` y `updateEntity`: no hay
  lógica de mapeo duplicada (D9).
- El camino de creación no cambia de comportamiento: los tests preexistentes de `toEntity`
  siguen en verde sin modificación.
- Revisión nativa (RDD): el preflight
  `gentle-ai review status --contract gentle-ai.review-integration/v2 --agent opencode --next-transition`
  devolvió el paso de `collect` de selección de untracked; se resolvió con
  `--untracked-scope=select --intended-untracked=odd/tasks/sales-note-header-update-mutation.md`
  y el inventario canónico `sha256:6b9205b…`. El START devolvió el envelope
  `gentle-ai.review-integration.consent/v3` (riesgo `high`, 12 ficheros / 707 líneas). El owner
  **declinó** la revisión de este candidato: se ejecutó la invocación de decline del proveedor
  exactamente una vez y se validó (`action: declined`, `consent: declined_this_candidate`,
  identidad de destino idéntica `sha256:8935ca8d…`). El STATUS posterior confirma
  `candidates: []`: no se creó registro de revisión ni se consumió autoridad, y las revisiones
  futuras siguen activas. Este candidato queda cubierto por la relectura estructural del padre,
  la evidencia de compilación y la suite de tests en verde.

## Progress

- 2026-11-01 — T1. Decisiones de diseño fijadas: la actualización es una mutación *en sitio* de
  la entidad existente, y la diferencia con la creación se concentra en tres invariantes
  (clave natural, facturación, `IDVENTA`) y en dos limpiezas (envío ausente, divisa
  extranjera ausente).
- 2026-11-01 — T2, T3. Ruta de ejecución: **delegated direct** (un writer acotado). Disparador
  de delegación: el cambio toca 9 ficheros de producción no triviales + 1 fichero de test, por
  encima del umbral de "2+ ficheros no triviales" del padre. El padre fijó el diseño (D1..D9,
  mapa de columnas y números de las fixtures) y el writer ejecutó el ciclo RED → GREEN dentro
  de las superficies de edición declaradas.
- 2026-11-01 — T3 (nota del writer, aceptada): `PaymentDays` del dominio está acotado a
  días 1..31, así que el día de pago 45 que se pidió en el brief **no es representable**; la
  fixture usa `PaymentDays.of(List.of(30))` → `DIAPAG1 = 30`. El intervalo de pago sí es 45
  (  `PaymentIntervalDays`, acotado 1..999) → `PRIPAG = 45`. El writer además señaló que las
  observaciones de la fixture nueva son distintas de las de la original para que el test de
  referencias no sea ciego.
- 2026-11-01 — T4. Suite del módulo en verde (492 tests).
- 2026-11-01 — T5. Revisión nativa declinada por el owner (envelope `consent/v3`, riesgo `high`),
  decline ejecutado una vez y validado, STATUS posterior con `candidates: []`. Feature document
  cerrado.

## Next step

- El gateway `WingestSalesNoteGateway` que cargue la fila debe ser el dueño de
  `(CAN, EJEALB, NUMALB)`: `updateEntity` nunca escribe la clave natural. Ese contrato queda
  pendiente de diseño cuando el gateway aterrice.
- Decisión pendiente del owner: `CODCLI` / `SERFAC` se preservan aunque el agregado traiga otro
  cliente (D3) — es decir, reasignar el cliente de un albarán existente sigue siendo una
  decisión de negocio, no una mutación de contenido.

## Relevant files

- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/mapper/SalesNoteEntityMapper.java`
  — fachada: `toEntity` / `toDomain` y la nueva `updateEntity`.
- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/mapper/<grupo>/` —
  sub-mappers por grupo `@Embeddable`.
- `sales/src/test/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/mapper/SalesNoteEntityMapperTest.java`
  — tests de la operación de actualización.
