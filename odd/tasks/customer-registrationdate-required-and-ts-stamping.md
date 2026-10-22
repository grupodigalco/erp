---
id: customer-registrationdate-required-and-ts-stamping
module: customer
title: "Hacer registrationDate obligatorio y estampar TS en cada guardado"
status: draft
updated: 2026-10-03
rf: RF-4
---

# Feature: customer-registrationdate-required-and-ts-stamping

## Objective

Strengthen the `Customer` aggregate invariant: `registrationDate` is
**mandatory**, not optional. The DTO rejects null at the controller
boundary, the domain VO rejects null at `RegistrationDate.of(...)`, and
`Customer.create(...)` rejects null at the aggregate level. The
read path (`CustomerEntity → Customer`) derives `registrationDate`
from the Wingest `FECALT` column, closing the existing
"future work" gap at `CustomerEntityMapper.toDomain` line 310.

Also make `TS` (Wingest `TS` column) explicit at write time —
`LocalDateTime.now()` stamped by the mapper on every save, matching
the business semantics of "última modificación".

## Problem

1. **DTO**: `CustomerDto.registrationDate` has no `@NotNull`. Datom may
   omit it and the bridge accepts the omission silently — the customer
   then syncs with `null` registrationDate. That breaks the business
   invariant "todo cliente tiene fecha de alta en Datom".

2. **VO**: `RegistrationDate.of(null)` returns `null` instead of
   throwing. The contract advertises "null passes through (field is
   optional)" — explicitly wrong by the new invariant.

3. **Aggregate**: `Customer.create(...)` does not require
   `registrationDate` (comment line 130: "registrationDate and notes
   are nullable scalars"). After the change, only `notes` is nullable.

4. **Read path**: `CustomerEntityMapper.toDomain` line 310 hard-codes
   `null, // registrationDate — derivation from fecalt is future work`.
   The Wingest `FECALT` column carries the value; the mapper ignores
   it. After the change, the read path projects the stored `FECALT`
   into the domain `RegistrationDate` so the read also satisfies the
   new invariant.

5. **TS assignment**: `applyOthersFields` does NOT assign `ts`. It
   keeps the constructor default `LocalDateTime.now()` set at entity
   instantiation time, which is **before** the save call — not "last
   modification at write time". After the change, the mapper stamps
   `ts = LocalDateTime.now()` on every `applyOthersFields` call,
   matching `comts` semantics (audit timestamp refreshed on UPDATE).

## Decision recap

- **`TS` strategy: mapper-stamps `now()` on every save**
  (user choice). Consistent with "interpretation B" (bridge always
  sets explicit values from Java). The entity constructor default
  remains as a NOT NULL safety net but is overwritten by the mapper
  on every save.

- **`RegistrationDate` contract change** — `of(null)` now throws
  `InvalidRegistrationDateException(null, "required")` instead of
  returning `null`. The `bypass` canonical constructor
  (`new RegistrationDate(dateTime)`) still accepts any value
  including `null` (per ADR-007); the strict `of(...)` factory now
  enforces two invariants: not-null AND not-in-the-future.

- **`Customer.create(...)` validates** that `registrationDate !=
  null` and throws `InvalidCustomerException("registrationDate")`
  mirroring the existing pattern for the four composite VOs.

- **Read path derives from `FECALT`** via the bypass canonical
  constructor — preserves the bypass contract (relaxed by design for
  corrupt legacy rows) while satisfying the invariant in practice
  (every Wingest row has `FECALT NOT NULL`).

- **DTO gets `@NotNull`** — defence in depth at the controller
  boundary via Jakarta Bean Validation.

## Scope

**In:**

- `customer/application/dto/CustomerDto.java` — add `@NotNull` on
  `registrationDate`. Update `@Schema(description = ...)` to reflect
  "obligatoria" / required.
- `customer/domain/valueobjects/RegistrationDate.java` — `of(null)`
  throws `InvalidRegistrationDateException(null, "required")`.
  Update Javadoc: field is now required by domain invariant.
- `customer/domain/entities/Customer.java` — add
  `requireNonNull(registrationDate, "registrationDate")` in
  `create(...)`. Update Javadoc on the field and on the `create(...)`
  method.
- `customer/infrastructure/external/wingest/mapper/CustomerEntityMapper.java`:
  - `toDomain` line 310: replace `null` with
    `new RegistrationDate(DateTime.of(others.getFecalt()))` so the
    read path projects the stored FECALT into the domain.
  - `applyOthersFields`: always stamp `w.setTs(LocalDateTime.now())`
    in addition to the existing `fecalt` write.
- `customer/src/test/java/.../domain/valueobjects/RegistrationDateTest.java`:
  - Replace the existing `nullPassthrough` test with
    `of_with_null_input_throws_with_required_reason`.
- `customer/src/test/java/.../domain/entities/CustomerTest.java`:
  - Add `create_without_registrationDate_throws_InvalidCustomerException`.
  - Update the `scalars_nullable` test to assert that ONLY `notes`
    can be null now.
  - Update every `Customer.create(..., null, ..., true)` call to
    supply a valid `RegistrationDate` (helper method
    `validRegistrationDate()`).
  - Bypass tests (`new Customer(..., null, ...)`) stay unchanged —
    bypass still accepts null.
- `customer/src/test/java/.../application/usecase/CustomerMapperTest.java`:
  - Update fixtures that build a Customer via `Customer.create(...)`
    to supply a valid `RegistrationDate`.
- `customer/src/test/java/.../application/usecase/SyncCustomerUseCaseImplTest.java`:
  - Update fixtures similarly.
- `customer/src/test/java/.../infrastructure/external/wingest/mapper/CustomerEntityMapperTest.java`:
  - Add `applyOthersFields_stamps_ts_with_current_instant_on_each_save`.
  - Add `toDomain_derives_registrationDate_from_fecalt_column`.
- `customer/src/test/java/.../infrastructure/external/wingest/entity/CustomerEntityMappingIT.java`:
  - Round-trip test that persists a customer with explicit
    `fecalt`, reads it back, asserts domain `registrationDate` equals
    the persisted FECALT value.

**Out (deferred):**

- No change to `CustomerEntity` column nullability — `FECALT` and
  `TS` remain `nullable = false` in the JPA mirror (matches DDL).
- No change to `comts` strategy — keeps `@UpdateTimestamp`.
- No change to the constructor default of `ts` in the entity —
  kept as NOT NULL safety net (constructor instantiates before the
  mapper runs; without a default the field would be null at entity
  construction).
- No new ADR — this is an invariant tightening + a small mapping
  change. The existing ADR-007 (two-path construction) already
  covers the VO contract change. The existing ADR-009 (truncation)
  does not apply — `FECALT` is a `datetime` with no length cap.

## Constraints

- **Strict TDD**: red → green → refactor per behaviour. One test per
  behaviour, named for the behaviour, mocks only for external deps.
- **No Lombok**. Records, sealed types.
- **VO owns its invariant** (ADR-007): `RegistrationDate.of(...)` is
  the only place that enforces "not null" + "not in future".
  Neither the DTO nor the mapper re-validates the timestamp shape.
- **DTO carries schema only** (vo-construction skill §2):
  `@NotNull` on `registrationDate` is the Datom-shape constraint;
  the format constraint (`@JsonFormat`) already lives on the field.
- **Bypass canonical constructor still accepts null** (ADR-007,
  vo-construction skill §6): read path tolerance for corrupt legacy
  rows.
- **DO NOT COMMIT.** Read-only inspection only; the user owns every
  git state change. Conventional-commit message can be SUGGESTED in
  the reply but never executed.

## Task checklist

- [ ] **T1** — Red: `RegistrationDateTest.of_with_null_input_throws_with_required_reason`.
        Update existing `nullPassthrough` test → rename to
        `of_with_null_input_throws_with_required_reason` and flip
        expectation.
- [ ] **T2** — Green: `RegistrationDate.of(null)` throws
        `InvalidRegistrationDateException(null, "required")`. Run
        `RegistrationDateTest` → green.
- [ ] **T3** — Red: `CustomerTest.create_without_registrationDate_throws_InvalidCustomerException`.
        Update existing `scalars_nullable` test → split into
        `notes_nullable_when_registrationDate_present` (notes can be
        null, registrationDate cannot).
- [ ] **T4** — Green: `Customer.create(...)` adds
        `requireNonNull(registrationDate, "registrationDate")`.
        Update all `Customer.create(..., null, ..., true)` fixtures
        in `CustomerTest`, `CustomerMapperTest`,
        `SyncCustomerUseCaseImplTest` to supply a valid
        `RegistrationDate` (helper `validRegistrationDate()`).
        Bypass `new Customer(..., null, ...)` calls stay.
        Run `./mvnw -pl customer test` → green.
- [ ] **T5** — Red: `CustomerEntityMapperTest.applyOthersFields_stamps_ts_with_current_instant_on_each_save`.
        Two assertions: (a) `ts` after apply equals
        `LocalDateTime.now()` within a tolerance; (b) calling
        `applyOthersFields` twice in succession produces a fresh
        `ts` each time (the second is >= the first).
- [ ] **T6** — Green: `CustomerEntityMapper.applyOthersFields` adds
        `w.setTs(LocalDateTime.now())`. Run the test → green.
- [ ] **T7** — Red: `CustomerEntityMapperTest.toDomain_derives_registrationDate_from_fecalt_column`.
        Build a `CustomerEntity` with `fecalt = LocalDateTime.of(2024, 6, 15, 9, 30)`,
        call `toDomain(entity)`, assert
        `customer.registrationDate().dateTime().value()` equals that.
- [ ] **T8** — Green: `CustomerEntityMapper.toDomain` line 310 —
        replace `null, // registrationDate — derivation from fecalt is future work`
        with
        `new RegistrationDate(DateTime.of(others.getFecalt()))`.
        Run the test → green.
- [ ] **T9** — Red: `CustomerDto` Swagger documentation. Inspect
        `/v3/api-docs` or read the `@Schema` annotation. Assert
        `registrationDate` carries `@NotNull`. (Lightweight test or
        manual smoke.)
- [ ] **T10** — Green: `CustomerDto.registrationDate` carries
        `@NotNull`. Update `@Schema(description = ...)` to make
        required-ness explicit.
- [ ] **T11** — `CustomerEntityMappingIT` round-trip: persist a
        customer with explicit `fecalt`, read back, assert domain
        `registrationDate` matches. (May already be covered by T8 if
        the test path includes `applyOthersFields` round-trip.)
- [ ] **T12** — Final verification:
        `./mvnw -pl customer test` and
        `./mvnw -pl customer verify` (Testcontainers).

## Acceptance criteria

- `RegistrationDate.of(null)` throws
  `InvalidRegistrationDateException` with `reason() == "required"`.
- `Customer.create(...)` throws
  `InvalidCustomerException("registrationDate")` when
  `registrationDate == null`.
- `CustomerDto.registrationDate` carries `@NotNull`.
- `CustomerEntityMapper.applyOthersFields` stamps `ts` with
  `LocalDateTime.now()` on every call (independently of `comts`).
- `CustomerEntityMapper.toDomain` projects `others.getFecalt()`
  into `customer.registrationDate()` via the bypass canonical
  constructor.
- All existing tests remain green except those explicitly updated.
- `./mvnw -pl customer verify` is green.

## Applicable checks (per AGENTS.md §9)

- `./mvnw -pl customer test` after each red → green → refactor cycle.
- `./mvnw -pl customer verify` before declaring done (covers
  Testcontainers + the new IT round-trip).
- `./mvnw -pl shared,customer,app verify` for the regression gate.

## TDD mode

Active. Mode: Strict TDD. Source: `AGENTS.md §5`. Runner: `./mvnw test`.
Per AGENTS.md §5: red → green → refactor, no "I'll write everything
and test later".

## Progress

_Filled in per cycle by the implementing agent._

## Verification evidence

_Filled in per cycle by the implementing agent._

## Suggested work-unit commit message (user executes)

```
feat(customer): make registrationDate mandatory and stamp ts on save
```

## Next step

After landing the feature document, start T1 — first red test for
`RegistrationDate.of(null)`.

## Relevant files

- `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerDto.java` — modify (`@NotNull`)
- `customer/src/main/java/com/digalco/erp/customer/domain/valueobjects/RegistrationDate.java` — modify (`of(null)` throws)
- `customer/src/main/java/com/digalco/erp/customer/domain/entities/Customer.java` — modify (`create(...)` requires registrationDate)
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapper.java` — modify (toDomain derives from fecalt; applyOthersFields stamps ts)
- `customer/src/test/java/com/digalco/erp/customer/domain/valueobjects/RegistrationDateTest.java` — modify
- `customer/src/test/java/com/digalco/erp/customer/domain/entities/CustomerTest.java` — modify
- `customer/src/test/java/com/digalco/erp/customer/application/usecase/CustomerMapperTest.java` — modify
- `customer/src/test/java/com/digalco/erp/customer/application/usecase/SyncCustomerUseCaseImplTest.java` — modify
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapperTest.java` — modify
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/entity/CustomerEntityMappingIT.java` — modify (round-trip)