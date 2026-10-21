---
name: truncation-policy
description: >
  Apply the field-level round-trip vs. derived truncation policy from ADR-009
  when adding, classifying, or reviewing a field that flows from Datom to the
  external ERP (Wingest today, SQLpyme later). Load when extending an entity
  mapper, deciding whether a behaviour accepts or rejects overflow, picking
  the cap constant location, choosing between truncate and 422, writing the
  error message for a long fiscal field, or auditing tests that exercise long
  values against the SQL Server test container. Trigger phrases: truncate, truncation, round-trip,
  derived field, CIF too long, IBAN length, 422 validation, ERP external
  capacity, legal document, verifactu, mapper MAX, EntityMapper, @Column
  length, varchar overflow, cap, dimension limit.
license: Apache-2.0
metadata:
  author: gentle-ai
  version: "1.0"
---

# Truncation Policy (erp bridge)

> When to activate: adding or reviewing a field that flows from the domain to the external ERP; classifying a field as round-trip or derived; placing the cap constant; choosing between silent truncate and HTTP 422; writing the standard error message for a too-long fiscal identifier; auditing tests that exercise long values against the SQL Server test container (ADR-019).

## Core Principle

Every field that flows from the bridge to the external ERP falls in **exactly one** of two classes. **Round-trip** fields (CIF, NIF, IBAN, BIC) must be **rejected with HTTP 422** when they exceed the ERP cap — silent truncation would corrupt verifactu invoices and printed receipts. **Derived** fields (legal name, trade name, email, city, notes) are **silently truncated** to the ERP cap — display fields are disposable. The decision question is: *"Will the external ERP print this value on a legal document (verifactu, bank receipt, printed invoice)?"* Yes → round-trip. No → derived. The cap constant lives in the **mapper**; the enforcement (422) lives in the **adapter**; the domain stays ERP-agnostic.

## Scoring

Score each diagnostic 0 (fail) / 1 (warn) / 2 (pass). Pass band: **6/6**.

| # | Diagnostic | Pass criterion | How to verify |
|---|------------|----------------|---------------|
| 1 | Field that prints on a legal document (CIF / NIF / IBAN / BIC) is silently truncated by the mapper | The adapter returns `Result.Error(ValidationError)` for overflow; mapper does NOT call `truncate(...)` on it | `grep -n 'truncate' <module>/infrastructure/external/<vendor>/<capability>/mapper/<Module>EntityMapper.java` — round-trip fields MUST NOT be truncated |
| 2 | Field that is display-only is rejected with 422 in the adapter | The mapper truncates the field to its cap; the adapter does not check the field's length | Read the adapter's `save(...)`; the round-trip block lists only the round-trip fields (CIF / IBAN / BIC), never derived fields |
| 3 | Cap constant lives outside the entity mapper (in the entity, the DTO, the use case, or the domain) | Cap constant (`<FIELD>_MAX = N`) lives in `<Module>EntityMapper.java`, mirrors the entity's `@Column(length=N)` | `grep -rn '<FIELD>_MAX = ' <module>/infrastructure/external/` — every constant is declared in the mapper |
| 4 | DTO carries `@Size(max=N)` on a round-trip field (e.g., CIF) | DTO has NO `@Size(max=...)` on round-trip fields | `grep -B2 '@Size' <module>/application/dto/*Dto.java` — round-trip fields are commented with `@Schema(description)` only |
| 5 | Length check on a round-trip field lives in the use case or domain | Length check is the **adapter's** responsibility; use case is ERP-agnostic | Read the use case `*UseCaseImpl`; the check is absent — the use case calls `gateway.save(...)` and lets the adapter enforce |
| 6 | Test asserts a `varchar(N)` overflow raises a DDL error from the engine | Test asserts `Result.Error` branch + `countCustomerRows == 0`; the assertion must not depend on engine-specific DDL behaviour | Read the IT test for `CifLength` (or equivalent); assertions are on `Result` and row count, not on a Hibernate `DataIntegrityViolationException` |

**Pass band: 6/6.** Anything below is a code-review reject. Re-run after every entity-mapper change, every gateway save-path change, and every new fiscal field.

### 1. The two classes — round-trip vs. derived

**Core concept:** every field that flows Datom → domain → mapper → ERP entity falls into one of two classes. Apply the decision question literally: *"Will the external ERP (Wingest today, SQLpyme later) print this value on a legal document that travels to an external system — verifactu, bank, hacienda?"* If yes → **round-trip**. If no → **derived**.

**Why it works:** the legal-document question is the right discriminator because it answers "who suffers if the value is silently truncated?". A truncated CIF on a verifactu invoice fails the AEAT check; the operator never finds out; the customer books wrong. A truncated `tradeName` on a printed report is a presentation choice; the operator sees the full name in Datom. The question also survives a vendor swap — when SQLpyme replaces Wingest, the classification of every field is unchanged; only the cap number may move.

| Class | Behaviour on overflow | Examples (Wingest `clientes`) |
|---|---|---|
| **Round-trip** | **Reject with HTTP 422**; no insert; no truncate | `cif` (varchar 20) |
| **Derived** | **Truncate silently** to the ERP cap | `nom` (120), `nomcom` (50), `email` (100), `percon` (50), `cal2` (100), `pob` (50), `estado` (25), `pais` (25), `libre1` (50), `obs` (varchar(MAX)), `obsint` (varchar(MAX)) |

**Anti-patterns (block at code review):**

- ❌ Truncating everything to be safe — produces silent fiscal corruption on `cif` / `iban` / `bic`. Catastrophic and unacceptable.
- ❌ Rejecting everything to be safe — converts the bridge into a wall for valid Datom customers with long display names. Equally catastrophic.
- ❌ Classifying by origin ("Datom vs. ERP Externo") — ADR-009 §5.4: the bridge never preserves. The right test is "who depends on the exact value", not on the data's lineage.

### 2. Where each piece lives in the code

**Core concept:** three files hold three responsibilities. The **mapper** holds the **cap constant** and the **truncate call** (for derived fields). The **adapter** holds the **length check** (for round-trip fields). The **DTO**, **use case**, and **domain** stay free of these concerns.

**Why it works:** the mapper is the only layer that already knows the column's DDL — it mirrors `@Column(length=N)`. Adding `<FIELD>_MAX = N` to the mapper is zero new information. The adapter is the layer whose contract is "the sync to the ERP succeeded" — a 422 branch on `Result.Error` is the natural place for the rejection. The DTO is a contract with Datom, not with Wingest; capping the DTO rejects VATs that Datom considers valid (e.g., PT + 18 chars). The use case is ERP-agnostic; capping it leaks Wingest's varchar into the orchestration. The domain must not know what ERPs exist (ADR-009 §3.2, ADR-006 §1.4).

> **Example (erp) — `customer/infrastructure/external/wingest/customer/mapper/CustomerEntityMapper.java`:**
>
> ```java
> public final class CustomerEntityMapper {
>     // Cap mirrors @Column(length=20) on CustomerEntity.cif
>     public static final int CIF_MAX = 20;
>     // Cap mirrors @Column(length=120) on CustomerEntity.nom
>     public static final int NOM_MAX = 120;
>
>     public static String truncate(String value, int max) {
>         return value == null ? null : (value.length() <= max ? value : value.substring(0, max));
>     }
>
>     public static String resolveCif(String cif) {
>         // CIF is round-trip — mapper is a pure projector.
>         // The adapter checks length; the mapper just copies.
>         return cif;
>     }
>
>     public static String resolveNom(String legalName) {
>         // nom is derived — mapper truncates to the cap.
>         return truncate(legalName, NOM_MAX);
>     }
> }
> ```
>
> **Example (erp) — `customer/infrastructure/external/wingest/customer/gateway/WingestCustomerGateway.save(...)`:**
>
> ```java
> public Result<Customer, ErrorSincronizacion> save(Customer customer) {
>     var cif = CustomerEntityMapper.resolveCif(...);
>     if (cif.length() > CustomerEntityMapper.CIF_MAX) {
>         return new Result.Error<>(new ErrorSincronizacion.ValidationError(
>             "El cif del cliente excede los " + CustomerEntityMapper.CIF_MAX
>             + " caracteres del ERP Externo (tiene " + cif.length() + "). "
>             + "No se puede truncar el identificador fiscal."));
>     }
>     // ... ERP-specific caps, then lookups, then map, then persist ...
> }
> ```

**Anti-patterns:**

- ❌ Putting the cap constant in the entity (`CustomerEntity.CIF_MAX = 20`) — the entity is JPA-annotated and shared with other mappers; constants leak. The mapper is the layer that mirrors `@Column(length=N)`; the constant lives there.
- ❌ Putting the length check in the mapper — the mapper stops being a pure projector; any future consumer (CSV export, debug endpoint) inherits the validation logic it does not need (ADR-009 §3.3).
- ❌ Putting the length check in the use case — leaks the ERP's column into the orchestration; couples the use case to Wingest's varchar.

### 3. The standard error format and order of operations

**Core concept:** round-trip rejection messages follow a fixed template. `*El {campo} del {entidad} excede los {MAX} caracteres del ERP Externo (tiene {M}). No se puede truncar el identificador fiscal.*` Variables: `{campo}` is the Spanish field noun (`cif`, `bic`); `{entidad}` is the entity (`cliente`, `proveedor`). The raw value is **never** echoed (PII / RGPD / verifactu audit). The order of operations in the gateway is fixed: **round-trip validation → ERP-specific caps → lookups → map → persist**. Fail fast.

**Why it works:** the template is uniform across fields and entities, so an operator triaging a 422 recognises the shape instantly. Echoing the raw value would leak the fiscal identifier into logs that may flow to non-secure surfaces; the length alone carries enough signal for the operator to fix the upstream. The order matters: failing the round-trip check **before** running the postal-code and payment-method lookups saves a database roundtrip per rejected CIF and keeps logs clean.

| Step | What it enforces | Why this position |
|---|---|---|
| 0a | Round-trip length check (e.g., CIF) | Reject fiscal corruption **first**; no lookups needed |
| 0b | ERP-specific caps (e.g., paymentDays.size ≤ 2) | Reject schema-shaped impossibilities early |
| 1 | Cross-module lookups (postal code, payment method) | Validate references before persisting |
| 2 | Map domain → Entity | Pure projection; no decisions |
| 3 | Persist (JPA save) | Last; only when every preceding step passed |

**Anti-patterns:**

- ❌ Echoing the raw CIF / IBAN in the error message (`"...excede los 20 caracteres (tiene 'B1234567890123456789012')..."`) — leaks PII; logs feed downstream systems that may not be RGPD-compliant.
- ❌ Running the lookups **before** the round-trip check — wastes a query per rejected CIF; obscures the real cause in logs.
- ❌ Persisting the entity **before** the round-trip check — even if the JPA flush fails, the partially-built row has touched the persistence context; harder to clean up.

### 4. Worked example — adding a new round-trip field

**Core concept:** when a new fiscal field lands (e.g., `IBAN` on a future `provider/` adapter), the addition is mechanical across five places: entity DDL (`@Column(length=N)`), mapper constant (`IBAN_MAX = 0` mirroring the DDL), mapper projector (no truncate; the field passes through), adapter check (length guard before lookups), test (assert `Result.Error` + row count = 0).

**Why it works:** the five places are the same five places the existing CIF guard occupies. TDD adds a failing test that asserts `IBAN of 35 chars fails with 422`; the test sees `Result.Error(ValidationError)` after the adapter is updated; the row count stays 0. Each step is test-driven, mechanical, and reviewable.

> **Example (erp) — `WingestCustomerGatewayIT` for `IBAN`:**
>
> ```java
> @Test
> void iban_exceeding_wingest_limit_fails_with_422_and_no_insert() {
>     var dto = baseCustomerDto().withIban("ES".repeat(20)); // >34
>     var result = gateway.save(mapper.toDomain(dto));
>
>     assertThat(result).isInstanceOf(Result.Error.class);
>     assertThat(((Result.Error<?, ?>) result).cause())
>         .isInstanceOf(ErrorSincronizacion.ValidationError.class);
>     assertThat(countCustomerRows()).isZero();
> }
> ```

**Anti-patterns:**

- ❌ Adding only the mapper cap and the adapter check without the IT test — the length check is the line of defense; if it regresses, only the test catches it.
- ❌ Asserting that the engine raises `DataIntegrityViolationException` on overflow — that is the symptom of a **missing** guard, not the bridge's contract. The assertion is a false pass.

### 5. Cross-module duplication is the design

**Core concept:** each module that ships a round-trip field declares its own classification table in its mapper. There is **no global registry** of round-trip fields. `customer/` lists CIF; `provider/` lists CIF again (it has the same verifactu story); `catalog/` lists nothing (products are not subjects of fiscal documents); `sales/` and `purchasing/` inherit CIF transitively (their line items reference customer / provider).

**Why it works:** the cap is **per-ERP-and-table**, not shared across modules. Centralising the classification would force a single source of truth that erases the per-table cap. When SQLpyme ships, its CIF cap may differ from Wingest's; each module's mapper carries its own constant. The duplication is intentional and documented (ADR-009 §4.2.1).

| Module | Owns which round-trip fields | Typical cap (Wingest) |
|---|---|---|
| `customer/` | `cif` | 20 |
| `provider/` | `cif` | 20 |
| `catalog/` | (none — products are not fiscal subjects) | n/a |
| `sales/` | (transitive — inherits via customer) | n/a |
| `purchasing/` | (transitive — inherits via provider) | n/a |

**Anti-patterns:**

- ❌ Building a global `RoundTripFields.CIF` registry — caps are per-table; a global registry hides the per-table reality and breaks when SQLpyme ships with a different cap.
- ❌ Forgetting the `provider/` CIF round-trip because "we already have CIF on customer" — the `proveedores` table is a separate physical table with its own varchar(20) cap; both must be guarded.

### 6. Tests assert behaviour, not DDL

**Core concept:** the integration test profile is a **real SQL Server** (ADR-019), which **does** enforce `@Column(length=N)`: a string longer than the column length is rejected by the engine, with a generic `DataIntegrityViolationException` instead of the bridge's `ValidationError`. Tests for round-trip rejection MUST therefore assert the `Result.Error(ValidationError)` branch **and** the row count (`countCustomerRows == 0`), not the DDL error. The pattern is `WingestCustomerGatewayIT.CifLength` (per ADR-009 §4.2.3).

**Why it works:** the contract is **what the bridge decides** — the adapter's `Result.Error`, which is what the controller maps to 422. An engine error is a downstream symptom: it proves the guard did *not* run (a regression), not that the guard behaved as designed. Asserting the `Result` branch pins the designed behaviour, and the row count proves the order of operations — the check ran before `jpa.save(...)`.

> **Example (erp) — `WingestCustomerGatewayIT.CifLength`:**
>
> ```java
> @Test
> void cif_exceeding_wingest_limit_returns_validation_error_and_no_insert() {
>     var dto = baseCustomerDto().withCif("A".repeat(200)); // > 20 chars
>     var result = gateway.save(mapper.toDomain(dto));
>
>     assertThat(result)
>         .isInstanceOf(Result.Error.class);
>     assertThat(((Result.Error<?, ?>) result).cause())
>         .isInstanceOf(ErrorSincronizacion.ValidationError.class);
>     assertThat(countCustomerRows()).isZero(); // behaviour assertion, NOT DDL assertion
> }
> ```

**Anti-patterns:**

- ❌ Asserting `assertThatThrownBy(() -> gateway.save(dto)).isInstanceOf(DataIntegrityViolationException.class)` — it asserts the symptom of a missing guard instead of the contract; the engine's generic error is not the bridge's `ValidationError`. The branch in the `Result` is what the controller maps to 422.
- ❌ Skipping the row-count assertion — a passing `Result.Error` does not prove the adapter **did not** persist a partial row first. The count assertion is the proof that the order-of-operations is correct (the check ran before `jpa.save(...)`).

## Project Anchors

> If `AGENTS.md` or any ADR contradicts this skill, **the docs win**. This skill is the operative encoding; the docs are the truth.

Canonical sources this skill defers to (do NOT duplicate their content here — link only):

- **`AGENTS.md §2.1`** — *Layers per module* — the project's golden rule that locates the mapper in `infrastructure/external/<vendor>/<capability>/mapper/` and the adapter in `…/gateway/`; the policy that places the round-trip check in the adapter without leaking into `domain/` or `application/`.
- **`AGENTS.md §6.2`** — *MSSQL: wired in tests, not yet in production* — the production MSSQL DataSource is deferred; the integration tests run against a real SQL Server container (ADR-019), which is why the IT tests cannot rely on DDL-level rejection of `@Column(length=N)` overflows as the asserted contract.
- **`docs/architecture/adr/ADR-019-testcontainers-mssql-singleton.md`** — the integration-test environment: a real SQL Server engine (Testcontainers, Singleton) in which the ITs of §6 above run.
- **`docs/architecture/adr/ADR-009-politica-truncado-campos-sync-erp.md`** — the canonical policy. §2.1 (the two classes), §2.2 (the encoding rule — cap in mapper, truncate in mapper for derived, check in adapter for round-trip), §2.3 (where NOT to encode — DTO, use case, domain), §2.4 (the error template), §3.2 / §3.3 / §3.4 (rationale for placement), §5 (alternatives considered).
- **`docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` §1.4 + §3.2** — `VatNumber` reduced to a carrier (no length check in domain). This ADR-009 layer completes the picture: the cap lives in the mapper, the check lives in the adapter.
- **`docs/requirements/SPEC.md` RF-4** — the customer sync that motivates the CIF round-trip guard; RF-5 (provider) carries the same obligation by composition.

If `ADR-009` changes (new field class, new error template, new placement rule), this skill's anchors update; the scoring rubric is a *checklist* derived from those docs, not an alternative source of truth. When the docs change, re-run `sdd-verify` against this skill using the same spec format as `sdd-verify-report-skill_clean_architecture.md`.