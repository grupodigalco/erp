---
name: swagger-contracts
description: >
  Apply the mandatory Swagger / SpringDoc OpenAPI annotations to every REST
  endpoint exposed by the bridge. Load when adding a new controller, adding a
  new endpoint, modifying an existing endpoint, writing or changing a request
  DTO, or when the orchestrator asks to annotate or document an API for Datom.
  Trigger phrases: swagger, openapi, @Tag, @Operation, @ApiResponse, @Schema,
  endpoint documentation, controller annotation, Datom contract, REST contract,
  new endpoint, controller, REST controller, sync customer.
license: Apache-2.0
metadata:
  author: gentle-ai
  version: "1.0"
---

# Swagger Contracts (erp bridge)

> When to activate: any change that adds, modifies, or reviews a REST endpoint, controller, or request/response DTO that is part of the bridge's public HTTP contract with Datom.

## Core Principle

Swagger (SpringDoc OpenAPI 3.2.0) is the **living contract** between this bridge and Datom. The JSON at `/v3/api-docs` is what Datom reads; the YAML at `/v3/api-docs.yaml` is what humans review. **Every** endpoint that the bridge exposes must be fully annotated — `@Tag` on the controller, `@Operation` + `@ApiResponse` on every method, `@Schema` on every DTO field whose meaning is not obvious from its name. An endpoint without Swagger annotations is a **code-review reject**, not a decoration.

## Scoring

Score each diagnostic 0 (fail) / 1 (warn) / 2 (pass). Pass band: **7/7**.

| # | Diagnostic | Pass criterion | How to verify |
|---|------------|----------------|---------------|
| 1 | Controller class lacks `@Tag(name = "<module>")` (module lowercase) | Annotation present and value equals the module name | `grep -rln '@RestController' <module>/src/main/java/**/infrastructure/http/controller/` → every result has a sibling `@Tag(name = "<module>")` |
| 2 | Public controller method lacks `@Operation(summary = "...")` | Annotation present, summary in Spanish, imperative form | `grep -B1 'public ' <controller>.java` shows `@Operation(` immediately above every public method |
| 3 | Public controller method lacks `@ApiResponses({...})` covering all responses from the `Result<T, E>` it returns | Annotation present, declares 2xx plus every error branch of the use case | Read the method signature + the use case it calls; the response codes in `@ApiResponse` cover every branch the code can produce |
| 4 | DTO field lacks `@Schema(description = "...")` when its meaning is not obvious from its name | Each non-trivial field carries `@Schema(description = "...")` | `grep -rn '@Schema' <module>/src/main/java/**/application/dto/` plus a manual review for fields like `String cif`, `String iban`, `LocalDate birthDate` |
| 5 | Endpoint exposed without `Result<T, E>` mapping to HTTP status | Controller returns `Result<Ok, Err>` and the HTTP layer maps branches to status codes | `grep -rn 'Result<' <module>/src/main/java/**/infrastructure/http/controller/` — every controller method's return type wraps the use case's `Result` |
| 6 | New endpoint declared in production code but not visible in `/v3/api-docs` | `mvn spring-boot:run -pl app` then `curl http://localhost:8080/v3/api-docs \| jq '.paths'` shows the new path | Manual smoke test or `wget -qO- http://localhost:8080/v3/api-docs` and grep for the path |
| 7 | Controller carries a vendor condition (`@ConditionalOnProperty`, `@ConditionalOnBean`, `@Profile`, `@Value("${erp.adapter}")`) or depends on the ERP adapter infrastructure | The controller declares no conditional annotation, mentions no ERP selector and imports nothing from `infrastructure.erp` | `grep -rnE '@Conditional\|erp\.adapter\|infrastructure\.erp' <module>/src/main/java/**/infrastructure/http/controller/` returns empty — **enforced by the build** through `ControllerVendorNeutralityTest` (ADR-064) |

**Pass band: 7/7.** Anything below is a code-review reject. Re-run after every controller or DTO change.

### 1. The four mandatory annotations

**Core concept:** four annotations carry the entire Swagger contract — one on the controller, one per method, one per response, one per DTO field. They are the minimum, not the maximum; richer descriptions (`description = "..."`, `example = "..."`) are encouraged when they help Datom's consumer.

**Why it works:** Datom's client code is built from the generated OpenAPI schema. If a field has no `@Schema(description)`, Datom has to guess its meaning; if a method has no `@Operation(summary)`, Datom's API explorer logs absent fields. The bridge stops being a transparent contract the moment any of these four annotations is missing — and Datom has to release its own workaround (forks, monkey-patches) to keep working.

**Example (erp) — every controller and method:**

```java
@Tag(name = "customer", description = "Customer synchronization")
@RestController
@RequestMapping("/customers")
public class CustomerController {

    @Operation(
        summary = "Sincronizar cliente",
        description = "Crea o actualiza un cliente en el ERP Externo a partir del NIF."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Cliente sincronizado"),
        @ApiResponse(responseCode = "404", description = "Cliente no encontrado"),
        @ApiResponse(responseCode = "422", description = "CIF excede el límite del ERP Externo"),
        @ApiResponse(responseCode = "503", description = "ERP Externo no disponible")
    })
    @PostMapping
    public Result<CustomerDto, CustomerSyncError> sync(
            @Valid @RequestBody CustomerDto request) { ... }
}
```

**Anti-patterns (block at code review):**

- ❌ A `@RestController` with no `@Tag` — Datom groups paths by tag; missing tag means the endpoint lands in a generic "default" bucket and Datom cannot navigate it.
- ❌ `@Operation(summary = "")` or summary in English — Spanish is the project language; the summary is what Datom's i18n layer reads first.
- ❌ `@ApiResponses({})` empty or missing entirely — Datom cannot map non-2xx responses to retry/backoff policies without the contract.
- ❌ A DTO record whose fields have no `@Schema(description)` — Datom's generated client cannot produce helpful log messages.

### 2. Module-tag naming

**Core concept:** the `@Tag(name = "<module>")` value is the **module name in lowercase, no spaces, no hyphens**. It must match the module that owns the capability (syncCustomer → `customer`).

**Why it works:** Datom groups all endpoints by tag in its API explorer. A misnamed tag puts a customer endpoint under "provider" or "catalog" and breaks Datom's documentation browsing. The module boundary in the bridge's Clean Architecture (§2.1) matches the tag — one tag per capability, owned by one module.

**Example (erp):**

| Module | Tag value |
|---|---|
| `customer/` | `@Tag(name = "customer")` |
| `provider/` | `@Tag(name = "provider")` |
| `catalog/` | `@Tag(name = "catalog")` |
| `sales/` | `@Tag(name = "sales")` |
| `purchasing/` | `@Tag(name = "purchasing")` |

**Anti-pattern:**

- ❌ `@Tag(name = "Customer")` — uppercase first letter breaks the lowercase rule.
- ❌ `@Tag(name = "customer-sync")` — hyphen is not allowed in OpenAPI tag names; use the module name verbatim.

### 3. Response coverage from `Result<T, E>`

**Core concept:** when the use case returns `Result<T, E>`, every branch of `E` is a possible HTTP response. The controller's `@ApiResponses` must declare **every** branch — at minimum the 2xx (success) plus one `@ApiResponse` per error variant. The actual HTTP status mapping lives in `app/` (the only layer allowed to know about HTTP), but the **enumeration** of possible responses lives in the controller.

**Why it works:** Datom builds a typed client from the OpenAPI schema. If a 422 branch exists in `E` but no `@ApiResponse(responseCode = "422")` is declared, Datom's generated client falls back to a generic `Error` type and loses the field-level info from the error DTO. The contract is incomplete.

**Example (erp):**

```java
// Use case returns Result<CustomerDto, CustomerSyncError> where CustomerSyncError is:
//   sealed interface CustomerSyncError permits
//       CustomerNotFound, InvalidCif, ErpExternalUnavailable {}
//
// Controller must list all three in @ApiResponses:
@ApiResponses({
    @ApiResponse(responseCode = "200", description = "Cliente sincronizado"),
    @ApiResponse(responseCode = "404", description = "Cliente no encontrado",
                 content = @Content(schema = @Schema(implementation = CustomerNotFound.class))),
    @ApiResponse(responseCode = "422", description = "CIF excede el límite del ERP Externo"),
    @ApiResponse(responseCode = "503", description = "ERP Externo no disponible")
})
```

**Anti-pattern:**

- ❌ Declaring only 200 and 500 in `@ApiResponses` — Datom sees every 4xx as a generic error and cannot branch its retry policy.

### 4. DTO field annotation

**Core concept:** every field in a request or response DTO (`application/dto/`) that has a non-obvious meaning — acronyms, fiscal identifiers, country codes, dates without context, units of measure — carries `@Schema(description = "...")`. Obvious-name fields (`String name`, `int quantity`) do not need it; the description adds nothing Datom didn't already infer.

**Why it works:** Datom's generated clients log incoming/outgoing payloads with `@Schema(description)` as the field's comment. A `String cif` with no description logs as `(int value)` style comments that mean nothing to the operator triaging a real issue. The description is the human-readable contract.

**Example (erp):**

```java
public record CustomerDto(
    @Schema(description = "NIF del cliente, sin prefijo de país", example = "B12345678")
    String vatNumber,

    @Schema(description = "Código ISO 3166-1 alpha-2 del país del NIF", example = "ES")
    String countryCode,

    @Schema(description = "Razón social completa; se trunca a 120 caracteres en Wingest")
    String legalName
) {}
```

**Anti-pattern:**

- ❌ A field with `@Schema(description = "")` — same as no annotation; Datom's library preview shows an empty tooltip.
- ❌ A field with no annotation but a non-obvious name (`String coddiv`, `BigDecimal tipirpf`) — Datom's operator has to read source to understand what it carries.

### 5. Auto-generated endpoints and base configuration

**Core concept:** SpringDoc OpenAPI mounts **three** endpoints at the **server root** — the bridge declares **no** `server.servlet.context-path`:

- `/swagger-ui.html` — Swagger UI (browser). Redirects to `/swagger-ui/index.html`.
- `/v3/api-docs` — OpenAPI JSON (Datom's client generator reads this).
- `/v3/api-docs.yaml` — OpenAPI YAML (humans review this).

The REST routes carry their own `/api/...` prefix in the controller (`@RequestMapping("/api/customers")`, `@RequestMapping("/api/sales-notes")`, …), so a request path looks like `/api/customers/sync` — the OpenAPI endpoints are the only ones at the root.

**Authentication:** all of them (`/swagger-ui.html`, `/swagger-ui/**`, `/v3/api-docs*`, `/webjars/**`) require **Basic Auth** with the role `DOCS_VIEWER` (`SecurityConfig.DOCS_PATHS`). The browser prompts for credentials (realm `erp-bridge-docs`) before rendering the UI; the single valid user is `erp.security.swagger-username` (default `docs-viewer`) with `erp.security.token` as password (`SwaggerUserDetailsService`). `try-it-out-enabled: true` works because the browser is already authenticated in that realm.

**Grouped views (future, not today):** the bridge declares **no** `GroupedOpenApi` bean, so the contract is served as a single definition and the UI shows no definition selector. `/v3/api-docs/{group}` (e.g. `/v3/api-docs/v1`) does not exist — it would only appear if a `GroupedOpenApi` bean were added, and it is the natural home for a future API-version split (see `ADR-002 §15`).

The minimum configuration in `app/src/main/resources/application.yml`:

```yaml
springdoc:
  swagger-ui:
    path: /swagger-ui.html
    try-it-out-enabled: true
  api-docs:
    path: /v3/api-docs
```

**Why it works:** the `try-it-out-enabled: true` flag lets Datom poke endpoints from the Swagger UI during integration testing; without it, they have to deploy a curl script. The `path` values pin the OpenAPI endpoints at the server root, exactly where Datom already consumes them (`/v3/api-docs`), matching `AGENTS.md §4` (both `path` values are SpringDoc's defaults — the block documents them, it does not override them).

**Anti-pattern:**

- ❌ Adding `@Bean SecurityFilterChain` rules that block `/v3/api-docs` or `/swagger-ui.html` — Datom's contract consumer cannot generate code without the JSON.
- ❌ Adding a `server.servlet.context-path` (e.g. `/api/v1`) later — it would shift every OpenAPI endpoint away from the `/v3/api-docs` and `/swagger-ui.html` paths Datom already consumes and break the published contract.

### 6. Result-mapping at the HTTP boundary

**Core concept:** the controller never decides HTTP statuses. It returns `Result<T, E>`; a single `ResultMapper` (in `app/`) maps every branch of `E` to a status code (200, 422, 404, 503, etc.). The controller's job is **annotation + delegation**, not response shaping.

**Why it works:** keeps business errors out of the transport layer. Adding a new branch to `E` (say, a new fiscal error) updates the mapper once and every controller inherits the new status. The controller does not duplicate the mapping.

**Example (erp) — single mapper in `app/`:**

```java
@Component
class ResultMapper {
    ResponseEntity<?> toResponse(Result<?, ? extends Exception> result) {
        return switch (result) {
            case Result.Ok<?> ok -> ResponseEntity.ok(ok.value());
            case Result.Error<?, ? extends Exception> err -> switch (err.cause()) {
                case CustomerNotFound e -> ResponseEntity.status(404).body(e);
                case InvalidCif e        -> ResponseEntity.status(422).body(e);
                case ErpExternalUnavailable e -> ResponseEntity.status(503).body(e);
                // ...
            };
        };
    }
}
```

**Anti-pattern:**

- ❌ `if (result.isError()) return ResponseEntity.status(500).body(...)` inside the controller — the controller stops being a pure delegation shell.
- ❌ Different status codes for the same error in different controllers — Datom's typed client sees two different error shapes for one logical failure.

### 7. Vendor neutrality of the HTTP layer

**Core concept:** a controller is **agnostic to the active ERP adapter** (ADR-064). It declares no conditional annotation, mentions no ERP selector and imports nothing from `infrastructure.erp`. The vendor is decided **only** by the secondary adapters, through the single global `erp.adapter` selector (ADR-018).

**Why it works:** the OpenAPI document is the contract Datom consumes. A controller conditioned by `erp.adapter` vanishes from that document the moment the vendor changes, and Datom receives a 404 on an endpoint it was promised. The fail-fast that ADR-052 was after does not need the condition: with no adapter there is no use case, and the mandatory constructor injection of the controller breaks the startup with `NoSuchBeanDefinitionException` instead of silently removing the endpoint.

**Example (erp) — a vendor-agnostic controller:**

```java
@Tag(name = "customer", description = "Customer synchronization")
@RestController
@RequestMapping("/customers")
public class CustomerController {

    private final SyncCustomerUseCase syncCustomerUseCase;

    public CustomerController(SyncCustomerUseCase syncCustomerUseCase) {
        this.syncCustomerUseCase = syncCustomerUseCase;
    }
}
```

**Anti-pattern:**

- ❌ `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")` on a controller — the endpoint disappears from `/v3/api-docs` when the vendor changes.
- ❌ `@Value("${erp.adapter}")` injected into a controller — the HTTP layer now knows the vendor, and the vendorization leaks into the transport.
- ❌ A controller importing a `Wingest*` adapter — the boundary is bound to one vendor instead of to the port.

> The build enforces this: `ControllerVendorNeutralityTest` runs in every module and a repo-wide sweep runs in `app/`. A violation fails `./mvnw test` with the offending file and line.

## Project Anchors

> If `AGENTS.md` or any ADR contradicts this skill, **the docs win**. This skill is the operative encoding; the docs are the truth.

Canonical sources this skill defers to (do NOT duplicate their content here — link only):

- **`AGENTS.md §4`** — *API documentation with Swagger (SpringDoc OpenAPI)* — the project's golden rule for REST contract documentation; the source from which this content was extracted.
- **`docs/architecture/adr/ADR-002-stack-tecnológico.md` §2.7 + §9** — *Documentación API* — the architectural justification (SpringDoc OpenAPI 2.x with Spring Boot 4.x, Jakarta annotations, grouping by `@Tag`).
- **`docs/architecture/adr/ADR-002-stack-tecnológico.md` §10** — *Versionado de API* — the historical versioned-prefix decision; the bridge no longer mounts a context path, so the live routes are the ones in `AGENTS.md §4` (the ADR is kept as historical record).
- **`docs/architecture/adr/ADR-064-controladores-agnosticos-al-adaptador-erp.md`** — *Controllers agnósticos al adaptador ERP* — the vendor neutrality of the HTTP layer (§7): the selector chooses the adapter, never the endpoint.
- **`docs/requirements/SPEC.md`** — *RF/RNF* — the inputs that drive which endpoints exist; the response-codes table for each RF is declared in its `§X.X Respuesta` section.

If `AGENTS.md §4` changes (new annotation rule, new endpoint path convention, etc.), this skill's anchors update; the scoring rubric is a *checklist* derived from the canonical docs, not an alternative source of truth. When the docs change, re-run `sdd-verify` against this skill using the same spec format as `sdd-verify-report-skill_clean_architecture.md`.