# Archive — `customer_dto_to_domain`

## Change

**Name:** `customer_dto_to_domain`
**Type:** Feature (new capability — no pre-existing spec)
**Dates:** 2026-09-17 (all commits in a single session)
**Branch:** `main`
**Mode:** `engram`

### Commits (base: `f7cff8b`, tip: `3ae0ed1`)

| Hash | Message |
|------|---------|
| `672ceea` | `feat(shared): add LogSanitizer for VAT/email/phone PII masking` |
| `eb536e7` | `feat(customer): add 4 composite VOs (Identification, Commercial, Address, Contact)` |
| `a7ee0c1` | `feat(customer): rewire Customer aggregate around 4 composite VOs` |
| `0c54e0d` | `feat(customer): add CustomerMapper and wire SyncCustomerUseCaseImpl` |
| `f6963f1` | `feat: wire CustomerController with use case + ResultMapper + sanitised log` |
| `7b68792` | `feat(customer): add StubExternalCustomerRepository + guard use case bean` |
| `b00b6db` | `refactor(customer): remove stub repository, reserve external/ package for ERP adapters` |
| `d67909f` | `refactor(customer): drop infrastructure/persistence tree (stateless bridge has no local DB)` |
| `096f681` | `docs: add ADR-004 for dual-adapter coexistence (Wingest JDBC + SQLpyme REST)` |
| `d7ceef5` | `test(app): disable ErpBridgeApplicationSmokeTest until first ERP adapter lands` |
| `d345bf6` | `feat(customer): add customer sync foundations (DTOs, port, use case contract, enums)` |
| `1d28d8d` | `feat(shared): add security infrastructure (token auth, Swagger user, properties)` |
| `cb924ed` | `chore(app): add profile-specific application.yml files` |
| `97440ef` | `chore: clean up bootstrap leftovers (ResultMapper placeholder + SPEC translation)` |
| `20ef7de` | `docs: archive skill_clean_architecture change records` |
| `3ae0ed1` | `chore: gitignore .atl/ (skill registry) and docs/.obsidian/ (personal vault)` |

---

## Intent

Expand the `Customer` aggregate from 5 fields to match the full `CustomerDto` shape
via four composite VOs, wire `CustomerController` to `SyncCustomerUseCase` with
`@Valid` and sanitised logging, and replace the `ResultMapper` placeholder with
a generic implementation. Also add `LogSanitizer` for PII masking in logs.

---

## Scope shipped

### Phase 1 — Shared infrastructure
- `LogSanitizer` (`shared/infrastructure/util/`) — static `maskVat/maskEmail/maskPhone`
  per spec scenarios; short values redacted as `****`.
- `ResultMapper` moved to `shared/infrastructure/http/` (generic, module-reusable).

### Phase 2 — Customer domain VOs
- `CustomerIdentification`, `CustomerCommercial`, `CustomerAddress`,
  `CustomerContact` — Java records with compact constructors enforcing invariants.
- `CustomerAddress.of(...)` upper-cases country code and wraps
  `CountryCode.valueOf`'s `IllegalArgumentException` into `InvalidCustomerException("addressCountryCode")`.
  *(Superseded by `change_contry_code_to_string` 2026-09-23 — `CountryCode` enum deleted;
  the factory now parses via the `Country` value object whose compact constructor throws
  `InvalidCountryException extends DomainException`; the use-case boundary catches
  `DomainException` and translates to HTTP 422. See ADR-006 §5.)*

### Phase 3 — Customer aggregate
- `Customer.create(identification, commercial, billingAddress, contact, registrationDate, notes)` —
  6-arg factory replacing old 4/5-arg factories. Null VO → `InvalidCustomerException`.
  Equality by `identification.code()`.

### Phase 4 — Application layer
- `CustomerMapper.toDomain(CustomerDto)` — pure static function; `tradeName ← legalName`
  replication; country code upper-casing; no validation.
- `SyncCustomerUseCaseImpl` — guard `paymentDays.size() > 2` → `ValidationError`,
  then validate → map → persist with `DomainException → ValidationError` conversion.
- `CustomerConfiguration` (`@Configuration @Bean`) wiring `SyncCustomerUseCase`.

### Phase 5 — Infrastructure wiring
- `CustomerController` — constructor-injected `SyncCustomerUseCase`, `@Valid @RequestBody`,
  sanitised log line, delegation to `ResultMapper.toResponse`.
  `@ApiResponses` for 200/400/401/404/422/503.
- `CustomerTestApplication` — provides Mockito mock for `ExternalCustomerRepository` port.
- `CustomerControllerSecurityTest` — `validTokenReturns202` renamed `validTokenReturns200`,
  body expanded to complete valid DTO.
- Added `spring-boot-starter-validation` to `customer/pom.xml`.

### Phase 6 — Smoke test
- `POST /api/customers/sync` → 200 (valid), 422 (paymentDays > 2), 400 (missing identification).
- Sanitised log line confirmed: raw NIF/phone/email never reach SLF4J.
- `/swagger-ui.html` and `/v3/api-docs` reachable with Basic auth.

### Stub for context boot
- `StubExternalCustomerRepository` added then removed per ADR-004 §2.3.
- `ErpBridgeApplicationSmokeTest` `@Disabled` with ADR-004 reference.

---

## Scope NOT shipped

- Wingest JDBC adapter for customer (requires own SDD flow).
- SQLpyme REST adapter for customer (requires own SDD flow).
- `LogCaptor` automated integration test for sanitised log.
- Re-enabled `ErpBridgeApplicationSmokeTest` (blocked on first adapter).
- Any changes to `provider`, `catalog`, `sales`, `purchasing` modules.

---

## Spec delta sync

**N/A** — `openspec/specs/` does not exist in this repo. This change introduces
a new capability (`customer-sync`) with no pre-existing spec to delta against.
The full spec lives in engram observation #483.

---

## Artifacts (engram)

| Phase | topic_key | id |
|-------|-----------|-----|
| proposal | `sdd/customer_dto_to_domain/proposal` | 482 |
| spec | `sdd/customer_dto_to_domain/spec` | 483 |
| design | `sdd/customer_dto_to_domain/design` | 484 |
| tasks | `sdd/customer_dto_to_domain/tasks` | 485 |
| apply-progress | `sdd/customer_dto_to_domain/apply-progress` | 486 |
| verify-report | `sdd/customer_dto_to_domain/verify-report` | 492 |
| archive-report | `sdd/customer_dto_to_domain/archive-report` | 494 |

---

## Decisions made during the change

| # | Decision | Rationale |
|---|----------|-----------|
| 1 | VOs as Java **records** with compact constructor | Immutable, zero-boilerplate, no Lombok (AGENTS.md §3). |
| 2 | `CustomerAddress.of` wraps `IllegalArgumentException` from `CountryCode.valueOf` *(historical — see ADR-006 §5: `CountryCode` enum was deleted by `change_contry_code_to_string`; the path is `Country`'s compact constructor → `InvalidCountryException` → use-case catch → 422)* | Kept validation inside domain; the use case's `catch (DomainException)` is the boundary that translates to 422. |
| 3 | `CustomerMapper.toDomain` is a **pure static function** | Side-effect-free contract obvious; no Spring dependency. |
| 4 | `SyncCustomerUseCaseImpl` wired via explicit `@Configuration + @Bean` | Keeps `application/` free of Spring; infrastructure owns wiring. |
| 5 | `ResultMapper.toResponse(Result, Supplier)` with lazy body build | Avoids serialising success body on error paths. |
| 6 | `ResultMapper` lives in `shared/infrastructure/http/` not `app/` | Avoids customer→app dependency cycle; generic, reusable. |
| 7 | `paymentDays.size() > 2` guard **in use case** before mapper | Business rule (ERP Externo limit), not a domain invariant. |
| 8 | VO constructors don't re-validate email/phone format | Format already checked at `@Valid` (controller boundary); DRY. |
| 9 | `@MockBean` → `@MockitoBean` (Spring 7 rename) | Forward-compatible with Spring Framework 7. |
| 10 | `HttpStatus.UNPROCESSABLE_ENTITY` comparison by numeric code | Spring 6 uses `UNPROCESSABLE_CONTENT` for 422; numeric comparison stays compatible. |

---

## Verification outcome

**Verdict: PASS**

| Module | Tests | Status |
|--------|-------|--------|
| shared | 83 / 83 | ✅ |
| customer | 70 / 70 | ✅ |
| app | 1 skipped (intentional `@Disabled`) | ✅ |

All 13 spec scenarios compliant. 22 / 22 tasks complete. Clean Architecture invariants
held throughout (no Spring/JPA in domain, no infrastructure in application, no Lombok,
no field `@Autowired`).

---

## Follow-up changes

> Explicitly out of scope for this change. Each needs its own SDD flow.

1. **Wingest customer adapter** — JDBC adapter against MS SQL Server for customer.
   Needs own SDD. Required before re-enabling `ErpBridgeApplicationSmokeTest`.

2. **SQLpyme customer adapter** — REST adapter against the new ERP Externo's HTTP API
   for customer. Needs own SDD.

3. **Re-enable `ErpBridgeApplicationSmokeTest`** — remove `@Disabled` once the first
   adapter lands.

4. **Add `LogCaptor` test** — pin the sanitised-log integration in an automated test
   (currently only manually verified in smoke test).

5. **Rename `CustomerControllerSyncTest.rawNif_doesNotEchoInResponseBody`** — the test
   name is confusing; the assertion checks the inverse.

6. **`isNotEmpty()` guard on `CustomerCommercialTest.acceptsEveryEnumValue`** —
   prevent silent ghost-loop risk if enum set is empty.

7. **Fix `invalidName_becomesValidationError`** — use `containsString` instead of
   exact equality on the exception message.

8. **Implement remaining customer sub-modules** — `provider`, `catalog`, `sales`,
   `purchasing` follow the same pattern as this change.

---

*Archive produced by `sdd-archive` sub-agent. All 7 engram artifacts preserved.
Git tree clean. No ADR regressions.*
