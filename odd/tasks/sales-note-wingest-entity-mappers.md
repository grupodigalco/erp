---
id: sales-note-wingest-entity-mappers
module: sales
title: "Mappers de infraestructura del albarán de venta: dominio <-> entidades JPA de Wingest (`albfacca` / `albfacli`)"
status: closed
updated: 2026-10-30
rf: RF-7
---

# Feature: sales-note-wingest-entity-mappers

## Objective

Implementar los mappers de infraestructura que traducen el agregado de dominio
`SalesNote` (y sus `SalesNoteLine`) a las entidades JPA de Wingest ya modeladas
(`SalesNoteEntity` / `SalesNoteLineEntity`), y de vuelta al dominio, siguiendo la
convención de `customer` y `provider`: una fachada estática delgada + un sub-mapper por
grupo `@Embeddable`, todo bajo
`com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper`.

## Problem

Las entidades de persistencia existen y están cerradas (`sales-note-albfacca-entity`,
`sales-note-albfacli-entity`), pero el paquete `sales/note/infrastructure/erp/wingest/mapper`
sigue vacío: sólo queda el `.gitkeep`. Sin traducción dominio → entidad no hay forma de
escribir el albarán en Wingest, y sin traducción entidad → dominio no hay forma de
rehidratar un albarán leído para compararlo con lo que envió Datom.

El dominio modela el albarán con value objects agregados (`DocumentTotals`,
`TaxConfiguration`, `ShippingDetails`, `References`, …) y **nunca** con columnas Wingest:
no existen en el dominio el discriminante de canal, los tramos numerados de IVA, los
códigos de recargo, el código de operador ni el indicador de facturación. Esas
traducciones las decide el mapper, y por eso tienen que quedar escritas, no implícitas.

## Why

- El mapper es la única capa que conoce el DDL de `albfacca` / `albfacli`: es donde viven
  los topes de truncado (ADR-009) y la traducción de valores de dominio a códigos de
  columna.
- Fijar el canal (`CAN = "B"`) como **constante del adaptador** evita que Datom, el
  dominio o un parámetro de configuración decidan por qué canal se escribe: desde Datom
  sólo se interactúa con el canal `"B"`, y ese hecho no debe ser configurable.
- Los tramos de IVA del ERP (1..5) son un concepto del ERP: el dominio categoriza el IVA
  por `ProductVatType` (`N`, `R`, `S`, `L`, `T`). La correspondencia categoría → tramo
  tiene que estar en un único sitio y ser reversible (escribir y releer un albarán tiene
  que devolver el mismo desglose).

## Scope

### In

- `SalesNoteEntityMapper` (fachada) + un sub-mapper por grupo de `SalesNoteEntity`
  (identificación, facturación, auditoría, fechas, condiciones comerciales, envíos,
  referencias, configuración fiscal, totales, divisa).
- `SalesNoteLineEntityMapper` (fachada) + un sub-mapper por grupo de
  `SalesNoteLineEntity` (identificación, datos de cabecera, artículo, precios,
  logística, trazabilidad).
- `SalesNoteDefaults` (constantes del adaptador Wingest, incluido `CAN = "B"`) y
  `SalesNoteVatTramos` (correspondencia `ProductVatType` ↔ tramo 1..5).
- Tests unitarios exhaustivos de ambas direcciones.
- Promover `BillingTypeColumnTranslator` a `shared/` (ADR-021) para no duplicar la
  traducción `BillingType` → `tipfac` entre `customer` y `sales`.

### Out

- El gateway (`WingestSalesNoteGateway`) y la política de escritura/borrado de líneas
  (riesgos R4 y R5 de `sales-note-albfacli-entity`).
- La rehidratación completa de la cabecera en un agregado `SalesNote` con sus líneas
  (el `toDomain` de la línea es unitario; componer el agregado es trabajo del gateway).
- Verificación del DDL real de `albfacca` / `albfacli` (no está en el repositorio).

## Constraints

- Java 25, Spring Boot 4.1, sin Lombok, sin `record` en la capa de persistencia,
  sin Javadoc (ADR-024): sólo comentarios `//` que expliquen un *porqué*.
- Identificadores, comentarios y nombres de test en inglés (ADR-024).
- Los mappers son utilidades estáticas: `final class` + constructor privado + métodos
  `static` (convención de `customer` / `provider`, ADR-009 §2.2).
- Ningún mapper importa `domain/` desde la capa `application/` ni al revés: aquí ambos
  lados son legales (infraestructura traduce entre ambos).
- TDD estricto (skill `tdd-strict`): un test por comportamiento, RED → GREEN → REFACTOR,
  sin mocks del SUT, tests unitarios sin contexto de Spring.
- Topes de truncado en el mapper (skill `truncation-policy`): los campos derivados
  (descripciones, observaciones, referencias) se truncan en silencio; ningún
  identificador fiscal se trunca.
- `shared/` es canónico para las utilidades de mapeo Wingest (ADR-021): ni copia local de
  `TrimmedStringConverter` ni de `CurrencyColumnCodes`.

## Design decisions

| # | Decisión | Razonamiento |
|---|---|---|
| D1 | El canal es la constante `SalesNoteDefaults.CHANNEL = "B"`, escrita en la clave de la cabecera y en la identificación de cada línea | Regla inmutable de integración: desde Datom sólo se interactúa con el canal `"B"`. No es un parámetro ni una propiedad de configuración. |
| D2 | Fachada estática + un sub-mapper por grupo `@Embeddable`, en subpaquete por grupo | Homogeneidad con `customer` / `provider` (`CustomerEntityMapper` + `IdentificationMapper`, `CommercialMapper`, …). Una clase por grupo = una responsabilidad por clase. |
| D3 | La correspondencia categoría de IVA → tramo es **ordinal**: `NORMAL`→1, `REDUCED`→2, `SUPER_REDUCED`→3, `SPECIAL`→4, `SUPER_REDUCED_SPECIAL`→5 | El dominio tiene exactamente 5 categorías y el ERP tiene exactamente 5 tramos. La correspondencia ordinal es total, determinista y reversible (R3 de `sales-note-albfacca-entity` queda resuelto). |
| D4 | `tpcivaN` = tipo impositivo de la categoría del tramo N; `tpcrecN` = 0 y `imprecN` = 0 | El dominio no modela el recargo de equivalencia: escribirlo como 0 es la única salida honesta (no se inventa un importe). Queda documentado como limitación. |
| D5 | `esimpbas1..4` = `false` | La exención es de documento (`VatExemption.EXEMPT`), no por categoría: no hay base exenta por tramo en el dominio. |
| D6 | Columnas sin fuente en el dominio → constante explícita, nunca valor inventado: `codope = 21`, `codrep = 4`, `codusu = usuario = "TML"`, `comunica = "0"`, `idventa = 0`, `impporman = true`, `ivaobs = ""`, `impdespro = 0` | R2 y R4 de `sales-note-albfacca-entity`: el enunciado fija esos valores y el dominio no los transporta. |
| D7 | `semana` = semana ISO de la fecha de emisión; si no hay fecha de emisión, de la fecha de pedido | El propio constructor de `SalesNoteEntityAudit` documenta "ISO week of issue". El prompt original decía "semana ISO actual"; se elige la fecha del documento porque es determinista y reproducible, y el fallback cubre el caso sin fecha. |
| D8 | En **todo** el documento (cabecera y líneas), las columnas sin divisa (`neto`, `impbasN`, `impivaN`, `totfac`, `preven`, `precos`, `subtot`, …) van en **divisa base (EUR)**; las columnas `*div` van en la **divisa del documento** | Semántica Wingest: `NETO`/`TOTFAC`/`PREVEN` son importes de la moneda de la empresa (EUR) y las columnas `*DIV` el **mismo importe expresado en la moneda del documento**. La conversión es `importe_documento / tipoCambio` (EUR) y la inversa `importe_EUR * tipoCambio`. Cuando la divisa es EUR, `coddiv` es el centinela vacío y **todas** las columnas `*div` se dejan en `null` (D8 de la cabecera). La conversión vive en un único sitio: `SalesNoteCurrencyConversion`, para que ni la cabecera ni la línea dependan de la otra. |
| D9 | `forpag` no tiene fuente en el dominio (`PaymentMethod` transporta un *nombre*, no un código): la fachada acepta un código resuelto por el gateway, con sobrecarga sin código que escribe `""` | Mismo contrato que `ProviderEntityMapper.toEntity(provider, forpagCode, postalProjection)`: la resolución del código es del adaptador (lookup de la proyección), no del mapper. |
| D10 | `tipfac` se traduce con `BillingTypeColumnTranslator` promovido a `shared/` (`DI`, `SE`, `ME`, `D3`) | `customer` ya traduce `BillingType` con esos mismos códigos; duplicar el `switch` en `sales` violaría DRY (AGENTS.md §10). ADR-021 hace `shared/` la casa canónica del mapeo Wingest. |
| D11 | Las fechas del dominio (`LocalDate`) se ensanchan a `LocalDateTime` con `.atStartOfDay()` | D5 de `sales-note-albfacca-entity`: las columnas Wingest son `datetime`. |
| D12 | Truncado en el mapper con topes que reflejan el enunciado y las columnas: `SUPED` 30, `DESMOD` 50, `TIPPOR` 75, `TRACKING` 15, `WEBTRACKING` 50, `CODPOSENV` 10 | Skill `truncation-policy`: el tope vive en el mapper y los campos derivados se truncan en silencio. `DESMOD` se trunca a 50 por el enunciado de fase 2, aunque la entidad declare `length = 100`: el DDL real no está verificado (R5) y truncar nunca rompe la escritura. Queda anotado como desviación consciente. |
| D13 | El camino de lectura usa los constructores *bypass* del dominio (ADR-007) para los datos que la entidad no conserva | La entidad no guarda, por ejemplo, el precio unitario ni el descuento de la línea: la rehidratación reconstruye lo que hay y rellena el resto con los valores ausentes del dominio, nunca con datos inventados. |

## Column map — cabecera (`albfacca`)

`CAN` = `"B"` siempre. Los importes se escriben con escala 6 y los tipos impositivos con
escala 3 (`numeric(6,3)`), salvo `TANIRPF` (escala 2).

### Clave natural e identificación

| Columna | Origen |
|---|---|
| `CAN` | constante `"B"` (D1) |
| `EJEALB` | `note.exercise().value()` |
| `NUMALB` | `note.number().value()` |
| `CODCLI` | `note.customer().code().value()` |
| `SERFAC` | `note.series().code()` (`BillingSeries`: 1 main, 2 rectificativo, 3 autocargo) |

### Facturación (`SalesNoteEntityBilling`)

| Columna | Origen |
|---|---|
| `EJEFAC` | `0` — documento nuevo, no facturado |
| `NUMFAC` | `0` — documento nuevo, no facturado (ADR-025: sólo `NUMFAC > 0` factura) |

### Auditoría (`SalesNoteEntityAudit`)

| Columna | Origen |
|---|---|
| `CODUSU`, `USUARIO` | `"TML"` (D6) |
| `CODOPE` | `21` (D6) |
| `SEMANA` | semana ISO de la fecha de emisión, fallback fecha de pedido (D7) |
| `COMUNICA` | `"0"` (D6) |
| `IDVENTA` | `0` — contador interno, nunca señal de facturación (ADR-025) |
| `IMPPORMAN` | `true` (D6) |
| `WEBNUM` | valor numérico de `references.webOrderReference()`; `0` si falta o no es numérico |

### Fechas (`SalesNoteEntityDates`)

| Columna | Origen |
|---|---|
| `FISCALB` | `dates.issueDate()`, fallback `dates.orderDate()` |
| `FECENT` | `dates.deliveryDate()`, fallback `dates.orderDate()` |
| `FECPED` | `dates.orderDate()` |

### Condiciones comerciales (`SalesNoteEntityCommercialConditions`)

| Columna | Origen |
|---|---|
| `FORPAG` | código de forma de pago resuelto por el gateway; `""` por defecto (D9) |
| `TIPFAC` | `BillingType` → `"DI"`, `"SE"`, `"ME"`, `"D3"` (D10) |
| `NUMPAG` | `paymentMethod.numberOfPayments().value()`, `0` si ausente |
| `PRIPAG` | `paymentMethod.intervalDays().value()`, `0` si ausente |
| `ENTPAG` | `intervalDays` si hay más de un pago, si no `0` |
| `DIAPAG1`, `DIAPAG2` | `paymentMethod.paymentDays()` (máx. 2; el guard de más de 2 días es del adaptador) |
| `TARCLI` | `0` — el dominio no transporta tarifa de cliente |
| `CODREP` | `4` (D6) |

### Envíos (`SalesNoteEntityShipping`)

| Columna | Origen |
|---|---|
| `CODPOSENV` | `shippingDetails.deliveryAddress().postalCode().value()`, topado a 10 |
| `CODZONENV` | `""` — el dominio no transporta zona |
| `USUPROP` | `""` — el dominio no transporta datos del propietario del envío |
| `FIRCLI4` | `""` — el dominio no transporta la cuarta línea de la dirección |
| `CODTRA` | `shippingDetails.carrier().code().value()`, `0` si no hay transportista |
| `TIPPOR` | `shippingDetails.transportType().name()`, topado a 75 |
| `IMPPOR` | `shippingDetails.freightCost().value()`, `0` si no hay porte |
| `TRACKING` | `shippingDetails.tracking().code()`, topado a 15 |
| `WEBTRACKING` | `shippingDetails.tracking().url()`, topado a 50 |
| `PESO` | `shippingDetails.weight().kilograms()` |

### Referencias (`SalesNoteEntityReferences`)

| Columna | Origen |
|---|---|
| `SUPED` | `references.orderReference().value()`, topado a 30 |
| `OBSERVA` | `observations.publicObservations()` |
| `OBSINT` | `observations.internalObservations()` |
| `ULTLIN` | número de líneas de la nota |

### Configuración fiscal (`SalesNoteEntityTaxConfiguration`)

| Columna | Origen |
|---|---|
| `REGIVA` | `taxConfiguration.vatRegime().code()` |
| `IVAOBS` | `""` (D6) |
| `TPCIVA1..5` | tipo impositivo de la categoría del tramo N (D3) |
| `TPCREC1..5` | `0` (D4) |
| `ESIMPBAS1..4` | `false` (D5) |
| `CODDIV` | `CurrencyColumnCodes.codeOf(currency.currency())` |
| `ULTVAL` | `currency.exchangeRate().rate()` |

### Totales (`SalesNoteEntityTotals`) — en divisa base (EUR, D8)

| Columna | Origen |
|---|---|
| `NETO` | `totals.taxableBase()` convertido a EUR |
| `TOTCOS` | Σ (`line.pricing().unitCost()` × `line.quantity()`) convertido a EUR |
| `IMPDESPRO` | `0` (D6) |
| `IMPBAS1..5` | Σ bases imponibles de la categoría del tramo N, convertidas a EUR |
| `IMPIVA1..5` | Σ cuotas de IVA de la categoría del tramo N, convertidas a EUR |
| `IMPREC1..5` | `0` (D4) |
| `TANIRPF` | `taxConfiguration.withholding().rate().value()`, `0` si no hay retención |
| `IMPBASIRPF` | base de la retención, `0` si no hay retención |
| `IMPIRPF` | importe de la retención, `0` si no hay retención |
| `TOTFAC` | `totals.total()` convertido a EUR |

### Divisa (`SalesNoteEntityForeignCurrency`) — en divisa del documento, `null` si es EUR

| Columna | Origen |
|---|---|
| `TOTDIV` | `totals.total()` |
| `DESPRODIV` | `0` |
| `GASFINDIV` | `shippingDetails.freightCost()` |
| `IMPPORDIV` | `0` |
| `PUNVERDIV` | `0` — es una columna de **importe** y el dominio no tiene fuente para ella (D6); el tipo de cambio vive en `ULTVAL` |
| `IMPIRPFDIV` | importe de la retención |
| `IBIRPFDIV` | base de la retención |
| `IMPBAS1..5DIV` | Σ bases imponibles de la categoría del tramo N (sin convertir) |
| `IMPIVA1..5DIV` | Σ cuotas de IVA de la categoría del tramo N (sin convertir) |
| `IMPREC1..5DIV` | `0` |

## Column map — línea (`albfacli`)

`CAN` = `"B"` siempre. `EJEALB` y `NUMALB` son la clave de la cabecera propagada por el
gateway; el mapper de línea los recibe como parámetro (no los inventa).

| Columna | Origen |
|---|---|
| `CAN` | constante `"B"` (D1) |
| `EJEALB`, `NUMALB` | clave de cabecera propagada |
| `NUMLIN` | `line.hierarchy().lineNumber().value()` |
| `IDLINEA` | `0` — contador interno de línea (la PK es `IDRECNO` identity) |
| `CODCLI` | `note.customer().code().value()` (dato de cabecera desnormalizado) |
| `CODUSU` | `"TML"` |
| `NUMPEDCLI` | `references.customerOrderReference().value()`, topado a 30 |
| `CODREP` | `4` (D6) |
| `CODART` | `line.sku().value()`; fallback `"000100440"` si el SKU no es utilizable |
| `DESMOD` | `line.description().value()`, topado a 50 (D12) |
| `COMENTAR` | `line.tariffCode()` presente → código arancelario como texto libre; si no, `""` |
| `CANPED` | `line.quantity().value()` (cantidad pedida) |
| `CANSER` | `line.quantity().value()` (cantidad servida) |
| `CODALM` | `""` — el dominio no transporta almacén |
| `PREVEN` | `line.pricing().unitPrice().value()` convertido a EUR (D8) |
| `PRECOS` | `line.pricing().unitCost().value()` convertido a EUR (D8) |
| `TANDTO` | descuento de la línea (`LineDiscount`), en tanto por ciento; `0` si no hay |
| `SUBTOT` | `line.pricing().lineTotal().value()` convertido a EUR (D8) |
| `NETO` | `line.pricing().lineTotal().value()` convertido a EUR (D8) |
| `TIPIVAART` | `line.taxInfo().vatType().code()` |
| `FECENT` | fecha de la cabecera (fecha de emisión) a inicio del día |
| `FECCAD` | fecha de la cabecera (fecha de emisión) a inicio del día |
| `FECGAR` | `warranty` → fecha de emisión + días de garantía, a inicio del día |
| `UBIKA` | `"0"` — el dominio no transporta ubicación |
| `PESO` | `line.weight().kilograms()` |
| `SERIE` | `line.serialNumbers()` serializados (separados por `;`); `""` si no hay |
| `PREDIV` | precio unitario en **divisa del documento**; `null` si el documento es en EUR (D8) |
| `SUBTOTDIV` | total de la línea en **divisa del documento**; `null` si el documento es en EUR (D8) |
| `PUNVERDIV` | `0` — columna de importe sin fuente en el dominio (D6); el tipo de cambio vive en la cabecera (`ULTVAL`) |

## Open risks

- **R1 — correspondencia ordinal de los tramos de IVA.** El DDL real de `albfacca` no está
  verificado: si Wingest numera los tramos en otro orden (por ejemplo, tramos de tipos
  impositivos distintos), la lectura devolverá un desglose con las categorías equivocadas.
  El mapeo está aislado en `SalesNoteVatTramos`, que es el único sitio a cambiar.
- **R2 — columnas sin fuente en el dominio.** `CODOPE`, `CODREP`, `TARCLI`, `IVAOBS`,
  `IMPDESPRO`, `ESIMPBAS*`, `TPCREC*`, `IMPREC*` se escriben con constantes o ceros. Si
  Wingest exige otro valor, el cambio es local a los sub-mappers correspondientes.
- **R3 — columnas `*div` en divisa del documento frente a base en EUR.** Sin DDL verificado,
  la orientación de la conversión (dividir por el tipo de cambio para obtener EUR) es una
  interpretación de la semántica Wingest. Si fuera la inversa, el cambio es una única
  operación en `SalesNoteCurrencyConversion`.
- **R7 — el coste de la línea no tiene columna en divisa.** `PRECOS` existe sólo en
  divisa base: no hay `PRECOSDIV`. La rehidratación de una línea en divisa extranjera
  necesita el tipo de cambio de la cabecera, que la tabla de líneas no tiene; por eso
  `SalesNoteLineEntityMapper.toDomain(entity, currency, exchangeRate)` lo recibe del
  llamante (el gateway), que ya rehidrata la cabecera.
- **R4 — `FORPAG` sin código en el dominio.** El código lo resuelve el gateway con la
  proyección de forma de pago (convención de `customer` / `provider`). Hasta que exista el
  gateway, la sobrecarga sin código escribe `""`.
- **R5 — `DESMOD` topado a 50 con `length = 100` en la entidad.** Desviación consciente
  frente al enunciado de fase 2, por prudencia ante un DDL no verificado.
- **R6 — `TOTCOS` derivado de las líneas.** El coste total se deriva de
  `unitCost × quantity` de cada línea: es la única fuente de coste que existe en el
  dominio.

## Task checklist

- [x] T1 — Mapear las convenciones de mapper de `customer` / `provider` y las fuentes del
      dominio `sales.note`; decidir el mapa de columnas.
- [x] T2 — Escribir el feature document con las decisiones y el mapa de columnas.
- [x] T3 — RED: tests de `SalesNoteEntityMapper` (dominio → entidad y entidad → dominio).
- [x] T4 — GREEN: `SalesNoteEntityMapper` + sub-mappers por grupo + `SalesNoteDefaults` +
      `SalesNoteVatTramos`.
- [x] T5 — RED: tests de `SalesNoteLineEntityMapper`.
- [x] T6 — GREEN: `SalesNoteLineEntityMapper` + sub-mappers por grupo de línea.
- [x] T7 — Promover `BillingTypeColumnTranslator` a `shared/` y actualizar `customer`.
- [x] T8 — Verificar: `./mvnw -pl sales -am compile` y `./mvnw -pl sales test` en verde.
- [x] T9 — Evaluación de riesgo nativa (review declinado por el owner) y cierre del feature
      document.

## Acceptance criteria

- Los dos mappers traducen en ambas direcciones y las 103 columnas de la cabecera y las 35
  de la línea quedan cubiertas por una decisión de mapeo explícita.
- `CAN` vale `"B"` en la cabecera y en todas las líneas, y ningún test lo deja configurable.
- Los tramos de IVA 1..5 se escriben y se releen con la misma categoría.
- Los defaults (`CODOPE = 21`, `CODREP = 4`, `CODUSU = "TML"`, `EJEFAC = NUMFAC = 0`,
  `IDVENTA = 0`, `COMUNICA = "0"`, `IMPPORMAN = true`) están cubiertos por test.
- Las columnas `*div` quedan en `null` con divisa EUR y con importe con divisa distinta.
- `sales` compila y la suite del módulo pasa, incluido `ApplicationLayerDependencyTest`.

## Applicable checks

- `./mvnw -pl sales -am compile`
- `./mvnw -pl sales test`

## Verification evidence

- `./mvnw -pl sales -am compile` → `BUILD SUCCESS` (observado por el padre).
- `./mvnw -pl sales test` → `Tests run: 435, Failures: 0, Errors: 0, Skipped: 0`,
  `BUILD SUCCESS` (observado por el padre sobre el árbol final). Incluye
  `SalesNoteEntityMapperTest` (63 casos) y `SalesNoteLineEntityMapperTest` (48 casos), y el
  guard `ApplicationLayerDependencyTest` (6 casos).
- `./mvnw -pl customer test` → `Tests run: 580, Failures: 0, Errors: 0, Skipped: 0`
  (observado por el padre): la promoción de `BillingTypeColumnTranslator` a `shared/` no
  rompe el módulo de referencia.
- `./mvnw -pl shared test` → `Tests run: 807, Failures: 0, Errors: 0, Skipped: 0`
  (observado por el writer).
- RED observado: la cabecera falló con 136 errores de compilación (la clase no existía) y
  luego con 10 NPE en la dirección de lectura (el `toDomain` devolvía `null`); la línea
  falló con un error de compilación y, en GREEN, con una expectativa mal contada de 30
  caracteres que se corrigió (la truncación era correcta); la corrección de la regla de
  divisa falló con 5 aserciones (los importes en divisa de la línea y el `PUNVERDIV`).
- Revisión de lectura del padre: la cabecera y la línea aplican la **misma** regla de
  divisa (D8) —sin columna `*div` en EUR, con columna `*div` en divisa del documento— y el
  `PUNVERDIV` es `0` en ambas. Sin discrepancias pendientes.
- Revisión nativa (RDD): el preflight `gentle-ai review status --contract
  gentle-ai.review-integration/v2 --agent opencode --next-transition` devolvió el paso de
  `collect` de selección de untracked; se resolvió con `--untracked-scope=select` y las 26
  rutas del candidato. El START devolvió el envelope
  `gentle-ai.review-integration.consent/v3` (riesgo `medium`, 30 ficheros / 4172 líneas).
  El owner **declinó** la revisión de este candidato: se ejecutó la invocación de decline
  del proveedor exactamente una vez y se validó (`action: declined`,
  `consent: declined_this_candidate`, identidad de destino idéntica). El STATUS posterior
  confirma `candidates: []`: no se creó registro de revisión ni se consumió autoridad, y las
  revisiones futuras siguen activas. Este candidato queda cubierto por la relectura
  estructural del padre, la evidencia de compilación y la suite de tests en verde.

## Progress

- 2026-10-30 — T1, T2. Convención confirmada contra `ProviderEntityMapper` +
  `ProviderCommercialMapper` / `ProviderPaymentMethodMapper`: clase final, constructor
  privado, métodos estáticos `toEntity` / `toDomain`, un sub-mapper por grupo embebido y
  los topes de truncado en el mapper.
- 2026-10-30 — T3, T4. Cabecera: `SalesNoteEntityMapper` (fachada) + 10 sub-mappers por
  grupo + `SalesNoteDefaults` + `SalesNoteVatTramos`. `CAN = "B"` queda como constante del
  adaptador, escrita en la clave de la cabecera.
- 2026-10-30 — T5, T6. Líneas: `SalesNoteLineEntityMapper` (fachada) + 6 sub-mappers por
  grupo en `mapper/line/`. La clave de cabecera se deriva del mismo agregado, así que la
  FK de la línea coincide siempre con la clave de la cabecera.
- 2026-10-30 — T7. `BillingTypeColumnTranslator` promovido a
  `shared/infrastructure/erp/wingest/commercial/` y `customer` actualizado: la traducción
  `BillingType` → `tipfac` tiene una sola copia. Se le añadió la correspondencia inversa
  (`toDomain`) para que el camino de lectura de `sales` no duplique el `switch`.
- 2026-10-30 — T8. `./mvnw -pl sales test` → 435 tests en verde; `customer` → 580 en
  verde; `shared` → 807 en verde.
- 2026-10-30 — Corrección de la regla de divisa (decisión del padre, tras la relectura del
  diff): la línea escribía importes en divisa del documento en las columnas sin `*div`, lo
  que hacía redundantes las columnas `*div` y contradecía D8. Ahora la línea escribe en
  divisa base (EUR) y conserva los importes del documento en `PREDIV` / `SUBTOTDIV`. En la
  misma corrección, `PUNVERDIV` pasa a `0` en cabecera y línea: es una columna de importe
  sin fuente en el dominio (D6), y el tipo de cambio vive en `ULTVAL`.

## Next step

- Implementar el gateway `WingestSalesNoteGateway` (escritura de cabecera + líneas, con la
  resolución del código de forma de pago y la política de borrado de líneas) y la
  rehidratación del agregado completo desde las entidades.

## Relevant files

- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/mapper/` —
  destino de los mappers (hoy vacío, sólo `.gitkeep`).
- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/entity/` —
  entidades JPA de cabecera y línea (ya cerradas).
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/` —
  convención de referencia.
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/` —
  convención de referencia.
