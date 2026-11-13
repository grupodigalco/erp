---
id: task-11-http-error-contract-standardization
module: transversal
title: "TASK-11: cuerpo de error canónico (ErrorResponse) y política HTTP 400/422 uniforme"
status: closed
updated: 2026-11-09
rf: RF-1, RF-2, RF-3, RF-4, RF-5, RF-6, RF-7, RF-8
---

# Tracking: TASK-11 — un único cuerpo de error y una única política de status HTTP

> **Scope:** `shared/.../infrastructure/http/ErrorResponse.java` (nuevo),
> `shared/.../domain/exception/MalformedPayloadException.java` (nuevo), los nueve
> controllers REST, el caso de uso de sincronización de `purchase/` y sus value objects.
> **Reference:** auditoría SOLID & DRY (TASK-11), ADR-046 §2.7 (semántica HTTP del
> bridge), `swagger-contracts` §3 y §6 (un error lógico no puede tener dos formas),
> `clean-architecture` §4 (la capa HTTP es la que conoce los status).
> **Out of scope:** un `@RestControllerAdvice` global (ver §"Fuera de alcance" más abajo).

## Objective

Que **todo** error que el bridge devuelve por HTTP tenga:

1. **un solo cuerpo** — `{"error": "...", "message": "..."}` — y
2. **un solo criterio de status** — 400 para payload malformado, 422 para invariante de
   negocio —

sin que el lector del contrato tenga que recordar qué módulo usa qué forma.

## Problem

### 1. Dos formas de cuerpo de error

| Módulos | Forma | 503 / 404 |
|---|---|---|
| `customer`, `provider`, `catalog` | `Map<String,Object>` con `LinkedHashMap` | **cuerpo vacío** (`ResponseEntity.status(503).build()`) |
| `sales`, `purchase` | `Map<String,Object>` con `LinkedHashMap` | cuerpo JSON |

Seis controllers construyen el mismo mapa a mano, cada uno con su propia copia de la
función privada `errorResponse(status, error, message)`. El resultado es que un 503 de
`customer` y un 503 de `sales` tienen **cuerpos distintos**: uno vacío, otro con JSON. El
cliente de Datom tiene que ramificar por módulo.

### 2. Dos políticas de status para el mismo defecto

| Defecto | `sales` sync | `sales` delete | `purchase` sync | `purchase` delete/audit |
|---|---|---|---|---|
| Ejercicio inválido (`InvalidExerciseException`) | **422** | 400 | **422** | 400 |
| Número de albarán inválido | **422** | 400 | **500** (`IllegalArgumentException` sin capturar) | 400 |

ADR-046 §2.7 fija la política del bridge:

| Defecto | Status |
|---|---|
| JSON malformado o fecha con formato inválido | **400** |
| Rango invertido | **400** |
| Payload de albarán malformado (ejercicio, importe, línea) | **400** |
| Regla de negocio violada | **422** |

El mismo defecto estructural (un ejercicio con 3 dígitos) devuelve 400 en el endpoint
DELETE y 422 en el endpoint POST **del mismo módulo**. Y en `purchase` sync, un número de
albarán no positivo ni siquiera se captura: `PurchaseNoteNumber.create` lanza
`IllegalArgumentException` y el controller no lo captura → **500**.

## Why

- **`swagger-contracts` §6 (anti-patrón)**: "Different status codes for the same error in
  different controllers — Datom's typed client sees two different error shapes for one
  logical failure". Es exactamente lo que pasa hoy.
- **DRY**: seis copias de un `LinkedHashMap` de dos entradas. Un record lo sustituye por
  una línea.
- **La clasificación 400/422 no puede depender de la lista de clases de excepción** que
  cada controller recuerda: es una regla de negocio de la frontera HTTP, y necesita **una
  casa**. Hoy está implícita en el orden de los `catch` de cada controller.

## Design decisions

1. **El cuerpo canónico es un record en `shared/infrastructure/http/`.**

   ```java
   package com.digalco.erp.shared.infrastructure.http;

   public record ErrorResponse(String error, String message) {
   }
   ```

   Vive junto a `ResultMapper` (el otro artefacto HTTP compartido) y lo consumen los nueve
   controllers. **No** lleva anotaciones de springdoc: `shared/` no depende de springdoc
   (ver `shared/pom.xml`); la documentación del esquema va en el **uso**, con
   `@Content(schema = @Schema(implementation = ErrorResponse.class))` en cada
   `@ApiResponse` de los controllers, que sí tienen springdoc.

2. **La regla 400/422 se hace explícita en el tipo, no en la lista de `catch`.**

   Se introduce un marcador en el dominio compartido:

   ```java
   package com.digalco.erp.shared.domain.exception;

   public abstract class MalformedPayloadException extends DomainException {
       protected MalformedPayloadException(String message) { super(message); }
   }
   ```

   `MalformedPayloadException` = "el payload está mal formado: no se puede interpretar".
   `DomainException` (sin marcar) = "el payload se entiende, pero viola una invariante".

   Se reparentan como `MalformedPayloadException` las excepciones **de formato de
   sobre-envoltura**, que son las que el enunciado de la tarea nombra:

   | Excepción | Motivo |
   |---|---|
   | `shared/.../valueobjects/fiscal/InvalidExerciseException` | "must have 2 or 4 digits" — formato |
   | `shared/.../valueobjects/identity/InvalidCodeException` | el código debe ser > 0 — formato |
   | `shared/.../valueobjects/money/InvalidAmountException` | importe ilegal — formato |
   | `shared/.../valueobjects/fiscal/InvalidIntrastatCodeException` | código fuera del catálogo — formato |
   | `shared/.../domain/exception/InvalidProductSkuException` | formato del SKU — formato |
   | `sales/.../domain/exception/InvalidSalesNoteValueException` | valor de campo inválido — formato |
   | `sales/.../domain/exception/InvalidSalesNoteException` | campo obligatorio ausente — formato |

   **No** se reparentan las de invariante de negocio: `InvalidWithholdingRateException`,
   `InvalidVatRegimeException`, `InvalidPaymentDaysException`, `InvalidCountryException`,
   `InvalidEmailException`, `InvalidPhoneNumberException`, `InvalidNameException`,
   `InvalidCustomerException`, `InvalidProviderException`, `InvalidProductException`,
   `PaymentMethodCodeTooLongException` (ADR-009: campo round-trip que excede la
   capacidad → **422**), y las de "no encontrado" / "ya facturado" (404 / 409).

   > **Consecuencia buscada**: en `customer`, `provider` y `catalog` **no cambia nada**,
   > porque sus casos de uso capturan `DomainException` y lo mapean a
   > `XSyncError.ValidationError` → 422. El marcador sólo cambia el comportamiento en
   > `sales` y `purchase`, donde el error llega crudo al controller.

3. **Cada controller captura el marcador antes que la base.**

   ```java
   } catch (MalformedPayloadException e) {
       return errorResponse(HttpStatus.BAD_REQUEST, "validation", e.getMessage());
   } catch (DomainException e) {
       return errorResponse(HttpStatus.UNPROCESSABLE_CONTENT, "validation", e.getMessage());
   }
   ```

   El código de error del cuerpo es `"validation"` en ambos casos (ADR-046 §2.7): **lo
   que distingue el 400 del 422 es el status, no el código**. El status ya dice "esto es
   un problema de estructura" frente a "esto es un problema de negocio".

4. **`purchase` necesita una variante de error propia, porque su caso de uso se traga la
   excepción.**

   `SyncPurchaseNoteUseCase.execute` captura `DomainException | IllegalArgumentException`
   y devuelve `PurchaseNoteSyncError.DomainValidationError` — el 400 se perdería dentro
   del caso de uso. Se añade:

   ```java
   record MalformedPayload(String message) implements PurchaseNoteSyncError { }
   ```

   y el caso de uso distingue: `MalformedPayloadException` → `MalformedPayload` (400);
   `DomainException` → `DomainValidationError` (422).

5. **`PurchaseNoteNumber.create` deja de lanzar `IllegalArgumentException`.**

   Es la razón del **500** en `purchase` sync: el `catch (IllegalArgumentException e)` de
   los controllers de delete/audit lo tapa, pero el de sync no. Se convierte en una
   excepción de dominio malformada (`InvalidPurchaseNoteValueException`, espejo de
   `InvalidSalesNoteValueException`), de modo que **ningún `IllegalArgumentException` crudo
   puede escapar a la frontera HTTP como un 500**.

6. **Los seis builders `Map` se sustituyen por `ErrorResponse`.** Cada controller pasa a
   emitir `new ErrorResponse(error, message)`. El cuerpo resultante es **idéntico byte a
   byte** al que se devuelve hoy (`{"error": ..., "message": ...}` en ese orden), así que
   los clientes de Datom no se rompen: sólo se elimina la duplicación.

7. **`customer`, `provider` y `catalog` dejan de devolver cuerpos vacíos.** El 503
   (`TechnicalError`) pasa a devolver `ErrorResponse("technical_error", message)`. El
   código `"technical_error"` es nuevo en el contrato y sustituye al 503 sin cuerpo.

8. **Los `@ApiResponse` declaran el esquema del cuerpo de error** con
   `@Content(schema = @Schema(implementation = ErrorResponse.class))`, de modo que el
   OpenAPI que lee Datom describe el cuerpo y no sólo el status.

## Scope (autorizado)

**Nuevo en `shared/`:**
- `shared/.../infrastructure/http/ErrorResponse.java`
- `shared/.../domain/exception/MalformedPayloadException.java`

**Se modifican:**
- los siete ficheros de excepción listados en la decisión 2 (reparentado).
- `purchase/.../domain/exception/InvalidPurchaseNoteValueException.java` (nuevo) y
  `purchase/.../domain/model/vo/PurchaseNoteNumber.java`.
- `purchase/.../application/error/PurchaseNoteSyncError.java` (variante `MalformedPayload`).
- `purchase/.../application/usecase/SyncPurchaseNoteUseCase.java` (distinción 400/422).
- los nueve controllers REST de catalog, customer, provider, sales y purchase.
- los tests de controller y de caso de uso afectados.
- `docs/architecture/adr/ADR-050-http-error-contract-standardization.md` (nuevo).

**Fuera de alcance (decisión consciente):**
- Un `@RestControllerAdvice` global que unifique también los errores de Bean Validation
  (`@Valid`) y de JSON malformado. Hoy esos los produce Spring con su `ProblemDetail`
  por defecto. Añadirlo exigiría que **todos** los contextos de test de módulo lo
  escaneen (los slice tests escanean sólo su propio paquete), y crearía una divergencia
  entre el contexto de test y el de producción. Queda anotado como seguimiento en
  §"Next step".

## Checklist

- [ ] T-01 `ErrorResponse` en `shared/infrastructure/http/` + test
- [ ] T-02 `MalformedPayloadException` en `shared/domain/exception/` + test
- [ ] T-03 Reparentar las siete excepciones de formato
- [ ] T-04 `PurchaseNoteNumber` deja de lanzar `IllegalArgumentException`
- [ ] T-05 `PurchaseNoteSyncError.MalformedPayload` + `SyncPurchaseNoteUseCase` distingue
- [ ] T-06 Los seis builders `Map` → `ErrorResponse`
- [ ] T-07 503 con cuerpo `technical_error` en catalog, customer y provider
- [ ] T-08 `catch (MalformedPayloadException)` → 400 en sales y purchase
- [ ] T-09 `@Content(schema = @Schema(implementation = ErrorResponse.class))` en los
      `@ApiResponse`
- [ ] T-10 Suite completa en verde
- [ ] T-11 ADR-050 creada
- [ ] T-12 Feature document en `status: closed` + índice `odd/README.md` actualizado

## Acceptance criteria

1. `shared/.../infrastructure/http/ErrorResponse.java` existe y es un `record` con
   exactamente los componentes `String error` y `String message`.
2. No queda ningún `Map<String, Object>` ni `LinkedHashMap` en los nueve controllers.
3. Ningún controller devuelve un `ResponseEntity` con cuerpo vacío por un fallo de
   negocio o técnico (los 204 de los DELETE siguen sin cuerpo: es su contrato).
4. Un ejercicio inválido devuelve **400** con cuerpo `{"error":"validation", ...}` en los
   cuatro endpoints de `sales`/`purchase` que aceptan un ejercicio.
5. Un `DomainException` de negocio (p. ej. `SalesNoteCustomerNotFoundException`) sigue
   devolviendo **422** con `{"error":"customer_not_found", ...}`.
6. Un `TechnicalError` devuelve **503** con `{"error":"technical_error", ...}`.
7. `./mvnw test` en verde en los 9 módulos.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw test
```

## Progress

- [x] T-01 `ErrorResponse` en `shared/infrastructure/http/` + test (`ErrorResponseTest`)
- [x] T-02 `MalformedPayloadException` en `shared/domain/exception/` + test (`MalformedPayloadExceptionTest`)
- [x] T-03 Reparentadas las excepciones de formato (5 en `shared/`, 2 en `sales/`, 1 nueva en `purchase/`)
- [x] T-04 `PurchaseNoteNumber` y las demás guardas de forma de `purchase` dejan de lanzar `IllegalArgumentException`
- [x] T-05 `PurchaseNoteSyncError.MalformedPayload` + `SyncPurchaseNoteUseCase` distingue 400 de 422
- [x] T-06 Los seis builders `Map` → `ErrorResponse` (nueve controllers)
- [x] T-07 503 con cuerpo `technical_error` en catalog, customer y provider
- [x] T-08 `catch (MalformedPayloadException)` → 400 en sales y purchase
- [x] T-09 `@Content(schema = @Schema(implementation = ErrorResponse.class))` en los `@ApiResponse` que el bridge produce con ese cuerpo
- [x] T-10 Suite completa en verde (`./mvnw test` y `./mvnw verify` con la capa IT)
- [x] T-11 ADR-050 creada
- [x] T-12 Feature document en `status: closed` + índice `odd/README.md` actualizado

## Evidencia

**Criterios de aceptación (comprobados sobre el árbol de trabajo):**

```
$ grep -rn "LinkedHashMap\|Map<String" */src/main/java --include="*.java" | grep -i controller
(sin resultados — ningún controller construye ya el cuerpo a mano)

$ grep -rn 'responseCode = "404"' */src/main --include="*.java"
purchase/.../PurchaseNoteDeleteController.java:53   @ApiResponse(responseCode = "404", ...)
sales/.../SalesNoteDeleteController.java:51         @ApiResponse(responseCode = "404", ...)
(exactamente 2: los dos 404 REALES de los endpoints DELETE)
```

**Verificación del reactor completo** (`./mvnw test`):

```
test-support 47 | shared 1074 | customer 489 | provider 435 | catalog 142
sales 779 | purchase 183 | app 98
[BUILD SUCCESS] — 3247 tests, 0 fallos, 0 errores
```

**Verificación con la capa IT** (`./mvnw verify`, SQL Server real vía Testcontainers):

```
shared 51 IT | customer 31 IT | provider 30 IT | catalog 8 IT | sales 43 IT | purchase 13 IT
[BUILD SUCCESS] — 176 tests de integración, 0 fallos
```

**Status movidos de 422 a 400** (payload malformado), verificados por los tests que los fijan:

| Endpoint | Defecto | Antes | Ahora |
|---|---|---|---|
| `POST /api/sales-notes/sync` | ejercicio inválido | 422 | **400** |
| `POST /api/sales-notes/sync` | valor de campo inválido | 422 | **400** |
| `POST /api/sales-notes/audit` | ejercicio inválido | 422 | **400** |
| `POST /api/sales-notes/audit/batch` | rango invertido | 422 | **400** |
| `POST /api/purchase-notes/sync` | código no positivo | 422 | **400** |
| `POST /api/purchase-notes/audit` | código no positivo | 422 | **400** |
| `POST /api/purchase-notes/sync` | número de albarán no positivo | 422 | **400** |

Siguen en **422** los invariantes de negocio (referencia inexistente, albarán ya facturado → 409,
base imponible descuadrada, código de forma de pago que excede el cap del ERP).

## Next step

1. **Un `@RestControllerAdvice` global** para que el 400 de `@Valid` y el JSON malformado devuelvan
   también un `ErrorResponse` en lugar del `ProblemDetail` de Spring (decisión consciente de
   dejarlo fuera de alcance; requiere que los contextos de test de módulo escaneen el advice).
2. **Revisar con Datom** el cambio de status de 422 a 400 de los payloads malformados de `sales` y
   `purchase`.

La decisión de contrato está en
[ADR-050](../../docs/architecture/adr/ADR-050-http-error-contract-standardization.md).

Sin commit: el trabajo queda en el working tree a la espera de la revisión y de la
autorización explícita del usuario para `git commit` (AGENTS.md §9).
