---
name: tdd-strict
description: >
  Apply strict Test-Driven Development per AGENTS.md §5 to any non-trivial
  implementation change. Load when writing a new use case, port, adapter,
  value object, controller, or service method that has behavior to verify;
  when adding a test; when reviewing or refactoring tests; or when the
  orchestrator asks for TDD discipline on a feature or bug fix. Trigger
  phrases: tdd, test first, test-driven, red green refactor, red test,
  failing test, write a test, behavior test, unit test, integration test,
  Testcontainers, mock external, no mock on SUT, mockito.
license: Apache-2.0
metadata:
  author: gentle-ai
  version: "1.0"
---

# Strict TDD (erp bridge)

> When to activate: any change that introduces behavior (production code), any change to a test, or any review where TDD discipline is in question. Mandatory for all non-trivial work in this repo.

## Core Principle

**Test first. Red. Green. Refactor.** No production code is written without a failing test that demands it. The cycle is not "I'll write everything and test later" — it is "the test fails because the feature doesn't, then the test passes because the feature exists". The discipline produces a regression net, executable documentation, and forces every behavior to have a name.

## Scoring

Score each diagnostic 0 (fail) / 1 (warn) / 2 (pass). Pass band: **7/7**.

| # | Diagnostic | Pass criterion | How to verify |
|---|------------|----------------|---------------|
| 1 | Production change committed without a failing test added in the same commit (or its predecessor) | A new test exists, fails without the production change, passes with it | `git log --stat -1` — every non-doc/prod-only file has a sibling test file modified/added |
| 2 | Test method named after the implementation method (`create_returns_ok`, `create_raises`) | Named after the **behavior** — "create_with_duplicate_nif_returns_conflict" not "create_test" | `grep -rEn '@Test\s+void [a-z_]+\(\)' <module>/src/test/java/**/` — every method has a behavior-shaped name |
| 3 | Test covering only the happy path with no error branch | Happy path + at least one relevant error case per behavior | Read each test file — for every `void happyCase_*` there is at least one `void *_returns_*error*` or `void *_fails_when_*` |
| 4 | Mock of the system under test or of its own value objects | Mocks only for external dependencies (JDBC client, REST clients, Spring beans outside the test scope) | `grep -rn 'mock(' <module>/src/test/java/**/` — every mock target is from a port (Erp*Gateway, JpaRepository, etc.) or a framework client, never the SUT class itself |
| 5 | Test that boots Spring (`@SpringBootTest`) where a plain unit test would suffice | Unit tests stay free of Spring context | `grep -rn '@SpringBootTest' <module>/src/test/java/**/` — used only for cross-layer wiring (e.g. `app/` smoke); use case / port / adapter tests are plain JUnit |
| 6 | Integration test not clearly separated from unit test, no Testcontainers marker | Integration tests end with `IT` suffix and use Testcontainers — either the Singleton pattern (`extends AbstractMssqlIT`, ADR-019) or the classic `@Container` / `@Testcontainers`; unit tests end with `Test`; Maven failsafe runs `*IT` only on `./mvnw verify` | File naming convention + `grep -rn 'extends AbstractMssqlIT\|@Container\|@Testcontainers' <module>/src/test/java/**/` |
| 7 | Cycle **red → green → refactor** skipped (e.g., commit history shows green tests added after green production code) | Commit history shows test-first ordering or the test failed before the feature landed | `git log --oneline -10 --stat` — tests added/updated **before** production code in the diff stack |

**Pass band: 7/7.** Anything below is a code-review reject. Re-run after every feature change.

### 1. The red → green → refactor cycle

**Core concept:** three phases, strictly in this order:

1. **Red** — write a failing test that demands a behavior the production code does not yet implement. Run it. Confirm it fails **for the right reason** (assertion failure, not a compile error or a missing fixture).
2. **Green** — write the smallest production code that makes the test pass. No more. Resist the temptation to refactor or add features.
4. **Refactor** — now that the test is green, clean up the production code (rename, extract, dedupe) **while keeping the test green**. The test is your safety net.

**Why it works:** the red phase proves the test has bite — a green test that was never red is suspicious by definition; it might be testing nothing. The green phase keeps scope minimal — you never write code you don't need. The refactor phase keeps the codebase clean — without it, every TDD cycle accumulates fresh smell.

**Example (erp) — adding a new validation in the customer sync:**

```java
// Phase 1 — RED: write a failing test
@Test
void cif_exceeding_wingest_limit_fails_with_422() {
    var dto = baseCustomerDto().withCif("A".repeat(200)); // >20
    var result = useCase.sincronizar(dto);
    assertThat(result).isInstanceOf(Error.class);
    assertThat(((Error<?, ?>) result).cause()).isInstanceOf(CifExcedeLimite.class);
}
// Run: test fails with NoSuchMethodError / "expected Error, got Ok"

// Phase 2 — GREEN: add the check in the use case (or adapter, per truncation-policy skill)
class SincronizarClienteUseCaseImpl {
    public Result<ClienteDto, ErrorSincronizacion> sincronizar(SincronizarClienteRequest req) {
        if (req.cif().length() > CIF_MAX) return new Error<>(new CifExcedeLimite(CIF_MAX, req.cif().length()));
        // ...
    }
}
// Run: test passes

// Phase 3 — REFACTOR: extract the check, give it a name, dedupe
class CifLengthGuard {
    static Optional<ErrorSincronizacion> check(String cif) {
        return cif.length() > CIF_MAX ? Optional.of(new CifExcedeLimite(CIF_MAX, cif.length())) : Optional.empty();
    }
}
// Run: test still green. Production code cleaner.
```

**Anti-patterns (block at code review):**

- ❌ Committing production code without a failing test in the same commit stack — the test was never red, so it may test nothing.
- ❌ Writing all the tests at the end of the feature ("I'll add them later") — defeats the purpose; you don't know which behaviors you actually implemented.
- ❌ Skipping the refactor phase — every cycle leaves the code uglier; the smell compounds.
- ❌ Writing the test, watching it pass, then claiming TDD — if it never went red, the test is decoration.

### 2. One test per behavior, named for the behavior

**Core concept:** a test method's name should read like a sentence about behavior, not a mirror of the production method. "create_with_duplicate_nif_returns_conflict" beats "create_test_3" beats "create_returns_ok". The name is the documentation.

**Why it works:** when a test fails in CI, the name is the only signal the operator has. A behavior-shaped name tells them what broke without reading source. A counter or `ok`/`fail` suffix tells them nothing.

**Example (erp):**

| ✅ Behavior-shaped | ❌ Method-shaped |
|---|---|
| `vat_without_country_prefix_rejected_with_422` | `validate_test_1` |
| `locate_postal_code_with_full_code_returns_city` | `findByCode_ok` |
| `sync_with_existing_nif_updates_legal_name` | `sync_test` |
| `gateway_save_returns_error_when_erp_503` | `save_test_2` |

**Anti-pattern:**

- ❌ `void testCreate()`, `void test1()`, `void shouldWork()` — names that carry no signal.

### 3. Coverage: happy path + at least one error branch

**Core concept:** every behavior has at least two tests — one for the happy path (the operation succeeds) and one for the most likely failure mode (the operation fails in the documented way). The error branch is not optional.

**Why it works:** the happy path alone tells you "the operation runs". The error branch tells you "the operation fails gracefully". A bridge that synchronizes 99% of customers and crashes silently on the 1% is a worse bridge than one that fails loudly and visibly. The error tests are the loud-failure contract.

**Example (erp):**

For `LocatePostalCodeUseCase`, the spec lists four scenarios (REQ-PCL-1..4). The implementation needs at minimum:

- `locate_by_full_code_returns_postal_code_projection` (happy path)
- `locate_by_unknown_code_returns_empty_optional` (NotFound)
- `locate_by_country_only_returns_first_projection_or_empty` (cascade step)
- `locate_after_country_fallback_returns_first_match` (cascade composition)

Skipping the cascade tests makes the use case pass without proving it actually cascades.

**Anti-pattern:**

- ❌ A test class with only `happyCase_*` methods and no `*error*` / `*fail*` / `*invalid*` siblings.

### 4. Mocks only for external dependencies

**Core concept:** the system under test (SUT) and its own value objects are never mocked. Mocks are reserved for **external dependencies** — ports (Erp*Gateway, JpaRepository), HTTP clients, framework beans outside the test's scope. A `CustomerAddress`, `Cif`, `Email` are constructed with real factories and real validation.

**Why it works:** mocking the SUT makes the test prove nothing (you mock the call you expected, then verify you called it). Mocking value objects disconnects the test from the production invariants — you end up with a test that passes even when the VO would reject the same input in production. Real VOs expose invariant violations early.

**Example (erp) — use case test:**

```java
// ✅ Ports mocked (external), VOs real (internal)
class SincronizarClienteUseCaseImplTest {
    private final ErpCustomerGateway erp = mock(ErpCustomerGateway.class); // external
    private final SincronizarClienteUseCaseImpl useCase = new SincronizarClienteUseCaseImpl(erp);

    @Test
    void cif_exceeding_limit_fails() {
        var dto = new SincronizarClienteRequest(
            new CustomerIdentification(new Country("ES"), new VatNumber("A".repeat(200)), ...),
            ... // real VO with real validation
        );
        assertThat(useCase.sincronizar(dto)).isInstanceOf(Error.class);
    }
}

// ❌ VOs mocked (breaks invariants)
class BadTest {
    @Test
    void void_does_something() {
        var dto = mock(SincronizarClienteRequest.class); // SUT input mocked
        when(dto.cif()).thenReturn("A".repeat(200));
        // Now the test is decoupled from real validation; a real Cif VO would have rejected this earlier.
    }
}
```

**Anti-pattern:**

- ❌ `mock(MyClassUnderTest.class)` — the test proves the test was written, not that the SUT works.
- ❌ `mock(SomeVo.class).thenReturn(realVo)` — the mock layer is doing nothing; just construct the VO.

### 5. Test layering — unit / integration / IT with Testcontainers

**Core concept:** three layers, three runners:

- **Unit** — no Spring, no Testcontainers. Plain JUnit 5 + Mockito + AssertJ. Tests `domain/`, `application/usecase/`, mappers. Run by `mvnw test`.
- **Slice / Light integration** — `@DataJpaTest`, `@WebMvcTest`. A single layer with minimum Spring auto-config. Tests adapters. Run by `mvnw test`.
- **Full integration (IT)** — Testcontainers against a **real SQL Server** (the Wingest engine), not an in-memory emulation. Cross-layer wiring. Run only by `mvnw verify` (failsafe plugin) — **requires Docker**.

**Integration test pattern (ADR-019 + ADR-020):** the ITs of `shared/`, `provider/` and
`customer/` are `@DataJpaTest` slices that extend `AbstractMssqlIT` (module
`test-support/`). That base class owns the `@DynamicPropertySource` that
publishes the container URL and credentials, so the IT itself carries no
Testcontainers boilerplate. The container is started **statically** (Singleton)
— **one container for the whole Maven reactor**, shared by every `*IT` of every
module — not through the JUnit extension model, so **`@Container` /
`@Testcontainers` are not used**. The container is *reusable* (the root POM
enables Testcontainers reuse), so it survives between builds; data isolation
comes from **one database per module** (`erp_bridge_it_shared`,
`erp_bridge_it_provider`, `erp_bridge_it_customer`), recreated at each module
startup. `mvnw verify` runs the `*IT` through failsafe; `mvnw test`
does not.

**Naming convention:** unit tests end with `Test`; integration tests end with `IT`. Maven failsafe runs `*IT` patterns only during `verify`.

**Why it works:** the unit layer stays fast (no Spring context, milliseconds per test). The slice layer catches adapter / JPA / MVC regressions in seconds. The full IT layer catches wiring + cross-module regressions in minutes — but only when needed (CI gate, not every loop). The naming split is what tells the runner which is which.

**Example (erp) — file naming:**

| File | Type | Runner |
|---|---|---|
| `domain/valueobjects/CifTest.java` | Unit | `mvnw test` |
| `application/usecase/SincronizarClienteUseCaseImplTest.java` | Unit | `mvnw test` |
| `infrastructure/persistence/jpa/WingestCustomerGatewayIT.java` | Full IT | `mvnw verify` |

**Anti-pattern:**

- ❌ Naming an IT test `WingestCustomerGatewayTest.java` — surefire runs it on every `mvnw test`, slow, no Testcontainers marker.
- ❌ Booting `@SpringBootTest` for a use case test — Spring is not needed; the test runs in milliseconds without it.

### 6. Commands

```bash
./mvnw test                    # unit + slice only, fast
./mvnw -pl <module> test       # unit + slice for one module
./mvnw verify                  # unit + slice + IT (Testcontainers — requires Docker)
./mvnw -pl <module> verify     # full chain for one module
```

**Why it works:** the test layer you run matches the layer you're working on. Loop with `mvnw test`; gate with `mvnw verify`. The IT layer is too slow to run on every save — keep it for CI and the closing-of-feature gate.

**Anti-pattern:**

- ❌ `./mvnw verify` on every save during development — wastes minutes waiting for the Testcontainers layer to spin up SQL Server when no integration issue exists.
- ❌ Closing a feature without `./mvnw -pl <module> verify` — the IT layer is the only gate that catches Testcontainers / wiring regressions.

## Project Anchors

> If `AGENTS.md` or any ADR contradicts this skill, **the docs win**. This skill is the operative encoding; the docs are the truth.

Canonical sources this skill defers to (do NOT duplicate their content here — link only):

- **`AGENTS.md §5`** — *Testing — Strict TDD (ACTIVE)* — the project's mandatory TDD rule (test first, one test per behavior, red → green → refactor, mocks only for external dependencies); the source from which this content was extracted.
- **`AGENTS.md §9`** — *How to work in this repo* — workflow for feature work (TDD steps 1–3 in §9's small-change path).
- **`docs/architecture/adr/ADR-002-stack-tecnológico.md` §7** — *Estrategia de Testing* — the testing stack and conventions (JUnit 5, Mockito, AssertJ, Testcontainers) and the unit/slice/integration layering.
- **`docs/architecture/adr/ADR-002-stack-tecnológico.md` §6** — *Convenciones de Código* — naming rules that affect tests (`*UseCase`/`*UseCaseImpl`, `*Test`/`*IT`).
- **`docs/architecture/adr/ADR-019-testcontainers-mssql-singleton.md`** — *Tests de integración contra SQL Server real con Testcontainers (Singleton)* — the integration-test environment: real SQL Server engine, the Singleton container pattern, the `test-support/` module, and the `extends AbstractMssqlIT` base class that diagnostic #6 and §5 above refer to.
- **`docs/architecture/adr/ADR-020-contenedor-mssql-unico-bd-por-modulo.md`** — *Un único contenedor MSSQL para todo el reactor, con base de datos por módulo* — the container granularity (one per reactor, reusable between builds) and the per-module database that keeps `shared`, `provider` and `customer` data-isolated.

If `AGENTS.md §5` changes (new rule, new layer, new naming convention), this skill's anchors update; the scoring rubric is a *checklist* derived from the canonical docs, not an alternative source of truth. When the docs change, re-run `sdd-verify` against this skill using the same spec format as `sdd-verify-report-skill_clean_architecture.md`.