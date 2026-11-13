# ADR-058: Taxonomía canónica de excepciones y contrato HTTP global

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-10 |
| **Alcance** | La taxonomía de excepciones de `shared/src/main/java/com/digalco/erp/shared/domain/exception/` (`DomainException`, `MalformedPayloadException`, `NotFoundException`, `MissingReferenceException`, `ConflictException`, `TechnicalFailureException`, `ErrorCodeAware`), el advice global `shared/src/main/java/com/digalco/erp/shared/infrastructure/http/GlobalExceptionHandler.java` (nuevo), los seis controllers REST de `sales/` y `purchase/`, los seis gateways de lectura de referencia de `shared/`, `catalog/`, `customer/` y `provider/`, y las excepciones de `sales/` y `purchase/`. **No toca** las columnas físicas de Wingest, ni la lógica de negocio, ni el idioma `Result` de los módulos de sincronización. |
| **Modifica** | No modifica ADR-001 a ADR-057. **Enmienda** ADR-050 §6 (item 1, `@RestControllerAdvice` global: **resuelto**) y ADR-056 (el traductor canónico pasa a cubrir también los caminos de **lectura** de los gateways de referencia). |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture; la pureza del dominio), [ADR-009](./ADR-009-politica-truncado-campos-sync-erp.md) §2.9 (el cap de round-trip sigue siendo 422), [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md) (capas), [ADR-036](./ADR-036-eliminacion-albaran-venta-wingest.md) §2.6 (el 404 real del borrado), [ADR-046](./ADR-046-auditoria-por-lotes-albaran-compra-wingest.md) §2.7 (400 vs 422), [ADR-050](./ADR-050-http-error-contract-standardization.md) §2.1, §2.2, §6, [ADR-056](./ADR-056-clasificacion-canonica-fallos-sql-wingest.md) §2.2, §2.3, [ADR-057](./ADR-057-demarcacion-transaccional-y-logging-en-los-adaptadores-erp.md) §2.5, §2.6 |
| **Tracking** | [`odd/tasks/batch-06-application-layer-and-exceptions.md`](../../../odd/tasks/batch-06-application-layer-and-exceptions.md) |

---

## 1. Contexto

### 1.1 Cuatro álgebras de error convivían

El bridge tenía cuatro familias de error sin relación entre sí:

1. `DomainException` (abstracta) → `MalformedPayloadException` (abstracta) en
   `shared/domain/exception/`, con las subclases de valor `Invalid*Exception` repartidas por
   `shared/`, `customer/`, `provider/`, `catalog/`, `sales/` y `purchase/`.
2. `TechnicalFailureException`, que heredaba de `RuntimeException` y **no** de `DomainException`,
   deliberadamente, para que ningún `catch (DomainException)` de un caso de uso la degradara a 422.
3. Excepciones de negocio de módulo que heredaban de `DomainException` **sin categoría
   semántica**: `SalesNoteAlreadyInvoicedException` y `PurchaseNoteAlreadyInvoicedException`
   (conflicto de estado), `SalesNoteNotFoundException` (documento ausente) y las tres de referencia
   ausente (`customer_not_found`, `payment_method_not_found`, `product_not_found`).
4. `IllegalArgumentException` cruda, lanzada desde el dominio de `purchase` (`PurchaseNote`,
   `PurchaseNoteId`) y desde `AuditPurchaseNoteBatchUseCase`.

El resultado observable: el **status HTTP** de un fallo de negocio no se deducía de su tipo, sino
del `catch` que lo interceptara, y el **código de error** (`already_invoiced`, `not_found`,
`customer_not_found`, …) estaba duplicado, literal por literal, en cada controller.

### 1.2 Cada controller repetía su escalera de `catch`

Los seis controllers de `sales/` y `purchase/` llevaban su propio bloque `try/catch` con la misma
escalera (`AlreadyInvoiced → NotFound → MalformedPayload → TechnicalFailure → DomainException`) y
su propio helper `errorResponse` para construir el `ErrorResponse`. Seis copias de la misma
escalera, seis puntos donde un `catch` olvidado cambiaba el status de una respuesta.

Los tres controllers de `customer/`, `provider/` y `catalog/` no capturaban excepciones —su idioma
es `Result`— pero construían el `ErrorResponse` a mano para el idioma `Result`.

En el repositorio no existía **ningún** `@ControllerAdvice` ni `@ExceptionHandler`.

### 1.3 Un fallo de `@Valid` respondía `ProblemDetail`, no `ErrorResponse`

ADR-050 §2.5 documentaba que el 400 de Spring en `catalog/`, `customer/` y `provider/` —el que
genera un fallo de Bean Validation o un JSON malformado— no lleva `ErrorResponse`, sino el
`ProblemDetail` por defecto de Spring. ADR-050 §4.1 aplazó el `@RestControllerAdvice` global
al §6, item 1, y ese item seguía abierto: el bridge tenía **dos** formas de cuerpo de error para
el mismo status.

### 1.4 Una consulta de referencia rota daba 500

ADR-056 (§2.2) centralizó la clasificación de los fallos SQL de Wingest en
`WingestSqlExceptionTranslator`, pero sólo lo consumían los caminos de **escritura**. Los **seis
gateways de lectura de referencia** propagaban la `DataAccessException` cruda:

| Gateway | Módulo | Fallo |
|---|---|---|
| `WingestCategoryGateway` | `shared/` | `DataAccessException` cruda → **500** |
| `WingestPaymentMethodGateway` | `shared/` | `DataAccessException` cruda → **500** |
| `WingestPostalCodeGateway` | `shared/` | `DataAccessException` cruda → **500** |
| `WingestProductReferenceGateway` | `catalog/` | `DataAccessException` cruda → **500** |
| `WingestCustomerGateway#findReferenceByCode` | `customer/` | `DataAccessException` cruda → **500** |
| `WingestProviderGateway#existsByCode` | `provider/` | `DataAccessException` cruda → **500** |

Era la deuda nº 2 que el Lote 5 dejó escrita: "una caída del ERP en una consulta de referencia
sigue produciendo 500 en lugar de 503".

### 1.5 Un fallo técnico escapaba a todos los controllers

`SalesNotePaymentMethodLookupException` (fallo técnico al leer el catálogo de formas de pago) **no
lo capturaba ningún controller**: producía un **500 con cuerpo vacío** de Spring, mientras el
OpenAPI del endpoint promete **503 `technical_error`**. El contrato público y el comportamiento
observado no coincidían.

---

## 2. Decisión

### 2.1 Una taxonomía canónica en `shared/domain/exception/`

```
RuntimeException
├── DomainException (abstract)                → invariante de negocio            → 422 validation
│   ├── MalformedPayloadException (abstract)  → formato / parseo del payload     → 400 validation
│   ├── NotFoundException (abstract)          → el documento pedido no existe    → 404 not_found
│   ├── MissingReferenceException (abstract)  → una referencia no existe         → 422 <errorCode>
│   └── ConflictException (abstract)          → conflicto de estado              → 409 <errorCode>
└── TechnicalFailureException                 → fallo técnico del ERP            → 503 technical_error
```

Las categorías son **semánticas**, no estructurales: cada una responde a una pregunta distinta
sobre el fallo (¿el sobre está mal? ¿el documento no existe? ¿una referencia no existe? ¿el
documento está en un estado incompatible? ¿el ERP está caído?), y cada una tiene un status fijo.

`MalformedPayloadException` ya existía (ADR-050 §2.2) y conserva su posición. `NotFoundException`,
`MissingReferenceException` y `ConflictException` son nuevas.

### 2.2 El status lo decide el tipo y el código lo decide la excepción

El status HTTP se deduce de la **categoría** (el tipo), y el código del cuerpo de la **excepción
concreta**, a través de la interfaz plana:

```java
package com.digalco.erp.shared.domain.exception;

public interface ErrorCodeAware {
    String errorCode();
}
```

`NotFoundException` implementa `ErrorCodeAware` con el código **fijo** `not_found`. Las otras dos
lo implementan con el código recibido por constructor: `ConflictException(errorCode, message)` y
`MissingReferenceException(errorCode, message)`. Los códigos vivos son `already_invoiced`
(409), `customer_not_found`, `payment_method_not_found` y `product_not_found` (422).

`DomainException` sin marcar y `TechnicalFailureException` **no** son `ErrorCodeAware`: su código
lo fija el advice (`validation` y `technical_error` respectivamente).

Esta separación es lo que hace que el advice sea **agnóstico de los módulos**: `shared/` no
necesita conocer ninguna clase de `sales/` ni de `purchase/` para producir el 409 de
`already_invoiced`.

### 2.3 El advice global y su tabla de mapeo

`shared/src/main/java/com/digalco/erp/shared/infrastructure/http/GlobalExceptionHandler.java` es un
`@RestControllerAdvice` con el mapeo completo:

| Excepción | Status | `error` | Origen del código |
|---|---|---|---|
| `MethodArgumentNotValidException` | 400 | `validation` | fijo; el mensaje nombra el campo y el detalle | 
| `HttpMessageNotReadableException` | 400 | `validation` | fijo |
| `MalformedPayloadException` | 400 | `validation` | fijo |
| `NotFoundException` | 404 | `not_found` | `ErrorCodeAware` (fijo en la base) |
| `ConflictException` | 409 | el código propio | `ErrorCodeAware` |
| `MissingReferenceException` | 422 | el código propio | `ErrorCodeAware` |
| `DomainException` | 422 | `validation` | fijo |
| `TechnicalFailureException` | 503 | `technical_error` | fijo |

**Sin handler genérico de `Exception`**, y sin handler de `IllegalArgumentException` ni de los
tipos de Spring Security: un error de programación sigue siendo un **500** y una ruta
desconocida sigue siendo un **404**. El 401 lo sigue produciendo `SecurityConfig` con su cuerpo
propio.

Los seis controllers de `sales/` y `purchase/` pierden su escalera de `try/catch` de excepciones.
Los tres controllers de `sales/` pierden además su helper `errorResponse`; los de `purchase/` **lo
conservan**, porque siguen traduciendo el idioma `Result` → HTTP
(`PurchaseNoteSyncError` / `PurchaseNoteDeleteError`): ese idioma no es un manejador de
excepciones, es la traducción de un valor de retorno, y el advice no interviene en él.

Los seis `@WebMvcTest` de `sales/` y `purchase/` importan el advice; los tres test-applications de
`customer/`, `provider/` y `catalog/` lo escanean.

### 2.4 `TechnicalFailureException` queda fuera de `DomainException`, a propósito

Es la garantía estructural de que ningún `catch (DomainException)` de un caso de uso degrada un
fallo técnico a 422. Si `TechnicalFailureException` heredara de `DomainException`, la escalera de
captura de `customer/`, `provider/` y `catalog/` la convertiría en un
`CustomerSyncError.ValidationError` → 422, y una caída del ERP se reportaría como un error de
negocio. La jerarquía lo impide por construcción, no por disciplina.

### 2.5 El traductor SQL canónico cubre también los caminos de lectura

Los seis gateways de lectura de referencia capturan `DataAccessException` y lanzan
`WingestSqlExceptionTranslator.technicalFailure(<operación>, ex)`, que produce un
`TechnicalFailureException` con la clasificación canónica de ADR-056 §2.3
(`integrity_violation` / `timeout` / `connectivity` / `persistence_failure`) y la causa raíz en el
mensaje.

Los nombres de operación son estables y descriptivos:

| Gateway | Operación |
|---|---|
| `WingestCategoryGateway` | `category.findByCategoryText` |
| `WingestPaymentMethodGateway` | `paymentMethod.findByName` |
| `WingestPaymentMethodGateway` | `paymentMethod.findByCode` |
| `WingestPostalCodeGateway` | `postalCode.findByCodeContaining` |
| `WingestPostalCodeGateway` | `postalCode.findByCountry` |
| `WingestProductReferenceGateway` | `product.existsBySku` |
| `WingestCustomerGateway#findReferenceByCode` | `customer.findReferenceByCode` |
| `WingestProviderGateway#existsByCode` | `provider.existsByCode` |

Una caída del ERP en una consulta de referencia pasa así de **500** (cuerpo vacío de Spring) a
**503 `technical_error`** con el cuerpo `ErrorResponse` y la clasificación en el mensaje.

### 2.6 Migración de las excepciones de `sales/` y `purchase/`

| Excepción | Base canónica | Código |
|---|---|---|
| `SalesNoteAlreadyInvoicedException` | `ConflictException` | `already_invoiced` |
| `PurchaseNoteAlreadyInvoicedException` | `ConflictException` | `already_invoiced` |
| `SalesNoteNotFoundException` | `NotFoundException` | `not_found` (fijo) |
| `SalesNoteCustomerNotFoundException` | `MissingReferenceException` | `customer_not_found` |
| `SalesNotePaymentMethodNotFoundException` | `MissingReferenceException` | `payment_method_not_found` |
| `SalesNoteProductNotFoundException` | `MissingReferenceException` | `product_not_found` |
| `SalesNotePaymentMethodLookupException` | `TechnicalFailureException` | `technical_error` |

Además, dos excepciones nuevas sustituyen a las `IllegalArgumentException` crudas que se
lanzaban: `InvalidPurchaseNoteException` (`extends DomainException` → 422) en el dominio de
`purchase`, e `InvalidAuditBatchRangeException` (`extends MalformedPayloadException` → 400) en
`AuditPurchaseNoteBatchUseCase`. En el dominio y la aplicación de `purchase` **no se lanza** ya
ninguna `IllegalArgumentException` cruda.

Queda una única captura residual de `IllegalArgumentException` en
`SyncPurchaseNoteUseCase`, junto a la de `DomainException`: es una defensa frente a un
`IllegalArgumentException` que ya no se lanza, y no cambia ningún status observable.

---

## 3. Consecuencias

### Positivas

1. **Una sola escalera de `catch` por controller**: los seis controllers de `sales/` y `purchase/`
   ya no mappingan excepciones; el advice es el único borde HTTP del bridge.
2. **El status se deduce del tipo**: una excepción mal clasificada se ve en el `catch` del propio
   caso de uso, no en el status de una respuesta.
3. **El código viaja con la excepción**: `already_invoiced` deja de estar duplicado en cada
   controller.
4. **Los nueve endpoints responden `ErrorResponse` también ante un fallo de `@Valid`** y ante un
   JSON malformado: se cierra el item 1 de ADR-050 §6.
5. **Una caída del ERP en una lectura de referencia es un 503 con cuerpo y clasificación**, no un
   500 vacío.
6. **El OpenAPI y el comportamiento coinciden**: `SalesNotePaymentMethodLookupException` ya no
   contradice el 503 que el contrato promete.

### Negativas

1. **Coexisten dos idiomas de error.** `customer/`, `provider/`, `catalog/` y parte de
   `purchase/` devuelven `Result` con error sellado; `sales/` lanza excepciones. La conversión
   excepción → `Result` (o al revés) no está unificada. Es **deuda explícita**, no un descuido:
   ADR-050 §4.3 ya descartó centralizar los códigos en un enum compartido por atar los módulos
   entre sí.
2. **El cuerpo del 401 sigue siendo el de Spring Security**, no un `ErrorResponse`: el advice no
   toca la cadena de seguridad, y así debe seguir mientras el 401 lo produzca `SecurityConfig`.
3. **El advice es global, y los contextos de test de módulo deben escanearlo.** Ésta era la razón
   por la que ADR-050 §4.1 lo aplazó; la objeción se resuelve haciendo que los `@WebMvcTest` lo
   importen y los test-applications lo escaneen, de modo que el contexto de test y el de
   producción coinciden.
4. **Una excepción nueva fuera de la jerarquía canónica degrada el contrato**: si alguien lanza
   un `IllegalArgumentException` desde el dominio, el resultado es un 500 sin cuerpo. La regla de
   AGENTS.md §10 lo prohíbe explícitamente. Queda una captura residual de `IllegalArgumentException`
   en `SyncPurchaseNoteUseCase` (§2.6), que no altera ningún status y que esa regla señala como
   deuda a cerrar.

---

## 4. Alternativas descartadas

1. **Hacer que `ConflictException` y `NotFoundException` extiendan `DomainException` sin cambiar el
   orden de captura.** Se descartó por el riesgo de que un `catch (DomainException)` genérico
   degrade un 409 o un 404 a 422. La jerarquía actual, con bases hermanas bajo `DomainException` y
   el advice con handlers específicos, hace que el orden de captura en el advice sea el único
   orden que importa.
2. **Mapear los códigos por tipo en el advice central** (`if (ex instanceof SalesNoteAlready
   InvoicedException)`). Se descartó porque `shared/` no puede referenciar las clases de `sales/` ni
   de `purchase/`: el advice debe ser agnóstico de los módulos, y por eso el código viaja en la
   excepción (`ErrorCodeAware`).
3. **Un handler genérico de `Exception`.** Se descartó para no convertir errores de programación en
   4xx ni tapar rutas inexistentes. Un bug de código debe seguir siendo un 500.
4. **Anotar las excepciones de dominio con `@ResponseStatus`.** Se descartó porque el guard de
   pureza del dominio (`LayerDependencyScanner.domainFrameworkReferences`) prohíbe cualquier
   referencia a Spring en `domain/` (ADR-002 §5.4). La taxonomía es Java puro; el status se
   decide en la infraestructura HTTP.

---

## 5. Verificación

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw test
./mvnw verify
```

Criterios de aceptación comprobados:

- `grep -rn "@ExceptionHandler" shared/src/main` → **ocho** resultados, uno por cada fila de la
  tabla de mapeo de §2.3: no hay handler genérico de `Exception`.
- `grep -rn "throw new IllegalArgumentException" purchase/src/main` → **sin resultados**: no se
  lanza ninguna `IllegalArgumentException` cruda en el dominio ni en la aplicación de `purchase`.
- `grep -rn "catch (\|try {" --include="*.java" sales/src/main/java/com/digalco/erp/sales/note/infrastructure/http/controller purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http/controller`
  → sin resultados: la escalera de `catch` de los seis controllers de `sales/` y `purchase/` vive
  ahora en el advice.
- `./mvnw test` → **BUILD SUCCESS** en los nueve módulos: 1416 tests unitarios y de slice, 0
  fallos, 0 errores, 0 saltados.
- `./mvnw verify` → **BUILD SUCCESS** en los nueve módulos, con la capa de integración contra
  **SQL Server real** (Testcontainers) en verde: 177 tests de integración, 0 fallos, 0 errores, 0
  saltados. Total: **1593 tests**.
- Los seis `@WebMvcTest` importan el advice y el contrato HTTP observado por los tests no cambia
  (mismo estado, mismo `error`, mismo mensaje), salvo en el 500 sin cuerpo de
  `SalesNotePaymentMethodLookupException`, que pasa a 503 `technical_error`.

---

## 6. Cross-references

- ADR-002 §5, §5.4 — Clean Architecture; la pureza del dominio es un guard del build.
- ADR-009 §2.9 — el cap de round-trip sigue siendo un 422: `MalformedPayloadException` no lo
  cubre.
- ADR-036 §2.6, ADR-046 §2.7 — los 404 reales y la política 400 vs 422.
- ADR-050 §2.1, §2.2, §6 — el cuerpo canónico, el marcador de payload malformado y el item
  resuelto por esta ADR.
- ADR-056 §2.2, §2.3 — el clasificador canónico de fallos SQL y su taxonomía.
- ADR-057 §2.6 — el único `log.error` de persistencia; el advice añade su propio `log.error` para
  el fallo técnico que llega por HTTP.
- `odd/tasks/batch-06-application-layer-and-exceptions.md` — documento de seguimiento del Lote 6.
