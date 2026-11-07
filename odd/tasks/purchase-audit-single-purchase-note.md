---
id: purchase-audit-single-purchase-note
module: purchase
title: "Auditoría unitaria del albarán de compra entre Datom y Wingest (RF-8d)"
status: closed
updated: 2026-11-07
rf: RF-8d
---

# Feature: purchase-audit-single-purchase-note

## Objective

Auditar el albarán de compra que Datom tiene contra el albarán de compra que
Wingest tiene, y devolver la lista de discrepancias detectadas.

- **Alcance unitario** (el único de esta feature):
  `POST /api/purchase-notes/audit` — el cuerpo es el payload **completo** de un
  albarán de compra tal como Datom lo tiene.

La auditoría compara **columnas físicas**, no agregados de dominio: el lado
esperado se construye con las mismas reglas de escritura (`toEntity`) y el
lado real se lee de la fila persistida tal cual. El conjunto comparable es el
conjunto de columnas de `albfaccp` y `albfaclp` **cuyo valor tiene origen en el
payload de Datom**.

Decisión de arquitectura: **[ADR-045](../../docs/architecture/adr/ADR-045-auditoria-consistencia-albaran-compra-wingest.md)**.

## Problem

- **No hay ningún requisito que cubra esta auditoría.** `SPEC.md` declara
  `RF-8` (sincronización), `RF-8b` (validación de borrado) y `RF-8c`
  (borrado). Ninguno confronta el albarán de Datom contra el de Wingest campo a
  campo. `RF-8d` es el requisito nuevo que introduce esta feature.
- **El bridge es sin estado** (ADR-001): no guarda nada de Datom. Lo que sabe
  de "Datom" es exactamente el payload que Datom envía. Por eso el endpoint
  unitario **recibe el payload**: sin él no hay contra qué comparar.
- **`sales/` ya resolvió el problema para el albarán de venta** (RF-7d,
  ADR-040) con un motor de auditoría propio: vocabulario de discrepancias,
  contrato de instantánea, comparador puro, adaptador de sólo lectura y dos
  endpoints (unitario y por lotes).
- **El motor de `sales/` no es reutilizable tal cual**: su vocabulario
  (`DiscrepancyCode`, `DiscrepancyScope`, `DiscrepancySeverity`), su contrato
  de instantánea (`SalesNoteAuditSnapshot`, `SalesNoteLineAuditSnapshot`,
  `SalesNoteAuditColumn`, `AuditColumnKind`) y su comparador
  (`SalesNoteSnapshotComparator`) viven **dentro** de `sales/note/`. Con un
  segundo consumidor, mantener dos vocabularios y dos comparadores es
  duplicación (AGENTS.md §10).

### Dos trampas de vocabulario

- `WingestPurchaseNoteGateway` habla de **borrado en cascada** (ADR-044), no
  de auditoría.
- "Reconciliación" en la SPEC significa **punteo**.

⇒ La terminología de esta feature es **audit / consistency audit**, nunca
"reconcile".

## Why

- Datom necesita saber si el ERP externo diverge del dato que él cree haber
  enviado: sin esa señal, una divergencia sólo aparece cuando alguien concilia
  a mano o cuando el ERP falla en silencio.
- La auditoría es **de sólo lectura**: no escribe en Wingest, no altera
  contadores (`IDCOMPRA`, `IDLINEA`) y no toca el estado de facturación.
- El informe de discrepancias es un **éxito**, no un fallo: quien llama quiere
  la lista. Por eso el endpoint responde **200** aunque haya discrepancias, y
  sólo 400/422 cuando el payload es inválido.
- Un segundo consumidor del motor de auditoría justifica **extraerlo a
  `shared/`**: el vocabulario cerrado de discrepancias y el comparador puro son
  conocimiento de negocio transversal, no de un ERP ni de un módulo.

## Scope

**Dentro:**

- `shared/application/audit/`: **motor de auditoría compartido** —
  vocabulario cerrado de discrepancias (`AuditDiscrepancyCode`,
  `AuditDiscrepancyScope`, `AuditDiscrepancySeverity`), contrato de
  instantánea (`AuditSnapshot`, `AuditLineSnapshot`, `AuditColumn`,
  `AuditColumnKind`), resultado (`AuditDiscrepancy`) y comparador puro
  (`AuditSnapshotComparator`).
- `sales/`: **migración** al motor compartido (los tipos locales se borran y
  los módulos usan los de `shared/`). El contrato HTTP de `sales` **no
  cambia**: mismos nombres de campo, mismos valores de enumeración.
- `purchase/application/`: comando de entrada (`AuditPurchaseNoteCommand`,
  `AuditPurchaseNoteLineCommand`), mapper de aplicación
  (`PurchaseNoteCommandMapper`), DTO del informe (`PurchaseNoteAuditReport`,
  `Discrepancy`), puerto de auditoría (`ErpPurchaseNoteAuditGateway`),
  componente de auditoría (`PurchaseNoteAuditor`) y caso de uso
  (`AuditPurchaseNoteUseCase`).
- `purchase/infrastructure/erp/wingest/`: adaptador de sólo lectura
  (`WingestPurchaseNoteAuditGateway`) y productor de instantáneas
  (`PurchaseNoteAuditSnapshotMapper`).
- `purchase/infrastructure/http/`: `AuditPurchaseNoteRequest`,
  `AuditPurchaseNoteLineRequest` y `PurchaseNoteAuditController` con
  `POST /api/purchase-notes/audit` y su contrato Swagger.
- `purchase/infrastructure/config/`: `PurchaseNoteAuditConfiguration`.
- Tests: unitarios del comparador compartido, unitarios del caso de uso de
  `purchase`, test del productor de instantáneas y slice `@WebMvcTest` del
  controlador.
- Docs: ADR-045, `RF-8d` en `SPEC.md`, `AGENTS.md` §7, índice `odd/README.md`.

**Fuera:**

- **No** se implementa el alcance por lotes (`/audit/batch`): es una feature
  posterior y no está en el encargo.
- **No** se compara el agregado de dominio rehidratado (ver ADR-045 §3).
- **No** se compara `EJEFAC` ni `NUMFAC` por igualdad (ADR-025): los pone
  Wingest al facturar.
- **No** se amplía el conjunto comparable con columnas cuyo valor no tiene
  origen en el payload de Datom (ver §"Conjunto comparable").
- **No** se toca `RF-8`, `RF-8b`, `RF-8c` ni los endpoints de sincronización y
  borrado (salvo la extracción DRY del mapper de comando).
- **No** se introduce `Result<T,E>` en `purchase`: el informe de discrepancias
  es un dato, no un error.
- **No** se toca el esquema de Wingest ni el de Datom.

## Constraints

- Clean Architecture estricta: `domain` sin Spring ni JPA; la capa
  `application` no referencia `infrastructure` (guard
  `ApplicationLayerDependencyTest` de `purchase` y de `shared`).
- El puerto nuevo se llama `Erp<Capability>Gateway` y el adaptador
  `Wingest<Capability>Gateway` (`erp-gateway-naming`), con
  `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`.
- TDD estricto: un test por comportamiento, RED → GREEN → REFACTOR.
- Sin Lombok; DTOs y VOs como `record`; inyección por constructor; código,
  identificadores, comentarios y nombres de test en inglés; sin Javadoc.
- La clave natural de la nota es `(CAN, EJEALB, NUMALB)`; el ejercicio se
  almacena en **dos dígitos** (`PurchaseNoteIdentificationMapper.toStoredExercise`,
  ADR-037); `SERFAC` es un **atributo**, nunca identidad (ADR-038/039).
- El canal es `CAN = "B"` (`PurchaseNoteDefaults.CHANNEL`).
- Swagger obligatorio en todo endpoint (`swagger-contracts`).
- `JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`
  (Java 25); los goals con `-pl` resuelven los hermanos desde el repositorio
  local, por lo que se usa `-am` (reactor) en lugar de `-pl` aislado.

## Diseño

### 1. Motor de auditoría compartido (`shared/application/audit/`)

| Tipo | Forma | Rol |
|---|---|---|
| `AuditDiscrepancyCode` | enum | Vocabulario cerrado: `NOTE_MISSING_IN_ERP`, `NOTE_UNEXPECTED_IN_ERP`, `LINE_MISSING_IN_ERP`, `LINE_UNEXPECTED_IN_ERP`, `HEADER_FIELD_MISMATCH`, `LINE_FIELD_MISMATCH` |
| `AuditDiscrepancyScope` | enum | `HEADER`, `LINE` |
| `AuditDiscrepancySeverity` | enum | `ERROR`, `WARNING` |
| `AuditColumnKind` | enum | `EXACT`, `TRUNCATABLE` |
| `AuditColumn` | record | `(String value, AuditColumnKind kind)` — una columna comparable y su política de severidad |
| `AuditLineSnapshot` | record | `(int lineNumber, Map<String, AuditColumn> columns)` |
| `AuditSnapshot` | record | `(String documentKey, Map<String, AuditColumn> columns, List<AuditLineSnapshot> lines)` |
| `AuditDiscrepancy` | record | `(String documentKey, AuditDiscrepancyScope scope, Integer lineNumber, AuditDiscrepancyCode code, String field, String expectedValue, String actualValue, AuditDiscrepancySeverity severity)` |
| `AuditSnapshotComparator` | clase final | `static List<AuditDiscrepancy> compare(AuditSnapshot expected, AuditSnapshot actual)` |

El comparador es **agnóstico de ERP**: no conoce ningún nombre de columna.
Empareja líneas por `lineNumber` y nombra la columna de línea como
`lines[<n>].<COLUMN>`. Traduce `AuditColumnKind` a severidad: `EXACT` →
`ERROR`, `TRUNCATABLE` → `WARNING`. Una columna **ausente** en el lado real es
`ERROR` en cualquier caso (ausencia estructural, no artefacto de truncado).

### 2. Migración de `sales/`

`sales/` borra `DiscrepancyCode`, `DiscrepancyScope`, `DiscrepancySeverity`,
`SalesNoteAuditSnapshot`, `SalesNoteLineAuditSnapshot`,
`SalesNoteAuditColumn`, `AuditColumnKind` y `SalesNoteSnapshotComparator`, y
usa los tipos de `shared/application/audit/`. `SalesNoteDiscrepancyDto` y
`SalesNoteAuditResultDto` **se mantienen** (son el contrato HTTP de `sales`):
sus componentes `scope`, `code` y `severity` pasan a ser los enumerados
compartidos. **El JSON no cambia**: mismos nombres de campo y mismos valores
de enumeración.

### 3. Conjunto comparable (`purchase`)

Sólo se comparan las columnas **cuyo valor tiene origen en el payload de
Datom**. Las columnas que el bridge escribe con una constante, las que escribe
Wingest o las técnicas quedan fuera.

**Cabecera (`albfaccp`)** — 6 columnas:

| Columna | Origen | Tipo | `kind` |
|---|---|---|---|
| `CODPRO` | payload `providerCode` | `int` | `EXACT` |
| `FORPAG` | payload `paymentMethodCode` | texto | `EXACT` |
| `FECALB` | payload `issueDate` | fecha (`LocalDate`) | `EXACT` |
| `IMPBAS1` | payload `taxableBase` | importe (escala 6) | `EXACT` |
| `IMPIVA1` | payload `vatAmount` | importe (escala 6) | `EXACT` |
| `TOTFAC` | payload `totalAmount` | importe (escala 6) | `EXACT` |

**Línea (`albfaclp`)** — 8 columnas:

| Columna | Origen | Tipo | `kind` |
|---|---|---|---|
| `NUMLIN` | payload `lineNumber` | `int` | `EXACT` |
| `CODART` | payload `productCode` | texto | `EXACT` |
| `DESMOD` | payload `description` | texto (tope 100) | `TRUNCATABLE` |
| `CANPED` | payload `quantity` | cantidad (escala 6) | `EXACT` |
| `CANSER` | payload `quantity` | cantidad (escala 6) | `EXACT` |
| `PRE` | payload `unitPrice` | importe (escala 6) | `EXACT` |
| `PRECOS` | payload `unitPrice` | importe (escala 6) | `EXACT` |
| `SUBTOT` | payload `subtotal` | importe (escala 6) | `EXACT` |

**Exclusiones y su razón:**

| Columna | Razón de la exclusión |
|---|---|
| `CAN`, `EJEALB`, `NUMALB` (cabecera y línea) | Identidad de la fila: son la clave de la búsqueda, no un dato a comparar |
| `SERFAC` | Constante del bridge (`SERFAC_MAIN = 1`): no tiene origen en el payload |
| `EJEFAC`, `NUMFAC` | Estado de facturación: los pone Wingest al facturar (ADR-025) |
| `CODUSU`, `COMUNICA`, `SEMANA`, `idcompra` | Columnas de auditoría del ERP: las escribe el bridge o Wingest, no Datom |
| `FECPED` | Copia derivada de `FECALB` que el ERP puede tocar: no tiene origen independiente |
| `TANDTO` | Constante del bridge (descuento 0): el dominio no transporta descuento |
| `TIPIVAART` | Constante del bridge (categoría de IVA vacía): la asigna Wingest |
| `CODALM` | Constante del bridge (almacén vacío): la asigna Wingest |
| `IDLINEA`, `IDRECNO` | Identificadores técnicos (ADR-026/ADR-029): nunca son clave ni dato comparable |

`NUMLIN` **sí** se compara: es el número de línea del payload, y es la clave de
emparejamiento. `IDLINEA` e `IDRECNO` **no**.

### 4. Normalización simétrica

Un **único productor**, `PurchaseNoteAuditSnapshotMapper.toSnapshot(entity,
lines)`, construye la instantánea **tanto del lado esperado como del real**:

- **Lado esperado**: se construye la entidad con los escritores existentes —
  `PurchaseNoteEntityMapper.toEntity(note, idCompraDummy)` y
  `PurchaseNoteLineEntityMapper.toEntity(line, note, idlineaDummy)` — y se
  pasa por el mismo productor. Las reglas de truncado, escala y redondeo son
  **las del camino de escritura real**, así que una nota sincronizada por el
  bridge se audita con **cero** discrepancias.
- **Lado real**: la fila persistida tal cual, sin rehidratar el agregado.

Los valores se normalizan **en el productor** (importes a escala 6,
cantidades a escala 6, fechas como `LocalDate`, texto crudo) y el comparador
sólo aplica `strip()`, porque SQL Server rellena con espacios las columnas
`char(n)`.

La clave de documento es **`%02d/%06d`** con el ejercicio **almacenado** (dos
dígitos, ADR-037), p. ej. `26/000100`. La construye **el adaptador**: ni el
auditor ni el comparador la construyen nunca.

### 5. Capa de aplicación (`purchase/application/`)

- `AuditPurchaseNoteCommand` (+ `AuditPurchaseNoteLineCommand`): el payload
  completo del albarán. El canal **no** viaja en el contrato público: el
  comando lo normaliza al valor por defecto, igual que `SyncPurchaseNoteCommand`.
- `PurchaseNoteCommandMapper` (`application/mapper/`): traduce el comando al
  agregado `PurchaseNote`. **Extracción DRY**: `SyncPurchaseNoteUseCase`
  delegará en él su conversión privada actual, sin cambiar un solo
  comportamiento.
  - El **sync** construye el agregado con la factoría validada
    (`PurchaseNote.create`), que rechaza una base que no cuadra con sus líneas.
  - La **auditoría** construye el agregado con el **constructor de bypass**
    (`new PurchaseNote(...)`, ADR-007): una base que no cuadra con sus líneas
    es una **discrepancia que hay que informar**, no un payload que hay que
    rechazar. Los VOs de importe y cantidad sí se construyen con sus
    factorías validadas: un importe ausente o un número de línea inválido sí
    son un payload malformado.
- `ErpPurchaseNoteAuditGateway` (`application/ports/`): puerto **dedicado**
  (no se extiende `ErpPurchaseNoteGateway`). Dos operaciones:
  `expectedSnapshot(PurchaseNote note)` y
  `findSnapshot(Exercise exercise, PurchaseNoteNumber number)`.
  La construcción del lado esperado vive en el **adaptador**, porque las reglas
  de escritura son del ERP, no de la capa de aplicación.
- `PurchaseNoteAuditor` (`application/usecase/`): el único sitio que sabe
  auditar una nota. Si la nota no está en el ERP devuelve el informe con
  `NOTE_MISSING_IN_ERP` (`ERROR`); si está, compara las dos instantáneas.
- `AuditPurchaseNoteUseCase` (`application/usecase/`): mapea el comando y
  delega en el auditor.
- `PurchaseNoteAuditReport` y `Discrepancy` (`application/dto/`): el informe
  y la discrepancia, con `@Schema`.

### 6. Infraestructura (`purchase/infrastructure/`)

- `WingestPurchaseNoteAuditGateway`: `@Component`,
  `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`,
  `@Transactional(readOnly = true)` en **todas** sus operaciones. **No**
  inyecta `WingestCounterService`: la auditoría no reserva contadores, y los
  identificadores técnicos se rellenan con valores de relleno (`0` / `0L`).
  La consulta es por clave natural
  (`findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, toStoredExercise(exercise),
  number)`) y las líneas se leen ordenadas por `NUMLIN`
  (`findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc`).
- `PurchaseNoteAuditSnapshotMapper`: el productor único de instantáneas.
- `PurchaseNoteAuditConfiguration`: beans del auditor y del caso de uso,
  `@ConditionalOnBean(ErpPurchaseNoteAuditGateway.class)`, para que un
  despliegue sin el adaptador de auditoría siga arrancando.

### 7. Capa HTTP (`purchase/infrastructure/http/`)

- `POST /api/purchase-notes/audit`, cuerpo `AuditPurchaseNoteRequest`.
- **200** con el `PurchaseNoteAuditReport` **aunque haya discrepancias**.
- **400** / **422** sólo si el payload está malformado (ejercicio o número
  inválidos, importes ausentes, número de línea inválido). El cuerpo del
  error es `{error, message}`, igual que el resto de endpoints del módulo.
- **No** hay 404: una nota ausente del ERP es un **informe**
  (`NOTE_MISSING_IN_ERP`), no un error HTTP.

## Tasks

- [x] **T1 — Motor de auditoría compartido** (`shared/application/audit/`)
  - [x] T1.1 Vocabulario cerrado: `AuditDiscrepancyCode`,
        `AuditDiscrepancyScope`, `AuditDiscrepancySeverity`
  - [x] T1.2 Contrato de instantánea: `AuditSnapshot`, `AuditLineSnapshot`,
        `AuditColumn`, `AuditColumnKind`
  - [x] T1.3 Resultado: `AuditDiscrepancy`
  - [x] T1.4 Comparador puro `AuditSnapshotComparator` (agnóstico de ERP)
  - [x] T1.5 Test unitario exhaustivo del comparador

- [x] **T2 — Migración de `sales/`** al motor compartido
  - [x] T2.1 Borrar los tipos locales duplicados
  - [x] T2.2 Adaptar productor, adaptador, auditor, casos de uso y DTOs
  - [x] T2.3 **El contrato HTTP de `sales` no cambia**: mismos campos, mismos
        valores de enumeración
  - [x] T2.4 La suite de `sales` sigue en verde

- [x] **T3 — Capa de aplicación de `purchase/`**
  - [x] T3.1 `AuditPurchaseNoteCommand` + `AuditPurchaseNoteLineCommand`
  - [x] T3.2 `PurchaseNoteCommandMapper` (extracción DRY del sync)
  - [x] T3.3 `ErpPurchaseNoteAuditGateway` (puerto dedicado de sólo lectura)
  - [x] T3.4 `PurchaseNoteAuditor` + `AuditPurchaseNoteUseCase`
  - [x] T3.5 `PurchaseNoteAuditReport` + `Discrepancy`
  - [x] T3.6 Test unitario del motor de auditoría

- [x] **T4 — Infraestructura de `purchase/`**
  - [x] T4.1 `PurchaseNoteAuditSnapshotMapper` (productor único, 6 + 8
        columnas)
  - [x] T4.2 `WingestPurchaseNoteAuditGateway` (sólo lectura, sin contadores)
  - [x] T4.3 `PurchaseNoteAuditConfiguration`
  - [x] T4.4 Test del productor de instantáneas

- [x] **T5 — Capa HTTP de `purchase/`**
  - [x] T5.1 `AuditPurchaseNoteRequest` + `AuditPurchaseNoteLineRequest`
  - [x] T5.2 `PurchaseNoteAuditController` con `@Tag`, `@Operation`,
        `@ApiResponses` y esquema 200 explícito
  - [x] T5.3 Slice `@WebMvcTest`

- [x] **T6 — Documentación**
  - [x] T6.1 ADR-045
  - [x] T6.2 `RF-8d` en `SPEC.md`
  - [x] T6.3 `AGENTS.md` §7: fila ADR-045
  - [x] T6.4 `odd/README.md`: fila del índice

## Acceptance criteria

1. `POST /api/purchase-notes/audit` con el payload completo del albarán
   devuelve **200** con un informe de discrepancias.
2. Un albarán presente en Datom y **ausente** en Wingest produce
   `NOTE_MISSING_IN_ERP` con severidad `ERROR`.
3. Un albarán presente en ambos con columnas de cabecera distintas produce un
   `HEADER_FIELD_MISMATCH` **por columna**, con `field`, `expectedValue` y
   `actualValue`.
4. Las líneas se emparejan por `NUMLIN`: una línea de Datom ausente en
   Wingest produce `LINE_MISSING_IN_ERP`; una línea de Wingest que Datom no
   envió produce `LINE_UNEXPECTED_IN_ERP`; y una línea emparejada con columnas
   distintas produce `LINE_FIELD_MISMATCH`.
5. `IDLINEA` e `IDRECNO` **nunca** aparecen como `field` ni como clave de
   emparejamiento.
6. Un payload inválido devuelve **400** o **422** y **no** se consulta el ERP.
7. Sólo se comparan columnas del conjunto comparable (6 de cabecera, 8 de
   línea): ninguna columna de sólo escritura aparece en el informe.
8. La auditoría **no escribe** en Wingest: no toca contadores, ni el estado
   de facturación, ni las filas.
9. El motor de auditoría vive **una sola vez**, en `shared/`, y tanto `sales`
   como `purchase` lo usan.

## Applicable checks

| Check | Alcance | Cuándo |
|---|---|---|
| `./mvnw clean test -pl purchase -am` | Unitarios + slice de `purchase` y `shared` (sin Docker) | T1..T5 |
| `./mvnw clean test -pl sales -am` | La migración de `sales` no rompe nada | T2 |
| `./mvnw clean test -pl app -am` | Contexto único de `app` (wiring) | T6 |
| Guard `ApplicationLayerDependencyTest` | `purchase` y `shared` | T1, T3 |

## Progress

- **Exploración** hecha en el orquestador (sólo lectura): mapa de
  `sales/note/` (motor de RF-7d), mapa de `purchase/` (dominio, aplicación,
  `albfaccp`/`albfaclp`, gateway, configuración y estilo de slice test), y
  contraste con ADR-001/008/018/023/025/026/029/037/038/039/040.
- **Ruta de implementación**: **delegated direct** — un escritor para el motor
  compartido y la migración de `sales`, otro para `purchase`, y la
  documentación escrita desde el orquestador.
- **Decisión de diseño**: el motor de auditoría se **extrae a `shared/`** en
  lugar de duplicarse en `purchase/`. El saber es de dos módulos: el
  vocabulario cerrado y el comparador puro (AGENTS.md §10, DRY).

- **T1 y T2 implementadas** (2026-11-07), ruta delegada (**delegated
  direct**). Nueve ficheros nuevos en `shared/application/audit/` (el motor) y
  su test unitario; ocho ficheros de `sales/` **borrados** (los duplicados) y
  ocho modificados para consumir el motor compartido. El contrato HTTP de
  `sales` **no cambia**: mismos nombres de campo y mismos valores de
  enumeración.

- **T3, T4 y T5 implementadas** (2026-11-07), ruta delegada (**delegated
  direct**). Doce ficheros nuevos en `purchase/` (comando, mapper, puerto,
  auditor, caso de uso, DTOs del informe, productor de instantáneas, adaptador,
  cableado, DTOs web y controlador) y uno modificado (`SyncPurchaseNoteUseCase`
  delega su conversión en el mapper compartido). Cuatro tests nuevos.

  **Línea base**: `purchase` con **110** casos en verde. **GREEN**: **145**
  casos en verde (`110` → `145`, +35: 10 del caso de uso, 9 del productor de
  instantáneas, 6 del adaptador y 10 del slice HTTP). `shared` con **990**
  casos (972 → 990, +18 del comparador compartido). `sales` con **774**
  casos. `app` con **23** casos.

  **Verificación observada** (2026-11-07):

  ```
  $ ./mvnw clean test -pl purchase -am
  [INFO] Tests run: 47, Failures: 0, Errors: 0, Skipped: 0     (test-support)
  [INFO] Tests run: 990, Failures: 0, Errors: 0, Skipped: 0    (shared)
  [INFO] Tests run: 145, Failures: 0, Errors: 0, Skipped: 0    (purchase)
  [INFO] BUILD SUCCESS

  $ ./mvnw clean test
  [INFO] ERP Bridge Parent .................................. SUCCESS
  [INFO] ERP Bridge Test Support ............................ SUCCESS
  [INFO] ERP Bridge Shared .................................. SUCCESS
  [INFO] ERP Bridge Customer ................................ SUCCESS
  [INFO] ERP Bridge Provider ................................ SUCCESS
  [INFO] ERP Bridge Catalog ................................. SUCCESS
  [INFO] ERP Bridge Sales ................................... SUCCESS
  [INFO] ERP Bridge App ..................................... SUCCESS
  [INFO] ERP Bridge Purchase ................................ SUCCESS
  [INFO] BUILD SUCCESS
  ```

- **Corrección del propio documento**: la tabla del conjunto comparable
  listaba **8** columnas de línea y el texto decía 9. Implementadas las 8 de
  la tabla (`NUMLIN`, `CODART`, `DESMOD`, `CANPED`, `CANSER`, `PRE`,
  `PRECOS`, `SUBTOT`); corregido el texto del documento, la tarea T4.1 y el
  criterio de aceptación 7.

- **Límite conocido**: la auditoría de compra **no** tiene IT contra SQL
  Server real en esta feature. El camino de lectura está cubierto por tests
  unitarios con los repositorios mockeados (`WingestPurchaseNoteAuditGatewayTest`).
  La IT de ida y vuelta (una nota escrita por el bridge auditada con cero
  discrepancias) es el siguiente paso natural, y es la que demostraría en
  SQL Server real la simetría de la normalización.

## Next step

Feature **cerrada** (`status: closed`): T1..T6 implementadas y verificadas —
145 casos en `purchase`, 990 en `shared`, 774 en `sales` y 23 en `app`, todos
en verde, sin commits (la regla de este encargo deja los cambios verificados
en el working tree).

Queda pendiente la **revisión del owner** de la feature, y el paso natural
siguiente: la IT de ida y vuelta contra SQL Server real.
