# ADR-006: Open Country Code in Customer Synchronization

| Campo | Valor |
|---|---|
| **Estado** | accepted (`change_contry_code_to_string` archived 2026-09-30) |
| **Fecha** | 2026-09-23 |
| **Sustituye a** | The implicit "alpha-3 ISO 3166-1" convention recorded in `openspec/wingest_postal_codes/{explore.md, proposal.md, design.md, spec.md, archive-report.md}` and inherited by ADR-005 §"Reference-data projections". |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md), [ADR-002](./ADR-002-stack-tecnológico.md), [ADR-003](./ADR-003-customer-construction-strategy.md), [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) |

---

## 1. Context

The bridge today uses **two distinct types** for "country":

- `shared/domain/valueobjects/CountryCode.java` — a closed fiscal enum
  `{ ES, PT }`. It powers VAT regex validation (`VatNumber`) and feeds
  `CustomerIdentification.countryCode` /
  `CustomerAddress.countryCode`. It is closed at compile time and
  `CountryCode.valueOf("IT")` throws a raw `IllegalArgumentException`.
- `shared/domain/valueobjects/Country.java` — a free-form value object
  (`record Country(String code)`) that accepts ISO 3166-1 alpha-3 plus
  numeric codes (`[A-Z0-9]{3}`). It was introduced by the archived
  `wingest_postal_codes` change (2026-09-21) as the metadata country type
  used by the postal-code lookup cascade.

### 1.1 The IT-crash

Customer synchronisation is broken for any Datom fiscal country outside the
`{ES, PT}` closed enum. The flow is:

```
Datom → POST /api/v1/customers (body: countryCode = "IT")
  → CustomerController.sincronizar
  → SyncCustomerUseCaseImpl.execute
  → CustomerMapper.toDomain (line 55–56)
  → CountryCode.valueOf(idDto.countryCode().toUpperCase(Locale.ROOT))
  → throws IllegalArgumentException (NOT a DomainException)
  → escapes Spring's catch(DomainException) guard
  → HTTP 500
```

The use-case's existing `catch (DomainException)` translates
`InvalidCustomerException`, `InvalidVatNumberException`,
`InvalidCountryException` etc. into `ErrorSincronizacion.ValidationError(...)`
→ HTTP 422. But `IllegalArgumentException` is **not** a `DomainException`,
so the catch never fires and the exception escapes to the container, where
it surfaces as a generic 500 to Datom. Datom cannot distinguish "the bridge
rejected the customer because Italy is not a known fiscal country" from
"the bridge is broken".

The asymmetry is revealing. `CustomerAddress.of(...)` already wraps
`CountryCode.valueOf` in a `try { ... } catch (IllegalArgumentException) {
throw InvalidCustomerException("addressCountryCode"); }` block, which
produces a clean 422 for unknown billing-address countries. The
`CustomerMapper.toDomain` fiscal-country path has no such wrapper. **The
two paths make opposite design assumptions about whether the country list
is closed or open.** That asymmetry is the bug.

### 1.2 Design pressure: stateless validator of posts, not preconditions

ADR-001 §2.2 establishes the bridge as a **stateless** service: "no retiene
información; toda la historia de sincronización es propiedad de Datom". The
natural extension is that the bridge is also a **stateless validator of
posts, not preconditions**: Datom owns business validity (is this customer
allowed to invoice from Italy?), the bridge owns transport invariants
(can this country / postal-code pair land in Wingest?).

Concretely, the bridge should not maintain a closed list of fiscal
countries — Datom's UI lets the operator pick the country, Datom persists
the customer, and only then does the bridge see the request. By the time
the request arrives, the **only country question** that matters is "does
Wingest know the postal code for this country?" — the rest is Datom's
problem.

A closed fiscal enum at the bridge forces Datom and the bridge to agree
on a master list of countries. Every new country (Italy, France, Germany)
requires a code change in the bridge, a redeploy, and a coordinated
release with Datom. That is a **gatekeeper** posture; the bridge is
described as a stateless pipe, not a gatekeeper.

### 1.3 The deleted predecessor: `CountryCode`

The fix is to delete `CountryCode` entirely and reuse the existing
`Country` VO across the board — but **the `Country` VO needs to accept
alpha-2, not alpha-3**. The archived `wingest_postal_codes` change
recorded `Country` as alpha-3 (`[A-Z0-9]{3}`) based on the
`@Column(length = 3)` annotation on `PostalCodesEntity.codpais`. That
inference was wrong (see §4 Precedent correction below). The real Wingest
DDL stores alpha-2 in `CODPAIS` (the column actually queried by the
postal-code lookup) and alpha-3 in `CODPAIS3` (informational only, never
queried).

So this ADR makes three coupled decisions:

1. **Country code is a free-form alpha-2 string validated by format only**
   (`[A-Z]{2}`, trimmed + upper-cased on construction). The leaf VO is
   `shared/domain/valueobjects/CountryCode.java`. The composite VO
   `shared/domain/valueobjects/Country.java` adds a `name` field for
   round-trip with Datom (per ADR-011 §2.3). Numeric codes and three-letter
   codes are no longer accepted.
2. **The bridge trusts Datom for business validity.** Closed lists, fiscal
   country taxonomies, and country-specific rules belong upstream. The
   bridge's job is to (a) parse the country into a validated VO and (b)
   enforce the postal-code lookup.
3. **The postal-code lookup is the SOLE invariant the bridge enforces.**
   If the country and postal code resolve in Wingest, the bridge has done
   its job. If they don't, the bridge returns a 422 with a clear message —
   not a 500.

### 1.4 Side effects: `VatNumber`, `InvalidVatNumberException`

The `CountryCode` enum currently powers a Spanish/Portugal VAT regex
inside `VatNumber.of(CountryCode, String)`. With the enum deleted,
`VatNumber` loses its reason to exist as anything but a carrier. It
becomes `VatNumber.of(CountryCode, String)` with **no regex** — null-guard
only — per ADR-011 §2.1 (the argument type was further reduced from
`Country` to `CountryCode`). `InvalidVatNumberException` is reduced from a
"carries the offending country and value" payload exception to a
null-args marker. Spanish / Portugal VAT format validation is delegated
back to Datom (which owns business validity by §1.2) and / or to Wingest
itself (which will reject a malformed VAT at insert time).

---

## 2. Decision

1. **`Country` VO accepts ISO 3166-1 alpha-2** (`[A-Z]{2}`), upper-cased
   and trimmed on construction in its compact constructor.
   - Two letters only. Numeric codes are no longer accepted.
   - `null`, empty, or whitespace-only strings throw
     `InvalidCountryException extends DomainException`.
   - `Country("ES")` and `Country("es")` and `Country("  ES  ")` all
     produce `Country("ES")`.
2. **`CountryCode` enum is deleted.** Every reference in
   `shared/`, `customer/`, tests, and docs flips to `Country`.
3. **`VatNumber` becomes a carrier.** Signature becomes
   `VatNumber.of(CountryCode, String)` per ADR-011 §2.1 (extended from
   `VatNumber.of(Country, String)`). The `EnumMap<CountryCode, Pattern>`
   inside `VatNumber` is deleted. The Spanish / Portugal regex factories
   are deleted. Null-args remains the only failure mode (throws
   `InvalidVatNumberException`).
4. **`InvalidVatNumberException` becomes a null-args marker.** The
   `country` and `value` payload fields are removed; the exception still
   extends `DomainException` so the use-case's existing `catch` continues
   to translate it into `ErrorSincronizacion.ValidationError(...)` →
   HTTP 422.
5. **`SyncCustomerUseCaseImpl` gains a mandatory postal-code-lookup step
   between Map and Persist.** The flow becomes
   `Guard → Map → LocatePostalCode → Persist`. The lookup uses the
   billing-address country and the raw postal-code string from the DTO.
   On `Result.Error(NotFound)` or `Result.Error(Validation)` from
   `LocatePostalCodeUseCase`, the use case returns
   `ErrorSincronizacion.ValidationError("Postal code '<X>' no encontrado
   en el ERP Externo para el país '<Y>'")` → HTTP 422. On `Result.Ok`,
   the projection is discarded (the city is already supplied by Datom —
   per decision (b) above, the bridge does not re-validate). Framework
   exceptions (`DataAccessException` etc.) propagate to Spring's default
   handler → HTTP 500.
6. **DTOs do not change.** `CustomerIdentificationDto.countryCode` and
   `CustomerAddressDto.addressCountryCode` remain `String` on the wire;
   the existing Swagger `@Schema(description = "en formato alfa-2 (mayúsculas)",
   example = "ES")` annotations already describe the contract. The change
   is purely domain + infra.
7. **The `Country.code()` accessor name stays.** A rename to `isoCode()`
   or `alpha2()` was considered; rejected to keep the diff mechanical and
   the existing call sites in `WingestPostCodeQueryAdapter` and
   `CountryTest` unchanged in name.

---

## 3. Rationale

### 3.1 Why free-form alpha-2 over a closed enum

- **Datom is the gatekeeper.** Datom owns business validity. The bridge
  is a stateless pipe (ADR-001 §2.2). Adding a country to the bridge's
  closed enum requires a code change + redeploy + release coordination
  with Datom. Removing that requirement lets Datom roll out new countries
  without bridge involvement.
- **Adding countries shouldn't require a code change.** Italy is the first
  concrete case, but the same argument applies to every future fiscal
  jurisdiction. The bridge stays stateless.
- **The wire contract is already alpha-2.** `CustomerIdentificationDto`
  and `CustomerAddressDto` declare `example = "ES"` and the description
  says *"en formato alfa-2 (mayúsculas)"*. The Datom contract is alpha-2.
  The previous alpha-3 mapping was at odds with the wire contract since
  day one; this change finally aligns the VO with the wire.

### 3.2 Why drop VAT regex validation

- **Datom validates business validity.** Datom's UI is where the operator
  types the VAT; Datom's persistence layer is where it gets normalised.
  The bridge carrying its own VAT regex is duplicative.
- **Wingest is the next gate.** A malformed VAT will be rejected at
  insert time by Wingest, producing a real-world 422 / error from the
  ERP. The bridge cannot improve on that.
- **Compensating control.** The 422 on missing postal code (decision (5))
  catches more real-world sync failures than the VAT regex ever did:
  country → postal code resolution in Wingest is the actual bridge-side
  invariant.

### 3.3 Why the postal-code lookup is the SOLE invariant

- **The bridge is asked to write a Customer into Wingest.** Wingest is
  the destination. The bridge must verify that the destination accepts
  the inputs. Country and postal code are the two inputs Wingest rejects
  most often (the `poblacio` table does not cover every (country, postal)
  pair in Datom's universe).
- **The bridge is NOT asked to validate the customer.** Datom has
  already done that. The bridge would be second-guessing upstream
  decisions.
- **422 is the correct HTTP status for "destination rejected inputs".**
  It tells Datom "fix the data and retry". A 500 says "the bridge is
  broken"; that's wrong for a data-resolution failure.

---

## 4. Consequences

### 4.1 Positive

- **Italy works.** `Country("IT")` is valid. `SyncCustomerUseCase` will
  try the postal-code lookup for IT; if Wingest has IT in `poblacio`,
  the sync succeeds with 200. If it does not, the sync returns 422 with
  a clear message — still better than 500.
- **No code change for new countries.** Datom can add new fiscal
  countries without involving the bridge. France, Germany, Portugal
  additions all become transparent to the bridge code.
- **Cleaner error contract.** Malformed country → 422 with
  `InvalidCountryException`. Malformed VAT → no exception (carried
  silently). Missing postal code → 422 with `ValidationError`. Each
  failure mode has a distinct, actionable message.
- **One country type across the codebase.** `Country` is used by
  `CustomerIdentification`, `CustomerAddress`, `CustomerMapper`,
  `VatNumber`, `LocatePostalCodeUseCase`, the Wingest adapter, and
  tests. No more "fiscal vs metadata" confusion.

### 4.2 Negative (accepted)

1. **Loss of compile-time exhaustiveness for fiscal countries.**
   `CountryCode` was an enum, so `switch (countryCode)` was checked at
   compile time for `case ES, PT`. `Country` is a value type, so any
   future country-specific business rule must live in a **separate VO**
   (`EsVatNumber`, `PtVatNumber`, etc.) or in the use case. This is the
   intended trade-off — country-specific rules belong upstream in Datom
   or in a dedicated VO when they materialise.
2. **`VatNumber` no longer rejects malformed tax IDs at the bridge.**
   The bridge will write a malformed VAT into Wingest and let Wingest
   reject it. Mitigation: this is acceptable because (a) Wingest's own
   rejection is the authoritative check and (b) Datom's UI already
   validates the VAT before the sync request. If a future requirement
   demands bridge-side VAT format validation for a specific country, it
   belongs in a country-specific VO (`ItVatNumber` etc.), not in the
   generic `VatNumber` carrier.
3. **Any future country-specific business rule must live in a separate
   VO.** `Country` itself is intentionally minimal — it does not carry
   `isEuMember`, `requiresVat`, `defaultLanguage`, etc. Adding these
   properties to `Country` would re-create the closed-list coupling we
   just removed. The pattern is: domain logic for "Italy has VAT" lives
   in `ItVatRules` or similar; the VO stays a thin validated string.
4. **`InvalidVatNumberException` loses its payload.** The exception used
   to carry `(CountryCode country, String value)` for diagnostic
   messages. The reduction to a null-args marker means callers can't
   ask "which VAT was bad?". Acceptable because: (a) the only caller is
   `SyncCustomerUseCaseImpl.execute`, which translates it to a generic
   422 anyway; (b) malformed VAT is no longer a failure mode (decision 3).
5. **More 422s in production.** A sync that previously crashed with 500
   (because the country was unknown) now returns 422 (because the
   postal code for that country is missing in Wingest). Operationally,
   this is more correct but also more visible to Datom operators. Datom
   will need to track "422 postal-code missing" as a sync state and
   may need to surface it to ops.

---

## 5. Precedent correction

The archived `openspec/wingest_postal_codes/` change (2026-09-21)
**explicitly chose alpha-3** for the `Country` VO. The decision was made
after a documented debate (`openspec/wingest_postal_codes/explore.md`
§4.2) and is asserted in:

| File | Line(s) | Statement |
|---|---|---|
| `openspec/wingest_postal_codes/explore.md` | 127, 146, 185–186, 189–190, 229, 231, 377 | alpha-3 reasoning + alternatives to other files |
| `openspec/wingest_postal_codes/proposal.md` | 65, 102, 282, 291, 313 | *"Country.java — record VO record Country(String value) wrapping an alpha-3 ISO country code"* |
| `openspec/wingest_postal_codes/design.md` | 119, 121, 160–161, 234, 237–238, 536, 686, 695, 702, 706 | The full design rationale including the (now-inverted) alpha-3 contract |
| `openspec/wingest_postal_codes/spec.md` | 247, 249, 252 | The spec's ADDED Requirements mentioning alpha-3 ISO |
| `openspec/wingest_postal_codes/archive-report.md` | 87, 152, 176, 177 | The archive summary noting "ISO 3166 alpha-3 VO" |
| `Country.java` Javadoc (archived version) | header | *"ISO 3166-1 alpha-3 country code value object, plus the ISO 3166-1 numeric codes (e.g. 808)"* |

ADR-005 §"Reference-data projections" inherited the alpha-3 convention
implicitly (its reference-data section mentions `Country` in passing but
does not lock the format). `openspec/specs/postal-code-lookup/spec.md`
reads as "alpha-3" throughout its ADDED Requirements scenarios.

### 5.1 Why the alpha-3 decision was wrong

The archived `design.md` §10.2 line 702 explicitly says: *"handles both
numeric-padded and alpha-3 because it's never parsed as a number"* — this
was an inference from `@Column(length = 3)` on
`PostalCodesEntity.codpais` **without checking the actual cell contents in
live Wingest**.

The Wingest `poblacio` table has two country columns:

| Column | Shape | Role |
|---|---|---|
| `CODPAIS char(3)` | alpha-2 (`"ES"`, `"IT"`, `"PT"`) | **The column actually queried** by `WingestPostCodeQueryAdapter` |
| `CODPAIS3 char(3)` | alpha-3 (`"ESP"`, `"ITA"`, `"PRT"`) | NOT queried. Informational only. |

The archived change picked the wrong column. `@Column(length = 3)` was
read as "the values are 3 chars long" without checking the actual DDL.
The column **name** (`CODPAIS` vs `CODPAIS3`) was the unambiguous signal:
`CODPAIS` is the queried column, `CODPAIS3` is informational. The fixture
team inferred the content shape from the storage width without verifying
the live schema.

### 5.2 Precedence lesson

**In-repo fixtures are not authoritative for production DDL.** When a
column declaration is ambiguous between "alpha-N padded to char(M)" and
"alpha-M literally", the resolution requires either (a) live DDL
inspection, (b) DBA confirmation, or (c) reading existing prod data —
**not** inference from column metadata alone.

This lesson is captured here so that the next country-code-like decision
(Formas de pago, currency, language, etc.) starts with a DDL check, not a
fixture scan.

### 5.3 What changes downstream

- **ADR-005** (cross-ERP lookup convention): update §"Reference-data
  projections" to say *"Country VO accepts alpha-2 ISO 3166-1"*. Add a
  cross-reference to ADR-006.
- **ADR-003** (customer aggregate strategy): line 85 example flips
  `CountryCode country` → `Country country` in the illustrative
  `Contact` VO.
- **`docs/sdd-archive-customer_dto_to_domain.md`**: lines 54 and 125,
  the `CountryCode.valueOf` narrative becomes historical.
- **`openspec/specs/postal-code-lookup/spec.md`**: ADDED Requirements
  scenarios flip `Country('ESP')` → `Country('ES')`. A "Post-ADR-006"
  callout is added at the top.
- **`openspec/wingest_postal_codes/*`**: NOT rewritten in this change.
  The archived artifacts remain as the historical record of the decision
  being corrected. ADR-006 cites them.

---

## 6. Alternatives Considered

### 6.1 Alternative A — Keep `CountryCode` enum and add `IT`

**Rejected.** Adds Italy to the closed list. Doesn't fix the asymmetry
between `CustomerMapper.toDomain` (no IAE wrap → 500) and `CustomerAddress.of`
(IAE wrap → 422). Forces a code change + redeploy for every new country.
The closed-list posture contradicts the stateless-bridge design from
ADR-001 §2.2 and the bridge-as-validator-of-posts framing from §1.2.

### 6.2 Alternative B — Keep alpha-3 across the board; add alpha-2 → alpha-3 conversion in the adapter

**Rejected.** Means the bridge never speaks Datom's wire contract directly;
it always translates. Every payload field on every future endpoint (Datom
will add more country-like fields) needs an adapter-level conversion.
Doubling the type system in the bridge is more complex than letting the
VO accept what Datom sends. Also: if the customer module's `CountryCode`
is still alpha-2 (as it is today — fiscal countries are stored as the
2-char code in Datom), then alpha-2 lives in both modules' payloads; the
adapter-conversion approach just shuffles where the translation happens.

### 6.3 Alternative C — Drop country-code validation entirely; treat as opaque string

**Rejected.** Removes the format check (`[A-Z]{2}`) which still has
value: it catches malformed input early (e.g. `"ITA"` or `"X"` or
`null`) with a clear 422 before the postal-code lookup runs. Without the
format check, the lookup would receive garbage and either crash or
return NotFound for the wrong reason. The format check is cheap and
gives the operator a precise error.

### 6.4 Alternative D — Validate format AND check against a static list of "ISO 3166-1 alpha-2 codes" loaded from a resource

**Rejected.** Reintroduces a closed list. The whole point of this ADR is
that the bridge does not own the country taxonomy. A 200-entry resource
file shipped with the bridge would still need maintenance every time ISO
adds a country, and would still need version-coordination with Datom.

---

## 7. Cross-references

- **ADR-001 §2.2** (bridge is stateless) — the architectural frame
  this ADR extends. The bridge does not own business validity.
- **ADR-001 §2.4** (`Result<T, ErrorSincronizacion>`) — the error model
  the use case continues to follow. `ValidationError` → 422 is the
  semantic for "destination rejected inputs".
- **ADR-002 §5** (Clean Architecture three-layer split) — confirms that
  the domain change here (delete `CountryCode`, reduce `VatNumber`,
  refine `Country`) is in `domain/valueobjects/` and `domain/exception/`,
  with no Spring / JPA imports. The infrastructure changes are limited
  to `CustomerMapper.java` (application layer, no Spring) and
  `CustomerConfiguration.java` (infrastructure layer, one-line constructor
  change).
- **ADR-005 §"Reference-data projections"** — the section that
  previously inherited the alpha-3 convention. Updated by this change
  to alpha-2; cross-reference to ADR-006 added.
- **ADR-011** (2026-10-02) — extends this ADR's posture: `Country` gains
  a `name` field for round-trip (relaxing §4.2(3)); `PhoneNumber` no
  longer carries a country (the E.164 prefix encodes it implicitly);
  `VatNumber` argument reduced from `Country` to `CountryCode`.
- **`openspec/wingest_postal_codes/` (archived 2026-09-21)** — the
  change whose alpha-3 decision this ADR supersedes. See §5 for the
  precedent correction.
- **`openspec/change_contry_code_to_string/` (this change)** — the SDD
  change that implements this ADR's decisions end-to-end. The proposal
  mirrors the ADR's decisions and the spec phase will codify the
  invariants in `openspec/changes/change_contry_code_to_string/specs/`.
- **AGENTS.md §4.2** (mandatory Swagger annotations) — the existing
  `@Schema(description = "en formato alfa-2 (mayúsculas)", example = "ES")`
  on `CustomerIdentificationDto.countryCode` and
  `CustomerAddressDto.addressCountryCode` already declares the wire
  contract this ADR aligns the VO with.
- **SPEC.md RF-4** (Customer Synchronization) — the requirement this
  ADR serves. RF-4 says the bridge synchronises Datom customers with the
  External ERP; the bridge's job is to land the data, not to question
  Datom's country taxonomy.

---

*End of ADR-006. Status: accepted (`change_contry_code_to_string` archived 2026-09-30).*
