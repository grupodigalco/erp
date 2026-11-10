---
id: task-28-global-rest-controller-advice
module: transversal
title: "TASK-28 y TASK-29: @RestControllerAdvice global y retirada de los manejadores locales"
status: closed
updated: 2026-11-10
rf: RF-1, RF-2, RF-3, RF-4, RF-5, RF-6, RF-7, RF-8
---

# Tracking: TASK-28 y TASK-29 — `@RestControllerAdvice` global y retirada de los manejadores locales

> **Scope:** el advice global en `shared/infrastructure/http/`; los seis controllers de `sales/` y
> `purchase/`; sus seis `@WebMvcTest`; los tres test-applications de `customer/`, `provider/` y
> `catalog/`.
> **Reference:** auditoría SOLID & DRY (TASK-28 y TASK-29),
> [ADR-058](../../docs/architecture/adr/ADR-058-taxonomia-canonica-de-excepciones-y-contrato-http-global.md)
> (tabla de mapeo y advice global), ADR-050 §6 item 1 (**resuelto** por ADR-058), ADR-026
> (contrato 503), skill `swagger-contracts`.
> **Out of scope:** el idioma `Result`/excepción entre módulos, el cuerpo del 401 de Spring
> Security, el contrato de los endpoints y la lógica de negocio.

## Objective

Que **el mapeo de excepción a respuesta HTTP viva en un solo sitio** —un
`@RestControllerAdvice` global en `shared/`— y que los nueve endpoints respondan siempre con el
cuerpo canónico `ErrorResponse`. En concreto: un advice que aplica la tabla de mapeo de
ADR-058 §2.3, la retirada de la escalera de `try/catch` de los seis controllers de `sales/` y
`purchase/`, y el cierre de ADR-050 §6 item 1 (un fallo de `@Valid` debe responder `ErrorResponse`,
no el `ProblemDetail` por defecto de Spring).

## Problem

### 1. No existe ningún manejador de excepciones global

En todo el repositorio no hay **ningún** `@ControllerAdvice` ni `@ExceptionHandler`. El mapeo de
excepción a status vive **dentro de cada controller**, duplicado seis veces:

```java
try {
    return ResponseEntity.ok(syncUseCase.execute(command));
} catch (AlreadyInvoiced ex) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(new ErrorResponse("already_invoiced", ex.getMessage()));
} catch (NotFound ex) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(new ErrorResponse("not_found", ex.getMessage()));
} catch (MalformedPayloadException ex) {
    return ResponseEntity.badRequest()
            .body(new ErrorResponse("validation", ex.getMessage()));
} catch (TechnicalFailureException ex) {
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(new ErrorResponse("technical_error", ex.getMessage()));
} catch (DomainException ex) {
    return ResponseEntity.unprocessableEntity()
            .body(new ErrorResponse("validation", ex.getMessage()));
}
```

Los seis controllers de `sales/` y `purchase/` repetían esa escalera, y los tres controllers de
`customer`/`provider`/`catalog` mantenían su propia construcción de `ErrorResponse` para el idioma
`Result`.

### 2. ADR-050 §6: un fallo de `@Valid` responde `ProblemDetail`, no `ErrorResponse`

ADR-050 §6 avisó de que `MethodArgumentNotValidException` no tenía manejador y que Spring
devolvía su `ProblemDetail` por defecto en lugar del cuerpo canónico del bridge. **El aviso sigue
sin resolverse** antes de esta tarea: no hay handler para esa excepción.

### 3. Un fallo técnico que escapaba a todos los controllers

`SalesNotePaymentMethodLookupException` (fallo técnico al leer el catálogo de formas de pago) **no
lo capturaba ningún controller**: producía un **500 con cuerpo vacío** de Spring, mientras el
OpenAPI del endpoint promete **503 `technical_error`**. La propia clase documentaba la intención
contraria ("it is deliberately not a DomainException: the HTTP edge reports it as a server
error"), pero el borde HTTP no cumplía esa intención.

### 4. `IllegalArgumentException` capturada como payload malformado

`PurchaseNoteAuditController` y `PurchaseNoteDeleteController` capturaban
`IllegalArgumentException` junto a `MalformedPayloadException` para el 400, con lo que un **error de
programación** se reportaba como **payload malformado**.

## Design decisions

1. **Un único advice global**: `shared/infrastructure/http/GlobalExceptionHandler`, anotado con
   `@RestControllerAdvice`. Es el único punto del repositorio donde se decide el status HTTP de una
   excepción.
2. **Tabla de mapeo** (ADR-058 §2.3):

   | Excepción | Status | `error` |
   |---|---|---|
   | `MethodArgumentNotValidException` | 400 | `validation` (el mensaje nombra el campo y el detalle) |
   | `HttpMessageNotReadableException` | 400 | `validation` |
   | `MalformedPayloadException` | 400 | `validation` |
   | `NotFoundException` | 404 | `not_found` |
   | `ConflictException` | 409 | su código (`already_invoiced`) |
   | `MissingReferenceException` | 422 | su código (`customer_not_found`, …) |
   | `DomainException` | 422 | `validation` |
   | `TechnicalFailureException` | 503 | `technical_error` |

3. **Sin handler genérico de `Exception`**: un error de programación sigue siendo **500** y una
   ruta desconocida sigue siendo **404**. El advice no debe borrar la distinción entre "fallo
   previsto" y "fallo no previsto".
4. **Sin handler de `IllegalArgumentException`**: la excepción cruda desaparece del dominio y de la
   aplicación (TASK-26), así que ya no hay un caso de uso que convertir en 400.
5. **Sin handler de los tipos de Spring Security**: el **401** lo sigue produciendo
   `SecurityConfig` y su cuerpo sigue siendo el de Spring Security, no `ErrorResponse`.
6. **Los seis controllers de `sales/` y `purchase/` pierden la escalera de `try/catch`.** Los de
   `sales/` pierden también su helper `errorResponse`.
7. **Los controllers de `purchase/` conservan el mapeo `Result` → HTTP** (`PurchaseNoteSyncError` /
   `PurchaseNoteDeleteError`) y su helper `errorResponse`: ese idioma **no es un manejador de
   excepciones**, es la traducción de un valor de retorno, y por tanto queda fuera del advice.
8. **Los seis `@WebMvcTest` importan el advice**; los tres test-applications de `customer`,
   `provider` y `catalog` **escanean el paquete `com.digalco.erp.shared.infrastructure.http`**,
   de modo que el advice global queda activo también en el contrato HTTP de esos tres módulos.

## Scope (autorizado)

**Nuevo:**
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/http/GlobalExceptionHandler.java`
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/http/GlobalExceptionHandlerTest.java`

**Modificado:**
- `sales/`: `SalesNoteSyncController`, `SalesNoteDeleteController`, `SalesNoteAuditController` y sus
  tres `@WebMvcTest`.
- `purchase/`: `PurchaseNoteSyncController`, `PurchaseNoteDeleteController`,
  `PurchaseNoteAuditController` y sus tres `@WebMvcTest`.
- Los tres test-applications de `customer/`, `provider/` y `catalog/` (escaneo del advice).
- `odd/README.md`.

## Checklist

- [x] T-01 Tabla de mapeo excepción → status → `error` tomada de ADR-058 §2.3
- [x] T-02 `GlobalExceptionHandler` creado como `@RestControllerAdvice` en `shared/`
- [x] T-03 Handler de `MethodArgumentNotValidException` → 400 `validation` con el campo y el detalle
- [x] T-04 Handler de `HttpMessageNotReadableException` → 400 `validation`
- [x] T-05 Handler de `MalformedPayloadException` → 400 `validation`
- [x] T-06 Handler de `NotFoundException` → 404 `not_found`
- [x] T-07 Handler de `ConflictException` → 409 con su código
- [x] T-08 Handler de `MissingReferenceException` → 422 con su código
- [x] T-09 Handler de `DomainException` → 422 `validation`
- [x] T-10 Handler de `TechnicalFailureException` → 503 `technical_error`
- [x] T-11 **Sin** handler genérico de `Exception` (el 500 y el 404 de ruta se conservan)
- [x] T-12 **Sin** handler de `IllegalArgumentException` ni de tipos de Spring Security (el 401 lo
      sigue produciendo `SecurityConfig`)
- [x] T-13 Los seis controllers de `sales/` y `purchase/` pierden la escalera de `try/catch`
- [x] T-14 Los controllers de `purchase/` conservan el mapeo `Result` → HTTP y su helper
      `errorResponse`
- [x] T-15 Los seis `@WebMvcTest` importan el advice
- [x] T-16 Los tres test-applications de `customer/`, `provider/` y `catalog` escanean el advice
- [x] T-17 Test canónico `GlobalExceptionHandlerTest` con un test por comportamiento (10 tests)
- [x] T-18 Actualizados los dos mocks de `PurchaseNoteAuditControllerTest` que lanzaban
      `IllegalArgumentException` cruda
- [x] T-19 ADR-050 §6 item 1 marcado como resuelto; ADR-058 redactada
- [x] T-20 Feature document + fila del índice `odd/README.md`
- [x] T-21 `./mvnw test` y `./mvnw verify` en verde en los nueve módulos

## Criterios de aceptación

1. `grep -rn '@RestControllerAdvice' --include="*.java" */src/main` → **una** ocurrencia:
   `shared/infrastructure/http/GlobalExceptionHandler.java`.
2. `grep -rn '@ExceptionHandler' --include="*.java" */src/main` → **todas** en
   `shared/infrastructure/http/GlobalExceptionHandler.java`; ninguna en un controller.
3. `grep -rn 'catch (DomainException\|catch (MalformedPayloadException\|catch (TechnicalFailureException\|catch (ConflictException\|catch (NotFoundException' --include="*.java" sales/src/main purchase/src/main`
   → **vacío**: los seis controllers no capturan excepciones de la jerarquía canónica.
4. `grep -rn 'ExceptionHandler(Exception.class)' --include="*.java" shared/src/main` → **vacío**: no
   hay handler genérico de `Exception`.
5. `grep -rn 'IllegalArgumentException' --include="*.java" shared/src/main sales/src/main purchase/src/main`
   → ninguna captura en un controller.
6. `grep -rn 'ExceptionHandler' --include="*.java" shared/src/main` → ningún handler de los tipos de
   Spring Security (`AuthenticationException`, `AccessDeniedException`).
7. `grep -rn 'GlobalExceptionHandler' --include="*.java" */src/test` → los seis `@WebMvcTest` de
   `sales/`/`purchase/` lo importan; `grep -rn 'com.digalco.erp.shared.infrastructure.http' --include="*.java" customer/src/test provider/src/test catalog/src/test`
   → los tres test-applications de `customer`/`provider`/`catalog` escanean el paquete que lo
   contiene.
8. `./mvnw -pl shared,sales,purchase,customer,provider,catalog,app test` en verde.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl shared,sales,purchase,customer,provider,catalog,app test
```

```bash
# Comprobaciones de forma
grep -rn '@RestControllerAdvice' --include="*.java" */src/main
grep -rn '@ExceptionHandler' --include="*.java" */src/main
grep -rn 'catch (DomainException' --include="*.java" sales/src/main purchase/src/main
```

## Progress

- [x] T-01 … T-21 (ver checklist).

## Evidencia

### RED

El test canónico `shared/src/test/java/com/digalco/erp/shared/infrastructure/http/GlobalExceptionHandlerTest.java`
se escribió **antes** que la implementación: **la clase no existía** y el test no compilaba.
Ése es el RED de esta tarea.

### GREEN

```
shared : GlobalExceptionHandlerTest — 10 tests en verde
```

Los 10 tests cubren los ocho tipos mapeados (uno por tipo, con su status y su `error`) y la
**ausencia de handler genérico**: un test afirma explícitamente que `Exception` **no** tiene
handler, de modo que un error de programación sigue siendo un 500.

### Los seis slice tests no cambian de contrato

Los seis slice tests de `sales/` y `purchase/` siguen afirmando **el mismo status, el mismo
`error` y el mismo mensaje** que antes: la retirada de los `try/catch` locales no altera el
contrato HTTP observado. Los únicos tests que cambiaron fueron **dos mocks** de
`PurchaseNoteAuditControllerTest`, que lanzaban `IllegalArgumentException` cruda y ahora lanzan la
excepción canónica (`InvalidAuditBatchRangeException` e `InvalidPurchaseNoteValueException`).

### Comprobaciones

```
./mvnw test    → BUILD SUCCESS, los 9 módulos en verde
./mvnw verify  → BUILD SUCCESS, los 9 módulos en verde, ITs contra SQL Server real (Testcontainers) en verde
                 1416 tests unitarios/slice + 177 tests de integración = 1593 tests, 0 fallos, 0 errores, 0 saltados
```

## Outcome

**Qué se cerró:** existe un `@RestControllerAdvice` global en
`shared/infrastructure/http/GlobalExceptionHandler` que aplica la tabla de mapeo de ADR-058 §2.3 a
los ocho tipos de excepción canónicos. Los seis controllers de `sales/` y `purchase/` han perdido su
escalera de `try/catch`; los de `purchase` conservan el mapeo `Result` → HTTP, que no es un
manejador de excepciones. Los seis `@WebMvcTest` importan el advice y los tres test-applications de
`customer`, `provider` y `catalog` lo escanean. ADR-050 §6 item 1 queda **resuelto**.

**Evidencia:** `GlobalExceptionHandlerTest` — 10 tests (RED: la clase no existía; GREEN: 10/10),
que cubren los ocho tipos mapeados y la ausencia de handler genérico. Los seis slice tests de
`sales/`/`purchase/` siguen afirmando el mismo status, el mismo `error` y el mismo mensaje.
`./mvnw test` → BUILD SUCCESS en los nueve módulos; `./mvnw verify` → BUILD SUCCESS con los IT
contra SQL Server real (Testcontainers) en verde. 1416 tests unitarios/slice + 177 tests de
integración = 1593 tests, 0 fallos, 0 errores, 0 saltados.

**Cambios de comportamiento observable:**

1. Un fallo de `@Valid` en `customer`/`provider`/`catalog` pasa a devolver **400 con cuerpo
   `ErrorResponse`** en lugar del `ProblemDetail` por defecto de Spring: el status no cambia, el
   cuerpo sí.
2. Un JSON malformado pasa a devolver **400 con cuerpo `ErrorResponse`**: el status no cambia, el
   cuerpo sí.
3. `SalesNotePaymentMethodLookupException` (que escapaba a todos los controllers) pasa de **500 sin
   cuerpo** a **503 `technical_error`** con cuerpo `ErrorResponse` — el único cambio de status
   observable de este trabajo unit.

El resto del contrato HTTP observado no cambia: mismo estado, mismo `error`, mismo mensaje.

**Deuda que sale del lote para esta tarea:**

1. **Dos idiomas de error conviven**: `customer`, `provider`, `catalog` y parte de `purchase`
   devuelven `Result` con error sellado; `sales` lanza excepciones. La conversión excepción ↔
   `Result` no está unificada. **Sigue vigente.**
2. **`PurchaseNoteSyncError` / `PurchaseNoteDeleteError` duplican los códigos HTTP** que ahora
   calcula el advice (`already_invoiced`, `not_found`, `provider_not_found`, …). Los controllers de
   `purchase` conservan el mapeo `Result` → HTTP. **Sigue vigente.**
3. **El cuerpo del 401 sigue siendo el de Spring Security**, no `ErrorResponse`: el advice no trata
   los tipos de Spring Security. **Sigue vigente.**
4. **Los tres controllers de `customer`/`provider`/`catalog` mantienen su construcción de
   `ErrorResponse` para el idioma `Result`**: es el idioma de retorno, no un manejador de
   excepciones, y por tanto queda fuera del advice. **Sigue vigente.**

Sin commit: el trabajo queda en el working tree a la espera de la autorización explícita del
usuario para `git commit` (AGENTS.md §9).
