---
id: sales-note-totals-and-breakdown
module: sales
title: "Totales liquidados y desglose de IVA del albarán de venta (SalesNote)"
status: closed
updated: 2026-10-28
rf: RF-1
---

# Feature: sales-note-totals-and-breakdown

## Objective

Incorporar al agregado `SalesNote` (`sales/.../note/domain/entities/SalesNote.java`) la
**foto fija liquidada** del documento: los totales (base imponible, cuota de IVA,
retención IRPF y total) y el **desglose de IVA por tipo**.

El dominio NO calcula importes desde cero —los recibe ya liquidados de Datom para no
introducir discrepancias de redondeo— pero actúa como **custodio de la integridad
aritmética**: rechaza cualquier descuadre al céntimo y sirve como **patrón de contraste
inmutable** para verificar, tras guardar el albarán en Wingest, que la relectura
coincide exactamente con lo recibido de Datom.

## Problem

Hoy la cabecera del albarán no transporta los importes del documento: sólo tipos impositivos
(`TaxConfiguration`), retención (`Withholding`) y datos logísticos. Sin una foto fija de
totales, el bridge no puede (a) garantizar que lo que Datom envía cuadra, ni (b) contrastar
tras el guardado contra lo que Wingest devuelve. El descuadre de 0.01 se detectaría tarde y
en el sitio equivocado.

## Scope

### In

- `sales/.../note/domain/valueobjects/VatBreakdownLine.java` — línea de desglose:
  `ProductVatType vatType`, `VatRate percentage`, `Amount taxableBase`,
  `Amount taxAmount`, `Amount totalAmount`.
- `sales/.../note/domain/valueobjects/DocumentTotals.java` — totales del documento:
  `Amount taxableBase`, `Amount taxAmount`, `Amount withholdingAmount`, `Amount total`,
  `List<VatBreakdownLine> breakdown` (inmutable).
- `sales/.../note/domain/entities/SalesNote.java` — atributo obligatorio `DocumentTotals totals`,
  con validación de divisa contra `documentCurrency` y coherencia de la retención con
  `TaxConfiguration`.
- Tests: `VatBreakdownLineTest`, `DocumentTotalsTest`, `SalesNoteTest` (actualizado).

### Out

- El cálculo de importes desde líneas de detalle (no existe modelo de líneas todavía; los
  totales llegan liquidados desde Datom).
- La persistencia de los totales en Wingest y el mapper `Entity → Domain` (siguiente
  iteración; hoy sólo se modela el dominio).
- La verificación post-guardado contra Wingest (el patrón `matches(...)` queda disponible
  para esa fase).

## Constraints

- **ADR-007 (two-path VO construction)**: constructor canónico con cuerpo vacío (bypass)
  + factoría estática `create(...)` validada. Ninguna validación en el constructor.
- **ADR-024**: identificadores, comentarios y mensajes de excepción en inglés.
- **AGENTS.md §3**: records inmutables, sin Lombok, sin Javadoc, comentarios `//` sólo
  para el *porqué* no obvio.
- **AGENTS.md §10**: la capa `domain/` no importa infraestructura; `Amount` y
  `ProductVatType` vienen de `shared/` (VO transversal).
- **TDD estricto** (`tdd-strict`): test rojo primero por cada comportamiento.

## Design decisions

1. **Aritmética sin `Amount` mutable.** `shared/.../money/Amount` es un record puro sin
   operaciones. El desglose y los totales comparan con `BigDecimal.compareTo` (insensible
   a escala) sobre `amount.value()`, y nunca reconstruyen el `Amount` validado: la suma
   esperada se compara como `BigDecimal` antes de materializar nada.
2. **Cero implícito.** `DocumentTotals.withholdingAmount` es obligatorio y puede ser un
   importe cero en la misma divisa. Una retención ausente se expresa como cero, nunca
   como `null`.
3. **Línea de desglose vacía prohibida.** Si base e impuesto son ambos cero, la línea se
   rechaza: sólo se desglosan tipos con valor liquidado.
4. **Coherencia de retención en la cabecera.** Si `TaxConfiguration` no lleva retención,
   `totals.withholdingAmount()` debe ser cero; si la lleva con importe, debe coincidir
   exactamente con él; si la lleva sin importe, la retención del documento debe ser cero.
5. **`matches(...)` por comparación explícita.** `BigDecimal.equals` es sensible a escala
   (`10.0` ≠ `10.00`), así que la comparación de totales e importes usa `compareTo`, y las
   líneas se comparan elemento a elemento.

## Checklist

- [x] `VatBreakdownLine` — VO con bypass + `create(...)` (divisa, signo, total = base + impuesto, línea no vacía)
- [x] `DocumentTotals` — VO con bypass + `create(...)` (divisa, suma de bases, suma de impuestos, ecuación contable)
- [x] `DocumentTotals.matches(...)` — contraste inmutable post-guardado
- [x] `SalesNote` — atributo `totals` obligatorio + validación de divisa + coherencia de retención
- [x] `VatBreakdownLineTest` — unitario
- [x] `DocumentTotalsTest` — unitario
- [x] `SalesNoteTest` — actualizado con `DocumentTotals` válido
- [x] `./mvnw -pl sales test` en verde + tests de arquitectura intactos

## Progress

- **RED** — `./mvnw -pl sales test` (sólo tests nuevos): fallo de compilación por símbolos
  ausentes `VatBreakdownLine` / `DocumentTotals` (rojo a nivel de tipo: los VOs todavía no
  existían).
- **GREEN** — `./mvnw -pl sales test`: `Tests run: 125, Failures: 0, Errors: 0, Skipped: 0`,
  `BUILD SUCCESS`. Incluye `VatBreakdownLineTest` (7), `DocumentTotalsTest` (10),
  `SalesNoteTest` y `ApplicationLayerDependencyTest` (6) en verde.
- **Verificación del padre** — segunda ejecución de `./mvnw -pl sales test` (spot check):
  125 tests en verde, tests de arquitectura intactos.

## Files

- `sales/src/main/java/com/digalco/erp/sales/note/domain/valueobjects/VatBreakdownLine.java`
- `sales/src/main/java/com/digalco/erp/sales/note/domain/valueobjects/DocumentTotals.java`
- `sales/src/main/java/com/digalco/erp/sales/note/domain/entities/SalesNote.java`
- `sales/src/test/java/com/digalco/erp/sales/note/domain/valueobjects/VatBreakdownLineTest.java`
- `sales/src/test/java/com/digalco/erp/sales/note/domain/valueobjects/DocumentTotalsTest.java`
- `sales/src/test/java/com/digalco/erp/sales/note/domain/entities/SalesNoteTest.java`

## Review

Revisión nativa (RDD, lens `review-reliability`) sobre el candidato: **aprobada**
(`lineage review-d6d7e37bfcd5715b`, 8 hallazgos, todos no bloqueantes). Hallazgos
aceptados como follow-up:

- **R3-1** — `DocumentTotals.create` puede fallar con `NullPointerException` en vez de
  `InvalidSalesNoteValueException` si un `Amount` llega con `value() == null`
  (`requireNotNegative` y la aritmética dereferencian sin guarda). Hoy es inalcanzable
  por la factoría validada, pero la ruta de bypass lo hace posible.
- **R3-2** — `DocumentTotals.matches(...)` compara el desglose **posicionalmente**: dos
  totales con las mismas líneas en otro orden se reportan como distintos. Sin contrato
  de orden fijado, la relectura de Wingest podría dar un falso descuadre.
- **R3-3** — El camino "breakdown `null` ⇒ desglose vacío" no está probado; los guardas
  de `matches`/`usesBreakdownCurrency` tampoco.
- **R3-4** — La rama "configuración de retención sin importe ⇒ retención del documento
  debe ser cero" no tiene test.
- **R3-5** — `SalesNote.create` ganó un parámetro obligatorio en medio de la lista
  (cambio de firma). Verificado: no hay call sites fuera del propio `sales` (§2 del
  ODD), y el módulo compila y los 125 tests pasan.
- **R3-6** — El importe de impuesto de una línea no se contrasta con su `percentage`
  declarado (21 % puede-liquidar cualquier importe): decisión de diseño, no defecto.
- **R3-7** — La comparación insensible a escala (`compareTo`) no está probada con
  `10.0` vs `10.00`.
- **R3-8** — Sección `## Next step` duplicada en este archivo: **corregida**.

## Next step

Persistir los totales en Wingest y el mapper `Entity → Domain` (fuera de alcance aquí), y
usar `DocumentTotals.matches(...)` para contrastar la relectura contra la foto fija de Datom.
