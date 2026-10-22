---
id: provider-mapper-test-organization
module: provider
title: "Un test por clase de producción en el paquete mapper/ de provider/"
status: closed
updated: 2026-10-15
rf: RF-5
---

# Feature: provider-mapper-test-organization

## Objective

Mirror `customer-mapper-test-organization.md` on the provider module:
extract dedicated unit tests for each translator, resolver, formatter, and
utility that the recent refactor produced. End state: **one test class per
production class** in the mapper package, with no behavioural duplication
and no test-by-method-mirror. Test depth parity with `customer/`.

## Problem

The provider mapper layer has 13 single-responsibility production classes
(5 translators + 2 resolvers in subpackages + 3 helpers + 1 converter) that
the SOLID-DRY refactor produced (commits `155b1d6`, `bfe5a85`, `266cc97`).
The test suite has NOT kept up:

- All translator/resolver behaviour is exercised only **indirectly** through
  the 6 sub-mapper tests (`ProviderIdentificationMapperTest`,
  `ProviderCommercialMapperTest`, `ProviderPaymentMethodMapperTest`,
  `ProviderContactMapperTest`, `ProviderAddressMapperTest`,
  `ProviderOthersMapperTest`) plus the facade `ProviderEntityMapperTest`.
- 0 of the 13 production classes have a dedicated test class.
- A new branch in any translator (e.g. a new `VatRegime` code in
  `ProviderVatRegimeColumnTranslator`) is silent until some end-to-end path
  exercises it.
- `mapping/UsupropFormatter`, `mapping/AddressFormatter`, `mapping/MappingUtils`
  — the cross-phase helpers — are tested only through `ProviderAddressMapperTest`.
  A bug in `truncate` (e.g. off-by-one) breaks every derived-field test
  without pointing to the helper.
- `converter/TrimmedStringConverter` — used by every `@Column(length=N)`
  column — has 0 tests in provider. (Customer has `TrimmedStringConverterTest`.)
- `customer/` has 18 dedicated test files at the mapper level (incl.
  `CurrencyColumnTranslatorTest` 240-line with `ToColumn` / `ToDomain` /
  `RoundTrip` `@Nested` groups, full bidirectional round-trip). Provider
  has 4 (the sub-mapper tests + the facade).

Per `tdd-strict` skill §2, each behaviour should have a named test that
exercises it directly. Per the `h3-customer-controller-422.md` precedent,
**test-only work goes straight to green** — no RED cycle (the production
code already exists; the test pins existing behaviour).

## Scope (13 new test files)

| # | Production class | New test class | Subpackage |
|---|---|---|---|
| 1 | `identification/ProviderCifColumnTranslator` | `identification/ProviderCifColumnTranslatorTest` | `identification/` |
| 2 | `identification/ProviderTipodniColumnTranslator` | `identification/ProviderTipodniColumnTranslatorTest` | `identification/` |
| 3 | `identification/ProviderVatRegimeColumnTranslator` | `identification/ProviderVatRegimeColumnTranslatorTest` | `identification/` |
| 4 | `identification/ProviderResidenceTypeColumnTranslator` | `identification/ProviderResidenceTypeColumnTranslatorTest` | `identification/` |
| 5 | `identification/ProviderFinancialExpenseRateColumnTranslator` | `identification/ProviderFinancialExpenseRateColumnTranslatorTest` | `identification/` |
| 6 | `commercial/ProviderProviderTypeColumnResolver` | `commercial/ProviderProviderTypeColumnResolverTest` | `commercial/` |
| 7 | `commercial/ProviderIsoStatusColumnTranslator` | `commercial/ProviderIsoStatusColumnTranslatorTest` | `commercial/` |
| 8 | `payment/ProviderPaymentDaysColumnTranslator` | `payment/ProviderPaymentDaysColumnTranslatorTest` | `payment/` |
| 9 | `payment/ProviderCurrencyColumnTranslator` | `payment/ProviderCurrencyColumnTranslatorTest` | `payment/` |
| 10 | `mapper/AddressFormatter` | `mapper/AddressFormatterTest` | `mapper/` (flat) |
| 11 | `mapper/UsupropFormatter` | `mapper/UsupropFormatterTest` | `mapper/` (flat) |
| 12 | `mapper/MappingUtils` | `mapper/MappingUtilsTest` | `mapper/` (flat) |
| 13 | `converter/TrimmedStringConverter` | `converter/TrimmedStringConverterTest` | `converter/` |

> **Note on `UsupropFormatter`**: provider has TWO `UsupropFormatter` files
> (flat `mapper/UsupropFormatter.java` and subpackage
> `mapper/address/ProviderUsupropFormatter.java`). This is the pre-existing
> duplicate flagged in `provider-entity-mapper.md`. **Out of scope** for
> this feature — the duplicate is a separate DRY task. The new
> `mapper/UsupropFormatterTest` exercises the flat one (which is the
> `UsupropFormatter` actually used by `ProviderAddressMapper`); the
> subpackage one stays covered by `ProviderAddressMapperTest`.

## Constraints

- **No production code change.** Tests only.
- **Test-first discipline**: this is the `h3-customer-controller-422`
  precedent — **tests go straight to green**, no RED cycle. Reason: no
  new production code to drive.
- **No Lombok, no Javadoc** (AGENTS.md §3, §10).
- **No mocks on VOs or on the SUT** (tdd-strict §4) — VOs are constructed
  via their real factories (`CustomerIdentification.create(...)`,
  `VatRegime.of(...)`, `FinancialExpenseRate.of(...)`, etc.) or bypass
  canonicals (`new VatNumber(...)`) when the mapper is the SOLE caller
  (per ADR-007 §3.8).
- **English for test code, method names, DisplayNames, assertion
  messages.** Spanish ONLY in user-facing strings (no user-facing strings
  in these tests — they're pure unit tests).
- **Behaviour-shaped test names** (tdd-strict §2): "cif_with_country_es_pays_vat_verbatim"
  beats "testCif". One assertion focus per `@Test`.
- **`@Nested` groups** when the production class has clearly distinct
  directions (`toColumn` apply path / `toDomain` read path / round-trip).
- **`@ParameterizedTest` with `@CsvSource` / `@ValueSource`** for sweeping
  the full enum range or a numeric range (mirrors
  `TipodniColumnTranslatorTest`).

## Pattern reference (proven in customer)

Customer test files that the writer should mirror for structure:
- `CifColumnTranslatorTest.java` (9 tests, ES/PT/IT + cap boundary)
- `TipodniColumnTranslatorTest.java` (16 tests, ToColumn/ToDomain/RoundTrip)
- `VatRegimeColumnTranslatorTest.java` (ToColumn code groups + ToDomain regex)
- `ResidenceTypeColumnTranslatorTest.java` (4-way enum + null default)
- `WithholdingRateColumnTranslatorTest.java` (close analog for
  `FinancialExpenseRate`)
- `AgentColumnTranslatorTest.java` (close analog for
  `ProviderProviderTypeColumnResolver` — column-from-enum resolver)
- `CurrencyColumnTranslatorTest.java` (240 lines, full bidirectional
  round-trip with strict inverse)
- `PaymentDaysColumnTranslatorTest.java` (12 tests, ToColumn/ToDomain/RoundTrip)
- `AddressFormatterTest.java` (3 @Nested groups: Composition / SkippedFields / Truncation)
- `UsupropFormatterTest.java` (4-line composition with projection presence)
- `MappingUtilsTest.java` (2 @Nested groups: Truncate / Nz, with `as()` rationale strings)
- `TrimmedStringConverterTest.java` (7 tests, null/empty/trim idempotency)

## Per-class behaviour surface (acceptance per test class)

### `ProviderCifColumnTranslatorTest`
- `toColumn(ProviderIdentification)`:
  - ES → vat verbatim, no country prefix
  - PT → `PT` + vat (alpha-2 prefix)
  - IT → `IT` + vat
  - any other country → alpha-2 + vat
- `toDomain(cif, Country)`:
  - ES `B12345678` → `VatNumber` with value `B12345678`
  - PT `PT123456789` → strips `PT` prefix
  - PT `123456789` (no prefix) → keeps verbatim (defensive read)
  - null cif → empty `VatNumber`
- Cap: `ProviderCifColumnTranslator.CIF_MAX == 20` constant assertion
- Boundary: ES vat of 20 chars fits; PT vat of 18 + `PT` = 20 chars (exact cap)
- Round-trip: PT `123456789` → cif → vat (identity)

### `ProviderTipodniColumnTranslatorTest`
- `toColumn(IdentificationType)` for all 7 enum values → 0..6
- `toColumn(null)` → 1 (DDL DEFAULT)
- `toDomain(Integer)`: 0..6 → corresponding `IdentificationType`
- `toDomain(null)` → `IllegalStateException` ("data corruption")
- `toDomain(out-of-range)` → `IllegalStateException` with the offending value
- Round-trip: every enum value + every valid int survives the round-trip

### `ProviderVatRegimeColumnTranslatorTest`
- `toColumn(VatRegime)` for the three groups:
  - D group: C6, R2, S6, V5 → "D"
  - E group: R3, R4, R5, R6, R8, R9, S2, S7, S8, S9, SB, SC, SD, V2 → "E"
  - default (incl. null and unknown codes) → "M"
- `toDomain(String)`:
  - `null` or `""` → `null` (defensive)
  - non-conforming regex (`"r1"`, `"A"`, `"abc"`) → `null` (defensive)
  - well-formed `[A-Z0-9]{2}` → `VatRegime` of the code (verbatim)
- Round-trip: every group D/E/M round-trips

### `ProviderResidenceTypeColumnTranslatorTest`
- `toColumn(ResidenceType)` for all 4 values → 1..4
- `toColumn(null)` → 1 (DDL DEFAULT)
- `toDomain(Integer)` for 1..4 → corresponding value
- `toDomain(null)` → `SPAIN` (defensive)
- `toDomain(out-of-range)` → `SPAIN` (defensive default)
- Round-trip: all 4 enum values + 1..4

### `ProviderFinancialExpenseRateColumnTranslatorTest`
- `toColumn(FinancialExpenseRate)`:
  - present → `BigDecimal` of `value()`
  - `null` → `null` (no coercion to ZERO; DDL default handles it)
- `toDomain(BigDecimal)`:
  - `null` → `null` (DDL DEFAULT)
  - `ZERO` → `null` (the `signum() == 0` collapse)
  - negative → `null` (defensive)
  - `> 100.00` → `null` (defensive)
  - in range `0.01..100.00` → `FinancialExpenseRate` of the value
- Round-trip: `15.00` → BigDecimal → back to `FinancialExpenseRate.of(15.00)`

### `ProviderProviderTypeColumnResolverTest`
- `toColumn(ProviderType)`:
  - `CREDITOR` → `true`
  - `PROVIDER` → `false`
  - `CARRIER` → `false` (lossy collapse documented in
    `provider/docs/provider-entity-non-mapped-columns.md` §6)
- `toDomain(boolean)`:
  - `true` → `ProviderType.CREDITOR`
  - `false` → `ProviderType.PROVIDER` (CARRIER is unrecoverable; documented)
- Round-trip: only `CREDITOR` survives (the lossy collapse is the test)

### `ProviderIsoStatusColumnTranslatorTest`
- `toColumn(IsoStatus)`: every enum value → its `String.valueOf(ordinal)`
  (NONE→"0", CERTIFICATE_APPROVED→"1", ..., REJECTED→"5")
- `toDomain(String)`:
  - `null` or blank → `IllegalStateException` ("data corruption")
  - non-numeric (`"abc"`, `"3.5"`) → `IllegalStateException`
  - out-of-range (negative, `>5`) → `IllegalStateException`
  - `"0"`..`"5"` → corresponding `IsoStatus`
- Round-trip: every enum value + every valid int

### `ProviderPaymentDaysColumnTranslatorTest`
- `toColumn(ProviderEntityPaymentMethod, PaymentDays)`:
  - null → diapag1=0, diapag2=0
  - empty list → diapag1=0, diapag2=0
  - single day `[15]` → diapag1=15, diapag2=0
  - two days `[5,25]` → diapag1=5, diapag2=25
  - three days → `IllegalStateException` (upstream guard)
- `toDomain(ProviderEntityPaymentMethod)`:
  - both 0 → null
  - diapag1=15, diapag2=0 → `PaymentDays.of([15])`
  - diapag1=0, diapag2=25 → `PaymentDays.of([25])`
  - both nonzero → `PaymentDays.of([5,25])`
  - both null → null (defensive)
- Round-trip: single, two, null cases

### `ProviderCurrencyColumnTranslatorTest`
- `toColumn(Currency)`:
  - EUR → `"   "` (3 spaces)
  - USD → `"002"`
  - GBP → `"003"`
  - null → `"   "` (defensive)
  - each output is exactly 3 chars
- `toDomain(String)`:
  - null → `Currency.EUR` (defensive)
  - empty or `"   "` → `Currency.EUR`
  - `"002"` → `Currency.USD`
  - `"003"` → `Currency.GBP`
  - unknown (`"001"`, `"999"`) → `InvalidCurrencyException`
- Round-trip: every `Currency` enum + every canonical code

### `AddressFormatterTest`
- `formatStreet(type, name, number, floor, apartment)`:
  - all 5 fields → `"type name, number, floor apartment"`
  - 2 fields → `"type name"` (single space)
  - type+name+number → `"type name, number"` (comma before number)
  - type+name+floor → `"type name, floor"`
  - type+name+apartment (no floor) → `"type name, apartment"`
  - floor+apartment alone → `"floor apartment"` (no leading comma)
  - null/blank fields skipped (no orphan delimiters)
  - 100-char result → verbatim (boundary)
  - 101-char result → truncated to substring(0, 100)
- 3 `@Nested` groups: `Composition`, `SkippedFields`, `Truncation`
  (mirror customer exactly)

### `UsupropFormatterTest` (provider flat one)
- `format(legalName, call1, postalCode, city, projection)`:
  - with projection → 4 lines joined with `'\n'`, line 4 = `"province (country)"`
  - without projection → line 4 collapses to `""`, trailing `'\n'` remains
  - null legalName → line 1 is `""` (via `MappingUtils.nz`); never `"null"` literal
  - null call1, null postalCode, null city, etc. — all collapse via `nz`

### `MappingUtilsTest`
- `truncate(value, max)`:
  - null → null
  - shorter than max → verbatim
  - exactly max → verbatim (boundary)
  - longer than max → `substring(0, max)`
  - max=0, non-null → `""`
  - max=0, null → null
- `nz(value)`:
  - null → `""`
  - `""` → `""`
  - non-blank → verbatim
  - whitespace-only → verbatim (nz does NOT trim)
- 2 `@Nested` groups: `Truncate`, `Nz`
  (mirror customer exactly with `as()` rationale strings)

### `TrimmedStringConverterTest`
- `convertToDatabaseColumn(attribute)`:
  - null → null
  - `""` → `""`
  - `"X  "` → `"X"`
  - `"X"` → `"X"` (idempotent)
  - `"  X"` → `"X"` (leading whitespace)
- `convertToEntityAttribute(dbData)`:
  - same 5 cases (the converter is symmetric)

## Verification

```bash
export JAVA_HOME=/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"

# Compile (no production change → compile must stay green)
./mvnw -pl provider -am compile -q                      # exit 0

# All provider tests green (261 baseline + ~120-150 new)
./mvnw -pl provider test -q                             # Tests run: ~400, Failures: 0

# Architecture invariants (test files only — production is untouched):
grep -rn '@Autowired\|@SpringBootTest\|@EntityManager\|@PersistenceContext' \
  provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/ \
  provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/converter/  # empty
grep -rn 'mock(' \
  provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/ \
  provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/converter/  # empty

# Test count check (sanity vs the customer baseline of ~120 per-class tests)
./mvnw -pl provider test -q 2>&1 | grep -E 'Tests run: [0-9]+, Failures: 0'
```

## Acceptance criteria

- 13 new test files created, one per production class.
- No production code changed.
- `./mvnw -pl provider test -q` → 0 failures. Total tests
  `>= 261 (baseline) + ~120-150 (new)`.
- Each test class uses `@Nested` groups for ToColumn / ToDomain / RoundTrip
  where applicable, mirroring customer.
- Every test method has a behaviour-shaped name (no `test1`,
  no `testCif`, no method-mirror).
- Every test class uses AssertJ (`assertThat`, `assertThatThrownBy`) — no
  raw JUnit assertions, no Hamcrest.
- Zero mocks anywhere in the new test files (the SUTs are static helpers
  / pure converters / VOs are real).
- No new dependencies added to the provider pom.
- No file in `provider/src/main/` modified.
- All Spanish user-facing strings: none in the new test files (they're
  pure unit tests, no HTTP / error responses).

## Out of scope (deferred — follow-up features)

- `provider/mapper/UsupropFormatter.java` ↔ `provider/mapper/address/ProviderUsupropFormatter.java`
  duplicate (DRY violation; consolidation would touch production code).
- `ProviderEntityMother` creation (Tanda 2, `provider-entity-mother-creation`).
- `ProviderEntityMappingIT` (Tanda 2, `provider-entity-mapping-it`).
- H3 controller 422 tests (Tanda 3, `provider-controller-422-h3`).
- `application-style-alignment` sealed-type switch idiom
  (Tanda 3, `provider-application-style-alignment`).
- SRP audit on `ProviderEntityOthersFields`
  (Tanda 3, `provider-entity-others-fields-srp`).
- `ProviderTest` (aggregate test) — Tanda 3.

## Suggested work-unit commit message (user executes)

```
feat(provider): 13 per-class unit tests for mapper translators, resolvers, helpers, and TrimmedStringConverter
```

Conventional Commits, scope `provider:`, no `Co-Authored-By`, no AI
attribution (per AGENTS.md §9).

## TDD mode

**Active — but straight-to-green variant** per the `h3-customer-controller-422`
precedent. The test discipline still applies (behaviour-shaped names,
@Nested grouping, AssertJ, no mocks on SUT/VOs) but the RED phase is
absent: there is no production code to drive. Each test was authored
to pin behaviour that already exists.

## Progress

- [x] **T0** — Feature document + Engram mirror
- [x] **T1** — `ProviderCifColumnTranslatorTest` (10 tests)
- [x] **T2** — `ProviderTipodniColumnTranslatorTest` (38 tests, 3 @Nested)
- [x] **T3** — `ProviderVatRegimeColumnTranslatorTest` (35 tests)
- [x] **T4** — `ProviderResidenceTypeColumnTranslatorTest` (12 tests)
- [x] **T5** — `ProviderFinancialExpenseRateColumnTranslatorTest` (11 tests)
- [x] **T6** — `ProviderProviderTypeColumnResolverTest` (6 tests)
- [x] **T7** — `ProviderIsoStatusColumnTranslatorTest` (36 tests, 3 @Nested)
- [x] **T8** — `ProviderPaymentDaysColumnTranslatorTest` (20 tests, 3 @Nested)
- [x] **T9** — `ProviderCurrencyColumnTranslatorTest` (13 tests, 2 @Nested)
- [x] **T10** — `AddressFormatterTest` (12 tests, 3 @Nested)
- [x] **T11** — `UsupropFormatterTest` (5 tests, 1 @Nested)
- [x] **T12** — `MappingUtilsTest` (10 tests, 2 @Nested)
- [x] **T13** — `TrimmedStringConverterTest` (10 tests, 2 @Nested)
- [x] **T14** — Verification sweep (compile, full suite green, grep checks)

## Project anchors (no duplicar, solo enlazar)

- `odd/tasks/customer-mapper-test-organization.md` — feature precedent.
- `odd/tasks/h3-customer-controller-422.md` — test-only / straight-to-green precedent.
- `skills/tdd-strict/SKILL.md` — full skill (every diagnostic).
- `customer/src/test/java/.../wingest/mapper/` — pattern reference (one test class per production class).
- `customer/src/test/java/.../wingest/converter/TrimmedStringConverterTest.java` — pattern reference for the converter test.
- `provider/src/main/java/.../wingest/mapper/` + `identification/`, `commercial/`, `payment/`, `converter/` — production code under test (read-only).
- AGENTS.md §3 (English for code/tests), §5 (testing skill pointer), §10 (no Lombok / no Javadoc).
