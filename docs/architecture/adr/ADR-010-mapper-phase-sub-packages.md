# ADR-010 — Phase-based sub-packages in the Wingest customer adapter's mapper

> **Status**: accepted (changes in `customer_mapper_phase_packages` archived 2026-10-04)
> **Date**: 2026-10-04
> **Scope**: `customer.infrastructure.external.wingest.mapper` — internal adapter package convention.
> **Supersedes**: none.
> **Related**: ADR-002 §5 (Clean Architecture layering), ADR-004 §2.2 (adapter package convention), ADR-009 §3.2 (cap-location rule — preserved verbatim).

---

## 1. Context

The `customer.infrastructure.external.wingest.mapper` package accumulated 16 production Java classes:

- 1 facade (`CustomerEntityMapper`)
- 6 phase orchestrators (`IdentificationMapper`, `CommercialMapper`, `PaymentMethodMapper`, `ContactMapper`, `AddressMapper`, `OthersMapper`)
- 6 phase translators (all in the identification phase, after `solid_dry`: `CifColumnTranslator`, `ResidenceTypeColumnTranslator`, `CountryColumnResolver`, `VatRegimeColumnTranslator`, `GroupCodeColumnTranslator`, `WithholdingRateColumnTranslator`)
- 3 cross-phase helpers (`MappingUtils`, `AddressFormatter`, `CustomerObsintSerializer`)

The 16-class density made scanning hard, hid the phase decomposition that the facade already exposes (via `applyIdentification` / `applyCommercial` / `applyPaymentMethod` / `applyContact` / `applyAddress` / `applyOthersFields`), and mixed helpers with phase-specific code. The convention precedent already used sub-package-by-concern for `customer/.../wingest/entity/`, `customer/.../wingest/adapter/`, etc. — but the mapper was a flat single package.

## 2. Decision

We adopt **phase-based sub-packages under the `mapper/` umbrella**:

```
customer/infrastructure/external/wingest/
├── adapter/                # unchanged
├── converter/              # unchanged
├── entity/                 # unchanged
├── mapper/                 # ← facade + cross-phase helpers + phase sub-packages
│   ├── CustomerEntityMapper.java        # public facade (only public surface cross-package)
│   ├── MappingUtils.java                # public utility (truncate, nz)
│   ├── AddressFormatter.java            # public utility (formatStreet)
│   ├── CustomerObsintSerializer.java    # public utility (obsint JSON)
│   ├── identification/                  # phase 1 — orchestrator + 6 translators
│   ├── commercial/                      # phase 2 — orchestrator
│   ├── payment/                         # phase 3 — orchestrator
│   ├── contact/                         # phase 4 — orchestrator
│   ├── address/                         # phase 5 — orchestrator
│   └── others/                          # phase 6 — orchestrator
└── repository/             # unchanged
```

Each phase sub-package corresponds to one `CustomerEntity` embeddable. The facade stays at `mapper/`; helpers stay at `mapper/`; only the phase orchestrators (+ their translators) move into phase sub-packages.

### 2.1 Naming convention

Phase sub-packages are **lowercase, named after the embeddable**:

| Embeddable (`CustomerEntity*`) | Sub-package | Orchestrator class |
|-------------------------------|-------------|---------------------|
| `CustomerEntityIdentification` | `identification/` | `IdentificationMapper` |
| `CustomerEntityCommercial` | `commercial/` | `CommercialMapper` |
| `CustomerEntityPaymentMethod` | `payment/` | `PaymentMethodMapper` |
| `CustomerEntityContact` | `contact/` | `ContactMapper` |
| `CustomerEntityAddress` | `address/` | `AddressMapper` |
| `CustomerEntityOthersFields` | `others/` | `OthersMapper` |

**Orchestrator class names drop the `Customer` prefix** — `customer` is already in the package path; the prefix is redundant. The facade keeps its name (`CustomerEntityMapper`) because the `Entity` suffix distinguishes it from the JPA entity itself.

### 2.2 Visibility

| Class | Visibility | Rationale |
|-------|------------|-----------|
| `CustomerEntityMapper` (facade) | `public final` | Cross-package entry point. `CIF_MAX` re-exported for `WingestCustomerGateway`. |
| Helpers (`MappingUtils`, `AddressFormatter`, `CustomerObsintSerializer`) | `public final` | Used across phase sub-packages; cross-package access needed. |
| Phase orchestrators (`IdentificationMapper`, etc.) | `public final` | The facade (in `mapper/`) accesses them cross-package. |
| Translators (`CifColumnTranslator`, etc.) | `public final` | The facade accesses `CIF_MAX`, `resolveCountryCode`, `resolveTipivacli`, etc. cross-package. |

Java does not allow `package-private` access across sub-packages, so all classes accessed by the facade must be `public`. Within a single sub-package, methods are kept package-private where possible (e.g. `IdentificationMapper.toDomain` is `public` because the facade calls it, but `ResidenceTypeColumnTranslator.toColumn` is package-private because only `IdentificationMapper` calls it).

### 2.3 `package-info.java`

Each phase sub-package has a `package-info.java` documenting its embeddable's columns and the helpers it imports from `mapper/`. AGENTS.md §2.1 convention.

## 3. Consequences

### 3.1 Positive

- The mapper package reads top-down: facade → helpers → phase orchestrators → translators, exactly as the `WalkestCustomerGateway → CustomerEntityMapper → *Mapper → *ColumnTranslator` call chain.
- Future phase work has a clear home: when `CommercialMapper` grows translators (e.g. `TipporColumnTranslator`), they go in `commercial/`.
- The convention is consistent with `customer/.../wingest/entity/`, `customer/.../wingest/adapter/`, `customer/.../wingest/repository/` — every top-level concern is a `wingest/<concern>/` package.

### 3.2 Negative

- Every cross-package method must be `public`. This widens the API surface compared to the pre-reorg flat-package convention. Mitigation: methods called only within their own sub-package stay package-private; `git grep` keeps visibility focused on cross-package callers.
- The 6 phase sub-packages with a single class each look "thin" (some Java conventions discourage single-class packages). Mitigation: each is a forward-looking slot — when a phase grows translators, the slot is already there.

### 3.3 Neutral

- The `mapper/` umbrella package now has 4 production classes (facade + 3 helpers) instead of 16 — same convention, less density.
- No behaviour change. The facade's `public` surface (`toEntity`, `toDomain`, `apply*`, `resolve*`, `CIF_MAX`) is byte-identical pre- and post-reorg.

## 4. Migration

The reorg is a single work-unit commit per phase (`customer_mapper_phase_packages` change). Convention:

- Old: `mapper/CustomerIdentificationMapper.java` + `mapper/CifColumnTranslator.java` etc.
- New: `mapper/identification/IdentificationMapper.java` + `mapper/identification/CifColumnTranslator.java` etc.

Imports in the facade and orchestrators updated; bodies unchanged. No VO invariant changes, no DTO changes, no HTTP contract changes.

## 5. Verification

After the reorg lands:

```bash
JAVA_HOME=$(/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home) \
  ./mvnw -pl customer compile
```

Expected: BUILD SUCCESS.

```bash
git ls-files customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/ | grep '\.java$' | wc -l
```

Expected: 16 (no production class added or removed).

```bash
find customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper -type d
```

Expected: `mapper/`, `mapper/identification/`, `mapper/commercial/`, `mapper/payment/`, `mapper/contact/`, `mapper/address/`, `mapper/others/` — 7 directories (1 root + 6 phase sub-packages).

## 6. Alternatives considered

- **Layout A (rejected)**: place phase sub-packages at the same level as `mapper/` (i.e. `wingest/identification/`, `wingest/commercial/`, etc.). Rejected because it breaks the existing convention (`adapter/`, `converter/`, `entity/`, `mapper/`, `repository/`) where `mapper/` is one of the top-level concern packages.
- **Layout B (rejected)**: extract only translators into `mapper/translator/` and `mapper/resolver/`; keep orchestrators at `mapper/`. Rejected because it does not address the density per package problem the reorg aims to solve.

---

*End of ADR-010. Status flips to `accepted` after `customer_mapper_phase_packages` archives.*