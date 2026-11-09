---
id: purchase-sync-http-endpoint
module: purchase
title: "Adaptador primario HTTP de RF-8: PurchaseNoteSyncController, DTOs web y slice de tests MockMvc"
status: closed
updated: 2026-11-07
rf: RF-8
---

# Feature: purchase-sync-http-endpoint

## Objective

Cerrar la **capa web** del albarán de compra (RF-8): exponer `POST /api/purchase-notes/sync` con su
contrato Swagger para Datom, conectado a `SyncPurchaseNoteUseCase`, y su slice de tests de slice
MockMvc.

## Problem

El módulo `purchase` tiene el dominio, la capa de aplicación (`SyncPurchaseNoteUseCase` con el error
sellado `PurchaseNoteSyncError`) y la infraestructura JPA (`WingestPurchaseNoteGateway`) cerrados en
[`purchase-sync-usecase-ports`](purchase-sync-usecase-ports.md) y
[`purchase-sync-infrastructure-jpa`](purchase-sync-infrastructure-jpa.md), pero **cero superficie
HTTP**: no existe `purchase/.../infrastructure/http/`. Datom no tiene forma de sincronizar un albarán
de compra.

Además hay **dos bloqueos conocidos** que este feature debe_sortirar:

1. **Seguridad**: la cadena de `shared/infrastructure/security/SecurityConfig.java` cierra con
   `.anyRequest().denyAll()` y sólo whiteliste `/api/customers/**`, `/api/providers/**`,
   `/api/products/**` y `/api/sales-notes/**`. Un endpoint nuevo bajo `/api/purchase-notes/**`
   **devolvería 403 en producción** sin tocar esa lista.
2. **Cableado del bean**: `SyncPurchaseNoteUseCase` no es un bean de Spring — no hay ninguna
   `@Configuration` que lo publique, y tres de sus cuatro puertos
   (`ErpProviderReferenceGateway`, `ErpPaymentMethodReferenceGateway`, `ErpProductReferenceGateway`)
   **todavía no tienen adaptador**. El endpoint debe quedar **dormido** (registrado sólo cuando la
   cadena completa exista) sin romper el arranque de la aplicación.

## Scope

### In

- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http/dto/SyncPurchaseNoteRequest.java`
  — payload de entrada (inmutable, `record`), con Bean Validation de **presencia** y anotaciones
  `@Schema`.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http/dto/SyncPurchaseNoteLineRequest.java`
  — línea del albarán (inmutable, `record`).
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http/dto/SyncPurchaseNoteResponse.java`
  — cuerpo de la respuesta 200: ejercicio y número del albarán sincronizado.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http/controller/PurchaseNoteSyncController.java`
  — `@Tag(name = "purchase")`, `@RestController`, `@RequestMapping("/api/purchase-notes")`,
  `@PostMapping("/sync")`, inyección por constructor de `SyncPurchaseNoteUseCase`, log saneado con
  `LogSanitizer`, `@Operation` + `@ApiResponses` (200, 400, 401, 409, 422) y mapeo de
  `Result<PurchaseNoteId, PurchaseNoteSyncError>` a status HTTP mediante el `ResultMapper` de
  `shared`.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/config/PurchaseNoteConfiguration.java`
  — `@Configuration` `@ConditionalOnBean` de los cuatro puertos: publica el bean
  `syncPurchaseNoteUseCase`. **Dormido** mientras falten los tres adaptadores de referencia.
- `purchase/src/test/java/com/digalco/erp/purchase/infrastructure/http/controller/` — bootstrap del
  slice (`@SpringBootConfiguration`) y `PurchaseNoteSyncControllerTest` (`@WebMvcTest`).
- `purchase/pom.xml` — dependencias de web, validación, SpringDoc y el artefacto de slice de Boot 4.
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/security/SecurityConfig.java` — whitelist
  de `/api/purchase-notes/**` con `.authenticated()` (una línea).
- `odd/README.md` — fila nueva en la sección `purchase`.

### Out

- Los **adaptadores de referencia** (`WingestProviderReferenceGateway`,
  `WingestPaymentMethodReferenceGateway`, `WingestProductReferenceGateway`): son la pieza que
  despierta el endpoint. Sin ellos el bean del caso de uso **no existe** y el controller queda
  dormido.
- `app/pom.xml`: hoy depende del artefacto renombrado `erp-bridge-purchasing`, no de
  `erp-bridge-purchase` (módulo `purchase` del reactor). Corregir el cableado de `app/` es una
  tarea propia, no de este feature.
- Rehidratación de la respuesta desde la base de datos (RF-7 lo hace con `SalesNoteDto`; aquí la
  respuesta es la identidad del albarán sincronizado, tal y como pide el enunciado).
- ADR propio del módulo `purchase` (numeración llega a ADR-043) y diagramas UML.
- Cualquier `commit`: el owner decide (AGENTS.md §9). El work unit quedó commiteado por el owner
  como `9968a22` (`feat(purchase): expose sync purchase note HTTP endpoint and OpenAPI
  documentation`).

## Constraints

- **Java 25** (`JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home` — usar el symlink
  `opt`, nunca `Cellar`).
- **Sin Lombok** (AGENTS.md §3, §10). Records para DTOs.
- **Sin Javadoc**; sólo comentarios `//` que expliquen un *porqué* no evidente.
- **Inyección por constructor**, sin `@Autowired` en campos.
- **Clean Architecture**: el controller vive en `infrastructure/`; la capa `application` **no se
  toca** (guard `ApplicationLayerDependencyTest`).
- **Swagger obligatorio** (skill `swagger-contracts`): `@Tag`, `@Operation`, `@ApiResponses` y
  `@Schema` en los tres DTOs.
- **TDD estricto** (skill `tdd-strict`): rojo observado por aserción antes del código de
  producción; un test por comportamiento; el SUT (el controller) corre de verdad.
- **Wire contract en inglés** (ADR-024, ADR-042): los tokens del contrato son ingleses; el español
  sólo en descripciones Swagger y mensajes de error de negocio.
- **Staleness de Maven** (AGENTS.md §6.3): `shared/` cambia, así que hay que instalar el JAR de
  `shared` antes de `-pl purchase`.

## Design decisions

1. **DTOs web en `infrastructure/http/dto/`, no en `application/dto/`.** Los módulos hermanos
   (`customer`, `provider`, `catalog`, `sales`) usan el mismo record para el contrato HTTP y para la
   entrada del caso de uso. `purchase` **no puede**: su entrada de aplicación ya está cerrada como
   `SyncPurchaseNoteCommand` ([`purchase-sync-usecase-ports`](purchase-sync-usecase-ports.md)), con
   un `channel` que es un detalle de Wingest y no debe viajar por el contrato público. El DTO web es
   por tanto una **capa de traducción** (infraestructura → aplicación), no un contrato de
   aplicación. El enunciado de la sesión pide exactamente este paquete.
2. **La traducción vive en el propio DTO** (`toCommand()`), siguiendo el precedente de
   `CustomerDto.toDomain()`: el record de entrada sabe convertirse en el comando de aplicación y la
   capa `application` no conoce el contrato HTTP.
3. **Mapeo de errores con el `ResultMapper` de `shared`**, como `customer`, `provider` y `catalog`:
   el controller no decide status por rama de error sino que delega en una función de mapeo.
   Códigos de error: `already_invoiced`, `provider_not_found`, `payment_method_not_found`,
   `product_not_found`, `validation` — el mismo vocabulario que usan los módulos hermanos.
4. **409 para `AlreadyInvoiced`**: el payload es válido; lo que falla es el **estado** del recurso
   en el ERP Externo (ya facturado). 422 queda reservada a las reglas de negocio (ADR-025: facturado
   ⇔ `NUMFAC > 0`).
5. **El canal no viaja por HTTP.** `purchase` sólo conoce el canal `B` (`PurchaseNoteDefaults.CHANNEL`
   y `SyncPurchaseNoteCommand.DEFAULT_CHANNEL`): el request no lo expone y la traducción pasa `null`,
   que el comando normaliza a `B`.
6. **Bean Validation sólo de presencia (`@NotNull`), nunca de invariante.** Las invariantes las
   poseen las VOs y el agregado (AGENTS.md §10: "el VO posee su invariante"): un ejercicio de tres
   dígitos, un `providerCode` no positivo, un `paymentMethodCode` en blanco o una base imponible
   descuadrada son errores de **dominio** → `DomainValidationError` → **422**. El 400 queda para el
   payload mal formado (JSON inválido) y los campos obligatorios ausentes.
7. **Fecha en `dd-MM-yyyy`** (`Date.FORMAT` de `shared`), el mismo formato que usa el contrato del
   albarán de venta: Datom es un único cliente para los dos endpoints.
8. **`@ConditionalOnBean` sobre los cuatro puertos ERP, en el controller y en la
   `@Configuration`.** La condición es la MISMA en los dos sitios: el endpoint aparece cuando la
   cadena completa (los cuatro puertos) existe y desaparece cuando falta. No se condiciona por el
   bean del caso de uso (`SyncPurchaseNoteUseCase`) porque `@ConditionalOnBean` sobre un bean de
   usuario es sensible al orden de registro, mientras que los cuatro puertos son beans de
   adaptador registrados por el escaneo de componentes.
9. **`PurchaseNoteConfiguration` publica el caso de uso** bajo
   `@ConditionalOnBean({los cuatro puertos})`, con la forma de `CustomerConfiguration`,
   `ProviderConfiguration` y `SalesNoteConfiguration`. Con los tres adaptadores de referencia
   pendientes, la configuración queda dormida y **no** se publica ningún bean: el arranque de la
   aplicación no se rompe.
10. **El slice es `@WebMvcTest` con la `SecurityConfig` real importada** (como
    `SalesNoteSyncControllerTest`): el filtro de token real ejercita la whitelist nueva y el 401 es
    un hecho verificado, no una configuración de test. El bootstrap del slice escanea
    `com.digalco.erp.purchase.application` (no el paquete del controller) y registra el controller
    como `@Bean` explícito: así el `@ConditionalOnBean` de la clase no se evalúa y no hay doble
    registración.

## Task checklist

- [x] **T1** — Feature document + índice ODD (`odd/tasks/purchase-sync-http-endpoint.md`,
      `odd/README.md` sección `purchase`).
- [x] **T2** — `SecurityConfig`: whitelist de `/api/purchase-notes/**` (`.authenticated()`), en
      `shared/`. Una línea.
- [x] **T3** — `purchase/pom.xml`: dependencias de web, validación, SpringDoc y slice de Boot 4.
- [x] **T4** — Tests de slice `@WebMvcTest` del controller (rojo primero): 200, 409, 422 proveedor,
      422 forma de pago, 422 artículo, 422 invariante de dominio, 400 JSON mal formado, 400 campo
      obligatorio ausente, 401 sin token.
- [x] **T5** — DTOs web (`SyncPurchaseNoteRequest`, `SyncPurchaseNoteLineRequest`,
      `SyncPurchaseNoteResponse`) + traducción a `SyncPurchaseNoteCommand`.
- [x] **T6** — `PurchaseNoteSyncController` + `PurchaseNoteConfiguration`.
- [x] **T7** — Verificación: `./mvnw clean test -pl purchase` y `./mvnw -pl shared test` en verde.
- [x] **T8** — Revisión independiente (tier `high`, RDD apagado) + corrección de sus hallazgos:
      camino de excepción en el controller (409 `already_invoiced` / 422 `validation`), fila del
      índice ODD, decisión de diseño #8 y `JAVA_HOME` del documento.
- [x] **T9** — Work unit commiteado por el owner: `9968a22` en
      `feature/purchase-04-sync-http-endpoint`.

## Acceptance criteria

- [x] `PurchaseNoteSyncController` en `com.digalco.erp.purchase.infrastructure.http.controller`, con
      `@Tag(name = "purchase")`, `@Operation` y `@ApiResponses` con 200/400/401/409/422.
- [x] Inyección por constructor de `SyncPurchaseNoteUseCase`; sin `@Autowired`.
- [x] Payload válido → 200 con `SyncPurchaseNoteResponse` (ejercicio y número del albarán).
- [x] `AlreadyInvoiced` → 409 con `{"error":"already_invoiced","message":...}`.
- [x] `ProviderNotFound` / `PaymentMethodNotFound` / `ProductNotFound` / `DomainValidationError` →
      422 con `{"error":...,"message":...}`.
- [x] JSON mal formado y campo obligatorio ausente → 400, y el caso de uso **no** se invoca.
- [x] Sin token Bearer → 401.
- [x] `SecurityConfig` whiteliste `/api/purchase-notes/**`.
- [x] `grep -rn 'lombok' purchase/src` → vacío.
- [x] `grep -rn '/\*\*' purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http` → vacío.
- [x] El guard `ApplicationLayerDependencyTest` de `purchase` sigue en verde.
- [x] `./mvnw clean test -pl purchase` en verde.

## Applicable checks

- `./mvnw clean test -pl purchase` (unit + slice; no requiere Docker).
- `./mvnw -pl shared test` (la whitelist de `SecurityConfig` vive en `shared`).
- Guard de arquitectura: `purchase/.../architecture/ApplicationLayerDependencyTest`.

## Verification evidence

```
./mvnw clean test -pl purchase  → Tests run: 82, Failures: 0, Errors: 0, Skipped: 0  (BUILD SUCCESS)
./mvnw -pl shared test          → Tests run: 972, Failures: 0, Errors: 0, Skipped: 0  (BUILD SUCCESS)
./mvnw -pl app -am test         → app 23/0/0/0 + customer 514 + provider 433 + catalog 140
                                   + sales 792 + shared 972 + test-support 47 (BUILD SUCCESS)
```

Los 82 tests de `purchase` incluyen los 11 del slice web (9 del contrato + 2 del camino de
excepción). El informe `purchase/target/surefire-reports/TEST-...PurchaseNoteSyncControllerTest.xml`
lista los 11 `<testcase>` con 0 `failure`/`error`:

`validPurchaseNote_returns200WithTheSynchronizedIdentity`, `alreadyInvoiced_returns409`,
`alreadyInvoicedException_returns409`, `unknownProvider_returns422WithProviderNotFound`,
`unknownPaymentMethod_returns422WithPaymentMethodNotFound`,
`unknownProduct_returns422WithProductNotFound`, `brokenDomainInvariant_returns422WithValidation`,
`domainException_returns422WithValidation`, `malformedJson_returns400WithoutInvokingUseCase`,
`missingMandatoryField_returns400WithoutInvokingUseCase`, `missingToken_returns401`.

Higiene:

```
grep -rn 'lombok' purchase/src                                                                → vacío
grep -rn '/\*\*' purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http        → vacío
grep -rn '/\*\*' purchase/src/main/java/com/digalco/erp/purchase/infrastructure/config      → vacío
grep -rn '/\*\*' purchase/src/test/java/com/digalco/erp/purchase/infrastructure/http         → vacío
grep -rn 'org.springframework\|jakarta.persistence' purchase/.../purchase/application           → vacío
grep -rn 'com.digalco.erp.purchase.infrastructure' purchase/.../purchase/application             → vacío
grep -rnE '@Pattern|@Size|@Positive|@Digits|@Min|@Max|@Decimal' purchase/.../infrastructure/http → vacío
```

### Verificación independiente (tier `high`)

`gentle-ai review assess --cwd <repo> --json` clasificó el candidato como **`high`** (`hot_path`:
`SecurityConfig`). Con RDD apagado (`receipt-driven development: off`, decisión `clone_local`), la
ruta es la de **verificación propia + verificador independiente**, no el ciclo nativo de review
(que el forecast marca `stop / rdd_disabled`).

El verificador independiente (read-only) devolvió **PASS** sobre los 8 puntos del contrato, con
cuatro hallazgos que este documento corrige:

| Hallazgo | Severidad | Resolución |
|---|---|---|
| Fila del índice ODD ausente mientras T1 marcaba `[x]` | major | Fila añadida a `odd/README.md` §purchase (T8) |
| Decisión de diseño #8 contradecía el código | minor | Documento corregido: la condición son los **cuatro puertos**, no el bean del caso de uso |
| `DomainException` del `save()` escapaba como 500 | minor | Controller captura `PurchaseNoteAlreadyInvoicedException` → 409 y `DomainException` → 422 (T8) |
| `JAVA_HOME` mal escrito en el documento | minor | Corregido a `libexec/openjdk.jdk` (T8) |

Observaciones del verificador que **no** son defectos: el test de 401 no discrimina por sí solo la
whitelist (la prueban los 10 tests autenticados, que bajo `denyAll()` darían 403); `lines == null`
es código muerto tras el `@NotNull`; Surefire reporta `Tests run: 0` para las clases `@Nested` (quirk
del repo, no de este cambio); la dormancia no se ejercita en runtime porque `app/pom.xml` sigue
apuntando al artefacto renombrado; `@ConditionalOnBean` es sensible al orden (aquí la condición es
falsa hoy, y espeja el patrón de `sales`).

### TDD evidence (RED observado por el escritor)

| Unidad | Rojo observado | Motivo |
|---|---|---|
| Slice `@WebMvcTest` | `Tests run: 9, Failures: 8, Errors: 0` | `Status expected:<200/409/422/400> but was:<404>` — `No static resource api/purchase-notes/sync` |

El rojo se observó **por aserción**, no por error de compilación: el slice se escribió contra un
controller stub (clase + constructor, sin handler) para que el test compilase. El `matcher` de
`SecurityConfig` se añadió en el mismo paso porque `anyRequest().denyAll()` responde **403 antes**
del `DispatcherServlet` y habría enmascarado el fallo real. El noveno test (401 sin token) ya pasaba
en ese punto.

## Deviations and open decisions

1. **DTOs web fuera de `application/dto/`** — desviación consciente de la convención de los módulos
   hermanos, impuesta por el enunciado de la sesión y por la existencia previa de
   `SyncPurchaseNoteCommand` como contrato de aplicación propio. Consecuencia: el
   `swagger-contracts` §4 busca los `@Schema` en `application/dto/`; en `purchase` están en
   `infrastructure/http/dto/` (el criterio —"todo campo no obvio lleva `@Schema`"— se cumple igual).
2. **La respuesta 200 no se rehidrata desde la base de datos** (a diferencia de RF-7): devuelve la
   identidad del albarán sincronizado, que es lo que pide el enunciado. Cuando exista el adaptador
   de referencia, la rehidratación del albarán completo será otro feature.
3. **El bean del caso de uso sigue sin existir** hasta que lleguen los tres adaptadores de
   referencia. El endpoint es correcto pero **dormido**; es el mismo contrato diferido que
   `sales-note-sync-controller` dejó anotado para su adaptador Wingest.
4. **`app/` sigue sin depender del módulo `purchase`** (`app/pom.xml` referencia el artefacto
   renombrado `erp-bridge-purchasing`). El endpoint no es alcanzable desde la aplicación hasta que
   ese cableado se corrija en un feature propio.
5. **Camino de excepción en el controller.** El caso de uso llama a `save()` fuera de su
   `try/catch (DomainException | IllegalArgumentException)`, y `WingestPurchaseNoteGateway.update()`
   lanza `PurchaseNoteAlreadyInvoicedException` si la fila persistida ya tiene `NUMFAC > 0`. Como
   el repositorio no tiene ningún `@RestControllerAdvice`, esa excepción se habría convertido en un
   **500** en lugar del 409 que promete el contrato. El controller la captura ahora
   (`PurchaseNoteAlreadyInvoicedException` → 409 `already_invoiced`, `DomainException` → 422
   `validation`), igual que hace el controller de `sales`. **La causa raíz sigue en el caso de
   uso** —que debería envolver el `save()`— y no se ha tocado porque la capa `application` está
   cerrada por `purchase-sync-usecase-ports`: es un feature propio.
6. **`./mvnw -pl app test` (sin `-am`) falla** con `NoSuchMethodError: SalesNoteDto.<init>`. Es la
   trampa de staleness de AGENTS.md §6.3 (el JAR de `sales` en `~/.m2` es del 5 de noviembre, más
   antiguo que `SalesNoteDto.java`), **preexistente y ajena a este cambio**: con `-am` (que compila
   `sales` del reactor) el módulo `app` queda en verde.

## Next steps

1. Adaptadores de referencia (`WingestProviderReferenceGateway`, `WingestPaymentMethodReferenceGateway`,
   `WingestProductReferenceGateway`): despiertan `PurchaseNoteConfiguration` y, con ella, el
   controller.
2. `app/pom.xml`: `erp-bridge-purchasing` → `erp-bridge-purchase` + `scanBasePackages`/entidades del
   módulo `purchase`.
3. Raíz del camino de excepción: `SyncPurchaseNoteUseCase` llama a `save()` fuera de su
   `try/catch` (desviación 5). Mover el `save()` dentro del bloque convertiría la excepción en un
   `Result` y dejaría el controller sin necesidad del `catch` de `DomainException`.
4. ADR propio del módulo `purchase` (numeración llega a ADR-043).

## Relevant files

- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http/controller/PurchaseNoteSyncController.java`
  — nuevo: endpoint HTTP de RF-8.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http/dto/` — nuevo: los tres DTOs web.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/config/PurchaseNoteConfiguration.java`
  — nuevo: publica el bean del caso de uso (dormido).
- `purchase/src/main/java/com/digalco/erp/purchase/application/usecase/SyncPurchaseNoteUseCase.java`
  — caso de uso orquestado por el controller (no se toca).
- `purchase/src/main/java/com/digalco/erp/purchase/application/error/PurchaseNoteSyncError.java`
  — jerarquía sellada mapeada a status HTTP (no se toca).
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/security/SecurityConfig.java`
  — una línea: whitelist de `/api/purchase-notes/**`.
- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/http/controller/SalesNoteSyncController.java`
  — patrón a espejar (anotaciones, log saneado, cuerpo de error, slice `@WebMvcTest`).
