---
id: task-19-monetary-scale-and-rounding-policy
module: transversal
title: "TASK-19: policy compartida de escala, redondeo y tipos monetarios"
status: closed
updated: 2026-11-09
rf: RF-7, RF-8
---

# Tracking: TASK-19 — una sola política de escala, redondeo y tipos monetarios

> **Scope:** `shared/domain/valueobjects/money/`, los VOs monetarios y de cantidad de `sales/` y
> `purchase/`, los mappers Wingest de ambos módulos, el escáner de arquitectura de `test-support/` y
> sus guardas.
> **Reference:** auditoría SOLID & DRY (TASK-19), ADR-054 (nuevo), ADR-021 (utilidades
> transversales en `shared/`), ADR-007 (doble camino de construcción), ADR-040 / ADR-045
> (auditoría de consistencia), ADR-050 (contrato HTTP de error).
> **Out of scope:** los tipos de cambio, los tipos de IVA y de retención, el porcentaje de
> descuento, el peso y el límite de crédito del cliente (`CreditRisk`).

## Objective

Que **una sola política** decida la escala y el redondeo de los importes y de las cantidades de
todo el bridge, sin romper el contrato con Datom y sin perder precisión.

## Problem

### 1. La mecánica decimal está duplicada en tres sitios

```java
// shared/.../money/Amount.java
private static final int SCALE = 2;
return new Amount(value.setScale(SCALE, RoundingMode.HALF_UP), currency);

// purchase/.../vo/MonetaryAmount.java
private static final int SCALE = 2;
return new MonetaryAmount(value.setScale(SCALE, RoundingMode.HALF_UP));

// sales/.../mapper/SalesNoteDefaults.java  y  purchase/.../mapper/PurchaseNoteDefaults.java
public static final int AMOUNT_SCALE = 6;
public static BigDecimal scale(BigDecimal value, int scale) { ... }
public static BigDecimal zero(int scale) { ... }
```

La misma mecánica (`setScale` con `HALF_UP`, `null` → `null`, `ZERO` con escala) escrita cuatro
veces, con dos constantes de escala de dinero (`SCALE = 2` en los VOs, `AMOUNT_SCALE = 6` en los
mappers) que **significan cosas distintas** y no lo dicen.

### 2. Una constante mal nombrada escala importes

`sales/.../mapper/line/SalesNoteLinePricingMapper.java` declara `DISCOUNT_SCALE = 2` y la usa para
escalar **el coste unitario, el precio unitario y el total de la línea** (líneas 73-76): son
importes monetarios, no un porcentaje de descuento. El nombre dice una cosa y el uso hace otra.

### 3. El contrato con Datom se rompe por un tercer decimal

`Amount.create(...)` rechazaba `more than 2 decimals`. Datom ya envía esos payloads: un tercer
decimal convertía una sincronización válida en un 400.

### 4. Los importes negativos y las cantidades negativas no tienen regla

`purchase.MonetaryAmount` acepta un importe negativo; `sales.Quantity` acepta una cantidad
negativa. No hay ninguna invariante que lo diga ni que lo impida.

### 4-bis. El signo de la cantidad depende de la serie de facturación

La cantidad de `sales` **sí** tiene una serie que la respalda: el albarán rectificativo
(`BillingSeries.RECTIFYING`, ADR-042) lleva líneas con cantidad **negativa** por diseño —el dominio
cuenta los números de serie por el valor absoluto de la cantidad
(`SalesNoteLine.requiredUnitCount`) y las asignaciones de lote se suman con el mismo signo. Una
regla de VO ("la cantidad no es negativa") cerraría ese caso de uso, y además **no podría
implementarse correctamente en el VO**: `Quantity` no conoce la serie de la factura.

### 5. La regla de precisión no está codificada

No hay ni un `new BigDecimal(double)` en el repositorio, pero tampoco hay nada que lo vigile: la
regla depende de la memoria de quien escribe.

## Why

- **DRY**: la política decimal es transversal; una sola copia, en `shared/`.
- **Contrato**: un payload que Datom ya envía no puede empezar a fallar.
- **Coherencia**: la escala de dominio (2) y la escala de columna (6) son dos cosas y cada una
  tiene su nombre.
- **Trava de precisión**: una regla que no está en el build es una regla que se pierde.

## Design decisions

1. **`shared/domain/valueobjects/money/DecimalScales.java`** es el único dueño de la política:
   `MONEY_SCALE = 2`, `COLUMN_SCALE = 6`, `ROUNDING_MODE = HALF_UP`, `scale(BigDecimal, int)` y
   `zero(int)`. Es una **política** (clase final, constructor privado, estáticos), no un VO, y vive
   en el **dominio** de `shared` para que los tres dominios la alcancen sin imports de framework.
2. **Importes monetarios**: escala de dominio 2, `HALF_UP` explícito. Un importe con más de 2
   decimales **se redondea** (antes se rechazaba). Los importes **negativos se rechazan**: no hay
   serie de crédito ni rectificativa que los respalde.
3. **Cantidades**: `sales` mantiene la escala **3** y `purchase` la escala **6**. La divergencia es
   **deliberada** (decisión del owner, 2026-11-09): unificar cualquiera de las dos abriría una
   divergencia de contrato con Datom en el otro módulo. El tratamiento del **cero no cambia**
   (`sales` lo rechaza, `purchase` lo admite).
3-bis. **El signo de la cantidad se rechaza SÓLO si no corresponde a una rectificación**, y la
   invariante vive en el **agregado**, nunca en el VO (ADR-007 §3.4):
   - **`purchase`**: sin serie rectificativa ni de crédito → `Quantity.create` **rechaza** el valor
     negativo (`InvalidPurchaseNoteValueException` → 400).
   - **`sales`**: con serie rectificativa → `Quantity.create` **acepta** el valor negativo (es una
     magnitud con signo) y el **agregado** `SalesNote.create(...)` exige que una cantidad de línea
     negativa sólo sea admisible con serie `RECTIFYING`; en `MAIN` y `REVERSE_CHARGE` la rechaza con
     `InvalidSalesNoteValueException` (400).
   - El **bypass** del agregado no impone la regla: una fila legada con cantidad negativa se sigue
     cargando (ADR-007 §3.1).
4. **Escala de columna ≠ escala de dominio**: `COLUMN_SCALE = 6` es la escala física de las
   columnas `numeric(19,6)`. La auditoría de consistencia (ADR-040 / ADR-045) compara a escala de
   columna y **ese comportamiento no cambia**.
5. **`SalesNoteDefaults` y `PurchaseNoteDefaults` pierden la mecánica duplicada**: `scale(...)`,
   `zero(...)` y `AMOUNT_SCALE` desaparecen; los mappers llaman a `DecimalScales`. Sin wrappers por
   módulo (ADR-021 §2.3).
6. **`DISCOUNT_SCALE` → `DISCOUNT_PERCENTAGE_SCALE`**: la escala del porcentaje de descuento (2) es
   una **tasa** y sigue declarándose en el módulo que escribe la columna (`TANDTO`).
7. **Las dos cascadas de redondeo del descuento** (`LineDiscount.cascadeAmount` —importe— y
   `SalesNoteLinePricingMapper.discountPercentage` —porcentaje efectivo—) conservan sus dos
   semánticas distintas y toman la **mecánica** de `DecimalScales` (`ROUNDING_MODE` en las
   divisiones, `scale(...)` en el redondeo final). La precisión intermedia de la división
   (10 decimales) es una precisión de cálculo (`DIVISION_PRECISION`), no una escala almacenada.
8. **La conversión de divisa no cambia**: sigue a escala de columna (6); lo que se fija es el punto
   de llegada, el importe final del dominio a escala 2 con `HALF_UP`. El round-trip a escala de
   columna **no es idempotente** y queda documentado y fijado por un test.
9. **Guarda de precisión**: `LayerDependencyScanner.precisionLosingConstructors(...)` detecta
   `new BigDecimal(...)` con argumento que no es literal `String` ni `BigDecimal.valueOf(...)`, y
   `double`/`float`/`Double`/`Float` en una firma monetaria o de cantidad. Tres guardas nuevas (una
   por módulo) comprueban el paquete de dominio de `shared`, `sales` y `purchase`.

## Scope (autorizado)

**Nuevo:**
- `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/money/DecimalScales.java`
- `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/money/DecimalScalesTest.java`
- `shared/src/test/java/com/digalco/erp/shared/architecture/PrecisionGuardTest.java`
- `sales/src/test/java/com/digalco/erp/sales/architecture/PrecisionGuardTest.java`
- `purchase/src/test/java/com/digalco/erp/purchase/architecture/PrecisionGuardTest.java`
- `purchase/src/test/java/com/digalco/erp/purchase/domain/model/PurchaseNoteDecimalPolicyTest.java`
- `sales/src/test/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/mapper/SalesNoteCurrencyConversionTest.java`
- `test-support/src/test/java/com/digalco/erp/testsupport/architecture/PrecisionLossScannerTest.java`
- `docs/architecture/adr/ADR-054-politica-escala-redondeo-monetario.md` (nuevo)
- este feature document.

**Se modifican:**
- `shared/.../money/Amount.java` (redondea en lugar de rechazar; usa `DecimalScales`).
- `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/money/AmountTest.java`.
- `purchase/.../vo/MonetaryAmount.java` (rechaza negativos; usa `DecimalScales`).
- `purchase/.../vo/Quantity.java` (rechaza negativos).
- `sales/.../valueobjects/Quantity.java` (magnitud con signo: **acepta** negativos; usa
  `DecimalScales`).
- `sales/.../entities/SalesNote.java` (invariante del signo de la cantidad por serie de
  facturación, en la fábrica validada del agregado).
- `sales/.../valueobjects/LineDiscount.java`, `LineCommercialPricing.java` (mecánica compartida).
- `sales/.../mapper/SalesNoteDefaults.java`, `purchase/.../mapper/PurchaseNoteDefaults.java` (sin
  mecánica duplicada; `DISCOUNT_PERCENTAGE_SCALE`).
- los 13 mappers Wingest de `sales/` y `purchase/` que llamaban a `scale`/`zero`/`AMOUNT_SCALE`.
- `test-support/.../architecture/LayerDependencyScanner.java` (nuevo método).
- `AGENTS.md` (§7 fila del ADR-054, §10 regla dura), `odd/README.md`.

## Checklist

- [x] T-01 `DecimalScales` en el dominio de `shared`
- [x] T-02 `Amount` redondea a 2 con `HALF_UP` en lugar de rechazar
- [x] T-03 `Amount` sigue rechazando nulo, divisa nula y negativos
- [x] T-04 `purchase.MonetaryAmount` rechaza negativos
- [x] T-05 `sales.Quantity` acepta el valor negativo (magnitud con signo; escala 3 intacta)
- [x] T-06 `purchase.Quantity` rechaza negativos (escala 6 intacta)
- [x] T-07 `SalesNoteDefaults` / `PurchaseNoteDefaults` sin mecánica duplicada
- [x] T-08 `DISCOUNT_SCALE` → `DISCOUNT_PERCENTAGE_SCALE`; importes a `MONEY_SCALE`
- [x] T-09 Mecánica de las dos cascadas de descuento unificada en `DecimalScales`
- [x] T-10 Escáner de precisión en `test-support` + test propio
- [x] T-11 Guardas de arquitectura nuevas en `shared`, `sales` y `purchase`
- [x] T-12 Test cross-module: `shared.Amount` y `purchase.MonetaryAmount` guardan el mismo valor
- [x] T-13 Tests de escala y redondeo de los tres tipos monetarios/de cantidad
- [x] T-14 Test de la conversión de divisa (escala de columna, escala de dinero, no idempotencia)
- [x] T-15 ADR-054 creada
- [x] T-16 Feature document + índice `odd/README.md`
- [x] T-17 El signo de la cantidad de `sales` se valida en el **agregado** (`SalesNote.create`),
  no en el VO: `RECTIFYING` lo admite, `MAIN` y `REVERSE_CHARGE` lo rechazan (400)
- [x] T-18 El bypass del agregado tolera la cantidad negativa (ADR-007 §3.1)
- [x] T-19 Referencia obsoleta de ADR-040 §2.6 corregida (`AMOUNT_SCALE` → `DecimalScales.COLUMN_SCALE`)
- [x] T-20 ADR-054 actualizada con la regla del signo de la cantidad

## Acceptance criteria

1. `DecimalScales` es el único dueño de `MONEY_SCALE`, `COLUMN_SCALE`, `ROUNDING_MODE`, `scale` y
   `zero`.
2. `grep -rn "AMOUNT_SCALE" --include="*.java" .` → sin resultados.
3. `grep -rn "SalesNoteDefaults.scale\|SalesNoteDefaults.zero\|PurchaseNoteDefaults.scale\|PurchaseNoteDefaults.zero" --include="*.java" .` → sin resultados.
4. `Amount.create("1.005")` → `1.01`; `Amount.create("0.125")` → `0.13`; un importe negativo →
   excepción.
5. `MonetaryAmount.create("-0.13")` → `InvalidPurchaseNoteValueException`; `Quantity.create("-1.5")`
   (compra) → `InvalidPurchaseNoteValueException`; `Quantity.create("-1")` (venta) → **aceptado**
   (magnitud con signo), y `SalesNote.create` con serie `MAIN` o `REVERSE_CHARGE` y esa línea →
   `InvalidSalesNoteValueException`; con serie `RECTIFYING` → aceptado.
6. La cantidad de `sales` sigue a 3 decimales y la de `purchase` a 6.
7. Los mappers de snapshot siguen normalizando a escala de columna (6).
8. La guarda de precisión pasa en los tres dominios.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -q install -DskipTests
./mvnw -pl shared test
./mvnw -pl sales test
./mvnw -pl purchase test
./mvnw -pl test-support test
```

## Progress

- [x] T-01 … T-20 (ver checklist).

## Hallazgo del owner: el signo de la cantidad pertenece al documento

La primera tanda de esta tarea aplicó la regla "una cantidad negativa se rechaza" **en el value
object** de `sales`. Al contrastar la premisa con el código se vio que **es falsa para `sales`**:

- `BillingSeries.RECTIFYING` (ADR-042) modela la factura rectificativa;
- `SalesNoteLine.requiredUnitCount` cuenta los números de serie por el **valor absoluto** de la
  cantidad, y `requireBatches` exige que las asignaciones de lote sumen **exactamente** la cantidad
  de la línea: las dos reglas sólo tienen sentido con una cantidad negativa;
- `SalesNoteLineTraceabilityTest` fija esa semántica ("a credit note carries a negative line
  quantity").

La regla del owner era condicional ("rechazar los negativos **si no** corresponden a créditos o
rectificaciones"), así que la tarea se corrigió:

| | antes (TASK-19, 1ª tanda) | ahora |
|---|---|---|
| `sales.Quantity.create(-1)` | rechazado | **aceptado** (magnitud con signo) |
| `purchase.Quantity.create(-1)` | rechazado | rechazado (sin serie rectificativa) |
| `SalesNote.create` con serie `MAIN`/`REVERSE_CHARGE` y línea negativa | aceptado | **rechazado** (400) |
| `SalesNote.create` con serie `RECTIFYING` y línea negativa | aceptado | aceptado |
| bypass del agregado | tolerante | tolerante (ADR-007 §3.1) |

## Evidencia

Verificación (`./mvnw test` por módulo, reactor completo):

```
test-support  57 | shared 1082 | customer 506 | provider 478 | catalog 145
sales         803 | purchase 189 | app 98
```

Todos los módulos: **BUILD SUCCESS**, 0 fallos, 0 errores.

- `sales` 803 = 799 (tanda anterior) + 4 tests nuevos de
  `sales/src/test/java/com/digalco/erp/sales/note/domain/entities/SalesNoteQuantitySignTest.java`
  (serie `MAIN` y `REVERSE_CHARGE` rechazan la cantidad negativa, serie `RECTIFYING` la admite y el
  bypass la tolera).
- Los dos tests de línea rectificativa de `SalesNoteLineTraceabilityTest` **vuelven a pasar** sin
  cambiar su semántica: expresan que una línea rectificativa puede llevar cantidad negativa.

### Referencia obsoleta en ADR-040 (corregida)

`docs/architecture/adr/ADR-040-auditoria-consistencia-albaran-venta-wingest.md` §2.6 citaba la
constante `AMOUNT_SCALE` y las líneas `SalesNoteDefaults.java:28-32`. Los **valores** de la tabla
(6, 3, 2, 8) no cambian — la auditoría compara a escala de columna y ese comportamiento no cambia—
pero la **referencia** ahora apunta a `DecimalScales.COLUMN_SCALE` (`shared/.../money/DecimalScales.java`)
y a `SalesNoteDefaults.java:29-32`; también se corrigen las líneas de los topes de truncado
(`SalesNoteDefaults.java:14-23`) y de `SalesNoteTotalsMapper.scaledAmount` (`:156-161`).
ADR-045 no cita constantes: sus tablas de escala siguen siendo correctas y **no se toca**.

## Deuda conocida

1. **Literales `2` de escala de dinero en la infraestructura de `sales`** (fuera de la superficie de
   edición de esta tarea): `SalesNoteTotalsMapper.java:160` y `:164` y
   `SalesNoteShippingMapper.java:179` escriben `setScale(2, RoundingMode.HALF_UP)` a mano; deberían
   usar `DecimalScales.MONEY_SCALE` y `DecimalScales.ROUNDING_MODE`. Queda anotado en ADR-054 §4.
2. **`REVERSE_CHARGE` no es una serie rectificativa**: sus líneas llevan cantidad positiva. Si el
   negocio definiera otra cosa, la regla se ajusta en `SalesNote.requireLineQuantitySigns`.

## Next step

1. Sustituir los literales `setScale(2, ...)` de la infraestructura de `sales` por
   `DecimalScales.MONEY_SCALE` (fuera de la superficie de esta tarea).
2. Revisar si el resto de módulos (`customer`, `provider`, `catalog`) deben heredar `DecimalScales`
   en su propio `Amount` — hoy sólo `customer.CreditRisk` toca importes y queda **fuera de alcance**
   por decisión explícita.

La decisión está en
[ADR-054](../../docs/architecture/adr/ADR-054-politica-escala-redondeo-monetario.md).

Sin commit: el trabajo queda en el working tree a la espera de la revisión y de la autorización
explícita del usuario para `git commit` (AGENTS.md §9).
