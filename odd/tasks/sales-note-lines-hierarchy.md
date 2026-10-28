---
id: sales-note-lines-hierarchy
module: sales
title: "Modelo de líneas de albarán (SalesNoteLine) con jerarquía de packs, ampliaciones y garantías"
status: closed
updated: 2026-10-28
rf: RF-7
---

# Feature: sales-note-lines-hierarchy

## Objetivo

Modelar las **líneas del albarán de venta** (`SalesNoteLine`) dentro del agregado
`SalesNote`, con una jerarquía plana (un solo nivel de parentesco, sin tablas recursivas
ni árboles infinitos) que soporte:

- líneas **standalone** (venta directa),
- **packs comerciales**: una línea cabecera (`PACK_HEADER`) con N líneas componente
  (`PACK_COMPONENT`), de las cuales exactamente una es el **componente principal**,
- **ampliaciones de taller** (`WORKSHOP_EXTENSION`) y **garantías** (`WARRANTY_EXTENSION`)
  colgadas de una línea padre,
- **descuentos en cascada** (`10%+5%`), descuentos por importe fijo y línea sin descuento,
- **coherencia fiscal**: cada línea con su tipo de IVA y su tipo de cambio, y el
  desglose de la cabecera que cuadra con la suma de las líneas.

Este documento es el **diseño adoptado**: define VOs, factorías, invariantes y reglas de
agregado. La implementación sigue este documento al pie de la letra.

## Contexto

`SalesNote` modela hoy **sólo la cabecera** (`odd/tasks/sales-note-header-draft.md`,
follow-up #4). El ERP externo (Wingest) guarda el albarán como una cabecera más N líneas,
y la sincronización bidireccional con Datom necesita el detalle de esas líneas para hacer
la *field confrontation*.

`Amount` (en `shared`) es **no negativo por invariante**: `Amount.create` rechaza
valores negativos. Eso condiciona el modelo de precios (ver §7, decisión D7).

### Regla de operación

Este feature **no ejecuta comandos Git** (los gestiona el owner por terminal). Escribe
ficheros en disco y verifica con Maven.

## Decisiones de diseño

| # | Decisión | Motivo |
| --- | --- | --- |
| D1 | **Jerarquía de un solo nivel**: una línea tiene como máximo un `parentLineNumber` | Sin tablas recursivas ni árboles infinitos; el "pack" es un contenedor de un nivel y las ampliaciones cuelgan de una línea concreta |
| D2 | **`LineHierarchy` es un VO, no un enum suelto**: encapsula `lineNumber` + `role` + `parentLineNumber` + `isMainComponent` | El rol y su padre sólo son válidos juntos: un `PACK_COMPONENT` sin padre o un `STANDALONE` con padre son estados imposibles |
| D3 | **Precedencia numérica**: el `lineNumber` del padre es **estrictamente menor** que el de la hija | Consecuencia: los ciclos son **estructuralmente imposibles** (una cadena estrictamente decreciente no puede cerrarse). No hace falta detección de ciclos aparte |
| D4 | **Un `PACK_HEADER` es un contenedor**: su `lineTotal` es **cero** y no suma a la base imponible | Evita la dobleización del importe del pack (cabecera + componentes) |
| D5 | **El componente principal es el primero del pack** por orden de número de línea | En el ERP el principal encabeza el pack; la jerarquía es plana, así que "el primero" es la única definición determinista |
| D6 | **`ProductSku` se promociona a `shared`** (`shared/domain/valueobjects/identity/`) | Pasaría a consumirse en dos módulos de negocio (`catalog` y `sales`); ADR-005 §6 y skill `vo-construction` §5 exigen `shared/` para VOs con ≥ 2 consumidores. Precedente: `odd/tasks/promote-atomic-vos-to-shared.md` |
| D7 | **Los importes de línea son no negativos** (`Amount` de `shared`): una cantidad negativa produce un `lineTotal` negativo, que el modelo monetario actual **no representa** → se rechaza con error explícito | `Amount.create` rechaza negativos y `DocumentTotals` también exige bases no negativas. El abono (credit note) se modela a nivel de documento (serie rectificativa), no con líneas negativas. **Follow-up**: importe monetario con signo |
| D8 | **`Weight` se reutiliza** para el peso de la línea (mismo concepto: kilogramos), se relaja a `>= 0` y se le añade la constante `Weight.ZERO` | Una garantía o una ampliación no tienen peso físico. El componente pasa a llamarse `kilograms()` (antes `value()`): el nombre del componente era ambiguo |
| D9 | **La coherencia línea ↔ `DocumentTotals` tolera los portes**: la base del desglose debe explicarse por la suma de las líneas, **+/- el coste de portes** cuando el documento lo configuró | La convención `PAID`/`DUE` de portes todavía no está contrastada con el ERP; hasta entonces el agregado acepta ambas lecturas en vez de rechazar documentos válidos |

## Value objects (`com.digalco.erp.sales.note.domain.valueobjects`)

Todos siguen ADR-007: constructor canónico **público y con cuerpo vacío** (bypass de
persistencia) + factoría estática `create(...)` estrictamente validada. Los errores de
dominio son `InvalidSalesNoteException` (obligatoriedad) o `InvalidSalesNoteValueException`
(rango/formato/coherencia).

### `LineNumber`

- `record LineNumber(int value) implements Comparable<LineNumber>`
- `create(int value)`: `value > 0`; si no, `InvalidSalesNoteValueException("lineNumber", …, "must be greater than 0")`.
- Comparable por valor (`Integer.compare`).

### `LineRole`

Enum: `STANDALONE`, `PACK_HEADER`, `PACK_COMPONENT`, `WORKSHOP_EXTENSION`,
`WARRANTY_EXTENSION`.

### `LineHierarchy`

- `record LineHierarchy(LineNumber lineNumber, LineRole role, Optional<LineNumber> parentLineNumber, boolean isMainComponent)`
- Factorías semánticas:
  - `standalone(LineNumber lineNumber)` → padre vacío, `isMainComponent = false`.
  - `packHeader(LineNumber lineNumber)` → padre vacío, `isMainComponent = false`.
  - `packComponent(LineNumber lineNumber, LineNumber parentLineNumber, boolean isMainComponent)` → padre obligatorio.
  - `workshopExtension(LineNumber lineNumber, LineNumber parentLineNumber)` → padre obligatorio, `isMainComponent = false`.
  - `warrantyExtension(LineNumber lineNumber, LineNumber parentLineNumber)` → padre obligatorio, `isMainComponent = false`.
- Invariantes (en las factorías):
  - `parentLineNumber` vacío **sólo** en `STANDALONE` y `PACK_HEADER`; obligatorio en el resto.
  - `isMainComponent` sólo puede ser `true` si `role == PACK_COMPONENT`.
  - el padre no puede ser la propia línea (`parent != lineNumber`).

### `Weight` (modificación del VO existente)

- `record Weight(BigDecimal kilograms)` (antes `value`).
- `create(BigDecimal)`: no nulo, `>= 0`, escala ≤ 3, `setScale(3, HALF_UP)`.
- Constante `public static final Weight ZERO = new Weight(new BigDecimal("0.000"))`.
- El test existente (`WeightTest`) se actualiza: el cero pasa a ser válido.

### `TariffCode`

- `record TariffCode(String code)`.
- `create(String raw)`: sanea (trim, mayúsculas, elimina espacios, `.` y `-`), rechaza vacío, longitud > 12 y caracteres no alfanuméricos.
- `find(String raw)`: camino tolerante → `Optional<TariffCode>` (vacío si el dato es nulo o queda vacío al sanear).

### `Quantity`

- `record Quantity(BigDecimal value)`.
- `create(BigDecimal)`: no nulo, **distinto de cero**, escala ≤ 3, `setScale(3, HALF_UP)`. Admite negativos (abonos), aunque el precio de una línea con cantidad negativa se rechaza (D7).

### `WarrantyType`

Enum: `NONE` (no imprime), `STANDARD` (imprime siempre), `RETURN_PERIOD` (devolución/prueba),
`EXTENDED`, `IN_SITU`. Método `prints()` → `this != NONE`.

### `WarrantyCoverage`

- `record WarrantyCoverage(WarrantyType type, int days)`.
- Factorías: `none()` (NONE, 0 días), `standard(int days)`, `returnPeriod(int days)`,
  `extended(int days)`, `inSitu(int days)`.
- Invariantes: `type` no nulo; `days >= 0`; `NONE` obliga a `days == 0`.

### `LineDiscount`

- `record LineDiscount(LineDiscountKind kind, List<BigDecimal> percentageSteps, Amount fixedAmount)`
  con el enum anidado `LineDiscountKind { NONE, PERCENTAGE_CASCADE, FIXED_AMOUNT }`.
- Factorías:
  - `none()` → sin descuento.
  - `percentageCascade(List<BigDecimal> percentages)` → cascada; cada porcentaje en `(0, 100]`, escala ≤ 2; lista no vacía.
  - `fixedAmount(Amount amount)` → importe fijo monetario.
- `Amount calculateDiscountAmount(Amount grossAmount)`:
  - `NONE` → importe cero en la divisa del bruto.
  - `FIXED_AMOUNT` → el importe fijo (su divisa debe coincidir con la del bruto).
  - `PERCENTAGE_CASCADE` → cascada sobre el bruto: por cada paso `p`, el descuento del paso
    es `restante * p / 100` (escala 2, `HALF_UP`) y el restante se reduce; el descuento
    total es `bruto - restante`. Ejemplo: bruto `100.00`, `10%+5%` → `14.50`.
- `String expression()` → forma textual para impresión: `""` (none), `"10%+5%"`
  (cascada, porcentajes sin ceros decimales), `"12.50 EUR"` (importe fijo).

### `LineCommercialPricing`

- `record LineCommercialPricing(Amount unitCost, Amount unitPrice, LineDiscount discount, Amount lineTotal)`.
- `create(Amount unitCost, Amount unitPrice, LineDiscount discount, Quantity quantity)`:
  - todos no nulos; **misma divisa** en `unitCost`, `unitPrice` y en el importe fijo del
    descuento;
  - bruto = `unitPrice * quantity` (escala 2, `HALF_UP`);
  - bruto negativo → `InvalidSalesNoteValueException` (D7);
  - `lineTotal` = bruto − descuento; si es negativo → `InvalidSalesNoteValueException`
    ("el descuento supera el bruto").
  - `lineTotal` se **calcula**, no se pasa: la invariante la posee el VO.

### `LineTaxInfo`

- `record LineTaxInfo(ProductVatType vatType, VatRate vatRate)`.
- `create(ProductVatType, VatRate)`: ambos no nulos.

### `LineDescription`

- `record LineDescription(String value)`.
- `create(String)`: no nulo, no blanco, longitud ≤ 250.

## Entidad `SalesNoteLine` (`com.digalco.erp.sales.note.domain.entities`)

- `public final class SalesNoteLine` con:
  - `LineHierarchy hierarchy`, `ProductSku sku` (de `shared`), `LineDescription description`,
    `Weight weight`, `Optional<TariffCode> tariffCode`, `Quantity quantity`,
    `WarrantyCoverage warranty`, `LineCommercialPricing pricing`, `LineTaxInfo taxInfo`.
  - Constructor canónico público **con cuerpo vacío** (asignación pura) — bypass de persistencia.
  - `create(...)` (mismos 9 argumentos): exige todos los sub-VOs no nulos (un `tariffCode`
    nulo se normaliza a `Optional.empty()`) y delega la coherencia de moneda en
    `LineCommercialPricing`.
  - Métodos delegados: `lineNumber()`, `role()`, `parentLineNumber()`, `isMainComponent()`,
    `lineTotal()`, `vatType()`.

## Integración en el agregado `SalesNote`

- Nuevo campo `List<SalesNoteLine> lines` (último parámetro del constructor canónico y de
  `create(...)`), inmutable mediante `List.copyOf`.
- `create(...)` valida, además de lo que ya validaba:

| # | Invariante de agregado | Error |
| --- | --- | --- |
| A1 | No hay dos líneas con el mismo `lineNumber` | `InvalidSalesNoteValueException` |
| A2 | Si una línea tiene `parentLineNumber`, el padre **existe** en la lista | `InvalidSalesNoteValueException` (huérfana) |
| A3 | El `lineNumber` del padre es **estrictamente menor** que el de la hija | `InvalidSalesNoteValueException` (precedencia; también rechaza ciclos) |
| A4 | El padre de un `PACK_COMPONENT` tiene rol `PACK_HEADER` | `InvalidSalesNoteValueException` |
| A5 | El padre de un `WORKSHOP_EXTENSION` / `WARRANTY_EXTENSION` tiene rol `STANDALONE` o `PACK_COMPONENT` | `InvalidSalesNoteValueException` |
| A6 | Una línea `PACK_HEADER` **no** tiene padre (no hay packs anidados) | `InvalidSalesNoteValueException` |
| A7 | Cada `PACK_HEADER` tiene ≥ 1 `PACK_COMPONENT` | `InvalidSalesNoteValueException` |
| A8 | Cada `PACK_HEADER` tiene **exactamente un** componente con `isMainComponent == true` | `InvalidSalesNoteValueException` |
| A9 | Ese componente principal es el **primero** del pack por número de línea | `InvalidSalesNoteValueException` |
| A10 | Todas las líneas usan la **divisa de la cabecera** (`currency.currency()`) | `InvalidSalesNoteValueException` |
| A11 | Una línea `PACK_HEADER` tiene `lineTotal` **cero** (D4) | `InvalidSalesNoteValueException` |
| A12 | La suma de `lineTotal` agrupada por `vatType` cuadra con la base del desglose de `DocumentTotals` (tolera el coste de portes, D9) | `InvalidSalesNoteValueException` |

## Promotion de `ProductSku` a `shared`

- `shared/domain/valueobjects/identity/ProductSku.java` (mover desde `catalog`) — sin
  cambios de comportamiento (`MAX_LENGTH = 20`).
- `shared/domain/exception/InvalidProductSkuException.java` (mover desde `catalog`).
- `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/identity/ProductSkuTest.java`
  (mover el test).
- Actualizar los imports en `catalog` (`Product`, `ProductApplicationMapper`,
  `ProductEntityMapper`, `ProductMother`, `ProductTest`).

## Checklist de tareas

- [x] **T1** — Feature document `odd/tasks/sales-note-lines-hierarchy.md` creado (status `in_progress` al abrirlo, `closed` al cerrarlo).
- [x] **T2** — Promotion de `ProductSku` + `InvalidProductSkuException` a `shared/` y
      actualización de imports en `catalog/`.
      Evidencia: `shared/domain/valueobjects/identity/ProductSku.java` +
      `shared/domain/exception/InvalidProductSkuException.java` creados; los originales de
      `catalog/` y su test eliminados; imports actualizados en `Product`,
      `ProductApplicationMapper`, `ProductEntityMapper`, `ProductTest` y `ProductMother`.
      `./mvnw -pl shared test` → 797 tests, 0 fallos; `./mvnw -pl catalog test` → 139 tests,
      0 fallos.
- [x] **T3** — VOs de jerarquía: `LineNumber`, `LineRole`, `LineHierarchy`.
      Evidencia: `LineNumberTest` (4 tests) y `LineHierarchyTest` (15 tests) en verde.
- [x] **T4** — VOs de soporte: `Weight` (relajado + `kilograms()` + `ZERO`), `TariffCode`,
      `Quantity`, `LineDescription`.
      Evidencia: `Weight` pasa a `>= 0` con `Weight.ZERO` y componente `kilograms()`;
      `WeightTest` (6 tests), `TariffCodeTest` (8), `QuantityTest` (5) y `LineDescriptionTest` (5)
      en verde.
- [x] **T5** — VOs de garantía: `WarrantyType`, `WarrantyCoverage`.
      Evidencia: `WarrantyCoverageTest` (9 tests) en verde.
- [x] **T6** — VOs comerciales: `LineDiscount`, `LineCommercialPricing`, `LineTaxInfo`.
      Evidencia: `LineDiscountTest` (15), `LineCommercialPricingTest` (8) y `LineTaxInfoTest` (3)
      en verde.
- [x] **T7** — Entidad `SalesNoteLine` (constructor bypass + `create(...)` + delegados).
      Evidencia: `SalesNoteLineTest` (14 tests) en verde.
- [x] **T8** — Agregado `SalesNote`: campo `lines` + invariantes A1..A12.
      Evidencia: `SalesNote.create(...)` y el constructor canónico aceptan `List<SalesNoteLine>`
      como último parámetro (inmutable vía `List.copyOf`); A1..A12 validados en `create(...)`.
- [x] **T9** — Tests unitarios de los VOs nuevos (`LineNumberTest`, `LineHierarchyTest`,
      `QuantityTest`, `TariffCodeTest`, `WarrantyCoverageTest`, `LineDiscountTest`,
      `LineCommercialPricingTest`, `LineTaxInfoTest`, `LineDescriptionTest`) y actualización
      de `WeightTest`.
      Evidencia: los nueve test classes nuevos existen y están en verde; `WeightTest` actualizado
      (el cero pasa a ser válido y se añade el test de `Weight.ZERO`).
- [x] **T10** — Tests de la entidad y del agregado: `SalesNoteLineTest`,
      `SalesNoteLinesIntegrityTest` (pack válido, pack anidado, componente sin pack,
      extensión colgada de un pack, huérfana, ciclo, falta de principal, divisa distinta) y
      actualización de `SalesNoteTest` con líneas coherentes con los totales.
      Evidencia: `SalesNoteLinesIntegrityTest` (20 tests) cubre los ocho escenarios; los fixtures
      de `SalesNoteTest` (27 tests) llevan líneas que cuadran con la base del desglose y el fixture
      de portes suma el coste de portes a la base (D9).
- [x] **T11** — Verificación: `./mvnw -pl shared install -DskipTests`,
      `./mvnw -pl catalog install -DskipTests`, `./mvnw -pl sales test`.
      Evidencia: `shared install` → BUILD SUCCESS; `catalog install` → BUILD SUCCESS;
      `sales test` → 233 tests, 0 fallos, 0 errores; `catalog test` → 139 tests, 0 fallos;
      `shared test` → 797 tests, 0 fallos.
- [x] **T12** — Índice ODD (`odd/README.md`): fila en la sección `sales`.
- [x] **T13** — Cerrar el documento: `status: closed` y checklist completo.

## Criterios de aceptación

- `./mvnw -pl sales test` termina con 0 fallos.
- `./mvnw -pl catalog test` y `./mvnw -pl shared test` siguen en verde tras la promoción.
- `grep -rn 'org.springframework\|jakarta.persistence' sales/src/main/java` → vacío.
- `grep -rn 'Lombok\|@Data\|@Builder' sales/src shared/src catalog/src` → vacío.
- Todo VO nuevo con invariante propia expone constructor canónico con cuerpo vacío y una
  factoría `create(...)` validada (ADR-007).
- La entidad `SalesNoteLine` es `public final class` con constructor canónico público.
- El guard `sales_subdomains_do_not_reference_each_other` sigue en verde.

## TDD mode

**Aplicable — TDD estricto** (`skills/tdd-strict/SKILL.md`). Hay invariantes de dominio
verificables (jerarquía, descendencia, packs, moneda, cuadre con los totales). Runner:
`./mvnw -pl sales test` (JUnit 5 + AssertJ). El dominio es Java puro: **no se mockea nada**.

Ciclo: test rojo (por la razón correcta) → implementación mínima → refactor con la suite en
verde. Un test por comportamiento, con su rama de error.

## Follow-ups

1. **Tipo monetario con signo.** `Amount` es no negativo; un abono (cantidad negativa) no es
   representable a nivel de línea ni de cabecera. Requiere un VO monetario firmado (ADR).
2. **Convención de portes `PAID`/`DUE`** frente al ERP: hoy el agregado tolera ambas
   lecturas (D9). Hay que confirmar cuál aplica y fijar la regla.
3. **Techo de `LineDescription` (250)** y **`TariffCode` (12)**: provisionales, pendientes
   de contrastar con las columnas reales de Wingest.
4. **`Weight.ZERO` y peso cero en los portes**: `ShippingDetails` hereda ahora la semántica
   "peso ≥ 0"; hay que decidir si el peso de un bulto puede ser cero o debe ser nulo.
5. **Línea hija sin padre en el camino de bypass**: la invariante "un `PACK_COMPONENT` exige
   padre" la posee `LineHierarchy.create(...)`; una línea construida por el constructor
   canónico (bypass de persistencia) con rol de hijo y sin padre no la viola el agregado.
   Hoy el agregado no la rechaza: revisar si debe hacerlo cuando exista el mapper
   Entity → Domain.
6. **Grep de Lombok**: el criterio `grep -rn 'Lombok\|@Data\|@Builder'` casa con los
   `@DataJpaTest` preexistentes de `shared/` y `catalog/`. Con frontier word (`@Data\b`)
   el resultado es vacío. El criterio del documento debería usar la frontier word.

## Desviaciones respecto al diseño

1. **`LineHierarchy.create(LineNumber, LineRole, Optional<LineNumber>, boolean)`**: el
   documento listaba sólo las cinco factorías semánticas, pero sin una factoría genérica
   las invariantes "padre vacío sólo en `STANDALONE`/`PACK_HEADER`" e "`isMainComponent`
   sólo en `PACK_COMPONENT`" no son verificables (las factorías semánticas nunca producen
   las combinaciones ilegales). Es el camino validado genérico de ADR-007; las factorías
   semánticas delegan en él.
2. **`SalesNoteLine.create(...)` recibe un `TariffCode` anulable** (normalizado a
   `Optional.empty()`), mientras que el constructor canónico recibe el `Optional<TariffCode>`
   del campo. Con `Optional` en ambos sitios, los `null` literales de los call sites
   quedarían ambiguos.
3. **A12 (D9)**: la diferencia tolerada entre la base del desglose y la suma de las líneas
   es exactamente el coste de portes, y sólo en el tipo de IVA del propio porte
   (`ShippingDetails.freightVatType()`). Sin coste deportes configurado, cualquier
   diferencia se rechaza.
4. **Accesores delegados null-safe** en `SalesNoteLine` (`parentLineNumber()` →
   `Optional.empty()`, `lineTotal()` → `null`): el camino de bypass de ADR-007 no debe
   lanzar `NullPointerException` sobre una fila legacy.

## Estado

**CLOSED** — T1..T13 completados. Verificación en verde.

## Verificación

Verificación directa del owner (un único ciclo, sin iteración recursiva):

```
./mvnw -pl sales test   → Tests run: 233, Failures: 0, Errors: 0, Skipped: 0
                          BUILD SUCCESS
```

Verificación del ciclo de implementación (worker):

```
./mvnw -pl shared install -DskipTests   → BUILD SUCCESS
./mvnw -pl catalog install -DskipTests  → BUILD SUCCESS
./mvnw -pl sales test                   → 233 tests, 0 fallos
./mvnw -pl catalog test                  → 139 tests, 0 fallos
./mvnw -pl shared test                   → 797 tests, 0 fallos
```

Comprobaciones de aceptación:

```
grep -rn "org.springframework\|jakarta.persistence" sales/src/main/java   → vacío
grep -rn "Lombok\|@Data\b\|@Builder" sales/src shared/src catalog/src      → vacío
```

## Ficheros relevantes

- `sales/src/main/java/com/digalco/erp/sales/note/domain/valueobjects/` — VOs de línea
  (`LineNumber`, `LineRole`, `LineHierarchy`, `Quantity`, `TariffCode`, `Weight`,
  `LineDescription`, `WarrantyType`, `WarrantyCoverage`, `LineDiscount`,
  `LineCommercialPricing`, `LineTaxInfo`).
- `sales/src/main/java/com/digalco/erp/sales/note/domain/entities/SalesNoteLine.java` —
  entidad de línea con constructor bypass y factoría validada.
- `sales/src/main/java/com/digalco/erp/sales/note/domain/entities/SalesNote.java` —
  agregado con la colección `lines` y las invariantes A1..A12.
- `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/identity/ProductSku.java` —
  VO de SKU promocionado desde `catalog/`.

