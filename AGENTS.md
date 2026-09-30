# ERP Bridge — Agent Instructions

> Project: **erp** (`com.digalco.erp:erp-bridge-parent` v0.1.0-SNAPSHOT)
> **Stateless** bridge between **Datom** (operational ERP, source of truth) and the
> **External ERP** (invoicing + accounting). Sole JDBC consumer against the
> External ERP. Exposes a synchronous REST API to Datom.
>
> Current state: **Phase 1 — Customer sync foundation (RF-4) closed.** Stack:
> Spring Boot 4.1.0, Java 25 LTS, SpringDoc OpenAPI 2.6.0, Resilience4j 2.2.0.
> 417 + 198 + 1 tests green (`./mvnw -pl shared,customer,app -am verify`).
> Next body of work: **RF-4b / RF-4c** (customer deletion) or **RF-5** (provider
> sync).

---

## 1. Stack and versions (do not invent others)

| Component | Version / Location |
|---|---|
| Java | **25 LTS** (not system Java 11) |
| Maven | 3.9.14 via `./mvnw` |
| Spring Boot | 4.1.0 |
| Spring Data JPA | via `spring-boot-dependencies` |
| mssql-jdbc | 13.4.0 |
| Resilience4j | 2.2.0 |
| SpringDoc OpenAPI | 2.6.0 |
| Testing | JUnit 5.11 + Mockito 5.14 + AssertJ 3.26 + Testcontainers 1.20 |

Dependencies and versions are managed in the `<dependencyManagement>` of the
**root pom**. Do not add hardcoded versions in child modules.

---

## 2. Module layout

```
erp/
├── app/          Spring Boot entry point + HTTP transport (the only layer with @RestController)
├── shared/       Cross-cutting types: Result<T,E>, base errors, framework exceptions, and cross-module ERP adapter subtrees for reference-data lookups (see ADR-005)
├── customer/     RF-4 ✅, RF-4b ⬜, RF-4c ⬜
├── provider/     RF-5, RF-5b, RF-5c
├── catalog/      RF-6, RF-6b, RF-6c  (products)
├── sales/        RF-1, RF-3, RF-7, RF-7b, RF-7c
└── purchasing/   RF-2, RF-8, RF-8b, RF-8c
```

### 2.1 Layers per module (Clean Architecture)

Each **business** module and `shared`:

```
<module>/
├── domain/           Entities and value objects (pure POJOs / records)
├── application/      Use cases + ports (interfaces) + input/output DTOs
└── infrastructure/   external/ (ERP adapters) + http/controller/ + config/ + projection/ (reference-data lookups; see §2.1 exception clause)
```

The `external/` package hosts adapters to the external ERP (one
sub-package per ERP, e.g. `wingest/` for JDBC against MS SQL, `sqlpyme/`
for REST). See ADR-004 for the full convention and ADR-005 for the
cross-module variant that lives under `shared/` when a lookup is
consumed by ≥ 2 business modules.

Analogously, cross-module **domain value objects** (records or sealed
enums) consumed by ≥ 2 business modules live in
`shared/domain/valueobjects/` — see the package-level Javadoc for the
current contents. The criterion (≥ 2 consumers) mirrors ADR-005 §6
but applies to the domain layer.

**Golden rule** (non-negotiable):

- `domain` does **NOT** import Spring or JPA. Pure Java code.
- `application` depends only on `domain`. Defines the `ports` (interfaces).
- `infrastructure` implements the `ports` and contains framework dependencies.
- **Ports return domain types only.** The use case maps domain ↔ DTO for the
  transport layer. The adapter never imports a class from `application/dto/`.
- In `app/` everything is wired with `@Configuration`/`@Bean` and the HTTP server is mounted.

*Exception*: ports may return projection types from `infrastructure/external/projection/` when the operation is a read-only lookup of external reference data (e.g., postal codes, payment methods). The projection type makes the reference-data origin explicit at the type level. Projection ports always have a corresponding use case that orchestrates any business-level fallback logic.

If a domain class needs `@Entity`, it's in the wrong layer.

---

## 3. Code conventions

- **No Lombok**. Records for DTOs and value objects.
- **Sealed types** for closed hierarchies (e.g. `Result<T,E>`, domain errors).
- **Constructor injection**, no `@Autowired` on fields.
- **Explicit SLF4J** (`private static final Logger log = ...`), no Lombok.
- **Packages**: `com.digalco.erp.<module>.<layer>`.
- **Naming**: domain methods in Spanish when they come from the SPEC
  (`sincronizarCliente`, `obtenerProveedor`). Public HTTP API in English.
- **DTOs**: immutable `record`, no setters.
- **Errors**: `Result<T,E>` model for expected cases; exceptions only for
  unexpected or framework errors.
- **Unit tests** also in Spanish for Given/When/Then when they come from the SPEC.

---

## 4. API documentation with Swagger (SpringDoc OpenAPI)

**Every REST API exposed by the bridge MUST be documented with Swagger via
SpringDoc OpenAPI** (see ADR-002 §2.7 and §9). This is not optional:
Swagger is the living contract consumed by Datom.

### 4.1 Auto-generated endpoints

| Resource | Path | Purpose |
|---|---|---|
| Swagger UI | `/swagger-ui.html` | Human interface, navigable, grouped by `@Tag`. |
| OpenAPI JSON | `/v3/api-docs` | Machine-readable contract for Datom and other clients. |
| OpenAPI YAML | `/v3/api-docs.yaml` | Same, in YAML. |

With `server.servlet.context-path=/api/v1`, paths become:
`/api/v1/swagger-ui.html`, `/api/v1/v3/api-docs`, etc.

### 4.2 Mandatory annotations

On **every controller** and **every endpoint**:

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
        @ApiResponse(responseCode = "503", description = "ERP Externo no disponible")
    })
    @PostMapping
    public Result<ClienteDto, ErrorSincronizacion> sincronizar(
            @Valid @RequestBody SincronizarClienteRequest request) { ... }
}
```

Hard rules:

- **Every controller** carries `@Tag(name = "<module>")` (module lowercase).
- **Every public method** carries `@Operation(summary = "...")` in Spanish, imperative form.
- **Every possible response** is declared with `@ApiResponse` (at minimum: 2xx plus all
  errors from the `Result` the use case may return).
- **Every DTO field** carries `@Schema(description = "...")` when its meaning isn't obvious.

### 4.3 Minimum configuration

In `app/src/main/resources/application.yml`:

```yaml
springdoc:
  swagger-ui:
    path: /swagger-ui.html
    try-it-out-enabled: true
  api-docs:
    path: /v3/api-docs
```

If a new REST endpoint is added without Swagger annotations, **the code review
must reject it**. It's part of the contract, not decoration.

---

## 5. Testing — Strict TDD (ACTIVE)

Rules when implementing any change:

1. **Test first**. Do not write production code without a red test that demands it.
2. **One test per behavior**, not per method. Name the behavior.
3. **Cycle**: red → green → refactor. No "I'll write everything and test later".
4. **Coverage**: cover the happy path + at least one relevant error case per test.
5. **Fast tests** in `src/test/java`, integration tests with Testcontainers
   clearly marked and separated.
6. **Mocks only for external dependencies** (JDBC client to the External ERP, etc.).
   Don't mock the system under test or its own value objects.
7. Commands:
   ```bash
   ./mvnw test                      # unit only
   ./mvnw verify                    # unit + integration (Testcontainers)
   ./mvnw -pl <module> test         # a single module
   ```

---

## 6. Environment gotchas

### 6.1 JAVA_HOME mandatory

The `java` on PATH (`/usr/bin/java`) is **Java 11**. It breaks `--release 25` with
*"release version 25 not supported"*.

```bash
export JAVA_HOME=/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH
```

If you see compilation errors with `release 25`, check this first.

### 6.2 MSSQL not yet in use (production DataSource)

`mssql-jdbc` is referenced in the root pom but the **production MSSQL DataSource
is not configured**. Do not add `spring.datasource.url` / `spring.datasource.username`
properties pointing at Wingest until the dedicated change wires them. The H2
test profile (`MODE=MSSQLServer`) covers every test today.

- `customer/` ships the `WingestCustomerGateway` adapter (`@Component` + `@ConditionalOnProperty(name = "erp.customer.adapter", havingValue = "wingest")`) with 163 fields mapped on `CustomerEntity`. Tests run against H2. The production `DataSource` for Wingest MSSQL is deferred to the `wingest-customer-adapter` change (also handles the Testcontainers MSSQL swap from H2).
- `shared/` ships the Wingest JPA adapter for the `poblacio` table (`WingestPostalCodeGateway`) and the `forpag` table (`WingestPaymentMethodGateway`) wired against the H2 in-memory test profile (`MODE=MSSQLServer`). They are **not domain logic** — they implement the reference-data projection pattern from [ADR-005](docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md) under the §2.1 exception clause. The production `DataSource` for `shared/` is deferred to the `wingest-postal-codes-adapter` follow-up.

### 6.3 No Lombok

Resist the temptation to add `@Data`, `@Builder`, etc. If something seems verbose,
it's a **signal** that the design wants a `record` or a different pattern.

### 6.4 Multi-module `spring-boot:run` reads the local repo, not `target/classes`

`mvn spring-boot:run -pl app -am` compiles sibling modules into `target/classes`
but resolves cross-module Maven dependencies from `~/.m2/repository`. If a sibling
JAR (e.g. `erp-bridge-shared`) is older than its `target/classes`, the running app
silently uses the stale JAR and ignores freshly added beans — there is no warning.

**Rule of thumb:** before `spring-boot:run` on a module that depends on a sibling,
run `./mvnw install -DskipTests` if any sibling was touched. Cost ~15–30s on a
warm cache. If unsure, install.

Quick staleness check:

```bash
find . -name '*.class' -newer ~/.m2/repository/com/digalco/erp/erp-bridge-shared/0.1.0-SNAPSHOT/erp-bridge-shared-0.1.0-SNAPSHOT.jar -print 2>/dev/null
```

No output → JAR is current. Any output → install first.

The same trap applies to `mvn spring-boot:run -pl app` from the root or from inside
`app/`. The `-am` flag does not help — it only ensures compilation, not installation.

---

## 7. Living documentation (read before starting)

| File | What's there |
|---|---|
| [`README.md`](README.md) | Overview, commands, current state |
| [`docs/requirements/SPEC.md`](docs/requirements/SPEC.md) | Numbered RF/RNFs (RF-1..RF-8) |
| [`docs/architecture/adr/ADR-001-...md`](docs/architecture/adr/) | Communication pattern and structure |
| [`docs/architecture/adr/ADR-002-...md`](docs/architecture/adr/) | Stack decisions (includes Swagger in §2.7 and §9) |
| [`docs/architecture/adr/ADR-003-...md`](docs/architecture/adr/) | Customer aggregate construction strategy |
| [`docs/architecture/adr/ADR-004-...md`](docs/architecture/adr/) | Multi-adapter coexistence for the external ERP (Wingest + SQLpyme) |
| [`docs/architecture/adr/ADR-005-...md`](docs/architecture/adr/) | Cross-ERP lookup adapter convention (cross-module subtrees in `shared/`) + reference-data projections (§2.1 exception clause) |
| [`docs/architecture/adr/ADR-006-...md`](docs/architecture/adr/) | Open country code in customer sync (ISO 3166-1 alpha-2; `CountryCode` enum deletion) |
| [`docs/architecture/adr/ADR-007-...md`](docs/architecture/adr/) | Two-path construction for VOs and aggregates (validated + bypass canonicals) |
| [`docs/architecture/adr/ADR-008-...md`](docs/architecture/adr/) | ERP integration port/adapter naming convention (`Erp*Gateway` / `*Vendor*Gateway`) |
| `docs/architecture/adr/ADR-XXX-...md` | Additional ADRs (consult before making technical decisions) |

**Rule**: if an architectural decision is not in an ADR and is relevant,
propose a new ADR. Don't decide on the fly.

---

## 8. Agent Skills (load on demand)

This project ships Agent Skills (per the agentskills.io spec) committed to git
under `skills/`. Each skill is a folder with a `SKILL.md` that an AI agent
loads on demand via progressive disclosure — only `name` and `description`
from the YAML frontmatter are visible at discovery; the body loads on
activation.

**Activation rule:** when a task matches a skill's trigger phrase in §8.1,
load that skill's `SKILL.md` BEFORE writing any code or making any
architectural decision.

### 8.1 Available skills

| Skill | Path | Source of truth | Status |
|-------|------|-----------------|--------|
| `clean-architecture` | `skills/clean-architecture/SKILL.md` | ADR-002 §5 + AGENTS.md §2.1 | available |
| `tdd-strict` | — | AGENTS.md §5 | *(future)* |
| `swagger-contracts` | — | AGENTS.md §4 | *(future)* |

`*(future)*` rows are placeholders for upcoming changes. Do NOT try to load them
— the files do not exist yet.

### 8.2 How they work (progressive disclosure)

1. **Discovery.** At startup the agent sees only the frontmatter (`name` +
   `description` with its trigger phrases) for every skill in `skills/`. The
   body is NOT loaded yet — the agent does not even know what each skill says.
2. **Activation.** When the current task matches a trigger phrase, the agent
   loads the full `SKILL.md` BEFORE writing any code. The skill's
   `## Core Principle`, `## Scoring` rubric, and concept sections then drive
   the work.
3. **Conflict rule.** If `AGENTS.md` or any ADR contradicts a skill, **the
   docs win**. The skill's `## Project Anchors` section defers to the
   canonical docs — it never replaces them. When the docs change, re-run
   `sdd-verify` against any skill that references them.

### 8.3 Adding a new skill

1. Create `skills/<name>/SKILL.md` following the same template — YAML
   frontmatter with `Trigger phrases:` line, then `## Core Principle`,
   `## Scoring`, numbered concept sections, and `## Project Anchors`.
2. Add a row to §8.1 with the same trigger pattern. Mark `Status` as
   `available` once the file exists, `*(future)*` otherwise. Fill `Path` and
   `Source of truth` only when `Status` is `available`.
3. Do NOT duplicate content from `AGENTS.md` or any ADR — link to them via
   the skill's `## Project Anchors` section instead. The skill is the
   operative encoding; the docs are the truth.

---

## 9. How to work in this repo

### For small changes (one module, no architectural change)

1. Find the SPEC (RF/RNF) that motivates the change.
2. TDD: write a red test first.
3. Implement to green, refactor.
4. **Annotate new/updated endpoints with Swagger** (see §4).
5. Run `./mvnw -pl <module> verify` before closing.

### For substantial changes (new module, new pattern, new stack)

Use the SDD flow:

```
/sdd-new <change-name>          # exploration + proposal
/sdd-continue <change-name>     # specs → design → tasks → apply → verify → archive
```

Each artifact lives in engram under the key `sdd/{change-name}/<phase>`.

### Commit conventions

- Conventional commits (`feat:`, `fix:`, `test:`, `refactor:`, `docs:`, `chore:`).
- Scope by module when applicable: `feat(customer): ...`.
- No "Co-Authored-By" or AI attribution.
- **The agent does NOT commit.** Run `git status`, `git diff`, `git log`,
  `git show` and any other read-only inspection freely; staging, commits,
  push, pull, merge, rebase, cherry-pick, reset, branch switches, and any
  other state-changing git operation are out of scope. The user runs them.
  Asking once per session is not enough — this is a hard rule for the
  lifetime of the project. If a task seems to require a commit to land
  (e.g. "fix this and commit"), stop and surface the situation: the user
  will commit themselves.

---

## 10. What NOT to do

- ❌ Modify `<dependencyManagement>` in the root pom without an ADR justifying it.
- ❌ Add Lombok to `<dependencies>`.
- ❌ Import `org.springframework.*` or `jakarta.persistence.*` from `domain/`.
- ❌ Use `@Autowired` on fields.
- ❌ Create a new JPA repository without first defining the port in `application/`.
- ❌ Skip tests ("I'll add them later").
- ❌ Let `app/` know about business; `app/` only wires and transports.
- ❌ Invent versions. If a dependency is not in the root pom, ask first.
- ❌ Expose a REST endpoint without Swagger annotations (§4). The contract with Datom requires it.
- ❌ **Run any state-changing git operation.** `git add`, `git commit`,
  `git push`, `git pull --rebase`, `git merge`, `git cherry-pick`,
  `git rebase`, `git reset` (hard or mixed), `git checkout <branch>`,
  `git switch`, `git branch -d`, `git tag`, `gh pr create`, `gh pr merge`
  and any equivalent. Read-only inspection (`git status`, `git log`,
  `git diff`, `git show`, `git ls-tree`, `git grep`) is fine and
  expected — the agent uses these to investigate and report. The user
  owns every mutation of the repo state. The agent may *suggest* a
  commit message or a branch name in its reply, but must never run the
  command itself. If the user authorizes one operation in this session,
  that authorization does **not** carry forward to the next session or to
  a different operation: re-confirm every time.

---

## 11. Quick commands

```bash
# Compile everything
./mvnw compile

# Test a specific module
./mvnw -pl customer test

# Full suite (includes Testcontainers)
./mvnw verify

# Start the app (smoke test: curl /actuator/health)
./mvnw -pl app spring-boot:run

# Package the JAR
./mvnw -pl app package
```

JAVA_HOME reminder: see §6.1.
