---
id: registration-date-vo
module: shared
title: "registration-date-vo (layered)"
status: closed
updated: 2026-09-20
rf: RF-4
---

# Feature: registration-date-vo (layered)

## Objective

Replace the raw `LocalDateTime` field `Customer.registrationDate` with a
layered VO design:

- **Layer 1 (shared/)**: generic `Date` and `DateTime` records — wrap
  `java.time.LocalDate` / `LocalDateTime` with a canonical format
  (`dd-MM-yyyy` / `dd-MM-yyyy HH:mm:ss`) and parse/render helpers.
  Reusable by any module that needs a timestamp with the project's
  format convention.
- **Layer 2 (customer/)**: domain-specific `RegistrationDate` record
  — wraps `DateTime` and enforces the only domain invariant: the
  registration timestamp is **not in the future**.

## Problem

`Customer.registrationDate: LocalDateTime` is unchecked. The Javadoc
calls it a "registration timestamp" but the constructor accepts any
`LocalDateTime` — including `2099-01-01T00:00:00`. The "a registration
cannot happen tomorrow" invariant lives only in a Javadoc.

Additionally, the canonical format `dd-MM-yyyy HH:mm:ss` lives in
`@JsonFormat(pattern = "dd-MM-yyyy HH:mm:ss")` on the DTO. Changing the
format requires editing the DTO annotation (and re-checking every test
JSON). Single point of change is the wrong place.

## Decision recap

- **Two layers, not one**: a generic primitive `DateTime` (in shared/)
  + a domain VO `RegistrationDate` (in customer/) that adds the
  validation rule. Better than a single VO because:
  1. `DateTime` is reusable by any module (sales' `OrderDate`,
     purchasing' `DeliveryDate`) without re-implementing the format.
  2. Format centralisation happens at the shared layer — DTOs
     reference `DateTime.FORMAT` directly.
  3. Validation lives in the customer-specific VO, not in the
     generic one.
- **Minimum methods NOW, future methods documented in Javadoc**:
  each class ships with 4 methods (of/value, of/String, today()/now(),
  formatted()). Methods like `plusDays`, `minusDays`, `sum`,
  `isBefore`, `isAfter` are NOT implemented — added in their own commit
  when the first use case arrives (YAGNI).
- **`RegistrationDate` validates against `LocalDateTime.now()`**, NOT
  against `DateTime.now()` — keeps the dependency one-way
  (customer → JDK, not customer → shared → JDK).

## Scope

**In:**
- `shared/domain/valueobjects/Date.java` — `record Date(LocalDate value)`.
- `shared/domain/valueobjects/DateTime.java` — `record DateTime(LocalDateTime value)`.
- `shared/domain/exception/InvalidRegistrationDateException.java` —
  companion exception with reason code.
- `customer/domain/valueobjects/RegistrationDate.java` — `record
  RegistrationDate(DateTime dateTime)` with `not in future` check.
- `Customer.registrationDate: RegistrationDate`.
- `CustomerDto.registrationDate: LocalDateTime` with
  `@JsonFormat(pattern = DateTime.FORMAT)` (single source of truth).
- `CustomerMapper.toDomain` wraps via `RegistrationDate.of(DateTime.of(...))`.
- `CustomerMapper.toDto` unwraps via `.dateTime().value()`.
- Tests: `DateTest`, `DateTimeTest`, `RegistrationDateTest`.
- Update fixtures in `CustomerTest`, `CustomerMapperTest`,
  `SyncCustomerUseCaseImplTest`.

**Out:**
- No `plusDays`, `minusDays`, `sum`, `isBefore`, `isAfter` (YAGNI).
- No change to `notes` or `active` — different refactors if requested.
- No change to wingest `CustomerEntity` mapping — column-level mapping
  of registrationDate is a separate concern.

## Constraints

- Strict TDD (§5 AGENTS.md): red → green → refactor per task.
- No Lombok (§3 AGENTS.md).
- Records.
- Domain pure Java (§2.1 AGENTS.md).
- Validation in factory, not in Javadoc.
- `Date.FORMAT = "dd-MM-yyyy"`, `DateTime.FORMAT = "dd-MM-yyyy HH:mm:ss"`.

## Tasks

- [x] **T1** Red: `DateTest` — wrap LocalDate, null passthrough,
       parse from format, formatted, today, equality.
- [x] **T2** Green: `Date` record + 4 methods.
- [x] **T3** Red: `DateTimeTest` — wrap LocalDateTime, null
       passthrough, parse from format, formatted, now, equality.
- [x] **T4** Green: `DateTime` record + 4 methods.
- [x] **T5** Red: `RegistrationDateTest` — valid past/boundary,
       null, future rejected.
- [x] **T6** Green: `InvalidRegistrationDateException`.
- [x] **T7** Green: `RegistrationDate` record + factory.
- [x] **T8** Refactor: `Customer.registrationDate: RegistrationDate`.
- [x] **T9** Refactor: `CustomerDto.registrationDate` with
       `@JsonFormat(pattern = DateTime.FORMAT)`.
- [x] **T10** Refactor: `CustomerMapper.toDomain` +
       `toDto` translate RegistrationDate ↔ LocalDateTime.
- [x] **T11** Update `CustomerTest`, `CustomerMapperTest`,
       `SyncCustomerUseCaseImplTest` fixtures.
- [x] **T12** Verify: `./mvnw -pl shared test` green.
- [x] **T13** Verify: `./mvnw -pl customer test` green.
- [x] **T14** Verify: `./mvnw -pl customer verify` green
       (Testcontainers).
- [x] **T15** Work-unit commit on the feature branch.

## Acceptance criteria

- `Date` and `DateTime` enforce only their format invariant (parse
  throws on malformed input); no validation on the value itself.
- `RegistrationDate` rejects any `DateTime` strictly in the future.
- All four record types are immutable; factories handle null
  passthrough.
- `DateTime.FORMAT` is the single source of truth for the
  `dd-MM-yyyy HH:mm:ss` pattern; DTO references it directly.
- All existing tests remain green.

## Applicable checks

- `./mvnw -pl shared test`
- `./mvnw -pl customer test`
- `./mvnw -pl customer verify`
- Strict TDD per task (red → green → refactor)

## Progress

- 2026-09-20: decision recorded (decision topic
  `architecture/registration-date-layered-vo`). Two-layer design
  approved by user.
- 2026-09-20: T1–T14 complete. 121 shared tests green, 114 customer
  module tests green (mvn test + mvn verify). Date/DateTime/RegistrationDate
  enforce format + null-passthrough + not-in-future. Customer.registrationDate
  is now RegistrationDate; CustomerDto references DateTime.FORMAT directly
  (single source of truth for the canonical pattern).

## Next step

T15 — work-unit commit on the feature branch (`refactor/vat-regime-vo`).