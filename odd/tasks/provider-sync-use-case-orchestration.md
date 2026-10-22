---
id: provider-sync-use-case-orchestration
module: provider
title: "Mover la orquestación al caso de uso SyncProvider y adelgazar el gateway"
status: draft
updated: 2026-10-14
rf: RF-5
---

# Feature: provider-sync-use-case-orchestration

## Objective

Apply the customer architecture (post-ADR-013) to the provider module:

Move business orchestration out of `WingestProviderGateway.sync(...)` and
into `SyncProviderUseCaseImpl`, with ERP-specific concerns hidden behind
ports. Result: `WingestProviderGateway` becomes a thin persistence
adapter with one responsibility (JPA save + reload + map to domain).
The use case becomes the orchestrator of validation, lookup, error
mapping, and persist.

This is the architectural answer for the provider module. RF-5 (Provider
Synchronization) becomes reachable from a `POST /api/providers/sync`
endpoint with the same governance Datom already gets from
`POST /api/customers/sync`.

## Context

The `provider/` module currently has:
- A complete domain skeleton (Provider + 5 VOs + 2 enums + `FinancialExpenseRate`
  in `shared/`).
- Full Wingest infrastructure (6 entities + 11 mapping helpers + gateway
  + JPA repository + inline validators).
- **No application layer** (no DTOs, no ports, no use case).
- **No HTTP controller / configuration class**.
- The gateway still orchestrates everything inline (CIF validator +
  payment-days validator + payment-method lookup + postal-code lookup +
  error mapping + persist + reload), unlike `customer/` post-ADR-013.

The user requested the next step: use case to sync a provider +
controller, following the same pattern as customer. **Pattern means the
full ADR-013-style orchestration**, not a thin wrapper that delegates to
the still-fat gateway.

## Scope

**In (6 commits, each independently green):**

1. **`feat(provider):`** add `ProviderDto` + 5 sub-DTOs (Identification,
   Commercial, Address, Contact, PaymentMethod) + `ProviderSchemaDescriptions`
   + their unit tests. Pure additive — no callers yet.
2. **`feat(provider):`** add `ErrorSincronizacion` sealed interface +
   `ProviderDtoMapper` (DTO ↔ Domain) + `SyncErrorMapper` (PostalCode /
   PaymentMethod errors → `ErrorSincronizacion`) + their tests. Pure
   additive — no callers yet.
3. **`feat(provider):`** add `CifValidatorPort` + `PaymentDaysValidatorPort`
   + `ValidationError` + `TechnicalError` interfaces; lift the existing
   inline `WingestProviderCifValidator` + `WingestProviderPaymentDaysValidator`
   to implement the ports (no behaviour change yet — adapters are unused).
4. **`refactor(provider):`** slim `ErpProviderGateway.sync(...)` signature
   to `Result<Provider, TechnicalError>(Provider provider, String forpagCode, PostalCodeProjection postalProjection)`;
   remove the validation + lookup + error mapping from
   `WingestProviderGateway.sync(...)`; persist-only. Update the
   existing IT and unit tests so they cover persistence only; the
   orchestrator scenarios migrate to the use case (next commit).
5. **`feat(provider):`** add `SyncProviderUseCase` interface +
   `SyncProviderUseCaseImpl` + comprehensive unit tests (mirror of
   `SyncCustomerUseCaseImplTest` — happy path, DomainException, Cif
   length, PaymentDays length, PM lookup errors, PostalCode lookup
   errors, persistence failure).
6. **`feat(provider):`** add `ProviderController` (full Swagger
   annotations) + `ProviderConfiguration` (`@ConditionalOnBean(ErpProviderGateway.class)`)
   + `ProviderTestApplication` + `ProviderControllerSyncTest` +
   `ProviderControllerSecurityTest` + `SwaggerSecurityTest` +
   `ProviderConfigurationGateTest`; add `erp.provider.adapter: wingest`
   to `app/src/main/resources/application.yml`; write
   `ADR-014-provider-sync-use-case-orchestration.md`.

**Out (deferred — follow-up features):**
- Sqlpyme adapters (no second ERP today — YAGNI).
- Promotion of `CustomerAddressDto` / `ProviderAddressDto` to a shared
  `AddressDto` (DRY opportunity; defer until a third consumer appears).
- Payment-days VO change (commits 4–5 lift the validator; the VO shape
  is preserved).

## Decisions (mirror of ADR-013 Q1–Q4, applied to provider)

| # | Question | Decision |
|---|----------|----------|
| Q1 | Where does `@Transactional` live? | **(A)** Stays in `gateway.save`. Lookups are idempotent read-only and self-transactional; the write is the only call that needs the JPA flush point. |
| Q2 | What does `gateway.save` return? | **`Result<Provider, TechnicalError>`** — the gateway is a persistence adapter, not aware of `ErrorSincronizacion`. The use case wraps in `ErrorSincronizacion.TechnicalError` for the response. |
| Q3 | Where does DTO mapping happen? | **Use case** — gateway returns `Provider` (domain), use case applies `ProviderDtoMapper.toDto`. The DTO is the HTTP-cable shape, not the storage shape. |
| Q4 | `billingAddress == null` → postal lookup skipped? | Always call the lookup when `provider.billingAddress() != null`; pass `null` projection to gateway otherwise. (Same as ADR-013 Q4.) |

## Design

### Validator ports (new — `application/ports/`)

```java
public interface CifValidatorPort {
    Optional<ValidationError> validate(Provider provider);
}

public interface PaymentDaysValidatorPort {
    Optional<ValidationError> validate(Provider provider);
}
```

Sealed input type, contract that returns either an error or "proceed".
The existing `WingestProviderCifValidator` + `WingestProviderPaymentDaysValidator`
move from `infrastructure/.../gateway/` to `infrastructure/.../adapter/`
and gain `@Component` + `@ConditionalOnProperty(name = "erp.provider.adapter", havingValue = "wingest")`.

### New technical-error type (small addition)

`TechnicalError` sealed interface lives in `application/ports/`, carrier
for the persistence failure. One record:
`record PersistenceFailure(String message) implements TechnicalError`.
Decouples the gateway from `ErrorSincronizacion`.

### Slimmed gateway signature

```java
public interface ErpProviderGateway {
    Optional<Provider> findByCode(Code code);
    Result<Provider, TechnicalError> save(
            Provider provider,
            String forpagCode,
            PostalCodeProjection postalProjection);
}
```

`save` now receives the resolved dependencies. The gateway no longer
knows about: `ErrorSincronizacion`, `LocatePaymentMethodUseCase`,
`LocatePostalCodeUseCase`, `SyncErrorMapper`, the sealed error
hierarchies, or the CIF / payment-days validation rules.

### New use case

```java
@Component
public class SyncProviderUseCaseImpl implements SyncProviderUseCase {

    private final ErpProviderGateway gateway;
    private final CifValidatorPort cifValidator;
    private final PaymentDaysValidatorPort paymentDaysValidator;
    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase;
    private final LocatePostalCodeUseCase locatePostalCodeUseCase;

    @Override
    public Result<ProviderDto, ErrorSincronizacion> execute(ProviderDto dto) {
        // 1. DTO → Domain (catch DomainException → ValidationError)
        // 2. ERP-specific preflight: cifValidator then paymentDaysValidator
        // 3. FORPAG lookup → forpagCode (PaymentMethodError → ErrorSincronizacion via SyncErrorMapper)
        // 4. Postal lookup if billingAddress != null (PostalCodeError → ErrorSincronizacion)
        // 5. gateway.save(provider, forpagCode, postalProjection) (TechnicalError → ErrorSincronizacion.TechnicalError)
        // 6. Domain → DTO
    }
}
```

## Provider-specific differences (vs customer's mirror)

1. **`FinancialExpenseRate` instead of `WithholdingRate`** in
   `ProviderIdentificationDto`. The VO lives in `shared/.../tax/`. The
   DTO field carries `@Digits(integer=3, fraction=2)` like the customer
   counterpart. `@Schema(description = "Porcentaje de gastos financieros
   del proveedor (0.00 a 100.00, 2 decimales)")`.

2. **No `Activity`, no `GroupCode`** in `ProviderIdentificationDto` —
   those customer VOs are explicitly excluded. Provider identification
   DTO has 11 fields (vs 13 for customer).

3. **`ProviderType` + `IsoStatus`** in `ProviderCommercialDto` instead of
   `BillingType` + `String customerType` + `BigDecimal creditRisk`. The
   two enums replace the typed-String / free-BigDecimal pair;
   `agent`, `transportType`, `shippingService`, `currency` remain.

4. **`CountryDto` for identification country** uses the shared DTO from
   `shared/application/dto/CountryDto`.

5. **CIF cap unchanged** at `Wingest` `varchar(20)`; the existing
   `WingestProviderCifValidator` enforces this and the port lift does
   NOT change the cap or the message template.

6. **PaymentDays cap unchanged** at `Wingest` ≤ 2; same comment.

## Commit breakdown

```
feat(provider): add ProviderDto + 5 sub-DTOs + SchemaDescriptions + tests
feat(provider): add ErrorSincronizacion + ProviderDtoMapper + SyncErrorMapper + tests
feat(provider): add CifValidatorPort + PaymentDaysValidatorPort + ValidationError + TechnicalError
refactor(provider): move sync orchestration from gateway to use case (ADR-014)
feat(provider): add SyncProviderUseCase + Impl + comprehensive tests
feat(provider): add ProviderController + Configuration + Wire + ADR-014
```

Commits 1–3 are additive (no callers yet). Commit 4 is the
behaviour-preserving refactor. Commits 5–6 are new wiring (use case +
controller).

## Behaviour preservation checklist

The architectural change MUST keep every existing scenario green.

| Existing scenario | Now exercised by |
|---|---|
| `WingestProviderGatewayIT` persistence scenarios | Gateway IT (persistence-only after commit 4) |
| `WingestProviderGatewayTest` orchestration scenarios | **NEW** use-case unit tests (commit 5) |
| `WingestProviderCifValidatorTest` / `WingestProviderPaymentDaysValidatorTest` | Adapter tests (move with the impl in commit 3) |

## Acceptance

```bash
export JAVA_HOME=/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"

# After each commit:
./mvnw -pl shared install -DskipTests -q   # refresh shared JAR if commit touched shared/
./mvnw -pl provider -am compile
./mvnw -pl provider -am test                                            # unit only

# After commit 6 (the last one):
./mvnw -pl provider,customer,shared test -q
./mvnw -pl provider failsafe:integration-test -DskipTests=true          # IT only

# Architecture invariants:
grep -rn '@Autowired' provider/src/main/java                                          # empty
grep -rn 'org.springframework\|jakarta.persistence' \
    provider/src/main/java/com/digalco/erp/provider/application/                      # empty
grep -rn 'LocatePaymentMethodUseCase\|LocatePostalCodeUseCase' \
    provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/   # empty
grep -rn 'ErrorSincronizacion' \
    provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/        # empty
```

## Skill resolution

| Skill loaded | Used for |
|---|---|
| `clean-architecture` | layer split (DTO in `application/dto/`, use case in `application/usecase/`, ports in `application/ports/`, controller in `infrastructure/http/controller/`, config in `infrastructure/config/`); ports / adapters (the new `CifValidatorPort` / `PaymentDaysValidatorPort` ports are in `application/ports/`; `Wingest*Validator` adapters are in `infrastructure/erp/wingest/adapter/`, selected by `@ConditionalOnProperty`) |
| `tdd-strict` | red → green → refactor per file; behaviour-shaped test names; mocks only for external deps (none expected in commits 1–3); unit-vs-IT split |
| `swagger-contracts` | every controller / DTO field carries `@Tag` / `@Operation` / `@ApiResponses` / `@Schema(description=...)` |
| `erp-gateway-naming` | port `ErpProviderGateway`, adapter `WingestProviderGateway`, selector `erp.provider.adapter` (no `external` segment per ADR-008 §2.2) |
| `truncation-policy` | CIF is round-trip; cap constant lives in `ProviderColumnResolvers.CIF_MAX` (already there); the validator's check stays where it is. No churn. |
| `vo-construction` | `Provider` aggregate two-path: empty compact constructor + `Provider.create(...)` factory; mapper uses the bypass (`new Provider(...)`) for read; DTO mapper uses `Provider.create(...)` for write |
| `jpa-repository-conventions` | `WingestProviderJpaRepository.save(entity)` is UPSERT (ADR-012); no `@Version`, no `@Lock`; reload-after-save pattern preserved. No churn. |

## Risks

| # | Risk | Mitigation |
|---|------|-----------|
| R1 | `WingestProviderGatewayTest` scenarios break after commit 4 | The orchestrator scenarios migrate to use-case tests (commit 5). The IT keeps persistence-only checks. Commit 4 is a behaviour-preserving refactor with the existing test suite catching any drift. |
| R2 | `ErpProviderGateway.sync(...)` signature change breaks callers | Existing caller is only `WingestProviderGateway` itself; no other module imports `ErpProviderGateway`. Build will fail loudly if a call site is missed. |
| R3 | `Provider` aggregate test breaks if the mapper uses bypass constructor incorrectly | `Provider.create(...)` enforces non-null on Identification/Commercial/PaymentMethod/RegistrationDate; the mapper uses bypass for read (no legacy data exists yet — fresh sync only). Tests assert the constructor shape. |
| R4 | `FinancialExpenseRate` import path slips from `shared/.../tax/` | Static check: the import path matches `shared.domain.valueobjects.tax.FinancialExpenseRate`. The DTO is the only place to verify. |
| R5 | TDD discipline skipped on commit 4 (refactor) | The refactor is behaviour-preserving but test-first still applies: write the new orchestrator test FIRST (in commit 5), run the gateway's existing tests, refactor gateway until they pass via the new orchestrator. Commit 4 only edits the gateway + slim signature — no new tests in commit 4 itself. |
| R6 | Swagger annotations drift from customer | The `@Operation(summary)` for `ProviderController.sync` mirrors the customer's "Sincronizar cliente" → "Sincronizar proveedor". The `@ApiResponses(...)` list the same 6 codes (200, 400, 401, 404, 422, 503). |
| R7 | `application.yml` change requires `app/` rebuild | After adding `erp.provider.adapter: wingest`, run `./mvnw -pl app install -DskipTests` so any sibling JAR refreshes. |

## Out of band (NOT in this task)

- Sqlpyme adapters (no second ERP — YAGNI).
- ADR for the `TechnicalError` sealed interface as a cross-module
  abstraction (deferred — `customer/` has its own copy; mirror for now,
  consolidate when a third module ships a sync use case).
- `ProviderAddressDto` ↔ `CustomerAddressDto` → shared `AddressDto`
  promotion (DRY; defer).
- Modifying `WingestProviderGatewayIT` body beyond the persistence slim.

## Next step

Execute Commit 1 (ProviderDto + 5 sub-DTOs + ProviderSchemaDescriptions +
tests) as the additive first step. No callers yet (commit 4 wires
them); no compile risk beyond the dto package itself.

## Relevant files (target by commit)

**Commit 1 — DTOs:**
- `provider/src/main/java/com/digalco/erp/provider/application/dto/ProviderIdentificationDto.java`
- `provider/src/main/java/com/digalco/erp/provider/application/dto/ProviderCommercialDto.java`
- `provider/src/main/java/com/digalco/erp/provider/application/dto/ProviderPaymentMethodDto.java`
- `provider/src/main/java/com/digalco/erp/provider/application/dto/ProviderAddressDto.java`
- `provider/src/main/java/com/digalco/erp/provider/application/dto/ProviderContactDto.java`
- `provider/src/main/java/com/digalco/erp/provider/application/dto/ProviderDto.java`
- `provider/src/main/java/com/digalco/erp/provider/application/dto/ProviderSchemaDescriptions.java`
- `provider/src/test/java/com/digalco/erp/provider/application/dto/ProviderIdentificationDtoTest.java`
- `provider/src/test/java/com/digalco/erp/provider/application/dto/ProviderCommercialDtoTest.java`
- `provider/src/test/java/com/digalco/erp/provider/application/dto/ProviderPaymentMethodDtoTest.java`
- `provider/src/test/java/com/digalco/erp/provider/application/dto/ProviderAddressDtoTest.java`
- `provider/src/test/java/com/digalco/erp/provider/application/dto/ProviderContactDtoTest.java`
- `provider/src/test/java/com/digalco/erp/provider/application/dto/ProviderDtoTest.java`
- (No test for `ProviderSchemaDescriptions` — constants holder.)

**Commit 2 — Error type + Mapper:**
- `provider/src/main/java/com/digalco/erp/provider/application/usecase/ErrorSincronizacion.java`
- `provider/src/main/java/com/digalco/erp/provider/application/ports/ValidationError.java`
- `provider/src/main/java/com/digalco/erp/provider/application/mapper/ProviderDtoMapper.java`
- `provider/src/main/java/com/digalco/erp/provider/application/mapper/SyncErrorMapper.java`
- `provider/src/test/java/.../application/mapper/ProviderDtoMapperTest.java`
- `provider/src/test/java/.../application/mapper/SyncErrorMapperTest.java`

> Note: `ValidationError` lives in commit 2 (not commit 3) because `SyncErrorMapper.fromValidationError(error)` needs it to compile. Mirrored from `customer/.../ports/ValidationError.java`.

**Commit 3 — Validator ports + TechnicalError + validator move:**
- `provider/src/main/java/com/digalco/erp/provider/application/ports/CifValidatorPort.java`
- `provider/src/main/java/com/digalco/erp/provider/application/ports/PaymentDaysValidatorPort.java`
- `provider/src/main/java/com/digalco/erp/provider/application/ports/TechnicalError.java`
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/adapter/WingestProviderCifValidator.java` (moved from `gateway/`, now `@Component` implementing `CifValidatorPort`)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/adapter/WingestProviderPaymentDaysValidator.java` (moved from `gateway/`, now `@Component` implementing `PaymentDaysValidatorPort`)

**Commit 4 — Slim gateway:**
- `provider/src/main/java/com/digalco/erp/provider/application/ports/ErpProviderGateway.java` (signature slim)
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderGateway.java` (delete orchestration, keep persist + reload + map)
- `provider/src/test/java/.../infrastructure/erp/wingest/gateway/WingestProviderGatewayTest.java` (delete orchestrator scenarios; persist-only remain)
- `provider/src/test/java/.../infrastructure/erp/wingest/gateway/WingestProviderGatewayIT.java` (persist-only)

**Commit 5 — Use case:**
- `provider/src/main/java/com/digalco/erp/provider/application/usecase/SyncProviderUseCase.java`
- `provider/src/main/java/com/digalco/erp/provider/application/usecase/SyncProviderUseCaseImpl.java`
- `provider/src/test/java/.../application/usecase/SyncProviderUseCaseImplTest.java` (mirror of `SyncCustomerUseCaseImplTest`)

**Commit 6 — Controller + Wire + ADR:**
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/http/controller/ProviderController.java`
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/config/ProviderConfiguration.java`
- `provider/src/test/java/.../infrastructure/http/controller/ProviderTestApplication.java`
- `provider/src/test/java/.../infrastructure/http/controller/ProviderControllerSyncTest.java`
- `provider/src/test/java/.../infrastructure/http/controller/ProviderControllerSecurityTest.java`
- `provider/src/test/java/.../infrastructure/http/controller/SwaggerSecurityTest.java`
- `provider/src/test/java/.../infrastructure/config/ProviderConfigurationGateTest.java`
- `app/src/main/resources/application.yml` (add `erp.provider.adapter: wingest`)
- `docs/architecture/adr/ADR-014-provider-sync-use-case-orchestration.md`
