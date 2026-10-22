---
id: customer-entity-others-fields-payment-srp
module: customer
title: "CustomerEntityOthersFields — SRP: move payment-shape fields to CustomerEntityPaymentMethod (Tarea 5 SOLID-DRY)"
status: closed
updated: 2026-10-05
rf: RF-4
---

# CustomerEntityOthersFields — SRP: move payment-shape fields to CustomerEntityPaymentMethod (Tarea 5 SOLID-DRY)

## Goal

`CustomerEntityOthersFields` carries 28 unrelated concerns. Four of those columns
(`CODDIV`, `ENTPAG`, `NOPAGINI1`, `NOPAGFIN1`) belong conceptually to the
**payment shape** that `CustomerEntityPaymentMethod` already models
(`forpag`, `diapag1/2`, `pripag`, `numpag`). Apply the SRP partial cleanup:
move those four columns to the right one.

> Out of scope: dividing the remaining 24 columns into further embeddables
> (Region 4, Region 8, Region 14, etc.). That decomposition is deferred.

## Scope (authorized)

- **Move 4 JPA columns** from `CustomerEntityOthersFields` to
  `CustomerEntityPaymentMethod`:
  - `CODDIV` (`coddiv`, String 3, `@Convert(TrimmedStringConverter.class)`)
  - `ENTPAG` (`entpag`, Integer, precision=3 scale=0)
  - `NOPAGINI1` (`nopagini1`, String 5, `@Convert(TrimmedStringConverter.class)`)
  - `NOPAGFIN1` (`nopagfin1`, String 5, `@Convert(TrimmedStringConverter.class)`)
- **Constructor defaults** move with the fields, on the embeddable that owns them:
  - `coddiv = "   "` (Wingest DDL empty-sentinel for EUR)
  - `entpag = 0`
  - `nopagini1 = ""`
  - `nopagfin1 = ""`
- **`OthersMapper.toEntity`** drops the `w.setCoddiv(...)` line.
- **`PaymentMethodMapper.toEntity`**:
  - gains a `Currency currency` parameter (after `paymentMethod`, before
    `forpagCode`) and writes `coddiv` via `CurrencyColumnTranslator.toColumn(currency)`.
  - writes `entpag` with the rule: `numberOfPayments != null && value > 1`
    → `intervalDays != null ? intervalDays.value() : 0`; else `0`.
  - leaves `nopagini1` / `nopagfin1` at their constructor default (`""`).
- **`CustomerEntityMapper.toEntityPaymentMethod`** passes
  `customer.commercial().currency()` to `PaymentMethodMapper.toEntity`.
- **Tests** migrate: `OthersMapperTest` loses the coddiv block; `PaymentMethodMapperTest`
  gains tests for `coddiv`, `entpag`, `nopagini1` / `nopagfin1`; `CustomerEntityMappingIT`
  and `CustomerEntityMapperTest` update assertions to read from `getPaymentMethod()`.
- **`CustomerEntityMother`** moves 4 default values and 4 `withXxx` setters
  from `othersFields.*` to `paymentMethod.*`.
- **Stale comments** that say "lives in othersFields.coddiv" are updated.

## Constraints

- **`OthersMapper.resolveCoddiv(Currency currency)` MUST stay.** It is
  delegated to by `ColumnResolvers.resolveCoddiv` (production) and
  `CurrencyColumnTranslatorTest` (test). The instruction "Elimina el helper si
  ya no se utiliza en `OthersMapper`" does NOT trigger removal because the
  helper has external consumers. It becomes a thin wrapper around
  `CurrencyColumnTranslator.toColumn(currency)`.
- **`CurrencyColumnTranslator` location stays in `mapper/others/`** for
  minimum blast radius. Only `PaymentMethodMapper` gets a cross-package
  import on it.
- **`ColumnResolvers` is out of scope.** Do not touch it.
- **No new Lombok, no `@Autowired`, no, no domain imports of `jakarta.persistence.*`.**
- **Mirror directory.** `/tmp` is fine for the agent's scratch; never write
  artifacts under `/tmp`. Allowed edit surfaces are listed below.

## ENTPAG rule (single source of truth)

| `numberOfPayments` | `intervalDays` | `entpag` written |
|---|---|---|
| `null` | any | `0` |
| `value() <= 1` | any | `0` |
| `value() > 1` | `null` | `0` |
| `value() > 1` | present | `intervalDays.value()` |

`pripag` keeps its current rule (always `interval = interval != null ? interval.value() : 0`)
— independent of `entpag`. Both columns can legitimately diverge.

## Allowed edit surfaces

```
customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/entity/CustomerEntityOthersFields.java
customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/entity/CustomerEntityPaymentMethod.java
customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/others/OthersMapper.java
customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/payment/PaymentMethodMapper.java
customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/CustomerEntityMapper.java
customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/entity/CustomerEntityMother.java
customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/entity/CustomerEntityMappingIT.java
customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/others/OthersMapperTest.java
customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/payment/PaymentMethodMapperTest.java
customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/CustomerEntityMapperTest.java
customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/commercial/CommercialMapperTest.java
customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/others/CurrencyColumnTranslatorTest.java
odd/tasks/customer-entity-others-fields-payment-srp.md
```

## Acceptance

- [x] `CustomerEntityOthersFields` does NOT declare `coddiv`, `entpag`,
      `nopagini1`, `nopagfin1` (fields, getters, setters).
- [x] `CustomerEntityPaymentMethod` declares all four with the same JPA
      annotations as before, plus constructor defaults.
- [x] `PaymentMethodMapper.toEntity` signature is
      `(entity, paymentMethod, currency, forpagCode)`.
- [x] `OthersMapper.toEntity` does NOT call `setCoddiv`.
- [x] `OthersMapper.resolveCoddiv(Currency)` is preserved (external contract).
- [x] `CustomerEntityMother` exposes `withCoddiv`/`withEntpag`/`withNopagini1`/
      `withNopagfin1` pointing to `paymentMethod.*` keys.
- [x] `./mvnw -pl customer test` — green
- [x] `./mvnw -pl customer verify -Dit.test=CustomerEntityMappingIT` — green
- [x] No state-changing git operations performed (user owns commits).
- [x] **`CurrencyColumnTranslator.toDomain(String)` exists** and is the
      strict inverse of `toColumn` (null/empty/blank → EUR; `002` → USD;
      `003` → GBP; unknown → `InvalidCurrencyException`).
- [x] **`CommercialMapper.toDomain` signature is `(commercial, currency)`**;
      the mapper does NOT touch `CustomerEntityPaymentMethod` (SRP preserved).
- [x] **`CustomerEntityMapper.toDomain` orchestrates the round-trip** —
      it is the only place that crosses the `commercial` ↔ `paymentMethod`
      embeddable boundary and calls `CurrencyColumnTranslator.toDomain` on
      `entity.getPaymentMethod().getCoddiv()`.
- [x] **No `if/else` chains duplicated** of the EUR/USD/GBP ↔ `   `/`002`/`003`
      mapping outside `CurrencyColumnTranslator`.

## Tasks

- [x] **T1** — Edit `CustomerEntityOthersFields.java` — remove 4 fields,
      getters, setters, init lines, stale comment.
- [x] **T2** — Edit `CustomerEntityPaymentMethod.java` — add 4 fields,
      getters, setters, init lines.
- [x] **T3** — Edit `OthersMapper.java` — drop the `w.setCoddiv(...)` line.
      Keep `resolveCoddiv` intact.
- [x] **T4** — Edit `PaymentMethodMapper.java` — new signature, coddiv +
      entpag logic, nopagini1/nopagfin1 left at default.
- [x] **T5** — Edit `CustomerEntityMapper.toEntityPaymentMethod` — pass
      `customer.commercial().currency()` to `PaymentMethodMapper.toEntity`.
- [x] **T6** — Edit `CustomerEntityMother.java` — move 4 defaults and 4
      `withXxx` setters from `othersFields.*` to `paymentMethod.*`.
- [x] **T7** — Edit `OthersMapperTest.java` — drop `@Nested class ToEntityCoddiv`,
      update root `@DisplayName` and the header comment that lists what
      `toEntity` writes.
- [x] **T8** — Edit `PaymentMethodMapperTest.java` — update all 7
      `toEntity(...)` invocations to include `Currency.X`, add imports,
      add new `@Nested` blocks for `ToEntityCoddiv`, `ToEntityEntpag`,
      `ToEntityNopagini1Nopagfin1`.
- [x] **T9** — Edit `CustomerEntityMappingIT.java` — `roundTripsPago` and
      `roundTripsCoddiv` read `getPaymentMethod()` for the 4 columns.
      Update `@DisplayName` and stale comments.
- [x] **T10** — Edit `CustomerEntityMapperTest.java` `seamStampsTsAndWritesAllOthersColumns` —
      add `CustomerEntityMapper.toEntityPaymentMethod(entity, input, FORPAG)` before
      `toEntityOthersFields`, switch the coddiv assertion to `getPaymentMethod()`.
- [x] **T11** — Edit `CommercialMapperTest.java` line 187 — fix the
      "lives in othersFields.coddiv, not commercial" assertion message.
- [x] **T12** — Edit `CurrencyColumnTranslatorTest.java` lines 102-108 —
      fix the wiring-block comment that references `CustomerEntityOthersFields`.
- [x] **T13** — Run `./mvnw -pl customer test` and
      `./mvnw -pl customer verify -Dit.test=CustomerEntityMappingIT`.
      Both green.

## Read path (Tarea 5 extension — closes the coddiv round-trip)

T1..T13 closed the **apply path**: `Customer.commercial().currency()` →
`paymentMethod.coddiv` via `CurrencyColumnTranslator.toColumn`. T14..T17
close the **read path**: `paymentMethod.coddiv` → `Customer.commercial().currency()`
via the strict inverse `CurrencyColumnTranslator.toDomain`. SRP and DRY
invariants are non-negotiable:

- **Single source of truth**: only `CurrencyColumnTranslator` knows the
  Wingest code ↔ Currency mapping. No `if/else` chains inlined in
  `CustomerEntityMapper`, `PaymentMethodMapper`, or `CommercialMapper`.
- **SRP for `CommercialMapper`**: it owns the read of
  `CustomerEntityCommercial`. It does NOT read columns from
  `CustomerEntityPaymentMethod` (another embeddable). The orchestrator
  (`CustomerEntityMapper`) is the only place that crosses embeddable
  boundaries.
- **DRY for the inverse mapping**: `CurrencyColumnTranslator.toDomain(String)`
  is the strict inverse of `CurrencyColumnTranslator.toColumn(Currency)`.
  No parallel helper anywhere else.

### Tasks (T14–T17)

- [x] **T14** — Add `CurrencyColumnTranslator.toDomain(String wingestCode)` —
      strict inverse of `toColumn`. Handles null → EUR (defensivo),
      `""` / `"   "` → EUR (DDL empty-sentinel after trim), `"002"` → USD,
      `"003"` → GBP, unknown → `InvalidCurrencyException`.
- [x] **T15** — Change `CommercialMapper.toDomain(CustomerEntityCommercial)`
      signature to `toDomain(CustomerEntityCommercial, Currency currency)`.
      The currency comes from the orchestrator. `CommercialMapper` does
      NOT touch `CustomerEntityPaymentMethod`.
- [x] **T16** — Wire `CustomerEntityMapper.toDomain` to call
      `CurrencyColumnTranslator.toDomain(entity.getPaymentMethod().getCoddiv())`
      and pass the result to `CommercialMapper.toDomain`. This is the only
      place that crosses the embeddable boundary.
- [x] **T17** — Tests + doc:
      - `CurrencyColumnTranslatorTest.ToDomain` (8 tests: 6 required + round-trip
        identity for canonical codes + canonical-rotation for empty/blank).
      - `CommercialMapperTest`: replace the
        `toDomain_currency_is_hardcoded_to_null` placeholder test with two
        caller-passthrough tests (`EUR` and `USD`). Update all other
        callers to the new `(commercial, currency)` signature.
      - `CustomerEntityMapperTest.ReadPathCoddivRoundTrip` (3 tests:
        `coddiv "002" → USD`, `coddiv "003" → GBP`, `coddiv "   " → EUR`).
      - Update `odd/tasks/customer-entity-others-fields-payment-srp.md` with
        this section.

## Relevant Files (today)

- `customer/src/main/java/.../entity/CustomerEntityOthersFields.java` — loses 4 columns.
- `customer/src/main/java/.../entity/CustomerEntityPaymentMethod.java` — gains 4 columns.
- `customer/src/main/java/.../mapper/others/OthersMapper.java` — drops coddiv write.
- `customer/src/main/java/.../mapper/payment/PaymentMethodMapper.java` — new signature.
- `customer/src/main/java/.../mapper/others/CurrencyColumnTranslator.java` — gains `toDomain`.
- `customer/src/main/java/.../mapper/commercial/CommercialMapper.java` — `toDomain` gains `Currency`.
- `customer/src/main/java/.../mapper/CustomerEntityMapper.java` — passes currency (apply) + orchestrates coddiv→currency (read).
- `customer/src/test/java/.../entity/CustomerEntityMother.java` — moves 4 keys.
- `customer/src/test/java/.../mapper/others/OthersMapperTest.java` — drops coddiv block.
- `customer/src/test/java/.../mapper/payment/PaymentMethodMapperTest.java` — gains 3 blocks.
- `customer/src/test/java/.../mapper/others/CurrencyColumnTranslatorTest.java` — gains `ToDomain` block (8 tests).
- `customer/src/test/java/.../mapper/commercial/CommercialMapperTest.java` — replaces 1 placeholder, updates all callers.
- `customer/src/test/java/.../entity/CustomerEntityMappingIT.java` — updates assertions.
- `customer/src/test/java/.../mapper/CustomerEntityMapperTest.java` — gains `ReadPathCoddivRoundTrip` block (3 tests).

## Status (snapshot)

`completed` — T1..T17 closed. Apply + read paths green; `.test` exits green (548 tests, +12 vs pre-T13).  Read-path closed: `coddiv → commercial.currency()` round-trip verified by 8 unit tests at the translator level + 2 caller-passthrough tests at `CommercialMapper` + 3 orchestrator tests at `CustomerEntityMapper`.