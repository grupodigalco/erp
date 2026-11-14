# Especificación técnica de dominio — `PurchaseNote` (raíz del agregado)

| Campo | Valor |
|---|---|
| **Módulo** | `purchase` — sin subdominio: el paquete es `com.digalco.erp.purchase` |
| **Agregado** | `com.digalco.erp.purchase.domain.model.PurchaseNote` |
| **Requisito** | RF-8 (sincronización del albarán de compra), RF-8b / RF-8c, RF-8d (auditoría de consistencia) |
| **Paquete** | `com.digalco.erp.purchase.domain.model` |
| **Estado** | **Implementación completa**: dominio, casos de uso `sync` / `delete` / `audit`, adaptadores Wingest sobre `albfaccp` / `albfaclp`, contadores `IDCOMPRA` / `NUMALBPRO` / `IDLINEA`, controladores REST, mappers y tests. El contrato HTTP es el **rico** de ADR-063. |
| **Idioma** | prosa en castellano; identificadores, literales y mensajes en inglés (ADR-024) |
| **Alcance** | La **raíz del agregado** y sus invariantes: la doble vía de construcción, el identificador de cada invariante, las reglas de cada bloque y el contrato HTTP de entrada y salida. El detalle de campo de la línea vive en [`purchase-note-domain-design.md`](purchase-note-domain-design.md) §4. |
| **Documentos relacionados** | [`purchase-note-domain-design.md`](purchase-note-domain-design.md) (documento integral) · [`purchase-note-postman-payloads.md`](purchase-note-postman-payloads.md) (catálogo de payloads) · [`purchase-note-audit-postman-payloads.md`](purchase-note-audit-postman-payloads.md) (catálogo de auditoría) |

> **Alcance de este documento.** Describe el estado **real y verificable** del
> módulo `purchase/`. No hay secciones de "propuesta" ni de "no implementado": la
> capa `infrastructure/` existe, está cableada y está cubierta por pruebas
> unitarias, de slice y de integración contra SQL Server real.

---

## 0. Contexto, desviaciones y decisiones

### 0.1 Mapa de la documentación de `purchase`

| Artefacto | Foco | Cuándo consultarlo |
|---|---|---|
| [`purchase-note-domain-design.md`](purchase-note-domain-design.md) | Documento **integral** del módulo: raíz, entidad de línea, VOs y de dónde vive cada uno, escalas, invariantes A1..A7 y ausencias declaradas, persistencia y contrato HTTP | Lectura completa del módulo |
| **`purchase-note-aggregate-root-spec.md`** (este fichero) | **Especificación técnica normativa de la raíz**: identidad, doble vía de construcción, invariantes con identificador, reglas por bloque y contrato HTTP | Cuando el cambio afecta a la **cabecera**, a las **reglas entre cabecera y líneas** o a la **construcción del agregado** |
| [`purchase-note-overview.svg`](purchase-note-overview.svg) | Forma del agregado sin ruido | Orientación en 30 segundos |
| [`purchase-note-header.svg`](purchase-note-header.svg) | Detalle de cabecera y totales | Modificar un VO de cabecera |
| [`purchase-note-lines.svg`](purchase-note-lines.svg) | Detalle de `PurchaseNoteLine` | Modificar una línea |
| [`sync-purchase-note-usecase-ports.svg`](sync-purchase-note-usecase-ports.svg) | Puertos y adaptadores del caso de uso de sincronización | Modificar el camino de escritura |
| [`delete-purchase-note-usecase-ports.svg`](delete-purchase-note-usecase-ports.svg) | Puertos y adaptadores del caso de uso de borrado | Modificar el borrado |
| [`audit-purchase-notes-usecase-ports.svg`](audit-purchase-notes-usecase-ports.svg) | Puertos y adaptadores de la auditoría (unitaria y por lotes) | Modificar la auditoría |
| [`purchase-note-postman-payloads.md`](purchase-note-postman-payloads.md) | **Catálogo de payloads JSON** del contrato rico, con la respuesta rehidratada y la tabla de errores | Pruebas manuales (Postman / `curl`) |
| [`purchase-note-audit-postman-payloads.md`](purchase-note-audit-postman-payloads.md) | **Catálogo de payloads de auditoría** (RF-8d), con el catálogo real de columnas auditadas | Contrastar lo que Datom envía con lo que el ERP tiene |

### 0.2 Decisiones de arquitectura que gobiernan esta especificación

| # | Decisión | Consecuencia técnica |
|---|---|---|
| **D-P1** | **La identidad del documento es el VO tipado `PurchaseNoteId`** (ejercicio + número), con un **único** accessor `id()`. La serie de facturación es un **atributo**, no parte de la identidad (ADR-039, ADR-053). | `equals` / `hashCode` se apoyan sólo en `id`. Ninguna capa lee `exercise` y `number` por separado. La clave física sigue siendo `(CAN, EJEALB, NUMALB)`. |
| **D-P2** | **El ciclo de vida del documento NO es dominio de este agregado.** Datom gobierna el estado local y Wingest el remoto (facturado / no facturado). | No hay VOs de estado ni metadatos de sincronización en el agregado. Lo que el dominio sí gobierna es la **serie** (`BillingSeries`), que es *tipo de documento*, no *estado*. Ver §3.2. |
| **D-P3** | **El canal `CAN` sale del dominio** (ADR-049). | `PurchaseNote` no tiene atributo `channel`. El canal es la regla fija de la integración (`PurchaseNoteDefaults.CHANNEL = "B"`), propiedad del adaptador. |
| **D-P4** | **La forma de pago viaja por nombre**, no por código (ADR-028). | El dominio.modela `PaymentMethodName`; el **código** lo resuelve la capa de aplicación contra el catálogo y lo escribe la infraestructura. El nombre rehidratado viene de la **descripción** de la proyección. |
| **D-P5** | **Las líneas de compra son planas** (ADR-063). | No hay `LineRole`, ni jerarquía, ni `PackageCount`, ni `LineHierarchy`. `PurchaseNoteLine` es una entidad interna sin identidad propia. |
| **D-P6** | **El estado de facturación lo posee el ERP**: `NUMFAC > 0` (ADR-025). | El agregado no lo modela. La proyección `PurchaseNoteBillingStatus` lo lee y el caso de uso decide. |
| **D-P7** | **El agregador custodia, no calcula** (ADR-063). | El total, la cuota y la base son **datos** que manda Datom. El dominio comprueba que sean **coherentes entre sí** (§4.2), pero no los recalcula a partir de las líneas. |

> **Consecuencia operativa de D-P1**: un albarán sincronizado que cambia en
> Wingest es **otro documento**, no el mismo documento mutado. La regla "crear o
> actualizar" de RF-8 se resuelve por la **clave natural**, no por mutación —
> coherente con ADR-012.

### 0.3 Elementos del encargo que el código **no** contiene

Un documento de diseño que inventa tipos es documentación muerta. Estos elementos se
verificaron **ausentes**:

| Pedido | Realidad verificada | Consecuencia en esta especificación |
|---|---|---|
| Estado del documento | **NO EXISTE** (ni enum ni campo) | Fuera del dominio por D-P2 (§3.2) |
| Jerarquía de líneas (packs, extensiones, `LineRole`) | **NO EXISTE** en `purchase/` | Las líneas son planas por D-P5 (§5.5) |
| `MonetaryAmount` | **NO EXISTE** con ese nombre. El VO real es `shared/.../money/Amount` (importe **con** moneda) | §2.2, §4.6 |
| `PaymentMethodCode` | **NO EXISTE**. El dominio modela el **nombre** (`PaymentMethodName`) | D-P4 (§2.7) |
| `Quantity` propio de compra con escala 6 | **NO EXISTE**. La cantidad usa el `Quantity` **compartido**, de escala **3** | §4.6 |
| Versión / metadatos de sincronización | **NO EXISTE**: ni `@Version`, ni `version`, ni `lastSyncedAt` | Son responsabilidad de infraestructura (§6.7) |
| Lotes persistidos | **NO EXISTE** en `albfaclp` | Ausencia declarada (§2.9) |

---

## 1. Visión general y responsabilidades del agregado

### 1.1 Qué es el albarán de compra

El documento con el que Datom da de alta en el ERP Externo lo que la empresa
**compra**: proveedor, líneas de artículo, valoración, calificación fiscal y
condiciones de pago. Su contrato HTTP es el **rico** de ADR-063 (paridad con
`sales`), con la única diferencia de que sus líneas son **planas**.

### 1.2 Por qué es un *aggregate root*

`PurchaseNote` es la **frontera de consistencia**: se persiste como unidad
(cabecera + líneas), decide si el documento es **válido** y expone la **identidad**
del albarán. Sus VOs no se persisten por separado: viven **dentro** de la cabecera
o de la línea.

### 1.3 Flujo Datom ↔ Wingest (RF-8)

```
Datom ──POST /api/purchase-notes/sync──▶ controller ──▶ SyncPurchaseNoteUseCase
                                                        │  PurchaseNoteCommandMapper (VALIDATED)
                                                        │  PurchaseNote.create(...)        ← invariantes
                                                        │  guardas de referencia
                                                        │  ErpPurchaseNoteGateway.save(...)  ← escritura
                                                        ▼
Datom ◀──200 PurchaseNoteDto (rehidratado)──────────────┘
```

### 1.4 Responsabilidades del agregado

1. **Custodiar** la identidad (`PurchaseNoteId`) y la serie.
2. **Validar** las reglas que sólo el documento entero conoce (A1..A7).
3. **Exponer** sus VOs a la capa de aplicación.
4. **Transportar** las ausencias declaradas (§2.9) sin inventar valores.

### 1.5 Frontera: qué **no** es responsabilidad del agregado

| No es del agregado | Dónde vive |
|---|---|
| El estado de facturación | `PurchaseNoteBillingStatus` (infraestructura) |
| La existencia de proveedor, forma de pago y artículos | Las APIs públicas de `provider`, `shared` y `catalog` |
| El canal `CAN` | `PurchaseNoteDefaults` (ADR-049) |
| El código de la forma de pago | El catálogo `forpag` + `PaymentMethodProjection` |
| Los identificadores técnicos (`idcompra`, `IDLINEA`) | `WingestCounterService` (ADR-026) |
| El mapeo a columnas físicas | Los mappers de `purchase/infrastructure/erp/wingest/` |
| El estado de la auditoría | `purchase/application/usecase/` + el motor compartido |

### 1.6 Convenciones de construcción (ADR-007)

| Vía | Firma | Qué valida | Dónde se usa |
|---|---|---|---|
| **Validada** | `PurchaseNote.create(id, series, dates, references, provider, commercialAgent, paymentMethod, billingType, taxConfiguration, totals, shippingDetails, observations, currency, lines)` | A1..A7 | `SyncPurchaseNoteUseCase` |
| **Bypass** | `new PurchaseNote(...)` (el constructor canónico) | **Nada**: sólo asigna | `PurchaseNoteCommandMapper.Construction.BYPASS` (auditoría) y rehidratación |

El **bypass** es el que permite (a) rehidratar una fila legacy que no cumple las
reglas y (b) auditar un documento incoherente sin rechazarlo: en una auditoría, un
documento que no cuadra es una **discrepancia**, no un error.

Los **value objects** siguen la misma regla: cada `create(...)` valida y el
constructor canónico del record sólo asigna.

### 1.7 Excepciones de dominio

| Excepción | Hereda de | HTTP | Disparada por |
|---|---|---|---|
| `InvalidPurchaseNoteException` | `MalformedPayloadException` | **400** | Un componente obligatorio es nulo |
| `InvalidPurchaseNoteValueException` | `InvalidValueException` | **400** | Un valor o una invariante no se cumple |
| `InvalidObservationTextException` | `InvalidValueException` | **400** | Un texto de observación en blanco |
| `PurchaseNotePaymentDaysTooManyException` | `DomainException` | **422** | Más de dos días de vencimiento |
| `PurchaseNotePaymentMethodTooLongException` | `DomainException` | **422** | El código resuelto no cabe en `FORPAG` |
| `PurchaseNoteProviderNotFoundException` | `MissingReferenceException` | **422** | El proveedor no existe |
| `PurchaseNotePaymentMethodNotFoundException` | `MissingReferenceException` | **422** | La forma de pago no existe |
| `PurchaseNoteProductNotFoundException` | `MissingReferenceException` | **422** | Un artículo no existe |
| `PurchaseNoteAlreadyInvoicedException` | `ConflictException` | **409** | El albarán ya está facturado |
| `PurchaseNoteNotFoundException` | `NotFoundException` | **404** | El albarán no existe (borrado) |
| `PurchaseNotePaymentMethodLookupException` | `TechnicalFailureException` | **503** | El catálogo no se pudo leer |

---

## 2. Anatomía de la entidad raíz (`PurchaseNote`)

### 2.1 Árbol de componentes

```
PurchaseNote                                        (purchase/domain/model/PurchaseNote.java)
├── id              PurchaseNoteId                   ← purchase/domain/model/vo
│   ├── exercise    Exercise                         ← shared/domain/valueobjects/fiscal
│   └── number      NoteNumber                       ← shared/domain/valueobjects/fiscal
├── series          BillingSeries                    ← shared/domain/valueobjects/billing
├── dates           DocumentDates                    ← purchase/domain/model/vo
├── references      References                       ← purchase/domain/model/vo
├── provider        PurchaseProvider                 ← purchase/domain/model/vo
├── commercialAgent Optional<AgentName>              ← shared/domain/valueobjects/name
├── paymentMethod   PaymentMethod                    ← shared/domain/valueobjects/payment
├── billingType     BillingType                      ← shared/domain/valueobjects/payment
├── taxConfiguration TaxConfiguration                ← purchase/domain/model/vo
│   ├── vatRegime     VatRegime                      ← shared/domain/valueobjects/tax
│   ├── vatExemption  VatExemption                   ← purchase/domain/model/vo
│   ├── documentVatRates DocumentVatRates            ← purchase/domain/model/vo
│   └── withholding   Withholding                    ← purchase/domain/model/vo
├── totals          DocumentTotals                   ← purchase/domain/model/vo
│   └── breakdown    List<VatBreakdownLine>          ← purchase/domain/model/vo
├── shippingDetails ShippingDetails                  ← purchase/domain/model/vo
├── observations    DocumentObservations             ← purchase/domain/model/vo
├── currency        DocumentCurrency                 ← purchase/domain/model/vo
└── lines           List<PurchaseNoteLine>           ← purchase/domain/model
    └── (por línea)  lineNumber, sku, description, weight, quantity, warranty,
                     pricing (unitCost, unitPrice, discount), taxInfo,
                     serialNumbers, batches
```

### 2.2 Campo a campo: obligatoriedad y regla

| Campo | Tipo | Obligatorio | Regla |
|---|---|---|---|
| `id` | `PurchaseNoteId` | sí | Ejercicio (2 o 4 dígitos) + número (`> 0`) |
| `series` | `BillingSeries` | sí | `MAIN` \| `RECTIFYING` \| `REVERSE_CHARGE` |
| `dates` | `DocumentDates` | sí | `orderDate` obligatoria; las otras dos opcionales |
| `references` | `References` | sí | Las tres opcionales; en blanco = ausencia |
| `provider` | `PurchaseProvider` | sí | Código (`> 0`) y nombre comercial no nulos |
| `commercialAgent` | `Optional<AgentName>` | no | En blanco = sin agente (`CODREP = 4`) |
| `paymentMethod` | `PaymentMethod` | no | El nombre no puede estar en blanco; los días van de 1 a 31, sin duplicados y **máximo dos** |
| `billingType` | `BillingType` | no | Sin columna en el ERP |
| `taxConfiguration` | `TaxConfiguration` | sí | Régimen y exención no nulos; al menos un tipo impositivo |
| `totals` | `DocumentTotals` | sí | §4.2 |
| `shippingDetails` | `ShippingDetails` | no | El tipo de porte no es nulo |
| `observations` | `DocumentObservations` | sí | Ambos textos opcionales |
| `currency` | `DocumentCurrency` | sí | La divisa del documento; el tipo de cambio es uno en euros |
| `lines` | `List<PurchaseNoteLine>` | sí | **Al menos una** (A2) |

### 2.3 Identificación

- El acceso es **único**: `note.id()`.
- La **serie** es un atributo: `note.series()`. No forma parte de `equals`.
- Físicamente: `EJEALB` (dos dígitos, ADR-037), `NUMALB`, `SERFAC`.

### 2.4 Fechas — `DocumentDates`

| Campo | Columna | Nota |
|---|---|---|
| `issueDate` | `FECALB` | Si falta, se usa la fecha de pedido |
| `deliveryDate` | — | **Ausencia declarada** |
| `orderDate` | `FECPED` | Obligatoria |

Formato `dd-MM-yyyy` en el borde REST (ADR-061).

### 2.5 Proveedor — `PurchaseProvider`

`Code` + `TradeName`. El nombre **no** se persiste (`CODPRO` es todo lo que hay en
la cabecera): la rehidratación devuelve `tradeName: null`.

### 2.6 Agente comercial

`Optional<AgentName>`: el nombre del agente, no el código. El código es de la
infraestructura (`AgentColumnTranslator`, ADR-027). Un agente en blanco se
normaliza a **ausencia**, no a un error.

### 2.7 Condiciones comerciales y facturación

| Concepto | Contrato | Columna | Nota |
|---|---|---|---|
| Forma de pago | `paymentMethod.paymentMethod` (**nombre**) | `FORPAG` (**código**) | El nombre se resuelve contra `forpag`; el código es el que se escribe |
| Días de vencimiento | `paymentMethod.paymentDays` | `DIAPAG1`, `DIAPAG2` | **Máximo dos** (ADR-009) |
| Intervalo | `paymentMethod.intervalDays` | `PRIVEN`, `ENTVEN` | |
| Número de vencimientos | *(sólo en la respuesta)* `numberOfPayments` | `NUMVEN` | El contrato de entrada no lo lleva: lo deduce el catálogo |
| Periodicidad | `billingType` | — | **Ausencia declarada** |

### 2.8 Moneda y tipo de cambio — `DocumentCurrency`

`Currency` + `ExchangeRate`. En euros el tipo de cambio es **uno** por
definición. Cuando la divisa no es EUR, los importes se escriben en dos grupos de
columnas (base y `*DIV`) y el tipo de cambio es lo que los relaciona.

### 2.9 Logística — `ShippingDetails`

| Concepto | Columna | Nota |
|---|---|---|
| `transportType` | `TIPPOR` | `PAID` \| `DUE`; truncado a 75 |
| `carrier.code` | `CODTRA` | El **nombre** no se persiste |
| `weight` | `PESO` | |
| `tracking.code` | `tracking` | Truncado a 30; la **URL** no se persiste |
| `freightCost` | `IMPPOR` | `null` = sin coste manual; se escribe a cero |
| — | `VOL` | Sin fuente en el dominio: cero |

**No** hay direcciones: la cabecera de compra no tiene columnas de dirección.

### 2.10 Observaciones — `DocumentObservations`

`publicObservations` (`OBSPED`) e `internalObservations` (`OBSINT`). Ambas
opcionales; en blanco es ausencia.

### 2.11 Configuración fiscal — `TaxConfiguration`

| Concepto | Contrato | Columna |
|---|---|---|
| Régimen | `taxConfiguration.vatRegime` | `REGIVA` |
| Exención | `taxConfiguration.vatExemption` (`NONE` \| `EXEMPT`) | `TIPIVA` |
| Tipos impositivos | `taxConfiguration.vatRates[]` | `TPCIVA1..5` (uno por tramo) |
| Retención | `taxConfiguration.withholding` | `TANIRPF`, `IMPBASIRPF`, `IMPIRPF` |

`TaxConfiguration.rateFor(vatType)` devuelve la tasa de una categoría: cero si el
documento está exento o si la categoría no está declarada.

---

## 3. Identidad, estados y ciclo de vida

### 3.1 Identidad natural

```
PurchaseNoteId = (Exercise, NoteNumber)
```

| Regla | Consecuencia |
|---|---|
| La identidad es **sólo** `id` | `equals` / `hashCode` no miran la serie, el proveedor ni los importes |
| El ejercicio admite 2 o 4 dígitos | `2026` y `26` son el mismo ejercicio |
| El número es `> 0` | `NoteNumber` lo garantiza |
| El acceso es **único** (`id()`) | Ninguna capa lee los componentes por separado (ADR-053) |

La clave física del ERP es `(CAN, EJEALB, NUMALB)` y el ejercicio se guarda con
**dos dígitos**: la conversión vive en un solo sitio,
`PurchaseNoteIdentificationMapper.toStoredExercise` (ADR-037).

### 3.2 Estados del documento — no modelados en el dominio (D-P2)

| Estado | Dónde vive |
|---|---|
| Borrador / emitido / sincronizado / anulado | **Datom**, fuera del bridge |
| Facturado / no facturado | **Wingest**: `NUMFAC > 0` (ADR-025), leído por `PurchaseNoteBillingStatus` |

El agregado **no** replica ninguno de los dos. La única "clasificación" que
gobierna es la **serie**, que es *tipo de documento* y no *estado*.

### 3.3 Ciclo de vida

```
        (no existe en el ERP)
              │  POST /sync
              ▼
        ┌───────────┐   POST /sync   ┌───────────┐
        │  EXISTE  │ ──────────────▶ │  EXISTE  │   (actualización: UPSERT por
        │ (creado) │                 │(actualiz.)│    clave natural)
        └────┬─────┘                 └─────┬─────┘
             │                             │
             │ DELETE                      │ DELETE
             ▼                             ▼
        (no existe)                   (no existe)
```

El borrado se rechaza con **409** si el albarán está facturado.

### 3.4 La revalidación del estado de facturación

El estado de facturación se lee **dos veces**:

1. En el caso de uso, antes de escribir (`isAlreadyInvoiced`) → **409**.
2. En el gateway, **dentro de la misma transacción** de escritura o de borrado.

Así, un albarán facturado entre la validación y el `save` (o entre la validación y
el `delete`) **no** se escribe ni se borra.

---

## 4. Liquidación económica: la base imponible es la suma de las líneas

### 4.1 Principio: el dominio **custodia**, no calcula (D-P7)

Datom es la fuente de verdad de los importes: el total, la cuota y la base son
**datos**. El dominio no los recalcula a partir de las líneas; comprueba que sean
**coherentes entre sí** y que **expliquen** las líneas.

### 4.2 Las igualdades de `DocumentTotals.create(...)`

| # | Igualdad | Dónde se comprueba |
|---|---|---|
| **T1** | `taxableBase == Σ breakdown[].taxableBase` | `DocumentTotals.create` |
| **T2** | `taxAmount == Σ breakdown[].taxAmount` | `DocumentTotals.create` |
| **T3** | `total == taxableBase + taxAmount − withholdingAmount` | `DocumentTotals.create` |
| **T4** | Todos los importes comparten la moneda de `taxableBase` | `DocumentTotals.create` |
| **T5** | `breakdown[].totalAmount == breakdown[].taxableBase + breakdown[].taxAmount` | `VatBreakdownLine.create` |
| **T6** | Ninguna base ni cuota negativa; una línea de desglose con base y cuota a cero se rechaza | `VatBreakdownLine.create` |

> La **retención** no se descuenta del desglose: el desglose es por **categoría de
> IVA** y su `totalAmount` es el total **sin** retención. Por eso el `total` del
> documento y el `totalAmount` del desglose **no** coinciden cuando hay retención.

### 4.3 El papel de la retención

| Regla | Comprobación | HTTP |
|---|---|---|
| `totals.withholdingAmount` es **cero** si el documento no lleva retención | A5 | **400** |
| `totals.withholdingAmount` **coincide** con `taxConfiguration.withholding.amount` | A5 | **400** |

La retención es, por tanto, un dato **doble**: vive en la configuración fiscal y
se refleja en los totales. El dominio exige que las dos cifras coincidan.

### 4.4 El signo de los importes

Los importes del dominio (`Amount`) **no pueden ser negativos**: un documento con
un importe negativo no es representable (ADR-054). La única excepción es la
**cantidad** de la línea, que es un valor con signo y sólo puede ser negativa en la
serie `RECTIFYING` (A6).

> **A6 es, en la práctica, inalcanzable.** La valoración de la línea
> (`LineCommercialPricing.create`) se calcula **antes** que el aggregate y rechaza
> un importe de línea negativo. Una cantidad negativa acaba rechazada por la
> valoración, con el mensaje `pricing.lineTotal … must not be negative`. La regla
> A6 documenta la **intención** (sólo la serie rectificativa admite devoluciones),
> pero hoy el camino de escritura no la deja llegar.

### 4.5 `DocumentTotals.matches(other)` — contraste post-guardado

`matches` compara dos juegos de totales por **contenido**: importes con
`compareTo` (independiente de la escala) y desgloses **por posición**. Es el
predicado que permite contrastar lo escrito con lo releído.

### 4.6 La política de escalas (ADR-054)

| Escala | Valor | Dónde |
|---|---|---|
| `DecimalScales.MONEY_SCALE` | **2** | Todos los importes del dominio |
| `DecimalScales.COLUMN_SCALE` | **6** | Las columnas `numeric(19,6)` del ERP |
| `Quantity.SCALE` | **3** | La cantidad de la línea (VO **compartido**) |
| `Weight.SCALE` | **3** | El peso |
| `PurchaseNoteDefaults.QUANTITY_SCALE` | **6** | La **columna** `CANPED` / `CANSER` (escala física, no de dominio) |
| `PurchaseNoteDefaults.TAX_RATE_SCALE` | **3** | `TPCIVA*` (son tasas) |
| `PurchaseNoteDefaults.DISCOUNT_PERCENTAGE_SCALE` | **2** | `TANDTO` (es un porcentaje) |
| `PurchaseNoteDefaults.EXCHANGE_RATE_SCALE` | **8** | `ULTVAL` |
| Redondeo | `HALF_UP` | `DecimalScales.ROUNDING_MODE` |

> Un importe con **más de 2 decimales se redondea** (no se rechaza); uno
> **negativo se rechaza**. Y la escala de la cantidad es **3**, la del VO
> compartido: la divergencia "3 en `sales`, 6 en `purchase`" que todavía dice
> ADR-054 ya **no** se cumple en el dominio de compra (el 6 es la escala de la
> **columna**).

---

## 5. Relación con las líneas e invariantes del agregado

### 5.1 La colección de líneas

`List<PurchaseNoteLine>` es una **entidad interna**: la línea no tiene accessor de
identidad propia y se identifica por su `lineNumber` dentro del documento. El
agregado expone `lines()` como lista inmutable (`List.copyOf`).

### 5.2 Invariantes de agregación sobre las líneas — A1..A7

| # | Invariante | Consecuencia observable |
|---|---|---|
| **A1** | `id`, `series`, `dates`, `references`, `observations`, `provider`, `taxConfiguration`, `currency` y `totals` no son nulos | **400** `validation` |
| **A2** | El documento tiene **al menos una línea** | **400** `validation` |
| **A3** | Los **números de línea son únicos** | **400** `validation` |
| **A4** | Todos los importes (totales, desglose, retención, portes, líneas) comparten la **divisa del documento** | **400** `validation` |
| **A5** | `totals.withholdingAmount` coincide con la retención de la configuración fiscal, y vale **cero** si no hay retención | **400** `validation` |
| **A6** | Una cantidad negativa sólo se admite en la serie `RECTIFYING` | **400** `validation` (ver §4.4) |
| **A7** | La base del desglose es la suma de los importes de las líneas **por categoría de IVA**, admitiendo como única diferencia el **coste de portes** (tramo `STANDARD`) | **400** `validation` |

### 5.3 Justificación de cada invariante

| # | Por qué |
|---|---|
| A1 | Sin identidad, sin proveedor o sin totales no hay documento: el ERP no tiene dónde escribirlo |
| A2 | Un albarán sin líneas no tiene contenido comercial; además, el gateway no podría emparejar nada |
| A3 | `NUMLIN` es la clave de emparejamiento de la reconciliación: dos líneas con el mismo número son ambiguas |
| A4 | El ERP tiene **dos** grupos de columnas de importe (base y `*DIV`): un documento con dos divisas no se puede escribir sin decidir cuál manda |
| A5 | La retención se escribe en **tres** columnas (`TANIRPF`, `IMPBASIRPF`, `IMPIRPF`) y se descuenta del total: si el total no la refleja, la fila contable no cuadra |
| A6 | Una cantidad negativa es una **devolución**, y sólo la serie rectificativa la representa |
| A7 | El desglose por tramo es lo que el ERP necesita para liquidar el IVA: si no explica las líneas, la liquidación es incorrecta |

### 5.4 Invariantes de línea (`PurchaseNoteLine.create(...)`) — L1..L6

| # | Invariante |
|---|---|
| **L1** | `lineNumber`, `sku`, `description`, `weight`, `quantity`, `warranty`, `pricing` y `taxInfo` no son nulos |
| **L2** | La línea no lleva **series y lotes** a la vez |
| **L3** | Los números de serie no se repiten |
| **L4** | Hay **exactamente un** número de serie por unidad (valor absoluto de la cantidad) y la cantidad es **entera** |
| **L5** | Las cantidades de los lotes **suman exactamente** la cantidad de la línea |
| **L6** | Los números de lote no se repiten |

### 5.5 Lo que la línea NO modela

| Ausente | Por qué |
|---|---|
| Jerarquía (padre, rol de pack, extensión) | Las líneas de compra son planas (ADR-063, D-P5) |
| `LineComment` / `COMENTAR` | `albfaclp` no tiene esa columna y la compra no tiene jerarquía que comentar |
| Almacén (`CODALM`) | El dominio no transporta almacén |
| Volumen (`VOL`) | El dominio no transporta volumen |
| Fecha propia de la línea | `FECENT` guarda la fecha de emisión del documento |
| Lotes persistidos | `albfaclp` no tiene columna de lote |
| Garantía persistida | `albfaclp` no tiene columna de garantía |

---

## 6. Persistencia y mapeo bidireccional (Datom ↔ Wingest)

### 6.1 Topología: cabecera + N líneas planas

| Tabla | Contenido | Clave |
|---|---|---|
| `albfaccp` | La cabecera | `(CAN, EJEALB, NUMALB)` |
| `albfaclp` | Las líneas | `(CAN, EJEALB, NUMALB, NUMLIN)` |

### 6.2 Mapeo bidireccional — reparto de responsabilidades

| Dirección | Qué hace | Dónde |
|---|---|---|
| Dominio → ERP | Traduce los VOs a columnas, aplicando escala, redondeo, truncado y conversión a la moneda base | `PurchaseNoteEntityMapper` y sus sub-mappers |
| ERP → Dominio | Lee las columnas y **reconstruye** los VOs, en la vía **bypass** | `PurchaseNoteEntityMapper.toDomain` / `withLines` |
| Dominio → HTTP | Traduce el agregado al `PurchaseNoteDto` | `PurchaseNoteDtoMapper` |
| HTTP → Dominio | Traduce el comando al agregado, en vía validada o bypass | `PurchaseNoteCommandMapper` |

> **La rehidratación es la segunda mitad del contrato.** Como el ERP no tiene
> columna para algunos datos (§2.9), el DTO rehidratado **no** es la petición
> invertida: es el estado real. La lista de ausencias está en
> [`purchase-note-postman-payloads.md`](purchase-note-postman-payloads.md) §2.5.

### 6.3 Mapeo de cabecera — "concepto ↔ columna física"

| Concepto | Columna | Escala / cap |
|---|---|---|
| `id.exercise` | `EJEALB` | `exercise % 100` |
| `id.number` | `NUMALB` | |
| `series` | `SERFAC` | `BillingSeriesColumnTranslator` |
| `provider.code` | `CODPRO` | |
| `dates.issueDate` | `FECALB` | |
| `dates.orderDate` | `FECPED` | |
| `paymentMethod` (código) | `FORPAG` | `char(2)`: cap comprobado **antes** de escribir |
| Condiciones de cobro | `NUMVEN`, `PRIVEN`, `ENTVEN`, `DIAPAG1`, `DIAPAG2` | |
| `commercialAgent` | `CODREP` | `AgentColumnTranslator` |
| `references.orderReference` | `SUPED` | `char(50)`, truncado |
| `observations` | `OBSPED`, `OBSINT` | |
| `taxConfiguration` | `REGIVA`, `TIPIVA`, `TPCIVA1..5` | |
| `taxConfiguration.withholding` | `TANIRPF`, `IMPBASIRPF`, `IMPIRPF` | |
| `currency` | `CODDIV`, `ULTVAL` | `numeric(19,8)` |
| `totals` | `TOTFAC`, `IMPBAS1..5`, `IMPIVA1..5` | `numeric(19,6)` |
| `shippingDetails` | `CODTRA`, `TIPPOR`, `IMPPOR`, `tracking`, `PESO` | `TIPPOR` 75, `tracking` 30 |
| Importes en divisa | `*DIV` | `numeric(19,6)` |
| — | `EJEFAC`, `NUMFAC`, `CODUSU`, `COMUNICA`, `SEMANA`, `idcompra`, `VOL`, `ESIMPBAS*`, `TPCREC*`, `IMPREC*`, `IMPDESPRO`, `TANDESPRO` | Sin fuente en el dominio |

### 6.4 Mapeo de línea — "concepto ↔ columna física"

| Concepto | Columna | Escala / cap |
|---|---|---|
| `lineNumber` | `NUMLIN` | |
| — | `IDLINEA` | Contador técnico |
| `sku` | `CODART` | `char(20)` |
| `description` | `DESMOD` | `char(100)`, **truncada** |
| `quantity` | `CANPED` **y** `CANSER` | `numeric(19,6)` |
| `weight` | `PESO` | `numeric(19,6)` |
| — | `FECENT` | La fecha de emisión del documento |
| `pricing.unitPrice` | `PRE` | `numeric(19,6)` |
| `pricing.unitCost` | `PRECOS` | `numeric(19,6)` |
| `pricing.lineTotal` | `SUBTOT` | `numeric(19,6)` |
| `pricing.discount` | `TANDTO` | `numeric(6,2)`: sólo el **porcentual** |
| `taxInfo.vatType` | `TIPIVAART` | `ProductVatTypeColumnTranslator` |
| `serialNumbers` | `SERIE` | Separados por comas |
| Importes en divisa | `PREDIV`, `SUBTOTDIV`, `PUNVERDIV` | `PUNVERDIV` a cero |
| — | `CODALM`, `VOL` | Vacíos o a cero |

### 6.5 Los tres contadores (ADR-026)

| `CAN` | `EJE` | `ELEMENTO` | Familia | Avance |
|---|---|---|---|---|
| `ZZ` | `99` | `IDCOMPRA` | Técnica | `+1` atómico (`nextValue`) |
| `B` | `26` | `NUMALBPRO` | De dominio | Sólo `ensureAndAdvance` cuando el número entrante es mayor |
| `ZZ` | `99` | `IDLINEA` | Técnica | Un bloque entero por albarán (`nextLineIds`) |

### 6.6 Reconciliación, creación y actualización

| Momento | Contadores | Líneas |
|---|---|---|
| **Creación** | `IDCOMPRA` (+1), `NUMALBPRO` (avance condicional), bloque de `IDLINEA` | Todas nuevas |
| **Actualización** | **Ninguno** | Emparejadas por `NUMLIN`: sobreviven, se reescriben o se borran una a una |

Los campos de identidad y de estado (`CAN`, `EJEALB`, `NUMALB`, `SERFAC`,
`EJEFAC`, `NUMFAC`, `idcompra`) **no** se tocan en una actualización: son de la fila
persistida.

### 6.7 Concurrencia y metadatos de sincronización

No hay **ni** `@Version` **ni** `@Lock`: el UPSERT es por clave natural y el
llamador es único (ADR-001 §2.2, ADR-012). La demarcación transaccional vive en
los **adaptadores** (ADR-057): lectura en `@Transactional(readOnly = true)`,
escritura compuesta en `@Transactional`.

### 6.8 La auditoría como lectura de dos lados

La auditoría construye **dos** instantáneas de la misma fila:

| Lado | Cómo se construye |
|---|---|
| **Esperado** | Con los **escritores reales** (`PurchaseNoteEntityMapper.toEntity`), a partir del payload de Datom |
| **Real** | Con el **lector real**, a partir de la fila almacenada |

Como los dos lados pasan por los mismos mappers, la comparación es **exacta**: un
albarán que el bridge acaba de escribir audita con **cero** discrepancias, aunque
haya truncado, redondeo o conversión de divisa. El catálogo de columnas
comparadas está en
[`purchase-note-audit-postman-payloads.md`](purchase-note-audit-postman-payloads.md) §5.

---

## 7. Algoritmo de construcción y validación del agregado

### 7.1 Secuencia completa de `PurchaseNoteCommandMapper.toDomain(command, construction)`

```
1. currency        →  Currency.fromCode(dto.currency())      → si no existe: 400
2. exercise        →  Exercise.create(...)                    → si no tiene 2 o 4 dígitos: 400
3. series          →  BillingSeries (token normalizado)      → si no existe: 400
4. number          →  NoteNumber.create(...)                  → si es ≤ 0: 400
5. dates           →  DocumentDates.create(issue, delivery, order)   → orderDate obligatoria
6. references      →  References.create(...)                  → en blanco = ausencia
7. provider        →  PurchaseProvider.create(code, tradeName)
8. commercialAgent →  AgentName.create(...)                   → en blanco = ausencia
9. paymentMethod   →  PaymentMethod.create(nombre, días, intervalo, nº vencimientos)
10. billingType    →  BillingType (token normalizado)
11. taxConfiguration → TaxConfiguration.create(régimen, exención, tipos, retención)
12. totals         →  DocumentTotals.create(...)              → T1..T4
13. shippingDetails→  ShippingDetails.create(...)
14. observations   →  DocumentObservations.create(...)
15. currency       →  DocumentCurrency.create(divisa, tipo de cambio)
16. lines          →  por cada línea:
      quantity, lineNumber, sku, description, weight, warranty,
      pricing = LineCommercialPricing.create(unitCost, unitPrice, discount, quantity),
      taxInfo  = LineTaxInfo.create(vatType, vatRate),
      serialNumbers, batches
      →  en vía VALIDATED: PurchaseNoteLine.create(...)      → L1..L6
      →  en vía BYPASS:    new PurchaseNoteLine(...)          → sin validar
17. PurchaseNote.create(...)                                  → A1..A7   (sólo vía VALIDATED)
```

### 7.2 Orden de validación: por qué ese orden

| Orden | Razón |
|---|---|
| La **divisa** primero | Es la que empuja la moneda a todos los importes: sin ella no se puede construir ningún `Amount` |
| Los **identificadores** antes que el resto | Un documento sin identidad no se puede ni comparar ni escribir |
| Los **bloques** antes que las **líneas** | El desglose y los totales se construyen contra la moneda del documento |
| Las **líneas** al final | Necesitan la moneda y la cantidad, y su importe es lo que A7 contrasta con el desglose |
| Las **invariantes del agregado** al final | A7 necesita las líneas ya construidas |

### 7.3 Los modos de fallo y quién los captura

| Modo | Excepción | HTTP | Quién la captura |
|---|---|---|---|
| Valor malformado | `InvalidPurchaseNoteValueException`, `InvalidExerciseException`, `InvalidCodeException`, `InvalidProductSkuException` | **400** | `GlobalExceptionHandler` |
| Invariante del agregado | `InvalidPurchaseNoteValueException` | **400** | `GlobalExceptionHandler` |
| Referencia inexistente | `PurchaseNote*NotFoundException` | **422** | `GlobalExceptionHandler` |
| Conflicto de estado | `PurchaseNoteAlreadyInvoicedException` | **409** | `GlobalExceptionHandler` |
| Cap de columna *round-trip* | `PurchaseNotePaymentDaysTooManyException`, `PurchaseNotePaymentMethodTooLongException` | **422** | `GlobalExceptionHandler` |
| Fallo técnico | `TechnicalFailureException` | **503** | `GlobalExceptionHandler` |

> **Ningún controller del módulo contiene un `try/catch`** (ADR-058).

### 7.4 Qué **no** garantiza el bypass

El bypass no comprueba **ninguna** invariante de §5: ni A1..A7, ni L1..L6. En
particular, tolera un documento sin líneas, una cantidad negativa en cualquier
serie, totales descuadrados, una moneda mixta y una retención incoherente.

Es lo correcto: la lectura no puede fallar por el estado de una fila ya
persistida, y la auditoría necesita **reportar** esas diferencias en lugar de
**rechazar** el documento.

### 7.5 Matriz de trazabilidad invariante ↔ test

| Invariante | Test |
|---|---|
| A1, A2, A3, A4, A5, A6, A7 | `PurchaseNoteTest` |
| T1..T4 | `DocumentTotalsTest` |
| T5, T6 | `VatBreakdownLineTest` |
| L1..L6 | `PurchaseNoteLineTest` |
| Cascada y descuento fijo | `LineDiscountTest`, `LineCommercialPricingTest` |
| Construcción validada / bypass | `PurchaseNoteCommandMapperTest` |
| Rehidratación | `PurchaseNoteEntityMapperTest`, `PurchaseNoteLineEntityMapperTest` |
| Contrato HTTP | `PurchaseNoteSyncControllerTest`, `PurchaseNoteDeleteControllerTest`, `PurchaseNoteAuditControllerTest` |
| Ciclo completo contra SQL Server real | `PurchaseNoteLifecycleIT` |

### 7.6 Comando de verificación

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl purchase verify
```

---

## 8. Riesgos y follow-ups

### 8.1 Riesgos abiertos

| # | Riesgo | Impacto | Seguimiento |
|---|---|---|---|
| R1 | Los **VOs estructurales** (`DocumentTotals`, `TaxConfiguration`, `LineDiscount`, `LineTaxInfo`, `DocumentDates`, `LineCommercialPricing`, `ShippingDetails`) están **duplicados** en `purchase/` y en `sales/note/`, idénticos salvo por la excepción que lanzan | Dos copias que divergen con el tiempo | Exige un ADR propio (ADR-063 lo anuncia) |
| R2 | La regla **A6** es inalcanzable: la valoración rechaza antes un importe negativo | La serie rectificativa no admite líneas negativas | Documentado (§4.4) |
| R3 | El **descuento de importe fijo** y los **lotes** no tienen columna | Se pierden en la lectura | Ausencia declarada |
| R4 | El **nombre** de la forma de pago se persiste **sólo** a través de `FORPAG`: el código, no el nombre | El nombre rehidratado depende de la proyección del catálogo | ADR-028 |
| R5 | `albfaclp` no tiene columna de **garantía** ni de **lote** | El DTO rehidratado pierde esos datos | Ausencia declarada |

### 8.2 Decisiones cerradas

| # | Decisión | Dónde |
|---|---|---|
| D-P1 | Identidad tipada `PurchaseNoteId` con un único accessor | ADR-039, ADR-053 |
| D-P2 | El estado del documento no es dominio | ADR-001, ADR-025 |
| D-P3 | El canal sale del dominio | ADR-049 |
| D-P4 | La forma de pago viaja por nombre | ADR-028 |
| D-P5 | Las líneas son planas | ADR-063 |
| D-P6 | Facturado ⇔ `NUMFAC > 0` | ADR-025 |
| D-P7 | El dominio custodia, no calcula | ADR-054, ADR-063 |

### 8.3 Follow-ups que exigen un ADR

| # | Follow-up |
|---|---|
| F1 | Extraer los VOs estructurales a `shared/` (R1) |
| F2 | Decidir si el descuento de importe fijo merece una columna o si la ausencia se acepta como contrato |
| F3 | Revisar la regla A6 frente a la valoración de la línea (R2) |

---

## 9. Ficheros del dominio documentados

| Fichero | Qué define |
|---|---|
| `purchase/domain/model/PurchaseNote.java` | La raíz y las invariantes A1..A7 |
| `purchase/domain/model/PurchaseNoteLine.java` | La entidad de línea y las invariantes L1..L6 |
| `purchase/domain/model/vo/PurchaseNoteId.java` | La identidad tipada |
| `purchase/domain/model/vo/*.java` | El resto de VOs propios del módulo |
| `purchase/domain/exception/*.java` | Las excepciones del dominio |
| `purchase/application/mapper/PurchaseNoteCommandMapper.java` | La construcción validada y bypass |
| `purchase/application/mapper/PurchaseNoteDtoMapper.java` | La rehidratación hacia el DTO |
| `purchase/application/dto/PurchaseNoteCommand.java` | El comando interno |
| `purchase/application/dto/PurchaseNoteDto.java` | El DTO de la respuesta |
| `purchase/application/usecase/*.java` | Los cuatro casos de uso y sus excepciones |
| `purchase/infrastructure/http/dto/PurchaseNoteRequest.java` | El contrato HTTP de entrada |
| `purchase/infrastructure/http/dto/PurchaseNoteLineRequest.java` | El contrato HTTP de la línea |
| `purchase/infrastructure/http/controller/*.java` | Los cuatro endpoints |
