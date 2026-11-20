---
id: swagger-examples-try-it-out
module: transversal
title: "Ejemplos de OpenAPI ejecutables desde Swagger UI (Try it out → Execute)"
status: active
updated: 2026-11-20
rf: RF-4, RF-5, RF-6, RF-7, RF-8
---

# Feature: swagger-examples-try-it-out

## Goal

Que el cuerpo precargado por defecto en Swagger UI, al pulsar **Try it out → Execute**,
sea una petición **válida** contra el ERP Externo local: que devuelva `2xx` y no un
`400`/`422` de validación, y que use **códigos reales del seed local**
(clientes, proveedores, formas de pago, artículos, códigos postales).

## Why

El contrato OpenAPI (`/v3/api-docs`) es la documentación que Datom consume y que los
desarrolladores usan en local. Hoy los ejemplos precargados son **ficticios**: no
existen en el seed local y violan invariantes del propio agregado. El resultado es que
la primera interacción de cualquier consumidor con Swagger UI es un error, y ese error
no dice qué está mal (el `400` de `DocumentTotals` dice "no cuadra", no "el ejemplo está
mal"). Además, Datom genera su cliente contra `/v3/api-docs`: un ejemplo que no se
puede ejecutar es documentación falsa en el contrato publicado.

## Diagnóstico (empírico, 2026-11-20)

Reproducido contra la app local real (`http://localhost:8085`, SQL Server en Docker,
seed `app/src/main/resources/data.sql`) con **Chrome headless ejecutando el Swagger UI
real** (swagger-ui 5.34.0): se lee el cuerpo precargado en el textarea de cada operación
y se pulsa "Execute". Después se reprodujo con un script (`probe.py`) que replica el
muestreo de `openapi-sampler`.

**Resultado: 8 de los 9 endpoints con cuerpo fallan. 1 "funciona" pero escribe datos
ficticios.**

| Endpoint | HTTP | Causa raíz | Módulo |
|---|---|---|---|
| `POST /api/sales-notes/sync` | 400 | **`shippingDetails.deliveryAddress.country`** = `"ES"` (string) cuando el tipo Java es `CountryDto` (objeto) → Jackson no puede deserializar → `HttpMessageNotReadableException` → *"Request body is missing or malformed"*. Además los totales no cuadran (1000.00 vs 800.00) | sales |
| `POST /api/sales-notes/audit` | 400 | idem (comparte `SalesNoteDto`) | sales |
| `POST /api/sales-notes/audit/batch` | 400 | idem (comparte `SalesNoteDto`) | sales |
| `POST /api/purchase-notes/sync` | 400 | la línea lleva `serialNumbers` **y** `batches` a la vez — invariante de exclusividad | purchase |
| `POST /api/purchase-notes/audit` | 422 | `paymentMethod` = `"Contado"`, descripción que **no existe** en el catálogo `forpag` del seed | purchase |
| `POST /api/purchase-notes/audit/batch` | 422 | idem | purchase |
| `POST /api/providers/sync` | 400 | `billingAddress.country` = `"ES"` (string) sobre un `CountryDto` (objeto) → cuerpo ilegible | provider |
| `POST /api/customers/sync` | 400 | idem (`billingAddress.country`) | customer |
| `POST /api/products/sync` | **200** | pasa, pero escribe un artículo **ficticio** (`PROD-0001`, "Taladro percutor 800W", categoría `HERRAMIENTAS` inexistente) | catalog |

Segunda capa de defectos, visible sólo tras arreglar la anterior:

| Defecto | Síntoma | Módulo |
|---|---|---|
| `CountryDto` **no tiene** `example` en sus dos campos | Swagger precarga `{"countryCode":"string","name":"string"}` → 422 `Invalid pais [STRING]` | shared |
| `totals.taxableBase` ≠ suma de `totals.breakdown[].taxableBase` | 400 *"does not match the sum of the breakdown taxable bases"* | sales |
| `taxConfiguration.withholding` ≠ `totals.withholdingAmount` | incoherencia del agregado | sales, purchase |
| `pricing.discount.kind = PERCENTAGE_CASCADE` **con** `fixedAmount`, y `NONE` **con** `percentageSteps`/`fixedAmount` | el tipo de descuento contradice sus propios importes | sales, purchase |
| `hierarchy.role = STANDALONE` **con** `parentLineNumber` | una línea independiente no puede tener padre | sales |
| `lines[].serialNumbers` **y** `lines[].batches` a la vez | *"a line cannot carry serial numbers and batch allocations at the same time"* | sales, purchase |
| `customer.code = 1001`, `provider.code = 42`, `lines[].sku = "SKU-0001"` / `"ART-1"` | códigos que no existen en el seed | sales, purchase, customer, provider |
| `paymentMethod.paymentMethod` = `"Transferencia Bancaria"`, `"Recibo 30 días"`, `"Contado"` | descripciones que no existen en `forpag` | sales, customer, provider, purchase |
| `commercialAgent` = `"Agente Comercial"` | no está en el catálogo `CODREP` (`WingestAgentCode`: DIGALCO 102, ZOCA 111, DIGAMAC 107, PROST 103) | sales, purchase, customer, provider |
| `product.category` = `"HERRAMIENTAS"` | no está en `familia.DESADI` (resuelve al código por defecto `00001`) | catalog |
| `@PathVariable` sin `@Parameter(example = ...)` | Swagger precarga `0`/`0` → 404 | sales, purchase |

### Premisa del encargo que la evidencia desmiente

El encargo atribuía el `400` a "fechas en `dd-MM-yyyy` en lugar de ISO". **Es al revés.**
El contrato de fechas del bridge es `dd-MM-yyyy` / `dd-MM-yyyy HH:mm:ss` (ADR-061), y el
deserializador de Jackson es **estricto** (`LocalDateDeserializer` con
`ResolverStyle.STRICT` sobre `dd-MM-uuuu`): un `2026-01-15` en ISO produciría el `400`
"Request body is missing or malformed". Los 20 ejemplos de fecha del código fuente **ya**
están en `dd-MM-yyyy` y son correctos.

El `400` "Request body is missing or malformed" que el encargo describe **sí** ocurre, pero
por otro motivo: un `@Schema(example = "ES")` **de tipo string** sobre un campo cuyo tipo
Java es un **record objeto** (`CountryDto`). SpringDoc emite el ejemplo junto al `$ref` y
Swagger UI precarga el string, que Jackson no puede enlazar al objeto.

## Scope

| Fichero / área | Cambio |
|---|---|
| `shared/.../application/dto/CountryDto.java` | `example` de `countryCode` / `name` (ISO alpha-2 real) |
| `shared/.../application/audit/http/*.java` | revisar ejemplos de fechas y de la nota inesperada |
| `customer/.../application/dto/*.java` | 7 DTOs: ejemplos a cliente 205 real |
| `provider/.../application/dto/*.java` | 6 DTOs: ejemplos a proveedor 3366 real |
| `catalog/.../application/dto/ProductDto.java` | 1 DTO: ejemplos a artículo real del seed |
| `sales/.../application/dto/*.java` | 23 DTOs: ejemplos coherentes con el payload verificado `9101` |
| `sales/.../http/controller/SalesNoteDeleteController.java` | `@Parameter(example = ...)` en los `@PathVariable` |
| `purchase/.../application/dto/*.java` + `.../http/dto/*.java` | ejemplos coherentes con el payload verificado `42` |
| `purchase/.../http/controller/PurchaseNoteDeleteController.java` | `@Parameter(example = ...)` en los `@PathVariable` |

**Fuera de alcance (explícito):** ninguna lógica de dominio, ningún cambio de contrato
REST (nombres de campo, tipos, reglas), ningún cambio en el serializador de fechas, ninguna
cambio en el seed, ningún commit.

## Constraints

1. **El ejemplo es un contrato ejecutable**: el conjunto de `example` de un DTO debe
   componerse en un JSON que el endpoint acepte. Los importes tienen que cuadrar entre
   sí, no ser "bonitos".
2. **Los códigos tienen que existir en el seed local** (§ Catálogo del seed).
3. **No se cambia el contrato**: sólo el valor de `example` (y se añaden
   `@Parameter(example = ...)` donde falten). Ningún campo nuevo, ningún campo quitado,
   ninguna firma tocada.
4. **No se toca lógica de dominio**: sólo literales de anotación.
5. El texto de `description` se conserva salvo que describa un valor que el ejemplo ya
   no contradice.
6. Los artefactos técnicos (comentarios, ejemplos, descripciones) se redactan en el
   idioma que ya usa el fichero: los DTOs de `sales`/`purchase` describen en español,
   los de `customer`/`provider`/`catalog` en español también, y los tokens de contrato
   (enums, campos) van en inglés o español según el contrato vigente. **No se inyecta
   tono ni modismos.**

## Catálogo del seed local (fuente única de verdad)

Fuente: `app/src/main/resources/data.sql` (perfil `dev`, `app/src/main/resources/data.sql`
se aplica en cada arranque con `spring.sql.init.mode=always`).

### Cliente (tabla `clientes`) — el único cliente sembrado

| Atributo | Valor |
|---|---|
| `CODCLI` | `205` |
| Razón social | `GRUPO DIGALCO` |
| NIF (`CIF`) | `32659953E` |
| `CODPOS` | `15690` (ARTEIXO, CORUÑA, A, ES) |
| `FORPAG` | `G0` → "Recibo a la Vista" |
| `CODREP` | `102` |
| `REGIVA` | `R1` |
| `TIPIVACLI` | `M` |
| `CODDIV` | `'   '` (sentinel EUR) |
| `COUNTRY` / país | `ES` (España) |

### Proveedor (tabla `proveedo`) — el único proveedor sembrado

| Atributo | Valor |
|---|---|
| `CODPRO` | `3366` |
| Razón social | `CHG-Meridian AG` |
| `CIF` | `DE146349520` (el prefijo de país lo añade `ProviderCifColumnTranslator`; el DTO lleva `146349520`) |
| `CODPOS` | `DE-64521` (GROB-GERAU, Hessen, Alemania) |
| `FORPAG` | `XI` → "Transferencia Internac. UE" |
| `TIPIVA` | `M` |
| `TIPIVACL2` | `2` (residencia UE) |
| `ESTISO` | `0` (`IsoStatus.NONE`) |
| `CODDIV` | `'   '` (sentinel EUR) |
| país | `DE` (Alemania) |

### Artículos (tabla `articulo`)

`000100440` (Comodin) · `HP00124` (Ordenador HP 8300 Elite USDT Reacondicionado,
`CODFAM` `89150`) · `AMP00014` (Cambio a Disco SSD 480 Gb) · `AMP00025` (Extensión
Garantía a 2 años) · `CABVGA18M` (Cable VGA 1,8 mts) · `CLB-COR` (Cable Alimentación
CLB-COR) · `DELL01665` (Monitor IPS 24" DELL P2422H, `CODFAM` `89141`) · `HP00156`
(Ordenador HP 8000 Elite USDT, `CODFAM` `89150`) · `HP01624` (Portátil HP EliteBook 840
G4, `CODFAM` `89170`) · `HP01702` (Impr. HP LaserJet P2035, `CODFAM` `89130`) ·
`HP03024` (Tablet HP Elite X2 G4, `CODFAM` `89190`) · `RATUSB` (Ratón USB) · `TECUSB`
(Teclado USB) · `VAL00011` (Valorización de equipos)

### Familias (`familia.CODFAM`)

`00001` · `89130` (Impresoras Láser) · `89141` (Monitores TFT 15") · `89150`
(Ordenadores Barebone) · `89157` (Ordenadores AIO) · `89170` (Portátiles C2D) ·
`89190` (Tablets)

### Formas de pago (`forpag.CODFORPAG` → descripción)

`CC` Criterio de Caja · `CF` Confirming · `CO` Contado Contra Entrega · `CR`
Contrareembolso · `G0` Recibo a la Vista · `G1` Recibo a 120 días · `G2` Recibo a 15
días · `G3` Recibo a 30 días · `G4` Recibo a 45 días · `G6` Recibo a 60 días · `G9`
Recibo a 90 días · `LE` Letra · `P1` Pagaré a 180 días · `P2` Pagaré a 120 días · `P3`
Pagaré a 30 días · `P6` Pagaré a 60 días · `P9` Pagaré a 90 días · `PP` PayPal Europa ·
`T0` Talón Contra Entrega · `T3` Talón a 30 días · `VA` Tarjeta Nacional · `VB` Tarjeta
Nacional Tienda · `VE` Tarjeta Europea · `VI` Tarjeta No Europea · `X0` Transferencia
Previa · `X1` Transferencia Contra Entrega · `X2` Transferencia 15 días · `X3`
Transferencia 30 días · `X6` Transferencia a 60 días · `XA` Transferencia Internac. No
EU · `XB` Transferencia Internac. No EU Contra Entrega · `XC` Transferencia Internac.
UE Contra Entrega · `XI` Transferencia Internac. UE · `ZF` Factoring UE

> El DTO de forma de pago viaja por **descripción exacta**, no por código: el valor del
> ejemplo debe ser una de las descripciones de esta tabla.

### Códigos postales (`poblacio.CODPOS` → `CODPAIS`)

`15010` ES · `15690` ES · `1750-012` PT · `27880` ES · `28013` ES · `28025` ES ·
`28046` ES · `39120` ES · `4000-001` PT · `41560` ES · `540252` RO · `617 00` CZ ·
`69100` FR · `00100` IT · `06210` FR · `07340` ES · `1083` BE · `1215` CH · `CR-10000`
CR · `DB-EAU` AE · `DE-64521` DE · `E-15008` ES · `E-38400` ES · `E-41567` ES ·
`LA00000` LA · `M15 8HF` GB · `SL1 5AN` GB · `TA21 9PZ` GB · `--` AO

### Divisas (`divisa.CODDIV`)

`'   '` (sentinel EUR de Wingest) · `000` Peseta · `001` Franco Francés · `002` Dolar
USA · `003` Libra Esterlina · `004` Euro - NO USAR · `005` Rupia India · `EUR` Euro -
NO USAR · `FRS` Franco Suizo · `PTS` (vacía)

### Series de facturación (`serfac`)

`CAN='B '`, `EJE` 26 y 27, `CODSER` 1 (PRINCIPAL) · 2 (RECTIFICATIVAS) · 3 (INVERSIÓN DE
SUJETO PASIVO) · 4 (AUTOFACTURA POR COMPRA INTRACOMUNITARIA) · 5 (AUTOFACTURA POR
COMPRA EN INVERSIÓN SUJETO PASIVO)

## Payloads de referencia verificados

- **Venta** — `docs/design/sales/sales-note-postman-payloads.md` § A (`number` 9101):
  cliente `205` / GRUPO DIGALCO, forma de pago "Recibo a la Vista", artículos `HP00156` +
  `RATUSB`, base `1215.00`, cuota `255.15`, total `1470.15`.
- **Venta (auditoría)** — `docs/design/sales/sales-note-audit-postman-payloads.md`.
- **Compra** — `docs/design/purchases/purchase-note-postman-payloads.md` § A
  (`number` 42): proveedor `3366` / CHG-Meridian AG, forma de pago "Transferencia
  Internac. UE", artículos `HP00156` + `RATUSB`, base `1508.50`, cuota `316.79`, total
  `1825.29`.
- **Compra (auditoría)** — `docs/design/purchases/purchase-note-audit-postman-payloads.md`.

## Tasks

| ID | Tarea | Ruta | Estado | Evidencia |
|---|---|---|---|---|
| T1 | `shared` — `CountryDto` + `ErrorResponse` | inline | ✅ | `countryCode`/`name` con ejemplo; `ErrorResponse` con `@Schema` (antes sin esquema) |
| T2 | `customer` — 7 DTOs | delegado | ✅ | `probe.py` → `OK 200` |
| T3 | `provider` — 6 DTOs | delegado | ✅ | `probe.py` → `OK 200` |
| T4 | `catalog` — `ProductDto` | delegado | ✅ | `probe.py` → `OK 200` |
| T5 | `sales` — 23 DTOs + `@Parameter` del delete | delegado | ✅ | `probe.py` → `OK 200` ×3; `DELETE` → `204` |
| T6 | `purchase` — DTOs + `@Parameter` del delete | delegado | ✅ | `probe.py` → `OK 200` ×3; `DELETE` → `204` |
| T7 | Verificación | inline | ✅ | ver abajo |

## Acceptance criteria

| # | Criterio | Resultado |
|---|---|---|
| 1 | `./mvnw test` en verde | ✅ `BUILD SUCCESS` — 3848 tests, 0 fallos |
| 1b | `./mvnw verify` (suite completa con IT) | ✅ `BUILD SUCCESS` — **4038 tests, 0 fallos, 0 errores, 0 skipped** |
| 2 | Los 9 endpoints con cuerpo devuelven `2xx` con el cuerpo precargado | ✅ **9/9 → `200`** contra `http://localhost:8085` (SQL Server real) |
| 3 | Los `DELETE` con los ejemplos de path precargados devuelven `204` | ✅ `DELETE /api/sales-notes/2026/9101` → `204`; `DELETE /api/purchase-notes/2026/42` → `204` |
| 4 | `/v3/api-docs` sin ejemplos de fecha en ISO | ✅ scan del documento: 0 coincidencias |
| 5 | Ningún `example` referencia un código inexistente en el seed | ✅ cliente 205, proveedor 3366, `HP00124`/`HP00156`/`RATUSB`, `G0`/`XI`, `15690`/`DE-64521`, `89150`/`00001`, `CODREP 102` |
| 6 | Ningún cambio en lógica de dominio ni en el contrato REST | ✅ 37 ficheros, +271/−169, sólo literales de anotación (un `private static final String` con el literal del ejemplo) |
| 7 | Sin commits | ✅ rama `fix/swagger-examples` sin commits |

## Verification

1. **Suite completa** — `./mvnw test` y `./mvnw verify`: `BUILD SUCCESS`,
   4038 tests, 0 failures, 0 errors, 0 skipped (los IT sí corrieron contra el contenedor
   SQL Server de Testcontainers).
2. **Documento OpenAPI** — `curl /v3/api-docs` y scan automático:
   - 0 ejemplos de fecha en ISO;
   - 0 propiedades `$ref` con un ejemplo **string** (la clase de defecto que provocaba el
     `400 "Request body is missing or malformed"`);
   - 0 parámetros de path sin ejemplo.
3. **Navegador real** — Chrome headless ejecutando el **Swagger UI 5.34.0** real contra
   `http://localhost:8085`: se lee el cuerpo precargado en el textarea de cada operación y
   se pulsa "Execute". Los 11 bloques de operación exponen un cuerpo real
   (cliente 205 / GRUPO DIGALCO, proveedor 3366 / CHG-Meridian AG, notas 9101 y 42) y los
   `@PathVariable` de los `DELETE` vienen precargados con `2026`/`9101` y `2026`/`42`.
4. **Round trip de borrado** — `sync 200` → `DELETE 204` en los dos módulos.

## Techniques discovered (the reusable part)

- **Objeto con ejemplo JSON.** Un campo cuyo tipo Java es un *record* necesita un ejemplo
  que sea un **objeto JSON**, no un string:
  `@Schema(example = "{\"countryCode\":\"ES\",\"name\":\"España\"}")`. SpringDoc publica el
  ejemplo como hermano del `$ref` y Swagger UI lo usa tal cual. Con un string, Jackson
  recibe `"ES"` donde espera un record y el cuerpo se vuelve ilegible.
- **Ausencia explícita.** `example = "null"` **junto con** `nullable = true` publica
  `"example": null` y produce un `null` real en el cuerpo; `example = "null"` a secas
  también anula los campos numéricos (Jackson lo convierte a null).
- **El sampler nunca produce `null` para una propiedad `$ref`** — cae al esquema
  referenciado. Por eso un objeto anidado opcional sólo se puede omitir dando ejemplo
  explícito **a su padre**.
- **Los importes de los ejemplos tienen que cuadrar**: `DocumentTotals` compara
  `taxableBase` con la suma de las líneas, de modo que la propiedad `lines` necesita un
  ejemplo de array con **todas** las líneas, no una muestra.

## Notas

- Los ejemplos de los DTOs de **respuesta** de auditoría (`shared/application/audit/http/`)
  se han dejado como estaban: son coherentes y válidos (documentan el vocabulario de
  discrepancias), y Swagger UI muestra el ejemplo del esquema en la columna "Example
  Value" en lugar del cuerpo vivo — comportamiento estándar de Swagger UI, no un defecto
  de este contrato.
- `git diff` no toca ninguna clase de dominio, aplicación, infraestructura ni mapper, ni
  el seed, ni los `application*.yml`, ni los `pom.xml`.

