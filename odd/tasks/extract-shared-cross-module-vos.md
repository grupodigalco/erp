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

- [ ] **Commit 1 — `feat(shared): add Address VO + test`**
  - [ ] Create `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/address/Address.java` (9-field record + 10-arg `create(...)` factory; **NO** exception, **NO** `require()` for null — delegates to inner VOs).
  - [ ] Create `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/address/AddressTest.java` (port of `ProviderAddressTest.java`; mechanical rename of class + `@DisplayName`; 28 cases preserved).
  - [ ] `./mvnw -pl shared test -Dtest=AddressTest` green.
  - [ ] No consumer of `CustomerAddress` or `ProviderAddress` is touched in this commit.
  - [ ] User inspects diff; explicit commit OK.

- [ ] **Commit 2 — `refactor(customer): migrate to shared Address, remove CustomerAddress`**
  - [ ] Update 5 production files: `Customer.java`, `CustomerAddressDto.java`, `CustomerObsintSerializer.java`, `customer/.../infrastructure/erp/wingest/mapper/address/AddressMapper.java`, `CustomerEntityMapper.java`.
  - [ ] Update 6 test files: `CustomerAddressTest`, `CustomerTest`, `CustomerAddressDtoTest`, `CustomerObsintSerializerTest`, `AddressMapperTest`, `CustomerMother`.
  - [ ] Delete `customer/.../domain/valueobjects/CustomerAddress.java` (also clears the dead `InvalidCustomerException` import).
  - [ ] `./mvnw -pl customer test` green.
  - [ ] User inspects diff; explicit commit OK.

- [ ] **Commit 3 — `refactor(provider): migrate to shared Address, remove ProviderAddress`**
  - [ ] Update `Provider.java` (field type, constructor, getter).
  - [ ] Delete `provider/.../domain/valueobjects/ProviderAddress.java`.
  - [ ] Delete the untracked `provider/.../ProviderAddressTest.java` (its content now lives in `shared/.../AddressTest.java`).
  - [ ] `./mvnw -pl provider test` green.
  - [ ] User inspects diff; explicit commit OK.

### Task 2 — Contact (BLOCKED until Task 1 reviewed)

- [ ] **Commit 4 — `feat(shared): add Contact VO + test`**
  - [ ] Source of truth: existing `customer/.../domain/valueobjects/CustomerContactTest.java` and any provider equivalent.
  - [ ] Same 3-commit pattern (shared / customer / provider).
- [ ] **Commit 5 — `refactor(customer): migrate to shared Contact, remove CustomerContact`**
- [ ] **Commit 6 — `refactor(provider): migrate to shared Contact, remove ProviderContact`**

### Task 3 — PaymentMethod (BLOCKED until Task 2 reviewed)

- [ ] **Commit 7 — `feat(shared): add PaymentMethod VO + test`**
  - [ ] New `InvalidPaymentMethodException` in `shared/domain/exception/`.
  - [ ] Source of truth: existing per-module `PaymentMethod` tests.
- [ ] **Commit 8 — `refactor(customer): migrate to shared PaymentMethod, remove CustomerPaymentMethod`**
- [ ] **Commit 9 — `refactor(provider): migrate to shared PaymentMethod, remove ProviderPaymentMethod`**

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

- 2026-10-13 — branch `extract-shared-cross-module-vos` created from `providers_implements` (commit `0d33ed4`). Task tracking file created. Commit 1 not yet started.
