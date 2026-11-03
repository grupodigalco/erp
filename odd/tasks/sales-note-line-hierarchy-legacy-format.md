---
id: sales-note-line-hierarchy-legacy-format
module: sales
title: "Rehydrate the sales note line hierarchy from the legacy SKU-reference format"
status: in_progress
updated: 2026-11-03
rf: RF-7
---

# Rehydrate the sales note line hierarchy from the legacy SKU-reference format

## Goal

Read the hierarchy of the sales note lines of **historical Wingest albaranes**,
whose rows predate the JSON envelope, and rehydrate it with the same Strategy
shape already used for the modern format.

## Problem

The modern format stores the hierarchy in `COMENTAR` as a JSON envelope
(`sales-note-line-hierarchy-persistence`). Historical rows have no JSON: the
hierarchy was expressed by referencing the **article code** (`CODART`) of the
parent line.

| Row | Legacy `COMENTAR` | Meaning |
|---|---|---|
| standalone line | empty, or no match against any `CODART` | no hierarchy |
| parent line | empty, or its **own** `CODART` | the parent of the lines that point at it |
| child line | the `CODART` of an **earlier** line | a child of that line |

A child points at its parent by SKU, so the parent has to be found by scanning
the lines that come before it. That is cross-line work, while the modern
format is resolved line by line — hence two strategies behind one selector.

## Scope

### In scope

- `LineHierarchyRehydrationStrategy` — the internal interface.
- `ModernJsonLineHierarchyStrategy` — the modern format, line by line.
- `LegacySkuReferenceLineHierarchyStrategy` — the legacy format, by SKU.
- `LineHierarchyRehydrationResolver` — the selector.
- The facade maps a **list** of entities to a list of domain lines, so the
  strategies can see the whole albarán.

### Out of scope

- The **write path** is not modified: it always writes the modern envelope.
- The **domain** is not modified.
- The legacy format is read-only support: an albarán read in the legacy format
  and written back is upgraded to the modern format.

## Design

### The interface

```java
public interface LineHierarchyRehydrationStrategy {
    List<LineHierarchy> resolve(List<SalesNoteLineEntity> entities);
}
```

The returned list is **index-aligned** with the input list: same size, same
order. The strategy never throws (ADR-007 §3.7).

### The selector

`LineHierarchyRehydrationResolver.select(...)`:

- at least one line carries an **envelope** → `ModernJsonLineHierarchyStrategy`;
- no line carries an envelope → `LegacySkuReferenceLineHierarchyStrategy`.

The decision is taken for the whole albarán, not line by line.

An envelope is recognised by its **contract**, not by being any JSON object:
`LineCommentCodec.carriesEnvelope(raw)` requires a JSON object that carries the
`role` field, which the writer always emits. A legacy row whose comment
happens to be a JSON object without that field is legacy content, and it must
not flip the format of the whole albarán — that would silently destroy the
legacy hierarchy of the other lines.

### The modern strategy

Per line: decode `COMENTAR`, build the metadata, normalise it with
`LineHierarchyMetadata.coherent(metadata, lineNumber)` and build the
`LineHierarchy` with the ADR-007 bypass constructors. A line without a
decodable envelope is `STANDALONE`.

### The legacy strategy

Two passes over the lines, in `NUMLIN` order:

**First pass (forward).** A registry maps the `CODART` of every line already
processed to its position and its line number. For each line:

- its `COMENTAR` (trimmed) matches the `CODART` of an **earlier** line → the
  line is a child: role `WORKSHOP_EXTENSION`, parent = that earlier line;
- otherwise → role `STANDALONE`.

The line's own `CODART` is registered **after** the line is processed, so a
line whose `COMENTAR` holds its own `CODART` never points at itself.

**Second pass.** Every line that was pointed at becomes a `PACK_HEADER`; a
container has no parent.

The `LineHierarchy` is built through the same normalisation as the modern
strategy, so a legacy child whose parent has no line number degrades to
`STANDALONE` instead of pointing at nothing.

### Matching rules

| Rule | Value |
|---|---|
| comparison | trimmed **equality** between `COMENTAR` and `CODART` |
| case sensitivity | case sensitive |
| duplicate `CODART` | the **first** occurrence wins |
| match against a later line | no match — the registry only holds earlier lines |

## Tasks

- [x] T1 — the interface, the two strategies, the shared hierarchy factory
- [x] T2 — the selector
- [x] T3 — the facade maps a list of entities to a list of domain lines
- [x] T4 — unit tests for both strategies and the selector

## Route

| Task | Route | Trigger |
|---|---|---|
| T1-T4 | delegated direct | writer trigger: 4 new production files + 1 modified facade |

## Verification

- `./mvnw -pl sales test` — unit and slice tests of the `sales` module.
- `./mvnw -pl sales verify` — integration tests (Testcontainers, needs Docker).

## Progress

Implementation complete. The domain was not touched and the write path was not
modified.

| Task | Route | Evidence |
|---|---|---|
| T1 — interface, strategies, shared factory | delegated direct | `LineHierarchyRehydrationStrategy`, `LineHierarchyFactory`, `ModernJsonLineHierarchyStrategy`, `LegacySkuReferenceLineHierarchyStrategy` |
| T2 — the selector | delegated direct | `LineHierarchyRehydrationResolver` |
| T3 — the facade maps a list | delegated direct | `SalesNoteLineEntityMapper.toDomain(List, …)` |
| T4 — tests | delegated direct | 19 tests across three new test classes + the facade-level group |

The writer worked in TDD: RED was observed before the production code. An
independent verifier then found **no blocker and no major**, plus seven MINOR
findings. A single correction round fixed the four worth fixing:

- a null item group NPE'd in the read path (pre-existing, but the new code
  null-guarded it everywhere else) — now guarded once inside
  `SalesNoteLineItemMapper`;
- an arbitrary JSON object flipped the whole albarán to the modern strategy
  and destroyed the legacy hierarchy — the selector now recognises an
  **envelope** by its `role` field;
- the `NUMLIN` extraction was duplicated in both strategies — it now lives only
  in `SalesNoteLineIdentificationMapper.toDomainLineNumber`;
- the test that claimed to cover the null-parent degradation never reached that
  path — rewritten, and the case that does reach it was added.

Two MINORs were consciously left: `Optional` used as a parameter type
(cosmetic, no behavioural gain) and the triple JSON parse per line (the
strategy interface is fixed by the design and the read path has no production
caller yet).

## Verification

- `./mvnw -pl sales test` — **624 tests, 0 failures, 0 errors, BUILD SUCCESS**
  (observed independently by the orchestrator after the correction round).
- `ApplicationLayerDependencyTest` — 6/6 green.
- `git status --short -- .../domain/**` — empty: the domain is untouched.
- `./mvnw -pl sales verify` — **not run** (needs Docker). No `*IT` asserts on
  `COMENTAR`, so the integration layer is expected to be unaffected, but the
  behaviour against a real SQL Server was not observed.

## Next step

Committed as `feat(sales): rehydrate the line hierarchy from the legacy SKU-reference format`.

## Open questions

- **The read path has no production caller yet.** `SalesNoteLineEntityMapper.toDomain(...)`
  is currently used only by tests: the gateway exposes `findNoteStatus`
  (billing status), `create` and `update`, and none of them maps the lines
  back to the domain. The strategies are therefore infrastructure prepared
  for the read use case (billing, structured printing) that is still to be
  built. The facade now offers the list-based mapping that use case needs.
- **A legacy parent rehydrates as a `PACK_HEADER` that carries its own
  amount.** The domain forbids that combination
  (`SalesNote.requirePackHeaderTotals`: *"a pack header must have a zero line
  total"*), but the read path is relaxed and does not validate, so the line is
  rehydrated anyway. A consumer that rebuilds a *validated* aggregate from
  rehydrated lines would reject it.
- **A nested legacy hierarchy loses the intermediate link.** A line that is
  both a child and a parent becomes a `PACK_HEADER` (a container has no
  parent), so the tree flattens. The legacy format is documented as two
  levels, so this is an accepted limitation rather than a defect.
- **The legacy format does not say what `COMENTAR` holds for the customs
  heading.** This is now moot: the product decision is that Datom is the only
  source of truth for the heading, so it is **no longer persisted in either
  direction** and `COMENTAR` carries the hierarchy exclusively. A legacy
  `COMENTAR` holding an article code such as `"ART-001"` is therefore read as
  a SKU reference and never as a customs heading — the false heading that the
  old extraction produced is gone.
- The physical DDL of `albfacli` is still unverified (ADR-029 §3.3).
