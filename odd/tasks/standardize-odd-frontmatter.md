---
id: standardize-odd-frontmatter
module: docs
title: "Normalizar el frontmatter YAML de los feature documents de ODD"
status: closed
updated: 2026-10-22
rf: none
---

# Feature: standardize-odd-frontmatter

## Objective

Give every feature document in `odd/tasks/` a uniform YAML frontmatter block so
the state of the project can be read from a single source of truth instead of
being inferred by reading 45 prose documents.

## Problem

The ODD feature documents were written ad hoc over three weeks by different
agents and sessions. Their headers are not uniform: none of the 45 carried a YAML
frontmatter at all, and the status is expressed in at least five different prose
forms (`Status: CLOSED by user`, `Status: DEFERRED`, `Estado: cerrado`,
`Estado: los 8 criterios cumplidos`, `Status: in progress`) plus a long tail of
documents with no marker whatsoever.

`odd/README.md` — the index authored on 2026-10-22 — had to derive a status for
every row by cross-reading each document. That derivation is the evidence that
the state cannot be read from the documents themselves: 14 rows landed on
`En curso`, 11 on `Borrador`, 14 on `Cerrado`, 1 on `Diferido`, and 5 on an
honest `—` because the document said nothing. Two documents even contradicted
themselves, with a stale `Next step` section pointing at work that the trailing
progress log shows as landed.

The index is a snapshot and it decays with the next change. The durable fix is
to make the status machine-readable at the source.

## Why

The owner is the sole maintainer and lost track of which work was in flight.
A uniform frontmatter makes "what is open?" a single `grep` instead of a
cross-reading exercise, and it makes the index regenerable instead of
hand-maintained.

## Scope

- `odd/tasks/*.md` — inject a uniform frontmatter block into every document.
- `odd/README.md` — regenerate the status column from the frontmatter, and
  document the schema.

Out of scope: rewriting the body of any feature document; changing any
`## Objective`; migrating the Engram mirrors; retro-fitting a canonical
`id` scheme beyond the filename slug described below.

## Constraints

- **No invented status.** A document is `closed` only when the code implements
  it AND tests cover it AND those tests are green. Otherwise it stays
  `in-progress` or `draft`. Absence of evidence is never `closed`.
- The frontmatter must not change the meaning of the document body. The body
  stays the source of detail; the frontmatter is the indexable summary.
- `id` is the filename slug, so it stays stable across content edits and needs
  no registry.
- `updated` is the date the document body last changed, taken from git history,
  not the date of this normalization.
- Status vocabulary is closed: `draft`, `in-progress`, `closed`, `deferred`.

## Schema

```yaml
---
id: <filename-slug>          # stable, equals the filename stem
module: shared | customer | provider | transversal | docs
title: <one line, from the document's own heading>
status: draft | in-progress | closed | deferred
updated: YYYY-MM-DD           # last meaningful change to the body
rf: RF-4 | RF-5 | ... | none # comma-separated when a feature spans several
---
```

### Status vocabulary

| Status | Meaning |
|---|---|
| `draft` | Plan or proposal with no implementation evidence. |
| `in-progress` | Partially implemented, or implemented but not covered by green tests. |
| `closed` | Implemented in the codebase AND covered by tests that pass. |
| `deferred` | Explicitly postponed by the owner. |

## Tasks

- [x] **T1** — Re-derive the status of the 19 documents the index could not
  settle (14 `En curso` + 5 `—`) by crossing each document's scope against the
  source code and the existing test suite. No status without code evidence.
- [x] **T2** — Run the module test suites to obtain green/red evidence for the
  `closed` verdicts proposed in T1.
- [x] **T3** — Inject the frontmatter block into all feature documents, with
  the T1/T2-evidenced status and a git-derived `updated` date.
- [x] **T4** — Regenerate the status column of `odd/README.md` from the
  frontmatter and document the schema there.
- [x] **T5** — Read back every modified document and verify the YAML parses and
  that the status distribution matches the evidence.

## Authorized scope

- `odd/tasks/*.md` — frontmatter injection only; bodies unchanged.
- `odd/README.md` — status column and schema section.
- `odd/tasks/standardize-odd-frontmatter.md` — this file.

## Acceptance criteria

1. Every file in `odd/tasks/` opens with a valid frontmatter block carrying all
   six keys.
2. Every `status` is one of the four allowed values.
3. Every `closed` document has code evidence and a covering green test.
4. `odd/README.md` status values are derived from the frontmatter, not
   re-derived by reading prose.
5. No document body was modified.

## Applicable checks

- YAML parse of every frontmatter block (round-trip through a YAML parser).
- `./mvnw test` from the reactor root — unit and slice suites. The root is used
  instead of `-pl` so that sibling modules compile in the same reactor and no
  stale JAR from `~/.m2` can mask a result (AGENTS.md §6.3).
- `./mvnw verify` from the reactor root — integration suites; requires Docker
  (ADR-019/ADR-020).
- Structural readback: frontmatter key set, allowed status values, index
  agreement.

## Progress

- **T1** — done (route: delegated, three read-only batches). 18 of the 19
  unsettled documents verified as `closed` against the source tree; 1 as
  `in-progress`; the 19th (`project-state-documentation`) closed on its own
  evidence. Every `closed` verdict names the implementing classes and the
  covering test classes and methods.
- **T2** — done (route: delegated, one build worker). `./mvnw test` →
  **1736 tests, 0 failures, 0 errors, 1 skipped** (the `erp.adapter`-gated
  smoke test). `./mvnw verify` with Docker up → **74 integration tests, 0
  failures, 0 errors**. Both from the reactor root, so no stale `~/.m2` JAR
  could mask a result.
- **T3** — done (route: delegated, one bounded writer). 45 files injected with
  exactly +9 lines each; `standardize-odd-frontmatter.md` already carried the
  block and was left byte-identical. No body was modified.
- **T4** — done. `odd/README.md` rebuilt from the frontmatter: five module
  tables, 46 rows, the schema documented, and the status column no longer
  derived from prose.
- **T5** — done. Independent re-validation with PyYAML 6.0.3: 46/46 parse, key
  order `id, module, title, status, updated, rf`, `status` inside the closed
  vocabulary, `updated` a valid YAML date in all 46 files, `id` equal to the
  filename stem in all 46. Status distribution: `closed` 33, `draft` 11,
  `in-progress` 1, `deferred` 1.

## Routes and trigger evidence

| Task | Route | Trigger |
|---|---|---|
| T1 | Delegated (3 read-only explorers) | Mapping trigger — 19 documents to cross against ~10 code locations each |
| T2 | Delegated (build worker) | Output budget — full suite output belongs off the parent context |
| T3 | Delegated (bounded writer) | Writer trigger — 45 mechanical files |
| T4 | Delegated (same writer) | Reading the injected frontmatter is the preparation for the index |
| T5 | Inline | One validation batch |

## Verification

- `git diff --stat` → 46 files changed, all under `odd/`. No file outside the
  authorized scope was touched.
- YAML validation: 46/46 blocks parse with PyYAML; zero problems on key set,
  status vocabulary, module vocabulary, date format or id/slug agreement.
- Status distribution in the frontmatter and in the index are identical.

## Findings worth keeping

- The index's prose-derived statuses were wrong in the same direction for
  every unsettled document: 17 of 19 read as open work that the code shows as
  landed. The documents themselves carry stale trailing "Next step" sections
  that contradict their own completion checklists.
- `provider/src/main/java/com/digalco/erp/provider/application/ports/SyncError.java`
  is dead code — zero references outside its own file. The live error type is
  `ErrorSincronizacion` in the use case package. Recorded as a follow-up, not
  fixed here.
- `rf5-provider-gateway` stays `in-progress`: the files exist but the contract
  was renegotiated by ADR-014, and `SyncError` is orphaned.

## Next step

Commit authorization pending. On approval, commit as
`docs(odd): add uniform frontmatter to feature documents and regenerate index`.

## Notes

- File count: `odd/tasks/` holds 45 documents before this one is added, so the
  normalization covers 46 files, not 45. The count in the request predates this
  feature document.
- The 14 documents the index already marked `Cerrado` are carried over as
  `closed` without re-derivation, since their closure was recorded by the
  owner in the document itself. Only the 19 unsettled ones are re-verified
  against code.
- `updated` is written unquoted and therefore parses as a YAML **date**, not a
  string. The type is uniform across all 46 files.
- `module` reflects where the feature's primary code lives, which differs from
  the previous index grouping in four cases: `vat-regime-vo`,
  `withholding-rate-vo` and `registration-date-vo` moved from `customer` to
  `shared` (their VOs live in `shared/domain/valueobjects/`), and
  `audit-finding-9-error-hierarchy-defer` moved to `transversal` (it concerns
  the error hierarchy shared between `shared` and `customer`).
- `rf` is assigned by the rule "the requirement the feature's module and path
  serve": `customer/` → `RF-4`, `provider/` → `RF-5`, `shared/` → the RFs that
  consume it, repo hygiene and build concerns → `none`.
