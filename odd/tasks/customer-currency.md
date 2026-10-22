---
id: customer-currency
module: customer
title: "Añadir la Currency del cliente hasta la columna CODDIV de Wingest"
status: draft
updated: 2026-10-03
rf: RF-4
---

# Feature: customer-currency

## Objective

Add a `Currency` attribute to the customer synchronisation flow so the
bridge carries the customer's invoicing currency from Datom down to the
Wingest column `CODDIV`.

Closed set of three ISO 4217 codes per the spec:

| Domain (`Currency`) | Wingest (`CODDIV`, `char(3)`) |
|---|---|
| `EUR` | `'   '` (three spaces — DDL default, sentinel for "base currency") |
| `GBP` | `'003'` |
| `USD` | `'002'` |

`Currency` lives at three layers: JSON payload, transport DTO, domain
aggregate. The Wingest code (`'   '` / `'002'` / `'003'`) lives ONLY in
the entity mapper — the VO is ERP-agnostic per ADR-002 §5 (Clean
Architecture).

## Problem

The bridge currently has no notion of currency. A British customer
invoiced in GBP and an American customer invoiced in USD both land in
Wingest's `CODDIV` with the DDL default (empty string, which Wingest
interprets as EUR). The `CODDIV` column already exists in Wingest's
`clientes` table (`char(3)`, default `''`) and is currently listed as
**non-mapped** in `customer/docs/customer-entity-non-mapped-columns.md`
§3 Región 12.

The fix wires `Currency` end-to-end and removes `CODDIV` from the
non-mapped list.

## Key decision — why EUR → `'   '` (three spaces)

Wingest's `CODDIV char(3)` defaults to `''`, which is stored as three
spaces (the standard SQL Server `char(N)` empty representation). The
ERP interprets this empty value as "the base currency" — typically EUR
in Spain. The two non-EUR currencies have explicit codes:

- `'002'` → USD
- `'003'` → GBP

This mapping is **Wingest-specific**, not a domain invariant. The VO
`Currency` therefore carries only the ISO code (`EUR`, `GBP`, `USD`);
the ISO → Wingest-code translation lives in
`CustomerEntityMapper.resolveCoddiv(...)`.

The decision is documented in:

- The Javadoc on `CustomerEntityMapper.resolveCoddiv(...)` (the mapping
  helper) and on `CustomerEntityOthersFields.coddiv` (the JPA mirror).
- The Javadoc on `Currency` (states it's ERP-agnostic).
- `customer/docs/customer-entity-non-mapped-columns.md` §3 Región 12 —
  `CODDIV` is removed from this list and a short note explains the new
  mapping.

## Scope

**In:**

- `enum Currency { EUR, GBP, USD }` in
  `customer/domain/valueobjects/`, with a `fromCode(String)` factory
  (trim + uppercase, throws `InvalidCurrencyException` on null/blank/
  unknown).
- `InvalidCurrencyException extends DomainException` in
  `customer/domain/exception/`.
- `CustomerCommercial.currency: Currency` (next to the other invoicing
  attributes; non-null in `create`, nullable in the canonical
  constructor per ADR-007).
- `CustomerCommercialDto.currency` (DTO carries the enum, mapper
  unwraps).
- `Customer` aggregate: add `currency: Currency` field, expose
  `currency()` accessor, add it to the canonical constructor and to
  `create(...)`.
- `CustomerMapper.toDomain` / `toDto` propagate the currency.
- `CustomerEntityOthersFields.coddiv: String` (new JPA mirror field,
  `CODDIV char(3)`, `@Convert(TrimmedStringConverter)`, default in the
  constructor = `" "`).
- `CustomerEntityMother` adds `withCoddiv(String)` and a default of
  `"   "` (three spaces).
- `CustomerEntityMapper.applyOthersFields` writes `coddiv` from
  `customer.commercial().currency()` via a private
  `resolveCoddiv(Currency)` helper.
- Tests: `CurrencyTest`, updates to `CustomerTest`,
  `CustomerMapperTest`, `CustomerEntityMapperTest`,
  `CustomerEntityMappingIT` (round-trip).
- `customer/docs/customer-entity-non-mapped-columns.md`: remove
  `CODDIV` from §3 Región 12; recount drops from 103 to 102.

**Out (deferred):**

- Read-path reconstruction (`CustomerEntity → Customer` does not read
  `coddiv` back). The current `toDomain` is intentionally minimal; the
  `coddiv` read follows the same pattern as the other placeholder
  reads (`forpag → name`, `codter → groupCode`) when that work is
  picked up.
- ADRs: no new ADR. The decision is operational (mapping table), not
  architectural. ADR-009's truncation policy already covers the
  mapper-as-codec pattern (this is a translation, not a truncation).
- New Swagger `allowableValues` annotation — the enum already
  self-documents via `@Schema(allowableValues = {...})` per AGENTS.md §4.

## Constraints

- **Strict TDD**: red → green → refactor per behaviour. One test per
  behaviour, not per method.
- **No Lombok**. Records for VOs, enums for closed sets.
- **VO does NOT import Spring or JPA.** Pure Java.
- **Entity mapper is the SOLE place** that knows Wingest codes. The
  VO carries only the ISO code.
- **Truncation policy (ADR-009)** applies: `CODDIV` is `char(3)`, the
  resolved code is always exactly 3 chars, so no truncation is needed.
  No `resolveCoddiv(fieldName)` round-trip-cap exposure.
- **DO NOT COMMIT.** Read-only inspection only; the user owns every
  git state change. Conventional-commit messages can be SUGGESTED in
  the reply but never executed.

## Task checklist

- [ ] **T1** — `Currency` enum + `InvalidCurrencyException`. Red:
  `fromCode` test in `CurrencyTest`. Green: implement. (T1.1)
- [ ] **T2** — `CustomerCommercial` carries `currency`. Red: test
  `create(..., currency, ...)` carries the value. Green: update
  record signature + `create(...)`. (T2.1)
- [ ] **T3** — `Customer` aggregate carries `currency`. Red: test
  `customer.currency()` returns the supplied value. Green: update
  canonical constructor + `create(...)`. (T3.1)
- [ ] **T4** — `CustomerCommercialDto.currency` field. Red: `from(...)`
  test unwraps; Swagger annotation test asserts description. Green:
  add field + `from(...)` projection. (T4.1)
- [ ] **T5** — `CustomerMapper` propagates the currency. Red:
  `toDomain(dto)` builds a customer with the currency; `toDto(c)`
  emits the currency. Green: update both directions. (T5.1, T5.2)
- [ ] **T6** — `CustomerEntityOthersFields.coddiv`. Red: JPA-mapping
  IT round-trip. Green: add `@Column` field, constructor init, setter,
  getter. Add `withCoddiv(...)` and default in `CustomerEntityMother`.
  (T6.1)
- [ ] **T7** — `CustomerEntityMapper.resolveCoddiv` + `applyOthersFields`
  writes `coddiv`. Red: `applyOthersFields` test that `toEntity` writes
  `'   '` for EUR, `'002'` for USD, `'003'` for GBP. Green: add the
  helper + call from `applyOthersFields`. (T7.1)
- [ ] **T8** — `CustomerEntityMappingIT` round-trip for `coddiv`.
  Red: persist with USD, read back. Green. (T8.1)
- [ ] **T9** — `customer/docs/customer-entity-non-mapped-columns.md`
  §3 Región 12: remove `coddiv`; update the §3 count from "103" to
  "102". (T9.1)
- [ ] **T10** — Final verification:
  `./mvnw -pl customer verify` and
  `./mvnw -pl shared,customer,app verify`. (T10.1)

## Acceptance criteria

- [ ] `./mvnw -pl customer verify` is green.
- [ ] `./mvnw -pl shared,customer,app verify` is green (regression
  suite — same 417 + 198 + 1 baseline as before).
- [ ] No `Currency` literal appears outside `Currency.java`,
  `CustomerEntityMapper.resolveCoddiv(...)`, and the test fixtures.
- [ ] No `coddiv` literal appears outside
  `CustomerEntityOthersFields.java`, `CustomerEntityMapper.java`,
  `CustomerEntityMother.java`, `CustomerEntityMappingIT.java`, and the
  doc.
- [ ] `coddiv` is removed from
  `customer/docs/customer-entity-non-mapped-columns.md` §3 Región 12.
- [ ] Swagger schema for `currency` includes `allowableValues`
  `{EUR, GBP, USD}` and an `example` value.

## Applicable checks (per AGENTS.md §9)

- `./mvnw -pl customer test` after each cycle.
- `./mvnw -pl customer verify` before declaring done (covers
  Testcontainers + the new IT).
- `./mvnw -pl shared,customer,app verify` for the regression gate.

## TDD mode

Active. Mode: Strict TDD. Source: `AGENTS.md §5`. Runner: `./mvnw test`.
Per AGENTS.md §5: red → green → refactor, no "I'll write everything
and test later".

## Progress

_Filled in per cycle by the implementing agent._

## Verification evidence

_Filled in per cycle by the implementing agent._

## Next step

After landing the feature document, begin T1 — `Currency` enum red
test.

## Relevant files

- `customer/src/main/java/com/digalco/erp/customer/domain/valueobjects/Currency.java` — new
- `customer/src/main/java/com/digalco/erp/customer/domain/exception/InvalidCurrencyException.java` — new
- `customer/src/main/java/com/digalco/erp/customer/domain/valueobjects/CustomerCommercial.java` — modify (add `currency`)
- `customer/src/main/java/com/digalco/erp/customer/domain/entities/Customer.java` — modify (add `currency` to constructor + `create`)
- `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerCommercialDto.java` — modify (add `currency` + `@Schema`)
- `customer/src/main/java/com/digalco/erp/customer/application/usecase/CustomerMapper.java` — modify (`toDomain` + `toDto`)
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/entity/CustomerEntityOthersFields.java` — modify (add `coddiv`)
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapper.java` — modify (`resolveCoddiv` + `applyOthersFields`)
- `customer/src/test/java/com/digalco/erp/customer/domain/valueobjects/CurrencyTest.java` — new
- `customer/src/test/java/com/digalco/erp/customer/domain/entities/CustomerTest.java` — modify
- `customer/src/test/java/com/digalco/erp/customer/application/usecase/CustomerMapperTest.java` — modify
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/testutil/CustomerMother.java` — modify (currency default)
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/entity/CustomerEntityMother.java` — modify (add `withCoddiv` + default)
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapperTest.java` — modify (coddiv mapping)
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/entity/CustomerEntityMappingIT.java` — modify (round-trip)
- `customer/docs/customer-entity-non-mapped-columns.md` — modify (§3 Región 12)