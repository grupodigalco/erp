# Tasks: `wingest_postal_codes` — Postal Code Lookup (Postal Code Entries)

> **T-C8 added 2026-09-21 — mechanical rename refactor per user correction**
> (all postal-codes identifiers renamed from Spanish to English; no behavior change;
> Given/When/Then scenario text in Spanish is unchanged per AGENTS.md §3)

> **T-C9 added 2026-09-21 — structural correction (reference-data projection)**
> (lookup is reference data, not domain logic; output moved to `infrastructure/projection/`,
> port renamed to `ExternalPostalCodeQuery`, AGENTS.md §2.1 + ADR-005 amended;
> behaviour unchanged — pure structural refactor)

> Change: `wingest_postal_codes`
> Artifact store: **openspec** — file: `openspec/wingest_postal_codes/tasks.md`
> TDD mode: **ACTIVE** (AGENTS.md §5)
> Delivery mode: **commits-only** (work-unit-commits skill — each task = one work-unit commit)
> Total LoC estimate: ~1,365 (per design §14)
> Commit groups: 10 (C0–C7 with C3 and C4 split into sub-commits) + T-C8 rename commit
> Cite: spec.md scenarios 1–8 + design.md §9 commit table

---

## Review Workload Forecast

| Field | Value |
|-------|-------|
| Estimated changed lines | ~1,365 (production + test, excludes generated files) |
| 400-line budget risk | Low (per commit) — heaviest commit C4a at ~340 LoC; total unified change is ~3× the budget but split into 10 reviewable commits |
| Chained PRs recommended | Yes (commits-only mode; work-unit commits ARE the slices — no chained PRs in interactive flow) |
| Suggested split | 10 work-unit commits, in order: C0 → C1 → C2 → C3a → C3b → C4a → C4b → C5 → C6 → C7 |
| Delivery strategy | ask-on-risk |
| Chain strategy | size-exception (unified change > 400 LoB; per-commit decision is "under budget" but the union exceeds; design §14 already split into 10 sub-budget commits) |
| Decision needed before apply | Yes — user already approved the design §14 commit split in the launch prompt; orchestrator proceeds commit-by-commit |

Decision needed before apply: Yes
Chained PRs recommended: No (commits-only mode — commits are the work units)
Chain strategy: size-exception (per-commit under budget; union exceeds budget; user accepted the design §14 split)
400-line budget risk: Low

### Per-commit evidence rows

| Task | Goal | Likely PR / commit | Focused test command | Runtime harness | Rollback boundary |
|------|------|--------------------|---------------------|-----------------|-------------------|
| T-C0 | Document the cross-ERP adapter precedent | commit `docs(shared,adr): ADR-005 …` | `markdownlint docs/architecture/adr/ADR-005-*.md` (N/A if no lint configured) | N/A — doc-only, no runtime boundary | `git reset --hard HEAD~1` removes only ADR-005 |
| T-C1 | Add JPA + test deps + 4 package-info skeletons | commit `chore(shared): add spring-data-jpa + h2 (test) + module skeleton` | `./mvnw -pl shared -am compile` | `./mvnw -pl shared -am compile` exits 0 | `git reset --hard HEAD~1` reverts pom.xml + 4 package-info |
| T-C2 | Domain VOs with red-first invariant tests | commit `feat(shared): domain VOs …` | `./mvnw -pl shared test` | `./mvnw -pl shared test` reports ≥ 5 tests passing per VO class | `git reset --hard HEAD~1` reverts 3 VOs + 3 test classes + 2 exceptions |
| T-C3a | Port + sealed error + use case interface | commit `feat(shared): ExternalPostalCodeQuery port + PostalCodeError + use case interface` | `./mvnw -pl shared compile` (interfaces compile, sealed type accepted) | `./mvnw -pl shared compile` exits 0 | `git reset --hard HEAD~1` reverts 3 interface files + 2 package-info |
| T-C3b | Cascade orchestrator impl + 8-scenario Mockito tests | commit `feat(shared): LocatePostalCodeUseCaseImpl cascade orchestrator + 8-scenario Mockito tests` | `./mvnw -pl shared test -Dtest=LocatePostalCodeUseCaseImplTest` | `./mvnw -pl shared test` reports 8 scenarios passing | `git reset --hard HEAD~1` reverts impl + test class |
| T-C4a | Entity + converter + H2 mapping IT (10 scenarios) | commit `feat(shared,wingest-postal-codes): PostalCodesEntity + TrimmedStringConverter + H2 mapping IT` | `./mvnw -pl shared verify -Dtest=PostalCodesEntityMappingIT` | `./mvnw -pl shared verify` runs IT green | `git reset --hard HEAD~1` reverts entity + converter + IT + Mother + test config + application-test.yml + logback-test.xml |
| T-C4b | Mapper + unit test (5 scenarios) | commit `feat(shared,wingest-postal-codes): PostalCodesEntityMapper + unit test` | `./mvnw -pl shared test -Dtest=PostalCodesEntityMapperTest` | `./mvnw -pl shared test` reports ≥ 5 tests passing | `git reset --hard HEAD~1` reverts mapper + test + package-info |
| T-C5 | Spring Data repo + adapter + 7 adapter unit tests | commit `feat(shared,wingest-postal-codes): PostalCodesJpaRepository + WingestPostCodeQueryAdapter + adapter unit tests` | `./mvnw -pl shared verify -Dtest=WingestPostCodeQueryAdapterTest` | `./mvnw -pl shared verify` reports 7 adapter tests passing; IT re-verifies (already green from C4a) | `git reset --hard HEAD~1` reverts repo + adapter + test + package-info |
| T-C6 | Wiring `@Bean` for `LocatePostalCodeUseCase` | commit `feat(shared,wingest-postal-codes): SharedConfiguration @Bean wiring` | `./mvnw -pl shared,app compile` | `./mvnw -pl app spring-boot:run` boots (smoke: `/actuator/health` returns UP) | `git reset --hard HEAD~1` reverts `SharedConfiguration` + package-info |
| T-C7 | AGENTS.md / README touch-ups (follow-up placeholder) | commit `docs(shared): AGENTS.md §2 + README touch-ups` | `./mvnw -pl shared compile` (doc-only, smoke build to confirm no broken refs) | N/A — doc-only | `git reset --hard HEAD~1` reverts doc-only diff |

**No commit crosses the 400-line review boundary.** C4a at ~340 LoC is the heaviest.

---

## Ordering and parallelism

Execution order (top to bottom — each task depends on the prior):

```
T-C0 → T-C1 → T-C2 → T-C3a → T-C3b → T-C4a → T-C4b → T-C5 → T-C6 → T-C7
```

**Parallelism**: none. The chain is strictly sequential because:
- T-C0 must land before T-C1 (ADR-005 documents the `shared/infrastructure/external/wingest/` precedent the chore materialises).
- T-C1 must compile before T-C2 (VOs are pure Java but `JPA jar` must resolve).
- T-C2's VOs are required by T-C3a's port signatures (`ExternalPostalCodeQuery` takes `Country` and `PostalCode`).
- T-C3a's interface is the mocking target for T-C3b's Mockito tests.
- T-C3b's cascade orchestrates the port — T-C4a's JPA adapter implements the same port.
- T-C4a's entity is the input to T-C4b's mapper.
- T-C4b's mapper is required by T-C5's adapter (`WingestPostCodeQueryAdapter` calls `PostalCodesEntityMapper.toDomain`).
- T-C5's `@Component` is the wiring target for T-C6's `@Bean` for `LocatePostalCodeUseCase`.
- T-C7 is doc-only and could run in parallel with T-C5/T-C6 — but per AGENTS.md §5 it is a follow-up placeholder and out of scope for the unified change.

No task pair can be safely parallelised.

---

## Checkpoints (per task)

| Task | Verification MUST be green before the next task starts |
|------|-------------------------------------------------------|
| T-C0 | `git status` clean; ADR-005 cross-references design.md + spec.md |
| T-C1 | `./mvnw -pl shared -am compile` returns exit 0 |
| T-C2 | `./mvnw -pl shared test` green; `PostalCodeTest`, `CountryTest`, `PostalCodeProjectionTest` all pass |
| T-C3a | `./mvnw -pl shared compile` green; `ExternalPostalCodeQuery` + `PostalCodeError` + `LocatePostalCodeUseCase` compile |
| T-C3b | `./mvnw -pl shared test` green; `LocatePostalCodeUseCaseImplTest` reports 8 scenarios passing |
| T-C4a | `./mvnw -pl shared verify` green; `PostalCodesEntityMappingIT` reports 10 scenarios passing |
| T-C4b | `./mvnw -pl shared test` green; `PostalCodesEntityMapperTest` reports ≥ 5 tests passing |
| T-C5 | `./mvnw -pl shared verify` green; `WingestPostCodeQueryAdapterTest` reports 7 scenarios passing AND `PostalCodesEntityMappingIT` still green |
| T-C6 | `./mvnw -pl shared,app compile` green; smoke run boots Spring context (no `NoSuchBeanDefinitionException` for `LocatePostalCodeUseCase`) |
| T-C7 | `git status` clean; doc diff reviewed for "no business logic in shared" stale phrasing |
| T-C9 | `./mvnw -pl shared compile` green; `./mvnw -pl shared verify` green; the structural-rename grep (using the four pre-T-C9 identifier forms) returns empty across `shared/src`, `openspec/wingest_postal_codes`, `docs/architecture/adr/ADR-005*.md`, and `AGENTS.md`; AGENTS.md §2.1 contains the projection-exception clause; ADR-005 contains the "Reference-data projections" section. Behaviour unchanged — pure structural refactor. |

---

## Apply-progress checkpoints (sdd-apply MUST save after each task)

After completing each task, `sdd-apply` MUST call `mem_save` with:

- **topic_key**: `sdd/wingest_postal_codes/apply-progress`
- **type**: `architecture` (this is the apply-phase evidence ledger — not a human-written decision)
- **capture_prompt**: `false` (automated artifact per Engram protocol)
- **content**:
  - task ID completed (e.g. `T-C4a`)
  - git commit hash (`git rev-parse HEAD`)
  - verification command + exit code (e.g. `./mvnw -pl shared verify` → `BUILD SUCCESS, Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`)
  - risks encountered (e.g. `H2 COLLATE behaviour required SQL-boundary UPPER()`)
  - blockers for next task (none / name them)
  - LoC delta of the work-unit commit (`git diff --stat HEAD~1` → final line)

On resume (compaction / new session), `sdd-apply` MUST:

1. `mem_search query="sdd/wingest_postal_codes/apply-progress"` → find latest observation.
2. `mem_get_observation id=<found-id>` → read full progress.
3. Resume from the **next** task ID (do NOT re-run a green task).

---

## Strict TDD forwarding (for sdd-apply prompt)

`/Users/apple/workspace/erp/openspec/wingest_postal_codes/tasks.md` MUST be quoted
verbatim in the `sdd-apply` prompt. The orchestrator MUST also include this block:

> **STRICT TDD MODE IS ACTIVE** (per AGENTS.md §5). Test runner: `./mvnw test`
> (unit) + `./mvnw verify` (unit + IT). You MUST follow the red → green → refactor
> cycle. Write the failing test first; observe it fail (e.g. compile error in test,
> failing assertion, or missing bean); then implement; observe it pass; then refactor.
> Do NOT skip steps. Do NOT write production code without a red test demanding it.
> For C3a (interfaces + sealed type) and C6 (C1, wiring), the red phase is
> "compile fails without the file" — confirm with `./mvnw -pl shared compile`
> before adding the production file. For C0 (ADR-005 prose) the test is
> `markdownlint` (if configured) or "doc renders without broken cross-refs". For C1
> (chore) the test is `./mvnw -pl shared -am compile` succeeds after the pom edit.

---

## Phase 1: Documentation & Dependency Foundation (C0 + C1)

### T-C0 — ADR-005: Cross-ERP Lookup Adapter Convention

- **Title (commit subject)**: `docs(shared,adr): ADR-005 cross-ERP lookup adapter convention + shared scope note`
- **Commit group mapping**: C0
- **Dependencies**: none
- **Files to create/modify**:
  - NEW: `docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md` (FQCN above)
  - This file is documentation only; **not a Maven project source**
- **LoC estimate**: ~80 (prose)
- **TDD ordering**:
  - **RED**: not applicable (doc-only). Verification = manual review of the ADR
    against design.md §10.3 outline + spec.md §"Open verifications" item 3.
  - **GREEN**: produce the ADR Markdown following the outline in design §10.3
    (Context, Decision, Cross-module adapter pattern, Why NOT a per-module pattern,
    Consequences, Review criteria).
  - **REFACTOR**: tighten prose after review; ensure ADR cross-links
    `ADR-004 §2.2` and `ADR-004 §2.3`.
- **Acceptance criteria**:
  - [ ] File exists at `docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md`.
  - [ ] Section outline matches design §10.3 (6 sections).
  - [ ] Cross-references to `ADR-004 §2.2` and `ADR-004 §2.3` are present.
  - [ ] ADR documents the `@ConditionalOnProperty(name = "erp.shared.postalCodes.adapter", havingValue = "wingest|sqlpyme")` selection mechanism.
  - [ ] AGENTS.md §8.1 table is unchanged (no skill entry yet for ADR-005).
- **Verification command**:
  - `ls docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md` — file exists.
  - `grep -c '^## ' docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md` → ≥ 6 (Context, Decision, Pattern, Why not, Consequences, Review criteria).
  - `grep -c 'ADR-004' docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md` → ≥ 2.
  - `git status` → only the new ADR file modified.
- **Evidence to record**:
  - `git rev-parse HEAD` (commit hash).
  - `git show --stat HEAD` → confirms only the ADR file was added.
  - Verification command output (above).
- **Risk**: low. Doc-only; precedent-setting risk mitigated by §10.3 outline.
- **Rollback**: `git reset --hard HEAD~1` — single commit reverts cleanly; no code touched.

---

### T-C1 — Shared module deps + 4 package-info skeletons

- **Title (commit subject)**: `chore(shared): add spring-data-jpa + h2 (test) + module skeleton (package-infos)`
- **Commit group mapping**: C1
- **Dependencies**: T-C0
- **Files to create/modify**:
  - MODIFY: `/Users/apple/workspace/erp/shared/pom.xml` — add `spring-boot-starter-data-jpa` (runtime, no version — managed by parent BOM), `spring-boot-starter-test`, `spring-boot-data-jpa-test`, `spring-boot-jdbc-test`, `com.h2database:h2` (test scope, inherited versions from parent BOM).
  - NEW: `shared/src/main/java/com/digalco/erp/shared/application/ports/package-info.java`
  - NEW: `shared/src/main/java/com/digalco/erp/shared/application/usecase/package-info.java`
  - NEW: `shared/src/main/java/com/digalco/erp/shared/infrastructure/config/package-info.java`
  - NEW: `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/package-info.java`
  - NEW: `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/package-info.java`
- **LoC estimate**: ~25 (deps block + 5 package-info stubs × ~3 LoC each)
- **TDD ordering**:
  - **RED**: `./mvnw -pl shared compile` succeeds today (sanity). Then add
    `spring-boot-starter-data-jpa` and re-run: green. Adding the package-info files
    is non-prose; the "test" is that the packages compile and are discoverable.
  - **GREEN**: add the 4 deps and 5 package-infos; `./mvnw -pl shared -am compile`
    exits 0.
  - **REFACTOR**: confirm no hardcoded versions snuck in (`grep -r '<version>' shared/pom.xml` returns nothing new).
- **Acceptance criteria**:
  - [ ] `shared/pom.xml` has 5 new `<dependency>` entries (1 runtime JPA + 4 test deps).
  - [ ] NO `<version>` tags in the 5 new deps (parent BOM owns them).
  - [ ] 5 new `package-info.java` files exist under `shared/src/main/java/com/digalco/erp/shared/`.
  - [ ] `./mvnw -pl shared -am compile` exits 0 (BUILD SUCCESS).
  - [ ] `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/` directory tree exists.
- **Verification command**:
  - `./mvnw -pl shared -am compile` → BUILD SUCCESS.
  - `grep -c '<version>' shared/pom.xml` — must NOT increase (5 new deps have no version).
  - `find shared/src/main/java -name package-info.java` → reports 5 new files in `application/{ports,usecase}/` and `infrastructure/{config,external,external/wingest}/`.
- **Evidence to record**:
  - `./mvnw -pl shared -am compile` output (BUILD SUCCESS).
  - `git rev-parse HEAD` commit hash.
  - `git show --stat HEAD~1..HEAD -- shared/pom.xml | tail -5` — confirms the 5 deps.
- **Risk**: medium (precedent shift; AGENTS.md §1 forbids hardcoded versions).
- **Rollback**:
  - `git reset --hard HEAD~1` reverts `shared/pom.xml` + 5 package-info files.
  - If sibling `app/pom.xml` started failing on missing deps, run `./mvnw -pl app compile` to confirm; if so, run `mvn install -pl shared -am -DskipTests` to refresh the local repo after the revert.

---

## Phase 2: Domain Layer (C2)

### T-C2 — Domain VOs (PostalCode, Country, PostalCodeProjection) with invariant tests

- **Title (commit subject)**: `feat(shared): domain VOs (PostalCode, Country, PostalCodeProjection) with invariant tests`
- **Commit group mapping**: C2
- **Dependencies**: T-C1
- **Files to create/modify**:
  - NEW: `shared/src/main/java/com/digalco/erp/shared/domain/exception/InvalidPostalCodeException.java`
  - NEW: `shared/src/main/java/com/digalco/erp/shared/domain/exception/InvalidCountryException.java`
  - NEW: `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/PostalCode.java`
  - NEW: `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/Country.java`
  - NEW: `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/PostalCodeProjection.java`
  - NEW: `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/PostalCodeTest.java`
  - NEW: `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/CountryTest.java`
  - NEW: `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/PostalCodeProjectionTest.java`
- **LoC estimate**: ~150 (3 records + 2 exceptions + 3 test classes; per design §14)
- **TDD ordering** (RED-first per AGENTS.md §5):
  - **RED**: Write `PostalCodeTest`, `CountryTest`, `PostalCodeProjectionTest` BEFORE the production
    classes. Each test imports the VO class — `./mvnw -pl shared test` fails with
    `cannot find symbol: class PostalCode` (compile failure). This is the red.
  - **GREEN**: implement the 2 exceptions (`InvalidPostalCodeException extends
    DomainException`, `InvalidCountryException extends DomainException`), then the 3
    records. Compact constructors enforce invariants (length ∈ [1,10] trimmed;
    length = 3 + `[A-Z0-9]{3}` upper-cased; `requireNonNull` on `PostalCodeProjection` components).
    `./mvnw -pl shared test` → all tests pass.
  - **REFACTOR**: confirm zero framework imports in `domain/` (per
    clean-architecture skill diagnostic 1); extract a private helper for the
    3-char regex if useful.
- **Acceptance criteria**:
  - [ ] All 3 records exist at the FQCNs above.
  - [ ] `PostalCode` rejects null / empty / length > 10 / whitespace-only; trims on construction; equality holds across padded forms.
  - [ ] `Country` rejects null / wrong length / non-alphanumeric; auto-upper-cases; trims.
  - [ ] `PostalCodeProjection` rejects null components; round-trip + record equality works.
  - [ ] 2 exceptions (`InvalidPostalCodeException`, `InvalidCountryException`) extend `DomainException`.
  - [ ] `grep -r 'org.springframework\|jakarta.persistence' shared/src/main/java/com/digalco/erp/shared/domain/` returns empty (clean-architecture skill diagnostic 1).
  - [ ] At least 5 tests per VO (per design §4.5 / spec §"Verification anchors").
- **Verification command**:
  - `./mvnw -pl shared test` → BUILD SUCCESS; `Tests run: ≥ 15, Failures: 0, Errors: 0, Skipped: 0`.
  - `grep -r 'org.springframework\|jakarta.persistence' shared/src/main/java/com/digalco/erp/shared/domain/` returns empty.
- **Evidence to record**:
  - `./mvnw -pl shared test` full output (test count, 0 failures).
  - `git rev-parse HEAD` commit hash.
  - The grep command output (empty).
- **Risk**: low; pure Java, no Spring context. Risk mitigated by clean-architecture diagnostic 1 check.
- **Rollback**: `git reset --hard HEAD~1` — single commit reverts 5 production files + 3 test files; safe.

---

## Phase 3: Application Layer (C3a + C3b)

### T-C3a — Port + sealed error + use case interface

- **Title (commit subject)**: `feat(shared): ExternalPostalCodeQuery port + PostalCodeError + use case interface`
- **Commit group mapping**: C3a
- **Dependencies**: T-C2 (port uses `Country`, `PostalCode`, `PostalCodeProjection`)
- **Files to create/modify**:
  - NEW: `shared/src/main/java/com/digalco/erp/shared/application/ports/ExternalPostalCodeQuery.java`
  - NEW: `shared/src/main/java/com/digalco/erp/shared/application/usecase/PostalCodeError.java`
  - NEW: `shared/src/main/java/com/digalco/erp/shared/application/usecase/LocatePostalCodeUseCase.java`
- **LoC estimate**: ~70 (3 interface files; per design §14)
- **TDD ordering**:
  - **RED**: production-first commit. The "red" step is the compilation absence:
    `./mvnw -pl shared compile` works today but the public API surface is missing.
    Verification of the red state: `grep -r 'ExternalPostalCodeQuery' shared/src/main/java`
    returns empty before the commit lands.
  - **GREEN**: implement the 3 files per design §5.1 / §5.3. Three port methods
    (`findByFullCode`, `findByPrefix`, `findByCountry`); sealed
    `PostalCodeError` with `NotFound` / `ValidationError` / `TechnicalError` records;
    use case interface `Result<PostalCodeProjection, PostalCodeError> execute(Country, PostalCode)`.
    `./mvnw -pl shared compile` exits 0.
  - **REFACTOR**: confirm signatures use domain types only (no `String` outside VOs,
    no JPA annotations); `grep` verification anchors #8 + #10 (clean-architecture
    skill diagnostic 2 + 8).
- **Acceptance criteria**:
  - [ ] `ExternalPostalCodeQuery` declares exactly 3 methods, each returning `Result<Optional<PostalCodeProjection>, PostalCodeError>` with `Country` + `PostalCode` / `String prefixTwoDigits` / `Country` arguments.
  - [ ] `PostalCodeError` is a sealed interface permitting exactly `NotFound`, `ValidationError(String)`, `TechnicalError(String)`.
  - [ ] `LocatePostalCodeUseCase` declares `Result<PostalCodeProjection, PostalCodeError> execute(Country, PostalCode)`.
  - [ ] No imports of `infrastructure.*` in any of the 3 files (clean-architecture skill diagnostic 2).
  - [ ] No `String` raw types in port signatures (only domain VOs and standard library types).
  - [ ] `./mvnw -pl shared compile` exits 0.
- **Verification command**:
  - `./mvnw -pl shared compile` → BUILD SUCCESS.
  - `grep -r 'com.digalco.erp.shared.infrastructure' shared/src/main/java/com/digalco/erp/shared/application/` returns empty.
  - `grep -r 'String ' shared/src/main/java/com/digalco/erp/shared/application/ports/ExternalPostalCodeQuery.java` returns empty (only `String prefixTwoDigits` parameter on `findByPrefix` is allowed).
- **Evidence to record**:
  - `./mvnw -pl shared compile` output (BUILD SUCCESS).
  - `git rev-parse HEAD` commit hash.
  - The two `grep` outputs.
- **Risk**: low. No implementations yet; interfaces have no behavior to test beyond compile-time.
- **Rollback**: `git reset --hard HEAD~1` reverts the 3 interface files; safe.

---

### T-C3b — Cascade orchestrator impl + 8-scenario Mockito tests

- **Title (commit subject)**: `feat(shared): LocatePostalCodeUseCaseImpl cascade orchestrator + 8-scenario Mockito tests`
- **Commit group mapping**: C3b
- **Dependencies**: T-C3a (impl uses the port; tests mock the port)
- **Files to create/modify**:
  - NEW: `shared/src/main/java/com/digalco/erp/shared/application/usecase/LocatePostalCodeUseCaseImpl.java`
  - NEW: `shared/src/test/java/com/digalco/erp/shared/application/usecase/LocatePostalCodeUseCaseImplTest.java`
- **LoC estimate**: ~310 (impl ~50 + test ~260; per design §14)
- **TDD ordering** (RED-first per AGENTS.md §5):
  - **RED**: write `LocatePostalCodeUseCaseImplTest` BEFORE the impl. Use Mockito
    (`@Mock ExternalPostalCodeQuery repo`). 8 test methods per spec §"Verification
    anchors" #1–#6 + design §5.2:
    1. `paso1_resuelve_y_no_cascada` — exact match returns Ok, port called once.
    2. `cascada_a_prefijo_dos_digitos` — exact empty, prefix hit, port called twice.
    3. `cascada_a_prefijo_con_variante_E` — asserts step-2 invocation with `'15'`.
    4. `countryFallbackFindsEntry` — exact empty, prefix empty, country hit, port called thrice.
    5. `sin_resultados_devuelve_NotFound` — all three empty → `Result.Error(NotFound)`.
    6. `postalCode_null_no_invoke_puerto` — null input, `verify(repo, never())` for all 3 methods.
    7. `propagatesTechnicalError_onStep1` — Step 1 returns `Error(TechnicalError)` → propagate without cascading.
    8. `propagatesTechnicalError_onStep2` — Step 1 empty + Step 2 `Error(TechnicalError)` → propagate.
    Test class fails to compile (impl missing) — `./mvnw -pl shared test` errors with `cannot find symbol: class LocatePostalCodeUseCaseImpl`.
  - **GREEN**: implement `LocatePostalCodeUseCaseImpl` per design §5.2 pseudocode:
    null guard → step 1 → step 2 (prefix = first 2 chars) → step 3 → NotFound. Wrap
    port calls with `Result.Ok`/`Result.Error` propagation; short-circuit on
    TechnicalError. `./mvnw -pl shared test` → all 8 tests pass.
  - **REFACTOR**: extract a private `private static String prefijo(PostalCode)` helper
    (or inline the `substring(0, 2)`); verify no `System.out.println` slipped in
    (use SLF4J if logging).
- **Acceptance criteria**:
  - [ ] `LocatePostalCodeUseCaseImpl` implements the 3-step cascade exactly as in design §5.2.
  - [ ] 8 test methods (above) all pass.
  - [ ] `Mockito.verify(repo, never())` for all 3 port methods passes when `postalCode == null`.
  - [ ] On `TechnicalError`, the cascade halts (verify `findByPrefix` and `findByCountry` are NEVER invoked after step-1 error).
  - [ ] `./mvnw -pl shared test -Dtest=LocatePostalCodeUseCaseImplTest` reports `Tests run: 8, Failures: 0, Errors: 0, Skipped: 0`.
  - [ ] No imports of `org.springframework.*` in `LocatePostalCodeUseCaseImpl.java` (Spring-free impl).
- **Verification command**:
  - `./mvnw -pl shared test -Dtest=LocatePostalCodeUseCaseImplTest` → 8 tests pass.
  - `./mvnw -pl shared test` (full module) → BUILD SUCCESS.
  - `grep -r 'org.springframework' shared/src/main/java/com/digalco/erp/shared/application/usecase/LocatePostalCodeUseCaseImpl.java` returns empty.
- **Evidence to record**:
  - `./mvnw -pl shared test -Dtest=LocatePostalCodeUseCaseImplTest` full output (8 tests passing).
  - `git rev-parse HEAD` commit hash.
- **Risk**: medium. The cascade decision tree is the core behavior; any off-by-one (e.g., calling step 3 after TechnicalError) silently breaks SQLpyme-readiness. Mitigation: explicit Mockito `verify(repo, times(N))` per scenario.
- **Rollback**: `git reset --hard HEAD~1` reverts impl + test class; safe. Cascade tests provide safety net for any future regression.

---

## Phase 4: Infrastructure Layer (C4a + C4b)

### T-C4a — Entity + converter + H2 mapping IT (10 scenarios)

- **Title (commit subject)**: `feat(shared,wingest-postal-codes): PostalCodesEntity + TrimmedStringConverter + H2 mapping IT`
- **Commit group mapping**: C4a (heaviest commit at ~340 LoC)
- **Dependencies**: T-C2 (entity references `PostalCodeProjection`? No — entity is the JPA mirror; the mapper from entity to domain lands in C4b. Entity is standalone.)
- **Files to create/modify**:
  - NEW: `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/converter/TrimmedStringConverter.java` — duplicate of customer's (`/Users/apple/workspace/erp/customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/converter/TrimmedStringConverter.java` — read-only reference).
  - NEW: `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/converter/package-info.java`
  - NEW: `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/PostalCodesEntity.java` — 5 columns, `@Id` on CODPOS, `@Convert(TrimmedStringConverter.class)` on `CODPOS`, `PAIS`, `CODPAIS`. Safe defaults constructor.
  - NEW: `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/package-info.java` — mirror customer's package-info conventions (read-only reference: `/Users/apple/workspace/erp/customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/entity/package-info.java`).
  - NEW: `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/converter/TrimmedStringConverterTest.java` — mirror customer's converter test.
  - NEW: `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/PostalCodesEntityMother.java` — Object-Mother builder.
  - NEW: `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/PostalCodesEntityMappingIT.java` — `@DataJpaTest` + H2 IT, 10 scenarios per design §7.2.
  - NEW: `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/SharedJpaTestConfiguration.java` — empty `@SpringBootConfiguration @EnableAutoConfiguration`.
  - NEW: `shared/src/test/resources/application-test.yml` — H2 in-memory, `MODE=MSSQLServer`, `ddl-auto: create-drop`, `H2Dialect`. Mirror `/Users/apple/workspace/erp/customer/src/test/resources/application-test.yml` (read-only reference).
  - NEW: `shared/src/test/resources/logback-test.xml` — `org.hibernate.SQL` DEBUG, mirror customer's.
- **LoC estimate**: ~340 (entity ~50 + converter ~30 + IT ~150 + Mother ~30 + test config ~20 + yml ~15 + logback ~15 + package-infos ~10; per design §14)
- **TDD ordering** (RED-first per AGENTS.md §5):
  - **RED**: write `PostalCodesEntityMappingIT` BEFORE the entity. 10 scenarios per
    design §7.2 (context boots, round-trips 5 cols, char trims, excluded columns
    absent, case-insensitive country, primary key on CODPOS, prefix-with-E query,
    country-only first-by-order). Test imports `PostalCodesEntity` — `./mvnw -pl
    shared verify` fails with `cannot find symbol: class PostalCodesEntity`. Same
    for `TrimmedStringConverterTest` (fails without the converter).
  - **GREEN**: implement `TrimmedStringConverter` (byte-for-byte duplicate of
    customer's, only the package declaration differs). Implement
    `PostalCodesEntity` with 5 columns. Implement `SharedJpaTestConfiguration`,
    `application-test.yml`, `logback-test.xml`, `PostalCodesEntityMother`. `./mvnw
    -pl shared verify` → IT runs all 10 scenarios green.
  - **REFACTOR**: extract common column annotation groupings; verify `SqlCapture`
    shows `INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) ...` (no
    `TS, IDRECNO, uts`).
- **Acceptance criteria**:
  - [ ] `PostalCodesEntity` has exactly 5 columns mapped (`CODPOS`, `POB`, `PROV`, `PAIS`, `CODPAIS`); `@Id` on `CODPOS`; `@Convert` on the 3 char(N) columns.
  - [ ] `TrimmedStringConverter` is byte-for-byte identical to customer's (only `package` differs).
  - [ ] `PostalCodesEntityMappingIT` reports `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`.
  - [ ] H2 `MODE=MSSQLServer` schema is created via `ddl-auto: create-drop` (no manual DDL script).
  - [ ] `caseInsensitiveCountryMatch` scenario proves the `UPPER(codpais)` mitigation works (or fallback to `@Column(columnDefinition = "char(3) COLLATE Spanish_CI_AS")` is documented and applied if H2 differs).
  - [ ] `SqlCapture` shows TS / IDRECNO / uts absent from generated INSERT SQL.
  - [ ] `prefixQueryFindsEVariant` proves the `OR LIKE 'E' + :prefijo` clause works on H2.
- **Verification command**:
  - `./mvnw -pl shared verify -Dtest=PostalCodesEntityMappingIT` → 10 tests pass; BUILD SUCCESS.
  - `find shared/src/test/resources -name 'application-test.yml'` → file exists.
  - `grep -r 'CODPOS\|CODPAIS' shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/PostalCodesEntity.java` → present (entity is the adapter's mirror).
- **Evidence to record**:
  - `./mvnw -pl shared verify -Dtest=PostalCodesEntityMappingIT` full output (10 tests passing, BUILD SUCCESS).
  - `git rev-parse HEAD` commit hash.
  - The H2 IT output captures (especially the case-insensitive scenario).
- **Risk**: high. C4a pins the `CODPAIS` column decision (design §10.1) and the H2 collation behaviour (design §10.2). If H2 differs unexpectedly, the IT scenario #7 fails and the fallback (`COLLATE Spanish_CI_AS` on the column OR SQL-boundary `UPPER()` in step 1/3) is the documented escape. SQL boundary normalization (`WHERE UPPER(p.codpais) = UPPER(:codpais)`) is the design's chosen default — the adapter queries in C5 must include it.
- **Rollback**: `git reset --hard HEAD~1` reverts entity + converter + IT + Mother + test config + yml + logback. No production wiring touched.

---

### T-C4b — Mapper + unit test (5 scenarios)

- **Title (commit subject)**: `feat(shared,wingest-postal-codes): PostalCodesEntityMapper + unit test`
- **Commit group mapping**: C4b
- **Dependencies**: T-C4a (mapper converts `PostalCodesEntity` → `PostalCodeProjection`)
- **Files to create/modify**:
  - NEW: `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/mapper/PostalCodesEntityMapper.java` — `static PostalCodeProjection toDomain(PostalCodesEntity)` + `static PostalCodesEntity toJpa(PostalCodeProjection)`.
  - NEW: `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/mapper/package-info.java`
  - NEW: `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/mapper/PostalCodesEntityMapperTest.java` — pure record ↔ record tests.
- **LoC estimate**: ~70 (mapper ~25 + test ~45; per design §14)
- **TDD ordering** (RED-first):
  - **RED**: write `PostalCodesEntityMapperTest` BEFORE the mapper. 5 tests per design
    §7.1: `toDomain_mapsAll5Fields`, `toDomain_trimsCodposChar`, `toJpa_mapsAll5Fields`,
    `toJpa_roundTrip`, `toDomain_trimsCodpaisChar` (defensive trim). Test imports
    `PostalCodesEntityMapper` — fails to compile.
  - **GREEN**: implement the mapper. `toDomain` builds `PostalCodeProjection(PostalCode, ...,
    Country)` from the entity fields; defensive `null` check + trim on `codpos` and
    `codpais`. `toJpa` mirrors. Pure static methods; no Spring.
  - **REFACTOR**: extract a private helper if the trim pattern repeats; ensure the
    mapper has zero imports of `org.springframework.*` or `jakarta.persistence.*`
    beyond the `PostalCodesEntity` import (which is acceptable — the mapper is in
    `infrastructure/`).
- **Acceptance criteria**:
  - [ ] `PostalCodesEntityMapper.toDomain` returns a `PostalCodeProjection` with all 4 fields populated and trimmed.
  - [ ] `PostalCodesEntityMapper.toJpa` returns a `PostalCodesEntity` with all 5 columns populated.
  - [ ] 5 mapper tests pass.
  - [ ] No Spring/JPA annotations on the mapper class (Spring-free + Lombok-free).
- **Verification command**:
  - `./mvnw -pl shared test -Dtest=PostalCodesEntityMapperTest` → 5 tests pass.
  - `grep -c '@' shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/mapper/PostalCodesEntityMapper.java` → ≤ 1 (only the `@Override` if any; no `@Component`, no `@Bean`).
- **Evidence to record**:
  - `./mvnw -pl shared test -Dtest=PostalCodesEntityMapperTest` output (5 passing).
  - `git rev-parse HEAD` commit hash.
- **Risk**: low. Mapper is deterministic; double-trim is idempotent.
- **Rollback**: `git reset --hard HEAD~1` reverts mapper + test + package-info; safe.

---

## Phase 5: Adapter Wiring (C5 + C6)

### T-C5 — Spring Data repo + adapter + 7 adapter unit tests

- **Title (commit subject)**: `feat(shared,wingest-postal-codes): PostalCodesJpaRepository + WingestPostCodeQueryAdapter + adapter unit tests`
- **Commit group mapping**: C5
- **Dependencies**: T-C4b (adapter calls `PostalCodesEntityMapper.toDomain`)
- **Files to create/modify**:
  - NEW: `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/repository/PostalCodesJpaRepository.java` — `JpaRepository<PostalCodesEntity, String>` with 3 methods:
    - `Optional<PostalCodesEntity> findByCodpaisAndCodpos(String, String)` — Spring Data derived.
    - `@Query("SELECT p FROM PostalCodesEntity p WHERE p.codpais = :codpais AND (p.codpos LIKE :prefijo OR p.codpos LIKE CONCAT('E', :prefijo)) ORDER BY p.codpos") List<PostalCodesEntity> findByCountryPrefijo(@Param("codpais") String, @Param("prefijo") String)`.
    - `Optional<PostalCodesEntity> findFirstByCodpaisOrderByCodposAsc(String)` — Spring Data derived.
    - **NOTE on SQL-boundary normalization**: per design §10.2, the `findByFullCode` and `findByCountry` query methods may use `WHERE UPPER(p.codpais) = UPPER(:codpais)` instead of plain equality if H2 IT scenario #7 in C4a proved the bare equality fails. This is the design's documented escape hatch — record the choice in the IT evidence before landing C5.
  - NEW: `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/repository/WingestPostCodeQueryAdapter.java` — `@Component implements ExternalPostalCodeQuery`. 3 methods delegating to the Spring Data repo + mapper. Try/catch `DataAccessException` → `PostalCodeError.Technical`. **Javadoc note**: records the precedence contract (this `@Component` becomes `@ConditionalOnProperty(name = "erp.shared.postalCodes.adapter", havingValue = "wingest")` in the deferred production-wiring change).
  - NEW: `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/repository/package-info.java`
  - NEW: `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/repository/WingestPostCodeQueryAdapterTest.java` — Mockito on `PostalCodesJpaRepository`. 7 scenarios per design §7.3.
- **LoC estimate**: ~260 (repo ~30 + adapter ~80 + test ~180; per design §14)
- **TDD ordering** (RED-first):
  - **RED**: write `WingestPostCodeQueryAdapterTest` BEFORE the adapter + repo. 7
    scenarios per design §7.3:
    1. `findByFullCode_delegatesToSpringData_andMapsToDomain`
    2. `findByFullCode_returnsOkEmpty_whenRepoReturnsEmpty`
    3. `findByFullCode_translatesDataAccessException_toTechnicalError`
    4. `findByPrefix_picksFirstRowFromList`
    5. `findByPrefix_returnsOkEmpty_whenListIsEmpty`
    6. `findByCountryDelegatesToFindFirst`
    7. `adapterNeverComposesSql` — reflection test: the adapter source has zero occurrences of `LIKE`, `WHERE`, `CODPOS`, `E'`.
    Test class fails to compile (adapter + repo missing).
  - **GREEN**: implement the repo + adapter per design §6.2 / §6.3. Verify the
    `@Query` JPQL compiles by running `./mvnw -pl shared verify` (re-runs C4a's
    IT against the new repo's `findByCountryPrefijo`).
  - **REFACTOR**: confirm scenario 7 passes (the reflection grep returns empty).
- **Acceptance criteria**:
  - [ ] 7 adapter tests pass.
  - [ ] `./mvnw -pl shared verify` green; C4a's 10 IT scenarios still pass (the new repo + adapter do not regress them).
  - [ ] `grep -E 'LIKE|WHERE|CODPOS|E\'' shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/repository/WingestPostCodeQueryAdapter.java` returns empty (SQL-fragments live only in the `@Query` of `PostalCodesJpaRepository`).
  - [ ] Adapter javadoc records the precedence contract for the future `@ConditionalOnProperty` swap.
- **Verification command**:
  - `./mvnw -pl shared verify -Dtest=WingestPostCodeQueryAdapterTest` → 7 tests pass.
  - `./mvnw -pl shared verify` → full suite green (C4a's IT still passes + C5's adapter tests pass).
  - `grep -E 'LIKE|WHERE|CODPOS|E\'' shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/repository/WingestPostCodeQueryAdapter.java` returns empty.
- **Evidence to record**:
  - `./mvnw -pl shared verify` full output (BUILD SUCCESS; all tests pass).
  - `git rev-parse HEAD` commit hash.
  - The grep output (empty).
- **Risk**: medium. SQL-fragment leakage from the repo `@Query` into the adapter would silently break SQLpyme-readiness. Mitigation: explicit `adapterNeverComposesSql` reflection test in scenario 7.
- **Rollback**: `git reset --hard HEAD~1` reverts repo + adapter + test + package-info. No production wiring touched; safe.

---

### T-C6 — Wiring `@Bean` for `LocatePostalCodeUseCase`

- **Title (commit subject)**: `feat(shared,wingest-postal-codes): SharedConfiguration @Bean wiring`
- **Commit group mapping**: C6
- **Dependencies**: T-C3b (use case impl exists) + T-C5 (adapter exists)
- **Files to create/modify**:
  - NEW: `shared/src/main/java/com/digalco/erp/shared/infrastructure/config/SharedConfiguration.java` — `@Configuration` with `@Bean LocatePostalCodeUseCase locatePostalCodeUseCase(ExternalPostalCodeQuery repo)`.
  - NEW: `shared/src/main/java/com/digalco/erp/shared/infrastructure/config/package-info.java` (already exists from C1; verify it documents wiring conventions).
- **LoC estimate**: ~30 (config ~15 + package-info already done; per design §14)
- **TDD ordering**:
  - **RED**: `./mvnw -pl shared compile` succeeds but `app/` does NOT see the bean
    (no `@Configuration` registers it). The "test" is `./mvnw -pl app spring-boot:run`
    (or a smoke `@SpringBootTest`): without the `@Bean`, `LocatePostalCodeUseCase`
    bean is absent. The fix is to add `SharedConfiguration`.
  - **GREEN**: add `SharedConfiguration` with the `@Bean`. `./mvnw -pl shared,app compile` exits 0. Spring context smoke: `./mvnw -pl app spring-boot:run` boots (or a smoke unit test using `@SpringBootTest(classes = {SharedConfiguration.class, WingestPostCodeQueryAdapter.class})` asserts the bean is present).
  - **REFACTOR**: confirm the `@Bean` is constructor-injected (no field injection); no `@Autowired` on the `ExternalPostalCodeQuery` field.
- **Acceptance criteria**:
  - [ ] `SharedConfiguration` exists at the FQCN above.
  - [ ] `@Bean LocatePostalCodeUseCase locatePostalCodeUseCase(ExternalPostalCodeQuery repo)` is the only `@Bean` method.
  - [ ] `./mvnw -pl shared,app compile` exits 0.
  - [ ] Spring context boots successfully (smoke run: `./mvnw -pl app spring-boot:run` then `curl /actuator/health` → UP).
  - [ ] No `@Autowired` on any field of `SharedConfiguration` (clean-architecture skill diagnostic 5).
  - [ ] No `domain/` or `application/` imports — only `infrastructure.config.*` + `application.ports.ExternalPostalCodeQuery` + `application.usecase.LocatePostalCodeUseCase` + `usecase.LocatePostalCodeUseCaseImpl`.
- **Verification command**:
  - `./mvnw -pl shared,app compile` → BUILD SUCCESS.
  - `./mvnw -pl shared verify` → BUILD SUCCESS (C5's tests still pass).
  - `./mvnw -pl app spring-boot:run` (in background; smoke: `curl -s http://localhost:8080/actuator/health | jq -e '.Status == "UP"'`) → UP. Kill the process after.
  - `grep -r '@Autowired' shared/src/main/java/com/digalco/erp/shared/infrastructure/config/` returns empty.
- **Evidence to record**:
  - `./mvnw -pl shared,app compile` output (BUILD SUCCESS).
  - `git rev-parse HEAD` commit hash.
  - Spring context boot evidence (or, if a smoke test is added, its output).
- **Risk**: low. Wiring is a 3-line file; if Spring context fails to start, the smoke test surfaces it immediately.
- **Rollback**: `git reset --hard HEAD~1` reverts `SharedConfiguration` + (already-shipped from C1) package-info. No callers exist — the bean has no consumer in this change.

---

## Phase 6: Documentation Follow-Up (C7 — placeholder)

### T-C7 — AGENTS.md / README touch-ups (out-of-scope follow-up)

- **Title (commit subject)**: `docs(shared): AGENTS.md §2 + README touch-ups (out-of-scope follow-up)`
- **Commit group mapping**: C7
- **Dependencies**: T-C6 (docs reference the shipped behaviour)
- **Files to create/modify**:
  - MODIFY: `/Users/apple/workspace/erp/AGENTS.md` — §2 (module layout): update `shared/` row to reflect "cross-cutting types + cross-module use cases + JPA deps (see ADR-005)". §6.2: note the new IT.
  - MODIFY: `/Users/apple/workspace/erp/README.md` — "Phase 0 — Bootstrap" → "Phase 1 — `postal-code-lookup` capability shipped; consumer use cases pending". **Note**: README content is read-only context here — modify ONLY the phasing line and reference to ADR-005.
- **LoC estimate**: ~30 (a few lines per file; per design §14)
- **TDD ordering**:
  - **RED**: not applicable (doc-only). Verification: `grep -r 'Phase 0' README.md` → present (stale phrasing).
  - **GREEN**: update README + AGENTS.md to reflect the shipped capability.
  - **REFACTOR**: re-read AGENTS.md §2 in full to confirm no other stale references to "no business logic in shared" survive.
- **Acceptance criteria**:
  - [ ] AGENTS.md §2 row for `shared/` mentions ADR-005 and the cross-module use case capability.
  - [ ] AGENTS.md §6.2 records that `shared/` now carries JPA test deps (H2 + spring-boot-starter-data-jpa in test scope).
  - [ ] README's phasing note is no longer "Phase 0 = no business logic".
  - [ ] `git diff --stat` shows ≤ 50 lines changed across the 2 files.
  - [ ] No code files modified.
- **Verification command**:
  - `grep -c 'Phase 0' README.md` → 0 (or only in a "history" section).
  - `grep -c 'ADR-005' AGENTS.md README.md` → ≥ 1.
  - `git diff --stat HEAD~1 HEAD` → ≤ 50 lines total, all `.md` files.
  - `./mvnw -pl shared compile` → BUILD SUCCESS (sanity — no code touched, but confirm the build is still green after doc edit).
- **Evidence to record**:
  - `git diff --stat HEAD~1 HEAD` output.
  - `grep` outputs.
  - `./mvnw -pl shared compile` output (BUILD SUCCESS).
  - `git rev-parse HEAD` commit hash.
- **Risk**: low. Doc-only; CI cannot regress. Per design §11 risk #1, this is the documented Phase 0 contradiction closure.
- **Rollback**: `git reset --hard HEAD~1` reverts the doc-only diff. No code or runtime behaviour touched.

---

## Out of scope (recap — these tasks do NOT cover)

- **Consumer use cases** (`SyncCustomerUseCaseImpl`, `SyncProviderUseCaseImpl`,
  sales/purchasing delivery-note sync) calling `locatePostalCode(...)` — each is a
  separate change (per proposal §3.2). Wired from `customer/infrastructure/external/wingest/adapter/`
  (and parallels) once those modules ship their Datom → ERP adapters.
- **Production DataSource wiring for Wingest** (`@ConditionalOnProperty(name =
  "erp.shared.postalCodes.adapter", havingValue = "wingest")`,
  `WingestPostalCodeProjectionDataSourceConfig`, `application-wingest.yml`,
  `WingestPostalCodeProjectionProperties`) — deferred to the `wingest-postal-codes-adapter`
  change (per design §2 non-goal). The `@Component` on `WingestPostCodeQueryAdapter`
  ships without the conditional in this change; the javadoc note documents the
  swap.
- **SQLpyme adapter** (REST) — separate change (per proposal §3.2). Same port,
  same domain, REST implementation. This change makes the swap cheap by keeping
  the port domain-type-only and the cascade in code, not SQL.
- **Formas de pago (payment methods)** — separate change (per proposal §3.2).
- **REST exposure** — no `@RestController`, no Swagger annotations. The use case
  is an internal cross-module collaborator (per AGENTS.md §4 — Swagger is for the
  REST contract with Datom, not for in-process use cases).
- **Refactor of customer's `TrimmedStringConverter`** to point at the new shared
  one — duplicate lives in `shared/` for now; a follow-up refactor change moves
  the canonical copy and updates the customer import (per proposal §3.2).

---

## Risks (recap, mapped to mitigations)

| # | Risk (per design §11) | Mitigation task(s) |
|---|------------------------|--------------------|
| 1 | Phase 0 status contradiction (AGENTS.md §2 + §6.2 say "no business logic in shared yet") | T-C7 (doc-only follow-up) |
| 2 | `CODPAIS` is numeric in live Wingest (not alpha-3) | T-C4a (IT scenario #7 pins the assumption; adapter falls back to `CODPAIS3` if needed without touching domain) |
| 3 | H2 `MODE=MSSQLServer` collation ≠ MSSQL `Modern_Spanish_CI_AS` | T-C4a (IT scenario #7 + `UPPER()` SQL-boundary normalization) + T-C5 (applies normalization in the adapter's `@Query`) |
| 4 | `char(10)` / `char(3)` padding breaks equality | T-C4a (converter + IT scenarios #3 + #4) + T-C4b (defensive mapper trim) |
| 5 | SQLpyme migration leaks via Wingest specifics in domain/port/use case | T-C3a (port uses domain types only) + T-C5 (adapter `neverComposesSql` reflection test) |
| 6 | Testcontainers / Docker dependency for CI | None needed (H2 only in this change); future adapter change may add Testcontainers MSSQL |
| 7 | Adapter precedence at startup (`@Component` vs `@ConditionalOnProperty`) | T-C5 (javadoc note on the adapter records the precedence contract) |
| 8 | No current caller — wiring not end-to-end exercised | T-C6 (Spring context smoke at startup) + end-to-end coverage lands with first consumer change |
| 9 | `shared/pom.xml` precedent shift (JPA deps) | T-C1 (records the addition; ADR-005 §5 documents the precedent shift) |
| 10 | Port method proliferation (three methods may look like over-engineering) | T-C3a (three independent methods are the SQLpyme-readiness guarantee; ADR-005 §2(a) records the convention) |

---

## Verification commands summary (recap, per task)

| Task | Verification command(s) |
|------|--------------------------|
| T-C0 | `ls docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md`, `grep -c '^## ' …`, `grep -c 'ADR-004' …` |
| T-C1 | `./mvnw -pl shared -am compile`, `grep -c '<version>' shared/pom.xml` (must NOT increase), `find shared/src/main/java -name package-info.java` |
| T-C2 | `./mvnw -pl shared test`, `grep -r 'org.springframework\|jakarta.persistence' shared/src/main/java/com/digalco/erp/shared/domain/` returns empty |
| T-C3a | `./mvnw -pl shared compile`, `grep -r 'com.digalco.erp.shared.infrastructure' shared/src/main/java/com/digalco/erp/shared/application/` returns empty |
| T-C3b | `./mvnw -pl shared test -Dtest=LocatePostalCodeUseCaseImplTest` (8 scenarios), `grep -r 'org.springframework' …LocatePostalCodeUseCaseImpl.java` returns empty |
| T-C4a | `./mvnw -pl shared verify -Dtest=PostalCodesEntityMappingIT` (10 scenarios), `find shared/src/test/resources -name application-test.yml` |
| T-C4b | `./mvnw -pl shared test -Dtest=PostalCodesEntityMapperTest` (5 scenarios), `grep -c '@' …PostalCodesEntityMapper.java` |
| T-C5 | `./mvnw -pl shared verify -Dtest=WingestPostCodeQueryAdapterTest` (7 scenarios), `./mvnw -pl shared verify` (C4a IT still green), `grep -E 'LIKE\|WHERE\|CODPOS\|E\'' …WingestPostCodeQueryAdapter.java` returns empty |
| T-C6 | `./mvnw -pl shared,app compile`, `./mvnw -pl shared verify` (full suite green), `./mvnw -pl app spring-boot:run` + smoke `curl /actuator/health`, `grep -r '@Autowired' shared/src/main/java/com/digalco/erp/shared/infrastructure/config/` returns empty |
| T-C7 | `grep -c 'Phase 0' README.md` → 0, `grep -c 'ADR-005' AGENTS.md README.md` ≥ 1, `git diff --stat HEAD~1 HEAD` ≤ 50 LoC, `./mvnw -pl shared compile` |

---

## Review workload recap (per task)

| Task | LoC est. | Budget | Verdict |
|------|---------:|-------:|---------|
| T-C0 | ~80 (prose) | 400 | Under |
| T-C1 | ~25 | 400 | Under |
| T-C2 | ~150 | 400 | Under |
| T-C3a | ~70 | 400 | Under |
| T-C3b | ~310 | 400 | Under |
| T-C4a | ~340 | 400 | Under (heaviest) |
| T-C4b | ~70 | 400 | Under |
| T-C5 | ~260 | 400 | Under |
| T-C6 | ~30 | 400 | Under |
| T-C7 | ~30 | 400 | Under |
| T-C9 | structural-only | 400 | Under (rename / move files only; no new behaviour) |
| **Total** | **~1,365 + T-C9 refactor** | **4,000** | 11 commits, all under |

Per-commit risk is **Low**. Unified change is ~3× the per-commit budget, but
commits-only mode means each commit is reviewed independently at the work-unit
boundary. Per the work-unit-commits skill, no commit exceeds the review budget.

---

*End of tasks. No code produced. Only `openspec/wingest_postal_codes/tasks.md`
created. No file outside `openspec/wingest_postal_codes/` modified.*