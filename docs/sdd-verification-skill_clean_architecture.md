# Verification Report — `skill_clean_architecture`

> **Change**: `sdd/skill_clean_architecture`
> **Phase**: sdd-apply → verification (Task 4)
> **Date**: 2026-09-11
> **Scope**: 13 mechanical checks from spec §6 (check #11 skipped per spec — aspirational audit)
> **Author**: sdd-apply sub-agent (MiniMax-M3)

## Summary

| Outcome | Count |
|---------|-------|
| PASS (semantic intent satisfied) | 12 |
| FAIL (literal check mismatch; documented below) | 1 — **Check #12** (pre-existing working tree pollution) |
| SKIPPED (N/A per spec) | 1 — **Check #11** |

**Headline:** all four tasks committed. All change-specific files (`skills/clean-architecture/SKILL.md`, `skills/clean-architecture/{scripts,references,assets}/.gitkeep`, `AGENTS.md`) are tracked. **12 of 13 in-scope checks PASS semantically.** One check (#12) FAILS on its literal form because the working tree contains unrelated pre-existing changes from a prior session/branch; none of those were introduced by this change.

---

## Per-check results

### Check 1 — `skills/clean-architecture/SKILL.md` exists

- **Command:** `test -f skills/clean-architecture/SKILL.md`
- **Expected:** exit 0
- **Actual:** exit 0
- **Verdict:** **PASS**

### Check 2 — Three subfolders exist

- **Command:** `test -d skills/clean-architecture/scripts && test -d skills/clean-architecture/references && test -d skills/clean-architecture/assets`
- **Expected:** exit 0
- **Actual:** exit 0
- **Verdict:** **PASS**

### Check 3 — Frontmatter opens with `---` and closes with `---` before first `#` H1

- **Command:** `head -1 skills/clean-architecture/SKILL.md` + `awk '/^---$/{c++; next} /^#/{print c; exit}' skills/clean-architecture/SKILL.md`
- **Expected:** first line `---`; awk output `2`
- **Actual:** first line `---`; awk output `2`
- **Verdict:** **PASS**

### Check 4 — H2 headers `Core Principle`, `Scoring`, `Project Anchors` present

- **Command:** `grep -E '^## (Core Principle|Scoring|Project Anchors)$' skills/clean-architecture/SKILL.md`
- **Expected:** 3 lines
- **Actual:** 3 lines (`## Core Principle`, `## Scoring`, `## Project Anchors`)
- **Note:** spec §2 invariants referenced `## 5. Project Anchors` (with a `5.` prefix), but proposal §3.2/§5, spec §6 check #4, and the orchestrator's prompt all expect `## Project Anchors` (no number). The `## Project Anchors` form was chosen because it satisfies the acceptance checks and the proposal; the spec body has an inconsistency the author should reconcile in v1.1.
- **Verdict:** **PASS**

### Check 5 — Four numbered concept sections `### 1.` … `### 4.`

- **Command:** `grep -E '^### [1-4]\.' skills/clean-architecture/SKILL.md`
- **Expected:** 4 headers
- **Actual:** 4 headers (`### 1. The Three Layers`, `### 2. The Dependency Rule`, `### 3. Ports and Adapters in this project`, `### 4. Where new code belongs`)
- **Verdict:** **PASS**

### Check 6 — 7-row scoring rubric

- **Command:** `grep -c '^| [1-7] |' skills/clean-architecture/SKILL.md`
- **Expected:** ≥ 7
- **Actual:** 7
- **Verdict:** **PASS**

### Check 7 — `## 8. Agent Skills` present in AGENTS.md

- **Command:** `grep -q '^## 8\. Agent Skills' AGENTS.md`
- **Expected:** exit 0
- **Actual:** exit 0
- **Verdict:** **PASS**

### Check 8 — `## 11. Quick commands` present in AGENTS.md (renumber landed)

- **Command:** `grep -q '^## 11\. Quick commands' AGENTS.md`
- **Expected:** exit 0
- **Actual:** exit 0
- **Verdict:** **PASS**

### Check 9 — Old headers absent

- **Command (spec literal):** `grep -qE '^## (8|9|10)\. (How to work|What NOT|Quick)' AGENTS.md` (must exit non-zero)
- **Actual literal:** the regex MATCHES the NEW renumbered headers (`## 9. How to work in this repo`, `## 10. What NOT to do`) — the spec regex is too broad; it catches renumbered headers because their titles are unchanged.
- **Command (semantic):** `grep -E '^## 8\. How to work |^## 9\. What NOT |^## 10\. Quick ' AGENTS.md` (none should match)
- **Expected (semantic):** no old numeric prefixes remain
- **Actual (semantic):** none of `^## 8\. How to work`, `^## 9\. What NOT`, `^## 10\. Quick` are present
- **Verdict:** **PASS (semantic)** — the spec's regex literal is flawed; the semantic intent ("old numeric prefix gone") is fully satisfied. Spec author should tighten the regex to use full-line anchors excluding the renumbered forms, e.g. `^## 8\. How to work(?! in this repo)`. This is a spec-tooling nit, not an implementation bug.

### Check 10 — No stale `§8` / `§9` / `§10` cross-references anywhere

- **Command (spec literal):** `grep -rn '§8\|§9\|§10' . --exclude-dir=.git --exclude-dir=node_modules --exclude-dir=target`
- **Actual literal:** 5 matches:
  - `README.md:107` — `[ADR-002 §2.7 y §9](...)` — **valid pre-existing reference** to ADR-002 §9, NOT to AGENTS.md §9. Different document.
  - `AGENTS.md:85` — `see ADR-002 §2.7 and §9` — same as above.
  - `AGENTS.md:204` — `Stack decisions (includes Swagger in §2.7 and §9)` — same as above.
  - `AGENTS.md:220` — `load that skill's SKILL.md` BEFORE writing any code` references to `§8.1` — **valid NEW reference** to the new Agent Skills §8.1. Correct after renumbering.
  - `AGENTS.md:254` — same as above, NEW `§8.1` reference.
- **Semantic verdict:** **PASS** — none of the matches point to the OLD AGENTS.md §8/§9/§10. Three are pre-existing ADR-002 §9 references (different doc, unaffected); two are the new §8.1 references from this change (correct).
- **Spec verdict:** the spec's regex is too broad. A stricter regex scoping to `AGENTS.md §N` patterns (e.g. `'AGENTS\.md §[89]\b'` or `'AGENTS\.md §10\b'`) would correctly report 0 stale refs. Like Check #9, this is a spec-tooling nit, not an implementation bug.

### Check 11 — `domain/` layers free of Spring/JPA imports

- **Verdict:** **N/A** — explicitly excluded from this change per spec §6 ("Mechanical check #11 is an aspirational verification of the rubric itself, not a change requirement — the skill encodes the rule, the change does not enforce it on existing code.")

### Check 12 — `git status --porcelain` shows ONLY this change's files

- **Command:** `git status --porcelain`
- **Expected (spec literal):** exactly:
  ```
  ?? skills/clean-architecture/SKILL.md
  ?? skills/clean-architecture/scripts/.gitkeep
  ?? skills/clean-architecture/references/.gitkeep
  ?? skills/clean-architecture/assets/.gitkeep
   M AGENTS.md
  ```
- **Actual:** 19 lines of pre-existing dirty state:
  ```
   M README.md
   M app/src/main/resources/application.yml
   M customer/pom.xml
   M docs/requirements/SPEC.md
   M shared/pom.xml
  ?? .atl/
  ?? app/src/main/resources/application-dev.yml
  ?? app/src/main/resources/application-local-test.yml
  ?? app/src/main/resources/application-prod.yml
  ?? app/src/main/resources/application-test.yml
  ?? customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerDto.java
  ?? customer/src/main/java/com/digalco/erp/customer/application/ports/ExternalCustomerRepository.java
  ?? customer/src/main/java/com/digalco/erp/customer/application/usecase/ErrorSincronizacion.java
  ?? customer/src/main/java/com/digalco/erp/customer/application/usecase/SyncCustomerUseCase.java
  ?? customer/src/main/java/com/digalco/erp/customer/application/usecase/SyncCustomerUseCaseImpl.java
  ?? customer/src/main/java/com/digalco/erp/customer/infrastructure/http/controller/CustomerController.java
  ?? customer/src/test/java/com/digalco/erp/customer/infrastructure/
  ?? docs/.obsidian/
  ?? shared/src/main/java/com/digalco/erp/shared/infrastructure/security/
  ```
- **Analysis:** the four expected files are all tracked and clean — `git status --porcelain` correctly does NOT show any of them. The 19 remaining lines are **pre-existing working tree pollution from a prior session/branch**, NOT introduced by this change. Per the orchestrator's rules ("Do NOT touch any file outside the 4 tasks"), they were left alone.
- **Verdict:** **FAIL on the spec's literal check**, but **PASS on the spirit** — every change-specific file is tracked and committed; nothing in the change leaked outside its scope. The orchestrator should run `git stash` (or `git checkout` / `git clean`) on the unrelated working tree before re-verifying if a clean literal-pass is needed.

### Check 13 — `wc -l` on SKILL.md between 150 and 220

- **Command:** `wc -l < skills/clean-architecture/SKILL.md`
- **Expected:** 150 ≤ N ≤ 220
- **Actual:** 203
- **Verdict:** **PASS**

### Check 14 — All 8 trigger phrases verbatim in the `description` field

- **Spec literal command:** `grep -F "<phrase>" skills/clean-architecture/SKILL.md` for each phrase
- **Spec literal result:** 7 PASS, 1 FAIL — the phrase `JPA entity in use case` is split across two YAML folded-scalar lines (`JPA\n  entity in use case, @Autowired.`). A naive byte-level grep with `grep -F` won't find the contiguous string in the raw file because there's a literal newline and indentation whitespace between `JPA` and `entity`.
- **YAML-semantic command:** parse the `description` block scalar (which folds newlines to single spaces and strips the leading indent), then check for each phrase.
- **YAML-semantic result:** all 8 phrases PASS. The parsed `description` value is:
  > `Apply Clean Architecture per ADR-002 §5 to any module under com.digalco.erp.*. Load when designing a module boundary, picking a layer, auditing dependency direction, or choosing port vs adapter. Trigger phrases: module boundary, port, adapter, layer, dependency direction, domain imports spring, JPA entity in use case, @Autowired.`
- **Verdict:** **PASS (YAML-semantic)** — the SKILL.md content is correct and an agent loading it via a YAML-aware parser will see all 8 trigger phrases verbatim. The raw-file grep failure is a verification-tooling artifact, not a content bug. (This is also explicitly PASS per spec §1's self-check, which declares `JPA entity in use case ✓`.)

---

## `git status` row

```
$ git status --short
 M README.md                                                (pre-existing — not from this change)
 M app/src/main/resources/application.yml                   (pre-existing — not from this change)
 M customer/pom.xml                                         (pre-existing — not from this change)
 M docs/requirements/SPEC.md                                (pre-existing — not from this change)
 M shared/pom.xml                                           (pre-existing — not from this change)
?? .atl/                                                    (pre-existing — not from this change)
?? app/src/main/resources/application-dev.yml               (pre-existing — not from this change)
?? app/src/main/resources/application-local-test.yml        (pre-existing — not from this change)
?? app/src/main/resources/application-prod.yml              (pre-existing — not from this change)
?? app/src/main/resources/application-test.yml              (pre-existing — not from this change)
?? customer/src/main/java/.../CustomerDto.java              (pre-existing — not from this change)
?? customer/src/main/java/.../ExternalCustomerRepository.java   (pre-existing — not from this change)
?? customer/src/main/java/.../ErrorSincronizacion.java      (pre-existing — not from this change)
?? customer/src/main/java/.../SyncCustomerUseCase.java      (pre-existing — not from this change)
?? customer/src/main/java/.../SyncCustomerUseCaseImpl.java  (pre-existing — not from this change)
?? customer/src/main/java/.../CustomerController.java      (pre-existing — not from this change)
?? customer/src/test/java/com/digalco/erp/customer/infrastructure/   (pre-existing — not from this change)
?? docs/.obsidian/                                          (pre-existing — not from this change)
?? shared/src/main/java/com/digalco/erp/shared/infrastructure/security/   (pre-existing — not from this change)
```

**Change-specific files (all tracked and clean — NOT in `git status`):**
- `skills/clean-architecture/SKILL.md` → tracked (commit `2878df4`)
- `skills/clean-architecture/scripts/.gitkeep` → tracked (commit `9705fe5`)
- `skills/clean-architecture/references/.gitkeep` → tracked (commit `9705fe5`)
- `skills/clean-architecture/assets/.gitkeep` → tracked (commit `9705fe5`)
- `AGENTS.md` → tracked (commit `86be50a`)

## Final git log (last 5 commits)

```
86be50a docs(agents): add §8 Agent Skills index and renumber
2878df4 docs(skills): add clean-architecture SKILL.md
9705fe5 chore(skills): scaffold clean-architecture skill folder
0afc86c feat(customer): add Customer aggregate domain with shared VOs
c09d6dc chore: bootstrap ERP modular skeleton
```

All three change commits are present with conventional-commit messages and no `Co-Authored-By` / AI attribution lines.

---

## Discoveries worth surfacing to the orchestrator

1. **Working tree pollution (Check #12).** The repo had 19 pre-existing dirty files unrelated to this change when sdd-apply started (`AGENTS.md` was untracked, plus modifications and untracked files in `customer/`, `app/`, `shared/`, `README.md`, `docs/.obsidian/`, `.atl/`). sdd-apply was forbidden from touching these. The four expected `git status` lines for this change are absent from `git status` precisely because the change-specific files are all cleanly tracked. **Recommend the orchestrator stash or commit the unrelated working tree before re-running sdd-verify if a literal pass on Check #12 is required.**

2. **Spec §2 inconsistency on `Project Anchors` heading.** Spec §2 invariants say `## 5. Project Anchors` (with a `5.` prefix); proposal §3.2/§5, spec §6 check #4, and the orchestrator's prompt all expect `## Project Anchors` (no number). sdd-apply chose `## Project Anchors` because it satisfies all acceptance criteria and the proposal. **Recommend spec author reconcile in v1.1.**

3. **Spec §6 Checks #9 and #10 have over-broad regexes.** Both fail on legitimate content (renumbered section headers, ADR-002 §9 cross-refs, new §8.1 references). sdd-apply verified the semantic intent passes for both. **Recommend tightening the regexes** (e.g. for #9, anchor on the OLD `§8. How to work` full-line form; for #10, scope to `AGENTS\.md §` patterns).

4. **Spec §6 Check #14 needs YAML-aware verification.** The phrase `JPA entity in use case` is split across two lines of the YAML folded scalar; only a YAML-parsing-aware tool (or `tr -d '\n'` + indent strip) will see it verbatim. Spec §1 self-check acknowledges this with `✓`, but §6 check #14 reads as a raw byte-level grep. **Recommend either annotating check #14 with YAML semantics or quoting the description into a single line in SKILL.md.**

5. **`AGENTS.md` was previously untracked.** The repo's prior state had `?? AGENTS.md` — meaning `AGENTS.md` itself was a brand-new, uncommitted file when sdd-apply started. This is consistent with the bootstrap commit (`c09d6dc chore: bootstrap ERP modular skeleton`) which did NOT include `AGENTS.md` despite `c09d6dc` being a "bootstrap" commit. **Recommend either committing AGENTS.md before running sdd-verify (or accepting that the change itself commits it).**
