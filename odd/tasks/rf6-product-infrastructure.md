---
id: rf6-product-infrastructure
module: catalog
title: "Capa de infraestructura de RF-6: entidad JPA de articulo, resolucion de familias en shared y adaptador Wingest de productos"
status: closed
updated: 2026-10-26
rf: RF-6
---

# Feature: rf6-product-infrastructure

## Objective

Implementar la **capa de infraestructura** del módulo `catalog/` para RF-6 (sincronización
de productos) y la **capacidad de resolución de familias** en `shared/`:

- Entidad JPA `articulo` (`CODFAM`, `CODART`, `DES`, `COMENTAR`, `COMENTAR2`, `DIASGAR`,
  `OBSOLETO`, `EANCONTEN`, `SER`, `MATPRIM`).
- Mapper dominio → entidad (truncado de `DES`, banderas `SER`/`MATPRIM`, `DIASGAR`,
  `EANCONTEN`, `OBSOLETO`, `COMENTAR`/`COMENTAR2`).
- Capacidad nueva en `shared/`: búsqueda del código de familia (`familia.CODFAM`) a partir
  del texto de categoría (`familia.DESADI`), con fallback por defecto `'00001'`.
- Adaptador `WingestCatalogGateway` que implementa el puerto `ErpCatalogGateway` con
  UPSERT por clave natural (`CODART`), recarga posterior y propagación de
  `TechnicalError.PersistenceFailure`.
- Tests unitarios e integración (SQL Server real vía Testcontainers) de las tres piezas.

**Fuera de alcance:** controller y contrato Swagger de `catalog/`, `ResultMapper` de `app/`,
RF-6b (validación de borrado) y RF-6c (borrado), y el mapeo de `serialTracked` a Wingest
(sin columna en `articulo`; se mantiene el valor por defecto de base de datos).

## Problem

`catalog/` tiene el dominio (`rf6-product-domain`) y la capa de aplicación
(`rf6-product-application`) cerrados, pero **cero infraestructura**: los paquetes
`infrastructure/erp/wingest/{entity,mapper,repository,adapter}/` están vacíos (sólo
`.gitkeep`) y el puerto `ErpCatalogGateway` no tiene implementación. El caso de uso
`SyncProductUseCaseImpl` ya invoca `gateway.syncProduct(product)`, de modo que hoy el
módulo no arranca con un adaptador real.

Además, RF-6 necesita escribir `CODFAM` (código de familia) en `articulo`, y ese código
**no viaja en el contrato de Datom**: Datom manda el texto de categoría y el bridge debe
resolverlo contra la tabla `familia` del ERP Externo. Hoy `shared/` no tiene ninguna
capacidad de familias (`grep -rn "familia" shared/ docs/ odd/` → vacío), así que sin esta
feature el mapeo de `CODFAM` sería un literal mágico en el mapper.

El riesgo principal de este trabajo no es escribir el código: es **no parecerse** a
`customer/` y `provider/`. Si la entidad, el mapper o el adaptador de `catalog/` usan
otros nombres, otras convenciones de columna o un otro contrato de `Result`, cada
consumidor futuro tendrá que recordar tres convenciones distintas en lugar de una.

## Scope

### In

**`shared/` — capacidad de resolución de familias (nueva):**

- `shared/application/projection/FamilyProjection.java` — record `(codfam, des, desadi)`.
- `shared/application/ports/ErpFamilyGateway.java` — `Optional<FamilyProjection> findByCategoryText(String)`.
- `shared/application/usecase/FamilyCodeResolver.java` — servicio de aplicación que
  devuelve el código de familia y aplica el fallback `'00001'`.
- `shared/infrastructure/erp/wingest/families/entity/FamilyEntity.java` — `@Table(name = "familia")`.
- `shared/infrastructure/erp/wingest/families/mapper/FamilyEntityMapper.java` — entidad → proyección.
- `shared/infrastructure/erp/wingest/families/repository/FamilyJpaRepository.java` — `JpaRepository<FamilyEntity, String>`.
- `shared/infrastructure/erp/wingest/families/repository/WingestFamilyGateway.java` — adaptador `@ConditionalOnProperty("erp.adapter", "wingest")`.
- `shared/infrastructure/config/FamiliesConfiguration.java` — bean `familyCodeResolver` (clase de configuración **propia de la capacidad**, no `SharedConfiguration`: ver decisión 18).
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/config/FamiliesConfigurationSmokeTest.java` — smoke test del cableado.

**`catalog/` — infraestructura de producto:**

- `catalog/infrastructure/erp/wingest/entity/ProductEntity.java` — `@Table(name = "articulo")`.
- `catalog/infrastructure/erp/wingest/mapper/ProductEntityMapper.java` — `toEntity` / `toDomain`.
- `catalog/infrastructure/erp/wingest/mapper/ProductTypeFlagsTranslator.java` — `SER` / `MATPRIM` por `ProductType`.
- `catalog/infrastructure/erp/wingest/repository/WingestProductJpaRepository.java` — `JpaRepository<ProductEntity, String>`.
- `catalog/infrastructure/erp/wingest/gateway/WingestCatalogGateway.java` — implementa `ErpCatalogGateway`.
- `catalog/infrastructure/config/CatalogConfiguration.java` — bean `syncProductUseCase`.
- `app/src/main/java/com/digalco/erp/app/ErpBridgeApplication.java` — `@EntityScan` y `@EnableJpaRepositories` extendidos con los paquetes de `catalog` (ver decisión 19).

**Tests:**

- `shared/.../application/usecase/FamilyCodeResolverTest.java` — hit, miss → `'00001'`, blank → `'00001'`.
- `shared/.../infrastructure/erp/wingest/families/repository/WingestFamilyGatewayTest.java` — delegación al repositorio y propagación de `DataAccessException`.
- `shared/.../infrastructure/erp/wingest/families/entity/FamilyEntityMother.java` — mother de la entidad.
- `catalog/.../infrastructure/erp/wingest/mapper/ProductEntityMapperTest.java` — truncado de `DES`, `SER`/`MATPRIM`, `DIASGAR`, `OBSOLETO`, `EANCONTEN`, `COMENTAR`/`COMENTAR2`.
- `catalog/.../infrastructure/erp/wingest/mapper/ProductTypeFlagsTranslatorTest.java` — los 10 tipos.
- `catalog/.../infrastructure/erp/wingest/gateway/WingestCatalogGatewayTest.java` — Ok, error de persistencia, consulta al resolver de familias.
- `catalog/.../infrastructure/erp/wingest/gateway/WingestCatalogGatewayIT.java` — inserción, actualización y valores de columna contra SQL Server real.
- `catalog/.../infrastructure/erp/wingest/testutil/ProductMother.java` — mother del agregado.

### Out

- Controller de `catalog/`, anotaciones Swagger y `ResultMapper` de `app/`.
- RF-6b (validación de borrado) y RF-6c (borrado): otro puerto y otro caso de uso.
- Mapeo de `serialTracked` a Wingest: `articulo` no tiene columna para él.
- Modificación del puerto `ErpCatalogGateway` (ya cerrado en `rf6-product-application`).
- Mapeo de `category` a una columna de `articulo`: la categoría se persiste **derivada**
  como `CODFAM` (código de familia).
- Reestructuración del paquete `.../wingest/adapter/` → `.../wingest/gateway/` que aún
  arrastra `customer/` (fuera del alcance de esta feature).

## Constraints

- **Java 25**: `export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`.
- **Sin Lombok.** Records para DTOs y proyecciones; clases con getters/setters para las
  entidades JPA (convención del repositorio: `PaymentMethodsEntity`, `ProviderEntity`).
- **Inyección por constructor**, sin `@Autowired` en campos.
- **Errores esperados con `Result<T, E>`**; excepciones sólo para lo inesperado.
- **El VO posee su invariante**: ni el mapper ni el adaptador validan VOs de negocio.
- **Sin Javadoc**; sólo comentarios `//` que expliquen un *porqué* no evidente (AGENTS.md §3).
- **TDD estricto**: test rojo (por aserción, no por error de compilación) antes del código de
  producción; las firmas públicas se crean antes del primer test rojo.
- **Sin commits**: el owner es el usuario (AGENTS.md §9). Nada se commitea sin
  autorización explícita.
- **Skills aplicables y obligatorias**: `clean-architecture`, `truncation-policy`,
  `erp-gateway-naming`, `jpa-repository-conventions`, `vo-construction`, `tdd-strict`.

## Design decisions

1. **La familia se resuelve en el adaptador, no en el caso de uso.**
   `customer/` y `provider/` resuelven la referencia cruzada (código postal, forma de pago)
   **en el caso de uso** y pasan la proyección al puerto. Aquí el puerto
   `ErpCatalogGateway.syncProduct(Product)` ya está cerrado y **no admite una proyección
   adicional** (`rf6-product-application`, decisiones de diseño 2 y 8). Además, `CODFAM` es
   un detalle de almacenamiento de `articulo`: el dominio transporta el **texto** de
   categoría y el bridge lo deriva a código. Romper el puerto reabrió una feature cerrada
   sin ganancia.

2. **La capacidad de familias expone un código, no un `Result` de error.**
   `LocatePaymentMethodUseCase` devuelve `Result<…, NotFound>` porque su consumidor
   (cliente) distingue "no existe la forma de pago" de "existe". El consumidor de familias
   **no** distingue: la especificación dice explícitamente que ante ausencia se usa el
   código por defecto `'00001'`. Por eso el servicio es un **resolver**
   (`FamilyCodeResolver`, análogo a `PostalCodeProjectionResolver`) que devuelve siempre un
   código y aplica el default. Un `NotFound` sería un error que nunca se quiere propagar.

3. **El fallback `'00001'` vive en `shared/`, no en `catalog/`.**
   Es política de la capacidad de referencia: cualquier módulo futuro que necesite `CODFAM`
   obtiene el mismo default. `catalog/` consume el resolver y no conoce el literal.

4. **La coincidencia con `DESADI` es por contención (`LIKE`), no por igualdad.**
   `DESADI` es `text` en el esquema real de Wingest. Verificado empíricamente contra
   SQL Server 2022: `WHERE desadi LIKE ?` **funciona** (y es case-insensitive con la
   colación por defecto), mientras que `WHERE desadi = ?` falla con
   *Msg 402 — The data types text and varchar are incompatible in the equal to operator* y
   `upper(desadi) LIKE …` falla con *Msg 8116 — Argument data type text is invalid for
   argument 1 of upper function*. Esto **descarta** la query derivada
   `…ContainingIgnoreCase` (genera `upper(...)`), y obliga a usar `Containing` (case
   sensible en el SQL, case-insensitive en la práctica por la colación CI).
   La coincidencia por contención es además la que da sentido a `DESADI` (`text` con
   descripciones largas frente a `DES char(30)`).

5. **La consulta es una query derivada de Spring Data, no SQL nativo.**
   El repositorio no tiene ni una sola query nativa (`grep -rn "nativeQuery" --include="*.java" .`
   → vacío) y la invariante REQ-PML-9 exige que el adaptador sea **delegación pura** al
   traductor de queries derivadas, nunca compositor de fragmentos SQL. La query derivada
   `findFirstByDesadiContainingOrderByCodfamAsc` produce `like ? escape '\'` con el patrón
   `%valor%`, que es exactamente lo que SQL Server acepta sobre una columna `text`.

6. **El nombre de la tabla es `articulo` sin `schema =`.**
   Ninguna entidad del repositorio declara `schema` (`@Table(name = "forpag")`,
   `@Table(name = "proveedo")`, `@Table(name = "clientes")`). El `COPEUR02.dbo` es el
   esquema por defecto de la conexión al ERP Externo; declararlo en la entidad ataría el
   modelo a un vendor cuando el proyecto ya tiene la regla de que sólo el **adaptador**
   conoce al vendor (ADR-017).

7. **`CODART`, `DES` y `CODFAM` usan `TrimmedStringConverter`.**
   Son columnas `char(n)` y SQL Server las rellena con espacios. El conversor
   (canónico en `shared/infrastructure/erp/wingest/converter/`) recorta en lectura y en
   escritura, de modo que el `ProductSku` rehidratado no lleva relleno. Es la convención
   que ya usan las columnas `char` de `customer/` y `provider/`.

8. **`DES` se trunca en el mapper, con la constante allí.**
   `DES` es un campo **derivado** (nombre de producto, sólo se muestra): si excede el
   `char(100)` del ERP se trunca en silencio. Constante `DES_MAX = 100` en
   `ProductEntityMapper` (que espeja el `@Column(length = 100)` de la entidad) y truncado
   con `MappingUtils.truncate` (ADR-021, sin reimplementar la utilidad). `catalog/` no
   tiene ningún campo *round-trip* (skill `truncation-policy` §5): los productos no son
   sujetos de documentos fiscales, así que no hay ruta de 422.

9. **`COMENTAR` / `COMENTAR2` se escriben siempre (cadena vacía si el dominio es `null`).**
   Son `varchar(MAX)`: `null` y `""` son equivalentes para el ERP, pero escribir siempre
   una cadena evita que Hibernate omita la columna en el `UPDATE` (lo que dejaría el
   valor anterior de la fila) y hace el comportamiento explícito y testeable.

10. **`SER` / `MATPRIM` se derivan del `ProductType` en un traductor dedicado.**
    La clasificación servicio/físico es conocimiento de las **columnas de Wingest**, no del
    dominio: por eso vive en `ProductTypeFlagsTranslator` (infrastructure) y no como
    método del enum `ProductType` (domain). El `switch` es **exhaustivo** sobre los 10
    valores del enum: añadir un tipo nuevo rompe la compilación hasta que se decide si es
    servicio o producto físico.

11. **`serialTracked`, `category` y `type` no se persisten; el dominio rehidratado los
    toma de la entrada.**
    `articulo` no tiene columna para `serialTracked`; la categoría se persiste **derivada**
    como `CODFAM` (el texto no se guarda) y `SER`/`MATPRIM` no distinguen entre
    `CATALOGO`, `ESCAPARATE`, `PAVA` y `PROST`, así que el `ProductType` no es recuperable
    desde la fila. El mapper `toDomain` recibe por tanto la entidad recargada (campos
    persistidos) **y** el producto de entrada (campos no persistidos), con un comentario
    que lo explica.

12. **Recarga tras el UPSERT, con `orElseThrow`.**
    Patrón obligatorio de ADR-007 §3.8 / ADR-012 y de la skill `jpa-repository-conventions`
    (diagnósticos 3 y 4): `save(entity)` → `findById(codart)` → proyectar **la entidad
    recargada**. Una fila ausente tras el UPSERT es un bug, nunca un `Optional.empty()`
    silencioso.

13. **El UPSERT es `JpaRepository.save(entity)`, sin `existsById` ni query nativa.**
    `CODART` es la clave natural no nula (ADR-012): `save()` delega en `merge()`, que hace
    UPDATE si la fila existe e INSERT si no. Sin `@Version`, sin `@Lock`
    (invariante de llamador único, ADR-001 §2.2).

14. **Sólo se mapean las columnas especificadas.**
    "El resto de columnas de `articulo` mantiene sus valores por defecto de base de datos":
    la entidad mapea únicamente las columnas listadas, de modo que el `INSERT` no las
    menciona (tomarán el `DEFAULT` del DDL) y el `UPDATE` sólo toca las columnas mapeadas
    (el resto conserva su valor). Ninguna columna `NOT NULL` del DDL real puede quedarse
    sin valor por esto: la tabla real define sus propios defaults.

15. **El nombre del adaptador es `WingestCatalogGateway`, no `WingestCatalogAdapter`.**
    La skill `erp-gateway-naming` prohíbe el sufijo `Adapter` y exige que el adaptador
    sea `<Vendor><Capability>Gateway` reflejando la capacidad del puerto
    (`ErpCatalogGateway` → `WingestCatalogGateway`). El paquete sigue la ruta de
    `provider/` (`.../wingest/gateway/`).

16. **El estado de `ErpCatalogGateway` no cambia.**
    Se conserva `syncProduct(Product) -> Result<Product, TechnicalError>`. El adaptador
    devuelve el producto **persistido** (recargado), no la entrada.

17. **`CatalogConfiguration` cablea el caso de uso.**
    `SyncProductUseCaseImpl` no es un `@Component`; sin un `@Bean` explícito el módulo no
    tiene caso de uso. Se replica el patrón de `ProviderConfiguration`:
    `@Configuration @ConditionalOnBean(ErpCatalogGateway.class)`.

18. **La capacidad de familias tiene su propia clase de configuración
    (`FamiliesConfiguration`), no un bean en `SharedConfiguration`.**
    `SharedConfiguration` la importan los slices que sólo necesitan las capacidades de
    código postal y forma de pago (el IT de `customer`, el IT de `provider`, el smoke test
    de `shared`). Declarar ahí el bean `familyCodeResolver` con un `ErpFamilyGateway`
    obligatorio convierte **cada capacidad nueva** en una dependencia obligatoria de
    **todos** esos slices: al probarlo, el IT de `customer` dejó de arrancar
    (*No qualifying bean of type ErpFamilyGateway available*). Con una clase por
    capacidad, un slice importa sólo lo que usa y el fallo sigue siendo *fail-fast* en
    el punto de uso. Precedente: `WingestPostalCodeLookupConfiguration` ya aísla la
    capacidad de códigos postales en su propio paquete.

19. **`app/` debe escanear la entidad y el repositorio de `catalog`.**
    `ErpBridgeApplication` declara `@EntityScan` y `@EnableJpaRepositories` con paquetes
    explícitos por módulo. Sin añadir `catalog.infrastructure.erp.wingest.{entity,repository}`,
    el bean `WingestCatalogGateway` no puede construirse en la aplicación real
    (*Not a managed type: ProductEntity*). La extensión es parte del trabajo: el
    adaptador no es desplegable sin ella.

20. **La recarga tras el UPSERT usa la clave que el mapper escribió.**
    `CODART` es `char(20)` y no puede llevar el conversor de recorte (decisión 21), así que
    el mapper recorta el valor. Si la recarga buscase por el valor del dominio sin
    recortar, la clave de lectura y la de escritura podrían diferir y la recarga fallaría
    con `IllegalStateException`. La recarga usa por tanto `entity.getCodart()` — la misma
    cadena que se persistió — y no `product.sku().value()`.

21. **`CODART` no puede llevar `@Convert(TrimmedStringConverter.class)`.**
    Hibernate 7 (Spring Boot 4.1) rechaza un `AttributeConverter` sobre el atributo `@Id`
    (*'AttributeConverter' not allowed for attribute 'codart' annotated '@Id'*). El
    recorte del relleno `char(N)` de la clave natural lo hace el mapper, en `toEntity` y en
    `toDomain`. `DES` y `CODFAM` —que no son clave— sí conservan el conversor.

22. **`WingestCatalogGateway` no es `final`.**
    El proxy CGLIB de `@Transactional` no puede heredar de una clase final
    (*Cannot subclass final class*). `WingestProviderGateway` —la referencia— tampoco es
    final por el mismo motivo.

## Task checklist

- [x] **T1** — Feature document + índice ODD (`odd/README.md`, sección `catalog`).
- [x] **T2** — `shared/`: `FamilyProjection`, `ErpFamilyGateway`, `FamilyCodeResolver`.
- [x] **T3** — `shared/`: `FamilyEntity`, `FamilyEntityMapper`, `FamilyJpaRepository`, `WingestFamilyGateway` + bean en `FamiliesConfiguration` (no en `SharedConfiguration`, ver decisión 18).
- [x] **T4** — `shared/`: tests de `FamilyCodeResolver` y `WingestFamilyGateway` (+ `FamilyEntityMother`).
- [x] **T5** — `catalog/`: `ProductEntity` + `WingestProductJpaRepository`.
- [x] **T6** — `catalog/`: `ProductTypeFlagsTranslator` + `ProductEntityMapper`.
- [x] **T7** — `catalog/`: `WingestCatalogGateway` + `CatalogConfiguration`.
- [x] **T8** — `catalog/`: tests unitarios del mapper, del traductor y del adaptador (+ `ProductMother`).
- [x] **T9** — `catalog/`: `WingestCatalogGatewayIT` (inserción, actualización, fallback de familia) contra SQL Server real.
- [x] **T10** — Verificación: `./mvnw verify` (reactor completo) en verde + greps de pureza.
- [x] **T11** — Revisión nativa RDD: ciclo abierto hasta el gate de consentimiento `consent/v3`;
  no presentable de forma nativa en este runtime (sin herramienta `question`), sin conceder ni
  denegar nada (ver "Native review" abajo). El candidato **no está revisado**.
- [x] **T12** — Commit de work unit: cerrado por decisión del owner **sin** commit; los ficheros
  quedan en el working tree (19 ficheros nuevos + `app/.../ErpBridgeApplication.java` y
  `odd/README.md` modificados), pendientes de un commit propio del owner (AGENTS.md §9).

## TDD mode

**Aplicable (estricto).** Todos los comportamientos nuevos son verificables: resolución de
familia (hit / miss / fallback), truncado de `DES`, banderas por tipo, UPSERT y propagación
de error.

Secuencia por unidad:

1. Se crean primero las **firmas públicas** de producción (entidad, mapper, repositorio,
   gateway, resolver) con el cuerpo vacío o sin la lógica, para que la primera compilación
   del test no rompa y el rojo sea **por aserción**, no por error de compilación (mismo
   criterio que `rf6-product-domain` y `rf6-product-application`).
2. Test rojo observado (fallo de aserción).
3. Implementación mínima → verde.
4. Refactor con los tests en verde.

## Acceptance criteria

- `./mvnw -pl shared,catalog verify` → 0 fallos, 0 errores.
- `grep -rn 'org.springframework\|jakarta.persistence' catalog/src/main/java/com/digalco/erp/catalog/application` → vacío (ya cumplido; no se toca `application/`).
- `grep -rn 'infrastructure' catalog/src/main/java/com/digalco/erp/catalog/application` → vacío.
- `grep -rn 'lombok\|@Data\|@Builder' catalog/src shared/src` → vacío.
- `grep -rn '/\*\*' catalog/src/main/java/com/digalco/erp/catalog/infrastructure shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/families` → vacío (sin Javadoc).
- `grep -rn '@Version\|@Lock\|@PersistenceContext\|existsById\|nativeQuery' catalog/src/main shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/families` → vacío.
- `grep -rn '@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")' shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/families catalog/src/main/java/com/digalco/erp/catalog/infrastructure` → 2 ocurrencias (una por adaptador).
- La entidad mapea **exactamente** las 10 columnas especificadas; ninguna más.
- `DES` truncado a 100 caracteres en el mapper; `DES_MAX` declarado en el mapper.
- `SER`/`MATPRIM` correctos para los 10 valores de `ProductType`.
- `CODFAM` = código resuelto cuando hay coincidencia; `'00001'` cuando no la hay.
- El adaptador devuelve `Result.Error(TechnicalError.PersistenceFailure)` ante
  `DataAccessException` y `Result.Ok` con el producto recargado en el camino feliz.
- Guard de arquitectura `ApplicationLayerDependencyTest` de `catalog` en verde.

## Verification evidence

Ejecutado con `JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`
(Java 25) sobre el commit de trabajo sin commitear.

| Comando | Resultado observado |
|---|---|
| `./mvnw -pl shared,catalog -am install -DskipTests` | BUILD SUCCESS (Shared 0.2s, Catalog 1.2s) |
| `./mvnw -pl shared test` | Tests run: **713**, Failures: 0, Errors: 0 — BUILD SUCCESS |
| `./mvnw -pl catalog test` | Tests run: **90**, Failures: 0, Errors: 0 — BUILD SUCCESS |
| `./mvnw -pl catalog verify` | unit 90 + IT **5** (`WingestCatalogGatewayIT`, SQL Server real), Failures: 0, Errors: 0 — BUILD SUCCESS |
| `./mvnw install -DskipTests` (reactor completo) | BUILD SUCCESS |
| `./mvnw verify` (reactor completo: shared, customer, provider, catalog, app) | **BUILD SUCCESS** — Shared 8.6s, Customer 10.2s, Provider 10.1s, Catalog 5.2s, App 1.4s; 0 fallos, 0 errores en todo el reactor (ITs incluidos, SQL Server real) |

> El `verify` del reactor completo es el que destapa lo que la verificación por módulo no
> ve: el IT de `customer` importa `SharedConfiguration` y, con el bean de familias en esa
> clase, su contexto dejaba de arrancar. La corrección (decisión 18: `FamiliesConfiguration`
> propia) está verificada por el reactor completo en verde.

Greps de pureza (acceptance criteria):

| Grep | Resultado |
|---|---|
| `org.springframework\|jakarta.persistence` en `catalog/.../application` | vacío |
| `infrastructure` en `catalog/.../application` | vacío |
| `lombok\|@Data\|@Builder` en `catalog/src` y `shared/src` | sólo `@DataJpaTest` (falso positivo del patrón; `import lombok` → vacío) |
| `/**` en `catalog/.../infrastructure` y `shared/.../wingest/families` | vacío |
| `@Version\|@Lock\|@PersistenceContext\|existsById\|nativeQuery` | vacío |
| `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")` | **2** ocurrencias (una por adaptador) |

Evidencia TDD (RED observado antes de la implementación):

| Unidad | RED observado | GREEN |
|---|---|---|
| `FamilyCodeResolverTest` | 5 fallos de aserción (`expected "00007" but was null`, `expected "00001" but was null`, "Expecting code to raise a throwable") | 5/5 en verde |
| `WingestFamilyGatewayTest` | 4 fallos de aserción (proyección vacía, `verify` no satisfecho) | 5/5 en verde |
| `ProductTypeFlagsTranslatorTest` | 3 fallos (`KIT must be SER`, `CATALOGO must be MATPRIM`) | 3/3 en verde |
| `ProductEntityMapperTest` | 10 fallos de aserción (DES sin truncar, `DIASGAR` a cero, `CODFAM` vacío…) | 12/12 en verde |
| `WingestCatalogGatewayTest` | 5 fallos + 1 error (`UnnecessaryStubbing`: el resolver no se consultaba) | 6/6 en verde |
| `WingestCatalogGatewayIT` | sin RED de aserción: la primera ejecución falló al **cargar el contexto** (`'AttributeConverter' not allowed for attribute 'codart' annotated '@Id'` y `Cannot subclass final class WingestCatalogGateway`); el IT se escribió después de la implementación | 5/5 en verde |

### Desviaciones del contrato de implementación

1. ~~**`SharedConfiguration.familyCodeResolver` recibe `ObjectProvider<ErpFamilyGateway>`.**~~
   **Resuelto por el orquestador.** La primera implementación rompió el contexto de los
   slices que importan `SharedConfiguration` sin registrar el adaptador de familias (el IT
   de `customer` dejó de arrancar). En vez de enmascarar el problema con un `ObjectProvider`
   —que además convertía un error de cableado en un fallo diferido al primer producto— el
   bean se movió a su propia clase de configuración, `FamiliesConfiguration` (decisión 18),
   con la firma obligatoria `ErpFamilyGateway`. El IT de `customer` volvió a arrancar sin
   tocarlo.
2. **`ProductEntity.codart` no lleva `@Convert(TrimmedStringConverter.class)`.**
   Hibernate 7 (Spring Boot 4.1) rechaza un `AttributeConverter` sobre el atributo `@Id`
   (`'AttributeConverter' not allowed for attribute 'codart' annotated '@Id'`). El
   recorte del relleno `char(N)` se hace en el mapper (`toEntity` y `toDomain`); los
   otros dos `char` (`DES`, `CODFAM`) sí conservan el conversor. Decisión 21.
3. **`WingestCatalogGateway` no es `final`.** El proxy CGLIB de `@Transactional` no
   puede heredar de una clase final (`Cannot subclass final class`). `WingestProviderGateway`
   (la referencia) tampoco es final por el mismo motivo. Decisión 22.
4. **`ProductEntityMapper.toDomain` usa las factorías validadas** (`ProductSku.create`,
   `ProductName.create`, `WarrantyDays.create`, `IntrastatCode.create`, `Product.create`),
   tal y como fija el contrato de implementación; la skill `vo-construction` preferiría el
   constructor bypass en la ruta de lectura (ADR-007 §3.7). El contrato de la feature
   manda sobre la skill en este punto.
5. **La recarga tras el UPSERT usa `entity.getCodart()` en lugar de
   `product.sku().value()`.** Ajuste del orquestador: sin él, la clave de lectura y la de
   escritura podían diferir (el mapper recorta el `char(N)`) y la recarga fallaría. Decisión 20.
6. **El IT se escribió después de la implementación**: su primera ejecución falló al
   **cargar el contexto** (no por aserción), por las desviaciones 2 y 3. No hay RED de
   aserción observado para el IT; sí lo hay para toda la capa unitaria.

### Hallazgos técnicos

- `length = 1048576` en `@Column` se traduce a `varchar(max)` en el dialecto SQL Server
  de Hibernate 7 (verificado en el DDL generado: `comentar varchar(max)`, `desadi varchar(max)`).
- Tras `save()`, el `findById` del patrón reload-after-UPSERT devuelve **la misma
  instancia gestionada** del contexto de persistencia, no una lectura fresca de la base
  de datos: el IT verifica la existencia de la fila y los valores escritos, pero no
  detecta un `trunc` silencioso del motor (SQL Server truncó sin error en la prueba de
  mutación de `DES varchar(50)`).


## Native review (RDD)

- `gentle-ai review mode status` → **on** (decidido por defecto; sin preferencia global ni
  clone-local fijada).
- `gentle-ai review assess --cwd . --json` → `risk: high`, `review_due: true`,
  `review_due_reason: high_risk` — por ficheros **untracked**, que exigen una declaración
  explícita de alcance.
- STATUS (selectorless, `gentle-ai.review-integration/v2`, agente `opencode`) →
  `collect` con la input `intended_untracked_selection`; se satisfizo con la selección
  explícita de los 24 ficheros untracked de esta feature (23 de código + este documento),
  mediante el JSONExact `gentle-ai.review-intended-untracked-selection/v1` emitido por el
  propio provider (`untracked_scope=select`, `expected_untracked_inventory`,
  `intended_untracked[]`).
- START (comando devuelto verbatim por STATUS) → `gentle-ai.review-integration.consent/v3`,
  `risk_level: medium`, 26 ficheros / 1915 líneas cambiadas, lineage
  `review-a3f13878d26c75de`.
- **Estado**: el ciclo de revisión nativa queda **abierto en el gate de consentimiento**.
  El envelope `consent/v3` exige la UI nativa de selección única (`question`) para
  presentarse; este runtime no la expone, y el contrato v3 no admite presentarlo como
  texto de chat ni convertir la respuesta en un token de consentimiento. **No se concedió
  ni se denegó nada por cuenta propia**: el candidato **no está revisado**. El mark `[x]`
  de T11 significaría "ciclo abierto en el gate", no "revisión aprobada".
- El árbol congelado por START es anterior a la última edición de este documento (las
  correcciones de las decisiones 18–22 y esta sección), de modo que el snapshot del
  lineage ya no refleja el working tree actual. Si el owner quiere la revisión nativa,
  hay que abrir un candidato nuevo sobre el árbol final.

## Next step

1. Owner: commit propio de estos ficheros (nada está commiteado; la rama es
   `feature/rf-006-product-infrastructure`).
2. Owner (opcional): si quiere la revisión nativa, abrir un candidato revisable sobre el
   árbol final y resolver el envelope `consent/v3` — este runtime no puede presentarlo de
   forma nativa. El candidato de este ciclo **no está revisado**.
3. Controller de `catalog/` + contrato Swagger (`@Tag(name = "catalog")`) y `ResultMapper`
   de `app/` para `ErrorSincronizacion`.
4. RF-6b y RF-6c: validación de borrado y borrado en el ERP Externo.

## Relevant files

- `shared/src/main/java/com/digalco/erp/shared/application/ports/ErpPaymentMethodGateway.java` — forma de pago: el análogo de la capacidad de familias.
- `shared/src/main/java/com/digalco/erp/shared/application/usecase/PostalCodeProjectionResolver.java` — el patrón del resolver con default.
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/paymentmethods/` — entidad + mapper + repositorio + gateway: el esqueleto a copiar para `families/`.
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderGateway.java` — el adaptador con UPSERT + recarga a imitar.
- `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderGatewayIT.java` — el IT con Testcontainers a imitar.
- `catalog/src/main/java/com/digalco/erp/catalog/application/ports/ErpCatalogGateway.java` — el puerto que implementa el adaptador.
- `catalog/src/main/java/com/digalco/erp/catalog/domain/entities/Product.java` — el agregado que se mapea.
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/config/FamiliesConfiguration.java` — clase de configuración propia de la capacidad de familias (decisión 18).
- `app/src/main/java/com/digalco/erp/app/ErpBridgeApplication.java` — escaneo de entidades y repositorios extendido con `catalog` (decisión 19).
