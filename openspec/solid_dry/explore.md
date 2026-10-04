# Exploration: `solid_dry` — Apply SOLID + DRY to `CustomerIdentificationMapper`

> Status: **DRAFT** (sdd-explore output, not yet a proposal)
> Change: `solid_dry`
> Artifact store: openspec (file-based)
> Subsystem: `customer/infrastructure/external/wingest/mapper/` (internal refactor — no module / no ADR change)

---

## 1. Architecture Summary

### 1.1 Where `customer/infrastructure/external/wingest/mapper/` stands today

The mapper package is the result of an **in-progress, uncommitted** composition
decomposition (`odd/tasks/customer-entity-mapper-composition.md`). Git state
on branch `providers_implements` shows:

```
git status (relevant entries)
├── modified:   AGENTS.md                                        (lean-comments rule added, §3)
├── modified:   …/mapper/CustomerEntityMapper.java               (shrank 583 → 129 lines)
├── untracked:  …/mapper/CustomerIdentificationMapper.java       ★ THIS FILE (210 lines)
├── untracked:  …/mapper/CustomerCommercialMapper.java
├── untracked:  …/mapper/CustomerAddressMapper.java
├── untracked:  …/mapper/CustomerContactMapper.java
├── untracked:  …/mapper/CustomerPaymentMethodMapper.java
├── untracked:  …/mapper/CustomerOthersMapper.java
├── untracked:  …/mapper/CustomerObsintSerializer.java
├── untracked:  …/mapper/AddressFormatter.java
├── untracked:  …/mapper/MappingUtils.java
└── (8 test files modified, 1 test config dir untracked)
```

`CustomerEntityMapper.java` was reduced to a **thin facade** (129 lines):
it keeps the 13-entry-point test seam and the public `CIF_MAX`
(consumed by `WingestCustomerGateway`), and delegates every method
body to a phase sub-mapper. `CustomerIdentificationMapper` is one of
those sub-mappers — it owns the `identification` embeddable (`codcli`
excluded, set on the owning entity).

**Why this change exists.** The composition decomposition fixed the
parent's SRP by splitting six phases into separate mappers. Each
sub-mapper is now itself a `final` class with 4–14 `static` methods.
**`CustomerIdentificationMapper` is the largest and most
heterogeneous sub-mapper** — 14 `static` methods plus 5 constants,
mixing five distinct concerns. The user wants that sub-mapper
decomposed the same way, without changing observable behaviour.

### 1.2 Call-site map for `CustomerIdentificationMapper`

| Caller | Method called | Same package? |
|---|---|---|
| `CustomerEntityMapper.applyIdentification` (facade) | `apply(entity, id)` | yes |
| `CustomerEntityMapper.toDomain` (facade) | `toDomain(entity, postalProjection)` | yes |
| `CustomerEntityMapper.resolveCif` (facade re-export, `public static`) | `resolveCif(id)` | yes |
| `CustomerEntityMapper.resolveCountryCode` (facade re-export, `public static`) | `resolveCountryCode(entity)` | yes |
| `CustomerEntityMapper.resolveTipivacli` (facade, package-private) | `resolveTipivacli(vatRegime)` | yes |
| `CustomerEntityMapper.resolveTaxInvestment` (facade, package-private) | `resolveTaxInvestment(entity)` | yes |
| `CustomerEntityMapper.resolveGroupCode` (facade, package-private) | `resolveGroupCode(codter)` | yes |
| `CustomerEntityMapper.resolveVatRegime` (facade, package-private) | `resolveVatRegime(regiva)` | yes |
| `CustomerEntityMapper.resolveWithholdings` (facade, package-private) | `resolveWithholdings(tanirpf)` | yes |
| `WingestCustomerGateway.save(...)` (via facade) | `resolveCif(id)` + `CIF_MAX` | **cross-package** (consumes `CustomerEntityMapper.CIF_MAX`) |

The test seam is **double-layered**: the existing test suite
(`CustomerEntityMapperTest.java`, 2843 lines) calls
`CustomerEntityMapper.resolveCif(...)` etc. The facade then calls
`CustomerIdentificationMapper.resolveCif(...)`. Any new translator
that owns `resolveCif` is reached **transitively through the
facade** — the test API does NOT shift.

### 1.3 Related mappers in the same package (precedent)

| Sub-mapper | Owns | Pattern |
|---|---|---|
| `CustomerCommercialMapper` | `apply`, `toDomain`, `mapBillingType`, `mapAgent`, `resolveTippor`, `resolveTipcli`, `DEFAULT_CODREP`, `TIPPOR_*` | Final class with private constants + package-private seam |
| `CustomerPaymentMethodMapper` | `apply`, `toDomain`, `mapPaymentDays`, `mapInstallmentSchedule` | Final class, package-private |
| `CustomerContactMapper` | `apply`, `concatContactName`, `EMAIL_MAX`, `PERCON_MAX` | Final class, package-private, truncates via `MappingUtils` |
| `CustomerAddressMapper` | `apply` | Final class, package-private; delegates to `AddressFormatter` |
| `CustomerOthersMapper` | `apply`, `toDomain`, `resolveRegistrationDate`, `resolveCoddiv`, holds `OBSINT_SERIALIZER` | Final class, package-private |
| `CustomerObsintSerializer` | Serializes `obsint` JSON | Top-level final class (not nested) |
| `MappingUtils` | `truncate`, `nz` | Final class, `public static`, shared across all sub-mappers |
| `AddressFormatter` | `formatStreet` | Final class, `public static` |

**Convention precedent**: all sub-mappers are `final class` with a
private constructor, package-private `static` methods, private constants,
and reuse `MappingUtils.truncate` / `MappingUtils.nz`. The new
delegation classes should follow the same convention.

---

## 2. Responsibility map (centerpiece)

| # | Method / Constant | Concern | Suggested new home | Why |
|---|---|---|---|---|
| 1 | `apply(entity, id)` | **Orchestration** (writes 9 embeddable columns from the domain VO) | Stays in `CustomerIdentificationMapper` (becomes a thin orchestrator) | Cross-translator fan-out; no single translator can own it |
| 2 | `toDomain(entity, postalProjection)` | **Orchestration** (rebuilds the domain VO from 9 columns + 1 lookup) | Stays in `CustomerIdentificationMapper` | Inverse of #1; cross-translator fan-in |
| 3 | `resolveCif(id)` | **CIF round-trip** (VO → string) | `CifColumnTranslator` (or `VatNumberColumnTranslator`) | Pure two-way concern; shares rule with `resolveVatNumber` |
| 4 | `resolveVatNumber(cif, country)` | **CIF round-trip** (string → VO) | Same as #3 | Inverse of `resolveCif`; same round-trip rule |
| 5 | `CIF_MAX = 20` | **CIF cap constant** (mirrors `@Column(length=20)`) | Same as #3 | ADR-009 §3.2: cap constant lives in the mapper that owns the column |
| 6 | `resolveCountryCode(entity)` | **Country code derivation** (entity-state → VO) | `CountryColumnResolver` (or `CountryColumnTranslator`) | Reads `tipivacl2` + `cif` (identification-side), not address |
| 7 | `resolveCountry(entity, postalProjection)` | **Country fallback chain** (projection → address.pais → SPAIN) | `CountryColumnResolver` | Two input sources; owns the SPAIN fallback policy |
| 8 | `SPAIN_CODE = "ES"` | **Spain country literal** (write key + default fallback) | `CountryColumnResolver` | Used 3× in country-cohort (`resolveCountryCode` × 2, `resolveCountry` × 1) |
| 9 | `resolveTipivacl2(residenceType)` | **Residence type projection** (enum → int) | `ResidenceTypeColumnTranslator` | Pure two-way concern with `resolveResidenceType` |
| 10 | `resolveResidenceType(tipivacl2)` | **Residence type inverse** (int → enum) | Same as #9 | Inverse of #9; default-on-unknown |
| 11 | `resolveTipivacli(vatRegime)` | **Vat regime projection** (enum → char) | `VatRegimeColumnTranslator` | Pure two-way concern with `resolveVatRegime`; switch over `vatRegime.code()` |
| 12 | `resolveVatRegime(regiva)` | **Vat regime inverse with malformed-input recovery** (string → VO, null-on-invalid) | Same as #11 | Inverse of #11; defensive null-on-invalid (ADR-007 read-path discipline) |
| 13 | `resolveWithholdings(tanirpf)` | **Withholding projection with range guard** (BigDecimal → VO, null-on-invalid) | `WithholdingRateColumnTranslator` | Defensive read path; pairs with `WithholdingRate.of(...)` validation |
| 14 | `WITHHOLDING_MAX = 100` | **Withholding cap** (used to gate the read path) | `WithholdingRateColumnTranslator` (or shared) | See §7 DRY note: duplicate of `WithholdingRate.MAX = 100.00` |
| 15 | `resolveCodter(groupCode)` | **Group code projection** (VO → string) | `GroupCodeColumnTranslator` | Pure two-way concern with `resolveGroupCode` |
| 16 | `resolveGroupCode(codter)` | **Group code inverse with malformed-input recovery** (string → VO, null-on-invalid) | Same as #15 | Inverse; `NumberFormatException` swallowed |
| 17 | `resolveTaxInvestment(entity)` | **Cross-embeddable read** (commercial.tipcli → boolean) | Stays in `CustomerIdentificationMapper` (read seam) **or** moves to `CustomerCommercialMapper` (locality fix — see §10 R6) | Only this one method crosses the `identification` / `commercial` boundary |
| 18 | `TIPCLI_DIS2 = "DIS2"` | **Tax-investment marker constant** | Same home as #17 | Single-use; co-located with its reader |
| 19 | `NOM_MAX = 120` | **NOM column cap** (mirrors `@Column(length=120)`) | Stays in `CustomerIdentificationMapper.apply` | ADR-009 §3.2; per-column constant for derived truncate |
| 20 | `NOMCOM_MAX = 50` | **NOMCOM column cap** (mirrors `@Column(length=50)`) | Stays in `CustomerIdentificationMapper.apply` | Same as #19 |

**Net move**: 14 methods + 5 constants split across 5 new
column-translators + the orchestrator. `CustomerIdentificationMapper`
becomes ~30–40 lines of delegation + the 2 orchestration methods.

---

## 3. Candidate delegation seams

### 3.1 `CifColumnTranslator` (new, package-private)

Owns the CIF round-trip rule (ADR-009): ES verbatim, others prefixed
with the alpha-2 code. Replaces `resolveCif` + `resolveVatNumber` +
`CIF_MAX`.

```
package com.digalco.erp.customer.infrastructure.external.wingest.mapper;

final class CifColumnTranslator {
    public static final int CIF_MAX = 20;   // mirrors @Column(length=20)

    static String toColumn(CustomerIdentification id) { ... }   // was resolveCif
    static VatNumber toDomain(String cif, Country country) { ... }   // was resolveVatNumber
    private CifColumnTranslator() {}
}
```

Public surface: 1 constant + 2 methods. The `resolveCif` /
`resolveVatNumber` pair share the same Spain-vs-other rule but
duplicate the `SPAIN_CODE.equals(code)` check; consolidating them
into one class makes the rule single-sourced (see §7).

### 3.2 `ResidenceTypeColumnTranslator` (new, package-private)

Owns the enum ↔ int code table for `tipivacl2`. Replaces
`resolveTipivacl2` + `resolveResidenceType`.

```
package com.digalco.erp.customer.infrastructure.external.wingest.mapper;

final class ResidenceTypeColumnTranslator {
    static int toColumn(ResidenceType residenceType) { ... }   // null → 1
    static ResidenceType toDomain(Integer tipivacl2) { ... }   // null/out-of-range → SPAIN
    private ResidenceTypeColumnTranslator() {}
}
```

Public surface: 2 methods. Default-on-null / default-on-out-of-range
are kept verbatim (test pins both).

### 3.3 `VatRegimeColumnTranslator` (new, package-private)

Owns the enum/char projection for `tipivacli` and the
malformed-input-recovery inverse for `regiva`. Replaces
`resolveTipivacli` + `resolveVatRegime`.

```
package com.digalco.erp.customer.infrastructure.external.wingest.mapper;

final class VatRegimeColumnTranslator {
    static String toColumn(VatRegime vatRegime) { ... }   // null → "M"
    static VatRegime toDomain(String regiva) { ... }   // null/empty/non-[A-Z0-9]{2} → null
    private VatRegimeColumnTranslator() {}
}
```

Public surface: 2 methods. **Decision deferred to §10 (Q3)**: whether
`WITHHOLDING_MAX` lives here or in `WithholdingRateColumnTranslator`.

### 3.4 `GroupCodeColumnTranslator` (new, package-private)

Owns the int ↔ String "codter" projection. Replaces `resolveCodter`
+ `resolveGroupCode`.

```
package com.digalco.erp.customer.infrastructure.external.wingest.mapper;

final class GroupCodeColumnTranslator {
    static String toColumn(GroupCode groupCode) { ... }   // null → ""
    static GroupCode toDomain(String codter) { ... }   // null/empty/0/non-numeric → null
    private GroupCodeColumnTranslator() {}
}
```

Public surface: 2 methods. Default-on-malformed is kept verbatim (5
tests pin the `NumberFormatException`-swallow rule).

### 3.5 `WithholdingRateColumnTranslator` (new, package-private)

Owns the BigDecimal range-guard read path. Replaces
`resolveWithholdings`. Has no forward direction (the write path uses
`apply(entity, id)` which sets `tanirpf = id.withholdings().value()`).

```
package com.digalco.erp.customer.infrastructure.external.wingest.mapper;

final class WithholdingRateColumnTranslator {
    static WithholdingRate toDomain(BigDecimal tanirpf) { ... }
    // null / ZERO / negative / >100 → null (defensive, mirrors WithholdingRate.of)
    private WithholdingRateColumnTranslator() {}
}
```

Public surface: 1 method. **Decision deferred to §10 (Q3)**: whether
`WITHHOLDING_MAX` is co-located here or stays with
`VatRegimeColumnTranslator` (the current home — see §7 DRY note).

### 3.6 `CountryColumnResolver` (new, package-private)

Owns the entity-state → Country VO projection with fallback chain.
Replaces `resolveCountry` + `resolveCountryCode` + `SPAIN_CODE`.

```
package com.digalco.erp.customer.infrastructure.external.wingest.mapper;

final class CountryColumnResolver {
    private static final String SPAIN_CODE = "ES";

    /** Inverse of {@link CifColumnTranslator#toColumn} for the tipivacl2 ∈ {1,4} branch. */
    static CountryCode resolveCountryCode(CustomerEntity entity) { ... }
    /** Projection-or-fallback Country using postalProjection, else address.pais, else SPAIN. */
    static Country resolveCountry(CustomerEntity entity, PostalCodeProjection postalProjection) { ... }
    private CountryColumnResolver() {}
}
```

Public surface: 2 methods. **Naming note**: this is a "resolver" not a
"translator" because both directions take entity state (not VO
inputs). The "translator" name implies VO↔column; this class is
entity-state↔VO. See §10 (Q1).

### 3.7 `CustomerIdentificationMapper` (refactored, package-private)

Becomes a thin orchestrator that delegates to the 5 translators above
plus holds the cross-embeddable read seam
(`resolveTaxInvestment` + `TIPCLI_DIS2`) and the column truncate
constants (`NOM_MAX`, `NOMCOM_MAX`).

```
package com.digalco.erp.customer.infrastructure.external.wingest.mapper;

final class CustomerIdentificationMapper {
    private static final String TIPCLI_DIS2 = "DIS2";
    private static final int NOM_MAX = 120;       // mirrors @Column(length=120)
    private static final int NOMCOM_MAX = 50;     // mirrors @Column(length=50)

    static void apply(CustomerEntity entity, CustomerIdentification id) { ... }
    static CustomerIdentification toDomain(CustomerEntity entity, PostalCodeProjection postalProjection) { ... }

    static boolean resolveTaxInvestment(CustomerEntity entity) {
        return TIPCLI_DIS2.equals(entity.getCommercial().getTipcli());
    }
    private CustomerIdentificationMapper() {}
}
```

Public surface: 2 orchestration methods + 1 cross-embeddable reader +
3 private constants. **Critical**: `apply` and `toDomain` are the
delegation fan-out/fan-in; each line in them is one translator
invocation.

---

## 4. Visibility / package decision

**Decision (recommendation):** all new translators are **package-private
`final class`** under `com.digalco.erp.customer.infrastructure.external.wingest.mapper/`,
matching the precedent set by `CustomerCommercialMapper`,
`CustomerPaymentMethodMapper`, etc. **No new sub-package.**

Two alternatives considered and rejected:

| Option | Pros | Cons | Verdict |
|---|---|---|---|
| **A. Same package, package-private** (recommended) | Matches existing sub-mapper precedent; no new sub-package; no new `package-info.java` | Larger package (12 mapper files) | **Yes** |
| B. New `translator/` subpackage | Visual separation of "orchestrator" vs "translator" | New sub-package = more discipline; precedent-set `CustomerCommercialMapper` etc. would not migrate; package-info needed | No |
| C. Public translators | Easier to unit-test in isolation | Breaks the package-private seam pattern; future contributors would bind to public surface; SOLID inversion (Interface Segregation violated — `final` classes are not interfaces) | No |

The facade `CustomerEntityMapper` continues to re-export the public
test seam (`resolveCif`, `resolveCountryCode`, `resolveTipivacli`,
`resolveGroupCode`, `resolveVatRegime`, `resolveWithholdings`,
`resolveTaxInvestment`, `applyIdentification`, `CIF_MAX`). The new
translators are reached **transitively**, never directly.

---

## 5. SOLID diagnosis

### 5.1 SRP — **VIOLATED** (this is the headline)

`CustomerIdentificationMapper` (210 lines) is **8 separate
responsibilities** behind one `final class`:

1. CIF round-trip (resolveCif + resolveVatNumber + CIF_MAX)
2. Country code derivation (resolveCountryCode + resolveCountry + SPAIN_CODE)
3. Residence type projection (resolveTipivacl2 + resolveResidenceType)
4. Vat regime projection (resolveTipivacli + resolveVatRegime)
5. Group code projection (resolveCodter + resolveGroupCode)
6. Withholding range guard (resolveWithholdings + WITHHOLDING_MAX)
7. Cross-embeddable read (resolveTaxInvestment + TIPCLI_DIS2)
8. Column truncation (NOM_MAX + NOMCOM_MAX + the truncate calls in `apply`)

**Fix**: extract 6 translator classes (one per column-pair, §3.1–§3.6);
leave orchestration, cross-embeddable read, and truncation constants
in the mapper. Result: each class has **one reason to change** — adding
a new `VatRegime` bucket no longer edits the file that owns CIF.

### 5.2 OCP — **VIOLATED**

Adding a new `ResidenceType` enum value (e.g. `CEUTA_MELILLA`) requires
editing **both** `resolveTipivacl2` and `resolveResidenceType` in this
file. The switch is closed — adding a case touches the same class that
owns the round-trip rule for CIF, country, vat regime, etc.

OCP fix: each translator is its own switch. Adding a `ResidenceType`
value only touches `ResidenceTypeColumnTranslator`.

### 5.3 LSP — **N/A**

The mapper has no inheritance hierarchy; not applicable. (All
sub-mappers are `final class` per clean-architecture + ADR-002 §5.)

### 5.4 ISP — **N/A**

The package-private seam is fine. The facade exposes 9 entry points but
they are the test seam, not an interface.

### 5.5 DIP — **N/A**

The mapper depends on concrete JPA entities (`CustomerEntity`,
`CustomerEntityIdentification`) — fine for the adapter layer (per
`clean-architecture` skill §1: `infrastructure/` is the only layer
allowed to import JPA). Not a SOLID violation.

---

## 6. DRY diagnosis

| # | Duplication | Where | Proposed dedup |
|---|---|---|---|
| 1 | `SPAIN_CODE.equals(code)` literal check | `resolveCif` L83, `resolveVatNumber` L91 (CIF translator) + `resolveCountryCode` L106, `resolveCountry` L124 (country resolver) | `CountryColumnResolver` owns the literal; `CifColumnTranslator` reads it via a package-private accessor or the literal is duplicated with a comment", as I did in the existing mapper |
| 2 | `new CountryCode(SPAIN_CODE)` constructor call | `resolveCountryCode` L106, L109, `resolveCountry` L124 | Single source inside `CountryColumnResolver` |
| 3 | The "ES verbatim, others prefixed with code" round-trip rule | `resolveCif` L80–86, `resolveVatNumber` L88–98 | `CifColumnTranslator` keeps the rule in one place. The country resolver's `resolveCountryCode` reads `cif.substring(0, 2)` as the inverse for tipivacl2 ∈ {2, 3} — this asymmetry (4 → ES) is **NOT** deduplicated (it's a fiscal Canary Islands rule, not a round-trip rule) |
| 4 | `WITHHOLDING_MAX = 100` (int) vs `WithholdingRate.MAX = 100.00` (BigDecimal) | Mapper L34 vs `WithholdingRate.java` L42 | **Keep duplicated.** The mapper's cap gates the *persisted column* (legacy rows may carry values outside the VO invariant); the VO's cap gates *DTO→Domain input*. Different concerns, same number. Document the distinction in javadoc, do not share the constant |
| 5 | `[A-Z0-9]{2}` regex | `resolveVatRegime` L192 vs `VatRegime.VAT_REGIME_PATTERN` L23 | **Keep duplicated.** The VO pattern throws on match-failure (DTO→Domain); the mapper returns `null` on match-failure (read path). The regex is identical; the predicate is the same. Centralising would need `VatRegime.VAT_REGIME_PATTERN` to become package-private — wider change. Add a comment on the duplicate so the link is explicit |
| 6 | `signum() == 0` and `compareTo(WITHHOLDING_MAX) > 0` | `resolveWithholdings` L199, L202 vs `WithholdingRate.of` L60, L63 | **Keep duplicated.** Same reason as #5 — defensive read-path null-on-invalid vs strict write-path throw-on-invalid. ADR-007 §3.7 codifies this pattern across the codebase |
| 7 | `parsed <= 0` filter | `resolveGroupCode` L179 vs `GroupCode.of` L57 | **Keep duplicated.** Same reason as #5 |
| 8 | `MappingUtils.truncate` vs `MappingUtils.nz` | Both used inside this mapper (L43, L44, L73, L74, L121) | Already centralised in `MappingUtils`. No dedup needed. The two helpers have distinct contracts (truncate caps length; nz coerces null to empty) — both are correct uses.

**Net dedup**: only #1–#3 are real wins (Spain-literal + country-code
constructor + the CIF round-trip rule centralise inside one translator
each). #4–#7 are **intentional** per ADR-007 read-path discipline; the
duplication is the point. #8 is already centralised.

---

## 7. Test seams to defer

> Per the session constraint, **no test code is produced here**. The
> next session plans the tests. This section enumerates the existing
> tests that exercise the target — they MUST continue to pass once
> the refactor lands (no test changes, no test deletions).

All tests live in
`customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapperTest.java`
(2843 lines, package `…infrastructure.external.wingest.mapper`).
They call **through the facade** `CustomerEntityMapper.X(...)`, not
the sub-mapper directly.

| Test class (`@Nested` in the test file) | Test methods | Exercises |
|---|---|---|
| `CifComposition` (L519) | `cifMaxIs20`, `es_storesVatVerbatim`, `pt_prefixesCountryCode`, `it_prefixesCountryCode`, `esVatAtLimitFitsExactly`, `esVatOverLimitExceedsCap`, `ptComposedVatExceedsCapEvenWhenVatFits`, `ptComposedVatAtLimitFits` | `resolveCif` + `CIF_MAX` |
| `ApplyIdentificationTipivacl2` (L652) | 4× `@ParameterizedTest` + `nullResidenceTypeFallsBackToSpain` | `resolveTipivacl2` (forward via `apply`) |
| `ToDomainResidenceType` (L688) | 4× `@ParameterizedTest` + `outOfRangeTipivacl2FallsBackToSpain` | `resolveResidenceType` (inverse via `toDomain`) |
| `ApplyOthersFieldsTipivacli` (L732) | 1× `@ParameterizedTest` (20 cases) + `nullVatRegimeMapsToM` | `resolveTipivacli` (direct seam call) |
| `ApplyIdentificationTipivacli` (L785) | parameterized + flat | `resolveTipivacli` (via `apply`) |
| `ApplyIdentificationCodter` (L842) | parameterized + null + flat | `resolveCodter` via `apply` |
| `ApplyIdentificationEsvies` (L905) | parameterized | esvies flag (no helper — direct `==`) |
| `ToDomainCountry` (L1392) | 5× `@Test` | `resolveCountry` (via `toDomain`) |
| `ResolveCountryCode` (L1858) | 7× `@Test` (tipivacl2 1, 2, 3, 4, null; cif null; cif too short) | `resolveCountryCode` |
| `ResolveGroupCode` (L1967) | 5× `@Test` (null, empty, positive, zero, non-numeric) | `resolveGroupCode` |
| `ResolveTaxInvestment` (L2041) | 5× `@Test` (DIS2, DIS, PAR, empty, null) | `resolveTaxInvestment` |
| `ToDomainTaxInvestment` (L2124) | 3× `@Test` (DIS2, DIS, PAR) | wiring of `resolveTaxInvestment` via `toDomain` |
| `ResolveVatRegime` (L2189) | 8× `@Test` (R1, R2, AB, 01, empty, null, 1-char, 3-char) | `resolveVatRegime` |
| `ToDomainVatRegime` (L2284) | 3× `@Test` (R1, R2, empty) | wiring of `resolveVatRegime` via `toDomain` |
| `ResolveWithholdings` (L2350) | 8× `@Test` (15.00, 19.50, 100.00, 0.01, ZERO, null, 150.00, -1.00) | `resolveWithholdings` |
| `ToDomainWithholdings` (L2448) | 3× `@Test` (15.00, 19.50, ZERO) | wiring of `resolveWithholdings` via `toDomain` |
| (many more integration tests) | various `CustomerEntityMapper.toEntity(...)` / `.toDomain(...)` invocations | full mapper round-trip |

**Total tests pinning behaviour of the target class** (counted): ~95
test methods + ~50 parameterized rows. **Hard rule**: every one must
remain green after the refactor (the orchestrator's constraint).

**No test file changes in this session.** The next session will plan
the test strategy (likely: leave the existing `CustomerEntityMapperTest`
untouched; optionally add focused unit tests for each new translator).

---

## 8. Risks & gotchas

### 8.1 Visibility regressions (HIGH)

`CIF_MAX` is `public static final int` and is consumed by
`WingestCustomerGateway` (cross-package, `infrastructure/external/wingest/adapter/`)
via `CustomerEntityMapper.CIF_MAX = CustomerIdentificationMapper.CIF_MAX`.
If `CIF_MAX` moves into `CifColumnTranslator`, the **facade's
re-export** (`CustomerEntityMapper.CIF_MAX = CifColumnTranslator.CIF_MAX`)
must continue to be `public static final int`. Any future test that
binds to `CustomerIdentificationMapper.CIF_MAX` directly breaks; no
such test exists today (verified — the only references are the facade
and the gateway).

**Rule for the refactor**: `CIF_MAX` stays accessible via
`CustomerEntityMapper.CIF_MAX`. The new translator's `CIF_MAX` may be
`public` or package-private; the facade's re-export is the only public
surface.

### 8.2 Constants co-location (MEDIUM)

ADR-009 §3.2 mandates "cap constant lives in the mapper that owns the
column". When a translator is extracted, its cap constant moves with
it. **But**: if a future contributor binds to
`CifColumnTranslator.CIF_MAX` directly (skipping the facade), the
constant's location is frozen at that future point. Mitigation: keep
the new translator's constants package-private; only the facade
re-exports publicly.

### 8.3 Parsing semantics fragility (HIGH)

Every `toDomain` helper in this mapper has **defensive null-on-invalid**
behaviour that **does not** mirror the VO's `of(...)` validation
(which throws). The asymmetry is the ADR-007 §3.7 read-path
discipline, but it is **load-bearing**:

- `resolveVatRegime("R1")` → `new VatRegime("R1")` (bypass canonical).
  `VatRegime.of("R1")` would do the same here — but `of("r1")` (lowercase)
  would throw; `resolveVatRegime("r1")` returns null. Test pins this.
- `resolveGroupCode("abc")` → null (NumberFormatException swallowed).
  `GroupCode.of(...)` accepts `int` not `String`, so this asymmetry is
  on the encoder ↔ decoder dimension, not bypass vs strict.
- `resolveWithholdings(-1)` → null. `WithholdingRate.of(-1)` throws.

Refactoring must keep every `null` branch exactly where it is. **No
"simplification" allowed** — the user explicitly forbade it.

### 8.4 ADR-009 round-trip rule (HIGH)

`resolveCif` must NOT truncate. The cap lives in `CIF_MAX`; the
length check lives in `WingestCustomerGateway.save(...)`. Refactoring
must NOT add a `MappingUtils.truncate(cif, CIF_MAX)` call. Today's
mapper is correct on this; preserve verbatim.

### 8.5 `CountryCode` → `Country` migration in flight (MEDIUM)

The in-flight `change_contry_code_to_string` change (per its explore.md)
**deletes the `CountryCode` enum** and pivots `VatNumber(CountryCode,
String)` to `VatNumber(Country, String)`. This change is **not
landed** — `CountryCode.java` still exists on disk. The
`CustomerIdentificationMapper` constructs `new CountryCode(SPAIN_CODE)`
twice and `new CountryCode(postalProjection.countryCode())` once.

If `solid_dry` lands before `change_contry_code_to_string`:
- New translators depend on `CountryCode` enum. When the
  migration lands, the enum disappears, and the translators must
  be updated to use `Country` / raw `String`.

If `change_contry_code_to_string` lands first:
- `CustomerIdentificationMapper` is already updated, and `solid_dry`
  builds on top.

**Recommendation**: write the new translators to depend on the
**minimal type** — the `SPAIN_CODE` literal `"ES"` for the fallback,
and `postalProjection.countryCode()` (already `String`) for the
projection. If the migration lands between draft and apply, the
translator's `Country` constructor changes from
`new CountryCode(string)` to `new Country(string, null)`. **One line
per translator** — surface this for §10 (Q2).

### 8.6 Working-tree state (MEDIUM, ordering risk)

The whole decomposition (`CustomerIdentificationMapper.java` and 9
siblings) is **uncommitted** on branch `providers_implements`.
`git status` shows 8 modified source/test files + 11 untracked files
+ AGENTS.md modified.

`solid_dry` must land on top of this WIP. If the composition commit
proceeds `solid_dry`, the composition commit's tree may be reworked
(rebase / squash) and the `solid_dry` commit becomes non-applicable.

**Recommendation for `sdd-propose`**: land the composition
(`customer-entity-mapper-composition.md`) first as one commit
(preserve the 13-entry-point facade and the public `CIF_MAX`),
then `solid_dry` on top as a follow-up commit. **If the composition
commit is not yet landed when `solid_dry` opens, the proposal should
explicitly sequence it.**

### 8.7 Cross-embeddable read locality (LOW)

`resolveTaxInvestment` reads `entity.getCommercial().getTipcli()` —
the `commercial` embeddable writes that column via
`CustomerCommercialMapper.resolveTipcli`. This is a cross-embeddable
read. AGENTS.md §2 prefers locality. **Two options**:

- A. Keep `resolveTaxInvestment` in `CustomerIdentificationMapper`
  (current behaviour; the read seam for `taxInvestment` lives where the
  domain VO uses it).
- B. Move `resolveTaxInvestment` to `CustomerCommercialMapper.toDomain`
  (locality fix; the inverse of `resolveTipcli` projects
  `taxInvestment`).

Option B is more local but enlarges `CustomerCommercialMapper` and
couples it to the `taxInvestment` flag (a `CustomerIdentification`
concern). Option A preserves the current shape and keeps
`CustomerCommercialMapper` small. **Recommendation**: option A (status
quo), surface for §10 (Q6).

### 8.8 `MappingUtils` is `public` (LOW)

`MappingUtils.truncate` and `MappingUtils.nz` are `public static`
(shared across all sub-mappers). The new translators must continue
to call them as `MappingUtils.truncate(...)` (already done in the
current mapper). No API surface change. No risk.

---

## 9. Open questions / decisions to surface

> Listed in priority order. **The orchestrator must surface them in
> `sdd-propose`** so the user can decide before tasks are drafted.

### 9.1 (Q1) Translator naming: `XxxColumnTranslator` vs `XxxResolver` vs `XxxMapper`

Current sub-mappers (`CustomerCommercialMapper` etc.) use `XxxMapper`.
The user explicitly hinted `XxxColumnTranslator` for two-way column
projections and `XxxResolver` for entity-state projections.

| Class | Suggested name | Rationale |
|---|---|---|
| CIF | `CifColumnTranslator` | Two-way VO ↔ column |
| Residence | `ResidenceTypeColumnTranslator` | Two-way VO ↔ column |
| Vat regime | `VatRegimeColumnTranslator` | Two-way VO ↔ column |
| Group code | `GroupCodeColumnTranslator` | Two-way VO ↔ column |
| Withholding | `WithholdingRateColumnTranslator` | One-way column → VO |
| Country | `CountryColumnResolver` | Entity-state ↔ VO (no VO input) |

**Recommendation**: keep `XxxColumnTranslator` for two-way, `XxxResolver` for entity-state. Confirm with user.

### 9.2 (Q2) `CountryCode` enum vs raw `String` in translators

Per §8.5, the `change_contry_code_to_string` migration deletes the
`CountryCode` enum. Should the new translators bind to the enum or
to a raw `String`?

- **Bind to `CountryCode`**: matches current state on disk (the enum
  exists today). If the migration lands later, one-line update per
  translator.
- **Bind to raw `String`**: future-proof. Translators do `String
  code = country.code().value()` once, never import `CountryCode`.
  Works in both worlds.

**Recommendation**: bind to raw `String`. The translator does not
need the typed enum — it only ever calls `.equals("ES")` /
`.startsWith(code)`. Surface this for `sdd-propose`.

### 9.3 (Q3) `WITHHOLDING_MAX` location

Current mapper owns it. The natural home with the refactor is
`WithholdingRateColumnTranslator` (its only consumer). But:

- `WITHHOLDING_MAX` is **an out-of-VO-invariant cap** — the persisted
  column may carry values outside `[0, 100]` (test pins `150.00 → null`,
  `-1.00 → null`).
- `WithholdingRate.MAX = 100.00` is the **in-VO-invariant cap** — the
  validated factory throws on violation.

The two caps are **conceptually distinct** (column ↔ VO invariant)
even though the number matches. Should they share a constant?

**Recommendation**: keep `WITHHOLDING_MAX` in `WithholdingRateColumnTranslator`,
document the distinction in javadoc. Do not share with `WithholdingRate.MAX`.

### 9.4 (Q4) `[A-Z0-9]{2}` regex centralisation

`resolveVatRegime` L192 reproduces `VatRegime.VAT_REGIME_PATTERN`.
Centralising requires `VatRegime.VAT_REGIME_PATTERN` to become
package-private (or `public`). Trade-off:

- Centralise: one source of truth for the regime code shape.
- Keep duplicate: the read-path rule and the write-path rule stay
  visibly distinct (mapper null-on-invalid ↔ VO throw-on-invalid).

**Recommendation**: keep duplicate (current shape) + javadoc comment
cross-referencing the VO. ADR-007 §3.7 mandates the asymmetry; making
the rule visibly duplicated enforces the discipline.

### 9.5 (Q5) `resolveTaxInvestment` cross-embeddable read — keep or move?

Per §8.7. Two options. **Recommendation**: keep in `CustomerIdentificationMapper`
(status quo). The flag is a `CustomerIdentification` field; the read
seam belongs where the field is read. The cross-embeddable locality
smell is real but minor. Confirm with user.

### 9.6 (Q6) Should the orchestrator's `apply` / `toDomain` become 1-liners?

After delegation, `apply(entity, id)` is ~10 lines (each line is a
translator invocation + entity setter). The current orchestrator is
already ~18 lines. AGENTS.md §3 ("Lean comments") does NOT prohibit
this — method names self-document.

**Recommendation**: keep the orchestration body inline. No extraction
of `applyIdentificationSteps` / `toDomainIdentificationSteps`. Confirm.

### 9.7 (Q7) Sequencing — composition commit before `solid_dry`?

Per §8.6, the `customer-entity-mapper-composition` decomposition is
uncommitted WIP. Should `solid_dry` wait until the composition is
landed?

**Recommendation**: yes. The proposal should explicitly state
"prerequisite: `customer-entity-mapper-composition` must be committed
before `solid_dry` opens". The orchestrator can verify
`git log --oneline | head` shows the composition commit before
opening the proposal's tasks.

---

## 10. Skill resolution feedback

| Skill loaded | Used for | Helped? |
|---|---|---|
| `clean-architecture` (295 lines) | §1: mapper is in `infrastructure/external/wingest/mapper/` (adapter-internal); no port/adapter concerns at this level | Marginal — confirmed no cross-layer violation; the diagnostic rubric (§1 table) was useful for ruling out DIP/ISP violations |
| `vo-construction` (271 lines) | §2 (responsibility map — `VatNumber`, `GroupCode`, `VatRegime`, `WithholdingRate` are bypass-built by the read path); §6 DRY #4–#7 (the asymmetry between mapper's null-on-invalid and VO's throw-on-invalid is exactly ADR-007 §3.7); §8.3 risk | **Yes** — the read-path discipline scoring rubric clarified why the parser asymmetries must be preserved |
| `truncation-policy` (217 lines) | §6 DRY #4 (`WITHHOLDING_MAX` is NOT a duplicate of `WithholdingRate.MAX` because the former caps the column, not the VO); §2 row 5 / 19 (`CIF_MAX` + `NOM_MAX` + `NOMCOM_MAX` belong in the mapper per ADR-009 §3.2); §8.4 risk | **Yes** — the scoring rubric confirmed the cap-location rule and the round-trip vs derived distinction (cif = round-trip, nom/nomcom = derived) |

**All three skills honoured the `Project Anchors` instruction** — no
content was duplicated from AGENTS.md or any ADR.

---

## 11. Ready for Proposal

**Yes**, pending user answers to the 7 questions in §9. Specifically
blocking `sdd-propose`:

1. **Q1**: translator / resolver / mapper naming convention.
2. **Q2**: bind translators to `CountryCode` enum or raw `String`.
3. **Q3**: where `WITHHOLDING_MAX` lives after the refactor.
4. **Q4**: whether to centralise the `[A-Z0-9]{2}` regex with `VatRegime`.
5. **Q5**: whether to keep `resolveTaxInvestment` in the identification mapper.
6. **Q6**: whether to keep the orchestration body inline.
7. **Q7**: sequencing — composition commit must land first.

**Pre-proposal sanity checks the orchestrator should perform:**

- `git status` clean of the WIP composition OR
  `customer-entity-mapper-composition` committed before `solid_dry` opens
  (per §8.6 / Q7).
- `git log --oneline | head -5` shows the composition commit's
  presence.
- `JAVA_HOME` set per AGENTS.md §6.1.
- Confirm git branch state — change should ship on a branch named
  for `solid_dry` (e.g. `solid_dry` or `refactor/solid-dry`).

**Blockers** (one per item, must be resolved by user before `sdd-propose`):

1. Q1 — translator naming convention.
2. Q2 — `CountryCode` enum binding.
3. Q3 — WITHHOLDING_MAX location.
4. Q7 — composition sequencing.

Q4, Q5, Q6 are nice-to-have clarifications (recommendations in the
artifact can stand until the user overrides them).

---

*End of exploration. No code produced. No file outside
`openspec/solid_dry/` modified.*