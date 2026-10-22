---
id: javadoc-package-info-cleanup
module: docs
title: "Eliminar todo el Javadoc y los package-info.java del proyecto"
status: draft
updated: 2026-10-04
rf: none
---

# Feature: javadoc-package-info-cleanup

## Objective

Strip ALL `/** ... */` Javadoc and delete every `package-info.java` from the
entire project. Tighten AGENTS.md's code-convention rule to match. Functional
behavior MUST NOT change — this is a docs-only refactor.

## Problem

- 92 `package-info.java` files spread across every package (including stub
  modules `provider/`, `catalog/`, `sales/`, `purchasing/` which have only the
  package-info file per sub-package).
- ~347 Javadoc blocks across the 308 `.java` files of the project (210 in
  `shared/`, 134 in `customer/`, 3 in `app/`, 0 in the stub modules).
- AGENTS.md §3 has a "Lean comments" rule added in working tree (uncommitted)
  that is too lenient: it allows 1-line Javadoc on `public` surface and
  1-paragraph class header. The user wants tighter.
- 67 files carry inline `//` comments; some restate the code, some explain a
  non-obvious "why" that the code does not express.

The user said: *"el propio código debe ser entendible por cualquier
programación, comentarios los justos"* and *"se crearon ficheros
`package-info.java` por todos los paquetes, pero me parece excesivos"*.

## Style rules (the contract for this refactor)

| Surface | Action |
|---|---|
| `/** ... */` Javadoc, any surface | REMOVE — all of it. |
| `package-info.java` | DELETE the file. |
| `//` section markers (`// --- X ---`) | REMOVE. |
| `//` restating what the code obviously does | REMOVE. |
| `//` explaining a non-obvious "why" (workaround, external constraint, business invariant the code does not express) | KEEP. |
| `@Tag`, `@Operation`, `@ApiResponse`, `@Schema`, `@SecurityRequirement`, etc. (Swagger/OpenAPI annotations) | KEEP — they are not comments, they are the API contract per AGENTS.md §4. |
| License/copyright headers | KEEP — none in this codebase; if one is found, keep it. |

When in doubt on a `//` comment: if the comment would disappear tomorrow and
no reader would be surprised by the code, remove it. If the comment captures a
*decision* or *constraint* not visible from the code, keep it.

## Scope

ALL `.java` files in:
- `app/`
- `shared/`
- `customer/`
- `provider/`
- `catalog/`
- `sales/`
- `purchasing/`

Plus AGENTS.md §3 update. README.md needs no change (it does not mention
Javadoc or `package-info` explicitly; Swagger is its API-contract story).

## Task checklist (TDD mode: STANDARD — no new tests; lossy-free refactor)

- [ ] **JPC-1**: `shared/` — remove all Javadoc + delete all `package-info.java`.
  Verify: `./mvnw -pl shared -am compile` and `./mvnw -pl shared -am test`.
- [ ] **JPC-2**: `customer/` — remove all Javadoc + delete all `package-info.java`.
  Verify: `./mvnw -pl customer -am compile` and `./mvnw -pl customer -am test`.
- [ ] **JPC-3**: `app/` — remove all Javadoc + delete all `package-info.java`.
  Verify: `./mvnw -pl app -am compile` and `./mvnw -pl app -am test`.
- [ ] **JPC-4**: `provider/`, `catalog/`, `sales/`, `purchasing/` — delete all
  `package-info.java` (these modules have no Javadoc, only stub package-infos).
  Verify: `./mvnw -pl provider,catalog,sales,purchasing -am compile`.
- [ ] **JPC-5**: AGENTS.md §3 — replace the current "Lean comments" line with
  the stricter rule (see below).
- [ ] **JPC-6**: full `./mvnw verify` passes (incl. integration tests with
  Testcontainers). If `verify` is impractical in this environment, run
  `./mvnw -pl customer -am verify` at minimum.

## New AGENTS.md §3 rule (replaces the current "Lean comments" line)

> **No Javadoc.** Class header, fields, methods, public surface — none of it.
> Code must be self-documenting through naming and tests. Inline `//` comments
> only when they explain a non-obvious *why* (workaround, external
> constraint, business invariant the code does not express). Swagger/OpenAPI
> annotations on controllers/DTOs (§4) are the public API contract and stay.

## Acceptance criteria

- 0 Javadoc blocks (`/** ... */`) in any `.java` file under `app/`, `shared/`,
  `customer/`, `provider/`, `catalog/`, `sales/`, `purchasing/`.
- 0 `package-info.java` files in the project.
- Inline `//` comments either removed or genuinely explaining "why".
- AGENTS.md §3 has the stricter rule (no Javadoc).
- Functional behavior unchanged: compile + tests pass; diff is docs-only.
- No Swagger/OpenAPI annotations removed.

## Applicable checks (per AGENTS.md §9)

```bash
./mvnw -pl <module> -am compile
./mvnw -pl <module> -am test
./mvnw -pl customer -am verify          # most thorough single-module check
./mvnw verify                          # full pipeline (Testcontainers)
```

## Constraints

- DO NOT modify any `@Tag`, `@Operation`, `@ApiResponse`, `@Schema`,
  `@SecurityRequirement`, or similar Swagger/OpenAPI annotations — they are
  not comments, they are the contract.
- DO NOT change any code logic, method signatures, throws clauses, or
  behavior. The diff must be docs-only (comments, `package-info.java`).
- DO NOT commit. User owns every mutation.
- DO NOT touch `pom.xml`, `README.md`, `docs/**`, `openspec/**`, `odd/**`
  except this file.
- DO NOT add new tests; tests already exist.
- DO NOT use the agent's own commit; report per-module diffs and let the
  user commit with their preferred strategy.

## Progress

- 2026-10-04: umbrella task created; writers not yet launched.

## Verification evidence

(to be filled by executor)

## Suggested work-unit commit messages (user executes)

```
chore(shared): strip Javadoc + package-info
chore(customer): strip Javadoc + package-info
chore(app): strip Javadoc + package-info
chore(provider,catalog,sales,purchasing): strip package-info (stub modules)
docs(agents): tighten §3 code conventions — no Javadoc
```

## Next step

Launch the bounded writer sub-agents, one per module family, with the rules
above and the per-task checklist.

## Relevant files

- `odd/tasks/javadoc-package-info-cleanup.md` — this file (umbrella).
- `odd/tasks/customer-entity-mapper-javadoc-lean.md` — historical per-file
  task now subsumed by this umbrella.
- `app/`, `shared/`, `customer/`, `provider/`, `catalog/`, `sales/`,
  `purchasing/` — source modules affected.
- `AGENTS.md` §3 — destination of the tightened rule.