# ADR-005 — Cross-ERP Lookup Adapter Convention

> **Status**: ACCEPTED (2026-09-21)
> **Scope**: `shared/` module — establishes the convention for cross-module
> cross-ERP lookup adapters. Supersedes the per-module precedent set by
> ADR-004 §2.2 for cases where the capability is consumed by ≥ 2 business
> modules.
> **Amended**: the postal-code lookup contract (port methods, cascade
> shape, per-country behaviour) is superseded by
> [ADR-016](./ADR-016-per-country-postal-code-lookup-contract.md).
> The conventions below — port in `shared/application/ports/`, adapter
> under `shared/infrastructure/<erp>/`, reference-data projections, and
> unwrapped `Optional` returns — remain in force.
> The **layer the reference-data projections live in** is superseded by
> [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md):
> they live in `shared/application/projection/`, not under `infrastructure/`.
> The reasoning, the exception to the domain-VO pattern and the discarded
> alternatives are documented there.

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
   types for stable concepts (`Country`, `Optional`) plus raw `String`
   for transient, runtime-validated inputs (e.g. the postal code typed
   by the operator). No JPA, JDBC, or HTTP types in signatures.
   Reference-data ports return `Optional<...Projection>` directly
   (see "Reference-data projections" below) instead of `Result`.

2. **One adapter per ERP**, under
   `shared/infrastructure/external/<erp>/{converter,entity,mapper,repository,config}/`.
   Mirrors ADR-004 §2.2 sub-package layout one-to-one so the codebase
   stays consistent regardless of which module the subtree lives under.

3. **Selection mechanism mirrors ADR-004 §2.3**, which is now the
   single global selector `erp.adapter` (see
   [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md)):
   `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`.
   The `shared/` subtree does **not** get a selector of its own — it is
   a container of capabilities, not a business module. The first adapter
   shipped as a plain `@Component` (no conditional); the
   `wingest-postal-codes-adapter` change owned the swap to the
   `@ConditionalOnProperty` form, so unit and IT tests can wire the
   bean directly via `@Import`.

4. **The deferred production-wiring follow-up change owns the
   `@ConditionalOnProperty` + DataSource config** (parallel to
   `wingest-customer-adapter`). It lands before the SQLpyme adapter so
   two adapters never co-wire as ambiguous beans. **Historical note:**
   this follow-up has already landed — the conditional annotation is
   now in place on `WingestPostalCodeGateway` and on
   `WingestPostalCodeLookupConfiguration`, and it reads the global
   `erp.adapter` key (ADR-018). The text is kept for traceability.

---

## 3. Cross-module adapter pattern

How a business module (`customer/SyncCustomerUseCaseImpl`) injects the
cross-module bean:

1. The business module declares a dependency on the `shared` port
   interface in `application/ports/` (e.g., `ErpPostalCodeGateway`).
2. `shared/infrastructure/config/SharedConfiguration` provides the
   `@Bean` for the use case (e.g., `LocatePostalCodeUseCase`) wired
   with the adapter.
3. The business module does **NOT** import any adapter — neither
   `wingest` nor `sqlpyme`. Its imports end at the port and the use
   case.

This means the four business modules only ever see:

- `PostalCodeProjection` (reference-data projection — see below).
- `ErpPostalCodeGateway` (port).
- `LocatePostalCodeUseCase` (use case).
- `Result<PostalCodeProjection, PostalCodeError>` (outcome).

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
- The `@ConditionalOnProperty` swap was deferred; it has since landed
  (see §2.3 item 4). Until it landed, two adapters on the classpath
  would be ambiguous beans. Mitigation: the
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

## Reference-data projections

When a cross-module adapter reads **external reference data** (postal codes,
payment methods, tax tables, exchange rates — data that lives in the
external ERP and is fetched read-only by the bridge), the row shape carries
no domain invariants of its own: `poblacio` columns are whatever Wingest
decided, and the projection has no aggregate to belong to. Lifting it into
`domain/valueobjects/` mixes the ERP's storage decisions with the bridge's
business rules and is not worth the import gymnastics (the projection's
fields are `String`s, not VOs, and adding VO wrappers here would
re-introduce validation that the use case does not own).

The convention is therefore:

- **Projection type**: `shared/application/projection/<Name>Projection.java`
  — a `record` with one component per external column of interest.
  Lives in the `application` layer of `shared/` because the projection is the
  **output contract of a capability**: every consuming module's application
  layer has to name it, so it cannot live in a package that application
  layers may not import (ADR-023 §2.1). It is vendor-agnostic: both adapters
  return the SAME projection, so it cannot live inside a single ERP subtree.
  Examples today: `PostalCodeProjection` (the `poblacio` row shape) and
  `PaymentMethodProjection` (the `forpag` row shape).
- **Port**: declares a return type of `Optional<NameProjection>` from the
  projection package. The port's inputs are domain types for stable concepts
  (e.g. `Country`) and raw `String` for transient inputs (e.g. the postal
  code typed by the operator).
- **Use case**: orchestrates any business-level fallback logic (cascade,
  default-on-empty, etc.) on top of the port. Always returns the projection,
  never the raw adapter exception — framework failures propagate to the
  HTTP layer, which translates them.
- **Adapter**: maps JPA / REST / JDBC entity to the projection via a local
  mapper. The mapper lives next to the adapter (`infrastructure/erp/<erp>/mapper/`).

### Why ports do NOT wrap reference-data reads in `Result<T, E>`

The original T-C3..C5 design wrapped port calls in
`Result<Optional<Post..., PostalCodeError>` so the use case could distinguish
"NotFound" from "Technical framework failure". T-C9 removes that wrapping
because:

1. The projection is read-only reference data. There is no business-level
   recovery from a JDBC failure — letting the HTTP layer handle a 503 is
   the right behaviour, not silently falling back to a stale projection.
2. The `Optional.empty()` return already communicates "not found" cleanly;
   the `Result` wrapper was paying for itself only in the framework-failure
   path, which the HTTP layer now owns.
3. `PostalCodeError.Technical` stays in the sealed hierarchy for future
   ports that may want to opt back into `Result`-wrapped semantics, but the
   current lookup-port contract is `Optional<...>` directly.

### Postal-code lookup as the canonical example

The `shared/` module's first reference-data projection is
`PostalCodeProjection`, declared at
`shared/application/projection/PostalCodeProjection.java` (T-C9; re-ubicado
por ADR-023).

```
shared/
├── application/
│   ├── ports/
│   │   └── ErpPostalCodeGateway.java     ← Optional<PostalCodeProjection>
│   ├── projection/                        ← output contract de la capacidad (ADR-023)
│   │   ├── PaymentMethodProjection.java  ← record (forpag, des, recimp)
│   │   └── PostalCodeProjection.java     ← record (5 fields from poblacio)
│   ├── strategy/                          ← per-country lookup behaviour (ADR-016)
│   │   ├── PostalCodeLookupStrategy.java      (interface)
│   │   ├── AbstractPostalCodeLookupStrategy.java (template method)
│   │   ├── SpainPostalCodeLookupStrategy.java
│   │   ├── PortugalPostalCodeLookupStrategy.java
│   │   ├── OtherCountryPostalCodeLookupStrategy.java
│   │   └── PostalCodeLookupStrategyFactory.java
│   └── usecase/
│       ├── LocatePostalCodeUseCase.java    ← Result<PostalCodeProjection, PostalCodeError>
│       └── LocatePostalCodeUseCaseImpl.java ← delegates to the factory
├── infrastructure/
│   ├── config/
│   │   └── SharedConfiguration.java        ← @Bean for the strategies, factory and use case
│   └── erp/
│       ├── mapping/                        ← MappingUtils, CountryProjectionResolver (ADR-021, ADR-023)
│       └── wingest/
│           ├── converter/                  ← TrimmedStringConverter (shared)
│           ├── paymentmethods/             ← forpag lookup (REQ-PML-*)
│           │   ├── entity/   (PaymentMethodsEntity)
│           │   ├── mapper/   (PaymentMethodsEntityMapper)
│           │   └── repository/(PaymentMethodsJpaRepository + WingestPaymentMethodGateway)
│           └── postalcodes/                ← poblacio lookup (REQ-PCL-*)
│               ├── entity/    (PostalCodesEntity)
│               ├── mapper/    (PostalCodesEntityMapper)
│               └── repository/(PostalCodesJpaRepository + WingestPostalCodeGateway)
```

The lookup contract is superseded by
[ADR-016](./ADR-016-per-country-postal-code-lookup-contract.md): the port
exposes two primitives (`findByCodeContaining` → `findByCountry`), and the
per-country behaviour — whether a miss falls back to the first row of the
country or is an error — lives in the strategies under
`application/strategy/`, selected by a factory. The use case delegates to
the factory; the port stays free of business rules.

---

## Cross-references

- **ADR-004 §2.2** (per-module adapter package convention) — the
  precedent this ADR extends.
- **ADR-004 §2.3** (per-module `@ConditionalOnProperty` selection
  mechanism) — the precedent mirrored for cross-module adapters.
- **ADR-002 §5** (Clean Architecture three-layer split) — the
  dependency direction (`infrastructure → application → domain`)
  that the `shared/` subtree inherits.
- **[ADR-006](./ADR-006-open-country-code-in-customer-sync.md)**
  (open country code in customer sync) — formal record that the
  `Country` VO accepts **ISO 3166-1 alpha-2** (`[A-Z]{2}`), not
  the alpha-3 (`[A-Z0-9]{3}`) the archived `wingest_postal_codes`
  change initially locked in. The reference-data projections
  pattern in this ADR is unaffected by the format (it carries
  `Country` as a domain type, regardless of length), but readers
  looking up "what does `Country` accept?" should consult ADR-006
  for the current contract and the precedent correction.
- **AGENTS.md §2** (module layout) — the policy line that points to the
  "reference-data projections" pattern: ports that read external reference
  data may return projection types from `shared/application/projection/`
  instead of domain types. The reference-data section above is the
  documented shape of that exception; this ADR is its formal definition
  and ADR-023 fixes the layer it lives in.
- **ADR-023** — the layer the reference-data projections live in
  (`shared/application/projection/`) and the reason a capability's output
  contract cannot sit under `infrastructure/`.
- **AGENTS.md §2** (module layout) and **§6.2** (MSSQL not yet in
  use) — `shared/` is no longer purely cross-cutting types and
  ships reference-data adapters; the wording update for that
  shift lives in this change alongside the AGENTS.md edits.
- **SPEC.md** — RF-4 (customer city/province derivation), RF-5
  (provider), RF-7 / RF-8 (sales / purchase delivery notes) — the
  four consumers that justify this ADR. The SPEC's "Auxiliary
  Tables (Payment Methods, VAT Regimes)" section lists postal
  codes as an additional auxiliary table sourced by this pattern.

*End of ADR-005.*
