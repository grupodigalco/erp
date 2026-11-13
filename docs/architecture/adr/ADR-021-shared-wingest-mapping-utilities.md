# ADR-021: Utilidades de mapeo Wingest transversales en `shared/`

## Metadata

| Campo | Valor |
|---|---|
| **Estado** | Aceptado (enmendado por TASK-06 el 2026-11-09: §2.4, §3.3, §4.4, §5; y por TASK-23 el 2026-11-09: §2.6) |
| **Fecha** | 2026-10-23 |
| **Alcance** | `shared/`, `provider/`, `customer/` |
| **Modifica** | ADR-015 §4 (la duplicación en el adapter vendor-específico, sin lift a `shared/`) y §6 (decisión 3: "`MappingUtils` no gana un helper compartido") |
| **Decisiones relacionadas** | ADR-002 §5 (Clean Architecture), ADR-005 (adaptadores cross-ERP en `shared/`), ADR-008 (naming de gateways), ADR-015 (null-collapse de `usuprop`) |

---

## 1. Contexto

### 1.1 Qué es duplicación técnica y qué es duplicación de negocio

El bridge implementa dos adaptadores Wingest completos —uno para clientes
(`customer/`) y otro para proveedores (`provider/`)— siguiendo ADR-004 y
ADR-008. Eso implica, por diseño, dos mappers, dos gateways y dos entidades
JPA: la **estructura** del adapter está duplicada a propósito, porque el
contrato de negocio de un cliente y el de un proveedor son distintos (RF-4 vs
RF-5) y sus DTOs y use cases no deben fusionarse.

Pero dentro de esa duplicación estructural hay un segundo tipo de código
duplicado: **utilidades técnicas que no dependen del módulo**. La auditoría
DRY las localizó en cuatro puntos:

| Incidencia | Artefacto | Módulos | ¿Depende del módulo? |
|---|---|---|---|
| 15 | `TrimmedStringConverter` | customer, provider, shared | No — es el contrato de `char(N)` de MSSQL |
| 16 | Tabla de códigos `coddiv` (`"   "`, `"002"`, `"003"`) | customer, provider | No — es el catálogo de Wingest |
| 22 | `MappingUtils` (`nz`, `truncate`) | customer, provider | No — helpers de string |
| 26 | `UsupropFormatter` plano | provider | No — pero es código muerto (§4.1) |

En los tres primeros casos las copias eran **byte-idénticas**: el mismo
comportamiento, la misma firma, la misma excepción. No eran dos políticas de
negocio parecidas; era el mismo fichero copiado.

### 1.2 Por qué ahora

ADR-015 (§"duplicación en el adapter vendor-específico, sin lift a `shared/`")
dejó constancia de que la duplicación del adapter vendor-específico **no se
liftaba** a `shared/`. Ese criterio era correcto para lo que ADR-015
resolvía (el helper `line3` de `UsupropFormatter` y la política de null-collapse
del `usuprop`), pero se extrapoló a utilidades que no tienen nada que ver con
la política de un módulo. El coste de mantener esa extrapolación era tres
implementaciones del mismo `AttributeConverter` y dos copias de la tabla de
divisas: cambiar un código Wingest exigía tocar tres ficheros y rezar por que
no se olvidara ninguno.

---

## 2. Decisión

### 2.1 Las utilidades técnicas transversales viven en `shared/infrastructure/`

Cuando una utilidad es **independiente del módulo de negocio** y su contrato es
el del ERP externo (o el de MSSQL), su única copia canónica vive en `shared/`,
bajo `shared/infrastructure/`:

- `shared/infrastructure/erp/wingest/converter/TrimmedStringConverter.java`
  — el contrato de `char(N)` de MSSQL (trim simétrico en lectura y escritura).
- `shared/infrastructure/erp/wingest/currency/CurrencyColumnCodes.java`
  — la tabla de códigos `coddiv` de Wingest.
- `shared/infrastructure/erp/mapping/MappingUtils.java`
  — helpers transversales de string (`nz`, `truncate`).

`shared/infrastructure/erp/mapping/` es un paquete de soporte cross-módulo que no
es vendor-específico. Su hermano `shared/infrastructure/erp/projection/` ya no
existe: ADR-023 lo retiró al reubicar las proyecciones de datos de referencia en
`shared/application/projection/`.

### 2.2 La tabla de códigos sigue la convención `*ColumnCodes`

`shared/` ya había fijado la convención con `ResidenceTypeColumnCodes` y
`TipodniColumnCodes` (ADR-005): clase final de constantes con `codeOf(vo)` y
`typeOf(código)`. `CurrencyColumnCodes` la sigue:

```java
public static String codeOf(Currency currency);      // "   " | "002" | "003"
public static Currency currencyOf(String wingestCode); // EUR | USD | GBP, o InvalidCurrencyException
```

Excepciones y comportamiento se conservan **exactamente**: `null` → `"   "` y
`Currency.EUR`; `null`/vacío → `Currency.EUR`; código desconocido →
`InvalidCurrencyException` (el mismo tipo y el mismo mensaje que antes).

### 2.3 Sin wrappers por módulo

Los translators por módulo (`CurrencyColumnTranslator` en `customer/`,
`ProviderCurrencyColumnTranslator` en `provider/`) **se eliminan** en lugar de
convertirse en delgados delegadores. Un wrapper por módulo reproduce
exactamente la duplicación que la auditoría quiere cerrar (dos clases con el
mismo cuerpo y el mismo nombre conceptual). Los mappers llaman directamente a
`CurrencyColumnCodes`.

### 2.4 Los formateadores de columna Wingest también se unifican

> **Enmendado por TASK-06** (`odd/tasks/task-06-customer-provider-mappers-dry.md`).
> La redacción original de esta sección excluía cinco pares de clases "por
> columna"; esa exclusión era correcta para los *traductores de catálogo*
> (`TipodniColumnResolver`, `ProviderPaymentDaysColumnTranslator`, …), donde la
> tabla de códigos de Wingest puede divergir por módulo, pero no para los
> *formateadores* cuya única divergencia real es la **capacidad física** de la
> columna.

Cinco pares de clases de `customer/` y `provider/` implementaban dos veces la
misma lógica técnica de formateo de columnas Wingest:

| Par | `customer/` | `provider/` | Divergencia real |
|---|---|---|---|
| CIF | `CifColumnTranslator` | `ProviderCifColumnTranslator` | ninguna |
| `usuprop` | `CustomerUsupropFormatter` | `ProviderUsupropFormatter` | nombre del parámetro (`cal1`/`call1`) |
| Dirección | `CustomerAddressFormatter` | `ProviderAddressFormatter` | nombre de la columna (`cal1`/`call1`) |
| Nombre de contacto | `ContactNameFormatter` | `ProviderContactNameFormatter` | ninguna |
| Contacto | `ContactMapper` | `ProviderContactMapper` | `PERCON_MAX` (50 vs 100), `tel2` (columna propia de `provider/`) |

Su implementación canónica vive ahora en
`shared/infrastructure/erp/wingest/mapping/`:

- `CifColumnTranslator` — prefijo alpha-2 salvo en ES, y lectura del prefijo.
- `UsupropFormatter` — el empaquetado de 4 líneas de la columna `usuprop`
  (ADR-015 Opción D).
- `AddressFormatter` — el armado de la línea de calle.
- `ContactNameFormatter` — la concatenación `nombre + " " + apellidos`.
- `ContactColumnTranslator` — el formateo de `tel1`/`email`/`percon` y la
  reconstrucción del `Contact` VO en el read path.
- `WingestDateTranslator` — la traducción entre una fecha de dominio y una
  columna `datetime` de Wingest (enmienda de TASK-23, 2026-11-09; §2.6).

#### 2.4.1 La capacidad física no se comparte: se pasa por parámetro

La divergencia real de estos pares es la **capacidad de la columna**, y esa
capacidad es un dato de la **tabla**, no de la lógica. Por eso:

- Ninguna clase canónica de `shared/` declara una constante de longitud. El
  cap llega como parámetro (`formatStreet(..., maxLength)`,
  `format(contact, tel1Max, emailMax, perconMax)`).
- El cap sigue declarándose en el módulo que escribe la columna:
  `CIF_MAX` en `ColumnResolvers`/`ProviderColumnResolvers`, `CAL1_MAX` en
  `CustomerAddressMapper`, `CALL1_MAX` en `ProviderAddressMapper`, y
  `TEL1_MAX`/`EMAIL_MAX`/`PERCON_MAX` en cada `ContactMapper` de módulo.
- Los valores **no se igualan**: `PERCON` es `varchar(50)` en la tabla de
  clientes y `varchar(100)` en la de proveedores.

Esto es exactamente lo que exige la skill `truncation-policy` §5 ("el cap es
por-ERP-y-tabla, no un registro global"): un cap compartido en `shared/`
mentiría sobre una de las dos tablas en cuanto SQLpyme llegue con otra
capacidad.

#### 2.4.2 Sin wrappers por módulo (misma regla que §2.3)

Los mappers de `customer/` y `provider/` llaman **directamente** a las clases
canónicas de `shared/`. No se crea `CustomerCifColumnTranslator` ni
`ProviderUsupropFormatter` que deleguen: un wrapper reproduce la duplicación
que la auditoría quiere cerrar.

#### 2.4.3 Lo que sigue sin unificarse

El criterio sigue siendo "técnica transversal sí, contrato de negocio no".
Quedan **fuera**:

- DTOs, use cases y entidades de negocio de `customer/` y `provider/`.
- `CustomerObsintSerializer` y los translators de catálogo específicos por
  tabla/columna (`TipodniColumnResolver`, `ProviderPaymentDaysColumnTranslator`,
  …): su política puede divergir por módulo.
- El `ContactMapper` de cada módulo: escribe en entidades JPA distintas
  (`CustomerEntityContact` / `ProviderEntityContact`) y `provider/` tiene una
  columna `tel2` propia. Lo que sí es común —el formateo de las columnas y la
  reconstrucción del `Contact` VO— vive en `ContactColumnTranslator`.

### 2.5 Los tests canónicos viajan con la implementación

El test de una utilidad canónica vive en `shared/src/test/`, junto al módulo
que la posee. Los tests duplicados en `customer/` y `provider/` se eliminan.
La cobertura que dependía de clases de módulo (el wiring `coddiv` de
`OthersMapper.resolveCoddiv`) se conserva en el módulo que la posee.

---

### 2.6 La traducción de fechas de Wingest tiene un dueño canónico

> **Enmendado por TASK-23** (`odd/tasks/task-23-wingest-date-translator.md`).

Wingest almacena **toda** columna de fecha como `datetime`, nunca como `date`. El bridge, por
tanto, escribe siempre el inicio del día y lee de vuelta el día al que pertenece la columna. Esa
conversión estaba escrita a mano en cuatro sitios del camino de escritura (los mappers de fechas y
de logística de `sales/`, el mapper de la cabecera de `purchase/`) y en tres del camino de lectura
(los mismos mappers de `sales/` y el gateway de auditoría de `purchase/`), con el
`atStartOfDay()` y el `toLocalDate()` duplicados.

Su implementación canónica vive ahora en
`shared/infrastructure/erp/wingest/mapping/WingestDateTranslator.java`:

- `toColumn(LocalDate)` — el inicio del día de la fecha.
- `toColumn(LocalDate, int daysToAdd)` — el inicio del día de la fecha más los días dados (el caso
  de la garantía de línea).
- `toDomain(LocalDateTime)` — el día al que pertenece la columna.
- `exclusiveUpperBound(LocalDate)` — el límite superior exclusivo de una ventana de días.
- `toSnapshotText(LocalDateTime)` — el texto ISO `yyyy-MM-dd` del día, como lo serializan los
  snapshots de auditoría.

#### 2.6.1 Por qué es un traductor y no un `AttributeConverter` de JPA

El contrato `datetime` es una propiedad de **las tablas de Wingest**, no del atributo de la
entidad: la guarda de DDL de `test-support` (`ColumnContract`) exige que una columna `datetime` se
mappee como `LocalDateTime`, y ese mapeo debe permanecer explícito y auditable en la entidad. Un
`AttributeConverter` ocultaría la regla dentro de la capa de persistencia, la aplicaría a
atributos que no son fechas de negocio y la haría dependiente del motor. La conversión es, por
tanto, un **helper puro** en `infrastructure/`, invocado por los mappers que escriben y leen.

#### 2.6.2 Regla de nulabilidad

Toda operación del traductor es **null-safe**: una fecha ausente produce una columna ausente y una
columna ausente produce una fecha ausente. El *skip* del valor nulo es responsabilidad del
**mapper**, no del traductor: los mappers de `sales/` ya omitían la fecha nula (dejando el valor por
defecto de la entidad) y `PurchaseNoteEntityMapper` adopta ese mismo comportamiento —una fecha de
emisión nula no se escribe y no lanza `NullPointerException`— porque las columnas `FECALB` y
`FECPED` son `nullable = false` y escribir `null` las rompería.

#### 2.6.3 Regla del límite superior exclusivo

`exclusiveUpperBound(d)` es el inicio del día **siguiente** a `d`, que es lo que hace inclusivo por
día el rango de la auditoría por lotes (ADR-040 / ADR-046). El último día representable
(`LocalDate.MAX`, 9999-12-31) no tiene día siguiente, y `d.plusDays(1)` lanzaría
`DateTimeException` — un 500 ante un rango legítimo que envía Datom. La regla es: en ese límite el
valor es el **mayor `LocalDateTime` representable** (`LocalDateTime.MAX`), de modo que la ventana
cubre el día entero en lugar de desbordar. La misma familia de regla aplica a los días añadidos
(`toColumn(d, n)`): la suma satura en `LocalDate.MAX` / `LocalDate.MIN` en vez de lanzar.

## 3. Consecuencias

### 3.1 Positivas

- Una sola fuente de verdad por utilidad técnica: un cambio en el catálogo
  `coddiv` o en el trim de `char(N)` se hace en un fichero.
- La tabla de divisas deja de duplicarse: añadir una moneda obliga a tocar
  un único `switch` exhaustivo.
- El código muerto de `provider/` desaparece, con su ambigüedad eliminada
  (`UsupropFormatter` vs `ProviderUsupropFormatter`).
- Sin impacto en el dominio: nada de `shared/domain/` ni de `domain/` en los
  módulos de negocio.
- La conversión de fechas de Wingest tiene un dueño: el contrato `datetime`
  deja de estar escrito a mano en siete sitios de `sales/` y `purchase/`
  (§2.6).

### 3.2 Negativas (aceptadas)

- `customer/` y `provider/` dependen ahora de `shared/` para utilidades que
  antes eran locales. La dependencia ya existía (los módulos ya importan
  `shared.domain.*`, `shared.application.projection.*` y
  `shared.application.usecase.*` — la ruta de la proyección, antes
  `shared.infrastructure.erp.projection.*`, cambió por ADR-023); no se añade
  acoplamiento nuevo entre módulos de negocio.
- El nombre del helper cambia para quien lo usaba: `MappingUtils.nz(...)`
  pasa a ser `com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils`.
  Es un rename de import, no un cambio de comportamiento.

### 3.3 Deuda cerrada por TASK-06

La redacción original de esta sección registraba dos deudas observadas:

- `UsupropFormatter` (customer) frente a `ProviderUsupropFormatter` (provider):
  implementaciones equivalentes en dos módulos. **Cerrada**: una sola
  implementación canónica en `shared/infrastructure/erp/wingest/mapping/`
  (§2.4). El `line3` null-collapse de ADR-015 Opción D se conserva íntegra.
- `AddressFormatter` (customer) frente a `provider/.../mapper/AddressFormatter.java`:
  implementaciones equivalentes. **Cerrada**: una sola implementación
  canónica que recibe el cap de la columna como parámetro (§2.4.1). La
  divergencia real —la capacidad de `cal1`/`call1`— quedó parametrizada, no
  fusionada.

### 3.4 Deuda cerrada por TASK-23

- El `atStartOfDay()` / `toLocalDate()` escrito a mano en los mappers de fechas
  de `sales/` y `purchase/` y en los gateways de auditoría. **Cerrada**: una
  sola implementación canónica en
  `shared/infrastructure/erp/wingest/mapping/WingestDateTranslator.java`
  (§2.6).
- El `NullPointerException` de `PurchaseNoteEntityMapper` con una fecha de
  emisión nula. **Cerrada**: el mapper omite la fecha nula, igual que los
  mappers de `sales/` (§2.6.2).
- El `DateTimeException` del límite superior exclusivo con un rango que termina
  el 9999-12-31. **Cerrada**: el límite es el mayor `LocalDateTime`
  representable en ese borde (§2.6.3).

---

## 4. Alternativas consideradas

### 4.1 Eliminar `provider/.../mapper/UsupropFormatter.java` (eliminada)

`provider/` tenía **dos** formatters de `usuprop`: el plano
(`mapper/UsupropFormatter.java`) y el de `mapper/address/`
(`ProviderUsupropFormatter.java`). El plano no lo referenciaba nadie en
producción —sólo su propio test— y `ProviderAddressMapper` usa el segundo.
Se elimina el plano y su test, que se traslada a `ProviderUsupropFormatterTest`
(la clase viva no tenía test propio).

### 4.2 Mantener wrappers por módulo que delegan en `shared/` (descartada)

Habría dejado `CurrencyColumnTranslator` y `ProviderCurrencyColumnTranslator`
vivos como delegadores de una línea. Se descarta porque conserva dos clases
con el mismo nombre conceptual y el mismo cuerpo — la duplicación que la
auditoría reporta — y porque el coste de borrarlas es un cambio de import en
cuatro mappers.

### 4.3 Dejar la tabla de divisa en `shared/domain/` (descartada)

`Currency` es un VO de `shared/domain/`; la tabla de códigos Wingest es un
detalle del ERP externo, no del dominio. Violaría ADR-002 §5 y el hard rule de
no meter detalle de infraestructura en `domain/`.

### 4.4 Compartir el cap de columna en `shared/` (descartada — TASK-06)

Habría dejado `CIF_MAX = 20`, `CAL1_MAX = 100` y `PERCON_MAX` como constantes
de `shared/`, con el riesgo de que `PERCON` quedara igualado a un único valor
para las dos tablas. Se descarta porque el cap es la capacidad de una tabla
física concreta (`truncation-policy` §5): `PERCON` es `varchar(50)` en la tabla
de clientes y `varchar(100)` en la de proveedores. La alternativa elegida
—el cap como parámetro, declarado en el módulo que escribe la columna—
conserva la diferencia sin duplicar la lógica.

---

## 5. Comportamiento preservado

| Superficie | Antes | Después |
|---|---|---|
| `TrimmedStringConverter` | trim simétrico, `null` → `null` | idéntico (misma clase canónica) |
| `coddiv` write | `EUR`→`"   "`, `USD`→`"002"`, `GBP`→`"003"`, `null`→`"   "` | idéntico |
| `coddiv` read | `"002"`→`USD`, `"003"`→`GBP`, `""`/`"   "`/`null`→`EUR`, otro→`InvalidCurrencyException` | idéntico |
| `MappingUtils.nz` | `null`→`""`, resto verbatim | idéntico |
| `MappingUtils.truncate` | `null`→`null`, `|v|≤max`→verbatim, `|v|>max`→`substring(0,max)` | idéntico |
| `usuprop` | 4 líneas unidas por `\n`, `line3` con `nz` por operando (ADR-015) | idéntico |
| CIF write | ES→verbatim; resto→`alpha-2` + VAT | idéntico (misma clase canónica) |
| CIF read | prefijo `alpha-2` eliminado; CIF legacy sin prefijo→VAT verbatim; `null`→`""` | idéntico |
| línea de calle | `tipo nombre, número, piso/apartamento`, cap de la columna | idéntico (el cap llega por parámetro) |
| nombre de contacto | `nombre` + `" "` + `apellidos`; sin apellidos→`nombre`; `null`→`""` | idéntico |
| `tel1`/`email`/`percon` write | `truncate` al cap de la columna; `null`→`""` | idéntico (el cap llega por parámetro) |
| contacto read | `tel1`/`email`/`percon` → `Contact`; vacío→VO `null`; `percon` no se descompone | idéntico |
| fecha write (`sales/`) | inicio del día; la fecha nula se omite | idéntico (misma clase canónica) |
| fecha write (`purchase/`) | inicio del día; la fecha nula hacía NPE | la fecha nula se omite, sin NPE (§2.6.2) |
| fecha read | el día de la columna; `null`→`null` | idéntico |
| garantía de línea | fecha de emisión + días, al inicio del día | idéntico; satura en `LocalDate.MAX` si desbordara (§2.6.3) |
| límite superior de un rango por fecha | inicio del día siguiente; `LocalDate.MAX` lanzaba `DateTimeException` | idéntico; en `LocalDate.MAX` es el mayor `LocalDateTime` representable (§2.6.3) |
| texto de fecha del snapshot | ISO `yyyy-MM-dd`; columna nula→`"null"` | idéntico |

---

## 6. Cross-references

- ADR-002 §5 — Clean Architecture: las utilidades de persistencia y traducción
  viven en `infrastructure/`, nunca en `domain/`.
- ADR-005 — convención de adaptadores cross-ERP en `shared/` y de
  `*ColumnCodes` para las tablas de códigos del ERP externo.
- ADR-007 §3.7 — el read path usa los constructores canónicos de bypass: el
  `ContactColumnTranslator` compartido conserva esa regla para `tel1`, `email`
  y `percon`.
- ADR-009 §2.2 y skill `truncation-policy` §3/§5 — el cap vive en el mapper
  del módulo que escribe la columna y es un dato por tabla, nunca una
  constante compartida.
- ADR-015 — null-collapse del `usuprop`; su §4 ("sin lift a `shared/`") queda
  acotado por este ADR a la política de negocio por módulo.
- `odd/tasks/refactor-phase-3-shared-mappers-cleanup.md` — feature document de
  la fase 3 de la limpieza DRY.
- `odd/tasks/task-06-customer-provider-mappers-dry.md` — feature document de
  TASK-06: unificación de los cinco pares de formateadores de columna
  (§2.4, §3.3, §4.4).
- `odd/tasks/task-23-wingest-date-translator.md` — feature document de TASK-23:
  traducción canónica de las fechas de Wingest (§2.6, §3.4).
- ADR-040 / ADR-046 — auditoría de consistencia y auditoría por lotes: el
  rango inclusivo por día se calcula con el límite superior exclusivo canónico.
