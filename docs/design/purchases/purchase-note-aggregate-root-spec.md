# Especificación técnica de dominio — `PurchaseNote` (raíz del agregado)

| Campo | Valor |
|---|---|
| **Módulo** | `purchase` — sin subdominio: el paquete de dominio es `com.digalco.erp.purchase.domain` |
| **Agregado** | `com.digalco.erp.purchase.domain.model.PurchaseNote` |
| **Requisito** | RF-8 (sincronización del albarán de compra), RF-8b / RF-8c (borrado), RF-8d (auditoría de consistencia) |
| **Paquete** | `com.digalco.erp.purchase.domain` |
| **Estado** | **Implementación completa y verificada**: dominio, aplicación, adaptadores Wingest (`albfaccp` / `albfaclp`), contadores, controladores REST y pruebas unitarias, de slice e integración contra SQL Server real. |
| **Idioma** | prosa en castellano; identificadores, literales y mensajes en inglés (ADR-024) |
| **Alcance** | La **raíz del agregado** y sus invariantes. El detalle de campo de cada línea vive en `purchase-note-domain-design.md` §4 y en `purchase-note-lines.svg`. |
| **Decisiones cerradas** | D-P15 (estado de facturación) y D-P16 (canal físico) — ver §0.2 |

---

## 0. Contexto, desviaciones y decisiones

### 0.1 Mapa de la documentación de `purchase`

| Artefacto | Foco | Cuándo consultarlo |
|---|---|---|
| [`purchase-note-domain-design.md`](purchase-note-domain-design.md) | Documento **integral** del módulo: aggregate root, entidad de línea, value objects, política de escalas, invariantes P1–P13 / A1 / V1–V7, persistencia real en Wingest y contrato HTTP | Lectura completa del módulo |
| **`purchase-note-aggregate-root-spec.md`** (este fichero) | **Especificación técnica normativa de la raíz**: identidad, estados, liquidación económica, invariantes de agregación, persistencia y algoritmo de construcción | Cuando el cambio afecta a la **cabecera**, a las **reglas entre cabecera y líneas** o a la **construcción del agregado** |
| [`purchase-note-postman-payloads.md`](purchase-note-postman-payloads.md) | **Catálogo de payloads JSON** con datos reales del seed: alta, UPSERT y borrado, guardas de referencia, invariante de cuadre, cap de `FORPAG`, truncado de `DESMOD` y qué se persiste en `albfaccp` / `albfaclp` | Pruebas manuales (Postman / `curl`) y referencia de lo que se persiste |
| [`purchase-note-audit-postman-payloads.md`](purchase-note-audit-postman-payloads.md) | **Catálogo de payloads de auditoría** (RF-8d): unitario y por lotes, con el vocabulario de discrepancias y la tabla de status de error | Pruebas manuales de la auditoría y referencia del informe de discrepancias |
| [`purchase-note-overview.svg`](purchase-note-overview.svg) | Forma del agregado sin ruido: raíz, entidad interna y VOs estructurantes. Sin atributos ni métodos | Orientación en 30 segundos |
| [`purchase-note-header.svg`](purchase-note-header.svg) | Detalle de cabecera y liquidación en tres columnas, con atributos y tipos reales | Modificar un VO de cabecera |
| [`purchase-note-lines.svg`](purchase-note-lines.svg) | Detalle de `PurchaseNoteLine`: sus 6 componentes y los VOs que los tipan | Modificar una línea |
| [`sync-purchase-note-usecase-ports.svg`](sync-purchase-note-usecase-ports.svg) | `SyncPurchaseNoteUseCase`: driving adapter, caso de uso, 4 puertos de salida y adaptadores | Modificar el camino de escritura |
| [`delete-purchase-note-usecase-ports.svg`](delete-purchase-note-usecase-ports.svg) | `DeletePurchaseNoteUseCase`: driving adapter, caso de uso, puerto y adaptador en cascada | Modificar el camino de borrado |
| [`audit-purchase-notes-usecase-ports.svg`](audit-purchase-notes-usecase-ports.svg) | `AuditPurchaseNoteUseCase` / `AuditPurchaseNoteBatchUseCase`: driving adapter, auditor, puerto de solo lectura y motor compartido | Modificar el camino de auditoría |

### 0.2 Decisiones de arquitectura que gobiernan esta especificación

Las siguientes decisiones están **cerradas** y son parte del contrato del agregado:

| # | Decisión | Consecuencia técnica |
|---|---|---|
| **D-P15** | **El estado de facturación NO es dominio de este agregado.** La regla "una nota está facturada cuando `NUMFAC > 0`" es una lectura del ERP externo, no un hecho de negocio del documento. `PurchaseNote` es **stateless** en ese sentido: no replica el estado de integración y no puede rechazar por sí solo una nota facturada. | **No** se introduce ningún VO de estado (`PurchaseNoteStatus`, `SyncStatus`, `BillingStatus`) en el agregado. El estado vive en la proyección de **infraestructura** `PurchaseNoteBillingStatus` (`infrastructure/erp/wingest/repository/`), que es de solo lectura y que aplica la regla en un único punto: `PurchaseNoteBillingStatus.isInvoicedNumber(...)`. `IDCOMPRA` **nunca** es una señal de facturación. Ver §3.2 y §6.5. |
| **D-P16** | **El canal físico `CAN` NO es dominio del albarán de compra.** El canal es el discriminador de tipo de documento del ERP externo y una **regla de la integración**, no un parámetro ni un atributo del documento. | `purchase` **no** modela el canal: el VO `Channel` no existe en el módulo y `PurchaseNote` no tiene ningún atributo de canal. El valor `"B"` vive en la constante `PurchaseNoteDefaults.CHANNEL`, y lo escriben tanto la cabecera como la línea, de modo que la FK de `albfaclp` → `albfaccp` siempre casa. Ver §6.2. |

> **Consecuencia operativa de D-P15**: el bloqueo de una nota facturada es una
> **decisión del adaptador y del caso de uso**, no del agregado. El caso de uso
> `SyncPurchaseNoteUseCase` pregunta al gateway (`isAlreadyInvoiced`) y devuelve
> `PurchaseNoteSyncError.AlreadyInvoiced`; el gateway **revalida** el estado dentro de la
> transacción de escritura y de la de borrado, porque entre la validación preliminar y
> la escritura la nota puede haberse facturado (RF-8c).

> **Consecuencia operativa de D-P16**: cambiar el canal de la integración es cambiar
> `PurchaseNoteDefaults.CHANNEL`, no tocar el dominio. Y el cambio afecta a **tres**
> sitios a la vez — la escritura de la cabecera, la escritura de la línea y todas las
> consultas por clave natural — porque el canal forma parte de la clave primaria.

### 0.3 Elementos del encargo que el código **no** contiene

Un documento de diseño que inventa tipos es documentación muerta. Estos elementos se
verificaron **ausentes** en `purchase/`:

| Pedido habitual en un albarán | Realidad verificada | Consecuencia en esta especificación |
|---|---|---|
| **Divisa del documento** | **NO EXISTE**. `MonetaryAmount` es un `record(BigDecimal value)` sin `Currency` | El albarán de compra no tiene divisa (§2.7, §4.5) |
| **Tipo impositivo o tipo de IVA** | **NO EXISTE** en el dominio. La columna `TIPIVAART` se escribe como cadena vacía | `vatAmount` es un **dato**, no un cálculo (§4.3) |
| **Régimen fiscal, retenciones, tipos de IVA por línea** | **NO EXISTE**. No hay `VatRegime`, ni `Withholding`, ni `ProductVatType` | La liquidación es plana (§4) |
| **Jerarquía de líneas** (packs, extensiones, componente principal) | **NO EXISTE**. Las líneas son planas | No hay invariantes de jerarquía (§5.4) |
| **Trazabilidad** (nº de serie, lote, asignación por lote) | **NO EXISTE**. Las columnas correspondientes no se escriben | No hay invariantes de trazabilidad (§5.4) |
| **Serie de facturación en el dominio** | **NO EXISTE**. `SERFAC` es la constante `SERFAC_MAIN = 1` de infraestructura | El albarán de compra no tiene serie rectificativa; por eso los importes son no negativos (§4.2) |
| **Descuento de línea** | **NO EXISTE**. `TANDTO` se escribe a cero | No hay invariante de descuento |
| **Almacén y logística** | **NO EXISTE**. `CODALM` se escribe como cadena vacía; no hay `Address`, ni transportista, ni portes | La cabecera no tiene bloque logístico |
| **Agente comercial, referencias, observaciones** | **NO EXISTE** | La cabecera tiene 8 campos y ninguno es opcional (§2.2) |
| **Estado del documento y metadatos de sincronización** | **NO EXISTE**: ni enum, ni `lastSyncedAt`, ni `syncStatus` | Fuera del dominio por D-P15 (§3.2) |
| **Nombre de la forma de pago, días, número de plazos** | **NO EXISTE**. Sólo viaja el **código** (`FORPAG`) | El VO es `PaymentMethodCode`, no `PaymentMethod` (§2.6) |
| **Versión / concurrencia optimista** | **NO EXISTE**: ni `@Version`, ni `version` | El UPSERT es por clave natural (ADR-012) |

> **Por qué importa.** El albarán de compra es, en el modelo, un documento
> **económicamente plano**: tres importes y una lista de líneas. Esa planitud es la
> diferencia estructural de este módulo frente a `sales`, y es la razón por la que el
> catálogo de invariantes tiene 14 entradas (P1–P13, A1) frente a las A1–A12 de ventas.

---

## 1. Visión general y responsabilidades del agregado

### 1.1 Qué es el albarán de compra

El **albarán de compra** es el documento que viaja desde el ERP operativo (**Datom**, fuente
de verdad) hacia el ERP externo de facturación y contabilidad (**Wingest**). Datom lo crea
y lo actualiza; el puente lo transporta y lo materializa en Wingest para que pueda ser
facturado allí.

En el modelo de dominio, el albarán **es** el agregado `PurchaseNote`. No existe una
entidad `PurchaseNoteHeader` separada: cabecera y líneas forman una única unidad
consistente por construcción, y la coherencia entre ambas es la razón de ser de la raíz.

### 1.2 Por qué es un *aggregate root*

| Motivo | Consecuencia en el código |
|---|---|
| La **identidad** es la clave natural `(ejercicio, número)` y vive en la cabecera | `equals`/`hashCode` se apoyan **sólo** en `id()` (§3.1) |
| La **coherencia económica** sólo se evalúa con cabecera + líneas a la vez (A1) | Vive en `PurchaseNote.create` → `sumLineTaxableAmounts`, no en `MonetaryAmount` |
| La **identidad de las líneas** es relativa a la cabecera (`NUMLIN` dentro de `(CAN, EJEALB, NUMALB)`) | `PurchaseNoteLine` es una **entidad dependiente**, sin `id` propio |
| El **estado de facturación** bloquea escritura y borrado | No es dominio: vive en `PurchaseNoteBillingStatus` (D-P15) |
| El **canal** determina la fila física de las dos tablas | No es dominio: vive en `PurchaseNoteDefaults.CHANNEL` (D-P16) |

### 1.3 Flujo Datom ↔ Wingest (RF-8)

1. Datom guarda o actualiza un albarán de compra → el ERP externo **primero valida su
   estado** en Wingest.
2. Wingest devuelve el estado (**facturado / no facturado**) y, si está facturado, su total.
3. Si **no** está facturado, se busca por **Ejercicio + Número**: existe → actualiza; no
   existe → crea.
4. Éxito → Wingest devuelve fecha/hora de sincronización; Datom actualiza el albarán a
   estado "Sincronizado".
5. Fallo → Wingest devuelve el motivo; Datom actualiza su estado local en consecuencia.

Los pasos 1–5 **no** pertenecen al dominio: son orquestación de aplicación e
infraestructura. Lo que sí es dominio es (a) el conjunto de invariantes que hace
aceptable el documento, y (b) la forma en que el agregado **recibe** la foto liquidada
de Datom: la base imponible debe ser exactamente la suma de las líneas (A1), y nada más.

**Estado real**: los cinco pasos están implementados y verificados contra SQL Server real
en `PurchaseNoteLifecycleIT`. La implementación **añade** a RF-8 las guardas de
existencia de referencias de ADR-047 (§1.4).

### 1.4 Responsabilidades del agregado

| Responsabilidad | Cómo la ejerce |
|---|---|
| **Coherencia económica** — la base imponible es la suma de las líneas | A1 (`PurchaseNote.create`) |
| **Obligatoriedad de la cabecera** (8 campos, ninguno opcional) | P1–P7 (`requireNonNull`) |
| **Existencia de al menos una línea** | P8 (`PurchaseNote.create`) |
| **Integridad de la línea** | P9–P13 (`PurchaseNoteLine.create`) |
| **Integridad de los value objects** | V1–V7 (factorías `create(...)`) |
| **Aislamiento del dominio** | `domain/` es Java puro: sin Spring, sin Jakarta, sin JPA |

> **Lo que el agregado NO hace, por diseño**: no calcula el IVA, no deriva la cuota desde
> un tipo impositivo, no verifica que `totalAmount == taxableBase + vatAmount`, no verifica
> que `taxableAmount == quantity × unitPrice`, y no conoce el estado de facturación.
> Recibe de Datom la foto ya liquidada y **custodia** su coherencia interna (§4).

### 1.5 Frontera: qué **no** es responsabilidad del agregado

| No es responsabilidad del dominio | Dónde vive |
|---|---|
| **Persistencia** (guardar, leer, mapear a filas) | `purchase/infrastructure/erp/wingest/` |
| **Transporte HTTP** (DTO, controller, Swagger) | `purchase/infrastructure/http/` |
| **Traducción a columnas Wingest** (`char(N)` con padding, tipos SQL) | `purchase/infrastructure/erp/wingest/mapper/` |
| **El canal físico `CAN`** | `PurchaseNoteDefaults.CHANNEL` (D-P16) |
| **El estado de facturación** | `PurchaseNoteBillingStatus` (D-P15) |
| **El truncado de la forma de pago** | `PurchaseNoteEntityMapper.requireForpagCapacity` (ADR-009 §2.9) |
| **El nombre de la forma de pago** | No viaja: sólo el código. El nombre vive en el catálogo de `shared` |
| **La reserva de identificadores técnicos** (`IDCOMPRA`, `IDLINEA`) | `WingestCounterService` (ADR-026) |
| **La existencia del proveedor, la forma de pago y el producto** | Los tres puertos de referencia (ADR-047, ADR-048) |
| **El rango del batch y las notas inesperadas** | `AuditPurchaseNoteBatchUseCase` (ADR-046) |
| **El estado del documento y los metadatos de sincronización** | Datom y Wingest (D-P15) |

### 1.6 Convenciones de construcción (ADR-007)

Todos los VOs y las dos entidades exponen **dos caminos**:

| Camino | Comportamiento | Quién lo usa |
|---|---|---|
| **Constructor canónico público con cuerpo vacío** (*bypass*) | Sin validación ni normalización: devuelve los argumentos tal cual, incluidos `null` | Rehidratación desde Wingest (`PurchaseNoteLineEntityMapper.toDomain`, `PurchaseNoteIdentificationMapper.toDomain*`) |
| **Factoría `create(...)`** | Valida todas las invariantes y lanza `InvalidPurchaseNoteException` / `InvalidPurchaseNoteValueException` | `PurchaseNoteCommandMapper` con `Construction.VALIDATED` (sincronización) |

**Por qué.** El puente es *stateless* (ADR-001 §2.2): no tiene esquema propio, y el único
estado persistente que lee es el del ERP externo. Ese estado es **histórico**: una fila
escrita hace años con una regla que hoy ya no se valida debe seguir siendo **legible**.
Si el constructor canónico revalidase, la lectura de una fila legacy reventaría con un
`500` en lugar de devolver un DTO con el dato crudo. El camino de **escritura** es
estricto; el de **lectura** es relajado *por diseño*.

**El bypass normaliza, no valida.** `PurchaseNote` convierte `lines == null` en `List.of()`
y copia la lista defensivamente; `PurchaseNoteLineEntityMapper.toDomain` sustituye cada
valor ausente (`null`) por un cero o por texto vacío antes de construir el VO. El
resultado es que la rehidratación **nunca** revienta por un dato ausente.

**Contrapartida** (§7.4): el bypass **no garantiza nada**. Hay invariantes que sólo se
garantizan por la vía validada.

### 1.7 Excepciones de dominio

| Excepción | Hereda de | Semántica | HTTP |
|---|---|---|---|
| `InvalidPurchaseNoteException` | `shared/.../exception/DomainException` | Violación de **regla de negocio**: obligatoriedad de la cabecera, existencia de líneas, cuadre de la base imponible | **422** `validation` |
| `InvalidPurchaseNoteValueException` | `shared/.../exception/MalformedPayloadException` | Violación de **formato o rango**: código de forma de pago en blanco, número de línea ≤ 0, importe o cantidad negativos, ejercicio inválido | **400** `validation` |

La jerarquía está invertida respecto de `sales`, y el motivo está escrito en el código: el
agregado se construye a partir de un payload **bien formado**, de modo que la regla que
se rompe pertenece al negocio y no al formato de la petición.

| Excepción (aplicación) | Hereda de | Semántica | HTTP |
|---|---|---|---|
| `PaymentMethodCodeTooLongException` | `DomainException` | El código de forma de pago excede los 2 caracteres de `FORPAG` y **no se puede truncar** (ADR-009 §2.9) | **422** `validation` |

> **Nota sobre `PaymentMethodCodeTooLongException`.** Su mensaje está en **castellano**,
> a diferencia del resto de los mensajes del módulo. Es el único mensaje del código de
> `purchase/` que no sigue la convención de ADR-024, y está justificado: es un mensaje
> **dirigido al usuario final** (la carga útil de error del contrato HTTP), no un literal
> interno.

---

## 2. Anatomía de la entidad raíz (`PurchaseNote`)

### 2.1 Árbol de componentes

```
PurchaseNote                              raíz del agregado
├── PurchaseNoteId                        identidad (VO tipado)
│   ├── Exercise                          shared/.../fiscal/Exercise
│   └── PurchaseNoteNumber                purchase/.../vo/PurchaseNoteNumber
├── LocalDate issueDate                   fecha de emisión
├── Code providerCode                     shared/.../identity/Code
├── PaymentMethodCode paymentMethodCode   purchase/.../vo/PaymentMethodCode
├── MonetaryAmount taxableBase            purchase/.../vo/MonetaryAmount
├── MonetaryAmount vatAmount              purchase/.../vo/MonetaryAmount
├── MonetaryAmount totalAmount            purchase/.../vo/MonetaryAmount
└── List<PurchaseNoteLine> lines          1..*   (entidad interna)
    ├── int lineNumber
    ├── String productCode
    ├── Quantity quantity                 purchase/.../vo/Quantity
    ├── MonetaryAmount unitPrice          purchase/.../vo/MonetaryAmount
    ├── MonetaryAmount taxableAmount      purchase/.../vo/MonetaryAmount
    └── String description                opcional
```

Multiplicidades: `lines` es **1..*** en la vía validada y **0..*** en la vía de bypass
(el constructor canónico acepta una lista vacía o nula). La diferencia es intencionada:
una nota rehidratada sin líneas es un dato legacy legible; una nota *enviada* por Datom
sin líneas es un documento inválido (P8).

### 2.2 Campo a campo: obligatoriedad y regla

| Campo | Tipo | Obligatorio | Regla | Acceso |
|---|---|---|---|---|
| `id` | `PurchaseNoteId` | **Sí** (P1) | `exercise` y `number` no nulos (V1) | `id()` |
| `issueDate` | `LocalDate` | **Sí** (P2) | No nula; se valida además en el mapper, antes que cualquier otro VO | `issueDate()` |
| `providerCode` | `Code` | **Sí** (P3) | `value > 0` (V7) | `providerCode()` |
| `paymentMethodCode` | `PaymentMethodCode` | **Sí** (P4) | No vacío, recortado (V5). **Sin** techo de longitud en el dominio | `paymentMethodCode()` |
| `taxableBase` | `MonetaryAmount` | **Sí** (P5) | No nulo, no negativo, escala 2 (V3) | `taxableBase()` |
| `vatAmount` | `MonetaryAmount` | **Sí** (P6) | No nulo, no negativo, escala 2 (V3) | `vatAmount()` |
| `totalAmount` | `MonetaryAmount` | **Sí** (P7) | No nulo, no negativo, escala 2 (V3) | `totalAmount()` |
| `lines` | `List<PurchaseNoteLine>` | **Sí** (P8) | No nula y **no vacía** en la vía validada; copia defensiva en ambas | `lines()` |

**Los 8 campos son obligatorios.** No hay un solo campo opcional en la cabecera del
albarán de compra. La única opcionalidad del documento está en `PurchaseNoteLine.description`.

### 2.3 Identificación

**Existe un VO de identidad**: `PurchaseNoteId`. Esto es una diferencia con el estado
histórico del módulo de ventas, donde la identidad era la pareja suelta
`(Exercise, NoteNumber)`; en `purchase` la pareja está **tipada** en un record, de modo que
la identidad no se puede construir con un ejercicio y un número intercambiados, y el
único accessor de la identidad es `note.id()`.

| Pieza | Regla | Factoría |
|---|---|---|
| `PurchaseNoteId` | `exercise` y `number` no nulos | `PurchaseNoteId.create(Exercise, PurchaseNoteNumber)` |
| `Exercise` (shared) | `int` con **2 o 4 dígitos**; conserva el valor **verbatim** | `Exercise.create(int)` |
| `PurchaseNoteNumber` | `int` > 0 | `PurchaseNoteNumber.create(int)` |

Existe además una **factoría de conveniencia** que atomiza los dos pasos:

```java
public static PurchaseNoteId create(int exerciseValue, int number) {
    return create(Exercise.create(exerciseValue), PurchaseNoteNumber.create(number));
}
```

**El ejercicio conserva su forma original.** `Exercise` acepta 2 o 4 dígitos y **no**
normaliza; la forma de dos dígitos que usa Wingest la produce la infraestructura en un
único punto (`PurchaseNoteIdentificationMapper.toStoredExercise` → `value % 100`,
ADR-037). La consequence es bidireccional:

- **Escritura**: `toStoredExercise(exercise)` → `EJEALB` con 2 dígitos.
- **Lectura**: `new Exercise(entity.getId().getEjealb())` — la rehidratación recibe ya
  los 2 dígitos, y el constructor de bypass no vuelve a validar.

### 2.4 Fecha de emisión

`private final LocalDate issueDate;`

Es **obligatoria** (P2) y su validación tiene **dos capas**:

1. `PurchaseNoteCommandMapper.toDomain` la comprueba **antes** de construir cualquier otro
   value object, con el mensaje `purchase note issueDate must not be null`.
2. `PurchaseNote.create` la comprueba con el mensaje genérico
   `purchase note issueDate must not be null`.

El **mismo texto** en ambos casos, y por tanto el mismo error HTTP (400 `validation`),
sea cual sea la vía por la que se entre. Verificado en
`PurchaseNoteCommandMapperTest.both_constructions_reject_a_null_issue_date_with_the_same_message`.

> **Por qué el mapper valida antes que el agregado.** El objetivo es que el error que
> aflore sea **el más específico y accionable**: si la fecha falta y además el ejercicio
> es inválido, el mensaje debe hablar de la fecha. El mapper construye los VOs **una vez,
> en el orden en que antes se evaluaban los argumentos**, de modo que el error no cambia
> con la construcción elegida (`VALIDATED` o `BYPASS`).

**En el ERP externo**, la fecha de emisión se escribe en **dos** columnas: `FECALB` y
`FECPED`, ambas con el inicio del día.

### 2.5 Proveedor

`private final Code providerCode;` — VO compartido `shared/.../identity/Code`.

| Aspecto | Realidad |
|---|---|
| Invariante | `value > 0` (`Code.create`; si no, `InvalidCodeException`) |
| Desacoplamiento | `purchase` **no** importa `provider`: consume su API pública `LocateProviderUseCase` a través del adaptador neutral `ProviderReferenceGateway` (ADR-047, ADR-048) |
| Tipo físico | `CODPRO` `numeric(7,0)` |

El proveedor es un **código**, no una referencia al agregado `Provider`. Es la
des-acoplamiento de ADR-048: el módulo de compra no depende del modelo de proveedor ni
de su identificador compuesto, sólo de su API pública de aplicación.

### 2.6 Forma de pago

`private final PaymentMethodCode paymentMethodCode;` — VO **propio** del módulo.

| Aspecto | Realidad |
|---|---|
| Contenido | **sólo el código** (`FORPAG`, `char(2)`) |
| Normalización | `trim()` en la vía validada; el bypass no recorta |
| Invariante de dominio | No nulo ni blanco (V5). **Sin** techo de longitud |
| Techo real | `PurchaseNoteEntityMapper.requireForpagCapacity` → `FORPAG_MAX = 2` |
| Nombre, días, plazos | **No viajan**. El nombre vive en el catálogo (`FORPAG.des`), en `shared` |

> **Por qué el techo no está en el VO.** `FORPAG` es un campo **round-trip** (ADR-009
> §2.9): el código viaja impreso en la factura que produce el ERP externo, de modo que
> **no se puede truncar** sin romper la trazabilidad entre albarán y factura. La
> consecuencia es que el corte se produce en el **adaptador** y no en el dominio: el
> dominio no conoce la capacidad de la columna, y por eso `PaymentMethodCode` acepta
> una cadena de 20 caracteres sin quejarse.

El truncado se **rechaza**, no se aplica: `PaymentMethodCodeTooLongException` lleva el
techo y la longitud real, y el gateway la invoca **antes de la búsqueda, antes de los
contadores y antes de escribir**.

### 2.7 Importes

Tres `MonetaryAmount`, todos con la misma forma:

| Accessor | Concepto | Columna Wingest | Origen |
|---|---|---|---|
| `taxableBase()` | Base imponible | `IMPBAS1` | `IMPBAS1` |
| `vatAmount()` | Cuota de IVA | `IMPIVA1` | `IMPIVA1` |
| `totalAmount()` | Importe total | `TOTFAC` | `TOTFAC` |

Las tres comparten invariante (V3): no nulo, **no negativo**, escala de dominio 2 con
redondeo `HALF_UP`. La escala de **escritura** es 6 (`DecimalScales.COLUMN_SCALE`),
porque las columnas son `numeric(19,6)`.

> **El nombre `MonetaryAmount` y la ausencia de `Currency`.** El VO es un
> `record(BigDecimal value)` a propósito. El albarán de compra no transporta divisa, y
> añadirla exigiría un tipo monetario compartido (`shared/.../money/Amount`) que hoy no
> se usa en `purchase` y una regla de conversión que el contrato de RF-8 no define. La
> consecuencia es que el dominio **no puede** detectar una mezcla de divisas: esa
> verificación no existe en ninguna parte del módulo.

### 2.8 Líneas

| Superficie | Comportamiento |
|---|---|
| Constructor canónico (bypass) | `lines == null` → `List.of()`; si no, `List.copyOf(lines)` — **copia defensiva** |
| `create(...)` | `lines == null` o vacía → `InvalidPurchaseNoteException("a purchase note must have at least one line")` (P8) |
| Accessor | `lines()` devuelve la lista inmutable |

`List.copyOf` rechaza `null` como elemento, de modo que la lista expuesta nunca contiene
una línea nula, y la copia impide que el llamante mute la colección después de construir
el agregado.

---

## 3. Identidad, estados y ciclo de vida

### 3.1 Identidad natural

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

> **Por qué la identidad no incluye el canal.** El canal es una regla de la integración
> (D-P16), no un atributo del documento. Como además es **constante**, incluirlo en la
> identidad no aportaría nada. La clave física sí lo incluye, y el adaptador lo escribe
> siempre con la misma constante.

> **Por qué la identidad no incluye la serie.** El albarán de compra **no tiene** serie
> en el dominio: `SERFAC` es una constante de infraestructura (§6.2). Por tanto la
> pregunta "dos notas con el mismo ejercicio y número pero distinta serie" **no tiene
> respuesta posible** en este modelo.

### 3.2 Estados del documento — no modelados en el dominio (D-P15)

| Estado | Dónde vive | Quién lo gobierna |
|---|---|---|
| Borrador / emitido / sincronizado / anulado | **Datom** | Datom es la fuente de verdad operativa |
| Facturado / no facturado | **Wingest**, leído como `NUMFAC > 0` | El ERP externo |

El agregado **no** replica ninguno de los dos. No hay `PurchaseNoteStatus`, ni
`syncStatus`, ni `lastSyncedAt`, ni `@Version`. La única señal que el puente conoce es
`NUMFAC`, y llega como una **proyección de infraestructura**.

> **Consecuencia de D-P15.** El agregado no puede rechazar por sí solo una nota
> facturada. Quien lo hace es el **adaptador**, que relée el estado y aborta la escritura
> con `PurchaseNoteAlreadyInvoicedException`; y el **caso de uso**, que consulta el
> estado antes de escribir y devuelve `PurchaseNoteSyncError.AlreadyInvoiced`.

### 3.3 Ciclo de vida — diagrama de estados real

```
                    ┌──────────────┐
                    │  (no existe) │
                    └──────┬───────┘
                           │ POST /api/purchase-notes/sync
                           │   (isAlreadyInvoiced == false)
                           ▼
                    ┌──────────────┐
                    │   NO FACTURADO│ ◄──────────────┐
                    └──────┬───────┘                │
                           │                          │
       ┌───────────────────┼──────────────────┐       │ POST .../sync
       │                   │                  │       │ (misma clave)
       │ existe            │ no existe       │       │
       ▼                   ▼                  │       │
  ┌──────────┐      ┌────────────┐           │       │
  │ ACTUALIZA│      │   CREA     │───────────┴───────┘
  │  (UPSERT)│      │ (contadores│
  └────┬─────┘      │  IDCOMPRA, │
       │            │  NUMALBPRO, │
       │            │  IDLINEA)   │
       │            └─────┬──────┘
       │                  │
       ▼                  ▼
  ┌──────────────────────────────┐
  │      NO FACTURADO             │◄── DELETE /api/purchase-notes/{e}/{n}
  │  (fila en albfaccp/albfaclp) │    (revalidación + cascada)
  └──────────────────────────────┘
           │
           │ el ERP externo factura (fuera del puente)
           ▼
  ┌──────────────────────────────┐
  │       FACTURADO               │  NUMFAC > 0
  │  (estado de Wingest, D-P15)   │  → escritura y borrado bloqueados (409)
  └──────────────────────────────┘
```

**Estados del lado del puente**: exactamente dos — *no facturado* y *facturado* — y
ninguno de los dos es un atributo del agregado. El único estado que el puente **produce**
es la ausencia o la presencia de la fila en `albfaccp`.

**El ciclo de escritura es un UPSERT por clave natural** (ADR-012): el gateway busca por
`(CAN, EJEALB, NUMALB)` y, según el resultado, **crea** o **actualiza**. No hay una
operación de "upsert" en el repositorio: la decisión se toma en el adaptador.

### 3.4 La revalidación del estado de facturación

RF-8c es explícito: *"THE ERP SHALL revalidate the state in the External ERP before
proceeding to delete"*. La revalidación ocurre en **dos** sitios, y ambos son
obligatorios:

| Momento | Dónde | Por qué |
|---|---|---|
| Antes de la operación | `DeletePurchaseNoteUseCase.execute` → `gateway.isAlreadyInvoiced(id)` | Evitar un 409 sobre una nota que no existe |
| **Dentro** de la transacción de escritura o de borrado | `WingestPurchaseNoteGateway.update` y `delete` | Cerrar la ventana entre la validación y la escritura |

Y el **orden** de las comprobaciones en el borrado es normativo:

```java
// The absence of the note is checked first: an absent row carries no invoice number, so
// the billing state of a note that does not exist is always "not invoiced". A 409 on a
// note that does not exist would be a misdiagnosis.
if (!gateway.exists(id)) {
    return new Result.Error<>(new PurchaseNoteDeleteError.NotFound(id));
}
if (gateway.isAlreadyInvoiced(id)) {
    return new Result.Error<>(new PurchaseNoteDeleteError.AlreadyInvoiced(id));
}
```

Es decir: **404 antes que 409**, siempre.

---

## 4. Liquidación económica: la base imponible es la suma de las líneas

### 4.1 Principio: el dominio **custodia**, no calcula

El albarán de compra no tiene modelo fiscal. El dominio:

- **recibe** los tres importes ya calculados por Datom;
- **custodia** una única coherencia: la base imponible de la cabecera es exactamente la
  suma de los importes de las líneas (A1);
- **no calcula** ninguna cifra.

Lo que el dominio **no** hace, y por tanto no puede detectar:

| Relación | ¿La verifica el dominio? |
|---|---|
| `taxableBase == Σ líneas.taxableAmount` | **Sí** (A1) |
| `totalAmount == taxableBase + vatAmount` | **No** |
| `vatAmount == taxableBase × tipo impositivo` | **No** — no hay tipo impositivo en el modelo |
| `línea.taxableAmount == línea.quantity × línea.unitPrice` | **No** |
| `Σ líneas.taxableAmount == totalAmount` | **No** |

### 4.2 El signo de los importes

`MonetaryAmount` **rechaza** los importes negativos:

```java
// A negative amount is rejected: the purchase note has no credit or rectifying series, so a
// negative monetary amount is not representable (ADR-054).
```

El motivo es explícito: el albarán de compra **no tiene serie rectificativa** en su
dominio (`SERFAC` es una constante, §6.2), de modo que un abono no es representable en el
modelo. Esto es una diferencia estructural con `sales`, donde el abono se representa a
nivel de documento mediante una serie.

> **Consecuencia.** Un albarán de compra con importes negativos es **irrepetible** por el
> contrato REST: el `400 validation` que devuelve el mapeo es la única forma de
> rechazarlo. Si Datom necesita emitir abonos, hace falta una decisión de modelo
> (serie, signo, o un VO monetario firmado) que hoy **no existe** en `purchase`.

`Quantity` **también** rechaza los negativos, por la misma razón: la cantidad de una
línea de compra no es negativa.

### 4.3 El papel de `vatAmount`

`vatAmount` es un **dato**. El dominio no sabe de dónde sale, ni con qué tipo impositivo
se ha calculado, ni si la cuota de la cabecera corresponde a la suma de las cuotas de las
líneas (que, además, el modelo no tiene: `TIPIVAART` se escribe vacío).

Es un campo que el puente **transporta** y que la auditoría **compara**
(`TAX_AMOUNT_1` ↔ `IMPIVA1`). No es un campo que el puente **calcule**.

### 4.4 La aritmética del agregado

La única aritmética que el agregado ejecuta es la suma de A1:

```java
private static MonetaryAmount sumLineTaxableAmounts(List<PurchaseNoteLine> lines) {
    BigDecimal sum = BigDecimal.ZERO;
    for (PurchaseNoteLine line : lines) {
        sum = sum.add(line.taxableAmount().value());
    }
    return MonetaryAmount.create(sum);
}
```

Dos propiedades de esta aritmética:

1. **El acumulador arranca en `BigDecimal.ZERO`** (escala 0). Al añadir un importe de
   escala 2, `BigDecimal.add` produce un resultado de escala 2. El resultado se reescala
   a escala 2 con `MonetaryAmount.create`, de modo que la comparación final es estable.
2. **La comparación es numérica**, no de escala: `taxableBase.compareTo(lineSum) != 0`.
   Como `MonetaryAmount.equals` también es numérico (`value.compareTo(...) == 0`), una
   base imponible `30.00` y una suma de líneas `30` son la misma cifra.

> **Una salvedad honesta.** `sumLineTaxableAmounts` suma los valores **crudos** de los
> importes de línea, que por la vía validada tienen escala 2, pero que por la vía de
> bypass podrían traer cualquier escala. La comparación sigue siendo numérica, de modo
> que el resultado de A1 **no depende de la escala**: es una decisión robusta.

### 4.5 `MonetaryAmount` — semántica de igualdad y de hash

`MonetaryAmount` **no** implementa `Comparable`: expone `compareTo(MonetaryAmount)` y
`isEqualTo(MonetaryAmount)` como métodos propios, con el nombre de `compareTo` reservado
para una futura reordenación de la colección.

| Método | Semántica |
|---|---|
| `plus(other)` | Suma y **re-redondeo** a escala 2 |
| `compareTo(other)` | `value.compareTo(other.value())` |
| `isEqualTo(other)` | `compareTo(other) == 0` |
| `equals(other)` | **Numérica**: `value.compareTo(amount.value()) == 0` — insensible a la escala |
| `hashCode()` | `value.stripTrailingZeros().hashCode()` |

La igualdad numérica es **deliberada**: el bypass puede portar un `BigDecimal` con otra
escala, y un `equals` por defecto de `BigDecimal` haría que `30.00` y `30` fueran
distintos.

### 4.6 `Quantity` — la escala divergente del módulo

`Quantity` usa escala **6**, y el motivo está escrito en el propio código:

```java
// The scale of a purchase note quantity: six decimals. It is the scale of this module and it
// is not the scale of the sales note quantity, which is three (ADR-054).
private static final int SCALE = 6;
```

La escala de la cantidad **diverge a propósito** entre `sales` (3) y `purchase` (6), que
es una decisión del owner registrada en ADR-054. En el módulo de compra la escala del
dominio coincide con la de la columna `CANPED` (`numeric(19,6)`), de modo que la ida y la
vuelta no alteran el número.

---

## 5. Relación con las líneas e invariantes del agregado

### 5.1 La colección de líneas

| Regla | Implementación |
|---|---|
| Tipo | `List<PurchaseNoteLine>` — una lista **plana**, sin jerarquía |
| Multiplicidad | **1..*** en la vía validada; **0..*** en la vía de bypass |
| Inmutabilidad | `List.copyOf` en el constructor; `lines()` devuelve la lista inmutable |
| Nulos | `List.copyOf` rechaza un elemento `null`: la colección nunca contiene una línea nula |
| Identidad de la línea | **El número de línea**, no un `id` |

### 5.2 Invariantes de agregación sobre las líneas — A1

| # | Invariante | Dónde se evalúa |
|---|---|---|
| **A1** | La base imponible de la cabecera es exactamente la suma de los importes de las líneas | `PurchaseNote.create` → `sumLineTaxableAmounts` |

Es la **única** invariante que relaciona cabecera y líneas, y es la razón de ser de la
raíz como agregación: sin ella, `PurchaseNote` y `PurchaseNoteLine` serían dos estructuras
independientes.

### 5.3 Justificación de A1

| Pregunta | Respuesta |
|---|---|
| ¿Por qué la base y no el total? | Porque la **base imponible** es la magnitud que se descompone en las líneas. El total puede incluir portes, gastos o descuentos que no son línea a línea, y el modelo no tiene forma de expresarlos |
| ¿Por qué el dominio no calcula el total? | Porque la foto de Datom es la fuente de verdad operativa. Recalcular en el bridge introduciría una segunda aritmética que puede divergir de la de Datom y del ERP externo |
| ¿Por qué `compareTo` y no `equals`? | Porque `equals` de `MonetaryAmount` es numérico pero el `BigDecimal` crudo que se suma puede venir con distinta escala. `compareTo` es la comparación robusta |
| ¿Qué pasa si la suma y la base difieren en un céntimo? | `InvalidPurchaseNoteException` con **los dos valores** en el mensaje. Es un 422 `validation` |
| ¿Y en la auditoría? | La auditoría **no** rechaza: usa `Construction.BYPASS` y **reporta** la discrepancia (§7.1) |

### 5.4 Invariantes de línea (`PurchaseNoteLine.create(...)`)

| # | Invariante | Fallo | Mensaje |
|---|---|---|---|
| **P9** | `lineNumber > 0` | `InvalidPurchaseNoteValueException` | `line number must be greater than 0` |
| **P10** | `productCode` no nulo ni blanco; se normaliza con `trim()` | `InvalidPurchaseNoteValueException` | `product code must not be blank` |
| **P11** | `quantity` no nula | `InvalidPurchaseNoteValueException` | `quantity must not be null` |
| **P12** | `unitPrice` no nula | `InvalidPurchaseNoteValueException` | `unit price must not be null` |
| **P13** | `taxableAmount` no nula | `InvalidPurchaseNoteValueException` | `taxable amount must not be null` |
| — | `description` **opcional**, sin ninguna regla | — | — |

**No hay invariantes de jerarquía** (no hay packs, ni extensiones, ni componente
principal) **ni de trazabilidad** (no hay series, ni lotes). Es la diferencia
estructural más grande frente al albarán de venta, y reduce el catálogo de invariantes a
14 entradas.

### 5.5 Lo que la línea NO modela

| Ausente | Consecuencia en la persistencia |
|---|---|
| Jerarquía de packs | `albfaclp` no tiene columna de padre |
| Trazabilidad de serie/lote | `albfaclp` no tiene columnas de serie ni de lote |
| Tipo de IVA de la línea | `TIPIVAART` se escribe como **cadena vacía** |
| Descuento de línea | `TANDTO` se escribe a **cero** a escala 2 |
| Almacén | `CODALM` se escribe como **cadena vacía** |
| Fecha de línea | No hay `FECLIN`: la fecha es la de la cabecera |
| Comentario de línea | No hay columna de comentario |
| Coste unitario | `PRECOS` recibe el **mismo** valor que `PRE` |

---

## 6. Persistencia y mapeo bidireccional (Datom ↔ Wingest)

### 6.1 Topología: cabecera + N líneas planas

```
┌────────────────────────────────────────┐         ┌────────────────────────────────────────┐
│  albfaccp  (cabecera)                  │ 1     n │  albfaclp  (líneas)                   │
│  PK (CAN, EJEALB, NUMALB)              ├────────►│  PK IDRECNO (IDENTITY)                │
│                                        │         │  FK (CAN, EJEALB, NUMALB) → albfaccp  │
└────────────────────────────────────────┘         └────────────────────────────────────────┘
```

| Entidad JPA | Tabla | Clave primaria |
|---|---|---|
| `PurchaseNoteEntity` | `albfaccp` | `@EmbeddedId PurchaseNoteEntityId` → `(CAN, EJEALB, NUMALB)` |
| `PurchaseNoteLineEntity` | `albfaclp` | `@Id @GeneratedValue(IDENTITY) IDRECNO` |

La cabecera se descompone en **7 `@Embeddable`** (`id`, `identification`, `billing`,
`audit`, `dates`, `commercialConditions`, `totals`) y la línea en **3**
(`identification`, `item`, `pricing`). La navegación `@ManyToOne` de la línea hacia la
cabecera es de **solo lectura** (`insertable = false, updatable = false`): las tres
columnas de la FK son escribibles y pertenecen al `@Embedded` de identificación.

El repositorio expone tres operaciones de lectura:

| Método | Uso |
|---|---|
| `findByIdCanAndIdEjealbAndIdNumalb` | Búsqueda por clave natural (escritura, borrado, auditoría) |
| `findBillingStatusByIdCanAndIdEjealbAndIdNumalb` | Proyección JPQL del estado de facturación (3 columnas) |
| `findByIssueDateRange` | Proyección JPQL de las cabeceras de un rango (6 columnas, sin líneas) |

La consulta de rango es **semiabierta** (`>= from` y `< toExclusive`) porque la fecha de
emisión es un `datetime` y el rango del batch es inclusivo **por día**.

### 6.2 Mapeo de cabecera — tabla resumen "concepto ↔ columna física"

| Concepto | Columna | Tipo SQL | Origen | Dónde se decide |
|---|---|---|---|---|
| Canal | `CAN` | `char(2)` | **Constante** `"B"` | `PurchaseNoteDefaults.CHANNEL` (D-P16) |
| Ejercicio | `EJEALB` | `numeric(2,0)` | `toStoredExercise(exercise)` = `value % 100` | `PurchaseNoteIdentificationMapper` (ADR-037) |
| Número de albarán | `NUMALB` | `numeric(7,0)` | `id.number().value()` | `PurchaseNoteIdentificationMapper` |
| Código de proveedor | `CODPRO` | `numeric(7,0)` | `providerCode().value()` | `PurchaseNoteIdentificationMapper` |
| Serie de facturación | `SERFAC` | `numeric(2,0)` | **Constante** `1` | `PurchaseNoteDefaults.SERFAC_MAIN` |
| Ejercicio de facturación | `EJEFAC` | `numeric(2,0)` | **Constante** `0` | `PurchaseNoteEntityMapper.NOT_INVOICED` |
| Número de factura | `NUMFAC` | `numeric(7,0)` | **Constante** `0` | `PurchaseNoteEntityMapper.NOT_INVOICED` |
| Fecha de emisión | `FECALB` | `datetime` | `issueDate` al inicio del día | `PurchaseNoteEntityMapper.writeIssueDate` |
| Fecha de pedido | `FECPED` | `datetime` | el **mismo** `issueDate` | `PurchaseNoteEntityMapper.writeIssueDate` |
| Usuario | `CODUSU` | `char(4)` | **Constante** `"TML"` | `PurchaseNoteDefaults.USER_CODE` |
| Flag de comunicación | `COMUNICA` | `char(1)` | **Constante** `"0"` | `PurchaseNoteDefaults.COMMUNICATION_FLAG` |
| Semana | `SEMANA` | `numeric(2,0)` | **Constante** `0` | `PurchaseNoteEntityMapper` |
| Identificador técnico de compra | `idcompra` | `numeric(18,0)` | **Contador** `IDCOMPRA` | `WingestCounterService` (ADR-026) |
| Forma de pago | `FORPAG` | `char(2)` | `paymentMethodCode().value()` | `PurchaseNoteEntityMapper` + `requireForpagCapacity` |
| Importe total | `TOTFAC` | `numeric(19,6)` | `totalAmount()` a escala 6 | `PurchaseNoteEntityMapper` |
| Base imponible 1 | `IMPBAS1` | `numeric(19,6)` | `taxableBase()` a escala 6 | `PurchaseNoteEntityMapper` |
| Cuota de IVA 1 | `IMPIVA1` | `numeric(19,6)` | `vatAmount()` a escala 6 | `PurchaseNoteEntityMapper` |

**Corolario de la tabla**: de las **17** columnas de la cabecera, **8** no llevan un dato
del dominio — son constantes de la integración o del ERP externo (`CAN`, `SERFAC`,
`EJEFAC`, `NUMFAC`, `CODUSU`, `COMUNICA`, `SEMANA`) o un contador (`idcompra`). Las
**9** restantes sí lo derivan: `EJEALB`, `NUMALB`, `CODPRO`, `FECALB`, `FECPED`,
`FORPAG`, `TOTFAC`, `IMPBAS1` e `IMPIVA1`.

### 6.3 Mapeo de línea — tabla resumen "concepto ↔ columna física"

| Concepto | Columna | Tipo SQL | Origen | Dónde se decide |
|---|---|---|---|---|
| Identificador de fila | `IDRECNO` | `int IDENTITY` | **La base de datos** | La entidad no lo asigna |
| Canal | `CAN` | `char(2)` | **Constante** `"B"` | `PurchaseNoteLineIdentificationMapper` |
| Ejercicio | `EJEALB` | `numeric(2,0)` | `toStoredExercise(note.id().exercise())` | `PurchaseNoteLineIdentificationMapper` |
| Número de albarán | `NUMALB` | `numeric(7,0)` | `note.id().number().value()` | `PurchaseNoteLineIdentificationMapper` |
| Número de línea | `NUMLIN` | `int` | `lineNumber()` | `PurchaseNoteLineIdentificationMapper.toColumnNumber` |
| Identificador de línea | `IDLINEA` | `int` | **Contador** `IDLINEA` | `WingestCounterService` |
| Código de artículo | `CODART` | `char(20)` | `productCode()` | `PurchaseNoteLineItemMapper` |
| Descripción del modelo | `DESMOD` | `char(100)` | `description()`, **truncada a 100** | `PurchaseNoteLineItemMapper` |
| Cantidad pedida | `CANPED` | `numeric(19,6)` | `quantity()` a escala 6 | `PurchaseNoteLineItemMapper` |
| Cantidad servida | `CANSER` | `numeric(19,6)` | `quantity()` a escala 6 — el mismo valor | `PurchaseNoteLineItemMapper` |
| Almacén | `CODALM` | `char(5)` | **Constante** `""` | `PurchaseNoteLineItemMapper.WAREHOUSE_CODE` |
| Precio | `PRE` | `numeric(19,6)` | `unitPrice()` a escala 6 | `PurchaseNoteLinePricingMapper` |
| Precio de coste | `PRECOS` | `numeric(19,6)` | `unitPrice()` a escala 6 — el mismo valor | `PurchaseNoteLinePricingMapper` |
| Importe de línea | `SUBTOT` | `numeric(19,6)` | `taxableAmount()` a escala 6 | `PurchaseNoteLinePricingMapper` |
| Porcentaje de descuento | `TANDTO` | `numeric(6,2)` | **Constante** `0` a escala 2 | `PurchaseNoteLinePricingMapper` |
| Tipo de IVA del artículo | `TIPIVAART` | `char(1)` | **Constante** `""` | `PurchaseNoteLinePricingMapper.VAT_CATEGORY` |

**Corolario**: de las **16** columnas de la línea, **6** no llevan un dato del dominio —
las asigna la base de datos (`IDRECNO`), son constantes de la integración (`CAN`,
`CODALM`, `TANDTO`, `TIPIVAART`) o provienen de un contador (`IDLINEA`). Las **10**
restantes sí lo derivan.

> **Los tres "dobles" de la cabecera de compra.** `PRE`/`PRECOS`, `CANPED`/`CANSER` y
> `FECALB`/`FECPED` reciben el **mismo** valor de origen, porque el modelo no distingue
> esos conceptos. El ERP externo sí tiene las columnas.

### 6.4 Los tres contadores (ADR-026)

| Contador | Familia | Tipo | Clave | Asignación |
|---|---|---|---|---|
| `IDCOMPRA` | **Secuencia técnica** de Wingest | `TechnicalSequenceKey.forPurchaseId()` | `("ZZ", 99, "IDCOMPRA")` | `nextValue` → `increment` atómico. **No** lo conoce Datom |
| `NUMALBPRO` | **Contador de dominio** de Datom | `DomainCounterKey.forPurchaseNote(storedExercise)` | `("B", <ejercicio de 2 dígitos>, "NUMALBPRO")` | `ensureAndAdvance` — sólo avanza si el número recibido es **mayor**. El puente **nunca** genera un `+1` |
| `IDLINEA` | **Secuencia técnica** de Wingest | `TechnicalSequenceKey.forLineId()` | `("ZZ", 99, "IDLINEA")` | `nextLineIds(count)` — reserva **un bloque** en una única escritura atómica |

Las dos familias son **tipos distintos**, de modo que un camino de escritura mezclado
**no compila**: `ensureAndAdvance` sólo acepta un `DomainCounterKey`, y `nextValue` /
`nextLineIds` sólo aceptan un `TechnicalSequenceKey`.

**El orden de consumo en la creación** es normativo:

```java
// The counters are consumed before the header is built: the advance is a bulk UPDATE
// that clears the persistence context, so nothing may be pending in it (ADR-026).
long idCompra = counterService.nextValue(TechnicalSequenceKey.forPurchaseId(), PurchaseNoteDefaults.USER_CODE);
counterService.ensureAndAdvance(DomainCounterKey.forPurchaseNote(storedExercise), number,
        PurchaseNoteDefaults.USER_CODE);
List<Integer> lineIds = note.lines().isEmpty() ? List.of() : reserveLineIds(note.lines().size());
```

El bloque de `IDLINEA` se reserva **antes** de construir las líneas, porque el mapper
necesita el valor y no lo genera.

### 6.5 Creación, actualización y reconciliación

El flujo completo de `WingestPurchaseNoteGateway.save`:

```
requireForpagCapacity(paymentMethodCode)          ← la guarda de round-trip, antes de nada
  → toStoredExercise(id.exercise())
  → buscar por (CAN, EJEALB, NUMALB)
      ├─ NO existe → create(note, storedExercise, number)
      │     ├─ nextValue(IDCOMPRA)                → idcompra
      │     ├─ ensureAndAdvance(NUMALBPRO, number)
      │     ├─ reserveLineIds(n)                  → bloque de IDLINEA
      │     ├─ saveAndFlush(cabecera)             ← la cabecera debe existir antes que las líneas (FK)
      │     └─ saveAll(líneas) + flush
      └─ SÍ existe  → update(note, entity, storedExercise, number)
            ├─ releer NUMFAC: si > 0 → PurchaseNoteAlreadyInvoicedException
            ├─ updateEntity(entity, note)          ← la fila cargada conserva EJEFAC, NUMFAC e idcompra
            ├─ reconcileLines(...)                 ← por NUMLIN
            ├─ verifyReconciledLines(...)          ← se verifica, no se asume
            └─ flush + flush
```

**La actualización conserva los identificadores de la fila.** `updateEntity` **no**
escribe `CAN`, `EJEALB`, `NUMALB`, `EJEFAC`, `NUMFAC` ni `idcompra`: son la identidad y
el estado de facturación de la fila persistida (ADR-025, ADR-026).

**La reconciliación por número de línea** es la regla que evita el borrado masivo:

| Situación | Comportamiento |
|---|---|
| La línea sobrevive | Conserva su `IDRECNO` **y** su `IDLINEA`; sólo se reescribe su contenido |
| La línea desaparece | Se borra ella sola; nunca el bloque entero |
| La línea es nueva | Recibe un `IDLINEA` del bloque reservado |
| No hay líneas nuevas | **No se reserva ningún identificador** |

Y la reconciliación se **verifica**, no se asume:

```java
// A reconciliation that does not land exactly the expected lines is an incomplete
// reconciliation, so it is detected instead of being assumed.
if (!actual.equals(expected)) {
    throw new IllegalStateException("Purchase note " + exercise + "/" + number
            + " holds the lines " + actual + " instead of the expected " + expected);
}
```

### 6.6 El borrado en cascada

```
1. exists(id)              → si no existe: 404, sin tocar nada
2. isAlreadyInvoiced(id)    → si está facturada: 409
3. releer el estado de facturación DENTRO de la transacción
4. deleteAll(líneas) + flush
5. delete(cabecera)
```

El **flush explícito** entre el paso 4 y el paso 5 es lo que garantiza el orden: las
filas de línea tienen que llegar a la base de datos **antes** de que se elimine la
cabecera. La cascada del esquema es una **red de seguridad**, no el mecanismo.

### 6.7 Concurrencia y metadatos de sincronización

**No hay control de concurrencia optimista.** Ni `@Version`, ni `version`, ni
`lastSyncedAt`, ni `syncStatus`. El UPSERT es por clave natural (ADR-012) y la
serialización la aporta la transacción del adaptador (`@Transactional` en el gateway,
ADR-057). El bridge es *stateless* (ADR-001 §2.2): el único estado persistente que
manipula es el del ERP externo, y ese estado lo posee el ERP externo.

### 6.8 La auditoría como lectura de dos lados

La auditoría **no** escribe. Construye el lado *esperado* con los **escritores reales**
del ERP y el lado *actual* con la fila persistida, y los compara con el motor compartido
de `shared`.

| Lado | Cómo se construye | Identificadores |
|---|---|---|
| **Esperado** | `PurchaseNoteEntityMapper.toEntity(note, 0L)` + `PurchaseNoteLineEntityMapper.toEntity(line, note, 0)` | **Dummies** (`ID_COMPRA_DUMMY = 0L`, `ID_LINEA_DUMMY = 0`) — la auditoría **no reserva** identificadores |
| **Actual** | La fila de `albfaccp` + sus líneas de `albfaclp` | Los reales |

Como ambos lados pasan por el **mismo** constructor de snapshot
(`PurchaseNoteAuditSnapshotMapper`), la normalización es idéntica y la comparación es
**exacta**, no aproximada. La clave del documento la construye un único mapper
(`PurchaseNoteDocumentKeyMapper`), de modo que el snapshot y la lectura por rango
coinciden siempre: `%02d/%06d` → `"26/000100"`.

**Columnas comparables**

| Bloque | Claves semánticas (`AuditColumnKey`) | Columnas físicas |
|---|---|---|
| Cabecera (6) | `PROVIDER_CODE`, `PAYMENT_METHOD`, `ISSUE_DATE`, `TAX_BASE_1`, `TAX_AMOUNT_1`, `TOTAL_AMOUNT` | `CODPRO`, `FORPAG`, `FECALB`, `IMPBAS1`, `IMPIVA1`, `TOTFAC` |
| Línea (8) | `LINE_NUMBER`, `ARTICLE_CODE`, `LINE_DESCRIPTION`, `ORDERED_QUANTITY`, `SHIPPED_QUANTITY`, `UNIT_PRICE`, `UNIT_COST`, `LINE_SUBTOTAL` | `NUMLIN`, `CODART`, `DESMOD`, `CANPED`, `CANSER`, `PRE`, `PRECOS`, `SUBTOT` |

La **única** columna `TRUNCATABLE` es `LINE_DESCRIPTION`: una descripción que el ERP
externo truncó se reporta como **`WARNING`**, no como `ERROR`, porque el truncado de un
campo derivado no rompe la trazabilidad (ADR-009).

---

## 7. Algoritmo de construcción y validación del agregado

### 7.1 Secuencia completa de `PurchaseNoteCommandMapper.toDomain(...)`

```
ENTRADA: PurchaseNoteCommand
         (exercise:int, noteNumber:int, issueDate:LocalDate, providerCode:int,
          paymentMethodCode:String, taxableBase:BigDecimal, vatAmount:BigDecimal,
          totalAmount:BigDecimal, lines:List<PurchaseNoteLineCommand>)

1. si command.issueDate() == null
      → InvalidPurchaseNoteValueException("purchase note issueDate must not be null")

2. PurchaseNoteId id = PurchaseNoteId.create(command.exercise(), command.noteNumber())
      → Exercise.create(exerciseValue)   → 2 o 4 dígitos, si no InvalidExerciseException
      → PurchaseNoteNumber.create(number) → > 0, si no InvalidPurchaseNoteValueException

3. Code providerCode = Code.create(command.providerCode())
      → > 0, si no InvalidCodeException

4. PaymentMethodCode paymentMethodCode = PaymentMethodCode.create(command.paymentMethodCode())
      → no vacío, si no InvalidPurchaseNoteValueException

5. MonetaryAmount taxableBase = MonetaryAmount.create(command.taxableBase())
      → no nulo, no negativo, escala 2

6. MonetaryAmount vatAmount = MonetaryAmount.create(command.vatAmount())
7. MonetaryAmount totalAmount = MonetaryAmount.create(command.totalAmount())

8. lines = command.lines().stream().map(PurchaseNoteCommandMapper::toDomain).toList()
      por cada línea:
        PurchaseNoteLine.create(
            lineNumber,          → > 0
            productCode,         → no vacío, recortado
            Quantity.create(quantity),              → no nula, no negativa, escala 6
            MonetaryAmount.create(unitPrice),        → no nulo, no negativo, escala 2
            MonetaryAmount.create(subtotal),         → no nulo, no negativo, escala 2
            description)         → opcional, sin validación

9. según la construcción:
      VALIDATED → PurchaseNote.create(id, issueDate, providerCode, paymentMethodCode,
                                      taxableBase, vatAmount, totalAmount, lines)
                   ├─ requireNonNull × 7                      → P1–P7
                   ├─ lines == null || lines.isEmpty()        → P8
                   └─ taxableBase.compareTo(sumLineTaxableAmounts(lines)) != 0 → A1
      BYPASS     → new PurchaseNote(id, issueDate, providerCode, paymentMethodCode,
                                   taxableBase, vatAmount, totalAmount, lines)
                   └─ lines == null ? List.of() : List.copyOf(lines)

SALIDA: PurchaseNote inmutable, con lines() inmutable.
```

> **Los VOs se construyen SIEMPRE con sus factorías validadas**, incluso en la
> construcción `BYPASS`. La doble vía no desactiva la validación de los *value objects*:
> lo que desactiva es la validación del **agregado**. Un importe ausente o un código de
> artículo en blanco siguen siendo un payload mal formado en los dos flujos. La
> construcción bypass sólo cambia el resultado de `PurchaseNote.create` frente a
> `new PurchaseNote(...)`.

### 7.2 Orden de validación: por qué ese orden

El orden es **del más específico al más estructural**, y está **fijado por el mapper**,
no por el agregado:

1. **Fecha de emisión** (paso 1): es el único campo cuya ausencia invalida todo el
   documento. Se comprueba **antes** de construir nada, para que el error sea siempre el
   de la fecha.
2. **Identidad** (paso 2): `exercise` y `number` son la clave del documento; sin ellos no
   hay documento que validar.
3. **Referencias** (pasos 3 y 4): el proveedor y la forma de pago son las dos
   referencias del documento.
4. **Importes** (pasos 5–7): los tres valores de la cabecera.
5. **Líneas** (paso 8): la colección.
6. **Invariantes del agregado** (paso 9): sólo cuando todo lo anterior es válido.

**Principio**: el constructor lanza **la primera** invariante violada y **no acumula**
errores. Esto mantiene el mensaje accionable.

Verificado en `PurchaseNoteCommandMapperTest`:

| Test | Qué fija |
|---|---|
| `a_null_issue_date_wins_over_an_invalid_exercise_in_both_constructions` | La fecha gana al ejercicio |
| `an_invalid_exercise_wins_over_the_other_value_objects_in_both_constructions` | El ejercicio gana al resto |
| `a_blank_payment_method_wins_over_the_aggregate_invariants_in_both_constructions` | La forma de pago gana a las invariantes del agregado |

### 7.3 Los modos de fallo y quién los captura

| Modo | Origen | Captura | HTTP |
|---|---|---|---|
| `InvalidPurchaseNoteException` | Regla de negocio del agregado | `SyncPurchaseNoteUseCase` → `PurchaseNoteSyncError.DomainValidationError` | **422** `validation` |
| `InvalidPurchaseNoteValueException` | Formato o rango de un valor | `SyncPurchaseNoteUseCase` → `PurchaseNoteSyncError.MalformedPayload` | **400** `validation` |
| `InvalidExerciseException`, `InvalidCodeException` (shared) | Formato o rango de un valor compartido | Ídem (son `MalformedPayloadException`) | **400** `validation` |
| `PaymentMethodCodeTooLongException` | Capacidad de la columna `FORPAG` | `WingestPurchaseNoteGateway.save` → `DomainException` → handler global | **422** `validation` |
| `PurchaseNoteAlreadyInvoicedException` | Estado de facturación (D-P15) | `ConflictException` → handler global | **409** `already_invoiced` |
| `TechnicalFailureException` | Fallo SQL del ERP externo | `WingestSqlExceptionTranslator` (ADR-056) | **503** `technical_error` |

El mapeo de las excepciones al contrato HTTP vive **exclusivamente** en el
`@RestControllerAdvice` global de `shared` (`GlobalExceptionHandler`, ADR-058): ningún
controller de `purchase` captura excepciones.

### 7.4 Qué **no** garantiza el bypass

El camino de bypass (constructor canónico) **no ejecuta ninguna** invariante:

| Invariante | ¿La garantiza el bypass? | Consecuencia |
|---|---|---|
| P1–P8 (obligatoriedad, líneas no vacías) | **No** | Una nota rehidratada puede tener `lines` vacía y sub-objetos `null` |
| A1 (cuadre de la base imponible) | **No** | Una nota con la base descuadrada se hidrata sin error |
| P9–P13 (integridad de la línea) | **No** | Una línea con `lineNumber == 0` o `productCode` vacío se hidrata sin error |
| V3, V4 (no negativo) | **No** | Un importe o una cantidad negativa puede llegar por la vía de rehidratación |

**Esto es intencionado** (ADR-007 §3.7): una fila legacy que no cumple una invariante
introducida hoy debe seguir siendo legible. El coste es que el agregado, por sí solo,
**no garantiza que lo que lea de Wingest sea coherente** — sólo garantiza que lo que
**Datom** envíe lo sea.

La mitigación está en el **adaptador**: `PurchaseNoteLineEntityMapper.toDomain`
normaliza cada valor ausente antes de construir el VO (`null` → cero o texto vacío), de
modo que la rehidratación nunca revienta por un dato faltante.

### 7.5 Matriz de trazabilidad invariante ↔ test

| Invariante | Test | Fichero |
|---|---|---|
| **P1** `id` no nulo | `purchase_note_id_rejects_a_null_exercise`, `purchase_note_id_rejects_a_null_number` | `PurchaseNoteTest` |
| **P2** `issueDate` no nula | `both_constructions_reject_a_null_issue_date_with_the_same_message`, `a_null_issue_date_wins_over_an_invalid_exercise_in_both_constructions` | `PurchaseNoteCommandMapperTest` |
| **P3** `providerCode` no nulo | `provider_code_with_zero_is_rejected_by_the_canonical_code` | `PurchaseNoteTest` |
| **P4** `paymentMethodCode` no nulo | `a_blank_payment_method_wins_over_the_aggregate_invariants_in_both_constructions` | `PurchaseNoteCommandMapperTest` |
| **P5** `taxableBase` no nulo | `purchase_note_with_null_taxable_base_is_rejected` | `PurchaseNoteTest` |
| **P6** `vatAmount` no nulo | `purchase_note_with_null_taxable_base_is_rejected` (mismo `requireNonNull`) | `PurchaseNoteTest` |
| **P7** `totalAmount` no nulo | `purchase_note_with_null_taxable_base_is_rejected` (mismo `requireNonNull`) | `PurchaseNoteTest` |
| **P8** `lines` no vacía | `purchase_note_without_lines_is_rejected` | `PurchaseNoteTest` |
| **A1** cuadre de la base imponible | `purchase_note_with_line_sum_different_from_taxable_base_is_rejected` | `PurchaseNoteTest` |
| **A1** vía validada | `validated_construction_rejects_an_inconsistent_taxable_base` | `PurchaseNoteCommandMapperTest` |
| **A1** vía bypass (auditoría) | `bypass_construction_keeps_an_inconsistent_taxable_base`, `execute_audits_an_inconsistent_taxable_base_instead_of_rejecting_it` | `PurchaseNoteCommandMapperTest`, `AuditPurchaseNoteUseCaseTest` |
| **P9–P13** integridad de la línea | `sync_with_lines_that_do_not_match_the_header_fails_with_a_domain_validation_error` | `SyncPurchaseNoteUseCaseTest` |
| **V1** `PurchaseNoteId` | `purchase_note_id_rejects_a_null_exercise`, `purchase_note_id_rejects_a_null_number` | `PurchaseNoteTest` |
| **V1** verbatim del ejercicio | `purchase_note_id_keeps_the_four_digit_exercise_verbatim`, `purchase_note_id_keeps_the_two_digit_exercise_verbatim` | `PurchaseNoteTest` |
| **V2** `PurchaseNoteNumber > 0` | `purchase_note_number_with_zero_is_rejected`, `purchase_note_number_with_negative_value_is_rejected` | `PurchaseNoteTest` |
| **V3** `MonetaryAmount` | `monetary_amount_with_null_value_is_rejected`, `a_negative_monetary_amount_is_rejected`, `a_monetary_amount_rounds_a_recurring_decimal_half_up` | `PurchaseNoteTest`, `PurchaseNoteDecimalPolicyTest` |
| **V3** igualdad numérica | `monetary_amount_equality_is_scale_insensitive` | `PurchaseNoteTest` |
| **V4** `Quantity` | `quantity_with_null_value_is_rejected`, `a_negative_quantity_is_rejected`, `a_quantity_keeps_the_six_decimals_of_the_purchase_note`, `quantity_equality_is_scale_insensitive` | `PurchaseNoteTest`, `PurchaseNoteDecimalPolicyTest` |
| **V5** `PaymentMethodCode` | `payment_method_code_with_blank_value_is_rejected`, `payment_method_code_is_trimmed` | `PurchaseNoteTest` |
| **V6** `Exercise` (2 o 4 dígitos) | `purchase_note_id_rejects_an_exercise_with_three_digits` | `PurchaseNoteTest` |
| **V7** `Code > 0` | `provider_code_with_zero_is_rejected_by_the_canonical_code` | `PurchaseNoteTest` |
| Identidad del agregado | `purchase_notes_with_the_same_id_are_equal` | `PurchaseNoteTest` |
| Inmutabilidad de las líneas | `purchase_note_lines_are_copied_defensively_on_bypass_construction` | `PurchaseNoteTest` |
| D-P15 (estado de facturación) | `isAlreadyInvoiced_reports_an_invoiced_note`, `save_of_an_invoiced_note_fails_and_writes_nothing`, `delete_of_an_invoiced_note_fails_and_deletes_nothing`, `theSynchronizationOfAnInvoicedNoteIsRejected`, `theDeletionOfAnInvoicedNoteIsRejected` | `WingestPurchaseNoteGatewayTest`, `PurchaseNoteLifecycleIT` |
| D-P16 (canal fijo) | `the_channel_of_the_lookup_is_the_channel_of_the_integration`, `findByIssueDateRange_ignores_the_rows_of_another_channel` | `WingestPurchaseNoteAuditGatewayTest`, `WingestPurchaseNoteJpaRepositoryTest` |
| ADR-037 (ejercicio de 2 dígitos) | `save_stores_the_two_digit_exercise`, `isAlreadyInvoiced_queries_the_two_digit_exercise`, `exists_queries_the_two_digit_exercise`, `fourDigitExercise_reachesTheUseCaseAsItWasWritten`, `twoDigitExercise_reachesTheUseCaseAsItWasWritten` | `WingestPurchaseNoteGatewaySliceTest`, `WingestPurchaseNoteGatewayTest`, `PurchaseNoteDeleteControllerTest` |
| ADR-026 (contadores) | `save_of_a_note_that_does_not_exist_allocates_the_purchase_identifier`, `save_of_a_note_that_does_not_exist_advances_the_purchase_note_counter`, `save_of_a_note_that_does_not_exist_reserves_a_single_block_of_line_identifiers`, `save_of_an_existing_note_does_not_touch_the_counters`, `theNoteAllocatesTheIdentifiersFromTheCounters` | `WingestPurchaseNoteGatewayTest`, `PurchaseNoteLifecycleIT` |
| Reconciliación de líneas | `theModifiedLinesAreReconciledByTheirLineNumber`, `save_of_an_existing_note_keeps_the_identity_of_the_line_that_survives`, `save_of_an_existing_note_deletes_only_the_removed_lines`, `save_of_an_existing_note_gives_the_added_lines_a_new_identifier`, `save_of_an_existing_note_without_added_lines_reserves_no_line_identifier` | `PurchaseNoteLifecycleIT`, `WingestPurchaseNoteGatewayTest` |
| Cascada de borrado | `delete_removes_the_lines_and_then_the_header`, `theDeletionRemovesTheHeaderAndEveryLine`, `theDeletionOfAnUnknownNoteTouchesNothing` | `WingestPurchaseNoteGatewayTest`, `PurchaseNoteLifecycleIT` |
| Auditoría de solo lectura | `the_audit_never_writes_and_never_reserves_an_identifier` | `WingestPurchaseNoteAuditGatewayTest` |
| Aislamiento del dominio | `domain_layer_does_not_reference_framework_packages` | `ApplicationLayerDependencyTest` |
| Aislamiento de la aplicación | `application_layer_does_not_reference_infrastructure_packages`, `application_layer_does_not_reference_framework_packages` | `ApplicationLayerDependencyTest` |
| Convención de nombres de los puertos | `every_port_follows_the_erp_gateway_naming_convention`, `every_port_declares_the_package_of_its_location` | `ApplicationLayerDependencyTest` |
| Precisión decimal | `the_purchase_domain_does_not_construct_a_decimal_value_with_a_loss_of_precision` | `PrecisionGuardTest` |

### 7.6 Comando de verificación

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl purchase test
```

Suite unitaria y de slice del módulo `purchase` (JUnit 5 + AssertJ + Mockito). No
requiere Docker: los `*IT` sólo corren con `./mvnw verify`, que sí lo requiere
(Testcontainers, ADR-019/ADR-020).

---

## 8. Riesgos y follow-ups

### 8.1 Riesgos abiertos

| # | Tema | Descripción | Origen |
|---|---|---|---|
| **R1** | **La forma de pago no tiene techo en el dominio** | `PaymentMethodCode` acepta cualquier longitud; el corte a 2 caracteres vive en el adaptador. Un `PaymentMethodCode` construido fuera del gateway llega sin guardia. | `PurchaseNoteTest.payment_method_code_longer_than_two_characters_is_accepted` |
| **R2** | **El importe total no se contrasta con base + IVA** | El dominio custodia `taxableBase == Σ líneas` (A1) pero **no** `totalAmount == taxableBase + vatAmount`. | §4.1 |
| **R3** | **La cuota de IVA no es derivable** | No hay tipo impositivo ni porcentaje en el modelo: `vatAmount` es un dato. | §4.3 |
| **R4** | **El importe no lleva moneda** | `MonetaryAmount` no tiene `Currency`: el dominio no puede detectar una mezcla de divisas. | §2.7 |
| **R5** | **El estado de facturación vive en infraestructura** | `PurchaseNoteBillingStatus` es una proyección: el agregado no puede rechazar por sí solo una nota facturada. Deliberado (D-P15). | §3.2 |
| **R6** | **El bypass no garantiza nada** | P1–P13, A1 y V3–V4 sólo se garantizan por la vía validada. | §7.4 |
| **R7** | **La línea no valida `cantidad × precio`** | El dominio **no** comprueba `taxableAmount == quantity × unitPrice`. | §4.1 |
| **R8** | **Numeración de línea no correlativa** | El dominio no exige `lineNumber` únicos ni correlativos, pero la reconciliación por `NUMLIN` asume unicidad. | §5.1 |
| **R9** | **Dobles semánticos en columnas** | `PRE`/`PRECOS`, `CANPED`/`CANSER` y `FECALB`/`FECPED` reciben el mismo valor. | §6.3 |
| **R10** | **`LocalDate` en crudo en el dominio** | `purchase` usa `java.time.LocalDate` donde `sales` usa el VO `shared/.../temporal/Date`. | §2.4 |
| **R11** | **Igualdad numérica vs. `hashCode`** | `MonetaryAmount` y `Quantity` redefinen `equals` con `compareTo` y calculan `hashCode` con `stripTrailingZeros()`. La normalización del cero depende de la JDK y conviene verificarla. | §4.5 |
| **R12** | **Asimetría de nombre `subtotal` / `taxableAmount`** | El contrato HTTP y el comando llaman `subtotal` al importe de línea; el dominio lo llama `taxableAmount`. | §5.4 |
| **R13** | **La auditoría no compara el canal** | `CAN` no está entre las 6 columnas comparables de la cabecera. | §6.8 |
| **R14** | **La descripción truncada es un `WARNING`** | El truncado de `DESMOD` (`char(100)`) no rompe la trazabilidad, pero puede pasar desapercibido. | §6.8 |
| **R15** | **Los importes negativos no son representables** | Sin serie rectificativa en el dominio, un abono no se puede expresar. Es una limitación de modelo, no un defecto de implementación. | §4.2 |
| **R16** | **El canal debe cambiarse en tres sitios a la vez** | `CAN` forma parte de la clave primaria: un cambio de canal afecta a la escritura de la cabecera, la de la línea y todas las consultas por clave natural. | D-P16 |

### 8.2 Decisiones cerradas

| # | Decisión | Estado |
|---|---|---|
| **D-P15** | El estado de facturación del albarán de compra **no** entra en `PurchaseNote`. Vive en la proyección de infraestructura `PurchaseNoteBillingStatus`. | **CERRADA** (ADR-025, ADR-044) — §0.2, §3.2, §6.5 |
| **D-P16** | El canal físico `CAN` **no** entra en el dominio del albarán de compra. Vive en `PurchaseNoteDefaults.CHANNEL`. | **CERRADA** (ADR-049) — §0.2, §6.2 |

### 8.3 Follow-ups que exigen un ADR

| Tema | Pregunta que debe responder el ADR |
|---|---|
| **Importes con signo (R15)** | Cómo representar un abono en un modelo sin serie rectificativa: ¿un VO monetario firmado, una serie en el dominio, o una negativity por flujo? |
| **Divisa del documento (R4)** | Si el albarán de compra debe llevar `Currency`, qué regla de conversión y qué umbral de redondeo se aplican, y qué pasa con la escala 2 del dominio frente a la escala 6 de la columna. |
| **Cuadratura total (R2)** | Si el dominio debe contrastar `totalAmount == taxableBase + vatAmount`, y qué se hace cuando Datom y el ERP externo tienen reglas de redondeo distintas. |
| **Techo de la forma de pago (R1)** | Si el techo de `FORPAG` debe pasar al VO (con el coste de que el dominio conozca la longitud de una columna del ERP externo) o seguir en el adaptador (con el coste de que un VO construido fuera del gateway no lo respete). |

---

## 9. Ficheros del dominio documentados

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
ErpPurchaseNoteGateway.java                    isAlreadyInvoiced · save · exists · delete
ErpPurchaseNoteAuditGateway.java               expectedSnapshot · findSnapshot · findByDateRange
ErpPurchaseProviderReferenceGateway.java       existsProvider(Code)
ErpPurchasePaymentMethodReferenceGateway.java  existsPaymentMethod(PaymentMethodCode)
ErpPurchaseProductReferenceGateway.java        existsProduct(String)
```

**Adaptadores** (`purchase/src/main/java/com/digalco/erp/purchase/infrastructure/`):

```
erp/wingest/gateway/WingestPurchaseNoteGateway.java        escritura, borrado, estado de facturación
erp/wingest/gateway/WingestPurchaseNoteAuditGateway.java   auditoría de solo lectura
erp/wingest/mapper/PurchaseNoteEntityMapper.java           cabecera ↔ dominio + guarda FORPAG
erp/wingest/mapper/PurchaseNoteLineEntityMapper.java       línea ↔ dominio
erp/wingest/mapper/identification/PurchaseNoteIdentificationMapper.java      clave natural, ejercicio de 2 dígitos
erp/wingest/mapper/identification/PurchaseNoteDocumentKeyMapper.java         clave del documento (%02d/%06d)
erp/wingest/mapper/snapshot/PurchaseNoteAuditSnapshotMapper.java             snapshot de auditoría
erp/wingest/repository/PurchaseNoteBillingStatus.java      regla de facturación (NUMFAC > 0)
gateway/ProviderReferenceGateway.java                      neutral de vendor (ADR-048)
gateway/PaymentMethodReferenceGateway.java                 neutral de vendor (ADR-048)
gateway/ProductReferenceGateway.java                       neutral de vendor (ADR-048)
http/controller/PurchaseNoteSyncController.java            POST /api/purchase-notes/sync
http/controller/PurchaseNoteDeleteController.java          DELETE /api/purchase-notes/{e}/{n}
http/controller/PurchaseNoteAuditController.java           POST /api/purchase-notes/audit[/batch]
```

**ADRs relevantes** (`docs/architecture/adr/`):

```
ADR-001-patrón-comunicacion-persistencia-bridge-erp.md      (puente stateless)
ADR-007-two-path-vo-construction.md                          (doble vía de construcción)
ADR-009-politica-truncado-campos-sync-erp.md                 (§2.9: FORPAG round-trip)
ADR-012-jpa-upsert-natural-pk.md                             (UPSERT por clave natural)
ADR-024-english-only-codebase-language-convention.md         (idioma del código)
ADR-025-estado-facturacion-albaranes-wingest.md              (NUMFAC > 0 significa facturado)
ADR-026-dualidad-contadores-wingest.md                       (las dos familias de contadores)
ADR-037-notacion-ejercicio-fiscal-wingest.md                 (el ejercicio se almacena con 2 dígitos)
ADR-044-eliminacion-albaran-compra-wingest.md                (RF-8c: el borrado)
ADR-045-auditoria-consistencia-albaran-compra-wingest.md     (motor de auditoría compartido)
ADR-046-auditoria-por-lotes-albaran-compra-wingest.md        (RF-8d batch)
ADR-047-verificacion-existencia-referencias-albaran-compra.md (guardas de referencias)
ADR-048-desacoplar-adaptadores-referencia-compra-del-selector-vendor.md (adaptadores neutrales)
ADR-049-exclusion-del-canal-fisico-del-dominio-del-albaran-de-compra.md (CAN sale del dominio)
ADR-054-politica-escala-redondeo-monetario.md                (escalas, redondeo, importes no negativos)
ADR-056-clasificacion-canonica-fallos-sql-wingest.md         (503 technical_error)
ADR-057-demarcacion-transaccional-y-logging-en-los-adaptadores-erp.md (@Transactional en el adaptador)
ADR-058-taxonomia-canonica-de-excepciones-y-contrato-http-global.md (400/422/404/409/503)
ADR-059-convencion-de-casos-de-uso-sin-interfaces-ficticias.md (casos de uso como clases concretas)
ADR-060-convencion-nombres-mappers-y-traductores.md         (vocabulario de nombres de los mappers)
ADR-061-contrato-fechas-en-formato-espanol-en-el-borde-rest.md (fechas dd-MM-yyyy en el borde REST)
```
