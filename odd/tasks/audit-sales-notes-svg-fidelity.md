---
id: audit-sales-notes-svg-fidelity
module: docs
title: "Corrección de fidelidad del diagrama de auditoría de albaranes de venta contra el código real"
status: closed
updated: 2026-11-11
rf: RF-7d
---

# audit-sales-notes-svg-fidelity

## Goal

Dejar el diagrama `docs/design/sales/audit-sales-notes-usecase-ports.svg` (v1.2) fiel al
código real de `sales/note` y `shared/application/audit`, que había quedado desfasado por
el ADR-045 (motor de auditoría movido a `shared`), el ADR-046 (batch con `unexpectedInErp`)
y el ADR-053 (identidad `SalesNoteId`).

## Why

El diagrama v1.2 mostraba clases que **no existen** (`SalesNoteAuditSnapshot`,
`SalesNoteSnapshotComparator`, `SalesNoteAuditColumn`, `SalesNoteLineAuditSnapshot`), una
firma de puerto equivocada (`findSnapshot(Exercise, NoteNumber)`), el stereotype
`@ConditionalOnBean` en el controller (que usa `@ConditionalOnProperty` desde ADR-052) y
atributos de dominio que ya no existen (`exercise`/`number` sueltos en `SalesNote`).

El desfase ya estaba registrado en `odd/tasks/audit-engine-vendor-neutral.md` (§Out of
scope): "El diagrama ... sigue mostrando `EJEALB`: los diagramas los valida su propietario".

## Problem

Un diagrama que nombra clases inexistentes hace que el lector distrusté **todas** las cajas
de la lámina (skill `uml-diagrams` §2, "Fidelity to the code"). El caso grave era el motor
de auditoría: dibujado dentro de `sales`, contradecía la frontera de módulo que ADR-045
estableció y la dirección real de dependencias (`sales → shared`, verificado en
`sales/pom.xml`; `shared/pom.xml` no declara `erp-bridge-sales`).

## Scope

**Dentro de alcance** — solo el fichero SVG y su fila en el índice de diagramas.

- Sustituir las clases fantasma por las reales de `shared/application/audit/`.
- Corregir firmas, stereotypes, atributos y conteos.
- Añadir la capa de aplicación de `shared` como banda propia (el motor compartido).
- Completar el bloque batch (`unexpectedInErp` / `UnexpectedSalesNote`).
- Actualizar la fila del índice en `docs/design/README.md`.

**Fuera de alcance** — ningún cambio de código Java, ningún test, ninguna tarea de Maven,
ninguna verificación geométrica del render (AGENTS.md §10: el owner valida los diagramas).

## Task list

- [x] **T1 — Auditoría de fidelidad**: contraste del SVG contra `sales/note` y
      `shared/application/audit`; 17 discrepancias elementales + 3 relaciones erróneas
      + 8 omisiones detectadas.
- [x] **T2 — Redibujo**: v1.3 con 5 bloques (driving adapter, application `sales.note`,
      application `shared`, driven adapters, leyenda), canvas 1800×2520.
- [x] **T3 — Índice y evidencia**: fila de `docs/design/README.md` actualizada y este
      documento.

## Correcciones aplicadas

| Antes (v1.2) | Ahora (v1.3) | Fuente de verdad |
|---|---|---|
| `SalesNoteAuditSnapshot` en `sales` | `AuditSnapshot` en `shared/application/audit` | `AuditSnapshot.java` |
| `Map<String, SalesNoteAuditColumn>` | `Map<AuditColumnKey, AuditColumn>` | `AuditSnapshot.java`, `AuditColumnKey.java` |
| `SalesNoteSnapshotComparator` en `sales` | `AuditSnapshotComparator` en `shared` | `AuditSnapshotComparator.java` |
| `compare → List<SalesNoteDiscrepancyDto>` | `compare → List<AuditDiscrepancy>` | `AuditSnapshotComparator.java:21` |
| `findSnapshot(Exercise, NoteNumber)` | `findSnapshot(SalesNoteId id)` | `ErpSalesNoteAuditGateway.java:20` |
| `@ConditionalOnBean` en el controller | `@ConditionalOnProperty(erp.adapter=wingest)` | `SalesNoteAuditController.java:28` (ADR-052) |
| `SalesNote` con `exercise` / `number` sueltos | `SalesNote` con `id : SalesNoteId` | `SalesNote.java:38` (ADR-053) |
| "15 atributos (3 mostrados)" | "14 atributos (5 mostrados)" | `SalesNote.java:38-51` |
| `locate(String)` | `locate(String)` + `locateByCode(String)` | `LocatePaymentMethodUseCase.java` |
| batch = "suma de los informes" | batch + `unexpectedInErp` / `NOTE_UNEXPECTED_IN_ERP` | `AuditSalesNoteBatchUseCase.java`, ADR-046 |
| repositorios como «adapter» » `@Entity` | repositorios como «interface» » `JpaRepository` | `WingestSalesNoteJpaRepository.java` |
| sin `findByIssueDateRange` | `findByIssueDateRange(can, from, toExclusive)` añadido | `WingestSalesNoteJpaRepository.java` |
| pie con ADR hasta 040 | pie con ADR-045 / 046 / 052 / 053 | `AGENTS.md §7` |

## Checks

- Parseo XML del SVG: **OK** (`viewBox 0 0 1800 2520`, 254 nodos `<text>`, 0 `<foreignObject>`).
- Grep de los 27 nombres de clase/interface/enum/record dibujados contra
  `shared/src/main` y `sales/src/main`: **todos existen** (0 huérfanos).
- `grep foreignObject|@import|woff`: sin resultados (skill `uml-diagrams` §4).
- Sin compilación, sin tests, sin Maven (fuera de alcance por instrucción del owner).
- **Pendiente del owner**: validación visual del render y de la legibilidad (AGENTS.md §10).

## Progress

- 2026-11-11 — Auditoría de fidelidad (T1) y propuesta de correcciones al owner.
- 2026-11-11 — Redibujo a v1.3 (T2) e índice/evidencia (T3).
- 2026-11-11 — Revisión visual del owner sobre el render: tres defectos de maquetación
  corregidos (texto fuera de caja en `SalesNotePaymentMethodResolver` y en
  `LocatePaymentMethodUseCase`, texto fuera de caja en `AuditDiscrepancy`, y solape en la
  leyenda entre "How to read" y los estereotipos). Las dos cajas estrechas se ensanchan
  (250 → 380) y el paquete Java se parte en dos líneas; `AuditDiscrepancy` se ensancha
  (240 → 440); la leyenda se reorganiza en dos columnas y el canvas pasa a 1800×2520.

## Relevant Files

- `docs/design/sales/audit-sales-notes-usecase-ports.svg` — el diagrama corregido (v1.3).
- `docs/design/README.md` — fila del índice actualizada.
- `shared/src/main/java/com/digalco/erp/shared/application/audit/` — motor de auditoría real.
- `sales/src/main/java/com/digalco/erp/sales/note/application/ports/ErpSalesNoteAuditGateway.java` — puerto real.
