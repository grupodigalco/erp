# ADR-043: `VatRegime` permanece como Value Object y su representación física tiene un único traductor canónico en `shared/`

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-06 |
| **Alcance** | `shared/`: el value object `VatRegime` (`shared/domain/valueobjects/tax/VatRegime.java`), el mensaje de `InvalidVatRegimeException`, el nuevo traductor canónico `VatRegimeColumnTranslator` (`shared/infrastructure/erp/wingest/tax/`) y sus tests. `customer/`: `IdentificationMapper`, `ColumnResolvers`, `CustomerIdentificationDto` y sus tests; se elimina `customer/.../mapper/identification/VatRegimeColumnTranslator.java`. `provider/`: `ProviderIdentificationMapper`, `ProviderIdentificationDto`, `IsoStatus` y sus tests; se elimina `provider/.../mapper/identification/ProviderVatRegimeColumnTranslator.java`. `sales/`: `SalesNoteTaxConfigurationMapper` y su test. |
| **Modifica** | No modifica ADR-001 a ADR-042. **Enmienda** [ADR-042](./ADR-042-decouple-wire-contracts-from-wingest-physical-codes.md) **§3.1** (la lista de traductores de columna del repo: los dos `VatRegimeColumnTranslator` duplicados se sustituyen por uno canónico en `shared/`). |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture) y §7 (testing); [ADR-007](./ADR-007-dos-vías-de-construcción-de-vo.md) (construcción validada y bypass canónico; la lectura degrada, no falla); [ADR-021](./ADR-021-shared-wingest-mapping-utilities.md) (las utilidades de mapeo Wingest transversales viven canónicamente en `shared/infrastructure/`); [ADR-041](./ADR-041-product-type-english-wire-contract.md) y [ADR-042](./ADR-042-decouple-wire-contracts-from-wingest-physical-codes.md) (precedente del token de wire inglés y de la traducción en la infraestructura); [ADR-024](./ADR-024-english-only-codebase-language-convention.md) §2 (idioma de los mensajes de usuario); |
| **Tracking** | [`odd/tasks/vat-regime-and-iso-status-cleanup.md`](../../../odd/tasks/vat-regime-and-iso-status-cleanup.md) |

---

## 1. Contexto

La auditoría de los enums del contrato REST (los mismos hallazgos H1–H6 que consumption
[ADR-041](./ADR-041-product-type-english-wire-contract.md) y
[ADR-042](./ADR-042-decouple-wire-contracts-from-wingest-physical-codes.md)) dejó dos
hallazgos abiertos:

- **H6 — `IsoStatus`**: `provider/.../domain/valueobjects/IsoStatus.java` es el único enum del
  repo con payload de texto (`NONE("")`, `CERTIFICATE_APPROVED("Approved by certificate/ISO")`,
  …). Su accessor `description()` **no tiene ningún consumidor de producción**: sólo lo usa su
  propio test unitario.
- **H5 — `VatRegime`**: `shared/.../domain/valueobjects/tax/VatRegime.java` es un `record` con
  una regex `[A-Z0-9]{2}`, no un enum, y su vocabulario real sólo es visible en el `switch` de
  la infraestructura.

El enunciado de H5 pedía un enum de dominio estricto con tokens en inglés. Ese enunciado
**arrastra una premisa que no está verificada**: el vocabulario de los regímenes de IVA.

### 1.1 El catálogo de regímenes no está en el repositorio

El contrato documenta el campo como un **catálogo cerrado**:

> `customer/.../application/dto/CustomerIdentificationDto.java` — "Régimen de IVA del cliente
> en Datom (códigos de 2 caracteres: R1-R9, S1-SD, C1-C6, V1-V5) […] valores fuera del mapa
> lanzan error."

Son 33 códigos. **Ninguna parte del repositorio contiene la tabla maestra**: ni el código, ni
`data.sql`, ni las bases de Testcontainers, ni una fuente pública del ERP. Lo único que el
repositorio conoce de cada código es su **proyección** a la columna de tipo de IVA
(`D` / `E` / `M`), que vive en el traductor de infraestructura, y tres nombres que aparecen en
nombres de test (`R2` = "intra-community", `R3` = "exempt", `R1` = default).

### 1.2 Por qué un enum sin la tabla maestra rompería la fidelidad

`REGIVA` es una columna `char(3)` que guarda el código del régimen **verbatim**, y el
round-trip `REGIVA` ↔ dominio es 1:1: `IdentificationMapper` escribe
`vatRegime().code()` y el read path lo rehidrata. Por tanto:

- **Un enum con tokens inventados** ataría el contrato público de Datom a una taxonomía
  fiscal fabricada por el bridge, con 33 nombres que nadie ha validado contra el ERP.
- **Un enum que colapsa códigos** (por ejemplo, un token `EXEMPT` para los catorce códigos que
  se proyectan a `E`) perdería fidelidad en la columna física: al persistir, todos esos
  clientes acabarían con el mismo `REGIVA`, y el ERP dejaría de distinguir regímenes
  fiscales reales.

Ambas salidas son peores que el estado actual, y ambas son decisiones de negocio que no
puede tomar el bridge por su cuenta.

## 2. Decisión

### 2.1 H6 — `IsoStatus` sin payload

`IsoStatus` se queda con sus seis constantes y **pierde** el campo `description`, su parámetro
en el constructor y su accessor `description()`. Es el mismo argumento DRY que ADR-042 aplicó
a `BillingSeries.description()`: sin consumidores de producción, el accessor duplicaba la
información que el propio nombre de la constante ya expresa.

### 2.2 H5 — `VatRegime` permanece como Value Object

**`VatRegime` sigue siendo un `record` alfanumérico respaldado por el catálogo maestro de
Wingest/Datom**, hasta que Datom entregue su taxonomía oficial de regímenes fiscales. Lo que
cambia es su **forma de normalizar**, no su **vocabulario**:

| Antes | Ahora |
|---|---|
| `of("r1")` → `InvalidVatRegimeException` | `of("r1")` → `VatRegime` con código canónico `"R1"` |
| `of(" R1 ")` → `InvalidVatRegimeException` | `of(" R1 ")` → `VatRegime` con código canónico `"R1"` |
| la lectura reimplementaba la regex en la infraestructura | `findByCode(String)` → `Optional` (tolerante): código ausente, en blanco o no usable → `Optional.empty()` |

El VO sigue siendo el dueño de su invariante (ADR-007): valida la **forma** del código —dos
caracteres alfanuméricos— y normaliza su **mayúsculas**, y nada más. El vocabulario fiscal no
es suyo.

La tolerancia a mayúsculas y minúsculas aplica al **contrato con Datom** (ADR-041, y el
precedente de H4 en `4938e1d` para los enums de `sales/`): Datom puede enviar `"r1"` y el
bridge lo persiste como `"R1"`.

### 2.3 Un único traductor canónico de la representación física

El conocimiento físico del régimen estaba **duplicado** en dos clases byte-idénticas:
`customer/.../mapper/identification/VatRegimeColumnTranslator.java` y
`provider/.../mapper/identification/ProviderVatRegimeColumnTranslator.java`. ADR-021 fija que
las utilidades de mapeo Wingest transversales viven canónicamente en `shared/infrastructure/`.

El nuevo `shared/infrastructure/erp/wingest/tax/VatRegimeColumnTranslator.java` es el **único**
propietario de la representación física del régimen, en los tres módulos que lo escriben
(`customer/`, `provider/` y `sales/`):

| Método | Columna física | Semántica |
|---|---|---|
| `toVatTypeColumn(VatRegime)` | `TIPIVACLI` (`customer/`) / `TIPIVA` (`provider/`) | valor de 1 carácter: `D`, `E` o `M` (por defecto) |
| `toRegivaColumn(VatRegime)` | `REGIVA` (`customer/`, `provider/`, `sales/`) | el código del régimen, **verbatim** y en forma canónica; un régimen ausente es la **cadena vacía**, porque la columna es `NOT NULL` con default vacío |
| `toDomain(String)` | `REGIVA` | lectura **tolerante**: ausente, en blanco o no usable → `null` |

Los mappers de `customer/` y `provider/` escriben y leen esas columnas **sólo** a través del
traductor; el guard null de `REGIVA` se conserva en los mappers (un régimen ausente no
sobrescribe la columna persistida). Esos guards son una decisión de **no sobrescribir**, no
una regla de formato: el formato es del traductor.

### 2.4 `sales/` también pasa por el traductor

`sales/.../infrastructure/erp/wingest/mapper/tax/SalesNoteTaxConfigurationMapper.java` escribe
la `REGIVA` de la cabecera del albarán (`albfacca.regiva`) —el régimen del **cliente del
documento**— y hasta ahora lo hacía a mano: `vatRegime().code()` al escribir, y
`VatRegime.of(...)` al rehidratar. Con este ADR:

- **Escritura**: `VatRegimeColumnTranslator.toRegivaColumn(...)`. El centinela vacío deja de
  estar duplicado en el mapper (además, en `sales/` es código defensivo: el dominio exige
  régimen —`TaxConfiguration.create` rechaza un `vatRegime` nulo—).
- **Lectura**: `VatRegimeColumnTranslator.toDomain(...)`. **Cambio de comportamiento**: antes
  un `REGIVA` mal formado hacía **lanzar** `InvalidVatRegimeException` en la rehidratación;
  ahora degrada a `null` (ADR-007), igual que ya ocurría en `customer/` y `provider/`.

### 2.5 El contrato documentado dice la verdad

El `@Schema` de `CustomerIdentificationDto` y de `ProviderIdentificationDto` deja de prometer
un catálogo cerrado que el bridge no impone y pasa a documentar la regla vigente: código de
dos caracteres alfanuméricos del catálogo de regímenes, aceptado sin distinguir mayúsculas de
minúsculas y normalizado a mayúsculas, con el mapeo al ERP externo resuelto en el adaptador.

### 2.6 Lo que queda fuera (seguimiento, no bloqueante)

Ninguno en el alcance de la representación física: tras este ADR, `shared/infrastructure/` es
el único dueño de `REGIVA` en todo el reactor. Lo que queda abierto es el enum de dominio
(§6).

## 3. Consecuencias

### 3.1 Positivas

- **Un solo dueño por dato físico**: el régimen tiene un traductor, no dos copias que mantener
  sincronizadas, y ese traductor cubre ya los tres módulos que escriben `REGIVA`.
- **El contrato con Datom es tolerante**: `"r1"` y `"R1"` son el mismo régimen (ADR-041).
- **La lectura degrada, no falla**: un `REGIVA` con relleno de ancho fijo, en minúsculas o mal
  formado se rehidrata (o se degrada a ausente) en lugar de romper la lectura (ADR-007). Este
  cambio alcanza también a `sales/`, que antes lanzaba.
- **H6 cerrado**: `IsoStatus` deja de exponer un accessor sin consumidores.

### 3.2 Negativas

- **El contrato se ensancha**: un régimen en minúsculas ya no es un 422. Es el mismo coste que
  pagarían los enums de `sales/` tras H4, y no hay consumidor desplegado de Datom (ADR-042
  §3.2).
- **H5 no se cierra como se enunció**: el enum de dominio sigue pendiente, y depende de una
  entrada externa.

### 3.3 Neutras

- La columna `REGIVA` sigue guardando el mismo código del régimen.
- La proyección `TIPIVACLI`/`TIPIVA` devuelve los mismos valores para los mismos códigos.
- `TipcliColumnResolver` (que compara `R1` y `R2`) no cambia: vive en infraestructura.

## 4. Alternativas descartadas

### 4.1 Enum de dominio con tokens en inglés inventados

**Descartada por decisión del owner (2026-11-06).** Sin la tabla maestra de regímenes de IVA
de Wingest/Datom, los 33 nombres serían invención del bridge sobre una taxonomía fiscal, y
quedarían publicados en el contrato público con Datom.

### 4.2 Enum que colapsa los códigos que comparten proyección

**Descartada por pérdida de fidelidad.** La columna `REGIVA` distingue regímenes que el
bridge colapsaría en un mismo token: al persistir, el ERP dejaría de distinguir clientes con
régimen fiscal distinto.

### 4.3 Mantener los dos traductores duplicados

**Descartada.** ADR-021 exige que las utilidades de mapeo Wingest transversales vivan
canónicamente en `shared/infrastructure/`, y la duplicación es exactamente lo que hace que un
cambio de la taxonomía de Wingest tenga que aplicarse en dos sitios.

### 4.4 Normalizar la mayúscula en la capa `application` (los DTO)

**Descartada.** El VO es el dueño de su invariante: normalizar en los DTO duplicaría la regla
en dos módulos y dejaría al VO con una invariante que el contrato puede violar.

## 5. Verificación

- [x] `VatRegimeTest` — normalización de caso y de espacios, `findByCode` tolerante, rechazo de
      lo que no es alfanumérico, `of(null)` → `null`.
- [x] `VatRegimeColumnTranslatorTest` (en `shared/`) — absorbs la cobertura de los dos tests
      eliminados: proyección a `D`/`E`/`M`, `REGIVA` verbatim, centinela vacío para un régimen
      ausente, lectura tolerante y asimetría entre la columna de 1 carácter y la de 2.
- [x] `CustomerIdentificationDtoTest` / `ProviderIdentificationDtoTest` — `"r1"` → `"R1"`.
- [x] `CustomerControllerSyncTest` / `ProviderControllerSyncTest` — el caso 422 pasa a usar un
      código realmente mal formado (`"R"`) y se añade el caso tolerante en minúsculas.
- [x] `SalesNoteTaxConfigurationMapperTest` (en `sales/`) — la rehidratación de `REGIVA`:
      canónica (`"R1"`), normalizada (`"r1"`), ausente (`""` / `null`), mal formada
      (`"R12"` → sin régimen) y una entrada de catálogo desconocida (`"XX"` → su propio código,
      porque el catálogo es abierto), y los tramos de IVA siguen rehidratándose.
- [x] `./mvnw clean test` — reactor completo en verde (0 fallos, 0 errores).

## 6. Seguimiento

- **H5 se reabre** cuando Datom entregue su taxonomía oficial de regímenes fiscales: entonces
  el enum de dominio con tokens en inglés será el paso natural, y este ADR se enmendará.
- **Los payloads de manual testing** que sendeen `"vatRegime"` en minúsculas siguen siendo
  válidos (ahora se normalizan en lugar de devolver 422).
