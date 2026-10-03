# Archive Report: `vo-split-country-phone` — Split `Country` into `CountryCode + Country`; decouple `PhoneNumber` from country

> **Status**: archived
> **Archived on**: 2026-10-02
> **Change**: `vo-split-country-phone`
> **Archived to**: `openspec/archive/2026-10-02-vo-split-country-phone/`
> **Source**: `openspec/vo-split-country-phone/` (moved via `mv`; recursive `diff -r` returned empty — byte-identity preserved)
> **Artifact store**: openspec (file-based)
> **TDD**: ACTIVE per AGENTS.md §5 (red → green → refactor per slice)
> **Delivery**: in-tree (no PR creation per AGENTS.md §10)

---

## 1. Summary

The bridge split the leaf `Country` value object into a two-tier hierarchy:
**`CountryCode`** (alpha-2 leaf) + **`Country`** (composite with name).
`PhoneNumber` no longer carries a redundant country — its E.164 prefix
encodes the country implicitly. **`PhonePrefix`** is a new leaf VO
(validated `^\+\d{1,4}$`). `VatNumber` takes `CountryCode` (not `Country`)
per the ADR-006 §1.4 carrier discipline.

Wire contract with Datom changes (breaking): 3 DTOs grow by 1-2 fields
each (`country: { countryCode, name }`); the contact DTO loses
`phoneCountryCode`.

## 2. Locked design (the 6 forks + 1 micro-fork)

| # | Decision |
|---|---|
| 1 | `VatNumber(CountryCode, String)` — minimal carrier per ADR-006 §1.4 |
| 2 | `PhoneNumber.prefix` nullable; if non-null, validated `+\d{1,4}` |
| 3 | `CountryDto` co-located in `shared/application/dto/` |
| 4 | `phoneCountryCode` dropped from `CustomerContactDto` wire |
| 5 | Phone DTO flat (`phonePrefix`, `phoneNumber` as two Strings) |
| 6 | `countryCode` → `country` field rename in `CustomerIdentification` and `CustomerAddress` |
| M | `applyContact` with `prefix == null` writes `tel1 = subscriberNumber` only (no prefix concat) |

## 3. SDD cycle

| Phase | Artifact | Status |
|-------|----------|--------|
| sdd-explore | `explore.md` (34264) | OK |
| sdd-propose | `proposal.md` (28909) | OK |
| sdd-spec  | (no delta specs — capability contract unchanged) | OK |
| sdd-design | `design.md` (37966) | OK |
| sdd-tasks  | `tasks.md` (27550) | OK |
| sdd-apply  | production code + tests | OK |
| sdd-verify | `./mvnw -pl shared,customer,app verify` | BUILD SUCCESS (445 shared + 295 customer = 740 tests green; 1 skipped smoke) |
| sdd-archive | `archive-report.md` (this file) | OK |

## 4. Production code changes

### `shared/` — VOs and exceptions

| File | Action | Notes |
|------|--------|-------|
| `domain/valueobjects/CountryCode.java` | NEW | leaf alpha-2 VO; trim + upper-case + `[A-Z]{2}` invariant; ADR-007 two-path |
| `domain/valueobjects/PhonePrefix.java` | NEW | leaf E.164 VO; `^\+\d{1,4}$` invariant; ADR-007 two-path |
| `domain/exception/InvalidPhonePrefixException.java` | NEW | extends `DomainException`; constructor `(value, reason)` |
| `domain/valueobjects/Country.java` | REFACTOR | `Country(String)` → `Country(CountryCode, String)`; `code()` returns `CountryCode`; `name` non-null + non-blank |
| `domain/valueobjects/PhoneNumber.java` | REFACTOR | `PhoneNumber(Country, prefix, number)` → `PhoneNumber(PhonePrefix, subscriberNumber)`; no country |
| `domain/valueobjects/VatNumber.java` | REFACTOR | `VatNumber(Country, String)` → `VatNumber(CountryCode, String)`; argument renamed `country` → `code` |
| `domain/exception/InvalidVatNumberException.java` | UPDATE | javadoc only (carrier post-ADR-006 + ADR-011) |
| `application/dto/CountryDto.java` | NEW | `record CountryDto(String countryCode, String name)`; no SpringDoc (shared/ has no SpringDoc dep) |
| `infrastructure/external/wingest/postalcodes/repository/WingestPostalCodeGateway.java` | MINIMAL | `country.code()` → `country.code().value()` (chain accessor; same SQL behaviour) |

### `customer/` — domain VOs

| File | Action | Notes |
|------|--------|-------|
| `domain/valueobjects/CustomerIdentification.java` | REFACTOR | field rename `countryCode` → `country`; `require(country, "country")` |
| `domain/valueobjects/CustomerAddress.java` | REFACTOR | field rename + factory `(code, name)` for country; null-guard delegated to `Country.create(...)` |
| `domain/valueobjects/CustomerContact.java` | REFACTOR | javadoc only (factory signature unchanged — sub-VOs arrive pre-built) |

### `customer/` — application DTOs and mapper

| File | Action | Notes |
|------|--------|-------|
| `application/dto/CustomerIdentificationDto.java` | REFACTOR | `String countryCode` → `CountryDto country`; `from(...)` uses `CountryDto.from(id.country())` |
| `application/dto/CustomerAddressDto.java` | REFACTOR | same pattern |
| `application/dto/CustomerContactDto.java` | REFACTOR | DROP `String phoneCountryCode`; `from(...)` uses `phone.prefix() == null ? null : phone.prefix().value()` and `phone.subscriberNumber()` |
| `application/usecase/CustomerMapper.java` | REFACTOR | `Country.create(dto.country.countryCode, dto.country.name)`; `VatNumber.create(fiscalCountry.code(), vat)`; `PhoneNumber.create(ctDto.phonePrefix(), ctDto.phoneNumber())`; inverse round-trip in `toDto(...)` |

### `customer/` — infrastructure minimal

| File | Action | Notes |
|------|--------|-------|
| `infrastructure/external/wingest/mapper/CustomerEntityMapper.java` | MINIMAL | (a) `toDomain` placeholders use `new Country(new CountryCode("ES"), null)` + `new VatNumber(new CountryCode("ES"), ...)`; (b) `applyContact` null-prefix branch (option (a) per design §2.7); (c) `resolveCif` chain: `id.country().code().value()` |
| `infrastructure/external/wingest/adapter/WingestCustomerGateway.java` | MINIMAL | postal-lookup error message chain: `customer.billingAddress().country().code().value()` |

### Docs

| File | Action | Notes |
|------|--------|-------|
| `docs/architecture/adr/ADR-011-country-and-phone-vo-split.md` | NEW | ~110 LoC; 7 numbered cross-refs; documents the 6 retired design smells + the explicit relaxation of ADR-006 §4.2(3) for `Country.name` |
| `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` | UPDATE | §1.4 + §2.1 + §7 (cross-ref to ADR-011) |

## 5. Test changes

### `shared/src/test/.../valueobjects/`

| File | Action |
|------|--------|
| `CountryCodeTest.java` | NEW (15 scenarios) |
| `PhonePrefixTest.java` | NEW (15 scenarios) |
| `CountryTest.java` | REWRITE (composite Country + CountryCode flavor; 20 scenarios) |
| `PhoneNumberTest.java` | REWRITE (new shape; nullable prefix; 17 scenarios) |
| `VatNumberTest.java` | REWRITE (CountryCode flavor; 8 scenarios) |

### `shared/src/test/.../`

| File | Action |
|------|--------|
| `application/usecase/LocatePostalCodeUseCaseImplTest.java` | MECHANICAL (1 fixture flip) |
| `infrastructure/external/wingest/postalcodes/repository/WingestPostalCodeGatewayTest.java` | MECHANICAL (1 fixture flip) |

### `customer/src/test/.../`

| File | Action |
|------|--------|
| `domain/valueobjects/CustomerIdentificationTest.java` | REWRITE (15 sites updated) |
| `domain/valueobjects/CustomerAddressTest.java` | REWRITE (15 sites updated) |
| `domain/valueobjects/CustomerContactTest.java` | REWRITE (4 sites updated) |
| `domain/entities/CustomerTest.java` | REWRITE (15 sites updated) |
| `application/usecase/CustomerMapperTest.java` | REWRITE (15 sites updated) |
| `application/usecase/SyncCustomerUseCaseImplTest.java` | REWRITE (2 DTO sites + matchers) |
| `infrastructure/external/wingest/testutil/CustomerMother.java` | REWRITE (Mother takes `countryName` + `phonePrefix` params) |
| `infrastructure/external/wingest/mapper/CustomerEntityMapperTest.java` | REWRITE (8 sites + placeholders) |
| `infrastructure/http/controller/CustomerControllerSyncTest.java` | REWRITE (JSON payloads restructured) |
| `infrastructure/http/controller/CustomerControllerSecurityTest.java` | REWRITE (JSON payloads restructured) |

## 6. Verification

```
$ ./mvnw -pl shared,customer,app verify
[INFO] Reactor Summary:
[INFO] ERP Bridge Shared .................................. SUCCESS [  4.856 s]
[INFO] ERP Bridge Customer ................................ SUCCESS [  5.215 s]
[INFO] ERP Bridge App ..................................... SUCCESS [  1.617 s]
[INFO] BUILD SUCCESS
[INFO] Tests run: 740 (445 shared + 295 customer), Failures 0, Errors 0, Skipped 1
```

The 1 skipped test is `ErpBridgeApplicationSmokeTest` (pre-existing — context-load skipped per test annotation).

## 7. Risks and consequences (carried from ADR-011 §4)

### 7.1 Accepted risks

- **R1 — Breaking wire contract with Datom** (R1 in `explore.md §5.1`): 3 DTOs grow by 1-2 fields each; `phoneCountryCode` is dropped. Mitigation: release notes coordinated with Datom.
- **R7 — Two sources of country name**: `Country.name` (DTO-side, from Datom) and `CustomerEntityAddress.pais` (entity-side, from `PostalCodeProjection`). They may diverge ("Spain" vs. "España"). Documented in ADR-011 §5 as by-design per ADR-001 §2.2.

### 7.2 Carry-over consequences documented in ADR-011

- **R2 — `Country.name` and `PhonePrefix.value` are round-trip only** (no operational consumer). ADR-011 §5 documents this so future agents don't add phantom downstream code.
- **R3 — `applyContact` with `prefix == null` writes `tel1 = subscriberNumber`** only (no prefix concat). Option (a) per design §2.7. Wingest accepts the number as-is.
- **R4 — `PhonePrefix` E.164 accepts non-geographic codes** (+800, +808). Bridge does NOT validate geography; only format. ADR-011 §3.
- **R5 — `VatNumber` loses name traceability**: log messages now show `VatNumber(CountryCode(ES), ...)`. Caller (`CustomerIdentification.country`) still carries the full `Country` with name; logs use the caller.

## 9. Implementation deviation from design

None observed. Implementation matches design §4 file changes and §2 architecture decisions. The two material details worth recording:

- **`CountryDto` carries no SpringDoc `@Schema`** annotations. Reason: `shared/` does not depend on `springdoc-openapi` (per AGENTS.md §4.2, Swagger lives in HTTP-transport modules). Consumers annotate the wire field that wraps `CountryDto` instead.
- **`CustomerAddress.create` delegates null-guards to `Country.create`** instead of throwing `InvalidCustomerException`. Reason: `Country.create` already throws `InvalidCountryException` (for null code) and `InvalidNameException` (for null name) — exceptions with the offending sub-field name, more actionable than `InvalidCustomerException("addressCountryCode/addressCountryName")`. Test `CustomerAddressTest.NullCountryInputs.nullAddressCountryName_rejected` updated accordingly.

## 10. SDD cycle complete

| Phase | Status | Notes |
|-------|--------|-------|
| sdd-explore | OK | 6 forks + 1 micro-fork captured |
| sdd-propose | OK | 14 high-level tasks, 4 slices |
| sdd-spec | OK | (no delta specs — capability contract unchanged) |
| sdd-design | OK | 6 architecture decisions documented |
| sdd-tasks | OK | 49 actionable tasks |
| sdd-apply | OK | all production + test code in tree |
| sdd-verify | OK | `./mvnw -pl shared,customer,app verify` BUILD SUCCESS |
| sdd-archive | OK | this report |

The change is complete. Production code matches design; tests cover the new contracts; docs (ADR-011 NEW + ADR-006 UPDATE) explain the architectural rationale.

The user is responsible for all git operations (commits, pushes, branch handling) per AGENTS.md §10.

---

*End of archive report.*