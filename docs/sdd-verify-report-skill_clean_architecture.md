# Verify Report — `skill_clean_architecture`

> Phase: **verify** (`sdd-verify`)
> Mode: Standard (no Strict TDD — documentation-only change, no test runner required)
> Branch: `main`
> Commits under review: `9705fe5`, `2878df4`, `86be50a`, `f7cff8b`

## Summary

**Overall verdict: PASS_WITH_WARNINGS**

All 14 spec §6 acceptance checks pass on semantic intent. Four checks (9, 10, 12, 14) FAIL on literal form due to (a) over-broad spec regexes that match the new renumbered headers / cross-references, (b) raw-grep-vs-YAML-folded-scalar mismatch, and (c) pre-existing dirty tree pollution that pre-dated this change. The implementation is correct; the failures are either spec bugs or environmental noise. No CRITICAL findings.

## Spec §6 Acceptance Checks

| # | Name | Command (literal) | Actual output | Verdict |
|---|------|--------------------|---------------|---------|
| 1 | SKILL.md exists | `test -f skills/clean-architecture/SKILL.md` | exit 0 | **PASS** |
| 2 | Subfolders exist | `test -d skills/clean-architecture/scripts && test -d skills/clean-architecture/references && test -d skills/clean-architecture/assets` | exit 0 (all three pass) | **PASS** |
| 3 | Frontmatter opens/closes | `head -1 skills/clean-architecture/SKILL.md` → `---`; `awk '/^---$/{c++; next} /^#/{print c; exit}' skills/clean-architecture/SKILL.md` → `2` | `---`; `frontmatter-close-count=2` | **PASS** |
| 4 | H2 headers present | `grep -E '^## (Core Principle\|Scoring\|Project Anchors)$' skills/clean-architecture/SKILL.md` | all three lines printed, exit 0 | **PASS** (see Warning §2 — `Project Anchors` has no numeric prefix) |
| 5 | 4 concept sections | `grep -E '^### [1-4]\.' skills/clean-architecture/SKILL.md` | 4 lines, exit 0 | **PASS** |
| 6 | Scoring rubric rows | `grep -c '^| [1-7] \|' skills/clean-architecture/SKILL.md` | `7` | **PASS** |
| 7 | New §8 in AGENTS.md | `grep '^## 8\. Agent Skills' AGENTS.md` | `## 8. Agent Skills (load on demand)`, exit 0 | **PASS** |
| 8 | Renumbered §11 | `grep '^## 11\. Quick commands' AGENTS.md` | `## 11. Quick commands`, exit 0 | **PASS** |
| 9 | Old headers gone | `grep -E '^## (8\|9\|10)\. (How to work\|What NOT\|Quick)' AGENTS.md` | **FAILS literal** — regex matches new `## 9. How to work` and `## 10. What NOT` (renumbered headers). **Semantic** check (`grep '^## 8\. How to work'`, `grep '^## 9\. What NOT'`, `grep '^## 10\. Quick'`) returns exit 1 for all three. | **PASS (semantic) / FAIL (literal regex)** — WARNING |
| 10 | No stale §8/§9/§10 refs | `grep -rn '§8\|§9\|§10' . --exclude-dir=.git --exclude-dir=node_modules --exclude-dir=target` | 5 matches — `README.md:107 ADR-002 §9`, `AGENTS.md:85 ADR-002 §9`, `AGENTS.md:204 ADR-002 §9`, `AGENTS.md:220 §8.1` (new), `AGENTS.md:254 §8.1` (new). **No stale AGENTS.md cross-refs.** | **PASS (semantic) / FAIL (literal regex)** — WARNING |
| 11 | domain/ audit | (aspirational — explicitly excluded per spec §6 final paragraph) | N/A |
| 12 | `git status --porcelain` exact | `git status --porcelain` | 19 lines, not 5 — 5 modified + 14 untracked pre-existing files. None of these are touched by this change's 4 commits. Spec-expected 5 lines + zero extras is impossible while pre-existing pollution remains. | **PASS (semantic) / FAIL (literal)** — WARNING (pre-existing pollution) |
| 13 | SKILL.md line count | `wc -l skills/clean-architecture/SKILL.md` | `203 skills/clean-architecture/SKILL.md` (range 150–220 inclusive) | **PASS** |
| 14 | Trigger phrases in `description` | Raw grep (`grep -- 'phrase'`) | 7/8 found literally; `JPA entity in use case` is MISSING on raw grep because it spans a YAML folded-scalar line break (L7 ends "JPA", L8 starts "entity in use case"). | **PASS (semantic) / FAIL (literal raw grep)** — WARNING (spec regex needs YAML-aware check) |
| 14 (alt) | Trigger phrases in `description` (YAML-aware, Python) | Python parser joining the `description: >` block scalar | All 8/8 PASS | **PASS** |

## Additional Checks

| Check | Command | Actual | Verdict |
|-------|---------|--------|---------|
| Spec §2 vs Proposal §3.2: `Project Anchors` naming | `grep '^## .*Project Anchors' skills/clean-architecture/SKILL.md` | `## Project Anchors` (no number prefix — proposal form, not spec §2 form) | **PASS** — apply agent chose proposal form; Check #4 regex still accepts it; spec §2 body + §2 invariants + proposal §3.2 are inconsistent with each other (spec §2 body says `## 5. Project Anchors` but spec §2 invariants say `## Project Anchors`). WARNING-level drift in spec, not in implementation. |
| AGENTS.md self-refs to old §8/§9/§10 | `grep -n '§8\|§9\|§10' AGENTS.md` filtered to body text | Only `§8.1` (newly created table) — no stale body refs | **PASS** |
| Cross-refs to new §8 elsewhere in repo | `grep -rn '§8\.1' . --exclude-dir=.git …` | 2 hits, both inside `AGENTS.md` (lines 220, 254) — no external refs needed for v1 | **PASS** |
| Git scope (files this change touched) | `git diff main~4..main --stat` | 6 files: `AGENTS.md` (325 +), `docs/sdd-verification-skill_clean_architecture.md` (215 +), `skills/clean-architecture/SKILL.md` (204 +), `skills/clean-architecture/{assets,references,scripts}/.gitkeep` (1 + each) | **PASS** — exactly the spec-expected file set |
| Pre-existing pollution inventory | `comm -12 <(git status --porcelain \| awk '{print $2}' \| sort -u) <(this-change-files) ` | empty intersection — none of the 19 dirty files overlap with the 6 files this change touched | **PASS** |
| SKILL.md line count target 150–220 | `wc -l` | 203 | **PASS** |
| AGENTS.md total H2 sections | `grep -cE '^## [0-9]+\.' AGENTS.md` | 11 (sections §1–§11) | **PASS** |
| §8.1 / §8.2 / §8.3 subsections present | `grep -nE '^### 8\.[1-3]' AGENTS.md` | 224: `### 8.1 Available skills`; 235: `### 8.2 How they work (progressive disclosure)`; 249: `### 8.3 Adding a new skill` | **PASS** |
| AGENTS.md section ordering | `grep -nE '^## [0-9]+\.' AGENTS.md` | §1(13), §2(31), §3(66), §4(82), §5(150), §6(171), §7(197), §8(212), §9(263), §10(292), §11(306) — strictly ascending with no gaps | **PASS** |

## Findings

### CRITICAL (must fix before archive)

_None._

### WARNING (should fix but won't block)

1. **Spec §6 Check #9 regex is over-broad**
   - **Evidence**: `skills/...SKILL.md` (does not contain the check); the check command itself is `grep -E '^## (8|9|10)\. (How to work|What NOT|Quick)' AGENTS.md`. Spec source: `engram id 457` §6 item #9.
   - **Why it's a WARNING, not CRITICAL**: The regex alternation `(8|9|10)` matches ANY of those digits followed by `(How to work|What NOT|Quick)`. After renumbering, `## 9. How to work in this repo` (new §9) and `## 10. What NOT to do` (new §10) both match the regex even though they are the new (correct) headers. The spec author's intent was clearly "old headers gone". A semantically-correct grep (`grep '^## 8\. How to work'`, etc.) returns exit 1 for all three old headers.
   - **Fix recommendation**: This is a spec-level bug. The change itself is correct. No fix needed in this change. Future spec maintainers should tighten the regex (e.g. match the old prefixes only: `^## (8\. How to work|9\. What NOT|10\. Quick)`) — or list each old prefix explicitly.

2. **Spec §2 / §2-invariants / Proposal §3.2 — `Project Anchors` naming inconsistency**
   - **Evidence**: `engram id 457` §2 body line 189: `## 5. Project Anchors`; spec §2 invariants: `## Project Anchors`; `engram id 456` proposal §3.2: `## Project Anchors`. Apply chose the no-number form. `skills/clean-architecture/SKILL.md:189: ## Project Anchors`.
   - **Why it's a WARNING**: Spec §2 body and the spec's own §2 invariants contradict each other. Apply chose one of the two — the form that matches `engram id 456` proposal and satisfies acceptance check #4. Both forms would pass check #4 because its regex is `^## (Core Principle|Scoring|Project Anchors)$` (anchored to end-of-line, so `## 5. Project Anchors` would NOT match — the spec body is internally inconsistent with its own check #4).
   - **Fix recommendation**: No fix needed in this change; the implementation matches what the proposal said AND what check #4 accepts.

3. **Spec §6 Check #14 raw grep misses YAML folded-scalar phrase**
   - **Evidence**: `skills/clean-architecture/SKILL.md` lines 7–8: `port, adapter, layer, dependency direction, domain imports spring, JPA` / `entity in use case, @Autowired.`. The phrase `JPA entity in use case` straddles two lines inside a `description: >` YAML folded scalar — a raw line-grep cannot find it. Python YAML-aware parser confirms all 8 trigger phrases are present in the joined scalar value.
   - **Why it's a WARNING**: The spec's intent is "all 8 trigger phrases present in the description field". The semantic check passes. The literal regex check fails for one phrase that spans a line break.
   - **Fix recommendation**: This is a spec-level check design issue. No fix in this change. Future spec maintainers should use a YAML-aware check or test the collapsed string, not the raw lines.

4. **Pre-existing dirty tree (19 files) pollutes acceptance check #12**
   - **Evidence**: `git status --porcelain` shows 5 modified + 14 untracked files — all pre-dating this change (per `engram id 459` apply-progress discovery note #1). Intersection of dirty files with this change's touched files: EMPTY.
   - **Why it's a WARNING**: Spec §6 #12 wants `git status --porcelain` to show exactly 5 lines (4 new files + 1 modified). With pre-existing pollution the porcelain has 19 lines. None of the extra lines are caused by this change.
   - **Fix recommendation**: Stash/commit the pre-existing files in a separate change BEFORE re-running `sdd-verify`. Not blocking because this change did not introduce the pollution.

### SUGGESTION (improvement, not blocking)

1. **Two verification reports on disk** — `docs/sdd-verification-skill_clean_architecture.md` (written by Task 4 of this change per spec §3 / tasks #458 Task 4) and `docs/sdd-verify-report-skill_clean_architecture.md` (this file, written by `sdd-verify` per orchestrator convention). They serve different audiences: the in-change one is part of the change's commit history; this one is the formal `sdd-verify` output for the orchestrator. Both are by design. No action needed.

2. **`docs/sdd-verification-skill_clean_architecture.md` could be removed in a follow-up** — Once `sdd-archive` runs, the formal verify-report (this file) supersedes the in-change report. A cleanup commit could delete the in-change report for tidiness, but it is part of the change's commit `f7cff8b` and removing it would require an amendment. **No action recommended.**

3. **Spec §6 Check #6 numeric anchoring** — `grep -c '^| [1-7] |'` works today but assumes single-digit numbers. If the rubric ever grew past 9 rows the regex would break. No action today.

## Pre-existing Pollution Inventory

Files dirty at the start of `sdd-verify` (i.e. NOT introduced by `9705fe5`, `2878df4`, `86be50a`, `f7cff8b`):

**Modified (5):**
- `README.md`
- `app/src/main/resources/application.yml`
- `customer/pom.xml`
- `docs/requirements/SPEC.md`
- `shared/pom.xml`

**Untracked (14):**
- `.atl/`
- `app/src/main/resources/application-dev.yml`
- `app/src/main/resources/application-local-test.yml`
- `app/src/main/resources/application-prod.yml`
- `app/src/main/resources/application-test.yml`
- `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerDto.java`
- `customer/src/main/java/com/digalco/erp/customer/application/ports/ExternalCustomerRepository.java`
- `customer/src/main/java/com/digalco/erp/customer/application/usecase/ErrorSincronizacion.java`
- `customer/src/main/java/com/digalco/erp/customer/application/usecase/SyncCustomerUseCase.java`
- `customer/src/main/java/com/digalco/erp/customer/application/usecase/SyncCustomerUseCaseImpl.java`
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/http/controller/CustomerController.java`
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/`
- `docs/.obsidian/`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/security/`

**Verification of non-interference**: `comm -12 <(dirty files) <(this-change files)` returned empty. None of the 19 pre-existing dirty files were touched by this change's 4 commits.

## Recommendation

**Go for archive.** No CRITICAL findings. The 4 WARNINGS are spec-level issues (over-broad regex in check #9, internal inconsistency in spec §2, raw grep vs YAML folded scalar in check #14) and pre-existing environmental pollution (check #12). The implementation faithfully follows proposal #456 + spec #457 + tasks #458. Git scope is clean: 6 files touched, all expected. AGENTS.md section ordering is correct (1→11 with no gaps). Skill structure is correct (frontmatter + body in target size range, all 8 trigger phrases present per YAML-aware parse, all required sections present).

`sdd-archive` may proceed.