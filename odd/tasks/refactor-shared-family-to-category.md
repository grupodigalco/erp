---
id: refactor-shared-family-to-category
module: shared
title: "Renombrar y desacoplar el concepto Family a Category en shared/ y catalog/ (lenguaje ubicuo)"
status: closed
updated: 2026-10-26
rf: RF-6
---

# Feature: refactor-shared-family-to-category

## Objective

Alinear el **lenguaje ubicuo** del bridge con el concepto que Datom manda y que el dominio de
`catalog/` ya usa: la **categoría**. Hoy la capacidad compartida se llama `family` de punta a
punta, mientras que el contrato de Datom, el agregado `Product` (`product.category()`) y el
columna derivado `CODFAM` hablan de categoría.

El renombreiable no es el nombre de la clase: es **la frontera entre el dominio y el detalle
de Wingest**. Después de esta feature:

- **Dominio, puertos y resolución compartida** (`shared/application/**`, `catalog/`) hablan
  **sólo de categoría**: `CategoryProjection`, `ErpCategoryGateway`, `CategoryCodeResolver`,
  `CategoriesConfiguration`, `WingestCategoryGateway`.
- **El término `familia` queda restringido al detalle de infraestructura de Wingest**: la
  tabla SQL `familia`, sus columnas (`CODFAM`, `DES`, `DESADI`), la entidad JPA que la mapea
  y el repositorio Spring Data que la consulta.

## Problem

`shared/` expone una capacidad de **familias** que se consume desde `catalog/` para resolver
el código que se persiste en `articulo.CODFAM`:

- `shared/application/projection/FamilyProjection` — record `(codfam, des, desadi)`.
- `shared/application/ports/ErpFamilyGateway` — `Optional<FamilyProjection> findByCategoryText(String)`.
- `shared/application/usecase/FamilyCodeResolver` — resuelve el código con fallback `'00001'`.
- `shared/infrastructure/config/FamiliesConfiguration` — cablea el bean del resolver.

El problema es de **lenguaje, no de comportamiento**:

1. **El nombre del concepto no coincide con el del dominio.** El puerto se llama
   `ErpFamilyGateway` pero su método ya se llama `findByCategoryText`; el resolver se llama
   `FamilyCodeResolver` pero su parámetro es `categoryText` y su resultado es el *código de
   categoría*. La clase y su contrato hablan dos idiomas a la vez — el mismo defecto que la
   capability de códigos postales ya resolvió (ADR-017: *"una sola regla de código de país,
   un solo resolvedor de lectura, una sola copia de los textos de error"*).
2. **La proyección filtra nombres de columna al dominio.** `FamilyProjection.codfam`,
   `.des` y `.desadi` son nombres físicos de la tabla `familia` de Wingest, y ADR-023
   (§"Reference-data projections") los ha excluido de la capa de aplicación: una proyección es
   el **contrato de salida de una capacidad**, no un volcado de columnas. Un consumidor de
   `shared/` no debería saber que la columna existe ni cómo se llama.
3. **El término `familia` es ambiguo en el dominio de negocio.** En `catalog/` la categoría es
   el texto que Datom manda; `articulo.CODFAM` es su **derivación técnica**. Usar `family`
   para la capacidad y `category` para el dominio induce a pensar que son dos conceptos
   distintos (o que la categoría *es* la familia), cuando la relación real es
   *categoría → (derivación) → código*.
4. **La documentación miente.** `odd/tasks/rf6-product-infrastructure.md` (cerrada) describe
   la capacidad como "resolución de familias" y el `README.md` del repo refleja esa
   vocabulario. El documento nuevo de esta feature corrige el índice; el documento cerrado se
   conserva como registro histórico (no se reescribe historia), pero esta feature pasa a ser
   la referencia canónica del nombre.

## Scope

### In

**`shared/` — capa de aplicación (lenguaje de dominio):**

- `shared/application/projection/FamilyProjection.java` → `CategoryProjection.java`.
  Componentes del record: `codfam, des, desadi` → `code, name, description`.
- `shared/application/ports/ErpFamilyGateway.java` → `ErpCategoryGateway.java`.
  El método `findByCategoryText(String)` **no cambia** (ya era lenguaje de categoría).
- `shared/application/usecase/FamilyCodeResolver.java` → `CategoryCodeResolver.java`.
  Constante `DEFAULT_FAMILY_CODE` → `DEFAULT_CATEGORY_CODE` (mismo valor `'00001'`).
- `shared/infrastructure/config/FamiliesConfiguration.java` → `CategoriesConfiguration.java`.
  Bean `familyCodeResolver(...)` → `categoryCodeResolver(...)`.

**`shared/` — capa de infraestructura de Wingest (detalle técnico, renombre parcial):**

- Paquete `shared/infrastructure/erp/wingest/families/` → `shared/infrastructure/erp/wingest/categories/`.
- `.../families/repository/WingestFamilyGateway.java` → `.../categories/repository/WingestCategoryGateway.java`
  (implementa `ErpCategoryGateway`).
- `.../families/entity/FamilyEntity.java` → `.../categories/entity/FamilyEntity.java`
  — **el nombre NO cambia**: mapea la tabla `familia` (`CODFAM`, `DES`, `DESADI`).
- `.../families/repository/FamilyJpaRepository.java` → `.../categories/repository/FamilyJpaRepository.java`
  — **el nombre NO cambia**: consulta la tabla `familia`.
- `.../families/mapper/FamilyEntityMapper.java` → `.../categories/mapper/FamilyEntityMapper.java`
  — **el nombre NO cambia**: mapea la entidad de la tabla `familia`; su salida cambia a
  `CategoryProjection`.

**`catalog/` — consumidor:**

- `catalog/infrastructure/erp/wingest/gateway/WingestCatalogGateway.java` — inyecta
  `CategoryCodeResolver` (campo y parámetro `categoryCodeResolver`).
- `catalog/src/test/.../WingestCatalogGatewayTest.java` y `WingestCatalogGatewayIT.java` —
  mocks, imports, `DisplayName`s y variables.

**Tests de `shared/`:**

- `shared/.../application/usecase/FamilyCodeResolverTest.java` → `CategoryCodeResolverTest.java`.
- `shared/.../infrastructure/config/FamiliesConfigurationSmokeTest.java` → `CategoriesConfigurationSmokeTest.java`.
- `shared/.../infrastructure/erp/wingest/families/repository/WingestFamilyGatewayTest.java`
  → `.../categories/repository/WingestCategoryGatewayTest.java`.
- `shared/.../infrastructure/erp/wingest/families/entity/FamilyEntityMother.java`
  → `.../categories/entity/FamilyEntityMother.java` (contenido sin cambios de vocabulario).

**Documentación:**

- Este feature document.
- `odd/README.md` — entrada en la sección `shared` con `status: in-progress`.

### Out

- **El nombre de `FamilyEntity`, `FamilyJpaRepository` y `FamilyEntityMapper`.** Mapean la
  tabla física `familia`: renombrarlos borraría la pista de a qué tabla apunta el
  adaptador. Es exactamente el detalle de Wingest que la feature preserva.
- **El nombre de la columna `CODFAM` en `articulo`** y su valor por defecto `'00001'`.
  `CODFAM` es una columna de Wingest; el código de categoría se persiste en ella porque
  Wingest no tiene columna de categoría (decisión 11 de `rf6-product-infrastructure`).
- **`catalog/domain/`**: el agregado `Product` ya habla de categoría (`product.category()`);
  no hay nada que renombrar.
- **`app/`**: `ErpBridgeApplication` escanea `com.digalco.erp.shared.infrastructure` en bloque
  (`@EntityScan`, `@EnableJpaRepositories`), así que el renombre de paquete no le afecta.
- **Reescribir documentos cerrados** (`odd/tasks/rf6-product-infrastructure.md`,
  `odd/tasks/customer-*.md`): son registro histórico. Esta feature es la referencia canónica
  del nombre.
- **ADR nuevo.** El renombre no introduce una decisión arquitectónica nueva: aplica ADR-005
  (capacidad compartida), ADR-008 (nombre de gateway), ADR-017 (lenguaje agnóstico de vendor)
  y ADR-023 (proyección como contrato de salida de la capacidad). Se documenta aquí, no en
  un ADR.
- **Cambios de comportamiento**: el valor del fallback, la query derivada, el mapeo de
  columnas y el flujo de `syncProduct` no cambian.

## Constraints

- **Java 25**: `export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`.
- **Sin Lombok.** Records para proyecciones; las entidades JPA conservan getters/setters.
- **Inyección por constructor**, sin `@Autowired` en campos.
- **Sin Javadoc**; sólo comentarios `//` que expliquen un *porqué* no evidente (AGENTS.md §3).
- **Sin commits**: el owner es el usuario (AGENTS.md §9). Nada se commitea sin autorización
  explícita.
- **Higiene de vocabulario**: tras la feature, `grep -rn "Famil" --include='*.java' shared/src catalog/src`
  sólo puede devolver coincidencias **dentro de la infraestructura de Wingest** (entidad,
  repositorio y mapper de la tabla `familia`) más el `import` de esa entidad en el IT de
  `catalog/`, que siembra la fila de `familia` a través del mapeo JPA real — nunca en
  `application/`, ni en los nombres de puerto, adaptador, configuración o proyección.
- **Skills aplicables y obligatorias**: `erp-gateway-naming` (§2, §3, §6), `clean-architecture`
  (ADR-023: la proyección es contrato de la capacidad), `tdd-strict`, `jpa-repository-conventions`.

## Design decisions

1. **La proyección pasa de volcado de columnas a contrato de dominio.**
   `CategoryProjection(code, name, description)` sustituye a `FamilyProjection(codfam, des, desadi)`.
   ADR-023 lo exige: una proyección es el **contrato de salida de la capacidad**, y un
   contrato no puede filtrar el nombre físico de una columna. `code` es el identificador de
   la categoría, `name` su nombre corto y `description` el texto largo contra el que se
   resuelve la coincidencia (`DESADI`).

2. **La entidad, el repositorio y el mapper conservan el nombre `Family*`.**
   Son la única representación del detalle de Wingest: la tabla `familia` con sus columnas
   `CODFAM`, `DES`, `DESADI`. Renombrarlos a `Category*` borraría la única señal en el
   código de que el adaptador apunta a una tabla llamada `familia` — y ese nombre es
   exactamente lo que un ERP nuevo (SQLpyme) no tendría. La frontera queda así explícita:
   `FamilyEntity` (Wingest) → `FamilyEntityMapper` → `CategoryProjection` (dominio).

3. **El paquete de infraestructura pasa de `families/` a `categories/`.**
   La skill `erp-gateway-naming` §3 establece que la **capacidad es también el nombre del
   paquete** en disco (`<capability>/`), y la §4 añade que la carpeta puede conservar
   nombres legacy mientras que **la clase es lo que ve el lector**. El adaptador
   `WingestCategoryGateway` implementa `ErpCategoryGateway`: su capacidad es `Category`, y
   por tanto su paquete es `categories/`. El residual `Family*` dentro del paquete es
   detalle de vendor, no vocabulario de dominio.

4. **El adaptador se llama `WingestCategoryGateway`, no `WingestCategoryAdapter`.**
   La skill `erp-gateway-naming` §2 prohíbe explícitamente el sufijo `Adapter` (*"Adapter is
   the generic role of every port impl; using it adds no signal"*) y fija el patrón
   `<Vendor><Capability>Gateway`. `WingestCategoryGateway implements ErpCategoryGateway`
   cumple la convención de ADR-008.

5. **El puerto conserva el método `findByCategoryText(String)`.**
   No cambia de nombre: ya era lenguaje de categoría. Renombrarlo sería ruido en el diff y
   no aporta señal.

6. **La constante pasa a `DEFAULT_CATEGORY_CODE`; el valor `'00001'` no cambia.**
   Es el código de categoría por defecto de Wingest. Cambiar el valor es una decisión de
   negocio, no de vocabulario.

7. **El resolver sigue siendo un resolver, no un caso de uso con `Result`.**
   `CategoryCodeResolver` mantiene la semántica de `rf6-product-infrastructure` (decisión 2):
   el consumidor no distingue "no existe la categoría" — la especificación dice que se usa el
   código por defecto. Devolver siempre un código es el contrato correcto; un `NotFound` sería
   un error que nadie quiere propagar.

8. **El resolver sigue viviendo en `shared/application/usecase/`, no en `catalog/`.**
   Es una capacidad compartida (ADR-005): cualquier módulo futuro que necesite el código de
   categoría obtiene el mismo default. `catalog/` consume el resolver y no conoce el literal.

9. **Los documentos cerrados no se reescriben.**
   `odd/tasks/rf6-product-infrastructure.md` describe la capacidad con el vocabulario
   anterior. Es un registro histórico de una feature cerrada (`closed` = implementada y
   testeada); reescribirlo invalidaría su evidencia. Esta feature document es la referencia
   canónica del nombre a partir de ahora, y el índice `odd/README.md` apunta a ella.

## Task checklist

- [x] **T1** — Feature document + entrada en `odd/README.md` (sección `shared`, `status: in-progress`).
- [x] **T2** — `shared/application/`: `CategoryProjection`, `ErpCategoryGateway`, `CategoryCodeResolver`, `CategoriesConfiguration`.
- [x] **T3** — `shared/infrastructure/`: paquete `wingest/categories/`, `WingestCategoryGateway`, `FamilyEntity`/`FamilyJpaRepository`/`FamilyEntityMapper` reubicados (nombres intactos).
- [x] **T4** — `shared/`: tests renombrados y actualizados (`CategoryCodeResolverTest`, `CategoriesConfigurationSmokeTest`, `WingestCategoryGatewayTest`, `FamilyEntityMother` reubicada).
- [x] **T5** — `catalog/`: `WingestCatalogGateway` consume `CategoryCodeResolver`; tests (`Test` + `IT`) actualizados.
- [x] **T6** — Verificación: `./mvnw clean verify` del reactor completo en verde + greps de higiene de vocabulario.
- [x] **T7** — Cierre: evidencia registrada en este documento, `status: closed` y entrada de `odd/README.md` a `closed`.
- [ ] **T8** — Commit de work unit: **pendiente de autorización explícita del owner** (AGENTS.md §9). No bloquea el cierre: el commit no forma parte de la implementación, y el candidato de revisión nativa es precisamente ese commit.

## TDD mode

**No aplicable (refactor puro de vocabulario).** No hay comportamiento nuevo: el mismo
contrato con nombres nuevos. El criterio de verificación es la **equivalencia observable**:

- Los tests existentes **se renombran y se actualizan**, no se reescriben: sus aserciones
  (hit → `'00007'`, miss → `'00001'`, blank → `'00001'`, `null` → `'00001'`, excepción de
  persistencia propagada) deben seguir describiendo exactamente el mismo comportamiento.
- El RED de esta feature es el **fallo de compilación** por referencias a los nombres
  antiguos: es la señal de que el barrido de referencias está incompleto. No se exige un
  test rojo por aserción porque no hay aserción nueva.
- La equivalencia se prueba con el **reactor completo** (`./mvnw clean verify`, ITs contra
  SQL Server real incluidos): si algún nombre quedó colgando, el módulo que lo consume no
  compila; si algún mock quedó sin actualizar, el test falla.

## Acceptance criteria

- `./mvnw clean verify` (reactor completo: `shared`, `customer`, `provider`, `catalog`, `app`)
  → BUILD SUCCESS, 0 fallos, 0 errores, ITs incluidos.
- `grep -rn "Family\|Families" --include='*.java' shared/src/main/java/com/digalco/erp/shared/application`
  → vacío.
- `grep -rn "Family\|Families" --include='*.java' catalog/src` → sólo el `import` de
  `com.digalco.erp.shared.infrastructure.erp.wingest.categories.entity.FamilyEntity` en
  `WingestCatalogGatewayIT` (siembra de la fila de la tabla `familia` a través del mapeo JPA);
  `catalog/src/main` → vacío.
- `grep -rn "Family" --include='*.java' shared/src/main/java/com/digalco/erp/shared/infrastructure`
  → sólo `FamilyEntity`, `FamilyJpaRepository`, `FamilyEntityMapper` (detalle de Wingest).
- `grep -rn "familia" --include='*.java' shared/src catalog/src` → sólo `@Table(name = "familia")`
  y las columnas `CODFAM`/`DES`/`DESADI` mapeadas.
- `grep -rn "codfam\|desadi" --include='*.java' shared/src/main/java/com/digalco/erp/shared/application`
  → vacío (los nombres de columna no cruzan a la capa de aplicación).
- `grep -rn "FamilyProjection\|ErpFamilyGateway\|FamilyCodeResolver\|FamiliesConfiguration\|WingestFamilyGateway"`
  → vacío en todo el repo (código, tests y documentación activa).
- `grep -rn "lombok\|@Data\|@Builder" shared/src catalog/src` → vacío (sólo `@DataJpaTest`).
- `grep -rn '/\*\*' shared/src/main/java/com/digalco/erp/shared/application shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/categories catalog/src/main/java/com/digalco/erp/catalog/infrastructure`
  → vacío (sin Javadoc).
- El fallback sigue siendo `'00001'` y la query derivada sigue siendo
  `findFirstByDesadiContainingOrderByCodfamAsc` (sin `@Query`, sin SQL nativo).
- `ApplicationLayerDependencyTest` de `shared` y `catalog` en verde.

## Verification evidence

Ejecutado con `JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`
(Java 25.0.2) y Docker activo (Testcontainers: SQL Server real).

| Comando | Resultado observado |
|---|---|
| `./mvnw clean verify` (reactor completo: 9 módulos) | **BUILD SUCCESS** — 49,4 s; `test-support` SUCCESS, `shared` SUCCESS (11,5 s), `customer` SUCCESS (13,0 s), `provider` SUCCESS (12,0 s), `catalog` SUCCESS (8,6 s), `sales` SUCCESS, `purchasing` SUCCESS, `app` SUCCESS (1,8 s) |

Totales de tests del reactor (`Failures: 0, Errors: 0` en todos los módulos):

| Módulo | Tests | Errores |
|---|---|---|
| `test-support` | 21 | 0 |
| `shared` | 715 | 0 |
| `customer` (unit) | 584 | 0 |
| `customer` (IT) | 15 | 0 |
| `provider` (unit) | 486 | 0 |
| `provider` (IT) | 32 | 0 |
| `catalog` (unit) | 103 | 0 |
| `catalog` (IT) | 5 | 0 |
| `app` | 15 (1 skipped) | 0 |

Greps de higiene de vocabulario (acceptance criteria):

| Grep | Resultado observado |
|---|---|
| `Family\|Families` en `shared/.../shared/application` | **vacío** |
| `Family\|Families` en `catalog/src` | 2 coincidencias, ambas en `WingestCatalogGatewayIT`: el `import` de `...categories.entity.FamilyEntity` y su uso para sembrar la fila de la tabla `familia` a través del mapeo JPA. `catalog/src/main` → **vacío** |
| `Family` en `shared/.../shared/infrastructure` | 15 coincidencias, todas en `FamilyEntity`, `FamilyJpaRepository`, `FamilyEntityMapper` y las referencias a ellos desde `WingestCategoryGateway` |
| `codfam\|desadi` en `shared/.../shared/application` | **vacío** (los nombres de columna no cruzan a la capa de aplicación) |
| `FamilyProjection\|ErpFamilyGateway\|FamilyCodeResolver\|FamiliesConfiguration\|WingestFamilyGateway` (repo, `.java` + `.md`) | sólo `odd/tasks/rf6-product-infrastructure.md` (documento cerrado, registro histórico) y este documento. **Cero coincidencias en código** |

Greps adicionales: sin `/**` (Javadoc) ni `lombok`/`@Data`/`@Builder` en las superficies
tocadas; `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")` intacto en
`WingestCategoryGateway`; la query derivada `findFirstByDesadiContainingOrderByCodfamAsc`
**verbatim**; `ApplicationLayerDependencyTest` de `shared` y `catalog` en verde.

### Desviaciones del plan

1. **La siembra del IT de `catalog` se mantiene con la entidad, no con SQL nativo.**
   El worker delegado sustituyó `em.persistAndFlush(new FamilyEntity())` por un
   `INSERT` nativo para que el grep de `catalog/src` quedase completamente vacío. Se
   **revirtió** por el owner de la feature: (a) el criterio original era demasiado
   estricto — el enunciado de la feature autoriza explícitamente el término `familia`
   como detalle de infraestructura de Wingest (tabla y columnas), y el IT siembra
   precisamente esa tabla; (b) sembrar con SQL nativo a mano salta el mapeo JPA que el
   IT debe ejercitar y mete SQLcrafted en un test. El criterio de aceptación se ajustó
   en consecuencia (§ "Acceptance criteria"), no el código.
2. **El paquete `wingest/families/` se renombró a `wingest/categories/`, pero
   `FamilyEntity`, `FamilyJpaRepository` y `FamilyEntityMapper` conservan el nombre**
   (decisión 2). Es el residual deliberado: son el detalle de Wingest (tabla `familia`).
3. **Los documentos cerrados no se reescribieron.** `odd/tasks/rf6-product-infrastructure.md`
   sigue nombrando las clases antiguas: es el registro histórico de una feature `closed`
   (implementada y testeada) y su evidencia no debe invalidarse. Este documento pasa a
   ser la referencia canónica del nombre.

### Nota sobre TDD

Al ser un renombre puro, el "RED" es el **fallo de compilación** por referencias
pendientes a los nombres antiguos, no un fallo de aserción. La equivalencia observable se
demuestra con el reactor completo en verde: las mismas aserciones (hit → `'00007'`, miss →
`'00001'`, blank → `'00001'`, `null` → `'00001'`, `DataAccessException` propagada) siguen
pasando con el mismo número de tests por clase.

## Next step

1. Owner: autorizar el commit de work unit (T8). Nada se commitea sin autorización explícita
   (AGENTS.md §9).
2. Con el commit hecho, el candidato de revisión nativa es ese commit: `gentle-ai review assess`
   sobre el rango commiteado y, si `review_due`, el ciclo nativo (RDD está `on`).
3. Owner (opcional): swept del vocabulario `family` en `docs/architecture/adr/` — los ADRs son
   documentos canónicos históricos y esta feature no los reescribe; si el owner quiere que
   ADR-005/ADR-008/ADR-023 referencien el nombre nuevo, es un trabajo documental aparte.

## Relevant files

- `shared/src/main/java/com/digalco/erp/shared/application/ports/ErpPostalCodeGateway.java` — el análogo de la capacidad compartida renombrada.
- `shared/src/main/java/com/digalco/erp/shared/application/projection/PostalCodeProjection.java` — el análogo de la proyección (nombres de dominio, no de columna).
- `shared/src/main/java/com/digalco/erp/shared/application/usecase/PostalCodeProjectionResolver.java` — el patrón del resolver con default.
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/config/SharedConfiguration.java` — la clase de configuración que **no** debe tocar el bean de categorías (decisión 18 de `rf6-product-infrastructure`).
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/paymentmethods/` — el esqueleto de adaptador (`<Vendor><Capability>Gateway` + entidad + mapper + repositorio) a imitar.
- `catalog/src/main/java/com/digalco/erp/catalog/infrastructure/erp/wingest/gateway/WingestCatalogGateway.java` — el consumidor del resolver.
- `catalog/src/main/java/com/digalco/erp/catalog/domain/entities/Product.java` — el agregado que ya habla de categoría (`product.category()`).
- `skills/erp-gateway-naming/SKILL.md` — la convención de nombres que este renombre aplica.
- `docs/architecture/adr/ADR-023-reference-data-projections-in-application-layer.md` — por qué la proyección no puede filtrar nombres de columna.
