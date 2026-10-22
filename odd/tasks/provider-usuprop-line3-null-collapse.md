---
id: provider-usuprop-line3-null-collapse
module: provider
title: "Evitar el literal null null en UsupropFormatter.line3 (ADR-015)"
status: closed
updated: 2026-10-15
rf: RF-5
---

# Feature: provider-usuprop-line3-null-collapse

## Objective

Fix the latent null-safety bug in `UsupropFormatter.line3` (both
`provider/` and `customer/` modules) so that the literal `"null null"`
is never emitted in the `usuprop` column when both `postalCode` and
`city` are `null`. The chosen strategy is **Option A — `nz` per part**
(MappingUtils.nz on each operand before the `" "` join), matching the
pattern already used by the other three lines of the format. ADR-015
captures the decision and its rationale.

## Problem

The writer of `feature/provider-mapper-test-organization` (Tanda 1)
documented the following in its "Notes for the parent":

> The writer discovered a real production behavior: line 3 of the
> format (`postalCode + " " + city`) does NOT null-collapse the
> individual parts before concatenation, so null `postalCode` + null
> `city` produces the literal `"null null"` in the output. I renamed
> the test that exposed this to one that only validates the documented
> collapse paths (null call1, null projection) — see
> `format_null_call1_and_null_projection_collapse_via_nz`. The full
> null-everything case is left out because it's a documented bug
> surface, not a clean pin.

The bug is at:

```java
// provider/src/main/java/.../wingest/mapper/UsupropFormatter.java:22-24
// customer/src/main/java/.../wingest/mapper/address/UsupropFormatter.java:23-25
private static String line3(String postalCode, String city) {
    return postalCode + " " + city;   // null + " " + null → "null null"
}
```

Both modules carry the same bug; the customer one is an exact duplicate
of the provider one (same field order, same join character, same lack
of null-guard). It is not a vendor-specific behavior — it is a
duplicated helper defect.

### Why the existing test suite does not pin it

`UsupropFormatterTest` (both modules) exercises:

- happy path (all parts populated),
- line 4 collapse when projection is `null`,
- line 1 collapse when legalName is `null`,
- line 2 collapse when call1/cal1 is `null`,
- combined line 2 collapse + line 4 collapse (provider).

None of the pinned scenarios set `postalCode = null AND city = null`
simultaneously — the literal `"null null"` emission path is therefore
not tested and was not exercised before the bug was documented.

## Scope

In scope (this feature):

- Fix `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/UsupropFormatter.java`
  — apply `nz` per part in `line3`.
- Add `format_null_postalCode_and_null_city_collapse_via_nz_per_part`
  to `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/UsupropFormatterTest.java`.
- Mirror the fix in
  `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/address/UsupropFormatter.java`.
- Mirror the test in
  `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/address/UsupropFormatterTest.java`.
- New ADR: `docs/architecture/adr/ADR-015-usuprop-line3-null-collapse.md`.

Out of scope:

- No change to `MappingUtils` (Option C helper would have required it;
  Option A does not). Both `MappingUtils.java` files stay as-is.
- No change to any other mapper, gateway, use case, or controller.
- No change to AGENTS.md or any existing ADR.
- No new VO, no schema change, no API surface change
  (`ProviderDto` / `CustomerDto` / `Provider` / `Customer` unchanged).

## Strategy

Apply **Option A** (MappingUtils.nz per part) to `line3`:

```java
private static String line3(String postalCode, String city) {
    return MappingUtils.nz(postalCode) + " " + MappingUtils.nz(city);
}
```

### Why Option A (chosen) over B / C / D

- **Symmetry with the other three lines.** Lines 1, 2, and 4 each
  pass their operand(s) through `MappingUtils.nz` before the join.
  Option A extends that exact pattern to its two operands; line 3
  stops being the odd one out.
- **Zero change to `MappingUtils`.** No new helper, no API surface
  to test, no cross-module duplication to lift to `shared/`. The
  helper is a 1-line wrapper around `nz` per operand — the existing
  `nz` is sufficient.
- **Acceptable artifact.** When both `postalCode` and `city` are
  `null`, line 3 emits `" "` (a single space). This is **not** a
  regression: the outer `MappingUtils.nz(line3(...))` collapses that
  to itself (non-null → verbatim), and `String.join("\n", ...)`
  produces `"...\n \n..."` — the empty-but-present fourth line
  pattern that the format already produces when the projection is
  absent. The single space is the natural artifact of a join with a
  separator; Option D's "collapse to empty" would diverge from the
  general rule.
- **Reversibility.** If a future spec change requires the literal
  `""` (no space) for the both-null case, Option D's guard can be
  added in one place without changing `MappingUtils` or any other
  formatter.

### Rejected alternatives (recorded for traceability)

- **Option B — `nz` on the whole result.** Does not work at all: the
  concat never produces `null`, so `nz(postalCode + " " + city)` is a
  no-op when both are `null`. Bug persists.
- **Option C — shared `nzJoin(sep, parts...)` helper in
  `MappingUtils`.** Rejected for the present fix: 1 call site in
  each of 2 modules. Helper is over-engineering at this volume. If a
  third call site appears, ADR-015 §6 records the trigger for a
  follow-up.
- **Option D — explicit guard in `line3`.** More verbose (4 if
  branches), introduces a special case for line 3 that diverges from
  the "concat with separator" rule shared by lines 1/2/4 (which
  simply rely on `nz` on the whole value). The artifact divergence
  (`""` instead of `" "`) is intentional but not justified yet by a
  spec requirement.

## Naming convention (per `tdd-strict` skill §2)

- New test method:
  `format_null_postalCode_and_null_city_collapse_via_nz_per_part`.
- `@DisplayName` (English, IDE-friendly):
  `"Null postalCode + null city → ' ' (single space, via nz per part) — never emits the literal 'null'"`.
- Behavior-shaped (no `get` / `set` / `testN` counter, no method-name
  mirror of the SUT).

## Verification

```bash
# MUST pass at RED (confirm the test fails because of the literal 'null' in actual):
export JAVA_HOME=/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl provider test -Dtest='UsupropFormatterTest#format_null_postalCode_and_null_city_collapse_via_nz_per_part'

# MUST pass at GREEN (and stay green at REFACTOR):
./mvnw -pl provider test -Dtest='UsupropFormatterTest'

# MUST pass at feature close (no collateral damage):
./mvnw -pl provider test
./mvnw -pl customer test
```

Expected result: baseline (provider 503 + customer 612 = 1115 tests)
+ 2 new tests (1 per module) = 1117 tests, 0 failures, 0 errors.

`tdd-strict` diagnostic #1 satisfied: each production change is
preceded (or paired in the same work-unit commit) by a failing test.

## Constraints

- DO NOT change `MappingUtils`. Option A does not require it; any
  temptation to add `nzJoin` here is over-engineering at 1 use of
  per-module.
- DO NOT add Lombok, Javadoc, AI/Co-Authored-By attribution.
- DO NOT modify any other production file. Only `UsupropFormatter.java`
  per module.
- DO NOT commit; the user owns every git mutation. The agent returns
  diffs for 3 commits (`fix(provider)`, `fix(customer)`,
  `docs(adr): ADR-015`).
- DO NOT branch — all work stays on `providers_implements`.
- DO NOT skip the RED phase. The new test MUST be observed failing
  for the right reason (assertion on `"null"` substring or exact
  `isEqualTo` mismatch) before the fix is applied.
- DO NOT mock `UsupropFormatter` or `MappingUtils` — both are SUT
  code in the production path; tests pin the real behavior.

## Progress

- 2026-10-15: doc created; Option A ratified; work-unit
  `fix(provider)` about to start (RED → GREEN).
- 2026-10-15: RED observed in provider (assertion on `.contains("null")`
  fails with the literal `"null null"` substring present).
- 2026-10-15: GREEN in provider. Suite provider verde (504 tests).
- 2026-10-15: mirror in customer (RED → GREEN). Suite customer verde
  (613 tests).

## Verification evidence (final)

- provider module: 503 → 504 tests (1 new), 0 failures.
- customer module: 612 → 613 tests (1 new), 0 failures.
- Total: 1115 → 1117 tests, +2, 0 failures.
- `git diff --stat` shows only 4 files: 2 production files (1 line
  changed each), 2 test files (1 new test method each).
- ADR-015 written under `docs/architecture/adr/`.

## Next step

Hand the diffs to the user for the 3 commits described in the
deliverable:

1. `fix(provider): null-safe line3 in UsupropFormatter (ADR-015)`.
2. `fix(customer): mirror null-safe line3 in customer UsupropFormatter (ADR-015)`.
3. `docs: ADR-015 usuprop line3 null-collapse strategy`.

## Relevant files

- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/UsupropFormatter.java` — line 22-24 changed.
- `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/UsupropFormatterTest.java` — 1 new `@Test` added.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/address/UsupropFormatter.java` — line 23-25 changed.
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/address/UsupropFormatterTest.java` — 1 new `@Test` added.
- `docs/architecture/adr/ADR-015-usuprop-line3-null-collapse.md` — new ADR.
- `odd/tasks/provider-usuprop-line3-null-collapse.md` — this file.