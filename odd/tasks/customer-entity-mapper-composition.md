---
id: customer-entity-mapper-composition
module: customer
title: "Descomponer CustomerEntityMapper en seis sub-mappers y una fachada fina"
status: closed
updated: 2026-10-04
rf: RF-4
---

# Feature: customer-entity-mapper-composition

## Objective

Decompose `CustomerEntityMapper` (currently a 583-line monolith) by
composition: extract six phase sub-mappers, three helper utilities, and
shrink the original file to a thin orchestrator/facade (~80 lines) that
preserves the package-private seam consumed by the current test suite
and the public `CIF_MAX` consumed by `WingestCustomerGateway`.

## Problem

- One file mixes 6 phase methods, 11 helper methods (`resolve*`,
  `map*`, `build*`, `concat*`), 11 DDL cap constants, and an inline JSON
  serializer. Total: 583 lines.
- The 13-entry-point test seam (`applyOthersFields`, `applyCommercial`,
  `applyAddress`, `applyContact`, `resolveCif`, `resolveTipcli`,
  `resolveTipivacli`, `resolveCoddiv`, `resolveCountryCode`,
  `resolveGroupCode`, `CIF_MAX`, `toEntity`, `toDomain`) is part of the
  effective API. A pure migration would break it.
- The mapper is a prerequisite for two planned follow-ups:
    1. `odd/tasks/customer-entity-mapper-javadoc-lean.md` — needs the
       smaller files to apply a strict 1-line Javadoc rule.
    2. `odd/tasks/customer-currency.md` T7 — `resolveCoddiv` will live
       in `CustomerOthersMapper` but stays reachable as
       `CustomerEntityMapper.resolveCoddiv` via delegation.

## Scope

In scope (this feature):

- 8 new files in
  `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/`:
    - `CustomerIdentificationMapper.java`
    - `CustomerCommercialMapper.java`
    - `CustomerPaymentMethodMapper.java`
    - `CustomerContactMapper.java`
    - `CustomerAddressMapper.java`
    - `CustomerOthersMapper.java`
    - `CustomerObsintSerializer.java`
    - `MappingUtils.java`
    - `AddressFormatter.java`
- 1 rewritten file: `CustomerEntityMapper.java` (shrinks to facade).

Out of scope (deferred to follow-ups):

- Javadoc trims to 1-line rule — see
  `odd/tasks/customer-entity-mapper-javadoc-lean.md` (prerequisite for
  that task).
- Test seam migration (moving tests off `CustomerEntityMapper.X(...)`).
- `toDomain` bypass placeholders (FW-IDT, FW-PT, FW-VR, FW-WH, FW-TI,
  FW-AC, FW-ADD, FW-CON, FW-NOT, FW-CUR) — listed in
  `odd/tasks/customer-entity-mapper-javadoc-lean.md`.
- `AddressFormatter.formatStreet` Stream rewrite — out of scope;
  current `concatStreet` logic moves verbatim.

## Strategy — facade + sub-mappers

`CustomerEntityMapper` keeps the 13 test-seam entry points as
**delegation methods** (1-line body that calls the sub-mapper). The
sub-mappers own the implementation. The orchestrator `toEntity` and
`toDomain` compose the sub-mappers.

Rationale:

- Preserves the test API without modifying a single test.
- Keeps `WingestCustomerGateway.CIF_MAX` working unchanged.
- `customer-currency.md` T7 (`resolveCoddiv`) keeps working via
  delegation.
- The thin facade still routes `toEntity`/`toDomain` through the new
  sub-mappers, so the structural decomposition is real, not cosmetic.

## Decomposition

| Sub-mapper / helper | Owns |
|---|---|
| `CustomerIdentificationMapper` | `apply`, `toDomain`, `resolveCif`, `resolveCountryCode`, `resolveVatNumber`, `resolveTipivacl2`/`resolveResidenceType`, `resolveTipivacli`, `resolveCodter`/`resolveGroupCode`, `resolveCountry`, `SPAIN_CODE`, `CIF_MAX`, `NOM_MAX`, `NOMCOM_MAX` |
| `CustomerCommercialMapper` | `apply`, `toDomain`, `mapBillingType`, `mapAgent`, `resolveTippor`, `resolveTipcli`, `DEFAULT_CODREP`, `TIPPOR_*` |
| `CustomerPaymentMethodMapper` | `apply`, `toDomain`, `mapPaymentDays`, `mapInstallmentSchedule` |
| `CustomerContactMapper` | `apply`, `concatContactName`, `EMAIL_MAX`, `PERCON_MAX` |
| `CustomerAddressMapper` | `apply`, `buildUsuprop`, `CAL2_MAX`, `POB_MAX`, `ESTADO_MAX`, `PAIS_MAX` |
| `CustomerOthersMapper` | `apply`, `resolveRegistrationDate`, `resolveCoddiv`, `LIBRE1_MAX`, `OBSINT_MAX`, instance `CustomerObsintSerializer` |
| `CustomerObsintSerializer` | `serialize(address, contact, identification) → String` |
| `MappingUtils` | `truncate(value, max)`, `nz(value)` — `public static` |
| `AddressFormatter` | `formatStreet(address)`, `isPresent(s)` — moves `concatStreet` verbatim |

## Facade methods on `CustomerEntityMapper` (1-line delegation each)

```java
public static final int CIF_MAX = CustomerIdentificationMapper.CIF_MAX;

// orchestrator
public static CustomerEntity toEntity(Customer c, String forpagCode, PostalCodeProjection pp);
public static Customer toDomain(CustomerEntity e, PostalCodeProjection pp);

// apply* (package-private)
static void applyIdentification(CustomerEntity e, CustomerIdentification id);
static void applyCommercial(CustomerEntity e, CustomerCommercial c, CustomerIdentification id);
static void applyPaymentMethod(CustomerEntity e, Customer c, String forpagCode);
static void applyContact(CustomerEntity e, CustomerContact c);
static void applyAddress(CustomerEntity e, CustomerAddress a, PostalCodeProjection p, CustomerIdentification id);
static void applyOthersFields(CustomerEntity e, Customer c);

// resolve* (public/package-private per current visibility)
public static String resolveCif(CustomerIdentification id);
public static CountryCode resolveCountryCode(CustomerEntity e);
static String resolveTipcli(CustomerTypeName t, CustomerIdentification id);
static String resolveTipivacli(VatRegime vr);
static String resolveCoddiv(Currency c);
static com.digalco.erp.customer.domain.valueobjects.GroupCode resolveGroupCode(String codter);
```

## Verbatim-move rules

- `concatStreet` → `AddressFormatter.formatStreet`. Same logic, same
  signature `String formatStreet(String type, String name, String
  number, String floor, String apartment)`. Private `isPresent` helper
  moves with it. The Stream-style alternative from the user's sketch
  is **NOT** adopted in this pass (behaviour diff).
- `buildObsintJson` → `CustomerObsintSerializer.serialize(...)`. Same
  body. `JsonMapper.builder().build()` is held as a `private static
  final` field (currently inlined each call).
- `buildUsuprop` → `CustomerAddressMapper.buildUsuprop` (private).
- `concatContactName` → `CustomerContactMapper.concatContactName`
  (private; also reused by `CustomerObsintSerializer`).
- All `resolve*`, `map*` static helpers move with their owning
  sub-mapper.
- `Customer` aggregate import on `applyPaymentMethod` and
  `applyOthersFields`: the sub-mapper signatures can take the VO directly
  (`apply(CustomerEntity, CustomerPaymentMethod, String)` and
  `apply(CustomerEntity, Customer)` respectively); the facade unwraps
  via `customer.paymentMethod()`.

## Naming and style (AGENTS.md §3)

- No Lombok.
- Records for projections (none in this refactor).
- Sealed types where appropriate (none in this refactor).
- Constructor injection is not applicable here (all classes are final
  with private ctors; pure static utility classes).
- `private static final Logger` only where logging is needed (none
  here).

## Verification

```bash
# MUST pass after the refactor:
./mvnw -pl customer -am compile

# NOT executed in this session per user ("no tests in this session"):
# ./mvnw -pl customer test
```

## Constraints

- DO NOT modify any test file in this pass.
- DO NOT modify `WingestCustomerGateway` or any other caller.
- DO NOT modify ADRs, task docs, or AGENTS.md.
- DO NOT commit; the user owns every git mutation.
- ALL 13 public/package-private test-seam entry points must keep
  identical signatures and semantics on `CustomerEntityMapper`.

## Progress

- 2026-10-03: feature doc created; writer not yet launched.
- 2026-10-03: refactor executed and compiled green (see verification).

## Verification evidence

- `./mvnw -pl customer -am compile` — BUILD SUCCESS, 61 source files compiled
  with javac release 25 in 0.945s, zero errors.
- `customer/src/test/` — **0 files modified by this session**. The 7 pre-existing
  modifications (working-tree inherited from a prior session, unrelated to this
  refactor) stay untouched. The 13-entry-point test seam is reached via
  1-line delegations on the facade.
- Line counts after refactor:
    - `CustomerEntityMapper.java` — **116 lines** (was 583; −80%)
    - `CustomerIdentificationMapper.java` — 183
    - `CustomerCommercialMapper.java` — 116
    - `CustomerPaymentMethodMapper.java` — 77
    - `CustomerContactMapper.java` — 38
    - `CustomerAddressMapper.java` — 65
    - `CustomerOthersMapper.java` — 61
    - `CustomerObsintSerializer.java` — 51
    - `AddressFormatter.java` — 47
    - `MappingUtils.java` — 29
    - **Total: 783 lines across 10 files** (vs. 583 monolithic).
- Verbatim-move confirmed for `concatStreet` (now `AddressFormatter.formatStreet`)
  and `buildObsintJson` (now `CustomerObsintSerializer.serialize`).
- `concatContactName` placed privately in BOTH `CustomerContactMapper` and
  `CustomerObsintSerializer` (4-line method, contact-specific; no `MappingUtils`
  pollution).

## Suggested work-unit commit message (user executes)

```
refactor(customer): split CustomerEntityMapper by composition

- Extract 6 sub-mappers (Identification, Commercial, PaymentMethod,
  Contact, Address, Others) and 3 helpers (MappingUtils,
  AddressFormatter, CustomerObsintSerializer).
- Keep CustomerEntityMapper as a thin facade: orchestrator +
  1-line delegations preserving the test seam and CIF_MAX.
- concatStreet moves verbatim to AddressFormatter.formatStreet
  (no behaviour change).
- Zero test changes; same public surface for adapter and tests.
```

## Next step

Launch the writer sub-agent with the rules above.

## Relevant files

- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapper.java` — rewritten as facade.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerIdentificationMapper.java` — new.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerCommercialMapper.java` — new.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerPaymentMethodMapper.java` — new.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerContactMapper.java` — new.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerAddressMapper.java` — new.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerOthersMapper.java` — new.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerObsintSerializer.java` — new.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/MappingUtils.java` — new.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/AddressFormatter.java` — new.
- `odd/tasks/customer-entity-mapper-composition.md` — this file.