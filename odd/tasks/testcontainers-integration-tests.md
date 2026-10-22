---
id: testcontainers-integration-tests
module: transversal
title: "Ejecutar los IT contra SQL Server real con Testcontainers (un contenedor)"
status: closed
updated: 2026-10-21
rf: none
---

# Feature: testcontainers-integration-tests

## Objetivo

Que **todos los tests de integración** del proyecto se ejecuten contra una
instancia real de **Microsoft SQL Server** desplegada en Docker, mediante
**Testcontainers**, con un **único contenedor por módulo Maven** (patrón
Singleton iniciado estáticamente, expuesto vía `@DynamicPropertySource`), en
lugar de un contenedor por clase de test.

**Desviación del objetivo original (verificada empíricamente):** el objetivo
inicial pedía *un único contenedor para toda la suite*. Maven ejecuta cada
módulo en su **propia JVM**, así que un `static` singleton equivale a **un
contenedor por módulo**, no a uno por suite global. Compartir entre módulos
exige `withReuse(true)` o `ERP_TEST_MSSQL_URL` (ADR-019 §2.2). El mínimo
alcanzable —y el que se ha implementado— es **un contenedor por módulo**,
compartido por todas sus clases de IT.

## Problema

Hoy los 6 tests de integración (`*IT.java`) corren contra **H2 en memoria** con
`MODE=MSSQLServer`. Eso no es SQL Server: es una emulación que difiere en
collation, tipos, idempotencia de DDL y códigos de error. Los IT existen para
verificar el mapeo JPA contra el ERP externo real (Wingest, MSSQL); correrlos
sobre H2 valida el H2, no el destino de producción.

Peor aún: **los 6 IT no se ejecutan en absoluto hoy**. Evidencia:

- `pom.xml:101-135` — `maven-failsafe-plugin` está solo en `<pluginManagement>`
  y el root pom **no tiene sección `<build><plugins>`**. Spring Boot se importa
  como **BOM** (`pom.xml:48-54`), no como parent, así que la activación por
  defecto de failsafe no aplica.
- Surefire (activo por defecto) incluye `**/Test*.java`, `**/*Test.java`,
  `**/*Tests.java`, `**/*TestCase.java` → `**/*IT.java` queda fuera.
- Resultado: `./mvnw verify` **no ejecuta ningún IT**. `AGENTS.md §5` y
  `skills/tdd-strict/SKILL.md §5` describen una intención que el POM efectivo
  no entrega.

## Por qué

1. **Paridad con producción**: `mssql-jdbc 13.4.0.jre11` es el driver real
   (`pom.xml:36`, `pom.xml:56-60`); el IT debe ejercitar el motor real.
2. **Descubrir el código muerto**: 6 IT que nadie ejecuta son 6 IT que no
   prueban nada. El cambio los activa.
3. **Coste de suite**: sin Singleton, 6 clases × N módulos = un contenedor
   (~1.5 GB, ~30 s de arranque) por clase. Con Singleton, uno para la suite.
4. **Coherencia con `docker-compose.yml`**: el stack de dev ya usa SQL Server
   (vía `azure-sql-edge`), luego los IT miden el mismo motor que dev.

## Alcance

| Dentro | Fuera |
|---|---|
| Módulo nuevo `test-support` con el Singleton y la base `@DynamicPropertySource` | Migrar los tests de `app/` (`ErpBridgeApplicationSmokeTest` sigue con H2) |
| Cablear los 6 IT existentes (`shared`, `provider`, `customer`) al contenedor | Cambios de producción en mappers/gateways salvo los que el IT destape |
| Fijar la ejecución de `*IT` en `verify` (failsafe) | Cambios de negocio |
| Re-ajustar asserts dependientes de H2 (collation, excepciones de NOT NULL) | Sustituir H2 en `app/` |
| ADR-019 + actualización de `AGENTS.md §6.2` y `README` | Migrar `catalog` / `sales` / `purchasing` (hoy no tienen IT) |

## Restricciones

- **JAVA_HOME**: Java 25 en `/opt/homebrew/Cellar/openjdk/25.0.2/...` (§6.1).
- **No tocar `<dependencyManagement>` del root pom** sin ADR (`AGENTS.md §10`).
- **Sin Lombok**, `record` para DTOs, sin Javadoc en código.
- **H2** puede permanecer en `app/`; en `shared`/`provider`/`customer` se
  elimina **del datasource** cuando ningún test lo use. La **dependencia**
  `com.h2database:h2` se conserva en scope `test` mientras los *slice* tests
  (los que no son IT) necesiten un datasource embebido.
- **Strict TDD**: cada IT se migra con RED → GREEN → REFACTOR, y el RED debe
  fallar *por aserción*, no por error de compilación (`tdd-strict §1`).

## Decisiones de diseño (con evidencia)

### D1 — Imagen: `mcr.microsoft.com/mssql/server:2022-latest`

Requisito explícito del usuario. **Verificado empíricamente en esta máquina**
(host arm64):

```
docker manifest inspect --verbose mcr.microsoft.com/mssql/server:2022-latest
  → "architecture": "amd64", "os": "linux"      (imagen single-arch)
docker run --platform linux/amd64 -e ACCEPT_EULA=Y \
  -e MSSQL_SA_PASSWORD='...' -p 11433:1433 mcr.microsoft.com/mssql/server:2022-latest
  → "Recovery is complete", "tempdb database has 8 data file(s)"   (arranca OK)
```

La imagen es **amd64-only**, así que en Apple Silicon corre emulada (QEMU).
`docker-compose.yml:6-8` afirma que esa imagen *"se rompe con segfault bajo
emulación QEMU en Apple Silicon"* — la evidencia de hoy contradice esa nota
para `2022-latest`; la nota queda limitada a otras tags y se actualiza en T7.

### D2 — Singleton: un contenedor por JVM de test, reutilizable entre módulos

Maven ejecuta cada módulo en su **propia JVM** (surefire/failsafe forks), así que
un `static` singleton es *un contenedor por módulo*, no uno por suite global.
Para compartir entre módulos hay dos mecanismos, ambos soportados:

1. **`withReuse(true)`** — Testcontainers calcula un hash de la config y
   reutiliza el contenedor ya arrancado. Requiere `testcontainers.reuse.enable=true`
   en `~/.testcontainers.properties` (ajeno al repo → se documenta en `README`).
2. **URL externa por variable de entorno** — si `ERP_TEST_MSSQL_URL` está
   definida, el soporte de test se conecta a esa instancia en lugar de arrancar
   un contenedor (útil en CI con un servicio compartido).

Ambos se implementan en el mismo holder: primero se respeta la URL externa;
si no hay, se arranca (y se reutiliza) el contenedor.

### D3 — Dónde vive el soporte de test: módulo nuevo `test-support`

Los IT de `provider` y `customer` necesitan el holder de `shared`, y hoy **no
existe ningún artefacto `test-jar`** en el repo (0 hits de `test-jar` en los 8
poms). Opciones descartadas:

- Duplicar el holder en cada módulo → 3 contenedores, DRY roto, y ya hay
  duplicación previa (`SqlCapture` está triplicado byte a byte).
- Publicar el `test-jar` de `shared` → mezcla test fixtures de `shared` con
  los de otros módulos y ata el soporte de test al módulo de dominio.

Un **módulo dedicado `test-support`** (dependencias en scope `test` para
`provider`/`customer`/`shared`) es la opción limpia: el soporte de test es una
dependencia explícita, no un efecto secundario de `shared`.

Esto es una decisión arquitectónica → **ADR-019** (T7).

### D4 — Base de datos propia

El contenedor arranca en `master`, que **no es un destino válido** para
`ddl-auto`. El holder ejecuta `CREATE DATABASE` sobre `master` en el arranque
y expone la URL con `databaseName=<db>`.

### D5 — Dialecto y DDL

`org.hibernate.dialect.SQLServerDialect` (no `H2Dialect`) y `ddl-auto=create-drop`,
igual que hoy en `application-test.yml`, pero apuntando al contenedor.

## Tareas

| ID | Task | Estado |
|----|------|--------|
| T1 | Fijar la ejecución de `*IT`: `maven-failsafe-plugin` con versión, declarado en `<build><plugins>` (root o por módulo) + `mssql-jdbc` en scope `test` en los módulos con IT | ✅ |
| T2 | Crear el módulo `test-support` (Singleton `MssqlTestContainer` + `MssqlTestProperties` + base `@DynamicPropertySource`) y publicarlo como dependencia `test` de `shared`/`provider`/`customer` | ✅ (consumido por `provider`, `shared` y `customer`) |
| T3 | **provider**: RED — IT que exige SQL Server real; GREEN — cablear `provider` al contenedor | ✅ |
| T4 | **provider**: migrar `ProviderEntityMappingIT` y `WingestProviderGatewayIT` al contenedor y re-fijar asserts dependientes de H2 | ✅ (sin desplazamientos de aserción) |
| T5 | **shared**: migrar `PostalCodesEntityMappingIT` y `PaymentMethodsEntityMappingIT` | ✅ (incluye el defecto latente de barrido de repositorios) |
| T6 | **customer**: migrar `CustomerEntityMappingIT` y `WingestCustomerGatewayIT` | ✅ (sin desplazamientos de aserción) |
| T7 | ADR-019 + actualizar `AGENTS.md §6.2` (MSSQL ya cableado) y `README` (requisitos de Docker, `~/.testcontainers.properties`, consumo) | ✅ |

## Criterios de aceptación

- [x] `./mvnw verify` ejecuta los `*IT` (antes ejecutaba 0).
- [x] `./mvnw -pl provider verify` arranca **un** contenedor, no uno por clase
      (verificado con `docker ps` durante la suite: un único contenedor
      `priceless_morse` para los 3 IT de `provider`).
- [x] El IT de RED de T3 pasa a GREEN solo porque el datasource es SQL Server
      real (verificado con `getDatabaseProductName()`), no por un stub.
- [x] Ningún IT depende del dialecto H2 (`H2Dialect` fuera de `app/`) —
      `grep -rn "H2Dialect\|jdbc:h2" shared/ provider/ customer/` → vacío.
- [x] Un **único contenedor por módulo** para todos sus IT (verificado con
      `docker ps` durante la suite: 1 contenedor para los 2 IT de `shared`,
      1 para los 3 de `provider`, 1 para los 2 de `customer`). Compartir entre
      módulos exige `withReuse` o `ERP_TEST_MSSQL_URL` (ADR-019 §2.2).
      **Desviación del enunciado original:** "un mismo contenedor para los
      tres módulos" es imposible con un `static` singleton, porque Maven
      ejecuta cada módulo en su propia JVM. El mínimo alcanzable es un
      contenedor por módulo.
- [x] H2 **eliminado del datasource** de `shared`/`provider`/`customer` (sin
      URL, credenciales ni `H2Dialect` en sus `application-test.yml`). **La
      dependencia** `com.h2database:h2` se conserva en scope `test`: los
      *slice* tests (`@DataJpaTest` sin `replace=NONE`, los `@SpringBootTest`
      de controller) arrancan con datasource embebido.
- [x] ADR-019 aprobado y referenciado desde `AGENTS.md §7` (T7). Además:
      `AGENTS.md §2` (módulo `test-support/`), `§5` (Docker requerido),
      `§6.2` (reescrito: producción sin datasource, test contra MSSQL real),
      `§11` (Docker en `verify`), `README` (ADR-019, stack, estructura,
      requisitos, comandos, convenciones) y `skills/tdd-strict/SKILL.md`
      (diagnóstico #6 reconoce `extends AbstractMssqlIT`; §5 describe la capa
      IT real; nuevo ancla ADR-019).
- [x] **Defecto latente de `shared/` corregido** (lo destapó ligar failsafe):
      `@DataJpaTest` auto-configura `@EnableJpaRepositories` barriendo desde
      el paquete de la `@SpringBootConfiguration`, y creaba repositorios de
      entidades no cubiertas por el `@EntityScan` del IT
      (`Not a managed type: PaymentMethodsEntity`). Corrección:
      `@EnableJpaRepositories(basePackages = ...)` por IT — el patrón que ya
      usaban los IT de gateway. Detalle en "Progreso T5–T6".
- [x] Ninguna operación git destructiva; commits solo con autorización
      explícita del usuario.

## Verificación

- `./mvnw -pl provider verify` — sufijo de salida y conteo de contenedores.
- `docker ps --filter ancestor=mcr.microsoft.com/mssql/server:2022-latest`
  durante la suite → 1 contenedor.
- `grep -rn "H2Dialect\|jdbc:h2" shared/ provider/ customer/ src/test` → vacío.
- `mvn dependency:tree` en `test-support` → versión de `testcontainers` y
  `mssql-jdbc` coherentes con el root pom.

## Progreso

- [x] Rama `testcontainers_integration_tests` creada desde `providers_implements`.
- [x] Mapa de la infraestructura de IT levantada (6 IT, `@DataJpaTest` +
      `TestEntityManager`, H2 `MODE=MSSQLServer`, `application-test.yml` por
      módulo).
- [x] Descubierto que `*IT` **nunca se ejecuta** (failsafe sin ligar).
- [x] Verificado el arranque de `mcr.microsoft.com/mssql/server:2022-latest` en
      este host arm64 (emulación amd64).
- [x] **T3 RED observado** — `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/MssqlRuntimeIT.java`:

  ```
  [ERROR] MssqlRuntimeIT.runsAgainstMicrosoftSqlServer:33
  expected: "Microsoft SQL Server"
   but was: "H2"
  [ERROR] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0
  ```

  Fallo por **aserción**, no por error de compilación (`tdd-strict §1`): el test
  exige `getDatabaseProductName() == "Microsoft SQL Server"` y hoy el perfil
  `test` resuelve a H2. El IT aún no se ejecuta en la suite normal (failsafe sin
  ligar, T1); se lanza con
  `./mvnw -pl provider test -Dtest=MssqlRuntimeIT -DfailIfNoTests=false`.

## Progreso T1–T4 (2026-10-21)

### T1 — Failsafe ligado

- `pom.xml` raíz: propiedad `maven-failsafe-plugin.version` = `3.5.4` y el
  plugin declarado en `<build><plugins>` (además de `<pluginManagement>`, que
  queda con la versión y las exececuciones `integration-test` + `verify`).
  Ahora **todos** los módulos del reactor ejecutan sus `*IT` en `verify`.
- `pom.xml` raíz `<dependencyManagement>`: entrada **nueva**
  `org.testcontainers:mssqlserver` con `${testcontainers.version}` (autorizada
  por ADR-019 §2.5). `mssql-jdbc` ya estaba gestionado (`13.4.0.jre11`); sólo
  se declara donde hace falta.

### T2 — Módulo `test-support`

- `test-support/` (artifactId `erp-bridge-test-support`) en el reactor, con
  `testcontainers`, `mssqlserver`, `mssql-jdbc` y `spring-test` (versión del
  BOM de Spring Boot, no fijada a mano).
- `MssqlTestContainer`: holder `static` con arranque diferido (un contenedor
  por JVM de test), imagen `mcr.microsoft.com/mssql/server:2022-latest`
  (fijada a mano: el default de Testcontainers es `2017-CU12`), `acceptLicense()`,
  contraseña fuerte, `withStartupTimeout(5 min)`, reutilización cuando
  `TestcontainersConfiguration.environmentSupportsReuse()` es `true` (en
  Testcontainers 1.20.4 ese es el método que lee
  `testcontainers.reuse.enable` de `~/.testcontainers.properties` y la variable
  de entorno; `isReuseTestContainersEnabled()` no existe en esta versión) y
  **URL externa por delante del contenedor** (`ERP_TEST_MSSQL_URL` o la
  propiedad de sistema `erp.test.mssql.url`).
- Tras el arranque crea la base de datos dedicada `erp_bridge_it` conectándose
  por JDBC a `master` (que no es destino válido para `ddl-auto`).
- `MssqlTestProperties` registra `spring.datasource.url/username/password/
  driver-class-name` en el `DynamicPropertyRegistry`; `AbstractMssqlIT` expone
  el `@DynamicPropertySource` estático que delega en ella.

### T3 — GREEN de `provider`

- `provider/pom.xml`: dependencia `erp-bridge-test-support` en scope `test`.
- `provider/src/test/resources/application-test.yml`: sin URL/credenciales/
  driver de H2 y **sin `H2Dialect` fijo** (el dialecto lo autodetecta
  Hibernate desde la conexión real). Se conservan `erp.adapter`, `ddl-auto:
  create-drop`, `format_sql` y `show-sql`.
- `MssqlRuntimeIT` extiende `AbstractMssqlIT` → **GREEN**:

  ```
  [INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in ...wingest.MssqlRuntimeIT
  ```

### T4 — `ProviderEntityMappingIT` y `WingestProviderGatewayIT`

- Ambos extienden `AbstractMssqlIT` y **pasan sin tocar ninguna aserción**
  (24 + 4 tests). No hubo desplazamiento de aserciones contra el motor real:
  las aserciones de este módulo ya eran agnóstico de motor (`isInstanceOfAny`
  para la violación de `NOT NULL`, `SqlCapture` por nombre de columna y no por
  texto de SQL, `findByCode`/`count` sin depender de la sintaxis del `LIMIT`).
- El RED de este par es el del **RED de T3**: hasta ahora estos `*IT` **no se
  ejecutaban** (failsafe sin ligar), es decir, el estado previo era "cero
  cobertura", no "verde sobre H2". El `RED` observado frente a MSSQL es el de
  `MssqlRuntimeIT` (`expected: "Microsoft SQL Server" but was: "H2"`), que es
  lo que evidencia que el datasource de la suite dejó de ser H2.

### Bloqueo detectado (fuera de la superficie de edición)

Al ligar failsafe (T1) queda visible un **defecto latente preexistente** en
`shared/`:

- `shared/src/test/java/com/digalco/erp/shared/infrastructure/erp/wingest/postalcodes/entity/PostalCodesEntityMappingIT.java`
  (10 errores de contexto)
- Causa: `shared/src/test/java/com/digalco/erp/shared/infrastructure/erp/wingest/SharedJpaTestConfiguration.java`
  habilita repositorios de `paymentmethods` mientras el `@EntityScan` del IT
  sólo cubre `postalcodes` →
  `IllegalArgumentException: Not a managed type: class
  com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity.PaymentMethodsEntity`.

Consecuencia: `./mvnw -pl test-support,provider -am verify` falla en
`shared` (antes de llegar a `provider`). Es exactamente el trabajo de **T5**
(migrar `shared` al contenedor) más el arreglo del `@EntityScan`/repositorios
de ese IT. `PaymentMethodsEntityMappingIT` de `shared` sí pasa (5 tests).

**Resuelto en T5** (ver §"Progreso T5–T6").

### Workaround de entorno (documentado en el código)

El docker-java que embebe Testcontainers 1.20.4 negocia la API de Docker
1.32, que el Docker Engine 29.8 de esta máquina rechaza
(`Could not find a valid Docker environment`). `MssqlTestContainer` fija
`api.version=1.40` (la más baja que esos daemons aceptan) salvo que ya venga
definida. Verificado: forzando `-Dapi.version=1.32` el arranque falla.

## Progreso T5–T6 (2026-10-21)

### T5 — `shared`

- **Defecto latente corregido.** `@DataJpaTest` auto-configura
  `@EnableJpaRepositories` barriendo desde el paquete de la
  `@SpringBootConfiguration` (`com.digalco.erp.shared.infrastructure.erp.wingest`),
  de modo que creaba el repositorio de `paymentmethods` mientras el
  `@EntityScan` del IT sólo cubría `postalcodes` → `Not a managed type:
  PaymentMethodsEntity`. Corrección: acotar el barrido por IT con
  `@EnableJpaRepositories(basePackages = ...)` (el patrón que ya usan
  `WingestProviderGatewayIT` y `WingestCustomerGatewayIT`):
  - `PostalCodesEntityMappingIT` → `...postalcodes.repository`, con
    `@EntityScan` en `...postalcodes.entity`.
  - `PaymentMethodsEntityMappingIT` → `...paymentmethods.repository`, con
    `@EntityScan` **acotado** a `...paymentmethods.entity` (antes arrastraba
    también `postalcodes.entity`, que este IT no usa).
  - Al declarar `@EnableJpaRepositories`, la auto-configuración
    `JpaRepositoriesAutoConfiguration` hace *back-off* (está condicionada a la
    ausencia de la extensión `JpaRepositoryConfigExtension`), así que sólo se
    crean los repositorios declarados.
- **Segundo defecto latente (asícalo, no el motor).** Con el contexto ya
  arrancando, `PostalCodesEntityMappingIT.countryOnlyReturnsFirstByOrder` falló
  (`Expected size: 3 but was: 0`) **también sobre H2**: la consulta buscaba
  `UPPER(codpais) = UPPER('ESP')` mientras la fila siembre `CODPAIS = 'ES'`. El
  valor real en la base es el **alpha-2** (`country.code().value()`, que es lo
  que casa `WingestPostalCodeGateway`), no el alpha-3. Se corrigió la consulta
  del test a `'ES'`; no se tocó ninguna aserción ni `src/main`.
- **Migración a MSSQL.** `shared/pom.xml` declara `erp-bridge-test-support` en
  scope `test`; `application-test.yml` pierde datasource H2 y `H2Dialect`
  (conserva `erp.adapter`, `ddl-auto: create-drop`, `format_sql`, `show-sql`);
  ambos IT extienden `AbstractMssqlIT`.
- **RED observado frente a MSSQL: ninguno.** Los 15 tests de `shared` pasaron
  a la primera contra el motor real: sus aserciones ya eran agnóstico de motor
  (`isInstanceOf(PersistenceException.class)` para la PK duplicada, `SqlCapture`
  por nombre de columna y no por texto de SQL, `UPPER()` en ambos lados de la
  comparación). El RED real de este par fue el de contexto (10 errores) y el
  del valor `'ESP'`, ambos descritos arriba.

### T6 — `customer`

- `customer/pom.xml` declara `erp-bridge-test-support` en scope `test`;
  `application-test.yml` pierde datasource H2 y `H2Dialect` (conserva el resto).
- `CustomerEntityMappingIT` y `WingestCustomerGatewayIT` extienden
  `AbstractMssqlIT`.
- **El defecto latente de `shared` NO se reproduce en `customer`**
  (verificado empíricamente, no por suposición): la
  `@SpringBootConfiguration` de `customer` está en
  `com.digalco.erp.customer.infrastructure.erp.wingest`, y el único repositorio
  que ese barrido encuentra (`...wingest.repository`) pertenece a la entidad
  que el `@EntityScan` del IT ya cubría (`...wingest.entity`). No hizo falta
  `@EnableJpaRepositories` en ningún IT de `customer`.
- **RED observado frente a MSSQL: ninguno.** Los 30 tests de `customer`
  (26 de mapeo + 4 de gateway) pasaron a la primera contra el motor real:
  el centinela `mandatofecfir` 1900-01-01, la proyección `FECALT` →
  `RegistrationDate`, el `varchar` largo (`obs` 1000 chars), el `bit` de
  `bloquear`/`dudoso` y la violación de `NOT NULL` se comportan igual en H2 y
  en SQL Server. Las diferencias reales de motor que sí se observaron
  (collation CI por defecto de SQL Server, `top (?)` en el SQL emitido,
  `numeric(19,6)`) no obligan a mover ninguna aserción.

### Verificación (T5–T6)

- `./mvnw -pl shared,test-support verify` → BUILD SUCCESS (611 unit + 15 IT).
- `./mvnw -pl customer,test-support verify` → BUILD SUCCESS (30 IT).
- `./mvnw verify` (raíz) → **BUILD SUCCESS** (55 s); los 6 IT de
  `shared`/`provider`/`customer` ejecutándose de verdad contra MSSQL.
- `docker ps --filter ancestor=mcr.microsoft.com/mssql/server:2022-latest`
  durante la suite → **1 contenedor por módulo** (3 en total a lo largo de la
  suite, uno por módulo, compartido por todas sus clases de IT).

## Progreso T7 (2026-10-21)

### Documentación actualizada

- **`docs/architecture/adr/ADR-019-testcontainers-mssql-singleton.md`** —
  escrito y aceptado (fuente de verdad de este encargo).
- **`AGENTS.md`**:
  - `§2` — el módulo `test-support/` entra en el árbol de módulos.
  - `§5` — la quick reference marca que `verify` **requiere Docker** y
    menciona el patrón Singleton y el módulo `test-support/`.
  - `§6.2` — reescrita: se separa (a) producción sin `spring.datasource.url`
    configurado — sin cambios — de (b) tests de integración contra SQL Server
    real vía Docker (ADR-019); H2 queda sólo para los *slice* tests.
  - `§7` — fila de ADR-019 en la tabla.
  - `§8.1` — la fila de `tdd-strict` añade ADR-019 a su fuente de verdad.
  - `§11` — `verify` marcado como requisito de Docker.
- **`README.md`** — ADR-019 en la lista de ADR; fila de `mssql-jdbc`
  actualizada (ya no "H2 cubre los tests"); `test-support/` en la estructura
  de módulos; requisito de **Docker** y las dos vías opcionales
  (`~/.testcontainers.properties` y `ERP_TEST_MSSQL_URL`); `verify` anotado
  como pipeline que levanta el contenedor; convención de tests concretada en
  el patrón Singleton de `test-support/`.
- **`skills/tdd-strict/SKILL.md`** — diagnóstico #6 reconoce **ambos**
  patrones (`extends AbstractMssqlIT` del Singleton o `@Container` /
  `@Testcontainers` clásico), sin tocar el pass band (7/7); `§5` describe la
  capa IT real (slices `@DataJpaTest` sobre SQL Server real, patrón
  `extends AbstractMssqlIT`, Docker necesario, failsafe en `verify`); `§6`
  anota el requisito de Docker; `## Project Anchors` incorpora ADR-019.
- **`docker-compose.yml`** — el comentario de `azure-sql-edge` se acota a lo
  que sigue siendo cierto: la imagen `mssql/server` es amd64-only, luego va
  emulada en Apple Silicon y su arranque es más lento. Se elimina la
  afirmación de *segfault* bajo emulación, que para `2022-latest` no se
  reproduce (verificado en este host). La elección de imagen del stack de dev
  no cambia.
- **`provider/.../ProviderEntityMappingIT.java`** — el `@DisplayName` que
  decía "boots with **H2** + JPA" pasa a decir "MSSQL" (misma mención en el
  mensaje de una aserción, corregida por coherencia).
- **`.atl/skill-registry.md`** — **no tocado**: la entrada de `tdd-strict` es
  un índice de rutas y triggers, y sigue siendo exacta (el frontmatter de la
  skill no ha cambiado).

## Próximo paso

Ninguno para este encargo. Deuda que queda registrada:

- `skills/truncation-policy/SKILL.md` (§Project Anchors) sigue anclando
  `AGENTS.md §6.2` con la frase "H2 in `MODE=MSSQLServer` is the test
  profile", que ya no describe el entorno de test de los IT. Queda fuera del
  alcance de T7.
- Los artefactos históricos de `openspec/` (exploraciones, diseños y
  `archive-report.md` de cambios anteriores) siguen describiendo el perfil
  H2: son documentos de un cambio ya cerrado y no se reescriben.
- H2 permanece como dependencia `test` en `shared/`, `provider/` y
  `customer/` (y en `app/`) mientras los *slice* tests lo necesiten.
