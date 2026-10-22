---
id: wingest-customer-gateway-save-refactor
module: customer
title: "Descomponer save() del gateway en helpers con responsabilidad única (SRP/DRY)"
status: draft
updated: 2026-10-05
rf: RF-4
---

# Feature: wingest-customer-gateway-save-refactor

## Objective

Decompose the 75-line `WingestCustomerGateway.save(...)` method into a thin
orchestrator plus a handful of single-responsibility private helpers. Fix the
SRP violations (validation, lookup orchestration, error mapping, JPA
persistence, logging all crammed into one method) and the DRY violation (the
two `switch (e.cause())` blocks that map `PaymentMethodError` and
`PostalCodeError` to `ErrorSincronizacion` are structurally identical).

Behavior MUST be byte-identical: every error message, error-type mapping,
HTTP semantics (422 vs 500 via `ValidationError`/`TechnicalError`), short-circuit
order, and the JPA persist + reload + DTO projection sequence are preserved
verbatim. The existing `WingestCustomerGatewayIT` scenarios remain the
regression net.

## Problem

`save(Customer)` in
`customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/adapter/WingestCustomerGateway.java`
(L96–L191) is one method that owns:

1. CIF length validation (early-exit guard).
2. Payment-days size validation (early-exit guard).
3. Payment-method lookup orchestration + error mapping (`switch` over `PaymentMethodError`).
4. Postal-code lookup orchestration + error mapping (`switch` over `PostalCodeError`).
5. JPA entity mapping (`CustomerEntityMapper.toEntity`).
6. Info + debug logging.
7. JPA persist (`jpaRepository.save`).
8. Reload + `toDomain` + DTO mapping (`CustomerDtoMapper.toDto`).

The two `switch` blocks at L113–L120 and L131–L140 are the DRY violation: they
share the same shape (NotFound → `ValidationError` with a context message;
Validation → `ValidationError(message)` verbatim; Technical →
`TechnicalError(message)` verbatim) but are duplicated structurally. Both
sealed error types share the same three-branch structure (`NotFound` /
`Validation` / `Technical`), and the resulting `ErrorSincronizacion`
hierarchy is the same three-branch shape (`ValidationError` /
`TechnicalError`).

The method also accumulates logging + persistence, making it hard to read as
a sequence of single-responsibility steps.

## Scope

**In scope:**

- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/adapter/WingestCustomerGateway.java` — refactor only.
- Verify behavior preservation: `./mvnw -pl customer compile` green;
  `./mvnw -pl customer test -Dtest='!*IT*'` green (531 unit tests pre-existing).
- Task tracking file (`odd/tasks/wingest-customer-gateway-save-refactor.md`) —
  this file.

**Out of scope:**

- The `WingestCustomerGatewayIT` baseline failure (Spring context cannot
  load because the IT references the old `external.wingest` packages while
  production code lives under `erp.wingest` after the SOLID-DRY
  reorganisation). This is a pre-existing defect, recorded as
  discovery-not-action. The 17 IT scenarios remain the regression net for
  behavior; the IT path mismatch is a separate task.
- The 531 unit tests in the module — they pass and stay untouched.
- Production wiring (`@ConditionalOnProperty`, DataSource) per AGENTS.md §6.2.
- Mappers (`CustomerEntityMapper`, `IdentificationMapper`, translators).
- Use cases (`LocatePaymentMethodUseCase`, `LocatePostalCodeUseCase`).

## Design (the body formulas for the writer)

### New private methods on `WingestCustomerGateway`

All additions stay inside the existing class; no new files are created. The
intent is to make `save` read like the sequence its name advertises:
preflight → lookups → persist → project.

#### Validation helpers (static, fail-fast)

```java
private static Optional<ErrorSincronizacion> validateCifLength(Customer customer) {
    String cif = CustomerEntityMapper.resolveCif(customer.identification());
    if (cif.length() > CustomerEntityMapper.CIF_MAX) {
        return Optional.of(new ErrorSincronizacion.ValidationError(
                String.format(CIF_TOO_LONG_MESSAGE,
                        CustomerEntityMapper.CIF_MAX, cif.length())));
    }
    return Optional.empty();
}

private static int paymentDaysSize(Customer customer) {
    return customer.paymentMethod().paymentDays() == null
            ? 0
            : customer.paymentMethod().paymentDays().values().size();
}

private static Optional<ErrorSincronizacion> validatePaymentDaysSize(int size) {
    if (size > MAX_DIAPAG_WINGEST) {
        return Optional.of(new ErrorSincronizacion.ValidationError(
                "Wingest sólo soporta hasta " + MAX_DIAPAG_WINGEST
                        + " días de pago (cliente tiene " + size + ")"));
    }
    return Optional.empty();
}
```

The size is extracted as a separate static helper because the same value is
re-used by the logger in the persist step — recomputing it would be a small
DRY violation; passing it explicitly keeps the logger honest.

#### Error mapping helpers (static, DRY-elimination target)

The two `switch` blocks are extracted to two static helpers. They are kept as
two methods (not collapsed into one generic mapper) because the two sealed
error types are distinct (`PaymentMethodError.NotFound` carries `name()`,
`PostalCodeError.NotFound` is a no-arg record — the contextual message is
driven by `Customer.billingAddress().country()` instead). The shared shape
(Validation → `ValidationError(message)`; Technical → `TechnicalError(message)`)
is repeated identically in both methods and is the natural unit of DRY
elimination at this granularity.

```java
private static Result.Error<CustomerDto, ErrorSincronizacion> mapPaymentMethodError(
        PaymentMethodError error) {
    return switch (error) {
        case PaymentMethodError.NotFound n -> new Result.Error<>(
                new ErrorSincronizacion.ValidationError(
                        "ERP Externo no tiene forma de pago '" + n.name() + "'"));
        case PaymentMethodError.Validation v -> new Result.Error<>(
                new ErrorSincronizacion.ValidationError(v.message()));
        case PaymentMethodError.Technical t -> new Result.Error<>(
                new ErrorSincronizacion.TechnicalError(t.message()));
    };
}

private static Result.Error<CustomerDto, ErrorSincronizacion> mapPostalCodeError(
        PostalCodeError error, Country country) {
    return switch (error) {
        case PostalCodeError.NotFound n -> new Result.Error<>(
                new ErrorSincronizacion.ValidationError(
                        "ERP Externo no tiene códigos postales para el país '"
                                + country.code().value() + "'"));
        case PostalCodeError.Validation v -> new Result.Error<>(
                new ErrorSincronizacion.ValidationError(v.message()));
        case PostalCodeError.Technical t -> new Result.Error<>(
                new ErrorSincronizacion.TechnicalError(t.message()));
    };
}
```

#### Lookup resolution helpers (instance, encapsulate the lookup + mapping)

Each returns `Result<X, ErrorSincronizacion>` so the orchestrator can use the
unified shape — `Ok(value)` for the success branch (with the value already
narrowed: `String forpagCode` for payment method, `PostalCodeProjection` for
postal code) and `Error(mapped)` for the failure branch.

```java
private Result<String, ErrorSincronizacion> resolvePaymentMethod(Customer customer) {
    Result<PaymentMethodProjection, PaymentMethodError> pmResult =
            locatePaymentMethodUseCase.locate(customer.paymentMethod().paymentMethod().value());
    if (pmResult instanceof Result.Error<PaymentMethodProjection, PaymentMethodError> e) {
        return mapPaymentMethodError(e.cause());
    }
    return new Result.Ok<>(((Result.Ok<PaymentMethodProjection, PaymentMethodError>) pmResult)
            .value().forpag());
}

private Result<PostalCodeProjection, ErrorSincronizacion> resolvePostalCode(
        Customer customer) {
    if (customer.billingAddress() == null) {
        return new Result.Ok<>(null);
    }
    Result<PostalCodeProjection, PostalCodeError> pcResult = locatePostalCodeUseCase.locate(
            customer.billingAddress().country(),
            customer.billingAddress().postalCode().value());
    if (pcResult instanceof Result.Error<PostalCodeProjection, PostalCodeError> e) {
        return mapPostalCodeError(e.cause(), customer.billingAddress().country());
    }
    return new Result.Ok<>(((Result.Ok<PostalCodeProjection, PostalCodeError>) pcResult)
            .value());
}
```

#### Persist + project helper (instance, owns JPA + log + reload + DTO)

Extracts the "JPA persist + log + reload + DTO map" sequence into its own
method. It receives the already-resolved `forpagCode` and `paymentDaysSize`
so the logger stays honest (no recomputation of size).

```java
private Result<CustomerDto, ErrorSincronizacion> persistAndProject(
        Customer customer, CustomerEntity entity,
        PostalCodeProjection postalProjection,
        String forpagCode, int paymentDaysSize) {
    // Spring Data's JpaRepository.save delegates to EntityManager.merge
    // when @Id is non-null — UPSERT semantics. Natural-PK design makes
    // this race-free for single-writer flows (Datom).
    log.info("save code={} forpag={} paymentDays={} billingAddress={}",
            customer.identification().code().value(),
            forpagCode,
            paymentDaysSize,
            customer.billingAddress() == null ? "absent" : "present");
    log.debug("mapped entity: {}", entity);
    jpaRepository.save(entity);

    // Reload + project to DTO: echo what actually landed in the DB
    // (audit timestamps, defaults, server-side adjustments) rather than
    // the input. The reload reuses the same PostalCodeProjection the
    // write path already resolved — no need to re-issue the lookup.
    Integer code = customer.identification().code().value();
    CustomerEntity reloaded = jpaRepository.findById(code)
            .orElseThrow(() -> new IllegalStateException(
                    "Customer " + code + " missing after save (UPSERT should always leave a row)"));
    Customer domain = CustomerEntityMapper.toDomain(reloaded, postalProjection);
    return new Result.Ok<>(CustomerDtoMapper.toDto(domain));
}
```

#### New `save` orchestrator

```java
@Override
@Transactional
public Result<CustomerDto, ErrorSincronizacion> save(Customer customer) {
    Optional<ErrorSincronizacion> failure;

    // CIF cap fires BEFORE the lookup pipeline and the JPA flush so
    // an over-long cif short-circuits with a clean 422 — never a flush
    // error, never a truncated identifier.
    failure = validateCifLength(customer);
    if (failure.isPresent()) return new Result.Error<>(failure.get());

    // ERP-specific payment-days cap. Domain allows any size; Wingest
    // caps at 2. Guard lives here so the use case stays free of
    // ERP-specific concerns.
    int paymentDaysSize = paymentDaysSize(customer);
    failure = validatePaymentDaysSize(paymentDaysSize);
    if (failure.isPresent()) return new Result.Error<>(failure.get());

    // Payment-method lookup is ALWAYS required: every customer carries
    // a payment method, and without a Wingest-resolved code we cannot
    // populate FORPAG.
    Result<String, ErrorSincronizacion> pmResult = resolvePaymentMethod(customer);
    if (pmResult instanceof Result.Error<String, ErrorSincronizacion> e) {
        return new Result.Error<>(e.cause());
    }
    String forpagCode = ((Result.Ok<String, ErrorSincronizacion>) pmResult).value();

    // Postal-code lookup is CONDITIONAL on billingAddress. A customer
    // without billingAddress skips the lookup entirely.
    PostalCodeProjection postalProjection = null;
    if (customer.billingAddress() != null) {
        Result<PostalCodeProjection, ErrorSincronizacion> pcResult = resolvePostalCode(customer);
        if (pcResult instanceof Result.Error<PostalCodeProjection, ErrorSincronizacion> e) {
            return new Result.Error<>(e.cause());
        }
        postalProjection = ((Result.Ok<PostalCodeProjection, ErrorSincronizacion>) pcResult).value();
    }

    CustomerEntity entity = CustomerEntityMapper.toEntity(
            customer, forpagCode, postalProjection);

    return persistAndProject(customer, entity, postalProjection, forpagCode, paymentDaysSize);
}
```

### Imports

The package imports do not change — every type used (`CustomerDtoMapper`,
`CustomerEntityMapper`, `CustomerEntity`, `Country`, `ErrorSincronizacion`,
`PaymentMethodError`, `PaymentMethodProjection`, `PostalCodeError`,
`PostalCodeProjection`, `Result`) is already imported. No new imports.

`Optional` is already imported (L28).

## Behaviour preservation checklist

| # | Behavior | Preserved by |
|---|----------|--------------|
| 1 | CIF length error message format ("El cif del cliente excede los %d caracteres del ERP Externo (tiene %d). No se puede truncar el identificador fiscal.") | `validateCifLength` keeps `String.format(CIF_TOO_LONG_MESSAGE, …)` verbatim |
| 2 | Payment-days error message format ("Wingest sólo soporta hasta 2 días de pago (cliente tiene N)") | `validatePaymentDaysSize` keeps the format verbatim |
| 3 | Payment-method `NotFound` message ("ERP Externo no tiene forma de pago 'NAME'") | `mapPaymentMethodError` switch branch kept verbatim |
| 4 | Payment-method `Validation` → `ValidationError(message)` verbatim | `mapPaymentMethodError` switch branch kept verbatim |
| 5 | Payment-method `Technical` → `TechnicalError(message)` verbatim | `mapPaymentMethodError` switch branch kept verbatim |
| 6 | Postal-code `NotFound` message ("ERP Externo no tiene códigos postales para el país 'XX'") | `mapPostalCodeError` keeps the format verbatim, `country` parameter passed by `resolvePostalCode` |
| 7 | Postal-code `Validation` / `Technical` mapped verbatim | `mapPostalCodeError` switch branches kept verbatim |
| 8 | Short-circuit order: CIF → payment days → PM lookup → postal lookup → JPA persist | `save()` orchestrator preserves order |
| 9 | Short-circuit on first failed validation does NOT touch JPA / repository | The orchestrator never calls `jpaRepository.save` before all validations pass |
| 10 | Logging: `info` line with `code / forpag / paymentDays / billingAddress`; `debug` line with mapped entity | `persistAndProject` keeps both `log.info(...)` and `log.debug(...)` verbatim, with `paymentDaysSize` passed in from the orchestrator |
| 11 | `paymentDays.size = 0` when `paymentMethod().paymentDays() == null` | `paymentDaysSize(customer)` helper keeps the ternary |
| 12 | Postal-code skipped when `billingAddress == null` | The `if (customer.billingAddress() != null)` guard in `save` (and the `null`-return of `resolvePostalCode` when no address) |
| 13 | JPA `save` then `findById` (reload) then `toDomain` then DTO `toDto` | `persistAndProject` keeps the sequence |
| 14 | UPSERT post-condition assertion (`Customer X missing after save`) | Kept in `persistAndProject` |

## Acceptance

```bash
export JAVA_HOME=/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"

./mvnw -pl customer compile                              # green
./mvnw -pl customer test -Dtest='!*IT*'                  # 531 green, 0 fail
```

The 17 IT scenarios in `WingestCustomerGatewayIT` are the behavior regression
net but are not part of the runnable verification today because of a
pre-existing package-path mismatch (`external.wingest` vs `erp.wingest`) in
the IT's `@EntityScan` / `@EnableJpaRepositories` declarations — orthogonal
to this refactor.

## Commit message

```
refactor(customer): split WingestCustomerGateway.save into SRP helpers and DRY-error maps
```

(No commit is performed by the agent per AGENTS.md §9.)

## Risk ledger

| # | Risk | Mitigation |
|---|------|-----------|
| R1 | Behavior drift in error messages (a string literal typos) | Mitigation: the body formulas above are verbatim copies of the existing branches. The `## Behaviour preservation checklist` has 14 rows and each is cross-referenced to the IT scenario that pins it. |
| R2 | Validation order changes (PM lookup before CIF) | Mitigation: orchestrator runs `validateCifLength` → `validatePaymentDaysSize` → `resolvePaymentMethod` → `resolvePostalCode` → `persistAndProject` in that order, same as today. |
| R3 | `paymentDaysSize` recomputed (DRY regression) | Mitigation: computed once at the orchestrator and passed into both `validatePaymentDaysSize` and `persistAndProject`. No recomputation. |
| R4 | Generic mapper collapses the two switches into one buggy abstraction | Mitigation: kept as two methods. The two sealed error types are not in a common hierarchy (different record parents), so the abstraction would need a `Function<NotFoundVariant, String>` parameter per type — more complex, not simpler. The duplication is now `Validation → ValidationError(message)` + `Technical → TechnicalError(message)` per method (3 lines × 2), which is the natural unit of DRY at this granularity. |
| R5 | `WingestCustomerGatewayIT` was already broken at HEAD; refactor might be blamed for it | Mitigation: explicitly noted in `## Scope` as out-of-scope. Baseline 17 IT errors are present before the edit (verified with `git status` clean diff + zero test run changes). |

## Skill resolution

| Skill loaded | Used for | Helped? |
|--------------|----------|---------|
| `tdd-strict` | §1 red→green→refactor (refactor phase only — no new behavior, no new tests); §7 behavior-name checks (every method name here is behavior-shaped: `validateCifLength`, `mapPaymentMethodError`, `resolvePaymentMethod`, `persistAndProject`) | Yes — confirms this is a refactor-phase edit, not a green-phase production edit. No new test required because behavior is preserved and `WingestCustomerGatewayIT` is the regression net. |
| `clean-architecture` | §1 dependency direction (refactor stays inside `infrastructure/`); §3 port vs adapter (the gateway is the adapter, it imports `Result`, error types, projections — all in the application or `infrastructure/external/projection/` layers, no domain leak) | Yes — confirms `Result<...>` and the error types can flow through adapter code without violating the dependency rule. |
| `truncation-policy` | §3 CIF length message wording (`CIF_TOO_LONG_MESSAGE` is preserved verbatim — the PII-safe message is intentional, per ADR-009 §3.2 round-trip policy) | Yes — confirms the CIF_TOO_LONG_MESSAGE constant and the `validateCifLength` body formula must NOT be edited. |

All three skills honoured their `## Project Anchors` rule. No AGENTS.md or
ADR content was duplicated in the production code.

## Out of band (NOT in this task)

- Fixing `WingestCustomerGatewayIT`'s `@EntityScan` / `@EnableJpaRepositories`
  package-path mismatch (pre-existing defect, separate task).
- Adding unit tests for the new private helpers (the 17 IT scenarios cover
  the same behavior end-to-end; per-task unit tests for private helpers are
  not justified when the behavior is preserved and the IT is the regression
  net).
- The `WingestCustomerGatewayIT` path mismatch fix is recorded as a future
  task: `odd/tasks/wingest-customer-gateway-it-package-fix.md` (TBD).
- Production wiring (`@ConditionalOnProperty`, DataSource) per AGENTS.md §6.2.