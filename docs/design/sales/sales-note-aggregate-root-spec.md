# Especificación técnica de dominio — `SalesNote` (raíz del agregado)

| Campo | Valor |
|---|---|
| **Módulo** | `sales` — subdominio `note` |
| **Agregado** | `com.digalco.erp.sales.note.domain.entities.SalesNote` |
| **Requisito** | RF-7 (sincronización del albarán de venta), RF-7b / RF-7c, RF-7d (auditoría de consistencia) |
| **Paquete** | `com.digalco.erp.sales.note.domain` |
| **Estado** | **Implementación completa**: dominio, casos de uso `sync` / `delete` / `audit`, adaptadores Wingest sobre `albfacca` / `albfacli`, contadores `IDVENTA` / `NUMALBCLI` / `IDLINEA`, controladores REST, mappers y tests. |
| **Idioma** | prosa en castellano; identificadores, literales y mensajes en inglés (ADR-024) |
| **Alcance** | La **raíz del agregado** y sus invariantes. El detalle de campo y cálculo de cada línea vive en `sales-note-domain-design.md` §4 y en `sales-note-lines.svg`. |
| **Documentos relacionados** | [`sales-note-domain-design.md`](sales-note-domain-design.md) (documento integral) · [`sync-sales-note-usecase-ports.svg`](sync-sales-note-usecase-ports.svg) · [`delete-sales-note-usecase-ports.svg`](delete-sales-note-usecase-ports.svg) · [`audit-sales-notes-usecase-ports.svg`](audit-sales-notes-usecase-ports.svg) |
| **Decisiones cerradas** | R15 (ciclo de vida) y R16 (dirección de facturación) — ver §0.2 |

> **Alcance de este documento.** Describe el estado **real y verificable** del módulo
> `sales/`. Ya **no** hay secciones de "propuesta" ni de "no implementado": la capa
> `infrastructure/` existe, está cableada y está cubierta por pruebas unitarias, de slice
> y de integración contra SQL Server real.

---

## 0. Contexto, desviaciones y decisiones

### 0.1 Mapa de la documentación de `sales/note`

| Artefacto | Foco | Cuándo consultarlo |
|---|---|---|
| [`sales-note-domain-design.md`](sales-note-domain-design.md) | Documento **integral** del subdominio: aggregate root, entidad de línea, VOs, liquidación fiscal, invariantes A1..A14, persistencia real en Wingest y contrato HTTP | Lectura completa del subdominio |
| **`sales-note-aggregate-root-spec.md`** (este fichero) | **Especificación técnica normativa de la raíz**: identidad, ciclo de vida, consolidación fiscal, invariantes de agregación, algoritmo de construcción | Cuando el cambio afecta a la **cabecera**, a las **reglas entre cabecera y líneas** o a la **construcción del agregado** |
| [`sales-note-overview.svg`](sales-note-overview.svg) | Forma del agregado sin ruido: raíz, entidad interna y VOs estructurantes. Sin atributos ni métodos | Orientación en 30 segundos |
| [`sync-sales-note-usecase-ports.svg`](sync-sales-note-usecase-ports.svg) | Puertos y adaptadores del caso de uso de **sincronización**: controller, caso de uso, mapper, collaborators y los cuatro puertos de salida | Modificar el camino de escritura |
| [`delete-sales-note-usecase-ports.svg`](delete-sales-note-usecase-ports.svg) | Puertos y adaptadores del caso de uso de **borrado**: controller, caso de uso, `ErpSalesNoteGateway` y el borrado en cascada | Modificar el borrado |
| [`audit-sales-notes-usecase-ports.svg`](audit-sales-notes-usecase-ports.svg) | Puertos y adaptadores de la **auditoría** (unitaria y por lotes): controller, auditor, puerto de auditoría y su adaptador de solo lectura | Modificar la auditoría |
| [`sales-note-postman-payloads.md`](sales-note-postman-payloads.md) | **Catálogo de payloads JSON** verificados contra `POST /api/sales-notes/sync`: los cinco `LineRole` con datos reales del seed, las invariantes de jerarquía que el agregado rechaza y qué se persiste en `albfacli.COMENTAR` | Pruebas manuales (Postman / `curl`) |
| [`sales-note-audit-postman-payloads.md`](sales-note-audit-postman-payloads.md) | **Catálogo de payloads de la auditoría de consistencia** (RF-7d), con sus respuestas observadas | Contrastar lo que Datom envía con lo que el ERP tiene |
| [`sales-note-header.svg`](sales-note-header.svg) | Detalle de cabecera y totales en tres columnas, con atributos y tipos reales | Modificar un VO de cabecera |
| [`sales-note-lines.svg`](sales-note-lines.svg) | Detalle de `SalesNoteLine`: jerarquía, producto, valoración, fiscalidad y trazabilidad | Modificar una línea |

### 0.2 Decisiones de arquitectura que gobiernan esta especificación

Las siguientes decisiones están **cerradas** y son parte del contrato del agregado:

| # | Decisión | Consecuencia técnica |
|---|---|---|
| **D-R15** | **El ciclo de vida del documento NO es dominio de este agregado.** Datom gobierna el estado local (borrador / emitido / sincronizado / anulado) y Wingest el estado remoto (facturado / no facturado). `SalesNote` es **stateless** en ese sentido: no replica estado de integración. | **No** se introducen VOs de estado (`SalesNoteStatus`, `SyncStatus`) ni metadatos de sincronización (`lastSyncedAt`) en el agregado. Lo que el dominio sí gobierna es la **serie** (`BillingSeries`), que es *tipo de documento*, no *estado*. Ver §3.2 y §6.8. |
| **D-R16** | **La dirección de facturación NO viaja en el albarán.** `ShippingDetails.deliveryAddress` es la dirección de la expedición física y es lo único que acompaña al documento. La facturación permanece en el agregado `Customer`. | `sales/note` **no** modela dirección de facturación. El **dominio** de `sales` no depende de `erp-bridge-customer`; la referencia al cliente es el VO compartido `Code`. Ver §2.5 y §2.9. |

> **Consecuencia operativa de D-R15**: un albarán sincronizado que cambia en Wingest es **otro documento**, no el mismo documento mutado. La regla "crear o actualizar" de RF-7 se resuelve por la **clave natural** `(ejercicio, número)`, no por mutación — coherente con ADR-012 (UPSERT por clave natural).

### 0.3 Elementos del encargo que el código **no** contiene

Un documento de diseño que inventa tipos es documentación muerta. Estos cinco elementos se verificaron **ausentes** en todo el repositorio:

| Pedido | Realidad verificada | Consecuencia en esta especificación |
|---|---|---|
| Estado del documento | **NO EXISTE** (ni enum ni campo) | Fuera del dominio por D-R15 (§3.2) |
| `PaymentMethodId` | **NO EXISTE**. Equivalente real: `shared/.../payment/PaymentMethodName` (texto) | §2.7 |
| Referencia a cliente por `CustomerId` / código fiscal | **NO EXISTE**. `shared/.../identity/Code` es el código; el albarán sólo transporta código y nombre comercial | §2.5 |
| Dirección de **facturación** | **NO EXISTE en `sales/note`**: la única `Address` es `deliveryAddress`. La de facturación vive en `customer/Customer.billingAddress()` | Fuera del agregado por D-R16 (§2.9) |
| Versión / metadatos de sincronización | **NO EXISTE**: ni `@Version`, ni `version`, ni `lastSyncedAt`, ni `syncStatus` | Son responsabilidad de infraestructura (§6.8) |

> **Lo que sí existe, y cambió.** La identidad **es** un VO tipado: `SalesNoteId`
> (`note/.../domain/valueobjects/SalesNoteId.java`), con `Exercise` + `NoteNumber` y dos
> factorías (`create(Exercise, NoteNumber)` y `create(int, int)`). Desde ADR-053 el
> agregado expone **un único accessor** de identidad, `id()`, y los puertos y las
> excepciones de transporte **transportan el VO**, no la pareja suelta (§3.1).

> **Por qué importa.** `Amount` es **no negativo por invariante**, así que un abono **no** es representable a nivel de línea ni de cabecera; hoy se modela a nivel de documento (serie `RECTIFYING`). Lo que sí es representable es la **cantidad** negativa, y sólo en la serie rectificativa (A14). Y el dominio **no calcula** cuotas de IVA: recibe la foto liquidada de Datom y actúa como custodio de la coherencia aritmética (§4).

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

> **Estado actual**: los cinco pasos **están implementados**. `ErpSalesNoteGateway` declara
> cuatro operaciones (`findNoteStatus`, `create`, `update`, `delete`) y la capa
> `sales/note/infrastructure/` está cableada con entidades JPA sobre `albfacca` /
> `albfacli`, mappers, contadores, repositorios, adaptadores Wingest y controladores
> REST. Ver §6.

### 1.4 Responsabilidades del agregado

| Responsabilidad | Cómo la ejerce |
|---|---|
| **Integridad fiscal** — cuadre al céntimo entre líneas y cabecera | A12 (`requireTotalsCoherence`) + aritmética de `DocumentTotals.create` (§4) |
| **Integridad de la jerarquía de packs** | A1–A9 (`requireLineHierarchy`, `requirePacks`) |
| **Integridad de la trazabilidad** (seriales / lotes) | `SalesNoteLine.create` → `requireTraceabilityRules` |
| **Coherencia de divisa** de todos los importes | A10 + `requireTotalsCurrency` + `requireDocumentCurrency` |
| **Coherencia de la retención** entre config fiscal y totales | `requireWithholdingCoherence` |
| **Contenido comercial mínimo** | A13 (`requireAtLeastOneLine`) — una nota sin líneas no se escribe |
| **Coherencia del signo de la cantidad** | A14 (`requireLineQuantitySigns`) — sólo la serie rectificativa admite cantidades negativas (ADR-054) |
| **Aislamiento del dominio** | `domain/` es Java puro: sin Spring, sin Jakarta, sin JPA |

### 1.5 Frontera: qué **no** es responsabilidad del agregado

| No es responsabilidad del dominio | Dónde vive |
|---|---|
| **Persistencia** (guardar, leer, mapear a filas) | `sales/note/infrastructure/erp/wingest/` — entidad JPA, repositorios, mappers y gateway (§6) |
| **Transporte HTTP** (DTO, controller, Swagger) | `application/dto/` + `infrastructure/http/controller/` (§6.9) |
| **Traducción a columnas Wingest** (`char(N)` con padding, tipos SQL) | los mappers `Entity ↔ Domain` de `infrastructure/erp/wingest/mapper/` (§6) |
| **Resolución de IVA por régimen fiscal** (`R3`, `R4`… → exento) | El adaptador. El dominio recibe la exención **como dato** (`VatExemption`) |
| **Cálculo de importes desde cero** | El dominio **recibe** la foto ya liquidada y sólo la **contrasta** |
| **Búsqueda por Ejercicio + Número en Wingest** | El puerto `ErpSalesNoteGateway` y su adaptador `WingestSalesNoteGateway` |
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

Las dos primeras heredan de `com.digalco.erp.shared.domain.exception.MalformedPayloadException`
(→ **400**, ADR-058); la tercera, de `com.digalco.erp.shared.domain.exception.DomainException`
(→ **422**):

| Excepción | Base canónica | Constructor | Semántica |
|---|---|---|---|
| `InvalidSalesNoteException` | `MalformedPayloadException` → 400 | `(String fieldName)` | Violación de **obligatoriedad**. Mensaje: `Invalid sales note: '<fieldName>' must not be null`. Expone `fieldName()`. |
| `InvalidSalesNoteValueException` | `MalformedPayloadException` → 400 | `(String fieldName, String value, String reason)` | Violación de **rango, formato o coherencia**. Mensaje: `Invalid sales note: '<fieldName>' value '<value>': <reason>`. Expone `fieldName()`, `value()`, `reason()`. |
| `InvalidObservationTextException` | `DomainException` → 422 | `(String value, String reason)` | Texto de observación vacío o en blanco. Expone `value()`, `reason()`. |

El `fieldName` no es decorativo: es lo que permite al mapper y al caso de uso saber **qué** campo falló sin parsear el mensaje.

> **Por qué 400 y no 422.** Un `InvalidSalesNote*Exception` describe un **payload
> malformado**: el documento que Datom envió no cumple la forma que el contrato exige.
> ADR-050 eleva ese caso a 400 en todo el puente y ADR-058 lo fija con el marcador
> `MalformedPayloadException`.

---

## 2. Anatomía de la entidad raíz (`SalesNote`)

### 2.1 Árbol de componentes

```
SalesNote  ── aggregate root (public final class, 14 campos, inmutable)
│
├── [IDENTIFICACIÓN]
│   ├── SalesNoteId           id                   (propio)         OBLIGATORIO
│   │   ├── Exercise          exercise             (shared/fiscal)  int 2-4 díg.
│   │   └── NoteNumber        number               (propio)         int > 0
│   └── BillingSeries         series               (enum propio)    MAIN|RECTIFYING|REVERSE_CHARGE   OBLIG.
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
| `id` | `SalesNoteId` | **obligatorio** |VO tipado con `Exercise` + `NoteNumber` (ADR-053) |
| `series` | `BillingSeries` | **obligatorio** | token `MAIN`/`RECTIFYING`/`REVERSE_CHARGE` |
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
| `lines` | `List<SalesNoteLine>` | obligatorio en contenido (null → `List.of()`) | `List.copyOf` inmutable; una lista vacía se rechaza por A13 |

### 2.3 Identificación

**No existe un VO `DocumentIdentifier`.** La identificación compone tres VOs independientes
y un VO que los agrupa:

| Pieza | Tipo | Regla | Validada por |
|---|---|---|---|
| `SalesNoteId` | `note/.../valueobjects/SalesNoteId` | VO tipado que compone `Exercise` + `NoteNumber` (ADR-053) | `SalesNoteId.create` (`InvalidSalesNoteException`) |
| `Exercise` | `shared/.../fiscal/Exercise` | `int` con 2 o 4 dígitos (la forma de 2 dígitos la normaliza la infraestructura) | `Exercise.create` (`InvalidExerciseException`) |
| `BillingSeries` | enum propio `note` | token de wire `MAIN`/`RECTIFYING`/`REVERSE_CHARGE` | `SalesNoteDtoMapper.enumValue` |
| `NoteNumber` | `note` | `int` > 0 | `NoteNumber.create` |

El agregado expone **un único accessor** de identidad, `id()`, y los puertos y las
excepciones de transporte **transportan el VO**:
`SalesNoteAlreadyInvoicedException(SalesNoteId id)`, `SalesNoteNotFoundException(exercise, number)`.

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

**Decoupling cross-module.** El cliente del albarán es un **VO propio**, deliberadamente desacoplado del agregado `Customer` de `customer/`: el albarán sólo necesita un código y un nombre comercial, no el expediente completo. El **dominio** de `sales` no importa nada de `customer`: la referencia cross-module es el VO compartido `Code`.

> **El módulo sí depende de `customer`, pero no el dominio.** `sales/pom.xml` declara
> `erp-bridge-customer` porque la capa `application` consume la API pública
> `LocateCustomerUseCase` para **verificar que el cliente existe** antes de persistir el
> albarán (ADR-031). Eso es una comprobación de existencia en la aplicación, no una
> ampliación del modelo de dominio.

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

> **Sobre `PaymentMethodId`**: no existe. La "forma de pago" es un **nombre** (`PaymentMethodName`), no un identificador codificado. El código físico de la columna `FORPAG` lo resuelve la **proyección** del catálogo (`shared/application/projection/PaymentMethodProjection`), que llega a la capa de persistencia ya resuelta: el dominio no conoce el código (ADR-028).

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

Ambas opcionales; `DocumentObservations.empty()` devuelve la constante con ambos `null`. `ObservationText` (`note/.../valueobjects/ObservationText`, VO **propio** del subdominio) rechaza `null` y blanco con `InvalidObservationTextException`.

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
SalesNoteId(Exercise exercise, NoteNumber number)
```

equivalente al "Year + Number" de RF-7 y, a la vez, la clave real del ERP externo `(CAN, EJEALB, NUMALB)`: canal fijo, ejercicio y número. La serie de facturación (`SERFAC`) es un atributo ordinario de la fila, nunca parte de su identidad. En consecuencia, un albarán rectificativo que comparte ejercicio y número con otro existente es **el mismo documento** y lo sustituye, tal y como ya ocurría en la capa de persistencia, cuya clave tampoco incluye la serie.

Desde ADR-053 el par se expone como un **único VO tipado**, `SalesNoteId`, con dos factorías (`create(Exercise, NoteNumber)` y `create(int, int)`). El agregado lo expone con **un solo accessor**, `id()`, y **todo el código de aplicación e infraestructura transporta el VO**, no la pareja suelta.

`equals` y `hashCode` se apoyan **exclusivamente** en ese VO:

```java
@Override
public boolean equals(Object other) {
    if (this == other) {
        return true;
    }
    if (!(other instanceof SalesNote note)) {
        return false;
    }
    return id == null ? note.id == null : id.equals(note.id);
}

@Override
public int hashCode() {
    return id == null ? 0 : id.hashCode();
}
```

El resto —cliente, totales, líneas, agente comercial— es **estado**, no identidad. Dos albaranes con la misma clave de negocio son el mismo albarán aunque su contenido difiera: ése es precisamente el caso que la sincronización debe resolver (¿actualizar o crear?).

`toString()` es **null-safe** en todos los campos (el bypass con sub-VOs `null` no revienta): `SalesNote{id=…, series=…, customerCode=…, orderDate=…, currency=…, lines=N}`.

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
        │  A1..A14 + cabecera    │                                 │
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
| construction | `SalesNote.create(...)` | mapper `DTO → Domain` | **Sí** — valida A1–A14 |
| `→` sincronizable | éxito de `create` | aplicación | No |
| `→` enviado | `ErpSalesNoteGateway` | aplicación | No |
| `→` persistido | escritura en Wingest | infraestructura (`WingestSalesNoteGateway`) | No |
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

> La colección es **ordenada por contrato de escritura, no por el dominio**. El orden de la lista en memoria no es significativo; lo significativo es el `LineNumber` de cada línea. La correspondencia con el correlativo físico `NUMLIN` es una **regla de persistencia** (§6.4), no una invariante de agregación.

### 5.2 Invariantes de agregación sobre las líneas — A1..A14

Las catorce invariantes de jerarquía, divisa, cuadre y signo se validan **todas** en `SalesNote.create(...)`, en `sales/.../domain/entities/SalesNote.java`. Todas lanzan `InvalidSalesNoteValueException`.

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
| **A13** | El documento tiene **al menos una línea**. | `requireAtLeastOneLine` | `lines` | `"must contain at least one line"` |
| **A14** | Sólo la serie `RECTIFYING` admite **cantidades de línea negativas**. | `requireLineQuantitySigns` | `lines` | `"must not be negative because the billing series '<SERIE>' is not a rectifying series"` |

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

Como la jerarquía de packs es plana (A6+A7), "el primero" es la **única definición determinista**. Y es lo que hace posible persistir el pack en tablas planas sin columna de metadatos: `isMainComponent` se transporta **codificado** dentro de `COMENTAR` (§6.5).

**A10 — coherencia de divisa.** Regla transversal: la divisa de la cabecera es la de *todos* los importes, incluidos los de las líneas. Se compara con `DocumentCurrency.matches(Amount)`, que trata un importe `null` como **ausente**, no discrepante (bypass tolerante).

**A11 — el pack header no valoriza.** Un `PACK_HEADER` es un **contenedor**: su `lineTotal` es cero y no suma a la base imponible. Evita la dobleización del importe del pack (cabecera + componentes).

**A12 — cuadre líneas ↔ desglose.** Detallado en §4.4.

**A13 — al menos una línea.** Un albarán sin líneas no transporta contenido comercial. La regla se aplica en la **vía validada** (`create`); el bypass la tolera porque la rehidratación construye la cabecera **antes** de cargar sus líneas.

**A14 — el signo de la cantidad es una propiedad del documento.** Una cantidad negativa significa un abono, y un abono sólo tiene sentido en la serie rectificativa (`BillingSeries.RECTIFYING`). Por eso la regla vive en el **agregado** y no en el value object `Quantity` (que admite negativos, ADR-054): `Quantity` no sabe de qué serie forma parte la línea. El bypass no la aplica, de modo que una fila legacy con cantidad negativa sigue siendo legible.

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

### 6.1 Topología: cabecera + N líneas planas

El ERP externo guarda el albarán como **una cabecera y N líneas** en dos tablas planas. La consecuencia de diseño es central: **la jerarquía de packs, las ampliaciones de taller y las garantías no tienen columna propia**. El modelo de dominio tiene una jerarquía rica (`LineHierarchy` con rol, padre y componente principal). Hay por tanto que **codificar** esa jerarquía en el almacenamiento plano.

```
albfacca  ──1:N──▶  albfacli
(CAN, EJEALB, NUMALB)   (CAN, EJEALB, NUMALB) + NUMLIN + IDLINEA
```

| Entidad JPA | Tabla | Clave primaria |
|---|---|---|
| `SalesNoteEntity` | `albfacca` | `@EmbeddedId SalesNoteEntityId` → `(CAN, EJEALB, NUMALB)` |
| `SalesNoteLineEntity` | `albfacli` | `@Id @GeneratedValue(IDENTITY) IDRECNO` |

La entidad de cabecera se descompone en **11 `@Embeddable`** por bloques: `id`,
`identification`, `billing`, `audit`, `dates`, `commercialConditions`, `shipping`,
`references`, `taxConfiguration`, `totals` y `foreignCurrency`. La de línea, en **6**:
`identification`, `headerData`, `item`, `pricing`, `logistics` y `traceability`.

La entidad de línea tiene además una navegación `@ManyToOne(fetch = LAZY)` a la cabecera,
construida con `@JoinColumn(..., insertable = false, updatable = false)`: es de **solo
lectura**, porque `CAN` / `EJEALB` / `NUMALB` son columnas escribibles que pertenecen al
`@Embedded` de identificación.

El canal es una **constante de integración** (`SalesNoteDefaults.CHANNEL = "B"`) y el
ejercicio se almacena **siempre con dos dígitos** (`toStoredExercise(exercise)` =
`value % 100`, ADR-037), tanto al escribir como al consultar.

### 6.2 Mapeo bidireccional — reparto de responsabilidades

```
  Datom (HTTP)                    Bridge (dominio)                 Wingest (SQL Server)
  ──────────────                  ─────────────────                ────────────────────
  Request DTO  ──map DTO→Domain──▶ SalesNote.create(...)  ──map────▶  albfacca   (cabecera)
                                       │  valida A1..A14              albfacli   (líneas)
                                       ▼
                                    SalesNote (inmutable)
                                       │
                                       │  tras escritura
                                       ▼
  Response DTO ◀──map Domain→DTO──  SalesNote ◀──relectura──  albfacca + albfacli
                                       │
                                       └── DocumentTotals.matches(releído)  → VERIFICACIÓN
```

| Sentido | Mapper | Ruta | Notas |
|---|---|---|---|
| **Entrada** (escritura) | `SalesNoteDtoMapper.toDomain(dto)` | `SalesNote.create(...)` | **Valida**. Único camino que puede fallar con `InvalidSalesNote*Exception` (→ 400) |
| **Salida** (lectura) | `SalesNoteEntityMapper.toDomain(entity)` | constructor canónico (bypass) | **No valida**. Sólo normaliza `null → List.of()` / `Optional.empty()` |
| **Post-guardado** | `SalesNoteEntityMapper.toDomain(entity)` | `DocumentTotals.matches(...)` | Contraste exacto; posición dependiente (R10) |
| **Escritura** | `SalesNoteEntityMapper.toEntity(...)` + `SalesNoteLineEntityMapper.toEntity(...)` | cabecera → líneas | Reconciliación por `NUMLIN` (§6.7) |

### 6.3 Mapeo de cabecera — "concepto de dominio ↔ columna física"

| Concepto | Columna | Origen del valor |
|---|---|---|
| Canal | `CAN` | **Constante** `SalesNoteDefaults.CHANNEL = "B"` |
| Ejercicio | `EJEALB` | `toStoredExercise(exercise)` = `value % 100` (ADR-037) |
| Número de albarán | `NUMALB` | `id.number().value()` |
| Código de cliente | `CODCLI` | `customer.code().value()` |
| Serie de facturación | `SERFAC` | `BillingSeriesColumnTranslator.toColumn(...)` — `1`/`2`/`3` (ADR-042) |
| Ejercicio de facturación | `EJEFAC` | **Constante** `0` |
| Número de factura | `NUMFAC` | **Constante** `0` — una nota nace *no facturada* (ADR-025) |
| Fecha de emisión | `FECALB` | `dates.issueDate()`, con repliegue a `orderDate` |
| Fecha de entrega | `FECENT` | `dates.deliveryDate()` |
| Fecha de pedido | `FECPED` | `dates.orderDate()` |
| Usuario | `CODUSU` | **Constante** `USER_CODE = "TML"` |
| Operario | `CODOPE` | **Constante** `OPERATOR_CODE = 0` |
| Semana | `SEMANA` | Semana ISO de la fecha de emisión, con repliegue a la de pedido |
| Flag de comunicación | `COMUNICA` | **Constante** `"0"` |
| Identificador técnico de venta | `IDVENTA` | **Contador** `IDVENTA` (ADR-026) |
| Referencia web | `WEBNUM` | Referencia web del documento, o `0` si no es numérica |
| Forma de pago | `FORPAG` | `PaymentMethodProjection.paymentMethodCode()` (ADR-028) |
| Tipo de facturación | `TIPFAC` | `BillingType` |
| Nº de pagos | `NUMPAG` | `paymentMethod.numberOfPayments()` |
| Intervalo de pago | `PRIPAG` / `ENTPAG` | `paymentMethod.intervalDays()` |
| Días de pago | `DIAPAG1` / `DIAPAG2` | `paymentMethod.paymentDays()` — Wingest admite **2** como máximo |
| Tarifa de cliente | `TARCLI` | **Constante** `0` |
| Agente comercial | `CODREP` | `AgentColumnTranslator.toColumn(...)`, con `NONE = 4` (ADR-027) |
| Referencia del pedido | `SUPED` | `references.orderReference()`, truncada a 30 |
| Observaciones públicas | `OBSERVA` | `observations.publicObservations()` |
| Observaciones internas | `OBSINT` | `observations.internalObservations()` |
| Nº de líneas | `ULTLIN` | `lines.size()` |
| Régimen fiscal | `REGIVA` | `VatRegime.code()` — tradujo por `VatRegimeColumnTranslator` (ADR-043) |
| Exención de IVA | `IVAOBS` | `TaxConfiguration.vatExemption()` |
| Tipos impositivos 1..4 | `TPCIVA1`..`TPCIVA4` | `DocumentVatRates`, por tramo (`SalesNoteVatTramos`) |
| Tipo impositivo 5 | `TPCIVA5` | ídem |
| Tipos de retención 1..4 | `TPCREC1`..`TPCREC4` | `Withholding.rate()` |
| Tipo de retención 5 | `TPCREC5` | ídem |
| Bases exentas 1..4 | `ESIMPBAS1`..`ESIMPBAS4` | Marcadores del bloque de exenciones |
| Divisa | `CODDIV` | `CurrencyColumnCodes` |
| Tipo de cambio | `ULTVAL` | `DocumentCurrency.exchangeRate()` |
| Base imponible por tramo 1..5 | `IMPBAS1`..`IMPBAS5` | `DocumentTotals.breakdown()`, agregado por tramo |
| Cuota de IVA por tramo 1..5 | `IMPIVA1`..`IMPIVA5` | ídem |
| Base de retención | `IMPBASIRPF` | `Withholding.base()` |
| Cuota de retención 1..5 | `IMPREC1`..`IMPREC5` | `Withholding.amount()` |
| Retención total | `IMPIRPF` | `totals.withholdingAmount()` |
| Tipo impositivo de la retención | `TANIRPF` | `Withholding.rate()` |
| Neto | `NETO` | `totals.taxableBase()` |
| Total del albarán | `TOTFAC` | `totals.total()` |
| Bloque de divisa extranjera | `TOTDIV`, `DESPRODIV`, `GASFINDIV`, `IMPPORDIV`, `PUNVERDIV`, `IMPIRPFDIV`, `IBIRPFDIV`, `IMPBASnDIV`, `IMPIVAnDIV`, `IMPRECnDIV` | `SalesNoteForeignCurrencyMapper` (conversión con `SalesNoteCurrencyConversion`) |

> **Los importes se escriben en la moneda base**, convertidos a la **escala de columna**
> de Wingest (6 decimales, ADR-054), mientras que el dominio conserva la escala 2.

> **Los días de pago tienen un techo físico.** `DIAPAG1` / `DIAPAG2` son `numeric(2,0)`
> y Wingest admite como máximo **2** días. La guarda vive en
> `WingestSalesNotePaymentDaysValidator` (`MAX_DIAPAG_WINGEST = 2`) y lanza
> `SalesNotePaymentDaysExceededException` → **422**, antes de escribir la columna.

### 6.4 Mapeo de línea — "concepto de dominio ↔ columna física"

| Concepto | Columna | Origen del valor |
|---|---|---|
| Identificador de fila | `IDRECNO` | **La base de datos** — `int IDENTITY` |
| Canal | `CAN` | **Constante** `"B"` — el de su cabecera |
| Ejercicio | `EJEALB` | `toStoredExercise(note.id().exercise())` |
| Número de albarán | `NUMALB` | `note.id().number().value()` |
| Número de línea | `NUMLIN` | `hierarchy.lineNumber()` — la clave de emparejamiento |
| Identificador de línea | `IDLINEA` | **Contador** `IDLINEA` (ADR-026) |
| Código de cliente | `CODCLI` | el de la cabecera |
| Usuario | `CODUSU` | **Constante** `"TML"` |
| Referencia del cliente | `NUMPEDCLI` | `references.customerOrderReference()` |
| Agente comercial | `CODREP` | `AgentColumnTranslator` (ADR-027) |
| Código de artículo | `CODART` | `sku()` |
| Descripción | `DESMOD` | `description()`, truncada a 100 |
| **Metadatos de jerarquía** | `COMENTAR` | `LineCommentCodec.encode(...)` — §6.5 |
| Cantidad | `CANPED` | `quantity()` a escala 6 |
| Cantidad servida | `CANSER` | `quantity()` a escala 6 — el mismo valor |
| Almacén | `CODALM` | **Constante** `""` |
| Precio | `PREVEN` | `pricing.unitPrice()` |
| Coste | `PRECOS` | `pricing.unitCost()` |
| Descuento | `TANDTO` | `pricing.discount()`, a escala 2 |
| Importe de línea | `SUBTOT` | `pricing.lineTotal()` |
| Neto de línea | `NETO` | `pricing.lineTotal()` |
| Tipo de IVA del artículo | `TIPIVAART` | `ProductVatTypeColumnTranslator.toColumn(...)` (ADR-042) |
| Números de serie | `SERIE` | `serialNumbers()` |
| Divisa extranjera de la línea | `PREDIV`, `SUBTOTDIV`, `PUNVERDIV` | conversión de la línea a divisa extranjera |
| Fechas de línea | `FECENT`, `FECCAD`, `FECGAR` | `warranty` (entrega / caducidad / garantía) |
| Ubicación | `UBICA` | — |
| Peso | `PESO` | `weight()` |

> **La jerarquía no tiene columna propia.** Ni `parentLineNumber` ni `isMainComponent`
> tienen columna: viajan codificados dentro de `COMENTAR` (§6.5), y la relectura los
> reconstruye.

### 6.5 La jerarquía de líneas dentro de `COMENTAR`

La columna `COMENTAR` de `albfacli` es el **campo libre** del ERP externo, y es donde el
bridge guarda la jerarquía de packs. El formato **real** no es un prefijo de texto: es un
**envoltorio JSON** escrito por `LineCommentCodec` (Jackson 3):

```json
{"role":"PACK_COMPONENT","parentLineNumber":3,"mainComponent":true}
```

| Campo JSON | Tipo | Origen |
|---|---|---|
| `role` | `LineRole.name()` | `STANDALONE`, `PACK_HEADER`, `PACK_COMPONENT`, `WORKSHOP_EXTENSION`, `WARRANTY_EXTENSION` |
| `parentLineNumber` | `int` o `null` | `hierarchy.parentLineNumber()` |
| `mainComponent` | `boolean` | `hierarchy.isMainComponent()` |

**Una línea sin información jerárquica escribe la cadena vacía.** Si el rol es
`STANDALONE`, no hay padre y no es componente principal, el codec escribe `""` y deja la
columna libre limpia para el usuario.

**La lectura es tolerante.** `LineCommentCodec.decode(...)` **nunca lanza**: un valor
que no es JSON, no es un objeto, o no se puede parsear devuelve `Optional.empty()`. Un
`role` desconocido, ausente o en blanco se interpreta como `STANDALONE`.

**La normalización es explícita.** `LineHierarchyMetadata.coherent(metadata, lineNumber)`
degrada a `STANDALONE` un rol de hijo sin padre, y descarta un padre cuyo número no es
menor que el de la línea; `isMainComponent` sólo sobrevive en un `PACK_COMPONENT`, y un
`PACK_HEADER` se queda siempre sin padre.

**Dos estrategias de rehidratación.** `LineHierarchyRehydrationResolver` decide **por
nota**, no por línea:

| Estrategia | Cuándo | Qué hace |
|---|---|---|
| `ModernJsonLineHierarchyStrategy` | **alguna** línea de la nota trae un envoltorio JSON | decodifica el envoltorio de cada línea |
| `LegacySkuReferenceLineHierarchyStrategy` | ninguna línea trae envoltorio | el padre se resuelve **cruzando líneas**: el `COMENTAR` de la hija contiene el `CODART` del padre |

En el formato legacy, la línea cuyo `COMENTAR` coincide con un `CODART` ya registrado se
convierte en `PACK_HEADER`, y sus hijas en `WORKSHOP_EXTENSION` con
`parentLineNumber` = el `NUMLIN` del padre; el resto queda como `STANDALONE`.

**El `lineNumber` correlativo.** En Wingest la numeración de línea es un correlativo
físico (`NUMLIN`); en el dominio, `LineNumber` es la **clave jerárquica estable**: de
ella dependen las invariantes A1–A9. El mapper escribe la línea con su
`hierarchy.lineNumber()` como `NUMLIN`, y la reconciliación posterior empareja por ese
mismo número (§6.7).

### 6.6 Los tres contadores (ADR-026)

El módulo de venta usa **las dos familias** de contadores de `newcontador`, y el
compilador impide mezclarlas porque son tipos distintos:

| Contador | Familia | Tipo | Clave | Cómo lo asigna el puente |
|---|---|---|---|---|
| `IDVENTA` | **Secuencia técnica** de Wingest | `TechnicalSequenceKey.forSalesId()` | `("ZZ", 99, "IDVENTA")` | `nextValue` → `increment` atómico. **No** lo conoce Datom, y **no** es idempotente |
| `NUMALBCLI` | **Contador de dominio** de Datom | `DomainCounterKey.forSalesNote(storedExercise)` | `("B", <ejercicio 2 dígitos>, "NUMALBCLI")` | `ensureAndAdvance` — sólo avanza si el número recibido es **mayor**. El puente **nunca** genera un `+1` |
| `IDLINEA` | **Secuencia técnica** de Wingest | `TechnicalSequenceKey.forLineId()` | `("ZZ", 99, "IDLINEA")` | `nextLineIds(count)` — reserva **un bloque** de identificadores en una única escritura atómica |

> **`IDVENTA` no es una señal de facturación.** Es un identificador técnico de Wingest;
> la señal de facturado es exclusivamente `NUMFAC > 0` (ADR-025).

### 6.7 Reconciliación de las líneas, creación y actualización

La actualización de una nota existente **no borra y reescribe** las líneas: las
**reconcilia por número de línea**.

```
entrantes:   [1, 2, 4]
almacenadas: [1, 2, 3]
                    ──► la 3 se elimina; la 4 es nueva y recibe un IDLINEA reservado
```

| Situación | Comportamiento |
|---|---|
| La línea sobrevive | Conserva su `IDRECNO` **y** su `IDLINEA`; sólo se reescribe su contenido |
| La línea desaparece | Se borra ella sola (`deleteAll` del subconjunto), nunca el bloque entero |
| La línea es nueva | Recibe un `IDLINEA` del bloque reservado |
| No hay líneas nuevas | **No se reserva ningún identificador** |

Y al final, el gateway **verifica** la reconciliación en lugar de asumirla: vuelve a
leer las líneas y compara las listas de `NUMLIN` ordenadas.

| | Creación | Actualización |
|---|---|---|
| Cuándo | la clave `(CAN, EJEALB, NUMALB)` no está en el ERP | la clave está |
| Contadores | consume `IDVENTA`, avanza `NUMALBCLI` y reserva el bloque de `IDLINEA` | **no toca `IDVENTA` ni `NUMALBCLI`** (salvo líneas nuevas, que reservan `IDLINEA`) |
| Cabecera | `saveAndFlush` — la cabecera debe existir antes que las líneas (FK) | `save` sobre la fila cargada: conserva `CAN`, `EJEALB`, `NUMALB`, `EJEFAC`, `NUMFAC` e `IDVENTA` |
| Líneas | inserción de todas | reconciliación por `NUMLIN` |
| Estado de facturación | se relee y se aborta con `SalesNoteAlreadyInvoicedException` si `NUMFAC > 0` | se relee y se aborta con `SalesNoteAlreadyInvoicedException` si `NUMFAC > 0` |

El gateway devuelve **el albarán rehidratado** (el estado que el ERP realmente tiene),
no la entrada: ese es el patrón de ADR-035.

**El borrado** (`DeleteSalesNoteUseCase` + `WingestSalesNoteGateway.delete`) sigue el
orden que exige la FK de `albfacli` → `albfacca`:

```
1. exists(id)            → si no existe: 404, sin tocar nada
2. isAlreadyInvoiced(id)  → si está facturada: 409
3. releer el estado de facturación DENTRO de la transacción de borrado
4. borrar las líneas  (deleteAll + flush)
5. borrar la cabecera
```

El paso 3 es la **revalidación** que exige RF-7c: entre la validación preliminar y el
borrado, la nota puede haberse facturado.

### 6.8 Concurrencia / versión y metadatos de sincronización

> **D-R15**: el versionado y los metadatos de sincronización **no** son dominio. Verificado: ni `@Version`, ni campo `version`, ni `lastSyncedAt`, ni `syncStatus` existen en `sales/**`.

**La versión no es dominio — es infraestructura (ADR-012).** El modelo de concurrencia que el proyecto ya tiene establecido es el **UPSERT por clave natural**:

- La clave natural del albarán es `(ejercicio, número)`.
- `JpaRepository.save()` = UPSERT; **no** hay `@Version` ni `@Lock` — el **invariante de caller único** (ADR-001 §2.2, el puente es stateless y Datom es el único escritor) hace innecesario el versionado optimista.
- Patrón de escritura: `save()` → **reload** → entidad/proyección (ADR-007 §3.8).

**Por qué no debe entrar en `SalesNote`.** El número de versión es un detalle del **almacenamiento relacional**; meterlo en el agregado lo convertiría en un VO de infraestructura. Si algún día hace falta:

- **Detección de conflicto**: `UPDATE ... WHERE ejercicio=? AND numero=? AND version=?` (afectadas = 0 → conflicto). Esto vive **íntegramente en el repositorio**.
- El **dominio** sigue siendo el mismo `SalesNote` inmutable; un conflicto se traduce a un error de aplicación, no a una excepción de dominio.
- Si el ERP externo ya tiene su propia columna de versión/concurrencia, es un valor **externo** que se lee, no que el dominio controle: entraría como parte de la proyección de infraestructura, igual que el estado facturado/no facturado.

**Los metadatos de sincronización tampoco son dominio.** La fecha/hora de sincronización que devuelve Wingest (RF-7, paso 4) la usa **Datom** para marcar su propio estado; el puente la **transporta** en la respuesta.

**Regla de diseño derivada**: el agregado `SalesNote` contiene **contenido de negocio**, nunca **estado de sincronización**. Si un VO de estado apareciera algún día, sería porque se ha decidido que "el albarán está sincronizado" es un hecho de negocio y no de integración — y entonces merece un ADR.

### 6.9 Casos de uso y contrato HTTP

`sales/note/application/ports/` contiene **dos** interfaces:

| Puerto | Métodos | Implementación | ¿Depende del vendor? |
|---|---|---|---|
| `ErpSalesNoteGateway` | `findNoteStatus`, `create`, `update`, `delete` | `WingestSalesNoteGateway` | **Sí** (`erp.adapter=wingest`) |
| `ErpSalesNoteAuditGateway` | `expectedSnapshot`, `findSnapshot`, `findSnapshotsBetween` | `WingestSalesNoteAuditGateway` | **Sí** (`erp.adapter=wingest`) |

A diferencia de `purchase`, el módulo de venta **no** declara puertos de referencia
propios: consume directamente las **APIs públicas** de los módulos dueños, desde la
capa `application` y sin atarse al selector de vendor (ADR-031, ADR-032, ADR-033):
`LocateCustomerUseCase` (`customer`), `LocateProductUseCase` (`catalog`) y
`LocatePaymentMethodUseCase` (`shared`).

Los cuatro casos de uso son **clases concretas** sin interfaz propia (ADR-059):

| Caso de uso | Puerto(s) de salida | Resultado |
|---|---|---|
| `SyncSalesNoteUseCase` | `ErpSalesNoteGateway` + `LocateCustomerUseCase` + `LocateProductUseCase` + `LocatePaymentMethodUseCase` | `SalesNoteDto` — el albarán **rehidratado** (ADR-035) |
| `DeleteSalesNoteUseCase` | `ErpSalesNoteGateway` | `void` — el controller responde **204** |
| `AuditSalesNoteUseCase` | `ErpSalesNoteAuditGateway` (vía `SalesNoteAuditor`) | `AuditResultDto` — el contrato canónico de `shared/application/audit/http/` (ADR-062) |
| `AuditSalesNoteBatchUseCase` | `ErpSalesNoteAuditGateway` (vía `SalesNoteAuditor`) | `AuditBatchResultDto` — el mismo contrato canónico (ADR-062) |

**El orden de las guardas del `sync`** es: facturación (409) → cliente (422) → forma de
pago (422) → producto (422) → crear o actualizar. Ninguna referencia inexistente deja
fila escrita: la comprobación es **anterior** al gateway.

**El vocabulario de errores** es el de las excepciones canónicas de
`shared/domain/exception/` (ADR-058), traducidas por el `@RestControllerAdvice` global
`shared/infrastructure/http/GlobalExceptionHandler`:

| Excepción | Base canónica | HTTP | `error` |
|---|---|---|---|
| `InvalidSalesNoteException` | `MalformedPayloadException` | 400 | `validation` |
| `InvalidSalesNoteValueException` | `MalformedPayloadException` | 400 | `validation` |
| `SalesNoteNotFoundException` | `NotFoundException` | 404 | `not_found` |
| `SalesNoteAlreadyInvoicedException` | `ConflictException` | 409 | `already_invoiced` |
| `SalesNoteCustomerNotFoundException` | `MissingReferenceException` | 422 | `customer_not_found` |
| `SalesNotePaymentMethodNotFoundException` | `MissingReferenceException` | 422 | `payment_method_not_found` |
| `SalesNoteProductNotFoundException` | `MissingReferenceException` | 422 | `product_not_found` |
| `InvalidObservationTextException` | `DomainException` | 422 | `validation` |
| `SalesNotePaymentDaysExceededException` | `DomainException` | 422 | `validation` |
| `SalesNotePaymentMethodLookupException` | `TechnicalFailureException` | 503 | `technical_error` |

Los tres controllers son **agnósticos del adaptador ERP activo** (ADR-064): no
llevan `@ConditionalOnProperty`, de modo que el endpoint no desaparece en
silencio del OpenAPI cuando cambia el adaptador. El cableado se garantiza por la
**inyección obligatoria por constructor** del caso de uso: sin adaptador no hay
caso de uso, y el arranque falla con `NoSuchBeanDefinitionException`.

| Método | Ruta | Éxito | Errores |
|---|---|---|---|
| `POST` | `/api/sales-notes/sync` | 200 `SalesNoteDto` (el albarán **rehidratado**) | 400 `validation` · 409 `already_invoiced` · 422 `customer_not_found` / `payment_method_not_found` / `product_not_found` / `validation` · 503 `technical_error` |
| `DELETE` | `/api/sales-notes/{exercise}/{number}` | 204 sin cuerpo | 400 `validation` · 404 `not_found` · 409 `already_invoiced` · 422 `validation` · 503 `technical_error` |
| `POST` | `/api/sales-notes/audit` | 200 `AuditResultDto` | 400 `validation` · 422 `validation` · 503 `technical_error` |
| `POST` | `/api/sales-notes/audit/batch` | 200 `AuditBatchResultDto` | 400 `validation` (rango invertido) · 422 `validation` · 503 `technical_error` |

Todos exigen `Bearer` token: sin él, **401**.

**La auditoría de consistencia** usa el motor **compartido** de
`shared/application/audit/` (`AuditSnapshot`, `AuditSnapshotComparator`, ADR-045), que
también usa `purchase`. El módulo `sales` aporta el **snapshot**: una proyección de
**56 columnas de cabecera** y **17 columnas de línea**, con claves **semánticas**
(`AuditColumnKey`). El lado esperado se construye con los **escritores reales** del ERP,
de modo que la comparación es exacta. La auditoría es de **solo lectura**: no escribe
ninguna fila y **no reserva ningún contador** (usa `ID_VENTA_DUMMY = 0L` e
`ID_LINEA_DUMMY = 0`). El rango del batch es **inclusivo por día** y la consulta es
**semiabierta** (`>= from` y `< toExclusive`), con el canal fijado a `CAN = 'B'`.

---

## 7. Algoritmo de construcción y validación del agregado

### 7.1 Secuencia completa de `SalesNote.create(...)`

```
ENTRADA: 14 argumentos (9 obligatorios + 4 opcionales/nullable + la lista de líneas)

 ── FASE 0: NORMALIZACIÓN DE ENTRADA ─────────────────────────────────
   noteLines       = (lines == null) ? List.of() : List.copyOf(lines)
   commercialAgent = normalizarAgente(commercialAgent)
                      null | value() null | value() blank  ⇒ Optional.empty()
                      (NUNCA lanza)

 ── FASE 1: OBLIGATORIEDAD DE CABECERA ───────────────────────────────
   requireNonNull(id)                → InvalidSalesNoteException("id")
   requireNonNull(series)             → InvalidSalesNoteException("series")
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

 ── FASE 4: CONTENIDO COMERCIAL MÍNIMO ───────────────────────────────
   requireAtLeastOneLine(noteLines):                                   [A13]
       noteLines.isEmpty()          ⇒ "must contain at least one line"

 ── FASE 5: SIGNO DE LA CANTIDAD ──────────────────────────────────────
   requireLineQuantitySigns(series, noteLines):                        [A14]
       series == RECTIFYING          → RETURN (el abono va en serie rectificativa)
       para cada línea L:
           L.quantity == null        → CONTINUE
           L.quantity.value().signum() < 0
                                      ⇒ "must not be negative because the billing
                                         series '<SERIE>' is not a rectifying series"

 ── FASE 6: JERARQUÍA DE LÍNEAS (A1..A9) ─────────────────────────────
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

 ── FASE 7: COHERENCIA DE DIVISA (LÍNEAS) ────────────────────────────
   requireLineCurrencies(noteLines, currency):                        [A10]
       para cada línea L:
           L.lineTotal == null          → CONTINUE (ausente, no discrepante)
           !currency.matches(L.lineTotal)
                                        → "must use the document currency '<X>'"

 ── FASE 8: PACK HEADER SIN IMPORTE ──────────────────────────────────
   requirePackHeaderTotals(noteLines):                                [A11]
       para cada línea L con role == PACK_HEADER:
           L.lineTotal != null && signum() != 0
                                        → "a pack header must have a zero line total"

 ── FASE 9: CUADRE LÍNEAS ↔ DESGLOSE ──────────────────────────────────
   requireTotalsCoherence(noteLines, totals, shippingDetails, currency):  [A12]
       (algoritmo completo en §4.4)

 ── FASE 10: CONSTRUCCIÓN ─────────────────────────────────────────────
   return new SalesNote(id, series, dates, references, customer,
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
4. **Contenido mínimo** (F4): O(1) — una nota sin líneas no tiene nada que cuadrar.
5. **Signo de la cantidad** (F5): O(n) sobre las líneas; depende de la serie, que ya es conocida.
6. **Jerarquía** (F6): O(n) con índice hash; detecta estructura rota antes de mirar importes.
7. **Divisa de líneas** (F7): O(n) sobre importes.
8. **Pack header** (F8): O(n), pero es un subcaso de F7 (se puede haber fusionado).
9. **Cuadre** (F9): O(n + m) con aritmética decimal; lo más caro, va al final porque sólo tiene sentido si todo lo anterior es coherente.

**Principio**: el agregador lanza **la primera** invariantes violada. No acumula errores. Esto mantiene el mensaje accionable (un `fieldName` + un `value` + un `reason`).

### 7.3 Los modos de fallo y quién los captura

| Modo | Origen | Captura |
|---|---|---|
| `InvalidSalesNoteException` | Obligatoriedad de cabecera o de VO | Mapper `DTO → Domain` → **400** `validation` con `fieldName` |
| `InvalidSalesNoteValueException` | Rango, formato o coherencia | Mapper `DTO → Domain` → **400** `validation` con `fieldName`/`value`/`reason` |
| `InvalidObservationTextException` | Texto de observación vacío | Mapper `DTO → Domain` → **422** `validation` |
| `NullPointerException` | Bypass con sub-VOs `null` | **No** — el bypass es tolerante por diseño; los delegadores de `SalesNoteLine` protegen `null` |

> **400, no 422.** `InvalidSalesNoteException` e `InvalidSalesNoteValueException`
> heredan de `MalformedPayloadException` (ADR-058): describen un **payload malformado**,
> no un invariante de negocio roto. El mapeo HTTP vive en el
> `@RestControllerAdvice` global `shared/infrastructure/http/GlobalExceptionHandler`
> (ADR-050), y ningún controller contiene un `try/catch`.

### 7.4 Qué **no** garantiza el bypass

El camino de bypass (constructor canónico) **no ejecuta ninguna** invariante. En particular:

| Invariante | ¿La garantiza el bypass? | Consecuencia |
|---|---|---|
| A1–A14 (jerarquía, packs, divisa, cuadre, signo, mínimo de líneas) | **No** | Un `SalesNote` hidratado puede tener una jerarquía inválida |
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
| **A13** | `a_note_without_lines_is_rejected`, `a_note_with_a_null_line_list_is_rejected`, `the_bypass_constructor_accepts_a_note_without_lines` | `SalesNoteLinesIntegrityTest` |
| **A14** | `a_main_document_rejects_a_line_with_a_negative_quantity`, `a_reverse_charge_document_rejects_a_line_with_a_negative_quantity`, `a_rectifying_document_accepts_a_line_with_a_negative_quantity`, `the_bypass_constructor_tolerates_a_line_with_a_negative_quantity` | `SalesNoteQuantitySignTest` |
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
| R9 | **ADR de la divisa del documento** | El invariante de coherencia de divisa y la regla "el euro es la moneda de referencia" **no** están aún en `docs/architecture/adr/`. | `sales-note-currency-support.md`, follow-up 1 |
| R10 | **Comparación posicional del desglose** | `matches(...)` compara posicionalmente: el mismo conjunto en otro orden se reporta como distinto. | `sales-note-totals-and-breakdown.md`, R3-2 |
| R11 | **`DocumentVatRates` por bypass puede sostener un `Map` mutable** | Sólo `create(...)` devuelve copia inmutable. | `sales-note-header-draft.md`, follow-up 2 |
| R12 | **Consistencia base/importe de IRPF** | `Withholding` no verifica `amount == base × rate`. Decisión deliberada (el importe redondeado del ERP puede no coincidir). | `sales-note-header-draft.md`, follow-up 1 |
| R13 | **`DocumentTotals.create` con `Amount.value() == null`** | Puede fallar con `NullPointerException` en vez de `InvalidSalesNoteValueException`. Inalcanzable por la vía validada, pero el bypass lo hace posible. | `sales-note-totals-and-breakdown.md`, R3-1 |
| R14 | **Reglas de orden entre fechas** | `DocumentDates` no impide que `issueDate` sea anterior a `orderDate`. Sin evidencia de negocio. | `sales-note-group-header-vos.md`, follow-up 1 |
| **R15** | **La serie rectificativa es la única que admite cantidades negativas** | A14 ata el signo de la cantidad a la serie. Un abono enviado en serie `MAIN` se rechaza con 400. | §5.2, A14 |
| **R16** | **El número de días de pago está limitado por Wingest a 2** | `DIAPAG1` / `DIAPAG2` son `numeric(2,0)`. La guarda `WingestSalesNotePaymentDaysValidator` lanza `SalesNotePaymentDaysExceededException` → 422. El dominio **no** conoce ese techo: es una restricción física del ERP. | §6.3 |
| **R17** | **El desglose de IVA se agrupa en 5 tramos físicos** | `SalesNoteVatTramos` mapea los 5 `ProductVatType` a los 5 tramos de `IMPBASn` / `IMPIVAn`. Si el ERP invirtiera el orden de los tramos, el mapeo dejaría de ser simétrico. | §6.3 |
| **R18** | **La jerarquía de líneas vive en una columna de texto libre** | `COMENTAR` es el único sitio donde cabe `role` + `parentLineNumber` + `mainComponent`. Una edición manual desde el ERP rompe la rehidratación; el resolver degrada a `STANDALONE` en lugar de fallar. | §6.5 |
| **R19** | **El formato legacy de `COMENTAR` se infiere por nota** | `LineHierarchyRehydrationResolver` decide la estrategia mirando **todas** las líneas de la nota. Una nota **mixta** se interpreta con la estrategia moderna, y la línea sin envoltorio pierde su jerarquía. | §6.5 |
| **R20** | **La auditoría compara 56 + 17 columnas, no el documento entero** | La superficie auditable es una **proyección**. Columnas no incluidas (p. ej. `CODALM`, `UBICA`) pueden divergir sin que la auditoría lo detecte. | §6.9 |
| **R21** | **El rango del batch se resuelve por fecha de emisión, no por ejercicio** | La consulta filtra por `FECALB` con ventana semiabierta y canal fijo `CAN = 'B'`. Un albarán con fecha de emisión fuera del rango no se audita aunque su ejercicio caiga dentro. | §6.9 |

### 8.2 Decisiones cerradas

| # | Decisión | Estado |
|---|---|---|
| **D-R15** | El ciclo de vida del documento y los metadatos de sincronización **no** entran en `SalesNote`. El dominio gobierna la **serie** (`BillingSeries`). | **CERRADA** (owner, 2026-10-29) — §0.2, §3.2, §6.8 |
| **D-R16** | La dirección de facturación **no** entra en `sales/note`. `ShippingDetails.deliveryAddress` es la única dirección del documento. | **CERRADA** (owner, 2026-10-29) — §0.2, §2.5, §2.9, §6.3 |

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
│   ├── SalesNote.java              raíz del agregado (14 campos, invariantes A1..A14)
│   └── SalesNoteLine.java          entidad interna de línea (11 componentes)
├── exception/
│   ├── InvalidSalesNoteException.java
│   ├── InvalidSalesNoteValueException.java
│   └── InvalidObservationTextException.java
└── valueobjects/                   VOs propios del subdominio
    BatchNumber, BillingSeries, Carrier, DocumentCurrency, DocumentDates,
    DocumentObservations, DocumentTotals, DocumentVatRates, LineBatchAllocation,
    LineCommercialPricing, LineDescription, LineDiscount, LineHierarchy, LineNumber,
    LineRole, LineTaxInfo, NoteNumber, NoteReference, ObservationText, PackageCount,
    Quantity, References, SalesCustomer, SalesNoteId, SerialNumber, ShippingDetails,
    TaxConfiguration, Tracking, VatBreakdownLine, VatExemption, VatRate,
    WarrantyCoverage, WarrantyType, Weight, Withholding
```

**VOs compartidos utilizados** (`shared/domain/valueobjects/`):

```
address/Address            fiscal/Exercise         fiscal/IntrastatCode
identity/Code              identity/ProductSku     money/Amount
money/Currency             money/DecimalScales     money/ExchangeRate
name/AgentName             name/TradeName          payment/BillingType
payment/PaymentMethod      payment/PaymentMethodName
shipping/ShippingServiceName  shipping/TransportType
tax/ProductVatType         tax/VatRegime            tax/WithholdingRate
temporal/Date
```

**Puertos** (`sales/src/main/java/com/digalco/erp/sales/note/application/ports/`):

```
ErpSalesNoteGateway.java        findNoteStatus · create · update · delete
ErpSalesNoteAuditGateway.java   expectedSnapshot · findSnapshot · findSnapshotsBetween
```

**ADRs que gobiernan este módulo** (`docs/architecture/adr/`):

```
ADR-001-patrón-comunicacion-persistencia-bridge-erp.md      (puente stateless)
ADR-007-two-path-vo-construction.md                          (doble vía de construcción)
ADR-009-politica-truncado-campos-sync-erp.md                 (truncado round-trip vs derivado)
ADR-012-jpa-upsert-natural-pk.md                             (UPSERT por clave natural)
ADR-024-english-only-codebase-language-convention.md         (idioma del código)
ADR-025-estado-facturacion-albaranes-wingest.md              (NUMFAC > 0 significa facturado)
ADR-026-dualidad-contadores-wingest.md                       (las dos familias de contadores)
ADR-027-unificacion-agente-comercial-codrep.md               (el catálogo CODREP y su NONE = 4)
ADR-029-reserva-bloque-idlinea-reconciliacion-lineas-albaran.md  (reserva de IDLINEA y reconciliación)
ADR-031-verificacion-existencia-cliente-antes-de-persistir-albaran.md  (guarda de cliente)
ADR-032-verificacion-existencia-forma-pago-antes-de-persistir-albaran.md  (guarda de forma de pago)
ADR-033-verificacion-existencia-articulo-antes-de-persistir-albaran.md  (guarda de artículo)
ADR-034-persistencia-jerarquia-lineas-albaran-comentar.md     (la jerarquía en COMENTAR)
ADR-035-respuesta-sincronizacion-albaran-rehidratado.md      (el sync devuelve la nota rehidratada)
ADR-036-eliminacion-albaran-venta-wingest.md                  (RF-7c: el borrado)
ADR-037-notacion-ejercicio-fiscal-wingest.md                 (el ejercicio se almacena con 2 dígitos)
ADR-039-identidad-agregado-sales-note.md                     (la identidad es (exercise, number))
ADR-040-auditoria-consistencia-albaran-venta-wingest.md       (RF-7d: la auditoría)
ADR-042-decouple-wire-contracts-from-wingest-physical-codes.md  (los códigos físicos viven en el traductor)
ADR-043-vat-regime-value-object-y-traductor-canonico.md      (el régimen fiscal y su traductor)
ADR-045-auditoria-consistencia-albaran-compra-wingest.md     (motor de auditoría compartido)
ADR-046-auditoria-por-lotes-albaran-compra-wingest.md        (RF-7d batch)
ADR-050-http-error-contract-standardization.md               (el contrato HTTP uniforme)
ADR-052-controller-publication-by-erp-adapter.md             (publicación por @ConditionalOnProperty, enmendada por ADR-064)
ADR-053-identidad-albaran-venta-vo-y-invariantes-del-agregado.md  (la identidad es el VO SalesNoteId)
ADR-054-politica-escala-redondeo-monetario.md                (escalas, redondeo, importes no negativos)
ADR-056-clasificacion-canonica-fallos-sql-wingest.md         (503 technical_error)
ADR-058-taxonomia-canonica-de-excepciones-y-contrato-http-global.md  (400 / 422 / 404 / 409 / 503)
ADR-059-convencion-de-casos-de-uso-sin-interfaces-ficticias.md  (casos de uso como clases concretas)
ADR-060-convencion-nombres-mappers-y-traductores.md         (vocabulario de nombres de los mappers)
ADR-061-contrato-fechas-en-formato-espanol-en-el-borde-rest.md  (fechas dd-MM-yyyy en el borde REST)
ADR-062-contrato-http-canonico-de-auditoria-compartido.md  (el contrato HTTP de auditoría, compartido con purchase)
ADR-064-controladores-agnosticos-al-adaptador-erp.md       (los controllers son agnósticos al adaptador ERP activo)
```
