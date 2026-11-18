---
name: jpa-repository-conventions
description: >
  Apply the natural-PK UPSERT semantics from ADR-012 (and the reload-after-
  UPSERT write pattern from ADR-007 §3.8) to every JPA repository in the
  bridge that persists a Datom-sourced entity into the external ERP. Load
  when adding a new repository under `infrastructure/erp/<vendor>/repository/`,
  deciding whether to use `@Version` or pessimistic locking, deciding whether
  to write a native UPSERT query, choosing between `existsById` + `save` and
  `save` alone, writing the write-path of a `<Vendor><Module>Gateway`, deciding
  whether to reload the entity after `save()` for projection, or auditing a
  test that asserts the row exists after the UPSERT. Trigger phrases: JPA
  repository, JpaRepository, save(), UPSERT, EntityManager.merge, natural PK,
  natural identifier, @Version, optimistic locking, @Lock, PESSIMISTIC_WRITE,
  pessimistic locking, single-writer, single-caller, Datom code, reload after
  save, reload-after-UPSERT, findById after save, orElseThrow missing row,
  audit timestamps, server-side defaults, EntityManager direct, INSERT ON
  DUPLICATE KEY UPDATE, native UPSERT.
license: Apache-2.0
metadata:
  author: gentle-ai
  version: "1.0"
---

# JPA Repository Conventions (erp bridge)

> When to activate: adding or reviewing a `JpaRepository` whose `@Id` is a non-null natural key sourced from Datom; deciding whether to introduce `@Version` or pessimistic locking; choosing the write-path of a `<Vendor><Module>Gateway` (UPSERT, reload, project); auditing tests for "row exists after UPSERT"; deciding whether to bypass `JpaRepository.save(...)` with a native UPSERT query; reconciling the write path with cross-module projections (`PostalCodeProjection`, `PaymentMethodProjection`).

## Core Principle

Every JPA repository in the bridge that persists a Datom-sourced entity into the external ERP (Wingest today, SQLpyme later) is a **`JpaRepository<T, ID>` with a non-null `@Id`** — the natural key coming from Datom. **`save(entity)` is UPSERT** by virtue of `EntityManager.merge(...)`: UPDATE if present, INSERT if not. **No `@Version`**, **no `@Lock(PESSIMISTIC_*)`**: the bridge is single-caller (ADR-001 §2.2), so the architectural invariant protects against races. **The write path always reloads via `findById` after `save`** (reload-after-UPSERT, ADR-007 §3.8) to capture audit timestamps, server-side defaults, and the resolved projection that the write path already used.

> **Scope note — the counter repository is exempt.** These rules govern repositories that persist a **Datom-sourced entity**. `shared/infrastructure/erp/wingest/counter/WingestNewContadorJpaRepository` does not: it persists Wingest's own counter table, whose keys and numbers are not Datom's. It legitimately uses `@Modifying` bulk updates (`advanceIfGreater` — monotonic advance; `increment` — atomic `SET numero = numero + 1` for the Wingest-internal technical sequences). The rationale and the exact boundary between the two counter families are in [ADR-026](../../docs/architecture/adr/ADR-026-dualidad-contadores-wingest.md). Do not extend that exemption to any Datom-sourced repository.

## Scoring

Score each diagnostic 0 (fail) / 1 (warn) / 2 (pass). Pass band: **6/6**.

| # | Diagnostic | Pass criterion | How to verify |
|---|------------|----------------|---------------|
| 1 | `JpaRepository` write path uses `EntityManager.persist`/`merge` directly via `@PersistenceContext`, or a `@Modifying` UPSERT `@Query`, or `existsById` followed by `save` | The repository uses `JpaRepository.save(entity)` only; no `EntityManager` injected; no `@Modifying` UPSERT `@Query`; no `existsById` gate | `grep -rn '@PersistenceContext\|@Modifying\|existsById' <module>/infrastructure/erp/<vendor>/repository/` returns empty — **except** the Wingest counter repository (see the scope note below) |
| 2 | Entity declares a `@Version` field to guard against concurrent writers | The entity has **no `@Version`** field; concurrency protection is the single-caller invariant (ADR-001 §2.2), not the framework | `grep -rn '@Version' <module>/infrastructure/erp/<vendor>/entity/` returns empty |
| 3 | `<Vendor><Module>Gateway.save(...)` writes the entity, then projects the input domain directly to the DTO without re-reading the row | The gateway reloads via `findById(code)` after `save(entity)` and projects the **reloaded** entity, not the input | Read the gateway's `save` body — there is a `findById` call after the `save` call; the projection uses the reloaded entity |
| 4 | Reload returns `Optional<CustomerEntity>` and the gateway calls `.orElse(null)` or propagates the `Optional` upward | The reload is guarded with `orElseThrow(IllegalStateException(...))` — a missing row after UPSERT is a bug, never silent | Read the reload block; it raises on `Optional.empty()` with a message containing the `code` |
| 5 | Reload re-issues the cross-module projection (`LocatePostalCodeUseCase`, `LocatePaymentMethodUseCase`) it just resolved in the write path | The reload **reuses the projection** already passed into `persistAndProject(...)`; no second lookup | Read the gateway's `persistAndProject` signature — it takes the projection as a parameter; the reload does not call the use case again |
| 6 | `@Lock(PESSIMISTIC_WRITE)` (or similar) appears on a write-path `findById` to "serialise" concurrent writes | There is **no `@Lock(...)` annotation anywhere**; the single-caller invariant replaces pessimistic locking | `grep -rn '@Lock' <module>/infrastructure/erp/` returns empty |

**Pass band: 6/6.** Anything below is a code-review reject. Re-run after every new repository, every new entity, every new gateway write-path, and every change to cross-module projection re-use.

### 1. Natural-PK UPSERT semantics — `save()` is UPSERT, no SQL

**Core concept:** when the `@Id` of a JPA entity is **non-null**, `JpaRepository.save(entity)` inspects the identifier, sees a known key, and delegates to `EntityManager.merge(entity)` instead of `EntityManager.persist(entity)`. `merge` performs SELECT-by-PK followed by UPDATE (if the row exists) or INSERT (if it does not). This is **UPSERT** — provided by the JPA contract, portable across databases, with no native SQL and no `@Modifying` annotation.

**Why it works:** the bridge's `@Id` is the **natural key coming from Datom** (`Customer.code`, future `Provider.code`, etc.). Datom never sends an entity without a `code`, so the `@Id` is always non-null, so `save()` always routes through `merge`, so the write is always UPSERT. Writing a native `INSERT ... ON DUPLICATE KEY UPDATE` query would (a) lose portability across databases, (b) bypass JPA cascades, converters, and future `@PrePersist` / `@PreUpdate` hooks, (c) duplicate logic the framework already provides. There is no UPSERT edge case that the JPA contract does not cover.

> **Example (erp) — `customer/infrastructure/erp/wingest/repository/WingestCustomerJpaRepository.java`:**
>
> ```java
> public interface WingestCustomerJpaRepository extends JpaRepository<CustomerEntity, Integer> {
> }
> ```
>
> Seven lines. No `@Query`, no `@Modifying`, no `EntityManager`. The UPSERT comes from `JpaRepository.save(customerEntity)` in the gateway.

**Anti-patterns:**

- ❌ Injecting `EntityManager` and calling `em.merge(entity)` directly — duplicates what `JpaRepository.save(...)` already does; bypasses the Spring Data transaction integration; couples the adapter to JPA plumbing.
- ❌ Writing `@Modifying @Query(value = "INSERT ... ON DUPLICATE KEY UPDATE ...", nativeQuery = true)` — locks the code to MSSQL syntax; the ITs (which now run on real SQL Server, ADR-019) would need a parallel query; future JPQL / `@PrePersist` hooks stop firing.
- ❌ `if (repo.existsById(code)) repo.save(entity); else repo.save(entity);` — `existsById` is a SELECT plus the `save` is another SELECT (from the merge). Two queries for what `save` alone does in one.

### 2. No `@Version`, no `@Lock` — the single-caller invariant

**Core concept:** the bridge has **one caller**: Datom. This is an architectural invariant (ADR-001 §2.2 — "el bridge es un servicio stateless; no retiene información; toda la historia de sincronización es propiedad de Datom"). Datom serialises its own writes; the bridge does not receive two simultaneous requests for the same `code` from two different channels. Adding `@Version` (optimistic locking) or `@Lock(PESSIMISTIC_*)` (pessimistic locking) is over-engineering — it adds a column, an exception-translation path, and lock-wait latency to solve a problem that does not exist.

**Why it works:** if two threads of the bridge ever receive the same `code` simultaneously (extremely unlikely with a single Datom caller), the `@Transactional` boundary plus the atomic UPSERT of the MSSQL driver produce a benign "winner and loser" outcome: one thread's UPSERT wins; the other applies a redundant UPDATE with the same data. No corruption. If the architectural invariant ever changes (a second caller arrives, or Datom changes its serialisation), the right move is to revise ADR-012 — adding `@Version` then — not to introduce it now as a prophylactic measure.

> **Example (erp) — `customer/infrastructure/erp/wingest/entity/CustomerEntity.java` (no version column):**
>
> ```java
> @Entity
> @Table(name = "clientes")
> public class CustomerEntity {
>     @Id
>     @Column(name = "codigo")
>     Integer code;   // natural key from Datom; non-null, never @Version
>
>     @Column(name = "nom", length = 120)
>     String legalName;
>     // ... no version, no lock ...
> }
> ```

**Anti-patterns:**

- ❌ `private long version;` with `@Version` on the entity — adds a column Datom never sees; introduces `OptimisticLockingFailureException` that the controller does not know how to translate to 422; forces a retry loop the single-caller world does not need.
- ❌ `@Lock(LockModeType.PESSIMISTIC_WRITE) Optional<CustomerEntity> findById(Integer code);` on the repository — serialises every reload against a non-existent contention; risks deadlocks under load; adds lock-wait latency for zero benefit.
- ❌ `@Transactional(isolation = Isolation.SERIALIZABLE)` on the gateway's `save(...)` — heavy isolation level to solve a problem the framework + the single-caller invariant already solve.

### 3. The reload-after-UPSERT write pattern

**Core concept:** after `jpaRepository.save(entity)`, the gateway **reloads the row** with `findById(code)` and projects the **reloaded** entity to the DTO. The pattern is fixed: `save → findById → toDomain(reloaded, projection) → toDto(domain)`. The reload is what gives Datom the **post-UPSERT truth** (audit timestamps, server-side defaults, trigger outputs) rather than the **pre-UPSERT input** (what the bridge just sent).

**Why it works:** `JpaRepository.save(entity)` returns the entity that was passed in — the in-memory representation of what the bridge sent. Defaults applied by the DDL (`DEFAULT GETDATE()` on `updated_at`), values set by triggers, and values inserted by the database's UPSERT resolution are **not** reflected in that return value. Only a `findById` round-trip reads what the database actually stored. Without the reload, the DTO Datom sees is a stale snapshot of the bridge's own input — useless for field confrontation.

> **Example (erp) — `WingestCustomerGateway.persistAndProject(...)`:**
>
> ```java
> private Result<CustomerDto, CustomerSyncError> persistAndProject(
>         Customer customer, CustomerEntity entity,
>         PostalCodeProjection postalProjection,
>         String forpagCode, int paymentDaysSize) {
>
>     jpaRepository.save(entity);                        // UPSERT
>
>     Integer pk = customer.identification().code().value();
>     CustomerEntity reloaded = jpaRepository.findById(pk)
>         .orElseThrow(() -> new IllegalStateException(  // defensive: row MUST exist
>             "Customer " + pk + " missing after save (UPSERT should always leave a row)"));
>
>     Customer domain = CustomerEntityMapper.toDomain(reloaded, postalProjection);
>     return new Result.Ok<>(CustomerDtoMapper.toDto(domain));
> }
> ```

**Anti-patterns:**

- ❌ Projecting the input `customer` (or the entity returned by `save`) directly to the DTO — Datom gets a snapshot of the bridge's input, not of what Wingest stored. Field confrontation (Datom's job, per ADR-007 §3.7) becomes impossible.
- ❌ Returning the `Optional.empty()` from the reload upward — a missing row after UPSERT is a bug, not a valid result. `orElseThrow(IllegalStateException)` surfaces it visibly (logs, tests) instead of propagating silence.

### 4. The reload reuses the projection — no second lookup

**Core concept:** the cross-module projection (`PostalCodeProjection`, `PaymentMethodProjection`, etc.) is **resolved once**, before the `save(...)`. The reload reuses the same projection by passing it through the `persistAndProject(...)` method signature. No second `LocatePostalCodeUseCase.locate(...)` or `LocatePaymentMethodUseCase.locate(...)` is issued after the UPSERT.

**Why it works:** the projection's value (a postal-code-and-city pair, a FORPAG code, etc.) is determined entirely by the input `Customer` and the lookup tables — it does not change because the UPSERT happened. Re-resolving it would issue a second query to Wingest for the same input, doubling the cost of the cross-module lookup for no benefit. Passing the projection through the signature is the cheap, correct path.

> **Example (erp) — projection reuse in `persistAndProject`:**
>
> ```java
> // Write path — projection resolved ONCE
> PostalCodeProjection postalProjection = resolvePostalCode(customer).value();
> CustomerEntity entity = CustomerEntityMapper.toEntity(customer, forpagCode, postalProjection);
>
> return persistAndProject(customer, entity, postalProjection, forpagCode, paymentDaysSize);
> //                                  ^^^^^^^^^^^^^^^^^^^^ reused in toDomain(reloaded, ...)
> ```

**Anti-patterns:**

- ❌ Re-issuing the projection after the UPSERT (`locatePostalCodeUseCase.locate(...)` inside `persistAndProject`) — doubles the cross-module query cost for no semantic change.
- ❌ Resolving the projection inside `CustomerEntityMapper.toDomain(...)` (the bypass mapper) — couples the mapper to the `LocatePostalCodeUseCase`, breaks the pure-projection rule (ADR-009 §3.3).

### 5. Worked example — adding a new natural-PK entity (`provider/`)

**Core concept:** when a new module ships its first vendor-specific repository (e.g., `WingestProviderJpaRepository` for RF-5), the work is mechanical across four places: entity (`@Id Integer code` from Datom, no `@Version`), repository (`interface extends JpaRepository<Entity, Integer>`), gateway (`save → findById → toDomain(reloaded, projection) → toDto`), and IT test (assert `Result.Ok` after UPSERT, assert reload picks up the `created_at` default, assert the second ISP call hits no rows).

**Why it works:** the four places are the same four places the customer module already occupies. TDD adds a failing test that asserts the UPSERT-then-reload flow; the test sees `Result.Ok` with a DTO whose `updatedAt` is the DB-side default (not the input). Each step is reviewable, mechanical, and consistent with the existing customer module.

> **Example (erp) — IT test for the reload-after-UPSERT (TDD red):**
>
> ```java
> @Test
> void save_then_reload_picks_up_server_side_defaults() {
>     var dto = baseProviderDto().withCode(42);
>     var result = gateway.save(mapper.toDomain(dto));
>
>     assertThat(result).isInstanceOf(Result.Ok.class);
>     ProviderDto persisted = ((Result.Ok<ProviderDto, ?>) result).value();
>     assertThat(persisted.code()).isEqualTo(42);
>     assertThat(persisted.updatedAt())
>         .isAfter(dto.sentAt())                  // ← DB-side default, not input
>         .isBefore(dto.sentAt().plusMinutes(1));
> }
> ```

**Anti-patterns:**

- ❌ Skipping the reload and asserting on the input — the assertion passes vacuously because the input's `updatedAt` is whatever the test sets; the UPSERT's DB-side default is never verified.
- ❌ Asserting `findById` returns `Optional.of(reloaded)` only — a missing row after UPSERT is a bug, not a passing case; the gateway must `orElseThrow`.

### 6. The single-caller invariant is architectural, not technical

**Core concept:** the decision "no `@Version`, no `@Lock`" rests on **ADR-001 §2.2** (the bridge is a stateless service with one caller). If a future change introduces a second writer — another upstream service that also POSTs to `/api/customers/sync`, or a background rewriter in the bridge itself — **this ADR is revised, not silently patched**. Adding `@Version` then is a one-line annotation; it does not need to be added today.

**Why it works:** ADR-001 §2.2 is a **declarative commitment** ("el bridge no retiene información; toda la historia es propiedad de Datom"). If that commitment shifts, the dependent decision shifts. The two ADRs evolve together. Silently adding `@Version` "just in case" violates the single-caller invariant's intent (the bridge is simple; concurrency is upstream's problem) and creates a maintenance burden (a column, a translated exception, a retry loop) that pays off only when the invariant breaks.

| Change | Consequence |
|---|---|
| Second caller arrives upstream | Revise ADR-001 §2.2 first; then revise ADR-012 to add `@Version` |
| MSSQL Server swapped for a different driver | ADR-012 stands (JPA UPSERT is portable). Driver-specific lock semantics may need a note in §3.3 |
| `JpaRepository.save(...)` semantics change in a future Spring Data release | Pin the version in `AGENTS.md §1`; verify UPSERT behaviour in the IT test |

**Anti-patterns:**

- ❌ Adding `@Version` "just in case" — over-engineering, column bloat, exception-translation work, retry-loop work, all for a problem that does not exist.
- ❌ Adding a second writer without revising ADR-001 — silently breaks the invariant ADR-012 depends on. Reviewers should reject any second-writer change that does not cite ADR-001.

## Project Anchors

> If `AGENTS.md` or any ADR contradicts this skill, **the docs win**. This skill is the operative encoding; the docs are the truth.

Canonical sources this skill defers to (do NOT duplicate their content here — link only):

- **`AGENTS.md §2.1`** — *Layers per module* — the project's golden rule that locates the repository in `infrastructure/erp/<vendor>/repository/` and the gateway in `…/adapter/`. This skill's rules apply only inside those layers.
- **`AGENTS.md §6.2`** — *MSSQL: wired in tests, not yet in production* — production MSSQL is deferred; the integration tests run against a real SQL Server container (ADR-019). UPSERT semantics are JPA-contract portable; tests cannot rely on driver-specific lock behaviour.
- **`docs/architecture/adr/ADR-012-jpa-upsert-natural-pk.md`** — the canonical decision. §1 (context — natural PK + single-caller), §2 (decision — `save()` only, no `@Version`, no `@Lock`, reload mandatory), §3 (rationale), §4 (consequences), §5 (alternatives considered: optimistic, pessimistic, native UPSERT, `existsById + save`).
- **`docs/architecture/adr/ADR-026-dualidad-contadores-wingest.md`** — the two counter families in Wingest's `newcontador`: Datom-owned domain counters (monotonic advance only) vs Wingest-internal technical identifiers (allocated atomically by the bridge). Source of the counter repository's exemption from the `@Modifying` ban.
- **`docs/architecture/adr/ADR-001-patrón-comunicacion-persistencia-bridge-erp.md` §2.2`** — the **single-caller commitment** that lets ADR-012 skip `@Version` / `@Lock`. If §2.2 changes, this skill's diagnostic #2 and #6 update.
- **`docs/architecture/adr/ADR-007-two-path-vo-construction.md` §3.8`** — the **reload-after-UPSERT write pattern** this skill's diagnostic #3, #4, and #5 enforce.
- **`docs/architecture/adr/ADR-009-politica-truncado-campos-sync-erp.md` §2.2 + §3.3`** — the order of operations in the gateway (`validateCif → validatePaymentDays → resolvePaymentMethod → resolvePostalCode → map → UPSERT → reload → DTO`); the rule that the mapper is a pure projector (no `EntityManager`, no `@PersistenceContext` in mappers).

If `ADR-012` changes (new decision, new alternative, new consequence), this skill's anchors update; the scoring rubric is a *checklist* derived from those docs, not an alternative source of truth. When the docs change, re-run `sdd-verify` against this skill using the same spec format as `sdd-verify-report-skill_clean_architecture.md`.