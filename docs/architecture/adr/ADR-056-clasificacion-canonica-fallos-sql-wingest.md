# ADR-056: Clasificación canónica de los fallos SQL de Wingest

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-09 |
| **Alcance** | `shared/application/ports/TechnicalError` (nuevo, promovido), `shared/infrastructure/erp/wingest/error/WingestSqlExceptionTranslator` (nuevo), y los adaptadores Wingest de `customer/`, `provider/` y `catalog/`. **No toca** el contrato HTTP de error (ADR-050), ni las columnas físicas de Wingest, ni la lógica de negocio. |
| **Modifica** | No modifica ADR-001 a ADR-055. **Enmienda** ADR-013 §5.4 y `odd/tasks/audit-finding-9-error-hierarchy-defer.md`, cuyo disparador ("un segundo adaptador de persistencia") se ha cumplido. **Enmienda 2026-11-15**: §2.2 (entradas `persistenceFailure(...)` y `technicalFailure(operation, causeMessage)`), §2.5 (hallazgo F-2 sobre el rollback-only en la ruta JPA) y §2.6 (el reload fallido como fallo técnico canónico en los cinco módulos). |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture), [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) (casa única cross-módulo en `shared/`), [ADR-013](./ADR-013-customer-sync-use-case-orchestration.md) §5.4 (diferimiento de la jerarquía de errores), [ADR-021](./ADR-021-shared-wingest-mapping-utilities.md) §2.1 (utilidades técnicas transversales en `shared/`), [ADR-024](./ADR-024-english-only-codebase-language-convention.md) (idioma), [ADR-050](./ADR-050-http-error-contract-standardization.md) (contrato HTTP de error) |
| **Tracking** | [`odd/tasks/task-21-wingest-sql-exception-translator.md`](../../../odd/tasks/task-21-wingest-sql-exception-translator.md) |

---

## 1. Contexto

### 1.1 Tres capturas idénticas y tres tipos duplicados

Los tres gateways Wingest que escriben en el ERP Externo capturan la excepción de persistencia
exactamente igual:

```java
// customer/.../WingestCustomerGateway.java
// provider/.../WingestProviderGateway.java
// catalog/.../WingestCatalogGateway.java
} catch (DataAccessException ex) {
    return new Result.Error<>(
            new TechnicalError.PersistenceFailure(ex.getMostSpecificCause().getMessage()));
}
```

Y el tipo que construyen está declarado tres veces, byte a byte: `TechnicalError` (interfaz
sellada, una única variante `PersistenceFailure(String message)`) vive en
`customer/application/ports/`, en `provider/application/ports/` y en `catalog/application/ports/`.

### 1.2 El diferimiento de la auditoría #9 ya no aplica

`odd/tasks/audit-finding-9-error-hierarchy-defer.md` (y ADR-013 §5.4) aplazaron la promoción de
`TechnicalError` a `shared/` con un disparador explícito: **"the second persistence-adapter
caller"**. Hoy hay tres adaptadores de persistencia. El diferimiento se cumplió y la razón por la
que se escribió dejó de existir.

### 1.3 El fallo capturado CONFIRMA la transacción

La captura ocurre **dentro** del límite `@Transactional` del propio gateway: Spring ve una salida
normal y **confirma** la transacción. `sales/` y `purchase/`, que dejan la excepción propagarse,
**deshacen**. El mismo defecto técnico tiene dos efectos opuestos según el módulo: en `customer`,
`provider` y `catalog` una escritura parcial puede quedar confirmada.

### 1.4 El fallo es invisible en el log

El repositorio no tiene ni un `log.error` ni un `log.warn`. Un fallo de base de datos no deja
rastro: el operador recibe un 503 sin ninguna pista sobre su causa, y el primer log de fallo del
bridge tiene que ser ejemplar.

### 1.5 El contrato HTTP ya está cerrado

ADR-050 §2.1 fija el cuerpo de error canónico (`ErrorResponse(error, message)`) y el status del
fallo técnico: **503** con `error = "technical_error"`. Esta ADR **no cambia** ese contrato.

## 2. Decisión

### 2.1 `TechnicalError` se promueve a `shared/application/ports/`

`shared/application/ports/` ya es la casa de los contratos cross-módulo (ADR-005, ADR-023):
`ErpCategoryGateway`, `ErpPaymentMethodGateway`, `ErpPostalCodeGateway`. `TechnicalError` es un
contrato de puerto de persistencia consumido por tres módulos, así que su casa única es ese
paquete:

```java
package com.digalco.erp.shared.application.ports;

public sealed interface TechnicalError
        permits TechnicalError.PersistenceFailure {

    String message();

    record PersistenceFailure(String message) implements TechnicalError {
    }
}
```

Las tres copias de `customer/`, `provider/` y `catalog/` **se eliminan**. Las jerarquías de error
de cada módulo (`CustomerSyncError.TechnicalError`, `ProviderSyncError.TechnicalError`,
`ProductSyncError.TechnicalError`) **conservan su nombre y su forma** (`String message`): no son una
segunda taxonomía de fallos de persistencia, sino el portador del mensaje técnico, y el mensaje
del tipo compartido viaja tal cual hasta el controller.

### 2.2 Un único clasificador canónico

El clasificador vive en la infraestructura transversal de Wingest, junto a los otros traductores
canónicos (`VatRegimeColumnTranslator`, `AgentColumnTranslator`, ADR-021 §2.1):

```
shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/error/WingestSqlExceptionTranslator.java
```

Es una **clase final de métodos estáticos** (el mismo estilo de los traductores hermanos) con cuatro
entradas:

- `public static TechnicalError.PersistenceFailure classify(DataAccessException ex)` — clasificación
  ** pura**: sin efectos de transacción, sin logging, totalmente testeable en aislamiento. Es la
  función pura de la taxonomía.
- `public static TechnicalError.PersistenceFailure handle(String operation, DataAccessException ex)`
  — la **entrada** que usan los gateways para un fallo SQL: clasifica, escribe **un** `log.error` y
  marca la transacción como rollback-only.
- `public static TechnicalError.PersistenceFailure persistenceFailure(String operation, String causeMessage)`
  — la **entrada** para un fallo de persistencia **sin** excepción SQL que clasificar (enmienda
  2026-11-15): la invariante de persistencia está rota (p. ej. el reload posterior a un UPSERT no
  devuelve la fila) pero no hay `DataAccessException` que deducir. La categoría es fija
  (`persistence_failure`), el mensaje y la línea de `log.error` son los mismos que en `handle(...)`.
- `public static TechnicalFailureException technicalFailure(String operation, String causeMessage)`
  — la **misma** falha, expuesta como excepción, para los módulos cuyo idioma de error es la
  taxonomía canónica de excepciones (ADR-058) en vez del `Result` sellado (`sales/`, `purchase/`).
  Comparte el mensaje y el `log.error` con la entrada anterior: las dos caras de un mismo fallo.

### 2.3 La taxonomía de fallos

| Categoría | Señal primaria (jerarquía de Spring) | Refinamiento (código SQL Server) |
|---|---|---|
| `integrity_violation` | `DataIntegrityViolationException` (violación de clave ajena o de constraint) | **547** |
| `timeout` | `TransientDataAccessException` (tiempo de espera de consulta, bloqueo pesimista, deadlock) | **1222** (lock timeout), **1205** (deadlock) |
| `connectivity` | `DataAccessResourceFailureException` (y `CannotGetJdbcConnectionException`) | **4060** (no se puede abrir la base de datos), **11001** (conexión rechazada), **40613** (base de datos no disponible) |
| `persistence_failure` | — (fallback) | — |

La jerarquía de Spring es la señal **primaria**; el código de error de SQL Server se consulta
**sólo** cuando la jerarquía no dice nada, y **sólo** cuando la causa más específica es una
`java.sql.SQLException` con `getErrorCode()` legible. El código es un refinamiento, nunca la única
señal: una `DataAccessResourceFailureException` con un código cualquiera sigue siendo un fallo de
conectividad.

El mensaje del error lleva **la categoría y el texto de la causa raíz**:

```
connectivity: The connection was refused
integrity_violation: The INSERT statement conflicted with the FOREIGN KEY constraint 'FK_x'
```

### 2.4 Un único `log.error`, con la causa

`handle(...)` escribe **un** `log.error` que incluye la operación, la categoría, el mensaje de la
causa **y el propio `Throwable`**:

```java
log.error("Wingest persistence failure: operation={}, category={}, cause={}",
        operation, category.label(), causeMessage, ex);
```

El repositorio nunca había registrado una causa; este es el primer log de fallo del bridge, así que
lleva el `Throwable` completo (stack trace incluido) y no sólo el mensaje.

### 2.5 La captura marca la transacción como rollback-only

Un fallo capturado no debe confirmar una escritura parcial. El mecanismo:

```java
if (!TransactionSynchronizationManager.isActualTransactionActive()) {
    return;
}
try {
    TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
} catch (NoTransactionException ex) {
    log.debug("No advised transaction status available to mark the transaction rollback-only", ex);
}
```

- La **guarda** `isActualTransactionActive()` evita por completo el camino sin transacción: en un
  test unitario, o en un gateway invocado fuera de un advice transaccional, el método **no lanza
  nunca** `NoTransactionException`.
- El `catch` es la red de seguridad para los *transaction managers* programáticos (`TransactionTemplate`),
  que no publican un estado de aspecto: ahí no hay asidero de rollback-only y se registra un
  `debug`.
- Spring 7 (el stack de Boot 4.1) eliminó `TransactionSynchronizationManager.setRollbackOnly()`:
  el **único** asidero de "rollback-only" es hoy el `TransactionStatus` del advice. Por eso el
  mecanismo es éste y no un flag global.

> **Hallazgo verificado 2026-11-15 (no resuelto — ver F-2 en
> `odd/tasks/post-save-reload-technical-failure.md`).** En la ruta **JPA** este mecanismo **no
> provoca rollback**: `AbstractTransactionStatus.setRollbackOnly()` sólo pone a `true` una bandera
> **local** del `DefaultTransactionStatus`, y `AbstractPlatformTransactionManager.processCommit`
> decide con `isGlobalRollbackOnly()`, que delegan en la bandera del `EntityTransaction` de JPA —
> que nadie marca. `JpaTransactionManager.doCommit` llama a `tx.commit()` sin consultar la local
> (verificado por bytecode sobre `spring-tx`/`spring-orm` 7.0.8). Consecuencia: una escritura
> parcial *podría* confirmarse. Afecte **también** al camino ya existente de `DataAccessException`
> (`handle(...)` → `Result.Error`), que usa el mismo mecanismo. Corregirlo exige marcar el
> `EntityTransaction` (o lanzar, con lo que el `Result.Error` se perdería) y afecta a los cinco
> módulos: pendiente de decisión del owner.

### 2.6 Los tres gateways delegan

`WingestCustomerGateway.save`, `WingestProviderGateway.save` y `WingestCatalogGateway.syncProduct`
sustituyen su bloque `catch` por una línea:

```java
} catch (DataAccessException ex) {
    return new Result.Error<>(WingestSqlExceptionTranslator.handle("customer.save", ex));
}
```

Las claves de operación son estables y descriptivas: `customer.save`, `provider.save`,
`catalog.syncProduct`.

**Enmienda 2026-11-15.** El reload fallido —el `findById` posterior al `save()` que no devuelve la
fila— **también** delega en el clasificador, a través de `persistenceFailure(...)` y no de
`handle(...)`: no hay `DataAccessException` que clasificar. Los sitios de `customer/`, `provider/` y
`catalog/` devuelven `Result.Error<TechnicalError.PersistenceFailure>` con la clave
`customer.save` / `provider.save` / `catalog.syncProduct`. Los de `sales/` y `purchase/`, cuyo
idioma de error es la excepción canónica, lanzan `TechnicalFailureException` con la clave
`sales.create` / `sales.update` / `purchase.save`. El comportamiento observable en el borde HTTP es
idéntico en los cinco: **503 `technical_error`** con el mensaje `<categoría>: <causa>`
(ADR-007 §3.8).

### 2.7 El contrato HTTP no cambia

ADR-050 sigue vigente sin enmiendas: el fallo técnico se traduce a **503** con
`error = "technical_error"` y `message` = el mensaje del error técnico. Lo único que cambia es el
**texto** de ese `message`, que ahora empieza por la categoría (`connectivity: …`). El status, el
código de error y la forma del cuerpo son idénticos.

## 3. Consecuencias

### Positivas

1. **Una sola taxonomía**: un fallo de integridad, un timeout y una caída de conexión se distinguen
   en el mensaje que llega al operador y en el log.
2. **El fallo se ve**: por primera vez hay un `log.error` con la causa completa de un fallo de
   persistencia.
3. **La captura ya no confirma**: un fallo capturado marca la transacción como rollback-only y no
   deja una escritura parcial confirmada.
4. **Una sola declaración de `TechnicalError`**: el compilador deja de permitir tres copias que
   divergen.
5. **La clasificación es testeable sin base de datos**: `classify(...)` es una función pura con
   diez tests unitarios; no hace falta un contenedor para probarla.

### Negativas

1. **El mensaje técnico cambia**: pasa a llevar la categoría delante del texto de la causa. Los
   clientes que comparen el `message` por igualdad exacta (y no por contenido) se ven afectados;
   el status y el código de error no cambian.
2. **La categoría vive en el mensaje, no en el tipo**: `TechnicalError.PersistenceFailure` sigue
   siendo mono-caso (ADR-013 §5.4 lo justificó: la persistencia sólo puede fallar
   técnicamente). Un ENUM de categorías habría roto la forma del puerto y habría couplings de
   módulo innecesarios.
3. **Fuera de un advice transaccional no hay rollback-only**: los *transaction managers*
   programáticos no publican estado de aspecto; ahí el método registra un `debug` y la transacción
   no se marca. Es una limitación de Spring 7, no de esta ADR.

## 4. Alternativas descartadas

1. **Capturar en cada gateway e inventar una taxonomía de errores por módulo.** Es lo que hace el
   código hoy (tres `catch` idénticos, tres `TechnicalError` idénticos) y es exactamente lo que la
   auditoría reporta. Se descarta porque mantiene la duplicación por módulo, impide que un cuarto
   módulo copie el patrón, y deja la clasificación en manos de quien escribe el `catch`.
2. **Dejar el `TechnicalError` en cada módulo y compartir sólo el clasificador.** Habría que
   convertir el resultado del clasificador en el tipo de cada módulo: tres conversores y tres
   taxonomías. Se descarta porque el clasificador no necesita conocer el módulo y el tipo
   persistido no aporta información que el mensaje no lleve.
3. **Capturar fuera del `@Transactional` (dejar propagar la excepción)**, como hacen `sales/` y
   `purchase/`. Es la solución más simple, pero cambia la semántica de los endpoints de
   sincronización de `customer`, `provider` y `catalog`: el fallo dejaría de traducirse a un
   `Result.Error` y llegaría al controller como una excepción no mapped (500), rompiendo el
   contrato de ADR-050. Se descarta para estos tres módulos; la unificación de `sales/` y
   `purchase/` es la parte B de TASK-21 y la trata otro worker.
4. **Un ENUM de categorías en `shared/`** (`FailureCategory.INTEGRITY`, …) como tipo del error en
   vez de como texto del mensaje. Se descarta porque `TechnicalError` es un contrato de puerto
   compartido: hacerlo enumerable ata a los módulos a una taxonomía de infraestructura y rompe la
   forma mono-caso que ADR-013 §5.4 justificó.
5. **Clasificar sólo por el código de error de SQL Server.** Se descarta porque el código no es
   siempre alcanzable (el driver y el pool pueden envolver la `SQLException`) y porque no es
   siempre específico: el código es un refinamiento de la jerarquía, no su sustituto.

## 5. Verificación

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl shared,customer,provider,catalog -am test
./mvnw -pl shared,customer,provider,catalog -am verify
./mvnw -q test-compile
```

Criterios de aceptación comprobados:

- `grep -rn "interface TechnicalError" --include="*.java" .` → **un** resultado:
  `shared/application/ports/TechnicalError.java`. No queda ninguna copia en `customer/`,
  `provider/` ni `catalog/`.
- `grep -rn "catch (DataAccessException" --include="*.java" customer/src provider/src catalog/src` →
  tres resultados, los tres con una única llamada a `WingestSqlExceptionTranslator.handle(...)`.
- `WingestSqlExceptionTranslatorTest`: diez tests (ocho de `classify`, dos de `handle`), todos en
  verde; cubren la violación de FK, el refinamiento por código SQL Server, el lock timeout, el
  deadlock, el fallo de conexión, el fallback genérico, el texto de la causa raíz, la ausencia de
  excepción fuera de transacción y el marcado rollback-only dentro de una transacción activa.
- El test de rollback-only usa un contexto Spring mínimo con un `PlatformTransactionManager` de
  prueba: **no hay base de datos** en la prueba.
- `WingestCustomerGatewayTest` (nuevo) fija que un `DataAccessException` en el guardado de cliente
  produce el error técnico canónico en vez de propagarse.

## 6. Seguimiento

1. **Parte B de TASK-21** (otro worker): `sales/` y `purchase/` deben responder 503 con el cuerpo
   de ADR-050 y la taxonomía canónica de este ADR.
2. Revisar con el owner si el `operation` debe formar parte del `message` que ve Datom (hoy sólo
   va al log).
