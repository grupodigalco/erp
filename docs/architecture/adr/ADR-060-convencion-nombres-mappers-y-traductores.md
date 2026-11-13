# ADR-060: Vocabulario canónico de nombres en mappers y traductores

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-10 |
| **Alcance** | Los ~106 mappers, traductores y resolvedores de `customer/`, `provider/`, `catalog/`, `sales/`, `purchase/` y `shared/`, y sus tests. **No toca** el comportamiento de ninguna conversión, ni las columnas físicas de Wingest, ni el contrato HTTP. |
| **Modifica** | No modifica ADR-001 a ADR-059. Enriquece ADR-008 (que fija la convención de nombres de *puertos y adaptadores*, no la de los mappers), ADR-010 (sub-paquetes de mapper por fase) y ADR-021 (utilidades Wingest transversales). |
| **Decisiones relacionadas** | [ADR-008](./ADR-008-erp-gateway-naming-convention.md) (naming de gateways), [ADR-010](./ADR-010-mapper-phase-sub-packages.md) (sub-paquetes de mapper), [ADR-021](./ADR-021-shared-wingest-mapping-utilities.md) (traductores canónicos en `shared/`), [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md) (una proyección no es un tipo de dominio), [ADR-027](./ADR-027-resolucion-agente-comercial-codrep.md), [ADR-028](./ADR-028-unificacion-mapeo-formas-pago-wingest.md), [ADR-042](./ADR-042-decouple-wire-contracts-from-wingest-physical-codes.md), [ADR-043](./ADR-043-vat-regime-value-object-y-traductor-canonico.md), [ADR-045](./ADR-045-auditoria-consistencia-albaran-compra-wingest.md) |
| **Tracking** | [`odd/tasks/batch-07-final-cleanup-and-residual-debt.md`](../../../odd/tasks/batch-07-final-cleanup-and-residual-debt.md) — TASK-31 |

---

## 1. Contexto

### 1.1 El 80 % del repositorio ya estaba en convención

De los ~106 mappers del bridge, 87 usaban ya `toDomain` / `toEntity` / `toDto`. La convención no
era una regla escrita: era un **hábito** que se había instalado por imitación, sin un documento que
la fijara. Lo que faltaba no era la práctica, sino la **regla**.

### 1.2 La cola residual

Quedaba una cola de nombres que no encajaban en ninguna convención:

| Nombre | Módulos | Qué hacía en realidad |
|---|---|---|
| `resolveCif`, `resolveTipcli`, `resolveCoddiv`, `resolveTipivacli`, `resolveGroupCode`, `resolveVatRegime`, `resolveWithholdings` | `customer`, `provider` | conversión dominio ↔ columna |
| `resolveRegistrationDate`, `resolveNotes` | `customer`, `provider` | columna → dominio |
| `resolve`, `resolveActivity` | `customer` | conversión dominio ↔ columna |
| `resolveCountry`, `resolveCountryCode` | `customer`, `provider` | columna → dominio |
| `lineNumber` | `sales`, `purchase` | dominio → columna (`NUMLIN`) |
| `getTpciva` | `sales` | lectura de un valor de una entidad |

Un lector que busca un "`toDomain`" y encuentra un `resolveNotes` tiene que abrir el cuerpo del
método para saber en qué dirección convierte. Eso es el defecto: **el nombre no dice la
dirección**.

### 1.3 Nombres que NO son desviación

Tres familias de nombres parecen fuera de convención, pero designan operaciones distintas y no
deben colapsarse:

- **`updateEntity`** (10 clases) — la reescritura de una entidad **existente** que conserva su
  clave natural, su estado de facturación y sus identificadores técnicos. No es un `toEntity`: es
  otra operación, con otras invariantes, y está citada en ADR-009, ADR-032 y ADR-040.
- **`toProjection`** (3 clases) — la salida a un contrato de **datos de referencia**, que por
  ADR-023 no es un tipo de dominio. `toDomain` mentiria: una proyección no es el dominio.
- **`toSnapshot`** (2 clases) — la salida a la **instantánea comparable** de la auditoría
  (ADR-045), que tampoco es un tipo de dominio.

### 1.4 Los traductores canónicos de `shared/` tienen un vocabulario propio

`PaymentConditionsColumnTranslator` expone `numberOfPaymentsColumn`, `intervalDaysColumn`,
`entryIntervalColumn`, `firstPaymentDayColumn`; `VatRegimeColumnTranslator` expone
`toVatTypeColumn` y `toRegivaColumn`. Son **más rico** que `toColumn` a propósito: cada método
traduce una columna concreta de Wingest, no "una columna".

---

## 2. Decisión

### 2.1 D1 — Vocabulario canónico

Todo mapper, traductor o resolvedor del bridge sigue uno de estos verbos, y **el verbo dice la
dirección**:

| Dirección | Verbo canónico |
|---|---|
| entidad → dominio | `toDomain` |
| dominio / aplicación → entidad | `toEntity` |
| reescritura de una entidad existente | `updateEntity` |
| DTO → dominio | `toDomain` |
| dominio → DTO | `toDto` |
| payload → comando | `toCommand` |
| entidad → proyección de datos de referencia | `toProjection` |
| entidad → instantánea de auditoría | `toSnapshot` |
| dominio → columna física | `toColumn` |
| columna física → dominio | `toDomain` |

### 2.2 D2 — `resolve*` no es un verbo de conversión

`resolve*` significa "averiguar el valor", no "convertir el valor". Se retira del vocabulario de
los mappers: cada `resolve*` se renombra a `toColumn` o a `toDomain` según la dirección real de
la conversión que hace.

Cuando dos métodos de la misma clase no pueden compartir nombre (Java no sobrecarga por tipo de
retorno, y varios mappers ya tienen un `toDomain(...)` para otra dirección), se usa el sufijo
calificado: `toDomainRegistrationDate`, `toDomainNotes`, `toDomainCountry`, `toColumnNumber`.

### 2.3 D3 — `get*` no es un verbo de mapper

`getTpciva` leía el porcentaje de IVA de una entidad. Se renombra `toDomainTaxPercentage`: el
verbo dice la dirección y el nombre dice **qué** se traduce.

### 2.4 D4 — Los traductores canónicos de `shared/` son intocables

Los traductores de ADR-021, ADR-027, ADR-028, ADR-042 y ADR-043 —`PaymentConditionsColumnTranslator`,
`VatRegimeColumnTranslator`, `ProductVatTypeColumnTranslator`, `AgentColumnTranslator`,
`WingestAgentCode`, `BillingTypeColumnTranslator`, `CifColumnTranslator`, `WingestDateTranslator`,
`ContactColumnTranslator`, las familias `*ColumnCodes` y `BillingSeriesColumnTranslator`— **no se
renombran**. Su vocabulario nombra la **columna concreta** que traduce, que es información que el
verbo genérico perdería.

### 2.5 D5 — El nombre del método no se dobla

Un método cuyo nombre ya existe en la clase con otra firma **no** se renombra a un nombre
parecido: se renombra al verbo canónico con el sufijo que lo califica. Y un método que no es
un mapper —un predicado, un guard, un formateador de texto— conserva su nombre: `resolveTaxInvestment`
es un predicado, `toStoredExercise` es la normalización documentada por ADR-037, `format` es un
formateador.

---

## 3. Consecuencias

### Positivas

- El nombre de un método dice su dirección sin abrir el cuerpo: `toColumn` convierte a columna,
  `toDomain` construye un tipo de dominio.
- La convención queda **escrita**, no heredada: un revisor nuevo puede aplicarla sin adivinar.
- `updateEntity`, `toProjection` y `toSnapshot` dejan de parecer desviaciones: son operaciones
  distintas con invariantes distintas.

### Negativas / costes

- 40+ métodos renombrados en `customer`, `provider`, `sales` y `purchase`, con sus tests y sus
  comentarios. Es un cambio **sin cambio de comportamiento**, pero con ruido de diff.
- Los nombres calificados (`toDomainRegistrationDate`, `toDomainCountry`) son menos élevés que un
  `toDomain` único, pero son la única opción cuando Java no permite sobrecargar.

### Neutras

- El vocabulario de los traductores canónicos de `shared/` no se unifica con el de los mappers de
  módulo: es deliberado, no un descuido.

---

## 4. Trazabilidad

| Decisión | Implementación | Test |
|---|---|---|
| D1 — vocabulario canónico | mappers de `customer`, `provider`, `catalog`, `sales`, `purchase`, `shared` | suite completa de cada módulo |
| D2 — `resolve*` → `toColumn` / `toDomain` | `ColumnResolvers`, `ProviderColumnResolvers`, `CountryColumnResolver`, `TipcliColumnResolver`, `TipporColumnResolver`, `CommercialMapper`, `OthersMapper`, `ProviderOthersMapper` | `CustomerEntityMapperTest`, `OthersMapperTest`, `OthersMapperCoddivTest`, `TipcliColumnResolverTest`, `TipporColumnResolverTest`, `CountryColumnResolverTest`, `ProviderOthersMapperTest` |
| D2 — `lineNumber` → `toColumnNumber` | `SalesNoteLineIdentificationMapper`, `PurchaseNoteLineIdentificationMapper` | `SalesNoteEntityMapperTest`, `WingestPurchaseNoteGatewayTest` |
| D3 — `getTpciva` → `toDomainTaxPercentage` | `SalesNoteTaxConfigurationMapper` | `SalesNoteEntityMapperTest` |
| D4 — traductores canónicos intactos | `shared/infrastructure/erp/wingest/**` | tests de cada traductor |
