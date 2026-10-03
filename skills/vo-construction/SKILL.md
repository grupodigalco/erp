---
name: vo-construction
description: >
  Apply the two-path VO construction (ADR-007) and Country + PhoneNumber VO
  split (ADR-011) to every value object and aggregate in the bridge's domain
  layer. Load when defining a new VO, picking its canonical and factory
  methods, writing the bypass path, hydrating from persistence, deciding
  where validation belongs, splitting a composite VO into smaller units, or
  sharing a VO across modules. Trigger phrases: value object, VO factory,
  ofBypass, validated canonical, bypass canonical, two-path, new aggregate,
  invariant, validation, Country VO, PhoneNumber, country code, ISO 3166-1
  alpha-2, alpha-2, country split, shared value object, domain VO, JPA
  hydration, aggregate factory.
license: Apache-2.0
metadata:
  author: gentle-ai
  version: "1.0"
---

# VO Construction (erp bridge)

> When to activate: designing a new VO or aggregate; picking the canonical constructor, factory, and bypass paths; deciding where validation lives; splitting a composite VO into smaller units (Country / PhoneNumber / VatNumber); placing a VO in `shared/` for cross-module consumption; hydrating a domain VO from persistence without re-validating.

## Core Principle

Every value object and aggregate in the bridge exposes **two construction paths**: a validated factory `X.create(...)` (DTO → Domain, throws `IllegalArgumentException` on invalid input) and a public empty-body bypass (Entity → Domain mapper, persistence hydration). The **VO** owns its invariant — validation never lives in the use case, the DTO, or the mapper. **Country** is a **separate VO** that `VatNumber`, `CustomerAddress`, and `PhoneNumber` reference rather than bundle into a private field. Cross-module VOs consumed by ≥ 2 business modules live in `shared/domain/valueobjects/`.

## Scoring

Score each diagnostic 0 (fail) / 1 (warn) / 2 (pass). Pass band: **6/6**.

| # | Diagnostic | Pass criterion | How to verify |
|---|------------|----------------|---------------|
| 1 | VO with a single factory that accepts an optional `boolean validate=true` (or a `boolean strict` parameter) | Two distinct factories: `X.create(...)` (validated) and the bare canonical constructor (bypass) | Read the VO class; the body declares both paths with distinct intent |
| 2 | VO with validation in the canonical constructor body (compact ctor throws) | Canonical constructor body is **empty**; all validation lives in `X.create(...)` | `grep -A5 'public X {' <vo>.java` — body contains a comment only, no `if/throw` |
| 3 | Aggregate built via `X.create(...)` from a JPA mapper (re-validating already-stored data) | Aggregate uses the bypass canonical constructor (`new X(...)`) from the Entity → Domain mapper; `create(...)` is reserved for DTO → Domain | Read the mapper — it instantiates via `new`, not via `X.create` |
| 4 | Use case performs the VO validation (length, regex, range) | Use case applies only **composition** of VOs; single-VO invariants are enforced inside the VO's `create(...)` | `grep -n 'validate\|require\|throw' <module>/application/usecase/*UseCaseImpl.java` returns no VO-shaped checks |
| 5 | Country bundled as a private `String` field inside `PhoneNumber`, `CustomerAddress`, or `VatNumber` | `Country` (or its alpha-2 `CountryCode`) is a **separate VO** the caller supplies; never a private string | Read the record's components; `country` / `code` is a typed VO, not `String` |
| 6 | Cross-module VO (consumed by ≥ 2 business modules) lives inside a business module's `domain/valueobjects/` | The VO lives in `shared/domain/valueobjects/` per ADR-005 §6 | `ls shared/src/main/java/**/domain/valueobjects/` includes the VO's filename |

**Pass band: 6/6.** Anything below is a code-review reject. Re-run after every new VO, every aggregate change, every cross-module placement, and every persistence-hydration path.

### 1. The two paths — `X.create(...)` (validated) and the canonical constructor (bypass)

**Core concept:** every domain value object and every aggregate exposes exactly two construction paths.

| Path | Behaviour | Caller |
|---|---|---|
| **Validated factory `X.create(...)`** | Validates every invariant. Throws the VO-specific `DomainException` subclass on failure. Returns the canonical instance on success. | DTO → Domain mapper (when the input came from Datom, an HTTP request, an operator) |
| **Bypass canonical constructor** (`public X(args...) { /* empty */ }`) | Passthrough — no validation, no normalisation. Returns the raw arguments as the record's components, including `null` where applicable. | Entity → Domain mapper (JPA hydration from already-stored data) and trusted internal paths that have validated at a higher layer |

**Why it works:** the bridge is stateless (ADR-001 §2.2) — it has no schema of its own. The only persistent state it reads is the external ERP (Wingest), and that state is historical; historical rows cannot mutate to satisfy a new invariant. A VO whose canonical constructor re-validates crashes on legacy rows that were legal when written. The two-path convention makes the read path **relax by design** while keeping the write path strict.

> **Example (erp) — `shared/domain/valueobjects/City.java`:**
>
> ```java
> public record City(String value) {
>
>     public City {
>         // Compact constructor intentionally empty. See ADR-007.
>     }
>
>     public static City create(String value) {
>         if (value == null || value.isBlank()) {
>             throw new InvalidNameException("city");
>         }
>         return new City(value);
>     }
> }
> ```

**Anti-patterns (block at code review):**

- ❌ A single factory that accepts an optional `boolean validate=true` parameter — conflated concerns; the bypass path is supposed to be invisible to the call site. Two factories with separate intent.
- ❌ A third factory like `X.fromStorage(...)`, `X.rehydrate(...)`, `X.unsafe(...)`, or `X.bypass(...)` — the canonical constructor IS the bypass; adding aliases is over-decoration.
- ❌ Re-validating inside the canonical constructor "just in case" — defeats the whole pattern; legacy data crashes the read path.

### 2. Where validation lives, and where it does not

**Core concept:** the VO owns its invariant; the **mapper** owns the trim/uppercase/conversion rules; the **DTO** carries schema only; the **use case** applies composition (multiple VOs together), not single-VO validation.

**Why it works:** the canonical constructor must stay a passthrough. The VO's `create(...)` factory is the only place where a single-VO invariant is enforced. If the use case re-validates, the invariant leaks upward — the use case becomes a duplicate of what the VO already does. If the mapper re-validates, it stops being a pure translator. If the DTO re-validates with `@Size(max=...)` on a round-trip field, the cap (which is ERP-specific) leaks into the DTO (which is a contract with Datom) — see the truncation-policy skill for the long-form rationale. |

| Layer | Allowed to enforce? |
|---|---|
| VO canonical constructor | **No.** Empty body. |
| VO `create(...)` factory | **Yes.** The invariant's home. |
| Mapper (DTO → Domain, Entity → Domain) | **No.** Mapper translates; VO validates. Mapper may **trim** and **normalise** if the data shape demands it (e.g., `char(N)` padded with spaces — apply `safeTrim` before `new X(raw)`). |
| Use case | **No single-VO validation.** Composition only. |
| DTO (`@Size`, `@Pattern`, `@Email`) | **Yes for Datom-shape constraints only.** No ERP-specific caps on round-trip fields. |

**Anti-patterns:**

- ❌ `if (city.value().isBlank()) throw ...` inside the use case — the VO already does this in `City.create(...)`; the use case just calls `City.create(rawCity)`.
- ❌ A mapper method `toDomain` that re-validates with `assertThatNoNull...` before constructing the VO — the bypass path must stay a passthrough; if the assertion fails, the mapper is hiding an upstream bug.
- ❌ `@Size(max=20) String cif` in a DTO — the cap is Wingest's, not Datom's; the DTO is a contract with Datom (truncation-policy §2.3).

### 3. Aggregates follow the same shape

**Core concept:** aggregates (`Customer`, `Provider`, `Product`, future `Order`) have the same two-path convention. The validated factory enforces the aggregate's invariants (e.g., `requireNonNull(identification, ...)` for `Customer.create`). The bypass canonical constructor accepts any combination including `null` on optional sub-VOs. The mapper (Entity → Domain) uses the bypass; the mapper (DTO → Domain) uses the validated factory.

**Why it works:** the aggregate's invariant is "the right VOs are wired together" — not "every VO is individually valid". Each sub-VO already validates itself; the aggregate's `create(...)` only checks the composition (e.g., `billingAddress` may be `null`, but `identification` may not). The bypass accepts whatever the persistence layer delivered; if a sub-VO is `null`, the bypass propagates the `null`, and the read path produces a `CustomerDto` field that the controller maps to `null` for Datom's field-confrontation step.

> **Example (erp) — `customer/domain/entities/Customer.java`:**
>
> ```java
> public final class Customer {
>     private final CustomerIdentification identification;
>     private final CustomerCommercial commercial;
>     private final CustomerPaymentMethod paymentMethod;
>     private final CustomerAddress billingAddress;     // optional
>     private final CustomerContact contact;            // optional
>     private final RegistrationDate registrationDate;  // optional
>     private final String notes;                       // optional
>     private final boolean active;
>
>     public Customer(CustomerIdentification identification,
>                     CustomerCommercial commercial,
>                     CustomerPaymentMethod paymentMethod,
>                     CustomerAddress billingAddress,
>                     CustomerContact contact,
>                     RegistrationDate registrationDate,
>                     String notes,
>                     boolean active) {
>         // Assignment only. No require().
>         this.identification = identification;
>         // ...
>         this.active = active;
>     }
>
>     public static Customer create(CustomerIdentification identification,
>                                   CustomerCommercial commercial,
>                                   CustomerPaymentMethod paymentMethod,
>                                   ...) {
>         requireNonNull(identification, "identification");
>         requireNonNull(commercial, "commercial");
>         requireNonNull(paymentMethod, "paymentMethod");
>         // billingAddress, contact, registrationDate, notes: optional by design
>         return new Customer(identification, commercial, paymentMethod, ...);
>     }
> }
> ```

**Anti-patterns:**

- ❌ A `private` constructor and a single `create(...)` factory — the bypass path is invisible; the Entity → Domain mapper cannot construct the aggregate without violating encapsulation. ADR-007 §3.4 made the constructor `public`.
- ❌ `require()` checks duplicated inside the canonical constructor "for safety" — every consumer of the bypass path then has to remember to bypass the requires. The split is the point.

### 4. Country + PhoneNumber are separate VOs

**Core concept:** `Country` (or its alpha-2 leaf `CountryCode`) is a **separate VO** that `VatNumber`, `CustomerIdentification`, `CustomerAddress`, and `PhoneNumber` reference as a typed field. `PhoneNumber` is `PhonePrefix + subscriberNumber` — the country is implicit in the E.164 prefix (`+34` → Spain); the bridge never maintains a country-prefix mapping.

**Why it works:** a single entity may carry several international fields whose countries differ — the customer's identification country, the customer's billing country, the contact phone's country. Bundling the country inside `PhoneNumber` (or inside `VatNumber`) loses cross-entity reuse; one field knows the country, the others do not. Splitting `Country` out lets every consumer pick the country that fits the field, and lets the caller log / surface the country at the call site rather than inside the inner VO.

> **Example (erp) — `shared/domain/valueobjects/Country.java` (composite):**
>
> ```java
> public record Country(CountryCode code, String name) {
>     public Country {
>         // Compact constructor intentionally empty. See ADR-007.
>     }
>     public static Country create(String code, String name) {
>         return create(CountryCode.create(code), name);
>     }
>     public static Country create(CountryCode code, String name) {
>         if (name == null || name.isBlank()) throw new InvalidNameException("country.name");
>         return new Country(code, name);
>     }
> }
> ```
>
> **Example (erp) — `shared/domain/valueobjects/PhoneNumber.java`:**
>
> ```java
> public record PhoneNumber(PhonePrefix prefix, String subscriberNumber) {
>     public PhoneNumber {
>         // Compact constructor intentionally empty. See ADR-007.
>     }
>     public static PhoneNumber create(String prefixString, String subscriberNumberString) {
>         PhonePrefix resolved = (prefixString == null || prefixString.isBlank())
>             ? null
>             : PhonePrefix.create(prefixString);
>         return create(resolved, subscriberNumberString);
>     }
> }
> ```

**Anti-patterns:**

- ❌ Bundling `country` as a private `String` field inside `PhoneNumber` — loses the typed VO and cross-entity reuse. The same `Country` should back the customer's identification country AND the contact phone's country.
- ❌ Using a free-form `String countryCode` instead of `CountryCode` — a `String` violates alpha-2 silently; the `CountryCode` VO enforces `^[A-Z]{2}$`.
- ❌ Validating that `prefix == "+34"` when `country == ES` — the bridge never maintains a country-prefix mapping (ADR-011 §3, ADR-006 §3.1); the country is implicit in the E.164 prefix, and non-geographic codes (`+800`, `+881`) are valid.

### 5. Cross-module placement — `shared/` for VOs consumed by ≥ 2 modules

**Core concept:** a domain VO that is consumed by ≥ 2 business modules lives in `shared/domain/valueobjects/`. `Country` and `PhoneNumber` are cross-module VOs (used by `customer/` now; `provider/`, `sales/`, `purchasing/` will use them later). The criterion (≥ 2 consumers) mirrors ADR-005 §6.

**Why it works:** every consumer module that depends on a cross-module VO declares a Maven dependency on `shared-domain`. The VO's package is `com.digalco.erp.shared.domain.valueobjects.<VO>`; the imports are uniform; the test surface stays unified. A consumer module that defines its own `Country` would duplicate the alpha-2 invariant three times and break the moment the invariant changes.

> **Example (erp) — package layout:**
>
> ```
> shared/
> └── domain/
>     └── valueobjects/
>         ├── Country.java          # composite: CountryCode + name
>         ├── CountryCode.java      # leaf: alpha-2 ISO 3166-1
>         ├── PhoneNumber.java      # PhonePrefix + subscriberNumber
>         ├── PhonePrefix.java      # leaf: ^\+\d{1,4}$
>         ├── VatNumber.java        # CountryCode + value (carrier; no regex)
>         └── ...
> customer/
> └── domain/
>     ├── entities/Customer.java
>     └── valueobjects/
>         ├── CustomerIdentification.java  # country (Country) + vatNumber (VatNumber)
>         ├── CustomerAddress.java         # country (Country) + city (Composite) + ...
>         └── CustomerContact.java         # phone (PhoneNumber) + email (Email)
> ```

**Anti-patterns:**

- ❌ Defining a `CustomerCountry` record in `customer/domain/valueobjects/` that mirrors `Country` — duplicates the alpha-2 invariant; any change in `Country` breaks `CustomerCountry` silently.
- ❌ Defining `Country` in a business module "because we are the first" — the moment a second module needs it, the cross-module relocation is a churn (every import + every test + every mock).

### 6. Read-path discipline — null-tolerance and DTO field confrontation

**Core concept:** the read path (Entity → Domain mapper + future `findByCode` use case) returns a `CustomerDto` to Datom for **field confrontation** — Datom compares what Wingest holds against what Datom itself holds. The `CustomerDto` returned by the read is **not authoritative**; it is a snapshot, not a value Datom trusts to drive business logic. A bypass constructor-built VO may carry `null` sub-VOs; that propagates as `null` in the projected DTO. The bridge surfaces the mismatch honestly; Datom decides what to do.

**Why it works:** the bypass path's lack of validation is justified by the read path's purpose. Legacy rows that pre-date an invariant, or rows whose on-disk shape would fail a `create(...)` check today, must be loadable. A row with a blank `city` or a malformed VAT must surface as `CustomerDto.city = ""` or `CustomerDto.vatNumber = "<raw>"`, not as a 500. The use case catches downstream `NullPointerException` as a corruption signal; the bypass path exists precisely so the signal does NOT fire on intentional relaxation (ADR-007 §3.7).

> **Example (erp) — Entity → Domain mapper for the read path:**
>
> ```java
> class CustomerEntityDomainMapper {
>     static Customer toDomain(CustomerEntity e) {
>         return new Customer(            // bypass canonical constructor
>             new CustomerIdentification(  // sub-VOs also built via bypass
>                 new Country(null, null), // legacy row → null; survives the read
>                 new VatNumber(null, e.getCif())),
>             null,                        // commercial: not stored
>             null,                        // paymentMethod: not stored
>             null,                        // billingAddress: not stored
>             null,                        // contact: not stored
>             null,                        // registrationDate: not stored
>             e.getObs(),                  // notes: stored
>             true);
>     }
> }
> ```

**Anti-patterns:**

- ❌ Calling `Customer.create(...)` from the Entity → Domain mapper — re-validates already-stored data; legacy rows crash; the read path 500s.
- ❌ Throwing `NullPointerException` inside the bypass mapper "to surface corruption" — the use case already catches NPEs as corruption signals; throwing upstream defeats the bypass purpose.
- ❌ Using a single `Customer.create(...)` factory that accepts nullable sub-VOs — the validated factory's job is to reject nulls on mandatory sub-VOs; nullable sub-VOs are the bypass path's job.

## Project Anchors

> If `AGENTS.md` or any ADR contradicts this skill, **the docs win**. This skill is the operative encoding; the docs are the truth.

Canonical sources this skill defers to (do NOT duplicate their content here — link only):

- **`AGENTS.md §2.1`** — *Layers per module* — the rule that `domain/` is pure Java with zero framework imports; the rule that `domain/` may not import `application/dto/` types (the validation lives in the VO, the use case orchestrates composition); the cross-module clause that VOs consumed by ≥ 2 modules live in `shared/domain/valueobjects/`.
- **`AGENTS.md §3`** — *Code conventions* — the rule that VOs are immutable `record`s; the rule that domain methods are in Spanish; the rule that `Result<T, E>` is the model for expected errors (the VO's `IllegalArgumentException` is reserved for invariant violations, not for business expected cases).
- **`docs/architecture/adr/ADR-007-two-path-vo-construction.md`** — the canonical two-path convention. §3.1 (the two paths), §3.2 (trimming is the mapper's job), §3.3 (who is allowed to instantiate VOs), §3.4 (`Customer` aggregate shape), §3.5 (composite VOs), §3.6 (deferred items — Entity → Domain mapper), §3.7 (read-path validation relaxation), §5 (consequences).
- **`docs/architecture/adr/ADR-011-country-and-phone-vo-split.md`** — the canonical Country + PhoneNumber split. §2.1 (`VatNumber(CountryCode, String)`), §2.2 (`PhoneNumber(PhonePrefix, String)` with nullable prefix), §2.3 (`CountryDto` in `shared/application/dto/`), §2.5 (flat DTO), §4.1 (positive consequences — `Country.name`, minimal `PhoneNumber`), §5 (the two name-sources asymmetry by design).
- **`docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` §1.4 + §3.2** — `VatNumber` reduced to a carrier (no regex, no length check in domain). The two-path convention + the Country split together make this carrier viable.
- **`docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md` §6** — the ≥ 2 consumers criterion that places `Country` / `PhoneNumber` / `VatNumber` in `shared/domain/valueobjects/`.

If `ADR-007` or `ADR-011` changes (new factory shape, new VO bundle/split, new cross-module placement rule), this skill's anchors update; the scoring rubric is a *checklist* derived from those docs, not an alternative source of truth. When the docs change, re-run `sdd-verify` against this skill using the same spec format as `sdd-verify-report-skill_clean_architecture.md`.