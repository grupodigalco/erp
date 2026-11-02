---
id: sales-note-foreign-currency-zero-defaults
module: sales
title: "Cierre de R-EMB: las columnas de importe en divisa de `albfacca` persisten cero, nunca `null`"
status: closed
updated: 2026-11-02
rf: RF-7
---

# Feature: sales-note-foreign-currency-zero-defaults

## Objective

Corregir de raíz el riesgo **R-EMB** (deferred en
[`sales-note-wingest-gateway`](sales-note-wingest-gateway.md)): las columnas de importe en
divisa extranjera de `albfacca` (`TOTDIV`, `IMPBAS1DIV..5DIV`, `IMPIVA1DIV..5DIV`,
`IMPREC1DIV..5DIV`, `DESPRODIV`, `GASFINDIV`, `IMPPORDIV`, `PUNVERDIV`, `IMPIRPFDIV`,
`IBIRPFDIV`) se persisten **con valor `0`**, nunca con `null`, porque el DDL de Wingest las
declara `NOT NULL DEFAULT 0`.

## Problem

El mapper de la cabecera assumía que un albarán en EUR deja el grupo `@Embedded`
`foreignCurrency` íntegramente a `null` ("ausencia de divisa extranjera"). Esa asunción es
incorrecta para el DDL de Wingest:

- **El DDL no admite `null`** en las columnas de importe (`NOT NULL DEFAULT 0`).
- **Hibernate materializa un `@Embedded` como `null`** cuando todas sus columnas vienen a
  `null`, de modo que una fila escrita con nulos se relee con el grupo ausente.

De ahí el defecto: `SalesNoteForeignCurrencyMapper.clearForeignCurrency` escribía `null` en
las 22 columnas del grupo y no comprobaba que el grupo existiera, de modo que la fila
cargada desde la base de datos (grupo ausente) provocaba un `NullPointerException` en
cualquier actualización de un albarán en EUR. El adaptador lo esquivaba con una guarda
defensiva temporal (`WingestSalesNoteGateway.ensureForeignCurrencyGroup`) que **oculta el
defecto real en vez de cerrarlo**, y que además deja el grupo a `null` en memoria, con lo
que la fila guardada vuelve a llevar nulos a la base de datos.

La consecuencia real es doble:

1. `NullPointerException` en el write path de `update` sobre cualquier fila en EUR.
2. Escritura de `null` en columnas `NOT NULL` → violación de constraint en el DDL real.

## Scope

### In

- `sales/.../wingest/entity/SalesNoteEntityForeignCurrency.java` — las 22 columnas de
  importe pasan a `nullable = false` con valor por defecto `BigDecimal.ZERO`.
- `sales/.../wingest/mapper/currency/SalesNoteForeignCurrencyMapper.java` — escribe cero
  (nunca `null`) en el camino EUR y en la limpieza; tolera un grupo ausente y lo recrea;
  Concentra la regla de lectura del grupo.
- `sales/.../wingest/mapper/totals/SalesNoteTotalsMapper.java` y
  `sales/.../wingest/mapper/shipping/SalesNoteShippingMapper.java` — leen el grupo a
  través de la regla única del sub-mapper (la divisa del documento decide qué grupo es el
  dueño de los importes) y toleran un grupo ausente.
- `sales/.../wingest/gateway/WingestSalesNoteGateway.java` — se retira la guarda defensiva
  `ensureForeignCurrencyGroup`.
- Tests: `SalesNoteForeignCurrencyMapperTest` (nuevo), `SalesNoteEntityMapperTest`,
  `WingestSalesNoteGatewaySliceTest`.

### Out

- Verificar el DDL real de `albfacca` contra una instalación de Wingest (riesgo R-DDL /
  R-SER de `sales-note-wingest-gateway`, abierto).
- Cambiar el modelo de dominio de la divisa (`DocumentCurrency`) o el contrato del puerto.
- Migrar filas históricas de Wingest escritas con nulos por el adaptador: el DDL real no
  está verificado y la migración pertenece a Wingest, no al bridge.

## Constraints

- **Java 25**, sin Lombok, sin Javadoc (sólo comentarios `//` con un *porqué*).
- **TDD estricto**: test rojo antes del código de producción (skill `tdd-strict`).
- Código, identificadores y tests en **inglés** (ADR-024).
- **Sin commits**: el owner es el usuario (AGENTS.md §9). Ni `git add` ni `git commit`.

## Design decisions

1. **Cero, no `null`.** La ausencia de divisa extranjera se expresa con `0` en las
   columnas y con la **divisa del documento** (`CODDIV`/`ULTVAL`) como dato que dice si el
   documento está en EUR. Es la única lectura compatible con un DDL `NOT NULL`.

2. **La regla de lectura vive en el sub-mapper del grupo.** `SalesNoteForeignCurrencyMapper`
   es el dueño del grupo `foreignCurrency`: decide qué grupo (base o `*div`) contiene los
   importes del documento según la divisa, y los mappers de totales y de shipping leen a
   través de esa regla en lugar de duplicar el `currency != Currency.EUR`.

3. **El mapper tolera el grupo ausente.** Una fila heredada, escrita con nulos, se relee
   con el grupo a `null`: el mapper lo recrea con ceros en lugar de lanzar
   `NullPointerException`. Es la defensa que cierra R-EMB en el sitio donde el defecto
   vive; la guarda del adaptador era un parche en el consumidor equivocado.

4. **`nullable = false` en la entidad.** El modelo de persistencia refleja el DDL: una
   columna de importe de `albfacca` no admite `null`, y el estado por defecto de la
   entidad es cero.

## Acceptance criteria

- [x] `toEntity` de un albarán en EUR escribe `0` (no `null`) en las 22 columnas `*div`.
- [x] `updateEntity` de un albarán en EUR sobre una fila en divisa escribe `0` en las 22
      columnas `*div`.
- [x] `updateEntity` sobre una entidad cuyo grupo `foreignCurrency` es `null` recrea el
      grupo con ceros y no lanza `NullPointerException`.
- [x] El read path de un albarán en EUR toma los importes de las columnas base, nunca de
      las columnas `*div` (que valen cero).
- [x] `WingestSalesNoteGateway` no contiene ninguna guarda defensiva del grupo.
- [x] El slice sobre H2 persiste el grupo con ceros y lo relee sin `null`.

## Applicable checks

- `./mvnw -pl sales,app test` — unitarios + slice (H2, sin Docker) + contrato del selector.

## Verification evidence

- **RED observado** (`./mvnw -pl sales test -Dtest=SalesNoteForeignCurrencyMapperTest`,
  antes del código de producción): `Tests run: 5, Failures: 2, Errors: 2` —
  `to_entity_writes_zero_in_every_div_column_for_a_euro_note` (*Expecting actual not to be
  null*), `update_writes_zero_in_every_div_column_for_a_euro_note` (*Expecting actual not to
  be null*), `update_recreates_the_absent_group_with_zeros_for_a_euro_note` y
  `update_recreates_the_absent_group_and_writes_the_amounts_for_a_usd_note`
  (`NullPointerException` sobre `target.setTotdiv(...)` porque el grupo era `null`).
- **GREEN**: `./mvnw -pl sales test` → `Tests run: 519, Failures: 0, Errors: 0, Skipped: 0`
  (test nuevo 8/8, slice 5/5, `SalesNoteEntityMapperTest` 85/85). `./mvnw -pl sales,app test`
  → `sales` 519 en verde y `app` 19 en verde con 1 skip (el
  `ErpBridgeApplicationSmokeTest` preexistente, `@Disabled`).
- **Entidad**: las 22 columnas `*div` quedan con `nullable = false` y valor por defecto
  `BigDecimal.ZERO`; el comentario de clase ya no afirma que `null` signifique "sin divisa
  extranjera".
- **Mapper**: `toEntity` y `updateEntity` escriben `SalesNoteDefaults.zero(AMOUNT_SCALE)` en
  las 22 columnas cuando el documento no tiene divisa extranjera, y `groupOf(entity)`
  recrea el grupo ausente con ceros (el mapper es el dueño del grupo).
- **Read path**: la regla "qué grupo es el dueño de los importes" vive ahora en
  `SalesNoteForeignCurrencyMapper.toDomainAmount(currency, baseAmount, foreignAmount)`;
  `SalesNoteTotalsMapper` y `SalesNoteShippingMapper` la usan y leen el grupo de forma
  null-safe (una fila heredada escrita con nulos vuelve sin grupo).
- **Gateway**: `ensureForeignCurrencyGroup` y su llamada eliminados; no queda ninguna
  guarda defensiva del grupo en el adaptador.
- **Slice (H2)**: alta de un albarán en EUR persiste ceros en las columnas `*div`; alta de
  un albarán en USD persiste los importes del documento; pasar de USD a EUR escribe ceros
  y no lanza `NullPointerException`.
- **Revisión nativa (RDD activo)**: el `STATUS` preflight clasificó el candidato como
  `medium` (10 ficheros, 842 líneas) y devolvió el envelope de consentimiento
  `gentle-ai.review-integration.consent/v3`. **Declinado** por instrucción del propietario
  de la tarea: `action: "declined"`, `consent: "declined_this_candidate"`,
  `target_identity` coincidente (`sha256:3471709…`), sin lineage ni registro creado, y sin
  tocar el interruptor global de RDD.

## Progress

- [x] T1 — tests (RED) del sub-mapper de divisa, del mapper raíz y del slice.
- [x] T2 — `SalesNoteEntityForeignCurrency` con `nullable = false` y valor por defecto cero.
- [x] T3 — `SalesNoteForeignCurrencyMapper` escribe cero y recrea el grupo ausente.
- [x] T4 — regla de lectura única en el sub-mapper, usada por totales y shipping.
- [x] T5 — retirada de la guarda defensiva del gateway.
- [x] T6 — verificación con `./mvnw -pl sales,app test`.

## Route

**Delegated direct**: un escritor acotado. La implementación toca 5 ficheros de producción
no triviales (entidad, sub-mapper de divisa, mapper de totales, mapper de shipping, gateway)
más sus tests: el *writer trigger* del ODD (≥ 2 ficheros no triviales) dispara la
delegación. La exploración previa (el grupo `@Embedded`, sus columnas, el write path y el
read path) la hizo el padre y va en el encargo del escritor.

## Pending

- El cambio **queda sin commitear**: el owner es el usuario (AGENTS.md §9). Ningún `git add`
  ni `git commit` lo hizo el agente.
- `R-DDL` / `R-SER` siguen abiertos: el mapa de columnas de `albfacca` no está verificado
  contra el DDL real de Wingest, y este cambio asume el `NOT NULL DEFAULT 0` declarado por
  el owner para las columnas de importe en divisa.

## Next step

- Verificar el DDL real de `albfacca` (`NOT NULL DEFAULT 0` en las columnas `*div`) antes
  de la primera escritura contra una instalación de Wingest (riesgos R-DDL / R-SER).
