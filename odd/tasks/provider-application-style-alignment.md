---
id: provider-application-style-alignment
module: provider
title: "provider/application/ — sealed-type idiom alignment (audit finding N1)"
status: closed
updated: 2026-10-15
rf: RF-5
---

# Tracking: provider/application/ — sealed-type idiom alignment (audit finding N1)

> **Status:** audited, no production change required
> **Scope:** `provider/src/main/java/com/digalco/erp/provider/application/`
> **Reference style:** `customer/.../application/usecase/SyncCustomerUseCaseImpl.java` after `customer-application-style-alignment.md` closed
> **Out of scope:** `shared/.../application/usecase/Locate*UseCaseImpl.java` (similar chains but live in `shared/`; defer until a `provider/`-scoped trigger fires).

## Objective

Verify that `SyncProviderUseCaseImpl.execute(...)` aligns with the
sealed-type idiom established for `SyncCustomerUseCaseImpl` after the
N1 audit closed:

1. Every `switch` over the sealed `Result<T, E>` (or any other sealed
   type) uses pattern matching with explicit generics.
2. No `default:` clause appears on a `switch` over a sealed type.
3. Tail `switch` (over the persist call) is an **expression** in tail
   position.
4. Intermediate `switch`es that need early-`return` inside a case body
   remain **statements** (Java constraint — `return` out of an
   expression context is forbidden).
5. `Optional` chains from `CifValidatorPort.validate(...)` /
   `PaymentDaysValidatorPort.validate(...)` use `.or().map().orElse(null)`
   — no `.get()`, no `isPresent()`, no duplicated chains.

## Problem (audit claim N1, applied to provider)

Re-run the same N1 audit on the provider module that was closed for
customer in commit `3f5b6a6` (`customer-application-style-alignment.md`).

## Audit checklist (observed on `SyncProviderUseCaseImpl.java` 2026-10-15)

| # | Check | Observed | Pass |
|---|-------|----------|------|
| 1 | All `switch` over sealed `Result<T, E>` use pattern matching | yes — 5 occurrences, every case has `case Result.Ok<...>` / `case Result.Error<...>` | ✅ |
| 2 | No `default:` clause on sealed-type `switch` | `grep 'default:'` returns nothing | ✅ |
| 3 | Tail `switch` (`gateway.save`) is an expression in tail position | yes — `return switch (gateway.save(...)) { ... };` | ✅ |
| 4 | Intermediate `switch`es (`resolvePaymentMethod`, `resolvePostalCode`) are statements with early `return` in `err` case | yes — kept as statements because Java forbids `return` inside a switch expression body (`attempt to return out of a switch expression`) | ✅ (forced by Java, not by style drift) |
| 5 | Helper methods (`resolvePaymentMethod`, `resolvePostalCode`) already use switch expressions; helpers NOT called via intermediate variable in `execute(...)` — inlined into the switch directly | yes — `switch (resolvePaymentMethod(provider))` with no `Result<...> pmResult = ...` layer above it | ✅ |
| 6 | Preflight chain `.or().map().orElse(null)`, no `.get()` / `isPresent()` | yes — three-deep validator chain collapsed into a single statement at line 53–57 | ✅ |
| 7 | No `instanceof` defensive wrappers | `grep 'instanceof'` returns nothing in the file | ✅ |
| 8 | No ternary over Optional unwrapping | yes — none present | ✅ |
| 9 | Branch orderings, error-mapping wrappers, final toDto mapping preserved | yes — no semantic change between earlier commits and HEAD | ✅ |

Outcome: **audit-compliant. Zero production changes required.**

## Why no refactor was performed

The provider implementation was authored in commit `e38460a` (and the
later use-case orchestrator commits) **already** with the sealed-type
idiom. The `SyncProviderUseCaseImpl` file at HEAD is structurally
identical to the post-audit `SyncCustomerUseCaseImpl`:

```text
$ diff <(sed -n '45,82p' customer/.../SyncCustomerUseCaseImpl.java) \
       <(sed -n '45,82p' provider/.../SyncProviderUseCaseImpl.java)
```

Both files share the same skeleton:

```java
final Provider provider;  // or "final Customer customer;"
try {
    provider = ProviderDtoMapper.toDomain(dto);  // or CustomerDtoMapper
} catch (DomainException ex) {
    return new Result.Error<>(new ErrorSincronizacion.ValidationError(ex.getMessage()));
}

ErrorSincronizacion preflightFailure = cifValidator.validate(...)
        .or(() -> paymentDaysValidator.validate(...))
        .map(SyncErrorMapper::fromValidationError)
        .orElse(null);
if (preflightFailure != null) return new Result.Error<>(preflightFailure);

String forpagCode;
switch (resolvePaymentMethod(provider)) {
    case Result.Ok<String, ErrorSincronizacion> ok -> forpagCode = ok.value();
    case Result.Error<String, ErrorSincronizacion> err -> {
        return new Result.Error<>(err.cause());
    }
}

PostalCodeProjection postalProjection = null;
if (provider.billingAddress() != null) {
    switch (resolvePostalCode(provider)) {
        case Result.Ok<PostalCodeProjection, ErrorSincronizacion> ok -> postalProjection = ok.value();
        case Result.Error<PostalCodeProjection, ErrorSincronizacion> err -> {
            return new Result.Error<>(err.cause());
        }
    }
}

return switch (gateway.save(provider, forpagCode, postalProjection)) {
    case Result.Ok<Provider, TechnicalError> ok -> new Result.Ok<>(ProviderDtoMapper.toDto(ok.value()));
    case Result.Error<Provider, TechnicalError> err ->
            new Result.Error<>(new ErrorSincronizacion.TechnicalError(err.cause().message()));
};
```

(The only differences between the two files are class names and DTO
types — semantic structure is identical.)

## Plan

### Task 1 — Baseline

- [x] Inspected `provider/application/usecase/` (1 production file: `SyncProviderUseCaseImpl`).
- [x] `./mvnw -pl provider test` returns green before any change.
      **Observed:** 503 tests, 0 failures, BUILD SUCCESS (post-T1 + T2 of this tanda).

### Task 2 — Refactor `SyncProviderUseCaseImpl#execute`

- [x] N/A: production code already aligned with the post-audit customer pattern.

### Task 3 — Verify

- [x] `./mvnw -pl provider test` returns green (unchanged test count).
      **Observed:** 503 tests, 0 failures, BUILD SUCCESS.
      Same test count as baseline — no behaviour change.
- [x] Compiler emits no new warnings (compile target filtered for
      `unchecked|raw type|cast|pattern` returns nothing).
- [x] `git diff --stat` confirms **no** changes to
      `provider/src/main/java/com/digalco/erp/provider/application/`.

### Task 4 — Delivery

- [x] Audit documented (this file).
- [x] Work-unit commit on the feature branch (this audit file only);
      user owns the commit decision.

## Honest trade-off (recorded for the audit trail)

Java semantics prevent `return` from inside a switch **expression**
(`attempt to return out of a switch expression`). The orchestrator
needs early-return on error paths, so the two intermediate `switch`
blocks remain **statements** with case blocks containing `return`.
Only the **tail** `switch` (over `gateway.save`) can be an
expression. The reference mapper (`SyncErrorMapper`) is a pure
sealed-to-sealed mapper and therefore uses expressions throughout; the
use case orchestrator cannot, and the asymmetry is forced by the
control flow, not by style drift. The provider faithfully mirrors the
customer pattern.

## Acceptance criteria

- `[x]` Switch over sealed types in `provider/application/` uses
      **expressions** uniformly where Java allows it; no imperative
      `switch` statement unpacks a sealed type when an expression
      would suffice.
- `[x]` No `instanceof` / manual cast / `.get()` on sealed-type
      payloads in `provider/application/`.
- `[x]` All existing tests green; no behaviour change.
- `[x]` Diff ≤ 1 doc file in `odd/tasks/` (zero production files).

## Relevant Files

- `provider/src/main/java/com/digalco/erp/provider/application/usecase/SyncProviderUseCaseImpl.java` — audited, no change.
- `customer/src/main/java/com/digalco/erp/customer/application/usecase/SyncCustomerUseCaseImpl.java` — reference style.
- `provider/src/test/java/com/digalco/erp/provider/application/usecase/SyncProviderUseCaseImplTest.java` — verification (untouched).
- `shared/src/main/java/com/digalco/erp/shared/result/Result.java` — sealed contract.
- `odd/tasks/customer-application-style-alignment.md` — reference audit report.
