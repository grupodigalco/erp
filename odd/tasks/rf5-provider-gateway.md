---
id: rf5-provider-gateway
module: provider
title: "Puerto y adaptador ErpProviderGateway con UPSERT y preflight 422"
status: closed
updated: 2026-10-22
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
3. Returns a typed error instead of throwing: the port yields
   `Result<Provider, TechnicalError>` and never throws for
   expected errors (4xx / 422); framework errors propagate as
   exceptions (5xx).
4. The two cross-module lookups (`LocatePostalCodeUseCase`,
   `LocatePaymentMethodUseCase`) are resolved by the use case, not
   by the gateway; their errors surface as
   `ErrorSincronizacion.ValidationError` / `.NotFound` via
   `SyncErrorMapper`.

> The design this feature was written against was renegotiated by
> [ADR-014](../../docs/architecture/adr/ADR-014-provider-sync-use-case-orchestration.md)
> before the RF-5 use case landed. **"Contrato final (ADR-014)"**
> below is the live contract; the original design is preserved
> afterwards as history.

## Contrato final (ADR-014) — vigente

| Layer | Type | Location | Role |
|---|---|---|---|
| Port | `ErpProviderGateway` | `provider/application/ports/` | `Optional<Provider> findByCode(Code code)` and `Result<Provider, TechnicalError> save(Provider provider, String forpagCode, PostalCodeProjection postalProjection)` |
| Port error | `TechnicalError` (sealed, single permit `PersistenceFailure`) | `provider/application/ports/` | The only failure the adapter can produce; it decouples the gateway from the use-case vocabulary |
| Port error | `ValidationError` (sealed, single permit `Generic`) | `provider/application/ports/` | Returned by `CifValidatorPort` and `PaymentDaysValidatorPort` |
| Use case | `ErrorSincronizacion` (sealed: `NotFound`, `ValidationError`, `TechnicalError`) | `provider/application/usecase/` | The error vocabulary of the sync flow |
| Translation | `SyncErrorMapper` | `provider/application/mapper/` | Maps the shared `PaymentMethodError` / `PostalCodeError` to `ErrorSincronizacion` |

Three consequences of ADR-014 that changed this feature's design:

1. **The port has no `sync(Provider)` method.** The gateway became a thin
   persistence adapter: it receives both projections already resolved and
   returns `Result<Provider, TechnicalError>`. Orchestration — guards,
   lookups, error mapping — moved to `SyncProviderUseCaseImpl`.
2. **The guards are ports, not inline collaborators.**
   `CifValidatorPort` and `PaymentDaysValidatorPort` return
   `Optional<ValidationError>`; their implementations live in
   `infrastructure/erp/wingest/adapter/`, and the use case injects them.
   The gateway no longer knows about validation at all.
3. **The `SyncError` sealed type was removed.** It was the port-side error
   type of the original design. ADR-014 replaced it with `TechnicalError` in
   the port and `ErrorSincronizacion` in the use case, leaving the type
   orphaned; it was deleted in `d19ce05` (2026-10-22).
   `provider/application/ports/` is now structurally identical to
   `customer/application/ports/`.

The adapter is selected by the global `erp.adapter` property (ADR-018), not by
the per-module `erp.provider.adapter` selector the original design assumed.

## Problem

`rf5-provider-entity-mapper` (commit `155b1d6`) created the pure
`Entity ↔ Domain` projector: 7 mappers + helpers, 167 tests green.
The gateway is the seam between the domain (mapped) and the
external ERP table (persisted). Without it, RF-5 has no write path
and the controller (next feature) has no port to invoke.

## Diseño original (superseded por ADR-014)

> Esta sección es el diseño tal y como se escribió **antes** de que
> ADR-014 lo renegociara. Se conserva como historia; el contrato
> **vigente** es el de "Contrato final (ADR-014)" más arriba. Donde
> los dos discrepen, gana ADR-014.

- **Port naming** — `application/ports/ErpProviderGateway.java`
  (ADR-008): `Erp<Capability>Gateway`, vendor-agnostic, lives in
  `application/ports/`. Adapter `WingestProviderGateway` lives in
  `infrastructure/erp/wingest/gateway/` (new folder; `adapter/` is
  customer legacy). `@ConditionalOnProperty(name =
  "erp.adapter", havingValue = "wingest")` — **el selector global de
  ADR-018, no el selector por módulo que se suponía aquí.**
- **Result model (superseded)** — el port se diseñó para devolver
  `Result<Provider, SyncError>`, un sealed type con variantes
  `ValidationError`, `NotFound` y `TechnicalError`. ADR-014 lo
  sustituyó: el port devuelve `Result<Provider, TechnicalError>` y el
  vocabulario del caso de uso es `ErrorSincronizacion`, con
  `SyncErrorMapper` haciendo la traducción. User-facing error
  *strings* stay in Spanish per AGENTS.md §3 ("naming" → English;
  "messages to the user" → Spanish); only identifiers/notes/DisplayNames
  are in English.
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
  save, so a too-long CIF produces
  `Optional<ValidationError.Generic>(...)` AND `count == 0`
  rows in `proveedo`. *(ADR-014: the guard now runs in the use
  case, not in the gateway, and returns the port-side
  `ValidationError`.)*
- **paymentDays cap** — `WingestProviderPaymentDaysValidator`
  enforces `size <= 2` (`proveedo.diapag1` + `diapag2` is the
  Wingest schema). Same `Optional<ValidationError.Generic>(...)`
  shape and the same "before lookup" position (truncation-policy §3
  step 0b).
- **Validation guards as `@Component`s (superseded)** — the original
  design injected the validators into the gateway, with no
  `CifValidatorPort` interface ("not this time"), on the grounds
  that the provider use case was out of scope. ADR-014 introduced
  `CifValidatorPort` and `PaymentDaysValidatorPort` and moved the
  guards into the use case. The implementations now live in
  `infrastructure/erp/wingest/adapter/`, not in `gateway/`.
- **Order of operations** (truncation-policy §3, jpa-repository §6) —
  steps 1-4 run in the **use case** since ADR-014; steps 5-9 are the
  gateway's:
  1. `validateCif(provider)` → `Optional<ValidationError.Generic>`
  2. `validatePaymentDays(provider)` → `Optional<ValidationError.Generic>`
  3. `locatePostalCode(address.country, address.postalCode)` →
     `ErrorSincronizacion.ValidationError` on `Validation(...)` /
     `ErrorSincronizacion.NotFound` on `NotFound()`; `null` billing
     address → skip (address mapper handles null)
  4. `locatePaymentMethod(paymentMethod.paymentMethod.value())`
     → `ErrorSincronizacion.NotFound` on `NotFound`; the use case
     maps the shared `PaymentMethodError` through `SyncErrorMapper`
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
| `Optional<Provider> findByCode(Code code)` | Read-only | Returns the provider row by natural PK, or empty. Re-hydrates the `PostalCodeProjection` through the shared `PostalCodeProjectionResolver` (the entity carries only `codpos`; the projection restores city/province/country). |
| `Result<Provider, TechnicalError> save(Provider provider, String forpagCode, PostalCodeProjection postalProjection)` | Write | Maps, UPSERTs, reloads, and returns the reloaded `Provider` or a `Result.Error(TechnicalError.PersistenceFailure)`. Both projections arrive already resolved and the guards live in the use case — the adapter owns no business rules. |

There is no `sync(Provider)` method: ADR-014 split the original contract
into a read method plus a narrow write method, and moved the orchestration to
`SyncProviderUseCaseImpl`.

### `WingestProviderGateway` (adapter)

| Concern | Mechanism |
|---|---|
| Constructor injection | `PostalCodeProjectionResolver`, `WingestProviderJpaRepository` — two `final` fields. It no longer injects the two lookup use cases (ADR-014) |
| Bean selection | `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")` — the global selector of ADR-018 |
| Logging | Explicit SLF4J `Logger` (no Lombok) — `debug` on entry, `warn` on guard rejections, `error` on persistence failures |
| `@Transactional` | `@Transactional(readOnly = true)` on `findByCode`; `@Transactional` on `save` — mirrors customer |
| `DataAccessException` catch | `save` wraps the failure as `Result.Error(new TechnicalError.PersistenceFailure(...))` — the port-side error; the use case translates it to `ErrorSincronizacion.TechnicalError` |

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

### Tipos de error (vigente)

The port and the use case speak **different** error vocabularies, on purpose
(ADR-014 §4.3): the adapter must not know the use case's vocabulary.

```java
// provider/application/ports/TechnicalError.java — what the adapter can fail with
public sealed interface TechnicalError
        permits TechnicalError.PersistenceFailure {
    record PersistenceFailure(String message) implements TechnicalError {}
}

// provider/application/ports/ValidationError.java — what a guard can reject with
public sealed interface ValidationError
        permits ValidationError.Generic {
    record Generic(String message) implements ValidationError {}
}

// provider/application/usecase/ErrorSincronizacion.java — the sync flow's vocabulary
public sealed interface ErrorSincronizacion
        permits ErrorSincronizacion.NotFound,
                ErrorSincronizacion.ValidationError,
                ErrorSincronizacion.TechnicalError {
    record NotFound() implements ErrorSincronizacion {}
    record ValidationError(String message) implements ErrorSincronizacion {}
    record TechnicalError(String message) implements ErrorSincronizacion {}
}
```

`SyncErrorMapper` (`provider/application/mapper/`) is the only bridge between
the shared lookup errors (`PaymentMethodError`, `PostalCodeError` in `shared/`)
and `ErrorSincronizacion`.

> **Historical:** the original design introduced a `SyncError` sealed type in
> `provider/application/ports/` as the port's error type, mirroring
> `customer/.../usecase/ErrorSincronizacion.java` — with the idea of renaming
> the customer type to English later. ADR-014 replaced that design, the type
> was left with zero references, and it was deleted in `d19ce05` (2026-10-22).
> The customer-side rename was never performed: `ErrorSincronizacion` remains
> the shipped name in both modules.

## Scope

**In (this feature):**

- `provider/src/main/java/com/digalco/erp/provider/application/ports/ErpProviderGateway.java` — port.
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/repository/WingestProviderJpaRepository.java` — Spring Data interface.
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderGateway.java` — `@Component` adapter.
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/adapter/WingestProviderCifValidator.java` — CIF guard. *(ADR-014 moved it from `gateway/` to `adapter/`.)*
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/adapter/WingestProviderPaymentDaysValidator.java` — paymentDays guard. *(Same move.)*
- 3 unit tests (CIF validator, paymentDays validator, gateway)
  + 1 IT (`WingestProviderGatewayIT.java` — it runs against a real SQL Server
  container through `AbstractMssqlIT` with
  `@AutoConfigureTestDatabase(replace = NONE)`, per ADR-019/ADR-020. The
  original H2 `@DataJpaTest` plan was superseded.)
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
  changes a public type. **Never happened**: ADR-014 kept
  `ErrorSincronizacion` as the shipped name in both modules, and
  the planned English rename was dropped along with `SyncError`.

## Constraints (carry-over)

- **Clean architecture** (`skills/clean-architecture/SKILL.md`):
  port in `application/ports/`, adapter in
  `infrastructure/erp/wingest/gateway/`. No
  `org.springframework.*` / `jakarta.persistence.*` in
  `domain/` or `application/`. No `EntityManager` /
  `@PersistenceContext` in `gateway/`. **The port
  (`ErpProviderGateway.java`) knows NOTHING about JPA — it
  imports `Provider`, `Code`, `Result`, `TechnicalError` only.**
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
- **`Result<Provider, TechnicalError>` for expected errors** at the
  port, and `ErrorSincronizacion` inside the use case (CIF,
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
- **Validators as `@Component`s behind ports (ADR-014).** The
  validators (`WingestProviderCifValidator`,
  `WingestProviderPaymentDaysValidator`) are `@Component`s
  implementing `CifValidatorPort` and `PaymentDaysValidatorPort`,
  selected by the global `erp.adapter` property. They are injected
  into `SyncProviderUseCaseImpl`, **not** into the gateway. The
  original plan — validators with no port interface, `new`ed
  inside the gateway — was renegotiated by ADR-014 and is
  historical.

## Task checklist (TDD order)

| ID    | Cycle | Class under test | Notes |
|-------|-------|------------------|-------|
| T0    | doc   | `odd/tasks/rf5-provider-gateway.md` | This feature doc + Engram mirror |
| T1b   | GREEN | `TechnicalError.java` + `ValidationError.java` | ADR-014 replaced the original port-side `SyncError` type with these two; both are exercised by the gateway and validator tests |
| T2a   | RED   | `WingestProviderCifValidatorTest` | VAT within cap (20 ES + 19 PT + composition) → empty; VAT over cap → `ValidationError`; length-only assertions to keep the test English (the actual message stays Spanish per project rule); PII non-echo |
| T2b   | GREEN | `WingestProviderCifValidator.java` | (paired with T2a) |
| T3a   | RED   | `WingestProviderPaymentDaysValidatorTest` | null `paymentDays` → empty; `[15, 30]` → empty; `[5, 15, 30]` → `ValidationError`; size-number assertions |
| T3b   | GREEN | `WingestProviderPaymentDaysValidator.java` | (paired with T3a) |
| T4b   | GREEN | `WingestProviderJpaRepository.java` | 5-line interface; no dedicated test (customer pattern — IT covers Spring Data behaviour) |
| T5    | port  | `ErpProviderGateway.java` | port + (imports only domain/shared types) |
| T6a   | RED   | `WingestProviderGatewayTest` | unit, mocks the repository + 2 use cases; covers happy path / CIF rejection / paymentDays rejection / unknown paymentMethod / unknown postalCode / null billingAddress / reload semantics |
| T6b   | GREEN | `WingestProviderGateway.java` | (paired with T6a) |
| T7a   | RED   | `WingestProviderGatewayIT` | full UPSERT + reload against a real SQL Server container (`AbstractMssqlIT` + `@AutoConfigureTestDatabase(replace = NONE)`, ADR-019/ADR-020) |
| T7b   | GREEN | `WingestProviderGatewayIT` | assertions pass against SQL Server (rejection branches do NOT touch the row) |

H2 does NOT enforce `@Column(length=N)` (jpa-repository §6,
truncation-policy §6), which is why the original plan asserted
`Result.Error(ValidationError)` + `countProviderRows == 0` to
prove the guard ran **before** the save. Against real SQL Server
the DDL itself enforces the cap, so the guard assertions moved to
the use-case test (`SyncProviderUseCaseImplTest`), which asserts
that `save` is never called on the gateway when a guard rejects —
the adapter's contract, not the DDL's.

## Verification

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"

./mvnw test-compile            # exit 0
./mvnw test                    # unit + slice suites
./mvnw verify                  # + integration suites (requires Docker)

grep -rn '@EntityManager\|@PersistenceContext\|@Autowired' \
  provider/src/main/java/com/digalco/erp/provider/application/ports/ \
  provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/repository/ \
  provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/ \
                                                       # empty
grep -rn 'Lombok\|@Data\|@Builder' \
  provider/src/main/java/.../ports/ \
  provider/src/main/java/.../repository/ \
  provider/src/main/java/.../gateway/                  # empty
grep -rn '@Version\|@Lock' provider/src/main/java/.../  # empty (ADR-012)
grep -rn 'mock(' provider/src/test/java/.../gateway/WingestProviderGatewayTest.java  # mocks ONLY on JpaRepository + LocatePostalCodeUseCase — no Provider nor VOs
```

> NOTE — the commands run from the **reactor root**, not with `-pl
> provider`: sibling modules are then compiled in the same reactor and no
> stale JAR in `~/.m2` can mask a result (AGENTS.md §6.3).
>
> NOTE — the historical **failsafe wiring** issue is **fixed**: the parent
> POM now binds `maven-failsafe-plugin` to the `integration-test` / `verify`
> phases (commit `b88ea19`), so `*IT.java` classes run with `./mvnw verify`.
> The old `-Dtest=WingestProviderGatewayIT` workaround is no longer needed.
>
> NOTE — `JAVA_HOME` must point at the `opt` symlink, never the
> `Cellar/<version>` path: `brew upgrade` moves the Cellar version and
> breaks the pinned path (AGENTS.md §6.1).

## Acceptance criteria

- 5 main files created: 1 port + 1 JPA repository + 1 gateway + 2
  validators — plus the two port error types
  (`TechnicalError`, `ValidationError`) and the two validator ports
  (`CifValidatorPort`, `PaymentDaysValidatorPort`) that ADR-014 added.
- ≥ 3 unit test files (validators, gateway) + 1 IT
  (`WingestProviderGatewayIT.java`).
- `./mvnw test` → the provider module's unit and slice suites green
  (505 tests at the time of this update).
- `./mvnw verify` → the provider module's integration suites green against
  a real SQL Server container (29 IT tests at the time of this update).
- Truncation guards verified at the **use-case** level: the guard rejects
  BEFORE the save, so `save` is never invoked on the gateway (asserted with
  `verify(gateway, never()).save(...)`). ADR-014 moved the guards out of the
  adapter, which is why they are asserted there and not in the IT.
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

> Historical plan, kept for the record. The `SyncError` commit below was
> superseded by ADR-014; the port-side error types that actually shipped are
> `TechnicalError` and `ValidationError`.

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
- [x] **T1b** — Port-side error types. Originally `SyncError`; ADR-014
       replaced it with `TechnicalError` + `ValidationError`
- [x] **T2a/T2b** — `WingestProviderCifValidator` (5 unit tests)
- [x] **T3a/T3b** — `WingestProviderPaymentDaysValidator` (3 unit tests)
- [x] **T4b** — `WingestProviderJpaRepository` (Spring Data interface)
- [x] **T5** — `ErpProviderGateway` port (`Erp*Gateway` naming). Signature
       renegotiated by ADR-014: `save(provider, forpagCode, projection)`
- [x] **T6a/T6b** — `WingestProviderGateway` (5 unit tests: `findByCode`
       row missing / row present, save happy path, null billing address,
       persistence failure)
- [x] **T7a/T7b** — `WingestProviderGatewayIT` (4 IT tests against a real
       SQL Server container via `AbstractMssqlIT`; the H2 `@DataJpaTest`
       plan was superseded by ADR-019/ADR-020)
- [x] **T8** — Verification sweep. Latest: `./mvnw test` → 1736 unit and
       slice tests green; `./mvnw verify` → 74 IT tests green (provider
       alone: 505 unit + 29 IT); all grep checks clean
- [x] **T9** — Language sweep. The planned `SyncError` rename **never
       shipped**: ADR-014 kept `ErrorSincronizacion` as the name in both
       modules. DisplayName + assertion substring + test method names are
       English; user-facing error strings stay in Spanish per AGENTS.md §3
- [x] **T10** — ADR-014 renegotiation. The orphaned `SyncError` sealed type
       was deleted in `d19ce05` (2026-10-22) after verification showed zero
       references; this document was reconciled with the live contract and
       the index regenerated

**Delivered by later features** (were "out of scope" here): `SyncProviderUseCase`
+ `SyncProviderUseCaseImpl`, `ProviderController` + Swagger, `SyncErrorMapper`,
`CifValidatorPort` / `PaymentDaysValidatorPort`, the global `erp.adapter`
selector (ADR-018), the parent-POM failsafe binding fix (`b88ea19`), and the
`AbstractMssqlIT` base for the integration suites.

**Still open**: SQLpyme adapter (`<Vendor>ProviderGateway` symmetric),
customer-side `ErrorSincronizacion` → English rename (requires an ADR), and
RF-5b / RF-5c.

## Files created

| Type | Path |
|---|---|
| Production | `provider/src/main/java/com/digalco/erp/provider/application/ports/ErpProviderGateway.java` |
| Production | `provider/src/main/java/com/digalco/erp/provider/application/ports/TechnicalError.java` — ADR-014; replaced the original `SyncError` |
| Production | `provider/src/main/java/com/digalco/erp/provider/application/ports/ValidationError.java` — ADR-014 |
| Production | `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/repository/WingestProviderJpaRepository.java` |
| Production | `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderGateway.java` |
| Production | `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/adapter/WingestProviderCifValidator.java` — ADR-014 moved it from `gateway/` to `adapter/` |
| Production | `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/adapter/WingestProviderPaymentDaysValidator.java` — same move |
| Test | `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/adapter/WingestProviderCifValidatorTest.java` |
| Test | `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/adapter/WingestProviderPaymentDaysValidatorTest.java` |
| Test | `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderGatewayTest.java` |
| Test | `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderGatewayIT.java` |
| Config | `provider/src/test/resources/application-test.yml` |
| Doc | `odd/tasks/rf5-provider-gateway.md` (this feature doc) |
| Removed | `provider/src/main/java/com/digalco/erp/provider/application/ports/SyncError.java` — orphaned by ADR-014, deleted in `d19ce05` |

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
- `docs/architecture/adr/ADR-014-provider-sync-use-case-orchestration.md` —
  **the ADR that renegotiated this feature's design**: thin gateway with
  `Result<Provider, TechnicalError>`, guards behind
  `CifValidatorPort` / `PaymentDaysValidatorPort`, `ErrorSincronizacion`
  as the use-case error vocabulary, and the deferred unification of the
  sealed error hierarchies (§4.5).
- `docs/architecture/adr/ADR-018-selector-unico-de-adaptador-erp.md` —
  the global `erp.adapter` selector the adapter is bound to.
- `docs/architecture/adr/ADR-019-testcontainers-mssql-singleton.md` and
  `ADR-020-contenedor-mssql-unico-bd-por-modulo.md` — the real SQL Server
  container the IT runs against.
- `customer/src/main/java/.../wingest/adapter/WingestCustomerGateway.java`
  + `WingestCifValidator.java` + `WingestPaymentDaysValidator.java`
  — proven shape.
- `customer/src/test/java/.../wingest/adapter/WingestCifValidatorTest.java`
  + `WingestPaymentDaysValidatorTest.java` — proven test shape.

## Possible follow-ups (out of scope here)

- `ProviderEntityMother` creation (lazy: only required if T4a
  needs to seed an entity; otherwise skipped).
- ~~`SyncProviderUseCase`~~ — delivered by
  `odd/tasks/provider-sync-use-case-orchestration.md`.
- ~~`SyncProviderRequest` / `ProviderDto` records + Swagger~~ — delivered
  with the RF-5 controller.
- ~~`ProviderController` + OpenAPI annotations~~ — delivered by
  `odd/tasks/provider-controller-422-h3.md`.
- SQLpyme adapter (`<Vendor>ProviderGateway` symmetric) — **still open**.
- Migrate `customer/.../ErrorSincronizacion` to English — requires an ADR;
  **still open**. The `SyncError` rename it was meant to enable was dropped
  with the type itself, so the two modules keep the Spanish name on
  purpose until an ADR says otherwise.
