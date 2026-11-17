---
name: erp-gateway-naming
description: >
  Apply the `Erp<Capability>Gateway` (port) and `<Vendor><Capability>Gateway`
  (adapter) naming convention from ADR-008 to every ERP integration point in
  the bridge. Load when creating a new port or adapter for an external ERP,
  renaming or auditing an existing port or adapter, picking between `Gateway`
  / `Repository` / `Query` suffixes, setting the `@ConditionalOnProperty`
  selector for an adapter, or reviewing imports that reference `*Repository`
  or `*Query` against the external ERP. Trigger phrases: naming convention,
  gateway, port, adapter, Erp*Gateway, Wingest*Gateway, Sqlpyme*Gateway,
  vendor, @ConditionalOnProperty, erp.adapter, rename gateway,
  ExternalCustomerRepository, ExternalPostalCodeQuery, Repository suffix on port.
license: Apache-2.0
metadata:
  author: gentle-ai
  version: "1.0"
---

# ERP Gateway Naming (erp bridge)

> When to activate: creating, renaming, or reviewing a port or adapter for an external ERP integration; choosing a class suffix for an ERP integration point; auditing imports or `@ConditionalOnProperty` selectors that mention `External*Repository`, `External*Query`, `Wingest*Repository`, or `Wingest*Query`.

## Core Principle

In this repo a port to an external ERP is named **`Erp<Capability>Gateway`** and its implementation is named **`\<Vendor\><Capability>Gateway`**. The `Gateway` suffix is mandatory — `Repository` and `Query` are forbidden, because they conflate ERP integration with DDD persistence and with read-only lookups. The `<Capability>` is the **domain concept** (`Customer`, `PostalCode`, `PaymentMethod`), never the technical role. The vendor name lives **only** in the adapter.

## Scoring

Score each diagnostic 0 (fail) / 1 (warn) / 2 (pass). Pass band: **6/6**.

| # | Diagnostic | Pass criterion | How to verify |
|---|------------|----------------|---------------|
| 1 | Port for an ERP integration named `*Repository`, `*Query`, `*Adapter`, or `*Port` | Suffix is `Gateway`; class name is `Erp<Capability>Gateway` | `grep -rEn 'interface.*(Repository|Query|Adapter|Port)\b' */src/main/java/**/application/ports/` returns empty for ERP-against-external ports |
| 2 | Vendor name (`Wingest`, `Sqlpyme`) appears in a port name | Port names contain `Erp`, never a vendor token | `grep -rEn 'Wingest\|Sqlpyme' */src/main/java/**/application/ports/` returns empty |
| 3 | `<Capability>` in a port or adapter name is a technical role (`Query`, `Repository`, `Adapter`, `Service`) | `<Capability>` is a domain concept (`Customer`, `PostalCode`, `PaymentMethod`) | Read the class name; capability equals the bounded domain noun |
| 4 | Adapter **that accesses the external ERP tables** lacks `@ConditionalOnProperty(name = "erp.adapter", havingValue = "...")` | Annotation present, value is the vendor key (`wingest` / `sqlpyme`). There is no delegating adapter layer any more: a module consumes another module through the owner's public application API — directly, or through a resolver in the consumer's own application layer (see §2.1, ADR-068) | `grep -rn '@ConditionalOnProperty(name = "erp.adapter"' customer/src/main/java provider/src/main/java shared/src/main/java` — every ERP adapter binds to the global `erp.adapter` |
| 5 | A per-module selector form (`erp.<module>.adapter`, `erp.<capability>.adapter`) survives | The **only** ERP selector in the repo is the global `erp.adapter` (ADR-018) | `grep -rnE '"erp\.[A-Za-z][A-Za-z0-9]*\.adapter' customer/src provider/src shared/src app/src` returns empty **and** `grep -rnE '^[[:space:]]{4,}adapter:' app/src/main/resources/*.yml customer/src/test/resources/application-test.yml provider/src/test/resources/application-test.yml shared/src/test/resources/application-test.yml` returns empty (no nested per-module `adapter:` block) |
| 6 | Stale reference to a renamed name (`ExternalCustomerRepository`, `ExternalPostalCodeQuery`, `WingestPostCodeQueryAdapter`, `WingestPaymentMethodQueryAdapter`) | All references to the old names have been removed | `grep -rEn 'ExternalCustomerRepository\|ExternalPostalCodeQuery\|ExternalPaymentMethodQuery\|WingestPostCodeQueryAdapter\|WingestPaymentMethodQueryAdapter' */src` returns empty |

**Pass band: 6/6.** Anything below is a code-review reject. Re-run after every port or adapter change.

### 1. Port naming — `Erp<Capability>Gateway`

**Core concept:** every port in `*/application/ports/` that talks to an external ERP is named `Erp<Capability>Gateway`. The `Erp` prefix is short for "External ERP" and replaces the older `External` prefix; the `Gateway` suffix is the hexagonal standard for "door to an external system" (Alistair Cockburn, Vaughn Vernon).

**Why it works:** the port name is the **contract** the use case sees. `ErpCustomerGateway.findByCode(Code)` tells the reader exactly what the bridge does — it queries the external ERP for a customer identified by its code. The vendor is invisible from the port name; the use case never imports `Wingest` or `Sqlpyme`. Swapping vendors is a single adapter change; no use case changes.

> **Example (erp) — `customer/application/ports/ErpCustomerGateway.java`:**
>
> ```java
> package com.digalco.erp.customer.application.ports;
>
> import com.digalco.erp.customer.domain.entities.Customer;
> import com.digalco.erp.shared.domain.valueobjects.identity.Code;
> import java.util.Optional;
>
> public interface ErpCustomerGateway {
>     Optional<Customer> findByCode(Code code);
>     Customer save(Customer customer);
> }
> ```

**Anti-patterns (block at code review):**

- ❌ `interface CustomerRepository { ... }` — `Repository` lies about the role; this port talks to an external ERP, not to a DDD aggregate store.
- ❌ `interface ExternalCustomerRepository { ... }` — the `External` prefix is dead weight: the package `infrastructure/external/` already conveys it.
- ❌ `interface CustomerQuery { ... }` — `Query` is a verb masquerading as a noun; ports name concepts, not actions.

### 2. Adapter naming — `<Vendor><Capability>Gateway`

**Core concept:** every adapter in `*/infrastructure/external/<vendor>/<capability>/` is named `<Vendor><Capability>Gateway`. The vendor prefix (`Wingest`, `Sqlpyme`) is **part of the adapter name** and never appears in a port. An adapter that delegates in the public application API of another module is not an adapter at all: that capability is consumed through the owner's use case (§2.1).

**Why it works:** the vendor prefix on the adapter makes the dependency obvious at the class declaration. `WingestCustomerGateway implements ErpCustomerGateway` reads as a complete sentence — a Wingest implementation of the ERP customer port. When the second vendor ships (`SqlpymeCustomerGateway implements ErpCustomerGateway`), the symmetry makes the choice obvious to a code reviewer; only one is wired per environment via `@ConditionalOnProperty`.

> **Example (erp) — `customer/infrastructure/external/wingest/customer/gateway/WingestCustomerGateway.java`:**
>
> ```java
> @Component
> @ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
> class WingestCustomerGateway implements ErpCustomerGateway {
>     private final CustomerJpaRepository jpa;
>
>     WingestCustomerGateway(CustomerJpaRepository jpa) {
>         this.jpa = jpa;
>     }
>
>     @Override
>     public Optional<Customer> findByCode(Code code) {
>         return jpa.findByCode(code.value()).map(CustomerEntityDomainMapper::toDomain);
>     }
>     // ...
> }
> ```

**Anti-patterns:**

- ❌ `class CustomerGateway implements ErpCustomerGateway` — no vendor; the adapter claims to be vendor-agnostic, which contradicts the whole pattern.
- ❌ `class WingestCustomerAdapter implements ErpCustomerGateway` — `Adapter` suffix is forbidden (same reason as `Repository`).
- ❌ `class WingestCustomerRepository implements ErpCustomerRepository` — two violations: `Repository` on the port AND on the adapter.

### 2.1 The canonical way — the owner's public application API, no adapter of your own

**Core concept:** a module that needs a capability owned by another module consumes the **public application API** of that owner: the owner's use case, called directly (`LocateProviderUseCase`, `LocateProductUseCase`, `LocatePaymentMethodUseCase`) or through a **resolver in the consumer's own application layer** (`SalesNotePaymentMethodResolver`, `PurchaseNotePaymentMethodResolver`). There is no port of your own and no adapter of your own in between: the delegation layer was removed (ADR-068) and it is not coming back.

**Why it works:** the vendor prefix on the adapter is a promise about the code behind the class, and a delegating adapter breaks that promise: it talks to **no** vendor, so the vendor prefix would be a lie the compiler cannot catch and that the next reader would believe. Worse, the facade costs a port, an adapter and a test triple per capability, duplicating logic that already lives in the owner — `PaymentMethodReferenceGateway` was `SalesNotePaymentMethodResolver` written twice. Calling the owner's use case directly removes the duplication and the illusion of a second integration point that the vendor selector never selected.

**The consequence that matters:** the reference capability exists **whatever the active vendor is**. The owner publishes its own adapter behind the vendor selector; the consumer only sees the owner's public API, so a vendor switch changes the owner, never the consumer's contract. The resolver lives in the consumer's application layer and is published by an **unconditional** configuration, so no vendor switch can make a capability disappear from the Spring context. See [ADR-068](../../../docs/architecture/adr/ADR-068-consumo-directo-de-la-api-publica-de-aplicacion.md) for the decision; [ADR-048](../../../docs/architecture/adr/ADR-048-desacoplar-adaptadores-referencia-compra-del-selector-vendor.md) is the historical record of the delegating adapters it retired.

**Anti-patterns:**

- ❌ A port of your own (`ErpPurchaseProviderReferenceGateway`) over a public API of another module — a facade that adds a name and nothing else.
- ❌ An adapter that delegates in `LocateProviderUseCase` and carries a vendor prefix (`WingestProviderReferenceGateway`) — a vendor on an adapter that never talks to that vendor.
- ❌ `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")` on something that delegates — the selector selects the **owner module's** adapter, not the consumer's.
- ❌ A delegating adapter under `infrastructure/erp/<vendor>/` — the package path must agree with the class name: no vendor, no vendor directory.

### 3. `<Capability>` is the domain concept, not the technical role

**Core concept:** the `<Capability>` slot holds a **domain noun** — `Customer`, `PostalCode`, `PaymentMethod`, `Provider`, `Product`. It never holds a technical role like `Query`, `Repository`, `Adapter`, `Service`, `Dao`, `Helper`.

**Why it works:** the class name is documentation. `ErpPostalCodeGateway` tells you the port deals with postal codes as a domain concept. `ErpPostalCodeQuery` reads as "the action of querying postal codes" — a verb dressed up as a noun, with no hint at the conceptual scope. The capability is also the package name on disk (`<module>/infrastructure/external/<vendor>/<capability>/`); a technical role like `Query` would force `query/` packages.

| ✅ Correct capability | ❌ Forbidden capability | Why |
|---|---|---|
| `ErpCustomerGateway` | `ErpCustomerRepository` | Suffix lies about the role (persistence vs. external integration) |
| `ErpPostalCodeGateway` | `ErpPostalCodeQuery` | "Query" is an action, not a concept |
| `ErpPaymentMethodGateway` | `ErpPaymentMethodAdapter` | `Adapter` is the *generic* role of every port impl; using it adds no signal |

**Anti-patterns:**

- ❌ Picking the capability from the use-case verb (`Find`, `Sync`, `Export`) — the capability names the noun the operation is performed **on**, not the operation.

### 4. Package paths and the global `erp.adapter` selector

**Core concept:** adapters live under `infrastructure/external/<vendor>/<capability>/`. The folder name `repository/` may persist on disk (see ADR-008 §6.1) but the **class name** is what matters — class names drive imports, mocks, and code review. The Spring selector that picks the vendor at startup is `@ConditionalOnProperty(name = "erp.adapter", havingValue = "<vendor>")`. The property is the **single global** `erp.adapter`: one key for every module and every capability (ADR-018). There is no per-module selector, and `shared/` has none either — it is a container of capabilities, not a business module.

**Why it works:** the `erp.adapter` key is one property for the whole deployment; changing it changes the active vendor everywhere without code changes. `app/src/main/resources/application.yml` declares the active vendor once; per-environment overrides (`application-prod.yml`, etc.) flip it without touching Java. Because there is exactly one key, the "half Wingest, half SQLpyme" state is not representable — the model of ADR-004 §1 ("only one ERP active per deployment") is enforced by configuration instead of by convention.

> **Example (erp) — `app/src/main/resources/application.yml`:**
>
> ```yaml
> erp:
>   adapter: wingest   # or "sqlpyme"
> ```

**Anti-patterns:**

- ❌ `erp.<module>.adapter: wingest` — per-module selector forms are **forbidden** (ADR-018). Any `erp.<module>.adapter` or `erp.<capability>.adapter` key is rejected in code review: they are the form ADR-018 replaced.
- ❌ `erp.customer.external.adapter: wingest` — the legacy form with the redundant `external` segment (dropped by ADR-008 §2.3). Reject in code review.
- ❌ `@ConditionalOnBean(WingestCustomerGateway.class)` — the selector should bind to a property, not to a class; class-based selection makes tests brittle and removes the per-env override path.

### 5. Cross-module substitution (`shared/`)

**Core concept:** the same convention applies in `shared/` for cross-ERP lookups consumed by ≥ 2 business modules (postal codes, payment methods — see ADR-005). The ports live in `shared/application/ports/`, the adapters in `shared/infrastructure/external/wingest/<capability>/repository/`. The folder name may still be `repository/` for migration cost reasons (ADR-008 §6.1); the **class** is what readers see.

**Why it works:** the `shared/` package ships the same hexagonal shape as a business module — the cross-module distinction is the package, not the naming. A future `SqlpymePostalCodeGateway` can implement `ErpPostalCodeGateway` from `shared/application/ports/` the same way `WingestPostalCodeGateway` does, without use case changes.

| Old name | New name |
|---|---|
| `ExternalPostalCodeQuery` | `ErpPostalCodeGateway` |
| `ExternalPaymentMethodQuery` | `ErpPaymentMethodGateway` |
| `WingestPostCodeQueryAdapter` | `WingestPostalCodeGateway` |
| `WingestPaymentMethodQueryAdapter` | `WingestPaymentMethodGateway` |

**Anti-patterns:**

- ❌ Naming a new cross-module lookup `External*Query` — the renamed convention is `Erp*Gateway`; bring the new lookup up to date from day one.
- ❌ A cross-module lookup port returning a JPA entity (`Optional<PostalCodesEntity>`) — return the domain VO or projection (clean-architecture §5 reference-data projection pattern).

### 6. Worked example — renaming a stale reference

**Core concept:** when a class is renamed, the rename is mechanical but the grep-test is the only safety net. Three places change in lockstep:

1. The class declaration (`interface CustomerRepository` → `interface ErpCustomerGateway`).
2. The implementing class (`class WingestCustomerRepository implements CustomerRepository` → `class WingestCustomerGateway implements ErpCustomerGateway`).
3. Every reference site (`grep -rn 'CustomerRepository'` across `app/`, `customer/`, `shared/`, `docs/`) and every mock in tests (`mock(CustomerRepository.class)` → `mock(ErpCustomerGateway.class)`).

**Why it works:** a class rename without updating references produces a compile error — the build fails fast. A reference update without renaming the class compiles but silently carries a stale name into a Spring `@ConditionalOnBean` or a Mockito mock, where it lives for a release until production tries to wire it. The grep-test catches both directions.

> **Example (erp) — rename `ExternalCustomerRepository` to `ErpCustomerGateway`:**
>
> ```bash
> # 1. Stage the rename (IDE refactor + git mv).
> git mv customer/application/ports/ExternalCustomerRepository.java \
>        customer/application/ports/ErpCustomerGateway.java
>
> # 2. Sweep references in code, tests, and docs.
> grep -rn 'ExternalCustomerRepository' \
>     customer/src shared/src app/src docs/
>
> # 3. Sweep the legacy property key forms (per-module selectors are gone).
> grep -rnE '"erp\.[A-Za-z][A-Za-z0-9]*\.adapter' \
>     customer/src provider/src shared/src app/src
> ```
>
> Run `./mvnw -pl customer,shared,app -am compile` after each edit; the compiler is the final check that no reference slipped through.

**Anti-patterns:**

- ❌ Renaming the class but forgetting the `@ConditionalOnProperty` havingValue (`name = "erp.adapter", havingValue = "wingest"` is unchanged, but the matching adapter class name MUST match the new naming pattern).
- ❌ Renaming one half of the pair (e.g., port only) and leaving the other half (`Wingest*Repository`) in place — the adapter will fail to satisfy `implements` once the port's name changes; the build fails; the operator does not know which half is the typo.
- ❌ Skipping the `mvnw compile` sweep because "the IDE refactor was clean" — IDEs miss references in non-Java files (YAML, properties, Markdown, test resources, `sdd-archive-*.md`). The grep-test is the only audit that touches all surfaces.

## Project Anchors

> If `AGENTS.md` or any ADR contradicts this skill, **the docs win**. This skill is the operative encoding; the docs are the truth.

Canonical sources this skill defers to (do NOT duplicate their content here — link only):

- **`AGENTS.md §2.1`** — *Layers per module* — the project's golden rule for ports in `application/ports/` and adapters in `infrastructure/`. The port name `Erp<Gateway>` lives only in `application/ports/`; the adapter `<Vendor><Gateway>` lives only in `infrastructure/external/<vendor>/<capability>/`.
- **`docs/architecture/adr/ADR-004-coexistencia-multiples-adaptadores-erp-externo.md` §7.2** — the deferred "External*Repository renombrado" debt that ADR-008 closes.
- **`docs/architecture/adr/ADR-008-erp-gateway-naming-convention.md`** — the canonical convention. §2 (decision), §2.1 (application to `shared/`), §2.2 (the historical `erp.<module>.adapter` rename), §4 (renames performed), §6 (out-of-scope — folder rename to `gateway/`). ADR-008 owns the **naming convention**, not the property key.
- **`docs/architecture/adr/ADR-018-selector-unico-de-adaptador-erp.md`** — owns the **selector key**: the single global `erp.adapter` for every module and capability, replacing the per-module forms. §2.1 (the decision), §3 (consequences), §3.3 (unknown-vendor fail-fast), §4 (alternatives).
- **`docs/architecture/adr/ADR-048-desacoplar-adaptadores-referencia-compra-del-selector-vendor.md`** — historical record of the delegating adapters of `purchase` that ADR-068 retired: an adapter that delegates in the public application API of another module carried no vendor prefix and was not bound to `erp.adapter`. Kept as the case the canonical rule (§2.1) grew out of.
- **`docs/architecture/adr/ADR-068-consumo-directo-de-la-api-publica-de-aplicacion.md`** — owns the **canonical rule** of §2.1: a module consumes another module through the owner's public application API — directly, or through a resolver in the consumer's application layer — and the delegating adapter layer is gone.
- **`docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md`** — cross-module `shared/` subtree for postal codes and payment methods; the convention in §5 above is a direct application of ADR-005's package layout.

If `ADR-008` changes (new suffix, new property key, new cross-module layout), this skill's anchors update; the scoring rubric is a *checklist* derived from those docs, not an alternative source of truth. When the docs change, re-run `sdd-verify` against this skill using the same spec format as `sdd-verify-report-skill_clean_architecture.md`.