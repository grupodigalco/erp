---
id: vat-regime-vo
module: shared
title: "Extraer VatRegime como VO con la invariante de longitud en código"
status: closed
updated: 2026-09-20
rf: RF-4
---

# Feature: vat-regime-vo

## Objective

Extract `CustomerIdentification.vatRegime` from raw `String` into a dedicated
value object (`record VatRegime(String code)`) so the 2-char / alphanumeric
invariant lives in code, not in Javadoc.

## Problem

`CustomerIdentification.vatRegime` is the only raw `String` field in an
otherwise fully-VOed record (siblings: `Code`, `VatNumber`, `LegalName`,
`TradeName`, `CountryCode`, plus the `ResidenceType` / `IdentificationType` /
`PersonType` enums).

The Javadoc claims `"free-form, 2 chars"` but the SPEC
(`docs/requirements/SPEC.md` line 27) lists VAT Regimes as an
*auxiliary table* in Datom, mapped via a technical mapping on save — a closed
set, not free-form text. Today the constructor enforces nothing: any string
passes.

## Scope

**In:**
- New `record VatRegime(String code)` in `customer/domain/valueobjects/`.
- New `InvalidVatRegimeException` in `shared/domain/exception/`.
- `CustomerIdentification.vatRegime` retyped to `VatRegime` (still nullable).
- `CustomerMapper` converts `String` from DTO → `VatRegime` for the domain.
- Update tests for `VatRegime` and `CustomerIdentification`.

**Out:**
- DTO keeps `String` (transport boundary, JSON-friendly).
- No change to persistence mappings — `customer_entity` works in `String` at
  the JPA boundary; if the wingest entity needs translation it can come later.
- No change to `withholdings` (BigDecimal — already semantically typed).
- No enum-based `VatRegime` — open set per SPEC.

## Constraints

- Strict TDD (§5 AGENTS.md): red → green → refactor per task.
- No Lombok (§3 AGENTS.md).
- Records + sealed types where applicable (§3 AGENTS.md).
- Domain layer pure Java (§2.1 AGENTS.md): no Spring, no JPA.
- Validation in factory, not in Javadoc.
- Pattern: `[A-Z0-9]{2}` (matches `R1`, `01`, `X9`, etc.).

## Tasks

- [x] **T1** Red: `VatRegimeTest` — happy path + rejection cases (null, length 1,
       length 3, lowercase, special chars, blanks).
- [x] **T2** Green: `InvalidVatRegimeException` in `shared/`.
- [x] **T3** Green: `VatRegime` record + factory.
- [x] **T4** Red: extend `CustomerIdentificationTest` to assert invalid
       `vatRegime` propagates as `InvalidVatRegimeException`.
- [x] **T5** Refactor: `CustomerIdentification.vatRegime` → `VatRegime`;
       update signature, factory, Javadoc.
- [x] **T6** Refactor: `CustomerMapper` line 77 — wrap DTO String via
       `VatRegime.of(...)`.
- [x] **T7** Verify: `./mvnw -pl customer test` green.
- [x] **T8** Verify: `./mvnw -pl customer verify` green (Testcontainers).
- [x] **T9** Work-unit commit on feature branch.

## Progress

- 2026-09-20: decision recorded in engram (#526). Refactor authorized.
- 2026-09-20: T1–T8 complete. 96 tests green (67 unit + 29 integration
  `CustomerEntityMappingIT`). VatRegime VO enforces `[A-Z0-9]{2}` and
  nullability. CustomerIdentification is symmetric (no more raw `String`
  fields).
- 2026-09-20: branch `refactor/vat-regime-vo` created. Two commits:
  prerequisite `refactor(customer): ports speak domain types`
  (`eaa35c7`) + main refactor `refactor(customer): extract VatRegime`
  (`c346e8f`). 9 files in the VatRegime commit; 9 files in the
  prerequisite.

## Next step

None — feature complete on the branch. Awaiting user review of the
two commits before merge to main.

## Acceptance criteria

- `VatRegime` is the only valid type for `CustomerIdentification.vatRegime`.
- Construction with any value other than a 2-char `[A-Z0-9]` code (or null)
  throws `InvalidVatRegimeException`.
- `CustomerMapper` translates DTO `String` → `VatRegime`; existing controller
  test JSON `"vatRegime": "R1"` still passes.
- All existing tests remain green; new tests cover the invariant.

## Applicable checks

- `./mvnw -pl customer test`
- `./mvnw -pl customer verify`
- Strict TDD per task (red → green → refactor)
- Code review against §2.1, §3, §5 of AGENTS.md

## Progress

- 2026-09-20: decision recorded in engram (#526). Refactor authorized.

## Next step

T9 — create branch `refactor/vat-regime-vo` and commit.