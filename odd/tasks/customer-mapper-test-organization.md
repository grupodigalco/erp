---
id: customer-mapper-test-organization
module: customer
title: "Un test por clase de producción en el paquete mapper/ de customer/"
status: closed
updated: 2026-10-04
rf: RF-4
---

# Feature: customer-mapper-test-organization

## Objective

Mirror the SOLID-DRY composition of `CustomerEntityMapper` in its test
suite: extract dedicated unit tests for each sub-mapper, translator,
resolver, and formatter that the recent refactor produced; reduce the
existing monolithic `CustomerEntityMapperTest` to a focused smoke test
that verifies the facade wiring (i.e., the seams still delegate to the
right sub-mapper). End state: one test class per production class in the
package, with no behavioral duplication.

## Problem

The previous SOLID-DRY refactor split
`customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapper.java`
into a facade plus 21 sub-classes (sub-mappers, translators, resolvers,
formatters, utilities) under five subpackages (`address`, `commercial`,
`contact`, `identification`, `others`, `payment`). The test suite has not
kept up:

- The single 2 949-line `CustomerEntityMapperTest` exercises 22
  production classes indirectly through 6 package-private seams
  (`applyIdentification`, `applyCommercial`, `applyPaymentMethod`,
  `applyContact`, `applyAddress`, `applyOthersFields`) plus public
  `resolve*` helpers.
- Four sub-classes have **zero direct coverage**:
    - `CommercialMapper.toDomain`
    - `ContactMapper.toDomain`
    - `MappingUtils` (`truncate`, `nz`)
    - `CustomerObsintSerializer.serialize`
- Seventeen sub-classes have only indirect coverage via the seams, which
  hides branch-level regressions (e.g., a new `Activity` not handled in
  `TipcliColumnResolver` is silent until some end-to-end path exercises
  it).

Per `tdd-strict` skill, each behavior should have a named test that
exercises it directly. The current test names reference implementation
details (`M5 — applyCommercial: agent → codrep`) instead of behavior
(`agent_digalco_projects_to_codrep_102`). The skill is broken on that
diagnostic.

## Scope

In scope (this feature):

- 23 new unit test files in
  `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/`,
  one per production class (see "Test plan" below).
- Reduce `CustomerEntityMapperTest` from 2 949 lines / 204 tests to a
  smoke test (~30–50 tests) that covers the facade wiring
  (`applyX`/`toEntity`/`toDomain`) and the public `resolve*` entry
  points.

Out of scope:

- No production code changes. The 22 production files stay untouched.
- No changes to the `clean-architecture` or other ADRs.
- No Testcontainers IT layer (mapper unit tests stay unit).
- No new behavior coverage (no spec change). The new tests inherit
  behaviors already pinned by the monolithic test.

## Strategy

For each sub-class, create a unit test class under the same subpackage
that exercises the public surface directly. Names follow the behavior,
not the implementation seam:

| Production class | Test class | Behavior surface to exercise |
|---|---|---|
| `MappingUtils` | `MappingUtilsTest` | `truncate(value, max)` (null, short, exact, long), `nz(value)` (null, blank, non-blank) |
| `AddressFormatter` | `AddressFormatterTest` | `formatStreet(type, name, number, floor, apartment)` — all 5 fields, partial fields, truncation at 100 |
| `CustomerObsintSerializer` | `CustomerObsintSerializerTest` | `serialize(address, contact, identification)` — order, contact null, postal projection absent, etc. |
| `AddressMapper` | `address/AddressMapperTest` | `toEntity` (with/without projection, null address), `toDomain` (with/without projection, blank columns) |
| `UsupropFormatter` | `address/UsupropFormatterTest` | `format(legalName, cal1, postalCode, city, projection)` — with and without projection |
| `CommercialMapper` | `commercial/CommercialMapperTest` | `toEntity` (all `BillingType`, all `Agent`, default `Tippor`, Distribución tipcli), `toDomain` (default `CustomerCommercial` placeholder) |
| `AgentColumnTranslator` | `commercial/AgentColumnTranslatorTest` | `toColumn(agent)` — digalco, zoca, digamac, prost (case-insensitive), unknown, null |
| `BillingTypeColumnTranslator` | `commercial/BillingTypeColumnTranslatorTest` | `toColumn(billingType)` — DEPOSIT30 → 'D3', DAILY → 'DI', WEEKLY → 'SE', MONTHLY → 'ME' |
| `TipcliColumnResolver` | `commercial/TipcliColumnResolverTest` | `resolve(type, identification)` — Distribución (DIS/DIS2 branches), R2 regime, activity precedence (COL/ORG/EMPP/Particulares), defaults |
| `TipporColumnResolver` | `commercial/TipporColumnResolverTest` | `resolve(transport, service)` — Recogerán, Recogen en Agencia, normal + DUE, normal + PAID, null service |
| `ContactMapper` | `contact/ContactMapperTest` | `toEntity` (apply), `toDomain` (read), null contact |
| `ContactNameFormatter` | `contact/ContactNameFormatterTest` | `format(first, last)` — present, blank last, empty last |
| `IdentificationMapper` | `identification/IdentificationMapperTest` | `toEntity` (apply), `toDomain` (read), `resolveTaxInvestment` |
| `CifColumnTranslator` | `identification/CifColumnTranslatorTest` | `toColumn(identification)` ES/PT/IT, `toDomain(cif, country)` round-trip, CIF_MAX constant |
| `CountryColumnResolver` | `identification/CountryColumnResolverTest` | `resolveCountryCode` (tipivacl2 1/2/3/4, null cif, short cif), `resolveCountry` (with/without projection, fallback to entity address) |
| `GroupCodeColumnTranslator` | `identification/GroupCodeColumnTranslatorTest` | `toColumn(groupCode)` (null, value), `toDomain(codter)` (null/empty, positive, 0, non-numeric) |
| `ResidenceTypeColumnTranslator` | `identification/ResidenceTypeColumnTranslatorTest` | `toColumn(residenceType)` (each enum value + null), `toDomain(tipivacl2)` (1/2/3/4, 5/0/null → SPAIN fallback) |
| `VatRegimeColumnTranslator` | `identification/VatRegimeColumnTranslatorTest` | `toColumn(vatRegime)` (each group: D, E, M, null), `toDomain(regiva)` (valid 2-char, empty/null, malformed) |
| `WithholdingRateColumnTranslator` | `identification/WithholdingRateColumnTranslatorTest` | `toDomain(tanirpf)` (15.00, 100.00, 0.01, 0, null, 150, -1) |
| `OthersMapper` | `others/OthersMapperTest` | `toEntity` (apply), `resolveRegistrationDate`, `resolveNotes` (content/blank/whitespace), `resolveCoddiv` |
| `CurrencyColumnTranslator` | `others/CurrencyColumnTranslatorTest` | `toColumn(currency)` (EUR, USD, GBP, null) |
| `PaymentMethodMapper` | `payment/PaymentMethodMapperTest` | `toEntity` (apply with forpagCode, intervalDays, numberOfPayments), `toDomain` (read, zero collapse) |
| `PaymentDaysColumnTranslator` | `payment/PaymentDaysColumnTranslatorTest` | `toColumn` (null, 1 day, 2 days), `toDomain` (Diapag1/2 0/1/2 combinations) |

For the facade test:

| Test class | Reduced scope |
|---|---|
| `CustomerEntityMapperTest` | Smoke test: one happy-path `toEntity` round-trip, one happy-path `toDomain` round-trip, one negative case per seam (e.g., null billingAddress, null contact). Plus public `resolveCif` and `resolveCountryCode` (called from `WingestCustomerGateway`). NO behavior-specific tests (those now live in the dedicated translator tests). |

## Naming convention (per `tdd-strict` skill §2)

- Test class: `XxxTest` where `Xxx` matches the production class.
- Test methods: `behaviorName` shape (e.g.,
  `agent_digalco_projects_to_codrep_102`,
  `vatRegime_R1_projects_to_tipivacli_M`,
  `contactPersonLastName_blank_collapses_to_first_only`).
- `@DisplayName` keeps the long-form English sentence for IDE display.

## Verification

```bash
# MUST pass after each work-unit commit:
./mvnw -pl customer -am compile
./mvnw -pl customer test -Dtest='<NewTestClass>' -Dsurefire.failIfNoSpecifiedTests=false

# MUST pass at feature close:
./mvnw -pl customer test
```

Expected result: 204 existing tests + new tests across the 23 new files,
0 failures, 0 errors. The 1 skipped `Assumption` (codter null
placeholder) stays skipped.

The `tdd-strict` skill's diagnostic #1 ("production change committed
without a failing test added in the same commit") is satisfied because
no production code changes; the new tests pin existing behavior.

## Constraints

- DO NOT modify any of the 22 production files in the package.
- DO NOT modify ADRs, AGENTS.md, or other task docs.
- DO NOT commit; the user owns every git mutation.
- DO NOT delete tests from the monolithic file until each behavior has
  been migrated to its dedicated test class and verified green in
  isolation. Order matters: write + run the dedicated test FIRST, then
  remove the duplicate from the monolithic test.
- DO NOT use mocks of the SUT or VOs (`tdd-strict` skill §4). Real VOs
  constructed via their `create()` factories; real embeddables built via
  constructors or `CustomerEntityMother`.
- DO NOT skip tests ("I'll add them later"). Each test in the new
  classes MUST be observed green before its work-unit commit closes.

## Progress

- 2026-10-04: doc created; work-unit 1 (identification/) about to start.
- 2026-10-04: work-units 1–7 completed. 23 dedicated test files created across 6
  subpackages + top-level utilities. Customer module went from 490 tests
  (pre-feature) to 707 → 733 tests across the work-unit runs. 0 failures.
- 2026-10-04: work-unit 8 completed. `CustomerEntityMapperTest.java` reduced
  from 2 949 lines / 204 tests to 671 lines / 26 tests (facade smoke only).

## Verification evidence (final)

- `./mvnw -pl customer -am test-compile` — BUILD SUCCESS, 57 source files compiled
  under `--release 25`.
- `./mvnw -pl customer test -Dtest='CustomerEntityMapperTest' -Dsurefire.failIfNoSpecifiedTests=false` —
  BUILD SUCCESS, `Tests run: 26, Failures: 0, Errors: 0, Skipped: 0`.
- `./mvnw -pl customer test` — BUILD SUCCESS, `Tests run: 555, Failures: 0,
  Errors: 0, Skipped: 0`. Pre-existing 1 Assumption skip from the
  `groupCodeMapsToCodter` parameterized test in the original monolithic
  was removed with that `@Nested` (the `null` placeholder row lived there).
- Test distribution after the feature (per-file `@Test`/`@ParameterizedTest`
  count):
    - `identification/IdentificationMapperTest`: 32
    - `identification/VatRegimeColumnTranslatorTest`: 12
    - `identification/ResidenceTypeColumnTranslatorTest`: 12
    - `identification/CountryColumnResolverTest`: 12
    - `identification/CifColumnTranslatorTest`: 11
    - `identification/GroupCodeColumnTranslatorTest`: 10
    - `identification/WithholdingRateColumnTranslatorTest`: 6
    - `commercial/CommercialMapperTest`: 13
    - `commercial/TipcliColumnResolverTest`: 14
    - `commercial/TipporColumnResolverTest`: 7
    - `commercial/AgentColumnTranslatorTest`: 7
    - `commercial/BillingTypeColumnTranslatorTest`: 4
    - `address/AddressMapperTest`: 9
    - `address/UsupropFormatterTest`: 3
    - `contact/ContactMapperTest`: 9
    - `contact/ContactNameFormatterTest`: 3
    - `others/OthersMapperTest`: 22
    - `others/CurrencyColumnTranslatorTest`: 9
    - `payment/PaymentMethodMapperTest`: 14
    - `payment/PaymentDaysColumnTranslatorTest`: 14
    - `MappingUtilsTest`: 10
    - `AddressFormatterTest`: 12
    - `CustomerObsintSerializerTest`: 4
    - `CustomerEntityMapperTest` (facade smoke): 26
    - **Total in mapper package: 275 tests**
- Production code: 22 files, 0 bytes changed.

## Key surface facts pinned by the new tests (carry-over for the next session)

These are non-obvious behaviors discovered during the work that are now
locked by their dedicated tests:

1. **tipivacli (1 char) and regiva (2 chars) are intentionally asymmetric**
   columns in `VatRegimeColumnTranslator`. No round-trip.
2. **`IdentificationMapper.toDomain` hardcodes `IdentificationType.NIF_CIF_NIE`**
   and `PersonType.LEGAL`. `tipodni` is write-only.
3. **Guarded-write discipline for `regiva` and `tanirpf`** in
   `IdentificationMapper.toEntity` — null VO preserves the persisted column.
4. **`bloquear` ↔ `active` INVERSION on the read path** — `OthersMapper.toEntity`
   writes `bloquear = customer.active()`, but `CustomerEntityMapper.toDomain`
   inverts: `active = !isBloquear()`. Net: round-trip flips `active`. Pinned
   in the smoke test's `.as(...)` message.
5. **`AddressMapper.toEntity` makes the `PostalCodeProjection` the SOLE source
   for `pob/estado/pais`** — without a projection those columns stay at the
   entity default (silently half-populated).
6. **`cal1` is a wholeness column on the read path** — lands in `streetName`
   whole, no decomposition back into sub-VOs.
7. **`UsupropFormatter.format` emits a trailing `'\n'` when the projection is
   null** (empty 4th element still gets the separator).
8. **`MappingUtils.truncate(null, 0)` returns `null`, not `""`** — null
   short-circuit runs before the length check.
9. **`CommercialMapper.toDomain` hardcodes 5 placeholders** (`BillingType.MONTHLY`,
   `CustomerTypeName("")`, `AgentName("")`, `TransportType.PAID`, `null` currency)
   and only re-derives `creditRisk` (from `riecon`) and `shippingService`
   (from `tippor`).
10. **Read path uses bypass canonical everywhere** for `Email`,
    `PhoneNumber`, `ContactPersonFirstName`, `Province`, `RegistrationDate`,
    `WithholdingRate`. `phone.prefix` is hardcoded `null` (ADR-011 §3.1).
11. **`ContactNameFormatter` treats `null` and `isBlank()` identically** —
    returns first verbatim.
12. **`PaymentDaysColumnTranslator.toColumn` throws `IllegalStateException`
    for size > 2** (defensive throw — the upstream `WingestCustomerGateway`
    has the authoritative guard).

## Work-unit commit message (user executes)

Per work-unit. Examples:

```
test(customer): add IdentificationMapperTest + 7 translator tests
test(customer): add CommercialMapperTest + 4 translator tests
test(customer): add AddressMapperTest + UsupropFormatterTest
test(customer): add ContactMapperTest + ContactNameFormatterTest
test(customer): add OthersMapperTest + CurrencyColumnTranslatorTest
test(customer): add PaymentMethodMapperTest + PaymentDaysColumnTranslatorTest
test(customer): add MappingUtilsTest + AddressFormatterTest + CustomerObsintSerializerTest
test(customer): reduce CustomerEntityMapperTest to facade smoke test
```

## Next step

Launch writer sub-agent with the per-package task plan, the existing
monolithic test file as the source of behavior expectations, and the
constraints above.

## Relevant files

- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapper.java` — facade, unchanged.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/{MappingUtils,AddressFormatter,CustomerObsintSerializer}.java` — utilities, unchanged.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/address/{AddressMapper,UsupropFormatter}.java` — unchanged.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/commercial/{CommercialMapper,AgentColumnTranslator,BillingTypeColumnTranslator,TipcliColumnResolver,TipporColumnResolver}.java` — unchanged.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/contact/{ContactMapper,ContactNameFormatter}.java` — unchanged.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/identification/{IdentificationMapper,CifColumnTranslator,CountryColumnResolver,GroupCodeColumnTranslator,ResidenceTypeColumnTranslator,VatRegimeColumnTranslator,WithholdingRateColumnTranslator}.java` — unchanged.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/others/{OthersMapper,CurrencyColumnTranslator}.java` — unchanged.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/payment/{PaymentMethodMapper,PaymentDaysColumnTranslator}.java` — unchanged.
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapperTest.java` — to be reduced to smoke test.
- 23 new test files at the paths shown in the "Test plan" table above.
- `odd/tasks/customer-mapper-test-organization.md` — this file.