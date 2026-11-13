# ADR-062: Contrato HTTP canónico compartido de la auditoría de albaranes

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-13 |
| **Alcance** | `shared/`: el paquete nuevo `shared/application/audit/http/` con los cuatro DTOs canónicos del contrato de auditoría (`AuditDiscrepancyDto`, `AuditResultDto`, `AuditUnexpectedNoteDto`, `AuditBatchResultDto`) y la dependencia de `springdoc-openapi-starter-webmvc-ui` (sin versión: la gestiona el `dependencyManagement` del root pom) que permite llevar `@Schema` en esos DTOs. `sales/`: los DTOs de auditoría de su capa de aplicación (`SalesNoteAuditResultDto`, `SalesNoteAuditBatchResultDto`, `SalesNoteDiscrepancyDto`, `UnexpectedSalesNote`) se borran y sus casos de uso, el auditor y el controller consumen los DTOs canónicos. `purchase/`: los DTOs de auditoría (`PurchaseNoteAuditReport`, `PurchaseNoteBatchAuditReport`, `Discrepancy`, `UnexpectedPurchaseNote`, `BatchAuditResponse`, `PurchaseNoteHeader`, `PurchaseNoteHeaderRow`) se borran; el request por lotes `AuditPurchaseNoteBatchRequest` cambia sus componentes `startDate`/`endDate` por `from`/`to`; el comando `AuditPurchaseNoteBatchCommand` y el puerto `ErpPurchaseNoteAuditGateway` siguen esa misma vocabulario; la proyección JPA `PurchaseNoteHeaderRow` se sustituye por `PurchaseNoteDocumentKeyRow(ejealb, numalb)`. **No toca** el motor de comparación de `shared/application/audit/`, ni los adaptadores Wingest de lectura, ni el contrato HTTP de los endpoints de sincronización, ni el cuerpo de error (`ErrorResponse`). |
| **Modifica** | **Enmienda** [ADR-045](./ADR-045-auditoria-consistencia-albaran-compra-wingest.md) §2.2 (los DTOs de auditoría dejan de ser del módulo: son canónicos y viven en `shared/`) y **deja sin efecto** [ADR-046](./ADR-046-auditoria-por-lotes-albaran-compra-wingest.md) §6.2 E2 (`unexpectedInErp` **no** conserva sus columnas físicas) y su §2.5 en lo que describe la proyección de seis columnas. **Enmienda** [ADR-040](./ADR-040-auditoria-consistencia-albaran-venta-wingest.md) §2.7 y §6.2 E2 en el nombre y el hogar de los DTOs del contrato de `sales/` (el **cuerpo JSON no cambia**). **Enmienda** [ADR-049](./ADR-049-exclusion-del-canal-fisico-del-dominio-del-albaran-de-compra.md) en su consecuencia sobre `unexpectedInErp[].CAN`. No modifica ADR-001 a ADR-039 ni ADR-041 a ADR-061. |
| **Decisiones relacionadas** | [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md) (un output contract compartido vive en la capa de aplicación de `shared/`), [ADR-042](./ADR-042-decouple-wire-contracts-from-wingest-physical-codes.md) §7 E1 (el `field` de una discrepancia es un token semántico, nunca una columna física), [ADR-040](./ADR-040-auditoria-consistencia-albaran-venta-wingest.md) (la auditoría de `sales/`), [ADR-045](./ADR-045-auditoria-consistencia-albaran-compra-wingest.md) (el motor compartido y la auditoría de `purchase/`), [ADR-046](./ADR-046-auditoria-por-lotes-albaran-compra-wingest.md) (el lote por lotes de compra), [ADR-050](./ADR-050-http-error-contract-standardization.md) y [ADR-058](./ADR-058-taxonomia-canonica-de-excepciones-y-contrato-http-global.md) (contrato HTTP de error), [ADR-061](./ADR-061-contrato-fechas-en-formato-espanol-en-el-borde-rest.md) (fechas `dd-MM-yyyy` en el borde REST) |
| **Enmiendas** | §6 E1 — ADR-045 §2.2 y ADR-040 §2.7/§6.2: el contrato HTTP de auditoría es **uno** y vive en `shared/application/audit/http/`; §6 E2 — ADR-046 §6.2 E2 **queda sin efecto**: `unexpectedInErp` no expone columnas físicas de Wingest; §6 E3 — ADR-049: la consecuencia sobre `unexpectedInErp[].CAN` deja de ser vigente. |
| **Tracking** | [`odd/tasks/unified-audit-http-contract.md`](../../../odd/tasks/unified-audit-http-contract.md) |

---

## 1. Contexto

### 1.1 El motor de auditoría ya era uno; el contrato HTTP no

ADR-045 (§2.1) decidió que la comparación de albaranes vive **una vez** en
`shared/application/audit/`: el mismo `AuditSnapshotComparator`, los mismos
vocabularios cerrados (`AuditDiscrepancyCode`, `AuditDiscrepancyScope`,
`AuditDiscrepancySeverity`) y la misma gramática de `field` semántico. El
comparador no conoce ningún nombre de columna de ningún ERP.

Lo que **no** era uno era el **cable**: los DTOs que cada módulo exponía en sus
endpoints de auditoría. `sales/` y `purchase/` producían informes con la misma
semántica y **distinto JSON**, y lo sabían: el catálogo de payloads de compra
tenía una sección entera titulada *"Las diferencias de contrato con la
auditoría de ventas"*.

### 1.2 Las divergencias concretas

| | `sales` | `purchase` |
|---|---|---|
| Rango del lote | `from` / `to` | `startDate` / `endDate` |
| Lista de informes del lote | `results` | `reports` |
| Código de la discrepancia | `code` | `type` |
| `documentKey` dentro de cada discrepancia | sí | no (vive en el informe que la contiene) |
| Forma de `unexpectedInErp` | `type`, `documentKey`, `severity` | `type`, `documentKey` **+ seis columnas físicas** (`CAN`, `EJEALB`, `NUMALB`, `FECALB`, `CODPRO`, `TOTFAC`) |
| DTOs | `SalesNoteAuditResultDto`, `SalesNoteAuditBatchResultDto`, `SalesNoteDiscrepancyDto`, `UnexpectedSalesNote` | `PurchaseNoteAuditReport`, `PurchaseNoteBatchAuditReport`, `Discrepancy`, `UnexpectedPurchaseNote`, `BatchAuditResponse` |

Nueve tipos —cuatro en `sales`, cinco en `purchase`— para **el mismo
informe**. El motor era común; la forma de la respuesta no.

### 1.3 Por qué no es un detalle cosmético

El bridge tiene **una sola familia de endpoints de auditoría** (`/api/sales-notes/audit*`
y `/api/purchase-notes/audit*`) y **un solo consumidor**: Datom. Un consumidor
que habla con dos endpoints que se llaman igual tiene que mantener **dos**
clientes, dos vocabularios y dos parsers para leer el mismo informe. Cuando la
diferencia es un nombre de propiedad (`type` frente a `code`), el error no es
visible en el compilador: es un `null` silencioso en el cliente.

La divergencia del `unexpectedInErp` era además una **fuga de vocabulario
físico**: `purchase` publicaba seis columnas de la fila `albfaccp` de Wingest
—`CAN`, `EJEALB`, `NUMALB`, `FECALB`, `CODPRO`, `TOTFAC`— dentro del informe,
mientras `sales` publicaba tres campos. ADR-042 §7 E1 ya había extendido la
regla del `field` semántico al motor de auditoría, pero la sección
`unexpectedInErp` quedaba fuera de ella por decisión propia de ADR-046 §6.2 E2.

### 1.4 Por qué no bastaba con "copiar el contrato de `sales`"

Copiar el JSON de `sales` en `purchase` habría producido **dos** DTOs con el
mismo cuerpo: la duplicación que este ADR elimina. Y el motor compartido ya
demostraba que un tipo compartido es la forma correcta bajo arquitectura limpia
—ADR-023 (§"Reference-data projections") ya establece el precedente: un
*output contract* consumido por dos módulos vive en `shared/`, no duplicado en
cada módulo.

---

## 2. Decisión

### 2.1 D1 — Un único contrato HTTP de auditoría, en `shared/`

El contrato HTTP de la auditoría se define **una vez**, en
`shared/application/audit/http/`, y los dos módulos lo consumen:

| Tipo | Propiedades | Qué es |
|---|---|---|
| `AuditDiscrepancyDto` | `documentKey`, `scope`, `lineNumber`, `code`, `field`, `expectedValue`, `actualValue`, `severity` | Una discrepancia de un documento |
| `AuditResultDto` | `documentKey`, `discrepancies` | El informe de **un** documento |
| `AuditUnexpectedNoteDto` | `type`, `documentKey`, `severity` | Un hallazgo: un documento que el ERP tiene y Datom no envió |
| `AuditBatchResultDto` | `from`, `to`, `results`, `unexpectedInErp` | El informe de **un lote** |

El contrato resultante es **idéntico** en `sales` y `purchase`:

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

```json
{
  "from": "01-03-2026",
  "to": "31-03-2026",
  "results": [],
  "unexpectedInErp": [
    { "type": "NOTE_UNEXPECTED_IN_ERP", "documentKey": "26/000044", "severity": "WARNING" }
  ]
}
```

### 2.2 D2 — El contrato vive en la capa de aplicación de `shared/`

Los cuatro DTOs viven en `shared/application/audit/http/` —la capa de
aplicación, no `infrastructure/`— porque **los dos módulos los producen en su
propia capa de aplicación**: el auditor y los casos de uso de `sales/` y de
`purchase/` devuelven directamente el informe canónico. Una capa de aplicación
no puede importar `infrastructure` (ADR-023), de modo que el contrato had de
vivir en `application/` para que ambos módulos puedan devolverlo sin romper la
regla de dependencias.

Es el mismo argumento que ADR-023 aplicó a las proyecciones de datos de
referencia: un *output contract* compartido es un producto de la capa de
aplicación.

Por esa razón `shared/pom.xml` declara ahora
`springdoc-openapi-starter-webmvc-ui` **sin versión** (la gestiona el
`dependencyManagement` del root pom): los DTOs canónicos son DTOs REST y
llevan `@Schema`, como los que ya tenían en su módulo.

### 2.3 D3 — La construcción de la discrepancia ausente vive una vez

`AuditResultDto.missingInErp(documentKey)` es el **único** sitio que construye
la discrepancia `NOTE_MISSING_IN_ERP` (`scope = HEADER`, `lineNumber = null`,
`field`/`expectedValue`/`actualValue` nulos, `severity = ERROR`). Antes la
construían, línea por línea, `SalesNoteAuditor` y `PurchaseNoteAuditor`: la
misma invariante duplicada en dos módulos.

### 2.4 D4 — `unexpectedInErp` no expone columnas físicas (cierre de la fuga)

El hallazgo `NOTE_UNEXPECTED_IN_ERP` publica **tres** propiedades: `type`,
`documentKey` y `severity`. **Deja de publicar** `CAN`, `EJEALB`, `NUMALB`,
`FECALB`, `CODPRO` y `TOTFAC`.

La fuga no se cierra sólo en el DTO: se cierra **en el camino de lectura**.
El puerto de auditoría de compra pasa de

```java
List<PurchaseNoteHeader> findByDateRange(LocalDate startDate, LocalDate endDate);
```

a

```java
List<String> findDocumentKeysByDateRange(LocalDate from, LocalDate to);
```

y la proyección JPA de la lectura por rango se estrecha de seis columnas a las
**dos de la clave natural** (`PurchaseNoteDocumentKeyRow(ejealb, numalb)`). Las
columnas físicas **dejan de leerse**: no hay forma de que vuelvan a filtrarse al
contrato. El canal (`CAN`) sigue siendo la regla fija de la integración
(`PurchaseNoteDefaults.CHANNEL`), pero es un detalle del adaptador, no del
contrato (ADR-049).

Además, el hallazgo **lleva `severity`**: `NOTE_UNEXPECTED_IN_ERP` es
`WARNING` (ADR-040 §2.7) y el campo lo dice, sin que el consumidor tenga que
deducirlo del tipo.

### 2.5 D5 — El request por lotes habla el mismo vocabulario

El cuerpo del lote es `{from, to, notes}` en los dos módulos. `notes` es la
lista de albaranes que Datom envía y **cada módulo aporta su propio DTO de
albarán** (`SalesNoteDto` en `sales/`, `PurchaseNoteRequest` en `purchase/`):
el payload es el del endpoint de sincronización de cada módulo y no puede ser
compartido. El **andamiaje** del lote sí lo es.

El vocabulario del rango (`from` / `to`) es el de ADR-061 y el de `sales/`: el
nombre del campo describe la **posición** de la fecha en la ventana, no su
significado de negocio.

### 2.6 D6 — El contrato de `sales` no cambia; el de `purchase` cambia

`sales/` borra sus DTOs y consume los canónicos **sin mover un solo byte del
JSON**: los componentes se trasladan en el **mismo orden**, y un `record` de
Java fija el orden de las propiedades del JSON. Las aserciones del test de
contrato de `sales/` (`SalesNoteAuditControllerTest`) se ejecutan **sin tocar**
y siguen en verde: ése es el test de que el contrato publicado no se movió.

`purchase/` sí cambia, y el cambio **rompe** con el consumidor (Datom) en tres
puntos:

| Endpoint | Elemento | Antes | Ahora |
|---|---|---|---|
| `POST /api/purchase-notes/audit/batch` | rango de la petición | `startDate` / `endDate` | `from` / `to` |
| `POST /api/purchase-notes/audit/batch` | rango de la respuesta | `startDate` / `endDate` | `from` / `to` |
| `POST /api/purchase-notes/audit/batch` | lista de informes | `reports` | `results` |
| `POST /api/purchase-notes/audit` y `/batch` | código de la discrepancia | `type` | `code` |
| `POST /api/purchase-notes/audit` y `/batch` | `documentKey` de la discrepancia | ausente | presente |
| `POST /api/purchase-notes/audit/batch` | `unexpectedInErp[]` | `type`, `documentKey` + seis columnas | `type`, `documentKey`, `severity` |

Los **status HTTP no cambian**: el informe sigue siendo `200` tenga o no
discrepancias, el rango invertido sigue siendo un `400` `validation` y un
albarán ausente del ERP sigue siendo un informe (`NOTE_MISSING_IN_ERP`), no un
`404` (ADR-045 §2.7, ADR-046 §2.7).

### 2.7 D7 — El motor de `shared/application/audit/` no se toca

El motor (el comparador, los vocabularios cerrados, `AuditSnapshot`,
`AuditFieldLabel`) **no se modifica**. Esta ADR cambia el **cable**, no el
**criterio de comparación**: qué columnas se comparan, cómo se normalizan y
qué código se emite es exactamente el mismo antes y después.

---

## 3. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| **Copiar el JSON de `sales` en `purchase`** y dejar dos DTOs con el mismo cuerpo | Duplica el contrato y reintroduce la divergencia en cuanto uno de los dos cambia. El motor compartido ya es el precedente de "una sola definición" (§1.4). |
| **Mover los DTOs canónicos a `shared/infrastructure/http/`** | Los dos módulos los producen en su **capa de aplicación**; una capa de aplicación no puede importar `infrastructure` (ADR-023). La jerarquía se rompería en el `import` del caso de uso. |
| **Dejar los DTOs donde están y normalizar en el controller** | Cada módulo mantendría su DTO divergente y su mapper: dos lugares donde arreglar el mismo contrato, y la respuesta seguiría siendo distinta en el JSON. |
| **Un DTO genérico parametrizado** (`AuditResultDto<T>`) para acomodar los dos payloads de albarán | El payload del albarán es de cada módulo y no es genérico; el andamiaje del lote sí lo es, y no necesita genéricos para eso. |
| **Conservar las columnas físicas en `unexpectedInErp`** y limitarse a unificar nombres | La fuga de vocabulario físico es la razón de fondo del trabajo: el informe de un endpoint público no debe publicar columnas de `albfaccp`. ADR-042 §7 E1 ya lo decidió para el `field`; el cierre de la fuga va hasta el final (§2.4). |
| **Añadir un `severity` al hallazgo sin quitar las columnas** | Un campo más no arregla la divergencia: `sales` publicaba tres campos y `purchase` publicaría nueve. El contrato unificado es **el mismo**, no "parecido". |

---

## 4. Consecuencias

### 4.1 Positivas

- **Un solo contrato** para los cuatro endpoints de auditoría: el motor era
  común y ahora también lo es el cable.
- **Cero duplicación**: nueve tipos de DTO de auditoría pasan a ser cuatro, y
  viven en un solo sitio.
- **La fuga de columnas físicas se cierra en el origen**: el adaptador ya no
  las lee, así que no puede publicarlas.
- **Datom** tiene un cliente de auditoría, no dos: el mismo parser, el mismo
  vocabulario y el mismo modelo de errores.
- El JSON de `sales` **no se movió**: no hay migración pendiente para el
  albarán de venta.

### 4.2 Negativas y límites

- **El contrato de `purchase` rompe** con el consumidor Datom en los seis
  puntos de la tabla de §2.6. Es un cambio publicado y necesita migración del
  cliente, como el de las fechas de ADR-061 §2.4.
- Los nombres de los DTOs canónicos (`AuditResultDto`,
  `AuditBatchResultDto`) son **genéricos a propósito**: son el contrato de la
  **capacidad** de auditoría, no el de un albarán concreto. Un nombre por
  módulo habría duplicado el tipo.
- `shared/` arrastra ahora la dependencia de springdoc. Es el coste de que el
  contrato compartido lleve `@Schema`: la documentación del contrato **no
  puede** vivir en el módulo, porque hay dos.

---

## 5. Criterios de aceptación

1. `POST /api/sales-notes/audit` y `POST /api/purchase-notes/audit` devuelven
   **exactamente el mismo cuerpo**: `{documentKey, discrepancies[]}` con
   discrepancias `{documentKey, scope, lineNumber, code, field, expectedValue,
   actualValue, severity}`.
2. `POST /api/sales-notes/audit/batch` y
   `POST /api/purchase-notes/audit/batch` devuelven **exactamente el mismo
   cuerpo**: `{from, to, results[], unexpectedInErp[]}`.
3. El cuerpo del lote de **ambos** módulos es `{from, to, notes}`.
4. `unexpectedInErp[]` no contiene ninguna columna física de Wingest: ni
   `CAN`, ni `EJEALB`, ni `NUMALB`, ni `FECALB`, ni `CODPRO`, ni `TOTFAC`.
5. El hallazgo `NOTE_UNEXPECTED_IN_ERP` lleva `severity = WARNING`.
6. La lectura por rango de la auditoría de compra **no lee** las columnas
   físicas: la proyección JPA sólo lee `ejealb` y `numalb`.
7. El JSON de `sales` es **byte-idéntico** antes y después: el test de
   contrato de `sales/` se ejecuta sin modificarse.
8. La discrepancia `NOTE_MISSING_IN_ERP` se construye en **un** sitio
   (`AuditResultDto.missingInErp`).
9. `./mvnw test -pl shared,sales,purchase` en verde.

---

## 6. Enmiendas

### 6.1 E1 — El contrato HTTP de auditoría es canónico y vive en `shared/`

> **Enmienda:** ADR-045 §2.2 y ADR-040 §2.7 / §6.2 E2. **No cambia** el motor
> compartido, ni el vocabulario de discrepancias, ni el criterio de comparación.

**Decisión enmendada.** El contrato HTTP de la auditoría **no** es del módulo:
es de la **capacidad**, y por tanto vive una vez en
`shared/application/audit/http/`. Los DTOs de la capa de aplicación de `sales/`
(`SalesNoteAuditResultDto`, `SalesNoteAuditBatchResultDto`,
`SalesNoteDiscrepancyDto`, `UnexpectedSalesNote`) y de `purchase/`
(`PurchaseNoteAuditReport`, `PurchaseNoteBatchAuditReport`, `Discrepancy`,
`UnexpectedPurchaseNote`, `BatchAuditResponse`) **se borran**.

ADR-045 §2.2 decía que `SalesNoteDiscrepancyDto` y `SalesNoteAuditResultDto`
"se mantienen: son el contrato HTTP de `sales`". Esa frase **deja de ser
cierta**: el contrato HTTP de la auditoría es **uno**, y esos dos DTOs ya no
lo son.

**Consecuencia para el consumidor.** El JSON de `sales` **no cambia**: sólo
cambia el tipo Java que lo produce (§2.6).

### 6.2 E2 — `unexpectedInErp` deja de exponer sus columnas físicas

> **Enmienda:** ADR-046 §6.2 E2 (que queda **sin efecto**) y su §2.5 en lo que
> describe la proyección de seis columnas. **No cambia** el alcance del lote,
> ni su sección `unexpectedInErp`, ni la detección de albaranes inesperados.

**Decisión enmendada.** La sección `unexpectedInErp` publica `type`,
`documentKey` y `severity`, y **nada más**. Las columnas físicas de `albfaccp`
(`CAN`, `EJEALB`, `NUMALB`, `FECALB`, `CODPRO`, `TOTFAC`) **dejan de formar
parte del contrato**: no se publican y, por §2.4, **tampoco se leen**.

**Por qué.** ADR-046 §6.2 E2 decidió conservarlas porque la lectura por rango
proyectaba cabeceras, "el espejo de la fila de `albfaccp`". Esa lectura **ya no
existe**: la sección `unexpectedInErp` responde *"qué documentos tiene el ERP en
la ventana que Datom no envió"*, y para eso basta la **clave natural**. Publicar
el resto de la fila era estado del ERP en un contrato de negocio, y ADR-042 §7
E1 ya había dibujado la línea: el informe no habla el alfabeto de Wingest.

**Alcance.** La **detección** no cambia: el mismo conjunto de albaranes
**inesperados** —los que el ERP tiene en la ventana y Datom no envió— aparece
en `unexpectedInErp`. Lo que cambia es **cuánta información física viaja**:
menos, y la que viaja es la que el contrato necesita.

**Consecuencia para el consumidor.** Un cliente de `purchase` que leyera
`CAN`, `EJEALB`, `NUMALB`, `FECALB`, `CODPRO` o `TOTFAC` de `unexpectedInErp`
debe migrar a `documentKey` y `severity` (§2.6).

### 6.3 E3 — La consecuencia sobre `unexpectedInErp[].CAN`

> **Enmienda:** ADR-049 (consecuencia sobre el canal físico en el informe del
> lote). **No cambia** ADR-049 §2: el canal físico `CAN` sigue **fuera** del
> dominio del albarán de compra.

**Decisión enmendada.** La consecuencia anotada en ADR-049 —"el audit por lotes
sigue exponiendo `CAN` en el bloque `unexpectedInErp`"— **deja de ser
vigente**: `CAN` no se publica y no se lee (E2). La **decisión** de fondo de
ADR-049 —el canal físico es asunto del adaptador, no del dominio— **se
refuerza**: ahora el canal no sale del adaptador por el contrato HTTP ni
siquiera.
