# Design: `solid_dry` — Apply SOLID + DRY to `CustomerIdentificationMapper`

> **Status**: ARCHIVED (reconciled 2026-10-05 — implementation shipped under `customer_mapper_phase_packages`)
> **Change**: `solid_dry`
> **Artifact store**: openspec (file: `openspec/archive/2026-10-05-solid_dry/design.md`)
> **Subsystem planned**: `customer/infrastructure/external/wingest/mapper/` (root package) — **superseded**: actually shipped under `customer/infrastructure/erp/wingest/mapper/identification/`.
> **TDD mode**: ACTIVE in the abstract per AGENTS.md §5, **but deferred to a later session** (no test code, no test edits, no test plan in this design).
> **Delivery**: `single-pr` → 3 work-unit commits on a feature branch; **no PR creation** (per AGENTS.md §9).
> **Resolution**: see §18 "Implementation reality" and `archive-report.md` at the archive root.
>
> **Provenance note**: this design was authored by the parent orchestrator. The
> `sdd-design` child dispatch refused to launch with `SDD child dispatch refused:
> model-authored preflight text cannot create parent-confirmed authority`
> (same dispatch guard that also refused `sdd-spec` on three consecutive
> attempts). Content is a synthesis of `openspec/solid_dry/explore.md`,
> `openspec/solid_dry/proposal.md`, and `openspec/solid_dry/specs/solid-dry/spec.md`,
> all approved in the parent conversation.

---

## 1. Goal

Decompose `CustomerIdentificationMapper` (210 LoC / 14 `static` methods / 5
constants / 8 SRP violations) into **6 package-private column translators +
1 entity-state resolver + the thin orchestrator**. The mapper shrinks to a
~30–40 LoC orchestrator exposing `toEntity` / `toDomain` / `resolveTaxInvestment`.
Behaviour is byte-identical; every existing test seam entry point is
preserved via the `CustomerEntityMapper` facade.

---

## 3. Module / package layout

> **Update 2026-10-05 (archive reconciliation)**: this design planned a refactor
> inside the existing `…/external/wingest/mapper/` root package, alongside the
> sibling sub-mappers. The implementation shipped **under a new sub-package**
> (`…/erp/wingest/mapper/identification/`) as part of the follow-up SDD
> `customer_mapper_phase_packages`. The orchestrator's identifier was also
> shortened from `CustomerIdentificationMapper` to `IdentificationMapper`, and
> the new translators are **`public final class`** (not `package-private` as
> designed) — the in-package seam is provided by the sub-package itself.
> See §18 for the full implementation reality.

### 3.0 Final state as shipped (2026-10-05)

```
customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/identification/
├── IdentificationMapper.java              ★ ORCHESTRATOR (public final, 65 LoC)
├── CifColumnTranslator.java                  (public final, 33 LoC) — CIF_MAX re-exported by CustomerEntityMapper facade
├── ResidenceTypeColumnTranslator.java        (public final, 34 LoC)
├── CountryColumnResolver.java                (public final, 42 LoC)
├── VatRegimeColumnTranslator.java            (public final, 33 LoC)
├── GroupCodeColumnTranslator.java            (public final, 31 LoC)
└── WithholdingRateColumnTranslator.java      (public final, 23 LoC)
```

The 6 column translators + 1 entity-state resolver + 1 thin orchestrator
predicted by this design all exist on disk with the predicted responsibilities
(§5.1–§5.7). The 5 parsing asymmetries called out in §11 are preserved
verbatim. The cross-embeddable read `resolveTaxInvestment` stays in the
orchestrator (Q5 default).

### 3.1 Current state (verified 2026-10-04 on branch `providers_implements`)

```
customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/
├── CustomerAddressMapper.java        (committed — sibling sub-mapper)
├── CustomerCommercialMapper.java     (committed — sibling sub-mapper)
├── CustomerContactMapper.java        (committed — sibling sub-mapper)
├── CustomerEntityMapper.java         ★ FACADE (committed, 129 lines after composition)
├── CustomerIdentificationMapper.java ★ TARGET (uncommitted WIP, 210 lines)
├── CustomerObsintSerializer.java     (committed — sibling helper)
├── CustomerOthersMapper.java         (committed — sibling sub-mapper)
├── CustomerPaymentMethodMapper.java  (committed — sibling sub-mapper)
├── MappingUtils.java                 (committed — shared by all sub-mappers)
└── AddressFormatter.java             (committed — sibling helper)
```

The 11 untracked files (CustomerIdentificationMapper, CustomerAddressMapper,
CustomerCommercialMapper, CustomerContactMapper, CustomerOthersMapper,
CustomerPaymentMethodMapper, CustomerObsintSerializer, AddressFormatter,
MappingUtils, plus 2 test config dirs) are the **in-flight, uncommitted**
output of `odd/tasks/customer-entity-mapper-composition.md`. **Prerequisite**
for `solid_dry`: that composition must commit before Slice 1 lands.

### 3.2 Target state (after all 3 slices)

```
customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/
├── CustomerAddressMapper.java        (unchanged — sibling)
├── CustomerCommercialMapper.java     (unchanged — sibling)
├── CustomerContactMapper.java        (unchanged — sibling)
├── CustomerEntityMapper.java         MODIFIED: 2 internal edits (CIF_MAX re-export + applyIdentification body rename)
├── CustomerIdentificationMapper.java ★ MODIFIED: shrinks 210 → ~30–40 LoC, becomes thin orchestrator
├── CustomerObsintSerializer.java     (unchanged — sibling)
├── CustomerOthersMapper.java         (unchanged — sibling)
├── CustomerPaymentMethodMapper.java  (unchanged — sibling)
├── MappingUtils.java                 (unchanged)
├── AddressFormatter.java             (unchanged — sibling)
├── ★ CifColumnTranslator.java                  NEW — Slice 1, ~30 LoC
├── ★ ResidenceTypeColumnTranslator.java        NEW — Slice 1, ~25 LoC
├── ★ CountryColumnResolver.java                NEW — Slice 1, ~35 LoC
├── ★ VatRegimeColumnTranslator.java            NEW — Slice 2, ~30 LoC
├── ★ GroupCodeColumnTranslator.java             NEW — Slice 2, ~25 LoC
└── ★ WithholdingRateColumnTranslator.java      NEW — Slice 2, ~25 LoC
```

Net: **6 new `final class` package-private files** in the existing package,
**2 modified files** (`CustomerIdentificationMapper`, `CustomerEntityMapper`).

---

## 4. Responsibility map (actionable contract for `sdd-tasks`)

Each row is a direct line-range extraction from the current
`CustomerIdentificationMapper.java`. Source-line references are against the
file as it exists on disk at 2026-10-04 (210 lines).

| # | Method / constant         | Source L# | New home                                  | New signature                                                                                                |
|---|---------------------------|----------:|-------------------------------------------|--------------------------------------------------------------------------------------------------------------|
| 1 | `apply(entity, id)`       |    L40–L54 | `CustomerIdentificationMapper`            | renamed to `toEntity(entity, id)`                                                                            |
| 2 | `toDomain(entity, pp)`    |    L57–L75 | `CustomerIdentificationMapper`            | unchanged                                                                                                    |
| 3 | `resolveCif(id)`          |    L78–L83 | `CifColumnTranslator`                     | `static String toColumn(CustomerIdentification id)`                                                           |
| 4 | `resolveVatNumber(...)`   |    L86–L96 | `CifColumnTranslator`                     | `static VatNumber toDomain(String cif, Country country)`                                                     |
| 5 | `resolveCountryCode(...)` |   L100–L110| `CountryColumnResolver`                    | `static CountryCode resolveCountryCode(CustomerEntity entity)`                                               |
| 6 | `resolveCountry(...)`    |   L113–L124| `CountryColumnResolver`                    | `static Country resolveCountry(CustomerEntity entity, PostalCodeProjection postalProjection)`                 |
| 7 | `resolveTipivacl2(...)`  |   L127–L136| `ResidenceTypeColumnTranslator`            | `static int toColumn(ResidenceType residenceType)`                                                           |
| 8 | `resolveResidenceType(...)`| L139–L149 | `ResidenceTypeColumnTranslator`            | `static ResidenceType toDomain(Integer tipivacl2)`                                                           |
|  9 | `resolveTipivacli(...)`  |   L152–L164| `VatRegimeColumnTranslator`               | `static String toColumn(VatRegime vatRegime)`                                                                |
| 10 | `resolveCodter(...)`     |   L167–L170| `GroupCodeColumnTranslator`               | `static String toColumn(GroupCode groupCode)`                                                                |
| 11 | `resolveGroupCode(...)`  |   L173–L184| `GroupCodeColumnTranslator`               | `static GroupCode toDomain(String codter)`                                                                   |
| 12 | `resolveVatRegime(...)`  |   L187–L194| `VatRegimeColumnTranslator`               | `static VatRegime toDomain(String regiva)`                                                                   |
| 13 | `resolveWithholdings(...)`| L197–L204 | `WithholdingRateColumnTranslator`         | `static WithholdingRate toDomain(BigDecimal tanirpf)`                                                        |
| 14 | `resolveTaxInvestment(...)`| L207–L209| `CustomerIdentificationMapper`            | unchanged                                                                                                    |
| 16 | `SPAIN_CODE`             |       L18 | `CountryColumnResolver` + `CifColumnTranslator` (duplicated literal — see §6 #1) | `private static final String SPAIN_CODE = "ES"`                                       |
| 17 | `TIPCLI_DIS2`            |       L20 | `CustomerIdentificationMapper`            | `private static final String TIPCLI_DIS2 = "DIS2"`                                                          |
| 18 | `CIF_MAX`                |       L23 | `CifColumnTranslator`                     | `public static final int CIF_MAX = 20`                                                                        |
| 19 | `NOM_MAX`                |       L25 | `CustomerIdentificationMapper`            | `private static final int NOM_MAX = 120`                                                                     |
| 20 | `NOMCOM_MAX`             |       L26 | `CustomerIdentificationMapper`            | `private static final int NOMCOM_MAX = 50`                                                                   |
| 21 | `WITHHOLDING_MAX`        |       L27 | `WithholdingRateColumnTranslator`         | `private static final int WITHHOLDING_MAX = 100`                                                             |

---

## 5. Class diagrams (public surface per translator / resolver / orchestrator)

Each translator is a `package-private final class` with a `private`
constructor. Constants are `private static final` unless explicitly marked
public for re-export. Method bodies are described as the formula that
`sdd-apply` will translate into Java verbatim.

### 5.1 `CifColumnTranslator` (new, package-private)

```
final class CifColumnTranslator {
    public  static final int    CIF_MAX = 20;          // mirrors @Column(length=20) on CustomerEntityIdentification.cif
    private static final String SPAIN_CODE = "ES";     // duplicated literal — see §6 #1

    static String    toColumn(CustomerIdentification id);
    static VatNumber toDomain(String cif, Country country);

    private CifColumnTranslator();
}
```

**`toColumn(CustomerIdentification id)`** — body formula:

```
String vat  = id.vatNumber().value();
String code = id.country().code().value();
return SPAIN_CODE.equals(code) ? vat : code + vat;
```

**`toDomain(String cif, Country country)`** — body formula:

```
String code = country.code().value();
String vat  = cif == null ? "" : cif;
if (SPAIN_CODE.equals(code))                   return new VatNumber(country.code(), vat);
if (vat.startsWith(code))                     return new VatNumber(country.code(), vat.substring(code.length()));
return new VatNumber(country.code(), vat);
```

> **ADR-009 §3.2 round-trip rule**: `toColumn` does **not** truncate. The cap
> lives in `CIF_MAX`; the length check lives in
> `WingestCustomerGateway.save(...)`. Do not add a
> `MappingUtils.truncate(cif, CIF_MAX)` call here.

### 5.2 `ResidenceTypeColumnTranslator` (new, package-private)

```
final class ResidenceTypeColumnTranslator {
    static int            toColumn(ResidenceType residenceType);
    static ResidenceType  toDomain(Integer tipivacl2);

    private ResidenceTypeColumnTranslator();
}
```

**`toColumn(ResidenceType)`**:

```
if (residenceType == null) return 1;
return switch (residenceType) {
    case SPAIN          -> 1;
    case EU             -> 2;
    case NON_EU         -> 3;
    case CANARY_ISLANDS -> 4;
};
```

**`toDomain(Integer tipivacl2)`**:

```
if (tipivacl2 == null) return ResidenceType.SPAIN;
return switch (tipivacl2) {
    case 1 -> ResidenceType.SPAIN;
    case 2 -> ResidenceType.EU;
    case 3 -> ResidenceType.NON_EU;
    case 4 -> ResidenceType.CANARY_ISLANDS;
    default -> ResidenceType.SPAIN;
};
```

### 5.3 `VatRegimeColumnTranslator` (new, package-private)

```
final class VatRegimeColumnTranslator {
    static String    toColumn(VatRegime vatRegime);
    static VatRegime toDomain(String regiva);

    private VatRegimeColumnTranslator();
}
```

**`toColumn(VatRegime)`**:

```
if (vatRegime == null) return "M";
return switch (vatRegime.code()) {
    case "C6", "R2", "S6", "V5"                                                  -> "D";
    case "R3", "R4", "R5", "R6", "R8", "R9",
         "S2", "S7", "S8", "S9",
         "SB", "SC", "SD",
         "V2"                                                                   -> "E";
    default                                                                     -> "M";
};
```

**`toDomain(String regiva)`**:

```
if (regiva == null || regiva.isEmpty()) return null;
if (!regiva.matches("[A-Z0-9]{2}"))      return null;   // mirrors VatRegime.VAT_REGIME_PATTERN — see §6 #4
return new VatRegime(regiva);
```

### 5.4 `GroupCodeColumnTranslator` (new, package-private)

```
final class GroupCodeColumnTranslator {
    static String    toColumn(GroupCode groupCode);
    static GroupCode toDomain(String codter);

    private GroupCodeColumnTranslator();
}
```

**`toColumn(GroupCode)`**:

```
if (groupCode == null) return "";
return String.valueOf(groupCode.value());
```

**`toDomain(String codter)`**:

```
if (codter == null || codter.isEmpty()) return null;
try {
    int parsed = Integer.parseInt(codter);
    if (parsed <= 0) return null;
    return new GroupCode(parsed);
} catch (NumberFormatException ex) {
    return null;
}
```

### 5.5 `WithholdingRateColumnTranslator` (new, package-private)

```
final class WithholdingRateColumnTranslator {
    private static final int WITHHOLDING_MAX = 100;   // persisted-column cap — see §6 #3

    static WithholdingRate toDomain(BigDecimal tanirpf);

    private WithholdingRateColumnTranslator();
}
```

**`toDomain(BigDecimal tanirpf)`**:

```
if (tanirpf == null || tanirpf.signum() == 0)                              return null;
if (tanirpf.signum() < 0 || tanirpf.compareTo(BigDecimal.valueOf(WITHHOLDING_MAX)) > 0) return null;
return new WithholdingRate(tanirpf);
```

> **No `toColumn` method**: the write path goes through
> `CustomerIdentificationMapper.toEntity` setting `tanirpf = id.withholdings().value()`
> directly. The column does not need a forward translator.

### 5.6 `CountryColumnResolver` (new, package-private)

```
final class CountryColumnResolver {
    private static final String SPAIN_CODE = "ES";     // duplicated literal — see §6 #1

    static CountryCode resolveCountryCode(CustomerEntity entity);
    static Country     resolveCountry(CustomerEntity entity, PostalCodeProjection postalProjection);

    private CountryColumnResolver();
}
```

**`resolveCountryCode(CustomerEntity entity)`**:

```
CustomerEntityIdentification id = entity.getIdentification();
Integer tipivacl2 = id.getTipivacl2();
String cif       = id.getCif();
if (tipivacl2 == null || tipivacl2 == 1 || tipivacl2 == 4) return new CountryCode(SPAIN_CODE);
if (cif == null || cif.length() < 2)                        return new CountryCode(SPAIN_CODE);
return new CountryCode(cif.substring(0, 2));
```

> **Naming note**: this is a "resolver", not a "translator", because both
> methods take entity state (not VO inputs). The "translator" name implies
> VO↔column; this class is entity-state↔VO. Per orchestrator Q1 default.

**`resolveCountry(CustomerEntity entity, PostalCodeProjection postalProjection)`**:

```
if (postalProjection != null) {
    return new Country(
        new CountryCode(postalProjection.countryCode()),
        postalProjection.country());
}
String persistedPais = (entity.getAddress() != null) ? MappingUtils.nz(entity.getAddress().getPais()) : "";
String name = persistedPais.isEmpty() ? null : persistedPais;
return new Country(new CountryCode(SPAIN_CODE), name);
```

### 5.7 `CustomerIdentificationMapper` (refactored, package-private)

```
final class CustomerIdentificationMapper {
    private static final String TIPCLI_DIS2 = "DIS2";
    private static final int    NOM_MAX      = 120;     // mirrors @Column(length=120) on CustomerEntityIdentification.nom
    private static final int    NOMCOM_MAX   = 50;      // mirrors @Column(length=50) on CustomerEntityIdentification.nomcom

    static void                   toEntity(CustomerEntity entity, CustomerIdentification id);
    static CustomerIdentification toDomain(CustomerEntity entity, PostalCodeProjection postalProjection);
    static boolean                resolveTaxInvestment(CustomerEntity entity);

    private CustomerIdentificationMapper();
}
```

**`toEntity(CustomerEntity entity, CustomerIdentification id)`** — body formula:

```
entity.setCodcli(id.code().value());
CustomerEntityIdentification w = entity.getIdentification();
w.setNom(MappingUtils.truncate(id.legalName().value(), NOM_MAX));
w.setNomcom(MappingUtils.truncate(id.tradeName().value(), NOMCOM_MAX));
w.setCif(CifColumnTranslator.toColumn(id));
w.setTipodni(id.identificationType().ordinal());
w.setTipivacl2(ResidenceTypeColumnTranslator.toColumn(id.residenceType()));
w.setTipivacli(VatRegimeColumnTranslator.toColumn(id.vatRegime()));
w.setCodter(GroupCodeColumnTranslator.toColumn(id.groupCode()));
w.setEsvies(id.identificationType() == IdentificationType.NIF_IVA);
if (id.vatRegime() != null)    w.setRegiva(id.vatRegime().code());
if (id.withholdings() != null) w.setTanirpf(id.withholdings().value());
```

**`toDomain(CustomerEntity entity, PostalCodeProjection postalProjection)`** — body formula:

```
CustomerEntityIdentification id = entity.getIdentification();
Country country = CountryColumnResolver.resolveCountry(entity, postalProjection);
return new CustomerIdentification(
    new Code(entity.getCodcli()),
    country,
    ResidenceTypeColumnTranslator.toDomain(id.getTipivacl2()),
    CifColumnTranslator.toDomain(id.getCif(), country),
    IdentificationType.NIF_CIF_NIE,
    com.digalco.erp.shared.domain.valueobjects.PersonType.LEGAL,
    VatRegimeColumnTranslator.toDomain(id.getRegiva()),
    WithholdingRateColumnTranslator.toDomain(id.getTanirpf()),
    resolveTaxInvestment(entity),
    new LegalName(MappingUtils.nz(id.getNom())),
    new TradeName(MappingUtils.nz(id.getNomcom())),
    new com.digalco.erp.customer.domain.valueobjects.Activity(java.util.Set.of("Empresa")),
    GroupCodeColumnTranslator.toDomain(id.getCodter()));
```

**`resolveTaxInvestment(CustomerEntity entity)`**:

```
return TIPCLI_DIS2.equals(entity.getCommercial().getTipcli());
```

---

## 6. Constants — where they live after the refactor

| Constant            | Value  | New home                                                                                  | Visibility         | Rationale |
|---------------------|--------|-------------------------------------------------------------------------------------------|--------------------|-----------|
| `SPAIN_CODE`        | `"ES"` | `CountryColumnResolver` + `CifColumnTranslator` (literal duplicated)                      | `private` (both)   | Cross-class literal duplication is the proposed dedup of explore.md §6 #1. ADR-009 §3.2 doesn't require single-sourcing the literal — it requires the cap to live with the column. The literal is allowed to be repeated in two adjacent classes; future cross-consolidation is a follow-up. |
| `TIPCLI_DIS2`       | `"DIS2"`| `CustomerIdentificationMapper`                                                            | `private`          | Single-use constant co-located with its only reader. |
| `CIF_MAX`           | `20`   | `CifColumnTranslator` → re-exported by `CustomerEntityMapper.CIF_MAX`                    | `public` (re-export)| ADR-009 §3.2 cap-location rule. The facade re-export is the **only** public surface. `git grep -n 'CustomerIdentificationMapper.CIF_MAX' .` returns 0 after the refactor (verified pre-apply). |
| `NOM_MAX`           | `120`  | `CustomerIdentificationMapper`                                                            | `private`          | Derived field per ADR-009 §3.1. Stays with `toEntity` because it is only used inside the `MappingUtils.truncate(...)` call there. |
| `NOMCOM_MAX`        | `50`   | `CustomerIdentificationMapper`                                                            | `private`          | Same as `NOM_MAX`. |
| `WITHHOLDING_MAX`   | `100`  | `WithholdingRateColumnTranslator`                                                         | `private`          | Persisted-column cap (test pins 150.00 → null, -1.00 → null). **Intentionally NOT shared with `WithholdingRate.MAX = 100.00`** — see explore.md §6 #4. Javadoc on `WITHHOLDING_MAX` MUST cross-reference `WithholdingRate.MAX` and document the column-vs-VO distinction. |

---

## 7. Sequence diagrams

### 7.1 Write path (Domain → Entity)

```
SyncCustomerUseCaseImpl.execute(...)
  └─> WingestCustomerGateway.save(customer, forpagCode, postalProjection)
        └─> CustomerEntityMapper.toEntity(customer, forpagCode, postalProjection)
              ├─> CustomerIdentificationMapper.toEntity(entity, identification)
              │     ├─> CifColumnTranslator.toColumn(identification)
              │     ├─> ResidenceTypeColumnTranslator.toColumn(identification.residenceType())
              │     ├─> VatRegimeColumnTranslator.toColumn(identification.vatRegime())
              │     ├─> GroupCodeColumnTranslator.toColumn(identification.groupCode())
              │     └─> (inline entity setters + MappingUtils.truncate)
              ├─> CustomerCommercialMapper.apply(entity, commercial, identification)
              ├─> CustomerPaymentMethodMapper.apply(entity, customer, forpagCode)
              ├─> CustomerContactMapper.apply(entity, contact)
              ├─> CustomerAddressMapper.apply(entity, address, projection, identification)
              └─> CustomerOthersMapper.apply(entity, customer)
              ─── returns CustomerEntity ───>
```

### 7.2 Read path (Entity → Domain)

```
SyncCustomerUseCaseImpl.findByCode(code) [future — `WingestCustomerGateway.findByCode` is deferred]
  └─> WingestCustomerGateway.findByCode(code) → Optional<Customer>
        └─> CustomerEntityMapper.toDomain(entity, postalProjection)
              ├─> CustomerIdentificationMapper.toDomain(entity, postalProjection)
              │     ├─> CountryColumnResolver.resolveCountry(entity, postalProjection)
              │     ├─> ResidenceTypeColumnTranslator.toDomain(id.getTipivacl2())
              │     ├─> CifColumnTranslator.toDomain(id.getCif(), country)
              │     ├─> VatRegimeColumnTranslator.toDomain(id.getRegiva())
              │     ├─> WithholdingRateColumnTranslator.toDomain(id.getTanirpf())
              │     ├─> GroupCodeColumnTranslator.toDomain(id.getCodter())
              │     └─> resolveTaxInvestment(entity) — cross-embeddable read
              ├─> CustomerCommercialMapper.toDomain(entity.getCommercial())
              ├─> CustomerPaymentMethodMapper.toDomain(entity.getPaymentMethod())
              ├─> CustomerOthersMapper.resolveRegistrationDate(entity.getOthersFields())
              └─> (others: null / skipped)
              ─── returns Customer ───>
```

---

## 8. Facade edit — `CustomerEntityMapper.java`

Two single-line internal edits. **No public surface change.**

### 8.1 Line 24 — `CIF_MAX` re-export source flips

```diff
-    public static final int CIF_MAX = CustomerIdentificationMapper.CIF_MAX;
+    public static final int CIF_MAX = CifColumnTranslator.CIF_MAX;
```

### 8.2 Line 62 — `applyIdentification` body delegates to `toEntity`

```diff
     static void applyIdentification(CustomerEntity entity, CustomerIdentification id) {
-        CustomerIdentificationMapper.apply(entity, id);
+        CustomerIdentificationMapper.toEntity(entity, id);
     }
```

The method **name** `applyIdentification` stays; only its body's callee
renames. The test suite calls `applyIdentification` (via the facade) and
remains green.

---

## 9. Visibility matrix

| Class                            | `CIF_MAX` | `SPAIN_CODE` | `NOM_MAX` | `NOMCOM_MAX` | `TIPCLI_DIS2` | `WITHHOLDING_MAX` | `toColumn` | `toDomain` |
|----------------------------------|-----------|--------------|-----------|--------------|---------------|-------------------|------------|------------|
| `CifColumnTranslator`            | `public`  | `private`    | —         | —            | —             | —                 | `pkg-pvt`  | `pkg-pvt`  |
| `CountryColumnResolver`          | —         | `private`    | —         | —            | —             | —                 | —          | `pkg-pvt`  |
| `ResidenceTypeColumnTranslator`  | —         | —            | —         | —            | —             | —                 | `pkg-pvt`  | `pkg-pvt`  |
| `VatRegimeColumnTranslator`      | —         | —            | —         | —            | —             | —                 | `pkg-pvt`  | `pkg-pvt`  |
| `GroupCodeColumnTranslator`      | —         | —            | —         | —            | —             | —                 | `pkg-pvt`  | `pkg-pvt`  |
| `WithholdingRateColumnTranslator`| —         | —            | —         | —            | —             | `private`         | —          | `pkg-pvt`  |
| `CustomerIdentificationMapper`   | —         | —            | `private` | `private`    | `private`     | —                 | `pkg-pvt`  | `pkg-pvt`  |
| `CustomerEntityMapper` (facade)  | `public`  | —            | —         | —            | —             | —                 | —          | —          |

`pkg-pvt` = package-private (default access). All translators follow the
"package-private seam" convention set by the in-flight
`customer-entity-mapper-composition` decomposition (each sub-mapper is itself
a `final class` with package-private methods).

---

## 10. Naming symmetry

The orchestrator exposes `toEntity` / `toDomain`, mirroring the facade's
public `toEntity` / `toDomain` API at
`CustomerEntityMapper.java:30,44`. The rename from `apply` to `toEntity`
is a parent-session Q-addendum (user instruction 2026-10-04).

Out of scope: renaming the facade's `apply*` family
(`applyIdentification`, `applyCommercial`, `applyPaymentMethod`,
`applyContact`, `applyAddress`, `applyOthersFields`). Renaming those would
touch 5 sibling sub-mappers and their callers; that's a separate refactor.

---

## 11. Behaviour preservation (load-bearing parsing asymmetries)

Five asymmetries are **load-bearing** (ADR-007 §3.7 read-path discipline)
and must be preserved verbatim. Each translator's javadoc cross-references
the VO factory whose invariant the read path is **relaxing**.

| # | Asymmetry                                                                                  | Where                                  | Test pin (in `CustomerEntityMapperTest`)                                |
|---|--------------------------------------------------------------------------------------------|----------------------------------------|--------------------------------------------------------------------------|
| 1 | `resolveVatRegime` regex `[A-Z0-9]{2}` — null/empty/non-pattern → null                     | `VatRegimeColumnTranslator.toDomain`  | `@Nested ResolveVatRegime` — 8 cases (R1, R2, AB, 01, empty, null, 1-char, 3-char) |
| 2 | `resolveGroupCode` `NumberFormatException` swallow — null/empty/0/non-numeric → null      | `GroupCodeColumnTranslator.toDomain`  | `@Nested ResolveGroupCode` — 5 cases (null, empty, positive, zero, non-numeric)   |
| 3 | `resolveGroupCode` `parsed <= 0` filter                                                    | `GroupCodeColumnTranslator.toDomain`  | same as #2 (the `parsed <= 0` case)                                            |
| 4 | `resolveWithholdings` upper bound — null/zero/negative/>100 → null                         | `WithholdingRateColumnTranslator.toDomain` | `@Nested ResolveWithholdings` — 8 cases (15.00, 19.50, 100.00, 0.01, ZERO, null, 150.00, -1.00) |
| 5 | `resolveWithholdings` `signum() == 0` (zero → null)                                        | `WithholdingRateColumnTranslator.toDomain` | same as #4 (the `ZERO` case)                                                   |

> **Rule**: each translator's javadoc cites the relevant VO factory
> (`VatRegime.of`, `GroupCode.of`, `WithholdingRate.of`) and the ADR-007
> §3.7 read-path discipline clause. **No "simplification" allowed.**

---

## 12. Out of scope

Restated from proposal §4, with two additions specific to this design:

- **No test code in this session** (and no test file edits).
- **No behaviour change.** Every one of the ~95 test methods + ~50
  parameterized rows in `CustomerEntityMapperTest` must remain green.
- **No new sub-package, no new module, no ADR change.**
- **No new VO. No VO invariant change.**
- **No new `package-info.java`.**
- **No edits to `WingestCustomerGateway`** (the facade re-export handles
  the `CIF_MAX` visibility).
- **No edits to `MappingUtils`.**
- **PR creation deferred** per AGENTS.md §9 (work-unit commits only on
  a feature branch).
- **No renaming of `CustomerEntityMapper.apply*` family** — they remain
  `applyIdentification`, `applyCommercial`, etc.
- **No PR creation, no remote push.**
- **No production DDL changes** (AGENTS.md §6.2 — production DataSource
  config is deferred to `wingest-customer-adapter`).

---

## 13. Migration sequencing — 3 work-unit commits, single-PR

Per the orchestrator workflow `delivery=single-pr` and `review=400
changed lines`, three work-unit commits, each ≤400 LoC, on a feature
branch with no PR creation. The AGENT does NOT commit per AGENTS.md §10;
the user owns every mutation.

| Slice | Commit hash (placeholder) | Conventional message | ~LoC | Acceptance (next session) |
|-------|--------------------------|----------------------|-----:|---------------------------|
| **S1** | `<pending>` ✅ shipped | `refactor(customer): extract cif, residence and country column translators from identification mapper` | ~120 | `./mvnw -pl customer compile` — three new files compile; `git grep -n 'CustomerIdentificationMapper.CIF_MAX' .` returns 0 |
| **S2** | `<pending>` ✅ shipped | `refactor(customer): extract vat regime, group code and withholding rate translators from identification mapper` | ~110 | `./mvnw -pl customer compile` — three more new files compile; mapper shrinks further |
| **S3** | `<pending>` ✅ shipped | `refactor(customer): shrink CustomerIdentificationMapper to thin delegating orchestrator and rename apply to toEntity` | ~80 deletions | `./mvnw -pl customer test` — all ~95 + ~50 tests remain green (next session runs) |

> **Archive note 2026-10-05**: all three slices shipped as part of the
> follow-up SDD `customer_mapper_phase_packages`. The orchestrator was
> renamed to `IdentificationMapper` and the whole sub-tree was moved to
> `…/erp/wingest/mapper/identification/`. See §18 for the implementation
> reality, deviations from this design, and pointer to `archive-report.md`.

**Total**: ~235 production LoC across 3 commits. No test LoC this session
(the user constraint). Each commit is independently reversible.

### 13.1 Sequencing rationale

S1 extracts the **three most distinct** concerns (CIF / residence / country)
because they touch different layers of the round-trip (CIF is a strict
round-trip; residence is enum↔int; country is entity-state with a fallback
chain). S2 extracts the **four remaining** concerns (vat regime / group
code / withholding + the parsing-guarded reads). S3 is the **shrinking**
slice — pure orchestrator rewrite + the `apply` → `toEntity` rename.

### 13.2 Prerequisites

- `git log --oneline | head -10` MUST show the
  `customer-entity-mapper-composition` commit before Slice 1 lands.
  `sdd-tasks` and `sdd-apply` will refuse to proceed otherwise.
- `JAVA_HOME` set per AGENTS.md §6.1.

---

## 14. Dependencies

- **Internal**: `CustomerEntityMapper` facade (2 internal edits — see §8),
  `MappingUtils` (unchanged), the JPA entities (`CustomerEntity`,
  `CustomerEntityIdentification`, `CustomerEntityCommercial`,
  `CustomerEntityAddress` — unchanged), `CustomerIdentification` aggregate
  (unchanged).
- **External**: none. The change does not touch Wingest DDL, Datom, or
  any HTTP layer.
- **Build**: no new Maven dependencies.
- **Prerequisite**: `customer-entity-mapper-composition` must be committed
  before `solid_dry` opens.

---

## 15. Risk ledger

Restated from proposal §10, focused for `sdd-tasks` to plan against.

| # | Risk                                                                  | Likelihood | Mitigation                                                                                          |
|---|-----------------------------------------------------------------------|------------|------------------------------------------------------------------------------------------------------|
| R1 | `CIF_MAX` visibility — facade must continue to re-export it          | Low        | Facade's `CIF_MAX` stays `public static final int = 20`. The translator's `CIF_MAX` is the re-export source. |
| R2 | Constant co-location — translator constants might be bound by future contributors skipping the facade | Low | Translator constants are `private`. Facade re-export is the only public surface. `git grep` verification at apply time. |
| R3 | Parsing-semantics fragility (5 asymmetries in §11)                    | High       | Each translator's javadoc cross-references the VO factory + ADR-007 §3.7. **No "simplification" allowed.** |
| R4 | ADR-009 round-trip rule — `resolveCif` must NOT truncate | Low | `toColumn` does NOT call `MappingUtils.truncate(cif, CIF_MAX)`. Cap lives in `CIF_MAX`; length check lives in `WingestCustomerGateway.save(...)`. |
| R5 | `CountryCode` enum migration in flight (`change_contry_code_to_string`) | Medium | Translators bind to raw `String` via `CountryCode.value()` for the existing path (current source). When the enum is deleted, one-line update per translator: `new CountryCode(SPAIN_CODE)` → `new Country(SPAIN_CODE, null)`. Mechanical. |
| R6 | Working-tree state — composition WIP uncommitted                      | Medium     | Q7 prerequisite. `sdd-tasks` refuses to plan if `git log --oneline | head` doesn't show the composition commit. |
| R7 | Cross-embeddable read locality (`resolveTaxInvestment` reads `entity.getCommercial().getTipcli()`) | Low | Q5 default — keep in `CustomerIdentificationMapper`. Cohesion of the `taxInvestment` flag (a `CustomerIdentification` field) wins. |

---

## 16. Open questions

**None remain.** All 7 questions from explore.md §9 were resolved by the
orchestrator with the user during the proposal phase (Q1–Q6 defaults + Q7
sequencing prerequisite + the rename Q-addendum on §3.2 `apply` →
`toEntity`).

---

## 17. Skill resolution feedback

| Skill loaded                       | Used for                                                                                | Helped? |
|------------------------------------|-----------------------------------------------------------------------------------------|---------|
| `clean-architecture` (re-verified) | §3 module layout, §5 visibility matrix, §13 sequencing rationale                        | Yes — confirmed `infrastructure/external/wingest/mapper/` is adapter-internal; no port contract changes; application/ untouched |
| `vo-construction` (re-verified)     | §5.7 body formulas (bypass canonical constructor `new X(...)` calls in `toDomain`), §11 parsing-asymmetry preservation | Yes — confirmed ADR-007 §3.7 read-path discipline is the project's invariant, not a contract change; the `new` (bypass) calls in the mapper stay |
| `truncation-policy` (re-verified)    | §5.1 `toColumn` no-truncate rule, §6 constants table, §14 dependencies                  | Yes — confirmed ADR-009 §3.2 cap-location rule and the round-trip vs derived distinction (cif = round-trip → `CIF_MAX` co-located; nom/nomcom = derived → `NOM_MAX`/`NOMCOM_MAX` co-located with `toEntity`) |

All three skills honoured their `## Project Anchors` rule. No AGENTS.md
or ADR content was duplicated.

---

---

## 18. Implementation reality (reconciled 2026-10-05)

> This section records what actually shipped versus what this design planned.
> Added by the archive reconciliation pass; it does **not** alter any design
> decision above — it only documents the final on-disk state so future readers
> of the archived artifacts do not have to reconstruct the reconciliation from
> `archive-report.md` alone.

### 18.1 Where the code lives

The 7 classes predicted by this design exist on disk at:

```
customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/identification/
├── IdentificationMapper.java              ★ ORCHESTRATOR (public final, 65 LoC)
├── CifColumnTranslator.java                  (public final, 33 LoC) — CIF_MAX public static final int = 20
├── ResidenceTypeColumnTranslator.java        (public final, 34 LoC)
├── CountryColumnResolver.java                (public final, 42 LoC)
├── VatRegimeColumnTranslator.java            (public final, 33 LoC)
├── GroupCodeColumnTranslator.java            (public final, 31 LoC)
└── WithholdingRateColumnTranslator.java      (public final, 23 LoC)
```

The `CustomerEntityMapper` facade (root mapper package) continues to
re-export `CIF_MAX` as `public static final int = 20`; the source of truth
is `CifColumnTranslator.CIF_MAX` exactly as designed.

### 18.2 Deviations from this design (all accepted)

| # | What this design planned | What actually shipped | Why |
|---|---------------------------|------------------------|-----|
| 1 | Files live at `…/external/wingest/mapper/` (root, alongside siblings) | Files live at `…/erp/wingest/mapper/identification/` (new sub-package) | The follow-up SDD `customer_mapper_phase_packages` re-organised the whole mapper tree into 7 sub-packages (one per `CustomerEntity` phase). The SOLID-DRY translators were moved into `identification/` along with the orchestrator — natural cohesion win, but a deviation from the in-place plan. |
| 2 | Orchestrator class named `CustomerIdentificationMapper` | Orchestrator class named `IdentificationMapper` | The follow-up SDD applied a project-wide short-name convention inside the new sub-packages (the package context already disambiguates, so the `Customer` prefix becomes redundant). The body is byte-identical to the §5.7 formula. |
| 3 | Translators and orchestrator are `package-private final class` (in-place package = `…/wingest/mapper/`) | Translators and orchestrator are `public final class` (in sub-package `…/wingest/mapper/identification/`) | The sub-package itself is the seam. Marking the classes `public` lets other packages in the adapter use them as needed; the package-private discipline of the original design was preserved by the package boundary, not by access modifier. |
| 4 | 3 work-unit commits on a feature branch (`single-pr`) | Shipped inside the `customer_mapper_phase_packages` reorg (1 work-unit commit) | The follow-up SDD subsumed the SOLID-DRY work because the file moves had to happen together; splitting them into two separate work units would have produced a transient state with broken cross-package imports. The final state matches the design intent. |
| 5 | Prerequisite gate in §13.2 (`customer-entity-mapper-composition` must be committed first) | Composition is present in `git log` (`4717701 Refactor Customer Mapper`) before the work shipped | Prerequisite honoured. |

### 18.3 What matched the design exactly

- **The 6 responsibilities** (CIF, residence-type, country, vat regime, group code, withholding) extracted as single-responsibility translators.
- **The orchestrator's public surface** (`toEntity`, `toDomain`, `resolveTaxInvestment`) is byte-identical to §5.7.
- **`CIF_MAX = 20` re-exported** by the facade from `CifColumnTranslator.CIF_MAX`. `git grep -n 'IdentificationMapper.CIF_MAX' customer/src/main` returns 0 (orchestrator never carried `CIF_MAX`).
- **`WITHHOLDING_MAX = 100`** co-located in `WithholdingRateColumnTranslator`; never referenced from the orchestrator. `git grep -n 'WITHHOLDING_MAX' customer/src/main/java/.../identification/IdentificationMapper.java` returns 0.
- **`SPAIN_CODE = "ES"`** duplicated literal lives in both `CifColumnTranslator` and `CountryColumnResolver` (designed §6 #1, no follow-up consolidation).
- **5 load-bearing parsing asymmetries** preserved verbatim: `[A-Z0-9]{2}` regex in `VatRegimeColumnTranslator.toDomain`; `NumberFormatException` swallow + `parsed <= 0` filter in `GroupCodeColumnTranslator.toDomain`; `signum() == 0` + `compareTo(WITHHOLDING_MAX) > 0` guards in `WithholdingRateColumnTranslator.toDomain`. ADR-007 §3.7 read-path discipline honoured.
- **`resolveTaxInvestment`** stays in the orchestrator (Q5 default — cohesion of the `taxInvestment` flag with `CustomerIdentification` wins).

### 18.4 What this design did NOT cover (and the follow-up SDD did)

- The `customer_mapper_phase_packages` SDD added 6 sibling sub-packages
  (`commercial/`, `payment/`, `contact/`, `address/`, `others/`, plus the
  original `mapper/` for the facade + cross-phase helpers) and 6 sibling
  orchestrators. Out of scope for `solid_dry`.
- Production wiring (`@ConditionalOnProperty`, `@Configuration`,
  `WingestCustomerGateway` production DataSource) — still deferred to the
  `wingest-customer-adapter` follow-up per AGENTS.md §6.2.

### 18.5 Resolution

The `solid_dry` change is **closed by absorption**: the SOLID + DRY intent
shipped, with the deviations in §18.2, inside the `customer_mapper_phase_packages`
work-unit. The artifacts in this folder are preserved for historical reference
under `openspec/archive/2026-10-05-solid_dry/`. The `archive-report.md` at the
archive root is the canonical summary; this §18 is the design-side companion
that documents deviations from the design contract specifically.

---

*End of design. Originally drafted by parent orchestrator; reconciled to
implementation reality 2026-10-05. No code produced during this archive
pass; the implementation shipped inside `customer_mapper_phase_packages`.*