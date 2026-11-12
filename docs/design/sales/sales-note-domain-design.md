# Modelo de dominio del albarán de venta (`SalesNote`)

| Campo | Valor |
|---|---|
| **Módulo** | `sales` — subdominio `note` |
| **Agregado** | `com.digalco.erp.sales.note.domain.entities.SalesNote` |
| **Requisito** | RF-7 (sincronización del albarán de venta), RF-7b / RF-7c (validación y borrado) |
| **Paquete** | `com.digalco.erp.sales.note.domain` |
| **Estado** | Dominio implementado y verificado. La capa `infrastructure/` **no existe** (ver §6, marcado como *propuesta*). |
| **Idioma** | prosa en castellano; identificadores, literales y mensajes en inglés (ADR-024) |
| **Diagramas** | [`sales-note-overview.svg`](sales-note-overview.svg) · [`sales-note-header.svg`](sales-note-header.svg) · [`sales-note-lines.svg`](sales-note-lines.svg) |
| **Documentos relacionados** | [`sales-note-aggregate-root-spec.md`](sales-note-aggregate-root-spec.md) (spec normativa de la raíz) · [`sales-note-postman-payloads.md`](sales-note-postman-payloads.md) (catálogo de payloads de prueba verificados) |

---

## 0. Diagramas

El modelo se documenta en **tres diagramas complementarios**, cada uno con un foco
propio. Ninguno de los tres duplica a los otros: entre los cubren completo.

| Diagrama | Foco | Qué muestra |
|---|---|---|
| [`sales-note-overview.svg`](sales-note-overview.svg) | **Estructural / alto nivel** | La forma del agregado sin ruido visual: `SalesNote` (raíz), `SalesNoteLine` (entidad interna) y los value objects estructurantes (`SalesNoteId`, `DocumentDates`, `SalesCustomer`, `DocumentTotals`, `LineHierarchy`, `LineCommercialPricing`), con sus relaciones de composición y multiplicidades. La identidad es el VO tipado `SalesNoteId` (`exercise` + `number`); la serie de facturación es un atributo, no parte de la identidad (ADR-053). Atributos y tipos de cada caja, **sin métodos**. |
| [`sales-note-header.svg`](sales-note-header.svg) | **Detalle de cabecera y totales** | La cabecera del documento y sus value objects satélite con atributos y tipos: identificación (`Exercise`, `BillingSeries`, `NoteNumber`), `DocumentDates`, `References`, `AgentName` (opcional), `SalesCustomer`, `DocumentCurrency` + `ExchangeRate`, `PaymentMethod` / `BillingType`, `DocumentObservations`, `ShippingDetails` (portes), `TaxConfiguration`, `DocumentTotals` y su desglose `VatBreakdownLine` (`0..*`: el desglose puede estar vacío cuando el documento no tiene líneas imponibles). |
| [`sales-note-lines.svg`](sales-note-lines.svg) | **Detalle de líneas y trazabilidad** | `SalesNoteLine` con sus 11 atributos, la jerarquía (`LineHierarchy`, `LineNumber`, `LineRole`), la clasificación del producto (`ProductSku`, `LineDescription`, `Weight`, `IntrastatCode`), `Quantity` con soporte de signo, `WarrantyCoverage` / `WarrantyType`, la valoración comercial (`LineCommercialPricing`, `LineDiscount`, `LineDiscountKind`), la calificación fiscal (`LineTaxInfo`, `ProductVatType`, `VatRate`) y la trazabilidad (`SerialNumber`, `BatchNumber`, `LineBatchAllocation`), con las notas de exclusión mutua, restricción por rol, reglas de signo en abonos y las invariantes de agregación sobre las líneas (A1–A12). |

> **Nota terminológica.** El diagrama de cabecera rotula el grupo de identificación
> como *DocumentIdentifier* y el de líneas como *ProductDetails*, pero **ninguno de los
> dos existe como value object en el código**: la identificación la componen
> `Exercise` + `BillingSeries` + `NoteNumber`, y la clasificación del producto son
> cuatro value objects independientes (`ProductSku`, `LineDescription`, `Weight`,
> `IntrastatCode`). Los rótulos son agrupadores visuales, no tipos.
>
> **Identidad frente a atributos.** Los tres value objects de la identificación están
> en la cabecera, pero **sólo `Exercise` + `NoteNumber` son la identidad** del
> documento (§1.7, ADR-039): `BillingSeries` es un atributo ordinario de la fila,
> nunca parte de su identidad.

---

## 1. Visión general y propósito

### 1.1 Qué es el albarán de venta

El **albarán de venta** (*sales delivery note*) es el documento que viaja desde el ERP
operativo (**Datom**, fuente de verdad) hacia el ERP externo de facturación y
contabilidad (**Wingest**). Datom lo crea y lo actualiza; el puente lo transporta y lo
materializa en Wingest para que pueda ser facturado allí. En Wingest el albarán es la
puerta de entrada a la facturación: cuando una factura se emite, el albarán pasa a
estado *facturado* y deja de ser editable.

En el modelo de dominio, el albarán **es** el agregado `SalesNote`. No existe una
entidad `SalesNoteHeader` separada: la cabecera y sus líneas forman una única unidad
consistente por construcción, tal y como se decidió en
`odd/tasks/sales-note-header-draft.md` ("Nombrarla `SalesNoteHeader` obligaría a
renombrar al llegar las líneas").

### 1.2 Por qué es un *aggregate root*

`SalesNote` es la raíz de agregación por razones estructurales, no estilísticas:

| Motivo | Consecuencia en el código |
|---|---|
| La **identidad** del albarán es la clave natural `(exercise, number)` y vive en la cabecera. | `SalesNote.equals`/`hashCode` se apoyan **sólo** en esa pareja (§1.7). |
| La **integridad fiscal** sólo puede evaluarse con la cabecera y las líneas a la vez: la base imponible del desglose debe explicar la suma de los `lineTotal` agrupados por tipo de IVA (A12). | La comprobación vive en `SalesNote.requireTotalsCoherence`, no en `DocumentTotals`. |
| La **integridad de la jerarquía de packs** es una regla *entre* líneas (cabecera de pack ↔ componentes ↔ padre). | Las invariantes A1–A9 viven en `SalesNote.requireLineHierarchy` / `requirePacks`. |
| La **coherencia de divisa** es transversal: la divisa de la cabecera debe ser la de *todos* los importes, incluidos los de las líneas. | `SalesNote.requireLineCurrencies` + `requireTotalsCurrency` + `requireDocumentCurrency`. |

`SalesNoteLine` es, por tanto, una **entidad dependiente** (no tiene identidad propia
fuera de su cabecera): sus invariantes se evalúan dentro del agregado, y su ciclo de
vida está subordinado al de la cabecera.

### 1.3 Flujo Datom ↔ Wingest (RF-7)

El requisito RF-7 (`docs/requirements/SPEC.md` §RF-7) define el flujo así:

1. Cuando Datom guarda o actualiza un albarán, el ERP externo **primero valida su
   estado** en Wingest.
2. El ERP devuelve el estado del albarán en Wingest (**facturado / no facturado**) y, si
   está facturado, su total actual.
3. Si el albarán **no** está facturado, el ERP lo **busca por Ejercicio + Número**:
   - si existe, lo **actualiza**;
   - si no existe, lo **crea**.
4. Si la sincronización tiene éxito, el ERP devuelve la fecha y hora de sincronización;
   Datom actualiza el albarán a estado "Sincronizado".
5. Si la sincronización falla, el ERP devuelve el motivo; Datom actualiza su estado
   local en consecuencia.

La lectura del estado en Wingest (facturado / no facturado) **no** pertenece al
dominio: es una consulta de infraestructura. Lo que sí pertenece al dominio es el
conjunto de invariantes que debe cumplirse para que el documento sea aceptable, y el
patrón de contraste `DocumentTotals.matches(...)` que permite comprobar, tras
guardar, que lo releído de Wingest coincide **exactamente** con lo recibido de Datom.

> **Estado actual**: este documento describe el **dominio**. El puerto
> `sales/src/main/java/com/digalco/erp/sales/note/application/ports/ErpSalesNoteGateway.java`
> existe pero **está vacío** (no declara ningún método), y `sales/note/infrastructure/`
> sólo contiene directorios `.gitkeep`. Los pasos 1–5 del flujo todavía **no** están
> implementados.

### 1.4 Responsabilidades del agregado

| Responsabilidad | Cómo la ejerce el agregado |
|---|---|
| **Integridad fiscal** — cuadre al céntimo entre líneas y cabecera | A12 (`requireTotalsCoherence`) + aritmética de `DocumentTotals.create` (§3.2) |
| **Integridad de la jerarquía de packs** | A1–A9 (`requireLineHierarchy`, `requirePacks`) |
| **Integridad de la trazabilidad** (seriales / lotes) | `SalesNoteLine.create` → `requireTraceabilityRules` (§4.6) |
| **Coherencia de divisa** | A10 + `requireTotalsCurrency` + `requireDocumentCurrency` |
| **Aislamiento del dominio** | `domain/` no importa nada de `application/` ni de `infrastructure/`; es Java puro, sin Spring ni JPA |

### 1.5 Frontera del agregado: qué **no** es responsabilidad suya

| No es responsabilidad del dominio | Dónde vive (o dónde viviría) |
|---|---|
| **Persistencia** (guardar, leer, mapear a filas del ERP) | `sales/note/infrastructure/` — hoy inexistente |
| **Transporte HTTP** (DTO, controller, anotaciones Swagger) | `sales/note/application/dto/` y `sales/note/infrastructure/http/controller/` — hoy vacíos |
| **Traducción de columnas Wingest** (nombres físicos, `char(N)` con padding, tipos SQL) | el mapper `Entity → Domain` / `Domain → Entity` de `infrastructure/` |
| **Resolución de IVA por código de régimen fiscal** (`R3`, `R4`, … → exento) | el adaptador. El dominio recibe la exención **como dato** (`VatExemption`), nunca la deriva del régimen. Ver el comentario de `TaxConfiguration.rateFor` y el follow-up 5 de `odd/tasks/sales-note-header-draft.md`. |
| **Cálculo de importes desde cero** | el dominio **recibe** la foto ya liquidada de Datom y actúa como custodio de la coherencia aritmética. No recalcula bases ni cuotas: sólo las contrasta. |
| **Búsqueda por Ejercicio + Número en Wingest** | el puerto `ErpSalesNoteGateway` y su adaptador |

### 1.6 Convenciones de construcción (ADR-007)

Todos los value objects y las dos entidades del subdominio exponen **dos caminos de
construcción**, conforme a
[`ADR-007`](../../../docs/architecture/adr/ADR-007-two-path-vo-construction.md):

| Camino | Comportamiento | Quién lo usa |
|---|---|---|
| **Constructor canónico público con cuerpo vacío** | *Bypass*. Sin validación ni normalización: devuelve los argumentos tal cual, incluidos `null`. | El mapper `Entity → Domain` (hidratación desde Wingest) y las rutas internas ya validadas. |
| **Factoría `create(...)`** | Valida todas las invariantes y lanza `InvalidSalesNoteException` / `InvalidSalesNoteValueException`. | El mapper `DTO → Domain` (entrada desde Datom vía HTTP). |

**Por qué existen dos caminos.** El puente es *stateless* (ADR-001 §2.2): no tiene
esquema propio, y el único estado persistente que lee es el del ERP externo. Ese estado
es **histórico**: una fila escrita hace años con una regla que hoy ya no se valida debe
seguir siendo **legible**. Si el constructor canónico revalidase, la lectura de una fila
legacy reventaría con un `500` en lugar de devolver un DTO con el dato crudo. La
doble vía hace que el camino de **escritura** sea estricto y el de **lectura** sea
relajado *por diseño*.

**Qué garantiza cada uno**:

- El bypass **no garantiza nada**. Un `SalesNote` construido con `new SalesNote(...)`
  puede tener `lines == null` (normalizado a `List.of()`), `commercialAgent == null`
  (normalizado a `Optional.empty()`), `intrastatCode == null` (normalizado a
  `Optional.empty()`) o sub-VOs `null`. Por eso los **accesores delegados** de
  `SalesNoteLine` toleran `null` (§4.7).
- `create(...)` garantiza todas las invariantes del objeto **y** las del agregado
  (A1–A12 y las de cabecera).

**Contrapartida documentada**: hay invariantes que **sólo** se garantizan por la vía
validada. Un `SalesNoteLine` con rol de hijo y sin padre, construida por el constructor
canónico, **no** la viola (el VO `LineHierarchy.create` sí la viola). Ver §5.4.

### 1.7 Identidad natural

La identidad del agregado es la pareja:

```
(Exercise exercise, NoteNumber number)
```

equivalente al "Year + Number" de RF-7 y, a la vez, la clave real del ERP externo
`(CAN, EJEALB, NUMALB)`: canal fijo, ejercicio y número. La serie de facturación
(`SERFAC`) es un atributo ordinario de la fila, nunca parte de su identidad. En
consecuencia, un albarán rectificativo que comparte ejercicio y número con otro
existente es **el mismo documento** y lo sustituye, tal y como ya ocurría en la capa
de persistencia, cuya clave tampoco incluye la serie.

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

El resto de los campos —cliente, totales, líneas, agente comercial— son **estado**, no
identidad. Dos albaranes con la misma clave de negocio son el mismo albarán, aunque su
contenido difiera; ése es precisamente el caso que la sincronización debe resolver
(¿actualizar o crear?).

### 1.8 Tabla resumen de los value objects

#### VOs de cabecera (propios del subdominio `note`)

| VO | Componentes | Rol |
|---|---|---|
| `BillingSeries` | enum sin miembros — el token de wire es el nombre de la constante | Serie de facturación: `MAIN`, `RECTIFYING`, `REVERSE_CHARGE` |
| `NoteNumber` | `value` (`int`) | Número de albarán, > 0 |
| `DocumentDates` | `issueDate`, `deliveryDate`, `orderDate` (`Date`) | Fechas del documento; sólo `orderDate` es obligatoria |
| `References` | `orderReference`, `customerOrderReference`, `webOrderReference` (`NoteReference`) | Referencias externas; las tres opcionales |
| `NoteReference` | `value` (`String`) | Referencia no vacía |
| `SalesCustomer` | `code` (`Code`), `tradeName` (`TradeName`) | Cliente del albarán (desacoplado de `Customer`) |
| `DocumentCurrency` | `currency` (`Currency`), `exchangeRate` (`ExchangeRate`) | Divisa del documento + tipo de cambio oficial |
| `DocumentObservations` | `publicObservations`, `internalObservations` (`ObservationText`) | Observaciones del documento |
| `ShippingDetails` | `transportType`, `deliveryAddress`, `carrier`, `packageCount`, `weight`, `tracking`, `freightCost` | Logística y portes |
| `Carrier` | `code` (`Code`), `name` (`ShippingServiceName`) | Transportista |
| `PackageCount` | `value` (`int`) | Número de bultos, > 0 |
| `Weight` | `kilograms` (`BigDecimal`) | Peso en kilogramos, ≥ 0, escala 3 |
| `Tracking` | `code`, `url` (`String`) | Seguimiento del envío |
| `TaxConfiguration` | `vatRegime`, `vatExemption`, `documentVatRates`, `withholding` | Configuración fiscal del documento |
| `VatExemption` | — enum (`NONE`, `EXEMPT`) | Exención de IVA |
| `DocumentVatRates` | `rates` (`Map<ProductVatType, VatRate>`) | Tipos de IVA aplicables al documento |
| `VatRate` | `value` (`BigDecimal`) | Tipo impositivo, 0..100, escala 2 |
| `Withholding` | `rate` (`WithholdingRate`), `base` (`Amount`), `amount` (`Amount`) | Retención de IRPF |
| `DocumentTotals` | `taxableBase`, `taxAmount`, `withholdingAmount`, `total`, `breakdown` | Foto liquidada del documento |
| `VatBreakdownLine` | `vatType`, `percentage`, `taxableBase`, `taxAmount`, `totalAmount` | Línea del desglose de IVA |

#### VOs de línea

| VO | Componentes | Rol |
|---|---|---|
| `LineNumber` | `value` (`int`) | Número de línea, > 0, `Comparable` |
| `LineRole` | — enum | `STANDALONE`, `PACK_HEADER`, `PACK_COMPONENT`, `WORKSHOP_EXTENSION`, `WARRANTY_EXTENSION` |
| `LineHierarchy` | `lineNumber`, `role`, `parentLineNumber`, `isMainComponent` | Posición jerárquica de la línea |
| `LineDescription` | `value` (`String`) | Descripción de la línea, máx. 250 |
| `Quantity` | `value` (`BigDecimal`) | Cantidad, escala 3, ≠ 0, admite negativos |
| `IntrastatCode` (shared) | `value` (`String`) | Código Intrastat / partida arancelaria, máx. 12 (**provisional**), saneado |
| `WarrantyCoverage` | `type` (`WarrantyType`), `days` (`int`) | Cobertura de garantía |
| `WarrantyType` | — enum | `NONE`, `STANDARD`, `RETURN_PERIOD`, `EXTENDED`, `IN_SITU` |
| `LineDiscount` | `kind` (`LineDiscountKind`), `percentageSteps`, `fixedAmount` | Descuento de línea |
| `LineCommercialPricing` | `unitCost`, `unitPrice`, `discount`, `lineTotal` | Valoración comercial de la línea |
| `LineTaxInfo` | `vatType` (`ProductVatType`), `vatRate` (`VatRate`) | Calificación fiscal de la línea |
| `SerialNumber` | `value` (`String`) | Número de serie unitario |
| `BatchNumber` | `value` (`String`) | Número de lote |
| `LineBatchAllocation` | `batchNumber` (`BatchNumber`), `quantity` (`Quantity`) | Asignación de cantidad a un lote |

#### VOs compartidos (`shared/domain/valueobjects/`)

| VO | Componentes | Rol en el albarán |
|---|---|---|
| `fiscal/Exercise` | `value` (`int`) | Ejercicio fiscal escrito con 2 o 4 dígitos; Wingest lo almacena con dos dígitos (ADR-037) |
| `money/Amount` | `value` (`BigDecimal`), `currency` (`Currency`) | Importe monetario, escala 2, **no negativo** |
| `money/Currency` | — enum (`EUR`, `GBP`, `USD`) | Divisa |
| `money/ExchangeRate` | `rate` (`BigDecimal`) | Tipo de cambio oficial frente al euro |
| `tax/ProductVatType` | enum sin miembros — el token de wire es el nombre de la constante | Categoría de IVA: `STANDARD`, `REDUCED`, `SUPER_REDUCED`, `SPECIAL`, `SUPER_REDUCED_SPECIAL` |
| `tax/VatRegime` | `code` (`String`) | Régimen fiscal (`[A-Z0-9]{2}`) |
| `tax/WithholdingRate` | `value` (`BigDecimal`) | Tipo de retención de IRPF |
| `name/AgentName` | `value` (`String`) | Nombre del agente comercial |
| `name/TradeName` | `value` (`String`) | Nombre comercial del cliente |
| `identity/Code` | `value` (`int`) | Código numérico (cliente, transportista) |
| `identity/ProductSku` | `value` (`String`) | SKU del producto, máx. 20 |
| `payment/PaymentMethod` | `paymentMethod`, `paymentDays`, `intervalDays`, `numberOfPayments` | Forma de pago |
| `payment/BillingType` | — enum | Periodicidad: `DAILY`, `WEEKLY`, `MONTHLY`, `DEPOSIT30` |
| `shipping/TransportType` | — enum | `PAID`, `DUE` — portes pagados / a portes |
| `shipping/ShippingServiceName` | `value` (`String`) | Nombre del transportista |
| `text/ObservationText` | `value` (`String`) | Texto de observación |
| `temporal/Date` | `value` (`LocalDate`) | Fecha (formato `dd-MM-yyyy`) |
| `address/Address` | `streetType`, `streetName`, `streetNumber`, `floor`, `apartment`, `city`, `postalCode`, `province`, `country` | Dirección de entrega |

### 1.9 Excepciones de dominio

Dos clases en `sales/.../note/domain/exception/`, ambas heredando de
`com.digalco.erp.shared.domain.exception.DomainException`:

| Excepción | Constructor | Semántica |
|---|---|---|
| `InvalidSalesNoteException` | `(String fieldName)` | Violación de **obligatoriedad**: el campo no puede ser `null`. Mensaje: `Invalid sales note: '<fieldName>' must not be null`. Expone `fieldName()`. |
| `InvalidSalesNoteValueException` | `(String fieldName, String value, String reason)` | Violación de **rango, formato o coherencia**. Mensaje: `Invalid sales note: '<fieldName>' value '<value>': <reason>`. Expone `fieldName()`, `value()`, `reason()`. |

El detalle del `fieldName` no es decorativo: es lo que permite al mapper y al caso de uso
saber **qué** campo del documento falló, sin parsear el mensaje.

---

## 2. Estructura y anatomía de la cabecera

`SalesNote` tiene **15 campos** y expone un accessor por cada uno:

```java
public final class SalesNote {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final Exercise exercise;
    private final BillingSeries series;
    private final NoteNumber number;
    private final DocumentDates dates;
    private final References references;
    private final SalesCustomer customer;
    private final Optional<AgentName> commercialAgent;
    private final PaymentMethod paymentMethod;
    private final BillingType billingType;
    private final TaxConfiguration taxConfiguration;
    private final DocumentTotals totals;
    private final ShippingDetails shippingDetails;
    private final DocumentObservations observations;
    private final DocumentCurrency currency;
    private final List<SalesNoteLine> lines;
```

Los **obligatorios** en `SalesNote.create(...)` son: `exercise`, `series`, `number`,
`dates`, `references`, `observations`, `customer`, `taxConfiguration`, `currency` y
`totals`. Los **opcionales** son: `commercialAgent` (nullable), `paymentMethod`,
`billingType` y `shippingDetails`.

### 2.1 Identificación

**No existe un VO `DocumentIdentifier`.** La identificación se compone de tres value
objects independientes:

| Pieza | Tipo | Regla | Validada por |
|---|---|---|---|
| `Exercise` | `shared/.../fiscal/Exercise` | `int` con 2 o 4 dígitos (la forma de 2 dígitos la normaliza la infraestructura) | `Exercise.create` (`InvalidExerciseException`) |
| `BillingSeries` | enum propio `note` | token de wire `MAIN`, `RECTIFYING` o `REVERSE_CHARGE` | `SalesNoteDtoMapper.enumValue` |
| `NoteNumber` | `note` | `int` > 0 | `NoteNumber.create` |

`BillingSeries` sigue el patrón de `ProductVatType` tras ADR-042: el token de wire es el
nombre de la constante y el enum no lleva ningún código físico.

```java
public enum BillingSeries {

    MAIN,
    RECTIFYING,
    REVERSE_CHARGE
}
```

El entero físico de la columna `SERFAC` (`1`, `2`, `3`) lo traduce
`BillingSeriesColumnTranslator` (`sales/.../infrastructure/erp/wingest/mapper/billing/`),
que es su único propietario.

- `BillingSeriesColumnTranslator.toDomain(Integer)` devuelve `Optional.empty()` para un código desconocido.
- Un token de wire desconocido lanza `InvalidSalesNoteValueException("series", …, "unknown value")`.

`NoteNumber` es un `record` simple con un único invariante (`value > 0`).

**Consecuencia para la identidad**: `equals`/`hashCode` de `SalesNote` usan la pareja
`(exercise, number)` y sólo esa pareja (§1.7). Una diferencia en `dates`, `customer`,
`totals` o `lines` no altera la identidad del albarán.

### 2.2 Fechas — `DocumentDates`

`record DocumentDates(Date issueDate, Date deliveryDate, Date orderDate)`

- `issueDate` — fecha de emisión (opcional).
- `deliveryDate` — fecha de entrega (opcional).
- `orderDate` — fecha del pedido (**obligatoria**).

`DocumentDates.create(...)` lanza `InvalidSalesNoteException("dates.orderDate")` si
`orderDate` es `null`. **No hay reglas de orden entre fechas**: nada impide que
`issueDate` sea anterior a `orderDate`. Es un follow-up abierto
(`odd/tasks/sales-note-group-header-vos.md`, follow-up 1) porque no hay evidencia de
negocio para afirmarlo.

El tipo `Date` es el VO de `shared/.../temporal/`, que envuelve un `LocalDate` y
formatea en `dd-MM-yyyy`. El dominio **nunca** usa tipos JDK de fecha en crudo.

### 2.3 Referencias — `References`

`record References(NoteReference orderReference, NoteReference customerOrderReference, NoteReference webOrderReference)`

Las tres son opcionales y todas son del mismo tipo `NoteReference` (texto no vacío).
`References.empty()` devuelve la constante inmutable "sin referencias"; no es un alias
del bypass (ADR-007 prohíbe los `fromStorage`/`rehydrate`/`unsafe`): `empty()` expresa
un **estado de negocio**, no una vía de hidratación.

| Referencia | Significado |
|---|---|
| `orderReference` | Orden de Datom |
| `customerOrderReference` | Orden del cliente |
| `webOrderReference` | Pedido web |

### 2.4 Agente comercial

Campo: `private final Optional<AgentName> commercialAgent;` (VO `shared/.../name/AgentName`).

| Superficie | Tipo | Nota |
|---|---|---|
| Constructor canónico (bypass) | `Optional<AgentName>` | Acepta `null` y lo normaliza a `Optional.empty()` |
| Factoría `create(...)` | `AgentName` (nullable) | `null` significa "sin agente" |
| Accessor | `Optional<AgentName> commercialAgent()` | Nunca devuelve `null` |

`create(...)` **normaliza, no rechaza**:

- `null` → `Optional.empty()`.
- Instancia con `value()` `null` o en blanco → `Optional.empty()`.
- Instancia con valor → `Optional.of(agent)`.

Ninguna de las tres ramas lanza excepción: **el agente comercial nunca es un campo
obligatorio del documento**, y un dato legacy vacío no debe tumbar el agregado. La
normalización cubre precisamente el caso de la ruta de bypass, donde un `AgentName`
construido con el constructor canónico puede llevar `value() == null`.

`commercialAgent` **no** forma parte de `equals`/`hashCode`: no es identidad del
documento.

### 2.5 Cliente — `SalesCustomer`

`record SalesCustomer(Code code, TradeName tradeName)`

`SalesCustomer.create(...)` exige ambos componentes no nulos (`InvalidSalesNoteException`
con `customer.code` / `customer.tradeName`). El cliente del albarán es un **VO propio**,
deliberadamente desacoplado del agregado `Customer` de `customer/`: el albarán sólo
necesita un código y un nombre comercial, no el expediente completo del cliente.

### 2.6 Moneda y tipo de cambio — `DocumentCurrency`

`record DocumentCurrency(Currency currency, ExchangeRate exchangeRate)`

| Miembro | Comportamiento |
|---|---|
| `DocumentCurrency.euro()` | `Currency.EUR` + `ExchangeRate.ONE` |
| `DocumentCurrency.create(Currency, BigDecimal)` | Divisa `null` → `EUR`; el tipo de cambio se resuelve con `ExchangeRate.forCurrency(currency, rate)` |
| `DocumentCurrency.matches(Amount)` | `true` si el importe es de la misma divisa; un importe `null` se considera **ausente**, no discrepante |

`ExchangeRate.forCurrency` aplica la regla de que **el euro es la moneda de
referencia**: para `EUR` devuelve siempre `ExchangeRate.ONE` (exactamente
`BigDecimal.ONE`), ignorando el `rate` informado; para `GBP`/`USD` exige un `rate`
válido (no nulo, > 0). `ExchangeRate.create` normaliza quitando los ceros sobrantes,
de modo que `1.00`, `1.0` y `ExchangeRate.ONE` son **la misma** tasa.

El tipo de cambio es un **dato de cabecera**, no una conversión aplicada a los
importes: todos los importes del documento están ya en la divisa de la cabecera.

### 2.7 Condiciones comerciales y facturación

`PaymentMethod` (`shared/.../payment/PaymentMethod`):

`record PaymentMethod(PaymentMethodName paymentMethod, PaymentDays paymentDays, PaymentIntervalDays intervalDays, NumberOfPayments numberOfPayments)`

`PaymentMethod.create(...)` exige `paymentMethod` no nulo; los otros tres componentes
son opcionales. `PaymentMethodName` a su vez devuelve `null` ante `null` y lanza
`InvalidNameException("paymentMethod")` ante blanco.

`BillingType` (`shared/.../payment/BillingType`) es un enum: `DAILY`, `WEEKLY`,
`MONTHLY`, `DEPOSIT30`.

Ambos son **opcionales** en `SalesNote.create(...)`.

### 2.8 Observaciones — `DocumentObservations`

`record DocumentObservations(ObservationText publicObservations, ObservationText internalObservations)`

- `publicObservations` — visible para el cliente / imprimible.
- `internalObservations` — uso operativo interno.

Ambas son opcionales; `DocumentObservations.empty()` devuelve la constante con ambos
componentes `null`. `ObservationText` (`shared/.../text/ObservationText`) rechaza `null`
y blanco.

Este concepto se llama **observaciones** y no "notas" por el renombrado documentado en
`odd/tasks/sales-note-rename-observations.md`: en el subdominio `sales/note` el lexema
"note" designa tres cosas distintas (el agregado `SalesNote`, el identificador
`NoteNumber` y el texto libre), y la ambigüedad se eliminó renombrando el texto libre.

### 2.9 Logística — `ShippingDetails`

`record ShippingDetails(TransportType transportType, Address deliveryAddress, Carrier carrier, PackageCount packageCount, Weight weight, Tracking tracking, Amount freightCost)`

| Componente | Obligatorio | Regla |
|---|---|---|
| `transportType` (`TransportType`: `PAID` / `DUE`) | Sí | — |
| `deliveryAddress` (`Address`) | Sí | — |
| `carrier` (`Carrier`) | No | `Carrier.create` exige `code` y `name` no nulos |
| `packageCount` (`PackageCount`) | No | `int` > 0 |
| `weight` (`Weight`) | No | ≥ 0, escala 3 |
| `tracking` (`Tracking`) | No | `code` no vacío; `url` opcional pero no vacío cuando está presente |
| `freightCost` (`Amount`) | No | `null` = sin coste de portes manual |

`ShippingDetails.create(...)` lanza `InvalidSalesNoteException` con
`shippingDetails.transportType` / `shippingDetails.deliveryAddress` cuando falta uno de
los dos obligatorios.

`ShippingDetails.freightVatType()` devuelve **siempre** `ProductVatType.STANDARD`. Es una
decisión de modelo: el porte se liquida al tipo general. Esa constante es la que usa el
agregado para tolerar la diferencia de portes en A12 (§5, A12).

`ShippingDetails` **no conoce la divisa del documento** (no recibe un `DocumentCurrency`),
por lo que la coherencia de su `freightCost` con la moneda de la cabecera la verifica
`SalesNote.requireDocumentCurrency(...)`, no el VO.

### 2.10 Configuración fiscal — `TaxConfiguration`

```java
public record TaxConfiguration(VatRegime vatRegime,
                               VatExemption vatExemption,
                               DocumentVatRates documentVatRates,
                               Withholding withholding)
```

`TaxConfiguration.create(...)` exige `vatRegime`, `vatExemption` y `documentVatRates`
no nulos; `withholding` es **opcional** (`null` = sin retención).

`rateFor(ProductVatType)` resuelve el tipo impositivo aplicable:

```java
public VatRate rateFor(ProductVatType vatType) {
    if (vatExemption == VatExemption.EXEMPT) {
        return VatRate.zero();
    }
    if (documentVatRates == null) {
        return VatRate.zero();
    }
    return documentVatRates.findRate(vatType).orElseGet(VatRate::zero);
}
```

Tres reglas, en este orden:

1. Documento **exento** → tipo 0 % siempre.
2. Sin tabla de tipos → tipo 0 %.
3. Tipo no encontrado en la tabla → tipo 0 %.

`VatExemption` es un enum con `NONE` y `EXEMPT`. El **mapeo** régimen → exención (la
tabla `R3`, `R4`, `R5`, `R6`, `R8`, `R9`, `S2`, `S7`, `S8`, `S9`, `SB`, `SC`, `SD`, `V2`
→ `E` que hoy vive en `shared/infrastructure/erp/wingest/tax/VatRegimeColumnTranslator`,
ADR-043) es
responsabilidad de **infraestructura**: el dominio recibe la exención como dato.

`Withholding` (`shared/.../tax/WithholdingRate` para el tipo):

```java
public record Withholding(WithholdingRate rate, Amount base, Amount amount)
```

`Withholding.create(...)` exige `rate` no nulo; **`base` y `amount` son opcionales por
diseño** y su consistencia mutua (`amount == base × rate`) **no** es todavía una regla
de dominio: el importe redondeado que almacena el ERP puede no coincidir con el cálculo
exacto (follow-up 1 de `odd/tasks/sales-note-header-draft.md`).

`DocumentVatRates` envuelve un `Map<ProductVatType, VatRate>`:

```java
public record DocumentVatRates(Map<ProductVatType, VatRate> rates)
```

`create(...)` exige el mapa no nulo y ninguna clave ni valor nulo, y devuelve una copia
**inmutable** (`Collections.unmodifiableMap` sobre un `LinkedHashMap`, que preserva el
orden de inserción). `findRate(ProductVatType)` devuelve `Optional<VatRate>` y trata un
tipo `null` o un mapa `null` como "sin tipo" (`Optional.empty()`).

`VatRate` (`record VatRate(BigDecimal value)`): 0..100, escala ≤ 2, con
`VatRate.zero()` como constante de fabricate.

---

## 3. Totales y liquidación fiscal

### 3.1 `DocumentTotals`

`record DocumentTotals(Amount taxableBase, Amount taxAmount, Amount withholdingAmount, Amount total, List<VatBreakdownLine> breakdown)`

El dominio **no calcula** importes: los recibe ya liquidados de Datom. Actúa como
**custodio de la integridad aritmética** y como **patrón de contraste inmutable** para
verificar, tras guardar en Wingest, que la relectura coincide exactamente.

### 3.2 Las cuatro igualdades de `DocumentTotals.create(...)`

`create(...)` valida, en este orden:

| # | Regla | Error |
|---|---|---|
| 1 | **Misma divisa en todos los importes**: `taxAmount`, `withholdingAmount`, `total` y los tres importes de cada línea de desglose deben usar la divisa de `taxableBase`. | `InvalidSalesNoteValueException(<campo>, <divisa>, "must use the currency '<X>' of the document totals")` |
| 2 | **Ningún importe negativo**: `taxableBase`, `taxAmount`, `withholdingAmount` y `total` deben tener `signum() >= 0`. | `InvalidSalesNoteValueException(<campo>, <valor>, "negative")` |
| 3 | **`taxableBase` = Σ bases del desglose**. | `InvalidSalesNoteValueException("taxableBase", …, "does not match the sum of the breakdown taxable bases '<suma>'")` |
| 4 | **`taxAmount` = Σ cuotas del desglose**. | `InvalidSalesNoteValueException("taxAmount", …, "does not match the sum of the breakdown tax amounts '<suma>'")` |

Y la **ecuación contable**:

```
total = taxableBase + taxAmount − withholdingAmount
```

con mensaje `"must equal taxableBase + taxAmount - withholdingAmount = <esperado>"`.

**Cero implícito.** `withholdingAmount` es **obligatorio** y puede ser un importe cero
en la misma divisa. Una retención ausente se expresa como cero, nunca como `null`.

**Redondeo.** Todos los `Amount` son `BigDecimal` con **escala 2** (`Amount.create`
rechaza escalas mayores de 2 y normaliza con `setScale(2, HALF_UP)`). Las sumas y
comparaciones internas se hacen sobre `amount.value()` con `compareTo`, que es
**insensible a la escala**: `10.0` y `10.00` son el mismo importe a efectos de la
aritmética del dominio, aunque `BigDecimal.equals` los consideraría distintos.

### 3.3 `VatBreakdownLine`

`record VatBreakdownLine(ProductVatType vatType, VatRate percentage, Amount taxableBase, Amount taxAmount, Amount totalAmount)`

`create(...)` valida:

| Regla | Error |
|---|---|
| Los cinco componentes no nulos | `InvalidSalesNoteValueException(<campo>, null, "must not be null")` |
| Misma divisa en `taxAmount` y `totalAmount` que en `taxableBase` | `"must use the currency '<X>' of the breakdown line"` |
| Ninguno de los tres importes negativo | `"negative"` |
| `totalAmount = taxableBase + taxAmount` | `"must equal taxableBase + taxAmount = <esperado>"` |
| **Prohibida una línea totalmente vacía** (base 0 **y** cuota 0) | `"a breakdown line with no taxable base and no tax amount is not allowed"` |

La última regla significa que sólo se desglosan tipos con valor liquidado: un tipo de
IVA que no aparece en el documento simplemente no tiene línea de desglose.

`usesCurrency(Currency)` comprueba los tres importes contra una divisa, tratando un
importe `null` como ausente.

### 3.4 Desacoplamiento base ↔ cuota

Este es el punto de diseño más importante del modelo fiscal:

- La **base imponible** de una línea es su `lineTotal`. La línea **clasifica**: aporta
  su importe al grupo de su `vatType`.
- La **cuota de IVA** de la cabecera se calcula en el **desglose**, donde cada
  `VatBreakdownLine` lleva su propio `VatRate percentage` y sus importes ya
  liquidados.

En otras palabras: **el desglose agrupa; la línea clasifica**. La línea **no** calcula
su cuota de IVA, y el desglose **no** conoce el detalle de las líneas. El punto donde
se rejoiningan es A12 (§5), que contrasta la suma de `lineTotal` agrupada por `vatType`
contra la base del desglose.

La consecuencia práctica: un `VatRate` del 21 % en una línea **no** obliga a que su
cuota sea el 21 % de su base. El dominio no lo verifica (decisión consciente: el 21 %
puede liquidar cualquier importe cuando hay prorrata, redondeo o base común).

### 3.5 `DocumentTotals.matches(other)` — contraste post-guardado

Compara la foto fija enviada por Datom con la releída de Wingest:

- Los cuatro importes de cabecera se comparan por **divisa** (`Objects.equals`) y por
  **valor** (`compareTo`).
- El desglose se compara **posicionalmente**: mismo número de líneas y, para cada
  índice, mismo `vatType`, mismo `percentage` (por `compareTo`) y los tres importes por
  divisa + `compareTo`.

> **Limitación conocida**: la comparación es **posicional**. Dos totales con las mismas
> líneas de desglose en **otro orden** se reportan como distintos. Sin un contrato de
> orden fijado para el desglose, una relectura de Wingest podría producir un falso
> descuadre. Está registrado como hallazgo R3-2 en
> `odd/tasks/sales-note-totals-and-breakdown.md`.

`usesCurrency(Currency)` devuelve `true` sólo si **todos** los importes de cabecera y
del desglose usan esa divisa.

### 3.6 `ProductVatType`

Enum compartido (`shared/.../tax/ProductVatType`). Desde ADR-042 el token de wire **es**
el nombre de la constante y el enum no conoce ningún código físico:

| Constante | Token de wire | `TIPIVAART` |
|---|---|---|
| `STANDARD` | `STANDARD` | `N` |
| `REDUCED` | `REDUCED` | `R` |
| `SUPER_REDUCED` | `SUPER_REDUCED` | `S` |
| `SPECIAL` | `SPECIAL` | `L` |
| `SUPER_REDUCED_SPECIAL` | `SUPER_REDUCED_SPECIAL` | `T` |

Expone `parse(String)` (estricta, lanza `InvalidProductVatTypeException`; resuelve sin
distinguir mayúsculas) y `findByValue(String)` (tolerante, devuelve `Optional.empty()`
para un token desconocido).

La columna `TIPIVAART` la traduce `ProductVatTypeColumnTranslator`
(`shared/.../infrastructure/erp/wingest/tax/`), que es el único propietario de los
códigos físicos: `toColumn(...)` escribe y `toDomain(...)` lee de forma tolerante (la
columna tiene `DEFAULT ''`, así que una fila antigua puede traer un valor en blanco).

---

## 4. Entidad `SalesNoteLine`

```java
public final class SalesNoteLine {

    private final LineHierarchy hierarchy;
    private final ProductSku sku;
    private final LineDescription description;
    private final Weight weight;
    private final Optional<IntrastatCode> intrastatCode;
    private final Quantity quantity;
    private final WarrantyCoverage warranty;
    private final LineCommercialPricing pricing;
    private final LineTaxInfo taxInfo;
    private final List<SerialNumber> serialNumbers;
    private final List<LineBatchAllocation> batches;
```

| Campo | Tipo | Observaciones |
|---|---|---|
| `hierarchy` | `LineHierarchy` | Número de línea, rol, padre y marca de componente principal |
| `sku` | `ProductSku` (shared) | `MAX_LENGTH = 20` |
| `description` | `LineDescription` | `MAX_LENGTH = 250` |
| `weight` | `Weight` | Kilogramos, ≥ 0, escala 3 |
| `intrastatCode` | `Optional<IntrastatCode>` (shared) | Código Intrastat / partida arancelaria, opcional |
| `quantity` | `Quantity` | Escala 3, ≠ 0, **admite negativos** |
| `warranty` | `WarrantyCoverage` | Tipo + días |
| `pricing` | `LineCommercialPricing` | Coste, precio, descuento, total |
| `taxInfo` | `LineTaxInfo` | Tipo de IVA + tipo impositivo |
| `serialNumbers` | `List<SerialNumber>` | Trazabilidad unitaria |
| `batches` | `List<LineBatchAllocation>` | Trazabilidad por lote |

`SalesNoteLine.create(...)` exige no nulos `hierarchy`, `sku`, `description`, `weight`,
`quantity`, `warranty`, `pricing` y `taxInfo`; el `intrastatCode` es anulable y se
normaliza a `Optional.empty()`; las listas nulas se normalizan a `List.of()` y las no
nulas se copian con `List.copyOf(...)`.

### 4.1 Jerarquía y roles

`LineHierarchy` (`record LineHierarchy(LineNumber lineNumber, LineRole role,
Optional<LineNumber> parentLineNumber, boolean isMainComponent)`) encapsula la
posición jerárquica porque **el rol y su padre sólo son válidos juntos**: un
`PACK_COMPONENT` sin padre, o un `STANDALONE` con padre, son estados imposibles.

**Factorías semánticas** (todas delegan en la genérica `create(...)`):

| Factoría | Rol | Padre | `isMainComponent` |
|---|---|---|---|
| `standalone(LineNumber)` | `STANDALONE` | vacío | `false` |
| `packHeader(LineNumber)` | `PACK_HEADER` | vacío | `false` |
| `packComponent(LineNumber, LineNumber, boolean)` | `PACK_COMPONENT` | obligatorio | el indicado |
| `workshopExtension(LineNumber, LineNumber)` | `WORKSHOP_EXTENSION` | obligatorio | `false` |
| `warrantyExtension(LineNumber, LineNumber)` | `WARRANTY_EXTENSION` | obligatorio | `false` |
| `create(LineNumber, LineRole, Optional<LineNumber>, boolean)` | cualquiera | — | — |

**Reglas** (todas en `LineHierarchy.create(...)`):

1. `lineNumber` no nulo → `InvalidSalesNoteException("lineNumber")`.
2. `role` no nulo → `InvalidSalesNoteException("role")`.
3. **Padre vacío sólo en `STANDALONE` y `PACK_HEADER`**; en los demás roles el padre es
   obligatorio → `InvalidSalesNoteValueException("parentLineNumber", …, "a <ROLE> line requires a parent line number")`.
4. **`STANDALONE` y `PACK_HEADER` no pueden tener padre** → `"a <ROLE> line must not have a parent line number"`.
5. **`isMainComponent` sólo en `PACK_COMPONENT`** → `"only a pack component can be the main component of its pack"`.
6. **Una línea no puede ser su propio padre** → `"a line must not be its own parent"`.

`LineRole` es un enum: `STANDALONE`, `PACK_HEADER`, `PACK_COMPONENT`,
`WORKSHOP_EXTENSION`, `WARRANTY_EXTENSION`.

`LineNumber` es `record LineNumber(int value) implements Comparable<LineNumber>`, con
`value > 0` y comparación por `Integer.compare`.

### 4.2 Producto

| VO | Reglas |
|---|---|
| `ProductSku` (shared) | No nulo, no blanco, `MAX_LENGTH = 20` |
| `LineDescription` | No nulo, no blanco, `MAX_LENGTH = 250` |
| `Weight` | No nulo, ≥ 0, escala ≤ 3, `setScale(3, HALF_UP)`. Componente `kilograms`. Constante `Weight.ZERO` (`0.000`). |
| `IntrastatCode` (shared) | Ver abajo |

`IntrastatCode` (shared, `shared/domain/valueobjects/fiscal/`) tiene **dos vías**:

```java
public static IntrastatCode create(String raw) { ... }           // estricta
public static Optional<IntrastatCode> find(String raw) { ... }    // tolerante
```

El **saneado** es común a las dos: `trim`, mayúsculas (`Locale.ROOT`) y eliminación de
espacios, puntos y guiones.

- `create(...)` acepta el centinela `"1"` (sin aduana), el centinela `"2"` (a revisar) y
  cualquier código alfanumérico de 1 a 12 caracteres **con al menos un dígito**; rechaza
  `null`, el resultado vacío, la longitud > `MAX_LENGTH = 12`, cualquier carácter no
  alfanumérico y cualquier código sin dígitos.
- `find(...)` devuelve `Optional.empty()` en los mismos casos, **sin excepción**: es el
  camino de lectura tolerante de ADR-007.
- El techo de 12 caracteres es **provisional**: pendiente de contrastar con la columna
  real de Wingest (riesgo R4).

### 4.3 Cantidad y garantías

`Quantity` (`record Quantity(BigDecimal value)`):

- No nulo → `"must not be null"`.
- Distinto de cero → `"must not be zero"`.
- Escala ≤ 3 → `"more than 3 decimals"`.
- Normalización `setScale(3, HALF_UP)`.
- **Admite valores negativos** (para abonos).

`WarrantyType` (enum): `NONE`, `STANDARD`, `RETURN_PERIOD`, `EXTENDED`, `IN_SITU`. El
método `prints()` devuelve `this != NONE`: indica si el tipo de garantía debe imprimirse
en el albarán.

`WarrantyCoverage` (`record WarrantyCoverage(WarrantyType type, int days)`):

| Factoría | Tipo | Días |
|---|---|---|
| `none()` | `NONE` | 0 |
| `standard(int)` | `STANDARD` | los indicados |
| `returnPeriod(int)` | `RETURN_PERIOD` | los indicados |
| `extended(int)` | `EXTENDED` | los indicados |
| `inSitu(int)` | `IN_SITU` | los indicados |

`create(WarrantyType, int)` exige tipo no nulo, `days >= 0` y, si el tipo es `NONE`,
`days == 0` (`"must be zero when the warranty type is NONE"`).

### 4.4 Valoración comercial

`LineCommercialPricing` (`record LineCommercialPricing(Amount unitCost, Amount unitPrice,
LineDiscount discount, Amount lineTotal)`).

`create(Amount unitCost, Amount unitPrice, LineDiscount discount, Quantity quantity)`:

1. Los cuatro argumentos no nulos (`"pricing.<campo>" must not be null`).
2. `unitCost` y `unitPrice` en **la misma divisa**.
3. **Bruto** = `unitPrice × quantity`, con escala 2 y `HALF_UP`.
4. Bruto **negativo** → rechazo (`"must not be negative because a negative line amount
   is not representable"`). Es la consecuencia directa de que `Amount` sea no negativo.
5. **Descuento** = `discount.calculateDiscountAmount(bruto)`.
6. `lineTotal` = bruto − descuento. Si es negativo → `"the discount exceeds the gross
   amount of the line"`.

`lineTotal` **se calcula**, no se pasa: la invariante la posee el VO.

`LineDiscount` (`record LineDiscount(LineDiscountKind kind, List<BigDecimal>
percentageSteps, Amount fixedAmount)`), con el enum anidado `LineDiscountKind`:
`NONE`, `PERCENTAGE_CASCADE`, `FIXED_AMOUNT`.

| Factoría | Reglas |
|---|---|
| `none()` | kind `NONE`, sin pasos, sin importe |
| `percentageCascade(List<BigDecimal>)` | Lista no vacía; cada paso no nulo, `0 < p <= 100` y escala ≤ 2 |
| `fixedAmount(Amount)` | Importe no nulo |

`calculateDiscountAmount(Amount grossAmount)`:

| Kind | Resultado |
|---|---|
| `NONE` | Importe cero en la divisa del bruto |
| `FIXED_AMOUNT` | El importe fijo, **que debe estar en la misma divisa** que el bruto (si no: excepción) |
| `PERCENTAGE_CASCADE` | Cascada sobre el bruto |

**La cascada.** Cada paso descuenta sobre el **restante**, no sobre el bruto original:

```java
private Amount cascadeAmount(Amount grossAmount) {
    BigDecimal remaining = grossAmount.value();
    BigDecimal discounted = BigDecimal.ZERO.setScale(SCALE);
    for (BigDecimal step : percentageSteps) {
        BigDecimal stepDiscount = remaining.multiply(step)
                .divide(HUNDRED, SCALE, RoundingMode.HALF_UP);
        remaining = remaining.subtract(stepDiscount);
        discounted = discounted.add(stepDiscount);
    }
    return Amount.create(discounted.setScale(SCALE, RoundingMode.HALF_UP), grossAmount.currency());
}
```

Ejemplo: bruto `100.00` con `10% + 5%` → primer paso `10.00`, restante `90.00`; segundo
paso `4.50`, restante `85.50`. **Descuento total `14.50`**, importe final `85.50`. (Un
`15 %` plano sobre el bruto daría `15.00`: la cascada no es un descuento acumulado.)

`expression()` produce la forma imprimible: `""` (ninguno), `"10%+5%"` (cascada, con
porcentajes sin ceros decimales) o `"12.50 EUR"` (importe fijo).

### 4.5 Calificación fiscal de línea

`LineTaxInfo` (`record LineTaxInfo(ProductVatType vatType, VatRate vatRate)`).
`create(...)` exige ambos no nulos (`taxInfo.vatType`, `taxInfo.vatRate`). Es la
**única** información fiscal que la línea aporta: la base es su `lineTotal`, la cuota la
calcula el desglose de cabecera (§3.4).

### 4.6 Trazabilidad logística

`SerialNumber` y `BatchNumber` comparten forma (`record ...(String value)`) pero **no**
son equivalentes en sus reglas: `create(...)` de ambos rechaza `null`
(`InvalidSalesNoteException`), vacío o en blanco (`"must not be empty"`).

- `SerialNumber` rechaza además cualquier **espacio en blanco**
  (`"must not contain whitespace"`) y los caracteres **coma** y **punto y coma**
  (`"must not contain a comma or a semicolon"`): un número de serie es un código
  atómico y esos caracteres son el delimitador de la columna física.
- `BatchNumber` rechaza únicamente el **espacio** (`"must not contain spaces"`).

`LineBatchAllocation` (`record LineBatchAllocation(BatchNumber batchNumber, Quantity
quantity)`): `create(...)` exige ambos no nulos y rechaza la cantidad **cero**
(`"must not be zero"`), aunque `Quantity.create` ya la rechace — la asignación defiende
su propia invariante para que una cantidad construida por bypass no pueda colarse.

Las reglas de trazabilidad viven en `SalesNoteLine.create(...)` →
`requireTraceabilityRules(...)`:

| # | Regla | Error |
|---|---|---|
| T1 | **Exclusión mutua estricta**: nunca series y lotes a la vez. | `"a line cannot carry serial numbers and batch allocations at the same time"` |
| T2 | **Restricción por rol**: sólo `STANDALONE` y `PACK_COMPONENT` pueden llevar unidades trazables. `PACK_HEADER`, `WORKSHOP_EXTENSION` y `WARRANTY_EXTENSION` no. | `"a <ROLE> line must not carry serial numbers"` / `"... batch allocations"` |
| T3 | **Series sin duplicados** | `"must not contain duplicates"` |
| T4 | **Exactamente un serial por unidad**: `serialNumbers.size() == |quantity|` | `"must contain exactly one serial number per unit of the line quantity"` |
| T5 | **Cantidad entera para serializar** | `"must be a whole number to assign serial numbers"` |
| T6 | **Lotes sin duplicados** | `"must not contain duplicate batch allocations"` |
| T7 | **Suma algebraica con signo** de las cantidades asignadas == cantidad de la línea | `"must sum exactly to the line quantity"` |

**Detalle de T4 (valor absoluto).** El conteo usa el **valor absoluto** de la cantidad:

```java
private static int requiredUnitCount(Quantity quantity) {
    try {
        return quantity.value().abs().intValueExact();
    } catch (ArithmeticException e) {
        throw new InvalidSalesNoteValueException("quantity", quantity.value().toPlainString(),
                "must be a whole number to assign serial numbers");
    }
}
```

Un abono (cantidad negativa) exige **el mismo número de series** que la venta
original: `quantity = -3` → tres seriales. `intValueExact()` sobre el valor absoluto
lanza `ArithmeticException` si la cantidad tiene decimales, y eso se traduce al error
de dominio: una cantidad fraccionaria **no es serializable**.

**Detalle de T7 (suma con signo).** A diferencia de T4, la suma de lotes es **algebraica**
(con signo): las cantidades asignadas se suman tal cual y deben igualar exactamente la
cantidad de la línea. Una línea de cantidad `-3` necesita asignaciones de lote que
sumen `-3`.

### 4.7 Delegadores null-safe

```java
public LineNumber lineNumber() { return hierarchy == null ? null : hierarchy.lineNumber(); }
public LineRole role() { return hierarchy == null ? null : hierarchy.role(); }
public Optional<LineNumber> parentLineNumber() {
    return hierarchy == null ? Optional.empty() : hierarchy.parentLineNumber();
}
public boolean isMainComponent() { return hierarchy != null && hierarchy.isMainComponent(); }
public Amount lineTotal() { return pricing == null ? null : pricing.lineTotal(); }
public ProductVatType vatType() { return taxInfo == null ? null : taxInfo.vatType(); }
```

**Por qué toleran `null`.** El camino de bypass de ADR-007 no debe lanzar
`NullPointerException` sobre una fila legacy. Si una fila hidratada llegase sin
jerarquía o sin pricing, el agregado debe poder *describir* esa fila (y el caso de uso
convertir el `NullPointerException` aguas abajo en una señal de corrupción), no
reventar en el getter. El comentario del código lo dice literalmente: *"The delegated
accessors tolerate null sub value objects so that the bypass path never fails with a
NullPointerException on a legacy row (ADR-007 read path)"*.

Lo mismo aplica al constructor canónico, que normaliza `intrastatCode == null` a
`Optional.empty()` y las listas nulas a `List.of()`.

---

## 5. Catálogo de invariantes del agregado (A1..A12)

Las doce invariantes de jerarquía, divisa y cuadre se validan **todas** en
`SalesNote.create(...)`, en el fichero
`sales/src/main/java/com/digalco/erp/sales/note/domain/entities/SalesNote.java`.

Todas lanzan `InvalidSalesNoteValueException`.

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

**A3 y los ciclos.** La precedencia numérica hace que los ciclos sean
**estructuralmente imposibles**: una cadena de padres estrictamente decreciente no
puede cerrarse sobre sí misma. Por eso **no** hace falta una detección de ciclos
apartada. La comprobación es `parentLineNumber.value() >= line.lineNumber().value()` →
error.

**A6 y A7 son complementarias.** A6 impide los packs anidados (un `PACK_HEADER` con
padre); A7 impide los packs vacíos (un `PACK_HEADER` sin componentes). Juntas
garantizan que la jerarquía de packs tiene exactamente un nivel.

**A9.** El "primer componente del pack" se calcula con el **mínimo** de `lineNumber`
entre los componentes (`components.stream().map(SalesNoteLine::lineNumber).min(LineNumber::compareTo)`).
Como la jerarquía es plana, "el primero" es la única definición determinista.

**A11.** Un `PACK_HEADER` es un **contenedor**: su `lineTotal` es cero y no suma a la
base imponible. Evita la dobleización del importe del pack (cabecera + componentes).

**A12, en detalle.** La comprobación agrupa por `ProductVatType`:

```java
Map<ProductVatType, BigDecimal> lineSums = new LinkedHashMap<>();
for (SalesNoteLine line : lines) {
    Amount lineTotal = line.lineTotal();
    if (lineTotal == null) { continue; }
    lineSums.merge(line.vatType(), lineTotal.value(), BigDecimal::add);
}
Map<ProductVatType, BigDecimal> baseSums = new LinkedHashMap<>();
for (VatBreakdownLine line : breakdown) {
    baseSums.merge(line.vatType(), line.taxableBase().value(), BigDecimal::add);
}
```

Se comparan clave a clave. Si no cuadran, se consulta `isFreightDifference(...)`:

```java
private static boolean isFreightDifference(BigDecimal difference, ShippingDetails shippingDetails,
                                            ProductVatType vatType) {
    if (shippingDetails == null) { return false; }
    Amount freightCost = shippingDetails.freightCost();
    if (freightCost == null) { return false; }
    if (!shippingDetails.freightVatType().equals(vatType)) { return false; }
    return difference.abs().compareTo(freightCost.value()) == 0;
}
```

Es decir: la diferencia se tolera **sólo** si (a) el documento tiene coste de portes,
(b) el tipo de IVA de la diferencia es el tipo del porte (`freightVatType()`, siempre
`STANDARD`), y (c) el valor absoluto de la diferencia es exactamente el coste de portes.
Sin coste de portes configurado, cualquier diferencia se rechaza.

### 5.1 Invariantes de cabecera validadas por el agregado

| Regla | Dónde | Mensaje |
|---|---|---|
| Los diez sub-VOs obligatorios no son `null` (`exercise`, `series`, `number`, `dates`, `references`, `observations`, `customer`, `taxConfiguration`, `currency`, `totals`) | `requireNonNull` | `InvalidSalesNoteException(fieldName)` → `"Invalid sales note: '<campo>' must not be null"` |
| **Divisa de los totales** = divisa del documento | `requireTotalsCurrency` | `"must use the document currency '<X>'"` |
| **Divisa del coste de portes** = divisa del documento | `requireDocumentCurrency(shippingDetails.freightCost(), …)` | `"must use the document currency '<X>'"` |
| **Divisa de la base y del importe de la retención** = divisa del documento | `requireDocumentCurrency(withholding.base()/amount(), …)` | `"must use the document currency '<X>'"` |
| **Coherencia de la retención**: `totals.withholdingAmount` debe ser **cero** si no hay retención | `requireWithholdingCoherence` | `"must be zero because the tax configuration applies no withholding"` |
| **Coherencia de la retención**: `totals.withholdingAmount` debe **coincidir** con `taxConfiguration.withholding.amount` si la hay | `requireWithholdingCoherence` | `"must match the tax configuration withholding amount '<X>'"` |

Nota sobre la coherencia de retención: `totals.withholdingAmount` **nunca** puede ser
`null` (`"must not be null"`); si la configuración de retención **no** trae importe
(`withholding.amount() == null`), la retención del documento debe ser cero — es el
mismo criterio que el caso "no hay retención", y por eso la rama del código cubre
`withholding == null || withholding.amount() == null` de forma unificada.

### 5.2 Invariantes de línea (`SalesNoteLine.create(...)`)

| Regla | Mensaje |
|---|---|
| `hierarchy`, `sku`, `description`, `weight`, `quantity`, `warranty`, `pricing`, `taxInfo` no nulos | `InvalidSalesNoteException("line.<campo>")` |
| Exclusión mutua series/lotes | `"a line cannot carry serial numbers and batch allocations at the same time"` |
| Restricción de rol trazable | `"a <ROLE> line must not carry serial numbers"` / `"... batch allocations"` |
| Series sin duplicados | `"must not contain duplicates"` |
| Un serial por unidad | `"must contain exactly one serial number per unit of the line quantity"` |
| Cantidad entera para serializar | `"must be a whole number to assign serial numbers"` |
| Lotes sin duplicados | `"must not contain duplicate batch allocations"` |
| Suma de lotes == cantidad | `"must sum exactly to the line quantity"` |

### 5.3 Invariantes de value object (resumen)

Todas en la factoría `create(...)` de cada VO, con el patrón ADR-007:

- **Identidad**: `Exercise` (2 o 4 dígitos; persistido con 2), `NoteNumber` (> 0), `LineNumber` (> 0),
  `Code` (> 0), `PackageCount` (> 0).
- **Series**: `BillingSeries` (token conocido, resuelto en el borde REST), `ProductVatType.parse` (token conocido).
- **Texto**: `NoteReference`, `ObservationText`, `Tracking.code` (no vacíos);
  `LineDescription` (no vacía, ≤ 250).
- **Dinero**: `Amount` (no nulo, ≥ 0, escala ≤ 2), `ExchangeRate` (> 0), `VatRate`
  (0..100, escala ≤ 2), `WithholdingRate` (0..100, escala ≤ 2).
- **Medidas**: `Quantity` (≠ 0, escala ≤ 3), `Weight` (≥ 0, escala ≤ 3).
- **Jerarquía**: `LineHierarchy.create` (padre según rol, `isMainComponent` sólo en
  componente, no auto-padre).
- **Descuento**: `LineDiscount.percentageCascade` (pasos en `(0, 100]`, escala ≤ 2,
  lista no vacía), `LineDiscount.fixedAmount` (importe no nulo).
- **Fiscal**: `TaxConfiguration.create` (régimen, exención y tabla obligatorios),
  `DocumentVatRates.create` (mapa no nulo, sin claves ni valores nulos),
  `LineTaxInfo.create` (ambos no nulos).
- **Totales**: `DocumentTotals.create` (cuatro igualdades de §3.2),
  `VatBreakdownLine.create` (divisa, signo, total, no-vacía).
- **Logística**: `ShippingDetails.create` (tipo y dirección obligatorios),
  `Carrier.create` (código y nombre), `Tracking.create`, `IntrastatCode.create`.
- **Trazabilidad**: `SerialNumber.create`, `BatchNumber.create`,
  `LineBatchAllocation.create` (cantidad ≠ 0).

### 5.4 Qué **no** garantiza el bypass

El camino de bypass (constructor canónico) **no ejecuta ninguna** de las invariantes
anteriores. En particular:

| Invariante | ¿La garantiza el bypass? | Consecuencia |
|---|---|---|
| A1–A12 (jerarquía, packs, divisa, cuadre) | **No** | Un `SalesNote` hidratado puede tener una jerarquía inválida. |
| Rol de hijo **sin** padre | **No** | `LineHierarchy.create` sí lo rechaza (`"a PACK_COMPONENT line requires a parent line number"`), pero una `SalesNoteLine` construida por el constructor canónico con un `LineHierarchy` malformado **no** la viola, y hoy el agregado tampoco la rechaza. **Limitación conocida** (follow-up 5 de `odd/tasks/sales-note-lines-hierarchy.md`). |
| `isMainComponent` en un rol que no es componente | **No** | Idéntico razonamiento. |
| SERIES/lotes mutuos o contados mal | **No** | `SalesNoteLine.create` valida; el bypass no. |
| Totales descuadrados | **No** | `DocumentTotals.create` valida; el bypass no. |
| Divisa de la cabecera frente a los importes | **No** | Sólo `create(...)` la exige. |

**Esto es intencionado** (ADR-007 §3.7): una fila legacy que no cumple una invariante
introducida hoy debe seguir siendo legible. El coste es que el agregado, por sí solo,
no garantiza que lo que lea de Wingest sea coherente — sólo garantiza que lo que
**Datom** envíe lo sea.

### 5.5 Limitación conocida: importes con signo

`Amount` es **no negativo por invariante** (`Amount.create` rechaza negativos). Por
tanto:

- `LineCommercialPricing.create` rechaza un bruto negativo, lo que **impide valorar una
  línea con cantidad negativa**.
- `DocumentTotals.create` rechaza bases, cuotas y total negativos.

**El abono se modela a nivel de documento**, no a nivel de línea: una devolución es un
**albarán nuevo** en la serie rectificativa (`BillingSeries.RECTIFYING`), con su propio
número, sus propias líneas y sus propios totales. Es la decisión D7 de
`odd/tasks/sales-note-lines-hierarchy.md`, y su follow-up 1 es un **VO monetario
firmado** (ADR pendiente).

Consecuencia directa y ya resuelta: una línea de abono con cantidad negativa sigue
pudiendo llevar trazabilidad — series (`|quantity|`) y lotes (suma con signo) — porque
esas reglas no dependen de la positividad del importe.

---

## 6. Mapeo y persistencia plana hacia Wingest

> ## Estado: propuesta — no implementado
>
> **Todo el contenido de esta sección es diseño propuesto.** La capa
> `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/` **no existe**:
> contiene únicamente directorios vacíos con `.gitkeep`
> (`config/`, `erp/wingest/adapter/`, `erp/wingest/entity/`, `erp/wingest/mapper/`,
> `erp/wingest/repository/`, `http/controller/`). El puerto
> `ErpSalesNoteGateway` es una **interfaz vacía**, sin un solo método:
>
> ```java
> package com.digalco.erp.sales.note.application.ports;
>
> public interface ErpSalesNoteGateway {
> }
> ```
>
> No hay entidad JPA, ni mapper, ni adaptador, ni DTO, ni controller, ni tests de
> integración para RF-7. **Ningún nombre de columna de esta sección debe considerarse
> un hecho verificado**: son convenciones propuestas, pendientes de contrastar contra
> el esquema real de Wingest.

### 6.1 La cabecera + N líneas planas

El ERP externo guarda el albarán como **una cabecera y N líneas** en dos tablas planas.
La consecuencia de diseño es central: **la jerarquía de packs, las ampliaciones de
taller y las garantías no tienen columna propia**. El modelo de dominio, en cambio,
tiene una jerarquía rica (`LineHierarchy` con rol, padre y componente principal). Hay
por tanto que **codificar** esa jerarquía en el almacenamiento plano.

### 6.2 El `lineNumber` correlativo

En Wingest la numeración de línea es un **correlativo físico** (1, 2, 3… dentro del
albarán). En el dominio, `LineNumber` es la **clave jerárquica estable**: de ella
dependen las invariantes A1–A9.

**Requisito de mapeo propuesto**: el mapper debe escribir las líneas en **orden
ascendente de `lineNumber`** y hacer que ese correlativo físico **coincida** con el
número de línea de dominio; alternativamente, persistir el número de línea de dominio
en una columna de metadatos si el correlativo físico no puede coincidir con él (por
ejemplo, si el ERP reserva números para líneas que el puente no emite).

Escribir en orden ascendente es **imprescindible**: A9 exige que el componente
principal de un pack sea el de **menor** número de línea, y el ERP no conoce esa
jerarquía.

### 6.3 Codificación de metadatos en el campo libre `comentar`

**Propuesta**: codificar el `LineRole` en la columna de texto libre `comentar` de la
línea, con un prefijo que evita colisionar con texto libre del usuario.

| Código | `LineRole` |
|---|---|
| `STD` | `STANDALONE` |
| `PACK_HDR` | `PACK_HEADER` |
| `PACK_ITEM` | `PACK_COMPONENT` |
| `WORKSHOP_EXT` | `WORKSHOP_EXTENSION` |
| `WARRANTY_EXT` | `WARRANTY_EXTENSION` |

**Por qué `comentar`.** `comentar` es el nombre físico de la columna libre en Wingest y
este proyecto **ya lo usa así** en `catalog`: los campos `comentar` y `comentar2` de la
tabla `articulo` aparecen en
`catalog/src/main/java/com/digalco/erp/catalog/infrastructure/erp/wingest/entity/ProductEntity.java`.
Reutilizar la misma columna mantiene la convención del ERP y evita inventar un campo
nuevo en el lado externo.

**Descompresión tolerante.** La lectura de `comentar` debe ser **tolerante**: un valor
desconocido, vacío o ausente se trata como `STD` (línea standalone) o se rechaza, según
la decisión de la capa de mapeo. La recomendación es **tratarlo como `STD`** por
defecto, porque es el único rol que no exige ninguna información adicional (ni padre,
ni componente principal) y, por tanto, el único que se puede reconstruir sin ambigüedad
cuando falta el metadato.

**Otros campos que necesitarían columna propia o codificación equivalente**: el agente
comercial, las tres referencias (`orderReference`, `customerOrderReference`,
`webOrderReference`) y las dos observaciones (`publicObservations`,
`internalObservations`). Ninguno de ellos cabe en el espacio de `comentar` junto con el
código de rol sin ambigüedad.

### 6.4 Indivisibilidad comercial de los packs

**Propuesta**: un pack se persiste como **su cabecera (importe cero) más sus
componentes**. El ERP debe recalcular el total del pack **a partir de sus componentes**,
nunca al revés: si el ERP recalculara el total desde la cabecera, el importe del pack
quedaría duplicado (cabecera + componentes) y el A11 se rompería en el round-trip.

**Requisito de round-trip**: la relectura debe devolver **el mismo conjunto de líneas**
con el **mismo `parentLineNumber` implícito**. Con la codificación de §6.3, eso exige
reconstruir la jerarquía desde los códigos de rol, lo que a su vez exige que el orden
de las líneas se preserve (el padre precede a los hijos por el correlativo ascendente).

### 6.5 Devoluciones y abonos

**Propuesta**: una devolución se modela como un **documento nuevo** en la serie
rectificativa (`BillingSeries.RECTIFYING`), **no** como líneas negativas del mismo
albarán.

Motivo (§5.5): `Amount` es no negativo, de modo que un `lineTotal` negativo es
irrepresentable en el modelo actual. Modelar el abono con líneas negativas exigiría un
VO monetario firmado que todavía no existe.

**Integralidad**: la devolución debe ser **íntegra** — si se devuelve un pack, se
devuelven la cabecera del pack **y todos** sus componentes. Una devolución parcial de
un pack (algunos componentes, no todos) violaría A7 y dejaría el pack huérfano en el
documento rectificativo. La devolución **debe** ir con refacturación.

### 6.6 Tabla resumen "concepto de dominio ↔ columna física"

La columna "columna física / convención" de esta tabla es **una propuesta**. Ninguna
columna ha sido verificada contra el esquema de Wingest.

| Concepto de dominio | Columna física / convención (propuesta) | Notas |
|---|---|---|
| `Exercise` | Ejercicio del albarán | Parte de la clave de búsqueda "Ejercicio + Número" |
| `BillingSeries` | Código de serie (`1`, `2`, `3`) | `BillingSeriesColumnTranslator.toColumn(...)` |
| `NoteNumber` | Número del albarán | Parte de la clave de búsqueda |
| `DocumentDates.orderDate` | Fecha del pedido | Única fecha obligatoria |
| `DocumentDates.issueDate` | Fecha de emisión | Opcional |
| `DocumentDates.deliveryDate` | Fecha de entrega | Opcional |
| `References.*` | Columna propia por referencia (propuesta) | Tres columnas o una tabla auxiliar |
| `SalesCustomer.code` | Código de cliente | — |
| `SalesCustomer.tradeName` | Nombre comercial del cliente | Derivado: puede no hacer falta persistirlo |
| `commercialAgent` | Columna propia (propuesta) | `Optional<AgentName>` |
| `PaymentMethod` | Forma de pago + días + intervalo + nº de pagos | `shared/.../payment/PaymentMethod` |
| `BillingType` | Periodicidad de facturación | `shared/.../payment/BillingType` |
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
| `ShippingDetails.transportType` | Tipo de porte (`PAID` / `DUE`) | Convención **sin contrastar** con el ERP |
| `ShippingDetails.deliveryAddress` | Dirección de entrega | `Address` de `shared` |
| `ShippingDetails.carrier` | Transportista (código + nombre) | `Carrier` |
| `ShippingDetails.packageCount` | Número de bultos | `PackageCount` |
| `ShippingDetails.weight` | Peso del envío | `Weight` (`kilograms`) |
| `ShippingDetails.tracking` | Seguimiento (código + URL) | `Tracking` |
| `ShippingDetails.freightCost` | Coste de portes | `Amount`; debe coincidir con la divisa del documento |
| `DocumentObservations.publicObservations` | Observaciones públicas | `ObservationText` |
| `DocumentObservations.internalObservations` | Observaciones internas | `ObservationText` |
| `SalesNoteLine.hierarchy.lineNumber` | Correlativo físico de línea | Orden ascendente obligatorio (§6.2) |
| `SalesNoteLine.hierarchy.role` | `comentar` con prefijo (§6.3) | `STD` / `PACK_HDR` / `PACK_ITEM` / `WORKSHOP_EXT` / `WARRANTY_EXT` |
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

---

## 7. Riesgos, follow-ups y deuda conocida

| # | Tema | Descripción | Origen |
|---|---|---|---|
| R1 | **Importes con signo** | `Amount` es no negativo, así que un abono no es representable a nivel de línea ni de cabecera. Se necesita un **VO monetario firmado** (ADR pendiente). Hoy el abono se modela a nivel de documento (serie `RECTIFYING`). | `odd/tasks/sales-note-lines-hierarchy.md`, follow-up 1 |
| R2 | **Convención de portes `PAID`/`DUE`** | El dominio tolera ambas lecturas (A12 tolera el coste de portes). Hay que confirmar cuál aplica en Wingest y fijar la regla. | `odd/tasks/sales-note-lines-hierarchy.md`, follow-up 2 |
| R3 | **Techo de `LineDescription` (250)** | Provisional, pendiente de contrastar con la columna real de Wingest. | follow-up 3 |
| R4 | **Techo de `IntrastatCode` (12)** | Provisional, pendiente de contrastar con la columna real de Wingest. | follow-up 3 |
| R5 | **`Weight.ZERO` en los portes** | Decidir si el peso de un bulto puede ser cero o debe ser nulo. `ShippingDetails.weight` es opcional, y `Weight.ZERO` es un valor legítimo. | follow-up 4 |
| R6 | **Línea hija sin padre en el camino de bypass** | El agregado no la rechaza (§5.4). Decidir si `SalesNote.create` debe validarla, dado que `LineHierarchy.create` sí lo hace. | follow-up 5 |
| R7 | **Cobertura de la infraestructura de persistencia** | No existe `sales/note/infrastructure/`: falta la entidad JPA, el mapper `Domain ↔ Entity`, el adaptador JDBC, el contrato real de `ErpSalesNoteGateway` (hoy vacío) y el DTO + controller. | §6 |
| R8 | **Tests de integración de RF-7** | No hay ningún `*IT` para el albarán: falta el IT contra SQL Server real (Testcontainers) que cubra create/update y la relectura con `DocumentTotals.matches(...)`. | §6, §8 |
| R9 | **ADR de la divisa del documento** | El invariante de coherencia de divisa del agregado y la regla "el euro es la moneda de referencia" son decisiones arquitectónicas que aún **no** están en `docs/architecture/adr/`. | `odd/tasks/sales-note-currency-support.md`, follow-up 1 |
| R10 | **Comparación posicional del desglose** | `DocumentTotals.matches(...)` compara el desglose por posición: el mismo conjunto en otro orden se reporta como distinto. | `odd/tasks/sales-note-totals-and-breakdown.md`, hallazgo R3-2 |
| R11 | **`DocumentVatRates` por bypass puede sostener un `Map` mutable** | Sólo `create(...)` devuelve una copia inmutable; el constructor canónico guarda el mapa tal cual. | `odd/tasks/sales-note-header-draft.md`, follow-up 2 |
| R12 | **Consistencia base/importe de IRPF** | `Withholding` no verifica `amount == base × rate`. Decisión deliberada: el importe redondeado del ERP puede no coincidir con el cálculo exacto. | `odd/tasks/sales-note-header-draft.md`, follow-up 1 |
| R13 | **`DocumentTotals.create` con `Amount.value() == null`** | Puede fallar con `NullPointerException` en vez de `InvalidSalesNoteValueException`. Hoy es inalcanzable por la vía validada, pero el bypass lo hace posible. | `odd/tasks/sales-note-totals-and-breakdown.md`, hallazgo R3-1 |
| R14 | **Reglas de orden entre fechas** | `DocumentDates` no impide que `issueDate` sea anterior a `orderDate`. No hay evidencia de negocio para afirmarlo. | `odd/tasks/sales-note-group-header-vos.md`, follow-up 1 |

---

## 8. Verificación y trazabilidad

### 8.1 Ficheros del dominio documentados

**Entidades y excepciones** (`sales/src/main/java/com/digalco/erp/sales/note/domain/`):

```
entities/SalesNote.java
entities/SalesNoteLine.java
exception/InvalidSalesNoteException.java
exception/InvalidSalesNoteValueException.java
```

**Value objects** (`sales/src/main/java/com/digalco/erp/sales/note/domain/valueobjects/`):

```
BatchNumber.java            BillingSeries.java          Carrier.java
DocumentCurrency.java        DocumentDates.java           DocumentObservations.java
DocumentTotals.java          DocumentVatRates.java        LineBatchAllocation.java
LineCommercialPricing.java   LineDescription.java         LineDiscount.java
LineHierarchy.java           LineNumber.java              LineRole.java
LineTaxInfo.java             NoteNumber.java              NoteReference.java
PackageCount.java            Quantity.java                References.java
SalesCustomer.java           SerialNumber.java            ShippingDetails.java
TaxConfiguration.java        Tracking.java
VatBreakdownLine.java        VatExemption.java            VatRate.java
WarrantyCoverage.java        WarrantyType.java            Weight.java
Withholding.java
```

**VOs compartidos utilizados**
(`shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/`):

```
address/Address.java            fiscal/Exercise.java
fiscal/IntrastatCode.java      identity/Code.java
identity/ProductSku.java
money/Amount.java               money/Currency.java
money/ExchangeRate.java         name/AgentName.java
name/TradeName.java             payment/BillingType.java
payment/PaymentMethod.java      payment/PaymentMethodName.java
shipping/ShippingServiceName.java  shipping/TransportType.java
tax/ProductVatType.java         tax/VatRegime.java
tax/WithholdingRate.java        temporal/Date.java
text/ObservationText.java
```

**Puertos** (`sales/src/main/java/com/digalco/erp/sales/note/application/ports/`):

```
ErpSalesNoteGateway.java   (interfaz vacía — sin métodos)
```

**Documentos de diseño previos** (`odd/tasks/`):

```
sales-note-header-draft.md          sales-note-group-header-vos.md
sales-note-commercial-agent.md      sales-note-currency-support.md
sales-note-rename-observations.md   sales-note-lines-hierarchy.md
sales-note-line-serials-and-batches.md  sales-note-totals-and-breakdown.md
```

**ADRs relevantes** (`docs/architecture/adr/`):

```
ADR-007-two-path-vo-construction.md   (doble vía de construcción)
ADR-009-politica-truncado-campos-sync-erp.md   (truncado round-trip vs derivado)
ADR-012-jpa-upsert-natural-pk.md       (UPSERT por clave natural)
ADR-024-english-only-codebase-language-convention.md   (idioma del código)
```

### 8.2 Trazabilidad invariante ↔ test

Ficheros de test en
`sales/src/test/java/com/digalco/erp/sales/note/domain/`.

| Invariante | Fichero de test | Test relevante |
|---|---|---|
| A1 — `lineNumber` duplicado | `entities/SalesNoteLinesIntegrityTest.java` | `two_lines_with_the_same_line_number_are_rejected` |
| A2 — padre inexistente | `entities/SalesNoteLinesIntegrityTest.java` | `a_line_whose_parent_does_not_exist_is_rejected` |
| A3 — precedencia numérica | `entities/SalesNoteLinesIntegrityTest.java` | `a_line_whose_parent_has_a_greater_line_number_is_rejected` |
| A4 — padre de componente = pack header | `entities/SalesNoteLinesIntegrityTest.java` | `a_pack_component_hanging_from_a_standalone_line_is_rejected` |
| A5 — padre de extensión | `entities/SalesNoteLinesIntegrityTest.java` | `a_workshop_extension_hanging_from_a_pack_header_is_rejected`, `a_workshop_extension_hanging_from_a_standalone_line_is_accepted`, `a_warranty_extension_hanging_from_a_pack_component_is_accepted` |
| A6 — pack header sin padre | `entities/SalesNoteLinesIntegrityTest.java` | `a_pack_header_with_a_parent_line_number_is_rejected` |
| A7 — pack con componentes | `entities/SalesNoteLinesIntegrityTest.java` | `a_pack_header_without_components_is_rejected`, `a_note_with_a_pack_header_and_one_main_component_is_accepted` |
| A8 — exactamente un componente principal | `entities/SalesNoteLinesIntegrityTest.java` | `a_pack_with_two_main_components_is_rejected`, `a_pack_without_a_main_component_is_rejected` |
| A9 — el principal es el primero | `entities/SalesNoteLinesIntegrityTest.java` | `a_pack_whose_main_component_is_not_the_first_one_is_rejected` |
| A10 — divisa de las líneas | `entities/SalesNoteLinesIntegrityTest.java` | `a_line_in_a_currency_other_than_the_document_currency_is_rejected` |
| A11 — pack header con total cero | `entities/SalesNoteLinesIntegrityTest.java` | `a_pack_header_with_a_non_zero_line_total_is_rejected` |
| A12 — cuadre con el desglose | `entities/SalesNoteLinesIntegrityTest.java` | `lines_that_do_not_match_the_taxable_base_are_rejected`, `a_taxable_base_that_includes_the_freight_cost_is_accepted`, `a_taxable_base_that_does_not_match_the_lines_nor_the_freight_cost_is_rejected` |
| Cabecera: obligatorios | `entities/SalesNoteTest.java` | `create_with_null_exercise_is_rejected`, `create_with_null_series_is_rejected`, `create_with_null_number_is_rejected`, `create_with_null_dates_is_rejected`, `create_with_null_references_is_rejected`, `create_with_null_observations_is_rejected`, `create_with_null_customer_is_rejected`, `create_with_null_tax_configuration_is_rejected`, `create_with_null_document_currency_is_rejected`, `create_with_null_totals_is_rejected` |
| Cabecera: opcionales | `entities/SalesNoteTest.java` | `create_accepts_null_optional_fields`, `create_accepts_a_note_without_shipping_details_and_without_withholding` |
| Cabecera: divisa de totales | `entities/SalesNoteTest.java` | `create_rejects_totals_in_a_currency_other_than_the_document_currency` |
| Cabecera: divisa de portes y retención | `entities/SalesNoteTest.java` | `create_rejects_a_freight_cost_in_a_currency_other_than_the_document_currency`, `create_rejects_a_withholding_base_in_a_currency_other_than_the_document_currency`, `create_rejects_a_withholding_amount_in_a_currency_other_than_the_document_currency`, `create_accepts_a_freight_cost_and_a_withholding_in_the_document_currency` |
| Cabecera: coherencia de la retención | `entities/SalesNoteTest.java` | `create_rejects_a_withholding_amount_that_does_not_match_the_tax_configuration`, `create_rejects_a_withholding_amount_when_the_tax_configuration_applies_no_withholding`, `create_accepts_a_withholding_amount_matching_the_tax_configuration` |
| Cabecera: agente comercial | `entities/SalesNoteTest.java` | `create_with_a_commercial_agent_exposes_it_through_the_accessor`, `create_without_a_commercial_agent_exposes_an_empty_commercial_agent`, `create_with_a_commercial_agent_without_a_value_exposes_an_empty_commercial_agent` |
| Cabecera: moneda y tipo de cambio | `entities/SalesNoteTest.java` | `create_with_the_euro_document_currency_exposes_the_euro_and_the_unit_exchange_rate`, `create_with_a_foreign_document_currency_exposes_the_currency_and_the_informed_exchange_rate` |
| Cabecera: identidad y `toString` | `entities/SalesNoteTest.java` | `two_notes_with_same_business_key_are_equal`, `two_notes_with_same_exercise_and_number_but_different_series_are_equal`, `note_with_different_number_is_not_equal`, `note_with_different_exercise_is_not_equal`, `toString_of_bypass_built_note_does_not_fail_on_null_fields` |
| Immutabilidad de las líneas | `entities/SalesNoteLinesIntegrityTest.java` | `the_lines_of_a_note_are_immutable` |
| Línea: obligatorios | `entities/SalesNoteLineTest.java` | `create_with_a_null_hierarchy_is_rejected`, `create_with_a_null_sku_is_rejected`, `create_with_a_null_description_is_rejected`, `create_with_a_null_weight_is_rejected`, `create_with_a_null_quantity_is_rejected`, `create_with_a_null_warranty_is_rejected`, `create_with_a_null_pricing_is_rejected`, `create_with_a_null_tax_info_is_rejected` |
| Línea: bypass | `entities/SalesNoteLineTest.java` | `the_canonical_constructor_accepts_nulls_without_validating`, `the_canonical_constructor_keeps_a_null_intrastat_code_as_an_empty_optional` |
| Línea: delegados y `intrastatCode` | `entities/SalesNoteLineTest.java` | `create_exposes_the_delegated_hierarchy_values`, `create_exposes_the_delegated_pricing_and_tax_values`, `create_keeps_the_intrastat_code_when_it_is_present`, `create_normalises_a_null_intrastat_code_to_an_empty_optional` |
| Trazabilidad T1–T7 | `entities/SalesNoteLineTraceabilityTest.java` | `a_line_with_serial_numbers_and_batch_allocations_at_the_same_time_is_rejected`, `a_line_with_duplicate_serial_numbers_is_rejected`, `a_line_whose_serial_number_count_differs_from_the_quantity_is_rejected`, `a_credit_note_line_accepts_as_many_serial_numbers_as_the_absolute_quantity`, `a_line_whose_batch_allocations_do_not_sum_to_the_quantity_is_rejected`, `a_line_with_duplicate_batch_numbers_is_rejected`, `a_credit_note_line_accepts_batch_allocations_with_negative_quantities`, `a_pack_header_line_with_serial_numbers_is_rejected`, `a_pack_header_line_with_batch_allocations_is_rejected`, `a_workshop_extension_line_with_serial_numbers_is_rejected`, `a_workshop_extension_line_with_batch_allocations_is_rejected`, `a_warranty_extension_line_with_serial_numbers_is_rejected`, `a_warranty_extension_line_with_batch_allocations_is_rejected`, `a_line_without_traceability_is_not_tracked`, `a_line_with_one_serial_number_per_unit_is_tracked_by_serial_numbers`, `a_line_whose_batch_allocations_sum_to_the_quantity_is_tracked_by_batches` |
| `LineHierarchy` | `valueobjects/LineHierarchyTest.java` | Reglas de rol, padre y componente principal |
| `LineNumber` | `valueobjects/LineNumberTest.java` | Número de línea > 0 |
| `LineDescription` | `valueobjects/LineDescriptionTest.java` | Descripción no vacía, ≤ 250 |
| `Quantity` | `valueobjects/QuantityTest.java` | Cantidad ≠ 0, escala 3 |
| `IntrastatCode` (shared) | `shared/.../fiscal/IntrastatCodeTest.java` | Saneado, longitud, alfanumerícidad, centinelas, vía `find` |
| `WarrantyCoverage` | `valueobjects/WarrantyCoverageTest.java` | Garantías y días |
| `LineDiscount` | `valueobjects/LineDiscountTest.java` | Cascada, importe fijo, `expression()` |
| `LineCommercialPricing` | `valueobjects/LineCommercialPricingTest.java` | Bruto, descuento, total |
| `LineTaxInfo` | `valueobjects/LineTaxInfoTest.java` | Tipo de IVA y tipo impositivo |
| `SerialNumber` | `valueobjects/SerialNumberTest.java` | Número de serie |
| `BatchNumber` | `valueobjects/BatchNumberTest.java` | Número de lote |
| `LineBatchAllocation` | `valueobjects/LineBatchAllocationTest.java` | Asignación de lote |
| `Weight` | `valueobjects/WeightTest.java` | Peso y `Weight.ZERO` |
| `BillingSeries` | `valueobjects/BillingSeriesTest.java` | Series y códigos |
| `NoteNumber` | `valueobjects/NoteNumberTest.java` | Número de albarán |
| `NoteReference` | `valueobjects/NoteReferenceTest.java` | Referencia no vacía |
| `References` | `valueobjects/ReferencesTest.java` | Referencias y `empty()` |
| `SalesCustomer` | `valueobjects/SalesCustomerTest.java` | Cliente del albarán |
| `DocumentCurrency` | `valueobjects/DocumentCurrencyTest.java` | Divisa y tipo de cambio |
| `DocumentDates` | `valueobjects/DocumentDatesTest.java` | Fechas del documento |
| `DocumentObservations` | `valueobjects/DocumentObservationsTest.java` | Observaciones y `empty()` |
| `ShippingDetails` | `valueobjects/ShippingDetailsTest.java` | Logística y `freightVatType()` |
| `Carrier` | `valueobjects/CarrierTest.java` | Transportista |
| `PackageCount` | `valueobjects/PackageCountTest.java` | Número de bultos |
| `Tracking` | `valueobjects/TrackingTest.java` | Seguimiento |
| `TaxConfiguration` | `valueobjects/TaxConfigurationTest.java` | `rateFor` y exenciones |
| `VatRate` | `valueobjects/VatRateTest.java` | Tipo impositivo |
| `DocumentVatRates` | `valueobjects/DocumentVatRatesTest.java` | Tabla de tipos |
| `VatExemption` | `valueobjects/VatExemptionTest.java` | Exención de IVA |
| `Withholding` | `valueobjects/WithholdingTest.java` | Retención |
| `DocumentTotals` | `valueobjects/DocumentTotalsTest.java` | Las cuatro igualdades, `matches`, `usesCurrency` |
| `VatBreakdownLine` | `valueobjects/VatBreakdownLineTest.java` | Divisa, signo, total, línea no vacía |
| Arquitectura de la capa `application` | `sales/src/test/java/com/digalco/erp/sales/architecture/ApplicationLayerDependencyTest.java` | Guard de dependencias |

### 8.3 Comando de verificación

```bash
./mvnw -pl sales test
```

Ejecuta la suite unitaria y de slice del módulo `sales` (JUnit 5 + AssertJ). No
requiere Docker: los tests de integración (`*IT`) sólo corren con `./mvnw verify`.

> Nota de entorno (AGENTS.md §6.1): `JAVA_HOME` debe apuntar al JDK 25 antes de
> invocar `./mvnw`:
>
> ```bash
> export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
> export PATH="$JAVA_HOME/bin:$PATH"
> ```
