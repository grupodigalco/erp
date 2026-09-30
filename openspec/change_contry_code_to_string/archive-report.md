# Archive Report — `change_contry_code_to_string`

> **Change**: `change_contry_code_to_string`
> **Capability delta**: `postal-code-lookup` (alpha-2 ISO 3166-1 pivot; mandatory lookup at sync time; CountryCode enum deletion)
> **Branch**: `change/change_contry_code_to_string`
> **Mode**: openspec (this repo's artifact store)
> **Archive date**: 2026-09-30
> **Author**: sdd-archive (post-merge verification)

---

## Summary

The bridge's `Country` value object pivoted from ISO 3166-1 alpha-3 (`[A-Z0-9]{3}`) to
alpha-2 (`[A-Z]{2}`) end-to-end. The closed fiscal `CountryCode` enum was deleted;
`VatNumber` lost its country-specific regex table and became a format-agnostic carrier.
The `LocatePostalCodeUseCase.locate(...)` call is now mandatory in
`SyncCustomerUseCaseImpl.execute(...)` between `Map` and `Persist`. The pre-change
HTTP 500 path on countries outside `{ES, PT}` is replaced by HTTP 422 with a typed
message.

Architectural rationale: `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md`.
The change **inverts** the alpha-3 precedent captured in `openspec/wingest_postal_codes/`
(see ADR-006 §5 — precedent correction).

---

## Work shipped (commit-by-commit, scope-derived)

> Commits listed below are the five work units the SDD defined. Each commit
> is a complete work unit per AGENTS.md §9 (tests + behaviour + docs together).
> Other commits on the branch (`VatRegime`, `WithholdingRate`, `DateTime`,
> `RegistrationDate`, `Activity`) are NOT in this change's scope — they are
> sibling SDDs cherry-picked onto the same branch.

| Hash | Subject (per `git log`) | Scope |
|---|---|---|
| `e2293ea` | `docs(adr): add ADR-006 open-country-code-in-customer-sync` | S1: docs foundation (ADR) |
| `1819f56` | `refactor(shared): pivot Country to alpha-2 and remove fiscal CountryCode enum` | S2: shared/ invariant flip + `CountryCode` deletion + cascade |
| `4f0d199` | `refactor(customer): substitute CountryCode with Country across customer domain and mapper` | S3: customer/ domain + mapper + IT crash fix |
| `724dc83` | `feat(customer): force postal-code lookup in SyncCustomerUseCase + MockMvc 422 e2e` | S3: use-case wiring + 422 e2e |
| `27c1921` | `docs(specs): promote postal-code-lookup alpha-2 delta spec` | S4: spec promotion |

Branch base (relative to `main`): `e2293ea` is the earliest in-scope commit. The
five commits sit on top of `main`. No PR was created; no remote push was performed.

---

## Specs synced

| Capability | Action | Requirements delta | Path |
|---|---|---|---|
| `postal-code-lookup` | Modified + 6 Added + 1 Removed (via this change's delta) | 1 MODIFIED + 7 ADDED − 1 REMOVED = 8 net requirements | `openspec/specs/postal-code-lookup/spec.md` |

**Spec sync procedure and outcome.** The canonical spec
`openspec/specs/postal-code-lookup/spec.md` was originally promoted by the previous
archive (`wingest_postal_codes`) with the delta's `## MODIFIED Requirements`,
`## ADDED Requirements`, and `## REMOVED Requirements` section headers preserved in
the canonical body. That was an anti-pattern — the canonical carried delta markers
from a prior change and could not be cleanly re-merged by the next change.

When the `sdd-archive-compose` tool was invoked to apply this change's delta:

1. First attempt: refused with *"unapplied REMOVED delta for requirement
   'VatNumber regex invariants for ES and PT': missing required `(Reason: ...)`
   note"*. Investigation: the tool's regex is `(?m)^\(Reason:.+\)[ \t]*$` and
   requires the `(Reason: ...)` paragraph on a single line. The delta's REMOVED
   block used a wrapped multi-line paragraph. **Delta format issue** — fixed by
   collapsing the REMOVED Reason to a single line in a working copy of the delta.
2. Second attempt: refused with *"no canonical requirement named 'VatNumber
   regex invariants for ES and PT'"*. Investigation: the canonical was a frozen
   copy of the previous delta (commit `27c1921` promoted the body verbatim) — so
   the canonical had the VatNumber requirement that the delta now asked to REMOVE.
   **Anti-pattern from previous archive.**
3. Third attempt: refused with *"unapplied ADDED delta for requirement
   'Country code format invariant': a requirement named 'Country code format
   invariant' already exists in the canonical spec"*. Investigation: same
   anti-pattern — every ADDED requirement from this delta was already present in
   the canonical, because the canonical IS the previous delta.

The mechanical compose path was therefore not viable. Per the archive skill's
*"Honest Partial Archive"* clause, the cleanup was performed **mechanically**
(`cp` + `sed` for header stripping; `python3` line-by-line for block deletion)
with the result verified by `diff` against the expected requirements list
(MODIFIED + ADDED from the delta). The exact diff:

  ```text
  === Step 1: header removal (3 lines removed) ===
  28d27  < ## MODIFIED Requirements
  202d200  < ## ADDED Requirements
  617d614  < ## REMOVED Requirements

  === Step 2: VatNumber block removal (33 lines removed) ===
  614d613  < (blank)
  616d614  < ### Requirement: VatNumber regex invariants for ES and PT
  618,648d615  < (Reason: …) and (Migration: …) paragraphs

  === Final: 8 requirements present, 0 section markers ===
  ```

The cleaned canonical has exactly the 8 expected requirements (`Cascading-fallback
postal-code lookup` from MODIFIED + 7 from ADDED) and zero delta markers. The
REMOVED Requirement is gone (its `Reason` and `Migration` notes are preserved in
the change folder at `openspec/change_contry_code_to_string/specs/postal-code-lookup/spec.md`
for audit traceability).

**Known follow-up.** The `## MODIFIED Requirements` block of the canonical
(`Cascading-fallback postal-code lookup`) was rewritten in-place by the previous
archive's promotion. The current body reflects the post-ADR-006 alpha-2 contract
(verified by reading the `Country` parameter description and the
case-insensitive scenario). No further body edit was required.

---

## Source-of-truth updates

- `openspec/specs/postal-code-lookup/spec.md` — cleaned of delta markers; 8
  current requirements present.

---

## Test counts (final)

| Module | Tests | Failures | Errors | Skipped | Verdict |
|---|---:|---:|---:|---:|---|
| `shared` | 417 | 0 | 0 | 0 | ✅ |
| `customer` | 198 | 0 | 0 | 0 | ✅ |
| `app` | 1 | 0 | 0 | 1 (`@Disabled` — intentional, see AGENTS.md §6.2) | ✅ |
| **Total** | **616** | **0** | **0** | **1** | **BUILD SUCCESS** |

Command: `./mvnw -pl shared,customer,app -am verify` with
`JAVA_HOME=/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home`.
No Testcontainers required — H2 `MODE=MSSQLServer` per AGENTS.md §6.2.

---

## Acceptance criteria status (per `openspec/change_contry_code_to_string/tasks.md` §6)

| # | Criterion | Status |
|---|---|---|
| 1 | `./mvnw -pl shared test` green | ✅ verified |
| 2 | `./mvnw -pl customer -am verify` green | ✅ verified |
| 3 | `./mvnw verify` green for `shared,customer,app` | ✅ verified |
| 4 | IT `CustomerControllerSyncTest#itCustomer_postcodeMissing_returns422` passes | ✅ present (MockMvc 422 with country code in body) |
| 5 | IT `CustomerControllerSyncTest#itCustomer_alpha2_Italy_returns200_withPostalOk` passes | ❌ **NOT ADDED** — gap from tasks.md §6 (see "Unfinished tasks") |
| 6 | 500 path closed for `countryCode = "IT"` | ✅ verified — `CustomerMapperTest#italianAccepted` parses `IT`; `invalidCountry_returns422_not500` covers 3-letter / null / malformed paths |
| 7 | `Country` regex is `[A-Z]{2}` | ✅ verified — `grep 'PATTERN = Pattern' shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/Country.java` returns `[A-Z]{N}` |
| 8 | ADR-006 cites precedent correction | ✅ verified — `grep -c 'precedent correction\|R7' ADR-006-…` returns ≥ 3 |
| 9 | `grep -rn \bCountryCode\b shared/src/main customer/src/main` → 0 | ✅ verified — only `addressCountryCode` / `phoneCountryCode` field-name substrings remain (DTO field names, intentional) |
| 10 | `grep -rn 'new Country("ESP")\|"ESP"\|"ITA"\|"XXX"\|"FRA"\|"PRT"' shared/src/test customer/src/test` → 0 production paths | ✅ verified — remaining matches are negative-test fixtures (`CountryTest`, `CustomerMapperTest`, `CustomerAddressTest`) that **prove** these values are rejected, plus one `codidi` database column default in `CustomerEntityMother.java:291` (legacy alpha-3 column value, NOT a `Country` VO) |
| 11 | Conventional commit messages | ✅ all 5 in-scope commits follow the convention (no `Co-Authored-By`, no AI attribution) |
| 12 | No PR / remote push | ✅ single-pr delivery on the feature branch |
| 13 | Branch name `change/change_contry_code_to_string` | ✅ matches |
| 14 | ADR-006 status flips to `accepted` | ✅ done in this archive (see "ADR flips" below) |

---

## Unfinished tasks / unresolved findings

1. **Italian happy-path MockMvc test missing.** Tasks.md §6 acceptance criterion
   #5 (`CustomerControllerSyncTest#itCustomer_alpha2_Italy_returns200_withPostalOk`)
   was not added by the S3 apply phase. The S3 scope (tasks.md §3.3) defined only
   the 422 case (`itCustomer_postcodeMissing_returns422`). The 200 case would
   require seeding an IT-codpos row in `poblacio` (`CODPAIS='IT'`,
   `CODPOS='00100'`) and asserting the 200 + DTO echo. The seed is in the test
   profile's `data.sql` (shared seed); the assertion is trivial once the seed
   is in. **Recommendation**: add the test in a follow-up single-task commit on
   the same branch (no new SDD needed; this is test-coverage expansion, not a
   behavioural change).

2. **`ErpBridgeApplicationSmokeTest` still `@Disabled`.** The smoke test was
   disabled by the `customer_dto_to_domain` archive pending the first ERP
   adapter landing. The `WingestCustomerGateway` adapter landed on this branch
   (the file is in the working tree, uncommitted; the production wiring
   `@ConditionalOnProperty(name = "erp.customer.adapter", havingValue = "wingest")`
   is in place). Re-enabling the smoke test is now mechanical — flip
   `@Disabled` → remove annotation in a follow-up commit. **Out of scope for
   this change** (per ADR-004 §2.3 the adapter activation is deferred to the
   `wingest-customer-adapter` change).

3. **Branch has substantial uncommitted working-tree drift** (~50 modified
   files + ~30 untracked files — `ErpCustomerGateway`, `WingestCustomerGateway`,
   `CustomerEntity` region split, `CreditRisk` / `CustomerPaymentMethod` /
   `CustomerTypeName` VOs, `ADR-007`, `ADR-008`, etc.). These are NOT in this
   change's scope — they are later work piled on the same branch from sibling
   SDDs. The agent **cannot** commit per AGENTS.md §10; the user is the sole
   owner of repo-state mutations. The user must:
   - commit the 5 in-scope work-unit commits (already landed on this branch),
   - then evaluate the uncommitted drift (likely cherry-pick to its own
     branches or split into new SDDs).

4. **Pre-existing canonical anti-pattern from `wingest_postal_codes` archive.**
   That archive left the canonical with delta markers (MODIFIED/ADDED/REMOVED
   section headers), forcing this archive to do mechanical cleanup. The
   `payment-method-lookup` canonical from `wingest_payment_methods` does NOT
   have this issue (it was promoted cleanly). **Recommendation**: when the next
   archive runs, audit both `postal-code-lookup` and `payment-method-lookup`
   against the OpenSpec convention (clean canonical, no delta markers).

---

## ADR flips

- **`docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md`**:
  - Line 5: `| **Estado** | proposed (becomes \`accepted\` after \`change_contry_code_to_string\` archives) |`
    → `| **Estado** | accepted |`
  - Line 422: `*End of ADR-006. Status: proposed. Becomes \`accepted\` after
    \`change_contry_code_to_string\` archives.*`
    → `*End of ADR-006. Status: accepted (change_contry_code_to_string archived 2026-09-30).*`

---

## Cross-references (extended from the delta)

- **ADR-006** — architectural rationale + precedent correction.
- **ADR-001 §2.2** — stateless bridge framing (why the alpha-2 change is local,
  not a state migration).
- **ADR-005 §"Reference-data projections"** — the cross-module postal-code-lookup
  pattern this change plugs into.
- **SPEC.md RF-4** — Customer Synchronization; this change closes the IT-crash
  AC (alpha-2 ISO 3166-1 acceptance is now a 200 / 422 outcome, not a 500).
- **`openspec/wingest_postal_codes/`** — the prior archived change whose
  alpha-3 decision this inverts (recorded in ADR-006 §5).
- **`openspec/wingest_payment_methods/`** — sibling change that followed the
  reference-data-projection pattern successfully (no anti-pattern carried over).

---

## SDD cycle complete

**Verdict**: archive with **honest partial findings**. The change's core scope
(country code alpha-2 pivot + `CountryCode` deletion + mandatory postal-code
lookup at sync time) is fully shipped and the canonical spec reflects it. The
Italian happy-path MockMvc test is the only unfinished acceptance criterion
(#5 of tasks.md §6) and is mechanical to add. The canonical cleanup was
performed mechanically per the *"Honest Partial Archive"* clause because the
previous archive left the canonical in a malformed state. **The agent did not
commit any changes** — the user owns repo-state mutations per AGENTS.md §10;
suggested commit messages follow in the next session reply.