# Proposal: `customer_mapper_phase_packages` — Sub-package the `mapper/` per phase

> Change: `customer_mapper_phase_packages`
> Artifact store: **openspec** (file: `openspec/customer_mapper_phase_packages/proposal.md`)
> Subsystem: `customer/infrastructure/external/wingest/mapper/` (package reorg — no module / no ADR change)
> TDD mode: ACTIVE in the abstract per AGENTS.md §5, **but deferred to a later session for this change** (no test code, no test edits, no test plan in this proposal).
> Delivery: `single-pr` → work-unit commits on a feature branch; **no PR creation** (per AGENTS.md §9 and orchestrator decision `delivery=single-pr`, `review=400 lines`).

---

## 1. Summary

The `customer/.../wingest/mapper/` package has 16 classes, mixing one facade, six phase orchestrators, six phase translators (all from the recent `solid_dry` refactor), and three helpers. This change **moves the package contents into seven sub-packages**, one per phase of the `CustomerEntity` aggregation: `mapper/` (facade + cross-phase helpers), `identification/` (orchestrator + 6 translators), `commercial/`, `payment/`, `contact/`, `address/`, `others/` (one orchestrator each). The facade's `public` surface is unchanged; the orchestrators + translators become `package-private final class` of their new sub-package. The behaviour is byte-identical — no logic changes, no test changes.

---

## 2. Motivation

The current `mapper/` package's 16-class density makes scanning hard, hides the phase decomposition that the facade already exposes (via `applyIdentification` / `applyCommercial` / etc.), and mixes helpers with phase-specific code. The convention precedent (`customer/.../wingest/entity/`, `customer/.../wingest/adapter/`) already uses sub-package-by-concern. Bringing the mapper package to the same convention is a low-risk, high-clarity gain.

---

## 4. Scope — In Scope

- Move 12 files from `mapper/` to 6 new sub-packages (see §3.1):
  - `identification/`: `CustomerIdentificationMapper` + 6 translators (8 moves, but the orchestrator stays together with the 6 translators it delegates to).
  - `commercial/`: `CustomerCommercialMapper`.
  - `payment/`: `CustomerPaymentMethodMapper`.
  - `contact/`: `CustomerContactMapper`.
  - `address/`: `CustomerAddressMapper`.
  - `others/`: `CustomerOthersMapper`.
- Update each moved file's `package` declaration.
- Add cross-package imports to each orchestrator that uses helpers in `mapper/`:
  - `identification/CustomerIdentificationMapper` → `import ... mapper.MappingUtils`
  - `commercial/CustomerCommercialMapper` → `import ... mapper.MappingUtils`
  - `payment/CustomerPaymentMethodMapper` → (none)
  - `contact/CustomerContactMapper` → `import ... mapper.MappingUtils`
  - `address/CustomerAddressMapper` → `import ... mapper.MappingUtils` + `import ... mapper.AddressFormatter`
  - `others/CustomerOthersMapper` → `import ... mapper.MappingUtils` + `import ... mapper.CustomerObsintSerializer`
- Update `mapper/CustomerEntityMapper.java` imports to reference the new locations of the orchestrators + translators.
- Create 6 new `package-info.java` files (one per new sub-package) documenting the layer convention (AGENTS.md §2.1).

## 5. Scope — Out of Scope

- No behaviour change. Pure package reorg.
- No test code, no test edits, no test runs (user-deferred to a later session).
- No new sub-package other than the 6 phase-based ones.
- No new ADR.
- No rename of `CustomerIdentificationMapper` etc. — file names keep the verbose `Customer*Mapper` prefix (Q3 default). Renaming is a follow-up.
- No edits to `WingestCustomerGateway`, the JPA entities, the VOs, or any non-mapper file.
- No edits to `AGENTS.md` or any ADR.
- PR creation deferred per AGENTS.md §9 (work-unit commits only on a feature branch).

---

## 6. Approach (the HOW)

**One single work-unit commit** (the diff is small enough; ~12 file moves + 6 package-info.java + 1 facade import update ≈ ~30 LoC of production code + 6 × ~5 LoC of package-info = ~60 LoC total, well under 400). Single-PR delivery per `delivery=single-pr`.

### 6.1 Slice 1 — Reorg (the only slice)

- Create 6 new sub-packages: `identification/`, `commercial/`, `payment/`, `contact/`, `address/`, `others/`.
- Move 12 files (as listed in §4).
- Update each file's `package` declaration.
- Add cross-package imports to each orchestrator.
- Update `mapper/CustomerEntityMapper.java` imports.
- Create 6 `package-info.java` files.

**Acceptance** (next session):
```bash
JAVA_HOME=$(/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home) \
  ./mvnw -pl customer compile
```
Expected: BUILD SUCCESS.

```bash
git grep -n 'CustomerEntityMapper.CIF_MAX' .
```
Expected: 1 match (line 24 of `CustomerEntityMapper.java` — the re-export).

```bash
ls customer/src/main/java/com/digalco/erp/customer/infrastructure/exingest/ 2>/dev/null
# typo guard — should fail
```

```bash
git ls-files customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/ | grep '\.java$' | sort
```
Expected: 16 .java files distributed across 7 packages (4 in `mapper/`, 7 in `identification/`, 1 each in `commercial/`, `payment/`, `contact/`, `address/`, `others/`).

**Commit message** (Conventional Commits per AGENTS.md §9):
```
refactor(customer): sub-package the wingest mapper by entity phase
```

**Diff size estimate**: ~60 LoC production + ~30 LoC package-info.java = ~90 LoC.

### 6.2 Architectural rationale

- The decomposition **mirrors the existing phase decomposition** that the facade's `apply*` methods already express. Each `apply*` becomes a sub-package boundary.
- **ADR-009 §3.2 cap-location rule** is unaffected — `CIF_MAX` co-locates with `CifColumnTranslator` (now in `identification/`, still package-private to that sub-package, still re-exported by the facade).
- **ADR-007 §3.7 read-path discipline** is unaffected — the translators keep their duplicated parse guards verbatim.
- **AGENTS.md §2.1 golden rule** (every sub-package has a `package-info.java`) is satisfied — the 6 new sub-packages each get one.

---

## 7. Dependency Graph

```
sdd-explore (DONE) ──┐
                     ├──> sdd-propose (THIS) ──> sdd-spec (no-op) ──> sdd-design ──> sdd-tasks ──> sdd-apply ──> sdd-verify (deferred) ──> sdd-archive
                     │
sdd-init/erp ────────┘
```

The `sdd-spec` phase will be a **no-op with rationale** (this change has no capability delta; no DTO, HTTP, use-case contract, or VO invariant change). `sdd-verify` is deferred to a later session per the user constraint (no tests this session).

---

## 8. Checkpoints (commit-level)

| # | Slice | Commit summary | Diff size | Outcome (verifiable) |
|---|-------|---------------|-----------:|---------------------|
| **S1** | Slice 1 — Reorg | `refactor(customer): sub-package the wingest mapper by entity phase` | ~90 LoC | `./mvnw -pl customer compile` green; `git ls-files` shows 16 .java in 7 sub-packages |

Total: ~95 LoC across 1 commit. Under the 400-line budget.

---

## 9. Risks

Restated from explore.md §8 with their disposition.

| # | Risk | Likelihood | Mitigation |
|---|------|------------|------------|
| R1 | Cross-package imports broken (each orchestrator loses access to helpers in `mapper/`) | Medium | Add explicit `import ... mapper.MappingUtils` (and AddressFormatter, CustomerObsintSerializer) to each orchestrator that uses them. Compile-check verifies. |
| R2 | `package-info.java` missing for new sub-packages | Low | Create 6 `package-info.java` files in the same work-unit commit. |
| R3 | Compile cycle (facade ↔ phase orchestrators ↔ helpers) | Low | Helpers don't reference orchestrators. No cycle expected. |
| R4 | `WingestCustomerGateway.CIF_MAX` consumer breaks | Low | Facade's `CIF_MAX` stays `public static final int = 20`. The re-export source is `CifColumnTranslator.CIF_MAX` (its package changes from `mapper/` to `identification/`, but the facade's re-export does not change syntactically). |
| R5 | `customer-entity-mapper-composition` commit not yet landed | Medium | **Prerequisite**: composition commit must be on the branch before this reorg's Slice 1 lands. `sdd-tasks` and `sdd-apply` will refuse otherwise. |
| R6 | Test seam breaks | Low | Tests call only through `CustomerEntityMapper` facade. Facade is unchanged. Verified in explore.md §7. |
| R7 | Visibility regression | Low | Facade stays `public`. Orchestrators stay `package-private final`. Translators stay `package-private final`. Helpers stay `public static`. No visibility changes. |

---

## 10. Out of Band (deferred)

- Test code, test plan, test edits (user constraint).
- PR creation, remote push (AGENTS.md §9).
- Rename of `CustomerIdentificationMapper` → `IdentificationMapper` etc. (Q3 default: keep verbose names; follow-up).
- New ADR for the sub-package convention (Q4 default: no; `package-info.java` files are the canonical convention documents).
- Production DataSource config (deferred per AGENTS.md §6.2).
- Testcontainers swap from H2 `MODE=MSSQLServer` (deferred).

---

## 11. Rollback Plan

`git revert <reorg-commit-sha>`. ~5 minutes. No persistent state, no wire contract change, no production wiring touched.

---

## 12. Dependencies

- **Internal**: `CustomerEntityMapper` facade (one-block import update), the 6 orchestrators (package + import update), the 6 translators (package update), the 3 helpers (unchanged). JPA entities unchanged. VOs unchanged. WingestCustomerGateway unchanged (still reads facade's `CIF_MAX`).
- **External**: none.
- **Build**: no new Maven dependencies.
- **Prerequisite**: `customer-entity-mapper-composition` commit must be on the branch before this reorg's Slice 1 lands.

---

## 13. Success Criteria

- [ ] `./mvnw -pl customer compile` runs green.
- [ ] `git ls-files customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/ | grep '\.java$' | sort` shows 16 .java files distributed across 7 packages (4 in `mapper/`, 7 in `identification/`, 1 each in the other 5).
- [ ] `git grep -n 'CustomerEntityMapper.CIF_MAX' .` returns 1 match (the facade's re-export).
- [ ] `git grep -n 'customer.infrastructure.external.wingest.mapper.MappingUtils' customer/src/main` returns 0 matches (the old path is no longer used; replaced by `... mapper.MappingUtils` from new locations).
- [ ] Each new sub-package has a `package-info.java`.
- [ ] `WingestCustomerGateway` still compiles (unchanged).
- [ ] No edits to any file outside `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/`.
- [ ] Conventional commit message (`refactor(customer):`). No "Co-Authored-By" or AI attribution per AGENTS.md.
- [ ] The ~95 existing tests + ~50 parameterized rows in `CustomerEntityMapperTest` remain green (verified by the next session's `./mvnw -pl customer verify`).

---

## 14. Capabilities (the CONTRACT with `sdd-spec`)

**No capability delta.** This change has no impact on any DTO, HTTP contract, use-case contract, VO invariant, or aggregate root. The mapper package's structure changes; its behaviour does not. **State explicitly**: "No capability delta. `sdd-spec` for this change will be a no-op with rationale."

---

## 15. Deliverables preview (for `sdd-tasks`)

- **T1** — Reorg slice: create 6 directories, move 12 files (with package + import updates), update `CustomerEntityMapper` facade imports, create 6 `package-info.java`. ~90 LoC.

Total LoC estimate: ~95 LoC across 1 commit. No tests this session. Single work-unit commit, single-PR delivery.

---

## 16. Review Workload Forecast

| Group | Production LoC | Test LoC | Docs LoC | Total |
|-------|---------------:|---------:|---------:|------:|
| Slice 1 (T1) | ~60 | 0 | ~30 (6 package-info.java) | ~90 |
| **TOTAL** | **~60** | **0** | **~30** | **~90** |

This is well under the 400-line PR review budget. **Forecast: low risk for review.**

---

*End of proposal. No code produced. No file outside
`openspec/customer_mapper_phase_packages/proposal.md` created.*