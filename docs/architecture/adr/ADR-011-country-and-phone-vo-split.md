# ADR-011: Country + PhoneNumber VO Split

| Campo | Valor |
|---|---|
| **Estado** | accepted (agresito — accepted after `vo-split-country-phone` archive) |
| **Fecha** | 2026-10-02 |
| **Sustituye a** | Extends ADR-006 §4.2(3) ("Country is intentionally minimal — does not carry isEuMember, requiresVat, defaultLanguage"). The previous posture is explicitly relaxed for the `name` field; the `phonePrefix` requirement is removed from `PhoneNumber` (the country-prefix correlation was never the bridge's responsibility). |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md), [ADR-002](./ADR-002-stack-tecnológico.md), [ADR-006](./ADR-006-open-country-code-in-customer-sync.md), [ADR-007](./ADR-007-two-path-construction-for-vos-and-aggregates.md) |

---

## 1. Context

The bridge today carries country information through a single `Country(String code)` record (alpha-2 per ADR-006), and the phone number carries the country alongside the dial prefix — `record PhoneNumber(Country country, String prefix, String number)`. Two compounding design smells emerged:

1. **`Country` cannot carry a name.** ADR-006 §4.2(3) was explicit: country is "intentionally minimal". But Datom sends the country name on the wire, and the bridge silently drops it. Round-trip via DTO loses the name. To fix, the country needs a `name` field on the domain side.
2. **`PhoneNumber` carries both `country` and `prefix`.** They correlate (ES ↔ +34, IT ↔ +39, FR ↔ +33) but the VO does not enforce the correlation — and the Javadoc explicitly disclaims it: *"The mapping from country to prefix is not enforced here."* The pair is dead weight; the prefix already encodes the country implicitly via E.164.

This change splits `Country` into `CountryCode + Country`, makes `PhoneNumber = PhonePrefix + SubscriberNumber` (no country), and reduces `VatNumber` to take a `CountryCode` (not `Country`).

---

## 2. Decision

Six locked decisions drive the new VO structure:

### 2.1 `VatNumber(CountryCode, String)`

`VatNumber` becomes `record VatNumber(CountryCode code, String value)`. The country name is operationally unuseful at the VAT carrier level — VAT validation happens at Datom (UI) and Wingest (target gatekeeper). The argument is renamed `country` → `code` for clarity.

**Rationale**: ADR-006 §1.4 documents `VatNumber` as a transparent carrier. The minimal carrier takes a `CountryCode`, not a `Country`. The caller (`CustomerIdentification.country`) still carries the full `Country` for round-trip and traceability — log messages can use the caller when the name is needed.

### 2.2 `PhoneNumber(PhonePrefix, String)` with nullable prefix

`PhoneNumber` becomes `record PhoneNumber(PhonePrefix prefix, String subscriberNumber)`. `prefix` is nullable (domestic phone has no international prefix); if non-null, it is validated against `^\+\d{1,4}$`.

**Rationale**: A phone may be a domestic number, an international number, or anything in between. The bridge preserves what Datom sent. The country is implicit in the E.164 prefix; the bridge never maintains a country-prefix mapping.

### 2.3 `CountryDto` lives in `shared/application/dto/`

`record CountryDto(String countryCode, String name)` co-located in `shared/`.

**Rationale**: ADR-005 §6 establishes that VOs consumed by ≥2 business modules live in `shared/`. `Country` will be consumed by customer/ now; provider/, sales/, purchasing/ will consume it later. The wire DTO mirrors the VO location.

### 2.4 `phoneCountryCode` is dropped from the wire

`CustomerContactDto` loses `String phoneCountryCode`. Phone wire shape becomes `(phonePrefix, phoneNumber)` flat.

**Rationale**: The phone's country is implicit in the E.164 prefix. Keeping the country code on the DTO and validating it against the prefix would require a closed-list mapping (rejected by ADR-006 §3.1). Dropping the field is consistent with the stateless-bridge posture.

### 2.5 Phone DTO shape is flat (not nested)

`CustomerContactDto` exposes `phonePrefix` and `phoneNumber` as two Strings (no nested `PhoneDto`).

**Rationale**: The contact DTO is small (5 fields); nesting a 2-field record adds ceremony without value. Flat shape is consistent with the rest of the contact DTO.

### 2.6 Field rename: `customerCode` → `country`

`CustomerIdentification.countryCode` and `CustomerAddress.countryCode` are renamed to `customer` (both fields hold the composite `Country`). `VatNumber` argument inside `CustomerIdentification.create(...)` takes a `CountryCode` (not `Country`).

**Rationale**: The field name `countryCode` was misleading since before — it held a `Country` VO after ADR-006, never a `CountryCode`. The rename to `country` aligns the field with what it actually holds. The cost is a mechanical grep-driven update across ~30 sites.

---

## 3. Why `PhonePrefix` accepts non-geographic codes

`PhonePrefix` validates format only: `^\+\d{1,4}$`. This accepts geographic codes (+34, +39, +351) AND non-geographic codes (+800 toll-free, +808 personal numbers, +881 international mobile, etc.). The bridge does not validate the geography implied by an E.164 prefix — E.164 is geographic by convention but not by definition. If a Datom operator types `+800-...`, the bridge carries it verbatim.

This is intentional. The bridge is a stateless pipe (ADR-001 §2.2); it does not gatekeep on country-prefix correlation. If a future requirement needs to enforce geography, it belongs in a country-specific VO (per ADR-006 §4.2(3) the right pattern is composition, not extension).

---

## 4. Consequences

### 4.1 Positive

- **`Country` has a name** for display, audit, and round-trip with Datom.
- **`PhoneNumber` is minimal**; the redundant `(country, prefix)` pair is gone.
- **`VatNumber` is the minimal carrier** per ADR-006 §1.4; the `CountryCode` argument is enough.
- **The `applyContact` branch for `prefix == null`** lets domestic phones round-trip without an artificial "+34" placeholder.
- **Two coherent name-sources coexist**: `Country.name` (DTO-side, from Datom) and `CustomerEntityAddress.pais` (entity-side, from Wingest's `PostalCodeProjection`). Documented in §5.

### 4.2 Negative (accepted)

- **Breaking wire contract with Datom**: 3 DTOs grow by 1-2 fields each (`country: { countryCode, name }`); the contact DTO loses `phoneCountryCode`. Datom must update its caller in lockstep.
- **`Country.name` and `PhonePrefix.value` are round-trip only** — no operational consumer in the entity. The entity's `pais` column comes from `PostalCodeProjection` (Wingest), not from the domain `Country`. See §5.
- **`phonePrefix` is redundant with `PhoneNumber.prefix`** for customers with a phone in the same country as their billing address. The two values coincide (+34 == +34). ADR-011 documents this redundancy and the rationale (Datom sends them as separate fields; the bridge preserves the shape).
- **`VatNumber` loses name traceability**: log messages that previously showed `VatNumber(ES, "B12345678")` now show `VatNumber(CountryCode(ES), "B12345678")` — one level of indirection. The caller (`CustomerIdentification.country`) still carries the full `Country` with name; logs can use the caller.

---

## 5. Two name-sources: by design

The country `name` appears in two places that do not necessarily agree:

| Source | Path | Authoritative for |
|---|---|---|
| `Country.name` (domain VO) | Datom wire → `CountryDto` → `Country` → response | Wire round-trip |
| `CustomerEntityAddress.pais` (entity column, varchar 25) | `PostalCodeProjection.country()` (Wingest `poblacio.PAIS`) | DB persistence |

If Datom sends `"Spain"` and Wingest has `"España"`, the bridge returns `"Spain"` in the DTO but writes `"España"` to the entity column. This asymmetry is **by design** per ADR-001 §2.2 (stateless bridge is not a gatekeeper on business validity). The operator sees the name Datom sent; the database stores the name Wingest carries. Both are correct; they just differ.

ADR-011 explicitly documents this asymmetry so future agents do not add code that tries to force one source to match the other.

---

## 6. The `applyContact` null-prefix branch

`CustomerEntityMapper.applyContact` writes to the entity's `tel1` (varchar 20) column. Post-ADR-011, the `PhoneNumber.prefix` is nullable:

```java
String tel1 = (contact.phone().prefix() == null)
        ? contact.phone().subscriberNumber()
        : contact.phone().prefix().value() + " " + contact.phone().subscriberNumber();
```

- **With prefix** (`+34`): `tel1 = "+34 981123456"` (Wingest's expected format).
- **Without prefix** (domestic): `tel1 = "981123456"` (the number, no extra characters).

Wingest accepts the number as-is in `tel1` because the column is `varchar(20)` and opaque. Throwing or emptying would silently lose data Datom sent. Option (a) is the most conservative — it preserves what Datom typed.

---

## 7. Cross-references

- **ADR-001 §2.2** — stateless bridge is a pipe, not a gatekeeper. The asymmetry in §5 is consistent with that posture.
- **ADR-002 §5** — Clean Architecture three-layer split: this change lives in `shared/domain/valueobjects/` (new) plus a wrapper in `shared/application/dto/`.
- **ADR-006 §1.4** — `VatNumber` becomes a carrier. This ADR extends the carrier to take `CountryCode` (not `Country`).
- **ADR-006 §2.1** — `Country` VO shape. The §4.2(3) "minimal country" posture is explicitly relaxed by this ADR.
- **ADR-007** — two-path construction. All new VOs (`CountryCode`, `PhonePrefix`, `Country`, `PhoneNumber`, `VatNumber`) preserve the ADR-007 two-path discipline (validated factory + bypass canonical constructor).

---

*End of ADR-011. To be ratified when `sdd-archive` completes the `vo-split-country-phone` change.*