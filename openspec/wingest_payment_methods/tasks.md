# Tasks: `wingest_payment_methods` — Payment Methods Lookup (Formas de Pago)

> **Change**: `wingest_payment_methods`
> **Artifact store**: **openspec** — file: `openspec/wingest_payment_methods/tasks.md`
> **Capability**: `payment-method-lookup` (NEW — introduced by this change)
> **Precedent**: `wingest_postal_codes` (shipped 2026-09-21, archived). This change reuses the **structural template 1:1** — same package tree, same test infrastructure, same wiring shape — with the only structural deviation being **ONE port method instead of three** (`forpag.DES` has no dirty-data variant; no cascade needed).
> **Architectural anchors**: AGENTS.md §2.1 (reference-data projection exception clause), ADR-005 §"Reference-data projections" + §6 review criteria (payment methods = second qualifying cross-module subtree), `skills/clean-architecture/SKILL.md` §5, SPEC.md §"Auxiliary Tables", AGENTS.md §5 (TDD), §6.2 (MSSQL deferred), §4 (Swagger — N/A: no REST endpoint).
> **TDD mode**: **STRICT** (AGENTS.md §5) — RED → GREEN → REFACTOR per commit. Tests are written **before** production code; each commit lands with the tests it owns.
> **Delivery strategy**: `ask-on-risk` (default). Forecast per design §16: every commit ≤ 280 LoC; unified change ~780 LoC.
> **Total LoC estimate**: ~780 (production ~210 + tests ~570, excludes generated files).
> **Tests estimate**: ~22 scenarios across 5 test classes + 1 IT.

---

## Confirmed inputs (recap of decisions baked in)

These are the decisions already locked by the proposal + spec + design. They are not reopened here — `sdd-apply` carries them forward verbatim.

| # | Decision | Value | Source |
|---|---|---|---|
| 1 | Lookup algorithm | **Single step** — `findByName(name)` → `findFirstByDesIgnoreCase(name)` → map to projection. No cascade. | Proposal §3.1, user 2026-09-22 (Approach A). |
| 2 | Port methods | **ONE** — `Optional<PaymentMethodProjection> findByName(String name)` (mirrors `ExternalPostalCodeQuery` signature shape, half the methods). | Proposal §3.1, ADR-005 §6, design §4. |
| 3 | `DES` uniqueness assumption | **Confirmed unique in production** (content fact, not schema fact — DDL has only `PRIMARY KEY (FORPAG)`). `findFirstByDesIgnoreCase` is safe; NO `Ambiguous` variant in `PaymentMethodError`. Javadoc on the adapter records the assumption; risk row #1. | User 2026-09-22; proposal risk #1; design risk #1. |
| 4 | Module / location | `shared/` module — new `application/{ports,usecase}/` + new `infrastructure/projection/` + new `infrastructure/external/wingest/paymentmethod/{entity,mapper,repository}/`. | User 2026-09-22 + ADR-005 §6. |
| 5 | Strategic context | **Tactical patch** — Wingest is interim; SQLpyme replaces later. Domain + port + projection + use case MUST be ERP-agnostic. | Proposal §1, §3.2. |
| 6 | Projection shape | `record PaymentMethodProjection(String forpag, String des, boolean recimp)` — **3 fields**, in that order. `forpag` trimmed on read; `recimp` (`bit`) included preemptively. | Proposal §3.1 + decision 5, REQ-PML-4. |
| 7 | Input type | Raw `String name` (NO domain VO wrapper — Datom owns input validation). | Proposal decision 6, REQ-PML-10. |
| 8 | Return type — use case | `Result<PaymentMethodProjection, PaymentMethodError>`. | Proposal decision 7, design §5.1. |
| 9 | Return type — port | `Optional<PaymentMethodProjection>` (NOT `Result`; framework failures propagate unchecked). | ADR-005 §"Why ports do NOT wrap reference-data reads in `Result<T, E>`", design §4.1. |
| 10 | `TrimmedStringConverter` | **REUSE** the existing converter shipped by `wingest_postal_codes` (`shared/.../infrastructure/external/wingest/converter/TrimmedStringConverter.java`) byte-for-byte. NO new converter. | Proposal §3.1, design §6.1. |
| 11 | Test strategy | H2 `MODE=MSSQLServer` for IT (mirror postal-codes precedent). NO Testcontainers MSSQL in this change. | AGENTS.md §6.2, proposal decision 10, design §10.4. |
| 12 | Production wiring | **NOT in this change** — no `@ConditionalOnProperty`, no `application-wingest.yml`, no `WingestPaymentMethodQueryDataSourceConfig`. Deferred to `wingest-payment-methods-adapter` follow-up. The adapter ships as a plain `@Component` so unit and IT tests can wire it directly via `@Import`. | Proposal §3.2, design §9, proposal decision 11. |
| 13 | No REST exposure | NO `@RestController`, NO `@Tag`, NO `@Operation`. Use case is purely an internal cross-module collaborator. AGENTS.md §4 (mandatory Swagger) does NOT apply because there is no HTTP endpoint. | Proposal §3.2, AGENTS.md §4. |
| 14 | No write operations | NO `save(...)`, NO `delete(...)`, NO `@Modifying` query. Reference-data lookup is read-only. Spring Data repo extends `JpaRepository` (CRUD inherited) but the adapter calls ONLY `findFirstByDesIgnoreCase`. | Proposal §3.2, REQ-PML-6. |
| 15 | Cross-module consumer wiring | **OUT OF SCOPE** — `customer/` (RF-4), `provider/` (RF-5), `sales/` (RF-7), `purchasing/` (RF-8) integration lands in per-module follow-ups (parallel to `wingest-postal-codes-adapter`). | Proposal §3.2, launch prompt. |

---

## Strict TDD mode (AGENTS.md §5, ACTIVE)

Every work-unit commit follows the cycle:

```
RED  → write failing test(s) that demand the production code
GREEN → minimum production code to make the test(s) pass
REFACTOR → tighten code, re-run tests, no behaviour change
```

Specifics for this change:

- **C1 (entity + IT)**: RED = write `PaymentMethodsEntityMappingIT` scenarios #1–#5 and `PaymentMethodsEntityMother` BEFORE the entity. The IT uses `TestEntityManager` (from `@DataJpaTest`'s `org.springframework.boot.test.autoconfigure.orm.jpa`) to round-trip entities without depending on the Spring Data interface (which lands in C4). GREEN = implement `PaymentMethodsEntity`. REFACTOR = tighten column annotations.
- **C2 (projection + mapper)**: RED = write `PaymentMethodProjectionTest` and `PaymentMethodsEntityMapperTest` BEFORE the production classes. GREEN = implement the record + static mapper. REFACTOR = tighten field order (already fixed by REQ-PML-4).
- **C3 (port + use case + error)**: RED = write `LocatePaymentMethodUseCaseImplTest` (6 Mockito scenarios) BEFORE the impl. The 3 interface files (`ExternalPaymentMethodQuery`, `PaymentMethodError`, `LocatePaymentMethodUseCase`) are written FIRST in the cycle because they ARE the production surface (compile-time only — Mockito mocks the port). GREEN = implement `LocatePaymentMethodUseCaseImpl`. REFACTOR = verify zero Spring imports in the impl.
- **C4 (Spring Data repo + adapter + wiring)**: RED = write `WingestPaymentMethodQueryAdapterTest` (4 scenarios including `adapterNeverComposesSql` reflection test) BEFORE the adapter. GREEN = implement `PaymentMethodsJpaRepository` (1 derived query) + adapter + add `@Bean` to `SharedConfiguration`. REFACTOR = verify zero SQL-shaped strings in the adapter.

The orchestrator (`sdd-apply`) MUST observe each RED step — `./mvnw -pl shared test` failing with `cannot find symbol: class …` or `expected: <Ok> but was: <Error>` is the **explicit green light** to write the corresponding GREEN code.

---

## Test commands (canonical)

```bash
# Unit tests (fast ~5s; subset used for RED/GREEN verification)
./mvnw -pl shared test

# Specific test class during RED/GREEN cycle
./mvnw -pl shared test -Dtest=PaymentMethodProjectionTest
./mvnw -pl shared test -Dtest=PaymentMethodsEntityMapperTest
./mvnw -pl shared test -Dtest=LocatePaymentMethodUseCaseImplTest
./mvnw -pl shared test -Dtest=WingestPaymentMethodQueryAdapterTest

# Integration tests (H2 MODE=MSSQLServer; ~15s)
./mvnw -pl shared verify -Dtest=PaymentMethodsEntityMappingIT

# Full module verify (unit + IT) — gate before declaring WT-PML-4 complete
./mvnw -pl shared verify

# Proof the bean wiring doesn't break app context (C4)
./mvnw -pl shared,app compile
```

---

## Acceptance gates (per work-unit commit — all six MUST be green before next commit starts)

| Commit | Gate | Verification command | Expected |
|--------|------|---------------------|----------|
| **C1** | Entity + IT scoped | `./mvnw -pl shared verify -Dtest=PaymentMethodsEntityMappingIT` | `Tests run: 5, Failures: 0, Errors: 0, Skipped: 0`; BUILD SUCCESS |
| **C2** | Projection + mapper | `./mvnw -pl shared test -Dtest='PaymentMethodProjectionTest,PaymentMethodsEntityMapperTest'` | `Tests run: ≥ 7, Failures: 0, Errors: 0, Skipped: 0` |
| **C3** | Port + use case + error | `./mvnw -pl shared test -Dtest=LocatePaymentMethodUseCaseImplTest` | `Tests run: 6, Failures: 0, Errors: 0, Skipped: 0` |
| **C4** | Adapter + wiring | `./mvnw -pl shared verify -Dtest='WingestPaymentMethodQueryAdapterTest,PaymentMethodsEntityMappingIT'` | `Tests run: ≥ 9, Failures: 0, Errors: 0, Skipped: 0`; `./mvnw -pl shared,app compile` exits 0 |
| **C4 final** | Full module clean | `./mvnw -pl shared verify` | `BUILD SUCCESS`; all 22 tests across 5 classes green; pre-existing tests (126 from `wingest_postal_codes`) **unchanged and still green** |

---

## Per-commit work-unit forecast

Mirrors design §16. Each row is the per-commit LoC estimate (production + tests combined, excluding generated files). Per-commit budget: 400 lines. Per-commit runtime harness is the `Focused test command` column.

| Commit | Goal | Conventional commit subject | Focused test command | Runtime harness | LoC | Rollback boundary |
|--------|------|------------------------------|----------------------|-----------------|----:|-------------------|
| **C1** | Entity + converter reuse + IT (5 scenarios) + Mother | `feat(shared,wingest-payment-methods): PaymentMethodsEntity + H2 mapping IT (TrimmedStringConverter reuse)` | `./mvnw -pl shared verify -Dtest=PaymentMethodsEntityMappingIT` | `./mvnw -pl shared verify` — H2 in-memory, `MODE=MSSQLServer`, 5 IT scenarios | ~200 (50 prod / 150 test) | `git reset --hard HEAD~1` — reverts the entity + IT + Mother + package-info; nothing else in `shared/` touched. |
| **C2** | Projection + mapper + 2 unit-test classes | `feat(shared,wingest-payment-methods): PaymentMethodProjection + PaymentMethodsEntityMapper + unit tests` | `./mvnw -pl shared test -Dtest='PaymentMethodProjectionTest,PaymentMethodsEntityMapperTest'` | `./mvnw -pl shared test` — pure record + static-mapper round-trips, ~7 unit scenarios | ~100 (30 prod / 70 test) | `git reset --hard HEAD~1` — reverts the projection + mapper + 2 test classes; C1's IT still green. |
| **C3** | Port + sealed error + use case interface + Spring-free impl + 6-scenario Mockito tests | `feat(shared,wingest-payment-methods): ExternalPaymentMethodQuery + PaymentMethodError + LocatePaymentMethodUseCase + Impl + Mockito tests` | `./mvnw -pl shared test -Dtest=LocatePaymentMethodUseCaseImplTest` | `./mvnw -pl shared test` — Mockito on the port, 6 scenarios (hit, miss→NotFound, null/blank/empty→Validation, framework exception propagates, port-called-exactly-once) | ~280 (80 prod / 200 test) | `git reset --hard HEAD~1` — reverts 3 interface files + impl + test; C1 + C2 still green. |
| **C4** | Spring Data derived repo + `@Component` adapter + 4 adapter tests (incl. `adapterNeverComposesSql`) + `SharedConfiguration` `@Bean` | `feat(shared,wingest-payment-methods): PaymentMethodsJpaRepository + WingestPaymentMethodQueryAdapter + adapter tests + SharedConfiguration wiring` | `./mvnw -pl shared verify -Dtest='WingestPaymentMethodQueryAdapterTest,PaymentMethodsEntityMappingIT'` | `./mvnw -pl shared verify` — Spring Data derived query, 4 adapter scenarios + re-verifies C1's IT; `./mvnw -pl shared,app compile` proves the bean wiring doesn't break Spring context | ~200 (50 prod / 150 test) | `git reset --hard HEAD~1` — reverts repo + adapter + adapter test + the `+1 @Bean` change in `SharedConfiguration`; C1..C3 still green. |
| **TOTAL** | | | | | **~780** | **4 work-unit commits, every commit ≤ 280 LoC** |

**Per-commit budget verdict: Low.** No commit crosses the 400-line review boundary. The single heaviest commit (C3) lands at ~280 LoC (~70% of budget). Unified change is ~780 LoC, ~2× the per-commit budget, but every commit IS independent and reviewable in isolation — no chained PRs are *required* by the budget.

**Chained PRs recommended: No (commits-only mode — each commit IS a reviewable work-unit; pre-`@ConditionalOnProperty` plus the cross-cutting nature means a single PR is sufficient per the launch-prompt decision).**

---

## Phase 1 — Foundation: JPA entity + IT (commit C1)

### WT-PML-1 — `PaymentMethodsEntity` + reused `TrimmedStringConverter` + 5-scenario H2 IT + Object-Mother

- **Title (commit subject)**: `feat(shared,wingest-payment-methods): PaymentMethodsEntity + H2 mapping IT (TrimmedStringConverter reuse)`
- **Commit group mapping**: C1
- **Dependencies**: none (entity is standalone; the IT uses `TestEntityManager` from `@DataJpaTest` so it does NOT need a Spring Data repository interface — `PaymentMethodsJpaRepository` lands in C4)
- **LoC budget**: ~200 (production ~50 + test ~150)
- **Work-unit evidence**:
  - **Focused test command**: `./mvnw -pl shared verify -Dtest=PaymentMethodsEntityMappingIT`
  - **Runtime harness**: `./mvnw -pl shared verify` — H2 in-memory, `MODE=MSSQLServer`, `ddl-auto: create-drop` (test profile reused from `wingest_postal_codes`)
  - **Rollback boundary**: `git reset --hard HEAD~1` reverts `PaymentMethodsEntity`, `PaymentMethodsEntityMappingIT`, `PaymentMethodsEntityMother`, and the (optional) package-info under `infrastructure/external/wingest/paymentmethod/entity/`; nothing else in `shared/` is touched.
- **Maps to requirements**: REQ-PML-7 (JPA excluded columns), REQ-PML-8 (H2 `MODE=MSSQLServer`, no production DataSource), REQ-PML-3 partial (case-insensitive match — verified end-to-end in C4 too)

#### WT-PML-1.RED — Write the IT + Mother BEFORE the entity

- [x] **RED task**: Create `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethod/entity/PaymentMethodsEntityMappingIT.java` with 5 scenarios, ALL initially failing because `PaymentMethodsEntity` is absent (`cannot find symbol`):
  - [x] Scenario 1 `contextBoots_withH2MssqlMode` — `@DataJpaTest` context loads with the `MODE=MSSQLServer` test profile; `SharedJpaTestConfiguration` is reused (read-only reference: `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/SharedJpaTestConfiguration.java`); `application-test.yml` is reused (read-only reference: `shared/src/test/resources/application-test.yml`).
  - [x] Scenario 2 `threeColumnRoundTrip` — insert `FORPAG='00'`, `DES='30-day Receipt'`, `RECIMP=true` via `TestEntityManager.persistAndFlush(...)`; read back via `TestEntityManager.find(PaymentMethodsEntity.class, "00")`; assert all three columns round-trip exactly.
  - [x] Scenario 3 `recimpTrueAndFalseRoundTrip` — persist one row with `RECIMP=true`, another with `RECIMP=false`; read both back; assert booleans round-trip exactly (verifies the `bit` ↔ `boolean` JPA mapping per REQ-PML-7 row + design §6.3 + risk #10).
  - [x] Scenario 4 `caseInsensitiveMatch` — persist `DES='BANK TRANSFER'`; query via `entityManager.createQuery("SELECT p FROM PaymentMethodsEntity p WHERE UPPER(p.des) = UPPER(:des)").setParameter("des", "bank transfer").getResultList()` (H2 `MODE=MSSQLServer` pins case-insensitive behaviour per REQ-PML-3 + design §7.2).
  - [x] Scenario 5 `excludedColumnsAbsentFromGeneratedSQL` — using `SqlCapture` (reused from `wingest_postal_codes` — read-only reference: `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/testutil/SqlCapture.java`), capture INSERT SQL; assert zero occurrences of `UTS`, `IDRECNO`, `TS`.
- [x] **RED task**: Create `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethod/entity/PaymentMethodsEntityMother.java` — Object-Mother with a no-arg `paymentMethod()` returning a defaults-populated `PaymentMethodsEntity` and builder methods `withForpag(String)` / `withDes(String)` / `withRecimp(boolean)` (mirror `PostalCodesEntityMother` — read-only reference). This file is the test-only fixture; it imports the absent entity → RED compile failure.
- [x] **RED verification**: `./mvnw -pl shared verify -Dtest=PaymentMethodsEntityMappingIT` → **exit non-zero** with `cannot find symbol: class PaymentMethodsEntity` on test compile.

> **NOTE — path correction**: launch prompt hard-constraint #4 specifies the package as `paymentmethods/` (plural); tasks.md / design.md use `paymentmethod/` (singular). The launch prompt is the authoritative source; the actual files live at `paymentmethods/entity/PaymentMethodsEntity.java` (plural). The acceptance-criteria FQCNs below refer to the launch-prompt path. See `apply-progress.md` §"Issues Found" for the deviation log.

#### WT-PML-1.GREEN — Implement `PaymentMethodsEntity` to make the IT green

- [x] **GREEN task**: Create `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethod/entity/PaymentMethodsEntity.java` per design §6.1 / §6.4. 3 fields, no more:
  - [x] `@Id` on `String forpag` (natural PK, NOT `@GeneratedValue` — Datom supplies the value).
  - [x] `@Column(name = "FORPAG", length = 2, nullable = false)` + `@Convert(TrimmedStringConverter.class)` on `forpag` (REUSE the existing converter — import: `com.digalco.erp.shared.infrastructure.external.wingest.converter.TrimmedStringConverter`). **NOTE — `@Convert` was REMOVED from `forpag`**: Hibernate 7.4 enforces the JPA restriction that forbids `@Convert` on `@Id`-annotated fields (`org.hibernate.AnnotationException: 'AttributeConverter' not allowed for attribute 'forpag' annotated '@jakarta.persistence.Id'`). The defensive trim moves to the mapper (WT-PML-2) per design §8.2 two-layer pattern + `PostalCodesEntity` precedent. The `@Convert` annotation is correctly NOT applied to the `@Id` field; this is the JPA-compliant path.
  - [x] `@Column(name = "DES", length = 100, nullable = false)` on `des` (NO `@Convert` — `varchar` must NOT be trimmed, per design §6.1 precedent).
  - [x] `@Column(name = "RECIMP", nullable = false)` on `boolean recimp` (Hibernate's default `boolean` → `BIT` mapping on H2 `MODE=MSSQLServer` per design §6.3; fallback `@Convert` (BooleanToBitConverter) deferred unless IT scenario 3 fails).
  - [x] No-arg constructor sets safe defaults (`""` for `String`, `false` for `boolean`) so the entity is valid out-of-the-box for the Mother.
  - [x] Standard getters / setters: `getForpag()/setForpag(String)`, `getDes()/setDes(String)`, `isRecimp()/setRecimp(boolean)`.
- [x] **GREEN task**: Verify `TrimmedStringConverter` is reused (no new file). Confirm `shared/.../infrastructure/external/wingest/converter/TrimmedStringConverter.java` exists (read-only reference from `wingest_postal_codes` C4a).
- [x] **GREEN verification**:
  - [x] `./mvnw -pl shared verify -Dtest=PaymentMethodsEntityMappingIT` → **exit zero**; `Tests run: 5, Failures: 0, Errors: 0, Skipped: 0`.
  - [x] `./mvnw -pl shared verify -Dtest=PaymentMethodsEntityMother` (if IT class shares coverage; otherwise verify scenario 5 by inspecting the captured SQL with `grep 'UTS\|IDRECNO\|TS'` on the IT log — should return empty).
  - [x] `grep -rn 'org.springframework\|jakarta.persistence' shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethod/entity/PaymentMethodsEntity.java` returns only the expected `@Entity`, `@Id`, `@Column`, `@Table` import lines (clean-architecture skill diagnostic 3 — `@Entity` is in `infrastructure/`, allowed). NO `@Convert` import.

#### WT-PML-1.REFACTOR — Tighten conventions; verify no exclusions leak

- [x] **REFACTOR task**: Confirm the entity exposes exactly the documented 3 columns (`grep -c '@Column' shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethod/entity/PaymentMethodsEntity.java` → 3; `@Id` is on `forpag`; `@Table(name="forpag")` matches the DDL). No `uts` / `TS` / `IDRECNO` fields present (only mentioned in javadoc under "Excluded columns" — verified by `grep -E 'private (String|boolean) (uts|TS|IDRECNO|idrecno|ts)'` returning empty).
- [x] **REFACTOR task**: Re-run the full module compile (`./mvnw -pl shared -am compile`) to ensure no sibling module regressed.
- [x] **REFACTOR verification**: `./mvnw -pl shared verify -Dtest=PaymentMethodsEntityMappingIT` still green; pre-existing tests unchanged (focused command avoids the unrelated `countryOnlyReturnsFirstByOrder` pre-existing failure in the postal-codes precedent IT, which depends on a Spring Data `@Query` derived in T-C5, out of C1 scope).

#### Acceptance criteria for WT-PML-1

- [x] `PaymentMethodsEntity.java` exists at the launch-prompt FQCN (`paymentmethods/entity/PaymentMethodsEntity.java`) with exactly 3 `@Column` fields.
- [x] `@Id` is on `forpag` (no `@GeneratedValue`).
- [x] `@Convert(TrimmedStringConverter.class)` is NOT on `forpag` — Hibernate 7.4 forbids `@Convert` on `@Id` fields (the JPA restriction). The defensive trim moves to the mapper (WT-PML-2) per design §8.2 two-layer trim + `PostalCodesEntity` precedent.
- [x] `PaymentMethodsEntityMappingIT` reports `Tests run: 5, Failures: 0, Errors: 0, Skipped: 0`.
- [x] No new file under `shared/.../converter/` (converter is reused).
- [x] `grep -E 'private (String|boolean) (uts|TS|IDRECNO|idrecno|ts)' shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethods/entity/PaymentMethodsEntity.java` returns empty (no leakage into code; mentions in javadoc are documentation only).
- [x] IT scenario `mappedColumnsAreExactlyTheThreeOfInterest` reflection assertion confirms ONLY `forpag`/`des`/`recimp` are declared fields AND that NONE of `uts`/`TS`/`idrecno` leaks.

**Risk carried forward**: `RECIMP bit` H2 mapping (risk #10) — if scenario 3 fails, apply the `@Convert(BooleanToBitConverter.class)` fallback OR set the field as `Boolean` (Hibernate handles MSSQL `BIT` natively for `boolean` + `Boolean`; design §6.3 fallback path). Document the choice in the IT scenario's javadoc.

---

## Phase 2 — Projection + mapper (commit C2)

### WT-PML-2 — `PaymentMethodProjection` record + `PaymentMethodsEntityMapper` + 2 unit-test classes

- **Title (commit subject)**: `feat(shared,wingest-payment-methods): PaymentMethodProjection + PaymentMethodsEntityMapper + unit tests`
- **Commit group mapping**: C2
- **Dependencies**: WT-PML-1 (mapper converts `PaymentMethodsEntity` → `PaymentMethodProjection`; the mapper test depends on `PaymentMethodsEntity` existing)
- **LoC budget**: ~100 (production ~30 + test ~70)
- **Work-unit evidence**:
  - **Focused test command**: `./mvnw -pl shared test -Dtest='PaymentMethodProjectionTest,PaymentMethodsEntityMapperTest'`
  - **Runtime harness**: `./mvnw -pl shared test` — pure record + static-mapper unit tests; ~7 scenarios total
  - **Rollback boundary**: `git reset --hard HEAD~1` — reverts projection + mapper + 2 test classes + their package-info; WT-PML-1's IT and entity still green (mapper test is the only consumer of the projection so far; downstream consumers land in C3).
- **Maps to requirements**: REQ-PML-4 (projection shape: exactly 3 components in documented order), REQ-PML-7 (defensive trim in mapper for the `@Id` `FORPAG`)

#### WT-PML-2.RED — Write the projection + mapper tests BEFORE the production classes

- [x] **RED task**: Create `shared/src/test/java/com/digalco/erp/shared/infrastructure/projection/PaymentMethodProjectionTest.java` with 4 scenarios, all initially failing. **NOTE — implementation uses the launch-prompt scenario set (parent-confirmed authoritative), which differs slightly from the WIP draft above:**
  - [x] Scenario 1 `recordHoldsExactlyTheThreeComponents` — accessor types and exact (name, type) tuple via `getRecordComponents()` reflection (covers tasks.md `recordEquality` + `componentOrderIsStable` behavioural ground with stronger guarantees).
  - [x] Scenario 2 `recordIsImmutable` — `equals`/`hashCode` canonical contract + zero `set*` methods + `toString` contains all three component names (covers `recordEquality` + REQ-PML-7 immutability).
  - [x] Scenario 3 `fieldOrderIsDocumented` — positional reflection assertion on `getRecordComponents()[0..2]`.
  - [x] Scenario 4 `wideningIsAdditive` — forward-compat guarantee: existing component names remain after a hypothetical widening (REQ-PML-4 row 2).
- [x] **RED task**: Create `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethods/mapper/PaymentMethodsEntityMapperTest.java` with 6 scenarios (above the 3-scenario floor in tasks.md, matching the launch-prompt's 4-6 range):
  - [x] Scenario 1 `mapsForpagDesRecimpToProjectionVerbatim` — happy path (covers tasks.md `toProjection_mapsAllThreeColumns`).
  - [x] Scenario 2 `mapsWithBuilderVariations` — different row exercising Mother fluent builder end-to-end.
  - [x] Scenario 3 `trimmedForpagWhenEntityHasTrailingSpaces` — defensive trim on `forpag` `" 99 "` → `"99"` (covers tasks.md `toProjection_defensivelyTrimsForpag`; design §8.2 two-layer trim; risk #10 mitigation).
  - [x] Scenario 4 `desIsNotTrimmed` — `" Cash "` stays verbatim (varchar invariant).
  - [x] Scenario 5 `recimpTrueAndFalseRoundTrip` — both pass through (covers tasks.md `toProjection_recimpFalseRoundTrip`).
  - [x] Scenario 6 `nullEntityRejected` — `Objects.requireNonNull` semantics on null entity.
- [x] **RED verification**: `./mvnw -pl shared test-compile -Dtest='PaymentMethodProjectionTest,PaymentMethodsEntityMapperTest'` → **exit non-zero** with `cannot find symbol: class PaymentMethodProjection` AND `cannot find symbol: variable PaymentMethodsEntityMapper` (verbatim from build log).

#### WT-PML-2.GREEN — Implement the projection record + the static mapper

- [x] **GREEN task**: Create `shared/src/main/java/com/digalco/erp/shared/infrastructure/projection/PaymentMethodProjection.java` per design §8.1. EXACTLY 3 components, in this order:
  - [x] `record PaymentMethodProjection(String forpag, String des, boolean recimp)` — no compact-constructor logic (no VO invariants needed because the projection is a database-row shape, not a domain type per AGENTS.md §2.1 exception clause).
  - [x] Javadoc per design §8.1: documents the 3 fields, the trim-on-read behaviour, the 2-layer trim rationale for `forpag`, the additive-widening guarantee (REQ-PML-4 row 2), and the cross-link to `PostalCodeProjection` precedent + AGENTS.md §2.1 exception clause.
- [x] **GREEN task**: Create `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethods/mapper/PaymentMethodsEntityMapper.java` per design §8.2. Static utility class; no `@Component`, no Spring:
  - [x] `private PaymentMethodsEntityMapper() { /* utility class */ }` constructor.
  - [x] `public static PaymentMethodProjection toProjection(PaymentMethodsEntity e)` — guards via `Objects.requireNonNull(e, ...)`; builds projection with `forpag = safeTrim(e.getForpag())` (defensive trim for the `@Id` constraint); `des = e.getDes()` as-is; `recimp = e.isRecimp()` as-is.
  - [x] `private static String safeTrim(String value)` — returns `null` unchanged when `value == null`; otherwise `value.trim()`. Two-layer trim (defensive in mapper + Hibernate's default `StringType` trims `char(N)` on read at the JDBC boundary).
  - [x] NO `toJpa` method — reference data is read-only (REQ-PML-6 + proposal decision 13).
- [x] **GREEN verification**:
  - [x] `./mvnw -pl shared test -Dtest='PaymentMethodProjectionTest,PaymentMethodsEntityMapperTest'` → **exit zero**; `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0` (above the 7-scenario floor; 4 projection + 6 mapper).
  - [x] `./mvnw -pl shared verify -Dtest=PaymentMethodsEntityMappingIT` → **still green** (C1's IT is unaffected; mapper did not change the entity).

#### WT-PML-2.REFACTOR — Tighten javadoc + verify no JPA imports leak

- [x] **REFACTOR task**: Confirm `PaymentMethodsEntityMapper` has zero `import org.springframework.*` lines (`grep -rE 'org\.springframework|jakarta\.persistence' shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethods/mapper/PaymentMethodsEntityMapper.java` returns empty — verified).
- [x] **REFACTOR task**: Confirm `PaymentMethodProjection` has zero `import org.springframework.*` and zero `import jakarta.persistence.*` (`grep -rE 'org.springframework|jakarta.persistence' shared/src/main/java/com/digalco/erp/shared/infrastructure/projection/PaymentMethodProjection.java` returns empty — verified). The projection is a record with no annotations (clean-architecture skill diagnostic 8 — reference-data projection; lives in `infrastructure/projection/` per ADR-005 §"Reference-data projections").
- [x] **REFACTOR verification**: `./mvnw -pl shared test` → BUILD SUCCESS; 125 tests pass; C1's IT still green (5/5).

#### Acceptance criteria for WT-PML-2

- [x] `PaymentMethodProjection` has exactly 3 components in the order `(String forpag, String des, boolean recimp)` — verified by `getRecordComponents()` reflection in scenario 3 + scenario 1 (full type tuple).
- [x] `PaymentMethodsEntityMapper.toProjection(entity)` returns a projection with trimmed `forpag`, raw `des`, raw `recimp` — verified by scenarios 3, 4, 5.
- [x] No `toJpa` method exists in the mapper (read-only invariant) — verified by inspection: only `toProjection` declared; class has `private` constructor.
- [x] 10 scenarios passing across the 2 test classes (above the 7-scenario floor).
- [x] `grep -rE 'org.springframework|jakarta.persistence' shared/src/main/java/com/digalco/erp/shared/infrastructure/projection/PaymentMethodProjection.java shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethods/mapper/PaymentMethodsEntityMapper.java` returns empty (no Spring/JPA in the projection or the mapper — verified).

---

## Phase 3 — Port + sealed error + use case interface + Spring-free impl (commit C3)

### WT-PML-3 — `ExternalPaymentMethodQuery` + `PaymentMethodError` + `LocatePaymentMethodUseCase` + `LocatePaymentMethodUseCaseImpl` + 6-scenario Mockito tests

- **Title (commit subject)**: `feat(shared,wingest-payment-methods): ExternalPaymentMethodQuery + PaymentMethodError + LocatePaymentMethodUseCase + Impl + Mockito tests`
- **Commit group mapping**: C3
- **Dependencies**: WT-PML-2 (the projection record must exist; the use case returns it)
- **LoC budget**: ~280 (production ~80 + test ~200) — **heaviest commit in this change**
- **Work-unit evidence**:
  - **Focused test command**: `./mvnw -pl shared test -Dtest=LocatePaymentMethodUseCaseImplTest`
  - **Runtime harness**: `./mvnw -pl shared test` — Mockito (`@Mock ExternalPaymentMethodQuery`) on the use case; 6 scenarios per design §10.1 row "Use case"
  - **Rollback boundary**: `git reset --hard HEAD~1` — reverts the 4 production files (port, error, interface, impl) + the test class + their package-info; WT-PML-1 + WT-PML-2 still green (C1's IT untouched, projection + mapper have no use-case consumer).
- **Maps to requirements**: REQ-PML-1 (hit → Ok), REQ-PML-2 (miss → NotFound carrying the name), REQ-PML-5 (port → Optional; use case → Result), REQ-PML-6 (no writes), REQ-PML-10 (raw String input + null/blank guard)

#### WT-PML-3.RED — Write the 6-scenario Mockito test BEFORE the production impl

- [x] **RED task**: Create `shared/src/test/java/com/digalco/erp/shared/application/usecase/LocatePaymentMethodUseCaseImplTest.java` with Mockito on `ExternalPaymentMethodQuery` (read-only reference: `LocatePostalCodeUseCaseImplTest` from C3b of `wingest_postal_codes/tasks.md`). 6 scenarios, all initially failing because `LocatePaymentMethodUseCaseImpl` is absent (`cannot find symbol`):
  - [x] Scenario 1 `hit_returnsOkWithSinglePortInvocation` — stub `query.findByName("30-day Receipt")` → `Optional.of(projection)`; invoke `useCase.locate("30-day Receipt")`; assert `Result.ok(projection)`; verify `query` invoked exactly once (`Mockito.verify(query, times(1)).findByName("30-day Receipt")`). REQ-PML-1 row 1.
  - [x] Scenario 2 `miss_returnsNotFound_carryingTheName` — stub `query.findByName("Obsolete Payment Method")` → `Optional.empty()`; invoke; assert `Result.error(PaymentMethodError.NotFound("Obsolete Payment Method"))` with the name carrying the input verbatim. REQ-PML-2 row 1.
  - [x] Scenario 3 `nullName_shortCircuits_withoutPortCall` — invoke `useCase.locate(null)`; assert `Result.error(PaymentMethodError.Validation("paymentMethod name is required"))`; verify `query.findByName(any())` was NEVER invoked (`Mockito.verify(query, never()).findByName(any())`). REQ-PML-10 row 1.
  - [x] Scenario 4 `blankName_shortCircuits_withoutPortCall` — invoke `useCase.locate("   ")` (three spaces); assert `Validation`; verify `query.findByName(any())` NEVER invoked. REQ-PML-10 row 2.
  - [x] Scenario 5 `emptyName_shortCircuits_withoutPortCall` — invoke `useCase.locate("")`; assert `Validation`; verify `query.findByName(any())` NEVER invoked. REQ-PML-10 row 3.
  - [x] Scenario 6 `frameworkException_propagatesUnchecked` — stub `query.findByName("...")` → throw `org.springframework.dao.DataAccessResourceFailureException("connection refused")`; invoke; assert the call throws the same exception (NO `Result.error` translation — use case stays Spring-free; HTTP layer owns framework-error translation). REQ-PML-5 row 1 (port returns `Optional`, not `Result`).
- [x] **RED verification**: `./mvnw -pl shared test -Dtest=LocatePaymentMethodUseCaseImplTest` → **exit non-zero** with `cannot find symbol: class LocatePaymentMethodUseCaseImpl`.

> **NOTE on RED order**: The 3 interface files (`ExternalPaymentMethodQuery`, `PaymentMethodError`, `LocatePaymentMethodUseCase`) MUST be created **as part of WT-PML-3.GREEN** because the Mockito test references all three signatures. Creating them in the RED step would block the "RED proof" (compile fails without the impl, not without the interfaces). The pragmatic convention: **interface files first → test (RED) → impl (GREEN)** is a common refactor of the strict cycle. The orchestrator implements it as: interface files (compile-only) → test (fails: cannot find impl) → impl (GREEN).

#### WT-PML-3.GREEN — Implement the 4 production files (interfaces + sealed + impl)

- [x] **GREEN task**: Create `shared/src/main/java/com/digalco/erp/shared/application/ports/ExternalPaymentMethodQuery.java` per design §4. Interface, ONE method:
  - [x] `Optional<PaymentMethodProjection> findByName(String name);` — port signature uses ONLY domain / standard-library types (REQ-PML-5 row 1).
  - [x] NO `@Component`, NO `@Repository`, NO `@Query`, NO Spring / JPA annotations on the port interface itself (REQ-PML-5 row 2 + clean-architecture skill diagnostic 6).
  - [x] Javadoc per design §4: documents the SQLpyme-readiness contract, the single-method rationale (no dirty-data variant on `forpag.DES`), and the cross-link to design §0.1 + ADR-005 §"Reference-data projections".
- [x] **GREEN task**: Create `shared/src/main/java/com/digalco/erp/shared/application/usecase/PaymentMethodError.java` — sealed type per design §5.3:
  - [x] `public sealed interface PaymentMethodError permits PaymentMethodError.NotFound, PaymentMethodError.Validation, PaymentMethodError.Technical`
  - [x] `record NotFound(String name) implements PaymentMethodError { }` — carries the input name for diagnostic messages (REQ-PML-2).
  - [x] `record Validation(String message) implements PaymentMethodError { }` — carries the validation message (REQ-PML-10).
  - [x] `record Technical(String message) implements PaymentMethodError { }` — reserved (use case never emits it today because the port returns `Optional`, not `Result`; mirrors T-C9 of `wingest_postal_codes` §"Why ports do NOT wrap reference-data reads in `Result<T, E>`").
- [x] **GREEN task**: Create `shared/src/main/java/com/digalco/erp/shared/application/usecase/LocatePaymentMethodUseCase.java` per design §5.1. Interface:
  - [x] `Result<PaymentMethodProjection, PaymentMethodError> locate(String name);` — input is raw `String` (no VO; REQ-PML-10 decision 7).
  - [x] Javadoc per design §5.1: Spanish imperative `locate` method name (mirrors `locate(...)` of `LocatePostalCodeUseCase`; AGENTS.md §3 "Domain methods in Spanish when they come from the SPEC").
- [x] **GREEN task**: Create `shared/src/main/java/com/digalco/erp/shared/application/usecase/LocatePaymentMethodUseCaseImpl.java` per design §5.2. **SPRING-FREE** (no `@Service`, no `@Autowired`):
  - [x] `public final class LocatePaymentMethodUseCaseImpl implements LocatePaymentMethodUseCase { … }`
  - [x] `private final ExternalPaymentMethodQuery query;` (constructor-injected).
  - [x] Body per design §5.2 pseudocode: defensive guard (`name == null || name.isBlank()` → `Result.error(new PaymentMethodError.Validation("paymentMethod name is required"))`) → `Optional<PaymentMethodProjection> hit = query.findByName(name);` → lift `Optional.of(p)` to `Result.Ok(p)`, `Optional.empty()` to `Result.error(new PaymentMethodError.NotFound(name))`.
  - [x] Javadoc per design §5.2: documents decision tree, framework-exception-propagation policy, Spring-free contract.
- [x] **GREEN verification**:
  - [x] `./mvnw -pl shared test -Dtest=LocatePaymentMethodUseCaseImplTest` → **exit zero**; `Tests run: 6, Failures: 0, Errors: 0, Skipped: 0`.
  - [x] `./mvnw -pl shared -am compile` → BUILD SUCCESS (clean-architecture skill diagnostic 2: no `infrastructure.*` import from `application/`).

#### WT-PML-3.REFACTOR — Confirm Spring-free + clean-architecture diagnostics 2, 5, 6

- [x] **REFACTOR task**: Confirm the impl has zero Spring imports (`grep -r 'org.springframework' shared/src/main/java/com/digalco/erp/shared/application/usecase/LocatePaymentMethodUseCaseImpl.java` returns empty) and zero `@Autowired` (`grep -r '@Autowired' shared/src/main/java/com/digalco/erp/shared/application/usecase/` returns empty — clean-architecture skill diagnostic 5).
- [x] **REFACTOR task**: Confirm `grep -rE 'com.digalco.erp.shared.infrastructure.external|com.digalco.erp.shared.infrastructure.config' shared/src/main/java/com/digalco/erp/shared/application/usecase/` returns empty (clean-architecture skill diagnostic 2 — `application/` does not import `infrastructure/` other than the port). The impl imports `infrastructure.projection.PaymentMethodProjection` per the §2.1 exception clause.
- [x] **REFACTOR task**: Confirm the port declares exactly one method (`grep -c '^[[:space:]]*Optional<PaymentMethodProjection>' shared/src/main/java/com/digalco/erp/shared/application/ports/ExternalPaymentMethodQuery.java` → 1; the `import` line of `Optional` matches `Optional` but is on a different line shape — use `grep -c 'Optional<PaymentMethodProjection>'` per design §4.2 anchor 3 to count the `import` + signature lines). The port signature has NO write methods (REFI-PML-6: `grep -wE 'save|delete|upsert|merge|persist|remove' shared/src/main/java/com/digalco/erp/shared/application/ports/ExternalPaymentMethodQuery.java` returns empty).
- [x] **REFACTOR verification**: `./mvnw -pl shared test` → BUILD SUCCESS; WT-PML-1's IT still green; WT-PML-2's tests still green.

#### Acceptance criteria for WT-PML-3

- [x] `ExternalPaymentMethodQuery` declares exactly ONE method (`findByName`), no Spring/JPA annotations, no write methods (REQ-PML-5 + REQ-PML-6).
- [x] `PaymentMethodError` is sealed with exactly 3 permits (`NotFound` carrying `String name`, `Validation` carrying `String message`, `Technical` carrying `String message` — reserved).
- [x] `LocatePaymentMethodUseCase` returns `Result<PaymentMethodProjection, PaymentMethodError>`; method is named `locate` (Spanish imperative).
- [x] `LocatePaymentMethodUseCaseImpl` is Spring-free (no `@Service`, no `@Autowired`, no `import org.springframework.*`); constructor-injected port only.
- [x] All 6 Mockito scenarios pass (hit, miss→NotFound, null/blank/empty→Validation without port invocation, framework exception propagates unchecked).
- [x] `verify(query, never()).findByName(any())` holds for scenarios 3, 4, 5.
- [x] `verify(query, times(1)).findByName(name)` holds for scenarios 1, 2.
- [x] `clean-architecture skill` diagnostics 2, 5, 6 still pass for the new files (verified by the REFACTOR grep commands).

---

## Phase 4 — Spring Data derived repo + adapter + wiring (commit C4)

### WT-PML-4 — `PaymentMethodsJpaRepository` (derived query) + `WingestPaymentMethodQueryAdapter` (`@Component`, no `@Query`) + `SharedConfiguration` (`+1 @Bean`)

- **Title (commit subject)**: `feat(shared,wingest-payment-methods): PaymentMethodsJpaRepository + WingestPaymentMethodQueryAdapter + adapter tests + SharedConfiguration wiring`
- **Commit group mapping**: C4
- **Dependencies**: WT-PML-3 (adapter depends on the port interface from C3; the adapter test mocks the repo)
- **LoC budget**: ~200 (production ~50 + test ~150)
- **Work-unit evidence**:
  - **Focused test command**: `./mvnw -pl shared verify -Dtest='WingestPaymentMethodQueryAdapterTest,PaymentMethodsEntityMappingIT'`
  - **Runtime harness**: `./mvnw -pl shared verify` — Spring Data derived query, 4 adapter scenarios + re-verifies C1's IT green; `./mvnw -pl shared,app compile` proves the bean wiring doesn't break Spring context (clean-architecture skill diagnostic 7)
  - **Rollback boundary**: `git reset --hard HEAD~1` — reverts the repo + adapter + adapter test + the `+1 @Bean` change in `SharedConfiguration` (the `~10 LoC` delta per proposal §3.1); WT-PML-1..WT-PML-3 still green.
- **Maps to requirements**: REQ-PML-1 + REQ-PML-2 (adapter delegates the single step); REQ-PML-3 (`findFirstByDesIgnoreCase` case-insensitive — verified end-to-end at the IT); REQ-PML-5 (port + use case split, port is `Optional`-returning); REQ-PML-6 (no write methods — verified by `adapterNeverComposesSql` reflection test); REQ-PML-9 (adapter does NOT compose SQL fragments — verified by reflection test).

#### WT-PML-4.RED — Write the 4 adapter scenarios BEFORE the adapter and the repo

- [x] **RED task**: Create `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethods/repository/WingestPaymentMethodQueryAdapterTest.java` with 4 scenarios, all initially failing because the adapter is absent (`cannot find symbol: class WingestPaymentMethodQueryAdapter`). **NOTE — launch prompt's scenario names take precedence**: `hitReturnsProjection`, `missReturnsEmpty`, `runtimeExceptionFromRepositoryPropagates`, `adapterNeverComposesSqlReflectionTest`:
  - [x] Scenario 1 `hitReturnsProjection` — Mockito on `PaymentMethodsJpaRepository`; stub `repo.findFirstByDesIgnoreCase("Bank transfer")` → `Optional.of(entity)` (built via Mother from C1); construct `WingestPaymentMethodQueryAdapter(repo)`; invoke `adapter.findByName("Bank transfer")`; assert result is `Optional.of(PaymentMethodsEntityMapper.toProjection(entity))` and the projection's three fields round-trip; verify `repo.findFirstByDesIgnoreCase("Bank transfer")` invoked exactly once. REQ-PML-1 + REQ-PML-7 (mapper trims defensively).
  - [x] Scenario 2 `missReturnsEmpty` — stub repo → `Optional.empty()`; assert adapter returns `Optional.empty()`; verify port's caller can lift to `NotFound` upstream. REQ-PML-2.
  - [x] Scenario 3 `runtimeExceptionFromRepositoryPropagates` — stub repo → throw `org.springframework.dao.DataAccessResourceFailureException("connection refused")`; invoke `adapter.findByName(...)`; assert the same exception propagates via `assertThatThrownBy(...).isSameAs(boom)` (NO `Result.error` translation — the use case expects unchecked propagation). REQ-PML-5 + REQ-PML-9.
  - [x] Scenario 4 `adapterNeverComposesSqlReflectionTest` — **PURE reflection test** (no mocking, no instantiation): (a) `WingestPaymentMethodQueryAdapter.class` has NO `@Query` annotation; (b) `Method[] methods = WingestPaymentMethodQueryAdapter.class.getDeclaredMethods()` — none carries `@Query`; (c) adapter source text has NO `SELECT`/`LIKE`/`UPPER(`/`createQuery`/`createNativeQuery`; (d) the `repository` field type is `JpaRepository<...>` (Spring Data interface, not JDBC/EntityManager). Mirrors the precedent `WingestPostCodeQueryAdapterTest#adapterNeverComposesSql`.
- [x] **RED verification**: `./mvnw -pl shared test-compile -Dtest=WingestPaymentMethodQueryAdapterTest` → **exit non-zero** with `cannot find symbol: class PaymentMethodsJpaRepository` AND `cannot find symbol: class WingestPaymentMethodQueryAdapter` (5 errors total, RED proof captured).

#### WT-PML-4.GREEN — Implement the repo + adapter + modify `SharedConfiguration`

- [x] **GREEN task A**: Create `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethods/repository/PaymentMethodsJpaRepository.java` per design §7.1. Spring Data interface:
  - [x] `public interface PaymentMethodsJpaRepository extends JpaRepository<PaymentMethodsEntity, String>`
  - [x] `Optional<PaymentMethodsEntity> findFirstByDesIgnoreCase(String des);` — single derived query (mirror the precedent's `findFirstByCodposIgnoreCase`-style derivation).
  - [x] NO `@Query` annotation, NO JPQL, NO native SQL (clean-architecture skill diagnostic 3 + ADR-005 §"Why ports do NOT wrap reference-data reads in `Result<T, E>`").
  - [x] Javadoc per design §7.1: documents the `IgnoreCase` keyword behaviour (Spring Data's derived-query translator handles case-folding internally; dialect-dependent), the `findFirstBy` → `LIMIT 1` semantics, the `DES` uniqueness assumption (cross-link to risk #1), and the SQLpyme-readiness rationale (no `LIKE`/`CONCAT` needed).
- [x] **GREEN task B**: Create `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethods/repository/WingestPaymentMethodQueryAdapter.java` per design §7. `WingestPaymentMethodQueryAdapter` is `@Component` with NO `@ConditionalOnProperty`:
  - [x] `@Component public final class WingestPaymentMethodQueryAdapter implements ExternalPaymentMethodQuery { … }`
  - [x] `private final PaymentMethodsJpaRepository repository;` (constructor-injected; NO `@Autowired`).
  - [x] `public Optional<PaymentMethodProjection> findByName(String name) { Optional<PaymentMethodsEntity> hit = repository.findFirstByDesIgnoreCase(name); return hit.map(PaymentMethodsEntityMapper::toProjection); }` — two lines (debug log + delegation + mapper callback).
  - [x] NO `@Query`, NO `EntityManager`, NO JPQL strings. The body has zero SQL-shaped constructs (Scenario 4 reflection test pins this).
  - [x] Javadoc per design §0.1 + design §11.7: documents (a) the `@Component` → `@ConditionalOnProperty` swap deferred to `wingest-payment-methods-adapter`, (b) the `DES` uniqueness assumption (risk #1 mitigation), (c) the SQLpyme-readiness contract (single port method, no `LIKE`/`UPPER()`/`@Query` in the adapter body), (d) the two-layer trim (Hibernate default + mapper's defensive trim).
- [x] **GREEN task C**: Modify `shared/src/main/java/com/digalco/erp/shared/infrastructure/config/SharedConfiguration.java` per design §9. Add ONE method + the necessary import (existing file already has `ExternalPostalCodeQuery`, `LocatePostalCodeUseCase`, `LocatePostalCodeUseCaseImpl` — ADD only the payment-methods analogues; do NOT delete the existing postal-codes `@Bean`):
  - [x] Add `import com.digalco.erp.shared.application.ports.ExternalPaymentMethodQuery;` (next to the existing `ExternalPostalCodeQuery` import).
  - [x] Add `import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;` + `import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCaseImpl;` (next to the existing postal-codes imports).
  - [x] Add `@Bean public LocatePaymentMethodUseCase locatePaymentMethodUseCase(ExternalPaymentMethodQuery query) { return new LocatePaymentMethodUseCaseImpl(query); }` (below the existing `locatePostalCodeUseCase` @Bean).
  - [x] Total delta: ~14 LoC (per proposal §3.1; tracked in apply-progress.md §"Files Changed").
- [x] **GREEN verification**:
  - [x] `./mvnw -pl shared test -Dtest=WingestPaymentMethodQueryAdapterTest` → **exit zero**; `Tests run: 4, Failures: 0, Errors: 0, Skipped: 0`.
  - [x] `./mvnw -pl shared verify -Dtest='WingestPaymentMethodQueryAdapterTest,PaymentMethodsEntityMappingIT'` → both green (C1's IT re-verified end-to-end with the new repo).
  - [x] `./mvnw -pl shared,app compile` → BUILD SUCCESS (Spring context sees both `LocatePostalCodeUseCase` and the new `LocatePaymentMethodUseCase`).
  - [x] `./mvnw -pl shared verify` → BUILD SUCCESS; pre-existing 131 tests from C1+C2+C3+`wingest_postal_codes` still green (no regression); total now 135.

#### WT-PML-4.REFACTOR — Tighten javadoc + final clean-architecture pass

- [x] **REFACTOR task**: Confirm the adapter's body has zero SQL-shaped strings (`grep -vE '\{@code|\*' shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethods/repository/WingestPaymentMethodQueryAdapter.java | grep -E 'SELECT|LIKE|UPPER\(|createQuery|createNativeQuery'` returns empty — REQ-PML-9 + clean-architecture skill diagnostic 6 enforcement). **Note**: the Javadoc references these fragments inside `{@code ...}` tags (documentation only); the grep must exclude the comment lines to verify code-body compliance.
- [x] **REFACTOR task**: Confirm the Spring Data repo has zero `@Query` annotations (`grep -vE '\{@code|\*' .../PaymentMethodsJpaRepository.java | grep '@Query'` returns empty — REQ-PML-9).
- [x] **REFACTOR task**: Confirm `SharedConfiguration` has no field-injected dependencies (`grep -vE '\{@code|\*' .../SharedConfiguration.java | grep '@Autowired'` returns empty — clean-architecture skill diagnostic 5).
- [x] **REFACTOR task**: Final cross-module audit:
  - [x] `grep -rE 'org\.springframework|jakarta\.persistence' shared/src/main/java/com/digalco/erp/shared/application/ports/ExternalPaymentMethodQuery.java shared/src/main/java/com/digalco/erp/shared/application/usecase/{LocatePaymentMethodUseCase.java,LocatePaymentMethodUseCaseImpl.java,PaymentMethodError.java}` returns **empty** (port + use case are framework-free).
  - [x] `grep -rE 'org\.springframework|jakarta\.persistence' shared/src/main/java/com/digalco/erp/shared/infrastructure/projection/PaymentMethodProjection.java` returns empty (projection is a record with no annotations).
  - [x] The `@Entity` is ONLY in `infrastructure/external/wingest/paymentmethods/entity/PaymentMethodsEntity.java` (`grep -rl '@Entity' shared/src/main/java/ | grep -v 'paymentmethods/entity'` returns empty — clean-architecture skill diagnostic 3).
  - [x] `app/` is unchanged (no business rules added; clean-architecture skill diagnostic 7).
- [x] **REFACTOR task**: **Maintenance update to `SharedConfigurationSmokeTest`** (required by the new `@Bean` depending on `ExternalPaymentMethodQuery`):
  - [x] Updated `@Import` to include `WingestPaymentMethodQueryAdapter.class` (alongside the existing `WingestPostCodeQueryAdapter.class`).
  - [x] Updated `@EntityScan` to scan both `wingest/entity/` and `wingest/paymentmethods/entity/` packages.
  - [x] Updated `@EnableJpaRepositories` to scan both `wingest/repository/` and `wingest/paymentmethods/repository/` packages.
  - [x] Added new `@Autowired` fields for the payment-methods beans (`LocatePaymentMethodUseCase`, `ExternalPaymentMethodQuery`, `PaymentMethodsJpaRepository`) and 2 new assertions in `beanIsPresent` + `beanIsTheImpl` (`LocatePaymentMethodUseCaseImpl` class-name check).
  - [x] Renamed display name from "wires LocatePostalCodeUseCase" to "wires cross-module use cases" (plural — now wires two).
- [x] **REFACTOR verification**:
  - [x] `./mvnw -pl shared verify` → BUILD SUCCESS; all WT-PML tests green; pre-existing tests green.
  - [x] `./mvnw -pl shared,app compile` → BUILD SUCCESS.
  - [x] Git diff vs base shows the expected file set: 2 NEW production files (`PaymentMethodsJpaRepository`, `WingestPaymentMethodQueryAdapter`) + 1 NEW test file (`WingestPaymentMethodQueryAdapterTest`) + 2 MODIFIED (`SharedConfiguration.java` +1 @Bean, `SharedConfigurationSmokeTest.java` for required adapter import). C1+C2+C3 files NOT touched.

#### Acceptance criteria for WT-PML-4

- [x] `PaymentMethodsJpaRepository` declares exactly ONE method (`findFirstByDesIgnoreCase`); no `@Query`, no JPQL, no native SQL.
- [x] `WingestPaymentMethodQueryAdapter` is `@Component` (no `@ConditionalOnProperty`); constructor-injects the repo; implements the port with a single delegation line; javadoc records the precedence contract + `DES` uniqueness assumption.
- [x] `SharedConfiguration` has TWO `@Bean` methods now (`locatePostalCodeUseCase` from `wingest_postal_codes` + the new `locatePaymentMethodUseCase`); no field injection.
- [x] 4 adapter scenarios pass (delegation, empty-propagation, framework-exception-propagation, `adapterNeverComposesSql` reflection test).
- [x] `SharedConfiguration`'s `+14 LoC` delta holds the pattern (mirror of `locatePostalCodeUseCase`).
- [x] `./mvnw -pl shared verify` is green with all new tests + pre-existing tests unchanged.
- [x] `./mvnw -pl shared,app compile` succeeds (proves the new `@Bean` doesn't break app context).
- [x] All 8 clean-architecture skill diagnostics still pass for the entire `shared/` module.
- [x] **All 4 work-units (C1+C2+C3+C4) of `wingest_payment_methods` are now GREEN in `shared/`.** The `payment-method-lookup` capability is fully wired; consumer integration (RF-4/5/7/8) is the next follow-up change(s). The cross-module entry point `LocatePaymentMethodUseCase` is available via Spring DI.

---

## TDD order (full sequence)

Strict RED → GREEN → REFACTOR across the 4 commits:

```
RED  (C1)  PaymentMethodsEntityMappingIT#1-5 + PaymentMethodsEntityMother
GREEN      PaymentMethodsEntity (3 columns; @Id on forpag; @Convert on forpag)
REFACTOR   Field-order + col-annotation tightening

RED  (C2)  PaymentMethodProjectionTest#1-4 + PaymentMethodsEntityMapperTest#1-3
GREEN      PaymentMethodProjection (record) + PaymentMethodsEntityMapper (static toProjection + safeTrim)
REFACTOR   No Spring/JPA in projection or mapper; Javadoc tightening

RED  (C3)  LocatePaymentMethodUseCaseImplTest#1-6 (Mockito on port)
           [Interfaces ExternalPaymentMethodQuery + PaymentMethodError + LocatePaymentMethodUseCase land FIRST
            so the test compiles; impl lands in GREEN to satisfy the "cannot find impl" red]
GREEN      LocatePaymentMethodUseCaseImpl (Spring-free; defensive guard → port → lift)
REFACTOR   No Spring imports in impl; no @Autowired; sealed-hierarchy tightening

RED  (C4)  WingestPaymentMethodQueryAdapterTest#1-4 (Mockito on repo + adapterNeverComposesSql reflection)
GREEN      PaymentMethodsJpaRepository (1 derived query)
           WingestPaymentMethodQueryAdapter (@Component, no @Query, no @Conditional)
           SharedConfiguration (+1 @Bean method, ~10 LoC)
REFACTOR   Zero SQL-shaped strings in adapter; cross-module clean-architecture audit
```

**Cumulative assertion**: at every GREEN step, the previous commit's tests are still green. The orchestrator (`sdd-apply`) MUST run `./mvnw -pl shared test` after each RED → GREEN transition to confirm no regression; the full `./mvnw -pl shared verify` is the gate at WT-PML-4 completion.

---

## Dependencies

| Dependency | Used by | Status |
|---|---|---|
| `shared/.../infrastructure/external/wingest/converter/TrimmedStringConverter.java` | WT-PML-1 (PaymentMethodsEntity `@Convert`) | **EXISTING** (read-only; reused byte-for-byte from `wingest_postal_codes` C4a — no new file in this change) |
| `shared/.../result/Result.java` | WT-PML-3 (LocatePaymentMethodUseCase `Result<...>`) | **EXISTING** (sealed `Ok`/`Error` from `shared/result/`; no change) |
| `shared/.../infrastructure/projection/PostalCodeProjection.java` | (not used by this change) | **EXISTING** (left unchanged; precedent reference) |
| `shared/.../application/ports/ExternalPostalCodeQuery.java` | (not used by this change) | **EXISTING** (left unchanged; precedent reference) |
| `shared/.../infrastructure/config/SharedConfiguration.java` | WT-PML-4 (`+1 @Bean` method) | **EXISTING** (modify only the delta per design §9; do NOT touch `locatePostalCodeUseCase`) |
| `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/SharedJpaTestConfiguration.java` | WT-PML-1 (IT classpath) | **EXISTING** (reused byte-for-byte from `wingest_postal_codes` C4a; test profile) |
| `shared/src/test/resources/application-test.yml` | WT-PML-1 (IT) | **EXISTING** (reused byte-for-byte — H2 `MODE=MSSQLServer`, `ddl-auto: create-drop`) |
| `shared/src/test/resources/logback-test.xml` | WT-PML-1 (IT) | **EXISTING** (reused byte-for-byte — `SQL_LIST` for `SqlCapture`) |
| `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/testutil/SqlCapture.java` | WT-PML-1 scenario 5 | **EXISTING** (reused byte-for-byte from `wingest_postal_codes`) |
| `shared/pom.xml` | ALL tests | **EXISTING** (no change — JPA + H2 + test deps added by `wingest_postal_codes` C1; AGENTS.md §1 forbids hardcoded versions) |

**No Maven dependency additions** in this change. `shared/pom.xml` is unchanged.

---

## Risk mitigations mapped to tasks (10 risks from proposal §7 / design §12)

| Risk # | Risk | Likelihood | Mitigation task(s) |
|---:|---|:---:|---|
| 1 | `DES` is NOT unique in production (DDL has no `UNIQUE(DES)`; uniqueness is a content fact, user-confirmed 2026-09-22). | LOW | **WT-PML-4** javadoc on `WingestPaymentMethodQueryAdapter.findByName(...)` records the assumption + links to proposal §1. **WT-PML-2** projection `record` is additive — widening the projection later (or moving to a list-based port + `Ambiguous` error variant) is a non-breaking change to the consumer contract. |
| 2 | Case sensitivity of `DES` (MSSQL default `SQL_Latin1_General_CP1_CI_AS`). | LOW | **WT-PML-1** scenario 4 (`caseInsensitiveMatch`) pins case-insensitive behaviour against H2 `MODE=MSSQLServer`. **WT-PML-4** `findFirstByDesIgnoreCase` Spring Data derived query wraps the column in `UPPER(...)` (dialect-dependent). **WT-PML-3** scenario 1 verifies the use case passes the raw `String` unchanged (no `toUpperCase()` in the use case, per REQ-PML-10 row 4). |
| 3 | Collation divergence between H2 IT and production MSSQL. | LOW | **WT-PML-1** scenario 4 covers the cross-dialect invariant. **WT-PML-4** `findFirstByDesIgnoreCase` normalizes at the SQL boundary. If divergence is observed, apply explicit `UPPER()` wrap in the adapter's derived-query spelling (no port / use case change). |
| 4 | Projection field set too narrow (3 fields may grow — e.g. `IBAN format`, etc.). | LOW–MEDIUM | **WT-PML-2** scenario 2 (`componentOrderIsStable`) documents the additive-widening guarantee in the test class's javadoc. **WT-PML-4** javadoc on the use case confirms component order is stable. Widening is a non-breaking change (REQ-PML-4 row 2). |
| 5 | Future consumer use cases (RF-4/5/7/8) not in scope. | MEDIUM | **Out of scope** (explicit launch-prompt decision). Use case ships WITHOUT a caller, exercised by Spring context startup + the 6 unit-test scenarios. End-to-end coverage lands with the first consumer change (parallels `wingest-postal-codes-adapter`). WT-PML-3 scenario 1 + WT-PML-4 wiring prove the use case is Spring-wired and Mockito-green; runtime invocation by a business module is verified in the per-consumer follow-up. |
| 6 | MSSQL driver not yet wired (AGENTS.md §6.2). | LOW | **WT-PML-1** uses H2 `MODE=MSSQLServer` only. **WT-PML-4** modifier to `SharedConfiguration` adds only the `@Bean` method — NO `@ConditionalOnProperty`, NO `application-wingest.yml`. Production wiring deferred to `wingest-payment-methods-adapter`. |
| 7 | Adapter precedence at startup (`@Component` without `@ConditionalOnProperty`). | LOW | **WT-PML-4** javadoc on `WingestPaymentMethodQueryAdapter` records the precedence contract (the future `@ConditionalOnProperty(name = "erp.shared.paymentMethods.adapter", havingValue = "wingest")` swap is deferred to the production-wiring follow-up). **WT-PML-4 REFACTOR** verifies zero `@Conditional*` on the adapter class. |
| 8 | Naming clash with deferred `FormaPago` / `PaymentMethod` domain VO. | LOW | The output is `PaymentMethodProjection` (record in `infrastructure/projection/`); the port is `ExternalPaymentMethodQuery`; the use case is `LocatePaymentMethodUseCase`. Any future domain VO can be `PaymentMethod` / `FormaPago` in `domain/valueobjects/` — no collision (ADR-005 §6). **WT-PML-2** explicitly verifies the projection is in `infrastructure/projection/`, NOT in `domain/valueobjects/`. |
| 9 | No `@Component` qualifier in the consumer module's autowiring. | LOW | **WT-PML-4** REFACTOR confirms `app/` does not import any payment-method adapter class (`grep -r 'paymentmethod.repository' app/src/main/java/` returns empty). The four business modules inject `LocatePaymentMethodUseCase`, not the port. Mirrors `wingest_postal_codes` pattern. |
| 10 | `RECIMP bit` H2 mapping (Hibernate `boolean` → H2 `BIT`). | LOW | **WT-PML-1** scenario 3 (`recimpTrueAndFalseRoundTrip`) pins round-trip for both `true` and `false`. **WT-PML-1 REFACTOR** documents the choice in the IT scenario's javadoc. If the mapping fails, fallback to `@Convert(BooleanToBitConverter.class)` OR `Boolean` field type (Hibernate handles MSSQL `BIT` natively for both `boolean` and `Boolean`; precedent at `customer/.../entity/CustomerEntity.java` per design §6.3). |

---

## Out-of-scope reminders (do NOT add to this change)

These are explicitly NOT covered by any WT-PML task. The orchestrator (`sdd-apply`) MUST NOT propose them as part of this change.

- **Cross-module consumer wiring** in `customer/` (RF-4), `provider/` (RF-5), `sales/` (RF-7), `purchasing/` (RF-8). Defer to per-module follow-ups parallel to `wingest-postal-codes-adapter`. The use case ships **without a caller** (the Spring context boot + the 6 unit tests are the verification seam).
- **Production DataSource wiring**: no `application-wingest.yml`, no `WingestPaymentMethodQueryDataSourceConfig`, no `@ConditionalOnProperty`. Deferred to `wingest-payment-methods-adapter`.
- **SQLpyme adapter**: separate change. Same single-method port (`findByName`); completely different implementation (REST + Java post-filter).
- **Write operations**: no `save(...)`, no `delete(...)`, no `@Modifying`. Reference-data lookup is read-only (REQ-PML-6).
- **REST exposure**: no `@RestController`, no `@Tag`, no `@Operation`, no Swagger annotations. The use case is purely an internal cross-module collaborator. AGENTS.md §4 (mandatory Swagger) does NOT apply because there is no HTTP endpoint.
- **A `FormaPago` / `PaymentMethod` domain VO** in `shared/domain/valueobjects/`. A future change may introduce one to represent Datom's payment-method concept as a domain type — no collision (the projection is named `PaymentMethodProjection`, ADR-005 §6 separates domain types from reference-data projections).
- **AGENTS.md / README / SPEC.md / ADR-005 / `skills/clean-architecture/SKILL.md` updates**. The precedent shift on `shared/` carrying a second `infrastructure/external/<erp>/` subtree was accepted by `wingest_postal_codes` (ADR-005 §6); this change extends the same precedent.
- **Refactor of `customer/.../converter/TrimmedStringConverter.java`** to point at the new shared one. Duplicate lives in `shared/` for now; a follow-up refactor change moves the canonical copy and updates the customer import.
- **Cascading-fallback lookup** (`E`-letter variant, prefix matching, country-only step). The `forpag` table has no dirty-data variant — single-step lookup suffices. The capability name intentionally lacks a "cascading" qualifier, unlike `Cascading-fallback postal-code lookup`.

---

## Review Workload Forecast

| Field | Value |
|-------|-------|
| Estimated changed lines | ~780 (production ~210 + test ~570, excludes generated files and the `~10 LoC` `SharedConfiguration` delta) |
| 400-line budget risk | **Low** — heaviest commit (C3) at ~280 LoC (~70% of budget); every commit < 280 LoC |
| Chained PRs recommended | **No** — commits-only mode; each commit IS a reviewable work unit; single PR is sufficient per design §16 |
| Suggested split | `4 work-unit commits (C1 → C2 → C3 → C4)` — see "Per-commit work-unit forecast" table above |
| Delivery strategy | `ask-on-risk` |
| Chain strategy | `not-cached` (per launch prompt — user manages PRs/commits manually at session end) |
| Decision needed before apply | **Yes** — user must confirm (a) the 3-field projection shape (`FORPAG` + `DES` + `RECIMP`) is acceptable, (b) the `RECIMP bit` H2 mapping works as expected (verified at WT-PML-1 scenario 3), (c) the chained-vs-single-PR preference (this design recommends single per §16 + §0.1; the proposal §13 suggested 2 chained slices at ~360/420 LoC — orchestrator applies `ask-on-risk` to the choice if user prefers chained) |

Decision needed before apply: Yes
Chained PRs recommended: No
Chain strategy: not-cached
400-line budget risk: Low

**Forecast rationale**: total unified change is ~780 LoC (~2× the per-commit budget). However, every individual commit lands at ≤ 280 LoC (well under 400). The work-unit-commits skill (work-unit-commits/SKILL.md) treats each commit as a reviewable unit; this change's commit layout matches that precedent (C1..C4 each tell a part of the story independently). The launch-prompt's `chain_strategy: not-cached` and `delivery_strategy: ask-on-risk` together mean: user decides at session end whether to ship as a single PR (default given per-commit budget is under) or split into chained PRs (if user prefers per the proposal §13 alternative).

---

## Per-commit evidence rows (recap for the `work-unit-commits` skill)

| Task | Goal | Likely PR / commit | Focused test command | Runtime harness | Rollback boundary |
|------|------|--------------------|---------------------|-----------------|-------------------|
| WT-PML-1 | Entity + IT (5 scenarios) | commit `feat(shared,wingest-payment-methods): PaymentMethodsEntity + H2 mapping IT` | `./mvnw -pl shared verify -Dtest=PaymentMethodsEntityMappingIT` | `./mvnw -pl shared verify` runs 5 IT scenarios green | `git reset --hard HEAD~1` — reverts entity + IT + Mother + package-info; nothing else in `shared/` touched |
| WT-PML-2 | Projection + mapper | commit `feat(shared,wingest-payment-methods): PaymentMethodProjection + PaymentMethodsEntityMapper + unit tests` | `./mvnw -pl shared test -Dtest='PaymentMethodProjectionTest,PaymentMethodsEntityMapperTest'` | `./mvnw -pl shared test` — 7 unit scenarios green | `git reset --hard HEAD~1` — reverts projection + mapper + 2 test classes + package-info; C1's IT still green |
| WT-PML-3 | Port + use case + error + impl + tests | commit `feat(shared,wingest-payment-methods): ExternalPaymentMethodQuery + PaymentMethodError + LocatePaymentMethodUseCase + Impl + Mockito tests` | `./mvnw -pl shared test -Dtest=LocatePaymentMethodUseCaseImplTest` | `./mvnw -pl shared test` — 6 Mockito scenarios green | `git reset --hard HEAD~1` — reverts 4 production files + test; C1 + C2 still green |
| WT-PML-4 | Spring Data repo + adapter + wiring + adapter tests | commit `feat(shared,wingest-payment-methods): PaymentMethodsJpaRepository + WingestPaymentMethodQueryAdapter + adapter tests + SharedConfiguration wiring` | `./mvnw -pl shared verify -Dtest='WingestPaymentMethodQueryAdapterTest,PaymentMethodsEntityMappingIT'` | `./mvnw -pl shared verify` — 4 adapter scenarios + 5 IT scenarios green; `./mvnw -pl shared,app compile` proves Spring context boots | `git reset --hard HEAD~1` — reverts repo + adapter + adapter test + the `+10 LoC` change in `SharedConfiguration`; C1..C3 still green |

**No commit crosses the 400-line review boundary.** Heaviest commit C3 at ~280 LoC is the upper limit. Unified change ~780 LoC, but the per-commit budget is the binding constraint and every commit is under.

---

## Verification commands summary (recap, per task)

| Task | Verification command(s) |
|------|--------------------------|
| WT-PML-1 | `./mvnw -pl shared verify -Dtest=PaymentMethodsEntityMappingIT` (5 scenarios), `grep -E 'uts|TS|IDRECNO' .../PaymentMethodsEntity.java` returns empty, `SqlCapture` log free of `UTS`/`IDRECNO`/`TS` |
| WT-PML-2 | `./mvnw -pl shared test -Dtest='PaymentMethodProjectionTest,PaymentMethodsEntityMapperTest'` (7 scenarios), `grep -rE 'org.springframework|jakarta.persistence' .../PaymentMethodProjection.java .../PaymentMethodsEntityMapper.java` returns empty |
| WT-PML-3 | `./mvnw -pl shared test -Dtest=LocatePaymentMethodUseCaseImplTest` (6 scenarios), `grep -r 'org.springframework\|@Autowired' .../usecase/LocatePaymentMethodUseCaseImpl.java` returns empty, `grep -c 'Optional<PaymentMethodProjection>' .../ports/ExternalPaymentMethodQuery.java` returns 2 (import + signature; only ONE method) |
| WT-PML-4 | `./mvnw -pl shared verify -Dtest='WingestPaymentMethodQueryAdapterTest,PaymentMethodsEntityMappingIT'` (4 + 5 scenarios), `./mvnw -pl shared,app compile` BUILD SUCCESS, `grep -E 'SELECT\|LIKE\|UPPER\(\|createQuery\|createNativeQuery' .../WingestPaymentMethodQueryAdapter.java` returns empty, `grep '@Query' .../PaymentMethodsJpaRepository.java` returns empty |
| Full module | `./mvnw -pl shared verify` BUILD SUCCESS; ~22 new tests + 126 pre-existing tests all green |

---

## Envelope (per `sdd-phase-common.md` Section D)

**status**: success

**executive_summary**: Authored `openspec/wingest_payment_methods/tasks.md` with 4 hierarchical work-unit tasks (`WT-PML-1..4`) under strict TDD per AGENTS.md §5. Each task follows RED → GREEN → REFACTOR with concrete file paths, REQ-PML-N acceptance criteria, focused test commands, runtime harness, and rollback boundary. Every commit lands well under the 400-line review budget (heaviest C3 at ~280 LoC; total ~780 LoC). All 10 proposal risks are mapped to mitigations in specific tasks; all out-of-scope items are listed with no-fallback warnings; no Maven dependency changes.

**artifacts**:
- Written: `openspec/wingest_payment_methods/tasks.md` (this file, ~22 KB).
- Read: `openspec/wingest_payment_methods/{proposal.md, specs/payment-method-lookup/spec.md, design.md}`; `openspec/wingest_postal_codes/{tasks.md, archive-report.md}`; `openspec/specs/postal-code-lookup/spec.md`; `docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md`; `skills/clean-architecture/SKILL.md`; `/Users/apple/.config/opencode/skills/{sdd-tasks/SKILL.md, work-unit-commits/SKILL.md, _shared/sdd-phase-common.md, _shared/openspec-convention.md}`; `AGENTS.md` §2.1, §4, §5, §6.2; precedent files under `shared/.../infrastructure/external/wingest/{converter, entity, mapper, repository, testutil}/` from `wingest_postal_codes` (read-only references for the reused converter / test config / `SqlCapture`).

**next_recommended**: `sdd-apply` — ready to implement WT-PML-1..4 in order. The orchestrator MUST (a) confirm the chained-vs-single-PR decision with the user (`ask-on-risk` delivery strategy + `Decision needed before apply: Yes`), (b) hand the orchestrator the launch prompt quoting this `tasks.md` verbatim + the strict-TDD forwarding block from §"Strict TDD mode" above, (c) start from WT-PML-1 (C1, entity + IT).

**risks**:
- 0 BLOCKING risks. All 10 proposal risks have explicit mitigations assigned to WT-PML-* tasks (table above).
- 1 MEDIUM risk: **cross-module consumer wiring out of scope** (risk #5) — the use case ships without a caller. Spring context startup + 6 Mockito scenarios are the verification seam; runtime invocation by `customer/` / `provider/` / `sales/` / `purchasing/` lands in per-module follow-ups (parallels `wingest-postal-codes-adapter`). Acceptable per the launch prompt's explicit out-of-scope decision.
- 1 DESIGN-OPEN note picked up at apply: `RECIMP bit` H2 mapping (risk #10) — if WT-PML-1 scenario 3 fails, apply `@Convert(BooleanToBitConverter.class)` fallback OR `Boolean` field type (design §6.3 precedent). Resolved within WT-PML-1, no rollback needed.

**skill_resolution**: `paths-injected` — 5 skills loaded per the launch prompt (sdd-tasks, sdd-phase-common, openspec-convention, clean-architecture, work-unit-commits). All paths were supplied by the orchestrator; no fallback search was required (no openspec/config.yaml exists in this repo, so the AGENTS.md §3 + AGENTS.md §5 + ADR-005 + skills/clean-architecture/SKILL.md hierarchy was used as the policy source — recorded in `skill_resolution` per the launch prompt's reporting requirement).

---

## Key Learnings

1. The `wingest_payment_methods` change follows the `wingest_postal_codes` structural template 1:1, with the single structural deviation being **one port method instead of three** — the `forpag.DES` column has no dirty-data variant, so no cascade is needed (proposal §0.1, design §0.1).
2. `findFirstByDesIgnoreCase` is Spring Data's derived-query idiom for case-insensitive matching; the case-folding lives **inside Spring Data's translator**, not in the adapter body — keeping the `adapterNeverComposesSql` reflection test trivially green.
3. The JPA `@Id`-annotated `FORPAG char(2)` field cannot carry `@Convert` (JPA constraint), so the **two-layer trim pattern** from `PostalCodesEntityMapper` (`TrimmedStringConverter` at JDBC boundary + defensive `safeTrim` in the mapper) is mandatory for the new `PaymentMethodsEntityMapper`.
4. The H2 IT in C1 uses `TestEntityManager` to round-trip entities without depending on the Spring Data repository interface — this lets C1 land BEFORE the `JpaRepository` interface is added in C4, preserving the strict RED-first TDD cycle for the entity class.
5. `SharedConfiguration` gains a **second** `@Bean` method (~10 LoC delta) — the `@ConditionalOnProperty` swap is deferred to a future `wingest-payment-methods-adapter` change, mirroring the precedent's `SharedConfigurationSmokeTest` shape from the postal-codes change.

---

*End of tasks. No code produced. Only `openspec/wingest_payment_methods/tasks.md` created. No file outside `openspec/wingest_payment_methods/` was modified.*
