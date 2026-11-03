---
id: sales-note-line-hierarchy-persistence
module: sales
title: "Persist and rehydrate the sales note line hierarchy in Wingest (albfacli.COMENTAR)"
status: in_progress
updated: 2026-11-03
rf: RF-7
---

# Persist and rehydrate the sales note line hierarchy in Wingest

## Goal

Make the hierarchical structure of the sales note lines survive the round trip
through Wingest, so that billing and structured printing can rebuild the exact
tree instead of a flat list:

- `STANDALONE` -> `WARRANTY_EXTENSION` / `WORKSHOP_EXTENSION`
- `PACK_HEADER` -> `PACK_COMPONENT`
- `PACK_COMPONENT` -> extension

The hierarchy travels in the `albfacli.COMENTAR` column as a compact JSON
envelope. The domain is untouched: it never learns that `COMENTAR` or JSON
exist.

## Problem

`LineHierarchy` is validated in the domain but **dropped at write time**:

- `SalesNoteLineIdentificationMapper.toDomainHierarchy` hardcodes
  `LineRole.STANDALONE` with an empty parent ("the line table does not store
  the role of the line nor its parent").
- No mapper writes the role, the parent or the main-component flag: the 35
  mapped `albfacli` columns carry no line-type flag and no parent reference.
- The read path therefore rehydrates every line as a standalone one. The
  hierarchy is **not round-trippable**.

`COMENTAR` was the customs slot: the Intrastat heading travelled there as free
text (`SalesNoteLineItemMapper.intrastatCode`). Writing JSON into that column
naively would have destroyed the heading, so the envelope originally carried it
as a structured field. The product decision closed that door: **Datom is the
only source of truth for the heading**, and sales notes never travel from
Wingest back to Datom, so the heading does not have to be synchronised against
Wingest at all. It is no longer persisted in either direction, and `COMENTAR`
belongs exclusively to the hierarchy.

## Why

- Billing and structured printing need the tree, not the flat list.
- `odd/tasks/intrastat-code-phase3-real-column.md` (Q2) already flags
  `albfacli.COMENTAR` as an overloaded free-text slot: a short text such as
  `"PEDIDO 12"` currently normalises to an accepted customs heading. A
  structured envelope removes that exposure for every row written from now on.

## Scope

### In scope

- `LineHierarchyMetadata` — immutable record holding the hierarchy metadata.
- A compact JSON envelope written into `COMENTAR`, carrying the hierarchy
  metadata and nothing else.
- A codec that encodes the envelope and decodes it defensively.
- Write path: `COMENTAR` receives the envelope.
- Read path: the real `LineHierarchy` is rehydrated, with a safe `STANDALONE`
  fallback for legacy and malformed rows.
- Round-trip unit tests.
- The removal of the customs heading from the column: the heading is no
  longer persisted in either direction.

### Out of scope

- The domain (`sales/domain`) is **not** modified.
- No new Wingest column is required, and none is mapped.
- The physical DDL of `albfacli` is still unverified (ADR-029 §3.3): the
  envelope relies on `COMENTAR` being `varchar(MAX)`, which is what the JPA
  mapping declares.

## Design

### The envelope

`COMENTAR` holds one compact JSON object:

```json
{"role":"PACK_COMPONENT","parentLineNumber":1,"mainComponent":true}
```

| Field | Type | Meaning |
|---|---|---|
| `role` | string | `LineRole` name |
| `parentLineNumber` | number \| null | number of the parent line |
| `mainComponent` | boolean | main component of its pack |

**`COMENTAR` carries the hierarchy and nothing else.** The customs heading was
originally planned to travel inside the envelope, but the product decision is
that **Datom is the only source of truth for the heading**: sales notes never
travel from Wingest back to Datom, so the heading does not have to be
synchronised against Wingest at all. `albfacli` has no other customs column,
so the heading is simply **not persisted** — it arrives from Datom, lives in
the domain (`SalesNoteLine.intrastatCode()`), and is dropped at the
persistence boundary.

That also removes the whole class of collisions the column had: a short free
text such as `"PEDIDO 12"` used to normalise to an accepted customs heading
(see `odd/tasks/intrastat-code-phase3-real-column.md`, Q2), and the legacy
format overloads the same column with a SKU reference.

**The column only carries the envelope when the line carries information.** A
standalone line with no parent and no main flag keeps the empty text it had
before this change, so the legacy Wingest screen and the printed delivery note
are not flooded with JSON on every ordinary line. The read path maps an empty
column to `STANDALONE`, so the round trip is unaffected.

### One coherence implementation, both paths

`LineHierarchyMetadata.coherent(metadata, lineNumber)` is the single owner of
the hierarchy rules, used by the write path and by the read path:

- a container role (`STANDALONE`, `PACK_HEADER`) has no parent and no main flag;
- a child role (`PACK_COMPONENT`, `WORKSHOP_EXTENSION`, `WARRANTY_EXTENSION`)
  always has a parent, and that parent is strictly lower than the line number;
- the main-component flag belongs to a `PACK_COMPONENT` only;
- a broken combination degrades to `STANDALONE` instead of failing.

Applying it on both sides is what guarantees that the bridge never persists a
hierarchy it would refuse to rehydrate.

### Roles and their persistence

| Role | `COMENTAR` | Wingest effect |
|---|---|---|
| `STANDALONE` | envelope, no parent | ordinary line |
| `PACK_HEADER` | envelope, no parent | zero-amount container line |
| `PACK_COMPONENT` | envelope, parent number | component of a pack |
| `WORKSHOP_EXTENSION` | envelope, parent number | extension of a line |
| `WARRANTY_EXTENSION` | envelope, parent number | extension of a line |

`NUMLIN` keeps the declared line number (the reconciliation key of ADR-029);
`IDLINEA` keeps its reserved counter block. Neither changes.

### Read fallback (ADR-007 §3.7)

The read path never throws on a malformed column:

| `COMENTAR` content | Hierarchy |
|---|---|
| valid envelope | rehydrated from the envelope |
| JSON object without a known role | `STANDALONE` |
| legacy free text (not JSON) | `STANDALONE` |
| null / blank / malformed | `STANDALONE` |

The customs heading is **not** among them: it is not in the column, so a
rehydrated line always carries an absent heading.

A payload that breaks the role/parent pairing (a container with a parent, a
child without one, a main-component flag outside a pack component) is
**normalised**, not rejected: the read path stays relaxed, as ADR-007 §3.7
requires.

### Layers

| Type | Package | Role |
|---|---|---|
| `LineHierarchyMetadata` | `...wingest.metadata` | the hierarchy metadata |
| `LineCommentPayload` | `...wingest.metadata` | the whole `COMENTAR` document |
| `LineCommentCodec` | `...wingest.metadata` | encode / decode |

The metadata types live in the infrastructure layer because they are a
persistence concern: the domain must not know that `COMENTAR` or JSON exist.

## Tasks

- [x] T1 — `LineHierarchyMetadata`, `LineCommentPayload`, `LineCommentCodec`
- [x] T2 — write path: `COMENTAR` receives the envelope
- [x] T3 — read path: real `LineHierarchy` rehydration with the safe fallback
- [x] T4 — round-trip unit tests (STANDALONE, PACK_HEADER, PACK_COMPONENT with
      and without main component, extension) and legacy-fallback tests

## Route

| Task | Route | Trigger |
|---|---|---|
| T1-T4 | delegated direct | writer trigger: 3 new production files + 2 modified mappers |

## Verification

- `./mvnw -pl sales test` — unit and slice tests of the `sales` module.
- `./mvnw -pl sales verify` — integration tests (Testcontainers, needs Docker).

## Progress

Implementation complete. The domain was not touched.

| Task | Route | Evidence |
|---|---|---|
| T1 — metadata + codec | delegated direct | `LineHierarchyMetadata`, `LineCommentPayload`, `LineCommentCodec` |
| T2 — write path | delegated direct | `SalesNoteLineItemMapper.toEntity` writes the envelope |
| T3 — read path | delegated direct | `SalesNoteLineEntityMapper.toDomainHierarchy` rehydrates the real hierarchy |
| T4 — tests | delegated direct | `LineCommentCodecTest` (15), `LineHierarchyRoundTripTest` (23) |

The writer worked in TDD: RED was observed before the production code (compile
failure for the missing classes, then a mutation check that renamed a JSON
field and observed 6 failures). An independent verifier then found three MAJOR
findings — a self-parent surviving the read path, a write path that did not
normalise, and an untested bypass write path — plus four MINOR ones. A single
correction round fixed all of them, sharing the coherence rules through
`LineHierarchyMetadata.coherent` and adding the information-free empty column.

## Verification

- `./mvnw -pl sales test` — **627 tests, 0 failures, 0 errors, BUILD SUCCESS**
  (observed independently by the orchestrator after the decoupling).
- `ApplicationLayerDependencyTest` — 6/6 green: the `application` layer still
  references no `infrastructure` package.
- `git status --short -- sales/src/main/java/**/domain/**` — empty: the domain
  is untouched.
- `./mvnw -pl sales verify` — **not run** (needs Docker). No `*IT` asserts on
  `COMENTAR`, so the integration layer is expected to be unaffected, but the
  behaviour against a real SQL Server was not observed.

### The real commercial figures are unaffected

The pricing mapper was not touched. The new `RealCommercialFigures` group
pins what each line stores in Wingest:

| Case | `PREVEN` | `PRECOS` | `SUBTOT` / `NETO` | `TANDTO` |
|---|---|---|---|---|
| price `100,00`, cost `60,00`, qty `2`, 10 % discount | `100.000000` | `60.000000` | `180.000000` | `10.00` |
| gift article, price and cost `0,00`, qty `1` | `0.000000` | `0.000000` | `0.000000` | `0.00` |
| price `100,00`, qty `2`, fixed discount `12,50` | `100.000000` | — | `187.500000` | `0.00` |

Two known fidelity limits, both pinned by the tests:

- a percentage cascade is written as its **effective** percentage, so a
  `10 % + 5 %` cascade comes back as a single step of `14.50`;
- a **fixed-amount** discount has no percentage, so it is written as `0.00`
  and comes back as no discount. The real line total (`187.50`) is preserved.

## Next step

Committed as `feat(sales): persist the sales note line hierarchy in the COMENTAR envelope`.

## Open questions

- The envelope replaces a human-readable free text in the `COMENTAR` column, so
  the legacy Wingest screen shows JSON for the lines that carry a hierarchy.
  Ordinary lines keep the empty column.
- The legacy free-text rows keep their ambiguous reading until they are
  rewritten by the bridge.
- The physical DDL of `albfacli.COMENTAR` is still unverified (ADR-029 §3.3).
  The envelope is ~75 characters at most; the column is declared `varchar(MAX)`. A
  narrower real column would raise a loud SQL Server truncation error rather
  than lose data, but it is worth confirming before this ships.
- **The narrowing of the `COMENTAR` contract deserves an ADR.** AGENTS.md §7
  requires one for a relevant architectural decision that is not in an ADR:
  the column now carries the hierarchy exclusively, and the customs heading is
  no longer persisted anywhere in Wingest.
