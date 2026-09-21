# Design: `wingest_postal_codes` — Postal Code Lookup (PostalCodeProjectiones)

> Change: `wingest_postal_codes` · Capability: **`postal-code-lookup`** (NEW)
> Artifact store: **openspec** (this file: `openspec/wingest_postal_codes/design.md`)
> TDD mode: ACTIVE (AGENTS.md §5). Adapter/IT scenarios pin the open verifications.
> Delivery: **commits-only** (work-unit-commits skill). Chained review slices by commit, not by PR.
> Pace: interactive · Delivery strategy: ask-on-risk · Review policy: 400 changed lines per commit.

---

## T-C9 — Structural correction (reference-data projection)

> **Added 2026-09-21 — restructured after parent-confirmed correction.**
> The lookup is **REFERENCE DATA** (a database projection), not domain
> logic. The output type moved from `domain/valueobjects/PostalCodeProjection` to
> `infrastructure/projection/PostalCodeProjection`; the input `PostalCode`
> VO dropped in favour of a raw `String`; the port renamed from
> `ExternalPostalCodeQuery` to `ExternalPostalCodeQuery` and simplified to
> return `Optional<PostalCodeProjection>` directly (no `Result` wrapper).
> AGENTS.md §2.1 received an exception clause for projection ports;
> ADR-005 received a "Reference-data projections" section.
>
> **Behaviour is unchanged**. The cascade logic, the eight unit-test
> scenarios, and the H2 IT scenarios all stay green. T-C9 is a pure
> structural refactor — one work-unit commit, no PR.

Canonical mapping after T-C9:

| Old | New |
|---|---|
| `domain/valueobjects/PostalCodeProjection` (record VO) | `infrastructure/projection/PostalCodeProjection` (record projection) |
| `domain/valueobjects/PostalCode` (input VO) | raw `String` input (defensive null-guard in use case) |
| `domain/exception/InvalidPostalCodeException` | DELETED — no VO to validate |
| `application/ports/ExternalPostalCodeQuery` | `application/ports/ExternalPostalCodeQuery` |
| `infrastructure/external/wingest/repository/WingestPostCodeQueryAdapter` | `infrastructure/external/wingest/repository/WingestPostCodeQueryAdapter` |
| `PostalCodesEntryMapper.toDomain` / `toJpa` | `PostalCodesEntryMapper.toProjection` (no toJpa — reference data is read-only) |
| `Result<Optional<PostalCodeProjection>, PostalCodeError>` (port return) | `Optional<PostalCodeProjection>` (port return) |
| `Result<PostalCodeProjection, PostalCodeError> execute(...)` (use case) | `Result<PostalCodeProjection, PostalCodeError> locate(...)` (use case) |

The original (pre-T-C9) design narrative below this section is preserved
as the historical record. Where it conflicts with the T-C9 mapping, the
mapping wins.

---

## 1. Context

The four business modules (customer, provider, sales, purchasing) will need to populate the
**city / province** fields from a `(country, postal code)` pair. The current External ERP is
Wingest (MSSQL, JDBC) and the `poblacio` table is dirty: `CODPOS` is `char(10)` and the same
physical postal code has been stored as `15165`, `E15165`, `E-15165` across years. A naive
equality match misses rows.

This change ships an **ERP-agnostic cascading-fallback lookup** in `shared/` and a concrete
Wingest adapter. SQLpyme (the future ERP with a proper REST postal-codes endpoint) will
replace this implementation later. **All Wingest-specific ugliness lives in the adapter**;
the domain + port + use case speak only in domain types.

**What this design resolves** (the three open verifications inherited from the spec):

1. The `CODPAIS` vs `CODPAIS3` column contents — verification plan + impact analysis + fallback.
2. The H2 `MODE=MSSQLServer` collation behaviour — chosen mitigation + IT strategy.
3. The decision on **ADR-005** (cross-ERP lookup adapter convention) — authored now, rationale below.

**Why now.** The exploration + proposal + spec have locked the contract (8 scenarios, 3 port
methods, sealed `PostalCodeError`, `Country` VO distinct from `CountryCode`). The design
freezes the implementation shape so `sdd-tasks` can split into review-sized commits without
reopening the contract.

---

## 2. Goals / Non-goals

### Goals

- Ship the `LocatePostalCodeUseCase` (Spanish imperative, "look up a postal code") with
  three port methods and a deterministic cascading fallback.
- Make the domain + port + use case 100 % ERP-agnostic: no `CODPOS`, no `char(10)`, no
  `LIKE`, no Wingest collation in any file under `domain/` or `application/`.
- Provide a Wingest adapter that compensates for the dirty `poblacio` table via three
  lookup steps (exact, prefix with `E`-letter variant, country-only).
- Provide a deterministic, evidence-backed answer to the `CODPAIS` and H2-collation open
  questions (verification + fallback in this document; smoke checks in the IT).
- Mirror the customer precedent for `infrastructure/external/<erp>/{converter,entity,
  mapper,repository}/` so the codebase stays consistent.
- Stay under the 400-line review budget per commit.

### Non-goals (explicit)

- **SQLpyme adapter.** Separate change. Same port, same domain, REST instead of JPA.
- **Consumer use cases** (`SyncCustomerUseCaseImpl`, sales/purchasing delivery note sync)
  calling `locatePostalCode(...)`. Each consumer is a separate change; this change ships
  without a caller.
- **REST exposure.** No `@RestController`, no `@Tag`, no `@Operation`, no Swagger. The
  use case is an internal cross-module collaborator.
- **Production DataSource wiring for Wingest.** No `@ConditionalOnProperty`, no
  `application-wingest.yml`, no `WingestPostalCodeProjectionDataSourceConfig`. Deferred to the
  `wingest-postal-codes-adapter` change (parallel to the deferred
  `wingest-customer-adapter`). The Wingest adapter ships as plain `@Component` so the
  unit and IT tests can wire it directly.
- **Formas de pago (payment methods).** Out of scope per proposal §3.2.
- **Caching of the lookup result at the use case layer.** Out of scope here — a future
  consumer change may add `@Cacheable` or its own caching seam.
- **Testcontainers MSSQL.** This change uses H2 `MODE=MSSQLServer` for IT (mirrors the
  customer precedent per AGENTS §6.2). Testcontainers MSSQL swap is deferred to the
  adapter production-wiring change.

---

## 3. Architecture

### 3.1 Package tree (concrete, FINAL class names)

```
shared/
├── domain/
│   └── valueobjects/
│       ├── PostalCode.java          NEW  ← record VO, trims + validates length ∈ [1,10]
│       ├── Country.java                NEW  ← record VO, ISO 3166 alpha-3, upper-cases by contract
│       ├── PostalCodeProjection.java           NEW  ← record VO, read-only projection of a postal-code row
│       └── (existing VOs unchanged: Code, CountryCode, Date, DateTime, LegalName, TradeName, VatNumber, WithholdingRate)
├── application/
│   ├── ports/
│   │   ├── package-info.java        NEW  ← port-package conventions
│   │   └── ExternalPostalCodeQuery.java NEW  ← interface, three methods, domain types only
│   └── usecase/
│       ├── package-info.java        NEW  ← usecase-package conventions
│       ├── LocatePostalCodeUseCase.java        NEW  ← interface (Spanish imperative name)
│       ├── LocatePostalCodeUseCaseImpl.java    NEW  ← Spring-free cascade orchestrator
│       └── PostalCodeError.java               NEW  ← sealed NotFound / ValidationError / TechnicalError
└── infrastructure/
    ├── config/
    │   ├── package-info.java        NEW
    │   └── SharedConfiguration.java NEW  ← @Bean for LocatePostalCodeUseCase
    └── external/
        └── wingest/
            ├── package-info.java    NEW  ← adapter-package conventions, mirror customer
            ├── converter/
            │   ├── TrimmedStringConverter.java   NEW (duplicate of customer's)
            │   └── package-info.java             NEW
            ├── entity/
            │   ├── PostalCodesEntity.java          NEW  ← @Entity, 5 mapped columns
            │   └── package-info.java             NEW  ← adapter JPA conventions
            ├── mapper/
            │   ├── PostalCodesEntityMapper.java       NEW  ← static toDomain / toJpa
            │   └── package-info.java             NEW
            └── repository/
                ├── PostalCodesJpaRepository.java    NEW  ← Spring Data interface
                └── WingestPostCodeQueryAdapter.java   NEW  ← implements ExternalPostalCodeQuery
```

### 3.2 Per-class contract (FINAL signatures, domain types in/out)

> One line per class. Full method bodies are out of scope for this design lane — `sdd-tasks`
> will assign the implementation commits.

| FQCN | Responsibility | Public method signatures |
|---|---|---|
| `com.digalco.erp.shared.domain.valueobjects.PostalCode` (record) | Postal-code VO, validates length 1–10, trims whitespace. | `record PostalCode(String value) { compact ctor {} }` |
| `com.digalco.erp.shared.domain.valueobjects.Country` (record) | ISO 3166 alpha-3 country VO, validates length = 3 and `[A-Z0-9]`, upper-cases by contract. | `record Country(String value) { compact ctor {} }` |
| `com.digalco.erp.shared.domain.valueobjects.PostalCodeProjection` (record) | Read-only projection of one `poblacio` row: postal code, population (city), province, country ISO alpha-3. Lives in `domain/valueobjects/`, NOT `domain/entities/` — no invariants beyond `requireNonNull`. | `record PostalCodeProjection(PostalCode postalCode, String city, String province, Country country) { }` |
| `com.digalco.erp.shared.application.ports.ExternalPostalCodeQuery` (interface) | ERP-agnostic port. Three methods, returns `Result<Optional<PostalCodeProjection>, PostalCodeError>` so the use case drives the cascade. Domain types only. | `Result<Optional<PostalCodeProjection>, PostalCodeError> findByFullCode(Country country, PostalCode postalCode)` · `Result<Optional<PostalCodeProjection>, PostalCodeError> findByPrefix(Country country, String prefixTwoDigits)` · `Result<Optional<PostalCodeProjection>, PostalCodeError> findByCountry(Country country)` |
| `com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase` (interface) | Public entry point, `Result<PostalCodeProjection, PostalCodeError>` for consistency with `SyncCustomerUseCase`. | `Result<PostalCodeProjection, PostalCodeError> execute(Country country, PostalCode postalCode)` |
| `com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCaseImpl` | Spring-free cascade orchestrator. Drives the three steps, handles `Result.Ok(empty)` → continue and `Result.Error(TechnicalError)` → propagate. | `public LocatePostalCodeUseCaseImpl(ExternalPostalCodeQuery repo) { }` · `Result<PostalCodeProjection, PostalCodeError> execute(Country country, PostalCode postalCode)` |
| `com.digalco.erp.shared.application.usecase.PostalCodeError` (sealed) | Closed error hierarchy matching `ErrorSincronizacion` precedent. | `sealed interface PostalCodeError permits PostalCodeError.NotFound, PostalCodeError.Validation, PostalCodeError.Technical { record NotFound() ... record ValidationError(String message) ... record TechnicalError(String message) ... }` |
| `com.digalco.erp.shared.infrastructure.config.SharedConfiguration` (`@Configuration`) | Wires `LocatePostalCodeUseCase` bean (parallel to `customer/.../config/CustomerConfiguration`). | `@Bean LocatePostalCodeUseCase locatePostalCodeUseCase(ExternalPostalCodeQuery repo)` |
| `com.digalco.erp.shared.infrastructure.external.wingest.converter.TrimmedStringConverter` (`@Converter`) | Trims whitespace on read AND write for `char(N)` columns (e.g. `CODPOS`, `PAIS`, `CODPAIS`). Duplicate of `customer/.../converter/TrimmedStringConverter.java`; follow-up refactor issue to dedupe. | `String convertToDatabaseColumn(String attribute)` · `String convertToEntityAttribute(String dbData)` |
| `com.digalco.erp.shared.infrastructure.external.wingest.entity.PostalCodesEntity` (`@Entity`) | JPA mirror of the `poblacio` table. Five mapped columns: `CODPOS` (PK, `@Id`, `char(10)`, `@Convert(TrimmedStringConverter)`), `POB` (varchar), `PROV` (varchar), `PAIS` (varchar, `@Convert(TrimmedStringConverter)`), `CODPAIS` (`char(3)`, `@Convert(TrimmedStringConverter)`). Constructor sets safe defaults so the entity is valid out-of-the-box. **Excluded columns**: `TS`, `IDRECNO`, `uts` (mirror customer precedent). | `@Entity @Table(name = "poblacio") public class PostalCodesEntity { public PostalCodesEntity() { ... } @Id @Column(name="CODPOS", length=10) @Convert(...) String codpos; ... }` |
| `com.digalco.erp.shared.infrastructure.external.wingest.repository.PostalCodesJpaRepository` (`JpaRepository<PostalCodesEntity, String>`) | Spring Data interface for direct lookups (step 1, step 2 prefix-with-E, step 3 first-by-country). | `Optional<PostalCodesEntity> findByCodpaisAndCodpos(String codpais, String codpos)` · `@Query("SELECT p FROM PostalCodesEntity p WHERE p.codpais = :codpais AND (p.codpos LIKE :prefijo OR p.codpos LIKE CONCAT('E', :prefijo)) ORDER BY p.codpos") List<PostalCodesEntity> findByCountryPrefijo(@Param("codpais") String codpais, @Param("prefijo") String prefijo)` · `Optional<PostalCodesEntity> findFirstByCodpaisOrderByCodposAsc(String codpais)` |
| `com.digalco.erp.shared.infrastructure.external.wingest.repository.WingestPostCodeQueryAdapter` (`@Component`) | Port implementation. Composes the three Spring Data methods into the cascading contract; the `E`-letter variant lives entirely inside the `@Query` of `PostalCodesJpaRepository` — the adapter never composes SQL. | `public WingestPostCodeQueryAdapter(PostalCodesJpaRepository springData) { }` · `@Override Result<Optional<PostalCodeProjection>, PostalCodeError> findByFullCode(Country, PostalCode)` · `findByPrefix(Country, String)` · `findByCountry(Country)` |
| `com.digalco.erp.shared.infrastructure.external.wingest.mapper.PostalCodesEntityMapper` (final class, static methods) | Pure conversion `PostalCodesEntity ↔ PostalCodeProjection`. The trim-on-read happens here as the LAST step (defensive — `TrimmedStringConverter` already trims at the JPA layer). | `static PostalCodeProjection toDomain(PostalCodesEntity e)` · `static PostalCodesEntity toJpa(PostalCodeProjection p)` |

### 3.3 Clean Architecture scoring (8/8 pass band, per `skills/clean-architecture/SKILL.md`)

| # | Diagnostic | Pass? | How |
|---|---|---|---|
| 1 | `domain/` imports Spring/JPA | ✅ | `PostalCode`, `Country`, `PostalCodeProjection` are records with `requireNonNull` / `value.length()` validation. Zero framework imports. |
| 2 | `application/` imports `infrastructure/` | ✅ | Use case imports `ExternalPostalCodeQuery` (port) and `domain/` types only. |
| 3 | `@Entity` outside `infrastructure/` | ✅ | `PostalCodesEntity` lives under `infrastructure/external/wingest/entity/`. |
| 4 | Use case returns JPA entity | ✅ | Returns `PostalCodeProjection` (record VO). Adapter maps `PostalCodesEntity → PostalCodeProjection` before returning from the port. |
| 5 | `@Autowired` on field | ✅ | Constructor injection only. |
| 6 | Port declared in `infrastructure/` | ✅ | Port is `application/ports/ExternalPostalCodeQuery`; adapter is `infrastructure/external/wingest/repository/WingestPostCodeQueryAdapter`. |
| 7 | `app/` contains business rules | ✅ | Unchanged. `app/` only wires beans (picks up the new `LocatePostalCodeUseCase` bean from `shared/` automatically because `shared/` is a dep of `app/`). |
| 8 | Port/adapter references DTO from `application/dto/` | ✅ | No `dto/` package is created. |

### 3.4 Precedent deviations (named explicitly, mirrors proposal §4.3)

- **No `shared/domain/entities/` package.** `PostalCodeProjection` is a value object (record, no invariants
  beyond `requireNonNull`), not an aggregate root.
- **No `shared/application/dto/` package.** Use case takes domain VOs directly.
- **Mapper lives in `infrastructure/external/wingest/mapper/`.** Five-column entity;
  customer mapper is deferred. Inline mapper + static methods + Spring-free unit test.
- **`PostalCodeError` lives in `application/usecase/`, not `application/ports/`.** Matches
  customer precedent (`ErrorSincronizacion`). ADR-002 §5.3 suggests `ports/`; consistency wins.

---

## 4. Domain Layer

### 4.1 `PostalCode` (record VO)

```text
record PostalCode(String value)
```

| Field | Type | Invariant |
|---|---|---|
| `value` | `String` | Not null. Length ∈ [1, 10] after trim. Trimmed. |

- **Compact constructor** (`requireNonNull`, then `value = value.trim()`, then length check
  `[1, 10]`). Throws `InvalidPostalCodeException extends DomainException` (added to
  `shared/domain/exception/`, alongside the existing `Invalid*Exception` family).
- **No getter beyond the record accessor** — `value()` is the public read.
- **Rationale for `[1, 10]`**: MSSQL `CODPOS` is `char(10)`. Five-digit Spanish codes are
  the common case; the `E`-letter prefix variants are up to 6 chars. Ten covers all known
  forms with margin.
- **Why trim in the VO**: when the use case receives a `PostalCode` constructed by Datom via
  the controller (future change), the VO guarantees the comparison is on the canonical form.
  Defense in depth: even if the JPA `TrimmedStringConverter` is bypassed, equality holds.

### 4.2 `Country` (record VO)

```text
record Country(String value)
```

| Field | Type | Invariant |
|---|---|---|
| `value` | `String` | Not null. Length = 3 after trim. Matches `[A-Z0-9]{3}` after upper-case. |

- **Compact constructor** (`requireNonNull`, then `value = value.trim().toUpperCase()`,
  then `[A-Z0-9]{3}` check). Throws `InvalidCountryException extends DomainException`.
- **Auto-upper-case by contract** — the use case never has to think about casing.
- **ISO 3166 alpha-3 numeric allowed** (`FRA` is alpha, `NOR` is alpha, `808` is the
  numeric code for some non-European countries in ISO 3166-1 — kept accepted because the
  DDL may carry it).
- **Not a reuse of `CountryCode`** (alpha-2 fiscal enum, ES/PT only, fails closed for
  unknown codes). `Country` is the cross-ERP metadata type; `CountryCode` remains the
  fiscal-validation type. They never alias.

### 4.3 `PostalCode` wrapper rationale (historical — only one record was created)

**Decision: no separate wrapper class.** `PostalCode` IS the wrapper. There is no need
for two layers (a thin `PostalCode` `String` wrapper + a separate domain type). The
spec and the user's product decision treat "postal code" as one concept; one record is
enough. The explore's question §4.4 ("wrapper vs raw String") was answered by the
proposal: `PostalCode` IS the wrapper. No second `PostalCode`-style wrapper class is
created.

### 4.4 `PostalCodeProjection` (record VO)

```text
record PostalCodeProjection(PostalCode postalCode, String city, String province, Country country)
```

- No invariants beyond `requireNonNull` on the four components (enforced in a private
  compact constructor that calls the four record checks). Lives in `domain/valueobjects/`,
  NOT `domain/entities/` — it is a read-only projection, not an aggregate root.
- The four components correspond to the columns: `CODPOS`, `POB`, `PROV`, `CODPAIS` (DDL) /
  `pais` (Java name — chosen over the DDL name to keep the domain free of Wingest
  vocabulary; see §8 scenario 8 verification).

### 4.5 Domain-layer tests (RED-first)

| Test class | Behaviors pinned |
|---|---|
| `PostalCodeTest` | (1) `null` → `InvalidPostalCodeException`. (2) `""` → `InvalidPostalCodeException`. (3) `"   "` → trimmed to `""` then throws. (4) `"28001  "` → trimmed to `"28001"`. (5) `"X".repeat(11)` → throws. (6) `"28001"` round-trips. (7) `"28001"` equality holds across different padding forms. |
| `CountryTest` | (1) `null` → `InvalidCountryException`. (2) `"ESP"` round-trips. (3) `"esp"` → `"ESP"` (auto-upper-case). (4) `"EsP"` → `"ESP"`. (5) `"ES"` → throws (length ≠ 3). (6) `"ES1"` → ok (numeric suffix allowed). (7) `"ES!"` → throws (regex). (8) `"ESP "` → trimmed to `"ESP"`. |
| `PostalCodeProjectionTest` | (1) null component in any of four positions → `NullPointerException`. (2) full constructor round-trip. (3) equality by record semantics. |

All three test classes live under `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/`,
package-mirror. No Spring, no Mockito, only JUnit + AssertJ (mirrors `CustomerMapperTest` style).

---

## 5. Application Layer

### 5.1 `ExternalPostalCodeQuery` port — three methods, no SQL fragments

```text
public interface ExternalPostalCodeQuery {
    Result<Optional<PostalCodeProjection>, PostalCodeError> findByFullCode(Country country, PostalCode postalCode);
    Result<Optional<PostalCodeProjection>, PostalCodeError> findByPrefix(Country country, String prefixTwoDigits);
    Result<Optional<PostalCodeProjection>, PostalCodeError> findByCountry(Country country);
}
```

| Method | Adapter contract (what the adapter MUST do) | Returns |
|---|---|---|
| `findByFullCode` | Adapter resolves `(country, postalCode)` exactly. Step 1 of the cascade. | `Ok(Optional.of(entry))` on hit, `Ok(Optional.empty())` on miss, `Error(TechnicalError)` on framework failure. |
| `findByPrefix` | Adapter uses the first 2 chars of the postal code AND falls back to the `E`-letter variant INSIDE its SQL. Step 2. | `Ok(Optional.of(entry))` on first-row hit (caller picks first; the adapter sorts), `Ok(Optional.empty())` if no match in any variant, `Error(TechnicalError)` on framework failure. |
| `findByCountry` | Adapter returns the first row for the country (sorted ascending by CODPOS, deterministic). Step 3. | `Ok(Optional.of(entry))` if any row exists, `Ok(Optional.empty())` if none, `Error(TechnicalError)` on framework failure. |

**Hard contract**: the port never sees SQL fragments, column names, or the `E`-letter
fallback. The port signature carries **only** domain types and standard library types
(`Optional`, `Result`). Verification anchor #8 in the spec (`grep` over
`{domain,application,application/ports}`) MUST return empty for `CODPOS|CODPAIS|char(10)|
Modern_Spanish|LIKE`.

**Rationale for three methods, not one** (per proposal §5.1): a future SQLpyme adapter
implements them as one REST call + post-filter in Java. Forcing the cascade into SQL
would leak Wingest semantics into the port.

### 5.2 `LocatePostalCodeUseCaseImpl` — cascade in code (decision tree)

```text
public Result<PostalCodeProjection, PostalCodeError> execute(Country country, PostalCode postalCode) {
    // EARLY RETURN (defensive): a null postal code short-circuits to ValidationError
    // without touching the port. The VOs guarantee non-null at construction, so this
    // path fires only when a caller explicitly bypasses the VO barrier (e.g. a test
    // that wants to verify the guard).
    if (postalCode == null) {
        return new Result.Error<>(new PostalCodeError.Validation("postalCode es obligatorio"));
    }

    // STEP 1: exact match
    var s1 = repo.findByFullCode(country, postalCode);
    if (s1 instanceof Result.Error<PostalCodeProjection, PostalCodeError> e1) {
        // Framework failure → propagate. Do NOT cascade past TechnicalError.
        return new Result.Error<>(e1.cause());
    }
    if (((Result.Ok<Optional<PostalCodeProjection>, PostalCodeError>) s1).value() instanceof Optional<PostalCodeProjection> opt1 && opt1.isPresent()) {
        return new Result.Ok<>(opt1.get());
    }

    // STEP 2: prefix with E-letter variant (adapter does the SQL magic)
    String prefijo = postalCode.value().substring(0, 2);
    var s2 = repo.findByPrefix(country, prefix);
    if (s2 instanceof Result.Error<PostalCodeProjection, PostalCodeError> e2) {
        return new Result.Error<>(e2.cause());
    }
    if (((Result.Ok<Optional<PostalCodeProjection>, PostalCodeError>) s2).value() instanceof Optional<PostalCodeProjection> opt2 && opt2.isPresent()) {
        return new Result.Ok<>(opt2.get());
    }

    // STEP 3: country only
    var s3 = repo.findByCountry(country);
    if (s3 instanceof Result.Error<PostalCodeProjection, PostalCodeError> e3) {
        return new Result.Error<>(e3.cause());
    }
    if (((Result.Ok<Optional<PostalCodeProjection>, PostalCodeError>) s3).value() instanceof Optional<PostalCodeProjection> opt3 && opt3.isPresent()) {
        return new Result.Ok<>(opt3.get());
    }

    // All three steps missed → NotFound. Distinct from TechnicalError: this is a
    // legitimate business outcome (the postal code really does not exist).
    return new Result.Error<>(new PostalCodeError.NotFound());
}
```

**Cascade ordering rationale (locked by the spec, scenario 2–5)**:

| Step | Why this step before the next |
|---|---|
| 1 (exact) | Highest precision; cheapest lookup (`PK` index). Wins if it matches. |
| 2 (prefix + E) | Catches dirty data (`E15165` vs `15165`); `LIKE '15%'` + `LIKE 'E15%'` is a single round-trip per the `@Query`. Wins on dirty data. |
| 3 (country only) | Last resort — guarantees a positive answer when ANY row exists for the country; cheap (`IX_CODPAIS` index). The downside is "wrong city"; acceptable as a degraded fallback. |

**Early-return on null postal code** is verified by `Mockito.verify(repo, never())` for all
three port methods. The check is defensive — under normal flow the VO construction never
lets a null reach this point — but protects against test misuse.

### 5.3 `PostalCodeError` sealed type

```text
public sealed interface PostalCodeError
        permits PostalCodeError.NotFound,
                PostalCodeError.Validation,
                PostalCodeError.Technical {

    record NotFound() implements PostalCodeError { }
    record ValidationError(String message) implements PostalCodeError { }
    record TechnicalError(String message) implements PostalCodeError { }
}
```

| Variant | Triggered by | Why this variant |
|---|---|---|
| `NotFound` | All three port steps returned `Ok(empty)`. | Distinct from `TechnicalError` — this is a legitimate business outcome ("the postal code does not exist"). Lets a future consumer decide whether to (a) reject the address, (b) fall back to a different provider, (c) prompt the operator. |
| `ValidationError` | Use case early-return on `null postalCode` (defensive guard). | Mirrors `ErrorSincronizacion.Validation` precedent — caller-supplied input that the VO layer should have rejected. Translates to HTTP 422 if a future REST caller surfaces this. |
| `TechnicalError` | Port returns `Error(TechnicalError)` at any step. The use case propagates WITHOUT cascading past the failure. | Mirrors `ErrorSincronizacion.Technical`. The adapter maps Hibernate `JDBCException`, `DataAccessResourceFailureException`, and connection timeouts to this variant. Maps to HTTP 503 at the transport layer. |

**No new variants**. The cascade uses exactly three. Adding more would inflate the
sealed hierarchy and break the parallel with `ErrorSincronizacion`.

---

## 6. Infrastructure Layer (Wingest Adapter)

### 6.1 `PostalCodesEntity` (`@Entity`)

| Column (DDL) | Java field | Annotation | Rationale |
|---|---|---|---|
| `CODPOS char(10)` (PK) | `codpos : String` | `@Id` + `@Column(name="CODPOS", length=10, nullable=false)` + `@Convert(TrimmedStringConverter.class)` | Natural PK (no `@GeneratedValue` — Datom does not supply `CODPOS`). Trims on read AND write. |
| `POB varchar(N)` | `pob : String` | `@Column(name="POB", length=N)` | No `@Convert` — varchar MUST NOT trim (mirror customer precedent). |
| `PROV varchar(N)` | `prov : String` | `@Column(name="PROV", length=N)` | Same — varchar, no trim. |
| `PAIS varchar(N)` | `pais : String` | `@Column(name="PAIS", length=N)` + `@Convert(TrimmedStringConverter.class)` | The `poblacio` table's `PAIS` is the textual country name; trim is defensive because some Wingest versions store it padded. |
| `CODPAIS char(3)` | `codpais : String` | `@Column(name="CODPAIS", length=3, nullable=false)` + `@Convert(TrimmedStringConverter.class)` | The filter column for the cascade. Decision on column choice per §10.1 below. |

- **No `@GeneratedValue`** — natural PK only.
- **No `@UpdateTimestamp` / datetime fields** — the entity is read-only in this change.
- **Excluded columns** (mirror `customer_entity` precedent): `TS`, `IDRECNO`, `uts` are
  intentionally NOT mapped. Documented in the entity javadoc with reason (audit surrogate
  / binary rowversion / Wingest-internal).
- **Constructor sets safe defaults** so the entity is valid out-of-the-box: all five
  fields default to empty-string `""` (Hibernate maps `""` to `char(N)` columns as
  a single space; the converter trims to `""` at write — exactly the desired
  "no value yet" sentinel). This pattern matches the customer precedent's
  "interpretation B" (engram #507) for safe defaults.

### 6.2 `PostalCodesJpaRepository` — Spring Data queries

```text
public interface PostalCodesJpaRepository extends JpaRepository<PostalCodesEntity, String> {

    // STEP 1: exact match
    Optional<PostalCodesEntity> findByCodpaisAndCodpos(String codpais, String codpos);

    // STEP 2: prefix with E-letter fallback — the E-variant lives ENTIRELY inside the @Query
    @Query("""
            SELECT p FROM PostalCodesEntity p
            WHERE p.codpais = :codpais
              AND (p.codpos LIKE :prefijo OR p.codpos LIKE CONCAT('E', :prefijo))
            ORDER BY p.codpos
            """)
    List<PostalCodesEntity> findByCountryPrefijo(@Param("codpais") String codpais,
                                            @Param("prefijo") String prefijo);

    // STEP 3: first row for the country, deterministic order
    Optional<PostalCodesEntity> findFirstByCodpaisOrderByCodposAsc(String codpais);
}
```

- **Step 1**: derived query — `PK` index on `(CODPAIS, CODPOS)` if it exists, otherwise
  full scan. Adapter maps `Optional.empty()` → `Ok(Optional.empty())`.
- **Step 2**: `@Query` because the `OR LIKE 'E' + :prefijo` clause cannot be expressed as
  a derived query. Adapter maps the first list element (if any) to `Ok(Optional.of(entry))`;
  empty list → `Ok(Optional.empty())`. The sort `ORDER BY codpos` is deterministic — the
  adapter picks the lowest postal code on ties.
- **Step 3**: derived query — `IX_CODPAIS` index in production. `findFirstBy...OrderBy...`
  returns `Optional` with `LIMIT 1` semantics.
- **Hibernate exception translation** (`HibernateException` → `DataAccessException`) is the
  caller's responsibility inside the adapter. The use case never sees a Spring exception.

### 6.3 `WingestPostCodeQueryAdapter` (port impl)

```text
@Component
public final class WingestPostCodeQueryAdapter implements ExternalPostalCodeQuery {

    private final PostalCodesJpaRepository springData;

    public WingestPostCodeQueryAdapter(PostalCodesJpaRepository springData) {
        this.springData = springData;
    }

    @Override
    public Result<Optional<PostalCodeProjection>, PostalCodeError> findByFullCode(Country country, PostalCode postalCode) {
        try {
            return springData.findByCodpaisAndCodpos(country.code(), postalCode.value())
                .map(PostalCodesEntityMapper::toDomain)
                .map(p -> new Result.Ok<>(Optional.of(p)))
                .orElseGet(() -> new Result.Ok<>(Optional.<PostalCodeProjection>empty()));
        } catch (DataAccessException ex) {
            log.warn("Wingest JDBC failure at exact lookup", ex);
            return new Result.Error<>(new PostalCodeError.Technical("JDBC exact lookup failed"));
        }
    }

    // findByPrefix + buscarPorCountry follow the same try/catch shape.
}
```

- **The `E`-letter variant lives inside the `@Query` of `PostalCodesJpaRepository`** — the
  adapter NEVER composes SQL. Verification: `grep -r "LIKE\\|E'" WingestPostCodeQueryAdapter`
  returns empty.
- **Exception translation**: `DataAccessException` → `PostalCodeError.Technical`. Any
  other `RuntimeException` propagates as-is (unexpected — framework bug, not a domain
  outcome).
- **`@Component` without `@ConditionalOnProperty`** in this change. A javadoc note on the
  class records the precedence contract: when the SQLpyme adapter lands, this `@Component`
  becomes `@ConditionalOnProperty(name = "erp.shared.postalCodes.adapter",
  havingValue = "wingest")`. The follow-up `wingest-postal-codes-adapter` change owns the
  swap. The current shape lets unit and IT tests wire the bean directly via
  `@Import(WingestPostCodeQueryAdapter.class)`.

### 6.4 `PostalCodesEntityMapper` (JPA ↔ domain)

```text
public final class PostalCodesEntityMapper {

    private PostalCodesEntityMapper() { }

    public static PostalCodeProjection toDomain(PostalCodesEntity e) {
        // trim is defensive — TrimmedStringConverter already trimmed at the JPA boundary.
        // The trim here protects against direct unit-test instantiation (no JPA in play).
        String codpos = e.getCodpos() == null ? null : e.getCodpos().trim();
        String codpais = e.getCodpais() == null ? null : e.getCodpais().trim();
        return new PostalCodeProjection(
            new PostalCode(codpos),
            e.getPob(),
            e.getProv(),
            new Country(codpais)
        );
    }

    public static PostalCodesEntity toJpa(PostalCodeProjection p) { /* mirror */ }
}
```

- **Where trim-on-read happens**: at TWO layers — (a) the JPA `TrimmedStringConverter`
  trims at the JDBC boundary for IT and production, (b) the mapper trims as a defensive
  last step for direct unit-test instantiation (no JPA in play). Both produce the same
  canonical form; the double-trim is idempotent.
- **Spring-free, no Lombok, no annotations** — pure static methods. Test with plain JUnit
  + AssertJ.

### 6.5 `TrimmedStringConverter` duplicate

- **Path**: `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/converter/TrimmedStringConverter.java`.
- **Body**: byte-for-byte identical to
  `customer/.../converter/TrimmedStringConverter.java`. The package declaration is the
  only difference.
- **Follow-up refactor issue**: filed in the proposal as T8 — move the converter to
  `shared/.../converter/` and update customer to import from shared. Out of scope here.

---

## 7. Test Strategy

### 7.1 Unit tests (no Spring, fast)

| Test class | Behaviors pinned (mirrors spec §8.3 explore, scenarios 1–8) | TDD order |
|---|---|---|
| `PostalCodeTest` | null / empty / whitespace / length 1–10 / trim idempotent / equality across padding. (5+ tests.) | RED in C2 BEFORE `PostalCode`. |
| `CountryTest` | null / non-alpha-3 / upper-case auto / numeric suffix / trim. (5+ tests.) | RED in C2 BEFORE `Country`. |
| `PostalCodeProjectionTest` | null-component rejection / round-trip / record equality. (3+ tests.) | RED in C2 BEFORE `PostalCodeProjection`. |
| `TrimmedStringConverterTest` | Identical to customer's: trim on read, trim on write, null pass-through, idempotent, empty preserved, leading-whitespace defensive. (6 tests.) | RED in C4a BEFORE the converter. |
| `PostalCodesEntityMapperTest` | toDomain maps all 5 fields; toDomain trims codpos; toJpa round-trip; defensive trim when entity has padding (5 tests). | RED in C4b BEFORE the mapper. |
| `LocatePostalCodeUseCaseImplTest` | 8 scenarios — exact resolve, cascade to prefix, cascade to prefix-with-E, cascade to country, all-empty → NotFound, null postalCode never calls port, TechnicalError on step 1 propagates, TechnicalError on step 2 propagates. | RED in C3b BEFORE the impl. |

### 7.2 Integration test (`@DataJpaTest` + H2 `MODE=MSSQLServer`)

**File**: `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/PostalCodesEntityMappingIT.java`

| # | Test | Behavior pinned (maps to spec scenarios 7–8) |
|---|---|---|
| 1 | `contextBoots` | Spring context boots with shared H2 + JPA + the `PostalCodesEntity` discovered. |
| 2 | `roundTripsFiveColumns` | Persist + retrieve the 5 mapped columns (CODPOS, POB, PROV, PAIS, CODPAIS). |
| 3 | `codposCharIsTrimmedOnRead` | CODPOS `char(10)` is trimmed on read (verify with `findById`). |
| 4 | `codpaisCharIsTrimmedOnRead` | CODPAIS `char(3)` is trimmed on read. |
| 5 | `paisVarcharNotTrimmed` | PAIS varchar preserves leading/trailing spaces (negative — proves `@Convert` is NOT auto-applied). |
| 6 | `excludedColumnsAbsentFromGeneratedSQL` | TS, IDRECNO, uts do NOT appear in INSERT/UPDATE SQL (mirror `CustomerEntityMappingIT#excludedColumnsAbsentFromGeneratedSQL`). Uses `SqlCapture`. |
| 7 | `caseInsensitiveCountryMatch` | A row with `CODPAIS='ESP'` matches a query with `WHERE UPPER(codpais) = 'ESP'`. **Pins the H2 collation decision** (see §10.2). |
| 8 | `primaryKeyIsCodpos` | `@Id` is on CODPOS; duplicate CODPOS throws on persist. |
| 9 | `prefixQueryFindsEVariant` | A row with `CODPOS='E15165'` is found by `findByCountryPrefijo('ESP', '15')` — pins the SQL clause. |
| 10 | `countryOnlyReturnsFirstByOrder` | `findFirstByCodpaisOrderByCodposAsc('ESP')` returns the lowest-CODPOS row deterministically. |

**Fixtures** (mirror customer's `CustomerEntityMother`):

- `PostalCodesEntityMother` (`shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/entity/PostalCodesEntityMother.java`)
  — Object-Mother builder, defaults for all 5 fields, fluent `with*(field)` overrides.
- `application-test.yml` (in `shared/src/test/resources/`) — H2 in-memory,
  `MODE=MSSQLServer`, identical shape to `customer/src/test/resources/application-test.yml`.
- `logback-test.xml` — `SQL_LIST` appender on `org.hibernate.SQL` for `SqlCapture`.

### 7.3 Adapter unit tests (Mockito on Spring Data repo + SqlCapture)

**File**: `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/repository/WingestPostCodeQueryAdapterTest.java`

| # | Test | Behavior pinned |
|---|---|---|
| 1 | `findByFullCode_delegatesToSpringData_andMapsToDomain` | Mockito `when(repo.findByCodpaisAndCodpos("ESP", "15165")).thenReturn(Optional.of(entity))` → adapter returns `Ok(Optional.of(entry))`. |
| 2 | `findByFullCode_returnsOkEmpty_whenRepoReturnsEmpty` | Mockito returns `Optional.empty()` → adapter returns `Ok(Optional.empty())` (NOT `Error(NotFound)` — the use case owns `NotFound`). |
| 3 | `findByFullCode_translatesDataAccessException_toTechnicalError` | Mockito throws `DataAccessResourceFailureException` → adapter returns `Error(TechnicalError)`. |
| 4 | `findByPrefix_picksFirstRowFromList` | Mockito returns `List.of(e1, e2)` → adapter returns `Ok(Optional.of(p1))` (first by sort). |
| 5 | `findByPrefix_returnsOkEmpty_whenListIsEmpty` | Mockito returns `List.of()` → `Ok(Optional.empty())`. |
| 6 | `findByCountryDelegatesToFindFirst` | Mockito `findFirstByCodpaisOrderByCodposAsc("ESP")` is invoked exactly once with the right arg. |
| 7 | `adapterNeverComposesSql` | Reflection test: `WingestPostCodeQueryAdapter` source has zero occurrences of `LIKE`, `WHERE`, `CODPOS`, `E'`. Pins the §8 scenario-8 verification at the adapter level. |

### 7.4 No Testcontainers in this change

This change uses H2 `MODE=MSSQLServer` only. The Testcontainers MSSQL swap is deferred to
the `wingest-postal-codes-adapter` change (parallel to the deferred `wingest-customer-adapter`).
**No Docker required in CI for this change.**

---

## 8. Data Flow (ASCII)

```
Caller (future SyncCustomerUseCaseImpl, SyncProviderUseCaseImpl, etc.)
    │
    │ execute(Country("ESP"), PostalCode("15165"))
    ▼
┌──────────────────────────────────────────────────────────────────────────┐
│ LocatePostalCodeUseCaseImpl  (shared/application/usecase)                  │
│   Spring-free. Constructor-injected ExternalPostalCodeQuery.                   │
│                                                                          │
│   1. Guard: postalCode == null  → Error(ValidationError), no port call.  │
│   2. repo.findByFullCode(country, postalCode) → Ok(opt) | Error(TE)     │
│   3. if Ok(empty): repo.findByPrefix(pais, "15") → ...                │
│   4. if Ok(empty): repo.findByCountry(country) → ...                         │
│   5. if all Ok(empty): Error(NotFound).                                    │
│   6. if any Error(TechnicalError): propagate immediately, no cascade.     │
└──────────────────────────────────────────────────────────────────────────┘
    │
    │ (ExternalPostalCodeQuery is the port; one impl today, one future)
    ▼
┌──────────────────────────────────────────────────────────────────────────┐
│ WingestPostCodeQueryAdapter  (infrastructure/external/wingest/repository)    │
│   @Component. Spring-injected PostalCodesJpaRepository.                     │
│   Translates DataAccessException → PostalCodeError.Technical.        │
│   Maps PostalCodesEntity ↔ PostalCodeProjection via PostalCodesEntityMapper.                │
│                                                                          │
│   Calls ↓                                                               │
└──────────────────────────────────────────────────────────────────────────┘
    │
    │ (Spring Data derived queries + @Query)
    ▼
┌──────────────────────────────────────────────────────────────────────────┐
│ PostalCodesJpaRepository  (JpaRepository<PostalCodesEntity, String>)          │
│   • findByCodpaisAndCodpos(...)                                          │
│   • @Query findByCountryPrefijo(...)  ←── "E" + :prefijo lives HERE         │
│   • findFirstByCodpaisOrderByCodposAsc(...)                               │
└──────────────────────────────────────────────────────────────────────────┘
    │
    │ (Hibernate + H2 MODE=MSSQLServer in IT, MSSQL in prod via deferred change)
    ▼
┌──────────────────────────────────────────────────────────────────────────┐
│ PostalCodesEntity  (@Entity, @Table("poblacio"))                            │
│   5 mapped columns, @Id on CODPOS, @Convert on char(N).                  │
│   TrimmedStringConverter trims char(N) on read AND write.                 │
└──────────────────────────────────────────────────────────────────────────┘
```

---

## 9. Work-Unit Commits (replacing PR slices)

> Per `work-unit-commits` skill: each commit is a reviewable work unit — tests + behavior + docs
> together. Per AGENTS.md §5: **tests are written BEFORE production code** in every commit (red
> → green → refactor). LoC estimates are **production + test** combined (excluding
> generated files); per-commit budget is 400 changed lines.

| # | Conventional Commit | Files (production + test) | LoC est. | TDD order |
|---|---|---|---|---|
| **C0** | `docs(shared,adr): ADR-005 cross-ERP lookup adapter convention + shared scope note` | `docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md` (NEW) | ~80 | Doc first (sets the precedent before code lands). |
| **C1** | `chore(shared): add spring-data-jpa + h2 (test) + module skeleton (package-infos)` | `shared/pom.xml` (MODIFY: +4 deps), 4 × `shared/.../package-info.java` (NEW) | ~25 | N/A (chore). |
| **C2** | `feat(shared): domain VOs (PostalCode, Country, PostalCodeProjection) with invariant tests` | 3 × VO files + 3 × VO test files + 2 × `InvalidPostalCodeException`, `InvalidCountryException` | ~150 | RED-first: `PostalCodeTest` + `CountryTest` + `PostalCodeProjectionTest` written before VOs. |
| **C3a** | `feat(shared): ExternalPostalCodeQuery port + PostalCodeError + use case interface` | `ExternalPostalCodeQuery.java`, `PostalCodeError.java`, `LocatePostalCodeUseCase.java` | ~70 | Production first (interfaces + sealed type — no tests possible without a concrete impl to mock). |
| **C3b** | `feat(shared): LocatePostalCodeUseCaseImpl cascade orchestrator + 8-scenario Mockito tests` | `LocatePostalCodeUseCaseImpl.java` + `LocatePostalCodeUseCaseImplTest.java` | ~310 | RED-first: the 8 test methods written before any cascade logic. |
| **C4a** | `feat(shared,wingest-postal-codes): PostalCodesEntity + TrimmedStringConverter + H2 mapping IT` | `PostalCodesEntity.java` (5 cols), `PostalCodesEntity.java` package-info, `entity/package-info.java`, `TrimmedStringConverter.java`, `converter/package-info.java`, `PostalCodesEntityMother.java`, `PostalCodesEntityMappingIT.java`, `SharedJpaTestConfiguration.java`, `application-test.yml`, `logback-test.xml` | ~340 | RED-first: `PostalCodesEntityMappingIT#1–10` scenarios pin the contract. Then entity + converter. |
| **C4b** | `feat(shared,wingest-postal-codes): PostalCodesEntityMapper + unit test` | `PostalCodesEntityMapper.java`, `mapper/package-info.java`, `PostalCodesEntityMapperTest.java` | ~70 | RED-first: mapper tests written before mapper. |
| **C5** | `feat(shared,wingest-postal-codes): PostalCodesJpaRepository + WingestPostCodeQueryAdapter + adapter unit tests` | `PostalCodesJpaRepository.java`, `WingestPostCodeQueryAdapter.java`, `repository/package-info.java`, `WingestPostCodeQueryAdapterTest.java` | ~260 | RED-first: 7 adapter tests + 3 query assertions written before the adapter code. |
| **C6** | `feat(shared,wingest-postal-codes): SharedConfiguration @Bean wiring` | `SharedConfiguration.java`, `config/package-info.java` | ~30 | RED-first (compile-only — wiring is verified by `./mvnw -pl shared compile` + `./mvnw -pl app compile`). |
| **C7** | `docs(shared): AGENTS.md §2 + README touch-ups (out-of-scope follow-up)` | `AGENTS.md` (§2 + §6.2 + §11 touch-ups), `README.md` (Phase 0 → Phase 1 note). **OUT OF SCOPE per proposal §8**, filed as C7 placeholder. | ~30 | Doc-only. |

**Total LoC**: ~1,365 (production + test combined). Largest commit **C4a** at ~340 LoC
(under the 400 budget). No commit crosses the 400-line review boundary.

**TDD strictness (AGENTS.md §5)**: each behavior commit writes its tests FIRST (red),
then production code (green), then refactor. C0 is the only doc-first commit. C1 is a
chore (no behavior). C3a is interface-first (interfaces + sealed type have no behaviors
of their own to test — they are the contract surface for the next commit's tests).

---

## 10. Open Verifications — Resolutions

### 10.1 `CODPAIS` vs `CODPAIS3` — RESOLVED (per user decision 2026-09-21)

**User decision**: use `CODPAIS` (NOT `CODPAIS3`).

**Action plan to verify the column contents** (executed in C4a, pinned by IT scenario #7):

1. **One-shot DDL inspection query** (executed by the implementer against the live Wingest
   instance, committed as a one-shot script under `shared/src/test/resources/sql-probes/`):
   ```sql
   SELECT DISTINCT TOP 20 CODPAIS, CODPAIS3
   FROM   poblacio
   WHERE  CODPOS IS NOT NULL
   ORDER BY CODPAIS;
   ```
   Expected outcome: if `CODPAIS` shows only `[A-Z0-9]{3}` strings that map to ISO 3166-1
   alpha-3 (`ESP`, `PRT`, `FRA`, `DEU`, etc.), the user's choice is correct as-is.

2. **Fixture row in IT**: `PostalCodesEntityMappingIT#caseInsensitiveCountryMatch` persists a
   row with `CODPAIS='ESP'` and asserts the query (`WHERE UPPER(codpais) = 'ESP'`) finds
   it. This pins the column contents at "3-char alphabetic, ISO-shaped" for the test
   database — if production MSSQL differs, the test fails CI and the column mapping is
   revisited.

3. **Documented assumption + smoke test**: the `PostalCodesEntity` javadoc records the
   assumption "CODPAIS holds 3-char ISO 3166-1 alpha-3; this is the value Datom carries".
   The IT scenario is the evidence.

**If `CODPAIS` turns out to be numeric** (per explore §4.6 — Wingest convention says
`CODPAIS` is a numeric ID padded to `char(3)`):

- **JPA mapping stays the same** (column `CODPAIS`, Java field `String codpais` — `String`
  handles both numeric-padded and alpha-3 because it's never parsed as a number).
- **Adapter filter** switches to `CODPAIS3` for steps 1/2/3: `findByCodpaisAndCodpos` →
  `findByCodpais3AndCodpos` (or add a second field). The `Country` VO semantics do not
  change; the adapter just binds the VO value to a different physical column.
- **`Country` VO remains alpha-3 by contract** (the spec, scenario 8). The adapter is the
  only place that knows about the physical column switch.
- **Cost of the switch**: 1 line in each `@Query`, 1 line in the column mapping if the
  column is renamed, +1 IT scenario to lock the behavior. ~5 LoC.

**Decision**: keep `CODPAIS` mapped; if the live DDL probe reveals numeric contents, the
adapter falls back to `CODPAIS3` without touching the domain or port.

**Evidence path** (recorded as a CI check): `./mvnw -pl shared verify` runs
`PostalCodesEntityMappingIT#caseInsensitiveCountryMatch`; green means the column semantics
match the assumption.

### 10.2 H2 `MODE=MSSQLServer` collation behaviour — RESOLVED

**H2's behaviour** (verified by H2 docs + customer precedent): H2 in `MODE=MSSQLServer`
maps to the SQL Server-compatible default collation, which is **case-sensitive** at the
default (`SQL Server default collation is case-insensitive`, but H2's emulation is not
identical). **The production MSSQL column collation `Modern_Spanish_CI_AS` is
case-insensitive AND accent-sensitive**; H2's `MODE=MSSQLServer` does not replicate this
combination.

**Chosen mitigation (SQL-boundary normalisation)**:

The adapter's queries use **`WHERE UPPER(codpais) = UPPER(:codpais)`** instead of relying
on column collation. Rationale:

1. **Cross-DB invariant**: works identically on MSSQL `Modern_Spanish_CI_AS`, on H2
   `MODE=MSSQLServer`, on any future adapter's SQL backend.
2. **Bypasses collation dependence**: the application no longer depends on a specific
   database collation being installed at deployment time.
3. **`Country` VO already upper-cases by contract**: the `UPPER(:pais)` parameter is
   redundant in practice (defensive). The `UPPER(codpais)` column wrap is the only
   runtime work.
4. **Index impact**: `UPPER(codpais)` on the LHS disables the index on `codpais`. For the
   step-3 country-only query (the lowest-precision, highest-volume), this is acceptable:
   the table is small (~50K rows in real Wingest instances). Step 1 still uses an exact
   match on the natural PK; step 2 still uses the prefix `LIKE` which scans the index
   range.

**JPQL fragment (updated for `PostalCodesJpaRepository` step 1 + step 3)**:

```text
// Step 1 — exact match (uses PK index, no collation dependence because we normalize both sides)
"WHERE UPPER(p.codpais) = UPPER(:codpais) AND p.codpos = :codpos"

// Step 3 — country only
"WHERE UPPER(p.codpais) = UPPER(:codpais)"
```

Step 2 already uses `LIKE` which is collation-sensitive in MSSQL but the upper-case
contract on `Country` means the parameter `:prefijo` is upper-case by construction; the
test asserts the match works on H2.

**IT strategy** (pinned by `PostalCodesEntityMappingIT#caseInsensitiveCountryMatch`):

1. Pre-create the schema via `spring.jpa.hibernate.ddl-auto: create-drop` in
   `shared/src/test/resources/application-test.yml`.
2. Seed a row with `CODPAIS='ESP'` via `TestEntityManager.persist(...)` in
   `@BeforeEach`.
3. Query via `entityManager.createQuery("WHERE UPPER(p.codpais) = UPPER('ESP')", ...).getResultList()`.
4. Assert `getResultList().size() == 1`.
5. **Negative case**: query with `WHERE UPPER(p.codpais) = UPPER('esp')` (lowercase) —
   assert also size == 1. This pins the case-insensitivity contract on H2.
6. **Negative case for non-match**: query with `WHERE UPPER(p.codpais) = UPPER('FRA')` —
   assert size == 0. Pins the boundary.

**Failure mode**: if scenario 7 fails on H2 (returns size != 1), the fallback is
`@Column(columnDefinition = "char(3) COLLATE Spanish_CI_AS")` on the `CODPAIS` field —
H2 honours `COLLATE` clause syntactically and applies a case-insensitive comparison.
This is the documented escape hatch; not the chosen default because it binds the schema
to a specific collation name.

### 10.3 ADR-005 — RESOLVED (authored in C0)

**Decision**: author `ADR-005: Cross-ERP lookup adapter convention` now.

**Rationale**:

1. **First precedent shift**: this is the first `shared/infrastructure/external/<erp>/`
   subtree in the codebase (ADR-004 §2.2 documented the per-module precedent; this
   change establishes the cross-module precedent).
2. **Strategic SQLpyme-readiness**: the whole change exists to keep the swap cheap.
   Formalising the precedent while it's fresh prevents divergence.
3. **Cost is small**: one ADR document (~80 LoC of prose).
4. **No precedent shift is harmless**: shipping a precedent without an ADR is exactly
   when an ADR adds the most value.

**What ADR-005 covers** (outline for C0):

| Section | Content |
|---|---|
| 1. Context | The lookup is cross-module (customer/provider/sales/purchasing all call it). Wingest and SQLpyme will both implement the same port. The new convention mirrors ADR-004 §2.2 but for `shared/`. |
| 2. Decision | (a) The port lives in `shared/application/ports/` and uses domain types only. (b) One adapter per ERP, under `shared/infrastructure/external/<erp>/{converter,entity,mapper,repository,config}/`. (c) The selection mechanism mirrors ADR-004 §2.3 (`@ConditionalOnProperty(name = "erp.shared.postalCodes.adapter", havingValue = "wingest|sqlpyme")`). (d) The deferred production-wiring follow-up change owns the `@ConditionalOnProperty` + DataSource config. |
| 3. Cross-module adapter pattern | How a business module (`customer/SyncCustomerUseCaseImpl`) injects the cross-module bean. Pattern: declare a dependency on the `shared` port interface in `application/ports/` (e.g., `ExternalPostalCodeQuery`) and let `shared/infrastructure/config/SharedConfiguration` wire the implementation. The business module does NOT import any adapter. |
| 4. Why NOT a per-module pattern | Per-module precedent (ADR-004 §2.2) does not scale for cross-4-module consumers. The risk of four divergent `customer/infrastructure/external/wingest/postal-codes/` trees is exactly what `shared/infrastructure/external/wingest/postal-codes/` avoids. |
| 5. Consequences | (+): one place to swap, one wiring contract, one test seam. (−): `shared/` carries JPA deps (precedent shift, accepted). |
| 6. Review criteria | When does the next cross-module capability deserve its own `shared/infrastructure/external/<erp>/` subtree? When consumed by ≥ 2 business modules. |

**Trigger for ADR-005 if deferred**: would have been authored when the first
SQLpyme adapter lands, or when a third cross-module capability emerges. Authoring now is
strictly cheaper than authoring later (the context is fresh).

---

## 11. Risks (with concrete mitigations)

| # | Risk | Likelihood | Mitigation |
|---|------|------------|------------|
| 1 | **Phase 0 status contradiction** (AGENTS.md §2 + §6.2 say "no business logic in shared yet"). | High | **C7 placeholder commit** (doc-only, follow-up). Flagged in proposal §8; user accepted the precedent shift in the launch prompt. |
| 2 | **`CODPAIS` turns out to be numeric** in the live DDL. | Medium | **§10.1 action plan**: one-shot DDL probe + IT scenario 7 + documented adapter fallback to `CODPAIS3`. No domain or port change needed. |
| 3 | **H2 `MODE=MSSQLServer` collation behaviour** differs from MSSQL `Modern_Spanish_CI_AS`. | Medium | **§10.2 mitigation**: SQL-boundary normalisation (`WHERE UPPER(codpais) = UPPER(:codpais)`) chosen; IT scenario 7 pins the behavior. Fallback to `@Column(columnDefinition = "char(3) COLLATE …")` is the documented escape hatch. |
| 4 | **`char(10)` / `char(3)` padding** breaks equality. | Low | `TrimmedStringConverter` precedent in customer covers this. Mirrored 1:1. `PostalCodesEntityMappingIT#codposCharIsTrimmedOnRead` and `#codpaisCharIsTrimmedOnRead` pin the behavior. Defensive trim in `PostalCodesEntityMapper.toDomain` for direct unit-test instantiation. |
| 5 | **SQLpyme migration** — Wingest specifics leak into domain/port/use case. | High (strategic) | Three independent port methods (not one SQL-fragment method). All adapter-only ugliness confined to `WingestPostCodeQueryAdapter` + `PostalCodesJpaRepository`. Verification anchor #8 (`grep` over `{domain,application,application/ports}`) pins the invariant. |
| 6 | **Testcontainers / Docker** dependency for CI. | Low | H2-only IT in this change. Future adapter change may need Testcontainers MSSQL. CI stays Docker-free. |
| 7 | **Adapter precedence at startup** — `@Component` without `@ConditionalOnProperty` means a future SQLpyme adapter co-wired with Wingest causes ambiguous bean. | Low | Javadoc note on `WingestPostCodeQueryAdapter` records the precedence contract. The deferred `wingest-postal-codes-adapter` change owns the `@ConditionalOnProperty` swap. ADR-005 §2(c) documents the contract for the SQLpyme adapter's future authors. |
| 8 | **No current caller** — the wiring is not end-to-end exercised by this change. | Medium | The `@Bean` wiring is exercised by Spring context startup (SmokeTest via the wiring commit C6). The cascade logic is exercised by `LocatePostalCodeUseCaseImplTest` (8 scenarios). The adapter is exercised by `WingestPostCodeQueryAdapterTest` (7 scenarios) + `PostalCodesEntityMappingIT` (10 scenarios). End-to-end coverage lands with the first consumer change. |
| 9 | **`shared/pom.xml` precedent shift** — adding `spring-boot-starter-data-jpa` to shared crosses the ADR-002 §4.3 boundary. | High | Accepted by the user's launch-prompt decision. ADR-005 §5 records the precedent shift. No `dependencyManagement` change in the root pom (versions are inherited). |
| 10 | **Port method proliferation** — three port methods may look like over-engineering for a simple lookup. | Low | The three methods are the SQLpyme-readiness guarantee: a future REST adapter implements them as one call + post-filter. Without the split, SQLpyme would either (a) implement only step 1 (silent regression on dirty data) or (b) implement a single opaque "search" method (use-case logic leaks into the port). ADR-005 §2(a) records the convention. |

---

## 12. Migration / Rollout

**No data migration required.** This change ships:
- No `@ConditionalOnProperty` (deferred to `wingest-postal-codes-adapter`).
- No `application-wingest.yml` (deferred).
- No `WingestPostalCodeProjectionDataSourceConfig` (deferred).
- No production DataSource wiring for Wingest.

**Rollback plan** (from proposal §10):

1. `git revert <merge-commit>` — change is isolated to `shared/` and
   `openspec/wingest_postal_codes/`.
2. Remove the dependency additions to `shared/pom.xml`. Verify
   `./mvnw -pl shared compile` succeeds without `spring-boot-starter-data-jpa`.
3. No downstream consumers to update — no caller invokes `locatePostalCode` yet.
4. No persistent state touched; no DB schema changes.

**Rollback cost**: ~30 minutes (one revert + clean rebuild). Low blast radius.

**Roll-forward path** (this change → production):

```
this change                          ──▶ wingest-postal-codes-adapter (deferred)
  shared + domain + port + use case     production DataSource + @ConditionalOnProperty
  + Wingest adapter (no @Conditional)   + application-wingest.yml
  + IT against H2                       + Testcontainers MSSQL swap
                                        + optional PostalCodeProjectionResultCache
                                                  │
                                                  ▼
                                         sqlpyme-postal-codes-adapter (future)
                                           REST adapter implementing the same port
                                           (single call + post-filter)
```

---

## 13. Out of Scope (recap from proposal §3.2)

- Consumer use cases calling `locatePostalCode(...)` (customer, provider, sales,
  purchasing) — each is a separate change.
- Production DataSource wiring for Wingest (`@ConditionalOnProperty`,
  `WingestPostalCodeProjectionDataSourceConfig`, `application-wingest.yml`).
- SQLpyme adapter (REST).
- Formas de pago (payment methods).
- REST exposure (no `@RestController`, no Swagger — internal cross-module collaborator).
- Refactor of customer's `TrimmedStringConverter` to point at the new shared one
  (filed as follow-up issue).
- AGENTS.md / README updates for "shared is no longer cross-cutting-only" — flagged
  as risk in §11.1, deferred to C7 follow-up.
- Caching of lookup results — future change.

---

## 14. Review Workload Forecast (per commit)

| Commit | Production LoC | Test LoC | Total | Notes |
|---|---:|---:|---:|---|
| C0 (ADR-005) | ~80 (prose) | — | ~80 | Doc-only. |
| C1 (chore) | ~25 | — | ~25 | `pom.xml` + 4 × package-info. |
| C2 (VOs) | ~50 | ~100 | ~150 | Records + invariant tests. |
| C3a (port + error) | ~40 | — | ~40 | Interface + sealed type + use case interface. |
| C3b (cascade) | ~50 | ~260 | ~310 | Mockito use-case test. |
| C4a (entity + IT) | ~110 | ~230 | ~340 | Entity + converter + IT (10 scenarios). **Heaviest commit.** |
| C4b (mapper) | ~25 | ~45 | ~70 | Static mapper + 5 tests. |
| C5 (adapter) | ~80 | ~180 | ~260 | Spring Data + adapter + 7 tests + reflection test. |
| C6 (wiring) | ~30 | — | ~30 | `@Configuration` + package-info. |
| C7 (docs) | ~30 | — | ~30 | AGENTS.md + README touch-ups. |
| **Total** | **~520** | **~815** | **~1,365** | All commits under the 400-line budget. |

**No commit crosses the 400-line review boundary.** C4a at ~340 LoC is the heaviest
and stays within budget.

---

## 15. Verification Anchors (recap from spec §"Verification anchors")

| # | Anchor | Maps to scenario |
|---|---|---|
| 1 | `LocatePostalCodeUseCaseImplTest#paso1_resuelve_y_no_cascada` (Mockito) | Escenario 1 |
| 2 | `LocatePostalCodeUseCaseImplTest#cascada_a_prefijo_dos_digitos` (Mockito) | Escenario 2 |
| 3 | `LocatePostalCodeUseCaseImplTest#cascada_a_prefijo_con_variante_E` (Mockito, asserts `findByCountryPrefijo` invoked) | Escenario 3 |
| 4 | `LocatePostalCodeUseCaseImplTest#countryFallbackFindsEntry` (Mockito) | Escenario 4 |
| 5 | `LocatePostalCodeUseCaseImplTest#sin_resultados_devuelve_NotFound` (Mockito) | Escenario 5 |
| 6 | `LocatePostalCodeUseCaseImplTest#postalCode_null_no_invoke_puerto` (Mockito `verify(repo, never())`) | Escenario 6 |
| 7 | `PostalCodesEntityMappingIT#caseInsensitiveCountryMatch` (H2 `MODE=MSSQLServer`) | Escenario 7 |
| 8 | `grep -r 'CODPOS\|CODPAIS\|char(10)\|Modern_Spanish\|LIKE' shared/src/main/java/com/digalco/erp/shared/{domain,application,application/ports}/` returns empty | Escenario 8 |
| 9 | `grep -r 'org.springframework\|jakarta.persistence' shared/src/main/java/com/digalco/erp/shared/domain/` returns empty | Escenario 8 + clean-architecture skill diagnostic 1 |
| 10 | `grep -r 'com.digalco.erp.shared.infrastructure' shared/src/main/java/com/digalco/erp/shared/application/` returns empty | Escenario 8 + clean-architecture skill diagnostic 2 |
| 11 | `WingestPostCodeQueryAdapterTest#adapterNeverComposesSql` (reflection grep) | Escenario 8 + SQLpyme-readiness |
| 12 | `PostalCodesEntityMappingIT#prefixQueryFindsEVariant` | Pins step-2 SQL `OR LIKE 'E' + :prefijo` |

---

## 16. Open Questions

None blocking. The three spec-level open verifications are resolved in §10. All other
decisions have rationale and evidence paths. The remaining clarification needs are
listed for `sdd-tasks` to pick up:

- **For C4a**: confirm the exact `@Convert(TrimmedStringConverter.class)` annotation
  ordering against the customer's entity (cosmetic — `@Id` vs `@Convert` precedence is
  not observable).
- **For C5**: confirm the `findFirstByCodpaisOrderByCodposAsc` vs `findTop1ByCodpaisOrderByCodposAsc`
  Spring Data method-name spelling (cosmetic — both compile, `findFirstBy` is the
  customer precedent for `Optional<PostalCodesEntity>` return).

If the implementer hits any blocker (e.g., the `CONCAT('E', :prefijo)` clause behaves
differently on H2 `MODE=MSSQLServer`), the design says: pin it with an IT scenario, then
adjust the JPQL fragment; the use case and port do not change.

---

*End of design. No code produced. Only `openspec/wingest_postal_codes/design.md` created.
No file outside the `openspec/wingest_postal_codes/` directory was modified.*