# Spec: `customer-entity-mapper-read-path` — delta for `null_values_in_custumer_entity_mapper`

> **Change**: `null_values_in_custumer_entity_mapper` (typo preserved)
> **Status**: specifying
> **Date**: 2026-10-04
> **Phase**: spec (entry of the SDD spec → design → tasks → apply pipeline; design skipped per orchestrator — bounded, non-architectural change)
> **Capability**: `customer-entity-mapper-read-path` (introduced by this delta — no prior capability exists for the Entity → Domain inverse path; the read path was partial)
> **Predecessors**: [`explore.md`](./explore.md), [`proposal.md`](./proposal.md) (both 2026-10-04)
> **Governing ADRs**: ADR-007 (two-path VO construction, §3.1 + §3.7 read-path relaxation), ADR-011 (Country + PhoneNumber split, §2.2 nullable prefix, §5 name/code asymmetry). No new ADR is proposed.
> **Capability root path** (post-archive, projected): `openspec/specs/customer-entity-mapper-read-path/spec.md`

---

## Purpose

The Entity → Domain mapper `CustomerEntityMapper.toDomain` currently hardcodes three arguments of the `Customer` aggregate to `null` (`billingAddress`, `contact`, `notes`), even though the columns exist in the JPA entity and the corresponding HTTP DTO already exposes those three fields as optional. Datom therefore receives them as `null` on every read, breaking field-confrontation against Wingest for address, contact, and notes. This delta specifies the inverse mapping for those three sub-VOs (one `static toDomain(...)` per sub-mapper, plus a `resolveNotes(...)` helper, plus three lines of wiring in the orchestrator), encodes the four user decisions as normative requirements, and preserves the ADR-007 read-path discipline (bypass canonical constructors everywhere; no validation on the read path) and the ADR-011 Country + PhoneNumber asymmetry.

---

## DELTA-1 — Read `billingAddress` from entity address columns

### Requirement: `AddressMapper.toDomain(entity, projection)` reconstructs a `CustomerAddress`

The system SHALL expose
`public static CustomerAddress toDomain(CustomerEntity entity, PostalCodeProjection projection)`
in `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/address/AddressMapper.java`.

The method MUST accept the full `CustomerEntity` (not only the embeddable) so that
`CountryColumnResolver.resolveCountry(entity, projection)` can apply its own
projection-present / projection-absent chain (per ADR-005 §6 + ADR-011 §5). The
mapping MUST:

1. Return `null` when `entity == null` OR `entity.getAddress() == null`
   (defensive — symmetric to the null-input contract of the other
   sub-mappers, ADR-007 §3.7).
2. Build the `CustomerAddress` via the **bypass canonical constructor**
   `new CustomerAddress(...)` with **no validation** anywhere in the
   call path (ADR-007 §1 + §3.7).
3. Map the entity's `address.CAL1` (whole string) verbatim to
   `new StreetName(MappingUtils.nz(entity.getCAL1()))` (user decision 2 —
   no heuristic decomposition of `CAL1`).
4. Leave `streetType`, `streetNumber`, `floor`, `apartment` **all `null`**
   on every output (user decision 2 — Wingest is not the source of
   truth; the bridge never writes back; decomposition would be lossy).
5. Map `entity.getCAL2()` to `new City(MappingUtils.nz(...))`.
6. Map `entity.getCODPOS()` to `new PostalCode(MappingUtils.nz(...))`.
7. Choose `province` as **projection-first, entity-fallback**:
   `projection != null ? new Province(MappingUtils.nz(projection.province())) : new Province(MappingUtils.nz(entity.getESTADO()))`.
   Mirrors the existing precedent at
   `applyOthersFields` (test `obsintStateVieneDelDominio`, line 1187).
8. Resolve `country` via
   `CountryColumnResolver.resolveCountry(entity, projection)`
   (reused as-is — no new code path; user decision 1 — the country
   code MUST come from the projection, not from the entity's
   `CODPAIS` column, because `CODPAIS` is always `0` in Wingest).
9. NOT introduce any new helper, switch, or `codpais`→alpha-2 reverse
   map (user decision 1, explicit withdrawal of the exploration's
   option (a) to extend the resolver).

#### Scenario: Happy path — full entity + PostalCodeProjection present

- **GIVEN** a `CustomerEntity` whose `address` populates
  `CAL1="PZ Mayor, 12, 1º A"`, `CAL2="Madrid"`, `CODPOS="28001"`,
  `ESTADO="Madrid"`, `PAIS="España"`, `CODPAIS=0`
- **AND** a `PostalCodeProjection` whose
  `projection.province() == "Madrid"`,
  `projection.country() == "España"`,
  `projection.countryCode() == "ES"`,
  `projection.city() == "Madrid"`,
  `projection.postalCode() == "28001"`
- **WHEN** `AddressMapper.toDomain(entity, projection)` is invoked
- **THEN** the returned `CustomerAddress` is non-null
- **AND** `streetName.value()` equals `"PZ Mayor, 12, 1º A"`
  (the entire `CAL1` string, no decomposition)
- **AND** `city.value()` equals `"Madrid"`
- **AND** `postalCode.value()` equals `"28001"`
- **AND** `province.value()` equals `"Madrid"` (from the projection,
  not from `entity.address.ESTADO` — the same value in this case,
  but sourced from the projection path)
- **AND** `country.code().value()` equals `"ES"` (from the projection
  via `CountryColumnResolver`)
- **AND** `country.name()` equals `"España"` (from the projection
  via `CountryColumnResolver`)
- **AND** `streetType` is `null`
- **AND** `streetNumber` is `null`
- **AND** `floor` is `null`
- **AND** `apartment` is `null`

#### Scenario: PostalCodeProjection absent falls back to entity columns

- **GIVEN** a `CustomerEntity` whose `address` populates
  `CAL1="C/ Sol 5"`, `CAL2="Sevilla"`, `CODPOS="41001"`,
  `ESTADO="Sevilla"`, `PAIS="España"`, `CODPAIS=0`
- **AND** `projection == null` (legacy read path that bypassed the
  postal lookup — e.g. an in-memory test or a deferred gateway
  invocation)
- **WHEN** `AddressMapper.toDomain(entity, null)` is invoked
- **THEN** the returned `CustomerAddress` is non-null
- **AND** `province.value()` equals `"Sevilla"` (sourced from
  `entity.address.ESTADO` per the entity-fallback branch)
- **AND** `country.name()` equals `"España"` (sourced from
  `entity.address.PAIS` via `CountryColumnResolver`'s projection-absent
  fallback)
- **AND** `country.code().value()` equals `"ES"` (the resolver's
  default per ADR-011 §5; the absence of projection does NOT surface
  as a `null` country)

#### Scenario: CAL1 is not decomposed into sub-street VOs

- **GIVEN** a `CustomerEntity` whose `address.CAL1` equals
  `"PZ Mayor, 12, 1º A"` (a value that a heuristic splitter would
  decompose into `streetType="PZ"`, `streetName="Mayor"`,
  `streetNumber="12"`, `floor="1º"`, `apartment="A"`)
- **WHEN** `AddressMapper.toDomain(entity, projection)` is invoked
- **THEN** the returned `CustomerAddress.streetName.value()` equals the
  entire input string `"PZ Mayor, 12, 1º A"` (verbatim, not the
  first comma-separated token)
- **AND** `streetType` is `null`
- **AND** `streetNumber` is `null`
- **AND** `floor` is `null`
- **AND** `apartment` is `null`

#### Scenario: Null address embeddable returns null CustomerAddress

- **GIVEN** a `CustomerEntity` whose `entity.getAddress() == null`
  (defensive guard; not a normal Wingest row, but the contract must
  hold)
- **WHEN** `AddressMapper.toDomain(entity, projection)` is invoked
- **THEN** the method returns `null` (no exception, no fallback
  sub-VO)

#### Scenario: Null entity returns null CustomerAddress

- **GIVEN** `entity == null`
- **WHEN** `AddressMapper.toDomain(null, projection)` is invoked
- **THEN** the method returns `null`

### Verification (DELTA-1)

| # | Anchor | Scenario covered |
|---|--------|------------------|
| V1.1 | New `@Nested ToDomainAddress` in `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapperTest.java`, method `happyPath_fullEntityAndProjection_returnsCustomerAddressWithStreetNameAndProjectionSourcedProvinceAndCountry` | Happy path |
| V1.2 | Same `@Nested`, method `projectionAbsent_fallsBackToEntityAddressEstadoAndPais` | Projection-absent fallback |
| V1.3 | Same `@Nested`, method `cal1IsNotDecomposed_leavesStreetTypeNumberFloorApartmentNull` | No CAL1 decomposition |
| V1.4 | Same `@Nested`, method `nullAddressEmbeddable_returnsNull` | Null embeddable guard |
| V1.5 | Same `@Nested`, method `nullEntity_returnsNull` | Null entity guard |
| V1.6 | `grep -nE 'AddressMapper\.\|\.create\(' customer/src/main/.../address/AddressMapper.java` — no `AddressMapper.create(...)` call exists on the read path; only `new CustomerAddress(...)` and `new <SubVO>(...)` | Bypass canonical discipline (ADR-007) |

---

## DELTA-2 — Read `contact` from entity contact columns

### Requirement: `ContactMapper.toDomain(contact)` builds a `CustomerContact`

The system SHALL expose
`public static CustomerContact toDomain(CustomerEntityContact w)`
in `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/contact/ContactMapper.java`.

The method MUST:

1. Return `null` when `w == null` (defensive — symmetric to the
   other sub-mappers, ADR-007 §3.7).
2. Build the `CustomerContact` via the **bypass canonical constructor**
   `new CustomerContact(...)` (ADR-007 §1 + §3.7).
3. Map the entity's `contact.TEL1` verbatim to
   `PhoneNumber.subscriberNumber` via
   `new PhoneNumber(null, MappingUtils.nz(w.getTEL1()))` — the
   `prefix` is **`null`** on every read because the bridge does NOT
   maintain a country-prefix mapping (ADR-011 §2.2 + §3.1). This is
   by design and is not a gap to fill.
4. Map `contact.EMAIL` via the bypass canonical
   `new Email(MappingUtils.nz(w.getEMAIL()))` (NOT `Email.create(...)`)
   — legacy Wingest rows may carry non-RFC strings; `Email.create(...)`
   would reject them and the read path would 500. This is consistent
   with the `RegistrationDate` future-timestamp tolerance precedent
   (ADR-007 §3.7).
5. Map `contact.PERCON` (whole string) verbatim to
   `new ContactPersonFirstName(MappingUtils.nz(w.getPERCON()))` —
   user decision 3, no heuristic decomposition of the
   `"firstName lastName"` concatenation.
6. Leave `contactPersonLastName` **`null`** on every output (user
   decision 3 — Wingest is not the source of truth; the bridge never
   writes back; decomposition would be lossy on boundaries like
   blank last name or single-token names).
7. NOT use `X.create(...)` on any sub-VO construction inside this
   method (gate the entire file: `grep -E '\.create\(' ContactMapper.java`
   returns empty for the read path).

#### Scenario: Happy path — fully populated contact columns

- **GIVEN** a `CustomerEntityContact` with
  `TEL1="981123456"`, `EMAIL="contacto@acme.es"`,
  `PERCON="Juan Pérez García"`
- **WHEN** `ContactMapper.toDomain(entityContact)` is invoked
- **THEN** the returned `CustomerContact` is non-null
- **AND** `phone.prefix()` is `null` (no country-prefix mapping
  attempted, per ADR-011 §3.1)
- **AND** `phone.subscriberNumber()` equals `"981123456"`
- **AND** `email.value()` equals `"contacto@acme.es"`
- **AND** `contactPersonFirstName.value()` equals
  `"Juan Pérez García"` (the entire `PERCON` string, not the first
  token)
- **AND** `contactPersonLastName()` is `null`

#### Scenario: PERCON is not decomposed into firstName + lastName

- **GIVEN** a `CustomerEntityContact` with
  `PERCON="Juan Pérez García"` (a value a heuristic splitter would
  decompose into `firstName="Juan"`, `lastName="Pérez García"`)
- **WHEN** `ContactMapper.toDomain(entityContact)` is invoked
- **THEN** `contactPersonFirstName.value()` equals the entire input
  string `"Juan Pérez García"` (verbatim)
- **AND** `contactPersonLastName()` is `null`

#### Scenario: Empty fields produce empty sub-VOs without throwing

- **GIVEN** a `CustomerEntityContact` with
  `TEL1=""`, `EMAIL=""`, `PERCON=""`
- **WHEN** `ContactMapper.toDomain(entityContact)` is invoked
- **THEN** the method returns a non-null `CustomerContact`
- **AND** `phone.subscriberNumber()` equals `""` (not `null` —
  `MappingUtils.nz(...)` coerces)
- **AND** `email.value()` equals `""` (NOT rejected — bypass
  canonical tolerates)
- **AND** `contactPersonFirstName.value()` equals `""`
- **AND** no exception is thrown
  (precedent: `Email.create("")` throws; the bypass canonical
  `new Email("")` does not — and the read path is the right place
  for tolerance, ADR-007 §3.7)

#### Scenario: Single-token PERCON keeps whole string in firstName

- **GIVEN** a `CustomerEntityContact` with
  `PERCON="Juan"` (no whitespace, no last name)
- **WHEN** `ContactMapper.toDomain(entityContact)` is invoked
- **THEN** `contactPersonFirstName.value()` equals `"Juan"`
- **AND** `contactPersonLastName()` is `null`

#### Scenario: Non-RFC EMAIL survives via bypass canonical

- **GIVEN** a `CustomerEntityContact` with
  `EMAIL="not-an-email"` (legacy row, would fail `Email.create(...)`
  validation)
- **WHEN** `ContactMapper.toDomain(entityContact)` is invoked
- **THEN** `email.value()` equals `"not-an-email"`
- **AND** no exception is thrown

#### Scenario: Null contact embeddable returns null CustomerContact

- **GIVEN** `w == null`
- **WHEN** `ContactMapper.toDomain(null)` is invoked
- **THEN** the method returns `null`

### Verification (DELTA-2)

| # | Anchor | Scenario covered |
|---|--------|------------------|
| V2.1 | New `@Nested ToDomainContact` in `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapperTest.java`, method `happyPath_fullyPopulatedContact_returnsCustomerContactWithNullPrefixAndVerbatimFirstName` | Happy path |
| V2.2 | Same `@Nested`, method `perconIsNotDecomposed_leavesLastNameNull` | No PERCON decomposition |
| V2.3 | Same `@Nested`, method `emptyFields_produceEmptySubVOsWithoutThrowing` | Empty-field tolerance |
| V2.4 | Same `@Nested`, method `singleTokenPercon_keepsWholeStringInFirstName` | Single-token PERCON |
| V2.5 | Same `@Nested`, method `nonRfcEmail_survivesViaBypassCanonical` | Bypass canonical discipline |
| V2.6 | Same `@Nested`, method `nullContact_returnsNull` | Null guard |
| V2.7 | `grep -nE '\.create\(' customer/src/main/.../contact/ContactMapper.java` — read path uses no `X.create(...)` calls | Bypass canonical discipline (ADR-007) |

---

## DELTA-3 — Read `notes` from `othersFields.OBS`

### Requirement: `OthersMapper.resolveNotes(others)` returns the notes string or null

The system SHALL expose
`public static String resolveNotes(CustomerEntityOthersFields others)`
in `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/others/OthersMapper.java`.

The method MUST:

1. Return `null` when `others == null` (defensive — symmetric to the
   other sub-mappers, ADR-007 §3.7).
2. Read `others.getObs()` and return it **verbatim** when non-blank
   (`!isBlank()`).
3. Return `null` (NOT `""`) when `others.getObs()` is `null` OR
   blank/empty/whitespace-only (user decision 4 — explicit
   blank-check, NOT `MappingUtils.nz(...)`).
4. NOT call `MappingUtils.nz(...)` on the path that returns the
   string to the caller — `nz(...)` would coerce blank to `""`,
   which is semantically wrong for `notes` (the DDL default `""`
   means "no notes" in the domain, not "empty notes").
5. NOT introduce any `@Size(max=...)` on a DTO field for `notes`
   (consistent with `docs/requirements/SPEC.md` RNF-3 + the
   truncation-policy skill — `notes` is a domain-driven field, not
   an ERP round-trip cap).

#### Scenario: `OBS = ""` returns `notes = null`

- **GIVEN** a `CustomerEntityOthersFields` whose `getObs()` returns
  `""` (the DDL default; written by `OthersMapper.apply` when the
  domain `notes` was `null`)
- **WHEN** `OthersMapper.resolveNotes(others)` is invoked
- **THEN** the method returns `null`
- **AND** the returned value is NOT `""` (explicit semantic, user
  decision 4)

#### Scenario: `OBS = "Cliente VIP"` returns the verbatim string

- **GIVEN** a `CustomerEntityOthersFields` whose `getObs()` returns
  `"Cliente VIP"`
- **WHEN** `OthersMapper.resolveNotes(others)` is invoked
- **THEN** the method returns `"Cliente VIP"`
- **AND** the returned value equals the input verbatim (no trim,
  no upper-case, no normalisation — the column is already a
  `varchar(MAX)` and is read as-is)

#### Scenario: `OBS = null` returns `notes = null`

- **GIVEN** a `CustomerEntityOthersFields` whose `getObs()` returns
  `null` (should not occur in production — the DDL default is `""`,
  not `null` — but the read path MUST be tolerant)
- **WHEN** `OthersMapper.resolveNotes(others)` is invoked
- **THEN** the method returns `null`
- **AND** no `NullPointerException` is thrown

#### Scenario: `OBS = "   "` (whitespace only) returns `notes = null`

- **GIVEN** a `CustomerEntityOthersFields` whose `getObs()` returns
  `"   "` (three spaces — semantically empty)
- **WHEN** `OthersMapper.resolveNotes(others)` is invoked
- **THEN** the method returns `null`
- **AND** the returned value is NOT `"   "` (blank-check uses
  `isBlank()`, not `isEmpty()`)

#### Scenario: Null `CustomerEntityOthersFields` returns `null`

- **GIVEN** `others == null`
- **WHEN** `OthersMapper.resolveNotes(null)` is invoked
- **THEN** the method returns `null`

### Verification (DELTA-3)

| # | Anchor | Scenario covered |
|---|--------|------------------|
| V3.1 | New `@Nested ToDomainNotes` in `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapperTest.java`, method `emptyObs_returnsNull` | `OBS = ""` → `null` |
| V3.2 | Same `@Nested`, method `populatedObs_returnsVerbatimString` | `OBS = "X"` → `"X"` |
| V3.3 | Same `@Nested`, method `nullObs_returnsNull` | `OBS = null` → `null` |
| V3.4 | Same `@Nested`, method `whitespaceOnlyObs_returnsNull` | `OBS = "   "` → `null` |
| V3.5 | Same `@Nested`, method `nullOthers_returnsNull` | Null guard |
| V3.6 | `grep -nE 'MappingUtils\.nz\(' customer/src/main/.../others/OthersMapper.java` — `resolveNotes` does NOT use `MappingUtils.nz(...)`; only `resolveRegistrationDate` and the existing `apply` keep their `nz` calls | No `nz` coercion on notes path (user decision 4) |

---

## DELTA-4 — `CustomerEntityMapper.toDomain` wires the three sub-mappers

### Requirement: Orchestrator replaces the three `null` literals

The system SHALL modify
`customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapper.java`
(the orchestrator) so that the three `null` literals at the current
lines 58 (`billingAddress`), 59 (`contact`) and 61 (`notes`) are
replaced by the corresponding calls:

| Position | Was | Becomes |
|----------|-----|---------|
| Arg 4 (`billingAddress`) | `null` | `AddressMapper.toDomain(entity, postalProjection)` |
| Arg 5 (`contact`) | `null` | `ContactMapper.toDomain(entity.getContact())` |
| Arg 7 (`notes`) | `null` | `OthersMapper.resolveNotes(entity.getOthersFields())` |

The constructor call (`new Customer(...)` — bypass canonical per
ADR-007 §3.4 + §3.7) MUST remain otherwise unchanged. The
`IdentificationMapper.toDomain(...)`, `CommercialMapper.toDomain(...)`,
`PaymentMethodMapper.toDomain(...)`, `OthersMapper.resolveRegistrationDate(...)`,
and `!entity.getOthersFields().isBloquear()` arguments MUST NOT be
modified.

The orchestrator MUST NOT add null-coalescing or fallback logic
around the three new calls — each sub-mapper is responsible for its
own null tolerance (DELTA-1 scenario `Null address embeddable`,
DELTA-2 scenario `Null contact embeddable`, DELTA-3 scenario
`Null CustomerEntityOthersFields`).

#### Scenario: Fully populated entity produces non-null aggregate fields

- **GIVEN** a `CustomerEntity` whose
  `address.CAL1/CAL2/CODPOS/ESTADO/PAIS` are all non-blank
- **AND** whose `contact.TEL1/EMAIL/PERCON` are all non-blank
- **AND** whose `othersFields.OBS` equals `"Cliente VIP"`
- **AND** a `PostalCodeProjection` whose
  `province()="Madrid"`, `country()="España"`, `countryCode()="ES"`
- **WHEN** `CustomerEntityMapper.toDomain(entity, projection)` is invoked
- **THEN** the returned `Customer` is non-null
- **AND** `customer.billingAddress()` is non-null
  (matches the DELTA-1 happy-path output)
- **AND** `customer.contact()` is non-null
  (matches the DELTA-2 happy-path output)
- **AND** `customer.notes()` equals `"Cliente VIP"` (verbatim)
- **AND** `customer.registrationDate()` is non-null (unchanged
  pre-existing wiring)
- **AND** `customer.active()` equals `!entity.getOthersFields().isBloquear()`
  (unchanged)

#### Scenario: Empty OBS produces `customer.notes() == null` end-to-end

- **GIVEN** a `CustomerEntity` whose `othersFields.OBS` equals `""`
- **WHEN** `CustomerEntityMapper.toDomain(entity, projection)` is invoked
- **THEN** `customer.notes()` returns `null`
- **AND** the value is NOT `""` (the orchestrator does NOT apply
  `MappingUtils.nz(...)` between `OthersMapper.resolveNotes(...)` and
  the `Customer` constructor)

#### Scenario: Three args are no longer literal `null`

- **GIVEN** the orchestrator source file
  (`CustomerEntityMapper.java`, `toDomain` method body)
- **WHEN** the file is read and the constructor call is inspected
- **THEN** arguments 4, 5, and 7 of the `new Customer(...)` call
  are method-call expressions, not `null` literals
- **AND** the literal substring `, null,` does not appear at the
  three target positions

#### Scenario: Null contact embeddable surfaces as `null` aggregate field

- **GIVEN** a `CustomerEntity` whose `entity.getContact() == null`
  (defensive — not a normal Wingest row)
- **WHEN** `CustomerEntityMapper.toDomain(entity, projection)` is invoked
- **THEN** `customer.contact()` returns `null`
- **AND** the other aggregate fields are populated normally

#### Scenario: Null address embeddable surfaces as `null` aggregate field

- **GIVEN** a `CustomerEntity` whose `entity.getAddress() == null`
- **WHEN** `CustomerEntityMapper.toDomain(entity, projection)` is invoked
- **THEN** `customer.billingAddress()` returns `null`

#### Scenario: Existing toDomain test suite continues to pass

- **GIVEN** the existing `CustomerEntityMapperTest` class
  (86 `toDomain` invocations today, none pinning the `null`
  behaviour on `billingAddress/contact/notes` per
  `explore.md` §"Risks" point 1)
- **WHEN** the change is applied and `./mvnw -pl customer test` runs
- **THEN** all pre-existing tests remain green
- **AND** no test file is modified by this change (no retroactive
  test edit, no `null` assertion is rewritten)

### Verification (DELTA-4)

| # | Anchor | Scenario covered |
|---|--------|------------------|
| V4.1 | New `@Nested ToDomainOrchestrator` in `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapperTest.java`, method `fullyPopulatedEntity_populatesAllThreeAggregateFields` | Happy path end-to-end |
| V4.2 | Same `@Nested`, method `emptyObs_producesNullNotesEndToEnd` | `notes` end-to-end null |
| V4.3 | `grep -nE ', null,' customer/src/main/.../mapper/CustomerEntityMapper.java` — the three target positions in `toDomain` no longer show `null` literal | No literal `null` at target positions |
| V4.4 | `git diff --stat customer/src/test/` — no test file modified | No retroactive test edit |
| V4.5 | `./mvnw -pl customer test` exit code 0; pre-existing 86 `toDomain` invocations still green | Regression-free |

---

## DELTA-5 — Lean-comment rule (USER REQUIREMENT)

### Requirement: Zero new comments in modified production files unless they document a non-obvious invariant

The system SHALL produce **zero new comments** in the production code
of the three modified sub-mappers and the orchestrator
(`AddressMapper.java`, `ContactMapper.java`, `OthersMapper.java`,
`CustomerEntityMapper.java`) unless a comment documents a
**non-obvious invariant** of the code itself (e.g. a defensive
null-check whose purpose is not obvious from the variable name).

This is a **USER REQUIREMENT** explicitly raised on 2026-10-04 (see
`proposal.md` §"Acceptance criteria" and §"Risks" R4). The reviewer
applies the following test:

- A `// null → null` or `// bypass canonical per ADR-007` annotation
  next to a self-documenting method call is **redundant** — the
  bypass canonical is the project's universal convention; the
  method name + the file context already document it. Reject.
- A comment that explains *why* the prefix is `null` (because the
  bridge does not maintain a country-prefix mapping, per ADR-011
  §3.1) is **defensible** — the rationale is not obvious from the
  code. Approve, but prefer extracting the rationale to a single
  per-file sentence instead of repeating it on every call.
- A `/**` Javadoc block on the new public `static` methods is
  acceptable only if it documents the **read-path discipline**
  (entity → domain, no validation, bypass canonical) in one
  sentence — not a multi-line narration of what each line does.

Pre-existing Javadoc on unchanged methods is preserved
(no modification to existing comments). Pre-existing comments
inside modified methods are preserved unless they become
factually wrong after the change.

#### Scenario: Diff shows no new comment lines in modified files

- **GIVEN** the diff of the apply phase (the four modified files)
- **WHEN** a reviewer runs
  `git diff -- '*.java' | grep -E '^\+.*//' | grep -v 'ADR-007\|ADR-011'`
- **THEN** the command returns **zero lines** (no new comment added)
- **OR**, if a new comment is present, it documents a
  non-obvious invariant AND is the **only** comment in the diff

#### Scenario: Javadoc on the new public methods stays minimal

- **GIVEN** the three new public `static` methods
  (`AddressMapper.toDomain`, `ContactMapper.toDomain`,
  `OthersMapper.resolveNotes`)
- **WHEN** the reviewer inspects the Javadoc on each method
- **THEN** each Javadoc is **at most one sentence**, describing the
  read-path discipline (entity → domain, no validation, bypass
  canonical) — no parameter-by-parameter narration, no
  implementation walkthrough, no ADR cross-references inside the
  method body

### Verification (DELTA-5)

| # | Anchor | Scenario covered |
|---|--------|------------------|
| V5.1 | `git diff -- 'customer/src/main/**/mapper/AddressMapper.java' 'customer/src/main/**/mapper/ContactMapper.java' 'customer/src/main/**/mapper/others/OthersMapper.java' 'customer/src/main/**/mapper/CustomerEntityMapper.java' \| grep -E '^\+.*//' \| grep -v 'ADR-007' \| grep -v 'ADR-011'` returns zero lines | Zero new non-ADR comments |
| V5.2 | Visual code review of the four diff hunks — any new comment must be defensible per the criteria above | Lean-comment discipline |

---

## DELTA-6 — Zero regression on the existing test suite

### Requirement: All pre-existing tests remain green without modification

The system SHALL preserve every pre-existing test in the `customer/`
module as-is. No test file is modified by this change. The pre-existing
test suite (`./mvnw -pl customer test` and `./mvnw -pl customer verify`)
MUST continue to pass after the change is applied.

This requirement is grounded in `explore.md` §"Risks" point 1:

> No test pins the current `null` behavior in `toDomain`. The
> `null`-asserting tests at `CustomerTest.java:230,240,345-348` and
> `CustomerMapperTest.java:505-535` test the **DTO → Domain** path,
> NOT the Entity → Domain path. This means the change is non-breaking
> on the test front: no existing test will fail when `toDomain`
> starts returning non-null VOs.

The integration test `CustomerEntityMappingIT` (whose line 524 is
the only assertion involving `toDomain(registrationDate)`) MUST also
remain green.

#### Scenario: Unit tests pass without modification

- **GIVEN** the pre-existing `CustomerEntityMapperTest` class
  (86 `toDomain` invocations today)
- **AND** the pre-existing `CustomerMapperTest` class (DTO → Domain)
- **AND** the pre-existing `CustomerTest` class (aggregate unit
  tests)
- **WHEN** `./mvnw -pl customer test` is executed against the
  change
- **THEN** the command exits with status code 0
- **AND** the count of failing tests is 0

#### Scenario: Integration tests pass without modification

- **GIVEN** the pre-existing `CustomerEntityMappingIT` class
- **WHEN** `./mvnw -pl customer verify` is executed (with
  Testcontainers spinning up SQL Server)
- **THEN** the command exits with status code 0
- **AND** the count of failing IT tests is 0

#### Scenario: No test file is modified by this change

- **GIVEN** the four modified production files
  (`AddressMapper.java`, `ContactMapper.java`, `OthersMapper.java`,
  `CustomerEntityMapper.java`)
- **WHEN** `git diff --stat customer/src/test/` is executed
- **THEN** the output lists **zero modified files** in `src/test/`
- **AND** the new tests added by DELTA-1..DELTA-4 live in a
  previously-existing test file
  (`CustomerEntityMapperTest.java`) inside new `@Nested` blocks —
  they do not create new top-level test files

### Verification (DELTA-6)

| # | Anchor | Scenario covered |
|---|--------|------------------|
| V6.1 | `./mvnw -pl customer test` exit code 0 | Unit tests green |
| V6.2 | `./mvnw -pl customer verify` exit code 0 | Integration tests green |
| V6.3 | `git diff --stat customer/src/test/` lists 0 modified files | No test file modified |

---

## Out of scope (normative)

The following items are **explicitly forbidden** by this delta and MUST
NOT be introduced by the apply phase. If a future change needs any of
them, it MUST be a separate delta with its own proposal, spec, and ADR
where applicable.

1. **No change to any DTO shape** (`CustomerDto`, `CustomerIdentificationDto`,
   `CustomerAddressDto`, `CustomerContactDto`, `*Request`). The wire
   contract already exposes `billingAddress`, `contact`, and `notes`
   as optional fields; the fix widens the populated values without
   changing the shape. Adding fields, removing fields, renaming
   fields, or adding `@Schema` constraints is out of scope.
2. **No new ADR.** ADR-007 §3.7 (read-path relaxation, bypass canonical)
   + ADR-011 §2.2 (nullable `PhoneNumber.prefix`) + ADR-011 §5
   (name/code source asymmetry) cover the change. The exploration's
   option (a) — extending `CountryColumnResolver` with a
   `resolveCountryCode(int codpais)` overload — was explicitly
   withdrawn (user decision 1, `CODPAIS` is always `0` in Wingest).
3. **No heuristic decomposition of `CAL1`** into `streetType`,
   `streetName`, `streetNumber`, `floor`, `apartment`. The whole
   `CAL1` string maps to `streetName` (user decision 2 — Wingest is
   not the source of truth, the bridge never writes back, decomposition
   is lossy on boundaries like blank floors or single-token streets).
4. **No heuristic decomposition of `PERCON`** into `firstName +
   lastName`. The whole string maps to `firstName`; `lastName` stays
   `null` (user decision 3 — same rationale).
5. **No `codpais` → alpha-2 reverse map.** The country code comes
   exclusively from `PostalCodeProjection` via
   `CountryColumnResolver.resolveCountry(entity, projection)`; the
   entity's `CODPAIS` column is vestigial (always `0`) and must NOT
   drive any new mapping (user decision 1).
6. **No change to the validated factory `Customer.create(...)`** or
   to its bypass canonical constructor — both already exist per
   ADR-007 §3.4 and the read path uses the bypass; no widening of
   required fields, no new `require(...)` checks.
7. **No change to any JPA entity** (`CustomerEntity`,
   `CustomerEntityAddress`, `CustomerEntityContact`,
   `CustomerEntityOthersFields`). All columns already exist and are
   populated by the write path; the read path catches up to the
   write path.
8. **No change to `OthersMapper.resolveRegistrationDate`** (already
   exists, works, covered by DELTA-3's sibling).
9. **No change to the write path** (`AddressMapper.apply`,
   `ContactMapper.apply`, `OthersMapper.apply`,
   `CustomerEntityMapper.apply*`). The write path stays as-is; only
   the inverse mapping is added.
10. **No use of `X.create(...)` from any new `toDomain` method.** The
    read path uses only the bypass canonical constructor
    (`new X(raw)`) on every VO and every composite (ADR-007 §1 + §3.7).
    Adding a `grep -E '\.create\(' <SubMapper>.java` check at code
    review is the gate (V1.6, V2.7).
11. **No `@Size(max=...)` or `@Pattern(...)` on any DTO field** for
    `notes`, `streetName`, `city`, `postalCode`, `province`, `email`,
    or `contactPersonFirstName` — these are domain-driven fields, not
ERP round-trip caps (per `docs/requirements/SPEC.md` RNF-3 + the
    `truncation-policy` skill).
12. **No mock of any SUT** (`CustomerEntityMapper`, `AddressMapper`,
    `ContactMapper`, `OthersMapper`) in the new tests. The
    sub-mappers are static utilities with no injectable dependencies;
    the tests construct real entities and assert on real VOs
    (per `tdd-strict` §4).
13. **No retroactive test edit.** The pre-existing `null`-asserting
    tests at `CustomerTest.java:230,240,345-348` and
    `CustomerMapperTest.java:505-535` (DTO → Domain path) stay
    unchanged.

---

## Skill resolution

- **clean-architecture** — loaded via `paths-injected`
  (read of `/Users/apple/workspace/erp/skills/clean-architecture/SKILL.md`).
- **vo-construction** — loaded via `paths-injected`
  (read of `/Users/apple/workspace/erp/skills/vo-construction/SKILL.md`).
- **tdd-strict** — loaded via `paths-injected`
  (read of `/Users/apple/workspace/erp/skills/tdd-strict/SKILL.md`).

All three were read from disk directly. The `skill()` tool does not
list project-local skills; the project's skills live under
`/Users/apple/workspace/erp/skills/` and were accessed via the file
read tool. Sections §3 (ports vs adapters), §5 (reference-data
projections) of `clean-architecture`; §1 (two-path), §3 (aggregate
bypass), §6 (read-path discipline) of `vo-construction`; and
§1 (red → green → refactor), §2 (one test per behavior), §4 (no mock
on SUT), §5 (Testcontainers IT suffix) of `tdd-strict` were applied
throughout.

---

## Artifact persisted

- **OpenSpec (authoritative)** — this file at
  `openspec/changes/null_values_in_custumer_entity_mapper/spec.md`.
  Capability root path (post-archive, projected):
  `openspec/specs/customer-entity-mapper-read-path/spec.md`.
- **Engram (cross-session mirror)** — observation saved under topic
  key `sdd/null_values_in_custumer_entity_mapper/spec`, type
  `architecture`, project `erp`, content following the
  `**What**/**Why**/**Where**/**Learned**` format.

---

## Cross-references

- **`openspec/changes/null_values_in_custumer_entity_mapper/explore.md`** —
  the exploration report that produced the four open questions
  resolved before the proposal phase.
- **`openspec/changes/null_values_in_custumer_entity_mapper/proposal.md`** —
  the proposal that this spec operationalizes (the four user decisions
  are encoded here as normative requirements, not as open questions).
- **`docs/architecture/adr/ADR-007-two-path-vo-construction.md`** —
  §3.7 (read-path validation is relaxed; legacy rows must be loadable)
  is the governing precedent for the bypass canonical on the new
  `toDomain` methods.
- **`docs/architecture/adr/ADR-011-country-and-phone-vo-split.md`** —
  §2.2 (nullable `PhoneNumber.prefix`, the bridge never maintains a
  country-prefix mapping) + §5 (name/code source asymmetry is by
  design) govern DELTA-2 and DELTA-1 respectively.
- **`docs/architecture/adr/ADR-009-politica-truncado-campos-sync-erp.md`** —
  no new fields, no truncation caps; the change reuses already-stored
  columns.
- **`docs/requirements/SPEC.md`** — RF-4 (Customer Synchronization)
  is the requirement this delta serves by closing the read-path gap
  so Datom's field-confrontation step (SPEC §"Synchronization Control")
  can detect address / contact / notes discrepancies against Wingest.
- **`AGENTS.md §10`** — hard rule "❌ Truncate round-trip fields (CIF/IBAN/BIC)
  silently or `@Size` them in the DTO" applies: no `@Size(max=...)`
  on any of the new read fields.
- **`skills/clean-architecture/SKILL.md`** — §5 reference-data
  projection pattern (the `CountryColumnResolver.resolveCountry` call
  is the projection-consumer hook, no new helper required).
- **`skills/vo-construction/SKILL.md`** — §1 (two-path convention)
  and §6 (read-path discipline) are the operative anchors for
  DELTA-1, DELTA-2, DELTA-3, DELTA-4.
- **`skills/tdd-strict/SKILL.md`** — §1 (red → green → refactor),
  §2 (behavior-shaped test names), §4 (no mock on SUT) are the operative
  anchors for the `Verification` blocks V1..V6.

---

*End of delta. Status: ready for `sdd-tasks` (design phase skipped
per orchestrator — the change is bounded, non-architectural, and the
proposal already encodes the design shape; no separate `sdd-design`
artifact is required).*