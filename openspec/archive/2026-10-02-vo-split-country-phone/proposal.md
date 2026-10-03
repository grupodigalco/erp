# Proposal: `vo-split-country-phone` — Split `Country` into `CountryCode + Country`; decouple `PhoneNumber` from country

> Change: `vo-split-country-phone`
> Artifact store: **openspec** (file: `openspec/vo-split-country-phone/proposal.md`)
> Subsystem: `shared/` (4 VOs new/refactor + 1 exception new + 1 wire DTO new), `customer/` (3 DTOs modified + 3 VOs refactored + 1 mapper refactored + 1 mapper minimal), `docs/` (ADR-011 NEW + ADR-006 UPDATE)
> TDD mode: ACTIVE (AGENTS.md §5). Red → green → refactor per task.
> Delivery: work-unit commits on a feature branch; **no PR creation** (per AGENTS.md §9).

---

## 1. Summary

The bridge today carries country information through a single `Country(String code)`
record (alpha-2 per ADR-006), and the phone number carries the country alongside
the prefix — `record PhoneNumber(Country country, String prefix, String number)`.
That design produced **two compounding smells**:

1. **`Country` cannot carry a name** (ADR-006 §4.2(3) was explicit: "intentionally
   minimal"), but Datom sends the country name on the wire and the bridge silently
   drops it. Round-trip via DTO loses the name.
2. **`PhoneNumber` carries both `country` and `prefix`** — they correlate (ES ↔ +34,
   IT ↔ +39, FR ↔ +33) but the VO does not enforce the correlation. Worse, the
   field name `country` on `PhoneNumber` shadows the same-named field on
   `CustomerAddress`, making the wire shape `(phoneCountryCode, phonePrefix,
   phoneNumber)` redundant.

This change **splits `Country` into `CountryCode + Country`** (the leaf holds the
alpha-2 code; the composite holds the code + name), **introduces `PhonePrefix` as
a leaf** (validated E.164 `+\d{1,4}`), and **refactors `PhoneNumber` to
`PhonePrefix + SubscriberNumber`** (no country). `VatNumber` is reduced to take
`CountryCode` (not `Country`) per ADR-006 §1.4 carrier semantics. `CustomerIdentification`
and `CustomerAddress` rename their field `countryCode` → `country` (it always
held a `Country` VO; the name was misleading). `CustomerContactDto` drops the
`phoneCountryCode` wire field — the phone's country is implicit in the E.164 prefix.

The change is **not** a refactor; it is a **structural pivot** that **relaxes** the
explicit decision of ADR-006 §4.2(3) ("country is intentionally minimal"). ADR-011
captures the architectural rationale; this proposal carries the slice plan,
risk restatement, and acceptance criteria. Work is sliced into four work-unit
commits to stay under the 400-line review budget (AGENTS.md §9).

---

## 2. Motivation

### 2.1 Country name is needed for round-trip with Datom

**Today**: Datom sends `POST /api/v1/customers` with `identification.countryCode = "ES"`
and `address.countryCode = "ES"`. The bridge maps to `new Country("ES")` — the name is
lost. The DTO response echoes only the alpha-2 code. If Datom wants the country name
in the response (for UI display, audit logging, or downstream reporting), it has to
do a separate lookup against its own country table. This is duplicative.

**After**: Datom sends `identification.country = { countryCode: "ES", name: "España" }`
and `address.country = { countryCode: "ES", name: "España" }`. The bridge maps to
`Country.create("ES", "España")` (validated: alpha-2 + non-blank name). The response
echoes the full `Country` record. The bridge never tries to interpret the name; it
just round-trips it.

### 2.2 Phone no longer needs a country field

**Today**: `PhoneNumber` carries `(Country country, String prefix, String number)`.
The `(country, prefix)` pair is redundant — the country `ES` ALWAYS pairs with prefix
`+34`, and the prefix `+34` ALWAYS identifies the country `ES`. The bridge does
not validate the pairing (per the Javadoc: *"The mapping from country to prefix is
not enforced here — that responsibility belongs to the adapter that talks to
the external ERP."*). The pair is dead weight.

**After**: `PhoneNumber` carries `(PhonePrefix prefix, String subscriberNumber)`.
The `PhonePrefix` VO encodes the country implicitly via E.164. The bridge does
not need to maintain a `(country, prefix)` correlation table; the `prefix` IS the
country for dialable purposes. The country identity belongs to `Customer` (via
`CustomerIdentification.country`), not to the phone.

### 2.3 CustomerAddress needs the full country (with name)

`CustomerAddress` is for billing addresses; an address needs the country's full name
to be a valid mailing address (the field is informational and required for any
downstream label printing, verifactu compliance, or audit trail). After this
change, `CustomerAddress.country` is a full `Country(CountryCode, name)` — same
shape as `CustomerIdentification.country`. The decision is **explicit**: address
fields keep the name, fiscal fields keep the name, and only the **inner VAT
reference** (`VatNumber`) reduces to `CountryCode` because the name is operationally
unuseful at the VAT carrier level.

### 2.4 VatNumber carrier reduced to CountryCode (not Country)

`VatNumber` is documented as a "carrier" per ADR-006 §1.4: the bridge does NOT
validate VAT format. The country name is not useful for VAT validation (which
would be done by Datom's UI or by Wingest's own gatekeeper). Reducing
`VatNumber` to `VatNumber(CountryCode code, String value)` makes the carrier
minimal and aligns with the "we trust Datom for business validity" posture
of ADR-006 §3.1.

---

## 3. Scope (the WHAT)

### 3.1 In Scope (concrete deliverables)

**Domain (`shared/`)**:

- `shared/domain/valueobjects/CountryCode.java` — **NEW**. `record CountryCode(String value)`,
  validates `[A-Z]{2}` per the existing alpha-2 invariant. Two construction paths
  per ADR-007.
- `shared/domain/valueobjects/PhonePrefix.java` — **NEW**. `record PhonePrefix(String value)`,
  validates `^\+\d{1,4}$`. Two construction paths.
- `shared/domain/valueobjects/Country.java` — **REFACTOR**. `record Country(CountryCode code, String name)`.
  `code()` returns `CountryCode` (not `String`). `Country.create(String, String)` and
  `Country.create(CountryCode, String)` factories. `name` non-null + non-blank.
- `shared/domain/valueobjects/PhoneNumber.java` — **REFACTOR**. `record PhoneNumber(PhonePrefix prefix, String subscriberNumber)`.
  `prefix` nullable; if non-null, must match `+\d{1,4}`. `subscriberNumber` non-blank.
- `shared/domain/valueobjects/VatNumber.java` — **REFACTOR**. `record VatNumber(CountryCode code, String value)`.
  Carrier per ADR-006 §1.4. No regex. Null-args only.
- `shared/domain/exception/InvalidPhonePrefixException.java` — **NEW**. Extends `DomainException`.
- `shared/domain/exception/InvalidPhoneNumberException.java` — **UNCHANGED** but now used by `PhoneNumber`
  for the subscriber-number field only.
- `shared/domain/exception/InvalidCountryException.java` — **UNCHANGED**. Used by `CountryCode.create(...)`.

**Application (`shared/`)**:

- `shared/application/dto/CountryDto.java` — **NEW**. `record CountryDto(String countryCode, String name)`.
  Co-located in `shared/` because ≥2 modules will consume `Country` (customer/ now;
  provider/ and others in future changes per ADR-005 §6).

**Domain (`customer/`)**:

- `customer/domain/valueobjects/CustomerIdentification.java` — **REFACTOR**. Field `Country countryCode`
  → `Country country` (rename + type composite).
- `customer/domain/valueobjects/CustomerAddress.java` — **REFACTOR**. Same field rename + new `.create(String, String, ...)` signature.
- `customer/domain/valueobjects/CustomerContact.java` — **REFACTOR**. `.create(String prefix, String number)` (drop the phone country arg).

**Application (`customer/`)**:

- `customer/application/dto/CustomerIdentificationDto.java` — **REFACTOR**. `String countryCode` → `CountryDto country`.
- `customer/application/dto/CustomerAddressDto.java` — **REFACTOR**. `String addressCountryCode` → `CountryDto country`.
- `customer/application/dto/CustomerContactDto.java` — **REFACTOR**. Drop `String phoneCountryCode`. Wire shape flat: `(phonePrefix, phoneNumber)`.
- `customer/application/usecase/CustomerMapper.java` — **REFACTOR**. Builds `Country`, `VatNumber`, `PhoneNumber` with the new signatures. Round-trip inverse in `.toDto(...)`.

**Infrastructure (`customer/`)**:

- `customer/infrastructure/external/wingest/mapper/CustomerEntityMapper.java` — **MINIMAL**. `toDomain` placeholders use `new Country(new CountryCode("ES"), null)` and `new VatNumber(new CountryCode("ES"), "...")` (bypass canonical constructors per ADR-007). `applyContact` chain changes: `phone().prefix().value()` (with null-guard) + `phone.subscriberNumber()`. `resolveCif` chain: `id.country().code().value()`.
- `customer/infrastructure/external/wingest/adapter/WingestCustomerGateway.java` — **MINIMAL**. Error message chain: `customer.billingAddress().country().code().value()`.

**Tests (heavy)**:

- `shared/src/test/.../CountryTest.java` — **REWRITE**. Tests for the new `Country(CountryCode, String)` plus a new nested `CountryCode` suite.
- `shared/src/test/.../PhonePrefixTest.java` — **NEW**. Tests for `PhonePrefix.create(String)` (validates `+\d{1,4}`, null/blank rejected, bypass canonical).
- `shared/src/test/.../PhoneNumberTest.java` — **REWRITE**. Tests for the new `PhoneNumber(PhonePrefix, String)` (prefix nullable, sync).
- `shared/src/test/.../VatNumberTest.java` — **REWRITE**. VatNumber now takes `CountryCode`. Null-args preserved; regex tests remain DELETED (carrier).
- `shared/src/test/.../LocatePostalCodeUseCaseImplTest.java` — **MECHANICAL**. `new Country("ES")` → `new Country(new CountryCode("ES"), null)`.
- `shared/src/test/.../infrastructure/external/wingest/postalcodes/repository/WingestPostalCodeGatewayTest.java` — **MECHANICAL**.
- `customer/src/test/.../domain/valueobjects/CustomerIdentificationTest.java` — **REWRITE**. ~13 sites.
- `customer/src/test/.../domain/valueobjects/CustomerAddressTest.java` — **REWRITE**. ~10 sites.
- `customer/src/test/.../domain/valueobjects/CustomerContactTest.java` — **REWRITE**. ~6 sites.
- `customer/src/test/.../domain/entities/CustomerTest.java` — **REWRITE**. ~10 sites.
- `customer/src/test/.../application/usecase/CustomerMapperTest.java` — **REWRITE**. ~10 sites.
- `customer/src/test/.../infrastructure/external/wingest/testutil/CustomerMother.java` — **REWRITE**. ~6 sites.
- `customer/src/test/.../infrastructure/external/wingest/mapper/CustomerEntityMapperTest.java` — **MECHANICAL**. ~5 sites.
- `customer/src/test/.../infrastructure/http/controller/CustomerControllerSyncTest.java` — **REWRITE**. JSON payload restructure (DROP `phoneCountryCode`; `countryCode` → `country: { countryCode, name }`).
- `customer/src/test/.../infrastructure/http/controller/CustomerControllerSecurityTest.java` — **REWRITE**. Same JSON restructure.

**Docs**:

- `docs/architecture/adr/ADR-011-country-and-phone-vo-split.md` — **NEW**.
- `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` — **UPDATE** (§1.4 VatNumber; §2.1 Country composite; §7 cross-refs).

### 3.2 Out of Scope (explicit)

- **Other modules** (`provider/`, `catalog/`, `sales/`, `purchasing/`) — none currently use `Country` / `PhoneNumber` / `VatNumber`. They inherit the new VOs when their own use cases are implemented.
- **Wingest `pais` table adapter** — out of scope. The `name` and `phonePrefix` come from Datom in the DTO; if a future Wingest `pais` reference table is needed, it is a separate change per ADR-005 §6.
- **`CustomerEntity`** (and its embeddables) — unchanged. The entity is held in sync with Wingest's DDL; this change does not modify Wingest's surface.
- **`data.sql`** — unchanged.
- **`CustomerController`** — unchanged in code (DTOs serialize via Jackson; only `@Schema` updates live in the DTOs themselves).
- **Testcontainers swap from H2 `MODE=MSSQLServer`** — deferred per AGENTS.md §6.2.
- **PR creation** — none, per AGENTS.md §9.

---

## 4. Approach (the HOW)

Four sequential slices. Each slice is its own work-unit commit, scoped to keep
the diff under the 400-line review budget. TDD is strict per AGENTS.md §5:
red test first, then production code to green, then refactor.

### 4.1 Slice 1 — `shared/` VOs new/refactor + tests

- **Files**: `shared/.../CountryCode.java` (NEW), `shared/.../PhonePrefix.java` (NEW),
  `shared/.../InvalidPhonePrefixException.java` (NEW), `shared/.../Country.java` (REFACTOR),
  `shared/.../PhoneNumber.java` (REFACTOR), `shared/.../VatNumber.java` (REFACTOR),
  `shared/src/test/.../CountryTest.java` (REWRITE), `shared/src/test/.../PhonePrefixTest.java` (NEW),
  `shared/src/test/.../PhoneNumberTest.java` (REWRITE), `shared/src/test/.../VatNumberTest.java` (REWRITE).
- **Slice outcome**: the new `CountryCode`, `PhonePrefix`, `Country`, `PhoneNumber`,
  `VatNumber` VOs are all in place with the locked signatures. The only callers
  that compile against them are the `shared/` tests; no production wiring touched.
- **Acceptance**: `./mvnw -pl shared test` runs green. `CountryTest`, `PhonePrefixTest`,
  `PhoneNumberTest`, `VatNumberTest` pass with the new signatures.

### 4.2 Slice 2 — `shared/` wire DTO + `customer/` DTOs/VOs/mapper refactor + tests

- **Files**: `shared/.../CountryDto.java` (NEW),
  `customer/.../CustomerIdentification.java` (REFACTOR), `customer/.../CustomerAddress.java` (REFACTOR),
  `customer/.../CustomerContact.java` (REFACTOR),
  `customer/.../CustomerIdentificationDto.java` (REFACTOR), `customer/.../CustomerAddressDto.java` (REFACTOR),
  `customer/.../CustomerContactDto.java` (REFACTOR),
  `customer/.../CustomerMapper.java` (REFACTOR),
  `customer/src/test/.../CustomerIdentificationTest.java` (REWRITE),
  `customer/src/test/.../CustomerAddressTest.java` (REWRITE),
  `customer/src/test/.../CustomerContactTest.java` (REWRITE),
  `customer/src/test/.../CustomerTest.java` (REWRITE),
  `customer/src/test/.../CustomerMapperTest.java` (REWRITE),
  `customer/src/test/.../CustomerMother.java` (REWRITE),
  `customer/src/test/.../CustomerControllerSyncTest.java` (REWRITE),
  `customer/src/test/.../CustomerControllerSecurityTest.java` (REWRITE).
- **Slice outcome**: the wire DTOs grow; the customer domain VOs accept the new
  shapes; `CustomerMapper.toDomain` builds `Country.create(code, name)`,
  `VatNumber.create(countryCode, vat)`, `PhoneNumber.create(prefix, number)`;
  the round-trip inverse works.
- **Acceptance**: `./mvnw -pl shared,customer test` runs green.
  `CustomerControllerSyncTest` and `CustomerControllerSecurityTest` pass with the
  new JSON payloads.

### 4.3 Slice 3 — `customer/` infrastructure minimal + tests

- **Files**: `customer/.../CustomerEntityMapper.java` (MINIMAL — placeholders +
  applyContact chain + resolveCif chain), `customer/.../WingestCustomerGateway.java` (MINIMAL —
  error message chain), `customer/src/test/.../CustomerEntityMapperTest.java` (MECHANICAL).
- **Slice outcome**: the Wingest adapter continues to compile and run end-to-end.
  `applyContact` handles the `prefix == null` case (writes `tel1 = subscriberNumber` only).
- **Acceptance**: `./mvnw -pl customer verify` runs green.

### 4.4 Slice 4 — ADR-011 + ADR-006 update + delta spec

- **Files**: `docs/architecture/adr/ADR-011-country-and-phone-vo-split.md` (NEW),
  `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` (UPDATE).
- **Slice outcome**: ADR-011 captures the architectural rationale and the relaxation
  of ADR-006 §4.2(3). ADR-006 §1.4 / §2.1 / §7 are updated. Status flips to
  `accepted` at archive time.
- **Acceptance**: `docs/architecture/adr/ADR-011-...md` exists; ADR-006 §7 lists
  ADR-011 as a cross-reference; `git grep -n 'InvalidPhoneNumberException("country"' .` returns 0 results.

### 4.5 Slice ordering rationale

Slices 1 → 2 → 3 are stacked in dependency order: the new VOs must land in `shared/`
before `CustomerMapper` can build them; the customer DTO/VOs must land before the
mappers can compile against them; the mapper placeholders (`toDomain`) must
compile before the entity mapper tests can run. Slice 4 is docs-only and lands
last so the ADR-011 ratification lines up with the actual code.

### 4.6 TDD cycle (test-first, AGENTS.md §5)

For each slice, the cycle is RED → GREEN → REFACTOR:

1. **Slice 1** — Write `PhonePrefixTest` first (`PhonePrefix.create("+34")` accepted,
   `"+abc"` rejected, `""` rejected). Run `./mvnw -pl shared test` — red. Implement
   `PhonePrefix.java`. Green. Refactor `Country.java` + `VatNumber.java` + `PhoneNumber.java`
   in the same test-driven loop. Each new VO follows its own RED → GREEN cycle.
2. **Slice 2** — Write `CustomerContactTest` scenarios for the new shape first
   (`PhoneNumber.create("+34", "981123456")` accepted, `PhoneNumber.create(null, "981123456")` accepted,
   `PhoneNumber.create("+abc", "...")` rejected). Run — red. Refactor `CustomerContact.java`
   and `CustomerContactDto.java`. Green. Apply the same cycle to `CustomerIdentification`
   and `CustomerAddress`.
3. **Slice 3** — Adjust `CustomerEntityMapper` placeholders with green tests behind
   them. No new behaviour; just compile-and-pass.
4. **Slice 4** — Docs are not TDD-driven. ADR-011 is authored with this proposal
   and refined during the spec phase.

---

## 5. Dependency Graph

```
sdd-explore (DONE) ──┐
                     │
                     ├──> sdd-propose (THIS) ──> sdd-spec ──> sdd-design ──> sdd-tasks ──> sdd-apply ──> sdd-verify ──> sdd-archive
                     │
sdd-init/erp ────────┘
```

- **Explicit dependency on `sdd-explore`** (DONE, status `ok`).
- **Independent of other in-flight changes.** No other `openspec/` change is
  currently active. The four work-unit commits do not conflict.
- **Downstream consumers** (provider, sales, purchasing) pick up the new `Country`
  / `PhoneNumber` / `VatNumber` signatures for free when their use cases are
  implemented (separate change each).

---

## 6. Checkpoints (commit-level slices)

Each checkpoint is a single work-unit commit. The diff size is the estimated
`git diff --stat` after the commit, against the parent.

| # | Slice | Commit summary | Diff size | Outcome (verifiable) |
|---|---|---|---|---|
| **S1** | Slice 1 — `shared/` VOs | `refactor(shared): split Country into CountryCode+Country; introduce PhonePrefix; reshape PhoneNumber' | ~250 LoC | `./mvnw -pl shared test` green; `CountryTest`, `PhonePrefixTest`, `PhoneNumberTest`, `VatNumberTest` pass with the new signatures |
| **S2** | Slice 2 — wire DTO + `customer/` DTOs/VOs/mapper + tests | `feat(customer): wire country DTO; rename countryCode→country; drop phoneCountryCode' | ~350 LoC | `./mvnw -pl shared,customer test` green; JSON payloads updated; `CustomerMapperTest` round-trip works |
| **S3** | Slice 3 — `customer/` infrastructure minimal | `chore(customer): update mapper placeholders + applyContact chain for new VOs' | ~80 LoC | `./mvnw -pl customer verify` green; `CustomerEntityMapperTest` passes; `applyContact` handles `prefix == null` |
| **S4** | Slice 4 — ADR-011 + ADR-006 update | `docs(architecture): ADR-011 country and phone VO split; update ADR-006 cross-references' | ~250 LoC | `docs/architecture/adr/ADR-011-country-and-phone-vo-split.md` exists; ADR-006 §7 lists ADR-011 |

**Total: ~930 LoC across 4 commits** — above the 400-line single-PR budget,
so each commit must land under 400 LoC. The per-slice breakdown keeps each
commit under 400 LoC.

**Verification command** (run after S4 lands):

```bash
JAVA_HOME=$(/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home) \
  ./mvnw -pl shared,customer,app verify
```

---

## 7. Risks

| # | Risk | Likelihood | Mitigation |
|---|------|------------|------------|
| **R1** | Breaking wire contract con Datom (3 DTOs crecen, `phoneCountryCode` se elimina) | Medium | Release notes coordinadas; el nuevo JSON es backward-compatible con un cliente que envíe `countryCode` legacy? **NO** — el cambio es breaking. Datom debe actualizar. |
| **R2** | Country-name sin consumidor operacional (`name` round-trip only) | Low | ADR-011 §5 declara el round-trip-only; la entidad sigue recibiendo el nombre del país desde `PostalCodeProjection` (Wingest), no desde el dominio. |
| **R3** | `PhonePrefix` E.164 acepta códigos no-geográficos (+800, +808) | Low | El bridge no valida geografía; ADR-011 §3 lo declara. Si un operador Datom tipea `+800-...`, el bridge lo acepta y lo pasa a Wingest. |
| **R4** | `applyContact` con `prefix == null` | Low | Decisión (a) del usuario: `tel1 = subscriberNumber` (sin prefijo). Wingest acepta el número tal cual. |
| **R5** | Cascade de rename `countryCode` → `country` (campo, no tipo) | Low | Mecánico; grep sistemático; ~30 sitios. Sin colisión con otros `countryCode` en el repo. |
| **R6** | VatNumber pierde trazabilidad del nombre | Low | Caller (`CustomerIdentification.country`) sigue cargando el `Country` con nombre; logs usan el caller. |
| **R7** | Doble fuente de "name": DTO-side vs entity-side (Wingest) | Low | Operacionalmente el operador Datom ve "Spain" en la respuesta; la DB tiene "España". By-design; ADR-011 §5 lo declara. |

---

## 8. Out of Band (deferred)

These items are intentionally NOT in this change:

- **Wingest `pais` reference table** — if a future requirement needs the country
  name to come from Wingest (not Datom), introduce a new `ErpCountryGateway`
  port + Wingest adapter per ADR-005 §6. Out of scope.
- **Provider / catalog / sales / purchasing modules** — none currently use the
  affected types. They pick up the new VOs when their own use cases land.
- **Testcontainers swap from H2 `MODE=MSSQLServer`** — AGENTS.md §6.2 defers to
  `wingest-customer-adapter` / `wingest-postal-codes-adapter`.
- **`@RestControllerAdvice` for framework exceptions** — out of scope.
- **PR creation** — none, per AGENTS.md §9.

---

## 9. Rollback Plan

If this change ships and must be reverted:

1. **Revert the four work-unit commits** in reverse order (S4 → S3 → S2 → S1).
   The change is isolated to `shared/`, `customer/`, `openspec/`, and `docs/` —
   no production wiring touched.
2. **No production DataSource config touched.** AGENTS.md §6.2 — the production
   Wingest DataSource is deferred to the `wingest-customer-adapter` change.
   Reverting does not break a connection to Wingest because there is no
   production wiring yet.
3. **Wire contract reverts** to the old shape: `countryCode: "ES"` (single
   String), `addressCountryCode: "ES"`, `phoneCountryCode: "ES"` (present).
   Datom's caller code returns to working with the old schema.
4. **No persistent state changes.** The H2 test profile is reset between tests.
   Production data is untouched.
5. **One side effect**: any Datom operator that already adapted to the new wire
   shape will see a 500/422 during the revert window. Documented via release notes.

**Rollback cost**: ~15 minutes (`git revert` + clean rebuild + smoke test). Low
blast radius.

---

## 10. Dependencies

- **Internal**: `shared/.../result/Result` (reused). `shared/.../domain/exception/DomainException`
  (reused). `shared/.../application/usecase/LocatePostalCodeUseCase` (unchanged signature).
  `customer/.../application/usecase/ErrorSincronizacion` (unchanged).
- **External**: Wingest DDL — unchanged. Production verification is a separate
  task.
- **Datom**: must update the wire caller to (a) send `country: { countryCode,
  name }` instead of `countryCode: "ES"`, and (b) drop the `phoneCountryCode`
  field. Coordinated via release notes.
- **Build**: no new dependencies. All work in already-existing Maven modules.
- **Blockers**: none. `sdd-explore` is complete. The user has resolved all 6
  product decisions + 1 micro-fork.

---

## 11. Success Criteria

- [ ] `./mvnw -pl shared test` runs green after Slice 1: `CountryTest`, `PhonePrefixTest`,
  `PhoneNumberTest`, `VatNumberTest` pass with the new signatures.
- [ ] `./mvnw -pl shared,customer test` runs green after Slice 2: the wire DTOs
  grow; `CustomerMapper.toDomain` builds `Country.create(code, name)`,
  `VatNumber.create(countryCode, vat)`, `PhoneNumber.create(prefix, number)`;
  the JSON `customerControllerSyncTest` payloads use the new shape.
- [ ] `./mvnw -pl customer verify` runs green after Slice 3:
  `CustomerEntityMapperTest` passes with the new placeholder chains.
- [ ] `./mvnw -pl shared,customer,app verify` runs green end-to-end after Slice 4.
- [ ] `docs/architecture/adr/ADR-011-country-and-phone-vo-split.md` exists with
  status `proposed`. After archive, status flips to `accepted`.
- [ ] ADR-006 §1.4 mentions `VatNumber(CountryCode, String)` (not `Country`).
- [ ] ADR-006 §7 cross-references ADR-011.
- [ ] `grep -r 'phone.country()' customer/src/main` returns 0 results.
- [ ] `grep -r 'new PhoneNumber(Country' customer/src/main shared/src/main` returns 0 results.
- [ ] `grep -r 'phoneCountryCode' customer/src/main` returns 0 results.
- [ ] Conventional commit messages on each work-unit commit (`refactor(shared):`,
  `feat(customer):`, `chore(customer):`, `docs(architecture):`). No "Co-Authored-By"
  or AI attribution per AGENTS.md.
- [ ] No PR creation, no remote push — work-unit commits on the feature branch.

---

## 12. Capabilities (the CONTRACT with `sdd-spec`)

> Researched `openspec/specs/` — the only existing capabilities are
> `postal-code-lookup` and `payment-method-lookup`. Neither's spec changes
> at the requirements level: the postal lookup still takes `Country` (the
> VO shape changes internally, but the lookup's contract with callers is
> unchanged). The customer module has no active capability spec yet — the
> `customer-sync` capability is owned by a future change.

### New Capabilities

- **None.** The change introduces no new capability. The wire shape of the
  customer DTOs changes, but the customer-sync capability (when it gets a
  spec) will absorb the new shape at that time.

### Modified Capabilities

- **None.** `postal-code-lookup`'s requirements are unchanged — the VO shape
  changes, but the cascade contract with callers is identical (still takes
  `Country`, still returns `PostalCodeProjection`). No delta spec needed.

The sdd-spec phase will produce **no delta specs** for this change. Any future
`customer-sync` capability will inherit the new VOs and DTOs.

---

## 13. Deliverables preview (for `sdd-tasks`)

> High-level task groups. NOT broken into actionable tasks with checks yet —
> that's the next phase.

- **T1** — `CountryCode` VO (Slice 1). ~30 LoC production + ~30 LoC tests.
- **T2** — `PhonePrefix` VO + `InvalidPhonePrefixException` (Slice 1). ~30 LoC
  production + ~30 LoC tests.
- **T3** — `Country` VO refactor (Slice 1). ~30 LoC production + ~30 LoC tests.
- **T4** — `PhoneNumber` VO refactor (Slice 1). ~30 LoC production + ~50 LoC tests.
- **T5** — `VatNumber` VO refactor (Slice 1). ~10 LoC production + ~20 LoC tests.
- **T6** — `CountryDto` wire DTO (Slice 2). ~25 LoC production.
- **T7** — `CustomerIdentification` + `CustomerAddress` + `CustomerContact` VO refactor
  (Slice 2). ~50 LoC production + ~80 LoC tests.
- **T8** — 3 customer DTOs refactor (Slice 2). ~50 LoC production + ~30 LoC tests
  (JSON payloads).
- **T9** — `CustomerMapper` refactor (Slice 2). ~30 LoC production + ~50 LoC tests.
- **T10** — `CustomerMother` refactor (Slice 2). ~30 LoC.
- **T11** — `CustomerEntityMapper` placeholders + `applyContact` chain (Slice 3).
  ~20 LoC production + ~30 LoC tests.
- **T12** — `WingestCustomerGateway` error message chain (Slice 3). ~3 LoC production.
- **T13** — ADR-011 NEW (Slice 4). ~250 LoC docs.
- **T14** — ADR-006 UPDATE (Slice 4). ~10 LoC docs.

Total LoC estimate: **~930 LoC** across 4 work-unit commits. Per-commit average:
~230 LoC, under the 400-line budget. No chained PR needed; single-branch delivery
with work-unit commits.

---

## 14. Review Workload Forecast

| Group | Production LoC | Test LoC | Docs LoC | Total |
|---|---|---|---|---|
| Slice 1 (T1+T2+T3+T4+T5) | ~130 | ~160 | — | ~290 |
| Slice 2 (T6+T7+T8+T9+T10) | ~155 | ~190 | — | ~50 |
| Slice 3 (T11+T12) | ~23 | ~30 | — | ~53 |
| Slice 4 (T13+T14) | — | — | ~260 | ~260 |
| **TOTAL** | **~308** | **~380** | **~260** | **~948** |

This is above the 400-line single-PR review budget by a factor of ~2.4x.
The work-unit commit slicing keeps each commit under 400 LoC, so the
delivery remains feasible.

**Forecast: medium risk for review** — the diffs are large in absolute
terms but the slicing is clean and each commit has a measurable outcome
(see §6).

---

*End of proposal. No code produced. No file outside
`openspec/vo-split-country-phone/` and
`docs/architecture/adr/ADR-011-country-and-phone-vo-split.md` created.*