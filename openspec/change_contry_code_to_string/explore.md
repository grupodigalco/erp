# Exploration: `change_contry_code_to_string` — Make `Country` alpha-2, plug the `IT`-crash, force postal-code lookup on every customer sync

> Status: **ok** (sdd-explore output, re-run after R1 resolution)
> Change: `change_contry_code_to_string`
> Artifact store: openspec (file-based)
> Subsystem: `shared/` (VO invariant + cascade), `customer/` (use-case wiring), docs (ADR-006)
> R1 closed by user clarification 2026-09-23; R2–R6 actionable; **R7 new** (precedent correction).

---

## 1. Architecture Summary

The bridge is a stateless sync between Datom (gatekeeper, source of truth) and the
External ERP (Wingest today). Today it uses two distinct types for "country":

```
shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/
├── CountryCode.java          enum { ES, PT }   ← closed fiscal enum
└── Country.java              record Country(String code)  ← [A-Z0-9]{3} (alpha-3)
```

The `CountryCode` enum is the **fiscal** country type. It powers VAT regex
validation (`VatNumber`) and feeds `CustomerIdentification.countryCode` /
`CustomerAddress.countryCode`. It is closed at compile time and
`CountryCode.valueOf("IT")` throws raw `IllegalArgumentException` — neither the
use-case's `catch (DomainException)` nor the controller's mapper knows about it,
so the exception escapes Spring as **HTTP 500**.

The `Country` value object is the **metadata / postal-code-lookup** country
type. It was introduced by the previous `wingest_postal_codes` change (archived
2026-09-21) to be ISO 3166-1 alpha-3, length = 3, alphanumeric
(`[A-Z0-9]{3}`), upper-cased on construction. Every existing fixture assumes
alpha-3: `"ESP"`, `"PRT"`, `"FRA"`, `"XXX"` (the default in the mother file).

The two are **incompatible for the same payload**: Datom sends alpha-2 (`"IT"`,
`"ES"`), but the bridge's only `Country` consumer today — the
`LocatePostalCodeUseCase` cascade — expects alpha-3.

This change is the bridge's pivot from "alpha-3 everywhere" to "alpha-2
everywhere", driven by two facts:

1. **Customer route crashes on `IT`.** `CustomerMapper.toDomain`
   (`customer/src/main/java/com/digalco/erp/customer/application/usecase/CustomerMapper.java:55`)
   does `CountryCode.valueOf(idDto.countryCode().toUpperCase(...))` — this is
   the *fiscal* enum path, not the *metadata* `Country` VO path. For `"IT"`
   the throw is the source of the 500. (The billing-address path goes through
   `CustomerAddress.of` which catches `IllegalArgumentException` and wraps it
   as `InvalidCustomerException("addressCountryCode")` → 422 — that path
   already handles unknown country codes gracefully; the fiscal path does not.)

2. **`CustomerAddress.of` can ALREADY accept `"IT"`** — once `CountryCode` is
   removed from that factory and the country is parsed by the alpha-2
   `Country` VO. Today `"IT"` lands in the catch and becomes 422; the user
   wants it to land in the `Country` VO's compact constructor (which throws
   `InvalidCountryException extends DomainException`) and bubble up through
   `SyncCustomerUseCaseImpl.execute`'s existing `catch (DomainException)` →
   `ErrorSincronizacion.ValidationError(...)` → HTTP 422.

The change has **four** cascading consequences baked into the user's
decisions, and **one** closed blocker (R1) plus **six** actionable risks
(R2–R6) plus **one** new precedent-correction risk (R7):

```
DECISION                                      │ CASCADE
──────────────────────────────────────────────┼────────────────────────────────────────
1. Remove VatNumber regex validation.         │ VatNumber loses its EnumMap<CountryCode,
   VatNumber becomes a simple carrier.        │ Pattern>; becomes VatNumber(Country, String).
2. Force postal-code lookup in                │ SyncCustomerUseCaseImpl gains a constructor
   SyncCustomerUseCase, between Map & Persist. │ parameter (LocatePostalCodeUseCase).
3. Change Country invariant from alpha-3      │ Every existing postal-code test fixture
   [A-Z0-9]{3} → alpha-2 [A-Z]{2}.            │ (6 files in shared/) flips from "ESP"→"ES".
4. REUSE the existing Country VO;             │ Delete CountryCode enum. Customer module
   delete CountryCode enum (no new VO).       │ migrates CountryCode → Country everywhere.
5. Resilience: malformed country = 422 not    │ Already works through catch(DomainException)
   500.                                       │ once the type is Country.
```

**PIVOT vs precedent.** The archived `wingest_postal_codes` change (explore §4.2,
proposal §3.1 #7, design §10.2) **explicitly chose alpha-3** for `Country` after
a documented debate. The fixtures (`"ESP"` x ~30 sites) and the
`CountryTest` (12+ assertions on alpha-3) all assume alpha-3. This change
**inverts** that decision. Cost: all those tests and fixtures must be rewritten
or the test data must be flipped. The decision itself is sound — R1's user
clarification confirmed the real Wingest DDL stores alpha-2 in `CODPAIS` (the
column actually queried by the bridge) and alpha-3 in `CODPAIS3` (informational
only, never queried). See §13 "Precedent correction" below for the formal
record.

---

## 2. R1 resolution (CLOSED)

**Original R1 statement.** The prior exploration flagged a BLOCKING risk: the
in-repo evidence (entity Javadoc, fixtures, archive reports) all assumed
alpha-3 (`"ITA"`, `"ESP"`) for the `CODPAIS` column, while the user's premise
was that the column is alpha-2 padded (`"IT"` + trailing space). The column
shape could not be verified from the repo alone.

**User clarification (2026-09-23, authoritative).** Wingest's `poblacio`
table has **two** country columns:

| Column | Shape | Role |
|---|---|---|
| `CODPAIS char(3)` | alpha-2, e.g. `"ES"`, `"IT"`, `"PT"` | **The column actually queried** to locate a postal code. |
| `CODPAIS3 char(3)` | alpha-3, e.g. `"ESP"`, `"ITA"`, `"PRT"` | NOT queried. Informational only. |

Datom sends alpha-2 over the wire. The bridge never needs alpha-3.

**Precedence lesson (worth capturing, see §13).** The in-repo fixtures and
the archived `wingest_postal_codes` exploration/proposal/design/spec assumed
alpha-3 based on `PostalCodesEntity.codpais` carrying `@Column(length = 3)`.
That assumption was wrong. **Column length ≠ value format** — `char(3)` with
alpha-2 values is pad-on-the-right with one trailing space; the
`TrimmedStringConverter` strips it on read. The fixture team inferred the
content shape from the storage width without checking the live DDL.

**What this means for the change.** The column mapping stays
(`@Column(name = "CODPAIS", length = 3)` — the right column, the right
length, but the values inside are alpha-2 not alpha-3). The `Country` VO's
invariant flips from alpha-3 to alpha-2. The test fixtures flip
`"ESP"` → `"ES"` (~30 sites in `shared/src/test/`).

**R1 status: CLOSED.** No live-DDL verification is needed; the user is the
authoritative source for production schema and has named the queried column
unambiguously. No adapter-level converter is required. The cascade
`WHERE codpais = :codpais` continues to work because alpha-2 values stored in
`char(3)` columns compare equal after `TrimmedStringConverter` strips the
trailing space on the entity side.

---

## 3. Current state — every file that must change

### 3.1 `shared/` (domain + adapter)

```
shared/src/main/java/com/digalco/erp/shared/
├── domain/
│   ├── exception/
│   │   ├── DomainException.java               (unchanged — sealed parent)
│   │   ├── InvalidCountryException.java       (unchanged signature, message format
│   │   │                                       may need a tiny string tweak since the
│   │   │                                       invariant regex will change wording)
│   │   └── InvalidVatNumberException.java     REDUCED: becomes a null-args marker;
│   │                                            drops the (country, value) pair
│   │                                            payload IF VatNumber no longer carries it
│   └── valueobjects/
│       ├── CountryCode.java                   DELETED — enum { ES, PT }
│       ├── Country.java                       INVARIANT CHANGE: alpha-3 [A-Z0-9]{3}
│       │                                       → alpha-2 [A-Z]{2}; javadoc rewritten;
│       │                                       no numeric codes; trims+upper-cases.
│       └── VatNumber.java                     TYPE CHANGE: VatNumber(CountryCode, String)
│                                               → VatNumber(Country, String); no regex
│                                               validation; just null-guard + carrier.
├── application/
│   ├── ports/
│   │   └── ExternalPostalCodeQuery.java       (unchanged — already accepts Country)
│   └── usecase/
│       ├── LocatePostalCodeUseCase.java       (unchanged)
│       ├── LocatePostalCodeUseCaseImpl.java   (unchanged — already uses Country)
│       └── PostalCodeError.java               (unchanged)
└── infrastructure/
    ├── external/wingest/
    │   ├── entity/PostalCodesEntity.java      (unchanged — @Column(name="CODPAIS",
    │   │                                       length=3) is correct: right column,
    │   │                                       right length, alpha-2 values)
    │   ├── repository/PostalCodesJpaRepository.java   (unchanged — SQL untouched)
    │   ├── repository/WingestPostCodeQueryAdapter.java (unchanged — already
    │   │                                       passes country.code() to the query)
    │   ├── mapper/PostalCodesEntityMapper.java   (unchanged — projection untouches)
    │   └── converter/TrimmedStringConverter.java   (unchanged)
    ├── projection/PostalCodeProjection.java  (unchanged — codpais remains a String;
                                                trim is at the JPA layer)
    └── config/SharedConfiguration.java        (unchanged — already exposes
                                                LocatePostalCodeUseCase as a bean)
```

### 3.2 `customer/` (use-case wiring)

```
customer/src/main/java/com/digalco/erp/customer/
├── domain/valueobjects/
│   ├── CustomerIdentification.java    TYPE CHANGE: CountryCode countryCode
│   │                                   → Country countryCode
│   └── CustomerAddress.java           BEHAVIOUR CHANGE: try/catch around
│                                       Country(value) (which throws
│                                       InvalidCountryException — a DomainException,
│                                       not IllegalArgumentException); the
│                                       catch IllegalArgumentException block
│                                       is removed; the country is parsed
│                                       before constructing the address.
├── application/
│   ├── usecase/
│   │   ├── CustomerMapper.java        TWO CHANGES:
│   │   │   1. `CountryCode.valueOf(...)` (line 55) is replaced by
│   │   │      `new Country(idDto.countryCode())` — throws
│   │   │      InvalidCountryException on malformed input, bubbles
│   │   │      up via the existing use-case catch(DomainException).
│   │   │   2. The reference to CountryCode (import + type) is
│   │   │      removed.
│   │   ├── SyncCustomerUseCase.java   (unchanged signature; implementation
│   │   │                                below changes)
│   │   ├── SyncCustomerUseCaseImpl.java  BEHAVIOUR CHANGE:
│   │   │   • New constructor parameter: LocatePostalCodeUseCase.
│   │   │   • After Map step (CustomerMapper.toDomain):
│   │   │       STEP 2b — postal-code lookup. Builds
│   │   │       `new Country(aDto.addressCountryCode())` from the
│   │   │       DTO (or reuses the country from the Customer's
│   │   │       billingAddress.countryCode()) and the raw
│   │   │       `aDto.postalCode()`, calls
│   │   │       `locatePostalCodeUseCase.locate(country, postalCode)`,
│   │   │       and on Result.Error returns
│   │   │       ErrorSincronizacion.ValidationError("...país <X>...")
│   │   │       with HTTP 422. On Result.Ok, the projection is
│   │   │       discarded — the city is already supplied by Datom
│   │   │       (per the user's decision "Datom already validated
│   │   │       the customer. The bridge should not re-validate
│   │   │       the country — only enforce that the postal code
│   │   │       resolves in Wingest").
│   │   ├── ErrorSincronizacion.java    (unchanged — already sealed with
│   │   │                                ValidationError / NotFound / TechnicalError)
│   │   └── VatNumber usage?            VatNumber is no longer used by
│   │                                    CustomerMapper (it never was;
│   │                                    CustomerMapper.toDomain builds VOs
│   │                                    but does NOT call VatNumber.of),
│   │                                    but tests DO.
│   └── ports/ExternalCustomerRepository.java   (unchanged — port returns
│                                                domain types only)
└── infrastructure/
    ├── http/controller/CustomerController.java   (unchanged — toHttpResponse
    │                                              already maps ValidationError
    │                                              → 422)
    └── config/CustomerConfiguration.java   ONE-LINE CHANGE: new constructor
                                            parameter (LocatePostalCodeUseCase)
                                            forwarded to SyncCustomerUseCaseImpl.
```

**Key observation:** the controller, the result mapping, and the
`SyncCustomerUseCase.execute` return type are ALL unchanged. The user-visible
response codes (200 / 422 / 404 / 503) are unchanged. The only new behaviour
is **a new validation step at runtime** that may turn a previously-200 success
into a 422 when the postal code does not resolve for the country in Wingest.

---

## 4. Precedent shifts required (must surface for user confirmation)

This is **not** a "tweak VO invariant" change. It is a coordinated set of
**four precedent decisions** with cascading fan-out. The user must
explicitly confirm each before `sdd-propose`:

| # | Shift | What it means | Reversible? |
|---|---|---|---|
| **A** | `Country` invariant pivots alpha-3 → alpha-2 | Every existing postal-code test fixture (six files in `shared/src/test/...` and the entity mother) is invalidated by the change. The archived design's alpha-3 decision is **superseded** (see §13). | Revertible — the previous alph-3 code is in git history, but the design rationale document also needs an ADR update. |
| **B** | `CountryCode` enum is DELETED | Every `customer/` domain + use case + test + ADR reference that uses `CountryCode` must change to `Country`. ~15 files in customer/ alone. The VAT regex logic disappears with the enum. | Costly — touches the customer module's domain layer (which the customer_dto_to_domain change just stabilised). |
| **C** | `VatNumber` becomes a carrier (no regex, type changes to `Country`) | CustomerIdentificationTest's "InvalidVatNumberException" + "spanishMalformed_rejected" tests are deleted/repurposed. The Spanish/Portugal VAT formats lose explicit validation. | Revertible, but if reverted, `VatNumber(Country, String)` collapses to `VatNumber(String)` (no country needed for null guard). |
| **D** | `SyncCustomerUseCaseImpl.execute` gains a mandatory step (postal lookup) between Map and Persist | The use case is no longer a 3-step (Guard/Map/Persist) orchestrator; it's now 4-step (Guard/Map/PostalLookup/Persist). The user's test for `dtoWithBadVat` (paymentDays guard + InvalidVatNumberException translation) continues to work — PostalLookup is skipped because Map throws first — but the `dtoWithOkButUnresolvablePostalCode` test is the new behaviour. | Revertible by removing the step. |

**Recommendation:** surface A, B, C, D explicitly in `sdd-propose` and let
the user decide. The user's launch-prompt already accepted all four; the
exploration just confirms they all happen and lists the call sites.

---

## 5. Where each new / modified / deleted class lives

> Following the convention from `openspec/wingest_postal_codes/explore.md` §2.

### 5.1 shared/domain

| Action | File | Notes |
|---|---|---|
| **MODIFIED** | `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/Country.java` | Invariant `[A-Z0-9]{3}` → `[A-Z]{2}`. Length 3 → 2. Drop numeric suffix acceptance. Javadoc rewrite: "ISO 3166-1 alpha-2" (no longer mentions alpha-3 OR numeric codes). Message constant updated. |
| **DELETED** | `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/CountryCode.java` | Enum {ES, PT}. 22 lines. No callers remain after §5.3 below. |
| **MODIFIED** | `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/VatNumber.java` | `VatNumber(CountryCode, String)` → `VatNumber(Country, String)`. Drop the static `PATTERNS` EnumMap. Drop the regex factory `of(CountryCode, String)`. Replace with simple carrier constructor + null-guard static factory `of(Country, String)`. Drop the EXTENSIBILITY section of the javadoc (no enum to extend). |
| **MODIFIED** | `shared/src/main/java/com/digalco/erp/shared/domain/exception/InvalidVatNumberException.java` | If VatNumber becomes a pure carrier, the exception becomes the **null-args marker** the user requested. The `(CountryCode country, String value)` payload constructor is replaced by a no-arg or two-no-arg variant; the original JavaDoc states "carries the offending country and value", which is no longer meaningful. Test reference in `DomainExceptionTest` (line 56: "carries country and value") needs updating. |

### 5.2 shared/adapter (unchanged, but verify)

| Action | File | Notes |
|---|---|---|
| **UNCHANGED** | `shared/src/main/java/com/digalco/erp/shared/application/ports/ExternalPostalCodeQuery.java` | Already takes `Country`. |
| **UNCHANGED** | `shared/src/main/java/com/digalco/erp/shared/application/usecase/LocatePostalCodeUseCaseImpl.java` | Already takes `Country`. |
| **UNCHANGED** | `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/repository/WingestPostCodeQueryAdapter.java` | Already passes `country.code()` to the Spring Data query. The query is `where codpais = :codpais`; when the user feeds alpha-2, the column now contains alpha-2 — matching equality. **No adapter conversion needed; the assumption that broke here was in the VO invariant, not the column mapping.** |
| **UNCHANGED** | `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/PostalCodesEntity.java` | `@Column(name = "CODPAIS", length = 3)` stays. The cell holds alpha-2 padded by trailing space (e.g. `"IT "`); `TrimmedStringConverter` strips it. **R1's user clarification makes this the right column AND the right shape — the column name and length were always correct; the value format inside was the wrong inference.** |
| **UNCHANGED** | `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/repository/PostalCodesJpaRepository.java` | `WHERE codpais = :codpais` stays. Production will need an `UPPER(codpais) = UPPER(:codpais)` wrapper for the `Modern_Spanish_CI_AS` collation — but the user's decision says the column is stored in uppercase already, so equality is fine in theory. |

### 5.3 customer/domain (cascade because `CountryCode` is deleted)

| Action | File | Notes |
|---|---|---|
| **MODIFIED** | `customer/src/main/java/com/digalco/erp/customer/domain/valueobjects/CustomerIdentification.java` | `CountryCode countryCode` → `Country countryCode` (one-character rename of field name is optional; suggestion: keep `countryCode` field name, change type to `Country`). The factory `of(...)` parameter type changes; the body is unchanged. The `Objects.requireNonNull(countryCode, "countryCode")` and `require(...)` calls still work because `Country` is a non-null VO. |
| **MODIFIED** | `customer/src/main/java/com/digalco/erp/customer/domain/valueobjects/CustomerAddress.java` | Same field-type change: `CountryCode countryCode` → `Country countryCode`. **Behaviour change in `of(...)`:** the existing `try { CountryCode.valueOf(...) } catch (IllegalArgumentException) { ... }` block becomes `try { new Country(addressCountryCode) }` (no catch — `Country`'s compact constructor throws `InvalidCountryException` which is already a `DomainException`, and the use-case's `catch (DomainException)` translates to `ValidationError`). The `InvalidCustomerException` factory's "`addressCountryCode`" path is retired. |
| **UNCHANGED** | `customer/src/main/java/com/digalco/erp/customer/domain/valueobjects/ResidenceType.java`, `PersonType.java`, `IdentificationType.java`, `BillingType.java`, `TransportType.java`, `CustomerCommercial.java`, `CustomerContact.java`, `Customer.java` | None of them reference `CountryCode`. Verified by `grep -l CountryCode customer/src/main/java/...` returning only `CustomerIdentification.java` + `CustomerAddress.java`. |

### 5.4 customer/application

| Action | File | Notes |
|---|---|---|
| **MODIFIED** | `customer/src/main/java/com/digalco/erp/customer/application/usecase/CustomerMapper.java` | Two surgical changes: (1) `CountryCode fiscalCountry = CountryCode.valueOf(idDto.countryCode().toUpperCase(Locale.ROOT))` becomes `Country fiscalCountry = new Country(idDto.countryCode())` (the `Country` compact constructor trims + upper-cases by contract; the explicit `Locale.ROOT` call is no longer needed). (2) `import com.digalco.erp.shared.domain.valueobjects.CountryCode;` is replaced by `import com.digalco.erp.shared.domain.valueobjects.Country;`. |
| **MODIFIED** | `customer/src/main/java/com/digalco/erp/customer/application/usecase/SyncCustomerUseCaseImpl.java` | New constructor parameter `LocatePostalCodeUseCase`. New step between Map and Persist: build `Country country = new Country(dto.billingAddress().addressCountryCode())`, call `useCase.locate(country, dto.billingAddress().postalCode())`, on `Result.Ok` continue, on `Result.Error(NotFound)` or `Result.Error(Validation)` return `ErrorSincronizacion.ValidationError("ERP Externo no tiene códigos postales para el país <country.code()>")`. On framework exception — `DataAccessException` or similar — let it propagate (parallel to `SyncCustomerUseCaseImpl`'s existing step-3 behaviour where the repository's framework exceptions propagate to the HTTP layer's `@ExceptionHandler`). |

> **Why the country in the lookup is the `billingAddress.addressCountryCode`, not `identification.countryCode`**: the decision says *"enforce that the postal code resolves in Wingest"*. The postal code and the country it's keyed by live in the address. The fiscal country (in `CustomerIdentification`) is a separate concept that does not feed the postal lookup. If they differ (e.g. a Spanish fiscal ID with an Italian billing address), the postal lookup uses the **billing** country. This matches the design precedent (the previous `wingest_postal_codes/design.md` §5.1 says: *"given a `(country, postal code)` pair"* — singular country, no fiscal-vs-billing distinction).

| Action | File | Notes |
|---|---|---|
| **UNCHANGED** | `customer/src/main/java/com/digalco/erp/customer/application/usecase/ErrorSincronizacion.java` | Already sealed; `ValidationError(String message)` is exactly what we need. |
| **UNCHANGED** | `customer/src/main/java/com/digalco/erp/customer/application/ports/ExternalCustomerRepository.java` | Returns domain types only; never sees `Country`. |
| **UNCHANGED** | `customer/src/main/java/com/digalco/erp/customer/application/dto/*.java` | Per the user's decision #6 — DTOs do not change. `CustomerIdentificationDto.countryCode` and `CustomerAddressDto.addressCountryCode` remain `String`. The `@Schema(description = "...alfa-2 (mayúsculas)" ... example = "ES")` Schemas are already correct. |

### 5.5 customer/infrastructure (cascade)

| Action | File | Notes |
|---|---|---|
| **MODIFIED** | `customer/src/main/java/com/digalco/erp/customer/infrastructure/config/CustomerConfiguration.java` | New `@Bean` constructor parameter `LocatePostalCodeUseCase`; forward it into `SyncCustomerUseCaseImpl`. One-line change. The bean itself is produced by `shared/.../config/SharedConfiguration` and made discoverable via the existing `@SpringBootApplication(scanBasePackages = "com.digalco.erp")` in `ErpBridgeApplication.java`. |
| **UNCHANGED** | `customer/src/main/java/com/digalco/erp/customer/infrastructure/http/controller/CustomerController.java` | The error mapper already routes `ValidationError` → 422. No change. |

### 5.6 shared/test + customer/test (heavy)

| Action | File | Notes |
|---|---|---|
| **MODIFIED** | `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/CountryTest.java` | Existing 12+ assertions are on alpha-3 (`new Country("ESP")`, `new Country("808")` for numeric, `new Country("ES1")` etc.). All must be rewritten for alpha-2 — `"ES"`, `"IT"`, no numeric suffix, drop tooShort cases that assert `"ES"` throws. The padding tests need to flip too (`"  ESP  "` → `"  ES  "`). |
| **MODIFIED** | `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/VatNumberTest.java` | The Spanish/Portugal `@Nested` test classes (`Spain`, `Portugal`) assert the regex matches / rejects. After VatNumber becomes a carrier, those classes either DELETED or repurposed as null-guard assertions. The `NullInputs` class is preserved. The `Extensibility.countryCode_exposesEsPt` test (line 113) is DELETED. |
| **MODIFIED** | `shared/src/test/java/com/digalco/erp/shared/domain/exception/DomainExceptionTest.java` | Lines 26 + 56 assert `InvalidVatNumberException is a DomainException` and `carries country and value`. After the exception is reduced to a null-args marker, the "carries country and value" assertion is rewritten. |
| **MODIFIED** | `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/PostalCodesEntityMother.java` | Default `codpais` from `"XXX"` → `"XX"`. Test usages of `withCodpais("ESP")` → `withCodpais("ES")`, `withCodpais("FRA")` → `withCodpais("FR")`, etc. ~5-6 usages. |
| **MODIFIED** | `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/PostalCodesEntityMappingIT.java` | 9 usages of `"ESP"` → `"ES"` plus one `"FRA"` → `"FR"`. The `caseInsensitiveCountryMatch` JPQL assertion `"WHERE UPPER(p.codpais) = UPPER('esp')"` becomes `"... = UPPER('es')"`. |
| **MODIFIED** | `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/repository/WingestPostCodeQueryAdapterTest.java` | 6+ usages of `Country("ESP")` → `Country("ES")`. The Mongo `new Country("ESP")` field (line 40) flips. |
| **MODIFIED** | `shared/src/test/java/com/digalco/erp/shared/application/usecase/LocatePostalCodeUseCaseImplTest.java` | 10+ usages of `new Country("ESP")` → `new Country("ES")`. Projection fixture `new PostalCodeProjection(..., "ESP")` → `..., "ES"`. |
| **MODIFIED** | `shared/src/test/java/com/digalco/erp/shared/infrastructure/config/SharedConfigurationSmokeTest.java` | One usage of `entity.setCodpais("ESP")` (line 80) → `"ES"`. |
| **MODIFIED** | `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/converter/TrimmedStringConverterTest.java` | 4 usages of `"ESP"` → `"ES"` (lines 26, 39, 70, 82). Converter input/output behaviour is unchanged; only fixtures flip. |
| **MODIFIED** | `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/mapper/PostalCodesEntityMapperTest.java` | 5 usages of `"ESP"` → `"ES"` (lines 40, 49, 59, 79, 93). The DisplayName "trims CODPAIS char(3) padding defensively (defence in depth)" stays — the converter still trims. |
| **MODIFIED** | `customer/src/test/java/com/digalco/erp/customer/domain/valueobjects/CustomerAddressTest.java` | All `CountryCode.ES` / `CountryCode.PT` / `CountryCode.valueOf` references → `Country` / `new Country(...)`. The test "the `IllegalArgumentException` from `CountryCode.valueOf` does NOT leak" (line 93) is rewritten to "the `InvalidCountryException` from `new Country(...)` propagates correctly through the use case's `catch (DomainException)`". The `InvalidCustomerException(addressCountryCode)` tests are deleted (the path is gone). |
| **MODIFIED** | `customer/src/test/java/com/digalco/erp/customer/domain/valueobjects/CustomerIdentificationTest.java` | All `CountryCode.ES` references → `Country`. The `InvalidVatNumberException: malformed VAT for ES` test (line 107) is deleted or repurposed (VatNumber no longer rejects malformed values; only null guards). |
| **MODIFIED** | `customer/src/test/java/com/digalco/erp/customer/domain/entities/CustomerTest.java` | ~5 usages of `CountryCode.ES` / `CountryCode.PT` → `Country` / new. |
| **MODIFIED** | `customer/src/test/java/com/digalco/erp/customer/application/usecase/CustomerMapperTest.java` | `assertThat(c.identification().countryCode()).isEqualTo(CountryCode.ES)` → `assertThat(c.identification().countryCode()).isEqualTo(new Country("ES"))`. All four usages in the `@Nested class CountryCodeUpperCasing` (rename to `CountryUpperCasing`). |
| **MODIFIED** | `customer/src/test/java/com/digalco/erp/customer/application/usecase/SyncCustomerUseCaseImplTest.java` | Two surgical changes: (1) `CountryCode.ES` / `CountryCode.PT` references → `Country` (only in fixtures). (2) Add a NEW `@Nested class PostalLookup { ... }` that mocks the new `LocatePostalCodeUseCase` and asserts the four outcomes: `Ok` → continue; `Error(NotFound)` → ValidationError; `Error(Validation)` → ValidationError; `framework exception (DataAccessException)` → propagates. The mock is added to the `setUp()` block as a new `@Mock`. The "InvalidVatNumberException → ValidationError" test continues to work because the InvalidVatNumberException is thrown by the inner VatNumber factory *during* the Map step, before the new postal-code step runs. |
| **UNCHANGED** | `customer/src/test/java/com/digalco/erp/customer/infrastructure/http/controller/CustomerControllerSyncTest.java` | `addressCountryCode: "ES"` in the JSON payload is already alpha-2. No change. |
| **UNCHANGED** | `customer/src/test/java/com/digalco/erp/customer/infrastructure/http/controller/CustomerControllerSecurityTest.java` | Same. |

### 5.7 docs (new ADR + ADR-005 note + AGENTS.md §3 line)

| Action | File | Notes |
|---|---|---|
| **NEW** | `docs/architecture/adr/ADR-006-country-alpha-2-convention.md` | This change's ADR. Captures: (1) the pivot from alpha-3 to alpha-2, (2) the deletion of `CountryCode` enum, (3) `VatNumber` becomes a carrier, (4) the postal-code-lookup is mandatory in `SyncCustomerUseCase`, (5) **the precedent correction vs the archived `wingest_postal_codes` change** (see §13 of this exploration). |
| **MODIFIED** | `docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md` | One sentence at the top of §"Reference-data projections" updates the alpha-3 reference (`Country VO accepts alpha-3 ISO 3166-1` → `Country VO accepts alpha-2 ISO 3166-1`). One sentence at the bottom of §1 context noting the country convention is now alpha-2. Also a new line in the cross-references to `ADR-006`. |
| **MODIFIED** | `docs/architecture/adr/ADR-003-estrategia-construccion-customer.md` | Line 85 (Javadoc example mention of `CountryCode`) is illustrative; the edit is non-blocking but should be flipped to `Country` for consistency. |
| **UNCHANGED** | `docs/architecture/adr/ADR-002-stack-tecnológico.md` | `grep` confirms ADR-002 does not mention `CountryCode` directly (only the country concept in passing). No edit required. |
| **MODIFIED** | `docs/sdd-archive-customer_dto_to_domain.md` | Section §3 (#125 in the table) about `CountryCode.valueOf`'s `IllegalArgumentException` translation is rewritten for the new world (no more `CountryCode`; the path is `Country`'s compact constructor → `InvalidCountryException` → `catch (DomainException)`). Line 54 narrative ("`CountryCode.valueOf`'s `IllegalArgumentException` into `InvalidCustomerException("addressCountryCode")`") becomes historical. This is a docs-update only. |
| **MODIFIED** | `openspec/specs/postal-code-lookup/spec.md` | The `ADDED Requirements` section has `Country('ESP')` references (lines 95, 98, 108, 110, 125, 137, 148–149, 158, 167–178) that must flip to `Country('ES')`. The "Note" at the top may add a "Post-ADR-006" callout. Existing pre-archived spec.md will become a delta layer if the rewrite is non-trivial. |

### 5.8 swagger / customer DTO refresh

| Action | File | Notes |
|---|---|---|
| **UNCHANGED** | `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerIdentificationDto.java` | `@Schema(description = "Código ISO del país fiscal en formato alfa-2 (mayúsculas)", example = "ES")` is already correct under the alpha-2 convention. |
| **UNCHANGED** | `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerAddressDto.java` | Same — `@Schema(description = "Código ISO del país de la dirección postal en formato alfa-2 (mayúsculas). Puede diferir del país fiscal del cliente (identification.countryCode).", example = "ES")` is already correct. **This is why the user said "DTOs do not change" — the Swagger annotations were already written for alpha-2.** |
| **UNCHANGED** | `customer/src/main/java/com/digalco/erp/customer/infrastructure/http/controller/CustomerController.java` | `@ApiResponse(responseCode = "422", description = "Error de validación de regla de negocio")` already covers the new postal-code case. May need a one-line `@ApiResponse` addition or description clarification if the proposal wants the spec to call out the new behaviour explicitly. |

---

## 6. Affected Areas (call-site inventory)

> Every reference to `CountryCode`, `new CountryCode(...)`, `Country.valueOf`,
> `InvalidVatNumberException`'s country+value payload, and `Country.code()`
> from code outside `openspec/` (since openspec docs are out of scope until
> proposal phase).

### 6.1 `CountryCode` (DELETE; replacement = `Country`)

**Counts (verified by `grep -rn 'CountryCode\|InvalidVatNumberException' /Users/apple/workspace/erp --include='*.java' | wc -l`):**

| Region | Files | Hits |
|---|---|---|
| `shared/src/main/` | 4 | ~25 |
| `customer/src/main/` | 5 (DTOs) + 2 (domain) + 1 (usecase) = 8 effective | ~17 |
| `customer/src/test/` | 6 | ~30 |
| `shared/src/test/` | 2 | ~13 |
| `docs/` | 2 (`ADR-003`, `sdd-archive-customer_dto_to_domain`) | 4 |

**Classified call-site inventory** (every grep hit, classified for disposition):

| File | Lines | Current usage | Disposition |
|---|---|---|---|
| `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/CountryCode.java` | 17–22 | The enum itself | **DELETE file** |
| `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/Country.java` | 12 | Javadoc `{@link CountryCode}` | **UPDATE** — drop the `{@link CountryCode}` reference; the new javadoc compares against `Datom`'s alpha-2 contract instead |
| `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/VatNumber.java` | 3, 11, 17, 19, 24, 31, 38, 43, 46, 55, 59, 61, 65 | `import` + `CountryCode` in javadoc + record component + EnumMap + factory | **REWRITE** — type becomes `Country`; EnumMap + PATTERNS deleted |
| `shared/src/main/java/com/digalco/erp/shared/domain/exception/InvalidVatNumberException.java` | 11, 13, 15, 18, 19, 24, 28 | `import CountryCode` + extends + field + ctor param + `country()` getter | **REDUCE** — null-args marker only |
| `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerAddressDto.java` | 34 | Field name `addressCountryCode` (substring match) | **KEEP** — false positive (the DTO field is `String`; the name is descriptive) |
| `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerContactDto.java` | 15 | `@Schema description` text mentions `addressCountryCode` | **KEEP** — false positive (descriptive prose) |
| `customer/src/main/java/com/digalco/erp/customer/application/usecase/CustomerMapper.java` | 10, 25, 29–30, 55, 98 | `import CountryCode` + javadoc + `CountryCode.valueOf` + `addressCountryCode` field | **REWRITE** lines 10, 25, 29–30, 55 (type change); **KEEP** line 98 (`addressCountryCode` DTO field name) |
| `customer/src/main/java/com/digalco/erp/customer/domain/valueobjects/CustomerAddress.java` | 4, 20–21, 24, 34, 44, 57–58, 62, 65, 75, 81, 84, 86, 88 | `import` + javadoc + ctor param + `valueOf` + IAE catch | **REWRITE** — type changes to `Country`; `valueOf` block becomes `new Country(...)` |
| `customer/src/main/java/com/digalco/erp/customer/domain/valueobjects/CustomerIdentification.java` | 5, 40, 81 | `import` + ctor param | **REWRITE** — type becomes `Country` |
| `customer/src/test/java/com/digalco/erp/customer/application/usecase/CustomerMapperTest.java` | 18, 103, 106, 109, 113, 116 | `import` + `CountryCode.ES` × 4 + nested class name `CountryCodeUpperCasing` | **REWRITE** — type → `Country`; nested class → `CountryUpperCasing` |
| `customer/src/test/java/com/digalco/erp/customer/application/usecase/SyncCustomerUseCaseImplTest.java` | 37, 166, 191 | javadoc reference + `@DisplayName` | **REWRITE** — javadoc + display name lose `InvalidVatNumberException` mention (the test is repurposed; see §9.3) |
| `customer/src/test/java/com/digalco/erp/customer/domain/entities/CustomerTest.java` | 14, 48, 50, 176, 177, 182, 183, 197, 198, 203, 204 | `import` + `CountryCode.ES/PT` × 11 | **REWRITE** — type → `Country`; `new Country("ES")` |
| `customer/src/test/java/com/digalco/erp/customer/domain/valueobjects/CustomerAddressTest.java` | 4, 21, 39, 48, 57, 73, 82, 89, 93, 105, 139, 140, 146 | `import` + javadoc + `CountryCode.ES/PT` + `addressCountryCode` (field-name, false-positive) + 3 `@DisplayName`s | **REWRITE** — type → `Country`; `@DisplayName`s for `addressCountryCode` and `CountryCode.valueOf` retired (the wrapped path is gone) |
| `customer/src/test/java/com/digalco/erp/customer/domain/valueobjects/CustomerIdentificationTest.java` | 11, 40, 61, 66, 81, 100, 114, 115, 123, 141, 152, 167, 180, 193 | `import` + 13 `CountryCode.ES` references | **REWRITE** — type → `Country`; `@DisplayName("InvalidVatNumberException: malformed VAT for ES")` deleted |
| `customer/src/test/java/com/digalco/erp/customer/infrastructure/http/controller/CustomerControllerSecurityTest.java` | 103 | `addressCountryCode: "ES"` (DTO JSON field) | **KEEP** — false positive |
| `customer/src/test/java/com/digalco/erp/customer/infrastructure/http/controller/CustomerControllerSyncTest.java` | 111 | `addressCountryCode: "ES"` (DTO JSON field) | **KEEP** — false positive |
| `shared/src/test/java/com/digalco/erp/shared/domain/exception/DomainExceptionTest.java` | 26, 28, 56, 58–60 | `InvalidVatNumberException` ctor + `@DisplayName("carries country and value")` + FQCN `CountryCode.ES` | **REWRITE** — display name and assertions for the no-payload variant |
| `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/VatNumberTest.java` | 3, 28, 29, 36, 49, 51, 52, 63, 64, 72, 73, 82, 85, 86, 91, 93, 94, 95, 100, 103, 112, 114, 115, 122, 123 | `import` + `@DisplayName` + `VatNumber.of(CountryCode.ES, ...)` × many | **REWRITE** — Spanish/Portugal regex tests DELETED; null-args tests preserved; FQCN flipped to `Country` |
| `docs/architecture/adr/ADR-003-estrategia-construccion-customer.md` | 85 | Javadoc example: `CountryCode country, PhoneNumber phone, Email email` | **UPDATE** — flip to `Country country` for consistency (illustrative, non-functional) |
| `docs/sdd-archive-customer_dto_to_domain.md` | 54, 125 | Narrative history of the `CountryCode.valueOf` wrap | **UPDATE** — rewrite as historical reference to the now-superseded pattern |

**Total: ~80 production-code sites + ~80 test sites + 4 doc references.**
Fan-out is mechanical, but the volume is large.

### 6.2 `InvalidVatNumberException` (REDUCE)

**Counts (verified):** 6 files, ~30 references.

| File | Lines | Current usage | New usage |
|---|---|---|---|
| `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/VatNumber.java` | 3, 55, 61, 65 | Throws on null country or null value **AND** on regex mismatch | Throws only on null country or null value |
| `shared/src/main/java/com/digalco/erp/shared/domain/exception/InvalidVatNumberException.java` | entire file (31 lines) | Carries `CountryCode country` and `String value` | Carries nothing; or accepts `String description` for the null-args case |
| `shared/src/test/java/.../VatNumberTest.java` | 49, 52, 73, 82, 85–87, 91, 94–96, 100, 103 | Spanish/Portugal regex tests + null-args tests | Keep only null-args tests; deleted = ~40 LoC of regex assertions |
| `shared/src/test/java/.../DomainExceptionTest.java` | 26, 28, 56, 58 | "carries country and value" assertions | Rewritten for the no-payload variant |
| `customer/src/test/java/.../CustomerIdentificationTest.java` | 9, 108, 114, 115 | "InvalidVatNumberException: malformed VAT for ES" | **DELETED** (VatNumber no longer validates format) |
| `customer/src/test/java/.../SyncCustomerUseCaseImplTest.java` | 37, 166, 191 | javadoc + `@DisplayName("InvalidVatNumberException → ValidationError")` + comment | **REWRITE** — repurposed: the test now verifies "malformed VAT does NOT throw at use-case boundary (no ValidationError)" |

### 6.3 `Country.code()` and `new Country(...)` (PROVE no other consumers)

Searching the repo for `country.code()` and `new Country(...)`:

| Site | Purpose | Affected by alpha-2 change? |
|---|---|---|
| `WingestPostCodeQueryAdapter.java` lines 53, 60, 71 | Logs `country.code()` (already a String). | YES — the column now holds alpha-2 (was assumed to hold alpha-3). After R1 the assumption flips. |
| `WingestPostCodeQueryAdapter.java` lines 54, 61, 72 | Passes `country.code()` to Spring Data query params. | YES — same. |
| `PostalCodesJpaRepository.java` line 40 | Javadoc note `Country.code()`. | No (docs). |
| `CountryTest.java` lines 34, 40–43, 48–49, 55–57, 111–114 | Test assertions. | YES — rewrite for alpha-2. |
| `LocatePostalCodeUseCaseImplTest.java` line 40 | `new Country("ESP")` fixture. | YES — flip to `"ES"`. |
| `WingestPostCodeQueryAdapterTest.java` line 40 | Same. | YES — flip to `"ES"`. |

**No other consumers.** Confirmed by two greps (`new Country(` returned ~25
matches but only ~6 in `shared/src/main/...`; all are in the same two files
just named). `country.code()` returned ~9 matches, all in the same files.
The postal-code lookup is the SOLE domain consumer.

### 6.4 `InvalidCustomerException("addressCountryCode")` (RETIRE path)

Three tests assert this path exists:

- `CustomerAddressTest.java` line 139 `nullAddressCountryCode_rejected` (already covered; null arg).
- `CustomerAddressTest.java` line 82 `unsupportedCountry_wrappedAsInvalidCustomer` ("FR" → `InvalidCustomerException("addressCountryCode")`). Under the new world, `"FR"` is a valid `Country("FR")`; the wrapping is no longer needed.
- `CustomerAddressTest.java` line 93 `illegalArgumentException_doesNotLeak` — redundant under the new world.

The `CustomerAddress.of(...)` factory's `InvalidCustomerException("addressCountryCode")` path either gets removed (and the `fieldName` enum of failures shrinks) or moves to `CustomerAddressTest.java`'s new "null country → DomainException" test. Both options work; the user's decision does not specify which.

### 6.5 `CODPAIS` / `ESP` / `ITA` / `XXX` / `PRT` / `FRA` (FIXTURE FLIPS in `shared/`)

**Counts (verified by `grep -rn 'CODPAIS\|"ESP"\|"ITA"\|"XXX"\|"PRT"' /Users/apple/workspace/erp/shared --include='*.java' | wc -l`):**

| Region | Files | Hits |
|---|---|---|
| `shared/src/main/` | 4 (`PostalCodesEntity`, `PostalCodesJpaRepository`, `PostalCodeProjection`, `package-info`) | 7 (all docstrings — column name `CODPAIS` only, no value literals) |
| `shared/src/test/` | 9 (Mother + MappingIT + MapperTest + WingestPostCodeQueryAdapterTest + LocatePostalCodeUseCaseImplTest + SharedConfigurationSmokeTest + TrimmedStringConverterTest + CountryTest + `CustomerEntityMother` in customer — but the last is `codidi`, not `codpais`, so false-positive for this classification) | ~50 hits (mostly `"ESP"`) |

**Classified by file (excluding customer/src/test/.../CustomerEntityMother.java:403 which is `codidi`, unrelated):**

| File | Hits | Disposition |
|---|---|---|
| `shared/src/main/.../wingest/entity/PostalCodesEntity.java` | 2 (Javadoc + `@Column(name = "CODPAIS", length = 3, nullable = false)`) | **KEEP** — column name is correct, length=3 is correct (alpha-2 padded) |
| `shared/src/main/.../wingest/entity/package-info.java` | 1 | **KEEP** — column name reference |
| `shared/src/main/.../wingest/repository/PostalCodesJpaRepository.java` | 3 (all Javadoc — `CODPAIS` column name + collation note) | **KEEP** — column name; collation note stays valid |
| `shared/src/main/.../projection/PostalCodeProjection.java` | 1 (`@param countryCode ISO 3166-1 alpha-3 country code from the CODPAIS column`) | **UPDATE** — flip alpha-3 → alpha-2 in the javadoc; column name stays |
| `shared/src/test/.../entity/PostalCodesEntityMother.java` | 1 (default `"XXX"`) + 1 javadoc example (`withCodpais("ESP")`) | **UPDATE** — `"XXX"` → `"XX"`; javadoc → `"ES"` |
| `shared/src/test/.../entity/PostalCodesEntityMappingIT.java` | 9 `"ESP"` + 1 `"FRA"` + 1 `@DisplayName` text | **UPDATE** — all `"ESP"` → `"ES"`, `"FRA"` → `"FR"`, `@DisplayName` text unchanged (column name only) |
| `shared/src/test/.../mapper/PostalCodesEntityMapperTest.java` | 5 `"ESP"` + 1 `@DisplayName` | **UPDATE** — all `"ESP"` → `"ES"`; `@DisplayName` text stays |
| `shared/src/test/.../repository/WingestPostCodeQueryAdapterTest.java` | 13 (`Country("ESP")`, `withCodpais("ESP")`, `.findByCodpaisAndCodpos("ESP", ...)`, etc.) | **UPDATE** — all `"ESP"` → `"ES"` |
| `shared/src/test/.../application/usecase/LocatePostalCodeUseCaseImplTest.java` | 4 (`new Country("ESP")` field + 3 `PostalCodeProjection(..., "ESP")`) | **UPDATE** — all `"ESP"` → `"ES"` |
| `shared/src/test/.../infrastructure/config/SharedConfigurationSmokeTest.java` | 1 (`entity.setCodpais("ESP")`) | **UPDATE** — `"ESP"` → `"ES"` |
| `shared/src/test/.../infrastructure/external/wingest/converter/TrimmedStringConverterTest.java` | 4 (`"ESP"` × 4 — converter input/output) | **UPDATE** — `"ESP"` → `"ES"` (converter behaviour unchanged; fixtures flip) |
| `shared/src/test/.../domain/valueobjects/CountryTest.java` | 12 (all `new Country("ESP")` + numeric `"808"`, `"ES1"`, `"2a4"`) | **REWRITE** — alpha-3 → alpha-2; numeric tests DELETED (numeric is not in alpha-2); padding `"  ESP  "` → `"  ES  "` |

**Notable:** `"ITA"` and `"PRT"` (the other alpha-3 codes mentioned in the
archived design) are NOT present anywhere in the codebase — they appear only
in docs (`openspec/wingest_postal_codes/design.md`, `archive-report.md`,
`spec.md`). The docs are out of scope for this grep but are flagged in
§6.6 below.

**Outside `shared/`:**

| File | Hit | Disposition |
|---|---|---|
| `customer/src/test/java/.../external/wingest/entity/CustomerEntityMother.java:403` | `d.put("codidi", "ESP")` | **KEEP** — `codidi` is a DIFFERENT field (Spanish customer ID type, not country). The `"ESP"` here is the customer's identification-type literal, not a country code. **Verified by reading the file** — the line is part of a 163-field Customer entity mother where `codidi` is the ID type, not country. False positive for this classification. |

### 6.6 Docs (out of grep scope but flagged)

| File | Lines | Content |
|---|---|---|
| `openspec/wingest_postal_codes/explore.md` | 127, 146, 185–186, 189–190, 229, 231, 377 | The original alpha-3 reasoning + the alternatives to other files |
| `openspec/wingest_postal_codes/proposal.md` | 65, 102, 282, 291, 313 | The alpha-3 VO signature + the archived rationale |
| `openspec/wingest_postal_codes/design.md` | 119, 121, 160–161, 234, 237–238, 536, 66, 686, 695, 702, 706 | The full design rationale including the (now-inverted) alpha-3 contract |
| `openspec/wingest_postal_codes/spec.md` | 247, 249, 252 | The spec's ADDED Requirements mentioning alpha-3 ISO |
| `openspec/wingest_postal_codes/tasks.md` | 609 | Mention of the alpha-3 fallback |
| `openspec/wingest_postal_codes/archive-report.md` | 87, 152, 176, 177 | The archive summary noting "ISO 3166 alpha-3 VO" |

These are all historical. The formal correction lives in ADR-006 (§13
below). They are NOT rewritten in this change; they remain as the historical
record of the decision being corrected.

---

## 7. Risks & Gotchas

### 7.1 R1 — Wingest `CODPAIS` column actual contents — **CLOSED** (2026-09-23)

See §2 above. The user's clarification is authoritative: `CODPAIS` is alpha-2
(the queried column), `CODPAIS3` is alpha-3 (informational, never queried).
The `@Column(name = "CODPAIS", length = 3)` mapping is correct. The only fix
needed is at the VO layer (`Country` accepts alpha-2) and the test fixtures
(flip alpha-3 → alpha-2).

### 7.2 R2 — Italy "exists in Wingest" — **LOW RISK**

The user says: *"Italy exists in Wingest (confirm by reading the entity
mother / table inserts)."* The mother uses `"XXX"` as default; there are no
`"IT"` or `"ITA"` fixtures. Two scenarios possible:

- (A) Italy DOES exist in Wingest (`"IT "` stored as 2 chars + 1 space).
  Then the change works as designed.
- (B) Italy does NOT exist (Germany = `"DE"` only, no Italy).
  Then `it.provinceCode = "IT"` for some Italian customer will fail with
  422 "ERP Externo no tiene códigos postales para el país IT". Datom sees
  the 422 and the customer is rejected. This is acceptable behaviour for
  customers without a Wingest counterpart.

The architectural risk is zero either way; the operational risk is "more
422s than expected because Wingest has fewer countries than Datom
sends". The proposal must call this out, but no code change is needed.

### 7.3 R3 — `CountryCode` deletion cascade across `customer/domain/entities/Customer.java`

The aggregate root's identity VO is `CustomerIdentification`. After the
deletion, `Customer.create(...)` continues to work because it accepts
`CustomerIdentification` (which now carries `Country`). **Verified** by
grep — no `Customer.java` reference to `CountryCode`. No impact.

### 7.4 R4 — Spring wiring — `CustomerConfiguration` constructor change

`CustomerConfiguration.syncCustomerUseCase(ExternalCustomerRepository
repository)` becomes `syncCustomerUseCase(ExternalCustomerRepository
repository, LocatePostalCodeUseCase locatePostalCodeUseCase)`. The
`LocatePostalCodeUseCase` bean is produced by `SharedConfiguration` in the
`shared/` module; the `app/` module's `ErpBridgeApplication` has
`scanBasePackages = "com.digalco.erp"` so cross-module `@Bean`s are
discoverable. **Verified by reading the existing wiring seam.** No
additional wiring file needed.

### 7.5 R5 — `LocatePostalCodeUseCase.locate(null, postalCode)` — the `null` Country path

The use-case today does not guard against a `null` country (the `Country`
VO's compact constructor throws `InvalidCountryException(null, ...)` which
extends `DomainException`). After we call `new Country(dto.addressCountryCode())`
in `SyncCustomerUseCaseImpl`, a `null` addressCountryCode throws
`InvalidCountryException`, which the existing `catch (DomainException)`
catches and translates to `ValidationError` → HTTP 422. **No new code in
the use case is needed for the `null` country path.**

For the `null` postalCode path, the existing
`LocatePostalCodeUseCaseImpl.locate(country, null)` short-circuits to
`PostalCodeError.Validation` (verified in
`LocatePostalCodeUseCaseImplTest.java#nullPostalCodeShortCircuitsToValidation`,
line 167). The `SyncCustomerUseCaseImpl` translates that to
`ErrorSincronizacion.ValidationError("postalCode es obligatorio")` → 422.
**Working as designed.**

### 7.6 R6 — H2 `MODE=MSSQLServer` compatibility with the new test fixtures

`PostalCodesEntity.codpais` is `@Column(length=3)` with `TrimmedStringConverter`.
H2 `MODE=MSSQLServer` accepts `"ES"` (2 chars) just as well as `"ESP"`
(3 chars). The IT's existing tests (caseInsensitiveCountryMatch, etc.)
will need to flip the literal `"esp"` → `"es"` in their JPQL — but JPQL's
`UPPER(...)` is collation-independent, so the case-insensitivity assertion
remains valid.

### 7.7 R7 — The archived `Country` (alpha-3) Decision is INVERTED (precedent correction)

The `openspec/wingest_postal_codes/{explore.md, proposal.md, design.md,
spec.md, archive-report.md}` all wrote the alpha-3 convention. ADR-005
inherited it implicitly (its reference-data section mentions `Country` in
passing but does not lock the format). `openspec/specs/postal-code-lookup/spec.md`
reads as "alpha-3". This change must edit each of those + ADR-005, AND
`openspec/wingest_postal_codes/archive-report.md` (line 87 mentions
"ISO 3166 alpha-3 VO"). The proposal must list the docs edits explicitly.

The formal correction lives in ADR-006 (§13 below), which cites the
archived change as the precedent being corrected and explains why the
original mapping was based on the wrong column inference (alpha-3 was
inferred from `@Column(length = 3)` without verifying the live DDL).

### 7.8 Test data proliferation across many sites

The number of `new Country("ESP")` → `new Country("ES")` substitutions is
~30 sites (verified in §6.5). A script-driven substitution (`grep -lE 'new Country\("ESP"\)'` → sed)
makes this mechanical but error-prone (e.g. `'CODPAIS=\'ESP\''` in JPQL
strings). The TDD plan (§9) must list each test individually so the
orchestrator can verify no `Country("ESP")` slips through.

### 7.9 Architectural drift between CustomerIdentification and CustomerAddress country semantics

Today both `CustomerIdentification.countryCode` and `CustomerAddress.countryCode`
are `CountryCode`. After this change, both are `Country` (the same type).
But the user's decision #5 says the **postcode lookup uses the billing
country**, not the fiscal country. The two fields are still semantically
distinct (fiscal vs billing) but typed identically. This is OK — the
existing `@Schema(description = "Puede diferir del país fiscal del
cliente (identification.countryCode)")` on
`CustomerAddressDto.addressCountryCode` already documents this.

### 7.10 `Country.value()` and `Country.code()` accessor names — possible rename

The current record is `record Country(String code)`. The accessor is
`.code()`. Under the user's instruction, the keep-existing-Country VO
means this name stays. Worth flagging as: the field name "code" is generic
(every VO has a `code()`). For a country type, `isoCode()` or `alpha2()`
would be more semantic. The user's decision says reuse existing; the
accessor name stays as `code()`.

### 7.11 Datom's contract for `addressCountryCode`

The Swagger annotation on `CustomerAddressDto.addressCountryCode` says
*"Código ISO del país de la dirección postal en formato alfa-2
(mayúsculas)"*. This is the Datom contract — alpha-2, uppercase. If
Datom sends `"es"` (lowercase) or `"ES"` (uppercase), both are valid;
the `Country` VO's compact constructor upper-cases. If Datom sends an
empty string, the `Country` VO's compact constructor throws
`InvalidCountryException("", "...")` → bubbles to 422. **No edge case
breaks.**

---

## 8. Open Questions / Decisions to Surface

> Order = priority for blocking `sdd-propose`. The user must answer in writing.

### 8.1 R1 (BLOCKING) — **CLOSED** — see §2 above.

### 8.2 Use case invocation point — country source

Use the **billing-address country** (`CustomerAddress.countryCode`) — per
the user's decision #5 indirectly. Alternative: also consult the fiscal
country if billing is missing (out of scope; "billing address is required"
per `CustomerAddress.of`).

### 8.3 Where does the result of `locate(...)` go?

The user's decision #2 says *"on `Result.Error(PostalCodeError.NotFound)` or `Validation`, the use case returns `ErrorSincronizacion.ValidationError(...)` → HTTP 422 with a message that includes the country code and explains 'ERP Externo no tiene códigos postales para este país'."* — but does not specify the exact message format. The proposal must propose one. Suggestion:

```
"Postal code '<postalCode>' no encontrado en el ERP Externo para el país '<country>'"
```

(If the projection already gave back a `city`, mention it. If not, just the
country. Per the user's decision, the projection is **discarded** — the
city is already supplied by Datom — so we don't carry it in the message
either.)

### 8.4 Framework-exception (DataAccessException) handling in the new step

The existing `SyncCustomerUseCaseImpl.execute` only catches
`DomainException`. A JDBC failure from the postal-code adapter
(`DataAccessException` from the Wingest adapter) would propagate to Spring's
`@ExceptionHandler` → generic 500. **Acceptable?** The other modules'
forward plan says framework failures bubble to 503 via a `@RestControllerAdvice`
somewhere — but `CustomerController` does not have such an advice
configured today. The proposal should specify: framework exception during
the new postal-code step propagates as 500 (current Spring default) OR
install a `@RestControllerAdvice` that maps `DataAccessException` → 503.
The latter is cleaner but out of scope for "country → string". The
proposal should pick the former and note the latter as a follow-up.

### 8.5 Order of Map and the new postal-code step

The user's decision #2 says *"between Map and Persist"*. But the new step
uses `dto.billingAddress().postalCode()` directly (raw `String`), NOT the
mapped `CustomerAddress.postalCode()` field. That means:

- Option (a): The lookup uses the raw `dto.billingAddress().addressCountryCode()`
  and `dto.billingAddress().postalCode()` — pre-Map. Saves a redundant
  Country VO construction.
- Option (b): Build `Country country = customer.billingAddress().countryCode()`
  in the post-Map step (Country VO already validated). The arithmetic is
  cheaper but the country `Country` VO is reconstructed redundantly.

**Recommendation: (a) — pre-Map.** Same atomicity, fewer VOs.

### 8.6 `VatNumber` exception: marker or full removal?

Per the user's decision #1: *"Evaluate if `InvalidVatNumberException` should
be deleted or reduced to a null-args marker."* Options:
- (a) **Delete** `InvalidVatNumberException` entirely (no exception; if
  either arg is null, throw `IllegalArgumentException` from the VO — which
  the use-case's `catch (DomainException)` does NOT catch, so a
  `NullPointerException` would escape). Rejected.
- (b) **Reduce** to a null-args marker (thrown only on `country == null`
  or `value == null`). The exception still extends `DomainException` so
  the use case's catch translates it to `ValidationError` → 422. **Recommended.**
- (c) **Keep as-is** with the carrier payload, but ignore the payload in
  the message. Cleaner code; OK if proposal prefers minimal change.

### 8.7 `CustomerAddress.of` IllegalArgumentException catch — retire

The user's decision #5 says resilience: malformed country = 422 not 500.
Under the new world:

- `Country(addressCountryCode)` throws `InvalidCountryException extends DomainException`.
- `CustomerAddress.of`'s catch IllegalArgumentException block becomes redundant (no IAE can fire inside the `try`).
- `CustomerAddress.of` can either (i) keep the try/catch as-is (defensive), or (ii) remove it.
- The existing `InvalidCustomerException(addressCountryCode)` wrapping path becomes unreachable under the new world — but the `InvalidCustomerException(fieldName)` exception class itself remains because other fields (`streetName`, `city`, etc.) still use it.

**Recommendation: (i) keep try/catch as defence-in-depth** (insignificant cost; documents the resilience). Document the redundant path in the Javadoc.

---

## 9. Cross-Cutting Dependencies

| Consumer | Will call | When |
|---|---|---|
| `customer/SyncCustomerUseCaseImpl` | `locatePostalCode(billingCountry, postalCode)` — MANDATORY in this change | In the new `STEP 2b`. |
| (future) `provider/SyncProviderUseCaseImpl` | Same | After RF-5 ships end-to-end |
| (future) `sales/SyncSalesDeliveryNoteUseCaseImpl` | Same — delivery notes carry ship-to | After RF-7 |
| (future) `purchasing/SyncPurchaseDeliveryNoteUseCaseImpl` | Same | After RF-8 |
| (out of scope) `catalog/` | Skip | — |

**Net contract footprint for this change**:
- 1 domain VO invariant change (`Country`).
- 1 domain VO deletion (`CountryCode`).
- 1 domain VO partial-rewrite (`VatNumber` → carrier).
- 1 domain exception partial-rewrite (`InvalidVatNumberException` → marker).
- 1 use case re-wiring (`SyncCustomerUseCaseImpl`).
- 1 `@Bean` constructor change (`CustomerConfiguration`).
- 1 application DTO-mapper change (`CustomerMapper`).
- ~50 test fixture flips (`"ESP"` → `"ES"`) across 9 files.
- 1 ADR (ADR-006).
- 4 docs touch-ups (ADR-005, ADR-003, SPEC archive, delta-spec note).

**Stable for future modules**: the `LocatePostalCodeUseCase` and its
`Result<PostalCodeProjection, PostalCodeError>` shape are unchanged. Future
modules (provider, sales, purchasing) get them for free once they grow
their own `SyncXxxUseCaseImpl`.

---

## 10. TDD Plan (test list, NOT yet written)

> One test per behaviour. Listed in dependency order (red first).

### 10.1 Red-first for the `Country` invariant change (T1)

| File | Test | Behaviour |
|---|---|---|
| `CountryTest` (modified) | `alpha2_accepted` | `new Country("ES")` → `code() == "ES"` |
| `CountryTest` (modified) | `alpha2LowerCase_autoUpperCased` | `new Country("es")` → `"ES"` |
| `CountryTest` (modified) | `alpha2Padded_trimmed` | `new Country("  ES  ")` → `"ES"` |
| `CountryTest` (modified) | `alpha3_rejected` | `new Country("ESP")` throws `InvalidCountryException` |
| `CountryTest` (modified) | `numericCode_rejected` | `new Country("80")` throws (numeric suffix not valid in alpha-2) |
| `CountryTest` (modified) | `null_rejected` | unchanged |
| `CountryTest` (modified) | `whitespaceOnly_rejected` | unchanged (still trim → empty → reject) |

### 10.2 Red-first for `VatNumber` carrier (T2)

| File | Test | Behaviour |
|---|---|---|
| `VatNumberTest` (modified) | `nullCountry_throwsInvalidVat` | unchanged |
| `VatNumberTest` (modified) | `nullValue_throwsInvalidVat` | unchanged |
| `VatNumberTest` (modified) | `esValidFormat_carries` | `VatNumber.of(new Country("ES"), "12345678E")` → record carries; no regex check |
| `VatNumberTest` (modified) | `esMalformed_silentlyCarries` (NEW behaviour) | `VatNumber.of(new Country("ES"), "not-a-vat")` → record carries `("ES", "not-a-vat")`; no exception |
| `VatNumberTest` (deleted) | The old `@Nested Spain` + `@Nested Portugal` regex classes | DELETED (no regex to assert) |

### 10.3 Red-first for the customer use case (T3)

| File | Test | Behaviour |
|---|---|---|
| `SyncCustomerUseCaseImplTest` (modified) | `invalidVatNumber_becomesValidationError` | UNCHANGED — `VatNumber.of(...)` no longer throws on malformed, but DTO has `vatNumber = "123"` and the new behaviour is `"123"` carried silently. The test is repurposed to verify DTO-level malformed VAT still produces a `ValidationError` via... actually, this test may need to flip: under the new world, malformed VAT does NOT throw. The test name becomes misleading. Suggestion: rename to "valid vatNumber is carried as-is" and add a NEW test "malformed vatNumber no longer throws at use-case boundary (no validationError)". |
| `SyncCustomerUseCaseImplTest` (modified) | `invalidName_becomesValidationError` | UNCHANGED — `InvalidNameException` still thrown by `LegalName`. |
| `SyncCustomerUseCaseImplTest` (NEW) | `locate_ok_returnsOk` | `LocatePostalCodeUseCase.locate` returns `Ok(...)` → use case returns `Ok(dto)` after Persistence. |
| `SyncCustomerUseCaseImplTest` (NEW) | `locate_notFound_returnsValidationError` | `locate` returns `Error(NotFound)` → use case returns `ErrorSincronizacion.ValidationError(...)` with message containing the country code; `repository.save` is NEVER called. |
| `SyncCustomerUseCaseImplTest` (NEW) | `locate_validation_returnsValidationError` | `locate` returns `Error(Validation)` → ditto. |
| `SyncCustomerUseCaseImplTest` (NEW) | `locate_frameworkException_propagates` | `locate` throws `DataAccessException` → use case rethrows (HTTP 500 — current Spring default, see Risk §7.4). |
| `CustomerAddressTest` (modified) | `nullAddressCountryCode_stillRejected` | UNCHANGED — `Country(null)` throws `InvalidCountryException`. |
| `CustomerAddressTest` (modified) | `itAddress_accepted` (NEW) | `CustomerAddress.of(..., "15165", "IT")` builds successfully with `Country("IT")`. |
| `CustomerAddressTest` (modified) | `unsupportedCountry_wrappedAsInvalidCustomer` (DELETED — every alpha-2 is valid) | — |
| `CustomerAddressTest` (modified) | `illegalArgumentException_doesNotLeak` (DELETED) | — |

### 10.4 Red-first for the Shared `Country` test variants (T4)

| File | Test | Behaviour |
|---|---|---|
| `LocatePostalCodeUseCaseImplTest` (modified) | All existing scenarios | Same behaviour with `new Country("ES")` instead of `"ESP"`. |
| `PostalCodesEntityMother` (modified) | `defaultFieldValues()` | `"XXX"` → `"XX"`. |
| `PostalCodesEntityMappingIT` (modified) | All 10 scenarios | `"ESP"` → `"ES"`. The `UPPER('esp')` JPQL becomes `UPPER('es')`. |
| `WingestPostCodeQueryAdapterTest` (modified) | All 7 scenarios | `"ESP"` → `"ES"`. The reflection-based `adapterNeverComposesSql` is unchanged. |
| `SharedConfigurationSmokeTest` (modified) | `jpaSliceWorks` | `entity.setCodpais("ESP")` → `"ES"`. |
| `TrimmedStringConverterTest` (modified) | All 4 `"ESP"` literals | `"ES"`. Behaviour unchanged. |
| `PostalCodesEntityMapperTest` (modified) | All 5 `"ESP"` literals | `"ES"`. Behaviour unchanged. |

### 10.5 Smoke / black-box (T5)

| File | Test | Behaviour |
|---|---|---|
| `CustomerControllerSyncTest` (NEW) | `itCustomer_postcodeMissing_returns422` | End-to-end: `MockMvc` POST with `countryCode = "IT"` + `postalCode = "99999"` (no Wingest row). Expect 422 + message includes "IT" and "códigos postales". |

### 10.6 Test strategy summary

- ~12 unit tests for `Country` (mostly rewrites) + ~5 for `VatNumber` (rewrite/deletion)
- ~7 new unit tests for `SyncCustomerUseCaseImpl` (with Mockito on the new `LocatePostalCodeUseCase`)
- ~50 fixture flips across `shared/` tests
- 1 end-to-end MockMvc test for the new 422 path
- 1 ADR (ADR-006)
- 4 docs touch-ups

**Approximate LoC estimate**:
- Production: ~80 LoC (Country invariant + VatNumber carrier + CustomerAddress simplification + CustomerMapper rewrite + SyncCustomerUseCaseImpl new step + CustomerConfiguration bean change + 1 new ADR).
- Tests: ~450 LoC (the ~50 fixture flips + 5 new SyncCustomerUseCaseImpl tests + new MockMvc test + ~12 rewritten Country tests).
- Docs: ~250 LoC (ADR-006 + ADR-005/003/SPEC deltas + spec.md deltas).

**Total: ~780 LoC** — above the 400-line review budget by a factor of ~2x.
**Forecast: medium risk for chained PRs.** Suggest slicing:

- **Slice 1 — Country invariant flip** (alpha-3 → alpha-2 in `Country`, all test flips in `shared/`). ~200 LoC.
- **Slice 2 — CountryCode deletion + VatNumber carrier** (cascade across `customer/` + `shared/`). ~300 LoC.
- **Slice 3 — SyncCustomerUseCase integration** (the new step + the use-case tests). ~180 LoC.
- **Slice 4 — ADR-006 + docs touch-ups**. ~100 LoC.

Total per-slice: ≤ 300 LoC. Under the 400-line budget.

---

## 11. Skill Resolution Feedback

- **Skill loaded via this SKILL.md file.** No `clean-architecture/SKILL.md` invocation in this exploration — but the AGENTS.md §2.1 + §5 + ADR-002 §5 + ADR-005 + ADR-004 §2.2 were all read directly. The precedent rules (domain→pure Java, application→no Spring, infrastructure→has Spring/JPA) are honoured by the proposed placement table (§5).
- **`openspec-convention.md`** read; format mirrors `openspec/wingest_postal_codes/explore.md` 1:1 (status banner + sections).
- **Section headings match `wingest_postal_codes/explore.md`** so the orchestrator's downstream `sdd-propose` can lift the section ordering as-is.
- **Skill registry status**: `tdd-strict` and `swagger-contracts` are placeholder rows in AGENTS.md §8.1 (`*(future)*`); no SKILL.md files exist. Skipped (per AGENTS.md §8.2).

---

## 12. File inventory (REFRESHED — verified by re-grep 2026-09-23)

> Every file that needs to change. Counts reflect the re-run verification.

### 12.1 Production code (`src/main/`)

| Module | File | Action |
|---|---|---|
| `shared` | `domain/valueobjects/Country.java` | MODIFY (invariant flip) |
| `shared` | `domain/valueobjects/CountryCode.java` | DELETE |
| `shared` | `domain/valueobjects/VatNumber.java` | MODIFY (carrier) |
| `shared` | `domain/exception/InvalidVatNumberException.java` | MODIFY (reduce) |
| `customer` | `domain/valueobjects/CustomerIdentification.java` | MODIFY (type change) |
| `customer` | `domain/valueobjects/CustomerAddress.java` | MODIFY (type + behaviour) |
| `customer` | `application/usecase/CustomerMapper.java` | MODIFY (type + factory call) |
| `customer` | `application/usecase/SyncCustomerUseCaseImpl.java` | MODIFY (new step) |
| `customer` | `infrastructure/config/CustomerConfiguration.java` | MODIFY (one line) |
| `shared` | `infrastructure/external/projection/PostalCodeProjection.java` | MODIFY (javadoc: alpha-3 → alpha-2) |

**Production: 10 files (1 delete, 9 modify).**

### 12.2 Tests (`src/test/`)

| Module | File | Action |
|---|---|---|
| `shared` | `domain/valueobjects/CountryTest.java` | MODIFY (heavy rewrite) |
| `shared` | `domain/valueobjects/VatNumberTest.java` | MODIFY (regex classes deleted; null-args kept) |
| `shared` | `domain/exception/DomainExceptionTest.java` | MODIFY (assertions rewritten) |
| `shared` | `application/usecase/LocatePostalCodeUseCaseImplTest.java` | MODIFY (4 fixtures) |
| `shared` | `infrastructure/config/SharedConfigurationSmokeTest.java` | MODIFY (1 fixture) |
| `shared` | `infrastructure/external/wingest/entity/PostalCodesEntityMother.java` | MODIFY (default + javadoc) |
| `shared` | `infrastructure/external/wingest/entity/PostalCodesEntityMappingIT.java` | MODIFY (10 fixtures) |
| `shared` | `infrastructure/external/wingest/converter/TrimmedStringConverterTest.java` | MODIFY (4 fixtures) |
| `shared` | `infrastructure/external/wingest/mapper/PostalCodesEntityMapperTest.java` | MODIFY (5 fixtures) |
| `shared` | `infrastructure/external/wingest/repository/WingestPostCodeQueryAdapterTest.java` | MODIFY (13 fixtures + 1 field) |
| `customer` | `domain/valueobjects/CustomerAddressTest.java` | MODIFY (delete 2 tests + flip 6 assertions) |
| `customer` | `domain/valueobjects/CustomerIdentificationTest.java` | MODIFY (delete 1 test + flip 12 references) |
| `customer` | `domain/entities/CustomerTest.java` | MODIFY (flip 11 references) |
| `customer` | `application/usecase/CustomerMapperTest.java` | MODIFY (flip 4 + rename nested class) |
| `customer` | `application/usecase/SyncCustomerUseCaseImplTest.java` | MODIFY (flip + add 4 new tests) |
| `customer` | `infrastructure/http/controller/CustomerControllerSyncTest.java` | MODIFY (add 1 new e2e test) |

**Tests: 16 files (1 new e2e test, 15 modify).**

### 12.3 Docs

| File | Action |
|---|---|
| `docs/architecture/adr/ADR-006-country-alpha-2-convention.md` | NEW |
| `docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md` | MODIFY (1 section + 1 cross-ref) |
| `docs/architecture/adr/ADR-003-estrategia-construccion-customer.md` | MODIFY (line 85 example) |
| `docs/sdd-archive-customer_dto_to_domain.md` | MODIFY (lines 54, 125 historical) |
| `openspec/specs/postal-code-lookup/spec.md` | MODIFY (alpha-3 → alpha-2 throughout) |

**Docs: 5 files (1 new, 4 modify).**

### 12.4 Total

- Production: **10** files
- Tests: **16** files
- Docs: **5** files
- **Grand total: 31 files** (1 delete, 5 new, 25 modify).

---

## 13. Precedent correction

**The archived `openspec/wingest_postal_codes/` change is partially invalidated by this change.** The formal record is ADR-006 (to be drafted in `sdd-propose`); this section captures the rationale so the orchestrator can author the ADR with full context.

### 13.1 What `wingest_postal_codes` decided

On 2026-09-21, the `wingest_postal_codes` change shipped the `Country` value object with this contract:

> *"ISO 3166-1 alpha-3 country code value object, plus the ISO 3166-1 numeric codes (e.g. `808`)"* — `Country.java` javadoc
>
> *"`Country` VO remains alpha-3 by contract"* — `design.md` §10.2, line 706

The decision was made after a documented debate (`explore.md` §4.2: *"Country code — alpha-2 vs alpha-3"*) that concluded *"Introduce `Country` as a free-form `record Country(String value)` with validation (length=3, alphanumeric upper-case)"*. The rationale was that the bridge needed a metadata country type decoupled from the fiscal `CountryCode` enum (which only knew `ES`, `PT`). Alpha-3 was chosen to match the `CODPAIS3 char(3)` column that was visible in the archived `poblacio` design tables.

### 13.2 Why that decision is being inverted

**The archived decision correctly identified that `Country` should be a free-form VO (good), but it picked the wrong column to look at (alpha-3, the informational `CODPAIS3` column) when it inferred the format (should have been alpha-2, the queried `CODPAIS` column).**

The archived `design.md` §10.2 line 702 explicitly says: *"handles both numeric-padded and alpha-3 because it's never parsed as a number"* — this was an inference from `@Column(length = 3)` without checking the actual cell contents in live Wingest.

Per R1's user clarification (2026-09-23, authoritative):

| Column | Format | Role |
|---|---|---|
| `CODPAIS` | alpha-2 (`ES`, `IT`, `PT`) | The column actually queried |
| `CODPAIS3` | alpha-3 (`ESP`, `ITA`, `PRT`) | Informational; never queried |

Datom sends alpha-2 over the wire. The bridge never needs alpha-3.

### 13.3 What this means for ADR-006

The new ADR (`docs/architecture/adr/ADR-006-country-alpha-2-convention.md`) MUST include:

1. **Statement of the corrected contract**: `Country` accepts ISO 3166-1 alpha-2 (`[A-Z]{2}`), upper-cased on construction. Drops numeric-suffix acceptance (numeric codes were a vestige of the wrong-column inference).
2. **Citation of the precedent being corrected**: `openspec/wingest_postal_codes/{explore.md, proposal.md, design.md, spec.md, archive-report.md}` explicitly chose alpha-3. Reference the line numbers where the alpha-3 contract is asserted (e.g., `design.md` lines 119, 121, 160–161, 234, 237–238, 706).
3. **Explanation of the wrong inference**: `@Column(length = 3)` was read as "the values are 3 chars long" without checking the actual DDL. The column name `CODPAIS` (vs `CODPAIS3`) is the unambiguous signal — `CODPAIS` is the queried column, `CODPAIS3` is informational. The archived change picked the wrong one.
4. **Precedence lesson**: in-repo fixtures cannot substitute for live DDL inspection. When a column declaration is ambiguous between "alpha-N padded" and "alpha-M", the resolution requires either (a) DDL inspection, (b) DBA confirmation, or (c) reading existing prod data — not inference from column metadata.
5. **Datom's contract (unchanged)**: `countryCode` and `addressCountryCode` are alpha-2 strings. The Swagger annotations on `CustomerIdentificationDto` and `CustomerAddressDto` were already written for alpha-2 — the archived design's alpha-3 mapping was always at odds with the wire contract. This change finally aligns the VO with the wire contract.

### 13.4 Which docs to update (beyond ADR-006)

- **ADR-005** (cross-ERP lookup convention): update the alpha-3 mention to alpha-2 in §"Reference-data projections"; add ADR-006 to the cross-references.
- **ADR-003** (customer aggregate strategy): line 85 javadoc example flips `CountryCode` → `Country`.
- **ADR-002** (stack): no change required (verified by grep).
- **`docs/sdd-archive-customer_dto_to_domain.md`**: line 54, line 125 — the `CountryCode.valueOf` narrative becomes historical.
- **`openspec/specs/postal-code-lookup/spec.md`**: the ADDED Requirements scenarios (lines 95–178) flip `Country('ESP')` → `Country('ES')`. The "Note" at the top of the spec should add a "Post-ADR-006" callout.
- **`openspec/wingest_postal_codes/*`**: NOT rewritten in this change. These remain as the historical record of the decision being corrected. ADR-006 cites them.

### 13.5 Open-spec archive discipline

The archived `wingest_postal_codes/` change is **partially invalidated** — the `Country` VO invariant and the test fixtures. It is **not removed**; the archived artifacts remain so the reasoning trail is auditable. The same convention applies here: `openspec/change_contry_code_to_string/` will be archived when this change ships, and the spec delta (or fresh spec) will reflect the alpha-2 contract going forward.

---

## 14. Ready for Proposal

**Status: ok** — no blockers. R1 closed by user clarification (2026-09-23). R2–R6 actionable (recorded in §7 + §8). R7 captured as precedent correction (§13).

### Decisions confirmed by the user (do NOT re-debate in `sdd-propose`):

| # | Decision | Where it lives |
|---|---|---|
| 1 | VatNumber becomes a carrier; only null-args rejected | Decision #1 |
| 2 | Postal-code lookup is MANDATORY in SyncCustomerUseCase; result-error → ValidationError → 422 | Decision #2 |
| 3 | REUSE `shared/domain/valueobjects/Country.java`; flip invariant alpha-3 → alpha-2; update Javadoc | Decision #3 |
| 4 | The queried column is alpha-2 (`CODPAIS`); `CODPAIS3` is informational only (no adapter conversion needed) | Decision #4 (RESOLVED 2026-09-23) |
| 5 | Malformed country = 422 (not 500); works via existing `catch (DomainException)` | Decision #5 |
| 6 | DTOs do NOT change | Decision #6 |
| 7 | TDD strict — red → green → refactor | Decision #7 |
| 8 | No PR creation (single-pr delivery → work-unit commits only) | Decision #8 |

### Tasks for `sdd-propose` to author (not exhaustive):

- T0.1 — VatNumber exception-shape decision (marker vs removal, §8.6).
- T1 — Country VO invariant flip + test rewrite (Slice 1).
- T2 — CountryCode enum deletion + customer/ cascade (Slice 2).
- T3 — VatNumber carrier + CustomerIdentification/Address field-type change (Slice 2 cont'd).
- T4 — SyncCustomerUseCaseImpl new step + test scenarios (Slice 3).
- T5 — CustomerConfiguration `@Bean` constructor signature change (Slice 3).
- T6 — ADR-006 + ADR-005 + ADR-003 + SPEC archive + delta-spec (Slice 4).
- T7 — E2E MockMvc test for the new 422 path (Slice 3).
- T8 — Work-unit commits per the `work-unit-commits` skill; **no PR creation**.

### What the proposal must call out explicitly:

1. **R1 is closed.** The column mapping is correct; only the VO invariant and test fixtures flip. (Was BLOCKING; now RESOLVED.)
2. **The Country invariant pivot supersedes** the previous `wingest_postal_codes` decision (§13).
3. **The `CountryCode` deletion is wide-reaching** (§6.1) and irreversible without re-adding the enum.
4. **The new SyncCustomerUseCase step is mandatory** — turning a previously-200 success into a 422 if Wingest has no row for `(country, postal)`.
5. **Framework exceptions during the new step** propagate as 500 (default Spring behaviour); the proposal must explicitly accept this or author a `@RestControllerAdvice` (§8.4).
6. **Datom's contract** is `countryCode` and `addressCountryCode` are alpha-2 strings (verified in `CustomerIdentificationDto` Swagger annotation: *"en formato alfa-2 (mayúsculas), example = ES"*); no Datom-side changes expected.
7. **ADR-006 must cite the archived `wingest_postal_codes` change as the precedent being corrected** (§13.3) and explain the wrong-column inference that led to the original alpha-3 decision.

### Pre-proposal sanity checks the orchestrator should perform:

1. `git branch --show-current` — confirm we are on `change/change_contry_code_to_string`.
2. `JAVA_HOME=$(/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home)` per AGENTS.md §6.1.
3. Verify no open PR for `change/change_contry_code_to_string` (decision #8).
4. Run `./mvnw -pl shared,customer compile` to confirm today's alpha-3 world compiles (sanity baseline).

---

*End of exploration. No code produced. No file outside `openspec/change_contry_code_to_string/explore.md` modified.*