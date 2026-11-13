# Catálogo de payloads de prueba — sincronización de albaranes de compra (RF-8)

| Campo | Valor |
|---|---|
| **Módulo** | `purchase` — sin subdominio: el paquete es `com.digalco.erp.purchase` |
| **Endpoint** | `POST /api/purchase-notes/sync` (y `DELETE /api/purchase-notes/{exercise}/{number}`) |
| **Requisito** | RF-8 (sincronización del albarán de compra), RF-8c (borrado) |
| **Paquete** | `com.digalco.erp.purchase.infrastructure.http.controller` |
| **Estado** | Payloads **derivados del código real** de `purchase/` y de los **datos reales del seed** (`app/src/main/resources/data.sql`). Los **casos base** de sincronización (alta y actualización) están **verificados en vivo** el **2026-11-13** mediante `scripts/seed-and-test-purchase-audit.sh` contra la aplicación en marcha (Docker local, `http://localhost:8085`, perfil `test`): los albaranes `42`, `43` y `44` se sembraron por `POST /api/purchase-notes/sync` y los tres respondieron **200** (§5.1). Los **casos de error** (X1..X11) y el borrado **no** se Lanzaron a mano uno a uno en esa ejecución: siguen respaldados por los **tests de contrato** del módulo (`PurchaseNoteSyncControllerTest`, `PurchaseNoteDeleteControllerTest`) y por los tests del dominio y de la aplicación (`PurchaseNoteTest`, `PurchaseNoteCommandMapperTest`, `SyncPurchaseNoteUseCaseTest`). |
| **Idioma** | prosa en castellano; identificadores, literales y mensajes en inglés (ADR-024) |
| **Alcance** | Catálogo de payloads JSON que cubren el alta de un albarán, la actualización (UPSERT) y el borrado, con las **tres guardas de referencia** (proveedor, forma de pago, artículos), la invariante de cuadre de la base imponible, el cap de `FORPAG` (2 caracteres), el truncado de `DESMOD` (100 caracteres) y el estado de facturación |
| **Decisiones cerradas** | ADR-007 (doble vía de construcción), ADR-009 §2.9 (cap de `FORPAG`), ADR-012 (UPSERT por clave natural), ADR-025 (`NUMFAC > 0` = facturado), ADR-026 (familias de contadores), ADR-037 (ejercicio a 2 dígitos), ADR-044 (borrado), ADR-047 (guardas de existencia), ADR-048 (adaptadores de referencia neutrales de vendor), ADR-049 (el canal `CAN` sale del dominio), ADR-054 (escalas y redondeo), ADR-058 (taxonomía de excepciones y contrato HTTP), ADR-061 (fechas `dd-MM-yyyy` en el borde REST) |

---

## 0. Para qué sirve este documento

Un catálogo de payloads **listos para probar a mano** contra el endpoint de
sincronización del albarán de compra, con los errores que produce cada guarda y
la referencia de lo que queda realmente escrito en `albfaccp` y `albfaclp`.

A diferencia del albarán de venta, el de compra tiene una superficie **plana**:
una cabecera, una lista de líneas y tres importes. No hay jerarquía de packs,
ni trazabilidad, ni desglose de IVA, ni descuentos, ni serie de facturación
(§0.3). Por eso el catálogo es corto y cada caso aísla **una** regla.

Todos los datos que el endpoint exige y que este documento usa **sólo** del
seed `app/src/main/resources/data.sql`.

### 0.1 Mapa de la documentación de `purchase`

| Artefacto | Foco | Cuándo consultarlo |
|---|---|---|
| [`purchase-note-domain-design.md`](purchase-note-domain-design.md) | Documento **integral** del módulo: aggregate root, entidad de línea, VOs (`PurchaseNoteId`, `PurchaseNoteNumber`, `PaymentMethodCode`, `MonetaryAmount`, `Quantity`), política de escalas, invariantes P1..P13 / A1 / V1..V7, persistencia real en Wingest y contrato HTTP | Lectura completa del módulo |
| [`purchase-note-aggregate-root-spec.md`](purchase-note-aggregate-root-spec.md) | **Especificación técnica normativa de la raíz**: identidad, estados, liquidación económica, invariantes de agregación, persistencia y algoritmo de construcción validada / bypass | Cuando el cambio afecta a la **cabecera**, a las **reglas entre cabecera y líneas** o a la **construcción del agregado** |
| **`purchase-note-postman-payloads.md`** (este fichero) | **Catálogo de payloads JSON** con datos reales del seed: alta, UPSERT, borrado, guardas de referencia, invariante de cuadre, cap de `FORPAG`, truncado de `DESMOD` y qué se persiste en `albfaccp` / `albfaclp` | Pruebas manuales (Postman / `curl`) y referencia de lo que se persiste |
| [`purchase-note-audit-postman-payloads.md`](purchase-note-audit-postman-payloads.md) | **Catálogo de payloads de auditoría** (RF-8d): auditoría unitaria y por lotes de los mismos albaranes, con el vocabulario de discrepancias y la tabla de status de error | Probar la capacidad que **compara** lo que este catálogo **escribe** |
| [`sync-purchase-note-usecase-ports.svg`](sync-purchase-note-usecase-ports.svg) | Puertos y adaptadores del caso de uso de **sincronización**: controller, caso de uso, mapper, colaboradores y los cuatro puertos de salida | Modificar el camino de escritura |
| [`delete-purchase-note-usecase-ports.svg`](delete-purchase-note-usecase-ports.svg) | Puertos y adaptadores del caso de uso de **borrado** | Modificar el borrado |
| [`audit-purchase-notes-usecase-ports.svg`](audit-purchase-notes-usecase-ports.svg) | Puertos y adaptadores de la **auditoría** (unitaria y por lotes) | Modificar la auditoría |
| [`purchase-note-overview.svg`](purchase-note-overview.svg) | Forma del agregado sin ruido | Orientación en 30 segundos |
| [`purchase-note-header.svg`](purchase-note-header.svg) | Detalle de cabecera y totales | Modificar un VO de cabecera |
| [`purchase-note-lines.svg`](purchase-note-lines.svg) | Detalle de `PurchaseNoteLine` | Modificar una línea |

### 0.2 Los datos reales del seed (`app/src/main/resources/data.sql`)

| Dato | Valor | Dónde vive en el seed |
|---|---|---|
| Proveedor | `3366` / `CHG-Meridian AG` (GROB-GERAU, Hessen, Alemania) | fila `proveedo` |
| Forma de pago | `XI` / `Transferencia Internac. UE` (es la del propio proveedor `3366`) | fila `forpag` |
| Artículos | `HP00124`, `HP00156`, `HP01624`, `HP01702`, `HP03024`, `DELL01665`, `RATUSB`, `TECUSB`, `VAL00011`, `AMP00014`, `AMP00025`, `CABVGA18M`, `CLB-COR`, `000100440` | filas `articulo` |

El catálogo completo de `forpag` del seed (todos los códigos son de **1 o 2
caracteres**, que es el límite de la columna `FORPAG`):

| Código | Descripción | Código | Descripción |
|---|---|---|---|
| `CC` | Criterio de Caja | `P1` | Pagaré a 180 días |
| `CF` | Confirming | `P2` | Pagaré a 120 días |
| `CO` | Contado Contra Entrega | `P3` | Pagaré a 30 días |
| `CR` | Contrareembolso | `P6` | Pagaré a 60 días |
| `G0` | Recibo a la Vista | `P9` | Pagaré a 90 días |
| `G1` | Recibo a 120 días | `PP` | PayPal Europa |
| `G2` | Recibo a 15 días | `T0` | Talón Contra Entrega |
| `G3` | Recibo a 30 días | `T3` | Talón a 30 días |
| `G4` | Recibo a 45 días | `TC` | Tarjeta de Crédito - NO USAR |
| `G6` | Recibo a 60 días | `TF` | Transferencia - NO USAR |
| `G9` | Recibo a 90 días | `TS` | Transferencia Segura - NO USAR |
| `LE` | Letra | `VA` | Tarjeta Nacional |
| `XI` | Transferencia Internac. UE | `VB` | Tarjeta Nacional Tienda |
| `X0` | Transferencia Previa | `VE` | Tarjeta Europea |
| `X1` | Transferencia Contra Entrega | `VI` | Tarjeta No Europea |
| `X2` | Transferencia 15 días | `ZF` | Factoring UE |
| `X3` | Transferencia 30 días | `XC` | Transferencia Internac. UE Contra Entrega |
| `X6` | Transferencia a 60 días | `XA` / `XB` | Transferencia Internac. No EU (y contra entrega) |
| `E` / `G` / `PA` / `RB` / `RC` | *NO USAR* (legado de un solo carácter) | | |

> **Cómo se resuelve el código de la forma de pago.** `PaymentMethodReferenceGateway`
> delega en `LocatePaymentMethodUseCase.locateByCode(...)`, que hace un
> `findById(code.trim())` sobre `forpag`: la búsqueda es por **clave primaria**,
> así que el código debe coincidir **exactamente** con la fila del seed
> (`"XI"`, no `"xi"` ni `"XI "`). El recorte de espacios sí se aplica.
>
> **Cómo se resuelve el artículo.** `ProductReferenceGateway` delega en
> `LocateProductUseCase.existsBySku(...)` sobre `articulo.CODART`. Un código de
> artículo de más de 20 caracteres lo rechaza la invariante de `ProductSku` y el
> puerto responde "no existe" (no es un error): el resultado es un **422
> `product_not_found`**, no un 400.

### 0.3 Lo que el albarán de compra **no** tiene

Deliberadamente, y a diferencia del albarán de venta:

| Ausente | Consecuencia observable |
|---|---|
| Jerarquía de líneas (packs, componentes, extensiones) | Las líneas son **planas**: `lineNumber` sólo ordena y empareja, no jerarquiza |
| Trazabilidad (nº de serie, lote) | `SER` / lote no se escriben |
| Desglose de IVA por línea | `TIPIVAART` se escribe como **cadena vacía** |
| Tipo impositivo o serie de facturación en el dominio | `SERFAC` es la constante `1` de infraestructura; `EJEFAC`/`NUMFAC` se escriben a `0` |
| Descuento de línea | `TANDTO` se escribe a `0.00` |
| Almacén, logística, agente comercial, referencias, observaciones | `CODALM` se escribe como cadena vacía y no hay más columnas |
| Divisa | `MonetaryAmount` es `record(BigDecimal value)`, sin `Currency` |
| Versión / concurrencia optimista | El UPSERT es por clave natural (ADR-012) |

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
| Perfil | `test` | `-Dspring-boot.run.profiles=test` |
| Puerto | **8086** | `app/src/main/resources/application-test.yml` (`server.port`) |
| Base de datos | **H2 en memoria**, `MODE=MSSQLServer`, URL `jdbc:h2:mem:erp-bridge-customer` | `application-test.yml` (`spring.datasource.url`) |
| Seed | `spring.sql.init.mode: always` → se aplica `app/src/main/resources/data.sql` | `application-test.yml` |
| Esquema | `spring.jpa.hibernate.ddl-auto: create-drop` → se crean `albfaccp`, `albfaclp`, `newcontador`, `forpag`, `proveedo`, `articulo`… | `application-test.yml` |
| Token | `local-dev-token-change-me` | `erp.security.token` en `application-test.yml` |
| Consola H2 | `/h2-console` (activada) | `spring.h2.console` en `application-test.yml` |

> El perfil `test` **crea** el esquema de las tablas de Wingest (`albfaccp`,
> `albfaclp`, `newcontador`) a partir del mapeo JPA, así que la aplicación
> arranca con las tablas vacías y con los datos maestros del seed.
>
> `data.sql` se vuelve a aplicar **en cada arranque** y `create-drop` borra el
> esquema: cualquier fila que añadas a mano (por ejemplo una forma de pago de
> tres caracteres, §3 X8) desaparece al reiniciar.

### 1.2 Cabeceras HTTP

```bash
curl -s -i -X POST "http://localhost:8086/api/purchase-notes/sync" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer local-dev-token-change-me" \
  --data-binary @A-simple.json
```

| Cabecera | Valor | Por qué |
|---|---|---|
| `Content-Type` | `application/json` | El cuerpo es un `PurchaseNoteRequest` |
| `Authorization` | `Bearer <erp.security.token>` | `SecurityConfig` protege `/api/purchase-notes/**` con `.authenticated()`; el token del perfil `test` es `local-dev-token-change-me` |

> **No hay `context-path`.** El endpoint vive en `/api/purchase-notes/sync`, no
> bajo `/api/v1`: no existe `server.servlet.context-path` en ningún
> `application.yml` del repositorio.

### 1.3 Respuesta

El controller responde **200** (nunca 201) con la **identidad** del albarán
persistido, y sólo con la identidad: `SyncPurchaseNoteResponse(exercise, number)`.

```json
{
  "exercise": 2026,
  "number": 42
}
```

| Campo | Tipo | Valor | Nota |
|---|---|---|---|
| `exercise` | `int` | `2026` | **El ejercicio tal y como lo envió Datom**, no la forma de 2 dígitos con la que lo guarda el ERP (`EJEALB = 26`). El `PurchaseNoteId` conserva el valor recibido y la normalización a 2 dígitos ocurre **sólo** en la infraestructura (`PurchaseNoteIdentificationMapper.toStoredExercise`) |
| `number` | `int` | `42` | El número del albarán |

A diferencia del albarán de venta (ADR-035), la respuesta de compra **no**
rehidrata el documento: no devuelve líneas, ni importes, ni el proveedor. El
albarán de compra no tiene un DTO de rehidratado; lo que se persiste se puede
contrastar con la auditoría (RF-8d) o directamente contra las tablas (§4).

> El cuerpo **no** distingue el alta de la actualización: no lleva un campo de
> acción (`CREATED` / `UPDATED`). Datom deduce el estado por sí mismo.

### 1.4 Errores

| Situación | Status | Cuerpo |
|---|---|---|
| Sin `Authorization` | **401** | — |
| JSON malformado | **400** | `{"error":"validation","message":"Request body is missing or malformed"}` |
| Campo obligatorio ausente o `null` | **400** | `{"error":"validation","message":"<campo>: must not be null"}` |
| Ejercicio inválido (no tiene 2 ni 4 dígitos) | **400** | `{"error":"validation","message":"Invalid exercise '123': must have 2 or 4 digits"}` |
| Número de albarán `≤ 0` | **400** | `{"error":"validation","message":"purchase note number must be greater than 0"}` |
| Código de proveedor `≤ 0` | **400** | `{"error":"validation","message":"Invalid code value: 0 (must be > 0)"}` |
| Importe o cantidad negativo | **400** | `{"error":"validation","message":"monetary amount must not be negative"}` / `"quantity must not be negative"` |
| Forma de pago en blanco | **400** | `{"error":"validation","message":"payment method code must not be blank"}` |
| El albarán no tiene líneas | **422** | `{"error":"validation","message":"a purchase note must have at least one line"}` |
| La base imponible no cuadra con las líneas | **422** | `{"error":"validation","message":"purchase note taxable base 99.00 does not match the sum of its lines 30.00"}` |
| Código de forma de pago más largo que `FORPAG` | **422** | `{"error":"validation","message":"El código de forma de pago del albarán de compra excede los 2 caracteres del ERP Externo (tiene 3). No se puede truncar la forma de pago."}` |
| Proveedor inexistente | **422** | `{"error":"provider_not_found","message":"Provider 9999 not found in the external ERP"}` |
| Forma de pago inexistente | **422** | `{"error":"payment_method_not_found","message":"Payment method ZZ not found in the external ERP"}` |
| Artículo inexistente | **422** | `{"error":"product_not_found","message":"Product NOEXISTE not found in the external ERP"}` |
| Albarán ya facturado | **409** | `{"error":"already_invoiced","message":"Purchase note '2026/42' is already invoiced in the external ERP"}` |
| Fallo técnico (SQL de Wingest o catálogo) | **503** | `{"error":"technical_error","message":"..."}` |

> **Por qué hay dos familias de 4xx.** El bridge distingue el **payload
> malformado** del **invariante de negocio roto** (ADR-050 / ADR-058):
>
> - `MalformedPayloadException` → **400 `validation`**. La cubre
>   `InvalidPurchaseNoteValueException` (valores de línea y de cabecera),
>   `InvalidExerciseException` y `InvalidCodeException` (VOs de `shared`).
> - `DomainException` → **422 `validation`**. La cubre
>   `InvalidPurchaseNoteException` (invariantes del agregado: al menos una
>   línea, cuadre de la base imponible) y `PaymentMethodCodeTooLongException`.
>
> Los **422 con código propio** (`provider_not_found`,
> `payment_method_not_found`, `product_not_found`) los produce el vocabulario
> cerrado `PurchaseNoteSyncError`; el **409** lo produce
> `PurchaseNoteAlreadyInvoicedException`, que es un `ConflictException`.
>
> El mapeo a HTTP vive **exclusivamente** en el `@RestControllerAdvice` global
> `shared/infrastructure/http/GlobalExceptionHandler`: ningún controller del
> módulo contiene un `try/catch`.

---

## 2. Contrato del payload

`PurchaseNoteRequest` (`com.digalco.erp.purchase.infrastructure.http.dto`). Los
campos marcados como obligatorios lo son por Bean Validation (`@NotNull`).

> **Ojo con el nombre del número.** En el **wire** el campo se llama `number`
> (el componente del record `PurchaseNoteRequest`). El nombre `noteNumber` es el
> del **comando** interno (`PurchaseNoteCommand`), que ya no viaja por HTTP.

| Campo | Tipo | Obligatorio | Notas |
|---|---|---|---|
| `exercise` | `Integer` | sí | Ejercicio fiscal. `Exercise.create` admite **2 o 4 dígitos** (`10..99` o `1000..9999`); `2026` y `26` son válidos, `123` no |
| `number` | `Integer` | sí | Mayor que 0 (`PurchaseNoteNumber`) |
| `issueDate` | `LocalDate` | sí | Formato **`dd-MM-yyyy`** (ADR-061, `RestDateSerializationConfiguration`). Ningún DTO declara `@JsonFormat` |
| `providerCode` | `Integer` | sí | Código de `proveedo.CODPRO`. `Code.create` exige `> 0` |
| `paymentMethodCode` | `String` | sí | Código de `forpag.FORPAG`. No puede ir en blanco y **no puede pasar de 2 caracteres** (§3, caso X8) |
| `taxableBase` | `BigDecimal` | sí | Base imponible. **Debe ser igual a la suma de los `subtotal` de las líneas** (§2.3) |
| `vatAmount` | `BigDecimal` | sí | Cuota de IVA. Es un **dato**, no un cálculo: el bridge no lo contrasta con ninguna tasa |
| `totalAmount` | `BigDecimal` | sí | Importe total. También es un **dato**: no hay invariante que lo compare con `taxableBase + vatAmount` |
| `lines` | `List<PurchaseNoteLineRequest>` | sí | Con **al menos una** línea: una lista vacía la rechaza el agregado |

Cada línea (`PurchaseNoteLineRequest`) lleva `lineNumber`, `productCode`,
`quantity`, `unitPrice` y `subtotal` obligatorios; `description` es **opcional**.

| Campo | Tipo | Obligatorio | Notas |
|---|---|---|---|
| `lineNumber` | `Integer` | sí | Mayor que 0. Es la clave con la que el gateway **empareja** las líneas en la reconciliación (§4.2) |
| `productCode` | `String` | sí | Código de `articulo.CODART`. Se recorta (`trim`) al construir la línea |
| `quantity` | `BigDecimal` | sí | Escala **6** propia del módulo de compra (`Quantity.SCALE = 6`, ADR-054). **No negativa** |
| `unitPrice` | `BigDecimal` | sí | Precio unitario. Escala de dominio **2** |
| `subtotal` | `BigDecimal` | sí | Importe de la línea. Escala de dominio **2**. Es el que suma en la base imponible |
| `description` | `String` | no | Se **trunca** a 100 caracteres al persistir (`DESMOD_MAX = 100`) |

### 2.1 Cabecera común a todos los payloads

Cambian `number`, `taxableBase`, `vatAmount`, `totalAmount` y `lines`; el resto
es literal:

```json
{
  "exercise": 2026,
  "number": 42,
  "issueDate": "01-03-2026",
  "providerCode": 3366,
  "paymentMethodCode": "XI",
  "taxableBase": 100.00,
  "vatAmount": 21.00,
  "totalAmount": 121.00,
  "lines": [
    {
      "lineNumber": 1,
      "productCode": "HP00156",
      "quantity": 2.000000,
      "unitPrice": 50.00,
      "subtotal": 100.00,
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado"
    }
  ]
}
```

### 2.2 Las tres escalas y el redondeo (ADR-054)

`DecimalScales` es el **único** dueño de la política de escalas del bridge:

| Escala | Valor | Dónde se aplica |
|---|---|---|
| `MONEY_SCALE` | **2** | `MonetaryAmount` (dominio): `taxableBase`, `vatAmount`, `totalAmount`, `unitPrice`, `subtotal` |
| `COLUMN_SCALE` | **6** | Columnas `numeric(19,6)` de Wingest: `TOTFAC`, `IMPBAS1`, `IMPIVA1`, `PRE`, `PRECOS`, `SUBTOT`, `CANPED`, `CANSER` |
| `Quantity.SCALE` | **6** | `CANPED` / `CANSER` (propia del módulo de compra; en `sales` la cantidad es de escala 3) |
| Redondeo | `HALF_UP` | `DecimalScales.ROUNDING_MODE` |

> Un importe con **más de 2 decimales se redondea**, no se rechaza: el contrato
> con Datom manda. Un importe o una cantidad **negativos sí se rechazan** (400).
>
> Consecuencia del redondeo: una base de `100.005` se guarda como `100.01` en el
> dominio, y si la suma de las líneas es `100.00` el cuadre **falla** (422). El
> cuadre se evalúa **después** del redondeo, nunca antes.

### 2.3 La única invariante de cuadre

`PurchaseNote.create(...)` (la vía **validada**, ADR-007) exige:

```
taxableBase  ==  suma de los subtotal de las líneas
```

La comparación es numérica (`compareTo`), no de escala. Ni `vatAmount` ni
`totalAmount` entran en la comparación: son datos que el bridge copia.

---

## 3. Catálogo de payloads

| # | `number` | Qué aísla | Resultado |
|---|---|---|---|
| **A** | 42 | Alta de un albarán de una línea | **200** |
| **B** | 43 | Multi-línea, escala 6 y truncado de `DESMOD` | **200** |
| **C** | 42 | Actualización (UPSERT) del albarán A | **200** |
| **D** | 42 / 999 | Borrado: existente y inexistente | **204** / **404** |
| **X1** | 45 | Fecha nula | **400** `validation` |
| **X2** | 45 | Ejercicio inválido | **400** `validation` |
| **X3** | 45 | Importe negativo | **400** `validation` |
| **X4** | 45 | Cantidad negativa | **400** `validation` |
| **X5** | 45 | Proveedor inexistente | **422** `provider_not_found` |
| **X6** | 45 | Forma de pago inexistente | **422** `payment_method_not_found` |
| **X7** | 45 | Artículo inexistente | **422** `product_not_found` |
| **X8** | 45 | Código de forma de pago de más de 2 caracteres | **422** `payment_method_not_found` (§3.1) |
| **X9** | 45 | Base imponible descuadrada | **422** `validation` |
| **X10** | 45 | Albarán sin líneas | **422** `validation` |
| **X11** | 42 | Albarán ya facturado | **409** `already_invoiced` |

> Los casos de error usan el `number` **45** para no chocar con el albarán real
> del caso A/C. Un payload de error **no escribe nada**: el caso de uso aborta
> antes del `save`.

### 3.1 El orden de las guardas (importante para leer las respuestas)

El caso de uso `SyncPurchaseNoteUseCase.execute` evalúa **en este orden**:

| Orden | Guarda | Si falla |
|---|---|---|
| 1 | Construcción del agregado (`PurchaseNoteCommandMapper` + `PurchaseNote.create`) | 400 `validation` (valor malformado) o 422 `validation` (invariante) |
| 2 | `purchaseNoteRepository.isAlreadyInvoiced(id)` | **409** `already_invoiced` |
| 3 | `providerReference.existsProvider(...)` | **422** `provider_not_found` |
| 4 | `paymentMethodReference.existsPaymentMethod(...)` | **422** `payment_method_not_found` |
| 5 | `productReference.existsProduct(...)` por línea | **422** `product_not_found` |
| 6 | `purchaseNoteRepository.save(note)` | 422 `validation` (cap de `FORPAG`) o 503 `technical_error` |

> **Por qué el caso X8 devuelve `payment_method_not_found` y no el error de
> longitud.** El cap de `FORPAG` (`FORPAG_MAX = 2`) se comprueba **dentro del
> gateway**, es decir **después** de las guardas de referencia (orden 6). Y el
> seed **no tiene ninguna forma de pago de más de 2 caracteres**: todo código
> de tres letras o más falla antes, en el orden 4. Para ver el error de
> longitud hay que registrar primero una forma de pago de tres caracteres en
> `forpag` (consola H2 en `/h2-console`, URL
> `jdbc:h2:mem:erp-bridge-customer`, usuario `sa`, sin contraseña):
>
> ```sql
> INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES (N'ABC', 0, N'Forma de pago de tres caracteres (prueba)');
> ```
>
> y reenviar el payload con `"paymentMethodCode": "ABC"`: la respuesta pasa a
> ser **422 `validation`** con el mensaje
> `El código de forma de pago del albarán de compra excede los 2 caracteres del ERP Externo (tiene 3). No se puede truncar la forma de pago.`
> Es el único mensaje de este catálogo que está en castellano, porque la
> excepción vive en la capa de aplicación (`purchase/application/error/`).

---

## A · alta de un albarán de una línea

Un solo artículo (`HP00156`, el ordenador HP 8000 Elite del catálogo real), dos
unidades a 50,00 €.

**Resultado:** **200** — `{"exercise": 2026, "number": 42}`

### Payload — `number` 42

```json
{
  "exercise": 2026,
  "number": 42,
  "issueDate": "01-03-2026",
  "providerCode": 3366,
  "paymentMethodCode": "XI",
  "taxableBase": 100.00,
  "vatAmount": 21.00,
  "totalAmount": 121.00,
  "lines": [
    {
      "lineNumber": 1,
      "productCode": "HP00156",
      "quantity": 2.000000,
      "unitPrice": 50.00,
      "subtotal": 100.00,
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado"
    }
  ]
}
```

### Qué comprueba este caso

| Regla | Dónde vive | Efecto |
|---|---|---|
| El albarán tiene **al menos una** línea | `PurchaseNote.create` | — |
| La base imponible **cuadra** con las líneas (`100.00 == 100.00`) | `PurchaseNote.create` | — |
| El proveedor `3366` **existe** | `ProviderReferenceGateway` → `LocateProviderUseCase` | — |
| La forma de pago `XI` **existe** | `PaymentMethodReferenceGateway` → `LocatePaymentMethodUseCase` | — |
| El artículo `HP00156` **existe** | `ProductReferenceGateway` → `LocateProductUseCase` | — |
| El código de la forma de pago **cabe** en `FORPAG` (`"XI"`, 2 caracteres) | `PurchaseNoteEntityMapper.requireForpagCapacity` | — |

### Qué queda escrito

Cabecera `albfaccp`: `CAN = "B"`, `EJEALB = 26`, `NUMALB = 42`, `CODPRO = 3366`,
`SERFAC = 1`, `EJEFAC = 0`, `NUMFAC = 0`, `CODUSU = "TML"`, `COMUNICA = "0"`,
`SEMANA = 0`, `idcompra = <contador IDCOMPRA>`, `FECALB = FECPED = 01-03-2026`,
`FORPAG = "XI"`, `TOTFAC = 121.000000`, `IMPBAS1 = 100.000000`,
`IMPIVA1 = 21.000000`.

Línea `albfaclp`: `NUMLIN = 1`, `IDLINEA = <bloque del contador IDLINEA>`,
`CODART = "HP00156"`, `DESMOD = "Ordenador HP 8000 Elite USDT Reacondicionado"`,
`CANPED = CANSER = 2.000000`, `CODALM = ""`, `PRE = PRECOS = 50.000000`,
`SUBTOT = 100.000000`, `TANDTO = 0.00`, `TIPIVAART = ""`.

---

## B · albarán multi-línea, escala 6 y truncado de la descripción

Tres líneas reales del catálogo, cantidades con **6 decimales** y una
**descripción de más de 100 caracteres** para ver el truncado en `DESMOD`.

**Resultado:** **200** — `{"exercise": 2026, "number": 43}`

### Payload — `number` 43

```json
{
  "exercise": 2026,
  "number": 43,
  "issueDate": "05-03-2026",
  "providerCode": 3366,
  "paymentMethodCode": "XI",
  "taxableBase": 1999.00,
  "vatAmount": 419.79,
  "totalAmount": 2418.79,
  "lines": [
    {
      "lineNumber": 1,
      "productCode": "HP00124",
      "quantity": 1.500000,
      "unitPrice": 1200.00,
      "subtotal": 1800.00,
      "description": "Equipo reacondicionado - garantia 12 meses, workstation HP 8300 Elite USDT, CPU Intel Core 2 Duo E8500 3.16 GHz, memoria RAM 8 Gb. SO-DDR4, Windows 11 Pro y garantia ampliada a 2 anos con soporte onsite en peninsula"
    },
    {
      "lineNumber": 2,
      "productCode": "RATUSB",
      "quantity": 3.000000,
      "unitPrice": 25.50,
      "subtotal": 76.50,
      "description": "Ratón USB Reacondicionado"
    },
    {
      "lineNumber": 3,
      "productCode": "TECUSB",
      "quantity": 10.000000,
      "unitPrice": 12.25,
      "subtotal": 122.50
    }
  ]
}
```

### Qué comprueba este caso

| Regla | Efecto |
|---|---|
| Cuadre de la base: `1800.00 + 76.50 + 122.50 = 1999.00` | Coincide con `taxableBase` |
| Escala 6 de la cantidad | `1.500000`, `3.000000`, `10.000000` |
| Truncado de `DESMOD` | La descripción de la línea 1 **se corta a 100 caracteres** (`PurchaseNoteDefaults.DESMOD_MAX = 100`, `MappingUtils.truncate`). Es un truncado **silencioso**: la respuesta es **200** y no hay ningún aviso en el cuerpo |
| `description` ausente (línea 3) | Se escribe como **cadena vacía**, porque `DESMOD` no admite `null` |
| Varias líneas | Cada línea consume **un** identificador del bloque `IDLINEA` |

> El truncado de `DESMOD` es un campo **derivado** (la descripción es un texto
> libre que el ERP puede mostrar en pantalla), así que se aplica sin error
> (ADR-009). El único campo *round-trip* que el bridge **rechaza** en vez de
> truncar es `FORPAG`, y por eso tiene su propio error (§3.1, caso X8).

---

## C · actualización (UPSERT) de un albarán existente

El mismo `number` 42 del caso **A**, reenviado con **tres** unidades en vez de
dos y con una **línea nueva**. El gateway no inserta una segunda cabecera:
**actualiza** la fila que ya existe (ADR-012, clave natural `(CAN, EJEALB,
NUMALB)`).

**Resultado:** **200** — `{"exercise": 2026, "number": 42}`

### Payload — `number` 42 (segunda envío)

```json
{
  "exercise": 2026,
  "number": 42,
  "issueDate": "01-03-2026",
  "providerCode": 3366,
  "paymentMethodCode": "XI",
  "taxableBase": 299.00,
  "vatAmount": 62.79,
  "totalAmount": 361.79,
  "lines": [
    {
      "lineNumber": 1,
      "productCode": "HP00156",
      "quantity": 3.000000,
      "unitPrice": 50.00,
      "subtotal": 150.00,
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado"
    },
    {
      "lineNumber": 2,
      "productCode": "DELL01665",
      "quantity": 1.000000,
      "unitPrice": 149.00,
      "subtotal": 149.00,
      "description": "Monitor IPS 24\" DELL P2422H Reacondicionado"
    }
  ]
}
```

### Qué cambia en la base de datos

| Elemento | Efecto |
|---|---|
| Cabecera | Se **actualiza** la fila existente: `IMPBAS1 = 299.000000`, `TOTFAC = 361.790000`, `IMPIVA1 = 62.790000`. **No** se toca `CAN`, `EJEALB`, `NUMALB`, `SERFAC`, `EJEFAC`, `NUMFAC` ni `idcompra`: son de la fila persistida (`PurchaseNoteEntityMapper.updateEntity`) |
| Línea 1 (`NUMLIN = 1`) | Sobrevive: conserva su `IDRECNO` y su `IDLINEA`. Se reescriben sus valores (`CANPED = 3.000000`, `SUBTOT = 150.000000`) |
| Línea 2 (`NUMLIN = 2`) | **Nueva**: toma un identificador **nuevo** del bloque `IDLINEA` reservado por el contador |
| Línea que desaparece | Se **borra** su fila (`reconcileLines` borra las líneas cuyo `NUMLIN` ya no viene en el payload) |
| Contadores | En la actualización **no** se toca ningún contador: ni `IDCOMPRA` (el identificador interno de la compra ya existe) ni `NUMALBPRO`. El contador de dominio sólo se avanza **en el alta**, y sólo cuando el número entrante es **mayor** que el almacenado (familia de dominio, ADR-026) |

> La reconciliación empareja **por `NUMLIN`** (`lineNumber`), que es la clave que
> escribe el mapper. Si la reconciliación no deja exactamente las líneas
> esperadas, el gateway lanza un `IllegalStateException` (500): es una
> reconciliación incompleta, no un aviso.

---

## D · borrado del albarán

El borrado es un endpoint propio, **no** es una operación del `sync`.

```bash
# Albarán existente → 204, cuerpo vacío
curl -s -i -X DELETE "http://localhost:8086/api/purchase-notes/2026/42" \
  -H "Authorization: Bearer local-dev-token-change-me"

# Albarán inexistente → 404
curl -s -i -X DELETE "http://localhost:8086/api/purchase-notes/2026/999" \
  -H "Authorization: Bearer local-dev-token-change-me"
```

| Situación | Status | Cuerpo |
|---|---|---|
| Albarán existente y **no facturado** | **204** | *(vacío)* |
| Albarán inexistente | **404** | `{"error":"not_found","message":"Purchase note '2026/999' not found in the external ERP"}` |
| Albarán **ya facturado** | **409** | `{"error":"already_invoiced","message":"Purchase note '2026/42' is already invoiced in the external ERP"}` |
| Ejercicio con 3 dígitos (`/123/42`) | **400** | `{"error":"validation","message":"Invalid exercise '123': must have 2 or 4 digits"}` |
| Número `0` (`/2026/0`) | **400** | `{"error":"validation","message":"purchase note number must be greater than 0"}` |
| Sin `Authorization` | **401** | — |

Notas del contrato:

- El **ejercicio de la URL admite 2 o 4 dígitos**: `/2026/42` y `/26/42`
  apuntan al mismo albarán, porque el ERP lo guarda con 2 dígitos
  (`PurchaseNoteIdentificationMapper.toStoredExercise`, ADR-037).
- El orden de las guardas del borrado es **404 antes que 409**: una fila
  ausente no tiene número de factura, así que su estado de facturación es
  siempre "no facturado" y un 409 sería un diagnóstico equivocado.
- El borrado es **en cascada y ordenado**: primero las líneas (`albfaclp`),
  luego `flush`, y sólo después la cabecera (`albfaccp`), porque la tabla de
  líneas tiene FK a la de cabecera.
- El estado de facturación se **revalida dentro de la transacción de borrado**:
  un albarán facturado entre la validación y el borrado no se borra.

---

## X · casos de error

### X1 · fecha nula → **400**

```json
{
  "exercise": 2026,
  "number": 45,
  "issueDate": null,
  "providerCode": 3366,
  "paymentMethodCode": "XI",
  "taxableBase": 100.00,
  "vatAmount": 21.00,
  "totalAmount": 121.00,
  "lines": [
    {
      "lineNumber": 1,
      "productCode": "HP00156",
      "quantity": 2.000000,
      "unitPrice": 50.00,
      "subtotal": 100.00
    }
  ]
}
```

```
400 {"error":"validation","message":"issueDate: must not be null"}
```

> Lo rechaza la **Bean Validation** del DTO (`@NotNull`), antes de que el
> caso de uso se ejecute. El dominio tiene además una segunda guarda
> (`purchase note issueDate must not be null`, en
> `PurchaseNoteCommandMapper`), que por HTTP es inalcanzable pero que sí se
> usa en el camino de auditoría.

### X2 · ejercicio inválido → **400**

Cambiar `"exercise": 2026` por `"exercise": 123`:

```
400 {"error":"validation","message":"Invalid exercise '123': must have 2 or 4 digits"}
```

`Exercise.create` acepta `10..99` y `1000..9999`. Con `2026` y con `26` el
albarán es el mismo, pero la forma de 2 dígitos es la que se guarda.

### X3 · importe negativo → **400**

Cambiar `"taxableBase": 100.00` por `"taxableBase": -100.00`:

```
400 {"error":"validation","message":"monetary amount must not be negative"}
```

El albarán de compra **no tiene serie rectificativa**, así que un importe
negativo no es representable (ADR-054). Un importe con **más** de 2 decimales,
en cambio, se redondea y se acepta (§2.2).

### X4 · cantidad negativa → **400**

Cambiar `"quantity": 2.000000` por `"quantity": -2.000000`:

```
400 {"error":"validation","message":"quantity must not be negative"}
```

### X5 · proveedor inexistente → **422**

Cambiar `"providerCode": 3366` por `"providerCode": 9999`:

```
422 {"error":"provider_not_found","message":"Provider 9999 not found in the external ERP"}
```

### X6 · forma de pago inexistente → **422**

Cambiar `"paymentMethodCode": "XI"` por `"paymentMethodCode": "ZZ"`:

```
422 {"error":"payment_method_not_found","message":"Payment method ZZ not found in the external ERP"}
```

> `ZZ` **no** está en el seed: el catálogo `forpag` del seed no lo incluye.

### X7 · artículo inexistente → **422**

Cambiar `"productCode": "HP00156"` por `"productCode": "NOEXISTE"`:

```
422 {"error":"product_not_found","message":"Product NOEXISTE not found in the external ERP"}
```

El mensaje nombra **el primer** artículo que no existe: el caso de uso recorre
las líneas en orden y aborta en la primera falla.

### X8 · código de forma de pago de más de 2 caracteres → **422**

Cambiar `"paymentMethodCode": "XI"` por `"paymentMethodCode": "ABC"`:

```
422 {"error":"payment_method_not_found","message":"Payment method ABC not found in the external ERP"}
```

Con el seed tal cual, ése es el resultado: el cap de `FORPAG` se comprueba
**después** de las guardas de referencia (§3.1). Para ver el error de capacidad
hay que registrar primero una forma de pago de tres caracteres en `forpag`:

```
422 {"error":"validation","message":"El código de forma de pago del albarán de compra excede los 2 caracteres del ERP Externo (tiene 3). No se puede truncar la forma de pago."}
```

### X9 · base imponible descuadrada → **422**

Con el payload del caso A, cambiar `"taxableBase": 100.00` por
`"taxableBase": 99.00`:

```
422 {"error":"validation","message":"purchase note taxable base 99.00 does not match the sum of its lines 100.00"}
```

Es la **única** invariante de cuadre del módulo: `taxableBase` debe ser igual a
la suma de los `subtotal`. Ni `vatAmount` ni `totalAmount` se contrastan.

### X10 · albarán sin líneas → **422**

Cambiar `"lines": [ … ]` por `"lines": []`:

```
422 {"error":"validation","message":"a purchase note must have at least one line"}
```

> Una lista **vacía** pasa la Bean Validation (`@NotNull` sólo descarta el
> `null`) y la rechaza el **agregado**: por eso este caso es **422** y no 400.
> Un `"lines": null` sí sería **400** (`lines: must not be null`).

### X11 · albarán ya facturado → **409**

Reenviar el payload del caso **A** (`number` 42) sobre un albarán que ya tiene
factura (en el ERP, `NUMFAC > 0`):

```
409 {"error":"already_invoiced","message":"Purchase note '2026/42' is already invoiced in the external ERP"}
```

> El estado de facturación **no es dominio** del agregado (D-P15): lo lee la
> proyección de infraestructura `PurchaseNoteBillingStatus` y lo consulta el
> caso de uso (`isAlreadyInvoiced`). El gateway lo **revalida** dentro de la
> transacción de escritura, así que un albarán facturado entre la validación y
> el `save` también devuelve 409.
>
> **Cómo reproducirlo en el perfil `test`:** el bridge nunca factura, así que
> `NUMFAC` hay que fijarlo a mano en `albfaccp` (consola H2 en `/h2-console`)
> antes de reenviar el payload:
>
> ```sql
> UPDATE albfaccp SET NUMFAC = 987 WHERE CAN = 'B' AND EJEALB = 26 AND NUMALB = 42;
> ```

---

## 4. Qué se persiste realmente

### 4.1 `albfaccp` — cabecera del albarán

| Columna | Tipo | Valor escrito | Origen |
|---|---|---|---|
| `CAN` | `char(2)` | `"B"` | `PurchaseNoteDefaults.CHANNEL` — regla de la integración, no parámetro (D-P16 / ADR-049) |
| `EJEALB` | `numeric(2,0)` | `26` | `exercise % 100` (`PurchaseNoteIdentificationMapper.toStoredExercise`, ADR-037) |
| `NUMALB` | `numeric(7,0)` | `42` | El número del albarán |
| `CODPRO` | `numeric(7,0)` | `3366` | `providerCode` |
| `SERFAC` | `numeric(2,0)` | `1` | `PurchaseNoteDefaults.SERFAC_MAIN` — la serie principal; el dominio no tiene series |
| `EJEFAC` | `numeric(2,0)` | `0` | El bridge nunca factura: el albarán nace sin facturar |
| `NUMFAC` | `numeric(7,0)` | `0` | Ídem: `NUMFAC > 0` es lo que significa "facturado" (ADR-025) |
| `CODUSU` | `char(4)` | `"TML"` | `PurchaseNoteDefaults.USER_CODE` |
| `COMUNICA` | `char(1)` | `"0"` | `PurchaseNoteDefaults.COMMUNICATION_FLAG` |
| `SEMANA` | `numeric(2,0)` | `0` | Sin fuente en el dominio |
| `idcompra` | `numeric(18,0)` | `1`, `2`, … | **Contador técnico `IDCOMPRA`** (ADR-026) |
| `FECALB` | `datetime` | `01-03-2026` | `issueDate` |
| `FECPED` | `datetime` | `01-03-2026` | `issueDate` — **duplicado** de `FECALB`: la fecha de albarán y la de pedido son la misma |
| `FORPAG` | `char(2)` | `"XI"` | `paymentMethodCode` (con el cap de 2 caracteres) |
| `TOTFAC` | `numeric(19,6)` | `121.000000` | `totalAmount`, a escala de columna |
| `IMPBAS1` | `numeric(19,6)` | `100.000000` | `taxableBase`, a escala de columna |
| `IMPIVA1` | `numeric(19,6)` | `21.000000` | `vatAmount`, a escala de columna |

### 4.2 `albfaclp` — líneas del albarán

| Columna | Tipo | Valor escrito | Origen |
|---|---|---|---|
| `IDRECNO` | identity | autogenerado | Clave interna de la fila |
| `CAN` | `char(2)` | `"B"` | Igual que su cabecera (la FK exige que coincidan) |
| `EJEALB` | `numeric(2,0)` | `26` | Igual que su cabecera |
| `NUMALB` | `numeric(7,0)` | `42` | Igual que su cabecera |
| `NUMLIN` | `int` | `1`, `2`, `3` | `lineNumber` — la clave con la que se reconcilian las líneas |
| `IDLINEA` | `int` | bloque reservado | **Contador técnico `IDLINEA`**: un bloque entero por albarán (ADR-026) |
| `CODART` | `char(20)` | `"HP00156"` | `productCode` |
| `DESMOD` | `char(100)` | descripción **truncada a 100** | `description` (truncado silencioso, ADR-009) |
| `CANPED` | `numeric(19,6)` | `2.000000` | `quantity` — **duplicado** con `CANSER` |
| `CANSER` | `numeric(19,6)` | `2.000000` | `quantity` — la cantidad pedida y la servida son la misma |
| `CODALM` | `char(5)` | `""` | Sin almacén en el dominio |
| `PRE` | `numeric(19,6)` | `50.000000` | `unitPrice` — **duplicado** con `PRECOS` |
| `PRECOS` | `numeric(19,6)` | `50.000000` | `unitPrice` — el precio de compra y el de coste son el mismo |
| `SUBTOT` | `numeric(19,6)` | `100.000000` | `subtotal` |
| `TANDTO` | `numeric(6,2)` | `0.00` | Sin descuento en el dominio |
| `TIPIVAART` | `char(1)` | `""` | Sin tipo impositivo en el dominio (ADR-042: el tipo de IVA físico es del `articulo`, no de la línea) |

### 4.3 Los tres contadores (`newcontador`)

El módulo de compra consume **tres** contadores, de **las dos familias**
distintas (ADR-026). Son tipos separados, así que una mezcla no compila:

| `CAN` | `EJE` | `ELEMENTO` | Familia | Para qué | Cómo avanza |
|---|---|---|---|---|---|
| `ZZ` | `99` | `IDCOMPRA` | **Técnica** (identificador interno de Wingest) | `albfaccp.idcompra` | `+1` atómico (`nextValue`) |
| `B` | `26` | `NUMALBPRO` | **De dominio** (el número lo posee Datom) | Numeración de albaranes de compra | **Sólo** avanza cuando el número entrante es **mayor** que el almacenado (`ensureAndAdvance`); el bridge nunca genera un `+1` |
| `ZZ` | `99` | `IDLINEA` | **Técnica** | `albfaclp.idlinea` | Reserva un **bloque** entero de identificadores por albarán (`nextLineIds`) |

> `IDCOMPRA` **nunca** es una señal de facturación: es un identificador técnico
> de Wingest (ADR-026). La señal de facturación es `NUMFAC > 0` (ADR-025).
>
> El canal del contador de dominio es `"B"` y su ejercicio va en la forma de
> **2 dígitos** (`("B", 26, "NUMALBPRO")`), igual que `EJEALB`.

---

## 5. Verificación

| Check | Resultado esperado |
|---|---|
| Payload A (alta de un albarán de una línea) | **200** `{"exercise":2026,"number":42}` |
| Payload B (tres líneas, escala 6, descripción > 100) | **200** `{"exercise":2026,"number":43}` |
| Payload C (UPSERT del albarán 42) | **200** `{"exercise":2026,"number":42}` |
| `DELETE /api/purchase-notes/2026/42` | **204**, cuerpo vacío |
| `DELETE /api/purchase-notes/2026/999` | **404** `not_found` |
| Payload X1 (fecha nula) | **400** `validation` |
| Payload X2 (ejercicio `123`) | **400** `validation` |
| Payload X3 (importe negativo) | **400** `validation` |
| Payload X4 (cantidad negativa) | **400** `validation` |
| Payload X5 (proveedor `9999`) | **422** `provider_not_found` |
| Payload X6 (forma de pago `ZZ`) | **422** `payment_method_not_found` |
| Payload X7 (artículo `NOEXISTE`) | **422** `product_not_found` |
| Payload X8 (forma de pago `ABC`, sin registrarla) | **422** `payment_method_not_found` |
| Payload X8' (forma de pago `ABC`, registrada en `forpag`) | **422** `validation` (mensaje de longitud) |
| Payload X9 (base imponible `99.00` con líneas por `100.00`) | **422** `validation` |
| Payload X10 (`lines: []`) | **422** `validation` |
| Payload X11 (albarán con `NUMFAC > 0`) | **409** `already_invoiced` |

Los status de esta tabla son los que produce el código y los que fijan los
tests del módulo:

| Evidencia | Qué fija |
|---|---|
| `PurchaseNoteSyncControllerTest` | 200 con `{exercise, number}`; 400 (JSON malformado, campo ausente, ejercicio inválido, número `≤ 0`, código malformado); 409 `already_invoiced`; 422 `provider_not_found` / `payment_method_not_found` / `product_not_found` / `validation`; 503 `technical_error`; 401 sin token |
| `PurchaseNoteDeleteControllerTest` | 204; 404 `not_found`; 409 `already_invoiced`; 400 con ejercicio de 3 dígitos y con número `0`; 422 `validation`; 503 `technical_error`; 401 sin token |
| `PurchaseNoteTest`, `PurchaseNoteCommandMapperTest` | Las invariantes del agregado (al menos una línea, cuadre de la base, escalas y no negatividad) |
| `WingestPurchaseNoteGatewayTest`, `PurchaseNoteEntityMapperTest` | El cap de `FORPAG`, la cascada de borrado y la reconciliación de líneas |
| `PurchaseNoteLifecycleIT` | El ciclo completo contra **SQL Server real** (Testcontainers): alta, actualización, borrado, auditoría y contadores |

### 5.1 Casos base verificados en vivo (2026-11-13)

La ejecución completa de `scripts/seed-and-test-purchase-audit.sh` contra la aplicación en
marcha (Docker local, `http://localhost:8085`, perfil `test`) **sembró** los tres albaranes del
catálogo por `POST /api/purchase-notes/sync` y los tres respondieron **200**:

| Caso | Payload | Observado en vivo |
|---|---|---|
| **A** — alta del albarán de una línea (`42`) | `note-42.json` | **200** `{"exercise":2026,"number":42}` |
| **B** — alta multi-línea, escala 6 y truncado de `DESMOD` (`43`) | `note-43.json` | **200** `{"exercise":2026,"number":43}` |
| — | `note-44.json` (propio de la auditoría) | **200** `{"exercise":2026,"number":44}` |
| **C** — actualización (UPSERT) de un albarán ya presente | reenvío del mismo `number` por `/sync` | **200** `{"exercise":2026,"number":42}` — el mismo `POST /sync` recorre la vía de actualización cuando el albarán ya está en la base de datos (nota inferior) |

> **Qué cubre exactamente la siembra.** `POST /api/purchase-notes/sync` es un **UPSERT por clave
> natural** `(CAN, EJEALB, NUMALB)` (ADR-012): sembrar un albarán que ya existe en la base de
> datos **no** inserta una segunda cabecera, la **actualiza** y responde el mismo **200** con
> `{exercise, number}`. Ése es el mismo camino de escritura que el caso **C**, y es el que
> recorren los tres `POST /sync` del script cuando el albarán ya está sembrado.
>
> Lo que el script **no** envía es la variante concreta del caso **C** (el `42` con **dos**
> líneas y la línea 2 nueva): ese payload sigue respaldado por `PurchaseNoteSyncControllerTest` y
> por `PurchaseNoteLifecycleIT`, que cubren la reconciliación de líneas y la supervivencia del
> `IDLINEA`.

### 5.2 Lo que no se ejecutó en vivo

Los **casos de error** X1..X11 y el **borrado** (caso **D**) **no** se lanzaron a mano uno a uno
contra la aplicación en marcha en esa ejecución: el script de auditoría sólo siembra y audita, no
provoca errores. Su respaldo es la **suite de tests de contrato** del módulo
(`PurchaseNoteSyncControllerTest`, `PurchaseNoteDeleteControllerTest`), más los tests del dominio
y de la aplicación.

---

> **Nota de alcance.** Este catálogo nació **derivado del código** y de los **datos reales del
> seed** —los códigos de proveedor, forma de pago y artículo proceden todos de
> `app/src/main/resources/data.sql` y ningún código inventado aparece en los payloads válidos—,
> pero desde el **2026-11-13** los **casos base** están **verificados en vivo** contra la
> aplicación en marcha (Docker local, `http://localhost:8085`, perfil `test`), tal y como se
> recoge en §5.1. Los casos negativos y el borrado siguen respaldados por la suite de tests de
> contrato (§5.2).
