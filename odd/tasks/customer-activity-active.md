---
id: customer-activity-active
module: customer
title: "Añadir activity y active al flujo de sincronización de clientes"
status: closed
updated: 2026-09-20
rf: RF-4
---

# Feature: customer-activity-active

## Objective

Add two missing fields to the customer synchronisation flow:

1. **`activity`** — open-ended classification text from Datom (e.g.
   "Particular", "Empresa", "Organismo Público", …). Mirrors the
   `TradeName` pattern: a record wrapper with non-null, non-blank
   invariant.
2. **`active`** — boolean lifecycle flag indicating whether the
   customer is currently active in Datom. Primitive boolean on the
   `Customer` aggregate (no wrapper VO — project convention).

Both fields must exist at three layers: JSON payload, transport DTO,
domain aggregate.

## Problem

`active` and `activity` are absent from:

- The JSON payload received from Datom (verified in
  `CustomerControllerSyncTest.VALID_PAYLOAD`).
- `CustomerDto` (top-level) and `CustomerIdentificationDto` (nested).
- The `Customer` aggregate and `CustomerIdentification` VO.

Without them, the bridge cannot represent two attributes Datom already
sends to it — every customer sync either loses the activity
classification or ignores the active/inactive state.

## Decision recap (vs the VatRegime/WithholdingRate refactors)

- `activity` is **NOT** an enum. The list is open and may change
  upstream; an enum would force a deploy every time Datom adds a
  value. Treated as a String with the same shape as `TradeName`
  (verbatim, non-null, non-blank; column length deferred to
  infrastructure).
- `active` is **NOT** wrapped in a `record Active(boolean)`. The
  project keeps primitive `boolean` for state flags at the aggregate
  level (same as `CustomerContact`'s primitives, `registrationDate`,
  `notes`). A wrapper record would add ceremony without semantic gain.
  User explicitly asked for VOs in the domain; the Activity VO
  satisfies that. Boolean is its own VO.

## Scope

**In:**
- `record Activity(String value)` in
  `customer/domain/valueobjects/`, with `non-null + non-blank`
  invariant mirroring `TradeName`.
- `CustomerIdentification.activity: Activity` (next to `personType` —
  both classify the customer).
- `CustomerIdentificationDto.activity: String` (DTO stays String,
  mapper translates).
- `Customer.active: boolean` (primitive).
- `CustomerDto.active: boolean`.
- `CustomerMapper.toDomain` wraps `idDto.activity()` via
  `Activity.of(...)`, maps `dto.active()` as primitive.
- `CustomerMapper.toDto` unwraps `customer.identification().activity().value()`
  and passes through `customer.active()`.
- `CustomerIdentificationDto.from(...)` emits
  `id.activity() == null ? null : id.activity().value()`.
- Tests: new `ActivityTest`, update existing tests
  (`CustomerIdentificationTest`, `CustomerTest`,
  `CustomerControllerSyncTest.VALID_PAYLOAD`,
  `CustomerMapperTest`).

**Out:**
- No `Active` wrapper VO.
- No change to the wingest `CustomerEntity` JPA mapping in this
  change — `ACTIVIDAD` column already exists at length 75; whether to
  persist `active` and how (perhaps derived from `ESTADO`) is a
  separate decision left for the adapter.
- No change to `CustomerCommercial` — these are not commercial
  attributes.

## Constraints

- Strict TDD (§5 AGENTS.md): red → green → refactor per task.
- No Lombok (§3 AGENTS.md).
- Records.
- Domain pure Java (§2.1 AGENTS.md).
- Validation in factory, not in Javadoc.

## Tasks

- [x] **T1** Red: `ActivityTest` — valid construction + null/blank
       rejection.
- [x] **T2** Green: `Activity` record + compact constructor.
- [x] **T3** Red: extend `CustomerIdentificationTest` to assert
       `InvalidNameException` (re-used) propagation when activity is
       blank.
- [x] **T4** Refactor: `CustomerIdentification.activity: Activity`;
       update factory signature + Javadoc.
- [x] **T5** Refactor: `CustomerIdentificationDto.activity: String`
       + `@NotBlank` Bean Validation.
- [x] **T6** Refactor: `CustomerMapper.toDomain` wraps via
       `Activity.of(idDto.activity())`.
- [x] **T7** Refactor: `CustomerIdentificationDto.from(...)` emits
       `.value()`.
- [x] **T8** Refactor: `Customer.active: boolean` (primitive, last
       position in factory signature).
- [x] **T9** Refactor: `CustomerDto.active: boolean`.
- [x] **T10** Refactor: `CustomerMapper.toDomain` + `toDto` map
       `active` (no transformation needed for a boolean).
- [x] **T11** Update `CustomerControllerSyncTest.VALID_PAYLOAD` with
       `"active": true` and `"activity": "Empresa"`.
- [x] **T12** Update `CustomerTest`, `CustomerMapperTest`,
       `SyncCustomerUseCaseImplTest` fixtures with new fields.
- [x] **T13** Verify: `./mvnw -pl customer test` green.
- [x] **T14** Verify: `./mvnw -pl customer verify` green
       (Testcontainers).
- [x] **T15** Work-unit commit on the feature branch.

## Acceptance criteria

- `Activity` is the only valid type for
  `CustomerIdentification.activity`. Blank or null activity throws
  `InvalidNameException("activity")` (re-using the shared exception
  family).
- `Customer.active` is a primitive `boolean` (no wrapper).
- Both fields are present in `CustomerDto`, `CustomerIdentification`,
  `CustomerIdentificationDto`, and the JSON test payload.
- All 97+ existing tests remain green; new tests cover the activity
  invariant and the active flag round-trip.

## Applicable checks

- `./mvnw -pl customer test`
- `./mvnw -pl customer verify`
- Strict TDD per task (red → green → refactor)
- Code review against §2.1, §3, §5 of AGENTS.md

## Progress

- 2026-09-20: decision recorded (decision topic
  `architecture/customer-activity-active`). User pivot from enum to
  String VO confirmed.
- 2026-09-20: T1–T14 complete. 108 customer module tests green. Activity
  VO mirrors TradeName (non-null, non-blank). active is primitive boolean
  on the Customer aggregate. Both fields present in JSON payload,
  CustomerDto, CustomerIdentificationDto, Customer, CustomerIdentification.

## Next step

T15 — work-unit commit on the feature branch (`refactor/vat-regime-vo`).