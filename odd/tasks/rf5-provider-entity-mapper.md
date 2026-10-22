---
id: rf5-provider-entity-mapper
module: provider
title: "Puente Entity–Domain de Provider: fachada más seis sub-mappers"
status: draft
updated: 2026-10-14
rf: RF-5
---

# Feature: rf5-provider-entity-mapper

## Objective

Create the `Entity ↔ Domain` bridge for `Provider`, parallel to
`CustomerEntityMapper`. A root `ProviderEntityMapper` composes 6
sub-mappers (Identification, Commercial, PaymentMethod, Contact,
Address, Others) + helpers (`ProviderColumnResolvers`, `MappingUtils`,
`AddressFormatter`, `UsupropFormatter`). Every mapper is a pure
projector — no `EntityManager`, no Spring, no DB; it translates
between the domain language (`ProviderIdentification`,
`ProviderCommercial`, etc.) and the JPA entity fields
(`ProviderEntityIdentification`, etc.).

## Problem

The provider `proveedo` table already has 59 fields mapped with
`@Column`/`@Convert` (commit `fb71ebf`). What's missing is the mapper
that uses those 59 fields as the **destination** for Datom-sourced
data and as the **source** for the read-after-UPSERT reload. The
gateway (next feature) needs both directions.

## Design decisions (carry-over from prior sessions — DO NOT renegotiate)

- **6 sub-mappers + root**, parallel to customer. Subpackage layout
  follows `ADR-010` (per-phase sub-packages) — flat `mapper/` only
  holds the root facade and the cross-phase helpers
  (`MappingUtils`, `ProviderColumnResolvers`).
- **Entity → Domain uses the constructor bypass**
  (`new Provider(...)`, `new ProviderCommercial(...)`); JPA hydration
  is read-only and may read legacy rows that would not pass the
  validation of `create(...)` (per `ADR-007` §3.8 — "the mapper is the
  SOLE caller of the bypass").
- **Domain → Entity uses the validated factories**
  (`Provider.create(...)`) because the input comes from Datom and is
  fresh.
- **`estiso` storage = `String.valueOf(isoStatus.ordinal())`**. The
  DDL `char(4)` receives `"0   "`; `TrimmedStringConverter` (already
  local in `provider/.../converter/`) trims on read.
- **`acreedor` from `ProviderType`**: `acreedor = (providerType ==
  CREDITOR)`. Lossy: `CARRIER` and `PROVIDER` collapse to `false`.
  Tolerated in the round-trip test (documented in
  `provider/docs/provider-entity-non-mapped-columns.md` §6).
- **`tipfac` NOT translated** — phantom resolved at T14a (option a,
  the field was deleted). `ProviderCommercial` VO no longer carries
  `billingType` (2026-10-14, commit `e38460a`).
- **CIF round-trip**: the mapper is a pure projector (no length
  check). The guard lives in the adapter (future
  `WingestCifValidator`). See `skills/truncation-policy/SKILL.md` §1.
- **Cross-module reuse of projections**:
  `PostalCodeProjection` (from `LocatePostalCodeUseCase`),
  `PaymentMethodProjection` (from `LocatePaymentMethodUseCase`),
  `Currency` (from `shared/.../payment/`). The gateway passes them
  to the mapper as parameters — the mapper does NOT resolve them.
- **Provider pom depends on `erp-bridge-shared` only**, NOT on
  `erp-bridge-customer`. Every translator/resolver/formatter that
  the customer has must be duplicated in `provider/.../mapper/` as
  a provider-local class (ADR-005 §6 — duplication is the design).

## Field inventory per sub-mapper

| Sub-mapper | Fields | Source on entity | Source in domain |
|---|---|---|---|
| `ProviderIdentificationMapper` | `cif`, `tipodni`, `regiva`, `tanirpf`, `tangasfin`, `irpfbastot`, `gfinbastot`, `tipiva`, `codter`, `tipivacl2`, `nom` | `ProviderEntityIdentification` (11) | `ProviderIdentification` |
| `ProviderCommercialMapper` | `tippor`, `tandespro`, `tandescom`, `codpun`, `estiso`, `envped`, `trans`, `actcom`, `punver`, `acreedor` | `ProviderEntityCommercial` (10) | `ProviderCommercial` |
| `ProviderPaymentMethodMapper` | `forpag`, `diapag1`, `diapag2`, `pripag`, `entpag`, `numpag`, `coddiv` | `ProviderEntityPaymentMethod` (7) | `PaymentMethod` (shared) + `Currency` (parameter) |
| `ProviderContactMapper` | `tel1`, `tel2`, `email`, `percon` | `ProviderEntityContact` (4) | `Contact` (shared) |
| `ProviderAddressMapper` | `call1`, `call2`, `codpos`, `usuprop` | `ProviderEntityAddress` (4) | `Address` (shared) + `PostalCodeProjection` (parameter) |
| `ProviderOthersMapper` | `obs`, `aviso`, `pagweb`, `codidi`, `cuecon`, `cueconser`, `acc`, `codean`, `condentr`, `horarioent`, `desope`, `bloquear`, `nocontab`, `obsoleto`, `duarel`, `ipnr`, `scrap`, `prorrata`, `mincompra`, `codprofis`, `ts`, `comts` | `ProviderEntityOthersFields` (22) | `Provider` aggregate |

Total = 1 (PK `CODPRO`) + 11 + 10 + 7 + 4 + 4 + 22 = 59 mapped
columns.

## Specific behaviours

### ProviderIdentificationMapper

- `cif` — round-trip projector (`ProviderCifColumnTranslator.toColumn(id)`
  → `vatNumber + (countryCode if non-Spain)`), cap mirrored from DDL
  `varchar(20)`. **Public constant `CIF_MAX = 20`** on the translator
  (the future `WingestCifValidator` reads it).
- `tipodni` — `ProviderTipodniColumnTranslator.toColumn(identificationType)`
  (mirror of `customer/.../TipodniColumnTranslator`).
- `regiva` — `vatRegime.code()` when `vatRegime != null`; else leaves
  the persisted column untouched (parallel to customer's `regiva`
  write-through).
- `tanirpf` — entity constructor already sets `BigDecimal.ZERO`. No
  domain source yet (`WithholdingRate` VO not in provider). Mapper
  does NOT touch the column.
- `tangasfin` — `ProviderFinancialExpenseRateColumnTranslator.toColumn(financialExpenseRate)`
  (mirror of `WithholdingRateColumnTranslator`). Null input → ZERO
  (DDL default).
- `irpfbastot` / `gfinbastot` — entity constructor already sets `1`
  (project rule). Mapper does NOT touch the columns.
- `tipiva` — `ProviderVatRegimeColumnTranslator.toColumn(vatRegime)`
  (mirror of customer's `TIPIVACLI` translation: R2 → "D", R3/R4… →
  "E", default → "M"). Null `vatRegime` → "M" (DDL default).
- `codter` — entity constructor already sets `""`. Provider has no
  `GroupCode` VO; mapper does NOT touch the column.
- `tipivacl2` — `ProviderResidenceTypeColumnTranslator.toColumn(residenceType)`
  (mirror of customer). Null → 1 (DDL default `SPAIN`).
- `nom` — `MappingUtils.truncate(legalName.value(), NOM_MAX=100)`.

Read path uses the **bypass canonical** for sub-VOs (`new LegalName(...)`,
`new TradeName(...)`, etc.) — legacy rows that would fail `create(...)`
must still hydrate (ADR-007).

### ProviderCommercialMapper

- `tippor` — verbatim from `shippingService.value()` (mirror of
  customer; no override matrix for provider — Datom always sends the
  final string).
- `tandespro` / `tandescom` — entity defaults to `BigDecimal.ZERO`;
  no domain source. Mapper does NOT touch.
- `codpun` — entity defaults to `0`; no domain source. Mapper does
  NOT touch.
- `estiso` — `String.valueOf(isoStatus.ordinal())` on write; on read,
  parse ordinal back to `IsoStatus` (out-of-range throws
  `IllegalStateException` — mirrors customer tipodni).
- `envped` / `trans` / `actcom` / `punver` — entity defaults to
  `false`; no domain source. Mapper does NOT touch.
- `acreedor` — `providerType == CREDITOR` on write. On read,
  `acreedor=true → ProviderType.CREDITOR`; `acreedor=false` collapses
  to `ProviderType.PROVIDER` (lossy — `CARRIER` is unrecoverable;
  documented per `provider/docs/provider-entity-non-mapped-columns.md`
  §6).

### ProviderPaymentMethodMapper

- `forpag` — comes from the `PaymentMethodProjection.forpag()`
  parameter (gateway resolves via `LocatePaymentMethodUseCase`).
  Mirrors customer `PaymentMethodMapper.toEntity(... forpagCode)`.
- `diapag1` / `diapag2` — `ProviderPaymentDaysColumnTranslator.toColumn`
  (mirror of customer; 0/1/2 days → set both columns; ≥3 throws
  `IllegalStateException` — adapter guard).
- `pripag` / `entpag` / `numpag` — `intervalDays.value()`,
  `(numPay > 1 ? intervalDays.value() : 0)`, `numberOfPayments.value()`
  (mirror of customer `PaymentMethodMapper`).
- `coddiv` — `ProviderCurrencyColumnTranslator.toColumn(currency)`:
  EUR → `"   "` (3 spaces, DDL sentinel), USD → `"002"`, GBP →
  `"003"` (mirror of customer).

Read path: `coddiv` → `Currency` via `ProviderCurrencyColumnTranslator.toDomain`
(crosses embeddable boundary — happens ONLY in the root
`ProviderEntityMapper.toDomain`, NOT in `PaymentMethodMapper`).
This is the SRP discipline mirrored from customer.

### ProviderContactMapper

- `tel1` — `phone.localNumber()` (mirror customer).
- `tel2` — always `""` (provider VO `Contact` has only one
  `PhoneNumber`; no `contactPhone2`).
- `email` — `MappingUtils.truncate(email.value(), EMAIL_MAX=100)`
  (derived, silently truncated per `truncation-policy`).
- `percon` — `MappingUtils.truncate(ProviderContactNameFormatter.format(first, last), PERCON_MAX=100)`
  (provider column is `varchar(100)`, larger than customer's `varchar(50)`).

Read path uses the bypass canonical for `PhoneNumber` (legacy
malformed phones round-trip).

### ProviderAddressMapper

- `cal1` — `AddressFormatter.formatStreet(...)` (mirror customer; cap
  mirrored from DDL `varchar(100)`).
- `cal2` — `MappingUtils.truncate(city.value(), CAL2_MAX=100)` (mirror
  customer).
- `codpos` — `postalProjection.codpos()` (NOT `address.postalCode()`
  — the projection is the source of truth for postal codes, per the
  task description). When `postalProjection == null`, falls back to
  `address.postalCode().value()` (legacy tolerance).
- `usuprop` — `UsupropFormatter.format(legalName, cal1, postalCode, city, projection)`
  (mirror customer; 4-line composition joined with `\n`).

Read path uses the bypass canonical for sub-VOs.

### ProviderOthersMapper

- `ts` — `LocalDateTime.now()` on write (interpretation B, mirror
  customer; `@UpdateTimestamp` on `comts` only).
- `comts` — same as `ts` on write; Hibernate refreshes on UPDATE.
- `bloquear` — `customer.active()` mirror (provider does NOT invert
  the bit on read — the read path returns `active = !bloquear` in
  the root `toDomain`).
- `obs` — `customer.notes() != null ? notes : ""` (mirror customer).
- The other 18 fields (aviso, pagweb, codidi, cuecon, cueconser, acc,
  codean, condentr, horarioent, desope, 7 booleans, 2 BigDecimals) have
  no domain source today; entity constructor sets their DDL defaults
  and the mapper does NOT touch them.

## Scope

**In:**

- 1 root `ProviderEntityMapper` + 6 sub-mappers (`identification/`,
  `commercial/`, `payment/`, `contact/`, `address/`, `others/`).
- Helpers in flat `mapper/`: `MappingUtils`, `ProviderColumnResolvers`,
  `AddressFormatter`, `UsupropFormatter`.
- Per sub-mapper + root: 1 test class in
  `provider/src/test/java/.../wingest/mapper/` (or the matching
  subpackage) covering toEntity and toDomain behaviour-shaped
  assertions, real VOs/aggregate (no Mockito on SUT), one assertion
  focus per `@Test`.

**Out (next features):**

- `WingestProviderJpaRepository` + `WingestProviderGateway` — next
  feature.
- Use case, DTOs, controller, swagger.
- IT layer (Testcontainers).
- `git commit` (user owns git state per AGENTS.md §9).

## Constraints

- **Clean architecture** (`skills/clean-architecture/SKILL.md`):
  mapper in `infrastructure/erp/wingest/mapper/`, imports `domain/`
  and the JPA entity; never the reverse. **No `@EntityManager`,
  `@PersistenceContext`, `@Autowired`, `@SpringBootTest`** in any
  mapper file. Mappers are `final` with `static` methods (mirror
  `CustomerEntityMapper`).
- **No Lombok, no Javadoc** (AGENTS.md §3 + §10).
- **TDD strict** (`skills/tdd-strict/SKILL.md`) — RED → GREEN →
  REFACTOR per behaviour. Mocks only for external dependencies; VOs
  and aggregate are real, never.
- **Test names by behaviour** (e.g.
  `cif_with_country_es_pays_vat_verbatim`, `estiso_ordinal_round_trip`,
  `acreedor_true_with_creditor_provider_type`,
  `coddiv_eur_returns_three_spaces`,
  `tel2_always_empty_when_contact_has_phone`,
  `codpos_from_postalProjection_when_provided`,
  `ts_stamped_to_now_on_every_to_entity_call`).
- **One assertion focus per `@Test`**. Multiple `@Nested` classes
  allowed for grouping.

## Task checklist (TDD-r)

Each sub-mapper is 1 cycle RED → GREEN. Listed in dependency order
(Identification first because the root composes it). Within each task,
the file-write pairs (RED test → GREEN impl) are split work units.

| ID  | Cycle | File(s) | Behaviour summary |
|-----|-------|---------|-------------------|
| T0  | helpers | `MappingUtils.java`, `ProviderColumnResolvers.java` | `MappingUtils` mirrors customer. `ProviderColumnResolvers` exposes `CIF_MAX`, `resolveCif`, `resolveCountryCode` (mirrors customer, parameterized over provider identification). Pre-cycles the helpers before the mappers depend on them. |
| T1  | Identification | `ProviderIdentificationMapperTest` → `ProviderIdentificationMapper` + `identification/ProviderCifColumnTranslator.java`, `ProviderTipodniColumnTranslator.java`, `ProviderVatRegimeColumnTranslator.java`, `ProviderResidenceTypeColumnTranslator.java`, `ProviderFinancialExpenseRateColumnTranslator.java` | One test per field (or compound fields): `nom` truncation, CIF verbatim with PT prefix, `tipodni` projection, `tipivacl2` projection, `tipiva` projection, `regiva` write-through, `tangasfin` projection, null-collapse for `vatRegime`/`residenceType`/`identificationType`. |
| T2  | Commercial | `ProviderCommercialMapperTest` → `ProviderCommercialMapper` + `commercial/ProviderProviderTypeColumnResolver.java`, `commercial/ProviderIsoStatusColumnTranslator.java` | `tippor` verbatim, `estiso` ordinal round-trip, `acreedor=true` ↔ `ProviderType.CREDITOR`, `acreedor=false` ↔ `ProviderType.PROVIDER` (lossy — documented), `acreedor=false` ↔ `ProviderType.CARRIER` (lossy — documented). |
| T3  | PaymentMethod | `ProviderPaymentMethodMapperTest` → `ProviderPaymentMethodMapper` + `payment/ProviderPaymentDaysColumnTranslator.java`, `payment/ProviderCurrencyColumnTranslator.java` | `forpag` from `PaymentMethodProjection.forpag()`, `pripag`/`entpag`/`numpag` from `PaymentMethod` VOs, `diapag1`/`diapag2` from `PaymentDays`, `coddiv` sentinel for each Currency. |
| T4  | Contact | `ProviderContactMapperTest` → `ProviderContactMapper` + `contact/ProviderContactNameFormatter.java` | `tel1` from `phone.localNumber()`, `tel2` always `""`, `email` truncate, `percon` compose+truncate to `varchar(100)`. Read path: prefix always null, full percon lands on firstName. |
| T5  | Address | `ProviderAddressMapperTest` → `ProviderAddressMapper` + `address/ProviderUsupropFormatter.java` + flat `AddressFormatter.java` | `cal1` from `AddressFormatter.formatStreet`, `cal2` truncate, `codpos` from `PostalCodeProjection.codpos()` (fallback to `address.postalCode()`), `usuprop` 4-line composition. |
| T6  | Others | `ProviderOthersMapperTest` → `ProviderOthersMapper` | `ts`/`comts` stamped via `LocalDateTime.now()`, `bloquear` mirrors `active`, `obs` mirrors `notes` (null→""), other 18 fields at DDL default. |
| T7  | Root | `ProviderEntityMapperTest` → `ProviderEntityMapper` | Round-trip `toEntity → toDomain` for a valid `Provider`; tolerates the lossy `ProviderType.CARRIER ↔ acreedor=false` collapse. `toDomain(null) → null`. |

TDD ordering: each row above is a separate RED → GREEN cycle. The
helpers (T0) come first so the mappers can call them. Within a row,
the test is written FIRST and the implementation SECOND.

## Verification

```bash
export JAVA_HOME=/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"

./mvnw -pl provider test-compile -q                  # exit 0
./mvnw -pl provider test -q                          # 33 (existing) + ~17 new = ~50 tests verde
grep -rn '@EntityManager\|@PersistenceContext\|@Autowired\|@SpringBootTest' provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/   # empty
grep -rn 'Lombok\|@Data\|@Builder' provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/  # empty
grep -rn 'mock(' provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/  # empty (no mocks on VOs/aggregate)
```

## Acceptance criteria

- 1 root + 6 sub-mappers + 4 helpers = 11 main classes under
  `provider/src/main/java/.../wingest/mapper/` (flat helpers +
  subpackages for translators).
- 7 test files under `provider/src/test/java/.../wingest/mapper/`
  (`*Test.java` suffix — no `*IT.java`; Testcontainers layer comes
  with the gateway feature).
- `./mvnw -pl provider test -q` → 0 failures.
- Cero mocks sobre VOs/aggregate (verifiable con `grep -rn 'mock('
  provider/src/test/java/.../wingest/mapper/`).
- Round-trip test del root demonstrates lossy `ProviderType.CARRIER
  ↔ acreedor=false` collapse (test passes — collapse is accepted,
  documented in `provider/docs/provider-entity-non-mapped-columns.md`
  §6).

## TDD mode

**Active.** Strict TDD per `skills/tdd-strict/SKILL.md`. Every cycle
is RED → GREEN. RED is `assertion failure` (not compile error) — the
sub-mapper classes already exist conceptually (defined above), so the
natural RED is the JUnit failure against an empty body. Compile
errors are acceptable only when introducing the SUT shell.

## Progress

- [x] **T1** — Feature document + Engram mirror
- [ ] **T0** — `MappingUtils`, `ProviderColumnResolvers` (helpers)
- [ ] **T1** — RED test for `ProviderIdentificationMapper` (cif + identification fields)
- [ ] **T2** — GREEN: `ProviderIdentificationMapper` + 5 translators (in `identification/`)
- [ ] **T3** — RED test for `ProviderCommercialMapper` (estiso ordinal, acreedor from ProviderType)
- [ ] **T4** — GREEN: `ProviderCommercialMapper` + 2 helpers (in `commercial/`)
- [ ] **T5** — RED test for `ProviderPaymentMethodMapper` (CODDIV sentinel)
- [ ] **T6** — GREEN: `ProviderPaymentMethodMapper` + 2 helpers (in `payment/`)
- [ ] **T7** — RED test for `ProviderContactMapper` (tel2 always empty)
- [ ] **T8** — GREEN: `ProviderContactMapper` + 1 helper (in `contact/`)
- [ ] **T9** — RED test for `ProviderAddressMapper` (codpos from PostalCodeProjection)
- [ ] **T10** — GREEN: `ProviderAddressMapper` + 2 helpers (`address/` UsupropFormatter + flat AddressFormatter)
- [ ] **T11** — RED test for `ProviderOthersMapper` (audit timestamps, interpretation B)
- [ ] **T12** — GREEN: `ProviderOthersMapper` (in `others/`)
- [ ] **T13** — RED test for `ProviderEntityMapper` (root round-trip tolerates lossy mappings)
- [ ] **T14** — GREEN: `ProviderEntityMapper` (root)
- [ ] **T15** — Verification sweep (mvnw test-compile + test + grep checks)

## Suggested work-unit commit messages (user executes)

```
feat(provider): ProviderEntityMapper helpers (MappingUtils, ProviderColumnResolvers)  (T0)
test(provider): red — ProviderIdentificationMapper (CIF + identification)             (T1)
feat(provider): ProviderIdentificationMapper (cif, tipodni, tipivacl2, tipiva, regiva, tangasfin, nom)
                                                                            (T2)
test(provider): red — ProviderCommercialMapper (estiso ordinal, acreedor from ProviderType)
                                                                            (T3)
feat(provider): ProviderCommercialMapper                                       (T4)
test(provider): red — ProviderPaymentMethodMapper (CODDIV sentinel)          (T5)
feat(provider): ProviderPaymentMethodMapper                                    (T6)
test(provider): red — ProviderContactMapper (tel2 always empty)               (T7)
feat(provider): ProviderContactMapper                                          (T8)
test(provider): red — ProviderAddressMapper (codpos from PostalCodeProjection)(T9)
feat(provider): ProviderAddressMapper                                          (T10)
test(provider): red — ProviderOthersMapper (audit timestamps, interpretation B)(T11)
feat(provider): ProviderOthersMapper                                          (T12)
test(provider): red — ProviderEntityMapper root round-trip (tolerates lossy)(T13)
feat(provider): ProviderEntityMapper root                                     (T14)
```

(Una unidad de commit por ciclo RED → GREEN. Conventional Commits, scope
`provider:`, sin `Co-Authored-By`.)

## Project anchors (no duplicar, solo enlazar)

- `skills/clean-architecture/SKILL.md` §3, §4, §5.
- `skills/jpa-repository-conventions/SKILL.md` §1, §2, §3, §4, §5
  (informativo — el mapper NO toca la `@JpaRepository`).
- `skills/truncation-policy/SKILL.md` §1, §2 (CIF round-trip + cap
  constant placement).
- `skills/tdd-strict/SKILL.md` (todo el skill).
- `odd/tasks/rf5-provider-entity.md` §Design decisions + §Next step
  item #3.
- `provider/docs/provider-entity-non-mapped-columns.md` §5 (tipfac
  resuelto), §6 (pérdida `CARRIER ↔ acreedor=false`).
- `customer/src/main/java/.../wingest/mapper/` (parallel reference).

## Relevant files (planned)

- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/ProviderEntityMapper.java` — new (T14)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/MappingUtils.java` — new (T0)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/ProviderColumnResolvers.java` — new (T0)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/AddressFormatter.java` — new (T10)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/UsupropFormatter.java` — new (T10)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/identification/ProviderIdentificationMapper.java` — new (T2)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/identification/ProviderCifColumnTranslator.java` — new (T2)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/identification/ProviderTipodniColumnTranslator.java` — new (T2)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/identification/ProviderVatRegimeColumnTranslator.java` — new (T2)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/identification/ProviderResidenceTypeColumnTranslator.java` — new (T2)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/identification/ProviderFinancialExpenseRateColumnTranslator.java` — new (T2)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/commercial/ProviderCommercialMapper.java` — new (T4)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/commercial/ProviderProviderTypeColumnResolver.java` — new (T4)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/commercial/ProviderIsoStatusColumnTranslator.java` — new (T4)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/payment/ProviderPaymentMethodMapper.java` — new (T6)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/payment/ProviderPaymentDaysColumnTranslator.java` — new (T6)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/payment/ProviderCurrencyColumnTranslator.java` — new (T6)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/contact/ProviderContactMapper.java` — new (T8)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/contact/ProviderContactNameFormatter.java` — new (T8)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/address/ProviderAddressMapper.java` — new (T10)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/address/ProviderUsupropFormatter.java` — new (T10)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/others/ProviderOthersMapper.java` — new (T12)

Plus 7 test files (one per sub-mapper + root) under
`provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/`.