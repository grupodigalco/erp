# ERP Bridge

Servicio **bridge** entre **Datom** (ERP operativo, fuente de verdad) y el **ERP
Externo** (facturación + contabilidad). El bridge es un consumidor único de JDBC
contra el ERP Externo y expone una API REST síncrona a Datom.

> Documentación arquitectónica en [`docs/`](docs/):
> - [`docs/requirements/SPEC.md`](docs/requirements/SPEC.md) — requisitos funcionales y no funcionales.
> - [`docs/architecture/adr/ADR-001`](docs/architecture/adr/ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) — patrón de comunicación y estructura.
> - [`docs/architecture/adr/ADR-002`](docs/architecture/adr/ADR-002-stack-tecnológico.md) — stack tecnológico.
> - [`docs/architecture/adr/ADR-003`](docs/architecture/adr/ADR-003-estrategia-construccion-customer.md) — estrategia de construcción del aggregate `Customer`.
> - [`docs/architecture/adr/ADR-004`](docs/architecture/adr/ADR-004-coexistencia-multiples-adaptadores-erp-externo.md) — coexistencia Wingest (JDBC) + SQLpyme (REST) como adaptadores al ERP Externo.
> - [`docs/architecture/adr/ADR-005`](docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md) — convención de adaptadores de lookup cross-module en `shared/` + patrón de proyecciones para datos de referencia (códigos postales, formas de pago).

## Estado

**Fase 0 — Bootstrap** (ADR-001 §4).

Estructura multi-módulo Maven operativa, sin lógica de negocio. La aplicación
arranca y expone `/actuator/health`. Próxima fase: RF-4 (sincronización de
clientes) en el módulo `customer`.

**Primera capacidad transversal en `shared/`** — `wingest_postal_codes`
(T-C0..T-C6, T-C8, T-C9): lookup de códigos postales siguiendo el patrón
de proyección de datos de referencia documentado en
[ADR-005](docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md).
Es consulta read-only, no lógica de dominio; el resto del bridge (RF-4..RF-8)
queda pendiente.

## Stack

| Componente | Versión |
|---|---|
| Java | 25 (LTS) |
| Maven | 3.9.14 (vía `./mvnw`) |
| Spring Boot | 4.1.0 |
| SpringDoc OpenAPI | 2.x |
| Resilience4j | 2.x |
| mssql-jdbc | 13.4.0 (referenciado, no usado en Fase 0) |

## Estructura de módulos

```
erp/
├── app/              Entry point Spring Boot + transport HTTP
├── shared/           Tipos transversales (Result<T,E>, errores base)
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
  `/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home`.
  `JAVA_HOME` debe apuntar a esa ruta antes de invocar `./mvnw`; el `java` del
  PATH (`/usr/bin/java`) sigue siendo Java 11 y rompe `--release 25` con
  *"release version 25 not supported"*.
- Maven 3.9.14 (opcional si usas `./mvnw`; el wrapper lo descarga solo).

### Export rápido del JDK

```bash
export JAVA_HOME=/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
```

Recomendado persistirlo en `~/.zshrc` para no repetirlo cada sesión.

## Comandos

```bash
# Validar la estructura Maven (sin compilar)
./mvnw validate

# Compilar todo
./mvnw compile

# Ejecutar tests (en Fase 0: smoke test del contexto Spring)
./mvnw test

# Pipeline completo (compile + test + integration-test)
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

Swagger UI: `http://localhost:8080/swagger-ui.html` (completar en Fase 1).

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
  (`@WebMvcTest`, `@DataJpaTest`) y tests de integración con Testcontainers.
