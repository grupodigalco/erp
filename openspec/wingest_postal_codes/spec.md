# Spec: `postal-code-lookup` — Postal Code Lookup (PostalCodeProjectiones)

> **T-C9 — structural correction (2026-09-21)**: the lookup output is
> **reference data**, not domain logic. The output type moved from
> `domain/valueobjects/PostalCodeProjection` to
> `infrastructure/projection/PostalCodeProjection`; the input `PostalCode`
> VO dropped in favour of a raw `String`; the port renamed to
> `ExternalPostalCodeQuery` and returns `Optional<PostalCodeProjection>`
> directly. AGENTS.md §2.1 received an exception clause; ADR-005 received a
> "Reference-data projections" section. **Behaviour is unchanged** — the
> Given/When/Then scenarios below stay in Spanish per AGENTS.md §3 and
> apply identically to the new types. The original spec narrative is
> preserved as the historical record; the T-C9 mapping wins where they
> conflict.

> Change: `wingest_postal_codes`
> Capability: **`postal-code-lookup`** (NEW capability)
> Cited RF: **RF-4** (Customer Synchronization — city/province derivation from country + postal code; cross-module consumers RF-5, RF-7, RF-8)
> Cross-module consumers: RF-4 (customer), RF-5 (supplier), RF-7/RF-8 (sales/purchase delivery notes)
> Artifact store: openspec (file-based)
> TDD mode: ACTIVE (AGENTS.md §5)

---

## Purpose

Add an ERP-agnostic cascading-fallback postal-code lookup capability that,
given a country and a postal code, returns the population (city), province
and country name. The capability lives in the `shared/` module because it
is consumed by at least four business modules (customer, provider, sales,
purchasing) when they synchronize entities that carry address fields
(RF-4, RF-5, RF-7, RF-8). The port uses domain types only; all
Wingest-specific ugliness — the `char(10)` column, the `E`-letter prefix
fallback, the case-insensitive collation lookup, and the trim-on-read
behaviour — lives entirely inside the Wingest adapter. A future SQLpyme
adapter (or any other ERP) can implement the same port with no changes to
the domain, the port or the use case.

This capability exists today as a tactical patch to keep the Wingest
integration working while SQLpyme (the future ERP with a proper
postal-codes REST endpoint) is being rolled out.

---

## ADDED Requirements

### Requirement: Búsqueda de código postal con cascada de fallback

The system SHALL provide a use case `locatePostalCode(country, postalCode)`
that, given a country and a postal code, returns the matching `PostalCodeProjection`
record (city, province and country name). When the postal code is non-null,
the use case SHALL orchestrate a three-step cascading fallback through the
`ExternalPostalCodeQuery` port, in this exact order: (1) exact match on
(country, postal code), (2) prefix match on the first two characters of
the postal code, with an `E`-letter variant resolved inside the adapter,
(3) any row for the country. When the postal code is null, the use case
SHALL NOT invoke any port method and SHALL return
`Result.error(PostalCodeError.Validation)`.

The port SHALL expose THREE independent lookup methods — never a single
parameterized SQL-fragment method:
- `findByFullCode(country, postalCode)` — step 1.
- `findByPrefix(country, prefixTwoDigits)` — step 2 (the `E`-letter
  variant lives INSIDE the adapter; the port does not see it).
- `findByCountry(country)` — step 3.

On each step:
- IF the port returns `Ok(Optional.of(entry))` → the use case returns
  `Ok(entry)` immediately, without invoking the next step.
- IF the port returns `Ok(Optional.empty())` → the use case continues to
  the next step.
- IF the port returns `Error(TechnicalError)` → the use case returns
  `Error(TechnicalError)` immediately, without invoking the next step
  (no retry, no cascade past the failure).
- IF all three steps return `Ok(Optional.empty())` → the use case returns
  `Error(PostalCodeError.NotFound)`.

**Rationale.** Customer, supplier, sales-delivery-note, and
purchase-delivery-note synchronization (RF-4, RF-5, RF-7, RF-8) all need
to populate the city/province fields from a `(country, postal code)` pair.
The cascading fallback compensates for Wingest's dirty `poblacio` table,
where postal codes are stored in mixed forms (`15165`, `E15165`, with
trailing padding from a `char(10)` column). The three independent port
methods preserve a future SQLpyme adapter's ability to implement the same
contract with a single REST call + post-filter.

#### Scenario: Búsqueda exacta con resultado

- **GIVEN** existe una fila en la tabla `poblacio` con `CODPAIS='ESP'` y
  `CODPOS` igual a `15165` (precedida o seguida de espacios en blanco si la
  columna es `char(10)`)
- **WHEN** se invoca `locatePostalCode(Country('ESP'), PostalCode('15165'))`
- **THEN** el caso de uso devuelve `Result.ok(PostalCodeProjection(...))` con los
  datos de esa fila
- **AND** el puerto fue invocado exactamente UNA vez, con
  `findByFullCode(Country('ESP'), PostalCode('15165'))`
- **AND** los métodos `findByPrefix` y `findByCountry` NO fueron
  invocados (paso 1 resuelve)

#### Scenario: Cascada al prefijo de dos dígitos

- **GIVEN** NO existe una coincidencia exacta para `15165` bajo
  `CODPAIS='ESP'`
- **AND** existe una fila con `CODPOS` que comienza por `15` (prefijo de
  dos dígitos) bajo `CODPAIS='ESP'`
- **WHEN** se invoca `locatePostalCode(Country('ESP'), PostalCode('15165'))`
- **THEN** el caso de uso devuelve `Result.ok(PostalCodeProjection(...))` con los
  datos de esa fila
- **AND** el puerto fue invocado PRIMERO con
  `findByFullCode(Country('ESP'), PostalCode('15165'))`, que devolvió
  `Ok(Optional.empty())`
- **AND** el puerto fue invocado SEGUNDO con
  `findByPrefix(Country('ESP'), '15')`, que devolvió `Ok(Optional.of(entry))`
  (paso 2 resuelve; paso 3 NO se invoca)

#### Scenario: Cascada al prefijo con variante E

- **GIVEN** el paso 1 no produjo resultados
- **AND** existe una fila en `poblacio` con `CODPOS='E15165'` (prefijo con
  letra `E` mayúscula) bajo `CODPAIS='ESP'`
- **WHEN** se invoca `locatePostalCode(Country('ESP'), PostalCode('15165'))`
- **THEN** el caso de uso devuelve `Result.ok(PostalCodeProjection(...))` con los
  datos de esa fila
- **AND** la captura se produce porque la consulta SQL del adapter
  Wingest para el método de prefijo incluye una cláusula
  `OR LIKE 'E' + :prefijo + '%'` (la variante con letra `E` vive
  ENTERAMENTE dentro del adapter; el puerto solo expone
  `findByPrefix(country, '15')`)

#### Scenario: Cascada al país cuando el prefijo tampoco resuelve

- **GIVEN** los pasos 1 y 2 no produjeron resultados
- **AND** existe AL MENOS una fila en `poblacio` con `CODPAIS='ESP'`
  (con cualquier valor de `CODPOS`)
- **WHEN** se invoca `locatePostalCode(Country('ESP'), PostalCode('15165'))`
- **THEN** el caso de uso devuelve `Result.ok(PostalCodeProjection(...))` con la
  primera fila encontrada para ese país
- **AND** el puerto fue invocado en orden con `findByFullCode`
  (vacío), `findByPrefix('15')` (vacío) y
  `findByCountry(Country('ESP'))` (paso 3 resuelve)

#### Scenario: Sin resultados en ningún paso

- **GIVEN** NO existen filas en `poblacio` para `CODPAIS='ESP'`
- **WHEN** se invoca `locatePostalCode(Country('ESP'), PostalCode('15165'))`
- **THEN** el caso de uso devuelve
  `Result.error(PostalCodeError.NotFound)`
- **AND** el puerto fue invocado tres veces, en orden, devolviendo
  `Ok(Optional.empty())` en cada uno (paso 1, paso 2, paso 3)

#### Scenario: Código postal nulo sin invocación al puerto

- **GIVEN** el llamador invoca
  `locatePostalCode(Country('ESP'), null)`
- **WHEN** el caso de uso evalúa la entrada antes de cualquier llamada al
  puerto
- **THEN** NO se invoca NINGÚN método del puerto `ExternalPostalCodeQuery`
  (verificado vía Mockito `verify(repo, never())` para los tres métodos)
- **AND** el caso de uso devuelve
  `Result.error(PostalCodeError.Validation)` — un estado "sin
  resultado exitoso" sin propagar error técnico (no se lanza
  `NullPointerException` ni `PostalCodeError.Technical`)

#### Scenario: País case-insensitive por collation MSSQL

- **GIVEN** la columna `CODPAIS` de la tabla `poblacio` usa la collation
  `Modern_Spanish_CI_AS` (case-insensitive) en producción
- **AND** existe una fila con `CODPAIS='ESP'` almacenada en mayúsculas
- **AND** el value object `Country` normaliza su valor a mayúsculas en su
  constructor compacto
- **WHEN** se invoca `locatePostalCode(Country('esp'), PostalCode('15165'))`
- **THEN** la fila con `CODPAIS='ESP'` coincide con el filtro
  `WHERE CODPAIS = 'ESP'`
- **AND** este comportamiento lo aporta la collation de la base de datos
  (case-insensitive), no una dependencia del código Java en una collation
  específica — el `Country` VO normaliza por contrato propio, el adapter
  envía el valor tal cual

#### Scenario: Dominio y puerto permanecen ERP-agnósticos

- **GIVEN** el caso de uso `locatePostalCode`, el puerto
  `ExternalPostalCodeQuery` y los value objects `PostalCodeProjection`, `Country`,
  `PostalCode` en el módulo `shared/`
- **WHEN** se inspeccionan sus declaraciones (paquetes, firmas de métodos,
  atributos, imports) y se hace `grep` en sus archivos fuente
- **THEN** ni `PostalCodeProjection`, ni `Country`, ni `PostalCode` exponen detalles del
  esquema Wingest
- **AND** NO aparecen referencias a `char(10)`, a `CODPOS` / `CODPAIS` /
  `CODPAIS3`, a prefijos con letra `E`, ni a la collation
  `Modern_Spanish_CI_AS`
- **AND** el puerto `ExternalPostalCodeQuery` declara SOLO tipos del dominio
  en sus firmas (parámetros y retornos son `Country`, `PostalCode`,
  `PostalCodeProjection`, `Optional`, `Result`) — sin `String` primitivo fuera de
  VOs, sin tipos de JPA, sin anotaciones de Spring ni JPA
- **AND** esta invariante protege el futuro swap a un adapter SQLpyme (o
  cualquier otro ERP) sin tocar el dominio, el puerto ni el caso de uso

---

## MODIFIED Requirements

None. This change does not modify any existing requirement or behavior;
the proposal §8 explicitly defers AGENTS.md §2 / §6.2 and README updates.

---

## REMOVED Requirements

None.

---

## RENAMED Requirements

None.

---

## Verification anchors (for `sdd-verify` and code review)

These are derived from the scenarios above and serve as a checklist at
apply/verify time. They are NOT requirements; they are the human-/machine-
checkable trace of the scenarios.

| # | Anchor | Maps to scenario |
|---|---|---|
| 1 | Unit test `LocatePostalCodeUseCaseImplTest#paso1_resuelve_y_no_cascada` (Mockito) | Escenario 1 |
| 2 | Unit test `LocatePostalCodeUseCaseImplTest#cascada_a_prefijo_dos_digitos` (Mockito) | Escenario 2 |
| 3 | Unit test `LocatePostalCodeUseCaseImplTest#cascada_a_prefijo_con_variante_E` (Mockito) | Escenario 3 |
| 4 | Unit test `LocatePostalCodeUseCaseImplTest#countryFallbackFindsEntry` (Mockito) | Escenario 4 |
| 5 | Unit test `LocatePostalCodeUseCaseImplTest#sin_resultados_devuelve_NotFound` (Mockito) | Escenario 5 |
| 6 | Unit test `LocatePostalCodeUseCaseImplTest#postalCode_null_no_invoke_puerto` (Mockito) | Escenario 6 |
| 7 | Integration test `PostalCodesEntityMappingIT#match_case_insensitive_por_collation` (H2 `MODE=MSSQLServer`) | Escenario 7 |
| 8 | `grep -r 'CODPOS\|CODPAIS\|char(10)\|Modern_Spanish\|LIKE' shared/src/main/java/com/digalco/erp/shared/{domain,application,application/ports}/` returns empty | Escenario 8 |
| 9 | `grep -r 'org.springframework\|jakarta.persistence' shared/src/main/java/com/digalco/erp/shared/domain/` returns empty | Escenario 8 + clean-architecture skill diagnostic 1 |
| 10 | `grep -r 'com.digalco.erp.shared.infrastructure' shared/src/main/java/com/digalco/erp/shared/application/` returns empty | Escenario 8 + clean-architecture skill diagnostic 2 |

---

## Open verification flagged for the design phase

The following items are explicitly NOT resolved by this spec and are the
design phase's responsibility to validate against the live Wingest
database before code is written:

1. **Column contents of `CODPAIS` vs `CODPAIS3`.** The proposal §8 risk #2
   records that the explore recommended `CODPAIS3` (ISO alpha-3) but the
   user chose `CODPAIS` on 2026-09-21. The design phase MUST verify the
   live Wingest DDL to confirm what `CODPAIS` actually contains (alpha-3
   string vs numeric ID padded to char(3)). If `CODPAIS` is in fact
   numeric, the entity mapping and possibly the `Country` VO may need to
   change. The spec's `Country` value object is alpha-3 ISO 3166 (3 chars,
   alphanumeric, auto-uppercased); this is the domain contract regardless
   of which physical column the adapter ends up reading.

2. **H2 `MODE=MSSQLServer` collation behaviour.** The integration test
   scenario 7 must pass against H2 `MODE=MSSQLServer`. If H2's default
   collation differs from MSSQL `Modern_Spanish_CI_AS`, the design phase
   decides between (a) configuring H2's collation explicitly or
   (b) bypassing the collation by normalizing at the SQL boundary
   (`WHERE UPPER(codpais) = UPPER(:codpais)`).

3. **Production DataSource wiring is OUT of scope.** No
   `@ConditionalOnProperty`, no `application-wingest.yml`, no
   `WingestPostalCodeProjectionDataSourceConfig` ships in this change. The design
   phase decides whether to introduce an ADR-005 formalising the
   `shared/infrastructure/external/<erp>/` cross-module adapter
   convention.
