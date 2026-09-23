# Spec: `postal-code-lookup`

> **Capability**: `postal-code-lookup` (introduced by `wingest_postal_codes`
> 2026-09-21; refined by `change_contry_code_to_string` 2026-09-23)
> **Post-ADR-006** — The original capability was built on the alpha-3
> (`[A-Z0-9]{3}`) Country invariant. After ADR-006, the bridge's Country
> VO now accepts **ISO 3166-1 alpha-2** (`[A-Z]{2}`) only — numeric codes
> are rejected — and the postal-code lookup's country input is normalised
> accordingly. The cascading-fallback lookup behaviour is unchanged; the
> country format invariant is the pivot.
>
> **Cross-module consumers**: RF-4 (customer), RF-5 (supplier),
> RF-7 / RF-8 (sales / purchase delivery notes).
> **Reference-data projection**: per AGENTS.md §2.1 exception clause +
> ADR-005 "Reference-data projections" section.
>
> Architectural rationale: `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md`.
> Precedent correction (why alpha-3 was wrong): ADR-006 §5.
>
> All ADDED Requirements below describe behaviours that are introduced
> by the `change_contry_code_to_string` change (some are pre-existing
> facts re-codified at the spec level for clarity; others are net-new
> requirements such as the mandatory postal-code-lookup step in
> `SyncCustomerUseCase`).

---

## MODIFIED Requirements

### Requirement: Cascading-fallback postal-code lookup

The system SHALL provide a use case
`LocatePostalCodeUseCase.locate(country, postalCode)` that, given a
country and a postal code, returns the matching `PostalCodeProjection`
record (codpos, city, province, country, countryCode). The `country`
parameter MUST be a `Country` value object whose value is the ISO
3166-1 alpha-2 country code in upper case (e.g. `"ES"`, `"IT"`, `"PT"`).
When the postal code is non-null and the country passes the format
invariant enforced by `Country.of(...)`, the use case SHALL orchestrate
a three-step cascading fallback through the `ExternalPostalCodeQuery`
port, in this exact order:

1. **Step 1 — exact match** via `findByFullCode(country, postalCode)`.
2. **Step 2 — prefix match** via `findByPrefix(country, firstTwoChars)`,
   where the `E`-letter variant is resolved INSIDE the adapter (the port
   signature does not see it).
3. **Step 3 — country-only** via `findByCountry(country)`.

When the postal code is null, the use case SHALL NOT invoke any port
method and SHALL return `Result.error(PostalCodeError.Validation)`.

The port SHALL expose THREE independent lookup methods — never a single
parameterized SQL-fragment method:

- `findByFullCode(country, postalCode)` — step 1.
- `findByPrefix(country, prefixTwoDigits)` — step 2.
- `findByCountry(country)` — step 3.

On each step:

- IF the port returns `Optional.of(entry)` → the use case returns
  `Ok(entry)` immediately, without invoking the next step.
- IF the port returns `Optional.empty()` → the use case continues to
  the next step.
- Framework exceptions from the adapter (e.g. JDBC failure) propagate as
  unchecked exceptions; the HTTP layer's `@ExceptionHandler` chain
  translates them.
- IF all three steps return `Optional.empty()` → the use case returns
  `Result.error(PostalCodeError.NotFound)`.

If the country fails the `Country.of(...)` format invariant (null,
whitespace-only, wrong length, non-letters, numeric), the use case
SHALL return `Result.error(PostalCodeError.Validation)` with a message
identifying the offending country — the port is NOT invoked.

(Previously: input country was ISO 3166-1 alpha-3 with optional numeric
suffix `[A-Z0-9]{3}` (e.g. `Country('ESP')`, `Country('808')`); now
alpha-2 ISO 3166-1 `[A-Z]{2}` only per ADR-006, validated by the
`Country` compact constructor.)

**Rationale.** Customer, supplier, sales-delivery-note, and
purchase-delivery-note synchronization (RF-4, RF-5, RF-7, RF-8) all need
to populate the city / province / country fields from a
`(country, postal code)` pair. The cascading fallback compensates for
Wingest's dirty `poblacio` table, where postal codes are stored in mixed
forms (`15165`, `E15165`, with trailing padding from a `char(10)`
column). The three independent port methods preserve a future SQLpyme
adapter's ability to implement the same contract with a single REST call
+ post-filter in Java.

#### Scenario: Exact match returns Ok with no cascade

- **GIVEN** a row in `poblacio` with `CODPAIS='ES'` and `CODPOS` equal
  to `15165` (possibly padded with whitespace if the column is
  `char(10)`)
- **WHEN** `locatePostalCode(Country('ES'), '15165')` is invoked
- **THEN** the use case returns
  `Result.ok(PostalCodeProjection(...))` with the data from that row
- **AND** the port was invoked exactly ONCE, with
  `findByFullCode(Country('ES'), '15165')`
- **AND** the methods `findByPrefix` and `findByCountry` were NOT
  invoked (step 1 resolves)

#### Scenario: Cascade to prefix when exact misses

- **GIVEN** NO exact match for `15165` under `CODPAIS='ES'`
- **AND** a row exists with `CODPOS` starting with the first two
  characters of `15165` (the prefix `15`) under `CODPAIS='ES'`
- **WHEN** `locatePostalCode(Country('ES'), '15165')` is invoked
- **THEN** the use case returns `Result.ok(...)` with the data from
  that row
- **AND** the port was invoked FIRST with
  `findByFullCode(Country('ES'), '15165')`, returning
  `Optional.empty()`
- **AND** the port was invoked SECOND with
  `findByPrefix(Country('ES'), '15')`, returning
  `Optional.of(entry)` (step 2 resolves; step 3 is NOT invoked)

#### Scenario: Cascade to prefix with E-variant

- **GIVEN** step 1 produced no results
- **AND** a row exists in `poblacio` with `CODPOS='E15165'` (prefix
  with uppercase letter `E`) under `CODPAIS='ES'`
- **WHEN** `locatePostalCode(Country('ES'), '15165')` is invoked
- **THEN** the use case returns `Result.ok(...)` with the data from
  that row
- **AND** the match happens because the Wingest adapter's SQL for the
  prefix method includes an `OR LIKE 'E' + :prefijo + '%'` clause (the
  `E`-letter variant lives ENTIRELY inside the adapter; the port only
  exposes `findByPrefix(country, '15')`)

#### Scenario: Cascade to country-only when prefix also misses

- **GIVEN** steps 1 and 2 produced no results
- **AND** AT LEAST one row exists in `poblacio` with `CODPAIS='ES'`
  (any `CODPOS`)
- **WHEN** `locatePostalCode(Country('ES'), '15165')` is invoked
- **THEN** the use case returns `Result.ok(...)` with the first row
  found for that country (deterministic — first by ascending `CODPOS`)
- **AND** the port was invoked in order with `findByFullCode` (empty),
  `findByPrefix('15')` (empty), and `findByCountry(Country('ES'))`
  (step 3 resolves)

#### Scenario: NotFound when all three steps miss

- **GIVEN** NO rows exist in `poblacio` for `CODPAIS='ES'`
- **WHEN** `locatePostalCode(Country('ES'), '15165')` is invoked
- **THEN** the use case returns
  `Result.error(PostalCodeError.NotFound)`
- **AND** the port was invoked three times, in order, returning
  `Optional.empty()` for each (step 1, step 2, step 3)

#### Scenario: Null postal code short-circuits without port calls

- **GIVEN** the caller invokes
  `locatePostalCode(Country('ES'), null)`
- **WHEN** the use case evaluates the input before any port call
- **THEN** NO method on the `ExternalPostalCodeQuery` port is invoked
  (verified via Mockito `verify(query, never())` for all three methods)
- **AND** the use case returns
  `Result.error(PostalCodeError.Validation)` — a "no successful result"
  state without propagating a technical error (no
  `NullPointerException`, no `PostalCodeError.Technical`)

#### Scenario: Country case-insensitive by VO contract

- **GIVEN** the `CODPAIS` column of the `poblacio` table uses the
  collation `Modern_Spanish_CI_AS` (case-insensitive) in production
- **AND** a row with `CODPAIS='ES'` is stored in uppercase
- **AND** the `Country` value object normalizes its value to uppercase
  in its compact constructor
- **WHEN** `locatePostalCode(Country('es'), '15165')` is invoked
- **THEN** the row with `CODPAIS='ES'` matches the filter
  `WHERE CODPAIS = 'ES'`
- **AND** this behavior comes from the `Country` VO's normalization
  contract; the adapter receives the value as `'ES'` and the SQL
  boundary applies `UPPER(codpais) = UPPER(:codpais)` defensively

#### Scenario: Domain, port and projection remain ERP-agnostic

- **GIVEN** the use case `LocatePostalCodeUseCase`, the port
  `ExternalPostalCodeQuery`, and the projection `PostalCodeProjection`
  in the `shared/` module
- **WHEN** their declarations (packages, method signatures, imports)
  are inspected via `grep` over their source files
- **THEN** neither `PostalCodeProjection` nor the port signatures expose
  any details of the Wingest schema
- **AND** NO references to `char(10)`, `CODPOS` / `CODPAIS` /
  `CODPAIS3`, `E`-letter prefixes, or the
  `Modern_Spanish_CI_AS` collation appear in the domain, port, or
  projection types
- **AND** the port `ExternalPostalCodeQuery` declares ONLY types from
  the domain or standard library in its signatures (parameters and
  returns are `Country`, `String`, `PostalCodeProjection`, `Optional`)
  — no JPA annotations, no Spring annotations
- **AND** this invariant protects the future swap to a SQLpyme adapter
  (or any other ERP) without touching the domain, the projection, the
  port, or the use case

---

## ADDED Requirements

### Requirement: Country code format invariant

The system SHALL enforce an ISO 3166-1 alpha-2 format invariant on the
`country` argument accepted by `LocatePostalCodeUseCase.locate(country, postalCode)`
(via the `Country` value object's compact constructor). The accepted
format is exactly two upper-case ASCII letters; anything else MUST be
rejected with a `DomainException` (`InvalidCountryException`) so the
use-case boundary can translate it to a 422. Numeric codes (e.g.
`"808"`), three-letter codes (e.g. `"ESP"`), non-letter characters
(e.g. `"E!"`), and mixed-case input that does not reduce to two
upper-case letters MUST NOT be accepted.

Concretely:

- The country string MUST be trimmed and upper-cased before validation.
- The trimmed, upper-cased value MUST match the regex `^[A-Z]{2}$`.
- IF the country is `null`, empty, whitespace-only, or fails the regex,
  the system MUST throw `InvalidCountryException extends DomainException`
  with a message that identifies the offending input — port calls MUST
  NOT occur.

(Previously: alpha-3 `[A-Z0-9]{3}` with numeric suffix acceptance,
captured in `openspec/wingest_postal_codes/spec.md` and inherited by
ADR-005; superseded by ADR-006 §2.1.)

#### Scenario: Null country is rejected with InvalidCountryException

- **GIVEN** the `Country` value object's compact constructor
- **WHEN** the constructor receives `null` as the country string
- **THEN** the constructor throws `InvalidCountryException` whose
  message indicates `null` is not permitted (e.g. `"country code must
  not be null"`)
- **AND** no port call is made

#### Scenario: Whitespace-only country is rejected as null-equivalent

- **GIVEN** the `Country` value object's compact constructor
- **WHEN** the constructor receives the string `"  "` (two spaces) as
  the country string
- **THEN** the constructor trims the input to `""` and throws
  `InvalidCountryException` with the null-equivalent message (e.g.
  `"country code must not be null"`)
- **AND** no port call is made

#### Scenario: Two-letter uppercase country is accepted

- **GIVEN** the `Country` value object's compact constructor
- **WHEN** the constructor receives `"ES"`
- **THEN** the constructor produces `Country("ES")` and the lookup
  proceeds

#### Scenario: Two-letter lowercase country is auto-uppercased

- **GIVEN** the `Country` value object's compact constructor
- **WHEN** the constructor receives `"it"`
- **THEN** the constructor produces `Country("IT")` (upper-cased) and
  the lookup proceeds
- **AND** the VO does NOT throw

#### Scenario: Three-letter country is rejected

- **GIVEN** the `Country` value object's compact constructor
- **WHEN** the constructor receives `"ESP"`
- **THEN** the constructor throws `InvalidCountryException` whose
  message indicates the value `"ESP"` is not a valid alpha-2 code
  (length != 2)
- **AND** no port call is made

#### Scenario: Non-letter characters are rejected

- **GIVEN** the `Country` value object's compact constructor
- **WHEN** the constructor receives `"E!"`
- **THEN** the constructor throws `InvalidCountryException` whose
  message indicates the value contains a non-letter character
- **AND** no port call is made

#### Scenario: Numeric country is no longer permitted

- **GIVEN** the `Country` value object's compact constructor
- **WHEN** the constructor receives `"808"` (a numeric ISO 3166-1 code
  that the archived alpha-3 invariant accepted)
- **THEN** the constructor throws `InvalidCountryException` whose
  message indicates the value contains a non-letter character
- **AND** no port call is made
- **AND** the previously accepted numeric form (`"808"` was the example
  in the archived alpha-3 contract) is now rejected

---

### Requirement: Country-code substitution in customer

The system SHALL parse the wire fields
`identification.countryCode` and `billingAddress.addressCountryCode`
through the `Country` value object (alpha-2 invariant) when
`CustomerMapper.toDomain(dto)` builds the aggregate. The mapper MUST
NOT use any closed-enum `valueOf(...)` path that would throw
`IllegalArgumentException` for unsupported country codes; the only
country-parsing failure mode MUST be `InvalidCountryException` (a
`DomainException`), which the use case's `catch (DomainException)`
boundary translates to `ErrorSincronizacion.ValidationError(...)` →
HTTP 422.

(Previously: `CustomerMapper.toDomain` called
`CountryCode.valueOf(idDto.countryCode().toUpperCase(...))`; for any
country outside `{ES, PT}` the `IllegalArgumentException` escaped the
use-case boundary and surfaced as HTTP 500. The
`CustomerAddress.of(...)` factory wrapped the same call in a
`try { ... } catch (IllegalArgumentException) { ... }` block that
returned 422 — a known asymmetry closed by this requirement.)

#### Scenario: Italian customer country is parsed by Country VO

- **GIVEN** a `CustomerMapper.toDomain(dto)` call where
  `dto.identification().countryCode() = "IT"` (a 2-letter alpha-2 code
  that was rejected by the previous closed `CountryCode` enum)
- **WHEN** the mapper builds the `Customer` aggregate
- **THEN** the mapper calls `new Country("IT")` and constructs the
  `CustomerIdentification.countryCode` field with `Country("IT")`
- **AND** no exception is thrown
- **AND** no `CountryCode.valueOf(...)` call appears anywhere on the
  call path

#### Scenario: Malformed country at the customer mapper produces ValidationError, not 500

- **GIVEN** a `CustomerMapper.toDomain(dto)` call where
  `dto.identification().countryCode() = "ITA"` (3 letters) or `null`
  or `"X"` (1 letter) or `"E!"` (non-letter)
- **WHEN** the mapper builds the `Customer` aggregate
- **THEN** the `Country` compact constructor throws
  `InvalidCountryException extends DomainException`
- **AND** the `SyncCustomerUseCaseImpl.execute` boundary catches the
  `DomainException` and returns
  `Result.error(ErrorSincronizacion.ValidationError(message))`
- **AND** the HTTP layer maps the `ValidationError` to HTTP 422 (not
  500)
- **AND** the previously observed HTTP 500 path (raw
  `IllegalArgumentException` escaping Spring) is closed

#### Scenario: Asymmetric wrap block in CustomerAddress.of is removed

- **GIVEN** the `CustomerAddress.of(...)` factory previously wrapped
  `CountryCode.valueOf(...)` in `try { ... } catch
  (IllegalArgumentException) { throw InvalidCustomerException(...); }`
- **WHEN** the change is applied
- **THEN** the factory parses the country with `new Country(...)`
  only; the `catch (IllegalArgumentException)` block is removed
- **AND** the only failure mode for an invalid country at the address
  factory is `InvalidCountryException` (a `DomainException`), which
  reaches the use case's existing `catch` unchanged

---

### Requirement: Mandatory postal-code lookup during customer sync

The system SHALL call `LocatePostalCodeUseCase.locate(country, postalCode)`
from `SyncCustomerUseCaseImpl.execute(dto)` AFTER the mapper step and
BEFORE the persist step (the new flow is `Guard → Map →
LocatePostalCode → Persist`). The country for the lookup is the
billing-address country (`dto.billingAddress().addressCountryCode()`),
and the postal code is the raw string
`dto.billingAddress().postalCode()` from the DTO. The projection
returned on `Result.Ok` is discarded — the city is supplied by Datom.

The lookup outcome MUST drive the use-case result as follows:

- `Result.Ok(projection)` → the use case continues to the persist step.
- `Result.error(PostalCodeError.NotFound)` → the use case returns
  `Result.error(ErrorSincronizacion.ValidationError("ERP Externo no
  tiene códigos postales para el país '<X>'"))`, where `<X>` is the
  upper-cased country code.
- `Result.error(PostalCodeError.Validation)` → the use case returns
  `Result.error(ErrorSincronizacion.ValidationError(<original message>))`,
  propagating the validation message verbatim.
- Framework exceptions from the adapter (e.g.
  `org.springframework.dao.DataAccessException`) → propagate unchecked
  to Spring's default handler chain (documented existing Spring
  behaviour, not redesigned by this change).

The HTTP layer's `Result` → response mapping already routes
`ErrorSincronizacion.ValidationError(...)` to HTTP 422 (see the
unchanged `CustomerController.toHttpResponse`); no controller change
is required.

#### Scenario: Postal-code lookup Ok proceeds to persist

- **GIVEN** `SyncCustomerUseCaseImpl.execute(dto)` is invoked with a
  valid customer DTO whose `billingAddress.addressCountryCode` and
  `billingAddress.postalCode` resolve a row in `poblacio`
- **AND** the new `LocatePostalCodeUseCase.locate(country, postalCode)`
  returns `Result.ok(projection)` (any of the three cascade steps)
- **WHEN** the use case executes the LocatePostalCode step
- **THEN** the use case proceeds to the persist step (no early return)
- **AND** the `projection` is NOT propagated to the repository call;
  the city from the DTO is used as-is

#### Scenario: Postal-code NotFound returns 422 with country in message

- **GIVEN** `SyncCustomerUseCaseImpl.execute(dto)` is invoked with a
  valid customer DTO
- **AND** `LocatePostalCodeUseCase.locate(country, postalCode)` returns
  `Result.error(PostalCodeError.NotFound)` (no rows for the country in
  `poblacio`)
- **WHEN** the use case handles the error
- **THEN** the use case returns
  `Result.error(ErrorSincronizacion.ValidationError("ERP Externo no
  tiene códigos postales para el país 'IT'"))` where the country code
  is the upper-cased alpha-2 from the lookup input
- **AND** the HTTP layer maps the result to HTTP 422 with the message
  in the response body
- **AND** the persist step is NOT invoked

#### Scenario: Postal-code Validation error propagates verbatim

- **GIVEN** `SyncCustomerUseCaseImpl.execute(dto)` is invoked with a
  valid customer DTO
- **AND** `LocatePostalCodeUseCase.locate(country, postalCode)` returns
  `Result.error(PostalCodeError.Validation)` with the inner message
  e.g. `"código postal no puede ser vacío"`
- **WHEN** the use case handles the error
- **THEN** the use case returns
  `Result.error(ErrorSincronizacion.ValidationError("código postal no
  puede ser vacío"))` — the original message is preserved verbatim
- **AND** the persist step is NOT invoked

#### Scenario: Framework exception propagates to the HTTP layer

- **GIVEN** `SyncCustomerUseCaseImpl.execute(dto)` is invoked with a
  valid customer DTO
- **AND** the new `LocatePostalCodeUseCase.locate(country, postalCode)`
  call throws `org.springframework.dao.DataAccessException` (or any
  unchecked framework exception from the Wingest adapter)
- **WHEN** the use case executes the LocatePostalCode step
- **THEN** the exception is NOT caught by the use-case's
  `catch (DomainException)` boundary (it is not a `DomainException`)
- **AND** the exception propagates to the existing Spring exception
  resolution chain
- **AND** no `@RestControllerAdvice` mapping is added by this change;
  the framework exception is handled by Spring's default handler
  (documented existing behaviour)

---

### Requirement: VatNumber becomes a carrier

The system SHALL accept any non-null `(country, value)` pair in
`VatNumber.of(Country, String)`. No regex validation is performed at
the bridge. The only failure mode is a null-argument for either
`country` or `value`, which throws `InvalidVatNumberException extends
DomainException`. Malformed VAT strings (e.g. `"not-a-vat"`, an empty
string, or a string that does not match any country's VAT format) MUST
be carried silently to Wingest; the bridge does not reject them.

#### Scenario: VatNumber accepts a non-null (Country, value) pair

- **GIVEN** a `VatNumber.of(country, value)` call with any non-null
  `Country` (e.g. `new Country("ES")`) and any non-null `String` value
  (e.g. `"B12345678"`, `"not-a-vat"`, `""`, `"123"`)
- **WHEN** the factory constructs the `VatNumber`
- **THEN** the factory returns a `VatNumber` instance without throwing
- **AND** the stored `value` equals the input string unchanged (no
  normalisation, no upper-casing, no trimming beyond what the `Country`
  VO enforces)

#### Scenario: VatNumber rejects a null value

- **GIVEN** a `VatNumber.of(country, value)` call where `value == null`
- **WHEN** the factory constructs the `VatNumber`
- **THEN** the factory throws `InvalidVatNumberException extends
  DomainException`
- **AND** the exception carries no `(country, value)` payload
  (the previous payload fields are removed)

#### Scenario: VatNumber rejects a null country

- **GIVEN** a `VatNumber.of(country, value)` call where
  `country == null`
- **WHEN** the factory constructs the `VatNumber`
- **THEN** the factory throws `InvalidVatNumberException extends
  DomainException`
- **AND** the exception carries no `(country, value)` payload

#### Scenario: Malformed VAT does not throw at the bridge boundary

- **GIVEN** `VatNumber.of(new Country("ES"), "not-a-vat")` is invoked
- **WHEN** the factory constructs the `VatNumber`
- **THEN** the factory returns `VatNumber(new Country("ES"),
  "not-a-vat")` silently — no `InvalidVatNumberException`
- **AND** `SyncCustomerUseCaseImpl.execute` does not translate this to
  a `ValidationError`; the malformed value is passed through to the
  customer domain and ultimately to Wingest

---

### Requirement: CustomerIdentification and CustomerAddress accept Country

The system SHALL define both
`CustomerIdentification.countryCode` and `CustomerAddress.countryCode`
as `Country` value objects (alpha-2 ISO 3166-1), not as a closed
`CountryCode` enum. The factory methods
`CustomerIdentification.of(...)` and `CustomerAddress.of(...)` MUST
accept a `Country` (or a string parseable as alpha-2) and pass it
through to the value object unchanged. No `(country, addressCountry)`
distinction exists at the VO level — both fields share the same
`Country` type.

#### Scenario: CustomerIdentification stores a Country

- **GIVEN** a `CustomerIdentification.of(...)` factory call with a
  `Country` argument (e.g. `new Country("IT")`)
- **WHEN** the factory constructs the `CustomerIdentification`
- **THEN** the resulting `customerIdentification.countryCode()` returns
  a `Country` equal to `new Country("IT")`
- **AND** the field type is `Country`, not `CountryCode`

#### Scenario: CustomerAddress stores a Country

- **GIVEN** a `CustomerAddress.of(...)` factory call with a `Country`
  argument (e.g. `new Country("FR")`)
- **WHEN** the factory constructs the `CustomerAddress`
- **THEN** the resulting `customerAddress.countryCode()` returns a
  `Country` equal to `new Country("FR")`
- **AND** the field type is `Country`, not `CountryCode`

---

### Requirement: Wingest adapter passes alpha-2 directly

The system SHALL pass the value of `Country.code()` (already alpha-2)
directly to the Wingest JPA queries
(`findByCodpaisAndCodpos`, `findByCountryPrefijo`,
`findFirstByCodpaisOrderByCodposAsc`, plus the legacy `findByCodpais`
and `findByCodpaisAndCodposWithVarcharCast` if they survive the
refactor). The adapter MUST NOT perform any alpha-2 → alpha-3
conversion (e.g. it MUST NOT prefix, suffix, look up, or translate the
alpha-2 to an alpha-3 counterpart). The entity's `@Column(name =
"CODPAIS", length = 3)` mapping stays — the `char(3)` storage accepts
alpha-2 values padded with a single trailing space; the
`TrimmedStringConverter` strips the padding on read.

The `poblacio.CODPAIS3` column (alpha-3) MUST NOT be mapped to any JPA
field, projection field, or port signature. It is informational only.

#### Scenario: Adapter passes alpha-2 directly to findByCodpaisAndCodpos

- **GIVEN** `WingestPostCodeQueryAdapter.findByFullCode(country,
  postalCode)` is invoked with `country = new Country("ES")` and
  `postalCode = "15165"`
- **WHEN** the adapter invokes the JPA query
- **THEN** the parameter `:codpais` is bound to the String `"ES"`
- **AND** the parameter `:codpos` is bound to `"15165"`
- **AND** the query is `WHERE codpais = :codpais AND codpos = :codpos`
  with no transformation of `:codpais`

#### Scenario: Adapter does not introduce an alpha-2 → alpha-3 lookup

- **GIVEN** the Wingest adapter `WingestPostCodeQueryAdapter`
- **WHEN** the adapter source is inspected via `grep -n 'CODPAIS3\|ISO 3166-1
  alpha-3\|alpha-3' shared/src/main/.../wingest/`
- **THEN** no matches are found in the adapter (no reference to
  `CODPAIS3`, no reference to alpha-3 ISO codes)
- **AND** no projection field or entity field maps `CODPAIS3`

#### Scenario: Country code is logged as alpha-2

- **GIVEN** `WingestPostCodeQueryAdapter.findByFullCode(country, ...)`
  logs the country code at the method entry
- **WHEN** the adapter is invoked with `country = new Country("IT")`
- **THEN** the log line shows `country.code = IT` (alpha-2, no
  conversion, no padding, no transformation)

---

### Requirement: IT customer happy path (alpha-2 acceptance end-to-end)

The system SHALL synchronise a customer whose `billingAddress.countryCode`
is a previously unsupported alpha-2 value (e.g. `"IT"`) end-to-end
without producing an HTTP 500, when the corresponding `(country,
postalCode)` pair resolves in Wingest's `poblacio` table. This is the
case-study that motivated the change: the pre-change behaviour was
HTTP 500 for any country outside `{ES, PT}`; the post-change behaviour
is HTTP 200 if the postal code resolves, HTTP 422 if it does not.

#### Scenario: Italian customer with resolvable postal code returns 200

- **GIVEN** a `POST /api/v1/customers` request with
  `identification.countryCode = "IT"` and
  `billingAddress.addressCountryCode = "IT"` and
  `billingAddress.postalCode = "00100"` (Rome, a real Italian postal
  code)
- **AND** a row in `poblacio` with `CODPAIS='IT'` and `CODPOS='00100'`
- **WHEN** the customer sync request is processed
- **THEN** the response is HTTP 200 with the success body
- **AND** no `IllegalArgumentException` from a closed-enum `valueOf`
  escapes the bridge
- **AND** `Country("IT")` was constructed twice (once in the mapper for
  `identification.countryCode`, once in the use-case for the billing
  address country used by the postal lookup) and both succeeded

#### Scenario: Italian customer with unresolvable postal code returns 422

- **GIVEN** a `POST /api/v1/customers` request with
  `identification.countryCode = "IT"` and
  `billingAddress.addressCountryCode = "IT"` and
  `billingAddress.postalCode = "00100"`
- **AND** NO row in `poblacio` exists for `CODPAIS='IT'`
- **WHEN** the customer sync request is processed
- **THEN** the response is HTTP 422 with the body containing
  `"ERP Externo no tiene códigos postales para el país 'IT'"` (or the
  equivalently worded `ValidationError` message)
- **AND** no HTTP 500 occurs; the malformed-country 500 path is closed

---

## REMOVED Requirements

### Requirement: VatNumber regex invariants for ES and PT

(Reason: the `VatNumber.of(Country, String)` carrier contract is
intentionally format-agnostic. Country-specific VAT format validation
belongs upstream in Datom (the gatekeeper per ADR-001 §2.2 and the
bridge-as-validator-of-posts framing in ADR-006 §1.2) and downstream
in Wingest (which rejects malformed VATs at insert time). Keeping a
bridge-side regex duplicates upstream validation and adds zero
operational value.)

(Migration: none required for current behaviour. If a future
requirement demands bridge-side VAT format validation for a specific
country, it MUST be modelled as a country-specific value object
(`ItVatNumber`, `DeVatNumber`, etc.) per ADR-006 §4.2 #3, not as a
re-introduced regex table inside `VatNumber`. The
`InvalidVatNumberException` payload fields `(country, value)` are
removed; callers that depended on them MUST move to the generic
`DomainException` message contract.)

The previously enforced behaviour, now retired:

- `VatNumber.of(CountryCode.ES, value)` rejected values that did not
  match the Spanish VAT regex `^[A-HN-SSW]\d{8}$`.
- `VatNumber.of(CountryCode.PT, value)` rejected values that did not
  match the Portuguese VAT regex `^\d{9}$`.
- `InvalidVatNumberException` carried `(CountryCode country, String
  value)` as a payload for diagnostic messages.

Both regex matches, the `EnumMap<CountryCode, Pattern>` table, and
the `(country, value)` exception payload are removed.

---

## Verification anchors (extended)

These extend the anchors from `openspec/specs/postal-code-lookup/spec.md`
with anchors derived from the new and modified requirements above. They
are NOT requirements; they are the human-/machine-checkable trace of
the scenarios.

| # | Anchor | Maps to scenario(s) |
|---|--------|---------------------|
| 1 | Unit test `CountryTest#alpha2_accepted_twoLetters_uppercase` | Country format invariant: Two-letter uppercase accepted |
| 2 | Unit test `CountryTest#alpha2_accepted_twoLetters_lowercase_autoUpper` | Country format invariant: Two-letter lowercase auto-uppercased |
| 3 | Unit test `CountryTest#alpha2_rejected_threeLetters_lengthMismatch` | Country format invariant: Three-letter rejected |
| 4 | Unit test `CountryTest#alpha2_rejected_nonLetterCharacter` | Country format invariant: Non-letter characters rejected |
| 5 | Unit test `CountryTest#alpha2_rejected_numeric` | Country format invariant: Numeric country no longer permitted |
| 6 | Unit test `CountryTest#alpha2_rejected_nullAndWhitespace` | Country format invariant: null + whitespace-only rejected |
| 7 | Unit test `CustomerMapperTest#CountryUpperCasing_italianAccepted` | Country-code substitution in customer: Italian customer parsed |
| 8 | Unit test `CustomerMapperTest#invalidCountry_returns422_not500` | Country-code substitution in customer: malformed country 422 not 500 |
| 9 | Unit test `SyncCustomerUseCaseImplTest#PostalLookup_ok_proceedsToPersist` | Mandatory postal-code lookup: Ok proceeds |
| 10 | Unit test `SyncCustomerUseCaseImplTest#PostalLookup_notFound_returnsValidationError` | Mandatory postal-code lookup: NotFound → 422 |
| 11 | Unit test `SyncCustomerUseCaseImplTest#PostalLookup_validation_propagatesVerbatim` | Mandatory postal-code lookup: Validation propagated verbatim |
| 12 | Unit test `SyncCustomerUseCaseImplTest#PostalLookup_frameworkException_propagates` | Mandatory postal-code lookup: framework exception propagates |
| 13 | MockMvc test `CustomerControllerSyncTest#itCustomer_postcodeMissing_returns422` | IT customer unresolvable → 422 |
| 14 | MockMvc test `CustomerControllerSyncTest#itCustomer_postcodeResolves_returns200` (target) | IT customer happy path → 200 |
| 15 | Unit test `VatNumberTest#of_anyNonNullPair_carriesSilently` (Spanish/Portugal regex nested classes removed) | VatNumber: malformed VAT carried silently |
| 16 | Unit test `VatNumberTest#of_nullValue_throwsInvalidVatNumberException` | VatNumber: null value rejected |
| 17 | Unit test `VatNumberTest#of_nullCountry_throwsInvalidVatNumberException` | VatNumber: null country rejected |
| 18 | Unit test `CustomerIdentificationTest#countryCode_isCountry_voType` | CustomerIdentification/CustomerAddress accept Country |
| 19 | Unit test `CustomerAddressTest#countryCode_isCountry_voType` | CustomerIdentification/CustomerAddress accept Country |
| 20 | `grep -rn 'CODPAIS3\|alpha-3 ISO' shared/src/main/.../wingest/` returns empty | Wingest adapter passes alpha-2 directly |
| 21 | `grep -rn 'CountryCode' shared/src/main customer/src/main` returns 0 results | (Precedent deletion) |
| 22 | `grep -rn 'InvalidVatNumberException' customer/src/main` returns 0 production references (test fixtures updated) | (Precedent reduction) |
| 23 | Scenario 1 of the original cascading-fallback lookup flips `Country('ESP')` → `Country('ES')` in `LocatePostalCodeUseCaseImplTest` | Modified Requirement: cascading-fallback scenarios alpha-2 |
| 24 | Scenario 7 of the original case-insensitive scenario flips `Country('esp')` / `CODPAIS='ESP'` → `Country('es')` / `CODPAIS='ES'` | Modified Requirement: cascading-fallback case-insensitive scenario |

---

## Cross-references (extended)

- **ADR-006 §1.1** (the IT-crash root cause) — the asymmetry between
  `CustomerMapper.toDomain` (no IAE wrap → 500) and
  `CustomerAddress.of(...)` (IAE wrap → 422) that this delta closes.
- **ADR-006 §2** (decisions) — the full set of coupled changes that
  this delta implements at the spec level.
- **ADR-006 §5** (precedent correction) — the formal record that the
  archived `wingest_postal_codes` change's alpha-3 decision is
  superseded.
- **ADR-001 §2.2** (bridge is stateless) and ADR-001 §2.4
  (`Result<T, ErrorSincronizacion>` error model) — the architectural
  frame the new mandatory postal-code step extends.
- **ADR-002 §5** (Clean Architecture three-layer split) — confirms that
  the domain changes (delete `CountryCode`, reduce `VatNumber`, refine
  `Country`) live in `shared/domain/valueobjects/` and
  `shared/domain/exception/`, with no Spring / JPA imports; the
  application-layer change lives in
  `customer/application/usecase/SyncCustomerUseCaseImpl.java` (no
  Spring annotations) and the infrastructure change is a one-line
  constructor parameter in `customer/infrastructure/config/CustomerConfiguration.java`.
- **AGENTS.md §4.2** (mandatory Swagger annotations) — the existing
  `@Schema(description = "en formato alfa-2 (mayúsculas)", example =
  "ES")` on `CustomerIdentificationDto.countryCode` and
  `CustomerAddressDto.addressCountryCode` already declares the
  alpha-2 wire contract; no DTO change is required by this delta.
- **SPEC.md RF-4** (Customer Synchronization) — the customer-level
  requirement this delta serves by replacing the pre-change 500 with a
  correct 422 / 200 outcome.
- **`openspec/wingest_postal_codes/spec.md`** — the historical spec
  whose ADDED Requirements scenarios (`Country('ESP')`, etc.) this
  delta supersedes at the `postal-code-lookup` capability level.

---

*End of delta. Status: ready for design (`sdd-design`).*