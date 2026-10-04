# Proposal: `solid_dry` — Apply SOLID + DRY to `CustomerIdentificationMapper`

> Change: `solid_dry`
> Artifact store: **openspec** (file: `openspec/solid_dry/proposal.md`)
> Subsystem: `customer/infrastructure/external/wingest/mapper/` (internal refactor — no module change, no ADR change, no test code)
> TDD mode: ACTIVE in the abstract per AGENTS.md §5, **but deferred to a later session for this change** (no test code, no test edits, no test plan in this proposal).
> Delivery: `single-pr` → work-unit commits on a feature branch; **no PR creation** (per AGENTS.md §9 and orchestrator decision `delivery=single-pr`, `review=400 lines`).

---

## 1. Summary

`CustomerIdentificationMapper` (210 lines, 14 `static` methods, 5
constants, 8 SRP violations) is the largest and most heterogeneous
sub-mapper produced by the in-flight, uncommitted
`customer-entity-mapper-composition` decomposition
(`odd/tasks/customer-entity-mapper-composition.md`). This change
**extracts six new package-private `final class` column translators /
resolvers**, **shrinks the mapper to a ~30–40-line orchestrator**, and
**preserves every public entry point** of the `CustomerEntityMapper`
facade so the existing test seam (`CustomerEntityMapperTest`, ~95 test
methods + ~50 parameterized rows) and the cross-package
`WingestCustomerGateway` consumer continue to bind unchanged.

The change is a **pure refactor** — no behaviour change, no wire
contract change, no new module, no new sub-package, no new VO, no ADR
addition. ADR-007 §3.7 read-path discipline is preserved by **keeping
the read-path asymmetries duplicated** (mapper null-on-invalid vs VO
throw-on-invalid — explore.md §6 DRY #4–#7). ADR-009 cap-location rule
is honoured by **co-locating `CIF_MAX` with `CifColumnTranslator`** and
re-exporting it via the facade as `public static final int`. Work is
sliced into three work-unit commits to stay under the 400-line review
budget (AGENTS.md §9, `delivery=single-pr`, `review=400 lines`).

---

## 2. Motivation

### 2.1 SOLID diagnosis (from explore.md §5)

| Principle | Status today | Why |
|---|---|---|
| **SRP** | **VIOLATED** | One class carries 8 responsibilities (CIF round-trip, country derivation, residence-type projection, vat-regime projection, group-code projection, withholding range guard, cross-embeddable read, column truncation) |
| **OCP** | **VIOLATED** | Adding a `ResidenceType` value (e.g. `CEUTA_MELILLA`) edits the same file that owns CIF, country, vat regime, etc. — the switch is closed |
| LSP | N/A | No inheritance — all sub-mappers are `final class` per `clean-architecture` + ADR-002 §5 |
| ISP | N/A | Package-private seam; facade is the test seam, not an interface |
| DIP | N/A | Mapper depends on concrete JPA entities — fine in `infrastructure/` per `clean-architecture` §1 |

### 2.2 DRY diagnosis (from explore.md §6)

Three real dedup wins (the Spain-literal, the country-code constructor,
the CIF round-trip rule). Five **intentional** duplications per
ADR-007 §3.7 read-path discipline: `WITHHOLDING_MAX` vs
`WithholdingRate.MAX`, `[A-Z0-9]{2}` regex vs `VatRegime.VAT_REGIME_PATTERN`,
the `signum() == 0` + `compareTo(WITHHOLDING_MAX) > 0` guards vs
`WithholdingRate.of`, the `parsed <= 0` filter vs `GroupCode.of`. These
**stay duplicated** — centralising would require widening VO visibility
or erasing the visibly distinct read-path rule.

### 2.3 Why now

The composition decomposition (`customer-entity-mapper-composition`) is
on disk but uncommitted on `providers_implements`. Once it lands, this
refactor is the natural next step — the largest sub-mapper inherits the
same SRP violation the parent had before decomposition, at a smaller
scale. Applying SOLID + DRY here produces a mapper that is itself a
**thin orchestrator over single-responsibility translators**, matching
the precedent set by every other sub-mapper in the package.

---

## 3. Scope — In Scope (concrete deliverables)

### 3.1 Six new package-private `final class` translators / resolvers

All new files live under
`customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/`.
Each is a `final class` with a private constructor, package-private
`static` methods, private constants, and **no new sub-package**. Pattern
mirrors the existing sub-mapper convention (`CustomerCommercialMapper`,
`CustomerPaymentMethodMapper`, etc.).

#### 3.1.1 `CifColumnTranslator` (new)

Owns the CIF round-trip rule (ADR-009 §2.2: ES verbatim, others
prefixed with the alpha-2 code). Co-locates `CIF_MAX = 20` per
ADR-009 §3.2.

**Public surface**:

```
public static final int CIF_MAX = 20;          // mirrors @Column(length=20)
static String toColumn(CustomerIdentification id);                   // was resolveCif
static VatNumber toDomain(String cif, Country country);             // was resolveVatNumber
```

The two methods share the Spain-vs-other rule but duplicate the
`SPAIN_CODE.equals(code)` check; consolidating them into one class
makes the rule single-sourced (explore.md §6 #3). **Note**: the
literal `"ES"` may be duplicated between `CifColumnTranslator` and
`CountryColumnResolver` with a javadoc cross-reference — see explore.md
§6 #1.

#### 3.1.2 `ResidenceTypeColumnTranslator` (new)

Owns the enum ↔ int code table for `tipivacl2`. Default-on-null /
default-on-out-of-range are kept verbatim (test pins both — explore.md
§7: `nullResidenceTypeFallsBackToSpain`, `outOfRangeTipivacl2FallsBackToSpain`).

**Public surface**:

```
static int toColumn(ResidenceType residenceType);                   // null → 1
static ResidenceType toDomain(Integer tipivacl2);                   // null/out-of-range → SPAIN
```

#### 3.1.3 `VatRegimeColumnTranslator` (new)

Owns the enum/char projection for `tipivacli` (M / D / E — switch
verbatim) and the malformed-input-recovery inverse for `regiva`
(null/empty/non-`[A-Z0-9]{2}` → `null` — **load-bearing per ADR-007
§3.7 read-path discipline**, explore.md §6 #5 keeps the regex
duplicated with a javadoc cross-reference).

**Public surface**:

```
static String toColumn(VatRegime vatRegime);                        // null → "M"
static VatRegime toDomain(String regiva);                           // null/empty/non-pattern → null
```

#### 3.1.4 `GroupCodeColumnTranslator` (new)

Owns the int ↔ String "codter" projection. Default-on-malformed is
kept verbatim (5 tests pin the `NumberFormatException`-swallow rule
and the `parsed <= 0` filter — explore.md §7 `ResolveGroupCode`,
explore.md §6 #7 keeps the `parsed <= 0` filter duplicated with a
javadoc cross-reference to `GroupCode.of`).

**Public surface**:

```
static String toColumn(GroupCode groupCode);                        // null → ""
static GroupCode toDomain(String codter);                           // null/empty/0/non-numeric → null
```

#### 3.1.5 `WithholdingRateColumnTranslator` (new)

Owns the BigDecimal range-guard read path. Co-locates
`WITHHOLDING_MAX = 100` (int). **No forward direction** — the write
path is `toEntity(entity, id)` setting `tanirpf = id.withholdings().value()`.
Document the column-vs-VO distinction in javadoc: the mapper's cap
gates the **persisted column** (legacy rows may carry values outside
the VO invariant); the VO's `MAX = 100.00` gates **DTO → Domain input**
(explore.md §6 #4).

**Public surface**:

```
static final int WITHHOLDING_MAX = 100;            // persisted-column cap
static WithholdingRate toDomain(BigDecimal tanirpf); // null / ZERO / negative / >100 → null
```

#### 3.1.6 `CountryColumnResolver` (new)

Owns the entity-state → Country VO projection with the fallback chain.
**Naming note**: this is a "resolver" not a "translator" because both
methods take entity state (not VO inputs) per the orchestrator's Q1
default. Co-locates `SPAIN_CODE = "ES"` (used 3× in the country
cohort: `resolveCountryCode` ×2, `resolveCountry` ×1).

**Public surface**:

```
private static final String SPAIN_CODE = "ES";
static CountryCode resolveCountryCode(CustomerEntity entity);       // reads identification-side only
static Country resolveCountry(CustomerEntity entity, PostalCodeProjection postalProjection);
```

The first method is the inverse of `CifColumnTranslator.toColumn` for
the `tipivacl2 ∈ {1, 4}` branch. The `tipivacl2 ∈ {2, 3}` branch
reads `cif.substring(0, 2)` as the alpha-2 — this is the **Canary
Islands fiscal rule**, NOT a CIF round-trip rule, and is NOT
deduplicated with `CifColumnTranslator` (explore.md §6 #3 explicit).

### 3.2 `CustomerIdentificationMapper` (refactored)

Becomes a thin orchestrator. Each `toEntity` / `toDomain` body is one
line per translator invocation. Holds the cross-embeddable read seam
(`resolveTaxInvestment` + `TIPCLI_DIS2`) and the column truncate
constants (`NOM_MAX = 120`, `NOMCOM_MAX = 50`).

**Public surface** (package-private):

```
static void toEntity(CustomerEntity entity, CustomerIdentification id);
static CustomerIdentification toDomain(CustomerEntity entity, PostalCodeProjection postalProjection);
static boolean resolveTaxInvestment(CustomerEntity entity);
private static final String TIPCLI_DIS2 = "DIS2";
private static final int NOM_MAX = 120;          // mirrors @Column(length=120)
private static final int NOMCOM_MAX = 50;        // mirrors @Column(length=50)
```

> **Naming symmetry note** (orchestrator Q-addendum, user instruction
> 2026-10-04): the write-direction method is renamed from `apply(...)`
> to `toEntity(...)` so the orchestrator exposes the same
> `toEntity` / `toDomain` symmetry the facade
> (`CustomerEntityMapper.toEntity` / `toDomain`, lines 30 and 44)
> already uses. The `CustomerEntityMapper.applyIdentification(...)`
> package-private delegation method is **kept** under that name (it's
> part of the test seam); its **internal call site** changes from
> `CustomerIdentificationMapper.apply(entity, id)` to
> `CustomerIdentificationMapper.toEntity(entity, id)`. Renaming the
> facade's `apply*` family is **out of scope** for this change (would
> touch 5 sibling sub-mappers; see Out of Scope).

Constants `SPAIN_CODE`, `CIF_MAX`, `WITHHOLDING_MAX` are **moved out**
— co-located with their translators per ADR-009 §3.2. The orchestrator
shrinks from 210 lines to ~30–40.

### 3.3 `CustomerEntityMapper` (facade) — public surface unchanged

The facade re-export is the **only** public surface for the test seam
and the `WingestCustomerGateway` consumer. The public method names
(`toEntity`, `toDomain`, `resolveCif`, `resolveCountryCode`, `CIF_MAX`)
are unchanged. **Two internal edits**:

1. `applyIdentification(entity, id)` body: `CustomerIdentificationMapper.apply(entity, id)` → `CustomerIdentificationMapper.toEntity(entity, id)` (rename — orchestrator Q-addendum).
2. `CIF_MAX` re-export flips its source: `CIF_MAX = CustomerIdentificationMapper.CIF_MAX` → `CIF_MAX = CifColumnTranslator.CIF_MAX`.

```
public static final int CIF_MAX = CifColumnTranslator.CIF_MAX;

static void applyIdentification(CustomerEntity entity, CustomerIdentification id) {
    CustomerIdentificationMapper.toEntity(entity, id);
}
```

(`CIF_MAX` remains `public static final int = 20` per the
explore.md §8.1 visibility rule. `git grep -n
'CustomerIdentificationMapper.CIF_MAX' .` returns 0 — verified before
the apply phase.)

---

## 4. Scope — Out of Scope (explicit)

- **No test code, no test plan, no test edits.** Even outline tests.
  The user has explicitly deferred tests to a later session, after the
  refactor is approved. The next session plans them. This proposal does
  NOT reference specific `@Test` or `@ParameterizedTest` methods as
  part of its deliverables — only as **Risk** evidence (the existing
  test seam that must remain green).
- **No behaviour change.** Every public / package-private method must
  produce identical output for identical input. The parsing
  asymmetries (null-on-invalid vs throw-on-invalid), the
  `NumberFormatException` swallow, the `parsed <= 0` filter, the
  `WITHHOLDING_MAX = 100` upper bound, the regex `[A-Z0-9]{2}` filter
  — all five are **load-bearing** and preserved verbatim (explore.md
  §8.3 verbatim list).
- **No new sub-package.** Translators live in
  `…/external/wingest/mapper/` alongside the existing sub-mappers. No
  new `package-info.java`. No `translator/` sub-package.
- **No new module.** Refactor stays in `customer/`.
- **No ADR change.** No new ADR, no ADR delta. The convention is
  already encoded in ADR-002 §5 (clean-architecture), ADR-007 §3.7
  (read-path discipline), ADR-009 §3.2 (cap-location rule), and
  ADR-011 (country split). The decomposition is mechanical — no
  architectural decision to record.
- **No new VO.** No VO invariant change. `CountryCode`, `Country`,
  `ResidenceType`, `VatRegime`, `GroupCode`, `WithholdingRate`,
  `VatNumber` are all unchanged on the production side. Translators
  bind to the same VOs they do today.
- **No edits to `WingestCustomerGateway`.** The facade re-export
  (`CustomerEntityMapper.CIF_MAX`,
  `CustomerEntityMapper.resolveCif(...)`) keeps the call sites
  unchanged. No new import, no new line in the adapter.
- **No edits to `MappingUtils`.** `truncate` and `nz` are shared
  across all sub-mappers; the new translators call them as
  `MappingUtils.truncate(...)` / `MappingUtils.nz(...)` exactly as
  today.
- **No edits to JPA entities.** `CustomerEntity`,
  `CustomerEntityIdentification`, `CustomerEntityCommercial`,
  `CustomerEntityAddress` are unchanged. The mapper translates their
  getters / setters; the translator split does not touch the entities.
- **No edits to `CustomerCommercialMapper` or `CustomerOthersMapper`**
  (the cross-embeddable `resolveTaxInvestment` stays in the
  identification orchestrator — explore.md §8.7 + Q5 default).
- **No `git grep` edits to openspec specs.** `postal-code-lookup` and
  `payment-method-lookup` capabilities are owned by `shared/` and are
  unrelated to this internal mapper refactor. No delta.
- **No production DataSource config.** AGENTS.md §6.2 — deferred to
  the `wingest-customer-adapter` and `wingest-postal-codes-adapter`
  follow-ups.
- **No Testcontainers swap from H2 `MODE=MSSQLServer`.** AGENTS.md §6.2.
- **No PR creation.** Per orchestrator `delivery=single-pr` decision
  and AGENTS.md §9. Work-unit commits on a feature branch only.

---

## 5. Approach (the HOW)

Three sequential slices. Each slice is its own work-unit commit,
scoped to stay under the 400-line review budget. **No test code is
produced in this session**; the verification commands listed below
are the commands the **next session** runs after tests are planned.

### 5.1 Slice 1 — Extract `CifColumnTranslator` + `ResidenceTypeColumnTranslator` + `CountryColumnResolver`

**Files in**:

- `customer/.../wingest/mapper/CifColumnTranslator.java` (new — ~30 LoC)
- `customer/.../wingest/mapper/ResidenceTypeColumnTranslator.java` (new — ~20 LoC)
- `customer/.../wingest/mapper/CountryColumnResolver.java` (new — ~35 LoC)

**Files out**:

- `CustomerIdentificationMapper.java` — `resolveCif`,
  `resolveVatNumber`, `resolveTipivacl2`, `resolveResidenceType`,
  `resolveCountryCode`, `resolveCountry`, `SPAIN_CODE` constants —
  **moved** to the new translators.
- `CustomerEntityMapper.java` — single-line edit:
  `CIF_MAX = CustomerIdentificationMapper.CIF_MAX` →
  `CIF_MAX = CifColumnTranslator.CIF_MAX`.

**Slice outcome**: CIF / residence-type / country translations are
isolated in three single-responsibility classes. The mapper keeps
`toEntity` + `toDomain` + `resolveTaxInvestment` + the truncate
constants (`NOM_MAX`, `NOMCOM_MAX`) + `TIPCLI_DIS2`.

**Acceptance** (next session):

```bash
JAVA_HOME=$(/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home) \
  ./mvnw -pl customer compile
```

The compile must succeed. The three new files compile against the
facade's re-export of `CIF_MAX`. `git grep -n
'CustomerIdentificationMapper.CIF_MAX' .` returns 0 (only the facade
re-exports it).

### 5.2 Slice 2 — Extract `VatRegimeColumnTranslator` + `GroupCodeColumnTranslator` + `WithholdingRateColumnTranslator`

**Files in**:

- `customer/.../wingest/mapper/VatRegimeColumnTranslator.java` (new — ~25 LoC)
- `customer/.../wingest/mapper/GroupCodeColumnTranslator.java` (new — ~25 LoC)
- `customer/.../wingest/mapper/WithholdingRateColumnTranslator.java` (new — ~20 LoC)

**Files out**:

- `CustomerIdentificationMapper.java` — `resolveTipivacli`,
  `resolveVatRegime`, `resolveCodter`, `resolveGroupCode`,
  `resolveWithholdings`, `WITHHOLDING_MAX` constant, the duplicated
  `[A-Z0-9]{2}` regex (kept verbatim with javadoc cross-reference to
  `VatRegime.VAT_REGIME_PATTERN`) — **moved** to the new translators.

**Slice outcome**: the mapper no longer carries any of the four
remaining single-responsibility violations. Only `toEntity` /
`toDomain` / `resolveTaxInvestment` / `NOM_MAX` / `NOMCOM_MAX` /
`TIPCLI_DIS2` remain.

**Acceptance** (next session):

```bash
JAVA_HOME=$(/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home) \
  ./mvnw -pl customer compile
```

### 5.3 Slice 3 — Refactor the orchestrator (drop the now-empty methods)

**Files in**: none — this slice is deletions + a thin re-write of
`CustomerIdentificationMapper`.

**Files out**:

- `CustomerIdentificationMapper.java` — **shrinks from ~155 LoC
  (post-Slice 2) to ~30–40 LoC**. The body of `toEntity(entity, id)` is
  10 lines, each one a translator invocation + entity setter. The body
  of `toDomain(entity, postalProjection)` is 12 lines, each one a
  translator invocation + VO construction. `resolveTaxInvestment`
  stays (cross-embeddable read seam — explore.md Q5 default).
  The write-direction method is renamed from `apply` to `toEntity`
  (orchestrator Q-addendum — naming symmetry with the facade's
  public `toEntity` / `toDomain` API).

**Slice outcome**: the mapper is a pure orchestrator. Adding a new
`VatRegime` bucket no longer edits the file that owns CIF / country /
etc. — each translator is its own switch (OCP).

**Acceptance** (next session):

```bash
JAVA_HOME=$(/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home) \
  ./mvnw -pl customer test
```

All ~95 test methods + ~50 parameterized rows in
`CustomerEntityMapperTest` pass unchanged (the next session runs this
— this proposal does not produce or edit any test).

### 5.4 Slice ordering rationale

Slices 1 → 2 → 3 are **stacked in single-responsibility cohesion
order**: the first slice extracts the three most distinct concerns
(CIF, residence, country), the second slice extracts the four that
remain (vat regime, group code, withholding, with the regex and
range-guard duplications), and the third slice shrinks the
orchestrator to its minimum. Each slice is independently reviewable
and independently reversible.

### 5.5 Architectural rationale

- The decomposition **mirrors the precedent** set by the in-flight
  `customer-entity-mapper-composition` decomposition: each
  sub-mapper is itself a `final class` with package-private methods
  (explore.md §"Convention precedent"). The new translators are the
  same shape — one less level of nesting.
- **ADR-007 §3.7 read-path discipline is preserved** by keeping the
  parser asymmetries duplicated (the
  `parsed <= 0` / `NumberFormatException`-swallow / `signum() == 0`
  / `compareTo(WITHHOLDING_MAX) > 0` / `[A-Z0-9]{2}` checks). Each
  translator's javadoc cross-references the VO factory whose invariant
  the read path is **relaxing** (e.g. `// null/empty/non-pattern →
  null; mirrors VatRegime.of which throws — read path discipline
  per ADR-007 §3.7`).
- **ADR-009 §3.2 cap-location rule is honoured** by co-locating
  `CIF_MAX` with `CifColumnTranslator`, `NOM_MAX` / `NOMCOM_MAX` with
  `CustomerIdentificationMapper.toEntity` (the column's truncation
  site — they are derived, not round-trip), and `WITHHOLDING_MAX` with
  `WithholdingRateColumnTranslator` (the column's read-path cap).
- **ADR-011 country split is respected**: translators bind to
  `CountryCode` / `Country` as today, never re-bundle country into a
  private `String` field (the **Q2 default**: bind to the same type
  as today's mapper — `CountryCode` for the `CIF`/`tipivacl2`
  branches, `Country` for the postal-projection branch — and survive
  the in-flight `change_contry_code_to_string` enum deletion
  mechanically because the constructor calls
  `new CountryCode(SPAIN_CODE)` will become
  `new Country(SPAIN_CODE, null)` once the enum is deleted; that is
  a **one-line update per translator**, not a structural change).

---

## 6. Dependency Graph

```
sdd-explore (DONE) ──┐
                     │
                     ├──> sdd-propose (THIS) ──> [STOP — user has stopped the session]
                     │                              spec / design / tasks / apply / verify / archive
                     │                              happen in subsequent sessions.
sdd-init/erp ───────┘
```

- **Explicit dependency on `sdd-explore`** (DONE, status `ok` — see
  explore.md §11).
- **Independent of other in-flight changes**, EXCEPT for the
  prerequisite** that `customer-entity-mapper-composition` MUST be
  committed before `solid_dry` opens (explore.md §8.6 + §9 Q7). The
  tasks phase will verify with `git log --oneline | head` that the
  composition commit is present. **If it is not present, the tasks
  phase stops and surfaces the missing prerequisite.**
- **Sequencing of the in-flight `change_contry_code_to_string` change**:
  this change is **mechanically survivable** in either order. The
  translators bind to the same types as today's mapper (Q2 default).
  If `change_contry_code_to_string` lands first, the new
  translators' constructor calls become
  `new Country(string, null)` (one line per translator). If
  `solid_dry` lands first, the follow-up migration is the same
  one-line update.

---

## 7. Checkpoints (commit-level)

Each checkpoint is a single work-unit commit. The diff size is the
estimated `git diff --stat` after the commit, against the parent.

| # | Slice | Commit summary | Diff size | Outcome (verifiable) |
|---|-------|----------------|-----------|----------------------|
| **S1** | Slice 1 — CIF / residence / country translators | `refactor(customer): extract CifColumnTranslator + ResidenceTypeColumnTranslator + CountryColumnResolver from CustomerIdentificationMapper` | ~120 LoC | `git grep -n 'CustomerIdentificationMapper.CIF_MAX' .` returns 0; `./mvnw -pl customer compile` green (next session); `CifColumnTranslator`, `ResidenceTypeColumnTranslator`, `CountryColumnResolver` exist as `final class` |
| **S2** | Slice 2 — vat regime / group code / withholding translators | `refactor(customer): extract VatRegimeColumnTranslator + GroupCodeColumnTranslator + WithholdingRateColumnTranslator from CustomerIdentificationMapper` | ~110 LoC | `./mvnw -pl customer compile` green (next session); the four remaining SRP violations are isolated |
| **S3** | Slice 3 — orchestrator shrink | `refactor(customer): shrink CustomerIdentificationMapper to thin orchestrator (~30–40 lines)` | ~80 LoC | `CustomerIdentificationMapper.java` ≤ 50 LoC (down from 210); `./mvnw -pl customer test` green (next session); the ~95 test methods + ~50 parameterized rows in `CustomerEntityMapperTest` pass unchanged |

**Total: ~310 LoC across 3 commits** — under the 400-line single-PR
budget per commit. The `single-pr` delivery strategy groups them onto
one feature branch with work-unit commits; no PR is created.

**Verification command** (next session, after S3 lands):

```bash
JAVA_HOME=$(/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home) \
  ./mvnw -pl customer verify
```

---

## 8. Risks

> Risks R1–R7 are restated from `openspec/solid_dry/explore.md`
> §8 with their disposition. R8 is the test-deferral constraint
> that applies to this session.

| # | Risk | Likelihood | Mitigation |
|---|------|------------|------------|
| **R1** | Visibility regression — `CIF_MAX` becomes unreachable from `WingestCustomerGateway` | **CLOSED** | The facade's `public static final int CIF_MAX = CifColumnTranslator.CIF_MAX` is the only public surface. `git grep -n 'CustomerIdentificationMapper.CIF_MAX' .` returns 0 (only the facade re-exports it). The translator's own `CIF_MAX` is package-private. No test binds to `CustomerIdentificationMapper.CIF_MAX` directly (verified — explore.md §8.1). |
| **R2** | Constants co-location — a future contributor binds to `CifColumnTranslator.CIF_MAX` directly, freezing its location | **MEDIUM** | The translator's `CIF_MAX` is package-private. The only `public` surface is the facade's re-export. The package-private discipline (matching the existing sub-mapper precedent) is the load-bearing guard. |
| **R3** | Parsing-semantics fragility — "simplification" of null-on-invalid → throw-on-invalid | **HIGH** (load-bearing) | The five load-bearing asymmetries (explore.md §8.3) are kept verbatim, with javadoc cross-references to the VO factories that **throw** on the same input: (a) `resolveVatRegime("r1")` → `null` (vs `VatRegime.of("r1")` → throw); (b) `resolveGroupCode("abc")` → `null` (vs `GroupCode.of(int)` doesn't take String — encoder/decoder dimension asymmetry); (c) `resolveWithholdings(-1)` → `null` (vs `WithholdingRate.of(-1)` → throw); (d) `WITHHOLDING_MAX = 100` upper bound (vs `WithholdingRate.MAX = 100.00` — different concern, same number); (e) the regex `[A-Z0-9]{2}` filter (vs `VatRegime.VAT_REGIME_PATTERN`). Each translator's javadoc names the VO factory it is mirroring. **No simplification allowed.** |
| **R4** | ADR-009 round-trip rule — `resolveCif` accidentally truncates | **CLOSED** | `CifColumnTranslator.toColumn` is the inverse — it composes the `cif` column from vatNumber + countryCode. No `truncate(...)` call. The cap lives in `CIF_MAX`; the length check stays in `WingestCustomerGateway.save(...)` unchanged. The error template (`CIF_TOO_LONG_MESSAGE`) is not touched. |
| **R5** | `CountryCode` → `Country` migration in flight (`change_contry_code_to_string`) | **MEDIUM** | Translators bind to the same types as today's mapper (Q2 default). The constructor calls `new CountryCode(SPAIN_CODE)` / `new CountryCode(postalProjection.countryCode())` become `new Country(string, null)` once the enum is deleted. **One-line update per translator**, not a structural change. The `SPAIN_CODE = "ES"` literal is raw `String` — survives either order. |
| **R6** | Working-tree state — composition commit uncommitted | **MEDIUM** (ordering risk) | **Prerequisite**: `customer-entity-mapper-composition` must be committed before `solid_dry` opens. The tasks phase verifies with `git log --oneline \| head` that the composition commit is present. **If the composition commit is missing, the tasks phase stops.** |
| **R7** | Cross-embeddable read locality — `resolveTaxInvestment` belongs in `CustomerCommercialMapper` | **CLOSED** (Q5 default) | `resolveTaxInvestment` stays in `CustomerIdentificationMapper`. The cross-embeddable locality smell is real but minor (explore.md §8.7); the read seam belongs where the `taxInvestment` field is consumed (the `CustomerIdentification` VO), not where the `tipcli` column is written. The orchestrator is the right home. |
| **R8** | No tests this session — the refactor ships without verifying the test seam remains green | **MEDIUM** (session constraint) | This is an explicit user constraint for this session. The next session plans the tests. The proposed `git diff --stat` is **estimated** (not measured), and the verification commands in §5 / §7 are the commands the **next session** runs. The orchestrator's contract is: the proposal must be reviewable from the seam description alone; the test seam (45 + 50 tests + parameterized) is the empirical proof. |

---

## 9. Out of Band (deferred)

These items are intentionally NOT in this change. They are listed here
so the orchestrator's downstream phases (design, tasks) do not
re-surface them:

- **Test code, test plan, test edits.** Deferred to the next session
  per the orchestrator constraint. The existing
  `CustomerEntityMapperTest` (~95 test methods + ~50 parameterized
  rows, ~2843 lines) is **unchanged in this session** and the next
  session plans the test strategy (likely: leave the existing file
  untouched; optionally add focused unit tests for each new
  translator). Reference: explore.md §7.
- **Testcontainers swap from H2 `MODE=MSSQLServer`.** AGENTS.md §6.2
  defers Testcontainers MSSQL to the `wingest-customer-adapter` and
  `wingest-postal-codes-adapter` follow-ups.
- **Production DataSource config.** AGENTS.md §6.2.
- **`CountryCode` → `Country` migration** (`change_contry_code_to_string`).
  Either order works mechanically; the migration handles the
  one-line constructor update when it lands.
- **PR creation.** Per orchestrator `delivery=single-pr` decision and
  AGENTS.md §9. Work-unit commits on a feature branch only.
- **Any ADR addition.** The decomposition is mechanical; ADR-002 §5,
  ADR-007 §3.7, ADR-009 §3.2, and ADR-011 already cover it.

---

## 10. Rollback Plan

If this change ships and must be reverted:

1. **Revert the three work-unit commits in reverse order** (S3 → S2
   → S1). The change is isolated to
   `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/`
   — six new translator / resolver files plus the shrunken mapper,
   plus the one-line `CIF_MAX` constant-source edit in the facade. No
   other directory is touched.
2. **Single command**: `git revert <solid_dry-commit-sha>` (the
   branch head after S3 lands). Each revert commit is independent
   (the three slices are stacked cleanly — `git revert S3` brings
   the orchestrator back to its post-Slice-2 state, then `git revert
   S2` brings the four translators back, then `git revert S1` brings
   the three translators back).
3. **No persistent state changes.** The H2 test profile is reset
   between tests. Production data is untouched.
4. **No Datom contract changes.** DTOs are unchanged. The wire
   contract is unchanged. Datom sees the same JSON schema before and
   after the revert.
5. **No production wiring touched.** AGENTS.md §6.2.

**Rollback cost**: ~5 minutes (`git revert` + clean rebuild + smoke
compile). Low blast radius.

---

## 11. Dependencies

- **Internal**:
  - `CustomerEntityMapper` facade — public re-export of
    `CIF_MAX`, `resolveCif`, `resolveCountryCode`, `resolveTipivacli`,
    `resolveTaxInvestment`, `resolveGroupCode`, `resolveVatRegime`,
    `resolveWithholdings`, `applyIdentification`. Unchanged public
    surface. **One-line** edit to `CIF_MAX = CifColumnTranslator.CIF_MAX`.
  - `MappingUtils` — `truncate(...)` and `nz(...)` are called by the
    new translators exactly as the current mapper calls them.
    Unchanged.
  - `CustomerEntity` + `CustomerEntityIdentification` +
    `CustomerEntityCommercial` + `CustomerEntityAddress` — JPA
    mirrors. Unchanged. Translators call their getters / setters.
  - `CustomerIdentification` aggregate root — domain VO. Unchanged.
- **External**: none. No new Maven dependencies. No new imports
  outside the existing `…/external/wingest/mapper/` package.
- **Build**: no new Maven dependencies. All work is in
  `customer/` (already on the build path).
- **Prerequisite**: `customer-entity-mapper-composition` MUST be
  committed before `solid_dry` opens. Verify with
  `git log --oneline | head` that the composition commit is present.
  **If absent, the tasks phase stops and surfaces the missing
  prerequisite.**

---

## 12. Success Criteria

- [ ] `./mvnw -pl customer compile` runs green after each slice
      (verified by the next session).
- [ ] `CustomerIdentificationMapper.java` is **≤ 50 lines** (down
      from 210) after S3.
- [ ] **6 new `final class` package-private files** exist in
      `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/`:
      `CifColumnTranslator`, `ResidenceTypeColumnTranslator`,
      `VatRegimeColumnTranslator`, `GroupCodeColumnTranslator`,
      `WithholdingRateColumnTranslator`, `CountryColumnResolver`.
- [ ] `CustomerEntityMapper.CIF_MAX` is still `public static final
      int = 20`, re-exported from `CifColumnTranslator.CIF_MAX`.
- [ ] `git grep -n 'CustomerIdentificationMapper.CIF_MAX' .` returns
      **0** (only the facade re-exports it).
- [ ] The ~95 test methods + ~50 parameterized rows in
      `CustomerEntityMapperTest` remain green (verified by the next
      session's `./mvnw -pl customer verify`). **No test file edits
      in this session.**
- [ ] No edits to any file outside
      `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/`
      (one-line `CIF_MAX` constant-source edit in the facade is the
      only file outside `customer/` touched; in this proposal's
      scope, this edit lives **inside** the same package — the
      `mapper/` sub-package is the refactor scope).
- [ ] Conventional commit messages on each work-unit commit
      (`refactor(customer):` per AGENTS.md §9). No "Co-Authored-By"
      or AI attribution per AGENTS.md.
- [ ] No PR creation, no remote push — `single-pr` delivery via
      work-unit commits on a feature branch.
- [ ] `git log --oneline | head` shows the
      `customer-entity-mapper-composition` commit BEFORE the
      `solid_dry` S1 commit lands (prerequisite per R6).

---

## 13. Capabilities (the CONTRACT with `sdd-spec`)

> Researched `openspec/specs/`. There are **two existing
> capabilities**: `postal-code-lookup` (introduced by the archived
> `wingest_postal_codes` change and modified by the in-flight
> `change_contry_code_to_string` change) and `payment-method-lookup`
> (introduced by `wingest_payment_methods`). Neither is touched by
> this refactor at the contract level — both are owned by `shared/`
> reference-data lookups, while this refactor is internal to
> `customer/.../mapper/`.

### New Capabilities

- **None.** The change introduces no new capability. The new
  translators are internal infrastructure that does not appear in
  any HTTP contract, DTO, or use-case contract.

### Modified Capabilities

- **None.** No existing capability's REQUIREMENTS change. The mapper
  is internal infrastructure — its public surface (the facade's
  13-entry-point seam + `CIF_MAX`) is byte-identical.

**Statement**: **No capability delta.** `sdd-spec` for this change
**will be a no-op or skipped with rationale**. The orchestrator
should record this explicitly in the spec phase's coverage report:
`CustomerIdentificationMapper` is internal infrastructure; its
decomposition does not alter any contract, DTO, or use case. The
existing `postal-code-lookup` capability (the only one the
explore.md §11 mentioned as related) is unrelated to this refactor.

---

## 14. Deliverables preview (for `sdd-tasks`)

> High-level task groups. NOT broken into actionable tasks with
> checks yet — that's the next phase. The next session will plan
> the tests separately, per the orchestrator's `no tests in this
> session` constraint.

- **T1** — `CifColumnTranslator` + `ResidenceTypeColumnTranslator`
  + `CountryColumnResolver` (Slice 1). ~85 LoC production.
- **T2** — `VatRegimeColumnTranslator` + `GroupCodeColumnTranslator`
  + `WithholdingRateColumnTranslator` (Slice 2). ~70 LoC production.
- **T3** — Orchestrator shrink (Slice 3). ~80 LoC delta (negative —
  deletions + thin re-write).
- **T4** — Facade `CIF_MAX` constant-source one-liner (Slice 1
  pre-req). 1 LoC production.
- **T5** — Work-unit commits per the `work-unit-commits` skill;
  **no PR creation**.

Total LoC estimate: **~310 LoC production** across 3 work-unit
commits. Test LoC: **0 this session** (next session plans them).
Docs LoC: **0** (no ADR addition, no SPEC delta, no spec delta).
Per-commit average: ~103 LoC, well under the 400-line budget.

---

## 15. Review Workload Forecast

| Group | Production LoC | Test LoC (this session) | Docs LoC | Total |
|-------|----------------|--------------------------|----------|-------|
| Slice 1 (T1 + T4) | ~85 | 0 | 0 | ~85 |
| Slice 2 (T2) | ~70 | 0 | 0 | ~70 |
| Slice 3 (T3) | ~80 (deletion-heavy) | 0 | 0 | ~80 |
| **TOTAL** | **~235** | **0** | **0** | **~235** |

This is **well under the 400-line PR review budget per commit** and
under the 400-line total budget per the orchestrator's
`review=400 lines` policy. The work-unit commit slicing is clean and
each commit has a measurable outcome (see §7).

**Forecast: low risk for review.** The diffs are small, the seam
descriptions are concrete, and the verification commands in §5 / §7 are
the commands the next session runs. The only residual risk is the
session constraint itself (R8) — the refactor ships without an
in-session test run, and the next session is the one that verifies
the test seam remains green.

---

*End of proposal. No code produced. No file outside
`openspec/solid_dry/` created.*