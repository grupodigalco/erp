# Design: `change_contry_code_to_string` — Make `Country` alpha-2, delete `CountryCode`, force postal-code lookup

> Change: `change_contry_code_to_string` · Capability: **`postal-code-lookup`** (delta)
> Artifact store: **openspec** — file: `openspec/change_contry_code_to_string/design.md`
> TDD mode: **ACTIVE** (AGENTS.md §5). Red → green → refactor per slice.
> Delivery: `single-pr` → 4 work-unit commits on a feature branch; **no PR creation**.
> Pace: interactive · Review policy: 400 changed lines per commit.
> Cite: `openspec/change_contry_code_to_string/proposal.md`,
> `openspec/change_contry_code_to_string/specs/postal-code-lookup/spec.md`,
> `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md`.

---

## 1. Architecture overview

The bridge collapses two country types into one (`CountryCode` enum →
`Country` value object), widens the format invariant from alpha-3 to
alpha-2, and makes the postal-code lookup a **mandatory step** inside
`SyncCustomerUseCase`. The architectural rationale and the precedent
correction against the archived `wingest_postal_codes` change live in
**ADR-006** (`docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md`).
This design freezes the implementation shape so `sdd-tasks` can split
into four work-unit commits without reopening the contract. The
user-visible wire contract (DTOs, Swagger annotations, HTTP codes) is
unchanged; only the domain types and the use-case orchestration move.
`VatNumber` becomes a pure `(Country, String)` carrier, `InvalidVatNumberException`
loses its `(country, value)` payload, and every customer sync that
resolves a `(country, postal-code)` pair in Wingest now ends in 200;
every sync that does not ends in 422 with the country code in the
message instead of the previous 500 for any country outside `{ES, PT}`.

```
                ┌─────────────────────────────────────────────┐
                │  shared/domain (pure POJOs)                  │
                │  Country(code) [A-Z]{2}    ← alpha-3 → 2    │
                │  CountryCode        DELETED                   │
                │  VatNumber(Country, String) ← carrier        │
                │  InvalidVatNumberException ← null-args marker│
                └─────────────────────────────────────────────┘
                                  ▲
                                  │ depends on
                ┌─────────────────────────────────────────────┐
                │  shared/application (use cases + ports)     │
                │  LocatePostalCodeUseCase  (unchanged)        │
                │  PostalCodeError          (unchanged)        │
                └─────────────────────────────────────────────┘
                                  ▲
                                  │ depends on
                ┌─────────────────────────────────────────────┐
                │  customer/application/usecase (Spring-free) │
                │  SyncCustomerUseCaseImpl ← +new step 2.5    │
                │  CustomerMapper         ← CountryCode→Country│
                └─────────────────────────────────────────────┘
                                  ▲
                                  │ depends on
                ┌─────────────────────────────────────────────┐
                │  customer/infrastructure (Spring wiring)    │
                │  CustomerConfiguration.syncCustomerUseCase  │
                │    (repository, locatePostalCodeUseCase)     │
                │  CustomerController      (UNCHANGED — 422)   │
                └─────────────────────────────────────────────┘
```

---

## 2. Layer-by-layer changes

### 2.1 `shared/domain/valueobjects/` — VOs and exceptions

| File | Action | Edit (concrete) | Test |
|------|--------|------------------|------|
| `Country.java` | **MODIFY** | Drop the `[A-Z0-9]{3}` regex; flip to `[A-Z]{2}` (letters only). Rewrite the Javadoc: *"ISO 3166-1 alpha-2 country code value object. Numeric and three-letter codes are not accepted."* Drop the `{@link CountryCode}` cross-reference. `LENGTH` constant → `2`. The `InvalidCountryException` message constant is updated by the existing constructor's `reason` parameter — no change to the exception class itself. | `CountryTest` (heavy rewrite; see §5) |
| `CountryCode.java` | **DELETE** | The enum `{ES, PT}` is gone. The `import com.digalco.erp.shared.domain.valueobjects.CountryCode;` lines cascade to the customer module (see §2.4). | (no dedicated test; removed from every test that referenced it) |
| `VatNumber.java` | **MODIFY** | `record VatNumber(CountryCode, String)` → `record VatNumber(Country, String)`. Delete `PATTERNS` (`EnumMap<CountryCode, Pattern>`) and the static initializer. Replace `of(CountryCode, String)` with `of(Country, String)` that null-guards both args and returns `new VatNumber(country, value)` — no regex check. Update the Javadoc: drop the "Country-specific tax identifier" framing; replace with *"Carrier for an opaque VAT string scoped to a `Country`. The bridge performs no format validation (per ADR-006 §3.2)."* | `VatNumberTest` (Spanish/Portugal nested classes deleted; null-args tests preserved; `malformed_silentlyCarried` added — see §5) |
| `InvalidVatNumberException.java` | **MODIFY** | Drop the `country` and `value` fields and their getters. The exception becomes a no-args `DomainException` subclass. Update the Javadoc: *"Thrown by `VatNumber.of(...)` only when either the country or the value is null. The exception carries no payload; the diagnostic message identifies the offending input."* | `DomainExceptionTest` (`carries_countryAndValue` assertions rewritten; the `is-a-DomainException` invariant stays). |

### 2.2 `shared/infrastructure/external/projection/` — reference-data projection (javadoc only)

| File | Action | Edit | Test |
|------|--------|------|------|
| `PostalCodeProjection.java` | **MODIFY** | One javadoc line in the `@param countryCode` block: *"ISO 3166-1 alpha-3 country code"* → *"ISO 3166-1 alpha-2 country code"*. The field is `String` (not `Country`) — the projection is a database row mirror per ADR-005. No behavioural change. | (no test; javadoc-only) |

### 2.3 `shared/infrastructure/external/wingest/entity/` — adapter entity (length stays 3, semantics change)

| File | Action | Edit | Test |
|------|--------|------|------|
| `PostalCodesEntity.java` | **NO CHANGE** to the `@Column(name = "CODPAIS", length = 3, nullable = false)` mapping — the column length is correct; only the value shape inside the cell flipped from alpha-3 to alpha-2 (per R1 closure in `explore.md` §2). The `TrimmedStringConverter` still strips the trailing space on read. | n/a | n/a |

### 2.4 `customer/domain/valueobjects/` — country field-type cascade

| File | Action | Edit | Test |
|------|--------|------|------|
| `CustomerIdentification.java` | **MODIFY** | Field `CountryCode countryCode` → `Country countryCode`. Update the `of(...)` factory parameter type and the compact constructor's `requireNonNull(countryCode, "countryCode")` (the message stays; `Country` is non-null). The Javadoc line *"countryCode — issuing country (fiscal)"* stays (the field name stays). | `CustomerIdentificationTest` (13 `CountryCode.ES` references → `new Country("ES")`; the `InvalidVatNumberException: malformed VAT for ES` test is **deleted** per ADR-006 §3.2 — VAT no longer rejected) |
| `CustomerAddress.java` | **MODIFY** | Field `CountryCode countryCode` → `Country countryCode`. **Behaviour change in `of(...)`:** the `try { CountryCode.valueOf(addressCountryCode.toUpperCase(...)) } catch (IllegalArgumentException) { throw new InvalidCustomerException("addressCountryCode"); }` block is replaced by a single `Country countryCode = new Country(addressCountryCode)` (the compact constructor throws `InvalidCountryException extends DomainException`, which the use-case `catch (DomainException)` already translates to `ValidationError` → 422). The `require(addressCountryCode, "addressCountryCode")` null-guard stays. The `IllegalArgumentException` catch is removed (no IAE can fire under the new path). Update the Javadoc: drop the `IllegalArgumentException` reference. | `CustomerAddressTest` (`unsupportedCountry_wrappedAsInvalidCustomer` and `illegalArgumentException_doesNotLeak` **deleted**; `itAddress_accepted` **added**; 6 `CountryCode` references → `Country`) |

### 2.5 `customer/application/usecase/` — mapper and use case

| File | Action | Edit | Test |
|------|--------|------|------|
| `CustomerMapper.java` | **MODIFY** | Lines 10, 25, 29–30, 55, 56: drop `import com.digalco.erp.shared.domain.valueobjects.CountryCode;`; import `com.digalco.erp.shared.domain.valueobjects.Country;`. Line 55: `CountryCode fiscalCountry = CountryCode.valueOf(idDto.countryCode().toUpperCase(Locale.ROOT));` → `Country fiscalCountry = new Country(idDto.countryCode());`. The `Locale.ROOT` import (`java.util.Locale`) is removed if no other reference. The Javadoc bullets on lines 25, 29–30 flip "CountryCode" → "Country". Line 57: `VatNumber.of(fiscalCountry, idDto.vatNumber())` keeps the same shape — `VatNumber.of(Country, String)` is the new signature. | `CustomerMapperTest` (4 `CountryCode.ES` references → `new Country("ES")`; nested class `CountryCodeUpperCasing` renamed to `CountryUpperCasing`; new test `invalidCountry_returns422_not500` pins the closed-500 path closure) |
| `SyncCustomerUseCaseImpl.java` | **MODIFY** | New constructor parameter `LocatePostalCodeUseCase locatePostalCodeUseCase`. New **step 2.5 — postal-code lookup** between Map (step 2) and Persist (step 3). Builds `Country country = new Country(dto.billingAddress().addressCountryCode())` (the DTO field is `String`; throws `InvalidCountryException` → caught by step-2's `catch (DomainException)` → 422 if malformed), calls `locatePostalCodeUseCase.locate(country, dto.billingAddress().postalCode())`, then matches on the result:<br/>• `Result.Ok(projection)` → continue to step 3 (projection **discarded**; city comes from Datom).<br/>• `Result.Error(PostalCodeError.NotFound)` → `Result.Error(new ErrorSincronizacion.ValidationError("ERP Externo no tiene códigos postales para el país '" + country.code() + "'"))` (canonical wording per §3).<br/>• `Result.Error(PostalCodeError.Validation v)` → `Result.Error(new ErrorSincronizacion.ValidationError(v.message()))` (verbatim).<br/>• Framework exception (`DataAccessException` etc.) → propagate unchecked (documented existing Spring behaviour).<br/>Javadoc block updates from "three steps" to "four steps". | `SyncCustomerUseCaseImplTest` (existing 6 tests keep working; new `@Nested class PostalLookup` with 4 scenarios per §5; existing `invalidVatNumber_becomesValidationError` is **repurposed** to `validVatNumber_carriedSilently` because `VatNumber.of(...)` no longer throws on malformed values; `repository.save` is **never called** in the new validation step) |
| `SyncCustomerUseCase.java` | **UNCHANGED** | The interface signature stays `Result<CustomerDto, ErrorSincronizacion> execute(CustomerDto dto)`. | n/a |

### 2.6 `customer/infrastructure/` — wiring and HTTP transport

| File | Action | Edit | Test |
|------|--------|------|------|
| `CustomerConfiguration.java` | **MODIFY** | The `@Bean` `syncCustomerUseCase` gains a second parameter `LocatePostalCodeUseCase locatePostalCodeUseCase` (see §4 for the proposed signature). The bean is forwarded into `new SyncCustomerUseCaseImpl(repository, locatePostalCodeUseCase)`. `LocatePostalCodeUseCase` is already a `@Bean` in `shared/.../SharedConfiguration.java`, so Spring resolves it from the existing `scanBasePackages = "com.digalco.erp"` in `app/.../ErpBridgeApplication.java`. No new wiring file. | (covered by `CustomerConfigurationSmokeTest` if it exists, otherwise by `./mvnw -pl customer compile` + the new `SyncCustomerUseCaseImplTest` scenarios) |
| `CustomerController.java` | **UNCHANGED** | The existing `toHttpResponse(ErrorSincronizacion)` switch already routes `ErrorSincronizacion.ValidationError v` to HTTP 422 (`validationErrorResponse(v.message())`). The new postal-code 422 lands in the same path. The `@ApiResponse(responseCode = "422", description = "Error de validación de regla de negocio")` annotation covers the new behaviour without modification. | `CustomerControllerSyncTest` (1 NEW end-to-end MockMvc test `itCustomer_postcodeMissing_returns422`) |

### 2.7 Test files (16 affected)

| File | Action | Disposition |
|------|--------|-------------|
| `shared/src/test/.../CountryTest.java` | **MODIFY** (heavy rewrite) | 12+ assertions on alpha-3 → alpha-2. Numeric tests deleted (`808`, `ES1`, `2a4`). Too-short `("ES")` flips from rejection to acceptance; too-long `("ESPA")` stays rejected. Trim tests: `"  ESP  "` → `"  ES  "`. |
| `shared/src/test/.../VatNumberTest.java` | **MODIFY** | Spanish/Portugal `@Nested` regex classes **deleted**; `NullInputs` preserved; new test `esMalformed_silentlyCarried`. |
| `shared/src/test/.../DomainExceptionTest.java` | **MODIFY** | `InvalidVatNumberException` no-payload assertions rewrite the `carries_countryAndValue` test. |
| `shared/src/test/.../infrastructure/external/wingest/entity/PostalCodesEntityMother.java` | **MODIFY** | `defaultFieldValues()` `"XXX"` → `"XX"`; javadoc example flips. |
| `shared/src/test/.../infrastructure/external/wingest/entity/PostalCodesEntityMappingIT.java` | **MODIFY** | 9 `"ESP"` → `"ES"`, 1 `"FRA"` → `"FR"`, JPQL `UPPER('esp')` → `UPPER('es')`. |
| `shared/src/test/.../infrastructure/external/wingest/repository/WingestPostCodeQueryAdapterTest.java` | **MODIFY** | 13 fixtures flipped to alpha-2. |
| `shared/src/test/.../application/usecase/LocatePostalCodeUseCaseImplTest.java` | **MODIFY** | 10 fixtures flipped. |
| `shared/src/test/.../infrastructure/config/SharedConfigurationSmokeTest.java` | **MODIFY** | 1 fixture flipped. |
| `shared/src/test/.../infrastructure/external/wingest/converter/TrimmedStringConverterTest.java` | **MODIFY** | 4 fixtures flipped (converter behaviour unchanged). |
| `shared/src/test/.../infrastructure/external/wingest/mapper/PostalCodesEntityMapperTest.java` | **MODIFY** | 5 fixtures flipped. |
| `customer/src/test/.../domain/valueobjects/CustomerAddressTest.java` | **MODIFY** | 6 `CountryCode` references → `Country`; 2 tests deleted (`unsupportedCountry_wrappedAsInvalidCustomer`, `illegalArgumentException_doesNotLeak`); 1 added (`itAddress_accepted`). |
| `customer/src/test/.../domain/valueobjects/CustomerIdentificationTest.java` | **MODIFY** | 13 references → `Country`; `InvalidVatNumberException: malformed VAT for ES` test deleted. |
| `customer/src/test/.../domain/entities/CustomerTest.java` | **MODIFY** | 11 `CountryCode.ES/PT` → `new Country("ES")` etc. |
| `customer/src/test/.../application/usecase/CustomerMapperTest.java` | **MODIFY** | 4 references flipped; nested class `CountryCodeUpperCasing` renamed to `CountryUpperCasing`; new test `invalidCountry_returns422_not500`. |
| `customer/src/test/.../application/usecase/SyncCustomerUseCaseImplTest.java` | **MODIFY** + new `@Nested class PostalLookup` | Fixtures flipped; `invalidVatNumber_becomesValidationError` repurposed to `validVatNumber_carriedSilently`; 4 new `@Nested PostalLookup` scenarios. |
| `customer/src/test/.../infrastructure/http/controller/CustomerControllerSyncTest.java` | **MODIFY** (1 new test) | `itCustomer_postcodeMissing_returns422` MockMvc scenario. |

---

## 3. Canonical 422 message wording (spec risk resolved)

The spec delta (`openspec/change_contry_code_to_string/specs/postal-code-lookup/spec.md`)
**already locks** the wording across four scenarios:

| Scenario | Wording asserted by spec |
|----------|--------------------------|
| `Postal-code NotFound returns 422 with country in message` (line ~399) | `"ERP Externo no tiene códigos postales para el país 'IT'"` |
| `Italian customer with unresolvable postal code returns 422` (line ~603) | `"ERP Externo no tiene códigos postales para el país 'IT'"` |
| `Postal-code Validation error propagates verbatim` (line ~412) | Inner `PostalCodeError.Validation.message()` is preserved verbatim |
| `Postal-code lookup Ok proceeds to persist` (line ~385) | No error message; `Result.Ok` |

**Decision: confirm the spec wording as canonical.** No new wording is
introduced.

```text
"Caso NotFound:           ERP Externo no tiene códigos postales para el país '<X>'"
"Caso Validation interna:  <mensaje original del PostalCodeError.Validation>"
"Caso Ok:                  (sin mensaje)"
```

The preflight's alternative *"no se puede sincronizar: el ERP Externo no
tiene códigos postales para el país '<code>'"* is **rejected**: it would
require a spec delta and adds zero operational value (the controller
already maps `ErrorSincronizacion.ValidationError` to HTTP 422 with the
message verbatim; a generic prefix would leak the bridge-side wording
into Datom's error UI without giving Datom any new information).

**`<X>` placeholder rule**: the country code in the message is
`country.code()` — the value of the `Country` VO AFTER its compact
constructor trimmed and upper-cased it. So `"es"` → `"ES"`, `" IT "` →
`"IT"`. The use case MUST NOT concatenate the raw DTO field; it MUST
read the value out of the `Country` instance it just constructed.

**Where the wording is asserted (enforcement anchors)**:

1. `SyncCustomerUseCaseImpl.java` step 2.5 — the literal is in source.
2. `SyncCustomerUseCaseImplTest#PostalLookup_notFound_returnsValidationError` —
   assertion `assertThat(((ValidationError) cause).message()).startsWith("ERP Externo no tiene códigos postales para el país")`.
3. `SyncCustomerUseCaseImplTest#PostalLookup_notFound_returnsValidationError` —
   assertion `assertThat(message).contains("'" + country.code() + "'")`.
4. `CustomerControllerSyncTest#itCustomer_postcodeMissing_returns422` —
   MockMvc response body asserts the same wording end-to-end.
5. The `postal-code-lookup` delta spec scenarios (above).

---

## 4. Spring wiring

The new `CustomerConfiguration` `@Bean` signature:

```java
@Configuration
public class CustomerConfiguration {

    @Bean
    public SyncCustomerUseCase syncCustomerUseCase(
            ExternalCustomerRepository repository,
            LocatePostalCodeUseCase locatePostalCodeUseCase) {
        return new SyncCustomerUseCaseImpl(repository, locatePostalCodeUseCase);
    }
}
```

**Verified at design time** (read `shared/src/main/java/com/digalco/erp/shared/infrastructure/config/SharedConfiguration.java`):

- `LocatePostalCodeUseCase` is already a `@Bean` in `SharedConfiguration` (line 32). It is constructor-injected with `ExternalPostalCodeQuery`, which is implemented by `WingestPostCodeQueryAdapter` (`@Component` on the classpath).
- `app/src/main/java/com/digalco/erp/.../ErpBridgeApplication.java` has `scanBasePackages = "com.digalco.erp"` (verified by the `explore.md` §7.4 R4 — *"no additional wiring file needed"*). The cross-module `@Bean` is discoverable from the `app/` context.
- No new `@Configuration` file. No conditional wiring. The `WingestPostCodeQueryAdapter` `@Component` is the only adapter on the classpath today; the deferred `wingest-postal-codes-adapter` change adds `@ConditionalOnProperty(name = "erp.shared.postalCodes.adapter", havingValue = "wingest")` (per ADR-005 §2(c)).

**Constructor injection only** — no `@Autowired` on fields, no
`@Service` on `SyncCustomerUseCaseImpl` (clean-architecture skill
diagnostic 5, per AGENTS.md §2.1).

---

## 5. TDD test plan (RED → GREEN → REFACTOR per test)

> Per AGENTS.md §5 — one test per behavior, RED-first. Each test is
> marked with the cycle phase in which it is written. ~16 affected test
> files; new tests listed with `(NEW)`. Existing tests that continue to
> pass unchanged are listed with `(KEEP)`.

### 5.1 `shared/src/test/.../CountryTest.java` (rewrite)

| Test (current → new) | Phase | Anchor |
|-----------------------|-------|--------|
| `upperAlpha3_accepted` → `upperAlpha2_accepted` (`"ESP"` → `"ES"`) | **RED**: written before `Country` flip | Country format invariant: 2-letter uppercase accepted |
| `mixedCase_autoUppercased` (kept, but with `"es"`/`"ES"`) | **RED** | Country format invariant: lowercase auto-uppercased |
| `padded_trimmed` (kept, but with `"  ES  "`) | **RED** | Country format invariant: trim |
| `numericCode_accepted` (3 cases `"808"`, `"ES1"`, `"2a4"`) → **DELETED** | n/a | Numeric codes no longer accepted (ADR-006 §3.1) |
| `null_rejected` (kept) | **GREEN** (still passes) | null rejection |
| `tooShort_rejected` (currently asserts `"ES"` throws; flips to assert `"PASSES"` accepts `"ES"` and `"ESPA"` throws) | **RED** | Country format invariant: length 2 only |
| `tooLong_rejected` (`"ESPA"`) (kept) | **GREEN** | length 2 only |
| `nonAlphanumeric_rejected` (`"ES!"`, `"E-P"`) (kept; flips to `"ES!"`, `"E!"`) | **RED** | non-letter rejected |
| `whitespaceOnly_rejected` (`"   "`, `"\t"`, `"\n"`) (kept) | **GREEN** | whitespace-only rejected |
| `sameCanonicalForm_equal` (kept, but with `"ES"`) | **GREEN** | record equality across padded forms |
| `(NEW)` `alpha2LowerCase_autoUpperCased` (`"es"` → `"ES"`) | **RED** | lowercase auto-uppercased |

### 5.2 `shared/src/test/.../VatNumberTest.java` (rewrite)

| Test | Phase | Anchor |
|------|-------|--------|
| `@Nested Spain` regex classes (`@Nested Spain` with `validNif_*`, `validCif_*`, `validNie_*`, `invalid_*`) | **DELETED** | No regex to assert |
| `@Nested Portugal` regex classes (`@Nested Portugal` with `validNif_*`, `invalid_*`) | **DELETED** | No regex to assert |
| `NullInputs.nullCountry_throwsInvalidVat` (kept; uses `new Country("ES")`) | **GREEN** | Null country → exception |
| `NullInputs.nullValue_throwsInvalidVat` (kept) | **GREEN** | Null value → exception |
| `Extensibility.countryCode_exposesEsPt` | **DELETED** | `CountryCode` is gone |
| `(NEW)` `malformed_silentlyCarried` — `VatNumber.of(new Country("ES"), "not-a-vat")` → carries silently | **RED** | VatNumber malformed does not throw |

### 5.3 `shared/src/test/.../DomainExceptionTest.java` (rewrite)

| Test | Phase | Anchor |
|------|-------|--------|
| `InvalidVatNumberException is a DomainException` (kept) | **GREEN** | Hierarchy invariant |
| `InvalidVatNumberException carries country and value` | **REFACTOR** → rewritten as `InvalidVatNumberException no longer carries payload` | New exception contract |

### 5.4 `shared/src/test/.../infrastructure/external/wingest/entity/PostalCodesEntityMother.java` (flips)

| Test fixture line | Phase |
|-------------------|-------|
| `defaultFieldValues() d.put("codpais", "XXX")` → `"XX"` | **RED** (so `build()` without overrides yields `codpais="XX"`) |
| javadoc example `withCodpais("ESP")` → `withCodpais("ES")` | **RED** (javadoc compiles after edit; example drives reader) |

### 5.5 `shared/src/test/.../infrastructure/external/wingest/entity/PostalCodesEntityMappingIT.java` (10 scenarios)

| Scenario | Phase | Notes |
|----------|-------|-------|
| `contextBoots` | **GREEN** | unchanged |
| `roundTripsFiveColumns` (now with `"ES"`) | **RED** (against alpha-3 mapping) | Pin round-trip |
| `codposCharIsTrimmedOnRead` | **GREEN** | unchanged |
| `codpaisCharIsTrimmedOnRead` (now with `"ES"`) | **RED** | Pin trim behaviour with alpha-2 |
| `paisVarcharNotTrimmed` | **GREEN** | unchanged |
| `excludedColumnsAbsentFromGeneratedSQL` | **GREEN** | unchanged |
| `caseInsensitiveCountryMatch` (`"WHERE UPPER(p.codpais) = 'ES'"`) | **RED** | JPQL flip |
| `primaryKeyIsCodpos` | **GREEN** | unchanged |
| `prefixQueryFindsEVariant` (now with `"ES"`) | **RED** | Prefix-with-E with alpha-2 |
| `countryOnlyReturnsFirstByOrder` (now with `"ES"`) | **RED** | Country-only with alpha-2 |

### 5.6 `shared/src/test/.../infrastructure/external/wingest/repository/WingestPostCodeQueryAdapterTest.java` (7 scenarios)

| Scenario | Phase | Notes |
|----------|-------|-------|
| `findByFullCode_delegatesToSpringData_andMapsToDomain` (now with `"ES"`) | **RED** | Adapter passes alpha-2 to JPQL |
| `findByFullCode_returnsOkEmpty_whenRepoReturnsEmpty` | **GREEN** | unchanged |
| `findByFullCode_translatesDataAccessException_toTechnicalError` | **GREEN** | unchanged |
| `findByPrefix_picksFirstRowFromList` (now with `"ES"`) | **RED** | Adapter passes alpha-2 |
| `findByPrefix_returnsOkEmpty_whenListIsEmpty` | **GREEN** | unchanged |
| `findByCountryDelegatesToFindFirst` (now with `"ES"`) | **RED** | Adapter passes alpha-2 |
| `adapterNeverComposesSql` | **GREEN** | unchanged |

### 5.7 `shared/src/test/.../application/usecase/LocatePostalCodeUseCaseImplTest.java` (8 scenarios)

All scenarios flip `"ESP"` → `"ES"` and the `Country` fixture from
`new Country("ESP")` to `new Country("ES")`. Cycle: **RED** (the
fixtures compile against the alpha-3 domain type, fail against the new
alpha-2 type until they flip).

### 5.8 `shared/src/test/.../infrastructure/config/SharedConfigurationSmokeTest.java`

| Fixture | Phase |
|---------|-------|
| `entity.setCodpais("ESP")` → `"ES"` | **RED** |

### 5.9 `shared/src/test/.../infrastructure/external/wingest/converter/TrimmedStringConverterTest.java` (4 fixtures)

All 4 `"ESP"` literals → `"ES"`. Cycle: **RED** (fixtures assert the
converter trims alpha-2 strings; behaviour unchanged). `DisplayName`s
stays as-is.

### 5.10 `shared/src/test/.../infrastructure/external/wingest/mapper/PostalCodesEntityMapperTest.java` (5 fixtures)

All 5 `"ESP"` literals → `"ES"`. Cycle: **RED** (mapper builds a
`PostalCodeProjection` with `countryCode = "ES"` after the entity's
`codpais` field is read; the underlying `Country` VO construction
catches the wrong-length input if fixtures slip).

### 5.11 `customer/src/test/.../domain/valueobjects/CustomerAddressTest.java` (rewrite)

| Test | Phase | Anchor |
|------|-------|--------|
| `nullAddressCountryCode_rejected` | **GREEN** (still throws `InvalidCustomerException("addressCountryCode")`) | null arg path |
| `itAddress_accepted` (NEW) — `CustomerAddress.of(..., "IT")` builds successfully | **RED** | Country VO accepts `"IT"` (the case-study motivation) |
| `unsupportedCountry_wrappedAsInvalidCustomer` (`"FR"` → `InvalidCustomerException`) | **DELETED** | Every alpha-2 is valid |
| `illegalArgumentException_doesNotLeak` | **DELETED** | No `IllegalArgumentException` left on the path |
| All other `CountryCode.ES/PT` references → `new Country("ES")` etc. | **RED** | VO type closure |

### 5.12 `customer/src/test/.../domain/valueobjects/CustomerIdentificationTest.java` (rewrite)

| Test | Phase | Anchor |
|------|-------|--------|
| 13 `CountryCode.ES` references → `new Country("ES")` | **RED** | VO type closure |
| `InvalidVatNumberException: malformed VAT for ES` | **DELETED** | VatNumber no longer throws on malformed |
| `@DisplayName("vatNumber is stored on CustomerIdentification")` (kept; verifies carrier stores both args) | **GREEN** | New carrier contract |

### 5.13 `customer/src/test/.../domain/entities/CustomerTest.java`

| Test | Phase |
|------|-------|
| 11 `CountryCode.ES/PT` references → `new Country("ES")` etc. | **RED** |

### 5.14 `customer/src/test/.../application/usecase/CustomerMapperTest.java` (rewrite)

| Test | Phase | Anchor |
|------|-------|--------|
| 4 `CountryCode.ES` references → `new Country("ES")` | **RED** | Mapper substitution |
| `@Nested class CountryCodeUpperCasing` renamed to `@Nested class CountryUpperCasing` | **RED** | Naming consistency |
| `(NEW)` `invalidCountry_returns422_not500` — `CountryMapper.toDomain(dto)` with `countryCode = "ITA"` → throws `InvalidCountryException` (verified by `assertThatThrownBy`); and the use case's `catch (DomainException)` translates it (verified by integration with `SyncCustomerUseCaseImpl`) | **RED** | Closes the 500 path |

### 5.15 `customer/src/test/.../application/usecase/SyncCustomerUseCaseImplTest.java` (rewrite + new)

| Test | Phase | Anchor |
|------|-------|--------|
| `setUp()` gains a `LocatePostalCodeUseCase` `@Mock` and passes it into `new SyncCustomerUseCaseImpl(repository, locatePostalCodeUseCase)` | **RED** | New constructor signature |
| `HappyPath.okPath_propagatesRepoResult` (kept) | **GREEN** | Ok path keeps working when `locate` returns Ok |
| `PaymentDaysGuard.tooManyDays_rejected` (kept) | **GREEN** | Guard fires before postal lookup (skipped) |
| `DomainExceptionHandling.invalidVatNumber_becomesValidationError` → renamed `validVatNumber_carriedSilently` — `dtoWithBadVat` (`vatNumber = "123"`) does NOT throw at the bridge | **RED** | VatNumber carrier contract |
| `DomainExceptionHandling.invalidName_becomesValidationError` (kept) | **GREEN** | Unrelated exception path keeps working |
| `(NEW) @Nested class PostalLookup#locate_ok_proceedsToPersist` — `locate` returns `Ok(...)` → use case continues to `repository.save` | **RED** | Mandatory postal lookup: Ok path |
| `(NEW) @Nested class PostalLookup#locate_notFound_returnsValidationError` — `locate` returns `Error(NotFound)` → `Result.Error(ValidationError("ERP Externo no tiene códigos postales para el país 'IT'"))`; `repository.save` is **NEVER** called; message starts with the canonical prefix AND contains `'<country>'` | **RED** | Mandatory postal lookup: NotFound → 422 |
| `(NEW) @Nested class PostalLookup#locate_validation_returnsValidationError` — `locate` returns `Error(Validation("código postal no puede ser vacío"))` → verbatim propagation | **RED** | Mandatory postal lookup: Validation |
| `(NEW) @Nested class PostalLookup#locate_frameworkException_propagates` — `locate` throws `DataAccessException` → use case rethrows (documented existing Spring behaviour); assert that the exception is not caught | **RED** | Mandatory postal lookup: framework exception propagates |
| `RepoErrorPropagation.notFound_propagated` (kept) | **GREEN** | Persist errors propagate unchanged |
| `RepoErrorPropagation.technicalError_propagated` (kept) | **GREEN** | Persist errors propagate unchanged |

### 5.16 `customer/src/test/.../infrastructure/http/controller/CustomerControllerSyncTest.java` (1 new)

| Test | Phase | Anchor |
|------|-------|--------|
| `(NEW)` `itCustomer_postcodeMissing_returns422` — POST with `countryCode = "IT"`, `postalCode = "99999"`; Stub `LocatePostalCodeUseCase` (via the `@MockBean` or `MockitoBean` chain) to return `Error(NotFound)`; expect HTTP 422; response body contains `"ERP Externo no tiene códigos postales para el país 'IT'"`; response body contains `"validation"` key | **RED** | IT customer happy-path case-study (422 path) |

### 5.17 Test-strategy summary table (skill `clean-architecture` §Testing)

| Layer | What to test | Approach | Files |
|-------|--------------|----------|-------|
| Domain (unit) | VO invariant flip (alpha-2), carrier contract (VatNumber), null-args exception | JUnit 5 + AssertJ + ParameterizedTest; no Spring, no Mockito (value objects are pure) | `CountryTest`, `VatNumberTest`, `DomainExceptionTest`, `CustomerIdentificationTest`, `CustomerAddressTest`, `CustomerTest` |
| Application (unit) | Mapper substitution, mapper 422 path, use case new step (4 outcomes), VatNumber carrier no-throw | JUnit 5 + AssertJ + Mockito 5.14 (mock `ExternalCustomerRepository` + `LocatePostalCodeUseCase`) | `CustomerMapperTest`, `SyncCustomerUseCaseImplTest`, `LocatePostalCodeUseCaseImplTest` |
| Adapter (unit + IT) | Adapter passes alpha-2 to JPQL; entity maps alpha-2; H2 IT pins column behaviour | Mockito 5.14 on `PostalCodesJpaRepository`; `@DataJpaTest` + H2 `MODE=MSSQLServer` | `WingestPostCodeQueryAdapterTest`, `PostalCodesEntityMapperTest`, `PostalCodesEntityMappingIT`, `TrimmedStringConverterTest`, `SharedConfigurationSmokeTest` |
| Controller (E2E) | IT customer unresolvable → 422 | `@SpringBootTest` + `MockMvc` + `@MockBean` chain to stub `LocatePostalCodeUseCase` and `ExternalCustomerRepository` | `CustomerControllerSyncTest` |

---

## 6. Migration order (work-unit commits)

Each commit is a reviewable work unit; tests + behavior together. The
4 slices share a feature branch (no PR). Per-slice budgets under the
400-line review policy:

### 6.1 S1 — ADR-006 + docs foundation

| Field | Value |
|-------|-------|
| Commit | `docs(adr): ADR-006 open country code; precedent correction vs wingest_postal_codes alpha-3` |
| Files | `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` (NEW) |
| LoC est. | ~250 (prose) — under the 400-line budget |
| Verification | `ls docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` → file exists. `grep -c '^## ' …` ≥ 6 sections. `grep -c 'ADR-005\|ADR-001\|ADR-002\|ADR-003' …` ≥ 3 cross-refs. `./mvnw -pl shared,customer compile` → exit 0 (sanity; ADR is prose-only). |
| Risk | Low — doc-only. Precedent correction is the formal record (per ADR-006 §5). |
| Rollback | `git reset --hard HEAD~1` reverts the ADR file only; no code touched. |

> Note: ADR-006 already exists in the workspace (read at design time). The
> S1 commit is **documentation-only follow-ups** for ADR-005, ADR-003,
> and the spec archive narrative (`docs/sdd-archive-customer_dto_to_domain.md`),
> totalling ~50–100 LoC across 3 files. The ADR-006 file itself does
> **not** need to be added by this change — it is already present.

### 6.2 S2 — `shared/domain` invariant flip + `CountryCode` deletion + cascade

| Field | Value |
|-------|-------|
| Commit | `feat(shared): flip Country invariant to alpha-2; delete CountryCode; VatNumber becomes carrier` |
| Files | `shared/.../valueobjects/Country.java` (MODIFY regex + javadoc), `shared/.../valueobjects/CountryCode.java` (DELETE), `shared/.../valueobjects/VatNumber.java` (MODIFY signature + remove PATTERNS), `shared/.../exception/InvalidVatNumberException.java` (MODIFY remove payload fields), `shared/.../infrastructure/external/projection/PostalCodeProjection.java` (MODIFY javadoc), `shared/src/test/.../CountryTest.java` (MODIFY rewrite), `shared/src/test/.../VatNumberTest.java` (MODIFY regex classes deleted), `shared/src/test/.../DomainExceptionTest.java` (MODIFY assertion rewrite), `shared/src/test/.../postalcodes/entity/PostalCodesEntityMother.java` (MODIFY default `"XX"`), `shared/src/test/.../postalcodes/entity/PostalCodesEntityMappingIT.java` (MODIFY fixtures), `shared/src/test/.../postalcodes/repository/WingestPostCodeQueryAdapterTest.java` (MODIFY fixtures), `shared/src/test/.../LocatePostalCodeUseCaseImplTest.java` (MODIFY fixtures), `shared/src/test/.../SharedConfigurationSmokeTest.java` (MODIFY 1 fixture), `shared/src/test/.../TrimmedStringConverterTest.java` (MODIFY 4 fixtures), `shared/src/test/.../postalcodes/mapper/PostalCodesEntityMapperTest.java` (MODIFY 5 fixtures) |
| LoC est. | ~280 (production ~80 + tests ~200) — under the 400-line budget |
| Verification | `./mvnw -pl shared test` → BUILD SUCCESS. `grep -rn 'CountryCode' shared/src/main shared/src/test` → 0 results. `grep -rn 'new Country("ESP")' shared/src/test` → 0 results. `grep -rn '"ESP"' shared/src/test/.../wingest/` → 0 results. |
| Risk | Medium — pure domain + cascade; reversibility requires re-adding the enum. Mitigation: TDD first (RED for every fixture flip), explicit `grep` anchors. |
| Rollback | `git revert` S2 — single-commit revert restores the alpha-3 invariant; the customer module (still on `CountryCode`) compiles unchanged. |

### 6.3 S3 — `customer/` domain + mapper + use case + wiring + e2e

| Field | Value |
|-------|-------|
| Commit | `feat(customer): substitute CountryCode with Country; force postal-code lookup in SyncCustomerUseCase` |
| Files | `customer/.../domain/valueobjects/CustomerIdentification.java` (MODIFY field type), `customer/.../domain/valueobjects/CustomerAddress.java` (MODIFY field type + remove IAE catch), `customer/.../application/usecase/CustomerMapper.java` (MODIFY line 55 + import), `customer/.../application/usecase/SyncCustomerUseCaseImpl.java` (MODIFY constructor + step 2.5), `customer/.../infrastructure/config/CustomerConfiguration.java` (MODIFY bean signature), `customer/src/test/.../CustomerAddressTest.java` (MODIFY flip + delete 2 + add 1), `customer/src/test/.../CustomerIdentificationTest.java` (MODIFY flip + delete 1), `customer/src/test/.../CustomerTest.java` (MODIFY 11 references), `customer/src/test/.../CustomerMapperTest.java` (MODIFY flip + rename nested + add `invalidCountry_returns422_not500`), `customer/src/test/.../SyncCustomerUseCaseImplTest.java` (MODIFY fixtures + add `@Nested class PostalLookup` 4 scenarios + repurpose `invalidVatNumber` test), `customer/src/test/.../infrastructure/http/controller/CustomerControllerSyncTest.java` (MODIFY add `itCustomer_postcodeMissing_returns422`) |
| LoC est. | ~250 (production ~30 + tests ~220) — under the 400-line budget |
| Verification | `./mvnw -pl customer verify` → BUILD SUCCESS. `grep -rn 'CountryCode' customer/src/main` → 0 results. `grep -rn 'CountryCode\.valueOf' customer/src/main` → 0 results. The 4 new `PostalLookup` scenarios pass; the new MockMvc scenario passes. |
| Risk | Medium — new behaviour (mandatory postal lookup) is observable at HTTP 422. Mitigation: the spec scenarios pin the canonical message wording; the e2e test pins it end-to-end. |
| Rollback | `git revert` S3 — single-commit revert restores the `CountryCode`-based path; the use case loses the new step; the 500 path for unknown countries returns (regression). |

### 6.4 S4 — ADR cross-refs + SPEC delta + archive narrative

| Field | Value |
|-------|-------|
| Commit | `docs(architecture): cross-ref ADR-006 in ADR-005/003; flip spec.md alpha-3 to alpha-2; archive historical narrative` |
| Files | `docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md` (MODIFY §"Reference-data projections" — flip alpha-3 → alpha-2; add ADR-006 cross-ref), `docs/architecture/adr/ADR-003-estrategia-construccion-customer.md` (MODIFY line 85 javadoc example), `docs/sdd-archive-customer_dto_to_domain.md` (MODIFY lines 54, 125 — historical narrative), `openspec/specs/postal-code-lookup/spec.md` (MODIFY ADDED Requirements scenarios: `Country('ESP')` → `Country('ES')`; add Post-ADR-006 callout) |
| LoC est. | ~120 (prose) — under the 400-line budget |
| Verification | `grep -c 'alpha-3' openspec/specs/postal-code-lookup/spec.md` → 0 in the delta's ADDED Requirements section (only in the "Previously:" narrative that records the precedent). `grep -rn 'Country('ESP\')' openspec/specs/postal-code-lookup/spec.md` → 0 results. `./mvnw -pl shared,customer compile` → exit 0 (sanity). |
| Risk | Low — doc-only; the wire contract and HTTP behaviour are unchanged. |
| Rollback | `git revert` S4 — restores the doc-only diff. |

### 6.5 Per-slice line budget summary

| Slice | LoC est. | Budget | Verdict |
|-------|---------:|-------:|---------|
| S1 | ~100 (prose only — ADR-006 already present) | 400 | Under |
| S2 | ~280 | 400 | Under |
| S3 | ~250 | 400 | Under |
| S4 | ~120 (prose) | 400 | Under |
| **TOTAL** | **~750** | **1,600 (4 × 400)** | All slices under budget; no chained PR needed |

### 6.6 Branch-first rule (per `work-unit-commits` skill)

- Branch name: `change/change_contry_code_to_string` (already in use per `explore.md` §14 sanity checks).
- Each commit is a **complete work unit**: tests + behaviour + docs together.
- **Branch never pushed to remote**; AGENTS.md §9 + orchestrator decision #8 = no PR.
- Order: S1 → S2 → S3 → S4. Slices are sequentially dependent (S2's `Country` flip must land before S3's `CustomerIdentification` field-type change; S3's use case must land before S4's spec delta can be verified against the running use case).

---

## 7. Risks (carry-forward from spec + design-introduced)

> Cite each spec risk with its TDD anchor and owner. **Spec risks
> R1–R7** are restated from `openspec/change_contry_code_to_string/spec.md` and
> the upstream `explore.md` §7. **Design-introduced risks** D1–D3 are
> new for this design phase.

| # | Risk | Source | Disposition | TDD/test anchor | Owner |
|---|------|--------|-------------|------------------|-------|
| **R1** | Wingest `CODPAIS` column actual contents | explore §7.1 | **CLOSED** (user clarification 2026-09-23): `CODPAIS` is alpha-2 (the queried column), `CODPAIS3` is alpha-3 (informational only). `@Column(name = "CODPAIS", length = 3)` was always the right column and length. | n/a (closure) | user |
| **R2** | Italy "exists in Wingest" — operational 422s | explore §7.2 | **LOW** — Italy either resolves (200) or doesn't (422). The 422 is more correct than the current 500; Datom sees the country code in the message. | `CustomerControllerSyncTest#itCustomer_postcodeMissing_returns422` | Datom ops |
| **R3** | `CountryCode` deletion cascade | explore §7.3 | **LOW** (verified) — only `CustomerIdentification` + `CustomerAddress` carry the field type. ~17 production + ~30 test sites flip mechanically. | `CustomerMapperTest#invalidCountry_returns422_not500`; `CustomerIdentificationTest#countryCode_isCountry_voType`; `CustomerAddressTest#countryCode_isCountry_voType` | implementer |
| **R4** | Framework-exception (`DataAccessException`) handling in the new step | explore §7.4 | **LOW** — `SyncCustomerUseCaseImpl.execute`'s existing `catch (DomainException)` does not catch `DataAccessException`. JDBC failure propagates to Spring's default handler → 500. Acceptable for this change; a `@RestControllerAdvice` mapping `DataAccessException` → 503 is deferred (ADR-006 §4.2 #4 implicitly, no formal decision). | `SyncCustomerUseCaseImplTest#PostalLookup_frameworkException_propagates` | follow-up change |
| **R5** | `LocatePostalCodeUseCase.locate(null, postalCode)` — null country path | explore §7.5 | **LOW** — `Country(null)` throws `InvalidCountryException` (DomainException) → use-case catch → 422. `null` postal code: `LocatePostalCodeUseCaseImpl.locate` short-circuits to `PostalCodeError.Validation` → translated to `ValidationError` → 422. | `LocatePostalCodeUseCaseImplTest#nullPostalCodeShortCircuitsToValidation` (existing, kept) | implementer |
| **R6** | H2 `MODE=MSSQLServer` compatibility with alpha-2 fixtures | explore §7.6 | **LOW** — H2 accepts `"ES"` (2 chars) just as well as `"ESP"`. JPQL `UPPER(...)` is collation-independent. The `caseInsensitiveCountryMatch` IT flips `"esp"` → `"es"` and stays green. | `PostalCodesEntityMappingIT#caseInsensitiveCountryMatch` (existing, flipped) | implementer |
| **R7** | Archived `Country` (alpha-3) decision is inverted (precedent correction) | explore §7.7 / ADR-006 §5 | **CAPTURED** in ADR-006 §5; the formal record cites the archived `wingest_postal_codes` change. Lesson: *in-repo fixtures are not authoritative for production DDL*. | n/a (governance) | architect |
| **D1** | Canonical 422 message wording divergence across spec/proposal/controller | design §3 | **LOW** — confirmed spec wording as canonical; preflight alternative rejected with rationale. Pinned in 5 enforcement anchors (see §3). | `SyncCustomerUseCaseImplTest#PostalLookup_notFound_returnsValidationError` + `CustomerControllerSyncTest#itCustomer_postcodeMissing_returns422` | implementer |
| **D2** | `InvalidVatNumberException` payload loss breaks `DomainExceptionTest#carries_countryAndValue` | design §2.1 | **LOW** — the test is rewritten, not deleted; the `is-a-DomainException` invariant is preserved. Mitigates any future caller that depended on the payload (no current caller does — only `SyncCustomerUseCaseImpl`, which translates to generic 422). | `DomainExceptionTest#InvalidVatNumberException no longer carries payload` (REFACTOR) | implementer |
| **D3** | `CustomerConfiguration` bean signature break (new constructor param) trips the Spring context at boot | design §4 | **LOW** — `LocatePostalCodeUseCase` is already a `@Bean`; no new wiring. The smoke test is the e2e `CustomerControllerSyncTest` — Spring context must boot for it to run. | `CustomerControllerSyncTest#itCustomer_postcodeMissing_returns422` (boots the context) | implementer |

---

## 8. Open questions

None. The user's launch-prompt decisions + R1 closure resolved every
blocking question. Specifically:

- **Canonical 422 wording** — confirmed the spec wording (see §3).
- **Where the lookup country comes from** — `dto.billingAddress().addressCountryCode()` per the spec.
- **What happens on `Ok` projection** — discarded (city comes from Datom).
- **Framework exception handling** — propagate to Spring default (500). `@RestControllerAdvice` for 503 deferred.
- **`VatNumber` exception shape** — null-args marker; the payload fields are removed.
- **`CustomerAddress.of` `IllegalArgumentException` catch** — removed (no IAE on the new path).

No new architectural questions arise from this design phase.

---

## 9. Interfaces / Contracts (skill template)

### 9.1 `Country` (record VO) — final shape after S2

```java
public record Country(String code) {
    public Country {
        if (code == null) {
            throw new InvalidCountryException(null, "must not be null");
        }
        code = code.trim().toUpperCase();
        if (!code.matches("[A-Z]{2}")) {
            throw new InvalidCountryException(code,
                    "must be exactly 2 letters matching [A-Z]{2}");
        }
    }
}
```

### 9.2 `VatNumber` (record VO) — carrier shape after S2

```java
public record VatNumber(Country country, String value) {
    public static VatNumber of(Country country, String value) {
        if (country == null || value == null) {
            throw new InvalidVatNumberException();
        }
        return new VatNumber(country, value);
    }
}
```

### 9.3 `InvalidVatNumberException` — null-args marker after S2

```java
public final class InvalidVatNumberException extends DomainException {
    public InvalidVatNumberException() {
        super("vatNumber es obligatorio: country y value no pueden ser null");
    }
}
```

### 9.4 `SyncCustomerUseCaseImpl.execute` — final shape after S3

```java
public Result<CustomerDto, ErrorSincronizacion> execute(CustomerDto dto) {
    // 1. Guard (unchanged).
    if (paymentDays != null && paymentDays.size() > MAX_PAYMENT_DAYS) {
        return new Result.Error<>(
            new ErrorSincronizacion.ValidationError(
                "paymentDays excede máximo (" + MAX_PAYMENT_DAYS + ")"));
    }

    // 2. Map (unchanged).
    final Customer customer;
    try {
        customer = CustomerMapper.toDomain(dto);
    } catch (DomainException ex) {
        return new Result.Error<>(
            new ErrorSincronizacion.ValidationError(ex.getMessage()));
    }

    // 2.5. NEW — Mandatory postal-code lookup.
    Country country = new Country(dto.billingAddress().addressCountryCode());
    Result<PostalCodeProjection, PostalCodeError> lookup =
        locatePostalCodeUseCase.locate(country, dto.billingAddress().postalCode());
    if (lookup instanceof Result.Error<PostalCodeProjection, PostalCodeError> e) {
        return switch (e.cause()) {
            case PostalCodeError.NotFound n ->
                new Result.Error<>(new ErrorSincronizacion.ValidationError(
                    "ERP Externo no tiene códigos postales para el país '"
                    + country.code() + "'"));
            case PostalCodeError.Validation v ->
                new Result.Error<>(new ErrorSincronizacion.ValidationError(v.message()));
            case PostalCodeError.Technical t ->
                new Result.Error<>(new ErrorSincronizacion.TechnicalError(t.message()));
        };
    }
    // Ok → projection discarded; city comes from Datom.

    // 3. Persist (unchanged).
    return repository.save(customer);
}
```

The `PostalCodeError.Technical` arm is present in the switch for
completeness (the sealed type permits it) but is unreachable today —
the adapter no longer wraps JDBC exceptions in `Technical` per ADR-005
T-C9 (see `PostalCodeError` javadoc). If the port ever returns
`Technical` again, the use case propagates it as `ErrorSincronizacion.TechnicalError`
→ 503 (parallel to the existing `RepoErrorPropagation` path).

### 9.5 `CustomerConfiguration.syncCustomerUseCase` — final shape after S3

```java
@Bean
public SyncCustomerUseCase syncCustomerUseCase(
        ExternalCustomerRepository repository,
        LocatePostalCodeUseCase locatePostalCodeUseCase) {
    return new SyncCustomerUseCaseImpl(repository, locatePostalCodeUseCase);
}
```

### 9.6 Data flow (per skill template §Data Flow)

```
Datom → POST /api/v1/customers (countryCode="IT", postalCode="00100")
  │
  ▼ CustomerController.sync(dto)
  │  @Valid @RequestBody CustomerDto
  ▼ SyncCustomerUseCaseImpl.execute(dto)
  │
  │ STEP 1 Guard ── paymentDays.size() > 2? → ValidationError → 422
  │
  │ STEP 2 Map ── CustomerMapper.toDomain(dto)
  │   ├─ new Country(idDto.countryCode())         ← throws InvalidCountryException
  │   │  extends DomainException if "ITA" / null  → 422 (catches the 500 path)
  │   ├─ VatNumber.of(country, vatNumber)         ← carrier, no regex
  │   └─ new CustomerAddress(... addressCountryCode) ← throws via the same catch
  │
  │ STEP 2.5 LocatePostalCode (NEW) ── new Country(dto.billingAddress().addressCountryCode())
  │   ├─ locatePostalCodeUseCase.locate(country, postalCode)
  │   │  cascade: findByFullCode → findByPrefix → findByCountry
  │   ├─ Ok → discard projection → continue
  │   ├─ NotFound → ValidationError("ERP Externo no tiene códigos postales para el país 'IT'") → 422
  │   ├─ Validation → ValidationError(v.message()) → 422 (verbatim)
  │   └─ Technical → TechnicalError → 503 (defensive; unreachable today)
  │
  │ STEP 3 Persist ── ExternalCustomerRepository.save(customer)
  │  ├─ Ok(dto) → ResponseEntity.ok(dto) ──────────────► 200
  │  ├─ Error(NotFound) → 404
  │  ├─ Error(Technical) → 503
  │  └─ Error(Validation) → 422 (theoretical; today NotFound is the only domain error)
  │
  ▼ ResultMapper.toResponse(...) ──► 200 / 422 / 404 / 503
```

### 9.7 Threat Matrix

> **N/A — no routing, shell, subprocess, VCS/PR automation, executable-file
> classification, or process-integration boundary.** This change is a
> domain + use-case + wiring refactor. No shell-out, no subprocess, no
> PR automation. Per `references/threat-matrix.md` (loaded only for the
> applicable boundaries listed in SKILL.md §2a), the matrix is not
> applicable to this design.

---

## 10. Migration / Rollout

No production migration required. AGENTS.md §6.2 — the production
Wingest DataSource is deferred to the `wingest-postal-codes-adapter`
change. This change ships against H2 `MODE=MSSQLServer` only; no
production database migration, no feature flag, no phased rollout.

**Rollback path** (per proposal §9): `git revert` S4 → S3 → S2 → S1 in
reverse order. ~15 minutes per revert; low blast radius. Datom sees no
contract change (DTOs unchanged; wire format unchanged). After revert,
the pre-change 500 path for unknown countries returns.

---

*End of design. No production code touched. Next phase: `sdd-tasks`.*