# Proposal: `change_contry_code_to_string` — Open the Country Code, Plug the IT Crash, Force Postal-Code Lookup

> Change: `change_contry_code_to_string`
> Artifact store: **openspec** (file: `openspec/change_contry_code_to_string/proposal.md`)
> Subsystem: `shared/` (VO invariant + cascade wiring), `customer/` (use-case new step), docs (ADR-006 + ADR-005 + ADR-003 deltas)
> TDD mode: ACTIVE (AGENTS.md §5). Red → green → refactor per task.
> Delivery: `single-pr` → work-unit commits on a feature branch; **no PR creation** (per AGENTS.md §9 and orchestrator decision #8).

---

## 1. Summary

The bridge today uses **two distinct types** for "country" and makes
opposite design assumptions about whether the list is closed or open.
The fiscal `CountryCode` enum (`{ES, PT}`) crashes with HTTP 500 for any
unsupported country because `CustomerMapper.toDomain` calls
`CountryCode.valueOf("IT".toUpperCase(...))` and the resulting
`IllegalArgumentException` is not a `DomainException` — the use case's
`catch (DomainException)` never fires. Meanwhile, the `CustomerAddress.of`
factory already wraps the same `valueOf` call in a try/catch and produces
a clean 422. The asymmetry is the bug. This change **deletes
`CountryCode`**, **flips `Country` from alpha-3 to alpha-2**, **reduces
`VatNumber` to a carrier**, **deletes the Spanish/Portugal VAT regex**,
and **forces a postal-code lookup step** inside `SyncCustomerUseCase` so
that every customer sync is gated by Wingest's ability to resolve the
(country, postal code) pair — turning the previous 500 into a 422 with a
clear, actionable message.

The change is **not** a refactor. It is a coordinated pivot on country
semantics that supersedes the archived `wingest_postal_codes` decision
(2026-09-21), which chose alpha-3 based on the wrong column inference.
ADR-006 carries the architectural rationale and the precedent correction;
this proposal carries the slice plan, the risk restatement, and the
acceptance criteria. The bridge's user-visible contract (DTOs, HTTP
codes, Swagger annotations) does NOT change — only the domain types and
the use-case orchestration do. Work is sliced into four work-unit
commits to stay under the 400-line review budget (AGENTS.md §9,
orchestrator `delivery=single-pr`, `review=400 lines`).

---

## 2. Motivation

### 2.1 IT customer — today 500, after 200 (or 422 with clear message)

**Today**: Datom sends `POST /api/v1/customers` with `countryCode = "IT"`.
`CustomerMapper.toDomain` calls `CountryCode.valueOf("IT")` →
`IllegalArgumentException` → escapes Spring → HTTP 500. Datom sees a
generic "internal error" with no actionable diagnostic. The sync is
stuck.

**After**: Datom sends the same request. `CustomerMapper.toDomain` calls
`new Country(idDto.countryCode())` → `Country("IT")` (alpha-2, valid).
The use case proceeds to the new postal-code-lookup step:
`locatePostalCodeUseCase.locate(new Country("IT"), postalCode)`. If
Wingest's `poblacio` table has an `"IT"` row for that postal code, the
sync proceeds and returns 200. If it does not, the use case returns
`ErrorSincronizacion.ValidationError("Postal code '<X>' no encontrado
en el ERP Externo para el país 'IT'")` → HTTP 422 with a precise message
Datom can act on.

### 2.2 FR customer — same path, same fix

Same flow as Italy. France's `CountryCode` was never supported, so the
500 was identical. After this change, France works the same way: format
check passes, postal-code lookup runs, outcome is 200 or 422.

### 2.3 Malformed country (`"ITA"`, `"X"`, `null`)

**Today**: `"ITA"` → `CountryCode.valueOf("ITA")` → 500 (still wrong).
`"X"` → `CountryCode.valueOf("X")` → 500. `null` → NPE on
`toUpperCase()` → 500.

**After**: `"ITA"` (3 chars, fails alpha-2) →
`InvalidCountryException` (a `DomainException`) → use-case catch → 422
with `ValidationError("Código de país inválido: 'ITA'")`. `"X"` (1 char)
→ same 422 path. `null` →
`InvalidCountryException("countryCode es obligatorio")` → 422. **No
500s for any malformed country.**

### 2.4 Unsupported country (`"ZZ"`)

`"ZZ"` is alpha-2 (passes format check), but Wingest's `poblacio` has no
`"ZZ"` rows. The postal-code lookup returns `Result.Error(NotFound)`.
The use case translates to
`ErrorSincronizacion.ValidationError("Postal code '<X>' no encontrado
en el ERP Externo para el país 'ZZ'")` → 422. Datom sees the country
code in the error and can act on it.

### 2.5 VatNumber — malformed values no longer throw at the bridge

Today, `VatNumber.of(CountryCode.ES, "not-a-vat")` throws
`InvalidVatNumberException` (regex mismatch). After this change,
`VatNumber.of(new Country("ES"), "not-a-vat")` returns
`VatNumber("ES", "not-a-vat")` silently. Datom's UI already validated
the VAT; the bridge no longer re-validates. This is by design: see
ADR-006 §3.2.

---

## 3. Scope (the WHAT)

### 3.1 In Scope (concrete deliverables)

**Domain (`shared/`)**:

- `shared/domain/valueobjects/Country.java` — invariant flip from
  alpha-3 `[A-Z0-9]{3}` to alpha-2 `[A-Z]{2}`. Javadoc rewritten to
  drop numeric-suffix acceptance. Compact constructor still trims +
  upper-cases; only the regex changes.
- `shared/domain/valueobjects/CountryCode.java` — **DELETE**. 22 lines.
- `shared/domain/valueobjects/VatNumber.java` — type change
  `VatNumber(Country, String)`. Delete `EnumMap<CountryCode, Pattern>`
  and the Spanish/Portugal regex factories. Null-guard only.
- `shared/domain/exception/InvalidVatNumberException.java` — reduce to
  null-args marker. Delete `country` and `value` payload fields.

**Application (`customer/`)**:

- `customer/domain/valueobjects/CustomerIdentification.java` — field
  `CountryCode countryCode` → `Country countryCode`. Factory signature
  change. Body unchanged.
- `customer/domain/valueobjects/CustomerAddress.java` — field type
  change. The `try { CountryCode.valueOf(...) } catch
  (IllegalArgumentException) { InvalidCustomerException(...) }` block
  becomes `new Country(addressCountryCode)` (no catch — `Country`'s
  compact constructor throws `InvalidCountryException` which is a
  `DomainException` and the use-case's `catch` already handles it).
- `customer/application/usecase/CustomerMapper.java` — surgical change
  at line 55: `CountryCode.valueOf(...)` → `new Country(...)`. Import
  flips.
- `customer/application/usecase/SyncCustomerUseCaseImpl.java` — new
  constructor parameter `LocatePostalCodeUseCase`. New STEP 2b between
  Map and Persist. Builds `Country` from the DTO's billing address,
  calls `locate`, translates `Error(NotFound | Validation)` →
  `ErrorSincronizacion.ValidationError(...)`. The projection on `Ok` is
  discarded (city is supplied by Datom).
- `customer/infrastructure/config/CustomerConfiguration.java` — new
  `@Bean` constructor parameter `LocatePostalCodeUseCase`, forwarded
  into `SyncCustomerUseCaseImpl`. One-line change.

**Tests**:

- `shared/src/test/.../CountryTest.java` — heavy rewrite: ~12 assertions
  flip from alpha-3 to alpha-2; numeric suffix tests deleted; too-short
  cases inverted (alpha-3 `"ES"` becomes the rejection case for alpha-2).
- `shared/src/test/.../VatNumberTest.java` — Spanish / Portugal regex
  `@Nested` classes deleted. Null-args tests preserved. New test:
  `"esMalformed_silentlyCarries"` proves malformed values are carried
  silently.
- `shared/src/test/.../DomainExceptionTest.java` — assertions for the
  no-payload `InvalidVatNumberException` variant.
- `shared/src/test/.../infrastructure/external/wingest/entity/PostalCodesEntityMother.java`
  — default `"XXX"` → `"XX"`. ~5 usages flipped to alpha-2.
- `shared/src/test/.../infrastructure/external/wingest/entity/PostalCodesEntityMappingIT.java`
  — 9 `"ESP"` + 1 `"FRA"` → alpha-2. JPQL `UPPER('esp')` → `UPPER('es')`.
- `shared/src/test/.../infrastructure/external/wingest/repository/WingestPostCodeQueryAdapterTest.java`
  — 6+ usages flipped to alpha-2.
- `shared/src/test/.../application/usecase/LocatePostalCodeUseCaseImplTest.java`
  — 10+ usages flipped to alpha-2.
- `shared/src/test/.../infrastructure/config/SharedConfigurationSmokeTest.java`
  — 1 usage flipped.
- `shared/src/test/.../infrastructure/external/wingest/converter/TrimmedStringConverterTest.java`
  — 4 usages flipped. Converter behaviour unchanged.
- `shared/src/test/.../infrastructure/external/wingest/mapper/PostalCodesEntityMapperTest.java`
  — 5 usages flipped.
- `customer/src/test/.../domain/valueobjects/CustomerAddressTest.java` —
  `CountryCode` references → `Country`. `IllegalArgumentException`-leak
  test deleted. `unsupportedCountry_wrappedAsInvalidCustomer` test
  deleted (every alpha-2 is valid).
- `customer/src/test/.../domain/valueobjects/CustomerIdentificationTest.java`
  — 13 `CountryCode.ES` references → `Country`. `InvalidVatNumberException:
  malformed VAT for ES` test deleted.
- `customer/src/test/.../domain/entities/CustomerTest.java` — 11 usages
  flipped to `Country`.
- `customer/src/test/.../application/usecase/CustomerMapperTest.java` —
  4 usages + nested class rename `CountryCodeUpperCasing` →
  `CountryUpperCasing`.
- `customer/src/test/.../application/usecase/SyncCustomerUseCaseImplTest.java`
  — flip fixtures + 4 NEW scenarios under `@Nested class PostalLookup`:
  `Ok` → continue; `Error(NotFound)` → ValidationError; `Error(Validation)`
  → ValidationError; `framework exception (DataAccessException)` →
  propagates. The `@Mock` set grows by one (`LocatePostalCodeUseCase`).
- `customer/src/test/.../infrastructure/http/controller/CustomerControllerSyncTest.java`
  — 1 NEW end-to-end MockMvc test:
  `itCustomer_postcodeMissing_returns422`.

**Docs**:

- `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md`
  — **NEW** (this change's architectural rationale).
- `docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md`
  — flip the alpha-3 mention in §"Reference-data projections" to
  alpha-2; add ADR-006 to cross-references.
- `docs/architecture/adr/ADR-003-estrategia-construccion-customer.md`
  — line 85 javadoc example flips `CountryCode` → `Country`.
- `docs/sdd-archive-customer_dto_to_domain.md` — lines 54, 125: the
  `CountryCode.valueOf` narrative becomes historical.
- `openspec/specs/postal-code-lookup/spec.md` — ADDED Requirements
  scenarios flip `Country('ESP')` → `Country('ES')`. Add a "Post-ADR-006"
  callout at the top.

### 3.2 Out of Scope (explicit)

- **Provider / catalog / sales / purchasing modules are NOT touched.**
  None of them currently use `CountryCode` or `Country`. They inherit
  the type only when their respective `Sync*UseCase` is implemented (a
  separate change each).
- **`poblacio.CODPAIS3` is intentionally NOT mapped.** The column is
  alpha-3 informational; the bridge never queries it. No entity field,
  no JPA mapping, no projection. ADR-006 §5 explains why this was the
  wrong-column inference in the archived `wingest_postal_codes` change.
- **`poblacio` legacy data is NOT migrated.** Production DDL is the
  authoritative source. The H2 test profile uses
  `MODE=MSSQLServer` and is reset between tests; production migration
  is a separate ops task deferred to the
  `wingest-postal-codes-adapter` follow-up. ADR-006 §5 captures this
  scope boundary.
- **Swagger / DTO changes.** DTOs already declare alpha-2 in the
  `@Schema` annotations. No DTO file is touched. AGENTS.md §4.2
  compliance is unchanged.
- **A `@RestControllerAdvice` mapping `DataAccessException` → 503.**
  Today, framework exceptions during the new postal-code step propagate
  to Spring's default handler → 500. A future change can add the
  advice; this one does not. See Risk R4 below.
- **Testcontainers swap from H2 `MODE=MSSQLServer`.** AGENTS.md §6.2
  defers Testcontainers MSSQL to the `wingest-customer-adapter` /
  `wingest-postal-codes-adapter` changes. This change runs against H2
  only.
- **PR creation.** Per orchestrator decision #8 and AGENTS.md §9, this
  change uses work-unit commits on a feature branch with no PR. No
  `gh pr create`, no remote push.

---

## 4. Approach (the HOW)

Six sequential slices. Each slice is its own work-unit commit, scoped
to keep the diff under the 400-line review budget. TDD is strict per
AGENTS.md §5: red test first, then production code to green, then
refactor.

### 4.1 Slice 1 — Country invariant flip (alpha-3 → alpha-2 in `Country`, all `shared/` test flips)

- **Files**: `shared/.../Country.java`, `shared/.../VatNumber.java`,
  `shared/.../InvalidVatNumberException.java` (preliminary
  reduction so the test signature lines up),
  `shared/src/test/.../CountryTest.java` (rewrite),
  `shared/src/test/.../VatNumberTest.java` (regex classes deleted),
  `shared/src/test/.../DomainExceptionTest.java` (assertions rewritten),
  `shared/src/test/.../PostalCodesEntityMother.java` (default + javadoc),
  `shared/src/test/.../PostalCodesEntityMappingIT.java` (10 fixtures),
  `shared/src/test/.../WingestPostCodeQueryAdapterTest.java`
  (13 fixtures),
  `shared/src/test/.../LocatePostalCodeUseCaseImplTest.java`
  (10 fixtures),
  `shared/src/test/.../SharedConfigurationSmokeTest.java` (1 fixture),
  `shared/src/test/.../TrimmedStringConverterTest.java` (4 fixtures),
  `shared/src/test/.../PostalCodesEntityMapperTest.java` (5 fixtures),
  `shared/.../projection/PostalCodeProjection.java` (javadoc alpha-3 →
  alpha-2).
- **Slice outcome**: `Country` accepts alpha-2 only; all `shared/`
  test fixtures flip alpha-3 → alpha-2; the only callers of `Country`
  today (`LocatePostalCodeUseCaseImpl` and `WingestPostCodeQueryAdapter`)
  continue to compile because the column mapping (`@Column(length = 3)`)
  was always correct — only the VO invariant changed.
- **Acceptance**: `./mvnw -pl shared test` runs green. The
  `caseInsensitiveCountryMatch` IT still passes (alpha-2 collation is
  identical to alpha-3 for the H2 `MODE=MSSQLServer` profile).

### 4.2 Slice 2 — `CountryCode` enum deletion + customer/` cascade

- **Files**: delete `shared/.../CountryCode.java`;
  `customer/.../CustomerIdentification.java` (type change);
  `customer/.../CustomerAddress.java` (type + behaviour change —
  drop the `try/catch IllegalArgumentException` block);
  `customer/.../CustomerMapper.java` (line 55 swap);
  `customer/src/test/.../domain/valueobjects/CustomerAddressTest.java`
  (delete 2 tests, flip 6 assertions);
  `customer/src/test/.../domain/valueobjects/CustomerIdentificationTest.java`
  (delete 1 test, flip 12 references);
  `customer/src/test/.../domain/entities/CustomerTest.java` (flip 11
  references);
  `customer/src/test/.../application/usecase/CustomerMapperTest.java`
  (flip 4 + rename nested class).
- **Slice outcome**: `CountryCode` is gone. The customer domain types
  use `Country`. `CustomerMapper.toDomain` no longer crashes on `IT`.
  The malformed-country path (line 55 of `CustomerMapper`) now throws
  `InvalidCountryException` which is a `DomainException` — caught by
  the use case → 422.
- **Acceptance**: `./mvnw -pl shared,customer test` runs green.
  `CustomerAddressTest.illegalArgumentException_doesNotLeak` and
  `unsupportedCountry_wrappedAsInvalidCustomer` are deleted (the
  wrapped path is unreachable; the alpha-2 VO accepts every
  alpha-2 string).

### 4.3 Slice 3 — `SyncCustomerUseCaseImpl` new step + tests + wiring

- **Files**: `customer/.../SyncCustomerUseCaseImpl.java` (new step);
  `customer/.../CustomerConfiguration.java` (one-line `@Bean`
  constructor change);
  `customer/src/test/.../application/usecase/SyncCustomerUseCaseImplTest.java`
  (flip fixtures + 4 new scenarios under `@Nested class PostalLookup`);
  `customer/src/test/.../infrastructure/http/controller/CustomerControllerSyncTest.java`
  (1 new end-to-end MockMvc test).
- **Slice outcome**: the use case gains the postal-code-lookup step.
  The wire-up is verified end-to-end: a customer with a valid country +
  unresolvable postal code returns 422; one with a resolvable postal
  code returns 200.
- **Acceptance**: `./mvnw -pl customer verify` runs green. The new
  MockMvc test asserts 422 with `"IT"` in the response body. All four
  new `@Nested class PostalLookup` scenarios pass.

### 4.4 Slice 4 — ADR-006 + ADR-005 + ADR-003 + SPEC archive + delta spec

- **Files**: `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md`
  (NEW — authored with this proposal); ADR-005 + ADR-003 line edits;
  `docs/sdd-archive-customer_dto_to_domain.md` narrative edits;
  `openspec/specs/postal-code-lookup/spec.md` ADDED Requirements
  scenarios flipped to alpha-2 with a Post-ADR-006 callout.
- **Slice outcome**: the precedent correction is recorded; ADR-006
  becomes `accepted` at archive time. The active spec reflects alpha-2.
- **Acceptance**: `git grep -n 'Country("ESP")' openspec/` returns no
  results in `specs/postal-code-lookup/spec.md`. ADR-006 status flips
  from `proposed` to `accepted` during the archive phase.

### 4.5 Slice ordering rationale

Slices 1 → 2 → 3 are stacked in dependency order: the VO invariant
change must land before `CountryCode` is deleted (Slice 2 references
`Country`); the use-case integration (Slice 3) must wait for Slice 2
because it touches `CustomerMapper`. Slice 4 is docs-only and can land
at any point after Slice 3 — but in this single-PR delivery it lands
last so the ADR-006 ratification lines up with the actual code change.

### 4.6 TDD cycle (test-first, AGENTS.md §5)

For each slice, the cycle is RED → GREEN → REFACTOR:

1. **Slice 1** — Write the rewritten `CountryTest` cases first (e.g.
   `alpha2_accepted`, `alpha3_rejected`, `numericCode_rejected`).
   Run `./mvnw -pl shared test` — red. Then flip the `Country` invariant.
   Run again — green. Refactor the Javadoc.
2. **Slice 2** — Write the `CustomerMapperTest.CountryUpperCasing` cases
   with `Country("IT")` (currently red). Then swap the `CountryCode` →
   `Country` line in `CustomerMapper` and the field types. Green. Refactor
   `CustomerAddress.of` to remove the now-unreachable catch block.
3. **Slice 3** — Write the 4 new `SyncCustomerUseCaseImplTest` scenarios
   under `@Nested class PostalLookup`. Red (the use case does not call
   the lookup yet). Then add the STEP 2b in
   `SyncCustomerUseCaseImpl.execute` and the constructor parameter.
   Green. Add the MockMvc test last.
4. **Slice 4** — Docs are not TDD-driven. The ADR is authored with this
   proposal and refined during the spec phase.

### 4.7 Architectural rationale

See **ADR-006** for the full architectural rationale. Key references:

- §1.1 explains the IT-crash root cause and the asymmetry with
  `CustomerAddress.of`.
- §1.2 frames the bridge as a stateless validator of posts, not
  preconditions (extends ADR-001 §2.2).
- §3.1–§3.3 justify the three coupled decisions (free-form alpha-2,
  drop VAT regex, postal lookup as SOLE invariant).
- §4 enumerates the consequences — both positive and the five
  accepted negatives.
- §5 corrects the precedent set by the archived
  `wingest_postal_codes` change (alpha-3 was the wrong-column
  inference).
- §6 enumerates the four rejected alternatives.

---

## 5. Dependency Graph

```
sdd-explore (DONE) ──┐
                     │
                     ├──> sdd-propose (THIS) ──> sdd-spec ──> sdd-design ──> sdd-tasks ──> sdd-apply ──> sdd-verify ──> sdd-archive
                     │
                     │
sdd-init/erp ────────┘
```

- **Explicit dependency on `sdd-explore`** (DONE, status `ok`).
- **Independent of other in-flight changes.** No other `openspec/changes/`
  is currently active. The four work-unit commits do not conflict with
  any other branch.
- **Downstream consumers (provider, sales, purchasing) are unaffected.**
  They will pick up the new `Country` invariant for free when they grow
  their own `Sync*UseCase` (separate change each).

---

## 6. Checkpoints (commit-level slices)

Each checkpoint is a single work-unit commit. The diff size is the
estimated `git diff --stat` after the commit, against the parent.

| # | Slice | Commit summary | Diff size | Outcome (verifiable) |
|---|---|---|---|---|
| **S1** | Slice 1 — Country invariant flip | `feat(shared): flip Country invariant from alpha-3 to alpha-2; update test fixtures` | ~250 LoC | `./mvnw -pl shared test` green; `CountryTest` passes alpha-2 cases; `grep -r 'new Country("ESP")' shared/src/test` returns 0 results |
| **S2** | Slice 2 — `CountryCode` deletion + cascade | `refactor(customer): delete CountryCode enum; use Country across customer domain and mapper` | ~300 LoC | `CountryCode.java` file deleted; `CustomerMapper.toDomain` compiles with `new Country(...)`; `./mvnw -pl customer test` green |
| **S3** | Slice 3 — use-case integration + e2e | `feat(customer): force postal-code lookup in SyncCustomerUseCase; new @Nested PostalLookup tests + MockMvc 422 e2e` | ~180 LoC | `CustomerControllerSyncTest.itCustomer_postcodeMissing_returns422` passes; 4 new `@Nested PostalLookup` scenarios pass; `./mvnw -pl customer verify` green |
| **S4** | Slice 4 — ADR-006 + docs | `docs(architecture): ADR-006 open country code; correct wingest_postal_codes alpha-3 precedent; update ADR-005 and delta spec` | ~250 LoC | `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` exists; ADR-005 cross-refs ADR-006; `grep -n 'Country("ESP")' openspec/specs/postal-code-lookup/spec.md` returns 0 results |

**Total: ~980 LoC across 4 commits** — above the 400-line single-PR
budget, so each commit must land under 400 LoC. The per-slice breakdown
keeps each commit under 400 LoC. The `single-pr` delivery strategy
groups them onto one feature branch with work-unit commits; no PR is
created.

**Verification command** (run after S4 lands):

```bash
JAVA_HOME=$(/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home) \
  ./mvnw -pl shared,customer,app verify
```

---

## 7. Risks

> Risks R1–R6 are restated from `openspec/change_contry_code_to_string/explore.md`
> §7 with their disposition. R7 is the precedent correction, captured
> in ADR-006 §5.

| # | Risk | Likelihood | Mitigation |
|---|------|------------|------------|
| **R1** | Wingest `CODPAIS` column actual contents | **CLOSED** (user clarification 2026-09-23) | `CODPAIS` is alpha-2; `CODPAIS3` is alpha-3 informational. `@Column(length = 3)` was always the right column and length — the cell contents were the wrong inference. No live DDL verification needed. |
| **R2** | Italy "exists in Wingest" | Low | Italy either has a `poblacio` row (sync proceeds 200) or doesn't (sync returns 422 with `"IT"` in the message — Datom sees the country code and can act). The architectural risk is zero either way; the operational risk is "more 422s than expected if Wingest has fewer countries than Datom". |
| **R3** | `CountryCode` deletion cascade across `customer/` | Low (verified by grep) | Only `CustomerIdentification.java` and `CustomerAddress.java` carry the field type. `Customer.java` references `CustomerIdentification` indirectly. No other consumers. The cascade is mechanical (~17 production + ~30 test sites). |
| **R4** | Framework-exception (DataAccessException) handling in the new step | Low | Today's `SyncCustomerUseCaseImpl.execute` only catches `DomainException`. A JDBC failure from the postal-code adapter propagates as 500 (current Spring default). Acceptable for this change; a future `@RestControllerAdvice` mapping `DataAccessException` → 503 is deferred. |
| **R5** | `LocatePostalCodeUseCase.locate(null, postalCode)` — the `null` Country path | Low | `Country(null)` throws `InvalidCountryException` (a `DomainException`) → caught by use case → 422. No new code in the use case is needed. For the `null` postal code path, `LocatePostalCodeUseCaseImpl` already short-circuits to `PostalCodeError.Validation` → translated to 422. Working as designed. |
| **R6** | H2 `MODE=MSSQLServer` compatibility with the new test fixtures | Low | `PostalCodesEntity.codpais` is `@Column(length=3)` with `TrimmedStringConverter`. H2 accepts `"ES"` (2 chars) just as well as `"ESP"`. The IT's existing case-insensitive assertions remain valid because JPQL's `UPPER(...)` is collation-independent. |
| **R7** | The archived `Country` (alpha-3) decision is INVERTED (precedent correction) | **Captured in ADR-006 §5** | The formal correction lives in ADR-006, which cites the archived `wingest_postal_codes` change as the precedent being corrected and explains why the original alpha-3 mapping was based on the wrong-column inference (`@Column(length = 3)` was read as "values are 3 chars long" without checking the actual DDL). Lesson: **in-repo fixtures are not authoritative for production DDL**. |

---

## 8. Out of Band (deferred)

These items are intentionally NOT in this change. They are listed here
so the orchestrator's downstream phases (design, tasks) do not re-surface
them:

- **Testcontainers swap from H2 `MODE=MSSQLServer`.** AGENTS.md §6.2
  defers Testcontainers MSSQL to `wingest-customer-adapter` /
  `wingest-postal-codes-adapter`. This change runs against H2 only.
- **Production DDL verification at deploy time.** The user is the
  authoritative source for production schema (R1 closure). A formal
  DDL-vs-VO audit at deploy time is a separate ops task.
- **`@RestControllerAdvice` mapping `DataAccessException` → 503.**
  Framework exceptions during the new postal-code step currently
  propagate as 500. A future change can add the advice.
- **`VatNumber` reintroduction with country-specific rules.** If a
  future requirement demands bridge-side VAT format validation for a
  specific country, it belongs in a country-specific VO (`ItVatNumber`
  etc.), not in the generic `VatNumber` carrier. ADR-006 §4.2 captures
  the design intent.
- **Refund of `CountryCode` if a fiscal-closed-list requirement
  reappears.** Not planned. If Datom ever needs to enforce a closed
  fiscal-country list at the bridge, the right place is a Datom-side
  validation; the bridge stays open per ADR-006 §3.1.
- **PR creation.** Per orchestrator decision #8 and AGENTS.md §9, this
  change uses work-unit commits on a feature branch with no PR.

---

## 9. Rollback Plan

If this change ships and must be reverted:

1. **Revert the merge commit** (or revert the four work-unit commits in
   reverse order: S4 → S3 → S2 → S1). The change is isolated to
   `shared/`, `customer/`, `openspec/`, and `docs/` — no production
   wiring touched.
2. **No production DataSource config touched.** AGENTS.md §6.2 — the
   production wingest DataSource is deferred to
   `wingest-postal-codes-adapter`. Reverting this change does not
   break a running app's connection to Wingest because there is no
   production wiring yet.
3. **No Datom contract changes.** DTOs are unchanged. The wire contract
   is unchanged. Datom sees the same JSON schema before and after the
   revert.
4. **No persistent state changes.** The H2 test profile is reset between
   tests. Production data is untouched.
5. **One side effect**: if S3 has shipped to production and a customer
   sync from Datom hits a country whose postal code Wingest does not
   resolve, the response is 422 with `"ERP Externo no tiene códigos
   postales para el país <X>"`. After revert, the same request crashes
   with 500 (the pre-change behaviour). Datom should be informed of the
   rollback via the normal release-notes channel.

**Rollback cost**: ~15 minutes (`git revert` + clean rebuild + smoke
test). Low blast radius.

---

## 10. Dependencies

- **Internal**: `shared/.../result/Result` (reused). `shared/.../domain/exception/DomainException`
  (reused). `shared/.../application/ports/ExternalPostalCodeQuery`
  (already takes `Country` — no port signature change). `shared/.../application/usecase/LocatePostalCodeUseCase`
  (already takes `Country`). `customer/.../application/usecase/ErrorSincronizacion`
  (already sealed with `ValidationError` — no change).
- **External**: Wingest DDL — the user's clarification (R1 closure)
  is authoritative. Production verification at deploy time is a
  separate ops task.
- **Build**: no new dependencies. All work is in already-existing
  Maven modules (`shared/`, `customer/`, `app/`).
- **Blockers**: none. `sdd-explore` is complete with R1 closed.
  The user has resolved all major product decisions.

---

## 11. Success Criteria

- [ ] `./mvnw -pl shared test` runs green after Slice 1: `CountryTest`
  passes the rewritten alpha-2 cases; all `shared/` test fixtures are
  alpha-2; `CountryTest` does not contain a single assertion on
  `"ESP"`, `"PRT"`, `"ITA"`, `"FRA"`, or `"808"`.
- [ ] `./mvnw -pl customer test` runs green after Slice 2: the
  `CountryCode` enum file is deleted; `CustomerMapper.toDomain` uses
  `new Country(...)`; `CustomerAddressTest.illegalArgumentException_doesNotLeak`
  and `unsupportedCountry_wrappedAsInvalidCustomer` are deleted.
- [ ] `./mvnw -pl customer verify` runs green after Slice 3:
  `SyncCustomerUseCaseImplTest.@Nested class PostalLookup` has four
  passing scenarios (Ok, Error(NotFound), Error(Validation),
  framework exception); `CustomerControllerSyncTest.itCustomer_postcodeMissing_returns422`
  passes end-to-end through MockMvc.
- [ ] `./mvnw -pl shared,customer,app verify` runs green end-to-end
  after Slice 4.
- [ ] `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md`
  exists with status `proposed`. After archive, status flips to
  `accepted`.
- [ ] `openspec/specs/postal-code-lookup/spec.md` contains
  `Country('ES')` and not `Country('ESP')` in its ADDED Requirements
  scenarios.
- [ ] `grep -r 'CountryCode' shared/src/main customer/src/main
  openspec/specs` returns 0 results.
- [ ] `grep -r 'new Country("ESP")' . --include='*.java' --include='*.md'`
  returns 0 results outside the archived `openspec/wingest_postal_codes/`
  folder (which is left as historical record).
- [ ] Conventional commit messages on each work-unit commit
  (`feat(shared):`, `refactor(customer):`, `feat(customer):`,
  `docs(architecture):`). No "Co-Authored-By" or AI attribution
  per AGENTS.md.
- [ ] No PR creation, no remote push — `single-pr` delivery via
  work-unit commits on the feature branch.

---

## 12. Capabilities (the CONTRACT with `sdd-spec`)

> Researched `openspec/specs/` — the only existing capability is
> `postal-code-lookup` (the one introduced by the archived
> `wingest_postal_codes` change). This change modifies that capability
> at the spec level (alpha-3 → alpha-2 invariant) and introduces no new
> capability. The customer module has no active capability spec yet —
> this change does not introduce one (the customer `SyncCustomer` spec
> is owned by a future change that consumes the `customer/` use case).

### New Capabilities

- None. The change modifies the existing `postal-code-lookup` capability
  at the invariant level (Country accepts alpha-2 instead of alpha-3)
  but does not introduce a new capability.

### Modified Capabilities

- `postal-code-lookup`: the `Country` VO invariant pivots from
  `[A-Z0-9]{3}` (alpha-3 ISO 3166-1 plus numeric codes) to `[A-Z]{2}`
  (alpha-2 ISO 3166-1). All existing ADDED Requirements scenarios in
  `openspec/specs/postal-code-lookup/spec.md` that reference
  `Country('ESP')`, `Country('PRT')`, `Country('FRA')` flip to
  `Country('ES')`, `Country('PT')`, `Country('FR')`. Numeric codes
  (`'808'`) are removed from the supported set. A "Post-ADR-006"
  callout is added at the top of the spec.

The sdd-spec phase will produce a delta spec at
`openspec/changes/change_contry_code_to_string/specs/postal-code-lookup/spec.md`
that captures the modification.

---

## 13. Deliverables preview (for `sdd-tasks`)

> High-level task groups. NOT broken into actionable tasks with
> checks yet — that's the next phase.

- **T1** — `Country` invariant flip (Slice 1). ~80 LoC production
  + ~170 LoC tests.
- **T2** — `CountryCode` deletion + customer/ cascade (Slice 2). ~50
  LoC production + ~150 LoC tests.
- **T3** — `VatNumber` carrier + `InvalidVatNumberException` null-args
  marker (Slice 2 cont'd). ~30 LoC production + ~30 LoC tests.
- **T4** — `SyncCustomerUseCaseImpl` new step (Slice 3). ~30 LoC
  production + ~80 LoC tests.
- **T5** — `CustomerConfiguration` `@Bean` constructor change (Slice 3).
  1 LoC production.
- **T6** — MockMvc end-to-end test for the new 422 path (Slice 3). ~30
  LoC tests.
- **T7** — ADR-006 + ADR-005 + ADR-003 + SPEC archive + delta spec
  (Slice 4). ~250 LoC docs.
- **T8** — Work-unit commits per the `work-unit-commits` skill;
  **no PR creation**.

Total LoC estimate: **~880 LoC** across 4 work-unit commits. Per-commit
average: ~220 LoC, under the 400-line budget. No chained PR needed;
`single-pr` delivery with work-unit commits on a feature branch.

---

## 14. Review Workload Forecast

| Group | Production LoC | Test LoC | Docs LoC | Total |
|---|---|---|---|---|
| Slice 1 (T1) | ~80 | ~170 | — | ~250 |
| Slice 2 (T2+T3) | ~80 | ~180 | — | ~260 |
| Slice 3 (T4+T5+T6) | ~30 | ~110 | — | ~140 |
| Slice 4 (T7) | — | — | ~250 | ~250 |
| **TOTAL** | **~190** | **~460** | **~250** | **~900** |

This is above the 400-line PR review budget by a factor of ~2.25x. The
work-unit commit slicing keeps each commit under 400 LoC, so the
`single-pr` delivery strategy remains feasible — each commit lands
in its own review slice even though they share a feature branch.

**Forecast: medium risk for review** — the diffs are large in absolute
terms but the slicing is clean and each commit has a measurable outcome
(see §6).

---

*End of proposal. No code produced. No file outside
`openspec/change_contry_code_to_string/` and
`docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md`
created.*
