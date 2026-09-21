# Archive Report — `wingest_postal_codes`

> **Change**: `wingest_postal_codes`
> **Capability added**: `postal-code-lookup` (NEW)
> **Branch**: `feat/wingest-postal-codes`
> **Base commit**: `main@41c790c`
> **Total commits on branch**: 14
> **Period**: 2026-09-21 (single working day, change is tactical)
> **Artifact store**: openspec (file-based)
> **Pace**: interactive · **Delivery**: ask-on-risk · **Review policy**: 400 changed lines per commit (all commits under; none chained-PR'd)

---

## Summary

Shipped the first cross-module business capability in `shared/`: an
ERP-agnostic cascading-fallback postal-code lookup that four business
modules (customer, provider, sales, purchasing) will inject to derive
city / province / country from a `(country, postal code)` pair (RF-4,
RF-5, RF-7, RF-8). The change authored **ADR-005** (cross-ERP lookup
adapter convention + reference-data projections) and introduced the
`shared/infrastructure/projection/` + `Optional<Projection>` pattern that
the next cross-module lookup (Formas de pago) is expected to reuse. All
Wingest-specific ugliness — `char(10)` columns, the `E`-letter prefix
fallback, trim-on-read, MSSQL collation — lives entirely inside the
adapter; domain + port + projection + use case are ERP-agnostic and
ready for SQLpyme to replace the implementation later.

---

## Artifacts inventory

### OpenSpec artifacts (this change)

| Phase | File | Lines (approx.) |
|-------|------|----------------:|
| Explore | `openspec/wingest_postal_codes/explore.md` | ~390 |
| Proposal | `openspec/wingest_postal_codes/proposal.md` | ~410 |
| Spec | `openspec/wingest_postal_codes/spec.md` | ~270 |
| Design | `openspec/wingest_postal_codes/design.md` | ~940 |
| Tasks | `openspec/wingest_postal_codes/tasks.md` | ~655 |
| **Archive** | `openspec/wingest_postal_codes/archive-report.md` | this file |

### Synced delta spec (per OpenSpec convention)

| File | Purpose |
|------|---------|
| `openspec/specs/postal-code-lookup/spec.md` | The `postal-code-lookup` capability in canonical form (post-T-C9 reference-data projection, English narrative with reference to the Spanish Given/When/Then source). This is the first entry under `openspec/specs/` for this project. |

### ADRs authored / amended in this change

| File | Change | Status |
|------|--------|--------|
| `docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md` | NEW — Cross-ERP lookup adapter convention + reference-data projections section | ACCEPTED 2026-09-21 |

### Skill updates

| File | Change | Version |
|------|--------|---------|
| `skills/clean-architecture/SKILL.md` | Updated with reference-data projection pattern (§5 + 8th scoring diagnostic + extended trigger phrases) | 1.0 → 1.1 |

### Doc touch-ups (T-C7 — supersedes the deferred C7 placeholder)

| File | Change |
|------|--------|
| `AGENTS.md` | §2 row for `shared/` now reads "Cross-cutting types + cross-module ERP adapter subtrees for reference-data lookups (see ADR-005)"; §2.1 exception clause added (reference-data projection port); §6.2 notes `shared/` now ships JPA test deps + Wingest adapter; §8.1 ADR row added; §10 cross-references ADR-005. |
| `README.md` | "Primera capacidad transversal en `shared/`" section pointing at ADR-005 + cross-link. |
| `docs/requirements/SPEC.md` | "Auxiliary Tables" section — postal codes + Formas de pago as cross-module reference-data lookups following the ADR-005 pattern. |

---

## Final state

### Build / tests (verified 2026-09-21 against branch HEAD `aaee9d4`)

| Verification | Command | Result |
|--------------|---------|--------|
| Module compile | `./mvnw -pl shared -am compile` | **BUILD SUCCESS** |
| Unit tests | `./mvnw -pl shared test` | **126 tests passing**, 0 failures, 0 errors, 0 skipped |
| Integration tests (targeted) | `./mvnw -pl shared verify -Dtest='PostalCodesEntityMappingIT,LocatePostalCodeUseCaseImplTest,WingestPostCodeQueryAdapterTest,PostalCodesEntityMapperTest,TrimmedStringConverterTest,SharedConfigurationSmokeTest'` | **41 tests passing**, BUILD SUCCESS |

### Test composition

| Test class | Type | Scenarios | Notes |
|------------|------|----------:|-------|
| `PostalCodeTest` | unit | (removed by T-C9) | The `PostalCode` VO was deleted in commit `aaee9d4`; the use case takes raw `String` per ADR-005 reference-data projection pattern. |
| `CountryTest` | unit | 10 | ISO 3166 alpha-3 VO; auto-uppercases in compact constructor; throws on length ≠ 3 or non-alphanumeric. |
| `TrimmedStringConverterTest` | unit | 9 | `convertToEntityAttribute` (6) + `convertToDatabaseColumn` (3); mirrors customer precedent 1:1. |
| `PostalCodesEntityMapperTest` | unit | 4 | Entity → projection conversion + defensive trim on read. |
| `LocatePostalCodeUseCaseImplTest` | unit (Mockito) | 8 | All eight scenarios from `spec.md` covered: exact, cascade to prefix, cascade to E-variant, cascade to country, all-empty → NotFound, null postalCode never calls port, cascade ordering asserted with `verify(query, times(...))`. |
| `WingestPostCodeQueryAdapterTest` | unit (Mockito) | 7 | Delegation to Spring Data repo + SQL-fragment-leakage reflection test. |
| `PostalCodesEntityMappingIT` | IT (H2 `MODE=MSSQLServer`) | 10 | Column round-trip (CODPOS/POB/PROV/PAIS/CODPAIS), char-trim on read, varchar NOT trimmed, excluded columns absent from generated SQL, case-insensitive country match, `@Id` on CODPOS, prefix-with-E variant, country-only first-by-order. |
| `SharedConfigurationSmokeTest` | smoke | 3 | Spring context loads, `LocatePostalCodeUseCase` bean is wired, smoke verification of `@Bean` injection. |
| Pre-existing tests in `shared/` (Result, ResultMapper, LogSanitizer, Code, LegalName, TradeName, VatNumber, DomainException) | unit | 75 | Unchanged by this change. |
| **TOTAL** | | **126 surefire + 10 IT** | |

The **149-vs-126 discrepancy** (recorded in `engram`): 23 tests were
removed when the obsolete pre-T-C9 classes (`PostalCode`,
`PostalCodeEntry`, `PostalCodeEntryTest`, `PostalCodeTest`,
`WingestPostalCodeAdapter`, `WingestPostalCodeAdapterTest`,
`PoblacionJpaMapperTest`, `PoblacionWingestAdapterTest`) were finally
deleted in commit `aaee9d4`. The current 126 reflects the final
post-T-C9 state.

### Clean-architecture skill scoring — 8/8 pass band

| # | Diagnostic | Pass | How |
|---|------------|:----:|-----|
| 1 | `domain/` imports Spring/JPA | PASS | `Country.java` is a record with `requireNonNull` + regex validation; zero framework imports. |
| 2 | `application/` imports `infrastructure/` | PASS | `LocatePostalCodeUseCaseImpl` imports `application/ports/ExternalPostalCodeQuery` (port) + `domain/valueobjects/Country` + `infrastructure/projection/PostalCodeProjection` (projection, per §2.1 exception). |
| 3 | `@Entity` outside `infrastructure/` | PASS | `PostalCodesEntity` lives under `infrastructure/external/wingest/entity/`. |
| 4 | Use case returns JPA entity | PASS | Returns `PostalCodeProjection` (record projection); adapter maps entity → projection before returning from port. |
| 5 | `@Autowired` on field | PASS | Constructor injection only (verified by grep). |
| 6 | Port declared in `infrastructure/` | PASS | Port is `application/ports/ExternalPostalCodeQuery`; adapter is `infrastructure/external/wingest/repository/WingestPostCodeQueryAdapter`. |
| 7 | `app/` contains business rules | PASS | `app/` only wires beans; picks up `LocatePostalCodeUseCase` from `shared/` automatically. |
| 8 | Reference-data lookup modelled as domain VO instead of projection | PASS | `PostalCodeProjection` is a record in `infrastructure/projection/`; port returns `Optional<PostalCodeProjection>` directly; use case orchestrates the cascade. |

### Branch state

- **Base**: `main@41c790c`
- **Branch HEAD**: `aaee9d4` (clean working tree on `shared/` code; one
  untracked file `docs/sdd-archive-customer_dto_to_domain.md` unrelated
  to this change — see "Open follow-ups" below)
- **Merge to main**: **NOT PERFORMED** — user decision under ordinary
  repository policy; this change does not auto-merge.

---

## Decisions

### User's three pre-`/sdd-propose` decisions

| # | Decision | Value |
|---|----------|-------|
| 1 | Search algorithm | Step 1: exact match `CODPAIS = :pais AND CODPOS = :codigo`. Step 2: prefix with first 2 chars + `E`-prefix fallback (`CODPOS LIKE :prefijo OR CODPOS LIKE 'E' + :prefijo`). Step 3: country only `CODPAIS = :pais`. If `postalCode == null` → `Error(Validation)` early-return. |
| 2 | Country column | `CODPAIS` (NOT `CODPAIS3`). Used in JPA mapping AND in SQL filters. |
| 3 | Structure | `shared/` with new `application/{ports,usecase}/` and `infrastructure/external/wingest/{converter,entity,mapper,repository}/` sub-packages. |

### Strategic context (baked in)

- Wingest is a tactical patch; SQLpyme replaces it later.
- Domain + port + projection + use case MUST be ERP-agnostic; all
  Wingest-specific ugliness lives in the adapter.

### Architectural decisions made during the change

| # | Decision | Value | Source |
|---|----------|-------|--------|
| 4 | Return type — port | `Optional<PostalCodeProjection>` directly (NO `Result` wrapper). Framework failures propagate as unchecked exceptions to the HTTP layer. | T-C9 (c914469) — ADR-005 "Why ports do NOT wrap reference-data reads in `Result<T, E>`". |
| 5 | Return type — use case | `Result<PostalCodeProjection, PostalCodeError>` (consistency with `SyncCustomerUseCase`). | Proposal §3.1 + design §5. |
| 6 | Use case name | `locatePostalCode` (Spanish imperative) — final method `locate(...)`. | Proposal §3.1. |
| 7 | Country type | New `Country` VO (record, ISO 3166 alpha-3, auto-uppercases). NOT a reuse of `CountryCode` (alpha-2 fiscal enum). | Explore §4.2 + proposal §3.1. |
| 8 | Projection type | `record PostalCodeProjection(String codpos, String city, String province, String country, String countryCode)` — **five fields**, lives in `infrastructure/projection/`. | T-C9 — the original pre-T-C9 `PostalCodeProjection` was a 4-field VO with VOs as components; T-C9 simplified to five raw `String`s because VOs around reference-data fields add validation the use case does not own. |
| 9 | `TrimmedStringConverter` | Duplicate to `shared/.../wingest/converter/`. Follow-up refactor to dedupe with customer's copy. | Proposal §3.1 + explore §4.5. |
| 10 | Test strategy | H2 `MODE=MSSQLServer` for IT (mirror customer precedent). No Testcontainers MSSQL in this change. | AGENTS.md §6.2. |
| 11 | Production wiring | NOT in this change (no `@ConditionalOnProperty`, no `application-wingest.yml`). Deferred to `wingest-postal-codes-adapter`. | Proposal §3.2. |
| 12 | No REST exposure | No `@RestController`, no Swagger. Use case is internal cross-module collaborator. | Proposal §3.2 + AGENTS.md §4. |
| 13 | Port methods | Three methods (`findByFullCode`, `findByPrefix`, `findByCountry`) — NOT one method with a SQL-fragment parameter. Cascading is use-case-level behavior. | Proposal §5.1 + §6.1 (SQLpyme readiness). |
| 14 | **Reference-data projection pattern** | Projection type in `infrastructure/projection/`; port returns `Optional<Projection>` directly; use case handles business-level fallback; adapter maps JPA / REST / JDBC to projection via local mapper. Codified in AGENTS.md §2.1 (exception clause) + ADR-005 ("Reference-data projections" section) + `skills/clean-architecture/SKILL.md` §5. | T-C9 — the lesson learned from this change. |

---

## Architecture (final code structure)

```
shared/
├── domain/
│   ├── exception/
│   │   ├── DomainException.java              (existing)
│   │   ├── InvalidCodeException.java         (existing)
│   │   ├── InvalidCountryException.java      NEW  ← added in C2
│   │   ├── InvalidCustomerException.java     (existing)
│   │   ├── InvalidNameException.java         (existing)
│   │   └── InvalidVatNumberException.java    (existing)
│   └── valueobjects/
│       ├── Country.java                      NEW  ← ISO 3166 alpha-3 VO (C2)
│       ├── CountryCode.java                  (existing; alpha-2 fiscal enum)
│       ├── Code.java, LegalName.java,        (existing)
│       ├── TradeName.java, VatNumber.java    (existing)
│       └── (InvalidPostalCodeException DELETED in aaee9d4 — no VO to validate)
├── application/
│   ├── ports/
│   │   ├── ExternalPostalCodeQuery.java      NEW  ← 3 methods, Optional<PostalCodeProjection> (C3a, refactored in T-C8 + T-C9)
│   │   └── package-info.java                 NEW
│   └── usecase/
│       ├── LocatePostalCodeUseCase.java      NEW  ← interface (C3a)
│       ├── LocatePostalCodeUseCaseImpl.java  NEW  ← Spring-free cascade orchestrator (C3b)
│       ├── PostalCodeError.java              NEW  ← sealed NotFound/Validation/Technical (C3a)
│       └── package-info.java                 NEW
├── result/
│   ├── Result.java                            (existing — sealed Ok/Error)
│   └── package-info.java                      (existing)
└── infrastructure/
    ├── config/
    │   ├── SharedConfiguration.java           NEW  ← @Bean for LocatePostalCodeUseCase (C6)
    │   └── package-info.java                  NEW
    ├── external/
    │   ├── package-info.java                  NEW
    │   └── wingest/                           NEW  subtree (first of its kind)
    │       ├── package-info.java              NEW
    │       ├── converter/
    │       │   ├── TrimmedStringConverter.java    NEW  ← duplicate of customer's (C4a)
    │       │   └── package-info.java              NEW
    │       ├── entity/
    │       │   ├── PostalCodesEntity.java          NEW  ← @Entity, 5 cols (C4a)
    │       │   └── package-info.java              NEW
    │       ├── mapper/
    │       │   ├── PostalCodesEntityMapper.java   NEW  ← static toProjection (C4b)
    │       │   └── package-info.java              NEW
    │       └── repository/
    │           ├── PostalCodesJpaRepository.java  NEW  ← Spring Data + @Query (C5)
    │           ├── WingestPostCodeQueryAdapter.java NEW  ← implements port (C5)
    │           └── package-info.java              NEW
    ├── projection/
    │   ├── PostalCodeProjection.java          NEW  ← record (codpos, city, province, country, countryCode) — T-C9 (c914469)
    │   └── package-info.java                  NEW
    ├── http/  (ResultMapper — existing)
    ├── security/  (existing)
    └── util/  (LogSanitizer — existing)
```

---

## Commit log (14 commits, chronological)

| # | Hash | Subject |
|---|------|---------|
| 1 | `aab09a9` | `docs(shared,adr): ADR-005 cross-ERP lookup adapter convention + shared scope note` |
| 2 | `749888f` | `chore(shared): add spring-data-jpa + h2 (test) + module skeleton (package-infos)` |
| 3 | `d115c22` | `feat(shared): domain VOs (PostalCode, Country, PostalCodeEntry) with invariant tests` |
| 4 | `dcafb8f` | `feat(shared): PoblacionRepository port + ErrorPostalCode + use case interface` |
| 5 | `028a459` | `feat(shared): BuscarPoblacionUseCaseImpl cascade orchestrator + 8-scenario Mockito tests` |
| 6 | `d291e6d` | `feat(shared,wingest-postal-codes): PoblacionEntity + TrimmedStringConverter + H2 mapping IT` |
| 7 | `f0b3161` | `feat(shared,wingest-postal-codes): PoblacionJpaMapper + unit test` |
| 8 | `f57ef66` | `feat(shared,wingest-postal-codes): PoblacionJpaRepository + PoblacionWingestAdapter + adapter unit tests` |
| 9 | `3c2b9ea` | `feat(shared,wingest-postal-codes): SharedConfiguration @Bean wiring` |
| 10 | `ca41c41` | `refactor(shared,wingest-postal-codes): rename postal-codes identifiers to English (T-C8) [size:exception]` |
| 11 | `c914469` | `refactor(shared,wingest-postal-codes): restructure lookup as reference-data projection (T-C9) [size:exception]` |
| 12 | `6b04938` | `docs(shared,adr): consolidate wingest_postal_codes references + ADR-005 cross-links` |
| 13 | `e53fffe` | `docs(skills): update clean-architecture skill with reference-data projection pattern` |
| 14 | `aaee9d4` | `chore(shared): remove obsolete pre-T-C9 postal-code classes` |

Notes:
- Commits #10 and #11 are tagged `[size:exception]` per the
  work-unit-commits skill convention (they exceed the 400-line budget
  by being structural refactors over the existing change).
- Commit #12 (`6b04938`) SUPERSEDES the originally-planned T-C7
  (AGENTS.md + README touch-ups). The T-C7 deferral in proposal §8 was
  addressed in commit #12 as a doc-consolidation pass that includes the
  AGENTS.md cross-references + the SPEC.md "Auxiliary Tables" section.

---

## Risks (final)

| # | Risk | Status | Mitigation |
|---|------|--------|------------|
| 1 | **Phase 0 doc drift** — AGENTS.md §6.2 still says "no business logic yet". `shared/` now ships business logic. | Accepted (per proposal §8). Commit `6b04938` updates AGENTS.md §2/§6.2 to acknowledge `shared/` scope shift; "Phase 0" framing remains in §6.2 as historical context (not removed). | Resolved by doc consolidation in `6b04938`. |
| 2 | **`CODPAIS` numeric contents** — User chose `CODPAIS` (not `CODPAIS3`). If live DDL proves it is numeric (legacy Wingest convention), the adapter's `@Query` SQL fragment must change. | Open. Design §10.1 documents the one-shot DDL probe + IT scenario #7 (`caseInsensitiveCountryMatch`) as the evidence path. **No code change required for this change.** | Future `wingest-postal-codes-adapter` change runs the DDL probe against live Wingest; if numeric, swap `@Query` SQL to reference `CODPAIS3` (≈1 line per `@Query`). Domain + port + projection + use case untouched. |
| 3 | **H2 collation** — H2's `MODE=MSSQLServer` default collation is not identical to MSSQL `Modern_Spanish_CI_AS`. | Mitigated. SQL-boundary `WHERE UPPER(codpais) = UPPER(:codpais)` normalisation applied. Pinned by IT scenario #7 (`caseInsensitiveCountryMatch`). Cross-DB invariant holds (verified green on H2). | No further action. |
| 4 | **`char(10)` / `char(3)` padding** — JPA must trim on read AND write. | Mitigated. `TrimmedStringConverter` in `infrastructure/external/wingest/converter/`. Defensive trim in `PostalCodesEntityMapper.toProjection`. Pinned by IT scenarios #3, #4. | No further action. |
| 5 | **SQLpyme migration leaks via Wingest specifics** in domain/port/projection/use case. | Mitigated. Three independent port methods (no SQL-fragment parameter); all Wingest ugliness confined to `WingestPostCodeQueryAdapter` + `PostalCodesJpaRepository`. Verification anchor #8 (`grep`) pins the invariant. Codified as the **reference-data projection pattern** in ADR-005 + `skills/clean-architecture/SKILL.md` §5. | Codified; no further action. |
| 6 | **No Docker / Testcontainers in this change** | Accepted per AGENTS.md §6.2. H2-only IT. CI stays Docker-free. | Future `wingest-postal-codes-adapter` change may add Testcontainers MSSQL. |
| 7 | **Adapter precedence at startup** — Wingest `@Component` ships without `@ConditionalOnProperty`. If a future SQLpyme adapter co-wires, Spring fails with ambiguous bean. | Accepted. Javadoc note on `WingestPostCodeQueryAdapter` records the precedence contract. ADR-005 §2(c) documents the swap contract for SQLpyme authors. | Deferred `wingest-postal-codes-adapter` change owns the `@ConditionalOnProperty` swap. |
| 8 | **No current caller** — wiring not end-to-end exercised. | Mitigated for this change: `SharedConfigurationSmokeTest` verifies Spring context loads + `@Bean` is wired. | End-to-end coverage lands with first consumer change (customer or provider). |
| 9 | **`shared/pom.xml` precedent shift** — adding `spring-boot-starter-data-jpa` to `shared` crosses ADR-002 §4.3 boundary. | Accepted (user's launch-prompt decision). ADR-005 §5 records the precedent shift. No `dependencyManagement` change in the root pom (versions inherited). | Resolved by ADR-005. |
| 10 | **Failsafe plugin not bound in `shared/pom.xml`** — IT only runs via `-Dtest='...'`. | Open. Failsafe is declared in root pom but not bound to the verify lifecycle in `shared/pom.xml`. | Fix in ~5 lines: add `maven-failsafe-plugin` to `<build><plugins>` in `shared/pom.xml` and bind to `integration-test` + `verify` phases. Open follow-up, not blocking. |
| 11 | **Untracked file `docs/sdd-archive-customer_dto_to_domain.md`** — unrelated to this change. | Open. Present in the branch's working tree but not in any commit. | Investigate separately. May be a leftover from a different change's archive phase. |
| 12 | **`mem_save` failures throughout apply phase** — apply-progress ledger never persisted to engram. | Recorded. The git history (14 commits) is the canonical evidence ledger. | If the user wants engram persistence later, run a fresh `mem_save` with an explicit `session_id`. |

---

## Out of scope

The following items were explicitly out of scope for this change and
remain as future work:

1. **Consumer use cases** calling `locatePostalCode(...)`:
   - `customer/application/usecase/SyncCustomerUseCaseImpl` (RF-4)
   - `provider/application/usecase/SyncProviderUseCaseImpl` (RF-5)
   - `sales/application/usecase/SyncSalesDeliveryNoteUseCaseImpl` (RF-7)
   - `purchasing/application/usecase/SyncPurchaseDeliveryNoteUseCaseImpl` (RF-8)

   Each is a separate change per proposal §3.2. The cross-module
   wiring seam is in place (`SharedConfiguration.@Bean` +
   `ExternalPostalCodeQuery` port); consumers inject the use case
   directly without importing any adapter.

2. **Production DataSource wiring for Wingest** —
   `@ConditionalOnProperty(name = "erp.shared.postalCodes.adapter",
   havingValue = "wingest")`,
   `WingestPostalCodeProjectionDataSourceConfig`,
   `application-wingest.yml`,
   `WingestPostalCodeProjectionProperties`. Deferred to the
   `wingest-postal-codes-adapter` change (parallel to the deferred
   `wingest-customer-adapter`). The `@Component` on
   `WingestPostCodeQueryAdapter` ships without the conditional in this
   change; the javadoc note documents the swap.

3. **SQLpyme adapter** (REST client) — separate change. Same port,
   same domain, same projection, REST implementation. The change makes
   the swap cheap by keeping the port domain-type-only + `Optional`-only
   and the cascade in code, not SQL.

4. **Formas de pago (payment methods) lookup** — separate change.
   Expected to follow the same reference-data projection pattern
   (ADR-005 §6 review criteria: capability consumed by ≥ 2 business
   modules qualifies). Recorded in SPEC.md "Auxiliary Tables".

5. **REST exposure** — no `@RestController`, no Swagger annotations
   (per AGENTS.md §4 — Swagger is for the REST contract with Datom, not
   for in-process use cases).

6. **Refactor of `customer/.../converter/TrimmedStringConverter`** to
   point at the new shared one — duplicate lives in `shared/` for now;
   a follow-up refactor change moves the canonical copy and updates
   the customer import (per proposal §3.2).

7. **Caching of lookup results** — out of scope here. A future consumer
   change may add `@Cacheable` or its own caching seam.

8. **Testcontainers MSSQL** — this change uses H2 `MODE=MSSQLServer`
   only. Testcontainers MSSQL swap is deferred to the adapter
   production-wiring change.

---

## Next steps (for the user)

1. **Merge `feat/wingest-postal-codes` to `main`** when ready (this
   archive does NOT auto-merge). Use `gh pr create --base main --head
   feat/wingest-postal-codes` per the branch-pr skill; the change is
   `interactive` / `ask-on-risk` pace, so review your call.

2. **Investigate the untracked file** `docs/sdd-archive-customer_dto_to_domain.md`
   on the branch working tree. It is unrelated to this change; decide
   whether to commit it under a different change, move it elsewhere, or
   delete it.

3. **Bind the failsafe plugin** in `shared/pom.xml` so the H2 IT
   (`PostalCodesEntityMappingIT`) runs automatically as part of
   `./mvnw -pl shared verify` without the `-Dtest=...` flag. Roughly 5
   lines in `shared/pom.xml`'s `<build><plugins>` block; mirrors the
   pattern already used by `customer/pom.xml`.

4. **Run a fresh `mem_save`** with an explicit `session_id` if you want
   the `wingest_postal_codes` apply-progress ledger persisted to
   engram. The git history is the canonical evidence ledger; engram
   persistence is optional.

5. **Plan the consumer changes** — each of customer / provider / sales /
   purchasing needs a follow-up change that injects
   `LocatePostalCodeUseCase` into its existing `Sync*UseCaseImpl`. Per
   proposal §3.2, these are four separate changes (not one) to keep
   the per-change review budget under 400 lines.

6. **Plan the production-wiring change** —
   `wingest-postal-codes-adapter` (parallel to the deferred
   `wingest-customer-adapter`). Owns the `@ConditionalOnProperty`
   swap, the `WingestPostalCodeProjectionDataSourceConfig`, and
   `application-wingest.yml`.

7. **Plan the SQLpyme adapter** as a parallel
   `sqlpyme-postal-codes-adapter` change once the production-wiring
   change lands. The reference-data projection pattern + the
   `Optional<PostalCodeProjection>` port signature + the three
   independent port methods make the swap a small REST + post-filter
   implementation.

8. **Plan the Formas de pago (payment methods) change** —
   `payment_methods` lookup. Expected to follow the same
   reference-data projection pattern. The capability becomes
   cross-module-qualifying under ADR-005 §6 the moment a second
   business module consumes it.

9. **Plan the `TrimmedStringConverter` dedupe** — refactor
   `customer/.../converter/TrimmedStringConverter` to import the
   shared copy. Touches `customer/pom.xml` (add `shared` dep already
   present) + one Java import line + removal of the duplicate file.

---

## Relevant files (final state, post-`aaee9d4`)

### New production files (under `shared/`)

- `shared/src/main/java/com/digalco/erp/shared/application/ports/ExternalPostalCodeQuery.java`
- `shared/src/main/java/com/digalco/erp/shared/application/ports/package-info.java`
- `shared/src/main/java/com/digalco/erp/shared/application/usecase/LocatePostalCodeUseCase.java`
- `shared/src/main/java/com/digalco/erp/shared/application/usecase/LocatePostalCodeUseCaseImpl.java`
- `shared/src/main/java/com/digalco/erp/shared/application/usecase/PostalCodeError.java`
- `shared/src/main/java/com/digalco/erp/shared/application/usecase/package-info.java`
- `shared/src/main/java/com/digalco/erp/shared/domain/exception/InvalidCountryException.java`
- `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/Country.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/config/SharedConfiguration.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/config/package-info.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/package-info.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/package-info.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/converter/TrimmedStringConverter.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/converter/package-info.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/PostalCodesEntity.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/package-info.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/mapper/PostalCodesEntityMapper.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/mapper/package-info.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/repository/PostalCodesJpaRepository.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/repository/WingestPostCodeQueryAdapter.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/repository/package-info.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/projection/PostalCodeProjection.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/projection/package-info.java`

### Modified production files

- `shared/pom.xml` — added `spring-boot-starter-data-jpa` (runtime) +
  test deps (`spring-boot-starter-test`, `spring-boot-data-jpa-test`,
  `spring-boot-jdbc-test`, `h2`).

### New test files

- `shared/src/test/java/com/digalco/erp/shared/application/usecase/LocatePostalCodeUseCaseImplTest.java`
- `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/CountryTest.java`
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/config/SharedConfigurationSmokeTest.java`
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/SharedJpaTestConfiguration.java`
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/converter/TrimmedStringConverterTest.java`
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/PostalCodesEntityMappingIT.java`
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/PostalCodesEntityMother.java`
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/mapper/PostalCodesEntityMapperTest.java`
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/repository/WingestPostCodeQueryAdapterTest.java`
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/testutil/SqlCapture.java`
- `shared/src/test/resources/application-test.yml` (H2 `MODE=MSSQLServer`)

### ADR + skill + doc updates

- `docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md` (NEW)
- `skills/clean-architecture/SKILL.md` (v1.0 → v1.1)
- `AGENTS.md` (§2 row for `shared/`, §2.1 exception clause, §6.2 update, §8.1 ADR row, §10 cross-references)
- `README.md` (cross-link to ADR-005 + "Primera capacidad transversal" section)
- `docs/requirements/SPEC.md` (Auxiliary Tables section)

### OpenSpec artifacts

- `openspec/wingest_postal_codes/explore.md`
- `openspec/wingest_postal_codes/proposal.md`
- `openspec/wingest_postal_codes/spec.md`
- `openspec/wingest_postal_codes/design.md`
- `openspec/wingest_postal_codes/tasks.md`
- `openspec/wingest_postal_codes/archive-report.md` (this file)
- `openspec/specs/postal-code-lookup/spec.md` (synced delta spec)

---

*End of archive. No git commit created for the archive report itself
(the project's archive convention lives in `openspec/<change>/` without
requiring a git commit). The archive report is a record, not a code
change.*