---
name: clean-architecture
description: >
  Apply Clean Architecture per ADR-002 §5 to any module under com.digalco.erp.*.
  Load when designing a module boundary, picking a layer, auditing dependency
  direction, choosing port vs adapter, or deciding whether a lookup is domain
  logic (domain VO) or external reference data (projection). Trigger phrases:
  module boundary, port, adapter, layer, dependency direction, domain imports
  spring, JPA entity in use case, @Autowired, reference data, reference-data
  projection, external projection, application/projection, payment methods
  lookup, postal-code lookup.
license: Apache-2.0
metadata:
  author: gentle-ai
  version: "1.2"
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

Score each diagnostic 0 (fail) / 1 (warn) / 2 (pass). Pass band: **8/8**.

| # | Diagnostic | Pass criterion | How to verify |
|---|------------|----------------|---------------|
| 1 | `domain/` references any framework (Spring, JPA/Hibernate, Jakarta/Javax Validation, Jackson, Lombok) | None | `grep -rnE 'org\.springframework\|jakarta\.persistence\|jakarta\.validation\|javax\.validation\|com\.fasterxml\.jackson\|org\.hibernate\|lombok\.' <module>/src/main/java/**/domain/` returns empty — **enforced by the build** in `shared`, `customer`, `provider`, `catalog`, `sales` and `purchase` (`DomainFrameworkPurityTest` and the `purchase` guard): the shared scanner `LayerDependencyScanner.domainFrameworkReferences` owns the detection of the seven families |
| 2 | `application/` imports any class from `infrastructure/` | None | `grep -rn 'com.digalco.erp.<m>.infrastructure' <module>/src/main/java/**/application/` returns empty — **enforced by the build** for the production `application` layer of `shared`, `customer` and `provider`: `ApplicationLayerDependencyTest` fails if any of them references an infrastructure package (own module or cross-module). A new module with an `application` layer needs its own guard test. The test layer is out of scope by design: test doubles legitimately import adapters |
| 3 | A framework annotation (`@Entity`, `@Repository`, `@RestController`, `@Component`, `@Service`) appears outside `infrastructure/` | None | `grep -rlnE '@(Entity\|Repository\|RestController\|Component\|Service)\b' <module>/src/main/java/**/domain/ <module>/src/main/java/**/application/` returns empty — the Bean Validation annotations (`@NotNull`, `@NotBlank`, `@Valid`) are **not** part of this diagnostic: the application DTOs carry them legitimately (see §4 and §7) |
| 4 | Use case (`application/usecase/`) returns a JPA entity (annotated `@Entity`) | Returns a domain entity, value object, or DTO from `application/dto/` | Read the use case — its declared return type is from `domain/` or `application/dto/`, never `infrastructure/persistence/jpa/entity/` |
| 5 | `@Autowired` annotation on a field (constructor injection is mandatory) | Constructor injection only — annotation absent | `grep -rn '@Autowired' <module>/src/main/java/` returns empty |
| 6 | Port interface declared in `infrastructure/` instead of `application/ports/` | Port interface in `application/ports/`, implementation in `infrastructure/` | `ls <module>/src/main/java/**/application/ports/` lists the interface; the implementing class lives under `infrastructure/` |
| 7 | `app/` contains business rules (use cases, domain logic) | Only wiring (`@Configuration`, `@Bean`) and HTTP transport (`@RestController`) | `grep -rn '@Service\|@Component' app/src/main/java/` returns only framework wiring — no domain classes referenced from `app/` |
| 8 | Reference-data lookup modelled as a domain value object instead of a projection in `application/projection/` | External reference data (postal codes, payment methods, tax tables, exchange rates) lives as a `record` in `application/projection/` (shared by all ERPs — vendor-agnostic); the port returns `Optional<Projection>` directly; a use case orchestrates any business-level fallback — see §5 | `grep -rln 'postal\|payment\|tax\|currency' <module>/src/main/java/**/domain/valueobjects/` returns empty for reference-data shapes; `ls shared/src/main/java/**/application/projection/` lists the projection records |

**Pass band: 8/8.** Anything below is a code-review reject. Re-run after every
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
- ❌ A use case (`SyncCustomerUseCase`) returning `CustomerJpaEntity`
  instead of the domain `Customer` record. The use case must speak domain
  language, not persistence language.
- ❌ `@Autowired private CustomerRepository repo;` field injection. Constructor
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
what it needs in pure domain terms (`Optional<Customer> findByCode(Code code)`).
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
> import com.digalco.erp.customer.domain.entities.Customer;
> import com.digalco.erp.shared.domain.valueobjects.identity.Code;
> import java.util.Optional;
>
> public interface CustomerRepository {
>     Optional<Customer> findByCode(Code code);
>     Customer save(Customer customer);
> }
> ```
>
> **The adapter in `customer/infrastructure/persistence/jpa/repository/`:**
>
> ```java
> package com.digalco.erp.customer.infrastructure.persistence.jpa.repository;
>
> import com.digalco.erp.customer.application.ports.CustomerRepository;
> import com.digalco.erp.customer.domain.entities.Customer;
> import com.digalco.erp.shared.domain.valueobjects.identity.Code;
> import org.springframework.stereotype.Component;
>
> @Component
> class CustomerJpaRepositoryAdapter implements CustomerRepository {
>     private final SpringDataCustomerRepository springData;
>
>     CustomerJpaRepositoryAdapter(SpringDataCustomerRepository springData) {
>         this.springData = springData;
>     }
>
>     @Override public Optional<Customer> findByCode(Code code) {
>         return springData.findByCode(code.value())
>                          .map(CustomerJpaMapper::toDomain);
>     }
>
>     @Override public Customer save(Customer customer) {
>         var saved = springData.save(CustomerJpaMapper.toJpa(customer));
>         return CustomerJpaMapper.toDomain(saved);
>     }
> }
> ```
>
> The use case `SyncCustomerUseCase` only ever sees `CustomerRepository`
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
| read-only external reference data (postal codes, payment methods, tax tables, exchange rates) | `shared/application/projection/` as a `record`, port returns `Optional<Projection>` — see §5 (and AGENTS.md §2 + ADR-005 + ADR-023) |

**Heuristic:** if the change is a new validation, the only files you touch
are in `application/dto/`. If it is a new business rule, the only files are
in `domain/`. Anything that crosses module boundaries touches the port
(`application/ports/`) and exactly one adapter (`infrastructure/...`).

### 5. The Reference-data projection pattern

**Core concept:** for lookups of **external reference data** that the bridge
does not own — data that lives in the external ERP and is fetched read-only
(e.g. postal codes, payment methods, tax tables, exchange rates) — the
result is modelled as a **projection** in `application/projection/`, not
as a **domain value object** in `domain/valueobjects/`. The port returns the
projection directly (`Optional<...Projection>`); a use case in
`application/usecase/` orchestrates any business-level fallback (cascade,
default-on-empty); the adapter maps JPA / REST / JDBC entities to the
projection via a local mapper.

**Why `application/` and not `infrastructure/`.** A projection is the
**output contract of a capability**, not a persistence artifact: the
application layer of every consuming module has to name it, so it cannot live
in a package that application layers are forbidden to import. Placing it under
`infrastructure/` forced 13 application files across `shared/`, `customer/`
and `provider/` to import an infrastructure package — a violation of
diagnostic #2 that ADR-023 closed. **The rule:** if a type is part of a
capability's public contract, it belongs to `application/`, even when the data
behind it comes from the external ERP.

This is the **partial exception** to §3 ("ports return domain types"): a
reference-data projection is the literal shape of an external row, not a
business rule. ADR-005 formalises the exception and the surrounding
conventions; ADR-023 fixes the layer the projection lives in; this skill
section encodes the operational shape so agents stop rebuilding it from
scratch.

**Why it works:** the external row carries no domain invariants of its own.
Lifting it into `domain/valueobjects/` would (a) force VO factories with
ad-hoc validation that the use case does not own, (b) leak the external
schema into the bridge's domain kernel, (c) make every adapter pay a
mapping tax through a domain record it does not benefit from.

**Decision rubric — is this reference data?**

| Test | If yes → reference-data projection. |
|---|---|
| Does the bridge CREATE the data? | No. |
| Does the bridge MODIFY the data? | No. |
| Does the bridge VALIDATE business rules on it? | No. |
| Does it live in a table maintained by an external system? | Yes. |

All four must be **yes**. If any is **no**, use the domain VO pattern from
§3 above. When in doubt: ask the orchestrator — the default is the strict
domain VO; reference-data projections are the documented exception.

**Anti-pattern to catch early.** Treating a reference-data lookup as domain
logic and creating VOs with factories, invariants, and validation wrappers
is over-engineering. The fix is to model it as a projection in
`application/projection/`. See the "What we got wrong first time" notes
under the `wingest_postal_codes` proposal (T-C0..T-C6, T-C8, T-C9) for the
real history — domain VOs (`PostalCode`, `PostalCodeEntry`) were removed
in T-C9 because they were carrying validation the use case does not own.

**Worked example — `wingest_postal_codes` (commit `c914469`).**

```
shared/
├── application/
│   ├── ports/
│   │   └── ErpPostalCodeGateway.java     // Optional<PostalCodeProjection>
│   ├── projection/
│   │   ├── PaymentMethodProjection.java  // record (paymentMethodCode, description, recalculatePayments)
│   │   └── PostalCodeProjection.java     // record (5 fields from poblacio: postalCode, city, province, country, countryCode)
│   └── usecase/
│       ├── LocatePostalCodeUseCase.java     // Result<PostalCodeProjection, PostalCodeError>
│       └── LocatePostalCodeUseCaseImpl.java // cascade orchestrator (findByFullCode → findByPrefix → findByCountry)
└── infrastructure/
    └── erp/
        ├── mapping/                     // MappingUtils, CountryProjectionResolver
        └── wingest/
            ├── converter/                   // TrimmedStringConverter (char(N) trim)
            ├── paymentmethods/              // forpag lookup (REQ-PML-*)
            │   ├── entity/   (PaymentMethodsEntity)
            │   ├── mapper/   (PaymentMethodsEntityMapper)
            │   └── repository/(PaymentMethodsJpaRepository + WingestPaymentMethodGateway)
            └── postalcodes/                 // poblacio cascading lookup (REQ-PCL-*)
                ├── entity/    (PostalCodesEntity)
                ├── mapper/    (PostalCodesEntityMapper)
                └── repository/(PostalCodesJpaRepository + WingestPostalCodeGateway)
```

Three primitive port methods (`findByFullCode`, `findByPrefix`,
`findByCountry`) let a future SQLpyme adapter implement the same contract
via REST + a post-filter in Java. The cascade lives in the use case, not
the port — adding a fourth step (e.g. `findByCity`) touches only the use
case and the adapter, never the port. The port signature uses domain types
for stable concepts (`Country`) and raw `String` for transient inputs
(postal code typed by the operator); it returns `Optional` directly
because framework failures propagate to the HTTP layer (ADR-005 §"Why
ports do NOT wrap reference-data reads in `Result<T, E>`").

**Cross-module auxiliary lookup** (per ADR-005 §6): payment methods (Formas de
pago) — same pattern, the same four-decision rubric, the same
`SharedConfiguration` wiring shape. It is consumed today by `customer/`
(ADR-028) and by `sales/` (ADR-032), and the resolved projection travels from
the application layer into the persistence layer (ADR-022, ADR-032).

### 6. Business-module to business-module dependency

A business module (`customer/`, `provider/`, `catalog/`, `sales/`,
`purchasing/`) may depend on another business module **only through that
module's public application API**: an interface in the other module's
`application` layer, published as a bean by its `infrastructure/config`
configuration class. It must never import the other module's
`infrastructure` package, and it must never reach into the other module's
domain types.

> The first case is `sales/` → `customer/`: `SyncSalesNoteUseCase` consumes
> `LocateCustomerUseCase` to verify that the customer of a sales note exists
> in the ERP before persisting it (ADR-031). The dependency is declared in
> `sales/pom.xml`; the consumed interface is a stable contract owned by the
> providing module.

> A capability that is consumed by ≥ 2 business modules, or that no business
> module owns, does NOT belong to another business module: it belongs in
> `shared/` under the ADR-005 rule.

### 7. Domain purity and its guard

**Core concept:** the domain layer references **no framework at all**. Not Spring, not
JPA/Hibernate, not Jakarta/Javax Validation, not Jackson, not Lombok. The seven forbidden
families live in one place — `LayerDependencyScanner.DOMAIN_FRAMEWORK_PACKAGES` — and the
build enforces them in every business module (`DomainFrameworkPurityTest`, plus the
`purchase` guard). The application layer keeps a **narrower** vocabulary
(`org.springframework.`, `jakarta.persistence.`): its DTOs carry the Jakarta Bean
Validation annotations by design (§4).

**Why it works:** a rule nobody verifies is a wish. The scanner is comment- and
literal-aware, so a package name mentioned in a comment or in a text is not a violation,
while a regular import, a static import and a fully qualified usage are. The guard fails
loudly when the scanned layer holds no source file, so a mis-scanned path can never pass
silently.

**Anti-patterns (block at code review):**

- ❌ `import jakarta.validation.constraints.NotBlank;` in a domain file — the annotation
  belongs to the application DTO, not to the kernel.
- ❌ `import com.fasterxml.jackson.annotation.JsonProperty;` in a domain file — the
  serialization contract belongs to the transport layer.
- ❌ Copying the detection into a module — `test-support` owns it; a module only calls
  `LayerDependencyScanner.domainFrameworkReferences(Path.of("src/main/java"))`.

## Project Anchors

> If AGENTS.md or any ADR contradicts this skill, **the docs win**. This skill
> is the operative encoding for agents; the docs are the truth.

Canonical sources this skill defers to (do NOT duplicate their content here —
link only):

- **`AGENTS.md §2`** — *Module layout* (the project's golden rule for the three-layer split, what each layer may import) and the pointer to the reference-data projection convention that authorises §5 below.
- **`AGENTS.md §3`** — *Code conventions* (no Lombok, records for DTOs, sealed types for closed hierarchies, explicit SLF4J).
- **`docs/architecture/adr/ADR-002-stack-tecnológico.md` §5** — *Clean Architecture: capas y dependencias* (the architectural justification and the full module dependency graph).
- **`docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md`** — *Cross-ERP lookup adapter convention + reference-data projections* — formal definition of the §5 pattern; review criteria for when a cross-module subtree in `shared/` is justified.
- **`docs/architecture/adr/ADR-023-reference-data-projections-in-application-layer.md`** — *Reference-data projections live in `application/projection/`* — why a projection is a capability's output contract and why it cannot live under `infrastructure/`.
- **`docs/architecture/adr/ADR-031-verificacion-existencia-cliente-antes-de-persistir-albaran.md`** — Business-module dependency rule (`sales` → `customer` public application API) and the customer-existence rule for sales notes.
- **`docs/architecture/adr/ADR-032-verificacion-existencia-forma-pago-antes-de-persistir-albaran.md`** — Payment-method-existence rule for sales notes (422 `payment_method_not_found`) and the rule that the resolved catalogue projection travels from the application layer into the persistence layer instead of being resolved inside the adapter.
- **`docs/requirements/SPEC.md`** — *RF/RNF* (the inputs that drive each use case; the spec from which use cases derive).

If any of the above changes, this skill's anchors update; the scoring rubric
is a *checklist* derived from those docs, not an alternative source of truth.
When the docs change, re-run `sdd-verify` against this skill.