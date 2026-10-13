# Proposal: `wingest_payment_methods` — Payment Methods Lookup (Formas de Pago)

> **Reference-data projection pattern (locked by ADR-005 + AGENTS.md §2.1 exception clause).** This change reuses the structural shape of `wingest_postal_codes` (archived 2026-09-21) one-to-one, with the only structural deviation being **"one port method, not three"** — justified by the absence of dirty-data variants in the Wingest `forpag` table (no `E`-letter prefix, no `char(N)` DES, no prefix/country fallback needed). All Wingest-specific SQL fragments live entirely in the adapter; the domain + port + use case are ERP-agnostic and SQLpyme-ready.

> **Status**: DRAFT (sdd-propose output, ready for sdd-spec)
> **Change**: `wingest_payment_methods`
> **Artifact store**: **openspec** (file: `openspec/wingest_payment_methods/proposal.md`)
> **Subsystem**: `shared/` module — gains a second `application/` + `infrastructure/external/wingest/` subtree, sibling to the existing `postal-codes/` subtree
> **Precedent**: `wingest_postal_codes` (shipped 2026-09-21, archived). T-C9 of that change locked the **reference-data projection** pattern (ADR-005 §"Reference-data projections") — the structural model this change reuses.
> **Architectural anchors**: AGENTS.md §2.1 exception clause (reference-data projections), ADR-005 §"Reference-data projections" + §6 review criteria (payment methods listed as second qualifying subtree), skills/clean-architecture/SKILL.md §5, SPEC.md §"Auxiliary Tables".
> **TDD mode**: ACTIVE (AGENTS.md §5). Tests are written before production code.

---

## 1. Intent (the WHY)

Customer, provider, sales-delivery-note and purchase-delivery-note
synchronization (RF-4, RF-5, RF-7, RF-8) all need to populate the
**`FORPAG char(2)`** column (the Wingest code for a payment method) from
Datom-supplied data. Datom supplies a **name** (e.g. `"30-day Receipt"`,
`"Bank transfer"`, `"Direct debit"`); Wingest stores a **code**
(`"00"`, `"01"`, `"02"`, …). The bridge needs a way to translate one to
the other before writing the customer / provider / delivery-note row.

The current External ERP (Wingest) does not expose a REST API — the lookup
must happen via JPA against the MSSQL table `forpag`. That table is
**clean** (no dirty-data variant on `DES`: it is `varchar(100)`, no
`E`-letter prefix, no `char(N)` padding issues) so a single-step lookup
suffices. This change adds a **single-method read-only lookup use case**
that the four business modules will inject (customer, provider, sales,
purchasing) when their sync flows are implemented.

**Strategic framing**: this is **un parche** — a tactical patch to keep
the Wingest integration working while SQLpyme (the future ERP with a
proper payment-methods REST endpoint) is being rolled out. SQLpyme will
replace this implementation later. Therefore **all Wingest-specific
ugliness** (`RECIMP bit`, `varchar(100)` collation, the `findFirstByDes
IgnoreCase` derived query) **MUST live in the adapter**, and **the
projection + port + use case MUST be ERP-agnostic** — a SQLpyme adapter
implements the same single-method port with no changes to the use case.

**Precedent — confirmed `DES` uniqueness**: the user (2026-09-22)
confirmed that `DES` is unique in production Wingest (the DDL has only
`PRIMARY KEY (FORPAG)`, no `UNIQUE(DES)`; uniqueness is a content fact,
not a schema fact). Therefore `findFirstByDesIgnoreCase` is safe; no
`Ambiguous` variant needed in `PaymentMethodError`.

**Out of scope (per launch prompt)**: cross-module consumer wiring
(`customer/`, `provider/`, `sales/`, `purchasing/` injecting
`LocatePaymentMethodUseCase`). That integration lands in its own
follow-up changes (parallels `wingest-postal-codes-adapter`).

---

## 2. Capabilities (the CONTRACT with `sdd-spec`)

> Researched `openspec/specs/` (only `postal-code-lookup/` exists today).
> New capabilities → full spec per change; modified capabilities → delta
> spec. The `payment-method-lookup` capability does not exist today; it
> is introduced here. `postal-code-lookup` is NOT touched.

### New Capabilities

- `payment-method-lookup`: ERP-agnostic single-step read-only lookup
  that, given a payment-method name, returns the Wingest `FORPAG` code
  plus the row's `DES` and `RECIMP` flag. Lives in `shared/` because it
  will be consumed by at least four business modules (customer,
  provider, sales, purchasing) — the second qualifying subtree under
  ADR-005 §6 review criteria.

### Modified Capabilities

- None. `postal-code-lookup` is NOT modified by this change. The
  `payment-method-lookup` capability is a sibling, not an amendment.

---

## 3. Scope (the WHAT)

### 3.1 In Scope (concrete deliverables)

- `shared/.../infrastructure/projection/PaymentMethodProjection.java` — `record` with three components: `String forpag` (Wingest code, `char(2)`), `String des` (payment-method name, `varchar(100)`), `boolean recimp` (imputation flag, `bit`). Lives in `infrastructure/projection/` per AGENTS.md §2.1 exception clause + ADR-005 §"Reference-data projections" — NOT in `domain/valueobjects/`, because the row shape carries no domain invariants of its own.
- `shared/.../application/ports/ExternalPaymentMethodQuery.java` — port interface. **One** method: `Optional<PaymentMethodProjection> findByName(String name)`. Returns the projection directly (per ADR-005 §"Why ports do NOT wrap reference-data reads in `Result<T, E>`") — framework failures propagate as unchecked exceptions, the HTTP layer translates them.
- `shared/.../application/usecase/PaymentMethodError.java` — sealed type `PaymentMethodError permits NotFound, Validation, Technical`. `Technical` reserved/unused (per T-C9 of postal codes — ports do not wrap in `Result` so the use case can never emit it; reserved for future ports that opt back in).
- `shared/.../application/usecase/LocatePaymentMethodUseCase.java` — interface. Signature: `Result<PaymentMethodProjection, PaymentMethodError> locate(String name)`. Returns `Result` to distinguish `NotFound` (legitimate business outcome) from framework failure, mirroring `LocatePostalCodeUseCase`.
- `shared/.../application/usecase/LocatePaymentMethodUseCaseImpl.java` — Spring-free single-step orchestrator. Validates `name` (null / blank → `Validation`); invokes `query.findByName(name)`; translates `Optional.empty()` → `Error(NotFound)`, `Optional.of(p)` → `Ok(p)`. **No cascade** (no `forpag` dirty-data variant).
- `shared/.../infrastructure/external/wingest/converter/TrimmedStringConverter.java` — **REUSE** the existing converter shipped by `wingest_postal_codes`. No new file; the converter is package-shared.
- `shared/.../infrastructure/external/wingest/paymentmethod/entity/PaymentMethodsEntity.java` — JPA mirror of `forpag` (3 columns: `FORPAG`, `DES`, `RECIMP`). `@Id` on `FORPAG` (natural PK). `@Convert(TrimmedStringConverter.class)` on `FORPAG char(2)`. Excludes `uts`, `TS`, `IDRECNO` (mirror `PostalCodesEntity` precedent). Constructor sets safe defaults so the entity is valid out-of-the-box.
- `shared/.../infrastructure/external/wingest/paymentmethod/mapper/PaymentMethodsEntityMapper.java` — static `toProjection(entity)` (no `toJpa` — read-only reference data, mirror `PostalCodesEntityMapper`).
- `shared/.../infrastructure/external/wingest/paymentmethod/repository/PaymentMethodsJpaRepository.java` — `JpaRepository<PaymentMethodsEntity, String>` with **one** derived query: `Optional<PaymentMethodsEntity> findFirstByDesIgnoreCase(String des)`. Spring Data derived, case-insensitive.
- `shared/.../infrastructure/external/wingest/paymentmethod/repository/WingestPaymentMethodQueryAdapter.java` — `@Component implements ExternalPaymentMethodQuery`. Implements the single port method by delegating to `findFirstByDesIgnoreCase`. **NO `@Query` SQL** (the `adapterNeverComposesSql` reflection test stays trivially green).
- `shared/.../infrastructure/config/SharedConfiguration.java` (MODIFY) — add a second `@Bean` method for `LocatePaymentMethodUseCase`, alongside the existing `locatePostalCodeUseCase` bean. ~10 LoC delta.
- Test files: `PaymentMethodProjectionTest.java`, `PaymentMethodsEntityMapperTest.java`, `WingestPaymentMethodQueryAdapterTest.java`, `LocatePaymentMethodUseCaseImplTest.java`, `PaymentMethodsEntityMappingIT.java`, `PaymentMethodsEntityMother.java`.
- `openspec/wingest_payment_methods/proposal.md` — **THIS FILE**.

### 3.2 Out of Scope (explicit)

- **The actual consumer use cases** (`SyncCustomerUseCaseImpl`, `SyncProviderUseCaseImpl`, sales/purchasing delivery-note sync) calling `locatePaymentMethod(...)`. Each of those is a separate change. This change ships the use case **without a caller** — wiring is exercised by Spring context startup + the 5 use-case unit tests. End-to-end coverage lands with the first consumer change (parallels `wingest-postal-codes-adapter`).
- **Production DataSource wiring for Wingest** (no `WingestPaymentMethodQueryDataSourceConfig`, no `@ConditionalOnProperty`, no `application-wingest.yml`). Deferred to a future `wingest-payment-methods-adapter` change. **The adapter ships as a plain `@Component` (no conditional)** so unit and IT tests can wire it directly via `@Import`. The follow-up change swaps `@Component` → `@ConditionalOnProperty(name = "erp.shared.paymentMethods.adapter", havingValue = "wingest")` and adds the DataSource config (mirror §6.3 of `wingest_postal_codes/proposal.md`).
- **SQLpyme adapter**. Separate change. Same port, same domain, completely different adapter implementation (REST client instead of JPA).
- **A `FormaPago` domain VO** in `domain/valueobjects/`. SPEC.md §"Auxiliary Tables" mentions Datom's payment-method concept; a future `FormaPago` VO might land in `shared/domain/valueobjects/`. **No collision**: the output here is `PaymentMethodProjection` (record in `infrastructure/projection/`), the port is `ExternalPaymentMethodQuery`, the use case is `LocatePaymentMethodUseCase`. ADR-005 §6 explicitly separates domain types from reference-data projections.
- **REST exposure**. No `@RestController`, no `@Tag`, no `@Operation`. The use case is purely an internal cross-module collaborator (mirror §3.2 of `wingest_postal_codes/proposal.md`).
- **A write operation against `forpag`** (no `save(...)`, no `delete(...)`). Reference-data lookup is read-only.
- **AGENTS.md / README / docs updates** for the precedent shift on `shared/`. Already accepted for `wingest_postal_codes`; this change extends the same precedent, not a new one.

---

## 4. Architecture (the WHERE)

### 4.1 Package tree (concrete — only deltas shown)

```
shared/
├── application/
│   ├── ports/
│   │   ├── ExternalPostalCodeQuery.java          (existing, unchanged)
│   │   └── ExternalPaymentMethodQuery.java       NEW  ← 1-method port
│   └── usecase/
│       ├── LocatePostalCodeUseCase*.java         (existing, unchanged)
│       ├── PostalCodeError.java                  (existing, unchanged)
│       ├── LocatePaymentMethodUseCase.java       NEW  ← interface
│       ├── LocatePaymentMethodUseCaseImpl.java   NEW  ← Spring-free orchestrator
│       └── PaymentMethodError.java               NEW  ← sealed NotFound/Validation/Technical
└── infrastructure/
    ├── projection/
    │   ├── PostalCodeProjection.java             (existing, unchanged)
    │   └── PaymentMethodProjection.java          NEW  ← record (3 fields from forpag)
    ├── config/
    │   └── SharedConfiguration.java              MODIFY ← add 2nd @Bean method
    └── external/wingest/
        ├── converter/TrimmedStringConverter.java (existing, unchanged — REUSED)
        ├── entity/PostalCodesEntity.java          (existing, unchanged)
        ├── entity/paymentmethod/
        │   └── PaymentMethodsEntity.java         NEW  ← @Entity, 3 cols
        ├── mapper/PostalCodesEntityMapper.java   (existing, unchanged)
        ├── mapper/paymentmethod/
        │   └── PaymentMethodsEntityMapper.java   NEW  ← static toProjection
        ├── repository/PostalCodesJpaRepository.java (existing, unchanged)
        ├── repository/WingestPostCodeQueryAdapter.java (existing, unchanged)
        └── repository/paymentmethod/
            ├── PaymentMethodsJpaRepository.java  NEW  ← 1 derived query
            └── WingestPaymentMethodQueryAdapter.java NEW  ← @Component, implements port
```

### 4.2 Per-layer justification vs clean-architecture skill scoring (8/8 pass band)

| Diagnostic | Pass? | How |
|---|---|---|
| 1. `domain/` imports Spring/JPA | ✅ | This change touches zero `domain/` files. The existing `shared/domain/valueobjects/` (Country, etc.) is unchanged. |
| 2. `application/` imports `infrastructure/` | ✅ | `LocatePaymentMethodUseCaseImpl` imports `ExternalPaymentMethodQuery` (port, in `application/ports/`) and `PaymentMethodProjection` (in `infrastructure/projection/`). Per AGENTS.md §2.1 exception clause + ADR-005 §"Reference-data projections", reference-data projection types may be returned by ports — the exception is documented, not a violation. |
| 3. `@Entity` outside `infrastructure/` | ✅ | `PaymentMethodsEntity` lives under `infrastructure/external/wingest/paymentmethod/entity/`. |
| 4. Use case returns JPA entity | ✅ | Use case returns `PaymentMethodProjection` (record in `infrastructure/projection/`). The adapter maps `PaymentMethodsEntity → PaymentMethodProjection` before returning from the port. |
| 5. `@Autowired` on field | ✅ | Constructor injection only (AGENTS.md §3). |
| 6. Port declared in `infrastructure/` | ✅ | Port is `application/ports/ExternalPaymentMethodQuery`; adapter is `infrastructure/external/wingest/paymentmethod/repository/WingestPaymentMethodQueryAdapter`. |
| 7. `app/` contains business rules | ✅ | Unchanged. `app/` only wires beans; `SharedConfiguration` provides both `LocatePostalCodeUseCase` (existing) and `LocatePaymentMethodUseCase` (new) beans. |
| 8. Reference-data lookup modelled as domain VO instead of projection | ✅ | `PaymentMethodProjection` lives in `infrastructure/projection/` per ADR-005 §"Reference-data projections". No `payment-method`/`formaPago` shape appears in `domain/valueobjects/`. |

---

## 5. Approach (the HOW)

### 5.1 Single-step lookup algorithm

The use case `LocatePaymentMethodUseCaseImpl` orchestrates ONE step
(per ADR-005 §6 review criteria + the `forpag` table's clean schema). No
cascade, no fallback — `DES` is unique, no dirty-data variant, no
country dimension.

| Step | Port call | What adapter does (Spring Data derived, in adapter only) | Use case behaviour on empty |
|---|---|---|---|
| **Step 1** | `findByName(name)` | `Optional<PaymentMethodsEntity> findFirstByDesIgnoreCase(name)` → maps to `PaymentMethodProjection` | If `Optional.of(p)` → return `Ok(p)`. If `Optional.empty()` → return `Error(NotFound)`. |

**Early-return**: if `name == null` or `name.isBlank()` → use case
returns `Error(Validation)` without calling the port (verified via
Mockito `never()` in unit test).

**Input type**: raw `String name` (per T-C9 of `wingest_postal_codes` —
the previous `PostalCode` VO was dropped because the use case did not
own the validation; same reasoning applies here: the caller — Datom's
HTTP request — is the source of truth, the bridge just passes it
through).

**Output type**: raw `String forpag` (the Wingest code, `char(2)`) +
`String des` + `boolean recimp`. NO VO wrappers on the projection
fields (mirrors `PostalCodeProjection` — its fields are also raw
`String`/`String`/`String`/`String`/`String`).

### 5.2 Adapter SQL — what the adapter does (for reference)

```java
// Single derived query — NO @Query, NO JPQL, NO LIKE, NO UPPER().
Optional<PaymentMethodsEntity> findFirstByDesIgnoreCase(String des);
```

This is implementation detail of the adapter; the use case never sees
it. The `adapterNeverComposesSql` reflection test (inherited from
`wingest_postal_codes`) stays trivially green: a future SQLpyme adapter
implements the same port with a single REST call + post-filter in
Java.

### 5.3 SQLpyme readiness — the port contract

`ExternalPaymentMethodQuery.findByName(String)` (the single method)
speaks **only in domain / standard-library types** (`String` for
transient inputs, `PaymentMethodProjection` for the row shape,
`Optional` for absence). It never exposes:

- SQL fragments (`LIKE`, `WHERE`, `IgnoreCase`).
- Column names (`FORPAG`, `DES`, `RECIMP`).
- ERP-specific identifiers (`char(2)`, `varchar(100)`, `bit`).
- Adapter technology (JPA, JDBC, REST).

A SQLpyme adapter implements `findByName` as one REST call + Java
post-filter; the use case is unchanged.

### 5.4 TDD cycle (test-first, AGENTS.md §5)

For each new class, the cycle is RED → GREEN → REFACTOR:

1. **`PaymentMethodProjectionTest`** (red): record equality + null-component rejection on all 3 fields. Then implement.
2. **`PaymentMethodsEntityMapperTest`** (red): entity ↔ projection exchange. Then implement.
3. **`LocatePaymentMethodUseCaseImplTest`** (red, Mockito on the port): hit → Ok; miss → NotFound; null name → Validation; blank name → Validation; framework exception propagates (does NOT translate to NotFound); port called exactly once. ~6 scenarios. Then implement.
4. **`WingestPaymentMethodQueryAdapterTest`** (red, Mockito on `PaymentMethodsJpaRepository`): adapter delegates `findByName(name)` → repo `findFirstByDesIgnoreCase(name)`; result mapped to projection. **Reflection test** `adapterNeverComposesSql` confirms zero `@Query` / JPQL / native SQL strings on the adapter class. Then implement.
5. **`PaymentMethodsEntityMappingIT`** (red, H2 `MODE=MSSQLServer`): 3-column round-trip + excluded columns absent + case-insensitive match (`"30-day Receipt"` matches `"30-DAY RECEIPT"`). ~5 scenarios. Then implement the entity.
6. **`PaymentMethodsEntityMother`**: Object-Mother (mirror `PostalCodesEntityMother`).

### 5.5 Test fixtures

- Payment-method names: `"30-day Receipt"`, `"Bank transfer"`, `"Direct debit"`, `"Cash on delivery"`.
- FORPAG codes: `"00"`, `"01"`, `"02"`, `"03"`.
- Mixed casing: `"30-DAY RECEIPT"`, `"bank Transfer"` (verifies `IgnoreCase`).
- `RECIMP` flag: `true` / `false` (at least one row per value to exercise both code paths).

---

## 6. Affected Areas (file inventory)

| Action | Path | Notes / mirrors |
|---|---|---|
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/application/ports/ExternalPaymentMethodQuery.java` | 1 method. Mirror `ExternalPostalCodeQuery` (3 → 1 method). |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/application/usecase/PaymentMethodError.java` | Sealed `NotFound` / `Validation` / `Technical`. Mirror `PostalCodeError`. |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/application/usecase/LocatePaymentMethodUseCase.java` | Interface. Mirror `LocatePostalCodeUseCase`. |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/application/usecase/LocatePaymentMethodUseCaseImpl.java` | Spring-free single-step orchestrator. Mirror `LocatePostalCodeUseCaseImpl` minus the cascade. |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/infrastructure/projection/PaymentMethodProjection.java` | `record(String forpag, String des, boolean recimp)`. Mirror `PostalCodeProjection` (5 fields → 3 fields). |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethod/entity/PaymentMethodsEntity.java` | `@Entity`, 3 columns (`FORPAG` PK, `DES`, `RECIMP`). Mirror `PostalCodesEntity` (5 cols → 3 cols). |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethod/mapper/PaymentMethodsEntityMapper.java` | Static `toProjection(entity)`. Mirror `PostalCodesEntityMapper`. |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethod/repository/PaymentMethodsJpaRepository.java` | `JpaRepository<Entity, String>`, 1 derived query. Mirror `PostalCodesJpaRepository` (3 methods → 1 method). |
| **NEW** | `shared/src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethod/repository/WingestPaymentMethodQueryAdapter.java` | `@Component implements ExternalPaymentMethodQuery`. Mirror `WingestPostCodeQueryAdapter`. |
| **MODIFY** | `shared/src/main/java/com/digalco/erp/shared/infrastructure/config/SharedConfiguration.java` | Add `locatePaymentMethodUseCase(...)` `@Bean` method. ~10 LoC delta. |
| **NEW** | `shared/src/test/java/com/digalco/erp/shared/infrastructure/projection/PaymentMethodProjectionTest.java` | Pure record equality. |
| **NEW** | `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethod/mapper/PaymentMethodsEntityMapperTest.java` | Record ↔ record exchange. |
| **NEW** | `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethod/repository/WingestPaymentMethodQueryAdapterTest.java` | Mockito + reflection test. |
| **NEW** | `shared/src/test/java/com/digalco/erp/shared/application/usecase/LocatePaymentMethodUseCaseImplTest.java` | Mockito, ~6 scenarios. |
| **NEW** | `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethod/entity/PaymentMethodsEntityMappingIT.java` | `@DataJpaTest` H2 `MODE=MSSQLServer`. |
| **NEW** | `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethod/entity/PaymentMethodsEntityMother.java` | Object-Mother. |

**NOT MODIFIED** (explicit):

- `shared/pom.xml` — JPA + H2 + test deps already added by `wingest_postal_codes` (T-C1). No new deps needed.
- `shared/.../application/ports/ExternalPostalCodeQuery.java` — kept as-is.
- `shared/.../application/usecase/PostalCodeError.java` — kept as-is.
- `shared/.../infrastructure/external/wingest/converter/TrimmedStringConverter.java` — **REUSED** (byte-for-byte, not duplicated).
- `shared/.../infrastructure/projection/PostalCodeProjection.java` — kept as-is.
- `customer/`, `provider/`, `sales/`, `purchasing/` modules — consumer integration is a separate change per ADR-005 §3 + the postal-codes precedent.
- `openspec/specs/postal-code-lookup/spec.md` — the existing capability spec is NOT modified.

**Shared test infrastructure** (already shipped, reused):

- `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/SharedJpaTestConfiguration.java`
- `shared/src/test/resources/application-test.yml` (H2 `MODE=MSSQLServer`)
- `shared/src/test/resources/logback-test.xml`
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/external/wingest/testutil/SqlCapture.java`

---

## 7. Risks

| # | Risk | Likelihood | Mitigation |
|---|------|------------|------------|
| 1 | **`DES` is NOT unique in production.** The DDL has no `UNIQUE(DES)` constraint, only `PRIMARY KEY (FORPAG)`. The user confirmed uniqueness in production (2026-09-22), but it is a content fact, not a schema fact. | **LOW** | User confirmation locked in. Javadoc on `WingestPaymentMethodQueryAdapter.findByName(...)` records the uniqueness assumption + links to this proposal. If duplicates are ever observed in production, escalate to Approach B (list-based port + `Ambiguous` variant + ADR-005 amendment) — no port-signature change needed, just the use case + adapter body. |
| 2 | **Case sensitivity of `DES`.** `varchar(100)` defaults to the database collation. Production MSSQL default is `SQL_Latin1_General_CP1_CI_AS` (case-insensitive). `findFirstByDesIgnoreCase` is a Spring Data derived query that translates to `WHERE UPPER(des) = UPPER(?)` on most dialects, but exact semantics depend on the database backend. | LOW | `IgnoreCase` derived query + IT scenario pins case-insensitive behaviour against H2 `MODE=MSSQLServer`. If H2 differs from production MSSQL, fallback to `WHERE UPPER(des) = UPPER(:des)` (same SQL-boundary normalisation precedent as `wingest_postal_codes` design §10.2). |
| 3 | **Collation divergence between H2 IT and production MSSQL.** Same risk profile as postal-codes design §10.2. | LOW | H2 IT pins the case-insensitive contract (same `MODE=MSSQLServer` profile). If H2 differs, apply the same `UPPER()` normalisation in the adapter's `@Query`. |
| 4 | **Projection field set is too narrow.** Bridge may eventually need more than `FORPAG` + `DES` + `RECIMP` (e.g. provider/sales may need `RECIMP` or another flag). Customer entity stores only `forpag char(2)` today, but downstream consumers may require more. | LOW–MEDIUM | Projection ships with **3 fields** (`FORPAG`, `DES`, `RECIMP`) — `RECIMP` included preemptively for forward-looking safety (user confirmed). Projection is a `record`, additive — widening later is a non-breaking change to the consumer contract. |
| 5 | **Future consumer use cases (RF-4/5/7/8) not in scope.** Each module's `SyncXxxUseCaseImpl` will inject `LocatePaymentMethodUseCase` to translate Datom's payment-method name → FORPAG code. That integration is a separate change. | MEDIUM | Out of scope per launch prompt. Use case ships **without a caller**, exercised by Spring context startup + the ~6 unit-test scenarios. End-to-end coverage lands with the first consumer change. |
| 6 | **MSSQL driver not yet wired** (AGENTS.md §6.2). This change uses H2 `MODE=MSSQLServer` only — no production DataSource, no Testcontainers. | LOW (precedent-managed) | Mirrors the postal-codes precedent exactly. Production wiring deferred to a future `wingest-payment-methods-adapter` change (parallel to `wingest-postal-codes-adapter`). |
| 7 | **Adapter precedence at startup.** `@Component` without `@ConditionalOnProperty` means a future SQLpyme adapter co-wired with Wingest causes ambiguous bean. | LOW | Same precedent as `wingest_postal_codes` design §11.7. Javadoc note on `WingestPaymentMethodQueryAdapter` records the precedence contract. Deferred production-wiring follow-up owns the `@ConditionalOnProperty` swap. |
| 8 | **Naming clash with deferred `FormaPago` / `PaymentMethod` domain VO.** SPEC.md §"Auxiliary Tables" mentions Datom's payment-method concept. A future `FormaPago` or `PaymentMethod` domain VO (representing Datom's payment-method concept) might live in `domain/valueobjects/`. The projection + port + use case here must NOT collide. | LOW | Output is `PaymentMethodProjection` (record in `infrastructure/projection/`); port is `ExternalPaymentMethodQuery`; use case is `LocatePaymentMethodUseCase`. Any future domain VO can be `PaymentMethod` or `FormaPago` in `domain/valueobjects/`. No collision; ADR-005 §6 explicitly separates domain types from reference-data projections. |
| 9 | **No `@Component` qualifier in the consumer module's autowiring.** The four business modules will inject `LocatePaymentMethodUseCase`; with two adapters potentially on the classpath, the port injection must be unambiguous. | LOW | ADR-005 §3 — the business module injects the **use case** (`LocatePaymentMethodUseCase`), not the port. There is one `LocatePaymentMethodUseCase` bean regardless of which ERP adapter is wired. Mirrors the postal-codes precedent. |
| 10 | **`RECIMP bit` mapping in H2.** `bit` is a MSSQL type; H2 supports it via `BIT`/`BOOLEAN`. JPA `@Column` mapping needs verification. | LOW | IT scenario pins round-trip for both `true` and `false`. If H2 mapping fails, fallback to `@Convert(BooleanToIntConverter.class)` or store as `Boolean` via the same `TrimmedStringConverter` (precedent from `customer/`). |

---

## 8. Decisions baked in

| # | Decision | Value | Source |
|---|---|---|---|
| 1 | Lookup algorithm | Single step: `findByName(name)` → `findFirstByDesIgnoreCase(name)` → map to projection. If `name == null` or `name.isBlank()` → `Error(Validation)`. If `Optional.empty()` → `Error(NotFound)`. If `Optional.of(p)` → `Ok(p)`. | User 2026-09-22 (Approach A confirmation). |
| 2 | `DES` uniqueness assumption | `DES` is unique in production (content fact, not schema fact). `findFirstByDesIgnoreCase` is safe. No `Ambiguous` variant in `PaymentMethodError`. | User 2026-09-22 confirmation. |
| 3 | Module | `shared/` with new `application/{ports,usecase}/`, new `infrastructure/projection/`, and new `infrastructure/external/wingest/paymentmethod/{entity,mapper,repository}/` sub-packages. | User 2026-09-22 + ADR-005 §6 (payment methods listed as second qualifying subtree). |
| 4 | Strategic context | Wingest is a tactical patch. SQLpyme replaces later. Projection + port + use case MUST be ERP-agnostic; all Wingest-specific ugliness (`varchar(100)` collation, `char(2)` PK, `bit` flag) lives in the adapter. | User 2026-09-22 + mirror `wingest_postal_codes/proposal.md` §5. |
| 5 | Projection shape | `record PaymentMethodProjection(String forpag, String des, boolean recimp)` — 3 fields. | User 2026-09-22. |
| 6 | Input type | Raw `String name` (per T-C9 of `wingest_postal_codes` — no VO). | T-C9 precedent. |
| 7 | Return type | `Result<PaymentMethodProjection, PaymentMethodError>` for the use case. `Optional<PaymentMethodProjection>` for the port (per ADR-005 §"Why ports do NOT wrap reference-data reads in `Result<T, E>`"). | ADR-005 §"Why ports do NOT wrap…" + `wingest_postal_codes/proposal.md` §5 decision 5. |
| 8 | Use case name | `locate` (Spanish imperative). Port method `findByName`. | Mirror `wingest_postal_codes/proposal.md` decisions 6, 12. |
| 9 | `TrimmedStringConverter` | REUSE the existing one from `wingest_postal_codes` (already in `shared/.../wingest/converter/`). NOT duplicate. | Postal-codes precedent (the converter is package-shared). |
| 10 | Test strategy | H2 `MODE=MSSQLServer` for IT (mirror postal-codes). No Testcontainers MSSQL in this change. | AGENTS.md §6.2 + mirror `wingest_postal_codes/proposal.md` decision 9. |
| 11 | Production wiring | NOT in this change (no `@ConditionalOnProperty`, no `application-wingest.yml`). Deferred to `wingest-payment-methods-adapter` follow-up. | Out of scope §3.2. |
| 12 | No REST exposure | No `@RestController`, no Swagger annotations. Use case is purely an internal cross-module collaborator. | §3.2 out of scope + mirror `wingest_postal_codes/proposal.md` decision 11. |
| 13 | No write operations | No `save(...)`, no `delete(...)`. Reference-data lookup is read-only. | ADR-005 §"Reference-data projections". |
| 14 | Port methods | ONE method (`findByName`). NOT three (no cascade needed — `forpag.DES` is clean). | ADR-005 §6 + user 2026-09-22 (Approach A). |

---

## 9. Rollback Plan

If this change ships and must be reverted:

1. **Revert the commits** (`git revert <merge-commit>`) — the change is isolated to `shared/` and `openspec/wingest_payment_methods/`.
2. **No DataSource changes** — production DataSource config is in the deferred follow-up, so reverting this change does not break a running app's connection to Wingest (because there is no production wiring yet).
3. **No downstream consumers** — no caller invokes `locatePaymentMethod` yet. Reverting is purely a code removal.
4. **Remove the `@Bean` method** added to `SharedConfiguration.java` — single-method revert, ~10 LoC deletion.
5. **No migration needed** — no persistent state is touched; no DB schema changes.

Rollback cost: ~15 minutes (one revert + clean rebuild). Lower blast
radius than `wingest_postal_codes` (no precedent shifts, no `pom.xml`
change, no shared-deps addition — `shared/` is already wired with JPA +
H2).

---

## 10. Dependencies

- **External**: Wingest DDL for the `forpag` table (columns `FORPAG char(2)` PK, `DES varchar(100)`, `RECIMP bit`). The design phase MUST verify the column types against the actual DDL before coding (parallel to `wingest_postal_codes` design §"Open verification flagged for the design phase" §1).
- **Internal**: `shared/.../result/Result.java` (reused), `shared/.../converter/TrimmedStringConverter.java` (reused from `wingest_postal_codes`), `shared/.../domain/exception/DomainException.java` (reused if needed for VO compact constructors — though this change creates no new VOs).
- **Build**: no new Maven dependencies. `spring-boot-starter-data-jpa`, `spring-boot-starter-test`, `com.h2database:h2` already in `shared/pom.xml` since `wingest_postal_codes` (T-C1).
- **Blockers**: none. The exploration is complete (per `openspec/wingest_payment_methods/explore.md`). The user has resolved the major product decisions (Approach A, `DES` uniqueness, 3-field projection shape, raw `String` input, no cascade, no consumer wiring). Only the `RECIMP bit` H2 mapping verification remains as a design-phase concern (Risk #10).

---

## 11. Success Criteria

- [ ] `./mvnw -pl shared test` runs unit tests green: `PaymentMethodProjectionTest`, `PaymentMethodsEntityMapperTest`, `WingestPaymentMethodQueryAdapterTest`, `LocatePaymentMethodUseCaseImplTest` (≥ 6 scenarios covering hit, miss → NotFound, null name → Validation, blank name → Validation, framework exception propagates, port called exactly once).
- [ ] `./mvnw -pl shared verify` runs the integration test `PaymentMethodsEntityMappingIT` green against H2 `MODE=MSSQLServer`, covering: 3-column round-trip, `RECIMP` true/false round-trip, case-insensitive match (`"30-day Receipt"` matches `"30-DAY RECEIPT"`), excluded columns (`TS`, `IDRECNO`, `uts`) absent.
- [ ] `./mvnw -pl app compile` succeeds — proves the new `@Bean` wiring in `SharedConfiguration` doesn't break the app context.
- [ ] `grep -rn 'org.springframework\|jakarta.persistence' shared/src/main/java/com/digalco/erp/shared/application/` returns empty for the new files (`ExternalPaymentMethodQuery`, `LocatePaymentMethodUseCase`, `LocatePaymentMethodUseCaseImpl`, `PaymentMethodError`).
- [ ] `ExternalPaymentMethodQuery` interface declares **only domain / standard-library types** in its signature — `String name` in, `Optional<PaymentMethodProjection>` out. No `String[]`, no JPA annotations, no Spring annotations (verified via `grep`).
- [ ] `WingestPaymentMethodQueryAdapter` body has **zero `@Query` strings** — the `adapterNeverComposesSql` reflection test stays trivially green. A SQLpyme-implementable adapter would not need to import anything from `infrastructure/external/wingest/paymentmethod/` (verified by inspection: `grep -r 'infrastructure.external' shared/src/main/java/com/digalco/erp/shared/application/` returns empty).
- [ ] No production DataSource is wired — `SharedConfiguration` adds only the `@Bean` method, no `@ConditionalOnProperty`, no `application-wingest.yml`. Production wiring is the deferred follow-up.
- [ ] Conventional commit message: `feat(shared): Wingest payment-method lookup (single-step reference-data projection)`.

---

## 12. Deliverables preview (for `sdd-tasks`)

> High-level task groups. NOT broken into actionable tasks with checks yet.

- **T1: Projection + mapper** — `PaymentMethodProjection` record + `PaymentMethodsEntityMapper` static `toProjection(entity)` + unit tests. RED-first. ~30 LoC production + ~60 LoC tests.
- **T2: Port + use case + error** — `ExternalPaymentMethodQuery` interface (1 method), `PaymentMethodError`, `LocatePaymentMethodUseCase`, `LocatePaymentMethodUseCaseImpl` + unit tests. RED-first, ~6 scenarios. ~80 LoC production + ~200 LoC tests.
- **T3: JPA entity + converter reuse + IT** — reuse `TrimmedStringConverter` (zero new files); new `PaymentMethodsEntity` (3 columns). `PaymentMethodsEntityMother` + `PaymentMethodsEntityMappingIT`. ~50 LoC production + ~150 LoC tests.
- **T4: Spring Data repo + adapter + wiring** — `PaymentMethodsJpaRepository` (1 derived query) + `WingestPaymentMethodQueryAdapter` (port impl). Modify `SharedConfiguration` to add 2nd `@Bean` method. Adapter tests use Mockito on Spring Data repo + reflection test. ~50 LoC production + ~100 LoC tests.
- **T5: Test infrastructure reuse** — zero new files (reuse `SharedJpaTestConfiguration`, `application-test.yml`, `SqlCapture`, `logback-test.xml` from `wingest_postal_codes`).

Total LoC estimate (production + tests): **~720 LoC**. **No `pom.xml` change, no Maven dependency additions.**

---

## 13. Review Workload Forecast

Estimated authored changed lines (additions + deletions, excluding generated files, including test code):

| Group | Production LoC | Test LoC | Total |
|---|---|---|---|
| Projection + mapper (T1) | ~30 | ~60 | ~90 |
| Port + use case + error (T2) | ~80 | ~200 | ~280 |
| JPA entity + IT (T3) | ~50 | ~150 | ~200 |
| Spring Data + adapter + wiring (T4) | ~50 | ~100 | ~150 |
| **TOTAL** | **~210** | **~510** | **~720** |

This **exceeds** the 400-line PR review budget by a factor of ~1.8x. The change is large because (a) it spans 2 layers (application + infrastructure) and creates a sibling subtree, (b) it carries ~510 LoC of tests (TDD mode, AGENTS.md §5), and (c) it includes the precedent extension (third `infrastructure/external/wingest/` subtree — same shape as `postal-codes/`, not a new pattern).

**Forecast: `medium` — recommend chained PR slices.**

Suggested chained slices (the design phase should refine):

1. **Slice 1 — Projection + mapper + use case + error** (T1 + T2). ~110 LoC production + ~260 LoC tests. Self-contained; pure-Java, Spring-free; no JPA yet. Builds on `shared/.../result/Result.java` only. ~370 LoC — **at the budget boundary**.
2. **Slice 2 — JPA entity + adapter + wiring** (T3 + T4). ~100 LoC production + ~250 LoC tests. Depends on Slice 1. ~350 LoC — **at the budget boundary**.

The orchestrator applies the delivery strategy `ask-on-risk` to these slices — each slice is its own PR. **Both slices are at the 400-line boundary, not above it**, so the forecast is medium (not high).

**Chained PRs recommended: Yes.**
**400-line budget risk: Medium** (the unified change is ~720 LoC; per-slice average is ~360 LoC, just under the budget).
**Decision needed before apply: Yes** — user must confirm (a) the chained-PR slicing, (b) the 3-field projection shape (`FORPAG` + `DES` + `RECIMP`) is acceptable, (c) the `RECIMP bit` H2 mapping works as expected (design-phase verification).

---

*End of proposal. No code produced. No file outside `openspec/wingest_payment_methods/proposal.md` modified.*

---

## Envelope (per `sdd-phase-common.md` Section D)

**status**: success

**executive_summary**: Proposal for `wingest_payment_methods` authored at `openspec/wingest_payment_methods/proposal.md`. Adopts Approach A (single-method port, strict unique-by-name, `findFirstByDesIgnoreCase`), mirrors the `wingest_postal_codes` structural precedent 1:1 with the only deviation being one port method instead of three, and ships a 3-field projection (`FORPAG` + `DES` + `RECIMP`) with no cascade, no production DataSource, and no cross-module consumer wiring. ~720 LoC across 4-5 work-unit commits, 2 chained-PR slices each at the 400-line boundary.

**artifacts**:
- Written: `openspec/wingest_payment_methods/proposal.md` (this file).
- Read: `openspec/wingest_payment_methods/explore.md`, `openspec/wingest_postal_codes/proposal.md`, `openspec/wingest_postal_codes/spec.md`, `openspec/specs/postal-code-lookup/spec.md`, `docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md`, `docs/requirements/SPEC.md`, `skills/clean-architecture/SKILL.md`.

**next_recommended**: `sdd-spec` — ready to write the `payment-method-lookup` delta spec at `openspec/changes/wingest_payment_methods/specs/payment-method-lookup/spec.md` (project layout uses `openspec/wingest_payment_methods/specs/payment-method-lookup/spec.md`).

**risks** (10, full table in §7; top three):
- `DES` uniqueness is a content fact, not a schema fact — user-confirmed but recorded in javadoc + risk row #1. LOW likelihood.
- H2 collation divergence with production MSSQL `SQL_Latin1_General_CP1_CI_AS` — mitigated by `MODE=MSSQLServer` profile + IT scenario. LOW likelihood.
- Future cross-module consumers (RF-4/5/7/8) not in scope — separate follow-ups parallel to `wingest-postal-codes-adapter`. MEDIUM.

**skill_resolution**: paths-injected — 4 skills loaded (sdd-propose, sdd-phase-common, openspec-convention, clean-architecture).