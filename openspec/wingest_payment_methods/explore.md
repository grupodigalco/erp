# Exploration: `wingest_payment_methods` — Payment Methods Lookup (Formas de Pago)

> **Status**: DRAFT (sdd-explore output, not yet a proposal)
> **Change**: `wingest_payment_methods`
> **Artifact store**: openspec (file-based)
> **Subsystem**: `shared/` module — gains a second `infrastructure/external/wingest/` subtree (`payment-methods/`)
> **Precedent**: `wingest_postal_codes` (shipped 2026-09-21, archived). T-C9 of that change locked the **reference-data projection** pattern (ADR-005) — the structural model this change reuses.
> **Architectural anchors**: AGENTS.md §2.1 exception clause (reference-data projections), ADR-005 §"Reference-data projections", skills/clean-architecture/SKILL.md §5.

---

## Current State

### How the bridge currently handles payment methods

**No read-only lookup exists today.** Searched all Java/Markdown (`grep` for `FORPAG|forpag|payment.?method|forma.?pago|FormaPago|PaymentMethod`):

| Touch | Role |
|---|---|
| `customer/.../CustomerEntity.java:446` | `@Column(name="FORPAG", nullable=false, length=2) @Convert(TrimmedStringConverter) private String forpag;` — sink column on the `clientes` table. Entity javadoc says "forpag maps to PaymentMethod enum via deferred mapper". |
| `customer/.../CustomerEntityMappingIT.java:343` and `CustomerEntityMother.java:143,371` | Fixture uses `forpag = "00"` / `withForpag("01")` — char(2) padded default. |
| `customer/.../CustomerCommercial.java:11` | Javadoc mentions "payment method" but the value object holds invoicing cadence + payment terms, NOT the FORPAG code itself. |

There is **no port, no use case, no JPA entity, no projection** for the Wingest `forpag` table in the codebase. The customer / provider / sales / purchasing use cases (still in development per AGENTS.md §2 + the README's Phase 1 note) cannot populate the `FORPAG` column from a Datom-supplied payment-method name yet — they would write a literal value or be blocked.

### How the postal-code pattern is wired today (the precedent this change mirrors)

`wingest_postal_codes` shipped as the first cross-module capability and locked ADR-005's "reference-data projection" pattern. The structural shape, verbatim from the live code, is:

```
shared/
├── domain/valueobjects/
│   └── Country.java                                # ISO 3166-1 alpha-2 VO (per ADR-006)
├── application/
│   ├── ports/
│   │   └── ExternalPostalCodeQuery.java            # 3-method port, returns Optional<Projection>
│   └── usecase/
│       ├── LocatePostalCodeUseCase.java            # Result<Projection, Error> locate(country, postalCode)
│       ├── LocatePostalCodeUseCaseImpl.java        # Spring-free 3-step cascade orchestrator
│       └── PostalCodeError.java                    # sealed NotFound / Validation / Technical
├── infrastructure/
│   ├── projection/
│   │   └── PostalCodeProjection.java               # record(5 fields from poblacio)
│   ├── config/
│   │   └── SharedConfiguration.java                # @Bean LocatePostalCodeUseCase
│   └── external/wingest/
│       ├── converter/TrimmedStringConverter.java   # @Convert for char(N)
│       ├── entity/PostalCodesEntity.java           # @Entity 5 cols, @Id on CODPOS, @Convert on char(N)
│       ├── mapper/PostalCodesEntityMapper.java     # static toProjection (no toJpa — read-only)
│       └── repository/
│           ├── PostalCodesJpaRepository.java       # JpaRepository<Entity, String>, 3 methods + @Query
│           └── WingestPostCodeQueryAdapter.java    # @Component implements port; SQL-boundary UPPER() normalisation
```

**Key invariants from the precedent (locked by ADR-005 + spec scenarios 1–8):**

1. **Projection lives in `infrastructure/projection/`**, NOT `domain/valueobjects/` (reference data has no aggregate to belong to — the projection is the row shape, not a domain type).
2. **Port returns `Optional<Projection>` directly** — no `Result` wrapper. Framework failures (JDBC/JPA) propagate as unchecked exceptions; the HTTP layer translates them.
3. **Use case returns `Result<Projection, Error>`** for consistency with `SyncCustomerUseCase` and to distinguish `NotFound` (legitimate business outcome) from framework failure.
4. **Cascade lives in the use case**, NOT in the port. Postal codes needed 3 steps because of dirty data (`E15165` vs `15165`). **Payment methods do NOT have this problem** — the forpag table has no such dirty-data variant (DES is `varchar(100)`, no `E`-prefix fallback needed; PK is the natural code).
5. **Inputs are domain types for stable concepts and raw `String` for transient inputs.** For postal codes: `Country` (stable) + `String postalCode` (transient). **For payment methods**: only the payment-method name is needed → **raw `String` argument** is the precedent.
6. **All Wingest-specific SQL fragments live inside the Spring Data `@Query`**, never in the adapter body (verified by the `adapterNeverComposesSql` reflection test).
7. **`@Component` ships without `@ConditionalOnProperty` in this change.** The deferred `wingest-postal-codes-adapter` follow-up swaps the annotation. **Same precedent applies to payment methods.**
8. **The `@Bean` is wired in `SharedConfiguration`** alongside the postal-codes bean.

### Cross-references to existing artefacts

- ADR-005 §6 "Review criteria" explicitly lists `payment-methods/` as the **second qualifying** cross-module subtree (after `postal-codes/`).
- SPEC.md §"Auxiliary Tables" (lines 27–31) calls out payment methods alongside postal codes as reference-data lookups.
- AGENTS.md §2.1 exception clause: ports may return projection types from `infrastructure/projection/`.
- AGENTS.md §6.2: MSSQL not yet in use; H2 `MODE=MSSQLServer` for IT.
- `customer/.../CustomerEntity.java:442-447` — the consumer side: `forpag char(2)` is the sink column the future SyncCustomerUseCase will populate.

---

## Affected Areas

> Files this change will create (only new files; the precedent says no `customer/` / `provider/` / `sales/` / `purchasing/` modules are touched in this change — the consumers land in their own follow-up changes).

### New production files (`shared/`)

| Path | Why | Reference |
|---|---|---|
| `shared/.../infrastructure/projection/PaymentMethodProjection.java` | Read-only projection of one `forpag` row. The output type the port returns. | Mirrors `PostalCodeProjection` (5 fields → ~2–4 fields for payment methods). |
| `shared/.../application/ports/ExternalPaymentMethodQuery.java` | ERP-agnostic port. Domain types only. Returns `Optional<PaymentMethodProjection>`. | Mirrors `ExternalPostalCodeQuery` (3 cascade methods → **1 method for payment methods — no cascade needed**). |
| `shared/.../application/usecase/LocatePaymentMethodUseCase.java` | Public entry point, `Result<PaymentMethodProjection, PaymentMethodError>`. | Mirrors `LocatePostalCodeUseCase`. |
| `shared/.../application/usecase/LocatePaymentMethodUseCaseImpl.java` | Spring-free orchestrator. **Single-step lookup** (no cascade). | Mirrors `LocatePostalCodeUseCaseImpl` minus the cascade. |
| `shared/.../application/usecase/PaymentMethodError.java` | Sealed `NotFound` / `Validation` / `Technical` (Technical reserved/unused, per T-C9 of postal codes). | Mirrors `PostalCodeError`. |
| `shared/.../infrastructure/external/wingest/converter/` | **Reuse** the existing `TrimmedStringConverter` (byte-for-byte duplicate lives at `shared/.../converter/TrimmedStringConverter.java`). | New file NOT needed — reuse the precedent. |
| `shared/.../infrastructure/external/wingest/paymentmethod/entity/PaymentMethodsEntity.java` | `@Entity` mirror of `forpag` (~3–4 columns: `FORPAG` PK, `DES`, optionally a couple of flag columns). Excludes `uts`, `TS`, `IDRECNO`. | Mirrors `PostalCodesEntity` (5 cols → ~3–4 cols). |
| `shared/.../infrastructure/external/wingest/paymentmethod/mapper/PaymentMethodsEntityMapper.java` | Static `toProjection(PostalCodesEntity)` (no `toJpa` — read-only reference data). | Mirrors `PostalCodesEntityMapper`. |
| `shared/.../infrastructure/external/wingest/paymentmethod/repository/PaymentMethodsJpaRepository.java` | Spring Data `JpaRepository<Entity, String>` with **one** derived query (single-step, no cascade). | Mirrors `PostalCodesJpaRepository`. |
| `shared/.../infrastructure/external/wingest/paymentmethod/repository/WingestPaymentMethodQueryAdapter.java` | `@Component implements ExternalPaymentMethodQuery`. | Mirrors `WingestPostCodeQueryAdapter`. |
| `shared/.../infrastructure/config/SharedConfiguration.java` (MODIFY) | Add a second `@Bean` method for `LocatePaymentMethodUseCase`. | Mirrors the existing `locatePostalCodeUseCase` bean. |

### New test files (`shared/src/test/`)

| Path | Why |
|---|---|
| `shared/src/test/java/com/digalco/erp/shared/infrastructure/projection/PaymentMethodProjectionTest.java` | Pure record equality + null-component rejection. |
| `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethod/mapper/PaymentMethodsEntityMapperTest.java` | Pure record ↔ record exchange; defensive trim. |
| `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethod/repository/WingestPaymentMethodQueryAdapterTest.java` | Mockito on `PaymentMethodsJpaRepository`. Reflection test (`adapterNeverComposesSql`). |
| `shared/src/test/java/com/digalco/erp/shared/application/usecase/LocatePaymentMethodUseCaseImplTest.java` | Mockito on port. ~5 scenarios: hit, miss → NotFound, null name → Validation, framework exception propagates, port called exactly once. |
| `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethod/entity/PaymentMethodsEntityMappingIT.java` | `@DataJpaTest` + H2 `MODE=MSSQLServer`. Column round-trip + excluded columns absent. |
| `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethod/entity/PaymentMethodsEntityMother.java` | Object-Mother. |

### Shared test infrastructure (already shipped — reuse)

- `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/SharedJpaTestConfiguration.java`
- `shared/src/test/resources/application-test.yml` (H2 `MODE=MSSQLServer`)
- `shared/src/test/resources/logback-test.xml`
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/testutil/SqlCapture.java`

### NOT modified by this change (explicit)

- `shared/pom.xml` — JPA + H2 deps already added by `wingest_postal_codes` (T-C1). No new deps needed.
- `shared/.../application/ports/ExternalPostalCodeQuery.java` — kept as-is.
- `shared/.../infrastructure/external/wingest/converter/TrimmedStringConverter.java` — reused, not duplicated.
- `customer/`, `provider/`, `sales/`, `purchasing/` modules — consumer integration is a separate change per ADR-005 §3 and the postal-codes precedent.

---

## Approaches

### Approach A — Single-method lookup, strict unique-by-name contract (RECOMMENDED)

Mirror the postal-codes pattern 1:1, but with **one port method instead of three** (no cascade needed — `forpag.DES` is `varchar(100)`, no dirty-data variant to compensate for).

```text
public interface ExternalPaymentMethodQuery {
    Optional<PaymentMethodProjection> findByName(String name);
}

public sealed interface PaymentMethodError permits NotFound, Validation, Technical { ... }

public final class LocatePaymentMethodUseCaseImpl implements LocatePaymentMethodUseCase {
    @Override
    public Result<PaymentMethodProjection, PaymentMethodError> locate(String name) {
        if (name == null || name.isBlank()) {
            return new Result.Error<>(new PaymentMethodError.Validation("paymentMethod es obligatorio"));
        }
        Optional<PaymentMethodProjection> hit = query.findByName(name);
        return hit.<Result<PaymentMethodProjection, PaymentMethodError>>map(Result.Ok::new)
                  .orElseGet(() -> new Result.Error<>(new PaymentMethodError.NotFound()));
    }
}
```

Adapter implements `findByName` with Spring Data:
```text
Optional<PaymentMethodsEntity> findFirstByDesIgnoreCase(String des);   // Spring Data derived, case-insensitive
```

| Pros | Cons | Effort |
|---|---|---|
| 1:1 mirror of the postal-codes precedent — reviewable in minutes by anyone who reviewed T-C4a/T-C5 of `wingest_postal_codes`. | **Uniqueness assumption**: the DDL has only `PRIMARY KEY (FORPAG)` — `DES` has no `UNIQUE` constraint. If two rows share the same `DES`, `findFirstByDesIgnoreCase` returns one arbitrarily. The bridge has no way to detect this today. | Low (smaller than `wingest_postal_codes`: ~600 LoC vs 1,365 LoC). No cascade logic, no `E`-letter fallback, no H2-collation mitigation needed. |
| Smaller blast radius (~600 LoC) — well under the 400/commit budget when sliced (heaviest commit ~250 LoC). | | |
| Follows ADR-005 §6 review-criteria example by-the-book. | | |
| `IgnoreCase` derived query is DB-collation-independent (H2 + MSSQL both honour it). | | |
| Future SQLpyme adapter implements the same single method as one REST call + post-filter. | | |

### Approach B — Single-method lookup, multi-row awareness (defensive)

Same port shape as A, but the projection is wrapped in a `List` and the use case decides what to do with multiple matches:

```text
public interface ExternalPaymentMethodQuery {
    List<PaymentMethodProjection> findByName(String name);   // returns ALL matches
}

public final class LocatePaymentMethodUseCaseImpl implements LocatePaymentMethodUseCase {
    @Override
    public Result<PaymentMethodProjection, PaymentMethodError> locate(String name) {
        if (name == null || name.isBlank()) { return Validation; }
        List<PaymentMethodProjection> hits = query.findByName(name);
        return switch (hits.size()) {
            case 0  -> new Result.Error<>(new PaymentMethodError.NotFound());
            case 1  -> new Result.Ok<>(hits.get(0));
            default -> new Result.Error<>(new PaymentMethodError.Ambiguous("multiple matches: " + hits.size()));
        };
    }
}
```

Adds a fourth variant `Ambiguous` to `PaymentMethodError`.

| Pros | Cons | Effort |
|---|---|---|
| Detects duplicates in production (operational safety). | Breaks the 1:1 precedent (T-C9 pattern). The postal-codes precedent uses `Optional<...Projection>` — adding `List<Projection>` would need an ADR amendment or a deviation flag. | Low–Medium. New `Ambiguous` variant + extra unit-test scenarios. |
| | Inverts the silent failure mode: today `findFirstByDesIgnoreCase` silently picks one; with `List` the bridge says "I found 2, this is ambiguous". | |
| | Slightly larger LoC (~700). | |

### Approach C — Two-step fallback (exact then `LIKE`) — REJECTED

A defensive approach: try exact match first, then `LIKE %name%` fallback. Mirrors the postal-code cascade shape (multiple port methods).

| Pros | Cons | Effort |
|---|---|---|
| Catches typos / formatting variants. | `forpag.DES` is `varchar(100)` with no recorded dirty-data variant in the DDL. There is no `E`-prefix or trimmed-string history to compensate for. The cascade would be **speculative**. | Medium (mirrors postal-codes complexity without the precedent justification). |
| | Breaks ADR-005 §6 "review criteria" example which shows payment methods as a single-method lookup. | |
| | Future SQLpyme adapter would have to replicate the fallback unnecessarily. | |
| | Larger LoC (~900), more scenarios to pin. | |

**Verdict**: REJECTED. The forpag table does not have the dirty-data problem `poblacio` had; cascading would be invention, not compensation.

---

## Recommendation

**Adopt Approach A.** Rationale:

1. **Precedent-driven**: ADR-005 §6 lists payment methods as the second qualifying cross-module subtree, and the `wingest_postal_codes` precedent (just shipped) is the canonical encoding. Approach A mirrors it 1:1 with the only structural deviation being **"one port method, not three"** — justified by the absence of dirty-data variants in the forpag table.
2. **Effort**: smaller than `wingest_postal_codes` (~600 LoC estimated vs 1,365) — no cascade logic, no `E`-letter fallback, no H2-collation mitigation. Reviewable in 4–5 work-unit commits, all well under 400 LoC.
3. **Operational simplicity**: `findFirstByDesIgnoreCase` is a Spring Data derived query — no `@Query` JPQL to maintain, no `LIKE` clause to leak into the adapter (the `adapterNeverComposesSql` reflection test stays trivially green).
4. **SQLpyme-readiness preserved**: a future REST adapter implements the same single method as one call + post-filter. The contract does not change when SQLpyme arrives.
5. **Risk profile matches precedent**: the same risks ADR-005 names (no caller yet, deferred `@ConditionalOnProperty`, shared-deps precedent shift) — all already accepted by the team for `wingest_postal_codes`.

**The `DES` uniqueness gap (Approach A risk)** is surfaced as the one verification the design phase must execute (SQL probe of live Wingest: `SELECT DES, COUNT(*) FROM forpag GROUP BY DES HAVING COUNT(*) > 1`). If the probe returns duplicates, the proposal escalates to Approach B (with an ADR amendment). The orchestrator should flag this as a single-blocker pre-proposal question: "Is `DES` unique in production Wingest?".

---

## Risks

| # | Risk | Likelihood | Mitigation |
|---|---|---|---|
| 1 | **`DES` is NOT unique in production.** The DDL has no `UNIQUE(DES)` constraint. Two rows could legitimately share a name; the lookup silently picks one (Approach A) or fails closed (Approach B). | Medium | **Design phase** runs a one-shot SQL probe (`SELECT DES, COUNT(*) FROM forpag GROUP BY DES HAVING COUNT(*) > 1`) against live Wingest. If duplicates exist, escalate to Approach B and amend ADR-005. If clean, document the assumption in the entity javadoc. |
| 2 | **Case sensitivity of `DES`.** `varchar(100)` defaults to the database collation. Production MSSQL default is `SQL_Latin1_General_CP1_CI_AS` (case-insensitive). `findFirstByDesIgnoreCase` is a Spring Data derived query that translates to `WHERE UPPER(des) = UPPER(?)` on most dialects, but exact semantics depend on the database backend. | Low | `IgnoreCase` derived query + IT scenario that pins case-insensitive behaviour against H2 `MODE=MSSQLServer`. If H2 differs from production MSSQL, fallback to `WHERE UPPER(des) = UPPER(:des)` (same SQL-boundary normalisation precedent as `wingest_postal_codes` design §10.2). |
| 3 | **Collation divergence between H2 IT and production MSSQL.** Same risk profile as postal-codes design §10.2. | Low | H2 IT pins the case-insensitive contract. If H2 differs, apply the same SQL-boundary `UPPER()` normalisation to the adapter's `@Query`. |
| 4 | **Projection field set is too narrow.** User flagged: "bridge will likely only need `FORPAG` (PK/code) and `DES` (lookup key), but a wider projection may be needed if downstream entity synchronization requires more". Customer entity stores only `forpag char(2)` — but provider / sales / purchasing may eventually need `RECIMP` (flag) or other columns for invoice defaults. | Medium | Project `FORPAG` + `DES` as the minimum; include `RECIMP` (1-bit flag, free) as the third column for forward-looking safety. Add the column to the entity and IT, but the use case does not consume it yet. Easy to widen later — projection is a `record`, additive. |
| 5 | **Future consumer use cases (RF-4/5/7/8) not in scope.** Each module's `SyncCustomerUseCaseImpl` / `SyncProviderUseCaseImpl` / sales-purchase delivery-note sync must inject `LocatePaymentMethodUseCase` to translate Datom's payment-method name → FORPAG code. That integration is a separate change (per ADR-005 §3 + the `wingest_postal_codes` precedent). | Medium | Out of scope per the launch prompt. The use case ships **without a caller**, exercised by Spring context startup + the 4–5 unit-test scenarios. End-to-end coverage lands with the first consumer change. |
| 6 | **MSSQL driver not yet wired** (AGENTS.md §6.2). This change uses H2 `MODE=MSSQLServer` only — no production DataSource, no Testcontainers. | Low (precedent-managed) | Mirrors the postal-codes precedent exactly. Production wiring deferred to a future `wingest-payment-methods-adapter` change (parallel to `wingest-postal-codes-adapter`). |
| 7 | **Adapter precedence at startup.** `@Component` without `@ConditionalOnProperty` means a future SQLpyme adapter co-wired with Wingest causes ambiguous bean. | Low | Same precedent as `wingest_postal_codes` design §11.7. Javadoc note on `WingestPaymentMethodQueryAdapter` records the precedence contract. Deferred production-wiring follow-up owns the `@ConditionalOnProperty` swap. |
| 8 | **Naming clash with deferred `PaymentMethod` domain VO.** SPEC.md §"Auxiliary Tables" mentions mapping "payment method '30-day Receipt' in Datom to the corresponding identifier in the external ERP". A future `FormaPago` domain VO (representing Datom's payment-method concept) might live in `domain/valueobjects/PaymentMethod.java`. The projection + port + use case here must NOT collide. | Low | The output type is named `PaymentMethodProjection` (record in `infrastructure/projection/`), the port is `ExternalPaymentMethodQuery`, the use case is `LocatePaymentMethodUseCase`. Any future domain VO can be `PaymentMethod` in `domain/valueobjects/`. No collision; ADR-005 explicitly separates domain types from reference-data projections. |
| 9 | **No `@Component` qualifier in the consumer module's autowiring.** The four business modules will inject `LocatePaymentMethodUseCase`; with two adapters potentially on the classpath, the port injection must be unambiguous. | Low | ADR-005 §3 — the business module injects the use case (`LocatePaymentMethodUseCase`), not the port. There is one `LocatePaymentMethodUseCase` bean regardless of which ERP adapter is wired. Mirrors the postal-codes precedent. |

---

## Ready for Proposal

**Yes** — pending **one user confirmation** (the only ambiguity the proposal cannot resolve from the code/docs alone):

### Blocking clarification (must be answered by user before `sdd-propose`)

> **"Is `DES` unique in production Wingest?"** The DDL has no `UNIQUE(DES)` constraint, only `PRIMARY KEY (FORPAG)`. The change's structural shape (single `findFirstByDesIgnoreCase` port method vs `findAll`-style defensive port) depends on this answer:
>
> - **If yes** → Approach A (recommended). One port method. ~600 LoC.
> - **If no** (or "I don't know") → Approach B (defensive). List-based port + `Ambiguous` error variant. ~700 LoC. ADR-005 amendment recommended.
>
> Default if no answer: **Approach A** with the SQL probe as a design-phase verification task. If the probe reveals duplicates, the proposal escalates during `sdd-design` (no rework of `sdd-explore` needed).

### Non-blocking (resolved by code/docs — surfaced for transparency)

- Projection shape: `FORPAG` + `DES` + `RECIMP` (3 fields). User can widen later; record is additive.
- No cascade needed — forpag table has no dirty-data variant to compensate for. Confirmed by reading the DDL (no `E`-letter prefix history, no `char(N)` DES).
- Input type: raw `String` for the payment-method name (per T-C9 of `wingest_postal_codes` — no VO wrapper).
- No country filter — forpag table has no country dimension (unlike `poblacio`).

### Pre-proposal sanity checks the orchestrator should perform

- Re-confirm `JAVA_HOME` is set per AGENTS.md §6.1.
- Confirm git branch state — the change should ship on a branch named for `wingest_payment_methods`.
- ADR-005 already accepted (2026-09-21) — no new ADR needed for the structural pattern. If `DES` uniqueness forces Approach B, an ADR amendment is recommended.
- `shared/pom.xml` already has JPA + H2 deps (added by T-C1 of `wingest_postal_codes`) — no `pom.xml` change needed.

---

## Skill Resolution

- **Skill loaded**: `skills/clean-architecture/SKILL.md` (full file, 289 lines) — provided §5 reference-data projection pattern + 8-point scoring rubric that drove the Approach A recommendation.
- **Shared skill loaded**: `skills/_shared/sdd-phase-common.md` (full file, 143 lines) — provided the return envelope schema.
- **Shared skill loaded**: `skills/_shared/openspec-convention.md` (full file, 124 lines) — provided the `openspec/changes/<change>/exploration.md` path layout.
- **Skipped**: `tdd-strict`, `swagger-contracts` — both flagged `*(future)*` in AGENTS.md §8.1 (files do not exist).

---

*End of exploration. No code produced. Only `openspec/wingest_payment_methods/explore.md` created. No file outside the `openspec/wingest_payment_methods/` directory was modified.*