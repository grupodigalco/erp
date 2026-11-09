# ADR-054: Política compartida de escala, redondeo y tipos monetarios

## Metadata

| Campo | Valor |
|---|---|
| **Estado** | Aceptado |
| **Fecha** | 2026-11-09 |
| **Alcance** | `shared/`, `sales/`, `purchase/` |
| **Modifica** | — (nueva política; no contradice ningún ADR anterior) |
| **Decisiones relacionadas** | ADR-002 §5 (Clean Architecture), ADR-005 §6 (VO transversal en `shared/`), ADR-007 (doble camino de construcción de un VO), ADR-021 (utilidades transversales), ADR-024 (idioma del código), ADR-040 / ADR-045 (auditoría de consistencia), ADR-050 (contrato HTTP de error), ADR-053 (VO tipado `SalesNoteId`) |

---

## 1. Contexto

### 1.1 La política decimal estaba duplicada y dispersa

El bridge manejaba importes y cantidades con tres constantes y dos mecánicas repetidas:

| Artefacto | Duplicación |
|---|---|
| `shared/.../money/Amount.java` | `SCALE = 2` + `RoundingMode.HALF_UP` propios |
| `purchase/.../vo/MonetaryAmount.java` | `SCALE = 2` + `RoundingMode.HALF_UP` propios |
| `sales/.../mapper/SalesNoteDefaults.java` | `scale(...)`, `zero(...)`, `AMOUNT_SCALE = 6` |
| `purchase/.../mapper/PurchaseNoteDefaults.java` | `scale(...)`, `zero(...)`, `AMOUNT_SCALE = 6`, `DISCOUNT_SCALE = 2` |
| `sales/.../mapper/line/SalesNoteLinePricingMapper.java` | `DISCOUNT_SCALE = 2` usado **para importes monetarios** |

Las cuatro últimas filas son la misma mecánica escrita dos veces, y la última confunde la escala
del **porcentaje de descuento** con la escala del **importe monetario**: un `DISCOUNT_SCALE = 2`
usado para escalar el coste unitario, el precio unitario y el total de la línea.

### 1.2 El contrato con Datom se rompía por un tercer decimal

`Amount.create(...)` **rechazaba** cualquier importe con más de dos decimales
(`InvalidAmountException: more than 2 decimals`). Datom envía importes con la precisión que
usa en su propio ERP; un tercer decimal convertía una sincronización válida en un error. El
bridge no puede romper un payload que el consumidor ya envía.

### 1.3 Los importes negativos no tienen serie que los respalde

`purchase` no modela ninguna serie rectificativa ni de crédito. En `sales` existe la serie
rectificativa a nivel de cabecera (`BillingSeries.RECTIFYING`, ADR-042), pero **el importe de la
línea nunca es negativo** en ninguno de los dos módulos: el descuento se modela como porcentaje o
como importe fijo sobre un bruto positivo, y el propio dominio de `sales` rechaza un bruto
negativo (`LineCommercialPricing`). Por tanto un importe negativo no es representable y debe
rechazarse, no truncarse.

### 1.4 La cantidad, en cambio, **sí** tiene una serie que la respalda

La **cantidad** es el caso contrario: una línea rectificativa de `sales` lleva cantidad negativa
**por diseño** — el dominio cuenta los números de serie por el valor absoluto de la cantidad
(`SalesNoteLine.requiredUnitCount`) y las asignaciones de lote se suman con el mismo signo. El
valor de la cantidad es, por tanto, una **magnitud con signo**, y su invariante ("la cantidad sólo
es negativa en una factura rectificativa") **no puede vivir en el value object**: `Quantity` no
conoce la serie de facturación de la factura. La invariante pertenece al **agregado**
(ADR-007 §3.4).

---

## 2. Decisión

### 2.1 Un único dueño de la política decimal

La política vive en `shared/`, en el **paquete de dominio**, para que los VOs de `shared`, `sales`
y `purchase` la alcancen sin ningún import de framework:

`shared/domain/valueobjects/money/DecimalScales.java`

Es una **política**, no un value object: clase final con constructor privado y miembros estáticos.
No contiene reglas de negocio, ni HTTP, ni JPA.

| Miembro | Valor | Significado |
|---|---|---|
| `MONEY_SCALE` | `2` | la escala **de dominio** de un importe monetario |
| `COLUMN_SCALE` | `6` | la escala **física** de las columnas `numeric(19,6)` de Wingest |
| `ROUNDING_MODE` | `RoundingMode.HALF_UP` | el único modo de redondeo del bridge |
| `scale(BigDecimal, int)` | — | `null` → `null`; si no, `setScale(scale, HALF_UP)` |
| `zero(int)` | — | `BigDecimal.ZERO` con la escala pedida |

> **`MONEY_SCALE` y `COLUMN_SCALE` no son la misma cosa.** La escala de dominio es la que lleva
> un importe monetario en el dominio; la escala de columna es la que almacena la columna física.
> La auditoría de consistencia (ADR-040 / ADR-045) compara **las dos partes a escala de columna**,
> y por eso los mappers de snapshot siguen normalizando a `COLUMN_SCALE`: ese comportamiento **no
> cambia**.

### 2.2 Los importes monetarios: escala 2, `HALF_UP`, sin negativos

1. **Escala de dominio: 2 decimales**, redondeo explícito `HALF_UP`.
2. **Un importe con más de 2 decimales se REDONDEA, no se rechaza.** Antes `Amount.create` lo
   rechazaba (400); ahora el importe se redondea a dos decimales y la sincronización continúa
   (200). La razón es la **preservación del contrato con Datom**: un payload que el consumidor ya
   envía no puede empezar a fallar por un tercer decimal.
3. **Los importes negativos se rechazan con estrictez.** No existe serie de crédito ni rectificativa
   que los respalde (§1.3). `Amount` (shared) y `MonetaryAmount` (purchase) lanzan su excepción de
   dominio (`InvalidAmountException` / `InvalidPurchaseNoteValueException`), ambas
   `MalformedPayloadException` → **400**.

### 2.3 Las cantidades: escala propia de cada módulo, y el signo pertenece al documento

1. **La escala de la cantidad se mantiene como está en cada módulo**: `sales` en **3** decimales y
   `purchase` en **6** decimales. **No se unifican.**
2. **La divergencia es DELIBERADA** (decisión del owner, 2026-11-09): subir `sales` a 6 o bajar
   `purchase` a 3 habría abierto una divergencia de contrato con Datom en el otro módulo. La
   divergencia se documenta aquí y en el feature document para que nadie la "arregle" por su cuenta.
3. **El signo de la cantidad depende de la serie de facturación, así que la invariante vive en el
   AGREGADO, nunca en el value object** (ADR-007 §3.4: el agregado compone los VOs y es quien
   conoce la serie):
   - **`purchase`**: no modela ninguna serie rectificativa ni de crédito, así que **una cantidad
     negativa se rechaza** en el VO (`InvalidPurchaseNoteValueException` → 400).
   - **`sales`**: modela la serie rectificativa (`BillingSeries.RECTIFYING`, ADR-042) y una línea
     rectificativa **legítimamente** lleva cantidad negativa. Por tanto
     `sales.Quantity` **acepta** un valor negativo: es una magnitud con signo, no un invariante
     positivo. La regla la impone `SalesNote.create(...)`:
     **una cantidad de línea negativa sólo es admisible cuando la serie de la factura es
     `RECTIFYING`**; en cualquier otra serie (`MAIN`, `REVERSE_CHARGE`) el agregado la rechaza con
     `InvalidSalesNoteValueException` (400).
   - El **constructor canónico (bypass) del agregado no impone la regla**: una fila legada con una
     cantidad negativa debe seguir cargándose (ADR-007 §3.1).
4. **El tratamiento del cero no cambia**: `sales` sigue rechazando el cero ("must not be zero") y
   `purchase` lo sigue admitiendo, como hasta ahora.

### 2.4 La aritmética de la conversión de divisa no cambia

`SalesNoteCurrencyConversion` sigue trabajando a **escala de columna (6)**: es la aritmética del
adaptador contra la columna física. Lo que cambia es el **punto de llegada**:

- el **importe final** que vuelve al dominio se redondea a la **escala de dominio (2)** con
  `HALF_UP` (`DecimalScales.MONEY_SCALE`);
- la **precisión intermedia** de la conversión se queda en 6 decimales.

El **round-trip a escala de columna no es idempotente** (y no se corrige en esta tarea): convertir
un importe a la divisa del documento a 6 decimales y de vuelta a la divisa base no devuelve
exactamente el importe original cuando el producto `importe × tipo de cambio` tiene más de 6
decimales. El comportamiento queda fijado por un test
(`SalesNoteCurrencyConversionTest.the_round_trip_through_the_column_scale_is_not_idempotent`) para
que nadie lo descubra por sorpresa.

### 2.5 Los porcentajes de descuento son una tasa, no un importe

`TANDTO` es una columna de **porcentaje**: su escala (2 decimales) sigue declarándose en el módulo
que escribe la columna (`SalesNoteDefaults.DISCOUNT_PERCENTAGE_SCALE` y
`PurchaseNoteDefaults.DISCOUNT_PERCENTAGE_SCALE`), con el nombre corregido para que no se confunda
con la escala del importe. Las dos cascadas de redondeo del descuento de `sales` (`LineDiscount`
—importe descontado— y `SalesNoteLinePricingMapper` —porcentaje efectivo—) siguen siendo **dos
semánticas distintas**, pero ambas toman su **mecánica** de `DecimalScales`:
`DecimalScales.ROUNDING_MODE` para las divisiones y `DecimalScales.scale(...)` para el redondeo
final. La precisión intermedia de la división (10 decimales) es una precisión de cálculo, no una
escala de valor almacenado, y por eso vive como constante del mapper (`DIVISION_PRECISION`).

### 2.6 Regla dura: nunca `new BigDecimal(double)`

El repositorio tiene **cero** construcciones `new BigDecimal(double|float)`: toda construcción usa
un literal `String`. Esa regla se **codifica**:

- `test-support/.../architecture/LayerDependencyScanner.precisionLosingConstructors(...)` detecta
  (a) todo `new BigDecimal(...)` cuyo argumento **no** es un literal `String` ni una llamada
  `BigDecimal.valueOf(...)`, y (b) todo `double`/`float`/`Double`/`Float` en una **firma
  monetaria o de cantidad**;
- tres guardas de arquitectura nuevas (una por módulo: `shared`, `sales`, `purchase`) comprueban
  que el **paquete de dominio** de cada módulo no contiene ninguna construcción que pierda
  precisión.

El escáner es consciente de comentarios y de cadenas: un `new BigDecimal(0.1)` dentro de un
comentario no se reporta, y un `new BigDecimal("0.10")` tampoco.

---

## 3. Consecuencias

### 3.1 Positivas

- **Una sola fuente de verdad** para la escala y el redondeo: `DecimalScales`. Un cambio de la
  política se hace en un fichero y los tres módulos lo heredan.
- **El contrato con Datom se ensancha en lugar de romperse**: un importe con más de dos decimales
  pasa de 400 a 200 con el importe redondeado.
- **La duplicación de la mecánica decimal desaparece**: `SalesNoteDefaults` y `PurchaseNoteDefaults`
  ya no declaran `scale(...)`, `zero(...)` ni `AMOUNT_SCALE`.
- **Una constante mal nombrada deja de exista**: `DISCOUNT_SCALE` (que escalaba importes) se
  substituye por `DISCOUNT_PERCENTAGE_SCALE` (una tasa) y por `DecimalScales.MONEY_SCALE` (un
  importe).
- **La regla de precisión queda vigilada por el build**, no por la memoria de quien escribe.
- **La invariante del signo de la cantidad vive donde puede vivir**: en el agregado, que es el
  único que conoce la serie de facturación, y no en el value object, que no la conoce (ADR-007
  §3.4). El VO `Quantity` de `sales` conserva su semántica de magnitud con signo.

### 3.2 Negativas (aceptadas)

- **Una factura de `sales` que no es rectificativa y trae una línea con cantidad negativa pasa a
  rechazarse con 400.** Antes esa combinación se aceptaba (el VO `Quantity` no miraba el signo y el
  agregado no conocía la serie). Ahora el agregado la rechaza (§2.3). **Es un endurecimiento
  deliberado** (decisión del owner: los negativos se rechazan *salvo que correspondan a una
  rectificación*), y afecta al camino de escritura (`SalesNoteDtoMapper` → `SalesNote.create`).
- **La divergencia de escala de las cantidades entre módulos es deliberada** (§2.3): `shared` no
  puede definir una escala de cantidad única sin romper uno de los dos contratos.
- **La cantidad negativa de `sales` sigue siendo representable**: el VO la acepta y el agregado
  sólo la admite en una factura rectificativa, de modo que el caso de uso del albarán rectificativo
  no se cierra.

---

## 4. Deuda y seguimiento

1. **Los importes de `sales` con serie rectificativa**: `BillingSeries.RECTIFYING` existe a nivel de
   cabecera (ADR-042) pero **ningún importe del dominio de `sales` puede ser negativo**:
   `LineCommercialPricing.create` rechaza un bruto negativo ("must not be negative because a
   negative line amount is not representable"), `DocumentTotals.create` y `VatBreakdownLine.create`
   rechazan importes negativos, y `Amount.create` (shared) los rechaza también. Por tanto la
   rectificación de `sales` se expresa con la **serie** y con el **signo de la cantidad**, no con
   importes negativos. Si en el futuro `sales` modelara importes negativos, esta decisión (el
   rechazo del importe negativo) debe revisarse.
2. **`REVERSE_CHARGE` no es una serie rectificativa**: la regla de §2.3 la trata como una serie no
   rectificativa, así que sus líneas llevan cantidad positiva. Si el negocio definiera otra cosa,
   la regla se ajusta en `SalesNote.requireLineQuantitySigns`.
3. **Literales `2` de escala de dinero en la infraestructura de `sales`** (fuera de la superficie
   de edición de esta tarea): `SalesNoteTotalsMapper.scaledAmount` y `SalesNoteTotalsMapper.amount`
   (`sales/.../mapper/totals/SalesNoteTotalsMapper.java:160` y `:164`) y
   `SalesNoteShippingMapper.amount` (`sales/.../mapper/shipping/SalesNoteShippingMapper.java:179`)
   siguen escribiendo `setScale(2, RoundingMode.HALF_UP)` a mano. Deberían usar
   `DecimalScales.MONEY_SCALE` y `DecimalScales.ROUNDING_MODE`. Los `setScale(2)` de
   `SalesNoteTaxConfigurationMapper` (línea 81) y `SalesNoteTotalsMapper` (líneas 101 y 131) son
   **tasas** (tipos de IVA y de retención), no importes, y quedan fuera de esta política.

---

## 5. Alcance explícitamente EXCLUIDO

Esta política **no toca** y **no redefine** las reglas de:

| Concepto | Dónde vive | Por qué queda fuera |
|---|---|---|
| Tipo de IVA (`VatRate`) | `sales/.../valueobjects/VatRate.java` | es una **tasa**, no un importe monetario |
| Tipo de retención (`WithholdingRate`) | `shared/.../tax/WithholdingRate.java` | es una **tasa** |
| Tipo de cambio (`ExchangeRate`) | `shared/.../money/ExchangeRate.java` | es un **factor**, con su propia escala (8 decimales en la columna) |
| Porcentaje de descuento (`TANDTO`) | `sales` / `purchase` (columna) | es una **tasa**; su escala (2) sigue en el módulo que escribe la columna |
| Peso (`Weight`) | `sales/.../valueobjects/Weight.java` | es una **magnitud**, no un importe |
| **Límite de crédito** (`CreditRisk`) | `customer/.../valueobjects/CreditRisk.java` | es un **límite** del cliente, no el importe de un documento: sus reglas (y su igualdad numérica) quedan intactas |
| Aritmética de la conversión de divisa | `sales/.../mapper/SalesNoteCurrencyConversion.java` | sólo se fija el **punto de llegada** (escala de dominio); la aritmética no cambia (§2.4) |
| **Importe negativo** | `shared.Amount`, `purchase.MonetaryAmount` | en `purchase` no hay serie rectificativa; en `sales` el importe de línea nunca puede ser negativo (§4.1), así que la regla del importe no admite excepciones |

---

## 6. Referencias cruzadas

- **ADR-002 §5** — Clean Architecture: `shared/domain/` es Java puro; la política decimal no
  importa ningún framework, y por eso los tres dominios la comparten.
- **ADR-005 §6** — criterio de ≥ 2 consumidores: la política decimal la consumen `shared`, `sales`
  y `purchase`, así que vive en `shared/`.
- **ADR-007** — doble camino de construcción: `Amount`, `MonetaryAmount` y `Quantity` validan en
  `create(...)` y el constructor canónico es un bypass; §3.4 — el **agregado** es quien compone los
  VOs y quien puede validar la invariante que depende de la serie de facturación (§2.3).
- **ADR-021** — las utilidades transversales se unifican en `shared/` **y no se crean wrappers por
  módulo**: `SalesNoteDefaults` y `PurchaseNoteDefaults` **dejan** de declarar `scale(...)` y
  `zero(...)` en lugar de delegar.
- **ADR-024** — el código, los identificadores y los comentarios están en inglés; este documento y
  el feature document, en español.
- **ADR-040 / ADR-045** — la auditoría de consistencia compara a escala de columna (6): el
  comportamiento de los mappers de snapshot **no cambia** y sus tablas de escala siguen siendo
  correctas.
- **ADR-050** — `MalformedPayloadException` → 400: los nuevos rechazos (importe negativo, cantidad
  negativa) responden 400, y ningún otro status cambia.
- `odd/tasks/task-19-monetary-scale-and-rounding-policy.md` — feature document de TASK-19.
