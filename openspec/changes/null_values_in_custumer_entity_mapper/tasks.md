# Tasks — null_values_in_custumer_entity_mapper

> Topic: `sdd/null_values_in_custumer_entity_mapper/tasks`
> Status: executing (manual, Option A)
> Date: 2026-10-04
> Linked: explore.md, proposal.md, spec.md

## Scope reminder

Three new static methods + three wiring lines in `CustomerEntityMapper.toDomain`. Four user decisions (2026-10-04) are normative. Lean-comment rule enforced — no `+//` in modified files.

## Forecast

- Authored changed lines: ~120-150 (3 small static methods + 3 wiring lines + ~6 new tests).
- Budget risk: **Low**.
- Decision needed before apply: **No** (well under 400 lines).

## Tasks (TDD red → green → refactor)

### T1 — `OthersMapper.resolveNotes` (DELTA-3)

- **Test first:** new `@Nested ToDomainNotes` in `CustomerEntityMapperTest.java`. Cases: `OBS="X"` → notes=`"X"`; `OBS=""` → notes=`null`; `OBS=null` → notes=`null`; `OBS="   "` → notes=`null` (whitespace tolerant).
- **Implementation:** add `public static String resolveNotes(CustomerEntityOthersFields others)` in `OthersMapper.java`. Returns `others.getObs()` only when non-blank; `null` otherwise. No `MappingUtils.nz`.
- **Verification:** `./mvnw -pl customer test -Dtest=CustomerEntityMapperTest#ToDomainNotes*`.
- **Commit message:** `feat(customer): map entity OBS column to notes on read path`.

### T2 — `ContactMapper.toDomain` (DELTA-2)

- **Test first:** new `@Nested ToDomainContact` in `CustomerEntityMapperTest.java`. Cases: full contact → firstName=PERCON (whole string), lastName=null, phone.prefix=null, phone.localNumber=TEL1, email=EMAIL; blank fields → empty sub-VOs without throwing.
- **Implementation:** add `public static CustomerContact toDomain(CustomerEntityContact w)` in `ContactMapper.java`. Use bypass canonical for all sub-VOs (`new PhoneNumber(null, ...)`, `new Email(...)`, `new ContactPersonFirstName(...)`, `new ContactPersonLastName(null)`).
- **Verification:** `./mvnw -pl customer test -Dtest=CustomerEntityMapperTest#ToDomainContact*`.
- **Commit message:** `feat(customer): map entity contact columns on read path`.

### T3 — `AddressMapper.toDomain` (DELTA-1)

- **Test first:** new `@Nested ToDomainAddress` in `CustomerEntityMapperTest.java`. Cases: full entity + ES projection → country from projection, province from projection, city=projection.city(), postalCode=CODPOS, streetName=CAL1, all other street sub-VOs null; projection null → country.code="ES", country.name=entity.address.PAIS, province=entity.address.ESTADO.
- **Implementation:** add `public static CustomerAddress toDomain(CustomerEntity entity, PostalCodeProjection projection)` in `AddressMapper.java`. Reuse `CountryColumnResolver.resolveCountry(entity, projection)`. Take the full entity (not just the embeddable) so the country resolver can fall back to `entity.address.pais`.
- **Verification:** `./mvnw -pl customer test -Dtest=CustomerEntityMapperTest#ToDomainAddress*`.
- **Commit message:** `feat(customer): map entity address columns on read path`.

### T4 — Wire `CustomerEntityMapper.toDomain` (DELTA-4)

- **Test first:** add a test in `CustomerEntityMapperTest.java` confirming that `toDomain` no longer passes literal `null` for arguments 4, 5, 7 — covered indirectly by T1/T2/T3 plus the existing `ToDomainRegistrationDate` test. A new `@Nested ToDomainOrchestrator` test confirms full wiring end-to-end.
- **Implementation:** replace the three `null` arguments in `CustomerEntityMapper.toDomain` (L58/L59/L61) with the three sub-mapper calls.
- **Verification:** `./mvnw -pl customer verify`.
- **Commit message:** `feat(customer): wire address, contact, and notes in toDomain`.

### T5 — Lean-comment gate (DELTA-5)

- **Test first:** `git diff` filtered by `+//` must show zero additions in modified files (USER REQUIREMENT).
- **Implementation:** ensure none of the new code carries comments.
- **Verification:** `git diff -- '*.java' | grep -E '^\+.*//' | grep -v '+++ '` returns nothing.

### T6 — Zero regression (DELTA-6)

- **Verification:** `./mvnw -pl customer test` and `./mvnw -pl customer verify` pass without modifying any existing test.

## Skill resolution

`paths-injected` for `clean-architecture`, `vo-construction`, `tdd-strict`. `work-unit-commits` applied per task commit messages.