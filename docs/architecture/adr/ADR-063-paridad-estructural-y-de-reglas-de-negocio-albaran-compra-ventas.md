# ADR-063: Paridad estructural y de reglas de negocio entre el albarán de compra y el de venta

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-13 |
| **Alcance** | `purchase/`: el **dominio** (`domain/model/`, `domain/model/vo/`, `domain/exception/`), la **capa de aplicación** (`application/dto/`, `application/mapper/`, `application/usecase/`, `application/error/`), el **adaptador HTTP** (`infrastructure/http/`) y el **adaptador Wingest** (`infrastructure/erp/wingest/`: entidades, mappers, gateway, repositorios) del albarán de compra, que pasan a seguir las mismas reglas de negocio, los mismos invariantes y la misma estructura que `sales/`. `shared/`: extracción de los Value Objects y los traductores que pasan a ser compartidos por los dos módulos de negocio (`BillingSeries`, `LineNumber`, `Quantity`, `NoteNumber`, `BillingSeriesColumnTranslator`, el mapeo de tramos de IVA). **No toca** el motor de auditoría de `shared/application/audit/` (ADR-045, ADR-062), ni los endpoints de auditoría ni de borrado, ni el cuerpo de error `ErrorResponse`, ni los módulos `customer/`, `provider/`, `catalog/`, ni el DDL real de Wingest. |
| **Modifica** | **Enmienda** [ADR-049](./ADR-049-exclusion-del-canal-fisico-del-dominio-del-albaran-de-compra.md) §2.1 (el canal `CAN` se queda fuera del dominio **y** del contrato JSON, y el adaptador fija `'B'`), [ADR-044](./ADR-044-eliminacion-albaran-compra-wingest.md) §1.5 y §2.2 (idioma de señalización: `purchase` adopta las excepciones canónicas de `sales`), [ADR-045](./ADR-045-auditoria-consistencia-albaran-compra-wingest.md) §2.5 (el conjunto de columnas comparables se amplía), [ADR-054](./ADR-054-politica-escala-redondeo-monetario.md) §2.3 (la escala de la cantidad deja de divergir: `purchase` adopta la regla de `sales`), [ADR-053](./ADR-053-identidad-albaran-venta-vo-y-invariantes-del-agregado.md) §1.3 (el patrón de identidad por VO tipado es ahora **compartido** por los dos agregados), [ADR-046](./ADR-046-auditoria-por-lotes-albaran-compra-wingest.md) §2.6 (el canal fijo `'B'` se confirma como regla del adaptador). La enmienda **E7** (§6.7) no enmienda ninguna otra ADR: **registra** el cierre de la Fase 2B —el mapeo de `FECPED`, `NUMVEN`/`PRIVEN`/`ENTVEN` y los límites físicos declarados de `albfaccp` / `albfaclp`— que esta misma ADR había dejado provisional (§5.2). **No modifica** ADR-001 a ADR-042, ADR-043, ADR-047, ADR-048, ADR-050, ADR-051, ADR-052, ADR-055 a ADR-061 ni ADR-062. |
| **Decisiones relacionadas** | [ADR-007](./ADR-007-two-path-vo-construction.md) (doble vía de construcción de VOs), [ADR-009](./ADR-009-politica-truncado-campos-sync-erp.md) (truncado: *round-trip* vs derivado), [ADR-026](./ADR-026-dualidad-contadores-wingest.md) (las dos familias de contadores), [ADR-027](./ADR-027-resolucion-agente-comercial-codrep.md) (catálogo canónico del agente comercial, `CODREP`), [ADR-028](./ADR-028-unificacion-mapeo-formas-pago-wingest.md) (traductor canónico de condiciones de pago), [ADR-030](./ADR-030-unificacion-codigo-intrastat-catalog-sales.md) (un VO compartido por dos módulos vive en `shared/`), [ADR-035](./ADR-035-respuesta-sincronizacion-albaran-rehidratado.md) (la sincronización responde con el documento rehidratado), [ADR-037](./ADR-037-notacion-ejercicio-fiscal-wingest.md) (el ejercicio se normaliza a dos dígitos en la infraestructura), [ADR-042](./ADR-042-decouple-wire-contracts-from-wingest-physical-codes.md) (los códigos físicos viven sólo en el traductor), [ADR-058](./ADR-058-taxonomia-canonica-de-excepciones-y-contrato-http-global.md) (taxonomía canónica de excepciones), [ADR-061](./ADR-061-contrato-fechas-en-formato-espanol-en-el-borde-rest.md) (fechas `dd-MM-yyyy` en el borde REST), [ADR-062](./ADR-062-contrato-http-canonico-de-auditoria-compartido.md) (contrato HTTP canónico de auditoría) |
| **Enmiendas** | §6 E1 — ADR-049 §2.1: el canal físico se queda fuera del dominio **y** del contrato JSON, y el adaptador fija `'B'`; §6 E2 — ADR-044 §1.5 y §2.2: `purchase` adopta el idioma de excepciones de `sales`; §6 E3 — ADR-045 §2.5: el conjunto de columnas comparables de la auditoría se amplía a las columnas recién mapeadas; §6 E4 — ADR-054 §2.3: la escala de la cantidad de `purchase` pasa de 6 a 3 decimales y el signo lo valida el agregado; §6 E5 — ADR-053 §1.3: el patrón de identidad por VO tipado es compartido por los dos agregados; §6 E6 — ADR-046 §2.6: el canal fijo `'B'` se confirma como regla del adaptador; §6 E7 — cierre de la Fase 2B: `FECPED` lleva la fecha de pedido, `NUMVEN`/`PRIVEN`/`ENTVEN` se escriben desde el VO `PaymentMethod` y los límites físicos de `albfaccp` / `albfaclp` quedan declarados. |
| **Tracking** | [`odd/tasks/purchase-sales-parity.md`](../../../odd/tasks/purchase-sales-parity.md) |
| **Nota (2026-11-17)** | [ADR-067](./ADR-067-payload-canonico-albaran-compra-dto-unico.md) completa esta paridad **en la frontera HTTP**: el albarán de compra pasa de tres tipos de payload a un único `PurchaseNoteDto` (`purchase/application/dto/`), con el patrón exacto de `SalesNoteDto`, y el mapper único `PurchaseNoteDtoMapper` conserva `Construction { VALIDATED, BYPASS }` (ADR-007 §7). Enmienda el §3.3 (la fila de `paymentMethod.numberOfPayments`). |
| **Nota (2026-11-17)** | [ADR-068](./ADR-068-consumo-directo-de-la-api-publica-de-aplicacion.md) completa esta paridad **en la resolución de referencias**: `purchase` consume la API pública de aplicación de sus dueños (`LocateProviderUseCase`, `LocateProductUseCase`) y resuelve la forma de pago con un resolver de su propia capa de aplicación (`PurchaseNotePaymentMethodResolver`), exactamente como `sales` (`LocateCustomerUseCase`, `LocateProductUseCase`, `SalesNotePaymentMethodResolver`); los tres puertos `ErpPurchase*ReferenceGateway` y sus tres adaptadores se retiran (ADR-047 §2.2). |

---

## 1. Contexto

### 1.1 Dos albaranes, un ERP, dos dominios

El bridge expone a Datom dos operaciones gemelas: sincronizar un **albarán de venta**
(`sales/`) y sincronizar un **albarán de compra** (`purchase/`). Ambas escriben en Wingest,
ambas responden al mismo estilo de contrato, ambas se auditan contra el ERP externo y ambas
comparten la tabla de contadores. Lo que **no** comparten es el modelo.

El albarán de venta tiene un dominio rico: identidad tipada, serie de facturación, régimen
fiscal, exención de IVA, tipos impositivos por línea y desglose en cabecera, retención de
IRPF, descuentos en cascada o de importe fijo, números de serie, lotes, moneda y tipo de
cambio, portes, observaciones, agente comercial, y una jerarquía de líneas con packs y
extensiones. Treinta y seis Value Objects y un agregado con **doce** invariantes de
construcción validada.

El albarán de compra tiene **cinco** Value Objects y un agregado con **tres** invariantes.
Su contrato HTTP expone ocho campos de cabecera y seis de línea. Su cabecera en Wingest
—`albfaccp`— mapea **16 de ~145** columnas y su línea —`albfaclp`— mapea **16 de ~65**.

### 1.2 El hueco, Medido

| | `sales` | `purchase` |
|---|---|---|
| Value Objects de dominio | 36 | 5 |
| Invariantes del agregado (fábrica validada) | 12 | 3 |
| Columnas de cabecera mapeadas | 103 de 187 (`albfacca`) | 17 de 148 (`albfaccp`) |
| Columnas de línea mapeadas | 31 de 95 (`albfacli`) | 16 de 66 (`albfaclp`) |
| Serie de facturación (`SERFAC`) | `BillingSeries` → `SERFAC` | constante `1` (`PurchaseNoteDefaults.SERFAC_MAIN`) |
| IVA por línea | `TIPIVAART` | `""` fijo |
| Desglose de IVA en cabecera | `IMPBAS1..5` / `IMPIVA1..5` / `TPCIVA1..5` | `IMPBAS1` / `IMPIVA1` fijos a los totales |
| Retención de IRPF | `TANIRPF` / `IMPIRPF` / `IMPBASIRPF` | no mapeadas |
| Descuento de línea | `TANDTO` (cascada equivalente) | `TANDTO = 0` fijo |
| Números de serie | `SERIE` | no mapeados |
| Moneda y tipo de cambio | grupo `*DIV` completo | no mapeado |
| Jerarquía de líneas | `COMENTAR` (sobre JSON) + `PADRE` | — (líneas planas) |
| Respuesta de la sincronización | el albarán rehidratado (ADR-035) | `{exercise, number}` |

### 1.3 El dato que cambia la decisión: las tablas de compra **son** las de venta

`albfaccp` y `albfaclp` no son un subconjunto reducido de `albfacca` y `albfacli`: son sus
**gemelas**. Comparten la clave natural `(CAN, EJEALB, NUMALB)` en la cabecera y
`IDRECNO` como identidad en la línea; comparten `SERFAC`, `CODPRO`/`CODCLI`, `FORPAG`,
`TANIRPF`, `IMPBASIRPF`, el juego completo `IMPBAS1..5` / `IMPIVA1..5` / `IMPREC1..5` /
`TPCIVA1..5` / `TPCREC1..5`, `ESIMPBAS1..4`, `ULTVAL`, `CODDIV`, `regiva`, `TIPIVA`,
`IVAINC`, el grupo `*DIV` completo, `OBSINT`, `TRACKING`, `PESO`, `VOL`, `TIPPOR`, `CODTRA`,
`USUPROP`; y en la línea comparten `CODART`, `DESMOD`, `CANPED`, `CANSER`, `PRE`, `PRECOS`,
`SUBTOT`, `TANDTO`, `TANDTO2`, `CODALM`, `TIPIVAART`, `SERIE`, `DESLOT`, `CODLOT`, `PREDIV`,
`SUBTOTDIV`, `PUNVERDIV`, `UNIPRE`, `PRELOT`, `PESO` y `VOL`.

**La capacidad física de la paridad existe casi entera.** Lo que falta no es espacio en la
tabla: es el modelo, el contrato y el adaptador. Por eso esta ADR no es una ampliación de
alcance oportunista: es la corrección de un **desequilibrio de diseño** entre dos módulos que
hablan con el mismo ERP, con el mismo consumidor y con el mismo estilo de contrato.

### 1.4 Por qué ahora

Datom consume los dos endpoints. Un albarán de compra que no puede expresar el IVA por línea,
ni un descuento, ni una retención, ni una serie, ni la moneda, es un albarán de compra que
Datom **no puede enviar** sin perder información. El dominio de compra se quedó corto cuando
se construyó (RF-8, 2026-11-07) y las sucesivas auditorías SOLID & DRY fueron **corrigiendo
el módulo por dentro** —el canal fuera del dominio (ADR-049), los adaptadores de referencia
neutros (ADR-048), la escala del dinero (ADR-054), la taxonomía de excepciones (ADR-058)— sin
plantar la pregunta de fondo: *¿por qué dos albaranes del mismo ERP tienen dos dominios?*

### 1.5 El principio que gobierna el reparto

> **El dominio manda sobre Wingest, nunca al revés.**

Un campo que Wingest no tiene columna **no** se recorta del dominio por el hecho de que no se
pueda persistir: se declara. Y un campo que el ERP sí tiene y el dominio no modela **no** se
rellena con un valor inventado en silencio: o se mapea, o se documenta como pérdida conocida y
auditada. La paridad se declara en el **dominio** y se **verifica** en el adaptador.

---

## 2. Decisión

La decisión tiene cinco partes, y cada una tiene un costo que se acepta explícitamente.

### 2.1 Identidad: `exercise` + `number`, y nada más

El agregado `PurchaseNote` conserva su identidad como el par **(ejercicio, número)**, expuesto
por un **único** accessor `id()` y con `equals`/`hashCode` apoyados **sólo** en ese par. Es
exactamente el patrón de ADR-053, y `purchase` ya lo cumple: esta ADR lo **fija** y lo
convierte en la regla de los dos módulos (ver §6 E5).

La unicidad —"no puede haber dos albaranes con el mismo ejercicio y número"— la garantiza la
clave natural de Wingest `(CAN, EJEALB, NUMALB)` con `CAN = 'B'` fijo: el ejercicio se
normaliza a dos dígitos en la infraestructura (ADR-037), de modo que `2026` y `26` son **la
misma** clave y no pueden coexistir. No hay una segunda identidad ni un discriminante de
serie: un albarán rectificativo **sustituye** al que comparte ejercicio y número, igual que
en `sales`.

### 2.2 Serie de facturación: atributo obligatorio, fuera de la clave

`series` entra en el dominio de compra como **atributo obligatorio** del agregado, con el
**mismo vocabulario cerrado** que `sales`: `MAIN`, `RECTIFYING`, `REVERSE_CHARGE`. Se persiste
en `SERFAC` de `albfaccp` —columna `numeric(2,0)` que **ya existe** y que hoy se escribe con
la constante `1`— mediante el **mismo traductor** que `sales`, extraído a `shared/`.

La serie **no** forma parte de la identidad: un albarán rectificativo con el mismo ejercicio y
número es **el mismo documento** y lo reemplaza. Es el mismo comportamiento que en `sales`
(ADR-039, ADR-053) y el mismo que ya tienen los endpoints de borrado de los dos módulos
(ADR-036, ADR-044).

El código físico de la serie (`1` / `2` / `3`) vive **exclusivamente** en el traductor de
`shared/` (ADR-042): ni el dominio, ni el contrato JSON, ni la auditoría exponen el entero.

**Consecuencia de negocio.** La serie gobierna el signo de las líneas: una cantidad negativa
sólo es admisible en un albarán `RECTIFYING`. En `purchase` esa regla pasa a existir, y con
ella la capacidad de registrar **abonos** de compra, que hoy el dominio de compra rechaza sin
matiz.

### 2.3 Canal de Wingest: `'B'`, asunto del adaptador

`CAN` **no** es un atributo del dominio de compra, **no** viaja por el contrato JSON y **no**
aparece en la auditoría. Lo fija el adaptador en `'B'`, en un único punto por tabla, con la
constante que ya existe (`PurchaseNoteDefaults.CHANNEL`).

Esta es la decisión de ADR-049 §2 y §2.1, que esta ADR **confirma y amplía**: no basta con que
el canal salga del dominio, sino que tampoco sale del **contrato**. No hay ninguna razón de
negocio para que Datom pueda elegir el canal físico de un albarán de compra: la integración es
fija. El canal es un **detalle del discriminador de tipo de documento** que el ERP usa, y esa
es exactamente la razón por la que pertenece al adaptador (ADR-049 §2.1).

### 2.4 Líneas planas: la única diferencia funcional

En `purchase` **no existen** packs, componentes de pack, extensiones de taller, extensiones de
garantía ni, en general, líneas padre/hija. **Todas** las líneas son independientes y su
número es un número de línea, no una posición jerárquica.

Todo lo demás —el resto de los invariantes del agregado, los impuestos por línea y el
desglose en cabecera, los descuentos simples y en cascada, los números de serie, las formas de
pago, las condiciones de cobro, las observaciones, la moneda y el tipo de cambio, los
agentes, las referencias, las fechas, los totales y su coherencia— sigue **exactamente** las
mismas reglas e invariantes de `sales`.

**Consecuencia física.** `albfaclp` no tiene columna `COMENTAR` ni columna `PADRE`: no hay
sobre de JSON que escribir ni padre que persistir. La planitud no es una mutilación del
modelo, es el estado natural de la tabla de líneas de compra.

### 2.5 Impuestos, descuentos y totales: la misma aritmética

El agregado de compra adopta la **misma** coherencia de totales que `sales`:

- la **base imponible total** es la suma de las bases de línea;
- la **cuota de IVA total** es la suma de las cuotas del desglose;
- el **desglose de IVA** tiene una línea por categoría impositiva, con su base, su cuota y su
  total, y **su base coincide** con la suma de las bases de las líneas de esa categoría;
- el **total** es `base + cuota − retención`;
- la **retención de IRPF** es coherente con el total: cero si el documento no lleva retención;
- cada línea lleva su **categoría de IVA** y su **tipo impositivo**, y el tipo impositivo de
  la línea se resuelve contra los tipos del documento.

En la tabla, el desglose se escribe en el juego de **tramos** `IMPBAS1..5` / `IMPIVA1..5` /
`TPCIVA1..5` de `albfaccp`, con **la misma correspondencia** entre categoría de IVA y número
de tramo que usa `sales`: `STANDARD` → 1, `REDUCED` → 2, `SUPER_REDUCED` → 3, `SPECIAL` → 4,
`SUPER_REDUCED_SPECIAL` → 5. Esa correspondencia se extrae a `shared/`: es conocimiento del
ERP, y dos módulos que escriben en tablas gemelas no pueden tener dos tablas de correspondencia.

El **descuento de línea** se escribe en `TANDTO` con la **misma** regla que `sales`: una
cascada de porcentajes se persiste como su **porcentaje equivalente**, y un descuento de
importe fijo —que no tiene porcentaje— se escribe como cero. Es la misma pérdida conocida y
deliberada de `sales`, no una invención: un descuento de importe fijo **no tiene** columna
porcentual en Wingest.

### 2.6 Contrato HTTP: el mismo JSON que `sales`, con las divergencias declaradas

`POST /api/purchase-notes/sync` expone un `PurchaseNoteDto` con la **misma forma** que
`SalesNoteDto`: `exercise`, `series`, `number`, `dates`, `references`, `provider`, `commercialAgent`,
`paymentMethod`, `billingType`, `taxConfiguration`, `totals`, `shippingDetails`, `observations`,
`currency` y `lines`. Y cada línea lleva `lineNumber`, `sku`, `description`, `weight`,
`quantity`, `warranty`, `pricing`, `taxInfo`, `serialNumbers` y `batches`.

**La respuesta cambia**: la sincronización de compra pasa a responder con el **albarán
rehidratado** desde el ERP externo, igual que hace `sales` desde ADR-035. Hoy responde
`{exercise, number}`; a partir de aquí responde el documento persistido, con el estado
realmente almacenado. Es un **cambio de contrato publicado** y **necesita migración del
cliente Datom**, como el de las fechas de ADR-061 §2.4.

**La forma de pago pasa de código a nombre.** El contrato de compra expone hoy
`paymentMethodCode` —el código `FORPAG` crudo— y el dominio de compra lo lleva como un
*carrier* puro (ADR-049 §2). Con la paridad, el contrato expone el **nombre** de la forma de
pago, como `sales`, y el **código se resuelve** en el servidor contra el catálogo `FORPAG`
(ADR-028), con el guard de existencia de ADR-032. El cap de dos caracteres del código pasa a
ser un límite del **ERP**, no del dominio: si el ERP devolviera un código más largo, el
albarán se rechaza con 422, nunca se trunca (ADR-009).

Las **divergencias** del contrato, todas justificadas por la tabla física y **ninguna** por
comodidad del modelo, son las de §3.3.

---

## 3. Mapeo del dominio de compra a Wingest

### 3.1 Cabecera — `albfaccp`

| Concepto de dominio (compra) | Tipo | Columna Wingest | Nota |
|---|---|---|---|
| Identidad: ejercicio | `Exercise` | `EJEALB` | Normalizado a 2 dígitos en el adaptador (ADR-037) |
| Identidad: número | `NoteNumber` | `NUMALB` | Clave natural con `CAN` y `EJEALB` |
| Canal | — (no es de dominio) | `CAN` | Fijo `'B'` en el adaptador (§2.3) |
| Serie de facturación | `BillingSeries` | `SERFAC` | Traductor en `shared/`; `1`/`2`/`3` |
| Proveedor | `Code` | `CODPRO` | Guard de existencia previo (ADR-047) |
| Nombre comercial del proveedor | `TradeName` | — | Se rehidrata del módulo `provider` (§3.4) |
| Agente comercial | `AgentName` | `CODREP` | Catálogo canónico de `shared/` (ADR-027) |
| Fecha de emisión | `Date` | `FECALB` | `dd-MM-yyyy` en el borde REST (ADR-061). Sin fecha de emisión propia se usa la de pedido |
| Fecha de entrega | `Date` | — | `albfaccp` **no tiene columna** de fecha de entrega: la rehidratación devuelve la fecha **ausente** (§6 E7) |
| Fecha de pedido | `Date` | `FECPED` | `FECPED` lleva la **fecha de pedido**; sin fecha de pedido propia se usa la de emisión (§6 E7) |
| Referencia de pedido | `NoteReference` | `SUPED` | `varchar(50)` |
| Observaciones públicas | `ObservationText` | `OBSPED` | `varchar(MAX)` |
| Observaciones internas | `ObservationText` | `OBSINT` | `varchar(MAX)` |
| Forma de pago (nombre) | `PaymentMethodName` | `FORPAG` | Código de 2 caracteres; el nombre se rehidrata del catálogo (ADR-028) |
| Condiciones de cobro | `PaymentDays` / `PaymentIntervalDays` | `DIAPAG1`, `DIAPAG2`, `PRIVEN`, `ENTVEN` | `PRIVEN` = intervalo entre cobros; `ENTVEN` = intervalo de entrada (sólo si hay más de un vencimiento). Ver §5.2 |
| Número de vencimientos | `NumberOfPayments` | `NUMVEN` | **Nº de vencimientos**; se escribe desde el VO de dominio `PaymentMethod` (`numberOfPayments`), igual que `NUMPAG` en `sales` (§5.2) |
| Periodicidad de facturación | `BillingType` | — | `albfaccp` **no tiene columna** (`TIPFAC` no existe): vive en el dominio, viaja en el contrato HTTP y se audita, pero no se persiste (§6 E7) |
| Régimen fiscal | `VatRegime` | `regiva` | Traductor canónico de `shared/` (ADR-043) |
| Exención de IVA | `VatExemption` | `TIPIVA` / `IVAINC` | Sin columna directa; se documenta |
| Tipos impositivos del documento | `DocumentVatRates` | `TPCIVA1..5` | Tramos por categoría de IVA |
| Categoría de IVA → tramo | `ProductVatType` | `IMPBAS1..5` / `IMPIVA1..5` / `TPCIVA1..5` | Correspondencia canónica en `shared/` |
| Base imponible total | `Amount` | `IMPBAS1..5` | Suma de los tramos no nulos |
| Cuota de IVA total | `Amount` | `IMPIVA1..5` | Suma de los tramos no nulos |
| Retención: tipo | `WithholdingRate` | `TANIRPF` | `numeric(5,2)` |
| Retención: base | `Amount` | `IMPBASIRPF` | |
| Retención: importe | `Amount` | `IMPIRPF` | |
| Total del documento | `Amount` | `TOTFAC` | `base + cuota − retención` |
| Coste total (Σ coste × cantidad) | derivado | — | Sin columna en `albfaccp` |
| Descuento total del documento | derivado | `TANDESPRO` / `IMPDESPRO` | El dominio no transporta descuento global |
| Divisa | `Currency` | `*DIV` | Grupo completo de divisa (§3.3) |
| Tipo de cambio | `ExchangeRate` | `ULTVAL` | |
| equivalence surcharge | — | `IMPREC1..5` / `TPCREC1..5` | Fuera del modelo: se escribe cero |
| Datos de portes | `ShippingDetails` | `CODTRA`, `TIPPOR`, `IMPPOR`, `TRACKING`, `PESO`, `VOL` | Sin dirección (§3.3) |
| Estado de facturación | — | `EJEFAC`, `NUMFAC` | `0`/`0` al nacer; facturado ⇔ `NUMFAC > 0` (ADR-025, ADR-044) |
| Auditoría de escritura | — | `CODUSU`, `COMUNICA`, `SEMANA`, `idcompra` | Constantes del adaptador |
| Última línea | — | `ULTLIN` | Columna disponible en `albfaccp`; se mapea con la de `sales` |

> **Límites físicos declarados de `albfaccp`** (§6 E7). La tabla de cabecera de compra **no
> tiene columna** para la periodicidad de facturación (`TIPFAC` no existe) ni para la **fecha de
> entrega** de la cabecera. Ambas cosas siguen modeladas en el **dominio** y viajan por el
> **contrato HTTP** —la periodicidad además se **audita**—, pero no tienen dónde persistirse: la
> rehidratación devuelve la fecha de entrega **ausente** y la periodicidad **no** se rehidrata
> desde la fila. Son **ausencias declaradas**, no recortes del dominio (§1.5).

### 3.2 Línea — `albfaclp`

| Concepto de dominio (compra) | Tipo | Columna Wingest | Nota |
|---|---|---|---|
| Número de línea | `LineNumber` | `NUMLIN` | Clave de reconciliación (ADR-029) |
| Identificador técnico de línea | — | `IDLINEA` | Reservado en bloque por el contador (ADR-026, ADR-029) |
| Canal / ejercicio / número de albarán | — | `CAN`, `EJEALB`, `NUMALB` | Fijo/derivado |
| SKU | `ProductSku` | `CODART` | Placeholder cuando el SKU no es utilizable |
| Descripción | `LineDescription` | `DESMOD` | `varchar(100)`; truncado derivado (ADR-009) |
| Cantidad | `Quantity` | `CANPED` / `CANSER` | Escala 3 decimales (§6 E4) |
| Peso | `Weight` | `PESO` | |
| Coste unitario | `Amount` | `PRECOS` | |
| Precio unitario | `Amount` | `PRE` | |
| Total de línea | `Amount` | `SUBTOT` | `precio × cantidad − descuento` |
| Descuento de línea | `LineDiscount` | `TANDTO` | Cascada → porcentaje equivalente; fijo → 0 (§2.5) |
| Categoría de IVA | `ProductVatType` | `TIPIVAART` | Traductor canónico de `shared/` (ADR-042) |
| Tipo impositivo de línea | `VatRate` | — (heredado de `TPCIVA*`) | Se resuelve contra la cabecera |
| Números de serie | `SerialNumber` | `SERIE` | Separados por `,`; mismo formato que `sales` |
| Garantía de línea | `WarrantyDays` | — | `albfaclp` **no tiene columna** de garantía: la rehidratación devuelve la garantía **ausente** (§6 E7) |
| Lotes | `LineBatchAllocation` | — | Sin columna **mapeada** en `albfaclp` (`DESLOT` / `CODLOT` no se persisten), igual que en `sales`; la rehidratación devuelve la lista de lotes **vacía** (§6 E7) |
| Almacén | — | `CODALM` | El dominio no transporta almacén: vacío |
| Divisa de la línea | `Amount` | `PREDIV` / `SUBTOTDIV` | Grupo `*DIV` |
| Jerarquía de línea | — | — | **No existe** en compra (§2.4) |

> **Límites físicos declarados de `albfaclp`** (§6 E7). La tabla de línea de compra **no tiene
> columna** para la **garantía** de la línea, y sus columnas de lote (`DESLOT` / `CODLOT`) **no
> se mapean**. Los dos conceptos siguen modelados en el **dominio** y viajan por el **contrato
> HTTP**, pero no tienen dónde persistirse: la rehidratación devuelve la garantía **ausente** y
> la lista de lotes **vacía**. Son **ausencias declaradas**, no recortes del dominio (§1.5).

### 3.3 Divergencias del contrato de compra frente al de venta

Cada divergencia tiene una razón **física** o de **negocio**, nunca de conveniencia del
modelo.

| Divergencia | Razón |
|---|---|
| La línea **no** lleva `hierarchy` | No hay packs ni extensiones en compra (§2.4); `albfaclp` no tiene `COMENTAR` ni `PADRE` |
| La línea **no** lleva `intrastatCode` | `albfaclp` no tiene `arancel` ni `hscode`; `albfacli` sí los tiene, aunque `sales` tampoco los mapea |
| `shippingDetails` **no** lleva `deliveryAddress` | `albfaccp` no tiene columnas de dirección (`CODPOSENV`, `CALENV`, `NOMENV`, `codpaisenv`); `albfacca` sí. En `sales`, además, el `CODPOSENV` que sí se persiste guarda el **código postal canónico** de Wingest, verificado contra el catálogo `CODPOS` antes de escribir (ADR-066): la compra no tiene ni la columna ni la regla |
| `shippingDetails` **no** lleva `packageCount` | `albfaccp` no tiene `NUMBUL`; `albfacca` sí |
| El contrato de **petición** de `paymentMethod` publica `numberOfPayments` como propiedad **opcional**, pero el camino de escritura la **ignora** | La columna de compra es `NUMVEN` (no `NUMPAG`) y su semántica sigue pendiente de confirmación del owner sobre el ERP real (ADR-063 §5.3): el campo se **rehidrata** en la respuesta y no se **escribe** (ADR-067 §2.3) |
| La respuesta de la sincronización **no** cambia de forma | La compra pasa a responder el albarán rehidratado, como `sales` (ADR-035) |
| El nombre comercial del proveedor se rehidrata, no se persiste | `albfaccp` no tiene `FIRCLI*`; el nombre vive en la ficha del proveedor |

### 3.4 Lo que se rehidrata de otro módulo

Dos datos del documento de compra **no** tienen columna propia en `albfaccp` y se rehidratan
desde el módulo dueño, con el mismo patrón que ADR-028 (§"el nombre de la forma de pago se
rehidrata del catálogo, nunca del código"):

- el **nombre comercial del proveedor**, desde la API pública de `provider/`;
- el **nombre de la forma de pago**, desde la descripción de `FORPAG`.

Ninguno de los dos se **deriva** del código: se **resuelve**. Si la referencia no existe, el
albarán se rechaza con el código de error correspondiente (`provider_not_found`,
`payment_method_not_found`), igual que en `sales` (ADR-031, ADR-032, ADR-047).

---

## 4. Value Objects: reutilizar, extraer o duplicar

### 4.1 Ya viven en `shared/` y se reutilizan tal cual

`Exercise`, `IntrastatCode`, `ProductSku`, `Code`, `TradeName`, `AgentName`, `LegalName`,
`Date`, `DateTime`, `Amount`, `Currency`, `ExchangeRate`, `DecimalScales`, `ProductVatType`,
`VatRegime`, `WithholdingRate`, `PaymentMethod`, `PaymentMethodName`, `BillingType`,
`PaymentDays`, `PaymentIntervalDays`, `NumberOfPayments`, `PaymentDay`, `Address` y sus
partes, `Contact` y sus partes, `Country` / `CountryCode`, `ShippingServiceName`,
`TransportType`, `WarrantyDays`, `CategoryCode`.

`purchase` **deja de usar** sus cuatro duplicados locales:

| Duplicado local de `purchase` | Se sustituye por | Consecuencia |
|---|---|---|
| `MonetaryAmount` (sin divisa) | `shared` `Amount` + `Currency` | La compra pasa a tener **divisa**, como `sales` |
| `PaymentMethodCode` (código `FORPAG` crudo) | `shared` `PaymentMethod` + `PaymentMethodName` | La forma de pago pasa a ser un **nombre**, no un código |
| `Quantity` (escala 6, sin signo) | `shared` `Quantity` (escala 3, con signo) | §6 E4 |
| `PurchaseNoteNumber` | `shared` `NoteNumber` | Un solo VO de número de albarán |

### 4.2 Se extraen de `sales/` a `shared/`

Los siguientes VOs y traductores pasan a `shared/`, porque **dos módulos de negocio** los
consumen (AGENTS.md §2: *"los Value Objects consumidos por ≥ 2 módulos de negocio viven en
`shared/domain/valueobjects/`"*):

| Artefacto | Hogar actual | Hogar nuevo |
|---|---|---|
| `BillingSeries` | `sales/…/note/domain/valueobjects/` | `shared/domain/valueobjects/billing/` |
| `LineNumber` | `sales/…/note/domain/valueobjects/` | `shared/domain/valueobjects/line/` |
| `Quantity` | `sales/…/note/domain/valueobjects/` | `shared/domain/valueobjects/quantity/` |
| `NoteNumber` | `sales/…/note/domain/valueobjects/` | `shared/domain/valueobjects/fiscal/` |
| `LineDescription` | `sales/…/note/domain/valueobjects/` | `shared/domain/valueobjects/line/` |
| `BillingSeriesColumnTranslator` | `sales/…/mapper/billing/` | `shared/infrastructure/erp/wingest/billing/` |
| Correspondencia categoría de IVA → tramo | `sales/…/mapper/SalesNoteVatTramos` | `shared/infrastructure/erp/wingest/tax/` |

### 4.3 Lo que `purchase` **no** adopta

`LineHierarchy`, `LineRole` y `LineHierarchyMetadata` **no** se comparten: son la jerarquía, y
la jerarquía no existe en compra (§2.4). `purchase` no los instancia, no los persiste y no
los expone; su línea lleva un `LineNumber` y nada más.

`SalesNoteId` y `PurchaseNoteId` **siguen siendo module-local** —cada uno nombra a su
agregado—, pero los dos siguen el **mismo patrón** y se apoyan en las **mismas piezas**
compartidas (`Exercise` + `NoteNumber`). La distinción nominal entre la identidad de venta y
la de compra se conserva a propósito: un VO único para los dos agregados permitiría pasar el
identificador de un albarán de venta donde se espera el de uno de compra.

---

## 5. Lo que queda abierto

### 5.1 Nada bloquea el inicio

Las decisiones de §2, §3 y §4 son ejecutables con la evidencia verificada en este ADR: el DDL
real de `albfaccp` y `albfaclp` (`purchase/src/test/resources/ddl/`), las entidades JPA
actuales y los DDL gemelos de `sales`.

### 5.2 Las condiciones de cobro de la compra: cierre de la paridad

**Las condiciones de cobro de la compra.** `albfaccp` tiene `DIAPAG1`, `DIAPAG2`, `NUMVEN`,
`PRIVEN` y `ENTVEN`; `albfacca` tiene `DIAPAG1`, `DIAPAG2`, `NUMPAG`, `PRIPAG` y `ENTPAG`. La
correspondencia es `NUMVEN`↔`NUMPAG`, `PRIVEN`↔`PRIPAG`, `ENTVEN`↔`ENTPAG`, y la **semántica**
de cada columna de compra queda **pendiente de confirmación del owner sobre el ERP real**
(§5.3).

**Decisión cerrada** (Fase 2B; ya aplicada en el adaptador, no provisional):

1. El **dominio** de compra usa el VO `PaymentMethod` completo de `shared/`, sin recortes.
2. El **adaptador** escribe las tres columnas **desde el VO de dominio**, con el **mismo**
   traductor canónico que usa `sales` (`PaymentConditionsColumnTranslator` de `shared/`):
   `NUMVEN` ← `numberOfPayments`, `PRIVEN` ← `intervalDays` y `ENTVEN` ← el **intervalo de
   entrada**, que sólo se escribe si hay **más de un vencimiento** (`numberOfPayments > 1`).
   `DIAPAG1` y `DIAPAG2` siguen llevando los días fijos de vencimiento.
3. La **rehidratación** es simétrica: `PRIVEN` y `NUMVEN` en **cero** (o nulos) significan
   **"no informado"** y producen la **ausencia** en el dominio —no un error—; un valor legacy
   fuera del rango de la fábrica validada se rehidrata **verbatim** por la vía de bypass de
   ADR-007 §7, porque la lectura nunca lanza.
4. El **contrato de petición** sigue **sin** exponer `numberOfPayments`: no se publica un campo
   cuya semántica de negocio todavía no está confirmada por el owner. El campo **sí** viaja en
   la **respuesta** rehidratada, que es donde el dato vuelve del ERP (ADR-035).

**Qué queda pendiente.** La **semántica** de `NUMVEN` / `PRIVEN` / `ENTVEN` en Wingest —que el
ERP lea esas tres columnas igual que lee `NUMPAG` / `PRIPAG` / `ENTPAG` en `albfacca`— sigue
pendiente de confirmación del owner sobre el ERP real (§5.3). El **mapeo ya está escrito**: si
la semántica difiere, lo que se corrige es el **traductor**, no el dominio.

### 5.3 Verificación pendiente con el owner sobre el ERP real

- La **existencia** de una columna no garantiza que Wingest la lea: `SERFAC` y `TIPIVA` se
  escriben en `albfacca` y en `albfaccp` por igual, pero su uso real en el ERP está fuera del
  repositorio. La fase de implementación debe verificar con el owner, sobre datos reales, que
  `albfaccp` consume `SERFAC`, `TIPIVA`, `TANDTO`, `TIPIVAART` y `SERIE` igual que `albfacca`
  y `albfacli`.
- El **nombre comercial del proveedor**: hay que confirmar si la rehidratación desde el
  módulo `provider` es suficiente o si `USUPROP` de `albfaccp` es la fuente canónica.

---

## 6. Enmiendas a las ADRs anteriores

### 6.1 E1 — ADR-049 §2.1: el canal se queda fuera del contrato, también

> **Enmienda:** ADR-049 §2.1. **No cambia** ADR-049 §2 (el canal no es un atributo del
> dominio del albarán de compra) ni §2.2 (sin consecuencia en el contrato HTTP de entonces).

**Decisión enmendada.** ADR-049 sacó `CAN` del **dominio** y lo dejó en la infraestructura.
Esta ADR amplía el mismo principio al **contrato**: `CAN` no es un atributo de dominio **ni**
un campo del JSON de compra, ni de la petición ni de la respuesta rehidratada. El adaptador
fija `'B'` en un único punto por tabla.

**Por qué.** ADR-049 §2.1 ya enunciaba el principio correcto —"un discriminador fijo de tipo
de documento nunca entra en el dominio"— y su aplicación se había quedado a medio camino:
el canal seguíaotiable en el **contrato** mientras el dominio se ocupaba de expulsarlo. La
paridad con `sales` cierra el círculo: `sales` tampoco expone `CAN` en su contrato.

### 6.2 E2 — ADR-044 §1.5 y §2.2: `purchase` adopta el idioma de excepciones de `sales`

> **Enmienda:** ADR-044 §1.5 y §2.2 (el idioma `Result<Void, PurchaseNoteDeleteError>`).
> **No cambia** ADR-044 §2.5 D5 (doble puerta al 409), §2.6 D6 (la definición única de
> facturado), §2.9 D9, ni el orden de los guards 404 → 409 → borrado.

**Decisión enmendada.** El albarán de compra deja de señalizar con `Result` + error sellado y
pasa a señalizar con la **taxonomía canónica de excepciones** de `shared/domain/exception/`
(ADR-058), exactamente como `sales`: `ConflictException` → 409 `already_invoiced`,
`NotFoundException` → 404, `MissingReferenceException` → 422 con su código propio,
`DomainException` → 422 `validation`, `MalformedPayloadException` → 400,
`TechnicalFailureException` → 503 `technical_error`.

**Por qué.** ADR-044 §2.2 justificó el idioma `Result` en "el módulo `purchase` ya fijó el
idioma `Result` + error sellado en RF-8". Eso fue verdad en su momento, pero dejó a los dos
módulos con dos vocabularios para el **mismo** evento de negocio —"el albarán ya está
facturado"—, con dos formas de expresarlo y dos caminos de traducción al HTTP. ADR-058 ya
construyó la taxonomía canónica; esta ADR la aplica a `purchase` y elimina la duplicación.

**Consecuencia.** Los errores sellados `PurchaseNoteSyncError` y `PurchaseNoteDeleteError`
desaparecen de la capa de aplicación, y con ellos la escalera de traducción a HTTP que
ADR-050 §6建立起 y que ADR-058 §"GlobalExceptionHandler" sustituyó. El contrato HTTP de
error **no cambia**: sigue siendo `ErrorResponse(error, message)` con los mismos códigos.

### 6.3 E3 — ADR-045 §2.5: el conjunto de columnas comparables se amplía

> **Enmienda:** ADR-045 §2.5 (el conjunto de columnas comparables: 6 de cabecera + 8 de
> línea). **No cambia** ADR-045 §2.3 (el puerto dedicado de sólo lectura), §2.6 (el
> emparejamiento por `NUMLIN`), §2.7 (ningún 404), ni el motor de `shared/application/audit/`.

**Decisión enmendada.** La auditoría de compra compara **las mismas columnas** que la
auditoría de venta, derivadas de las columnas que el adaptador mapea. El conjunto **real** de
columnas auditadas es el siguiente (el nombre de la columna física no viaja en el contrato: la
clave semántica es la que ve Datom, ADR-046 §6.1 E1):

- **Cabecera** (55 columnas): `EJEALB`, `CODPRO`, `SERFAC`, `FECALB`, `FECPED`, `FORPAG`,
  `NUMVEN`, `PRIVEN`, `DIAPAG1`, `DIAPAG2`, `CODREP`, `CODTRA`, `TIPPOR`, `IMPPOR`,
  `TRACKING`, `PESO`, `SUPED`, `OBSPED`, `OBSINT`, `regiva`, `TPCIVA1..5`, `CODDIV`,
  `ULTVAL`, `IMPBAS1..5`, `IMPIVA1..5`, `TANIRPF`, `IMPBASIRPF`, `IMPIRPF`, `TOTFAC` y el
  grupo `*DIV` (`TOTDIV`, `GASFINDIV`, `IMPIRPFDIV`, `IBIRPFDIV`, `IMPBAS1..5DIV`,
  `IMPIVA1..5DIV`).
- **Línea** (15 columnas): `NUMLIN`, `CODART`, `DESMOD`, `CANPED`, `CANSER`, `PRE`, `PRECOS`,
  `TANDTO`, `SUBTOT`,   `TIPIVAART`, `FECENT`, `PESO`, `SERIE`, `PREDIV` y `SUBTOTDIV`.

Las columnas que `albfaccp` **no tiene** (la periodicidad de facturación, la fecha de entrega de
la cabecera) o **no persiste** (la exención de IVA por tramo) están **ausentes a propósito**: son
ausencias documentadas del ERP, nunca discrepancias.

**Por qué.** ADR-045 §2.5 limitó el conjunto a "las columnas cuyo origen está en el payload
de Datom" porque ése era, en aquel momento, el conjunto mapeado. La regla era correcta; su
**aplicación** quedó congelada en el momento de la fotografía. Con el mapeo ampliado, la
regla vuelve a aplicarse y el conjunto se amplía con ella.

**Consecuencia.** Un albarán de compra que Datom envía con la serie, el IVA por línea o un
descuento **audita** esas columnas: la paridad con `sales` alcanza también a la auditoría,
que es donde se ve si el ERP devolvió lo que se le pidió.

### 6.4 E4 — ADR-054 §2.3: la escala de la cantidad deja de divergir

> **Enmienda:** ADR-054 §2.3 (la escala de la cantidad: 3 en `sales`, 6 en `purchase`, sin
> unificar) y su regla de rechazo de la cantidad negativa en `purchase`. **No cambia** ADR-054
> §2.1 (`DecimalScales` es el único dueño de la escala), §2.2 (escala de dinero 2, `HALF_UP`,
> negativos rechazados), §2.6 (nunca `new BigDecimal(double)`).

**Decisión enmendada.** La cantidad de `purchase` adopta la **misma** regla que `sales`:
**tres decimales**, valor distinto de cero, y el **signo lo valida el agregado** —una
cantidad negativa sólo es admisible cuando la serie del albarán es `RECTIFYING`. El VO
`Quantity` pasa a `shared/` y ambos módulos consumen **el mismo** VO.

**Por qué.** ADR-054 §2.3 lo justificó como "una decisión del owner (2026-11-09)" y la
mantuvo como divergencia deliberada. Pero la divergencia era un **artefacto** de que `purchase`
tuviera un dominio mínimo: `sales` admite tres decimales porque su agregado sabe cuándo una
línea es un abono, y `purchase` —que no tenía serie ni signo— no tenía ese conocimiento.
Con la serie (ADR-063 §2.2) el conocimiento **existe**, y con él la razón de la divergencia
desaparece.

**Nota sobre la física.** `CANPED` y `CANSER` son `numeric(19,6)`: la columna admite seis
decimales. La escala de tres decimales es una decisión de **dominio**, no una limitación de
la tabla, y por eso puede unificarse sin costo físico.

### 6.5 E5 — ADR-053 §1.3: el patrón de identidad es compartido

> **Enmienda:** ADR-053 §1.3 (donde `purchase` figuraba como el patrón de referencia del VO
> de identidad). **No cambia** ADR-053 §2.1, §2.2 (un único accessor `id()`), §2.3, §2.4 ni
> la invariante de "al menos una línea".

**Decisión enmendada.** El patrón —VO tipado de identidad, un único accessor `id()`,
`equals`/`hashCode` sobre la identidad, invariante de "al menos una línea" en la fábrica
validada y tolerancia en el constructor de rehidratación— pasa a ser **la regla de los dos
agregados**, con `sales` como referencia. `PurchaseNoteId` y `SalesNoteId` siguen siendo VOs
**distintos** y module-local: cada uno nombra a su agregado, y el compilador impide pasar el
identificador de un albarán de venta donde se espera el de uno de compra. Lo que **se
comparte** son las piezas (`Exercise`, `NoteNumber`) y las reglas.

**Por qué.** ADR-053 §1.3 citaba a `purchase` como el módulo que ya tenía el patrón correcto.
La paridad invierte la referencia: el patrón lo fija `sales` —que es el módulo con el
dominio completo— y `purchase` lo adopta.

### 6.6 E6 — ADR-046 §2.6: el canal fijo `'B'` se confirma

> **Enmienda:** ADR-046 §2.6 (el rango del lote con el canal fijo `'B'`). **No cambia** el
> resto de ADR-046.

**Decisión enmendada.** La lectura por rango de la auditoría por lotes sigue fijando el canal
`'B'`, por la misma razón que la escritura: el canal es un asunto del adaptador.

**Por qué.** ADR-046 §2.6 ya lo fijaba como decisión de la lectura. Esta ADR la eleva a
**regla del adaptador** —el canal se fija una vez y se aplica a todas las operaciones— y
justifica por qué: es el comportamiento que `sales` ya tiene en su auditoría por lotes.

### 6.7 E7 — Cierre de la Fase 2B: fechas, condiciones de cobro y límites físicos declarados

> **Enmienda:** §3.1 (la tabla de cabecera: las filas de fechas y de número de vencimientos),
> §3.2 (la tabla de línea: garantía y lotes), §3.3 (la divergencia del contrato de pago) y §5.2
> (la decisión provisional sobre las condiciones de cobro). **No cambia** §2.1 (la identidad),
> §2.2 (la serie), §2.3 (el canal), §2.4 (las líneas planas), §2.5 (los impuestos y los
> descuentos), §2.6 (el contrato HTTP), §4 (los VOs compartidos), ni las enmiendas E1 a E6.
> **No enmienda ninguna otra ADR**: esta enmienda **registra** el estado ya implementado.

**Decisión enmendada.** Tres puntos, que la Fase 2B dejó cerrados:

1. **`FECPED` lleva la fecha de pedido, no la de entrega.** `albfaccp` **no tiene columna** para
   la fecha de entrega de la cabecera. `FECPED` escribe la **fecha de pedido** (`orderDate`) y
   `FECALB` la **fecha de emisión**, con **respaldo cruzado**: una nota sin fecha de emisión
   propia usa la de pedido, y una nota sin fecha de pedido propia usa la de emisión. En la
   rehidratación la fecha de entrega se devuelve **ausente**.
2. **Las condiciones de cobro se escriben desde el VO de dominio `PaymentMethod`.** `NUMVEN` ←
   `numberOfPayments`, `PRIVEN` ← `intervalDays` y `ENTVEN` ← el intervalo de entrada (sólo si
   hay más de un vencimiento), con la correspondencia `NUMVEN`↔`NUMPAG`, `PRIVEN`↔`PRIPAG`,
   `ENTVEN`↔`ENTPAG` frente a las columnas gemelas de `albfacca`, y a través del **mismo**
   traductor canónico de `shared/` (`PaymentConditionsColumnTranslator`, ADR-028). En la
   rehidratación, `PRIVEN` y `NUMVEN` en **cero** significan **"no informado"** —ausencia, no
   error—. El contrato de **petición** sigue **sin** exponer `numberOfPayments`; el campo
   rehidratado viaja en la **respuesta**.
3. **Los límites físicos de `albfaccp` / `albfaclp` quedan declarados.** `albfaccp` no tiene
   columna para la **periodicidad de facturación** (`TIPFAC` no existe) ni para la **fecha de
   entrega** de la cabecera; `albfaclp` no tiene columna para la **garantía** de línea y sus
   columnas de lote (`DESLOT` / `CODLOT`) no se mapean. Los cuatro conceptos siguen modelados
   en el dominio y viajan por el contrato
   HTTP —la periodicidad además se audita—, pero la rehidratación devuelve la fecha de entrega
   ausente, la garantía ausente y la lista de lotes vacía.

**Por qué.** La Fase 2B encontró tres cosas que la fotografía de §3 y §5.2 no recogía. La
primera es una **corrección de la tabla**: `FECPED` es la columna de la fecha de **pedido**, y
escribir en ella la de entrega habría gravado un dato equivocado en el ERP. La segunda es el
**cierre de una decisión que esta ADR dejó provisional**: la decisión provisional de §5.2
—escribir `NUMVEN`/`PRIVEN`/`ENTVEN` en cero— dejó de ser la mejor opción cuando se vio que
`albfaccp` **sí** tiene las tres columnas y que `sales` ya escribe las suyas con el **mismo**
traductor: mantenerlas en cero era una pérdida *round-trip* silenciosa, exactamente lo que
ADR-009 prohíbe. La tercera es la aplicación del principio de §1.5 al revés: la **ausencia de
columna** no se resuelve recortando el dominio, sino **declarando** qué se pierde y por qué.

**Consecuencia.** El dominio de compra y su contrato HTTP **no cambian**: la serie, el modelo
fiscal, la retención, los descuentos, la moneda, la garantía y los lotes siguen donde estaban.
Lo que cambia es la **declaración**: §3.1 y §3.2 dicen la verdad sobre qué columna lleva qué, y
§5.2 deja de ser una decisión provisional a la espera del owner. La **semántica** de `NUMVEN` /
`PRIVEN` / `ENTVEN` en el ERP real sigue pendiente de confirmación del owner (§5.3): el
**mapeo** ya está escrito, y si la semántica resultara distinta, lo que se corregiría es el
**traductor**, nunca el dominio.

---

## 7. Consecuencias

### 7.1 Positivas

1. **Datom puede enviar un albarán de compra completo**: con IVA por línea, desglose en
   cabecera, retención, descuento, números de serie, moneda y tipo de cambio. Hoy no puede.
2. **Dos módulos, un ERP, un modelo**: la tabla de tramos de IVA, el traductor de la serie, el
   `Quantity`, el `NoteNumber` y el `LineNumber` dejan de estar duplicados.
3. **La auditoría de compra alcanza la de venta**: se auditan las columnas que Datom envía.
4. **Un solo idioma de errores**: el "albarán ya facturado" se dice igual en los dos módulos.
5. **El dominio deja de dictates de la tabla**: ningún campo desaparece por falta de columna;
   cada pérdida es una declaración explícita (§3.1, §3.2, §3.3, §5.2 y §6.7 E7).

### 7.2 Costes

1. **Cambio de contrato publicado**: el JSON de la sincronización de compra cambia (nuevos
   campos, `series`, respuesta rehidratada). **Necesita migración del cliente Datom.**
2. **Extracción a `shared/`**: `sales/` toca varios Value Objects y un traductor. Es trabajo
   mecánico, pero es trabajo.
3. **Superficie de cambio amplia**: dominio, aplicación, HTTP, entidades, mappers, gateway,
   repositorios y tests de los dos módulos.

### 7.3 Riesgo residual

El riesgo mayor no es técnico: es **que las columnas de `albfaccp` que hoy se escriben a
constante no se lean igual que las de `albfacca` en el ERP real**. La tabla es gemela, pero
la **verificación** de que el ERP consume `SERFAC`, `TIPIVA`, `TANDTO`, `TIPIVAART` y `SERIE`
en la tabla de compras es una comprobación con datos reales (§5.3). Si alguna de ellas
resultara inerte, la paridad del **modelo** se mantiene y la paridad de la **persistencia**
se documenta como pérdida conocida —nunca al revés: no se recorta el dominio por el
resultado de una comprobación puntual.

---

## 8. Trazabilidad

| Decisión | Tarea |
|---|---|
| §2.1 Identidad | `odd/tasks/purchase-sales-parity.md` — TASK-01 |
| §2.2 Serie de facturación | `odd/tasks/purchase-sales-parity.md` — TASK-03, TASK-08 |
| §2.3 Canal `'B'` | `odd/tasks/purchase-sales-parity.md` — TASK-01 |
| §2.4 Líneas planas | `odd/tasks/purchase-sales-parity.md` — TASK-02 |
| §2.5 Impuestos y descuentos | `odd/tasks/purchase-sales-parity.md` — TASK-04, TASK-05 |
| §2.6 Contrato HTTP | `odd/tasks/purchase-sales-parity.md` — TASK-06, TASK-07 |
| §4 VOs compartidos | `odd/tasks/purchase-sales-parity.md` — TASK-02, TASK-09 |
| §6 Enmiendas | `odd/tasks/purchase-sales-parity.md` — TASK-10 |
| §3.1 / §3.2 Mapeo de columnas y límites físicos declarados | `odd/tasks/purchase-sales-parity.md` — TASK-08 |
| §5.2 Condiciones de cobro (`NUMVEN` / `PRIVEN` / `ENTVEN`) | `odd/tasks/purchase-sales-parity.md` — TASK-08 |
| §6.3 E3 Conjunto de columnas auditadas | `odd/tasks/purchase-sales-parity.md` — TASK-10 |
| §6.7 E7 Cierre de la Fase 2B | `odd/tasks/purchase-sales-parity.md` — TASK-08, TASK-10 |
