---
id: sales-note-commercial-agent
module: sales
title: "Incorporar el agente comercial (AgentName) a la cabecera del albarán SalesNote"
status: closed
updated: 2026-10-29
rf: RF-7
---

# Feature: sales-note-commercial-agent

## Objective

Incorporar el agente comercial del documento al agregado `SalesNote` de
`sales/note/domain/`, usando el VO transversal ya existente
`com.digalco.erp.shared.domain.valueobjects.name.AgentName`.

El agente comercial es **opcional**: un documento puede llegar sin agente
asignado (valor por defecto), y en ese caso el agregado no debe fallar.

## Problem

La cabecera del albarán (`SalesNote`) no modela el agente comercial. El VO
`AgentName` ya existe en `shared/` (usado hoy por `provider/`), pero `sales/`
no lo consume, de modo que el dato del agente se pierde entre Datom y el ERP
externo.

## Key decision — `Optional<AgentName>` como campo del agregado

El agregado expone el campo opcional como `Optional<AgentName>`, con el
mismo patrón que ya usa `SalesNoteLine` para `Optional<TariffCode>`:

| Superficie | Tipo | Motivo |
|---|---|---|
| Campo del agregado | `Optional<AgentName>` | El ausente y el vacío son el mismo estado de negocio ("sin agente"). |
| Constructor canónico (bypass, ADR-007) | `Optional<AgentName> commercialAgent` | La ruta de persistencia entrega siempre un `Optional`; el bypass tolera `null` y lo normaliza a `Optional.empty()`. |
| Factoría `create(...)` | `AgentName commercialAgent` (nullable) | La entrada del exterior es un VO opcional: `null` significa "sin agente". |
| Accessor | `Optional<AgentName> commercialAgent()` | Nunca devuelve `null`. |

El VO `AgentName` es transversal (`shared/`), por lo que `sales/` lo consume
como cualquier otro VO de `shared/` (ADR-005 §6, criterio de ≥ 2 consumidores).

### Reglas de normalización en `create(...)`

- `null` → `Optional.empty()` (sin agente).
- Instancia con `value()` `null` o `blank` → `Optional.empty()` (sin agente).
  `AgentName.create(...)` ya rechaza el blanco en la ruta validada; esta
  normalización cubre la ruta de bypass, donde un dato legacy vacío no debe
  tumbar el agregado.
- Instancia con valor → `Optional.of(agent)`.

Ninguna de las tres ramas lanza excepción: el agente comercial nunca es un
campo obligatorio del documento.

## Scope

**In:**

- `sales/.../note/domain/entities/SalesNote.java` — campo
  `commercialAgent`, constructor canónico, factoría `create(...)` y accessor
  `commercialAgent()`.
- `sales/src/test/.../note/domain/entities/SalesNoteTest.java` — call sites
  actualizados + dos tests nuevos (con agente explícito / sin agente).
- `sales/src/test/.../note/domain/entities/SalesNoteLinesIntegrityTest.java`
  — call site actualizado.

**Out (deferred):**

- Persistencia del agente en la cabecera (columna Wingest, `Entity → Domain`
  mapper): `sales/note/infrastructure/` todavía no tiene mapper de cabecera.
- Propagación a DTO / API: la capa de aplicación de `note` todavía no tiene
  DTO de cabecera.
- `equals`/`hashCode`: siguen cerrados sobre la clave de negocio
  (`exercise`, `series`, `number`); el agente comercial no forma parte de la
  identidad del documento.

## Constraints

- **ADR-007**: constructor canónico con cuerpo vacío (solo asignaciones) y
  factoría `create(...)` validada. Sin Lombok, sin `@Autowired`.
- **Código en inglés** (ADR-024): identificadores, comentarios y nombres de
  test en inglés. Sin Javadoc; solo comentarios `//` que expliquen un *por
  qué* no evidente.
- **TDD estricto** (`AGENTS.md` §5): red → verde → refactor, un test por
  comportamiento.
- **No tocar git**: el agente no ejecuta comandos Git en ninguna forma.
- **Anti-bucle de revisión**: una única verificación directa con Maven
  (`./mvnw -pl sales test`). Los avisos no bloqueantes se aceptan como
  follow-up.

## Task checklist

- [x] **T1** — Documento de feature creado y frontmatter normalizado.
- [x] **T2** — `SalesNote` incorpora el campo `Optional<AgentName>`
  `commercialAgent`, su constructor canónico, la factoría `create(...)` y el
  accessor `commercialAgent()`. (T2.1)
- [x] **T3** — `SalesNoteTest`: test rojo de creación con agente comercial
  explícito (`AgentName.create("DIGALCO")`). (T3.1)
- [x] **T4** — `SalesNoteTest`: test rojo de creación sin agente comercial
  (`null`), verificando `Optional.empty()`. (T4.1)
- [x] **T5** — Call sites actualizados: `SalesNoteTest` (5 call sites) y
  `SalesNoteLinesIntegrityTest` (1 call site). (T5.1)
- [x] **T6** — Verificación única: `./mvnw -pl sales test` en verde.

## Acceptance criteria

- [x] `SalesNote` expone `Optional<AgentName> commercialAgent()`, nunca `null`.
- [x] `SalesNote.create(...)` acepta `AgentName` nulo sin lanzar excepción.
- [x] El constructor canónico acepta `Optional<AgentName>` y `null`
  (bypass, ADR-007).
- [x] `SalesNoteTest` cubre creación con agente explícito y sin agente.
- [x] `./mvnw -pl sales test` compila y pasa al 100 %.
- [x] Ningún fichero fuera de `sales/` y `odd/` ha sido modificado.

## Applicable checks (per AGENTS.md §9)

- `./mvnw -pl sales test` (ejecución única, anti-bucle de revisión).

## TDD mode

Active. Mode: Strict TDD. Source: `AGENTS.md` §5. Runner: `./mvnw test`.

## Progress

- T1 done: documento creado con status `in-progress`.
- T2 done: `SalesNote` incorpora `Optional<AgentName> commercialAgent`. El
  constructor canónico (bypass) recibe `Optional<AgentName>` y normaliza
  `null` → `Optional.empty()`; la factoría `create(...)` recibe un
  `AgentName` nullable y lo resuelve con el helper privado
  `resolveCommercialAgent(AgentName)`, que devuelve `Optional.empty()` para
  `null`, valor `null` o valor en blanco, y `Optional.of(agent)` en el resto
  de los casos. El agente nunca lanza excepción.
- T3–T4 done: tres tests nuevos en `SalesNoteTest` — agente explícito
  (`AgentName.create("DIGALCO")`), sin agente (`null`) y agente de bypass con
  valor `null` (rama legacy en blanco). El tercero es una desviación
  aditiva sobre lo pedido: cubre la rama `blank`/`null` del helper.
- T5 done: 5 call sites en `SalesNoteTest` y 1 en `SalesNoteLinesIntegrityTest`
  actualizados. No hay más call sites de `SalesNote.create(...)` /
  `new SalesNote(...)` en el módulo `sales`.
- T6 done: `./mvnw -pl sales test` en verde.

## Verification evidence

- RED (worker, antes de la implementación): `cannot find symbol: method
  commercialAgent()` y `method create in class SalesNote cannot be applied to
  given types` — fallo de compilación esperado.
- GREEN (worker): `./mvnw -pl sales test` → `Tests run: 236, Failures: 0,
  Errors: 0, Skipped: 0` / `BUILD SUCCESS`.
- GREEN (verificación directa del padre, ejecución única): `./mvnw -pl sales
  test` → `Tests run: 236, Failures: 0, Errors: 0, Skipped: 0` /
  `BUILD SUCCESS` (1.764 s). `SalesNoteTest` pasó de 27 a 30 tests.
- Sin desviaciones de arquitectura: `ApplicationLayerDependencyTest` (guard de
  la capa `application`) en verde.

## Next step

Ninguno para este feature. Follow-ups diferidos (fuera de alcance): mapear
el agente comercial a la columna Wingest de la cabecera y propagarlo al DTO
de la nota cuando `sales/note/application/` incorpore el contrato de la
cabecera.

## Relevant files

- `sales/src/main/java/com/digalco/erp/sales/note/domain/entities/SalesNote.java` — modify (campo `commercialAgent` + accessor)
- `sales/src/test/java/com/digalco/erp/sales/note/domain/entities/SalesNoteTest.java` — modify (call sites + 2 tests)
- `sales/src/test/java/com/digalco/erp/sales/note/domain/entities/SalesNoteLinesIntegrityTest.java` — modify (call site)
- `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/name/AgentName.java` — read-only (VO transversal ya existente)
