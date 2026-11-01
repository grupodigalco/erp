---
id: commercial-agent-codrep-mapping
module: sales
title: "Resolver el agente comercial contra la columna CODREP (catálogo canónico en shared)"
status: closed
updated: 2026-11-01
rf: RF-7
---

# Feature: commercial-agent-codrep-mapping

## Objective

Que el agente comercial del albarán (`SalesNote.commercialAgent()`) sobreviva al
round trip contra el ERP externo, usando **el mismo catálogo de agentes y los
mismos códigos** que ya usa el módulo `customer`, y dejando el catálogo en una
única fuente de verdad compartida.

## Problem

Hoy el módulo `sales` escribe `CODREP` con una constante fija
(`SalesNoteDefaults.REPRESENTATIVE_CODE = 4`) en la cabecera y en la línea, y
además la entidad de la cabecera y la de la línea la fijan por constructor.
Consecuencia: el agente comercial que Datom envía en `commercialAgent` se
pierde al escribir y nunca vuelve al leer
(`SalesNoteEntityMapper.toDomain` devuelve `Optional.empty()` con el
comentario *"the header does not store the commercial agent"*, que ya es
falso: la cabecera sí tiene `CODREP`).

El módulo `customer` ya resuelve ese dato correctamente
(`AgentColumnTranslator.toColumn(AgentName)` → `WingestAgentCode`), pero el
catálogo vive dentro de `customer/`, así que `sales` no puede reutilizarlo
sin crear una dependencia de módulo prohibida (`sales` → `customer`).

## Key decision — el catálogo de agentes es canónico en `shared/`

`ADR-021` fija que las utilidades de mapeo Wingest transversales viven
canónicamente en `shared/infrastructure/`. `WingestAgentCode` y
`AgentColumnTranslator` pasan a
`shared/infrastructure/erp/wingest/commercial/`, junto a
`BillingTypeColumnTranslator` y `CommercialReadDefaults`.

| Superficie | Antes | Ahora |
|---|---|---|
| `WingestAgentCode` | `customer/.../mapper/commercial/` | `shared/.../infrastructure/erp/wingest/commercial/` |
| `AgentColumnTranslator` | `customer/.../mapper/commercial/` | `shared/.../infrastructure/erp/wingest/commercial/` |
| Consumidores | `customer` | `customer` + `sales` |

`customer` no cambia de comportamiento: solo actualiza los imports (y sus
tests se mudan a `shared`).

## Key decision — resolución simétrica del código de representante

`CODREP` se resuelve en las dos direcciones con el mismo catálogo:

| Dirección | Regla | Resultado |
|---|---|---|
| Dominio → Entidad | `AgentColumnTranslator.toColumn(AgentName)` | Nombre del catálogo (case-insensitive) → código; nombre ausente o fuera del catálogo → `WingestAgentCode.NONE.code()` (`4`) |
| Entidad → Dominio | `AgentColumnTranslator.toDomain(Integer)` | Código del catálogo → nombre canónico; `null`, `NONE` (`4`) o código desconocido → `Optional.empty()` |

El nombre canónico de la resolución inversa es el del enum
(`DIGALCO`, `ZOCA`, `DIGAMAC`, `PROST`), de modo que el round trip
`toDomain(toColumn(nombre))` es estable.

`NONE` significa "sin agente": en la lectura produce ausencia, nunca un
nombre vacío ni una excepción. Un `CODREP` desconocido en el ERP (un agente
que el catálogo no conoce) también produce ausencia: la lectura no inventa
agentes.

## Scope

**In:**

- `shared/.../infrastructure/erp/wingest/commercial/WingestAgentCode.java` —
  nueva ubicación canónica + resolución inversa por código.
- `shared/.../infrastructure/erp/wingest/commercial/AgentColumnTranslator.java`
  — nueva ubicación canónica + `toDomain(Integer)`.
- `shared/src/test/.../commercial/` — tests de ambas clases (migrados de
  `customer`).
- `customer/.../mapper/commercial/{WingestAgentCode,AgentColumnTranslator}.java`
  — borrados (contenido movido a `shared`).
- `customer/.../mapper/commercial/CommercialMapper.java`,
  `customer/.../entity/CustomerEntityCommercial.java` y sus tests — imports
  actualizados. **Sin cambio de comportamiento**.
- `sales/.../mapper/commercial/SalesNoteCommercialConditionsMapper.java` —
  `CODREP` desde el agente del dominio + `toDomainCommercialAgent(...)`.
- `sales/.../mapper/line/SalesNoteLineHeaderDataMapper.java` — `CODREP` desde
  el agente del dominio + `toDomainCommercialAgent(...)` (la línea guarda una
  copia desnormalizada del agente de su cabecera).
- `sales/.../mapper/SalesNoteEntityMapper.java` — hidrata el agente de la
  cabecera en lugar de `Optional.empty()`.
- `sales/.../entity/SalesNoteEntityCommercialConditions.java` y
  `sales/.../entity/SalesNoteLineEntityHeaderData.java` — el default del
  constructor pasa a ser `WingestAgentCode.NONE.code()` (fuente única).
- `sales/.../mapper/SalesNoteDefaults.java` — se elimina
  `REPRESENTATIVE_CODE`.
- Tests de `sales` (cabecera, línea y round trip).

**Out (deferred):**

- La lectura de albaranes desde el ERP sigue sin adaptador de gateway
  (`ErpSalesNoteGateway` es solo el port): los métodos de lectura quedan
  preparados y testeados como contrato de mapper.
- `provider` sigue escribiendo `CODREP` con su propio valor: el módulo
  `provider` no tiene columna `CODREP` mapeada y queda fuera de alcance.
- La ruta de lectura de `customer` y `provider` sigue devolviendo el agente
  ausente (no hay fuente de nombre en su lectura); este cambio no las toca.

## Constraints

- **ADR-021**: las utilidades Wingest transversales viven en
  `shared/infrastructure/`.
- **ADR-027**: la decisión de esta feature queda registrada en
  `docs/architecture/adr/ADR-027-resolucion-agente-comercial-codrep.md`
  (hogar canónico del catálogo en `shared/` y resolución simétrica de
  `CODREP`).
- **ADR-024**: identificadores, comentarios y nombres de test en inglés. Sin
  Javadoc; solo comentarios `//` que expliquen un *por qué* no evidente.
- **ADR-007**: nada de validación en el mapper; el VO `AgentName` es el que
  valida.
- **TDD estricto** (`AGENTS.md` §5`, skill `tdd-strict`): rojo → verde →
  refactor, un test por comportamiento, nombres de test con forma de
  comportamiento.
- **No commits**: el agente no ejecuta comandos Git en ninguna forma
  (`AGENTS.md` §9); la revisión nativa, si se ofrece, se declina.

## Task checklist

- [x] **T1** — `shared`: test rojo de la resolución inversa
  (`AgentColumnTranslator.toDomain`, `WingestAgentCode.ofCode`).
- [x] **T2** — `shared`: implementación mínima hasta verde (catálogo canónico
  movido desde `customer` + resolución inversa).
- [x] **T3** — `customer`: imports actualizados, clases y tests antiguos
  borrados, tests del catálogo mudados a `shared`; `./mvnw -pl customer test`
  en verde.
- [x] **T4** — `sales`: test rojo del mapeo `CODREP` en cabecera (agente
  explícito y agente ausente).
- [x] **T5** — `sales`: test rojo del mapeo `CODREP` en línea.
- [x] **T6** — `sales`: test rojo de la hidratación `Entity → Domain` de la
  cabecera y de la línea.
- [x] **T7** — `sales`: implementación hasta verde; se elimina
  `SalesNoteDefaults.REPRESENTATIVE_CODE`.
- [x] **T8** — Verificación: `./mvnw -pl shared,customer,sales test` en
  verde.

## Applicable checks

- `./mvnw -pl shared,customer,sales test` (unit + slice; sin ITs).

## TDD mode

Active. Mode: Strict TDD. Source: `AGENTS.md` §5. Runner: `./mvnw test`.

## Route

Delegated direct (writer): el cambio toca más de dos ficheros no triviales en
tres módulos y exige un ciclo rojo → verde por capa.

## Progress

- **T1–T2 (rojo → verde en `shared`)** — el catálogo canónico se creó en
  `shared/infrastructure/erp/wingest/commercial/` (contenido movido desde
  `customer`, no copiado) y se le añadió la resolución inversa
  (`WingestAgentCode.ofCode`, `WingestAgentCode.agentName`,
  `AgentColumnTranslator.toDomain`). Los tests del catálogo se mudaron a
  `shared/src/test/.../commercial/` conservando todas las aserciones
  anteriores y añadiendo las de la resolución inversa y el round trip.
- **T3 (`customer`)** — clases y tests antiguos borrados; imports actualizados
  en `CommercialMapper`, `CustomerEntityCommercial`, `CustomerEntityMother` y
  `CommercialMapperTest`. **Sin cambio de comportamiento**: la escritura sigue
  usando `AgentColumnTranslator.toColumn(commercial.agent())` y la lectura sigue
  devolviendo el agente ausente.
- **T4–T7 (rojo → verde en `sales`)** — `CODREP` de la cabecera y de la línea
  se escribe desde `note.commercialAgent()`; la hidratación inversa se expone
  en `SalesNoteCommercialConditionsMapper.toDomainCommercialAgent(...)` y
  `SalesNoteLineHeaderDataMapper.toDomainCommercialAgent(...)`;
  `SalesNoteEntityMapper.toDomain` hidrata el agente de la cabecera; se
  eliminó `SalesNoteDefaults.REPRESENTATIVE_CODE`; y el default del
  constructor de ambas entidades pasa a ser `WingestAgentCode.NONE.code()`
  (la línea deja de caer en `0`).
- **T8** — verificación en verde de `shared`, `customer` y `sales`.

## Verification evidence

### Rojo 1 — `shared` (resolución inversa)

`./mvnw -pl shared -am test -Dtest='WingestAgentCodeTest,AgentColumnTranslatorTest'`

```
[ERROR] COMPILATION ERROR :
[ERROR] .../shared/src/test/java/.../commercial/AgentColumnTranslatorTest.java:[14,63] package WingestAgentCode does not exist
[ERROR] .../shared/src/test/java/.../commercial/WingestAgentCodeTest.java:[15,36] package WingestAgentCode does not exist
[ERROR] .../shared/src/test/java/.../commercial/WingestAgentCodeTest.java:[30,20] cannot find symbol
[INFO] BUILD FAILURE
```

El catálogo todavía no existía en `shared`: los tests nuevos no tenían
against implícito.

### Verde 1 — `shared`

`./mvnw -pl shared -am test -Dtest='WingestAgentCodeTest,AgentColumnTranslatorTest'`

```
[INFO] Tests run: 17, Failures: 0, Errors: 0, Skipped: 0 -- in AgentColumnTranslator (agent ↔ codrep)
[INFO] Tests run: 11, Failures: 0, Errors: 0, Skipped: 0 -- in WingestAgentCode (agent catalogue + the CODREP default)
[INFO] Tests run: 28, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

### Verde 2 — `customer` (migración sin cambio de comportamiento)

`./mvnw -pl shared,customer -am test`

```
[INFO] ERP Bridge Shared .................................. SUCCESS [  4.909 s]
[INFO] ERP Bridge Customer ................................ SUCCESS [  5.528 s]
[INFO] BUILD SUCCESS
```

### Rojo 2 — `sales` (escritura e hidratación del agente)

`./mvnw -pl sales -am test -Dtest='SalesNoteEntityMapperTest,SalesNoteLineEntityMapperTest'`

```
[ERROR] .../SalesNoteEntityMapperTest.java:[682,59] cannot find symbol
[ERROR]   symbol:   method toDomainCommercialAgent(com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity)
[ERROR]   location: class com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.commercial.SalesNoteCommercialConditionsMapper
[ERROR] .../SalesNoteLineEntityMapperTest.java:[460,53] cannot find symbol
[ERROR]   symbol:   method toDomainCommercialAgent(com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity)
[ERROR]   location: class com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line.SalesNoteLineHeaderDataMapper
[INFO] BUILD FAILURE
```

La resolución inversa no existía todavía en `sales`.

### Verde 3 — `sales` (foco)

`./mvnw -pl sales -am test -Dtest='SalesNoteEntityMapperTest,SalesNoteLineEntityMapperTest'`

```
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0 -- in toEntity: the commercial agent
[INFO] Tests run: 13, Failures: 0, Errors: 0, Skipped: 0 -- in toDomain: the header rehydrated into the aggregate
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0 -- in toEntity: the header data group
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0 -- in toDomain: the commercial agent of the line
[INFO] Tests run: 117, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

### Verde final — la verificación completa

`./mvnw -pl shared,customer,sales -am test`

```
[INFO] Building ERP Bridge Test Support 0.1.0-SNAPSHOT                          [2/5]
[INFO] Tests run: 21, Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Shared 0.1.0-SNAPSHOT                              [3/5]
[INFO] Tests run: 839, Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Customer 0.1.0-SNAPSHOT                            [4/5]
[INFO] Tests run: 565, Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Sales 0.1.0-SNAPSHOT                               [5/5]
[INFO] Tests run: 447, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

Sin fallos ambientales: ni una prueba ajena al cambio falló en ningún
momento.

## Delivery

- **Commit**: `2a884ca` — `feat(sales): promote WingestAgentCode to shared, map CODREP symmetrically and record ADR-027`
  (ejecutado por el usuario; el agente no ejecuta comandos Git, `AGENTS.md` §9).
- **Sin commit automático**: el usuario conserva la política de no commits
  directos (`AGENTS.md` §9); el trabajo se entregó en el árbol de trabajo y el
  commit lo hizo el owner.
- **Revisión nativa**: el interruptor de receipt-driven development está `on`
  (por defecto, sin decisión explícita). El candidato se preflightó, se
  seleccionó la población untracked (los 5 ficheros nuevos) y el envelope de
  consentimiento se **declinó** para este candidato
  (`action: declined`, `consent: declined_this_candidate`). No se creó
  registro de revisión y las revisiones futuras siguen activas. El
  interruptor global **no** se tocó.
- La entrega (commit, push, PR) sigue siendo una decisión del usuario bajo la
  política ordinaria del repositorio.

## Next step

Ninguno: la feature queda cerrada. Los puntos diferidos de la sección
*Scope → Out* siguen abiertos para sus propias features (adaptador de lectura
de albaranes y columna `CODREP` del módulo `provider`).

## Relevant files

- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/commercial/WingestAgentCode.java` — create (movido desde `customer`) + `agentName()` + `ofCode(Integer)`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/commercial/AgentColumnTranslator.java` — create (movido desde `customer`) + `toDomain(Integer)`
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/erp/wingest/commercial/WingestAgentCodeTest.java` — create (movido desde `customer`) + tests de la resolución inversa
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/erp/wingest/commercial/AgentColumnTranslatorTest.java` — create (movido desde `customer`) + tests de la resolución inversa y del round trip
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/commercial/WingestAgentCode.java` — delete
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/commercial/AgentColumnTranslator.java` — delete
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/commercial/CommercialMapper.java` — import actualizado
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/entity/CustomerEntityCommercial.java` — import actualizado
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/entity/CustomerEntityMother.java` — import actualizado
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/commercial/WingestAgentCodeTest.java` — delete (mudado a `shared`)
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/commercial/AgentColumnTranslatorTest.java` — delete (mudado a `shared`)
- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/mapper/commercial/SalesNoteCommercialConditionsMapper.java` — modify
- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/mapper/line/SalesNoteLineHeaderDataMapper.java` — modify
- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/mapper/SalesNoteEntityMapper.java` — modify
- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/mapper/SalesNoteDefaults.java` — modify (`REPRESENTATIVE_CODE` eliminado)
- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/entity/SalesNoteEntityCommercialConditions.java` — modify (default `WingestAgentCode.NONE.code()`)
- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/entity/SalesNoteLineEntityHeaderData.java` — modify (default `WingestAgentCode.NONE.code()`)
- `sales/src/test/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/mapper/SalesNoteEntityMapperTest.java` — modify (tests del agente de la cabecera)
- `sales/src/test/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/mapper/SalesNoteLineEntityMapperTest.java` — modify (tests del agente de la línea)
