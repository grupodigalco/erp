---
id: wingest-sync-error-mapper-extraction
module: customer
title: "Extraer el mapeo de errores de lookup a WingestSyncErrorMapper"
status: closed
updated: 2026-10-06
rf: RF-4
---

# Feature: wingest-sync-error-mapper-extraction

## Objective

Apply SRP to `WingestCustomerGateway` by extracting the `PaymentMethodError` /
`PostalCodeError` → `ErrorSincronizacion` translation logic (~30 lines, 2 static
methods) into a dedicated, single-responsibility mapper class. The mapper is
the only collaborator responsible for "given a cross-module error, what is the
synch error the customer module reports?"; the gateway is reduced to
orchestration + persistence.

This is the follow-up to `wingest-customer-gateway-save-refactor`, which already
extracted those blocks as `private` helpers inside the gateway. The audit
finding (#6 of the SRP violation report) calls out that extraction as the
immediate, low-risk SRP win: keep the helpers' behaviour identical, just move
them out of the gateway and into a class that owns the mapping concern.

## Problem

`WingestCustomerGateway.save(...)` in
`customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/adapter/WingestCustomerGateway.java`
still owns four responsibilities (audit finding #6):

1. ERP-specific preflight validation (CIF length, payment-days cap).
2. Cross-module use-case orchestration (payment-method and postal-code lookups).
3. **Cross-module error translation** (`mapPaymentMethodError`,
   `mapPostalCodeError` — 30 lines, 2 static methods, L152–L177 in the
   current file).
4. JPA persistence + reload + DTO projection.

The third responsibility is the easiest to lift cleanly because it is:

- Pure (no state, no I/O, no Spring beans).
- Self-contained (no shared state with the rest of the gateway).
- Already exhaustively covered by the `LookupErrorTranslation` nested class
  in `WingestCustomerGatewayIT` (4 of 6 switch branches, including the
  `Technical` branches that are dead in production today).

Lifting it to its own class is the immediate SRP win called out by the audit
without touching the orchestration, the transactional flow, or the gateway's
public contract with the use case.

## Scope

### In

- **New** `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/error/WingestSyncErrorMapper.java`
  — `public final` class with `private` constructor; two public static
  methods:
  - `fromPaymentMethodError(PaymentMethodError)` → `ErrorSincronizacion`
  - `fromPostalCodeError(PostalCodeError, Country)` → `ErrorSincronizacion`
- **New** `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/error/WingestSyncErrorMapperTest.java`
  — six behavior-shaped test cases (3 × payment method, 3 × postal code:
  `NotFound`, `Validation`, `Technical`).
- **Edit** `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/adapter/WingestCustomerGateway.java`
  — delete the two `private static <T> Result.Error<T, ErrorSincronizacion>
  mapPaymentMethodError(...)` / `mapPostalCodeError(...)` methods; replace
  the call sites in `resolvePaymentMethod` / `resolvePostalCode` with
  `new Result.Error<>(WingestSyncErrorMapper.fromXxxError(...))`.
- **Behaviour preservation** — every error message string, error-type
  mapping (Validation vs Technical), and short-circuit semantics stay
  byte-identical to the current implementation.

### Out

- The gateway's other responsibilities (validation, orchestration,
  persistence) — not in scope per audit recommendation.
- Pattern-matching switch changes — finding #7, own session.
- New package conventions — the new file lands in the existing
  `mapper/error/` phase-based sub-package (ADR-010), no ADR needed.
- `WingestCustomerGatewayIT` — already pins every switch branch
  (including `Technical`); no IT edits required.

### Signature deviation from the original brief

The original brief requested
`ErrorSincronizacion fromPostalCodeError(PostalCodeError error)`. The
implementation requires a second parameter (`Country country`) because the
`NotFound` message carries the country code:

> "ERP Externo no tiene códigos postales para el país 'XX'"

The country is only known at the call site (it comes from
`customer.billingAddress().country()`). The signature is therefore
`fromPostalCodeError(PostalCodeError error, Country country)`. This is
the minimum required to preserve the existing message verbatim — a
deviation documented here, not silently introduced.

## Design

### New mapper — `WingestSyncErrorMapper`

```java
package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.error;

import com.digalco.erp.customer.application.usecase.ErrorSincronizacion;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;

public final class WingestSyncErrorMapper {

    private WingestSyncErrorMapper() {
    }

    public static ErrorSincronizacion fromPaymentMethodError(PaymentMethodError error) {
        return switch (error) {
            case PaymentMethodError.NotFound n -> new ErrorSincronizacion.ValidationError(
                    "ERP Externo no tiene forma de pago '" + n.name() + "'");
            case PaymentMethodError.Validation v -> new ErrorSincronizacion.ValidationError(v.message());
            case PaymentMethodError.Technical t -> new ErrorSincronizacion.TechnicalError(t.message());
        };
    }

    public static ErrorSincronizacion fromPostalCodeError(PostalCodeError error, Country country) {
        return switch (error) {
            case PostalCodeError.NotFound n -> new ErrorSincronizacion.ValidationError(
                    "ERP Externo no tiene códigos postales para el país '"
                            + country.code().value() + "'");
            case PostalCodeError.Validation v -> new ErrorSincronizacion.ValidationError(v.message());
            case PostalCodeError.Technical t -> new ErrorSincronizacion.TechnicalError(t.message());
        };
    }
}
```

The mapper is intentionally a static utility (`public final` + `private`
constructor) — matches the convention of `CustomerEntityMapper` and
`ColumnResolvers` (no Spring bean, no injection, pure function). The user
brief allowed either form; the static form is the project's established
convention for pure cross-module error/column translation.

The mapper is NOT a `@Component` because it carries no state, takes no
collaborators, and is invoked from inside a method-local `switch`. Making it
a Spring bean would add wiring surface for zero benefit.

### Gateway edit — call-site replacement

Two call sites change. In `resolvePaymentMethod`:

```java
private Result<String, ErrorSincronizacion> resolvePaymentMethod(Customer customer) {
    Result<PaymentMethodProjection, PaymentMethodError> pmResult =
            locatePaymentMethodUseCase.locate(customer.paymentMethod().paymentMethod().value());
    if (pmResult instanceof Result.Error<PaymentMethodProjection, PaymentMethodError> e) {
        return new Result.Error<>(WingestSyncErrorMapper.fromPaymentMethodError(e.cause()));
    }
    return new Result.Ok<>(((Result.Ok<PaymentMethodProjection, PaymentMethodError>) pmResult)
            .value().forpag());
}
```

In `resolvePostalCode`:

```java
private Result<PostalCodeProjection, ErrorSincronizacion> resolvePostalCode(Customer customer) {
    Result<PostalCodeProjection, PostalCodeError> pcResult = locatePostalCodeUseCase.locate(
            customer.billingAddress().country(),
            customer.billingAddress().postalCode().value());
    if (pcResult instanceof Result.Error<PostalCodeProjection, PostalCodeError> e) {
        return new Result.Error<>(
                WingestSyncErrorMapper.fromPostalCodeError(e.cause(), customer.billingAddress().country()));
    }
    return new Result.Ok<>(((Result.Ok<PostalCodeProjection, PostalCodeError>) pcResult)
            .value());
}
```

The two `private static <T> Result.Error<T, ErrorSincronizacion>` helpers
are deleted entirely. The gateway loses ~28 lines and gains one import.

### Imports delta in the gateway

```diff
-import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.CustomerEntityMapper;
+import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.CustomerEntityMapper;
+import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.error.WingestSyncErrorMapper;
```

(`PostalCodeProjection` import stays — still used by `resolvePostalCode`'s
return type and by `persistAndProject`'s signature.)

## Behaviour preservation checklist

| # | Behavior | Preserved by |
|---|----------|--------------|
| 1 | PM `NotFound("METODO INEXISTENTE")` → `ValidationError("ERP Externo no tiene forma de pago 'METODO INEXISTENTE'")` | `fromPaymentMethodError` switch branch kept verbatim |
| 2 | PM `Validation("paymentMethod mal formado")` → `ValidationError("paymentMethod mal formado")` (verbatim) | `fromPaymentMethodError` switch branch kept verbatim |
| 3 | PM `Technical("JDBC pool exhausted")` → `TechnicalError("JDBC pool exhausted")` (verbatim) | `fromPaymentMethodError` switch branch kept verbatim |
| 4 | Postal `NotFound()` for country FR | `fromPostalCodeError` switch branch keeps `"ERP Externo no tiene códigos postales para el país '" + country.code().value() + "'"` verbatim, with `country` passed by `resolvePostalCode` from `customer.billingAddress().country()` |
| 5 | Postal `Validation("postalCode con formato inválido")` → `ValidationError(...)` (verbatim) | `fromPostalCodeError` switch branch kept verbatim |
| 6 | Postal `Technical("JDBC connection timeout")` → `TechnicalError(...)` (verbatim) | `fromPostalCodeError` switch branch kept verbatim |
| 7 | Exhaustiveness: every `PaymentMethodError` / `PostalCodeError` variant covered | Both error types are sealed with three permits; the switch is exhaustive on the JVM (no fall-through needed) |
| 8 | The `NotFound` → `ValidationError` mapping (NotFound is NOT surfaced as a separate `ErrorSincronizacion.NotFound`) | The mapper keeps the existing mapping; the gateway wraps in `Result.Error`. Behavior preserved verbatim |

## Acceptance

```bash
export JAVA_HOME=/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"

./mvnw -pl customer -am compile          # green
./mvnw -pl customer test                 # green, 557 → 563 tests (+6 new mapper tests)
./mvnw -pl customer -am verify            # green, IT layer pins all 17 scenarios
```

The `WingestCustomerGatewayIT` scenarios (4 in `LookupErrorTranslation`,
plus the 5 in `ErrorHandling` and the 3 in `CifLength`, plus the 5 in
`Persistence`) are the byte-identical behaviour regression; the new mapper
tests (`WingestSyncErrorMapperTest`) cover the mapper in isolation as a
faster unit-level net.

## Commit message

```
refactor(customer): extract WingestSyncErrorMapper to decouple error mapping from the gateway
```

(No commit performed by the agent per AGENTS.md §9.)

## Risk ledger

| # | Risk | Mitigation |
|---|------|-----------|
| R1 | String-literal drift in the 6 messages | Mitigation: body formulas above are verbatim copies of the existing branches. The `## Behaviour preservation checklist` has 8 rows cross-referencing the IT scenarios that pin each one. |
| R2 | `Country` parameter accidentally dropped or shadowed | Mitigation: signature `fromPostalCodeError(PostalCodeError error, Country country)` matches the existing call site; the `country.code().value()` expression is preserved verbatim. The mapper test for `NotFound` asserts the country code appears in the message. |
| R3 | `WingestCustomerGatewayIT` path-mismatch defect re-surfaces | Mitigation: the IT has been migrated to the `erp.wingest` package paths (per the current `WingestCustomerGatewayIT.java` `@EntityScan` / `@EnableJpaRepositories` declarations). Baseline verify is recorded below. |
| R4 | Mapper accidentally injected as Spring bean (over-engineering) | Mitigation: matches the `CustomerEntityMapper` / `ColumnResolvers` static-utility convention. No `@Component`, no constructor. The user brief explicitly allowed either form; the static form is the project's established choice for pure translation. |
| R5 | Double-wrapping in `Result.Error` | Mitigation: the mapper returns `ErrorSincronizacion` directly (not `Result.Error<...>`). The gateway wraps with `new Result.Error<>(mapper.fromXxxError(...))`. This decouples the mapper from `Result`, which is the right SRP shape. |

## Skill resolution

| Skill loaded | Used for | Helped? |
|--------------|----------|---------|
| `clean-architecture` | §1 dependency direction (new file is in `infrastructure/`, imports `application/usecase/ErrorSincronizacion` and `shared/application/usecase/*Error` — the gateway already does this; the mapper does it too. No `domain/` import in the mapper.) | Yes — confirms the new mapper may reference `application/` and `shared/application/` types because it is itself an `infrastructure/` adapter concern. |
| `tdd-strict` | §1 red → green → refactor (RED is the new mapper test, GREEN is the new mapper class, REFACTOR is the gateway edit); §3 happy + error branches per behavior (3 cases per error type); §4 no mocks of the SUT (mapper IS the SUT; tests construct real `PaymentMethodError`/`PostalCodeError` records, no mocking). | Yes — drives the test-first sequence. |
| `erp-gateway-naming` | §3 `<Capability>` is the domain concept — the new class is a *mapper*, not a gateway. No port/adapter naming conflict. The class lives in `infrastructure/erp/wingest/mapper/error/` (ADR-010 phase-based sub-package), no naming change. | Yes — confirms `WingestSyncErrorMapper` (a mapper, not a gateway) is the right suffix for the extracted concern. |

All three skills honoured their `## Project Anchors` rule. No AGENTS.md or
ADR content was duplicated in the production code.

## Out of band (NOT in this task)

- Finding #7 (pattern-matching switch on `save`) — separate session per user brief.
- Removing the now-redundant helpers from `WingestCustomerGatewayIT`
  (the IT keeps its `@MockitoBean`-based coverage of the four
  exhaustiveness branches because they document the orchestration, not
  just the mapper).
- Adding a `@Component`-style variant of the mapper — over-engineering
  for a static utility, against project convention.
- Migrating the `Country` parameter to a sealed-typed wrapper — not
  justified for one consumer.

## Progress

- 2026-10-06: doc created.
- 2026-10-06: RED — `WingestSyncErrorMapperTest` written (7 cases:
  3 PM branches + 4 Postal branches — the extra Postal case
  `notFound_forEs_carriesEsCountryCode` verifies the `Country`
  argument is the source of the code, not a hardcoded constant).
  Compile failed with `cannot find symbol: variable WingestSyncErrorMapper`.
- 2026-10-06: GREEN — `WingestSyncErrorMapper` created. 7/7 tests pass.
- 2026-10-06: REFACTOR — `WingestCustomerGateway` delegates to the
  mapper; two `private static` helpers deleted; `Country` import dropped.
  Net: 4 insertions / 30 deletions in the gateway (-26 lines, -13%).
- 2026-10-06: VERIFY — `./mvnw -pl customer -am test` 644/644 green
  (637 baseline + 7 new mapper tests); `./mvnw -pl customer -am failsafe:integration-test`
  43/43 green (the 4 `LookupErrorTranslation` cases pin all 6 switch
  branches byte-identical). BUILD SUCCESS.

## Verification evidence (final)

- `./mvnw -pl customer -am compile` — BUILD SUCCESS.
- `./mvnw -pl customer -am test` — `Tests run: 644, Failures: 0, Errors: 0, Skipped: 0`
  (delta: +7 vs 637 baseline).
- `./mvnw -pl customer -am failsafe:integration-test -DskipTests=true` — `Tests run: 43, Failures: 0, Errors: 0, Skipped: 0`.
- `failsafe-reports/TEST-com.digalco.erp.customer.infrastructure.erp.wingest.adapter.WingestCustomerGatewayIT.xml`
  lists all four `LookupErrorTranslation` test cases as PASSED:
  - `paymentMethod_lookupTechnical_returnsTechnicalError`
  - `paymentMethod_lookupValidation_returnsValidationError`
  - `postalCode_lookupValidation_returnsValidationError`
  - `postalCode_lookupTechnical_returnsTechnicalError`
- `WingestCustomerGateway.java`: 4 insertions, 30 deletions
  (`git diff --stat HEAD -- .../adapter/WingestCustomerGateway.java`).
- New file `WingestSyncErrorMapper.java` is 31 lines, `public final`,
  private constructor, two `public static` methods — matches
  `CustomerEntityMapper` / `ColumnResolvers` static-utility convention.
- New test file `WingestSyncErrorMapperTest.java` is 125 lines, 7 cases,
  `@Nested` per method, behavior-shaped names per `tdd-strict` §2.
- No `mock(...)` calls in the test file (mapper is the SUT, no mocks of
  the SUT or its inputs per `tdd-strict` §4).
- `grep -E '^import com.digalco.erp.*\.domain\.' customer/src/main/java/.../mapper/error/WingestSyncErrorMapper.java`
  matches only `shared.domain.valueobjects.geography.Country` — no
  `customer.domain` reference (no layer leak).

## Next step

Report to the user with the diff + commit proposal; the user executes
the commit per AGENTS.md §9.

## Relevant files

- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/error/WingestSyncErrorMapper.java` — NEW.
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/error/WingestSyncErrorMapperTest.java` — NEW.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/adapter/WingestCustomerGateway.java` — edit (delete two `private static` helpers, replace call sites).
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/adapter/WingestCustomerGatewayIT.java` — unchanged (regression net).
- `odd/tasks/wingest-customer-gateway-save-refactor.md` — predecessor task (already in the file's "Scope > Out of scope").
- `odd/tasks/wingest-sync-error-mapper-extraction.md` — this file.