# Spec: `postal-code-lookup`

> **Capability**: `postal-code-lookup` (NEW)
> **Change that introduced it**: `wingest_postal_codes`
> **Source spec**: `openspec/wingest_postal_codes/spec.md` (Given/When/Then
> scenarios in Spanish per AGENTS.md §3)
> **Cross-module consumers**: RF-4 (customer), RF-5 (supplier),
> RF-7 / RF-8 (sales / purchase delivery notes)
> **Reference-data projection**: per AGENTS.md §2.1 exception clause +
> ADR-005 "Reference-data projections" section.

---

## Purpose

Provide an ERP-agnostic cascading-fallback postal-code lookup capability
that, given a country and a postal code, returns the matching
`PostalCodeProjection` (codpos, city, province, country, countryCode).
The capability lives in the `shared/` module because it is consumed by at
least four business modules (customer, provider, sales, purchasing) when
they synchronize entities that carry address fields (RF-4, RF-5, RF-7,
RF-8).

The port uses domain types for stable concepts (`Country`) and raw
`String` for transient, runtime-validated inputs (the postal code typed
by the operator). It returns `Optional<PostalCodeProjection>` directly —
no `Result` wrapper — because the projection is read-only reference data
and the use case has no business-level recovery from a JDBC failure
(ADR-005 "Why ports do NOT wrap reference-data reads in `Result<T, E>`").

All Wingest-specific ugliness — the `char(10)` column, the `E`-letter
prefix fallback, the case-insensitive collation lookup, and the
trim-on-read behaviour — lives entirely inside the Wingest adapter. A
future SQLpyme adapter (or any other ERP) can implement the same port
with no changes to the domain, the port, the projection, or the use case.

This capability exists today as a tactical patch to keep the Wingest
integration working while SQLpyme (the future ERP with a proper
postal-codes REST endpoint) is being rolled out.

---

## ADDED Requirements

### Requirement: Cascading-fallback postal-code lookup

The system SHALL provide a use case
`LocatePostalCodeUseCase.locate(country, postalCode)` that, given a
country and a postal code, returns the matching `PostalCodeProjection`
record (codpos, city, province, country, countryCode). When the postal
code is non-null, the use case SHALL orchestrate a three-step cascading
fallback through the `ExternalPostalCodeQuery` port, in this exact
order:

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

- **GIVEN** a row in `poblacio` with `CODPAIS='ESP'` and `CODPOS` equal
  to `15165` (possibly padded with whitespace if the column is
  `char(10)`)
- **WHEN** `locatePostalCode(Country('ESP'), '15165')` is invoked
- **THEN** the use case returns
  `Result.ok(PostalCodeProjection(...))` with the data from that row
- **AND** the port was invoked exactly ONCE, with
  `findByFullCode(Country('ESP'), '15165')`
- **AND** the methods `findByPrefix` and `findByCountry` were NOT
  invoked (step 1 resolves)

#### Scenario: Cascade to prefix when exact misses

- **GIVEN** NO exact match for `15165` under `CODPAIS='ESP'`
- **AND** a row exists with `CODPOS` starting with the first two
  characters of `15165` (the prefix `15`) under `CODPAIS='ESP'`
- **WHEN** `locatePostalCode(Country('ESP'), '15165')` is invoked
- **THEN** the use case returns `Result.ok(...)` with the data from
  that row
- **AND** the port was invoked FIRST with
  `findByFullCode(Country('ESP'), '15165')`, returning
  `Optional.empty()`
- **AND** the port was invoked SECOND with
  `findByPrefix(Country('ESP'), '15')`, returning
  `Optional.of(entry)` (step 2 resolves; step 3 is NOT invoked)

#### Scenario: Cascade to prefix with E-variant

- **GIVEN** step 1 produced no results
- **AND** a row exists in `poblacio` with `CODPOS='E15165'` (prefix
  with uppercase letter `E`) under `CODPAIS='ESP'`
- **WHEN** `locatePostalCode(Country('ESP'), '15165')` is invoked
- **THEN** the use case returns `Result.ok(...)` with the data from
  that row
- **AND** the match happens because the Wingest adapter's SQL for the
  prefix method includes an `OR LIKE 'E' + :prefijo + '%'` clause (the
  `E`-letter variant lives ENTIRELY inside the adapter; the port only
  exposes `findByPrefix(country, '15')`)

#### Scenario: Cascade to country-only when prefix also misses

- **GIVEN** steps 1 and 2 produced no results
- **AND** AT LEAST one row exists in `poblacio` with `CODPAIS='ESP'`
  (any `CODPOS`)
- **WHEN** `locatePostalCode(Country('ESP'), '15165')` is invoked
- **THEN** the use case returns `Result.ok(...)` with the first row
  found for that country (deterministic — first by ascending `CODPOS`)
- **AND** the port was invoked in order with `findByFullCode` (empty),
  `findByPrefix('15')` (empty), and `findByCountry(Country('ESP'))`
  (step 3 resolves)

#### Scenario: NotFound when all three steps miss

- **GIVEN** NO rows exist in `poblacio` for `CODPAIS='ESP'`
- **WHEN** `locatePostalCode(Country('ESP'), '15165')` is invoked
- **THEN** the use case returns
  `Result.error(PostalCodeError.NotFound)`
- **AND** the port was invoked three times, in order, returning
  `Optional.empty()` for each (step 1, step 2, step 3)

#### Scenario: Null postal code short-circuits without port calls

- **GIVEN** the caller invokes
  `locatePostalCode(Country('ESP'), null)`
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
- **AND** a row with `CODPAIS='ESP'` is stored in uppercase
- **AND** the `Country` value object normalizes its value to uppercase
  in its compact constructor
- **WHEN** `locatePostalCode(Country('esp'), '15165')` is invoked
- **THEN** the row with `CODPAIS='ESP'` matches the filter
  `WHERE CODPAIS = 'ESP'`
- **AND** this behavior comes from the `Country` VO's normalization
  contract; the adapter receives the value as `'ESP'` and the SQL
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
  `Modern_Spanish_CI_AS` collation appear
- **AND** the port `ExternalPostalCodeQuery` declares ONLY types from
  the domain or standard library in its signatures (parameters and
  returns are `Country`, `String`, `PostalCodeProjection`, `Optional`)
  — no JPA annotations, no Spring annotations
- **AND** this invariant protects the future swap to a SQLpyme adapter
  (or any other ERP) without touching the domain, the projection, the
  port, or the use case

---

## MODIFIED Requirements

None. This capability is new and does not modify any existing
requirement or behavior.

---

## REMOVED Requirements

None.

---

## RENAMED Requirements

None.

---

## Verification anchors

These are derived from the scenarios above and serve as a checklist at
verify time and code review. They are NOT requirements; they are the
human-/machine-checkable trace of the scenarios.

| # | Anchor | Maps to scenario |
|---|--------|------------------|
| 1 | Unit test `LocatePostalCodeUseCaseImplTest#paso1_resuelve_y_no_cascada` (Mockito) | Scenario 1 |
| 2 | Unit test `LocatePostalCodeUseCaseImplTest#cascada_a_prefijo_dos_digitos` (Mockito) | Scenario 2 |
| 3 | Unit test `LocatePostalCodeUseCaseImplTest#cascada_a_prefijo_con_variante_E` (Mockito) | Scenario 3 |
| 4 | Unit test `LocatePostalCodeUseCaseImplTest#countryFallbackFindsEntry` (Mockito) | Scenario 4 |
| 5 | Unit test `LocatePostalCodeUseCaseImplTest#sin_resultados_devuelve_NotFound` (Mockito) | Scenario 5 |
| 6 | Unit test `LocatePostalCodeUseCaseImplTest#postalCode_null_no_invoke_puerto` (Mockito) | Scenario 6 |
| 7 | Integration test `PostalCodesEntityMappingIT#caseInsensitiveCountryMatch` (H2 `MODE=MSSQLServer`) | Scenario 7 |
| 8 | `grep -r 'CODPOS\|CODPAIS\|char(10)\|Modern_Spanish\|LIKE' shared/src/main/java/com/digalco/erp/shared/{domain,application,application/ports}/` returns empty | Scenario 8 |
| 9 | `grep -r 'org.springframework\|jakarta.persistence' shared/src/main/java/com/digalco/erp/shared/domain/` returns empty | Scenario 8 + clean-architecture skill diagnostic 1 |
| 10 | `grep -r 'com.digalco.erp.shared.infrastructure' shared/src/main/java/com/digalco/erp/shared/application/` returns empty | Scenario 8 + clean-architecture skill diagnostic 2 |
| 11 | Unit test `WingestPostCodeQueryAdapterTest#adapterNeverComposesSql` (reflection grep over the adapter source) | Scenario 8 + SQLpyme-readiness |
| 12 | Integration test `PostalCodesEntityMappingIT#prefixQueryFindsEVariant` (H2 `MODE=MSSQLServer`) | Pins the step-2 `OR LIKE 'E' + :prefijo` SQL clause |

---

## Cross-references

- **Source spec**: `openspec/wingest_postal_codes/spec.md` — the full
  Given/When/Then narrative (in Spanish per AGENTS.md §3) plus the
  pre-T-C9 historical sections.
- **AGENTS.md §2.1** — the exception clause that authorises
  reference-data projections in `infrastructure/projection/`.
- **ADR-005** ("Reference-data projections" section) — formal definition
  of the pattern + the rule "ports do NOT wrap reference-data reads in
  `Result<T, E>`".
- **`skills/clean-architecture/SKILL.md` §5** — the worked example
  encoding the operational shape of the pattern.
- **SPEC.md** ("Auxiliary Tables") — RF-4 / RF-5 / RF-7 / RF-8 are the
  four consumers; the next cross-module lookup (Formas de pago) is
  expected to reuse this pattern.

---

*Synced from `openspec/wingest_postal_codes/spec.md` at change archive
time (T-C9 final state — reference-data projection, port returns
`Optional<...Projection>` directly, three port methods, cascade in the
use case).*