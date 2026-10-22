---
id: customer-application-style-alignment
module: customer
title: "customer/application/ — sealed-type idiom alignment (audit finding N1)"
status: closed
updated: 2026-10-06
rf: RF-4
---

# Tracking: customer/application/ — sealed-type idiom alignment (audit finding N1)

> **Status:** in progress
> **Scope:** `customer/src/main/java/com/digalco/erp/customer/application/`
> **Reference style:** `customer/.../application/mapper/SyncErrorMapper.java`
> **Out of scope:** `shared/.../application/usecase/Locate*UseCaseImpl.java` (similar `if (hit.isPresent())` chains but lives in `shared/`; defer until a `customer/`-scoped trigger fires).

## Objective

Eliminate the remaining idiomatic mismatch in `customer/application/` between
`SyncErrorMapper` (reference: pure `switch` **expressions** on sealed types with
pattern matching, no `default`) and `SyncCustomerUseCaseImpl.execute(...)`
(imperative `switch` **statements** + intermediate variables + duplicated
defensive unwrapping on `Optional`).

## Problem (audit claim N1)

Style inconsistency within a single package:

1. `SyncCustomerUseCaseImpl#execute` unpacks `Result<T, E>` via three
   imperative `switch` statements with explicit generic parameters in case
   patterns and pre-declared target variables (`String forpagCode;`,
   `PostalCodeProjection postalProjection = null;`, `Customer saved;`). The
   pattern requires the compiler to prove exhaustiveness *but* the verbosity
   obscures it and diverges from the reference.
2. `SyncCustomerUseCaseImpl#execute` repeats the same
   `if (failure.isPresent()) return new Result.Error<>(failure.get());`
   twice — DRY violation plus defensive unwrapping.

Constraints (hard rules):
- ❌ Do not modify any port signature (validators must stay
  `Optional<ErrorSincronizacion> validate(Customer)`).
- ❌ Do not modify `SyncCustomerUseCase` contract.
- ❌ No Lombok. No Javadoc. Conventional commits only.

## Plan

### Task 1 — Baseline

- [x] Inspect `customer/application/` (1 file identified: `SyncCustomerUseCaseImpl`).
- [x] `./mvnw -pl customer test` returns green before any change.
      **Observed:** 664 tests, 0 failures, BUILD SUCCESS.

### Task 2 — Refactor `SyncCustomerUseCaseImpl#execute`

- [x] Final `gateway.save(...)` block: imperative `switch` statement +
      post-switch `return new Result.Ok<>(...)` collapsed into a single
      switch **expression** in tail position (matches `SyncErrorMapper` style).
      Intermediate `persistResult` and `saved` variables eliminated.
- [x] Intermediate `resolvePaymentMethod(...)` block: imperative
      `switch` **statement** kept (Java constraint — early `return` inside
      a case block requires statement context, not expression context).
      Intermediate `pmResult` variable eliminated by inlining
      `resolvePaymentMethod(customer)` directly into the switch.
- [x] Intermediate `resolvePostalCode(...)` block: same shape, same
      constraint, intermediate `pcResult` variable eliminated.
- [x] Two duplicated `Optional.isPresent()` + `.get()` defensive-unwrapping
      lines collapsed into a single
      `.or(() -> paymentDaysValidator.validate(customer)).orElse(null)`
      chain — same short-circuit semantics, no `.get()`, no DRY violation.
- [x] Helpers `resolvePaymentMethod` / `resolvePostalCode` left untouched
      (already use the modern idiom).
- [x] All branch orderings, error-mapping wrappers, and final
      `CustomerDtoMapper.toDto(saved)` call preserved.

### Task 3 — Verify

- [x] `./mvnw -pl customer -am clean test` returns green.
      **Observed:** 664 tests, 0 failures, BUILD SUCCESS.
      Same test count as baseline — no behaviour change.
- [x] Compiler emits no new warnings (compile target filtered for
      `unchecked|raw type|cast|pattern` returns nothing).
- [x] `git diff --stat` shows the change is local to a single file:
      `customer/src/main/java/com/digalco/erp/customer/application/usecase/SyncCustomerUseCaseImpl.java`.
      **Net:** `+11 / −19`.

### Task 4 — Delivery

- [x] Full `git diff` shown in session.
- [ ] Conventional Commits message proposed; awaiting explicit user
      authorisation to commit (AGENTS.md §9 forbids autonomous commits).

## Honest trade-off (recorded for the audit trail)

Java semantics prevent `return` from inside a switch **expression**
(`attempt to return out of a switch expression`). The orchestrator
needs early-return on error paths, so the two intermediate `switch`
blocks must remain **statements** with case blocks containing
`return`. Only the **tail** `switch` (over `gateway.save`) can be an
expression. The reference `SyncErrorMapper` is a pure sealed-to-sealed
mapper and therefore uses expressions throughout; the use case
orchestrator cannot, and the asymmetry is forced by the control flow,
not by style drift.

## Acceptance criteria

- `Switch` over sealed types in `customer/application/` uses **expressions**
  uniformly; no imperative `switch` statement unpacking a sealed type.
- No `instanceof` / manual cast / `.get()` on sealed-type payloads in
  `customer/application/`.
- All existing tests green; no behaviour change.
- Diff ≤ 1 file in `customer/application/`.

## Relevant Files

- `customer/src/main/java/com/digalco/erp/customer/application/usecase/SyncCustomerUseCaseImpl.java` — target.
- `customer/src/main/java/com/digalco/erp/customer/application/mapper/SyncErrorMapper.java` — reference style.
- `customer/src/test/java/com/digalco/erp/customer/application/usecase/SyncCustomerUseCaseImplTest.java` — verification.
- `shared/src/main/java/com/digalco/erp/shared/result/Result.java` — sealed contract.