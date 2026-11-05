# ERP Bridge

Servicio **bridge** entre **Datom** (ERP operativo, fuente de verdad) y el **ERP
Externo** (facturación + contabilidad). El bridge es un consumidor único de JDBC
contra el ERP Externo y expone una API REST síncrona a Datom.

> Documentación arquitectónica en [`docs/`](docs/):
> - [`docs/requirements/SPEC.md`](docs/requirements/SPEC.md) — requisitos funcionales y no funcionales.
> - [`docs/architecture/adr/ADR-001`](docs/architecture/adr/ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) — patrón de comunicación y estructura.
> - [`docs/architecture/adr/ADR-002`](docs/architecture/adr/ADR-002-stack-tecnológico.md) — stack tecnológico.
> - [`docs/architecture/adr/ADR-003`](docs/architecture/adr/ADR-003-customer-construction-strategy.md) — estrategia de construcción del aggregate `Customer`.
> - [`docs/architecture/adr/ADR-004`](docs/architecture/adr/ADR-004-coexistencia-multiples-adaptadores-erp-externo.md) — coexistencia Wingest (JDBC) + SQLpyme (REST) como adaptadores al ERP Externo.
> - [`docs/architecture/adr/ADR-005`](docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md) — convención de adaptadores de lookup cross-module en `shared/` + patrón de proyecciones para datos de referencia (códigos postales, formas de pago).
> - [`docs/architecture/adr/ADR-006`](docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md) — país fiscal ISO 3166-1 alfa-2 abierto (closes §10).
> - [`docs/architecture/adr/ADR-007`](docs/architecture/adr/ADR-007-two-path-vo-construction.md) — doble vía de construcción (validada + bypass) en VOs y agregados.
> - [`docs/architecture/adr/ADR-008`](docs/architecture/adr/ADR-008-erp-gateway-naming-convention.md) — convención de nombres para puertos/adapters de integración con el ERP.
> - [`docs/architecture/adr/ADR-009`](docs/architecture/adr/ADR-009-politica-truncado-campos-sync-erp.md) — política de truncado por campo: round-trip (CIF, IBAN, BIC) vs. derived (nombre comercial, email, ciudad). Define dónde vive el cap, dónde se enforce el check y por qué el dominio no lo sabe.
> - [`docs/architecture/adr/ADR-019`](docs/architecture/adr/ADR-019-testcontainers-mssql-singleton.md) — tests de integración contra SQL Server real con Testcontainers (patrón Singleton en el módulo `test-support/`).
> - [`docs/architecture/adr/ADR-020`](docs/architecture/adr/ADR-020-contenedor-mssql-unico-bd-por-modulo.md) — un único contenedor MSSQL para todo el reactor, con una base de datos por módulo (aislamiento de datos entre `shared`, `provider` y `customer`).
> - [`docs/architecture/adr/ADR-031`](docs/architecture/adr/ADR-031-verificacion-existencia-cliente-antes-de-persistir-albaran.md) — verificación de la existencia del cliente en Wingest antes de persistir un albarán de venta (422 `customer_not_found`); `sales` consume la API pública de `customer`.
> - [`docs/architecture/adr/ADR-032`](docs/architecture/adr/ADR-032-verificacion-existencia-forma-pago-antes-de-persistir-albaran.md) — verificación de la existencia de la forma de pago en Wingest antes de persistir un albarán de venta (422 `payment_method_not_found`); la proyección del catálogo viaja de la capa de aplicación a la persistencia.
> - [`docs/architecture/adr/ADR-033`](docs/architecture/adr/ADR-033-verificacion-existencia-articulo-antes-de-persistir-albaran.md) — verificación de la existencia de los artículos de las líneas de un albarán de venta en `articulo` de Wingest antes de persistirlo (422 `product_not_found`); `sales` consume la API pública de `catalog`.
> - [`docs/architecture/adr/ADR-034`](docs/architecture/adr/ADR-034-persistencia-jerarquia-lineas-albaran-comentar.md) — persistencia y rehidratación de la jerarquía de líneas del albarán (packs, extensiones) en `albfacli.COMENTAR`: envelope JSON en el formato moderno y referencia a `CODART` en el formato histórico, con patrón Estrategia; la Partida Arancelaria se desacopla de la columna porque Datom es su única fuente de verdad.

## Estado

### Funcionalidad

| RF | Módulo | Estado |
|---|---|---|
| RF-4 — Sincronización de cliente | `customer/` | ✅ End-to-end: `POST /api/customers/sync`, VOs tipados, mapper DTO↔domain, UPSERT JPA contra Wingest (59 columnas mapeadas de las 163 de la tabla `clientes`). [Detalle](docs/sdd-archive-customer_dto_to_domain.md) |
| RF-5 — Sincronización de proveedor | `provider/` | ✅ End-to-end: `POST /api/providers/sync`, misma arquitectura que RF-4 |
| RF-4b/4c, RF-5b/5c — Validar y borrar | `customer/`, `provider/` | ⬜ Pendiente — sin código de borrado |
| RF-6/6b/6c — Catálogo (productos) | `catalog/` | ⬜ Pendiente — módulo vacío |
| RF-7/7b/7c/7d — Albaranes de venta | `sales/` | ✅ RF-7 end-to-end: `POST /api/sales-notes/sync`, UPSERT JPA contra `albfacca`/`albfacli` de Wingest, con cuatro guards pre-persist (409 `already_invoiced`, 422 `customer_not_found`, 422 `payment_method_not_found`, 422 `product_not_found`); RF-7c ✅ `DELETE /api/sales-notes/{exercise}/{number}`, borrado en cascada de líneas y cabecera con revalidación de facturación (409 `already_invoiced`, 404 `not_found`); el ejercicio fiscal se acepta escrito con dos o cuatro dígitos y se normaliza a los dos dígitos con que Wingest lo almacena, en un único punto de la infraestructura (ADR-037); RF-7d ✅ auditoría de consistencia: `POST /api/sales-notes/audit` (nota unitaria) y `POST /api/sales-notes/audit/batch` (rango por `FECALB`, inclusivo por día y fijo en el canal `B`), comparación a nivel de columna física con el mismo normalizador en ambos lados (ADR-040); RF-7b (validación previa) ⬜ Pendiente |
| RF-8/8b/8c — Albaranes de compra | `purchasing/` | ⬜ Pendiente — módulo vacío |
| RF-9..RF-12 | — | ⬜ Pendiente |

**Pendiente transversal** — adapter SQLpyme del customer (ADR-004). Próximo
body of work: RF-4b/4c o RF-6.

Capacidades transversales en `shared/` (patrón de proyecciones de datos de
referencia, ADR-005):
- `wingest_postal_codes` — `LocatePostalCodeUseCase`: containment + fallback por
  país (ES estricta, PT y el resto → país). ADR-016.
- `wingest_payment_methods` — `LocatePaymentMethodUseCase`: single-step por nombre.

**Suite** — 181 ficheros de test, ~1.479 métodos declarados (`shared` 475,
`customer` 544, `provider` 444, `app` 8, `test-support` 8). Los casos
ejecutados son más: los `@ParameterizedTest` se expanden por fila. La suite de
integración requiere Docker (ADR-019/ADR-020).

### Dónde vive la documentación de cada cambio

El proyecto ha usado tres flujos de especificación a lo largo del tiempo.
**Solo ODD está vivo**:

| Flujo | Dónde | Periodo |
|---|---|---|
| **ODD** (canónico) | `odd/tasks/<feature>.md` + mirror Engram `odd/<feature>/tasks` | Activo |
| SDD (engram) | `docs/sdd-archive-<change>.md` | 2026-09-11 → 2026-09-18 |
| OpenSpec | `openspec/` | 2026-09-21 → 2026-10-05 |

Un cambio nuevo escribe su documento de feature en `odd/tasks/` (índice en
[`odd/README.md`](odd/README.md)). `openspec/` y `docs/sdd-archive-*.md` son
histórico: se leen, no se actualizan.

## Stack

| Componente | Versión |
|---|---|
| Java | 25 (LTS) |
| Maven | 3.9.14 (vía `./mvnw`) |
| Spring Boot | 4.1.0 |
| SpringDoc OpenAPI | 2.x |
| Resilience4j | 2.x |
| mssql-jdbc | 13.4.0 (referenciado; el driver real se activa con el `DataSource` MSSQL de producción — pendiente de `wingest-customer-adapter` / `wingest-postal-codes-adapter`. Los tests de integración corren contra SQL Server real en Docker, ADR-019; H2 queda sólo para los *slice* tests) |

## Estructura de módulos

```
erp/
├── app/              Entry point Spring Boot + transport HTTP
├── shared/           Tipos transversales (Result<T,E>, errores base)
├── test-support/     Fixtures de test: contenedor MSSQL (Testcontainers, Singleton + reutilización) + base @DynamicPropertySource + provisión de BD por módulo
├── customer/         RF-4, RF-4b, RF-4c
├── provider/         RF-5, RF-5b, RF-5c
├── catalog/          RF-6, RF-6b, RF-6c  (productos)
├── sales/            RF-1, RF-3, RF-7, RF-7b, RF-7c
└── purchasing/       RF-2, RF-8, RF-8b, RF-8c
```

Cada módulo de negocio y `shared` sigue Clean Architecture:

```
<modulo>/
├── domain/           Entidades + value objects (POJOs / records puros)
├── application/      Use cases + ports + DTOs
└── infrastructure/   external/ (adaptadores al ERP Externo) + http/controller/ + config/
```

Regla de oro: `domain` no importa ni Spring ni JPA. La capa de aplicación
depende solo del dominio. La infraestructura implementa los puertos.

## Requisitos

- **Java 25 LTS** instalado. En este host vive en
  `/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home` (symlink `opt`,
  estable entre actualizaciones de Homebrew; evita la ruta `Cellar/<versión>`,
  que se rompe con cada `brew upgrade`).
  `JAVA_HOME` debe apuntar a esa ruta antes de invocar `./mvnw`; el `java` del
  PATH (`/usr/bin/java`) sigue siendo Java 11 y rompe `--release 25` con
  *"release version 25 not supported"*.
- Maven 3.9.14 (opcional si usas `./mvnw`; el wrapper lo descarga solo).
- **Docker** operativo — necesario para `./mvnw verify`: los tests de
  integración levantan un contenedor **SQL Server real** con Testcontainers
  (ADR-019). Sin Docker, la suite de integración no puede ejecutarse.

El contenedor MSSQL es **uno solo para todo el reactor** (ADR-020): el POM raíz
activa la reutilización de Testcontainers (`TESTCONTAINERS_REUSE_ENABLE`), así
que `shared`, `provider` y `customer` comparten la misma instancia de SQL
Server. El aislamiento de datos lo garantiza **una base de datos por módulo**
dentro de ese contenedor (`erp_bridge_it_shared`, `erp_bridge_it_provider`,
`erp_bridge_it_customer`), recreada en cada arranque de módulo.

Como el contenedor es reutilizable, **queda vivo entre builds** (no se detiene
al terminar). Para limpiarlo:

```bash
docker rm -f $(docker ps -q --filter label=org.testcontainers.reuse=true)
```

Opcional, para apuntar los tests a una instancia MSSQL **externa** en lugar
del contenedor local:

- La variable de entorno `ERP_TEST_MSSQL_URL` (o la propiedad
  `erp.test.mssql.url`) tiene prioridad sobre el contenedor. En este modo el
  soporte de test no crea ni reinicia bases de datos: la URL y las credenciales
  se usan tal cual.

### Export rápido del JDK

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
```

Recomendado persistirlo en `~/.zshrc` para no repetirlo cada sesión.

## Comandos

```bash
# Validar la estructura Maven (sin compilar)
./mvnw validate

# Compilar todo
./mvnw compile

# Ejecutar tests unitarios
./mvnw test

# Pipeline completo (compile + test + integration-test)
# Los *IT usan un único contenedor SQL Server con Testcontainers → requiere Docker
./mvnw verify

# Arrancar la aplicación
./mvnw -pl app spring-boot:run

# Empaquetar JAR ejecutable
./mvnw -pl app package
# → app/target/erp-bridge-app-0.1.0-SNAPSHOT.jar
```

Tras `spring-boot:run` el smoke test es:

```bash
curl http://localhost:8080/actuator/health
# → {"status":"UP"}
```

Swagger UI: `http://localhost:8080/swagger-ui.html` (protegido con Basic auth
contra el secreto compartido — ver §4 de `AGENTS.md`). El contrato OpenAPI
se sirve en `/v3/api-docs` (JSON) y `/v3/api-docs.yaml` (YAML); Datom lo
consume desde ahí.

Toda API REST expuesta por el bridge se documenta con **Swagger** mediante
SpringDoc OpenAPI (ver [ADR-002 §2.7 y §9](docs/architecture/adr/ADR-002-stack-tecnológico.md)).
Swagger es el **contrato vivo** que consume Datom: cada endpoint lleva
`@Tag`, `@Operation` y `@ApiResponse` (ver RNF-3 en
[`docs/requirements/SPEC.md`](docs/requirements/SPEC.md)).

## Convenciones

- **Java**: Java 25, sin Lombok. Records para DTOs y value objects. Sealed
  types para jerarquías cerradas (e.g. `Result<T,E>`).
- **Paquetes**: `com.digalco.erp.<modulo>.<capa>`.
- **Inyección**: por constructor, sin `@Autowired` en campos.
- **Logs**: SLF4J explícito, sin Lombok.
- **Tests**: JUnit 5 + Mockito + AssertJ. Slice tests Spring
  (`@WebMvcTest`, `@DataJpaTest`) y tests de integración con Testcontainers
  (módulo `test-support/`, ADR-019 + ADR-020: un único contenedor SQL Server
  para todo el reactor, con una base de datos por módulo — `shared`, `provider`
  y `customer` no comparten datos).
