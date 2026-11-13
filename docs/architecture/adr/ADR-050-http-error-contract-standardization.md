# ADR-050: Contrato HTTP uniforme del bridge — cuerpo de error canónico y semántica 400/422

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-09 |
| **Alcance** | Los nueve controllers REST de `catalog/`, `customer/`, `provider/`, `sales/` y `purchase/`; el record `shared.infrastructure.http.ErrorResponse` (nuevo); el marcador `shared.domain.exception.MalformedPayloadException` (nuevo); las excepciones de formato reparentadas; la variante `PurchaseNoteSyncError.MalformedPayload` (nueva) y el `SyncPurchaseNoteUseCase`. **No toca** las columnas físicas de Wingest, ni la lógica de negocio, ni los status 404/409 de los endpoints DELETE, que son reales. |
| **Modifica** | No modifica ADR-001 a ADR-049. **Enmienda** ADR-046 §2.7 (la semántica HTTP del rango inválido), que esta ADR generaliza a **todo** el bridge. Su §6, item 1 (el `@RestControllerAdvice` global) queda **resuelto** por [ADR-058](./ADR-058-taxonomia-canonica-de-excepciones-y-contrato-http-global.md). |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §2.7, §9 (OpenAPI); [ADR-009](./ADR-009-politica-truncado-campos-sync-erp.md) §2.3, §2.9 (el cap de round-trip sigue siendo 422); [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md) (capas); [ADR-036](./ADR-036-eliminacion-albaran-venta-wingest.md) §2.6 (el 404 del borrado es real); [ADR-046](./ADR-046-auditoria-por-lotes-albaran-compra-wingest.md) §2.7 (400 vs 422); [ADR-051](./ADR-051-port-segregation-write-and-reference-reads.md), [ADR-052](./ADR-052-controller-publication-by-erp-adapter.md) |
| **Tracking** | [`odd/tasks/task-10-sync-not-found-removal.md`](../../../odd/tasks/task-10-sync-not-found-removal.md), [`odd/tasks/task-11-http-error-contract-standardization.md`](../../../odd/tasks/task-11-http-error-contract-standardization.md) |

---

## 1. Contexto

El bridge expone nueve endpoints REST a Datom. Hasta esta ADR, cada módulo decide por su cuenta
cómo se ve un error:

### 1.1 El cuerpo de error estaba duplicado en seis controllers

`customer`, `provider`, `catalog`, `sales` y `purchase` construían el cuerpo de error a mano, cada
uno con su propia copia de un `LinkedHashMap` de dos entradas. Peor: los tres módulos de
sincronización (`customer`, `provider`, `catalog`) devolvían el 503 **sin cuerpo**:

```java
case CustomerSyncError.TechnicalError t -> ResponseEntity.status(503).build();
```

mientras que `sales` y `purchase` devolvían el mismo 503 con un mapa JSON. Dos módulos, el mismo
fallo, dos formas en el cable.

### 1.2 El OpenAPI publicaba un 404 que el bridge nunca emite

Los endpoints de sincronización de `catalog`, `customer` y `provider` son **upserts**: la fila no
puede "no existir" porque se crea. Sus errores sellados declaraban, aun así, una variante
`NotFound()` que **ningún productor construía** (sólo los tests, que la fabricaban a mano):

```java
public sealed interface CustomerSyncError
        permits CustomerSyncError.NotFound,          // ← nadie lo produce
                CustomerSyncError.ValidationError,
                CustomerSyncError.TechnicalError { }
```

Esa variante se traducía en tres consecuencias:

1. Una rama de `switch` muerta en cada controller (`case NotFound n -> ResponseEntity.notFound().build();`).
2. Un `@ApiResponse(responseCode = "404", ...)` en el OpenAPI que Datom consume para generar su
   cliente: una rama de reintento para un error que no existe.
3. El único 404 **sin cuerpo** de todo el bridge, en un endpoint que nunca lo emitía.

### 1.3 El mismo defecto devolvía 400, 422 o 500 según el endpoint

ADR-046 §2.7 ya fijó la política del bridge: un payload malformado es un **400**, una invariante de
negocio violada es un **422**. Pero la política sólo estaba aplicada en el endpoint DELETE:

| Defecto | `sales` POST | `sales` DELETE | `purchase` POST | `purchase` DELETE / audit |
|---|---|---|---|---|
| Ejercicio inválido (`InvalidExerciseException`) | **422** | 400 | **422** | 400 |
| Número de albarán no positivo | **422** | 400 | **422** | 400 |
| Código de proveedor no positivo | **422** | 400 | **422** | 400 |

Un ejercicio con tres dígitos devolvía 400 en un endpoint y 422 en otro **del mismo módulo**.

## 2. Decisión

### 2.1 Un único cuerpo de error

El cuerpo de error del bridge es, en todos los endpoints y todos los status de error, un record
canónico en `shared/`:

```java
package com.digalco.erp.shared.infrastructure.http;

public record ErrorResponse(String error, String message) {
}
```

Vive junto a `ResultMapper`, el otro artefacto HTTP compartido, y **no** lleva anotaciones de
springdoc: `shared/` no depende de springdoc. El esquema se documenta en el **uso**, con
`@Content(schema = @Schema(implementation = ErrorResponse.class))` en cada `@ApiResponse` que el
bridge produce con ese cuerpo.

El JSON resultante es **byte a byte** el que ya devolvían `sales` y `purchase`
(`{"error":"...","message":"..."}`, en ese orden): lo que cambia es que ahora hay **una** forma, no
seis.

Los códigos de error del cuerpo son los que el bridge ya usaba, más uno nuevo:

| `error` | Status | Significado |
|---|---|---|
| `validation` | 400 | el payload está mal formado: no se puede interpretar |
| `validation` | 422 | el payload se entiende, pero viola una invariante de negocio |
| `technical_error` | 503 | el ERP Externo no está disponible (cuerpo nuevo: antes era un 503 vacío) |
| `not_found` | 404 | el documento no existe en el ERP Externo (sólo endpoints DELETE) |
| `already_invoiced` | 409 | el documento ya está facturado |
| `customer_not_found`, `provider_not_found`, `payment_method_not_found`, `product_not_found` | 422 | una referencia no existe en el ERP Externo |

El status es lo que distingue el 400 del 422; el código del cuerpo es `validation` en ambos casos
(ADR-046 §2.7).

### 2.2 La distinción 400/422 vive en el tipo, no en la lista de `catch`

Se introduce un marcador en el dominio compartido:

```java
package com.digalco.erp.shared.domain.exception;

public abstract class MalformedPayloadException extends DomainException { ... }
```

`MalformedPayloadException` = "el payload está mal formado". `DomainException` sin marcar = "el
payload se entiende, pero viola una invariante". Un `catch (MalformedPayloadException e)` delante
de `catch (DomainException e)` implementa la política en **cada** frontera, y la regla es una sola.

Se reparentan como `MalformedPayloadException` las excepciones **de formato de sobre-envoltura**:
`InvalidExerciseException`, `InvalidCodeException`, `InvalidAmountException`,
`InvalidIntrastatCodeException`, `InvalidProductSkuException`, `InvalidSalesNoteValueException`,
`InvalidSalesNoteException`, y las guardas de forma de `purchase` (`InvalidPurchaseNoteValueException`,
que sustituye al `IllegalArgumentException` crudo de `PurchaseNoteNumber`, `Quantity`,
`MonetaryAmount`, `PaymentMethodCode` y `PurchaseNoteLine`).

**No** se reparentan las de invariante de negocio: `InvalidWithholdingRateException`,
`InvalidVatRegimeException`, `InvalidPaymentDaysException`, `InvalidCountryException`,
`InvalidEmailException`, `InvalidPhoneNumberException`, `InvalidNameException`,
`InvalidCustomerException`, `InvalidProviderException`, `InvalidProductException`,
`PaymentMethodCodeTooLongException` (ADR-009 §2.9: campo round-trip que excede la capacidad → 422)
ni las de "no encontrado" / "ya facturado" (404 / 409).

> En `customer`, `provider` y `catalog` **no cambia el status**: sus casos de uso capturan
> `DomainException` y lo mapean a `XSyncError.ValidationError` → 422. El marcador sólo cambia el
> comportamiento en `sales` y `purchase`, donde el error llega crudo al controller.

### 2.3 `purchase` necesita su propia variante de error

`SyncPurchaseNoteUseCase.execute` captura la excepción y la devuelve como
`PurchaseNoteSyncError.DomainValidationError`: el 400 se perdería dentro del caso de uso. Se añade
la variante `PurchaseNoteSyncError.MalformedPayload(String message)` → 400, y el caso de uso
distingue `MalformedPayloadException` (400) de `DomainException` (422).

### 2.4 Se retira el 404 imposible

La variante `NotFound()` desaparece de `ProductSyncError`, `CustomerSyncError` y
`ProviderSyncError`, con ella la rama muerta del `switch` y con ella el `@ApiResponse(404)` de los
tres endpoints de sincronización. Los 404 que quedan en el bridge son **reales**: los de los
endpoints DELETE de `sales` y `purchase` (ADR-036 §2.6 D6, ADR-044).

### 2.5 El OpenAPI describe el cuerpo que el bridge emite

`@Content(schema = @Schema(implementation = ErrorResponse.class))` se declara en los status que el
bridge produce con ese cuerpo: 400 (sólo en `sales` y `purchase`), 404, 409, 422 y 503.

**No** se declara en:

- **401**, que produce la cadena de seguridad (`TokenAuthFilter` / `HttpStatusEntryPoint`) con un
  cuerpo **vacío**;
- **400 en `catalog`, `customer` y `provider`**, que no producen un 400 propio: el 400 de esos
  módulos lo genera Spring ante un fallo de `@Valid` o un JSON malformado, y su cuerpo es un
  `ProblemDetail`, no un `ErrorResponse`.

Un OpenAPI que anuncia un cuerpo que no llega es peor que un OpenAPI que no anuncia cuerpo: el
cliente de Datom genera una rama que nunca puede deserializar.

## 3. Consecuencias

### Positivas

1. **Un solo cuerpo, un solo status.** El cliente de Datom puede ramificar por `error` y por status
   sin conocer el módulo.
2. **El 503 dejó de estar vacío.** El fallo técnico del ERP Externo ahora dice qué pasó.
3. **El 404 imposible desapareció** del contrato público, con su rama muerta y sus tests que
   fabricaban un error a mano.
4. **La política 400/422 es una regla del dominio**, no una lista de excepciones recordada por cada
   controller.
5. **Ningún `IllegalArgumentException` crudo llega a la frontera HTTP como un 500** en `purchase`.

### Negativas

1. **Cambio de status observable**: un ejercicio inválido pasa de 422 a 400 en los endpoints POST de
   `sales` y `purchase`. Es la corrección que pide ADR-046 §2.7, pero Datom debe saberlo.
2. **El 400 de Spring sigue siendo un `ProblemDetail`.** Los fallos de `@Valid` y el JSON malformado
   producen el cuerpo por defecto de Spring, no un `ErrorResponse`. Unificarlos exigiría un
   `@RestControllerAdvice` global, que se deja fuera de alcance (ver §4).
3. **La taxonomía 400/422 es una decisión, no una verdad.** Una excepción mal clasificada cambia el
   status; por eso el marcador es explícito y está en la jerarquía de excepciones.

## 4. Alternativas descartadas

1. **Un `@RestControllerAdvice` global en `shared/`.** Unificaría también los errores de Bean
   Validation y de parseo. Se descarta **ahora** porque los contextos de test de módulo escanean sólo
   su propio paquete: el advice se aplicaría en producción (`app/`) y no en los slice tests, lo que
   introduce una divergencia entre el contexto de test y el de producción. Queda como seguimiento
   (ver §6).
2. **Dejar el `NotFound()` y marcarlo como deprecated.** Un `sealed interface` con una variante que
   nadie puede construir es ruido de contrato; cada consumidor debe cubrir un caso imposible.
3. **Un enum de códigos de error en `shared/`.** Los códigos son parte del contrato público de cada
   endpoint (`customer_not_found` es de `sales`, `provider_not_found` es de `purchase`); centralizarlos
   en un enum compartido no aporta y ata los módulos entre sí.
4. **Mapear el 400 a 422 "porque es un error de validación".** Contradice ADR-046 §2.7, que ya está
   aceptada, y confunde el cliente: 422 significa "reintentar con otros datos no va a funcionar igual",
   400 significa "el sobre está mal".

## 5. Verificación

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw test
```

Criterios de aceptación comprobados:

- `grep -rn "NotFound" catalog/src customer/src provider/src --include="*.java"` sobre las clases
  `*SyncError` → sin resultados.
- `grep -rn 'responseCode = "404"' */src/main` → exactamente **2** resultados: los dos endpoints
  DELETE (`SalesNoteDeleteController`, `PurchaseNoteDeleteController`).
- `grep -rn "LinkedHashMap\|Map<String" */src/main/java/**/controller/*.java` → sin resultados.
- Un ejercicio inválido devuelve 400 con `{"error":"validation", ...}` en los cuatro endpoints de
  `sales`/`purchase` que aceptan un ejercicio; una referencia inexistente sigue devolviendo 422 con
  su código propio; un `TechnicalError` devuelve 503 con `{"error":"technical_error", ...}`.

## 6. Seguimiento

1. **~~`@RestControllerAdvice` global~~ — RESUELTO por
   [ADR-058](./ADR-058-taxonomia-canonica-de-excepciones-y-contrato-http-global.md).** Existe un
   advice global (`shared/infrastructure/http/GlobalExceptionHandler`): los nueve endpoints
   responden `ErrorResponse` también ante un fallo de `@Valid` y ante un JSON malformado, y el
   advice no trata `IllegalArgumentException` ni los tipos de Spring Security.
2. Revisar, con Datom, el cambio de status de 422 a 400 de los payloads malformados de `sales` y
   `purchase`. **ABIERTO.**
