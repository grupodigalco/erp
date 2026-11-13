---
id: delete-sales-note-svg-fidelity
module: docs
title: "Corrección de fidelidad del diagrama de borrado de albarán de venta contra el código real"
status: closed
updated: 2026-11-12
rf: RF-7c
---

# delete-sales-note-svg-fidelity

## Goal

Dejar el diagrama `docs/design/sales/delete-sales-note-usecase-ports.svg` (v1) fiel al código
real de `sales/note` tras la auditoría SOLID & DRY (RF-7c).

## Why

El diagrama v1 mostraba una API que ya no existe: el puerto y el caso de uso recibían la
identidad **descompuesta** (`Exercise` + `NoteNumber`), mientras que la identidad real es el VO
tipado `SalesNoteId` (ADR-053, TASK-13). Además, el controller seguía rotulado con
`@ConditionalOnBean` (ADR-052 lo cambió por `@ConditionalOnProperty`), los repositorios JPA
estaban dibujados como «adapter» » `@Entity` cuando son interfaces de Spring Data, y el
contrato HTTP no mencionaba el 503 `technical_error` que ADR-056 / ADR-058 introdujeron.

Un diagrama que nombra firmas inexistentes hace que el lector distrusté **todas** las cajas de
la lámina (skill `uml-diagrams` §2, "Fidelity to the code").

## Problem

| Dibujo (v1) | Realidad |
|---|---|
| `execute(Exercise, NoteNumber)` | `execute(SalesNoteId id)` |
| `findNoteStatus(Exercise, NoteNumber)` | `findNoteStatus(SalesNoteId id)` |
| `delete(Exercise, NoteNumber)` | `delete(SalesNoteId id)` |
| identidad = dos VOs sueltos | identidad = VO tipado `SalesNoteId` (+ `Exercise`, `NoteNumber`) |
| `@ConditionalOnBean(ErpSalesNoteGateway.class)` | `@ConditionalOnProperty(erp.adapter=wingest)` |
| repositorios como «adapter» » `@Entity` | repositorios como «interface` » `JpaRepository` |
| 404 / 409 / 400 / 422 | + 503 `technical_error` (ADR-056 / ADR-058) |

## Scope

**Dentro de alcance** — solo el fichero SVG y su fila en el índice de diagramas.

- Corregir firmas, stereotypes, atributos y códigos de error.
- Añadir el VO de identidad `SalesNoteId` al grupo de dominio.
- Actualizar la fila del índice en `docs/design/README.md`.

**Fuera de alcance** — ningún cambio de código Java, ningún test, ninguna tarea de Maven,
ninguna verificación geométrica del render (AGENTS.md §10: el owner valida los diagramas).

## Task list

- [x] **T1 — Auditoría de fidelidad**: contraste del SVG contra `sales/note` y
      `shared/domain/exception`; 11 discrepancias elementales + 1 participante omitido.
- [x] **T2 — Redibujo**: v2 con la misma distribución de tres bandas (driving adapter,
      application layer, driven adapters) y la leyenda al pie; canvas 1800×1540.
- [x] **T3 — Índice y evidencia**: fila de `docs/design/README.md` actualizada y este
      documento.

## Correcciones aplicadas

| Antes (v1) | Ahora (v2) | Fuente de verdad |
|---|---|---|
| `execute(Exercise exercise, NoteNumber number)` | `execute(SalesNoteId id)` | `DeleteSalesNoteUseCase.java:16` |
| `findNoteStatus(Exercise, NoteNumber)` | `findNoteStatus(SalesNoteId id)` | `ErpSalesNoteGateway.java:15` |
| `delete(Exercise, NoteNumber)` | `delete(SalesNoteId id)` | `ErpSalesNoteGateway.java:24` |
| grupo «DOMAIN · identity» con 2 VOs | 3 VOs: `SalesNoteId` (compone `Exercise` + `NoteNumber`), `Exercise`, `NoteNumber` | `SalesNoteId.java`, `Exercise.java`, `NoteNumber.java` |
| `@ConditionalOnBean(ErpSalesNoteGateway.class)` | `@ConditionalOnProperty(name="erp.adapter", havingValue="wingest")` | `SalesNoteDeleteController.java:26` (ADR-052) |
| «construye el par de identidad: Exercise.create · NoteNumber.create» | «construye la identidad: SalesNoteId.create(Exercise.create(...), NoteNumber.create(...))» | `SalesNoteDeleteController.java:59` |
| `404 not_found · 409 already_invoiced · 400 validation · 422 validation` | `+ 503 technical_error` | `GlobalExceptionHandler.java`, ADR-056 / ADR-058 |
| «404 SalesNoteNotFoundException» sin taxonomía | hereda `NotFoundException` (`shared/domain/exception`) → 404 `not_found` | `SalesNoteNotFoundException.java:5` |
| «409 SalesNoteAlreadyInvoicedException» | hereda `ConflictException` → 409 `already_invoiced`, transports `SalesNoteId` | `SalesNoteAlreadyInvoicedException.java:6` |
| repositorios como «adapter` » `@Entity` | «interface` » `JpaRepository<SalesNoteEntity, SalesNoteEntityId>` / `<SalesNoteLineEntity, Integer>` | `WingestSalesNoteJpaRepository.java:13`, `WingestSalesNoteLineJpaRepository.java:8` |
| sin proyección de facturación | `findBillingStatusByIdCanAndIdEjealbAndIdNumalb` → `SalesNoteBillingStatus` | `WingestSalesNoteJpaRepository.java:27` |
| `delete(exercise, number)` en el adaptador | `delete(SalesNoteId id)` | `WingestSalesNoteGateway.java:145` |
| pie con ADR hasta 039 | ADR-052 / 053 / 056 / 058 | `AGENTS.md §7` |

## Checks

- Parseo XML del SVG: **OK** (`viewBox 0 0 1800 1540`, 109 nodos `<text>`, 0 `<foreignObject>`).
- Grep de los 18 nombres de clase/interface/record dibujados contra `sales/src/main` y
  `shared/src/main`: **todos existen** (0 huérfanos).
- `grep foreignObject|@import|woff`: sin resultados (skill `uml-diagrams` §4).
- **Contención textual** (comprobación de anchura, sin render): `SIN DESBORDES` con el modelo
  del proyecto (mono 0.60em / sans 0.50em) y también con un modelo conservador
  (mono 0.65em / sans 0.56em). La primera pasada detectó un desbordamiento real de
  `static SalesNoteId create(Exercise, NoteNumber)` (~12 px) en la caja de `SalesNoteId`:
  la línea se partió en dos y se retiró la sobrecarga `create(int, int)`, que este flujo no usa.
- Sin compilación, sin tests, sin Maven (fuera de alcance por instrucción del owner).
- **Pendiente del owner**: validación visual del render y de la legibilidad (AGENTS.md §10).

## Progress

- 2026-11-12 — Auditoría de fidelidad (T1), redibujo a v2 (T2) e índice/evidencia (T3).
- 2026-11-12 — Ajuste de maquetación por revisión visual del owner: la caja
  `WingestSalesNoteJpaRepository` (640→1160, antes 640→1100) se ensancha 60 px porque la línea
  `findBillingStatusByIdCanAndIdEjealbAndIdNumalb → SalesNoteBillingStatus` se salía por la
  derecha. `WingestSalesNoteLineJpaRepository` se desplaza a 1200→1680 conservando sus 480 px,
  y `WingestSalesNoteGateway` (120→580) no se toca. Se recentran los rótulos de sección y la
  flecha del gateway al repositorio de líneas.
- 2026-11-12 — Segunda revisión visual del owner: (a) el texto de
  `WingestSalesNoteLineJpaRepository` se había quedado en su x anterior (1152) al desplazar la
  caja → corregido a 1212; (b) el bloque de leyenda y las etiquetas de flecha estaban en
  inglés, contra el resto de las explicaciones del diagrama → traducidos («Leyenda», «Cómo se
  lee», «invoca», «usa (depende de)», «realiza»). El *chrome* estructural (títulos de banda,
  subtítulo de cabecera, «Source of truth:») sigue en inglés porque es el vocabulario visual
  compartido por los seis diagramas de `docs/design/` — queda pendiente que el owner decida si
  se alinea todo el conjunto al español.

## Relevant Files

- `docs/design/sales/delete-sales-note-usecase-ports.svg` — el diagrama corregido (v2).
- `docs/design/README.md` — fila del índice actualizada.
- `sales/src/main/java/com/digalco/erp/sales/note/application/usecase/DeleteSalesNoteUseCase.java` — caso de uso real.
- `sales/src/main/java/com/digalco/erp/sales/note/application/ports/ErpSalesNoteGateway.java` — puerto real.
- `sales/src/main/java/com/digalco/erp/sales/note/domain/valueobjects/SalesNoteId.java` — VO de identidad.

## Related

- `odd/tasks/audit-sales-notes-svg-fidelity.md` — la misma operación sobre el diagrama de auditoría.
- `odd/tasks/task-13-sales-note-identity-and-line-invariants.md` — TASK-13 (ADR-053).
- `docs/architecture/adr/ADR-053-identidad-albaran-venta-vo-y-invariantes-del-agregado.md`.
