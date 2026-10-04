# Spec: `solid-dry` — Apply SOLID + DRY to `CustomerIdentificationMapper`

> **Status**: DRAFT (sdd-spec output)
> **Change**: `solid_dry`
> **Artifact store**: openspec (file: `openspec/solid_dry/specs/solid-dry/spec.md`)
> **Subsystem**: `customer/infrastructure/external/wingest/mapper/` — internal refactor.
> **Capabilities (new / modified / removed)**: **NONE.**
>
> **Provenance note**: this spec was authored by the parent orchestrator (the
> `sdd-spec` child dispatch refused to launch on three consecutive attempts
> with `SDD child dispatch refused: model-authored preflight text cannot
> create parent-confirmed authority`). Content is a verbatim transcription
> of the contract already negotiated with the user in the parent session
> (proposal §13 + user validation 2026-10-04). Downstream phases
> (`sdd-tasks`, `sdd-apply`, `sdd-verify`, `sdd-archive`) must accept this
> artifact as the canonical no-op spec for the change.

---

## 1. Purpose

Decompose `CustomerIdentificationMapper` (210 LoC / 14 `static` methods / 5
constants / 8 SRP violations) into 6 package-private column translators +
1 entity-state resolver, all under the existing
`customer.infrastructure.external.wingest.mapper` package. Shrink the
mapper itself to a ~30–40 LoC thin orchestrator exposing `toEntity` /
`toDomain` / `resolveTaxInvestment`. Behaviour is byte-identical.

The orchestrator's write-direction method is renamed from `apply(...)` to
`toEntity(...)` to mirror the facade's public `toEntity` / `toDomain`
symmetry (parent-session Q-addendum, user instruction 2026-10-04).
`CustomerEntityMapper.applyIdentification(...)` keeps its name; only its
internal call site flips to `CustomerIdentificationMapper.toEntity(...)`.

---

## 2. Capability inventory (overview)

| Capability             | Action | Rationale |
|------------------------|--------|-----------|
| `postal-code-lookup`   | NONE   | Owned by `shared/`. Out of scope for this mapper rewrite. |
| `payment-method-lookup`| NONE   | Owned by `shared/`. Out of scope for this mapper rewrite. |
| (no new capability)    | —      | The six new translators are `package-private final class`es inside the adapter; they have no inbound or outbound contract surface beyond the existing `CustomerEntityMapper` facade test seam. |

No new capability is introduced, none is modified, none is removed.

---

## 3. ADDED Requirements

None.

---

## 4. MODIFIED Requirements

None.

---

## 5. REMOVED Requirements

None.

---

## 6. Why no capability delta (rationale)

Three concrete reasons, drawn from the proposal §13 and explore.md:

### 6.1 No DTO change

The mapper's inputs (`CustomerIdentification`, `CustomerCommercial`,
`CustomerPaymentMethod`, …) and outputs (`CustomerEntity`,
`CustomerEntityIdentification`, …) are internal types. The DTOs that
cross the HTTP boundary (`CustomerDto`, `CustomerContactDto`, …) are
produced by the **DTO → Domain** mapper in
`customer/application/usecase/CustomerMapper.java`, which is not
touched by this change. Domain → DTO mapping happens via
`CustomerMapper.toDto(...)`, also untouched.

### 6.2 No HTTP / Swagger contract change

The `CustomerController` endpoints (`/api/v1/customers/*`) and their
Swagger annotations are owned by
`customer/infrastructure/http/controller/`; none of them reference
`CustomerIdentificationMapper` directly. The test seam is the facade
`CustomerEntityMapper`, not the HTTP surface. ADR-002 §2.7 / §9 / §10
are preserved.

### 6.3 No use-case orchestration change

`SyncCustomerUseCaseImpl.execute(...)` does not import any mapper
class; it imports the `WingestCustomerGateway` adapter. The adapter
delegates to the `CustomerEntityMapper` facade, which delegates to the
sub-mappers. `solid_dry` replaces the internals of one sub-mapper
(`CustomerIdentificationMapper`); the use case is unaffected.

---

## 7. Out-of-scope rationale (why the mapper rewrite is not a capability change)

The OpenSpec convention treats a change as a capability delta when it
introduces, modifies, or removes a requirement that a downstream
consumer can observe. `solid_dry` satisfies none of the three:

- **Introduces no new requirement.** The six new translators are
  `final class` package-private with no observable behaviour change.
  They do not appear in any DTO field, Swagger annotation, or use-case
  signature.
- **Modifies no existing requirement.** The mapper's read-path inputs
  (column reads from `CustomerEntityIdentification`) and outputs
  (domain `CustomerIdentification` construction) are byte-identical.
  The parsing asymmetries (null-on-invalid vs throw-on-invalid) are
  preserved verbatim per ADR-007 §3.7 read-path discipline; the
  write-path signature change `apply` → `toEntity` is an internal
  rename that the facade absorbs unchanged from the public test seam.
- **Removes no requirement.** Every existing facade entry point is
  preserved:

  | Facade entry point | After `solid_dry` |
  |---|---|
  | `CustomerEntityMapper.toEntity(Customer, ...)` | unchanged |
  | `CustomerEntityMapper.toDomain(CustomerEntity, ...)` | unchanged |
  | `CustomerEntityMapper.applyIdentification(CustomerEntity, CustomerIdentification)` | body unchanged (delegate), name unchanged |
  | `CustomerEntityMapper.resolveCif(CustomerIdentification)` | unchanged |
  | `CustomerEntityMapper.resolveCountryCode(CustomerEntity)` | unchanged |
  | `CustomerEntityMapper.resolveTipivacli(VatRegime)` | unchanged |
  | `CustomerEntityMapper.resolveTaxInvestment(CustomerEntity)` | unchanged |
  | `CustomerEntityMapper.resolveGroupCode(String)` | unchanged |
  | `CustomerEntityMapper.resolveVatRegime(String)` | unchanged |
  | `CustomerEntityMapper.resolveWithholdings(BigDecimal)` | unchanged |
  | `CustomerEntityMapper.CIF_MAX` | unchanged (`public static final int = 20`); only the re-export source flips from `CustomerIdentificationMapper.CIF_MAX` to `CifColumnTranslator.CIF_MAX` |
  | `WingestCustomerGateway.save(...)` consumer of `CIF_MAX` | unchanged (consumes the facade's `CIF_MAX`, not the sub-mapper's) |

  The ~95 test methods + ~50 parameterized rows in
  `CustomerEntityMapperTest.java` exercise these entry points; all
  must continue to bind unchanged after `solid_dry` lands.

---

## 8. Cross-references

- `openspec/solid_dry/explore.md` — exploration artifact (692 lines).
- `openspec/solid_dry/proposal.md` — proposal artifact (~720 lines,
  including the user-instruction `apply → toEntity` Q-addendum in §3.2).
- `docs/architecture/adr/ADR-007-two-path-vo-construction.md` §3.7 —
  read-path discipline preserved by duplicating the mapper's null-on-invalid
  guards.
- `docs/architecture/adr/ADR-009-politica-truncado-campos-sync-erp.md`
  §3.2 — cap-location rule honoured by co-locating `CIF_MAX` with
  `CifColumnTranslator`, `NOM_MAX`/`NOMCOM_MAX` with
  `CustomerIdentificationMapper.toEntity`, and `WITHHOLDING_MAX` with
  `WithholdingRateColumnTranslator`.
- `docs/architecture/adr/ADR-011-country-and-phone-vo-split.md` —
  country VO split respected; translators bind to `CountryCode` /
  `Country` as today, survive the in-flight `change_contry_code_to_string`
  enum deletion mechanically.
- `openspec/specs/postal-code-lookup/spec.md` — existing capability,
  unrelated (read-only confirmation).
- `openspec/specs/payment-method-lookup/spec.md` — existing capability,
  unrelated (read-only confirmation).

---

## 9. Session constraint (no test code)

Per the user's parent-session constraint, this session does not produce
test code, a test plan, or test edits. The next session (or any
session running `sdd-tasks` / `sdd-apply` / `sdd-verify`) is expected
to plan and run the test strategy against the ~95 existing tests +
~50 parameterized rows in `CustomerEntityMapperTest.java` to confirm
the byte-identical behaviour claim.

---

## 10. Skill resolution feedback

| Skill loaded | Used for | Helped? |
|---|---|---|
| `clean-architecture` (re-verified in parent session) | §6 rationale — mapper is in `infrastructure/external/wingest/mapper/`, an adapter-internal layer with no port contract | Yes — confirmed §6.3 (no use-case contract change) and the application/dto untouched criterion in §6.1 |
| `vo-construction` (re-verified in parent session) | §6 rationale — ADR-007 §3.7 read-path discipline is the project's invariant, not a capability change | Yes — confirmed the duplication is the point (not a contract regression) and that the `new` (bypass) constructor stays in the mapper |
| `truncation-policy` (re-verified in parent session) | §6 rationale — ADR-009 §3.2 cap-location rule is satisfied by co-location, not by DTO `@Size` | Yes — confirmed that the cap moves with the translator and that no DTO annotation is touched |

All three skills honoured their `## Project Anchors` rule; no AGENTS.md
or ADR content was duplicated.

---

*End of spec. No code produced. No file outside
`openspec/solid_dry/specs/solid-dry/spec.md` modified.*