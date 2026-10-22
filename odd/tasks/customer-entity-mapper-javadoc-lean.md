---
id: customer-entity-mapper-javadoc-lean
module: customer
title: "Reducir el Javadoc de CustomerEntityMapper a lo estrictamente necesario"
status: draft
updated: 2026-10-04
rf: RF-4
---

# Feature: customer-entity-mapper-javadoc-lean

## Objective

Strip the multi-line Javadoc from `CustomerEntityMapper` down to the
strict minimum needed for the file to remain self-documenting: 0-line
for private/package-private helpers, 1-line for public methods, 1
paragraph for the class header. Tables, examples, references to ADRs
and "future work" lists move out of the source file.

## Problem

The mapper currently carries ~30 Javadoc blocks, several of them 30–60
lines long, totalling roughly 600 lines of prose for a ~1300-line file.
Most of that prose duplicates information that already lives in:

- **ADRs** (`docs/architecture/adr/ADR-009-...`, etc.)
- **The task tracker** (`odd/tasks/customer-*.md`)
- **Tests** (behavior examples)

When the same decision lives in three places, it desynchronises. The
mapper's `Future work` lists in particular are stale TODOs — they live
as prose in the file, not as actionable items in the tracker.

The user request (verbatim): *"documentaría lo estrictamente necesario,
y los 'to do' (por hacer)"*. A senior Java dev writes brief Javadoc on
the public API surface, leaves private helpers to speak through naming
+ tests, and keeps TODOs in the tracker.

## Style rules (the contract for this refactor)

| Surface                       | Allowed                              | Disallowed |
|-------------------------------|--------------------------------------|------------|
| Class-level Javadoc           | 1 paragraph (objective, scope, deps) | Bullet lists of field mappings, future-work rosters |
| `public static` method        | 1 line (WHAT, not WHY)               | Examples, defensive-fallback rosters, ADR cross-refs |
| `static` package-private      | 0 lines by default                   | Anything unless the name is misleading |
| Field `public static final`   | 0 lines or 1 line                    | — |
| `// --- Section ---` body markers | KEEP if they aid navigation      | KILL if they restate the obvious |
| DDL caps reference block      | Shrink to 5-line summary + ADR-009 pointer | Long prose explaining ADR-009 |

The DDL caps block (lines ~137–179 today) is load-bearing — the
`NOM_MAX = 120` style constants are referenced by the mapper. The
**rationale** for the cap policy moves to ADR-009 (already there);
the source file keeps a 5-line reminder + the constants.

## Scope

- Single file: `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapper.java`.
- DO NOT touch the public domain VOs, the service layer, or the controllers.
- Preserve every functional behavior; this is docs-only.

## Task checklist (TDD mode: STANDARD — no new tests; lossy-free refactor)

- [ ] **JAV-1**: rewrite the class-level Javadoc to 1 paragraph.
- [ ] **JAV-2**: rewrite `toEntity` Javadoc to 1 line.
- [ ] **JAV-3**: rewrite `toDomain` Javadoc to ≤ 3 lines (mapping lives in tests).
- [ ] **JAV-4**: strip Javadoc from all `apply*` private/package-private helpers to 0 lines.
- [ ] **JAV-5**: strip Javadoc from all `resolve*` package-private helpers to 0–1 lines.
- [ ] **JAV-6**: keep `public static` helpers (`resolveCif`, `resolveCountryCode`, `CIF_MAX`) at 1 line.
- [ ] **JAV-7**: shrink the DDL caps reference block to 5 lines.
- [ ] **JAV-8**: extract the toDomain "future work" list to this file (see below).
- [ ] **JAV-9**: collapse the inline `// --- Identification (...) ---` block comments to one line.
- [ ] **JAV-10**: `./mvnw -pl customer -am compile` succeeds.
- [ ] **JAV-11**: existing tests still pass (`./mvnw -pl customer test`).
- [ ] **JAV-12**: engram save the lean-Javadoc convention decision (best-effort; may fail).

## Future work extracted from `toDomain` Javadoc

These items were listed as "future work" in the Javadoc. They are now
real TODOs (not prose in a source file) and live here until each one
gets its own `odd/tasks/customer-*.md` task file.

- [ ] **FW-IDT**: map `identification.tipodni` (1..7) → `IdentificationType` enum.
- [ ] **FW-PT**: resolve the `PersonType` gap (entity does not persist a column → keep `LEGAL` placeholder until schema lands).
- [ ] **FW-VR**: map `identification.regiva` → `VatRegime`.
- [ ] **FW-WH**: map `identification.tanirpf` → `WithholdingRate`.
- [ ] **FW-TI**: map `identification.esvies` → `taxInvestment` boolean.
- [ ] **FW-AC**: map `commercial.tipcli` → `Activity` (the read-path inverse of `resolveTipcli`).
- [ ] **FW-ADD**: full reconstruction of `CustomerAddress` (currently `null` on read).
- [ ] **FW-CON**: full reconstruction of `CustomerContact` (currently `null` on read).
- [ ] **FW-NOT**: map `othersFields.obs` → `Customer.notes()`.
- [ ] **FW-CUR**: map `CODDIV` → `Currency` (already documented in `odd/tasks/customer-currency.md` — reference it from here).

## Acceptance criteria

- All Javadoc blocks ≤ 1 line (or 1 paragraph for class header).
- No "future work" prose in any Javadoc.
- No examples, no tables, no ADR cross-refs in Javadoc.
- All code unchanged — diff is docs-only.
- Compile + tests pass.
- The "Future work" items above are the canonical list (move them to
  per-task `customer-*.md` files as they get worked on).

## Applicable checks (per AGENTS.md §9)

```bash
./mvnw -pl customer -am compile          # must pass
./mvnw -pl customer test                  # existing tests still pass
```

## Constraints

- This is a docs-only refactor; the public surface (method signatures,
  field semantics, throws clauses) MUST be preserved verbatim.
- Do not introduce new tests in this task; tests covering the helper
  branches (resolveVatNumber, resolveCif, etc.) are a separate scope.
- Do not commit; the user owns every mutation.

## Progress

- 2026-10-03: task file created; writer not yet launched.

## Verification evidence

(to be filled by the executor)

## Suggested work-unit commit message (user executes)

```
docs(customer): trim CustomerEntityMapper Javadoc to strict minimum

- 0-line Javadoc on package-private helpers
- 1-line Javadoc on public surface
- Tables, examples, ADR cross-refs and future-work rosters moved out
  (ADRs stay in docs/architecture/adr/, future-work lives in
  odd/tasks/customer-entity-mapper-javadoc-lean.md)
```

## Next step

Launch the writer sub-agent with the rules above.

## Relevant files

- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapper.java` — the file under refactor.
- `odd/tasks/customer-entity-mapper-javadoc-lean.md` — this file.
- `docs/architecture/adr/ADR-009-politica-truncado-campos-sync-erp.md` — destination for the rationale that previously lived in the caps block.