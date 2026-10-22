---
id: provider-jpa-test-infrastructure
module: provider
title: "IT de round-trip JPA de ProviderEntity con las 59 columnas mapeadas"
status: draft
updated: 2026-10-15
rf: RF-5
---

# Feature: provider-jpa-test-infrastructure

## Objective

Close the JPA test-infrastructure parity gap with `customer/`: ship a
`@DataJpaTest` round-trip IT for `ProviderEntity` ↔ `proveedo` columns, plus
the supporting infra (test configuration, SQL capture, fluent Mother). End
state: every persistent column on `ProviderEntity` is proven round-trip-safe
through H2 with the exact DDL that production uses (H2 in `MODE=MSSQLServer`
is the substitute MSSQL driver per AGENTS.md §6.2).

## Problem

The provider JPA layer (`infrastructure/erp/wingest/entity/`) has 6
`@Embeddable` classes + 1 root entity, declared with `@Column` names +
`@Convert(TrimmedStringConverter.class)` placement for 16 char(N) columns,
plus 3 project-rule defaults that the constructor enforces (IRPFBASTOT=1,
GFINBASTOT=1, ESTISO="0") and 2 audit timestamps (`ts`, `comts` with
`@UpdateTimestamp`). The 6 entity-test classes that Tanda 1 added pin each
constructor default; what they do NOT pin is **what reaches the DB on
round-trip** — does Hibernate write NULL when the constructor left a field
empty? does `@Convert` trim trailing whitespace per the same rule as customer?
do the project-rule constructors survive INSERT/UPDATE? does the
`@UpdateTimestamp` fire?

Without an IT, every mapper regression (`ProviderEntityMapper`, the 11
mappers, the 5 translators) is silent at the column-name level until a full
SQL Server integration run. That is the gap the customer module closed with
`CustomerEntityMappingIT` (699 lines, ~30 tests). Provider has no equivalent.

## Scope (4 new test files + 1 resource)

| # | File | Purpose |
|---|---|---|
| 1 | `provider/src/test/java/.../wingest/ProviderJpaTestConfiguration.java` | `@SpringBootConfiguration + @EnableAutoConfiguration` mirror of `CustomerJpaTestConfiguration` |
| 2 | `provider/src/test/java/.../wingest/testutil/SqlCapture.java` | `ListAppender<ILoggingEvent>` attached to `org.hibernate.SQL`; reads `SQL_LIST` from logback |
| 3 | `provider/src/test/java/.../wingest/entity/ProviderEntityMother.java` | Fluent builder (`aValidProvider()` + `with(key, value)` + typed atajos + `build()`); defaults mirror each embeddable's constructor |
| 4 | `provider/src/test/java/.../wingest/entity/ProviderEntityMappingIT.java` | `@DataJpaTest` + H2 + `TestEntityManager`; round-trip of all 59 mapped columns, grouped by embeddable, plus reflection-level invariants |
| 5 | `provider/src/test/resources/logback-test.xml` | `SQL_LIST` appender on `org.hibernate.SQL` (NEW — provider had none) |

## Constraints

- **No production code change.** Test infrastructure only. All four files
  live in `src/test/java/...` and the one resource lives in `src/test/resources/`.
- **Test-first discipline** per AGENTS.md §5 + `skills/tdd-strict/SKILL.md`:
  **RED → GREEN → REFACTOR normal** — not straight-to-green. The Mother +
  the IT grow together: every test that uses a new Mother field drives the
  field's existence; the IT fails before Mother exists; Mother grows;
  the IT passes.
- **English** in code, test method names, `@DisplayName` strings,
  `assertThat(...).as("...")` rationale.
- **No Lombok, no Javadoc** (AGENTS.md §3, §10).
- **No `@Autowired` on fields of business logic** (constructor injection
  only); `@Autowired TestEntityManager em` on the IT is the documented
  exception per `clean-architecture` skill §2.
- **No mocks on the SUT** (tdd-strict §4): `ProviderEntity` is real; the
  embeddables are real; `TestEntityManager` is the test fixture.
- **No Lombok, no `addAnnotated` on `JdbcTest`*` paths — `SqlCapture` only
  reads the configured `SQL_LIST` appender.
- **Conventional Commits** with scope `provider:`. No `Co-Authored-By`,
  no AI attribution.
- **NO automatic commits.** The agent does the work; the user executes
  `git commit` after inspecting.
- **TDD mode is RED → GREEN → REFACTOR.** This is not a pinning exercise
  of pre-existing behaviour — the IT itself is new code, the Mother is new
  code, the SQL infra is new code. Each `@Test` is preceded by a deliberate
  compile-or-RED failure that demands its Mother with() / build() shape.

## 59 mapped columns (counted from sources)

```
ProviderEntity                       : 1   (codpro)
ProviderEntityIdentification         : 11  (nom, cif, tipodni, tipivacl2,
                                              tipiva, regiva, tanirpf,
                                              tangasfin, irpfbastot,
                                              gfinbastot, codter)
ProviderEntityCommercial             : 10  (tippor, tandespro, tandescom,
                                              codpun, estiso, envped,
                                              trans, actcom, punver,
                                              acreedor)
ProviderEntityPaymentMethod          : 7   (forpag, diapag1, diapag2,
                                              pripag, entpag, numpag,
                                              coddiv)
ProviderEntityContact                : 4   (tel1, tel2, email, percon)
ProviderEntityAddress                : 4   (call1, call2, codpos, usuprop)
ProviderEntityOthersFields           : 22  (obs, aviso, pagweb, codidi,
                                              cuecon, cueconser, acc,
                                              codean, condentr, horarioent,
                                              desope, bloquear, nocontab,
                                              obsoleto, duarel, ipnr, scrap,
                                              prorrata, mincompra, codprofis,
                                              ts, comts)
                                       ────
                                       59
```

`@Convert(TrimmedStringConverter.class)` count: **16** char(N) fields
(`identification.cif, tipiva, regiva, codter; commercial.estiso;
paymentMethod.forpag, coddiv; contact.tel1, tel2; address.codpos;
othersFields.codidi, cuecon, cueconser, acc, codean, condentr`).

Varchar/varchar(MAX) without `@Convert`: **12** (`identification.nom;
commercial.tippor; contact.email, percon; address.call1, call2, usuprop;
othersFields.obs, aviso, pagweb, horarioent, desope`).

## Pattern reference (proven in customer)

`customer/src/test/java/.../wingest/` — the four mirrors this feature
follows byte-for-byte in shape:

- `CustomerJpaTestConfiguration.java` (9 lines, `@SpringBootConfiguration +
  @EnableAutoConfiguration`)
- `testutil/SqlCapture.java` (39 lines, `ListAppender<ILoggingEvent>` read
  via `logger.getAppender("SQL_LIST")`)
- `entity/CustomerEntityMother.java` (223 lines, fluent builder, EMBEDDABLE_ACCESSORS
  map, defaults Map<String,Object>, typed atajo setters)
- `entity/CustomerEntityMappingIT.java` (699 lines, `@DataJpaTest`,
  `@ActiveProfiles("test")`, `@EntityScan`, `@Import(...TestConfiguration.class)`,
  `TestEntityManager` injection, ~30 tests grouped by embeddable + 2 reflection
  tests + 1 NOT NULL test + 2 SQL capture tests)

`customer/src/test/resources/logback-test.xml` (7 lines, `<appender
name="SQL_LIST" class="ch.qos.logback.core.read.ListAppender"/>`,
`<logger name="org.hibernate.SQL" level="DEBUG" additivity="false">`).

## Per-test-class shape (planned, ~22 tests)

| # | `@Test` name | Embeddable | Behaviour pinned |
|---|---|---|---|
| 1 | `contextBoots` | — | Spring boots with H2 + test profile + provider slice |
| 2 | `roundTripsIdentificacionPk` | identification | codpro, nom, cif survive persist+find |
| 3 | `roundTripsIdentificacionFiscal` | identification | tipiva, tipivacl2, regiva, tipodni, codter round-trip |
| 4 | `roundTripsIdentificacionWithholdings` | identification | tanirpf (p=5 s=2), tangasfin, irpfbastot=1, gfinbastot=1 survive |
| 5 | `roundTripsComercialProveedor` | commercial | tippor, codpun, tandespro, tandescom round-trip |
| 6 | `roundTripsEstisoOrdinal` | commercial | estiso ordinal-as-string "0" round-trips |
| 7 | `roundTripsComercialFlags` | commercial | envped, trans, actcom, punver, acreedor round-trip |
| 8 | `roundTripsPago` | paymentMethod | forpag, diapag1/2, pripag, entpag, numpag round-trip |
| 9 | `roundTripsCoddivSentinel` | paymentMethod | EUR "   " → "", USD "002" → "002", GBP "003" → "003" |
| 10 | `roundTripsContacto` | contact | tel1, tel2, email, percon + trim verification |
| 11 | `roundTripsDireccion` | address | call1, call2, codpos, usuprop round-trip |
| 12 | `roundTripsObsMax` | othersFields | obs + aviso varchar(MAX) carry 1000+ chars |
| 13 | `roundTripsWebPortal` | othersFields | codidi char(3) round-trip |
| 14 | `roundTripsBooleanFlags` | othersFields | bloquear, nocontab, obsoleto, duarel, ipnr, scrap, prorrata |
| 15 | `roundTripsNumericsOthers` | othersFields | mincompra (p=18 s=6), codprofis (p=18 s=0) |
| 16 | `tsStampedToNowOnConstruction` | othersFields | `new ProviderEntity()` → ts + comts within ±1s of `now` |
| 17 | `comtsStampedOnUpdate` | othersFields | `@UpdateTimestamp` fires on UPDATE (comts advances) |
| 18 | `declaresExactly59Fields` | reflection | 1 (codpro) + 11 + 10 + 7 + 4 + 4 + 22 = 59 |
| 19 | `convertPresentOnCharFields` | reflection | 16 char(N) fields carry `@Convert(TrimmedStringConverter.class)` |
| 20 | `convertAbsentOnVarcharFields` | reflection | 12 varchar/MAX fields have NO `@Convert` |
| 21 | `notNullViolationThrows` | identification | setting `nom = null` after construction raises a NOT NULL violation |
| 22 | `snakeCaseColumnsPreserved` | — | USUPROP, ACC, CODEAN, CONDENTR appear in generated SQL |

(Test count is roughly the customer IT's coverage scaled to provider's
59-column surface. No "excluded column" test — provider has none; every
DDL column maps to a field.)

## Verification

```bash
export JAVA_HOME=/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"

# Baseline: Tanda 1 479 must stay green
./mvnw -pl provider test -q                                       # 479 verde

# New IT runs (slice layer, surefire)
./mvnw -pl provider test -Dtest=ProviderEntityMappingIT          # ~22 green

# No production touched
git diff --stat provider/src/main/java/                            # empty

# No mocks in the IT
grep -rn 'mock(' provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityMappingIT.java
# Expected: empty (H2 + TestEntityManager + Mother — no mocks)

# No @SpringBootTest in the IT (slice only)
grep -n '@SpringBootTest' provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityMappingIT.java
# Expected: empty (DataJpaTest only)

# No @Autowired on business-logic fields (only TestEntityManager em)
grep -n '@Autowired' provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/entity/ProviderEntityMappingIT.java
# Expected: ONLY the TestEntityManager line
```

## Acceptance criteria

- 4 new test files created; 1 new test resource.
- No production code changed (`git diff --stat provider/src/main/java/`
  empty).
- `./mvnw -pl provider test -q` → 0 failures. Total tests
  `>= 479 (Tanda 1) + ~22 (this) = ~501`.
- `ProviderEntityMother` defaults mirror each embeddable's constructor
  (no hardcoded values that contradict the constructor's DDL/project-rule
  defaults).
- Every test method has a behaviour-shaped name and `@DisplayName` (no
  `test1`, no method-mirror).
- Zero mocks anywhere in `ProviderEntityMappingIT`.
- Reflection tests (`declaresExactly59Fields`, `convertPresentOnCharFields`,
  `convertAbsentOnVarcharFields`) match the column count from the DDL and
  the `@Convert` placement from the entity sources.
- SQL-capture tests assert the snake_case column names actually emitted.
- Every char(N) `@Convert` test verifies trim behaviour (padded input →
  trimmed output).
- `declaresExactly59Fields` passes (it also serves as a regression detector
  for accidental column adds/removes).
- `application-test.yml` of provider is NOT touched (the slice tests pick
  up the H2 URL there in Tanda 1; this feature reuses it).

## Out of scope (deferred)

- H3 controller 422 tests (Tanda 3, `provider-controller-422-h3`).
- `application-style-alignment` sealed-type switch idiom
  (Tanda 3, `provider-application-style-alignment`).
- SRP audit on `ProviderEntityOthersFields`
  (Tanda 3, `provider-entity-others-fields-srp`).
- `ProviderTest` (aggregate test) — Tanda 3.
- `@PrePersist` audit-timestamp stamping (the bridge lets the constructor
  set `ts` + the `@UpdateTimestamp` manage `comts`; no `@PrePersist` hook
  has been added yet — out of scope for this Tanda).
- Testcontainers / MSSQL IT (per AGENTS.md §6.2, production MSSQL is
  deferred — H2 in `MODE=MSSQLServer` is the substitute for the
  test profile).

## Suggested work-unit commit message (user executes)

```
feat(provider): JPA test infrastructure (ProviderEntityMother + IT + SqlCapture + JPA config)
```

Conventional Commits, scope `provider:`, no `Co-Authored-By`, no AI
attribution (AGENTS.md §9).

## TDD mode

**RED → GREEN → REFACTOR normal** (not straight-to-green). The Mother
fields are driven by each `@Test`'s `with(...)` call: the IT compiles
to Mother-with-field X missing, Mother grows X, IT goes GREEN. The cycle
is enforced as: write the first `@Test` for the identification group →
compile RED (Mother or `with()` missing) → add the field → run → GREEN →
write the next `@Test` → repeat. The reflective invariants
(`declaresExactly59Fields`, etc.) come last — they cover the whole
surface once all round-trips are green.

## Project anchors (link only — do not duplicate)

- `odd/tasks/customer-mapper-test-organization.md` + the (pending)
  `customer-jpa-test-infrastructure` precedent: same structure, mirrored.
- `skills/tdd-strict/SKILL.md` — full skill (every diagnostic).
- `skills/clean-architecture/SKILL.md` — JPA layer conventions (no
  business logic in `entity/`, constructor injection, `@Embeddable`
  discipline).
- `skills/jpa-repository-conventions/SKILL.md` — UPSERT, no `@Version`,
  no `@Lock`, reload-after-save (the IT is a witness, not a writer).
- `customer/src/test/java/.../wingest/` — exact mirrors.
- AGENTS.md §3 (English for code/tests), §5 (testing skill pointer),
  §6.2 (H2 in `MODE=MSSQLServer`), §9 (commit conventions), §10
  (no Lombok / no Javadoc / no production change for tests).
