---
id: catalog-module-skeleton
module: catalog
title: "Crear el esqueleto del módulo catalog/: paquetes, POM y configuración base"
status: closed
updated: 2026-10-26
rf: RF-6
---

# Feature: catalog-module-skeleton

## Objective

Crear la **estructura base** del módulo `catalog/` (paquetes, `pom.xml` y ficheros de
configuración de test), replicando las convenciones ya validadas en `customer/` y
`provider/`. **Sin entidades, sin VOs, sin DTOs, sin casos de uso, sin adaptadores y
sin controladores.** El objetivo es que la feature de RF-6 (sincronización de productos)
empiece sobre una base que ya compila, ya tiene el guard de arquitectura activo y ya
declara sus dependencias.

## Problem

`catalog/pom.xml` existe y está declarado en el `pom.xml` raíz (línea de `<modules>`), y
`app/pom.xml` ya depende de `erp-bridge-catalog`. Pero `catalog/src/` sólo contenía
`.DS_Store`: un módulo sin árbol de fuentes, sin dependencias de framework y sin la
base de test. El `pom.xml` declaraba únicamente `erp-bridge-shared`, así que el módulo
no podía compilar una capa de persistencia, web ni Swagger.

Además, `app/pom.xml` ya depende de `erp-bridge-catalog`: cualquier cambio en el
`pom.xml` de `catalog` es un cambio de contrato de compilación para `app/`.

## Scope

**In:**

- `catalog/pom.xml` — dependencias base idénticas a las de `customer/pom.xml`, más la
  property `erp.test.mssql.database=erp_bridge_it_catalog` (ADR-020: una base de datos
  por módulo dentro del contenedor único).
- Árbol de paquetes `com.digalco.erp.catalog` con las mismas hojas que `customer/`:
  - `domain/{entities,exception,valueobjects}`
  - `application/{dto,mapper,ports,usecase}`
  - `infrastructure/{config,erp/wingest/{adapter,entity,mapper,repository},http/controller}`
- `application/ports/ErpCatalogGateway.java` — **placeholder**. Puerto vacío que fija el
  nombre del puerto según ADR-008 (`Erp<Capability>Gateway`, capability = concepto de
  dominio). Los métodos llegan con el caso de uso de RF-6.
- `catalog/src/test/java/.../architecture/ApplicationLayerDependencyTest.java` — guard de
  arquitectura del módulo (AGENTS.md §10 lo exige en todo módulo con capa `application`).
- `catalog/src/test/resources/application-test.yml` y `logback-test.xml` — espejo de
  `customer/src/test/resources/`.
- `catalog/src/main/resources/` — directorio presente y versionado, **sin YAML**.

**Out (follow-ups):**

- Entidad `Product` y sus VOs.
- DTOs, mappers de DTO y `ErrorSincronizacion`.
- Casos de uso (`SyncCatalogUseCase`) y sus puertos de validación.
- Adaptador Wingest, entidades JPA y repositorio.
- `CatalogConfiguration` con su `@ConditionalOnBean(ErpCatalogGateway.class)`.
- Controller y contrato Swagger.
- Alturas en `ErpBridgeApplication` (`@EnableJpaRepositories` / `@EntityScan`): se
  añaden cuando exista la primera entidad JPA del módulo — hoy no hay nada que escanear.
- Tests de integración contra SQL Server (requieren la entidad JPA).

## Constraints

- **Sin lógica de negocio.** El único fichero `.java` de producción es un puerto vacío.
- **Sin YAML en `catalog/src/main/resources/`.** Los perfiles (`application.yml`,
  `application-test.yml`, `application-prod.yml`, `application-dev.yml`) viven **sólo**
  en `app/src/main/resources/`. Un `application.yml` dentro del JAR de `catalog` acabaría
  en el classpath de `app/` junto al suyo, y Spring Boot resuelve
  `classpath:/application.yml` de forma no determinista entre dos candidatos: el perfil
  activo del bridge podría dejar de aplicarse. `customer/`, `provider/` y `shared/` no
  tienen `src/main/resources/` por el mismo motivo.
- **`erp.adapter` es el único selector de ERP** (ADR-018). El `application-test.yml` del
  módulo lo fija a `wingest`, como hacen `customer/`, `provider/` y `shared/`.
- **Sin Lombok** (AGENTS.md §3 + §10).
- **`domain/` es Java puro.** Sin `org.springframework.*` ni `jakarta.persistence.*`.
- **No commits.** El owner es el usuario; sólo se crean ficheros.
- **No se toca `app/`** en esta feature: `app/pom.xml` ya depende de `catalog` y el
  cambio de `catalog/pom.xml` no altera su contrato.

## Task checklist

- [x] **T1** — `catalog/pom.xml`: dependencias base de `customer` + property de base IT.
- [x] **T2** — Árbol de paquetes `com.digalco.erp.catalog` (main) con `.gitkeep` en las
  hojas vacías.
- [x] **T3** — `application/ports/ErpCatalogGateway.java` (placeholder, puerto vacío).
- [x] **T4** — `catalog/src/main/resources/` con `.gitkeep` (sin YAML, por política de ADR-018/app).
- [x] **T5** — `catalog/src/test/resources/application-test.yml` + `logback-test.xml`.
- [x] **T6** — `catalog/src/test/java/.../architecture/ApplicationLayerDependencyTest.java`.
- [x] **T7** — Índice ODD (`odd/README.md`): sección `catalog` + vocabulario de `module`.
- [x] **T8** — `./mvnw -pl catalog test` en verde + `app/` sigue compilando.

## Acceptance criteria

- `./mvnw -pl catalog test` termina con 0 fallos.
- `./mvnw -pl app compile` termina con exit 0 (el `app` depende de `catalog`).
- `find catalog/src/main/java -name '*.java'` devuelve exactamente 1 fichero
  (`ErpCatalogGateway.java`).
- `grep -rn 'org.springframework\|jakarta.persistence' catalog/src/main/java` → vacío.
- `grep -rn 'Lombok\|@Data\|@Builder' catalog/src` → vacío.
- `grep -rn 'jakarta.persistence\|org.springframework' catalog/src/main/java/com/digalco/erp/catalog/domain` → vacío.
- `ls catalog/src/main/resources` contiene sólo `.gitkeep` (ningún YAML).
- `grep -rn 'erp\.[a-z]*\.adapter' catalog/src` → vacío (sólo el selector global `erp.adapter`).
- `find catalog/src/main/java -name '*.java' | xargs grep -l 'infrastructure'` → vacío
  (el guard de arquitectura pasa).

## TDD mode

**No aplicable.** No hay comportamiento: no hay entidades, ni casos de uso, ni
adaptadores. El único test es el guard de arquitectura, que verifica una propiedad
estructural del árbol de fuentes y no un comportamiento de negocio.

## Design decisions (documentadas aquí)

- **El puerto `ErpCatalogGateway` nace vacío a propósito.** Declarar métodos exigiría
  inventar el contrato de RF-6 (qué se busca por código, qué se actualiza, qué se
  crea, qué proyección devuelve) — y un contrato inventado es deuda, no diseño. El
  nombre queda fijado ahora porque el nombre del puerto sí es una decisión estable
  (ADR-008); las firmas llegan con la feature de RF-6.
- **El guard de arquitectura se activa ya.** `LayerDependencyScanner` lanza
  `IllegalStateException` si el árbol `src/main/java` no contiene ningún fichero de la
  capa `application`. Sin el puerto vacío, el guard no podría existir; con él, el módulo
  ya hereda la misma defensa que `shared/`, `customer/` y `provider/`.
- **`.gitkeep` en cada hoja vacía.** Git no trackea directorios vacíos: sin él, el
  "esqueleto completo" sería invisible en el diff y en el `git status`. Se borran a
  medida que cada paquete reciba su primer fichero real.

## Verification evidence

```
./mvnw -pl shared,test-support install -DskipTests -q   → exit 0
./mvnw -pl catalog test                                  → Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
                                                         (Running com.digalco.erp.catalog.architecture.ApplicationLayerDependencyTest)
./mvnw -pl catalog compile -q                             → exit 0 ("Compiling 1 source file with javac [release 25]")
./mvnw -pl catalog install -DskipTests -q                 → exit 0
./mvnw -pl app clean compile                              → BUILD SUCCESS (2 source files)
```

Nota sobre `app compile`: el `erp-bridge-catalog-0.1.0-SNAPSHOT.jar` que había en
`~/.m2/repository` era un JAR **vacío** (sólo `META-INF`, del 20-oct), así que un
`app compile` normal habría sido un no-op ("Nothing to compile") y no habría probado
nada. Se instaló `catalog` y se forzó `app clean compile` para compilar de verdad contra
el JAR nuevo. No hizo falta instalar `customer`/`provider`/`sales`/`purchasing`: sus JARs
en el repo local ya estaban al día y no hubo cascada de `cannot find symbol`.

Comprobaciones adicionales (todas vacías = correcto):

```
find catalog/src/main/java -name '*.java'                     → 1 (sólo ErpCatalogGateway.java)
grep -rn 'org.springframework\|jakarta.persistence' catalog/src/main/java   → vacío
grep -rn 'Lombok\|@Data\|@Builder' catalog/src                → vacío
grep -rn 'erp\.[a-z]*\.adapter' catalog/src                   → vacío (sólo el selector global erp.adapter)
grep -rn 'infrastructure' catalog/src/main/java               → vacío
find catalog/src/main -name '*.yml' -o -name '*.yaml'         → vacío
ls -a catalog/src/main/resources                              → sólo .gitkeep
```

## Next step

Feature de RF-6: dominio de producto (entidad `Product` + VOs) y, en paralelo, el
contrato de `ErpCatalogGateway` y el caso de uso de sincronización.

## Relevant files

- `catalog/pom.xml` — dependencias base (espejo de `customer/pom.xml`) + base IT propia.
- `catalog/src/main/java/com/digalco/erp/catalog/application/ports/ErpCatalogGateway.java` — puerto placeholder.
- `catalog/src/test/java/com/digalco/erp/catalog/architecture/ApplicationLayerDependencyTest.java` — guard de arquitectura.
- `catalog/src/test/resources/application-test.yml` — perfil de test del módulo.
- `catalog/src/test/resources/logback-test.xml` — captura de SQL para tests de persistencia.
- `odd/README.md` — índice ODD (sección `catalog` + vocabulario de `module`).
