# ADR-005 — Cross-ERP Lookup Adapter Convention

> **Status**: ACCEPTED (2026-09-21)
> **Scope**: `shared/` module — establishes the convention for cross-module
> cross-ERP lookup adapters. Supersedes the per-module precedent set by
> ADR-004 §2.2 for cases where the capability is consumed by ≥ 2 business
> modules.

---

## 1. Context

The bridge needs an ERP-agnostic cascading-fallback postal-code lookup
(`postal-code-lookup` capability, change `wingest_postal_codes`). The
capability is consumed by at least four business modules — `customer`,
`provider`, `sales`, `purchasing` — when they synchronize entities that
carry address fields (RF-4, RF-5, RF-7, RF-8).

Per ADR-004 §2.2, every module currently places its adapter-specific code
under `infrastructure/external/<erp>/{adapter, config, exception, mapper,
entity}/`. That precedent was set by the per-module `wingest-customer-*
` changes (Customer entity + mapper + repository all under
`customer/infrastructure/external/wingest/`).

A pure port + adapter split for the lookup needs the same port to be
visible from four business modules. The cheapest shape is to put the port
and the adapter in `shared/` — `shared/application/ports/` for the port,
`shared/infrastructure/external/<erp>/` for the adapter. This is the
**first** `shared/infrastructure/external/<erp>/` subtree in the
codebase.

Two precedents now coexist:
- **Per-module** (ADR-004 §2.2): the adapter lives next to the business
  module that owns the capability.
- **Cross-module** (this ADR): the adapter lives in `shared/` because
  the capability is shared.

---

## 2. Decision

We adopt the following convention for cross-module ERP adapters under
`shared/`:

1. **The port lives in `shared/application/ports/`** and uses domain
   types only — `PostalCodeEntry`, `Country`, `PostalCode`, `Optional`, `Result`.
   No `String` raw types outside the VOs; no JPA, JDBC, or HTTP types
   in signatures.

2. **One adapter per ERP**, under
   `shared/infrastructure/external/<erp>/{converter,entity,mapper,repository,config}/`.
   Mirrors ADR-004 §2.2 sub-package layout one-to-one so the codebase
   stays consistent regardless of which module the subtree lives under.

3. **Selection mechanism mirrors ADR-004 §2.3**:
   `@ConditionalOnProperty(name = "erp.shared.postalCodes.adapter",
   havingValue = "wingest|sqlpyme")`. The first adapter ships as a
   plain `@Component` (no conditional); the deferred
   `wingest-postal-codes-adapter` change owns the swap to the
   `@ConditionalOnProperty` form so unit and IT tests can wire the
   bean directly via `@Import`.

4. **The deferred production-wiring follow-up change owns the
   `@ConditionalOnProperty` + DataSource config** (parallel to
   `wingest-customer-adapter`). It lands before the SQLpyme adapter so
   two adapters never co-wire as ambiguous beans.

---

## 3. Cross-module adapter pattern

How a business module (`customer/SyncCustomerUseCaseImpl`) injects the
cross-module bean:

1. The business module declares a dependency on the `shared` port
   interface in `application/ports/` (e.g., `PostalCodeRepository`).
2. `shared/infrastructure/config/SharedConfiguration` provides the
   `@Bean` for the use case (e.g., `LocatePostalCodeUseCase`) wired
   with the adapter.
3. The business module does **NOT** import any adapter — neither
   `wingest` nor `sqlpyme`. Its imports end at the port and the use
   case.

This means the four business modules only ever see:

- `PostalCodeEntry` (domain VO).
- `PostalCodeRepository` (port).
- `LocatePostalCodeUseCase` (use case).
- `Result<PostalCodeEntry, PostalCodeError>` (outcome).

The Wingest / SQLpyme choice is invisible to them.

---

## 4. Why NOT a per-module pattern

Per-module precedent (ADR-004 §2.2) does not scale for cross-4-module
consumers. If each business module had its own
`customer/infrastructure/external/wingest/postal-codes/` tree (plus
parallels in `provider/`, `sales/`, `purchasing/`), four divergent
copies of the same cascade would need to be kept in sync — including
the dirty-data fallbacks (`E`-letter variant, prefix matching, country
fallback) which are Wingest-specific.

Risks of four copies:

- **Drift**: one module updates the cascade; three don't. Behaviour
  diverges silently.
- **SQLpyme-readiness regression**: each module's port would either
  leak SQL fragments (forcing SQLpyme to ship identical SQL) or carry
  per-ERP variants (four ports to maintain instead of one).
- **Precedent churn**: every new business module repeats the
  ADR-004 §2.2 sub-package tree; every refactor needs four PRs.

A single `shared/` subtree is one place to swap, one wiring contract,
one test seam.

---

## 5. Consequences

**Positive:**

- One port, one cascade, one set of IT scenarios.
- SQLpyme adapter ships as a parallel `shared/infrastructure/external/sqlpyme/`
  tree — zero impact on the four business modules.
- Test seam: `SharedConfiguration` provides the bean; tests inject
  the adapter directly via `@Import`.

**Negative (accepted):**

- `shared/` carries JPA test deps (`spring-boot-starter-data-jpa`,
  `h2`). This is a precedent shift documented here so future modules
  know the boundary.
- `shared/` now ships `@Component` adapters — not strictly "cross-cutting
  types" per AGENTS.md §2.1. AGENTS.md §2 + §6.2 wording is updated in
  the deferred C7 doc commit.
- The `@ConditionalOnProperty` swap is deferred; until it lands, two
  adapters on the classpath would be ambiguous beans. Mitigation: the
  `wingest-postal-codes-adapter` change lands before the SQLpyme
  adapter.

---

## 6. Review criteria

When does the next cross-module capability deserve its own
`shared/infrastructure/external/<erp>/` subtree?

**Rule**: when the capability is consumed by ≥ 2 business modules.

Examples that would qualify under this rule:

- `shared/.../external/<erp>/ivas/` (VAT validation cross-module — but
  currently only `customer/` consumes; defer until a second consumer
  appears).
- `shared/.../external/<erp>/payment-methods/` (Formas de pago — same
  criterion; deferred per proposal §3.2 of `wingest_postal_codes`).
- `shared/.../external/<erp>/currencies/` (currency lookup — same
  criterion).

Examples that would NOT qualify (stay per-module, per ADR-004 §2.2):

- A module-specific field validation only used in one consumer.
- A module-specific webhook receiver.
- A one-off reconciliation job that no other module shares.

When in doubt: ask. The default is to keep per-module; cross-module is
the exception.

---

## Cross-references

- **ADR-004 §2.2** (per-module adapter package convention) — the
  precedent this ADR extends.
- **ADR-004 §2.3** (per-module `@ConditionalOnProperty` selection
  mechanism) — the precedent mirrored for cross-module adapters.
- **ADR-002 §5** (Clean Architecture three-layer split) — the
  dependency direction (`infrastructure → application → domain`)
  that the `shared/` subtree inherits.
- **SPEC.md** — RF-4 (customer city/province derivation), RF-5
  (supplier), RF-7 / RF-8 (sales / purchase delivery notes) — the
  four consumers that justify this ADR.

*End of ADR-005.*
