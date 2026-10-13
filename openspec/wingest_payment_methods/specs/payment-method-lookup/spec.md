# Spec: `payment-method-lookup`

> **Capability**: `payment-method-lookup` (introduced by `wingest_payment_methods`)
> **Change**: `wingest_payment_methods`
> **Status**: DRAFT
> **Created**: 2026-09-25
> **Source of truth**: `openspec/specs/postal-code-lookup/spec.md`
> **Architectural anchors**: AGENTS.md §2.1 (reference-data projection exception clause), ADR-005 §"Reference-data projections" + §6 (payment methods listed as second qualifying cross-module subtree), `skills/clean-architecture/SKILL.md` §5, SPEC.md §"Auxiliary Tables".

---

## Purpose

Add an ERP-agnostic read-only lookup capability that, given a payment-method
name (e.g. `"30-day Receipt"`, `"Bank transfer"`), returns the Wingest
`FORPAG` code (`char(2)`) plus the row's `DES` (`varchar(100)`) and `RECIMP`
flag (`bit`). The capability lives in the `shared/` module because it will be
consumed by at least four business modules — `customer` (RF-4), `provider`
(RF-5), `sales` (RF-7 / RF-7b / RF-7c) and `purchasing` (RF-8 / RF-8b /
RF-8c) — when their sync flows populate the `FORPAG char(2)` sink column
from Datom-supplied data. The port uses domain / standard-library types only;
all Wingest-specific ugliness (`char(2)` PK, `varchar(100)` collation,
`bit` flag, the `findFirstByDesIgnoreCase` derived query) lives entirely
inside the Wingest adapter. A future SQLpyme adapter (or any other ERP) can
implement the same single-method port with no changes to the projection, the
port or the use case. This is a tactical patch to keep the Wingest
integration working while SQLpyme (the future ERP with a proper
payment-methods REST endpoint) is rolled out — the precedent for which is
already locked by `wingest_postal_codes` and ADR-005.

---

## ADDED Requirements

### Requirement: REQ-PML-1 — Lookup-by-name returns projection when `DES` exists (happy path)

**Behavior**: `req-payment-method-lookup-lookup-exists`

The system SHALL provide a use case
`LocatePaymentMethodUseCase.locate(name)` that, given a non-blank
payment-method name, returns the matching `PaymentMethodProjection` record
(`forpag`, `des`, `recimp`) for the row in the `forpag` table whose `DES`
matches the input (case-insensitive, see REQ-PML-3). The use case MUST
delegate the actual lookup to the `ExternalPaymentMethodQuery` port via the
single method `findByName(String name)`. When the port returns
`Optional.of(projection)`, the use case MUST return
`Result.ok(projection)` immediately, without retrying or invoking any other
port method.

### Scenario: Hit returns Ok with single port invocation

- **GIVEN** a row in the `forpag` table with `DES='30-day Receipt'` and
  `FORPAG='00'` and `RECIMP=true`
- **WHEN** `locatePaymentMethod("30-day Receipt")` is invoked
- **THEN** the use case returns
  `Result.ok(PaymentMethodProjection("00", "30-day Receipt", true))`
- **AND** the port was invoked exactly ONCE, with
  `findByName("30-day Receipt")`, returning `Optional.of(projection)`
- **AND** no other port method is exposed (the port declares exactly one
  method — see REQ-PML-5)

### Scenario: Hit on a different row returns its own forpag and recimp

- **GIVEN** a row in the `forpag` table with `DES='Bank transfer'`,
  `FORPAG='01'` and `RECIMP=false`
- **WHEN** `locatePaymentMethod("Bank transfer")` is invoked
- **THEN** the use case returns
  `Result.ok(PaymentMethodProjection("01", "Bank transfer", false))`
- **AND** the `RECIMP` boolean returned matches the row exactly (false,
  not coerced to true)

### Rationale

Customer, provider, sales-delivery-note and purchase-delivery-note
synchronisation (RF-4, RF-5, RF-7, RF-8) all need to populate the
`FORPAG char(2)` sink column from a Datom-supplied name; the lookup is the
read-only bridge between Datom's name and Wingest's code. The single-step
shape mirrors `LocatePostalCodeUseCase` precedent at the architecture level
(orthogonal ports + Spring-free orchestrator) but with **one port method
instead of three** — the `forpag` table has no dirty-data variant on `DES`
(no `E`-letter prefix, no `char(N)` padding), so no cascade is needed.
ADR-005 §"Reference-data projections" is the governing authority for the
projection-in-`infrastructure/external/projection/` placement and the
port-returns-`Optional<Projection>` shape.

---

### Requirement: REQ-PML-2 — Lookup-by-name returns `Error(NotFound)` when `DES` does not exist

**Behavior**: `req-payment-method-lookup-lookup-missing`

The system SHALL return `Result.error(PaymentMethodError.NotFound(name))`
when the `ExternalPaymentMethodQuery.findByName(name)` port returns
`Optional.empty()`. The use case MUST NOT retry, MUST NOT fall back to a
default payment method, and MUST NOT invoke any other port method (the
port declares exactly one). The `NotFound` variant of `PaymentMethodError`
SHALL carry the requested `name` so the HTTP layer can surface it in the
error response. The use case MUST invoke the port exactly once before
returning.

### Scenario: Miss returns NotFound carrying the requested name

- **GIVEN** NO row exists in `forpag` with `DES` matching
  `"Obsolete Payment Method"` (any case)
- **WHEN** `locatePaymentMethod("Obsolete Payment Method")` is invoked
- **THEN** the use case returns
  `Result.error(PaymentMethodError.NotFound("Obsolete Payment Method"))`
- **AND** the port was invoked exactly ONCE, with
  `findByName("Obsolete Payment Method")`, returning `Optional.empty()`
- **AND** no other port method is invoked (there is no fallback)

### Scenario: Miss does not silently pick a similar payment method

- **GIVEN** rows exist in `forpag` with `DES='Bank transfer'` and
  `DES='Bank transfers'` (trailing `s`) but NO row for
  `'Bank tranfer'` (transposed letters)
- **WHEN** `locatePaymentMethod("Bank tranfer")` is invoked
- **THEN** the use case returns `Result.error(PaymentMethodError.NotFound)`
- **AND** the use case does NOT pick `'Bank transfer'` or `'Bank
  transfers'` — there is no `LIKE` fallback, no similarity heuristic

### Rationale

`NotFound` is a legitimate business outcome (the operator supplied a
payment-method name the external ERP does not know), distinct from a
framework failure (JDBC down). Returning it explicitly via `Result.error`
lets the HTTP layer translate it to HTTP 422 with a diagnostic message
(`"forma de pago 'X' no existe en el ERP Externo"`), parallel to the
`PostalCodeError.NotFound` precedent. Silently picking a "similar"
payment method would be unsafe: the wrong `FORPAG` code would land in the
`clientes` / `proveedores` / delivery-note tables and corrupt downstream
accounting.

---

### Requirement: REQ-PML-3 — Lookup is case-insensitive (`IgnoreCase` semantics)

**Behavior**: `req-payment-method-lookup-case-insensitive`

The lookup SHALL be case-insensitive with respect to the `DES` value.
Concretely: `findByName("bank transfer")`, `findByName("Bank Transfer")`,
`findByName("BANK TRANSFER")` and `findByName("bAnK TrAnSfEr")` SHALL all
match a row whose `DES='Bank transfer'` (any casing). The case-insensitive
match MUST be applied by the Wingest adapter via Spring Data's derived
query `findFirstByDesIgnoreCase(String des)` — no case-folding happens at
the use-case layer, no `toLowerCase()` / `toUpperCase()` happens on the
`String name` argument. The use case passes the raw `String` straight to
the port. The derived query MUST translate to a SQL expression that
performs a case-insensitive equality test on `DES` on the configured
Hibernate dialect (H2 `MODE=MSSQLServer` for tests).

### Scenario: Lowercase query matches stored-uppercase row

- **GIVEN** a row in `forpag` with `DES='BANK TRANSFER'` (uppercase)
- **WHEN** `locatePaymentMethod("bank transfer")` is invoked
- **THEN** the use case returns
  `Result.ok(PaymentMethodProjection("01", "BANK TRANSFER", ...))`
- **AND** the use case did NOT modify the argument — the port received
  `"bank transfer"` as-is, not `"BANK TRANSFER"`

### Scenario: Mixed-case query matches stored titlecase row

- **GIVEN** a row in `forpag` with `DES='30-day Receipt'` (titlecase)
- **WHEN** `locatePaymentMethod("30-DAY Receipt")` is invoked
- **THEN** the use case returns `Result.ok(...)` with the data from that
  row
- **AND** the matching happens because the adapter's
  `findFirstByDesIgnoreCase` translates to a case-insensitive comparison
  on the H2 `MODE=MSSQLServer` IT profile

### Rationale

Production MSSQL uses collation `SQL_Latin1_General_CP1_CI_AS`
(case-insensitive) by default; Datom may send any casing of a
payment-method name; the bridge MUST accept all of them without rejecting
on case mismatch. `findFirstByDesIgnoreCase` is Spring Data's
idiomatic expression of "WHERE UPPER(des) = UPPER(?)" across dialects —
the same precedent used by `WingestPostCodeQueryAdapter` for the
postal-code `E`-letter fallback (`postal-code-lookup` capability, REQ
`Cascading-fallback postal-code lookup`). The raw `String` flows through
unchanged so the use case stays domain-agnostic — no `toUpperCase()` in
the use case means a future SQLpyme adapter that *is* case-sensitive
receives the original input and can decide for itself.

---

### Requirement: REQ-PML-4 — Projection contains exactly `FORPAG char(2)`, `DES varchar(100)`, `RECIMP bit`

**Behavior**: `req-payment-method-lookup-projection-shape`

The `PaymentMethodProjection` record SHALL contain exactly three
components, in this order:

1. `String forpag` — the Wingest payment-method code (`char(2)` in the
   `forpag` table; trimmed on read by `TrimmedStringConverter`).
2. `String des` — the payment-method name (`varchar(100)`).
3. `boolean recimp` — the imputation flag (`bit` in the `forpag` table).

The record MUST NOT expose any other fields. Widening the record later
(adding new components for downstream consumers such as provider or sales
modules) SHALL be a non-breaking change to the consumer contract: existing
code that destructures the first three components keeps working; new
consumers read the new components. The component order and types SHALL
remain stable across the lifetime of the capability.

### Scenario: Projection has exactly three components in the documented order

- **GIVEN** the `PaymentMethodProjection` record source file
- **WHEN** its declaration is inspected (e.g. via `javap` or `grep`)
- **THEN** exactly three components appear: `String forpag`,
  `String des`, `boolean recimp`
- **AND** the components appear in the documented order
  (`forpag`, `des`, `recimp`)
- **AND** no JPA / Spring annotations appear on the projection record
  itself (it lives in `infrastructure/external/projection/`, but it is a pure
  data carrier, not an entity)

### Scenario: Widening the record is non-breaking

- **GIVEN** a future change adds a fourth component (e.g. `String
  ibanFormat`) to `PaymentMethodProjection`
- **AND** existing tests destructure the first three components
  positionally or by name
- **WHEN** those existing tests are re-run
- **THEN** they continue to pass without modification (record components
  are accessed by name, not by index)

### Rationale

Three fields is the minimum that delivers the bridge's current need
(`FORPAG` to write into the sink column, `DES` to round-trip-validate the
input, `RECIMP` to forward to downstream invoice defaults — included
preemptively per the 2026-09-22 user confirmation). The `record` type is
inherently additive: adding a fourth component does not break the
existing component order or types. Mirrors `PostalCodeProjection`'s 5-field
shape (T-C9 of `wingest_postal_codes`) — the projection is the literal
row shape of the external ERP, no VO wrappers, no validation in the
projection's compact constructor (the use case owns the input validation
only).

---

### Requirement: REQ-PML-5 — Port returns `Optional<Projection>`; use case lifts to `Result<Projection, Error>`; SQLpyme-ready

**Behavior**: `req-payment-method-lookup-port-use-case-split`

The system SHALL split the lookup across two layers per the
reference-data-projection exception clause (AGENTS.md §2.1 + ADR-005
§"Reference-data projections"):

- The port `ExternalPaymentMethodQuery` SHALL declare exactly ONE
  method: `Optional<PaymentMethodProjection> findByName(String name)`.
  The port's parameter type MUST be `java.lang.String`; the return type
  MUST be `java.util.Optional<PaymentMethodProjection>`; no `Result`
  wrapper, no `throws` clause, no JPA / JDBC / HTTP types in the
  signature.
- The use case `LocatePaymentMethodUseCase.locate(String name)` SHALL
  return `Result<PaymentMethodProjection, PaymentMethodError>`. The use
  case MUST lift the port's `Optional.empty()` into
  `Error(NotFound(name))` and `Optional.of(p)` into `Ok(p)`.

The split MUST protect the future swap to a SQLpyme (REST-based)
adapter: a SQLpyme `ExternalPaymentMethodQuery` implementation SHALL be
able to implement the single method via one REST call + Java
post-filter, with no change to the projection, the use case, or the
existing Wingest adapter.

### Scenario: Port signature exposes only domain / standard-library types

- **GIVEN** the `ExternalPaymentMethodQuery` interface
- **WHEN** its source file is inspected (e.g. `grep` over imports +
  signature lines)
- **THEN** the only types in the signature are `java.lang.String` (in)
  and `java.util.Optional` + `PaymentMethodProjection` (out)
- **AND** no `import org.springframework.*` or
  `import jakarta.persistence.*` line appears in the port file
- **AND** no `@Query`, `@Repository`, `@Component` annotation appears on
  the port interface itself
- **AND** the port declares exactly one method (`findByName`) — verified
  by `grep -c 'Optional<PaymentMethodProjection>'`

### Scenario: Use case lifts Optional to Result

- **GIVEN** `LocatePaymentMethodUseCaseImpl` is invoked with name
  `"30-day Receipt"`
- **AND** the port returns `Optional.of(projection)`
- **WHEN** the use case handles the result
- **THEN** the use case returns `Result.ok(projection)`
- **AND** the use case did NOT return `Optional.of(projection)` directly
  (the contract is `Result`, not `Optional`)

### Scenario: Use case lifts Optional.empty to Error(NotFound)

- **GIVEN** `LocatePaymentMethodUseCaseImpl` is invoked with name
  `"Unknown"`
- **AND** the port returns `Optional.empty()`
- **WHEN** the use case handles the result
- **THEN** the use case returns
  `Result.error(PaymentMethodError.NotFound("Unknown"))`
- **AND** the use case did NOT return `Optional.empty()` directly

### Rationale

The split is the operational encoding of ADR-005 §"Why ports do NOT wrap
reference-data reads in `Result<T, E>`". Framework failures (JDBC down,
JPA exception) propagate as unchecked exceptions from the adapter through
the port — the HTTP layer's `@RestControllerAdvice` chain translates
them. The use case's job is to lift the **business** outcome
(`Optional.empty()` = "not found in the reference table") into a typed
`Error(NotFound)` so consumers can distinguish it from "the database is
down". The single-method port shape is the SQLpyme-readiness contract:
the future REST adapter implements `findByName(name)` with one HTTP call
+ a `.filter(p -> p.des().equalsIgnoreCase(name)).findFirst()` in Java.
The cascade-lives-in-the-use-case precedent is locked by
`LocatePostalCodeUseCaseImpl` (the postal-code use case orchestrates
the 3-step cascade, not the port).

---

### Requirement: REQ-PML-6 — No write operations against `forpag` are exposed

**Behavior**: `req-payment-method-lookup-read-only`

The port `ExternalPaymentMethodQuery` SHALL expose only read-only methods.
The Spring Data repository `PaymentMethodsJpaRepository` (which the Wingest
adapter delegates to) MUST extend `JpaRepository` for read access only;
no `save(...)`, `saveAll(...)`, `delete(...)`, `deleteAll(...)`,
`deleteById(...)` or `flush()` call site MUST exist in
`shared/.../infrastructure/external/wingest/paymentmethod/` or in any
test that targets production code. The adapter and repository MUST NOT
expose any mutating operation, even as a side-channel. The projection
record MUST NOT carry a setter (records do not have setters; the contract
is enforced by the `record` type itself).

### Scenario: Port interface declares no write methods

- **GIVEN** the `ExternalPaymentMethodQuery` interface source file
- **WHEN** the file is inspected for method signatures
- **THEN** the only declared method is
  `Optional<PaymentMethodProjection> findByName(String name)`
- **AND** no method named `save`, `update`, `delete`, `create`,
  `insert`, `upsert`, `merge`, `persist` or `remove` appears in the port
  interface
- **AND** the port interface inherits no mutating method from a base
  interface or default method

### Scenario: Spring Data repository is read-only by convention

- **GIVEN** the `PaymentMethodsJpaRepository` interface
- **WHEN** its `extends` clause and method declarations are inspected
- **THEN** it extends `JpaRepository<PaymentMethodsEntity, String>` (so
  it inherits read methods like `findAll`, `findById`, plus the
  derived query `findFirstByDesIgnoreCase`)
- **AND** no method in the adapter calls a mutating method on the
  repository (no `save(...)`, no `delete(...)`, no `deleteById(...)`,
  no `saveAndFlush(...)`) — verified via `grep`

### Rationale

The `forpag` table is **external reference data**: the bridge does not
own it, does not validate it for business rules, and does not modify it.
ADR-005 §"Reference-data projections" §"Use case" reads "Always returns
the projection, never the raw adapter exception" and §"Adapter" reads
"maps JPA / REST / JDBC entity to the projection via a local mapper" —
both are read-only by construction. The Capability Decision rubric
(table in ADR-005) lists "Does the bridge CREATE the data? No" and
"Does the bridge MODIFY the data? No" as gating tests for the
reference-data projection pattern; this requirement is the code-level
expression of those gates. A write operation here would be a
silent-domain-corruption risk (the bridge mutating external accounting
master data), so the prohibition is at the *type system* level (record
projection, read-only Spring Data methods) rather than relying on
developer discipline.

---

### Requirement: REQ-PML-7 — JPA entity mirror EXCLUDES `uts`, `TS`, `IDRECNO`; other columns optional

**Behavior**: `req-payment-method-lookup-jpa-excluded-columns`

The JPA mirror `PaymentMethodsEntity` MUST expose exactly three columns
from the Wingest `forpag` table: `FORPAG` (natural primary key,
`char(2)`), `DES` (`varchar(100)`), and `RECIMP` (`bit`). The entity
MUST NOT declare JPA fields for `uts`, `TS`, or `IDRECNO` — these
Wingest-side metadata columns are not part of the bridge's view of the
row and must stay invisible to the projection. The `@Id` annotation MUST
be placed on the `FORPAG` field (natural primary key, mirroring the
DDL's `PRIMARY KEY (FORPAG)`). The `@Convert(TrimmedStringConverter.class)`
annotation MUST be applied to the `FORPAG` field so trailing whitespace
from the `char(2)` storage is stripped on read. Other columns from the
`forpag` table (if any exist beyond the three of interest) MAY be added
to the entity in future increments; their addition SHALL be non-breaking
(the projection's component order is fixed by REQ-PML-4, so new entity
fields MUST NOT be lifted into the projection without a deliberate spec
amendment).

### Scenario: Entity exposes exactly the three columns of interest

- **GIVEN** the `PaymentMethodsEntity` source file
- **WHEN** its `@Column`-annotated fields are enumerated
- **THEN** exactly three `@Column` declarations appear:
  `FORPAG` (with `@Id`), `DES`, and `RECIMP`
- **AND** no field named `uts`, `TS`, `idrecno`, `IDRECNO`, `ts`, or
  `timestamp` appears in the entity (grep clean)
- **AND** the `@Id` annotation is placed on `FORPAG`, not on a generated
  identifier field

### Scenario: Excluded columns do not leak into the projection

- **GIVEN** a `forpag` row with `FORPAG='00'`, `DES='30-day Receipt'`,
  `RECIMP=true`, `UTS=<some value>`, `TS=<some timestamp>`,
  `IDRECNO=<some id>`
- **WHEN** `WingestPaymentMethodQueryAdapter.findByName("30-day Receipt")`
  is invoked
- **THEN** the returned `PaymentMethodProjection` exposes only the three
  documented components
- **AND** the `UTS`, `TS`, and `IDRECNO` values from the row do NOT
  appear in the projection

### Rationale

`uts` / `TS` / `IDRECNO` are Wingest-internal bookkeeping columns
(audit timestamp, row id) with no business meaning for the bridge.
Including them in the entity would inflate the projection's surface
area (REQ-PML-4's "exactly three components" guarantee) and risk
SQLpyme-implementers having to mirror them unnecessarily. The
precedent is locked by `PostalCodesEntity` (T-C9 of `wingest_postal_codes`)
which projects 5 of the 8 columns in `poblacio` and explicitly excludes
the rest. `@Id` on the natural `FORPAG` PK mirrors the DDL's
`PRIMARY KEY (FORPAG)` and avoids a generated-id column that has no
counterpart in the external schema. The `TrimmedStringConverter`
annotation on `FORPAG` is reused byte-for-byte from
`wingest_postal_codes` (T-C1), packaged under
`shared/.../infrastructure/external/wingest/converter/` and listed in the
proposal §3.1 as **REUSE, NOT DUPLICATE**.

---

### Requirement: REQ-PML-8 — Tests run against H2 `MODE=MSSQLServer`; no production DataSource wired

**Behavior**: `req-payment-method-lookup-test-profile`

The integration test `PaymentMethodsEntityMappingIT` MUST run against an
H2 in-memory database with `MODE=MSSQLServer` (the test profile already
shipped by `wingest_postal_codes` — see
`shared/src/test/resources/application-test.yml`). The test MUST exercise:
(a) round-trip of all three columns; (b) `RECIMP=true` and `RECIMP=false`
both round-tripping correctly; (c) case-insensitive match (the
`IgnoreCase` semantics pinned by REQ-PML-3); (d) the
`forpag` / `des` / `recimp` field absence of `uts`, `TS`, `IDRECNO`. No
Testcontainers MSSQL container, no `@ConditionalOnProperty`, no
`application-wingest.yml`, no `WingestPaymentMethodQueryDataSourceConfig`
MUST be introduced by this change. The adapter MUST ship as a plain
`@Component` (no conditional) so unit and IT tests can wire it directly
via `@Import` or `@DataJpaTest`. Production DataSource wiring is the
deferred `wingest-payment-methods-adapter` follow-up change.

### Scenario: IT exercises the three-column round-trip on H2

- **GIVEN** the `PaymentMethodsEntityMappingIT` is run via
  `./mvnw -pl shared verify`
- **WHEN** the IT inserts a row with `FORPAG='00'`, `DES='30-day
  Receipt'`, `RECIMP=true` and reads it back via
  `findFirstByDesIgnoreCase("30-day Receipt")`
- **THEN** the read-back entity's `forpag` equals `"00"`, `des` equals
  `"30-day Receipt"`, `recimp` equals `true`
- **AND** no production DataSource bean is loaded (no
  `application-wingest.yml` on the classpath; H2 in-memory is the
  active profile)

### Scenario: No Testcontainers MSSQL dependency is introduced

- **GIVEN** the `shared/pom.xml` file as it exists after this change
- **WHEN** its dependencies are listed (e.g. `mvn dependency:tree -pl
  shared`)
- **THEN** no `org.testcontainers:mssqlserver`, no
  `org.testcontainers:postgresql`, and no other DB-specific
  Testcontainers module appears
- **AND** the `h2` test dependency added by `wingest_postal_codes`
  (T-C1) remains the only DB-on-test-classpath entry

### Rationale

AGENTS.md §6.2 records that MSSQL is **not yet wired** for production
use; H2 `MODE=MSSQLServer` is the precedent-managed test profile for
Wingest-touching integration tests. Mirroring that profile keeps the
test stack stable across the two `shared/` reference-data subtrees
(postal-codes and payment-methods). Production wiring is deferred to a
follow-up change (parallel to `wingest-postal-codes-adapter`) so the
adapter stays test-wirable via plain `@Import`; the
`adapterNeverComposesSql` reflection test stays trivially green (REQ-PML-9).
The precedent is locked: `wingest_postal_codes` T-C1..T-C9 ship without
a production DataSource and pass via the same H2 IT profile.

---

### Requirement: REQ-PML-9 — Spring Data derived query `findFirstByDesIgnoreCase` — adapter never composes SQL fragments

**Behavior**: `req-payment-method-lookup-no-composed-sql`

The Wingest adapter `WingestPaymentMethodQueryAdapter.findByName(name)`
MUST delegate to the Spring Data derived method
`PaymentMethodsJpaRepository.findFirstByDesIgnoreCase(String des)`. The
adapter MUST NOT compose SQL fragments, JPQL, native queries or `LIKE`
clauses; in particular, no `@Query` annotation, no `EntityManager`
`createQuery(...)` call, no `nativeQuery=true`, no string concatenation
of `LIKE` patterns, and no manual `WHERE UPPER(des) = UPPER(:des)` may
appear in the adapter body. A reflection-based test
(`adapterNeverComposesSql`) MUST walk the adapter class's declared
methods and assert that none of them carries `@Query`,
`@org.springframework.data.jpa.repository.Query`, or a body containing
`SELECT` / `LIKE` / `UPPER(` — verified by inspecting the adapter's
bytecode or its source. This invariant protects the SQLpyme-readiness
contract: a future REST-based `ExternalPaymentMethodQuery`
implementation SHALL NOT have to mirror any of the Wingest SQL fragments
because none exist in the adapter or the port.

### Scenario: Adapter delegates via the derived query

- **GIVEN** `WingestPaymentMethodQueryAdapter.findByName("30-day
  Receipt")` is invoked
- **WHEN** the adapter executes the lookup
- **THEN** it invokes
  `PaymentMethodsJpaRepository.findFirstByDesIgnoreCase("30-day Receipt")`
- **AND** it returns `Optional.of(PaymentMethodsEntityMapper.toProjection(entity))`
  on a hit, `Optional.empty()` on a miss
- **AND** no other Spring Data method is invoked on the repository

### Scenario: adapterNeverComposesSql reflection test passes

- **GIVEN** the `WingestPaymentMethodQueryAdapter` source file as it
  exists after the change is applied
- **WHEN** the reflection test `adapterNeverComposesSql` walks the
  declared methods of the adapter class
- **THEN** the assertion passes: zero declared methods carry `@Query`,
  zero carry `@org.springframework.data.jpa.repository.Query`, zero
  have a method body containing the strings `"SELECT"`, `"LIKE"`,
  `"UPPER("`, `"createQuery"`, `"createNativeQuery"`
- **AND** the test runs as part of
  `./mvnw -pl shared test` (green)

### Rationale

This is the **adapter-boundary discipline** locked by ADR-005 §3 and
the `skills/clean-architecture/SKILL.md` §5 worked example. The
precedent (`wingest_postal_codes`) shipped with the same reflection
test (named `adapterNeverComposesSql`); the test stays trivially green
here because the only Spring Data method the adapter calls is the
derived query, which Spring Data translates internally — no JPQL string
appears in the adapter code, no `LIKE` for `E`-letter prefix fallback
exists (the `forpag` table has no `E`-letter variant), and no
case-folding via `UPPER()` happens in the adapter (the
`IgnoreCase` keyword in the derived query name is the only SQL-shaped
construct, and it lives inside Spring Data's derived-query translator,
not in the adapter body).

---

### Requirement: REQ-PML-10 — Use case takes raw `String name` (no domain VO); validates non-blank; emits `Error(Validation)` if blank

**Behavior**: `req-payment-method-lookup-input-validation`

The use case `LocatePaymentMethodUseCase.locate(name)` SHALL accept a
raw `String name` argument — no `FormaPago` / `PaymentMethod` value
object wrapper, no enum, no record with a compact-constructor invariant.
The use case MUST validate the input BEFORE invoking the port: if
`name == null`, or `name.isBlank()` (whitespace-only per
`String.isBlank()`), the use case MUST return
`Result.error(PaymentMethodError.Validation(message))` with a
non-null message identifying the offending input, and the port MUST NOT
be invoked. The validation short-circuit MUST be verified via
`verify(query, never()).findByName(any())` in the unit test. The input
type is `String` rather than a domain VO because the use case does not
own the business rules for "what constitutes a valid payment-method
name" — Datom is the gatekeeper (ADR-001 §2.2), and the bridge just
passes the operator-typed value through. This is the same T-C9 precedent
that removed the previous `PostalCode` VO from
`wingest_postal_codes`: a VO with a regex invariant was carrying
validation the use case did not own.

### Scenario: Null name short-circuits without port call

- **GIVEN** `LocatePaymentMethodUseCaseImpl.locate(null)` is invoked
- **WHEN** the use case evaluates the input
- **THEN** it returns
  `Result.error(PaymentMethodError.Validation("paymentMethod name is
  required"))`
- **AND** the port `ExternalPaymentMethodQuery.findByName(...)` is NOT
  invoked (verified via `Mockito.verify(query, never()).findByName(any())`)

### Scenario: Blank name short-circuits without port call

- **GIVEN** `LocatePaymentMethodUseCaseImpl.locate("   ")` is invoked
  (three spaces, `String.isBlank()` returns true)
- **WHEN** the use case evaluates the input
- **THEN** it returns
  `Result.error(PaymentMethodError.Validation(...))` with a message
  indicating the input is blank
- **AND** the port is NOT invoked

### Scenario: Empty string short-circuits without port call

- **GIVEN** `LocatePaymentMethodUseCaseImpl.locate("")` is invoked
- **WHEN** the use case evaluates the input
- **THEN** it returns
  `Result.error(PaymentMethodError.Validation(...))` with a message
  indicating the input is empty
- **AND** the port is NOT invoked

### Scenario: Non-blank name proceeds to the port

- **GIVEN** `LocatePaymentMethodUseCaseImpl.locate(" 30-day Receipt ")`
  is invoked (leading + trailing whitespace, non-blank)
- **WHEN** the use case evaluates the input
- **THEN** the use case passes the raw `" 30-day Receipt "` to the port
  (NO trim, NO normalisation — the use case must not modify the
  argument; the adapter's `IgnoreCase` derived query handles the
  case-folding)
- **AND** if the port returns `Optional.of(projection)`, the use case
  returns `Result.ok(projection)`
- **AND** if the port returns `Optional.empty()`, the use case returns
  `Result.error(PaymentMethodError.NotFound(" 30-day Receipt "))` (the
  raw input, unmodified)

### Rationale

Raw `String` input (no VO) is the T-C9 precedent of
`wingest_postal_codes`: dropping the `PostalCode` VO removed validation
the use case did not own (the use case was rejecting postal codes by
regex when Datom had already validated them upstream). The same applies
here: Datom owns the payment-method-name validation, the bridge just
carries it through. The use case still rejects the **null / blank**
edge cases because those are HTTP-layer concerns (a missing or
all-whitespace field would be an unambiguous client error worth a 422)
— those are not business rules, they are type-system hygiene.

---

## Out of Capability Scope

The following are explicitly **NOT** introduced or modified by this
delta. They are listed here so reviewers can confirm the boundary before
the design phase commits to scope.

- **Cross-module consumer wiring** (RF-4 customer, RF-5 provider, RF-7
  sales, RF-8 purchasing): the four `Sync*UseCaseImpl` flows that
  inject `LocatePaymentMethodUseCase` to populate the `FORPAG` sink
  column are deferred to per-module follow-up changes (parallel to
  `wingest-postal-codes-adapter`).
- **Production DataSource wiring**: no `application-wingest.yml`, no
  `WingestPaymentMethodQueryDataSourceConfig`, no `@ConditionalOnProperty`
  annotation. Deferred to `wingest-payment-methods-adapter`.
- **SQLpyme adapter**: the REST-based
  `ExternalPaymentMethodQuery` implementation for the SQLpyme ERP is a
  separate change. Same single-method port; completely different
  adapter implementation.
- **Write operations against `forpag`**: no `save(...)`, no
  `delete(...)`, no `@Modifying` query. Reference-data lookup is
  read-only (REQ-PML-6).
- **REST exposure of the use case**: no `@RestController`, no
  `@Tag(name="payment-method-lookup")`, no `@Operation`, no Swagger
  annotations. The use case is purely an internal cross-module
  collaborator; downstream consumers (the four business modules)
  inject it via constructor injection. AGENTS.md §4 (mandatory
  Swagger) does NOT apply because there is no HTTP endpoint to
  document.
- **A `FormaPago` / `PaymentMethod` domain VO** in
  `shared/domain/valueobjects/`: a future change may introduce one to
  represent Datom's payment-method concept as a domain type. **No
  collision**: the projection is named `PaymentMethodProjection` (in
  `infrastructure/external/projection/`), the port is `ExternalPaymentMethodQuery`,
  the use case is `LocatePaymentMethodUseCase`. ADR-005 §6 explicitly
  separates domain types from reference-data projections.
- **AGENTS.md / README / docs updates** for the precedent shift on
  `shared/` carrying a second `infrastructure/external/<erp>/` subtree.
  Already accepted for `wingest_postal_codes` (ADR-005 §5); this change
  extends the same precedent, no documentation delta.
- **Cascading-fallback lookup** (`E`-letter variant, prefix matching,
  country-only step). The `forpag` table has no dirty-data variant
  on `DES` — single-step lookup suffices. The capability name
  intentionally lacks a "cascading" qualifier, unlike
  `Cascading-fallback postal-code lookup`.

---

## Migration / Archive Notes

When the `wingest_payment_methods` change is archived (by `sdd-archive`),
this spec is promoted from
`openspec/wingest_payment_methods/specs/payment-method-lookup/spec.md`
to:

```
openspec/specs/payment-method-lookup/spec.md
```

post-archive. The promotion follows the OpenSpec convention
(`openspec-convention.md` §"Archive Structure"): the change folder
moves to `openspec/changes/archive/YYYY-MM-DD-wingest_payment_methods/`
on archive day; the spec itself is promoted to the canonical main-spec
location. No `MODIFIED Requirements` section is expected to be added
later because this capability has no prior existence in
`openspec/specs/`; subsequent changes that widen the projection or add
cascading-fallback steps will be ADDED/MODIFIED/REMOVED deltas against
`openspec/specs/payment-method-lookup/spec.md` (the same delta pattern
the `change_contry_code_to_string` change followed against
`postal-code-lookup`).

The capability name (`payment-method-lookup`) is intentionally parallel
to `postal-code-lookup`: lowercase, kebab-case, hyphen-separated, no
ERP prefix, no cascade qualifier. Future third-party changes (e.g. a
"payment-method-write" capability for managing `forpag` rows directly)
should follow the same naming convention and live under their own
capability folder.

---

*End of delta. Status: ready for design (`sdd-design`).*
