# Especificación técnica de dominio — `SalesNote` (raíz del agregado)

| Campo | Valor |
|---|---|
| **Módulo** | `sales` — subdominio `note` |
| **Agregado** | `com.digalco.erp.sales.note.domain.entities.SalesNote` |
| **Requisito** | RF-7 (sincronización del albarán de venta), RF-7b / RF-7c |
| **Paquete** | `com.digalco.erp.sales.note.domain` |
| **Estado** | Dominio implementado y verificado (270 tests en verde). La capa `infrastructure/` **no existe** → §6 es *propuesta*. |
| **Idioma** | prosa en castellano; identificadores, literales y mensajes en inglés (ADR-024) |
| **Alcance** | La **raíz del agregado** y sus invariantes. El detalle de campo y cálculo de cada línea vive en `sales-note-domain-design.md` §4 y en `sales-note-lines.svg`. |
| **Decisiones cerradas** | R15 (ciclo de vida) y R16 (dirección de facturación) — ver §0.2 |

---

## 0. Contexto, desviaciones y decisiones

### 0.1 Mapa de la documentación de `sales/note`

| Artefacto | Foco | Cuándo consultarlo |
|---|---|---|
| [`sales-note-domain-design.md`](sales-note-domain-design.md) | Documento **integral** del subdominio: aggregate root, entidad de línea, 30 VOs, liquidación fiscal, invariantes A1..A12, propuesta de mapeo a Wingest | Lectura completa del subdominio |
| **`sales-note-aggregate-root-spec.md`** (este fichero) | **Especificación técnica normativa de la raíz**: identidad, ciclo de vida, consolidación fiscal, invariantes de agregación, algoritmo de construcción | Cuando el cambio afecta a la **cabecera**, a las **reglas entre cabecera y líneas** o a la **construcción del agregado** |
| [`sales-note-overview.svg`](sales-note-overview.svg) | Forma del agregado sin ruido: raíz, entidad interna y VOs estructurantes. Sin atributos ni métodos | Orientación en 30 segundos |
| [`sales-note-postman-payloads.md`](sales-note-postman-payloads.md) | **Catálogo de payloads JSON** verificados contra `POST /api/sales-notes/sync`: los cinco `LineRole` con datos reales del seed, las invariantes de jerarquía que el agregado rechaza y qué se persiste en `albfacli.COMENTAR` | Pruebas manuales (Postman / `curl`) |
| [`sales-note-header.svg`](sales-note-header.svg) | Detalle de cabecera y totales en tres columnas, con atributos y tipos reales | Modificar un VO de cabecera |
| [`sales-note-lines.svg`](sales-note-lines.svg) | Detalle de `SalesNoteLine`: jerarquía, producto, valoración, fiscalidad y trazabilidad | Modificar una línea |

### 0.2 Decisiones de arquitectura que gobiernan esta especificación

Las siguientes decisiones están **cerradas** y son parte del contrato del agregado:

| # | Decisión | Consecuencia técnica |
|---|---|---|
| **D-R15** | **El ciclo de vida del documento NO es dominio de este agregado.** Datom gobierna el estado local (borrador / emitido / sincronizado / anulado) y Wingest el estado remoto (facturado / no facturado). `SalesNote` es **stateless** en ese sentido: no replica estado de integración. | **No** se introducen VOs de estado (`SalesNoteStatus`, `SyncStatus`) ni metadatos de sincronización (`lastSyncedAt`) en el agregado. Lo que el dominio sí gobierna es la **serie** (`BillingSeries`), que es *tipo de documento*, no *estado*. Ver §3.2 y §6.4. |
| **D-R16** | **La dirección de facturación NO viaja en el albarán.** `ShippingDetails.deliveryAddress` es la dirección de la expedición física y es lo único que acompaña al documento. La facturación permanece en el agregado `Customer`. | `sales/note` **no** modela dirección de facturación. `sales` **no** depende de `erp-bridge-customer`; la referencia al cliente es el VO compartido `Code`. Ver §2.5 y §2.9. |

> **Consecuencia operativa de D-R15**: un albarán sincronizado que cambia en Wingest es **otro documento**, no el mismo documento mutado. La regla "crear o actualizar" de RF-7 se resuelve por la **clave natural** `(ejercicio, número)`, no por mutación — coherente con ADR-012 (UPSERT por clave natural).

### 0.3 Elementos del encargo que el código **no** contiene

Un documento de diseño que inventa tipos es documentación muerta. Estos seis elementos se verificaron **ausentes** en todo el repositorio:

| Pedido | Realidad verificada | Consecuencia en esta especificación |
|---|---|---|
| `SalesNoteId` (VO de identidad) | **NO EXISTE** en ningún `.java` | La identidad es la pareja `Exercise` + `NoteNumber` (§3.1) |
| Estado del documento | **NO EXISTE** (ni enum ni campo) | Fuera del dominio por D-R15 (§3.2) |
| `PaymentMethodId` | **NO EXISTE**. Equivalente real: `shared/.../payment/PaymentMethodName` (texto) | §2.7 |
| Referencia a cliente por `CustomerId` / código fiscal | **NO EXISTE**. `shared/.../identity/Code` es el código; `sales/pom.xml` sólo depende de `erp-bridge-shared` → `CustomerIdentification` **no es importable** | §2.5 |
| Dirección de **facturación** | **NO EXISTE en `sales/note`**: la única `Address` es `deliveryAddress`. La de facturación vive en `customer/Customer.billingAddress()` | Fuera del agregado por D-R16 (§2.9) |
| Versión / metadatos de sincronización | **NO EXISTE**: ni `@Version`, ni `version`, ni `lastSyncedAt`, ni `syncStatus` | Son responsabilidad de infraestructura (§6.4) |

> **Por qué importa.** `Amount` es **no negativo por invariante**, así que un abono **no** es representable a nivel de línea ni de cabecera; hoy se modela a nivel de documento (serie `RECTIFYING`). Y el dominio **no calcula** cuotas de IVA: recibe la foto liquidada de Datom y actúa como custodio de la coherencia aritmética (§4).

---

## 1. Visión general y responsabilidades del agregado

### 1.1 Qué es el albarán de venta

El **albarán de venta** es el documento que viaja desde el ERP operativo (**Datom**, fuente de verdad) hacia el ERP externo de facturación y contabilidad (**Wingest**). Datom lo crea y actualiza; el puente lo transporta y lo materializa en Wingest para que pueda ser facturado allí. En Wingest el albarán es la **puerta de entrada a la facturación**: cuando se emite una factura, el albarán pasa a estado *facturado* y deja de ser editable.

En el modelo de dominio, el albarán **es** el agregado `SalesNote`. No existe una entidad `SalesNoteHeader` separada: cabecera y líneas forman una única unidad consistente por construcción (decisión de `odd/tasks/sales-note-header-draft.md`).

### 1.2 Por qué es un *aggregate root*

| Motivo | Consecuencia en el código |
|---|---|
| La **identidad** es la clave natural `(exercise, number)` y vive en la cabecera | `equals`/`hashCode` se apoyan **sólo** en esa pareja (§3.1) |
| La **integridad fiscal** sólo se evalúa con cabecera + líneas a la vez (A12) | Vive en `SalesNote.requireTotalsCoherence`, no en `DocumentTotals` |
| La **integridad de la jerarquía de packs** es una regla *entre* líneas | A1–A9 viven en `requireLineHierarchy` / `requirePacks` |
| La **coherencia de divisa** es transversal (cabecera ↔ líneas ↔ portes ↔ retención) | `requireLineCurrencies` + `requireTotalsCurrency` + `requireDocumentCurrency` |

`SalesNoteLine` es, por tanto, una **entidad dependiente**: sin identidad propia fuera de su cabecera, con ciclo de vida subordinado y invariantes evaluadas dentro del agregado.

### 1.3 Flujo Datom ↔ Wingest (RF-7)

1. Datom guarda o actualiza un albarán → el ERP externo **primero valida su estado** en Wingest.
2. Wingest devuelve el estado (**facturado / no facturado**) y, si está facturado, su total.
3. Si **no** está facturado, se busca por **Ejercicio + Número**: existe → actualiza; no existe → crea.
4. Éxito → Wingest devuelve fecha/hora de sincronización; Datom actualiza el albarán a estado "Sincronizado".
5. Fallo → Wingest devuelve el motivo; Datom actualiza su estado local en consecuencia.

Los pasos 1–5 **no** pertenecen al dominio: son orquestación de aplicación e infraestructura. Lo que sí es dominio es (a) el conjunto de invariantes que hace aceptable el documento, y (b) el patrón `DocumentTotals.matches(...)`, que contrasta **exactamente** la foto enviada por Datom con la releída de Wingest.

> **Estado actual**: `ErpSalesNoteGateway` es una **interfaz vacía** (sin un solo método) y `sales/note/infrastructure/` sólo contiene directorios `.gitkeep`. Los pasos 1–5 **no** están implementados.

### 1.4 Responsabilidades del agregado

| Responsabilidad | Cómo la ejerce |
|---|---|
| **Integridad fiscal** — cuadre al céntimo entre líneas y cabecera | A12 (`requireTotalsCoherence`) + aritmética de `DocumentTotals.create` (§4) |
| **Integridad de la jerarquía de packs** | A1–A9 (`requireLineHierarchy`, `requirePacks`) |
| **Integridad de la trazabilidad** (seriales / lotes) | `SalesNoteLine.create` → `requireTraceabilityRules` |
| **Coherencia de divisa** de todos los importes | A10 + `requireTotalsCurrency` + `requireDocumentCurrency` |
| **Coherencia de la retención** entre config fiscal y totales | `requireWithholdingCoherence` |
| **Aislamiento del dominio** | `domain/` es Java puro: sin Spring, sin Jakarta, sin JPA |

### 1.5 Frontera: qué **no** es responsabilidad del agregado

| No es responsabilidad del dominio | Dónde vive |
|---|---|
| **Persistencia** (guardar, leer, mapear a filas) | `sales/note/infrastructure/` — hoy inexistente |
| **Transporte HTTP** (DTO, controller, Swagger) | `application/dto/` + `infrastructure/http/controller/` — hoy vacíos |
| **Traducción a columnas Wingest** (`char(N)` con padding, tipos SQL) | mapper `Entity ↔ Domain` |
| **Resolución de IVA por régimen fiscal** (`R3`, `R4`… → exento) | El adaptador. El dominio recibe la exención **como dato** (`VatExemption`) |
| **Cálculo de importes desde cero** | El dominio **recibe** la foto ya liquidada y sólo la **contrasta** |
| **Búsqueda por Ejercicio + Número en Wingest** | El puerto `ErpSalesNoteGateway` y su adaptador |
| **Estado del documento y metadatos de sincronización** | Datom y Wingest (D-R15) |
| **Datos de facturación del cliente** (dirección de facturación, condición de pago, NIF) | El agregado `Customer` (D-R16) |

### 1.6 Convenciones de construcción (ADR-007)

Todos los VOs y las dos entidades exponen **dos caminos**:

| Camino | Comportamiento | Quién lo usa |
|---|---|---|
| **Constructor canónico público con cuerpo vacío** (*bypass*) | Sin validación ni normalización: devuelve los argumentos tal cual, incluidos `null` | Mapper `Entity → Domain` (hidratación desde Wingest) |
| **Factoría `create(...)`** | Valida todas las invariantes y lanza `InvalidSalesNoteException` / `InvalidSalesNoteValueException` | Mapper `DTO → Domain` (entrada desde Datom) |

**Por qué.** El puente es *stateless* (ADR-001 §2.2): no tiene esquema propio, y el único estado persistente que lee es el del ERP externo. Ese estado es **histórico**: una fila escrita hace años con una regla que hoy ya no se valida debe seguir siendo **legible**. Si el constructor canónico revalidase, la lectura de una fila legacy reventaría con un `500` en lugar de devolver un DTO con el dato crudo. El camino de **escritura** es estricto; el de **lectura** es relajado *por diseño*.

**Contrapartida** (§7.4): el bypass **no garantiza nada**. Hay invariantes que sólo se garantizan por la vía validada.

### 1.7 Excepciones de dominio

Ambas heredan de `com.digalco.erp.shared.domain.exception.DomainException` (`abstract class DomainException extends RuntimeException`):

| Excepción | Constructor | Semántica |
|---|---|---|
| `InvalidSalesNoteException` | `(String fieldName)` | Violación de **obligatoriedad**. Mensaje: `Invalid sales note: '<fieldName>' must not be null`. Expone `fieldName()`. |
| `InvalidSalesNoteValueException` | `(String fieldName, String value, String reason)` | Violación de **rango, formato o coherencia**. Mensaje: `Invalid sales note: '<fieldName>' value '<value>': <reason>`. Expone `fieldName()`, `value()`, `reason()`. |

El `fieldName` no es decorativo: es lo que permite al mapper y al caso de uso saber **qué** campo falló sin parsear el mensaje.

---

## 2. Anatomía de la entidad raíz (`SalesNote`)

### 2.1 Árbol de componentes

```
SalesNote  ── aggregate root (public final class, 15 campos, inmutable)
│
├── [IDENTIFICACIÓN]
│   ├── Exercise              exercise            (shared/fiscal)   int 2-4 díg.   OBLIGATORIO
│   ├── BillingSeries         series              (enum propio)    MAIN|RECTIFYING|REVERSE_CHARGE      OBLIG.
│   └── NoteNumber            number              (propio)         int > 0        OBLIGATORIO
│
├── [FECHAS]
│   └── DocumentDates         dates               (propio)
│       ├── Date               issueDate           (shared/temporal) opcional
│       ├── Date               deliveryDate        (shared/temporal) opcional
│       └── Date               orderDate           (shared/temporal) OBLIGATORIO
│
├── [REFERENCIAS EXTERNAS]
│   └── References            references          (propio)
│       ├── NoteReference      orderReference          (orden Datom)    opcional
│       ├── NoteReference      customerOrderReference  (orden cliente) opcional
│       └── NoteReference      webOrderReference       (pedido web)    opcional
│
├── [CLIENTE]
│   └── SalesCustomer         customer            (propio)
│       ├── Code               code                (shared/identity) int > 0
│       └── TradeName          tradeName           (shared/name)
│
├── [AGENTE COMERCIAL]
│   └── Optional<AgentName>    commercialAgent     (shared/name)     NORMALIZA, nunca falla
│
├── [CONDICIONES COMERCIALES]
│   ├── PaymentMethod          paymentMethod       (shared/payment)  opcional
│   │   ├── PaymentMethodName  paymentMethod
│   │   ├── PaymentDays        paymentDays
│   │   ├── PaymentIntervalDays intervalDays
│   │   └── NumberOfPayments   numberOfPayments
│   └── BillingType            billingType         (shared/payment)  enum opcional
│
├── [CONFIGURACIÓN FISCAL]
│   └── TaxConfiguration       taxConfiguration    (propio)          OBLIGATORIO
│       ├── VatRegime          vatRegime           (shared/tax)      [A-Z0-9]{2}
│       ├── VatExemption       vatExemption        (enum propio)     NONE | EXEMPT
│       ├── DocumentVatRates   documentVatRates    (propio)
│       │   └── Map<ProductVatType, VatRate>  rates   (copia inmutable)
│       └── Withholding         withholding         (propio)         OPCIONAL
│           ├── WithholdingRate rate                (shared/tax)
│           ├── Amount          base                (shared/money)
│           └── Amount          amount              (shared/money)
│
├── [LIQUIDACIÓN FISCAL]
│   └── DocumentTotals         totals              (propio)          OBLIGATORIO
│       ├── Amount              taxableBase
│       ├── Amount              taxAmount
│       ├── Amount              withholdingAmount   ← NUNCA null (cero implícito)
│       ├── Amount              total
│       └── List<VatBreakdownLine> breakdown        (0..*)  desglose por ProductVatType
│           └── VatBreakdownLine (1..1 por ítem)
│               ├── ProductVatType  vatType
│               ├── VatRate         percentage
│               ├── Amount          taxableBase
│               ├── Amount          taxAmount
│               └── Amount          totalAmount
│
├── [LOGÍSTICA]
│   └── ShippingDetails        shippingDetails     (propio)          OPCIONAL (null)
│       ├── TransportType       transportType       (shared/shipping) PAID | DUE      OBLIG. si presente
│       ├── Address             deliveryAddress     (shared/address)                OBLIG. si presente
│       ├── Carrier             carrier             (propio)          code + name
│       ├── PackageCount        packageCount        (propio)         int > 0
│       ├── Weight              weight              (propio)         kg, escala 3
│       ├── Tracking            tracking            (propio)         code + url
│       └── Amount              freightCost         (shared/money)    null = sin portes
│
├── [MONEDA]
│   └── DocumentCurrency       currency            (propio)          OBLIGATORIO
│       ├── Currency            currency            (shared/money)    EUR | GBP | USD
│       └── ExchangeRate        exchangeRate        (shared/money)    EUR ⇒ ONE siempre
│
├── [OBSERVACIONES]
│   └── DocumentObservations   observations        (propio)          OBLIGATORIO
│       ├── ObservationText     publicObservations
│       └── ObservationText     internalObservations
│
└── [LÍNEAS]  List<SalesNoteLine>  lines  (1..*)
    └── SalesNoteLine  ── entidad interna, sin identidad propia
        ├── LineHierarchy      hierarchy   (lineNumber, role, parentLineNumber, isMainComponent)
        ├── ProductSku         sku        (shared/identity)
        ├── LineDescription    description
        ├── Weight             weight
        ├── Optional<IntrastatCode> intrastatCode
        ├── Quantity           quantity    (escala 3, admite negativos)
        ├── WarrantyCoverage   warranty
        ├── LineCommercialPricing pricing  (unitCost, unitPrice, discount, lineTotal)
        ├── LineTaxInfo        taxInfo    (vatType, vatRate)
        ├── List<SerialNumber>    serialNumbers   (0..*)
        └── List<LineBatchAllocation> batches    (0..*)
```

### 2.2 Campo a campo: obligatoriedad y regla

| Campo | Tipo | En `create(...)` | Regla |
|---|---|---|---|
| `exercise` | `Exercise` | **obligatorio** | 2 o 4 dígitos (persistido con 2) |
| `series` | `BillingSeries` | **obligatorio** | token `MAIN`/`RECTIFYING`/`REVERSE_CHARGE` |
| `number` | `NoteNumber` | **obligatorio** | > 0 |
| `dates` | `DocumentDates` | **obligatorio** | `orderDate` no nulo |
| `references` | `References` | **obligatorio** | sin validación propia; las 3 referencias opcionales |
| `observations` | `DocumentObservations` | **obligatorio** | ambas opcionales |
| `customer` | `SalesCustomer` | **obligatorio** | `code` + `tradeName` no nulos |
| `taxConfiguration` | `TaxConfiguration` | **obligatorio** | régimen, exención y tabla no nulos |
| `currency` | `DocumentCurrency` | **obligatorio** | `null` → EUR |
| `totals` | `DocumentTotals` | **obligatorio** | 4 importes no nulos |
| `commercialAgent` | `Optional<AgentName>` | opcional (nullable) | **normaliza, no rechaza** (§2.6) |
| `paymentMethod` | `PaymentMethod` | opcional (nullable) | `paymentMethod` interno obligatorio |
| `billingType` | `BillingType` | opcional (nullable) | `DAILY|WEEKLY|MONTHLY|DEPOSIT30` |
| `shippingDetails` | `ShippingDetails` | opcional (nullable) | tipo y dirección obligatorios si presente |
| `lines` | `List<SalesNoteLine>` | opcional (null → `List.of()`) | `List.copyOf` inmutable |

### 2.3 Identificación

**No existe un VO `DocumentIdentifier`.** La identificación compone tres VOs independientes:

| Pieza | Tipo | Regla | Validada por |
|---|---|---|---|
| `Exercise` | `shared/.../fiscal/Exercise` | `int` con 2 o 4 dígitos (la forma de 2 dígitos la normaliza la infraestructura) | `Exercise.create` (`InvalidExerciseException`) |
| `BillingSeries` | enum propio `note` | token `MAIN`/`RECTIFYING`/`REVERSE_CHARGE` | `SalesNoteDtoMapper.enumValue` |
| `NoteNumber` | `note` | `int` > 0 | `NoteNumber.create` |

`BillingSeries` sigue el patrón de `ProductVatType` tras ADR-042: el token de wire es el nombre de la constante y el enum no lleva ningún código físico.

```java
public enum BillingSeries {
    MAIN,
    RECTIFYING,
    REVERSE_CHARGE
}
```

El entero físico de la columna `SERFAC` (`1`, `2`, `3`) lo traduce `BillingSeriesColumnTranslator` (`sales/.../infrastructure/erp/wingest/mapper/billing/`), que es su único propietario. Un token desconocido lanza `InvalidSalesNoteValueException("series", "<token>", "unknown value")`.

### 2.4 Fechas — `DocumentDates`

`record DocumentDates(Date issueDate, Date deliveryDate, Date orderDate)`

| Miembro | Significado | Regla |
|---|---|---|
| `issueDate` | Fecha de emisión | Opcional |
| `deliveryDate` | Fecha de entrega / salida | Opcional |
| `orderDate` | Fecha de devengo / operación (pedido) | **Obligatoria** — `InvalidSalesNoteException("dates.orderDate")` |

`DocumentDates.create(...)` **no** valida `issueDate`/`deliveryDate`. **No hay reglas de orden entre fechas**: nada impide que `issueDate` sea anterior a `orderDate`. Es un follow-up abierto (`odd/tasks/sales-note-group-header-vos.md`, follow-up 1) porque no hay evidencia de negocio para afirmarlo.

El tipo `Date` es el VO de `shared/.../temporal/`: envuelve un `LocalDate` y formatea en `dd-MM-yyyy`. El dominio **nunca** usa tipos JDK de fecha en crudo.

### 2.5 Cliente — `SalesCustomer`

`record SalesCustomer(Code code, TradeName tradeName)`

`SalesCustomer.create(...)` exige ambos componentes no nulos (`InvalidSalesNoteException` con `customer.code` / `customer.tradeName`).

**Decoupling cross-module.** El cliente del albarán es un **VO propio**, deliberadamente desacoplado del agregado `Customer` de `customer/`: el albarán sólo necesita un código y un nombre comercial, no el expediente completo. El módulo `sales` **no** depende de `erp-bridge-customer` (sólo de `erp-bridge-shared`), así que `CustomerIdentification` **no es importable**: la referencia cross-module es el VO compartido `Code`.

> **Consecuencia de D-R16**: el albarán **no** consulta nombre comercial, razón social, NIF/CIF, condición de pago ni dirección de facturación en tiempo de agregación. Esa información llega del lado Datom (o de una proyección en `shared/application/projection/`, si algún día se necesita). La **dirección de facturación** vive en `customer/Customer.billingAddress()` y **no** acompaña al albarán.

### 2.6 Agente comercial

Campo: `private final Optional<AgentName> commercialAgent;`

| Superficie | Tipo | Nota |
|---|---|---|
| Constructor canónico (bypass) | `Optional<AgentName>` | Acepta `null` → `Optional.empty()` |
| Factoría `create(...)` | `AgentName` (nullable) | `null` = sin agente |
| Accessor | `Optional<AgentName>` | Nunca devuelve `null` |

`create(...)` **normaliza, no rechaza**: `null` → `empty()`; instancia con `value()` nulo o en blanco → `empty()`; instancia con valor → `of(agent)`. Ninguna de las tres ramas lanza: **el agente comercial nunca es obligatorio** y un dato legacy vacío no debe tumbar el agregado. `commercialAgent` **no** forma parte de `equals`/`hashCode`.

### 2.7 Condiciones comerciales y facturación

`PaymentMethod` (`shared/.../payment/PaymentMethod`):

`record PaymentMethod(PaymentMethodName paymentMethod, PaymentDays paymentDays, PaymentIntervalDays intervalDays, NumberOfPayments numberOfPayments)`

`PaymentMethod.create(...)` exige `paymentMethod` no nulo (`InvalidPaymentMethodException`); los otros tres componentes son opcionales. `PaymentMethodName` devuelve `null` ante `null` y lanza `InvalidNameException("paymentMethod")` ante blanco.

> **Sobre `PaymentMethodId`**: no existe. La "forma de pago" es un **nombre** (`PaymentMethodName`), no un identificador codificado. Si el ERP exige una clave numérica de forma de pago, es una **propuesta de mapeo** (§6.5), no un VO de dominio.

`BillingType` (`shared/.../payment/BillingType`): enum `DAILY`, `WEEKLY`, `MONTHLY`, `DEPOSIT30` — periodicidad de facturación. Ambos son **opcionales** en `SalesNote.create(...)`.

### 2.8 Moneda y tipo de cambio — `DocumentCurrency`

`record DocumentCurrency(Currency currency, ExchangeRate exchangeRate)`

| Miembro | Comportamiento |
|---|---|
| `DocumentCurrency.euro()` | `Currency.EUR` + `ExchangeRate.ONE` |
| `DocumentCurrency.create(Currency, BigDecimal)` | Divisa `null` → `EUR`; tipo de cambio vía `ExchangeRate.forCurrency(currency, rate)` |
| `matches(Amount)` | `true` si el importe es de la misma divisa; un importe `null` se considera **ausente**, no discrepante |

`ExchangeRate.forCurrency` aplica la regla de que **el euro es la moneda de referencia**: para `EUR` devuelve siempre `ExchangeRate.ONE` (exactamente `BigDecimal.ONE`), ignorando el `rate` informado; para `GBP`/`USD` exige un `rate` válido (> 0). `ExchangeRate.create` normaliza con `stripTrailingZeros()`, de modo que `1.00`, `1.0` y `ExchangeRate.ONE` son **la misma** tasa.

El tipo de cambio es un **dato de cabecera**, no una conversión aplicada a los importes: todos los importes del documento están ya en la divisa de la cabecera.

### 2.9 Logística — `ShippingDetails`

`record ShippingDetails(TransportType transportType, Address deliveryAddress, Carrier carrier, PackageCount packageCount, Weight weight, Tracking tracking, Amount freightCost)`

| Componente | Obligatorio | Regla |
|---|---|---|
| `transportType` (`TransportType`: `PAID` / `DUE`) | Sí | — |
| `deliveryAddress` (`Address`) | Sí | Dirección de la **expedición física** |
| `carrier` (`Carrier`) | No | `code` + `name` no nulos |
| `packageCount` (`PackageCount`) | No | `int` > 0 |
| `weight` (`Weight`) | No | ≥ 0, escala 3 |
| `tracking` (`Tracking`) | No | `code` no vacío; `url` no vacío cuando presente |
| `freightCost` (`Amount`) | No | `null` = sin coste de portes manual |

`ShippingDetails.create(...)` lanza `InvalidSalesNoteException` con `shippingDetails.transportType` / `shippingDetails.deliveryAddress`.

`ShippingDetails.freightVatType()` devuelve **siempre** `ProductVatType.STANDARD`: es una decisión de modelo — el porte se liquida al tipo general. Esa constante es la que usa el agregado para tolerar la diferencia de portes en A12.

`ShippingDetails` **no conoce la divisa del documento** (no recibe un `DocumentCurrency`), por lo que la coherencia de su `freightCost` con la moneda de la cabecera la verifica `SalesNote.requireDocumentCurrency(...)`, no el VO.

> **D-R16 en la práctica**: `deliveryAddress` es la **única** dirección del agregado, y es la de la expedición. No existe `billingAddress` ni ninguna referencia a una: el documento se entrega donde se embarca, y la facturación se resuelve en el agregado `Customer`.

### 2.10 Observaciones — `DocumentObservations`

`record DocumentObservations(ObservationText publicObservations, ObservationText internalObservations)`

- `publicObservations` — visible para el cliente / imprimible.
- `internalObservations` — uso operativo interno.

Ambas opcionales; `DocumentObservations.empty()` devuelve la constante con ambos `null`. `ObservationText` rechaza `null` y blanco.

### 2.11 Configuración fiscal — `TaxConfiguration`

```java
public record TaxConfiguration(VatRegime vatRegime,
                               VatExemption vatExemption,
                               DocumentVatRates documentVatRates,
                               Withholding withholding)
```

`TaxConfiguration.create(...)` exige `vatRegime`, `vatExemption` y `documentVatRates` no nulos; `withholding` es **opcional** (`null` = sin retención).

`rateFor(ProductVatType)` resuelve el tipo impositivo aplicable, en este orden:

1. Documento **exento** → tipo 0 % siempre.
2. Sin tabla de tipos → tipo 0 %.
3. Tipo no encontrado en la tabla → tipo 0 %.

`VatExemption` es un enum con `NONE` y `EXEMPT`. El **mapeo** régimen → exención (la tabla `R3`, `R4`, `R5`, `R6`, `R8`, `R9`, `S2`, `S7`, `S8`, `S9`, `SB`, `SC`, `SD`, `V2` → `E` que hoy vive en `shared/infrastructure/erp/wingest/tax/VatRegimeColumnTranslator`, ADR-043) es responsabilidad de **infraestructura**: el dominio recibe la exención como dato.

`Withholding` (`record Withholding(WithholdingRate rate, Amount base, Amount amount)`): `rate` obligatorio (`InvalidSalesNoteException("withholding.rate")`); **`base` y `amount` son opcionales por diseño** y su consistencia mutua (`amount == base × rate`) **no** es una regla de dominio — el importe redondeado que almacena el ERP puede no coincidir con el cálculo exacto (follow-up 1 de `odd/tasks/sales-note-header-draft.md`).

`DocumentVatRates` envuelve un `Map<ProductVatType, VatRate>`: `create(...)` exige el mapa no nulo y ninguna clave ni valor nulo, y devuelve una copia **inmutable** (`Collections.unmodifiableMap` sobre `LinkedHashMap`, preservando orden de inserción). `findRate(ProductVatType)` devuelve `Optional<VatRate>` y trata tipo o mapa `null` como "sin tipo".

`VatRate` (`record VatRate(BigDecimal value)`): 0..100, escala ≤ 2, `setScale(2, HALF_UP)`, con `VatRate.zero()`.

---

## 3. Identidad, estados y ciclo de vida

### 3.1 Identidad natural

```
(Exercise exercise, NoteNumber number)
```

equivalente al "Year + Number" de RF-7 y, a la vez, la clave real del ERP externo `(CAN, EJEALB, NUMALB)`: canal fijo, ejercicio y número. La serie de facturación (`SERFAC`) es un atributo ordinario de la fila, nunca parte de su identidad. En consecuencia, un albarán rectificativo que comparte ejercicio y número con otro existente es **el mismo documento** y lo sustituye, tal y como ya ocurría en la capa de persistencia, cuya clave tampoco incluye la serie.

`equals` y `hashCode` se apoyan **exclusivamente** en esa pareja:

```java
@Override
public boolean equals(Object o) {
    return o instanceof SalesNote other
            && Objects.equals(exercise, other.exercise)
            && Objects.equals(number, other.number);
}

@Override
public int hashCode() {
    return Objects.hash(exercise, number);
}
```

El resto —cliente, totales, líneas, agente comercial— es **estado**, no identidad. Dos albaranes con la misma clave de negocio son el mismo albarán aunque su contenido difiera: ése es precisamente el caso que la sincronización debe resolver (¿actualizar o crear?).

`toString()` es **null-safe** en todos los campos (el bypass con sub-VOs `null` no revienta): `SalesNote{exercise=…, series=…, number=…, customerCode=…, orderDate=…, currency=…, lines=N}`.

### 3.2 Estados del documento — no modelados en el dominio (D-R15)

> **Decisión cerrada (D-R15).** El ciclo de vida y la sincronización residen en **Datom** y **Wingest**. No se introducen VOs de estado ni metadatos de sincronización en `SalesNote`. Verificado: no existe ningún campo ni enum de estado en `SalesNote`, ni `SalesNoteStatus`, ni `DocumentStatus`, ni `SyncStatus` en ningún `.java` del repo.

**Por qué el estado no es dominio de este agregado:**

| Estado | Dueño real | Dónde vive |
|---|---|---|
| Facturado / no facturado | **Wingest** | Columna del ERP externo; se **consulta**, no se guarda en el dominio |
| Sincronizado / error de sincronización | **Datom** | Estado local de Datom; el puente lo **transporta**, no lo origina |
| Borrador / emitido / anulado | **Datom** | Ciclo de vida del documento en el ERP operativo |

El puente es **stateless** (ADR-001 §2.2). Si `SalesNote` modelara su propio estado, tendría que mantener una **réplica** de un estado que el ERP externo posee, con dos fuentes de verdad y una degradación silenciosa cuando difieran. El patrón correcto es el inverso: **el caso de uso consulta el estado remoto y decide** (crear / actualizar / rechazar), y el agregado sólo expone el **snapshot inmutable** del contenido.

**Lo que sí gobierna el dominio** es `BillingSeries`, que es el **tipo de documento**, no su ciclo de vida:

| `BillingSeries` | `SERFAC` | Semántica de negocio |
|---|---|---|
| `MAIN` | 1 | Albarán normal |
| `RECTIFYING` | 2 | Albarán rectificativo (devolución / abono) — **documento nuevo e íntegro** |
| `REVERSE_CHARGE` | 3 | Factura con inversión del sujeto pasivo |

> **Consecuencia operativa**: el abono **no** son líneas negativas del mismo albarán, sino un **albarán nuevo** en serie `RECTIFYING`, con su propio número, sus propias líneas y sus propios totales. Motivo: `Amount` es no negativo por invariante (§4.3).

### 3.3 Ciclo de vida — diagrama de estados real

```
                    ┌──────────────────────────────────────────────┐
                    │                                              │
                    ▼                                              │
        ┌───────────────────────┐                                 │
        │  EN CONSTRUCCIÓN       │  (transitorio, no observable)     │
        │  create(...)           │                                 │
        │  A1..A12 + cabecera    │                                 │
        └───────────┬───────────┘                                 │
                    │                                             │
                    ▼                                             │
        ┌───────────────────────┐                                 │
        │  SINCRONIZABLE         │  ← estado real del agregado     │
        │  (snapshot inmutable)  │                                 │
        └───────────┬───────────┘                                 │
                    │                                             │
        ┌───────────┴───────────┬─────────────────┐              │
        ▼                       ▼                 ▼              │
  ┌──────────┐        ┌──────────────┐   ┌──────────────┐        │
  │ ENVIADO  │───────▶│ PERSISTIDO   │   │ RECHAZADO    │        │
  │  a ERP   │        │  en Wingest  │   │ (invariante  │        │
  └──────────┘        └──────┬───────┘   │  violada)    │        │
                              │           └──────────────┘        │
                              ▼                                   │
                   ┌────────────────────┐                       │
                   │  POST-GUARDO        │───────────────────────┘
                   │  matches(totals)    │
                   │  + relectura        │
                   └─────────┬──────────┘
                             │  ≠  →  DESCUADRE (incidencia, no estado)
                             ▼
                   ┌────────────────────┐
                   │  CONFIRMADO        │
                   │  (fuera del        │
                   │   agregado)        │
                   └────────────────────┘
```

**Transiciones y quién las ejecuta:**

| Transición | Disparador | Actor | ¿Toca el agregado? |
|---|---|---|---|
| construction | `SalesNote.create(...)` | mapper `DTO → Domain` | **Sí** — valida A1–A12 |
| `→` sincronizable | éxito de `create` | aplicación | No |
| `→` enviado | `ErpSalesNoteGateway` (a definir) | aplicación | No |
| `→` persistido | escritura en Wingest | infraestructura | No |
| `→` post-guardado | relectura + `DocumentTotals.matches(...)` | infraestructura | No |
| `→` rechazado | `InvalidSalesNote*Exception` | **mapper** (captura y traduce) | **Sí** — en la construcción |

**Regla estructural**: el agregado es **inmutable** (`public final class`, todos los campos `final`). No hay setters, no hay métodos `emit()`, `markAsSynced()` ni `void()`. Cualquier cambio de estado del documento en el ERP externo produce **otro `SalesNote`**, construido de nuevo.

**Por qué es la decisión correcta** (y no una carencia): un albarán sincronizado que cambia en Wingest es **otro documento**, no el mismo documento mutado. El patrón "crear o actualizar" de RF-7 se resuelve por la **clave natural**, no por mutación. Esto además encaja con ADR-012 (UPSERT por clave natural): el `save()` del repositorio decide insertar o actualizar por `(ejercicio, número)`.

---

## 4. Consolidación económica y cuadre fiscal (`DocumentTotals`)

### 4.1 Principio: el dominio **custodia**, no calcula

`record DocumentTotals(Amount taxableBase, Amount taxAmount, Amount withholdingAmount, Amount total, List<VatBreakdownLine> breakdown)`

El dominio **no calcula** importes: los **recibe ya liquidados** de Datom. Actúa como:

1. **Custodio de la integridad aritmética** — valida que la foto sea internamente coherente.
2. **Patrón de contraste inmutable** — `matches(other)` verifica, tras guardar en Wingest, que lo releído coincide **exactamente** con lo recibido.

> **Sobre "cuotas de IVA calculadas a nivel cabecera para prevenir descuadres de redondeo".** Verificado en código: el dominio **no calcula ninguna cuota**. El desglose (`VatBreakdownLine`) **recibe** `percentage` (su `VatRate`) y sus tres importes ya liquidados. El agrupamiento por tipo impositivo que *previene* el descuadre de redondeo es el que hace el **producto**: la **base** se agrega por `ProductVatType` desde las líneas (A12), y la **cuota** se agrega desde el desglose. Esa separación es exactamente la que garantiza que el redondeo de la cuota se aplique **una vez por tipo impositivo a nivel documento**, no por línea. Pero la *ejecución* del redondeo ocurre aguas arriba (Datom), no aquí.

### 4.2 Las cuatro igualdades de `DocumentTotals.create(...)`

`create(...)` valida, en este orden:

| # | Regla | Error |
|---|---|---|
| 1 | **Misma divisa en todos los importes**: `taxAmount`, `withholdingAmount`, `total` y los tres importes de cada línea de desglose usan la divisa de `taxableBase` | `InvalidSalesNoteValueException(<campo>, <divisa>, "must use the currency '<X>' of the document totals")` (en desglose: `… of the breakdown line`) |
| 2 | **Ningún importe negativo**: `taxableBase`, `taxAmount`, `withholdingAmount` y `total` con `signum() >= 0` | `InvalidSalesNoteValueException(<campo>, <valor>, "negative")` |
| 3 | **`taxableBase` = Σ bases del desglose** | `"does not match the sum of the breakdown taxable bases '<suma>'"` |
| 4 | **`taxAmount` = Σ cuotas del desglose** | `"does not match the sum of the breakdown tax amounts '<suma>'"` |

Y la **ecuación contable**:

```
total = taxableBase + taxAmount − withholdingAmount
```

con mensaje `"must equal taxableBase + taxAmount - withholdingAmount = <esperado>"`.

**Cero implícito.** `withholdingAmount` es **obligatorio** y puede ser un importe cero en la misma divisa. Una retención ausente se expresa como cero, nunca como `null`. `breakdown == null` → normalizado a `List.of()` (sin error).

### 4.3 `VatBreakdownLine`

`record VatBreakdownLine(ProductVatType vatType, VatRate percentage, Amount taxableBase, Amount taxAmount, Amount totalAmount)`

| Regla | Error |
|---|---|
| Los cinco componentes no nulos | `"must not be null"` |
| Misma divisa en `taxAmount` y `totalAmount` que en `taxableBase` | `"must use the currency '<X>' of the breakdown line"` |
| Ninguno de los tres importes negativo | `"negative"` |
| `totalAmount = taxableBase + taxAmount` | `"must equal taxableBase + taxAmount = <esperado>"` |
| **Prohibida una línea totalmente vacía** (base 0 **y** cuota 0) | `"a breakdown line with no taxable base and no tax amount is not allowed"` |

La última regla significa que sólo se desglosan tipos **con valor liquidado**: un tipo de IVA que no aparece en el documento simplemente **no tiene línea de desglose**.

### 4.4 Reglas matemáticas de la consolidación — algoritmo

```
ENTRADA:
  líneas[]          : List<SalesNoteLine>   (importe = lineTotal, grupo = vatType)
  breakdown[]       : List<VatBreakdownLine> (base, cuota por ProductVatType)
  documento.currency: Currency

PASO 1 — Base por categoría (Agrupación por línea)
  para cada línea L en líneas:
      si L.lineTotal == null: continuar              // bypass puede dejar delegadores nulos
      lineSums[L.vatType] += L.lineTotal.value()

PASO 2 — Base declarada por el desglose
  para cada línea B en breakdown:
      baseSums[B.vatType] += B.taxableBase.value()

PASO 3 — Simetría de claves
  para cada categoría C en lineSums no presente en baseSums:
      baseSums[C] = 0.00                               // así una categoría sin desglose se detecta

PASO 4 — Contraste clave a clave (A12)
  para cada (C, base) en baseSums:
      suma = lineSums[C] ó 0.00
      si base == suma: continuar                       // EXACTO
      si NO esDiferenciaDePortes(base - suma):         // tolerancia acotada
          lanzar InvalidSalesNoteValueException(
              "lines", base, "does not match the sum of the line totals '" + suma + "'")

PASO 5 — Tolerancia acotada de portes
  esDiferenciaDePortes(diferencia, shipping, categoría):
      si shipping == null:                    false
      si shipping.freightCost == null:        false
      si shipping.freightVatType() != categoría: false   // freightVatType() == STANDARD siempre
      return |diferencia| == shipping.freightCost.value()

SALIDA:
  Σ lineTotal por categoría  ==  base del desglose por categoría
  (con la única excepción acotada del coste de portes, en categoría STANDARD)
```

**Exacto, no aproximado.** La comparación usa `BigDecimal.compareTo`, **no** `equals`: `10.0` y `10.00` son el mismo importe a efectos de la aritmética del dominio (aunque `BigDecimal.equals` los consideraría distintos).

**La diferencia NO se tolera por redondeo.** Si hay un céntimo de descuadre que no sea el coste de portes, A12 **rechaza** el documento. La tolerancia es **exactamente una magnitud y una categoría**, no un umbral.

**Signo.** `Amount` es no negativo → `DocumentTotals.create` rechaza bases, cuotas y total negativos. La consecuencia es que `LineCommercialPricing.create` rechaza un bruto negativo, lo que **impide valorar una línea con cantidad negativa**: el abono se modela a nivel de documento, no de línea (§3.2).

### 4.5 Desacoplamiento base ↔ cuota

Este es el punto de diseño más importante del modelo fiscal:

- La **base imponible** de una línea es su `lineTotal`. La línea **clasifica**: aporta su importe al grupo de su `vatType`.
- La **cuota de IVA** de la cabecera se calcula en el **desglose**, donde cada `VatBreakdownLine` lleva su propio `VatRate percentage` y sus importes ya liquidados.

**El desglose agrupa; la línea clasifica.** La línea **no** calcula su cuota de IVA; el desglose **no** conoce el detalle de las líneas. El punto donde se rejoiningan es A12, que contrasta la suma de `lineTotal` agrupada por `vatType` contra la base del desglose.

> **Consecuencia**: un `VatRate` del 21 % en una línea **no** obliga a que su cuota sea el 21 % de su base. El dominio no lo verifica (decisión consciente: el 21 % puede liquidar cualquier importe cuando hay prorrata, redondeo o base común).

### 4.6 `DocumentTotals.matches(other)` — contraste post-guardado

Compara la foto fija enviada por Datom con la releída de Wingest:

- Los cuatro importes de cabecera por **divisa** (`Objects.equals`) y por **valor** (`compareTo`).
- El desglose **posicionalmente**: mismo número de líneas y, para cada índice, mismo `vatType`, mismo `percentage` (por `compareTo`) y los tres importes por divisa + `compareTo`.

> **Limitación conocida (R10)**: la comparación es **posicional**. Dos totales con las mismas líneas de desglose en **otro orden** se reportan como distintos. Sin un contrato de orden fijado para el desglose, una relectura de Wingest podría producir un falso descuadre.

`usesCurrency(Currency)` devuelve `true` sólo si **todos** los importes de cabecera y del desglose usan esa divisa.

### 4.7 `ProductVatType` — categorías de IVA

Enum compartido (`shared/.../tax/ProductVatType`):

| Constante | Token de wire | `TIPIVAART` |
|---|---|---|
| `STANDARD` | `STANDARD` | `N` |
| `REDUCED` | `REDUCED` | `R` |
| `SUPER_REDUCED` | `SUPER_REDUCED` | `S` |
| `SPECIAL` | `SPECIAL` | `L` |
| `SUPER_REDUCED_SPECIAL` | `SUPER_REDUCED_SPECIAL` | `T` |

Expone `parse(String)` (estricta, lanza `InvalidProductVatTypeException`; resuelve sin distinguir mayúsculas) y `findByValue(String)` (tolerante, `Optional.empty()` para un token desconocido). Desde ADR-042 el enum no lleva ningún código físico: la columna `TIPIVAART` la traduce `ProductVatTypeColumnTranslator` (`shared/.../infrastructure/erp/wingest/tax/`).

---

## 5. Relación con las líneas e invariantes del agregado

### 5.1 La colección de líneas

```java
private final List<SalesNoteLine> lines;   // assigned en ambos constructores
```

**Immutabilidad.** Ambas vías de construcción aplican `List.copyOf`:

```java
this.lines = lines == null ? List.of() : List.copyOf(lines);
```

Consecuencias:
- `lines()` **nunca** devuelve `null`.
- La lista es **estructuralmente inmutable**: `add`/`remove` lanzan `UnsupportedOperationException`.
- Los **elementos** son inmutables por construcción (`SalesNoteLine` es `final class` con todos los campos `final`), así que la inmutabilidad es **profunda**.
- El bypass (`new SalesNote(...)`) **no** valida la jerarquía: una lista con `lineNumber` duplicados o padres huérfanos pasa el bypass sin quejarse (§7.4).

> La colección es **ordenada por contrato de escritura, no por el dominio**. El orden de la lista en memoria no es significativo; lo significativo es el `LineNumber` de cada línea. El requisito de orden ascendente es una **regla de persistencia** (§6.6), no una invariante de agregación.

### 5.2 Invariantes de agregación sobre las líneas — A1..A12

Las doce invariantes de jerarquía, divisa y cuadre se validan **todas** en `SalesNote.create(...)`, en `sales/.../domain/entities/SalesNote.java`. Todas lanzan `InvalidSalesNoteValueException`.

| # | Enunciado | Dónde se valida | `fieldName` | Mensaje (`reason`) |
|---|---|---|---|---|
| **A1** | No hay dos líneas con el mismo `lineNumber`. | `requireLineHierarchy` | `lines` | `"duplicated line number"` |
| **A2** | Si una línea tiene `parentLineNumber`, el padre **existe** en la lista (no hay huérfanas). | `requireLineParents` | `lines` | `"orphan line: the parent line does not exist"` |
| **A3** | El `lineNumber` del padre es **estrictamente menor** que el de la hija. | `requireLineParents` | `lines` | `"the parent line number must be lower than the line number"` |
| **A4** | El padre de un `PACK_COMPONENT` tiene rol `PACK_HEADER`. | `requireLineParents` | `lines` | `"the parent of a pack component must be a pack header"` |
| **A5** | El padre de un `WORKSHOP_EXTENSION` o `WARRANTY_EXTENSION` tiene rol `STANDALONE` o `PACK_COMPONENT`. | `requireLineParents` | `lines` | `"the parent of an extension must be a standalone line or a pack component"` |
| **A6** | Una línea `PACK_HEADER` **no** tiene padre (no hay packs anidados). | `requireLineParents` | `lines` | `"a pack header must not have a parent line number"` |
| **A7** | Cada `PACK_HEADER` tiene **al menos un** `PACK_COMPONENT`. | `requirePacks` | `lines` | `"a pack header requires at least one pack component"` |
| **A8** | Cada `PACK_HEADER` tiene **exactamente un** componente con `isMainComponent == true`. | `requirePacks` | `lines` | `"a pack header requires exactly one main component"` |
| **A9** | Ese componente principal es el **primero** del pack por número de línea. | `requirePacks` | `lines` | `"the main component of a pack must be the first line of the pack"` |
| **A10** | Todas las líneas usan la **divisa de la cabecera**. | `requireLineCurrencies` | `lines` | `"must use the document currency '<X>'"` |
| **A11** | Una línea `PACK_HEADER` tiene `lineTotal` **cero**. | `requirePackHeaderTotals` | `lines` | `"a pack header must have a zero line total"` |
| **A12** | La Σ de `lineTotal` agrupada por `vatType` cuadra con la base del desglose de `DocumentTotals`, tolerando exactamente el coste de portes en el tipo de IVA del porte. | `requireTotalsCoherence` + `isFreightDifference` | `lines` | `"does not match the sum of the line totals '<suma>'"` |

### 5.3 Justificación de cada invariante

**A1 — unicidad de `LineNumber`.** El `LineNumber` es la **clave jerárquica estable** de la línea. Si se duplicara, un `parentLineNumber` sería ambiguo: el mismo puntero resolvería a dos líneas distintas. Se construye un `Map<LineNumber, SalesNoteLine>` que sirve de índice para A2–A5.

**A2 — sin huérfanos.** Un `parentLineNumber` que no apunta a ninguna línea del documento es un puntero roto: la extensión o el componente **no pertenece a nada**, y su valor no se agregaría a ningún pack. La única excepción es `parentLineNumber == null` (línea raíz), que es válida.

**A3 — precedencia numérica.** El padre debe tener número **estrictamente menor** que la hija. Esto garantiza dos cosas de un golpe:

- **Orden topológico natural**: al recorrer las líneas en orden ascendente de `LineNumber`, el padre **siempre** se ha visto antes que el hijo.
- **Imposibilidad estructural de ciclos**: una cadena de padres estrictamente decreciente **no puede cerrarse sobre sí misma**. Por eso **no hace falta detección de ciclos aparte**. La comprobación es `parentLineNumber.value() >= line.lineNumber().value()` → error.

**A4 / A5 — tipado del padre por rol.** Un componente de pack cuelga **de la cabecera del pack** (no de una línea suelta, no de otra extensión). Una extensión (taller o garantía) cuelga **de una línea de producto**: standalone o componente de pack. No de una cabecera de pack (eso sería una extensión de pack, que no es un concepto del modelo).

**A6 / A7 — complementarias.** A6 impide los packs **anidados** (un `PACK_HEADER` con padre); A7 impide los packs **vacíos** (un `PACK_HEADER` sin componentes). Juntas garantizan que la jerarquía de packs tiene **exactamente un nivel**.

**A8 — exactamente un componente principal.** El componente principal es el que porta el valor comercial del pack. Cero componentes principales ⇒ pack sin valor; dos o más ⇒ valor duplicado y la regla "el primero manda" es ambigua.

**A9 — el principal es el primero.** "El primero del pack" se calcula con el **mínimo** de `lineNumber` entre los componentes:

```java
LineNumber firstComponent = components.stream()
        .map(SalesNoteLine::lineNumber)
        .min(LineNumber::compareTo)
        .orElseThrow();
```

Como la jerarquía de packs es plana (A6+A7), "el primero" es la **única definición determinista**. Y es lo que hace posible persistir el pack en tablas planas sin columna de metadatos: `isMainComponent` es **derivable** (§6.3).

**A10 — coherencia de divisa.** Regla transversal: la divisa de la cabecera es la de *todos* los importes, incluidos los de las líneas. Se compara con `DocumentCurrency.matches(Amount)`, que trata un importe `null` como **ausente**, no discrepante (bypass tolerante).

**A11 — el pack header no valoriza.** Un `PACK_HEADER` es un **contenedor**: su `lineTotal` es cero y no suma a la base imponible. Evita la dobleización del importe del pack (cabecera + componentes).

**A12 — cuadre líneas ↔ desglose.** Detallado en §4.4.

### 5.4 Invariantes de línea (`SalesNoteLine.create(...)`)

Las siguientes se validan en la **línea**, no en el agregado. Se listan por completitud; el detalle de cada campo **no** se reescribe aquí (está cerrado en `sales-note-domain-design.md` §4 y en `sales-note-lines.svg`).

| Regla | Mensaje |
|---|---|
| `hierarchy`, `sku`, `description`, `weight`, `quantity`, `warranty`, `pricing`, `taxInfo` no nulos | `InvalidSalesNoteException("line.<campo>")` |
| Exclusión mutua series/lotes | `"a line cannot carry serial numbers and batch allocations at the same time"` |
| Restricción de rol trazable | `"a <ROLE> line must not carry serial numbers"` / `"… batch allocations"` |
| Series sin duplicados | `"must not contain duplicates"` |
| Un serial por unidad | `"must contain exactly one serial number per unit of the line quantity"` |
| Cantidad entera para serializar | `"must be a whole number to assign serial numbers"` |
| Lotes sin duplicados | `"must not contain duplicate batch allocations"` |
| Suma de lotes == cantidad | `"must sum exactly to the line quantity"` |

### 5.5 El árbol de jerarquía, en una imagen

```
  SalesNote  (cabecera)
  │
  ├── L1  PACK_HEADER                    ← contenedor: lineTotal == 0, sin padre
  │   ├── L2  PACK_COMPONENT  main=true  ← el valor del pack (el primero por número)
  │   └── L3  PACK_COMPONENT  main=false
  │
  ├── L4  STANDALONE                     ← producto suelto
  │   └── L5  WORKSHOP_EXTENSION          ← cuelga de standalone o componente
  │
  └── L6  PACK_COMPONENT  main=true      ← componente de un pack
      └── L7  WARRANTY_EXTENSION          ← cuelga de standalone o componente
```

Reglas del grafo:
- `PACK_HEADER` → padre obligatorio: **prohibido** (A6).
- `PACK_COMPONENT` → padre **debe** ser `PACK_HEADER` (A4).
- `WORKSHOP_EXTENSION` / `WARRANTY_EXTENSION` → padre **debe** ser `STANDALONE` o `PACK_COMPONENT` (A5).
- `STANDALONE` → padre **prohibido**.
- En todo caso: padre con número **menor** (A3), padre **existente** (A2), números **únicos** (A1).
- Máximo **dos niveles** de jerarquía (cabecera de pack + componentes; producto + extensión).

---

## 6. Persistencia y mapeo bidireccional (Datom ↔ Wingest)

> ## Estado: **propuesta — no implementado**
>
> `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/` contiene **únicamente** directorios vacíos con `.gitkeep`: `config/`, `erp/wingest/adapter/`, `erp/wingest/entity/`, `erp/wingest/mapper/`, `erp/wingest/repository/`, `http/controller/`. El puerto es una **interfaz vacía**:
>
> ```java
> package com.digalco.erp.sales.note.application.ports;
>
> public interface ErpSalesNoteGateway {
> }
> ```
>
> No hay entidad JPA, ni mapper, ni adaptador, ni DTO, ni controller, ni tests de integración para RF-7. **Ningún nombre de columna de esta sección debe considerarse un hecho verificado**.

### 6.1 Topología: cabecera + N líneas planas

El ERP externo guarda el albarán como **una cabecera y N líneas** en dos tablas planas. La consecuencia de diseño es central: **la jerarquía de packs, las ampliaciones de taller y las garantías no tienen columna propia**. El modelo de dominio tiene una jerarquía rica (`LineHierarchy` con rol, padre y componente principal). Hay por tanto que **codificar** esa jerarquía en el almacenamiento plano.

### 6.2 Mapeo bidireccional — reparto de responsabilidades

```
  Datom (HTTP)                    Bridge (dominio)                 Wingest (SQL Server)
  ──────────────                  ─────────────────                ────────────────────
  Request DTO  ──map DTO→Domain──▶ SalesNote.create(...)  ──map────▶  [ALBARAN]   (cabecera)
                                      │  valida A1..A12               [ALBARAN_L] (líneas)
                                      ▼
                                   SalesNote (inmutable)
                                      │
                                      │  tras escritura
                                      ▼
  Response DTO ◀──map Domain→DTO──  SalesNote ◀──relectura──  [ALBARAN] + [ALBARAN_L]
                                      │
                                      └── DocumentTotals.matches(releído)  → VERIFICACIÓN
```

| Sentido | Mapper | Ruta | Notas |
|---|---|---|---|
| **Entrada** (escritura) | `SalesNoteMapper: DTO → Domain` | `SalesNote.create(...)` | **Valida**. Único camino que puede fallar con `InvalidSalesNote*Exception` |
| **Salida** (lectura) | `SalesNoteMapper: Entity → Domain` | constructor canónico (bypass) | **No valida**. Sólo normaliza `null → List.of()` / `Optional.empty()` |
| **Post-guardado** | `SalesNoteMapper: Entity → Domain` | `DocumentTotals.matches(...)` | Contraste exacto; posición dependiente (R10) |

### 6.3 Codificación de metadatos en el campo libre `comentar`

**Propuesta**: codificar el `LineRole` en la columna de texto libre `comentar` de la línea, con un prefijo que evita colisionar con texto libre del usuario.

| Código | `LineRole` |
|---|---|
| `STD` | `STANDALONE` |
| `PACK_HDR` | `PACK_HEADER` |
| `PACK_ITEM` | `PACK_COMPONENT` |
| `WORKSHOP_EXT` | `WORKSHOP_EXTENSION` |
| `WARRANTY_EXT` | `WARRANTY_EXTENSION` |

**Por qué `comentar`.** Es el nombre físico de la columna libre en Wingest y este proyecto **ya lo usa así** en `catalog`: los campos `comentar` y `comentar2` de la tabla `articulo` aparecen en `catalog/.../erp/wingest/entity/ProductEntity.java`. Reutilizar la misma columna mantiene la convención del ERP.

**Descompresión tolerante.** La lectura de `comentar` debe ser **tolerante**: un valor desconocido, vacío o ausente se trata como `STD`. Es la única lectura no ambigua (no exige ni padre ni componente principal).

**Campos que necesitarían columna propia o codificación equivalente**: el agente comercial, las tres referencias y las dos observaciones. Ninguno cabe en `comentar` junto con el código de rol sin ambigüedad.

**Derivados sin columna**: `parentLineNumber` (del correlativo + rol) e `isMainComponent` (primer componente del pack) — ambos se **reconstruyen** en la relectura.

### 6.4 Concurrencia / versión y metadatos de sincronización

> **D-R15**: el versionado y los metadatos de sincronización **no** son dominio. Verificado: ni `@Version`, ni campo `version`, ni `lastSyncedAt`, ni `syncStatus` existen en `sales/**`.

**La versión no es dominio — es infraestructura (ADR-012).** El modelo de concurrencia que el proyecto ya tiene establecido es el **UPSERT por clave natural**:

- La clave natural del albarán es `(ejercicio, número)`.
- `JpaRepository.save()` = UPSERT; **no** hay `@Version` ni `@Lock` — el **invariante de caller único** (ADR-001 §2.2, el puente es stateless y Datom es el único escritor) hace innecesario el versionado optimista.
- Patrón de escritura: `save()` → **reload** → entidad/proyección (ADR-007 §3.8).

**Por qué no debe entrar en `SalesNote`.** El número de versión es un detalle del **almacenamiento relacional**; meterlo en el agregado lo convertiría en un VO de infraestructura. Si algún día hace falta:

- **Detección de conflicto**: `UPDATE ... WHERE ejercicio=? AND serie=? AND numero=? AND version=?` (afectadas = 0 → conflicto). Esto vive **íntegramente en el repositorio**.
- El **dominio** sigue siendo el mismo `SalesNote` inmutable; un conflicto se traduce a un error de aplicación, no a una excepción de dominio.
- Si el ERP externo ya tiene su propia columna de versión/concurrencia, es un valor **externo** que se lee, no que el dominio controle: entraría como parte de la proyección de infraestructura, igual que el estado facturado/no facturado.

**Los metadatos de sincronización tampoco son dominio.** La fecha/hora de sincronización que devuelve Wingest (RF-7, paso 4) la usa **Datom** para marcar su propio estado; el puente la **transporta** en la respuesta. Si el proyecto quisiera persistirla localmente, sería una tabla de **infraestructura** (o del lado Datom), no un campo del agregado.

**Regla de diseño derivada**: el agregado `SalesNote` contiene **contenido de negocio**, nunca **estado de sincronización**. Si un VO de estado apareciera algún día, sería porque se ha decidido que "el albarán está sincronizado" es un hecho de negocio y no de integración — y entonces merece un ADR.

### 6.5 Mapeo de cabecera — tabla resumen "concepto ↔ columna física"

> La columna "columna física / convención" de esta tabla es **una propuesta**. Ninguna columna ha sido verificada contra el esquema de Wingest.

| Concepto de dominio | Columna física / convención (propuesta) | Notas |
|---|---|---|
| `Exercise` | Ejercicio del albarán | Parte de la clave de búsqueda "Ejercicio + Número" |
| `BillingSeries` | Código de serie (`1`, `2`, `3`) | `BillingSeriesColumnTranslator.toColumn(...)` |
| `NoteNumber` | Número del albarán | Parte de la clave de búsqueda |
| `DocumentDates.orderDate` | Fecha del pedido | Única fecha obligatoria |
| `DocumentDates.issueDate` | Fecha de emisión | Opcional |
| `DocumentDates.deliveryDate` | Fecha de entrega | Opcional |
| `References.*` | Columna propia por referencia (propuesta) | Tres columnas o una tabla auxiliar |
| `SalesCustomer.code` | Código de cliente | `Code` (int > 0) |
| `SalesCustomer.tradeName` | Nombre comercial del cliente | Derivado: puede no hacer falta persistirlo |
| `commercialAgent` | Columna propia (propuesta) | `Optional<AgentName>` |
| `PaymentMethod` | Forma de pago + días + intervalo + nº de pagos | `PaymentMethodName` + 3 numéricos |
| `BillingType` | Periodicidad de facturación | `BillingType` |
| `TaxConfiguration.vatRegime` | Régimen fiscal | `VatRegime.code()` (`[A-Z0-9]{2}`) |
| `TaxConfiguration.vatExemption` | Columna de exención | Mapeo régimen → exención **en el adaptador** |
| `DocumentVatRates` | Tipos de IVA del documento | Tabla de tipos por categoría |
| `Withholding` | Tipo + base + importe de retención | Base e importe opcionales por diseño |
| `DocumentTotals.taxableBase` | Base imponible | Escala 2 |
| `DocumentTotals.taxAmount` | Cuota total de IVA | Escala 2 |
| `DocumentTotals.withholdingAmount` | Retención total | Escala 2, cero implícito |
| `DocumentTotals.total` | Total del albarán | Escala 2 |
| `DocumentTotals.breakdown` | Detalle de IVA por categoría | Una fila por `ProductVatType` |
| `DocumentCurrency.currency` | Divisa del documento | `Currency` |
| `DocumentCurrency.exchangeRate` | Tipo de cambio oficial | Dato de cabecera, no conversión |
| `ShippingDetails.transportType` | Tipo de porte (`PAID` / `DUE`) | Convención **sin contrastar** |
| `ShippingDetails.deliveryAddress` | Dirección de entrega (expedición) | `Address` de `shared`; **única** dirección del documento (D-R16) |
| `ShippingDetails.carrier` | Transportista (código + nombre) | `Carrier` |
| `ShippingDetails.packageCount` | Número de bultos | `PackageCount` |
| `ShippingDetails.weight` | Peso del envío | `Weight` (`kilograms`) |
| `ShippingDetails.tracking` | Seguimiento (código + URL) | `Tracking` |
| `ShippingDetails.freightCost` | Coste de portes | `Amount`; debe coincidir con la divisa del documento |
| `DocumentObservations.publicObservations` | Observaciones públicas | `ObservationText` |
| `DocumentObservations.internalObservations` | Observaciones internas | `ObservationText` |
| `SalesNoteLine.hierarchy.lineNumber` | Correlativo físico de línea | Orden ascendente obligatorio (§6.6) |
| `SalesNoteLine.hierarchy.role` | `comentar` con prefijo (§6.3) | `STD`/`PACK_HDR`/`PACK_ITEM`/`WORKSHOP_EXT`/`WARRANTY_EXT` |
| `SalesNoteLine.hierarchy.parentLineNumber` | **Derivado** del correlativo + rol | No hay columna propia: se reconstruye |
| `SalesNoteLine.hierarchy.isMainComponent` | **Derivado** (primer componente del pack) | No hay columna propia |
| `SalesNoteLine.sku` | SKU del producto | `ProductSku` (≤ 20) |
| `SalesNoteLine.description` | Descripción de la línea | `LineDescription` (≤ 250, **provisional**) |
| `SalesNoteLine.weight` | Peso de la línea | `Weight` |
| `SalesNoteLine.intrastatCode` | Código Intrastat / partida arancelaria | `Optional<IntrastatCode>` (≤ 12, **provisional**) |
| `SalesNoteLine.quantity` | Cantidad | Escala 3; admite negativos |
| `SalesNoteLine.warranty` | Tipo de garantía + días | `WarrantyType` + `int` |
| `SalesNoteLine.pricing.unitCost` | Coste unitario | `Amount` |
| `SalesNoteLine.pricing.unitPrice` | Precio unitario | `Amount` |
| `SalesNoteLine.pricing.discount` | Descuento | `LineDiscountKind` + pasos / importe fijo |
| `SalesNoteLine.pricing.lineTotal` | Importe de la línea | Calculado; `PACK_HEADER` → 0 |
| `SalesNoteLine.taxInfo.vatType` | Categoría de IVA de la línea | `ProductVatTypeColumnTranslator.toColumn(...)` |
| `SalesNoteLine.taxInfo.vatRate` | Tipo impositivo de la línea | `VatRate` |
| `SalesNoteLine.serialNumbers` | Números de serie | Trazabilidad unitaria |
| `SalesNoteLine.batches` | Asignaciones de lote | Trazabilidad por lote |

### 6.6 El `lineNumber` correlativo

En Wingest la numeración de línea es un **correlativo físico** (1, 2, 3… dentro del albarán). En el dominio, `LineNumber` es la **clave jerárquica estable**: de ella dependen A1–A9.

**Requisito de mapeo**: el mapper debe escribir las líneas en **orden ascendente de `lineNumber`** y hacer que ese correlativo físico **coincida** con el número de línea de dominio; alternativamente, persistir el número de línea de dominio en una columna de metadatos si el correlativo físico no puede coincidir con él.

Escribir en orden ascendente es **imprescindible**: A9 exige que el componente principal de un pack sea el de **menor** número de línea, y el ERP no conoce esa jerarquía.

### 6.7 Indivisibilidad comercial de los packs

Un pack se persiste como **su cabecera (importe cero) más sus componentes**. El ERP debe recalcular el total del pack **a partir de sus componentes**, nunca al revés: si lo recalculara desde la cabecera, el importe del pack quedaría duplicado (cabecera + componentes) y A11 se rompería en el round-trip.

**Requisito de round-trip**: la relectura debe devolver **el mismo conjunto de líneas** con el **mismo `parentLineNumber` implícito**. Eso exige reconstruir la jerarquía desde los códigos de rol, lo que a su vez exige preservar el orden (el padre precede a los hijos por el correlativo ascendente).

### 6.8 Devoluciones y abonos

Una devolución se modela como un **documento nuevo** en la serie rectificativa (`BillingSeries.RECTIFYING`), **no** como líneas negativas del mismo albarán.

Motivo: `Amount` es no negativo → un `lineTotal` negativo es irrepresentable. Modelar el abono con líneas negativas exigiría un **VO monetario firmado** que todavía no existe (ADR pendiente).

**Integralidad**: si se devuelve un pack, se devuelven la cabecera **y todos** sus componentes. Una devolución parcial violaría A7 y dejaría el pack huérfano. La devolución **debe** ir con refacturación.

---

## 7. Algoritmo de construcción y validación del agregado

### 7.1 Secuencia completa de `SalesNote.create(...)`

```
ENTRADA: 15 argumentos (10 obligatorios + 5 opcionales/nullable)

 ── FASE 0: NORMALIZACIÓN DE ENTRADA ─────────────────────────────────
   noteLines       = (lines == null) ? List.of() : List.copyOf(lines)
   commercialAgent = normalizarAgente(commercialAgent)
                      null | value() null | value() blank  ⇒ Optional.empty()
                      (NUNCA lanza)

 ── FASE 1: OBLIGATORIEDAD DE CABECERA ───────────────────────────────
   requireNonNull(exercise)           → InvalidSalesNoteException("exercise")
   requireNonNull(series)             → InvalidSalesNoteException("series")
   requireNonNull(number)             → InvalidSalesNoteException("number")
   requireNonNull(dates)              → InvalidSalesNoteException("dates")
   requireNonNull(references)         → InvalidSalesNoteException("references")
   requireNonNull(observations)       → InvalidSalesNoteException("observations")
   requireNonNull(customer)           → InvalidSalesNoteException("customer")
   requireNonNull(taxConfiguration)   → InvalidSalesNoteException("taxConfiguration")
   requireNonNull(currency)           → InvalidSalesNoteException("currency")
   requireNonNull(totals)             → InvalidSalesNoteException("totals")

 ── FASE 2: COHERENCIA DE DIVISA (cabecera) ──────────────────────────
   if (shippingDetails != null):
       requireDocumentCurrency(shippingDetails.freightCost(), currency,
                               "shippingDetails.freightCost")
   withholding = taxConfiguration.withholding()
   if (withholding != null):
       requireDocumentCurrency(withholding.base(),   currency,
                               "taxConfiguration.withholding.base")
       requireDocumentCurrency(withholding.amount(), currency,
                               "taxConfiguration.withholding.amount")
   requireTotalsCurrency(totals, currency)
       → totals.usesCurrency(currency.currency()) == false ⇒ error

 ── FASE 3: COHERENCIA DE LA RETENCIÓN ───────────────────────────────
   requireWithholdingCoherence(totals, withholding):
       totals.withholdingAmount == null            ⇒ "must not be null"
       sin retención (withholding == null || withholding.amount() == null):
           totals.withholdingAmount != 0           ⇒ "must be zero because the tax
                                                   configuration applies no withholding"
       con retención:
           totals.withholdingAmount != withholding.amount
                                                   ⇒ "must match the tax configuration
                                                      withholding amount '<X>'"

 ── FASE 4: JERARQUÍA DE LÍNEAS (A1..A9) ─────────────────────────────
   requireLineHierarchy(noteLines):
       índice = new HashMap<LineNumber, SalesNoteLine>()
       para cada línea L:
           L.lineNumber == null           ⇒ "must expose a line number"
           índice.put(L.lineNumber, L) ya presente
                                            ⇒ "duplicated line number"                [A1]
       para cada línea L:
           requireLineParents(L, índice):
               role == PACK_HEADER:
                   parent != null           ⇒ "a pack header must not have a parent
                                            line number"                               [A6]
                   (si parent == null → RETURN, es raíz válida)
               parent == null              → RETURN (línea raíz válida)
               índice.get(parent) == null ⇒ "orphan line: the parent line does not
                                             exist"                                      [A2]
               parent.value() >= L.lineNumber.value()
                                          ⇒ "the parent line number must be lower than
                                             the line number"                           [A3]
               role == PACK_COMPONENT && parent.role != PACK_HEADER
                                          ⇒ "the parent of a pack component must be a
                                             pack header"                               [A4]
               role ∈ {WORKSHOP_EXTENSION, WARRANTY_EXTENSION}
                  && parent.role ∉ {STANDALONE, PACK_COMPONENT}
                                          ⇒ "the parent of an extension must be a
                                             standalone line or a pack component"        [A5]
       requirePacks(noteLines):
           para cada header con role == PACK_HEADER:
               componentes = líneas con role == PACK_COMPONENT
                              && parentLineNumber == header.lineNumber
               componentes.isEmpty()        ⇒ "a pack header requires at least one pack
                                               component"                                  [A7]
               mains = componentes.filter(isMainComponent)
               mains.size() != 1            ⇒ "a pack header requires exactly one main
                                               component"                                  [A8]
               main.lineNumber != min(componentes.lineNumber)
                                          ⇒ "the main component of a pack must be the
                                             first line of the pack"                     [A9]

 ── FASE 5: COHERENCIA DE DIVISA (LÍNEAS) ────────────────────────────
   requireLineCurrencies(noteLines, currency):                        [A10]
       para cada línea L:
           L.lineTotal == null          → CONTINUE (ausente, no discrepante)
           !currency.matches(L.lineTotal)
                                        → "must use the document currency '<X>'"

 ── FASE 6: PACK HEADER SIN IMPORTE ──────────────────────────────────
   requirePackHeaderTotals(noteLines):                                [A11]
       para cada línea L con role == PACK_HEADER:
           L.lineTotal != null && signum() != 0
                                        → "a pack header must have a zero line total"

 ── FASE 7: CUADRE LÍNEAS ↔ DESGLOSE ──────────────────────────────────
   requireTotalsCoherence(noteLines, totals, shippingDetails, currency):  [A12]
       (algoritmo completo en §4.4)

 ── FASE 8: CONSTRUCCIÓN ──────────────────────────────────────────────
   return new SalesNote(exercise, series, number, dates, references, customer,
                        resolveCommercialAgent(commercialAgent), paymentMethod,
                        billingType, taxConfiguration, totals, shippingDetails,
                        observations, currency, noteLines)

SALIDA: SalesNote inmutable, con lines() inmutable y deep-inmutable.
```

### 7.2 Orden de validación: por qué ese orden

El orden es **del más barato al más caro** y **del más estructural al más aritmético**:

1. **Obligatoriedad** (F1): `null` checks O(1), error más claro. Si `totals` es `null`, no tiene sentido validar su divisa.
2. **Divisa de cabecera** (F2): antes de las líneas, porque si la cabecera tiene una divisa que no es la del documento, el error de A10 sería ruido (habría N errores en vez de 1).
3. **Retención** (F3): depende de `taxConfiguration` + `totals`, ambos ya no nulos.
4. **Jerarquía** (F4): O(n) con índice hash; detecta estructura rota antes de mirar importes.
5. **Divisa de líneas** (F5): O(n) sobre importes.
6. **Pack header** (F6): O(n), pero es un subcaso de F5 (se puede haber fusionado).
7. **Cuadre** (F7): O(n + m) con aritmética decimal; lo más caro, va al final porque sólo tiene sentido si todo lo anterior es coherente.

**Principio**: el agregador lanza **la primera** invariantes violada. No acumula errores. Esto mantiene el mensaje accionable (un `fieldName` + un `value` + un `reason`).

### 7.3 Los tres modos de fallo y quién los captura

| Modo | Origen | Captura |
|---|---|---|
| `InvalidSalesNoteException` | Obligatoriedad de cabecera o de VO | Mapper `DTO → Domain` → 422 con `fieldName` |
| `InvalidSalesNoteValueException` | Rango, formato o coherencia | Mapper `DTO → Domain` → 422 con `fieldName`/`value`/`reason` |
| `NullPointerException` | Bypass con sub-VOs `null` | **No** — el bypass es tolerante por diseño; los delegadores de `SalesNoteLine` protegen `null` |

### 7.4 Qué **no** garantiza el bypass

El camino de bypass (constructor canónico) **no ejecuta ninguna** invariante. En particular:

| Invariante | ¿La garantiza el bypass? | Consecuencia |
|---|---|---|
| A1–A12 (jerarquía, packs, divisa, cuadre) | **No** | Un `SalesNote` hidratado puede tener una jerarquía inválida |
| Rol de hijo **sin** padre | **No** | `LineHierarchy.create` sí lo rechaza (`"a PACK_COMPONENT line requires a parent line number"`), pero una `SalesNoteLine` construida por el constructor canónico con un `LineHierarchy` malformado **no** la viola, y hoy el agregado tampoco la rechaza. **Limitación conocida** (follow-up 5 de `odd/tasks/sales-note-lines-hierarchy.md`) |
| `isMainComponent` en un rol que no es componente | **No** | Idéntico razonamiento |
| SERIES/lotes mutuos o contados mal | **No** | `SalesNoteLine.create` valida; el bypass no |
| Totales descuadrados | **No** | `DocumentTotals.create` valida; el bypass no |
| Divisa de la cabecera frente a los importes | **No** | Sólo `create(...)` la exige |

**Esto es intencionado** (ADR-007 §3.7): una fila legacy que no cumple una invariante introducida hoy debe seguir siendo legible. El coste es que el agregado, por sí solo, **no garantiza que lo que lea de Wingest sea coherente** — sólo garantiza que lo que **Datom** envíe lo sea.

### 7.5 Matriz de trazabilidad invariante ↔ test

| Invariante | Test | Fichero |
|---|---|---|
| A1 | `two_lines_with_the_same_line_number_are_rejected` | `SalesNoteLinesIntegrityTest` |
| A2 | `a_line_whose_parent_does_not_exist_is_rejected` | `SalesNoteLinesIntegrityTest` |
| A3 | `a_line_whose_parent_has_a_greater_line_number_is_rejected` | `SalesNoteLinesIntegrityTest` |
| A4 | `a_pack_component_hanging_from_a_standalone_line_is_rejected` | `SalesNoteLinesIntegrityTest` |
| A5 | `a_workshop_extension_hanging_from_a_pack_header_is_rejected`, `a_workshop_extension_hanging_from_a_standalone_line_is_accepted`, `a_warranty_extension_hanging_from_a_pack_component_is_accepted` | `SalesNoteLinesIntegrityTest` |
| A6 | `a_pack_header_with_a_parent_line_number_is_rejected` | `SalesNoteLinesIntegrityTest` |
| A7 | `a_pack_header_without_components_is_rejected`, `a_note_with_a_pack_header_and_one_main_component_is_accepted` | `SalesNoteLinesIntegrityTest` |
| A8 | `a_pack_with_two_main_components_is_rejected`, `a_pack_without_a_main_component_is_rejected` | `SalesNoteLinesIntegrityTest` |
| A9 | `a_pack_whose_main_component_is_not_the_first_one_is_rejected` | `SalesNoteLinesIntegrityTest` |
| A10 | `a_line_in_a_currency_other_than_the_document_currency_is_rejected` | `SalesNoteLinesIntegrityTest` |
| A11 | `a_pack_header_with_a_non_zero_line_total_is_rejected` | `SalesNoteLinesIntegrityTest` |
| A12 | `lines_that_do_not_match_the_taxable_base_are_rejected`, `a_taxable_base_that_includes_the_freight_cost_is_accepted`, `a_taxable_base_that_does_not_match_the_lines_nor_the_freight_cost_is_rejected` | `SalesNoteLinesIntegrityTest` |
| Cabecera: obligatorios | `create_with_null_<campo>_is_rejected` (×10) | `SalesNoteTest` |
| Cabecera: opcionales | `create_accepts_null_optional_fields`, `create_accepts_a_note_without_shipping_details_and_without_withholding` | `SalesNoteTest` |
| Cabecera: divisa de totales | `create_rejects_totals_in_a_currency_other_than_the_document_currency` | `SalesNoteTest` |
| Cabecera: divisa de portes y retención | `create_rejects_a_freight_cost_in_a_currency_other_than_the_document_currency`, `create_rejects_a_withholding_base_in_a_currency_other_than_the_document_currency`, `create_rejects_a_withholding_amount_in_a_currency_other_than_the_document_currency`, `create_accepts_a_freight_cost_and_a_withholding_in_the_document_currency` | `SalesNoteTest` |
| Cabecera: coherencia de la retención | `create_rejects_a_withholding_amount_that_does_not_match_the_tax_configuration`, `create_rejects_a_withholding_amount_when_the_tax_configuration_applies_no_withholding`, `create_accepts_a_withholding_amount_matching_the_tax_configuration` | `SalesNoteTest` |
| Cabecera: agente comercial | `create_with_a_commercial_agent_exposes_it_through_the_accessor`, `create_without_a_commercial_agent_exposes_an_empty_commercial_agent`, `create_with_a_commercial_agent_without_a_value_exposes_an_empty_commercial_agent` | `SalesNoteTest` |
| Cabecera: moneda y tipo de cambio | `create_with_the_euro_document_currency_exposes_the_euro_and_the_unit_exchange_rate`, `create_with_a_foreign_document_currency_exposes_the_currency_and_the_informed_exchange_rate` | `SalesNoteTest` |
| Cabecera: identidad y `toString` | `two_notes_with_same_business_key_are_equal`, `two_notes_with_same_exercise_and_number_but_different_series_are_equal`, `note_with_different_number_is_not_equal`, `note_with_different_exercise_is_not_equal`, `toString_of_bypass_built_note_does_not_fail_on_null_fields` | `SalesNoteTest` |
| Immutabilidad de las líneas | `the_lines_of_a_note_are_immutable` | `SalesNoteLinesIntegrityTest` |

### 7.6 Comando de verificación

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl sales test
```

Suite unitaria y de slice del módulo `sales` (JUnit 5 + AssertJ). No requiere Docker: los `*IT` sólo corren con `./mvnw verify`.

---

## 8. Riesgos y follow-ups

### 8.1 Riesgos abiertos

| # | Tema | Descripción | Origen |
|---|---|---|---|
| R1 | **Importes con signo** | `Amount` no negativo ⇒ el abono no es representable a nivel de línea ni de cabecera. Se necesita un **VO monetario firmado** (ADR pendiente). Hoy el abono es un documento nuevo en serie `RECTIFYING`. | `sales-note-lines-hierarchy.md`, follow-up 1 |
| R2 | **Convención de portes `PAID`/`DUE`** | El dominio tolera ambas lecturas. Hay que confirmar cuál aplica en Wingest. | `sales-note-lines-hierarchy.md`, follow-up 2 |
| R3 | **Techo de `LineDescription` (250)** | Provisional, pendiente de contrastar con la columna real. | follow-up 3 |
| R4 | **Techo de `IntrastatCode` (12)** | Provisional, pendiente de contrastar con la columna real de Wingest. | follow-up 3 |
| R5 | **`Weight.ZERO` en los portes** | Decidir si el peso de un bulto puede ser cero o debe ser nulo. | follow-up 4 |
| R6 | **Línea hija sin padre en el bypass** | El agregado no la rechaza. Decidir si `create` debe validarla. | `sales-note-lines-hierarchy.md`, follow-up 5 |
| R7 | **Cobertura de la infraestructura** | No existe `sales/note/infrastructure/`: falta entidad JPA, mapper, adaptador, contrato real de `ErpSalesNoteGateway` y DTO + controller. | §6 |
| R8 | **Tests de integración de RF-7** | No hay ningún `*IT` para el albarán: falta el IT contra SQL Server real (Testcontainers) que cubra create/update y la relectura con `matches(...)`. | §6 |
| R9 | **ADR de la divisa del documento** | El invariante de coherencia de divisa y la regla "el euro es la moneda de referencia" **no** están aún en `docs/architecture/adr/`. | `sales-note-currency-support.md`, follow-up 1 |
| R10 | **Comparación posicional del desglose** | `matches(...)` compara posicionalmente: el mismo conjunto en otro orden se reporta como distinto. | `sales-note-totals-and-breakdown.md`, R3-2 |
| R11 | **`DocumentVatRates` por bypass puede sostener un `Map` mutable** | Sólo `create(...)` devuelve copia inmutable. | `sales-note-header-draft.md`, follow-up 2 |
| R12 | **Consistencia base/importe de IRPF** | `Withholding` no verifica `amount == base × rate`. Decisión deliberada (el importe redondeado del ERP puede no coincidir). | `sales-note-header-draft.md`, follow-up 1 |
| R13 | **`DocumentTotals.create` con `Amount.value() == null`** | Puede fallar con `NullPointerException` en vez de `InvalidSalesNoteValueException`. Inalcanzable por la vía validada, pero el bypass lo hace posible. | `sales-note-totals-and-breakdown.md`, R3-1 |
| R14 | **Reglas de orden entre fechas** | `DocumentDates` no impide que `issueDate` sea anterior a `orderDate`. Sin evidencia de negocio. | `sales-note-group-header-vos.md`, follow-up 1 |

### 8.2 Decisiones cerradas

| # | Decisión | Estado |
|---|---|---|
| **D-R15** | El ciclo de vida del documento y los metadatos de sincronización **no** entran en `SalesNote`. El dominio gobierna la **serie** (`BillingSeries`). | **CERRADA** (owner, 2026-10-29) — §0.2, §3.2, §6.4 |
| **D-R16** | La dirección de facturación **no** entra en `sales/note`. `ShippingDetails.deliveryAddress` es la única dirección del documento. | **CERRADA** (owner, 2026-10-29) — §0.2, §2.5, §2.9, §6.5 |

### 8.3 Follow-ups que exigen un ADR

| Tema | Pregunta que debe responder el ADR |
|---|---|
| **Estado del documento (D-R15)** | Si en el futuro un VO de estado entra en el dominio, hay que justificar por qué "el albarán está sincronizado" es un hecho de negocio y no de integración, y quién es su fuente de verdad. |
| **Dirección de facturación (D-R16)** | Si algún día `sales/note` necesita la dirección de facturación, hay que decidir entre un VO propio en `sales/note` o una proyección en `shared/application/projection/` (ADR-005 / ADR-023), y resolver la dependencia entre módulos. |
| **VO monetario firmado (R1)** | Cómo representar importes negativos sin romper `Amount` ni las reglas de cuadre. |

---

## 9. Ficheros del dominio documentados

```
sales/src/main/java/com/digalco/erp/sales/note/domain/
├── entities/
│   ├── SalesNote.java              raíz del agregado (15 campos, invariantes A1..A12)
│   └── SalesNoteLine.java          entidad interna de línea (11 componentes)
├── exception/
│   ├── InvalidSalesNoteException.java
│   └── InvalidSalesNoteValueException.java
└── valueobjects/                   30 VOs propios del subdominio
    BatchNumber, BillingSeries, Carrier, DocumentCurrency, DocumentDates,
    DocumentObservations, DocumentTotals, DocumentVatRates, LineBatchAllocation,
    LineCommercialPricing, LineDescription, LineDiscount, LineHierarchy, LineNumber,
    LineRole, LineTaxInfo, NoteNumber, NoteReference, PackageCount, Quantity,
    References, SalesCustomer, SerialNumber, ShippingDetails,
    TaxConfiguration, Tracking, VatBreakdownLine, VatExemption, VatRate,
    WarrantyCoverage, WarrantyType, Weight, Withholding
```

**VOs compartidos utilizados** (`shared/domain/valueobjects/`):

```
address/Address            fiscal/Exercise         fiscal/IntrastatCode
identity/Code              identity/ProductSku     money/Amount
money/Currency             money/ExchangeRate      name/AgentName
name/TradeName             payment/BillingType     payment/PaymentMethod
payment/PaymentMethodName  shipping/ShippingServiceName
shipping/TransportType     tax/ProductVatType      tax/VatRegime
tax/WithholdingRate        temporal/Date           text/ObservationText
```

**Puertos** (`sales/src/main/java/com/digalco/erp/sales/note/application/ports/`):

```
ErpSalesNoteGateway.java   (interfaz vacía — sin métodos)
```

**ADRs relevantes** (`docs/architecture/adr/`):

```
ADR-001-patrón-comunicacion-persistencia-bridge-erp.md      (puente stateless)
ADR-007-two-path-vo-construction.md                          (doble vía de construcción)
ADR-009-politica-truncado-campos-sync-erp.md                 (truncado round-trip vs derivado)
ADR-012-jpa-upsert-natural-pk.md                             (UPSERT por clave natural)
ADR-024-english-only-codebase-language-convention.md         (idioma del código)
```
