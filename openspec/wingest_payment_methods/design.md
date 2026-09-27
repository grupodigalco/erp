# Design: `payment-method-lookup` — Wingest `forpag` Reference-Data Projection

> **Capability**: `payment-method-lookup` (NEW — introduced by `wingest_payment_methods`)
> **Change**: `wingest_payment_methods`
> **Status**: DRAFT
> **Artifact store**: openspec (this file: `openspec/wingest_payment_methods/design.md`)
> **Source of truth**: `openspec/wingest_postal_codes/design.md` (the canonical structural template this design mirrors 1:1 with one deviation)
> **Architectural anchors**: AGENTS.md §2.1 (exception clause for reference-data projections), ADR-005 §"Reference-data projections" + §6 (payment methods listed as the second qualifying cross-module subtree), `skills/clean-architecture/SKILL.md` §5, SPEC.md §"Auxiliary Tables", AGENTS.md §4 (Swagger), §5 (TDD), §6.2 (MSSQL deferred).
> **TDD mode**: ACTIVE (AGENTS.md §5). RED-first for every behaviour commit.
> **Pace**: interactive · **Delivery strategy**: ask-on-risk · **Review policy**: 400 changed lines per PR.

---

## 0. Relationship to the postal-codes precedent

This change is a **structural mirror** of `wingest_postal_codes` (shipped 2026-09-21, archived).
Every section of this design has a one-to-one equivalent in
`openspec/wingest_postal_codes/design.md` (cited below as **"P-§"** for postal-codes design
sections). The reader is expected to have P-§ on hand; this document **cites** it instead of
duplicating its prose.

### 0.1 The one structural deviation

| Aspect | `wingest_postal_codes` (precedent) | `wingest_payment_methods` (this change) | Justification |
|---|---|---|---|
| Port methods | **3** (`findByFullCode`, `findByPrefix`, `findByCountry`) — cascade with `E`-letter fallback | **1** (`findByName`) — single step | `forpag.DES` is `varchar(100)`, no dirty-data variant, no `E`-letter prefix history, no prefix/country fallback needed (ADR-005 §6; proposal §3.1). |
| Use case orchestration | 3-step cascade in `LocatePostalCodeUseCaseImpl` (P-§5.2) | Single-step delegation in `LocatePaymentMethodUseCaseImpl` (§5) | No dirty data → no cascade. |
| Domain VOs | `PostalCode` + `Country` (P-§4.1, P-§4.2) | **None** — raw `String name` input only | Datom owns the payment-method-name validation (ADR-001 §2.2); the use case just passes it through (REQ-PML-10). |
| Projection shape | 5-field record (`codpos`, `city`, `province`, `country`, `countryCode`) | **3-field record** (`forpag`, `des`, `recimp`) | Minimum that delivers the bridge's need: code for the sink column, name for round-trip validation, imputation flag for forward-looking safety (REQ-PML-4; proposal §3.1 decision 5). |
| Spring Data queries | 1 derived + 1 `@Query` (P-§6.2) | **1 derived only** (`findFirstByDesIgnoreCase`) | No `LIKE`/no `UPPER()`/no `CONCAT` needed — Spring Data's `IgnoreCase` keyword handles case-folding inside the derived-query translator. |
| Adapter complexity | List-handling for step 2 (`findByPrefix` picks first row) | Single `Optional` round-trip | No list handling — derived query returns `Optional`. |
| `@Id` field + converter | `@Id` on `CODPOS` cannot carry `@Convert` — defensive trim in mapper (P-§6.4) | `@Id` on `FORPAG char(2)` — same constraint, same defensive trim in mapper (§8) | Identical JPA constraint, identical two-layer trim. |
| Excluded columns | `uts`, `TS`, `IDRECNO` (P-§6.1) | `uts`, `TS`, `IDRECNO` (§6; REQ-PML-7) | Same Wingest-internal bookkeeping columns. |
| Test infrastructure | H2 `MODE=MSSQLServer` IT + Mockito + reflection test (P-§7) | **REUSE** existing `SharedJpaTestConfiguration`, `application-test.yml`, `SqlCapture` (§10) | No new test infrastructure. |
| `@Bean` wiring | `locatePostalCodeUseCase(ExternalPostalCodeQuery)` (P-§9) | `locatePaymentMethodUseCase(ExternalPaymentMethodQuery)` (§9) | Parallel bean, parallel wiring. |

Everything else — package layout, layer split, clean-architecture scoring, error-sealed type
shape, port-signature discipline, `TrimmedStringConverter` reuse, `@Component` (no
`@ConditionalOnProperty`) for this change, deferred `@ConditionalOnProperty` swap in the
follow-up, the `adapterNeverComposesSql` reflection test — is byte-for-byte the precedent.

---

## 1. Architecture overview

The bridge gains a **single-method reference-data lookup** that translates a payment-method
name (Datom's input, e.g. `"30-day Receipt"`) into the Wingest code (`char(2)`,
e.g. `"00"`) plus the row's `DES` and `RECIMP` flag. The capability lives in `shared/`
because it will be consumed by ≥ 4 business modules (customer RF-4, provider RF-5,
sales RF-7/RF-7b/RF-7c, purchasing RF-8/RF-8b/RF-8c) when their sync flows populate
the `FORPAG char(2)` sink column from Datom-supplied data (SPEC.md §"Auxiliary Tables").
The port uses domain / standard-library types only; all Wingest-specific ugliness
(`char(2)` PK, `varchar(100)` collation, `bit` flag, the `findFirstByDesIgnoreCase`
derived query) lives entirely inside the Wingest adapter.

### 1.1 Sequence diagram (mermaid)

```mermaid
sequenceDiagram
    autonumber
    participant Caller as Datom Sync Flow<br/>(future: customer/provider/sales/purchasing)
    participant UC as LocatePaymentMethodUseCaseImpl<br/>(application/usecase)
    participant Port as ExternalPaymentMethodQuery<br/>(application/ports)
    participant Adp as WingestPaymentMethodQueryAdapter<br/>(infrastructure/.../wingest/paymentmethod/repository)
    participant Repo as PaymentMethodsJpaRepository<br/>(Spring Data derived)
    participant JPA as Hibernate<br/>(+ TrimmedStringConverter)
    participant DB as forpag table<br/>(MSSQL prod / H2 IT)

    Caller->>UC: locate(name)
    alt name == null or blank
        UC-->>Caller: Result.error(Validation)
        Note over UC: port NEVER invoked (verify with Mockito.never())
    else valid name
        UC->>Port: findByName(name)
        Port->>Adp: findByName(name)
        Adp->>Repo: findFirstByDesIgnoreCase(name)
        Repo->>JPA: SELECT p FROM PaymentMethodsEntity p<br/>WHERE UPPER(p.des) = UPPER(?)
        JPA->>DB: WHERE UPPER("DES") = UPPER(?)  -- collation-independent
        DB-->>JPA: row or empty
        JPA-->>Repo: PaymentMethodsEntity (or empty)
        Repo-->>Adp: Optional<Entity>
        Adp->>Adp: PaymentMethodsEntityMapper.toProjection(entity)
        Adp-->>Port: Optional<PaymentMethodProjection>
        alt Optional.of(p)
            Port-->>UC: Optional.of(p)
            UC-->>Caller: Result.ok(p)
        else Optional.empty()
            Port-->>UC: Optional.empty()
            UC-->>Caller: Result.error(NotFound(name))
        end
    end
    Note over Adp: Framework exception (JDBC/JPA)<br/>propagates unchecked — HTTP layer translates
```

The single port method + Spring Data derived query means **no `@Query` JPQL**, **no `LIKE`**,
**no `CONCAT`** anywhere in the adapter or the port — the `adapterNeverComposesSql` reflection
test (§7) stays trivially green.

---

## 2. Package tree

All new code lives under `shared/`. The tree below shows only deltas vs the current state
(parallel to P-§3.1).

```
shared/
├── application/
│   ├── ports/
│   │   ├── ExternalPostalCodeQuery.java          (existing, unchanged)
│   │   └── ExternalPaymentMethodQuery.java       NEW   ← §4 — single-method port (1 method)
│   └── usecase/
│       ├── LocatePostalCodeUseCase*.java         (existing, unchanged)
│       ├── PostalCodeError.java                  (existing, unchanged)
│       ├── LocatePaymentMethodUseCase.java       NEW   ← §5 — interface, Result<Projection, Error>
│       ├── LocatePaymentMethodUseCaseImpl.java   NEW   ← §5 — Spring-free single-step orchestrator
│       └── PaymentMethodError.java               NEW   ← §5 — sealed NotFound / Validation / Technical
└── infrastructure/
    ├── projection/
    │   ├── PostalCodeProjection.java             (existing, unchanged)
    │   └── PaymentMethodProjection.java          NEW   ← §8 — record(String forpag, String des, boolean recimp)
    ├── config/
    │   └── SharedConfiguration.java              MODIFY ← §9 — add 2nd @Bean method
    └── external/wingest/
        ├── converter/TrimmedStringConverter.java (existing, unchanged — REUSED byte-for-byte)
        ├── entity/PostalCodesEntity.java         (existing, unchanged)
        ├── entity/paymentmethod/
        │   └── PaymentMethodsEntity.java         NEW   ← §6 — @Entity, 3 columns, @Id on FORPAG, @Convert on FORPAG
        ├── mapper/PostalCodesEntityMapper.java   (existing, unchanged)
        ├── mapper/paymentmethod/
        │   └── PaymentMethodsEntityMapper.java   NEW   ← §8 — static toProjection(entity)
        ├── repository/PostalCodesJpaRepository.java (existing, unchanged)
        ├── repository/WingestPostCodeQueryAdapter.java (existing, unchanged)
        └── repository/paymentmethod/
            ├── PaymentMethodsJpaRepository.java  NEW   ← §7 — 1 derived query (findFirstByDesIgnoreCase)
            └── WingestPaymentMethodQueryAdapter.java NEW   ← §7 — @Component implements port (NO @Query, NO @Conditional)
```

### 2.1 New test files (`shared/src/test/java/com/digalco/erp/shared/`)

```
infrastructure/projection/
└── PaymentMethodProjectionTest.java              NEW  ← §10 — record equality, null-component rejection

infrastructure/external/wingest/paymentmethod/
├── entity/
│   ├── PaymentMethodsEntityMother.java           NEW  ← §10 — Object-Mother builder (mirrors PostalCodesEntityMother)
│   └── PaymentMethodsEntityMappingIT.java        NEW  ← §10 — @DataJpaTest + H2 MODE=MSSQLServer, ~5 scenarios
├── mapper/
│   └── PaymentMethodsEntityMapperTest.java       NEW  ← §10 — entity ↔ projection exchange + defensive trim
└── repository/
    └── WingestPaymentMethodQueryAdapterTest.java NEW  ← §10 — Mockito + adapterNeverComposesSql reflection test

application/usecase/
└── LocatePaymentMethodUseCaseImplTest.java       NEW  ← §10 — Mockito, ~6 scenarios
```

### 2.2 REUSED test infrastructure (zero new files)

- `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/SharedJpaTestConfiguration.java` — `@SpringBootConfiguration` for `@DataJpaTest` (P-§7.4).
- `shared/src/test/resources/application-test.yml` — H2 in-memory, `MODE=MSSQLServer`, `ddl-auto: create-drop` (P-§7.2).
- `shared/src/test/resources/logback-test.xml` — `SQL_LIST` appender for `SqlCapture`.
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/testutil/SqlCapture.java` — captures INSERT/UPDATE SQL for the "excluded columns absent" IT scenario.

---

## 3. Layer-by-layer design

The three-layer split mirrors P-§3.2 + P-§3.3 exactly. This section enumerates the per-class
contracts that are NEW or changed; everything else is unchanged from the precedent.

### 3.1 Layer contracts (NEW + MODIFIED only)

| FQCN | Layer | Responsibility | Public API |
|---|---|---|---|
| `com.digalco.erp.shared.application.ports.ExternalPaymentMethodQuery` (interface) | application/ports | ERP-agnostic port. ONE method, returns `Optional<PaymentMethodProjection>`. Domain / standard-library types only. | `Optional<PaymentMethodProjection> findByName(String name)` |
| `com.digalco.erp.shared.application.usecase.PaymentMethodError` (sealed) | application/usecase | Closed error hierarchy, 3 variants (mirror `PostalCodeError` per T-C9 of postal-codes). `Technical` reserved/unused at the use-case boundary (per P-§5.3 precedent). | `sealed interface PaymentMethodError permits NotFound, Validation, Technical` |
| `com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase` (interface) | application/usecase | Public entry point, `Result<PaymentMethodProjection, PaymentMethodError>`. Spanish imperative method name `locate`. | `Result<PaymentMethodProjection, PaymentMethodError> locate(String name)` |
| `com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCaseImpl` | application/usecase | Spring-free single-step orchestrator. Validates input, delegates to port, lifts `Optional` → `Result`. | `LocatePaymentMethodUseCaseImpl(ExternalPaymentMethodQuery query)` · `Result<...> locate(String name)` |
| `com.digalco.erp.shared.infrastructure.projection.PaymentMethodProjection` (record) | infrastructure/projection | Read-only projection of one `forpag` row. 3 components, no invariants beyond `requireNonNull`. | `record PaymentMethodProjection(String forpag, String des, boolean recimp)` |
| `com.digalco.erp.shared.infrastructure.external.wingest.paymentmethod.entity.PaymentMethodsEntity` (`@Entity`) | infrastructure/.../entity | JPA mirror of the `forpag` table. 3 columns, `@Id` on `FORPAG`, `@Convert(TrimmedStringConverter)` on `FORPAG`. Constructor sets safe defaults. Excludes `uts`, `TS`, `IDRECNO`. | (mirrors `PostalCodesEntity`; P-§6.1) |
| `com.digalco.erp.shared.infrastructure.external.wingest.paymentmethod.mapper.PaymentMethodsEntityMapper` (final, static methods) | infrastructure/.../mapper | Pure conversion `PaymentMethodsEntity → PaymentMethodProjection`. No `toJpa` — reference data is read-only. Two-layer defensive trim (§8). | `static PaymentMethodProjection toProjection(PaymentMethodsEntity e)` |
| `com.digalco.erp.shared.infrastructure.external.wingest.paymentmethod.repository.PaymentMethodsJpaRepository` (`JpaRepository<PaymentMethodsEntity, String>`) | infrastructure/.../repository | Spring Data interface with ONE derived query. | `Optional<PaymentMethodsEntity> findFirstByDesIgnoreCase(String des)` |
| `com.digalco.erp.shared.infrastructure.external.wingest.paymentmethod.repository.WingestPaymentMethodQueryAdapter` (`@Component`) | infrastructure/.../repository | Port implementation. Delegates to the single derived query. NO `@Query`, NO JPQL, NO `LIKE`, NO `UPPER(` (the `IgnoreCase` keyword lives inside Spring Data's translator, not in adapter code). | `WingestPaymentMethodQueryAdapter(PaymentMethodsJpaRepository springData)` · `Optional<PaymentMethodProjection> findByName(String name)` |
| `com.digalco.erp.shared.infrastructure.config.SharedConfiguration` (`@Configuration`, MODIFY) | infrastructure/config | Adds a second `@Bean` method for `LocatePaymentMethodUseCase`, alongside the existing `locatePostalCodeUseCase` (P-§9). | `@Bean LocatePaymentMethodUseCase locatePaymentMethodUseCase(ExternalPaymentMethodQuery query)` |

### 3.2 Clean Architecture scoring (8/8 pass band, per `skills/clean-architecture/SKILL.md`)

| # | Diagnostic | Pass? | How |
|---|---|---|---|
| 1 | `domain/` imports Spring/JPA | ✅ | This change touches ZERO `domain/` files. The existing `shared/domain/valueobjects/` (Country, Code, Date, etc.) is unchanged. |
| 2 | `application/` imports `infrastructure/` | ✅ | `LocatePaymentMethodUseCaseImpl` imports `ExternalPaymentMethodQuery` (port, in `application/ports/`) and `PaymentMethodProjection` (in `infrastructure/projection/`). Per AGENTS.md §2.1 exception clause + ADR-005 §"Reference-data projections", reference-data projection types MAY be returned by ports — the exception is documented, not a violation. |
| 3 | `@Entity` outside `infrastructure/` | ✅ | `PaymentMethodsEntity` lives under `infrastructure/external/wingest/paymentmethod/entity/`. |
| 4 | Use case returns JPA entity | ✅ | Use case returns `PaymentMethodProjection` (record in `infrastructure/projection/`). The adapter maps `PaymentMethodsEntity → PaymentMethodProjection` before returning from the port. |
| 5 | `@Autowired` on field | ✅ | Constructor injection only (AGENTS.md §3). |
| 6 | Port declared in `infrastructure/` | ✅ | Port is `application/ports/ExternalPaymentMethodQuery`; adapter is `infrastructure/external/wingest/paymentmethod/repository/WingestPaymentMethodQueryAdapter`. |
| 7 | `app/` contains business rules | ✅ | Unchanged. `app/` only wires beans; `SharedConfiguration` provides both `LocatePostalCodeUseCase` (existing) and `LocatePaymentMethodUseCase` (new). |
| 8 | Reference-data lookup modelled as domain VO instead of projection | ✅ | `PaymentMethodProjection` lives in `infrastructure/projection/` per ADR-005 §"Reference-data projections". No `payment-method`/`formaPago` shape appears in `domain/valueobjects/`. |

All 8 diagnostics pass — the change is clean by construction because it inherits the
8/8 scoring from the precedent (P-§3.3) and adds no new dependency direction.

---

## 4. Port contract — `ExternalPaymentMethodQuery`

```java
package com.digalco.erp.shared.application.ports;

import com.digalco.erp.shared.infrastructure.projection.PaymentMethodProjection;
import java.util.Optional;

/**
 * ERP-agnostic port for the {@code payment-method-lookup} capability. Returns
 * the reference-data projection directly — a database-row shape, not a
 * domain value object — because the lookup is a read-only fetch of
 * external reference data, not a domain operation (per AGENTS.md §2.1
 * exception clause and ADR-005 reference-data projections).
 * <p>
 * Single method (NOT three, like {@code ExternalPostalCodeQuery}) because
 * the {@code forpag.DES} column is clean: no {@code E}-letter prefix
 * history, no dirty-data variant, no cascade needed. The single-step
 * contract preserves SQLpyme-readiness: a future REST adapter implements
 * it as one HTTP call + a Java post-filter.
 * <p>
 * Hard contract: the port signature uses ONLY domain / standard-library
 * types — {@code String name} in, {@code Optional<PaymentMethodProjection>}
 * out. No {@code String[]}, no JPA annotations, no Spring annotations,
 * no SQL fragments (no {@code LIKE}, no {@code WHERE}, no {@code UPPER(}).
 * The use case handles validation and the {@code Optional → Result} lift.
 */
public interface ExternalPaymentMethodQuery {

    Optional<PaymentMethodProjection> findByName(String name);
}
```

### 4.1 ADR-005 reasoning (cite, do not duplicate)

Per ADR-005 §"Reference-data projections" + §"Why ports do NOT wrap reference-data reads in
`Result<T, E>`" (parallel reasoning to P-§5.1): the port returns `Optional<...Projection>`
directly. Framework failures from the adapter (JDBC / JPA / REST) propagate as unchecked
exceptions; the HTTP layer's `@RestControllerAdvice` chain translates them to 503.
The use case's only job is to lift the **business** outcome (`Optional.empty()` =
"not found in the reference table") into `Result.error(NotFound)`.

### 4.2 Verification anchors (for `sdd-verify` + code review)

| # | Anchor | Maps to REQ |
|---|---|---|
| 1 | `grep -rn '@Query\|@Repository\|@Component' shared/src/main/java/com/digalco/erp/shared/application/ports/ExternalPaymentMethodQuery.java` returns empty | REQ-PML-5 |
| 2 | `grep -rn 'import org.springframework\|import jakarta.persistence' shared/src/main/java/com/digalco/erp/shared/application/ports/ExternalPaymentMethodQuery.java` returns empty | REQ-PML-5 |
| 3 | `grep -c 'Optional<PaymentMethodProjection>' shared/src/main/java/com/digalco/erp/shared/application/ports/ExternalPaymentMethodQuery.java` returns `2` (one in import, one in method signature) — only one method | REQ-PML-5 |
| 4 | `grep -rn 'save\|delete\|upsert\|merge\|persist' shared/src/main/java/com/digalco/erp/shared/application/ports/ExternalPaymentMethodQuery.java` returns empty | REQ-PML-6 |

---

## 5. Use-case orchestration — `LocatePaymentMethodUseCase`

### 5.1 Interface

```java
package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.infrastructure.projection.PaymentMethodProjection;
import com.digalco.erp.shared.result.Result;

/**
 * Cross-module entry point for the {@code payment-method-lookup} capability.
 * Given a payment-method name, returns the matching
 * {@link PaymentMethodProjection} (forpag, des, recimp) or a structured error.
 * <p>
 * Concrete orchestrator: {@link LocatePaymentMethodUseCaseImpl}, wired by
 * {@code SharedConfiguration} via constructor injection of the
 * {@code ExternalPaymentMethodQuery} port. The use case will be consumed by
 * the customer / provider / sales / purchasing business modules when they
 * synchronize entities that carry a {@code FORPAG char(2)} sink column
 * (RF-4, RF-5, RF-7, RF-8).
 * <p>
 * The {@code name} argument is a raw {@code String} (no VO wrapper) — the
 * use case does not own business rules for "what constitutes a valid
 * payment-method name"; Datom is the gatekeeper (ADR-001 §2.2), and the
 * bridge just passes the operator-typed value through. The use case
 * performs a defensive null/blank guard and returns
 * {@link PaymentMethodError.Validation} when the caller bypasses the
 * input validation layer (per REQ-PML-10, mirroring T-C9 of postal codes).
 */
public interface LocatePaymentMethodUseCase {

    Result<PaymentMethodProjection, PaymentMethodError> locate(String name);
}
```

### 5.2 Implementation (`LocatePaymentMethodUseCaseImpl`)

```java
package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.ports.ExternalPaymentMethodQuery;
import com.digalco.erp.shared.infrastructure.projection.PaymentMethodProjection;
import com.digalco.erp.shared.result.Result;
import java.util.Optional;

/**
 * Spring-free single-step orchestrator for the {@code payment-method-lookup}
 * capability. Single port invocation, no cascade (the {@code forpag} table
 * has no dirty-data variant to compensate for; the precedent's 3-step
 * cascade is reduced to 1 step per ADR-005 §6 + user decision 2026-09-22).
 * <p>
 * Decision tree (per REQ-PML-1, REQ-PML-2, REQ-PML-10):
 * <ol>
 *   <li>Defensive guard: {@code name == null} OR {@code name.isBlank()}
 *       short-circuits to {@link PaymentMethodError.Validation} WITHOUT
 *       touching the port (verified via {@code verify(query, never())}).</li>
 *   <li>Delegate to the port: {@code query.findByName(name)}.</li>
 *   <li>Lift the result: {@code Optional.of(p)} &rarr; {@code Result.Ok(p)};
 *       {@code Optional.empty()} &rarr; {@code Result.Error(NotFound(name))}.</li>
 * </ol>
 * <p>
 * Framework failures from the adapter (JDBC / JPA / HTTP) propagate as
 * unchecked exceptions; this use case is Spring-free and does not translate
 * them. The HTTP layer's {@code @ExceptionHandler} chain translates them
 * to 503 (mirrors P-§5.2).
 * <p>
 * <strong>Spring-free</strong>: no {@code @Service}, no {@code @Autowired},
 * no framework imports. Constructor-injected
 * {@link ExternalPaymentMethodQuery}; wired by
 * {@code SharedConfiguration}.
 */
public final class LocatePaymentMethodUseCaseImpl implements LocatePaymentMethodUseCase {

    private final ExternalPaymentMethodQuery query;

    public LocatePaymentMethodUseCaseImpl(ExternalPaymentMethodQuery query) {
        this.query = query;
    }

    @Override
    public Result<PaymentMethodProjection, PaymentMethodError> locate(String name) {
        // (1) Defensive guard — REQ-PML-10
        if (name == null || name.isBlank()) {
            return new Result.Error<>(
                new PaymentMethodError.Validation("paymentMethod name is required"));
        }

        // (2) Delegate to the port (single step; no cascade)
        Optional<PaymentMethodProjection> hit = query.findByName(name);

        // (3) Lift Optional → Result
        return hit.<Result<PaymentMethodProjection, PaymentMethodError>>map(Result.Ok::new)
                  .orElseGet(() -> new Result.Error<>(
                      new PaymentMethodError.NotFound(name)));
    }
}
```

### 5.3 `PaymentMethodError` sealed type

Mirrors `PostalCodeError` (P-§5.3). Three closed variants.

```java
public sealed interface PaymentMethodError
        permits PaymentMethodError.NotFound,
                PaymentMethodError.Validation,
                PaymentMethodError.Technical {

    /** Lookup returned empty — the payment-method name really does not exist. */
    record NotFound(String name) implements PaymentMethodError { }

    /** Caller-supplied input that the input validation layer should have rejected. */
    record Validation(String message) implements PaymentMethodError { }

    /** Port returned a framework failure (reserved for future ports that opt back in). */
    record Technical(String message) implements PaymentMethodError { }
}
```

| Variant | Triggered by | HTTP layer translation | Why this variant |
|---|---|---|---|
| `NotFound(name)` | `Optional.empty()` from the port | 404 / 422 with `"forma de pago 'X' no existe en el ERP Externo"` | Distinct from framework failure — legitimate business outcome (REQ-PML-2). The `name` field carries the requested value for the diagnostic message. |
| `Validation(message)` | `name == null` or `name.isBlank()` (defensive guard) | 400 / 422 | Mirrors `PostalCodeError.Validation` — caller-supplied invalid input (REQ-PML-10). |
| `Technical` | (Reserved — port returns `Optional`, not `Result`; never emitted today) | (would be 503) | Kept in the sealed hierarchy so a future port that opts back into `Result`-wrapped semantics can reuse it without breaking the contract (P-§5.3 precedent). |

---

## 6. JPA entity mirror — `PaymentMethodsEntity`

### 6.1 Column mapping

| DDL column | Java field | Type | Annotations | Rationale |
|---|---|---|---|---|
| `FORPAG char(2)` (PK) | `forpag` | `String` | `@Id`, `@Column(name="FORPAG", length=2, nullable=false)`, `@Convert(TrimmedStringConverter.class)` | Natural PK (no `@GeneratedValue` — Datom supplies the value when it lands). Trims `char(2)` padding on read AND write. |
| `DES varchar(100)` | `des` | `String` | `@Column(name="DES", length=100, nullable=false)` | No `@Convert` — `varchar` MUST NOT trim (mirror P-§6.1 postal-codes precedent). |
| `RECIMP bit` | `recimp` | `boolean` | `@Column(name="RECIMP", nullable=false)` | Boolean → `bit` mapping (Hibernate handles the conversion). See §6.3 verification. |

### 6.2 Excluded columns (REQ-PML-7)

The entity MUST NOT declare JPA fields for `uts`, `TS`, or `IDRECNO`. These
Wingest-internal bookkeeping columns are not part of the bridge's view of the
row and must stay invisible to the projection. Verified at IT time by
`PaymentMethodsEntityMappingIT#excludedColumnsAbsentFromGeneratedSQL` using
`SqlCapture` (P-§7.2 scenario 6; mirrors the postal-codes IT).

### 6.3 `RECIMP bit` mapping verification (design-phase concern)

`bit` is a MSSQL-native type. Hibernate's default mapping for a Java `boolean` field
is a portable SQL `BOOLEAN` (or `BIT(1)`). On H2 `MODE=MSSQLServer`:

- H2 supports `BIT` as an alias for `BOOLEAN`; the dialect handles the conversion
  transparently in both directions.
- The IT scenario `recimpTrueAndFalseRoundTrip` persists a row with `RECIMP=true`
  and another with `RECIMP=false`, reads them back, and asserts the boolean
  round-trips exactly (no `null` coercion, no truthy-string coercion).

**Fallback** (if H2 mapping fails despite the default behaviour): wrap the field
in a `@Convert(BooleanToBitConverter.class)` (or simply store as `Boolean` if
Hibernate handles it — mirror customer precedent at
`customer/.../entity/CustomerEntity.java` which maps MSSQL `BIT` columns to
`boolean` Java fields with no converter). Document the fallback choice in
the IT scenario's javadoc if it triggers.

### 6.4 Constructor + accessors

Mirror `PostalCodesEntity` (P-§6.1): no-arg constructor sets safe defaults (`""` for
`String`, `false` for `boolean`) so the entity is valid out-of-the-box. Getters +
setters for the 3 fields, named `getForpag/setForpag`, `getDes/setDes`,
`getRecimp/setRecimp`.

---

## 7. Spring Data derived query — `findFirstByDesIgnoreCase`

### 7.1 Repository

```java
package com.digalco.erp.shared.infrastructure.external.wingest.paymentmethod.repository;

import com.digalco.erp.shared.infrastructure.external.wingest.paymentmethod.entity.PaymentMethodsEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

/**
 * Spring Data JPA interface for the {@code forpag} table. The
 * payment-method lookup is a SINGLE derived query &mdash; no cascade, no
 * JPQL, no native SQL, no {@code @Query}.
 * <p>
 * The {@code IgnoreCase} keyword tells Spring Data's derived-query
 * translator to wrap the column in {@code UPPER(...)} (or equivalent,
 * dialect-dependent) so the match is case-insensitive. This is the
 * idiomatic way to express "WHERE UPPER(des) = UPPER(?)" without
 * composing SQL fragments by hand.
 * <p>
 * The {@code findFirstBy...} prefix limits the result to one row
 * ({@code LIMIT 1} semantics). This is safe because {@code DES} is
 * unique in production Wingest (content fact, user-confirmed
 * 2026-09-22; documented in {@code WingestPaymentMethodQueryAdapter}
 * javadoc as a precedent assumption).
 */
public interface PaymentMethodsJpaRepository extends JpaRepository<PaymentMethodsEntity, String> {

    Optional<PaymentMethodsEntity> findFirstByDesIgnoreCase(String des);
}
```

### 7.2 Spring Data parser behaviour

Spring Data's derived-query parser translates `findFirstByDesIgnoreCase` to a query
of the form (dialect-dependent; H2 `MODE=MSSQLServer` shown):

```sql
SELECT p FROM PaymentMethodsEntity p
WHERE UPPER(p.des) = UPPER(?)
LIMIT 1
```

- `IgnoreCase` → dialect-specific case-folding on both sides (H2: `UPPER(...)`; MSSQL:
  equivalent expression given the column's collation `SQL_Latin1_General_CP1_CI_AS`
  is already case-insensitive; the `UPPER()` wrap is a defensive no-op on production).
- `findFirstBy` → `LIMIT 1`.
- No `@Query` annotation, no `LIKE` clause, no `CONCAT` call — the body of the
  adapter has zero SQL-shaped strings, which is exactly what the
  `adapterNeverComposesSql` reflection test pins.

### 7.3 `adapterNeverComposesSql` reflection test (REQ-PML-9)

Mirrors `WingestPostCodeQueryAdapterTest#adapterNeverComposesSql` (P-§7.3 scenario 7).
The test reads the adapter source file as text and asserts it contains NONE of:

- `SELECT` (no raw SQL).
- `LIKE` (no prefix matching).
- `UPPER(` (no manual case-folding — `IgnoreCase` lives in the derived-query name).
- `createQuery` / `createNativeQuery` (no `EntityManager` usage).
- `@Query` / `@org.springframework.data.jpa.repository.Query` (annotation absence
  also pinned by reflection on the adapter class's declared methods).

The test runs as part of `./mvnw -pl shared test` (green). A future SQLpyme
implementation SHALL NOT have to mirror any of the Wingest SQL fragments because
none exist in the adapter or the port.

---

## 8. Projection + mapper

### 8.1 `PaymentMethodProjection` (record)

```java
package com.digalco.erp.shared.infrastructure.projection;

/**
 * Read-only projection of one {@code forpag} row: Wingest code (char(2)),
 * payment-method name (varchar(100)), imputation flag (bit). Returned by
 * {@code ExternalPaymentMethodQuery} adapters when the lookup resolves to
 * a row.
 * <p>
 * Lives in {@code infrastructure/projection/}, NOT
 * {@code domain/valueobjects/} &mdash; it is a database projection, not a
 * domain value object. Reference data does not belong in {@code domain/}
 * because its origin and invariants come from the external ERP, not from
 * the bridge's own business rules (per AGENTS.md §2.1 exception clause +
 * ADR-005 reference-data projections).
 * <p>
 * Three components in the documented order (REQ-PML-4):
 * <ol>
 *   <li>{@code forpag} &mdash; Wingest code (trimmed on read by
 *       {@code TrimmedStringConverter}).</li>
 *   <li>{@code des} &mdash; payment-method name.</li>
 *   <li>{@code recimp} &mdash; imputation flag (boolean).</li>
 * </ol>
 * The component order and types are stable; widening the record later
 * (adding new components for downstream consumers) is a non-breaking
 * change because record components are accessed by name.
 *
 * @param forpag Wingest payment-method code (non-null, trimmed, length 2)
 * @param des    payment-method name (non-null)
 * @param recimp imputation flag (boolean)
 */
public record PaymentMethodProjection(
        String forpag,
        String des,
        boolean recimp) {
}
```

### 8.2 `PaymentMethodsEntityMapper` (static only)

Mirrors `PostalCodesEntityMapper` (P-§6.4). One static method (`toProjection`), no
`toJpa` (reference data is read-only). Two-layer defensive trim (`forpag` cannot
carry `@Convert` because it is the `@Id` field — JPA constraint — so the mapper
trims defensively as the last step).

```java
package com.digalco.erp.shared.infrastructure.external.wingest.paymentmethod.mapper;

import com.digalco.erp.shared.infrastructure.external.wingest.paymentmethod.entity.PaymentMethodsEntity;
import com.digalco.erp.shared.infrastructure.projection.PaymentMethodProjection;

/**
 * Pure static mapper between {@link PaymentMethodsEntity} (JPA mirror) and
 * {@link PaymentMethodProjection} (reference-data projection).
 * <p>
 * Spring-free, no Lombok, no annotations. One static method: {@link #toProjection}.
 * <h2>Why no {@code toJpa}?</h2>
 * The {@code forpag} table is reference data &mdash; the bridge never writes
 * to it. The mapper therefore projects entity &rarr; projection only.
 * <h2>Trim happens at TWO layers (per P-§6.4 precedent)</h2>
 * <ol>
 *   <li>The JPA {@code TrimmedStringConverter} trims {@code FORPAG char(2)}
 *       on read and write &mdash; but it CANNOT be applied to
 *       {@code @Id}-annotated fields (JPA constraint).</li>
 *   <li>This mapper trims defensively as the last step on
 *       {@link #toProjection} &mdash; protecting both the direct
 *       unit-test instantiation path (no JPA in play) and the {@code forpag}
 *       {@code @Id} field that bypasses the converter.</li>
 * </ol>
 */
public final class PaymentMethodsEntityMapper {

    private PaymentMethodsEntityMapper() { /* utility class */ }

    public static PaymentMethodProjection toProjection(PaymentMethodsEntity e) {
        String forpag = safeTrim(e.getForpag());
        return new PaymentMethodProjection(
                forpag,
                e.getDes(),
                e.isRecimp());
    }

    private static String safeTrim(String value) {
        return value == null ? null : value.trim();
    }
}
```

---

## 9. Configuration wiring — `SharedConfiguration.java`

`SharedConfiguration` gains a **second `@Bean` method** alongside the existing
`locatePostalCodeUseCase` (P-§9). No `@ConditionalOnProperty`, no `application-wingest.yml`
— those land in the deferred `wingest-payment-methods-adapter` follow-up.

```java
package com.digalco.erp.shared.infrastructure.config;

import com.digalco.erp.shared.application.ports.ExternalPaymentMethodQuery;
import com.digalco.erp.shared.application.ports.ExternalPostalCodeQuery;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCaseImpl;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring wiring for cross-module use cases in the {@code shared} module.
 * Two use cases today, both constructor-injected with their respective
 * ports. Each {@code @Bean} is plain &mdash; no {@code @ConditionalOnProperty}
 * &mdash; so unit and IT tests can wire them directly via {@code @Import}.
 * The deferred {@code wingest-payment-methods-adapter} follow-up adds
 * the property-based selection mechanism (per ADR-005 §2(c)).
 */
@Configuration
public class SharedConfiguration {

    @Bean
    public LocatePostalCodeUseCase locatePostalCodeUseCase(ExternalPostalCodeQuery query) {
        return new LocatePostalCodeUseCaseImpl(query);
    }

    @Bean
    public LocatePaymentMethodUseCase locatePaymentMethodUseCase(ExternalPaymentMethodQuery query) {
        return new LocatePaymentMethodUseCaseImpl(query);
    }
}
```

The delta to the existing file is **+1 import + 1 method** (~10 LoC). The Spring context
boot test (`./mvnw -pl app compile` + `./mvnw -pl shared verify`) proves the wiring
does not break the app context.

---

## 10. Test strategy (strict TDD per AGENTS.md §5)

### 10.1 Behaviour groups

| Group | Test class | Behaviors pinned | Maps to REQ |
|---|---|---|---|
| Projection | `PaymentMethodProjectionTest` | (1) full constructor round-trip; (2) record equality semantics; (3) null `forpag` / null `des` → NPE on construction. (4) boolean `recimp` round-trips both `true` and `false`. ~4 tests. | REQ-PML-4 |
| Mapper | `PaymentMethodsEntityMapperTest` | (1) maps all 3 entity columns to the projection record; (2) defensive trim on `forpag` (entity with `"00  "` → projection `"00"`); (3) `recimp=true` and `recimp=false` both project correctly. ~3 tests. | REQ-PML-4, REQ-PML-7 |
| Use case | `LocatePaymentMethodUseCaseImplTest` | (1) hit → `Ok` with single port invocation; (2) miss → `Error(NotFound(name))` carrying the requested name; (3) null name → `Error(Validation)`, port NEVER invoked; (4) blank name (`"   "`) → `Error(Validation)`, port NEVER invoked; (5) empty name (`""`) → `Error(Validation)`, port NEVER invoked; (6) framework exception on the port propagates unchecked, use case does NOT translate. ~6 tests. | REQ-PML-1, REQ-PML-2, REQ-PML-10 |
| Adapter | `WingestPaymentMethodQueryAdapterTest` | (1) `findByName("30-day Receipt")` → delegates to `findFirstByDesIgnoreCase("30-day Receipt")` → returns `Optional.of(PaymentMethodsEntityMapper.toProjection(entity))`; (2) repo returns `Optional.empty()` → adapter returns `Optional.empty()`; (3) repo throws `DataAccessException` → adapter propagates unchecked; (4) `adapterNeverComposesSql` reflection test (zero `@Query`/`SELECT`/`LIKE`/`UPPER(`/`createQuery`). ~4 tests. | REQ-PML-5, REQ-PML-6, REQ-PML-9 |
| IT (H2) | `PaymentMethodsEntityMappingIT` (`@DataJpaTest`, H2 `MODE=MSSQLServer`) | (1) context boots with H2 + JPA + entity scan; (2) 3-column round-trip (FORPAG/DES/RECIMP); (3) `RECIMP=true` and `RECIMP=false` both round-trip exactly; (4) case-insensitive match (`"30-day Receipt"` matches `"30-DAY RECEIPT"` via `IgnoreCase`); (5) excluded columns (`uts`, `TS`, `IDRECNO`) absent from generated INSERT SQL (uses `SqlCapture`). ~5 tests. | REQ-PML-7, REQ-PML-8, REQ-PML-3 |

**Total**: ~22 tests (production + IT + adapter + use case). LoC estimate mirrors the
proposal §12 breakdown (~720 LoC total — see §12 review workload forecast).

### 10.2 TDD order (RED → GREEN → REFACTOR)

Per AGENTS.md §5 + the work-unit-commits skill:

1. **RED**: write `PaymentMethodProjectionTest`, `PaymentMethodsEntityMapperTest`,
   `PaymentMethodsEntityMappingIT` (entity + IT only) before any production code.
2. **GREEN**: implement `PaymentMethodProjection`, `PaymentMethodsEntity`, `PaymentMethodsEntityMapper`.
3. **RED**: write `LocatePaymentMethodUseCaseImplTest` (Mockito on port) before
   `LocatePaymentMethodUseCaseImpl`.
4. **GREEN**: implement `LocatePaymentMethodUseCase`, `LocatePaymentMethodUseCaseImpl`, `PaymentMethodError`.
5. **RED**: write `WingestPaymentMethodQueryAdapterTest` (Mockito + reflection) before
   `WingestPaymentMethodQueryAdapter`.
6. **GREEN**: implement `PaymentMethodsJpaRepository`, `WingestPaymentMethodQueryAdapter`.
7. **MODIFY**: add the `@Bean` method to `SharedConfiguration`. Compile-only
   verification (`./mvnw -pl app compile` + `./mvnw -pl shared verify`).

### 10.3 Test fixtures

- **Payment-method names**: `"30-day Receipt"`, `"Bank transfer"`, `"Direct debit"`, `"Cash on delivery"` (mirror proposal §5.5).
- **FORPAG codes**: `"00"`, `"01"`, `"02"`, `"03"`.
- **Mixed casing**: `"30-DAY RECEIPT"`, `"bank Transfer"` (verifies `IgnoreCase`).
- **RECIMP values**: at least one row with `true` and one with `false` to exercise both code paths in the IT.

### 10.4 Test infrastructure reuse

Zero new test infrastructure files. All four shared test resources
(`SharedJpaTestConfiguration`, `application-test.yml`, `logback-test.xml`, `SqlCapture`)
are reused byte-for-byte from `wingest_postal_codes` (P-§7.2, P-§7.4).

---

## 11. Edge cases & error mapping

### 11.1 Input edge cases (use case boundary)

| Input | Use case response | Port invocation | HTTP-layer expectation |
|---|---|---|---|
| `null` | `Result.error(Validation("paymentMethod name is required"))` | NEVER invoked (Mockito `verify(query, never()).findByName(any())`) | 400 / 422 |
| `""` (empty) | `Result.error(Validation("paymentMethod name is required"))` | NEVER invoked | 400 / 422 |
| `"   "` (whitespace-only, `String.isBlank() == true`) | `Result.error(Validation("paymentMethod name is required"))` | NEVER invoked | 400 / 422 |
| `" 30-day Receipt "` (leading/trailing whitespace, non-blank) | Passes raw to port (NO trim, NO normalisation); port handles case-folding via `IgnoreCase` | `findByName(" 30-day Receipt ")` invoked once | 200 on hit, 404/422 on miss |
| `"30-day Receipt"` (normal hit) | `Result.ok(PaymentMethodProjection)` | `findByName("30-day Receipt")` invoked once | 200 |
| `"Obsolete Payment Method"` (no row in `forpag`) | `Result.error(NotFound("Obsolete Payment Method"))` carrying the requested name | `findByName("Obsolete Payment Method")` invoked once | 404 / 422 with diagnostic `"forma de pago 'Obsolete Payment Method' no existe en el ERP Externo"` |

### 11.2 Output edge cases (adapter boundary)

| Scenario | Adapter response | Notes |
|---|---|---|
| `forpag` row matches exactly (`DES='30-day Receipt'`, `FORPAG='00'`, `RECIMP=true`) | `Optional.of(PaymentMethodProjection("00", "30-day Receipt", true))` | Happy path |
| `forpag` row matches with different casing (`DES='30-DAY RECEIPT'`) | `Optional.of(PaymentMethodProjection("00", "30-DAY RECEIPT", true))` | `IgnoreCase` derived query handles case-folding; the projection returns the **stored** casing, not the input casing |
| `forpag` row matches with leading/trailing whitespace stored in `char(2)` PK (`FORPAG='00 '`) | `Optional.of(PaymentMethodProjection("00", "30-day Receipt", true))` | Two-layer trim: `TrimmedStringConverter` at JDBC boundary + defensive trim in mapper |
| No row matches | `Optional.empty()` | Use case lifts to `NotFound(name)` |
| Adapter throws `DataAccessException` (JDBC down) | Propagates unchecked (NOT translated to `Result.error`) | HTTP layer's `@RestControllerAdvice` translates to 503; use case stays Spring-free |

### 11.3 Edge case NOT modelled (deliberate)

- **Duplicates in production** (two `forpag` rows with the same `DES`): the user
  confirmed uniqueness on 2026-09-22 (proposal §1). `findFirstByDesIgnoreCase` returns
  one arbitrarily. If duplicates ever appear in production, escalate to Approach B
  (proposal §3.1) which adds a list-based port + `Ambiguous` variant. **No
  defensive code in this change** (proposal risk #1).

---

## 12. Risk mitigations

The 10 risks from the proposal (`openspec/wingest_payment_methods/proposal.md` §7) are
addressed by the design as follows. Each row references the originating REQ and the
mitigation that propagates to `sdd-tasks` + RED tests.

| # | Risk (from proposal §7) | Likelihood | Design mitigation |
|---|---|---|---|
| 1 | `DES` is NOT unique in production (DDL has no `UNIQUE(DES)`) | LOW | User-confirmed 2026-09-22. Javadoc on `WingestPaymentMethodQueryAdapter.findByName(...)` records the uniqueness assumption + links to this design. If duplicates ever observed, escalate to Approach B — no port-signature change needed, just use case + adapter body. (REQ-PML-1.) |
| 2 | Case sensitivity of `DES` (MSSQL default `SQL_Latin1_General_CP1_CI_AS`) | LOW | `findFirstByDesIgnoreCase` Spring Data derived query — wraps column in `UPPER(...)` (dialect-dependent). IT scenario `caseInsensitiveMatch` pins case-insensitive behaviour against H2 `MODE=MSSQLServer` (REQ-PML-3 + §10.1 row 5). |
| 3 | Collation divergence between H2 IT and production MSSQL | LOW | Same precedent as P-§10.2: the derived query normalises at the SQL boundary (`UPPER(p.des) = UPPER(?)`) — works identically on MSSQL `SQL_Latin1_General_CP1_CI_AS` and on H2 `MODE=MSSQLServer`. If divergence observed, apply explicit `UPPER()` wrap (no port or use case change). |
| 4 | Projection field set too narrow | LOW–MEDIUM | Projection ships with 3 fields (`FORPAG`, `DES`, `RECIMP`) — `RECIMP` included preemptively per user 2026-09-22. Projection is a `record`, additive — widening later is non-breaking (REQ-PML-4). |
| 5 | Future consumer use cases (RF-4/5/7/8) not in scope | MEDIUM | Out of scope per launch prompt. Use case ships WITHOUT a caller, exercised by Spring context startup + the ~6 unit-test scenarios. End-to-end coverage lands with the first consumer change (parallels `wingest-postal-codes-adapter`). |
| 6 | MSSQL driver not yet wired (AGENTS.md §6.2) | LOW (precedent-managed) | Mirrors postal-codes precedent exactly. Production wiring deferred to `wingest-payment-methods-adapter` follow-up. H2 IT covers the contract (REQ-PML-8). |
| 7 | Adapter precedence at startup (`@Component` without `@ConditionalOnProperty`) | LOW | Same precedent as P-§11.7. Javadoc note on `WingestPaymentMethodQueryAdapter` records the precedence contract. Deferred production-wiring follow-up owns the `@ConditionalOnProperty` swap. |
| 8 | Naming clash with deferred `FormaPago` / `PaymentMethod` domain VO | LOW | Output is `PaymentMethodProjection` (in `infrastructure/projection/`); port is `ExternalPaymentMethodQuery`; use case is `LocatePaymentMethodUseCase`. Any future domain VO can be `PaymentMethod` / `FormaPago` in `domain/valueobjects/`. No collision; ADR-005 §6 explicitly separates domain types from reference-data projections (REQ-PML-4). |
| 9 | No `@Component` qualifier in the consumer module's autowiring | LOW | ADR-005 §3 — the business module injects the **use case** (`LocatePaymentMethodUseCase`), not the port. One `LocatePaymentMethodUseCase` bean regardless of which ERP adapter is wired. Mirrors postal-codes precedent. |
| 10 | `RECIMP bit` mapping in H2 | LOW | IT scenario `recimpTrueAndFalseRoundTrip` pins round-trip for both `true` and `false`. If H2 mapping fails, fallback to `@Convert(BooleanToBitConverter.class)` or store as `Boolean` via Hibernate default (precedent from customer entity). |

---

## 13. ADRs / deviations

### 13.1 No new ADR

This change does NOT propose a new ADR. The structural pattern (single-method reference-data
projection under `shared/`) is **already locked by**:

- **ADR-005 §"Reference-data projections"** + §6 review criteria — explicitly lists
  `payment-methods/` as the second qualifying cross-module subtree after `postal-codes/`.
- **AGENTS.md §2.1 exception clause** — authorises ports to return projection types from
  `infrastructure/projection/`.
- **`skills/clean-architecture/SKILL.md` §5** — operational encoding of the pattern; cites
  payment methods as the next cross-module auxiliary lookup.

The only "deviation" from the precedent is **one port method instead of three** (§0.1),
which is the **express purpose** of citing ADR-005 §6 review criteria — payment methods
were listed there as a single-step example precisely because the `forpag` table has no
dirty-data variant.

### 13.2 Deviations from postal-codes precedent (recap of §0.1)

| Deviation | Justification | ADR cite |
|---|---|---|
| Single port method (vs three cascade methods) | `forpag.DES` is `varchar(100)`, no dirty-data variant | ADR-005 §6 + user decision 2026-09-22 |
| No domain VOs (`Country` / `PostalCode` / `PaymentMethod`) | Datom owns input validation; raw `String` is the precedent (T-C9 of postal-codes) | ADR-001 §2.2 + P-§4.3 |
| 3-field projection (vs 5-field) | Minimum that delivers the bridge's need (code + name + forward-looking flag) | REQ-PML-4 + proposal §3.1 decision 5 |

No deviation requires an ADR amendment.

---

## 14. Open questions for `sdd-tasks`

None. All blocking questions from the exploration have been resolved by the proposal +
spec + this design:

- **Approach A confirmed** (single-method port, `findFirstByDesIgnoreCase`) — proposal §3.1, user 2026-09-22.
- **`DES` uniqueness confirmed** in production Wingest — proposal §1, user 2026-09-22. Recorded in adapter javadoc + risk #1.
- **Cross-module consumers OUT OF SCOPE** — proposal §3.2, launch prompt.
- **H2 `MODE=MSSQLServer` for IT, no production DataSource** — REQ-PML-8, AGENTS.md §6.2.
- **`RECIMP bit` mapping** is verified by the IT scenario in §10.1; fallback documented in §6.3 + risk #10.

The non-blocking cosmetic notes for `sdd-tasks` to pick up (mirroring P-§16):

- Confirm exact `@Convert` annotation ordering on `FORPAG` (cosmetic — `@Id` vs
  `@Convert` precedence is not observable).
- Confirm the `findFirstByDesIgnoreCase` method-name spelling (Spring Data accepts
  `findFirstBy` and `findTop1By`; the precedent uses `findFirstBy`).
- Confirm the H2 `MODE=MSSQLServer` schema accepts `BIT` columns for `RECIMP`; if it
  fails, apply the `BooleanToBitConverter` fallback documented in §6.3.

---

## 15. Sequence / structural diagrams

### 15.1 Sequence diagram (high-level reuse of §1.1)

See §1.1 above for the full mermaid sequence diagram of the lookup flow:
`Caller → UseCase → Port → Adapter → Spring Data → JPA → forpag`.

### 15.2 Component diagram (ASCII)

```
                       (future SyncXxxUseCaseImpl — RF-4/5/7/8)
                                    │
                                    │  injects LocatePaymentMethodUseCase
                                    ▼
        ┌──────────────────────────────────────────────────────────────┐
        │ application/usecase/                                          │
        │   LocatePaymentMethodUseCase      (interface)                │
        │   LocatePaymentMethodUseCaseImpl  (Spring-free orchestrator) │
        │   PaymentMethodError              (sealed: NotFound|         │
        │                                     Validation|Technical)     │
        │                                                              │
        │ application/ports/                                            │
        │   ExternalPaymentMethodQuery      (1 method:                 │
        │     Optional<PaymentMethodProjection> findByName(String))    │
        └──────────────────────────────────────────────────────────────┘
                                    │
                                    │ implements
                                    ▼
        ┌──────────────────────────────────────────────────────────────┐
        │ infrastructure/external/wingest/paymentmethod/                │
        │   repository/                                                │
        │     PaymentMethodsJpaRepository   (Spring Data — 1 derived    │
        │       findFirstByDesIgnoreCase)                                │
        │     WingestPaymentMethodQueryAdapter (@Component — NO        │
        │       @Query, NO JPQL, NO @ConditionalOnProperty)            │
        │   entity/                                                    │
        │     PaymentMethodsEntity          (@Entity, 3 columns,       │
        │       @Id on FORPAG, @Convert on FORPAG)                      │
        │   mapper/                                                    │
        │     PaymentMethodsEntityMapper     (static toProjection,      │
        │       two-layer defensive trim)                              │
        │   converter/                                                 │
        │     TrimmedStringConverter        (REUSED from postal-codes) │
        │                                                              │
        │ infrastructure/projection/                                    │
        │   PaymentMethodProjection         (record: String forpag,    │
        │     String des, boolean recimp)                               │
        │                                                              │
        │ infrastructure/config/                                       │
        │   SharedConfiguration             (MODIFY: +1 @Bean method)  │
        └──────────────────────────────────────────────────────────────┘
                                    │
                                    │ (in deferred follow-up)
                                    ▼
                        [ MSSQL production DataSource — wired by
                          wingest-payment-methods-adapter change ]
```

### 15.3 Dependency direction (clean-architecture skill diagnostic 2)

```
domain/                    (unchanged in this change; no new files)
   ▲
   │  imports
application/usecase/       LocatePaymentMethodUseCase{,Impl}, PaymentMethodError
application/ports/         ExternalPaymentMethodQuery
   ▲
   │  imports (per AGENTS.md §2.1 exception clause: ports may return
   │  projection types from infrastructure/projection/)
infrastructure/
   ├── projection/         PaymentMethodProjection    ← EXCEPTION-CLAUSE PERMITTED
   ├── external/wingest/
   │    └── paymentmethod/   entity/, mapper/, repository/
   └── config/             SharedConfiguration
```

Arrows point **inward** (Clean Architecture rule: `infrastructure → application → domain`).
The exception-clause edge (`infrastructure/projection/ → application/ports/`) is the
ADR-005-documented carve-out for reference-data lookups; it is the only backward edge
and it is documented, audited, and tested.

---

## 16. Review workload forecast (per `sdd-tasks`)

Mirrors the proposal §13 forecast. Each row is the per-commit LoC estimate
(production + tests combined, excluding generated files). Per-commit budget: 400 lines.

| Commit | Production LoC | Test LoC | Total | Notes |
|---|---:|---:|---:|---|
| **C1** | `feat(shared,wingest-payment-methods): PaymentMethodsEntity + TrimmedStringConverter reuse + H2 mapping IT` | ~50 | ~150 | ~200 | Entity + reuse converter + entity mother + IT (5 scenarios). RED-first: `PaymentMethodsEntityMappingIT#1–5` written first. |
| **C2** | `feat(shared,wingest-payment-methods): PaymentMethodProjection + PaymentMethodsEntityMapper + unit tests` | ~30 | ~70 | ~100 | Projection record + static mapper + 2 unit-test files. RED-first. |
| **C3** | `feat(shared,wingest-payment-methods): ExternalPaymentMethodQuery + PaymentMethodError + LocatePaymentMethodUseCase + Impl + Mockito tests` | ~80 | ~200 | ~280 | Port + sealed type + use case interface + Spring-free orchestrator + 6 unit-test scenarios. RED-first. |
| **C4** | `feat(shared,wingest-payment-methods): PaymentMethodsJpaRepository + WingestPaymentMethodQueryAdapter + adapter tests + SharedConfiguration wiring` | ~50 | ~150 | ~200 | Spring Data derived query + `@Component` adapter + 4 adapter tests (including reflection test) + `@Bean` method. |
| **Total** | **~210** | **~570** | **~780** | Largest commit C3 at ~280 LoC — well under the 400-line budget. |

**Forecast: `Low`** — every commit is well under the 400-line review boundary.
**Chained PRs recommended: No** — single PR is sufficient (all commits slice cleanly
and the `ask-on-risk` delivery strategy applies to commit-level choices, not PR-level).
**Decision needed before apply: Yes** — user must confirm (a) the 3-field projection
shape is acceptable, (b) the `RECIMP bit` H2 mapping works as expected (design-phase
verification scenario `recimpTrueAndFalseRoundTrip`), (c) the chained-vs-single-PR
preference (proposal recommends chained per §13; this design's per-commit budget
analysis says single is sufficient — the orchestrator applies `ask-on-risk` to the
decision).

**400-line budget risk: Low** — every commit ≤ 280 LoC; total unified change ~780 LoC
fits in a single PR within the budget (or splits into 2 chained PR slices if the user
prefers — see proposal §13 "Slice 1" / "Slice 2" suggestion at ~360 / ~420 LoC).

---

## 17. Threat matrix

`N/A — no routing, shell, subprocess, VCS/PR automation, executable-file classification, or process-integration boundary. This change is a read-only reference-data projection adapter under `shared/infrastructure/external/wingest/paymentmethod/`; the only filesystem touch is H2 in-memory for IT. No external process invocation, no shell, no subprocess, no VCS automation, no executable-file classification, no routing decisions.`

(Per `sdd-design/SKILL.md` Step 2a: applicability-driven threat matrix is loaded only
for routing/shell/subprocess/VCS/process integration designs. This change has none.)

---

## Envelope (per `sdd-phase-common.md` Section D)

**Status**: success

**Executive Summary**: Design for `wingest_payment_methods` authored at
`openspec/wingest_payment_methods/design.md`. Mirrors `wingest_postal_codes/design.md`
1:1 with the only structural deviation being **one port method instead of three**
(single-step lookup, no cascade — `forpag.DES` has no dirty-data variant). Ships a
3-field projection (`FORPAG` + `DES` + `RECIMP`), one Spring Data derived query
(`findFirstByDesIgnoreCase`), zero `@Query` JPQL, zero production DataSource, zero
cross-module consumer wiring. ~780 LoC total, ~22 tests, every commit ≤ 280 LoC
(well under the 400-line review budget).

**Artifacts**:
- Written: `openspec/wingest_payment_methods/design.md` (this file).
- Read: `openspec/wingest_payment_methods/{proposal.md,explore.md,specs/payment-method-lookup/spec.md}`,
  `openspec/wingest_postal_codes/{design.md,spec.md}`,
  `docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md`,
  `skills/clean-architecture/SKILL.md`,
  `skills/_shared/{sdd-phase-common.md,openspec-convention.md}`,
  `shared/src/main/java/com/digalco/erp/shared/{infrastructure/projection/PostalCodeProjection.java,
  infrastructure/external/wingest/{repository/WingestPostCodeQueryAdapter.java,
  repository/PostalCodesJpaRepository.java, entity/PostalCodesEntity.java,
  mapper/PostalCodesEntityMapper.java, converter/TrimmedStringConverter.java},
  application/ports/ExternalPostalCodeQuery.java,
  application/usecase/{LocatePostalCodeUseCase.java, LocatePostalCodeUseCaseImpl.java, PostalCodeError.java},
  infrastructure/config/SharedConfiguration.java, result/Result.java}`,
  `shared/src/test/java/com/digalco/erp/shared/{infrastructure/external/wingest/{repository/WingestPostCodeQueryAdapterTest.java,
  mapper/PostalCodesEntityMapperTest.java, entity/PostalCodesEntityMappingIT.java,
  entity/PostalCodesEntityMother.java, SharedJpaTestConfiguration.java, testutil/SqlCapture.java},
  application/usecase/LocatePostalCodeUseCaseImplTest.java}`,
  `shared/src/test/resources/application-test.yml`,
  `AGENTS.md` §2.1, §4, §5, §6.

**Next Recommended**: `sdd-tasks` — design is structurally complete; the
~22-test breakdown + 4-commit forecast in §16 is the input for task planning. The
3 cosmetic open notes in §14 (`@Convert` annotation order, derived-query spelling,
`RECIMP bit` H2 verification) are picked up during apply, not blocked on tasks.

**Risks** (10 — full table in §12; top 3 by mitigation maturity):
- `DES` uniqueness is a content fact, not a schema fact — user-confirmed 2026-09-22 + javadoc-recorded. LOW likelihood.
- H2 collation divergence with production MSSQL `SQL_Latin1_General_CP1_CI_AS` — `IgnoreCase` derived query normalises at the SQL boundary; IT scenario pins behaviour. LOW likelihood.
- `RECIMP bit` H2 mapping (JPA `boolean` → H2 `BIT`) — verified by IT scenario `recimpTrueAndFalseRoundTrip`; fallback documented in §6.3. LOW likelihood.

**Skill Resolution**: `paths-injected` — 4 skills loaded per launch prompt
(`sdd-design`, `sdd-phase-common`, `openspec-convention`, `clean-architecture`).

---

## Key Learnings

1. The `wingest_payment_methods` design reuses the `wingest_postal_codes` structural template 1:1 with one deviation: a single port method instead of three cascade methods, justified by the `forpag.DES` column having no dirty-data variant.
2. Spring Data's `findFirstByDesIgnoreCase` derived query handles case-folding inside the derived-query translator; the adapter body has zero SQL-shaped strings, which keeps the `adapterNeverComposesSql` reflection test trivially green.
3. The `@Id`-annotated `FORPAG char(2)` field cannot carry `@Convert` (JPA constraint), so the two-layer trim pattern from `PostalCodesEntityMapper` (`TrimmedStringConverter` at JDBC boundary + defensive trim in mapper) is mandatory.
4. Excluded columns (`uts`, `TS`, `IDRECNO`) are pinned absent from generated INSERT SQL by `SqlCapture` — the same precedent as `PostalCodesEntityMappingIT#excludedColumnsAbsentFromGeneratedSQL`.
5. The reference-data projection pattern (ADR-005 §"Reference-data projections") is now extended to its second qualifying subtree (`payment-methods/` after `postal-codes/`), confirming the pattern's reuse value without requiring a new ADR.

---

*End of design. No code produced. Only `openspec/wingest_payment_methods/design.md` created.
No file outside `openspec/wingest_payment_methods/` was modified.*
