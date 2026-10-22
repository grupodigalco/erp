---
id: provider-test
module: provider
title: "Añadir el test del agregado Provider con sus invariantes de fábrica"
status: closed
updated: 2026-10-15
rf: RF-5
---

# Feature: provider-aggregate-test

## Objective

Add a unit-test class for the `Provider` aggregate root, mirroring the
existing `CustomerTest` pattern in `customer/`. Today the `Provider`
entity has 4 dependent VOs (`ProviderIdentificationTest`,
`ProviderCommercialTest`, `ProviderTypeTest`, `IsoStatusTest`) and 1
use-case test (`SyncProviderUseCaseImplTest`) but **no aggregate
test** — the contract that `Provider.create(...)` enforces
identification/commercial/paymentMethod/registrationDate as
non-nullable, billingAddress/contact/notes as nullable, and equals-by-code
is implicit.

## Problem

A gap in the test pyramid at the domain kernel means the aggregate's
contract is exercised only indirectly:

- `SyncProviderUseCaseImplTest` exercises the happy path via the
  mapper (DTO → Domain), but if `Provider.create(...)` relaxed its
  non-null guard (e.g., dropped the `paymentMethod` require), no test
  catches it at the aggregate layer.
- The `equals` / `hashCode` contract (by `identification.code()`) has
  no direct pin. The use-case test only happens to assert structural
  equality; the hash semantics are implicit.
- The bypass canonical constructor (Entity → Domain mapper path,
  ADR-007 §3.4) is uncovered.

## Scope

**In:**
- New `ProviderTest.java` under
  `provider/src/test/java/com/digalco/erp/provider/domain/entities/`
  with 5 `@Nested` blocks (16 tests):
  - `FullFactory` (4) — preserves every composite VO + both scalars;
    exposes currency through `commercial().currency()`; null notes are
    accepted when registrationDate is present; `providerType` /
    `isoStatus` are first-class members of commercial.
  - `NullVoRejection` (6) — null `identification` / `commercial` /
    `paymentMethod` / `registrationDate` → `InvalidProviderException(<field>)`;
    null `billingAddress` / `contact` accepted.
  - `EqualityAndAccessors` (4) — equal-by-code; not-equal by different
    code; not equal to null or other types; `toString()` contains the
    key fields.
  - `BypassConstruction` (2) — `new Provider(null, null, ...)` accepts
    null required sub-VOs (bypass canonical constructor, Entity →
    Domain mapper path); preserves verbatim and equality still holds.

**Out:**
- No change to production code. The aggregate already complies with
  the two-path VO construction convention (ADR-007).
- No new fixture / Object Mother — helpers in the test class build
  inner VOs from scratch (mirrors `CustomerTest`'s pattern).

## Constraints

- Mirror `customer/.../domain/entities/CustomerTest.java` style closely
  (same `@Nested` block names, same `assertThat`/`assertThatThrownBy`
  idiom, same `description` rationale).
- No Lombok (§3 AGENTS.md). Records.
- No mocks: the aggregate and its sub-VOs run real (per `tdd-strict`
  §4 — VOs are not external dependencies).
- Behavior-shaped test names (`tdd-strict` §2).
- One test per behavior (`tdd-strict` §3).
- Run `./mvnw -pl provider test -Dtest=ProviderTest` for the targeted
  subset.

## Tasks

- [x] **T1** Hand-write the test file; straight-to-green (aggregate
       already exists, no production change needed).
       `./mvnw -pl provider test -Dtest=ProviderTest`
       → `Tests run: 16, Failures: 0, Errors: 0, Skipped: 0`.
- [x] **T2** Full suite green: `./mvnw -pl provider test` →
       `Tests run: 503, Failures: 0, Errors: 0, Skipped: 0`.
       (Baseline: 479 — gain is 16 ProviderTest + 8 H3 controller tests,
       totalling 503.)
- [x] **T3** Work-unit commit on the feature branch (user owns).

## Acceptance criteria

- 16 tests exist, all green, split across 5 `@Nested` blocks.
- No production code changed.
- The aggregate's `create(...)` invariants are pinned: 4 mandatory
  inner-VOs → `InvalidProviderException(<field>)`; 3 optional
  inner-VOs → null accepted.
- The aggregate's equals / hash semantics are pinned by-code.
- The bypass canonical constructor is pinned (no validation, no
  defaults).

## Applicable checks

- `./mvnw -pl provider test -Dtest=ProviderTest`
- `./mvnw -pl provider test`

## Progress

- 2026-10-15: 16 tests added on `providers_implements`.
  Targeted: `Tests run: 16, Failures: 0, Errors: 0, Skipped: 0`.
  Full provider suite: 503 tests, 0 failures, BUILD SUCCESS.

## Next step

- Work-unit commit on the active feature branch. User owns the
  commit/push decision.

## Reference

- Mirror of
  `customer/src/test/java/com/digalco/erp/customer/domain/entities/CustomerTest.java`.
