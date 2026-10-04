# Design: `customer_mapper_phase_packages` — Sub-package the mapper by entity phase

> **Status**: DRAFT (sdd-design output, authored inline by the parent orchestrator)
> **Change**: `customer_mapper_phase_packages`
> **Artifact store**: openspec (file: `openspec/customer_mapper_phase_packages/design.md`)
> **Subsystem**: `customer/infrastructure/external/wingest/mapper/`

## 1. Goal

Distribute the 16 classes in `customer.infrastructure.external.wingest.mapper` across 7 packages: the facade + cross-phase helpers stay at `mapper/`; the 6 phase orchestrators each move to their own sub-package; the 6 phase translators (recently extracted by `solid_dry`) move into `identification/` alongside their orchestrator.

## 2. Target layout

```
customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/
├── mapper/                              # 4 classes — facade + cross-phase helpers
│   ├── CustomerEntityMapper.java        # public facade, only public surface
│   ├── MappingUtils.java                # public utility (truncate, nz)
│   ├── AddressFormatter.java            # public utility (formatStreet)
│   └── CustomerObsintSerializer.java    # public utility (obsint JSON serializer)
│
├── identification/                      # 7 classes — phase 1
│   ├── CustomerIdentificationMapper.java # package-private final orchestrator
│   ├── CifColumnTranslator.java
│   ├── ResidenceTypeColumnTranslator.java
│   ├── CountryColumnResolver.java
│   ├── VatRegimeColumnTranslator.java
│   ├── GroupCodeColumnTranslator.java
│   └── WithholdingRateColumnTranslator.java
│
├── commercial/                          # 1 class — phase 2
│   └── CustomerCommercialMapper.java
│
├── payment/                             # 1 class — phase 3
│   └── CustomerPaymentMethodMapper.java
│
├── contact/                             # 1 class — phase 4
│   └── CustomerContactMapper.java
│
├── address/                             # 1 class — phase 5
│   └── CustomerAddressMapper.java
│
└── others/                              # 1 class — phase 6
    └── CustomerOthersMapper.java
```

**File count per package**: 4 / 7 / 1 / 1 / 1 / 1 / 1 = 16 total.

## 3. Per-file package-declaration + import changes

Each moved file's `package` declaration changes from `com.digalco.erp.customer.infrastructure.external.wingest.mapper` to the new sub-package. Each orchestrator that uses helpers in `mapper/` adds cross-package imports.

### 3.1 `identification/CustomerIdentificationMapper.java`

```java
package com.digalco.erp.customer.infrastructure.external.wingest.identification;

import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntityIdentification;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.MappingUtils;   // NEW
import com.digalco.erp.shared.domain.valueobjects.Code;
// ... (rest unchanged)
```

The body is **byte-identical** to the current `mapper/CustomerIdentificationMapper.java` (post-`solid_dry`). The only addition is the `MappingUtils` import.

### 3.2 `commercial/CustomerCommercialMapper.java`

```java
package com.digalco.erp.customer.infrastructure.external.wingest.commercial;

import com.digalco.erp.customer.domain.valueobjects.Activity;
// ... (other unchanged imports)
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.MappingUtils;   // NEW
```

Body unchanged.

### 3.3 `payment/CustomerPaymentMethodMapper.java`

```java
package com.digalco.erp.customer.infrastructure.external.wingest.payment;
```

No imports added (the file has no intra-package dependencies).

### 3.4 `contact/CustomerContactMapper.java`

```java
package com.digalco.erp.customer.infrastructure.external.wingest.contact;

import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
// ... (other unchanged imports)
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.MappingUtils;   // NEW
```

Body unchanged.

### 3.5 `address/CustomerAddressMapper.java`

```java
package com.digalco.erp.customer.infrastructure.external.wingest.address;

import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
// ... (other unchanged imports)
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.MappingUtils;   // NEW
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.AddressFormatter;   // NEW
```

Body unchanged.

### 3.6 `others/CustomerOthersMapper.java`

```java
package com.digalco.erp.customer.infrastructure.external.wingest.others;

import com.digalco.erp.customer.domain.entities.Customer;
// ... (other unchanged imports)
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.MappingUtils;   // NEW
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.CustomerObsintSerializer;   // NEW
```

Body unchanged.

### 3.7 Translaters (6 files in `identification/`)

Each translator changes its `package` declaration to `...identification` and adds **no imports** (translators don't use helpers).

```java
package com.digalco.erp.customer.infrastructure.external.wingest.identification;
// (existing imports unchanged; body unchanged)
```

### 3.8 `mapper/CustomerEntityMapper.java` (facade)

The facade's `package` declaration stays the same. **Import block changes**:

```java
package com.digalco.erp.customer.infrastructure.external.wingest.mapper;

import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import com.digalco.erp.customer.domain.valueobjects.GroupCode;
import com.digalco.erp.customer.domain.valueobjects.VatRegime;
import com.digalco.erp.customer.infrastructure.external.wingest.address.CustomerAddressMapper;          // NEW
import com.digalco.erp.customer.infrastructure.external.wingest.commercial.CustomerCommercialMapper;     // NEW
import com.digalco.erp.customer.infrastructure.external.wingest.contact.CustomerContactMapper;          // NEW
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.external.wingest.identification.CifColumnTranslator;      // NEW
import com.digalco.erp.customer.infrastructure.external.wingest.identification.CountryColumnResolver;     // NEW
import com.digalco.erp.customer.infrastructure.external.wingest.identification.CustomerIdentificationMapper;   // NEW
import com.digalco.erp.customer.infrastructure.external.wingest.identification.GroupCodeColumnTranslator; // NEW
import com.digalco.erp.customer.infrastructure.external.wingest.identification.ResidenceTypeColumnTranslator;   // NEW
import com.digalco.erp.customer.infrastructure.external.wingest.identification.VatRegimeColumnTranslator;     // NEW
import com.digalco.erp.customer.infrastructure.external.wingest.identification.WithholdingRateColumnTranslator;   // NEW
import com.digalco.erp.customer.infrastructure.external.wingest.others.CustomerOthersMapper;              // NEW
import com.digalco.erp.customer.infrastructure.external.wingest.payment.CustomerPaymentMethodMapper;    // NEW
import com.digalco.erp.shared.domain.valueobjects.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.WithholdingRate;
import com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection;
```

Body unchanged. The 6 imports for the orchestrators + 6 imports for the translators are new (12 imports added).

## 4. package-info.java content (6 new files)

Each `package-info.java` is a one-paragraph convention document per AGENTS.md §2.1.

```java
// identification/package-info.java
@org.jspecify.annotations.NullMarked
package com.digalco.erp.customer.infrastructure.external.wingest.identification;

import com.digalco.erp.customer.infrastructure.external.wingest.mapper.MappingUtils;

/**
 * Phase 1 — identification embeddable (codcli, nom, nomcom, cif, tipodni,
 * tipivacl2, tipivacli, codter, esvies, regiva, tanirpf).
 *
 * <p>Thin orchestrator {@code CustomerIdentificationMapper} delegates to
 * six column translators + one entity-state resolver, all in this package.
 * Helper {@code MappingUtils} is imported from the parent {@code mapper/}
 * package for {@code truncate} and {@code nz}.
 */
```

(Analogous paragraphs for the other 5 sub-packages. Each one names its phase, lists the embeddable columns owned, and references `MappingUtils` (or other helpers) imported from `mapper/`.)

## 5. Sequence diagram (no behaviour change — unchanged from `solid_dry`)

The reorg doesn't affect the call sequence. The facade's `toEntity` / `toDomain` still chain through the phase orchestrators; the orchestrators still delegate to the translators. Only the package paths change.

## 6. Visibility matrix (unchanged from current)

| Class | New package | Visibility |
|-------|-------------|------------|
| `CustomerEntityMapper` | `mapper/` | `public final` |
| `MappingUtils`, `AddressFormatter`, `CustomerObsintSerializer` | `mapper/` | `public final` (utility class with `public static` methods) |
| `CustomerIdentificationMapper` + 6 translators | `identification/` | `package-private final` |
| `CustomerCommercialMapper` | `commercial/` | `package-private final` |
| `CustomerPaymentMethodMapper` | `payment/` | `package-private final` |
| `CustomerContactMapper` | `contact/` | `package-private final` |
| `CustomerAddressMapper` | `address/` | `package-private final` |
| `CustomerOthersMapper` | `others/` | `package-private final` |

`CustomerEntityMapper` is the only `public` class in the adapter after the reorg.

## 7. Behaviour preservation

No behaviour change. The 5 load-bearing parsing asymmetries (ADR-007 §3.7) are preserved verbatim in the moved translators. The CIF round-trip rule (ADR-009 §3.2) is preserved. The `resolveTaxInvestment` cross-embeddable read is preserved.

## 8. Migration sequencing

**One single work-unit commit** (well under the 400-line budget). Conventional Commits per AGENTS.md §9.

```
refactor(customer): sub-package the wingest mapper by entity phase
```

Prerequisite: `customer-entity-mapper-composition` commit must be on the branch before this commit lands (per explore.md §8 R5).

## 9. Dependencies

- **Internal**: 12 file moves + 1 facade import update + 6 package-info.java. No edits to JPA entities, VOs, `WingestCustomerGateway`, or any file outside `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/`.
- **External**: none.
- **Build**: no new Maven dependencies.

## 10. Risk ledger

Restated from explore.md §8.

| # | Risk | Mitigation |
|---|------|------------|
| R1 | Imports broken | Add explicit imports in each moved orchestrator. Compile-check verifies. |
| R2 | Missing `package-info.java` | Create 6 in the same commit. |
| R3 | Compile cycle | None expected (helpers don't reference orchestrators). |
| R4 | `WingestCustomerGateway.CIF_MAX` breaks | Facade's `CIF_MAX` stays `public static final int = 20`, re-exported from `CifColumnTranslator.CIF_MAX`. The source's package changes from `mapper/` to `identification/`, but the facade's re-export does not change syntactically. |
| R5 | Composition commit not yet landed | Prerequisite: composition commit first. |
| R6 | Test seam breaks | Tests call only through the facade. Facade is unchanged in package and surface. |
| R7 | Visibility regression | None. |

## 11. Skill resolution feedback

| Skill loaded | Used for | Helped? |
|--------------|----------|---------|
| `clean-architecture` | §2, §6 — confirms the reorg is adapter-internal | Yes |
| `vo-construction` | §7 — confirms VO construction paths are unaffected | Marginal |
| `erp-gateway-naming` | §6, §10 R4 — confirms naming convention applies to classes, not packages; the CIF_MAX re-export survives | Yes |

---

*End of design. No code produced. No file outside `openspec/customer_mapper_phase_packages/design.md` modified.*