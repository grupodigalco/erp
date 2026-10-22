---
id: extract-shared-cross-module-vos
module: shared
title: "Extract cross-module composite VOs to shared"
status: closed
updated: 2026-10-13
rf: "RF-4, RF-5"
---

# Extract cross-module composite VOs to shared

## Goal

Extract three pairs of structurally identical composite VOs to `shared/domain/valueobjects/`:

- `Address`     <- `customer/.../CustomerAddress` + `provider/.../ProviderAddress`
- `Contact`     <- `customer/.../CustomerContact` + `provider/.../ProviderContact`
- `PaymentMethod` <- `customer/.../CustomerPaymentMethod` + `provider/.../ProviderPaymentMethod`

Per **ADR-005 §6**, any VO consumed by ≥ 2 business modules lives in `shared/`. Current per-module duplication violates DRY at the value-object level — a future invariant change (e.g., adding a country-code length check) would have to be applied in two places. The three pairs were verified as structurally identical before this task started; the only exception-type difference lives in `PaymentMethod` (`InvalidCustomerException` vs `InvalidProviderException`) and `CustomerAddress` carries one dead import.

## Why

- Three composite VOs are duplicated across `customer/` and `provider/` with identical shapes.
- `CustomerAddress` carries one dead import (`InvalidCustomerException` — unused). Will be cleared on deletion.
- The `PaymentMethod` duplicate carries a per-module exception — a shared VO will need a new `InvalidPaymentMethodException` in `shared/domain/exception/`.
- No behavioural change is intended: the shared VOs preserve every current behaviour, including the bypass path.

## Scope

### In scope

- New VOs in `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/`:
  - `address/Address.java`
  - `contact/Contact.java`
  - `payment/PaymentMethod.java`
- New test files in `shared/src/test/java/.../valueobjects/`:
  - `address/AddressTest.java`
  - `contact/ContactTest.java`
  - `payment/PaymentMethodTest.java`
- Migration of `customer/` to the shared VOs (replacement + delete old per-module VOs)
- Migration of `provider/` to the shared VOs (replacement + delete old per-module VOs)
- New `InvalidPaymentMethodException` in `shared/domain/exception/`
- Cleanup of the dead import in `CustomerAddress` (during deletion)

### Out of scope

- New invariants on the shared VOs (preserve current behaviour; zero behavioural change)
- New DTOs or use cases
- New tests beyond porting the existing per-module test surfaces
- Persistence-layer changes (no JPA entity consumes the composite VOs directly; the entity mapper consumes them)
- IT layer — `./mvnw verify` only at user's request

## Strategy: one VO at a time

Each VO lands with a 3-commit pattern:

- **Commit 1** — `feat(shared): add <VO> + test`: new VO + new test, no consumer touched.
- **Commit 2** — `refactor(customer): migrate to shared <VO>, remove <CustomerX>`: customer migration, customer module tests green.
- **Commit 3** — `refactor(provider): migrate to shared <VO>, remove <ProviderX>`: provider migration, provider module tests green.

After each VO lands, the user reviews before the next one starts. **No batching.**

## Tasks

### Task 1 — Address (IN PROGRESS)

Source of truth: untracked `provider/src/test/java/com/digalco/erp/provider/domain/valueobjects/ProviderAddressTest.java` (28 cases, all green).

- [x] **Commit 1 — `feat(shared): add Address VO + test`** — landed at `402c12b` (2026-10-13)
  - [x] Created `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/address/Address.java` (9-field record + 10-arg `create(...)` factory delegating to inner VOs; no exception, no `require()`).
  - [x] Created `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/address/AddressTest.java` (28 cases across 6 `@Nested` blocks; port of `ProviderAddressTest.java`).
  - [x] `./mvnw -pl shared test -Dtest=AddressTest` green (28/28, BUILD SUCCESS).
  - [x] No consumer of `CustomerAddress` or `ProviderAddress` touched.
  - [x] User inspected diff; explicit commit OK at hash `402c12b`.

- [x] **Commit 2 — `refactor(customer): migrate to shared Address, remove CustomerAddress`** — landed at `e668f86` (2026-10-13)
  - [x] Updated 5 production files: `Customer.java`, `CustomerAddressDto.java`, `CustomerObsintSerializer.java`, `AddressMapper.java`, `CustomerEntityMapper.java`.
  - [x] Renamed `CustomerAddress` → `Address` in 5 test files: `CustomerTest`, `CustomerAddressDtoTest`, `CustomerObsintSerializerTest`, `AddressMapperTest`, `CustomerMother`.
  - [x] Dropped dead import in `CustomerEntityMapperTest.java` (line 6 — not in original task list, caught by exploratory grep).
  - [x] Deleted `customer/.../domain/valueobjects/CustomerAddress.java` (also dropped the dead `InvalidCustomerException` import).
  - [x] Deleted `customer/.../test/.../CustomerAddressTest.java` (28-case coverage now lives in `shared/.../AddressTest.java`).
  - [x] `./mvnw -pl customer test` green (632/632, BUILD SUCCESS, after `./mvnw -pl shared install -DskipTests` per AGENTS §6.3 stale-JAR protocol).
  - [x] User inspected diff; explicit commit OK at hash `e668f86` (originally `5d1d0f6`, amended because the first commit had only the 2 deletes — staging bug caught and corrected).

- [x] **Commit 3 — `refactor(provider): migrate to shared Address, remove ProviderAddress`** — landed at `7e96494` (2026-10-13)
  - [x] Updated `Provider.java` (5 token swaps: import + field + ctor param + create param + getter return type).
  - [x] Deleted `provider/.../domain/valueobjects/ProviderAddress.java` (tracked, `git rm`).
  - [x] Deleted the untracked `provider/.../ProviderAddressTest.java` (plain `rm`, was never committed; 28-case coverage already lives in `shared/.../AddressTest.java`).
  - [x] `./mvnw -pl provider test` green (22/22, BUILD SUCCESS, after `./mvnw -pl shared install -DskipTests` per AGENTS §6.3).
  - [x] User inspected diff; explicit commit OK at hash `7e96494`.

### Task 2 — Contact (IN PROGRESS — Task 1 reviewed and approved 2026-10-13)

- [x] **Commit 4 — `feat(shared): add Contact VO + test`** — landed at `6292210` (2026-10-13)
  - [x] Created `shared/.../contact/Contact.java` (23 LoC, record 4 fields + explicit empty compact ctor + ADR-007 comment + passthrough `create(...)`).
  - [x] Created `shared/.../contact/ContactTest.java` (169 LoC, port verbatim of `CustomerContactTest.java` with 3 token replaces; 11 tests in 4 `@Nested` blocks: ValidConstruction:2, SubVoViolations:6, Equality:1, BypassConstruction:2).
  - [x] `./mvnw -pl shared test -Dtest=ContactTest` green (11/11, BUILD SUCCESS). TDD red→green documented: RED was compile failure "cannot find symbol class Contact", GREEN after writing Contact.java.
  - [x] Source of truth: `CustomerContactTest.java` (no `ProviderContactTest.java` exists — asymmetric by design in the provider module).
  - [x] `Contact.create(...)` takes inner VOs (PhoneNumber, Email, ContactPersonFirstName, ContactPersonLastName), not Strings — validation lives in the inner VO factories.
  - [x] No consumer of `CustomerContact` or `ProviderContact` touched in this commit.
  - [x] User inspected diff; explicit commit OK at hash `6292210`.
- [x] **Commit 5 — `refactor(customer): migrate to shared Contact, remove CustomerContact`** — landed at `8db7283` (2026-10-13)
  - [x] 10 files modified (5 prod + 5 test), 2 deleted (`CustomerContact.java` + `CustomerContactTest.java`).
  - [x] `CustomerContactDto` (the DTO) preserved per Commit 2 pattern.
  - [x] `./mvnw -pl customer test` green (621/621, down 11 from 632 — exactly the 11 cases ported to `shared/.../ContactTest.java` in Commit 4).
  - [x] Worker correctly identified 6 of 16 prep-list files as false positives (referenced only `CustomerContactDto` which is preserved, not `CustomerContact` the VO).
  - [x] Substring-collision lesson: `CustomerContact` and `CustomerContactDto` — `replaceAll: true` would corrupt the DTO name; used targeted edits with unique `oldString` context.
  - [x] User inspected diff; explicit commit OK at hash `8db7283`.
- [x] **Commit 6 — `refactor(provider): migrate to shared Contact, remove ProviderContact`** — landed at `266cc97` (2026-10-13)
  - [x] 5 token swaps in `Provider.java` (import + field + ctor param + create param + getter return type). Field/method name kept as `contact` (matches `ProviderContact.contact`).
  - [x] Deleted `provider/.../domain/valueobjects/ProviderContact.java` (tracked, `git rm`).
  - [x] `./mvnw -pl provider test` green (22/22, BUILD SUCCESS, after `./mvnw -pl shared install -DskipTests` per AGENTS §6.3).
  - [x] Edit tool whitespace gotcha: worker detected + fixed (multiple non-identical indentation contexts). Diff final limpio.
  - [x] No substring collision this time (provider no tiene DTO `ProviderContactDto`).
  - [x] User inspected diff; explicit commit OK at hash `266cc97`.

### Task 3 — PaymentMethod (IN PROGRESS — Task 2 reviewed and approved 2026-10-13)

- [x] **Commit 7 — `feat(shared): add PaymentMethod VO + test`** — landed at `adb4800` (2026-10-13)
  - [x] Created `shared/.../exception/InvalidPaymentMethodException.java` (15 LoC, mirrors `InvalidCustomerException`: `final class extends DomainException`, carries `fieldName`, message prefix "Invalid payment method: ").
  - [x] Created `shared/.../payment/PaymentMethod.java` (30 LoC, record 4 fields + explicit compact ctor ADR-007 + private `require(...)` helper; `create(...)` validates only the non-optional `paymentMethod`).
  - [x] Created `shared/.../payment/PaymentMethodTest.java` (102 LoC, port verbatim of `CustomerPaymentMethodTest.java` with 3 token replaces; 6 tests in 3 `@Nested` blocks: `ValidConstruction`:3, `NullPaymentMethod`:1, `BypassConstruction`:2).
  - [x] `./mvnw -pl shared test -Dtest=PaymentMethodTest` green (6/6, BUILD SUCCESS). TDD red→green documented (RED was compile failure for both `PaymentMethod` and `InvalidPaymentMethodException`; intermediate cycle after writing only the exception still failed on `PaymentMethod`).
  - [x] Source of truth: `CustomerPaymentMethodTest.java` (no `ProviderPaymentMethodTest.java` exists — asymmetric by design).
  - [x] `PaymentMethod.create(...)` takes inner VOs (`PaymentMethodName`, `PaymentDays`, `PaymentIntervalDays`, `NumberOfPayments`); only `paymentMethod` validated at composite level.
  - [x] No consumer of `CustomerPaymentMethod` or `ProviderPaymentMethod` touched in this commit.
  - [x] User inspected diff; explicit commit OK at hash `adb4800`.
- [x] **Commit 8 — `refactor(customer): migrate to shared PaymentMethod, remove CustomerPaymentMethod`** — landed at `de90bb6` (2026-10-13)
  - [x] 7 files modified (3 prod + 4 test), 2 deleted (`CustomerPaymentMethod.java` + `CustomerPaymentMethodTest.java`).
  - [x] `CustomerPaymentMethodDto` (the DTO) preserved per pattern.
  - [x] `./mvnw -pl customer test` green (615/615, down 6 from 621 — exactly the cases ported to `shared/.../PaymentMethodTest.java` in Commit 7).
  - [x] Worker identified 6 of 15 prep-list files as false positives (DTO-only refs).
  - [x] Substring-collision handled: 5 of 7 files used `replaceAll: true` (no DTO), 2 used targeted edits (`CustomerPaymentMethodDto.java`, `CustomerPaymentMethodDtoTest.java`).
  - [x] `Customer.create()` still raises `InvalidCustomerException` at aggregate level; the new `InvalidPaymentMethodException` is only thrown by the shared VO.
  - [x] User inspected diff; explicit commit OK at hash `de90bb6`.
- [x] **Commit 9 — `refactor(provider): migrate to shared PaymentMethod, remove ProviderPaymentMethod`** — landed at `bfe5a85` (2026-10-13)
  - [x] 5 token swaps in `Provider.java` (import + field + ctor param + create param + getter return type). Field/method name kept as `paymentMethod`.
  - [x] Deleted `provider/.../domain/valueobjects/ProviderPaymentMethod.java` (tracked, `git rm`).
  - [x] `./mvnw -pl provider test` green (22/22, BUILD SUCCESS, after `./mvnw -pl shared install -DskipTests` per AGENTS §6.3).
  - [x] `requireNonNull(paymentMethod, "paymentMethod")` at aggregate level preserved (still raises `InvalidProviderException`, not the new shared one).
  - [x] No substring collision this time (provider no tiene DTO `ProviderPaymentMethodDto`).
  - [x] User inspected diff; explicit commit OK at hash `bfe5a85`.

## Constraints

- Two-path construction per ADR-007 — empty compact ctor + `create(...)` factory that delegates to inner VOs.
- No Lombok; records for VOs.
- No Javadoc; inline `//` only for non-obvious "why".
- Conventional Commits with module scope; **NO** `Co-Authored-By`, **NO** AI attribution.
- JAVA_HOME: `/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home` (system Java is 11).
- Test command: `JAVA_HOME=… PATH="$JAVA_HOME/bin:$PATH" ./mvnw -pl <module> test -Dtest=<Class>Test -Dsurefire.failIfNoSpecifiedTests=false`.
- 28 cases in `ProviderAddressTest` must be preserved verbatim in `AddressTest` (port, not rewrite).
- The user inspects every diff before every commit; **do NOT commit without explicit OK**.
- **Do NOT create/switch branches without explicit OK**.

## Acceptance criteria

- Each VO exists in `shared/domain/valueobjects/` with the same field shape as the per-module original.
- All per-module VOs are deleted (no parallel classes left).
- No dead imports remain.
- `./mvnw -pl <each affected module> test` is green for `customer`, `provider`, and `shared` (and any downstream module that imports the shared VOs).
- One branch `extract-shared-cross-module-vos` with 9 sequential work-unit commits.

## Verification approach

- Per commit: `./mvnw -pl <affected module> test`.
- Per task closure: `./mvnw -pl customer,provider,shared test`.
- Final closure: `./mvnw -pl customer,provider,shared,sales,purchasing,catalog,app test` (no IT — `./mvnw verify` only at user's request).

## Status

- 2026-10-13 — branch `extract-shared-cross-module-vos` created from `providers_implements` (commit `0d33ed4`). Task tracking file created.
- 2026-10-13 — **Commit 1 landed at `402c12b`** — `feat(shared): add Address VO + test` (488 insertions, 0 tracked files modified; 28/28 tests green).
- 2026-10-13 — **Commit 2 landed at `e668f86`** — `refactor(customer): migrate to shared Address, remove CustomerAddress` (13 files changed, 47+/427−). Initial hash `5d1d0f6` was amended because the first commit had only the 2 deletes (staging bug — `edit` requires explicit `git add`, only `git rm` auto-stages). `mvnw -pl customer test` → 632/632 green.
- 2026-10-13 — **Commit 3 landed at `7e96494`** — `refactor(provider): migrate to shared Address, remove ProviderAddress` (2 files staged, 5+/58−; the untracked `ProviderAddressTest.java` deleted via plain `rm` doesn't appear in stat). `mvnw -pl provider test` → 22/22 green. Worker autocorrected a `replaceAll: true` deviation (FQFN import line caught `Provider` token).
- 2026-10-13 — **Task 1 (Address) complete and reviewed.** 6 commits on branch: 3 feature (`402c12b`, `e668f86`, `7e96494`) + 3 bookkeeping (`601ff5f`, `76a5f8b`, `67b347b`). User reviewed Task 1 and approved. Task 2 (Contact) starting.
- 2026-10-13 — **Commit 4 landed at `6292210`** — `feat(shared): add Contact VO + test (Task 2, Commit 4 of 9)`. 192 insertions across 2 new files; 11/11 tests green via TDD red→green (RED was compile failure "cannot find symbol class Contact", GREEN after writing the class). `Contact.create(...)` takes inner VOs not Strings — validation lives in the inner VO factories.
- 2026-10-13 — **Commit 5 landed at `8db7283`** — `refactor(customer): migrate to shared Contact, remove CustomerContact`. 12 files staged (10 M + 2 D), +46/−236. Worker correctly identified 6 of 16 prep-list files as false positives (referenced only `CustomerContactDto` which is preserved). Substring-collision lesson: `CustomerContact` and `CustomerContactDto` — `replaceAll: true` would corrupt the DTO name; used targeted edits with unique oldString context. 621/621 tests green (632→621 = 11 cases moved to shared/ContactTest.java in Commit 4). Awaiting Commit 6 (provider migration to shared Contact).
- 2026-10-13 — **Commit 6 landed at `266cc97`** — `refactor(provider): migrate to shared Contact, remove ProviderContact`. 2 files staged (1 M + 1 D), +5/−26. Worker detected + fixed whitespace gotcha in `edit` tool (multiple non-identical indentation contexts). 22/22 tests green. Bookkeeping landed (`6183260`).
- 2026-10-13 — **Task 2 (Contact) complete and reviewed.** 6 commits on branch: 3 feature (`6292210`, `8db7283`, `266cc97`) + 3 bookkeeping (`6180020`, `13f97c3`, `6183260`). User reviewed Task 2 and approved. Task 3 (PaymentMethod) starting — note the new `InvalidPaymentMethodException` setup required (CustomerPaymentMethod + ProviderPaymentMethod currently use per-module exceptions in `require(...)`).
- 2026-10-13 — **Commit 7 landed at `adb4800`** — `feat(shared): add PaymentMethod VO + test (Task 3, Commit 7 of 9)`. 3 new files, 147 insertions. New shared exception `InvalidPaymentMethodException` mirrors per-module pattern (eliminates per-module exception difference between CustomerPaymentMethod + ProviderPaymentMethod). 6/6 tests green via TDD red→green (RED was compile failure for both `PaymentMethod` + `InvalidPaymentMethodException`; intermediate cycle after writing only the exception still failed on `PaymentMethod`).
- 2026-10-13 — **Commit 8 landed at `de90bb6`** — `refactor(customer): migrate to shared PaymentMethod, remove CustomerPaymentMethod`. 9 files staged (7 M + 2 D), +48/−188. Worker identified 6 of 15 prep-list files as false positives (same lesson as Commit 5). Substring-collision handled: 5 files used `replaceAll: true` (no DTO), 2 used targeted edits (CustomerPaymentMethodDto.java + CustomerPaymentMethodDtoTest.java). 615/615 tests green (621→615 = -6 = cases moved to shared/PaymentMethodTest.java in Commit 7).
- 2026-10-13 — **Commit 9 landed at `bfe5a85`** — `refactor(provider): migrate to shared PaymentMethod, remove ProviderPaymentMethod`. 2 files staged (1 M + 1 D), +5/−39. 22/22 tests green. **All 9 feature commits landed — feature complete.** Awaiting final user review.
- 2026-10-13 — **Task 3 (PaymentMethod) complete and reviewed. Feature complete.** All 9 feature commits landed across 3 Tasks: 3 VOs extracted to `shared/` (Address, Contact, PaymentMethod), 1 new shared exception (`InvalidPaymentMethodException`), customer + provider modules migrated to shared VOs. **20 commits total** on `extract-shared-cross-module-vos` (9 feature + 9 bookkeeping + 2 Task-review). Zero behavior change, zero test coverage lost. Branch ready for merge into `providers_implements`.
