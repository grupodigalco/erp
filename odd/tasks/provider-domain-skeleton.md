# Feature: provider-domain-skeleton

## Objective

Create the **domain skeleton** of the `provider/` module — entity + VOs —
mirroring the shape of `customer/`, with the four differences that the
user specified for providers. **No DTOs, no use cases, no ports, no
infrastructure, no tests** for this iteration. TDD for domain
validations is a follow-up (the user has explicitly requested to
defer it; "el dominio está marcado por Datom, no por nuestros
requerimientos").

## Provider vs Customer — the explicit differences (final, user-confirmed)

User listed 4 differences in the first message, then a 5th
clarification: 3 customer-only VOs are absent from the provider
domain entirely (no activity, no groups, no credit risk).

1. **`IsoStatus` enum** (provider-specific quality/certification
   status). Six values originally supplied in Spanish by the user
   and subsequently renamed to English (per project convention —
   all other enums in the repo are English); descriptions stay in
   Spanish as UI labels and are not sent to Wingest (only the
   ordinal is mapped):

   ```java
   public enum IsoStatus {
       NONE(""),
       CERTIFICATE_APPROVED("Aprovado por certificado/ISO"),
       HISTORY_APPROVED("Aprobado por Histórico"),
       TRIAL_APPROVED("Aprovado por período de prueba"),
       REJECTED_APPROVED("Aprobado por suspenso"),
       REJECTED("Suspenso");
   }
   ```

2. **`ProviderType` enum** (provider classification). Three values:
   `PROVIDER`, `CREDITOR`, `CARRIER`. The user gave the values as a
   closed list; no descriptions specified (mirror `Currency` shape).

3. **No `CustomerTypeName` equivalent.** Customers have a free-form
   `CustomerTypeName` String; providers replace it with the typed
   `ProviderType` enum above.

4. **Financial expense percentage** (`FinancialExpenseRate`),
   semantically distinct from the customer `WithholdingRate` (IRPF)
   but identical in shape (`BigDecimal`, 0–100, 2 decimals). Lives in
   `shared/domain/valueobjects/tax/` because both `provider/` and
   `purchasing/` will consume it (≥ 2 consumers → shared by ADR-005
   §6). This is the SAME placement rationale as `WithholdingRate`.

5. **Three customer-only VOs are absent from the provider domain**
   (user correction, second message):
   - `Activity` → NOT in provider. Stays in `customer/`.
   - `GroupCode` → NOT in provider. Stays in `customer/`.
   - `CreditRisk` → NOT in provider. Stays in `customer/`.

   Consequence: `ProviderIdentification` has 11 fields (no Activity,
   no GroupCode). `ProviderCommercial` has 8 fields (no CreditRisk,
   no CustomerTypeName, gains `ProviderType` + `IsoStatus`). No
   promotion to `shared/` is needed for these VOs — they simply do
   not exist on the provider side.

## Design decisions (taken by the orchestrator, documented here)

- **`ProviderType` → inside `ProviderCommercial`** (parallel to
  `CustomerTypeName` in `CustomerCommercial`). It is a business
  classification, not an identification attribute, so it sits next
  to the other commercial terms (currency, billing type, agent).
- **`IsoStatus` → inside `ProviderCommercial`** (quality/operational
  attribute of the commercial relationship, parallel to where
  customer puts its `creditRisk`).
- **`FinancialExpenseRate` → inside `ProviderIdentification`**
  (parallel to `WithholdingRate` inside `CustomerIdentification` —
  the IRPF/withholding line is an identification attribute of the
  tax subject, not a commercial term).
- **`FinancialExpenseRate` factory name: `of(BigDecimal)`**, matching
  the convention of `WithholdingRate.of(...)`, `CreditRisk.of(...)`,
  `GroupCode.of(Integer)`. Returns `null` for `null` input (parallel
  to `WithholdingRate.of(null) == null` — provider is allowed to
  opt out of financial expense).
- **`IsoStatus` factory: `fromCode(String code)`**, parallel to
  `Currency.fromCode(...)`. Trim + uppercase; throws
  `InvalidIsoStatusException` on `null`/blank/unknown.
- **`ProviderType` factory: `fromCode(String code)`**, parallel to
  `Currency.fromCode(...)`. Throws `InvalidProviderTypeException` on
  `null`/blank/unknown.
- **Aggregates follow the two-path construction (ADR-007)**:
  empty-body compact constructor (bypass) + `create(...)` factory
  with `requireNonNull` on the four composite VOs and on
  `registrationDate`. `notes` is the only optional scalar.

## Problem

The `provider/` Maven module exists (root `pom.xml` line 19 + own
`provider/pom.xml`) but its `src/` tree is empty. RF-5 (Provider
Synchronization) needs a domain. We are establishing that domain
now, with the same architectural shape as `customer/` so the
infrastructure work later (Wingest adapter, controller, sync use
case) can follow the proven path.

## Scope

**In:**

`shared/` (cross-module VOs the provider aggregate reuses):

- `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/tax/FinancialExpenseRate.java` — `record(FinancialExpenseRate(BigDecimal value))`, `of(BigDecimal)` factory identical in shape to `WithholdingRate.of(...)`. Null-tolerant input.
- `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/tax/InvalidFinancialExpenseRateException.java` — `extends DomainException`, mirror of `InvalidWithholdingRateException` (carries `value` + `reason`).

`provider/`:

- `provider/src/main/java/com/digalco/erp/provider/domain/exception/InvalidProviderException.java` — `extends DomainException`, fieldName-carrying, parallel to `InvalidCustomerException`.
- `provider/src/main/java/com/digalco/erp/provider/domain/exception/InvalidProviderTypeException.java` — for `ProviderType.fromCode(...)` failures.
- `provider/src/main/java/com/digalco/erp/provider/domain/exception/InvalidIsoStatusException.java` — for `IsoStatus.fromCode(...)` failures.
- `provider/src/main/java/com/digalco/erp/provider/domain/valueobjects/ProviderType.java` — `enum { PROVIDER, CREDITOR, CARRIER }`, `fromCode(String)`.
- `provider/src/main/java/com/digalco/erp/provider/domain/valueobjects/IsoStatus.java` — `enum` with the six values + descriptions the user supplied, `fromCode(String)`, `description()`.
- `provider/src/main/java/com/digalco/erp/provider/domain/valueobjects/ProviderAddress.java` — `record` of address sub-VOs, `create(String...)` factory, parallel to `CustomerAddress`.
- `provider/src/main/java/com/digalco/erp/provider/domain/valueobjects/ProviderContact.java` — `record` of contact sub-VOs, parallel to `CustomerContact`.
- `provider/src/main/java/com/digalco/erp/provider/domain/valueobjects/ProviderCommercial.java` — `record` carrying `ProviderType` + `IsoStatus` + the other commercial VOs; `customerType` AND `creditRisk` are gone (Datom's provider has no credit-risk concept).
- `provider/src/main/java/com/digalco/erp/provider/domain/valueobjects/ProviderIdentification.java` — `record` with 11 fields (no `Activity`, no `GroupCode`); `FinancialExpenseRate financialExpenseRate` replaces the role of `WithholdingRate withholdings`.
- `provider/src/main/java/com/digalco/erp/provider/domain/valueobjects/ProviderPaymentMethod.java` — `record`, parallel to `CustomerPaymentMethod`.
- `provider/src/main/java/com/digalco/erp/provider/domain/entities/Provider.java` — aggregate, parallel to `Customer` (identification + commercial + paymentMethod + billingAddress + contact + registrationDate + notes + active).

**Out (deferred — follow-up features):**

- No DTOs (`application/dto/ProviderDto.java` etc.) — user said
  domain only.
- No mappers (`application/mapper/`).
- No use cases (`application/usecase/`).
- No ports (`application/ports/`).
- No infrastructure (`infrastructure/`).
- No controllers.
- No tests (per user).
- No commits. The user owns every git state change.

## Constraints

- **Two-path VO construction (ADR-007).** Every record VO and the
  aggregate have an empty-body compact constructor (bypass) AND a
  `create(...)` factory with `requireNonNull` on mandatory sub-VOs.
  The mapper is the SOLE caller of the bypass; the factory is for
  DTO-to-domain composition (none yet — factories are wired but
  unused at this stage; that's fine, the convention is documented).
- **No Lombok** (AGENTS.md §3 + §10).
- **`domain/` is pure Java.** No `org.springframework.*` or
  `jakarta.persistence.*` import in any file under
  `provider/.../domain/` or `shared/.../domain/`. (The clean-
  architecture skill §1 pass-band fails the module otherwise.)
- **Cross-module VOs in `shared/`.** `FinancialExpenseRate` lives in
  `shared/domain/valueobjects/tax/` per ADR-005 §6 (≥ 2 consumers
  rule, same as `WithholdingRate`).
- **Spanish for enum value descriptions** when supplied by Datom
  (the user gave Spanish descriptions for `IsoStatus`; we keep them
  verbatim — Datom's contract, not our preference).
- **DO NOT COMMIT.** Read-only inspection + code creation only; the
  user owns every git state change. Conventional-commit messages
  may be SUGGESTED in the reply but never executed.

## Task checklist

- [ ] **T1** — `shared/.../tax/FinancialExpenseRate.java` (record + `of(...)`).
- [ ] **T2** — `shared/.../tax/InvalidFinancialExpenseRateException.java`.
- [ ] **T3** — `provider/.../domain/exception/InvalidProviderException.java`.
- [ ] **T4** — `provider/.../domain/exception/InvalidProviderTypeException.java`.
- [ ] **T5** — `provider/.../domain/exception/InvalidIsoStatusException.java`.
- [ ] **T6** — `provider/.../domain/valueobjects/ProviderType.java` (enum + `fromCode(...)`).
- [ ] **T7** — `provider/.../domain/valueobjects/IsoStatus.java` (enum + descriptions + `fromCode(...)` + `description()`).
- [ ] **T8** — `provider/.../domain/valueobjects/ProviderAddress.java` (record + `create(String...)`).
- [ ] **T9** — `provider/.../domain/valueobjects/ProviderContact.java` (record + `create(...)`).
- [ ] **T10** — `provider/.../domain/valueobjects/ProviderCommercial.java` (record + `create(...)` carrying `ProviderType` + `IsoStatus`).
- [ ] **T11** — `provider/.../domain/valueobjects/ProviderIdentification.java` (record + `create(...)` carrying `FinancialExpenseRate`).
- [ ] **T12** — `provider/.../domain/valueobjects/ProviderPaymentMethod.java` (record + `create(...)`).
- [ ] **T13** — `provider/.../domain/entities/Provider.java` (aggregate, two-path, parallel to `Customer`).
- [ ] **T14** — `./mvnw -pl shared,provider compile` → green.

## Acceptance criteria

- `./mvnw -pl shared,provider compile` exits 0.
- `find provider/src/main/java -name '*.java' | wc -l` == 11 (10 new + 1 from pom) and `find shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/tax -name 'FinancialExpense*' | wc -l` == 2.
- `grep -rn 'org.springframework\|jakarta.persistence' provider/src/main/java/com/digalco/erp/provider/domain/ shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/tax/FinancialExpenseRate.java` returns empty.
- `grep -rn 'Lombok\|@Data\|@Builder' provider/src/main/java/ shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/tax/FinancialExpense*` returns empty.
- `Provider.create(...)` throws `InvalidProviderException` on null mandatory VO.
- Every record VO has an empty-body compact constructor (`// Compact constructor intentionally empty. See ADR-007.`).
- Every record VO has a `create(...)` factory.

## TDD mode

**Not active for this feature** — per the user. The next feature
(`provider-domain-tdd-validations`) will run strict TDD against
these VOs. The convention is documented now so the TDD feature can
assume it.

## Progress

- [x] **T1** — `shared/.../tax/FinancialExpenseRate.java` ✅
- [x] **T2** — `shared/.../tax/InvalidFinancialExpenseRateException.java` ✅
- [x] **T3** — `provider/.../domain/exception/InvalidProviderException.java` ✅
- [x] **T4** — `provider/.../domain/exception/InvalidProviderTypeException.java` ✅
- [x] **T5** — `provider/.../domain/exception/InvalidIsoStatusException.java` ✅
- [x] **T6** — `provider/.../domain/valueobjects/ProviderType.java` ✅
- [x] **T7** — `provider/.../domain/valueobjects/IsoStatus.java` ✅
- [x] **T8** — `provider/.../domain/valueobjects/ProviderAddress.java` ✅
- [x] **T9** — `provider/.../domain/valueobjects/ProviderContact.java` ✅
- [x] **T10** — `provider/.../domain/valueobjects/ProviderCommercial.java` (7 fields) ✅
- [x] **T11** — `provider/.../domain/valueobjects/ProviderIdentification.java` (11 fields) ✅
- [x] **T12** — `provider/.../domain/valueobjects/ProviderPaymentMethod.java` ✅
- [x] **T13** — `provider/.../domain/entities/Provider.java` (aggregate, 8 fields) ✅
- [x] **T14** — `./mvnw -pl shared,provider compile` green ✅

### Out-of-scope-but-required work (Currency cross-module move)

Discovered during T14: `Currency` lived in `customer/.../valueobjects/Currency.java` and is
referenced by `ProviderCommercial`. ADR-005 §6 required promoting it to
`shared/.../payment/`. User approved the move plus the unit-test relocation. The
following out-of-scope work was completed:

- [x] **T15** — Created `shared/.../payment/Currency.java` (body bit-identical to customer original)
- [x] **T16** — Created `shared/.../payment/InvalidCurrencyException.java` (body bit-identical)
- [x] **T17** — Created `shared/.../test/.../payment/CurrencyTest.java` (body bit-identical, moved from customer)
- [x] **T18** — Deleted `customer/.../valueobjects/Currency.java`
- [x] **T19** — Deleted `customer/.../exception/InvalidCurrencyException.java`
- [x] **T20** — Deleted `customer/.../test/.../valueobjects/CurrencyTest.java`
- [x] **T21** — Updated `import` path in 13 customer/ files (7 main + 6 tests); 4 of these (CustomerCommercial.java, CustomerCommercialTest.java, CustomerDtoMapperTest.java, CustomerTest.java) required ADD-import or FQN-swap and were authorised in a follow-up run.
- [x] **T22** — Fixed `import` in `ProviderCommercial.java` (customer.Currency → shared.payment.Currency)

## Verification evidence

```
./mvnw -pl shared install -DskipTests -q          → exit 0
./mvnw -pl shared test -q                          → 524 tests, 0 failures
./mvnw -pl customer compile -q                     → exit 0
./mvnw -pl provider compile -q                     → exit 0
./mvnw -pl shared,customer,provider test -q        → 1184 tests total (524 + 660 + 0), 0 failures
./mvnw -pl shared,customer,provider compile -q     → exit 0
grep -rln 'com.digalco.erp.customer.domain.valueobjects.Currency\|com.digalco.erp.customer.domain.exception.InvalidCurrencyException' customer/src provider/src shared/src → empty
grep -rn 'org.springframework\|jakarta.persistence' provider/.../domain/ shared/.../payment/Currency.java shared/.../tax/FinancialExpenseRate.java → empty
grep -rn 'Lombok\|@Data\|@Builder' provider/src/main/ shared/.../payment/ shared/.../tax/FinancialExpense* → empty
```

Worktree shape: 27 changes (11 untracked provider/, 5 untracked shared/, 1 untracked
odd/tasks/provider-domain-skeleton.md, 17 modified customer/, 3 deleted customer/).
No `git commit` performed.

## Suggested work-unit commit message (user executes)

```
feat(provider): add provider domain skeleton (entity, VOs, enums)
```

(One commit is fine for the skeleton — it is a single coherent
unit. The TDD feature will be its own commit.)

## Next step

After the writer returns green, the user reviews the diff and
decides whether to commit. The follow-up feature
`provider-domain-tdd-validations` will add the red tests.

## Relevant files

- `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/tax/FinancialExpenseRate.java` — new
- `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/tax/InvalidFinancialExpenseRateException.java` — new
- `provider/src/main/java/com/digalco/erp/provider/domain/exception/InvalidProviderException.java` — new
- `provider/src/main/java/com/digalco/erp/provider/domain/exception/InvalidProviderTypeException.java` — new
- `provider/src/main/java/com/digalco/erp/provider/domain/exception/InvalidIsoStatusException.java` — new
- `provider/src/main/java/com/digalco/erp/provider/domain/valueobjects/ProviderType.java` — new
- `provider/src/main/java/com/digalco/erp/provider/domain/valueobjects/IsoStatus.java` — new
- `provider/src/main/java/com/digalco/erp/provider/domain/valueobjects/ProviderAddress.java` — new
- `provider/src/main/java/com/digalco/erp/provider/domain/valueobjects/ProviderContact.java` — new
- `provider/src/main/java/com/digalco/erp/provider/domain/valueobjects/ProviderCommercial.java` — new
- `provider/src/main/java/com/digalco/erp/provider/domain/valueobjects/ProviderIdentification.java` — new
- `provider/src/main/java/com/digalco/erp/provider/domain/valueobjects/ProviderPaymentMethod.java` — new
- `provider/src/main/java/com/digalco/erp/provider/domain/entities/Provider.java` — new
