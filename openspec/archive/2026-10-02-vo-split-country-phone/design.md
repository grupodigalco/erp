# Design: `vo-split-country-phone` — Split `Country` into `CountryCode + Country`; decouple `PhoneNumber` from country

> Change: `vo-split-country-phone`
> Artifact store: **openspec** — file: `openspec/vo-split-country-phone/design.md`
> TDD mode: **ACTIVE** (AGENTS.md §5). Red → green → refactor per slice.
> Delivery: `single-pr` → 4 work-unit commits on a feature branch; **no PR creation**.
> Pace: interactive · Review policy: 400 changed lines per commit.
> Cite: `openspec/vo-split-country-phone/explore.md`, `openspec/vo-split-country-phone/proposal.md`,
> `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md`.

---

## 1. Architecture overview

The bridge splits the single `Country(String code)` value object into a
**two-tier hierarchy** (`CountryCode` leaf + `Country` composite) and pulls
the redundant `(country, prefix)` pair off `PhoneNumber` into a standalone
`PhonePrefix` leaf. `VatNumber` is reduced to the minimal carrier per
ADR-006 §1.4. The user-visible wire contract (DTO field shapes) changes
additions, but the customer-sync capability contract is unchanged.

```
shared/src/main/java/com/digalco/erp/shared/
├── domain/
│   ├── exception/
│   │   ├── InvalidCountryException.java          UNCHANGED — used by CountryCode.create(...)
│   │   ├── InvalidPhoneNumberException.java      UNCHANGED — now used by PhoneNumber (subscriberNumber)
│   │   └── InvalidPhonePrefixException.java      NEW    — used by PhonePrefix.create(...)
│   └── valueobjects/
│       ├── CountryCode.java   NEW   — record CountryCode(String value), [A-Z]{2}, ADR-007 two-path
│       ├── PhonePrefix.java   NEW   — record PhonePrefix(String value), \+\d{1,4}, ADR-007 two-path
│       ├── Country.java       REFACTOR — record Country(CountryCode code, String name)
│       ├── PhoneNumber.java   REFACTOR — record PhoneNumber(PhonePrefix prefix, String subscriberNumber)
│       └── VatNumber.java     REFACTOR — record VatNumber(CountryCode code, String value)   ← Country → CountryCode
└── application/
    └── dto/
        └── CountryDto.java    NEW   — record CountryDto(String countryCode, String name)

customer/src/main/java/com/digalco/erp/customer/
├── domain/valueobjects/
│   ├── CustomerIdentification.java  REFACTOR — Country countryCode → Country country (rename)
│   ├── CustomerAddress.java         REFACTOR — same rename
│   └── CustomerContact.java         REFACTOR — PhoneNumber shape change (no Country field)
├── application/dto/
│   ├── CustomerIdentificationDto.java  REFACTOR — String countryCode → CountryDto country
│   ├── CustomerAddressDto.java         REFACTOR — same shape change
│   └── CustomerContactDto.java         REFACTOR — DROP String phoneCountryCode
└── application/usecase/
    └── CustomerMapper.java          REFACTOR — Country.create(code, name); VatNumber.create(code, vat); PhoneNumber.create(prefix, number)
```

**Behaviour invariants preserved**:

- The postal-code lookup (`LocatePostalCodeUseCase.locate(country, postalCode)`)
  signature is unchanged — it still takes a `Country`. The adapter
  `WingestPostalCodeGateway` reads `country.code().value()` for the SQL filter
  (chain change, not behavioural change).
- The customer entity (`CustomerEntity` + embeddables) is **untouched**.
- The HTTP error mapping (`ErrorSincronizacion.ValidationError` → 422) is unchanged.
- Datom contract is breaking: 3 DTOs grow by 1-2 fields each, the contact DTO loses
  `phoneCountryCode`. Release notes required.**

### 2. Layer-by-layer data flow

```
                       ┌─────────────────────────────────────────────┐
   Datom  ────────────►│ CustomerController.sincronizar              │
   POST /customers     │   @Tag(name = "customer")                   │
                       └─────────────────────────────────────────────┘
                                          │
                                          ▼
                       ┌─────────────────────────────────────────────┐
                       │ CustomerDto  (wire)                          │
                       │   identification.country: CountryDto         │
                       │   billingAddress.country: CountryDto          │
                       │   contact.phonePrefix: String                │
                       │   contact.phoneNumber: String                │
                       └─────────────────────────────────────────────┘
                                          │
                                          │ CustomerMapper.toDomain(dto)
                                          ▼
                       ┌─────────────────────────────────────────────┐
                       │ Customer  (domain aggregate)                 │
                       │   identification.country: Country            │
                       │     .code: CountryCode                          │
                       │     .name: String                             │
                       │   identification.vatNumber: VatNumber         │
                       │     .code: CountryCode                        │
                       │     .value: String                            │
                       │   address.country: Country                    │
                       │   contact.phone: PhoneNumber                  │
                       │     .prefix: PhonePrefix (nullable)           │
                       │     .subscriberNumber: String                 │
                       └─────────────────────────────────────────────┘
                                          │
                                          │ CustomerEntityMapper.toEntity
                                          ▼
                       ┌─────────────────────────────────────────────┐
                       │ CustomerEntity (JPA mirror)                  │
                       │   address.pais: "España"  ← from projection  │
                       │   address.codpais: 0      ← from projection  │
                       │   contact.tel1: "+34 981123456" OR "981123456"│
                       └─────────────────────────────────────────────┘
                                          │
                                          ▼
                       Wingest SQL Server (clientes table)
```

**Two name-sources coexist by design**:

- `Country.name` comes from Datom (DTO) — round-trip in the response.
- `CustomerEntityAddress.pais` comes from Wingest (`PostalCodeProjection.country`)
  — written to the entity column.

The two may diverge (Datom may send `"Spain"`, Wingest has `"España"`). This is
documented in ADR-011 §5 as by-design per the stateless-bridge posture of
ADR-001 §2.2.

---

## 2. Architecture Decisions (the 6 forks + 1 micro-fork, with rationale)

### 2.1 Decision: VatNumber takes CountryCode, not Country

**Choice**: `record VatNumber(CountryCode code, String value)`.
**Alternatives considered**:
- `(a) VatNumber(Country, String)` — keep the name in the carrier.
- **(b) VatNumber(CountryCode, String)` — minimal carrier per ADR-006 §1.4.**

**Rationale**: ADR-006 §1.4 documents VatNumber as a "carrier" — the bridge
performs NO VAT format validation. The country name is operationally unuseful
at the VAT carrier level: the validation happens at Datom (UI) and Wingest
(target gatekeeper). The VatNumber argument is renamed from `country` to `code`
for clarity — the value is a `CountryCode`, not a `Country`.

**Trade-off**: log messages that previously showed `VatNumber(ES, "B12345678")`
now show `VatNumber(CountryCode(ES), "B12345678")` — one level of indirections.
Mitigated by the fact that the caller (`CustomerIdentification.country`) still
carries the full `Country` with name.

### 2.2 Decision: PhonePrefix is nullable inside PhoneNumber

**Choice**: `record PhoneNumber(PhonePrefix prefix, String subscriberNumber)`
where `prefix` may be `null`. If `prefix` is non-null, it is validated `+\d{1,4}`.
**Alternatives considered**:
- (a) `prefix` always required — but a domestic phone number has no international prefix.
- **(b) `prefix` nullable; if non-null, validated — current choice.**

**Rationale**: A `PhoneNumber` may be a domestic number (no prefix typed), an
international number (prefix typed), or anything in between. The bridge
preserves what Datom sent. If `prefix` is non-null, the E.164 format is enforced
(`+\d{1,4}`); if `prefix` is null, the subscriber number is the only invariant.

**Validation**:
```java
public static PhoneNumber create(String prefix, String number) {
    PhonePrefix resolved = (prefix == null || prefix.isBlank())
            ? null
            : PhonePrefix.create(prefix);
    if (number == null || number.isBlank()) {
        throw new InvalidPhoneNumberException("subscriberNumber", number, "must not be blank");
    }
    return new PhoneNumber(resolved, number);
}
```

### 2.3 Decision: CountryDto lives in `shared/application/dto/`

**Choice**: `record CountryDto(String countryCode, String name)` co-located in `shared/`.
**Alternatives considered**:
- (a) `customer/application/dto/CountryDto.java` — co-located with the consumer.
- **(b) `shared/application/dto/CountryDto.java` — mirrors the VO location in shared.**

**Rationale**: ADR-005 §6 establishes that VOs consumed by ≥2 business modules
live in `shared/`. The `Country` VO is currently consumed by customer/; provider/,
sales/, purchasing/ will consume it when their use cases are implemented. The
DTO mirrors the VO location for symmetry — when provider/ comes online, it
reuses the same `CountryDto` without cross-cutting imports.

### 2.4 Decision: `phoneCountryCode` is dropped from the wire

**Choice**: `CustomerContactDto` loses the `String phoneCountryCode` field.
**Alternatives considered**:
- (a) Keep `phoneCountryCode` as a dead-weight field (the bridge ignores it).
- (b) Keep it and validate it against `phonePrefix` (country-prefix consistency check).
- **(c) Drop it entirely — current choice.**

**Rationale**: The phone's country is implicit in the E.164 prefix. Keeping
the country code on the DTO and validating it against the prefix would require
a closed-list mapping (which ADR-006 §3.1 explicitly rejected). Dropping
the field is the consistent posture: the bridge is a stateless pipe, not a
gatekeeper (ADR-001 §2.2). Datom operators who want the phone's country can
inspect the prefix.

### 2.5 Decision: Phone DTO shape is flat (not nested)

**Choice**: `CustomerContactDto.phonePrefix: String`, `CustomerContactDto.phoneNumber: String`.
**Alternatives considered**:
- (a) Nested `record PhoneDto(String prefix, String number)`.
- **(b) Flat two-String shape — current choice.**

**Rationale**: The contact DTO is small (5 fields); nesting a 2-field record
adds ceremony without value. Flat shape is consistent with the rest of the
contact DTO (email, firstName, lastName are all flat Strings). The PhonePrefix
+ subscriberNumber VO is in the domain, not the wire.

### 2.6 Decision: `customerCode` field renamed to `country`

**Choice**: `CustomerIdentification.countryCode` and `CustomerAddress.countryCode`
are renamed to `CustomerIdentification.country` and `CustomerAddress.country`.
Both fields hold the composite `Country` (not the old `CountryCode` enum).
**Alternatives considered**:
- (a) Keep the field name `countryCode` even though it now holds a `Country`.
- **(b) Rename to `country` — current choice.**

**Rationale**: The field name `countryCode` was misleading since before — it held
a `Country` VO (after ADR-006) or a `CountryCode` enum (before). The name was
the old vocabulary; the rename to `country` aligns the field with what it
actually holds. The cost is a mechanical grep-driven update across ~30 sites.

### 2.7 Micro-fork: `applyContact` with `prefix == null`

**Choice**: When `contact.phone().prefix() == null`, the entity `tel1` column
gets just the `subscriberNumber` (no prefix concat).
**Alternatives considered**:
- **(a)** `tel1 = subscriberNumber` — preserves what Datom typed.
- (b) `tel1 = ""` (empty) — destructive.
- (c) Validation error (throw if `prefix == null`).

**Rationale**: The user chose (a). Wingest accepts the number as-is in
`tel1` (the column is `varchar(20)`, opaque). Throwing or emptying would
silently lose data Datom sent. Option (a) is the most conservative.

```java
String tel1 = (contact.phone().prefix() == null)
        ? contact.phone().subscriberNumber()
        : contact.phone().prefix().value() + " " + contact.phone().subscriberNumber();
```

---

## 3. Data Flow

### 3.1 `CustomerMapper.toDomain(dto)` — wire → domain

```
CustomerDto
├── identification: CustomerIdentificationDto
│     country: CountryDto(countryCode: "ES", name: "España")
│     vatNumber: "B12345678"
│     ...
├── billingAddress: CustomerAddressDto
│     country: CountryDto(countryCode: "ES", name: "España")
│     ...
└── contact: CustomerContactDto
      phonePrefix: "+34"
      phoneNumber: "981123456"
      ...

↓ CustomerMapper.toDomain (Spring-free static method)

Country.create(dto.identification.country.countryCode, dto.identification.country.name)
   → Country(CountryCode("ES"), "España")
VatNumber.create(fiscalCountry.code(), dto.identification.vatNumber)
   → VatNumber(CountryCode("ES"), "B12345678")
Country.create(dto.billingAddress.country.countryCode, dto.billingAddress.country.name)
   → Country(CountryCode("ES"), "España")
PhoneNumber.create(dto.contact.phonePrefix, dto.contact.phoneNumber)
   → PhoneNumber(PhonePrefix("+34"), "981123456")
   [or → PhoneNumber(null, "981123456") if phonePrefix was null]

↓ Build VOs

CustomerIdentification.create(code, country, residence, vat, idType, personType, ..., country)
CustomerContact.create(phone, email, firstName, lastName)

↓ Customer.create(...)

Customer (domain aggregate)
```

**Validation order** (each step can throw `DomainException`):
1. `Country.create("ES", "España")` → validates `[A-Z]{2}` + non-blank name.
2. `VatNumber.create(CountryCode("ES"), "B12345678")` → null-guard only.
3. `Country.create("ES", "España")` (address) → same as #1.
4. `PhoneNumber.create("+34", "981123456")` → prefix validates if non-null; number non-blank.
5. The aggregate `Customer.create(...)` validates the composite.

### 3.2 `CustomerMapper.toDto(customer)` — domain → wire (inverse)

```
Customer (domain)
├── identification.country: Country(CountryCode("ES"), "España")
├── billingAddress.country: Country(CountryCode("ES"), "España")
└── contact.phone: PhoneNumber(PhonePrefix("+34"), "981123456")
           [or → PhoneNumber(null, "981123456") if prefix was null]

↓ CustomerMapper.toDto (Spring-free static method)

CountryDto.from(country)
   → CountryDto(countryCode="ES", name="España")
PhoneNumber round-trip:
   contactDto.phonePrefix = (phone.prefix() == null) ? null : phone.prefix().value()
   contactDto.phoneNumber = phone.subscriberNumber()
   → ("+34", "981123456") or (null, "981123456")

↓ CustomerDto (response)
```

**Round-trip invariant**: `toDomain(toDto(c))` and `toDto(toDomain(d))` are
idempotent (modulo the `name` casing — `Country.create` upper-cases the code,
which the response also upper-cases; the `name` is preserved verbatim).

### 3.3 `CustomerEntityMapper.applyContact` — entity write with prefix-null branch

```
contact: CustomerContact (non-null at this point)
contact.phone: PhoneNumber(PhonePrefix("+34"), "981123456")
                                          │
                  ┌───────────────────────┴────────────────────────┐
                  │                                                │
           prefix non-null                                prefix == null
                  │                                                │
                  ▼                                                ▼
   tel1 = "+34" + " " + "981123456"             tel1 = "981123456"
   → "tel1": "+34 981123456"                    → "tel1": "981123456"
                                                  [truncated to 20 chars by VARCHAR(20)]

↓ CustomerEntityContact.setTel1(tel1)
   └→ Wingest SQL: UPDATE clientes SET tel1 = '<tel1>' WHERE codcli = ?
```

The branch is the only behavioural change in `applyContact`. The
`WingestCustomerGateway.save(...)` caller-chain is also broken for the postal-lookup
error message (now `country().code().value()` instead of `countryCode().code()`).

### 3.4 WingestCustomerGateway.save — postal-lookup error message

```
customer.billingAddress.country: Country(CountryCode("ES"), "España")

LocatePostalCodeUseCase.locate(country, postalCode) returns Result.Error(PostalCodeError.NotFound)

↓ WingestCustomerGateway error translation (refactored)
                       │ "ERP Externo no tiene códigos postales para el país '" +
                       │   customer.billingAddress.country().code().value() +
                       │   "'"
                       │ → "ERP Externo no tiene códigos postales para el país 'ES'"

↓ ErrorSincronizacion.ValidationError(message)
   └→ HTTP 422 via CustomerController error mapping (UNCHANGED)
```

**Chain change**:
- Before: `customer.billingAddress().countryCode().code()` (String)
- After: `customer.billingAddress().country().code().value()` (String)

Same value at the SQL filter point — `CountryCode("ES").value()` is `"ES"`.

---

## 4. File Changes (per file, per edit)

### 4.1 `shared/` — VOs and exceptions

| File | Action | Edit | Test |
|------|--------|------|------|
| `shared/.../domain/valueobjects/CountryCode.java` | **CREATE** | `record CountryCode(String value)`. Compact constructor empty (ADR-007). `create(String)` validates `[A-Z]{2}` (trim + upper). `new CountryCode(String)` passthrough. Javadoc: *"ISO 3166-1 alpha-2 country code value object. The static factory upper-cases the input and enforces [A-Z]{2} after normalisation."* | `CountryTest` (NEW `CountryCode` nested class) |
| `shared/.../domain/valueobjects/PhonePrefix.java` | **CREATE** | `record PhonePrefix(String value)`. Compact constructor empty. `create(String)` validates `^\+\d{1,4}$`. `new PhonePrefix(String)` passthrough. Javadoc: *"ITU-T E.164 international dial code. The bridge does NOT validate geography — only format."* | `PhonePrefixTest` (NEW file) |
| `shared/.../domain/exception/InvalidPhonePrefixException.java` | **CREATE** | Extends `DomainException`. Constructor `(String value, String reason)`. Payload análogo a `InvalidCountryException`. | (covered transitively by `PhonePrefixTest`) |
| `shared/.../domain/valueobjects/Country.java` | **REFACTOR** | `record Country(String code)` → `record Country(CountryCode code, String name)`. `code()` returns `CountryCode`. `name()` returns `String`. Compact constructor empty (ADR-007). Two factories: `Country.create(String, String)` and `Country.create(CountryCode, String)`. Javadoc: *"Country = ISO alpha-2 code + human-readable name. Used for billing, fiscal, and address identity."* | `CountryTest` (rewrite of `Country` nested + reuse of nested + addition of name-blank cases) |
| `shared/.../domain/valueobjects/PhoneNumber.java` | **REFACTOR** | `record PhoneNumber(Country country, String prefix, String number)` → `record PhoneNumber(PhonePrefix prefix, String subscriberNumber)`. `prefix` nullable. `subscriberNumber` non-blank. `create(String, String)` and `create(PhonePrefix, String)`. Javadoc: reescrito — sin "country" en el outline. | `PhoneNumberTest` (rewrite: prefix-null cases; subscriberNumber-blank cases) |
| `shared/.../domain/valueobjects/VatNumber.java` | **REFACTOR** | `record VatNumber(Country country, String value)` → `record VatNumber(CountryCode code, String value)`. Argument renamed `country` → `code`. Carrier per ADR-006 §1.4. Compact constructor empty. | `VatNumberTest` (rewrite: CountryCode-flavor fixtures; null-args preserved) |
| `shared/.../domain/exception/InvalidCountryException.java` | **NO CHANGE** | Sigue usado por `CountryCode.create(...)`. | (transitivo) |
| `shared/.../domain/exception/InvalidPhoneNumberException.java` | **NO CHANGE** | Ahora usado por `PhoneNumber` (subscriberNumber). | (transitivo) |

### 4.2 `shared/` — application

| File | Action | Edit | Test |
|------|--------|------|------|
| `shared/.../application/dto/CountryDto.java` | **CREATE** | `record CountryDto(String countryCode, String name)`. `@Schema(description = "...", example = "...")` para cada campo. `@JsonCreator` + `@JsonValue` (si se requiere Jackson-friendly; los records primitivos funcionan out-of-the-box) | (covered by `CustomerMapperTest` round-trip) |

### 4.3 `customer/` — DTOs

| File | Action | Edit | Test |
|------|--------|------|------|
| `customer/.../application/dto/CustomerIdentificationDto.java` | **REFACTOR** | `String countryCode` → `CountryDto country`. `from(CustomerIdentification)`: `CountryDto.from(id.country())`. `@Schema` updated. | (covered by `CustomerMapperTest`) |
| `customer/.../application/dto/CustomerAddressDto.java` | **REFACTOR** | `String addressCountryCode` → `CountryDto country`. `from(CustomerAddress)`: `CountryDto.from(address.country())`. `@Schema` updated. | (covered by `CustomerMapperTest`) |
| `customer/.../application/dto/CustomerContactDto.java` | **REFACTOR** | DROP `String phoneCountryCode`. Remaining: `String phonePrefix, String phoneNumber, String email, String contactPersonFirstName, String contactPersonLastName`. `from(CustomerContact)`: `phone.prefix() == null ? null : phone.prefix().value()`, `phone.subscriberNumber()`. | (covered by `CustomerMapperTest`) |

### 4.4 `customer/` — domain

| File | Action | Edit | Test |
|------|--------|------|------|
| `customer/.../domain/valueobjects/CustomerIdentification.java` | **REFACTOR** | Field `Country countryCode` → `Country country` (rename). `require(country, "country")` (was `require(countryCode, "countryCode")`). Factory signature unchanged. | `CustomerIdentificationTest` (rewrite) |
| `customer/.../domain/valueobjects/CustomerAddress.java` | **REFACTOR** | Field `Country countryCode` → `Country country`. Factory `create(String, ..., String addressCountryCode, String addressCountryName)` (now takes code + name). | `CustomerAddressTest` (rewrite) |
| `customer/.../domain/valueobjects/CustomerContact.java` | **REFACTOR** | Factory `create(String prefix, String number)` (was `(String phoneCountryCode, String phonePrefix, String phoneNumber)`). | `CustomerContactTest` (rewrite) |

### 4.5 `customer/` — application

| File | Action | Edit | Test |
|------|--------|--------|------|
| `customer/.../application/usecase/CustomerMapper.java` | **REFACTOR** | Imports: drop `Country` raw if not used directly; add `CountryDto`. `Country fiscalCountry = Country.create(idDto.country.countryCode(), idDto.country.name())`. `VatNumber vat = VatNumber.create(fiscalCountry.code(), idDto.vatNumber())`. `PhoneNumber phone = PhoneNumber.create(ctDto.phonePrefix(), ctDto.phoneNumber())`. `toDto` inverse: `CountryDto.from(id.country())`, `phone.prefix() == null ? null : phone.prefix().value()`, `phone.subscriberNumber()`. | `CustomerMapperTest` (rewrite) |

### 4.6 `customer/` — infrastructure (minimal)

| File | Action | Edit | Test |
|------|--------|--------|------|
| `customer/.../infrastructure/external/wingest/mapper/CustomerEntityMapper.java` | **MINIMAL** | (a) `toDomain` placeholders: `new Country("ES")` → `new Country(new CountryCode("ES"), null)`, `new VatNumber(new Country("ES"), "00000000X")` → `new VatNumber(new CountryCode("ES"), "00000000X")`. (b) `applyContact`: branch `prefix == null ? null : prefix.value()` para tel1. (c) `resolveCif`: `id.country().code().value()` (was `id.countryCode().code()`). | `CustomerEntityMapperTest` (rewrite de fixtures) |
| `customer/.../infrastructure/external/wingest/adapter/WingestCustomerGateway.java` | **MINIMAL** | Mensaje error postal-lookup: `customer.billingAddress().country().code().value()` (was `countryCode().code()`). | (transitivo via `WingestCustomerGatewayIT`) |
| `customer/.../infrastructure/external/wingest/repository/WingestPostalCodeGateway.java` | **MINIMAL** | `country.code().value()` para el SQL filter (was `country.code()`). Cadena de acceso cambia, comportamiento idéntico. | `WingestPostalCodeGatewayTest` (fixtures) |

### 4.7 `customer/` — test util

| File | Action | Edit |
|------|--------|------|
| `customer/.../infrastructure/external/wingest/testutil/CustomerMother.java` | **REFACTOR** | (a) `Country fiscalCountry = Country.create(fiscalCountryCode, "España")` (Mother acepta un `countryName` por defecto o hardcoded). (b) `new Country(billingCountryCode)` → `new Country(new CountryCode(billingCountryCode), null)` para `buildWithNullPostalCode`. (c) `PhoneNumber.create("+34", "981123456")` (was `PhoneNumber.create(new Country("ES"), "+34", "981123456")`). |

### 4.8 Controller tests (JSON payload)

| File | Action | Edit |
|------|--------|------|
| `customer/.../infrastructure/http/controller/CustomerControllerSyncTest.java` | **REFACTOR** | JSON payload restructure: `countryCode: "ES"` → `country: { countryCode: "ES", name: "España" }`; DROP `phoneCountryCode`; ensure `phonePrefix`, `phoneNumber` present. |
| `customer/.../infrastructure/http/controller/CustomerControllerSecurityTest.java` | **REFACTOR** | Mismo. |

### 4.9 Docs

| File | Action | Edit |
|------|--------|------|
| `docs/architecture/adr/ADR-011-country-and-phone-vo-split.md` | **CREATE** | See §10 below. |
| `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` | **UPDATE** | §1.4 VatNumber signature; §2.1 Country composite; §7 cross-refs. |

---

## 5. Spring wiring

**No new beans.** `CountryCode`, `PhonePrefix`, `CountryDto` are all plain
records (no Spring annotation). The existing `@SpringBootApplication(scanBasePackages = "com.digalco.erp")`
in `app/.../ErpBridgeApplication.java` already discovers everything; the
domain VOs and exceptions are not Spring beans either, so no wiring change.

`WingestPostalCodeGateway` constructor signature is unchanged
(`PostalCodesJpaRepository springData`); the only change is the chain of access
inside `findBy*(...)` methods.

`CustomerEntityMapper` is a static utility class — no Spring bean.

`CustomerMapper` is also a static utility class — no Spring bean.

**Constructor injection only** — no `@Autowired` on fields, no `@Service`
on `SyncCustomerUseCaseImpl` (clean-architecture skill diagnostic, AGENTS.md §2.1).

---

## 6. TDD test plan (RED → GREEN → REFACTOR per file)

> Per AGENTS.md §5 — one test per behavior, RED-first. ~14 affected test files.
> New tests are marked `(NEW)`. Tests that continue passing unchanged are `(KEEP)`.

### 6.1 `shared/src/test/.../valueobjects/CountryCodeTest.java` (NEW)

| Test | Phase | Anchor |
|------|-------|--------|
| `upperAlpha2_accepted` (`"ES"`) | RED | CountryCode format invariant: 2-letter uppercase |
| `lowerAlpha2_autoUpperCased` (`"es"` → `"ES"`) | RED | Trim + upper-case |
| `padded_trimmed` (`"  ES  "`) | RED | Trim |
| `tooShort_rejected` (`"E"`) | RED | Length 2 only |
| `tooLong_rejected` (`"ESPA"`, `"ESP"`) | RED | Length 2 only |
| `nonAlpha_rejected` (`"E!"`, `"ES1"`) | RED | Non-letter rejected |
| `null_rejected` | RED | Null rejected |
| `whitespaceOnly_rejected` (`""`, `"   "`) | RED | Whitespace-only rejected |
| `sameCanonicalForm_equal` (record equality) | RED | Equality |
| `bypassConstruction_preservesVerbatim` (`new CountryCode("es")` ≠ `new CountryCode("ES")`) | RED | ADR-007 bypass canonical |

### 6.2 `shared/src/test/.../valueobjects/PhonePrefixTest.java` (NEW)

| Test | Phase | Anchor |
|------|-------|--------|
| `validPrefix_accepted` (`"+34"`, `"+351"`, `"+1"`) | RED | Format matches `+<1-4 digits>` |
| `nonDigit_rejected` (`"+abc"`) | RED | Non-digit rejected |
| `missingPlus_rejected` (`"34"`) | RED | Plus prefix required |
| `tooLong_rejected` (`"+12345"`) | RED | Max 4 digits |
| `empty_rejected` (`""`) | RED | Empty rejected |
| `null_rejected` | RED | Null rejected |
| `bypassConstruction_preservesVerbatim` | RED | ADR-007 bypass |

### 6.3 `shared/src/test/.../valueobjects/CountryTest.java` (rewrite)

The existing `CountryTest` tests the leaf alpha-2 invariants. The new
`Country` is a composite, so the test rewrites to cover:

| Test | Phase | Anchor |
|------|-------|--------|
| `Country_create_codeStringNameString_accepted` (`Country.create("ES", "España")`) | RED | Factory with primitives |
| `Country_create_codeCodeNameString_accepted` (`Country.create(new CountryCode("ES"), "España")`) | RED | Factory with pre-built VOs |
| `Country_create_nullCode_throws` | RED | Null code rejected |
| `Country_create_nullName_throws` | RED | Null name rejected |
| `Country_create_blankName_throws` (`""`, `"   "`) | RED | Blank name rejected |
| `Country_code_returnsCountryCode` (`country.code().value()` is `"ES"`) | RED | Accessor returns CountryCode |
| `Country_name_returnsString` | RED | Accessor returns String |
| `Country.equals_canonicalFieldsEqual` (same name + same code as `country` → equal) | RED | Equality |
| `bypassConstruction_nullName` (`new Country(new CountryCode("ES"), null)`) | RED | ADR-007 allows null in bypass |

### 6.4 `shared/src/test/.../valueobjects/PhoneNumberTest.java` (rewrite)

| Test | Phase | Anchor |
|------|-------|--------|
| `create_prefixStringNumberString_accepted` (`"+34"`, `"981123456"`) | RED | Factory with primitives |
| `create_prefixStringNullNumberString_accepted` (`null`, `"981123456"`) | RED | Nullable prefix |
| `create_prefixBlankNumberString_accepted` (`""`, `"981123456"`) | RED | Blank prefix treated as null |
| `create_prefixMalformed_throws` (`"+abc"`) | RED | Format check on prefix |
| `create_numberNull_throws` | RED | Sub-number non-blank |
| `create_numberBlank_throws` (`""`) | RED | Sub-number non-blank |
| `create_prefixCodeNumberString_accepted` (`create(PhonePrefix("+34"), "981123456")`) | RED | Factory with pre-built VO |
| `create_prefixNullNumberString_accepted` | RED | Nullable prefix with pre-built VO |
| `prefix_returnsPhonePrefix` | RED | Accessor |
| `subscriberNumber_returnsString` | RED | Accessor |
| `bypassConstruction_acceptsAnyPrefix` (`new PhoneNumber(new PhonePrefix("invalid"), "981123")`) | RED | Bypass allows malformed |
| `bypassConstruction_nullPrefix_accepted` (`new PhoneNumber(null, "981123")`) | RED | Bypass allows null |

### 6.5 `shared/src/test/.../valueobjects/VatNumberTest.java` (rewrite)

| Test | Phase | Anchor |
|------|-------|--------|
| `create_codeValue_accepted` (`CountryCode("ES")`, `"B12345678"`) | RED | VatNumber takes CountryCode |
| `create_nullCode_throws` | RED | Null code rejected |
| `create_nullValue_throws` | RED | Null value rejected |
| `equals_canonicalFieldsEqual` | RED | Equality |
| `malformed_silentlyCarried` (`VatNumber.create(CountryCode("ES"), "not-a-vat")` succeeds) | RED | No regex check (ADR-006 §1.4) |

### 6.6 `shared/src/test/.../application/usecase/LocatePostalCodeUseCaseImplTest.java` (mechanical)

`new Country("ES")` → `new Country(new CountryCode("ES"), null)` in fixtures.
Behavior identical. ~10 sites.

### 6.7 `shared/src/test/.../infrastructure/external/wingest/postalcodes/repository/WingestPostalCodeGatewayTest.java` (mechanical)

`new Country("ES")` → `new Country(new CountryCode("ES"), null)`. ~3 sites.

### 6.8 `customer/src/test/.../domain/valueobjects/CustomerIdentificationTest.java` (rewrite)

`new Country("ES")` → `new Country(new CountryCode("ES"), "España")`.
`id.countryCode()` → `id.country()`. ~13 sites.

### 6.9 `customer/src/test/.../domain/valueobjects/CustomerAddressTest.java` (rewrite)

`address.countryCode()` → `address.country()`. ~10 sites.

### 6.10 `customer/src/test/.../domain/valueobjects/CustomerContactTest.java` (rewrite)

`PhoneNumber.create(new Country("ES"), "+34", "981123456")` → `PhoneNumber.create("+34", "981123456")`.
`contact.phone().country()` (no longer exists) → `contact.phone().prefix()`. ~6 sites.

### 6.11 `customer/src/test/.../domain/entities/CustomerTest.java` (rewrite)

~10 sites with the same flip.

### 6.12 `customer/src/test/.../application/usecase/CustomerMapperTest.java` (rewrite)

~10 sites. New round-trip tests:
- `countryDto_roundTrip` — `CountryDto.from(country)` and back.
- `phoneDto_roundTrip` — `contactDto.phonePrefix/Number` round-trip.
- `phoneDto_withNullPrefix` — round-trip preserves null prefix.

### 6.13 `customer/src/test/.../infrastructure/external/wingest/testutil/CustomerMother.java` (rewrite)

~6 sites. The Mother takes `countryName` as a new optional parameter (default `"España"`).

### 6.14 `customer/src/test/.../infrastructure/external/wingest/mapper/CustomerEntityMapperTest.java` (mechanical)

~5 sites with placeholder updates.

### 6.15 `customer/src/test/.../infrastructure/http/controller/CustomerControllerSyncTest.java` (rewrite)

JSON payload: `countryCode: "ES"` → `country: { countryCode: "ES", name: "España" }`.
DROP `phoneCountryCode`. ~5 sites.

### 6.16 `customer/src/test/.../infrastructure/http/controller/CustomerControllerSecurityTest.java` (rewrite)

Same JSON restructure. ~5 sites.

---

## 7. Threat Matrix

```
N/A — no routing, shell, subprocess, VCS/PR automation, executable-file classification, or process-integration boundary.
```

This change is pure Java refactoring + DTO field changes. No CLI, no exec,
no VCS automation beyond the standard `git` operations that the agent is forbidden
from running (per AGENTS.md §10).

---

## 8. Migration / Rollout

**No data migration required.** The H2 test profile is reset between tests;
production DataSource is deferred per AGENTS.md §6.2.

**Wire contract breaking**: 3 DTOs grow by 1-2 fields each, the contact DTO
loses `phoneCountryCode`. Datom must update its caller in lockstep. This is
documented in `proposal.md §7 R1` and `explore.md §5.1`.

**Rollback**: revert the 4 work-unit commits in reverse order (S4 → S3 → S2
→ S1). Cost ~15 minutes.

---

## 9. Open Questions

**None.** All 6 forks resolved (`proposal.md §1` table). Micro-fork
resolved (option (a) per user decision). No new blockers introduced by
this design.

---

## 10. ADR-011 outline

> Full text lives at `docs/architecture/adr/ADR-011-country-and-phone-vo-split.md`
> (created in sdd-apply, Slice 4). This section is the outline that
> sdd-apply will use.

```markdown
# ADR-011: Country + PhoneNumber VO Split

| Campo | Valor |
|---|---|
| Estado | proposed — accepted after apply-submitted |
| Fecha | 2026-10-02 |
| Sustituye a | (extends ADR-006 §4.2(3), which said Country is "intentionally minimal") |
| Decisiones relacionadas | ADR-001, ADR-002, ADR-006, ADR-007 |

## 1. Context
   - Country had 1 field (code); now has 2 (code + name).
   - PhoneNumber had 3 fields (country, prefix, number); now has 2 (prefix, subscriberNumber).
   - VatNumber had (Country, String); now has (CountryCode, String).

## 2. Decision
   - 6 locked decisions (mirror of VatProposal §1 table).

## 3. Rationale
   - Country needs name for round-trip with Datom.
   - PhoneNumber's country field is correlated with prefix; redundancy removed.
   - VatNumber is carrier per ADR-006 §1.4; CountryCode is enough.

## 4. Consequences
   ### 4.1 Positive
   - Country has a name for display, audit, and round-trip.
   - PhoneNumber is minimal; the prefix encodes the country implicitly.
   - VatNumber is the minimal carrier.
   ### 4.2 Negative
   - Wire contract breaking (R1).
   - `Country.name` and `PhonePrefix.value` are round-trip only; no operational consumer.

## 5. Cross-references
   - ADR-001 §2.2 (stateless bridge).
   - ADR-006 §1.4 + §4.2(3) (carrier / minimal country).
   - ADR-007 (two-path construction).
```

---

## 11. Review workload forecast (from `proposal.md §14`)

| Group | Production LoC | Test LoC | Docs LoC | Total |
|---|---|---|---|---|
| Slice 1 (T1+T2+T3+T4+T5) | ~130 | ~160 | — | ~290 |
| Slice 2 (T6+T7+T8+T9+T10) | ~155 | ~190 | — | ~50 |
| Slice 3 (T11+T12) | ~23 | ~30 | — | ~53 |
| Slice 4 (T13+T14) | — | — | ~260 | ~260 |
| **TOTAL** | **~308** | **~380** | **~260** | **~948** |

**Forecast: medium risk** — total ~948 LoC, but each work-unit commit lands
under the 400-line budget. No chained PRs required. Delivery strategy: `single-pr`
with work-unit commits.

**Decision needed before apply: No** (user resolved all forks).

**Chained PRs recommended: No.**

**400-line budget risk: Low** (per-commit).

---

*End of design. No file outside `openspec/vo-split-country-phone/` and
`docs/architecture/adr/ADR-011-country-and-phone-vo-split.md` created.*