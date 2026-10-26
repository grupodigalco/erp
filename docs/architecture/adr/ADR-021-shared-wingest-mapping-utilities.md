# ADR-021: Utilidades de mapeo Wingest transversales en `shared/`

## Metadata

| Campo | Valor |
|---|---|
| **Estado** | Aceptado |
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

### 2.4 Lo que NO se unifica

El criterio es "técnica transversal sí, contrato de negocio no". Quedan
**fuera** de esta decisión:

- DTOs, use cases y entidades de negocio de `customer/` y `provider/`.
- `AddressFormatter`, `CustomerObsintSerializer` y los translators
  específicos por tabla/columna (`CifColumnTranslator`, `TipodniColumnResolver`,
  `ProviderPaymentDaysColumnTranslator`, …): su contrato es por columna y su
  política puede divergir por módulo.
- `UsupropFormatter` (customer) frente a `ProviderUsupropFormatter` (provider):
  cada módulo mantiene su formatter; lo que sí se elimina es la **copia plana
  huérfana** de `provider/` (§4.1).

### 2.5 Los tests canónicos viajan con la implementación

El test de una utilidad canónica vive en `shared/src/test/`, junto al módulo
que la posee. Los tests duplicados en `customer/` y `provider/` se eliminan.
La cobertura que dependía de clases de módulo (el wiring `coddiv` de
`OthersMapper.resolveCoddiv`) se conserva en el módulo que la posee.

---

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

### 3.3 Deuda observada (fuera de alcance)

- `UsupropFormatter` (customer) y `ProviderUsupropFormatter` (provider)
  siguen siendo implementaciones equivalentes en dos módulos. Consolidarlas
  requeriría decidir el destino del `PostalCodeProjection` y del `line3`
  null-collapse (ADR-015 Opción D), que sigue en reserva.
- `AddressFormatter` (customer) y `provider/.../mapper/AddressFormatter.java`
  son implementaciones equivalentes con políticas de trim distintas: no se
  tocan en esta fase.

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

---

## 6. Cross-references

- ADR-002 §5 — Clean Architecture: las utilidades de persistencia y traducción
  viven en `infrastructure/`, nunca en `domain/`.
- ADR-005 — convención de adaptadores cross-ERP en `shared/` y de
  `*ColumnCodes` para las tablas de códigos del ERP externo.
- ADR-015 — null-collapse del `usuprop`; su §4 ("sin lift a `shared/`") queda
  acotado por este ADR a la política de negocio por módulo.
- `odd/tasks/refactor-phase-3-shared-mappers-cleanup.md` — feature document de
  la fase 3 de la limpieza DRY.
