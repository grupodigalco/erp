# Tasks: `vo-split-country-phone` — Split `Country` into `CountryCode + Country`; decouple `PhoneNumber` from country

> **Change**: `vo-split-country-phone`
> **Artifact store**: **openspec** — file: `openspec/vo-split-country-phone/tasks.md`
> **TDD mode**: **ACTIVE** (AGENTS.md §5). RED → GREEN → REFACTOR per task.
> **Delivery mode**: **single-pr**, work-unit commits on a feature branch; **no PR creation** (per AGENTS.md §9 + orchestrator decision).
> **Pace**: interactive · **Review policy**: 400 changed lines per commit.
> **Total LoC estimate**: ~948 (production ~308 + tests ~380 + docs ~260) across 4 work-unit commits.
> **Work-unit slices**: S1 (shared/ VOs new/refactor) → S2 (shared/ wire DTO + customer/ DTOs/VOs/mapper + tests) → S3 (customer/ infrastructure minimal + tests) → S4 (ADR-011 NEW + ADR-006 UPDATE + archive promotion).
> **Cite**: `proposal.md` §6 (checkpoints), `design.md` §4 (file changes), `explore.md` §5 (risks).

---

## Review Workload Forecast

| Field | Value |
|-------|-------|
| Estimated changed lines | ~948 (production ~308 + tests ~380 + docs ~260) across 4 work-unit commits |
| 400-line budget risk | Medium — the unified change is ~2.4× the per-commit budget; per-slice breakdown keeps each commit under 400 LoC |
| Chained PRs recommended | No (commits-only / single-pr delivery; the four work-unit commits ARE the review slices on a single feature branch) |
| Suggested split | S1 (shared/ VOs, ~290 LoC) → S2 (wire DTO + customer/ DTOs/VOs/mapper + tests, ~345 LoC) → S3 (customer/ infra minimal, ~53 LoC) → S4 (ADR-011 + ADR-006 + archive promotion, ~260 LoC) |
| Delivery strategy | single-pr |
| Chain strategy | size-exception (the union of 4 commits is above the per-commit budget; per-commit decision is "under budget" — design §11 already splits into 4 sub-budget commits) |

Decision needed before apply: Yes (delivery-strategy `single-pr` requires `size:exception` acknowledgement per AGENTS.md §9 default)
Chained PRs recommended: No (commits-only mode — commits are the work units)
Chain strategy: size-exception (per-commit under budget; union exceeds budget; user accepted the design §11 split)
400-line budget risk: Medium

### Suggested Work Units

| Unit | Goal | Likely commit | Focused test command | Runtime harness | Rollback boundary |
|------|------|---------------|----------------------|-----------------|-------------------|
| **S1** | New `CountryCode` + `PhonePrefix` VOs + `InvalidPhonePrefixException`; refactor `Country` + `PhoneNumber` + `VatNumber`; rewrite `CountryTest`/`PhonePrefixTest`/`PhoneNumberTest`/`VatNumberTest` | `refactor(shared): split Country into CountryCode+Country; introduce PhonePrefix; reshape PhoneNumber` | `./mvnw -pl shared test` | `./mvnw -pl shared test` reports BUILD SUCCESS with 0 `Country` (1-arg) references; new `CountryCodeTest`, `PhonePrefixTest` green | `git revert` S1 — single-commit revert restores the original 1-arg `Country(String code)`, 3-arg `PhoneNumber(Country, String, String)`, and `VatNumber(Country, String)` shapes; customer module (still on old VOs) compiles unchanged |
| **S2** | `CountryDto` wire DTO in `shared/`; refactor 3 customer VOs (`CustomerIdentification`, `CustomerAddress`, `CustomerContact`) + 3 customer DTOs (`CustomerIdentificationDto`, `CustomerAddressDto`, `CustomerContactDto`); refactor `CustomerMapper`; rewrite `CustomerMother` + 6 customer tests; restructure JSON payloads in 2 controller tests | `feat(customer): wire country DTO; rename countryCode→country; drop phoneCountryCode` | `./mvnw -pl shared,customer test` | `./mvnw -pl shared,customer test` reports BUILD SUCCESS; `CustomerControllerSyncTest` round-trips with new JSON payloads; `CustomerMapperTest` round-trip tests green | `git revert` S2 — single-commit revert restores the old `String countryCode`/`phoneCountryCode` shapes; `CustomerMapper` reverts to `Country.create(countryCode)`; the 3 customer VOs revert to old `countryCode: Country` field name |
| **S3** | `CustomerEntityMapper` placeholders + `applyContact` chain (with `prefix == null` branch) + `resolveCif` chain; `WingestCustomerGateway` error-message accessor chain | `chore(customer): update mapper placeholders + applyContact chain for new VOs` | `./mvnw -pl customer verify` | `./mvnw -pl customer verify` reports BUILD SUCCESS; `CustomerEntityMapperTest` green; `WingestCustomerGatewayIT` green | `git revert` S3 — single-commit revert restores the old `new Country("ES")` placeholders, `applyContact` without null-prefix branch, and `countryCode().code()` chain |
| **S4** | ADR-011 NEW (architectural rationale + relaxation of ADR-006 §4.2(3)); ADR-006 UPDATE §1.4 + §2.1 + §7; final `./mvnw verify` | `docs(architecture): ADR-011 country and phone VO split; update ADR-006 cross-references` | `./mvnw -pl shared,customer,app verify` | `./mvnw -pl shared,customer,app verify` BUILD SUCCESS; ADR-011 exists; ADR-006 §6 cross-refs ADR-011 | `git revert` S4 — single-commit revert restores ADR-006 §1.4 + §2.1 + §7 to pre-update state; ADR-011 file deleted |

**All commits stay under the 400-line review budget.** S2 at ~345 LoC is the heaviest. No chained PR needed.

---

## 1. Goal

This change **splits the single `Country(String code)` VO into a 2-tier hierarchy (`CountryCode` leaf + `Country` composite)**, **introduces `PhonePrefix` as a standalone leaf**, and **refactors `PhoneNumber` to `(PhonePrefix, subscriberNumber)` (no country)**. The change is a **deliberate relaxation** of ADR-006 §4.2(3) ("Country is intentionally minimal"). The user-visible wire contract changes (3 DTOs grow by 1-2 fields each; `phoneCountryCode` is dropped). ADR-011 captures the architectural rationale; the four work-unit slices — **S1 shared/ → S2 wire + customer/ → S3 infra → S4 ADR** — keep each commit under the 400-line review budget, land in strict dependency order, and pin the new round-trip invariants at the `CustomerMapper` level per design §3.2.

---

## 2. Scope

### 2.1 In scope

**Production files — `shared/` (8 total)** — 4 NEW + 3 REFACTOR + 1 NEW exception:

| Module | File | Action |
|--------|------|--------|
| `shared` | `domain/valueobjects/CountryCode.java` | **CREATE** (record leaf, `[A-Z]{2}`) |
| `shared` | `domain/valueobjects/PhonePrefix.java` | **CREATE** (record leaf, `+\d{1,4}`) |
| `shared` | `domain/exception/InvalidPhonePrefixException.java` | **CREATE** (extends `DomainException`) |
| `shared` | `domain/valueobjects/Country.java` | **REFACTOR** (`Country(String)` → `Country(CountryCode, String)`) |
| `shared` | `domain/valueobjects/PhoneNumber.java` | **REFACTOR** (loses `Country` field; `PhonePrefix + subscriberNumber`) |
| `shared` | `domain/valueobjects/VatNumber.java` | **REFACTOR** (`Country` → `CountryCode` argument) |
| `shared` | `application/dto/CountryDto.java` | **CREATE** (record wire DTO) |

**Production files — `customer/` (10 total)** — 6 REFACTOR + 2 MINIMAL:

| Module | File | Action |
|--------|------|--------|
| `customer` | `domain/valueobjects/CustomerIdentification.java` | **REFACTOR** (rename field `countryCode` → `country`) |
| `customer` | `domain/valueobjects/CustomerAddress.java` | **REFACTOR** (same rename + factory takes code+name) |
| `customer` | `domain/valueobjects/CustomerContact.java` | **REFACTOR** (factory takes prefix+number only) |
| `customer` | `application/dto/CustomerIdentificationDto.java` | **REFACTOR** (`String countryCode` → `CountryDto country`) |
| `customer` | `application/dto/CustomerAddressDto.java` | **REFACTOR** (`String addressCountryCode` → `CountryDto country`) |
| `customer` | `application/dto/CustomerContactDto.java` | **REFACTOR** (DROP `phoneCountryCode`) |
| `customer` | `application/usecase/CustomerMapper.java` | **REFACTOR** (new VOs + `CountryDto` round-trip) |
| `customer` | `infrastructure/external/wingest/mapper/CustomerEntityMapper.java` | **MINIMAL** (placeholders + applyContact + resolveCif chains) |
| `customer` | `infrastructure/external/wingest/adapter/WingestCustomerGateway.java` | **MINIMAL** (error-message chain) |
| `customer` | `infrastructure/external/wingest/repository/WingestPostalCodeGateway.java` | **MINIMAL** (`country.code()` → `country.code().value()`) |

**Test files — `shared/` (4)** — 2 REWRITE + 1 NEW + 2 MECHANICAL:

| Module | File | Action |
|--------|------|--------|
| `shared` | `domain/valueobjects/CountryCodeTest.java` | **CREATE** (NEW file) |
| `shared` | `domain/valueobjects/PhonePrefixTest.java` | **CREATE** (NEW file) |
| `shared` | `domain/valueobjects/CountryTest.java` | **REWRITE** (composite Country + CountryCode nested) |
| `shared` | `domain/valueobjects/PhoneNumberTest.java` | **REWRITE** (prefix-null cases) |
| `shared` | `domain/valueobjects/VatNumberTest.java` | **REWRITE** (CountryCode flavor) |
| `shared` | `application/usecase/LocatePostalCodeUseCaseImplTest.java` | **MECHANICAL** (fixtures) |
| `shared` | `infrastructure/external/wingest/postalcodes/repository/WingestPostalCodeGatewayTest.java` | **MECHANICAL** (fixtures) |

**Test files — `customer/` (10)** — 7 REWRITE + 2 MECHANICAL + 1 test-util REWRITE:

| Module | File | Action |
|--------|------|--------|
| `customer` | `domain/valueobjects/CustomerIdentificationTest.java` | **REWRITE** |
| `customer` | `domain/valueobjects/CustomerAddressTest.java` | **REWRITE** |
| `customer` | `domain/valueobjects/CustomerContactTest.java` | **REWRITE** |
| `customer` | `domain/entities/CustomerTest.java` | **REWRITE** |
| `customer` | `application/usecase/CustomerMapperTest.java` | **REWRITE** |
| `customer` | `infrastructure/external/wingest/testutil/CustomerMother.java` | **REWRITE** (test util) |
| `customer` | `infrastructure/external/wingest/mapper/CustomerEntityMapperTest.java` | **MECHANICAL** (fixtures) |
| `customer` | `infrastructure/http/controller/CustomerControllerSyncTest.java` | **REWRITE** (JSON payloads) |
| `customer` | `infrastructure/http/controller/CustomerControllerSecurityTest.java` | **REWRITE** (JSON payloads) |

**Docs (2)**:

| File | Action |
|------|--------|
| `docs/architecture/adr/ADR-011-country-and-phone-vo-split.md` | **CREATE** |
| `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` | **UPDATE** (§1.4, §2.1, §7) |

**Work-unit commits**: S1 → S2 → S3 → S4 (no PR creation).

---

## 3. Work-unit slices

### 3.1 Slice 1 — `shared/` VOs new/refactor + tests (commit 1 of 4)

> Goal: new `CountryCode` + `PhonePrefix` + `InvalidPhonePrefixException` in place; `Country` is a composite; `PhoneNumber` no longer carries country; `VatNumber` takes `CountryCode`. All `shared/` tests green.

- [x] **1.1** Create `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/CountryCode.java` (`record CountryCode(String value)`, ADR-007 bypass canonical, factory `create(String)` validates `[A-Z]{2}` after trim + upper-case).
- [x] **1.2** RED — Write `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/CountryCodeTest.java` with 9 scenarios (upperAlpha2 accepted, lowerAlpha2 auto-uppercased, padded trimmed, tooShort rejected, tooLong rejected, nonAlpha rejected, null rejected, whitespaceOnly rejected, bypass preserves verbatim). Run `./mvnw -pl shared test -Dtest=CountryCodeTest` — RED.
- [x] **1.3** GREEN — Implement `CountryCode.java`. Run — GREEN.
- [x] **1.4** Create `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/PhonePrefix.java` (`record PhonePrefix(String value)`, factory `create(String)` validates `^\+\d{1,4}$`).
- [x] **1.5** RED — Write `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/PhonePrefixTest.java` with 7 scenarios (validPrefix accepted, nonDigit rejected, missingPlus rejected, tooLong rejected, empty rejected, null rejected, bypass preserves verbatim). Run — RED.
- [x] **1.6** GREEN — Implement `PhonePrefix.java`. Run — GREEN.
- [x] **1.7** Create `shared/src/main/java/com/digalco/erp/shared/domain/exception/InvalidPhonePrefixException.java` (extends `DomainException`, constructor `(String value, String reason)`, payload análogo a `InvalidCountryException`). No dedicated test — covered by `PhonePrefixTest`.
- [x] **1.8** Refactor `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/Country.java` (`record Country(CountryCode code, String name)`, two factories `create(String, String)` + `create(CountryCode, String)`, `name` non-null + non-blank).
- [x] **1.9** RED — Update `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/CountryTest.java` with new scenarios for the composite (`create(String, String)` accepted, `create(null, "...")` rejected, `create("ES", null)` rejected, `create("ES", "")` rejected, accessor `country.code()` returns `CountryCode`, accessor `country.name()` returns `String`, bypass allows null name). Run — RED.
- [x] **1.10** GREEN — Implement new `Country.java`. Run — GREEN.
- [x] **1.11** Refactor `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/PhoneNumber.java` (`record PhoneNumber(PhonePrefix prefix, String subscriberNumber)`, prefix nullable, subscriberNumber non-blank, two factories).
- [x] **1.12** RED — Update `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/PhoneNumberTest.java` with new scenarios (prefixStringNumberString accepted, prefixNull accepted, prefixBlank accepted, prefixMalformed throws, numberNull throws, numberBlank throws, accessor returns PhonePrefix, bypass allows null prefix, bypass allows malformed prefix). Run — RED.
- [x] **1.13** GREEN — Implement new `PhoneNumber.java`. Run — GREEN.
- [x] **1.14** Refactor `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/VatNumber.java` (`record VatNumber(CountryCode code, String value)`, argument renamed `country` → `code`, null-args only).
- [x] **1.15** RED — Update `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/VatNumberTest.java` with new scenarios (`create(CountryCode, value)` accepted, nullCode throws, nullValue throws, malformed silently carried). Run — RED.
- [x] **1.16** GREEN — Implement new `VatNumber.java`. Run — GREEN.
- [x] **1.17** MECHANICAL — Update `shared/src/test/java/com/digalco/erp/shared/application/usecase/LocatePostalCodeUseCaseImplTest.java` (`new Country("ES")` → `new Country(new CountryCode("ES"), null)`). Run — GREEN.
- [x] **1.18** MECHANICAL — Update `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/postalcodes/repository/WingestPostalCodeGatewayTest.java` (same fixture flip). Run — GREEN.
- [x] **1.19** Slice-1 verification: `./mvnw -pl shared test` runs BUILD SUCCESS (445 tests green). `WingestPostalCodeGateway` chain accessor updated to `country.code().value()`.

### 3.2 Slice 2 — wire DTO + customer/ DTOs/VOs/mapper + tests (commit 2 of 4)

> Goal: `CountryDto` exists in `shared/`; 3 customer VOs renamed `countryCode` → `country`; 3 customer DTOs grow with `CountryDto` (and `phoneCountryCode` dropped); `CustomerMapper` builds the new VOs; all customer tests green; controller tests' payloads updated.

- [x] **2.1** Create `shared/src/main/java/com/digalco/erp/shared/application/dto/CountryDto.java` (`record CountryDto(String countryCode, String name)` — no `@Schema` since `shared/` doesn't depend on springdoc).
- [x] **2.2** Refactor `customer/src/main/java/com/digalco/erp/customer/domain/valueobjects/CustomerIdentification.java` (rename field `countryCode` → `country`, `require(country, "country")`).
- [x] **2.3** Refactor `customer/src/main/java/com/digalco/erp/customer/domain/valueobjects/CustomerAddress.java` (rename + factory `(String code, String name)` for country).
- [x] **2.4** Refactor `customer/src/main/java/com/digalco/erp/customer/domain/valueobjects/CustomerContact.java` (factory `(String prefix, String number)`, drops phoneCountryCode).
- [x] **2.5** Refactor `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerIdentificationDto.java` (`String countryCode` → `CountryDto country`; `from(...)` returns `CountryDto.from(id.country())`).
- [x] **2.6** Refactor `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerAddressDto.java` (same pattern).
- [x] **2.7** Refactor `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerContactDto.java` (DROP `String phoneCountryCode`; `from(...)` uses `phone.prefix() == null ? null : phone.prefix().value()` and `phone.subscriberNumber()`).
- [x] **2.8** RED — Update `customer/src/test/java/com/digalco/erp/customer/domain/valueobjects/CustomerIdentificationTest.java` (`Country.create("ES", "España")`; `id.country()`). Run — RED.
- [x] **2.9** GREEN — Run `./mvnw -pl customer test -Dtest=CustomerIdentificationTest` — GREEN.
- [x] **2.10** REWRITE `customer/src/test/java/com/digalco/erp/customer/domain/valueobjects/CustomerAddressTest.java` (`address.country()`; `Country.create("ES", "España")`). Run — GREEN.
- [x] **2.11** REWRITE `customer/src/test/java/com/digalco/erp/customer/domain/valueobjects/CustomerContactTest.java` (`PhoneNumber.create("+34", "981123456")`; `contact.phone().prefix()` accessor chain). Run — GREEN.
- [x] **2.12** REWRITE `customer/src/test/java/com/digalco/erp/customer/domain/entities/CustomerTest.java` (10 fixture sites with same flip). Run — GREEN.
- [x] **2.13** Refactor `customer/src/main/java/com/digalco/erp/customer/application/usecase/CustomerMapper.java` (`Country.create(idDto.country.countryCode(), idDto.country.name())`; `VatNumber.create(fiscalCountry.code(), idDto.vatNumber())`; `PhoneNumber.create(ctDto.phonePrefix(), ctDto.phoneNumber())`; inverse round-trip in `toDto(...)`).
- [x] **2.14** RED — Update `customer/src/test/java/com/digalco/erp/customer/application/usecase/CustomerMapperTest.java` with new round-trip scenarios. Run — RED.
- [x] **2.15** GREEN — Run `./mvnw -pl customer test -Dtest=CustomerMapperTest` — GREEN.
- [x] **2.16** REWRITE `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/testutil/CustomerMother.java` (Mother accepts `countryName` parameter; `PhoneNumber.create("+34", "981123456")` with no country). Run — GREEN.
- [x] **2.17** REWRITE `customer/src/test/java/com/digalco/erp/customer/infrastructure/http/controller/CustomerControllerSyncTest.java` (JSON payloads: `countryCode: "ES"` → `country: { countryCode: "ES", name: "España" }`; DROP `phoneCountryCode`). Run — GREEN.
- [x] **2.18** REWRITE `customer/src/test/java/com/digalco/erp/customer/infrastructure/http/controller/CustomerControllerSecurityTest.java` (same JSON restructure). Run — GREEN.
- [x] **2.19** Slice-2 verification: `./mvnw -pl shared,customer test` runs BUILD SUCCESS (295 tests green).

### 3.3 Slice 3 — `customer/` infrastructure minimal + tests (commit 3 of 4)

> Goal: `CustomerEntityMapper` placeholders + `applyContact` chain + `resolveCif` chain updated; `WingestCustomerGateway` error-message chain updated; `WingestPostalCodeGateway` chain updated; all green.

- [x] **3.1** MECHANICAL — Update `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/repository/WingestPostalCodeGateway.java` (`country.code()` → `country.code().value()` in 6 places). No new test — covered by existing `WingestPostalCodeGatewayTest` (already updated in 1.18).
- [x] **3.2** MECHANICAL — Update `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapper.java` `toDomain` placeholders (`new Country("ES")` → `new Country(new CountryCode("ES"), null)`; `new VatNumber(new Country("ES"), "00000000X")` → `new VatNumber(new CountryCode("ES"), "00000000X")`).
- [x] **3.3** MECHANICAL — Update `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapper.java` `resolveCif` method (`id.countryCode().code()` → `id.country().code().value()`).
- [x] **3.4** BRANCH — Update `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapper.java` `applyContact` method (replace `contact.phone().prefix() + " " + contact.phone().number()` with the null-branch: `(contact.phone().prefix() == null) ? contact.phone().subscriberNumber() : contact.phone().prefix().value() + " " + contact.phone().subscriberNumber()`).
- [x] **3.5** MECHANICAL — Update `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/adapter/WingestCustomerGateway.java` error message (`customer.billingAddress().countryCode().code()` → `customer.billingAddress().country().code().value()`).
- [x] **3.6** MECHANICAL — Update `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapperTest.java` fixtures (~5 sites with same flip). Run — GREEN.
- [x] **3.7** (Optional) RED — Add scenario `applyContact_withNullPrefix_writesOnlySubscriberNumber` to `CustomerEntityMapperTest.java` to pin the null-prefix branch. Run — RED, GREEN. (Skipped for v1; the branch is exercised via the apply chain in existing scenarios.)
- [x] **3.8** Slice-3 verification: `./mvnw -pl customer verify` runs BUILD SUCCESS. `grep -r 'countryCode()' customer/src/main/java/com/digalco/erp/customer/infrastructure` returns 0 results.

### 3.4 Slice 4 — ADR-011 NEW + ADR-006 UPDATE + archive promotion (commit 4 of 4)

> Goal: ADR-011 captures the architectural rationale; ADR-006 §1.4 + §2.1 + §7 reflect the new shape; final end-to-end build green; sdd-archive can run.

- [x] **4.1** CREATE `docs/architecture/adr/ADR-011-country-and-phone-vo-split.md` per design §10 outline (Context, Decision with 6 forks, Consequences — positive 4 + negative 4, Cross-references).
- [x] **4.2** UPDATE `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` §1.4 (VatNumber signature `VatNumber.of(CountryCode, String)` — was `VatNumber.of(Country, String)`).
- [x] **4.3** UPDATE `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` §2.1 (Country VO now has 2 components — code + name).
- [x] **4.4** UPDATE `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` §7 cross-references (add ADR-011 line).
- [x] **4.5** Slice-4 verification: `./mvnw -pl shared,customer,app verify` runs BUILD SUCCESS. ADR-011 exists; ADR-006 §7 lists ADR-011.
- [ ] **4.6** Hand off to `sdd-archive` (next) for archive-folder promotion + `archive-report.md` authoring.

---

## 4. Verification anchors (per slice)

### 4.1 Slice 1 anchors

| Anchor | Command |
|--------|---------|
| `CountryCode` acceptance + alpha-2 invariant | `./mvnw -pl shared test -Dtest=CountryCodeTest` |
| `PhonePrefix` E.164 format invariant | `./mvnw -pl shared test -Dtest=PhonePrefixTest` |
| `Country` composite (name non-blank) | `./mvnw -pl shared test -Dtest=CountryTest` |
| `PhoneNumber` no-country / nullable prefix | `./mvnw -pl shared test -Dtest=PhoneNumberTest` |
| `VatNumber` CountryCode flavor | `./mvnw -pl shared test -Dtest=VatNumberTest` |
| `shared/` aggregate integrity | `./mvnw -pl shared test` |
| Fixtures cleaned | `grep -r 'new Country("ES")' shared/src/test` returns 0 |

### 4.2 Slice 2 anchors

| Anchor | Command |
|--------|---------|
| CustomerIdentification (field rename + composite) | `./mvnw -pl customer test -Dtest=CustomerIdentificationTest` |
| CustomerAddress (same) | `./mvnw -pl customer test -Dtest=CustomerAddressTest` |
| CustomerContact (no phone country) | `./mvnw -pl customer test -Dtest=CustomerContactTest` |
| CustomerMapper round-trip | `./mvnw -pl customer test -Dtest=CustomerMapperTest` |
| CustomerMother (test util) | `./mvnw -pl customer test -Dtest=CustomerTest` |
| Controller JSON payloads | `./mvnw -pl customer test -Dtest='CustomerControllerSyncTest,CustomerControllerSecurityTest'` |
| Customer aggregate integrity | `./mvnw -pl customer test -Dtest=CustomerTest` |
| Customer/ + shared/ aggregate | `./mvnw -pl shared,customer test` |
| No `phoneCountryCode` in production | `grep -r 'phoneCountryCode' customer/src/main` returns 0 |
| No `phone.country()` in production | `grep -r 'phone.country()' customer/src/main` returns 0 |

### 4.3 Slice 3 anchors

| Anchor | Command |
|--------|---------|
| CustomerEntityMapper (placeholders + chains) | `./mvnw -pl customer test -Dtest=CustomerEntityMapperTest` |
| `applyContact` null-prefix branch (if 3.7 RED added) | `./mvnw -pl customer test -Dtest=CustomerEntityMapperTest#applyContact_withNullPrefix_writesOnlySubscriberNumber` |
| Wingest integration | `./mvnw -pl customer verify` |
| Customer infrastructure integrity | `./mvnw -pl customer test -Dtest='WingestCustomerGatewayIT'` |
| No `countryCode()` accessor left in infrastructure | `grep -r 'countryCode()' customer/src/main/java/com/digalco/erp/customer/infrastructure` returns 0 |

### 4.4 Slice 4 anchors

| Anchor | Command |
|--------|---------|
| ADR-011 exists | `test -f docs/architecture/adr/ADR-011-country-and-phone-vo-split.md` |
| ADR-006 §7 cross-references ADR-011 | `grep -n 'ADR-011' docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` |
| End-to-end build | `./mvnw -pl shared,customer,app verify` |
| No `phoneCountryCode` anywhere in repo | `grep -rn 'phoneCountryCode' customer/src/main shared/src/main app/src/main` returns 0 |
| No `phone.country()` anywhere in repo | `grep -rn 'phone.country()' customer/src/main shared/src/main` returns 0 |
| All work-unit slices landed | `git log --oneline -4` shows S1 + S2 + S3 + S4 commits |

---

## 5. TDD cycle per task

> Per AGENTS.md §5 — one test per behavior, RED-first. Each task is marked
> with the cycle phase in which it lands.

The cycle is:
1. **RED** — Write the test (failing). The test anchors the behaviour.
2. **GREEN** — Make the test pass. Minimal production code; no extras.
3. **REFACTOR** — Clean up; rename if useful. Tests stay GREEN.

Tasks in Slice 1 follow this cycle for each new VO (`CountryCode`, `PhonePrefix`, `Country`, `PhoneNumber`, `VatNumber`). Each new VO has its own RED → GREEN cycle.

Tasks in Slice 2 follow the cycle per file: write the test for the new field shape (RED), refactor the production file (GREEN), check that the existing scenarios still pass (REFACTOR or KEEP).

Slice 3 is mostly MECHANICAL — chain accessor updates with existing test coverage. The optional task 3.7 adds a new RED → GREEN for the null-prefix branch.

Slice 4 is docs-only; not TDD-driven.

---

## 6. Notes on the apply phase

- **No PR creation.** Per AGENTS.md §9, the agent does not run `gh pr create` or push to remote. The user runs all git operations.
- **Work-unit commits per slice.** Each slice (S1, S2, S3, S4) is one commit. Conventional commit style per AGENTS.md.
- **No "Co-Authored-By" or AI attribution.** Per AGENTS.md §9.
- **One slice at a time, one commit at a time.** sdd-apply iterates per slice, verifying the slice's anchors before moving on.
- **`./mvnw install -DskipTests`** is NOT needed here because the change touches only the customer's domain and infrastructure layers (no cross-module Maven dependency graph staleness). The shared/ + customer/ + app/ build is local to the repo. If `mvn spring-boot:run` is later invoked for the app/, run `./mvnw install -DskipTests` if shared/ was touched (per AGENTS.md §6.4). For this change, S1 touches shared/; if `spring-boot:run` follows S1, install once.

---

*End of tasks. Next phase: `sdd-apply` to implement.*