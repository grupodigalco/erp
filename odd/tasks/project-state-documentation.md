---
id: project-state-documentation
module: docs
title: "Reescribir el Estado del README, AGENTS §9 y el índice de ODD"
status: closed
updated: 2026-10-22
rf: none
---

# Feature: project-state-documentation

## Objective

Make the project's current state legible from the repository root: rewrite the
README `## Estado` section around verified facts, replace the dead SDD flow in
`AGENTS.md` §9 with the canonical ODD flow, and publish an index of the ODD
feature documents so an active change can be found without scanning 44 files.

## Problem

The repository carries three generations of specification tooling (OpenSpec →
SDD/engram → ODD) and no single document says which one is canonical or where
each generation's artifacts live. Three concrete symptoms:

- `README.md` `## Estado` states five claims that are false or stale against the
  code: 163 mapped fields (actually 59 `@Column`), 198 tests (a pre-Testcontainers
  H2 figure; ~1.479 declared test methods today), RF-5 pending (it is implemented
  end-to-end in `provider/`), postal-code lookup described as an exact→prefix→country
  cascade (ADR-016 replaced it with containment + per-country fallback), and a
  link to `openspec/customer_dto_to_domain/archive-report.md` — a path that never
  existed in any commit.
- `AGENTS.md` §9 still prescribes `/sdd-new` + `/sdd-continue` with engram as the
  artifact store. That flow ended 2026-09-18. The project skill registry contains
  no `sdd-*` skill and the OpenSpec CLI is invoked nowhere. The router points at a
  dead workflow, which is the root cause of the owner's confusion.
- `odd/tasks/` holds 44 feature documents with no index, no frontmatter, and an
  explicit status marker in only a handful of headers, so "what is in flight"
  cannot be answered from the repository.

## Why

The owner is the sole maintainer and lost track of which toolchain was live. An
orientation document that states the functional state (RF by RF) and the
documentation layout (per toolchain, with a canonical answer) removes the
guesswork. The README is the first document anyone — human or agent — reads.

## Scope

- `README.md` — rewrite `## Estado` only. No other section is touched.
- `AGENTS.md` — replace the §9 "Substantial changes" block. No other section is
  touched.
- `odd/README.md` — new index of `odd/tasks/*.md`.

Out of scope: moving or restructuring `openspec/` or `docs/sdd-archive-*.md`
(they are history; a migration is a separate change), and adding frontmatter to
the existing feature documents.

## Constraints

- Documentation-only change. No production code, no test run required.
- Every functional claim in the rewritten section must be verifiable from the
  repository, or explicitly qualified as a static count.
- Spanish for narrative, English for identifiers, tables and artifact names —
  matching the current README voice.
- `AGENTS.md` is a router (§8.1) and must keep its existing structure; only the
  workflow pointer changes.

## Tasks

- [x] **T1** — Verify every `README.md` `## Estado` claim against source
  (entity mapping, test counts, RF-5 implementation, postal-code strategy,
  archive-report path).
- [x] **T2** — Rewrite `README.md` `## Estado`: RF-by-RF functional table +
  a "Dónde vive la documentación de cada cambio" table naming ODD as canonical.
- [x] **T3** — Replace the `AGENTS.md` §9 SDD block with the ODD flow and mark
  SDD/OpenSpec as historical.
- [x] **T4** — Publish `odd/README.md` index over the feature documents.
- [x] **T5** — Read back all three files and confirm no dangling internal link
  remains in the rewritten section.

## Authorized scope

- `README.md`
- `AGENTS.md`
- `odd/README.md`
- `odd/tasks/project-state-documentation.md` (this file)

## Acceptance criteria

1. `README.md` `## Estado` contains no claim contradicted by the repository.
2. The link to the RF-4 archive report resolves to an existing file.
3. `README.md` names exactly one canonical workflow for new work.
4. `AGENTS.md` §9 no longer prescribes `/sdd-new` or `/sdd-continue`.
5. `odd/README.md` lists every file in `odd/tasks/` exactly once.

## Applicable checks

- No build. Documentation-only change: structural readback of the three files
  plus a link-existence check for every relative link introduced.
- `git diff --stat` to confirm no file outside the authorized scope changed.

## Progress

- **T1** — verified. 59 mapped `@Column` across 7 entity classes (163 is the
  `clientes` table width); 181 test files / ~1.479 declared test methods;
  RF-5 implemented in `provider/`; ADR-016 replaced the cascade; the archive
  report lives at `docs/sdd-archive-customer_dto_to_domain.md`.
- **T2** — done (route: inline). Section rewritten around the RF table and the
  per-toolchain documentation table.
- **T3** — done (route: inline). §9 now points at ODD; SDD and OpenSpec are
  marked historical.
- **T4** — done (route: delegated). Authored by a bounded writer over 45 feature
  documents — 44 tracked plus this one, still untracked. Five group tables,
  status distribution: 14 `Cerrado`, 14 `En curso`, 11 `Borrador`, 5 `—`,
  1 `Diferido`. The writer reported an honest `—` for the five documents with
  no explicit status marker rather than inferring closure.
- **T5** — done. Every relative link introduced by the rewrite resolves:
  `docs/sdd-archive-customer_dto_to_domain.md`, `odd/README.md`, `odd/tasks/`.
  `AGENTS.md` no longer contains `/sdd-new` or `/sdd-continue`; the only
  remaining `openspec` mention is the deliberate historical note.

## Routes and trigger evidence

| Task | Route | Trigger |
|---|---|---|
| T1 | Delegated (read-only explorer) | Mapping trigger — verifying five claims across ~10 code and doc locations exceeded the inline batch budget |
| T2 | Inline | Mechanical edit of one already-understood file, no unresolved design decision |
| T3 | Inline | Mechanical edit of one already-understood file |
| T4 | Delegated (bounded writer) | Preparation trigger — reading 45 feature documents to derive the index would have filled the parent context |
| T5 | Inline | One parallel batch of link and status checks |

## Verification

- `git status --porcelain` → `M AGENTS.md`, `M README.md`, `?? odd/README.md`,
  `?? odd/tasks/project-state-documentation.md`. No file outside the authorized
  scope changed.
- `git diff --stat` → `AGENTS.md | 17 +++++-----`, `README.md | 55 +++++-----`.
- No build run: documentation-only change with no production code touched.

## Next step

Commit authorization is pending. On approval, commit as
`docs: rewrite project state in README, AGENTS §9 and odd index`.
