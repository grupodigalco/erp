# Spec: `payment-method-lookup`

> **Capability**: `payment-method-lookup` (introduced by `wingest_payment_methods` 2026-09-25)
>
> **Cross-module consumers**: RF-4 (customer), RF-5 (provider),
> RF-7 / RF-7b / RF-7c (sales delivery notes), RF-8 / RF-8b / RF-8c
> (purchase delivery notes). Each consumer change injects
> `LocatePaymentMethodUseCase` to resolve a Datom-supplied
> payment-method name to the Wingest `FORPAG char(2)` code at sync time.
>
> **Source of truth (per-change delta, DRAFT before archive)**:
> `openspec/wingest_payment_methods/specs/payment-method-lookup/spec.md`.
>
> **Architectural anchors**:
> - AGENTS.md §2.1 — **reference-data projection exception clause** (ports for
>   external reference-data reads may return projection types from
>   `infrastructure/external/projection/`).
> - `docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md`
>   §"Reference-data projections" + §6 (review criteria — payment methods
>   listed as the second qualifying cross-module subtree).
> - `skills/clean-architecture/SKILL.md` §5 — reference-data projection
>   pattern + 8/8 scoring pass band.
> - `docs/requirements/SPEC.md` §"Auxiliary Tables" — payment methods
>   enumerated alongside postal codes as a cross-module reference-data lookup.
>
> **Strategic context**: Wingest is a tactical patch; SQLpyme replaces it
> later. Domain + port + projection + use case MUST be ERP-agnostic; all
> Wingest-specific ugliness (`char(2)` PK, `varchar(100)` collation, `bit`
> flag, `findFirstByDesIgnoreCase` derived query, the two-layer trim
> pattern) lives entirely inside the adapter. SQLpyme-readiness is
> explicit: a future REST-based `ExternalPaymentMethodQuery`
> implementation will deliver the same single-method contract with no
> changes to the projection, the port, or the use case.

---

## ADDED Requirements

### Requirement: Single-step payment-method lookup

The system SHALL provide a use case
`LocatePaymentMethodUseCase.locate(name)` that, given a non-blank
payment-method name, returns the matching `PaymentMethodProjection`
record (`forpag`, `des`, `recimp`) for the row in the `forpag` table
whose `DES` matches the input (case-insensitive — see
REQ-PML-3). The use case MUST delegate the lookup to the
`ExternalPaymentMethodQuery` port via the single method
`findByName(String name)`. When the port returns
`Optional.of(projection)`, the use case MUST return
`Result.ok(projection)` immediately. When the port returns
`Optional.empty()`, the use case MUST return
`Result.error(PaymentMethodError.NotFound(name))` carrying the
requested name verbatim. When `name == null` or `name.isBlank()`, the
use case MUST return `Result.error(PaymentMethodError.Validation(...))`
WITHOUT invoking the port.

The port `ExternalPaymentMethodQuery` SHALL declare exactly ONE method
`Optional<PaymentMethodProjection> findByName(String name)`. The port's
parameter type MUST be `java.lang.String`; the return type MUST be
`java.util.Optional<PaymentMethodProjection>`; no `Result` wrapper,
no `throws` clause, no JPA / JDBC / HTTP types in the signature.

The use case's input type is raw `String` (no domain VO). The use
case validates non-blank before delegating; the port does not see a
`PaymentMethod` VO wrapper.

**Rationale.** Customer, supplier, sales-delivery-note and
purchase-delivery-note synchronisation (RF-4, RF-5, RF-7, RF-8) all
need to populate the `FORPAG char(2)` sink column from a Datom-supplied
name. The capability is the read-only bridge between Datom's name and
Wingest's code. **The single-step shape mirrors `LocatePostalCodeUseCase`
at the architecture level (orthogonal port + Spring-free use case) but
with one port method instead of three** — the `forpag` table has no
dirty-data variant on `DES` (no `E`-letter prefix, no `char(N)`
padding, no LIKE-style ambiguity), so no cascade is needed. ADR-005
§"Reference-data projections" governs the projection placement and the
port-returns-`Optional<Projection>` shape.

#### Scenario: Hit returns Ok with single port invocation

- **GIVEN** a row in the `forpag` table with `DES='30-day Receipt'`,
  `FORPAG='00'` and `RECIMP=true`
- **WHEN** `locatePaymentMethod("30-day Receipt")` is invoked
- **THEN** the use case returns
  `Result.ok(PaymentMethodProjection("00", "30-day Receipt", true))`
- **AND** the port was invoked exactly ONCE, with
  `findByName("30-day Receipt")`, returning `Optional.of(projection)`

#### Scenario: Miss returns NotFound carrying the requested name

- **GIVEN** NO row exists in `forpag` with `DES` matching
  `"Obsolete Payment Method"` (any case)
- **WHEN** `locatePaymentMethod("Obsolete Payment Method")` is invoked
- **THEN** the use case returns
  `Result.error(PaymentMethodError.NotFound("Obsolete Payment Method"))`
- **AND** the port was invoked exactly ONCE, with
  `findByName("Obsolete Payment Method")`, returning `Optional.empty()`
- **AND** no other port method is invoked (there is no fallback)

#### Scenario: Null / blank / empty name short-circuits to Validation

- **WHEN** `locatePaymentMethod(null)`, or
  `locatePaymentMethod("")`, or `locatePaymentMethod("   ")` (whitespace,
  `String.isBlank() == true`) is invoked
- **THEN** the use case returns
  `Result.error(PaymentMethodError.Validation("paymentMethod name is required"))`
- **AND** the port `ExternalPaymentMethodQuery.findByName(...)` is NOT
  invoked (verified via `Mockito.verify(query, never()).findByName(any())`)

#### Scenario: Name is passed verbatim (no trim, no normalisation)

- **GIVEN** the input name has leading / trailing whitespace
  `" 30-day Receipt "` and is non-blank
- **WHEN** the use case delegates to the port
- **THEN** the port receives the raw input verbatim — the use case does
  NOT trim, does NOT lowercase / uppercase, does NOT mutate the input
- **AND** case-folding happens entirely inside the adapter's
  `findFirstByDesIgnoreCase` Spring Data derived query (REQ-PML-3)

---

### Requirement: Case-insensitive lookup (`IgnoreCase` semantics)

The lookup SHALL be case-insensitive with respect to the `DES` value.
Concretely: `findByName("bank transfer")`, `findByName("Bank Transfer")`,
`findByName("BANK TRANSFER")`, and `findByName("bAnK TrAnSfEr")` SHALL
all match a row whose `DES='Bank transfer'` (any casing). The match
MUST be applied by the Wingest adapter via Spring Data's derived query
`findFirstByDesIgnoreCase(String des)`. No case-folding happens at the
use-case layer; no `toLowerCase()` / `toUpperCase()` happens on the
`String name` argument.

**Rationale.** Production MSSQL uses collation
`SQL_Latin1_General_CP1_CI_AS` (case-insensitive) by default; Datom may
send any casing of a payment-method name; the bridge MUST accept all
of them without rejecting on case mismatch.
`findFirstByDesIgnoreCase` is Spring Data's idiomatic expression of
`WHERE UPPER(des) = UPPER(?)` across dialects — the same precedent used
by `WingestPostCodeQueryAdapter`. The raw `String` flows through
unchanged so the use case stays domain-agnostic.

---

### Requirement: Projection shape — exactly 3 fields, additive widening

The `PaymentMethodProjection` record SHALL contain exactly three
components, in this order:

1. `String forpag` — the Wingest payment-method code (`char(2)`,
   trimmed on read by Hibernate's default `StringType` plus the
   defensive `safeTrim` in the mapper).
2. `String des` — the payment-method name (`varchar(100)`).
3. `boolean recimp` — the imputation flag (`bit`).

The record MUST NOT expose any other fields. Widening the record
later (adding new components for downstream consumers) SHALL be a
non-breaking change to the consumer contract: existing code that
destructures the first three components keeps working; new consumers
read the new components.

**Rationale.** Three fields is the minimum that delivers the bridge's
current need (`FORPAG` to write into the sink column, `DES` to
round-trip-validate the input, `RECIMP` to forward to downstream
invoice defaults — included preemptively per the 2026-09-22 user
confirmation). The `record` type is inherently additive: adding a
fourth component does not break the existing component order or types.
Mirrors `PostalCodeProjection`'s 5-field shape (T-C9 of
`wingest_postal_codes`) — the projection is the literal row shape of
the external ERP, no VO wrappers, no validation in the projection's
compact constructor (the use case owns the input validation only).

---

### Requirement: No write operations against `forpag`

The port `ExternalPaymentMethodQuery` SHALL expose only read-only
methods. The Spring Data repository `PaymentMethodsJpaRepository`
(wingest adapter dependency) MUST extend `JpaRepository` for read
access only. No `save(...)`, `saveAll(...)`, `delete(...)`,
`deleteAll(...)`, `deleteById(...)` or `flush()` call site MUST exist
in `shared/.../infrastructure/external/wingest/paymentmethods/` or in
any test that targets production code. The mapper
`PaymentMethodsEntityMapper` exposes `toProjection` only — no
`toJpa`. The projection record has no setter (`record` is immutable
by language contract).

**Rationale.** The `forpag` table is **external reference data**: the
bridge does not own it, does not validate it for business rules, and
does not modify it. ADR-005 §"Reference-data projections" gates the
pattern on "Does the bridge CREATE the data? No" and "Does the bridge
MODIFY the data? No" — both gates are met by construction (projection
type + read-only Spring Data inheritance). A write operation here
would be a silent-domain-corruption risk (the bridge mutating
external accounting master data), so the prohibition is at the **type
system** level (immutable record + read-only Spring Data methods)
rather than relying on developer discipline.

---

### Requirement: JPA entity EXCLUDES `uts`, `TS`, `IDRECNO`

The JPA mirror `PaymentMethodsEntity` MUST expose exactly three
columns from the Wingest `forpag` table: `FORPAG` (natural PK,
`char(2)`), `DES` (`varchar(100)`), and `RECIMP` (`bit`). The entity
MUST NOT declare JPA fields for `uts`, `TS`, or `IDRECNO` — these
Wingest-side metadata columns are not part of the bridge's view of
the row and must stay invisible to the projection. The `@Id`
annotation MUST be on `FORPAG` (natural PK, mirroring the DDL's
`PRIMARY KEY (FORPAG)`). The `FORPAG` field is trimmed on read by
Hibernate's default `StringType` at the JDBC boundary plus the
defensive `safeTrim` in the mapper (the `@Convert(TrimmedStringConverter)`
annotation is intentionally **not** applied because Hibernate 7.4
forbids `@Convert` on `@Id`-annotated fields — the two-layer trim
pattern replaces it).

**Rationale.** `uts` / `TS` / `IDRECNO` are Wingest-internal
bookkeeping (audit timestamp, row id) with no business meaning for
the bridge. Including them would inflate the projection's surface
area (REQ-PML-4's "exactly three components" guarantee) and force
SQLpyme-implementers to mirror them unnecessarily. The precedent is
locked by `PostalCodesEntity` which projects 5 of 8 columns in
`poblacio` and explicitly excludes the rest.

---

### Requirement: H2 `MODE=MSSQLServer` test profile; no production DataSource wiring

The integration test `PaymentMethodsEntityMappingIT` MUST run against
an H2 in-memory database with `MODE=MSSQLServer` (the test profile
already shipped by `wingest_postal_codes`). The test MUST exercise:
(a) round-trip of all three columns; (b) `RECIMP=true` and `RECIMP=false`
both round-tripping; (c) case-insensitive match (REQ-PML-3); (d) the
entity has zero fields named `uts` / `TS` / `IDRECNO`. No Testcontainers
MSSQL container, no `@ConditionalOnProperty`, no `application-wingest.yml`,
no `WingestPaymentMethodQueryDataSourceConfig` MUST be introduced by
this change. The adapter MUST ship as a plain `@Component` (no
conditional) so unit + IT tests can wire it directly via `@DataJpaTest`.
Production DataSource wiring is the deferred `wingest-payment-methods-adapter`
follow-up change.

**Rationale.** AGENTS.md §6.2 records that MSSQL is **not yet wired**
for production use; H2 `MODE=MSSQLServer` is the precedent-managed
test profile for all Wingest-touching integration tests. Mirroring
that profile keeps the test stack stable across the two
`shared/` reference-data subtrees (postal-codes + payment-methods).

---

### Requirement: Spring Data derived query — adapter never composes SQL

The Wingest adapter `WingestPaymentMethodQueryAdapter.findByName(name)`
MUST delegate to the Spring Data derived method
`PaymentMethodsJpaRepository.findFirstByDesIgnoreCase(String des)`.
The adapter MUST NOT compose SQL fragments, JPQL, native queries, or
`LIKE` clauses; in particular, no `@Query` annotation, no `EntityManager`
`createQuery(...)` call, no `nativeQuery=true`, no string concatenation
of `LIKE` patterns, and no manual `WHERE UPPER(des) = UPPER(:des)` may
appear in the adapter body. A reflection-based test
(`adapterNeverComposesSql`) MUST walk the adapter class's declared
methods and assert: (a) zero declared methods carry `@Query`; (b) zero
methods have a body containing `"SELECT"`, `"LIKE"`, `"UPPER("`,
`"createQuery"`, `"createNativeQuery"`; (c) the `repository` field
type is a Spring Data interface (not JDBC / EntityManager).

**Rationale.** This is the **adapter-boundary discipline** locked by
ADR-005 §3 and the clean-architecture skill §5 worked example. The
test stays trivially green here because the only Spring Data method
the adapter calls is the derived query, which Spring Data translates
internally — no JPQL string appears in the adapter code, no `LIKE`
for `E`-letter prefix fallback exists (the `forpag` table has no
`E`-letter variant), and no case-folding via `UPPER()` happens in the
adapter body (the `IgnoreCase` keyword in the derived query name is
the only SQL-shaped construct, and it lives inside Spring Data's
derived-query translator, not in the adapter code).

---

## Out of Capability Scope

- **Cross-module consumer wiring** (RF-4 customer, RF-5 provider, RF-7
  sales, RF-8 purchasing): the four `Sync*UseCaseImpl` flows that
  inject `LocatePaymentMethodUseCase` to populate the `FORPAG` sink
  column are deferred to per-module follow-up changes (parallel to
  `wingest-postal-codes-adapter`).
- **Production DataSource wiring**: no `application-wingest.yml`, no
  `WingestPaymentMethodQueryDataSourceConfig`, no `@ConditionalOnProperty`
  annotation. Deferred to `wingest-payment-methods-adapter`.
- **SQLpyme adapter**: the REST-based `ExternalPaymentMethodQuery`
  implementation for the SQLpyme ERP is a separate change. Same
  single-method port; completely different adapter implementation.
- **Write operations against `forpag`**: no `save(...)`, no
  `delete(...)`, no `@Modifying` query. Reference-data lookup is
  read-only.
- **REST exposure of the use case**: no `@RestController`, no
  `@Tag(name="payment-method-lookup")`, no `@Operation`, no Swagger
  annotations. The use case is purely an internal cross-module
  collaborator; downstream consumers inject it via constructor
  injection. AGENTS.md §4 (mandatory Swagger) does NOT apply because
  there is no HTTP endpoint to document.
- **A `FormaPago` / `PaymentMethod` domain VO** in
  `shared/domain/valueobjects/`: a future change may introduce one to
  represent Datom's payment-method concept as a domain type. **No
  collision**: the projection is `PaymentMethodProjection` (in
  `infrastructure/external/projection/`), the port is `ExternalPaymentMethodQuery`,
  the use case is `LocatePaymentMethodUseCase`. ADR-005 §6 explicitly
  separates domain types from reference-data projections.
- **Cascading-fallback lookup** (`E`-letter variant, prefix matching,
  country-only step). The `forpag` table has no dirty-data variant on
  `DES` — single-step lookup suffices. The capability name intentionally
  lacks a "cascading" qualifier, unlike `Cascading-fallback postal-code
  lookup`.

---

## Migration / Archive Notes

Promoted from
`openspec/wingest_payment_methods/specs/payment-method-lookup/spec.md`
by `sdd-archive` on 2026-09-25. The per-change delta spec remains the
authoritative record of the Spanish Given/When/Then scenarios and the
implementation-time rationale blocks; this canonical spec is the
narrative summary that future delta specs (`ADDED` / `MODIFIED` /
`REMOVED` / `RENAMED`) compose against.

The capability name (`payment-method-lookup`) is intentionally parallel
to `postal-code-lookup`: lowercase, kebab-case, hyphen-separated, no
ERP prefix, no cascade qualifier. Future third-party changes (e.g.
`payment-method-write` for managing `forpag` rows directly) should
follow the same naming convention and live under their own capability
folder.

---

*Canonical reference-data lookup spec. Second capability in `shared/` after
`postal-code-lookup`. ERP-agnostic by construction; Wingest-specific
behaviour confined to the adapter.*
