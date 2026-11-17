# ADR-045: La auditoría de consistencia del albarán de compra entre Datom y Wingest

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-07 |
| **Alcance** | `shared/`: **motor de auditoría compartido** en `shared/application/audit/` (vocabulario cerrado de discrepancias, contrato de instantánea, resultado y comparador puro). `sales/`: **migración** al motor compartido, sin cambio de contrato HTTP. `purchase/`: comando de entrada (`AuditPurchaseNoteCommand`), mapper de aplicación (`PurchaseNoteCommandMapper`), puerto de auditoría (`ErpPurchaseNoteAuditGateway`), auditor (`PurchaseNoteAuditor`), caso de uso (`AuditPurchaseNoteUseCase`), DTO del informe (`PurchaseNoteAuditReport`, `Discrepancy`), productor de instantáneas (`PurchaseNoteAuditSnapshotMapper`), adaptador Wingest de **sólo lectura** (`WingestPurchaseNoteAuditGateway`), cableado (`PurchaseNoteAuditConfiguration`) y el endpoint `POST /api/purchase-notes/audit`. `customer/`, `provider/`, `catalog/` y `app/`: sin cambios de producción. |
| **Modifica** | No modifica ADR-001 a ADR-044. **Aplica** ADR-001 (el bridge es sin estado: lo que sabe de Datom es el payload que Datom envía), ADR-002 §5 (Clean Architecture), ADR-005/ADR-023 (un saber consumido por dos módulos vive en `shared/`, en la capa de aplicación), ADR-008/ADR-018 (nombre del puerto y del adaptador, selector global `erp.adapter`), ADR-009 (truncado: el lado esperado se compara ya truncado), ADR-025 (`EJEFAC`/`NUMFAC` nunca se comparan por igualdad), ADR-026 (`IDCOMPRA` e `IDLINEA` son secuencias técnicas de Wingest), ADR-029 (el emparejamiento de líneas es por `NUMLIN`), ADR-037/038/039 (el ejercicio se almacena en dos dígitos; la clave natural es `(CAN, EJEALB, NUMALB)`; `SERFAC` es un atributo, nunca identidad) y ADR-040 (la gemela de esta ADR en `sales/`). |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2 (puente sin estado); [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) (saber compartido por dos módulos → `shared/`); [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md) (la capa de aplicación no importa `infrastructure`); [ADR-025](./ADR-025-estado-facturacion-albaranes-wingest.md) §2 (el estado de facturación lo pone Wingest); [ADR-026](./ADR-026-dualidad-contadores-wingest.md) (`IDCOMPRA` no es un contador de dominio); [ADR-029](./ADR-029-reserva-bloque-idlinea-reconciliacion-lineas-albaran.md) (el emparejamiento por `NUMLIN`); [ADR-037](./ADR-037-notacion-ejercicio-fiscal-wingest.md) (el ejercicio en dos dígitos); [ADR-040](./ADR-040-auditoria-consistencia-albaran-venta-wingest.md) (la gemela de esta ADR en `sales/`); |
| **Enmiendas** | §6 E1 — el motor compartido es vendor-neutral y la columna comparada se nombra con clave semántica (`AuditColumnKey`), no con el nombre de la columna física. |
| **Tracking** | [`odd/tasks/purchase-audit-single-purchase-note.md`](../../../odd/tasks/purchase-audit-single-purchase-note.md) |
| **Nota (2026-11-09)** | El comando de entrada `AuditPurchaseNoteCommand` que nombra el §Alcance fue **unificado** después con su gemelo de sincronización en el command canónico `PurchaseNoteCommand` (auditoría SOLID & DRY, TASK-07); la política de construcción del agregado (`VALIDATED` / `BYPASS`) sustituye a la duplicación de tipos. Ver [ADR-007](./ADR-007-two-path-vo-construction.md) §7. |
| **Nota (2026-11-17)** | El command canónico `PurchaseNoteCommand` y el mapper `PurchaseNoteCommandMapper` que nombra el §Alcance fueron **eliminados** por [ADR-067](./ADR-067-payload-canonico-albaran-compra-dto-unico.md): el payload canónico del albarán de compra es ahora el DTO único `PurchaseNoteDto` (`purchase/application/dto/`), que es a la vez el cuerpo de la petición y el de la respuesta rehidratada. La doble vía de construcción sigue expresándose igual, con `PurchaseNoteDtoMapper.Construction { VALIDATED, BYPASS }` (ADR-007 §7), y el caso de uso de auditoría sigue usando `BYPASS` (§2.10). |

---

## 1. Contexto

### 1.1 El hueco del requisito

La especificación del módulo de compras declara tres requisitos:

| Requisito | Qué es | Estado |
|---|---|---|
| `RF-8` (`docs/requirements/SPEC.md:357-367`) | *Purchase Delivery Note Synchronization*: crear o actualizar el albarán de compra en el ERP externo | Implementado |
| `RF-8b` (`SPEC.md:369-379`) | *Validate Purchase Delivery Note Deletion in External ERP*: comprobar si el albarán está facturado antes de borrarlo | Implementado dentro de `DeletePurchaseNoteUseCase` |
| `RF-8c` (`SPEC.md:381-390`) | *Delete Purchase Delivery Note in External ERP*: borrar el albarán de compra | Implementado (ADR-044) |

Ninguno confronta el albarán de Datom contra el de Wingest **campo a campo**.
`RF-8b` se le parece —comprueba el estado de un albarán en Wingest— pero su
objeto es la **borrabilidad**, no la **consistencia**. Por eso la auditoría
necesita un requisito propio: **`RF-8d` — Purchase Delivery Note Consistency
Audit**.

### 1.2 El puente no guarda estado de Datom

El bridge es **sin estado** (ADR-001): no persiste nada de Datom. Lo único
que sabe de "Datom" es el payload que Datom envía en cada llamada. De ahí se
sigue la forma del contrato:

- El endpoint **no** puede ser `POST /api/purchase-notes/{exercise}/{number}/audit`:
  sin el payload no hay contra qué comparar. Tal endpoint sólo podría
  comprobar existencia y estado de facturación —que es exactamente `RF-8b`,
  ya implementado— y por tanto no aportaría nada.
- El endpoint unitario recibe, por tanto, el **payload completo** del albarán
  de compra en el cuerpo.

### 1.3 El motor ya existe, pero es de un solo módulo

`sales/` ya resolvió este problema para el albarán de venta (`RF-7d`,
ADR-040) con un motor de auditoría propio: un vocabulario cerrado de
discrepancias, un contrato de instantánea, un comparador puro, un adaptador de
sólo lectura y dos endpoints.

Ese motor **no es reutilizable tal cual**: todo él vive dentro de
`sales/note/`:

| Tipo duplicable | Ubicación actual en `sales/` |
|---|---|
| `DiscrepancyCode`, `DiscrepancyScope`, `DiscrepancySeverity` | `sales/note/application/dto/` |
| `SalesNoteAuditSnapshot`, `SalesNoteLineAuditSnapshot`, `SalesNoteAuditColumn`, `AuditColumnKind` | `sales/note/application/usecase/` |
| `SalesNoteSnapshotComparator` | `sales/note/application/usecase/` |

Con un segundo consumidor del mismo saber, mantener dos vocabularios y dos
comparadores es duplicación de conocimiento de negocio (AGENTS.md §10). El
saber —qué es una discrepancia, cómo se comparan dos instantáneas— **no
pertenece a un ERP ni a un módulo**: pertenece al bridge.

### 1.4 El techo de relectura del módulo de compras

El módulo de compras no tiene rehidratación de producción (a diferencia de
`sales/`, ADR-035): `PurchaseNoteLineEntityMapper.toDomain(...)` existe, pero
el camino de lectura del bridge es el de la propia fila. El techo aquí es
**otro**: el conjunto de columnas de `albfaccp` (20) y de `albfaclp` (17)
mapped es mayor que el conjunto de columnas cuyo valor **tiene origen en el
payload de Datom**. Comparar el resto produciría falsos positivos
sistemáticos, porque son columnas que escribe el bridge con una constante o
que escribe Wingest.

---

## 2. Decisión

### 2.1 El motor de auditoría vive en `shared/`, una sola vez

El motor se **extrae** a `shared/application/audit/` y ambos módulos lo usan:

| Tipo | Forma | Rol |
|---|---|---|
| `AuditDiscrepancyCode` | enum | Vocabulario cerrado: `NOTE_MISSING_IN_ERP`, `NOTE_UNEXPECTED_IN_ERP`, `LINE_MISSING_IN_ERP`, `LINE_UNEXPECTED_IN_ERP`, `HEADER_FIELD_MISMATCH`, `LINE_FIELD_MISMATCH` |
| `AuditDiscrepancyScope` | enum | `HEADER`, `LINE` |
| `AuditDiscrepancySeverity` | enum | `ERROR`, `WARNING` |
| `AuditColumnKind` | enum | `EXACT`, `TRUNCATABLE` |
| `AuditColumn` | record | `(String value, AuditColumnKind kind)` |
| `AuditLineSnapshot` | record | `(int lineNumber, Map<AuditColumnKey, AuditColumn> columns)` |
| `AuditSnapshot` | record | `(String documentKey, Map<AuditColumnKey, AuditColumn> columns, List<AuditLineSnapshot> lines)` |
| `AuditDiscrepancy` | record | `(documentKey, scope, lineNumber, code, field, expectedValue, actualValue, severity)` |
| `AuditSnapshotComparator` | clase final | `static List<AuditDiscrepancy> compare(AuditSnapshot expected, AuditSnapshot actual)` |

> **Enmendado por §6.1 (E1):** los mapas de columnas del motor son
> `Map<AuditColumnKey, AuditColumn>` (no `Map<String, AuditColumn>`) y el
> `AuditDiscrepancy.field` es un `AuditColumnKey` (no un `String` con el
> nombre de la columna física). El enum `AuditColumnKey` es vendor-neutral:
> no menciona ningún nombre de columna de ningún ERP.

El motor es **agnóstico de ERP**: no conoce ningún nombre de columna de
Wingest. Empareja líneas por número de línea y nombra la columna de línea
como `lines[<n>].<CLAVE>`, donde `<CLAVE>` es la clave semántica
(`AuditColumnKey`).

La capa de aplicación de `shared/` **no importa nada de Spring ni de
Swagger**: los tipos son Java puro. La consequence es que los enumerados
compartidos **no** llevan anotaciones `@Schema`; la documentación de cada
constante queda en el DTO del módulo (`@Schema` a nivel de componente), que es
donde vive el contrato HTTP de cada módulo.

### 2.2 `sales/` se migra al motor compartido

Los ocho tipos duplicados de `sales/` **se borran** y `sales/` usa los de
`shared/`. `SalesNoteDiscrepancyDto` y `SalesNoteAuditResultDto` **se
mantienen**: son el contrato HTTP de `sales`, y sus componentes `scope`,
`code` y `severity` pasan a ser los enumerados compartidos.

**El contrato HTTP de `sales` no cambia**: mismos nombres de campo, mismos
valores de enumeración, mismo cuerpo JSON. `SalesNoteDiscrepancyDto.from(AuditDiscrepancy)`
es la costura que evita que el motor compartido se filtre al transporte.

### 2.3 El puerto de auditoría es dedicado

`purchase/` declara un puerto **nuevo y dedicado**, `ErpPurchaseNoteAuditGateway`
(`purchase/application/ports/`), y **no** extiende `ErpPurchaseNoteGateway`
(ADR-008): una capacidad de diagnóstico de sólo lectura no engorda el puerto
CRUD. Sus dos operaciones:

```java
AuditSnapshot expectedSnapshot(PurchaseNote note);
Optional<AuditSnapshot> findSnapshot(Exercise exercise, PurchaseNoteNumber number);
```

La construcción del lado **esperado** vive en el **adaptador**, porque las
reglas de escritura (truncado, escala, redondeo) son del ERP y no de la capa
de aplicación.

### 2.4 La comparación es de columnas físicas, con normalización simétrica

La auditoría **no** compara agregados de dominio rehidratados: compara
**columnas físicas proyectadas**. Un **único productor**,
`PurchaseNoteAuditSnapshotMapper.toSnapshot(entity, lines)`, construye la
instantánea **tanto del lado esperado como del real**:

- **Lado esperado**: la entidad se construye con los escritores reales —
  `PurchaseNoteEntityMapper.toEntity(note, idCompraDummy)` y
  `PurchaseNoteLineEntityMapper.toEntity(line, note, idlineaDummy)` — y se
  pasa por el mismo productor. Las reglas de truncado, escala y redondeo son
  **las del camino de escritura real**.
- **Lado real**: la fila persistida, tal cual.

Consecuencia: **una nota sincronizada por el bridge se audita con cero
discrepancias**. La comparación sólo es exacta si ambas caras se normalizan
igual, y ése es el motivo de que el productor sea único.

La normalización ocurre **en el productor** (importes y cantidades a escala 6,
fechas como `LocalDate`, texto crudo, `null` → `"null"`). El comparador sólo
aplica `strip()`, porque SQL Server rellena con espacios las columnas
`char(n)` y el lado real viene de la base de datos mientras el esperado viene
del escritor en memoria.

### 2.5 El conjunto comparable: sólo las columnas con origen en el payload

Se comparan **las columnas cuyo valor tiene origen en el payload de Datom**.

> **Enmendado por §6.1 (E1):** este conjunto de columnas comparables **no
> cambia**; lo que cambia es **cómo se identifica** la columna en el
> informe: por clave semántica (`AuditColumnKey`), no por nombre de columna
> física. La traducción vive en el mapper de infraestructura.

**Cabecera (`albfaccp`)** — 6 columnas:

| Columna | Origen | Tipo | `kind` |
|---|---|---|---|
| `CODPRO` | `providerCode` | `int` | `EXACT` |
| `FORPAG` | `paymentMethodCode` | texto | `EXACT` |
| `FECALB` | `issueDate` | fecha (`LocalDate`) | `EXACT` |
| `IMPBAS1` | `taxableBase` | importe (escala 6) | `EXACT` |
| `IMPIVA1` | `vatAmount` | importe (escala 6) | `EXACT` |
| `TOTFAC` | `totalAmount` | importe (escala 6) | `EXACT` |

**Línea (`albfaclp`)** — 8 columnas:

| Columna | Origen | Tipo | `kind` |
|---|---|---|---|
| `NUMLIN` | `lineNumber` | `int` | `EXACT` |
| `CODART` | `productCode` | texto | `EXACT` |
| `DESMOD` | `description` | texto (tope 100) | `TRUNCATABLE` |
| `CANPED` | `quantity` | cantidad (escala 6) | `EXACT` |
| `CANSER` | `quantity` | cantidad (escala 6) | `EXACT` |
| `PRE` | `unitPrice` | importe (escala 6) | `EXACT` |
| `PRECOS` | `unitPrice` | importe (escala 6) | `EXACT` |
| `SUBTOT` | `subtotal` | importe (escala 6) | `EXACT` |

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

`NUMLIN` **sí** se compara: es el número de línea del payload y la clave de
emparejamiento. `IDLINEA` e `IDRECNO` **no**.

### 2.6 Las líneas se emparejan por `NUMLIN`

El emparejamiento de líneas es por `NUMLIN`, la misma regla que usa la
reconciliación de líneas del camino de escritura (ADR-029). De ahí salen las
tres discrepancias de línea:

| Situación | Código | Severidad |
|---|---|---|
| La línea del payload no existe en `albfaclp` | `LINE_MISSING_IN_ERP` | `ERROR` |
| La línea existe en `albfaclp` y no vino en el payload | `LINE_UNEXPECTED_IN_ERP` | `WARNING` |
| La línea está emparejada y una columna difiere | `LINE_FIELD_MISMATCH` | según la columna |

`LINE_UNEXPECTED_IN_ERP` es `WARNING` y no `ERROR` por la misma razón que
`NOTE_UNEXPECTED_IN_ERP` en ADR-040 §2.7: una línea que Datom no envió puede
ser una edición legítima en Wingest, no un error del bridge.

### 2.7 Un albarán ausente es un informe, no un error

Si el albarán no está en Wingest, el informe contiene una única discrepancia
`NOTE_MISSING_IN_ERP` (`ERROR`), con `field`, `expectedValue` y `actualValue`
nulos. **No** es un 404: el endpoint **no** tiene 404 en su contrato.

### 2.8 La severidad la decide la columna, no el módulo

La instantánea lleva el `AuditColumnKind` de cada columna y el comparador lo
traduce a severidad:

| `AuditColumnKind` | Severidad | Por qué |
|---|---|---|
| `EXACT` | `ERROR` | Una contradicción del ERP Externo |
| `TRUNCATABLE` | `WARNING` | La diferencia puede ser un artefacto del tope de longitud |

`DESMOD` es la única columna `TRUNCATABLE` del conjunto: el camino de
escritura la trunca a 100 caracteres (ADR-009), así que una divergencia ahí
puede ser un artefacto del truncado y no una contradicción.

Una columna **ausente** en el lado real es `ERROR` en cualquier caso: ausencia
estructural, no artefacto de truncado.

### 2.9 La semántica HTTP: el informe es un éxito

| Situación | Status | Cuerpo |
|---|---|---|
| Payload válido, con o sin discrepancias | **200** | `PurchaseNoteAuditReport` |
| Payload malformado (ejercicio, número, línea, importe) | **400** | `{error: "validation", message}` |
| Regla de negocio violada (p. ej. `providerCode` no positivo) | **422** | `{error: "validation", message}` |
| Token Bearer ausente o inválido | **401** | — |

Un informe con discrepancias es un informe **correcto**: quien llama quiere la
lista. Por eso el endpoint responde 200 aunque haya discrepancias, y por eso
`purchase/` **no** introduce `Result<T,E>` en este camino.

### 2.10 El agregado se construye con bypass en la auditoría

`PurchaseNote.create(...)` rechaza una base imponible que no cuadra con la
suma de sus líneas. En el **sync** esa regla es correcta: no se persiste un
documento incoherente. En la **auditoría** es exactamente lo que hay que
**informar**: una base que no cuadra es una discrepancia contra el ERP, no un
payload que hay que rechazar.

Por eso el mapper de aplicación (`PurchaseNoteCommandMapper`) construye el
agregado del sync con la factoría **validada** y el de la auditoría con el
**constructor de bypass** (ADR-007). Los value objects (importes, cantidad,
código de proveedor, forma de pago, ejercicio, número) se construyen **igual**
con sus factorías validadas en ambos caminos: un importe ausente, un código
de artículo en blanco o un número de línea inválido siguen siendo un payload
malformado.

La extracción del mapper es **conservadora**: `SyncPurchaseNoteUseCase`
delegó su conversión privada en el mapper sin cambiar un solo comportamiento,
y sus tests siguen verdes sin tocar una sola aserción.

### 2.11 La auditoría es de sólo lectura

`WingestPurchaseNoteAuditGateway` es **de sólo lectura** por construcción:

- Todas sus operaciones son `@Transactional(readOnly = true)`.
- **No** inyecta `WingestCounterService`: la auditoría **no reserva
  contadores**. `IDCOMPRA` e `IDLINEA` son columnas técnicas de sólo
  escritura (ADR-026/ADR-029) y el lado esperado usa valores de relleno
  (`0L` / `0`), que nunca se comparan.
- No emite ningún `UPDATE`, `INSERT` ni `DELETE`, y no toca el estado de
  facturación.

### 2.12 La clave de documento la construye el adaptador

La clave es **`%02d/%06d`** con el ejercicio **almacenado** (dos dígitos,
ADR-037) y el número de la nota: `26/000100`. La construye **el adaptador**,
a partir de la identidad de la fila; ni el auditor ni el comparador la
construyen nunca. Es la única forma que ambas caras de una comparación
comparten.

---

## 3. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| **Duplicar el motor de `sales/` en `purchase/`** | Dos vocabularios de discrepancias y dos comparadores para el mismo saber: duplicación de conocimiento de negocio (AGENTS.md §10). |
| **Reutilizar el motor de `sales/` tal cual desde `purchase/`** | `purchase/` no depende de `sales/` (y no debe: `sales/` no depende de `purchase/` tampoco). Un saber transversal pertenece a `shared/`, no a un módulo hermano. |
| **Comparar el agregado de dominio rehidratado** | La rehidratación es *lossy*: devolvería `null` o el valor por defecto para lo que el ERP no persiste, y produciría falsos positivos sistemáticos (ADR-040 §3). |
| **Ampliar `ErpPurchaseNoteGateway` con los métodos de auditoría** | Una capacidad de diagnóstico de sólo lectura no engorda el puerto CRUD (ADR-008). |
| **Exigir que la base imponible cuadre con las líneas también en la auditoría** | Escondaría precisamente la discrepancia que la auditoría existe para encontrar (§2.10). |
| **`POST /api/purchase-notes/{exercise}/{number}/audit`** | Sin el payload de Datom no hay contra qué comparar: sólo comprobaría existencia y facturación, que es `RF-8b` (ADR-040 §1.2). |
| **Un `404` cuando el albarán no está en el ERP** | El informe de discrepancias es un dato, no un error; el 404 convertiría una discrepancia en un fallo de transporte (§2.9). |

---

## 4. Consecuencias

### 4.1 Positivas

- El motor de auditoría existe **una sola vez**: un comparador puro, un
  vocabulario cerrado y un contrato de instantánea que ambos módulos comparten.
- El contrato HTTP de `sales` **no cambia**: la migración es interna al módulo.
- `purchase/` gana la capacidad de detectar divergencias entre Datom y
  Wingest sin escribir nunca en el ERP.
- La auditoría delega en el **camino de escritura real** para construir el
  lado esperado: una nota sincronizada por el bridge se audita con cero
  discrepancias, por construcción y no por convención.

### 4.2 Negativas y límites

- **`shared/` crece con un paquete de aplicación** (`shared/application/audit/`).
  Es el precio de no duplicar el saber, y es el mismo precio que ya pagan
  `shared/application/projection/` (ADR-023).
- Los enumerados compartidos **no** llevan `@Schema`: la documentación OpenAPI
  de cada enumerado queda a nivel de componente del DTO de cada módulo. Es
  coherente con la capa de aplicación sin framework de `shared/`.
- El **endpoint por lotes** (`/audit/batch`, que en `sales/` emite además
  `NOTE_UNEXPECTED_IN_ERP`) **no** forma parte de esta ADR: es una feature
  posterior. El código `NOTE_UNEXPECTED_IN_ERP` ya existe en el vocabulario
  compartido, precisamente para no abrir el motor otra vez cuando llegue.
- La auditoría del módulo de compras **no** tiene IT contra SQL Server real en
  esta feature: el camino de lectura está cubierto por tests unitarios con
  los repositorios mockeados. Una IT de ida y vuelta (una nota escrita por el
  bridge auditada con cero discrepancias) es el siguiente paso natural.
- `NOTE_UNEXPECTED_IN_ERP` **no** lo emite el endpoint unitario: sin un rango
  de fechas no hay forma de saber qué notas "esperaba" Datom.

---

## 5. Criterios de aceptación

1. `POST /api/purchase-notes/audit` con el payload completo del albarán
   devuelve **200** con un informe de discrepancias.
2. Un albarán presente en Datom y **ausente** en Wingest produce
   `NOTE_MISSING_IN_ERP` con severidad `ERROR`.
3. Un albarán presente en ambos con columnas de cabecera distintas produce un
   `HEADER_FIELD_MISMATCH` **por columna**, con `field`, `expectedValue` y
   `actualValue`.
4. Las líneas se emparejan por `NUMLIN`: `LINE_MISSING_IN_ERP`,
   `LINE_UNEXPECTED_IN_ERP` y `LINE_FIELD_MISMATCH` cubren las tres
   situaciones.
5. `IDLINEA` e `IDRECNO` **nunca** aparecen como `field` ni como clave de
   emparejamiento.
6. Un payload inválido devuelve **400** o **422** y **no** se consulta el ERP.
7. Sólo se comparan las 6 columnas de cabecera y las 8 de línea del conjunto
   comparable (§2.5).
8. La auditoría **no escribe** en Wingest: no toca contadores, ni el estado de
   facturación, ni las filas.
9. El motor de auditoría vive **una sola vez**, en `shared/`, y tanto `sales`
   como `purchase` lo usan.

---

## 6. Enmiendas

### 6.1 E1 — El motor compartido es vendor-neutral y la columna se nombra con clave semántica

> **Enmienda:** §2.1 (los tipos del motor), §2.4 (la comparación es de
> columnas físicas), §2.5 (el conjunto comparable) y §2.7 (un albarán
> ausente es un informe). **No cambia** el conjunto comparable de columnas
> (6 de cabecera + 8 de línea en `purchase/`), ni la granularidad de la
> comparación, ni la forma del contrato HTTP.

**Decisión enmendada.** El `field` de `Discrepancy` —el DTO del informe de
`purchase/`— deja de contener el **nombre de la columna física** de Wingest y
pasa a contener la **clave semántica** de la columna comparada, con la misma
gramática:

| Antes (nombre físico) | Ahora (clave semántica) |
|---|---|
| `"TOTFAC"` | `"TOTAL_AMOUNT"` |
| `"CODPRO"` | `"PROVIDER_CODE"` |
| `"FORPAG"` | `"PAYMENT_METHOD"` |
| `"FECALB"` | `"ISSUE_DATE"` |
| `"IMPBAS1"` | `"TAX_BASE_1"` |
| `"IMPIVA1"` | `"TAX_AMOUNT_1"` |
| `"lines[1].PRE"` | `"lines[1].UNIT_PRICE"` |
| `"lines[1].SUBTOT"` | `"lines[1].LINE_SUBTOTAL"` |

**Por qué.** El motor compartido es **vendor-neutral**: el `field` es parte
del contrato REST público (RF-8d) y, por ADR-042, ese contrato habla **sólo
tokens semánticos en inglés**. Exponer `TOTFAC` ataba el contrato de Datom al
alfabeto de Wingest.

**Cómo.** Los mapas de columnas del motor van tipados por `AuditColumnKey`
(`AuditSnapshot.columns` y `AuditLineSnapshot.columns` son
`Map<AuditColumnKey, AuditColumn>`), el `AuditDiscrepancy.field` es un
`AuditColumnKey`, y el renderizado del `field` público (`KEY` en cabecera,
`lines[N].KEY` en línea) vive en un solo sitio,
`AuditFieldLabel.of(...)`, en el motor compartido. Ningún módulo
reimplementa la gramática.

**Dónde vive la traducción.** El nombre físico de la columna **desaparece de
la clave del mapa**, pero no del adaptador:
`purchase/.../wingest/mapper/snapshot/PurchaseNoteAuditSnapshotMapper.java`
sigue leyendo los getters de la entidad —`getCodpro()`, `getTotfac()`…— y
**traduce** cada columna física a su clave semántica al construir la
instantánea. La traducción es del **adaptador**, nunca del motor: cambiar de
ERP no toca el motor compartido.

**Consecuencia para el consumidor.** El `field` del contrato es un cambio
**del valor** (columna física → clave semántica), no de su forma: el JSON
sigue siendo una `String` con `KEY` en cabecera y `lines[N].KEY` en línea.

**Alcance.** `UnexpectedPurchaseNote` (lote de compra, ADR-046) conserva sus
columnas físicas por decisión explícita de ADR-046 §2.5 y **no** entra en
esta enmienda.
