# Modelo de dominio del albarán de compra (`PurchaseNote`)

| Campo | Valor |
|---|---|
| **Módulo** | `purchase` — subdominio `note` |
| **Agregado** | `com.digalco.erp.purchase.note.domain.model.PurchaseNote` (raíz) · `com.digalco.erp.purchase.note.domain.model.PurchaseNoteLine` (entidad interna) |
| **Requisito** | RF-8 (sincronización del albarán de compra), RF-8b / RF-8c / RF-8d |
| **Paquete** | `com.digalco.erp.purchase.note.domain.model` |
| **Estado** | **Implementación completa** y verificada: dominio, casos de uso `sync` / `delete` / `audit`, adaptadores Wingest sobre `albfaccp` / `albfaclp`, contadores `IDCOMPRA` / `NUMALBPRO` / `IDLINEA`, controladores REST, mappers y tests (suite completa verde y 21 IT contra SQL Server real). El **contrato HTTP** es el **rico** de ADR-063. |
| **Idioma** | prosa en castellano; identificadores, literales y mensajes en inglés (ADR-024) |
| **Alcance** | El **dominio** del albarán de compra: raíz del agregado, entidad de línea, value objects y **de dónde vive cada uno**, política de escalas, catálogo de invariantes y de **ausencias declaradas**, persistencia real en Wingest y contrato HTTP |
| **Documentos relacionados** | [`purchase-note-aggregate-root-spec.md`](purchase-note-aggregate-root-spec.md) (especificación normativa de la raíz) · [`purchase-note-postman-payloads.md`](purchase-note-postman-payloads.md) (catálogo de payloads) · [`purchase-note-audit-postman-payloads.md`](purchase-note-audit-postman-payloads.md) (catálogo de auditoría) |

---

## 0. Diagramas

| Diagrama | Qué muestra |
|---|---|
| [`purchase-note-overview.svg`](purchase-note-overview.svg) | La forma del agregado sin ruido: raíz, entidad interna y VOs estructurantes |
| [`purchase-note-header.svg`](purchase-note-header.svg) | Detalle de cabecera y totales, con atributos y tipos reales |
| [`purchase-note-lines.svg`](purchase-note-lines.svg) | Detalle de `PurchaseNoteLine`: producto, valoración, fiscalidad y trazabilidad |
| [`sync-purchase-note-usecase-ports.svg`](sync-purchase-note-usecase-ports.svg) | Puertos y adaptadores del caso de uso de sincronización |
| [`delete-purchase-note-usecase-ports.svg`](delete-purchase-note-usecase-ports.svg) | Puertos y adaptadores del caso de uso de borrado |
| [`audit-purchase-notes-usecase-ports.svg`](audit-purchase-notes-usecase-ports.svg) | Puertos y adaptadores de la auditoría (unitaria y por lotes) |

---

## 1. Visión general y propósito

### 1.1 Qué es el albarán de compra

El **albarán de compra** es el documento con el que Datom da de alta en el ERP
Externo lo que la empresa **compra**: el proveedor, las líneas de artículo
recibidas, su valoración, su calificación fiscal y las condiciones de pago.

Desde **ADR-063** el albarán de compra comparte el **contrato HTTP rico** del
albarán de venta. La **única** diferencia estructural es que las líneas de compra
son **planas**: no hay packs, no hay extensiones y no hay jerarquía padre/hija. El
resto —serie de facturación, tres fechas, referencias, forma de pago por nombre,
configuración fiscal con tipos impositivos y retención, totales con desglose de
IVA por categoría, portes, observaciones, moneda y tipo de cambio, y líneas con
coste, precio, descuento, fiscalidad y trazabilidad— es **el mismo modelo**.

### 1.2 Por qué es un *aggregate root*

`PurchaseNote` es la **frontera de consistencia** del documento: es el único
objeto que se persiste como unidad (cabecera + sus líneas), el único que decide
si el documento es **válido** y el único que expone la **identidad** del albarán.
Sus VOs no tienen vida propia en la base de datos: se guardan **dentro** de la
cabecera o de la línea.

El agregado **no** es un simple contenedor: es el que sabe que un albarán sin
líneas no es un albarán, que los totales tienen que explicar las líneas y que
una cantidad negativa sólo tiene sentido en una serie rectificativa (§5).

### 1.3 Flujo Datom ↔ Wingest (RF-8)

```
Datom ──POST /api/purchase-notes/sync──▶ bridge ──JDBC──▶ Wingest (albfaccp + albfaclp)
Datom ◀──200 PurchaseNoteDto (rehidratado)──┘
```

1. Datom envía el albarán con el **contrato rico**.
2. El bridge construye el agregado por la **vía validada** (§1.6), comprueba las
   **guardas de referencia** (proveedor, forma de pago, artículos) y escribe la
   cabecera y sus líneas (UPSERT por clave natural, ADR-012).
3. El bridge **rehidrata** lo que el ERP tiene y lo devuelve: la respuesta es el
   **estado realmente persistido**, no una eco de la petición (§7.4).

El ciclo inverso es la **auditoría** (RF-8d): Datom envía el mismo documento como
lado esperado y el bridge lo confronta, columna a columna, con la fila almacenada.

### 1.4 Responsabilidades del agregado

- ** custodiar** la identidad del documento (ejercicio + número) y su serie.
- **Validar** las reglas que sólo el documento entero puede conocer: al menos una
  línea, números de línea únicos, coherencia de los totales con las líneas, signo
  de las cantidades, moneda única y coherencia de la retención.
- **Exponer** sus datos de dominio a la capa de aplicación, que los traduce al
  contrato HTTP.
- **No** decidir el estado de facturación (lo lee Wingest), **no** decidir si el
  proveedor existe (lo consulta el módulo `provider`), **no** elegir el
  adaptador de ERP (lo decide `erp.adapter`) y **no** traducir a columnas físicas
  (eso es de la infraestructura).

### 1.5 Frontera del agregado: qué **no** es responsabilidad suya

| No es del agregado | Por qué | Dónde vive |
|---|---|---|
| El estado de facturación | Lo posee el ERP: `NUMFAC > 0` significa facturado (ADR-025) | `PurchaseNoteBillingStatus` (infraestructura) |
| La existencia del proveedor, de la forma de pago y de los artículos | Son catálogos de otros módulos | `provider` / `shared` / `catalog` (API pública de aplicación) |
| El canal `CAN` | Es el discriminador fijo de documento de Wingest, no un parámetro | `PurchaseNoteDefaults.CHANNEL` (ADR-049) |
| El código de la forma de pago | Es un dato del catálogo; el contrato manda el **nombre** | `forpag` + `PaymentMethodProjection` |
| Los identificadores de línea (`IDLINEA`) y el identificador de compra (`idcompra`) | Son identificadores técnicos de Wingest (ADR-026) | `WingestCounterService` |
| La tabla de las líneas | La persistencia de las líneas es del adaptador | `albfaclp` (infraestructura) |

### 1.6 Convenciones de construcción (ADR-007)

El agregado tiene **dos** vías de construcción, y la diferencia entre ellas es la
diferencia entre *escribir* y *auditar*:

| Vía | Cómo se llama | Qué hace | Quién la usa |
|---|---|---|---|
| **Validada** | `PurchaseNote.create(...)` | Aplica **todas** las invariantes de §5 | `SyncPurchaseNoteUseCase` (escritura) |
| **Bypass** | el constructor `new PurchaseNote(...)` | Sólo **asigna**: ninguna comprobación | `PurchaseNoteDtoMapper.Construction.BYPASS`, es decir, la auditoría |

> El bypass existe porque una fila ya persistida puede llegar al aggregate en un
> estado que no cumple las reglas (una cabecera legacy sin línea, una cantidad
> negativa en una serie que ya no es rectificativa). Un agregado que rechaza
> rehidratar es un agregado que no puede **leer** lo que ya escribió. Por eso la
> vía validada es la del camino de escritura y el bypass el de todo lo demás.

Además, los **value objects** tienen la misma doble vía: cada `create(...)`
valida y el constructor canónico sólo asigna.

### 1.7 Identidad natural

La identidad del albarán es el VO tipado `PurchaseNoteId`
(`purchase/note/domain/model/vo/PurchaseNoteId.java`):

```java
public record PurchaseNoteId(Exercise exercise, NoteNumber number)
```

- `Exercise` (`shared/.../fiscal/Exercise`): el ejercicio fiscal, con **2 o 4
  dígitos** (`10..99` o `1000..9999`). `2026` y `26` son el mismo ejercicio.
- `NoteNumber` (`shared/.../fiscal/NoteNumber`): el número del albarán, `> 0`.

`PurchaseNote.equals` / `hashCode` se apoyan **sólo** en `id` (ADR-039): la serie
de facturación es un **atributo** del documento, nunca parte de su identidad. Es
lo que permite que un albarán rectificativo que comparte ejercicio y número
**sustituya** al original (y que el UPSERT lo actualice en lugar de duplicarlo).

El acceso es **único**: `note.id()`. El ejercicio y el número **no** se leen por
separado en ninguna capa (ADR-053).

> **La forma física de la identidad.** El ERP guarda la clave natural
> `(CAN, EJEALB, NUMALB)` y el ejercicio **con dos dígitos**. La conversión vive
> en un solo sitio, `PurchaseNoteIdentificationMapper.toStoredExercise` (ADR-037).

### 1.8 Tabla resumen de los value objects

#### VOs propios del módulo (`purchase/note/domain/model/vo/`)

| VO | Qué representa | Regla que posee |
|---|---|---|
| `PurchaseNoteId` | Identidad del documento (ejercicio + número) | Ambos componentes no nulos |
| `DocumentDates` | Las tres fechas del documento | `orderDate` **obligatoria**; las otras dos opcionales |
| `References` | Las tres referencias externas | Ninguna obligatoria; una cadena en blanco es **ausencia** |
| `PurchaseProvider` | Proveedor del albarán | Código y nombre comercial no nulos |
| `DocumentObservations` | Observaciones pública e interna | Ninguna obligatoria |
| `ObservationText` | Un texto de observación | No puede estar en blanco |
| `NoteReference` | Una referencia externa | No puede estar en blanco |
| `TaxConfiguration` | Régimen, exención, tipos impositivos y retención | Régimen y exención no nulos |
| `DocumentVatRates` | El mapa de tipos impositivos del documento | Ninguna clave ni tasa nula |
| `VatRate` | Un porcentaje de IVA | `0..100`, máximo 2 decimales |
| `VatExemption` | `NONE` \| `EXEMPT` | — |
| `Withholding` | Retención de IRPF (tasa, base, importe) | La tasa no nula; base e importe opcionales |
| `DocumentTotals` | Base, cuota, retención, total y desglose | §3.2: cuatro igualdades y moneda única |
| `VatBreakdownLine` | Una línea del desglose de IVA | `totalAmount == taxableBase + taxAmount` |
| `LineDiscount` | El descuento de la línea | `NONE` / `PERCENTAGE_CASCADE` / `FIXED_AMOUNT` |
| `LineTaxInfo` | La calificación fiscal de la línea | Tipo y tasa no nulos |
| `LineCommercialPricing` | Coste, precio, descuento e importe de la línea | Misma moneda; el importe no puede ser negativo |
| `ShippingDetails` | Tipo de porte, transportista, peso, seguimiento y coste | El tipo de porte no es nulo |
| `Carrier` | Transportista (código + nombre) | — |
| `Tracking` | Código y URL de seguimiento | — |
| `Weight` | Peso en kilogramos | `≥ 0`, máximo 3 decimales |
| `DocumentCurrency` | Divisa y tipo de cambio del documento | El tipo de cambio es **uno** en euros |
| `SerialNumber` | Un número de serie | No vacío, sin espacios ni `,` ni `;` |
| `BatchNumber` | Un número de lote | No vacío, sin espacios |
| `LineBatchAllocation` | La cantidad de un lote | La cantidad no es cero |

#### VOs compartidos (`shared/domain/valueobjects/`)

Estos **sí** son los de los dos módulos, y son los **atómicos**: no conocen al
albarán, sólo al dato que representan.

| VO | Paquete | Qué representa |
|---|---|---|
| `BillingSeries` | `billing/` | `MAIN` \| `RECTIFYING` \| `REVERSE_CHARGE` |
| `Exercise` | `fiscal/` | El ejercicio fiscal |
| `NoteNumber` | `fiscal/` | El número del documento |
| `LineNumber` | `line/` | El número de línea (`> 0`) |
| `LineDescription` | `line/` | La descripción de la línea |
| `ProductSku` | `identity/` | El código del artículo |
| `Code` | `identity/` | Un código numérico (`> 0`) |
| `TradeName` | `name/` | Un nombre comercial |
| `AgentName` | `name/` | El nombre del agente comercial |
| `Quantity` | `quantity/` | La cantidad de la línea (escala 3) |
| `Amount` | `money/` | Un importe con su moneda (escala 2, no negativo) |
| `Currency` | `money/` | `EUR` \| `GBP` \| `USD` |
| `ExchangeRate` | `money/` | El tipo de cambio |
| `DecimalScales` | `money/` | La política de escalas del bridge (ADR-054) |
| `Date` | `temporal/` | Una fecha del documento |
| `WarrantyDays` | `temporal/` | Los días de garantía (`-1` = sin garantía) |
| `PaymentMethod` | `payment/` | Forma de pago, días, intervalo y número de vencimientos |
| `PaymentMethodName` | `payment/` | El **nombre** de la forma de pago |
| `PaymentDays` | `payment/` | Los días de vencimiento (1..31, sin duplicados) |
| `PaymentIntervalDays` | `payment/` | El intervalo entre cobros |
| `NumberOfPayments` | `payment/` | El número de vencimientos |
| `BillingType` | `payment/` | `DAILY` \| `WEEKLY` \| `MONTHLY` \| `DEPOSIT30` |
| `ProductVatType` | `tax/` | La categoría de IVA (ADR-041) |
| `VatRegime` | `tax/` | El régimen fiscal (2 caracteres) |
| `WithholdingRate` | `tax/` | La tasa de retención |
| `TransportType` | `shipping/` | `PAID` \| `DUE` |

> **Lo que NO está en `shared`.** Los VOs **estructurales** —`DocumentTotals`,
> `TaxConfiguration`, `LineDiscount`, `LineTaxInfo`, `DocumentDates`,
> `LineCommercialPricing`, `ShippingDetails`…— **no** se extrajeron a `shared/`:
> cada módulo tiene **su propia copia** (`purchase/note/domain/model/vo/` y
> `sales/note/domain/valueobjects/`), idéntica salvo por la clase de excepción que
> lanzan. ADR-063 anuncia la extracción de los VOs compartidos a `shared/`; la
> extracción **realizada** es la de los VOs atómicos de la lista de arriba. Es una
> divergencia entre la decisión y el código, y está anotada en §9.

### 1.9 Excepciones de dominio

| Excepción | Hereda de | HTTP | Qué significa |
|---|---|---|---|
| `InvalidPurchaseNoteException` | `MalformedPayloadException` | **400** `validation` | Un componente obligatorio del documento es nulo |
| `InvalidPurchaseNoteValueException` | `InvalidValueException` → `MalformedPayloadException` | **400** `validation` | Un valor o una **invariante del agregado** no se cumple |
| `InvalidObservationTextException` | `DomainException` | **422** `validation` | Un texto de observación en blanco |
| `PurchaseNoteProviderNotFoundException` | `MissingReferenceException` | **422** `provider_not_found` | El proveedor no existe en el ERP |
| `PurchaseNotePaymentMethodNotFoundException` | `MissingReferenceException` | **422** `payment_method_not_found` | La forma de pago no existe en el catálogo |
| `PurchaseNoteProductNotFoundException` | `MissingReferenceException` | **422** `product_not_found` | Alguno de los artículos no existe en el ERP |
| `PurchaseNoteAlreadyInvoicedException` | `ConflictException` | **409** `already_invoiced` | El albarán ya está facturado |
| `PurchaseNoteNotFoundException` | `NotFoundException` | **404** `not_found` | El albarán no existe (borrado) |
| `PurchaseNotePaymentMethodLookupException` | `TechnicalFailureException` | **503** `technical_error` | El catálogo no se pudo leer: **no** es un defecto del payload |
| `PurchaseNotePaymentDaysTooManyException` | `DomainException` | **422** `validation` | Más de dos días de vencimiento (ADR-009) |
| `PurchaseNotePaymentMethodTooLongException` | `DomainException` | **422** `validation` | El código resuelto no cabe en `FORPAG` (ADR-009) |

> Las **invariantes del agregado** (al menos una línea, cuadre de los totales) las
> lanza `InvalidPurchaseNoteValueException`, que hereda de
> `MalformedPayloadException`: por eso son **400** y no 422. El mapeo a HTTP vive
> **exclusivamente** en `shared/infrastructure/http/GlobalExceptionHandler`
> (ADR-058): ningún controller del módulo contiene un `try/catch`.

---

## 2. Estructura y anatomía de la cabecera

```
PurchaseNote
├── id                  PurchaseNoteId (Exercise + NoteNumber)
├── series              BillingSeries
├── dates               DocumentDates (issueDate, deliveryDate, orderDate)
├── references          References (orderReference, customerOrderReference, webOrderReference)
├── provider            PurchaseProvider (Code + TradeName)
├── commercialAgent     Optional<AgentName>
├── paymentMethod       PaymentMethod (nombre, días, intervalo, nº de vencimientos)
├── billingType         BillingType
├── taxConfiguration    TaxConfiguration (régimen, exención, tipos, retención)
├── totals              DocumentTotals (base, cuota, retención, total, desglose)
├── shippingDetails     ShippingDetails (porte, transportista, peso, seguimiento, coste)
├── observations        DocumentObservations
├── currency            DocumentCurrency
└── lines               List<PurchaseNoteLine>   ← entidades internas, planas
```

### 2.1 Identificación

- **Identidad** — `PurchaseNoteId`: `Exercise` + `NoteNumber`. El acceso es
  **único** (`note.id()`), como en `sales` (ADR-053).
- **Serie** — `BillingSeries`: `MAIN`, `RECTIFYING` o `REVERSE_CHARGE`. Es un
  **atributo** del documento, no parte de la identidad. Físicamente viaja en
  `SERFAC` y lo traduce `BillingSeriesColumnTranslator` (ADR-042).

> **El signo de las cantidades depende de la serie.** Sólo una serie
> `RECTIFYING` admite cantidades negativas (§5, A6). Es la razón de que la serie
> sea un atributo **del documento** y no de la línea.

### 2.2 Fechas — `DocumentDates`

| Campo | Obligatoria | Nota |
|---|---|---|
| `issueDate` | no | Si falta, el ERP guarda la fecha de pedido en `FECALB` |
| `deliveryDate` | no | **Sin columna en el ERP**: es una ausencia declarada (§5.3) |
| `orderDate` | **sí** | Viaja en `FECPED` |

Las tres fechas viajan en `dd-MM-yyyy` (ADR-061): la política vive en
`shared/infrastructure/http/RestDateSerializationConfiguration` y **ningún** DTO
declara su propio formato.

### 2.3 Referencias — `References`

Las tres referencias externas (`orderReference`, `customerOrderReference`,
`webOrderReference`) son **opcionales**: una cadena vacía o en blanco es
**ausencia**, no un error. Sólo `orderReference` tiene columna (`SUPED`, 50
caracteres, truncada).

### 2.4 Proveedor — `PurchaseProvider`

El proveedor es un `Code` (el `CODPRO` del ERP) **más** un `TradeName` (el nombre
comercial). El nombre **no se persiste**: la cabecera sólo guarda el código y el
nombre vive en el maestro del módulo `provider`. Por eso la rehidratación
devuelve `tradeName: null` (§5.3).

### 2.5 Agente comercial — `Optional<AgentName>`

El nombre del agente comercial es **opcional** y en blanco significa *sin agente*.
Físicamente viaja en `CODREP` y lo traduce `AgentColumnTranslator` (ADR-027): el
código `NONE = 4` es el valor por defecto y un código desconocido se rehidrata
como **ausencia de agente**, nunca como una excepción.

### 2.6 Moneda y tipo de cambio — `DocumentCurrency`

`DocumentCurrency` une la `Currency` del documento con su `ExchangeRate`. En
euros el tipo de cambio es **uno por definición** (`ExchangeRate.forCurrency`):
el `1.000000` que manda Datom vuelve como `1`.

Cuando el documento **no** está en euros, los importes se guardan en **dos
grupos** de columnas: las columnas base (en euros) y las columnas `*DIV` (en la
divisa del documento). El tipo de cambio es lo que relaciona ambos grupos.

### 2.7 Forma de pago y condiciones — `PaymentMethod`

`PaymentMethod` (VO **compartido**) tiene cuatro cosas:

| Componente | Qué es | Dónde vive |
|---|---|---|
| `paymentMethod` | El **nombre** de la forma de pago (`PaymentMethodName`) | El nombre es la **descripción** del catálogo `forpag`; el **código** es lo que se escribe en `FORPAG` |
| `paymentDays` | Los días de vencimiento dentro del mes | `DIAPAG1` / `DIAPAG2`: **máximo dos** |
| `intervalDays` | El intervalo entre cobros | `PRIVEN` / `ENTVEN` |
| `numberOfPayments` | El número total de vencimientos | `NUMVEN` |

> **El contrato manda el nombre, no el código.** `PurchaseNotePaymentMethodResolver`
> resuelve el nombre contra el catálogo (`PaymentMethodLocator.locate(name)`) y
> devuelve una `PaymentMethodProjection` con el **código**; ese código es el que
> se escribe y el que se compara en la auditoría. El nombre nunca llega a la
> columna (ADR-028).

### 2.8 Periodicidad de facturación — `BillingType`

`DAILY`, `WEEKLY`, `MONTHLY` o `DEPOSIT30`. El contrato lo acepta y el dominio lo
modela, pero **`albfaccp` no tiene `TIPFAC`**: es una **ausencia declarada**, la
rehidratación lo devuelve `null` y la auditoría **no** lo compara (§5.3).

### 2.9 Observaciones — `DocumentObservations`

Dos textos: `publicObservations` (`OBSPED`) e `internalObservations` (`OBSINT`).
Los dos son opcionales y en blanco es **ausencia**.

### 2.10 Logística — `ShippingDetails`

| Componente | Qué es | Nota |
|---|---|---|
| `transportType` | `PAID` \| `DUE` | `TIPPOR` (75 caracteres, truncado) |
| `carrier` | `Carrier` (código + nombre) | Sólo el **código** se persiste (`CODTRA`) |
| `weight` | `Weight` | `PESO` |
| `tracking` | `Tracking` (código + URL) | Sólo el **código** se persiste (`tracking`, 30 caracteres) |
| `freightCost` | `Amount` | `IMPPOR`; `null` significa "sin coste de portes manual" y se escribe a cero |

**No** hay direcciones: la cabecera de compra no tiene columnas de dirección, y el
dominio tampoco las modela.

### 2.11 Configuración fiscal — `TaxConfiguration`

| Componente | Qué es | Nota |
|---|---|---|
| `vatRegime` | `VatRegime` (2 caracteres) | `REGIVA`; el catálogo canónico es el del maestro de Datom (ADR-043) |
| `vatExemption` | `VatExemption` (`NONE` \| `EXEMPT`) | `TIPIVA` |
| `documentVatRates` | `DocumentVatRates` (categoría → tasa) | Un tipo por **tramo**: `TPCIVA1..5` |
| `withholding` | `Withholding` (tasa, base, importe) | `TANIRPF`, `IMPBASIRPF`, `IMPIRPF` |

`TaxConfiguration.rateFor(vatType)` es la única forma de preguntar la tasa de una
categoría: si el documento está **exento**, la tasa es cero; si la categoría no
está declarada, también es cero.

> **La exención por brackets no se persiste.** `ESIMPBAS1..5` existen en el ERP,
> pero el bridge no las escribe: la auditoría no las compara.

---

## 3. Totales y liquidación fiscal

### 3.1 `DocumentTotals`

El VO de totales lleva **cinco** cosas: `taxableBase`, `taxAmount`,
`withholdingAmount`, `total` y `breakdown` (la lista de `VatBreakdownLine`).

Los tres primeros son importes (`Amount`): llevan **moneda**, y esa moneda es la
**del documento**. El agregado comprueba que todos los importes del documento
comparten la misma moneda, y `DocumentTotals.create` que sus cuatro importes la
comparten entre sí.

### 3.2 Las igualdades de `DocumentTotals.create(...)`

| # | Igualdad | Qué impide |
|---|---|---|
| T1 | `taxableBase == Σ breakdown[].taxableBase` | Un desglose que no explica la base |
| T2 | `taxAmount == Σ breakdown[].taxAmount` | Un desglose que no explica la cuota |
| T3 | `total == taxableBase + taxAmount − withholdingAmount` | Un total que no cuadra con sus componentes |
| T4 | Todos los importes (incluido el desglose) comparten la moneda de `taxableBase` | Un documento con dos divisas |

Y en `VatBreakdownLine.create(...)`:

| # | Igualdad | Qué impide |
|---|---|---|
| T5 | `totalAmount == taxableBase + taxAmount` | Una línea de desglose incoherente |
| T6 | Ni la base ni la cuota pueden ser negativas, y una línea con base y cuota a cero se rechaza | Una línea de desglose vacía |

> La **retención** no se descuenta del desglose: el desglose es **por categoría de
> IVA** y su `totalAmount` es el total **sin** retención. Ése es el caso C del
> catálogo de payloads: base `357.00`, cuota `74.97`, `totalAmount` del desglose
> `431.97` y total del documento `378.42` (con `53.55` de retención).

### 3.3 `VatBreakdownLine`

Una línea del desglose: `vatType` (categoría), `percentage` (tasa),
`taxableBase`, `taxAmount` y `totalAmount`. El `percentage` **no** es la fuente de
la cuota: la cuota es un **dato** que manda Datom, y el dominio sólo comprueba que
el desglose cuadre con el total.

### 3.4 `DocumentTotals.matches(other)` — contraste post-guardado

`matches` es el predicado de **igualdad de contenido** entre dos juegos de
totales: se usa para contrastar lo que se ha escrito con lo que se ha releído.
Compara importes con `compareTo` (no con `equals`, para no depender de la escala)
y las listas de desglose **por posición**.

### 3.5 `ProductVatType`

Las categorías de IVA del contrato son los **nombres de las constantes** del enum
compartido (ADR-041): `STANDARD`, `REDUCED`, `SUPER_REDUCED`, `SPECIAL`,
`SUPER_REDUCED_SPECIAL`. El enum **no** lleva el código físico: el código
`TIPIVAART` (`N`/`R`/`S`/`L`/`T`) es de
`shared/infrastructure/erp/wingest/tax/ProductVatTypeColumnTranslator` (ADR-042).

---

## 4. Entidad `PurchaseNoteLine`

La línea de compra es **plana**. No tiene padre, no tiene rol de pack y no tiene
extensiones (ADR-063). Es una entidad **interna** del agregado: no tiene
identidad propia y su identidad es su posición (`lineNumber`).

### 4.1 Componente a componente

| Componente | Tipo | Qué es |
|---|---|---|
| `lineNumber` | `LineNumber` | El número de línea (`> 0`), único en el documento |
| `sku` | `ProductSku` | El código del artículo |
| `description` | `LineDescription` | El texto de la línea (se **trunca** a 100 caracteres) |
| `weight` | `Weight` | El peso en kilogramos |
| `quantity` | `Quantity` | La cantidad (escala 3, no nula, distinta de cero) |
| `warranty` | `WarrantyDays` | Los días de garantía (`-1` = sin garantía). **Sin columna** |
| `pricing` | `LineCommercialPricing` | Coste, precio, descuento e importe |
| `taxInfo` | `LineTaxInfo` | La categoría y la tasa de IVA de la línea |
| `serialNumbers` | `List<SerialNumber>` | Los números de serie unitarios |
| `batches` | `List<LineBatchAllocation>` | Las asignaciones por lote |

### 4.2 La línea no tiene identidad propia

`PurchaseNoteLine` **no** implementa `equals` / `hashCode`: dos líneas con el mismo
contenido pero distinto `lineNumber` son distintas. La clave con la que el gateway
**empareja** las líneas en la reconciliación es `NUMLIN`, que es el `lineNumber`.

### 4.3 Lo que la línea **no** tiene

- **Jerarquía**: ni padre, ni rol (`PACK_HEADER`, `PACK_COMPONENT`,
  `WORKSHOP_EXTENSION`…), ni `PackageCount`.
- **Línea de comentario**: no hay `COMENTAR` en `albfaclp`.
- **Dirección de entrega ni almacén**: `CODALM` se escribe siempre vacío.
- **Volumen**: `VOL` a cero.
- **Fecha propia**: `FECENT` guarda la fecha de emisión del documento.

### 4.4 El truncado de la descripción

`DESMOD` es `char(100)`. Una descripción más larga se **trunca** (ADR-009): es un
campo **derivado** (un texto libre que el ERP puede mostrar en pantalla), así que
el truncado es **silencioso** — la respuesta es 200 y no hay aviso. El truncado lo
aplica `MappingUtils.truncate` con `PurchaseNoteDefaults.DESMOD_MAX = 100`.

### 4.5 La cantidad se escribe dos veces

`CANPED` (cantidad pedida) y `CANSER` (cantidad servida) reciben **el mismo**
valor: el contrato tiene **una** cantidad. La auditoría compara las **dos**
columnas por separado (§5.2 del catálogo de auditoría), porque son columnas
distintas del ERP.

### 4.6 Trazabilidad: series y lotes

La línea admite **dos** modelos de trazabilidad, y son **excluyentes**:

| Modelo | Regla | Persistencia |
|---|---|---|
| **Números de serie** | **Uno por unidad** de la línea: `serialNumbers.size() == |cantidad|` (en valor absoluto) y sin duplicados | `SERIE`, separados por comas |
| **Lotes** | Las cantidades de los lotes **suman exactamente** la cantidad de la línea, sin números de lote repetidos | **Sin columna**: los lotes se pierden |

> Una cantidad **decimal** no puede llevar números de serie: no hay unidad entera
> que serializar. En ese caso la línea se rechaza con **400**.
>
> Los lotes son la **ausencia declarada** más dolorosa del contrato: el dominio
> los valida (suma exacta, sin duplicados) y la rehidratación siempre devuelve una
> lista **vacía**.

### 4.7 El descuento de la línea

`LineDiscount` tiene tres formas:

| Tipo | Qué significa | Cómo se calcula |
|---|---|---|
| `NONE` | Sin descuento | 0 |
| `PERCENTAGE_CASCADE` | Una cascada de escalones porcentuales | Cada escalón descuenta sobre lo que **queda** del anterior: `10 % + 5 %` sobre `100.00` descuenta `14.50` y deja `85.50` |
| `FIXED_AMOUNT` | Un importe fijo | Se resta del bruto |

En ambos casos el resultado es el **importe de la línea**
(`LineCommercialPricing.lineTotal`), que no puede ser negativo: un descuento mayor
que el bruto se rechaza.

Físicamente, `TANDTO` guarda **un** porcentaje: la cascada se aplana a su
equivalente (`10 % + 5 %` → `14.50`) y el descuento de **importe fijo se escribe a
cero** (`TANDTO = 0.00`), porque una columna de porcentaje no puede guardar un
importe. El descuento fijo sí queda descontado del importe de la línea (`SUBTOT`),
pero **no** es recuperable en la lectura.

---

## 5. Catálogo de invariantes del agregado

### 5.1 Invariantes de cabecera (`PurchaseNote.create(...)`)

| # | Invariante | Qué impide |
|---|---|---|
| **A1** | `id`, `series`, `dates`, `references`, `observations`, `provider`, `taxConfiguration`, `currency` y `totals` **no son nulos** | Un documento sin identidad, sin proveedor o sin totales |
| **A2** | El documento tiene **al menos una línea** | Un albarán sin contenido comercial |
| **A3** | Los **números de línea son únicos** | Dos líneas con el mismo `NUMLIN` no se podrían emparejar |
| **A4** | **Todos los importes** del documento (totales, desglose, retención, portes y líneas) comparten la **divisa del documento** | Un documento con dos divisas |
| **A5** | `totals.withholdingAmount` **coincide** con el importe de la retención de la configuración fiscal, y es **cero** si el documento **no** lleva retención | Una retención declarada que no está en los totales |
| **A6** | Una cantidad **negativa** sólo se admite en la serie `RECTIFYING` | Un albarán normal con una línea negativa |
| **A7** | La **base imponible del desglose** es la suma de los importes de las líneas **por categoría de IVA**, admitiendo como única diferencia el **coste de portes** (que se imputa al tramo `STANDARD`) | Un desglose que no explica las líneas |

> **A7 en detalle.** El desglose agrupa las líneas por su categoría de IVA; la
> base de cada categoría tiene que ser la suma de los importes de sus líneas. La
> **única** tolerancia es el coste de portes: cuando el documento configura un
> `freightCost`, la diferencia entre el desglose y la suma de las líneas puede ser
> exactamente ese importe, y sólo si el tramo de los portes es el `STANDARD`.
>
> **Nota sobre A6.** El agregado admite el signo negativo en la serie
> rectificativa, pero la **valoración** de la línea se calcula **antes**
> (`LineCommercialPricing.create` rechaza un importe de línea negativo). En la
> práctica, una cantidad negativa acaba rechazada por la valoración: la regla A6
> sólo es alcanzable si la línea no tiene valoración.

### 5.2 Invariantes de línea (`PurchaseNoteLine.create(...)`)

| # | Invariante | Qué impide |
|---|---|---|
| **L1** | `lineNumber`, `sku`, `description`, `weight`, `quantity`, `warranty`, `pricing` y `taxInfo` no son nulos | Una línea a medio construir |
| **L2** | La línea **no** lleva series **y** lotes a la vez | Dos modelos de trazabilidad incompatibles |
| **L3** | Los números de serie **no** se repiten | Una serie duplicada |
| **L4** | Hay **exactamente un** número de serie por unidad (valor absoluto de la cantidad), y la cantidad ha de ser **entera** | Series de más, de menos o sobre una cantidad decimal |
| **L5** | Las cantidades de los lotes **suman exactamente** la cantidad de la línea | Lotes que no cuadran |
| **L6** | Los números de lote **no** se repiten | El mismo lote asignado dos veces |

### 5.3 Las ausencias declaradas

Hay datos que el **contrato acepta**, el **dominio modela** y el **ERP no tiene
columna**. No son errores: son **degradaciones documentadas** del camino de
escritura, y la rehidratación los devuelve **vacíos**.

| Ausencia | Columna que falta | Efecto en la respuesta |
|---|---|---|
| La **fecha de entrega** de la cabecera | `albfaccp` no tiene columna | `dates.deliveryDate` vuelve `null` |
| La **periodicidad de facturación** | `albfaccp` no tiene `TIPFAC` | `billingType` vuelve `null` |
| El **nombre comercial del proveedor** | La cabecera sólo guarda `CODPRO` | `provider.tradeName` vuelve `null` |
| La **garantía** de la línea | `albfaclp` no tiene columna | `lines[].warrantyDays` vuelve `null` |
| Los **lotes** de la línea | `albfaclp` no tiene columna | `lines[].batches` vuelve `[]` |
| El **nombre** del transportista | La cabecera sólo guarda `CODTRA` | `carrier.name` vuelve `null` |
| La **URL** de seguimiento | La cabecera sólo guarda `tracking` | `tracking.url` vuelve `null` |
| El **descuento de importe fijo** | `TANDTO` es un porcentaje | El descuento vuelve como `NONE` |
| Los **escalones** de la cascada | `TANDTO` guarda un único porcentaje | Vuelve un único escalón equivalente |

### 5.4 Qué **no** garantiza el bypass

El constructor de bypass **no** comprueba nada de §5.1 ni de §5.2. El bypass:

- tolera un documento **sin líneas** (la rehidratación construye la cabecera antes
  que sus líneas);
- tolera una **cantidad negativa** en cualquier serie;
- tolera totales que **no cuadran** con las líneas;
- tolera una **moneda** mixta;
- tolera una retención que no coincide con los totales.

Es lo correcto: la lectura **no** puede fallar por el estado de una fila ya
persistida.

---

## 6. Persistencia real en Wingest

### 6.1 Topología

| Tabla | Qué es | Clave |
|---|---|---|
| `albfaccp` | La cabecera del albarán | `(CAN, EJEALB, NUMALB)` |
| `albfaclp` | Las líneas del albarán | `(CAN, EJEALB, NUMALB, NUMLIN)` + `IDRECNO` |
| `newcontador` | Los tres contadores del módulo | `(CAN, EJE, ELEMENTO)` |
| `forpag` / `proveedo` / `articulo` | Catálogos de sólo lectura | — |

El canal es `"B"` (`PurchaseNoteDefaults.CHANNEL`): es la regla fija de la
integración, no un parámetro (ADR-049).

### 6.2 Mapeo de la cabecera — "concepto de dominio ↔ columna física"

| Concepto | Columna | Notas |
|---|---|---|
| `id.exercise` | `EJEALB` | `exercise % 100` (ADR-037) |
| `id.number` | `NUMALB` | |
| `series` | `SERFAC` | Traducido por `BillingSeriesColumnTranslator` |
| `provider.code` | `CODPRO` | |
| `dates.issueDate` | `FECALB` | Si falta, se usa la fecha de pedido |
| `dates.orderDate` | `FECPED` | |
| `paymentMethod` (código) | `FORPAG` | `char(2)`: el cap se comprueba **antes** de escribir |
| Condiciones de cobro | `NUMVEN`, `PRIVEN`, `ENTVEN`, `DIAPAG1`, `DIAPAG2` | |
| `commercialAgent` | `CODREP` | `AgentColumnTranslator`; `NONE = 4` |
| `references.orderReference` | `SUPED` | `char(50)`, truncado |
| `observations` | `OBSPED`, `OBSINT` | |
| `taxConfiguration` | `REGIVA`, `TIPIVA`, `TPCIVA1..5` | Un tipo por tramo |
| `taxConfiguration.withholding` | `TANIRPF`, `IMPBASIRPF`, `IMPIRPF` | |
| `currency.currency` | `CODDIV` | |
| `currency.exchangeRate` | `ULTVAL` | `numeric(19,8)` |
| `totals` | `TOTFAC`, `IMPBAS1..5`, `IMPIVA1..5` | Por tramo |
| `shippingDetails` | `CODTRA`, `TIPPOR`, `IMPPOR`, `tracking`, `PESO`, `VOL` | `VOL` a cero |
| Importes en divisa | `*DIV` | Sólo si la divisa no es EUR |
| — | `EJEFAC`, `NUMFAC`, `CODUSU`, `COMUNICA`, `SEMANA`, `idcompra` | Facturación, usuario y contadores: los pone el ERP o la integración |

### 6.3 Mapeo de la línea — "concepto de dominio ↔ columna física"

| Concepto | Columna | Notas |
|---|---|---|
| `lineNumber` | `NUMLIN` | La clave de emparejamiento |
| — | `IDLINEA` | Contador técnico (ADR-026) |
| `sku` | `CODART` | `char(20)` |
| `description` | `DESMOD` | `char(100)`, **truncada** |
| `quantity` | `CANPED` **y** `CANSER` | Duplicado |
| `weight` | `PESO` | |
| — | `FECENT` | La fecha de emisión del documento |
| `pricing.unitPrice` | `PRE` | |
| `pricing.unitCost` | `PRECOS` | |
| `pricing.lineTotal` | `SUBTOT` | Precio × cantidad − descuento |
| `pricing.discount` | `TANDTO` | Sólo el descuento **porcentual** (la cascada, aplanada) |
| `taxInfo.vatType` | `TIPIVAART` | Traducido por `ProductVatTypeColumnTranslator` |
| `serialNumbers` | `SERIE` | Separados por comas |
| Importes en divisa | `PREDIV`, `SUBTOTDIV`, `PUNVERDIV` | `PUNVERDIV` a cero |
| — | `CODALM`, `VOL` | Vacíos o a cero |

### 6.4 Los tres contadores (ADR-026)

| `CAN` | `EJE` | `ELEMENTO` | Familia | Para qué | Cómo avanza |
|---|---|---|---|---|---|
| `ZZ` | `99` | `IDCOMPRA` | **Técnica** | `albfaccp.idcompra` | `+1` atómico (`nextValue`) |
| `B` | `26` | `NUMALBPRO` | **De dominio** | Numeración de albaranes de compra | **Sólo** avanza cuando el número entrante es **mayor** que el almacenado (`ensureAndAdvance`) |
| `ZZ` | `99` | `IDLINEA` | **Técnica** | `albfaclp.idlinea` | Reserva un **bloque** entero por albarán (`nextLineIds`) |

Las dos familias son **tipos separados** (`DomainCounterKey` y
`TechnicalSequenceKey`): una mezcla no compila. `IDCOMPRA` **nunca** es una señal
de facturación: la señal es `NUMFAC > 0` (ADR-025).

### 6.5 Reconciliación de las líneas

El gateway **no** borra las líneas en bloque: las **empareja por `NUMLIN`**.

| Situación | Efecto |
|---|---|
| La línea sigue en el payload | Sobrevive: conserva su `IDRECNO` y su `IDLINEA`; se reescriben sus valores |
| La línea es **nueva** | Toma un identificador **nuevo** del bloque `IDLINEA` reservado |
| La línea **desaparece** | Se borra **su** fila, y sólo la suya |

### 6.6 Creación frente a actualización

El `save` es un **UPSERT por clave natural** `(CAN, EJEALB, NUMALB)` (ADR-012):

- Si la fila **no** existe: se crea, se consumen los contadores (`IDCOMPRA`,
  `NUMALBPRO`) y se reserva el bloque de `IDLINEA`.
- Si la fila **existe**: se **actualiza**. Los campos de identidad y de estado
  (`CAN`, `EJEALB`, `NUMALB`, `SERFAC`, `EJEFAC`, `NUMFAC`, `idcompra`) **no** se
  tocan: son de la fila persistida. **No** se avanza ningún contador.

### 6.7 Borrado en cascada

El borrado es **ordenado**: primero las líneas (`albfaclp`), luego `flush`, y sólo
después la cabecera (`albfaccp`), porque la tabla de líneas tiene FK a la de
cabecera. El estado de facturación se **revalida dentro de la transacción**: un
albarán facturado entre la validación y el borrado no se borra.

---

## 7. Casos de uso y contrato HTTP

### 7.1 Puertos

| Puerto | Owned by | Para qué |
|---|---|---|
| `ErpPurchaseNoteGateway` | `purchase` | Leer, escribir y borrar el albarán; saber si está facturado |
| `ErpPurchaseNoteAuditGateway` | `purchase` | La lectura de auditoría: la fila y las líneas, y el rango por fecha |
| `LocateProviderUseCase` | `provider` | ¿Existe el proveedor? (API pública del dueño) |
| `PurchaseNotePaymentMethodResolver` | `purchase` | Resolver el **nombre** de la forma de pago (delega en `LocatePaymentMethodUseCase` de `shared`) |
| `LocateProductUseCase` | `catalog` | ¿Existe el artículo? (API pública del dueño) |

Las referencias externas se consumen por la **API pública de aplicación** del
módulo dueño, nunca por un puerto propio de `purchase`: no hay ni puertos ni
adaptadores de referencia intermedios (ADR-047 §2.2, ADR-068). El resolver de
forma de pago vive en la capa de aplicación de `purchase` porque traduce el
error sellado del catálogo a las excepciones del módulo (ADR-068). Sólo
`WingestPurchaseNoteGateway` y `WingestPurchaseNoteAuditGateway` conservan el
selector `erp.adapter`.

### 7.2 Casos de uso

| Caso de uso | Qué hace |
|---|---|
| `SyncPurchaseNoteUseCase` | Construye el agregado por la vía validada, comprueba las guardas y persiste; devuelve el albarán **rehidratado** |
| `DeletePurchaseNoteUseCase` | Borra el albarán en cascada, con el 404 antes que el 409 |
| `AuditPurchaseNoteUseCase` | Audita un albarán (bypass) y devuelve el informe |
| `AuditPurchaseNoteBatchUseCase` | Audita un rango y añade los albaranes que el ERP tiene y Datom no envió |

### 7.3 Los errores de referencia de la sincronización

Los **422 con código propio** (`provider_not_found`, `payment_method_not_found` y
`product_not_found`) los producen las tres excepciones de
`purchase/note/application/usecase/` que heredan de `MissingReferenceException`:
`PurchaseNoteProviderNotFoundException`,
`PurchaseNotePaymentMethodNotFoundException` y
`PurchaseNoteProductNotFoundException`. El módulo **no** declara un vocabulario
cerrado de errores propio (ADR-063 §6.2 E2, que retiró el antiguo
`PurchaseNoteSyncError`): el resto de los errores son los de la taxonomía canónica
(§1.9). Todos los 4xx y 5xx salen por el `GlobalExceptionHandler` global.

### 7.4 Endpoints

| Método | Ruta | Respuesta |
|---|---|---|
| `POST` | `/api/purchase-notes/sync` | **200** con el `PurchaseNoteDto` rehidratado |
| `DELETE` | `/api/purchase-notes/{exercise}/{number}` | **204** sin cuerpo · **404** si no existe · **409** si está facturado |
| `POST` | `/api/purchase-notes/audit` | **200** con el `AuditResultDto` |
| `POST` | `/api/purchase-notes/audit/batch` | **200** con el `AuditBatchResultDto` |

Los tres controllers son **agnósticos del adaptador ERP activo** (ADR-064): no
llevan `@ConditionalOnProperty`, de modo que el endpoint no desaparece en
silencio del OpenAPI cuando cambia el adaptador. El cableado se garantiza por la
**inyección obligatoria por constructor** del caso de uso: sin adaptador no hay
caso de uso, y el arranque falla con `NoSuchBeanDefinitionException`. Sólo los
adaptadores secundarios de Wingest (`WingestPurchaseNoteGateway` y
`WingestPurchaseNoteAuditGateway`) conservan la condición de `erp.adapter`.

### 7.5 La auditoría de consistencia

La auditoría es la capacidad que confronta el documento que Datom envía con la
fila que el ERP tiene. Sus dos rasgos esenciales:

- **Es de sólo lectura**: no escribe, no avanza contadores, no reserva
  identificadores.
- **Construye el agregado por la vía bypass**: un documento incoherente **no** es
  un error, es una **discrepancia**.

El motor de comparación es **compartido** con `sales`
(`shared/application/audit/`), y el contrato HTTP también (ADR-062). Lo que
distingue a compra es **qué columnas compara**: 55 de cabecera y 15 de línea. El
catálogo completo está en
[`purchase-note-audit-postman-payloads.md`](purchase-note-audit-postman-payloads.md) §5.

---

## 8. Verificación y trazabilidad

### 8.1 Ficheros del dominio documentados

| Fichero | Qué define |
|---|---|
| `purchase/note/domain/model/PurchaseNote.java` | La raíz del agregado y sus invariantes A1..A7 |
| `purchase/note/domain/model/PurchaseNoteLine.java` | La entidad de línea y sus invariantes L1..L6 |
| `purchase/note/domain/model/vo/*.java` | Los VOs propios del módulo (§1.8) |
| `purchase/note/domain/exception/*.java` | Las excepciones del dominio |
| `purchase/note/application/mapper/PurchaseNoteDtoMapper.java` | La traducción del DTO al agregado, con las dos vías de construcción, y del agregado al DTO rehidratado |
| `purchase/note/application/dto/PurchaseNoteDto.java` | El payload canónico: petición, auditoría y respuesta rehidratada |
| `purchase/note/application/usecase/*.java` | Los cuatro casos de uso |

### 8.2 Matriz de trazabilidad invariante ↔ test

| Invariante | Test que la fija |
|---|---|
| A1 (componentes no nulos) | `PurchaseNoteTest`, `PurchaseNoteDtoMapperTest` |
| A2 (al menos una línea) | `PurchaseNoteTest` |
| A3 (números de línea únicos) | `PurchaseNoteTest` |
| A4 (moneda única) | `PurchaseNoteTest` |
| A5 (retención coherente con los totales) | `PurchaseNoteTest` |
| A6 (signo de la cantidad según la serie) | `PurchaseNoteTest` |
| A7 (desglose vs. líneas, con la tolerancia de los portes) | `PurchaseNoteTest` |
| T1..T6 (igualdades de los totales y del desglose) | `DocumentTotalsTest`, `VatBreakdownLineTest` |
| L1..L6 (invariantes de la línea) | `PurchaseNoteLineTest` |
| Cascada y descuento fijo | `LineDiscountTest`, `LineCommercialPricingTest` |
| Escala y redondeo | `DecimalScalesTest` (en `shared`), `PurchaseNoteDefaults` |
| Rehidratación | `PurchaseNoteEntityMapperTest`, `PurchaseNoteLineEntityMapperTest` |
| Ciclo completo contra SQL Server real | `PurchaseNoteLifecycleIT` |

### 8.3 Comando de verificación

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl purchase verify
```

---

## 9. Riesgos, follow-ups y deuda conocida

| # | Riesgo | Impacto | Estado |
|---|---|---|---|
| R1 | Los **VOs estructurales** (`DocumentTotals`, `TaxConfiguration`, `LineDiscount`, `LineTaxInfo`…) están **duplicados** en `purchase/` y en `sales/note/`, idénticos salvo por la excepción que lanzan. ADR-063 anuncia su extracción a `shared/` | Dos copias que divergen | **Abierto**: exige un ADR propio |
| R2 | El **descuento de importe fijo** no tiene columna: se escribe `TANDTO = 0.00` y la lectura devuelve `NONE` | El descuento se pierde en el viaje de vuelta | **Declarado** (ausencia del ERP) |
| R3 | Los **lotes** de la línea no tienen columna | La trazabilidad por lote se pierde | **Declarado** |
| R4 | La **fecha de entrega**, la **periodicidad**, el **nombre del proveedor**, el **nombre del transportista** y la **URL de seguimiento** no tienen columna | El documento rehidratado es más pobre que el enviado | **Declarado** |
| R5 | La regla **A6** (signo negativo sólo en serie rectificativa) es, en la práctica, inalcanzable: la valoración de la línea rechaza antes un importe negativo | La serie rectificativa no puede llevar líneas negativas | **Observado**: documentado, sin corregir |
| R6 | `purchase` mantiene su propia copia de los VOs estructurales y `sales` la suya | Divergencia | Ver R1 |

---

## 10. ADRs que gobiernan este módulo

| ADR | Qué decide |
|---|---|
| ADR-001 | Comunicación: REST síncrono, bridge sin estado, JDBC contra el ERP Externo |
| ADR-002 | Stack y §5 Clean Architecture (la pureza del dominio está verificada por el build) |
| ADR-007 | Doble vía de construcción (validada / bypass) |
| ADR-009 | Política de truncado: *round-trip* frente a campo derivado |
| ADR-012 | UPSERT por clave natural (sin `@Version`) |
| ADR-021 | Utilidades de mapeo canónicas en `shared/infrastructure` |
| ADR-022 | La proyección de la forma de pago viaja a la persistencia |
| ADR-025 | Facturado ⇔ `NUMFAC > 0` |
| ADR-026 | Las dos familias de contadores |
| ADR-027 | El catálogo de agentes comerciales |
| ADR-028 | La forma de pago: el **nombre** es la descripción del catálogo; el código es el físico |
| ADR-037 | El ejercicio con dos dígitos, con la normalización en la infraestructura |
| ADR-041 / ADR-042 | Los tokens del contrato son ingleses; los códigos físicos son de la infraestructura |
| ADR-043 | El régimen fiscal como VO alfanumérico |
| ADR-044 | El borrado del albarán de compra |
| ADR-045 / ADR-046 / ADR-062 | La auditoría: motor compartido, lote y contrato HTTP canónico |
| ADR-047 | Las guardas de existencia del albarán de compra |
| ADR-048 | Los adaptadores de referencia son neutrales de vendor |
| ADR-049 | El canal `CAN` sale del dominio |
| ADR-053 | La identidad es el VO tipado `PurchaseNoteId`, con un único accessor |
| ADR-054 | La política de escalas, el redondeo y el signo de los importes |
| ADR-057 | La demarcación transaccional y la gramática de logging en los adaptadores |
| ADR-058 | La taxonomía canónica de excepciones y el contrato HTTP global |
| ADR-061 | Las fechas en `dd-MM-yyyy` en el borde REST |
| **ADR-063** | **La paridad estructural y de reglas de negocio con `sales`** |
