# ERP Bridge — Agent Instructions

> Project: **erp** (`com.digalco.erp:erp-bridge-parent` v0.1.0-SNAPSHOT)
> **Stateless** bridge between **Datom** (operational ERP, source of truth) and the
> **External ERP** (invoicing + accounting). Sole JDBC consumer against the
> External ERP. Exposes a synchronous REST API to Datom.
>
> AGENTS.md is a **router**. Operational rules live in skills (§8) and ADRs
> (§7). When a trigger matches, load the skill — do not rediscover it from
> the ADR each time.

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

Dependencies and versions are managed in `<dependencyManagement>` of the **root pom**. Do not add hardcoded versions in child modules.

---

## 2. Module layout

```
erp/
├── app/          Spring Boot entry point + HTTP transport (only @RestController)
├── shared/       Result<T,E>, base errors, framework exceptions, cross-module ERP adapters (ADR-005)
├── test-support/ Testcontainers fixtures (MSSQL Singleton, one container per reactor) + base @DynamicPropertySource + per-module database provisioning for the ITs (ADR-019 + ADR-020)
├── customer/     RF-4 ✅, RF-4b ⬜, RF-4c ⬜
├── provider/     RF-5, RF-5b, RF-5c
├── catalog/      RF-6, RF-6b, RF-6c  (products)
├── sales/        RF-1, RF-3, RF-7, RF-7b, RF-7c
└── purchasing/   RF-2, RF-8, RF-8b, RF-8c
```

Per-module layers, port/adapter rules, dependency direction, and reference-data projection convention live in the **`clean-architecture` skill** (trigger: *module boundary, port, adapter, layer, @Autowired, JPA entity in use case, reference data*). Load it before any layer decision.

Reference-data projections (postal codes, payment methods) live in **`shared/application/projection/`** — they are a capability's output contract, not an infrastructure artifact (ADR-023). No `application/` layer may import an `infrastructure` package, own module or cross-module.

Cross-module value objects consumed by ≥ 2 business modules live in `shared/domain/valueobjects/`.

---

## 3. Code conventions

- **SOLID + DRY**. Apply SOLID principles (SRP, OCP, LSP, ISP, DIP) and DRY at every layer — class, use case, port, adapter. See §10 for the hard-rule form.
- **No Lombok**. Records for DTOs and value objects.
- **Sealed types** for closed hierarchies (`Result<T,E>`, domain errors).
- **Constructor injection**, no `@Autowired` on fields.
- **Explicit SLF4J** (`private static final Logger log = ...`), no Lombok.
- **Packages**: `com.digalco.erp.<module>.<layer>`.
- **Naming**: all code is in English — identifiers, comments, test names. Spanish is allowed **only**
  for user-facing messages (API error payloads, Swagger/OpenAPI descriptions aimed at the consumer)
  and for the physical table/column names of the legacy Wingest ERP (e.g. `@Column(name = "CODPOS")`).
  See [ADR-024](docs/architecture/adr/ADR-024-english-only-codebase-language-convention.md).
- **DTOs**: immutable `record`, no setters.
- **Errors**: `Result<T,E>` model for expected cases; exceptions only for unexpected/framework errors.
- **No Javadoc.** Class header, fields, methods, public surface — none of it. Code must be self-documenting through naming and tests. Inline `//` comments only when they explain a non-obvious *why* (workaround, external constraint, business invariant the code does not express). Rationale, examples, and "future work" rosters live in `docs/architecture/adr/ADR-XXX-*.md` and `odd/tasks/*.md`. Reference: `odd/tasks/javadoc-package-info-cleanup.md`. **Exception:** OpenAPI annotations on controllers/DTOs are the public HTTP API contract (§4) and stay as documented there.
- VO construction (`create(...)` validated, bare `new X(...)` bypass) lives in the **`vo-construction` skill** (trigger: *new value object, new aggregate, factory, invariant, country, phone*).

---

## 4. API documentation with Swagger — see skill

Swagger annotations on every controller/endpoint/DTO are mandatory but live in the **`swagger-contracts` skill** (trigger: *@Tag, @Operation, @ApiResponse, @Schema, controller, swagger, openapi, REST contract*). Load it before any controller or DTO change.

The four endpoints are `/api/v1/swagger-ui.html`, `/api/v1/v3/api-docs`, `/api/v1/v3/api-docs.yaml` (with `server.servlet.context-path=/api/v1`).

---

## 5. Testing — see skill

Strict TDD (test first, one test per behavior, red → green → refactor, mocks only for external dependencies) lives in the **`tdd-strict` skill** (trigger: *TDD, test first, red green refactor, mock external, Testcontainers*). Load it before any non-trivial implementation or test review.

Quick reference: `./mvnw test` for unit/slice, `./mvnw verify` for full IT (Testcontainers — **requires Docker**).

The IT layer runs against a real SQL Server container in the Singleton pattern of the `test-support/` module (ADR-019): **one container for the whole reactor**, shared by every `*IT` of every module (ADR-020). Data isolation is guaranteed by **one database per module** inside that container (`erp_bridge_it_shared`, `erp_bridge_it_provider`, `erp_bridge_it_customer`), recreated at each module startup.

---

## 6. Environment gotchas

### 6.1 JAVA_HOME mandatory

System `java` is Java 11; it breaks `--release 25`. Set:

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
```

Use the `opt` symlink, never the `Cellar/<version>` path: `brew upgrade` moves the Cellar
version and breaks the pinned path.

### 6.2 MSSQL: wired in tests, not yet in production

Two separate facts — do not merge them:

- **Production is still not wired.** `mssql-jdbc` is in the root pom but the **production `spring.datasource.url` is not configured**. The production DataSource for `WingestCustomerGateway` (`customer/`) and the `WingestPostalCodeGateway`/`WingestPaymentMethodGateway` (`shared/`) is deferred to the `wingest-customer-adapter` and `wingest-postal-codes-adapter` follow-ups respectively.
- **Integration tests already run against real SQL Server** (ADR-019). The `*IT` of `shared/`, `provider/` and `customer/` hit a SQL Server container in Docker (Testcontainers, Singleton pattern in the `test-support/` module) — **not** an in-memory emulation. H2 survives only as the embedded datasource of the *slice* tests (`@DataJpaTest` without `replace=NONE`, the `@SpringBootTest` of the controllers). All three modules share **one** container (ADR-020) but never **one** database: each module gets its own, recreated at every module startup, so data stays isolated between modules and between runs.

### 6.3 Multi-module `spring-boot:run` reads the local repo, not `target/classes`

`mvn spring-boot:run -pl app -am` compiles siblings into `target/classes` but resolves cross-module Maven deps from `~/.m2/repository`. If a sibling JAR is older than its `target/classes`, the running app silently uses the stale JAR with no warning. **Rule of thumb:** before `spring-boot:run` on a module that depends on a sibling, run `./mvnw install -DskipTests` (15–30s on a warm cache) if any sibling was touched. Same rule applies to any other `-pl`-scoped goal (e.g. `./mvnw -pl <module> test` / `verify`): the sibling JAR is also resolved from the local repo, and staleness silently yields `cannot find symbol` cascades during the dependent module's test-compile.

Staleness check:

```bash
find . -name '*.class' -newer ~/.m2/repository/com/digalco/erp/erp-bridge-shared/0.1.0-SNAPSHOT/erp-bridge-shared-0.1.0-SNAPSHOT.jar -print 2>/dev/null
```

No output → JAR is current. Any output → install first.

### 6.4 No Lombok

Resist `@Data`, `@Builder`, etc. Verbose = the design wants a `record` or a different pattern.

---

## 7. Living documentation — ADRs and SPEC

| File | What's there (1-line summary) |
|---|---|
| [`README.md`](README.md) | Overview, commands, current state. |
| [`docs/requirements/SPEC.md`](docs/requirements/SPEC.md) | Numbered RF/RNFs (RF-1..RF-8) — drives all use cases. |
| [ADR-001](docs/architecture/adr/ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) | Communication pattern (sync REST, stateless bridge, JDBC). |
| [ADR-002](docs/architecture/adr/ADR-002-stack-tecnológico.md) | Stack decisions; §5 Clean Architecture, §2.7+§9 OpenAPI. |
| [ADR-003](docs/architecture/adr/ADR-003-customer-construction-strategy.md) | Customer aggregate construction strategy. |
| [ADR-004](docs/architecture/adr/ADR-004-coexistencia-multiples-adaptadores-erp-externo.md) | Per-module multi-adapter coexistence (Wingest + SQLpyme). |
| [ADR-005](docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md) | Cross-ERP lookup adapters in `shared/` + reference-data projections. |
| [ADR-006](docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md) | Country VO accepts ISO 3166-1 alpha-2; `CountryCode` enum deletion. |
| [ADR-007](docs/architecture/adr/ADR-007-two-path-vo-construction.md) | Two-path construction (validated + bypass canonical) — encoded in `vo-construction` skill. |
| [ADR-008](docs/architecture/adr/ADR-008-erp-gateway-naming-convention.md) | `Erp*Gateway` / `<Vendor>*Gateway` naming — encoded in `erp-gateway-naming` skill. |
| [ADR-009](docs/architecture/adr/ADR-009-politica-truncado-campos-sync-erp.md) | Field-level truncation: round-trip (422) vs derived (silent) — encoded in `truncation-policy` skill. |
| [ADR-010](docs/architecture/adr/ADR-010-mapper-phase-sub-packages.md) | Phase-based sub-packages under `wingest/mapper/` (facade + per-phase orchestrators + translators + helpers). |
| [ADR-011](docs/architecture/adr/ADR-011-country-and-phone-vo-split.md) | Country + PhoneNumber split into separate VOs — encoded in `vo-construction` skill. |
| [ADR-012](docs/architecture/adr/ADR-012-jpa-upsert-natural-pk.md) | `JpaRepository.save()` = UPSERT for natural-PK repos; no `@Version` / `@Lock` (single-caller invariant, ADR-001 §2.2). |
| [ADR-013](docs/architecture/adr/ADR-013-customer-sync-use-case-orchestration.md) | Customer sync orchestration lives in the use case; the gateway is a thin persistence adapter. |
| [ADR-014](docs/architecture/adr/ADR-014-provider-sync-use-case-orchestration.md) | Provider sync orchestration — same shape as ADR-013, applied to RF-5. |
| [ADR-015](docs/architecture/adr/ADR-015-usuprop-line3-null-collapse.md) | `UsupropFormatter` line 3 null-collapse strategy. |
| [ADR-016](docs/architecture/adr/ADR-016-per-country-postal-code-lookup-contract.md) | Per-country postal-code lookup: containment match + per-country fallback (ES strict, PT/Resto country fallback); port keeps 2 methods. |
| [ADR-017](docs/architecture/adr/ADR-017-lookup-codigos-postales-agnostico-del-erp.md) | Postal-code lookup capability is ERP-agnostic: per-country policies + country-code rule live under the vendor subtree; one country-code rule, one read-path resolver, one copy of the sync error texts. |
| [ADR-018](docs/architecture/adr/ADR-018-selector-unico-de-adaptador-erp.md) | One global ERP selector `erp.adapter` for every module and capability — replaces the four per-module selectors. |
| [ADR-019](docs/architecture/adr/ADR-019-testcontainers-mssql-singleton.md) | Integration tests run against real SQL Server via Testcontainers, Singleton pattern in the `test-support/` module — one container per Maven module. |
| [ADR-020](docs/architecture/adr/ADR-020-contenedor-mssql-unico-bd-por-modulo.md) | One MSSQL container for the whole reactor (reusable container enabled from the root POM) with **one database per module**, recreated at each module startup — data isolation between `shared`, `provider` and `customer`, and between runs. |
| [ADR-021](docs/architecture/adr/ADR-021-shared-wingest-mapping-utilities.md) | Cross-module Wingest mapping utilities live canonically in `shared/infrastructure/` (`MappingUtils`, `CurrencyColumnCodes`, `TrimmedStringConverter`); module-specific contracts and business DTOs stay in their module. |
| [ADR-022](docs/architecture/adr/ADR-022-payment-method-reference-projection-to-persistence.md) | The payment-method reference travels to the persistence layer as a `PaymentMethodProjection` (amends ADR-013 §2.1): the gateway writes `forpag` and rehydrates the domain name from `des` — no second ERP query. |
| [ADR-023](docs/architecture/adr/ADR-023-reference-data-projections-in-application-layer.md) | Reference-data projections live in `shared/application/projection/` (amends ADR-005 §"Reference-data projections"): a projection is a capability's output contract, not an infrastructure artifact — no `application/` layer imports `infrastructure/` anymore. |
| [ADR-024](docs/architecture/adr/ADR-024-english-only-codebase-language-convention.md) | The codebase is written in English (identifiers, comments, tests). Spanish survives only in user-facing messages and in Wingest physical table/column names. Renames `ErrorSincronizacion` → `CustomerSyncError` / `ProviderSyncError` and separates the `ProductType` wire code from the constant name. |
| [ADR-025](docs/architecture/adr/ADR-025-estado-facturacion-albaranes-wingest.md) | A sales note is invoiced **iff** `albfacca.NUMFAC > 0` (`EJEFAC` = invoice exercise). `IDVENTA` is an internal registration counter and is **never** a billing signal — it is projected nowhere near `invoiced()`. Sync/update aborts with `SalesNoteAlreadyInvoicedException` when `NUMFAC > 0`. |

**Rule:** if an architectural decision is not in an ADR and is relevant, propose a new ADR. Don't decide on the fly.

---

## 8. Agent Skills (load on demand)

This project ships Agent Skills (per the agentskills.io spec) under `skills/`. Each skill is a folder with a `SKILL.md`; only `name` + `description` (with trigger phrases) are visible at discovery; the body loads on activation when a trigger matches.

**Activation rule:** when a task matches a skill's trigger phrases, load that skill's `SKILL.md` BEFORE writing any code or making any architectural decision. AGENTS.md is an index, not a knowledge base.

### 8.1 Available skills

| Skill | Triggers (excerpt) | Source of truth |
|---|---|---|
| `clean-architecture` | module boundary, port, adapter, layer, dependency direction, @Autowired, JPA entity in use case, reference data, postal-code lookup | ADR-002 §5 + ADR-005 + this §2 |
| `swagger-contracts` | @Tag, @Operation, @ApiResponse, @Schema, controller, REST contract, Datom contract | ADR-002 §2.7 + §9 + §10 + this §4 |
| `tdd-strict` | TDD, test first, red green refactor, mock external, Testcontainers, no mock on SUT | this §5 + ADR-002 §7 + ADR-019 + ADR-020 |
| `erp-gateway-naming` | gateway naming, Erp*Gateway, Wingest*Gateway, vendor, @ConditionalOnProperty, erp.adapter | ADR-008 + ADR-005 + ADR-018 |
| `truncation-policy` | truncate, round-trip, derived field, CIF too long, IBAN length, 422 validation, mapper MAX, varchar overflow | ADR-009 |
| `vo-construction` | new value object, new aggregate, factory, invariant, country, phone, ISO 3166-1 alpha-2, two-path | ADR-007 + ADR-011 |
| `jpa-repository-conventions` | JPA repository, JpaRepository, save(), UPSERT, EntityManager.merge, natural PK, @Version, @Lock, PESSIMISTIC_WRITE, reload after save, reload-after-UPSERT, findById after save, orElseThrow missing row | ADR-012 + ADR-007 §3.8 |
| `uml-diagrams` | UML, class diagram, diagrama de clases, diagrama UML, aggregate diagram, domain model diagram, entity diagram, value object diagram, SVG diagram, cardinality, composition diamond | docs/design/README.md + ADR-024 + this §8 |

All paths under `skills/<name>/SKILL.md`. Each skill has `assets/`, `references/`, `scripts/` subfolders per the `clean-architecture` precedent.

### 8.2 Adding a new skill

1. Create `skills/<name>/SKILL.md` following the `clean-architecture` template: YAML frontmatter with `description: >` (triggers first), then `> When to activate`, `## Core Principle`, `## Scoring` (0/1/2 table + pass band), numbered `### N.` sections, `## Project Anchors` (no number prefix, defer to canonical docs).
2. Add subfolders `assets/`, `references/`, `scripts/` with `.gitkeep`.
3. Add a row to §8.1 with triggers.
4. Do NOT duplicate ADR/AGENTS content in the skill — link via `## Project Anchors`.

### 8.3 When AGENTS.md and a skill conflict

The canonical docs (AGENTS.md, ADRs) win. The skill's `## Project Anchors` always defers. When the docs change, re-run `sdd-verify` against the affected skill using the `skill_clean_architecture` spec format.

---

## 9. How to work in this repo

### Small changes (one module, no architectural change)

1. Load the relevant skill(s) from §8.1 by trigger match.
2. TDD: red test first → green → refactor.
3. **Annotate new/updated endpoints with Swagger** (load `swagger-contracts`).
4. Run `./mvnw -pl <module> verify` before closing.

### Substantial changes (new module, new pattern, new stack)

Use the **ODD** flow. Each change writes a feature document at
`odd/tasks/<feature-name>.md`, with an Engram mirror under the topic
`odd/<feature-name>/tasks`. The index of feature documents lives in
[`odd/README.md`](odd/README.md).

Small, well-understood changes need no feature document.

Historic flows — **not to be used for new work**:

- SDD (engram): artifacts survive only as `docs/sdd-archive-<change>.md`
  (2026-09-11 → 2026-09-18).
- OpenSpec: artifacts live in `openspec/` (2026-09-21 → 2026-10-05). No OpenSpec
  CLI is installed or invoked; the directory is read-only history.

### Commit conventions

- Conventional commits (`feat:`, `fix:`, `test:`, `refactor:`, `docs:`, `chore:`).
- Scope by module when applicable: `feat(customer): ...`.
- No "Co-Authored-By" or AI attribution.
- **The agent does NOT commit automatically.** Before every `git commit`, the agent asks the user for explicit authorization. When the user explicitly authorizes a commit, the agent executes it following the commit conventions above (Conventional Commits, module scope, no `Co-Authored-By`, no AI attribution). `git add` is allowed as part of preparing a commit the user has explicitly authorized — the user inspects the staged diff before approving the commit.
- **Branches:** the agent asks for explicit per-operation user authorization before any branch-mutating op — `git checkout <branch>`, `git switch`, `git branch` (create/delete), `git worktree`, and any other branch-mutating operation. Same ask-then-authorize model as commits and other state-changing git operations below.
- Read-only inspection (`git status`, `git log`, `git diff`, `git show`, `git ls-tree`, `git grep`) is free. Other state-changing git operations (`git push`, `git pull --rebase`, `git merge`, `git cherry-pick`, `git rebase`, `git reset`, `git tag`, `gh pr create`, `gh pr merge`) follow the **same ask-then-authorize model as commits**: ask first, execute only when the user grants explicit per-operation authorization. The user owns every mutation; explicit per-op authorization does not carry forward across sessions.

---

## 10. Hard rules (short — see skills for detail)

- ❌ Modify `<dependencyManagement>` in the root pom without an ADR justifying it.
- ❌ Add Lombok.
- ❌ Import `org.springframework.*` or `jakarta.persistence.*` from `domain/` — see `clean-architecture` skill §1, §5.
- ❌ Import an `infrastructure` package from an `application` layer, own module or cross-module — see `clean-architecture` skill §2. **Enforced by the build** for the production `application` layer of `shared`, `customer` and `provider`: `ApplicationLayerDependencyTest` fails the build if any of them references an infrastructure package (ADR-023). A new module with an `application` layer needs its own guard test.
- ❌ `@Autowired` on fields — see `clean-architecture` skill.
- ❌ Create a JPA repository without first defining the port in `application/ports/` — see `clean-architecture` skill §3.
- ❌ Skip tests — see `tdd-strict` skill.
- ❌ Let `app/` know about business; `app/` only wires and transports — see `clean-architecture` skill §7.
- ❌ Invent versions. If a dependency is not in the root pom, ask first.
- ❌ Expose a REST endpoint without Swagger annotations — see `swagger-contracts` skill.
- ❌ Truncate round-trip fields (CIF/IBAN/BIC) silently or `@Size` them in the DTO — see `truncation-policy` skill.
- ❌ Name a port `ExternalXxxRepository` — use `ErpXxxGateway` — see `erp-gateway-naming` skill.
- ❌ Validate a VO in the use case or DTO; the VO owns its invariant — see `vo-construction` skill.
- ❌ Violate SOLID principles (**S**ingle Responsibility, **O**pen/Closed, **L**iskov Substitution, **I**nterface Segregation, **D**ependency Inversion) at any layer (class, use case, port, adapter).
- ❌ Duplicate logic, business rules, or knowledge that should live in one place (DRY) — extract, don't copy.
- ❌ Run any state-changing git operation without explicit per-operation user authorization (see §9).
- ❌ Auto-verify the diagrams in `docs/design/` before handing them over — no render, no spot-check, no geometry check. The owner validates them — see `uml-diagrams` skill §5.

---

## 11. Quick commands

```bash
# Compile everything
./mvnw compile

# Test a specific module
./mvnw -pl customer test

# Full suite (includes Testcontainers — requires Docker)
./mvnw verify

# Start the app (smoke test: curl /actuator/health)
./mvnw -pl app spring-boot:run

# Package the JAR
./mvnw -pl app package
```

JAVA_HOME reminder: see §6.1.