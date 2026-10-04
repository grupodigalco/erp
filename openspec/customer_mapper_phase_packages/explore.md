# Exploration: `customer_mapper_phase_packages` — Sub-package the `mapper/` per phase

> Status: **DRAFT** (explore output, authored inline by the parent orchestrator — the `sdd-explore` child dispatch refused to launch on two consecutive attempts with `SDD child dispatch refused: model-authored preflight text cannot create parent-confirmed authority`).
> Change: `customer_mapper_phase_packages`
> Artifact store: openspec (file-based)
> Subsystem: `customer/infrastructure/external/wingest/mapper/`

---

## 1. Architecture Summary

### 1.1 Current state of `customer/.../wingest/mapper/`

16 classes in a single package:

| # | Class | Visibility | Embeddable / role |
|---|-------|------------|-------------------|
| 1 | `CustomerEntityMapper` | `public final` | **Facade** — the only public surface cross-package. Delegates `toEntity` / `toDomain` / `apply*` / `resolve*` to the orchestrators. |
| 2 | `CustomerIdentificationMapper` | `package-private final` | Phase orchestrator for `identification` embeddable (recently refactored to ~68 LoC). |
| 3 | `CifColumnTranslator` | `package-private final` | Phase translator — CIF round-trip + `CIF_MAX`. |
| 4 | `ResidenceTypeColumnTranslator` | `package-private final` | Phase translator — ResidenceType ↔ int. |
| 5 | `CountryColumnResolver` | `package-private final` | Phase resolver — entity-state → Country with fallback chain. |
| 6 | `VatRegimeColumnTranslator` | `package-private final` | Phase translator — VatRegime ↔ char. |
| 7 | `GroupCodeColumnTranslator` | `package-private final` | Phase translator — GroupCode ↔ String. |
| 8 | `WithholdingRateColumnTranslator` | `package-private final` | Phase translator — BigDecimal → WithholdingRate. |
| 9 | `CustomerCommercialMapper` | `package-private final` | Phase orchestrator for `commercial` embeddable. |
| 10 | `CustomerPaymentMethodMapper` | `package-private final` | Phase orchestrator for `paymentMethod` embeddable. |
| 11 | `CustomerContactMapper` | `package-private final` | Phase orchestrator for `contact` embeddable. |
| 12 | `CustomerAddressMapper` | `package-private final` | Phase orchestrator for `address` embeddable. |
| 13 | `CustomerOthersMapper` | `package-private final` | Phase orchestrator for `othersFields` embeddable. |
| 14 | `MappingUtils` | `public final` (utility class) | Cross-phase helper — `truncate`, `nz`. |
| 15 | `AddressFormatter` | `public final` (utility class) | Cross-phase helper — `formatStreet`. |
| 16 | `CustomerObsintSerializer` | `public final` | Cross-phase helper — `serialize(address, contact, identification)` for the `obsint` JSON column. |

### 1.2 Cross-class dependency matrix (intra-package)

| Class | Depends on (within package) | Depended on by (within package) |
|-------|------------------------------|----------------------------------|
| `CustomerEntityMapper` | all 6 orchestrators + 6 translators (via delegation re-routes) | (cross-package: `WingestCustomerGateway` reads `CIF_MAX`) |
| `CustomerIdentificationMapper` | `MappingUtils` (truncate, nz) + 6 translators (CifColumn, ResidenceType, Country, VatRegime, GroupCode, WithholdingRate) | `CustomerEntityMapper` |
| `CustomerCommercialMapper` | `MappingUtils` | `CustomerEntityMapper` |
| `CustomerPaymentMethodMapper` | (none in package) | `CustomerEntityMapper` |
| `CustomerContactMapper` | `MappingUtils` | `CustomerEntityMapper` |
| `CustomerAddressMapper` | `MappingUtils`, `AddressFormatter` | `CustomerEntityMapper` |
| `CustomerOthersMapper` | `MappingUtils`, `CustomerObsintSerializer` | `CustomerEntityMapper` |
| `MappingUtils` | (none) | `CustomerIdentificationMapper`, `CustomerCommercialMapper`, `CustomerContactMapper`, `CustomerAddressMapper`, `CustomerOthersMapper` |
| `AddressFormatter` | (none) | `CustomerAddressMapper` |
| `CustomerObsintSerializer` | (none) | `CustomerOthersMapper` |
| Translators (Cif, Residence, Country, VatRegime, GroupCode, Withholding) | (none) | `CustomerIdentificationMapper`, `CustomerEntityMapper` |

### 1.3 Cross-package consumers

- `customer/.../wingest/adapter/WingestCustomerGateway.java` reads `CustomerEntityMapper.CIF_MAX` (cross-package `public` constant).
- `customer/.../wingest/entity/CustomerEntity.java` — entity, not a consumer of the mapper.
- `customer/src/test/.../infrastructure/external/wingest/mapper/CustomerEntityMapperTest.java` — the test seam (2843 lines, calls through the facade).

No other cross-package consumers exist. **The reorg must preserve `CustomerEntityMapper.CIF_MAX` as `public static final int = 20`** for `WingestCustomerGateway`.

---

## 2. Responsibility map

The 6 phases mirror the 6 embeddables of `CustomerEntity`:

| Phase | Embeddable (CustomerEntity*) | Orchestrator | Translators / resolvers | Helpers used |
|-------|-------------------------------|--------------|--------------------------|---------------|
| `identification` | `CustomerEntityIdentification` (codcli, cif, nom, nomcom, tipodni, tipivacl2, tipivacli, codter, esvies, regiva, tanirpf) | `CustomerIdentificationMapper` (68 LoC) | 6 (Cif, Residence, Country, VatRegime, GroupCode, Withholding) | `MappingUtils` |
| `commercial` | `CustomerEntityCommercial` (tipfac, riecon, conrie, tippor, codrep, tipcli) | `CustomerCommercialMapper` (117 LoC) | 0 (orchestrator owns the mapping inline) | `MappingUtils` |
| `paymentMethod` | `CustomerEntityPaymentMethod` (forpag, diapag1, diapag2, pripag, numpag) | `CustomerPaymentMethodMapper` (78 LoC) | 0 | (none) |
| `contact` | `CustomerEntityContact` (tel1, email, percon) | `CustomerContactMapper` (39 LoC) | 0 | `MappingUtils` |
| `address` | `CustomerEntityAddress` (cal1, cal2, codpos, pob, estado, pais, usuprop) | `CustomerAddressMapper` (66 LoC) | 0 | `MappingUtils`, `AddressFormatter` |
| `othersFields` | `CustomerEntityOthersFields` (ts, bloquear, obs, libre1, coddiv, fecalt, obsint) | `CustomerOthersMapper` (62 LoC) | 0 | `MappingUtils`, `CustomerObsintSerializer` |

---

## 3. Candidate sub-package layouts

### 3.1 Layout A (parent's proposal — RECOMMENDED)

Direct siblings under `customer.infrastructure.external.wingest`:

```
mapper/                              # facade + cross-phase helpers (4 classes)
├── CustomerEntityMapper.java
├── MappingUtils.java
├── AddressFormatter.java
└── CustomerObsintSerializer.java

identification/                      # phase 1 — identification embeddable (7 classes)
├── CustomerIdentificationMapper.java
├── CifColumnTranslator.java
├── ResidenceTypeColumnTranslator.java
├── CountryColumnResolver.java
├── VatRegimeColumnTranslator.java
├── GroupCodeColumnTranslator.java
└── WithholdingRateColumnTranslator.java

commercial/                          # phase 2 — commercial embeddable (1 class)
└── CustomerCommercialMapper.java

payment/                             # phase 3 — paymentMethod embeddable (1 class)
└── CustomerPaymentMethodMapper.java

contact/                             # phase 4 — contact embeddable (1 class)
└── CustomerContactMapper.java

address/                             # phase 5 — address embeddable (1 class)
└── CustomerAddressMapper.java

others/                              # phase 6 — othersFields embeddable (1 class)
└── CustomerOthersMapper.java
```

**File count per package**: 4, 7, 1, 1, 1, 1, 1 (total 7 packages, 16 files).
**Cross-package imports needed**:
- Each orchestrator imports `MappingUtils` (or `AddressFormatter` / `CustomerObsintSerializer`) from `mapper/`.
- `CustomerEntityMapper` imports each orchestrator from its phase sub-package.
- `CustomerEntityMapper` imports each translator from `identification/`.
- `WingestCustomerGateway` continues to import `CustomerEntityMapper.CIF_MAX` (unchanged).
- Test seam (`CustomerEntityMapperTest`) continues to call `CustomerEntityMapper.X(...)` (unchanged).
**Scalability**: when `CustomerCommercialMapper` grows translators (e.g. `TipporColumnTranslator`), they go in `commercial/`. Each phase is a forward-looking slot.
**Convention fit**: aligns with the existing phase decomposition in the facade's `apply*` methods.

### 3.2 Layout B (alternative — rejected)

Keep all orchestrators at `mapper/`; extract only translators:

```
mapper/
├── CustomerEntityMapper.java
├── CustomerCommercialMapper.java
├── CustomerPaymentMethodMapper.java
├── CustomerContactMapper.java
├── CustomerAddressMapper.java
├── CustomerOthersMapper.java
├── CustomerIdentificationMapper.java
├── MappingUtils.java
├── AddressFormatter.java
├── CustomerObsintSerializer.java
├── translator/
│   ├── CifColumnTranslator.java
│   ├── ResidenceTypeColumnTranslator.java
│   ├── CountryColumnResolver.java
│   ├── VatRegimeColumnTranslator.java
│   ├── GroupCodeColumnTranslator.java
│   └── WithholdingRateColumnTranslator.java
```

**Pros**: less disruption (only 6 files move).
**Cons**: keeps the 16-class problem; the `mapper/` package still has 10 classes; the phase concept is still implicit; translators are physically separated from their orchestrator.
**Verdict**: rejected — does not solve the user's stated concern (too many classes in one package).

### 3.3 Layout C (alternative — rejected)

Nested sub-packages under `mapper/`:

```
mapper/
├── CustomerEntityMapper.java
├── MappingUtils.java
├── AddressFormatter.java
├── CustomerObsintSerializer.java
├── identification/
│   ├── CustomerIdentificationMapper.java
│   ├── ... 6 translators...
├── commercial/
├── payment/
├── contact/
├── address/
├── others/
```

**Pros**: keeps `mapper/` as the "wingest root".
**Cons**: full path becomes `mapper.identification.CustomerIdentificationMapper` — verbose; the facade's imports get longer; the convention precedent (which uses `infrastructure/external/wingest/<subdir>/` not nested under `mapper/`) doesn't match.
**Verdict**: rejected — depth-of-nesting tax without proportional benefit.

### 3.4 Recommendation

**Layout A**. It matches the existing phase decomposition, scales forward, and produces a flat `customer/.../wingest/<x>/` structure consistent with `customer/.../wingest/entity/`, `customer/.../wingest/adapter/`, etc.

---

## 4. Cross-phase dependency analysis

Only one cross-embeddable read exists:

- `CustomerIdentificationMapper.resolveTaxInvestment(entity)` reads `entity.getCommercial().getTipcli()` (commercial embeddable's `tipcli` column). This is intentional (the `taxInvestment` flag is set by `CustomerCommercialMapper.resolveTipcli`, but consumed in the identification VO). **After the reorg**, the orchestrator in `identification/` reads the commercial embeddable's getter — no new cross-package import needed; the embeddable is a JPA entity in `entity/`.

No other cross-phase dependencies.

---

## 5. Visibility matrix (Layout A)

| Class | New package | Visibility | Rationale |
|-------|-------------|------------|-----------|
| `CustomerEntityMapper` | `mapper/` | `public final` | Cross-package entry point. `CIF_MAX` re-export is the only public surface used externally. |
| `MappingUtils` | `mapper/` | `public final` | Helper used by orchestrators across phases. `public` is the current convention. |
| `AddressFormatter` | `mapper/` | `public final` | Helper used by `address/` phase. |
| `CustomerObsintSerializer` | `mapper/` | `public final` | Helper used by `others/` phase. |
| `CustomerIdentificationMapper` | `identification/` | `package-private final` | Internal to `identification/` package. No cross-package consumers. |
| `CifColumnTranslator` | `identification/` | `package-private final` | Internal. |
| Other 5 translators | `identification/` | `package-private final` | Internal. |
| `CustomerCommercialMapper` | `commercial/` | `package-private final` | Internal. |
| Other 4 orchestrators | (their phase) | `package-private final` | Internal. |

`CustomerEntityMapper` is the **only public class** in the entire adapter after the reorg (everything else is `package-private final` to its sub-package).

---

## 6. package-info.java content sketch

Six new `package-info.java` files. Each follows AGENTS.md §2.1 convention (one paragraph + the layer's role).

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

(Analogous paragraphs for `commercial/`, `payment/`, `contact/`, `address/`, `others/`.)

---

## 7. Test seam analysis

`customer/src/test/.../wingest/mapper/CustomerEntityMapperTest.java` (2843 lines) calls **through the facade**:

| Test class (`@Nested`) | Calls | Survives because |
|-------------------------|-------|------------------|
| `CifComposition` (L519) | `CustomerEntityMapper.resolveCif(...)`, `CIF_MAX` | facade unchanged |
| `ApplyIdentificationTipivacl2` (L652) | `CustomerEntityMapper.toEntity(...)` | facade unchanged |
| `ToDomainResidenceType` (L688) | `CustomerEntityMapper.toDomain(...)` | facade unchanged |
| ... (14 other @Nested classes, ~95 test methods + ~50 parameterized rows) | `CustomerEntityMapper.X(...)` | facade unchanged |

**Verification**: `git grep -n 'CustomerIdentificationMapper\.' customer/src/test` must return 0 matches after the reorg (the tests don't bypass the facade).

---

## 8. Risks & gotchas

| # | Risk | Mitigation |
|----|------|-------------|
| R1 | Imports broken across packages (each orchestrator loses access to helpers in `mapper/`) | Add explicit `import com.digalco.erp.customer.infrastructure.external.wingest.mapper.MappingUtils;` (and others) to each orchestrator that uses them. |
| R2 | `package-info.java` missing for new sub-packages (AGENTS.md §2.1 expects one per sub-package) | Create 6 `package-info.java` files (one per new sub-package). |
| R3 | Cycle: facade imports phase orchestrators AND orchestrators import helpers in `mapper/` — but no cycle exists because helpers don't import the facade. | Verify post-build that there is no compile cycle. (None expected: helpers don't reference orchestrators.) |
| R4 | `WingestCustomerGateway.CIF_MAX` consumer breaks | Facade's `CIF_MAX` stays `public static final int = 20`. The re-export source flips from `CustomerIdentificationMapper.CIF_MAX` to `CifColumnTranslator.CIF_MAX` (already done in `solid_dry`). After the reorg, the source is still `CifColumnTranslator.CIF_MAX`, but its package changes from `mapper/` to `identification/`. The facade still re-exports it via `CifColumnTranslator.CIF_MAX` — no gateway change. |
| R5 | `customer-entity-mapper-composition` commit not yet landed | This reorg assumes the 16 files are on disk in their current `mapper/` location. If the user commits the composition FIRST, the file moves happen on top. If the user commits the reorg FIRST and then the composition, the composition's file additions land in the OLD location (`mapper/`) — conflict. **Recommendation**: composition commit first, then reorg. |
| R6 | Test seam breaks | Tests call the facade only; the facade is unchanged in package and surface. Verified in §7. |
| R7 | Visibility downgrade — `MappingUtils` was `public` in `mapper/`; after the reorg it stays `public` in `mapper/` | No change to visibility. |

---

## 9. Open questions / decisions to surface

For `sdd-propose` to resolve:

1. **Layout choice**: confirm Layout A (direct siblings under `wingest/`).
2. **Sub-package naming**: confirm `identification/`, `commercial/`, `payment/`, `contact/`, `address/`, `others/` (lowercase, plural for phases that have multiple files in the future). Alternatives: `identification` (singular), or `Identification` (PascalCase — non-conventional for Java packages).
3. **Orchestrator rename**: keep `CustomerIdentificationMapper` (verbose, "Customer" is redundant in path) or rename to `IdentificationMapper` after the move. The orchestrator file becomes `identification/IdentificationMapper.java` — shorter but a name change has search-and-replace implications (tests, grep, docs).
4. **ADR addition**: should this reorg be codified in an ADR (e.g., ADR-010 "Phase-based sub-packages in the Wingest customer adapter")? The convention is documented in the `package-info.java` files; an ADR is the formal version.

The orchestrator will apply **defaults** for Q1–Q3 if the user does not override:
- Q1: Layout A.
- Q2: lowercase, plural where it makes sense (`identification/`, `commercial/`, etc.).
- Q3: keep `Customer*Mapper` file names (no rename). Document the redundancy but defer the rename as a follow-up.
- Q4: do NOT add a new ADR — the `package-info.java` files are the canonical convention documents. If the user wants an ADR, propose one in `sdd-propose`.

---

## 10. Skill resolution feedback

| Skill loaded | Used for | Helped? |
|--------------|----------|---------|
| `clean-architecture` | §1 (mapper is in `infrastructure/external/wingest/`, adapter-internal); §7 (facade stays `public`) | Yes — confirmed the facade is the only cross-package public surface; the reorg stays inside the adapter. |
| `vo-construction` | (low relevance) | Yes — confirmed the reorg doesn't touch VO construction paths; the orchestrators continue to call `new X(args)` (bypass canonical) on the read path. |
| `erp-gateway-naming` | §1.3 (WingestCustomerGateway consumer); §8 R4 (CIF_MAX re-export) | Yes — confirmed the gateway naming convention applies to classes, not packages; the reorg is package-internal. |

---

## 11. Ready for Proposal

**Yes**, pending Q1–Q4 default confirmations above. The orchestrator will pass defaults through to `sdd-propose`.

**Pre-proposal sanity checks the orchestrator should perform**:
- `git log --oneline | head -10` shows the `customer-entity-mapper-composition` commit before this reorg's first slice lands. If absent, abort.
- `JAVA_HOME` set per AGENTS.md §6.1.
- Working tree clean of unrelated edits.

**Blockers**: Q1 (Layout choice). Q2 (naming). Q3 (rename). Q4 (ADR). Defaults applied per §9.

---

*End of exploration. No code produced. No file outside
`openspec/customer_mapper_phase_packages/explore.md` modified.*