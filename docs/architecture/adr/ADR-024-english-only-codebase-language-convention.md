# ADR-024: The Codebase Is Written in English

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-10-27 |
| **Alcance** | `shared/`, `customer/`, `provider/`, `catalog/`, `app/`, `test-support/` — todos los módulos y todos los ficheros del repo, no sólo el código de producción. |
| **Modifica** | [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture) y AGENTS.md §3 (convenciones de código) — sustituye la cláusula *"Naming: domain methods in Spanish when from the SPEC"*. Enmenda el nombre del tipo de error de `customer/` y `provider/` en [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.4, [ADR-003](./ADR-003-customer-construction-strategy.md), [ADR-004](./ADR-004-coexistencia-multiples-adaptadores-erp-externo.md), [ADR-006](./ADR-006-open-country-code-in-customer-sync.md), [ADR-009](./ADR-009-politica-truncado-campos-sync-erp.md), [ADR-013](./ADR-013-customer-sync-use-case-orchestration.md) §5.4, [ADR-014](./ADR-014-provider-sync-use-case-orchestration.md), [ADR-016](./ADR-016-per-country-postal-code-lookup-contract.md), [ADR-017](./ADR-017-lookup-codigos-postales-agnostico-del-erp.md) §5.4 y [ADR-022](./ADR-022-payment-method-reference-projection-to-persistence.md). **No toca** la semántica de ningún tipo de error, ni el contrato REST, ni la estructura de las jerarquías selladas. |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-007](./ADR-007-two-path-vo-construction.md) + [ADR-011](./ADR-011-country-and-phone-vo-split.md) (VOs bilingües); [ADR-012](./ADR-012-jpa-upsert-natural-pk.md) (UPSERT sobre clave natural — coupled al nombre de la columna); [ADR-022](./ADR-022-payment-method-reference-projection-to-persistence.md) y [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md) (proyecciones cross-module); [ADR-017](./ADR-017-lookup-codigos-postales-agnostico-del-erp.md) §5.4 (diferimiento de la promoción de las jerarquías de error a `shared/`) |
| **Tracking** | [`odd/tasks/codebase-language-consistency.md`](../../../odd/tasks/codebase-language-consistency.md) |

---

## 1. Contexto

### 1.1 El síntoma

El repo mezclaba español e inglés sin regla explícita, y el resultado era incoherente por
módulo: `customer/` tenía `ErrorSincronizacion` mientras `catalog/` ya tenía
`ProductSyncError` para la misma forma; `catalog/ProductType` usaba `CATALOGO` /
`ESCAPARATE` / `RESIDUO`; y ~430 anotaciones `@DisplayName` y bloques de comentario de
los tests estaban en español.

### 1.2 La causa raíz: una convención que ya no se sostenía

AGENTS.md §3 decía *"Naming: domain methods in Spanish when from the SPEC"*. Esa cláusula
se apoyaba en una premisa que ya no es cierta: **`docs/requirements/SPEC.md` está escrito
en inglés**. Ningún identificador del repo tiene hoy cobertura SPEC para la exención del
español, así que la cláusula no protegía nada — sólo racionalizaba un estado heredado.

Meanwhile, el precedente ya existía y era contradictorio: `catalog/` renombró su jerarquía
sellada a `ProductSyncError` (`odd/tasks/catalog-shared-conventions-refactor.md`), y el
nombre destino `CustomerSyncError` / `ProviderSyncError` ya estaba acordado en el mismo
documento (L179-181) — sólo faltaba aplicarlo.

### 1.3 Lo que no está roto (y este ADR no toca)

- **El contrato REST con Datom.** Datom manda y recibe `"CATALOGO"` como valor de `type`.
  Ese valor no cambia: es un *wire value*, no un identificador Java.
- **Los mensajes al usuario final.** La spec de la API vive en español y así sigue.
- **El esquema físico de Wingest.** `@Table(name = "articulo")`, `@Column(name = "TIPIVAART")`
  y los métodos derivados de Spring Data que los codifican son restricciones externas.
- **Los datos de negocio.** `"España"`, `"A Coruña"`, `"Recibo 30 días"`, `"Particulares"`
  son valores de fixture, no prosa.

---

## 2. Decisión

**Todo el código del repo se escribe en inglés.** Identificadores, comentarios, anotaciones
de test y literales de test incluidos.

Hay **dos excepciones**, y sólo dos:

1. **Los mensajes dirigidos al usuario final o cliente de la API** — literales en payloads
   JSON de error, excepciones con mensaje para el usuario, y descripciones Swagger/OpenAPI
   dirigidas al consumidor (la spec de la API está en español).
2. **Los nombres físicos de tablas y columnas del ERP legacy Wingest** en entidades JPA y
   en el código que los referencia por nombre.

### 2.1 La frontera entre "prosa" y "restricción"

La distinción operativa es esta: *el español se queda donde nombra una cosa externa, y se
traduce donde es discurso*.

| Categoría | Tratamiento | Ejemplos |
|---|---|---|
| Nombre físico de columna Wingest | **Se conserva** | `CODPOS`, `FORPAG`, `TIPIVACL2`, `CIF`, `@Table(name = "articulo")`, `findFirstByCodpaisAndCodposContainingOrderByCodposAsc`, `private String codpos;` |
| Valor de negocio | **Se conserva** | `"España"`, `"A Coruña"`, `"Recibo 30 días"`, `"Particulares"`, `"Distribución"` |
| Mensaje user-facing | **Se conserva** | `"ERP Externo no tiene forma de pago '...'"`, `"El cif del cliente excede los 20 caracteres…"` |
| Wire value de Datom | **Se conserva** | `"CATALOGO"`, `"ESCAPARATE"`, `"RESIDUO"` |
| Nombre de región del DDL legacy | **Se traduce** | "Identificación", "Pago", "Banco", "Contacto", "Dirección", "Comercial" |
| Prosa en general | **Se traduce** | comentarios, `@DisplayName`, nombres de método de test, variables locales |

La razón de fondo: `codpos` **no es una decisión de idioma**, es el nombre de la columna
`CODPOS` de Wingest. Renombrarlo no mejora el código — sólo desincroniza el código Java del
esquema que mapea. En cambio, "round-trips the surviving Pago fields" es discurso sobre el
código, y como tal debe estar en el idioma del código.

### 2.2 La excepción de las entidades JPA (Opción C)

Decisión del owner, 2026-10-27: **los campos de las entidades JPA conservan el nombre de la
columna física que mapean**, junto con sus accessors, los métodos derivados de Spring Data
que los codifican y las claves de reflexión de los `*Mother` de test.

```java
@Column(name = "CODPOS", length = 10, nullable = false)
private String codpos;                       // se queda
```

```java
// Se queda: el nombre del método DERIVA del nombre de la propiedad JPA.
Optional<PostalCodesEntity> findFirstByCodpaisAndCodposContainingOrderByCodposAsc(String codpais, String codpos);
```

```java
// Se queda: la clave de reflexión DEBE coincidir con el nombre del campo.
public PostalCodesEntityMother withCodpos(String codpos) { return with("codpos", codpos); }
```

El coste de esta excepción es alto (~600 puntos de rename con acoplamiento a derived-queries
y reflection) y el beneficio, nulo. El lenguaje queda homogéneo en toda la superficie que
un lector toca — API, dominio, mappers, tests y documentación — y la capa de persistencia
habla el idioma del esquema que mapea, que es exactamente lo que un lector de un mapper
Wingest espera encontrar.

**Esta excepción no se extiende.** Un enum, un record de proyección o un parámetro de una
utilidad compartida que no mapea una columna física **va en inglés**.

### 2.3 Separar el wire value del identificador Java

Cuando el valor de wire de un enum es un token no-inglés, el enum **secta el código del
nombre**. El patrón ya existía en `shared/` (`ProductVatType`, ADR-022) y este ADR lo
extiende como convención:

```java
public enum ProductType {
    CATALOG("CATALOGO"),        // identificador inglés, código de wire en español
    SHOWCASE("ESCAPARATE"),
    KIT("KIT"),
    PACK("PACK"),
    PAVA("PAVA"),
    PROST("PROST"),
    RESIDUE("RESIDUO"),
    SERVICE("SERVICIO"),
    EXTENSION("AMPLIACION"),
    WARRANTY("GARANTIA");

    private final String code;

    ProductType(String code) { this.code = code; }

    public String code() { return code; }

    public static ProductType parse(String raw) { /* resuelve por code(), no por name() */ }

    public static Optional<ProductType> findByCode(String code) { /* lookup tolerante */ }
}
```

El `parse()` resuelve **por `code()`**, nunca por `name()`. Antes de este ADR el enum hacía
match sobre `type.name()`, así que el identificador Java *era* el wire value y renombrar
el enum rompía el contrato REST con Datom. Con la separación explícita, el nombre Java
puede estar en inglés sin tocar el contrato.

---

## 3. Cambios que introduce esta decisión

### 3.1 Renombre de las jerarquías de error

| Antes | Después | Módulo |
|---|---|---|
| `ErrorSincronizacion` | `CustomerSyncError` | `customer/application/usecase/` |
| `ErrorSincronizacion` | `ProviderSyncError` | `provider/application/usecase/` |
| `ErrorSincronizacion` | `ProductSyncError` (ya aplicado) | `catalog/application/usecase/` |

`catalog/` ya había establecido el precedente; este ADR completa el trío. La convención
resultante es `<Módulo>SyncError`.

⚠️ **Lo que NO cambia:** las dos jerarquías siguen siendo independientes. `customer/` y
`provider/` viven en paquetes distintos y no se acoplan entre sí. La promoción de las
jerarquías a `shared/` sigue **diferida** por ADR-013 §5.4 / ADR-017 §5.4 — este ADR
resuelve la *mala Praxis de idioma*, no la duplicación estructural.

### 3.2 `catalog/ProductType`

Constantes en inglés con campo `code` explícito (§2.3). El contrato REST no cambia:
`"CATALOGO"` sigue entrando y saliendo por el mismo valor.

### 3.3 `provider/IsoStatus`

Los literales de `description()` pasan a inglés. `description()` no tiene callers en el
repo (Jackson serializa el enum por `name()`), así que el cambio no toca el wire.

### 3.4 Limpieza de los tests

~430 `@DisplayName` y bloques de comentario traducidos al inglés en los cuatro módulos,
junto con ~63 nombres de métodos de test y ~5 variables locales.

---

## 4. Consecuencias

### 4.1 Positivas

- El código se lee en un solo idioma. Un lector nuevo no tiene que cambiar de idioma mental
  entre el mapper, el test y el comentario.
- Los ADRs, el código y los tests usan el mismo vocabulario (`CustomerSyncError` en todos).
- La convención es **verificable**: un guard test puede detectar identificadores en
  español sin ambigüedad (ver §6).

### 4.2 Negativas

- La capa de persistencia habla dos idiomas: Java en inglés, esquema en español. Es una
  excepción consciente y delimitada (§2.2), no un descuido.
- Los ficheros de test han crecido en longitud en algún caso (el inglés necesita más
  palabras que el español para la misma precisión). Es el coste de la precisión.

### 4.3 Neutras

- El contrato REST con Datom no cambia. `ProductType` sigue emitiendo `"CATALOGO"`.
- Los mensajes de error 4xx/5xx no cambian. Datom sigue leyendo los mismos textos en español.
- El esquema de la base de datos no cambia.

---

## 5. Alternativas descartadas

### 5.1 Renombrar los campos JPA a inglés (Opción A/B)

**Descartado** por decisión del owner (2026-10-27), con el argumento del §2.2: el nombre
del campo JPA mapea una columna física, y el coste (~600 puntos, con acoplamiento a
derived-queries de Spring Data y claves de reflexión en los `*Mother`) no compra nada.

### 5.2 Mantener la convención "domain methods in Spanish when from the SPEC"

**Descartado** porque la premisa ya no se sostiene: el SPEC está en inglés, así que la
cláusula no exime de nada. Mantenerla habría dejado el idioma del código en el limbo
—dependiente de una lectura literal de un documento que no está en español.

### 5.3 Un enum por cada valor de wire en español

**Descartado.** Habría producido una API que filtra el dato en lugar de modelarlo, y
habría roto el round-trip de `ProductType` (la columna `articulo` no guarda el tipo de
producto: sólo guarda `SER`/`MATPRIM`, de donde se deriva). El patrón `code()` de §2.3
conserva el dato completo con una sola constante.

---

## 6. Verificación

- [x] `./mvnw clean install -DskipTests` — compila el reactor completo.
- [x] `./mvnw clean verify` — 2093 tests, 0 fallos, 0 errores, ITs de SQL Server incluidos.
- [x] `ProductTypeTest` — 9 tests: round-trip de los 10 `code()`, `parse()` por código
      (no por nombre), y el caso `parse("CATALOG")` que **falla** a propósito (el nombre
      Java no es un valor de wire válido).
- [x] `IsoStatusTest` — nuevo test que fija los 6 literales de `description()` en inglés.
- [x] `grep -rn --include='*.java' -E '[áéíóúñÁÉÍÓÚÑüÜ¿¡]'` sobre los cuatro módulos:
      cada hit restante es un valor de negocio, un wire value, un nombre de columna o un
      mensaje user-facing.

---

## 7. Seguimiento

- **Guard test de convención** — un test de arquitectura que detecte identificadores en
  español en el código de producción y en los tests, con lista blanca para los nombres de
  columna física y los wire values. Pendiente: el owner decide si se añade al build.
- **Deuda abierta** (fuera del alcance de esta tanda, requiere decisión aparte):
  - `shared/application/projection/PostalCodeProjection` y `PaymentMethodProjection`
    (`codpos`, `forpag`, `des`, `recimp`) — API pública cross-module registrada en
    ADR-022 / ADR-023.
  - `catalog/infrastructure/erp/wingest/entity/ProductEntity` (`codart`, `des`, `comentar`,
    `diasgar`, `obsoleto`, `eanconten`, `ser`, `matprim`, `codfam`, `tipivaart`) y
    `ProductTypeFlagsTranslator.Flags`.
  - Parámetros con código de columna Wingest en las utilidades de `shared/`
    (`CountryCodeResolver.resolve(tipivacl2, cif)`, `ResidenceTypeColumnCodes.typeOf(tipivacl2)`,
    `TipodniColumnCodes.typeOf(tipodni)`).
  - `customer/.../TipcliColumnResolver` (`ACTIVITY_PARTICULARES` / `ACTIVITY_DISTRIBUCION`)
    y `test-support/.../MssqlSeedScripts.WINGEST_FAMILIA_SCRIPT`.
  - Las `<description>` de los `pom.xml` de los módulos.
