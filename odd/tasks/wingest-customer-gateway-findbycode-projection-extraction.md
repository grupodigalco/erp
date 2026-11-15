---
id: wingest-customer-gateway-findbycode-projection-extraction
module: customer
title: "Extraer la resolución de projection a PostalCodeProjectionResolver (SRP) — superado por ADR-051"
status: closed
updated: 2026-11-15
rf: RF-4
---

# Feature: wingest-customer-gateway-findbycode-projection-extraction

> **CERRADO 2026-11-15 — SUPERADO POR ADR-051.** Este documento **no se va a implementar**: su
> objeto de estudio ya no existe en el código.
>
> - **El método `findByCode(Code)` que este documento quería descomponer fue eliminado** por
>   [ADR-051](../../docs/architecture/adr/ADR-051-port-segregation-write-and-reference-reads.md),
>   que segregó los puertos: `ErpCustomerGateway` conserva **sólo** `save` y la lectura de
>   referencia se mudó a `ErpCustomerReferenceGateway.findReferenceByCode(Code)`, que devuelve una
>   `CustomerReferenceProjection` — no un `Customer` rehidratado.
> - **El `PostalCodeProjectionResolver` que este documento iba a crear en
>   `customer/.../mapper/address/` ya existe, pero en otro sitio y con otro propósito**: vive en
>   `shared/application/usecase/PostalCodeProjectionResolver.java` y resuelve la proyección para
>   el **camino de escritura** (usado por los casos de uso), no para el read path del gateway.
> - Por tanto **no queda SRP que extraer**: el gateway de `customer/` tiene hoy una única
>   responsabilidad de lectura (`findReferenceByCode`, tres líneas de orquestación) y otra de
>   escritura (`save`), y la proyección de código postal se resuelve en la capa de aplicación.
>
> El texto original del plan se conserva a continuación **como registro histórico**. Sus
> referencias a `findByCode`, a `toDomainWithProjections`, a `resolvePostalProjection`, al helper
> privado `nz` y al constructor `WingestCustomerGateway(LocatePostalCodeUseCase, …)` **ya no
> describen el código**; ninguna de sus secciones es actionable.
>
> **Contexto adicional:** la auditoría del 2026-11-15 sobre `WingestCustomerGateway` (SOLID/DRY y
> fidelidad del diagrama) dejó dos puntos vivos que **sí** seinuxaron en
> [`post-save-reload-technical-failure.md`](post-save-reload-technical-failure.md): el reload
> post-save que lanzaba una `IllegalStateException` cruda (F-1) y la semántica de rollback de la
> transacción capturada (F-2).


## Objective

Apply SRP to `WingestCustomerGateway.findByCode(...)`: extract the
postal-projection resolution logic that lives in the gateway's private helpers
(`toDomainWithProjections`, `resolvePostalProjection`, `nz`) to a dedicated
class `PostalCodeProjectionResolver` in `mapper/address/`. After the refactor,
`findByCode` is pure orchestration (call repo, map entity to Customer VO) — it
no longer knows that postal projection is a thing.

Behavior MUST be byte-identical: every projection-resolution branch
(blank codpos → null, legacy reference data absent → null, codpos present with
hit → projection) survives the move verbatim. The existing
`WingestCustomerGatewayIT` scenario `findByCodeReturnsCustomerWhenExists`
(plus the entity-mapping IT) is the regression net.

## Problem

`findByCode(Code)` in
`customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/adapter/WingestCustomerGateway.java`
delegates to a private helper `toDomainWithProjections(entity)` that:

1. Calls another private helper `resolvePostalProjection(entity)` that:
   - reads `entity.getAddress().getCodpos()`,
   - uses a private static `nz` helper to coerce null to "",
   - resolves the country code via `ColumnResolvers.resolveCountryCode(entity)`,
   - calls `erpPostalCodeGateway.findByFullCode(country, codpos)`,
   - returns `Optional.orElse(null)` (legacy tolerance for stale reference data).
2. Then delegates to `CustomerEntityMapper.toDomain(entity, postalProjection)`.

This is **two responsibilities crammed into the gateway**:
- (a) port orchestration (call repo, wrap in Optional),
- (b) projection resolution (entity → PostalCodeProjection).

The same `nz(value)` helper is **already defined in `MappingUtils.nz`** — the
gateway's private copy is a duplicate of `MappingUtils.nz`. DRY violation.

The projection-resolution logic belongs in the mapper package, next to
`AddressMapper` and `UsupropFormatter` — both of which already deal with
address/postal projection concerns. ADR-005 + the clean-architecture skill §5
spell out: "external reference data lives as a record in
`infrastructure/external/projection/` ... a local mapper [translates] JPA / REST
/ JDBC entities to the projection". This refactor is the local-mapper split —
the projection record (`shared/.../PostalCodeProjection`) already exists; only
the resolution step is still inside the gateway.

## Scope

**In scope:**

- **New file** `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/address/PostalCodeProjectionResolver.java`
  — package-private static helper, single method `resolve(CustomerEntity,
  ErpPostalCodeGateway)`. Same package as `AddressMapper` / `UsupropFormatter`
  (the address-projection neighborhood).
- **New file** `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/address/PostalCodeProjectionResolverTest.java`
  — five behavior-shaped tests (happy + four edge cases).
- **Edit** `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/adapter/WingestCustomerGateway.java`
  — delete `toDomainWithProjections`, `resolvePostalProjection`, `nz`;
  inline the lambda body into `findByCode`. The `ErpPostalCodeGateway`
  dependency stays (it's the resolver's input).

**Out of scope:**

- Mappers (`CustomerEntityMapper`, `AddressMapper`, `IdentificationMapper`,
  translators, resolvers) — unchanged. The mapper's `toDomain(entity,
  postalProjection)` already takes a projection; it stays put.
- The write path (`save(...)`) — untouched. It uses `resolvePostalCode` (the
  use-case-backed resolver for `LocatePostalCodeUseCase`), which is a different
  responsibility. Do not touch.
- The `ErpPostalCodeGateway` port — unchanged.
- The `Customer` aggregate, VOs, DTOs.
- Wiring (`@ConditionalOnProperty`, DataSource) per AGENTS.md §6.2.
- The `WingestCustomerGatewayIT` baseline — its scenarios remain the
  regression net. If the IT continues to fail because of the pre-existing
  `external.wingest` vs `erp.wingest` package-path mismatch (recorded in
  `odd/tasks/wingest-customer-gateway-save-refactor.md` §"Out of band"), that
  is unrelated to this refactor.

## Design (the body formulas for the writer)

### New `PostalCodeProjectionResolver` (package-private static helper)

```java
package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.address;

import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityAddress;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.ColumnResolvers;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.MappingUtils;
import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;

public final class PostalCodeProjectionResolver {

    private PostalCodeProjectionResolver() {
    }

    /**
     * Resolves the postal projection from the entity's billing-address codpos.
     *
     * Read-path projection: only resolve postal when billingAddress has a
     * non-blank codpos (write path stores "" for absent address). On empty
     * lookup (legacy postal removed from Wingest's reference table) we
     * pass null — the read path never fails on stale reference data.
     */
    public static PostalCodeProjection resolve(CustomerEntity entity,
                                               ErpPostalCodeGateway postalGateway) {
        CustomerEntityAddress address = entity.getAddress();
        String codpos = address != null ? MappingUtils.nz(address.getCodpos()) : "";
        if (codpos.isEmpty()) {
            return null;
        }
        Country country = new Country(ColumnResolvers.resolveCountryCode(entity), null);
        return postalGateway.findByFullCode(country, codpos).orElse(null);
    }
}
```

**Why static, not `@Component`:** the existing mappers in
`customer/infrastructure/erp/wingest/mapper/address/` (`AddressMapper`,
`AddressFormatter`, `UsupropFormatter`) are all `final class` with private
constructor + `public static` methods. Following the local convention keeps
the surface area narrow — the resolver has no state, no lifecycle, no other
collaborators. The gateway already holds the `ErpPostalCodeGateway` reference;
it passes it in as the second argument. Same shape as
`CountryColumnResolver.resolveCountry(entity, projection)` — the dependency
that varies per call is passed in.

**Why `MappingUtils.nz` (not a new private copy):** the gateway's private
`nz(String)` helper is a byte-for-byte duplicate of `MappingUtils.nz` — DRY
violation. The resolver consumes `MappingUtils.nz` instead, deleting the
duplicate.

**Why no Javadoc on the class itself:** per AGENTS.md §3 / §10: "No Javadoc."
The header comment above `resolve(...)` is an inline `//` comment explaining
a non-obvious *why* (legacy tolerance for stale reference data) — allowed
under §3.

### New `WingestCustomerGateway.findByCode` (pure orchestration)

After the refactor:

```java
@Override
@Transactional(readOnly = true)
public Optional<Customer> findByCode(Code code) {
    log.debug("findByCode code={}", code.value());
    return jpaRepository.findById(code.value())
            .map(entity -> CustomerEntityMapper.toDomain(
                    entity,
                    PostalCodeProjectionResolver.resolve(entity, erpPostalCodeGateway)));
}
```

Three lines, no helper methods, no projection knowledge — the gateway's job
is now strictly: call repo, map entity to Customer, deliver `Optional`. The
postal-projection concern has moved out to the mapper package, where the
other address-projection logic lives.

**Imports that stay:** `Optional` (already imported), `Customer`,
`CustomerEntity`, `CustomerEntityMapper`, `WingestCustomerJpaRepository`,
`Log`, `LogFactory`, `Transactional`, etc.

**Imports that are deleted:**
- `CustomerEntityAddress` (no longer touched by the gateway).
- `ColumnResolvers` (no longer touched by the gateway).
- `ErpPostalCodeGateway` — **stays**, but only as a constructor-parameter
  type and as the second argument to `PostalCodeProjectionResolver.resolve`.
  The import remains.

**Imports that are added:**
- `PostalCodeProjectionResolver` (the new mapper).

**Private methods that are deleted:**
- `toDomainWithProjections(CustomerEntity)` — body inlined into the
  lambda above.
- `resolvePostalProjection(CustomerEntity)` — body moved to
  `PostalCodeProjectionResolver.resolve`.
- `nz(String)` — duplicate of `MappingUtils.nz`; removed (DRY win).

### Constructor signature

Unchanged. `WingestCustomerGateway(LocatePostalCodeUseCase,
LocatePaymentMethodUseCase, ErpPostalCodeGateway, WingestCustomerJpaRepository)`
stays. The new resolver is a static method that takes `ErpPostalCodeGateway`
as the second argument; no new field, no new constructor parameter.

## Test design — `PostalCodeProjectionResolverTest`

Follows the existing pattern in `customer/.../mapper/address/` (e.g.
`AddressMapperTest`, `UsupropFormatterTest`):

- `@DisplayName` on the class + `@Nested` for grouping.
- Behavior-shaped `@DisplayName` on each `@Test`.
- Mocks limited to the port (`ErpPostalCodeGateway`) — value objects
  (`Country`, `PostalCodeProjection`, `CustomerEntity`) are real.
- `CustomerEntityMother` for entity fixtures.
- `Mockito` + `AssertJ` (same as existing tests in the package).

```java
package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.address;

import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("PostalCodeProjectionResolver (read-path projection from billingAddress.codpos)")
class PostalCodeProjectionResolverTest {

    private static final String ES = "ES";
    private static final PostalCodeProjection SPANISH_PROJECTION =
            new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", ES);
    private static final Country ES_COUNTRY =
            new Country(new CountryCode(ES), null);

    private ErpPostalCodeGateway postalGateway;

    @BeforeEach
    void setUp() {
        postalGateway = mock(ErpPostalCodeGateway.class);
    }

    @Nested
    @DisplayName("entity with non-blank codpos")
    class WithCodpos {

        @Test
        @DisplayName("returns the projection when the postal gateway resolves a hit")
        void returns_projection_when_gateway_returns_hit() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7000001)
                    .withCodpos("15010")
                    .build();
            when(postalGateway.findByFullCode(eq(ES_COUNTRY), eq("15010")))
                    .thenReturn(java.util.Optional.of(SPANISH_PROJECTION));

            PostalCodeProjection result =
                    PostalCodeProjectionResolver.resolve(entity, postalGateway);

            assertThat(result).isSameAs(SPANISH_PROJECTION);
        }

        @Test
        @DisplayName("returns null when the postal gateway returns Optional.empty() (legacy reference data absent)")
        void returns_null_when_gateway_returns_empty() {
            // The read-path NEVER fails on stale reference data — even when
            // Wingest's poblacio no longer carries the codpos we look up, the
            // customer entity stays valid (we just don't know city/province/
            // country from the projection; AddressMapper uses the entity
            // columns as fallback).
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7000002)
                    .withCodpos("99999")
                    .build();
            when(postalGateway.findByFullCode(any(Country.class), eq("99999")))
                    .thenReturn(java.util.Optional.empty());

            PostalCodeProjection result =
                    PostalCodeProjectionResolver.resolve(entity, postalGateway);

            assertThat(result).isNull();
        }
    }

    @Nested
    @DisplayName("entity with blank or absent codpos")
    class WithoutCodpos {

        @Test
        @DisplayName("returns null without ever calling the postal gateway when codpos is blank")
        void returns_null_when_codpos_is_blank_and_never_calls_gateway() {
            // Write path stores "" for absent address; the read path must
            // short-circuit BEFORE the JDBC hit to avoid pointless lookups
            // on every blank-codpos customer.
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7000003)
                    .withCodpos("")
                    .build();

            PostalCodeProjection result =
                    PostalCodeProjectionResolver.resolve(entity, postalGateway);

            assertThat(result).isNull();
            verify(postalGateway, never())
                    .findByFullCode(any(Country.class), any(String.class));
        }

        @Test
        @DisplayName("returns null without crashing when address is null")
        void returns_null_when_address_is_null_and_never_calls_gateway() {
            // Defensive: an entity built by reflection that somehow ends up
            // with a null @Embedded address (Hibernate always initialises
            // it, but the test pins the safety net). No crash, no gateway
            // call.
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7000004)
                    .build();
            try {
                java.lang.reflect.Field f =
                        CustomerEntity.class.getDeclaredField("address");
                f.setAccessible(true);
                f.set(entity, null);
            } catch (Exception ex) {
                throw new AssertionError("cannot null the address embeddable", ex);
            }

            PostalCodeProjection result =
                    PostalCodeProjectionResolver.resolve(entity, postalGateway);

            assertThat(result).isNull();
            verify(postalGateway, never())
                    .findByFullCode(any(Country.class), any(String.class));
        }
    }

    @Nested
    @DisplayName("country resolution")
    class CountryDerivation {

        @Test
        @DisplayName("queries the gateway with Country(code = ColumnResolvers.resolveCountryCode(entity), name = null)")
        void queries_gateway_with_country_resolved_from_entity() {
            // The resolver always passes `new Country(code, null)` — the
            // gateway does NOT need a persisted pais to issue the lookup;
            // ColumnResolvers.resolveCountryCode(entity) supplies the code.
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7000005)
                    .withCodpos("15010")
                    .withTipivacl2(1)            // residenceType → ES
                    .build();
            when(postalGateway.findByFullCode(any(Country.class), eq("15010")))
                    .thenReturn(java.util.Optional.of(SPANISH_PROJECTION));

            PostalCodeProjectionResolver.resolve(entity, postalGateway);

            // Verify the gateway received a Country whose code equals the
            // CountryCode resolved by ColumnResolvers.resolveCountryCode
            // (tipivacl2 = 1 → ES), and whose name is null (no DB lookup).
            org.mockito.ArgumentCaptor<Country> captor =
                    org.mockito.ArgumentCaptor.forClass(Country.class);
            verify(postalGateway).findByFullCode(captor.capture(), eq("15010"));
            assertThat(captor.getValue().code().value()).isEqualTo(ES);
            assertThat(captor.getValue().name()).isNull();
        }
    }
}
```

Five behaviors, all named after behavior:

| # | Behavior | Branch pinned |
|---|----------|---------------|
| 1 | non-blank codpos + hit → projection | happy path |
| 2 | non-blank codpos + miss → null | Optional.orElse(null) |
| 3 | blank codpos → null + no gateway call | short-circuit |
| 4 | null address → null + no gateway call | defensive null guard |
| 5 | country query = `ColumnResolvers.resolveCountryCode(entity)`, name = null | delegation contract |

The `never()` verifications on the gateway (rows 3–4) lock the
short-circuit — the read path must not issue a pointless JDBC call when
codpos is empty. That branch was implicit in the gateway's `if
(codpos.isEmpty()) return null;`; making it explicit in a test is the
refactor's safety net.

## Behaviour preservation checklist

| # | Behavior | Preserved by |
|---|----------|--------------|
| 1 | `findByCode` returns `Optional<Customer>` populated when the row exists | gateway orchestration unchanged — same `jpaRepository.findById` + `.map(...)` shape |
| 2 | `findByCode` returns `Optional.empty()` when the row is absent | gateway orchestration unchanged — `findById` returns `Optional.empty()`, `.map` short-circuits |
| 3 | Postal projection = null when codpos is blank (write-path "" case) | `resolve` keeps the `if (codpos.isEmpty()) return null;` guard verbatim |
| 4 | Postal projection = null when codpos is non-blank but reference data is stale | `resolve` keeps the `findByFullCode(...).orElse(null)` verbatim |
| 5 | Postal projection = the resolved record when codpos is non-blank and reference data hits | `resolve` keeps the `findByFullCode(...).orElse(null)` verbatim |
| 6 | Postal projection = null when `entity.getAddress()` is null (defensive) | `resolve` keeps the `address != null ? MappingUtils.nz(...) : ""` ternary verbatim |
| 7 | The country query = `new Country(ColumnResolvers.resolveCountryCode(entity), null)` | `resolve` keeps the country construction verbatim |
| 8 | The codpos read goes through `MappingUtils.nz` (not a fresh `nz` helper) | the gateway's private `nz` is deleted; `resolve` calls `MappingUtils.nz` instead |
| 9 | `findByCode` runs inside a `@Transactional(readOnly = true)` | gateway annotation unchanged |

## Acceptance

```bash
export JAVA_HOME=/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"

# Compile — confirms no orphan references.
./mvnw -pl customer compile                                # green

# Unit tests + slice IT (runs all unit + @DataJpaTest).
# The 5 new PostalCodeProjectionResolverTest cases must pass; all
# pre-existing tests must remain green.
./mvnw -pl customer test                                   # green (5 new + ~530 existing)

# Full IT (Testcontainers-style fail-safe run) — the regression net
# for the gateway behaviour (persistence + findByCode round-trip).
# If this is still failing on the pre-existing @EntityScan package
# mismatch from the SOLID-DRY change (recorded as out-of-band in
# wingest-customer-gateway-save-refactor.md), that failure is NOT
# caused by this refactor — verify with `git stash` + re-run, or by
# checking the failure trace for the `external.wingest` package
# mention.
./mvnw -pl customer verify                                 # green or documented pre-existing failure
```

## Commit message

```
refactor(customer): extract PostalCodeProjectionResolver from WingestCustomerGateway.findByCode (SRP)
```

(No commit is performed by the agent per AGENTS.md §9.)

## Risk ledger

| # | Risk | Mitigation |
|---|------|-----------|
| R1 | The `nz` removal breaks the gateway if `MappingUtils.nz` differs | `MappingUtils.nz(s) = s == null ? "" : s` is byte-identical to the gateway's private `nz`. Behaviour preservation checklist row #8 documents the equivalence; the test for `toDomain` already exercises the read path. |
| R2 | `toDomainWithProjections` inlining changes the lambda capture rules / break Optional chaining | The replacement lambda is identical in effect: `entity -> CustomerEntityMapper.toDomain(entity, PostalCodeProjectionResolver.resolve(entity, erpPostalCodeGateway))`. Same `.map(...)` shape, same return type. |
| R3 | The `ErpPostalCodeGateway` import becomes unused after the refactor | The gateway still passes the port into the resolver as the second argument; the import stays. The constructor signature stays. |
| R4 | The `CustomerEntityAddress` import becomes unused | It is removed from the imports. |
| R5 | The test for the resolver can't verify the "country query = `resolveCountryCode(entity)`, name = null" branch without coupling to `ColumnResolvers` internals | Test pins the **observable** (the `Country` argument captured at the gateway boundary) — not the internals. Same approach as `AddressMapperTest` already uses for `CountryColumnResolver.resolveCountry`. |
| R6 | The IT baseline is already broken at HEAD (pre-existing `@EntityScan` / `@EnableJpaRepositories` package-path mismatch) | Documented as out-of-band in `wingest-customer-gateway-save-refactor.md`. If `./mvnw -pl customer verify` fails, check the trace for `external.wingest` to confirm it's the same baseline defect, not a regression. |
| R7 | The test for the null-address branch couples to JPA internals via reflection | The reflection is scoped to setting the `address` field on the JPA entity — same approach used by `CustomerEntityMother` itself for null-field overrides. The branch is the safety net for a (very rare) Hibernate oddity; pinning it is the right granularity. |

## Skill resolution

| Skill loaded | Used for | Helped? |
|--------------|----------|---------|
| `clean-architecture` | §5 "maps external reference data lives as a record in `infrastructure/external/projection/` ... a local mapper [translates] JPA / REST / JDBC entities to the projection" — confirms the new class belongs in `mapper/address/` (the local-mapper neighborhood), not in `application/` (the projection record itself lives in `shared/.../projection/`). §4 "Where new code belongs" — the resolver is an `infrastructure/` concern because it composes an `ErpPostalCodeGateway` (a port consumed at the adapter) with a JPA entity. | Yes — confirms the package choice and the static-helper shape. |
| `tdd-strict` | §1 red→green→refactor: write the failing test FIRST, watch it not compile (the resolver class doesn't exist), then create the resolver, then refactor the gateway. §2 behavior-shaped test names (every method in the test reads as a sentence about behavior, not a mirror of the production method). §3 happy path + error branch per behavior (5 tests cover the 5 documented branches). §4 mocks only for external dependencies (the port `ErpPostalCodeGateway` is mocked; `CustomerEntity`, `Country`, `PostalCodeProjection` are real). | Yes — confirms the test-first ordering and the mock boundary. |
| `erp-gateway-naming` | §1 port naming — `ErpPostalCodeGateway` (already named correctly). §2 adapter naming — `WingestCustomerGateway` (already named correctly; no new adapter). §4 `erp.<module>.adapter` selector — unchanged. | Yes — confirms no naming change is needed; the resolver sits below the gateway, not next to it. |
| `truncation-policy` | §3 the gateway has the CIF length message that survives the refactor — `validateCifLength` is untouched. The resolver does not deal with truncation. | N/A — not relevant to this slice. |

All four skills honoured their `## Project Anchors` rule. No AGENTS.md or ADR
content was duplicated in the production code.

## Out of band (NOT in this task)

- Fixing `WingestCustomerGatewayIT`'s `@EntityScan` / `@EnableJpaRepositories`
  package-path mismatch (pre-existing defect, separate task — recorded in
  `wingest-customer-gateway-save-refactor.md` §"Out of band").
- The write-path projection logic (`save(...)` already uses
  `LocatePostalCodeUseCase` via `resolvePostalCode(...)` — a different
  responsibility; it stays in the gateway because the use-case
  orchestration is port-level, not mapper-level).
- Production wiring (`@ConditionalOnProperty`, DataSource) per AGENTS.md §6.2.
- `CustomerEntityMapper.toDomain(...)` signature — already takes the
  projection as the second argument; the resolver's return value passes
  through unchanged.