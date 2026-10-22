---
id: provider-controller-422-h3
module: provider
title: "Verificar que las excepciones de dominio del mapper devuelven HTTP 422"
status: closed
updated: 2026-10-15
rf: RF-5
---

# Feature: provider-controller-domain-422-h3

## Objective

Close critical test gap **H3** in `ProviderController`: verify that
`DomainException`s thrown by Value-Object factories during the
DTO → Domain translation surface as HTTP `422 Unprocessable Entity`
end-to-end through the controller, not just the ones originated at the
gateway.

Today the controller test (`ProviderControllerSyncTest`) covers:
- Gateway-origin `ValidationError` (CIF length).
- `Result.Error(NotFound)` → 404.
- `Result.Error(TechnicalError)` → 503.
- `@Valid` boundary (missing `identification`) → 400.
- Idempotency end-to-end.
- Sanitised logging.

It does NOT verify the contract between the use case and the controller
for the eight most common Value-Object invariant violations raised by
the mapper. Those violations all bubble as
`ErrorSincronizacion.ValidationError(message)` (see
`SyncProviderUseCaseImpl#execute` catch block) and the controller must
map them to 422 with body `{error: "validation", message: ...}`.

## Problem

A gap in the test pyramid at the controller layer means the contract
is implicit: if the use case catch block (`DomainException → ValidationError`)
or the controller switch (`ValidationError → 422`) ever drifts (e.g.
someone "simplifies" the controller and returns 400 for any validation
failure), no test catches it. A 400 vs 422 difference is observable to
clients and changes the semantics — a 400 means the request is
malformed; a 422 means the request is well-formed but violates domain
rules.

## Scope

**In:**
- New `@Nested DomainValidationExceptionsTo422` class inside
  `ProviderControllerSyncTest` with **8** tests, one per Value-Object
  invariant violation:
  1. `invalidCountry_countryCodeITA_returns422` —
     `InvalidCountryException` from `CountryCode.create("ITA")` (alpha-2 only).
     Payload mutated (`"ES"` → `"ITA"`); mapper fails before the `@Valid`
     boundary can absorb it because `countryCode` is unconstrained at the
     DTO (only the VO enforces alpha-2).
  2. `invalidPhone_returns422` —
     `InvalidPhoneNumberException("subscriberNumber", "", "must not be blank")`
     from a blank subscriber number. The DTO has `@Pattern(\d+)` on
     `phoneNumber`, so a blank string would 400 at `@Valid`. The
     scenario pins the **use case → controller** contract via stubbing.
  3. `invalidEmail_returns422` —
     `InvalidEmailException(value, "format")` from a malformed email.
     The DTO has `@Email`, so malformed input 400s at `@Valid`. Pinned
     via stub (same reason as #2).
  4. `blankLegalName_returns422` —
     `InvalidNameException(fieldName="legalName")` from `legalName=""`.
     Payload mutated; `legalName` is `@NotNull` but NOT `@NotBlank`, so
     blank slips past `@Valid` and hits `LegalName.create("")`.
  5. `lowercaseVatRegime_r1_returns422` —
     `InvalidVatRegimeException` from `"r1"` (must be `[A-Z0-9]{2}`).
     Payload mutated; `vatRegime` is a plain `String` on the DTO with no
     `@Pattern`, so the violation reaches the mapper intact.
  6. `outOfRangeFinancialExpenseRate_returns422` —
     `InvalidFinancialExpenseRateException(reason="above 100")` from
     `150.00` (>100). Payload mutated; `financialExpenseRate` is
     `@Digits(integer=3, fraction=2)` so 150.00 passes `@Valid`.
  7. `invalidIsoStatus_returns422` —
     `InvalidIsoStatusException` (or equivalent DomainException-shaped
     error) for a value outside the `IsoStatus` enum. The DTO uses the
     typed enum; Jackson would 400 on deserialisation. Pinned via stub
     (same reason as #2/#3) — the contract that matters is "what the
     use case bubbles, the controller surfaces as 422".
  8. `invalidProviderType_returns422` —
     Same as #7 for the `ProviderType` enum. Pinned via stub.
- Each test:
  - Uses the existing `VALID_PAYLOAD` as the structural baseline (all
    `@NotNull`/`@Pattern`/`@Digits` fields pass).
  - Where the violation reaches the mapper intact, mutates only that
    field in the JSON so the test reads as documentation of what the
    mapper would reject.
  - Where the violation is absorbed by DTO-level Bean Validation (which
    yields 400, not 422), keeps `VALID_PAYLOAD` and stubs `useCase.execute(...)`
    with the mapper-shaped message the production code would have
    produced.
  - Stubs `useCase.execute(...)` to return
    `Result.Error(new ErrorSincronizacion.ValidationError(<the exact
    DomainException message>))` — the mapper is the production code
    that produces this message; mocking the use case is the standard
    controller-test pattern (the use case / mapper / VO contracts are
    covered by their own files).
  - Asserts:
    - Status `422` (via `status().isUnprocessableContent()`).
    - Body `$.error === "validation"`.
    - Body `$.message` contains stable, message-shape substrings
      (field name or reason code) so the test survives wording tweaks
      without going red.

**Out:**
- No change to production code. The contract is correct today; we are
  pinning it with tests.
- No new fixture / Object Mother — the existing `VALID_PAYLOAD` in
  `ProviderControllerSyncTest` is sufficient.
- No mapper-level tests. The mapper is tested in
  `SyncProviderUseCaseImplTest` and the VOs in their own `*Test`
  classes. This is the controller layer.

## Constraints

- Strict TDD (§5 AGENTS.md) does not apply here — there is no new
  production code to drive. The skill's "test first, red, green,
  refactor" cycle presupposes a behavior to implement. We are pinning
  an existing contract; the tests go straight to green.
- No Lombok (§3 AGENTS.md). Records.
- Per the `clean-architecture` skill (§1, §5): the controller test file
  is allowed to depend on `MockMvc`, `@MockitoBean`, and the DTO +
  error types; it must not depend on `domain/` directly. (The existing
  file already follows this rule.)
- Behavior-shaped test names (`tdd-strict` §2) — every test reads as
  a sentence about behavior, not as a method-mirror.
- One test per behavior (`tdd-strict` §3) — each violation gets its
  own test method.
- Mocks only for the use case port (`tdd-strict` §4); the controller
  is the SUT and runs for real.
- Use `./mvnw -pl provider test` for the run (`tdd-strict` §5, §6).
  Scope to the nested block via
  `-Dtest='ProviderControllerSyncTest$DomainValidationExceptionsTo422'`
  so we don't pay the cost of the full suite.

## Tasks

- [x] **T1** Straight-to-green: hand-write the 8 tests in the new
       `@Nested` block; run the targeted subset, confirm 8 green.
       Run `./mvnw -pl provider test
       -Dtest='ProviderControllerSyncTest$DomainValidationExceptionsTo422'`
       → `Tests run: 8, Failures: 0, Errors: 0, Skipped: 0`.
- [x] **T2** Verify: `./mvnw -pl provider test -Dtest='ProviderControllerSyncTest'`
       still green — existing 10 nested tests (happy path, error branches,
       validation boundary, idempotency, CIF length, sanitised logging)
       are untouched. Total: 18 green.
- [x] **T3** Work-unit commit on the feature branch (user owns).

## Acceptance criteria

- 8 new tests exist, all green, each asserts:
  - HTTP `422 Unprocessable Entity`.
  - `$.error === "validation"`.
  - `$.message` contains a substring tied to the failing VO
    invariant (e.g. `"must be exactly 2 letters matching [A-Z]{2}"`,
    `"Invalid legalName: must be non-blank"`, `"Invalid financial
    expense rate: above 100"`).
- No test uses `mock(ProviderController.class)` or mocks the
  controller's value objects.
- No production code changed.

## Applicable checks

- `./mvnw -pl provider test -Dtest='ProviderControllerSyncTest$DomainValidationExceptionsTo422'`
- `./mvnw -pl provider test -Dtest='ProviderControllerSyncTest'`
- `./mvnw -pl provider verify` (skipping — outside this change's scope;
  the IT layer doesn't touch the controller wiring beyond the slice).

## Progress

- 2026-10-15: H3 closed. 8 tests added on `providers_implements`.
  Run: `./mvnw -pl provider test
  -Dtest='ProviderControllerSyncTest$DomainValidationExceptionsTo422'`
  → `Tests run: 8, Failures: 0, Errors: 0, Skipped: 0`.
  Full `ProviderControllerSyncTest` run (existing 10 + new 8 = 18)
  → `Tests run: 18, Failures: 0, Errors: 0, Skipped: 0`.

## Next step

- Work-unit commit on the active feature branch. User owns the
  commit/push decision.

## Reference

- Mirror of `odd/tasks/h3-customer-controller-422.md` (closed).
- Mirror of the existing
  `CustomerControllerSyncTest$DomainValidationExceptionsTo422`
  block (closed).
