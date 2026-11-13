# ADR-009: Field-level Truncation Policy for External ERP Synchronization

## Metadata

| Campo | Valor |
|---|---|
| **Estado** | Aceptado |
| **Fecha** | 2026-10-01 |
| **Alcance** | Todos los módulos de negocio (`customer/`, `provider/`, `catalog/`, `sales/`, `purchasing/`) — cada adapter al ERP Externo aplica esta política |
| **Implementación de referencia** | `customer/` — `WingestCustomerGateway.save()` con `CustomerEntityMapper.CIF_MAX = 20` y `resolveCif(...)` |
| **Segunda implementación** | `purchase/` — `PurchaseNoteEntityMapper.FORPAG_MAX = 2` y `requireForpagCapacity(...)` (§2.9) |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.2 (bridge stateless), [ADR-004](./ADR-004-coexistencia-multiples-adaptadores-erp-externo.md) (multi-ERP), [ADR-006](./ADR-006-open-country-code-in-customer-sync.md) (VatNumber como carrier puro) |

---

## 1. Contexto

El bridge sincroniza entidades de Datom (fuente de verdad) hacia el ERP Externo (Wingest hoy, SQLpyme u otros mañana). Cada columna del ERP Externo tiene un cap DDL (`varchar(N)`, `numeric(p,s)`, etc.) que es **del ERP**, no del bridge.

Datom **no impone los mismos caps**: un cliente puede tener un `legalName` de 200 caracteres, un `tradeName` de 80, un `email` de 150. Cuando el mapper proyecta el dominio a la entidad JPA, aparece un desajuste de tamaño.

El problema no es solo de ancho: hay dos **categorías** de campos que se comportan distinto ante un overflow:

1. **Campos que deben round-trip exacto**. Si Wingest los trunca, el documento legal que produce Wingest (factura verifactu, recibo bancario con IBAN, NIF impreso en albarán) lleva un valor **incorrecto**, no "casi correcto". Esto es un **bug fiscal**.
2. **Campos derivados / proyectados**. Wingest los usa solo para mostrar en pantalla o filtrar; Datom es quien los gestiona, los valida y los muestra al usuario. Si Wingest trunca el nombre comercial a 50 caracteres, **a nadie le importa** porque el operador trabaja con Datom. Truncar aquí es una decisión de presentación, no de corrección.

Hoy el bridge tiene esta política ya implementada parcialmente en `customer/`:

- `nom` (120), `nomcom` (50), `email` (100), `percon` (50), `cal2` (100), `pob` (50), `estado` (25), `pais` (25): todos se truncan vía `CustomerEntityMapper.truncate(value, MAX)`.
- `cif` (20): el mapper tiene `// CIF MUST NOT truncate; an overflow there is a hard validation failure`. Pero la comprobación real se ha implementado en este cambio (`WingestCustomerGateway.save()` step 0a) — antes el mapper silenciosamente aceptaba el overflow y el flush JPA reventaba con un error genérico.

Pero la **política** (qué se trunca, qué se rechaza, por qué) no estaba escrita en ningún sitio. La intención del comentario del mapper era local al CIF. El resto del equipo (futuros implementadores de `provider/`, `catalog/`, `sales/`, `purchasing/`) no tenía una guía para clasificar nuevos campos.

Además, el cap es **específico del ERP actual**: mañana Wingest puede pasar de `varchar(20)` a `varchar(30)`, o SQLpyme puede tener un cap distinto. La clasificación round-trip vs. derived sobrevive al cambio de ERP; el número concreto del cap no.

## 2. Decisión

Adoptamos una clasificación binaria de campos sincronizados, basada en la pregunta: **¿Wingest usa este campo para producir un documento legal que lo lleva impreso o lo transmite a un sistema externo (verifactu, banco, hacienda)?** Si sí → round-trip. Si no → derived.

### 2.1 Las dos clases

| Clase | Comportamiento ante overflow del cap del ERP | Ejemplos |
|---|---|---|
| **Round-trip** | **NO truncar**. El adapter surfaca un error de validación (HTTP 422) con mensaje didáctico. El sync falla limpiamente, **sin escribir nada**. | CIF / NIF / NIE / NIF-IVA intracomunitario, IBAN, BIC, números de cuenta bancaria, códigos de identificación fiscal usados en verifactu. |
| **Derived** | **Truncar al cap del ERP** sin error. El operador de Datom ve su valor completo; el ERP Externo muestra el truncado y a nadie le importa. | `legalName`, `tradeName`, `email`, `city`, `address lines`, `notes`, `agent name`, descripciones varias. |

### 2.2 Cómo se encode cada clase en código

Para cada campo que el mapper proyecta del dominio a la entidad JPA:

1. **Cap DDL** vive en el mapper del módulo (`<Module>EntityMapper`). Constantes `NOM_MAX`, `NOMCOM_MAX`, `EMAIL_MAX`, etc. para derived; `CIF_MAX`, `IBAN_MAX`, etc. para round-trip. Cada constante espeja la `@Column(length=N)` del `<Module>Entity*`.
2. **Para campos derived**: el mapper llama a `truncate(value, MAX)`. Si mañana el cap cambia, solo se toca la constante + el `@Column`.
3. **Para campos round-trip**: el mapper **NO trunca**. Expone `resolveXxx(domain)` o `xxxLength(domain)` como `public static` para que el adapter consulte. El adapter (`<Vendor><Module>Gateway.save()`) es el único sitio donde se enforce el cap como validación:
   ```java
   if (xxx.length() > <Module>EntityMapper.XXX_MAX) {
       return new Result.Error<>(new <Módulo>SyncError.ValidationError(
           "El xxx excede los N caracteres del ERP Externo (tiene M). No se puede truncar."));
   }
   ```
   El check va **antes** de lookups cross-module y **antes** del persist, para fallar rápido sin trabajo inútil.

### 2.3 Dónde NO se encode

- **Dominio**: `VatNumber`, `IBAN`, `BIC` futuros — todos carrier puros, sin length check (ADR-006 lo establece para `VatNumber`; el mismo principio aplica a cualquier futuro VO de identificador fiscal).
  - **Incumplimiento corregido (TASK-05)**: `purchase/` declaraba `PaymentMethodCode.MAX_LENGTH = 2` en el dominio, que es el ancho físico de `albfaccp.FORPAG char(2)`. Corregido en §2.9: el cap vive en el mapper y el VO del dominio no conoce ningún ancho del ERP. El mismo trabajo eliminó el VO de dominio `Channel`, que modelaba la columna `CAN char(2)` con su propio cap (ver [ADR-049](./ADR-049-exclusion-del-canal-fisico-del-dominio-del-albaran-de-compra.md)).
- **DTO** (`application/dto/*Dto.java`): sin `@Size(max=...)` en round-trip fields. El cap es del ERP Externo, no de Datom; el DTO es contrato con Datom, no con Wingest. Poner `@Size` allí rechazaría VATs válidos que sí caben en Wingest tras la composición (caso PT + 18 chars = "PT" + 18 = 20).
- **Use case** (`application/usecase/*UseCase.java`): sin checks de longitud. El use case queda libre de ERP-specific concerns (mismo principio que `paymentDays.size() <= 2`, que vive en el adapter).

### 2.4 Mensaje de error estándar

Para todos los round-trip fields, el mensaje sigue la forma:

> *"El {campo} del {entidad} excede los {MAX} caracteres del ERP Externo (tiene {actual}). No se puede truncar el identificador fiscal."*

Variaciones:
- `{campo}` → `cif`, `iban`, `bic`, etc.
- `{entidad}` → `cliente`, `proveedor`, `empresa`, etc.

El mensaje **nunca eco** del valor crudo (PII / RGPD / verifactu). Solo el conteo.

### 2.5 Aplicación actual (`customer/`)

Estado tras este cambio:

| Campo | Clase | Cap | Cómo se enforce |
|---|---|---|---|
| `cif` | Round-trip | 20 (varchar) | `WingestCustomerGateway.save()` step 0a |
| `nom` | Derived | 120 | `CustomerEntityMapper.truncate(...)` |
| `nomcom` | Derived | 50 | `CustomerEntityMapper.truncate(...)` |
| `email` | Derived | 100 | `CustomerEntityMapper.truncate(...)` |
| `percon` | Derived | 50 | `CustomerEntityMapper.truncate(...)` |
| `cal2` | Derived | 100 | `CustomerEntityMapper.truncate(...)` |
| `pob` | Derived | 50 | `CustomerEntityMapper.truncate(...)` |
| `estado` | Derived | 25 | `CustomerEntityMapper.truncate(...)` |
| `pais` | Derived | 25 | `CustomerEntityMapper.truncate(...)` |
| `libre1` | Derived | 50 | `CustomerEntityMapper.truncate(...)` — duplicado de `nomcom` (compat legacy con informes Wingest que leen `LIBRE1`); fuente: `identification.tradeName()` |
| `obs` | Derived | 1 048 576 (varchar(MAX)) | `CustomerEntityMapper.truncate(...)` |
| `obsint` | Derived | 1 048 576 (varchar(MAX)) | `CustomerEntityMapper.truncate(...)` — JSON snapshot del dominio; ver `buildObsintJson` |

### 2.6 Aplicación futura — `provider/` (RF-5)

Cuando aterrice el adapter de proveedor (`WingestProviderGateway`), replicará el patrón:

| Campo | Clase esperada | Cap esperado (Wingest `proveedores`) |
|---|---|---|
| `cif` | Round-trip | 20 (varchar) — **misma restricción Wingest que el de clientes** |
| `nom` (nombre fiscal del proveedor) | Derived | 120 |
| `nomcom` (nombre comercial) | Derived | 50 |
| Resto de strings del proveedor | Derived | según DDL |

El `cif` del proveedor es tan round-trip como el del cliente: las facturas que compra Datom llevan el NIF del proveedor impreso y van por verifactu. El check de longitud es obligatorio.

### 2.7 Aplicación futura — `catalog/`, `sales/`, `purchasing/`

- `catalog/`: productos no llevan CIF propio (los productos no son sujetos fiscales). No aplica round-trip.
- `sales/`, `purchasing/`: referencian cliente/proveedor. El CIF es transitivo del cliente/proveedor. Heredan la clasificación round-trip por composición.

Cada módulo que aterrice confirma su propia tabla y, si añade un campo round-trip nuevo (futuros casos: número de serie de producto en verifactu, código de lote sanitario, etc.), **lo declara explícitamente** en su mapper y en su adapter siguiendo este patrón.

### 2.8 Futuros round-trip fields en `customer/`

CIF no es el único round-trip field del cliente. Los siguientes casos
están identificados como futuros y replican exactamente la misma forma
fijada en §2.2:

| Campo futuro | Clase | Cap esperado (Wingest `clientes`) | Fuente del cap |
|---|---|---|---|
| IBAN (cuenta bancaria del cliente) | Round-trip | 34 (varchar) — ISO 13616 | DDL `clientes.IBAN` cuando se añada la columna |
| BIC / SWIFT | Round-trip | 11 (varchar) — ISO 9362 | DDL `clientes.BIC` cuando se añada la columna |

Cada uno exigirá, en el adapter que lo introduzca:

1. Constante `XXX_MAX` en `CustomerEntityMapper` que espeje el
   `@Column(length=N)` de la nueva columna (regla §2.2.1).
2. `resolveXxx(customer)` o `xxxLength(customer)` como `public static`
   en el mapper, para que el adapter consulte sin acoplarse al detalle
   de la columna (regla §2.2.3).
3. Branch de validación en `WingestCustomerGateway.save()` con el
   mensaje estándar de §2.4, ubicado **antes** del lookup pipeline y
   **antes** del persist — siguiendo §3.4.

La regla "domain unbounded / mapper constant / adapter check" (§2.3) se
replica tal cual. El dominio no carga con un `IBAN_MAX` ni un `BIC_MAX`.

> **Por qué no se enumera aquí la lista completa ni se decide hoy**:
> `docs/requirements/SPEC.md` RF-4 no contempla IBAN ni BIC en el
> cliente todavía. Cuando aterricen, este ADR se actualiza con la
> entrada concreta y la columna DDL de referencia. La **forma** se
> fija aquí para que el implementador no re-debate el principio.

### 2.9 Aplicación actual — `purchase/` (RF-8): el código de forma de pago

`purchase` sincroniza el albarán de compra hacia `albfaccp`. El único campo del albarán con cap
físico es el código de forma de pago:

| Campo | Clase | Cap | Cómo se enforce |
|---|---|---|---|
| `paymentMethodCode` (`albfaccp.FORPAG`) | **Round-trip** | 2 (`char(2)`) | `PurchaseNoteEntityMapper.requireForpagCapacity(...)`, invocada por `WingestPurchaseNoteGateway.save(...)` como primera operación |

Decisiones:

1. **`FORPAG` es round-trip.** La forma de pago viaja impresa en la factura que produce Wingest:
   un código truncado cambiaría la forma de pago de un documento legal. El exceso se **rechaza
   con 422**, nunca se trunca (§2.1).
2. **El cap vive en el mapper** (§2.2.1): `PurchaseNoteEntityMapper.FORPAG_MAX = 2` espeja el
   `@Column(name = "FORPAG", nullable = false, length = 2)` de `PurchaseNoteEntityCommercialConditions`.
3. **La guarda la invoca el adaptador, no la proyección** (§2.2.3 y §3.3): el mapper es un proyector
   puro y `requireForpagCapacity(...)` es una operación explícita que `WingestPurchaseNoteGateway.save(...)`
   ejecuta **antes** del lookup, antes de consumir contadores y antes de escribir (§3.4).
4. **La guarda no vive dentro de `toEntity`/`updateEntity`**: el lado *esperado* del audit se
   construye con los writers reales (`WingestPurchaseNoteAuditGateway.expectedSnapshot`, ADR-045),
   así que una proyección que lanzara rompería el audit en lugar de reportar la discrepancia.
5. **El dominio es un carrier puro** (§2.3): `purchase.domain.model.vo.PaymentMethodCode` conserva
   la validación de no nulo / no blanco / trim y no declara ningún ancho. El cap de §2.9 y la
   excepción que lo acompaña viven en la capa de infraestructura.
6. **El error es mappable a 422**: `PaymentMethodCodeTooLongException extends DomainException`, y el
   controlador del sync mapea `DomainException` → 422 `validation`. El mensaje sigue la forma de
   §2.4 (campo, cap, longitud actual, "no se puede truncar") y **no hace eco del valor crudo**.

## 3. Justificación

### 3.1 Por qué clasificar, no tratar todos los campos igual

Truncar todo silenciosamente es catastrófico para campos fiscales: una factura con el CIF mal truncado es una factura con NIF incorrecto. Verifactu rechaza la factura; hacienda sanciona; el operador pierde el tiempo detectando el problema.

Rechazar todo (sin truncar nunca) es también catastrófico para campos de presentación: un nombre comercial de 80 caracteres que el ERP Externo capa a 50 sería un 422 permanente para clientes perfectamente válidos en Datom. El operador de Datom no puede arreglar eso desde su UI; el bridge se convierte en un muro en vez de un pipe.

La clasificación distingue "el campo es el contrato legal" de "el campo es display". El primero no se puede romper; el segundo se puede recortar sin consecuencias.

### 3.2 Por qué el cap vive en el mapper, no en el adapter ni en el dominio

- **No en el dominio**: el dominio no sabe qué ERPs existen. Un VO no carga con un `MAX_LENGTH` que es específico del ERP actual.
- **No en el adapter**: el adapter cambia cuando cambia el ERP. Si el cap vive en el adapter del Wingest, el adapter del SQLpyme tendría que redefinirlo (o no, si acepta cualquier tamaño). La realidad es que el cap lo define el **DDL de la tabla destino** — y la tabla destino está modelada por la `<Module>Entity` (que es Wingest-specific). El mapper es el que lee la `<Module>Entity` y produce sus columnas. El mapper es el sitio canónico.
- **En el mapper**: el mapper ya tiene la constante porque ya espeja el `@Column(length=N)`. Añadir `CIF_MAX = 20` no es nueva información; es la misma constante con visibilidad ampliada.

### 3.3 Por qué el check vive en el adapter, no en el mapper

El mapper es un **proyector puro**: traduce dominio → columnas JPA. Si el mapper lanza excepciones de validación, deja de ser puro (mezcla proyección con lógica de negocio). Además, otros consumidores futuros del mapper (un eventual export CSV, un debug endpoint) no quieren que el mapper rechace inputs — solo el flujo de sync al ERP Externo quiere esa garantía.

El adapter es el que tiene la responsabilidad de "el sync al ERP Externo succeeded". Su contrato ya devuelve `Result<Ok, <Módulo>SyncError>`. Añadir un branch `ValidationError("cif too long")` es la forma idiomática.

### 3.4 Por qué el check va antes de los lookups cross-module

Lookups como `LocatePostalCodeUseCase` y `LocatePaymentMethodUseCase` cuestan una consulta a la base de datos Wingest. Si el cif ya sabemos que va a fallar, ejecutar esas lookups es trabajo inútil y ruido en logs. El orden es: **validación de round-trip fields → ERP-specific caps → lookups → map → persist**. Cada paso descarta lo inválido lo antes posible.

## 4. Consecuencias

### 4.1 Positivas

- **El CIF no se rompe nunca.** Cualquier overflow del cif → 422 limpio, mensaje didáctico, 0 inserts, sin truncación silenciosa, sin facturas con NIF incorrecto.
- **El resto de campos se adapta.** Los nombres largos de Datom caben en Wingest vía truncate. El operador no ve errores por cosas que Datom permite.
- **El patrón es replicable.** Cualquier módulo futuro (`provider/`, `catalog/`, `sales/`, `purchasing/`) puede clasificar sus campos siguiendo §2.1 sin tener que re-debatir el principio.
- **El cambio de ERP es localizado.** Cuando llegue SQLpyme (u otro), su adapter aplica su propio cap sobre los round-trip fields. La clasificación round-trip/derived sobrevive al cambio.
- **Trazabilidad histórica.** Cualquier revisión de por qué un campo se trunca vs. rechaza tiene respuesta en este ADR.

### 4.2 Negativas (aceptadas)

1. **Cada módulo declara su propia tabla de clasificación.** No hay una lista global única de round-trip fields. La duplicación entre módulos es deliberada: el cap es por ERP+tabla, no compartido. Si en el futuro se quiere centralizar (p.ej. cuando haya varios ERPs en producción), se refactoriza.
2. **El mensaje de error no dice qué hacer.** El operador recibe "excede los 20 caracteres". Para un CIF de cliente es obvio; para un IBAN de proveedor (futuro) podría no serlo. Se documenta en el SPEC y en cada DTO Swagger con `@Schema(description=...)` qué longitud máxima soporta el ERP Externo actual.
3. **Tests con H2 no enforce varchar length.** En `MODE=MSSQLServer` H2 no rechaza strings más largos que el `@Column(length=N)`. Los tests del round-trip check deben assertar el `countCustomerRows == 0` y el branch `ValidationError`, no confiar en que el DDL rechace el insert. (Ya implementado en `WingestCustomerGatewayIT.CifLength`.)

## 5. Alternativas consideradas

### 5.1 Alternativa A — Truncar siempre, sin clasificar

Rechazada. Convierte el bridge en un generador silencioso de facturas con CIF incorrecto. Riesgo fiscal + RGPD + verifactu. Inacceptable.

### 5.2 Alternativa B — Rechazar siempre (ningún truncate)

Rechazada. Convierte el bridge en un muro para clientes perfectamente válidos en Datom que tienen un nombre largo. El operador no puede arreglar nombres largos desde su UI de Datom (Datom los admite). El bridge deja de ser un pipe.

### 5.3 Alternativa C — Clasificar pero poner el check en el mapper

Rechazada. El mapper deja de ser un proyector puro. Cualquier consumidor futuro del mapper (CSV export, debug) hereda la lógica de validación sin necesitarla.

### 5.4 Alternativa D — Clasificar pero poner el check en el dominio

Rechazada. El dominio no debe saber qué ERPs existen. Cargar el dominio con un `VatNumber.MAX_LENGTH = 20` ata el dominio a Wingest — exactamente lo que ADR-006 deshizo al hacer `VatNumber` un carrier puro.

### 5.5 Alternativa E — Clasificar pero poner el check en el DTO (`@Size(max=...)`)

Rechazada. El DTO es contrato con Datom, no con Wingest. El cap sobre el cif **compuesto** (post-prefijo país) no se puede expresar en el DTO: Datom envía el `vatNumber` crudo (sin prefijo), y el bridge compone `countryCode + vatNumber`. Poner `@Size(max=18)` en `vatNumber` bloquearía un VAT portugués de 19 chars que sí cabe en Wingest como "PT" + 19 = 20. Falsa protección.

### 5.6 Alternativa F — Clasificar por origen del dato (Datom vs. ERP Externo)

Considerada pero rechazada. La pregunta correcta no es "¿quién origina el dato?" (siempre es Datom — el bridge es stateless, ADR-001 §2.2), sino "¿quién depende del valor exacto?". Un CIF origina en Datom pero su consumidor final es verifactu vía Wingest → round-trip. Un `tradeName` origina en Datom y su consumidor final es la pantalla del operador de Wingest → derived. La pregunta de §2 es la correcta.

## 6. Cross-references

- **ADR-001 §2.2** — bridge stateless, fuente de verdad en Datom. Justifica que el dominio no imponga caps.
- **ADR-004** — coexistencia multi-ERP. Cuando llegue SQLpyme, este ADR se aplica con el cap del SQLpyme en su adapter.
- **ADR-006 §1.4 + §3.2** — `VatNumber` reducido a carrier puro (sin regex, sin length check en dominio). Este ADR completa la pieza: el cap vive en el mapper + el check vive en el adapter.
- **`AGENTS.md §2.1`** — capas Clean Architecture; este ADR encaja el round-trip check en `infrastructure/external/<vendor>/` sin contaminar `domain/` ni `application/`.
- **`AGENTS.md §6.2`** — `WingestCustomerGateway` no es el único adapter; `provider/` (RF-5) y los futuros adapters replican este patrón.
- **ADR-007 §3.8** (write path) — el reload tras el UPSERT usa el bypass mapper sobre la entity recargada, lo que cubre los sentinel values (`empty strings`, `1900-01-01`, `0`) que las factories validadas rechazarían sobre una fila recién insertada.
- **`docs/requirements/SPEC.md` RF-4** — sincronización de clientes; el round-trip de CIF es un requisito implícito (verifactu).

---

*Fin de ADR-009.*
