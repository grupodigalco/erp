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
> - [`docs/architecture/adr/ADR-060`](docs/architecture/adr/ADR-060-convencion-nombres-mappers-y-traductores.md) — vocabulario canónico de nombres en mappers y traductores: el verbo dice la dirección (`toDomain`, `toEntity`, `updateEntity`, `toDto`, `toCommand`, `toProjection`, `toSnapshot`, `toColumn`).
> - [`docs/architecture/adr/ADR-061`](docs/architecture/adr/ADR-061-contrato-fechas-en-formato-espanol-en-el-borde-rest.md) — contrato de fechas en formato español (`dd-MM-yyyy`) único en el borde REST: una sola política en `shared/infrastructure/http/RestDateSerializationConfiguration` y ningún DTO declara `@JsonFormat` de fecha. **Rompe el contrato publicado con Datom en las fechas de los endpoints de auditoría.**
> - [`docs/architecture/adr/ADR-064`](docs/architecture/adr/ADR-064-controladores-agnosticos-al-adaptador-erp.md) — los nueve controllers REST son agnósticos al adaptador ERP activo: la vendorización vive sólo en los adaptadores secundarios y el fail-fast lo garantiza la inyección obligatoria del caso de uso (enmienda ADR-052).
> - [`docs/architecture/adr/ADR-065`](docs/architecture/adr/ADR-065-springdoc-openapi-3-2-0-compatibilidad-spring-framework-7.md) — SpringDoc OpenAPI `3.2.0`: la línea 2.x era incompatible con Spring Framework 7 y `/v3/api-docs` devolvía 500.

## Estado

### Funcionalidad

| RF | Módulo | Estado |
|---|---|---|
| RF-4 — Sincronización de cliente | `customer/` | ✅ End-to-end: `POST /api/customers/sync`, VOs tipados, mapper DTO↔domain, UPSERT JPA contra Wingest (59 columnas mapeadas de las 163 de la tabla `clientes`). [Detalle](docs/sdd-archive-customer_dto_to_domain.md) |
| RF-5 — Sincronización de proveedor | `provider/` | ✅ End-to-end: `POST /api/providers/sync`, misma arquitectura que RF-4 |
| RF-4b/4c, RF-5b/5c — Validar y borrar | `customer/`, `provider/` | ⬜ Pendiente — sin código de borrado |
| RF-6/6b/6c — Catálogo (productos) | `catalog/` | ⬜ Pendiente — módulo vacío |
| RF-7/7b/7c/7d — Albaranes de venta | `sales/` | ✅ RF-7 end-to-end: `POST /api/sales-notes/sync`, UPSERT JPA contra `albfacca`/`albfacli` de Wingest, con cuatro guards pre-persist (409 `already_invoiced`, 422 `customer_not_found`, 422 `payment_method_not_found`, 422 `product_not_found`); RF-7c ✅ `DELETE /api/sales-notes/{exercise}/{number}`, borrado en cascada de líneas y cabecera con revalidación de facturación (409 `already_invoiced`, 404 `not_found`); el ejercicio fiscal se acepta escrito con dos o cuatro dígitos y se normaliza a los dos dígitos con que Wingest lo almacena, en un único punto de la infraestructura (ADR-037); RF-7d ✅ auditoría de consistencia: `POST /api/sales-notes/audit` (nota unitaria) y `POST /api/sales-notes/audit/batch` (rango por `FECALB`, inclusivo por día y fijo en el canal `B`), comparación a nivel de columna física con el mismo normalizador en ambos lados (ADR-040); RF-7b (validación previa) ⬜ Pendiente |
| RF-8/8b/8c/8d — Albaranes de compra | `purchase/` | 🔄 En curso — RF-8: `POST /api/purchase-notes/sync`, UPSERT JPA contra `albfaccp`/`albfaclp` de Wingest, con el guard de facturación revalidado (409 `already_invoiced`); RF-8c ✅ `DELETE /api/purchase-notes/{exercise}/{number}`, borrado en cascada de líneas y cabecera (ADR-044); el ejercicio fiscal se acepta escrito con dos o cuatro dígitos y se normaliza a los dos dígitos con que Wingest lo almacena, en un único punto de la infraestructura (ADR-037); RF-8d ✅ auditoría de consistencia: `POST /api/purchase-notes/audit` (nota unitaria), comparación a nivel de columna física con el mismo normalizador en ambos lados, informe con `NOTE_MISSING_IN_ERP` en lugar de un 404 y motor de auditoría compartido en `shared/application/audit/` (ADR-045) |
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

### Cambios de contrato para Datom (2026-11-10, Lote 7 de la auditoría)

Dos cambios del contrato REST que el bridge publica a Datom **rompen** el contrato anterior.
Datom debe migrar antes de desplegar el bridge actualizado:

| Cambio | Antes | Ahora | ADR |
|---|---|---|---|
| **Fechas de los endpoints de auditoría** (`POST /api/sales-notes/audit/batch` y `POST /api/purchase-notes/audit/batch`) | ISO `yyyy-MM-dd`, por defecto del framework | **Formato español canónico**: `dd-MM-yyyy` | [ADR-061](docs/architecture/adr/ADR-061-contrato-fechas-en-formato-espanol-en-el-borde-rest.md) |
| **Hallazgos `unexpectedInErp` de la auditoría de albaranes de venta** (`POST /api/sales-notes/audit/batch`) | Cada elemento era una discrepancia con cinco componentes permanentemente nulos (`scope`, `lineNumber`, `field`, `expectedValue`, `actualValue`) y el campo `code` | Cada elemento es un hallazgo con `type`, `documentKey` y `severity` | [ADR-040 §6.2 E2](docs/architecture/adr/ADR-040-auditoria-consistencia-albaran-venta-wingest.md) |

El resto del contrato REST **no cambia**: la fecha de alta del cliente y del proveedor, las fechas
del albarán de venta y la fecha de emisión del albarán de compra ya viajaban en formato español y
siguen viajando así. Lo que cambia es que **todo el contrato habla ahora un único formato**:
`dd-MM-yyyy` para una fecha y `dd-MM-yyyy HH:mm:ss` para una fecha-hora.

Una fecha con un formato distinto del canónico se rechaza con **400** (`validation`): el bridge
no la convierte en silencio, porque inventaría un valor que el consumidor no envió.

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
└── purchase/         RF-2, RF-8, RF-8b, RF-8c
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

Toda API REST expuesta por el bridge se documenta con **Swagger** mediante
SpringDoc OpenAPI (ver [ADR-002 §2.7 y §9](docs/architecture/adr/ADR-002-stack-tecnológico.md)).
Swagger es el **contrato vivo** que consume Datom: cada endpoint lleva
`@Tag`, `@Operation` y `@ApiResponse` (ver RNF-3 en
[`docs/requirements/SPEC.md`](docs/requirements/SPEC.md)). Las rutas y los
requisitos de acceso están en **§4 de `AGENTS.md`** y en la adenda §15 de
[ADR-002](docs/architecture/adr/ADR-002-stack-tecnológico.md) (el bridge no
monta `server.servlet.context-path` ni versiona las rutas).

### Swagger y OpenAPI en local (perfil `dev`)

El perfil `dev` —el que levantan `docker compose up -d --build`
(`docker-compose.yml` y `docker-compose.prod.yml`)— sirve el bridge en el puerto
**8085**; los perfiles `prod` y `local-test` declaran el **8080**.

| Qué | URL (perfil `dev`) |
|---|---|
| Swagger UI | `http://localhost:8085/swagger-ui.html` |
| Contrato OpenAPI (JSON) | `http://localhost:8085/v3/api-docs` |
| Contrato OpenAPI (YAML) | `http://localhost:8085/v3/api-docs.yaml` |

`/swagger-ui.html` redirige a `/swagger-ui/index.html`. Los tres endpoints exigen
**Basic Auth** con el rol `DOCS_VIEWER`; en desarrollo las credenciales por
defecto son:

| Credencial | Valor | Origen |
|---|---|---|
| Usuario | `docs-viewer` | `erp.security.swagger-username` (valor por defecto) |
| Contraseña | `local-dev-token-change-me` | `erp.security.token` (en `dev`: `${API_KEY:local-dev-token-change-me}`; el `.env` del repo trae ese mismo `API_KEY`) |

```bash
curl -u docs-viewer:local-dev-token-change-me http://localhost:8085/v3/api-docs
```

El JSON y el YAML son **importables directamente en Postman** —*Import → Raw
text* pegando el documento, o *Import → Link* con la URL y autenticación Basic—
y son el mismo contrato que consume Datom. En producción la contraseña la fija
el despliegue (`erp.security.token`): las credenciales de desarrollo no sirven
allí.

## Pruebas manuales de la auditoría de albaranes de venta (RF-7d)

### Objetivo del flujo

El entorno de desarrollo permite ejercitar de forma **interactiva** el endpoint
de auditoría por lotes `POST /api/sales-notes/audit/batch` (ADR-040) contra un
**SQL Server real** levantado con Docker. La cadena completa —Docker, script de
siembra y Postman— valida dos objetivos:

1. **Camino correcto**: cuando el albarán enviado por Datom coincide con el
   almacenado en el ERP Externo, la auditoría responde `200 OK` con un informe
   **sin discrepancias**.
2. **Detección de discrepancias**: cuando el documento enviado se desvía del
   almacenado, el motor de auditoría detecta y reporta **cada tipo de
   discrepancia** prevista (cabecera, línea, nota ausente y nota de más).

La auditoría es **de sólo lectura**: no escribe, no borra y no avanza contadores
(ADR-040). Por eso es segura de repetir tantas veces como haga falta durante la
exposición.

> **Nota sobre la cabecera de autenticación.** El token viaja en la cabecera
> `Authorization` con el esquema Bearer (`Authorization: Bearer <token>`), que es
> lo que verifica `TokenAuthFilter`; **no** en una cabecera `X-API-Key`. Con la
> cabecera equivocada la respuesta es `401`.

### Paso 1 · Arranque del entorno Docker (perfil `dev`)

```bash
docker compose down -v
docker compose up -d --build
```

- `docker compose down -v` desmonta el entorno anterior **y borra el volumen
  nombrado `mssql_data`**, con lo que la base de datos arranca vacía.
- `docker compose up -d --build` construye la imagen del bridge y levanta el
  stack en segundo plano.

El stack publica **SQL Server en el puerto `1433`** y el **bridge en el puerto
`8085`** con el perfil `dev` (`SPRING_PROFILES_ACTIVE=dev`, configurado en
`app/src/main/resources/application-dev.yml`): servidor en `8085`, `DataSource`
contra el SQL Server del contenedor, `ddl-auto: update` y carga del seed
`data.sql` (cliente, formas de pago, artículos y datos de referencia).

Prerrequisito: el fichero `.env` en la raíz del repositorio, con `ACCEPT_EULA`,
`DB_PASSWORD`, `DB_NAME` y `DB_USER` (plantilla en `.env.example`). El servicio
`db-init` crea la base de datos y el servicio `app` no arranca hasta que SQL
Server está listo.

### Paso 2 · Siembra de datos iniciales con el script

```bash
./scripts/seed-and-test-sales-audit.sh
```

El script tiene un **doble propósito**:

1. **Comprobar la disponibilidad del servicio** en `http://localhost:8085`
   (sonda de `actuator/health`); si el bridge no responde, el script lo dice y
   termina sin tocar nada.
2. **Sembrar los albaranes y líneas base** en la base de datos de Docker, vía
   `POST /api/sales-notes/sync`, con los tres documentos del catálogo
   (`9101`, `9103`, `9105`). Se quedan almacenados en el ERP Externo y son
   **la referencia contra la que contrastar** después, desde Postman.
3. **Ejecutar una comprobación inicial de humo**: auditoría unitaria de un
   albarán idéntico (informe vacío), auditoría por lotes del camino feliz
   (`200` sin discrepancias) y los dos casos con discrepancias deliberadas
   (cabecera mutada y lote mutado).

El script **no borra nada**: los albaranes `9101`, `9103` y `9105` siguen
vivos en la base de datos al terminar, listos para la validación interactiva.

### Paso 3 · Validación interactiva desde Postman

| Elemento | Valor |
|---|---|
| URL base | `http://localhost:8085` |
| Método y endpoint | `POST /api/sales-notes/audit/batch` |
| Cabecera `Content-Type` | `application/json` |
| Cabecera `Authorization` | `Bearer local-dev-token-change-me` |

#### Dinámica de prueba

**a) Respuesta limpia.** Enviar el JSON base —el rango `2026-11-01` ..
`2026-11-30` y los tres albaranes tal como fueron sembrados— y comprobar que
la respuesta es `200 OK` con `discrepancies: []` en cada informe y
`unexpectedInErp: []`: el lote es consistente con lo almacenado. El cuerpo
completo está en
[`docs/design/sales/sales-note-audit-postman-payloads.md`](docs/design/sales/sales-note-audit-postman-payloads.md)
(§4.1) y los albaranes sueltos, en JSON, en
[`scripts/sales-audit/payloads/`](scripts/sales-audit/payloads/).

**b) Detección de discrepancias.** Modificar deliberadamente el JSON desde
Postman y observar cómo el motor de auditoría detecta y reporta cada tipo de
discrepancia esperada:

| Mutación sobre el JSON | Discrepancia esperada |
|---|---|
| Alterar un importe de cabecera (base imponible, IVA o total) | `HEADER_FIELD_MISMATCH` |
| Alterar el precio o la cantidad de una línea | `LINE_FIELD_MISMATCH` |
| Eliminar una línea del array `lines` | `LINE_UNEXPECTED_IN_ERP` |
| Enviar un albarán que no existe en el ERP (p. ej. `number: 9999`) | `NOTE_MISSING_IN_ERP` |
| Omitir del lote un albarán que sí está sembrado (p. ej. el `9105`) | `NOTE_UNEXPECTED_IN_ERP`, en `unexpectedInErp` |

> **Al mutar un importe de línea hay que recalcular los totales.** El dominio
> rechaza un albarán cuya base imponible no coincide con la suma de sus líneas:
> si sólo se cambia el precio de una línea, la respuesta será `422` (payload
> inválido) y no un informe de discrepancias. El script
> [`scripts/sales-audit/build-payloads.py`](scripts/sales-audit/build-payloads.py)
> hace ese recálculo por los dos casos mutados.

En ambos casos la respuesta es `200`: un informe con diferencias es un informe
correcto. `400`/`422` sólo indican un payload inválido, nunca un documento
incoherente.

### Persistencia de los datos y reinicio del entorno

Los datos sembrados **se conservan en el volumen de Docker** (`mssql_data`)
mientras el contenedor esté activo: los albaranes que la siembra dejó
persistidos siguen ahí para las siguientes pruebas, sin necesidad de volver a
sembrar.

Para **reiniciar las pruebas desde un estado completamente limpio**, basta con
volver a ejecutar `docker compose down -v` (elimina contenedores y volumen) y
repetir la siembra del Paso 2.

### Referencia

[`docs/design/sales/sales-note-audit-postman-payloads.md`](docs/design/sales/sales-note-audit-postman-payloads.md)
— catálogo completo de payloads de ejemplo (unitario y por lotes, con las
respuestas observadas en vivo) y **catálogo de códigos de discrepancia**
(`NOTE_MISSING_IN_ERP`, `NOTE_UNEXPECTED_IN_ERP`, `LINE_MISSING_IN_ERP`,
`LINE_UNEXPECTED_IN_ERP`, `HEADER_FIELD_MISMATCH`, `LINE_FIELD_MISMATCH`).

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
