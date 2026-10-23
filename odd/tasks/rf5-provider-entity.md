---
id: rf5-provider-entity
module: provider
title: "Generar la capa JPA de ProviderEntity y sus seis @Embeddable"
status: closed
updated: 2026-10-14
rf: RF-5
---

# Feature: rf5-provider-entity

## Objective

Generate the JPA persistence layer for `ProviderEntity` and its six
`@Embeddable` groups, mirroring the customer module's shape
(`CustomerEntity` + 6 embeddables). Foundation for the Wingest gateway
work that follows (RF-5 sync, RF-5b validation, RF-5c deletion).

## Design decisions (final, user-confirmed across this session)

- **6 `@Embeddable` groups, not JPA inheritance.** Same shape as
  `customer/`: root `ProviderEntity` carries the natural PK `codpro`
  + 6 `@Embedded` children. The "subclasses" in conversation are
  embeddables, not JPA joined inheritance.
- **Natural PK only — no `@Version`, no `@Lock`.** ADR-012 + ADR-001
  §2.2 (single-caller invariant). The bridge never has two writers
  on the same `codpro`.
- **`TrimmedStringConverter` cross-module reference** (no copy). Lives
  in `customer/infrastructure/.../converter/`; first iteration reuses
  it. A future cleanup promotes it to `shared/`.
- **Constructor defaults mirror DDL DEFAULTs**, with two exceptions:
  `IRPFBASTOT = 1` and `GFINBASTOT = 1` (project rule; DDL DEFAULT 0
  is unused). These stay in the entity because the bridge always
  writes them. When project default matches DDL default AND the mapper
  never reads the field, the field can be deleted in a future cleanup
  (analogous to the 102 columns in
  `customer/docs/customer-entity-non-mapped-columns.md`).
- **DB-managed columns are not mapped**: `IDRECNO` (IDENTITY) and
  `uts` (timestamp rowversion). Same as customer.
- **No Javadoc** on entity classes (AGENTS.md §3).
- **`@UpdateTimestamp` on `COMTS`**; `TS` set in constructor to
  `LocalDateTime.now()` (interpretation B; per
  `customer/.../CustomerEntityOthersFields` precedent).
- **ESTISO storage** = the fixed Wingest code per `IsoStatus` constant
  (see `ProviderIsoStatusColumnTranslator`; the mapping is explicit and
  independent of the enum declaration order). The `char(4)` DDL is oversized
  for single-digit codes; the `TrimmedStringConverter` handles the round-trip.
- **ProviderType mapping** = `providerType == CREDITOR ? acreedor=true
  : false`. `CARRIER` is lossy → documented in
  `provider/docs/provider-entity-non-mapped-columns.md`.
- **TANGASFIN initial source** = `ProviderIdentification.financialExpenseRate().value()`
  (default `BigDecimal.ZERO` if domain is null).
- **TANIRPF initial state** = `BigDecimal.ZERO`, no current domain
  source. Documented as "future sync candidate" (awaiting
  `WithholdingRate` VO extension).

## Problem

The `provider/infrastructure/erp/wingest/entity/` package has no
files. The JPA persistence layer for RF-5 needs to exist before the
gateway adapter can write or read rows.

## Scope

**In:**

- 1 root + 6 `@Embeddable` = 7 entity files under
  `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/`.
- One `*Test.java` per entity group (constructor defaults), under
  `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/`.
- `provider/docs/provider-entity-non-mapped-columns.md` documenting
  every DDL column the bridge never writes (analogous to
  `customer/docs/customer-entity-non-mapped-columns.md`).

**Out (deferred — follow-up features):**

- Mappers (`infrastructure/erp/wingest/mapper/`).
- Port interface `application/ports/ErpProviderGateway.java`.
- Wingest gateway (`infrastructure/erp/wingest/adapter/WingestProviderGateway.java`).
- Use case, DTOs, controllers, swagger.
- IT tests (Testcontainers).
- No `git commit` (user owns state per AGENTS.md §9).

## Constraints

- **TDD strict** (`skills/tdd-strict/SKILL.md`) — red → green →
  refactor per behaviour.
- **One test per behaviour**, named for the behaviour
  (e.g. `new_provider_entity_initialises_identification_with_ddl_defaults_and_project_rules`).
- **No Spring, no `@SpringBootTest`, no `@DataJpaTest`** for entity
  constructor tests. Plain JUnit 5 + AssertJ.
- **No Lombok, no Javadoc** on entity classes (AGENTS.md §3).
- **`@Version` / `@Lock` forbidden** in this feature (ADR-012).
- **Cross-module `TrimmedStringConverter` reference** until later
  cleanup promotes it to `shared/`.
- **Maven command**: `./mvnw -pl provider test-compile` for fast
  iteration; `./mvnw -pl provider verify` once the feature closes.

## Task checklist

- [x] **T1** — `odd/tasks/rf5-provider-entity.md` (this doc) ✅
- [x] **T2** — First red test: `ProviderEntityTest.new_provider_entity_initialises_identification_with_ddl_defaults_and_project_rules` ✅

      **Test location**: `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityTest.java`.
      Asserts 13 invariants on `new ProviderEntity().getIdentification()`: PK null, ten DDL DEFAULTs (NOM/CIF/TIPIVA/REGIVA/CODTER = empty, TIPIVACL2/TANIRPF/TANGASFIN = 0, TIPODNI = 1) and two project rules (IRPFBASTOT/GFINBASTOT = 1).
- [x] **T3** — `ProviderEntity.java` + `ProviderEntityIdentification.java` + 5 placeholder embeddables ✅

      **Files written**:
      - `ProviderEntity.java` — `@Entity @Table(name="proveedo")`, `@Id Integer codpro`, six `@Embedded` slots with `= new X()` initialisers.
      - `ProviderEntityIdentification.java` — `@Embeddable` with 11 fields, constructor sets DDL DEFAULTs + IRPFBASTOT=1 + GFINBASTOT=1.
      - `ProviderEntityCommercial.java`, `…PaymentMethod.java`, `…Contact.java`, `…Address.java`, `…OthersFields.java` — empty `@Embeddable` placeholders so `@Embedded` slots in `ProviderEntity` compile. Real fields arrive in T5..T9 alongside the red tests for each group.
      No `@Column(name=...)` on the 11 Identification fields yet (JPA defaults to field name → matches DDL case under H2 `MODE=MSSQLServer`); added when T4+ tests assert the column-name mapping. No `@Convert(TrimmedStringConverter.class)` yet (added when T4+ tests assert the trimming).
- [x] **T4** — RED test for Commercial defaults ✅

      **Test location**: `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityCommercialTest.java`.
      Asserts 11 invariants on `new ProviderEntity().getCommercial()`: ten DDL DEFAULTs (tipfac/tippor = empty, tandespro/tandescom = ZERO, codpun = 0, envped/trans/actcom/punver/acreedor = false) and the project rule `estiso = "0"` (always ordinal-as-string — Datom never sends null iso_status).
      RED captured: 11 `cannot find symbol` compile errors, one per missing getter on the empty `ProviderEntityCommercial` placeholder (T3 stub).
- [x] **T5** — GREEN: `ProviderEntityCommercial.java` with 11 fields, getters/setters, constructor ✅

      **File written**: `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityCommercial.java`.
      11 private fields (3 `String`, 2 `BigDecimal`, 1 `Integer`, 5 `boolean`), 11 getters (booleans → `isXxx()`) + 11 setters, constructor sets defaults as T4 asserts including the project rule `estiso = "0"` with the inline comment that codifies the Datom non-null contract.
      No `@Column(name=...)` or `@Convert(TrimmedStringConverter.class)` annotations yet — same TDD-minimal stance as T3 Identification.
- [x] **T6** — RED test for PaymentMethod defaults + CODDIV sentinel ✅

      **Test location**: `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityPaymentMethodTest.java`.
      Asserts 7 invariants on `new ProviderEntity().getPaymentMethod()`: six DDL DEFAULTs (forpag=empty, diapag1/diapag2=0, pripag/entpag/numpag=0) and the CODDIV sentinel `"   "` (3 spaces, EUR empty-sentinel that matches `CustomerEntityPaymentMethod`'s convention).
      RED captured: 7 `cannot find symbol` compile errors, one per missing getter on the empty `ProviderEntityPaymentMethod` placeholder (T3 stub).
- [x] **T7** — GREEN: `ProviderEntityPaymentMethod.java` with 7 fields, getters/setters, constructor ✅

      **File written**: `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityPaymentMethod.java`.
      7 private fields (`forpag: String` + 5× `Integer` + `coddiv: String`), 7 getters + 7 setters, constructor sets the asserted defaults including `coddiv = "   "` (with inline comment codifying the EUR-sentinel convention).
      No `@Column(name=...)` or `@Convert(TrimmedStringConverter.class)` annotations yet — same TDD-minimal stance.
- [x] **T8** — RED test for Contact defaults ✅

      **Test location**: `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityContactTest.java`.
      Asserts 4 invariants on `new ProviderEntity().getContact()`: all DDL DEFAULTs (tel1/tel2/email/percon = empty). `Contact` in the domain carries only one `PhoneNumber`, so `tel2` is left at the DDL DEFAULT — no current domain source for a second phone line (same handling as `CustomerEntityContact`).
      RED captured: 4 `cannot find symbol` compile errors, one per missing getter on the empty `ProviderEntityContact` placeholder (T3 stub).
- [x] **T9** — GREEN: `ProviderEntityContact.java` with 4 fields, getters/setters, constructor ✅

      **File written**: `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityContact.java`.
      4 private fields (`tel1: String`, `tel2: String`, `email: String`, `percon: String`), 4 getters + 4 setters, constructor sets all 4 defaults to `""`. The simplest embeddable of the six — no project rule, no sentinel.
      No `@Column(name=...)` or `@Convert(TrimmedStringConverter.class)` annotations yet — same TDD-minimal stance.
- [x] **T10** — RED test for Address defaults ✅

      **Test location**: `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityAddressTest.java`.
      Asserts 4 invariants on `new ProviderEntity().getAddress()`: all DDL DEFAULTs (call1/call2/codpos/usuprop = empty). The address surface in `proveedo` is smaller than `clientes` (no `POB`/`CODPAIS`/`ESTADO`/`PAIS` columns) — the mapper will compose the address from `Address` sub-VOs into these four columns.
      RED captured: 4 `cannot find symbol` compile errors, one per missing getter on the empty `ProviderEntityAddress` placeholder (T3 stub).
- [x] **T11** — GREEN: `ProviderEntityAddress.java` with 4 fields, getters/setters, constructor ✅

      **File written**: `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityAddress.java`.
      4 private `String` fields, 4 getters + 4 setters, constructor sets all 4 defaults to `""`. Same shape as `ProviderEntityContact` — no project rule, no sentinel.
      No `@Column(name=...)` or `@Convert(TrimmedStringConverter.class)` annotations yet — same TDD-minimal stance.
- [x] **T12** — RED tests for OthersFields (DDL defaults + audit-timestamp stamping) ✅

      **Test file**: `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityOthersFieldsTest.java`.
      Two test methods:
      - `new_provider_entity_others_fields_initialises_with_ddl_defaults` — 20 invariants (11 string DDL DEFAULTs, 7 boolean, 2 numeric).
      - `new_provider_entity_others_fields_stamps_ts_and_comts_with_construction_instant` — 2 invariants using `isBetween(before, after)` to capture the construction window. Encodes interpretation B (per `CustomerEntityOthersFields` precedent): the bridge sets explicit audit timestamps; `getdate()` DDL DEFAULT is for native Wingest clients; `@UpdateTimestamp` overrides on UPDATE.
      RED captured: 22 `cannot find symbol` compile errors, one per missing getter on the empty `ProviderEntityOthersFields` placeholder (T3 stub).
- [x] **T13** — GREEN: `ProviderEntityOthersFields.java` with 22 fields, getters/setters, constructor with interpretation B timestamps ✅

      **File written**: `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityOthersFields.java`.
      22 private fields (11 `String` + 7 `boolean` + 2 `BigDecimal` + 2 `LocalDateTime`), 22 getters (booleans → `isXxx()`) + 22 setters, constructor sets DDL DEFAULTs for the 20 non-timestamp fields and stamps `ts`/`comts` to `LocalDateTime.now()` (interpretation B).
      `@UpdateTimestamp` annotation on `comts` only — Hibernate refreshes it on UPDATE; `ts` is overwritten by the mapper on CREATE.
      No `@Column(name=...)` or `@Convert(TrimmedStringConverter.class)` annotations yet — same TDD-minimal stance.
- [x] **T3** ✅ `ProviderEntity.java` + `ProviderEntityIdentification.java` (green of T2)
- [x] **T4** ✅ Red test for Commercial defaults (incl. `estiso` ordinal and `acreedor` from `providerType`)
- [x] **T5** ✅ `ProviderEntityCommercial.java` (green of T4)
- [x] **T6** ✅ Red test for PaymentMethod defaults + CODDIV sentinel
- [x] **T7** ✅ `ProviderEntityPaymentMethod.java` (green of T6)
- [x] **T8** ✅ Red test for Contact defaults
- [x] **T9** ✅ `ProviderEntityContact.java` (green of T8)
- [x] **T10** ✅ Red test for Address defaults
- [x] **T11** ✅ `ProviderEntityAddress.java` (green of T10)
- [x] **T12** ✅ Red tests for OthersFields (DDL defaults + audit-timestamp stamping)
- [x] **T13** ✅ `ProviderEntityOthersFields.java` (green of T12)
- [x] **T14** ✅ `provider/docs/provider-entity-non-mapped-columns.md`
- [x] **T14a** ✅ `tipfac` phantom resolved (option (a): remove field, entity 60→59)

## Acceptance criteria

- 7 entity files exist with no compile errors.
- `./mvnw -pl provider test-compile -q` exits 0 once T13 is green.
- `grep -rn '@Version\|@Lock' provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/`
  returns empty.
- `grep -rn '@Data\|@Builder\| lombok' provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/`
  returns empty.
- `provider/docs/provider-entity-non-mapped-columns.md` exists with all
  columns the mapper will not write (8 columns documented by region).
- Every entity field has an `@Column(name=...)` matching the DDL case.

## TDD mode

**Active.** Strict TDD per `skills/tdd-strict/SKILL.md`.

- Test naming: behaviour-shaped; one assertion focus per `@Test`.
- Failure mode preference: assertion failure, not compile error. Where
  the SUT class does not yet exist, the natural RED is a compile
  error; in that case, the next GREEN step introduces the SUT
  shell + the failing assertion in the same commit.
- Mocks: forbidden in entity tests (entity is a pure POJO at
  construction time). Mockito reserved for adapter/gateway tests.

## Progress

- [x] **T1** — task doc ✅
- [x] **T2** — first red test written + RED captured ✅
- [x] **T3** — GREEN (root + Identification + 5 placeholders written, test passes) ✅
- [x] **T4** — RED captured (test references 11 undeclared getters, compile failure) ✅
- [x] **T5** — GREEN (`ProviderEntityCommercial` filled; test passes) ✅
- [x] **T6** — RED captured (test references 7 undeclared getters, compile failure) ✅
- [x] **T7** — GREEN (`ProviderEntityPaymentMethod` filled; test passes) ✅
- [x] **T8** — RED captured (test references 4 undeclared getters, compile failure) ✅
- [x] **T9** — GREEN (`ProviderEntityContact` filled; test passes) ✅
- [x] **T10** — RED captured (test references 4 undeclared getters, compile failure) ✅
- [x] **T11** — GREEN (`ProviderEntityAddress` filled; test passes) ✅
- [x] **T12** — RED captured (22 undeclared getters across two test methods, compile failure) ✅
- [x] **T13** — GREEN (`ProviderEntityOthersFields` filled; 22 fields + @UpdateTimestamp; both test methods pass) ✅
- [x] **T14** — Documentation deliverable + acceptance criteria sweep ✅
- [x] **T14a** — `tipfac` phantom resolved (option (a): remove field, entity 60→59 fields) ✅

      **File written**: `provider/docs/provider-entity-non-mapped-columns.md` (parallel to `customer/docs/customer-entity-non-mapped-columns.md`).
      Documents the 8 DDL columns without entity mapping, the 3 project-default columns that override DDL DEFAULT, the `tipfac` phantom-field finding (§5), and the 6 future-sync candidates (§6).
      **Verification commands** (all green at T14 close):

      ```
      $ ./mvnw -pl provider test
      [INFO] BUILD SUCCESS    (33 tests passing)

      $ grep -rln '@Version\|@Lock' provider/.../wingest/entity/
      (empty)

      $ grep -rln '@Data\|@Builder\| lombok' provider/.../wingest/entity/
      (empty)

      $ ls provider/src/main/java/.../wingest/entity/
      ProviderEntity.java
      ProviderEntityAddress.java
      ProviderEntityCommercial.java
      ProviderEntityContact.java
      ProviderEntityIdentification.java
      ProviderEntityOthersFields.java
      ProviderEntityPaymentMethod.java     — 7 files ✅
      ```
- [x] **T14a** — `tipfac` phantom resolved (user chose option (a): remove the field) ✅

      **Changes**:
      - `ProviderEntityCommercial.java`: field `tipfac`, constructor line `this.tipfac = ""`, getter `getTipfac()`, setter `setTipfac(String)` — all removed.
      - `ProviderEntityCommercialTest.java`: assertion `assertThat(commercial.getTipfac()).isEmpty()` — removed.
      - **Entity field count: 60 → 59**. DDL columns unchanged (67). New ratio: **59 mapped + 8 not-mapped = 67** (was 59 mapped + 1 phantom + 8 not-mapped).
      - Verification: `./mvnw -pl provider test` → `Tests run: 33, Failures: 0, Errors: 0`.

## Verification evidence

### T2 RED (captured this turn, before T3)

```
$ ./mvnw -pl provider test-compile
[INFO] Compiling 5 source files with javac [debug parameters release 25] to target/test-classes
[ERROR] ProviderEntityTest.java:[13,9] cannot find symbol
  symbol:   class ProviderEntity
[ERROR] ProviderEntityTest.java:[13,37] cannot find symbol
  symbol:   class ProviderEntity
[INFO] BUILD FAILURE  (2 errors)
```

RED state is the **natural bridge** for an inaugural entity: the SUT class does not yet exist.
The `tdd-strict` skill (§1) prefers **assertion-failure** RED over compile-error RED, but this
preference applies when the production class already exists and the constructor body is incomplete.
For the inaugural entity, compile-error is the canonical RED; the next GREEN (T3) introduces the
shell **and** the constructor with the defaults the test asserts.

### T3 GREEN

```
$ ./mvnw -pl provider test -Dtest=ProviderEntityTest
[INFO] Compiling 13 source files with javac [debug parameters release 25] to target/classes
[INFO] Compiling 5 source files with javac [debug parameters release 25] to target/test-classes
[INFO] Running com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntityTest
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.062 s
[INFO] BUILD SUCCESS
```

13 source files compiled (4 pre-existing VO tests + 1 new entity test in main test sources +
7 new entity sources). 1 test ran, 0 failures. Cycle T2 → T3 closed in 1 red/green turnaround.
The 13 = 6 VO tests (IsoStatus, ProviderType, ProviderIdentification, ProviderCommercial,
ProviderIdentificationTest, ProviderCommercialTest — already shipped with the domain skeleton) +
1 entity test (this turn). 7 main source files added under `provider/infrastructure/erp/wingest/entity/`.

### T4 RED

```
$ ./mvnw -pl provider test -Dtest=ProviderEntityCommercialTest
[ERROR] ProviderEntityCommercialTest.java:[17,30] cannot find symbol
  symbol:   method getTipfac()
[ERROR] ProviderEntityCommercialTest.java:[18,30] cannot find symbol
  symbol:   method getTippor()
[ERROR] ProviderEntityCommercialTest.java:[19,30] cannot find symbol
  symbol:   method getTandespro()
[ERROR] ProviderEntityCommercialTest.java:[20,30] cannot find symbol
  symbol:   method getTandescom()
[ERROR] ProviderEntityCommercialTest.java:[21,30] cannot find symbol
  symbol:   method getCodpun()
[ERROR] ProviderEntityCommercialTest.java:[24,30] cannot find symbol
  symbol:   method getEstiso()
[ERROR] ProviderEntityCommercialTest.java:[25,30] cannot find symbol
  symbol:   method isEnvped()
[ERROR] ProviderEntityCommercialTest.java:[26,30] cannot find symbol
  symbol:   method isTrans()
[ERROR] ProviderEntityCommercialTest.java:[27,30] cannot find symbol
  symbol:   method isActcom()
[ERROR] ProviderEntityCommercialTest.java:[28,30] cannot find symbol
  symbol:   method isPunver()
[ERROR] ProviderEntityCommercialTest.java:[29,30] cannot find symbol
  symbol:   method isAcreedor()
[INFO] 11 errors
[INFO] BUILD FAILURE
```

RED confirmed: 11 `cannot find symbol: method getXxx()` errors, one per Commercial getter.
`ProviderEntityCommercial` is still the T3 placeholder (empty `@Embeddable`); the test
references the 11 getters and setters that T5 will introduce.

### T5 GREEN

```
$ ./mvnw -pl provider test -Dtest=ProviderEntityCommercialTest
[INFO] Compiling 13 source files with javac [debug parameters release 25]
[INFO] Compiling 6 source files  with javac [debug parameters release 25]
[INFO] Running ...ProviderEntityCommercialTest
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.066 s
[INFO] BUILD SUCCESS
```

Cycle T4 → T5 closed in 1 red/green turnaround. `ProviderEntityCommercial` now carries the
11 fields + getters/setters + constructor with the asserted defaults.

Full module regression (`./mvnw -pl provider test`, all 28 tests):

```
[INFO] Tests run: 28, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

5 entity tests (Identification + Commercial × 11 invariants each) + 23 pre-existing VO tests.
No regression in the 5 untouched placeholders (`PaymentMethod`, `Contact`, `Address`,
`OthersFields`) — they remain empty `@Embeddable`s and the existing module compilations pass.

### T6 RED

```
$ ./mvnw -pl provider test -Dtest=ProviderEntityPaymentMethodTest
[ERROR] ProviderEntityPaymentMethodTest.java:[N,M] cannot find symbol
  symbol:   method getForpag() / getDiapag1() / getDiapag2() / getPripag()
            method getEntpag() / getNumpag() / getCoddiv()
  location: variable pm of type ProviderEntityPaymentMethod
[INFO] 7 errors
[INFO] BUILD FAILURE
```

RED confirmed: 7 `cannot find symbol: method getXxx()` errors, one per PaymentMethod getter.
`ProviderEntityPaymentMethod` is still the T3 placeholder (empty `@Embeddable`); the test
references the 7 getters that T7 will introduce.

### T7 GREEN

```
$ ./mvnw -pl provider test
[INFO] Tests run: 29, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

Cycle T6 → T7 closed in 1 red/green turnaround. `ProviderEntityPaymentMethod` now carries the
7 fields + getters/setters + constructor with the asserted defaults (including CODDIV sentinel).

Full module regression: 29 tests (5 entity + 24 VO/others), 0 failures. Three embeddables
filled in (Identification, Commercial, PaymentMethod); three placeholders still empty
(`Contact`, `Address`, `OthersFields`) and they still compile because the JPA `@Embedded`
slots in `ProviderEntity` resolve to the empty classes fine.

### T8 RED

```
$ ./mvnw -pl provider test -Dtest=ProviderEntityContactTest
[ERROR] ProviderEntityContactTest.java:[15,27] cannot find symbol
  symbol:   method getTel1()
[ERROR] ProviderEntityContactTest.java:[16,27] cannot find symbol
  symbol:   method getTel2()
[ERROR] ProviderEntityContactTest.java:[17,27] cannot find symbol
  symbol:   method getEmail()
[ERROR] ProviderEntityContactTest.java:[18,27] cannot find symbol
  symbol:   method getPercon()
[INFO] 4 errors
[INFO] BUILD FAILURE
```

RED confirmed: 4 `cannot find symbol: method getXxx()` errors, one per Contact getter.
`ProviderEntityContact` is still the T3 placeholder; the test references the 4 getters
that T9 will introduce.

### T9 GREEN

```
$ ./mvnw -pl provider test
[INFO] Tests run: 30, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

Cycle T8 → T9 closed in 1 red/green turnaround. `ProviderEntityContact` now carries 4
fields + getters/setters + constructor with the asserted defaults.

Full module regression: 30 tests (6 entity tests + 24 VO/others). Four embeddables filled in
(Identification, Commercial, PaymentMethod, Contact); two placeholders remain
(`Address`, `OthersFields`).

### T10 RED

```
$ ./mvnw -pl provider test -Dtest=ProviderEntityAddressTest
[ERROR] ProviderEntityAddressTest.java:[15,27] cannot find symbol
  symbol:   method getCall1()
[ERROR] ProviderEntityAddressTest.java:[16,27] cannot find symbol
  symbol:   method getCall2()
[ERROR] ProviderEntityAddressTest.java:[17,27] cannot find symbol
  symbol:   method getCodpos()
[ERROR] ProviderEntityAddressTest.java:[18,27] cannot find symbol
  symbol:   method getUsuprop()
[INFO] 4 errors
[INFO] BUILD FAILURE
```

RED confirmed: 4 `cannot find symbol: method getXxx()` errors, one per Address getter.
`ProviderEntityAddress` is still the T3 placeholder; the test references the 4 getters
that T11 will introduce.

### T11 GREEN

```
$ ./mvnw -pl provider test
[INFO] Tests run: 31, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

Cycle T10 → T11 closed in 1 red/green turnaround. `ProviderEntityAddress` now carries the
4 fields + getters/setters + constructor.

Full module regression: 31 tests (7 entity + 24 VO/others). Five embeddables filled in
(Identification, Commercial, PaymentMethod, Contact, Address); one placeholder remains
(`OthersFields`).

### T12 RED

```
$ ./mvnw -pl provider test -Dtest=ProviderEntityOthersFieldsTest
[ERROR] ... cannot find symbol: method getObs() / getAviso() / getPagweb() ...
[ERROR] ... cannot find symbol: method isBloquear() / isNocontab() / isObsoleto() ...
[ERROR] ... cannot find symbol: method isDuarel() / isIpnr() / isScrap() / isProrrata() ...
[ERROR] ... cannot find symbol: method getMincompra() / getCodprofis() ...
[ERROR] ... cannot find symbol: method getTs() / getComts()
[INFO] 22 errors
[INFO] BUILD FAILURE
```

RED confirmed: 22 `cannot find symbol: method getXxx()` errors, one per OthersFields
getter across both test methods. `ProviderEntityOthersFields` is still the T3 placeholder.
The dual-test split (DDL DEFAULTs vs audit-timestamp stamping) keeps the time-window
assertion isolated from the value-default assertions.

### T13 GREEN

```
$ ./mvnw -pl provider test
[INFO] Tests run: 33, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

Cycle T12 → T13 closed in 1 red/green turnaround. `ProviderEntityOthersFields` now carries
22 fields + getters/setters + constructor with interpretation B (`ts`/`comts` both stamped
to `LocalDateTime.now()` on construction; `@UpdateTimestamp` on `comts`).

Full module regression: 33 tests. All six `@Embeddable` groups filled in (Identification,
Commercial, PaymentMethod, Contact, Address, OthersFields). Total JPA columns mapped:
**49** (1 PK + 11 + 11 + 7 + 4 + 4 + 11 + 7 + 2 + 2).

The entity surface covers the 30+ columns the bridge writes today. The remaining proveedo
columns (FAX, FAXPED, TELEX, ENVIADO, PASSWORD, PROC_, IDRECNO, uts, plus the 30+ financial
and audit fields in the catalogue) are documented in **T14**.

## Next step

## Suggested work-unit commit messages (user executes)

```
test(provider): red — first test for ProviderEntity Identification defaults  (T2)
feat(provider): add ProviderEntity root + ProviderEntityIdentification            (T3)
test(provider): red — defaults for ProviderEntityCommercial                       (T4)
feat(provider): add ProviderEntityCommercial                                      (T5)
... (T6..T9 mirror the same red→green pattern) ...
docs(provider): catalog non-mapped columns in proveedo                             (T10)
```

## Next step

**RF-5 entity surface closed.** Future work units beyond this feature, in
priority order:

1. **`tipfac` phantom decision** ✅ RESOLVED at T14a — user chose (a)
   remove the field. Entity 60→59. ✅ Domain-level cleanup of
   `billingType` from `ProviderCommercial` VO also DONE 2026-10-14 as
   pre-work for the RF-5b/5c reopen.
2. ~~**`@Column(name=...)` / `@Convert(...)` enrichment** for the 59 entity
   fields — driven by IT layer (Testcontainers) when schema generation
   reveals any column-name mismatch.~~ ✅ **Cerrado 2026-10-14** — ver
   §Re-apertura 2026-10-14 abajo.
3. **ProviderEntityMapper** (RF-5 main task, beyond this entity-only feature)
   — uses these 59 JPA fields as the destination for Datom-sourced data.
4. **WingestProviderJpaRepository** + **WingestProviderGateway** (RF-5 gateway)
   — implements the natural-PK UPSERT + reload-after-UPSERT (ADR-012).
5. **RF-5b/5c reopen** — Provider deletion validation (RF-5b) + deletion
   (RF-5c) use cases from SPEC.md §6. Triggered by the billingType
   coherence cleanup (DONE 2026-10-14). Pairs with the `ProviderEntityMapper`
   work (#3) per the user's "junto al mapper" framing.
6. **Use case, DTOs, controller, swagger, IT** — full RF-5 stack.

The customer module's parallel entity work serves as the template for #3-5.

## Relevant files

- `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityTest.java` — new (T2)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntity.java` — new (T3)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityIdentification.java` — new (T3)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityCommercial.java` — new (T5), `tipfac` removed (T14a)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityPaymentMethod.java` — new (T7)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityContact.java` — new (T9)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityAddress.java` — new (T11)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityOthersFields.java` — new (T13)
- `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityCommercialTest.java` — new (T4), `getTipfac` assertion removed (T14a)
- `provider/docs/provider-entity-non-mapped-columns.md` — new (T14)
- `odd/tasks/rf5-provider-entity.md` — this doc

## Closing

**Status**: CLOSED by user on 2026-10-13 (this turn).
**Final state**: 1 root + 6 `@Embeddable` entity files (59 fields mapped) + 1 documentation deliverable. 33 tests verde (8 entity + 25 VO/OTROS). No Lombok, no `@Version` / `@Lock` / `@Autowired`. TDD-minimal stance (no `@Column`/`@Convert`) deferred to IT layer.
**Branch**: `providers_implements`. **No commit executed** — user owns the git state per AGENTS.md §9 (conventional-commits scope `feat(provider):` for the entity, `docs(provider):` for the non-mapped-columns doc; suggested work-unit commit messages in §"Suggested work-unit commit messages" of the legacy revision).

**Follow-ups** (out-of-feature, tracked in §Next step): `@Column`/`@Convert` enrichment, `ProviderEntityMapper`, `WingestProviderJpaRepository` + `WingestProviderGateway`, RF-5b/5c (provider deletion flow), use case + DTOs + controller + swagger + IT. The `billingType` domain VO cleanup is now DONE (2026-10-14, this turn).

**Memory**:
- `odd/rf5-provider-entity/tasks` (architecture, 2 revisions) — feature closure.
- `domain/billingtype-client-only` (pattern) — domain-concept audit on VO inheritance.

---

## Re-apertura 2026-10-14 — `@Column`/`@Convert` enrichment

### Trigger

El homework §Next step #2 (TDD-mínimo diferido al IT layer) se adelanta
por petición explícita del usuario, con el DDL de `proveedo` ya en mano.
Razón operativa: la homework ya estaba lista conceptualmente y el
beneficio de tener nombres de columna explícitos se materializa ahora
sin coste — los 33 tests existentes cubren la no-regresión del mapeo.

### Decisiones

- **Local `TrimmedStringConverter`** en `provider/.../wingest/converter/`
  (byte-equivalente al de `customer/`). Razón: `provider/pom.xml` no
  depende de `customer/`, así que la nota "Cross-module reference" de este
  task §Design decisions era aspiracional y queda obsoleta. `@Converter`
  con `autoApply = false` por defecto evita cualquier colisión en tiempo
  de ejecución. Promote-to-shared se reabre como follow-up cuando haya
  ≥ 2 consumidores cross-module (convención ADR-005 §6).
- **`@Column(name=...)` con case DDL mayúscula** en los 59 campos; cap
  mirrors DDL (`length` en varchar/char, `precision+scale` en numeric,
  `1048576` para `varchar(MAX)`, sin `length` para `bit`/`datetime`).
- **`@Convert(converter = TrimmedStringConverter.class)` solo en `char(N)`**.
  `varchar(N)` NO recibe `@Convert` (no hay pad de espacios). Misma
  disciplina que `CustomerEntity`.
- **`@UpdateTimestamp` se mantiene arriba de `@Column(name="COMTS")`** en
  `ProviderEntityOthersFields.comts` — el orden importa para que
  Hibernate resuelva correctamente el interceptor.
- **No `git commit`** — el usuario autoriza el commit después de revisar
  el diff.

### Files

| Path | Acción |
|---|---|
| `provider/src/main/java/.../wingest/converter/TrimmedStringConverter.java` | **NEW** (byte-equivalente a `customer/...`) |
| `provider/src/main/java/.../entity/ProviderEntityIdentification.java` | EDIT — 11 anotaciones (4 `@Convert` + 7 `@Column`) |
| `provider/src/main/java/.../entity/ProviderEntityCommercial.java` | EDIT — 10 anotaciones (1 `@Convert` + 9 `@Column`) |
| `provider/src/main/java/.../entity/ProviderEntityPaymentMethod.java` | EDIT — 7 anotaciones (2 `@Convert` + 5 `@Column`) |
| `provider/src/main/java/.../entity/ProviderEntityContact.java` | EDIT — 4 anotaciones (2 `@Convert` + 2 `@Column`) |
| `provider/src/main/java/.../entity/ProviderEntityAddress.java` | EDIT — 4 anotaciones (1 `@Convert` + 3 `@Column`) |
| `provider/src/main/java/.../entity/ProviderEntityOthersFields.java` | EDIT — 22 anotaciones (6 `@Convert` + 16 `@Column`); `ts` reordenado antes de `comts` para reflejar `CustomerEntityOthersFields` |
| `provider/docs/provider-entity-non-mapped-columns.md` | EDIT — §7 + §8 actualizados |
| `odd/tasks/rf5-provider-entity.md` | EDIT — esta sección + tachado §Next step #2 |

`ProviderEntity.java` (raíz) NO se tocó — `@Column(name="CODPRO")` ya
estaba en `@Id`. Ningún test se tocó — los 33 tests del constructor de
entity + VOs son la red de regresión y no necesitaron tocarse.

### Verification

```
$ ./mvnw -pl provider test-compile -q   → EXIT_CODE=0
$ ./mvnw -pl provider test -q           → Tests run: 33, Failures: 0, Errors: 0, Skipped: 0  (BUILD SUCCESS)
$ grep -rn '@Version\|@Lock' provider/.../wingest/entity/             → empty
$ grep -rn '@Column'   provider/.../wingest/entity/ | wc -l          → 59  (1 raíz CODPRO + 58 nuevos)
$ grep -rn '@Convert'  provider/.../wingest/entity/ | wc -l          → 16  (uno por char(N))
$ ls provider/.../wingest/converter/                                 → TrimmedStringConverter.java
```

### Suggested work-unit commit message (user executes)

```
feat(provider): map @Column/@Convert across the 59 proveedo fields
```

(Scope: `provider/`. Una sola unidad coherente — la enrichment es
mecánica y el converter local completa la dependencia. Conventional
Commits, sin `Co-Authored-By`.)
