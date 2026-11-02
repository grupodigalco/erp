---
id: intrastat-code-unification
module: transversal
title: "Unify the customs tariff-heading value object across catalog and sales"
status: closed
updated: 2026-11-02
rf: none
---

# Unify the customs tariff-heading value object across catalog and sales

## Goal

One business attribute — the customs tariff heading (*partida arancelaria*, Datom's
*Intrastat code*) — must have **one** value object, **one** name and **one** invariant
across the whole bridge. Today it has two disjoint classes with two different
invariants:

| Module | Class | Invariant | Lenient path | Accessor |
|---|---|---|---|---|
| `catalog` | `catalog.domain.valueobjects.IntrastatCode` | `'1'` / `'2'` / exactly 8 digits; `null`/`blank` → `'1'` | ❌ none | `value()` |
| `sales` | `sales.note.domain.valueobjects.TariffCode` | alphanumeric ≤ 12, sanitised; `null`/`blank` → throws | ✅ `find()` → `Optional` | `code()` |

The outcome: `shared/domain/valueobjects/fiscal/IntrastatCode.java` is the single owner
of the invariant; `catalog` and `sales` consume it; the JSON contract field is
`intrastatCode` in **both** modules; `TariffCode` is gone.

## Why

**1. It is the same business attribute, but the code models it twice.** The operator
resolves a generic product's `'2'` (*A revisar*) to the real 8-digit heading before
invoicing; the sales line carries the same heading the product carries. Two classes
means two invariants, two exception types and two sanitisation rules to keep in sync
when the rule changes.

**2. The two classes already disagree on the same input.** `catalog` accepts `null`
and turns it into `'1'`; `sales` rejects `null` with a 422. `catalog` accepts exactly
8 digits; `sales` accepts `"847130"` (6 digits) and `"8412A"`. A single payload
meaning is rejected by one module and accepted by the other.

**3. `catalog` has a latent read-path defect.** `ProductEntityMapper.java:62` builds
the VO through the **strict** factory on a column declared `length = 13`. A row that
holds anything other than `'1'`, `'2'` or 8 digits — a legacy row, a row padded with
spaces by a `char(13)` column — throws `InvalidIntrastatCodeException` on the read
path and surfaces as a 500. `sales` already solved the same problem with the lenient
`find(...)` path (`SalesNoteLineItemMapper.java:59-60`).

**4. The ≥ 2-consumer rule is met.** `AGENTS.md §2`, `ADR-005 §6` and the
`vo-construction` skill (§5, diagnostic #6) put a VO consumed by ≥ 2 business modules
in `shared/domain/valueobjects/`. Precedent: `odd/tasks/promote-atomic-vos-to-shared.md`
promoted `Exercise` out of `sales/note/domain/valueobjects/` into
`shared/domain/valueobjects/fiscal/`; `odd/tasks/extract-shared-cross-module-vos.md`
did the same for `Address` / `Contact` / `PaymentMethod`.

**5. The name is contested and the resolution is not a coin flip.** `IntrastatCode`
wins because (a) Datom's existing product contract already says `intrastatCode`;
(b) the sentinels `'1'` (*Sin aduana*) and `'2'` (*A revisar*) are Intrastat
statistics semantics, not generic tariff-heading semantics; (c) "tariff" is already
taken in this codebase with a different meaning — `TARCLI` is the customer
price-list percentage (`albfacca`, `clientes`), so `TariffCode` next to `TARCLI` is a
collision waiting to happen. The business term (*partida arancelaria*) survives in
the Spanish Swagger description aimed at Datom (ADR-024 §3).

## Problem — the invariant conflict this task must survive

The two modules do not accept the same set of values, so a single `create(...)`
cannot preserve both behaviours verbatim:

- `catalog` accepts **only** `'1'`, `'2'` and 8 digits. `"847130"` and `"8471"` are
  **invalid** for a product.
- `sales` accepts **any** alphanumeric ≤ 12. `"847130"`, `"8471"` and `"8412A"` are
  **valid** for a line.

This task unifies the **class, the name and the location** while keeping the accepted
set as the **union** of both, because the alternative — narrowing to the 8-digit
rule — is a contract change with Datom that is explicitly **out of scope** (Phase 3,
see below). The union is recorded in the ADR as *provisional*.

### Accepted set of the unified VO (Phase 1, provisional)

| Shape | Example | Catalog today | Sales today | Unified |
|---|---|---|---|---|
| Sentinel "no customs" | `"1"` | ✅ | ✅ | ✅ |
| Sentinel "to review" | `"2"` | ✅ | ✅ | ✅ |
| Standard 8-digit heading | `"12345678"` | ✅ | ✅ | ✅ |
| Legacy alphanumeric ≤ 12 with ≥ 1 digit | `"847130"`, `"8412A"` | ❌ | ✅ | ✅ **(widening for catalog)** |
| Alphanumeric without any digit | `"ABC"` | ❌ | ✅ | ❌ **(narrowing for sales, invisible: Datom never sends it)** |
| Non-alphanumeric | `"84/12"` | ❌ | ❌ | ❌ |
| Longer than 12 | 13+ chars | ❌ | ❌ | ❌ |
| `null` / blank | `null` | → `'1'` | 422 | 422 **(the `'1'` default moves to the mapper)** |

The two behaviour deltas are deliberate and bounded:

- **Widening for `catalog`**: a product may now carry `"847130"`. Phase 3 will
  narrow the accepted set to the real heading once the Wingest column is known. The
  widening is in the safe direction for a stateless bridge: it never rejects a value
  Datom already sends for the same attribute.
- **Narrowing for `sales`**: `"ABC"` is no longer a valid heading. No test, no
  document and no fixture in the repo ever sends a digit-less code, so this is not
  observable. It keeps the shared invariant meaningful: a heading always carries a
  digit.

### Normalisation

Normalisation stays in the VO (ADR-007 §3.2 permits defensive normalisation in the
factory, same as `Country.create("es ") → Country("ES")`): trim, upper-case, and
strip spaces, dots and dashes — exactly what `TariffCode.sanitise` does today, so the
sales behaviour is preserved verbatim (`" 84.12-a "` → `"8412A"`).

## Scope

### In scope

- New `shared/domain/valueobjects/fiscal/IntrastatCode.java` and
  `shared/domain/valueobjects/fiscal/InvalidIntrastatCodeException.java`.
- New `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/fiscal/IntrastatCodeTest.java`.
- `catalog` migrates to the shared VO; its local `IntrastatCode` and
  `InvalidIntrastatCodeException` are deleted.
- `sales` migrates to the shared VO; `TariffCode` and `TariffCodeTest` are deleted.
- **JSON contract**: `SalesNoteLineDto.tariffCode` → `SalesNoteLineDto.intrastatCode`.
  No legacy alias is kept (owner decision, 2026-11-02).
- Domain accessor `SalesNoteLine.tariffCode()` → `intrastatCode()`.
- `catalog` read path switches to the lenient `find(...)` (Phase 2).
- Design docs and `SPEC.md` updated.

### Out of scope

- **Phase 3 — narrowing the accepted set to the real Wingest column.** Blocked on
  the physical schema of the target column in the live Wingest database. The repo
  carries **no DDL** for the external ERP (`odd/tasks/sales-note-albfacli-entity.md:106`,
  `odd/tasks/sales-note-wingest-gateway.md:45`, `ADR-029:141`), and the ≤ 12 ceiling
  is documented as provisional in
  `docs/design/sales/sales-note-domain-design.md:218,1239`.
- Any change to the physical columns (`articulo.EANCONTEN`, `albfacli.COMENTAR`).
- Any change to the line-inherits-product behaviour. It does **not** exist in the
  bridge: `sales` has no Maven dependency on `catalog`, and the line's code arrives
  only through the HTTP payload. Datom owns the inheritance.
- Any `sales → catalog` dependency.

## Authorized scope

Only the files listed in the `## Allowed edit surfaces` of the delegated task. No
change to `pom.xml`, no change to the physical schema, no commit without explicit
owner authorization (`AGENTS.md §9`).

## Tasks

| ID | Task | Route | Status |
|---|---|---|---|
| T1 | Shared `IntrastatCode` + `InvalidIntrastatCodeException` (TDD red → green) | delegated writer | ✅ |
| T2 | `catalog` migrates to the shared VO; the `'1'` default moves to `ProductApplicationMapper` | delegated writer | ✅ |
| T3 | `catalog` read path uses the lenient `find(...)` (Phase 2 — latent 500 fix) | delegated writer | ✅ |
| T4 | `sales` migrates to the shared VO; `TariffCode` deleted | delegated writer | ✅ |
| T5 | JSON contract renamed to `intrastatCode` in `SalesNoteLineDto` + domain accessor | delegated writer | ✅ |
| T6 | Design docs + `SPEC.md` updated | delegated writer | ✅ |
| T7 | Verification: full green suite of the three modules | delegated writer + parent spot check | ✅ |
| T8 | ADR-030 (naming, placement, invariant, physical mapping, ADR-007 §3.1 gap) | delegated writer + parent review | ✅ |

## Acceptance criteria

- [x] `shared/domain/valueobjects/fiscal/IntrastatCode.java` is the only class in the
      repo that owns the heading invariant.
- [x] `catalog.domain.valueobjects.IntrastatCode` and
      `sales.note.domain.valueobjects.TariffCode` no longer exist.
- [x] `grep -rn "TariffCode\|tariffCode" catalog sales shared app` returns nothing
      except the `TARCLI` price-list comments, which are a different concept.
- [x] `SalesNoteLineDto` exposes `intrastatCode`; the JSON payload of a sales note
      line uses `intrastatCode`.
- [x] The `catalog` read path never throws on a malformed `EANCONTEN`: it degrades to
      the source product's heading, exactly like the sibling `ProductVatType`
      fallback in the same mapper.
- [x] The `catalog` payload default (`null`/`blank` → `'1'`) is preserved.
- [x] A malformed `intrastatCode` in a product payload still yields **422**.
- [x] A malformed `intrastatCode` in a sales-line payload still yields **422**.
- [x] Every VO exposes the two ADR-007 paths: validated `create(...)` and an empty
      bypass canonical constructor.
- [x] `./mvnw -pl shared,catalog,sales test` is green.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
./mvnw -pl shared test
./mvnw -pl catalog test
./mvnw -pl sales test
./mvnw verify          # full IT suite — requires Docker (ADR-019, ADR-020)
```

## Open questions / follow-ups

- **Phase 3 (deferred by the owner, 2026-11-02).** Once the live Wingest schema is
  inspected, narrow the accepted set to the real column and close the
  *provisional* label in the design docs. The physical mapping to confirm:
  - `articulo.EANCONTEN` — JPA `length = 13`, `nullable = false`. The name reads
    "container EAN" and 8 digits do not fill a 13-character column; it must be
    confirmed whether the column natively holds a 13-digit container EAN (in which
    case the bridge is polluting a foreign business column) or is a padded `char(13)`
    used as the customs slot.
  - `albfacli.COMENTAR` — `varchar(MAX)`, a **free-text** column reused as the
    customs slot. Whether `albfacli` has an unmapped customs column is unknown: the
    35-column map in `odd/tasks/sales-note-albfacli-entity.md` is explicitly not a
    verified DDL.
- **ADR-030** is to be written: naming decision, shared placement, the union
  invariant and its provisional status, the physical mapping table, and the closure
  of the ADR-007 §3.1 gap (the lenient `find(...)` path as a legitimate third
  construction path, with `ProductVatType.findByCode` as precedent).

## Progress

**2026-11-02 — closed.** All seven tasks (T1–T7) plus the ADR (T8) are done.

Delivered:

- `shared/domain/valueobjects/fiscal/IntrastatCode.java` — the single owner of the
  invariant: empty bypass constructor (ADR-007 §3.1), strict `create(...)`,
  lenient `find(...)`, one shared `isAccepted(...)` predicate, normalisation
  (trim → upper-case → strip spaces, dots, hyphens).
- `shared/domain/valueobjects/fiscal/InvalidIntrastatCodeException.java`.
- `catalog` migrated; the `'1'` default now lives in `ProductApplicationMapper`
  as a mapper policy (ADR-007 §3.2), and the read path uses the lenient
  `find(...).orElse(source.intrastatCode())` — the latent 500 on a legacy or
  space-padded `EANCONTEN` is gone.
- `sales` migrated; `TariffCode` and its test deleted; the JSON field is now
  `intrastatCode` with no legacy alias.
- **ADR-030** written: naming, placement, the three ADR-007 construction paths,
  the provisional invariant, the physical mapping and the open questions.

Two corrections were applied after the first implementation pass, both found by
the parent's readback rather than by the tests:

1. **Unicode-aware character classification.** The first implementation used
   `Character.isLetterOrDigit` / `Character.isDigit`, which are Unicode-aware:
   `"٨٤٧١"` (Arabic-Indic digits) and `"AÑ1"` were accepted as customs
   headings and would have been written to `articulo.EANCONTEN`. The predicate
   now uses explicit ASCII ranges (`'A'..'Z'`, `'0'..'9'`). Covered by four new
   tests that were observed RED first.
2. **ADR metadata format.** ADR-030 was drafted with the legacy `>` block header;
   converted to the `| Campo | Valor |` table used by ADR-024, ADR-028 and
   ADR-029.

## Verification evidence

Observed by the parent (not copied from the writer's report):

```
$ ./mvnw -pl shared,catalog,sales test
[INFO] Tests run: 898, Failures: 0, Errors: 0, Skipped: 0    (shared)
[INFO] Tests run: 134, Failures: 0, Errors: 0, Skipped: 0    (catalog)
[INFO] Tests run: 522, Failures: 0, Errors: 0, Skipped: 0    (sales)
[INFO] BUILD SUCCESS
exit=0
```

```
$ grep -rn "TariffCode\|tariffCode" catalog sales shared app docs --include=*.java --include=*.md --include=*.svg
(no output)
```

```
$ git diff --cached --stat
(empty — nothing staged, nothing committed, no branch operation)
```

The writer additionally ran `./mvnw verify` with Docker available: the
Testcontainers IT suite passed (customer 32, provider 31, catalog 8, sales 13,
zero failures). The only skipped test in the reactor is the pre-existing
`ErpBridgeApplicationSmokeTest`.

### Behaviour deltas (ADR-030 §3.2)

1. **Widening for `catalog`** — a product may now carry `"8471"`, `"847130"`,
   `"8412A"` (previously only `'1'`, `'2'` and 8 digits).
2. **Narrowing for `sales`** — a digit-less code such as `"ABC"` is now a 422.
   No fixture, document or test ever sent one.
3. **Exception type on the sales 422 path** — `InvalidSalesNoteValueException` →
   `InvalidIntrastatCodeException`. The status is still 422; the **message text**
   changed.
4. **Catalog read path** — a malformed or space-padded `EANCONTEN` no longer
   500s; it degrades to the heading Datom sent.
5. **Normalisation now applies to the catalog write path** — `create("84.12-a ")`
   → `"8412A"` (the old catalog VO kept the raw value, and rejected it).
6. **JSON contract** — `tariffCode` → `intrastatCode`, no alias. **A Datom
   client that still sends `tariffCode` will have the field ignored** (Spring
   Boot's Jackson does not fail on unknown properties by default) and the line
   will arrive without a heading. The Datom client must be updated in lockstep.

## Next step

Phase 3 stays deferred and is tracked on its own document:
[`intrastat-code-phase3-real-column`](intrastat-code-phase3-real-column.md).

The commit is **not** made: `AGENTS.md §9` requires explicit per-operation
authorization, and the owner works on their own branch.
