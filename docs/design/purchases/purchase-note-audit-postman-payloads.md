# Catálogo de payloads de prueba — auditoría de consistencia del albarán de compra (RF-8d)

| Campo | Valor |
|---|---|
| **Módulo** | `purchase` — sin subdominio: el paquete es `com.digalco.erp.purchase` |
| **Endpoints** | `POST /api/purchase-notes/audit` · `POST /api/purchase-notes/audit/batch` |
| **Requisito** | RF-8d (auditoría de consistencia del albarán de compra) |
| **Decisión** | [ADR-045](../../../docs/architecture/adr/ADR-045-auditoria-consistencia-albaran-compra-wingest.md) · [ADR-046](../../../docs/architecture/adr/ADR-046-auditoria-por-lotes-albaran-compra-wingest.md) · [ADR-062](../../../docs/architecture/adr/ADR-062-contrato-http-canonico-de-auditoria-compartido.md) (el contrato HTTP canónico, **compartido con `sales`**) |
| **Paquete** | `com.digalco.erp.purchase.infrastructure.http.controller` |
| **Estado** | Payloads **derivados del código real** de `purchase/` y de los **datos reales del seed** (`app/src/main/resources/data.sql`), y **verificados contra la suite de tests** del módulo: `PurchaseNoteAuditControllerTest` (contrato HTTP), `WingestPurchaseNoteAuditGatewayTest` (adaptador de sólo lectura) y `PurchaseNoteLifecycleIT` (el ciclo completo contra **SQL Server real**, Testcontainers). **Verificado en vivo** el **2026-11-13** contra la aplicación en marcha (Docker local, `http://localhost:8085`, perfil `dev`, **SQL Server real**): la ejecución completa de `scripts/seed-and-test-purchase-audit.sh` **sembró** los albaranes `42`, `43` y `44` —los tres con **200**— y pasó **las seis auditorías** de este documento con los conteos que se anotan en §5 y §7, ya con el **contrato unificado** de ADR-062 |
| **Idioma** | prosa en castellano; identificadores, literales y mensajes en inglés (ADR-024) |
| **Alcance** | El payload unitario (idéntico, con discrepancia de cabecera, con discrepancia de línea y con nota inexistente) y el payload por lotes (camino feliz y camino con discrepancias y albarán de más), con la **forma exacta de las respuestas** y la **tabla de status HTTP de error** (§0.4) |
| **Decisiones cerradas** | ADR-045 (el motor de auditoría compartido en `shared/application/audit/`) · ADR-046 (el lote por lotes, gemelo de compra) · ADR-062 (el contrato HTTP canónico, compartido con `sales`: los DTOs viven en `shared/application/audit/http/` y `unexpectedInErp` no expone columnas físicas) · ADR-007 (doble vía de construcción: la auditoría usa la vía **bypass**) · ADR-012 (UPSERT por clave natural) · ADR-025 (facturación) · ADR-026 (contadores) · ADR-037 (ejercicio a 2 dígitos) · ADR-050 / ADR-058 (contrato HTTP canónico) · ADR-054 (escala y redondeo del dinero) · ADR-061 (fechas `dd-MM-yyyy` en el borde REST) |
| **Script** | [`scripts/seed-and-test-purchase-audit.sh`](../../../scripts/seed-and-test-purchase-audit.sh) — siembra, audita y **deja los albaranes vivos en la base de datos** |

---

## 0. Para qué sirve este documento

El catálogo de sincronización ([`purchase-note-postman-payloads.md`](purchase-note-postman-payloads.md))
documenta **lo que el bridge escribe** en el ERP Externo. Este documento documenta **lo que el
bridge compara**: los mismos albaranes, enviados otra vez, pero como **lado esperado** de una
confrontación contra lo que el ERP tiene almacenado.

La auditoría es la capacidad que le devuelve a Datom la respuesta a la pregunta *"¿lo que yo creo
que he guardado es lo que hay guardado en el ERP?"*, sin escribir nada:

| | `POST /api/purchase-notes/sync` | `POST /api/purchase-notes/audit` |
|---|---|---|
| **Qué hace** | **Escribe** el albarán en el ERP Externo | **Sólo lee**: confronta el payload con la fila almacenada |
| **Efecto** | Avanza contadores (`IDCOMPRA`, `NUMALBPRO`, `IDLINEA`), crea o reconcilia las filas | Ninguno: no escribe, no avanza contadores, no reserva identificadores, no toca el estado de facturación |
| **Construcción del agregado** | **Validada** (`PurchaseNote.create`: al menos una línea y base imponible cuadrada) | **Bypass** (`PurchaseNoteCommandMapper.Construction.BYPASS`): las invariantes del agregado **no** se aplican |
| **Guardas de referencia** | Comprueba que el proveedor, la forma de pago y los artículos **existen** | **No consulta ningún catálogo**: auditar un proveedor inexistente no es un error, es una discrepancia |
| **Respuesta** | La identidad del albarán (`exercise`, `number`) | El **informe de discrepancias** |

### 0.1 Mapa de la documentación de `purchase`

| Artefacto | Foco | Cuándo consultarlo |
|---|---|---|
| [`purchase-note-domain-design.md`](purchase-note-domain-design.md) | Documento **integral** del módulo: aggregate root, entidad de línea, value objects, política de escalas, invariantes P1..P13 / A1 / V1..V7, persistencia real en Wingest y contrato HTTP | Lectura completa del módulo |
| [`purchase-note-aggregate-root-spec.md`](purchase-note-aggregate-root-spec.md) | **Especificación técnica normativa de la raíz**: identidad, estados, liquidación económica, invariantes de agregación, persistencia y algoritmo de construcción validada / bypass | Cuando el cambio afecta a la **cabecera**, a las **reglas entre cabecera y líneas** o a la **construcción del agregado** |
| [`purchase-note-postman-payloads.md`](purchase-note-postman-payloads.md) | **Catálogo de payloads de sincronización**: el alta, el UPSERT, el borrado, las guardas de referencia y qué se persiste en `albfaccp` / `albfaclp` | Pruebas manuales del endpoint de escritura y referencia de lo que se persiste |
| **`purchase-note-audit-postman-payloads.md`** (este fichero) | **Catálogo de payloads de auditoría**: unitario y por lotes, con sus respuestas y la tabla de status de error | Pruebas manuales de la auditoría y referencia del vocabulario de discrepancias |
| [`audit-purchase-notes-usecase-ports.svg`](audit-purchase-notes-usecase-ports.svg) | Puertos y adaptadores de la **auditoría** (unitaria y por lotes): controller, casos de uso, auditor, motor de comparación y el puerto de salida | Modificar la auditoría |
| [`sync-purchase-note-usecase-ports.svg`](sync-purchase-note-usecase-ports.svg) | Puertos y adaptadores del caso de uso de **sincronización** | Modificar el camino de escritura |
| [`delete-purchase-note-usecase-ports.svg`](delete-purchase-note-usecase-ports.svg) | Puertos y adaptadores del caso de uso de **borrado** | Modificar el borrado |
| [`purchase-note-overview.svg`](purchase-note-overview.svg) | Forma del agregado sin ruido | Orientación en 30 segundos |
| [`purchase-note-header.svg`](purchase-note-header.svg) | Detalle de cabecera y totales | Modificar un VO de cabecera |
| [`purchase-note-lines.svg`](purchase-note-lines.svg) | Detalle de `PurchaseNoteLine` | Modificar una línea |

### 0.2 El contrato de la auditoría, en cinco reglas

1. **El cuerpo unitario es el `PurchaseNoteRequest` completo**, exactamente el mismo contrato que
   `/sync`: sin el payload de Datom no hay contra qué comparar (el bridge es sin estado, ADR-001).
2. **El cuerpo por lotes es `{from, to, notes}`**: un rango de fechas **y** la lista de
   albaranes que Datom ha enviado. El rango es lo que permite encontrar los albaranes que el ERP
   tiene y Datom no envió. Es **exactamente el mismo cuerpo** que acepta el lote de `sales`.
3. **Todas las fechas del contrato viajan en `dd-MM-yyyy`**, las del albarán y las del rango por
   lotes: desde ADR-061 el borde REST tiene **una sola** convención de fecha
   (`shared/infrastructure/http/RestDateSerializationConfiguration`) y ningún DTO declara su
   propio formato. `from` / `to` son `LocalDate`, así que viajan como `01-03-2026`, no
   como `2026-03-01`. *Ojo:* esto es sólo el **borde REST**; dentro del informe, el valor de una
   columna de fecha comparada sigue siendo el **texto de la instantánea** (`yyyy-MM-dd`, el día al
   que pertenece la columna), porque es un valor comparado y no un campo del contrato.
4. **La respuesta del informe es siempre `200`**, tenga o no discrepancias: un informe con
   diferencias es un informe correcto. Un albarán que no está en el ERP **no** es un 404: es un
   informe con `NOTE_MISSING_IN_ERP`.
5. **La auditoría es de sólo lectura**: no borra nada, no avanza ningún contador, no reserva
   identificadores de línea y no modifica el estado de facturación de la nota. El lado esperado se
   construye con un identificador ficticio (`0`), porque esas columnas no se comparan.

> **Dónde vive la comparación.** Desde ADR-045 el motor es **compartido**: `sales` y `purchase`
> usan el mismo comparador puro, `shared/application/audit/AuditSnapshotComparator`, sobre
> instantáneas (`AuditSnapshot`) con **claves semánticas** de columna (`AuditColumnKey`). El
> nombre físico de la columna de Wingest es asunto del adaptador de cada módulo y nunca sale de
> él.
>
> **Y el lado esperado se construye con los escritores reales** (`WingestPurchaseNoteAuditGateway.expectedSnapshot`
> llama a `PurchaseNoteEntityMapper.toEntity` y `PurchaseNoteLineEntityMapper.toEntity`): las
> reglas de truncado, escala y redondeo del lado esperado son **las mismas** que las del camino de
> escritura. Por eso un albarán que el bridge acaba de escribir audita con **cero** discrepancias,
> y por eso una descripción de más de 100 caracteres **no** produce ninguna discrepancia: los dos
> lados la truncan igual.

### 0.3 El vocabulario de las discrepancias

El vocabulario es el del motor compartido (`AuditDiscrepancyCode`) y es **el mismo** que el de
ventas:

| Código | Ámbito | Severidad | Qué significa |
|---|---|---|---|
| `NOTE_MISSING_IN_ERP` | cabecera | `ERROR` | Datom envió el albarán y el ERP **no** lo tiene |
| `NOTE_UNEXPECTED_IN_ERP` | cabecera | `WARNING` | El ERP tiene el albarán y Datom **no** lo envió (puede ser de otro canal) |
| `LINE_MISSING_IN_ERP` | línea | `ERROR` | Datom envió la línea y el ERP no la tiene |
| `LINE_UNEXPECTED_IN_ERP` | línea | `WARNING` | El ERP tiene la línea y Datom no la envió |
| `HEADER_FIELD_MISMATCH` | cabecera | `ERROR` o `WARNING` | La columna comparada de la cabecera difiere |
| `LINE_FIELD_MISMATCH` | línea | `ERROR` o `WARNING` | La columna comparada de la línea difiere |

El `field` es la **clave semántica** de la columna comparada (`TOTAL_AMOUNT`, `lines[2].UNIT_PRICE`),
no el nombre del campo del JSON ni el nombre de la columna física del ERP: la auditoría compara
columnas, no agregados. La columna física de Wingest (`TOTFAC`, `PRE`…) se traduce en el
adaptador de cada módulo y no viaja en el contrato.

Dos matices que la tabla no puede expresar y que el código sí:

- **`ERROR` o `WARNING` en las discrepancias de columna.** El comparador compartido marca la
  severidad según el tipo de la columna (`AuditColumnKind`): una columna **truncable** —de las
  que la escritura recorta— produce `WARNING`, porque una diferencia ahí puede ser el recorte y no
  un fallo del documento. En el albarán de compra la **única** columna truncable comparada es
  `LINE_DESCRIPTION` (`DESMOD`, 100 caracteres); el resto produce `ERROR`.
- **`LINE_UNEXPECTED_IN_ERP` es `WARNING`, no `ERROR`**: igual que el albarán inesperado, una línea
  de más puede ser de otro canal o de otra factura y no es un error del bridge.

### 0.4 Los status HTTP de la auditoría

El mapeo vive en el `@RestControllerAdvice` global
`shared/infrastructure/http/GlobalExceptionHandler` (ADR-058) y no en el controller. El cuerpo de
error es siempre el `ErrorResponse` canónico: `{"error": ..., "message": ...}`
(ADR-050), salvo el `401`, que lo emite el filtro de seguridad sin cuerpo.

| Situación | Status | `error` | De dónde sale |
|---|---|---|---|
| Cuerpo ausente, JSON malformado o una fecha que no parsea en `dd-MM-yyyy` | `400` | `validation` | `HttpMessageNotReadableException` |
| Campo obligatorio ausente o con tipo inválido (Bean Validation) | `400` | `validation` | `MethodArgumentNotValidException` |
| Ejercicio inválido (no tiene 2 ni 4 dígitos) | `400` | `validation` | `InvalidExerciseException` (hereda de `MalformedPayloadException`) |
| Número de albarán `≤ 0` | `400` | `validation` | `InvalidPurchaseNoteValueException` |
| Código de proveedor `≤ 0` | `400` | `validation` | `InvalidCodeException` |
| Código de forma de pago en blanco | `400` | `validation` | `InvalidPurchaseNoteValueException` |
| Importe o cantidad negativo | `400` | `validation` | `InvalidPurchaseNoteValueException` |
| Rango por lotes invertido (`from` posterior a `to`) | `400` | `validation` | `InvalidAuditBatchRangeException` (lanza `AuditPurchaseNoteBatchUseCase` **antes** de tocar el ERP) |
| Sin cabecera `Authorization: Bearer` o con un token inválido | `401` | — (sin cuerpo) | filtro de seguridad (`/api/purchase-notes/**` exige autenticación) |
| Fallo SQL contra el ERP: timeout, conexión, error de integridad | `503` | `technical_error` | `TechnicalFailureException` → `WingestSqlExceptionTranslator` |
| Un `DomainException` cualquiera | `422` | `validation` | `DomainException` → `GlobalExceptionHandler`. **En la práctica no se dispara desde estos endpoints**: la auditoría construye el agregado por la vía **bypass**, así que `InvalidPurchaseNoteException` (que es `DomainException`) no llega a evaluarse |

> **La diferencia que más confunde:** un documento *incoherente* (una base imponible que no cuadra
> con sus líneas) **no es un error** en la auditoría de compra: la vía bypass no la comprueba, y el
> documento llega al comparador, donde la base es simplemente una columna que discrepa
> (`TAX_BASE_1`). Un **200** con `HEADER_FIELD_MISMATCH` es la respuesta correcta, no un bug. En el
> `/sync` el mismo documento es un **422**.
>
> Y al revés: la auditoría **no** produce `provider_not_found`, `payment_method_not_found` ni
> `product_not_found`. No consulta ningún catálogo: auditar un albarán con un proveedor que no
> existe es un **200** con la discrepancia `PROVIDER_CODE`.

### 0.5 Un único contrato HTTP, compartido con `sales`

Desde **ADR-062** el contrato HTTP de la auditoría es **uno**, y lo es **por construcción**:
los cuatro DTOs que lo definen viven en `shared/application/audit/http/` y los dos módulos los
producen en su propia capa de aplicación. No hay dos contratos parecidos: hay **un** contrato.

| Elemento | Forma | Vive en |
|---|---|---|
| Petición por lotes | `{from, to, notes}` | `AuditPurchaseNoteBatchRequest` / `SalesNoteAuditBatchRequestDto` (sólo cambia el DTO de albarán de `notes`) |
| Informe unitario | `{documentKey, discrepancies}` | `AuditResultDto` |
| Discrepancia | `{documentKey, scope, lineNumber, code, field, expectedValue, actualValue, severity}` | `AuditDiscrepancyDto` |
| Informe por lotes | `{from, to, results, unexpectedInErp}` | `AuditBatchResultDto` |
| Hallazgo de `unexpectedInErp` | `{type, documentKey, severity}` | `AuditUnexpectedNoteDto` |

Lo que **queda** de diferente entre los dos módulos no es el contrato, sino **qué columnas
compara cada uno**: `sales` compara 56 columnas de cabecera y 17 de línea, `purchase` compara 6
de cabecera y 8 de línea. Esa diferencia es del **ERP y del módulo**, no del cable: se decide en
los adaptadores (`PurchaseNoteAuditSnapshotMapper` /
`SalesNoteAuditSnapshotMapper`) y sale de ellos como una clave semántica (`TOTAL_AMOUNT`,
`lines[2].UNIT_PRICE`).

> **Lo que este cambio rompe con Datom.** El contrato de **compra** cambia en seis puntos: el
> rango de la petición y el de la respuesta (`startDate`/`endDate` → `from`/`to`), la lista de
> informes (`reports` → `results`), el nombre del código de la discrepancia (`type` → `code`), la
> aparición de `documentKey` dentro de cada discrepancia y la forma de `unexpectedInErp` (que
> pierde las seis columnas físicas de Wingest y gana `severity`). El contrato de **ventas** no
> cambia: ni un byte. Los **status HTTP** tampoco cambian en ninguno de los dos módulos.

---

## 1. Cómo ejecutar las pruebas

### 1.1 Arranque

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl app spring-boot:run -Dspring-boot.run.profiles=test
```

El perfil **`test`** hay que activarlo **explícitamente**: `application.yml` no declara ningún
perfil activo por defecto. Ese perfil es el que aporta el **H2 en memoria** con el seed de
`data.sql`, el puerto **8086** y el token `local-dev-token-change-me`, así que el proveedor `3366`,
la forma de pago `XI` y los artículos del catálogo existen de verdad.

| Cabecera | Valor |
|---|---|
| `Content-Type` | `application/json` |
| `Authorization` | `Bearer <erp.security.token>` — en el perfil `test`, `local-dev-token-change-me` |

### 1.2 El script (la vía recomendada)

```bash
scripts/seed-and-test-purchase-audit.sh
```

El script **siembra** los tres albaranes del catálogo (tres `POST /api/purchase-notes/sync`),
lanza **las seis auditorías** de este documento (unitaria idéntica, unitaria con cabecera
discrepante, unitaria con línea discrepante, unitaria con nota inexistente, lote camino feliz y
lote con discrepancias) y **no borra nada**: al terminar, los albaranes `42`, `43` y `44` siguen
en la base de datos de la aplicación en marcha, listos para seguir probando desde Postman.

| Variable | Por defecto | Para qué |
|---|---|---|
| `BASE_URL` | sondea `http://localhost:8086` (el puerto del perfil `test`), luego `http://localhost:8085` y `http://localhost:8080`; si no encuentra ninguno, se queda con el `8086` | URL base del bridge. Con el perfil `test` el sondeo ya encuentra la aplicación, pero se puede fijar igualmente: `BASE_URL=http://localhost:8086` |
| `ERP_TOKEN` | `local-dev-token-change-me` | Token Bearer de la API |

```bash
BASE_URL=http://localhost:8086 ERP_TOKEN=mi-token scripts/seed-and-test-purchase-audit.sh
```

> **Los datos viven en la memoria de la aplicación.** Con el perfil `test` la base de datos es un
> H2 en memoria: los albaranes sembrados desaparecen cuando la aplicación se para. Para datos
> persistentes hay que apuntar el perfil a SQL Server.

### 1.3 A mano (curl o Postman)

```bash
curl -s -X POST "http://localhost:8086/api/purchase-notes/audit" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer local-dev-token-change-me" \
  --data-binary @scripts/purchase-audit/payloads/note-42.json
```

Los tres payloads base de este documento están también, en JSON, en
[`scripts/purchase-audit/payloads/`](../../../scripts/purchase-audit/payloads/) (`note-42.json`,
`note-43.json`, `note-44.json`), y los **mutados** (`audit-42-header.json`, `audit-43-line.json`,
`audit-missing.json`, `batch-happy.json`, `batch-mutated.json`) los genera
[`scripts/purchase-audit/build-payloads.py`](../../../scripts/purchase-audit/build-payloads.py) a
partir de los base, en un directorio temporal.

> El constructor reescribe los números con el formato de `json.dumps` (`100.00` → `100.0`): el
> valor es el mismo y el contrato no distingue entre `100.00` y `100.0`.

---

## 2. Los albaranes base

Los tres albaranes que se siembran salen **verbatim** del catálogo de sincronización, de modo que
la auditoría compara documentos que ya se han verificado contra el endpoint de escritura.

| Albarán | Caso del catálogo | Líneas | Qué aporta a la auditoría |
|---|---|---|---|
| `42` | **A** | 1 (`HP00156`) | Cabecera simple — el caso de la **cabecera discrepante** |
| `43` | **B** | 3 (`HP00124`, `RATUSB`, `TECUSB`) | Varias líneas y una **descripción de más de 100 caracteres** — el caso de la **línea discrepante** |
| `44` | *(propio de la auditoría)* | 2 (`VAL00011`, `DELL01665`) | El caso del **albarán que el ERP tiene y Datom no envía** |

Los tres se emiten entre el `01-03-2026` y el `12-03-2026`, así que el rango `01-03-2026 ..
31-03-2026` los cubre a todos.

---

## 3. Auditoría unitaria — `POST /api/purchase-notes/audit`

### 3.1 Caso idéntico — el albarán concuerda con el ERP

El payload es **exactamente** el que se sembró (`note-42.json`).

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

**Respuesta (`200`):**

```json
{
  "documentKey": "26/000042",
  "discrepancies": []
}
```

`discrepancies` vacía significa que **cada columna comparable del albarán que Datom envía coincide
con la fila almacenada**: cabecera (`PROVIDER_CODE`, `PAYMENT_METHOD`, `ISSUE_DATE`, `TAX_BASE_1`,
`TAX_AMOUNT_1`, `TOTAL_AMOUNT`) y línea (`LINE_NUMBER`, `ARTICLE_CODE`, `LINE_DESCRIPTION`,
`ORDERED_QUANTITY`, `SHIPPED_QUANTITY`, `UNIT_PRICE`, `UNIT_COST`, `LINE_SUBTOTAL`).

El motor compartido compara **6 columnas de cabecera y 8 de línea** por documento. Los valores que
viajan en `expectedValue` / `actualValue` son **texto**, con la escala de la columna del ERP:

| Tipo de columna | Escala | Ejemplo |
|---|---|---|
| Importes (`numeric(19,6)`) | 6 decimales | `"121.000000"` |
| Cantidades (`CANPED` / `CANSER`) | 6 decimales | `"2.000000"` |
| Fechas (texto de la instantánea) | día ISO | `"2026-03-01"` |
| Códigos numéricos (`CODPRO`) | sin decimales | `"3366"` |
| Códigos de texto (`FORPAG`, `CODART`) | sin comillas de relleno | `"XI"`, `"HP00156"` |

> La escala es la **de la columna**, no la del dominio: el dinero del dominio vive con dos
> decimales (ADR-054) y la cantidad de compra con seis, pero el informe compara lo que hay en la
> columna, que es `numeric(19,6)`. Por eso `TOTAL_AMOUNT` sale como `"121.000000"`.
>
> La `documentKey` es el **ejercicio con dos dígitos y el número con seis**, tal y como los guarda
> el ERP: `26/000042` (`PurchaseNoteDocumentKeyMapper`).

### 3.2 Caso con discrepancia — la cabecera dice otra cosa

La mutación es **de cabecera**: el albarán declara un **total de 130,00** en lugar de 121,00.

```json
{
  "exercise": 2026,
  "number": 42,
  "issueDate": "01-03-2026",
  "providerCode": 3366,
  "paymentMethodCode": "XI",
  "taxableBase": 100.00,
  "vatAmount": 21.00,
  "totalAmount": 130.00,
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

**Respuesta (`200`):**

```json
{
  "documentKey": "26/000042",
  "discrepancies": [
    {
      "documentKey": "26/000042",
      "scope": "HEADER",
      "lineNumber": null,
      "code": "HEADER_FIELD_MISMATCH",
      "field": "TOTAL_AMOUNT",
      "expectedValue": "130.000000",
      "actualValue": "121.000000",
      "severity": "ERROR"
    }
  ]
}
```

| Columna | Esperado (Datom) | Real (ERP) | Por qué difiere |
|---|---|---|---|
| `TOTAL_AMOUNT` | `130.000000` | `121.000000` | El **total de la cabecera** declarado no es el que hay guardado |

> **Una sola discrepancia.** A diferencia de ventas, aquí la mutación **no** arrastra el IVA: el
> albarán de compra **no** tiene invariante que ligue el total con la base (`totalAmount` es un
> dato, no un cálculo), así que cambiar sólo el total deja un documento perfectamente coherente
> para el dominio. Y como la auditoría construye el agregado por la vía **bypass**, ni siquiera le
> exigiría cuadrar.
>
> **La discrepancia lleva su propia `documentKey`.** Es el contrato canónico compartido
> (ADR-062): cada discrepancia se lee sola, sin necesidad de volver al informe que la contiene.

### 3.3 Caso con discrepancia — la línea 2 dice otra cosa

La mutación es **de línea**: la línea 2 (el ratón) pasa de 3 unidades a 4 y de 25,50 a 30,00. La
base imponible y el total se recalculan para que el documento siga siendo coherente.

```json
{
  "exercise": 2026,
  "number": 43,
  "issueDate": "05-03-2026",
  "providerCode": 3366,
  "paymentMethodCode": "XI",
  "taxableBase": 2042.50,
  "vatAmount": 428.93,
  "totalAmount": 2471.43,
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
      "quantity": 4.000000,
      "unitPrice": 30.00,
      "subtotal": 120.00,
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

**Respuesta (`200`):**

```json
{
  "documentKey": "26/000043",
  "discrepancies": [
    {
      "documentKey": "26/000043",
      "scope": "HEADER",
      "lineNumber": null,
      "code": "HEADER_FIELD_MISMATCH",
      "field": "TAX_BASE_1",
      "expectedValue": "2042.500000",
      "actualValue": "1999.000000",
      "severity": "ERROR"
    },
    {
      "documentKey": "26/000043",
      "scope": "HEADER",
      "lineNumber": null,
      "code": "HEADER_FIELD_MISMATCH",
      "field": "TAX_AMOUNT_1",
      "expectedValue": "428.930000",
      "actualValue": "419.790000",
      "severity": "ERROR"
    },
    {
      "documentKey": "26/000043",
      "scope": "HEADER",
      "lineNumber": null,
      "code": "HEADER_FIELD_MISMATCH",
      "field": "TOTAL_AMOUNT",
      "expectedValue": "2471.430000",
      "actualValue": "2418.790000",
      "severity": "ERROR"
    },
    {
      "documentKey": "26/000043",
      "scope": "LINE",
      "lineNumber": 2,
      "code": "LINE_FIELD_MISMATCH",
      "field": "lines[2].ORDERED_QUANTITY",
      "expectedValue": "4.000000",
      "actualValue": "3.000000",
      "severity": "ERROR"
    },
    {
      "documentKey": "26/000043",
      "scope": "LINE",
      "lineNumber": 2,
      "code": "LINE_FIELD_MISMATCH",
      "field": "lines[2].SHIPPED_QUANTITY",
      "expectedValue": "4.000000",
      "actualValue": "3.000000",
      "severity": "ERROR"
    },
    {
      "documentKey": "26/000043",
      "scope": "LINE",
      "lineNumber": 2,
      "code": "LINE_FIELD_MISMATCH",
      "field": "lines[2].UNIT_PRICE",
      "expectedValue": "30.000000",
      "actualValue": "25.500000",
      "severity": "ERROR"
    },
    {
      "documentKey": "26/000043",
      "scope": "LINE",
      "lineNumber": 2,
      "code": "LINE_FIELD_MISMATCH",
      "field": "lines[2].UNIT_COST",
      "expectedValue": "30.000000",
      "actualValue": "25.500000",
      "severity": "ERROR"
    },
    {
      "documentKey": "26/000043",
      "scope": "LINE",
      "lineNumber": 2,
      "code": "LINE_FIELD_MISMATCH",
      "field": "lines[2].LINE_SUBTOTAL",
      "expectedValue": "120.000000",
      "actualValue": "76.500000",
      "severity": "ERROR"
    }
  ]
}
```

Qué está marcando cada discrepancia:

| Ámbito | Columna | Esperado | Real | Por qué |
|---|---|---|---|---|
| cabecera | `TAX_BASE_1` | `2042.500000` | `1999.000000` | La base arrastra el cambio de la línea |
| cabecera | `TAX_AMOUNT_1` | `428.930000` | `419.790000` | El IVA arrastra el cambio de la base |
| cabecera | `TOTAL_AMOUNT` | `2471.430000` | `2418.790000` | El total arrastra el cambio de la base |
| línea 2 | `lines[2].ORDERED_QUANTITY` | `4.000000` | `3.000000` | **Cantidad pedida** distinta (`CANPED`) |
| línea 2 | `lines[2].SHIPPED_QUANTITY` | `4.000000` | `3.000000` | **Cantidad servida** distinta (`CANSER`) |
| línea 2 | `lines[2].UNIT_PRICE` | `30.000000` | `25.500000` | **Precio** distinto (`PRE`) |
| línea 2 | `lines[2].UNIT_COST` | `30.000000` | `25.500000` | **Coste** distinto (`PRECOS`) |
| línea 2 | `lines[2].LINE_SUBTOTAL` | `120.000000` | `76.500000` | Importe de la línea distinto (`SUBTOT`) |

> **Por qué una línea produce cinco discrepancias y no una.** El albarán de compra **duplica**
> varias columnas (`CANPED`/`CANSER`, `PRE`/`PRECOS`) y la auditoría compara **las dos** por
> separado, porque son columnas distintas del ERP y pueden divergir aunque el bridge las escriba
> iguales. Es una decisión deliberada: la auditoría compara **columnas**, no la intención del
> documento.
>
> **Por qué la línea 1 no produce ninguna.** Su descripción tiene **más de 100 caracteres**: el
> lado esperado la trunca a 100 (el mismo truncado que hace el camino de escritura) y el lado real
> lee los 100 que están en `DESMOD`. Los dos lados coinciden, así que no hay discrepancia. La
> columna es además **truncable**, de modo que si algún día divergiera su severidad sería
> `WARNING`, no `ERROR`.

### 3.4 Caso adicional — el albarán no está en el ERP

Auditar un albarán **que nunca se ha sincronizado** no es un error: es un informe con
`NOTE_MISSING_IN_ERP`. Para reproducirlo, se toma un payload sembrado y se cambia su `number` por
uno que no existe (aquí, `44` → `9999`):

```bash
# el mismo payload de note-44.json con "number": 9999
curl -s -X POST "http://localhost:8086/api/purchase-notes/audit" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer local-dev-token-change-me" \
  --data-binary @audit-missing.json
```

**Respuesta (`200`):**

```json
{
  "documentKey": "26/009999",
  "discrepancies": [
    {
      "documentKey": "26/009999",
      "scope": "HEADER",
      "lineNumber": null,
      "code": "NOTE_MISSING_IN_ERP",
      "field": null,
      "expectedValue": null,
      "actualValue": null,
      "severity": "ERROR"
    }
  ]
}
```

> La nota **no comparable** no es la que falta: la clave `26/009999` se construye con el mismo
> identificador que usa el ERP, así que el informe dice exactamente qué documento no está. Con el
> script completo los tres albaranes **sí** están en la base de datos, porque el script los siembra.

---

## 4. Auditoría por lotes — `POST /api/purchase-notes/audit/batch`

### 4.1 Camino feliz — el lote entero concuerda

Rango `01-03-2026 .. 31-03-2026` (cubre las fechas de emisión de los tres albaranes) y los
**tres albaranes idénticos** a los sembrados.

```json
{
  "from": "01-03-2026",
  "to": "31-03-2026",
  "notes": [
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
    },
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
    },
    {
      "exercise": 2026,
      "number": 44,
      "issueDate": "12-03-2026",
      "providerCode": 3366,
      "paymentMethodCode": "XI",
      "taxableBase": 300.00,
      "vatAmount": 63.00,
      "totalAmount": 363.00,
      "lines": [
        {
          "lineNumber": 1,
          "productCode": "VAL00011",
          "quantity": 1.000000,
          "unitPrice": 100.00,
          "subtotal": 100.00,
          "description": "Valorización de equipos"
        },
        {
          "lineNumber": 2,
          "productCode": "DELL01665",
          "quantity": 1.000000,
          "unitPrice": 200.00,
          "subtotal": 200.00,
          "description": "Monitor IPS 24\" DELL P2422H Reacondicionado"
        }
      ]
    }
  ]
}
```

**Respuesta (`200`):**

```json
{
  "from": "01-03-2026",
  "to": "31-03-2026",
  "results": [
    {
      "documentKey": "26/000042",
      "discrepancies": []
    },
    {
      "documentKey": "26/000043",
      "discrepancies": []
    },
    {
      "documentKey": "26/000044",
      "discrepancies": []
    }
  ],
  "unexpectedInErp": []
}
```

Tres informes vacíos y `unexpectedInErp` vacío: en la ventana de fechas **todo lo que hay en el
ERP es lo que Datom envió**.

### 4.2 Camino con discrepancias — cabecera, línea y albarán de más

Mismo rango, pero con el `notes` **mutado**: el `42` con el total de 130,00 (§3.2), el `43` con la
línea 2 cambiada (§3.3), y **el `44` omitido** del listado.

```json
{
  "from": "01-03-2026",
  "to": "31-03-2026",
  "notes": [
    {
      "exercise": 2026,
      "number": 42,
      "issueDate": "01-03-2026",
      "providerCode": 3366,
      "paymentMethodCode": "XI",
      "taxableBase": 100.00,
      "vatAmount": 21.00,
      "totalAmount": 130.00,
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
    },
    {
      "exercise": 2026,
      "number": 43,
      "issueDate": "05-03-2026",
      "providerCode": 3366,
      "paymentMethodCode": "XI",
      "taxableBase": 2042.50,
      "vatAmount": 428.93,
      "totalAmount": 2471.43,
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
          "quantity": 4.000000,
          "unitPrice": 30.00,
          "subtotal": 120.00,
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
  ]
}
```

**Respuesta (`200`):**

```json
{
  "from": "01-03-2026",
  "to": "31-03-2026",
  "results": [
    {
      "documentKey": "26/000042",
      "discrepancies": [
        {
          "documentKey": "26/000042",
          "scope": "HEADER",
          "lineNumber": null,
          "code": "HEADER_FIELD_MISMATCH",
          "field": "TOTAL_AMOUNT",
          "expectedValue": "130.000000",
          "actualValue": "121.000000",
          "severity": "ERROR"
        }
      ]
    },
    {
      "documentKey": "26/000043",
      "discrepancies": [
        {
          "documentKey": "26/000043",
          "scope": "HEADER",
          "lineNumber": null,
          "code": "HEADER_FIELD_MISMATCH",
          "field": "TAX_BASE_1",
          "expectedValue": "2042.500000",
          "actualValue": "1999.000000",
          "severity": "ERROR"
        },
        {
          "documentKey": "26/000043",
          "scope": "HEADER",
          "lineNumber": null,
          "code": "HEADER_FIELD_MISMATCH",
          "field": "TAX_AMOUNT_1",
          "expectedValue": "428.930000",
          "actualValue": "419.790000",
          "severity": "ERROR"
        },
        {
          "documentKey": "26/000043",
          "scope": "HEADER",
          "lineNumber": null,
          "code": "HEADER_FIELD_MISMATCH",
          "field": "TOTAL_AMOUNT",
          "expectedValue": "2471.430000",
          "actualValue": "2418.790000",
          "severity": "ERROR"
        },
        {
          "documentKey": "26/000043",
          "scope": "LINE",
          "lineNumber": 2,
          "code": "LINE_FIELD_MISMATCH",
          "field": "lines[2].ORDERED_QUANTITY",
          "expectedValue": "4.000000",
          "actualValue": "3.000000",
          "severity": "ERROR"
        },
        {
          "documentKey": "26/000043",
          "scope": "LINE",
          "lineNumber": 2,
          "code": "LINE_FIELD_MISMATCH",
          "field": "lines[2].SHIPPED_QUANTITY",
          "expectedValue": "4.000000",
          "actualValue": "3.000000",
          "severity": "ERROR"
        },
        {
          "documentKey": "26/000043",
          "scope": "LINE",
          "lineNumber": 2,
          "code": "LINE_FIELD_MISMATCH",
          "field": "lines[2].UNIT_PRICE",
          "expectedValue": "30.000000",
          "actualValue": "25.500000",
          "severity": "ERROR"
        },
        {
          "documentKey": "26/000043",
          "scope": "LINE",
          "lineNumber": 2,
          "code": "LINE_FIELD_MISMATCH",
          "field": "lines[2].UNIT_COST",
          "expectedValue": "30.000000",
          "actualValue": "25.500000",
          "severity": "ERROR"
        },
        {
          "documentKey": "26/000043",
          "scope": "LINE",
          "lineNumber": 2,
          "code": "LINE_FIELD_MISMATCH",
          "field": "lines[2].LINE_SUBTOTAL",
          "expectedValue": "120.000000",
          "actualValue": "76.500000",
          "severity": "ERROR"
        }
      ]
    }
  ],
  "unexpectedInErp": [
    {
      "type": "NOTE_UNEXPECTED_IN_ERP",
      "documentKey": "26/000044",
      "severity": "WARNING"
    }
  ]
}
```

Qué está marcando cada elemento:

| Documento | Ámbito | Columna | Esperado | Real | Por qué |
|---|---|---|---|---|---|
| `26/000042` | cabecera | `TOTAL_AMOUNT` | `130.000000` | `121.000000` | Total de cabecera distinto |
| `26/000043` | cabecera | `TAX_BASE_1` | `2042.500000` | `1999.000000` | La base imponible arrastra el cambio de la línea |
| `26/000043` | cabecera | `TAX_AMOUNT_1` | `428.930000` | `419.790000` | El IVA arrastra el cambio de la base |
| `26/000043` | cabecera | `TOTAL_AMOUNT` | `2471.430000` | `2418.790000` | El total arrastra el cambio de la base |
| `26/000043` | línea 2 | `lines[2].ORDERED_QUANTITY` | `4.000000` | `3.000000` | Cantidad pedida distinta |
| `26/000043` | línea 2 | `lines[2].SHIPPED_QUANTITY` | `4.000000` | `3.000000` | Cantidad servida distinta |
| `26/000043` | línea 2 | `lines[2].UNIT_PRICE` | `30.000000` | `25.500000` | Precio distinto |
| `26/000043` | línea 2 | `lines[2].UNIT_COST` | `30.000000` | `25.500000` | Coste distinto |
| `26/000043` | línea 2 | `lines[2].LINE_SUBTOTAL` | `120.000000` | `76.500000` | Importe de la línea distinto |
| `26/000044` | — | — | — | — | **`NOTE_UNEXPECTED_IN_ERP`**: el ERP lo tiene y Datom no lo envió |

> **Por qué `NOTE_UNEXPECTED_IN_ERP` es un hallazgo y no una discrepancia.** Un albarán que Datom no
> envió puede haberse creado en Wingest por otro canal: no es un error del bridge, es una
> diferencia de inventario entre las dos aplicaciones. Por eso vive en `unexpectedInErp`, **fuera**
> de los informes por albarán, y no en `discrepancies`.
>
> Y por eso su elemento **no tiene** `scope`, `lineNumber`, `field`, `expectedValue` ni
> `actualValue`: no se compara ninguna columna. Es un **hallazgo** con el **tipo**, la **clave del
> documento** y la **severidad** (`WARNING`): exactamente el mismo elemento que devuelve `sales`
> (ADR-062). Las columnas físicas de `albfaccp` que el contrato de compra publicaba (`CAN`,
> `EJEALB`, `NUMALB`, `FECALB`, `CODPRO`, `TOTFAC`) **dejan de viajar** —y de leerse: el adaptador
> de la lectura por rango sólo proyecta la clave natural del documento.

### 4.3 La forma de la respuesta por lotes

| Campo | Qué es |
|---|---|
| `from` / `to` | El rango auditado, en `dd-MM-yyyy` (ADR-061) |
| `results` | **Un informe por albarán enviado**, con la misma forma que el unitario: `documentKey` + `discrepancies` |
| `unexpectedInErp` | Los albaranes que el ERP tiene en el rango y Datom no envió. Cada elemento es un **hallazgo**, no una discrepancia: `type`, `documentKey` y `severity` |

El informe por lotes **es la suma de los informes unitarios** más el paso de "albaranes de más": el
lote no reimplementa la comparación (ADR-046), llama al auditor por albarán.

La **ventana** del lote es inclusiva por día y está anclada a la **fecha de emisión** (`FECALB`),
no al ejercicio: una ventana que cruce el cambio de año se resuelve por la fecha de emisión. El
rango invertido (`from` posterior a `to`) se rechaza con un **`400` `validation`**
(`batch audit 'to' must not be earlier than 'from'`) antes de llegar al ERP (§0.4).

---

## 5. Qué se puede hacer después, desde Postman

El script **deja los tres albaranes vivos** en la base de datos de la aplicación en marcha. A partir
de ahí, sin sembrar nada más:

| Prueba | Payload | Respuesta esperada |
|---|---|---|
| Auditar el `42` sembrado | `note-42.json` | `discrepancies: []` |
| Auditar el `43` sembrado | `note-43.json` | `discrepancies: []` |
| Auditar el `44` sembrado | `note-44.json` | `discrepancies: []` |
| Auditar el `42` mutado | `audit-42-header.json` | 1 `HEADER_FIELD_MISMATCH` (`TOTAL_AMOUNT`) |
| Auditar el `43` mutado | `audit-43-line.json` | 3 `HEADER_FIELD_MISMATCH` + 5 `LINE_FIELD_MISMATCH` |
| Auditar un albarán inexistente | `audit-missing.json` | `NOTE_MISSING_IN_ERP` |
| Lote con el `44` omitido | `batch-mutated.json` | `unexpectedInErp` con `26/000044` |
| Borrar un albarán y reauditarlo | `DELETE /api/purchase-notes/{exercise}/{number}` (RF-8c) | `NOTE_MISSING_IN_ERP` |

Los tres `note-*.json` están en
[`scripts/purchase-audit/payloads/`](../../../scripts/purchase-audit/payloads/); los mutados
(`audit-42-header.json`, `audit-43-line.json`, `audit-missing.json`, `batch-happy.json`,
`batch-mutated.json`) los genera
[`scripts/purchase-audit/build-payloads.py`](../../../scripts/purchase-audit/build-payloads.py).

Ojo con el borrado: `DELETE` sí **elimina** la fila, y a partir de ahí el albarán desaparece de la
base de datos y de la ventana del lote. El script no borra nada; ese borrado es una decisión
manual.

> **Verificación en vivo (2026-11-13).** La ejecución completa de
> `scripts/seed-and-test-purchase-audit.sh` contra la aplicación en marcha (Docker local,
> `http://localhost:8085`, perfil `dev`, **SQL Server real**) **sembró** los albaranes `42`, `43` y `44` —los tres con
> **200**— y pasó las seis auditorías de este documento:
>
> | Comprobación | Resultado observado |
> |---|---|
> | Siembra de `42`, `43` y `44` (`POST /api/purchase-notes/sync`) | **200** en los tres |
> | Auditoría unitaria idéntica (`note-42.json`) | **200**, `total=0` |
> | Auditoría unitaria con cabecera discrepante | **200**, `total=1` |
> | Auditoría unitaria con línea discrepante | **200**, `total=8` |
> | Auditoría unitaria de nota inexistente | **200**, `NOTE_MISSING_IN_ERP:1` |
> | Auditoría por lotes, camino feliz | **200**, `total=0 unexpected=0` |
> | Auditoría por lotes mutado (el `44` omitido) | **200**, `total=10 unexpected=1` |
>
> El `total=10` del lote mutado son **9 discrepancias de columna** (1 en el `42` + 8 en el `43`)
> **más** el hallazgo `NOTE_UNEXPECTED_IN_ERP` del `44` omitido: el contador del script suma
> también los hallazgos de `unexpectedInErp`.
>
> Lo que **no** se ejecutó en vivo es la **última fila de la tabla** (borrar un albarán y
> reauditarlo): el script nunca borra nada y ese borrado es una decisión manual.

---

## 6. Detalles del entorno que conviene no olvidar

| Detalle | Valor |
|---|---|
| Puerto | El perfil `test` escucha en el **8086** (`app/src/main/resources/application-test.yml`). El script sondea el **8086** primero, y después el 8085 y el 8080; `BASE_URL` lo fija |
| Token | `local-dev-token-change-me` (`erp.security.token`). Sin `Authorization: Bearer` la respuesta es un **`401`** sin cuerpo (§0.4) |
| Base de datos | H2 **en memoria** con `ddl-auto: create-drop`: al parar la aplicación, los albaranes sembrados desaparecen |
| Fechas | Todo el borde REST usa `dd-MM-yyyy` (ADR-061), también `from`/`to` del lote. Dentro del informe, el valor de una columna de fecha es el día ISO (`2026-03-01`) |
| Contadores | La auditoría **no los avanza**: el lado esperado se construye con identificadores ficticios (`0`) y esas columnas no se comparan |
| `idcompra` / `IDLINEA` | Identificadores internos de Wingest: **nunca** se comparan y **nunca** se reservan en una auditoría |
| `EJEFAC` / `NUMFAC` | Los pone Wingest al facturar: **nunca** se comparan (ADR-025) |
| `SERFAC` / `CAN` / `EJEALB` / `NUMALB` | La identidad y la serie: **no** se comparan. El `CAN` es la regla fija de la integración (`"B"`) y el ejercicio se guarda a 2 dígitos (ADR-037) |
| `CODALM` / `TANDTO` / `TIPIVAART` | Columnas que el bridge escribe siempre vacías o a cero: **no** se comparan |
| `NUMLIN` | Es el número de línea con el que se emparejan las líneas de los dos lados; no es un contador de Wingest y por eso no se avanza |
| `DESMOD` | La **única** columna truncable comparada (`LINE_DESCRIPTION`, 100 caracteres): los dos lados la truncan igual, así que no produce discrepancias |

---

## 7. Verificación

| Check | Resultado esperado | Observado en vivo (2026-11-13) |
|---|---|---|
| Siembra de los albaranes `42`, `43` y `44` (`POST /api/purchase-notes/sync`) | **200** `{"exercise":2026,"number":42}` | **200** en los tres |
| Auditoría unitaria del `42` idéntico | **200**, `discrepancies: []` | **200**, `total=0` |
| Auditoría unitaria del `42` con el total mutado | **200**, 1 `HEADER_FIELD_MISMATCH` (`TOTAL_AMOUNT`) | **200**, `total=1` |
| Auditoría unitaria del `43` con la línea 2 mutada | **200**, 3 `HEADER_FIELD_MISMATCH` + 5 `LINE_FIELD_MISMATCH` | **200**, `total=8` |
| Auditoría unitaria de un albarán inexistente | **200**, 1 `NOTE_MISSING_IN_ERP` | **200**, `NOTE_MISSING_IN_ERP:1` |
| Auditoría por lotes de los tres albaranes | **200**, 3 informes vacíos y `unexpectedInErp: []` | **200**, `total=0 unexpected=0` |
| Auditoría por lotes con las mutaciones y el `44` omitido | **200**, 9 discrepancias y 1 `NOTE_UNEXPECTED_IN_ERP` | **200**, `total=10 unexpected=1` |

El `total` es el contador del script (`render-report.py --counts`): suma las discrepancias de los
informes **y** los hallazgos de `unexpectedInErp`. Por eso el lote mutado cuenta `10` (9
discrepancias de columna + 1 `NOTE_UNEXPECTED_IN_ERP`) y no `9`.

Los status de esta tabla son los que produce el código y los que fijan los tests del módulo:

| Evidencia | Qué fija |
|---|---|
| `PurchaseNoteAuditControllerTest` | 200 con `{documentKey, discrepancies}`; 200 con `{from, to, results, unexpectedInErp}`; el nombre del campo de la discrepancia (`code`) y el `documentKey` que la acompaña; la forma del hallazgo (`type`, `documentKey`, `severity`) y la **ausencia** de las columnas físicas (`CAN`, `EJEALB`, `NUMALB`, `FECALB`, `CODPRO`, `TOTFAC`); 400 (JSON malformado, campo ausente, ejercicio inválido, valor malformado, código malformado, rango invertido); 422 `validation`; 503 `technical_error`; 401 sin token |
| `WingestPurchaseNoteAuditGatewayTest` | Que la auditoría **no escribe ni reserva identificadores**, que el lado esperado se construye con los escritores del ERP, que el rango es inclusivo por día y que el fallo SQL es un `TechnicalFailureException` |
| `PurchaseNoteLifecycleIT` (SQL Server real) | Que el albarán que el bridge escribe audita con **cero** discrepancias y que una cabecera con otro total produce exactamente un `HEADER_FIELD_MISMATCH` sobre `TOTAL_AMOUNT` |

> **Nota de alcance.** Este catálogo nació **derivado del código** y de los **datos reales del
> seed** —los códigos de proveedor, forma de pago y artículo proceden todos de
> `app/src/main/resources/data.sql` y ningún código inventado aparece en los payloads válidos—,
> pero desde el **2026-11-13** está **verificado en vivo** contra la aplicación en marcha: Docker
> local, `http://localhost:8085`, perfil `dev` (SQL Server real). La ejecución completa de
> `scripts/seed-and-test-purchase-audit.sh` sembró los albaranes `42`, `43` y `44` (los tres con
> **200**) y pasó las seis auditorías con los conteos anotados arriba.
>
> Lo que **queda fuera** de esa ejecución en vivo es el **borrado manual** de un albarán y su
> reauditoría (§5, última fila): el script no borra nada. El resto del contrato —los status de
> error de §0.4 y los casos que el script no dispara— sigue respaldado por la suite de tests del
> módulo y por el IT contra SQL Server real.
