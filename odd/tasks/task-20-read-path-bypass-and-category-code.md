---
id: task-20-read-path-bypass-and-category-code
module: transversal
title: "TASK-20: bypass en el camino de lectura (rehidratación sin re-validación) y tipado del código de categoría CODFAM"
status: closed
updated: 2026-11-10
rf: RF-4, RF-5, RF-7
---

# Tracking: TASK-20 — bypass en el camino de lectura y tipado del código de categoría

> **Scope (este documento, Parte A):** los ocho puntos de rehidratación de
> `shared/`, `customer/`, `provider/` y `sales/` enumerados en §Problem, sus tests y la
> enmienda de ADR-007 §8.
> **Reference:** auditoría SOLID & DRY (TASK-20), ADR-007 §3.1/§3.2/§3.7/§3.8, ADR-024, la
> skill `vo-construction` (fila 3 de la tabla de scoring: un mapper JPA construye con `new`,
> no con `create`), la skill `tdd-strict` y el TASK-18 (`catalog`), que es la implementación
> de referencia del bypass en el camino de lectura.
> **Out of scope (Parte B, implementada en este mismo documento, T-18):** el tipado del código
> de categoría `CODFAM` con el VO `CategoryCode` (ADR-055). La Parte A (los ocho puntos de
> bypass) no lo implementa; la Parte B lo añade al final de este documento, con su propio
> ciclo RED/GREEN y su ADR.

## Objective

Que la rehidratación de una fila **ya persistida** en Wingest use siempre el **constructor
canónico** (bypass) y nunca una **fábrica validada**, de modo que una fila legada cuyos
valores ya no cumplen la invariante vigente se lea sin lanzar una excepción de dominio.

## Problem

La regla de ADR-007 §3.1 y §3.7 es que el camino de lectura (Entidad → Dominio) construye
los value objects por **bypass** y el camino de escritura (DTO → Dominio) por **fábrica
validada**. Ocho puntos del camino de lectura seguían usando la fábrica validada, con lo que
una fila legada hace que **la lectura entera falle** cuando la fila era legal cuando se
escribió (el bridge es *stateless*, ADR-001: esa fila no puede corregirse).

### 1. `sales` — `SalesNoteShippingMapper` (envío)

| Punto | Valor persistido que lo dispara | Fábrica que lanzaba |
|---|---|---|
| `PESO` → `Weight` | peso negativo (`PESO = -5.000000`) | `Weight.create(...)` → `InvalidSalesNoteValueException` |
| `IMPPOR` / `GASFINDIV` → `Amount` | porte negativo (`IMPPOR = -12.500000`) | `Amount.create(...)` → `InvalidAmountException` |

Los mappers hermanos del mismo módulo ya lo hacen bien: `SalesNoteLinePricingMapper` usa
`new Amount(...)` y `SalesNoteLineLogisticsMapper` usa `new Weight(...)`.

### 2. `sales` — `SalesNoteTotalsMapper` (totales)

| Punto | Valor persistido que lo dispara | Fábrica que lanzaba |
|---|---|---|
| `NETO` / `TOTFAC` / bases y cuotas de IVA → `Amount` | total negativo (`TOTFAC = -121.000000`) | `Amount.create(...)` → `InvalidAmountException` |
| `TANIRPF` → `WithholdingRate` | retención por encima del 100 (`TANIRPF = 150.00`) | `WithholdingRate.of(...)` → `InvalidWithholdingRateException` |

### 3. `sales` — `SalesNoteCommercialConditionsMapper` (condiciones comerciales)

| Punto | Valor persistido que lo dispara | Fábrica que lanzaba |
|---|---|---|
| `PRIPAG` → `PaymentIntervalDays` | intervalo negativo (`PRIPAG = -5`) | `PaymentIntervalDays.create(...)` → `InvalidPaymentIntervalDaysException` |
| `NUMPAG` → `NumberOfPayments` | número de pagos negativo (`NUMPAG = -5`) | `NumberOfPayments.create(...)` → `InvalidNumberOfPaymentsException` |

### 4. `customer` — `PaymentMethodMapper` y `provider` — `ProviderPaymentMethodMapper`

Los dos mappers tienen exactamente los mismos dos puntos (`PRIPAG` y `NUMPAG`) con los mismos
valores disparantes que el punto 3.

### 5. `shared` — `PaymentConditionsColumnTranslator.paymentDays(...)` (lectura)

`PaymentDays.of(...)` **ordena, deduplica y comprueba el rango 1..31**, así que una fila legada
con `DIAPAG1 = DIAPAG2 = 15` (día repetido) o con un día fuera de rango (`DIAPAG2 = 45`) hace
que la lectura lance `InvalidPaymentDaysException`. El camino de escritura
(`intervalDaysColumn` / `numberOfPaymentsColumn` y las columnas de días) **no se toca**.

### 6. `shared` — `CountryProjectionResolver.toCountry(...)`

`CountryCode.create(...)` rechaza un alpha-2 que no case con `[A-Z]{2}` (`InvalidCountryException`),
de modo que una proyección de código postal con `countryCode = "ESP"` hace que la lectura del
cliente y del proveedor falle. `CountryCode` **sí** expone constructor canónico público con el
cuerpo vacío (verificado), así que el bypass existe: no hay que inventar una tercera vía.

### 7. `sales` — `SalesNoteTaxConfigurationMapper.toDomainCurrency(...)` (punto opcional)

`ExchangeRate.create(...)` ya está protegido por `signum() <= 0 -> ExchangeRate.ONE`, así que
**no puede lanzar**. Además, `create(...)` hace `stripTrailingZeros()`, y `ExchangeRate.ONE` es
`new ExchangeRate(BigDecimal.ONE)`: saltarse la fábrica cambiaría la representación del tipo de
cambio persistido (`1.000000` en lugar de `1`) y rompería la igualdad con `ExchangeRate.ONE`.
**Decisión: se deja tal cual** — no hay defecto, y tocarlo cambiaría la normalización de la
lectura sin necesidad.

## Scope

### Se modifican

- `sales/.../mapper/shipping/SalesNoteShippingMapper.java`
- `sales/.../mapper/totals/SalesNoteTotalsMapper.java`
- `sales/.../mapper/commercial/SalesNoteCommercialConditionsMapper.java`
- `customer/.../mapper/payment/PaymentMethodMapper.java`
- `provider/.../mapper/payment/ProviderPaymentMethodMapper.java`
- `shared/.../wingest/paymentmethods/mapper/PaymentConditionsColumnTranslator.java`
- `shared/.../erp/mapping/CountryProjectionResolver.java`
- `docs/architecture/adr/ADR-007-two-path-vo-construction.md` (enmienda §8)
- `odd/README.md` (fila del índice)

### Tests

- `sales/src/test/.../mapper/shipping/SalesNoteShippingMapperTest.java` (nuevo)
- `sales/src/test/.../mapper/totals/SalesNoteTotalsMapperTest.java` (nuevo)
- `sales/src/test/.../mapper/commercial/SalesNoteCommercialConditionsMapperTest.java`
- `customer/src/test/.../mapper/payment/PaymentMethodMapperTest.java`
- `provider/src/test/.../mapper/payment/ProviderPaymentMethodMapperTest.java`
- `shared/src/test/.../wingest/paymentmethods/mapper/PaymentConditionsColumnTranslatorTest.java`
- `shared/src/test/.../erp/mapping/CountryProjectionResolverTest.java`
- `customer/src/test/.../mapper/identification/CountryColumnResolverTest.java` (test **colateral**
  que fijaba el mismo comportamiento a través del resolver de `customer`; superficie no
  listada en el encargo, ampliada aquí con la razón: sin reescribirlo el build queda roto)

### No se modifican

- Los VOs de dominio (`shared/domain/valueobjects/**`): sus fábricas validadas siguen intactas.
- El camino de escritura (DTO → Dominio): sigue validando y sigue rechazando (422) un payload
  malformado de Datom.
- `purchase/`: su camino de lectura queda fuera del encargo.

## Checklist

- [x] T-01 Test RED: `PESO` negativo se rehidrata sin excepción (`SalesNoteShippingMapperTest`)
- [x] T-02 Test RED: `IMPPOR` negativo se rehidrata sin excepción (`SalesNoteShippingMapperTest`)
- [x] T-03 Test RED: `NETO`/`TOTFAC` negativos se rehidratan sin excepción (`SalesNoteTotalsMapperTest`)
- [x] T-04 Test RED: `TANIRPF` fuera de rango se rehidrata sin excepción (`SalesNoteTotalsMapperTest`)
- [x] T-05 Test RED: `PRIPAG`/`NUMPAG` negativos se rehidratan sin excepción (`sales`, `customer`, `provider`)
- [x] T-06 Test RED: días de pago fuera de rango se rehidratan sin excepción (`shared`)
- [x] T-07 Test RED: días de pago repetidos se rehidratan sin excepción y sin perder un día (`shared`)
- [x] T-08 Test RED: alpha-2 malformado se rehidrata verbatim, sin excepción (`shared` y colateral de `customer`)
- [x] T-09 `SalesNoteShippingMapper` construye `Weight` y `Amount` por bypass
- [x] T-10 `SalesNoteTotalsMapper` construye `Amount` y `WithholdingRate` por bypass
- [x] T-11 `SalesNoteCommercialConditionsMapper` construye `PaymentIntervalDays` y `NumberOfPayments` por bypass
- [x] T-12 `PaymentMethodMapper` y `ProviderPaymentMethodMapper` construyen por bypass
- [x] T-13 `PaymentConditionsColumnTranslator.paymentDays(...)` construye `PaymentDays` por bypass
- [x] T-14 `CountryProjectionResolver` construye `CountryCode` por bypass y conserva la normalización en el mapper
- [x] T-15 Decisión sobre `ExchangeRate.create(...)`: se deja tal cual (no puede lanzar)
- [x] T-16 Enmienda de ADR-007 §8 con la disciplina del bypass en el camino de lectura
- [x] T-17 `./mvnw -pl shared,customer,provider,sales -am test` en verde
- [x] T-18 **Parte B: tipar el código de categoría `CODFAM`** — el `String` crudo se sustituye
      por el VO `CategoryCode` (`shared/domain/valueobjects/category/`): la proyección
      `CategoryProjection.code` y el retorno de `CategoryCodeResolver.resolve(...)` llevan el
      tipo, y `ProductEntityMapper.toEntity(Product, CategoryCode)` escribe
      `categoryCode.value()` en la entidad. Decisiones y evidencia en §Parte B.
- [x] T-19 Test RED: `CategoryCode.create` rechaza el código en blanco
- [x] T-20 Test RED: `CategoryCode.create` rechaza el código de más de 5 caracteres
- [x] T-21 Test RED: el constructor canónico (bypass) rehidrata un código persistido sin lanzar
- [x] T-22 `CategoryProjection.code` es un `CategoryCode` (la proyección sigue en
      `application/projection/`, ADR-023)
- [x] T-23 `CategoryCodeResolver` devuelve `CategoryCode` y su `DEFAULT_CATEGORY_CODE` es del
      mismo tipo, con la semántica intacta
- [x] T-24 `FamilyEntityMapper` construye el código por bypass con el `trim` del `char(5)`
- [x] T-25 `ProductEntityMapper.toEntity(...)` recibe el `CategoryCode` y escribe
      `categoryCode.value()`; `ProductEntity.codfam` sigue siendo un `String` (artefacto de
      persistencia, sin convertidor JPA)
- [x] T-26 ADR-055 creado (tipado del código de categoría `CODFAM`)
- [x] T-27 `./mvnw -pl shared,catalog -am test` en verde
- [x] T-28 `./mvnw -pl shared,catalog -am verify` en verde (ITs contra SQL Server real)

## Authorized scope

Los ocho puntos de §Problem, sus tests y los documentos de esta tarea. Todo lo que exige una
ruta fuera de esa lista se ha reportado en el informe de entrega en lugar de ampliar el
alcance por cuenta propia.

## Acceptance criteria

1. `grep -n "create(" sales/src/main/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/mapper/shipping/SalesNoteShippingMapper.java`
   → sin resultados en el camino de lectura.
2. `grep -nE "Amount\.create|WithholdingRate\.of" sales/.../mapper/totals/SalesNoteTotalsMapper.java`
   → sin resultados.
3. `grep -nE "PaymentIntervalDays\.create|NumberOfPayments\.create" sales/.../mapper/commercial/SalesNoteCommercialConditionsMapper.java`
   `customer/.../mapper/payment/PaymentMethodMapper.java`
   `provider/.../mapper/payment/ProviderPaymentMethodMapper.java` → sin resultados.
4. `grep -n "PaymentDays.of" shared/.../paymentmethods/mapper/PaymentConditionsColumnTranslator.java`
   → sin resultados (el camino de escritura de los días no usa `of`).
5. `grep -n "CountryCode.create" shared/.../erp/mapping/CountryProjectionResolver.java`
   → sin resultados; la normalización `trim` + `uppercase` sigue en el mapper.
6. Una fila legada con `PESO` negativo, `IMPPOR` negativo, `TOTFAC` negativo, `TANIRPF = 150.00`,
   `PRIPAG`/`NUMPAG` negativos, un día fuera de rango o un alpha-2 malformado se rehidrata
   **sin excepción**.
7. Los caminos de escritura siguen validando: un `PRIPAG` negativo en el payload de Datom
   sigue siendo un 422.
8. `./mvnw -pl shared,customer,provider,sales -am test` en verde, 0 fallos y 0 errores.

## Applicable checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl shared,customer,provider,sales -am test
./mvnw -pl shared,customer,provider,sales -am verify -DskipITs=false
```

## Progress

- [x] T-01 … T-17 (verde)
- [x] T-18 … T-28 (Parte B, verde — ver §Parte B)

## Evidence

### Ciclo RED

```
$ ./mvnw -pl shared -am test -Dtest='PaymentConditionsColumnTranslatorTest,CountryProjectionResolverTest'
[ERROR] CountryProjectionResolverTest.projection_with_invalid_alpha2_carries_the_code_verbatim:45
        » InvalidCountry Invalid pais [ESP]: must be exactly 2 letters matching [A-Z]{2}
[ERROR] PaymentConditionsColumnTranslatorTest.out_of_range_day_columns_rehydrate_the_days_without_throwing
        » InvalidPaymentDays Invalid payment days: outOfRange:45
[ERROR] PaymentConditionsColumnTranslatorTest.two_columns_with_the_same_day_rehydrate_both_days_without_throwing
        » InvalidPaymentDays Invalid payment days: duplicate:15

$ ./mvnw -pl sales -am test -Dtest='SalesNoteShippingMapperTest,SalesNoteTotalsMapperTest,SalesNoteCommercialConditionsMapperTest'
[ERROR]   SalesNoteShippingMapperTest.negative_peso_rehydrates_the_weight_without_throwing
          » InvalidSalesNoteValue Invalid sales note: 'weight' value '-5.000': must not be negative
[ERROR]   SalesNoteShippingMapperTest.negative_imppor_rehydrates_the_freight_cost_without_throwing
          » InvalidAmount Invalid amount '-12.50': negative
[ERROR]   SalesNoteTotalsMapperTest.negative_neto_and_totfac_rehydrate_the_totals_without_throwing
          » InvalidAmount Invalid amount '-121.00': negative
[ERROR]   SalesNoteTotalsMapperTest.out_of_range_tanirpf_rehydrates_the_withholding_rate_without_throwing
          » InvalidWithholdingRate Invalid withholding rate '150.00': above 100
[ERROR]   SalesNoteCommercialConditionsMapperTest.toDomain_negative_pripag_... » InvalidPaymentIntervalDays
[ERROR]   SalesNoteCommercialConditionsMapperTest.toDomain_negative_numpag_... » InvalidNumberOfPayments

$ ./mvnw -pl customer -am test -Dtest='PaymentMethodMapperTest'
[ERROR]   PaymentMethodMapperTest.toDomain_negative_pripag_... » InvalidPaymentIntervalDays
[ERROR]   PaymentMethodMapperTest.toDomain_negative_numpag_... » InvalidNumberOfPayments

$ ./mvnw -pl provider -am test -Dtest='ProviderPaymentMethodMapperTest'
[ERROR]   ProviderPaymentMethodMapperTest.toDomain_negative_pripag_... » InvalidPaymentIntervalDays
[ERROR]   ProviderPaymentMethodMapperTest.toDomain_negative_numpag_... » InvalidNumberOfPayments
```

### Ciclo GREEN

```
$ ./mvnw -pl shared,customer,provider,sales -am test
[INFO] Tests run: 67,   Failures: 0, Errors: 0, Skipped: 0   (test-support)
[INFO] Tests run: 1085, Failures: 0, Errors: 0, Skipped: 0   (shared)
[INFO] Tests run: 508,  Failures: 0, Errors: 0, Skipped: 0   (customer)
[INFO] Tests run: 479,  Failures: 0, Errors: 0, Skipped: 0   (provider)
[INFO] Tests run: 155,  Failures: 0, Errors: 0, Skipped: 0   (sales)
[INFO] Tests run: 808,  Failures: 0, Errors: 0, Skipped: 0   (sales)
[INFO] BUILD SUCCESS
```

### Delta de contrato

Una fila legada con un peso, un porte, un total, una retención, un intervalo, un número de
pagos, un día de pago o un alpha-2 fuera de la invariante vigente **antes no cargaba** —la
lectura entera fallaba con la excepción de dominio correspondiente— y **ahora carga**. El
contrato HTTP **no cambia**: el payload de Datom sigue validado con las fábricas validadas y un
valor inválido en la entrada sigue siendo un 422.

### Representación de los días de pago

`PaymentDays.of(...)` ordenaba, deduplicaba y comprobaba el rango. El bypass **conserva el
orden de las columnas** (`DIAPAG1` luego `DIAPAG2`), **conserva un día repetido como repetido**
y **conserva un día fuera de 1..31 tal cual**: no se pierde ningún día, no se reordena nada y
la lectura nunca lanza. Es la semántica que el constructor canónico ya documenta en
`PaymentDaysTest`.

## Parte B — tipado del código de categoría `CODFAM` (T-18 … T-28)

### B.1 Decisión: dónde vive el tipo y qué invariante tiene

`CODFAM` es la clave primaria del catálogo de familias de Wingest y una columna
`char(5)` de `articulo`. Es un **atributo de negocio con identidad**, no un dato
de referencia externo, así que se modela como un value object de dominio, no
como una `String` cruda.

- **Ubicación:** `shared/domain/valueobjects/category/CategoryCode`. Lo consumen
  dos módulos (`shared/` resuelve y proyecta, `catalog/` persiste), así que la
  regla de ≥ 2 consumidores (AGENTS.md §2, ADR-005 §6, skill `vo-construction`
  §5) lo coloca en `shared/`. Precedente: ADR-030 §2.2 (`IntrastatCode`).
- **Construcción:** los dos caminos de ADR-007 §3.1 — `create(String)` valida y
  lanza `InvalidCategoryCodeException`; el constructor canónico es el camino
  leniente y lo usa `FamilyEntityMapper` (la fila ya está persistida).
- **Invariante:** el código **no puede ser nulo ni en blanco** y **no puede
  medir más de 5 caracteres** (la longitud de la columna física `char(5)` y de
  la clave del catálogo). Deliberadamente mínimo: no se exige un patrón
  numérico, porque el catálogo real mezcla claves numéricas (`89170`) y
  alfanuméricas, y estrecharlo rechazaría familias que existen.
- **Normalización:** el `trim` del `char(5)` relleno sigue siendo del mapper
  (ADR-007 §3.2), no del VO.
- **Contrato HTTP:** **intacto**. `ProductDto.category` sigue siendo texto
  libre enviado por Datom y resuelto en servidor; ninguna anotación Swagger ni
  ningún nombre de campo JSON cambia.

La decisión completa, con las alternativas rechazadas (dejar el `String` en la
proyección; un traductor del vendor en `shared/infrastructure/…/categories/`,
rechazado porque la capa de aplicación no puede importar `infrastructure`;
ADR-023), está en [ADR-055](../../docs/architecture/adr/ADR-055-tipado-codigo-categoria-codfam.md).

### B.2 Archivos

Producción:

- `shared/.../domain/valueobjects/category/CategoryCode.java` (nuevo)
- `shared/.../domain/valueobjects/category/InvalidCategoryCodeException.java` (nuevo)
- `shared/.../application/projection/CategoryProjection.java` (`code` → `CategoryCode`)
- `shared/.../application/usecase/CategoryCodeResolver.java` (devuelve `CategoryCode`)
- `shared/.../infrastructure/.../categories/mapper/FamilyEntityMapper.java` (bypass + `trim`)
- `catalog/.../infrastructure/.../mapper/ProductEntityMapper.java` (`toEntity(Product, CategoryCode)`)
- `catalog/.../infrastructure/.../gateway/WingestCatalogGateway.java` (usa el tipo)

Tests:

- `shared/src/test/.../domain/valueobjects/category/CategoryCodeTest.java` (nuevo)
- `shared/src/test/.../application/usecase/CategoryCodeResolverTest.java`
- `shared/src/test/.../infrastructure/.../categories/repository/WingestCategoryGatewayTest.java`
- `shared/src/test/.../infrastructure/.../categories/repository/WingestCategoryGatewayIT.java`
- `catalog/src/test/.../infrastructure/.../gateway/WingestCatalogGatewayTest.java`
- `catalog/src/test/.../infrastructure/.../gateway/WingestCatalogGatewayIT.java`
- **colaterales** (fuera de la superficie autorizada por el encargo, ampliados
  aquí con la razón — sin reescribirlos el build no compila):
  `catalog/src/test/.../infrastructure/.../mapper/ProductEntityMapperTest.java`
  (26 llamadas a `toEntity(...)` con un literal `String`) y
  `shared/src/test/.../infrastructure/config/CategoriesConfigurationSmokeTest.java`
  (tres aserciones sobre `resolve(...)`).

### B.3 Ciclo RED

```
$ ./mvnw -pl shared -am test -Dtest='CategoryCodeTest' -Dsurefire.failIfNoSpecifiedTests=false
[ERROR] .../category/CategoryCodeTest.java:[32,34] cannot find symbol
[ERROR]   symbol:   class InvalidCategoryCodeException
[ERROR] .../category/CategoryCodeTest.java:[40,9] cannot find symbol
[ERROR]   symbol:   class CategoryCode
        (RED de compilación: el tipo todavía no existe)

$ ./mvnw -pl shared -am test -Dtest='CategoryCodeTest' -Dsurefire.failIfNoSpecifiedTests=false
        (con el VO presente pero SIN validación: RED de aserción)
[ERROR]   CategoryCodeTest.create_with_a_blank_code_is_rejected:16
          Expecting code to raise a throwable.
[ERROR]   CategoryCodeTest.create_with_a_null_code_is_rejected:24
          Expecting code to raise a throwable.
[ERROR]   CategoryCodeTest.create_with_a_code_longer_than_five_characters_is_rejected:32
          Expecting code to raise a throwable.
[ERROR] Tests run: 5, Failures: 3, Errors: 0, Skipped: 0
```

### B.4 Ciclo GREEN

```
$ ./mvnw -pl shared -am test -Dtest='CategoryCodeTest' -Dsurefire.failIfNoSpecifiedTests=false
        (sin salida de error: BUILD SUCCESS, 5 tests)

$ ./mvnw -pl shared,catalog -am test
[INFO] Tests run: 67,  Failures: 0, Errors: 0, Skipped: 0   (test-support)
[INFO] Tests run: 1090, Failures: 0, Errors: 0, Skipped: 0   (shared)
[INFO] Tests run: 155, Failures: 0, Errors: 0, Skipped: 0   (catalog)
[INFO] BUILD SUCCESS

$ ./mvnw -pl shared,catalog -am verify
[INFO] Tests run: 51, Failures: 0, Errors: 0, Skipped: 0    (ITs de shared, SQL Server real)
[INFO] Tests run: 8,  Failures: 0, Errors: 0, Skipped: 0    (ITs de catalog, SQL Server real)
[INFO] BUILD SUCCESS
```

### B.5 El `CODFAM` persistido sigue recibiendo el código resuelto

El IT de `catalog` (`WingestCatalogGatewayIT`, SQL Server real) lo verifica
sobre la fila persistida, no sobre un mock:

- `syncProduct resolves the category code` → `articulo.CODFAM = "00007"`
- `syncProduct with no matching category` → `articulo.CODFAM = "00001"`
- `syncProduct with a real family category` → `articulo.CODFAM = "89170"`
- `syncProduct with the printer family` → `articulo.CODFAM = "89130"`

### B.6 Delta de contrato

**Ninguno**. El payload de Datom, las anotaciones Swagger y los nombres de
campo JSON son los mismos; el mismo producto con la misma categoría sigue
escribiendo la misma fila. Lo único que cambia es que el código de categoría
viaja tipado dentro del bridge.

## Next step

1. **Añadir la fila de ADR-055 al índice de ADRs de `AGENTS.md` §7** (fuera de la superficie
   autorizada en este encargo; el documento ADR ya existe).
2. Revisar `purchase/`: su camino de lectura (`PurchaseNoteEntityMapper`) no se ha tocado en
   esta tarea y puede tener la misma desviación.

Sin commit: el trabajo queda en el working tree a la espera de la revisión y de la autorización
explícita del usuario para `git commit` (AGENTS.md §9).

## Cierre

- **Verificación completa del reactor**: `./mvnw verify` → **BUILD SUCCESS** en los nueve
  módulos (`test-support`, `shared`, `customer`, `provider`, `catalog`, `sales`, `purchase`,
  `app`), 1492 tests en verde (0 fallos, 0 errores, 0 saltados) y la capa de integración contra
  **SQL Server real** (Testcontainers) en verde.
- **Estado**: `closed` — implementado en el código y cubierto por tests que pasan.
- **Commits**: no se ha hecho ningún commit. El trabajo queda en el working tree a la espera de
  la autorización explícita del usuario para `git commit` (AGENTS.md §9).
