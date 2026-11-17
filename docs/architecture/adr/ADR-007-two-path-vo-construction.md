# ADR-007 — Two-Path Construction for Value Objects and Aggregates

> **Status**: ACCEPTED
> **Date**: 2026-09-29
> **Scope**: `shared/domain/valueobjects/`, `customer/domain/valueobjects/`,
> `customer/domain/entities/Customer.java`. Establishes the convention that
> every domain value object (and the `Customer` aggregate) exposes exactly
> two construction paths.

---

## 1. Context

Business rules evolve. A value object that today rejects `null`, blank,
or out-of-range values may, in a future release, decide to accept a new
shape — or a relaxed shape — without breaking existing data. The bridge
is **stateless** (ADR-001): it has no schema of its own. The only
persistent state it reads is the external ERP (Wingest), and that state
is historical. Historical rows cannot mutate to satisfy a new invariant.

Today every value object in `shared/domain/valueobjects/` and
`customer/domain/valueobjects/` enforces its invariants **in the
canonical compact constructor**:

```java
public record City(String value) {
    public City {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException("city");
        }
    }
}
```

Consequence: there is no way to reconstruct a `City` from a Wingest row
whose `value` column was empty before the `non-blank` rule was
introduced. Loading that row throws `InvalidNameException` and the
bridge fails on data that was legal at the time it was written.

The same trap applies to any VO whose invariant is enforced in the
canonical constructor:

- `Code(value > 0)` — historical rows with `code = 0` cannot load.
- `Email(format)` — historical rows with a non-RFC address cannot load.
- `PaymentDay(1..31)` — historical rows with `day = 0` cannot load.
- `Country([A-Z]{2})` — historical rows with a 3-letter code cannot
  load.

The existing `create(...)` factory on each VO **also validates** (it
delegates to the canonical constructor), so the factory is decorative:
both entry points reject the same inputs.

The `Customer` aggregate already uses the right shape — a private
constructor with `require()` checks and a public static `create(...)`
factory — but it carries the same limitation: `findByCode` cannot
return a customer whose aggregate sub-VOs are degraded.

## 3. Decision

We adopt a **two-path construction convention** for every domain value
object and the `Customer` aggregate:

### 3.1 The two paths

| Path | Signature | Behaviour | Caller |
|---|---|---|---|
| **Canonical constructor** | `public X(args...) { /* empty */ }` | Passthrough — no validation, no normalisation. Returns the raw arguments as the record's components, including `null` where applicable. | Entity → Domain mapper (when written) |
| **Static factory** | `public static X create(args...) { /* validate */ return new X(args...); }` | Validates every invariant. Throws the VO-specific `DomainException` subclass on failure. | DTO → Domain mapper |

That is the entire contract. There is no third method. The canonical
constructor is **public** (not private), so the bypass is a direct
`new X(value)` call. No `fromStorage`, no `rehydrate`, no `unsafe`
factory.

### 3.2 Trimming and normalisation are the mapper's job

The canonical constructor does NOT trim, does NOT uppercase, does NOT
coerce. A `new Country("es ")` returns `Country("es ")`.

When the Entity → Domain mapper reads a Wingest `char(N)` column, the
mapping must apply `safeTrim` (or rely on Hibernate's
`@Convert(TrimmedStringConverter.class)` already in `shared/`) before
calling `new X(raw)`. The mapper is the layer that knows the data is
fixed-length padded; the VO must not assume it.

The DTO → Domain mapper passes whatever Datom sent. If the source is
clean (Datom is), `X.create(raw)` normalises defensively where
appropriate (e.g. `Country.create("es ") → Country("ES")`).

### 3.3 Who is allowed to instantiate VOs

Per AGENTS.md §2.1 the only legitimate constructors of any VO are:

- The DTO → Domain mapper (`application/usecase/*Mapper.toDomain(...)`).
- The Entity → Domain mapper (when it ships —
  `infrastructure/external/wingest/mapper/*EntityDomainMapper.toDomain(...)`).

Any other call site is a code smell and should be flagged in code
review. The canonical constructor being `public` is **not** an
invitation to instantiate from controllers, use cases, or services.

### 3.4 Customer aggregate

`Customer` follows the same convention:

```java
public final class Customer {
    private final CustomerIdentification identification;
    // ... other fields ...

    public Customer(CustomerIdentification identification,
                    CustomerCommercial commercial,
                    CustomerPaymentMethod paymentMethod,
                    CustomerAddress billingAddress,
                    CustomerContact contact,
                    RegistrationDate registrationDate,
                    String notes,
                    boolean active) {
        // Assignment only. No require().
        this.identification = identification;
        // ...
        this.active = active;
    }

    public static Customer create(...) {
        requireNonNull(identification, "identification");
        requireNonNull(commercial, "commercial");
        requireNonNull(paymentMethod, "paymentMethod");
        // billingAddress and contact are optional — not checked.
        return new Customer(identification, ..., active);
    }

    private static <T> T requireNonNull(T value, String fieldName) {
        if (value == null) throw new InvalidCustomerException(fieldName);
        return value;
    }
}
```

The constructor moves from `private` (today) to `public` (this ADR).
`require()` checks move from the constructor body to the `create(...)`
factory.

### 3.5 Composite value objects

Composites (`CustomerAddress`, `CustomerIdentification`,
`CustomerCommercial`, `CustomerContact`, `CustomerPaymentMethod`) follow
the same shape:

- **Canonical constructor** is public, empty body, takes already-built
  sub-VOs. The mapper assembles them:
  ```java
  new CustomerAddress(
      new StreetType(rawT),
      new StreetName(rawN),
      ...,
      new City(rawCity),
      new PostalCode(rawPostalCode),
      new Country(rawCountryCode));
  ```
- **`create(String, String, ...)`** takes raw strings, builds sub-VOs
  via their `create(...)` factories, applies any aggregate-level
  invariants (e.g. `CustomerAddress.create` rejects
  `addressCountryCode == null` with `InvalidCustomerException`).

### 3.6 Deferred items

The items below are **deferred** to a future change. They are not
eliminated: the bridge's read path will use them. The `codpais` bug
that previously blocked them has been resolved (the column is now
vestigial — left at the DDL default `0`; no mapper writes to it).

- **`CustomerEntityDomainMapper`** (Entity → Domain) — Deferred. Powers
  the read path. Uses the canonical constructor bypass (`new X(raw)`,
  `new Composite(new SubVO(raw), ...)`) on every VO. Does **not**
  attempt to reconstruct fields that are not stored in the entity
  (e.g. `identification.countryCode`, `identification.vatNumber.country()`,
  `billingAddress`, `contact.phone.country()`); those end up `null` in
  the resulting `Customer` aggregate and propagate as `null` in the
  projected `CustomerDto`. Documented in the mapper's JavaDoc when the
  change lands.
- **`WingestCustomerGateway.findByCode`** real implementation —
  Deferred. Depends on the mapper above. When wired, returns
  `Optional<Customer>` populated via the bypass mapper; the use case
  projects it to `CustomerDto` via `CustomerMapper.toDto(...)`.
- **`CustomerEntityMapper.resolveCif`** `equalsIgnoreCase` fix —
  Optional. The DTO path always reaches `resolveCif` with a Country
  built via `Country.create(...)`, which normalises to upper-case. The
  bypass path can deliver a lowercase `Country.code()` and bypass
  `resolveCif` semantics; a one-character `equalsIgnoreCase` defends
  against that.

### 3.7 Read path: validation is deliberately relaxed

The read path (`CustomerEntityDomainMapper` + the future
`findByCode` use case) returns a `CustomerDto` to Datom for **field
confrontation**: Datom compares what Wingest holds against what Datom
itself holds. The `CustomerDto` returned by the read is **not
authoritative** — it is a snapshot, not a value Datom trusts to drive
business logic.

That asymmetry justifies the bypass's lack of validation: legacy rows
that pre-date an invariant, or rows whose on-disk shape would fail a
`create(...)` check today, must be loadable. A row with a blank `city`
or a malformed VAT must surface as a `CustomerDto.city = ""` or
`CustomerDto.vatNumber = "<raw>"`, not as a 500. Datom decides what to
do with the mismatch; the bridge's job is to surface it honestly.

### 3.8 Reload-after-UPSERT en el write path

El write path (`<Vendor><Module>Gateway.save()`) sigue una secuencia
fija cuando persiste vía Spring Data JPA con `@Id` no-null:

```
save(entity)             ← UPSERT (save → EntityManager.merge si @Id no-null)
findById(code)           ← reload
toDomain(reloaded, ...)  ← bypass mapper (§3.1 canonical constructor)
toDto(domain)            ← proyecta al DTO de respuesta
```

Implementación de referencia: `WingestCustomerGateway.persistAndProject(...)`.

**Por qué se hace el reload**:

1. **Audit timestamps + server-side defaults**. La entity que vuelve de
   `findById` lleva los timestamps (`updated_at`, etc.) y los defaults
   que el DDL o los triggers hayan aplicado. Si el adapter proyectara
   al DTO la entity de entrada, perdería esa información. Datom espera
   ver **lo que realmente quedó en Wingest**, no lo que el bridge le
   envió.

2. **Bypass mapper sobre el reload**. La fila recargada puede llevar
   valores sentinel de Wingest que la factory validada rechazaría
   (`empty strings`, `1900-01-01` para fechas, `0` para códigos) — por
   ejemplo, una columna recién insertada que aún no tiene valor
   definitivo. `CustomerEntityMapper.toDomain(reloaded, ...)` usa el
   canonical constructor bypass (§3.1) precisamente para tolerar
   esos valores.

3. **Reuso de la proyección resuelta en el write path**. El
   `PostalCodeProjection` (o cualquier proyección de lookup
   cross-module) ya se resolvió antes del `save()`. El reload NO la
   vuelve a pedir: el método `persistAndProject(...)` recibe la
   proyección como parámetro y la pasa al bypass mapper. Evita una
   segunda consulta al ERP Externo.

**Por qué el reload no es silencioso** (enmienda 2026-11-15):

`save()` con `@Id` no-null siempre emite UPSERT (UPDATE si existe,
INSERT si no). Por construcción, la fila debe existir tras el `save`.
Si `findById` devuelve `Optional.empty()`, eso es un bug del driver,
de la transacción, o de un trigger `INSTEAD OF` mal configurado — no
del flujo normal. El fallo **no** puede propagarse como un
`Optional.empty()` silencioso hasta el caller.

**Pero tampoco puede salir como una excepción cruda.** La redacción
original de este ADR (`orElseThrow(IllegalStateException)`) surfaceaba
el fallo como crash visible, pero esa excepción **escapa de la
taxonomía canónica** (ADR-058) y de los `@ExceptionHandler` de
`GlobalExceptionHandler`: el cliente recibía un 500 fuera del contrato
`ErrorResponse`.

Desde esta enmienda, el reload fallido es un **fallo técnico
canónico**: `WingestSqlExceptionTranslator.persistenceFailure(...)`
(ADR-056) lo produce como `Result.Error<TechnicalError.PersistenceFailure>`
— con el mismo formato de mensaje `<categoría>: <causa>` y la misma
línea de `log.error` que un fallo SQL — y el borde HTTP responde
**503 `technical_error`** con cuerpo `ErrorResponse`.

> **Aplicado a los cinco módulos** (enmienda 2026-11-15). `customer/`,
> `provider/` y `catalog/` devuelven `Result.Error<TechnicalError>`
> (puertos con `Result` sellado); `sales/` y `purchase/` lanzan
> `TechnicalFailureException` (idioma de excepción canónica, ADR-058),
> que el advice global traduce al mismo **503 `technical_error`**.
> Ningún gateway de Wingest lanza ya una excepción cruda por un reload
> fallido.
>
> La misma enmienda sustituye las dos `IllegalStateException` crudas
> restantes de `sales/` (`update` sobre una nota que el ERP no tiene →
> `SalesNoteNotFoundException`, 404; reconciliación incompleta →
> `TechnicalFailureException`, 503) y de `purchase/` (reconciliación
> incompleta → `TechnicalFailureException`, 503).

**Por qué no se hace un UPSERT explícito**: Spring Data JPA ya da
UPSERT semantics con `save()` cuando el `@Id` es no-null
(`EntityManager.merge`). Reescribir esto con un `@Query` nativo
pierde la portabilidad H2 ↔ MSSQL que da JPA y duplica lógica que el
framework ya aporta. La decisión completa sobre UPSERT semantics y
por qué no se introduce `@Version` / `@Lock(PESSIMISTIC_*)` vive en
[ADR-012](./ADR-012-jpa-upsert-natural-pk.md) §3.

**Cuándo NO aplicar este patrón**:

- **Read path puro** (`findByCode(...)`): el reload ES el read. No
  hay write previo. No se aplica el patrón.
- **Adapters sin lookups cross-module**: el reuso de proyección no
  aplica. Pero el reload sí (para audit timestamps + defaults).
- **Adapters sin round-trip fields**: idéntico al anterior.

> **Convención fijada por aquí**: cualquier futuro
> `<Vendor><Module>Gateway.save()` que use Spring Data JPA con `@Id`
> no-null replica este flujo. Los detalles concretos (qué
> proyección se reutiliza, qué entity se recarga) los decide cada
> adapter.

## 4. Migration

For every VO in scope:

1. **TDD red**: add a `BypassConstruction` `@Nested` test class with
   `new X(null) succeeds`, `new X("") succeeds` (and analogous for
   numeric / format-validated VOs).
2. **TDD green**: empty the compact ctor body; move the validation to
   `create(...)` if not already there.
3. **TDD refactor**: existing `ValidatedConstruction` tests must remain
   green without modification.

For `Customer`:

1. Add `new Customer(null, null, null, null, null, null, null, true)`
   bypass test.
2. Move `require()` calls from the private constructor body to
   `create(...)`. Change constructor visibility from `private` to
   `public`.

For `CustomerMapper.toDomain(...)`:

- Mechanical rename: every `new X(raw)` becomes `X.create(raw)`. The
  rename must preserve the existing test surface
  (`CustomerMapperTest`).

For the package-info files:

- `shared/domain/valueobjects/package-info.java` and
  `customer/domain/valueobjects/package-info.java` replace the
  current "validation lives ONLY in compact constructors or factory
  methods" paragraph with a description of the two paths and the
  trim-responsibility rule.

## 5. Consequences

### Positive

- A relaxation of any VO invariant (e.g. `Country` accepting 3-letter
  codes for legacy rows) cannot crash reads of historical data.
- The contract is uniform across 32 VOs and the aggregate: every
  reviewer can identify which path a call site uses by reading one
  keyword (`new` vs `.create(`).
- The mapper becomes the single point that knows the data shape of
  the external ERP (Wingest fixed-length `char(N)` padding, etc.) —
  the VO stays a pure value.

### Negative

- A `Customer` instance built via the canonical constructor may carry
  `null` sub-VOs. Downstream code that does
  `customer.identification().code().value()` without a null check will
  NPE. The mitigation is the same as today: the use case catches
  `NullPointerException` and treats it as a corruption signal. The
  bypass path exists precisely so that signal does NOT fire on
  intentional relaxation.
- The VO is no longer self-validating on construction. A future
  contributor who constructs a VO outside a mapper can produce an
  invalid instance. Mitigation: code review (§3.3), and the ADR
  itself is the barrier against re-introducing validation in the
  canonical ctor.

### Neutral

- `Customer` aggregate equality stays based on the natural identifier
  (the `code` in `CustomerIdentification`) — unchanged. Two customers
  built via different paths but representing the same business
  entity remain equal.
- The DTO → Domain mapper behaviour is unchanged (it already routed
  through `create(...)` for VOs that had it; the few calls that used
  `new X(raw)` directly are renamed to `X.create(raw)`).
- The Domain → Entity mapper (`CustomerEntityMapper`) is unchanged —
  it reads VOs and projects them; it never instantiates them.

## 6. Verification

After all VOs are migrated:

```bash
./mvnw -pl shared test           # 22 VOs new bypass tests + existing
./mvnw -pl customer test         # 10 VOs + Customer aggregate + CustomerMapper
./mvnw verify                    # integration with Testcontainers
```

The bypass contract for every VO is locked in by a `@Nested`
`BypassConstruction` test class. Any future change that re-introduces
validation in the canonical constructor must break these tests and
trigger an ADR revision.

---

## 7. Amendment (2026-11-09): the construction path as an explicit parameter

The two paths are not only a convention about *which* constructor a mapper
calls — the choice between them can be a **runtime decision**. The purchase
note flows make it explicit.

`purchase/` builds the same `PurchaseNote` aggregate in two flows:

| Flow | Construction | Why |
|---|---|---|
| Synchronization (`SyncPurchaseNoteUseCase`) | `PurchaseNote.create(...)` (validated) | A taxable base that does not match the sum of the lines is a **payload to reject** (422). |
| Audit (`AuditPurchaseNoteUseCase`, `AuditPurchaseNoteBatchUseCase`) | `new PurchaseNote(...)` (canonical bypass) | The very same mismatch is a **discrepancy to report**, not a payload to reject (ADR-045 §2.10). |

Before this amendment the choice was hidden in two overloads of
`PurchaseNoteCommandMapper.toDomain(...)` — one per command type — and that
forced the payload types themselves to be duplicated: a Sync copy and an
Audit copy of the same note, byte for byte. The amendment makes the choice a
**parameter** of a single mapper method:

```java
public enum Construction { VALIDATED, BYPASS }

public static PurchaseNote toDomain(PurchaseNoteCommand command, Construction construction)
```

Three consequences:

1. **The payload types are no longer duplicated.** The sync and the audit
   flows share one HTTP DTO and one application command. The flow is a *use*
   of the payload, not its identity.
2. **The construction path is declared by the use case that owns the flow**,
   not inferred from the name of a type.
3. **No third construction path is introduced.** `PurchaseNote.ofBypass(...)`
   was considered and **rejected**: §3.1 already states that the canonical
   constructor *is* the bypass, and that aliases (`fromStorage`, `rehydrate`,
   `unsafe`, `bypass`) are over-decoration. The bypass stays
   `new PurchaseNote(...)`.

The value objects inside the aggregate are still built with their validated
factories in **both** flows, so an absent amount or a blank product code
remains a malformed payload in the audit as well; only the aggregate-level
invariants (empty lines, base versus sum of the lines) are relaxed by the
bypass.

Tracking: [`odd/tasks/task-07-purchase-payload-command-unification.md`](../../../odd/tasks/task-07-purchase-payload-command-unification.md).

> **Note (2026-11-17).** [ADR-067](./ADR-067-payload-canonico-albaran-compra-dto-unico.md)
> unified the two payload types of this section into one: the canonical payload of the
> purchase note is now the single `PurchaseNoteDto`, and the method that carries the
> construction policy is `PurchaseNoteDtoMapper.toDomain(PurchaseNoteDto dto, Construction
> construction)` — an instance method of a bean of the capability, not a static utility. The
> **rule of this section is unchanged**: the construction path is an explicit parameter, the
> use case that owns the flow declares it, and there is no third construction path.

## 8. Amendment (2026-11-09): read-path bypass discipline

Every module's rehydration path — the mapper that turns an already
persisted Wingest row (Entity) back into the domain — must build its value
objects with the **canonical constructor**, never with a validated factory.
§3.1 already states that the canonical constructor *is* the bypass; this
amendment fixes the rule as an obligation of every read path and enumerates
the points that were still using a validated factory.

### 8.1 The rule

> A legacy row must never make the read throw.

A row that was legal when it was written cannot mutate to satisfy an
invariant introduced later, and the bridge is stateless (ADR-001 §2.2): it
cannot repair it either. So the rehydration path carries the persisted
value **verbatim** and lets Datom decide what to do with the mismatch
(§3.7). The validated factories (`X.create(...)`, `X.of(...)`) stay on the
**DTO → Domain** path only.

### 8.2 The eight points fixed by TASK-20

| Module | Point | Was | Now |
|---|---|---|---|
| `sales` | `SalesNoteShippingMapper` — `PESO` | `Weight.create(...)` | `new Weight(...)` |
| `sales` | `SalesNoteShippingMapper` — `IMPPOR` / `GASFINDIV` | `Amount.create(...)` | `new Amount(...)` |
| `sales` | `SalesNoteTotalsMapper` — `NETO` / `TOTFAC` / tramos | `Amount.create(...)` | `new Amount(...)` |
| `sales` | `SalesNoteTotalsMapper` — `TANIRPF` | `WithholdingRate.of(...)` | `new WithholdingRate(...)` |
| `sales` | `SalesNoteCommercialConditionsMapper` — `PRIPAG` / `NUMPAG` | `PaymentIntervalDays.create(...)`, `NumberOfPayments.create(...)` | `new PaymentIntervalDays(...)`, `new NumberOfPayments(...)` |
| `customer` | `PaymentMethodMapper` — `PRIPAG` / `NUMPAG` | `PaymentIntervalDays.create(...)`, `NumberOfPayments.create(...)` | `new PaymentIntervalDays(...)`, `new NumberOfPayments(...)` |
| `provider` | `ProviderPaymentMethodMapper` — `PRIPAG` / `NUMPAG` | `PaymentIntervalDays.create(...)`, `NumberOfPayments.create(...)` | `new PaymentIntervalDays(...)`, `new NumberOfPayments(...)` |
| `shared` | `PaymentConditionsColumnTranslator.paymentDays(...)` — `DIAPAG1` / `DIAPAG2` | `PaymentDays.of(...)` | `new PaymentDays(List.of(new PaymentDay(d)))` |
| `shared` | `CountryProjectionResolver.toCountry(...)` — alpha-2 | `CountryCode.create(...)` | `new CountryCode(...)` |

The write paths are untouched: `intervalDaysColumn(...)` /
`numberOfPaymentsColumn(...)`, `PaymentDays.of(...)` on the DTO → Domain
path and the `CountryCode.create(...)` of the DTO → Domain mappers keep
validating, so a malformed payload from Datom is still rejected (422).

### 8.3 The payment days representation

`PaymentDays.of(...)` sorted, de-duplicated and range-checked its input.
The bypass keeps the **column order** (`DIAPAG1` then `DIAPAG2`), keeps a
**repeated day repeated** and keeps a day **outside 1..31** as it is: no
day is dropped, none is reordered, and the read never throws. This is the
semantics the canonical constructor already documents
(`shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/payment/PaymentDaysTest.java`).

### 8.4 The normalisation that stays in the mapper

Bypassing `CountryCode.create(...)` also bypasses its `trim()` +
`uppercase()` normalisation, so the mapper keeps it: normalisation of a
persisted column is the mapper's job (§3.2), validation is the value
object's job (§2 of the `vo-construction` skill).

Tracking: [`odd/tasks/task-20-read-path-bypass-and-category-code.md`](../../../odd/tasks/task-20-read-path-bypass-and-category-code.md).
