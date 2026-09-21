# Proposal: `wingest_postal_codes` — Postal Code Lookup (PostalCodeProjectiones)

> **T-C9 — structural correction (2026-09-21)**: the postal-code lookup is
> **reference data**, not domain logic. The output type moved from
> `domain/valueobjects/PostalCodeProjection` to
> `infrastructure/projection/PostalCodeProjection`; the input `PostalCode`
> VO dropped in favour of a raw `String`; the port renamed to
> `ExternalPostalCodeQuery` and returns `Optional<PostalCodeProjection>`
> directly. AGENTS.md §2.1 received an exception clause; ADR-005 received a
> "Reference-data projections" section. **Behaviour is unchanged**. The
> original proposal narrative is preserved as the historical record; the
> T-C9 mapping wins where they conflict.

> Change: `wingest_postal_codes`
> Artifact store: **openspec** (file: `openspec/wingest_postal_codes/proposal.md`)
> Subsystem: `shared/` module — gains `application/`, `infrastructure/external/`
> TDD mode: ACTIVE (AGENTS.md §5). Tests are written before production code.

---

## 1. Intent (the WHY)

Customer, provider, sales-delivery-note and purchase-delivery-note creation all
need to populate the **city / province** fields from a **(country, postal code)**
pair. Spanish fiscal reporting and Datom's address validation rules require the
city and province to be looked up, not free-text-supplied.

The current External ERP (Wingest) does not expose a REST API — the lookup must
happen via JDBC against the MSSQL table `poblacio`. That table is **dirty**:
`CODPOS` is `char(10)`, and Wingest has historically stored the country letter
prefix in the same column (`15165`, `E15165`, `E-15165`), so a naive equality
match misses rows for the same physical postal code. This change adds a
**cascading-fallback lookup use case** that the four business modules will
inject (customer, provider, sales, purchasing).

**Strategic framing**: this is an **un parche** — a tactical patch to keep the
Wingest integration working while SQLpyme (the future ERP with a proper
postal-codes REST endpoint) is being rolled out. SQLpyme will replace this
implementation later. Therefore **all Wingest-specific ugliness** (char(10)
columns, the `E`-prefix fallback, substring LIKE, trim-on-read) **MUST live in
the adapter**, and **the domain + port + use case MUST be ERP-agnostic** — a
SQLpyme adapter implements the same port with no changes to the use case.

---

## 2. Capabilities (the CONTRACT with `sdd-spec`)

> Researched `openspec/` (no main specs exist yet) and `customer/` precedent.
> New capabilities → full spec per change; modified capabilities → delta spec.

### New Capabilities
- `postal-code-lookup`: ERP-agnostic cascading-fallback lookup that, given a country and a postal code, returns the population (city), province and country name. Lives in `shared/` because it is consumed by at least four business modules (customer, provider, sales, purchasing).

### Modified Capabilities
- None. This change does not modify any existing requirement or behavior.

---

## 3. Scope (the WHAT)

### 3.1 In Scope (concrete deliverables)

- `shared/pom.xml`: add `spring-boot-starter-data-jpa` (runtime) and `spring-boot-starter-test`, `spring-boot-data-jpa-test`, `spring-boot-jdbc-test`, `com.h2database:h2` (test).
- `shared/domain/valueobjects/PostalCode.java` — record VO with `compact constructor` validating length ∈ [1, 10] and trimming whitespace.
- `shared/domain/valueobjects/Country.java` — record VO `record Country(String value)` wrapping an alpha-3 ISO country code with validation (length = 3, alphanumeric, upper-case). New type — NOT a reuse of `CountryCode` (which is alpha-2 enum tied to fiscal validation) and NOT a reuse of `CodpaisNumerico` (which doesn't exist). The naming follows Spanish DDD vocabulary (`Country` = country), matching the convention used in `customer/domain/valueobjects/` (e.g., `IdentificationType`, `ResidenceType`).
- `shared/domain/valueobjects/PostalCodeProjection.java` — record VO `record PostalCodeProjection(PostalCode postalCode, String city, String province, Country country)`. Read-only projection of a postal-code row. Lives in `domain/valueobjects/`, not `domain/entities/`, because it has no invariants beyond `requireNonNull` and is not an aggregate root.
- `shared/application/ports/ExternalPostalCodeQuery.java` — port interface. Domain types only (per AGENTS.md §2.1 golden rule + clean-architecture skill §3). Signature: `Result<Optional<PostalCodeProjection>, PostalCodeError> findByCountryAndCode(Country country, PostalCode postalCode)`. The port returns `Optional` so the use case can drive the cascading fallback; framework `Error` is reserved for genuine infrastructure failures.
- `shared/application/usecase/PostalCodeError.java` — sealed `PostalCodeError permits NotFound, ValidationError, TechnicalError`. Mirrors `customer/application/usecase/ErrorSincronizacion`.
- `shared/application/usecase/LocatePostalCodeUseCase.java` — interface. Signature: `Result<PostalCodeProjection, PostalCodeError> execute(Country country, PostalCode postalCode)`.
- `shared/application/usecase/LocatePostalCodeUseCaseImpl.java` — Spring-free implementation that orchestrates the three-step cascading fallback (see §5 Approach). Translates repository `Optional.empty()` → next step; repository `Error(TechnicalError)` → propagate without retrying.
- `shared/infrastructure/external/wingest/converter/TrimmedStringConverter.java` — **DUPLICATE** of `customer/.../wingest/converter/TrimmedStringConverter.java` for now. Identical 30-line file. Follow-up refactor issue to dedupe.
- `shared/infrastructure/external/wingest/entity/PostalCodesEntity.java` — JPA mirror of the `poblacio` table (5 columns: `CODPOS`, `POB`, `PROV`, `PAIS`, `CODPAIS`). Per user decision 2026-09-21: **`CODPAIS` is the filter column** (NOT `CODPAIS3`). The entity uses `@Id` on `CODPOS` (natural PK) and `@Convert(TrimmedStringConverter.class)` on the three `char(N)` columns (`CODPOS`, `PAIS`, `CODPAIS`). Constructor sets safe defaults so the entity is valid out-of-the-box. Excludes `TS`, `IDRECNO`, `uts` (mirror customer entity precedent).
- `shared/infrastructure/external/wingest/repository/PostalCodesJpaRepository.java` — `JpaRepository<PostalCodesEntity, String>` for direct lookups. Used by adapter for **Step 1** (exact match) and **Step 2** (country-only fallback). Step 3 (prefix with `E`-variant) uses a custom `@Query`.
- `shared/infrastructure/external/wingest/repository/WingestPostCodeQueryAdapter.java` — `@Component` implementing `ExternalPostalCodeQuery`. Implements the cascading lookup by composing the Spring Data repository + a custom `@Query` for Step 2.
- `shared/infrastructure/external/wingest/mapper/PostalCodesEntityMapper.java` — pure `static toDomain(entity)` + `static toJpa(poblacion)` (the latter only needed if write is ever requested; for read-only lookups only `toDomain` is required).
- `shared/infrastructure/config/SharedConfiguration.java` — single `@Bean` method wiring `LocatePostalCodeUseCaseImpl`. Mirrors `customer/.../config/CustomerConfiguration.java`.
- Test files: `PostalCodeTest.java`, `CountryTest.java`, `PostalCodesEntityMapperTest.java`, `LocatePostalCodeUseCaseImplTest.java`, `PostalCodesEntityMappingIT.java`, `PostalCodesEntityMother.java`, `TrimmedStringConverterTest.java`, `SharedJpaTestConfiguration.java`, `shared/src/test/resources/application-test.yml` (H2 `MODE=MSSQLServer`).
- `openspec/wingest_postal_codes/proposal.md` — **THIS FILE**.

### 3.2 Out of Scope (explicit)

- **The actual consumer use cases** (`SyncCustomerUseCaseImpl`, `SyncProviderUseCaseImpl`, sales/purchasing delivery note sync) calling `locatePostalCode(...)`. Each of those is a separate change. This change ships the use case **without a caller** — the wiring is exercised by the downstream consumers when they call it.
- **Production DataSource wiring for Wingest** (`WingestPostalCodeProjectionDataSourceConfig` with `@ConditionalOnProperty(...)`, `WingestPostalCodeProjectionProperties`, `application-wingest.yml`). Deferred to the `wingest-postal-codes-adapter` change, mirroring the deferred `wingest-customer-adapter`. **The adapter is conditional on a property**; in this change we ship only the `*WingestAdapter` class with a default `@Component` (no `@ConditionalOnProperty`) so the unit and IT tests can wire it directly. The future change swaps `@Component` for `@ConditionalOnProperty(name = "erp.shared.postalCodes.adapter", havingValue = "wingest")` and adds the DataSource config.
- **SQLpyme adapter**. Separate change. Same port, same domain, completely different adapter implementation (REST client instead of JPA). The domain/port/use case skeleton shipped here is SQLpyme-ready.
- **Formas de pago (payment methods)**. The user mentioned them in strategic context. This change is postal codes only.
- **REST exposure**. No `@RestController`, no `@Tag`, no `@Operation` (none of the use case's consumers expose it via REST; it is purely an internal cross-module collaborator).
- **Refactor of customer's `TrimmedStringConverter`** to point at the new shared one. Filed as a follow-up issue; this change duplicates, does not move.
- **AGENTS.md / README update** for "shared is no longer cross-cutting-only". Flagged as a risk (§8) but not done in this change — out of scope per the launch prompt.
- **ADR-005 (cross-ERP lookup adapter convention)**. Recommended in §6 Adapter Swap Strategy but **NOT authored** by this change. The design phase decides whether to write it now or defer.

---

## 4. Architecture (the WHERE)

### 4.1 Package tree (concrete)

```
shared/
├── domain/
│   └── valueobjects/
│       ├── PostalCode.java          NEW  ← record VO, validates + trims
│       ├── Country.java                NEW  ← record VO, alpha-3 ISO 3166
│       ├── PostalCodeProjection.java           NEW  ← record VO, read-only projection
│       └── (existing VOs unchanged)
├── application/
│   ├── ports/
│   │   └── ExternalPostalCodeQuery.java NEW  ← interface, ERP-agnostic
│   ├── usecase/
│   │   ├── LocatePostalCodeUseCase.java        NEW  ← interface
│   │   ├── LocatePostalCodeUseCaseImpl.java    NEW  ← Spring-free cascade impl
│   │   ├── PostalCodeError.java               NEW  ← sealed NotFound/ValidationError/TechnicalError
│   │   └── (existing package-info unchanged)
│   └── (existing application/ package-info unchanged)
└── infrastructure/
    ├── config/
    │   └── SharedConfiguration.java  NEW  ← @Bean for LocatePostalCodeUseCase
    └── external/
        └── wingest/                            NEW subtree
            ├── converter/
            │   └── TrimmedStringConverter.java   NEW (duplicate of customer's)
            ├── entity/
            │   ├── PostalCodesEntity.java           NEW  ← @Entity, 5 cols
            │   └── package-info.java              NEW  ← adapter conventions
            ├── mapper/
            │   └── PostalCodesEntityMapper.java        NEW  ← static toDomain/toJpa
            └── repository/
                ├── PostalCodesJpaRepository.java    NEW  ← JpaRepository<Entity,String>
                └── WingestPostCodeQueryAdapter.java   NEW  ← implements ExternalPostalCodeQuery
```

### 4.2 Per-layer justification vs clean-architecture skill scoring (8/8 pass band)

| Diagnostic | Pass? | How |
|---|---|---|
| 1. `domain/` imports Spring/JPA | ✅ | `PostalCode`, `Country`, `PostalCodeProjection` are pure records with `requireNonNull` / `value.length()` validation. Zero framework imports. |
| 2. `application/` imports `infrastructure/` | ✅ | Use case imports `ExternalPostalCodeQuery` (port) and `domain/` types only. |
| 3. `@Entity` outside `infrastructure/` | ✅ | `PostalCodesEntity` lives under `infrastructure/external/wingest/entity/`. |
| 4. Use case returns JPA entity | ✅ | Returns `PostalCodeProjection` (record VO). The adapter maps `PostalCodesEntity → PostalCodeProjection` before returning from the port. |
| 5. `@Autowired` on field | ✅ | Constructor injection only (per AGENTS.md §3). |
| 6. Port declared in `infrastructure/` | ✅ | Port is `application/ports/ExternalPostalCodeQuery`; adapter is `infrastructure/external/wingest/repository/WingestPostCodeQueryAdapter`. |
| 7. `app/` contains business rules | ✅ | Unchanged. `app/` only wires beans (now it picks up the `LocatePostalCodeUseCase` bean from `shared/` automatically because `shared/` is a dependency of `app/`). |
| 8. Port/adapter references DTO from `application/dto/` | ✅ | No `dto/` package is created — the use case takes domain VOs as arguments and returns the domain `PostalCodeProjection`. No DTO in the contract. |

### 4.3 Deviation from customer precedent (named explicitly)

- **No `shared/domain/entities/` package.** PostalCodeProjection is a value object (record, no invariants beyond `requireNonNull`), not an aggregate root with behavior. Creating `entities/` would force `shared/` to take on aggregate-root concerns that don't exist.
- **No `shared/application/dto/` package.** The use case has no inbound DTO (the lookup is internal; called with domain VO arguments). If a future caller needs a DTO, one can be added later. Diagnostic 8 is preserved because no DTO exists at all.
- **Mapper lives under `infrastructure/external/wingest/mapper/`.** Customer's mapper is deferred to the `wingest-customer-adapter` change. We ship ours because PostalCodeProjection has only 5 columns and the deferred-mapper pattern would force the adapter to import the entity twice (once for `EntityManager.find`, once for mapping). The mapper is purely static + Spring-free + unit-testable without JPA — same shape as the customer's future mapper will be.
- **Sealed error type `PostalCodeError` lives in `application/usecase/`, not `application/ports/`.** ADR-002 §5.3 suggests errors live in `ports/`; the customer precedent puts them in `usecase/` (see `ErrorSincronizacion.java`). Consistency with customer wins over ADR-002 §5.3 for this change; ADR-002 should be revisited separately.

---

## 5. Approach (the HOW)

### 5.1 Cascading lookup algorithm

The use case `LocatePostalCodeUseCaseImpl` orchestrates three steps. Each step calls the adapter's `ExternalPostalCodeQuery.findByCountryAndCode(...)` with progressively broader criteria. The use case decides when to fall through to the next step; **the port receives the criteria as parameters, not as SQL fragments**. SQL details live in the adapter.

| Step | Repository call | What adapter does (SQL-level, in adapter only) | Use case behaviour on empty |
|---|---|---|---|
| **Step 1** | `findByCountryAndCodeExact(pais, codigo)` | `WHERE CODPAIS = :pais AND CODPOS = :codigo` (literal match) | If `Ok(Optional.empty())` → go to Step 2. If `Ok(Optional.of(entry))` → return `Ok(p)`. If `Error(TechnicalError)` → return `Error(TechnicalError)` immediately, do NOT cascade. |
| **Step 2** | `buscarPorCountryYPrefijo2Digitos(pais, codigo)` | Take first 2 chars of `codigo` (e.g., `28001 → "28"`), then `WHERE CODPAIS = :pais AND (CODPOS LIKE :prefijo + '%' OR CODPOS LIKE 'E' + :prefijo + '%')` (prefix match with `E`-prefix fallback) | If `Ok(Optional.empty())` → go to Step 3. If `Ok(Optional.of(entry))` → return `Ok(p)`. If `Error(TechnicalError)` → return immediately. |
| **Step 3** | `findByCountry(country)` | `WHERE CODPAIS = :pais` (any row for the country; first by natural order) | Return whatever the repo returns. If `Ok(Optional.empty())` → use case translates to `Error(NotFound)`. |

The port interface declares these three queries as **three separate methods**, NOT as a single method with cascading done in SQL. The cascading is **use-case-level behavior** (per AGENTS.md §2.1 golden rule: use case orchestrates; adapter translates).

**Early-return**: if `codigo == null` → use case returns `Error(ValidationError)` without calling the repository (verified via Mockito `never()` in unit test #5). The `Country` and `PostalCode` VOs guarantee non-null at construction time, so the early-return only fires when a caller explicitly passes `null` past the VO barrier — the validation is defensive.

**Country code normalization**: the `Country` VO compact constructor upper-cases the value (`value.toUpperCase()`). The use case never has to think about casing. The MSSQL `CODPAIS` column collation `Modern_Spanish_CI_AS` is case-insensitive in production; H2 `MODE=MSSQLServer` replicates this. Verified by integration test #7 (case-insensitive country match).

### 5.2 Adapter SQL — what the adapter does (for reference)

Step 1 (Spring Data derived query):
```java
Optional<PostalCodesEntity> findByCodpaisAndCodpos(CountryId codpais, String codpos);
```

Step 2 (custom `@Query`, prefix + E-prefix fallback):
```java
@Query("""
    SELECT p FROM PostalCodesEntity p
    WHERE p.codpais = :codpais
      AND (p.codpos LIKE :prefijo OR p.codpos LIKE CONCAT('E', :prefijo))
    ORDER BY p.codpos
    """)
List<PostalCodesEntity> findByCountryPrefijo(@Param("codpais") String codpais,
                                        @Param("prefijo") String prefijo);
```

Step 3 (Spring Data):
```java
List<PostalCodesEntity> findFirstByCodpaisOrderByCodpos(String codpais);
```

These queries are implementation details of the adapter; the use case never sees them. A future SQLpyme adapter implements the same port with REST calls.

### 5.3 TDD cycle (test-first, AGENTS.md §5)

For each new class, the cycle is RED → GREEN → REFACTOR:

1. **PostalCode unit test** (red): `new PostalCode(null)` throws; `new PostalCode("")` throws; `new PostalCode("28001  ")` returns `PostalCode("28001")` (trimmed); `new PostalCode("X".repeat(11))` throws. Then implement.
2. **Country unit test** (red): `new Country("ESP")` works; `new Country("esp")` returns `Country("ESP")` (upper-cased); `new Country("ES")` throws (not 3 chars); `new Country(null)` throws. Then implement.
3. **PostalCodesEntityMapper test** (red): record ↔ record exchange. Then implement.
4. **LocatePostalCodeUseCaseImpl test** (red): cascade scenarios + null arg + error propagation. ~8 tests. Then implement.
5. **TrimmedStringConverter test** (red, parallel to customer's): identical to `customer/.../converter/TrimmedStringConverterTest.java`. Then duplicate.
6. **PostalCodesEntityMappingIT** (red, H2 `MODE=MSSQLServer`): round-trip 5 columns + char trim + case-insensitive country + excluded columns absent. ~7 tests. Then implement the entity.
7. **PostalCodesEntityMother**: Object-Mother mirroring `CustomerEntityMother`.

### 5.4 Test fixtures

- Postal codes: `"28001"`, `"28013"`, `"15165"`, `"08001"`, `"12345"`.
- Country codes: `"ESP"`, `"PRT"`, `"FRA"`.
- Mixed casing: `"esp"`, `"EsP"` (verifies normalization in `Country` + collation in SQL).

---

## 6. Adapter Swap Strategy (new — explicit deliverable)

**This is the strategic differentiator from previous changes.** The port interface is the seam that lets us swap Wingest for SQLpyme without touching the use case or the domain.

### 6.1 The contract

`ExternalPostalCodeQuery.findByCountryAndCode(...)` (and the two fallback methods) speak **only in domain types**: `Country`, `PostalCode`, `PostalCodeProjection`, `PostalCodeError`. They never expose:

- SQL fragments (`LIKE`, `WHERE`, `Modern_Spanish_CI_AS`).
- Column names (`CODPOS`, `CODPAIS`).
- ERP-specific identifiers (`char(10)`, `E`-prefix, substring matching).
- Adapter technology (JPA, JDBC, REST, gRPC).

### 6.2 What changes per adapter

| Concern | Wingest adapter (this change) | Future SQLpyme adapter (separate change) |
|---|---|---|
| Storage technology | JPA / Hibernate + H2 IT | REST client (RestClient / WebClient) |
| Connection | `@Configuration` + `DataSource` + HikariCP + `mssql-jdbc` | `@Configuration` + base URL + auth + Resilience4j |
| Country code | Reads `CODPAIS` char(3) from SQL | Reads JSON `country` field from REST response |
| Postal code format | char(10) padded → trimmed | JSON string → validated |
| Cascade strategy | 3-step LIKE with `E`-prefix fallback | Single REST call (SQLpyme has a clean schema) |
| Errors | `HibernateException` → `PostalCodeError.Technical` | `RestClientException` → `PostalCodeError.Technical` |

### 6.3 Selection mechanism

This change ships the Wingest adapter as a plain `@Component`. The follow-up `wingest-postal-codes-adapter` change (parallel to the deferred `wingest-customer-adapter`) adds `@ConditionalOnProperty(name = "erp.shared.postalCodes.adapter", havingValue = "wingest")` and the production DataSource config.

**Wiring property (deferred):** `erp.shared.postalCodes.adapter: wingest | sqlpyme`. The same shape as ADR-004 §2.3 (`erp.customer.external.adapter`).

### 6.4 ADR recommendation

This change **proposes** that the design phase write or commission **ADR-005: Cross-ERP postal-code lookup adapter convention** — formalising the `shared/infrastructure/external/<erp>/` precedent for cross-module adapters (vs the per-module `customer/infrastructure/external/<erp>/` precedent from ADR-004). The ADR is NOT authored by this change.

---

## 7. Affected Areas (file inventory)

| Action | Path | Notes |
|---|---|---|
| **MODIFIED** | `shared/pom.xml` | Add `spring-boot-starter-data-jpa` (runtime); add `spring-boot-starter-test`, `spring-boot-data-jpa-test`, `spring-boot-jdbc-test`, `com.h2database:h2` (test). Mirror `customer/pom.xml`. |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/PostalCode.java` | Record VO. |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/Country.java` | Record VO. |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/PostalCodeProjection.java` | Record VO. |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/application/ports/ExternalPostalCodeQuery.java` | Port interface, 3 methods (exact, prefix-2-digit, country-only). |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/application/usecase/PostalCodeError.java` | Sealed type. |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/application/usecase/LocatePostalCodeUseCase.java` | Interface. |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/application/usecase/LocatePostalCodeUseCaseImpl.java` | Cascade orchestrator, Spring-free. |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/converter/TrimmedStringConverter.java` | Duplicate of customer's. |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/PostalCodesEntity.java` | `@Entity`, 5 columns. |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/package-info.java` | Adapter conventions (mirror customer's `package-info.java`). |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/mapper/PostalCodesEntityMapper.java` | Static mappers. |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/repository/PostalCodesJpaRepository.java` | Spring Data interface. |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/repository/WingestPostCodeQueryAdapter.java` | `@Component` implementing port. |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/infrastructure/config/SharedConfiguration.java` | `@Configuration` with `@Bean` for `LocatePostalCodeUseCase`. |
| **NEW** | `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/PostalCodeTest.java` | Unit test. |
| **NEW** | `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/CountryTest.java` | Unit test. |
| **NEW** | `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/converter/TrimmedStringConverterTest.java` | Unit test. |
| **NEW** | `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/PostalCodesEntityMother.java` | Object-Mother. |
| **NEW** | `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/PostalCodesEntityMappingIT.java` | `@DataJpaTest` H2. |
| **NEW** | `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/mapper/PostalCodesEntityMapperTest.java` | Unit test. |
| **NEW** | `shared/src/test/java/com/digalco/erp/shared/application/usecase/LocatePostalCodeUseCaseImplTest.java` | Mockito unit test, cascade scenarios. |
| **NEW** | `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/SharedJpaTestConfiguration.java` | Empty `@SpringBootConfiguration`. |
| **NEW** | `shared/src/test/resources/application-test.yml` | H2 `MODE=MSSQLServer` profile. |

**NOT MODIFIED**: `shared/src/main/java/com/digalco/erp/shared/result/Result.java` — reused as-is. `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/CountryCode.java` — explicitly NOT reused (alpha-2 fiscal enum, wrong abstraction for cross-ERP lookup).

---

## 8. Risks

| # | Risk | Likelihood | Mitigation |
|---|------|------------|------------|
| 1 | **Phase 0 status contradiction.** AGENTS.md §2 + §6.2 say "no business logic in shared yet" but this change adds it. The README also says Phase 0 = Bootstrap. | High | **Flag in proposal**, do NOT fix AGENTS.md / README in this change. The fix is a separate docs-touch PR. The user already accepted the precedent shift in the launch prompt. |
| 2 | **`CODPAIS` vs `CODPAIS3` column conflict.** The explore (`openspec/wingest_postal_codes/explore.md` §4.6) recommended `CODPAIS3` (alpha-3 ISO). The user's decision 2026-09-21 is to use `CODPAIS`. There may be confusion about what `CODPAIS` actually contains in the live Wingest DDL (the explore says it's a numeric ID padded to char(3); the user may mean alpha-3). | Medium | **Design phase verifies against the live DDL** before coding. If `CODPAIS` is in fact numeric, the adapter's column mapping changes (and the `Country` VO may need to accept numeric too, or we switch to `CODPAIS3`). Flagged as a concrete task in §9 Deliverables (T2.5). |
| 3 | **`CODPAIS = 'ES'` collation in H2 `MODE=MSSQLServer`.** H2's case-insensitive default may not replicate MSSQL `Modern_Spanish_CI_AS` exactly. | Medium | Integration test #7 asserts `codpais = 'esp'` matches a row stored as `'ESP'`. If H2 fails, switch adapter query to `UPPER(codpais) = UPPER(:pais)` (or use the `Country` VO's normalization + `codpais = :pais` literally). |
| 4 | **`char(10) / char(3)` padded values.** JPA must trim on read AND write. | Low | `TrimmedStringConverter` precedent in customer covers this. Mirrored 1:1. Integration test asserts trim on read. |
| 5 | **SQLpyme migration.** Design must NOT bake Wingest behavior into the port/use case. | High (strategic) | Port uses domain types only. Use case uses 3 separate port methods (not a single "search with these SQL fragments" method). SQLpyme adapter can implement the three methods as a single REST call + post-filter. Review §6 Adapter Swap Strategy at code review. |
| 6 | **Testcontainers / Docker dependency.** Current customer IT uses H2; AGENTS.md §6.2 says MSSQL Testcontainers is deferred. | Low | This change uses H2 only — no Docker needed in CI. Future adapter change may need Testcontainers MSSQL. |
| 7 | **Consumer changes not in scope.** When customer / provider / sales / purchasing call `locatePostalCode`, they may need to cache the result to avoid hammering the lookup per delivery-note line. | Medium | Out of scope here. Flagged as a follow-up change. The use case is read-only and idempotent, so caching can be added at the consumer side or via a `@Cacheable` decorator in a later change. |
| 8 | **Adapter precedence at startup.** The Wingest adapter ships as `@Component` (no `@ConditionalOnProperty`). If a future SQLpyme adapter is added without the conditional, both will be wired and Spring will fail with ambiguous bean. | Low | The follow-up `wingest-postal-codes-adapter` change swaps to `@ConditionalOnProperty`. The design phase of this change DOES NOT add the conditional (per §3.2 out of scope) but should document the precedence contract in a comment on the `@Component` annotation. |
| 9 | **No current caller.** Without `SyncCustomerUseCaseImpl` calling this use case, the wiring isn't end-to-end exercised. | Medium | The `@Bean` wiring is exercised by Spring context startup. The cascade logic is exercised by unit tests. The integration test exercises the adapter against H2. End-to-end coverage lands with the first consumer change (customer or provider). |
| 10 | **`shared/pom.xml` precedent shift.** Adding `spring-boot-starter-data-jpa` to shared crosses the ADR-002 §4.3 boundary ("shared depends on Spring Core minimum"). | High | Flagged. ADR-002 §4.3 may need a small revision (or an ADR-005) before this change. The user's launch-prompt decision accepts the shift; the design phase confirms the dependency versions are managed in the parent POM (AGENTS.md §1). |

---

## 9. Decisions baked in

| # | Decision | Value | Source |
|---|---|---|---|
| 1 | Search algorithm | Step 1: exact match `CODPAIS = :pais AND CODPOS = :codigo`. Step 2: prefix with 2 first chars + `E`-prefix fallback `CODPOS LIKE :p% OR CODPOS LIKE 'E' + :p%`. Step 3: country only `CODPAIS = :pais`. If `postalCode == null` → return `Error(ValidationError)` early. | User 2026-09-21 |
| 2 | Country column | `CODPAIS` (NOT `CODPAIS3`). Used in JPA mapping AND in SQL filters. | User 2026-09-21 |
| 3 | Module | `shared/` with new `application/{ports,usecase}/` and `infrastructure/external/wingest/{converter,entity,mapper,repository}/` sub-packages. | User 2026-09-21 |
| 4 | Strategic context | Wingest is a tactical patch. SQLpyme replaces later. Domain + port + use case MUST be ERP-agnostic; all Wingest-specific ugliness lives in the adapter. | User 2026-09-21 |
| 5 | Return type | `Result<PostalCodeProjection, PostalCodeError>` for the use case. `Result<Optional<PostalCodeProjection>, PostalCodeError>` for the port (the use case consumes `Optional.empty` to drive the cascade). | Orchestrator default (codebase consistency with `SyncCustomerUseCase`). |
| 6 | Use case name | `locatePostalCode` (Spanish imperative). Port method `findByCountryAndCode`. | Orchestrator default (matches `sincronizarCliente` precedent). |
| 7 | Country type | New `Country` VO (record). NOT a reuse of `CountryCode` (which is alpha-2 fiscal enum). NOT a reuse of `CodpaisNumerico` (doesn't exist). `Country` accepts alpha-3 ISO (3 chars, alphanumeric, auto-uppercased). | Orchestrator default + explore §4.2. |
| 8 | `TrimmedStringConverter` | Duplicate to `shared/.../wingest/converter/`. Follow-up refactor issue to dedupe with customer's copy. | Orchestrator default (explore §4.5). |
| 9 | Test strategy | H2 `MODE=MSSQLServer` for IT (mirror customer). No Testcontainers MSSQL in this change. | Orchestrator default + AGENTS.md §6.2. |
| 10 | Production wiring | NOT in this change (no `@ConditionalOnProperty`, no `application-wingest.yml`). Deferred to `wingest-postal-codes-adapter` follow-up. | Out of scope §3.2. |
| 11 | No REST exposure | No `@RestController`, no Swagger annotations. Use case is purely an internal cross-module collaborator. | §3.2 out of scope. |
| 12 | Port methods | Three methods (exact, prefix-2-digit, country-only). NOT one method with a SQL-fragment parameter. Cascading is use-case-level behavior. | §5.1 + §6.1 (strategic SQLpyme readiness). |

---

## 10. Rollback Plan

If this change ships and must be reverted:

1. **Revert the commits** (`git revert <merge-commit>`) — the change is isolated to `shared/` and `openspec/wingest_postal_codes/`.
2. **No DataSource changes** — production DataSource config is in the deferred follow-up, so reverting this change does not break a running app's connection to Wingest (because there is no production wiring yet).
3. **No downstream consumers** — no caller invokes `locatePostalCode` yet. Reverting is purely a code removal.
4. **Remove the dependency additions** to `shared/pom.xml`. Verify `./mvnw -pl shared compile` succeeds without `spring-boot-starter-data-jpa`.
5. **No migration needed** — no persistent state is touched; no DB schema changes.

Rollback cost: ~30 minutes (one revert + clean rebuild). Low blast radius.

---

## 11. Dependencies

- **External**: Wingest DDL for the `poblacio` table (columns `CODPOS char(10)`, `POB varchar`, `PROV varchar`, `PAIS varchar`, `CODPAIS char(3)`). The design phase MUST verify the column types against the actual DDL before coding.
- **Internal**: `customer/.../converter/TrimmedStringConverter` (precedent). `shared/.../result/Result` (reused). `shared/.../domain/exception/DomainException` (reused by VO compact constructors for invalid args).
- **Build**: `spring-boot-starter-data-jpa` (new in shared). H2 `MODE=MSSQLServer` (test scope).
- **Blockers**: none. The explore is complete. The user has resolved the major product decisions. Only the `CODPAIS` vs `CODPAIS3` ambiguity (Risk #2) remains — design phase resolves it against the live DDL.

---

## 12. Success Criteria

- [ ] `./mvnw -pl shared test` runs unit tests green: `PostalCodeTest`, `CountryTest`, `PostalCodesEntityMapperTest`, `TrimmedStringConverterTest`, `LocatePostalCodeUseCaseImplTest` (8+ scenarios covering cascade, null arg, error propagation, country case-insensitivity).
- [ ] `./mvnw -pl shared verify` runs the integration test `PostalCodesEntityMappingIT` green against H2 `MODE=MSSQLServer`, covering: column round-trip, char trim, country case-insensitive match, excluded columns absent.
- [ ] `./mvnw -pl app compile` (and any downstream module) succeeds — proves the new `@Bean` wiring doesn't break the app context.
- [ ] `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/` contains zero imports of `org.springframework.*` or `jakarta.persistence.*` (verified via `grep`).
- [ ] `shared/src/main/java/com/digalco/erp/shared/application/` contains zero imports of `com.digalco.erp.shared.infrastructure.*` (verified via `grep`).
- [ ] `ExternalPostalCodeQuery` interface declares **only domain types** in its signatures — no `String`, no `Long`, no JPA / Spring annotations (verified via `grep`).
- [ ] A SQLpyme-implementable adapter would not need to import anything from `infrastructure/external/wingest/` — verified by inspection of the `ExternalPostalCodeQuery` interface (`grep -r 'infrastructure.external' shared/src/main/java/com/digalco/erp/shared/application/` returns empty).
- [ ] Conventional commit message: `feat(shared): Wingest postal-code lookup with cascading fallback`.

---

## 13. Deliverables preview (for `sdd-tasks`)

> High-level task groups. NOT broken into actionable tasks with checks yet.

- **T1: `shared/pom.xml` dependencies** — add JPA + test deps. Verify parent BOM alignment (no hardcoded versions). ~5 LoC.
- **T2: Domain value objects** — `PostalCode`, `Country`, `PostalCodeProjection` records + their unit tests. RED-first. ~70 LoC production + ~120 LoC tests.
- **T3: Port + use case + cascade** — `ExternalPostalCodeQuery` interface (3 methods), `PostalCodeError`, `LocatePostalCodeUseCase`, `LocatePostalCodeUseCaseImpl` + unit tests. RED-first, 8+ scenarios. ~120 LoC production + ~250 LoC tests.
- **T4: JPA entity + converter + mapper** — `TrimmedStringConverter` (duplicate), `PostalCodesEntity` (5 columns), `PostalCodesEntityMapper`. Entity tests via `PostalCodesEntityMother` + `PostalCodesEntityMappingIT`. ~100 LoC production + ~250 LoC tests.
- **T5: Spring Data repo + adapter** — `PostalCodesJpaRepository` (Spring Data) + `WingestPostCodeQueryAdapter` (port impl). Adapter tests use Mockito on the Spring Data repo + SqlCapture for SQL-fragment assertions. ~80 LoC production + ~150 LoC tests.
- **T6: Test infrastructure** — `SharedJpaTestConfiguration`, `application-test.yml` in `shared/src/test/resources/`. ~30 LoC.
- **T7: Production wiring seam** — `SharedConfiguration.java` with `@Bean LocatePostalCodeUseCase(...)`. ~15 LoC.
- **T8: Docs touch-ups (optional / out-of-scope flag)** — follow-up issue to update AGENTS.md §2 + §6.2 + README. NOT in this change.
- **T9: ADR-005 recommendation** — design phase decides whether to author ADR-005 (cross-ERP lookup adapter convention). NOT in this change.

Total LoC estimate (production + tests, excluding `CustomerEntityMother` precedent file): **~1,170 LoC**.

---

## 14. Review Workload Forecast

Estimated authored changed lines (additions + deletions, excluding generated files, including test code):

| Group | Production LoC | Test LoC | Total |
|---|---|---|---|
| Domain VOs (T2) | ~70 | ~120 | ~190 |
| Port + use case (T3) | ~120 | ~250 | ~370 |
| JPA entity + mapper + converter (T4) | ~100 | ~250 | ~350 |
| Spring Data + adapter (T5) | ~80 | ~150 | ~230 |
| Test infra (T6) | ~30 | — | ~30 |
| Wiring (T7) | ~15 | — | ~15 |
| pom.xml + config (T1, T7) | ~20 | — | ~20 |
| **TOTAL** | **~435** | **~770** | **~1,205** |

This **exceeds** the 400-line PR review budget by a factor of ~3x. The change is large because (a) it spans 3 layers (domain, application, infrastructure), (b) it carries ~770 LoC of tests (TDD mode), and (c) it includes the precedent shifts (VOs, sealed error, mapper).

**Forecast: `high` — recommend chained PR slices.**

Suggested chained slices (the design phase should refine):

1. **Slice 1 — Domain + port skeleton** (T2 + T3 port only, no use case impl). ~120 LoC production + ~80 LoC tests. Self-contained; can be reviewed in isolation. Adds no Spring deps.
2. **Slice 2 — Use case + cascade impl** (T3 impl + unit tests). ~50 LoC production + ~250 LoC tests. Depends on Slice 1.
3. **Slice 3 — Adapter (entity + converter + mapper + Spring Data + adapter impl)** (T4 + T5 + T6). Adds `spring-boot-starter-data-jpa` to `shared/pom.xml`. ~210 LoC production + ~400 LoC tests. Depends on Slice 1 (the port).
4. **Slice 4 — Wiring + docs touch-ups** (T7 + T8). Depends on Slice 2 + Slice 3. ~35 LoC.

The orchestrator applies the delivery strategy `ask-on-risk` to these slices — each slice is its own PR.

**Chained PRs recommended: Yes.**
**400-line budget risk: High** (the unified change is ~1,200 LoC; per-slice average is ~300 LoC, under the budget).
**Decision needed before apply: Yes** — user must confirm (a) the chained-PR slicing, (b) the `CODPAIS` vs `CODPAIS3` ambiguity (Risk #2) is acceptable to defer to design phase, (c) the precedent shifts in §3.1 are confirmed.

---

*End of proposal. No code produced. No file outside `openspec/wingest_postal_codes/proposal.md` modified.*
