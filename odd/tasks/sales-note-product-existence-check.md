---
id: sales-note-product-existence-check
module: sales
title: "Verificación de la existencia de los artículos de las líneas de un albarán de venta en Wingest antes de persistir"
status: closed
updated: 2026-11-02
rf: RF-7
---

# Feature: sales-note-product-existence-check

## Objective

Impedir que el bridge persista un albarán de venta cuyas líneas apuntan a
artículos que no existen en Wingest (`articulo`). La sincronización del
albarán (`RF-7`) debe abortar con **422 `product_not_found`** antes de
cualquier escritura en `albfacca` / `albfacli`.

Decisión de arquitectura: **ADR-033**
(`docs/architecture/adr/ADR-033-verificacion-existencia-articulo-antes-de-persistir-albaran.md`).

## Problem

- `SyncSalesNoteUseCase` valida hoy el albarán contra el ERP externo con tres
  guards pre-persist: albarán facturado → 409 (ADR-025), cliente inexistente →
  422 `customer_not_found` (ADR-031), forma de pago inexistente → 422
  `payment_method_not_found` (ADR-032). **El artículo de la línea no se
  valida**: el SKU viaja tal cual hasta `albfacli.CODART`.
- `articulo` es la tabla maestra de artículos de Wingest y tiene dueño y
  contrato en `catalog/` (`ProductEntity` → `@Table(name = "articulo")`,
  `WingestProductJpaRepository` con clave natural `codart`).
- Un albarán con una línea apuntando a un artículo inexistente deja una
  línea huérfana: la cabecera se persiste, la línea no se puede facturar ni
  valorar, y elwingest no puede resolver el artículo alREA.
- Precedente ya establecido dos veces en el mismo caso de uso (409 por
  facturación, 422 por cliente, 422 por forma de pago). Ésta es la cuarta y
  última validación pre-persist del patrón.

## Why

- La regla de negocio es explícita: **todos** los artículos de **todas** las
  líneas del albarán deben existir en el ERP externo antes de persistir.
- El módulo `catalog` es el dueño del agregado `Product` y de la tabla
  `articulo`; `sales` ya consume otro módulo de negocio por su **API pública
  de aplicación** (`LocateCustomerUseCase` de `customer`, ADR-031). Repetir
  ese patrón evita duplicar el mapeo JPA de `articulo` en `sales`.
- La comprobación es de **existencia**, no de contenido: no hace falta
  hidratar el agregado `Product` completo (categoría, tipo de IVA, garantía),
  sólo resolver la clave natural `codart`.

## Scope

**Dentro:**

- `catalog/`: API pública de aplicación para la existencia de un artículo por
  `ProductSku` (`LocateProductUseCase` + puerto `ErpProductReferenceGateway`
  + adaptador Wingest sobre `existsById`), publicada como bean de Spring.
- `catalog/`: publicación del `test-jar` para compartir la fixture canónica
  de los dos artículos con `sales/` (precedente: `customer`, ADR-031).
- `sales/`: dependencia `compile` de `erp-bridge-catalog` (sin ciclo:
  `catalog` sólo depende de `shared`), regla en `SyncSalesNoteUseCase`,
  `SalesNoteProductNotFoundException`, mapeo HTTP 422 `product_not_found` en
  `SalesNoteSyncController` y anotaciones Swagger.
- Semillas: los dos artículos canónicos (`000100440`, `HP00124`) en
  `app/src/main/resources/data.sql` y en los fixtures de test.
- Tests: unitarios de `SyncSalesNoteUseCase`, contrato HTTP en
  `SalesNoteSyncControllerTest`, IT de MSSQL en `SyncSalesNoteUseCaseIT` y
  smoke test de `app/` con la lectura de los dos artículos sembrados.
- Docs: ADR-033, `docs/requirements/SPEC.md` (RF-7), `AGENTS.md` §7,
  `README.md` §"Estado" e índice `odd/README.md`.

**Fuera:**

- No se cambia el esquema de Wingest ni el contrato REST de Datom más allá
  del nuevo código de error.
- No se valida la **descripción** ni los **precios** de la línea contra la
  ficha del artículo: la regla es de existencia, no de coherencia de precio.
- No se comprueba el estado `obsoleto` del artículo: un artículo obsoleto
  sigue existiendo y su venta es legítima.
- No se replica el catálogo `articulo` en `shared/` (ADR-005): el dueño es
  `catalog/`, igual que el dueño de `clientes` es `customer/`.

## Constraints

- Clean Architecture: la capa `application` no referencia `infrastructure`
  (guard `ApplicationLayerDependencyTest` en `catalog` y `sales`).
- `sales` consume `catalog` **por su API pública de aplicación**
  (`LocateProductUseCase`), nunca por `catalog/infrastructure`.
- Los puertos de gateway se nombran `Erp*Gateway` (skill `erp-gateway-naming`).
- TDD estricto: un test por comportamiento, RED → GREEN → REFACTOR.
- Sin Lombok; DTOs y VOs como `record`; inyección por constructor; código,
  identificadores, comentarios y nombres de test en inglés.
- ITs: una base de datos por módulo (`erp_bridge_it_sales`) en el único
  contenedor MSSQL (ADR-019/ADR-020).
- `JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`
  (Java 25); los goals con `-pl` resuelven los hermanos desde el repositorio
  local → `install` previo si cambia un módulo del que dependen otros.

## Tasks

- [x] **T1 — API pública de `catalog`** (mecanismo)
  - [x] T1.1 Test RED: `LocateProductUseCaseImpl` delega la existencia al puerto
  - [x] T1.2 `ErpProductReferenceGateway` (puerto, `catalog/application/ports/`)
  - [x] T1.3 `LocateProductUseCase` + `LocateProductUseCaseImpl` (`catalog/application/usecase/`)
  - [x] T1.4 `WingestProductReferenceGateway`: `existsById` sobre `WingestProductJpaRepository`
  - [x] T1.5 Bean publicado en la configuración de `catalog`

- [x] **T2 — Regla en `sales`** (comportamiento)
  - [x] T2.1 Test RED: línea con SKU inexistente → `SalesNoteProductNotFoundException` y el gateway **no** se invoca
  - [x] T2.2 Test RED: todas las líneas con SKU existente → el flujo continúa
  - [x] T2.3 Test RED: el orden de los guards (409 → 422 cliente → 422 forma de pago → 422 producto) se respeta
  - [x] T2.4 `SalesNoteProductNotFoundException extends DomainException`
  - [x] T2.5 `SyncSalesNoteUseCase`: inyecta `LocateProductUseCase`; valida **todas** las líneas antes de `create`/`update`
  - [x] T2.6 `sales/pom.xml`: dependencia `compile` de `erp-bridge-catalog`
  - [x] T2.7 `SalesNoteConfiguration`: la dependencia se inyecta por parámetro de `@Bean`

- [x] **T3 — Contrato HTTP 422**
  - [x] T3.1 `SalesNoteSyncController`: `catch (SalesNoteProductNotFoundException)` → 422 `product_not_found`, antes del `catch (DomainException)` genérico
  - [x] T3.2 `@ApiResponse` 422 actualizado (Swagger)
  - [x] T3.3 Test de contrato (`@WebMvcTest`): status 422 + `error = product_not_found`

- [x] **T4 — Semillas canónicas**
  - [x] T4.1 `app/src/main/resources/data.sql`: los dos artículos (`000100440`, `HP00124`) con su familia
  - [x] T4.2 Fixture canónica compartida en el `test-jar` de `catalog`
  - [x] T4.3 Smoke test de `app/`: el contexto levanta y los dos artículos son legibles

- [x] **T5 — IT de la regla contra SQL Server**
  - [x] T5.1 Cableado del IT: `LocateProductUseCaseImpl` real sobre el repositorio `articulo`
  - [x] T5.2 Caso positivo: albarán con los artículos canónicos → cabecera y línea persistidas
  - [x] T5.3 Caso negativo: SKU inexistente → 422 y **cero** filas en `albfacca` y en `albfacli`

- [x] **T6 — Documentación**
  - [x] T6.1 ADR-033
  - [x] T6.2 `docs/requirements/SPEC.md`: criterio de aceptación nuevo en RF-7
  - [x] T6.3 `AGENTS.md` §7: fila ADR-033
  - [x] T6.4 `README.md` §"Estado": RF-7 con cuatro guards pre-persist
  - [x] T6.5 `odd/README.md`: fila del índice

## Acceptance criteria

1. Una sincronización de albarán con una línea cuyo SKU no existe en
   `articulo` responde **422** con `error = product_not_found` y **no** escribe
   ni cabecera ni líneas.
2. Una sincronización de albarán cuyos artículos existen se comporta como
   hasta ahora (alta o actualización).
3. Un albarán ya facturado sigue respondiendo **409 `already_invoiced`**, un
   albarán con cliente inexistente **422 `customer_not_found`** y uno con forma
   de pago inexistente **422 `payment_method_not_found`**, aunque sus artículos
   tampoco existan (el orden de los guards se mantiene).
4. La comprobación cubre **todas** las líneas del albarán, no sólo la primera.
5. `catalog` publica la existencia del artículo por su API pública de
   aplicación; `sales` no importa `catalog.infrastructure`.
6. Los dos artículos canónicos son legibles en la aplicación (`app/` smoke
   test) y en la IT de `sales` contra SQL Server real.

## Applicable checks

| Check | Alcance | Cuándo |
|---|---|---|
| `./mvnw -pl catalog -am verify` | Unitarios + IT de MSSQL de `catalog` (requiere Docker) | T1, T4 |
| `./mvnw -pl sales -am verify` | Unitarios + IT de MSSQL de `sales` (requiere Docker) | T2, T3, T5 |
| `./mvnw -pl app -am test` | Contexto único de `app` (wiring + smoke test + guard de arquitectura) | T4, T6 |
| `./mvnw verify` | Reactor completo | T6 |
| Guard `ApplicationLayerDependencyTest` | `catalog`, `sales` | T1, T2 |

## Progress

T1 → T6 implementados y verificados (2026-11-02). Docker **sí** estaba
disponible en el entorno: los ITs corrieron contra el contenedor MSSQL real
(ADR-019/ADR-020).

### RED observado (T5 — falta de la semilla y del cableado)

Con el IT cableado (`@EntityScan` y `@EnableJpaRepositories` de `catalog`,
`@Import` de `LocateProductUseCaseImpl` y `WingestProductReferenceGateway`) y
**sin** sembrar los artículos en `articulo`:

```
./mvnw -pl sales verify -Dit.test=SyncSalesNoteUseCaseIT \
  -Dfailsafe.failIfNoSpecifiedTests=false
→ Tests run: 7, Failures: 0, Errors: 3, Skipped: 0
```

Los tres errores son los casos **positivos**, y fallan por la razón correcta
— el artículo no está sembrado, no una implementación ausente:

- `executePersistsTheNoteWithTheCanonicalArticleWhenTheProductExists` →
  `SalesNoteProductNotFoundException: Products 000100440 do not exist in the external ERP`
- `executePersistsTheNoteWithTheReconditionedComputerWhenTheProductExists` →
  `SalesNoteProductNotFoundException: Products HP00124 do not exist in the external ERP`
- `executePersistsTheNoteWhenTheCustomerExists` (el test previo, cuyo fixture
  pasó a usar el SKU canónico) → `Products 000100440 do not exist in the external ERP`

El caso negativo (SKU `INEXISTENTE_999`) ya pasaba: la regla de producción
(T1–T3) existe y rechaza antes de persistir.

### GREEN observado

- `./mvnw -pl sales verify -Dit.test=SyncSalesNoteUseCaseIT …` (tras sembrar
  los dos artículos en el `@BeforeEach`) → **`Tests run: 7, Failures: 0,
  Errors: 0, Skipped: 0`**, contra SQL Server real.
- `./mvnw -pl sales verify …` (suite completa del módulo) → unitarios y
  slice: **`Tests run: 548, Failures: 0, Errors: 0, Skipped: 0`**.
- `./mvnw -pl app -am test` → **BUILD SUCCESS**; módulo `app`:
  **`Tests run: 21, Failures: 0, Errors: 0, Skipped: 0`**, y
  `ErpBridgeApplicationSmokeTest` con **3** tests en verde (health, cliente
  canónico y los dos artículos canónicos leídos de `articulo`).
- `./mvnw -pl catalog -am install -DskipTests` → publica el `test-jar` de
  `catalog` (`erp-bridge-catalog-0.1.0-SNAPSHOT-tests.jar`) en el
  repositorio local; es el paso previo obligatorio para que `sales` compile
  contra `ProductEntityMother`.

### Ficheros tocados

| Fichero | Cambio |
|---|---|
| `app/src/main/resources/data.sql` | Bloque `articulo` con los dos artículos canónicos (`000100440`, `HP00124`) |
| `app/src/test/java/com/digalco/erp/app/ErpBridgeApplicationSmokeTest.java` | Test `the_canonical_articles_of_the_seed_are_readable` |
| `catalog/pom.xml` | `maven-jar-plugin` con la ejecución `test-jar` (copia de `customer/pom.xml`) |
| `catalog/src/test/java/com/digalco/erp/catalog/infrastructure/erp/wingest/testutil/ProductEntityMother.java` | Fixture compartida de los dos artículos (nuevo) |
| `sales/pom.xml` | Dependencia `test-jar` de `erp-bridge-catalog` |
| `sales/src/test/java/com/digalco/erp/sales/note/application/usecase/SalesNoteDtoMother.java` | `aNoteDtoWithOneLine` usa `ProductEntityMother.CANONICAL_SKU`; el método `aLineDto` (SKU `"SKU-1"`) desaparece |
| `sales/src/test/java/com/digalco/erp/sales/note/application/usecase/SyncSalesNoteUseCaseIT.java` | Cableado de `catalog`, siembra de los artículos y tres tests nuevos (dos positivos, uno negativo) |
| `docs/architecture/adr/ADR-033-verificacion-existencia-articulo-antes-de-persistir-albaran.md` | ADR-033 (nuevo) |
| `docs/requirements/SPEC.md` | Criterio de aceptación 9 de RF-7 |
| `AGENTS.md` | Fila ADR-033 en §7 |
| `README.md` | Entrada ADR-033 y fila RF-7 con los cuatro guards |
| `odd/README.md` | Fila del índice en la sección `sales` |
| `odd/tasks/sales-note-product-existence-check.md` | Este documento |

### Integridad referencial de `familia`

Comprobado: el bloque `familia` de `data.sql` **ya** siembra `N'00001'`
(línea 188) y `N'89150'` (línea 191) — las dos familias de los artículos
canónicos. No hizo falta sembrar ninguna familia nueva; el bloque `articulo`
se añadió al final del fichero, después de `clientes`.

### Desviación: `SalesNoteConfigurationGateTest`

El guard de arquitectura de `sales` (`SalesNoteConfigurationGateTest`) monta
un contexto **parcial** con `ApplicationContextRunner` y registra a mano los
beans del grafo. La nueva dependencia `LocateProductUseCase` lo rompió con
`UnsatisfiedDependencyException: … parameter 4: No qualifying bean of type
'com.digalco.erp.catalog.application.usecase.LocateProductUseCase'`. El
arreglo fue **registrar un mock de `LocateProductUseCase`** en el contexto del
test (igual que se hacía con `LocateCustomerUseCase` y
`LocatePaymentMethodUseCase`), no tocar la producción: el bean real lo
publica `CatalogReferenceConfiguration` en el contexto real de `app`.
Mismo tratamiento en `app/src/test/java/com/digalco/erp/app/ErpSalesNoteAdapterWiringTest.java`.

### Nota: `COMENTAR` / `COMENTAR2` reconstruidos

Los textos `COMENTAR` y `COMENTAR2` del artículo `HP00124` son
**reconstruidos**: las líneas literales del volcado original de Wingest no
venían con el encargo. `COMENTAR` repite la descripción y `COMENTAR2` es
`Equipo reacondicionado - garantia 12 meses`. Cuando estén disponibles los
valores del volcado, hay que sustituirlos **en los dos sitios**: el bloque
`articulo` de `app/src/main/resources/data.sql` y
`ProductEntityMother.theReconditionedComputer()`.

### Verificación del padre (reactor completo)

```
./mvnw verify
→ BUILD SUCCESS — 9 módulos del reactor, 57s
   shared · customer · provider · catalog · sales · purchasing · app
   ITs contra SQL Server real (failsafe):
     shared     · contadores 11, formas de pago 5, códigos postales 10, categorías 5
     customer   · mapeo de la entidad clientes 26
     provider   · runtime MSSQL 1, mapeo de la entidad proveedo 24
     sales      · SyncSalesNoteUseCaseIT 7, gateway 20
     catalog    · WingestCatalogGatewayIT (sin casos activos)
   app         · 21 tests, incluidos los 3 del smoke test
```

### Revisión nativa (RDD): consentimiento no capturable en este runtime

El interruptor de *receipt-driven development* está **on** (por defecto, nadie
lo ha decidido) y `gentle-ai review assess` clasifica el candidato como
**medium** (`review_due: true`, `review_due_reason: slice_budget_reached`,
29 ficheros / 1098 líneas). El preflight `review.status` con la selección
explícita de *untracked* (los 12 ficheros nuevos) devolvió el `START` con
`--consent=relay`, y el `START` devolvió el envelope
`gentle-ai.review-integration.consent/v3`.

**No se pudo capturar el consentimiento**: este runtime **no expone la
herramienta `question`**, que es el canal nativo exigido para ese envelope. No
se invoca ninguna continuación del proveedor (`granted` ni `declined`) y el
texto del chat **no** sustituye al consentimiento nativo.

**Resolución del propietario (2026-11-02)**: se desactivó RDD para este clon
(`gentle-ai review mode disable --scope clone` → `off (decided by
clone_local)`) para evitar futuros bloqueos por esa limitación de la UI. La
revisión nativa del candidato **no se ejecuta** y el trabajo continúa bajo la
política ordinaria del repositorio (la entrega sigue siendo decisión del
propietario).

## Next step

El trabajo está **verificado** (unitarios, IT contra SQL Server real y smoke
test de `app` en verde), pero **NO commiteado, NO pusheado y NO mergeado**: el
árbol de trabajo queda con los cambios y la publicación sigue siendo decisión
del propietario (AGENTS.md §9).

La revisión nativa del candidato (riesgo `medium`) **no se ejecuta**: RDD está
desactivado para este clon por decisión del propietario, de modo que la
entrega sigue rigiéndose por la política ordinaria del repositorio.

El siguiente trabajo de RF-7 es **RF-7b/7c** (validación y borrado del
albarán de venta), todavía sin implementar.
