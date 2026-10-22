---
id: postal-code-lookup-redesign
module: shared
title: "Postal Code Lookup Redesign — fix/wingest-postal-code-redesign"
status: closed
updated: 2026-10-20
rf: "RF-4, RF-5"
---

# Postal Code Lookup Redesign — fix/wingest-postal-code-redesign

> Feature document para el rediseño del lookup de códigos postales en `customer` + `provider` + `shared`.
> Rama: `fix/wingest-postal-code-redesign` (base: `providers_implements` @ `976a88f`).
> TDD estricto · conventional commits · commits por unidad de trabajo.

---

## Objective

Eliminar el bug raíz que permite guardar `codpos` en Wingest que **no existe en `poblacio`**, y rediseñar el lookup de códigos postales por país con un patrón Strategy (template method) que diferencie tres comportamientos:

| País | Primer paso (idéntico) | Fallback |
|---|---|---|
| ES | `WHERE codpais = :pais AND codpos LIKE '%:pc%' ORDER BY codpos ASC LIMIT 1` | **Error** (NotFound → 422) |
| PT | mismo | primer CP del país |
| Resto | mismo | primer CP del país |

---

## Problem

**Bug 1 — FK violation en guardado**:
- `customer/infrastructure/erp/wingest/mapper/address/AddressMapper.java:41` escribe `w.setCodpos(address.postalCode().value())` — el input crudo del operador.
- Si `codpos` no existe en `poblacio`, viola el FK del ERP externo.
- La `PostalCodeProjection` (que SÍ contiene un `codpos` válido) se descarta para este campo, aunque se usa para `pob`/`estado`/`pais` líneas 43-45.

**Bug 2 — Asimetría customer vs provider**:
- `provider/infrastructure/erp/wingest/mapper/address/ProviderAddressMapper.java:37-40` SÍ overwrite con `projection.codpos()` cuando hay projection (línea 38). Mismo dominio, regla opuesta.

**Bug 3 — Diseño del lookup no diferencia países**:
- `shared/application/usecase/LocatePostalCodeUseCaseImpl` ejecuta cascada hardcoded; no modela la regla "España = error si no encuentra".
- No hay forma limpia de extender Portugal mañana sin tocar el resto.

---

## Why

- El bridge es un **parche sobre Wingest** (contexto: `poblacio` acumula CP+población+provincia+país, sufijos `/1`/`/n` para multi-ciudad, prefijos `E-`/`F-` para desambiguar países, columna tamaño limitado → SQLpyme es el siguiente).
- Datom valida el formato del CP antes de enviarlo al bridge. El bridge no puede fiarse del input, pero tampoco debe rechazar por variaciones razonables (`E-41567` vs `41567`, `15690` vs `15690/1`).
- El bridge NO PUEDE parar el flujo por culpa del ERP Externo: si un CP no matchea, hacer fallback al primer CP del país permite tener `pais` calculado para IVA. Solo en España (donde el módulo está pagado y los datos deberían estar completos) se acepta fallar duro.

---

## Scope

**En scope**:
- `customer/infrastructure/erp/wingest/mapper/address/AddressMapper.java` — escribir `projection.codpos()` cuando projection != null.
- `provider/infrastructure/erp/wingest/mapper/address/ProviderAddressMapper.java` — verificar y espejar patrón (DRY si hay oportunidad).
- `customer/test/.../AddressMapperTest.java` — invertir assertion que pinea bug.
- `shared/application/ports/ErpPostalCodeGateway.java` — refactor: `findByCodeContaining(Country, String)` + `findByCountry(Country)`.
- `shared/infrastructure/erp/wingest/postalcodes/repository/{WingestPostalCodeGateway,PostalCodesJpaRepository}.java` — implementar nuevos métodos, borrar `findByFullCode`/`findByPrefix`.
- `shared/application/usecase/LocatePostalCodeUseCaseImpl.java` — delegar al factory.
- `shared/application/strategy/` paquete nuevo — abstract class + 3 impls + factory.
- Tests de cada componente (TDD).

**Out of scope**:
- Producción MSSQL wiring (sigue H2 MODE=MSSQLServer).
- Datos en `poblacio` (no se tocan fixtures).
- Cualquier feature de SQLpyme (futuro).

---

## Constraints

- TDD-estricto: RED → GREEN → REFACTOR. Tests antes de producción en todo commit no-trivial.
- AGENTS.md §3: records para DTOs, sealed types para jerarquías cerradas, sin Lombok, sin `@Autowired` en fields.
- AGENTS.md §10: SOLID + DRY al 100%. Justificar cada desviación.
- Sin commits automáticos — pedir OK explícito antes de cada `git commit`.
- Conventional commits: `fix(customer,provider):`, `refactor(shared):`, `feat(shared):`, `test(red):`, `test(delete):`.
- Tests deben correr con `./mvnw verify` (Testcontainers).
- Skills relevantes a cargar: `clean-architecture`, `vo-construction`, `tdd-strict`, `truncation-policy`, `erp-gateway-naming`, `jpa-repository-conventions`.

---

## Task list (commits en orden)

- [x] **C0a** `fix(customer)`: AddressMapper writes codpos from PostalCodeProjection — invertir assertion pine defectuoso (TDD) → `015b152`
- [x] **C0a2** `fix(provider)`: ProviderAddressMapper — verificado, ya aplicaba `projection.codpos()`; sin cambios
- [x] **C0b** `refactor(shared)`: ErpPostalCodeGateway — `drop findByFullCode + findByPrefix`; `add findByCodeContaining` → `2c3b5a2`
- [x] **C1** `test(red)`: SpainPostalCodeLookupStrategyTest (contención + NotFound sin fallback a país) → `abf152a`
- [x] **C2** `feat(shared)`: SpainPostalCodeLookupStrategy.execute() → `5a317b4`
- [x] **C3** `test(red)`: PortugalPostalCodeLookupStrategyTest → `cbb7cdf`
- [x] **C4** `feat(shared)`: PortugalPostalCodeLookupStrategy.execute() → `26f1477`
- [x] **C5** `test(red)`: OtherCountryPostalCodeLookupStrategyTest → `daec5fd`
- [x] **C6** `feat(shared)`: OtherCountryPostalCodeLookupStrategy.execute() → `37f0e91`
- [x] **C7** `refactor(shared)`: template method + factory + LocatePostalCodeUseCaseImpl delega → `f3c87ea`
- [x] **C8** `fix(customer)`: read path al `LocatePostalCodeUseCase` (igual que provider) → `c881e91`
- [x] **C9** `style`: comentarios redundantes fuera, traducción a inglés → `11b8223`

---

## Acceptance criteria

1. **Ningún `codpos` guardado puede faltar en `poblacio`** — pineado por tests E2E en `customer/` y `provider/`.
2. **España sin CP en Wingest → HTTP 422** con mensaje claro ("no se encontró código postal para 'ES' conteniendo 'X'").
3. **PT/Resto sin CP exacto → primer CP del país** para tener `pais` poblado.
4. **PT/Resto sin CPs en absoluto → HTTP 422**.
5. **Las 3 estrategias se eligen por país vía factory** — pineado por `PostalCodeLookupStrategyFactoryTest`.
6. **`AddressMapperTest` pinea la regla nueva** (no pinea el bug como "expected").
7. **`./mvnw verify` pasa al 100%** (Testcontainers incluido).

---

## Verification

- `./mvnw -pl shared test` después de C0b, C2, C4, C6, C7.
- `./mvnw -pl customer test` después de C0a.
- `./mvnw -pl provider test` después de C0a2.
- `./mvnw verify` antes del merge — suite completa con Testcontainers.

---

## Progress / evidence

_(se actualiza por commit con `<command>: <observed result>`)_

| Commit | Status | Evidence |
|---|---|---|
| `015b152` | ✅ green | `./mvnw -pl customer test -Dtest=AddressMapperTest`: Tests run 9, Failures 0, Errors 0 → BUILD SUCCESS. 2 archivos cambiados (9 +, 5 −). |
| (C0a2) | ✅ verified, no change | `./mvnw -pl provider test -Dtest=ProviderAddressMapperTest`: Tests run 8, Failures 0, Errors 0 → BUILD SUCCESS. `ProviderAddressMapper.java:37-40` ya implementaba la ternaria correcta (`projection != null ? projection.codpos() : address.postalCode().value()`). Test `lines 55-57` ya pinea `"15010"` (projection). Customer era el único desalineado. |
| `2c3b5a2` | ✅ green | `./mvnw -pl shared test`: Tests run 583, Failures 0, Errors 0 → BUILD SUCCESS. 6 archivos cambiados (54 +, 206 −). Cascade de 3 pasos (full code + prefijo + país) → single-flow contención + fallback al país. `@Query findByCountryPrefijo` eliminado (rama muerta `'E41%'`); nuevo derived method `findFirstByCodpaisAndCodposContainingOrderByCodposAsc` reemplaza 3 métodos del puerto. `LocatePostalCodeUseCaseImpl` reescrito (8 → 4 escenarios). **Comportamiento interim: España hace fallback al país hasta C1-C6**. |
| `abf152a` | 🔴 red (esperado) | `PostalCodeLookupStrategy` interface + `SpainPostalCodeLookupStrategy` skeleton + test. `./mvnw -pl shared test -Dtest=SpainPostalCodeLookupStrategyTest`: Tests run 3, Errors 2 (`UnsupportedOperationException` en los 2 escenarios de `execute()`) + 1 pass (`supportsOnlySpain`). RED genuino: la clase compila, el `execute()` lanza. 3 archivos nuevos (127 +). |
| `5a317b4` | ✅ green | `SpainPostalCodeLookupStrategy.execute()` implementado: contención hit → `Ok(projection)`; miss → `Error(NotFound)` sin fallback a país; postal null/blank → `Error(Validation)`. `./mvnw -pl shared test -Dtest=SpainPostalCodeLookupStrategyTest`: Tests run 3, Failures 0, Errors 0 → BUILD SUCCESS. 1 archivo (9 +, 3 −). |
| `cbb7cdf` | 🔴 red (esperado) | `PortugalPostalCodeLookupStrategy` skeleton + test. Tests run 4, Errors 3 (`UnsupportedOperationException`) + 1 pass (`supportsOnlyPortugal`). 2 archivos nuevos (134 +). |
| `26f1477` | ✅ green | `PortugalPostalCodeLookupStrategy.execute()`: contención hit → Ok; miss → `findByCountry` fallback → Ok; ambos miss → `Error(NotFound)`. Tests run 4, Failures 0, Errors 0. 1 archivo (10 +, 3 −). |
| `daec5fd` | 🔴 red (esperado) | `OtherCountryPostalCodeLookupStrategy` skeleton + test. Tests run 4, Errors 3 + 1 pass (`supportsEveryCountryExceptSpainAndPortugal`). 2 archivos nuevos (141 +). |
| `37f0e91` | ✅ green | `OtherCountryPostalCodeLookupStrategy.execute()`: idéntico a Portugal hoy (contención + fallback al país). Suite `shared` completa: **Tests run 594, Failures 0, Errors 0** → BUILD SUCCESS. 1 archivo (10 +, 3 −). |
| `f3c87ea` | ✅ green | Template method + factory dispatch. `AbstractPostalCodeLookupStrategy` extrae el flujo común (validación → contención → fallback); las 3 strategies solo declaran su fallback. `PostalCodeLookupStrategyFactory` despacha por país. `LocatePostalCodeUseCaseImpl` delega en la factory. Beans declarados en `SharedConfiguration` (no `@Component` en `application/`). 9 archivos (201 +, 137 −). Suite `shared`: 595 tests, 0 fallos. |
| `c881e91` | ✅ green | **Fix del read path de customer**: `PostalCodeProjectionResolver` + `WingestCustomerGateway` pasan a usar `LocatePostalCodeUseCase` (igual que `WingestProviderGateway.resolveProjectionForRead`), en vez del gateway directo. El puerto queda con 2 métodos (`findByCodeContaining` + `findByCountry`) — no se recupera `findByFullCode`. 4 archivos (58 +, 51 −). Verificado con **clean build** del reactor: shared 595, customer 613, provider 504 — 0 fallos. |
| `11b8223` | ✅ green | Comentarios redundantes fuera (incluido el "interim behaviour" ya obsoleto), headers de test traducidos a inglés, `@DisplayName` de los tests nuevos en inglés. Solo sobreviven 2 comentarios nuevos con *why* que el código no expresa (España sin fallback por módulo de CP de pago; `supports()` explícito para no depender del orden de beans). 9 archivos (45 +, 49 −). |

---

## Final verification

```
./mvnw clean install -DskipTests   → OK
./mvnw clean verify                 → BUILD SUCCESS
   shared    595 tests, 0 failures, 0 errors
   customer  613 tests, 0 failures, 0 errors
   provider  504 tests, 0 failures, 0 errors
   (1 skipped — preexistente)
```

## Acceptance criteria — estado

| # | Criterio | Estado |
|---|---|---|
| 1 | Ningún `codpos` guardado puede faltar en `poblacio` | ✅ `015b152` — `AddressMapper` escribe `projection.codpos()`; el test pinea `"15010"` (projection) y ya no `"28013"` (input crudo) |
| 2 | España sin CP → 422, sin fallback a país | ✅ `5a317b4` + `f3c87ea` — `SpainPostalCodeLookupStrategy.fallback` → `Error(NotFound)` |
| 3 | PT/Resto sin CP exacto → primer CP del país | ✅ `26f1477` / `37f0e91` — `fallbackToCountry` |
| 4 | PT/Resto sin CPs en absoluto → 422 | ✅ pineado en los 3 tests de strategy |
| 5 | Dispatch por país vía factory | ✅ `f3c87ea` — `PostalCodeLookupStrategyFactoryTest` (3 escenarios) |
| 6 | `AddressMapperTest` pinea la regla nueva | ✅ `015b152` |
| 7 | `./mvnw verify` al 100% (Testcontainers) | ✅ ver Final verification |

## Notas de diseño

- **El puerto se queda con 2 métodos** (`findByCodeContaining` + `findByCountry`). El bridge solo necesita *localizar* un CP para asignarlo a un cliente o proveedor; el read path reutiliza ese mismo lookup vía `LocatePostalCodeUseCase` (`c881e91`).
- **`application/` sin anotaciones Spring**: las 3 strategies y la factory se declaran como `@Bean` en `SharedConfiguration` (`infrastructure/config/`). Un `@Component` en `application/` rompe tanto la regla de capas como el wiring de `@DataJpaTest`.
- **Portugal y Other son clases separadas** aunque hoy tengan el mismo comportamiento: el usuario anticipa una divergencia futura en Portugal.
- **`Other.supports()` es explícito** ("no ES y no PT") en lugar de catch-all, para que el dispatch no dependa del orden de inyección de beans.
- **Sufijos `/1`, `/n` de Wingest** (multi-ciudad por código postal) los cubre la contención `LIKE '%X%'`. La desambiguación por país (`E-`, `F-`) es cosa de Wingest y queda fuera del bridge.
- **Parche, no solución final**: Wingest tiene limitaciones estructurales (CP + población + provincia + país en la misma tabla, prefijo de país para desambiguar, tamaño de columna limitado) y está en la lista de sustitutos.
