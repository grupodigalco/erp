# ADR-002: Stack Tecnológico del Bridge ERP

## Metadata

| Campo | Valor |
|---|---|
| **Estado** | Aceptado |
| **Fecha** | 2026-07-30 |
| **Sustituye a** | — |
| **Reemplazado por** | — |
| **Enmendas** | [§15](#15-adenda-2026-11-18-el-bridge-no-monta-serverservletcontext-path-y-no-versiona-las-rutas) (adenda 2026-11-18): el bridge no monta `server.servlet.context-path=/api/v1` ni versiona las rutas. |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) |

---

## 1. Contexto

El [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) estableció el patrón de comunicación (REST síncrono + bridge stateless + JDBC contra el ERP Externo) y la estructura multi-módulo. Este ADR concreta el **stack tecnológico** que materializa esa decisión:

- Versiones de Java, Spring Boot, Maven y librerías.
- Cómo acceder al SQL Server del ERP Externo (JDBC, ORM).
- Cómo separar Clean Architecture y persistencia JPA.
- Cómo documentar la API.
- Estrategia de tests.
- Decisiones de Java 25 que se aprovechan.

### Restricciones heredadas de ADR-001

- Java 25 LTS.
- Una sola conexión JDBC al ERP Externo (Microsoft SQL Server).
- Stateless bridge, sin BD propia.
- Result pattern en respuestas.
- Resilience4j en la capa de persistencia.
- Enfoque aprendizaje: código explícito, sin Lombok.

---

## 2. Decisión

### 2.1. Java 25 LTS

- **Build y runtime**: Java 25.
- **Features de Java aprovechadas explícitamente**:
  - **Records** para DTOs, Value Objects y mensajes inmutables.
  - **Sealed types** para el tipo `Result<T, E>` y jerarquías cerradas de errores.
  - **Pattern matching** (`switch` exhaustivo, `instanceof`) en casos de uso y mappers.
  - **Virtual Threads** habilitados en Spring Boot (`spring.threads.virtual.enabled=true`).
  - **`@Configuration`** con **records de configuración** inmutables (Spring Boot 4 los soporta).

### 2.2. Spring Boot 4.1.x

- Versión: línea **4.1.x** (latest stable). Spring Boot 4.x requiere Java 17 mínimo y soporta hasta Java 26.
- Trae Spring Framework 7.0.8+, Jakarta EE 10, Jackson 3 (por defecto), Tomcat 11 (Servlet 6.1).
- **No usamos Spring Cloud** (no aplica a un único servicio sin broker).
- **Starter parent** como base del POM padre (herencia para versiones y plugins).

### 2.3. Maven multi-módulo

- **Apache Maven 3.9.x** (o 4.0.x si está disponible).
- Estructura: **parent POM + 1 módulo "app" + 1 módulo "shared" + 5 módulos de negocio**.
- **BOM (Bill of Materials)** importado desde `spring-boot-dependencies` para alineación de versiones.
- **Plugins gestionados** en el parent: `maven-compiler-plugin`, `maven-surefire-plugin`, `maven-failsafe-plugin`, `spring-boot-maven-plugin`.

### 2.4. Acceso a BD: Spring Data JPA con Hibernate

- **Spring Data JPA** + **Hibernate 6.x** (transitivo de Spring Boot).
- Las **entidades JPA son separadas de las entidades de dominio**. Vivirán en `infrastructure/persistence/jpa/entity/`.
- **Mappers manuales** en `infrastructure/persistence/jpa/mapper/` que convierten JPA entity ↔ dominio. Esto preserva Clean Architecture pura: el dominio no conoce JPA, Hibernate ni SQL.
- Repositorios Spring Data (`JpaRepository`) en `infrastructure/persistence/jpa/repository/` implementan los **puertos** definidos en `application/ports/`.
- Transacciones gestionadas con `@Transactional` (Spring).
- **Connection pool**: HikariCP (incluido por defecto en Spring Boot).

### 2.5. Driver JDBC: mssql-jdbc 13.x

- Versión: **mssql-jdbc 13.4.0** (stable, soporta Java 25 LTS, últimas correcciones de seguridad y compatibilidad con SQL Server 2022/2025).
- Configuración vía `spring.datasource.url`, `username`, `password` y propiedades en `application.yml`.
- **Importante**: NO se gestiona la BD desde la aplicación (no Flyway ni Liquibase); el esquema del ERP Externo es responsabilidad del ERP Externo.

### 2.6. Resiliencia: Resilience4j 2.x

- Versión: **2.x**, integrado con Spring Boot vía `resilience4j-spring-boot` starter.
- Componentes usados:
  - **Retry** con backoff exponencial.
  - **Circuit Breaker** sobre las llamadas al ERP Externo.
- Configuración por servicio en `application.yml` bajo `resilience4j.*`.
- Métricas expuestas vía Spring Boot Actuator + Micrometer.

### 2.7. Documentación API: SpringDoc OpenAPI 2.x

- Versión: **SpringDoc OpenAPI 2.x** (compatible con Spring Boot 4.x).
- Endpoints:
  - Swagger UI: `/swagger-ui.html`
  - OpenAPI JSON: `/v3/api-docs`
  - OpenAPI YAML: `/v3/api-docs.yaml`
- Anotaciones Jakarta (`@Operation`, `@Schema`, `@ApiResponse`) en DTOs y controllers.
- Documentación agrupada por módulo (tag `@Tag("customer")`, `@Tag("sales")`, etc.).

### 2.8. Validación: Jakarta Bean Validation

- **Hibernate Validator** (transitivo de Spring Boot) usando **Jakarta Bean Validation 3.x**.
- Anotaciones en DTOs de entrada (`@NotNull`, `@Size`, `@Pattern`, etc.).
- Controllers con `@Valid` en parámetros.

### 2.9. Logging: Logback

- **Logback** (default de Spring Boot), configuración vía `logback-spring.xml` por perfil.
- Formato JSON en producción (`logstash-logback-encoder` opcional si se necesita), texto en dev.
- Niveles: `INFO` por defecto, `DEBUG` en perfil `dev`, `WARN` para librerías externas ruidosas.

### 2.10. Testing

| Componente | Versión | Uso |
|---|---|---|
| **JUnit 5 (Jupiter)** | 5.11.x | Framework principal |
| **Mockito** | 5.x | Mocks para unit tests |
| **AssertJ** | 3.26.x | Aserciones fluidas |
| **Testcontainers** | 1.20.x | SQL Server real para tests de integración |
| **Spring Boot Test** | (transitivo) | `@SpringBootTest`, `@DataJpaTest`, etc. |
| **Spring Cloud Contract** | (no usado) | — |

### 2.11. Sin Lombok

- **Lombok NO se incluye** en ninguna dependencia.
- Justificación pedagógica: el código debe ser explícito para entender qué hace cada clase.
- Estrategia para no morir de boilerplate:
  - **Records** para DTOs y value objects (auto-generan getters, equals, hashCode, toString).
  - **Java IDE code generation** (IntelliJ: Alt+Insert / Cmd+N) para clases no-record.
  - **Constructores con parámetros** explícitos en use cases.

### 2.12. Virtual Threads habilitados

- `spring.threads.virtual.enabled=true` en `application.yml`.
- `spring.main.keep-alive=true` para evitar que la JVM termine prematuramente.
- Implicación: las propiedades `spring.task.execution.pool.*` no surten efecto — Spring Boot usa el executor de virtual threads de la JVM.

---

## 3. Versiones Específicas

| Componente | Versión | Notas |
|---|---|---|
| Java | 25 (LTS) | Build + runtime |
| Maven | 3.9.x | — |
| Spring Boot | 4.1.x | Latest stable, Jakarta EE 10 |
| Spring Framework | 7.0.8+ | Transitivo de Spring Boot 4.1 |
| Hibernate | 6.x | Transitivo de Spring Boot |
| mssql-jdbc | 13.4.0 | Stable, soporta Java 25 |
| HikariCP | (transitivo) | Connection pool default de Spring Boot |
| Resilience4j | 2.x | `resilience4j-spring-boot` |
| SpringDoc OpenAPI | 2.x | Compatible con Spring Boot 4 |
| Jackson | 3.x | Default en Spring Boot 4 |
| Hibernate Validator | (transitivo) | Jakarta Bean Validation 3 |
| Logback | (transitivo) | Default de Spring Boot |
| JUnit 5 | 5.11.x | Jupiter |
| Mockito | 5.x | — |
| AssertJ | 3.26.x | — |
| Testcontainers | 1.20.x | Para SQL Server |

---

## 4. Estructura Maven

### 4.1. Módulos

```
erp/
├── pom.xml                 (parent — gestión de versiones, plugins, módulos)
├── app/                Módulo de aplicación (punto de entrada Spring Boot)
├── shared/             Utilidades comunes (Result, errores base, constantes)
├── customer/           RF-4, RF-4b, RF-4c
├── provider/           RF-5, RF-5b, RF-5c
├── catalog/            RF-6, RF-6b, RF-6c
├── sales/              RF-1, RF-3, RF-7, RF-7b, RF-7c
└── purchasing/         RF-2, RF-8, RF-8b, RF-8c
```

> **Justificación de `app`**: el `@SpringBootApplication` debe vivir en un único módulo para evitar conflictos de auto-configuración y simplificar el empaquetado. Este módulo ensambla los demás y aporta la capa de transporte HTTP.

### 4.2. Estructura interna por módulo

```
<módulo>/
├── pom.xml
└── src/
    ├── main/
    │   └── java/
    │       └── com.empresa.erp.<módulo>/
    │           ├── domain/
    │           │   ├── entities/         (POJOs / records puros)
    │           │   └── valueobjects/     (records inmutables)
    │           ├── application/
    │           │   ├── usecase/          (interfaces + impl)
    │           │   ├── ports/            (input/output ports)
    │           │   └── dto/              (records inmutables)
    │           └── infrastructure/
    │               ├── persistence/
    │               │   ├── jpa/
    │               │   │   ├── entity/   (entidades JPA con @Entity)
    │               │   │   ├── mapper/   (conversión domain ↔ JPA)
    │               │   │   └── repository/ (Spring Data JpaRepository)
    │               ├── http/
    │               │   └── controller/   (REST controllers, en módulos con RF de HTTP)
    │               └── config/           (configuración Spring del módulo)
    └── test/
        ├── java/                          (unit tests)
        └── resources/                     (application-test.yml, fixtures)
```

### 4.3. Estrategia de dependencias entre módulos

| Módulo | Puede depender de |
|---|---|
| `shared` | Spring Core mínimo (nada de Web, Data, etc.) |
| `customer / provider / catalog / sales / purchasing` | `shared`, Spring Data JPA, Jakarta Bean Validation |
| `app` | Todos los módulos de negocio + Spring Boot Starter Web + SpringDoc + Resilience4j |

> **Regla de oro**: el dominio (`domain/`) NO depende de ningún módulo de Spring ni de infraestructura. Solo de Java estándar.

---

## 5. Clean Architecture: Capas y Dependencias

### 5.1. Reglas de dependencia

```
┌─────────────────────────────────────────┐
│          infrastructure/                │
│   (Spring, JPA, HTTP, Resilience4j)     │
│                  ▲                      │
│                  │ implementa ports     │
│                  │                      │
│          application/                   │
│   (use cases, ports, dto)               │
│                  ▲                      │
│                  │ usa entidades        │
│                  │                      │
│             domain/                     │
│   (entities, value objects)             │
└─────────────────────────────────────────┘
```

- `domain` no importa nada de `application` ni `infrastructure`. Es Java puro: **ninguna** familia de framework —ni Spring, ni JPA/Hibernate, ni Jakarta/Javax Validation, ni Jackson, ni Lombok— puede aparecer en un import, un static import o un uso completamente cualificado. La única anotación admitida en el dominio es `@Override`.
- `application` no importa nada de `infrastructure`. Solo `domain` y `shared`. Puede usar `jakarta.validation` en sus DTOs (validación de la request HTTP), pero no Spring ni JPA.
- `infrastructure` implementa los puertos de `application` y mapea DTOs ↔ entidades.

### 5.2. Separación de entidades: Domain vs JPA

```
infrastructure/persistence/jpa/entity/ClienteJpaEntity.java   ← @Entity, mutable, con @Id, @Column
domain/entities/Cliente.java                                   ← POJO puro, identidad + comportamiento
infrastructure/persistence/jpa/mapper/ClienteJpaMapper.java    ← toDomain() / toJpaEntity()
```

- Las **entidades JPA** son objetos de infraestructura mutable (Hibernate las necesita así).
- Las **entidades de dominio** son POJOs con identidad (id) y comportamiento (métodos de dominio).
- El **mapper** convierte entre ambas. Sin Lombok, pero trivial de escribir.
- **Ventaja**: el dominio no depende de JPA, se puede testear sin Hibernate, y un cambio de esquema SQL solo afecta al mapper + entity.

### 5.3. Tipo `Result<T, E>`

Se define en `shared` con sealed types:

```java
// Solo documentamos la forma; el código va en ADR-003 o al implementar.
public sealed interface Result<T, E> permits Result.Ok, Result.Error {}

public record Ok<T, E>(T value) implements Result<T, E> {}
public record Error<T, E>(E cause) implements Result<T, E> {}
```

- Cada módulo define su propio tipo de error (e.g., `CustomerSyncError` en `customer`, etc.).
- Los use cases devuelven `Result<T, ErrorXxx>`.
- Los controllers mapean `Result` → HTTP status con un `ResultMapper` global en `app`.

### 5.4. Pureza del dominio y su guarda

- El dominio es Java puro: **ninguna** familia de framework —`org.springframework.`,
  `jakarta.persistence.`, `jakarta.validation.`, `javax.validation.`,
  `com.fasterxml.jackson.`, `org.hibernate.`, `lombok.`— puede aparecer en un import, un
  static import o un uso completamente cualificado de un fichero de `domain/`.
- La detección la posee **una sola vez** el escáner compartido
  `test-support/.../architecture/LayerDependencyScanner.java`
  (`domainFrameworkReferences` / `applicationFrameworkReferences`), que es consciente de
  comentarios y de literales: una mención en un comentario o en un texto no es una
  violación; un import, un static import y un uso cualificado **sí** lo son.
- La regla la verifica el build en los seis módulos de negocio (`shared`, `customer`,
  `provider`, `catalog`, `sales`, `purchase`) mediante sus guard tests de arquitectura. El
  escáner falla en voz alta si la capa escaneada no contiene ningún fichero: una guarda
  que no escanea nada no vigila nada.
- La capa `application` conserva un vocabulario **más estrecho** (`org.springframework.` y
  `jakarta.persistence.`): sus DTOs llevan las anotaciones de Jakarta Bean Validation por
  diseño (§5.1 y la skill `clean-architecture` §4).
- `app/` no tiene capa de dominio: la guarda no se aplica ahí.

---

## 6. Convenciones de Código

- **Packages**: `com.empresa.erp.<módulo>.<capa>` (minúsculas, singular en `domain/entities/Cliente.java`, plural en colecciones si aplica).
- **Nombres de clases**:
  - Entidades de dominio: sustantivo singular (`Cliente`, `Producto`).
  - Use cases: `SincronizarClienteUseCase`, `ValidarEliminacionClienteUseCase` (interfaz + sufijo `UseCase`).
  - Implementaciones: `SincronizarClienteUseCaseImpl`.
  - Controllers: `ClienteController`, `ProductoController`.
  - JPA entities: sufijo `JpaEntity` (`ClienteJpaEntity`).
  - Mappers: sufijo `JpaMapper` (`ClienteJpaMapper`).
  - Repositorios JPA: sufijo `JpaRepository` (`ClienteJpaRepository`).
- **Records** para DTOs (`ClienteDto`, `SincronizarClienteRequest`).
- **Records** para value objects inmutables (`CodigoCliente`, `Nif`, `Email`).
- **Sin `Optional<>` en entidades de dominio**; `Optional` solo en APIs públicas (returns de use cases).
- **Inyección por constructor** (no `@Autowired` en campos).
- **Logger** SLF4J: `private static final Logger log = LoggerFactory.getLogger(MiClase.class);` — explícito, sin Lombok.

---

## 7. Estrategia de Testing

### 7.1. Niveles

| Nivel | Anotación Spring | Alcance |
|---|---|---|
| **Unit test** | Ninguna | Una clase, sin Spring. Mockito para puertos. |
| **Slice test** | `@DataJpaTest`, `@WebMvcTest`, etc. | Una capa (JPA, Web) con auto-configuración mínima. |
| **Integration test** | `@SpringBootTest` | Toda la app levantada, con Testcontainers. |

### 7.2. Convenciones

- **Naming**: `<Clase>Test` para unit, `<Clase>IT` para integration (maven-failsafe-plugin los ejecuta en `verify`).
- **Paquete espejo**: `src/test/java/...` en el mismo package que la clase testeada.
- **Test de use case**: mockean los puertos (`Repository`, `ExternalService`); nunca usan Spring.
- **Test de adapter JPA**: con Testcontainers SQL Server (no H2 — el esquema del ERP Externo no es compatible).
- **Test de controller**: `@WebMvcTest` con `MockMvc`.
- **Assertion library**: AssertJ (`assertThat(...).isEqualTo(...)`).

### 7.3. Coherencia con Clean Architecture

- Las dependencias de los tests reflejan las dependencias del código:
  - Test de `domain/` → solo JUnit + AssertJ.
  - Test de `application/usecase/` → JUnit + Mockito + AssertJ.
  - Test de `infrastructure/persistence/` → JUnit + Spring Boot Test + Testcontainers + AssertJ.

---

## 8. Configuración de Aplicación

### 8.1. Perfiles

- `default`: configuración base (no se usa en ningún entorno real).
- `dev`: logging DEBUG, sin métricas, connection pool pequeño.
- `test`: configuración para tests (no se carga; los tests usan `@TestPropertySource`).
- `prod`: logging JSON, métricas habilitadas, pool dimensionado, timeouts ajustados.

#### Estructura de ficheros

Adoptamos **ficheros separados por perfil** (Forma A), traduciendo 1:1 el patrón que el equipo ya usa con `.properties`:

```
src/main/resources/
├── application.yml          ← configuración base común
├── application-dev.yml      ← overrides para dev
├── application-test.yml     ← overrides para test
└── application-prod.yml     ← overrides para prod
```

Spring Boot los carga automáticamente con la **misma precedencia** que con `.properties`. Esto permite:

- Diffs limpios cuando solo cambia un perfil (por ejemplo, una URL de BD).
- Mantener la convención del equipo de comentar/descomentar líneas de `spring.profiles.active` en `application.yml` para cambiar de entorno en desarrollo.
- Escalar a múltiples perfiles de producción (`prod`, `prod2`, `prod3`, `prod4`...) sin inflar un solo archivo.

#### Variables de entorno

Las variables de entorno se referencian con `${VAR}` o `${VAR:default}` en cualquier YAML, igual que en `.properties`:

```yaml
spring:
  datasource:
    url: ${ERP_EXTERNO_URL:jdbc:sqlserver://localhost:1433;databaseName=ERPExterno}
    username: ${ERP_EXTERNO_USER:sa}
    password: ${ERP_EXTERNO_PASSWORD:}
```

Mecanismos disponibles:

| Mecanismo | Ejemplo |
|---|---|
| Variable de entorno directa | `ERP_EXTERNO_URL=jdbc:...` → `${ERP_EXTERNO_URL}` |
| Valor por defecto | `${ERP_EXTERNO_URL:jdbc:...}` |
| SpEL (expresión) | `#{${MAX_POOL_SIZE:10} * 2}` |
| `SPRING_APPLICATION_JSON` | Variable con JSON que Spring Boot parsea como parte de la config |
| Auto-relajado de Spring Boot | `spring.datasource.url` ↔ `SPRING_DATASOURCE_URL` (mayúsculas + `_`) sin necesidad de `${...}` |
| Línea de comandos | `--spring.datasource.url=jdbc:...` |

Para variables propias (no estándar de Spring), como `ERP_EXTERNO_*`, se usa siempre `${...}` explícito.

### 8.2. `application.yml` base (en `app`)

```yaml
spring:
  application:
    name: erp-bridge
  datasource:
    url: ${ERP_EXTERNO_URL:jdbc:sqlserver://...}
    username: ${ERP_EXTERNO_USER:}
    password: ${ERP_EXTERNO_PASSWORD:}
    driver-class-name: com.microsoft.sqlserver.jdbc.SQLServerDriver
  jpa:
    hibernate:
      ddl-auto: none      # el esquema lo gestiona el ERP Externo
    properties:
      hibernate:
        dialect: org.hibernate.dialect.SQLServerDialect
        format_sql: false
  threads:
    virtual:
      enabled: true
  main:
    keep-alive: true

server:
  port: 8080
  servlet:
    context-path: /api/v1    # prefijo común a todos los endpoints REST

springdoc:
  swagger-ui:
    path: /swagger-ui.html
  api-docs:
    path: /v3/api-docs

resilience4j:
  retry:
    instances:
      erpExterno:
        max-attempts: 3
        wait-duration: 500ms
        exponential-backoff-multiplier: 2.0
  circuitbreaker:
    instances:
      erpExterno:
        sliding-window-size: 10
        failure-rate-threshold: 50
        wait-duration-in-open-state: 30s
```

> Notas sobre este YAML:
> - `server.servlet.context-path=/api/v1` aplica el prefijo a todos los controllers. Alternativa: anotación `@RequestMapping("/api/v1")` por controller.
> - `springdoc.swagger-ui.path` queda bajo `/api/v1/swagger-ui.html` por el context-path. Si se quiere fuera, usar `springdoc.swagger-ui.try-it-out-enabled` con un path absoluto separado.
> - Este bloque es solo referencia de la forma final; el código real va en `application.yml` al implementar.

---

## 9. Documentación API

- **Swagger UI**: `/swagger-ui.html` — interfaz humana, navegable, agrupada por `@Tag`.
- **OpenAPI JSON**: `/v3/api-docs` — contrato consumible por Datom u otros clientes.
- **OpenAPI YAML**: `/v3/api-docs.yaml`.
- **Anotaciones recomendadas**:
  - `@Tag(name = "customer")` en controllers.
  - `@Operation(summary = "Sincronizar cliente")` en cada método.
  - `@ApiResponse(responseCode = "200", ...)` en cada respuesta posible.
  - `@Schema(description = "...")` en cada campo de los records DTO.

---

## 10. Versionado de API

- **Prefijo en URL**: `/api/v1/...`
  - Ejemplos: `POST /api/v1/customers`, `GET /api/v1/sales/invoices`.
- Definido vía `server.servlet.context-path=/api/v1` en `application.yml` (afecta a todos los controllers) o vía `@RequestMapping("/api/v1")` por controller (más explícito).
- Cuando se introduzca la v2, conviven durante un periodo de deprecación documentado en un ADR-003 futuro.

---

## 11. Consecuencias

### 11.1. Positivas

- **Stack moderno y LTS**: Java 25 + Spring Boot 4.1 reflejan el estado del arte y reciben soporte a largo plazo.
- **Virtual Threads**: simplifica el modelo de concurrencia, alineado con RNF-1 (30 ops concurrentes).
- **Sealed types para Result**: aprovecha features modernas, type-safe, exhaustivo en `switch`.
- **Clean Architecture respetada**: separación domain/application/infrastructure con verificación por el compilador (records, sealed types, módulos separados).
- **JPA separado del dominio**: testabilidad del dominio sin Hibernate, evolución del esquema SQL aislada al mapper.
- **SpringDoc OpenAPI**: contrato visible y consumible desde Datom.
- **Resilience4j con Spring Boot**: configuración declarativa en YAML, métricas integradas.
- **Sin Lombok**: código explícito, mejor para el aprendizaje y la comprensión profunda.

### 11.2. Negativas

- **Spring Boot 4.1.x es muy reciente**: menos tutoriales, ejemplos y Stack Overflow que para 3.x. Riesgo de descubrir breaking changes ocultos.
- **mssql-jdbc 13.x**: cambio mayor respecto al 8.2.x del que parte el proyecto. Posibles incompatibilidades con SQL Server antiguos (requiere 2014+).
- **Más boilerplate sin Lombok**: DTOs y entities requieren escribir getters/setters manualmente. Mitigado con records y generación de IDE.
- **JPA añade una capa de indirección**: el mapper entre JPA entity y domain entity es trabajo extra. Compensa en mantenibilidad a largo plazo.
- **mssql-jdbc + JPA requiere SQL Server moderno**: no funciona con versiones <SQL Server 2014 (en la práctica 2019+).
- **Virtual threads en tests**: comportamiento sutilmente distinto al de platform threads; algunos bloqueos (JDBC síncrono) podrían pin virtual threads. Se debe monitorizar con JFR.
- **SpringDoc 2.x con Spring Boot 4.x**: compatibilidades de versiones a verificar al fijar versiones exactas.

---

## 12. Alternativas Consideradas

### Alternativa A — Spring JDBC en lugar de JPA

**Rechazada** por decisión explícita del equipo. JPA aporta migraciones más cómodas cuando cambian entidades complejas (entregas a cuenta, albaranes con líneas) y abstrae el SQL repetitivo. El coste de la separación domain↔JPA es aceptable para mantener Clean Architecture.

### Alternativa B — Lombok activado

**Rechazada** por decisión explícita (enfoque aprendizaje). El equipo prefiere código explícito que muestre getters, setters y constructores. Si en un futuro la verbosidad resulta costosa, abrir ADR-00X.

### Alternativa C — Spring Boot 3.5.x en lugar de 4.1.x

**Considerada y rechazada**. Spring Boot 4.1 es la línea actual, recibe soporte activo y aprovecha Spring Framework 7, Jackson 3 y Jakarta EE 10 plenamente. Spring Boot 3.5 seguiría siendo válido pero quedaría en la generación anterior.

### Alternativa D — jOOQ en lugar de JPA

**Rechazada**. jOOQ es excelente para SQL type-safe pero su modelo encaja mejor con JDBC directo. Con JPA + Hibernate, tenemos mapeo automático y migraciones más cómodas. jOOQ requeriría generar código desde el esquema del ERP Externo, lo que añade tooling.

### Alternativa E — Project Reactor / WebFlux

**Rechazada**. La API es REST síncrona (decisión de ADR-001); no se justifica un stack reactivo. Virtual Threads ya cubren las necesidades de concurrencia (RNF-1: 30 ops concurrentes).

### Alternativa F — MapStruct para mapeos automáticos

**Rechazada**. Coherente con la decisión "sin Lombok": preferimos mapeos manuales explícitos. Los mappers domain↔JPA y DTO↔domain son pocos y pequeños.

---

## 13. Criterios de Revisión

Este ADR debe reevaluarse cuando se cumpla **cualquiera** de:

1. **Spring Boot 4.2.x o 5.x** sale con cambios que afecten la API o configuración actual (revisar al subir versión).
2. **Java 25 pierde soporte LTS** (no antes de 2030) — pero en tal caso será un nuevo ADR.
3. **Hibernate o JPA** publican una nueva especificación que cambie el modelo (e.g., Jakarta Data).
4. **mssql-jdbc 14.x** aparece con cambios incompatibles.
5. **El esquema del ERP Externo** requiere features no soportadas por Hibernate (e.g., tipos JSON nativos, vector columns) — valorar jOOQ.
6. **El volumen** crece hasta un punto en que el modelo bloqueante de JPA afecte latencia — valorar JDBC directo o read replicas.
7. **Surge necesidad de WebFlux / SSE** para operaciones largas (e.g., generación de PDFs muy pesados).
8. **Lombok se reconsidera** por motivos de productividad del equipo.

---

## 14. Trabajo futuro

- **ADR-003**: Detalle del versionado y deprecación de la API REST (cuándo abrir v2, cómo avisar, política de compatibilidad).
- **ADR-00X**: Cuando se aborden RF-9..RF-12, revisar si las decisiones aquí tomadas (JPA, Resilience4j, Result pattern) siguen siendo las óptimas.
- **Configuración externa**: considerar externalización de configuración a Consul / Spring Cloud Config si el número de instancias crece.
- **Observabilidad**: completar con tracing distribuido (OpenTelemetry) cuando haya múltiples instancias.

---

## 15. Adenda (2026-11-18): el bridge no monta `server.servlet.context-path` y no versiona las rutas

> Esta adenda **no reescribe** §1 a §14: quedan como registro histórico de la decisión y de
> su razonamiento. Sólo **añade** el estado factual posterior: lo que hoy expone la
> aplicación.

### 15.1 Qué es cierto hoy

**§10 (Versionado de API) describe un prefijo `/api/v1/...` que la aplicación no monta.**
El estado real es:

| Elemento | Estado real | Evidencia |
|---|---|---|
| `server.servlet.context-path` | **No declarado** en ningún perfil (`application.yml`, `-dev`, `-prod`, `-test`, `-local-test`) | `app/src/main/resources/` |
| Prefijo de las rutas REST | **`/api/...` declarado por controller**, no por el contexto del servlet | `@RequestMapping("/api/customers")`, `("/api/providers")`, `("/api/products")`, `("/api/sales-notes")`, `("/api/purchase-notes")` |
| Versión en la ruta | **Ninguna**: no hay `/v1` (ni `/api/v1`) en ninguna ruta expuesta | los nueve controllers + `docs/openapi/customer-sync-openapi.{json,yaml}` (`"/api/customers/sync"`) |
| Endpoints OpenAPI | **En la raíz del servidor**: `/swagger-ui.html`, `/v3/api-docs`, `/v3/api-docs.yaml` | `springdoc.*.path` en `application.yml`; `SecurityConfig`; `SwaggerSecurityTest` de `customer/` y `provider/` |

Consecuencia: una ruta del bridge se ve como `POST /api/customers/sync` o
`POST /api/sales-notes/sync`, mientras que el contrato OpenAPI que consume Datom se
sigue leyendo en `/v3/api-docs` (raíz).

### 15.2 Por qué consta aquí

La mención a `/api/v1` de §10 fue la causa de que `AGENTS.md §4` y la skill
`swagger-contracts` documentaran un prefijo inexistente, desalineado del contrato ya
publicado con Datom. La adenda fija el estado factual sin reescribir el texto original:
**§10 queda como registro histórico de una decisión que nunca se aplicó**.

### 15.3 Alcance y seguimiento

1. La política de versionado de la API REST sigue **pendiente** del ADR-003 previsto en
   §14 — no se prejuzga aquí cómo ni cuándo se versionaría.
2. **No se introduce ahora** `server.servlet.context-path`: hacerlo desplazaría los
   endpoints OpenAPI (`/v3/api-docs`, `/swagger-ui.html`) que Datom ya consume, rompiendo
   el contrato publicado. Si algún día se adoptase, sería una decisión con ADR propio y
   coordinación previa con Datom.
3. `AGENTS.md §4`, la skill `swagger-contracts` y la skill `jpa-repository-conventions`
   quedan alineadas con esta adenda.
