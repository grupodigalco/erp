# Exploration: `wingest_postal_codes` — Postal Codes Lookup (PostalCodeProjectiones)

> **T-C9 — structural correction (2026-09-21)**: the postal-code lookup is
> **reference data**, not domain logic. The output type moved from
> `domain/valueobjects/PostalCodeProjection` to
> `infrastructure/projection/PostalCodeProjection`; the input `PostalCode`
> VO dropped in favour of a raw `String`; the port renamed to
> `ExternalPostalCodeQuery` and returns `Optional<PostalCodeProjection>`
> directly. AGENTS.md §2.1 received an exception clause; ADR-005 received a
> "Reference-data projections" section. **Behaviour is unchanged**. The
> original exploration narrative is preserved as the historical record; the
> T-C9 mapping wins where they conflict.

> Status: **DRAFT** (sdd-explore output, not yet a proposal)
> Change: `wingest_postal_codes`
> Artifact store: openspec (file-based)
> Subsystem: `shared/` module, new `infrastructure/external/wingest/` subtree

---

## 1. Architecture Summary

#### 1.1 How `customer/infrastructure/external/wingest` is structured today

```
customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/
├── converter/
│   └── TrimmedStringConverter.java          @Converter — trims whitespace for char(N) cols
└── entity/
    ├── CustomerEntity.java                  163-field @Entity mirroring Wingest "clientes" table
    └── package-info.java                    Documents adapter-scoped JPA conventions
```

Plus a parallel **test tree** that mirrors the package layout:

```
customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/
├── CustomerJpaTestConfiguration.java       Minimal @SpringBootConfiguration for @DataJpaTest slice
├── converter/
│   └── TrimmedStringConverterTest.java     Unit test of the converter
├── entity/
│   ├── CustomerEntityMappingIT.java        @DataJpaTest integration tests (H2 + MODE=MSSQLServer)
│   └── CustomerEntityMother.java           Object-Mother builder (defaults for all 163 fields)
└── testutil/
    └── SqlCapture.java                     Captures Hibernate-generated SQL for assertions
```

Roles of each file:
- **`converter/TrimmedStringConverter`** — `AttributeConverter<String,String>` applied per-field via `@Convert` on every `char(N)` column. NOT auto-applied (varchars must not be trimmed).
- **`entity/CustomerEntity`** — flat JPA mirror of the Wingest DDL column-for-column. `@Id` is on the natural PK (`codcli`), no `@GeneratedValue`. Constructor sets safe defaults so the entity is valid out-of-the-box; `comts` carries `@UpdateTimestamp`.
- **Test configuration** — `CustomerJpaTestConfiguration` (empty `@SpringBootConfiguration`) plus an `application-test.yml` (H2 in-memory with `MODE=MSSQLServer`) co-located in the customer module. Tests use `@DataJpaTest` + `@EntityScan` + `@Import(CustomerJpaTestConfiguration.class)`.
- **`CustomerEntityMother`** — Object-Mother pattern with `defaultFieldValues()` for all NOT NULL columns and fluent `with*(field)` overrides.
- **`SqlCapture`** — Hamcrest-style test util that snapshots Hibernate-generated SQL via a `StatementInspector` (registers itself with `LocalContainerEntityManagerFactoryBean`). Used to verify excluded columns don't appear in generated SQL.

#### 1.2 How `shared/` is structured today

```
shared/src/main/java/com/digalco/erp/shared/
├── result/
│   ├── Result.java                          Sealed Result<T,E> { Ok(value), Error(cause) }
│   └── package-info.java
├── domain/
│   ├── package-info.java
│   ├── exception/                           Invalid*Exception classes extending DomainException
│   │   ├── DomainException.java
│   │   ├── InvalidCodeException.java, InvalidNameException.java, InvalidVatNumberException.java, …
│   │   └── package-info.java
│   └── valueobjects/                        Cross-cutting VOs: Code, CountryCode, VatNumber, LegalName, …
│       ├── CountryCode.java                  enum { ES, PT }   ← ISO alpha-2 ONLY
│       ├── Code.java, LegalName.java, …
│       └── package-info.java
├── application/
│   └── package-info.java                    EXISTS but has NO ports/, usecase/, dto/ subpackages today
└── infrastructure/
    ├── package-info.java
    ├── http/                                 ResultMapper (generic Result<T,E> → ResponseEntity)
    ├── security/                             TokenAuthFilter, SecurityConfig, SwaggerUserDetailsService, ApplicationSecurityProperties
    └── util/                                 LogSanitizer (PII masking for SLF4J)
```

**Key observation: `shared/` today carries NO `domain/entities/`, NO `application/ports/`, NO `application/usecase/`, NO `application/dto/`, NO `infrastructure/external/`.** It is currently a "cross-cutting types only" module (per AGENTS.md §2 + README). Implementing postal codes here forces **three precedent shifts** (see §3 below). The existing pattern for "lookup repositories" is the `customer/application/ports/ExternalCustomerRepository` interface, but `shared/` has never had one.

#### 1.3 Port → Adapter → JPA Entity → Mapper → Use Case wiring in `customer/`

```
HTTP ─▶ CustomerController (infrastructure/http/controller/)
            │ @Tag + @Operation + @ApiResponse (Swagger)
            │ ResultMapper.toResponse(...) ← shared/infrastructure/http/ResultMapper
            ▼
       SyncCustomerUseCase (application/usecase/ — interface, Spring-free)
            ▲
            │ implements
       SyncCustomerUseCaseImpl (application/usecase/ — also Spring-free)
            │ translates DTO → domain (CustomerMapper.toDomain)
            │ translates domain → DTO (CustomerMapper.toDto)
            │ wraps exceptions
            ▼
       ExternalCustomerRepository (application/ports/ — interface, domain types only)
            ▲
            │ implemented by (deferred) WingestCustomerRepository in infrastructure/external/wingest/adapter/
            ▼
       (Future) Spring Data JPA repository under infrastructure/external/wingest/ + JPA mapper
```

Concrete types in the port signature:
```java
// application/ports/ExternalCustomerRepository.java
public interface ExternalCustomerRepository {
    Optional<Customer> findByCode(Code code);
    Result<Customer, ErrorSincronizacion> save(Customer customer);
}
```
- Port returns **domain types only** (`Customer`, `Code`, `ErrorSincronizacion`). NO DTOs.
- `ErrorSincronizacion` is a sealed type in `application/usecase/` (`NotFound`, `ValidationError`, `TechnicalError`).
- Customer module has zero `@Entity` in `application/` or `domain/`; JPA is strictly `infrastructure/`.
- Wiring happens in `infrastructure/config/CustomerConfiguration` (`@Configuration @Bean`), which Spring-injects the use case with the port from `infrastructure/external/wingest/adapter/` (not yet implemented — that's the deferred `wingest-customer-adapter` change).

---

## 2. Where each new class lives in `shared/`

> **Convention decision**: where customer has a precedent but `shared/` has none, we mirror customer's structure verbatim AND add package-info files documenting the new precedent. Where `shared/` has its own precedent (e.g. `domain/valueobjects/`), we follow it.

| Layer | New file | Path | Precedent | Notes |
|---|---|---|---|---|
| **Domain — VO** | `PostalCode.java` | `shared/domain/valueobjects/PostalCode.java` | `shared/domain/valueobjects/Code.java` (record + compact constructor) | New VO for the 10-char postal code. NOT in `customer/domain/valueobjects/CustomerAddress` today (the field there is plain `String`). Reusing across customer, provider, sales, purchasing is the reason to put it in `shared/`. |
| **Domain — VO** | `CountryIso3.java` | `shared/domain/valueobjects/CountryIso3.java` | `shared/domain/valueobjects/CountryCode.java` (alpha-2 enum) | **NEW precedent**. Wingest `CODPAIS3 char(3)` is ISO alpha-3 (`ESP`, `PRT`, `FRA`); existing `CountryCode` is alpha-2 (`ES`, `PT`). They are NOT interchangeable. See open question §4.2. |
| **Domain — VO** | `PostalCodeProjection.java` | `shared/domain/valueobjects/PostalCodeProjection.java` | ADR-003 §3 (record-based value object) | Record `(PostalCode postalCode, String city, String province, CountryIso3 country)`. Read-only projection; no aggregate invariants beyond `requireNonNull`. |
| **Application — port** | `ExternalPostalCodeQuery.java` | `shared/application/ports/ExternalPostalCodeQuery.java` | `customer/application/ports/ExternalCustomerRepository.java` | `Result<Optional<PostalCodeProjection>, PostalCodeError> findByCountryAndCode(CountryIso3 country, PostalCode partialPostalCode)`. Domain types only. |
| **Application — error** | `PostalCodeError.java` | `shared/application/usecase/PostalCodeError.java` | `customer/application/usecase/ErrorSincronizacion.java` | Sealed `PostalCodeError permits NotFound, ValidationError, TechnicalError`. Lives in `usecase/` to match customer's package placement (slight deviation from ADR-002 §5.3 which suggests `ports/`, but consistency with customer wins). |
| **Application — use case interface** | `LocatePostalCodeUseCase.java` | `shared/application/usecase/LocatePostalCodeUseCase.java` | `customer/application/usecase/SyncCustomerUseCase.java` | `Result<PostalCodeProjection, PostalCodeError> execute(CountryIso3 pais, PostalCode postalCode)`. **Note the early-return on null postalCode**: postalCode arrives non-null at the use case boundary (validation in the VO compact constructor). |
| **Application — use case impl** | `LocatePostalCodeUseCaseImpl.java` | `shared/application/usecase/LocatePostalCodeUseCaseImpl.java` | `customer/application/usecase/SyncCustomerUseCaseImpl.java` | Implements cascading fallback. Translates `Result.Error(NotFound)` → `Result.Error(NotFound)` if all 3 lookups miss. Empty `Optional` from repository ⇒ continue to next step. |
| **Infrastructure — config wiring** | `WingestPostalCodeProjectionDataSourceConfig.java` | `shared/infrastructure/external/wingest/config/WingestPostalCodeProjectionDataSourceConfig.java` | (deferred — see ADR-004 §2.3) | `@ConditionalOnProperty(name = "erp.shared.postalCodes.adapter", havingValue = "wingest")`. **DEFERRED to a follow-up change** — not in scope here; this exploration only lays the wiring seam. |
| **Infrastructure — converter** | (re-use) `TrimmedStringConverter` | **Either** duplicate at `shared/infrastructure/external/wingest/converter/TrimmedStringConverter.java` **or** refactor customer's converter up to `shared/` | `customer/infrastructure/external/wingest/converter/TrimmedStringConverter.java` | See open question §4.5. Default recommendation: duplicate, file a follow-up refactor. |
| **Infrastructure — JPA entity** | `PostalCodesEntity.java` | `shared/infrastructure/external/wingest/entity/PostalCodesEntity.java` | `customer/infrastructure/external/wingest/entity/CustomerEntity.java` | Maps 5 columns: `CODPOS` (PK + `@Id`), `POB`, `PROV`, `PAIS`, `CODPAIS3`. Excludes `TS`, `IDRECNO`, `uts`. **Open question §4.6: which `CODPAIS` column?** |
| **Infrastructure — mapper** | `PostalCodesEntityMapper.java` | `shared/infrastructure/external/wingest/mapper/PostalCodesEntityMapper.java` | (deferred customer mapper — see customer entity javadoc §"Excluded columns") | `static PostalCodeProjection toDomain(PostalCodesEntity e)` + `static PostalCodesEntity toJpa(PostalCodeProjection p)`. Pure, Spring-free. |
| **Tests — unit (use case)** | `LocatePostalCodeUseCaseImplTest.java` | `shared/src/test/java/com/digalco/erp/shared/application/usecase/LocatePostalCodeUseCaseImplTest.java` | `customer/src/test/java/com/digalco/erp/customer/application/usecase/SyncCustomerUseCaseImplTest.java` | Mockito mocks the `ExternalPostalCodeQuery` port. Tests cascading fallback in isolation. |
| **Tests — unit (mapper)** | `PostalCodesEntityMapperTest.java` | `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/mapper/PostalCodesEntityMapperTest.java` | `customer/src/test/java/com/digalco/erp/customer/application/usecase/CustomerMapperTest.java` | Pure record ↔ record exchange; no mocks. |
| **Tests — IT (entity)** | `PostalCodesEntityMappingIT.java` | `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/PostalCodesEntityMappingIT.java` | `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/entity/CustomerEntityMappingIT.java` | `@DataJpaTest` + H2 `MODE=MSSQLServer`. Required to set up a Spring test slice in shared/ (no precedent yet). |
| **Tests — entity Mother** | `PostalCodesEntityMother.java` | `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/PostalCodesEntityMother.java` | `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/entity/CustomerEntityMother.java` | Object-Mother builder for 5 fields. |
| **Tests — test config** | `SharedJpaTestConfiguration.java` | `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/SharedJpaTestConfiguration.java` | `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/CustomerJpaTestConfiguration.java` | Empty `@SpringBootConfiguration @EnableAutoConfiguration`. |
| **Tests — resources** | `application-test.yml` | `shared/src/test/resources/application-test.yml` | `customer/src/test/resources/application-test.yml` | Same H2 `MODE=MSSQLServer` profile (will need `ddl-auto: create-drop` + `@EntityScan`). |

**Test fixtures (for both unit and IT):**
- Postal codes: `"28001"`, `"28013"`, `"15165"`, `"08001"`, `"2800"` (5-digit Spanish), `"12345"` (sample).
- Country codes: `"ESP"` (Spain alpha-3), `"PRT"` (Portugal), `"FRA"` (France — out-of-scope but exercised for case-insensitivity).
- Mixed casing: `"esp"`, `"EsP"` to verify case-insensitivity (per `Modern_Spanish_CI_AS` collation).

**Justification of placements vs AGENTS.md §2.1 golden rule:**
- `domain/` contains only Java records / VOs, no framework annotations → ✅ passes clean-architecture skill diagnostics 1, 3.
- `application/` declares port and use case in domain terms only → ✅ diagnostics 2, 4, 6, 8.
- `infrastructure/external/wingest/` is the only layer that imports Spring/JPA → ✅ diagnostics 5, 7.

**Deviations from customer precedent (named explicitly):**

1. **`PostalCodeProjection` is a value object, not an entity.** Customer has `customer.domain.entities.Customer` as an aggregate root with composite VOs. PostalCodeProjection is read-only and has no invariants beyond non-null fields, so it lives as a record in `domain/valueobjects/`. This **avoids** creating `shared/domain/entities/` (which would be the third precedent shift, on top of ports/usecase/external).
2. **No `dto/` package.** The use case has no inbound DTO (the lookup is internal; called with domain VO arguments). If a future caller needs a DTO, one can be added later.
3. **Mapper lives under `infrastructure/external/wingest/mapper/`.** Customer's mapper is currently deferred. Per ADR-004 §2.2, mappers live in the adapter package. We create it here because PostalCodeProjection has only 5 columns and the deferred-mapper pattern from customer is overkill for a 5-field entity. (We name this deviation so the proposal can confirm.)

---

## 3. Precedent Shifts Required (must surface for user confirmation)

This change forces **three structural changes to `shared/`** that no existing change has done. The user must explicitly accept each before `sdd-propose`:

| # | Shift | What it means | Reversible? |
|---|---|---|---|
| **1** | `shared/` gains `application/{ports,usecase}/` subpackages | `shared/` becomes a use-case-bearing module (not just cross-cutting types). ADR-002 §4.3 currently allows shared to "depend on Spring Core minimum" — this would extend that to "depend on Spring Core + own ports". | Yes, but requires moving the use case back into a business module if rejected. |
| **2** | `shared/` gains `infrastructure/external/wingest/{converter,entity,mapper}/` subpackages | `shared/` carries JPA/Hibernate as runtime deps. Currently `shared/pom.xml` has only `spring-boot-starter-security` and `spring-boot-starter-web`. Need to add `spring-boot-starter-data-jpa` and `h2` (test) — **and possibly** `mssql-jdbc` (test? runtime?). | Yes, but expensive (touching pom.xml + adding maven dep management). |
| **3** | `shared/` becomes "module-level" rather than "cross-cutting-only" | ADR-001 §3.1 lists shared as "utilidades comunes (Result, errores, mappers)". The README echoes this. New behavior contradicts that framing. | Yes — would need an ADR-005 to revise the framing, or to move postal codes to its own module. |

**Recommendation**: surface shifts #1 and #2 explicitly in `sdd-propose` and let the user decide. If the user rejects, fallback is to create a new module `erp-bridge-postalcodes/` mirroring the customer layout one-to-one — cleanest, no precedent shifts, but contradicts the user's "no new module" constraint.

---

## 4. Open Questions / Decisions to Surface

> **Order = priority for blocking `sdd-propose`**. The user must answer these in writing.

### 4.1 LIKE `'%x%'` vs `LIKE 'x%'` — **flag explicitly**
The user's spec says step 1 is `CODPOS LIKE '%<postalCode>%'` (substring match). For postal code search this is almost always wrong: searching `'%15%'` would match every postal code containing "15" anywhere — likely thousands of false positives. Standard practice is `LIKE 'x%'` (prefix match). Substring is correct for **name search** (`POB LIKE '%Madrid%'`) but not for postal codes.

**Recommendation**: change to `LIKE '<postalCode>%'` (prefix). Confirm with user.

### 4.2 Country code — alpha-2 vs alpha-3
Existing `CountryCode` (in `shared/domain/valueobjects/`) is an alpha-2 enum (`ES`, `PT`). Wingest `CODPAIS3 char(3)` is ISO alpha-3 (`ESP`, `PRT`, `FRA`). The DDL also has `CODPAIS char(3)` (different column — see §4.6).

Two options:
- **(a) Reuse `CountryCode`** + add a converter from alpha-2 → alpha-3 inside the adapter. Problem: Datom may send country codes we don't know (the postal lookup must work for any country the ERP carries, not only ES/PT). Today's `CountryCode.valueOf()` would throw `IllegalArgumentException` for unknown codes.
- **(b) Introduce `CountryIso3`** as a free-form `record CountryIso3(String value)` with validation (length=3, alphanumeric upper-case). Lets the adapter accept any country without coupling to the fiscal `CountryCode` enum.

**Recommendation**: (b). The postal lookup is a "metadata lookup" — it should not be constrained by the small set of countries the bridge supports for VAT validation.

### 4.3 Return type — `Result<PostalCodeProjection, PostalCodeError>` vs `Optional<PostalCodeProjection>` vs `Result<Optional<PostalCodeProjection>, PostalCodeError>`
- `Optional<PostalCodeProjection>` — cleanest, but doesn't distinguish "not found" from "DB is down" from "malformed input".
- `Result<Optional<PostalCodeProjection>, PostalCodeError>` — preserves the "absent is a value" semantics, and uses Result only for failures. Slightly awkward type.
- `Result<PostalCodeProjection, PostalCodeError>` — consistent with every other use case in the codebase (`SyncCustomerUseCase` uses this shape). `PostalCodeError.NotFound` means "no match in any of three cascading lookups"; `TechnicalError` means DB timeout.

**Recommendation**: `Result<PostalCodeProjection, PostalCodeError>` for consistency with the rest of the codebase.

### 4.4 Where is the use case invoked from?
The user wrote: "No Swagger endpoints added in this change (the lookup is internal, consumed by the customer/provider/... use cases that will call into it later)". So no current call site. **Forward-looking only**.

- `SyncCustomerUseCaseImpl` (customer) will eventually call this when it needs to populate the customer's `city` from `(country, postalCode)`.
- Same for provider, sales delivery note, purchase delivery note — same fields, same logic.
- **No caller in Phase 1 of this change.**

**Recommendation**: ship the use case without a caller. Add a `@deprecated`-free `@since 1.0.0` note in javadoc. If "no caller" is a problem, add a smoke `@SpringBootTest` that wires the wiring and verifies the bean is loadable. See `app/src/test/java/com/digalco/erp/app/ErpBridgeApplicationSmokeTest.java` as a precedent.

### 4.5 Reuse vs duplicate `TrimmedStringConverter`
Customer has it in `customer/infrastructure/external/wingest/converter/TrimmedStringConverter.java`. Shared cannot import it (would invert the dep direction).

Options:
- **(a) Duplicate** in `shared/infrastructure/external/wingest/converter/`. Cheap, dirty, two copies of the same 30-line file.
- **(b) Move it** to `shared/infrastructure/external/wingest/converter/TrimmedStringConverter.java` and update customer to import from shared. Clean, but touches existing customer code (out of scope).
- **(c) Move it** plus a package-info update in both modules. Clean, but expands scope of this change to a refactor.

**Recommendation**: (a) duplicate, file a follow-up issue to dedupe. This keeps the change focused on "postal codes lookup" without touching customer.

### 4.6 Which `CODPAIS` column?
The DDL has **two** char(3) country code columns:
- `CODPAIS char(3)` (mid-table)
- `CODPAIS3 char(3)` (end-of-table)

The user said "Only 5 columns to map: CODPOS, POB, PROV, PAIS, CODPAIS" — but only one `CODPAIS`. **Which one?**

In Wingest convention:
- `CODPAIS` is typically a numeric country ID padded to char(3) (legacy schema).
- `CODPAIS3` is the ISO alpha-3 code (`ESP`, `PRT`, etc.).

For a postal code lookup keyed by ISO alpha-3, **`CODPAIS3` is the right column**.

**Recommendation**: map `CODPAIS3` (with `@Column(name = "CODPAIS3")`). Confirm with user — this is a domain decision, not a technical one.

### 4.7 Use case naming — `buscar` vs `localizar` vs `obtener`
Existing customer use case: `sincronizarCliente` (Spanish imperative). Port method: `findByCode` (English). Repository Spring Data method: also English.

Three Spanish options:
- `locatePostalCode` — verb "look up", common in Spanish business apps. ✅ most natural.
- `localizarPostalCodeProjection` — verb "locate", less common.
- `obtenerPostalCodeProjection` — verb "obtain", neutral, used in some APIs.

**Recommendation**: `locatePostalCode`. Matches the verb "look up" semantic.

### 4.8 Test database strategy
Customer uses H2 `MODE=MSSQLServer` for its IT (see `customer/src/test/resources/application-test.yml`). That works because the customer entity uses ANSI-compatible columns (numeric, varchar, char, datetime). The `poblacio` table also uses char and varchar — should be H2-compatible.

**But** AGENTS.md §6.2 says: "MSSQL JDBC activation is deferred to the `wingest-customer-adapter` change (test profile swap to Testcontainers MSSQL)". So:
- For this change, follow customer precedent → H2 `MODE=MSSQLServer` for IT.
- Mention in the proposal that a future Testcontainers MSSQL swap is expected for ALL wingest adapters (consistency).

### 4.9 Module dependencies — what does `shared/pom.xml` need to add?
Currently `shared/pom.xml` declares:
- `spring-boot-starter-security`
- `spring-boot-starter-web`
- `junit-jupiter` (test)
- `assertj-core` (test)

To implement this change, `shared/pom.xml` needs to gain:
- `spring-boot-starter-data-jpa` (runtime — the JPA entity lives here)
- `h2` (test)
- Optionally `spring-boot-starter-validation` (if we use Bean Validation annotations; otherwise not needed)
- Possibly `spring-boot-data-jpa-test` and `spring-boot-jdbc-test` (test, mirroring customer)

`mssql-jdbc` is **not needed** in shared's pom — it's already declared in the parent's `<dependencyManagement>` and can be added by the deferred `WingestPostalCodeProjectionDataSourceConfig` change when it materialises.

**Question for the user**: confirm we're adding `spring-boot-starter-data-jpa` to shared/pom.xml. This is a precedent shift (§3 #2) but functionally necessary.

### 4.10 Production wiring — is the `@Bean` for `LocatePostalCodeUseCase` wired in shared/ or in app/?
Customer wires its `SyncCustomerUseCase` bean in `customer/infrastructure/config/CustomerConfiguration`. Mirroring that precedent, we'd wire `LocatePostalCodeUseCase` in `shared/infrastructure/config/SharedConfiguration.java`.

**Recommendation**: yes, in `shared/`. The wiring is small (one `@Bean` method).

---

## 5. Risks & Gotchas

1. **Phase 0 status contradiction.** README + AGENTS.md §2 say "Phase 0 — Bootstrap (operational structure, no business logic yet)". But the customer module is **already** past bootstrap — it has 17 commits of `feat(customer): CustomerEntity — ...`, the `SyncCustomerUseCase`, and the `CustomerController`. The README and AGENTS.md §2 are out of date. The "shipping postal codes" change will be the first business-logic footprint in `shared/`, but **not** the first business-logic footprint in the project overall. Flag this to the user — they may want to update the README/AGENTS.md as part of the proposal.

2. **MSSQL JDBC is not yet in use** (AGENTS.md §6.2). The customer IT runs on H2 `MODE=MSSQLServer`. Our IT runs on H2 too. This means `LIKE` semantics are H2's, not SQL Server's. For `LIKE` they're identical (ANSI). But for the country-code collation `Modern_Spanish_CI_AS` (case-insensitive) — H2's default collation in `MODE=MSSQLServer` should also be case-insensitive. **Verify before shipping the IT** — write a test that asserts `codpais = 'esp'` finds a row stored as `'ESP'`. If H2 differs, we have a CI-vs-prod divergence.

3. **`shared/infrastructure/external/` precedent shift.** Today `shared/infrastructure/` contains `http/`, `security/`, `util/`. Adding `external/` (with subpackages for ERP-specific adapters) may confuse future contributors: "which adapters belong in shared vs in business modules?" The clean answer is "shared/infrastructure/external/ is for **cross-module** ERPs that multiple business modules use" — but this convention is not documented anywhere. **Strongly recommend** an ADR-005 to formalise it, or to keep it implicit and let the package-info.java carry the convention (as ADR-004 §2.2 did for customer).

4. **Testcontainers / Docker dependency for CI.** Our IT uses H2, so this is NOT a blocker. If a future swap to Testcontainers MSSQL happens (per AGENTS.md §6.2), shared/ would gain a hard dependency on Docker being available in CI. **For this change, no Docker required.**

5. **`find by importance via RDD`** — the user's change context contains a malformed sentence: "*All `find by importance via RDD — there's an explicit decision to keep RDD under user switch control. No need to enable RDD in this session unless the user asks.*" This appears to be a copy-paste artifact from a template. I read it as: "no need to enable RDD in this session unless the user asks" — but the rest is incoherent. **Asking the user to clarify is more expensive than just ignoring it**, since the change context already provides the substantive spec. Will proceed under the assumption that "RDD" is irrelevant to this change and was a template artifact.

6. **Backward compatibility with customer's `CustomerEntity.codpos` / `pob` / `codpais`.** The customer entity already stores these fields per-customer (lines 219-233 of `CustomerEntity.java`). The postal lookup use case gives a way to *populate* `pob` and `codpais` from `codpos`. But sync customer code today doesn't call the postal lookup — those fields are filled directly by Datom. **When the future integration lands**, will Datom or the bridge be the source of truth for `pob` / `codpais`? Out of scope for this change, but worth flagging.

7. **The `PostalCodeProjection` entity's `CODPOS` PK has trailing spaces** (column is `char(10)`). When the adapter reads `CODPOS = '28001   '` from JDBC and uses it as a key, equality with a `PostalCode` argument `'28001'` may fail unless we trim. The `TrimmedStringConverter` handles read-time **directory trimming** (it returns a `String`), so JPA returns `'28001'`. But the use case argument (`PostalCode`) has its own compact constructor — does it accept `'28001 '`? **The PostalCode VO must trim internally** to be safe.

---

## 6. Cross-Cutting Dependencies

Postal code lookup is **cross-module by intent**: any module that has a country + postal code pair will want it.

| Consumer | Will call | When |
|---|---|---|
| `customer/application/usecase/SyncCustomerUseCaseImpl` | `locatePostalCode(country, postalCode)` to derive `city` for `CustomerAddress` | After RF-4 ships end-to-end (post `wingest-customer-adapter`) |
| `provider/application/usecase/SyncProviderUseCaseImpl` | Same | After RF-5 |
| `sales/application/usecase/SyncSalesDeliveryNoteUseCaseImpl` | Same — delivery notes carry ship-to | After RF-7 |
| `purchasing/application/usecase/SyncPurchaseDeliveryNoteUseCaseImpl` | Same | After RF-8 |
| `catalog/` | Less likely — products typically don't carry postal codes. Skip. | — |

**Net contract footprint**: 1 port (`ExternalPostalCodeQuery`), 1 use case (`LocatePostalCodeUseCase`), 1 error type (`PostalCodeError`). Stable for all four modules.

**Key consequence for `sdd-propose`**: even though the change ships in `shared/`, the proposal must explicitly call out the cross-module consumer pattern so the four downstream use cases know to wire the lookup bean.

---

## 7. Skill Resolution Feedback

- **Skill loaded**: `skills/clean-architecture/SKILL.md` (full file, 235 lines).
- **Skill registry useful?**: yes — the frontmatter trigger phrases ("port, adapter, layer, dependency direction, JPA entity in use case") matched the task perfectly and caused the skill to load on demand. The 8-point scoring rubric provided a concrete checklist that drove the layout in §2.
- **Skipped**: `tdd-strict`, `swagger-contracts` (both flagged `*(future)*` in AGENTS.md §8.1 — files do not exist).
- **Project anchors honoured**: AGENTS.md §2.1 golden rule, ADR-002 §5 dependency rules, ADR-004 §2.2 adapter convention, ADR-004 §2.6 removal of `infrastructure/persistence/`. All consulted before writing this artifact.

---

## 8. TDD Plan (test list, NOT yet written)

> One test per behaviour. Listed in dependency order (red first). Tests in Spanish Given/When/Then where they come from the SPEC, per AGENTS.md §3.

### 8.1 `PostalCodesEntityMappingIT` (H2 MODE=MSSQLServer, `@DataJpaTest`)

| # | Test | Behaviour |
|---|---|---|
| 1 | `contextBoots` | Spring context boots with shared H2 + JPA + the `PostalCodesEntity` discovered |
| 2 | `roundTrips5Columns` | Persist + retrieve the 5 mapped columns (CODPOS, POB, PROV, PAIS, CODPAIS3) |
| 3 | `charFieldsTrimmedViaConverter` | CODPOS (char(10)) is trimmed on read |
| 4 | `charFieldsTrimmedViaConverter` | CODPAIS3 (char(3)) is trimmed on read |
| 5 | `excludedColumnsAbsentFromGeneratedSQL` | TS, IDRECNO, uts do NOT appear in INSERT/UPDATE SQL |
| 6 | `primaryKeyIsCodpos` | `@Id` is on CODPOS; duplicate CODPOS throws on persist |
| 7 | `caseInsensitiveCountryMatch` | A row with CODPAIS3=`'ESP'` matches a query with `WHERE codpais3='esp'` |

### 8.2 `PostalCodesEntityMapperTest` (pure, no Spring)

| # | Test | Behaviour |
|---|---|---|
| 1 | `toDomain_mapsAll5Fields` | Entity → PostalCodeProjection record carries every field |
| 2 | `toDomain_trimsCodposChar` | Entity's `codpos="28001 "` (with trailing space) → PostalCodeProjection `codpos="28001"` |
| 3 | `toJpa_mapsAll5Fields` | PostalCodeProjection → Entity round-trips |
| 4 | `toJpa_wrapsCodpos` | PostalCodeProjection `codpos="28001"` → Entity `codpos="28001       "` (padded) — or trimmed if converter applied on write too (it is) |

### 8.3 `LocatePostalCodeUseCaseImplTest` (Mockito on port)

| # | Test | Behaviour |
|---|---|---|
| 1 | `happyPath_exactMatchFound_returnsOk` | Repo returns `Ok(Optional.of(entry))` for exact match → use case returns `Ok(entry)` (NOT cascaded) |
| 2 | `cascadesToPrefixMatch_whenExactMissing` | Repo returns `Ok(Optional.empty())` then `Ok(Optional.of(entry))` → use case returns `Ok(entry)` (two calls verified) |
| 3 | `cascadesToCountryOnly_whenPrefixMissing` | Repo returns `Ok(Optional.empty())` × 2 then `Ok(Optional.of(entry))` → use case returns `Ok(entry)` (three calls verified) |
| 4 | `returnsNotFound_whenAllThreeCascadesMiss` | Repo returns `Ok(Optional.empty())` × 3 → use case returns `Error(NotFound)` |
| 5 | `returnsValidationError_whenPostalCodeNull` | Argument null at boundary → use case returns `Error(ValidationError)` before calling repo (verifies zero port calls) |
| 6 | `propagatesTechnicalError_onFirstAttempt` | Repo returns `Error(TechnicalError)` → use case propagates without retrying cascade |
| 7 | `propagatesTechnicalError_onSecondAttempt` | Repo returns `Ok(empty)` then `Error(TechnicalError)` → propagates (does NOT cascade past the failure) |
| 8 | `countryCodeCaseInsensitive` | Pass `CountryIso3.of("esp")` → repo receives the call with normalised upper-case `"ESP"` (since column is `Modern_Spanish_CI_AS`) |

### 8.4 Fixtures

| File | Purpose |
|---|---|
| `PostalCodesEntityMother` | Build valid `PostalCodesEntity` with defaults + overrides |
| `application-test.yml` (in shared/src/test/resources/) | H2 MODE=MSSQLServer profile — same shape as customer's |

### 8.5 Test strategy summary

- **Unit tests**: Mockito on port. Test the cascading fallback in isolation. ~8 tests.
- **Mapper test**: pure Java, no Spring. ~4 tests.
- **Integration test**: `@DataJpaTest` + H2. Verify column mapping + the case-insensitive query. ~7 tests.
- **No `@SpringBootTest` smoke test needed** — the wiring is exercised by the customer module's downstream tests once they call this use case.

---

## 9. Ready for Proposal

**Yes** — pending answers to the open questions in §4 (especially §4.1 LIKE syntax, §4.2 alpha-3 country code, §4.6 which CODPAIS column, and §4.9 shared/pom.xml dependencies).

**Pre-proposal sanity checks the orchestrator should perform:**
- Re-confirm `JAVA_HOME` is set per AGENTS.md §6.1 (`/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home`).
- Confirm git branch state — the change should ship on a branch named for `wingest_postal_codes`.
- Update the README and AGENTS.md §2 to reflect that `shared/` is no longer "cross-cutting only" once this lands (or address the framing drift in §5 risk #1).

**Blockers** (one per item, must be resolved by user before `sdd-propose`):
1. Confirmation of `LIKE` syntax in §4.1.
2. Confirmation of which `CODPAIS` column in §4.6.
3. Confirmation of new `shared/pom.xml` dependencies in §4.9.
4. Confirmation that `shared/` is allowed to grow subpackages (§3 precedent shifts).

---

*End of exploration. No code produced. No file outside `openspec/wingest_postal_codes/` modified.*