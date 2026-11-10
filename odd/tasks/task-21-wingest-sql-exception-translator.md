---
id: task-21-wingest-sql-exception-translator
module: transversal
title: "TASK-21: clasificador canónico de fallos SQL de Wingest"
status: closed
updated: 2026-11-10
rf: "RF-1, RF-4, RF-5, RF-6"
---

# Tracking: TASK-21 — un solo clasificador canónico para los fallos SQL de Wingest

> **Alcance (parte A):** `shared/application/ports/TechnicalError`, el nuevo
> `shared/infrastructure/erp/wingest/error/WingestSqlExceptionTranslator`, y los tres gateways
> Wingest de `customer/`, `provider/` y `catalog/`.
> **Alcance (parte B, hecha):** `shared/domain/exception/TechnicalFailureException`, los cuatro
> gateways Wingest de `sales/` y `purchase/`, y los seis controllers de `sales/` y `purchase/`.
> **Referencia:** auditoría SOLID & DRY (TASK-21), ADR-056 (nuevo), ADR-005 y ADR-021 (casa
> única en `shared/`), ADR-024 (idioma), ADR-050 (contrato HTTP de error), ADR-013 §5.4 y
> `odd/tasks/audit-finding-9-error-hierarchy-defer.md` (diferimiento cuya causa raíz ya se
> cumplió).
> **Fuera de alcance (follow-up, ver T-15):** los gateways de datos de referencia de `shared/`
> (`postalcodes`, `paymentmethods`, `categories`) y los adaptadores neutros de referencia de
> `purchase/`.

## Objective

Que **un solo** clasificador decida qué clase de fallo de persistencia es un `DataAccessException`
de Wingest, que ese fallo **se registre** por primera vez en el log del bridge, y que la captura
del fallo **no cometa** una escritura parcial.

## Problem

### 1. Tres sitios de captura idénticos

```java
// customer/.../WingestCustomerGateway.java:61
// provider/.../WingestProviderGateway.java:56
// catalog/.../WingestCatalogGateway.java:53
} catch (DataAccessException ex) {
    return new Result.Error<>(
            new TechnicalError.PersistenceFailure(ex.getMostSpecificCause().getMessage()));
}
```

Tres bloques de cuatro líneas, byte a byte iguales, sin clasificación: un fallo de integridad, un
timeout de bloqueo y una caída de conexión producen **exactamente el mismo error**.

### 2. Tres copias de `TechnicalError`

`TechnicalError` (interfaz sellada con una única variante `PersistenceFailure(String message)`)
está declarado tres veces, byte a byte:

| Fichero | Paquete |
|---|---|
| `customer/application/ports/TechnicalError.java` | `com.digalco.erp.customer.application.ports` |
| `provider/application/ports/TechnicalError.java` | `com.digalco.erp.provider.application.ports` |
| `catalog/application/ports/TechnicalError.java` | `com.digalco.erp.catalog.application.ports` |

### 3. El diferimiento de la auditoría #9 ya se cumple

`odd/tasks/audit-finding-9-error-hierarchy-defer.md` aplazó la promoción de `TechnicalError` a
`shared/` con un disparador explícito: *"the second persistence-adapter caller"*. **Ese disparador
ya se ha cumplido**: hay tres adaptadores de persistencia, no uno. El diferimiento está obsoleto
y la auditoría lo ha reabierto.

### 4. El fallo capturado CONFIRMA en vez de deshacer

Los tres gateways capturan la excepción **dentro** de su propio límite `@Transactional`: Spring
interpreta la captura como una salida normal y **confirma** la transacción. `sales/` y `purchase/`
dejan la excepción propagarse y, por tanto, deshacen. El mismo defecto técnico produce dos
comportamientos opuestos según el módulo.

### 5. El fallo de base de datos es invisible

El repositorio tiene **cero** `log.error` y **cero** `log.warn`. Un fallo de persistencia no deja
rastro: el operador ve un 503 sin ninguna pista de su causa.

## Design decisions

1. **`TechnicalError` se promueve a `shared/application/ports/`**: una sola declaración para los
   tres módulos. Las copias de `customer/`, `provider/` y `catalog/` se eliminan; las jerarquías de
   error de cada módulo (`CustomerSyncError.TechnicalError`, `ProviderSyncError.TechnicalError`,
   `ProductSyncError.TechnicalError`) **conservan su nombre** y transportan el mensaje del tipo
   compartido tal cual.
2. **Un único clasificador canónico** en
   `shared/infrastructure/erp/wingest/error/WingestSqlExceptionTranslator.java`, con dos entradas:
   - `classify(DataAccessException)` — clasificación ** pura**, sin efectos de transacción, testeable
     en aislamiento;
   - `handle(String operation, DataAccessException)` — la entrada única que usan los gateways:
     clasifica, escribe **un** `log.error` (operación, categoría, causa y el propio `Throwable`) y
     marca la transacción como **rollback-only**.
3. **Taxonomía de fallos** (la decide el clasificador, no cada gateway):

   | Categoría | Detección |
   |---|---|
   | `integrity_violation` | `DataIntegrityViolationException` (violación de FK o de constraint); refinado por el código SQL Server **547** |
   | `timeout` | `TransientDataAccessException` (tiempo de espera de consulta, bloqueo pesimista, deadlock); refinado por los códigos SQL Server **1222** (lock timeout) y **1205** (deadlock) |
   | `connectivity` | `DataAccessResourceFailureException` (y `CannotGetJdbcConnectionException`); refinado por los códigos SQL Server **4060** / **11001** / **40613** |
   | `persistence_failure` | cualquier otro `DataAccessException` — el fallback genérico |

   La jerarquía de Spring es la señal **primaria**; el código de error de SQL Server es un
   **refinamiento** que sólo se consulta cuando la jerarquía no dice nada. El mensaje del error
   lleva la categoría y el texto de la causa raíz.
4. **Rollback-only**: `TransactionSynchronizationManager.isActualTransactionActive()` decide si hay
   transacción; el estado se marca con
   `TransactionAspectSupport.currentTransactionStatus().setRollbackOnly()`. En un contexto sin
   transacción (unit tests) el método no lanza nunca `NoTransactionException`.
5. **El contrato HTTP no cambia** (ADR-050): el fallo técnico sigue siendo **503** con
   `error = "technical_error"`. Sólo cambia el texto del `message`, que ahora lleva la categoría.
6. **`sales/` y `purchase/` (parte B)**: sin transacción activa o con la excepción
   propagada, el comportamiento de rollback es el correcto; queda pendiente unificar su respuesta
   503 (ver T-14).
7. **Parte B — el marcador del fallo técnico**: `sales/` y `purchase/` señalan sus fallos de
   negocio con **excepciones**, no con `Result`. Para que el mismo fallo técnico Produzca el mismo
   contrato HTTP que en `customer/`, `provider/` y `catalog/`, hace falta un marcador que la capa
   de transporte reconozca **sin** ser una regla de negocio: `shared/domain/exception/
   TechnicalFailureException`, que **no** extiende `DomainException` (los controllers mapean
   `DomainException` a 422; un fallo técnico es 503). Los gateways capturan el
   `DataAccessException`, delegan en `WingestSqlExceptionTranslator.handle(<operation>, ex)` —el
   clasificador canónico, que clasifica, registra el `log.error` y marca la transacción
   rollback-only— y lanzan `TechnicalFailureException` con el mensaje clasificado. La excepción
   **sale** del método `@Transactional`: la transacción se deshace, que es el comportamiento
   correcto de estos dos módulos.

## Scope (autorizado)

**Nuevo:**
- `shared/src/main/java/com/digalco/erp/shared/application/ports/TechnicalError.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/error/WingestSqlExceptionTranslator.java`
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/erp/wingest/error/WingestSqlExceptionTranslatorTest.java`
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/adapter/WingestCustomerGatewayTest.java`
- `docs/architecture/adr/ADR-056-clasificacion-canonica-fallos-sql-wingest.md` (nuevo)
- `shared/src/main/java/com/digalco/erp/shared/domain/exception/TechnicalFailureException.java`
  (parte B)
- `shared/src/test/java/com/digalco/erp/shared/domain/exception/TechnicalFailureExceptionTest.java`
  (parte B)
- este feature document.

**Se modifican:**
- `customer/`, `provider/` y `catalog/`: los tres `application/ports/TechnicalError.java` (se
  eliminan) y sus importadores.
- `customer/.../WingestCustomerGateway.java`, `provider/.../WingestProviderGateway.java`,
  `catalog/.../WingestCatalogGateway.java`: el bloque `catch` se delega en el traductor.
- `provider/.../WingestProviderGatewayTest.java` y `catalog/.../WingestCatalogGatewayTest.java`: la
  aserción pasa a fijar también la categoría.
- (parte B) `sales/.../WingestSalesNoteGateway.java`, `sales/.../WingestSalesNoteAuditGateway.java`,
  `purchase/.../WingestPurchaseNoteGateway.java`, `purchase/.../WingestPurchaseNoteAuditGateway.java`:
  cada llamada de persistencia se envuelve en un `catch (DataAccessException)` que delega en
  `WingestSqlExceptionTranslator.handle(<operación>, ex)` y lanza `TechnicalFailureException`.
- (parte B) los seis controllers de `sales/` y `purchase/` (`SalesNoteSyncController`,
  `SalesNoteDeleteController`, `SalesNoteAuditController`, `PurchaseNoteSyncController`,
  `PurchaseNoteDeleteController`, `PurchaseNoteAuditController`): rama
  `catch (TechnicalFailureException)` → **503** `technical_error` y `@ApiResponse` 503 en el bloque
  `@ApiResponses`.
- (parte B) los tests de los cuatro gateways y de los seis controllers: una prueba por
  comportamiento del fallo técnico.
- `odd/README.md`.

## Checklist

- [x] T-01 `TechnicalError` promovido a `shared/application/ports/` con la misma forma
- [x] T-02 Las tres copias de `TechnicalError` eliminadas y todas las referencias actualizadas
- [x] T-03 `WingestSqlExceptionTranslator` creado con `classify` y `handle`
- [x] T-04 Taxonomía de fallos con detección por jerarquía de Spring refinada por código SQL Server
- [x] T-05 El mensaje lleva la categoría y el texto de la causa raíz
- [x] T-06 Un único `log.error` con operación, categoría, causa y el `Throwable`
- [x] T-07 La transacción activa se marca rollback-only; fuera de transacción no lanza
- [x] T-08 Los tres gateways delegan en `handle(...)` (desaparece el `catch` duplicado)
- [x] T-09 Test unitario del traductor: una prueba por comportamiento (10 tests)
- [x] T-10 Test unitario nuevo del gateway de `customer` (espejo del de `provider`)
- [x] T-11 Los tests de `provider` y `catalog` siguen en verde y fijan la categoría
- [x] T-12 ADR-056 creada
- [x] T-13 Feature document + índice `odd/README.md`
- [x] T-14 **Parte B (hecha):** `sales/` y `purchase/` responden **503** con el cuerpo de ADR-050
  (`error = "technical_error"`) y con la categoría canónica del clasificador
- [ ] T-15 **OPEN (follow-up explícito):** los gateways de datos de referencia de `shared/`
  (`postalcodes`, `paymentmethods`, `categories`) siguen propagando el `DataAccessException` crudo y
  siguen produciendo un **500**; además, los adaptadores neutros de referencia de `purchase/`
  (`ProviderReferenceGateway`, `PaymentMethodReferenceGateway`, `ProductReferenceGateway`) delegan en
  APIs públicas cuyo `boolean` de existencia **absorbe** el error técnico. Fuera del alcance
  autorizado de TASK-21 (parte B)

## Criterios de aceptación

1. `grep -rn "interface TechnicalError" --include="*.java" .` → **un** resultado, en
   `shared/application/ports/`.
2. `grep -rn "catch (DataAccessException" --include="*.java" customer/src provider/src catalog/src` →
   tres resultados, todos con una única línea `WingestSqlExceptionTranslator.handle(...)`.
3. `classify` de una violación de FK → `integrity_violation`; de un lock timeout o un deadlock →
   `timeout`; de un fallo de conexión → `connectivity`; de un `DataAccessException` no clasificable
   → `persistence_failure`.
4. El mensaje contiene la categoría **y** el texto de la causa raíz.
5. `handle(...)` fuera de una transacción no lanza; dentro de una transacción activa, la
   transacción queda marcada rollback-only.
6. El contrato HTTP no cambia: 503 con `error = "technical_error"`.
7. `./mvnw -pl shared,customer,provider,catalog -am test` en verde, y
   `./mvnw -q test-compile` en verde en el reactor completo (ningún otro módulo usaba el tipo
   movido).
8. (parte B) `TechnicalFailureException` **no** extiende `DomainException`: los controllers mapean
   `DomainException` a 422, y un fallo técnico debe ser 503.
9. (parte B) los cuatro gateways de `sales/` y `purchase/` convierten un `DataAccessException` en
   `TechnicalFailureException` con la categoría canónica y el texto de la causa raíz.
10. (parte B) los seis controllers de `sales/` y `purchase/` responden **503** con el cuerpo
    `{"error":"technical_error","message":...}`.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl shared,customer,provider,catalog -am test
./mvnw -pl shared,customer,provider,catalog -am verify
./mvnw -q test-compile
```

```bash
# parte B
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl sales,purchase -am test
./mvnw -pl sales,purchase -am verify
./mvnw -pl sales,purchase,shared -am -q test-compile
```

## Progress

- [x] T-01 … T-13 (ver checklist).
- [x] T-14 — parte B: `sales/` y `purchase/` responden 503 con el cuerpo de ADR-050.
- [ ] T-15 — follow-up: gateways de datos de referencia de `shared/` y adaptadores neutros de
  referencia de `purchase/`.

## Evidencia

### RED (antes de la implementación)

El test canónico `WingestSqlExceptionTranslatorTest` se escribió **antes** que el traductor: con
el traductor sin implementar, los 10 tests fallan con `UnsupportedOperationException: not
implemented yet` (8 errores en `classify`, 1 fallo + 1 error en `handle`).

El test nuevo del gateway de `customer` también fue rojo antes del refactor: la aserción pedía la
categoría canónica (`connectivity`) y el gateway devolvía el mensaje desnudo (`db down`):

```
WingestCustomerGatewayTest.saveDataAccessException_returnsTechnicalError:50
  expected: "connectivity" but was: "db down"
```

### GREEN

```
shared     : 10 tests del traductor en verde (1 clase, 2 grupos anidados)
customer   : WingestCustomerGatewayTest (nuevo) en verde
provider   : WingestProviderGatewayTest en verde (la aserción sigue conteniendo "db down")
catalog    : WingestCatalogGatewayTest en verde (la aserción sigue conteniendo "connection refused")
```

### Comprobaciones

```
./mvnw -pl shared,customer,provider,catalog -am test   → BUILD SUCCESS (0 fallos, 0 errores)
./mvnw -pl shared,customer,provider,catalog -am verify  → BUILD SUCCESS (la capa IT requiere Docker)
./mvnw -q test-compile                                  → BUILD SUCCESS (reactor completo)
```

### Hallazgo de la auditoría

Spring 7 (el stack de Boot 4.1) **eliminó** `TransactionSynchronizationManager.setRollbackOnly()` y
`isGlobalRollbackOnly()`: el único asidero de "rollback-only" es ahora el
`TransactionStatus` (`TransactionAspectSupport.currentTransactionStatus().setRollbackOnly()`).
El traductor usa ese asidero y, cuando no hay estado de aspecto (transaction managers
programáticos como `TransactionTemplate`), registra un `debug` y sigue: nunca lanza
`NoTransactionException`.

## Evidencia — parte B

### RED (antes de la implementación)

El marcador `TechnicalFailureException` se creó primero con el `message()` sin implementar
(esqueleto), y su test falló con la razón correcta:

```
TechnicalFailureExceptionTest.technicalFailure_carriesTheClassifiedMessage:25
  java.lang.UnsupportedOperationException: not implemented yet
```

Los nueve tests de gateway fueron rojos antes de envolver las llamadas de persistencia (la
excepción `DataAccessException` se escapaba del gateway):

```
WingestSalesNoteGatewayTest.create_reports_a_technical_failure   → FAILURE (DataAccessException)
WingestSalesNoteGatewayTest.update_reports_a_technical_failure   → FAILURE
WingestSalesNoteGatewayTest.delete_reports_a_technical_failure   → FAILURE
WingestSalesNoteAuditGatewayTest.a_technical_failure_while_the_snapshot_is_read_... → FAILURE
WingestSalesNoteAuditGatewayTest.a_technical_failure_while_the_range_is_read_... → FAILURE
WingestPurchaseNoteGatewayTest.save_reports_a_technical_failure   → FAILURE
WingestPurchaseNoteGatewayTest.delete_reports_a_technical_failure → FAILURE
WingestPurchaseNoteAuditGatewayTest.findSnapshot_reports_a_technical_failure_of_the_erp → FAILURE
WingestPurchaseNoteAuditGatewayTest.findByDateRange_reports_a_technical_failure_of_the_erp → FAILURE
```

Los ocho tests de controller fueron rojos antes de añadir la rama `catch (TechnicalFailureException)`
—la excepción se escapaba al handler por defecto de Spring, que devolvía 500:

```
SalesNoteSyncControllerTest.technicalFailure_returns503WithTechnicalError
  » Servlet Request processing failed: com.digalco.erp.shared.domain.exception.TechnicalFailureException: connectivity: db down
SalesNoteDeleteControllerTest.technicalFailure_returns503WithTechnicalError  » (ídem)
SalesNoteAuditControllerTest.technicalFailure_returns503WithTechnicalError    » (ídem)  (×2: nota y lote)
PurchaseNoteSyncControllerTest.technicalFailure_returns503WithTechnicalError  » (ídem)
PurchaseNoteDeleteControllerTest.technicalFailure_returns503WithTechnicalError » (ídem)
PurchaseNoteAuditControllerTest.technicalFailure_returns503WithTechnicalError » (ídem)  (×2: nota y lote)
```

### GREEN

```
shared   : TechnicalFailureExceptionTest — 2 tests en verde
sales    : WingestSalesNoteGatewayTest (47), WingestSalesNoteAuditGatewayTest (11),
           SalesNoteSyncControllerTest, SalesNoteDeleteControllerTest, SalesNoteAuditControllerTest
purchase : WingestPurchaseNoteGatewayTest (28), WingestPurchaseNoteAuditGatewayTest (11),
           PurchaseNoteSyncControllerTest, PurchaseNoteDeleteControllerTest, PurchaseNoteAuditControllerTest
```

### Comprobaciones (parte B)

```
./mvnw -pl sales,purchase -am test                     → BUILD SUCCESS (198 tests, 0 fallos, 0 errores)
./mvnw -pl sales,purchase -am verify                    → BUILD SUCCESS (capa IT con Docker disponible)
./mvnw -pl sales,purchase,shared -am -q test-compile    → BUILD SUCCESS (exit 0)
```

### Por qué la rama 503 no queda sombreada por la de 422

`TechnicalFailureException` extiende `RuntimeException` **directly**, no `DomainException`: la rama
`catch (DomainException)` no puede capturarla. Aun así, la rama de 503 se coloca **antes** de la de
422 en los seis controllers, y el test de cada controller lo demuestra: el mismo camino de código
que antes devolvía 422 ante un `DomainException` devuelve ahora **503** ante un
`TechnicalFailureException`, con `error = "technical_error"` y el mensaje clasificado.

### Claves de operación elegidas

| Gateway | Método | Clave |
|---|---|---|
| `WingestSalesNoteGateway` | `findNoteStatus` | `sales.status` |
| `WingestSalesNoteGateway` | `create` | `sales.create` |
| `WingestSalesNoteGateway` | `update` | `sales.update` |
| `WingestSalesNoteGateway` | `delete` | `sales.delete` |
| `WingestSalesNoteAuditGateway` | `findSnapshot` | `sales.audit.snapshot` |
| `WingestSalesNoteAuditGateway` | `findSnapshotsBetween` | `sales.audit.batch` |
| `WingestPurchaseNoteGateway` | `isAlreadyInvoiced` | `purchase.status` |
| `WingestPurchaseNoteGateway` | `exists` | `purchase.exists` |
| `WingestPurchaseNoteGateway` | `save` | `purchase.save` |
| `WingestPurchaseNoteGateway` | `delete` | `purchase.delete` |
| `WingestPurchaseNoteAuditGateway` | `findSnapshot` | `purchase.audit.snapshot` |
| `WingestPurchaseNoteAuditGateway` | `findByDateRange` | `purchase.audit.batch` |

### Follow-up explícito (T-15, fuera de alcance)

Los gateways de datos de referencia de `shared/`
(`shared/.../wingest/postalcodes/`, `paymentmethods/`, `categories/`) siguen **sin** `catch
(DataAccessException)`: propagan el `DataAccessException` crudo y sus endpoints siguen contestando
**500** con el `ProblemDetail` de Spring. Además, los adaptadores neutros de referencia de
`purchase/` (`ProviderReferenceGateway`, `PaymentMethodReferenceGateway`,
`ProductReferenceGateway`) delegan en APIs públicas cuyo `boolean` de existencia **absorbe** el
error técnico de `provider/`, `customer/` y `catalog/`: un fallo de SQL se degrada a "no
encontrado" en lugar de a un 503. Ambos quedan como follow-up de TASK-21; ninguno se ha tocado en
la parte B porque están fuera de las superficies autorizadas.

## Next step

1. **Follow-up T-15:** extender el contrato 503 a los gateways de datos de referencia de `shared/`
   y a los adaptadores neutros de referencia de `purchase/`.
2. Revisar, con el owner, si el `log.error` canónico debe incluir el `operation` en el cuerpo del
   503 que Datom recibe (hoy el `message` lleva sólo la categoría y la causa).

La decisión está en
[ADR-056](../../docs/architecture/adr/ADR-056-clasificacion-canonica-fallos-sql-wingest.md).

Sin commit: el trabajo queda en el working tree a la espera de la revisión y de la autorización
explícita del usuario para `git commit` (AGENTS.md §9).

## Cierre

- **Verificación completa del reactor**: `./mvnw verify` → **BUILD SUCCESS** en los nueve
  módulos (`test-support`, `shared`, `customer`, `provider`, `catalog`, `sales`, `purchase`,
  `app`), 1492 tests en verde (0 fallos, 0 errores, 0 saltados) y la capa de integración contra
  **SQL Server real** (Testcontainers) en verde.
- **Estado**: `closed` — implementado en el código y cubierto por tests que pasan.
- **Commits**: no se ha hecho ningún commit. El trabajo queda en el working tree a la espera de
  la autorización explícita del usuario para `git commit` (AGENTS.md §9).
