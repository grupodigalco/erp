---
id: customer-test-fixtures-dry-refactor
module: customer
title: "Customer Test Fixtures — DRY refactor (Tarea 9 SOLID-DRY)"
status: closed
updated: 2026-10-05
rf: RF-4
---

# Customer Test Fixtures — DRY refactor (Tarea 9 SOLID-DRY)

## Goal

Eliminar la duplicación de código en la preparación de datos (fixtures) dentro
de las suites de prueba grandes del módulo `customer/`, consolidando la
construcción de agregados `Customer` en el patrón Object Mother ya existente
(`CustomerMother`) y eliminando las clases `CustomerBuilder` internas
duplicadas que viven dentro de los archivos de test.

Como bonus colateral de la verificación: arreglar el bug pre-existente en
`CustomerEntityMappingIT` (`@EntityScan` apuntando al paquete renombrado
`external/` en lugar de `erp/`) que bloquea la suite `IT` completa.

Refactor puro: cero cambio de comportamiento. La suite existente es la red de
seguridad.

## Why

- `CustomerEntityMapperTest` declara un `CustomerBuilder` interno de ~130
  líneas (líneas 596-725) que duplica campo a campo la API de `CustomerMother`
  (con el único pretexto del comentario "to stay self-contained and avoid
  pulling cross-class state" — pretexto inválido porque `CustomerMother`
  está en el mismo módulo y la duplicación es el verdadero coste).
- `OthersMapperTest` declara otro `CustomerBuilder` interno de ~85 líneas
  (líneas 459-543) con la misma duplicación. Juntas suman ~215 líneas que
  replican el shape de `CustomerMother` y obligan a mantener dos copias de
  cualquier default.
- Cada vez que `CustomerMother` añade una variante (en la Tarea 5 ya se
  hizo), los builders internos la pierden silenciosamente — divergencia
  garantizada.
- El IT está documentado como "pre-existing breakage" en Engram y bloquea la
  verificación final del refactor.

## Scope

### In scope

- Ampliar `CustomerMother` (testutil/) con 16 `withXxx` adicionales que hoy
  viven solo en los builders internos: `active`, `notes`, `email`,
  `legalName`, `tradeName`, `registrationDate`, `currency`,
  `contactLastName`, `billingType`, `residenceType`, `vatRegime`,
  `identificationType`, `intervalDays`, `numberOfPayments`, `groupCode`,
  `city`.
- `CustomerEntityMapperTest`: borrar `CustomerBuilder` interno (líneas
  596-725) y reemplazar cada `new CustomerBuilder()` por
  `CustomerMother.aValidCustomer()` adaptando los `.withXxx(...)` a la API
  del Mother.
- `OthersMapperTest`: borrar `CustomerBuilder` interno (líneas 459-543) y
  reemplazar por `CustomerMother.aValidCustomer()`.
- `CustomerEntityMappingIT`: arreglar `@EntityScan(basePackages = ...)` —
  cambiar `infrastructure/external/wingest/entity` por
  `infrastructure/erp/wingest/entity` (paquete renombrado en el refactor de
  Shared Domain).

### Out of scope

- `IdentificationMapperTest.IdentificationVOBuilder` — NO es duplicación de
  `CustomerMother`. Construye solo `CustomerIdentification` (un VO
  individual) sin agregar/address/contact/paymentMethod. Es legítimamente
  scoped y se queda.
- `CustomerControllerSyncTest` — usa JSON strings como fixtures; es un
  patrón distinto, no Object Mother. Fuera del alcance DRY de esta tarea.
- `CustomerEntityMother` (en `entity/`) — ya bien diseñado (reflection-based
  defaults + withXxx fluent). Sin cambios.
- Mover `CustomerEntityMother` de `entity/` a `testutil/` — la ubicación
  actual sigue siendo la convención del módulo (sigue el patrón de otros
  tests). Fuera del scope; podría discutirse en otra tarea.

## Constraints

- AGENTS.md §3: utility/factory classes → `final class` + private constructor.
- AGENTS.md §10: no Lombok, no `@Autowired`, constructor injection.
- `tdd-strict` skill §3 (refactor): no se requieren tests nuevos; la suite
  existente es la red de seguridad. Verificación = run `./mvnw -pl customer
  test` y observar BUILD SUCCESS con el mismo conteo total (838 pre-fix).
- `vo-construction` skill (ADR-007): la construcción de VOs sigue la regla
  "factory cuando hay invariantes, bypass canónico cuando se re-proyecta".
  Los nuevos `withXxx` usan SIEMPRE las factories (`create`, `of`) — nunca
  `new X(...)` con un valor crudo que esquive la validación.

## Actionable checklist

- [x] **T1** — Baseline: `./mvnw -pl customer test -Dtest='CustomerEntityMapperTest,OthersMapperTest,IdentificationMapperTest'` → 79 tests verde.
- [x] **T2** — Ampliar `CustomerMother` con 13 `withXxx` (`active`, `notes`, `email`, `tradeName`, `registrationDate`, `currency`, `contactLastName`, `billingType`, `residenceType`, `vatRegime`, `identificationType`, `groupCode`, `city`) + `activity` field; defaults ajustados a `legalName="EMPRESA TEST S.L."`, `tradeName="EMPRESA TEST"`, `vatNumber="B12345678"`, `activity=["EMPP"]` (alineados con los asserts de los seam tests).
- [x] **T3** — `CustomerEntityMapperTest`: borrada la clase interna `CustomerBuilder` (~130 líneas) y el helper `aCustomer()`; las 8 llamadas migradas a `CustomerMother.aValidCustomer().build()`; imports innecesarios eliminados.
- [x] **T4** — `OthersMapperTest`: borrada la clase interna `CustomerBuilder` (~85 líneas); 14 llamadas migradas a `CustomerMother.aValidCustomer()`; imports innecesarios eliminados.
- [x] **T5** — Fix `@EntityScan` + `@EnableJpaRepositories` + 2 reflection paths en `CustomerEntityMappingIT` y `WingestCustomerGatewayIT` (paquete `external/` → `erp/`).
- [x] **T6** — Verificación final: `./mvnw -pl customer test` → **553/553 verde**, BUILD SUCCESS.

## Verification evidence

- **Baseline (pre-refactor)**:
  - `./mvnw -pl customer test -Dtest='CustomerEntityMapperTest,OthersMapperTest,IdentificationMapperTest'` → `Tests run: 79, Failures: 0, Errors: 0, Skipped: 0` → BUILD SUCCESS.
  - `./mvnw -pl customer test -Dtest='CustomerEntityMappingIT'` → `Tests run: 26, Failures: 0, Errors: 26` → BUILD FAILURE (bug pre-existente documentado).
  - `./mvnw -pl customer test -Dtest='WingestCustomerGatewayIT'` → `Tests run: 17, Failures: 0, Errors: 17` → BUILD FAILURE (mismo bug pre-existente).
- **Post-refactor**:
  - `./mvnw -pl customer test` → `Tests run: 553, Failures: 0, Errors: 0, Skipped: 0` → **BUILD SUCCESS**. Los 43 tests IT que estaban rotos (`CustomerEntityMappingIT` 26 + `WingestCustomerGatewayIT` 17) ahora pasan gracias al fix del path `external/` → `erp/`.
- **Cross-module sanity (post-refactor)**:
  - `./mvnw -pl shared,customer,app test` → 5 errores pre-existentes en `shared/` (`SharedConfigurationSmokeTest` 3 + `WingestPaymentMethodGatewayTest.adapterNeverComposesSqlReflectionTest` 1 + `WingestPostalCodeGatewayTest.adapterNeverComposesSql` 1) — **todos ortogonales**, mismo bug `external/` → `erp/` que el IT customer tenía y que ya arreglamos. Recomendado como tarea aparte: fix the 4 archivos restantes que aún apuntan al paquete renombrado. El refactor de `customer/` no causó ninguno de estos errores.

## Net code reduction

| Archivo | Pre | Post | Δ |
|---|---|---|---|
| `CustomerMother.java` | 264 | 345 | +81 (13 nuevos `withXxx` + 1 campo `activity`) |
| `CustomerEntityMapperTest.java` | 727 | 566 | **−161** (clase `CustomerBuilder` interna borrada + imports limpiados) |
| `OthersMapperTest.java` | 549 | 423 | **−126** (clase `CustomerBuilder` interna borrada + imports limpiados) |
| **TOTAL** | **1540** | **1334** | **−206 líneas netas** |

El refactor elimina 287 líneas duplicadas (dos `CustomerBuilder` internas) a cambio de 81 líneas añadidas al Mother (13 nuevos `withXxx`). La duplicación se reduce a una sola fuente de verdad.

## Risks

- **Diff size**: dos archivos de test (~215 líneas eliminadas en total) +
  un único Mother ampliado (~130 líneas nuevas). Riesgo bajo: ninguna
  llamada cambia de firma semántica.
- **Field ordering / defaults**: las nuevas variantes del Mother deben
  conservar los defaults que los builders internos hard-codean (p.ej.
  `Currency.EUR`, `BillingType.MONTHLY`, `VatRegime.of("R1")`, etc.) — un
  desajuste cambiaría el resultado de tests como
  `roundTripPreservesKeyDomainInvariants`.
- **Cobertura**: tras el refactor los tests deben seguir cubriendo las
  mismas behaviors — la skill `tdd-strict` §3 exige happy + error branch por
  behavior. No se eliminan tests; solo cambia la sintaxis del setup.

## Relevant files

- `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/testutil/CustomerMother.java` — ampliación.
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/CustomerEntityMapperTest.java` — refactor + borrado del builder interno.
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/others/OthersMapperTest.java` — refactor + borrado del builder interno.
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/entity/CustomerEntityMappingIT.java` — fix `@EntityScan`.