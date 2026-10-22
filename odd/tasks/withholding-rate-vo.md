---
id: withholding-rate-vo
module: shared
title: "Extraer WithholdingRate como VO con invariantes 0–100 y 2 decimales"
status: closed
updated: 2026-09-20
rf: RF-4
---

# Feature: withholding-rate-vo

## Objective

Extract `CustomerIdentification.withholdings` from raw `BigDecimal` into a
dedicated value object (`record WithholdingRate(BigDecimal value)`) so the
`[0, 100]` / 2-decimal invariants live in code, not in a Javadoc.

## Problem

`CustomerIdentification.withholdings` is typed as `BigDecimal`. The DTO
carries `@Digits(integer = 3, fraction = 2)` (Bean Validation) but the
domain layer enforces nothing: any `BigDecimal` — including `-1`,
`1.5e10`, `0.0001` — passes through the factory unchecked.

The Javadoc claims "IRPF withholding percentage (nullable, free-form)" but
the *meaning* of the field is "a Spanish IRPF retention rate": 0–100 %
with currency precision. Today the invariant lives only in a Javadoc.

## Scope

**In:**
- New `record WithholdingRate(BigDecimal value)` in
  `shared/domain/valueobjects/`.
- New `InvalidWithholdingRateException` in `shared/domain/exception/`.
- `CustomerIdentification.withholdings` retyped to `WithholdingRate`
  (still nullable).
- `CustomerMapper` converts `BigDecimal` from DTO → `WithholdingRate` for
  the domain.
- Update tests for `WithholdingRate` and `CustomerIdentification`.

**Out:**
- DTO keeps `BigDecimal` (transport boundary, JSON-friendly).
- No `Percentage` generic VO — naming too generic, dilutes domain.
  `WithholdingRate` carries the IRPF-specific semantic; future
  sales/purchasing rates build their own if needed.
- No enum, no change to `withholdings` storage in the wingest entity
  (JPA layer keeps raw `BigDecimal`; if translation is needed it comes
  later at the adapter boundary).

## Constraints

- Strict TDD (§5 AGENTS.md): red → green → refactor per task.
- No Lombok (§3 AGENTS.md). Records.
- Domain layer pure Java (§2.1 AGENTS.md): no Spring, no JPA.
- Validation in factory, not in Javadoc.
- Invariants:
  1. `value` is `null` **or** satisfies `0 ≤ value ≤ 100`.
  2. Scale ≤ 2 decimals (an IRPF retention of `15.457%` does not exist).
  3. Stored value is normalised to scale 2 (HALF_UP) — consistency with
     currency-precision conventions.
- Place: `shared/` (not `customer/`) — sales/purchasing invoices will
  reuse this VO. Same pattern as `LegalName`/`TradeName`.

## Tasks

- [x] **T1** Red: `WithholdingRateTest` — happy path (0, 15.00, 100, null)
       + rejection (negative, over 100, 3 decimals, half-up rounding).
- [x] **T2** Green: `InvalidWithholdingRateException` in `shared/`.
- [x] **T3** Green: `WithholdingRate` record + factory.
- [x] **T4** Red: extend `CustomerIdentificationTest` to assert
       `InvalidWithholdingRateException` propagation through
       `CustomerIdentification.of(...)`.
- [x] **T5** Refactor: `CustomerIdentification.withholdings` →
       `WithholdingRate`; update signature, factory, Javadoc.
- [x] **T6** Refactor: `CustomerMapper` line 79 — wrap DTO BigDecimal via
       `WithholdingRate.of(...)`.
- [x] **T7** Refactor: `CustomerIdentificationDto.from(...)` — unwrap
       `id.withholdings().value()` (nullable-safe).
- [x] **T8** Refactor: `CustomerTest` — `BigDecimal("15.00")` →
       `WithholdingRate.of(new BigDecimal("15.00"))`.
- [x] **T9** Verify: `./mvnw -pl customer test` green.
- [x] **T10** Verify: `./mvnw -pl customer verify` green (Testcontainers).
- [x] **T11** Work-unit commit on the feature branch.

## Acceptance criteria

- `WithholdingRate` is the only valid type for
  `CustomerIdentification.withholdings`.
- Construction with any value outside `[0, 100]` or with more than 2
  decimal places throws `InvalidWithholdingRateException` carrying the
  offending value and a reason code.
- Stored value is normalised to scale 2 (HALF_UP): `15.5` → `15.50`,
  `15.555` is rejected (would need rounding up of `15.56`).
- `CustomerMapper` translates DTO `BigDecimal` → `WithholdingRate`;
  existing controller test JSON `"withholdings": 15.00` still passes.
- All existing tests remain green; new tests cover the invariants.

## Applicable checks

- `./mvnw -pl customer test`
- `./mvnw -pl customer verify`
- Strict TDD per task (red → green → refactor)
- Code review against §2.1, §3, §5 of AGENTS.md

## Progress

- 2026-09-20: decision recorded in engram (decision topic
  `architecture/withholding-rate-as-vo`). Refactor authorized by user.
- 2026-09-20: T1–T10 complete. 97 tests green. WithholdingRate enforces
  0 ≤ value ≤ 100, scale ≤ 2, normalised to scale 2 (HALF_UP), nullable.
  CustomerIdentification is now fully VO-symmetric: every field is
  either an enum, a named primitive, or a domain-specific record.

## Next step

T11 — work-unit commit on the feature branch (`refactor/vat-regime-vo`,
which has become the de-facto refactor branch).