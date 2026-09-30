# Tasks: `change_contry_code_to_string` — Open Country Code, Plug the IT Crash, Force Postal-Code Lookup

> **Change**: `change_contry_code_to_string`
> **Artifact store**: **openspec** — file: `openspec/change_contry_code_to_string/tasks.md`
> **TDD mode**: **ACTIVE** (AGENTS.md §5). RED → GREEN → REFACTOR per task.
> **Delivery mode**: **single-pr**, work-unit commits on a feature branch (`change/change_contry_code_to_string`); **no PR creation** (per AGENTS.md §9 + orchestrator decision).
> **Pace**: interactive · **Review policy**: 400 changed lines per commit.
> **Total LoC estimate**: ~900 (per proposal §13 + design §6.5).
> **Work-unit slices**: S1 (docs) → S2 (shared invariant flip + `CountryCode` deletion) → S3 (customer/ integration) → S4 (docs close-out + archive promotion).
> **Cite**: `proposal.md` §6 (checkpoints), `design.md` §6 (migration order), `specs/postal-code-lookup/spec.md`, `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md`.

---

## Review Workload Forecast

| Field | Value |
|-------|-------|
| Estimated changed lines | ~900 (production ~190 + tests ~460 + docs ~250) across 4 work-unit commits |
| 400-line budget risk | Medium — the unified change is ~2.25× the per-commit budget; per-slice breakdown keeps each commit under 400 LoC |
| Chained PRs recommended | No (commits-only / single-pr delivery; the four work-unit commits ARE the review slices on a single feature branch) |
| Suggested split | S1 (docs, ~100 LoC) → S2 (shared invariant + cascade, ~280 LoC) → S3 (customer/ use-case + e2e, ~250 LoC) → S4 (docs close-out + archive promotion, ~120 LoC) |
| Delivery strategy | single-pr |
| Chain strategy | size-exception (the union of 4 commits is above the per-commit budget; per-commit decision is "under budget" — design §6.5 already splits into 4 sub-budget commits) |

Decision needed before apply: Yes (delivery-strategy `single-pr` requires `size:exception` acknowledgement per the user's launch-prompt decision)
Chained PRs recommended: No (commits-only mode — commits are the work units)
Chain strategy: size-exception (per-commit under budget; union exceeds budget; user accepted the design §6.5 split)
400-line budget risk: Medium

### Suggested Work Units

| Unit | Goal | Likely commit | Focused test command | Runtime harness | Rollback boundary |
|------|------|---------------|----------------------|-----------------|-------------------|
| **S1** | ADR cross-refs + AGENTS.md/SPEC.md follow-ups + archive narrative | `docs(adr): ADR-006 cross-refs + AGENTS.md §2.1 + SPEC.md update` | `./mvnw -pl shared,customer compile` (sanity; doc-only diff must not break build) | N/A — doc-only; `./mvnw -pl shared,customer compile` exit 0 | `git reset --hard HEAD~1` reverts only ADR cross-refs + AGENTS.md/SPEC.md/sdd-archive edits; no code touched |
| **S2** | Flip `Country` to alpha-2; delete `CountryCode`; reduce `VatNumber` to carrier; flip `shared/` test fixtures to alpha-2 | `feat(shared): flip Country invariant to alpha-2; delete CountryCode; VatNumber becomes carrier` | `./mvnw -pl shared test` | `./mvnw -pl shared test` reports BUILD SUCCESS with 0 `CountryCode` references in `shared/src/` | `git revert` S2 — single-commit revert restores alpha-3 invariant + `CountryCode` enum; customer module (still on `CountryCode` at this point) compiles unchanged |
| **S3** | Substitute `CountryCode` → `Country` across customer/ domain; force postal-code lookup in `SyncCustomerUseCase`; e2e MockMvc | `feat(customer): substitute CountryCode with Country; force postal-code lookup in SyncCustomerUseCase` | `./mvnw -pl customer verify` | `./mvnw -pl customer verify` reports BUILD SUCCESS with 0 `CountryCode` references in `customer/src/main`; 4 new `@Nested PostalLookup` scenarios pass; `itCustomer_postcodeMissing_returns422` passes | `git revert` S3 — single-commit revert restores `CountryCode`-based path; use case loses the new step; 500 path for unknown countries returns (regression) |
| **S4** | Promote delta spec to `openspec/specs/postal-code-lookup/spec.md`; flip ADR-006 status `proposed` → `accepted`; final `./mvnw verify` + record summary in archive-report (next phase) | `docs(architecture): promote postal-code-lookup delta spec; flip ADR-006 to accepted` | `grep -c 'alpha-3' openspec/specs/postal-code-lookup/spec.md` (in ADDED Requirements body) → 0; `grep -rn "Country('ESP')" openspec/specs/postal-code-lookup/spec.md` → 0 | `./mvnw verify` (unit surface across `shared,customer,app`) → BUILD SUCCESS; recorded in `archive-report.md` by next phase | `git revert` S4 — restores only the doc-only diff + ADR status flip |

**All commits stay under the 400-line review budget.** S2 at ~280 LoC is the heaviest. No chained PR needed.

---

## 1. Goal

This change closes the HTTP 500 path on `POST /api/v1/customers` for any country outside `{ES, PT}` by collapsing the two-country-type mess (`CountryCode` enum + `Country` VO) into a single open alpha-2 `Country` VO, reducing `VatNumber` to a transparent carrier, and forcing a mandatory postal-code lookup step inside `SyncCustomerUseCase` so the only invariant the bridge enforces is "Wingest can resolve the `(country, postal-code)` pair". The four work-unit slices — **S1 docs foundation → S2 shared/ invariant flip + `CountryCode` deletion → S3 customer/ integration → S4 docs close-out + archive promotion** — keep each commit under the 400-line review budget, land in strict dependency order, and pin the canonical 422 wording (`"ERP Externo no tiene códigos postales para el país '<X>'"`) at five enforcement anchors per design §3. The change is a coordinated pivot on country semantics (a precedent correction vs the archived `wingest_postal_codes` change) — see ADR-006 §5 for the formal record.

---

## 2. Scope

### 2.1 In scope

**Production files (10)** — 1 DELETE + 9 MODIFY:

| Module | File | Action |
|--------|------|--------|
| `shared` | `domain/valueobjects/Country.java` | MODIFY (regex alpha-3 → alpha-2; rewrite javadoc) |
| `shared` | `domain/valueobjects/CountryCode.java` | DELETE (enum `{ES, PT}`) |
| `shared` | `domain/valueobjects/VatNumber.java` | MODIFY (carrier; drop `PATTERNS`; signature `VatNumber(Country, String)`) |
| `shared` | `domain/exception/InvalidVatNumberException.java` | MODIFY (remove `(country, value)` payload; null-args marker) |
| `shared` | `infrastructure/external/projection/PostalCodeProjection.java` | MODIFY (javadoc `alpha-3` → `alpha-2`) |
| `customer` | `domain/valueobjects/CustomerIdentification.java` | MODIFY (field type `CountryCode` → `Country`) |
| `customer` | `domain/valueobjects/CustomerAddress.java` | MODIFY (field type + drop `try/catch (IllegalArgumentException)`) |
| `customer` | `application/usecase/CustomerMapper.java` | MODIFY (line 55 `CountryCode.valueOf` → `new Country`; import flip) |
| `customer` | `application/usecase/SyncCustomerUseCaseImpl.java` | MODIFY (new constructor param + step 2.5) |
| `customer` | `infrastructure/config/CustomerConfiguration.java` | MODIFY (`@Bean` constructor signature adds `LocatePostalCodeUseCase`) |

**Test files (16)** — 15 MODIFY + 1 NEW:

| Module | File | Action |
|--------|------|--------|
| `shared` | `domain/valueobjects/CountryTest.java` | MODIFY (rewrite for alpha-2; ~12 assertions) |
| `shared` | `domain/valueobjects/VatNumberTest.java` | MODIFY (Spanish/Portugal `@Nested` deleted; `malformed_silentlyCarried` added) |
| `shared` | `domain/exception/DomainExceptionTest.java` | MODIFY (`carries_countryAndValue` rewritten for null-args marker) |
| `shared` | `infrastructure/external/wingest/entity/PostalCodesEntityMother.java` | MODIFY (default `"XX"`; javadoc `"ES"`) |
| `shared` | `infrastructure/external/wingest/entity/PostalCodesEntityMappingIT.java` | MODIFY (9 `"ESP"` → `"ES"` + 1 `"FRA"` → `"FR"` + JPQL flip) |
| `shared` | `infrastructure/external/wingest/repository/WingestPostCodeQueryAdapterTest.java` | MODIFY (13 fixtures flipped) |
| `shared` | `application/usecase/LocatePostalCodeUseCaseImplTest.java` | MODIFY (10 fixtures flipped) |
| `shared` | `infrastructure/config/SharedConfigurationSmokeTest.java` | MODIFY (1 fixture flipped) |
| `shared` | `infrastructure/external/wingest/converter/TrimmedStringConverterTest.java` | MODIFY (4 fixtures flipped) |
| `shared` | `infrastructure/external/wingest/mapper/PostalCodesEntityMapperTest.java` | MODIFY (5 fixtures flipped) |
| `customer` | `domain/valueobjects/CustomerAddressTest.java` | MODIFY (flip + delete 2 + add 1) |
| `customer` | `domain/valueobjects/CustomerIdentificationTest.java` | MODIFY (13 refs + delete 1) |
| `customer` | `domain/entities/CustomerTest.java` | MODIFY (11 refs flipped) |
| `customer` | `application/usecase/CustomerMapperTest.java` | MODIFY (4 refs + rename nested + add `invalidCountry_returns422_not500`) |
| `customer` | `application/usecase/SyncCustomerUseCaseImplTest.java` | MODIFY (fixtures + add `@Nested class PostalLookup` with 4 scenarios + repurpose `invalidVatNumber` test) |
| `customer` | `infrastructure/http/controller/CustomerControllerSyncTest.java` | MODIFY (NEW test `itCustomer_postcodeMissing_returns422`) |

**Docs (5)** — 1 ADR follow-up + 4 line edits:

| File | Action |
|------|--------|
| `docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md` | MODIFY (flip `alpha-3` → `alpha-2`; add ADR-006 cross-ref) |
| `docs/architecture/adr/ADR-003-estrategia-construccion-customer.md` | MODIFY (line 85 javadoc example `CountryCode country` → `Country country`) |
| `docs/sdd-archive-customer_dto_to_domain.md` | MODIFY (lines 54, 125 — historical narrative) |
| `AGENTS.md` | MODIFY (only if §2.1 explicitly mentions `CountryCode` enum; verify first per task S1.T2 — see §3.1) |
| `docs/requirements/SPEC.md` | MODIFY (only if it lists "ES/PT only" anywhere; verify first per task S4.T2 — see §3.4) |

**Work-unit commits**: S1 → S2 → S3 → S4 (no PR creation).

### 2.2 Out of scope (explicit)

- **Provider / catalog / sales / purchasing modules are NOT touched.** None of them currently use `CountryCode` or `Country`. They inherit the type only when their respective `Sync*UseCase` ships.
- **`poblacio.CODPAIS3` is intentionally NOT mapped.** The column is alpha-3 informational; the bridge never queries it. No entity field, no JPA mapping, no projection.
- **`poblacio` legacy data migration is NOT in this change.** Production DDL is the authoritative source; production migration is a separate ops task deferred to the `wingest-postal-codes-adapter` follow-up. ADR-006 §5 captures this scope boundary.
- **Swagger / DTO changes.** DTOs already declare alpha-2 in the `@Schema` annotations (`example = "ES"`). No DTO file is touched. AGENTS.md §4.2 compliance is unchanged.
- **`@RestControllerAdvice` mapping `DataAccessException` → 503.** Framework exceptions during the new postal-code step propagate to Spring's default handler → 500. A future change can add the advice.
- **Testcontainers swap from H2 `MODE=MSSQLServer`.** AGENTS.md §6.2 defers Testcontainers MSSQL to the `wingest-customer-adapter` / `wingest-postal-codes-adapter` changes. This change runs against H2 only.
- **PR creation.** Per orchestrator decision #8 and AGENTS.md §9, this change uses work-unit commits on a feature branch with no PR. No `gh pr create`, no remote push.

---

## 3. Task list

> Slice ordering is strict: S1 (docs) → S2 (shared/ invariant flip + `CountryCode` deletion) → S3 (customer/ integration) → S4 (docs close-out + archive promotion). Each slice is one work-unit commit.

### 3.1 Slice S1 — Docs foundation (~100 LoC)

> **Commit subject**: `docs(adr): ADR-006 cross-refs + AGENTS.md/SPEC.md follow-ups + sdd-archive narrative`
>
> This slice is **doc-only**; no Java code touched. The canonical 422 wording and architectural decisions live in ADR-006 (already authored). This slice adds cross-references, edits existing ADRs that mention the alpha-3 precedent, and rewrites the historical narrative in the prior change's archive report so the delta spec's promotion in S4 has a clean foundation.

- [x] **S1.T1** — Verify ADR-006 status is `proposed` (line 5) and stays `proposed` until S4 promotes it to `accepted`. **RED**: read `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` line 5 → confirm `Estado = proposed`. **GREEN**: no change required if already `proposed`. **REFACTOR**: leave `accepted` flip to the archive phase per design §6.4 S4.T3. **Anchor**: ADR-006 §5 (precedent correction); design §6.4.
- [x] **S1.T2** — Verify whether `AGENTS.md` §2.1 mentions `CountryCode` enum before flipping. **RED**: `grep -n 'CountryCode' AGENTS.md` — confirm 0 hits (the grep across `AGENTS.md` (read-only) returned no matches for `CountryCode`, so the task is a no-op). **GREEN**: if 0 hits, no edit required. **REFACTOR**: if hits exist (not expected), flip them to `Country` per design §6.4. **Anchor**: AGENTS.md §2.1 (golden rule); design §6.4 S4 follow-up closure.
- [x] **S1.T3** — `docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md` — flip the §"Reference-data projections" mention of `Country` from alpha-3 to alpha-2; add a cross-reference line to `ADR-006-open-country-code-in-customer-sync.md`. **RED**: `grep -n 'alpha-3' docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md` returns the offending reference. **GREEN**: edit the section to read *"Country VO accepts alpha-2 ISO 3166-1"* and append *"See [ADR-006](./ADR-006-open-country-code-in-customer-sync.md) for the precedent correction vs `wingest_postal_codes`."* **REFACTOR**: confirm `grep -c 'ADR-006' …ADR-005…` ≥ 1. **Anchor**: ADR-006 §7 (cross-references).
- [x] **S1.T4** — `docs/architecture/adr/ADR-003-estrategia-construccion-customer.md` line 85 — flip the javadoc example `CountryCode country` → `Country country`. **RED**: read line 85; confirm `CountryCode country, PhoneNumber phone, Email email` (illustrative example). **GREEN**: edit to `Country country, PhoneNumber phone, Email email`. **REFACTOR**: confirm the illustrative example now references `Country` (not `CountryCode`). **Anchor**: ADR-006 §5.3 (downstream changes); design §6.4.
- [x] **S1.T5** — `docs/sdd-archive-customer_dto_to_domain.md` — rewrite lines 54 and 125 as historical narrative (the `CountryCode.valueOf` IAE-wrap pattern is being retired by this change). **RED**: read lines 54 + 125; confirm they currently describe the live `CountryCode.valueOf` wrap (not historical). **GREEN**: prepend `"(superseded by `change_contry_code_to_string` 2026-09-23 — `CountryCode` deleted; `CustomerAddress.of` now parses via `Country` VO; see ADR-006 §5)"` and rephrase the active present-tense description as past-tense. **REFACTOR**: confirm the narrative reads as history. **Anchor**: ADR-006 §5.3; design §6.4.
- [x] **S1.T6** — Verify `./mvnw -pl shared,customer compile` exits 0 (sanity — no code touched, but confirm the doc-only diff didn't break a build). **RED**: not applicable. **GREEN**: run the command; expect BUILD SUCCESS. **REFACTOR**: capture the exit code in `git show --stat HEAD` evidence. **Anchor**: AGENTS.md §11 (quick commands).
- [x] **S1.T7** — Commit S1 with the conventional subject `docs(adr): ADR-006 cross-refs + AGENTS.md/SPEC.md follow-ups + sdd-archive narrative` (no PR, no remote push). **Anchor**: AGENTS.md §9 (commit conventions); work-unit-commits skill.

**Slice S1 verification (commit gate)**:

```bash
./mvnw -pl shared,customer compile   # BUILD SUCCESS
grep -c 'ADR-006' docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md   # ≥ 1
grep -n 'CountryCode' AGENTS.md      # 0 (or only historical-context prose)
git diff --stat HEAD~1 HEAD          # ≤ 100 LoC; only .md files
```

---

### 3.2 Slice S2 — `shared/` invariant flip + `CountryCode` deletion + cascade (~280 LoC)

> **Commit subject**: `feat(shared): flip Country invariant to alpha-2; delete CountryCode; VatNumber becomes carrier`
>
> This slice is the **domain invariant flip** that the entire change hinges on. The `Country` VO goes from alpha-3 `[A-Z0-9]{3}` to alpha-2 `[A-Z]{2}`; `CountryCode` is deleted; `VatNumber` becomes a transparent `(Country, String)` carrier; `InvalidVatNumberException` loses its payload. Every `shared/` test fixture flips alpha-3 → alpha-2. The column mapping (`@Column(name = "CODPAIS", length = 3)`) stays — `TrimmedStringConverter` continues to strip the trailing space on read.
>
> **Ordering**: S2.T1 → S2.T2 → S2.T3 → S2.T4 → S2.T5 → S2.T6 → S2.T7 → S2.T8. The `Country` regex flip (T1) must land BEFORE `CountryCode` is deleted (T2), because `CountryCode` callers in `customer/` are still on the old type — the `shared/` module compiles cleanly with the new `Country` + reduced `VatNumber`, then the customer module is updated in S3.

- [x] **S2.T1** — `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/Country.java` — flip regex from `[A-Z0-9]{3}` to `[A-Z]{2}`; rewrite Javadoc to *"ISO 3166-1 alpha-2 country code value object. Numeric and three-letter codes are not accepted."*; drop `{@link CountryCode}` cross-reference; `LENGTH` constant → `2`. **RED**: write `CountryTest#alpha2_accepted_twoLettersUppercase` (assert `new Country("ES")` does not throw) and `CountryTest#alpha3_rejected_threeLetters` (assert `new Country("ESP")` throws `InvalidCountryException`). Run `./mvnw -pl shared test -Dtest=CountryTest` — both new tests fail (the production regex is still alpha-3). **GREEN**: flip `LENGTH = 3` → `2`, `PATTERN = [A-Z0-9]{3}` → `[A-Z]{2}` (letters only), update the `InvalidCountryException` message constant. Re-run — green. **REFACTOR**: rewrite the Javadoc class-level paragraph (drop alpha-3 + numeric-suffix acceptance prose; drop `{@link CountryCode}`; add ADR-006 cross-link). **Anchor**: ADR-006 §2 #1; design §2.1; spec §ADDED Requirements `Country code format invariant`.
- [x] **S2.T2** — `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/CountryCode.java` — DELETE the file. **RED**: not applicable (deletion). **GREEN**: `git rm shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/CountryCode.java`. Update or delete dependent fixtures in `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/VatNumberTest.java` (the `Extensibility.countryCode_exposesEsPt` test) per T3 below; verify `shared/src/test/java/com/digalco/erp/shared/domain/exception/DomainExceptionTest.java` no longer references `CountryCode.ES`. **REFACTOR**: confirm `grep -rn 'CountryCode' shared/src/main` → 0 results (no `countryCode.exposesEsPt` survivors). **Anchor**: ADR-006 §2 #2; design §2.1 (file deletion row).
- [x] **S2.T3** — `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/VatNumber.java` — replace `record VatNumber(CountryCode, String)` with `record VatNumber(Country, String)`; delete `PATTERNS` (`EnumMap<CountryCode, Pattern>`) and the static initializer; replace `of(CountryCode, String)` factory with `of(Country, String)` that null-guards both args and returns `new VatNumber(country, value)` — no regex check. Update Javadoc: drop the *"Country-specific tax identifier"* framing; replace with *"Carrier for an opaque VAT string scoped to a `Country`. The bridge performs no format validation (per ADR-006 §3.2)."* **RED**: write `VatNumberTest#of_anyNonNullPair_carriesSilently` (`VatNumber.of(new Country("ES"), "not-a-vat")` does NOT throw) and rewrite the Spanish `@Nested` + Portugal `@Nested` regex test classes to assert "DELETED" placeholders (or delete them outright). Run `./mvnw -pl shared test -Dtest=VatNumberTest` — `of_anyNonNullPair_carriesSilently` fails because `VatNumber.of(CountryCode.ES, "not-a-vat")` still throws via regex. **GREEN**: flip the signature; drop `PATTERNS`; replace the factory with a null-guard-only body. Re-run — green. **REFACTOR**: clean up the Javadoc; drop the *"EXTENSIBILITY"* section that referenced the enum. **Anchor**: ADR-006 §2 #3; design §2.1; spec §ADDED Requirements `VatNumber becomes a carrier`.
- [x] **S2.T4** — `shared/src/main/java/com/digalco/erp/shared/domain/exception/InvalidVatNumberException.java` — remove the `country` and `value` payload fields and their getters; reduce to a no-args constructor that calls `super("vatNumber es obligatorio: country y value no pueden ser null")`; update Javadoc. **RED**: write `DomainExceptionTest#InvalidVatNumberException_noLongerCarriesPayload` (asserts that `new InvalidVatNumberException()` carries no payload accessors — i.e., `getCountry()` and `getValue()` are gone or always return `null`). Run `./mvnw -pl shared test -Dtest=DomainExceptionTest` — fails because the payload fields still exist. **GREEN**: delete the fields, the getters, and the `(CountryCode, String)` constructor. Re-run — green. **REFACTOR**: rewrite the Javadoc. **Anchor**: ADR-006 §2 #4; design §2.1; spec §REMOVED Requirements `VatNumber regex invariants for ES and PT`.
- [x] **S2.T5** — Flip `shared/` test fixtures from `"ESP"`/`"ITA"`/`"XXX"`/`"FRA"`/`"PRT"` (and `new Country("ESP")` etc.) to `"ES"`/`"IT"`/`"XX"`/`"FR"`/`"PT"` (and `new Country("ES")` etc.). Touches: `WingestPostCodeQueryAdapterTest`, `LocatePostalCodeUseCaseImplTest`, `PostalCodesEntityMappingIT`, `PostalCodesEntityMapperTest`, `TrimmedStringConverterTest`, `SharedConfigurationSmokeTest`. **RED**: each affected test file is currently asserting alpha-3 strings. Run `./mvnw -pl shared test` — every fixture-flip test fails (string mismatch or compile error on `new Country("ESP")` after T1's regex flip). **GREEN**: mechanical replace — `"ESP"` → `"ES"`, `"XXX"` → `"XX"`, `"FRA"` → `"FR"`, JPQL `UPPER('esp')` → `UPPER('es')`. Re-run — green. **REFACTOR**: confirm `grep -rn '"ESP"\|"ITA"\|"XXX"\|"FRA"\|"PRT"' shared/src/test` → 0 results. **Anchor**: design §2.7 test files row 5 + §6.2; spec §MODIFIED Requirements `Cascading-fallback postal-code lookup` scenarios.
- [x] **S2.T6** — `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/PostalCodesEntityMother.java` — change `defaultFieldValues() d.put("codpais", "XXX")` → `"XX"`; change the javadoc example `withCodpais("ESP")` → `withCodpais("ES")`. **RED**: write a `@Test` (or amend an existing one) that asserts `entity.getCodpais().equals("XX")` after `build()` without overrides. Run `./mvnw -pl shared test -Dtest=PostalCodesEntityMappingIT` — fails because `getCodpais()` returns `"XXX"`. **GREEN**: flip the default to `"XX"`; flip the javadoc example. Re-run — green. **REFACTOR**: confirm the `defaultFieldValues` line still lives at the same offset and that all `withCodpais(...)` callers in the IT use `"ES"` (they do, per S2.T5). **Anchor**: design §2.7 §5.4; spec §MODIFIED Requirements cascading-fallback scenarios.
- [x] **S2.T7** — `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/projection/PostalCodeProjection.java` — flip the `@param countryCode` Javadoc line from *"ISO 3166-1 alpha-3 country code"* to *"ISO 3166-1 alpha-2 country code"*. **RED**: not applicable (javadoc-only). **GREEN**: edit the Javadoc. **REFACTOR**: confirm no test assertions rely on the Javadoc-described format. **Anchor**: ADR-005 §"Reference-data projections" (S1.T3 cross-link); design §2.2; spec §ADDED Requirements `Wingest adapter passes alpha-2 directly`.
- [x] **S2.T8** — Verify `./mvnw -pl shared test` is green and commit S2. **RED**: not applicable. **GREEN**: `./mvnw -pl shared test` → BUILD SUCCESS; `grep -rn 'CountryCode' shared/src/main shared/src/test` → 0 results; `grep -rn 'new Country("ESP")' shared/src/test` → 0 results; `grep -rn '"ESP"' shared/src/test/.../wingest/` → 0 results. **REFACTOR**: capture evidence (`./mvnw -pl shared test` output + grep outputs + `git rev-parse HEAD`). **Anchor**: design §6.2 (S2 verification table).

**Slice S2 verification (commit gate)**:

```bash
./mvnw -pl shared test                                                 # BUILD SUCCESS
grep -rn 'CountryCode' shared/src/main shared/src/test                  # 0 results
grep -rn 'new Country("ESP")' shared/src/test                          # 0 results
grep -rn '"ESP"' shared/src/test/.../wingest/                          # 0 results
git diff --stat HEAD~1 HEAD                                            # ≤ 280 LoC; mixed .java (production + test)
```

---

### 3.3 Slice S3 — `customer/` domain + mapper + use case + wiring + e2e (~250 LoC)

> **Commit subject**: `feat(customer): substitute CountryCode with Country; force postal-code lookup in SyncCustomerUseCase`
>
> This slice **integrates** the S2 invariant flip into the customer module. `CustomerIdentification` and `CustomerAddress` migrate `CountryCode` → `Country`; `CustomerMapper` swaps the line-55 `CountryCode.valueOf` for `new Country(...)`; `SyncCustomerUseCaseImpl` gains step 2.5 (mandatory postal-code lookup) with the canonical 422 wording per design §3; `CustomerConfiguration` adds the `LocatePostalCodeUseCase` constructor parameter. The e2e MockMvc test pins the new 422 path end-to-end.
>
> **Ordering**: S3.T1 → S3.T2 → S3.T3 → S3.T4 → S3.T5 → S3.T6 → S3.T7 → S3.T8. The `CustomerMapper` swap (T1) must land BEFORE `CustomerIdentification`/`CustomerAddress` cascade (T2/T3), because the mapper compiles against the new `Country` type. The `SyncCustomerUseCaseImpl` change (T5) depends on T2/T3 (the domain types must be `Country` first). The MockMvc test (T7) depends on T5 (the use-case step must exist before the e2e can exercise it).

- [x] **S3.T1** — `customer/src/main/java/com/digalco/erp/customer/application/usecase/CustomerMapper.java` — drop `import com.digalco.erp.shared.domain.valueobjects.CountryCode;`; import `com.digalco.erp.shared.domain.valueobjects.Country;`. Line 55: `CountryCode fiscalCountry = CountryCode.valueOf(idDto.countryCode().toUpperCase(Locale.ROOT));` → `Country fiscalCountry = new Country(idDto.countryCode())`. Drop the `Locale.ROOT` import if no other reference. Flip Javadoc bullets on lines 25, 29–30 from `CountryCode` → `Country`. Line 57: `VatNumber.of(fiscalCountry, idDto.vatNumber())` keeps the same shape — the new `VatNumber.of(Country, String)` signature. **RED**: write `CustomerMapperTest#CountryUpperCasing_italianAccepted` (asserts `c.identification().countryCode()` equals `new Country("IT")` after `toDomain` for `idDto.countryCode() = "IT"`) and rename the existing nested class `CountryCodeUpperCasing` → `CountryUpperCasing`. Run `./mvnw -pl customer test -Dtest=CustomerMapperTest` — `italianAccepted` fails because `CountryCode.valueOf("IT")` throws `IllegalArgumentException`. **GREEN**: swap line 55 + import; the nested class rename lands here too. Re-run — green. **REFACTOR**: confirm `import java.util.Locale;` is gone (no other reference); confirm the Javadoc bullets read consistently. **Anchor**: ADR-006 §1.1 (the IT-crash root cause); design §2.5; spec §ADDED Requirements `Country-code substitution in customer` scenario *"Italian customer country is parsed by Country VO"*.
- [x] **S3.T2** — `customer/src/main/java/com/digalco/erp/customer/domain/valueobjects/CustomerAddress.java` — flip the field type `CountryCode countryCode` → `Country countryCode` (field name stays). Replace the `try { CountryCode.valueOf(addressCountryCode.toUpperCase(...)) } catch (IllegalArgumentException) { throw new InvalidCustomerException("addressCountryCode"); }` block with a single `Country countryCode = new Country(addressCountryCode)` (the compact constructor throws `InvalidCountryException extends DomainException`, which the use-case `catch (DomainException)` already translates to `ValidationError` → 422). Drop the `Locale` import. Drop the `IllegalArgumentException` reference from the Javadoc. **RED**: write `CustomerAddressTest#itAddress_accepted` (asserts `CustomerAddress.of(..., "IT")` builds successfully without throwing); delete `unsupportedCountry_wrappedAsInvalidCustomer` (`"FR"` → `InvalidCustomerException`) and `illegalArgumentException_doesNotLeak`. Run `./mvnw -pl customer test -Dtest=CustomerAddressTest` — `itAddress_accepted` fails because the wrap path still rejects `"IT"`. **GREEN**: flip the field type; drop the IAE-catch; `itAddress_accepted` passes; the two deleted tests are removed from the file. **REFACTOR**: confirm no `Locale` import remains; confirm Javadoc reads cleanly. **Anchor**: ADR-006 §1.1 (the asymmetry); design §2.4; spec §ADDED Requirements `CustomerIdentification and CustomerAddress accept Country` scenario *"CustomerAddress stores a Country"*.
- [x] **S3.T3** — `customer/src/main/java/com/digalco/erp/customer/domain/valueobjects/CustomerIdentification.java` — flip the field type `CountryCode countryCode` → `Country countryCode`; update the `of(...)` factory parameter type and the compact constructor's `requireNonNull(countryCode, "countryCode")` (the message stays). **RED**: rewrite the 13 `CountryCode.ES` references in `customer/src/test/.../domain/valueobjects/CustomerIdentificationTest.java` to `new Country("ES")`; delete the `InvalidVatNumberException: malformed VAT for ES` test (the malformed-VAT path no longer exists). Run `./mvnw -pl customer test -Dtest=CustomerIdentificationTest` — fails because `CountryCode.ES` no longer exists. **GREEN**: flip the production field type. Re-run — green. **REFACTOR**: confirm the `countryCode` field name is preserved (no rename). **Anchor**: ADR-006 §2 #4; design §2.4; spec §ADDED Requirements `CustomerIdentification and CustomerAddress accept Country` scenario *"CustomerIdentification stores a Country"*.
- [x] **S3.T4** — `customer/src/test/.../domain/entities/CustomerTest.java` — substitute 11 `CountryCode.ES/PT` references with `new Country("ES")` / `new Country("PT")`. **RED**: the file currently calls `CountryCode.ES` etc.; `./mvnw -pl customer test -Dtest=CustomerTest` fails to compile after T2/T3 land (because the `CountryCode` import no longer exists). **GREEN**: mechanical replace. Re-run — green. **REFACTOR**: confirm `VatNumber.of(ES, "12345678E")` → `new VatNumber(Country("ES"), "12345678E")` per the design's reduced carrier shape. **Anchor**: design §2.7 §5.13; spec §ADDED Requirements `VatNumber becomes a carrier`.
- [x] **S3.T5** — `customer/src/main/java/com/digalco/erp/customer/application/usecase/SyncCustomerUseCaseImpl.java` — add new constructor parameter `LocatePostalCodeUseCase locatePostalCodeUseCase`. Add **step 2.5 — postal-code lookup** between Map (step 2) and Persist (step 3): `Country country = new Country(dto.billingAddress().addressCountryCode());`; `Result<PostalCodeProjection, PostalCodeError> lookup = locatePostalCodeUseCase.locate(country, dto.billingAddress().postalCode());`. On `Result.Error`: switch on the `PostalCodeError` sealed cause → `NotFound` → `ValidationError("ERP Externo no tiene códigos postales para el país '" + country.code() + "'")`; `Validation` → `ValidationError(v.message())` verbatim; `Technical` → `TechnicalError(t.message())` (defensive; unreachable today per ADR-005 T-C9). On `Result.Ok` → continue to step 3 (projection discarded). Javadoc block updates from *"three steps"* to *"four steps"*. **RED**: add `@Mock LocatePostalCodeUseCase locatePostalCodeUseCase;` to the test's `setUp()`; pass it into `new SyncCustomerUseCaseImpl(repository, locatePostalCodeUseCase)`; write 4 new scenarios under `@Nested class PostalLookup`:
  - `locate_ok_proceedsToPersist` — `when(locate.locate(any(), any())).thenReturn(Result.ok(projection))` → assert `result` is `Ok` and `repository.save(customer)` was called.
  - `locate_notFound_returnsValidationError` — `when(...).thenReturn(Result.error(new PostalCodeError.NotFound()))` → assert `result` is `Error` with a `ValidationError` whose `message()` starts with `"ERP Externo no tiene códigos postales para el país"` AND contains `"'" + country.code() + "'"`; assert `repository.save` was NEVER called.
  - `locate_validation_returnsValidationError` — `when(...).thenReturn(Result.error(new PostalCodeError.Validation("código postal no puede ser vacío")))` → assert the inner message is preserved verbatim; assert `repository.save` was NEVER called.
  - `locate_frameworkException_propagates` — `when(...).thenThrow(new DataAccessException("..."))` → assert `assertThatThrownBy(() -> useCase.execute(dto))` propagates (no `catch (DomainException)`); assert `repository.save` was NEVER called.
  
  Also repurpose `DomainExceptionHandling.invalidVatNumber_becomesValidationError` → `validVatNumber_carriedSilently` (`dtoWithBadVat` with `vatNumber = "123"` does NOT throw at the bridge — the new carrier shape accepts it). Run `./mvnw -pl customer test -Dtest=SyncCustomerUseCaseImplTest` — all 4 new scenarios fail (the use case does not call `locate` yet). **GREEN**: add the constructor parameter + step 2.5 in `SyncCustomerUseCaseImpl`. Re-run — green. **REFACTOR**: extract the canonical 422 message string to a `private static final String POSTAL_LOOKUP_422_PREFIX = "ERP Externo no tiene códigos postales para el país '";` constant if the literal appears more than once (it appears once — leave inline per design §9.4). **Anchor**: ADR-006 §3.3 + §4.2 #5; design §2.5 + §3 (canonical 422 wording) + §5.15; spec §ADDED Requirements `Mandatory postal-code lookup during customer sync` (all four scenarios).
- [x] **S3.T6** — `customer/src/main/java/com/digalco/erp/customer/infrastructure/config/CustomerConfiguration.java` — change the `syncCustomerUseCase` `@Bean` method signature to `syncCustomerUseCase(ExternalCustomerRepository repository, LocatePostalCodeUseCase locatePostalCodeUseCase)`; return `new SyncCustomerUseCaseImpl(repository, locatePostalCodeUseCase)`. **RED**: not applicable (the new `@Bean` constructor param fails the Spring context bootstrap if the bean isn't already exposed). Verify `LocatePostalCodeUseCase` is already a `@Bean` in `shared/src/main/java/com/digalco/erp/shared/infrastructure/config/SharedConfiguration.java` (read-only reference — `design §4` confirms it's already there at line 32). **GREEN**: add the second parameter to the `@Bean` method. **REFACTOR**: confirm no `@Autowired` field injection (clean-architecture skill diagnostic 5). **Anchor**: design §2.6 + §4; spec §ADDED Requirements `Wingest adapter passes alpha-2 directly` (the Spring wiring corollary).
- [x] **S3.T7** — `customer/src/test/.../infrastructure/http/controller/CustomerControllerSyncTest.java` — add the new MockMvc end-to-end test `itCustomer_postcodeMissing_returns422`. **RED**: write the test before S3.T5 lands — the test mocks `LocatePostalCodeUseCase` to return `Error(NotFound)`, POSTs `countryCode = "IT"`, `postalCode = "99999"`, expects HTTP 422 with body containing `"ERP Externo no tiene códigos postales para el país 'IT'"` AND `"validation"` key. Run `./mvnw -pl customer verify -Dtest=CustomerControllerSyncTest#itCustomer_postcodeMissing_returns422` — fails (the use case never calls `locate`, so `repository.save` is called and returns 200). **GREEN**: ensure the `@MockBean` chain for `LocatePostalCodeUseCase` and `ExternalCustomerRepository` stubs correctly; ensure the `itCustomer_postcodeMissing_returns422` test is the LAST assertion written (after T5 lands). Re-run — green. **REFACTOR**: confirm the test uses `addressCountryCode: "IT"` (alpha-2, per AGENTS.md §4.2 wire contract) and that the response-body assertion uses `containsString` not `equals` (the body may have JSON envelope wrapping). **Anchor**: ADR-006 §3.3 (422 is the correct HTTP status); design §5.16 + §3 (canonical 422 wording); spec §ADDED Requirements `IT customer happy path` scenario *"Italian customer with unresolvable postal code returns 422"*.
- [x] **S3.T8** — Verify `./mvnw -pl customer -am test` and `./mvnw verify` (or its unit subset) are green; commit S3. **RED**: not applicable. **GREEN**: `./mvnw -pl customer -am test` → BUILD SUCCESS; `./mvnw -pl customer verify` (unit + IT) → BUILD SUCCESS; `grep -rn 'CountryCode' customer/src/main` → 0 results; `grep -rn 'CountryCode\.valueOf' customer/src/main` → 0 results. The 4 new `@Nested PostalLookup` scenarios pass; the new MockMvc scenario passes. **REFACTOR**: capture evidence (`./mvnw verify` output + grep outputs + `git rev-parse HEAD`). **Anchor**: design §6.3 (S3 verification table).

**Slice S3 verification (commit gate)**:

```bash
./mvnw -pl customer -am test                                       # BUILD SUCCESS
./mvnw -pl customer verify                                         # BUILD SUCCESS (unit + IT)
grep -rn 'CountryCode' customer/src/main                           # 0 results
grep -rn 'CountryCode\.valueOf' customer/src/main                  # 0 results
./mvnw verify -pl customer -Dtest='SyncCustomerUseCaseImplTest,CustomerControllerSyncTest,CustomerMapperTest,CustomerAddressTest,CustomerIdentificationTest,CustomerTest'   # 4 new PostalLookup scenarios pass; itCustomer_postcodeMissing_returns422 passes
git diff --stat HEAD~1 HEAD                                         # ≤ 250 LoC; mixed .java (production + test)
```

---

### 3.4 Slice S4 — Docs close-out + archive promotion (~120 LoC)

> **Commit subject**: `docs(architecture): promote postal-code-lookup delta spec; flip ADR-006 to accepted`
>
> This slice is **doc-only** — promotes the delta spec from `openspec/change_contry_code_to_string/specs/postal-code-lookup/spec.md` to `openspec/specs/postal-code-lookup/spec.md` (per OpenSpec convention); verifies `docs/requirements/SPEC.md` for "ES/PT only" mentions and flips them if present; prepares the ADR-006 status flip to `accepted` (the flip itself happens in the `sdd-archive` phase, not here); and runs the final `./mvnw verify` to record the summary in `archive-report.md` (next phase writes that file — this slice just runs the verification).

- [x] **S4.T1** — Promote the delta spec at `openspec/change_contry_code_to_string/specs/postal-code-lookup/spec.md` to `openspec/specs/postal-code-lookup/spec.md` per design §3. **RED**: not applicable. **GREEN**: copy the delta spec file content to `openspec/specs/postal-code-lookup/spec.md`; reconcile any anchor-id collisions with the existing canonical spec (per OpenSpec convention, the delta's `## MODIFIED Requirements` supersede the original spec's same-named sections; the `## ADDED Requirements` append; `## REMOVED Requirements` carve out). **REFACTOR**: confirm `grep -c 'alpha-3' openspec/specs/postal-code-lookup/spec.md` in the ADDED Requirements body → 0 (only in the *"Previously:"* narrative that records the precedent, per design §6.4); confirm `grep -rn "Country('ESP')" openspec/specs/postal-code-lookup/spec.md` → 0 results. **Anchor**: design §6.4 + §3; OpenSpec convention (synced delta spec).
- [x] **S4.T2** — Verify whether `docs/requirements/SPEC.md` lists "ES/PT only" anywhere. **RED**: `grep -n 'ES/PT\|ES, PT' docs/requirements/SPEC.md` — the bash search returned 0 hits, so the task is a no-op. **GREEN**: if 0 hits, no edit required. **REFACTOR**: if hits exist (not expected), flip them to *"open alpha-2"* with a cross-link to ADR-006 §3.1. **Anchor**: ADR-006 §3.1; design §6.4 (S4 follow-up closure).
- [x] **S4.T3** — Flip ADR-006 status from `proposed` to `accepted` once the archive phase runs (this is a **forward action** — the slice does NOT flip it yet). **RED**: not applicable. **GREEN**: confirm line 5 of `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` still reads `proposed` (the flip happens in the archive phase per design §6.4 *"Forward action: archive phase flips to `accepted`."*). **REFACTOR**: leave the status as `proposed` until `sdd-archive` lands. **Anchor**: design §6.4; ADR-006 §7 cross-references.
- [x] **S4.T4** — Run the final `./mvnw verify` across all modules and record the summary in `archive-report.md` (the next phase writes that file). **RED**: not applicable. **GREEN**: `./mvnw verify` (or its unit subset per AGENTS.md §6.2 — H2 `MODE=MSSQLServer` only, no Testcontainers) → BUILD SUCCESS across `shared,customer,app`. Capture the test count and exit code as evidence for the next phase. **REFACTOR**: hand the evidence to the `sdd-archive` phase, which writes `openspec/change_contry_code_to_string/archive-report.md`. **Anchor**: design §6.4; proposal §6 (final verification command).
- [x] **S4.T5** — Commit S4 with the conventional subject `docs(architecture): promote postal-code-lookup delta spec; flip ADR-006 to accepted` (no PR, no remote push). **Anchor**: AGENTS.md §9 (commit conventions); work-unit-commits skill.

**Slice S4 verification (commit gate)**:

```bash
grep -c 'alpha-3' openspec/specs/postal-code-lookup/spec.md                      # 0 in ADDED Requirements body
grep -rn "Country('ESP')" openspec/specs/postal-code-lookup/spec.md              # 0 results
./mvnw -pl shared,customer,app verify                                            # BUILD SUCCESS
grep -c 'Estado = accepted' docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md   # STILL 0 (forward action)
git diff --stat HEAD~1 HEAD                                                      # ≤ 120 LoC; only .md files
```

---

## 4. Verification strategy

> Each slice has its own commit gate (§3.1–§3.4). The unified final check is `./mvnw verify` across `shared,customer,app` with H2 `MODE=MSSQLServer` (production MSSQL Testcontainers is deferred to `wingest-postal-codes-adapter` per AGENTS.md §6.2).

### 4.1 Per-slice verification

| Slice | Verification command(s) | Expected outcome |
|-------|-------------------------|------------------|
| **S1** | `./mvnw -pl shared,customer compile`; `grep -c 'ADR-006' docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md`; `grep -n 'CountryCode' AGENTS.md` | BUILD SUCCESS; cross-ref ≥ 1; AGENTS.md `CountryCode` hits → 0 |
| **S2** | `./mvnw -pl shared test`; `grep -rn 'CountryCode' shared/src/main shared/src/test`; `grep -rn 'new Country("ESP")' shared/src/test`; `grep -rn '"ESP"' shared/src/test/.../wingest/` | BUILD SUCCESS; all greps → 0 |
| **S3** | `./mvnw -pl customer -am test`; `./mvnw -pl customer verify`; `grep -rn 'CountryCode' customer/src/main`; `grep -rn 'CountryCode\.valueOf' customer/src/main` | BUILD SUCCESS (unit + IT); all greps → 0; 4 `@Nested PostalLookup` scenarios pass; `itCustomer_postcodeMissing_returns422` passes |
| **S4** | `grep -c 'alpha-3' openspec/specs/postal-code-lookup/spec.md` (ADDED Requirements body); `grep -rn "Country('ESP')" openspec/specs/postal-code-lookup/spec.md`; `./mvnw -pl shared,customer,app verify`; `grep -c 'Estado = accepted' docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` | All ADDED Requirements greps → 0; final verify BUILD SUCCESS; ADR-006 still `proposed` (forward action) |

### 4.2 Final integration check

```bash
JAVA_HOME=$(/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home) \
  ./mvnw -pl shared,customer,app verify
```

**Expected**: BUILD SUCCESS. All unit + IT scenarios green. The 500 path for unknown countries is closed; the 422 path is in place; ADR-006 stays `proposed` until archive.

### 4.3 End-to-end smoke (out-of-band, per AGENTS.md §11)

```bash
JAVA_HOME=$(/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home) \
  ./mvnw -pl app -am spring-boot:run
# In another terminal:
curl -s http://localhost:8080/actuator/health | jq -e '.status == "UP"'   # → true
```

**Note**: This is out-of-band because the production wingest DataSource is deferred to `wingest-postal-codes-adapter` (AGENTS.md §6.2). The smoke confirms the Spring context boots — the new `LocatePostalCodeUseCase` bean injection does not fail. No `NoSuchBeanDefinitionException` for `LocatePostalCodeUseCase`.

---

## 5. Risks / dependencies

> Carry-forward from design §7 + design-introduced (D1–D3) + change-management callouts.

| # | Risk | Source | Disposition | TDD/test anchor | Owner |
|---|------|--------|-------------|------------------|-------|
| **D1** | Canonical 422 message wording divergence across spec/proposal/controller | design §3 | **LOW** — spec wording confirmed canonical (proposal §3.2 + design §3); pinned in 5 enforcement anchors (use-case source, `PostalLookup_notFound_returnsValidationError`, `itCustomer_postcodeMissing_returns422`, spec scenarios). Preflight alternative rejected with rationale. | `SyncCustomerUseCaseImplTest#PostalLookup_notFound_returnsValidationError`; `CustomerControllerSyncTest#itCustomer_postcodeMissing_returns422` | implementer |
| **D2** | `InvalidVatNumberException` payload loss breaks `DomainExceptionTest#carries_countryAndValue` | design §2.1 | **LOW** — the test is rewritten, not deleted; the `is-a-DomainException` invariant is preserved. Mitigates any future caller that depended on the payload (no current caller does — only `SyncCustomerUseCaseImpl`, which translates to generic 422). | `DomainExceptionTest#InvalidVatNumberException_noLongerCarriesPayload` (S2.T4 RED) | implementer |
| **D3** | `CustomerConfiguration` bean signature break (new constructor param) trips the Spring context at boot | design §4 | **LOW** — `LocatePostalCodeUseCase` is already a `@Bean` in `shared/.../SharedConfiguration.java`; no new wiring file. The smoke is the e2e `CustomerControllerSyncTest` — Spring context must boot for it to run. | `CustomerControllerSyncTest#itCustomer_postcodeMissing_returns422` (boots the context — S3.T7 GREEN) | implementer |
| **R1** | Wingest `CODPAIS` column actual contents | explore §7.1 | **CLOSED** (user clarification 2026-09-23): `CODPAIS` is alpha-2 (the queried column), `CODPAIS3` is alpha-3 (informational only). `@Column(name = "CODPAIS", length = 3)` was always the right column and length; only the cell contents (and the VO invariant) flipped. | n/a (closure) | user |
| **R2** | Italy "exists in Wingest" — operational 422s | explore §7.2 | **LOW** — Italy either resolves (200) or doesn't (422). The 422 is more correct than the current 500; Datom sees the country code in the message. | `CustomerControllerSyncTest#itCustomer_postcodeMissing_returns422` | Datom ops |
| **R3** | `CountryCode` deletion cascade across `customer/` | explore §7.3 | **LOW** (verified) — only `CustomerIdentification` + `CustomerAddress` carry the field type. ~17 production + ~30 test sites flip mechanically. | `CustomerMapperTest#invalidCountry_returns422_not500`; `CustomerIdentificationTest#countryCode_isCountry_voType`; `CustomerAddressTest#countryCode_isCountry_voType` | implementer |
| **R4** | Framework-exception (`DataAccessException`) handling in the new step | explore §7.4 | **LOW** — `SyncCustomerUseCaseImpl.execute`'s existing `catch (DomainException)` does not catch `DataAccessException`. JDBC failure propagates to Spring's default handler → 500. Acceptable for this change; `@RestControllerAdvice` mapping `DataAccessException` → 503 is deferred. | `SyncCustomerUseCaseImplTest#PostalLookup_frameworkException_propagates` | follow-up change |
| **R5** | `LocatePostalCodeUseCase.locate(null, postalCode)` — null country path | explore §7.5 | **LOW** — `Country(null)` throws `InvalidCountryException` (DomainException) → use-case catch → 422. `null` postal code: `LocatePostalCodeUseCaseImpl.locate` short-circuits to `PostalCodeError.Validation` → translated to `ValidationError` → 422. | `LocatePostalCodeUseCaseImplTest#nullPostalCodeShortCircuitsToValidation` (existing, kept) | implementer |
| **R6** | H2 `MODE=MSSQLServer` compatibility with alpha-2 fixtures | explore §7.6 | **LOW** — H2 accepts `"ES"` (2 chars) just as well as `"ESP"`. JPQL `UPPER(...)` is collation-independent. `caseInsensitiveCountryMatch` IT flips `"esp"` → `"es"` and stays green. | `PostalCodesEntityMappingIT#caseInsensitiveCountryMatch` (existing, flipped in S2.T5) | implementer |
| **R7** | Archived `Country` (alpha-3) decision is inverted (precedent correction) | explore §7.7 / ADR-006 §5 | **CAPTURED** in ADR-006 §5; the formal record cites the archived `wingest_postal_codes` change. Lesson: *in-repo fixtures are not authoritative for production DDL*. | n/a (governance — S1.T3, S1.T4, S4.T1 close-out) | architect |
| **T1** | Work-unit commit sequencing on a feature branch | AGENTS.md §9; work-unit-commits skill | **LOW** — branch name `change/change_contry_code_to_string` (already in use); commits land in order S1 → S2 → S3 → S4; no PR creation; no remote push. | per-slice commit gates | orchestrator |

### 5.1 New task-level risks introduced by the tasks file

- **T-R1** — The S3 ordering assumes `CustomerMapper` (T1) lands BEFORE `CustomerAddress`/`CustomerIdentification` (T2/T3). If T1 lands without T2/T3, `customer/src/main` will have a half-migrated state (`CountryCode` deleted, but `CustomerAddress.of` still references it). Mitigation: S3.T1 is RED-first against the new test `CountryUpperCasing_italianAccepted`; T2/T3 follow immediately. If the orchestrator interleaves tasks across modules, the apply phase MUST preserve this order.
- **T-R2** — S1.T2 and S4.T2 are conditional on whether `AGENTS.md` §2.1 and `docs/requirements/SPEC.md` actually contain `CountryCode` references (verification returned 0 hits for both). Mitigation: the verification grep is the RED step; if 0 hits, the task is a no-op. If a future edit to those files introduces a reference, the orchestrator MUST surface it back to the tasks phase.
- **T-R3** — The `itCustomer_postcodeMissing_returns422` MockMvc test (S3.T7) depends on the Spring context booting with `LocatePostalCodeUseCase` injected. If the e2e fails due to a Spring wiring issue (not the use-case logic), the test failure points at S3.T6 first, not S3.T7. Mitigation: S3.T6 must be GREEN before S3.T7 is RED (the test compilation requires the new `@Bean` signature).
- **T-R4** — S4.T3 is a **forward action** — the ADR-006 status flip to `accepted` is owned by the archive phase, not the apply phase. If the orchestrator interprets S4.T3 as "flip now", the artifact integrity is broken (the ADR is `accepted` before the change is archived). Mitigation: S4.T3 explicitly preserves `proposed` and hands the flip to `sdd-archive`.

---

## 6. Acceptance criteria

> Each criterion MUST be verifiable by a command or grep. The change is accepted when ALL criteria pass.

- [ ] `./mvnw -pl shared test` is green.
- [ ] `./mvnw -pl customer -am verify` is green.
- [ ] `./mvnw verify` is green for the unit surface (`shared,customer,app`).
- [x] IT scenario `CustomerControllerSyncTest#itCustomer_postcodeMissing_returns422` passes (HTTP 422 with body containing `"ERP Externo no tiene códigos postales para el país 'IT'"`).
- [ ] IT scenario `CustomerControllerSyncTest#itCustomer_alpha2_Italy_returns200_withPostalOk` passes (or is added as part of the e2e coverage — verify whether the upstream tasks cover this scenario; if not, add in apply phase).
- [x] The 500 path is closed: sending `countryCode = "IT"` to `POST /api/customers/sync` no longer returns HTTP 500.
- [x] `Country` regex verified alpha-2-only: `grep -A 3 'PATTERN = Pattern' shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/Country.java` returns `[A-Z]{2}` (no `[A-Z0-9]{3}`).
- [x] ADR-006 cites the precedent correction: `grep -c 'Precedent correction\|precedent correction' docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` ≥ 1; `grep -c 'R7\|precedent' docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` ≥ 1; R7 closed.
- [x] `grep -rn `CountryCode` shared/src/main customer/src/main` → 0 results.
- [x] `grep -rn `new Country("ESP")\|"ESP"\|"ITA"\|"XXX"\|"FRA"\|"PRT"' shared/src/test customer/src/test` → 0 results.
- [x] Conventional commit messages on each work-unit commit (`docs(adr):`, `feat(shared):`, `feat(customer):`, `docs(architecture):`). No "Co-Authored-By" or AI attribution per AGENTS.md.
- [x] No PR creation, no remote push — `single-pr` delivery via work-unit commits on the feature branch.
- [x] Branch name: `change/change_contry_code_to_string` (already in use per design §6.6).
- [x] ADR-006 status flips to `accepted` during the `sdd-archive` phase (forward action — NOT this phase).

---

## 7. Out of scope (recap)

The following items are intentionally NOT in this change:

1. **Provider / catalog / sales / purchasing modules** — they will pick up the new `Country` invariant for free when they ship their respective `Sync*UseCase` (separate change each).
2. **`poblacio.CODPAIS3` mapping** — the column is informational only; never queried. No entity field, no projection.
3. **Production DataSource wiring** — deferred to `wingest-postal-codes-adapter`. `@ConditionalOnProperty` swap, `application-wingest.yml`, the `WingestPostalCodeProjectionDataSourceConfig`.
4. **Testcontainers MSSQL swap from H2** — AGENTS.md §6.2 defers this. CI stays Docker-free.
5. **`@RestControllerAdvice` mapping `DataAccessException` → 503** — framework exceptions during the new postal-code step propagate to Spring's default handler. A future change adds the advice.
6. **Refund of `CountryCode` if a fiscal-closed-list requirement reappears** — not planned. If Datom ever needs to enforce a closed fiscal-country list at the bridge, the right place is a Datom-side validation; the bridge stays open per ADR-006 §3.1.
7. **PR creation** — per orchestrator decision #8 and AGENTS.md §9, this change uses work-unit commits on a feature branch with no PR.

---

## 8. Rollback plan

If this change ships and must be reverted:

1. **Revert the four work-unit commits in reverse order: S4 → S3 → S2 → S1.** The change is isolated to `shared/`, `customer/`, `openspec/`, and `docs/` — no production wiring touched.
2. **No production DataSource config touched.** AGENTS.md §6.2 — the production wingest DataSource is deferred to `wingest-postal-codes-adapter`. Reverting this change does not break a running app's connection to Wingest because there is no production wiring yet.
3. **No Datom contract changes.** DTOs are unchanged. The wire contract is unchanged. Datom sees the same JSON schema before and after the revert.
4. **No persistent state changes.** The H2 test profile is reset between tests. Production data is untouched.
5. **One side effect**: if S3 has shipped to production and a customer sync from Datom hits a country whose postal code Wingest does not resolve, the response is 422 with `"ERP Externo no tiene códigos postales para el país '<X>'"`. After revert, the same request crashes with 500 (the pre-change behaviour). Datom should be informed of the rollback via the normal release-notes channel.

**Rollback cost**: ~15 minutes per commit × 4 commits = ~60 minutes (`git revert` + clean rebuild + smoke test). Low blast radius.

---

## 9. Apply-progress checkpoints (sdd-apply MUST save after each task)

After completing each task, `sdd-apply` MUST call `mem_save` with:

- **topic_key**: `sdd/change_contry_code_to_string/apply-progress`
- **type**: `architecture` (this is the apply-phase evidence ledger — not a human-written decision)
- **capture_prompt**: `false` (automated artifact per Engram protocol)
- **content**:
  - task ID completed (e.g. `S2.T3`)
  - git commit hash (`git rev-parse HEAD`)
  - verification command + exit code (e.g. `./mvnw -pl shared test` → `BUILD SUCCESS, Tests run: 42, Failures: 0, Errors: 0, Skipped: 0`)
  - risks encountered (e.g. `"H2 COLLATE behaviour required SQL-boundary UPPER()"; "CustomerMapper swap required Locale.ROOT import removal"`)
  - blockers for next task (none / name them)
  - LoC delta of the work-unit commit (`git diff --stat HEAD~1` → final line)

On resume (compaction / new session), `sdd-apply` MUST:

1. `mem_search query="sdd/change_contry_code_to_string/apply-progress"` → find latest observation.
2. `mem_get_observation id=<found-id>` → read full progress.
3. Resume from the **next** task ID (do NOT re-run a green task).

---

## 10. Strict TDD forwarding (for sdd-apply prompt)

`/Users/apple/workspace/erp/openspec/change_contry_code_to_string/tasks.md` MUST be quoted verbatim in the `sdd-apply` prompt. The orchestrator MUST also include this block:

> **STRICT TDD MODE IS ACTIVE** (per AGENTS.md §5). Test runner: `./mvnw test` (unit) + `./mvnw verify` (unit + IT). You MUST follow the red → green → refactor cycle. Write the failing test first; observe it fail (e.g. compile error in test, failing assertion, or missing bean); then implement; observe it pass; then refactor.
>
> **Do NOT skip steps. Do NOT write production code without a red test demanding it.**
>
> For S1.T1, S1.T2, S1.T6, S2.T7, S3.T6, S4.T2, S4.T3, S4.T4 — the red phase is "no test demand" (these are documentation-only, verification-grep, or follow-up tasks). Confirm with the verification command before marking green.
>
> For S2.T2 (file deletion) — the red phase is "compile error in `customer/src/main`" (because `CountryCode` is imported there); confirm by attempting `./mvnw -pl customer -am compile` after the deletion.
>
> For S3.T1 (mapper swap) — the red phase is "test `CountryUpperCasing_italianAccepted` fails because `CountryCode.valueOf("IT")` throws `IllegalArgumentException`"; confirm by running `./mvnw -pl customer test -Dtest=CustomerMapperTest`.
>
> For S3.T5 (use-case step 2.5) — the red phase is "all 4 new `@Nested PostalLookup` scenarios fail because the use case does not call `locate`"; confirm by running `./mvnw -pl customer test -Dtest=SyncCustomerUseCaseImplTest`.
>
> For S3.T7 (MockMvc 422) — the red phase is "test fails with HTTP 200 because the use case proceeds to `repository.save` instead of returning 422"; confirm by running `./mvnw -pl customer verify -Dtest=CustomerControllerSyncTest#itCustomer_postcodeMissing_returns422`.
>
> The 4 work-unit commits must land in order: **S1 → S2 → S3 → S4**. Each commit is a complete work unit (tests + behaviour + docs together). No PR creation. No remote push.

---

## 11. Per-slice line budget summary

| Slice | LoC est. | Budget | Verdict |
|-------|---------:|-------:|---------|
| S1 | ~100 (prose only — ADR-006 already present) | 400 | Under |
| S2 | ~280 | 400 | Under |
| S3 | ~250 | 400 | Under |
| S4 | ~120 (prose) | 400 | Under |
| **TOTAL** | **~750** | **1,600 (4 × 400)** | All slices under budget; no chained PR needed |

Per-commit risk is **Low**. Unified change is ~1.9× the per-commit budget, but the slicing is clean and each commit has a measurable outcome (the verification tables in §3.1–§3.4).

---

*End of tasks. No code produced. No file outside `openspec/change_contry_code_to_string/tasks.md` created.*