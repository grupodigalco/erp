---
id: post-save-reload-technical-failure
module: transversal
title: "El reload post-save sin fila es un fallo técnico canónico, no una IllegalStateException"
status: closed
updated: 2026-11-15
rf: RF-4, RF-5
---

# Feature: post-save-reload-technical-failure

## Objective

Que el fallo del **reload post-save** (el `findById` posterior a `jpaRepository.save(...)` que no
devuelve la fila) salga por la **taxonomía canónica** (ADR-056 / ADR-058) en **los cinco módulos**,
y llegue al borde HTTP como **503 `technical_error`** con cuerpo `ErrorResponse`.

El idioma de error es el de cada módulo:

| Módulo | Idioma | Expresión del fallo |
|---|---|---|
| `customer/`, `provider/`, `catalog/` | `Result` sellado | `Result.Error<TechnicalError.PersistenceFailure>` |
| `sales/`, `purchase/` | taxonomía canónica de excepciones | `TechnicalFailureException` (503) |

Hoy el fallo lanza un `IllegalStateException` crudo desde el adaptador: escapa de la taxonomía
canónica, no lo cubre ningún `@ExceptionHandler` de `GlobalExceptionHandler` y sale por el manejo
por defecto de Spring (500 sin el contrato `ErrorResponse`).

**Criterio de aceptación de la ampliación (2026-11-15):** ningún gateway de Wingest lanza una
`IllegalStateException` cruda.

## Problem

### 1. El hueco de código

`WingestCustomerGateway.save(...)` y `WingestProviderGateway.save(...)` recargan la fila
escrita (ADR-012, *reload after UPSERT*) y, si la recarga no la devuelve, lanzan:

```java
.orElseThrow(() -> new IllegalStateException(
        "Customer " + code + " missing after save (UPSERT should always leave a row)"));
```

`IllegalStateException` no pertenece a la taxonomía canónica de `shared/domain/exception/`
(ADR-058) y `GlobalExceptionHandler` **no** declara `@ExceptionHandler(Exception.class)`: la
excepción escapa al handler por defecto de Spring. El resultado es un 500 fuera del contrato
`ErrorResponse("technical_error", …)`.

### 2. El mismo hueco en los otros módulos (verificado, **fuera de alcance**)

| Módulo | Sitio | Mensaje | Idioma de error |
|---|---|---|---|
| `customer` | `WingestCustomerGateway.java:63-64` | `Customer <code> missing after save (UPSERT should always leave a row)` | `Result.Error<TechnicalError>` |
| `provider` | `WingestProviderGateway.java:58-59` | `Provider <code> missing after save (UPSERT should always leave a row)` | `Result.Error<TechnicalError>` |
| `catalog` | `WingestCatalogGateway.java:51-52` | `Product <codart> missing after save (UPSERT should always leave a row)` | `Result.Error<TechnicalError>` |
| `sales` | `WingestSalesNoteGateway.java:120-121` | `Sales note <ex>/<n> does not exist in the external ERP` | excepción (`TechnicalFailureException`) |
| `sales` | `WingestSalesNoteGateway.java:188-189` | `Sales note <ex>/<n> missing after save (UPSERT should always leave a row)` | excepción (`TechnicalFailureException`) |
| `purchase` | `WingestPurchaseNoteGateway.java:214-215` | `Purchase note <ex>/<n> missing after save (UPSERT should always leave a row)` | excepción (`TechnicalFailureException`) |

**Este documento sólo arregla `customer` y `provider`** (alcance autorizado por el owner). Los
cuatro sitios restantes se reportan como hallazgos (F-3) para decisión del owner.

### 3. No hay fábrica canónica para un fallo sin `DataAccessException`

`WingestSqlExceptionTranslator` (ADR-056) es el clasificador canónico, pero sus tres métodos
públicos (`classify`, `handle`, `technicalFailure`) **exigen un `DataAccessException`**. El
reload fallido no es una excepción SQL: es una invariante de persistencia violada. Sin una
fábrica nueva, cada gateway tendría que construir el mensaje a mano → duplicación del formato
canónico (`<categoría>: <causa>`) y de la línea de log (ADR-057) en N sitios. Ése es
exactamente el DRY que esta tarea evita.

## Design

### 1. Fábrica canónica nueva en `WingestSqlExceptionTranslator`

```java
public static TechnicalError.PersistenceFailure persistenceFailure(String operation, String causeMessage)
```

- Mismo verbo `handle` que el resto del clasificador, con la categoría fija
  `persistence_failure` (no hay excepción de la que deducir la categoría).
- Mismo formato de mensaje que `handle(...)`: `"<categoría>: <causa>"`.
- Misma gramática de log que ADR-057:
  `log.error("wingestPersistenceFailure operation={} category={} cause={}", …)`.
- Marca la transacción *rollback-only* igual que `handle(...)` (paridad de mecanismo).
- La **cara de excepción** del mismo fallo (ampliación del 2026-11-15) la produce
  `technicalFailure(operation, causeMessage)`: mismo mensaje y mismo `log.error`, para los módulos
  cuyo idioma de error es la excepción canónica y no el `Result` sellado. Las dos entradas
  comparten un único helper privado, así que el formato no puede divergir.

**Por qué en el traductor y no en un `TechnicalError` de `application/`:** el traductor es el
dueño canónico de "producir un `TechnicalError` con el mensaje y el log canónicos" (ADR-056 +
ADR-057). Un `TechnicalError` de `application/` no debe loguear, y una fábrica propia en cada
gateway duplicaría el formato.

### 2. `customer` — `WingestCustomerGateway.save`

```java
Integer code = customer.identification().code().value();
Optional<CustomerEntity> reloaded = jpaRepository.findById(code);
if (reloaded.isEmpty()) {
    return new Result.Error<>(WingestSqlExceptionTranslator.persistenceFailure(
            "customer.save",
            "Customer " + code + " missing after save (UPSERT should always leave a row)"));
}
return new Result.Ok<>(CustomerEntityMapper.toDomain(
        reloaded.get(), paymentMethodProjection, postalProjection));
```

### 3. `provider` — `WingestProviderGateway.save`

Idéntico, con `"provider.save"` y `"Provider <codpro> missing after save (…)"`.

**Por qué `Optional` explícito y no `orElseThrow`:** el `orElseThrow` es exactamente lo que
produce la excepción fuera de la taxonomía. La rama explícita devuelve el `Result.Error` que el
puerto ya declara.

### 4. `catalog`, `sales` y `purchase` (ampliación del 2026-11-15)

- `catalog`: espejo exacto del de `customer`, con `"catalog.syncProduct"`.
- `sales` y `purchase`: el idioma de error es la excepción canónica, así que el fallo sale como
  `throw WingestSqlExceptionTranslator.technicalFailure(<operación>, <causa>)`. La clave de
  operación se propaga a los helpers privados (`rehydrate`, `verifyReconciledLines`) para que el
  `log.error` diga qué operación falló.
- `sales.update` sobre una nota que el ERP no tiene: `SalesNoteNotFoundException` (404), no un
  503 — ver F-3.

### 5. Contrato HTTP resultante

```
Result.Error<TechnicalError.PersistenceFailure>
    → SyncCustomerUseCase / SyncProviderUseCase / SyncProductUseCase
    → CustomerSyncError.TechnicalError / ProviderSyncError.TechnicalError / ProductSyncError.TechnicalError
    → 503  {"error":"technical_error","message":"persistence_failure: Customer 1 missing after save (UPSERT should always leave a row)"}

TechnicalFailureException
    → GlobalExceptionHandler (advice global, ADR-058)
    → 503  {"error":"technical_error","message":"persistence_failure: Sales note 2026/42 missing after save (UPSERT should always leave a row)"}
```

El último eslabón (`TechnicalError` → `CustomerSyncError.TechnicalError`) ya está cubierto por
`SyncCustomerUseCaseTest.persistenceFailure_wrappedAsTechnicalError`; el borde HTTP, por
`CustomerControllerSyncTest.technicalError_returns503`. **Esta tarea añade el eslabón que
faltaba**: el propio adaptador.

## Scope (autorizado)

**Modificado (primera entrega — `customer/` y `provider/`):**
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/error/WingestSqlExceptionTranslator.java`
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/adapter/WingestCustomerGateway.java`
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderGateway.java`
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/adapter/WingestCustomerGatewayTest.java`
- `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderGatewayTest.java`
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/http/controller/CustomerControllerTechnicalFailureTest.java` (nuevo)
- `provider/src/test/java/com/digalco/erp/provider/infrastructure/http/controller/ProviderControllerTechnicalFailureTest.java` (nuevo)

**Modificado (ampliación del 2026-11-15 — `catalog/`, `sales/` y `purchase/`):**
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/error/WingestSqlExceptionTranslator.java`
      (nueva entrada `technicalFailure(operation, causeMessage)`, la cara de excepción del mismo fallo)
- `catalog/src/main/java/com/digalco/erp/catalog/infrastructure/erp/wingest/gateway/WingestCatalogGateway.java`
- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/gateway/WingestSalesNoteGateway.java`
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/gateway/WingestPurchaseNoteGateway.java`
- `catalog/src/test/java/com/digalco/erp/catalog/infrastructure/erp/wingest/gateway/WingestCatalogGatewayTest.java`
- `sales/src/test/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/gateway/WingestSalesNoteGatewayTest.java`
- `purchase/src/test/java/com/digalco/erp/purchase/infrastructure/erp/wingest/gateway/WingestPurchaseNoteGatewayTest.java`
- `catalog/src/test/java/com/digalco/erp/catalog/infrastructure/http/controller/ProductTechnicalFailureTest.java` (nuevo)
- `sales/src/test/java/com/digalco/erp/sales/note/infrastructure/http/controller/SalesNoteTechnicalFailureTest.java` (nuevo)
- `purchase/src/test/java/com/digalco/erp/purchase/infrastructure/http/controller/PurchaseNoteTechnicalFailureTest.java` (nuevo)
- `docs/architecture/adr/ADR-007-*.md` (§3.8), `docs/architecture/adr/ADR-056-*.md` (§2.2, §2.5, §2.6, cabecera)

**Documentación:**
- `odd/README.md`
- `odd/tasks/wingest-customer-gateway-findbycode-projection-extraction.md` (cierre por superseded)

**Fuera de alcance:**
- La semántica de *rollback* de la transacción (hallazgo F-2) — ver abajo.
- Las `IllegalStateException` crudas que quedan en `shared/` y en un traductor de `provider/`
  (hallazgo F-4) — ver abajo.
- `docs/design/customers/customer-flow-diagram.svg` — los desajustes del diagrama son un
  encargo aparte (no autorizado en esta tarea).

## Checklist

- [x] T-01 Verificado el hueco en `customer`, `provider`, `catalog`, `sales` y `purchase`
- [x] T-02 Verificado por bytecode (Spring 7.0.8) que `Result.Error` +
      `markRollbackOnly()` **no** provoca `UnexpectedRollbackException` en la ruta JPA, y por
      tanto el `Result.Error` llega al borde HTTP
- [x] T-03 Fábrica canónica `persistenceFailure(...)` en `WingestSqlExceptionTranslator`
- [x] T-04 `WingestCustomerGateway.save` → `Result.Error` en el reload fallido
- [x] T-05 `WingestProviderGateway.save` → `Result.Error` en el reload fallido
- [x] T-06 Test unitario del gateway (customer) — RED → GREEN
- [x] T-07 Test unitario del gateway (provider) — RED → GREEN
- [x] T-08 Test de cadena al borde HTTP (customer): gateway real → use case real → controller
      real ⇒ 503 `technical_error`
- [x] T-09 Test de cadena al borde HTTP (provider): ídem
- [x] T-10 Enmienda de ADR-056 (taxonomía) y ADR-007 §3.8 (reload post-UPSERT)
- [x] T-11 Cierre del draft huérfano `wingest-customer-gateway-findbycode-projection-extraction`
      (superado por ADR-051) + fila de `odd/README.md`
- [x] T-12 `./mvnw test` en verde en los nueve módulos
- [x] T-13 **Ampliación**: entrada canónica `technicalFailure(operation, causeMessage)` en
      `WingestSqlExceptionTranslator` (la cara de excepción del mismo fallo, mensaje y log
      compartidos con `persistenceFailure(...)`)
- [x] T-14 `WingestCatalogGateway.syncProduct` → `Result.Error` en el reload fallido
- [x] T-15 `WingestSalesNoteGateway`: reload fallido y reconciliación incompleta →
      `TechnicalFailureException`; `update` sobre una nota que el ERP no tiene →
      `SalesNoteNotFoundException` (404, no 503: el ERP está vivo, la fila no existe)
- [x] T-16 `WingestPurchaseNoteGateway`: reload fallido y reconciliación incompleta →
      `TechnicalFailureException`
- [x] T-17 Tests RED de gateway en `catalog`, `sales` y `purchase` (6 tests) — RED observado con
      la `IllegalStateException` original
- [x] T-18 Tests de cadena al borde HTTP en `catalog`, `sales` y `purchase` ⇒ 503
      `technical_error`
- [x] T-19 Criterio de aceptación verificado: `grep -rn "IllegalStateException" */src/main/java/`
      → **cero** ocurrencias en gateways y adaptadores
- [x] T-20 Enmiendas de ADR-007 §3.8 y ADR-056 §2.2/§2.5/§2.6 (los cinco módulos)
- [x] T-21 `./mvnw install -DskipTests` + `./mvnw test` en verde en los nueve módulos

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw test
```

## Hallazgos abiertos (NO arreglados aquí)

### F-1 — Ningún test cubría el reload post-save — **CERRADO**

`grep -rn "missing after save" --include="*.java"` sólo encontraba código de producción: el
reload fallido estaba **sin cobertura** en los cinco módulos. Ahora hay un test por módulo
(6 tests de gateway + 3 de cadena al borde HTTP).

### F-2 — `markRollbackOnly()` no hace rollback en la ruta JPA (hallazgo preexistente)

Verificado por bytecode sobre `spring-tx-7.0.8` / `spring-orm-7.0.8`:

1. `TransactionAspectSupport.currentTransactionStatus()` devuelve el `DefaultTransactionStatus`
   de la transacción, y `AbstractTransactionStatus.setRollbackOnly()` sólo pone a `true` una
   bandera **local** (`rollbackOnly`) — no propaga al `EntityTransaction`.
2. `AbstractPlatformTransactionManager.processCommit` decide con
   `status.isGlobalRollbackOnly()`, que delegan en
   `SmartTransactionObject.isRollbackOnly()` → la bandera del `EntityTransaction` de JPA —
   que nadie marca.
3. `JpaTransactionManager.doCommit` llama a `tx.commit()` sin consultar la bandera local.

Consecuencia: **el `markRollbackOnly()` del traductor es hoy un no-op para la ruta JPA**, así que
una escritura parcial *podría* commitearse. Afecta **también** al camino ya existente de
`DataAccessException` (`handle(...)` → `Result.Error`), que es el mismo mecanismo.

No se arregla aquí: cambiarlo exige marcar el `EntityTransaction` de JPA (o lanzar, con lo que
el `Result.Error` se perdería), y afecta a los cinco módulos. Se reporta para decisión del owner.

### F-3 — El mismo hueco en `catalog`, `sales` y `purchase` — **CERRADO (2026-11-15)**

Cuatro sitios más (ver tabla de §Problem), ampliados a seis con las dos `IllegalStateException`
de reconciliación. `catalog` usa `Result.Error<TechnicalError>` (igual que `customer`/`provider`);
`sales` y `purchase` lanzan `TechnicalFailureException` (503 por `GlobalExceptionHandler`).

**Desviación deliberada respecto de la instrucción literal.** La instrucción era "lanzar
`TechnicalFailureException`" en `sales`/`purchase`. Eso se aplicó a los **tres** sitios de fallo
técnico (reload fallido y reconciliación incompleta), pero **no** al caso `update` sobre una nota
que el ERP no tiene (`WingestSalesNoteGateway.update`): ahí el ERP **está vivo** y lo que falta es
la fila, así que un 503 haría que Datom reintentara para siempre una nota que nunca va a existir.
La excepción canónica de esa condición ya existía y lleva el mismo mensaje:
`SalesNoteNotFoundException` (→ `NotFoundException` → **404**). Es la respuesta de ADR-058 para
"el recurso no existe", y es la que ya usa `DeleteSalesNoteUseCase`.

### F-4 — Quedan `IllegalStateException` crudas fuera de los gateways (hallazgo preexistente)

El criterio de aceptación de esta tarea es "ningún **gateway** de Wingest lanza `IllegalStateException`
cruda", y se cumple (`grep` → cero). Pero quedan cinco grupos fuera de los gateways, con la misma
naturaleza (invariantes rotas sin excepción que clasificar) y **fuera del alcance autorizado**:

| Sitio | Nº | Qué es |
|---|---|---|
| `shared/.../wingest/counter/service/WingestCounterService.java` | 4 | la fila del contador desaparece antes del incremento, o su número falta después |
| `provider/.../mapper/commercial/ProviderIsoStatusColumnTranslator.java` | 3 | `estiso` nulo, no numérico o fuera de rango (corrupción de datos) |
| `shared/.../paymentmethods/mapper/PaymentConditionsColumnTranslator.java` | 1 | condición de forma de pago desconocida |
| `shared/.../identification/TipodniColumnCodes.java` | 2 | `tipodni` nulo o desconocido |
| `shared/.../application/strategy/PostalCodeLookupStrategyFactory.java` | 2 | país sin estrategia de lookup |

**El primero es el urgente**: `WingestCounterService` está en el camino de escritura de `sales/` y
`purchase/`, así que un `IllegalStateException` ahí sale como **500 fuera del contrato**, igual que
el defecto que esta tarea acaba de cerrar. La fábrica canónica ya existe:
`WingestSqlExceptionTranslator.technicalFailure(operation, causeMessage)`. Se recomienda como
próxima rebanada.

## Outcome

**Qué se cerró:** el reload post-save fallido sale por la taxonomía canónica en **los cinco
módulos** y llega al borde HTTP como **503 `technical_error`** con cuerpo `ErrorResponse`:

| Módulo | Expresión | Clave de operación |
|---|---|---|
| `customer/` | `Result.Error<TechnicalError.PersistenceFailure>` | `customer.save` |
| `provider/` | `Result.Error<TechnicalError.PersistenceFailure>` | `provider.save` |
| `catalog/` | `Result.Error<TechnicalError.PersistenceFailure>` | `catalog.syncProduct` |
| `sales/` | `TechnicalFailureException` | `sales.create` / `sales.update` |
| `purchase/` | `TechnicalFailureException` | `purchase.save` |

El mensaje canónico es `"persistence_failure: <entidad> <clave> missing after save (UPSERT should
always leave a row)"`. Además, las dos `IllegalStateException` de reconciliación incompleta
(`sales/`, `purchase/`) y la del `update` de `sales/` sobre una nota que el ERP no tiene (ahora
`SalesNoteNotFoundException`, 404) salen ya por la taxonomía canónica.

**Criterio de aceptación verificado:**

```
grep -rn "IllegalStateException" --include="*.java" */src/main/java/ | grep -i "gateway\|adapter"
→ (vacío)
```

**Evidencia (RED → GREEN).**

- **RED (customer)**: `WingestCustomerGatewayTest.saveWithoutReloadedRow_returnsTechnicalError`
  falló con
  `java.lang.IllegalStateException: Customer 1234567 missing after save (UPSERT should always leave a row)`
  en `WingestCustomerGateway.java:63` — falló **por la razón correcta**, no por un error de compilación.
- **RED (provider)**: `WingestProviderGatewayTest.saveWithoutReloadedRow_returnsTechnicalError`
  falló con
  `java.lang.IllegalStateException: Provider 1234567 missing after save (UPSERT should always leave a row)`.
- **RED (catalog)**: `WingestCatalogGatewayTest.theReloadThatFindsNoRowBecomesATechnicalError`
  falló con `IllegalStateException: Product SKU-42 missing after save (…)`.
- **RED (sales)**: los tres tests nuevos fallaron porque el throwable real era
  `IllegalStateException` y no el canónico.
- **RED (purchase)**: los dos tests nuevos fallaron por la misma razón.
- **GREEN**: los 6 tests de gateway y los 5 tests de cadena al borde HTTP (`customer`, `provider`,
  `catalog`, `sales`, `purchase`) pasan; cada test de cadena comprueba **503** +
  `{"error":"technical_error","message":"persistence_failure: … missing after save …"}`.
- **Dientes de los tests**: en `catalog`, `sales` y `purchase` se comprobó que el test falla si se
  espera `HttpStatus.OK` (`expected: 200 OK but was: 503 SERVICE_UNAVAILABLE`) y vuelve a pasar al
  restaurar la expectativa.
- **Suite completa**: `./mvnw install -DskipTests` + `./mvnw test` → **BUILD SUCCESS** en los nueve
  módulos, 0 fallos, 0 errores, 0 saltados.

**Nota sobre el borde HTTP de `sales/` y `purchase/`.** Sus controllers **no** capturan
excepciones: dejan que la `TechnicalFailureException` salga y la traduce el advice global
(`GlobalExceptionHandler`), que es el borde HTTP único del bridge (ADR-058). Los tests de cadena
de esos dos módulos invocan el advice real con la excepción real (con un `HttpServletRequest`
simulado), en vez de un `ResponseEntity` devuelto por el controller. Es la misma frontera, sin
arrancar un contexto de Spring.

**Gotcha encontrado durante la ejecución**: `./mvnw -pl customer,provider test` resolvió el
JAR hermano de `shared` desde el repo local obsoleto y falló con
`NoSuchMethodError: WingestSqlExceptionTranslator.persistenceFailure(...)`. Es el gotcha de
AGENTS.md §6.3: un `./mvnw install -DskipTests` previo lo resuelve. Reproducible, no es un
defecto del cambio.

**Deuda que sale:** F-2 (rollback real en la ruta JPA) y F-4 (las `IllegalStateException` crudas
que quedan fuera de los gateways, con `WingestCounterService` como la urgente).

**Commit:** pendiente de autorización explícita del owner (AGENTS.md §9). El trabajo queda en
el working tree de la rama `fix/post-save-reload-technical-error`.
