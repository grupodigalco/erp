# Archive — `skill_clean_architecture`

## Change

**Name:** `skill_clean_architecture`
**Type:** Documentation-only (no Java, no Maven, no ADR changes)
**Dates:** 2026-09-11 (all 4 commits in a single session)
**Branch:** `main`

### Commits

| Hash | Message |
|------|---------|
| `9705fe5` | `chore(skills): scaffold clean-architecture skill folder` |
| `2878df4` | `docs(skills): add clean-architecture SKILL.md (203 lines)` |
| `86be50a` | `docs(agents): add §8 Agent Skills index and renumber (325 lines)` |
| `f7cff8b` | `chore(sdd): add skill_clean_architecture verification report` |

---

## Intent

Create the first project-scoped Agent Skill (`clean-architecture`) inside the `erp` repo, establishing the pattern `AGENTS.md §8` will use to index future skills. The skill encodes Clean Architecture rules (ADR-002 §5) as an on-demand loadable diagnostic tool for AI agents, with a scoring rubric, concept sections, and project-anchors that reference (not duplicate) canonical docs. Also insert the `## 8. Agent Skills (load on demand)` section into `AGENTS.md` and renumber the existing §8–§10 → §9–§11.

---

## Scope shipped

- `skills/clean-architecture/SKILL.md` — 203-line YAML-frontmatter skill with one-line trigger, `## Core Principle`, `## Scoring` (7-row rubric), four numbered concept sections (`### 1. The Three Layers` through `### 4. Where new code belongs`), and `## Project Anchors` referencing canonical docs.
- `skills/clean-architecture/scripts/.gitkeep` — reserved for agentskills.io v2.
- `skills/clean-architecture/references/.gitkeep` — reserved for agentskills.io v2.
- `skills/clean-architecture/assets/.gitkeep` — reserved for agentskills.io v2.
- `AGENTS.md` — new `## 8. Agent Skills (load on demand)` with §8.1 (3-row skill table), §8.2 (progressive disclosure explanation), §8.3 (how to add a new skill). Existing §8–§10 renumbered to §9–§11. Total sections: 11 (was 10).
- `docs/sdd-verification-skill_clean_architecture.md` — Task 4 verification report.

---

## Scope NOT shipped

- `tdd-strict` skill (future — appears as `*(future)*` placeholder in §8.1).
- `swagger-contracts` skill (future — appears as `*(future)*` placeholder in §8.1).
- Any scripts, reference docs, or assets inside the skill subfolders (reserved for v2).
- Modification of `ADR-002`, `SPEC.md`, or any Java module.
- Wiring into `opencode.json` (AGENTS.md is the discovery surface).
- Translated version of the skill.

---

## Artifacts (engram)

| Phase | topic_key | id |
|-------|-----------|-----|
| explore | `sdd/skill_clean_architecture/explore` | 455 |
| proposal | `sdd/skill_clean_architecture/proposal` | 456 |
| spec | `sdd/skill_clean_architecture/spec` | 457 |
| tasks | `sdd/skill_clean_architecture/tasks` | 458 |
| apply-progress | `sdd/skill_clean_architecture/apply-progress` | 459 |
| verify-report | `sdd/skill_clean_architecture/verify-report` | 460 |
| archive-report | `sdd/skill_clean_architecture/archive-report` | (this save) |

---

## Files on disk

| Path | Role | Status |
|------|------|--------|
| `skills/clean-architecture/SKILL.md` | Agent skill (YAML frontmatter + body) | **Created** |
| `skills/clean-architecture/scripts/.gitkeep` | Reserved subfolder placeholder | **Created** |
| `skills/clean-architecture/references/.gitkeep` | Reserved subfolder placeholder | **Created** |
| `skills/clean-architecture/assets/.gitkeep` | Reserved subfolder placeholder | **Created** |
| `AGENTS.md` | Agent instruction index (new §8 + renumbered §9–§11) | **Modified** (+325 lines) |
| `docs/sdd-verification-skill_clean_architecture.md` | Task 4 verification report | **Created** |

**Final state:**
- SKILL.md line count: **203** (within spec target 150–220)
- AGENTS.md section count: **11** (was 10, new §8 inserted)

---

## Pre-existing dirty tree

The following files were dirty before this change began and were **NOT touched** by any of the 4 commits. Future sessions should address these.

**Modified (5):**
- `README.md`
- `app/src/main/resources/application.yml`
- `customer/pom.xml`
- `docs/requirements/SPEC.md`
- `shared/pom.xml`

**Untracked (14):**
- `.atl/` (directory)
- `app/src/main/resources/application-{dev,local-test,prod,test}.yml` (4 files)
- `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerDto.java`
- `customer/src/main/java/com/digalco/erp/customer/application/ports/ExternalCustomerRepository.java`
- `customer/src/main/java/com/digalco/erp/customer/application/usecase/ErrorSincronizacion.java`
- `customer/src/main/java/com/digalco/erp/customer/application/usecase/SyncCustomerUseCase.java`
- `customer/src/main/java/com/digalco/erp/customer/application/usecase/SyncCustomerUseCaseImpl.java`
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/http/controller/CustomerController.java`
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/` (directory)
- `docs/.obsidian/` (directory)
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/security/` (directory)

**Non-interference confirmed:** Intersection of dirty files with this change's 6 files is empty.

---

## Verification outcome

**Verdict: PASS_WITH_WARNINGS**

| Severity | Count |
|----------|-------|
| CRITICAL | 0 |
| WARNING | 4 |
| SUGGESTION | 2 |

### WARNINGS (spec imperfections — fix in separate change)

1. **Spec §6 Check #9 regex is over-broad** — regex `^## (8|9|10)\\. (How to work|What NOT|Quick)` matches both old and new header prefixes. Old headers confirmed absent by semantic grep. Spec issue, not implementation.
2. **`## 5. Project Anchors` vs `## Project Anchors` inconsistency** — spec body says `## 5. Project Anchors` but spec invariants/check #4 require unnumbered `## Project Anchors`. Apply chose unnumbered form (satisfies check). Spec self-contradiction.
3. **Spec §6 Check #14 raw grep vs YAML folded scalar** — `JPA entity in use case` spans a YAML `>` folded-scalar line break. Raw grep misses it; YAML-aware parse finds all 8/8 phrases. Spec regex design issue.
4. **Pre-existing dirty tree (19 files) pollutes Check #12** — `git status --porcelain` shows 19 dirty files, not the spec's expected 5. Environmental noise predating this change. Non-interference confirmed.

### SUGGESTIONS

1. Two verification reports on disk (`docs/sdd-verification-skill_clean_architecture.md` from Task 4 + this change's formal `sdd-verify` output) — by design; consolidate in a future hygiene change.
2. Spec §6 Check #6 numeric anchoring `^| [1-7] |` breaks past 9 rubric rows — not relevant today.

---

## Follow-ups

> These are the known spec imperfections surfaced by `sdd-verify`. Each should be addressed in a separate documentation-only change.

1. **[WARNING-1] Tighten Spec §6 Check #9 regex** — the regex `^## (8|9|10)\\. (How to work|What NOT|Quick)` is over-broad. Fix: use alternation anchored to the old prefixes only, e.g. `^## (8\\. How|9\\. What|10\\. Quick)`. Create a `fix-spec-check-regexes` change.

2. **[WARNING-2] Resolve `## 5. Project Anchors` vs `## Project Anchors` spec contradiction** — spec body says numbered `## 5.` but invariants say unnumbered. Choose one form consistently. Apply chose unnumbered. Create a `fix-spec-anchors-naming` change.

3. **[WARNING-3] Make Spec §6 Check #14 YAML-aware** — replace raw-grep trigger-phrase check with a Python/YAML parser that joins the folded scalar before matching. Create a `fix-spec-yaml-trigger-check` change.

4. **[WARNING-4] Commit or stash pre-existing dirty tree (19 files)** — the 5 modified + 14 untracked files predate this change. Create a `hygiene-pre-existing-dirty-tree` change to commit or stash them so future `sdd-verify` runs are clean.

5. **[SUGGESTION-1] Consolidate verification reports** — two verification report files exist (`docs/sdd-verification-skill_clean_architecture.md` from Task 4 and the formal `sdd-verify` output). Decide which is canonical and remove the other, or merge them.

6. **[SUGGESTION-2] Fix Spec §6 Check #6 numeric anchoring** — `^| [1-7] |` breaks if rubric grows beyond 9 rows. Change to `^\\| [0-9]+ \\|`. Low priority.

---

*Archive produced by `sdd-archive` sub-agent. All 6 engram artifacts preserved. No code, no Maven, no ADR changes.*
