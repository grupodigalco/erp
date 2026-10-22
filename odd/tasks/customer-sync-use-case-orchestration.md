---
id: customer-sync-use-case-orchestration
module: customer
title: "Mover la orquestación de negocio del gateway al caso de uso SyncCustomer"
status: draft
updated: 2026-10-06
rf: RF-4
---

# Feature: customer-sync-use-case-orchestration

## Objective

Move business orchestration out of `WingestCustomerGateway` and into
`SyncCustomerUseCaseImpl`, with ERP-specific concerns hidden behind ports.
Result: `WingestCustomerGateway` becomes a thin persistence adapter (~70
lines) with one responsibility (JPA save + reload + map to domain). The use
case becomes the orchestrator of validation, lookup, error mapping, and
persist.

This is the architectural answer to audit finding #6. The previous
commit (`d7e2691` — extract `WingestSyncErrorMapper`) was a tactical
stepping stone; it extracted one concern but left three more inside the
gateway. This plan finishes the architectural cleanup.

## Decisions (Q1–Q4, resolved with the user before any source write)

| # | Question | Decision |
|---|----------|----------|
| Q1 | Where does `@Transactional` live? | **(A)** Stays in `gateway.save`. Lookups are idempotent read-only and self-transactional; the write is the only call that needs the JPA flush point. |
| Q2 | What does `gateway.save` return? | **`Result<Customer, TechnicalError>`** — the gateway is a persistence adapter, not aware of `ErrorSincronizacion`. The use case wraps the technical error in `ErrorSincronizacion.TechnicalError` for the response. |
| Q3 | Where does DTO mapping happen? | **Use case** — gateway returns `Customer` (domain), use case applies `CustomerDtoMapper.toDto(domain)`. The DTO is the HTTP-cable shape, not the storage shape. |
| Q4 | Future ERP that does not need postal-code lookup | **Leave as is** — case `billingAddress != null` always calls the lookup. If a future ERP opts out, it returns `Optional.empty()` from the gateway impl and the cascade collapses naturally. YAGNI for now. |

## Design

### Validator ports (new — `application/ports/`)

```java
// CifValidatorPort.java
public interface CifValidatorPort {
    Optional<ErrorSincronizacion> validate(Customer customer);
}

// PaymentDaysValidatorPort.java
public interface PaymentDaysValidatorPort {
    Optional<ErrorSincronizacion> validate(Customer customer);
}
```

Sealed input type, contract that returns either an error or "proceed". The
implementations are ERP-specific.

### Wingest validator implementations (new — `infrastructure/erp/wingest/adapter/`)

```java
@Component
@ConditionalOnProperty(name = "erp.customer.adapter", havingValue = "wingest")
public class WingestCifValidator implements CifValidatorPort {
    @Override
    public Optional<ErrorSincronizacion> validate(Customer customer) {
        String cif = ColumnResolvers.resolveCif(customer.identification());
        if (cif.length() > ColumnResolvers.CIF_MAX) {
            return Optional.of(new ErrorSincronizacion.ValidationError(
                    String.format(CIF_TOO_LONG_MESSAGE,
                            ColumnResolvers.CIF_MAX, cif.length())));
        }
        return Optional.empty();
    }
}
```

`WingestPaymentDaysValidator` follows the same shape. Both selected by
`@ConditionalOnProperty(name = "erp.customer.adapter", havingValue = "wingest")`.

### Mapper relocation (`customer/application/mapper/SyncErrorMapper.java`)

`WingestSyncErrorMapper` (commit `d7e2691`) moves from
`customer/infrastructure/erp/wingest/mapper/error/` to
`customer/application/mapper/SyncErrorMapper.java`. Renamed because the
mapper's logic is vendor-agnostic (the messages say "ERP Externo", not
"Wingest"). After the move, the use case invokes it directly. The class
itself does not change (no tests need to be re-written; only the package
and the class name).

### Slimmed gateway signature

```java
// ErpCustomerGateway.java
public interface ErpCustomerGateway {
    Optional<Customer> findByCode(Code code);
    Result<Customer, TechnicalError> save(
            Customer customer,
            String forpagCode,
            PostalCodeProjection postalProjection);
}
```

`save` now receives the resolved dependencies. The gateway no longer
knows about: `ErrorSincronizacion`, `LocatePaymentMethodUseCase`,
`LocatePostalCodeUseCase`, `WingestSyncErrorMapper` /
`SyncErrorMapper`, the `PaymentMethodError`/`PostalCodeError` sealed
types, or the CIF/payment-days validation rules. It only knows about:
`Customer` (input domain shape), `String forpagCode` (already resolved
external key), `PostalCodeProjection postalProjection` (already resolved
external row), JPA persist, and JPA find-by-id.

### Slimmed gateway implementation

```java
@Component
@ConditionalOnProperty(name = "erp.customer.adapter", havingValue = "wingest")
public class WingestCustomerGateway implements ErpCustomerGateway {

    private final WingestCustomerJpaRepository jpaRepository;

    public WingestCustomerGateway(WingestCustomerJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Customer> findByCode(Code code) { ... }

    @Override
    @Transactional
    public Result<Customer, TechnicalError> save(
            Customer customer, String forpagCode, PostalCodeProjection postalProjection) {
        CustomerEntity entity = CustomerEntityMapper.toEntity(customer, forpagCode, postalProjection);
        jpaRepository.save(entity);
        Integer code = customer.identification().code().value();
        CustomerEntity reloaded = jpaRepository.findById(code)
                .orElseThrow(() -> new IllegalStateException(
                        "Customer " + code + " missing after save (UPSERT should always leave a row)"));
        Customer result = CustomerEntityMapper.toDomain(reloaded, postalProjection);
        return new Result.Ok<>(result);
    }
}
```

Estimated size: ~70 lines (was 175 — net −105 lines, **−60%**).

### New use case

```java
@Component
public class SyncCustomerUseCaseImpl implements SyncCustomerUseCase {

    private final ErpCustomerGateway gateway;
    private final CifValidatorPort cifValidator;
    private final PaymentDaysValidatorPort paymentDaysValidator;
    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase;
    private final LocatePostalCodeUseCase locatePostalCodeUseCase;

    public SyncCustomerUseCaseImpl(ErpCustomerGateway gateway,
                                  CifValidatorPort cifValidator,
                                  PaymentDaysValidatorPort paymentDaysValidator,
                                  LocatePaymentMethodUseCase locatePaymentMethodUseCase,
                                  LocatePostalCodeUseCase locatePostalCodeUseCase) {
        this.gateway = gateway;
        this.cifValidator = cifValidator;
        this.paymentDaysValidator = paymentDaysValidator;
        this.locatePaymentMethodUseCase = locatePaymentMethodUseCase;
        this.locatePostalCodeUseCase = locatePostalCodeUseCase;
    }

    @Override
    public Result<CustomerDto, ErrorSincronizacion> execute(CustomerDto dto) {
        // 1. DTO → Domain
        final Customer customer;
        try {
            customer = CustomerDtoMapper.toDomain(dto);
        } catch (DomainException ex) {
            return new Result.Error<>(new ErrorSincronizacion.ValidationError(ex.getMessage()));
        }

        // 2. ERP-specific preflight (CIF cap, payment-days cap)
        Optional<ErrorSincronizacion> failureOpt = cifValidator.validate(customer);
        if (failureOpt.isPresent()) return new Result.Error<>(failureOpt.get());

        failureOpt = paymentDaysValidator.validate(customer);
        if (failureOpt.isPresent()) return new Result.Error<>(failureOpt.get());

        // 3. FORPAG is mandatory — every customer carries a payment method
        Result<String, ErrorSincronizacion> pmResult = resolvePaymentMethod(customer);
        if (pmResult instanceof Result.Error<String, ErrorSincronizacion> e) {
            return new Result.Error<>(e.cause());
        }
        String forpagCode = ((Result.Ok<String, ErrorSincronizacion>) pmResult).value();

        // 4. Postal code lookup is conditional on billingAddress
        PostalCodeProjection postalProjection = null;
        if (customer.billingAddress() != null) {
            Result<PostalCodeProjection, ErrorSincronizacion> pcResult =
                    resolvePostalCode(customer);
            if (pcResult instanceof Result.Error<PostalCodeProjection, ErrorSincronizacion> e) {
                return new Result.Error<>(e.cause());
            }
            postalProjection = ((Result.Ok<PostalCodeProjection, ErrorSincronizacion>) pcResult).value();
        }

        // 5. Persist via the (now-thin) gateway — wrap any technical failure
        Result<Customer, TechnicalError> persistResult =
                gateway.save(customer, forpagCode, postalProjection);
        if (persistResult instanceof Result.Error<Customer, TechnicalError> e) {
            return new Result.Error<>(
                    new ErrorSincronizacion.TechnicalError(e.cause().message()));
        }
        Customer saved = ((Result.Ok<Customer, TechnicalError>) persistResult).value();

        // 6. Domain → DTO for the HTTP response
        return new Result.Ok<>(CustomerDtoMapper.toDto(saved));
    }

    private Result<String, ErrorSincronizacion> resolvePaymentMethod(Customer customer) {
        Result<PaymentMethodProjection, PaymentMethodError> pmResult =
                locatePaymentMethodUseCase.locate(
                        customer.paymentMethod().paymentMethod().value());
        if (pmResult instanceof Result.Error<PaymentMethodProjection, PaymentMethodError> e) {
            return new Result.Error<>(SyncErrorMapper.fromPaymentMethodError(e.cause()));
        }
        return new Result.Ok<>(
                ((Result.Ok<PaymentMethodProjection, PaymentMethodError>) pmResult).value().forpag());
    }

    private Result<PostalCodeProjection, ErrorSincronizacion> resolvePostalCode(Customer customer) {
        Result<PostalCodeProjection, PostalCodeError> pcResult = locatePostalCodeUseCase.locate(
                customer.billingAddress().country(),
                customer.billingAddress().postalCode().value());
        if (pcResult instanceof Result.Error<PostalCodeProjection, PostalCodeError> e) {
            return new Result.Error<>(
                    SyncErrorMapper.fromPostalCodeError(e.cause(), customer.billingAddress().country()));
        }
        return new Result.Ok<>(
                ((Result.Ok<PostalCodeProjection, PostalCodeError>) pcResult).value());
    }
}
```

The use case grows from 32 → ~110 lines. The growth is **all business
orchestration** (validation + lookup + error mapping + DTO conversion)
— all of which belongs in the application layer.

### A new technical-error type (small addition)

The gateway now returns `Result<Customer, TechnicalError>`. `TechnicalError`
is a new sealed type that lives in `customer/application/ports/` (or in
`shared/result/`) and carries only the technical failure message (no
domain context, no validation context). One record: `record
TechnicalError(String message) implements TechnicalError`.

This decouples the gateway from `ErrorSincronizacion` (which is the use
case's error model, not the gateway's).

## Scope

### In (4 commits, each independently green)

1. **feat(customer):** add `CifValidatorPort` + `PaymentDaysValidatorPort`
   interfaces (additive, no callers yet).
2. **feat(customer):** add `WingestCifValidator` +
   `WingestPaymentDaysValidator` + their unit tests (still no callers).
3. **refactor(customer):** relocate `WingestSyncErrorMapper` →
   `customer/application/mapper/SyncErrorMapper.java`. Move tests with it.
   Gateway imports the renamed class — same logic, different package +
   name.
4. **refactor(customer):** slim `WingestCustomerGateway`, enrich
   `SyncCustomerUseCaseImpl`, change `ErpCustomerGateway.save` signature,
   update `WingestCustomerGatewayIT`, add use-case orchestration unit
   tests, write `ADR-013-customer-sync-use-case-orchestration.md`.

### Out

- A `SqlpymeCifValidator` / `SqlpymePaymentDaysValidator` impl — YAGNI.
- A `WingestPostalCodeGateway` opt-out for a future ERP — Q4 left as is.
- Changes to `LocatePaymentMethodUseCase` / `LocatePostalCodeUseCase` —
  they live in `shared/` and are already at the right layer.
- Changes to `WingestSyncErrorMapperTest` body — only the package +
  class name change.
- Changes to `WingestCustomerGatewayIT` other than the slim — most
  scenarios move to use-case tests; the IT keeps persistence-only checks.

## Behaviour preservation checklist

The architectural change MUST keep every existing IT scenario green.
Specifically:

| IT scenario | Now exercised by |
|---|---|
| `persistence/saveInsertsNewCustomer` | Gateway IT (persistence-only) |
| `persistence/saveUpdatesExistingCustomer` | Gateway IT (persistence-only) |
| `persistence/findByCode*` | Gateway IT (persistence-only) |
| `error handling/rejectsMoreThanTwoPaymentDays` | **NEW** use-case unit test |
| `error handling/rejectsUnknownPaymentMethod` | **NEW** use-case unit test |
| `error handling/rejectsUnknownPostalCode` | **NEW** use-case unit test |
| `error handling/rejectsBlankPaymentMethodName` | **NEW** use-case unit test |
| `error handling/rejectsNullPostalCode` | **NEW** use-case unit test |
| `Cif length/rejects21CharEsCif` | **NEW** use-case unit test |
| `Cif length/rejects21CharComposedCif` | **NEW** use-case unit test |
| `Cif length/accepts20CharEsCif` | **NEW** use-case unit test (happy path) |
| `Cif length/errorMessageDoesNotEchoRawVat` | **NEW** use-case unit test |
| `lookup error translation/paymentMethod_lookupTechnical_returnsTechnicalError` | **NEW** use-case unit test |
| `lookup error translation/paymentMethod_lookupValidation_returnsValidationError` | **NEW** use-case unit test |
| `lookup error translation/postalCode_lookupValidation_returnsValidationError` | **NEW** use-case unit test |
| `lookup error translation/postalCode_lookupTechnical_returnsTechnicalError` | **NEW** use-case unit test |

After the migration: the IT is just persistence (~5 items); the use-case
unit tests cover the orchestration. Same behaviour, different layer.

## Acceptance

```bash
export JAVA_HOME=/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"

./mvnw -pl customer -am compile                                       # green
./mvnw -pl customer -am test                                          # green, 644 + N use-case tests
./mvnw -pl customer -am failsafe:integration-test -DskipTests=true    # green, 5 persistence-only IT scenarios
grep -rn 'WingestSyncErrorMapper' customer/src/main/java              # empty (relocated)
grep -rn 'ErrorSincronizacion' customer/src/main/java/com/digalco/erp/customer/infrastructure/  # empty (no infra code knows about it)
grep -rn 'LocatePaymentMethodUseCase\|LocatePostalCodeUseCase' customer/src/main/java/com/digalco/erp/customer/infrastructure/  # empty (no infra code knows about them)
```

## Commit messages

```
feat(customer): add CifValidatorPort and PaymentDaysValidatorPort interfaces
feat(customer): add WingestCifValidator and WingestPaymentDaysValidator (vendor-specific preflight)
refactor(customer): relocate SyncErrorMapper to application layer (vendor-agnostic)
refactor(customer): move sync orchestration from gateway to use case (ADR-013)
```

## Risk ledger

| # | Risk | Mitigation |
|---|------|-----------|
| R1 | Validator port never has a caller if Task 4 is skipped | Mitigation: Task 4 wires the use case to the validators; commit order ensures no orphan beans. The Spring context boot tests catch dangling wiring. |
| R2 | `@Transactional` placement breaks the UPSERT semantics | Mitigation: keeps `@Transactional` on `gateway.save` (decision Q1). Each lookup use case keeps its own read-only transaction; the write is the only one that needs the flush. |
| R3 | `TechnicalError` sealed type pollutes `ErrorSincronizacion` model | Mitigation: `TechnicalError` is a NEW type, scoped to `application/ports/` (or `shared/result/`). It does not extend or share permits with `ErrorSincronizacion`. The use case wraps it. |
| R4 | Behaviour drift in any of the 17 IT scenarios | Mitigation: same-line preservation checklist above + the same `WingestSyncErrorMapper` body (just relocated). |
| R5 | The IT loses coverage of orchestration when slimmed | Mitigation: explicit migration table above. Each orchestration scenario becomes a unit test of the use case. |
| R6 | `d7e2691` (yesterday's commit) becomes a half-step that needs amending | Mitigation: the mapper body does not change between `d7e2691` and the Task 3 relocation. Only the package and class name change. git history is clean (no force-rewrite). |

## Skill resolution

| Skill loaded | Used for | Helped? |
|--------------|----------|---------|
| `clean-architecture` | §1 dependency direction (validators live in `application/ports/`; implementations live in `infrastructure/`); §3 ports vs adapters (the new `CifValidatorPort`/`PaymentDaysValidatorPort` ports are in `application/ports/`, `Wingest*Validator` adapters are in `infrastructure/erp/wingest/adapter/`, selected by `@ConditionalOnProperty`); §5 reference-data projection pattern (already used for postal codes and payment methods). | Yes — drives the port/adapter placement and the `@ConditionalOnProperty` selection. |
| `tdd-strict` | §1 red→green→refactor for each of the 4 commits; §2 behavior-shaped test names; §3 happy + error branches per behavior; §4 mocks only for external dependencies (the use-case tests mock `ErpCustomerGateway` and the lookup use cases, never the SUT); §7 ordering (test-first within each task). | Yes — drives the test-first sequence for Tasks 2 and 4. |
| `erp-gateway-naming` | §3 `<Capability>` is the domain concept — the new ports are validators, not gateways. The class suffix `Validator` is appropriate (validators are domain-capability ports). The selectors `erp.customer.adapter = wingest` match the established convention. | Yes — confirms `WingestCifValidator` is the right suffix for the new adapter. |

## Out of band (NOT in this task)

- Sqlpyme adapters (no second ERP yet — YAGNI).
- ADR for the `TechnicalError` sealed interface (deferred to a follow-up if
  the pattern is reused for other modules; current scope keeps it local to
  `customer/application/ports/`).
- Validation refactor at the `CustomerDto` level (DTO carries `@Schema`
  constraints today; moving validation to the domain is a future ADR).
- Modifying `WingestCustomerGatewayIT` beyond the slim scope.

## Next step

Execute Task 1 (add the two port interfaces, additive) — no behaviour
change, 0 tests moved. Then Task 2 (impls + tests, still no callers). Then
Task 3 (relocate mapper, behaviour-preserving). Then Task 4 (the big
one — slim gateway + enrich use case + ADR + tests).

## Relevant files

NEW (Tasks 1–2):
- `customer/src/main/java/com/digalco/erp/customer/application/ports/CifValidatorPort.java`
- `customer/src/main/java/com/digalco/erp/customer/application/ports/PaymentDaysValidatorPort.java`
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/adapter/WingestCifValidator.java`
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/adapter/WingestPaymentDaysValidator.java`
- `customer/src/test/java/.../infrastructure/erp/wingest/adapter/WingestCifValidatorTest.java`
- `customer/src/test/java/.../infrastructure/erp/wingest/adapter/WingestPaymentDaysValidatorTest.java`

RELOCATED (Task 3):
- `customer/src/main/java/com/digalco/erp/customer/application/mapper/SyncErrorMapper.java` (was `WingestSyncErrorMapper`)
- `customer/src/test/java/.../application/mapper/SyncErrorMapperTest.java` (was `WingestSyncErrorMapperTest`)

EDITED (Task 4):
- `customer/src/main/java/com/digalco/erp/customer/application/ports/ErpCustomerGateway.java` (signature change)
- `customer/src/main/java/com/digalco/erp/customer/application/ports/TechnicalError.java` (NEW)
- `customer/src/main/java/com/digalco/erp/customer/application/usecase/SyncCustomerUseCaseImpl.java` (orchestration moves in)
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/adapter/WingestCustomerGateway.java` (slim down)
- `customer/src/test/java/.../infrastructure/erp/wingest/adapter/WingestCustomerGatewayIT.java` (persistence-only slim)
- `customer/src/test/java/.../application/usecase/SyncCustomerUseCaseImplTest.java` (rewrite — orchestration)
- `docs/architecture/adr/ADR-013-customer-sync-use-case-orchestration.md` (NEW)

PRE-EXISTING references (used elsewhere):
- `customer/src/main/java/com/digalco/erp/customer/application/ports/ErpCustomerGateway.java` (caller side)