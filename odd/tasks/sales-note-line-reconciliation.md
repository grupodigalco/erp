---
id: sales-note-line-reconciliation
module: sales
title: "Asignación real de IDLINEA por bloque atómico y reconciliación posicional de las líneas de albarán por NUMLIN"
status: closed
updated: 2026-11-02
rf: RF-7
---

# Feature: sales-note-line-reconciliation

## Objective

Cerrar la deuda **R-CTR / IDLINEA** que [`sales-note-counters-header`](sales-note-counters-header.md)
dejó explícitamente pendiente, y sustituir la reescritura ciega de las líneas del albarán por una
**reconciliación posicional** por número de línea (`NUMLIN`):

- `WingestCounterService` reserva **un bloque de IDs de línea** con una única operación atómica
  (`+N` sobre `newcontador`), y devuelve la secuencia correlativa reservada.
- `WingestSalesNoteGateway.create` asigna ese bloque a las líneas del albarán, uno a uno.
- `WingestSalesNoteGateway.update` reconcilia: borra las líneas que desaparecen, reescribe las que
  se conservan **preservando `IDRECNO` e `IDLINEA`** y reserva un único bloque para las nuevas.

## Problem

Hoy el adaptador Wingest del albarán:

- Escribe `IDLINEA = 0` en **todas** las líneas (constante `LINE_COUNTER` del mapper): la columna
  no transporta información y Wingest no puede correlacionar las líneas entre documentos.
- En `update` borra **todas** las líneas del albarán (`deleteByCanAndEjealbAndNumalb`) y reinserta
  el conjunto nuevo. Es un borrado masivo ciego: destruye `IDRECNO` (PK identity) e `IDLINEA` de
  las filas que sobreviven, genera huecos de identity y borra filas que no têm nada que ver con
  el cambio (una rectificación de precio recrea la línea entera).
- No existe ninguna reserva en bloque: cada línea nueva tendría que pedir su identificador de una
  en una, lo que multiplica las escrituras del contador por el número de líneas.

## Why

`IDLINEA` es la clave interna de línea de Wingest (ADR-026 §3.3 la dejó fuera de alcance). Sin un
identificador real, el ERP externo no puede referenciar las líneas del albarán, y la reescritura
ciega impide que una rectificación preserve la identidad de la línea que rectifica.

La reconciliación posicional es la única estrategia que conserva a la vez las dos cosas que
Wingest necesita: **la identidad de la línea que sobrevive** (`IDRECNO` + `IDLINEA`) y **el
contenido exacto del conjunto de líneas que envía Datom**.

## Scope

### In

- `shared/…/wingest/counter/`:
  - `NewContadorEntityId.forLineId()` — clave `("ZZ", 99, "IDLINEA")` de la secuencia técnica.
  - `WingestNewContadorJpaRepository.incrementBy(id, count, modifiedBy)` — `+count` en un único
    `UPDATE`.
  - `WingestCounterService.nextLineIds(modifiedBy, count)` — reserva el bloque y devuelve la
    secuencia correlativa.
- `sales/…/wingest/mapper/line/SalesNoteLineIdentificationMapper`: se retira la constante
  `LINE_COUNTER = 0`; el `idlinea` a persistir llega como parámetro.
- `sales/…/wingest/mapper/SalesNoteLineEntityMapper`: `toEntity(line, note, idlinea)`.
- `sales/…/wingest/gateway/WingestSalesNoteGateway`: reserva del bloque en `create` y
  reconciliación posicional en `update`.
- `sales/…/wingest/repository/WingestSalesNoteLineJpaRepository`: se retira el borrado masivo
  `deleteByCanAndEjealbAndNumalb`, que queda sin uso.
- Tests: unitarios del contador (`shared`), unitarios del adaptador (`sales`), slice
  `@DataJpaTest` del adaptador (`sales`) e IT del contador contra SQL Server real (`shared`).

### Out

- El **modelo de error del puerto** (`R-ERR`): `create`/`update` siguen devolviendo `void`.
- La **numeración histórica**: las filas escritas antes de esta feature siguen con `IDLINEA = 0`;
  la reconciliación preserva el `IDLINEA` original de cada línea, no lo reasigna.
- El **DDL real** de `newcontador` y de `albfacli` (R-DDL / R-SER / R-ID heredados).
- Cualquier cambio en `application/`, `domain/` o en el contrato HTTP con Datom.

## Constraints

- **Java 25, Spring Boot 4.1, sin Lombok, sin Javadoc** (AGENTS.md §1, §3).
- **ADR-024**: identificadores, comentarios y tests en inglés.
- **ADR-026**: `IDLINEA` es una secuencia técnica interna de Wingest → se **asigna** (`nextLineIds`),
  nunca se avanza con un número que envíe Datom. La familia A (`NUMALBCLI`) no se toca.
- **ADR-025**: `IDVENTA` sigue sin ser señal de facturación; `IDLINEA` no participa del estado de
  facturación del albarán.
- **Atomicidad**: el contador se reserva dentro de la transacción del gateway (`REQUIRED`), así que
  un fallo de la cabecera deshace también la reserva del bloque.
- **Skill `tdd-strict`**: un test por comportamiento, RED → GREEN → REFACTOR, mocks sólo de
  dependencias externas.

## Design decisions

| # | Decisión | Razonamiento |
|---|---|---|
| D1 | La clave del contador de líneas es `("ZZ", 99, "IDLINEA")` | `IDLINEA` es un identificador técnico interno de Wingest, no un número que envíe Datom: pertenece a la familia B de ADR-026 y sigue el precedente de `IDVENTA` / `IDCOMPRA` / `IDENVLIN` / `ACUENREL` (`ZZ`, `99`). |
| D2 | `nextLineIds(modifiedBy, count)` devuelve `List<Long>` | El contador es `numeric(19,0)`; el narrowing a `int` (tipo de la columna `IDLINEA`) ocurre en el adaptador, que es quien conoce la columna. `count <= 0` devuelve una lista vacía **sin tocar la base de datos**. |
| D3 | La reserva es **un** `UPDATE` (`numero = numero + count`) más la lectura del valor resultante | El bloque reservado es `[valor - count + 1, valor]`. Es la extensión del patrón `increment` de ADR-026 al caso por lotes: una sola escritura atómica para las N líneas. |
| D4 | El `idlinea` es un parámetro del mapper, no una constante | La columna deja de ser decorativa: `create` y `update` escriben el identificador que el contador ha reservado. |
| D5 | La reconciliación empareja por `NUMLIN` | El número de línea es la clave posicional estable del agregado (`SalesNote` garantiza que no hay números de línea duplicados), y es lo que Datom conoce. |
| D6 | La fila conservada se **reescribe** conservando `IDRECNO` e `IDLINEA` | La reescritura conserva la semántica del borrado+inserción (una columna que el mapper no escribe vuelve al valor por defecto en lugar de conservar un valor obsoleto) y, a la vez, preserva la identidad de la línea. `IDRECNO` e `IDLINEA` son los dos identificadores que la fila tenía. |
| D7 | Las líneas eliminadas se borran por su `IDRECNO`, no en bloque | El borrado masivo por `(can, ejealb, numalb)` es exactamente lo que se quiere eliminar: destruye filas que sobreviven. `JpaRepository.deleteAll` borra las filas concretas. |
| D8 | `ULTLIN` lo sigue escribiendo el mapper de la cabecera | Decisión D12 de `sales-note-wingest-gateway`: el número de líneas del agregado es la única fuente de verdad. `update` no lo escribe a mano. |

## Tasks

| # | Tarea | Ruta | Estado |
|---|---|---|---|
| T1 | Reserva en bloque del contador de líneas | `shared` | ✅ |
| T2 | El mapper de líneas acepta el `idlinea` | `sales` | ✅ |
| T3 | Reconciliación posicional en el gateway | `sales` | ✅ |
| T4 | Cobertura de tests (unitarios, slice e IT) | `shared`, `sales` | ✅ |
| T5 | Documentación (ADR + índice de ODD) | `docs` | ✅ |

## Verification

| Comando | Resultado |
|---|---|
| `./mvnw -pl shared,sales,app test` | `BUILD SUCCESS` — shared 874, sales 530, app 19 (1 skipped, preexistente) |
| `./mvnw -pl shared verify` | `BUILD SUCCESS` — 53 IT contra SQL Server real (`WingestCounterServiceIT`: 11 tests) |

## Progress

- 2026-11-02 — **T1 (RED → GREEN).** `WingestCounterServiceTest` exige `nextLineIds()`: bloque
  correlativo, avance de `+count`, clave `IDLINEA` creada si falta, lista vacía sin tocar la base
  de datos para `count <= 0` y fallo explícito si el `UPDATE` no afecta filas. RED: la API no
  existe (error de compilación). GREEN: `NewContadorEntityId.forLineId()` (`("ZZ", 99,
  "IDLINEA")`), `WingestNewContadorJpaRepository.incrementBy` (`numero = numero + :count`) y
  `WingestCounterService.nextLineIds(modifiedBy, count)`.
- 2026-11-02 — **T2 (RED → GREEN).** `SalesNoteLineEntityMapperTest` exige que `IDLINEA` escriba
  el identificador reservado (antes escribía `0`). RED: la firma `toEntity(line, note, idlinea)`
  no existe. GREEN: `SalesNoteLineIdentificationMapper.toEntity(entity, line, note, idlinea)`
  —se retira la constante `LINE_COUNTER`— y `SalesNoteLineEntityMapper.toEntity(line, note,
  idlinea)`. `lineNumber(line)` pasa a ser público: es la clave con la que el gateway empareja las
  líneas y con la que el mapper escribe `NUMLIN`.
- 2026-11-02 — **T3 (RED → GREEN).** `WingestSalesNoteGatewayTest` exige: el alta reserva **un**
  bloque de N identificadores; la actualización reserva **un** bloque de K (las líneas nuevas) y
  **ninguno** cuando no hay líneas nuevas; la línea que sobrevive conserva `IDRECNO` e `IDLINEA`;
  sólo se borran las líneas que la nota ya no trae. RED: el gateway no reserva ni reconcilía.
  GREEN: `reconcileLines` + `removedLines` / `addedLines` / `reconciledLines`, y
  `reserveLineIds` (narrowing `Long` → `int` con `Math.toIntExact`).
- 2026-11-02 — **T4.** Slice (`@DataJpaTest`): la línea que sobrevive conserva `idrecno` e
  `idlinea` tras la reescritura, su contenido se reescribe y la línea añadida recibe un `idlinea`
  nuevo. IT del contador contra SQL Server real: el bloque es correlativo y el contador avanza
  `+count`.
- 2026-11-02 — **T5.** ADR-029 (`docs/architecture/adr/`), fila del índice `odd/README.md`, fila
  del índice de ADRs de `AGENTS.md` §7, y cierre de las deudas R-CTR / R-ID / D11 en
  `sales-note-wingest-gateway` y `sales-note-counters-header`.
- 2026-11-02 — **Limpieza.** `WingestSalesNoteLineJpaRepository.deleteByCanAndEjealbAndNumalb` se
  retira: el borrado masivo ciego es exactamente lo que esta feature elimina. Sus dos tests de
  slice se retiran con él.
- 2026-11-02 — **Revisión nativa.** `gentle-ai review assess` clasificó el candidato como
  `medium`; el consentimiento se respondió **`declined`** (`consent: declined_this_candidate`,
  `target_identity` coincidente), por instrucción del owner. No se creó registro de revisión: el
  candidato se entrega bajo la política ordinaria del repositorio.
- 2026-11-02 — **Sin commits.** El owner prohibió `git add` y `git commit` en esta sesión, así que
  los work-unit commits que el flujo ODD prescribe quedan pendientes: el árbol de trabajo está
  limpio de índice pero con 17 ficheros modificados y 2 nuevos sin seguimiento.

## Deviaciones del enunciado

| Enunciado | Implementación | Por qué |
|---|---|---|
| `nextLineIds(String companyCode, int count)` | `nextLineIds(String modifiedBy, int count)` | En este repositorio `"TML"` es `SalesNoteDefaults.USER_CODE`: el actor que sella `MODIFICADOPOR` de la fila del contador, no el código de compañía. La compañía de la secuencia la fija la clave (`"ZZ"`, `99`), igual que las demás secuencias técnicas de ADR-026. La llamada queda `nextLineIds("TML", N)`, como pide el enunciado. |
| `List<Long>` o `List<Integer>` | `List<Long>` en el contador, `List<Integer>` en el adaptador | El contador es `numeric(19,0)`; la columna `IDLINEA` es `int`. El narrowing ocurre en el adaptador, que es quien conoce la columna (`Math.toIntExact`: un contador corrupto falla en voz alta en lugar de truncar). |
| `references.ultlin` actualizado en el gateway | Lo sigue escribiendo `SalesNoteReferencesMapper` | Decisión D12 de `sales-note-wingest-gateway`: el número de líneas del agregado es la única fuente de verdad; duplicarlo en el gateway abriría dos fuentes. El resultado es el mismo: `ULTLIN == note.lines().size()`. |
| Las líneas a actualizar "se mutan" | Se reescriben conservando `IDRECNO` e `IDLINEA` | La reescritura conserva la semántica del borrado + inserción (una columna que el mapper no escribe vuelve al valor por defecto, no a un valor obsoleto) y, a la vez, conserva la identidad de la línea. El resultado observable es el que pide el enunciado. |
