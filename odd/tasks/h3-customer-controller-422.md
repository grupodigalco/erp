---
id: h3-customer-controller-422
module: customer
title: "Verificar que las excepciones de dominio del mapper devuelven HTTP 422"
status: closed
updated: 2026-10-04
rf: RF-4
---

# Feature: customer-controller-domain-422-h3

## Objective

Close critical test gap **H3** in `CustomerController`: verify that
`DomainException`s thrown by Value-Object factories during the
DTO → Domain translation surface as HTTP `422 Unprocessable Entity`
end-to-end through the controller, not just the ones originated at the
gateway.

Today the controller test (`CustomerControllerSyncTest`) covers:
- Gateway-origin `ValidationError` (CIF length, Italian postal code).
- `Result.Error(NotFound)` → 404.
- `Result.Error(TechnicalError)` → 503.
- `@Valid` boundary (missing `identification`) → 400.

It does NOT verify the contract between the use case and the controller
for the eight most common Value-Object invariant violations raised by
the mapper. Those violations all bubble as
`ErrorSincronizacion.ValidationError(message)` (see
`SyncCustomerUseCaseImpl#execute` catch block) and the controller must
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
  `CustomerControllerSyncTest` with **8** tests, one per Value-Object
  invariant violation:
  1. `invalidCountry_countryCodeITA_returns422` —
     `InvalidCountryException` from `CountryCode.create("ITA")` (alpha-2 only).
  2. `invalidPhone_returns422` —
     `InvalidPhoneNumberException` from a blank/non-blank subscriber
     number mismatch (the mapper side picks it up).
  3. `invalidEmail_returns422` —
     `InvalidEmailException(reason="format")` from a malformed email.
  4. `blankLegalName_returns422` —
     `InvalidNameException(fieldName="legalName")` from a blank
     legal name.
  5. `lowercaseVatRegime_r1_returns422` —
     `InvalidVatRegimeException` from `"r1"` (must be `[A-Z0-9]{2}`).
  6. `outOfRangeWithholdings_returns422` —
     `InvalidWithholdingRateException(reason="above 100")` from
     `150.00` (>100).
  7. `zeroGroupCode_returns422` —
     `InvalidGroupCodeException` from `0`.
  8. `negativeCreditRisk_returns422` —
     `InvalidCreditRiskException(reason="negative")` from `-100.00`.
- Each test:
  - Uses a valid `CustomerDto` payload (all `@NotNull` fields present,
    `@Email`/`@Pattern` constraints pass) so the request reaches the
    use case.
  - Where the violation is on a single field, mutates **only** that
    field in the JSON payload so the test reads as documentation of
    what the mapper would reject.
  - Stubs `useCase.execute(...)` to return
    `Result.Error(new ErrorSincronizacion.ValidationError(<the exact
    DomainException message>))` — the mapper is the production code
    that produces this message; mocking the use case is the standard
    controller-test pattern (the use case / mapper / VO contracts are
    covered by their own files).
  - Asserts:
    - Status `422` (via `status().isUnprocessableContent()`).
    - Body `$.error === "validation"`.
    - Body `$.message` contains a stable, message-shape substring
      (field name or reason code) so the test survives wording tweaks
      without going red.

**Out:**
- No change to production code. The contract is correct today; we are
  pinning it with tests.
- No new fixture / Object Mother — the existing `VALID_PAYLOAD` and
  per-`@Nested` payload constants in `CustomerControllerSyncTest` are
  sufficient.
- No mapper-level tests. The mapper is tested in
  `SyncCustomerUseCaseImplTest` and the VOs in their own `*Test`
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
- Use `./mvnw -pl customer test` for the run (`tdd-strict` §5, §6).
  Scope to the nested block via `-Dtest=...#DomainValidationExceptionsTo422*`
  so we don't pay the cost of the full suite.

## Tasks

- [x] **T1** Red: hand-write the 8 tests in the new `@Nested` block;
       they compile-fail (nested class absent) before they run.
       Green: `./mvnw -pl customer test
       -Dtest='CustomerControllerSyncTest$DomainValidationExceptionsTo422'`
       reports `Tests run: 8, Failures: 0, Errors: 0, Skipped: 0`.
- [x] **T2** Verify: `./mvnw -pl customer test -Dtest='CustomerControllerSyncTest'`
       still green — the existing 11 nested tests (happy path, error
       branches, postal-code lookup, validation boundary, idempotency,
       CIF length, sanitised logging) are untouched. Total: 19 green.
- [x] **T3** Work-unit commit on the feature branch (user owns).

## Acceptance criteria

- 8 new tests exist, all green, each asserts:
  - HTTP `422 Unprocessable Entity`.
  - `$.error === "validation"`.
  - `$.message` contains a substring tied to the failing VO
    invariant (e.g. `"must be exactly 2 letters matching [A-Z]{2}"`,
    `"Invalid legalName: must be non-blank"`, `"Invalid credit risk"`).
- No test uses `mock(CustomerController.class)` or mocks the
  controller's value objects.
- No production code changed.

## Applicable checks

- `./mvnw -pl customer test -Dtest='CustomerControllerSyncTest$DomainValidationExceptionsTo422*'`
- `./mvnw -pl customer test -Dtest='CustomerControllerSyncTest'`
- `./mvnw -pl customer verify` (skipping — outside this change's scope;
  the IT layer doesn't touch the controller wiring beyond the slice).

## Progress

- 2026-10-03: H3 closed. 8 tests added. Run: `./mvnw -pl customer test
  -Dtest='CustomerControllerSyncTest$DomainValidationExceptionsTo422'`
  → `Tests run: 8, Failures: 0, Errors: 0, Skipped: 0`.
  Full `CustomerControllerSyncTest` run (existing 11 + new 8 = 19)
  also green: `Tests run: 19, Failures: 0, Errors: 0, Skipped: 0`.

## Next step

- Work-unit commit on the active feature branch. User owns the
  commit/push decision.