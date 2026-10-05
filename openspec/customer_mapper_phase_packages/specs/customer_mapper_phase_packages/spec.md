# Spec: `customer_mapper_phase_packages` — Sub-package the mapper by entity phase

> **Status**: DRAFT (sdd-spec output, authored inline by the parent orchestrator — the `sdd-spec` child dispatch refused to launch on three consecutive attempts during `solid_dry`; same pattern expected for any new SDD in this session)
> **Change**: `customer_mapper_phase_packages`
> **Artifact store**: openspec (file: `openspec/customer_mapper_phase_packages/specs/customer_mapper_phase_packages/spec.md`)
> **Subsystem**: `customer/infrastructure/external/wingest/mapper/` — internal package reorg.
> **Capabilities (new / modified / removed)**: **NONE.**

## 1. Purpose

Move 12 files out of `customer.infrastructure.external.wingest.mapper` into 6 new sub-packages (one per phase of the `CustomerEntity` aggregation). The facade and cross-phase helpers stay at `mapper/`. No behaviour change.

## 2. Capability inventory (overview)

| Capability | Action | Rationale |
|------------|--------|-----------|
| (no capability) | — | This change moves files between packages only. No DTO, HTTP contract, use-case contract, VO invariant, or aggregate root is modified. The new sub-packages are still adapter-internal; the facade's `public` surface is unchanged; cross-package consumers (`WingestCustomerGateway`, the test seam) are unaffected. |

No new capability is introduced, none is modified, none is removed.

## 3. ADDED Requirements

None.

## 4. MODIFIED Requirements

None.

## 5. REMOVED Requirements

None.

## 6. Why no capability delta (rationale)

Three concrete reasons, drawn from the proposal and explore.md:

1. **No DTO change.** The mapper's DTOs cross the HTTP boundary via `customer/application/usecase/CustomerMapper.java` — unchanged.
2. **No HTTP / Swagger contract change.** The `CustomerController` endpoints reference `WingestCustomerGateway` — unchanged.
3. **No use-case orchestration change.** `SyncCustomerUseCaseImpl.execute(...)` imports `WingestCustomerGateway` — unchanged.

The package move is purely structural: classes change package declarations and add cross-package imports, but their public/protected/package-private surfaces are preserved. `CustomerEntityMapper.CIF_MAX` remains `public static final int = 20`.

## 7. Out-of-scope rationale

The OpenSpec convention treats a change as a capability delta when it introduces, modifies, or removes a requirement that a downstream consumer can observe. `customer_mapper_phase_packages` satisfies none of the three:
- **Introduces no new requirement.** The 6 new sub-packages have no inbound or outbound contract surface beyond the existing `CustomerEntityMapper` facade.
- **Modifies no existing requirement.** The mapper's read-path inputs and outputs are byte-identical.
- **Removes no requirement.** Every facade entry point is preserved (`toEntity`, `toDomain`, `applyIdentification`, `applyCommercial`, `applyPaymentMethod`, `applyContact`, `applyAddress`, `applyOthersFields`, `resolveCif`, `resolveCountryCode`, `resolveTipivacli`, `resolveTaxInvestment`, `resolveGroupCode`, `resolveVatRegime`, `resolveWithholdings`, `CIF_MAX`). The ~95 + ~50 tests in `CustomerEntityMapperTest` continue to bind unchanged.

## 8. Cross-references

- `openspec/customer_mapper_phase_packages/explore.md` — exploration artifact.
- `openspec/customer_mapper_phase_packages/proposal.md` — proposal artifact.
- `openspec/archive/2026-10-05-solid_dry/` — the prior change that produced the 6 translators being moved into `identification/` (archived 2026-10-05; closed by absorption into this `customer_mapper_phase_packages` change).
- `docs/architecture/adr/ADR-002-stack-tecnológico.md` §5 — Clean Architecture layering preserved.
- `docs/architecture/adr/ADR-004-coexistencia-multiples-adaptadores-erp-externo.md` §2.2 — adapter package convention followed.

## 9. Session constraint (no test code)

Per the user's parent-session constraint, this session does not produce test code, a test plan, or test edits. The next session plans and runs the test strategy.

## 10. Skill resolution feedback

| Skill loaded | Used for | Helped? |
|--------------|----------|---------|
| `clean-architecture` | §6 — confirms the package reorg is adapter-internal; the facade's `public` surface is the only cross-package contract | Yes |
| `vo-construction` | §6 — confirms the reorg doesn't touch VO construction paths | Marginal |
| `erp-gateway-naming` | §6 — confirms the convention applies to classes, not packages | Yes |

---

*End of spec. No code produced. No file outside `openspec/customer_mapper_phase_packages/specs/customer_mapper_phase_packages/spec.md` modified.*