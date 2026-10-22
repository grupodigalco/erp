---
id: customer-mapper-refactor
module: customer
title: "Reparar las capas de CustomerMapper y su frontera DTO-dominio (SOLID/DRY)"
status: closed
updated: 2026-10-05
rf: RF-4
---

# Feature: customer-mapper-refactor

## Objective

Repair the SOLID/DRY layer-smell in `CustomerMapper` and the DTO↔domain
boundary it straddles, surfaced during code review of
`customer/application/usecase/CustomerMapper.java`:

1. **Wrong layer** — the mapper lives in `application/usecase/`, which
   the repo convention reserves for use-case entry points. The
   established convention is `*/mapper/` (subpackage):
   - `shared/infrastructure/http/ResultMapper.java`
   - `shared/infrastructure/external/wingest/paymentmethods/mapper/PaymentMethodsEntityMapper.java`
   - `customer/infrastructure/external/wingest/mapper/{identification,commercial,contact,address,payment,others}/...`
2. **DRY violation** — every shared/domain VO creation is fully
   qualified inline (8+ sites) instead of imported. Two country-from-DTO
   compositions are duplicated.
3. **Solid asymmetry** — every sub-DTO already owns its `from(domain)`
   factory (`CustomerIdentificationDto.from`, `CustomerCommercialDto.from`,
   etc.). The inverse direction concentrates everything in
   `CustomerMapper.toDomain` (~70 lines, 7 mappings, 2 hidden business
   rules).
4. **Layer leak (DIP)** — `CustomerCommercialDto` imports
   `com.digalco.erp.customer.domain.valueobjects.Currency` and exposes
   it on the wire. The mapper bypasses `Currency.fromCode(...)`
   validation by assigning the enum directly. This reverses a
   deliberate choice in `odd/tasks/customer-currency.md` §"Scope > In"
   ("DTO carries the enum, mapper unwraps"); the reversal rationale
   is documented below.
5. **ADR-007 violation (transversal)** — the mapper bypasses
   `Currency.fromCode(...)` and the `tradeName` / `currency` defaults
   are disguised as mapping logic when they are Datom-protocol
   concerns, not business rules.

End state: `CustomerDtoMapper` in
`customer/application/mapper/`, each sub-DTO owns its `toDomain()`
factory (mirroring `from(domain)`), the wire protocol is
`currencyCode: String` and validated through `Currency.fromCode(...)`,
no fully-qualified inline VO references, no duplicated country
composition.

## Problem

`CustomerMapper.toDomain` is a 70-line god-method that knows the
shape of every sub-DTO and every sub-VO factory. Adding a new field
to `CustomerIdentification` requires editing the mapper; adding a new
DTO field requires editing it again. Meanwhile, the read direction
(`toDto`) is properly closed because each sub-DTO owns its
`from(domain)`.

Worse, the mapper assigns `cDto.currency()` (the domain enum) directly
to the `CustomerCommercial.currency` parameter, bypassing the VO's
`fromCode(...)` factory. The current
`CustomerMapperTest.unknownCurrencyRejected` does **not** actually
exercise this — it calls `Currency.fromCode("JPY")` directly, which
is a test of the VO, not the mapper. Today, a Datom payload with
`{"currency": "JPY"}` would be rejected by Jackson enum
deserialization (a 400 / framework error), not by the domain
(`InvalidCurrencyException`, which the use case maps to 422). After
the refactor, the rejection is a domain-level 422, consistent with
how every other invalid domain input is reported.

The `tradeName == null ? legalName : tradeName` default and the
`currency == null ? EUR : currency` default are buried in the mapper.
They are Datom-protocol defaults ("if Datom omits tradeName, mirror
legalName"; "if Datom omits currency, default to EUR") and belong
alongside the DTOs, not in the mapper. Moving them gives them a
home where Datom-facing semantics naturally live.

## Scope

### In

- **Move** `customer/application/usecase/CustomerMapper.java` →
  `customer/application/mapper/CustomerMapper.java`. Rename to
  `CustomerDtoMapper` for direction clarity (DTO ↔ Domain).
- **Move** `customer/src/test/java/.../application/usecase/CustomerMapperTest.java`
  → `customer/src/test/java/.../application/mapper/CustomerDtoMapperTest.java`,
  reduced to a facade-smoke test.
- **Replace** the inline fully-qualified VO references with imports
  (8+ sites).
- **Extract** a private helper for the duplicated
  `Country.create(dto.country().countryCode(), dto.country().name())`
  composition (used twice — identification.country and
  billingAddress.country).
- **Change** `CustomerCommercialDto.currency: Currency` to
  `currencyCode: String`. The Swagger schema's `allowableValues`
  becomes a string list `{"EUR","GBP","USD"}` (the wire contract
  changes — see "Reversal note").
- **Update** `CustomerCommercialDto.from(domain)` to emit
  `currency.name()` (or null) instead of the enum value.
- **Update** `CustomerMapper.toDto` to pass
  `customer.commercial().currency() == null ? null : customer.commercial().currency().name()`
  into the new `currencyCode` field.
- **Add** `toDomain()` factory on each sub-DTO, mirroring `from(domain)`:
  - `CustomerDto.toDomain()` — composition root.
  - `CustomerIdentificationDto.toDomain()` — owns the tradeName
    default (null → legalName).
  - `CustomerCommercialDto.toDomain()` — owns the currency default
    (null currencyCode → "EUR"); calls `Currency.fromCode(code)`.
  - `CustomerPaymentMethodDto.toDomain()` — composition with
    null-tolerance.
  - `CustomerAddressDto.toDomain()` — composition with null-tolerance.
  - `CustomerContactDto.toDomain()` — composition with null-tolerance.
- **Reduce** `CustomerDtoMapper` to a thin facade:
  - `toDomain(CustomerDto)` → `dto.toDomain()`.
  - `toDto(Customer)` → unchanged in spirit (each sub-DTO already
    owns `from(domain)`); the facade just composes.
- **Update** callers:
  - `customer/application/usecase/SyncCustomerUseCaseImpl.java` —
    new import path for `CustomerDtoMapper`.
  - `customer/infrastructure/external/wingest/adapter/WingestCustomerGateway.java`
    — same import path update.
  - `customer/src/test/.../application/usecase/SyncCustomerUseCaseImplTest.java`
    — `Currency.EUR` → `"EUR"` literal at line 58.
  - `customer/src/test/.../infrastructure/http/controller/CustomerControllerSecurityTest.java`
    — `Currency.EUR` → `"EUR"` literal at line 61.
- **Per-DTO unit tests** in
  `customer/src/test/java/com/digalco/erp/customer/application/dto/`,
  one file per DTO, exercising the new `toDomain()` direction:
  - `CustomerDtoTest` — composition wiring + null optionals
    (billingAddress, contact).
  - `CustomerIdentificationDtoTest` — tradeName null default,
    tradeName verbatim, VatRegime/WithholdingRate/Activity/GroupCode
    conversion edges, required-vs-optional mapping.
  - `CustomerCommercialDtoTest` — currencyCode null → EUR default,
    currencyCode "JPY" → `InvalidCurrencyException`,
    currencyCode "EUR/USD/GBP" round-trip via `toDomain`/`from`,
    each field propagates.
  - `CustomerPaymentMethodDtoTest` — paymentDays ordering preserved,
    intervalDays + numberOfPayments independently optional, range
    validation, null paymentDays.
  - `CustomerAddressDtoTest` — every field propagates, country
    composition, streetType / streetNumber / floor / apartment
    null-tolerance.
  - `CustomerContactDtoTest` — phone prefix + subscriberNumber,
    contactPersonLastName null-tolerance, email propagation.

### Out

- No new ADR. The reversal of the `currency-in-DTO` choice is
  documented here, not in a separate ADR. A future ADR (or update
  to ADR-002 §5) could formalize "DTOs must not import domain
  types" as a project-wide rule; out of scope for this feature.
- No migration of `Currency` from `customer/domain/valueobjects/`
  to `shared/domain/valueobjects/`. That is a separate ADR-level
  concern (cross-module VO placement per ADR-005 §6). Deferred.
- No change to `Customer.create(...)` or any domain VO.
- No new behavior. Every test that pinned existing behavior before
  this refactor must pin the same behavior after. The
  `unknownCurrencyRejected` test now exercises the mapper (not
  `Currency.fromCode` directly).
- No changes outside `customer/`.

### Reversal note — why the wire contract changes from `currency: Currency` to `currencyCode: String`

`odd/tasks/customer-currency.md` §"Scope > In" decided:
> **`CustomerCommercialDto.currency` (DTO carries the enum, mapper unwraps).**

That decision traded DTO independence for ergonomic Swagger
documentation (the enum self-documents via `@Schema(allowableValues)`).
This feature reverses that trade because:

1. **Layer independence** — the wire contract stops being coupled
   to the domain enum. Adding a fourth ISO code (or removing one)
   is a domain change; the wire format stays `String` either way.
2. **Validation through the VO** — the mapper currently bypasses
   `Currency.fromCode(...)` by assigning the enum directly. After
   the refactor, the mapper calls `Currency.fromCode(dto.currencyCode())`,
   so an unknown code surfaces as `InvalidCurrencyException`
   (DomainException → 422), consistent with every other invalid
   domain input. Today, an unknown code surfaces as a Jackson
   deserialization error (a framework-level 400), inconsistent.
3. **Drop-in Swagger annotation** — the new `currencyCode: String`
   carries `@Schema(type = "string", allowableValues = {"EUR","GBP","USD"}, example = "EUR")`
   which documents the closed set without exposing the enum class.

The breaking contract change is acceptable: the bridge is
`v0.1.0-SNAPSHOT`, Datom is the only consumer, and the change is
additive on the JSON value side (`"EUR"` is a valid enum literal
and a valid string).

## Strategy

Three work-units, each independently shippable and each closing with
one work-unit commit on the feature branch.

### T1 — Move + clean imports + extract helper (no behaviour change)

Goal: relocate `CustomerMapper` to the right package, kill the
fully-qualified inline references, and extract the duplicated
country-from-DTO helper. All existing tests stay green unchanged.

- **Move** `customer/application/usecase/CustomerMapper.java` →
  `customer/application/mapper/CustomerDtoMapper.java` (rename for
  direction clarity).
- **Move** `customer/src/test/.../application/usecase/CustomerMapperTest.java`
  → `customer/src/test/.../application/mapper/CustomerDtoMapperTest.java`,
  package + class header updated. No test bodies change.
- **Add** all missing imports (kill the 8+ fully-qualified inline
  references).
- **Extract** private static `Country fromDtoCountry(CountryDto)`;
  use it for both identification.country and billingAddress.country.
- **Update** `SyncCustomerUseCaseImpl` and `WingestCustomerGateway`
  imports (the only two callers).

#### T1 acceptance

- `./mvnw -pl customer -am compile` is green.
- `./mvnw -pl customer test` is green, same `Tests run: N, Failures: 0, Errors: 0`
  count as before T1 (the Testcontainers IT layer is excluded from
  `test`; that's normal).
- No `com.digalco.erp.` fully-qualified references appear in
  `CustomerDtoMapper.java` except in the `package` declaration and
  import statements.

### T2 — Break the DTO → domain dependency (Currency → String)

Goal: reverse the `customer-currency.md` decision and route
currency validation through `Currency.fromCode(...)`.

- **Change** `CustomerCommercialDto.currency: Currency` to
  `currencyCode: String`.
- **Update** Swagger annotation to
  `@Schema(type = "string", allowableValues = {"EUR","GBP","USD"}, example = "EUR", description = "...")`.
- **Update** `CustomerCommercialDto.from(domain)` to emit
  `commercial.currency() == null ? null : commercial.currency().name()`.
- **Update** `CustomerDtoMapper.toDto(Customer)` to pass the same.
- **Update** `CustomerDtoMapper.toDomain(dto)` to call
  `Currency.fromCode(dto.commercial().currencyCode())` with the
  null-default handled here (still in the mapper until T3 — at that
  point it moves to `CustomerCommercialDto.toDomain()`).
- **Update** tests that construct the DTO with `Currency.EUR`:
  - `customer/src/test/.../application/usecase/SyncCustomerUseCaseImplTest.java:58`
    — `Currency.EUR` → `"EUR"`.
  - `customer/src/test/.../infrastructure/http/controller/CustomerControllerSecurityTest.java:61`
    — same.
- **Update** `CustomerDtoMapperTest`:
  - All `Currency.EUR` / `Currency.USD` / `Currency.GBP` literals
    in `commercialDto()` helpers → `"EUR"` / `"USD"` / `"GBP"`.
  - `assertThat(out.commercial().currency()).isEqualTo(Currency.EUR)`
    → `assertThat(out.commercial().currencyCode()).isEqualTo("EUR")`.
  - The `unknownCurrencyRejected` test now constructs a DTO with
    `currencyCode: "JPY"` and asserts that
    `CustomerDtoMapper.toDomain(dto)` raises
    `InvalidCurrencyException`. The existing
    `Currency.fromCode("JPY")` direct assertion moves to
    `customer/src/test/.../domain/valueobjects/CurrencyTest.java`
    (if not already there) or stays in `CustomerDtoMapperTest` as a
    secondary documentation test.

#### T2 acceptance

- `./mvnw -pl customer -am compile` is green.
- `./mvnw -pl customer test` is green, same count as before T1
  modulo the DTO construction literal updates.
- The `unknownCurrencyRejected` test now exercises the mapper, not
  `Currency.fromCode` directly.
- `grep -rn 'import com.digalco.erp.customer.domain.valueobjects.Currency' customer/src/main/java/.../application/dto/`
  returns empty (no domain-into-DTO leak).
- `grep -rn 'currencyCode' customer/src/main/java/.../application/dto/CustomerCommercialDto.java`
  matches the new field.

### T3 — `toDomain()` factories on each sub-DTO (composition-only mapper)

Goal: each sub-DTO owns its DTO→Domain mapping (mirroring
`from(domain)`); the mapper reduces to a thin facade.

- **Add** `toDomain()` on each sub-DTO:
  - `CustomerDto.toDomain()` — top-level composition; handles the
    `registrationDate`/`notes`/`active` scalars and the
    `billingAddress` / `contact` null-tolerance.
  - `CustomerIdentificationDto.toDomain()` — composition; owns the
    `tradeName == null ? legalName : tradeName` default.
  - `CustomerCommercialDto.toDomain()` — composition; owns the
    `currencyCode == null ? "EUR" : currencyCode` default; calls
    `Currency.fromCode(code)`.
  - `CustomerPaymentMethodDto.toDomain()` — composition with
    null-tolerance on `intervalDays` and `numberOfPayments`.
  - `CustomerAddressDto.toDomain()` — composition.
  - `CustomerContactDto.toDomain()` — composition.
- **Reduce** `CustomerDtoMapper.toDomain` to a one-liner that
  delegates to `dto.toDomain()`.
- **Reduce** `CustomerDtoMapper.toDto` to composition (it already
  is — just verify each sub-DTO carries its own `from(domain)`).
- **Add** per-DTO unit tests (one file per DTO, list in
  "Scope > In" above). Each test exercises the `toDomain()`
  direction in isolation; the mapper test reduces to a facade smoke
  test that verifies wiring only.

#### T3 acceptance

- `./mvnw -pl customer -am compile` is green.
- `./mvnw -pl customer test` is green, with new per-DTO tests added
  (count grows; failures = 0).
- `CustomerDtoMapper.toDomain` body is ≤ 5 lines (one delegation).
- `CustomerDtoMapper.toDto` body is ≤ 12 lines (composition only).
- The `tradeName` default lives in `CustomerIdentificationDto.toDomain()`,
  not in the mapper.
- The `currency` default lives in `CustomerCommercialDto.toDomain()`,
  not in the mapper.
- No `CustomerDtoMapper` test references `Currency.fromCode`
  directly — the only validation path is through the DTO.

## Constraints

- **Strict TDD** per `tdd-strict` skill: red → green → refactor, one
  test per behaviour. No "I'll write everything and test later".
- **No Lombok** (AGENTS.md §3).
- **No Javadoc** (AGENTS.md §3) — the existing files already
  comply; the refactor preserves that.
- **Constructor injection only**, no `@Autowired` on fields
  (`clean-architecture` skill §5).
- **DO NOT COMMIT.** Read-only inspection; the user owns every git
  mutation. Conventional-commit messages can be SUGGESTED in the
  reply but never executed (AGENTS.md §9).
- **DO NOT** introduce new behaviour beyond what this doc scopes.
  In particular: no migration of `Currency` to `shared/`, no new
  ADR, no Swagger annotations beyond the `currencyCode` field
  replacement.
- **DO NOT** rename the file beyond what this doc scopes. The
  final name is `CustomerDtoMapper.java`; intermediate work-units
  must use that exact name.
- **DO NOT** use mocks of the SUT or VOs (`tdd-strict` skill §4).
  Real VOs constructed via their `create(...)` factories; real
  DTOs as records.

## TDD mode

Active. Mode: Strict TDD. Source: `AGENTS.md §5` + `tdd-strict`
skill. Runner: `./mvnw test`.

The TDD sequence per work-unit is:

1. **Red** — write the failing test (or, for T1, verify that all
   existing tests still pass after the package move).
2. **Green** — minimal production change to make the test pass.
3. **Refactor** — clean up imports, extract helpers, remove
   duplication. Tests stay green.

For T2, the red step is the new `unknownCurrencyRejected_throughMapper`
test. For T3, the red steps are the new per-DTO tests.

## Progress

- 2026-10-05: doc created; T1 launched to gentle-ai-worker.
- 2026-10-05: T1 landed — `CustomerMapper` moved to
  `application/mapper/CustomerDtoMapper.java`, 11 imports added,
  `fromDtoCountry` helper extracted, callers updated. 555 tests green.
- 2026-10-05: T2 ran inline (sub-agent failed on token limit) —
  `CustomerCommercialDto.currency: Currency` → `currencyCode: String`,
  mapper calls `Currency.fromCode(...)`, JPY-rejection test now
  exercises the mapper (not the VO directly), 3 test files updated,
  8 stale `CustomerMapper.toDomain` comments in
  `CustomerControllerSyncTest` cleaned. 555 tests green.
- 2026-10-05: T3 ran inline — `toDomain()` factories added on each
  sub-DTO, mapper reduced to 34 lines / 3-line `toDomain` body,
  6 per-DTO unit-test files created, mapper test reduced from 521
  lines / 25 tests to 95 lines / 3 tests (facade smoke).
  557 tests green, 0 failures, 0 errors, 0 skipped.

## Verification evidence (final)

- `./mvnw -pl customer -am compile` — BUILD SUCCESS, exit=0.
- `./mvnw -pl customer test` — `Tests run: 557, Failures: 0, Errors: 0, Skipped: 0`.
  Delta: +2 (added 24 per-DTO tests, removed 22 from the reduced
  mapper test).
- `./mvnw -pl customer -am verify` — BUILD SUCCESS in 12.093 s
  (includes the Testcontainers IT layer, no regressions).
- `grep -rln 'import com.digalco.erp.customer.domain.valueobjects.Currency' customer/src/main/java/.../application/dto/`
  returns `CustomerCommercialDto.java` ONLY (the DTO references the
  domain `Currency` for `Currency.fromCode(...)` validation inside
  its `toDomain()` — that is the **only** valid DTO→domain
  reference; the wire field `currencyCode: String` is decoupled).
- `grep -rln 'import com.digalco.erp.customer.domain.valueobjects.Currency' customer/src/main/java/.../application/dto/CustomerCommercialDto.java`
  is the single import line; the field type is `String currencyCode`,
  not `Currency currency`.
- `grep -n 'CustomerMapper.toDomain' customer/src/test/.../CustomerControllerSyncTest.java`
  is empty (8 stale comment lines cleaned in T2).
- `CustomerDtoMapper.toDomain` body is 3 lines (one delegation).
- `CustomerDtoMapper.toDto` body is 11 lines (composition only).
- `tradeName` default lives in `CustomerIdentificationDto.toDomain()`.
- `currency` default lives in `CustomerCommercialDto.toDomain()`.
- No `CustomerDtoMapper` test references `Currency.fromCode` directly
  — the only validation path is through the DTO.

## Work-unit commit messages (user executes)

```
refactor(customer): move CustomerMapper to application/mapper (rename to CustomerDtoMapper)
refactor(customer): break DTO → domain leak in CustomerCommercialDto (currencyCode: String)
refactor(customer): add toDomain() factories on each Customer sub-DTO
test(customer): add per-DTO unit tests for the new toDomain() direction
```

## Work-unit commit messages (user executes)

```
refactor(customer): move CustomerMapper to application/mapper (rename to CustomerDtoMapper)
refactor(customer): break DTO → domain leak in CustomerCommercialDto (currencyCode: String)
refactor(customer): add toDomain() factories on each Customer sub-DTO
test(customer): add per-DTO unit tests for the new toDomain() direction
```

## Next step

Launch writer sub-agent with T1 instructions; observe the build and
test result; report; then proceed to T2 and T3 with the same loop.

## Relevant files

- `customer/src/main/java/com/digalco/erp/customer/application/usecase/CustomerMapper.java` — DELETE (replaced by `CustomerDtoMapper` in the new package).
- `customer/src/main/java/com/digalco/erp/customer/application/mapper/CustomerDtoMapper.java` — NEW.
- `customer/src/main/java/com/digalco/erp/customer/application/usecase/SyncCustomerUseCaseImpl.java` — import update.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/adapter/WingestCustomerGateway.java` — import update.
- `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerDto.java` — add `toDomain()`.
- `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerIdentificationDto.java` — add `toDomain()` (tradeName default).
- `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerCommercialDto.java` — `Currency → String currencyCode`; add `toDomain()` (currency default + `Currency.fromCode`).
- `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerPaymentMethodDto.java` — add `toDomain()`.
- `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerAddressDto.java` — add `toDomain()`.
- `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerContactDto.java` — add `toDomain()`.
- `customer/src/test/java/com/digalco/erp/customer/application/usecase/CustomerMapperTest.java` — DELETE.
- `customer/src/test/java/com/digalco/erp/customer/application/mapper/CustomerDtoMapperTest.java` — NEW (facade smoke).
- `customer/src/test/java/com/digalco/erp/customer/application/dto/CustomerDtoTest.java` — NEW.
- `customer/src/test/java/com/digalco/erp/customer/application/dto/CustomerIdentificationDtoTest.java` — NEW.
- `customer/src/test/java/com/digalco/erp/customer/application/dto/CustomerCommercialDtoTest.java` — NEW.
- `customer/src/test/java/com/digalco/erp/customer/application/dto/CustomerPaymentMethodDtoTest.java` — NEW.
- `customer/src/test/java/com/digalco/erp/customer/application/dto/CustomerAddressDtoTest.java` — NEW.
- `customer/src/test/java/com/digalco/erp/customer/application/dto/CustomerContactDtoTest.java` — NEW.
- `customer/src/test/java/com/digalco/erp/customer/application/usecase/SyncCustomerUseCaseImplTest.java` — literal update (`Currency.EUR` → `"EUR"`).
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/http/controller/CustomerControllerSecurityTest.java` — literal update (`Currency.EUR` → `"EUR"`).
- `odd/tasks/customer-currency.md` — referenced (reversal rationale documented here, not in that file).
- `odd/tasks/customer-mapper-refactor.md` — this file.