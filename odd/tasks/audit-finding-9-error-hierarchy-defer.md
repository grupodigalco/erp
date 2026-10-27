---
id: audit-finding-9-error-hierarchy-defer
module: transversal
title: "Audit finding #9 — sealed error hierarchy duplication"
status: deferred
updated: 2026-10-27
rf: none
---

# Tracking: Audit finding #9 — sealed error hierarchy duplication

> **Status:** DEFERRED (formal re-evaluation 2026-10-06 of the §5.3 deferral in ADR-013).
> **Owner:** unassigned (no work scheduled until a re-opening trigger fires).
> **Parent ADR:** [`ADR-013 §5.4`](../docs/architecture/adr/ADR-013-customer-sync-use-case-orchestration.md#54-audit-pass-4--hallazgo-9-re-evaluación-de-la-jerarquía-de-errores-2026-10-06).

## Objective

Re-evaluate, against the actual code in HEAD, the audit pass 4 finding #9
("duplicación estructural de tipos de error entre `shared` y `customer`") and
record the decision to defer the unification of the four sealed error
hierarchies until the second business consumer materialises.

## Problem (audit claim)

Four sealed interfaces with structurally identical three-branch shape
(`NotFound` + `Validation(String)` + `Technical(String)`) coexist across
`shared/` and `customer/`:

| File | Permits | Role |
|------|---------|------|
| `shared/.../usecase/PostalCodeError.java` | `NotFound()`, `Validation(String)`, `Technical(String)` | lookup use case error type |
| `shared/.../usecase/PaymentMethodError.java` | **`NotFound(String name)`**, `Validation(String)`, `Technical(String)` | lookup use case error type |
| `customer/.../usecase/ErrorSincronizacion.java` | `NotFound()`, `ValidationError(String)`, `TechnicalError(String)` | sync use case error type |
| `customer/.../ports/TechnicalError.java` | (mono) `PersistenceFailure(String message)` | persistence port error type |

Audit claim: DRY violation + redundant translation layers between supported cases
and infrastructure.

## Why the unification is NOT done now

### 1. The hierarchies are NOT structurally identical

- `PaymentMethodError.NotFound(String name)` carries payload that
  `SyncErrorMapper.fromPaymentMethodError` consumes verbatim to compose the
  customer-facing message:
  `"ERP Externo no tiene forma de pago '" + n.name() + "'"`.
  Flattening the four hierarchies under a common parent would lose this
  observability hook unless we parameterise the parent on `NF`, which
  propagates the generic through every `Result<T, E>` in the codebase and
  breaks the exhaustive switches that already compile cleanly.
- `PostalCodeError.NotFound()` is parameterless — the contextual message
  needs `Country` from the caller, which is not in scope of the error type.
- `ErrorSincronizacion.NotFound()` is a **dead branch in production**: the
  orchestrator translates every `*Error.NotFound` into
  `ErrorSincronizacion.ValidationError` (the 4xx semantics for the HTTP
  endpoint is "validation failure on a lookup", per ADR-009 §"validación en
  adapter" spirit). The branch exists only so the controller switch can map
  it to `ResponseEntity.notFound().build()` defensively (the test
  `CustomerControllerSyncTest:176` exercises this path).
- `TechnicalError.PersistenceFailure` is **mono-case** — persistence can only
  fail technically; there is no `NotFound` or `Validation` variant because
  the port semantics do not admit them.

### 2. No polymorphic consumer justifies a common parent

A consumer that needs to dispatch over the union of the four hierarchies
would be the only justification for a shared sealed supertype. None exists:

- `CustomerController.toHttpResponse(ErrorSincronizacion)` — switch over
  `ErrorSincronizacion` only.
- `SyncCustomerUseCaseImpl.resolvePaymentMethod(...)` — switch over
  `PaymentMethodError` only.
- `SyncCustomerUseCaseImpl.resolvePostalCode(...)` — switch over
  `PostalCodeError` only.
- `SyncCustomerUseCaseImpl.execute(...)` — switch over `Result.Ok` /
  `Result.Error`, not over the error hierarchies directly.
- `WingestCustomerGateway.save(...)` — switch over `Result.Ok` /
  `Result.Error<TechnicalError>`.

A hypothetical `IntegrationError permits PostalCodeError, PaymentMethodError,
ErrorSincronizacion, TechnicalError` would be declared but never used as the
type of any field, parameter, or return value. Dead type declaration.

### 3. Unification breaks exhaustiveness in places that already compile

Every `switch` in HEAD on a sealed error type relies on the compiler's
exhaustiveness guarantee to forbid `default` clauses and unchecked casts.
Lifting the four to a common parent would force every `switch` to either:

- Widen the bound (`switch (SomeError e)` no longer compiles against the parent),
  or
- Add `default` arms (loses the audit finding #7/N1 fix that removed
  `instanceof`+cast in favour of sealed-type switches), or
- Carry the parent's generic through every `Result<T, E>` (chain reaction in
  `SyncCustomerUseCaseImpl`, `CustomerController`, all use cases in
  `shared/`, etc.).

The cost is structural and the benefit is purely cosmetic (four 4-line
declarations collapse to one parent declaration).

### 4. The DRY win is local and small

The two switches in `customer/.../mapper/SyncErrorMapper.java` repeat:

```java
case X.Validation v -> new ErrorSincronizacion.ValidationError(v.message());
case X.Technical t -> new ErrorSincronizacion.TechnicalError(t.message());
```

Three lines × two methods = six lines of repetition. The previous refactor
(`odd/tasks/wingest-customer-gateway-save-refactor.md` §R4) already evaluated
this and accepted it as "the natural unit of DRY at this granularity":
collapsing the two switches into one generic mapper requires a
`Function<NotFoundVariant, String>` parameter per type — more complex, not
simpler. The repetition is structural to having two lookup use cases with
distinct `NotFound` payloads; it is not eliminable without unifying the
payloads, which is the same problem stated differently.

## Deferral triggers (re-open when any fires)

The deferral recorded in ADR-013 §5.3 is still in force. This tracking task
exists so a future session does not re-litigate the decision without the
context. The ADR is re-opened (and this entry moves to "Open") when **any**
of the following becomes true:

1. `provider/` (RF-5) materialises its `SyncProviderUseCaseImpl` and the
   resulting `SyncErrorMapper` replica of `Validation → ValidationError;
   Technical → TechnicalError` reaches **the third copy** of the pattern
   (then the repetition becomes the design pressure, not local cost).
2. A third business module (`catalog/`, `sales/`, `purchasing/`) needs its
   own orchestration error hierarchy with the same shape, and the
   `Result<T, E>` consumers of all three modules can be widened to a common
   `E` without losing exhaustiveness.
3. A cross-cutting component (e.g. an `HealthIndicator` that reports lookup
   + persistence failures under a single HTTP map) needs to dispatch
   polymorphically over the union. **Until then, no consumer.**

## Out of scope (not in this tracking task)

- Removing the dead `ErrorSincronizacion.NotFound()` branch — requires a
  product decision (does `/api/customers/sync` ever legitimately return 404,
  or are all "not found" folded into 422 via `ValidationError`?). Track
  separately when the decision is made. The current branch is harmless
  (defensive controller switch) and removing it is a destructive change to
  the use case public API.
- ~~Renaming `ErrorSincronizacion` to a module-neutral name. The name is
  intentional (Spanish for "sync error"); renaming to e.g.
  `ModuleSyncError` is a wash in expressivity and breaks tests + ADR
  cross-refs.~~ **RESUELTO 2026-10-27 por
  [ADR-024](../../docs/architecture/adr/ADR-024-english-only-codebase-language-convention.md)
  y `odd/tasks/codebase-language-consistency.md`**: el owner rechazó el
  argumento ("el nombre es intencional") al fijar la convención de idioma del
  codebase. El tipo se renombró a `CustomerSyncError` (`customer/`) y
  `ProviderSyncError` (`provider/`), siguiendo el precedente ya establecido por
  `catalog/` → `ProductSyncError`. El nombre es *module-scoped*, no
  *module-neutral*: cada módulo conserva su copia y su vocabulario local, tal
  y como argues §"Por qué diferir la unificación ahora". Lo que este ADR
  difiere — la **promoción** de las jerarquías a `shared/` — sigue exactamente
  igual de diferido.
- Promoting `TechnicalError` (customer port) to `shared/`. Per ADR-013 §5.3
  the trigger is the second persistence-adapter caller (e.g. the next
  `<Vendor>CustomerGateway` or `SqlpymeCustomerGateway` with its own
  `PersistenceFailure`-class shape). Until then, single caller, local scope.
- Any Java code change to the four sealed types. This tracking task is
  **document-only**.

## Verification (when this task is created)

- [x] `mvn compile` — no Java change, sanity green.
- [x] `mvn -pl shared,customer test` — sanity green; no test edits.
- [x] ADR-013 §5.4 cross-linked from this entry.
- [x] AGENTS.md §3 honoured: rationale lives in ADR + odd/tasks, NOT in code
      comments on the four sealed types.

## Re-evaluation checklist (when a trigger fires)

Before reopening ADR-013 §5.4:

1. Confirm the new consumer's error hierarchy has the same `NotFound` +
   `Validation + Technical` shape (not a new variant like `Conflict` or
   `Unauthorized`).
2. Confirm the new consumer needs to dispatch polymorphically over the
   union (not just coexist with the existing ones).
3. Re-evaluate the `PaymentMethodError.NotFound(name)` payload question:
   does the new consumer also carry a payload in `NotFound`, or is it
   parameterless? If both, `ModuleError<NF>` is back on the table. If
   mixed, prefer keeping the hierarchies separate.
4. Draft a §6 design that specifies: parent name + permit list, the
   generic-parameter story (if any), the new location in `shared/`, the
   migration steps for each existing hierarchy, and the exhaustive-switch
   updates needed in `CustomerController`, `SyncCustomerUseCaseImpl`,
   `SyncErrorMapper`, and the test mocks.

## Commit message

```
docs(adr): defer audit #9 sealed error hierarchy unification (ADR-013 §5.4)
```

(No commit performed by the agent per AGENTS.md §9. The user inspects the
staged diff and authorises the commit explicitly.)

## Skill resolution

| Skill loaded | Used for | Helped? |
|--------------|----------|---------|
| `clean-architecture` | §3 port vs adapter boundary (`TechnicalError` stays in `customer/application/ports/`); §1 dependency direction (no upward leak from `shared/` to `customer/`) | Yes — confirmed no architectural rule forces the unification. |
| `vo-construction` | §3.8 two-path VO construction (analogous two-path rationale: lookup returns validated VO; lookup error carries payload verbatim) | Partial — the `NotFound` payload discussion is structurally similar to the VO `create(...)` vs bare `new X(...)` discussion. |

No AGENTS.md or ADR content was duplicated in code; the rationale lives here
and in the ADR.