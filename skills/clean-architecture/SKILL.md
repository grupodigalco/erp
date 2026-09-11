---
name: clean-architecture
description: >
  Apply Clean Architecture per ADR-002 §5 to any module under com.digalco.erp.*.
  Load when designing a module boundary, picking a layer, auditing dependency
  direction, or choosing port vs adapter. Trigger phrases: module boundary,
  port, adapter, layer, dependency direction, domain imports spring, JPA
  entity in use case, @Autowired.
license: Apache-2.0
metadata:
  author: gentle-ai
  version: "1.0"
---

# Clean Architecture (erp bridge)

> When to activate: designing or reviewing module boundaries, ports vs adapters, layer placement, or dependency direction in any `com.digalco.erp.*` module.

## Core Principle

In this repo the dependency rule is enforced by **package + Maven module**, not
by annotation. `infrastructure → application → domain` — the outer layer knows
the inner, the inner never knows the outer. `domain/` is pure Java (records
and value objects) with **zero** framework imports. `application/` defines
ports and use cases; it depends only on `domain/`. `infrastructure/` is the
only layer allowed to import Spring, JPA, JDBC, or HTTP frameworks.

## Scoring

Score each diagnostic 0 (fail) / 1 (warn) / 2 (pass). Pass band: **7/7**.

| # | Diagnostic | Pass criterion | How to verify |
|---|------------|----------------|---------------|
| 1 | `domain/` imports `org.springframework.*` or `jakarta.persistence.*` | None | `grep -rn 'org.springframework\|jakarta.persistence' <module>/src/main/java/**/domain/` returns empty |
| 2 | `application/` imports any class from `infrastructure/` | None | `grep -rn 'com.digalco.erp.<m>.infrastructure' <module>/src/main/java/**/application/` returns empty |
| 3 | `@Entity`, `@Repository`, or `@RestController` appears outside `infrastructure/` | None | `grep -rln '@Entity\|@Repository\|@RestController' <module>/src/main/java/**/domain/ <module>/src/main/java/**/application/` returns empty |
| 4 | Use case (`application/usecase/`) returns a JPA entity (annotated `@Entity`) | Returns a domain entity, value object, or DTO from `application/dto/` | Read the use case — its declared return type is from `domain/` or `application/dto/`, never `infrastructure/persistence/jpa/entity/` |
| 5 | `@Autowired` annotation on a field (constructor injection is mandatory) | Constructor injection only — annotation absent | `grep -rn '@Autowired' <module>/src/main/java/` returns empty |
| 6 | Port interface declared in `infrastructure/` instead of `application/ports/` | Port interface in `application/ports/`, implementation in `infrastructure/` | `ls <module>/src/main/java/**/application/ports/` lists the interface; the implementing class lives under `infrastructure/` |
| 7 | `app/` contains business rules (use cases, domain logic) | Only wiring (`@Configuration`, `@Bean`) and HTTP transport (`@RestController`) | `grep -rn '@Service\|@Component' app/src/main/java/` returns only framework wiring — no domain classes referenced from `app/` |

**Pass band: 7/7.** Anything below is a code-review reject. Re-run after every
module change.

### 1. The Three Layers

**Core concept:** every business module (`customer/`, `provider/`, `catalog/`,
`sales/`, `purchasing/`) is split into three sibling Maven submodules —
`domain/`, `application/`, `infrastructure/`. `app/` is the only module that
wires the layers together; it holds no business rules.

**Why it works:** the Maven module split makes the dependency rule a
*compile-time* check — if `domain/pom.xml` ever declares a dependency on
Spring or JPA, `mvn dependency:tree` reveals it on demand, and CI can be wired
to fail the build. Compared to annotation-based layering, this catches the
violation at build time, not at runtime, and is visible to a new contributor
scanning `pom.xml` in two seconds.

> **Example (erp):** `customer/pom.xml` aggregates three children —
> `customer-domain`, `customer-application`, `customer-infrastructure`.
> `customer-domain/pom.xml` declares zero framework dependencies.
> `customer-infrastructure/pom.xml` declares Spring Boot, JPA, and `mssql-jdbc`.
> `app/pom.xml` depends on `customer-infrastructure` and nothing else from
> `customer/`; it wires the beans and mounts the HTTP server.

### 2. The Dependency Rule

**Core concept:** all dependencies point inward
(`infrastructure → application → domain`). The outer layer knows the inner;
the inner never knows the outer. Sideways or backward dependencies are bugs.

**Why it works:** pointing inward means the domain stays pure, so unit tests
run in milliseconds with plain JUnit (no `@SpringBootTest`), and the same
domain kernel can be deployed behind REST today, CLI tomorrow, batch next
week. The JPA persistence, HTTP transport, and Resilience4j circuit breakers
all live in `infrastructure/` and can be swapped without touching a single
use case. Spring's bean lifecycle, transaction management, and JDBC exception
translation are *adapter concerns* — they belong next to the JPA mappings, not
next to the business rules.

> **Example (erp):** `customer/pom.xml` aggregates `customer-domain`,
> `customer-application`, `customer-infrastructure`. The dependency direction is
> declared at the Maven level: `customer-application/pom.xml` declares
> `<dependency>` on `customer-domain` only; `customer-infrastructure/pom.xml`
> declares `<dependency>` on both `customer-application` and `customer-domain`.
> The reverse never happens — `customer-domain/pom.xml` has no `<dependency>`
> on either sibling.

**Anti-patterns (block at code review):**

- ❌ `import org.springframework.stereotype.Service;` in
  `customer/domain/src/main/java/...`.
- ❌ A use case (`SincronizarClienteUseCase`) returning `ClienteJpaEntity`
  instead of the domain `Cliente` record. The use case must speak domain
  language, not persistence language.
- ❌ `@Autowired private ClienteRepository repo;` field injection. Constructor
  injection only — fields stay `private final` and the bean is received via
  the constructor parameter list.
- ❌ A JPA `interface JpaRepository` declared in
  `customer/application/persistence/` instead of a port interface in
  `customer/application/ports/`. The port is the contract; the JPA repository
  is one of its possible adapters.

### 3. Ports and Adapters in this project

**Core concept:** a *port* is an interface in `application/ports/` that names
what a use case needs from the outside world in domain terms. An *adapter* is
the implementation in `infrastructure/` that translates between the port's
domain language and a framework (JPA, HTTP client, JDBC, Resilience4j).
Adapters are swappable; ports are not.

**Why it works:** when the port is declared first, the use case describes
what it needs in pure domain terms (`Optional<Cliente> buscarPorNif(Nif nif)`).
The JPA implementation becomes a *translation* between domain language and
SQL — never a leak. Swapping JPA for an in-memory test double is a single
adapter change; substituting the External ERP JDBC call for a fake is the same
single change. The use case never knows whether persistence is JPA, JDBC, or
a hashmap.

> **Example (erp) — the port in `customer/application/ports/`:**
>
> ```java
> package com.digalco.erp.customer.application.ports;
>
> import com.digalco.erp.customer.domain.entities.Cliente;
> import com.digalco.erp.customer.domain.valueobjects.Nif;
> import java.util.Optional;
>
> public interface ClienteRepository {
>     Optional<Cliente> buscarPorNif(Nif nif);
>     Cliente guardar(Cliente cliente);
> }
> ```
>
> **The adapter in `customer/infrastructure/persistence/jpa/repository/`:**
>
> ```java
> package com.digalco.erp.customer.infrastructure.persistence.jpa.repository;
>
> import com.digalco.erp.customer.application.ports.ClienteRepository;
> import com.digalco.erp.customer.domain.entities.Cliente;
> import com.digalco.erp.customer.domain.valueobjects.Nif;
> import org.springframework.stereotype.Component;
>
> @Component
> class ClienteJpaRepositoryAdapter implements ClienteRepository {
>     private final SpringDataClienteRepository springData;
>
>     ClienteJpaRepositoryAdapter(SpringDataClienteRepository springData) {
>         this.springData = springData;
>     }
>
>     @Override public Optional<Cliente> buscarPorNif(Nif nif) {
>         return springData.findByNif(nif.valor())
>                          .map(ClienteJpaMapper::toDomain);
>     }
>
>     @Override public Cliente guardar(Cliente cliente) {
>         var saved = springData.save(ClienteJpaMapper.toJpa(cliente));
>         return ClienteJpaMapper.toDomain(saved);
>     }
> }
> ```
>
> The use case `SincronizarClienteUseCase` only ever sees `ClienteRepository`
> — the JPA adapter is injected at wiring time by `app/`.

### 4. Where new code belongs

A small decision table. Start at the innermost layer the change touches and
work outward. If your change only needs the inner layer, leave the outer
layers alone.

| If you want to...                                | Put it in...                                                            |
|-------------------------------------------------|-------------------------------------------------------------------------|
| validate an inbound HTTP request                | `customer/application/dto/` as a `record` with Jakarta Bean Validation annotations (`@NotNull`, `@Pattern`, `@Email`, …) |
| express a business rule (invariant, calculation, state transition) | `customer/domain/` as a record method, value object, or domain service |
| talk to JPA / Hibernate                          | `customer/infrastructure/persistence/jpa/` — entity, Spring Data interface, mapper (port in `application/ports/`) |
| talk to the External ERP via JDBC                | `customer/infrastructure/persistence/jdbc/` — port in `application/ports/`, adapter here |
| call another REST service                        | `customer/infrastructure/http/client/` — port in `application/ports/`, adapter here, wrap in Resilience4j |
| expose an HTTP endpoint                          | `customer/infrastructure/http/controller/` with `@Tag`, `@Operation`, `@ApiResponse` (see AGENTS.md §4) |
| wire beans across modules                        | `app/` as a `@Configuration` class with `@Bean` methods                  |

**Heuristic:** if the change is a new validation, the only files you touch
are in `application/dto/`. If it is a new business rule, the only files are
in `domain/`. Anything that crosses module boundaries touches the port
(`application/ports/`) and exactly one adapter (`infrastructure/...`).

## Project Anchors

> If AGENTS.md or any ADR contradicts this skill, **the docs win**. This skill
> is the operative encoding for agents; the docs are the truth.

Canonical sources this skill defers to (do NOT duplicate their content here —
link only):

- **`AGENTS.md §2.1`** — *Layers per module* (the project's golden rule for the three-layer split, what each layer may import).
- **`AGENTS.md §3`** — *Code conventions* (no Lombok, records for DTOs, sealed types for closed hierarchies, explicit SLF4J).
- **`docs/architecture/adr/ADR-002-stack-tecnológico.md` §5** — *Clean Architecture: capas y dependencias* (the architectural justification and the full module dependency graph).
- **`docs/requirements/SPEC.md`** — *RF/RNF* (the inputs that drive each use case; the spec from which use cases derive).

If any of the above changes, this skill's anchors update; the scoring rubric
is a *checklist* derived from those docs, not an alternative source of truth.
When the docs change, re-run `sdd-verify` against this skill.