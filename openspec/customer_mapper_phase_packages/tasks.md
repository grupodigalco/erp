# Tasks: `customer_mapper_phase_packages` — Sub-package the mapper by entity phase

> **Status**: DRAFT (sdd-tasks output, authored inline by the parent orchestrator)
> **Change**: `customer_mapper_phase_packages`
> **Artifact store**: openspec (file: `openspec/customer_mapper_phase_packages/tasks.md`)
> **Subsystem**: `customer/infrastructure/external/wingest/mapper/`
> **TDD mode**: ACTIVE in the abstract per AGENTS.md §5, **but deferred to a later session**. **No test code in this tasks file.**
> **Delivery**: `single-pr` → 1 work-unit commit on a feature branch; **no PR creation**.
> **Prerequisite**: `customer-entity-mapper-composition` commit MUST appear in `git log --oneline | head -10` before this commit lands.

## 1. Goal

Distribute the 16 classes in `customer.infrastructure.external.wingest.mapper` across 7 packages (1 mapper + 6 phase sub-packages). No behaviour change, no test code.

## 2. Prerequisite gate

`sdd-apply` MUST verify before any work:

```bash
cd /Users/apple/workspace/erp
git log --oneline | head -10 | grep -i 'customer-entity-mapper-composition\|sub-mapper\|thin facade'
```

If no match, abort and report the missing prerequisite.

## 3. Single slice — Reorg

### 3.1 File moves

For each file below: change `package` declaration to the new sub-package, add cross-package imports as listed in §3.2, write to the new path, delete the old path.

| Old path | New path | Package-declaration change |
|----------|----------|-----------------------------|
| `mapper/CustomerIdentificationMapper.java` | `identification/CustomerIdentificationMapper.java` | `... wingest.mapper` → `... wingest.identification` |
| `mapper/CifColumnTranslator.java` | `identification/CifColumnTranslator.java` | same |
| `mapper/ResidenceTypeColumnTranslator.java` | `identification/ResidenceTypeColumnTranslator.java` | same |
| `mapper/CountryColumnResolver.java` | `identification/CountryColumnResolver.java` | same |
| `mapper/VatRegimeColumnTranslator.java` | `identification/VatRegimeColumnTranslator.java` | same |
| `mapper/GroupCodeColumnTranslator.java` | `identification/GroupCodeColumnTranslator.java` | same |
| `mapper/WithholdingRateColumnTranslator.java` | `identification/WithholdingRateColumnTranslator.java` | same |
| `mapper/CustomerCommercialMapper.java` | `commercial/CustomerCommercialMapper.java` | `... wingest.mapper` → `... wingest.commercial` |
| `mapper/CustomerPaymentMethodMapper.java` | `payment/CustomerPaymentMethodMapper.java` | `... wingest.mapper` → `... wingest.payment` |
| `mapper/CustomerContactMapper.java` | `contact/CustomerContactMapper.java` | `... wingest.mapper` → `... wingest.contact` |
| `mapper/CustomerAddressMapper.java` | `address/CustomerAddressMapper.java` | `... wingest.mapper` → `... wingest.address` |
| `mapper/CustomerOthersMapper.java` | `others/CustomerOthersMapper.java` | `... wingest.mapper` → `... wingest.others` |

### 3.2 Cross-package imports added per moved file

| File | New imports added |
|------|---------------------|
| `identification/CustomerIdentificationMapper.java` | `... wingest.mapper.MappingUtils` |
| `commercial/CustomerCommercialMapper.java` | `... wingest.mapper.MappingUtils` |
| `payment/CustomerPaymentMethodMapper.java` | (none) |
| `contact/CustomerContactMapper.java` | `... wingest.mapper.MappingUtils` |
| `address/CustomerAddressMapper.java` | `... wingest.mapper.MappingUtils`, `... wingest.mapper.AddressFormatter` |
| `others/CustomerOthersMapper.java` | `... wingest.mapper.MappingUtils`, `... wingest.mapper.CustomerObsintSerializer` |
| 6 translators in `identification/` | (none) |

### 3.3 Facade import update

`mapper/CustomerEntityMapper.java` adds 12 imports (1 per phase orchestrator + 6 translators). The import block:

```java
import com.digalco.erp.customer.infrastructure.external.wingest.address.CustomerAddressMapper;
import com.digalco.erp.customer.infrastructure.external.wingest.commercial.CustomerCommercialMapper;
import com.digalco.erp.customer.infrastructure.external.wingest.contact.CustomerContactMapper;
import com.digalco.erp.customer.infrastructure.external.wingest.identification.CifColumnTranslator;
import com.digalco.erp.customer.infrastructure.external.wingest.identification.CountryColumnResolver;
import com.digalco.erp.customer.infrastructure.external.wingest.identification.CustomerIdentificationMapper;
import com.digalco.erp.customer.infrastructure.external.wingest.identification.GroupCodeColumnTranslator;
import com.digalco.erp.customer.infrastructure.external.wingest.identification.ResidenceTypeColumnTranslator;
import com.digalco.erp.customer.infrastructure.external.wingest.identification.VatRegimeColumnTranslator;
import com.digalco.erp.customer.infrastructure.external.wingest.identification.WithholdingRateColumnTranslator;
import com.digalco.erp.customer.infrastructure.external.wingest.others.CustomerOthersMapper;
import com.digalco.erp.customer.infrastructure.external.wingest.payment.CustomerPaymentMethodMapper;
```

Remove the 9 old imports that reference the now-stale `... wingest.mapper.CustomerXxxMapper` paths (the orchestrators and the `CifColumnTranslator` etc. that were in `mapper/`). Body unchanged.

### 3.4 New package-info.java files (6)

Each follows AGENTS.md §2.1 convention. See design.md §4 for the template. Each file is ~10 LoC.

```
identification/package-info.java
commercial/package-info.java
payment/package-info.java
contact/package-info.java
address/package-info.java
others/package-info.java
```

### 3.6 Acceptance (next session runs)

```bash
JAVA_HOME=$(/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home) \
  ./mvnw -pl customer compile
```

Expected: BUILD SUCCESS.

```bash
git ls-files customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/ | grep '\.java$' | wc -l
```

Expected: 16.

```bash
git grep -n 'CustomerEntityMapper.CIF_MAX' .
```

Expected: 1 match (the facade's re-export line 24).

### 3.7 Commit message

```
refactor(customer): sub-package the wingest mapper by entity phase
```

### 3.8 Diff size estimate

~60 LoC production (12 file moves + 1 facade import update) + ~30 LoC package-info.java (6 × ~5) = ~90 LoC.

## 4. Verification ladder (next session runs)

| Step | Command | Expected |
|------|---------|----------|
| 1 | `./mvnw -pl customer compile` | green |
| 2 | `git ls-files customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/ \| grep '\.java$' \| wc -l` | 16 |
| 3 | `git ls-files customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/ \| grep '\.java$'` | 4 files (facade + 3 helpers) |
| 4 | `git ls-files customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/identification/ \| grep '\.java$'` | 7 files (orchestrator + 6 translators) |
| 5 | `./mvnw -pl customer test` | green; ~95 + ~50 tests unchanged (next session) |
| 6 | `git grep -n 'customer.infrastructure.external.wingest.mapper.MappingUtils' customer/src/main` | 0 matches (the old path is no longer used) |

## 5. Behaviour preservation checklist

No behaviour change. The 5 parsing asymmetries preserved verbatim in the moved translators (ADR-007 §3.7). CIF round-trip preserved (ADR-009 §3.2). Cross-embeddable read (`resolveTaxInvestment`) preserved.

## 6. Risk ledger for `sdd-apply`

Restated from design §10.

| # | Risk | Mitigation in this task list |
|---|------|-------------------------------|
| R1 | Imports broken | §3.2 + §3.3 enumerate every import addition. |
| R2 | Missing package-info.java | §3.4 creates 6 in the same commit. |
| R3 | Compile cycle | None expected; helpers don't reference orchestrators. |
| R4 | `WingestCustomerGateway.CIF_MAX` consumer breaks | Facade's `CIF_MAX` stays `public static final int = 20`; the source's package changes from `mapper/` to `identification/`, but the facade's re-export syntax is unchanged. |
| R5 | Composition commit not landed | Gate §2 refuses if absent. |
| R6 | Test seam breaks | Tests call only the facade. Facade is unchanged. |

## 7. Out of band (deferred — NOT in this task list)

- Test code, test plan, test edits.
- Renaming `CustomerIdentificationMapper` → `IdentificationMapper` (and similar) — separate refactor.
- New ADR for the sub-package convention.
- Production DataSource config (AGENTS.md §6.2).

## 8. Ready for apply

- [ ] Prerequisite gate (§2) verified.
- [ ] All 12 file moves planned with package-declaration + import changes (§3.1 + §3.2).
- [ ] Facade import update planned (§3.3).
- [ ] 6 package-info.java planned (§3.4).
- [ ] Risk ledger reviewed.

When all five hold, `sdd-apply` can launch and execute the reorg.

---

*End of tasks. No code produced. No file outside `openspec/customer_mapper_phase_packages/tasks.md` modified.*