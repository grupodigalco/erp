# Modelo de dominio del albarán de compra (`PurchaseNote`)

| Campo | Valor |
|---|---|
| **Módulo** | `purchase` — sin subdominio: el paquete de dominio es `com.digalco.erp.purchase.domain` |
| **Agregado** | `com.digalco.erp.purchase.domain.model.PurchaseNote` |
| **Requisito** | RF-8 (sincronización del albarán de compra), RF-8b / RF-8c (borrado), RF-8d (auditoría de consistencia) |
| **Paquete** | `com.digalco.erp.purchase.domain` |
| **Estado** | **Implementación completa**: dominio, casos de uso `sync` / `delete` / `audit`, adaptadores Wingest sobre `albfaccp` / `albfaclp`, contadores `IDCOMPRA` / `NUMALBPRO` / `IDLINEA`, controladores REST, mappers y tests. |
| **Idioma** | prosa en castellano; identificadores, literales y mensajes en inglés (ADR-024) |
| **Diagramas** | [`purchase-note-overview.svg`](purchase-note-overview.svg) · [`purchase-note-header.svg`](purchase-note-header.svg) · [`purchase-note-lines.svg`](purchase-note-lines.svg) |
| **Documentos relacionados** | [`purchase-note-aggregate-root-spec.md`](purchase-note-aggregate-root-spec.md) (spec normativa de la raíz) · [`sync-purchase-note-usecase-ports.svg`](sync-purchase-note-usecase-ports.svg) · [`delete-purchase-note-usecase-ports.svg`](delete-purchase-note-usecase-ports.svg) · [`audit-purchase-notes-usecase-ports.svg`](audit-purchase-notes-usecase-ports.svg) |

> **Alcance de este documento.** Describe el estado **real y verificable** del módulo
> `purchase/`. A diferencia de los documentos homólogos de `sales/`, aquí **no** hay
> secciones de "propuesta" ni de "no implementado": la capa `infrastructure/` existe,
> está cableada y está cubierta por pruebas unitarias, de slice y de integración contra
> SQL Server real.

---

## 0. Diagramas

El modelo se documenta en **tres diagramas complementarios** del agregado y **tres
diagramas de puertos y adaptadores** de los casos de uso. Ninguno duplica a los demás.

| Diagrama | Foco | Qué muestra |
|---|---|---|
| [`purchase-note-overview.svg`](purchase-note-overview.svg) | **Estructural / alto nivel** | La forma del agregado sin ruido visual: `PurchaseNote` (raíz), `PurchaseNoteLine` (entidad interna) y los value objects estructurantes (`PurchaseNoteId`, `PurchaseNoteNumber`, `PaymentMethodCode`, `MonetaryAmount`, `Quantity`), con sus relaciones de composición y multiplicidades. Atributos y tipos de cada caja, **sin métodos**. |
| [`purchase-note-header.svg`](purchase-note-header.svg) | **Detalle de cabecera y liquidación** | La cabecera del documento en tres columnas (I. Identificación · II. Datos y proveedor · III. Comercial), la raíz `PurchaseNote` en el centro y la liquidación económica a la derecha (`MonetaryAmount` y la política de escala compartida `DecimalScales`), más la entidad interna `PurchaseNoteLine` bajo la raíz. La identidad es el VO tipado `PurchaseNoteId` (`exercise` + `number`). |
| [`purchase-note-lines.svg`](purchase-note-lines.svg) | **Detalle de línea** | `PurchaseNoteLine` con sus 6 componentes (`lineNumber`, `productCode`, `quantity`, `unitPrice`, `taxableAmount`, `description`) y los value objects que los tipan (`Quantity` con escala 6 propia del módulo de compra y `MonetaryAmount` con escala de dominio 2), más las reglas de integridad de la línea y su coherencia con la cabecera. El albarán de compra **no** tiene jerarquía de líneas ni trazabilidad. |
| [`sync-purchase-note-usecase-ports.svg`](sync-purchase-note-usecase-ports.svg) | **Puertos del caso de uso de sincronización** | `SyncPurchaseNoteUseCase`: driving adapter (`PurchaseNoteSyncController`), el caso de uso, sus 4 puertos de salida, el mapper `PurchaseNoteCommandMapper`, el vocabulario cerrado `PurchaseNoteSyncError` y los adaptadores Wingest (`albfaccp` / `albfaclp` / contadores). |
| [`delete-purchase-note-usecase-ports.svg`](delete-purchase-note-usecase-ports.svg) | **Puertos del caso de uso de borrado** | `DeletePurchaseNoteUseCase`: driving adapter (`PurchaseNoteDeleteController`), el caso de uso, el puerto `ErpPurchaseNoteGateway`, el vocabulario cerrado `PurchaseNoteDeleteError` y el adaptador Wingest con el borrado en cascada de `albfaclp` → `albfaccp`. |
| [`audit-purchase-notes-usecase-ports.svg`](audit-purchase-notes-usecase-ports.svg) | **Puertos del caso de uso de auditoría** | `AuditPurchaseNoteUseCase` / `AuditPurchaseNoteBatchUseCase`: driving adapter (`PurchaseNoteAuditController`), el auditor `PurchaseNoteAuditor`, el puerto `ErpPurchaseNoteAuditGateway` y su adaptador Wingest de **solo lectura**, con el motor de auditoría compartido de `shared` (`AuditSnapshot`, `AuditSnapshotComparator`, ADR-045) como capa de aplicación aparte. |

> **Nota terminológica.** A diferencia del albarán de venta, el albarán de compra **no
> tiene** grupo de identificación compuesto, ni desglose de IVA, ni jerarquía de packs, ni
> trazabilidad de serie/lote. Su superficie de dominio es deliberadamente plana: una
> cabecera, una lista plana de líneas y tres importes.

### 0.1 Mapa de la documentación de `purchase`

| Artefacto | Foco | Cuándo consultarlo |
|---|---|---|
| **`purchase-note-domain-design.md`** (este fichero) | Documento **integral** del módulo: aggregate root, entidad de línea, value objects, política de escalas, invariantes P1..P13 / A1 / V1..V7, persistencia real en Wingest y contrato HTTP | Lectura completa del módulo |
| [`purchase-note-aggregate-root-spec.md`](purchase-note-aggregate-root-spec.md) | **Especificación técnica normativa de la raíz**: identidad, estados, liquidación económica, invariantes de agregación, persistencia y algoritmo de construcción validada / bypass | Cuando el cambio afecta a la **cabecera**, a las **reglas entre cabecera y líneas** o a la **construcción del agregado** |
| [`purchase-note-postman-payloads.md`](purchase-note-postman-payloads.md) | **Catálogo de payloads JSON** con datos reales del seed: alta, UPSERT y borrado del albarán de compra, guardas de referencia (`provider_not_found`, `payment_method_not_found`, `product_not_found`), invariante de cuadre de la base imponible, cap de `FORPAG`, truncado de `DESMOD` y qué se persiste en `albfaccp` / `albfaclp` | Pruebas manuales (Postman / `curl`) y referencia de lo que se persiste |
| [`purchase-note-audit-postman-payloads.md`](purchase-note-audit-postman-payloads.md) | **Catálogo de payloads de auditoría** (RF-8d): auditoría unitaria y por lotes con sus respuestas, el vocabulario de discrepancias y el contrato HTTP **canónico y compartido con `sales`** (ADR-062) | Pruebas manuales de la auditoría y referencia del informe de discrepancias |
| [`sync-purchase-note-usecase-ports.svg`](sync-purchase-note-usecase-ports.svg) | Puertos y adaptadores del caso de uso de **sincronización** | Modificar el camino de escritura |
| [`delete-purchase-note-usecase-ports.svg`](delete-purchase-note-usecase-ports.svg) | Puertos y adaptadores del caso de uso de **borrado** | Modificar el borrado |
| [`audit-purchase-notes-usecase-ports.svg`](audit-purchase-notes-usecase-ports.svg) | Puertos y adaptadores de la **auditoría** (unitaria y por lotes) | Modificar la auditoría |
| [`purchase-note-overview.svg`](purchase-note-overview.svg) | Forma del agregado sin ruido | Orientación en 30 segundos |
| [`purchase-note-header.svg`](purchase-note-header.svg) | Detalle de cabecera y totales | Modificar un VO de cabecera |
| [`purchase-note-lines.svg`](purchase-note-lines.svg) | Detalle de `PurchaseNoteLine` | Modificar una línea |

---

## 1. Visión general y propósito

### 1.1 Qué es el albarán de compra

El **albarán de compra** (*purchase delivery note*) es el documento que viaja desde el
ERP operativo (**Datom**, fuente de verdad) hacia el ERP externo de facturación y
contabilidad (**Wingest**). Datom lo crea y lo actualiza; el puente lo transporta y lo
materializa en Wingest para que pueda ser facturado allí. En Wingest el albarán es la
puerta de entrada a la facturación: cuando se emite una factura, el albarán pasa a
estado *facturado* y deja de ser editable.

En el modelo de dominio, el albarán **es** el agregado `PurchaseNote`. No existe una
entidad `PurchaseNoteHeader` separada: la cabecera y sus líneas forman una única unidad
consistente por construcción.

En Wingest, el albarán de compra vive en dos tablas:

| Tabla | Contenido | Clave |
|---|---|---|
| `albfaccp` | Cabecera del albarán de compra | compuesta `(CAN, EJEALB, NUMALB)` |
| `albfaclp` | Líneas del albarán de compra | `IDRECNO` (IDENTITY), con FK a la cabecera |

### 1.2 Por qué es un *aggregate root*

`PurchaseNote` es la raíz de agregación por razones estructurales, no estilísticas:

| Motivo | Consecuencia en el código |
|---|---|
| La **identidad** del albarán es la clave natural `(ejercicio, número)` y vive en la cabecera. | `PurchaseNote.equals`/`hashCode` se apoyan **sólo** en `id()` (§1.7). |
| La **coherencia económica** sólo puede evaluarse con cabecera y líneas a la vez: la base imponible de la cabecera debe ser exactamente la suma de los importes de las líneas (A1). | La comprobación vive en `PurchaseNote.create`, no en `MonetaryAmount`. |
| La **identidad de las líneas** es relativa a la cabecera: una línea se empareja con su cabecera por `(CAN, EJEALB, NUMALB)` y se reconcilia por su número de línea. | `PurchaseNoteLine` no tiene identidad propia fuera de su cabecera; es una **entidad dependiente**. |
| El **estado de facturación** de la nota se lee del ERP externo y bloquea la escritura y el borrado. | No es dominio: vive en la proyección de infraestructura `PurchaseNoteBillingStatus` (D-P15, §1.5). |

### 1.3 Flujo Datom ↔ Wingest (RF-8)

El requisito RF-8 (`docs/requirements/SPEC.md` §RF-8) define el flujo así:

1. Cuando Datom guarda o actualiza un albarán de compra, el ERP externo **primero valida
   su estado** en Wingest.
2. El ERP devuelve el estado del albarán en Wingest (**facturado / no facturado**) y, si
   está facturado, su total actual.
3. Si el albarán **no** está facturado, el ERP lo **busca por Ejercicio + Número**:
   - si existe, lo **actualiza**;
   - si no existe, lo **crea**.
4. Si la sincronización tiene éxito, el ERP devuelve la fecha y hora de sincronización;
   Datom actualiza el albarán a estado "Sincronizado".
5. Si la sincronización falla, el ERP devuelve el motivo; Datom actualiza su estado
   local en consecuencia.

**Estado real de la implementación.** Los cinco pasos están implementados y verificados:

| Paso | Dónde vive | Verificación |
|---|---|---|
| 1 y 2 — leer el estado de facturación | `WingestPurchaseNoteGateway.isAlreadyInvoiced` → `PurchaseNoteBillingStatus` | `WingestPurchaseNoteGatewayTest.isAlreadyInvoiced_*` |
| 3 — buscar por Ejercicio + Número | `WingestPurchaseNoteGateway.save` → `findByIdCanAndIdEjealbAndIdNumalb` | `WingestPurchaseNoteGatewayTest.save_of_a_note_that_does_not_exist_*` |
| 4 — responder con la identidad persistida | `SyncPurchaseNoteResponse(exercise, number)` | `PurchaseNoteSyncControllerTest.validPurchaseNote_returns200WithTheSynchronizedIdentity` |
| 5 — responder con el motivo del fallo | `PurchaseNoteSyncError` (vocabulario cerrado) → `ErrorResponse` | `PurchaseNoteSyncControllerTest.*` |

Además, y **por encima** de RF-8, la implementación incorpora las guardas de existencia
de referencias de ADR-047: el proveedor, la forma de pago y cada producto de las líneas
deben existir en el ERP externo antes de escribir (422 `provider_not_found`,
`payment_method_not_found`, `product_not_found`).

### 1.4 Responsabilidades del agregado

| Responsabilidad | Cómo la ejerce el agregado |
|---|---|
| **Coherencia económica** — la base imponible de la cabecera es la suma de las líneas | A1 (`PurchaseNote.create` → `sumLineTaxableAmounts`) |
| **Obligatoriedad de la cabecera** | P1–P7 (`requireNonNull`) |
| **Existencia de al menos una línea** | P8 (`PurchaseNote.create`) |
| **Integridad de la línea** (número, artículo, cantidad, precios) | P9–P13 (`PurchaseNoteLine.create`) |
| **Integridad de los value objects** (identidad, número, importe, cantidad, forma de pago) | V1–V7 (factorías `create(...)`) |
| **Aislamiento del dominio** | `domain/` no importa nada de `application/` ni de `infrastructure/`; es Java puro, sin Spring ni JPA |

Lo que el agregado **no** hace, deliberadamente: no calcula el IVA, no deriva la cuota
desde un tipo impositivo, no decide el importe total a partir de las líneas, no comprueba
que el total sea la suma de base más IVA, y no conoce el estado de facturación. Recibe de
Datom la foto ya liquidada y **custodia** su coherencia interna (§3).

### 1.5 Frontera del agregado: qué **no** es responsabilidad suya

| No es responsabilidad del dominio | Dónde vive |
|---|---|
| **Persistencia** (guardar, leer, mapear a filas del ERP) | `purchase/infrastructure/erp/wingest/` |
| **Transporte HTTP** (DTO, controller, anotaciones Swagger) | `purchase/infrastructure/http/` |
| **Traducción de columnas Wingest** (nombres físicos, `char(N)` con padding, tipos SQL) | `purchase/infrastructure/erp/wingest/mapper/` |
| **El canal físico `CAN`** | `PurchaseNoteDefaults.CHANNEL` — regla de integración, no parámetro (ADR-049, D-P16) |
| **El estado de facturación** (facturado / no facturado) | `PurchaseNoteBillingStatus` — proyección de solo lectura en infraestructura (ADR-025, D-P15) |
| **El truncado de la forma de pago** | `PurchaseNoteEntityMapper.requireForpagCapacity` — guarda de round-trip en el adaptador (ADR-009 §2.9) |
| **El nombre de la forma de pago** | No viaja: sólo viaja el **código** (`FORPAG`). El nombre vive en el catálogo, en `shared` |
| **La escritura de las columnas sin origen en el dominio** (`CODUSU`, `COMUNICA`, `SEMANA`, `SERFAC`, `CODALM`, `TANDTO`, `TIPIVAART`) | `PurchaseNoteDefaults` y los mappers de línea |
| **La reserva de identificadores técnicos** (`IDCOMPRA`, `IDLINEA`) | `WingestCounterService` — servicio de contadores de `shared` (ADR-026) |
| **La existencia del proveedor, la forma de pago y el producto** | `ErpPurchaseProviderReferenceGateway`, `ErpPurchasePaymentMethodReferenceGateway`, `ErpPurchaseProductReferenceGateway` (ADR-047, ADR-048) |
| **El rango de la auditoría por lotes y las notas inesperadas** | `AuditPurchaseNoteBatchUseCase` (ADR-046) |

### 1.6 Convenciones de construcción (ADR-007)

Todos los value objects y las dos entidades del módulo exponen **dos caminos de
construcción**, conforme a
[`ADR-007`](../../../architecture/adr/ADR-007-two-path-vo-construction.md):

| Camino | Comportamiento | Quién lo usa |
|---|---|---|
| **Constructor canónico público con cuerpo vacío** (*bypass*) | Sin validación ni normalización: devuelve los argumentos tal cual, incluidos `null`. | El mapper `Entity → Domain` (hidratación desde Wingest) y la ruta de auditoría. |
| **Factoría `create(...)`** | Valida todas las invariantes y lanza `InvalidPurchaseNoteException` / `InvalidPurchaseNoteValueException`. | El mapper `Command → Domain` en la ruta de sincronización. |

**Por qué existen dos caminos.** El puente es *stateless* (ADR-001 §2.2): no tiene esquema
propio, y el único estado persistente que lee es el del ERP externo. Ese estado es
**histórico**: una fila escrita hace años con una regla que hoy ya no se valida debe
seguir siendo **legible**. Si el constructor canónico revalidase, la lectura de una fila
legacy reventaría con un `500` en lugar de devolver un DTO con el dato crudo. La doble
vía hace que el camino de **escritura** sea estricto y el de **lectura** sea relajado
*por diseño*.

**Qué garantiza cada uno**:

- El bypass **no garantiza nada**. Un `PurchaseNote` construido con `new PurchaseNote(...)`
  puede tener `lines == null` (normalizado a `List.of()`), y sus sub-objetos pueden ser
  `null`. Por eso los mappers de rehidratación normalizan cada valor antes de construir
  (`PurchaseNoteLineEntityMapper.toDomain` sustituye `null` por cero o por texto vacío).
- `create(...)` garantiza todas las invariantes del objeto **y** las del agregado.

**Contrapartida documentada**: hay invariantes que **sólo** se garantizan por la vía
validada. Una `PurchaseNoteLine` con `lineNumber == 0` o con `productCode` vacío,
construida por el constructor canónico, **no** las viola. Ver §5.5.

**La doble construcción se decide en un único punto.** `PurchaseNoteCommandMapper`
expone el enum `Construction { VALIDATED, BYPASS }`:

| Construcción | Comportamiento | Caso de uso que la usa |
|---|---|---|
| `VALIDATED` | `PurchaseNote.create(...)` — rechaza una base imponible que no cuadre con las líneas | `SyncPurchaseNoteUseCase` |
| `BYPASS` | `new PurchaseNote(...)` — conserva la discrepancia para poder **reportarla** | `AuditPurchaseNoteUseCase` y `AuditPurchaseNoteBatchUseCase` |

> **Por qué la auditoría no usa la vía validada.** Una auditoría cuyo payload no cuadra
> debe **informar** de la discrepancia, no rechazar la petición. Con `VALIDATED` el
> agregado lanzaría `InvalidPurchaseNoteException` y la auditoría nunca llegaría al motor
> de comparación. Verificado en
> `AuditPurchaseNoteUseCaseTest.execute_audits_an_inconsistent_taxable_base_instead_of_rejecting_it`.

### 1.7 Identidad natural

La identidad del agregado es el VO tipado `PurchaseNoteId`:

```
PurchaseNoteId(exercise: Exercise, number: PurchaseNoteNumber)
```

equivalente al "Year + Number" de RF-8 y, a la vez, la clave real del ERP externo
`(CAN, EJEALB, NUMALB)`: canal fijo, ejercicio y número.

`equals` y `hashCode` se apoyan **exclusivamente** en ese VO:

```java
@Override
public boolean equals(Object other) {
    if (this == other) {
        return true;
    }
    if (!(other instanceof PurchaseNote note)) {
        return false;
    }
    return id == null ? note.id == null : id.equals(note.id);
}

@Override
public int hashCode() {
    return id == null ? 0 : id.hashCode();
}
```

El resto de los campos —proveedor, forma de pago, importes, líneas— son **estado**, no
identidad. Dos albaranes con la misma clave de negocio son el mismo albarán, aunque su
contenido difiera; ése es precisamente el caso que la sincronización debe resolver
(¿actualizar o crear?).

> **Consecuencia operativa.** `PurchaseNoteId` es un `record` de dos `record`s
> (`Exercise` y `PurchaseNoteNumber`), de modo que la igualdad es por valor. Y
> `PurchaseNoteLine`, que **sí** es un `record`, tiene igualdad por valor sobre sus 6
> componentes: dos líneas con el mismo contenido son la misma línea, lo que es correcto
> porque la reconciliación no empareja líneas por identidad de objeto sino por
> **número de línea** (§6.5).

### 1.8 Tabla resumen de los value objects

#### VOs propios del módulo (`purchase/domain/model/vo/`)

| VO | Componentes | Rol |
|---|---|---|
| `PurchaseNoteId` | `exercise` (`Exercise`), `number` (`PurchaseNoteNumber`) | **Identidad** del albarán: ejercicio + número |
| `PurchaseNoteNumber` | `value` (`int`) | Número de albarán, > 0 |
| `PaymentMethodCode` | `value` (`String`) | Código de la forma de pago; no vacío, recortado. Sin divisa, sin nombre, sin condiciones de pago |
| `MonetaryAmount` | `value` (`BigDecimal`) | Importe monetario, escala 2, **no negativo**, **sin moneda** |
| `Quantity` | `value` (`BigDecimal`) | Cantidad de línea, escala 6, **no negativa** |

#### VOs compartidos (`shared/domain/valueobjects/`)

| VO | Componentes | Rol en el albarán |
|---|---|---|
| `fiscal/Exercise` | `value` (`int`) | Ejercicio fiscal escrito con 2 o 4 dígitos; Wingest lo almacena con dos dígitos (ADR-037) |
| `identity/Code` | `value` (`int`) | Código del proveedor (numérico, > 0) |
| `money/DecimalScales` | — política (clase final estática) | Dueña de la escala de dinero (2), de la escala de columna (6) y del redondeo `HALF_UP` (ADR-054) |

> **Lo que el albarán de compra NO tiene**, frente al de venta: ni `Amount` con
> `Currency`, ni `ProductVatType`, ni `VatRegime`, ni `TaxConfiguration`, ni
> `DocumentTotals` con desglose, ni `BillingSeries` en el dominio, ni `AgentName`, ni
> `Address`, ni `PaymentMethod` con días y número de plazos. El motivo es el contrato de
> Datom para RF-8: el albarán de compra es un documento **económicamente plano**.

#### Los importes no llevan moneda

`MonetaryAmount` es un `record(BigDecimal value)` a propósito. El albarán de compra no
transporta divisa: el ERP externo lo asume. Añadir una `Currency` al VO exigiría un tipo
monetario compartido (`shared/.../money/Amount`) que hoy **no** se usa en `purchase`, y
una regla de conversión que el contrato de RF-8 no define. La consecuencia práctica es
que `MonetaryAmount` **no puede** representar dos importes de distinta divisa, y el
dominio no puede detectar una mezcla: esa verificación no existe en ninguna parte del
módulo.

### 1.9 Excepciones de dominio

Dos clases en `purchase/domain/exception/`, con jerarquía **deliberadamente distinta** de
la del módulo `sales`:

| Excepción | Hereda de | Semántica | HTTP |
|---|---|---|---|
| `InvalidPurchaseNoteException` | `shared/.../exception/DomainException` | Violación de **regla de negocio**: la invariante del agregado (obligatoriedad de cabecera, existencia de líneas, cuadre de la base imponible) | **422** `validation` |
| `InvalidPurchaseNoteValueException` | `shared/.../exception/MalformedPayloadException` | Violación de **formato o rango** de un valor: `PaymentMethodCode` en blanco, número de línea ≤ 0, importe o cantidad negativos, ejercicio inválido | **400** `validation` |

La razón de la diferencia está escrita en el propio código: el agregado se construye a
partir de un payload **bien formado**, de modo que la regla que se rompe pertenece al
negocio y no al formato de la petición. `InvalidPurchaseNoteException` lleva **un único
mensaje** (`String message`), no un `fieldName` estructurado: a diferencia de `sales`, el
mensaje de compra es libre y legible, y la clasificación 400/422 la hace la **clase** de
la excepción, no el texto.

Existe una tercera excepción, `PaymentMethodCodeTooLongException`, que **no** es de
dominio sino de aplicación (`purchase/application/error/`), porque su regla depende de la
capacidad de una columna del ERP externo: `FORPAG` es `char(2)`. Ver §6.2.

---

## 2. Estructura y anatomía de la cabecera

`PurchaseNote` tiene **8 campos** y expone un accessor por cada uno:

```java
public final class PurchaseNote {

    private final PurchaseNoteId id;
    private final LocalDate issueDate;
    private final Code providerCode;
    private final PaymentMethodCode paymentMethodCode;
    private final MonetaryAmount taxableBase;
    private final MonetaryAmount vatAmount;
    private final MonetaryAmount totalAmount;
    private final List<PurchaseNoteLine> lines;
```

Los **8 son obligatorios** en `PurchaseNote.create(...)`: no hay ningún campo opcional en
la cabecera del albarán de compra. La única opcionalidad del documento está en la línea
(`description`) y en la ausencia de `lines` en la vía de bypass.

> **Nota sobre los tipos de fecha.** La cabecera usa `java.time.LocalDate` **en crudo**,
> no el VO `shared/.../temporal/Date` que usa `sales`. Es una divergencia real entre los
> dos módulos, no un error: `purchase` no necesita el formateo `dd-MM-yyyy` del VO porque
> la serialización REST la resuelve `RestDateSerializationConfiguration` de `shared`
> (ADR-061), y el dominio no formatea fechas.

### 2.1 Identificación

La identificación la compone **un único value object**: `PurchaseNoteId`.

| Pieza | Tipo | Regla | Validada por |
|---|---|---|---|
| `PurchaseNoteId` | `purchase/.../vo/PurchaseNoteId` | `exercise` y `number` no nulos | `PurchaseNoteId.create` |
| `Exercise` | `shared/.../fiscal/Exercise` | `int` con **2 o 4 dígitos** | `Exercise.create` (`InvalidExerciseException`) |
| `PurchaseNoteNumber` | `purchase/.../vo/PurchaseNoteNumber` | `int` > 0 | `PurchaseNoteNumber.create` |

```java
public record PurchaseNoteId(Exercise exercise, PurchaseNoteNumber number) {

    public PurchaseNoteId {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static PurchaseNoteId create(Exercise exercise, PurchaseNoteNumber number) { … }

    // Atajo para el transporte: el ejercicio llega como int.
    public static PurchaseNoteId create(int exerciseValue, int number) {
        return create(Exercise.create(exerciseValue), PurchaseNoteNumber.create(number));
    }
}
```

**La normalización del ejercicio a dos dígitos no vive en el dominio.** `Exercise` acepta
2 o 4 dígitos y **conserva el valor tal cual**; la forma de dos dígitos que usa Wingest
la produce la infraestructura, en un único punto:
`PurchaseNoteIdentificationMapper.toStoredExercise(exercise)` → `exercise.value() % 100`
(ADR-037). La lectura rehidratada usa el constructor de bypass (`new Exercise(...)`),
de modo que una fila legacy con un ejercicio fuera del rango validado sigue siendo
legible.

`PurchaseNoteNumber` es un `record` simple con un único invariante (`value > 0`).

### 2.2 Fecha de emisión

`private final LocalDate issueDate;`

Es **obligatoria** en `create(...)` (P2) y además se valida en el mapper de comando, antes
de cualquier otro value object, con un mensaje propio:

```
purchase note issueDate must not be null
```

Esa doble comprobación (en el mapper y en el agregado) es intencionada: el mapper la
hace **antes** de construir los VOs para que el error que aflore sea el de la fecha y no
el de un ejercicio inválido o una forma de pago en blanco. Verificado en
`PurchaseNoteCommandMapperTest.a_null_issue_date_wins_over_an_invalid_exercise_in_both_constructions`.

En el ERP externo, la fecha de emisión se escribe en **dos** columnas: `FECALB` (fecha del
albarán) y `FECPED` (fecha del pedido), ambas con el **inicio del día** de `issueDate`
(§6.2).

### 2.3 Proveedor

`private final Code providerCode;` — VO compartido `shared/.../identity/Code`.

| Superficie | Regla |
|---|---|
| `Code.create(int)` | `value > 0`; si no, `InvalidCodeException` |
| `PurchaseNote.create(...)` | `providerCode` no nulo (P3) |
| Nivel de dependencia | `purchase` **no** importa `provider`: consume su API pública `LocateProviderUseCase` a través del adaptador neutral `ProviderReferenceGateway` (ADR-047, ADR-048) |

> **El proveedor es un `Code` y no un `Provider`.** Es la des-acoplamiento de ADR-048: el
> módulo `purchase` no depende del agregado `Provider` ni de su identificador compuesto.

### 2.4 Forma de pago

`private final PaymentMethodCode paymentMethodCode;` — VO **propio** del módulo.

```java
public record PaymentMethodCode(String value) {

    public PaymentMethodCode {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static PaymentMethodCode create(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidPurchaseNoteValueException("payment method code must not be blank");
        }
        return new PaymentMethodCode(raw.trim());
    }
}
```

| Aspecto | Realidad |
|---|---|
| Contenido | **sólo el código** (`FORPAG`, `char(2)`). No hay nombre, ni días, ni número de plazos, ni prioridad, ni fecha de primer pago |
| Normalización | `trim()` en la vía validada; el bypass no recorta |
| Longitud | **no** validada en el dominio. El VO acepta cualquier longitud: `payment_method_code_longer_than_two_characters_is_accepted` es un test **en verde** deliberado |
| Techo real | Lo impone la infraestructura: `PurchaseNoteEntityMapper.requireForpagCapacity` (`FORPAG_MAX = 2`) |

> **Por qué el techo no está en el VO.** `FORPAG` es un campo **round-trip** (ADR-009
> §2.9): el código viaja impreso en la factura que produce el ERP externo, así que **no
> se puede truncar**. Un truncado silencioso produciría un albarán que cuadra contra el
> ERP y una factura que no. La consecuencia es que el error aparece **en el adaptador**, y
> no en el dominio: el dominio no conoce la capacidad de la columna.

El nombre de la forma de pago **no viaja**: se rehidrata desde el catálogo
(`FORPAG.des`) sólo cuando hace falta, y el albarán de compra no lo expone.

### 2.5 Importes

Tres `MonetaryAmount` en la cabecera:

| Accessor | Concepto | Columna Wingest | Origen |
|---|---|---|---|
| `taxableBase()` | Base imponible | `IMPBAS1` | `IMPBAS1` |
| `vatAmount()` | Cuota de IVA | `IMPIVA1` | `IMPIVA1` |
| `totalAmount()` | Importe total | `TOTFAC` | `TOTFAC` |

El dominio **custodia** la coherencia entre la base imponible y las líneas (A1) y **no
calcula** ninguna de las tres cifras:

- No hay tipo impositivo en el modelo: no se deriva la cuota desde un porcentaje.
- No se verifica que `totalAmount == taxableBase + vatAmount`.
- No se verifica que `vatAmount == taxableBase × tipo`.

Las tres son **datos que Datom envía**, y el agregado los transporta. La consecuencia
práctica es que una cabecera con `totalAmount` incoherente con sus dos importes es
**válida** para el dominio y llega intacta al ERP externo.

### 2.6 Líneas

`private final List<PurchaseNoteLine> lines;`

| Superficie | Comportamiento |
|---|---|
| Constructor canónico (bypass) | `lines == null` → `List.of()`; si no, `List.copyOf(lines)` — **copia defensiva** |
| `create(...)` | `lines == null` o vacía → `InvalidPurchaseNoteException("a purchase note must have at least one line")` (P8) |
| Accessor | `lines()` devuelve la lista inmutable |

> **Por qué la copia defensiva también en el bypass.** `List.copyOf` rechaza `null` como
> elemento, de modo que la lista expuesta por `lines()` nunca contiene una línea `null`.
> Verificado en `PurchaseNoteTest.purchase_note_lines_are_copied_defensively_on_bypass_construction`.

---

## 3. Importes, cantidades y escala

### 3.1 `MonetaryAmount`

```java
public record MonetaryAmount(BigDecimal value) { … }
```

| Regla | Valor | Test |
|---|---|---|
| No nulo | `value == null` → `InvalidPurchaseNoteValueException("monetary amount must not be null")` | `monetary_amount_with_null_value_is_rejected` |
| **No negativo** | `value.signum() < 0` → `InvalidPurchaseNoteValueException("monetary amount must not be negative")` | `a_negative_monetary_amount_is_rejected` |
| Escala de dominio | 2 decimales, redondeo `HALF_UP` | `a_monetary_amount_rounds_a_recurring_decimal_half_up` |
| Igualdad | **numérica**, insensible a la escala (`value.compareTo(...) == 0`) | `monetary_amount_equality_is_scale_insensitive` |
| Suma | `plus(other)` devuelve un importe **ya redondeado** a escala 2 | `monetary_amount_plus_sums_two_amounts_at_scale_two` |

El rechazo del importe negativo está **justificado en el código** y es una decisión de
diseño, no un accidente:

```java
// A negative amount is rejected: the purchase note has no credit or rectifying series, so a
// negative monetary amount is not representable (ADR-054).
```

El albarán de compra **no tiene serie rectificativa** en su dominio (`SERFAC` es una
constante de infraestructura, §6.2), de modo que un abono no es representable en el
modelo.

`MonetaryAmount` **no** implementa `Comparable`: expone `compareTo(MonetaryAmount)` y
`isEqualTo(MonetaryAmount)` como métodos propios. El nombre no reserva el contrato de
`Comparable` para una futura reordenación de la colección.

### 3.2 `Quantity`

```java
public record Quantity(BigDecimal value) {

    // The scale of a purchase note quantity: six decimals. It is the scale of this module and it
    // is not the scale of the sales note quantity, which is three (ADR-054).
    private static final int SCALE = 6;
```

| Regla | Valor | Test |
|---|---|---|
| No nula | `value == null` → `InvalidPurchaseNoteValueException("quantity must not be null")` | `quantity_with_null_value_is_rejected` |
| **No negativa** | `value.signum() < 0` → `InvalidPurchaseNoteValueException("quantity must not be negative")` | `a_negative_quantity_is_rejected` |
| Escala | **6** decimales, redondeo `HALF_UP` | `a_quantity_keeps_the_six_decimals_of_the_purchase_note` |
| Igualdad | **numérica**, insensible a la escala | `quantity_equality_is_scale_insensitive` |

> **La divergencia de escala es deliberada y documentada.** `sales` usa escala 3 para la
> cantidad y `purchase` usa escala 6. Es una decisión del owner registrada en ADR-054
> §"la escala de la cantidad sigue divergiendo a propósito". La columna `CANPED` del ERP
> externo es `numeric(19,6)`, de modo que la escala del dominio coincide con la de la
> columna en el módulo de compra.

### 3.3 La política compartida de escalas

`shared/domain/valueobjects/money/DecimalScales` es la **única** dueña de la política
decimal del bridge (ADR-054):

| Constante | Valor | Significado |
|---|---|---|
| `MONEY_SCALE` | 2 | Escala de **dominio** de un importe monetario |
| `COLUMN_SCALE` | 6 | Escala **física** de las columnas `numeric(19,6)` de Wingest |
| `ROUNDING_MODE` | `HALF_UP` | Único modo de redondeo del bridge |

La distinción es el punto entero de la clase: **la escala del dominio y la escala de la
columna no son lo mismo**. `MonetaryAmount` lleva escala 2; cuando el adaptador escribe en
`TOTFAC` / `IMPBAS1` / `IMPIVA1` / `PRE` / `PRECOS` / `SUBTOT`, reescala a 6 con
`DecimalScales.scale(value, DecimalScales.COLUMN_SCALE)`.

`DecimalScales.scale(null, …)` devuelve `null` — un importe ausente no es un cero. El
cero explícito se pide con `DecimalScales.zero(scale)`, que es lo que escriben los
mappers cuando la columna no admite `null` (ADR-054).

### 3.4 Los tres importes y la escala: qué llega a cada columna

| Valor de dominio | Escala de dominio | Escala de escritura | Columna |
|---|---|---|---|
| `MonetaryAmount` (cabecera) | 2 | 6 | `TOTFAC`, `IMPBAS1`, `IMPIVA1` |
| `MonetaryAmount` (línea) | 2 | 6 | `PRE`, `PRECOS`, `SUBTOT` |
| `Quantity` (línea) | 6 | 6 | `CANPED`, `CANSER` |

---

## 4. Entidad `PurchaseNoteLine`

`PurchaseNoteLine` es un `record` con **6 componentes**:

```java
public record PurchaseNoteLine(int lineNumber, String productCode, Quantity quantity, MonetaryAmount unitPrice,
                               MonetaryAmount taxableAmount, String description) {

    public PurchaseNoteLine {
        // Compact constructor intentionally empty. See ADR-007.
    }
```

### 4.1 Componente a componente

| Componente | Tipo | Regla en `create(...)` | Significado |
|---|---|---|---|
| `lineNumber` | `int` | `> 0` | Número de línea **dentro** del albarán; es la clave de emparejamiento de la reconciliación y el valor de `NUMLIN` |
| `productCode` | `String` | No nulo ni blanco; se recorta con `trim()` | Código de artículo (`CODART`, `char(20)`) |
| `quantity` | `Quantity` | No nula | Cantidad (`CANPED` y `CANSER`) |
| `unitPrice` | `MonetaryAmount` | No nulo | Precio unitario (`PRE` y `PRECOS`) |
| `taxableAmount` | `MonetaryAmount` | No nulo | Importe de la línea (`SUBTOT`) |
| `description` | `String` | **Sin validación** — opcional | Descripción del modelo (`DESMOD`, `char(100)`) |

> **El nombre de wire del importe de línea es `subtotal`, no `taxableAmount`.** El
> contrato HTTP (`PurchaseNoteLineRequest`) y el comando de aplicación
> (`PurchaseNoteLineCommand`) lo llaman `subtotal`; el dominio lo llama `taxableAmount`.
> Es la única asimetría de nombres entre el contrato y el dominio, y afecta a la
> auditoría: la clave semántica del motor compartido es `LINE_SUBTOTAL`, y el campo
> físico es `SUBTOT`.

### 4.2 La línea no tiene identidad propia

`PurchaseNoteLine` no tiene `id`: su posición en la colección del agregado y su
`lineNumber` son lo que la identifican. Es una **entidad dependiente** en el sentido de
DDD: sus invariantes se evalúan dentro del agregado y su ciclo de vida está subordinado
al de la cabecera.

La reconciliación con el ERP externo (§6.5) empareja las líneas **por número de línea**,
no por identidad de objeto:

```java
// The number of line the mapper writes into NUMLIN: the reconciliation of the gateway pairs
// the lines by this key, so both have to agree on it.
public static Integer toColumnNumber(PurchaseNoteLine line) { … }
```

### 4.3 Lo que la línea **no** tiene

| Ausente | Consecuencia |
|---|---|
| Jerarquía (packs, extensiones, componente principal) | No hay `LineHierarchy`, ni `LineRole`, ni `parentLineNumber`. Las líneas del albarán de compra son **planas** |
| Trazabilidad (nº de serie, lote, asignación por lote) | No hay `SerialNumber` ni `BatchNumber`. El ERP externo no los recibe |
| Tipo de IVA de la línea | `TIPIVAART` se escribe como **cadena vacía**: el dominio no transporta la categoría impositiva |
| Descuento de línea | `TANDTO` se escribe como **cero a escala 2** |
| Almacén | `CODALM` se escribe como **cadena vacía** |
| Fecha de línea | No hay `FECLIN`: la fecha es la de la cabecera |
| Comentario de línea | No hay columna de comentario |

### 4.4 El truncado de la descripción

`DESMOD` es `char(100)` y `PurchaseNoteDefaults.DESMOD_MAX = 100`. El truncado lo hace
`PurchaseNoteLineItemMapper`:

```java
target.setDesmod(MappingUtils.truncate(description(line), PurchaseNoteDefaults.DESMOD_MAX));
```

La descripción es un campo **derivado** (no round-trip) a efectos de ADR-009: el puente
lo puede truncar sin romper la trazabilidad del documento. En la auditoría, la
descripción de la línea es la **única** columna marcada `TRUNCATABLE`, y una descripción
que el ERP externo truncó se reporta como **`WARNING`**, no como `ERROR`
(`PurchaseNoteAuditSnapshotMapperTest.a_description_that_the_erp_truncated_is_reported_as_a_warning`).

### 4.5 La cantidad se escribe dos veces

El dominio tiene **una** cantidad por línea, pero la tabla `albfaclp` tiene **dos**
columnas de cantidad:

```java
target.setCanped(quantity(line));   // cantidad pedida
target.setCanser(quantity(line));   // cantidad servida
```

Ambas reciben el mismo valor, porque el albarán de compra no distingue entre lo pedido y
lo servido. La auditoría compara **las dos** columnas por separado
(`ORDERED_QUANTITY` y `SHIPPED_QUANTITY`), de modo que una divergencia entre ellas en el
ERP externo se reporta como discrepancia de línea aunque el valor de origen sea el mismo.

---

## 5. Catálogo de invariantes del agregado

Las invariantes se numeran por audiencia: **P** para la cabecera y la línea (el agregado),
**A** para las de agregación (reglas *entre* cabecera y líneas), **V** para las de los
value objects.

### 5.1 Invariantes de cabecera (`PurchaseNote.create(...)`)

| # | Invariante | Fallo | Mensaje |
|---|---|---|---|
| **P1** | `id` no nulo | `InvalidPurchaseNoteException` | `purchase note id must not be null` |
| **P2** | `issueDate` no nula | `InvalidPurchaseNoteException` | `purchase note issueDate must not be null` |
| **P3** | `providerCode` no nulo | `InvalidPurchaseNoteException` | `purchase note providerCode must not be null` |
| **P4** | `paymentMethodCode` no nulo | `InvalidPurchaseNoteException` | `purchase note paymentMethodCode must not be null` |
| **P5** | `taxableBase` no nulo | `InvalidPurchaseNoteException` | `purchase note taxableBase must not be null` |
| **P6** | `vatAmount` no nulo | `InvalidPurchaseNoteException` | `purchase note vatAmount must not be null` |
| **P7** | `totalAmount` no nulo | `InvalidPurchaseNoteException` | `purchase note totalAmount must not be null` |
| **P8** | `lines` no nula y **no vacía** | `InvalidPurchaseNoteException` | `a purchase note must have at least one line` |

### 5.2 Invariantes de agregación

| # | Invariante | Fallo |
|---|---|---|
| **A1** | La base imponible de la cabecera es **exactamente** la suma de los importes de las líneas (`taxableBase.compareTo(sum) == 0`) | `InvalidPurchaseNoteException("purchase note taxable base <valor> does not match the sum of its lines <valor>")` |

El mensaje incluye **los dos valores**, que es lo que permite a un humano corregir el
payload sin abrir el código.

### 5.3 Invariantes de línea (`PurchaseNoteLine.create(...)`)

| # | Invariante | Fallo | Mensaje |
|---|---|---|---|
| **P9** | `lineNumber > 0` | `InvalidPurchaseNoteValueException` | `line number must be greater than 0` |
| **P10** | `productCode` no nulo ni blanco; se normaliza con `trim()` | `InvalidPurchaseNoteValueException` | `product code must not be blank` |
| **P11** | `quantity` no nula | `InvalidPurchaseNoteValueException` | `quantity must not be null` |
| **P12** | `unitPrice` no nula | `InvalidPurchaseNoteValueException` | `unit price must not be null` |
| **P13** | `taxableAmount` no nula | `InvalidPurchaseNoteValueException` | `taxable amount must not be null` |
| — | `description` **opcional**, sin ninguna regla | — | — |

### 5.4 Invariantes de value object

| # | VO | Invariante | Test |
|---|---|---|---|
| **V1** | `PurchaseNoteId` | `exercise` y `number` no nulos | `purchase_note_id_rejects_a_null_exercise`, `purchase_note_id_rejects_a_null_number` |
| **V2** | `PurchaseNoteNumber` | `value > 0` | `purchase_note_number_with_zero_is_rejected`, `purchase_note_number_with_negative_value_is_rejected` |
| **V3** | `MonetaryAmount` | No nulo, **no negativo**, escala 2 `HALF_UP` | `monetary_amount_with_null_value_is_rejected`, `a_negative_monetary_amount_is_rejected`, `a_monetary_amount_rounds_a_recurring_decimal_half_up` |
| **V4** | `Quantity` | No nula, **no negativa**, escala 6 `HALF_UP` | `quantity_with_null_value_is_rejected`, `a_negative_quantity_is_rejected`, `a_quantity_keeps_the_six_decimals_of_the_purchase_note` |
| **V5** | `PaymentMethodCode` | No nulo ni blanco; recortado | `payment_method_code_with_blank_value_is_rejected`, `payment_method_code_is_trimmed` |
| **V6** | `Exercise` (shared) | 2 o 4 dígitos | `purchase_note_id_rejects_an_exercise_with_three_digits` |
| **V7** | `Code` (shared) | `value > 0` | `provider_code_with_zero_is_rejected_by_the_canonical_code` |

### 5.5 Qué **no** garantiza el bypass

El camino de bypass (constructor canónico) **no ejecuta ninguna** invariante:

| Invariante | ¿La garantiza el bypass? | Consecuencia |
|---|---|---|
| P1–P8 (obligatoriedad de cabecera, líneas no vacías) | **No** | Un `PurchaseNote` hidratado puede tener `lines` vacía y sub-objetos `null` |
| A1 (cuadre de la base imponible) | **No** | Una nota con la base imponible descuadrada se hidrata sin error |
| P9–P13 (integridad de la línea) | **No** | Una línea con `lineNumber == 0` o `productCode` vacío se hidrata sin error |
| V3, V4 (no negativo) | **No** | Un importe o una cantidad negativa puede llegar por la vía de rehidratación |

**Esto es intencionado** (ADR-007 §3.7): una fila legacy que no cumple una invariante
introducida hoy debe seguir siendo legible. El coste es que el agregado, por sí solo,
**no garantiza que lo que lea de Wingest sea coherente** — sólo garantiza que lo que
**Datom** envíe lo sea.

La redacción de la agregación es coherente con esto: `PurchaseNote.create` valida A1 con
`compareTo` sobre `MonetaryAmount`, cuyo `equals` es numérico e insensible a la escala.
Una base imponible `30.00` y una suma de líneas `30` son la misma cifra.

---

## 6. Persistencia real en Wingest

### 6.1 Topología

```
albfaccp  ──1:N──▶  albfaclp
(CAN, EJEALB, NUMALB)   (CAN, EJEALB, NUMALB) + NUMLIN + IDLINEA
```

| Entidad JPA | Tabla | Clave primaria |
|---|---|---|
| `PurchaseNoteEntity` | `albfaccp` | `@EmbeddedId PurchaseNoteEntityId` → `(CAN, EJEALB, NUMALB)` |
| `PurchaseNoteLineEntity` | `albfaclp` | `@Id @GeneratedValue(IDENTITY) IDRECNO` |

La entidad de cabecera se descompone en **7 `@Embeddable`** por bloques: `id`,
`identification`, `billing`, `audit`, `dates`, `commercialConditions`, `totals`. La de
línea, en **3**: `identification`, `item`, `pricing`.

La entidad de línea tiene además una navegación `@ManyToOne(fetch = LAZY)` a la cabecera,
construida con `@JoinColumn(..., insertable = false, updatable = false)`: es de **solo
lectura**, porque `CAN` / `EJEALB` / `NUMALB` son columnas escribibles que pertenecen al
`@Embedded` de identificación.

### 6.2 Mapeo de la cabecera — "concepto de dominio ↔ columna física"

| Concepto | Columna | Tipo SQL | Origen del valor |
|---|---|---|---|
| Canal | `CAN` | `char(2)` | **Constante** `PurchaseNoteDefaults.CHANNEL = "B"` (ADR-049) |
| Ejercicio | `EJEALB` | `numeric(2,0)` | `toStoredExercise(exercise)` = `value % 100` (ADR-037) |
| Número de albarán | `NUMALB` | `numeric(7,0)` | `id.number().value()` |
| Código de proveedor | `CODPRO` | `numeric(7,0)` | `providerCode().value()` |
| Serie de facturación | `SERFAC` | `numeric(2,0)` | **Constante** `SERFAC_MAIN = 1` — el albarán de compra no tiene serie en el dominio |
| Ejercicio de facturación | `EJEFAC` | `numeric(2,0)` | **Constante** `0` — el puente nunca factura |
| Número de factura | `NUMFAC` | `numeric(7,0)` | **Constante** `0` — una nota nace *no facturada* |
| Fecha de emisión | `FECALB` | `datetime` | `issueDate` al inicio del día |
| Fecha de pedido | `FECPED` | `datetime` | **el mismo** `issueDate` al inicio del día |
| Usuario | `CODUSU` | `char(4)` | **Constante** `USER_CODE = "TML"` |
| Flag de comunicación | `COMUNICA` | `char(1)` | **Constante** `"0"` |
| Semana | `SEMANA` | `numeric(2,0)` | **Constante** `0` |
| Identificador técnico de compra | `idcompra` | `numeric(18,0)` | **Contador** `IDCOMPRA` (ADR-026) |
| Forma de pago | `FORPAG` | `char(2)` | `paymentMethodCode().value()` — con la guarda `requireForpagCapacity` |
| Importe total | `TOTFAC` | `numeric(19,6)` | `totalAmount()` a escala 6 |
| Base imponible 1 | `IMPBAS1` | `numeric(19,6)` | `taxableBase()` a escala 6 |
| Cuota de IVA 1 | `IMPIVA1` | `numeric(19,6)` | `vatAmount()` a escala 6 |

**El truncado de la forma de pago.** `FORPAG` es `char(2)` y `FORPAG_MAX = 2`. La guarda
es explícita y vive en el mapper, **no** en la proyección:

```java
public static void requireForpagCapacity(PaymentMethodCode paymentMethodCode) {
    int actual = paymentMethodCode.value().length();
    if (actual > FORPAG_MAX) {
        throw new PaymentMethodCodeTooLongException(FORPAG_MAX, actual);
    }
}
```

Y la invoca el gateway **antes de cualquier otra cosa** — antes de la búsqueda, antes de
consumir contadores y antes de escribir una fila:

```java
// The capacity of the payment method column is checked before anything else: the note is
// rejected before the lookup, before the counters are consumed and before a row is written.
PurchaseNoteEntityMapper.requireForpagCapacity(note.paymentMethodCode());
```

> **Por qué la guarda no está en la proyección de auditoría.** El lado *esperado* de la
> auditoría se construye con los **escritores reales** del ERP. Si la proyección lanzara
> la excepción, la auditoría **rompería** en lugar de **informar** de la discrepancia. La
> excepción se lanza, por tanto, en el camino de escritura, y la auditoría la reporta
> como discrepancia de columna.

### 6.3 Mapeo de la línea — "concepto de dominio ↔ columna física"

| Concepto | Columna | Tipo SQL | Origen del valor |
|---|---|---|---|
| Identificador de fila | `IDRECNO` | `int IDENTITY` | **La base de datos** — la entidad no lo asigna |
| Canal | `CAN` | `char(2)` | **Constante** `"B"` — el de su cabecera |
| Ejercicio | `EJEALB` | `numeric(2,0)` | `toStoredExercise(note.id().exercise())` |
| Número de albarán | `NUMALB` | `numeric(7,0)` | `note.id().number().value()` |
| Número de línea | `NUMLIN` | `int` | `lineNumber()` — la clave de emparejamiento |
| Identificador de línea | `IDLINEA` | `int` | **Contador** `IDLINEA` (ADR-026) |
| Código de artículo | `CODART` | `char(20)` | `productCode()` |
| Descripción del modelo | `DESMOD` | `char(100)` | `description()`, **truncada a 100** |
| Cantidad pedida | `CANPED` | `numeric(19,6)` | `quantity()` a escala 6 |
| Cantidad servida | `CANSER` | `numeric(19,6)` | `quantity()` a escala 6 — el mismo valor |
| Almacén | `CODALM` | `char(5)` | **Constante** `""` — el dominio no transporta almacén |
| Precio | `PRE` | `numeric(19,6)` | `unitPrice()` a escala 6 |
| Precio de coste | `PRECOS` | `numeric(19,6)` | `unitPrice()` a escala 6 — el mismo valor |
| Importe de línea | `SUBTOT` | `numeric(19,6)` | `taxableAmount()` a escala 6 |
| Porcentaje de descuento | `TANDTO` | `numeric(6,2)` | **Constante** `0` a escala 2 |
| Tipo de IVA del artículo | `TIPIVAART` | `char(1)` | **Constante** `""` — el dominio no transporta categoría impositiva |

**Los tres "dobles" de la cabecera de compra.** `PRE`/`PRECOS`, `CANPED`/`CANSER` y
`FECALB`/`FECPED` reciben el **mismo** valor de origen. El motivo es que el modelo de
dominio no distingue esos conceptos; el ERP externo sí tiene las columnas.

### 6.4 Los tres contadores (ADR-026)

El módulo de compra usa **las dos familias** de contadores de `newcontador`, y el
compilador impide mezclarlas porque son tipos distintos:

| Contador | Familia | Tipo | Clave | Cómo lo asigna el puente |
|---|---|---|---|---|
| `IDCOMPRA` | **Secuencia técnica** de Wingest | `TechnicalSequenceKey.forPurchaseId()` | `("ZZ", 99, "IDCOMPRA")` | `nextValue` → `increment` atómico. **No** lo conoce Datom |
| `NUMALBPRO` | **Contador de dominio** de Datom | `DomainCounterKey.forPurchaseNote(storedExercise)` | `("B", <ejercicio 2 dígitos>, "NUMALBPRO")` | `ensureAndAdvance` — sólo avanza si el número recibido es **mayor**. El puente **nunca** genera un `+1` |
| `IDLINEA` | **Secuencia técnica** de Wingest | `TechnicalSequenceKey.forLineId()` | `("ZZ", 99, "IDLINEA")` | `nextLineIds(count)` — reserva **un bloque** de identificadores en una única escritura atómica |

> **Por qué `NUMALBPRO` es un contador de dominio.** El número del albarán de compra lo
> posee Datom. El puente lo transporta y **avanza el contador almacenado** para que la próxima
> serie que Datom asigne no colisione. El propio tipo `DomainCounterKey` lo documenta:
> *"Datom owns the number, so the bridge never generates it and only advances the stored
> value when the incoming number is strictly greater"*.

> **Por qué `IDLINEA` se reserva en bloque.** Las líneas de una nota se insertan de
> golpe: reservar N identificadores en una sola escritura atómica es más barato y evita
> que dos sincronizaciones concurrentes intercalen identificadores.

### 6.5 Reconciliación de las líneas

La actualización de una nota existente **no borra y reescribe** las líneas: las
**reconcilia por número de línea**.

```
entrantes:   [1, 2, 4]
almacenadas: [1, 2, 3]
                    ──► la 3 se elimina; la 4 es nueva y recibe un IDLINEA reservado
```

| Situación | Comportamiento |
|---|---|
| La línea sobrevive | Conserva su `IDRECNO` **y** su `IDLINEA`; sólo se reescribe su contenido |
| La línea desaparece | Se borra ella sola (`deleteAll` del subconjunto), nunca el bloque entero |
| La línea es nueva | Recibe un `IDLINEA` del bloque reservado |
| No hay líneas nuevas | **No se reserva ningún identificador** |

Y al final, el gateway **verifica** la reconciliación en lugar de asumirla:

```java
// A reconciliation that does not land exactly the expected lines is an incomplete
// reconciliation, so it is detected instead of being assumed.
if (!actual.equals(expected)) {
    throw new IllegalStateException("Purchase note " + exercise + "/" + number
            + " holds the lines " + actual + " instead of the expected " + expected);
}
```

### 6.6 Creación frente a actualización

| | Creación | Actualización |
|---|---|---|
| Cuándo | la clave `(CAN, EJEALB, NUMALB)` no está en el ERP | la clave está |
| Contadores | consume `IDCOMPRA`, avanza `NUMALBPRO` y reserva el bloque de `IDLINEA` | **no toca ningún contador** (salvo que haya líneas nuevas) |
| Cabecera | `saveAndFlush` — la cabecera debe existir antes que las líneas (FK) | `save` sobre la fila cargada: conserva `CAN`, `EJEALB`, `NUMALB`, `EJEFAC`, `NUMFAC` e `idcompra` |
| Líneas | inserción de todas | reconciliación por `NUMLIN` |
| Estado de facturación | se relee y se aborta con `PurchaseNoteAlreadyInvoicedException` si `NUMFAC > 0` | se relee y se aborta con `PurchaseNoteAlreadyInvoicedException` si `NUMFAC > 0` |

El flujo completo de `save` es:

```
requireForpagCapacity(code)      ← la guarda de round-trip, antes de nada
  → buscar por (CAN, EJEALB, NUMALB)
      ├─ no existe → create(...)  → contadores → cabecera → líneas
      └─ existe    → update(...)  → revalidar facturación → reconciliar → verificar
```

### 6.7 Borrado en cascada

`DeletePurchaseNoteUseCase` y `WingestPurchaseNoteGateway.delete` implementan el orden
que exige la FK de `albfaclp` → `albfaccp`:

```
1. exists(id)            → si no existe: 404, sin tocar nada
2. isAlreadyInvoiced(id)  → si está facturada: 409
3. releer el estado de facturación DENTRO de la transacción de borrado
4. borrar las líneas  (deleteAll + flush)
5. borrar la cabecera
```

El paso 3 es la **revalidación** que exige RF-8c: entre la validación preliminar y el
borrado, la nota puede haberse facturado. Y el orden de la lectura del estado es
deliberado:

> *"The absence of the note is checked first: an absent row carries no invoice number, so
> the billing state of a note that does not exist is always 'not invoiced'. A 409 on a
> note that does not exist would be a misdiagnosis."*

La cascada del esquema es una **red de seguridad**, no el mecanismo: el mecanismo es el
borrado ordenado.

---

## 7. Casos de uso y contrato HTTP

### 7.1 Puertos

`purchase/application/ports/` contiene **cinco** interfaces:

| Puerto | Métodos | Implementación | ¿Depende del vendor? |
|---|---|---|---|
| `ErpPurchaseNoteGateway` | `isAlreadyInvoiced`, `save`, `exists`, `delete` | `WingestPurchaseNoteGateway` | **Sí** (`erp.adapter=wingest`) |
| `ErpPurchaseNoteAuditGateway` | `expectedSnapshot`, `findSnapshot`, `findDocumentKeysByDateRange` | `WingestPurchaseNoteAuditGateway` | **Sí** (`erp.adapter=wingest`) |
| `ErpPurchaseProviderReferenceGateway` | `existsProvider(Code)` | `ProviderReferenceGateway` | **No** (ADR-048) |
| `ErpPurchasePaymentMethodReferenceGateway` | `existsPaymentMethod(PaymentMethodCode)` | `PaymentMethodReferenceGateway` | **No** (ADR-048) |
| `ErpPurchaseProductReferenceGateway` | `existsProduct(String)` | `ProductReferenceGateway` | **No** (ADR-048) |

Los tres adaptadores de referencia son **neutrales de vendor**: delegan en la API pública
de los módulos dueños — `LocateProviderUseCase` (`provider`),
`LocatePaymentMethodUseCase` (`shared`), `LocateProductUseCase` (`catalog`) — y **no**
están atados al selector `erp.adapter`. El único que decide si el proveedor existe es
`purchase`, no el ERP externo.

`ProductReferenceGateway.existsProduct` tiene un detalle fino: si el código del artículo
no supera el invariante de `ProductSku`, **responde `false` sin preguntar al ERP**, porque
un código que la columna `char(20)` del ERP externo no puede contener no puede existir
allí. La respuesta correcta es "no existe", no "error de la petición".

### 7.2 Casos de uso

Los tres casos de uso son **clases concretas** sin interfaz propia (ADR-059):

| Caso de uso | Fichero | Puerto(s) de salida | Resultado |
|---|---|---|---|
| `SyncPurchaseNoteUseCase` | `application/usecase/` | `ErpPurchaseNoteGateway` + los 3 de referencia | `Result<PurchaseNoteId, PurchaseNoteSyncError>` |
| `DeletePurchaseNoteUseCase` | `application/usecase/` | `ErpPurchaseNoteGateway` | `Result<Void, PurchaseNoteDeleteError>` |
| `AuditPurchaseNoteUseCase` | `application/usecase/` | `ErpPurchaseNoteAuditGateway` (vía `PurchaseNoteAuditor`) | `AuditResultDto` — el contrato canónico de `shared/application/audit/http/` (ADR-062) |
| `AuditPurchaseNoteBatchUseCase` | `application/usecase/` | `ErpPurchaseNoteAuditGateway` (vía `PurchaseNoteAuditor`) | `AuditBatchResultDto` — el mismo contrato canónico (ADR-062) |

`PurchaseNoteAuditor` es un colaborador de aplicación (no un caso de uso) que encapsula la
comparación de snapshots; el caso de uso por lotes lo **orquesta**, no lo reimplementa
(ADR-046).

### 7.3 El vocabulario cerrado de errores de sincronización

`PurchaseNoteSyncError` es una interfaz `sealed` con **6** implementaciones:

| Error | HTTP | `error` | Mensaje |
|---|---|---|---|
| `AlreadyInvoiced` | 409 | `already_invoiced` | `Purchase note '<ejercicio>/<número>' is already invoiced in the external ERP` |
| `ProviderNotFound` | 422 | `provider_not_found` | `Provider <código> not found in the external ERP` |
| `PaymentMethodNotFound` | 422 | `payment_method_not_found` | `Payment method <código> not found in the external ERP` |
| `ProductNotFound` | 422 | `product_not_found` | `Product <código> not found in the external ERP` |
| `DomainValidationError` | 422 | `validation` | el mensaje de la excepción de dominio |
| `MalformedPayload` | 400 | `validation` | el mensaje de la excepción de payload |

El `catch` del caso de uso es **por clase de excepción**, no por mensaje:

```java
try {
    purchaseNote = PurchaseNoteCommandMapper.toDomain(command, PurchaseNoteCommandMapper.Construction.VALIDATED);
} catch (MalformedPayloadException ex) {
    return new Result.Error<>(new PurchaseNoteSyncError.MalformedPayload(ex.getMessage()));
} catch (DomainException ex) {
    return new Result.Error<>(new PurchaseNoteSyncError.DomainValidationError(ex.getMessage()));
}
```

### 7.4 Endpoints

Los tres controllers se publican con `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`
(ADR-052): un fallo de cableado rompe el arranque en lugar de borrar el endpoint en
silencio del OpenAPI.

| Método | Ruta | Éxito | Errores |
|---|---|---|---|
| `POST` | `/api/purchase-notes/sync` | 200 `SyncPurchaseNoteResponse(exercise, number)` | 400 `validation` · 409 `already_invoiced` · 422 `provider_not_found` / `payment_method_not_found` / `product_not_found` / `validation` · 503 `technical_error` |
| `DELETE` | `/api/purchase-notes/{exercise}/{number}` | 204 sin cuerpo | 400 `validation` · 404 `not_found` · 409 `already_invoiced` · 422 `validation` · 503 `technical_error` |
| `POST` | `/api/purchase-notes/audit` | 200 `AuditResultDto` | 400 `validation` · 422 `validation` · 503 `technical_error` |
| `POST` | `/api/purchase-notes/audit/batch` | 200 `AuditBatchResultDto` | 400 `validation` (rango invertido) · 422 `validation` · 503 `technical_error` |

Todos ellos exigen `Bearer` token: sin él, **401**.

> **El borrado devuelve 204, no 200.** A diferencia de la sincronización, el borrado no
> transporta ninguna identidad de vuelta.

### 7.5 La auditoría de consistencia

El motor de auditoría es **compartido**: vive en `shared/application/audit/`
(`AuditSnapshot`, `AuditSnapshotComparator`, ADR-045) y lo usan `sales` y `purchase`. El
módulo `purchase` aporta el **snapshot**: una proyección de 6 columnas de cabecera y 8 de
línea, con claves **semánticas** (`AuditColumnKey`), nunca con nombres físicos.

**Cabecera (6 columnas comparables)**

| Clave semántica | Columna física | Tipo |
|---|---|---|
| `PROVIDER_CODE` | `CODPRO` | `EXACT` |
| `PAYMENT_METHOD` | `FORPAG` | `EXACT` |
| `ISSUE_DATE` | `FECALB` | `EXACT` |
| `TAX_BASE_1` | `IMPBAS1` | `EXACT` |
| `TAX_AMOUNT_1` | `IMPIVA1` | `EXACT` |
| `TOTAL_AMOUNT` | `TOTFAC` | `EXACT` |

**Línea (8 columnas comparables)**

| Clave semántica | Columna física | Tipo |
|---|---|---|
| `LINE_NUMBER` | `NUMLIN` | `EXACT` |
| `ARTICLE_CODE` | `CODART` | `EXACT` |
| `LINE_DESCRIPTION` | `DESMOD` | **`TRUNCATABLE`** |
| `ORDERED_QUANTITY` | `CANPED` | `EXACT` |
| `SHIPPED_QUANTITY` | `CANSER` | `EXACT` |
| `UNIT_PRICE` | `PRE` | `EXACT` |
| `UNIT_COST` | `PRECOS` | `EXACT` |
| `LINE_SUBTOTAL` | `SUBTOT` | `EXACT` |

El lado **esperado** se construye con los **escritores reales** del ERP
(`PurchaseNoteEntityMapper.toEntity` + `PurchaseNoteLineEntityMapper.toEntity`), de modo
que ambos lados de la comparación están normalizados exactamente igual y la comparación
es **exacta** y no aproximada. Por eso la auditoría no puede lanzar la excepción de
`FORPAG`: eso se reporta como una discrepancia de columna.

| Discrepancia | Significado |
|---|---|
| `NOTE_MISSING_IN_ERP` | El albarán no está en el ERP externo. Es un **informe**, no un error (RF-8d) |
| `NOTE_UNEXPECTED_IN_ERP` | El ERP externo tiene un albarán en el rango que Datom no envió (sólo batch) |
| `HEADER_FIELD_MISMATCH` | Una columna de cabecera difiere |
| `LINE_FIELD_MISMATCH` | Una columna de línea difiere |
| `LINE_MISSING_IN_ERP` | Datom envió una línea que el ERP externo no tiene |
| `LINE_UNEXPECTED_IN_ERP` | El ERP externo tiene una línea que Datom no envió |

**La auditoría es de solo lectura.** El adaptador `WingestPurchaseNoteAuditGateway` no
escribe ninguna fila, no borra ninguna y **no reserva ningún contador**: usa un
`ID_COMPRA_DUMMY = 0L` y un `ID_LINEA_DUMMY = 0` al construir el lado esperado. Está
verificado en `WingestPurchaseNoteAuditGatewayTest.the_audit_never_writes_and_never_reserves_an_identifier`.

El rango del batch es **inclusivo por día** y la consulta es **semiabierta**
(`>= from` y `< toExclusive`), de modo que el último día del rango se alcanza completo.

**El contrato HTTP de la auditoría es canónico y compartido con `sales`** (ADR-062): los
cuatro DTOs que lo definen (`AuditResultDto`, `AuditDiscrepancyDto`, `AuditBatchResultDto`,
`AuditUnexpectedNoteDto`) viven en `shared/application/audit/http/` y los dos módulos los
producen en su propia capa de aplicación. El informe por lotes es `{from, to, results,
unexpectedInErp}` y el hallazgo de `unexpectedInErp` publica `type`, `documentKey` y
`severity`: **ninguna** columna física de `albfaccp` (`CAN`, `EJEALB`, `NUMALB`, `FECALB`,
`CODPRO`, `TOTFAC`) sale del adaptador —la lectura por rango sólo proyecta la clave natural
del documento (`findDocumentKeysByDateRange`).

---

## 8. Verificación y trazabilidad

### 8.1 Ficheros del dominio documentados

```
purchase/src/main/java/com/digalco/erp/purchase/domain/
├── model/
│   ├── PurchaseNote.java          raíz del agregado (8 campos, P1–P8, A1)
│   ├── PurchaseNoteLine.java      entidad interna de línea (6 componentes, P9–P13)
│   └── vo/                        5 value objects propios del módulo
│       ├── MonetaryAmount.java    importe, escala 2, no negativo, sin moneda
│       ├── PaymentMethodCode.java código de forma de pago, no vacío, recortado
│       ├── PurchaseNoteId.java    identidad (exercise + number)
│       ├── PurchaseNoteNumber.java número de albarán, > 0
│       └── Quantity.java          cantidad, escala 6, no negativa
└── exception/
    ├── InvalidPurchaseNoteException.java       regla de negocio → 422
    └── InvalidPurchaseNoteValueException.java  formato/rango → 400
```

**VOs compartidos utilizados** (`shared/domain/valueobjects/`):

```
fiscal/Exercise    identity/Code    money/DecimalScales
```

**Puertos** (`purchase/src/main/java/com/digalco/erp/purchase/application/ports/`):

```
ErpPurchaseNoteGateway.java                isAlreadyInvoiced · save · exists · delete
ErpPurchaseNoteAuditGateway.java           expectedSnapshot · findSnapshot · findDocumentKeysByDateRange
ErpPurchaseProviderReferenceGateway.java   existsProvider
ErpPurchasePaymentMethodReferenceGateway.java  existsPaymentMethod
ErpPurchaseProductReferenceGateway.java    existsProduct
```

### 8.2 Matriz de trazabilidad invariante ↔ test

| Invariante | Test | Fichero |
|---|---|---|
| **P1** `id` no nulo | `purchase_note_id_rejects_a_null_exercise`, `purchase_note_id_rejects_a_null_number` | `PurchaseNoteTest` |
| **P2** `issueDate` no nula | `both_constructions_reject_a_null_issue_date_with_the_same_message` | `PurchaseNoteCommandMapperTest` |
| **P3** `providerCode` no nulo | `purchase_note_with_null_taxable_base_is_rejected` (mismo `requireNonNull`) | `PurchaseNoteTest` |
| **P4** `paymentMethodCode` no nulo | `a_blank_payment_method_wins_over_the_aggregate_invariants_in_both_constructions` | `PurchaseNoteCommandMapperTest` |
| **P5** `taxableBase` no nulo | `purchase_note_with_null_taxable_base_is_rejected` | `PurchaseNoteTest` |
| **P6** `vatAmount` no nulo | — (cubierto por el mismo `requireNonNull`) | `PurchaseNoteTest` |
| **P7** `totalAmount` no nulo | — (cubierto por el mismo `requireNonNull`) | `PurchaseNoteTest` |
| **P8** `lines` no vacía | `purchase_note_without_lines_is_rejected` | `PurchaseNoteTest` |
| **A1** cuadre de la base imponible | `purchase_note_with_line_sum_different_from_taxable_base_is_rejected` | `PurchaseNoteTest` |
| **A1** (en la vía validada del mapper) | `validated_construction_rejects_an_inconsistent_taxable_base` | `PurchaseNoteCommandMapperTest` |
| **A1** (en la vía de bypass) | `bypass_construction_keeps_an_inconsistent_taxable_base` | `PurchaseNoteCommandMapperTest` |
| **P9** `lineNumber > 0` | — (cubierto por `PurchaseNoteLine.create`) | `PurchaseNoteTest` |
| **P10** `productCode` no vacío | — (cubierto por `PurchaseNoteLine.create`) | `PurchaseNoteTest` |
| **P11–P13** obligatoriedad de la línea | — (cubierto por `PurchaseNoteLine.create`) | `PurchaseNoteTest` |
| **V1** `PurchaseNoteId` | `purchase_note_id_rejects_a_null_exercise`, `purchase_note_id_rejects_a_null_number` | `PurchaseNoteTest` |
| **V1** (verbatim del ejercicio) | `purchase_note_id_keeps_the_four_digit_exercise_verbatim`, `purchase_note_id_keeps_the_two_digit_exercise_verbatim` | `PurchaseNoteTest` |
| **V2** `PurchaseNoteNumber > 0` | `purchase_note_number_with_zero_is_rejected`, `purchase_note_number_with_negative_value_is_rejected`, `purchase_note_number_with_positive_value_is_accepted` | `PurchaseNoteTest` |
| **V3** `MonetaryAmount` no nulo | `monetary_amount_with_null_value_is_rejected` | `PurchaseNoteTest` |
| **V3** no negativo | `a_negative_monetary_amount_is_rejected` | `PurchaseNoteDecimalPolicyTest` |
| **V3** escala 2 `HALF_UP` | `a_monetary_amount_rounds_a_recurring_decimal_half_up`, `monetary_amount_plus_sums_two_amounts_at_scale_two` | `PurchaseNoteDecimalPolicyTest`, `PurchaseNoteTest` |
| **V3** igualdad numérica | `monetary_amount_equality_is_scale_insensitive` | `PurchaseNoteTest` |
| **V4** `Quantity` no nula | `quantity_with_null_value_is_rejected` | `PurchaseNoteTest` |
| **V4** no negativa | `a_negative_quantity_is_rejected` | `PurchaseNoteDecimalPolicyTest` |
| **V4** escala 6 | `a_quantity_keeps_the_six_decimals_of_the_purchase_note` | `PurchaseNoteDecimalPolicyTest` |
| **V4** igualdad numérica | `quantity_equality_is_scale_insensitive` | `PurchaseNoteTest` |
| **V5** `PaymentMethodCode` | `payment_method_code_with_blank_value_is_rejected`, `payment_method_code_is_trimmed` | `PurchaseNoteTest` |
| **V6** `Exercise` (2 o 4 dígitos) | `purchase_note_id_rejects_an_exercise_with_three_digits` | `PurchaseNoteTest` |
| **V7** `Code > 0` | `provider_code_with_zero_is_rejected_by_the_canonical_code` | `PurchaseNoteTest` |
| Identidad del agregado | `purchase_notes_with_the_same_id_are_equal` | `PurchaseNoteTest` |
| Inmutabilidad de las líneas | `purchase_note_lines_are_copied_defensively_on_bypass_construction` | `PurchaseNoteTest` |
| Techo de `FORPAG` (infra, no dominio) | `payment_method_code_longer_than_two_characters_is_accepted`, `requireForpagCapacity_rejects_a_code_longer_than_the_capacity`, `save_of_a_note_with_an_oversized_payment_method_code_fails_and_writes_nothing` | `PurchaseNoteTest`, `PurchaseNoteEntityMapperTest`, `WingestPurchaseNoteGatewayTest` |
| Normalización del ejercicio a 2 dígitos | `save_stores_the_two_digit_exercise`, `save_stores_the_allocated_purchase_identifier`, `isAlreadyInvoiced_queries_the_two_digit_exercise`, `exists_queries_the_two_digit_exercise` | `WingestPurchaseNoteGatewaySliceTest`, `WingestPurchaseNoteGatewayTest` |
| Contadores (`IDCOMPRA`, `NUMALBPRO`, `IDLINEA`) | `save_of_a_note_that_does_not_exist_allocates_the_purchase_identifier`, `save_of_a_note_that_does_not_exist_advances_the_purchase_note_counter`, `save_of_a_note_that_does_not_exist_reserves_a_single_block_of_line_identifiers`, `save_of_an_existing_note_does_not_touch_the_counters` | `WingestPurchaseNoteGatewayTest` |
| Reconciliación de líneas | `theModifiedLinesAreReconciledByTheirLineNumber`, `save_of_an_existing_note_keeps_the_identity_of_the_line_that_survives`, `save_of_an_existing_note_deletes_only_the_removed_lines`, `save_of_an_existing_note_gives_the_added_lines_a_new_identifier`, `save_of_an_existing_note_without_added_lines_reserves_no_line_identifier` | `PurchaseNoteLifecycleIT`, `WingestPurchaseNoteGatewayTest` |
| Cascada de borrado | `delete_removes_the_lines_and_then_the_header`, `delete_removes_the_header_and_every_line`, `theDeletionRemovesTheHeaderAndEveryLine`, `theDeletionOfAnUnknownNoteTouchesNothing` | `WingestPurchaseNoteGatewayTest`, `PurchaseNoteLifecycleIT` |
| Regla de facturación (`NUMFAC > 0`) | `isAlreadyInvoiced_reports_an_invoiced_note`, `save_of_an_invoiced_note_fails_and_writes_nothing`, `delete_of_an_invoiced_note_fails_and_deletes_nothing`, `theSynchronizationOfAnInvoicedNoteIsRejected`, `theDeletionOfAnInvoicedNoteIsRejected` | `WingestPurchaseNoteGatewayTest`, `PurchaseNoteLifecycleIT` |
| Guardas de existencia de referencias | `sync_with_an_unknown_provider_fails_with_provider_not_found_and_does_not_persist_it`, `sync_with_an_unknown_payment_method_fails_with_payment_method_not_found_and_does_not_persist_it`, `sync_with_an_unknown_article_in_a_line_fails_with_product_not_found_and_does_not_persist_it`, `theNoteIsRejectedWhenTheProviderDoesNotExist` | `SyncPurchaseNoteUseCaseTest`, `PurchaseNoteLifecycleIT` |
| Solo lectura de la auditoría | `the_audit_never_writes_and_never_reserves_an_identifier` | `WingestPurchaseNoteAuditGatewayTest` |
| Aislamiento del dominio | `domain_layer_does_not_reference_framework_packages` | `ApplicationLayerDependencyTest` |
| Aislamiento de la aplicación | `application_layer_does_not_reference_infrastructure_packages`, `application_layer_does_not_reference_framework_packages` | `ApplicationLayerDependencyTest` |
| Convención de nombres de los puertos | `every_port_follows_the_erp_gateway_naming_convention`, `every_port_declares_the_package_of_its_location` | `ApplicationLayerDependencyTest` |
| Precisión decimal | `the_purchase_domain_does_not_construct_a_decimal_value_with_a_loss_of_precision` | `PrecisionGuardTest` |
| Contrato HTTP de la sincronización | `validPurchaseNote_returns200WithTheSynchronizedIdentity`, `alreadyInvoiced_returns409`, `anOversizedPaymentMethodCode_returns422WithValidation`, `unknownProvider_returns422WithProviderNotFound`, `unknownPaymentMethod_returns422WithPaymentMethodNotFound`, `unknownProduct_returns422WithProductNotFound`, `brokenDomainInvariant_returns422WithValidation`, `malformedCode_returns400WithValidation` | `PurchaseNoteSyncControllerTest` |
| Contrato HTTP del borrado | `deletedNote_returns204WithAnEmptyBody`, `unknownNote_returns404`, `alreadyInvoiced_returns409`, `malformedExercise_returns400WithoutInvokingUseCase`, `unexpectedDomainError_returns422`, `technicalFailure_returns503WithTechnicalError` | `PurchaseNoteDeleteControllerTest` |
| Contrato HTTP de la auditoría | `consistentNote_returns200WithNoDiscrepancies`, `noteWithDiscrepancies_returns200WithTheDiscrepancies`, `batch_returns200WithTheAggregatedReport`, `invertedRange_returns400WithValidation` | `PurchaseNoteAuditControllerTest` |

### 8.3 Comando de verificación

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl purchase test
```

Suite unitaria y de slice del módulo `purchase` (JUnit 5 + AssertJ + Mockito). No
requiere Docker. La integración contra SQL Server real corre con:

```bash
./mvnw -pl purchase verify
```

y necesita **Docker** (Testcontainers, ADR-019/ADR-020).

---

## 9. Riesgos, follow-ups y deuda conocida

| # | Tema | Descripción | Origen |
|---|---|---|---|
| **R1** | **La forma de pago no tiene techo en el dominio** | `PaymentMethodCode` acepta cualquier longitud; el corte a 2 caracteres vive en el adaptador. Un `PaymentMethodCode` construido fuera del gateway llega sin guardia. | `PurchaseNoteTest.payment_method_code_longer_than_two_characters_is_accepted` |
| **R2** | **El importe total no se contrasta con base + IVA** | El dominio custodia `taxableBase == Σ líneas` (A1) pero **no** `totalAmount == taxableBase + vatAmount`. Una cabecera internamente incoherente llega intacta al ERP. | §2.5 |
| **R3** | **La cuota de IVA no es derivable** | No hay tipo impositivo ni porcentaje en el modelo: `vatAmount` es un dato. La auditoría sólo puede detectar que *difiere*, no que sea *incorrecto*. | §2.5 |
| **R4** | **El importe no lleva moneda** | `MonetaryAmount` no tiene `Currency`: el dominio no puede detectar una mezcla de divisas ni una conversión perdida. | §1.8 |
| **R5** | **El estado de facturación vive en infraestructura** | `PurchaseNoteBillingStatus` es una proyección: la regla `NUMFAC > 0` es de lectura, y el agregado no la conoce. Es deliberado (D-P15), pero significa que el dominio no puede rechazar por sí solo una nota facturada. | §1.5 |
| **R6** | **El bypass no garantiza nada** | P1–P13, A1 y V3–V4 sólo se garantizan por la vía validada. Una fila legacy puede rehidratarse incoherente sin fallar. | §5.5 |
| **R7** | **`quantity` y `taxableAmount` de la línea no se validan entre sí** | El dominio **no** comprueba `taxableAmount == quantity × unitPrice`. Es coherente con el diseño de "custodia, no cálculo", pero deja la coherencia aritmética de la línea enteramente en manos de Datom. | §4.1 |
| **R8** | **Numeración de línea no correlativa** | El dominio **no** exige que los `lineNumber` sean 1, 2, 3… correlativos ni únicos. La reconciliación por `NUMLIN` asume unicidad, que el dominio no garantiza. | §4.2 |
| **R9** | **Doble semántica en `PRE`/`PRECOS` y `CANPED`/`CANSER`** | El modelo no distingue precio de coste, ni cantidad pedida de servida; ambas columnas reciben el mismo valor. Si el ERP externo empieza a diferenciarlas, el modelo no puede representarlo. | §6.3 |
| **R10** | **`LocalDate` en crudo en el dominio** | `purchase` usa `java.time.LocalDate` donde `sales` usa el VO `shared/.../temporal/Date`. Divergencia real entre módulos; el dominio no formatea la fecha. | §2.2 |
| **R11** | **Igualdad numérica vs. `hashCode`** | `MonetaryAmount` y `Quantity` redefinen `equals` con `compareTo` (insensible a la escala) y calculan `hashCode` con `stripTrailingZeros()`. La normalización del cero depende de la JDK y conviene verificarla. | §3.1, §3.2 |
| **R12** | **El nombre de wire del importe de línea es `subtotal`** | El dominio lo llama `taxableAmount`. La asimetría es real y afecta al contrato HTTP y al nombre de la clave de auditoría (`LINE_SUBTOTAL`). | §4.1 |
| **R13** | **La auditoría no puede comparar el canal** | `CAN` no está entre las 6 columnas comparables de la cabecera: es una constante de integración, no un dato. Correcto, pero significa que una nota en otro canal no se distinguiría por canal. | §7.5 |
| **R14** | **La descripción truncada es un `WARNING`** | `DESMOD` es `char(100)` y el truncado no rompe la trazabilidad. Es coherente con ADR-009, pero un truncado silencioso puede pasar desapercibido si nadie lee las advertencias. | §4.4 |

---

## 10. ADRs que gobiernan este módulo

```
ADR-007-two-path-vo-construction.md                          doble vía de construcción
ADR-009-politica-truncado-campos-sync-erp.md                 §2.9: FORPAG round-trip, cap en el mapper
ADR-012-jpa-upsert-natural-pk.md                             UPSERT por clave natural
ADR-024-english-only-codebase-language-convention.md         idioma del código
ADR-025-estado-facturacion-albaranes-wingest.md              NUMFAC > 0 significa facturado
ADR-026-dualidad-contadores-wingest.md                       las dos familias de contadores
ADR-037-notacion-ejercicio-fiscal-wingest.md                 el ejercicio se almacena con 2 dígitos
ADR-044-eliminacion-albaran-compra-wingest.md                RF-8c: el borrado
ADR-045-auditoria-consistencia-albaran-compra-wingest.md     motor de auditoría compartido
ADR-046-auditoria-por-lotes-albaran-compra-wingest.md        RF-8d batch
ADR-047-verificacion-existencia-referencias-albaran-compra.md  guardas de proveedor / forma de pago / producto
ADR-048-desacoplar-adaptadores-referencia-compra-del-selector-vendor.md  adaptadores de referencia neutrales
ADR-049-exclusion-del-canal-fisico-del-dominio-del-albaran-de-compra.md  CAN sale del dominio
ADR-052-controller-publication-by-erp-adapter.md             publicación por @ConditionalOnProperty
ADR-054-politica-escala-redondeo-monetario.md                escalas, redondeo, importes no negativos
ADR-056-clasificacion-canonica-fallos-sql-wingest.md         503 technical_error
ADR-058-taxonomia-canonica-de-excepciones-y-contrato-http-global.md  400 / 422 / 404 / 409 / 503
ADR-059-convencion-de-casos-de-uso-sin-interfaces-ficticias.md  casos de uso como clases concretas
ADR-060-convencion-nombres-mappers-y-traductores.md         vocabulario de nombres de los mappers
ADR-061-contrato-fechas-en-formato-espanol-en-el-borde-rest.md  fechas dd-MM-yyyy en el borde REST
ADR-062-contrato-http-canonico-de-auditoria-compartido.md  el contrato HTTP de auditoría, compartido con sales
```
