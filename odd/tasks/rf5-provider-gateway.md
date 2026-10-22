---
id: rf5-provider-gateway
module: provider
title: "Puerto y adaptador ErpProviderGateway con UPSERT y preflight 422"
status: in-progress
updated: 2026-10-14
rf: RF-5
---

# Feature: rf5-provider-gateway

## Objective

Create the **port + adapter** that drives the `proveedo` table for
RF-5 provider sync. The gateway:

1. Looks up a provider by `code` (natural PK) and returns it as
   `Optional<Provider>` with a resolved `PostalCodeProjection`.
2. Synchronises a `Provider` aggregate via **UPSERT** (`save` →
   `findById` reload → `toDomain(reloaded)`), enforcing two
   preflight guards:
   - **CIF round-trip** (HTTP 422 if the projected cif exceeds
     `proveedo.cif varchar(20)`).
   - **paymentDays cap** (HTTP 422 if the domain carries more than
     2 days; `proveedo.diapag1` + `diapag2` is the Wingest schema).
3. Returns `Result<Provider, SyncError>` — never throws for
   expected errors (4xx / 422); framework errors propagate as
   exceptions (5xx).
4. Resolves two cross-module lookups (`LocatePostalCodeUseCase`,
   `LocatePaymentMethodUseCase`) before mapping; their `Error`s
   surface as `Result.Error(SyncError.ValidationError|...)`.

## Problem

`rf5-provider-entity-mapper` (commit `155b1d6`) created the pure
`Entity ↔ Domain` projector: 7 mappers + helpers, 167 tests green.
The gateway is the seam between the domain (mapped) and the
external ERP table (persisted). Without it, RF-5 has no write path
and the controller (next feature) has no port to invoke.

## Design decisions (carry-over — DO NOT renegotiate)

- **Port naming** — `application/ports/ErpProviderGateway.java`
  (ADR-008): `Erp<Capability>Gateway`, vendor-agnostic, lives in
  `application/ports/`. Adapter `WingestProviderGateway` lives in
  `infrastructure/erp/wingest/gateway/` (new folder; `adapter/` is
  customer legacy). `@ConditionalOnProperty(name =
  "erp.provider.adapter", havingValue = "wingest")`.
- **Result model** — port returns
  `Result<Provider, SyncError>` where `SyncError` is a sealed type
  with `ValidationError`, `NotFound`, `TechnicalError` variants
  (parallel to `customer/.../usecase/ErrorSincronizacion.java`).
  `SyncError` lives in `provider/application/ports/` alongside
  the port contract (since the use case that would unify it lives
  in a future slice). User-facing error *strings* stay in
  Spanish per AGENTS.md §3 ("naming" → English; "messages to the
  user" → Spanish); only identifiers/notes/DisplayNames are in
  English.
- **UPSERT pattern** — `WingestProviderJpaRepository extends
  JpaRepository<ProviderEntity, Integer>` keyed on `@Id Integer
  codpro`. `save(entity)` is INSERT-or-UPDATE via JPA `merge`
  (ADR-012). No `@Version`, no `@Lock`. Single-caller invariant
  (ADR-001 §2.2) protects against races.
- **Reload after UPSERT** — after `save(entity)` the gateway
  re-reads via `findById(codpro)` and maps the **reloaded** row to
  the domain. The reloaded `ts`/`comts` reflect Hibernate's
  `@UpdateTimestamp` and column defaults; the reloaded fields
  the mapper does NOT touch (e.g. defaults set by the entity
  constructor) round-trip cleanly. `findById(...).orElseThrow(
  IllegalStateException(...))` — a missing row after UPSERT is
  a bug, never silent (jpa-repository §3).
- **Reload reuses the projection** — the postal and payment-method
  projections are resolved ONCE before the `save(...)`. The reload
  reuses them via the `persistAndProject(...)` helper signature
  (jpa-repository §4).
- **CIF round-trip** (truncation-policy §1) — the mapper's
  `ProviderCifColumnTranslator.CIF_MAX = 20` mirrors the
  `proveedo.cif varchar(20)` DDL. The adapter's
  `WingestProviderCifValidator` reads the constant from there
  (single source of truth). The guard runs BEFORE any lookup or
  save, so a too-long CIF produces `Result.Error(
  SyncError.ValidationError(...))` AND `count == 0`
  rows in `proveedo`.
- **paymentDays cap** — `WingestProviderPaymentDaysValidator`
  enforces `size <= 2` (`proveedo.diapag1` + `diapag2` is the
  Wingest schema). Same `Result.Error(SyncError
  .ValidationError(...))` shape and the same "before lookup"
  position (truncation-policy §3 step 0b).
- **Validation guards as `@Component`s** — both validators are
  concrete classes injected into the gateway (no
  `CifValidatorPort` interface this time). Rationale: the
  provider use case is out of scope for this feature; the
  gateway calls the validators directly.
- **Order of operations** (truncation-policy §3, jpa-repository
  §6):
  1. `validateCif(provider)` → `Result.Error(ValidationError)`
  2. `validatePaymentDays(provider)` → `Result.Error(
     ValidationError)`
  3. `locatePostalCode(address.country, address.postalCode)` →
     `Result.Error(ValidationError on Validation(...)` /
     `Result.Error(NotFound)` on `NotFound()`); `null` billing
     address → skip (address mapper handles null)
  4. `locatePaymentMethod(paymentMethod.paymentMethod.value())`
     → `Result.Error` on `NotFound`; the gateway maps the
     shared `PaymentMethodError` to `SyncError`
  5. `ProviderEntityMapper.toEntity(...)` (pure projection)
  6. `jpaRepository.save(entity)`
  7. `jpaRepository.findById(codpro).orElseThrow(...)` (reload)
  8. `ProviderEntityMapper.toDomain(reloaded, ...)` — returns
     the domain with refreshed `ts`/`comts`/Hibernate defaults
  9. `Result.Ok(provider)`
- **Cross-module lookups via use cases**, not via gateway direct
  (ADR-005 §6). The two use cases (`LocatePostalCodeUseCase`,
  `LocatePaymentMethodUseCase`) live in `shared/.../usecase/`
  and are wired by `SharedConfiguration` (`@Bean`s); the
  provider gateway depends only on the use-case interfaces
  (one hop into `shared/application/usecase/`), never on the
  `Erp*Gateway` ports directly.
- **`Currency` extraction** (SRP discipline from mapper) —
  `ProviderEntityMapper.toEntity(...)` accepts `Currency` as a
  parameter. The gateway extracts it from
  `provider.commercial().currency()` (the only place where it
  physically lives) before invoking the mapper. Same SRP rule
  as `CustomerEntityMapper`.
- **Null billing address tolerance** — `provider.billingAddress()
  == null` skips the postal lookup. The mapper has a fallback
  to `address.postalCode().value()` for legacy rows that
  pre-date the projection, so the read-back carries a
  reconstructed projection (mapper feature doc §
  ProviderAddressMapper).
- **Entity not annotated `@Version`, repo not annotated
  `@Lock`**, no `EntityManager` injection, no native UPSERT
  query, no `existsById` gate (jpa-repository §1, §2).
- **`@Component` + `@ConditionalOnProperty`** — bean wiring is
  Spring's; the future SQLpyme adapter files its own class
  with `havingValue = "sqlpyme"` and the `app/`
  `application.yml` flips the property. Constructor injection,
  no `@Autowired`.
- **`Code` is `shared.domain.valueobjects.identity.Code`** —
  the gateway signature uses the shared VO (no provider-local
  alias) — the customer gateway uses the same VO.

## Field / behaviour inventory

### `ErpProviderGateway` (port)

| Method | Sign | Purpose |
|---|---|---|
| `Optional<Provider> findByCode(Code code)` | Read-only | Returns the provider row by natural PK, or empty. Resolves the `PostalCodeProjection` via the shared use case (the entity carries only `codpos`; the projection re-hydrates the city/province/country). |
| `Result<Provider, SyncError> sync(Provider provider)` | Write | Enforces the two preflight guards, resolves both projections, maps, UPSERTs, reloads, returns the reloaded `Provider` or a structured `Result.Error`. |

### `WingestProviderGateway` (adapter)

| Concern | Mechanism |
|---|---|
| Constructor injection | `LocatePostalCodeUseCase`, `LocatePaymentMethodUseCase`, `WingestProviderJpaRepository` — three `final` fields |
| Logging | Explicit SLF4J `Logger` (no Lombok) — `debug` on entry, `warn` on guard rejections, `error` on persistence failures |
| `@Transactional` | `@Transactional(readOnly = true)` on `findByCode`; `@Transactional` on `sync` — mirrors customer |
| `DataAccessException` catch | `sync` wraps the failure as `SyncError.TechnicalError(ex.getMostSpecificCause().getMessage())` — mirrors customer `TechnicalError.PersistenceFailure` shape |

### `WingestProviderCifValidator`

| Concern | Value |
|---|---|
| Cap source | `ProviderCifColumnTranslator.CIF_MAX` (single source of truth) |
| Error format (Spanish — user-facing) | `"El cif del proveedor excede los %d caracteres del ERP Externo (tiene %d). No se puede truncar el identificador fiscal."` (mirrors customer; `{entidad}` swaps `cliente` → `proveedor`) |
| PII | The message NEVER echoes the raw CIF (RGPD / verifactu audit) |
| Null provider | Reject as a programmer error (`Objects.requireNonNull`) — never null-safe |
| Pass-through input | Receives `Provider` so it can ask `provider.identification()` for the same VO the mapper will project — the projected value is what consumes the column, not the raw `VatNumber` |

### `WingestProviderPaymentDaysValidator`

| Concern | Value |
|---|---|
| Max | `MAX_DIAPAG_WINGEST = 2` (`proveedo.diapag1` + `diapag2`) |
| Input | `provider.paymentMethod().paymentDays()` — `PaymentDays` VO; `null` is allowed (provider with no payment days is OK) |
| Size source | `paymentDays.values().size()` (the `PaymentDays` VO wraps `List<PaymentDay>`) |
| Error format (Spanish — user-facing) | `"Wingest sólo soporta hasta %d días de pago (proveedor tiene %d)"` — mirrors customer |

### `WingestProviderJpaRepository`

```java
public interface WingestProviderJpaRepository
        extends JpaRepository<ProviderEntity, Integer> { }
```

Five lines. UPSERT comes from `JpaRepository.save(entity)` — no
`@Query`, no `@Modifying`, no `EntityManager`.

### `SyncError` (sealed type)

```java
public sealed interface SyncError
        permits SyncError.NotFound,
                SyncError.ValidationError,
                SyncError.TechnicalError {

    record NotFound() implements SyncError {}
    record ValidationError(String message) implements SyncError {}
    record TechnicalError(String message) implements SyncError {}
}
```

Mirror of `customer/.../usecase/ErrorSincronizacion.java`.
`ValidationError` carries the same `String message` so the
controller layer's 422 translator (next feature) maps uniformly.
Renamed from `ErrorSincronizacion` in this feature — AGENTS.md
§3 forbids Spanish identifiers; the customer file has the same
issue and should be migrated to `SyncError` in a separate commit
(out of scope here, requires touching the customer module).

## Scope

**In (this feature):**

- `provider/src/main/java/com/digalco/erp/provider/application/ports/ErpProviderGateway.java` — port.
- `provider/src/main/java/com/digalco/erp/provider/application/ports/SyncError.java` — sealed result type.
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/repository/WingestProviderJpaRepository.java` — Spring Data interface.
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderGateway.java` — `@Component` adapter.
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderCifValidator.java` — CIF guard.
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderPaymentDaysValidator.java` — paymentDays guard.
- 3 unit tests (CIF validator, paymentDays validator, gateway)
  + 1 IT (`WingestProviderGatewayIT.java` — `@DataJpaTest` +
  H2, the proven pattern in this repo; `customer`'s IT layer
  does not use Testcontainers despite the AGENTS.md aspirational
  mention).
- `provider/src/test/resources/application-test.yml` — if not
  present already (verify).
- This feature doc (`odd/tasks/rf5-provider-gateway.md`).

**Out (next features):**

- `SyncProviderUseCase` + DTOs + controller + Swagger (RF-5
  controller).
- `WingestProviderJpaRepository` finders beyond the inherited
  `findById` (e.g. derived `findByCif`); none needed today.
- Wiring of `@Bean`s in `provider/infrastructure/config/`
  (only needed if we add a second `@Component` that requires
  consumer-side config). Two use case beans already exist in
  `SharedConfiguration`.
- Git commit / push / PR (user owns git state per AGENTS.md §9).
- RF-5b (validation pre-delete) and RF-5c (deletion).
- Migrating `customer/.../ErrorSincronizacion` to English
  (`SyncError`-equivalent) — separate commit, requires an ADR
  because the customer file is already committed and the rename
  changes a public type.

## Constraints (carry-over)

- **Clean architecture** (`skills/clean-architecture/SKILL.md`):
  port in `application/ports/`, adapter in
  `infrastructure/erp/wingest/gateway/`. No
  `org.springframework.*` / `jakarta.persistence.*` in
  `domain/` or `application/`. No `EntityManager` /
  `@PersistenceContext` in `gateway/`. **The port
  (`ErpProviderGateway.java`) knows NOTHING about JPA — it
  imports `Provider`, `Code`, `Result`, `SyncError` only.**
- **English for code, classes, developer notes, test
  DisplayNames, test identifiers.** Spanish ONLY for
  user-facing message strings (HTTP response bodies, log
  messages shown to operators). AGENTS.md §3.
- **No Lombok, no Javadoc** (AGENTS.md §3 + §10).
- **Constructor injection** — never `@Autowired` on fields.
- **TDD strict** (`skills/tdd-strict/SKILL.md`) — RED → GREEN
  → REFACTOR per behaviour, one assertion focus per `@Test`,
  mocks only on `JpaRepository` and the two use cases (never
  on VOs/aggregate), behaviour-shaped names
  (`cifOver20Chars_returnsValidationErrorAndNoSave`,
  `findByCode_passes_postalProjection_existing_postal_code`,
  `saveExistingProvider_updatesRowAndReturnsReloadedDomain`).
- **`Result<Provider, SyncError>` for expected errors** (CIF,
  paymentDays, lookup NotFound, JPA persistence failure);
  exceptions only for **framework** errors not expressible in
  the type (none expected — every failure path has a Result
  branch).
- **Cross-module lookups via use cases** — never inject the
  `Erp*Gateway` ports from `shared/application/ports/`
  directly. The gateway depends only on the **use case**
  interfaces in `shared/application/usecase/`.
- **No `git commit`** (AGENTS.md §9); user owns commits +
  branches + push + PR.
- **Validators as `@Component`s + gateway uses `new` for
  now.** The validators (`WingestProviderCifValidator`,
  `WingestProviderPaymentDaysValidator`) are `@Component`s
  with `@ConditionalOnProperty(name = "erp.provider.adapter",
  havingValue = "wingest")` so the future `SyncProviderUseCase`
  can inject them through the same plugin seam the customer
  uses. The gateway itself `new`s them internally for now —
  they have no state, no Spring beans, and no behaviour that
  varies. Future refactor (when the use case lands): inject
  the two validators into the gateway and into the use case.

## Task checklist (TDD order)

| ID    | Cycle | Class under test | Notes |
|-------|-------|------------------|-------|
| T0    | doc   | `odd/tasks/rf5-provider-gateway.md` | This feature doc + Engram mirror |
| T1b   | GREEN | `SyncError.java` | (paired with T2a — the type is exercised by every gateway test that constructs a `Result.Error(...)`) |
| T2a   | RED   | `WingestProviderCifValidatorTest` | VAT within cap (20 ES + 19 PT + composition) → empty; VAT over cap → `ValidationError`; length-only assertions to keep the test English (the actual message stays Spanish per project rule); PII non-echo |
| T2b   | GREEN | `WingestProviderCifValidator.java` | (paired with T2a) |
| T3a   | RED   | `WingestProviderPaymentDaysValidatorTest` | null `paymentDays` → empty; `[15, 30]` → empty; `[5, 15, 30]` → `ValidationError`; size-number assertions |
| T3b   | GREEN | `WingestProviderPaymentDaysValidator.java` | (paired with T3a) |
| T4b   | GREEN | `WingestProviderJpaRepository.java` | 5-line interface; no dedicated test (customer pattern — IT covers Spring Data behaviour) |
| T5    | port  | `ErpProviderGateway.java` | port + (imports only domain/shared types) |
| T6a   | RED   | `WingestProviderGatewayTest` | unit, mocks the repository + 2 use cases; covers happy path / CIF rejection / paymentDays rejection / unknown paymentMethod / unknown postalCode / null billingAddress / reload semantics |
| T6b   | GREEN | `WingestProviderGateway.java` | (paired with T6a) |
| T7a   | RED   | `WingestProviderGatewayIT` | full UPSERT + reload + truncation guards against H2 (`@DataJpaTest`) |
| T7b   | GREEN | `WingestProviderGatewayIT` (still RED — only adjusts test setup if needed) | assertions pass on H2 (rejection branches do NOT touch the row) |

H2 does NOT enforce `@Column(length=N)` (jpa-repository §6,
truncation-policy §6). The IT test asserts
`Result.Error(ValidationError)` + `countProviderRows == 0` to
prove the guard ran **before** the save — the adapter's
contract, not the DDL's.

## Verification

```bash
export JAVA_HOME=/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"

./mvnw -pl provider test-compile -q                    # exit 0
./mvnw -pl provider test -q                            # 185 (167 mapper-era + 18 new) verde
./mvnw -pl provider test -Dtest=WingestProviderGatewayIT # 6 IT verde (H2 + @DataJpaTest)
grep -rn '@EntityManager\|@PersistenceContext\|@Autowired\|@SpringBootTest' \
  provider/src/main/java/com/digalco/erp/provider/application/ports/ErpProviderGateway.java \
  provider/src/main/java/com/digalco/erp/provider/application/ports/SyncError.java \
  provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/repository/ \
  provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/ \
                                                       # @SpringBootTest SÍ permitido en el IT
grep -rn 'Lombok\|@Data\|@Builder' \
  provider/src/main/java/.../ports/ \
  provider/src/main/java/.../repository/ \
  provider/src/main/java/.../gateway/                  # empty
grep -rn '@Version\|@Lock' provider/src/main/java/.../  # empty (ADR-012)
grep -rn 'mock(' provider/src/test/java/.../gateway/WingestProviderGatewayTest.java  # mocks ONLY on JpaRepository + 2 use cases — no Provider nor VOs
```

> NOTE — **project-wide failsafe wiring**: the parent POM's
> `<pluginManagement>` declares `maven-failsafe-plugin` **without**
> a `<phase>` binding, and no child module's `<build>` block
> activates it. This means `*IT.java` classes are **NOT** picked
> up by `mvn verify` at the project level — they only run when
> invoked explicitly via surefire
> (`-Dtest=WingestProviderGatewayIT`). This is a pre-existing
> issue that also affects `customer/.../WingestCustomerGatewayIT`.
> Fixing it requires binding failsafe to the
> `integration-test` / `verify` phases in the parent POM, which
> is **out of scope for this feature** (parent POM changes
> per AGENTS.md §10 require an ADR). Run the IT explicitly with
> the command above until the project fixes the binding.

## Acceptance criteria

- 6 main files created: 1 port + 1 sealed error type + 1 JPA
  repository + 1 gateway + 2 validators.
- ≥ 3 unit test files (validators, gateway) + 1 IT
  (`WingestProviderGatewayIT.java`).
- `./mvnw -pl provider test -q` → 185 tests verde (167
  mapper-era + 18 new from the validators and the gateway).
- `./mvnw -pl provider test -Dtest=WingestProviderGatewayIT` →
  6 IT tests verde (H2 `@DataJpaTest`, same pattern as customer).
  See "Verification" NOTE about the project-wide failsafe
  wiring — `./mvnw verify` does NOT auto-run the IT until the
  parent POM fix lands; this is pre-existing.
- Truncation guards verified with
  `Result.Error(ValidationError)` + `countProviderRows == 0`
  (NOT relying on H2 `DataIntegrityViolationException`).
- Reload-after-UPSERT verified: the `Provider` returned reflects
  the reloaded `ts`/`comts` (or the DB-side defaults that the
  mapper does not write) — JPA `findById` returns a non-empty
  `Optional`.
- Naming: `ErpProviderGateway` (port, ADR-008) and
  `WingestProviderGateway` (adapter, ADR-008). Port in
  `application/ports/ErpProviderGateway.java`; adapter in
  `infrastructure/erp/wingest/gateway/`.
- English throughout: code, classes, identifiers, test
  DisplayNames, feature docs. Spanish only in user-facing
  error strings (the HTTP response messages produced by the
  validators and the gateway).
- No Lombok, no `@Autowired`, no `@Version`, no `@Lock`.
- Constructor injection in every Spring bean (the gateway
  itself + the two validators).

## Suggested work-unit commit messages (user executes)

```
feat(provider): SyncError sealed type                                            (T1b)
test(provider): red — WingestProviderCifValidator                                 (T2a)
feat(provider): WingestProviderCifValidator                                       (T2b)
test(provider): red — WingestProviderPaymentDaysValidator                         (T3a)
feat(provider): WingestProviderPaymentDaysValidator                               (T3b)
feat(provider): WingestProviderJpaRepository                                      (T4b)
feat(provider): ErpProviderGateway port (Erp*Gateway naming, ADR-008)            (T5)
test(provider): red — WingestProviderGateway (UPSERT + reload + truncation guards) (T6a)
feat(provider): WingestProviderGateway                                          (T6b)
test(provider): IT — WingestProviderGateway (H2, @DataJpaTest slice)             (T7a)
feat(provider): IT ajustes (WingestProviderGatewayIT green)                       (T7b)
```

Conventional Commits, scope `provider:`, no `Co-Authored-By`,
no AI attribution.

## TDD mode

**Active.** Strict TDD per `skills/tdd-strict/SKILL.md`. Every cycle
was RED → GREEN. REDs were either assertion failures (the
validators and the gateway) or compile errors (the SUT shells at
T2a / T3a / T6a). Cycle order followed the task checklist above.

## Progress

- [x] **T0** — Feature document + Engram mirror
- [x] **T1b** — `SyncError` (sealed type, port-side)
- [x] **T2a/T2b** — `WingestProviderCifValidator` (5 unit tests)
- [x] **T3a/T3b** — `WingestProviderPaymentDaysValidator` (3 unit tests)
- [x] **T4b** — `WingestProviderJpaRepository` (Spring Data interface)
- [x] **T5** — `ErpProviderGateway` port (`Erp*Gateway` naming)
- [x] **T6a/T6b** — `WingestProviderGateway` (10 unit tests across
       findByCode / sync / truncation / framework-errors nested groups)
- [x] **T7a/T7b** — `WingestProviderGatewayIT` (6 IT tests on
       H2 + `@DataJpaTest` slice)
- [x] **T8** — Verification sweep: `./mvnw -pl provider test` →
       185 tests verde; IT verde via
       `-Dtest=WingestProviderGatewayIT` (6 tests); all grep
       checks clean.
- [x] **T9** — Language sweep: `SyncError` rename +
       DisplayName + assertion substring + test method name
       translation to English (test source code is developer-
       facing; user-facing error strings stay in Spanish per
       AGENTS.md §3).
- [ ] **Out of scope** (next features): `SyncProviderUseCase`,
       `SyncProviderRequest` / `ProviderDto`, `ProviderController`,
       Swagger annotations, SQLpyme adapter, parent-POM failsafe
       wiring fix, customer-side `ErrorSincronizacion` → English
       migration (separate ADR).

## Files created

| Type | Path |
|---|---|
| Production | `provider/src/main/java/com/digalco/erp/provider/application/ports/ErpProviderGateway.java` |
| Production | `provider/src/main/java/com/digalco/erp/provider/application/ports/SyncError.java` |
| Production | `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/repository/WingestProviderJpaRepository.java` |
| Production | `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderGateway.java` |
| Production | `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderCifValidator.java` |
| Production | `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderPaymentDaysValidator.java` |
| Test | `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderCifValidatorTest.java` |
| Test | `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderPaymentDaysValidatorTest.java` |
| Test | `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderGatewayTest.java` |
| Test | `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderGatewayIT.java` |
| Config | `provider/src/test/resources/application-test.yml` (H2 + 3 adapter properties) |
| Doc | `odd/tasks/rf5-provider-gateway.md` (this feature doc) |

## Project anchors (no duplicar, solo enlazar)

- `skills/clean-architecture/SKILL.md` §3, §4 (ports/adapters,
  dependency direction).
- `skills/jpa-repository-conventions/SKILL.md` §1, §2, §3, §4,
  §6 (natural-PK UPSERT, no version/lock, reload pattern,
  reload reuses projection, single-caller invariant).
- `skills/truncation-policy/SKILL.md` §1, §2, §3, §6 (round-
  trip vs derived, cap constant in mapper, order of operations,
  H2 does NOT enforce `@Column(length=N)`).
- `skills/erp-gateway-naming/SKILL.md` §1, §2, §3, §4
  (`Erp*Gateway` / `<Vendor>*Gateway`).
- `skills/tdd-strict/SKILL.md` (every diagnostic).
- `odd/tasks/rf5-provider-entity-mapper.md` §Design decisions
  (carry-over) + §Field inventory (the SRP discipline for
  `Currency` and the `ProviderCifColumnTranslator.CIF_MAX = 20`
  constant location).
- `docs/architecture/adr/ADR-001-patrón-comunicacion-persistencia-bridge-erp.md`
  §2.2 — single-caller invariant (justifies no version / no
  lock).
- `docs/architecture/adr/ADR-008-erp-gateway-naming-convention.md` —
  port + adapter naming (`Erp<Capability>Gateway` /
  `<Vendor><Capability>Gateway`).
- `docs/architecture/adr/ADR-009-politica-truncado-campos-sync-erp.md`
  §3 — order of operations (round-trip check → ERP-specific caps
  → lookups → map → persist).
- `docs/architecture/adr/ADR-012-jpa-upsert-natural-pk.md` —
  save = UPSERT, reload mandatory, no version/lock.
- `customer/src/main/java/.../wingest/adapter/WingestCustomerGateway.java`
  + `WingestCifValidator.java` + `WingestPaymentDaysValidator.java`
  — proven shape.
- `customer/src/test/java/.../wingest/adapter/WingestCifValidatorTest.java`
  + `WingestPaymentDaysValidatorTest.java` — proven test shape.

## Possible follow-ups (out of scope here)

- `ProviderEntityMother` creation (lazy: only required if T4a
  needs to seed an entity; otherwise skipped).
- `SyncProviderUseCase` (orchestrates findByCode → sync /
  `ErrorSincronizacion` translation / DTO mapping).
- `SyncProviderRequest` / `ProviderDto` records + Swagger.
- `ProviderController` + OpenAPI annotations.
- SQLpyme adapter (`<Vendor>ProviderGateway` symmetric).
- Migrate `customer/.../ErrorSincronizacion` to
  English (`SyncError` equivalent) — requires an ADR; out of
  scope for this commit because the customer file is already
  committed and the rename changes a public type.
