# Catálogo de payloads de prueba — sincronización de albaranes de venta (RF-7)

| Campo | Valor |
|---|---|
| **Módulo** | `sales` — subdominio `note` |
| **Endpoint** | `POST /api/sales-notes/sync` |
| **Requisito** | RF-7 (sincronización del albarán de venta) |
| **Paquete** | `com.digalco.erp.sales.note.infrastructure.http.controller` |
| **Estado** | Payloads **verificados en vivo** contra la aplicación con perfil `test` (H2 + `data.sql`), 2026-11-04. Los status de error se han **actualizado** a la taxonomía vigente (ADR-050 / ADR-058): las invariantes del dominio responden **400**, no 422 (ver §1.4 y §5) |
| **Idioma** | prosa en castellano; identificadores, literales y mensajes en inglés (ADR-024) |
| **Alcance** | Catálogo de payloads JSON que cubren los cinco `LineRole` (`STANDALONE`, `PACK_HEADER`, `PACK_COMPONENT`, `WORKSHOP_EXTENSION`, `WARRANTY_EXTENSION`) con **datos reales del seed**, las reglas de Datom sobre los artículos `AMP*` (§0.2), el **descuento de línea** (caso I) y las invariantes de jerarquía, de contenido (A13) y de trazabilidad que el agregado rechaza (casos X) |
| **Decisiones cerradas** | ADR-031 (existencia del cliente), ADR-032 (existencia de la forma de pago), ADR-033 (existencia de los artículos), ADR-034 (jerarquía de líneas en `albfacli.COMENTAR`), ADR-041/ADR-042 (token de wire de la serie), ADR-053 (identidad tipada `SalesNoteId`), ADR-050/ADR-058 (contrato HTTP canónico) |

---

## 0. Para qué sirve este documento

Un catálogo de payloads **listos para probar a mano** contra el endpoint de
sincronización, con los cinco roles de línea y los errores que cada invariante
de la jerarquía produce. Todo lo que hay aquí se ejecutó contra la aplicación
real y las respuestas que se documentan son las observadas, no las esperadas.

Los datos que el endpoint exige y que este documento usa **sólo** del seed
`app/src/main/resources/data.sql`:

| Dato | Valor | Dónde vive |
|---|---|---|
| Cliente | `205` / `GRUPO DIGALCO` | fila `clientes` del seed |
| Forma de pago | `Recibo a la Vista` (código `G0`) | fila `forpag` del seed |
| Artículos | `HP00124`, `HP00156`, `HP01624`, `HP01702`, `DELL01665`, `AMP00014`, `AMP00025`, `TECUSB`, `RATUSB` | filas `articulo` del seed |

### 0.1 Mapa de la documentación de `sales/note`

| Artefacto | Foco | Cuándo consultarlo |
|---|---|---|
| [`sales-note-domain-design.md`](sales-note-domain-design.md) | Documento **integral** del subdominio: aggregate root, entidad de línea, VOs de cabecera y de línea (incluida la identidad tipada `SalesNoteId`), liquidación fiscal, invariantes A1..A14, persistencia real en Wingest y contrato HTTP | Lectura completa del subdominio |
| [`sales-note-aggregate-root-spec.md`](sales-note-aggregate-root-spec.md) | **Especificación técnica normativa de la raíz**: identidad (`SalesNoteId`, ADR-053), ciclo de vida, consolidación fiscal, invariantes de agregación | Cuando el cambio afecta a la cabecera o a las reglas entre cabecera y líneas |
| **`sales-note-postman-payloads.md`** (este fichero) | **Catálogo de payloads JSON** verificados contra el endpoint: los cinco `LineRole` y las invariantes de jerarquía | Pruebas manuales (Postman / `curl`) y referencia de qué se persiste en `COMENTAR` |
| [`sales-note-audit-postman-payloads.md`](sales-note-audit-postman-payloads.md) | **Catálogo de payloads de la auditoría de consistencia** (RF-7d): unitario y por lotes, con sus respuestas observadas | Contrastar lo que Datom envía con lo que el ERP tiene almacenado |
| [`sync-sales-note-usecase-ports.svg`](sync-sales-note-usecase-ports.svg) | Puertos y adaptadores del caso de uso de **sincronización**: controller, caso de uso, mapper, colaboradores y los cuatro puertos de salida | Modificar el camino de escritura |
| [`delete-sales-note-usecase-ports.svg`](delete-sales-note-usecase-ports.svg) | Puertos y adaptadores del caso de uso de **borrado** | Modificar el borrado |
| [`audit-sales-notes-usecase-ports.svg`](audit-sales-notes-usecase-ports.svg) | Puertos y adaptadores de la **auditoría** (unitaria y por lotes) | Modificar la auditoría |
| [`sales-note-overview.svg`](sales-note-overview.svg) | Forma del agregado sin ruido | Orientación en 30 segundos |
| [`sales-note-header.svg`](sales-note-header.svg) | Detalle de cabecera y totales | Modificar un VO de cabecera |
| [`sales-note-lines.svg`](sales-note-lines.svg) | Detalle de `SalesNoteLine`: jerarquía, producto, valoración, fiscalidad y trazabilidad | Modificar una línea |

### 0.2 La regla de Datom: los artículos `AMP*` son ampliaciones

> **Esta sección es la que fija el criterio de todos los payloads de este catálogo.**

En el catálogo de Datom, los códigos que empiezan por **`AMP`** son
**ampliaciones** (cambios de configuración, trabajos de taller) o **extensiones**
(garantía adicionales). Un artículo `AMP*`:

- **no puede ser una línea por sí solo** — ni `STANDALONE` ni `PACK_COMPONENT`;
- **siempre cuelga de otro producto**, que es la línea que aporta la unidad
  física a la que se aplica;
- **no es un componente del pack**: dentro de un kit, la ampliación cuelga del
  componente al que amplía, no de la cabecera del pack.

| Artículo | Descripción en el catálogo | Qué amplía | Con qué es compatible |
|---|---|---|---|
| `AMP00014` | Cambio a Disco SSD 480 Gb. | Ampliación de **taller** (hardware) | Ordenador o portátil: `HP00124`, `HP00156`, `HP01624` |
| `AMP00025` | Extensión Garantía a 2 años | Extensión de **garantía** | **Cualquier** producto: ordenador, portátil, tablet, impresora, ratón… |

**Qué hace el bridge con esta regla: nada.** El bridge no conoce el catálogo de
Datom ni sus compatibilidades; **transcribe** lo que Datom le manda. La regla es
de Datom, así que un `AMP*` aislado llega al ERP Externo tal cual, sea cual sea su
árbol.

Lo que sí hace el bridge es traducir el árbol de Datom al `LineRole` del modelo:

| Árbol de Datom | `LineRole` | Padre admisible |
|---|---|---|
| Producto suelto | `STANDALONE` | — |
| Cabecera de kit | `PACK_HEADER` | — |
| Componente de kit | `PACK_COMPONENT` | `PACK_HEADER` |
| Ampliación de taller (`AMP*`) | `WORKSHOP_EXTENSION` | `STANDALONE` o `PACK_COMPONENT` |
| Extensión de garantía (`AMP*`) | `WARRANTY_EXTENSION` | `STANDALONE` o `PACK_COMPONENT` |

**Consecuencia para este catálogo:** ningún payload coloca un `AMP*` como línea
autónoma ni como componente de pack. Todos los `AMP*` cuelgan de un producto, y
el caso **F** reproduce exactamente el kit que describe Datom (ordenador +
monitor + teclado + ratón, con el ordenador llevando su ampliación dentro).

### 0.3 Composición real de los kits

En Datom un **kit** no es un artículo suelto con descuento: es una cabecera con
sus componentes. Las composiciones habituales son:

- **ordenador + teclado + ratón**, o
- **ordenador + monitor + teclado + ratón**.

La cabecera del pack **no lleva importe** (es un contenedor: `0.00`) y su `sku`
es el artículo que Datom usa como **código del kit**; el precio real vive en los
hijos, que son los que se liquidan.

---

## 1. Cómo ejecutar las pruebas

### 1.1 Arranque

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl app spring-boot:run
```

El perfil activo por defecto es `test` (ver `app/src/main/resources/application.yml`): la
aplicación arranca contra el **H2 en memoria** con el seed de `data.sql` aplicado, así que el
cliente, la forma de pago y los artículos de este catálogo existen de verdad.

### 1.2 Cabeceras HTTP

```bash
curl -s -i -X POST "http://localhost:8086/api/sales-notes/sync" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer local-dev-token-change-me" \
  --data-binary @A-standalone.json
```

| Cabecera | Valor | Por qué |
|---|---|---|
| `Content-Type` | `application/json` | El cuerpo es un `SalesNoteDto` |
| `Authorization` | `Bearer <erp.security.token>` | `SecurityConfig` protege `/api/sales-notes/**`; el token del perfil `test` es `local-dev-token-change-me` (`app/src/main/resources/application-test.yml`) |

> **No hay `context-path`.** El endpoint vive en `/api/sales-notes/sync`, no bajo `/api/v1`: no
> existe `server.servlet.context-path` en ningún `application.yml` del repositorio (el arranque
> confirma `Tomcat started on port 8086 (http) with context path '/'`).

### 1.3 Respuesta

El controller responde **200** (nunca 201) con el **mismo `SalesNoteDto`** de la request, pero
**rehidratado desde la base de datos**: es el albarán tal y como quedó asentado en el ERP externo,
no la request devuelta tal cual.

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 9105,
  "customer": { "code": 205, "tradeName": null },
  "totals": { "taxableBase": 1375.00, "taxAmount": 288.75, "withholdingAmount": 0.00, "total": 1663.75 },
  "lines": [ { "hierarchy": { "lineNumber": 1, "role": "STANDALONE" }, "sku": "HP00156" } ]
}
```

El patrón es el canónico de los módulos hermanos (`customer`, `provider`, `catalog`):
el gateway **devuelve el albarán rehidratado** (`create` / `update` leen de vuelta lo que
el ERP tiene) y el caso de uso lo mapea a DTO → **200** (ADR-035).

> **El cuerpo no es idéntico a la request.** El ERP externo no conserva algunos campos, así que
> vuelven como ausentes: `customer.tradeName`, `references.customerOrderReference`,
> `references.webOrderReference`, `shippingDetails.deliveryAddress`, `shippingDetails.packageCount`,
> `taxConfiguration.vatExemption` (siempre `NONE`), `lines[].intrastatCode`, `lines[].batches`,
> `lines[].warranty.type` (`NONE` o `STANDARD`) y el tipo de descuento de línea (`TANDTO` colapsa el
> importe fijo). La tabla completa está en
> [`odd/tasks/sales-note-sync-response-dto.md`](../../../odd/tasks/sales-note-sync-response-dto.md).
>
> **El cuerpo tampoco lleva la acción** (`CREATED` / `UPDATED`): la respuesta es el documento,
> no un record técnico. Si Datom necesita distinguir el alta de la actualización, lo deduce del
> estado del albarán, no de un campo de la respuesta.

### 1.4 Errores

| Situación | Status | Cuerpo |
|---|---|---|
| Sin `Authorization` | **401** | — |
| JSON malformado o campo obligatorio ausente | **400** | `{"error":"validation","message":"..."}` |
| Cliente inexistente | **422** | `{"error":"customer_not_found","message":"Customer 999999 does not exist in the external ERP"}` |
| Forma de pago inexistente | **422** | `{"error":"payment_method_not_found","message":"Payment method '...' does not exist in the external ERP"}` |
| Artículo inexistente | **422** | `{"error":"product_not_found","message":"Products ... do not exist in the external ERP"}` |
| Más de 2 días de pago (Wingest no admite más) | **422** | `{"error":"validation","message":"Wingest sólo soporta hasta 2 días de pago (albarán tiene N)"}` |
| Invariante de jerarquía, de trazabilidad o de totales | **400** | `{"error":"validation","message":"Invalid sales note: ..."}` |
| Albarán ya facturado | **409** | `{"error":"already_invoiced","message":"..."}` |
| Fallo técnico (SQL de Wingest o catálogo) | **503** | `{"error":"technical_error","message":"..."}` |

> **Por qué las invariantes del dominio responden 400 y no 422.** `InvalidSalesNoteException`
> e `InvalidSalesNoteValueException` heredan de `MalformedPayloadException`: describen un
> **payload malformado**, no un invariante de negocio roto. ADR-050 hace obligatorio ese
> matiz en todo el bridge y ADR-058 lo fija en la taxonomía canónica de
> `shared/domain/exception/`. El mapeo a HTTP vive **exclusivamente** en el
> `@RestControllerAdvice` global `shared/infrastructure/http/GlobalExceptionHandler`: ningún
> controller contiene un `try/catch`.
>
> Los **422** quedan reservados para los fallos de **referencia** (`customer_not_found`,
> `payment_method_not_found`, `product_not_found`) y para los `DomainException` con código
> propio, como el exceso de días de pago.

---

## 2. Contrato del payload

`SalesNoteDto` (`com.digalco.erp.sales.note.application.dto`). Los campos marcados como
obligatorios lo son por Bean Validation (`@NotNull` / `@NotBlank`).

| Campo | Tipo | Obligatorio | Notas |
|---|---|---|---|
| `exercise` | `Integer` | sí | Ejercicio fiscal, entre 1900 y 2100 |
| `series` | `String` | sí | El token de wire **es el nombre de la constante**: `MAIN` · `RECTIFYING` · `REVERSE_CHARGE` (ADR-041/ADR-042). Los códigos físicos `1`/`2`/`3` de la columna `SERFAC` **no** viajan por el contrato |
| `number` | `Integer` | sí | Mayor que 0 |
| `dates` | `SalesNoteDatesDto` | sí | Fechas en **`dd-MM-yyyy`** (`Date.FORMAT`); sólo `orderDate` es obligatoria |
| `references` | `SalesNoteReferencesDto` | sí | Las tres referencias son opcionales |
| `customer` | `SalesNoteCustomerDto` | sí | `code` + `tradeName` |
| `commercialAgent` | `String` | no | Nombre del agente comercial |
| `paymentMethod` | `SalesNotePaymentMethodDto` | no | `paymentMethod` es el **nombre exacto** de la forma de pago del catálogo |
| `billingType` | `String` | no | `DAILY` · `WEEKLY` · `MONTHLY` · `DEPOSIT30` |
| `taxConfiguration` | `SalesNoteTaxConfigurationDto` | sí | `vatRegime` (2 caracteres `[A-Z0-9]`), `vatExemption` (`NONE` · `EXEMPT`), `vatRates` y `withholding` (`SalesNoteWithholdingDto`: `rate` obligatorio, `base` y `amount` opcionales; bloque **opcional**, si se omite el documento no lleva retención) |
| `totals` | `SalesNoteTotalsDto` | sí | **Liquidados por Datom**: deben cuadrar con las líneas. `breakdown` es la lista de `SalesNoteVatBreakdownLineDto` (`vatType`, `percentage`, `taxableBase`, `taxAmount`, `totalAmount`) |
| `shippingDetails` | `SalesNoteShippingDetailsDto` | no | `transportType` (`PAID` · `DUE`), dirección, transportista, bultos, peso, seguimiento, portes |
| `observations` | `SalesNoteObservationsDto` | sí | Ambas opcionales |
| `currency` | `SalesNoteCurrencyDto` | sí | `EUR` · `GBP` · `USD` + tipo de cambio |
| `lines` | `List<SalesNoteLineDto>` | sí | Con **al menos una** línea: una nota vacía no tiene contenido comercial y el agregado la rechaza (A13, `must contain at least one line`) |

Cada línea (`SalesNoteLineDto`) lleva `hierarchy`, `sku`, `description`, `weight`, `quantity`,
`warranty`, `pricing` y `taxInfo` obligatorios; `intrastatCode`, `serialNumbers` y `batches`
opcionales. La jerarquía (`SalesNoteLineHierarchyDto`) es `lineNumber` + `role` obligatorios, y
`parentLineNumber` / `mainComponent` opcionales.

### 2.1 Cabecera común a todos los payloads

Cambian `number`, `references`, `totals`, `shippingDetails.tracking` y `lines`; el resto es
literal:

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 9101,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9101",
    "customerOrderReference": "CUST-9101",
    "webOrderReference": "WEB-9101"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [10, 20],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "STANDARD",
        "rate": 21.00
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 2,
    "weight": 12.500,
    "tracking": {
      "code": "TRK-9101",
      "url": "https://tracking.example.com/9101"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "…",
    "internalObservations": "…"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  }
}
```

---

## 3. Catálogo de payloads

| # | `number` | Roles | Resultado observado |
|---|---|---|---|
| **A** | 9101 | `STANDALONE` | **200** |
| **B** | 9102 | `PACK_HEADER`, `PACK_COMPONENT` | **200** |
| **C** | 9103 | `PACK_HEADER`, `PACK_COMPONENT`, `WORKSHOP_EXTENSION` | **200** |
| **D** | 9104 | `PACK_HEADER`, `PACK_COMPONENT`, `WARRANTY_EXTENSION` | **200** |
| **E** | 9105 | `STANDALONE`, `WORKSHOP_EXTENSION`, `WARRANTY_EXTENSION`, `PACK_HEADER`, `PACK_COMPONENT` | **200** |
| **F** | 9106 | `PACK_HEADER`, `PACK_COMPONENT`, `WORKSHOP_EXTENSION` | **200** |
| **G** | 9107 | `STANDALONE`, `WARRANTY_EXTENSION` | **200** |
| **H** | 9108 | `STANDALONE`, `WARRANTY_EXTENSION` | **200** |
| **I** | 9116 | `STANDALONE` | **200** |
| **J** | 9117 | `STANDALONE` | **200** |
| **X1** | 9109 | `PACK_HEADER` | **400 `validation` — `a pack header requires at least one pack component`** |
| **X2** | 9110 | `STANDALONE`, `PACK_COMPONENT` | **400 `validation` — `the parent of a pack component must be a pack header`** |
| **X3** | 9111 | `PACK_HEADER`, `PACK_COMPONENT` | **400 `validation` — `a pack header requires exactly one main component`** |
| **X4** | 9112 | `STANDALONE`, `WORKSHOP_EXTENSION` | **400 `validation` — `orphan line: the parent line does not exist`** |
| **X5** | 9113 | `PACK_HEADER`, `PACK_COMPONENT`, `WORKSHOP_EXTENSION` | **400 `validation` — `the parent of an extension must be a standalone line or a pack component`** |
| **X6** | 9114 | `STANDALONE`, `WORKSHOP_EXTENSION` | **400 `validation` — `a WORKSHOP_EXTENSION line must not carry serial numbers`** |
| **X7** | 9115 | `STANDALONE` | **400 `validation` — `must contain exactly one serial number per unit of the line quantity`** |

> El caso **I** usa el albarán `9116` y el caso **J** el `9117` —los siguientes de la serie— para
> **no renumerar** los casos de error `X1..X7` (`9109..9115`), que ya están verificados tal cual.

### 3.1 Reglas de la jerarquía que el agregado aplica

Las invariantes viven en `SalesNote.requireLineHierarchy` / `requirePacks` (spec del agregado,
§"invariantes de agregación"):

| Regla | Error cuando se incumple |
|---|---|
| El número de línea es único | `duplicated line number` |
| La línea padre existe | `orphan line: the parent line does not exist` |
| El padre tiene número **menor** que el hijo | `the parent line number must be lower than the line number` |
| El padre de un `PACK_COMPONENT` es una cabecera de pack | `the parent of a pack component must be a pack header` |
| El padre de una extensión es `STANDALONE` o `PACK_COMPONENT` | `the parent of an extension must be a standalone line or a pack component` |
| Una cabecera de pack tiene **al menos un** componente | `a pack header requires at least one pack component` |
| Una cabecera de pack tiene **exactamente un** componente principal | `a pack header requires exactly one main component` |
| El componente principal es la **primera** línea del pack | `the main component of a pack must be the first line of the pack` |
| Una cabecera de pack **no lleva importe** (precio `0.00`) | `a pack header must have a zero line total` |
| La base del desglose de IVA es la suma de los importes de línea | `does not match the sum of the line totals '…'` |

Las tres reglas del agregado que **no** son de jerarquía pero condicionan los payloads:

| Regla | Error cuando se incumple |
|---|---|
| El documento tiene **al menos una** línea (**A13**) | `must contain at least one line` |
| Sólo la serie `RECTIFYING` admite **cantidades de línea negativas** (**A14**) | `must not be negative because the billing series 'MAIN' is not a rectifying series` |
| El signo de la cantidad lo gobierna la **serie del documento**, no la línea | (misma regla que A14, evaluada por el agregado) |

Además, `mainComponent` sólo puede ser `true` en un `PACK_COMPONENT`: un `STANDALONE` con
`mainComponent: true` lo rechaza el propio VO `LineHierarchy`.

### 3.2 Reglas de trazabilidad que el agregado aplica

`SalesNoteLine.requireTraceabilityRules` decide qué líneas pueden llevar unidades trazadas:

| Regla | Error cuando se incumple |
|---|---|
| Una línea no lleva números de serie **y** lotes a la vez | `a line cannot carry serial numbers and batch allocations at the same time` |
| Una cabecera de pack o una extensión **no** lleva números de serie ni lotes | `a PACK_HEADER line must not carry serial numbers` · `a WORKSHOP_EXTENSION line must not carry serial numbers` · `a WARRANTY_EXTENSION line must not carry serial numbers` |
| Una línea con números de serie lleva **exactamente uno por unidad** | `must contain exactly one serial number per unit of the line quantity` |
| Una línea con lotes reparte **exactamente la cantidad** | `must sum exactly to the line quantity` |

> Por eso la extensión `AMP00025` —que en el catálogo tiene `SER = 1`— **no** lleva números de
> serie en el payload: la línea de extensión describe una cobertura, no una unidad física. El
> número de serie del equipo al que se aplica viaja en la línea de ese equipo.

### 3.3 Lo que este catálogo hace con los importes

- El **importe de una línea** es `unitPrice × quantity − discount` (`LineCommercialPricing`).
- El **descuento de una línea** no es un importe: es un *bloque* (`pricing.discount`) con `kind`
  `NONE` · `PERCENTAGE_CASCADE` · `FIXED_AMOUNT`. En porcentaje son **pasos** (`percentageSteps`),
  y cada paso descuenta del importe que queda tras el anterior: `10 %` sobre `100.00` deja `90.00`.
  El importe de la línea **no viaja en el payload**: lo calcula el dominio, y los totales
  declarados deben cuadrar con la suma de los importes de línea (§3.1).
- Wingest guarda **un solo porcentaje** por línea (`TANDTO`), así que una cascada de varios pasos
  se **consolida al porcentaje efectivo** al persistir: `10 % + 5 %` se guardan como `14.50 %`
  (caso J).
- La **cabecera de un pack** vale `0.00`: el kit se liquida por sus componentes.
- La **base imponible** del albarán es la suma de los importes de línea (cabeceras de pack
  incluidas, a cero) y debe coincidir con el desglose de IVA.
- La **garantía** de una línea se persiste como `FECGAR = issueDate + warranty.days`. El tipo
  (`STANDARD`, `EXTENDED`…) no se persiste: Wingest sólo guarda la fecha de vencimiento y la
  lectura rehidrata siempre `STANDARD` (`SalesNoteLineLogisticsMapper.toDomainWarranty`).

---

## A · `STANDALONE`

Dos líneas **independientes**: un equipo base y un ratón. Ninguna línea cuelga de otra y
ninguna es una ampliación.

**Resultado observado:** `200` (el cuerpo es el albarán rehidratado)

### Payload — `number` 9101

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 9101,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9101",
    "customerOrderReference": "CUST-9101",
    "webOrderReference": "WEB-9101"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "STANDARD",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 1215.00,
    "taxAmount": 255.15,
    "withholdingAmount": 0.00,
    "total": 1470.15,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 21.00,
        "taxableBase": 1215.00,
        "taxAmount": 255.15,
        "totalAmount": 1470.15
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 1,
    "weight": 6.620,
    "tracking": {
      "code": "TRK-9101",
      "url": "https://tracking.example.com/9101"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Albarán con líneas independientes, sin jerarquía",
    "internalObservations": "A · STANDALONE"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "STANDALONE"
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 800.00,
        "unitPrice": 1200.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "HP8000ELITE-8X2R51"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "STANDALONE"
      },
      "sku": "RATUSB",
      "description": "Ratón USB Reacondicionado",
      "weight": 0.120,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 5.00,
        "unitPrice": 15.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "RAT-5LD73M"
      ]
    }
  ]
}
```

---

## B · `PACK_HEADER` + `PACK_COMPONENT`

El **kit mínimo**: ordenador + teclado + ratón. La línea 1 es la cabecera (el código del kit,
precio `0.00`, es un contenedor) y las líneas 2, 3 y 4 son sus componentes. La línea 2 es el
**componente principal** (`mainComponent: true`) y por tanto debe ser la de número de línea más
bajo del pack.

**Resultado observado:** `200` (el cuerpo es el albarán rehidratado)

### Payload — `number` 9102

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 9102,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9102",
    "customerOrderReference": "CUST-9102",
    "webOrderReference": "WEB-9102"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "STANDARD",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 1240.00,
    "taxAmount": 260.40,
    "withholdingAmount": 0.00,
    "total": 1500.40,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 21.00,
        "taxableBase": 1240.00,
        "taxAmount": 260.40,
        "totalAmount": 1500.40
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 1,
    "weight": 7.070,
    "tracking": {
      "code": "TRK-9102",
      "url": "https://tracking.example.com/9102"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Kit de ordenador, teclado y ratón",
    "internalObservations": "B · PACK_HEADER + PACK_COMPONENT"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "PACK_HEADER"
      },
      "sku": "HP00124",
      "description": "KIT ORDENADOR HP 8300 + TECLADO Y RATÓN USB",
      "weight": 7.070,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 0.00,
        "unitPrice": 0.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": true
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 800.00,
        "unitPrice": 1200.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "HP8000ELITE-8X2R51"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 3,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": false
      },
      "sku": "TECUSB",
      "description": "Teclado USB Reacondicionado",
      "weight": 0.450,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 8.00,
        "unitPrice": 25.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "TEC-9WQ22Z"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 4,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": false
      },
      "sku": "RATUSB",
      "description": "Ratón USB Reacondicionado",
      "weight": 0.120,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 5.00,
        "unitPrice": 15.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "RAT-5LD73M"
      ]
    }
  ]
}
```

---

## C · pack + `WORKSHOP_EXTENSION`

Una **ampliación de taller** (`AMP00014`, cambio de disco) colgando del **componente principal
del pack** —el ordenador—, no de la cabecera. Ésta es la forma real del artículo `AMP*`: hijo del
producto al que amplía.

**Resultado observado:** `200` (el cuerpo es el albarán rehidratado)

### Payload — `number` 9103

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 9103,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9103",
    "customerOrderReference": "CUST-9103",
    "webOrderReference": "WEB-9103"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "STANDARD",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 1300.00,
    "taxAmount": 273.00,
    "withholdingAmount": 0.00,
    "total": 1573.00,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 21.00,
        "taxableBase": 1300.00,
        "taxAmount": 273.00,
        "totalAmount": 1573.00
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 1,
    "weight": 7.070,
    "tracking": {
      "code": "TRK-9103",
      "url": "https://tracking.example.com/9103"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Kit con cambio de disco en el ordenador",
    "internalObservations": "C · PACK + WORKSHOP_EXTENSION"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "PACK_HEADER"
      },
      "sku": "HP00124",
      "description": "KIT ORDENADOR HP 8300 + TECLADO Y RATÓN USB",
      "weight": 7.070,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 0.00,
        "unitPrice": 0.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": true
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 800.00,
        "unitPrice": 1200.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "HP8000ELITE-8X2R51"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 3,
        "role": "WORKSHOP_EXTENSION",
        "parentLineNumber": 2
      },
      "sku": "AMP00014",
      "description": "Cambio a Disco SSD 480 Gb. Reacondicionado",
      "weight": 0.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 20.00,
        "unitPrice": 60.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 4,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": false
      },
      "sku": "TECUSB",
      "description": "Teclado USB Reacondicionado",
      "weight": 0.450,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 8.00,
        "unitPrice": 25.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "TEC-9WQ22Z"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 5,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": false
      },
      "sku": "RATUSB",
      "description": "Ratón USB Reacondicionado",
      "weight": 0.120,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 5.00,
        "unitPrice": 15.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "RAT-5LD73M"
      ]
    }
  ]
}
```

---

## D · pack + `WARRANTY_EXTENSION`

Una **extensión de garantía** (`AMP00025`) colgando del **componente principal del pack**. La
extensión es un artículo `AMP*` con padre: nunca una línea suelta.

**Resultado observado:** `200` (el cuerpo es el albarán rehidratado)

### Payload — `number` 9104

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 9104,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9104",
    "customerOrderReference": "CUST-9104",
    "webOrderReference": "WEB-9104"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "STANDARD",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 1330.00,
    "taxAmount": 279.30,
    "withholdingAmount": 0.00,
    "total": 1609.30,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 21.00,
        "taxableBase": 1330.00,
        "taxAmount": 279.30,
        "totalAmount": 1609.30
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 1,
    "weight": 7.070,
    "tracking": {
      "code": "TRK-9104",
      "url": "https://tracking.example.com/9104"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Kit con extensión de garantía en el ordenador",
    "internalObservations": "D · PACK + WARRANTY_EXTENSION"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "PACK_HEADER"
      },
      "sku": "HP00124",
      "description": "KIT ORDENADOR HP 8300 + TECLADO Y RATÓN USB",
      "weight": 7.070,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 0.00,
        "unitPrice": 0.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": true
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 800.00,
        "unitPrice": 1200.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "HP8000ELITE-8X2R51"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 3,
        "role": "WARRANTY_EXTENSION",
        "parentLineNumber": 2
      },
      "sku": "AMP00025",
      "description": "Extensión Garantía a 2 años",
      "weight": 0.000,
      "quantity": 1.000,
      "warranty": {
        "type": "EXTENDED",
        "days": 730
      },
      "pricing": {
        "unitCost": 10.00,
        "unitPrice": 90.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 4,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": false
      },
      "sku": "TECUSB",
      "description": "Teclado USB Reacondicionado",
      "weight": 0.450,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 8.00,
        "unitPrice": 25.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "TEC-9WQ22Z"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 5,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": false
      },
      "sku": "RATUSB",
      "description": "Ratón USB Reacondicionado",
      "weight": 0.120,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 5.00,
        "unitPrice": 15.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "RAT-5LD73M"
      ]
    }
  ]
}
```

---

## E · los cinco roles a la vez

Un único albarán que ejercita **los cinco `LineRole`**: un portátil suelto con su extensión de
garantía, y un kit cuyo ordenador lleva dentro su ampliación de taller.

```
1 HP01624  Portátil HP EliteBook 840 G4
  1 AMP00025  Extensión Garantía a 2 años
2 HP00124  KIT ORDENADOR HP 8300 + TECLADO Y RATÓN USB
  1 HP00156  Ordenador HP 8000 Elite USDT
    1 AMP00014  Cambio a Disco SSD 480 Gb.
  1 TECUSB  Teclado USB
  1 RATUSB  Ratón USB
```

**Resultado observado:** `200` (el cuerpo es el albarán rehidratado)

### Payload — `number` 9105

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 9105,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9105",
    "customerOrderReference": "CUST-9105",
    "webOrderReference": "WEB-9105"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "STANDARD",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 2240.00,
    "taxAmount": 470.40,
    "withholdingAmount": 0.00,
    "total": 2710.40,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 21.00,
        "taxableBase": 2240.00,
        "taxAmount": 470.40,
        "totalAmount": 2710.40
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 2,
    "weight": 8.670,
    "tracking": {
      "code": "TRK-9105",
      "url": "https://tracking.example.com/9105"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Portátil con garantía extendida y kit con cambio de disco",
    "internalObservations": "E · los cinco roles"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "STANDALONE"
      },
      "sku": "HP01624",
      "description": "Portátil HP EliteBook 840 G4-Bateria Nueva Reacondicionado",
      "weight": 1.600,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 600.00,
        "unitPrice": 850.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "ELITE840G4-7FV19D"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "WARRANTY_EXTENSION",
        "parentLineNumber": 1
      },
      "sku": "AMP00025",
      "description": "Extensión Garantía a 2 años",
      "weight": 0.000,
      "quantity": 1.000,
      "warranty": {
        "type": "EXTENDED",
        "days": 730
      },
      "pricing": {
        "unitCost": 10.00,
        "unitPrice": 90.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 3,
        "role": "PACK_HEADER"
      },
      "sku": "HP00124",
      "description": "KIT ORDENADOR HP 8300 + TECLADO Y RATÓN USB",
      "weight": 7.070,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 0.00,
        "unitPrice": 0.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 4,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 3,
        "mainComponent": true
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 800.00,
        "unitPrice": 1200.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "HP8000ELITE-8X2R51"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 5,
        "role": "WORKSHOP_EXTENSION",
        "parentLineNumber": 4
      },
      "sku": "AMP00014",
      "description": "Cambio a Disco SSD 480 Gb. Reacondicionado",
      "weight": 0.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 20.00,
        "unitPrice": 60.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 6,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 3,
        "mainComponent": false
      },
      "sku": "TECUSB",
      "description": "Teclado USB Reacondicionado",
      "weight": 0.450,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 8.00,
        "unitPrice": 25.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "TEC-9WQ22Z"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 7,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 3,
        "mainComponent": false
      },
      "sku": "RATUSB",
      "description": "Ratón USB Reacondicionado",
      "weight": 0.120,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 5.00,
        "unitPrice": 15.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "RAT-5LD73M"
      ]
    }
  ]
}
```

---

## F · kit real — ordenador + monitor + teclado + ratón

El kit que describe Datom: la cabecera es el artículo que Datom usa como **código del kit**
(`HP00124`), el ordenador es el **componente principal** y lleva **dentro** su ampliación de
taller (`AMP00014`), y el monitor, el teclado y el ratón son el resto de componentes.

```
1 HP00124  KIT ORDENADOR HP 8300 + MONITOR IPS 24"
  1 HP00156  Ordenador HP 8000 Elite USDT
    1 AMP00014  Cambio a Disco SSD 480 Gb.
  1 DELL01665  Monitor IPS 24" DELL P2422H
  1 TECUSB  Teclado USB
  1 RATUSB  Ratón USB
```

**Resultado observado:** `200` (el cuerpo es el albarán rehidratado)

### Payload — `number` 9106

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 9106,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9106",
    "customerOrderReference": "CUST-9106",
    "webOrderReference": "WEB-9106"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "STANDARD",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 1480.00,
    "taxAmount": 310.80,
    "withholdingAmount": 0.00,
    "total": 1790.80,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 21.00,
        "taxableBase": 1480.00,
        "taxAmount": 310.80,
        "totalAmount": 1790.80
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 2,
    "weight": 12.470,
    "tracking": {
      "code": "TRK-9106",
      "url": "https://tracking.example.com/9106"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Kit de ordenador con monitor, teclado y ratón; cambio de disco en el ordenador",
    "internalObservations": "F · kit real"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "PACK_HEADER"
      },
      "sku": "HP00124",
      "description": "KIT ORDENADOR HP 8300 + MONITOR IPS 24\"",
      "weight": 12.470,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 0.00,
        "unitPrice": 0.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": true
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 800.00,
        "unitPrice": 1200.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "HP8000ELITE-8X2R51"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 3,
        "role": "WORKSHOP_EXTENSION",
        "parentLineNumber": 2
      },
      "sku": "AMP00014",
      "description": "Cambio a Disco SSD 480 Gb. Reacondicionado",
      "weight": 0.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 20.00,
        "unitPrice": 60.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 4,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": false
      },
      "sku": "DELL01665",
      "description": "Monitor IPS 24\" DELL P2422H Reacondicionado",
      "weight": 5.400,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 730
      },
      "pricing": {
        "unitCost": 110.00,
        "unitPrice": 180.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "P2422H-SN0R41"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 5,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": false
      },
      "sku": "TECUSB",
      "description": "Teclado USB Reacondicionado",
      "weight": 0.450,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 8.00,
        "unitPrice": 25.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "TEC-9WQ22Z"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 6,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": false
      },
      "sku": "RATUSB",
      "description": "Ratón USB Reacondicionado",
      "weight": 0.120,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 5.00,
        "unitPrice": 15.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "RAT-5LD73M"
      ]
    }
  ]
}
```

---

## G · extensión de garantía con cualquier producto

`AMP00025` es compatible con **cualquier** producto: aquí amplía la garantía de una
impresora. Demuestra que la compatibilidad de una ampliación es una regla de Datom, no del
bridge: el payload sólo tiene que respectar la forma del árbol.

**Resultado observado:** `200` (el cuerpo es el albarán rehidratado)

### Payload — `number` 9107

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 9107,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9107",
    "customerOrderReference": "CUST-9107",
    "webOrderReference": "WEB-9107"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "STANDARD",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 210.00,
    "taxAmount": 44.10,
    "withholdingAmount": 0.00,
    "total": 254.10,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 21.00,
        "taxableBase": 210.00,
        "taxAmount": 44.10,
        "totalAmount": 254.10
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 1,
    "weight": 8.900,
    "tracking": {
      "code": "TRK-9107",
      "url": "https://tracking.example.com/9107"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Impresora con extensión de garantía a 2 años",
    "internalObservations": "G · garantía con cualquier producto"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "STANDALONE"
      },
      "sku": "HP01702",
      "description": "Impr. HP LaserJet P2035 Reacondicionado",
      "weight": 8.900,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 7
      },
      "pricing": {
        "unitCost": 70.00,
        "unitPrice": 120.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "P2035-3RJ08K"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "WARRANTY_EXTENSION",
        "parentLineNumber": 1
      },
      "sku": "AMP00025",
      "description": "Extensión Garantía a 2 años",
      "weight": 0.000,
      "quantity": 1.000,
      "warranty": {
        "type": "EXTENDED",
        "days": 730
      },
      "pricing": {
        "unitCost": 10.00,
        "unitPrice": 90.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      }
    }
  ]
}
```

---

## H · varias unidades con varios números de serie

La misma venta de la **impresora con su extensión de garantía** (caso G), pero con **dos
unidades**: la impresora lleva **dos números de serie** y la extensión de garantía también va a
**dos unidades**, como valida Datom antes de mandar el albarán.

```
1 HP01702  Impr. HP LaserJet P2035 Reacondicionado   (2 unidades)
  1 AMP00025  Extensión Garantía a 2 años             (2 unidades)
```

Dos cosas que este caso deja claras:

- La **extensión no lleva números de serie**, aunque le corresponda una por unidad ampliada: una
  línea de extensión no es trazable (§3.2). Los seriales viajan en la línea de la impresora.
- Los seriales de una misma línea se guardan **en una sola columna**, separados por `,`
  (§4.1). El round-trip es simétrico **en la escritura**: la lectura es tolerante y parte el
  texto por `[,;]`, de modo que también acepta las filas que el bridge escribió con `;`.

**Resultado observado:** `200` (el cuerpo es el albarán rehidratado)

### Payload — `number` 9108

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 9108,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9108",
    "customerOrderReference": "CUST-9108",
    "webOrderReference": "WEB-9108"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "STANDARD",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 420.00,
    "taxAmount": 88.20,
    "withholdingAmount": 0.00,
    "total": 508.20,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 21.00,
        "taxableBase": 420.00,
        "taxAmount": 88.20,
        "totalAmount": 508.20
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 2,
    "weight": 17.800,
    "tracking": {
      "code": "TRK-9108",
      "url": "https://tracking.example.com/9108"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Dos impresoras con dos números de serie y su extensión de garantía",
    "internalObservations": "H · varias unidades con varios números de serie"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "STANDALONE"
      },
      "sku": "HP01702",
      "description": "Impr. HP LaserJet P2035 Reacondicionado",
      "weight": 8.900,
      "quantity": 2.000,
      "warranty": {
        "type": "STANDARD",
        "days": 7
      },
      "pricing": {
        "unitCost": 70.00,
        "unitPrice": 120.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "P2035-3RJ08K",
        "P2035-7WT55M"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "WARRANTY_EXTENSION",
        "parentLineNumber": 1
      },
      "sku": "AMP00025",
      "description": "Extensión Garantía a 2 años",
      "weight": 0.000,
      "quantity": 2.000,
      "warranty": {
        "type": "EXTENDED",
        "days": 730
      },
      "pricing": {
        "unitCost": 10.00,
        "unitPrice": 90.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      }
    }
  ]
}
```

---

## I · descuento porcentual en la línea

Dos líneas sueltas: la primera **sin descuento** y la segunda con un **descuento porcentual del
10 %**. Los precios son valores redondos de prueba: el bridge **transcribe** lo que Datom manda, así
que el precio de venta no sale del catálogo.

```
1 HP00156  Ordenador HP 8000 Elite USDT     (sin descuento)
2 HP01624  Portátil HP EliteBook 840 G4      (10 % de descuento)
```

### El bloque de descuento del contrato

El descuento **no** es un campo suelto de la línea (`discount`, `discountPercent`, `discountRate`…):
vive dentro de `pricing.discount` (`SalesNoteLineDiscountDto`) y es un bloque con tres campos.

| Campo | Tipo | Cuándo se usa |
|---|---|---|
| `kind` | `String` (`NONE` · `PERCENTAGE_CASCADE` · `FIXED_AMOUNT`) | siempre |
| `percentageSteps` | `List<BigDecimal>` | sólo con `PERCENTAGE_CASCADE`: **porcentajes**, no importes (0 < p ≤ 100, máx. 2 decimales) |
| `fixedAmount` | `BigDecimal` | sólo con `FIXED_AMOUNT`: el **importe** del descuento |

Los dos pasos de la cascada son acumulativos sobre lo que queda: `10 %` + `5 %` sobre `100.00`
descuentan `14.50` y dejan `85.50`. Con un solo paso (`[10.00]`) el descuento es
`100.00 × 10 % = 10.00` y la línea vale `90.00`.

### Importes del caso

| # | SKU | Cantidad | Precio | Descuento | Importe de línea |
|---|---|---|---|---|---|
| 1 | `HP00156` | 1.000 | 100.00 | — (`NONE`) | 100.00 |
| 2 | `HP01624` | 1.000 | 100.00 | 10 % (`PERCENTAGE_CASCADE`) | 90.00 |

| Concepto | Cálculo | Valor |
|---|---|---|
| Base imponible | `100.00 + 90.00` | 190.00 |
| Cuota de IVA | `190.00 × 21 %` | 39.90 |
| Total | `190.00 + 39.90` | 229.90 |

Los totales **deben** cuadrar con la suma de los importes de línea: `SalesNote.requireTotalsCoherence`
compara la base imponible del desglose con la suma de las líneas y devuelve
`400 validation — does not match the sum of the line totals '190.00'` si no coinciden.

### Qué valida este caso en Postman

- **Que el descuento porcentual se aplica al importe de la línea**: el subtotal de la línea 2 es
  `90.00`, no `100.00`.
- **Que el descuento se persiste y vuelve**: en Wingest el descuento porcentual va a `TANDTO` y el
  importe de la línea a `SUBTOT` (`90.00`); la lectura rehidrata el descuento como
  `PERCENTAGE_CASCADE` con el paso `10.00`, de modo que el round-trip es simétrico.
- **Que los totales liquidados por Datom son los que el agregado espera**: base, cuota y total
  cuadran al céntimo, así que el albarán se acepta y se guarda.

> **Por qué un descuento porcentual y no uno de importe fijo:** `TANDTO` es una **columna de
> porcentaje**, así que un `FIXED_AMOUNT` se persiste como `0.00` y vuelve como `NONE` (§1.3). Con
> `PERCENTAGE_CASCADE` el descuento sobrevive al round-trip.

**Resultado observado:** `200` (el cuerpo es el albarán rehidratado)

### Payload — `number` 9116

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 9116,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9116",
    "customerOrderReference": "CUST-9116",
    "webOrderReference": "WEB-9116"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "STANDARD",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 190.00,
    "taxAmount": 39.90,
    "withholdingAmount": 0.00,
    "total": 229.90,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 21.00,
        "taxableBase": 190.00,
        "taxAmount": 39.90,
        "totalAmount": 229.90
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 2,
    "weight": 8.100,
    "tracking": {
      "code": "TRK-9116",
      "url": "https://tracking.example.com/9116"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Albarán con una línea con descuento porcentual del 10%",
    "internalObservations": "I · descuento porcentual"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "STANDALONE"
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 80.00,
        "unitPrice": 100.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "HP8000ELITE-8X2R51"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "STANDALONE"
      },
      "sku": "HP01624",
      "description": "Portátil HP EliteBook 840 G4-Bateria Nueva Reacondicionado",
      "weight": 1.600,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 70.00,
        "unitPrice": 100.00,
        "discount": {
          "kind": "PERCENTAGE_CASCADE",
          "percentageSteps": [
            10.00
          ]
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "ELITE840G4-7FV19D"
      ]
    }
  ]
}
```

---

## J · descuento en cascada de múltiples pasos (10 % + 5 %)

El caso **I** con un **paso** de descuento; este caso con **dos**. La línea 2 lleva un descuento en
cascada `PERCENTAGE_CASCADE` con los pasos `[10.00, 5.00]`: cada paso descuenta del importe que
queda tras el anterior.

```
1 HP00156  Ordenador HP 8000 Elite USDT     (sin descuento)
2 HP01624  Portátil HP EliteBook 840 G4      (cascada 10 % + 5 %)
```

### Aritmética de la cascada

| Paso | Base del paso | Descuento del paso | Importe restante |
|---|---|---|---|
| — | 100.00 | — | 100.00 |
| 1 · 10 % | 100.00 | 10.00 | 90.00 |
| 2 · 5 % | 90.00 | 4.50 | 85.50 |

Descuento acumulado: `10.00 + 4.50 = 14.50`. Importe de la línea: `100.00 − 14.50 = 85.50`.

Un 10 % y un 5 % **no** son un 15 %: el segundo paso se aplica al `90.00` que queda, no al
`100.00` original. La suma de los pasos (`15 %`) daría `85.00` — un céntimo por debajo del valor
correcto.

### Importes del caso

| # | SKU | Cantidad | Precio | Descuento | Importe de línea |
|---|---|---|---|---|---|
| 1 | `HP00156` | 1.000 | 100.00 | — (`NONE`) | 100.00 |
| 2 | `HP01624` | 1.000 | 100.00 | cascada 10 % + 5 % (`PERCENTAGE_CASCADE`) | 85.50 |

| Concepto | Cálculo | Valor |
|---|---|---|
| Base imponible | `100.00 + 85.50` | 185.50 |
| Cuota de IVA | `185.50 × 21 %` = `38.955` | 38.96 |
| Total | `185.50 + 38.96` | 224.46 |

| Desglose de IVA | `taxableBase` | `taxAmount` | `totalAmount` |
|---|---|---|---|
| `N` · 21 % | 185.50 | 38.96 | 224.46 |

### Qué valida este caso en Postman

- **Que la cascada es acumulativa sobre el resto**: el importe de la línea 2 es `85.50`, no `85.00`
  (la suma simple de los pasos) ni `90.00` (un solo paso).
- **Que la cascada se consolida al porcentaje efectivo en `TANDTO`**: Wingest tiene **una sola
  columna escalar** para el descuento (`albfacli.TANDTO`), así que el bridge guarda el porcentaje
  efectivo `14.50` y el importe de la línea en `SUBTOT = 85.50`. El porcentaje efectivo es
  independiente de la base (`1 − (1 − 0.10) × (1 − 0.05) = 14.50 %`), de modo que la consolidación
  conserva el importe.
- **Que el round-trip de la cascada pierde los pasos, no el importe**: la lectura rehidrata
  `PERCENTAGE_CASCADE` con **un único paso `[14.50]`** — el consolidado—, no con `[10.00, 5.00]`. El
  importe de la línea sigue siendo `85.50`, pero la cascada original no se puede reconstruir desde
  el ERP: quien lea el albarán ve el porcentaje efectivo, no los pasos.

**Resultado observado:** `200` (el cuerpo es el albarán rehidratado; el descuento vuelve como
`PERCENTAGE_CASCADE [14.50]`)

### Payload — `number` 9117

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 9117,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9117",
    "customerOrderReference": "CUST-9117",
    "webOrderReference": "WEB-9117"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "STANDARD",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 185.50,
    "taxAmount": 38.96,
    "withholdingAmount": 0.00,
    "total": 224.46,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 21.00,
        "taxableBase": 185.50,
        "taxAmount": 38.96,
        "totalAmount": 224.46
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 2,
    "weight": 8.100,
    "tracking": {
      "code": "TRK-9117",
      "url": "https://tracking.example.com/9117"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Albarán con una línea con descuento en cascada 10% + 5%",
    "internalObservations": "J · cascada 10 % + 5 %"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "STANDALONE"
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 80.00,
        "unitPrice": 100.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "HP8000ELITE-8X2R51"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "STANDALONE"
      },
      "sku": "HP01624",
      "description": "Portátil HP EliteBook 840 G4-Bateria Nueva Reacondicionado",
      "weight": 1.600,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 70.00,
        "unitPrice": 100.00,
        "discount": {
          "kind": "PERCENTAGE_CASCADE",
          "percentageSteps": [
            10.00,
            5.00
          ]
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "ELITE840G4-7FV19D"
      ]
    }
  ]
}
```

---

## X1 · cabecera de pack sin componentes

Una cabecera de pack **sin ningún componente**. El desglose de IVA se declara con base no nula a propósito: si fuese cero, el rechazo lo produciría la validación del desglose y no la regla del pack.

**Resultado observado:** `400` `validation` — `a pack header requires at least one pack component`

### Payload — `number` 9109

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 9109,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9109",
    "customerOrderReference": "CUST-9109",
    "webOrderReference": "WEB-9109"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "STANDARD",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 60.00,
    "taxAmount": 12.60,
    "withholdingAmount": 0.00,
    "total": 72.60,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 21.00,
        "taxableBase": 60.00,
        "taxAmount": 12.60,
        "totalAmount": 72.60
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 1,
    "weight": 6.950,
    "tracking": {
      "code": "TRK-9109",
      "url": "https://tracking.example.com/9109"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Inválido: un pack exige al menos un componente",
    "internalObservations": "X1 · cabecera de pack sin componentes"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "PACK_HEADER"
      },
      "sku": "HP00124",
      "description": "KIT ORDENADOR HP 8300 + TECLADO Y RATÓN USB",
      "weight": 6.950,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 0.00,
        "unitPrice": 0.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      }
    }
  ]
}
```

---

## X2 · componente de pack con padre `STANDALONE`

Un `PACK_COMPONENT` cuyo padre es una línea `STANDALONE`. El padre de un componente debe ser **la cabecera de su pack**.

**Resultado observado:** `400` `validation` — `the parent of a pack component must be a pack header`

### Payload — `number` 9110

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 9110,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9110",
    "customerOrderReference": "CUST-9110",
    "webOrderReference": "WEB-9110"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "STANDARD",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 1225.00,
    "taxAmount": 257.25,
    "withholdingAmount": 0.00,
    "total": 1482.25,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 21.00,
        "taxableBase": 1225.00,
        "taxAmount": 257.25,
        "totalAmount": 1482.25
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 1,
    "weight": 6.950,
    "tracking": {
      "code": "TRK-9110",
      "url": "https://tracking.example.com/9110"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Inválido: el padre de un componente debe ser la cabecera del pack",
    "internalObservations": "X2 · componente de pack con padre standalone"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "STANDALONE"
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 800.00,
        "unitPrice": 1200.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "HP8000ELITE-8X2R51"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": true
      },
      "sku": "TECUSB",
      "description": "Teclado USB Reacondicionado",
      "weight": 0.450,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 8.00,
        "unitPrice": 25.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "TEC-9WQ22Z"
      ]
    }
  ]
}
```

---

## X3 · dos componentes principales

Dos `PACK_COMPONENT` con `mainComponent: true` en el mismo pack. Un pack admite **exactamente uno**.

**Resultado observado:** `400` `validation` — `a pack header requires exactly one main component`

### Payload — `number` 9111

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 9111,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9111",
    "customerOrderReference": "CUST-9111",
    "webOrderReference": "WEB-9111"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "STANDARD",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 1225.00,
    "taxAmount": 257.25,
    "withholdingAmount": 0.00,
    "total": 1482.25,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 21.00,
        "taxableBase": 1225.00,
        "taxAmount": 257.25,
        "totalAmount": 1482.25
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 1,
    "weight": 6.950,
    "tracking": {
      "code": "TRK-9111",
      "url": "https://tracking.example.com/9111"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Inválido: un pack exige exactamente un componente principal",
    "internalObservations": "X3 · dos componentes principales"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "PACK_HEADER"
      },
      "sku": "HP00124",
      "description": "KIT ORDENADOR HP 8300 + TECLADO Y RATÓN USB",
      "weight": 6.950,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 0.00,
        "unitPrice": 0.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": true
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 800.00,
        "unitPrice": 1200.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "HP8000ELITE-8X2R51"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 3,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": true
      },
      "sku": "TECUSB",
      "description": "Teclado USB Reacondicionado",
      "weight": 0.450,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 8.00,
        "unitPrice": 25.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "TEC-9WQ22Z"
      ]
    }
  ]
}
```

---

## X4 · extensión huérfana

Una `WORKSHOP_EXTENSION` que apunta a una línea 9 que **no existe** en el albarán.

**Resultado observado:** `400` `validation` — `orphan line: the parent line does not exist`

### Payload — `number` 9112

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 9112,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9112",
    "customerOrderReference": "CUST-9112",
    "webOrderReference": "WEB-9112"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "STANDARD",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 1260.00,
    "taxAmount": 264.60,
    "withholdingAmount": 0.00,
    "total": 1524.60,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 21.00,
        "taxableBase": 1260.00,
        "taxAmount": 264.60,
        "totalAmount": 1524.60
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 1,
    "weight": 6.500,
    "tracking": {
      "code": "TRK-9112",
      "url": "https://tracking.example.com/9112"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Inválido: la línea padre no existe",
    "internalObservations": "X4 · extensión huérfana"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "STANDALONE"
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 800.00,
        "unitPrice": 1200.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "HP8000ELITE-8X2R51"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "WORKSHOP_EXTENSION",
        "parentLineNumber": 9
      },
      "sku": "AMP00014",
      "description": "Cambio a Disco SSD 480 Gb. Reacondicionado",
      "weight": 0.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 20.00,
        "unitPrice": 60.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      }
    }
  ]
}
```

---

## X5 · extensión sobre la cabecera del pack

Una `WORKSHOP_EXTENSION` que cuelga de la **cabecera** del pack. Una extensión sólo puede colgar de una línea `STANDALONE` o de un `PACK_COMPONENT`.

**Resultado observado:** `400` `validation` — `the parent of an extension must be a standalone line or a pack component`

### Payload — `number` 9113

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 9113,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9113",
    "customerOrderReference": "CUST-9113",
    "webOrderReference": "WEB-9113"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "STANDARD",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 1260.00,
    "taxAmount": 264.60,
    "withholdingAmount": 0.00,
    "total": 1524.60,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 21.00,
        "taxableBase": 1260.00,
        "taxAmount": 264.60,
        "totalAmount": 1524.60
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 1,
    "weight": 6.950,
    "tracking": {
      "code": "TRK-9113",
      "url": "https://tracking.example.com/9113"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Inválido: una extensión cuelga de una línea standalone o de un componente",
    "internalObservations": "X5 · extensión sobre la cabecera del pack"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "PACK_HEADER"
      },
      "sku": "HP00124",
      "description": "KIT ORDENADOR HP 8300 + TECLADO Y RATÓN USB",
      "weight": 6.950,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 0.00,
        "unitPrice": 0.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": true
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 800.00,
        "unitPrice": 1200.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "HP8000ELITE-8X2R51"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 3,
        "role": "WORKSHOP_EXTENSION",
        "parentLineNumber": 1
      },
      "sku": "AMP00014",
      "description": "Cambio a Disco SSD 480 Gb. Reacondicionado",
      "weight": 0.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 20.00,
        "unitPrice": 60.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      }
    }
  ]
}
```

---

## X6 · extensión con números de serie

Una `WORKSHOP_EXTENSION` que lleva números de serie. Una línea de extensión describe trabajo o
cobertura, **no unidades físicas**: no puede ser trazable.

**Resultado observado:** `400` `validation` — `a WORKSHOP_EXTENSION line must not carry serial numbers`

### Payload — `number` 9114

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 9114,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9114",
    "customerOrderReference": "CUST-9114",
    "webOrderReference": "WEB-9114"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "STANDARD",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 1260.00,
    "taxAmount": 264.60,
    "withholdingAmount": 0.00,
    "total": 1524.60,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 21.00,
        "taxableBase": 1260.00,
        "taxAmount": 264.60,
        "totalAmount": 1524.60
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 1,
    "weight": 6.500,
    "tracking": {
      "code": "TRK-9114",
      "url": "https://tracking.example.com/9114"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Inválido: una ampliación no lleva números de serie",
    "internalObservations": "X6 · extensión con números de serie"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "STANDALONE"
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 800.00,
        "unitPrice": 1200.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "HP8000ELITE-8X2R51"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "WORKSHOP_EXTENSION",
        "parentLineNumber": 1
      },
      "sku": "AMP00014",
      "description": "Cambio a Disco SSD 480 Gb. Reacondicionado",
      "weight": 0.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 20.00,
        "unitPrice": 60.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "SSD480-SATA25"
      ]
    }
  ]
}
```

---

## X7 · un número de serie por unidad

Una línea `STANDALONE` de **dos unidades** con **un solo** número de serie. Una línea con
números de serie lleva exactamente uno por unidad.

**Resultado observado:** `400` `validation` — `must contain exactly one serial number per unit of the line quantity`

### Payload — `number` 9115

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 9115,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9115",
    "customerOrderReference": "CUST-9115",
    "webOrderReference": "WEB-9115"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "STANDARD",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 2400.00,
    "taxAmount": 504.00,
    "withholdingAmount": 0.00,
    "total": 2904.00,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 21.00,
        "taxableBase": 2400.00,
        "taxAmount": 504.00,
        "totalAmount": 2904.00
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 2,
    "weight": 13.000,
    "tracking": {
      "code": "TRK-9115",
      "url": "https://tracking.example.com/9115"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Inválido: dos unidades y un solo número de serie",
    "internalObservations": "X7 · un número de serie por unidad"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "STANDALONE"
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 2.000,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 800.00,
        "unitPrice": 1200.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.00
      },
      "serialNumbers": [
        "HP8000ELITE-8X2R51"
      ]
    }
  ]
}
```

---

## 4. Qué se persiste en `albfacli`

El envelope de la jerarquía viaja en la columna `COMENTAR` de la línea (ADR-034) y los
números de serie en la columna `SERIE` (§4.1). Estos son los
valores **observados** en el `INSERT` real contra la base de datos, para el payload E (los cinco
roles):

| Línea | `CODART` | Rol | `COMENTAR` escrito |
|---|---|---|---|
| 1 | `HP01624` | `STANDALONE` | *(cadena vacía)* |
| 2 | `AMP00025` | `WARRANTY_EXTENSION` | `{"role":"WARRANTY_EXTENSION","parentLineNumber":1,"mainComponent":false}` |
| 3 | `HP00124` | `PACK_HEADER` | `{"role":"PACK_HEADER","parentLineNumber":null,"mainComponent":false}` |
| 4 | `HP00156` | `PACK_COMPONENT` | `{"role":"PACK_COMPONENT","parentLineNumber":3,"mainComponent":true}` |
| 5 | `AMP00014` | `WORKSHOP_EXTENSION` | `{"role":"WORKSHOP_EXTENSION","parentLineNumber":4,"mainComponent":false}` |
| 6 | `TECUSB` | `PACK_COMPONENT` | `{"role":"PACK_COMPONENT","parentLineNumber":3,"mainComponent":false}` |
| 7 | `RATUSB` | `PACK_COMPONENT` | `{"role":"PACK_COMPONENT","parentLineNumber":3,"mainComponent":false}` |

Una línea `STANDALONE` escribe la **cadena vacía**: el envelope sólo viaja cuando la línea aporta
jerarquía, para no inundar la pantalla de Wingest ni el albarán impreso con JSON.

El kit del caso **F** produce el mismo envelope con la cabecera en la línea 1 y el ordenador como
componente principal en la línea 2:

| Línea | `CODART` | Rol | `COMENTAR` escrito |
|---|---|---|---|
| 1 | `HP00124` | `PACK_HEADER` | `{"role":"PACK_HEADER","parentLineNumber":null,"mainComponent":false}` |
| 2 | `HP00156` | `PACK_COMPONENT` | `{"role":"PACK_COMPONENT","parentLineNumber":1,"mainComponent":true}` |
| 3 | `AMP00014` | `WORKSHOP_EXTENSION` | `{"role":"WORKSHOP_EXTENSION","parentLineNumber":2,"mainComponent":false}` |
| 4 | `DELL01665` | `PACK_COMPONENT` | `{"role":"PACK_COMPONENT","parentLineNumber":1,"mainComponent":false}` |
| 5 | `TECUSB` | `PACK_COMPONENT` | `{"role":"PACK_COMPONENT","parentLineNumber":1,"mainComponent":false}` |
| 6 | `RATUSB` | `PACK_COMPONENT` | `{"role":"PACK_COMPONENT","parentLineNumber":1,"mainComponent":false}` |

### 4.1 Cómo se guardan varios números de serie en la misma línea

Wingest no tiene una tabla de números de serie: **todos los seriales de una línea caben en una
sola columna de texto**, `albfacli.SERIE`, separados por **`,`** y **sin espacios**
(`SalesNoteLineTraceabilityMapper.SERIAL_SEPARATOR`), que es el separador que usa la base de
datos real de Wingest (p. ej. `GM0SBQHB,GM0SB3AQ,GM0SB36E`).

El round-trip es simétrico en la escritura, pero **la lectura es tolerante**: al releer, el texto
se parte por `[,;]` (`SalesNoteLineTraceabilityMapper.SERIAL_SEPARATOR_PATTERN`) y cada trozo se
recorta. El punto y coma se acepta **sólo por compatibilidad hacia atrás**, con las filas que el
bridge ya escribió con ese separador antes de la corrección; el separador vigente es la coma.

Valores **observados** en el albarán 9108 (caso H, dos unidades de impresora):

| Línea | `CODART` | Cantidad | `SERIE` escrito | `COMENTAR` escrito |
|---|---|---|---|---|
| 1 | `HP01702` | 2.000 | `P2035-3RJ08K,P2035-7WT55M` | *(cadena vacía)* |
| 2 | `AMP00025` | 2.000 | *(cadena vacía)* | `{"role":"WARRANTY_EXTENSION","parentLineNumber":1,"mainComponent":false}` |

La línea de extensión queda con la `SERIE` **vacía**: es el efecto de la regla de trazabilidad
(§3.2) sobre el almacén, no una decisión del mapper.

> **Cuidado con el separador.** El VO `SerialNumber` rechaza valores vacíos, valores con
> espacios y valores que contengan una `,` o un `;`: un número de serie con un separador dentro
> se escribiría en la columna indistinguible de dos seriales y volvería partido en dos al
> releerlo. La unión por `,` está cubierta por pruebas (`SalesNoteLineEntityMapperTest`:
> `SN-A,SN-B`) y el rechazo del separador también (`SerialNumberTest`: coma y punto y coma).

---

## 5. Verificación

| Check | Resultado |
|---|---|
| Payload A (`STANDALONE` ×2) | **200** |
| Payload B (kit ordenador + teclado + ratón) | **200** |
| Payload C (kit con ampliación de taller en el ordenador) | **200** |
| Payload D (kit con extensión de garantía en el ordenador) | **200** |
| Payload E (los cinco roles) | **200** |
| Payload F (kit ordenador + monitor + teclado + ratón con `AMP00014` dentro) | **200** |
| Payload G (extensión de garantía sobre una impresora) | **200** |
| Payload H (dos unidades de impresora con dos números de serie) | **200** |
| Payload I (descuento porcentual 10 %) | **200** |
| Payload J (descuento en cascada 10 % + 5 %) | **200** |
| Payload X1 (cabecera de pack sin componentes) | **400** `a pack header requires at least one pack component` |
| Payload X2 (componente de pack con padre standalone) | **400** `the parent of a pack component must be a pack header` |
| Payload X3 (dos componentes principales) | **400** `a pack header requires exactly one main component` |
| Payload X4 (extensión huérfana) | **400** `orphan line: the parent line does not exist` |
| Payload X5 (extensión sobre la cabecera del pack) | **400** `the parent of an extension must be a standalone line or a pack component` |
| Payload X6 (extensión con números de serie) | **400** `a WORKSHOP_EXTENSION line must not carry serial numbers` |
| Payload X7 (un número de serie para dos unidades) | **400** `must contain exactly one serial number per unit of the line quantity` |

Todos los payloads se ejecutaron contra la aplicación arrancada con `./mvnw -pl app
spring-boot:run` (perfil `test`, H2 + `data.sql`) el **2026-11-04**.

> **Nota sobre el status de los casos X.** Los casos `X1..X7` se observaron con **422** en
> esa fecha. Con la taxonomía canónica vigente (ADR-050 y ADR-058) las invariantes del
> dominio son `MalformedPayloadException` y responden **400 `validation`**: es el estado
> que devuelve hoy el endpoint y el que fijan los tests de contrato
> (`SalesNoteSyncControllerTest.invalidValue_returns400NamingTheField`,
> `invalidSalesNote_returns400`). Los **422** quedan para los fallos de referencia
> (`customer_not_found`, `payment_method_not_found`, `product_not_found`) y para los
> `DomainException` con código propio.

> **Nota sobre el caso X1.** El desglose de IVA se declara con base no nula a propósito. Con base
> cero, el rechazo lo produce la validación del desglose
> (`a breakdown line with no taxable base and no tax amount is not allowed`), que se evalúa
> **antes** que la jerarquía; así el caso aísla la regla del pack.

> **Nota sobre los `AMP*` y el bridge.** Ninguno de estos payloads puede ser rechazado por
> «ser una ampliación mal colocada»: el bridge no conoce el catálogo de Datom. Lo que sí
> rechazan es la forma del árbol (un `AMP*` como `PACK_COMPONENT` no tiene `PACK_HEADER` como
> padre, y una extensión sobre una cabecera de pack no tiene un padre admisible). Los payloads
> de este catálogo respetan la regla de Datom (§0.2) **para que la simulación sea realista**,
> no porque el ERP la imponga.
