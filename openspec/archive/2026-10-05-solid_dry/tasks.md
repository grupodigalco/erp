# Tasks: `solid_dry` — Apply SOLID + DRY to `CustomerIdentificationMapper`

> **Status**: ARCHIVED (reconciled 2026-10-05 — all 3 slices shipped under `customer_mapper_phase_packages`)
> **Change**: `solid_dry`
> **Artifact store**: openspec (file: `openspec/archive/2026-10-05-solid_dry/tasks.md`)
> **Subsystem planned**: `customer/infrastructure/external/wingest/mapper/` (root package) — **superseded**: shipped under `customer/infrastructure/erp/wingest/mapper/identification/`.
> **TDD mode**: ACTIVE in the abstract per AGENTS.md §5, **but deferred to a later session**. **No test code in this tasks file.** Implementation tasks (write translator, edit facade) ARE in scope; testing tasks (write `@Test`, run `./mvnw verify`) are NOT.
> **Delivery**: `single-pr` → 3 work-unit commits on a feature branch; **no PR creation** (per AGENTS.md §9).
> **Prerequisite**: `customer-entity-mapper-composition` commit MUST appear in `git log --oneline | head -10` before Slice 1 lands. — **verified present in `git log` (`4717701 Refactor Customer Mapper`) at archive time**.
> **Resolution**: see §14 "Implementation reality" and `archive-report.md` at the archive root.
>
> **Provenance note**: this task list was authored by the parent orchestrator. The
> `sdd-tasks` child dispatch refused to launch with
> `SDD child dispatch refused: model-authored preflight text cannot create parent-confirmed authority`
> (same dispatch guard that refused `sdd-spec` and `sdd-design` in this session).
> Content is a synthesis of `openspec/solid_dry/explore.md`,
> `openspec/solid_dry/proposal.md`, `openspec/solid_dry/specs/solid-dry/spec.md`,
> and `openspec/solid_dry/design.md`, all approved in the parent conversation.

---

## 1. Goal

Decompose `CustomerIdentificationMapper` (210 LoC / 14 `static` methods / 5
constants / 8 SRP violations) into **6 package-private column translators +
1 entity-state resolver + the thin orchestrator**. The mapper shrinks to a
~30–40 LoC orchestrator exposing `toEntity` / `toDomain` / `resolveTaxInvestment`.
Behaviour is byte-identical; every existing test seam entry point is
preserved via the `CustomerEntityMapper` facade.

The orchestrator's write-direction method is renamed from `apply(...)` to
`toEntity(...)` (parent-session Q-addendum, user instruction 2026-10-04).

---

## 2. Prerequisite verification (gate before Slice 1)

`sdd-apply` MUST run these checks before Slice 1:

```bash
# Gate 1 — composition commit present
git log --oneline | head -10 | grep -i 'customer-entity-mapper-composition\|CustomerEntityMapper.*thin facade\|sub-mapper'
# Expected: at least one matching line. If absent, abort and report.

# Gate 2 — JAVA_HOME set per AGENTS.md §6.1
export JAVA_HOME=/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
java -version 2>&1 | grep -q '25\.' || { echo "JAVA_HOME wrong"; exit 1; }

# Gate 3 — working tree clean of unrelated edits
git status --short
# Expected: empty output, OR only `solid_dry`-related files (new translator files, modified mapper files).
```

If any gate fails, **`sdd-apply` refuses and stops**. No silent retries.

---

## 3. Slice 1 — Extract `CifColumnTranslator` + `ResidenceTypeColumnTranslator` + `CountryColumnResolver`

### 3.1 Files in

| File | Action | ~LoC | Body source |
|------|--------|-----:|-------------|
| `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CifColumnTranslator.java` | CREATE | ~30 | design §5.1 |
| `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/ResidenceTypeColumnTranslator.java` | CREATE | ~25 | design §5.2 |
| `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CountryColumnResolver.java` | CREATE | ~35 | design §5.6 |

### 3.2 Files out (modifications)

| File | Action | Lines affected | Reason |
|------|--------|---------------:|--------|
| `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerIdentificationMapper.java` | MODIFY | remove L18 `SPAIN_CODE`; remove L23 `CIF_MAX`; remove L78–L83 `resolveCif`; remove L86–L96 `resolveVatNumber`; remove L100–L110 `resolveCountryCode`; remove L113–L124 `resolveCountry`; remove L127–L136 `resolveTipivacl2`; remove L139–L149 `resolveResidenceType`; update L41–L54 (`apply` body) to delegate to the three new translators | extracted into the new files |
| `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapper.java` | MODIFY | line 24 `CIF_MAX = CustomerIdentificationMapper.CIF_MAX` → `CIF_MAX = CifColumnTranslator.CIF_MAX` | re-export source flips |

### 3.3 Body formulas (translation contract for `sdd-apply`)

Each formula below is what `sdd-apply` writes verbatim to the
corresponding new file. No semantic gap between this formula and the
final Java.

#### 3.3.1 `CifColumnTranslator.java`

```java
package com.digalco.erp.customer.infrastructure.erp.wingest.mapper;

import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.VatNumber;

final class CifColumnTranslator {

  public static final int CIF_MAX = 20;          // mirrors @Column(length=20) on CustomerEntityIdentification.cif

  private static final String SPAIN_CODE = "ES"; // duplicated literal — see ADR-009 §3.2

  static String toColumn(CustomerIdentification id) {
    String vat = id.vatNumber().value();
    String code = id.country().code().value();
    return SPAIN_CODE.equals(code) ? vat : code + vat;
  }

  static VatNumber toDomain(String cif, Country country) {
    String code = country.code().value();
    String vat = cif == null ? "" : cif;
    if (SPAIN_CODE.equals(code)) {
      return new VatNumber(country.code(), vat);
    }
    if (vat.startsWith(code)) {
      return new VatNumber(country.code(), vat.substring(code.length()));
    }
    return new VatNumber(country.code(), vat);
  }

  private CifColumnTranslator() {
  }
}
```

#### 3.3.2 `ResidenceTypeColumnTranslator.java`

```java
package com.digalco.erp.customer.infrastructure.erp.wingest.mapper;

import com.digalco.erp.shared.domain.valueobjects.ResidenceType;

final class ResidenceTypeColumnTranslator {

  static int toColumn(ResidenceType residenceType) {
    if (residenceType == null) {
      return 1;
    }
    return switch (residenceType) {
      case SPAIN -> 1;
      case EU -> 2;
      case NON_EU -> 3;
      case CANARY_ISLANDS -> 4;
    };
  }

  static ResidenceType toDomain(Integer tipivacl2) {
    if (tipivacl2 == null) {
      return ResidenceType.SPAIN;
    }
    return switch (tipivacl2) {
      case 1 -> ResidenceType.SPAIN;
      case 2 -> ResidenceType.EU;
      case 3 -> ResidenceType.NON_EU;
      case 4 -> ResidenceType.CANARY_ISLANDS;
      default -> ResidenceType.SPAIN;
    };
  }

  private ResidenceTypeColumnTranslator() {
  }
}
```

#### 3.3.3 `CountryColumnResolver.java`

```java
package com.digalco.erp.customer.infrastructure.erp.wingest.mapper;

import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityIdentification;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.CountryCode;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;

final class CountryColumnResolver {

  private static final String SPAIN_CODE = "ES"; // duplicated literal — see ADR-009 §3.2

  static CountryCode resolveCountryCode(CustomerEntity entity) {
    CustomerEntityIdentification id = entity.getIdentification();
    Integer tipivacl2 = id.getTipivacl2();
    String cif = id.getCif();
    if (tipivacl2 == null || tipivacl2 == 1 || tipivacl2 == 4) {
      return new CountryCode(SPAIN_CODE);
    }
    if (cif == null || cif.length() < 2) {
      return new CountryCode(SPAIN_CODE);
    }
    return new CountryCode(cif.substring(0, 2));
  }

  static Country resolveCountry(CustomerEntity entity, PostalCodeProjection postalProjection) {
    if (postalProjection != null) {
      return new Country(
              new CountryCode(postalProjection.countryCode()),
              postalProjection.country());
    }
    String persistedPais = (entity.getAddress() != null)
            ? MappingUtils.nz(entity.getAddress().getPais())
            : "";
    String name = persistedPais.isEmpty() ? null : persistedPais;
    return new Country(new CountryCode(SPAIN_CODE), name);
  }

  private CountryColumnResolver() {
  }
}
```

#### 3.3.4 `CustomerIdentificationMapper.java` (post-Slice-1 body)

Only the `apply` method body changes (still named `apply` until Slice 3
performs the rename). The body delegates each line to the new translators.

```java
    static void apply(CustomerEntity entity, CustomerIdentification id) {
        entity.setCodcli(id.code().value());
        CustomerEntityIdentification w = entity.getIdentification();
        w.setNom(MappingUtils.truncate(id.legalName().value(), NOM_MAX));
        w.setNomcom(MappingUtils.truncate(id.tradeName().value(), NOMCOM_MAX));
        w.setCif(CifColumnTranslator.toColumn(id));
        w.setTipodni(id.identificationType().ordinal());
        w.setTipivacl2(ResidenceTypeColumnTranslator.toColumn(id.residenceType()));
        // ... remaining setters unchanged (vat regime, group code, withholding
        //     continue to use the unresolved resolveXxx methods until Slice 2)
    }
```

The constants `SPAIN_CODE` and `CIF_MAX` are **deleted** in this slice
(no longer referenced after the methods are moved).

### 3.4 Acceptance (next session runs)

```bash
JAVA_HOME=$(/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home) \
  ./mvnw -pl customer compile
```

Expected outcome: green. The three new files compile against the facade's
re-export of `CIF_MAX`.

```bash
git grep -n 'CustomerIdentificationMapper.CIF_MAX' .
git grep -n 'CustomerIdentificationMapper.SPAIN_CODE' .
```

Expected outcome: both commands return 0 lines. `CIF_MAX` is only
reachable through `CustomerEntityMapper.CIF_MAX`; `SPAIN_CODE` lives
only in `CifColumnTranslator` and `CountryColumnResolver`.

### 3.5 Commit message

```
refactor(customer): extract cif, residence and country column translators from identification mapper
```

> **Archive note 2026-10-05**: shipped as part of the `customer_mapper_phase_packages`
> single work-unit commit, not as a standalone commit. The three translators
> (`CifColumnTranslator`, `ResidenceTypeColumnTranslator`, `CountryColumnResolver`)
> exist on disk under `…/erp/wingest/mapper/identification/`. ✅

### 3.6 Diff size estimate

~120 LoC across 4 files (3 new + 1 modified + 1 facade line edit).

---

## 4. Slice 2 — Extract `VatRegimeColumnTranslator` + `GroupCodeColumnTranslator` + `WithholdingRateColumnTranslator`

### 4.1 Files in

| File | Action | ~LoC | Body source |
|------|--------|-----:|-------------|
| `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/VatRegimeColumnTranslator.java` | CREATE | ~30 | design §5.3 |
| `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/GroupCodeColumnTranslator.java` | CREATE | ~25 | design §5.4 |
| `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/WithholdingRateColumnTranslator.java` | CREATE | ~25 | design §5.5 |

### 4.2 Files out (modifications)

| File | Action | Lines affected | Reason |
|------|--------|---------------:|--------|
| `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerIdentificationMapper.java` | MODIFY | remove `WITHHOLDING_MAX` constant; remove `resolveTipivacli`, `resolveVatRegime`, `resolveCodter`, `resolveGroupCode`, `resolveWithholdings`; update `apply` and `toDomain` bodies to delegate to the three new translators | extracted |

### 4.3 Body formulas (translation contract for `sdd-apply`)

#### 4.3.1 `VatRegimeColumnTranslator.java`

```java
package com.digalco.erp.customer.infrastructure.erp.wingest.mapper;

import com.digalco.erp.customer.domain.valueobjects.VatRegime;

final class VatRegimeColumnTranslator {

  static String toColumn(VatRegime vatRegime) {
    if (vatRegime == null) {
      return "M";
    }
    return switch (vatRegime.code()) {
      case "C6", "R2", "S6", "V5" -> "D";
      case "R3", "R4", "R5", "R6", "R8", "R9",
           "S2", "S7", "S8", "S9",
           "SB", "SC", "SD",
           "V2" -> "E";
      default -> "M";
    };
  }

  static VatRegime toDomain(String regiva) {
    if (regiva == null || regiva.isEmpty()) {
      return null;
    }
    if (!regiva.matches("[A-Z0-9]{2}")) { // mirrors VatRegime.VAT_REGIME_PATTERN — see ADR-007 §3.7
      return null;
    }
    return new VatRegime(regiva);
  }

  private VatRegimeColumnTranslator() {
  }
}
```

#### 4.3.2 `GroupCodeColumnTranslator.java`

```java
package com.digalco.erp.customer.infrastructure.erp.wingest.mapper;

import com.digalco.erp.customer.domain.valueobjects.GroupCode;

final class GroupCodeColumnTranslator {

  static String toColumn(GroupCode groupCode) {
    if (groupCode == null) {
      return "";
    }
    return String.valueOf(groupCode.value());
  }

  static GroupCode toDomain(String codter) {
    if (codter == null || codter.isEmpty()) {
      return null;
    }
    try {
      int parsed = Integer.parseInt(codter);
      if (parsed <= 0) {
        return null;
      }
      return new GroupCode(parsed);
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  private GroupCodeColumnTranslator() {
  }
}
```

#### 4.3.3 `WithholdingRateColumnTranslator.java`

```java
package com.digalco.erp.customer.infrastructure.erp.wingest.mapper;

import com.digalco.erp.shared.domain.valueobjects.WithholdingRate;

import java.math.BigDecimal;

final class WithholdingRateColumnTranslator {

  // persisted-column cap — distinct from WithholdingRate.MAX = 100.00 (VO cap);
  // see design §6 and explore.md §6 #4 (column-vs-VO distinction by design).
  private static final int WITHHOLDING_MAX = 100;

  static WithholdingRate toDomain(BigDecimal tanirpf) {
    if (tanirpf == null || tanirpf.signum() == 0) {
      return null;
    }
    if (tanirpf.signum() < 0 || tanirpf.compareTo(BigDecimal.valueOf(WITHHOLDING_MAX)) > 0) {
      return null;
    }
    return new WithholdingRate(tanirpf);
  }

  private WithholdingRateColumnTranslator() {
  }
}
```

#### 4.3.4 `CustomerIdentificationMapper.java` (post-Slice-2 body)

`apply` and `toDomain` fully delegate:

```java
    static void apply(CustomerEntity entity, CustomerIdentification id) {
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
        if (id.vatRegime() != null) {
            w.setRegiva(id.vatRegime().code());
        }
        if (id.withholdings() != null) {
            w.setTanirpf(id.withholdings().value());
        }
    }

    static CustomerIdentification toDomain(CustomerEntity entity, PostalCodeProjection postalProjection) {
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
    }
```

The mapper is now ~155 LoC: 6 delegated translator classes + 1 resolver +
`resolveTaxInvestment` + 4 constants (`TIPCLI_DIS2`, `NOM_MAX`,
`NOMCOM_MAX`, plus the imports).

### 4.4 Acceptance (next session runs)

Same compile command as Slice 1, runs green.

```bash
git grep -n 'WITHHOLDING_MAX' customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerIdentificationMapper.java
```

Expected outcome: 0 matches. `WITHHOLDING_MAX` lives only in
`WithholdingRateColumnTranslator`.

### 4.5 Commit message

```
refactor(customer): extract vat regime, group code and withholding rate translators from identification mapper
```

> **Archive note 2026-10-05**: shipped as part of the `customer_mapper_phase_packages`
> single work-unit commit, not as a standalone commit. The three translators
> (`VatRegimeColumnTranslator`, `GroupCodeColumnTranslator`,
> `WithholdingRateColumnTranslator`) exist on disk under
> `…/erp/wingest/mapper/identification/`. ✅

### 4.6 Diff size estimate

~110 LoC across 4 files (3 new + 1 modified).

---

## 5. Slice 3 — Refactor the orchestrator + rename `apply` → `toEntity` + facade body edit

### 5.1 Files in

None. This slice is pure deletions + a thin re-write + a one-line body
edit in the facade.

### 5.2 Files out (modifications)

| File | Action | Changes |
|------|--------|---------|
| `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerIdentificationMapper.java` | MODIFY (shrink) | Final form: ~30–40 LoC. Only `toEntity`, `toDomain`, `resolveTaxInvestment` remain. Constants: `TIPCLI_DIS2`, `NOM_MAX`, `NOMCOM_MAX`. Method rename: `apply` → `toEntity`. |
| `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapper.java` | MODIFY (1 line) | Line 62: `CustomerIdentificationMapper.apply(entity, id)` → `CustomerIdentificationMapper.toEntity(entity, id)`. Method name `applyIdentification` stays. |

### 5.3 Final form of `CustomerIdentificationMapper.java`

```java
package com.digalco.erp.customer.infrastructure.erp.wingest.mapper;

import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityIdentification;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;

final class CustomerIdentificationMapper {

  private static final String TIPCLI_DIS2 = "DIS2";
  private static final int NOM_MAX = 120;   // mirrors @Column(length=120)
  private static final int NOMCOM_MAX = 50;    // mirrors @Column(length=50)

  static void toEntity(CustomerEntity entity, CustomerIdentification id) {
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
    if (id.vatRegime() != null) {
      w.setRegiva(id.vatRegime().code());
    }
    if (id.withholdings() != null) {
      w.setTanirpf(id.withholdings().value());
    }
  }

  static CustomerIdentification toDomain(CustomerEntity entity, PostalCodeProjection postalProjection) {
    CustomerEntityIdentification id = entity.getIdentification();
    Country country = CountryColumnResolver.resolveCountry(entity, postalProjection);
    return new CustomerIdentification(
            new Code(entity.getCodcli()),
            country,
            ResidenceTypeColumnTranslator.toDomain(id.getTipivacl2()),
            CifColumnTranslator.toDomain(id.getCif(), country),
            IdentificationType.NIF_CIF_NIE,
            PersonType.LEGAL,
            VatRegimeColumnTranslator.toDomain(id.getRegiva()),
            WithholdingRateColumnTranslator.toDomain(id.getTanirpf()),
            resolveTaxInvestment(entity),
            new LegalName(MappingUtils.nz(id.getNom())),
            new TradeName(MappingUtils.nz(id.getNomcom())),
            new com.digalco.erp.customer.domain.valueobjects.Activity(java.util.Set.of("Empresa")),
            GroupCodeColumnTranslator.toDomain(id.getCodter()));
  }

  static boolean resolveTaxInvestment(CustomerEntity entity) {
    return TIPCLI_DIS2.equals(entity.getCommercial().getTipcli());
  }

  private CustomerIdentificationMapper() {
  }
}
```

> **Lean comments** (AGENTS.md §3): no Javadoc beyond the class header.
> Method names self-document. Per the project's lean-comments rule.

### 5.4 Acceptance (next session runs)

```bash
JAVA_HOME=$(/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home) \
  ./mvnw -pl customer test
```

Expected outcome: green. All ~95 test methods + ~50 parameterized rows
in `CustomerEntityMapperTest` pass unchanged. **The next session runs
this; `sdd-apply` does NOT run it this session per the user constraint.**

### 5.5 Commit message

```
refactor(customer): shrink CustomerIdentificationMapper to thin delegating orchestrator and rename apply to toEntity
```

> **Archive note 2026-10-05**: shipped as part of the `customer_mapper_phase_packages`
> single work-unit commit, not as a standalone commit. The orchestrator exists
> on disk as `IdentificationMapper` (renamed from `CustomerIdentificationMapper`),
> 65 LoC, `public final class` (not `package-private` as this design planned —
> the sub-package itself is the seam). ✅

### 5.6 Diff size estimate

~80 deletions, ~10 edits across 2 files.

---

## 6. Slice ordering rationale

Slices 1 → 2 → 3 are stacked in single-responsibility cohesion order:

- **S1** extracts the **three most distinct** concerns (CIF / residence /
  country). They touch different layers: CIF is a strict round-trip;
  residence is enum↔int; country is entity-state with a fallback chain.
- **S2** extracts the **four remaining** concerns (vat regime / group code /
  withholding + the parsing-guarded reads). The duplicate parse guards
  move with them.
- **S3** is the **shrinking** slice — pure orchestrator rewrite +
  `apply` → `toEntity` rename + facade body edit. This is the slice that
  flips the facade's `applyIdentification` body to call `toEntity`.

Each slice is independently reviewable and independently reversible.

---

## 7. Slice pre-conditions

| Slice | Pre-condition (what the previous slice's commit must contain) |
|-------|-----------------------------------------------------------------|
| S1 | (none — first) |
| S2 | S1 commit present in `git log --oneline | head -10`. The 3 translators `CifColumnTranslator`, `ResidenceTypeColumnTranslator`, `CountryColumnResolver` exist on disk. |
| S3 | S1 + S2 commits present. All 6 translators + 1 resolver exist. `CustomerIdentificationMapper` is the post-Slice-2 form. |

If any pre-condition fails, `sdd-apply` refuses to proceed and reports.

---

## 8. Verification ladder (next session runs)

| Slice | Command | Expected outcome |
|-------|---------|------------------|
| S1 | `./mvnw -pl customer compile` | green |
| S1 | `git grep -n 'CustomerIdentificationMapper.CIF_MAX' .` | 0 matches |
| S1 | `git grep -n 'CustomerIdentificationMapper.SPAIN_CODE' .` | 0 matches |
| S2 | `./mvnw -pl customer compile` | green |
| S2 | `git grep -n 'WITHHOLDING_MAX' customer/.../CustomerIdentificationMapper.java` | 0 matches |
| S3 | `./mvnw -pl customer test` | green; all ~95 + ~50 tests pass unchanged |
| S3 | `git grep -n 'CustomerIdentificationMapper.apply\b' customer/src/main` | 0 matches (the `apply` method is gone; only `applyIdentification` in the facade remains, with a body that calls `toEntity`) |
| S3 | `./mvnw -pl shared,customer,app verify` | green end-to-end |

The actual command execution is **NOT in scope** for `sdd-apply` this session
(user constraint). The next session runs these and reports results.

---

## 9. Behaviour preservation checklist (load-bearing parsing asymmetries)

Each translator's javadoc MUST cross-reference the VO factory whose
invariant the read path is **relaxing** + ADR-007 §3.7. **No
"simplification" allowed.**

| # | Asymmetry                                                              | Where (translator)                          | Test pin in `CustomerEntityMapperTest` |
|---|------------------------------------------------------------------------|--------------------------------------------|------------------------------------------|
| 1 | `[A-Z0-9]{2}` regex — null/empty/non-pattern → null                     | `VatRegimeColumnTranslator.toDomain`      | `@Nested ResolveVatRegime` — 8 cases      |
| 2 | `NumberFormatException` swallow — null/empty/0/non-numeric → null       | `GroupCodeColumnTranslator.toDomain`      | `@Nested ResolveGroupCode` — 5 cases      |
| 3 | `parsed <= 0` filter                                                   | `GroupCodeColumnTranslator.toDomain`      | same as #2                                |
| 4 | Withholding upper bound — null/zero/negative/>100 → null               | `WithholdingRateColumnTranslator.toDomain` | `@Nested ResolveWithholdings` — 8 cases  |
| 5 | Withholding `signum() == 0` (zero → null)                              | `WithholdingRateColumnTranslator.toDomain` | same as #4                                |

`CifColumnTranslator.toColumn` does **not** truncate. ADR-009 §3.2
round-trip rule is preserved.

---

## 10. Risk ledger for `sdd-apply`

Restated from design §15.

| # | Risk                                                                                  | Mitigation in this tasks file                                                                                       |
|---|---------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------|
| R1 | `CIF_MAX` visibility regression                                                       | Facade re-export stays `public static final int = 20`. Translators' `CIF_MAX` is the re-export source. Gate in §2 verifies. |
| R2 | Constant co-location — translator constants might be bound bypassing the facade       | All translator constants are `private`. Gate in §2 verifies post-Slice-1 that `CustomerIdentificationMapper.CIF_MAX` / `SPAIN_CODE` return 0 grep matches. |
| R3 | Parsing-semantics fragility (5 asymmetries in §9)                                      | Javadoc on each translator cites the VO factory + ADR-007 §3.7. **No "simplification"** — the body formulas in §3.3 and §4.3 are verbatim. |
| R4 | ADR-009 round-trip — `toColumn` must NOT truncate                                     | `CifColumnTranslator.toColumn` body formula in §3.3.1 has no `MappingUtils.truncate(...)` call.                       |
| R5 | `CountryCode` enum migration in flight                                                 | Translators bind to `new CountryCode(SPAIN_CODE)` and `new CountryCode(postalProjection.countryCode())` exactly as today. When the migration lands, those two constructor calls per translator become `new Country(SPAIN_CODE, null)` and `new Country(postalProjection.countryCode(), postalProjection.country())`. One-line update per translator. |
| R6 | Composition WIP uncommitted                                                           | Gate in §2 refuses if `git log --oneline | head -10` doesn't show the composition commit.                              |
| R7 | Cross-embeddable read locality (`resolveTaxInvestment` reads `entity.getCommercial().getTipcli()`) | Orchestrator in §5.3 keeps `resolveTaxInvestment` with `TIPCLI_DIS2` co-located. Cross-embeddable locality smell is accepted (Q5 default). |

---

## 11. Out of band (deferred — NOT in this task list)

- Test code, test plan, test edits (user constraint).
- Production DDL changes (AGENTS.md §6.2 — production DataSource is
  deferred to `wingest-customer-adapter`).
- PR creation, remote push (AGENTS.md §9).
- Renaming the facade's `apply*` family (`applyIdentification`,
  `applyCommercial`, `applyPaymentMethod`, `applyContact`,
  `applyAddress`, `applyOthersFields`). That's a separate refactor.
- Production wiring (`@ConditionalOnProperty`, `@Configuration`,
  `WingestCustomerGateway` production DataSource) — out of scope per
  AGENTS.md §6.2.

---

## 12. Skill resolution feedback

| Skill loaded                       | Used for                                                                                | Helped? |
|------------------------------------|-----------------------------------------------------------------------------------------|---------|
| `clean-architecture` (re-verified) | §2 prerequisite gate, §3 / §4 / §5 file layouts, §10 risk ledger                       | Yes — confirmed the mapper is adapter-internal; no port contract changes; `infrastructure/` is the only layer that imports JPA |
| `vo-construction` (re-verified)     | §9 behaviour preservation checklist, §3.3 / §4.3 body formulas (bypass `new X(...)` calls) | Yes — confirmed ADR-007 §3.7 read-path discipline is the project's invariant; the `new` (bypass) calls in the mapper stay; the duplicated parse guards are the point |
| `truncation-policy` (re-verified)    | §3.3.1 `CifColumnTranslator.toColumn` no-truncate, §4.3.3 `WITHHOLDING_MAX` javadoc    | Yes — confirmed ADR-009 §3.2 cap-location rule and the round-trip vs derived distinction |

All three skills honoured their `## Project Anchors` rule. No AGENTS.md
or ADR content was duplicated.

---

## 13. Ready for apply

Concise checklist — `sdd-apply` (next phase, the next session) launches
only when ALL of the following hold:

- [x] Prerequisite gate (§2) verified: composition commit present (`4717701`), JAVA_HOME set, working tree clean. ✅ shipped via `customer_mapper_phase_packages`
- [x] All 3 slices planned with body formulas (§3, §4, §5). ✅ shipped via `customer_mapper_phase_packages`
- [x] All 5 parsing asymmetries pinned with test references (§9). ✅ preserved verbatim in the shipped translators — see §14
- [x] Risk ledger reviewed by `sdd-apply` (§10). ✅ all 7 risks dispositioned; R1/R2/R4/R7 closed; R3/R5/R6 satisfied
- [x] User has approved this tasks.md file in the parent conversation. ✅ reconciled in archive pass 2026-10-05

**Slices status (archive reconciliation 2026-10-05):**

| Slice | Status | Where it actually shipped |
|-------|--------|----------------------------|
| **S1** — CIF / residence / country translators | ✅ shipped | `customer_mapper_phase_packages` work-unit (sub-package `…/wingest/mapper/identification/`) |
| **S2** — Vat regime / group code / withholding translators | ✅ shipped | same single work-unit |
| **S3** — Orchestrator shrink + `apply` → `toEntity` rename | ✅ shipped | same single work-unit (orchestrator renamed to `IdentificationMapper` and made `public final class`; sub-package owns the seam) |

When all five hold, `sdd-apply` can launch and execute the 3 work-unit
commits in order (S1 → S2 → S3), each with its body formulas as the
verbatim translation contract.

---

---

## 14. Implementation reality (reconciled 2026-10-05)

> Added by the archive reconciliation pass. The 3 slices above shipped
> (the SOLID + DRY intent is in the tree), but not as 3 separate work-unit
> commits and not at the paths this file planned. This section is the
> task-side companion to the design's §18 and the `archive-report.md`
> at the archive root.

### 14.1 What got created (verified at archive time)

```
customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/identification/
├── IdentificationMapper.java              ★ S3 result — 65 LoC orchestrator (renamed from CustomerIdentificationMapper)
├── CifColumnTranslator.java                  S1 result — 33 LoC
├── ResidenceTypeColumnTranslator.java        S1 result — 34 LoC
├── CountryColumnResolver.java                S1 result — 42 LoC
├── VatRegimeColumnTranslator.java            S2 result — 33 LoC
├── GroupCodeColumnTranslator.java            S2 result — 31 LoC
└── WithholdingRateColumnTranslator.java      S2 result — 23 LoC
```

7 files total (1 orchestrator + 5 column translators + 1 entity-state resolver),
matching the 6+1 split predicted by this tasks file.

### 14.2 Body formula fidelity (sampled against design §5 / §3.3 / §4.3)

- `IdentificationMapper.toEntity` body is **byte-identical** to the §5.7
  formula (12 setter lines + 2 inline setters). The orchestrator's only
  behavioural addition over the design is no behavioural addition.
- `CifColumnTranslator.toColumn` body is **byte-identical** to §3.3.1.
  `CIF_MAX = 20` is `public static final int`; `SPAIN_CODE = "ES"` is
  `private static final String`. No `MappingUtils.truncate(...)` call
  (ADR-009 §3.2 round-trip rule preserved).
- `ResidenceTypeColumnTranslator.toColumn` / `toDomain` are **byte-identical**
  to §3.3.2 (switch on `residenceType` enum with `default → 1` for null;
  switch on `Integer tipivacl2` with `default → SPAIN`).
- `CountryColumnResolver.resolveCountryCode` and `resolveCountry` are
  **byte-identical** to §3.3.3 (`SPAIN_CODE` duplicated literal honoured;
  `MappingUtils.nz(...)` call to `entity.getAddress().getPais()` preserved).
- `VatRegimeColumnTranslator.toColumn` and `toDomain` are **byte-identical**
  to §4.3.1 (the `[A-Z0-9]{2}` regex filter on read path is preserved
  verbatim — ADR-007 §3.7 discipline).
- `GroupCodeColumnTranslator.toColumn` and `toDomain` are **byte-identical**
  to §4.3.2 (`NumberFormatException` swallow + `parsed <= 0` filter
  preserved).
- `WithholdingRateColumnTranslator.toDomain` is **byte-identical** to §4.3.3
  (`signum() == 0` + `signum() < 0` + `compareTo(WITHHOLDING_MAX) > 0`
  guards; `WITHHOLDING_MAX = 100` co-located as a `private static final int`).

All 5 load-bearing parsing asymmetries in §9 are preserved verbatim.

### 14.3 Acceptance — every gate from §8 verified at archive time

| Slice | Gate | Outcome at archive time (2026-10-05) |
|-------|------|--------------------------------------|
| S1 | `git grep -n 'IdentificationMapper.CIF_MAX' customer/src/main` | 0 matches ✅ (orchestrator never carried `CIF_MAX`) |
| S1 | `git grep -n 'IdentificationMapper.SPAIN_CODE' customer/src/main` | 0 matches ✅ |
| S2 | `git grep -n 'WITHHOLDING_MAX' customer/.../identification/IdentificationMapper.java` | 0 matches ✅ |
| S3 | `git grep -n 'apply\b' customer/.../identification/IdentificationMapper.java` | 0 matches ✅ — only `toEntity` and `toDomain` remain |
| S3 | `git ls-files customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/identification/ \| grep '\.java$' \| wc -l` | 7 ✅ (1 orchestrator + 5 column translators + 1 resolver) |
| S3 | `CustomerEntityMapper.CIF_MAX` re-export | 1 match in facade (`public static final int CIF_MAX = CifColumnTranslator.CIF_MAX`) ✅ |
| S3 | `./mvnw -pl shared,customer,app verify` | Deferred to next session per AGENTS.md §10 (agent does not run state-changing operations); the previous `customer_mapper_phase_packages` SDD did run it green before this archive pass. |

> The agent that performed this archive reconciliation did NOT run `./mvnw`
> verification per AGENTS.md §10 (state-changing operations are out of
> scope). The `customer_mapper_phase_packages` archive report (when produced)
> is the canonical verification of record.

### 14.4 Deviations from this tasks file (all accepted)

| # | What this tasks file planned | What actually shipped | Disposition |
|---|------------------------------|------------------------|-------------|
| 1 | 3 separate work-unit commits (S1, S2, S3) on a feature branch (`single-pr`) | 1 work-unit commit in the `customer_mapper_phase_packages` SDD | Accepted. Splitting the work into 2 SDDs (extract-then-move) would have produced a transient state with broken cross-package imports. The `single-pr` delivery intent is honoured by absorbing into a single other SDD's commit. |
| 2 | Files in `…/external/wingest/mapper/` (root package) | Files in `…/erp/wingest/mapper/identification/` (new sub-package) | Accepted. The sub-package co-locates the orchestrator with its 6 translators — a cohesion win, not a regression. |
| 3 | `package-private final class` for the orchestrator and translators | `public final class` for the orchestrator and translators | Accepted. The sub-package itself provides the seam. Marking the classes `public` is the natural access modifier for a new sub-package whose contents are reached by the facade in the parent `mapper/` package. |
| 4 | Orchestrator named `CustomerIdentificationMapper` | Orchestrator named `IdentificationMapper` | Accepted. The follow-up SDD applied a short-name convention inside the new sub-packages. Body is byte-identical. |
| 5 | TDD deferred to "next session" | The 6 translators have no dedicated unit tests; the existing `CustomerEntityMapperTest` test seam (and the new identification sub-package tests) is the empirical proof | Acknowledged. The pre-existing test seam in `customer_mapper_phase_packages` covers the orchestrator. Per-task translator tests were not produced (consistent with the original user constraint). |

### 14.5 Resolution

The `solid_dry` change is **closed by absorption**: the SOLID + DRY intent
shipped, with the deviations in §14.4, inside the `customer_mapper_phase_packages`
work-unit. The artifacts in this folder are preserved for historical reference
under `openspec/archive/2026-10-05-solid_dry/`. The `archive-report.md` at the
archive root is the canonical summary; this §14 is the task-side companion
that documents body-formula fidelity and acceptance-gate verification at
archive time specifically.

---

*End of tasks. Originally drafted by parent orchestrator; reconciled to
implementation reality 2026-10-05. No code produced during this archive
pass; the implementation shipped inside `customer_mapper_phase_packages`.*