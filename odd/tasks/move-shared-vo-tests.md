---
id: move-shared-vo-tests
module: shared
title: "Move shared-VO invariant tests into shared/"
status: closed
updated: 2026-10-11
rf: none
---

# Move shared-VO invariant tests into shared/

## Goal
Move the five `customer/.../valueobjects/*Test` classes that exclusively validate
invariants / factory methods of VOs already living in `shared/` into
`shared/src/test/java/`, matching the package of the VO under test. No code
change beyond the package declaration and dropping the now-redundant import.

## Why
Several VOs were promoted from `customer/` to `shared/`
(see `1e1db0e refactor(customer,shared): promote Currency VO to shared/...` and
prior promotions). Their invariant tests stayed behind in `customer/`, in a
package that does not match the VO's package. That violates the convention
already followed by `VatNumberTest`, `CodeTest`, `PaymentDaysTest`, etc.,
which live next to the VO they test.

## Scope
Five mechanical moves:

| From | To |
|---|---|
| `customer/.../valueobjects/IdentificationTypeTest` | `shared/.../valueobjects/identity/IdentificationTypeTest` |
| `customer/.../valueobjects/BillingTypeTest`        | `shared/.../valueobjects/payment/BillingTypeTest` |
| `customer/.../valueobjects/PersonTypeTest`         | `shared/.../valueobjects/person/PersonTypeTest` |
| `customer/.../valueobjects/ResidenceTypeTest`      | `shared/.../valueobjects/address/ResidenceTypeTest` |
| `customer/.../valueobjects/TransportTypeTest`      | `shared/.../valueobjects/shipping/TransportTypeTest` |

No VO source changes. No other test moves. No source-code refactor.

## Acceptance
- `./mvnw -pl shared test` → BUILD SUCCESS, all five moved tests pass.
- `./mvnw -pl customer test` → BUILD SUCCESS, no regression (five tests are
  gone from `customer/`).
- `mvn package -DskipTests` not required for this task.

## Verification evidence
- `./mvnw -pl shared clean test` → BUILD SUCCESS, 529 tests, 0 failures.
  All five moved tests discovered and run under their shared-package class name:
  `IdentificationType enum` (1), `BillingType enum` (1), `PersonType enum` (1),
  `ResidenceType enum` (1), `TransportType enum` (1).
- `./mvnw -pl customer test` → BUILD SUCCESS, 655 tests, 0 failures.
  Initial run reported `cannot find symbol: variable Currency` — root cause was
  a stale `shared` JAR in `~/.m2/repository` (AGENTS.md §6.3 maven-local-repo
  staleness), not a missing or wrong import. Both `PaymentMethodMapperTest`
  and `CustomerMother` already had the correct
  `import com.digalco.erp.shared.domain.valueobjects.money.Currency;`.
  Fix: `./mvnw -pl shared install -DskipTests` (publishes current shared JAR
  to local repo), then customer compiled and ran clean.
- No code change was required for `Currency`. Out of scope for this task;
  considered resolved.
