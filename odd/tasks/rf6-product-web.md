---
id: rf6-product-web
module: catalog
title: "Capa HTTP/Web de RF-6: ProductController, contrato Swagger y tests de slice para productos"
status: closed
updated: 2026-10-26
rf: RF-6
---

# Feature: rf6-product-web

## Objective

Exponer RF-6 (sincronización de productos con el ERP Externo) por HTTP: crear
`ProductController` en `com.digalco.erp.catalog.infrastructure.http.controller`,
con el **mismo patrón** que `CustomerController` y `ProviderController`
(`@Tag`, `@Operation`, `@ApiResponses`, `ResultMapper.toResponse`, switch
exhaustivo sobre `ErrorSincronizacion`, log saneado), y cubrirlo con tests de
slice MockMvc (200 / 422 / 503 / 404 / 400), test de seguridad (401 sin token) y
un test de flujo end-to-end contra el slice real de `catalog/`.

## Problem

`catalog/` tiene el dominio, la capa de aplicación y la infraestructura
(adaptador Wingest) cerrados, pero **cero superficie HTTP**: el directorio
`catalog/src/main/java/com/digalco/erp/catalog/infrastructure/http/controller/`
está vacío (sólo `.gitkeep`). Datom no tiene forma de sincronizar productos.

Además hay un **bloqueo de seguridad conocido**: la cadena de
`shared/infrastructure/security/SecurityConfig.java` cierra con
`.anyRequest().denyAll()` y sólo whitelist
`/api/customers/**` y `/api/providers/**`. Un endpoint nuevo bajo
`/api/products/**` **devolvería 403 en producción** sin tocar esa lista.

## Scope

**In:**

- `catalog/src/main/java/com/digalco/erp/catalog/infrastructure/http/controller/ProductController.java`
  — `@Tag(name = "catalog")`, `@RestController`, `@RequestMapping("/api/products")`,
  `@ConditionalOnBean(ErpCatalogGateway.class)`, inyección por constructor de
  `SyncProductUseCase`, `@PostMapping("/sync")` con
  `@Valid @RequestBody ProductDto`, log con `LogSanitizer.sanitize(dto)`,
  `@Operation` + `@ApiResponses` (200, 400, 401, 404, 422, 503), mapeo con
  `ResultMapper.toResponse(...)` y switch exhaustivo sobre
  `com.digalco.erp.catalog.application.usecase.ErrorSincronizacion`
  (`ValidationError` → 422 con body `{"error":"validation","message":...}`,
  `NotFound` → 404, `TechnicalError` → 503).
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/security/SecurityConfig.java`
  — whitelist de `/api/products/**` con `.authenticated()`.
- `catalog/src/test/java/com/digalco/erp/catalog/infrastructure/http/controller/`
  — aplicación de test del módulo, tests de slice MockMvc del controller,
  test de seguridad y test de flujo end-to-end.
- `odd/README.md` — fila nueva en la sección `catalog`.

**Out:**

- `ProductDto` (ya existe, con `@Schema` en los 10 campos). **No se toca.**
- `catalog/application/` y `catalog/domain/` — cerrados en
  `rf6-product-application` y `rf6-product-domain`.
- `WingestCatalogGateway`, entidades JPA y repositorios — cerrados en
  `rf6-product-infrastructure`.
- `app/` — `ErpBridgeApplication` ya escanea `com.digalco.erp` y ya depende de
  `erp-bridge-catalog`; el controller se auto-registra.
- RF-6b / RF-6c (validación de borrado y borrado en el ERP Externo).
- Refactor de la jerarquía de errores duplicada por módulo
  (`audit-finding-9-error-hierarchy-defer`, estado `deferred`): **no se toca**.
- Bean Validation (`@NotNull`, `@Valid`) en `ProductDto` — ver §Design decisions 4.

## Constraints

- **Java 25** (`JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`).
- **Sin Lombok** (AGENTS.md §3, §10). Records para DTOs.
- **Sin Javadoc**; sólo comentarios `//` que expliquen un *porqué* no evidente.
- **Inyección por constructor**, sin `@Autowired` en campos.
- **El VO posee su invariante** (AGENTS.md §10): el DTO y el caso de uso no validan.
- **El controller sólo anota y delega**: el mapeo de `Result<T, E>` a status
  vive en `ResultMapper` (`shared/infrastructure/http/ResultMapper.java`) y el
  switch de errores en el propio controller, como en `customer` y `provider`.
- **TDD estricto** (`tdd-strict`): test rojo observado por aserción antes del
  código de producción; mocks sólo del puerto externo (`ErpCatalogGateway`); el
  controller es el SUT y corre de verdad.
- **Sin commits automáticos** (AGENTS.md §9): el owner decide el commit.
- **Sin cambios de contrato HTTP fuera de `catalog`**: no se toca `shared/`
  salvo la whitelist de seguridad, que es el mínimo imprescindible para que el
  endpoint no sea denegado.

## Design decisions

1. **Ruta `/api/products`, no `/api/catalog`.** Convención de los módulos
   hermanos: `/api/<plural de la entidad>` (`/api/customers`,
   `/api/providers`). El `@Tag` sí sigue la convención de **módulo**
   (`catalog`), según `swagger-contracts` §2. Ruta y tag responden a ejes
   distintos: la ruta nombra la entidad, el tag nombra el módulo.
2. **El slice de test es el del proyecto (`@SpringBootTest(classes = ...) +
   `@AutoConfigureMockMvc` + aplicación de test del módulo), no `@WebMvcTest`.**
   El repo tiene **cero** `@WebMvcTest` y **dos** suites de controller
   (`CustomerControllerSyncTest`, `ProviderControllerSyncTest`) con ese patrón.
   Además `@WebMvcTest` no encaja con `@ConditionalOnBean(ErpCatalogGateway.class)`
   sobre el controller: en un slice WebMvc la condición se evalúa antes de que
   exista la definición del bean del puerto, y el controller ni siquiera se
   registra. El patrón del proyecto resuelve eso registrando el controller como
   `@Bean` en una `@TestConfiguration`, que es exactamente lo que hay que hacer.
   El slice sigue siendo MockMvc puro (sin base de datos, sin Testcontainers).
3. **El bean `SyncProductUseCase` se registra explícitamente en la aplicación
   de test**, en lugar de confiar en `CatalogConfiguration`
   (`@ConditionalOnBean(ErpCatalogGateway.class)`). Por el mismo motivo de
   orden de evaluación de condiciones, el `@Bean` del puerto mock en la
   `@TestConfiguration` todavía no es visible cuando se evalúa la condición de
   `CatalogConfiguration`. El wiring de `CatalogConfiguration` son dos líneas y
   tiene su propio valor en el test del módulo.
4. **`ProductDto` se queda sin Bean Validation** → un payload incompleto
   (p. ej. `sku` ausente) **no** produce 400: deserializa bien y la invariante
   la viola el value object, que el caso de uso traduce a
   `ValidationError` → **422**. Es la decisión ya cerrada en
   `rf6-product-application` ("la invariante la posee el VO") y la semántica
   422 ("petición bien formada que viola una regla de negocio") es la correcta
   para un campo ausente en el dominio. El 400 queda para JSON mal formado.
   **Consecuencia para Datom**: el contrato 400/422 de `catalog` difiere del de
   `customer` (que sí tiene `@NotNull` en el DTO). Queda anotado aquí para que
   el owner lo confirme o lo revierta en una feature aparte.
5. **`LogSanitizer.sanitize(dto)` se mantiene aunque sea un no-op de enmascarado**
   para `ProductDto` (ninguno de sus campos está en el conjunto de PII
   `vatNumber`/`email`/`phone`). Da simetría con los controllers hermanos y una
   línea de log estructurada del payload.
6. **El flujo end-to-end se testea contra el slice real**: controller real +
   `SyncProductUseCaseImpl` real + `ProductApplicationMapper` real + VOs reales
   + `ErpCatalogGateway` mockeado (única dependencia externa). Así se cubre de
   verdad la traducción `DomainException` → `ValidationError` → 422, que un test
   con el caso de uso mockeado no puede demostrar.
7. **El test de flujo se llama `ProductSyncFlowTest` (surefire), no `*IT`.**
   `tdd-strict` §6 reserva el sufijo `IT` para tests con Testcontainers; este
   test no toca base de datos. Precedente: `CustomerControllerSyncTest`.

## Task checklist

- [x] **T1** — Feature document + índice ODD (`odd/tasks/rf6-product-web.md`,
      `odd/README.md` sección `catalog`).
- [x] **T2** — `SecurityConfig`: whitelist de `/api/products/**`
      (`.authenticated()`), en `shared/`. Una línea.
- [x] **T3** — Tests de slice MockMvc de `ProductController` (rojo primero):
      200 con DTO serializado, 422 con body `{"error":"validation","message":...}`,
      503, 404, 400 por JSON mal formado, log saneado, idempotencia.
- [x] **T4** — `ProductController` (verde de T3).
- [x] **T5** — Test de seguridad: sin token → 401, token inválido → 401,
      token válido → 200.
- [x] **T6** — Test de flujo end-to-end contra el slice real
      (`ProductSyncFlowTest`): 200 con el producto rehidratado, 422 con
      invariante de dominio violada de verdad, 503 por fallo de persistencia.
- [x] **T7** — Regresión: `./mvnw -pl catalog test` y `./mvnw -pl shared test`
      en verde; `./mvnw clean verify` en verde (requiere Docker).
- [x] **T8** — Revisión nativa (RDD): el owner ha **declinado** el consent del
      ciclo de revisión nativa (`consent/v3`, `risk_level: high`). El ciclo queda
      cerrado sin registro de revisión; el delivery sigue bajo la política
      ordinaria del repositorio. El commit de work unit queda para el owner
      (AGENTS.md §9).

## TDD mode

**Aplicable (estricto).** Secuencia por unidad:

1. Se crean primero las **firmas públicas** de producción (`ProductController`
   con el método vacío, sin la lógica de mapeo), para que la primera compilación
   del test no rompa y el rojo sea **por aserción**, no por error de compilación.
2. Test rojo observado (fallo de aserción).
3. Implementación mínima → verde.
4. Refactor con los tests en verde.

## Acceptance criteria

- `./mvnw -pl catalog test` → 0 fallos, 0 errores.
- `./mvnw clean verify` → BUILD SUCCESS en todo el reactor.
- `grep -rn 'lombok\|@Data\|@Builder' catalog/src` → vacío.
- `grep -rn '/\*\*' catalog/src/main/java/com/digalco/erp/catalog/infrastructure` → vacío.
- `grep -rn 'org.springframework\|jakarta.persistence' catalog/src/main/java/com/digalco/erp/catalog/application` → vacío.
- `ProductController` con `@Tag(name = "catalog")`, `@Operation` y `@ApiResponses`
  con 200/400/401/404/422/503 (skill `swagger-contracts`, 6/6).
- `SecurityConfig` whiteliste `/api/products/**`.
- Switch exhaustivo sobre las tres ramas de `ErrorSincronizacion` (el compilador
  falla si se añade una rama nueva sin mapear).

## Applicable checks

- `./mvnw -pl catalog test`
- `./mvnw -pl shared test`
- `./mvnw clean verify` (Docker requerido para los `*IT` de Testcontainers)

## Verification evidence

```
./mvnw -pl catalog -am test   → Tests run: 103, Failures: 0, Errors: 0, Skipped: 0  (BUILD SUCCESS)
./mvnw -pl shared test         → Tests run: 715, Failures: 0, Errors: 0, Skipped: 0  (BUILD SUCCESS)
./mvnw clean verify            → BUILD SUCCESS (reactor completo, 45,4 s)
                                  Parent, Test Support, Shared, Customer, Provider,
                                  Catalog, Sales, Purchasing, App → todos SUCCESS
```

Re-ejecutado por el orquestador como spot check: `./mvnw clean verify` →
**BUILD SUCCESS** (45,4 s) y `./mvnw -pl catalog -am test` → **103/0**.

Higiene:

```
grep -rn '/\*\*' catalog/src/main/java/com/digalco/erp/catalog/infrastructure            → vacío
grep -rn 'lombok' catalog/src                                                          → vacío
grep -rn 'org.springframework\|jakarta.persistence' catalog/.../application              → vacío
git status --short                                                                     → 5 ficheros nuevos de catalog + 1 modificado en shared + 2 de odd/
```

### TDD evidence (RED observado por el writer)

| Unidad | Rojo observado | Motivo |
|---|---|---|
| Slice MockMvc + seguridad | `Tests run: 68, Failures: 11` | los 11 tests nuevos: `Status expected:<200/422/404/503/400> but was:<403>` — `/api/products/**` caía en `anyRequest().denyAll()` |
| Mapeo de errores | `Tests run: 68, Failures: 6` | con la whitelist puesta y el controller sin switch: `expected:<422> but was:<500>`, `expected:<404> but was:<500>`, `expected:<503> but was:<500>` (×4, incluidos los 2 del flujo real) |
| Log saneado | `Tests run: 68, Failures: 1` | `Expecting actual not to be empty`: el `logback-test.xml` del módulo fija `root=WARN`, así que el `log.info` nunca llegaba al `ListAppender` |

El rojo se observa **por aserción**, nunca por error de compilación: las firmas
públicas de producción se crean antes del primer test.

### Desviaciones respecto al enunciado original

1. **El slice de test no es `@WebMvcTest`, sino el slice MockMvc estándar del
   proyecto** (`@SpringBootTest(classes = ProductTestApplication.class)` +
   `@AutoConfigureMockMvc`), idéntico al de `customer` y `provider`. El repo no
   tiene ningún `@WebMvcTest` y `@ConditionalOnBean(ErpCatalogGateway.class)`
   hace que el controller ni siquiera se registre en un slice WebMvc (la
   condición se evalúa antes de que exista la definición del bean del puerto).
   El slice sigue siendo MockMvc puro: sin base de datos, sin Testcontainers.
2. **El `ProductController` se registra como `@Bean` en la aplicación de test**
   del módulo, no por escaneo de componentes, por el mismo motivo.
3. **La prueba del log saneado usa un `ListAppender` de logback** y sube el
   nivel `INFO` del logger de la clase: `ProductDto` no tiene campos de PII
   (`vatNumber`/`email`/`phone`), así que el log muestra el JSON del producto tal
   cual. El test afirma lo que ocurre de verdad, no una fictional.
4. **Sin smoke test de `/v3/api-docs`**: exige la app levantada con datasource
   configurado (producción aún no cableada, AGENTS.md §6.2). El contrato Swagger
   está verificado por código, no por `curl`.

### Native review (RDD)

- `gentle-ai review mode status` → **on** (decided by default).
- `gentle-ai review assess --cwd <repo> --json` → `risk: high`, `review_due: true`
  (motivo: el cambio toca `SecurityConfig.java`).
- Preflight `gentle-ai review status --contract gentle-ai.review-integration/v2
  --agent opencode --next-transition` → `action: start`, target
  `sha256:e700e639b53e78496755be47ad5a57181b93b04800c07637e8d80def4955fe69`,
  lineage `review-b7ca4eb8fab0fe58`, 8 ficheros / 751 líneas.
- START ejecutado con los tokens devueltos verbatim → envelope
  `gentle-ai.review-integration.consent/v3` (`action: consent_required`,
  `risk_level: high`, `blocking: true`).
- **El owner ha declinado** la revisión de este candidato (`declined`). El ciclo
  nativo queda **cerrado sin consentimiento**: no se crea registro de revisión y
  las revisiones futuras siguen activas. La decisión es **del owner y sólo de
  él**: el switch RDD sigue `on` y no se ha tocado.
- El envelope `consent/v3` **no puede capturarse por chat** en este runtime (no
  está expuesta la UI nativa `question`), así que el envelope completo se
  presentó al owner y fue él quien emitió el `declined`; la invocación
  provider-owned de ese `declined` se ejecutó tal cual, sin reconstruirla.
- La primera invocación de `declined` devolvió `stale_target_identity`: el
  propio documento ODD es parte del candidate y su actualización (tareas `[x]`,
  `status: closed`) movió el `candidate_tree` entre la negociación y la
  respuesta. Se re-derivó la transición con `review.status` y se aplicó el
  `declined` sobre el envelope vigente.
- Sin revisión, el resultado del ciclo es **informativo**: el delivery sigue
  bajo la política ordinaria del repositorio (commit, push y PR son del owner).

## Progress

- 2026-10-26: documento creado.
- 2026-10-26: T2–T7 implementados y verificados por el writer; spot check del
  orquestador en verde (`./mvnw clean verify` → BUILD SUCCESS).
- 2026-10-26: T8 cerrado — el owner ha declinado la revisión nativa de este
  candidato. Sin commit: el árbol de trabajo queda con los cambios prepared y el
  commit es del owner (AGENTS.md §9).

## Next step

1. Owner: commit de work unit en `feature/rf-006-product-web` (no se ha hecho
   ningún commit; AGENTS.md §9).
2. Owner: confirmar la decisión 4 del documento (contrato 400/422 de `catalog`
   frente a `customer`) o abrir una feature para añadir Bean Validation al DTO.
3. RF-6b / RF-6c: validación de borrado y borrado de productos en el ERP Externo.

## Relevant files

- `catalog/src/main/java/com/digalco/erp/catalog/infrastructure/http/controller/ProductController.java`
  — nuevo: endpoint HTTP de RF-6.
- `catalog/src/test/java/com/digalco/erp/catalog/infrastructure/http/controller/`
  — nuevo: aplicación de test del módulo, slice MockMvc, test de seguridad y
  test de flujo end-to-end.
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/security/SecurityConfig.java`
  — una línea: whitelist de `/api/products/**`.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/http/controller/CustomerController.java`
  — patrón a espejar.
- `catalog/src/main/java/com/digalco/erp/catalog/application/` — DTO, mapper,
  puerto y caso de uso ya cerrados (no se tocaron).
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/http/ResultMapper.java`
  — mapeo `Result` → `ResponseEntity`.
