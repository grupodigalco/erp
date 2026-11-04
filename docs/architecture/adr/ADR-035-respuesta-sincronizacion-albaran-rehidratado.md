# ADR-035: La respuesta de la sincronización de albaranes de venta es el albarán rehidratado

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-04 |
| **Alcance** | `sales/` — contrato HTTP de `POST /api/sales-notes/sync`: el cuerpo de la respuesta pasa de ser un record técnico (`SalesNoteSyncResult`) a ser el `SalesNoteDto` **rehidratado desde la base de datos**. Read path de producción en `WingestSalesNoteGateway` (`create`/`update` releen y devuelven el agregado), composición de cabecera y líneas en `SalesNoteEntityMapper.withLines(...)` y mapper inverso `SalesNoteDtoMapper.toDto(...)`. |
| **Modifica** | No modifica ADR-001 a ADR-034, ni el dominio (`sales/domain/`), ni el esquema relacional de Wingest, ni las columnas físicas de `albfacca` / `albfacli`. **Aplica** ADR-007 §3.7 (read path deliberadamente relajado) y §3.8 (reload tras UPSERT), ADR-012 §3.4 (el reload es obligatorio), ADR-024 (el código es inglés; los Wingest físicos conservan su nombre), ADR-026 (familias de contadores), ADR-028 (el nombre de la forma de pago viene de la descripción del catálogo), ADR-030 (la Partida Arancelaria no se persiste: Datom es su única fuente de verdad), ADR-034 §2.5 (el read path deja de ser infraestructura sin consumidor). |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.2 (bridge stateless, single-caller); [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-007](./ADR-007-two-path-vo-construction.md) §3.7 y §3.8; [ADR-012](./ADR-012-jpa-upsert-natural-pk.md); [ADR-024](./ADR-024-english-only-codebase-language-convention.md); [ADR-026](./ADR-026-dualidad-contadores-wingest.md); [ADR-028](./ADR-028-unificacion-mapeo-formas-pago-wingest.md); [ADR-030](./ADR-030-unificacion-codigo-intrastat-catalog-sales.md); [ADR-034](./ADR-034-persistencia-jerarquia-lineas-albaran-comentar.md); |
| **Tracking** | [`odd/tasks/sales-note-sync-response-dto.md`](../../../odd/tasks/sales-note-sync-response-dto.md) |

---

## 1. Contexto

### 1.1 El síntoma

`POST /api/sales-notes/sync` es el único endpoint de sincronización del bridge que **no** devuelve
el documento de negocio. Los módulos hermanos `customer`, `provider` y `catalog` responden con su
propio DTO —el mismo record que viaja en la request— rehidratado desde la base de datos:

```
save → findById → toDomain(reloaded) → toDto → 200 con el DTO
```

`customer` y `provider` lo hacen en `WingestCustomerGateway.java:69-75` y
`WingestProviderGateway.java:65-71`; `catalog`, en `WingestCatalogGateway.java:41-51`. El patrón
está documentado en ADR-007 §3.8 y ADR-012 §3.4 lo hace obligatorio.

`sales` respondía con `SalesNoteSyncResult(exercise, series, number, timestamp, action)`: una
confirmación técnica que no le dice a Datom **qué se asentó** en el ERP externo.

### 1.2 Por qué importa

Datom es la única fuente de verdad de los datos (ADR-001 §2.2). El bridge no recibe datos para
mutar Datom: los materializa en el ERP externo. Si la respuesta no lleva el estado persistido,
Datom no puede confrontar lo que envió contra lo que quedó escrito —y esa confrontación es
justamente el propósito de ADR-007 §3.7.

### 1.3 El read path ya existía, pero no tenía consumidor

ADR-034 §2.5 entregaba la rehidratación de la jerarquía de líneas como **infraestructura
preparada**: el `Strategy`, el selector y
`SalesNoteLineEntityMapper.toDomain(List<SalesNoteLineEntity>, ...)` existían y sólo los usaban
los tests. `SalesNoteEntityMapper.toDomain(...)` rehidrataba la cabecera con `List.of()` líneas y
delegaba la composición en el gateway — que no la hacía.

### 1.4 La posición del bridge frente al ERP

El bridge es agnóstico de la tecnología del ERP externo: hoy es Wingest, mañana puede ser otro
sistema (ADR-004, ADR-018). El contrato HTTP y el DTO **no** pueden filtrar conceptos técnicos o
propiedad del ERP (`IDVENTA`, `IDLINEA`, `NUMFAC`, nombres de tabla o de columna).

---

## 2. Decisión

### 2.1 D1 — La respuesta es el `SalesNoteDto` rehidratado

`POST /api/sales-notes/sync` responde **200** con el mismo record `SalesNoteDto` de la request,
pero **rehidratado desde las filas persistidas**: es el albarán tal y como quedó asentado, no la
request devuelta tal cual.

El contrato HTTP queda **agnóstico**: ni una columna, ni un identificador técnico, ni un nombre de
tabla del ERP externo aparece en el body.

### 2.2 D2 — El patrón es el de los módulos hermanos, no uno nuevo

```
write → flush → reload (cabecera + líneas) → toDomain → toDto → 200
```

El `reload` ocurre **dentro del gateway**, no en el caso de uso: es exactamente lo que hacen
`customer`, `provider` y `catalog`. Por eso `ErpSalesNoteGateway.create` y `update` pasan a
devolver el `SalesNote` rehidratado, y el caso de uso devuelve el DTO.

### 2.3 D3 — La recarga usa la misma clave natural que la escritura

La clave natural de la fila en `albfacca` es `(CAN, EJEALB, NUMALB)`; la serie (`SERFAC`) es un
**atributo** de la fila, no parte de su identidad (`SalesNoteEntityIdentification` no está en el
`@EmbeddedId`). El write path localiza la fila sin la serie, así que la recarga **también**: usar
un finder con serie recargaría una fila distinta de la escrita.

> `findNoteStatus` queda **alineado** con esta decisión: la proyección del estado de facturación
> filtra por `(CAN, EJEALB, NUMALB)` y **no** por `SERFAC`. En Wingest la numeración de albaranes
> es correlativa y única dentro del canal y el ejercicio, de modo que esa terna identifica la fila
> de forma unívoca; la serie de factura (`SERFAC`) sólo va ligada a `NUMFAC` cuando el albarán se
> factura, y nunca forma parte de su clave. El filtro por `SERFAC` era redundante y podía
> describir una fila que no existe. Por eso `findNoteStatus(exercise, number)` ya **no** recibe la
> serie: el puerto hace exactamente lo que la clave permite.

### 2.4 D4 — La cabecera es el único contexto de las líneas

`albfacli` no guarda moneda, ni tipo de cambio, ni porcentaje de IVA: sólo la categoría
(`TIPIVAART`). Las líneas se rehidratan **con el contexto de la cabecera rehidratada** —divisa,
tipo de cambio y configuración fiscal— o volverían con `VatRate.zero()`.

### 2.5 D5 — La composición usa el constructor *bypass* del agregado

El snapshot rehidratado es **deliberadamente relajado** (ADR-007 §3.7): una cabecera de pack
histórica puede rehidratar como `PACK_HEADER` con su propio importe, combinación que el camino
validado prohíbe. Por eso la composición (`SalesNoteEntityMapper.withLines(...)`) usa el
constructor público *bypass* del agregado y **no** la factoría `create(...)`, que es el camino de
la request.

### 2.6 D6 — Un único record DTO para request y response

Se conserva el patrón de los módulos hermanos: el mismo record en los dos sentidos. Las
anotaciones de Bean Validation (`@NotNull`, `@NotBlank`) describen el **request**: no se ejecutan
sobre la response, así que el body puede llevar `null` donde el request exigía valor.

### 2.7 D7 — El read path es un snapshot, no una fuente de verdad

Ninguna fila corrupta, heredada, vacía o malformada puede provocar una excepción: todo degrada
a `STANDALONE`. El body es una **rehidratación relajada**, y eso se documenta de forma explícita:
el cuerpo **no es idéntico** a la request.

---

## 3. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| **Envelope `{sync: {action, timestamp}, data: SalesNoteDto}`** | Mezcla dos contratos en un body y rompe el patrón de los hermanos. La acción (`CREATED`/`UPDATED`) es información técnica que el patrón canónico no expone: `customer` y `provider` tampoco la devuelven. |
| **Devolver el `SalesNoteDto` con la request devuelta tal cual (sin recargar)** | No cumple el objetivo: Datom seguiría sin ver el estado persistido. Es el eco de la request, que el bridge ya recibió. |
| **Devolver un record técnico con el `idVenta` de Wingest** | Viola el agnosticismo del bridge (ADR-004, ADR-018): el contrato HTTP no puede filtrar identificadores técnicos del ERP externo. `IDVENTA` es un identificador interno de Wingest (ADR-026), no un dato de negocio de Datom. |
| **Exponer el estado de facturación (`NUMFAC`) en el body** | Mismo problema de agnosticismo, y además `NUMFAC` es estado del ERP externo, no del albarán de Datom (ADR-025). |
| **Un record DTO distinto para la respuesta** | Duplicaría los 23 sub-records del contrato y rompería el patrón de los módulos hermanos, que reusan el record de la request. |
| **Un endpoint `GET` aparte para releer el albarán** | Añade superficie HTTP que ningún módulo hermano tiene, y aleja al consumidor de la verificación "en el mismo acto" que da la respuesta del POST. |
| **Rehidratar y validar el agregado con `SalesNote.create(...)`** | El snapshot relajado puede violar invariantes del camino validado (cabecera de pack con importe propio): validarlo haría fallar filas legítimas (ADR-034 §3). |

---

## 4. Consecuencias

### Positivas

- **`sales` deja de ser la excepción**: los cuatro módulos de sincronización comparten el mismo
  patrón y el mismo contrato.
- **Datom puede confrontar campo a campo** lo enviado contra lo asentado: líneas, jerarquía,
  precios, bases imponibles y totales.
- **El read path de ADR-034 deja de ser infraestructura muerta**: pasa a tener un consumidor en
  producción, y su segundo consumidor (facturación/impresión) reutiliza la misma base.
- **El contrato sigue siendo agnóstico**: el body es el mismo DTO de negocio, sin conceptos del
  ERP externo.

### Negativas

- **El body no es idéntico a la request.** El ERP externo no conserva algunos campos y vuelven
  como ausentes: `customer.tradeName`, `references.customerOrderReference`,
  `references.webOrderReference`, `shippingDetails.deliveryAddress`, `shippingDetails.packageCount`,
  `taxConfiguration.vatExemption` (siempre `NONE`), `lines[].intrastatCode`, `lines[].batches`,
  `lines[].warranty.type` (`NONE` o `STANDARD`) y el tipo de descuento de línea (`TANDTO` colapsa
  el importe fijo). La tabla completa vive en
  [`odd/tasks/sales-note-sync-response-dto.md`](../../../odd/tasks/sales-note-sync-response-dto.md).
  **Datom no debe asumir round-trip exacto.**
- **La respuesta ya no dice si el albarán se creó o se actualizó.** `SalesNoteSyncResult` se
  elimina. Quien necesite distinguirlo debe deducirlo del estado del albarán.
- **Dos consultas extra por sincronización** (cabecera + líneas) más el vaciado del contexto de
  persistencia. Es el precio del patrón canónico, aceptado en `customer` y `provider`.
- **El esquema OpenAPI describe campos obligatorios que la response puede dejar en `null`**
  (`customer.tradeName`, `shippingDetails.deliveryAddress`). La validación Bean no protege la
  response, pero el contrato publicado es más estricto que la respuesta real.

### Neutras

- `SalesNoteSyncResult` se elimina: no queda código muerto.
- La rehidratación sigue siendo un snapshot relajado: no es una segunda fuente de verdad y no
  invalida a Datom.

---

## 5. Trazabilidad

- **Feature document**: [`odd/tasks/sales-note-sync-response-dto.md`](../../../odd/tasks/sales-note-sync-response-dto.md).
- **Pruebas**: `SalesNoteDtoMapperTest` (mapper inverso y round-trip),
  `WingestSalesNoteGatewayIT` (read path contra SQL Server real),
  `WingestSalesNoteGatewaySliceTest` (degradación de una fila heredada),
  `SyncSalesNoteUseCaseTest` / `SyncSalesNoteUseCaseIT`, `SalesNoteSyncControllerTest`,
  `app/ErpBridgeApplicationSmokeTest` (el body rehidratado por el endpoint real).
- **Documentación de contrato**: `docs/design/sales/sales-note-postman-payloads.md` §1.3.
