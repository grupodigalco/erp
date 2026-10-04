# Explore — null values in CustomerEntityMapper (change: `null_values_in_custumer_entity_mapper`)

> Topic: `sdd/null_values_in_custumer_entity_mapper/explore`
> Status: completed
> Date: 2026-10-04

## Executive summary (Spanish)

`CustomerEntityMapper.toDomain` está dejando tres atributos en `null` (líneas 58, 59 y 61 de `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapper.java`): `billingAddress`, `contact` y `notes`. Los tres campos existen tanto en el agregado `Customer` (donde `billingAddress` y `contact` son opcionales por diseño, `notes` es el único escalar nullable) como en el DTO HTTP de salida (`CustomerDto` líneas 37, 41 y 50), por lo que Datom hoy recibe esos tres campos sistemáticamente en `null` en el read path.

Los datos ESTÁN en la entidad JPA — todas las columnas existen (`address.CAL1/CAL2/CODPOS/POB/ESTADO/PAIS/CODPAIS`, `contact.TEL1/EMAIL/PERCON`, `othersFields.OBS`). El problema es estrictamente del lado mapper: el código inverso (`AddressMapper.toDomain`, `ContactMapper.toDomain`, `notes` desde `obs`) no está implementado. Los sub-mappers hoy solo exponen `static apply(...)` (write path); el método inverso `toDomain` solo existe en `IdentificationMapper`, `CommercialMapper`, `PaymentMethodMapper` y `OthersMapper.resolveRegistrationDate`.

Recomendación: agregar `static toDomain(...)` en `AddressMapper`, `ContactMapper` y (para `notes`) en `OthersMapper`, invocarlos desde `CustomerEntityMapper.toDomain`. Tres consideraciones técnicas no triviales que la propuesta debe resolver: (1) `CustomerAddress` requiere un `Country` VO que combine código alfa-2 + nombre — la entidad solo tiene `codpais` numérico y `pais` textual, hace falta un mapeo num→alfa-2 o aceptar el riesgo de asimetría; (2) `concatStreet` y `concatContactName` son one-way (concat), la descomposición inversa es con pérdida; (3) `notes` se mapea directo desde `entity.othersFields.obs` con `MappingUtils.nz` y el bypass canonical de `Customer` (per ADR-007).

No hay tests pinning la conducta actual `null` en `toDomain` para esos tres campos (los tests que asertan `isNull()` son de la DTO→Domain mapper, no del Entity→Domain). Cero riesgo de regresión en la suite actual.

## Current state

`CustomerEntityMapper.toDomain` (líneas 50-63):

```java
public static Customer toDomain(CustomerEntity entity, PostalCodeProjection postalProjection) {
    if (entity == null) {
        return null;
    }
    return new Customer(
            IdentificationMapper.toDomain(entity, postalProjection),
            CommercialMapper.toDomain(entity.getCommercial()),
            PaymentMethodMapper.toDomain(entity.getPaymentMethod()),
            null,                                                     // ← arg 4: billingAddress (L58)
            null,                                                     // ← arg 5: contact (L59)
            OthersMapper.resolveRegistrationDate(entity.getOthersFields()),
            null,                                                     // ← arg 7: notes (L61)
            !entity.getOthersFields().isBloquear());
}
```

The constructor signature (`customer/.../domain/entities/Customer.java:86-102`) takes 8 arguments; 3 of them are passed as hard-coded `null`. The other two `null`-tolerant scalars are wired (`registrationDate` is derived; `active` is derived from `bloquear`).

## Pattern observed (in this codebase)

The inverse mapping (`Entity → Domain`) for each phase is a `static toDomain(...)` method on the corresponding sub-mapper. Today's state:

| Phase | Write path (`apply`) | Read path (`toDomain`) |
|---|---|---|
| Identification | `IdentificationMapper.toEntity` | `IdentificationMapper.toDomain` ✅ |
| Commercial | `CommercialMapper.apply` | `CommercialMapper.toDomain` ✅ |
| PaymentMethod | `PaymentMethodMapper.apply` | `PaymentMethodMapper.toDomain` ✅ |
| **Address** | `AddressMapper.apply` | **MISSING** ❌ |
| **Contact** | `ContactMapper.apply` | **MISSING** ❌ |
| OthersFields | `OthersMapper.apply` | `resolveRegistrationDate` ✅ (only `fecalt → registrationDate`; `obs → notes` is **MISSING** ❌) |

Sub-mappers are static utility classes (`final class` with private constructor and `static` methods) — not constructor-injected beans. Wiring is by direct call from `CustomerEntityMapper`, which mirrors the write path (see `applyAddress`, `applyContact`, `applyOthersFields`).

Reference read-path pattern (IdentificationMapper):

```java
public static CustomerIdentification toDomain(CustomerEntity entity, PostalCodeProjection postalProjection) {
    CustomerEntityIdentification id = entity.getIdentification();
    Country country = CountryColumnResolver.resolveCountry(entity, postalProjection);
    return new CustomerIdentification(
        new Code(entity.getCodcli()),
        country,
        ...
    );
}
```

The sub-VOs are built via **bypass canonical constructors** (`new X(...)` — empty compact constructor per ADR-007), not via `X.create(...)`. This is the read-path discipline: legacy data passes through without re-validation. `MappingUtils.nz(...)` is used to convert `null`/blank String → `""` (the entity default).

## Per-field analysis

### `billingAddress`

- **Entity columns (CustomerEntityAddress):** `CAL1` (street composite, varchar 100), `CAL2` (city, varchar 100), `CODPOS` (postal, varchar 10), `POB` (projection.city, varchar 50), `CODPAIS` (alpha-2 numeric), `ESTADO` (projection.province, varchar 25), `PAIS` (projection.country, varchar 25), `USUPROP` (varchar MAX). All 8 columns exist and are populated on every apply (the `AddressMapper.apply` populates them).
- **Sub-mapper:** `AddressMapper.java` exists; only `apply(...)` is implemented.
- **Domain VO:** `CustomerAddress` (record with 9 fields incl. `Country country`, `Province province`). Composite VO; canonical `new CustomerAddress(...)` accepts already-built sub-VOs.
- **Recommended fix (a):** add `static CustomerAddress toDomain(CustomerEntityAddress w, PostalCodeProjection projection)` in `AddressMapper`, call it from `CustomerEntityMapper.toDomain`.
- **Risk:** three non-trivial wrinkles the proposal must resolve:
  1. **`concatStreet` is one-way.** `CAL1` concatenates `streetType + streetName + streetNumber + floor + apartment` with separators (e.g. `"PZ Mayor, 12, 1º A"` per the M7a tests). Decomposing it back loses information (boundary cases, blank floors). The proposal must decide: decompose heuristically (lossy), or rebuild address fields from a different source (none currently stored), or skip those sub-VOs (`null`).
  2. **`Country` needs code + name.** Entity has `CODPAIS` (Integer numeric → not stored as alpha-2 directly) and `PAIS` (String textual country name). A code→alfa-2 reverse map must live somewhere — the cleanest place is a helper in `shared/` because `Country` is cross-module (per `vo-construction` skill §5). Without the map, `address.country().code()` stays `null` (asymmetric name/code per ADR-011 §5).
  3. **Province from `ESTADO` vs `projection.province()`.** Today `applyOthersFields` already prefers `projection` for `obsint.state` (per the test `obsintStateVieneDelDominio` at line 1187). For the inverse, the same source asymmetry applies: if `projection` is present, take `projection.province()`; if not, fall back to `entity.address.estado` (legacy data).

### `contact`

- **Entity columns (CustomerEntityContact):** `TEL1` (varchar 20, localNumber only — no `+34` prefix per ADR-011), `EMAIL` (varchar 100), `PERCON` (varchar 50 = `"firstName lastName"` concat).
- **Sub-mapper:** `ContactMapper.java` exists; only `apply(...)` is implemented.
- **Domain VO:** `CustomerContact` (record with 4 fields). Bypass canonical constructor accepts already-built sub-VOs.
- **Recommended fix (a):** add `static CustomerContact toDomain(CustomerEntityContact w)` in `ContactMapper`, call it from `CustomerEntityMapper.toDomain`.
- **Risk:** two wrinkles:
  1. **`tel1` lacks the `+34` prefix.** When the inverse builds `PhoneNumber`, the `prefix` sub-VO must be reconstructed from the address country (`codpais`) — but per ADR-011 §3.1 the bridge does NOT maintain a country-prefix mapping. So `PhoneNumber.prefix` may be `null` on read (intentional per ADR-007 read-path discipline — legacy rows survive).
  2. **`concatContactName` is one-way.** `PERCON` is `"firstName lastName"` (with a tolerant join: blank last → first only). Decomposing `last` from `"Juan Pérez"` is generally possible but lossy on boundary cases. Heuristic split or accept loss.
  3. **`email` may be invalid format.** The entity stores whatever the previous apply wrote; legacy data may not match `Email`'s structural regex. The bypass canonical accepts any string; `Email.create("not-an-email")` throws. **Recommendation:** use `new Email(raw)` (bypass) — let the read path survive legacy data (consistent with `RegistrationDate` future-timestamp tolerance, ADR-007 §3.7).

### `notes`

- **Entity columns:** `OBS` (varchar MAX, CustomerEntityOthersFields line 322). Column name `OBS`, populated by `OthersMapper.apply` line 32: `w.setObs(customer.notes() != null ? customer.notes() : "");`.
- **Sub-mapper:** `OthersMapper` exists; `resolveRegistrationDate(...)` is implemented; nothing for `obs`.
- **Domain scalar:** `String notes` (the only nullable scalar left in `Customer.create`'s validated factory — see `Customer.java:139`).
- **Recommended fix (b):** add `static String resolveNotes(CustomerEntityOthersFields others)` in `OthersMapper` returning `MappingUtils.nz(others.getObs())`, call it from `CustomerEntityMapper.toDomain`.
- **Risk:** minimal. `obs` is round-trippable: `apply` writes the raw string (or `""` when null), `toDomain` returns the raw string. No VO construction, no decomposition. Edge case: `obs = ""` (DDL default, never written) → `notes() = ""`. Acceptable per the read-path discipline.

## Risks

- **No test pins the current `null` behavior in `toDomain`.** I searched `customer/src/test/` for `toDomain` invocations asserting `billingAddress().isNull()` / `contact().isNull()` / `notes().isNull()` and found nothing. The `null`-asserting tests at `CustomerTest.java:230,240,345-348` and `CustomerMapperTest.java:505-535` test the **DTO → Domain** path (`CustomerMapper.toDomain` for inbound), NOT the Entity → Domain path. This means the change is non-breaking on the test front: no existing test will fail when `toDomain` starts returning non-null VOs.

- **Public REST contract widening is intentional.** `CustomerDto` already exposes `billingAddress`, `contact`, and `notes` (lines 37, 41, 50). Today they always come back `null`. After the fix, they will be populated when the entity has the data. This is a **fix**, not a breaking change — the Swagger contract doesn't constrain nullability (they're all `@Schema(description = "... opcional...")`), and the field shapes match the existing DTO records.

- **`$ref` / shared relationship preservation.** `CustomerAddress.country()` and the new `CustomerContact.phone().prefix()` both depend on `country` resolution. The `Country` VO is in `shared/` (per ADR-005 §6, ADR-011). Any new helper for codpais→alpha-2 belongs in `shared/` (cross-module concern) — clean placement, no cycle risk.

- **ADR alignment.**
  - **ADR-007** (two-path VO construction): sub-mapper must use bypass canonical (`new X(...)`), not `X.create(...)`, to keep the read path tolerant. Apply consistently across `CustomerAddress`, `CustomerContact`, `Email`, `PhoneNumber`, `StreetType`, `StreetName`, `City`, `PostalCode`, `Province`, `Country`.
  - **ADR-011** (Country + PhoneNumber split): the `address.country()` MUST be a typed `Country` VO (not a `String countryCode`). For the read path, with no codpais→alfa-2 map, `code` may be `null` — name comes from `entity.address.pais`. Asymmetric, by design (ADR-011 §5).
  - **ADR-009** (truncation policy): no new round-trip fields are introduced (the columns are existing). The inverse mapping reads the already-truncated string; no `@Size` cap needed on the DTO.
  - **No new ADR required.**

- **Skill alignment.**
  - **`clean-architecture` §3** (ports vs adapters): mapper lives in `infrastructure/`, depends on the domain VO. ✅ already correct; no change.
  - **`vo-construction` §3** (aggregate bypass): `CustomerEntityMapper.toDomain` already uses `new Customer(...)` (bypass), not `Customer.create(...)`. ✅ already correct. New sub-mapper `toDomain` methods must follow the same pattern.

## User decisions (2026-10-04)

The four open questions raised below were resolved by the user before the proposal phase. These decisions drive the proposal's design directly and supersede the recommendations in the exploration report.

### 1. `CODPAIS` numeric → alpha-2 — country comes from the postal projection

**Resolution:** `CODPAIS` in Wingest is always `0`. The country code MUST come from the postal-code projection (`PostalCodeProjection`), not from the entity column. This eliminates the need for a `codpais → alpha-2` reverse map and reuses the existing projection-resolution path already in use for the CIF / tax-id country.

**Impact on proposal:**
- No new helper in `CountryColumnResolver` is required.
- `CountryColumnResolver.resolveCountry(entity, postalProjection)` already returns the alpha-2 country from the projection when available; that path is reused as-is.
- If projection is absent, the existing fallback chain applies (`entity.address.pais` → textual name only, `code = null`, per ADR-011 §5).
- Open question 1 is RESOLVED. The exploration's recommendation of "extending `CountryColumnResolver` with a `resolveCountryCode(int codpais)` overload" is withdrawn — it is not needed.

### 2. `CAL1` decomposition — keep address as one opaque street string

**Resolution:** `CAL1` is a one-way concatenation of sub-fields. Wingest is **not** the source of truth and the bridge will never write a `Customer` back to Datom using Wingest data. Therefore the inverse mapping must not attempt to decompose `CAL1` into structured sub-fields (`streetType`, `streetName`, `streetNumber`, `floor`, `apartment`). Only the street (the concatenated `CAL1` value) matters.

**Impact on proposal:**
- `AddressMapper.toDomain` builds `CustomerAddress` with `street = new Street(MappingUtils.nz(entity.getCAL1()))` and leaves every other street sub-VO `null` (`streetType`, `streetName`, `streetNumber`, `floor`, `apartment`).
- The remaining address fields (`city`, `postalCode`, `province`, `country`) are still mapped from `CAL2` / `CODPOS` / projection / `ESTADO` / projection per the existing pattern.
- Open question 2 is RESOLVED. Heuristic decomposition is explicitly rejected.

### 3. `PERCON` decomposition — firstName only

**Resolution:** `PERCON` is a one-way concatenation of `"firstName lastName"`. Same rationale as `CAL1`: Wingest is not the source of truth and we never write back. The inverse mapping puts the entire concatenated string into the contact's `firstName` and leaves `lastName` `null`.

**Impact on proposal:**
- `ContactMapper.toDomain` builds `CustomerContact` with `firstName = new FirstName(MappingUtils.nz(entity.getPERCON()))`, `lastName = null`, and the email / phone sub-VOs derived from `TEL1` / `EMAIL` per the existing pattern.
- Open question 3 is RESOLVED. Heuristic decomposition is explicitly rejected.

### 4. `obs = ""` → `notes = null`

**Resolution:** When the entity column `OBS` is empty (DDL default, never written), the read path returns `notes = null`, not `notes = ""`. There are no notes for the customer.

**Impact on proposal:**
- `OthersMapper.resolveNotes(CustomerEntityOthersFields others)` returns `others.getObs()` only when it is non-blank; otherwise it returns `null`.
- This differs from `MappingUtils.nz(...)` (which would coerce blank to `""`); the read-path discipline is preserved by an explicit blank-check rather than a default.
- Open question 4 is RESOLVED.

## Open questions for the proposal phase (RESOLVED 2026-10-04 — see User decisions above)

1. **`CODPAIS` numeric → alpha-2 mapping.** Where does the map live? Options: (a) extend `CountryColumnResolver` (already used for cif/tipivacl2 → alpha-2) with a `resolveCountryCode(int codpais)` overload; (b) hardcode a switch in `AddressMapper.toDomain`; (c) accept `code=null` on read (asymmetric, but ADR-011 §5 explicitly allows). **Recommendation: (a)** — same helper that already resolves Country from cif, keeps the asymmetry in one place. The codpais value set is the Wingest-internal numeric codes — confirmed by `applyAddress` line 39-45 using projection.countryCode. Need to find Wingest's mapping table; if it's not documented, this is a blocker for option (a).
2. **`CAL1` decomposition policy.** Decompose heuristically (lossy) or skip the street sub-fields entirely (return null for `streetType/streetName/streetNumber/floor/apartment`)? Option (b) is safer for round-trip integrity; option (a) is closer to current `apply` semantics. The proposal needs the user's call.
3. **`PERCON` decomposition policy.** Same question — split `"Juan Pérez"` into first/last heuristically, or accept loss?
4. **Backward compatibility of `notes`.** Should `obs = ""` (DDL default, never written) become `notes() = null` or `notes() = ""`? The current `apply` writes `""` when notes is null; the current `toDomain` always returns null. Behavior delta: after fix, `obs = ""` becomes `""` (no semantic difference for Datom's field confrontation). Confirm acceptable.

## Skill resolution

- **clean-architecture**: loaded via fallback-path (`skills/clean-architecture/SKILL.md` on disk).
- **vo-construction**: loaded via fallback-path.
- **tdd-strict**: loaded via fallback-path.

The `skill()` tool did not return project skills (they're not in the registry shown to the orchestrator). Loaded them by reading the SKILL.md files directly.

## Artifact persisted

- **OpenSpec (authoritative):** `openspec/changes/null_values_in_custumer_entity_mapper/explore.md`
- **Engram (cross-session mirror):** observation saved under topic key `sdd/null_values_in_custumer_entity_mapper/explore`, type `architecture`, project `erp`.

## Ready for proposal

**Yes.** The exploration produces a clear fix shape (add `static toDomain(...)` to three sub-mappers) and four concrete open questions that the proposal phase will need the user to answer before specs can be drafted. No architectural changes; no ADR needed; the existing test surface is unaffected by the current `null` behavior, so the proposal can move forward without retroactive test edits.

## Relevant files

- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapper.java` — orchestrator (L50-63 is the `null`-passing zone).
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/address/AddressMapper.java` — add `static toDomain(...)`.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/contact/ContactMapper.java` — add `static toDomain(...)`.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/others/OthersMapper.java` — add `static String resolveNotes(...)`.
- `customer/src/main/java/com/digalco/erp/customer/domain/entities/Customer.java` — already supports bypass canonical with `null` sub-fields; no change.
- `customer/src/main/java/com/digalco/erp/customer/domain/valueobjects/CustomerAddress.java` — already has bypass canonical; no change.
- `customer/src/main/java/com/digalco/erp/customer/domain/valueobjects/CustomerContact.java` — already has bypass canonical; no change.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/entity/CustomerEntity.java` — aggregate entity (no change).
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/entity/CustomerEntityAddress.java` — 8 columns (no change).
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/entity/CustomerEntityContact.java` — 3 columns (no change).
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/entity/CustomerEntityOthersFields.java` — `obs` column (no change).
- `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerDto.java` — REST DTO already has billingAddress/contact/notes fields (no change required; contract widens naturally).
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapperTest.java` — 86 `toDomain` test invocations today, none pin the `null` behavior on billingAddress/contact/notes. New wiring tests (`@Nested ToDomainAddress`, `@Nested ToDomainContact`, `@Nested ToDomainNotes`) needed in TDD red phase.
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/entity/CustomerEntityMappingIT.java` — only asserts `toDomain(registrationDate)` at line 524; no IT regression risk.

## Reference ADRs and skills

- **ADR-007** (`docs/architecture/adr/ADR-007-two-path-vo-construction.md`) — bypass canonical on read path.
- **ADR-009** (`docs/architecture/adr/ADR-009-politica-truncado-campos-sync-erp.md`) — no new fields, no truncation needed.
- **ADR-011** (`docs/architecture/adr/ADR-011-country-and-phone-vo-split.md`) — Country as separate VO; name/code source asymmetry accepted.
- **Skill `clean-architecture`** §3 (ports/adapters), §5 (reference-data projections).
- **Skill `vo-construction`** §1 (two-path), §2 (where validation lives), §3 (aggregate bypass), §4 (Country + PhoneNumber split).
- **Skill `tdd-strict`** — red → green → refactor; mocks only for external dependencies; one test per behavior named for the behavior.