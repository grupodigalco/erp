# Catálogo de payloads de prueba — sincronización de albaranes de compra (RF-8)

| Campo | Valor |
|---|---|
| **Módulo** | `purchase` — sin subdominio: el paquete es `com.digalco.erp.purchase` |
| **Endpoints** | `POST /api/purchase-notes/sync` · `DELETE /api/purchase-notes/{exercise}/{number}` |
| **Requisito** | RF-8 (sincronización del albarán de compra), RF-8c (borrado) |
| **Paquete** | `com.digalco.erp.purchase.infrastructure.http.controller` |
| **Estado** | Contrato HTTP **rico** (ADR-063): el albarán de compra viaja con la misma forma que el de venta. Payloads **derivados del código real** de `purchase/` y de los **datos reales del seed** (`app/src/main/resources/data.sql`). Los tres albaranes del catálogo (`42`, `43`, `44`) están **verificados en vivo** el **2026-11-13** contra la aplicación en marcha (Docker local, `http://localhost:8085`, perfil `dev`, **SQL Server real**) por `scripts/seed-and-test-purchase-audit.sh`: los tres respondieron **200** con el albarán **rehidratado** y las **seis** auditorías del catálogo de auditoría pasaron. Los **casos de error** de §3.3 se verificaron **uno a uno** contra la misma aplicación. |
| **Idioma** | prosa en castellano; identificadores, literales y mensajes en inglés (ADR-024) |
| **Alcance** | El **contrato HTTP completo** del albarán de compra: cabecera (identidad, serie, fechas, referencias, proveedor, agente, forma de pago, configuración fiscal, totales con desglose, portes, observaciones, moneda) y líneas (valoración, descuento, fiscalidad, trazabilidad), la **respuesta rehidratada** y la tabla de errores con su código HTTP |
| **Decisiones cerradas** | ADR-007 (doble vía de construcción) · ADR-009 §2.9 (cap de `FORPAG`) · ADR-012 (UPSERT por clave natural) · ADR-025 (`NUMFAC > 0` = facturado) · ADR-026 (familias de contadores) · ADR-037 (ejercicio a 2 dígitos) · ADR-041 / ADR-042 (tokens ingleses, códigos físicos en la infraestructura) · ADR-044 (borrado) · ADR-047 (guardas de existencia) · ADR-048 (adaptadores de referencia neutrales de vendor) · ADR-049 (el canal `CAN` sale del dominio) · ADR-054 (escalas y redondeo) · ADR-058 (taxonomía de excepciones y contrato HTTP) · ADR-061 (fechas `dd-MM-yyyy` en el borde REST) · **ADR-063 (paridad estructural y de reglas de negocio con `sales`)** |

---

## 0. Para qué sirve este documento

Un catálogo de payloads **listos para probar a mano** contra el endpoint de
sincronización del albarán de compra: el contrato completo, un caso por regla, la
respuesta que produce el bridge y la referencia de lo que queda realmente escrito
en `albfaccp` y `albfaclp`.

Desde **ADR-063** el albarán de compra dejó de ser un documento plano
(`issueDate`, `providerCode`, `paymentMethodCode`, `taxableBase` / `vatAmount` /
`totalAmount` y líneas con `productCode` / `unitPrice` / `subtotal`) y pasó a
compartir el **contrato rico** del albarán de venta: serie de facturación, tres
fechas, referencias, forma de pago **por nombre**, configuración fiscal con tipos
impositivos y retención, totales con **desglose de IVA por categoría**, portes,
observaciones, moneda y tipo de cambio, y líneas con **coste y precio unitarios**,
**descuento** (`NONE` / `PERCENTAGE_CASCADE` / `FIXED_AMOUNT`), **tipo impositivo**,
**números de serie** y **lotes**.

La **única** diferencia estructural con `sales` es que las líneas de compra son
**planas**: sin packs, sin extensiones y sin jerarquía padre/hija.

### 0.1 Mapa de la documentación de `purchase`

| Artefacto | Foco | Cuándo consultarlo |
|---|---|---|
| [`purchase-note-domain-design.md`](purchase-note-domain-design.md) | Documento **integral** del módulo: aggregate root, entidad de línea, VOs y de dónde vive cada uno, política de escalas, catálogo de invariantes y ausencias declaradas, persistencia real en Wingest y contrato HTTP | Lectura completa del módulo |
| [`purchase-note-aggregate-root-spec.md`](purchase-note-aggregate-root-spec.md) | **Especificación técnica normativa de la raíz**: identidad, doble vía de construcción, invariantes con identificador, reglas por bloque y contrato HTTP de entrada y salida | Cuando el cambio afecta a la **cabecera**, a las **reglas entre cabecera y líneas** o a la **construcción del agregado** |
| **`purchase-note-postman-payloads.md`** (este fichero) | **Catálogo de payloads JSON** del contrato rico: cabecera, línea, respuesta rehidratada, casos de error y qué se persiste en `albfaccp` / `albfaclp` | Pruebas manuales (Postman / `curl`) y referencia de lo que se persiste |
| [`purchase-note-audit-postman-payloads.md`](purchase-note-audit-postman-payloads.md) | **Catálogo de payloads de auditoría** (RF-8d): auditoría unitaria y por lotes de los mismos albaranes, con el vocabulario de discrepancias y el catálogo real de columnas auditadas | Probar la capacidad que **compara** lo que este catálogo **escribe** |
| [`sync-purchase-note-usecase-ports.svg`](sync-purchase-note-usecase-ports.svg) | Puertos y adaptadores del caso de uso de **sincronización** | Modificar el camino de escritura |
| [`delete-purchase-note-usecase-ports.svg`](delete-purchase-note-usecase-ports.svg) | Puertos y adaptadores del caso de uso de **borrado** | Modificar el borrado |
| [`audit-purchase-notes-usecase-ports.svg`](audit-purchase-notes-usecase-ports.svg) | Puertos y adaptadores de la **auditoría** (unitaria y por lotes) | Modificar la auditoría |
| [`purchase-note-overview.svg`](purchase-note-overview.svg) | Forma del agregado sin ruido | Orientación en 30 segundos |
| [`purchase-note-header.svg`](purchase-note-header.svg) | Detalle de cabecera y totales | Modificar un VO de cabecera |
| [`purchase-note-lines.svg`](purchase-note-lines.svg) | Detalle de `PurchaseNoteLine` | Modificar una línea |

### 0.2 Los datos reales del seed (`app/src/main/resources/data.sql`)

| Dato | Valor | Dónde vive en el seed |
|---|---|---|
| Proveedor | `3366` / `CHG-Meridian AG` | fila `proveedo` |
| Forma de pago | `XI` / `Transferencia Internac. UE` (es la del propio proveedor `3366`) | fila `forpag` |
| Artículos | `HP00124`, `HP00156`, `DELL01665`, `RATUSB`, `TECUSB`, `VAL00011` | filas `articulo` |

> **La forma de pago viaja por NOMBRE, no por código.** El contrato manda el **nombre
> exacto** de la forma de pago (`"Transferencia Internac. UE"`) y el bridge lo
> **resuelve contra el catálogo** `forpag` por su descripción
> (`PaymentMethodLocator.locate(name)` → `PaymentMethodProjection`). El código
> técnico (`XI`) es lo que se escribe en la columna `FORPAG`; nunca viaja por HTTP.
> Es lo contrario que en el albarán de venta, donde el código es `G0`
> (`Recibo a la Vista`) — el mismo patrón de negocio con otro valor.
>
> Un nombre que no existe en el catálogo es un **422 `payment_method_not_found`**
> (§3.3, caso X6).

### 0.3 Lo que el albarán de compra **no** tiene

Deliberadamente, y a diferencia del albarán de venta:

| Ausente | Consecuencia observable |
|---|---|
| Jerarquía de líneas (packs, componentes, extensiones) | Las líneas son **planas**: `lineNumber` sólo ordena y empareja, no jerarquiza |
| Dirección de entrega o de facturación | `ShippingDetails` no transporta direcciones: la cabecera no tiene columnas de dirección |
| Volumen del envío | `VOL` se escribe a cero |
| Estado del documento | No hay VOs de estado: lo gobierna Datom (mismo criterio que `sales`) |

Y las **ausencias declaradas** —datos que el contrato acepta, el dominio modela y
el ERP **no** tiene columna—, que la respuesta rehidratada devuelve vacíos (§2.4):

| Ausencia | Columna que falta |
|---|---|
| `dates.deliveryDate` | `albfaccp` no tiene columna de fecha de entrega |
| `billingType` | `albfaccp` no tiene `TIPFAC` |
| `provider.tradeName` | La cabecera sólo guarda `CODPRO`; el nombre vive en el maestro de proveedores |
| `lines[].warrantyDays` | `albfaclp` no tiene columna de garantía |
| `lines[].batches` | `albfaclp` no tiene columna de lote |
| `shippingDetails.carrier.name` | La cabecera sólo guarda `CODTRA` |
| `shippingDetails.tracking.url` | La cabecera sólo guarda `TRACKING` |

---

## 1. Cómo ejecutar las pruebas

### 1.1 Arranque

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl app spring-boot:run -Dspring-boot.run.profiles=test
```

| Aspecto | Valor real | Dónde vive |
|---|---|---|
| Perfil | `test` (H2 en memoria) o `dev` (SQL Server real en Docker) | `-Dspring-boot.run.profiles=test` |
| Puerto | **8086** (perfil `test`) · **8085** (perfil `dev`) | `app/src/main/resources/application-test.yml`, `application-dev.yml` |
| Seed | `spring.sql.init.mode: always` → se aplica `app/src/main/resources/data.sql` | `application-test.yml` |
| Esquema | `spring.jpa.hibernate.ddl-auto: create-drop` → se crean `albfaccp`, `albfaclp`, `newcontador`, `forpag`, `proveedo`, `articulo`… | `application-test.yml` |
| Token | `local-dev-token-change-me` | `erp.security.token` |
| Consola H2 | `/h2-console` (activada) | `spring.h2.console` |

### 1.2 Cabeceras HTTP

```bash
curl -s -i -X POST "http://localhost:8086/api/purchase-notes/sync" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer local-dev-token-change-me" \
  --data-binary @note-42.json
```

| Cabecera | Valor | Por qué |
|---|---|---|
| `Content-Type` | `application/json` | El cuerpo es un `PurchaseNoteDto` |
| `Authorization` | `Bearer <erp.security.token>` | `SecurityConfig` protege `/api/purchase-notes/**` con `.authenticated()` |

> **No hay `context-path`.** El endpoint vive en `/api/purchase-notes/sync`, no
> bajo `/api/v1`.

### 1.3 Respuesta

El controller responde **200** (nunca 201) con el **albarán rehidratado desde el
ERP**: `PurchaseNoteDto`, el mismo tipo canónico de la petición con el estado
realmente persistido (ADR-035, aplicado a compra por ADR-063, y ADR-067).

```json
{
  "exercise": 26,
  "series": "MAIN",
  "number": 42,
  "dates": { "issueDate": "01-03-2026", "deliveryDate": null, "orderDate": "25-02-2026" },
  "references": { "orderReference": "PED-2026-42", "customerOrderReference": null, "webOrderReference": null },
  "provider": { "code": 3366, "tradeName": null },
  "commercialAgent": null,
  "paymentMethod": { "paymentMethod": "Transferencia Internac. UE", "paymentDays": [10, 20], "intervalDays": 30, "numberOfPayments": null },
  "billingType": null,
  "taxConfiguration": { "vatRegime": "RE", "vatExemption": "NONE", "vatRates": [ { "vatType": "STANDARD", "percentage": 21.00 } ], "withholding": null },
  "totals": { "taxableBase": 1508.50, "taxAmount": 316.79, "withholdingAmount": 0.00, "total": 1825.29, "breakdown": [ { "vatType": "STANDARD", "percentage": 21.00, "taxableBase": 1508.50, "taxAmount": 316.79, "totalAmount": 1825.29 } ] },
  "shippingDetails": { "transportType": "PAID", "carrier": { "code": 7, "name": null }, "weight": 13.120, "tracking": { "code": "TRK-42", "url": null }, "freightCost": 0.00 },
  "observations": { "publicObservations": "Albarán de compra con dos líneas y descuento en cascada", "internalObservations": "A · STANDALONE" },
  "currency": { "currency": "EUR", "exchangeRate": 1 }
}
```

El bloque `lines` está aquíabreviado; su forma exacta está en el caso **A** de §3.

El cuerpo **no** distingue el alta de la actualización: no lleva un campo de acción
(`CREATED` / `UPDATED`). Datom deduce el estado por sí mismo.

### 1.4 Errores

El cuerpo de error es siempre el `ErrorResponse` canónico
(`{"error": …, "message": …}`, ADR-050) y el mapeo vive **exclusivamente** en el
`@RestControllerAdvice` global `shared/infrastructure/http/GlobalExceptionHandler`
(ADR-058): ningún controller del módulo contiene un `try/catch`.

| Situación | Status | `error` | Cuerpo (observado) |
|---|---|---|---|
| Sin `Authorization` | **401** | — | *(sin cuerpo)* |
| JSON malformado | **400** | `validation` | `{"error":"validation","message":"Request body is missing or malformed"}` |
| Campo obligatorio ausente o `null` | **400** | `validation` | `{"error":"validation","message":"<campo>: must not be null"}` |
| Ejercicio inválido (no tiene 2 ni 4 dígitos) | **400** | `validation` | `{"error":"validation","message":"Invalid exercise '123': must have 2 or 4 digits"}` |
| Token de enum desconocido (`series`, `vatType`, `discount.kind`, `currency`) | **400** | `validation` | `{"error":"validation","message":"Invalid purchase note: 'series' value 'RECTIFICACION': unknown value"}` |
| Importe negativo | **400** | `validation` | `{"error":"validation","message":"Invalid amount '-100.0': negative"}` |
| Cantidad negativa | **400** | `validation` | `{"error":"validation","message":"Invalid purchase note: 'pricing.lineTotal' value '-1700.00': must not be negative because a negative line amount is not representable"}` |
| El albarán no tiene líneas | **400** | `validation` | `{"error":"validation","message":"Invalid purchase note: 'lines' value '0': must contain at least one line"}` |
| Los totales no cuadran con las líneas | **400** | `validation` | `{"error":"validation","message":"Invalid purchase note: 'lines' value '1508.50': does not match the sum of the line totals '1594.00'"}` |
| Código de proveedor `≤ 0` | **400** | `validation` | `{"error":"validation","message":"Invalid code value: 0 (must be > 0)"}` |
| Más de **dos** días de vencimiento | **422** | `validation` | `{"error":"validation","message":"El albarán de compra declara 3 días de vencimiento y el ERP Externo sólo admite 2 (columnas DIAPAG1 y DIAPAG2)."}` |
| Código de forma de pago más largo que `FORPAG` | **422** | `validation` | `{"error":"validation","message":"El código de forma de pago del albarán de compra excede los 2 caracteres del ERP Externo (tiene 3). No se puede truncar el código de la forma de pago."}` |
| Proveedor inexistente | **422** | `provider_not_found` | `{"error":"provider_not_found","message":"Provider 999999 does not exist in the external ERP"}` |
| Forma de pago inexistente | **422** | `payment_method_not_found` | `{"error":"payment_method_not_found","message":"Payment method 'Forma Que No Existe' does not exist in the external ERP"}` |
| Artículo inexistente | **422** | `product_not_found` | `{"error":"product_not_found","message":"Products NOEXISTE do not exist in the external ERP"}` |
| Albarán ya facturado | **409** | `already_invoiced` | `{"error":"already_invoiced","message":"Purchase note '2026/42' is already invoiced in the external ERP"}` |
| Albarán inexistente (borrado) | **404** | `not_found` | `{"error":"not_found","message":"Purchase note '2026/999999' does not exist in the external ERP"}` |
| Fallo técnico (SQL de Wingest o catálogo) | **503** | `technical_error` | `{"error":"technical_error","message":"…"}` |

> **Por qué hay dos familias de 4xx.** El bridge distingue el **payload malformado**
> del **invariante de negocio roto** (ADR-050 / ADR-058):
>
> - `MalformedPayloadException` → **400 `validation`**. La cubren
>   `InvalidPurchaseNoteException`, `InvalidPurchaseNoteValueException` (y las
>   `InvalidValueException` de `shared`), `InvalidExerciseException`,
>   `InvalidCodeException` y `InvalidProductSkuException`.
> - `DomainException` (sin ser `MalformedPayloadException`) → **422 `validation`**.
>   La cubren `InvalidObservationTextException`,
>   `PurchaseNotePaymentDaysTooManyException` y
>   `PurchaseNotePaymentMethodTooLongException`: los dos últimos son los campos
>   *round-trip* que el ERP no puede alojar (ADR-009).
>
> Los **422 con código propio** (`provider_not_found`, `payment_method_not_found`,
> `product_not_found`) los producen las tres excepciones de
> `purchase/application/usecase/` que heredan de `MissingReferenceException`; el
> **409** lo produce
> `PurchaseNoteAlreadyInvoicedException`, que es un `ConflictException`.
>
> Ojo: las **invariantes del agregado** (al menos una línea, cuadre de los totales)
> las lanza `InvalidPurchaseNoteValueException`, que hereda de
> `MalformedPayloadException`: por eso son **400** y no 422.

---

## 2. Contrato del payload

`PurchaseNoteDto` (`com.digalco.erp.purchase.application.dto`). Es el **único** tipo
de payload del albarán de compra: a la vez el cuerpo de la petición, el elemento de
`notes` en el lote de auditoría y la respuesta rehidratada (ADR-067). Los campos
marcados como obligatorios lo son por Bean Validation (`@NotNull` / `@NotBlank`).

> **Ojo con los nombres.** En el **wire** los campos se llaman `number`, `sku`,
> `taxableBase`…; no hay un comando intermedio: el DTO canónico es el contrato.

### 2.1 Cabecera

| Campo | Tipo | Obligatorio | Notas |
|---|---|---|---|
| `exercise` | `Integer` | sí | Ejercicio fiscal. `Exercise.create` admite **2 o 4 dígitos** (`10..99` o `1000..9999`); `2026` y `26` son válidos, `123` no |
| `series` | `String` | sí | Serie de facturación: `MAIN` \| `RECTIFYING` \| `REVERSE_CHARGE`. Se normaliza a mayúsculas; un token desconocido es un **400** |
| `number` | `Integer` | sí | Mayor que 0 (`NoteNumber`) |
| `dates` | objeto | sí | `issueDate`, `deliveryDate` y `orderDate`; **sólo `orderDate` es obligatorio**. Formato **`dd-MM-yyyy`** (ADR-061) |
| `references` | objeto | sí | `orderReference`, `customerOrderReference`, `webOrderReference`: las tres **opcionales** |
| `provider` | objeto | sí | `code` (entero, `> 0`) y `tradeName` (texto no vacío) |
| `commercialAgent` | `String` | no | Nombre del agente comercial. En blanco o `null` = **sin agente** |
| `paymentMethod` | objeto | no | `paymentMethod` (**nombre exacto** del catálogo), `paymentDays` (lista de días `1..31`, sin duplicados, **máximo dos**), `intervalDays` y `numberOfPayments` (opcional: el camino de escritura lo **ignora**, porque la semántica de `NUMVEN` está pendiente — ADR-067 §2.3, ADR-063 §3.3 / §5.3 —; la respuesta sí lo rehidrata) |
| `billingType` | `String` | no | `DAILY` \| `WEEKLY` \| `MONTHLY` \| `DEPOSIT30`. **No tiene columna** (§0.3) |
| `taxConfiguration` | objeto | sí | `vatRegime` (2 caracteres), `vatExemption` (`NONE` \| `EXEMPT`), `vatRates` (lista, puede ir vacía), `withholding` (opcional) |
| `totals` | objeto | sí | `taxableBase`, `taxAmount`, `withholdingAmount`, `total` y `breakdown` (lista, puede ir vacía) |
| `shippingDetails` | objeto | no | `transportType` (`PAID` \| `DUE`), `carrier`, `weight`, `tracking`, `freightCost` |
| `observations` | objeto | sí | `publicObservations` e `internalObservations`: los dos **opcionales** |
| `currency` | objeto | sí | `currency` (`EUR` \| `GBP` \| `USD`) y `exchangeRate` (opcional) |
| `lines` | lista | sí | Con **al menos una** línea: una lista vacía la rechaza el agregado |

Bloques anidados:

| Bloque | Campo | Obligatorio | Notas |
|---|---|---|---|
| `taxConfiguration.vatRates[]` | `vatType` | sí | `STANDARD` \| `REDUCED` \| `SUPER_REDUCED` \| `SPECIAL` \| `SUPER_REDUCED_SPECIAL` (ADR-041) |
| | `percentage` | sí | Tasa en `0..100`, máximo 2 decimales |
| `taxConfiguration.withholding` | `rate` | sí | Retención de IRPF en `0..100`, máximo 2 decimales |
| | `base` | no | Base imponible de la retención |
| | `amount` | no | Importe retenido |
| `totals.breakdown[]` | `vatType`, `percentage` | sí | Categoría y tasa de la línea de desglose |
| | `taxableBase`, `taxAmount`, `totalAmount` | sí | `totalAmount == taxableBase + taxAmount` |
| `shippingDetails.carrier` | `code` | sí | **Entero** (`7`) en el contrato; el texto (`"7"`) que envía Datom hoy sigue siendo aceptado por la coerción de Jackson (ADR-067 §2.3) |
| | `name` | sí | Nombre del transportista (**no se persiste**) |
| `shippingDetails.tracking` | `code` | sí | Código de seguimiento (**no se persiste la URL**) |
| | `url` | no | URL de seguimiento (**no se persiste**) |

### 2.2 Línea

El bloque `lines[]` del `PurchaseNoteDto`.

| Campo | Tipo | Obligatorio | Notas |
|---|---|---|---|
| `lineNumber` | `Integer` | sí | Mayor que 0. Es la clave con la que el gateway **empareja** las líneas en la reconciliación |
| `sku` | `String` | sí | Código de `articulo.CODART` (máximo 20 caracteres) |
| `description` | `String` | sí | Se **trunca** a 100 caracteres al persistir (`DESMOD_MAX = 100`) |
| `weight` | `BigDecimal` | sí | Peso en kilogramos, máximo 3 decimales |
| `quantity` | `BigDecimal` | sí | Escala de dominio **3** (`shared` `Quantity`), no nula y distinta de cero. El **signo** sólo se admite en serie `RECTIFYING` |
| `warrantyDays` | `Integer` | no | `-1` = sin garantía. **No se persiste** |
| `pricing` | objeto | sí | `unitCost`, `unitPrice` y `discount` (opcional) |
| `pricing.discount.kind` | `String` | sí | `NONE` \| `PERCENTAGE_CASCADE` \| `FIXED_AMOUNT` |
| `pricing.discount.percentageSteps` | lista | no | Escalones de la cascada, entre 0 y 100, máximo 2 decimales. **Obligatoria** si el tipo es `PERCENTAGE_CASCADE` |
| `pricing.discount.fixedAmount` | `BigDecimal` | no | Importe del descuento de importe fijo. **Obligatorio** si el tipo es `FIXED_AMOUNT` |
| `taxInfo.vatType` | `String` | sí | Categoría de IVA de la línea |
| `taxInfo.vatRate` | `BigDecimal` | sí | Tasa de IVA de la línea |
| `serialNumbers` | lista | no | Números de serie unitarios. **Excluyentes** con `batches` |
| `batches` | lista | no | Asignaciones por lote (`batchNumber`, `quantity`). **Excluyentes** con `serialNumbers`. **No se persisten** |

### 2.3 Las escalas y el redondeo (ADR-054)

`shared/domain/valueobjects/money/DecimalScales` es el **único** dueño de la
política de escalas del bridge:

| Escala | Valor | Dónde se aplica |
|---|---|---|
| `MONEY_SCALE` | **2** | `Amount` (dominio): todos los importes |
| `COLUMN_SCALE` | **6** | Columnas `numeric(19,6)` de Wingest: `TOTFAC`, `IMPBAS*`, `IMPIVA*`, `PRE`, `PRECOS`, `SUBTOT`, `CANPED`, `CANSER`, `PESO`… |
| `Quantity.SCALE` | **3** | La cantidad de la línea, **compartida** con `sales` (`shared` `Quantity`) |
| `Weight.SCALE` | **3** | El peso de la línea y del envío |
| `PurchaseNoteDefaults.TAX_RATE_SCALE` | **3** | Columnas `TPCIVA*` (son tasas, no dinero) |
| `PurchaseNoteDefaults.DISCOUNT_PERCENTAGE_SCALE` | **2** | Columna `TANDTO` (es un porcentaje) |
| `PurchaseNoteDefaults.EXCHANGE_RATE_SCALE` | **8** | Columna `ULTVAL` |
| Redondeo | `HALF_UP` | `DecimalScales.ROUNDING_MODE` |

> Un importe con **más de 2 decimales se redondea**, no se rechaza: el contrato
> con Datom manda. Un importe **negativo sí se rechaza** (400).
>
> Consecuencia del redondeo: una base de `100.005` se guarda como `100.01` en el
> dominio, y si la suma de las líneas es `100.00` el cuadre **falla** (400). El
> cuadre se evalúa **después** del redondeo, nunca antes.

### 2.4 Las invariantes de cuadre

`PurchaseNote.create(...)` (la vía **validada**, ADR-007) y `DocumentTotals.create(...)`
exigen, en este orden:

```
totals.total            ==  totals.taxableBase + totals.taxAmount − totals.withholdingAmount
totals.taxableBase      ==  Σ totals.breakdown[].taxableBase
totals.taxAmount        ==  Σ totals.breakdown[].taxAmount
breakdown[].totalAmount ==  breakdown[].taxableBase + breakdown[].taxAmount
totals.taxableBase      ==  Σ líneas.lineTotal          (± el coste de portes)
totals.withholdingAmount==  taxConfiguration.withholding.amount   (o 0 si no hay retención)
```

La comparación es numérica (`compareTo`), no de escala. La **base imponible** es
la suma de los importes de las líneas **agrupados por categoría de IVA**; el
desglose es lo que explica esa base.

### 2.5 Lo que la respuesta rehidratada **no** devuelve

La respuesta es el estado **realmente persistido**, no una eco de la petición.
Estas ausencias son **declaradas** (el ERP no tiene la columna) y no son errores:

| Campo de la petición | Qué vuelve | Por qué |
|---|---|---|
| `exercise: 2026` | **`26`** | El ERP guarda el ejercicio con dos dígitos (ADR-037) |
| `dates.deliveryDate` | `null` | `albfaccp` no tiene columna de fecha de entrega |
| `billingType` | `null` | `albfaccp` no tiene `TIPFAC` |
| `provider.tradeName` | `null` | La cabecera sólo guarda `CODPRO` |
| `lines[].warrantyDays` | `null` | `albfaclp` no tiene columna de garantía |
| `lines[].batches` | `[]` | `albfaclp` no tiene columna de lote |
| `shippingDetails.carrier.name` | `null` | La cabecera sólo guarda `CODTRA` |
| `shippingDetails.tracking.url` | `null` | La cabecera sólo guarda `TRACKING` |
| `shippingDetails.freightCost: null` | `0.00` | La columna `IMPPOR` no admite nulos |
| `currency.exchangeRate: 1.000000` | `1` | En euros el tipo de cambio es **uno por definición** (`ExchangeRate.ONE`) |
| `quantity: 2.000` | `2.000000` | El VO de dominio usa escala **3**, pero la columna `CANPED` es `numeric(19,6)`: la rehidratación devuelve el valor de la **columna** |
| `pricing.discount` `PERCENTAGE_CASCADE` `[10.00, 5.00]` | `[14.50]` | `TANDTO` guarda **un** porcentaje: el equivalente de la cascada |
| `pricing.discount` `FIXED_AMOUNT` | `NONE` | `TANDTO` no puede guardar un importe: el descuento queda **absente** en la lectura (el importe sí queda descontado en `SUBTOT`) |
| `paymentMethod.numberOfPayments` | `null` | `NUMVEN` sólo se rellena cuando las condiciones de cobro lo determinan |

---

## 3. Catálogo de payloads

Los tres payloads base viven en
[`scripts/purchase-audit/payloads/`](../../../scripts/purchase-audit/payloads/)
(`note-42.json`, `note-43.json`, `note-44.json`) y son **la evidencia viva** del
contrato: los tres se sembraron por `POST /api/purchase-notes/sync` y respondieron
**200**.

| # | `number` | Qué aísla | Resultado |
|---|---|---|---|
| **A** | 42 | Cabecera completa, **dos** líneas, descuento en cascada, números de serie | **200** |
| **B** | 43 | Tres líneas, **IVA mixto**, descuento de importe fijo, **lotes** | **200** |
| **C** | 44 | Retención de IRPF, portes a debito | **200** |
| **D** | 42 | Actualización (UPSERT) del albarán A | **200** |
| **E** | 42 | Borrado: existente y inexistente | **204** / **404** |
| **X1** | — | Ejercicio inválido | **400** `validation` |
| **X2** | — | Token de enum desconocido | **400** `validation` |
| **X3** | — | Importe negativo | **400** `validation` |
| **X4** | — | Cantidad negativa | **400** `validation` |
| **X5** | — | Albarán sin líneas | **400** `validation` |
| **X6** | — | Totales descuadrados con las líneas | **400** `validation` |
| **X7** | — | Proveedor inexistente | **422** `provider_not_found` |
| **X8** | — | Forma de pago inexistente | **422** `payment_method_not_found` |
| **X9** | — | Artículo inexistente | **422** `product_not_found` |
| **X10** | — | Tres días de vencimiento | **422** `validation` |
| **X11** | 42 | Albarán ya facturado | **409** `already_invoiced` |

### 3.1 El orden de las guardas (importante para leer las respuestas)

El caso de uso `SyncPurchaseNoteUseCase.execute` evalúa **en este orden**:

| Orden | Guarda | Si falla |
|---|---|---|
| 1 | Construcción del agregado (`PurchaseNoteDtoMapper` + `PurchaseNote.create`) | **400** `validation` (valor malformado o invariante) |
| 2 | `purchaseNoteRepository.isAlreadyInvoiced(id)` | **409** `already_invoiced` |
| 3 | `providerReference.existsProvider(...)` | **422** `provider_not_found` |
| 4 | `paymentMethodReference.resolve(...)` (resuelve el **nombre** contra `forpag`) | **422** `payment_method_not_found` |
| 5 | `productReference.existsProduct(...)` por línea | **422** `product_not_found` |
| 6 | `purchaseNoteRepository.save(note, paymentMethod)` | **422** `validation` (días de vencimiento, cap de `FORPAG`) o **503** `technical_error` |

---

## A · cabecera completa y dos líneas (`number` 42)

**Resultado:** **200** — el albarán rehidratado (§2.3).

### Payload — `note-42.json`

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 42,
  "dates": {
    "issueDate": "01-03-2026",
    "deliveryDate": "05-03-2026",
    "orderDate": "25-02-2026"
  },
  "references": {
    "orderReference": "PED-2026-42",
    "customerOrderReference": null,
    "webOrderReference": null
  },
  "provider": {
    "code": 3366,
    "tradeName": "CHG-Meridian AG"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Transferencia Internac. UE",
    "paymentDays": [10, 20],
    "intervalDays": 30
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      { "vatType": "STANDARD", "percentage": 21.00 }
    ],
    "withholding": null
  },
  "totals": {
    "taxableBase": 1508.50,
    "taxAmount": 316.79,
    "withholdingAmount": 0.00,
    "total": 1825.29,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 21.00,
        "taxableBase": 1508.50,
        "taxAmount": 316.79,
        "totalAmount": 1825.29
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "carrier": { "code": "7", "name": "SEUR" },
    "weight": 13.120,
    "tracking": { "code": "TRK-42", "url": "https://tracking.example.com/42" },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Albarán de compra con dos líneas y descuento en cascada",
    "internalObservations": "A · STANDALONE"
  },
  "currency": { "currency": "EUR", "exchangeRate": 1.000000 },
  "lines": [
    {
      "lineNumber": 1,
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 2.000,
      "warrantyDays": 365,
      "pricing": {
        "unitCost": 780.00,
        "unitPrice": 850.00,
        "discount": { "kind": "PERCENTAGE_CASCADE", "percentageSteps": [10.00, 5.00] }
      },
      "taxInfo": { "vatType": "STANDARD", "vatRate": 21.00 },
      "serialNumbers": ["HP8000ELITE-8X2R51", "HP8000ELITE-7T4K92"],
      "batches": []
    },
    {
      "lineNumber": 2,
      "sku": "RATUSB",
      "description": "Ratón USB Reacondicionado",
      "weight": 0.120,
      "quantity": 4.000,
      "warrantyDays": 365,
      "pricing": {
        "unitCost": 5.00,
        "unitPrice": 15.00,
        "discount": { "kind": "FIXED_AMOUNT", "fixedAmount": 5.00 }
      },
      "taxInfo": { "vatType": "STANDARD", "vatRate": 21.00 },
      "serialNumbers": [],
      "batches": []
    }
  ]
}
```

### Qué comprueba este caso

| Regla | Dónde vive | Efecto |
|---|---|---|
| El albarán tiene **al menos una** línea | `PurchaseNote.create` | — |
| Los totales **cuadran** con las líneas: línea 1 `1700.00 − 246.50` = `1453.50`, línea 2 `60.00 − 5.00` = `55.00`, suma `1508.50` | `PurchaseNote.create` · `DocumentTotals.create` | — |
| El desglose **explica** la base: `1508.50 = 1453.50 + 55.00`, y las dos líneas son `STANDARD` | `DocumentTotals.create` | — |
| `total = base + cuota − retención` → `1508.50 + 316.79 − 0.00 = 1825.29` | `DocumentTotals.create` | — |
| El proveedor `3366` **existe** | `ProviderReferenceGateway` → `LocateProviderUseCase` | — |
| La forma de pago **`Transferencia Internac. UE`** **existe** | `PaymentMethodReferenceGateway` → `LocatePaymentMethodUseCase.locate(name)` | — |
| Los artículos `HP00156` y `RATUSB` **existen** | `ProductReferenceGateway` → `LocateProductUseCase` | — |
| Un número de serie **por unidad** (`2` unidades → `2` series) | `PurchaseNoteLine.create` | — |
| Los lotes y las series son **excluyentes** | `PurchaseNoteLine.create` | — |
| El código resuelto de la forma de pago **cabe** en `FORPAG` (`"XI"`) | `PurchaseNoteEntityMapper.requireForpagCapacity` | — |

### La respuesta observada (200)

```json
{
  "exercise": 26,
  "series": "MAIN",
  "number": 42,
  "dates": { "issueDate": "01-03-2026", "deliveryDate": null, "orderDate": "25-02-2026" },
  "references": { "orderReference": "PED-2026-42", "customerOrderReference": null, "webOrderReference": null },
  "provider": { "code": 3366, "tradeName": null },
  "commercialAgent": null,
  "paymentMethod": { "paymentMethod": "Transferencia Internac. UE", "paymentDays": [10, 20], "intervalDays": 30, "numberOfPayments": null },
  "billingType": null,
  "taxConfiguration": { "vatRegime": "RE", "vatExemption": "NONE", "vatRates": [ { "vatType": "STANDARD", "percentage": 21.00 } ], "withholding": null },
  "totals": { "taxableBase": 1508.50, "taxAmount": 316.79, "withholdingAmount": 0.00, "total": 1825.29, "breakdown": [ { "vatType": "STANDARD", "percentage": 21.00, "taxableBase": 1508.50, "taxAmount": 316.79, "totalAmount": 1825.29 } ] },
  "shippingDetails": { "transportType": "PAID", "carrier": { "code": 7, "name": null }, "weight": 13.120, "tracking": { "code": "TRK-42", "url": null }, "freightCost": 0.00 },
  "observations": { "publicObservations": "Albarán de compra con dos líneas y descuento en cascada", "internalObservations": "A · STANDALONE" },
  "currency": { "currency": "EUR", "exchangeRate": 1 },
  "lines": [
    {
      "lineNumber": 1,
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 2.000000,
      "warrantyDays": null,
      "pricing": {
        "unitCost": 780.00,
        "unitPrice": 850.00,
        "discount": { "kind": "PERCENTAGE_CASCADE", "percentageSteps": [14.50], "fixedAmount": null }
      },
      "taxInfo": { "vatType": "STANDARD", "vatRate": 21.00 },
      "serialNumbers": ["HP8000ELITE-8X2R51", "HP8000ELITE-7T4K92"],
      "batches": []
    },
    {
      "lineNumber": 2,
      "sku": "RATUSB",
      "description": "Ratón USB Reacondicionado",
      "weight": 0.120,
      "quantity": 4.000000,
      "warrantyDays": null,
      "pricing": {
        "unitCost": 5.00,
        "unitPrice": 15.00,
        "discount": { "kind": "NONE", "percentageSteps": [], "fixedAmount": null }
      },
      "taxInfo": { "vatType": "STANDARD", "vatRate": 21.00 },
      "serialNumbers": [],
      "batches": []
    }
  ]
}
```

Las **cuatro** diferencias con la petición son las de §2.5: el ejercicio a dos
dígitos, la fecha de entrega, la periodicidad, el nombre comercial del proveedor y
la garantía; y las **degradaciones** de la cascada (14.50) y del descuento de
importe fijo (que vuelve como `NONE`).

---

## B · IVA mixto, descuento de importe fijo y lotes (`number` 43)

**Resultado:** **200**.

### Payload — `note-43.json`

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 43,
  "dates": {
    "issueDate": "03-03-2026",
    "deliveryDate": "07-03-2026",
    "orderDate": "27-02-2026"
  },
  "references": {
    "orderReference": "PED-2026-43",
    "customerOrderReference": null,
    "webOrderReference": null
  },
  "provider": { "code": 3366, "tradeName": "CHG-Meridian AG" },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Transferencia Internac. UE",
    "paymentDays": [10, 20],
    "intervalDays": 30
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      { "vatType": "STANDARD", "percentage": 21.00 },
      { "vatType": "REDUCED", "percentage": 10.00 }
    ],
    "withholding": null
  },
  "totals": {
    "taxableBase": 1142.50,
    "taxAmount": 226.73,
    "withholdingAmount": 0.00,
    "total": 1369.23,
    "breakdown": [
      { "vatType": "STANDARD", "percentage": 21.00, "taxableBase": 1022.50, "taxAmount": 214.73, "totalAmount": 1237.23 },
      { "vatType": "REDUCED", "percentage": 10.00, "taxableBase": 120.00, "taxAmount": 12.00, "totalAmount": 132.00 }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "carrier": { "code": "7", "name": "SEUR" },
    "weight": 6.370,
    "tracking": { "code": "TRK-43", "url": "https://tracking.example.com/43" },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Albarán de compra con IVA reducido y descuento de importe fijo",
    "internalObservations": "B · MIXED_VAT"
  },
  "currency": { "currency": "EUR", "exchangeRate": 1.000000 },
  "lines": [
    {
      "lineNumber": 1,
      "sku": "HP00124",
      "description": "Ordenador HP 8300 Elite USDT Reacondicionado",
      "weight": 5.800,
      "quantity": 1.000,
      "warrantyDays": 365,
      "pricing": {
        "unitCost": 870.00,
        "unitPrice": 950.00,
        "discount": { "kind": "NONE" }
      },
      "taxInfo": { "vatType": "STANDARD", "vatRate": 21.00 },
      "serialNumbers": [],
      "batches": []
    },
    {
      "lineNumber": 2,
      "sku": "TECUSB",
      "description": "Teclado USB Reacondicionado",
      "weight": 0.450,
      "quantity": 3.000,
      "warrantyDays": 365,
      "pricing": {
        "unitCost": 9.00,
        "unitPrice": 25.00,
        "discount": { "kind": "FIXED_AMOUNT", "fixedAmount": 2.50 }
      },
      "taxInfo": { "vatType": "STANDARD", "vatRate": 21.00 },
      "serialNumbers": [],
      "batches": [
        { "batchNumber": "LOTE-TEC-1", "quantity": 1.500 },
        { "batchNumber": "LOTE-TEC-2", "quantity": 1.500 }
      ]
    },
    {
      "lineNumber": 3,
      "sku": "VAL00011",
      "description": "Valorización de equipos",
      "weight": 0.000,
      "quantity": 1.000,
      "warrantyDays": null,
      "pricing": {
        "unitCost": 120.00,
        "unitPrice": 120.00,
        "discount": { "kind": "NONE" }
      },
      "taxInfo": { "vatType": "REDUCED", "vatRate": 10.00 },
      "serialNumbers": [],
      "batches": []
    }
  ]
}
```

### Qué comprueba este caso

| Regla | Efecto |
|---|---|
| **Dos** categorías de IVA en el mismo documento | El desglose tiene **dos** líneas y la base de cada una es la suma de sus líneas |
| Descuento de **importe fijo** | La línea 2 vale `25.00 × 3 − 2.50 = 72.50` |
| **Lotes** que suman exactamente la cantidad | `1.500 + 1.500 = 3.000` |
| `warrantyDays: null` | Vale `-1` (sin garantía) en el dominio |
| Categoría `REDUCED` | La línea 3 va al tramo 2 (`IMPBAS2`, `IMPIVA2`) |

### La aritmética del caso

| Tramo | Líneas | Base | Cuota | Total |
|---|---|---|---|---|
| `STANDARD` (21 %) | 1 (`950.00`) + 2 (`72.50`) | `1022.50` | `214.73` | `1237.23` |
| `REDUCED` (10 %) | 3 (`120.00`) | `120.00` | `12.00` | `132.00` |
| **Total** | | **`1142.50`** | **`226.73`** | **`1369.23`** |

---

## C · retención de IRPF y portes a debito (`number` 44)

**Resultado:** **200**.

```json
{
  "exercise": 2026,
  "series": "MAIN",
  "number": 44,
  "dates": {
    "issueDate": "10-03-2026",
    "deliveryDate": "14-03-2026",
    "orderDate": "05-03-2026"
  },
  "references": {
    "orderReference": "PED-2026-44",
    "customerOrderReference": null,
    "webOrderReference": null
  },
  "provider": { "code": 3366, "tradeName": "CHG-Meridian AG" },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Transferencia Internac. UE",
    "paymentDays": [10, 20],
    "intervalDays": 30
  },
  "billingType": "DEPOSIT30",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [ { "vatType": "STANDARD", "percentage": 21.00 } ],
    "withholding": { "rate": 15.00, "base": 357.00, "amount": 53.55 }
  },
  "totals": {
    "taxableBase": 357.00,
    "taxAmount": 74.97,
    "withholdingAmount": 53.55,
    "total": 378.42,
    "breakdown": [
      { "vatType": "STANDARD", "percentage": 21.00, "taxableBase": 357.00, "taxAmount": 74.97, "totalAmount": 431.97 }
    ]
  },
  "shippingDetails": {
    "transportType": "DUE",
    "carrier": { "code": "7", "name": "SEUR" },
    "weight": 8.520,
    "tracking": { "code": "TRK-44", "url": "https://tracking.example.com/44" },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Albarán de compra con retención de IRPF",
    "internalObservations": "C · WITHHOLDING"
  },
  "currency": { "currency": "EUR", "exchangeRate": 1.000000 },
  "lines": [
    {
      "lineNumber": 1,
      "sku": "DELL01665",
      "description": "Monitor IPS 24\" DELL P2422H Reacondicionado",
      "weight": 4.200,
      "quantity": 2.000,
      "warrantyDays": 365,
      "pricing": {
        "unitCost": 140.00,
        "unitPrice": 180.00,
        "discount": { "kind": "PERCENTAGE_CASCADE", "percentageSteps": [5.00] }
      },
      "taxInfo": { "vatType": "STANDARD", "vatRate": 21.00 },
      "serialNumbers": [],
      "batches": []
    },
    {
      "lineNumber": 2,
      "sku": "RATUSB",
      "description": "Ratón USB Reacondicionado",
      "weight": 0.120,
      "quantity": 1.000,
      "warrantyDays": 365,
      "pricing": {
        "unitCost": 5.00,
        "unitPrice": 15.00,
        "discount": { "kind": "NONE" }
      },
      "taxInfo": { "vatType": "STANDARD", "vatRate": 21.00 },
      "serialNumbers": [],
      "batches": []
    }
  ]
}
```

### Qué comprueba este caso

| Regla | Efecto |
|---|---|
| La **retención** de IRPF (`15.00` sobre `357.00` = `53.55`) | `totals.withholdingAmount` **igual** al importe de la retención de la configuración fiscal |
| `total = base + cuota − retención` → `357.00 + 74.97 − 53.55 = 378.42` | Coherencia de `DocumentTotals` |
| El **desglose** no lleva la retención | `totalAmount = 431.97 = 357.00 + 74.97`: es el total **sin** retención, porque el desglose es por categoría de IVA |
| Puertos **a debito** (`DUE`) | `TIPPOR = "DUE"` |

---

## D · actualización (UPSERT) de un albarán existente

El mismo `number` 42 del caso **A**, reenviado con **tres** unidades en vez de
dos. El gateway no inserta una segunda cabecera: **actualiza** la fila que ya
existe (ADR-012, clave natural `(CAN, EJEALB, NUMALB)`).

**Resultado:** **200** — el albarán rehidratado con el estado nuevo.

### Qué cambia en la base de datos

| Elemento | Efecto |
|---|---|
| Cabecera | Se **actualiza** la fila existente. **No** se tocan `CAN`, `EJEALB`, `NUMALB`, `SERFAC`, `EJEFAC`, `NUMFAC` ni `idcompra`: son de la fila persistida (`PurchaseNoteEntityMapper.updateEntity`) |
| Línea 1 (`NUMLIN = 1`) | Sobrevive: conserva su `IDRECNO` y su `IDLINEA`. Se reescriben sus valores |
| Línea 2 (`NUMLIN = 2`) | **Nueva**: toma un identificador **nuevo** del bloque `IDLINEA` reservado por el contador |
| Línea que desaparece | Se **borra** su fila (`reconcileLines` borra las líneas cuyo `NUMLIN` ya no viene en el payload) |
| Contadores | En la actualización **no** se toca ningún contador: ni `IDCOMPRA` ni `NUMALBPRO`. El contador de dominio sólo se avanza **en el alta**, y sólo cuando el número entrante es **mayor** que el almacenado (familia de dominio, ADR-026) |

> La reconciliación empareja **por `NUMLIN`** (`lineNumber`), que es la clave que
> escribe el mapper. Si la reconciliación no deja exactamente las líneas
> esperadas, el gateway lanza una excepción (500): es una reconciliación
> incompleta, no un aviso.

---

## E · borrado del albarán

El borrado es un endpoint propio, **no** es una operación del `sync`.

```bash
# Albarán existente → 204, cuerpo vacío
curl -s -i -X DELETE "http://localhost:8086/api/purchase-notes/2026/42" \
  -H "Authorization: Bearer local-dev-token-change-me"

# Albarán inexistente → 404
curl -s -i -X DELETE "http://localhost:8086/api/purchase-notes/2026/999999" \
  -H "Authorization: Bearer local-dev-token-change-me"
```

| Situación | Status | Cuerpo |
|---|---|---|
| Albarán existente y **no facturado** | **204** | *(vacío)* |
| Albarán inexistente | **404** | `{"error":"not_found","message":"Purchase note '2026/999999' does not exist in the external ERP"}` |
| Albarán **ya facturado** | **409** | `{"error":"already_invoiced","message":"Purchase note '2026/42' is already invoiced in the external ERP"}` |
| Ejercicio con 3 dígitos (`/123/42`) | **400** | `{"error":"validation","message":"Invalid exercise '123': must have 2 or 4 digits"}` |
| Número `0` (`/2026/0`) | **400** | `{"error":"validation","message":"Invalid value: 'number' value '0': must be greater than 0"}` |
| Sin `Authorization` | **401** | — |

Notas del contrato:

- El **ejercicio de la URL admite 2 o 4 dígitos**: `/2026/42` y `/26/42`
  apuntan al mismo albarán, porque el ERP lo guarda con 2 dígitos
  (`PurchaseNoteIdentificationMapper.toStoredExercise`, ADR-037).
- El orden de las guardas del borrado es **404 antes que 409**: una fila ausente
  no tiene número de factura, así que su estado de facturación es siempre "no
  facturado" y un 409 sería un diagnóstico equivocado.
- El borrado es **en cascada y ordenado**: primero las líneas (`albfaclp`), luego
  `flush`, y sólo después la cabecera (`albfaccp`), porque la tabla de líneas
  tiene FK a la de cabecera.
- El estado de facturación se **revalida dentro de la transacción de borrado**: un
  albarán facturado entre la validación y el borrado no se borra.

---

## X · casos de error

Todos verificados **uno a uno** contra la aplicación en marcha el **2026-11-13**
(perfil `dev`, SQL Server real), sobre una mutación del payload **A**.

### X1 · ejercicio inválido → **400**

Cambiar `"exercise": 2026` por `"exercise": 123`:

```
400 {"error":"validation","message":"Invalid exercise '123': must have 2 or 4 digits"}
```

### X2 · token de enum desconocido → **400**

Cambiar `"series": "MAIN"` por `"series": "RECTIFICACION"`:

```
400 {"error":"validation","message":"Invalid purchase note: 'series' value 'RECTIFICACION': unknown value"}
```

Lo mismo con `"vatType": "CATALOGO"` (el token español antiguo), con
`"pricing.discount.kind": "PERCENT"` y con `"currency.currency": "XXX"`. Los
tokens del contrato son **los nombres de las constantes** (ADR-041).

### X3 · importe negativo → **400**

Cambiar `"totals": { "taxableBase": 1508.50 … }` por `"taxableBase": -100.0`:

```
400 {"error":"validation","message":"Invalid amount '-100.0': negative"}
```

Un importe con **más** de 2 decimales, en cambio, se redondea y se acepta (§2.3).

### X4 · cantidad negativa → **400**

Cambiar `"quantity": 2.000` por `"quantity": -2.000`:

```
400 {"error":"validation","message":"Invalid purchase note: 'pricing.lineTotal' value '-1700.00': must not be negative because a negative line amount is not representable"}
```

El mensaje **no** habla de la cantidad sino del importe de la línea: la
valoración se calcula **antes** de que el aggregate compruebe el signo, y un
importe negativo no es representable (ADR-054).

### X5 · albarán sin líneas → **400**

Cambiar `"lines": [ … ]` por `"lines": []`:

```
400 {"error":"validation","message":"Invalid purchase note: 'lines' value '0': must contain at least one line"}
```

> Una lista **vacía** pasa la Bean Validation (`@NotNull` sólo descarta el
> `null`) y la rechaza el **agregado**: por eso este caso es **400** y no 422.
> Un `"lines": null` sí sería **400** (`lines: must not be null`).

### X6 · totales descuadrados con las líneas → **400**

Con el payload **A**, cambiar el precio de la línea 1 de `850.00` a `900.00` sin
recalcular los totales:

```
400 {"error":"validation","message":"Invalid purchase note: 'lines' value '1508.50': does not match the sum of the line totals '1594.00'"}
```

### X7 · proveedor inexistente → **422**

Cambiar `"provider": { "code": 3366 … }` por `"code": 999999`:

```
422 {"error":"provider_not_found","message":"Provider 999999 does not exist in the external ERP"}
```

### X8 · forma de pago inexistente → **422**

Cambiar `"paymentMethod": "Transferencia Internac. UE"` por `"Forma Que No Existe"`:

```
422 {"error":"payment_method_not_found","message":"Payment method 'Forma Que No Existe' does not exist in the external ERP"}
```

> El contrato manda el **nombre**, así que el mensaje nombra el nombre. En `sales`
> el mismo caso se escribe con el **código** (`G0`), porque allí el cable lleva el
> código.

### X9 · artículo inexistente → **422**

Cambiar `"sku": "HP00156"` por `"sku": "NOEXISTE"`:

```
422 {"error":"product_not_found","message":"Products NOEXISTE do not exist in the external ERP"}
```

El mensaje nombra **todos** los SKU que faltan (el caso de uso los recorre y
reúne la lista antes de abortar).

### X10 · tres días de vencimiento → **422**

Cambiar `"paymentDays": [10, 20]` por `"paymentDays": [10, 20, 25]`:

```
422 {"error":"validation","message":"El albarán de compra declara 3 días de vencimiento y el ERP Externo sólo admite 2 (columnas DIAPAG1 y DIAPAG2)."}
```

Es el único mensaje de este catálogo en castellano, porque el campo es
*round-trip* y el texto va dirigido a la persona que opera el ERP (ADR-009).

### X11 · albarán ya facturado → **409**

Reenviar el payload **A** (`number` 42) sobre un albarán que ya tiene factura
(en el ERP, `NUMFAC > 0`):

```
409 {"error":"already_invoiced","message":"Purchase note '2026/42' is already invoiced in the external ERP"}
```

> El estado de facturación **no es dominio** del agregado: lo lee la proyección de
> infraestructura `PurchaseNoteBillingStatus` y lo consulta el caso de uso
> (`isAlreadyInvoiced`). El gateway lo **revalida** dentro de la transacción de
> escritura, así que un albarán facturado entre la validación y el `save` también
> devuelve 409.
>
> **Cómo reproducirlo:** el bridge nunca factura, así que `NUMFAC` hay que fijarlo a
> mano en `albfaccp` antes de reenviar el payload.

---

## 4. Qué se persiste realmente

### 4.1 `albfaccp` — cabecera del albarán

| Columna | Tipo | Origen |
|---|---|---|
| `CAN` | `char(2)` | `PurchaseNoteDefaults.CHANNEL` = `"B"` — regla de la integración, no parámetro (ADR-049) |
| `EJEALB` | `numeric(2,0)` | `exercise % 100` (`toStoredExercise`, ADR-037) |
| `NUMALB` | `numeric(7,0)` | `number` |
| `CODPRO` | `numeric(7,0)` | `provider.code` |
| `SERFAC` | `numeric(2,0)` | `series`, traducido por `BillingSeriesColumnTranslator` (ADR-042) |
| `EJEFAC` / `NUMFAC` | `numeric(2,0)` / `numeric(7,0)` | El bridge nunca factura: `0`. `NUMFAC > 0` significa facturado (ADR-025) |
| `CODUSU` | `char(4)` | `PurchaseNoteDefaults.USER_CODE` = `"TML"` |
| `COMUNICA` | `char(1)` | `PurchaseNoteDefaults.COMMUNICATION_FLAG` = `"0"` |
| `SEMANA` | `numeric(2,0)` | Sin fuente en el dominio |
| `idcompra` | `numeric(18,0)` | **Contador técnico `IDCOMPRA`** (ADR-026) |
| `FECALB` | `datetime` | `dates.issueDate` (o `orderDate` si falta) |
| `FECPED` | `datetime` | `dates.orderDate` |
| — | | **`dates.deliveryDate` no tiene columna** |
| `FORPAG` | `char(2)` | El **código** resuelto del catálogo a partir del nombre |
| `NUMVEN` / `PRIVEN` / `ENTVEN` | `numeric(3,0)` | Número de vencimientos, prioridad y entrada, vía `PaymentConditionsColumnTranslator` |
| `DIAPAG1` / `DIAPAG2` | `numeric(2,0)` | Los (máximo dos) días de vencimiento |
| `CODREP` | `numeric(7,0)` | El agente comercial, vía `AgentColumnTranslator` (`NONE = 4`) |
| `SUPED` | `char(50)` | `references.orderReference` (truncado) |
| `OBSPED` / `OBSINT` | texto | `observations.publicObservations` / `internalObservations` |
| `REGIVA` | `char(3)` | `taxConfiguration.vatRegime` |
| `TIPIVA` | `char(1)` | `taxConfiguration.vatExemption` |
| `TPCIVA1..5` | `numeric(6,3)` | Los porcentajes de `taxConfiguration.vatRates`, uno por tramo |
| `CODDIV` | `char(3)` | `currency.currency` |
| `ULTVAL` | `numeric(19,8)` | `currency.exchangeRate` |
| `TOTFAC` | `numeric(19,6)` | `totals.total` |
| `IMPBAS1..5` | `numeric(19,6)` | Las bases del desglose, por tramo |
| `IMPIVA1..5` | `numeric(19,6)` | Las cuotas del desglose, por tramo |
| `TANIRPF` | `numeric(5,2)` | `taxConfiguration.withholding.rate` |
| `IMPBASIRPF` / `IMPIRPF` | `numeric(19,6)` | La base y el importe de la retención |
| `CODTRA` | `numeric(7,0)` | `shippingDetails.carrier.code` |
| `TIPPOR` | `char(75)` | `shippingDetails.transportType` (truncado) |
| `IMPPOR` | `numeric(19,6)` | `shippingDetails.freightCost` |
| `tracking` | `char(30)` | `shippingDetails.tracking.code` (truncado) |
| `PESO` | `numeric(19,6)` | `shippingDetails.weight` |
| `VOL` | `numeric(19,6)` | Sin fuente en el dominio: cero |
| `*DIV` | `numeric(19,6)` | Los importes en la **divisa del documento**, cuando no es EUR |

### 4.2 `albfaclp` — líneas del albarán

| Columna | Tipo | Origen |
|---|---|---|
| `IDRECNO` | identity | autogenerado |
| `CAN` / `EJEALB` / `NUMALB` | | La FK con la cabecera |
| `NUMLIN` | `int` | `lineNumber` — la clave con la que se reconcilian las líneas |
| `IDLINEA` | `int` | **Contador técnico `IDLINEA`**: un bloque entero por albarán (ADR-026) |
| `CODART` | `char(20)` | `sku` |
| `DESMOD` | `char(100)` | `description` (**truncada a 100**, ADR-009) |
| `CANPED` / `CANSER` | `numeric(19,6)` | `quantity` — **duplicado**: la cantidad pedida y la servida son la misma |
| `CODALM` | `char(5)` | Sin almacén en el dominio: cadena vacía |
| `FECENT` | `datetime` | La fecha de emisión del documento (no hay fecha de línea en el contrato) |
| `PESO` | `numeric(19,6)` | `weight` |
| `VOL` | `numeric(19,6)` | Sin fuente: cero |
| `PRE` | `numeric(19,6)` | `pricing.unitPrice` |
| `PRECOS` | `numeric(19,6)` | `pricing.unitCost` |
| `SUBTOT` | `numeric(19,6)` | El importe de la línea (precio × cantidad − descuento) |
| `TANDTO` | `numeric(6,2)` | El descuento **porcentual** (la cascada, aplanada a un único porcentaje). El descuento de importe fijo **no** cabe: se escribe a `0.00` |
| `TIPIVAART` | `char(1)` | `taxInfo.vatType`, traducido por `ProductVatTypeColumnTranslator` (ADR-042) |
| `SERIE` | texto | `serialNumbers`, separados por comas |
| — | | **`warrantyDays` y `batches` no tienen columna** |
| `PREDIV` / `SUBTOTDIV` / `PUNVERDIV` | `numeric(19,6)` | Los importes en la divisa del documento |

### 4.3 Los tres contadores (`newcontador`)

El módulo de compra consume **tres** contadores, de **las dos familias** distintas
(ADR-026). Son tipos separados, así que una mezcla no compila:

| `CAN` | `EJE` | `ELEMENTO` | Familia | Para qué | Cómo avanza |
|---|---|---|---|---|---|
| `ZZ` | `99` | `IDCOMPRA` | **Técnica** | `albfaccp.idcompra` | `+1` atómico (`nextValue`) |
| `B` | `26` | `NUMALBPRO` | **De dominio** (el número lo posee Datom) | Numeración de albaranes de compra | **Sólo** avanza cuando el número entrante es **mayor** que el almacenado (`ensureAndAdvance`); el bridge nunca genera un `+1` |
| `ZZ` | `99` | `IDLINEA` | **Técnica** | `albfaclp.idlinea` | Reserva un **bloque** entero de identificadores por albarán (`nextLineIds`) |

> `IDCOMPRA` **nunca** es una señal de facturación: es un identificador técnico de
> Wingest (ADR-026). La señal de facturación es `NUMFAC > 0` (ADR-025).

---

## 5. Verificación

| Check | Resultado esperado | Observado en vivo (2026-11-13) |
|---|---|---|
| Payload A (`note-42.json`) | **200** con el albarán rehidratado | **200** |
| Payload B (`note-43.json`) | **200** | **200** |
| Payload C (`note-44.json`) | **200** | **200** |
| Payload D (UPSERT del `42`) | **200** | **200** (mismo `POST /sync` sobre un albarán ya sembrado) |
| `DELETE /api/purchase-notes/2026/42` | **204**, cuerpo vacío | cubierto por la suite de contrato |
| `DELETE /api/purchase-notes/2026/999999` | **404** `not_found` | **404** `not_found` (observado) |
| X1 (ejercicio `123`) | **400** `validation` | **400** (observado) |
| X2 (serie `RECTIFICACION`) | **400** `validation` | **400** (observado) |
| X3 (importe negativo) | **400** `validation` | **400** (observado) |
| X4 (cantidad negativa) | **400** `validation` | **400** (observado) |
| X5 (`lines: []`) | **400** `validation` | **400** (observado) |
| X6 (totales descuadrados) | **400** `validation` | **400** (observado) |
| X7 (proveedor `999999`) | **422** `provider_not_found` | **422** (observado) |
| X8 (forma de pago inexistente) | **422** `payment_method_not_found` | **422** (observado) |
| X10 (tres días de vencimiento) | **422** `validation` | **422** (observado) |
| X11 (albarán con `NUMFAC > 0`) | **409** `already_invoiced` | cubierto por la suite de contrato |

Los status de esta tabla son los que produce el código y los que fijan los tests
del módulo:

| Evidencia | Qué fija |
|---|---|
| `PurchaseNoteSyncControllerTest` | 200 con la forma del `PurchaseNoteDto`; 400 (JSON malformado, campo ausente, token desconocido, valor malformado); 409 `already_invoiced`; 422 `provider_not_found` / `payment_method_not_found` / `product_not_found` / `validation`; 503 `technical_error`; 401 sin token |
| `PurchaseNoteDeleteControllerTest` | 204; 404 `not_found`; 409 `already_invoiced`; 400; 422; 503; 401 |
| `PurchaseNoteTest`, `PurchaseNoteDtoMapperTest` | Las invariantes del agregado (al menos una línea, cuadre de totales, escalas, signos, moneda) |
| `WingestPurchaseNoteGatewayTest`, `PurchaseNoteEntityMapperTest` | El cap de `FORPAG`, los días de vencimiento, la cascada de borrado y la reconciliación de líneas |
| `PurchaseNoteLifecycleIT` | El ciclo completo contra **SQL Server real** (Testcontainers): alta, actualización, borrado, auditoría y contadores |

### 5.1 El script que lo verifica todo

```bash
BASE_URL=http://localhost:8085 scripts/seed-and-test-purchase-audit.sh
```

El script **siembra** los tres albaranes del catálogo, valida que la respuesta
rehidratada conserva el contrato enviado y que tiene la forma del
`PurchaseNoteDto`, y lanza **las seis auditorías** del catálogo de auditoría. No
borra nada: al terminar, los albaranes `42`, `43` y `44` siguen en la base de
datos de la aplicación en marcha, listos para seguir probando desde Postman.

---

> **Nota de alcance.** Este catálogo nació **derivado del código** y de los **datos
> reales del seed** —los códigos de proveedor, forma de pago y artículo proceden
> todos de `app/src/main/resources/data.sql` y ningún código inventado aparece en
> los payloads válidos—, y desde el **2026-11-13** los **casos base** y los
> **casos de error** están **verificados en vivo** contra la aplicación en marcha
> (Docker local, `http://localhost:8085`, perfil `dev`, SQL Server real).
