---
id: promote-atomic-vos-to-shared
module: shared
title: "Promote atomic sales VOs (Exercise, ExchangeRate, ObservationText) to shared/"
status: closed
updated: 2026-10-28
rf: none
---

# Promote atomic sales VOs to shared/

## Goal
Move three context-agnostic value objects out of
`sales/note/domain/valueobjects/` into `shared/domain/valueobjects/`, so that
`sales` and future modules (`purchasing`, `billing`, `catalog`) consume them
without duplicating the invariant.

| VO | From | To |
|---|---|---|
| `Exercise` | `sales/note/domain/valueobjects/Exercise` | `shared/domain/valueobjects/fiscal/Exercise` |
| `ExchangeRate` | `sales/note/domain/valueobjects/ExchangeRate` | `shared/domain/valueobjects/money/ExchangeRate` |
| `ObservationText` | `sales/note/domain/valueobjects/ObservationText` | `shared/domain/valueobjects/text/ObservationText` |

## Why
`Exercise` (fiscal year), `ExchangeRate` (currency conversion) and
`ObservationText` (free text) express universal business concepts, not sales-note
concepts. Leaving them inside `sales/note/domain/valueobjects/` forces every future
consumer to either duplicate the invariant or depend on `sales` — a violation of the
cross-module placement rule (ADR-005 §6, `vo-construction` skill §5 / diagnostic #6:
a VO consumed by ≥ 2 business modules lives in `shared/domain/valueobjects/`).

## Scope

### New in `shared/`
- `shared/domain/valueobjects/fiscal/Exercise.java` + `InvalidExerciseException.java`
- `shared/domain/valueobjects/money/ExchangeRate.java` + `InvalidExchangeRateException.java`
- `shared/domain/valueobjects/text/ObservationText.java` + `InvalidObservationTextException.java`
- Tests moved next to their VO:
  `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/fiscal/ExerciseTest.java`,
  `.../money/ExchangeRateTest.java`, `.../text/ObservationTextTest.java`

### Removed from `sales/`
- The three VO classes and their three test classes.
- `sales/note/domain/exception/InvalidSalesNoteValueException.java` **stays** — it still
  belongs to the sales-note VOs that remain local (`DocumentCurrency`, `DocumentDates`,
  `NoteNumber`, `References`, `BillingSeries`, `SalesCustomer`, …).

### Refactored in `sales/`
Import updates only, in:
`sales/note/domain/entities/SalesNote.java`,
`sales/note/domain/valueobjects/DocumentCurrency.java`,
`sales/note/domain/valueobjects/DocumentObservations.java`,
plus the affected tests (`SalesNoteTest`, `DocumentCurrencyTest`, `DocumentObservationsTest`).

The sales-note-specific VOs stay in `sales/` (`DocumentDates`, `References`,
`BillingSeries`, `NoteNumber`, `SalesCustomer`, `Carrier`, `Tracking`, `Weight`,
`VatRate`, `Withholding`, `TaxConfiguration`, `PackageCount`, `ShippingDetails`,
`VatExemption`, `DocumentVatRates`, `NoteReference`).

## Design decisions (owner-resolved)

1. **Package placement.**
   - `fiscal/` — a fiscal year is not a calendar date; keeping it apart from `temporal/`
     avoids implying `Date` semantics.
   - `money/` — `ExchangeRate` joins `Amount` and `Currency`, the money family.
   - `text/` — `ObservationText` is generic free text; a `document/` package would
     re-impose the sales-note scope it is being promoted out of.

2. **Exception strategy.** `shared` keeps its exception next to the VO it guards
   (precedent: `money/InvalidAmountException`, `temporal/InvalidRegistrationDateException`).
   The sales-note exception type is not reusable (its message hardcodes
   *"Invalid sales note"*), so each promoted VO gets a dedicated `DomainException`
   subclass under `shared/domain/exception/DomainException`:
   - `InvalidExerciseException(int value, String reason)`
   - `InvalidExchangeRateException(String fieldName, String value, String reason)` — needs a
     `fieldName` because `forCurrency` can fail on `exchangeRate` **or** on `currency`.
   - `InvalidObservationTextException(String value, String reason)`

3. **Behaviour is preserved verbatim.** The promotion is a relocation, not a redesign:
   - `Exercise` keeps the range `1900..2100` already defined in sales (the brief's
     *"≥ 2000"* is illustrative; the invariant that ships today is 1900–2100).
   - `ExchangeRate` keeps `ONE`, trailing-zero normalisation (canonical scale) and the
     euro-as-reference-currency rule.
   - `ObservationText` keeps rejecting `null`/blank. No trimming and no length cap are
     invented: the generic text VO has no column width of its own, and each ERP column
     carries its own cap. Adding one here would silently change the sales-note contract.

4. **Two-path construction (ADR-007)** is preserved: empty compact constructor (bypass)
   + validated `create(...)` factory. The `ONE` constant and the `forCurrency` factory
   keep their current shape.

## Acceptance criteria
- [x] `shared` compiles and its three new VO tests pass.
- [x] `sales` compiles with the local VO definitions removed and the imports repointed.
- [x] `sales` tests pass — no residual reference to the removed local VOs.
- [x] The sales architecture guard (`ApplicationLayerDependencyTest`) stays green.
- [x] No behaviour change: the promoted VOs accept and reject exactly what they did before.

## Verification
- `./mvnw -pl shared install -DskipTests -q`
- `./mvnw -pl shared test`
- `./mvnw -pl sales test`

## Progress
- [x] Exploration: source of the three VOs, their tests, their consumers, `shared`
      package layout, shared exception precedents, sales architecture guard.
- [x] Implementation.
- [x] Verification.

## Verification evidence

- TDD (RED → GREEN): the three tests were relocated to `shared/` first and observed
  RED at test-compile (`cannot find symbol` for the six missing shared classes); GREEN
  after creating the VOs and their exceptions.
- `./mvnw -pl shared install -DskipTests -q` → BUILD SUCCESS.
- `./mvnw -pl shared test` → BUILD SUCCESS, 789 tests, 0 failures, 0 errors, 0 skipped.
- `./mvnw -pl sales test` → BUILD SUCCESS, 102 tests, 0 failures, 0 errors, 0 skipped
  (sales `ApplicationLayerDependencyTest` 6/6 green).
- Parent spot check (single targeted run):
  `./mvnw -pl shared,sales test -Dtest='ExerciseTest,ExchangeRateTest,ObservationTextTest,ApplicationLayerDependencyTest' -DfailIfNoSpecifiedTests=false`
  → BUILD SUCCESS. `shared`: ExerciseTest 3, ExchangeRateTest 15, ObservationTextTest 3,
  shared guard 1 — 22 tests, 0 failures. `sales`: guard 6 tests, 0 failures.
- Structural readback: `sales` no longer contains `Exercise`, `ExchangeRate` or
  `ObservationText` in `sales/note/domain/valueobjects/`, and no source references
  `com.digalco.erp.sales.note.domain.valueobjects.{Exercise,ExchangeRate,ObservationText}`.
  The 18 sales-note-specific VOs remain in place.

## Deviations

- `sales/.../DocumentCurrencyTest` — the two exchange-rate rejection assertions now expect
  `InvalidExchangeRateException` instead of `InvalidSalesNoteValueException`. The rejection
  still fires and the message still names `exchangeRate`; only the exception **type** moved
  with the VO. No assertion was weakened or removed.

## Follow-up (not blocking)

- `gentle-ai review assess` returns `high_risk` / `unassessable` because the change sits in
  the working tree with untracked files and requires an explicit untracked-scope declaration.
  Per the session's explicit anti-loop instruction, the native review lifecycle was **not**
  started; the candidate carries no receipt yet. The change is uncommitted (no git commands
  were run, by instruction), so the review boundary can be established when the owner
  commits the work unit.

## Next step
Owner reviews the diff and commits the work unit. The native review can then run against
the committed range.
