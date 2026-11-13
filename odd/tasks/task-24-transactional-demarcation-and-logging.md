---
id: task-24-transactional-demarcation-and-logging
module: transversal
title: "TASK-24: demarcación transaccional homogénea y una convención de logging observable"
status: closed
updated: 2026-11-10
rf: RF-1, RF-2, RF-3, RF-4, RF-5, RF-6, RF-7, RF-8
---

# Tracking: TASK-24 — demarcación transaccional homogénea y una convención de logging observable

> **Scope:** la demarcación transaccional de los adaptadores Wingest de `shared/`,
> `customer/`, `provider/`, `catalog/`, `sales/` y `purchase/`; las trazas de log de la capa
> `infrastructure/`; el guard test de demarcación en `shared/`; `WingestSqlExceptionTranslator`.
> **Reference:** auditoría SOLID & DRY (TASK-24), ADR-057 (nuevo), ADR-056 (clasificación canónica
> de los fallos SQL y rollback-only), ADR-050 (contrato HTTP de error), ADR-002 §5 (Clean
> Architecture), ADR-021 (utilidades transversales en `shared/`).
> **Out of scope:** el contrato HTTP de error, las columnas físicas de Wingest, la lógica de
> negocio, el `rollbackFor` (ningún sitio), el `@ControllerAdvice` global, el MDC y el logging
> estructurado.

## Objective

Que **la demarcación transaccional de todos los adaptadores ERP sea una y la misma regla**, y que
**el logging del bridge tenga una sola gramática** que un operador pueda leer y filtrar sin
conocer la clase que escribió la línea.

## Problem

### 1. Tres gateways de lectura sin ninguna demarcación

`shared/` tiene tres gateways de **consulta pura** contra el ERP Externo, y ninguno declaraba
transacción:

| Gateway | Consultas | Anotación antes |
|---|---|---|
| `WingestPostalCodeGateway` | `findByCodeContaining`, `findByCountry` | ninguna |
| `WingestPaymentMethodGateway` | `findByName`, `findByCode` | ninguna |
| `WingestCategoryGateway` | `findByCategoryText` | ninguna |

Sin demarcación, la consulta se ejecuta **fuera** de la transacción de la petición que la origina
(Spring Data abre y cierra la suya propia). El resto del bridge sí era homogéneo: 27 anotaciones
`@Transactional` en producción, todas a nivel de método, con propagación por defecto
(`REQUIRED`), `readOnly = true` en toda consulta pura y **ningún** `rollbackFor`.

### 2. Una lectura del repositorio de contadores sin `readOnly`

`WingestNewContadorJpaRepository.findNumeroById` leía el número almacenado sin declarar
`readOnly = true`, mientras que sus tres métodos mutantes (`advanceIfGreater`, `increment`,
`incrementBy`) sí la traían, correctamente.

### 3. Un `final` que hacía decorativa cualquier anotación

Los tres gateways de lectura de `shared/` eran `public final class`. Spring aplica la demarcación
por proxy CGLIB (`spring.aop.proxy-target-class=true` por defecto) y **CGLIB no puede
subclasificar una clase `final`**: la anotación no se habría aplicado. Las clases dejan de ser
`final`, como los demás gateways del bridge, y el motivo queda escrito en el código.

### 4. Dos gramáticas de log convivían

La gramática de casa, con pares `key=value` separados por espacios:

```java
log.debug("findReferenceByCode code={}", code.value());
log.debug("syncProduct sku={}", product.sku().value());
log.info("sync {}", LogSanitizer.sanitize(dto));
```

Y la gramática de prosa, con paréntesis y comas:

```java
log.debug("Wingest JDBC containment lookup (codpais={}, postalCode={})", codpais, postalCode);
log.debug("Wingest JDBC lookup (des={})", name);
log.debug("Wingest category lookup (desadi={})", categoryText);
```

Con dos gramáticas, filtrar el log por operación exige conocer la clase que lo escribió, y
ninguna herramienta parsea una línea de forma uniforme.

### 5. El único log de fallo mezclaba prosa, dos puntos y comas

Hasta TASK-21 (ADR-056) no había **ningún** `log.error` en el código de producción: un fallo de
persistencia moría en un `Result.Error` sin rastro. ADR-056 centralizó el log de fallo en
`WingestSqlExceptionTranslator`, pero con la gramática de prosa:

```java
log.error("Wingest persistence failure: operation={}, category={}, cause={}",
        operation, category.label(), causeMessage, ex);
```

### 6. No hay infraestructura de logging estructurado

No hay `@ControllerAdvice`, ni MDC, ni encoder de logging estructurado. `LogSanitizer`
(`shared/infrastructure/util/LogSanitizer.java`) enmascara la PII del JSON de los DTO que
registran los nueve controllers, y es el único mecanismo de protección de PII del repositorio.

## Why

- **Homogeneidad**: una regla de demarcación que se cumple en 27 sitios y se rompe en 4 no es una
  regla.
- **Observabilidad**: un log con dos gramáticas no es filtrable; un fallo sin traza no es
  diagnosticable.
- **Trava**: la demarcación y la gramática se fijan con un **guard test** en el build, no con la
  memoria de quien escribe.
- **PII**: la convención no introduce datos personales; el enmascarado de `LogSanitizer` se
  mantiene y se hace explícito.

## Design decisions

1. **La demarcación vive en el ADAPTADOR**, nunca en la capa `application/` ni en el caso de uso:
   `@Transactional` es una anotación del framework y ADR-002 §5 impide que la `application/`
   dependa de él (la guarda `ApplicationLayerDependencyTest` falla el build si lo hace).
2. **Lectura → `@Transactional(readOnly = true)`**; **escritura compuesta → `@Transactional`** con la
   propagación por defecto (`REQUIRED`).
3. **Por método** cuando el adaptador mezcla lectura y escritura; **a nivel de clase** cuando todas
   sus operaciones son del mismo tipo (`WingestCounterService`).
4. **Un gateway con demarcación no es `final`**: el proxy de Spring es CGLIB y no puede
   subclasificar una clase `final`.
5. **Ninguna demarcación declara `rollbackFor`**: todos los fallos esperados son unchecked y
   Spring ya revierte ante ellos; el rollback del fallo capturado lo posee ADR-056 §2.5, que marca
   la transacción como **rollback-only**.
6. **Una sola gramática de log**: `<operación> key={} key={}`, sin prefijo de prosa, sin paréntesis y
   sin comas entre los pares; `debug` para la traza de una operación, `info` para una petición y
   `error` para un fallo, **con la excepción como último argumento**.
7. **Un mensaje de fallo nombra la operación, la categoría y la causa**, y **nunca** registra un DTO
   completo ni un payload crudo.
8. **El log de fallo está centralizado** en `WingestSqlExceptionTranslator`: es el único punto que
   conoce la taxonomía del fallo, y por tanto el único que puede nombrar la categoría.
9. **Un guard test por reflexión** fija la demarcación: `shared/src/test/java/com/digalco/erp/shared/infrastructure/erp/wingest/demarcation/TransactionalDemarcationGuardTest.java`.

## Scope (autorizado)

**Nuevo:**
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/erp/wingest/demarcation/TransactionalDemarcationGuardTest.java`
- `docs/architecture/adr/ADR-057-demarcacion-transaccional-y-logging-en-los-adaptadores-erp.md`
- este feature document.

**Se modifican:**
- `shared/.../postalcodes/repository/WingestPostalCodeGateway.java` (demarcación, `final` fuera,
  gramática de log).
- `shared/.../paymentmethods/repository/WingestPaymentMethodGateway.java` (idem).
- `shared/.../categories/repository/WingestCategoryGateway.java` (idem).
- `shared/.../counter/repository/WingestNewContadorJpaRepository.java` (`readOnly = true` en la
  lectura).
- `shared/.../error/WingestSqlExceptionTranslator.java` (gramática de casa en el `log.error` y en el
  `log.debug` del caso sin transacción).
- `odd/README.md` (fila del índice).

## Matriz de demarcación

| Adaptador | Módulo | Tipo | Anotación |
|---|---|---|---|
| `WingestPostalCodeGateway` | `shared/` | lectura | `@Transactional(readOnly = true)` (por método) |
| `WingestPaymentMethodGateway` | `shared/` | lectura | `@Transactional(readOnly = true)` (por método) |
| `WingestCategoryGateway` | `shared/` | lectura | `@Transactional(readOnly = true)` (por método) |
| `WingestNewContadorJpaRepository.findNumeroById` | `shared/` | lectura | `@Transactional(readOnly = true)` |
| `WingestNewContadorJpaRepository.advanceIfGreater / increment / incrementBy` | `shared/` | escritura | `@Transactional` |
| `WingestCounterService` | `shared/` | escritura compuesta | `@Transactional` (a nivel de clase) |
| `WingestCustomerGateway.findReferenceByCode` | `customer/` | lectura | `@Transactional(readOnly = true)` |
| `WingestCustomerGateway.save` | `customer/` | escritura compuesta | `@Transactional` |
| `WingestProviderGateway.existsByCode` | `provider/` | lectura | `@Transactional(readOnly = true)` |
| `WingestProviderGateway.save` | `provider/` | escritura compuesta | `@Transactional` |
| `WingestCatalogGateway.syncProduct` | `catalog/` | escritura compuesta | `@Transactional` |
| `WingestProductReferenceGateway.existsBySku` | `catalog/` | lectura | `@Transactional(readOnly = true)` |
| `WingestSalesNoteGateway.findNoteStatus` | `sales/` | lectura | `@Transactional(readOnly = true)` |
| `WingestSalesNoteGateway.create / update / delete` | `sales/` | escritura compuesta | `@Transactional` |
| `WingestSalesNoteAuditGateway.expectedSnapshot / findSnapshot / findSnapshotsBetween` | `sales/` | lectura | `@Transactional(readOnly = true)` |
| `WingestPurchaseNoteGateway.isAlreadyInvoiced / exists` | `purchase/` | lectura | `@Transactional(readOnly = true)` |
| `WingestPurchaseNoteGateway.save / delete` | `purchase/` | escritura compuesta | `@Transactional` |
| `WingestPurchaseNoteAuditGateway.expectedSnapshot / findSnapshot / findByDateRange` | `purchase/` | lectura | `@Transactional(readOnly = true)` |
| `ProviderReferenceGateway.existsProvider` | `purchase/` | lectura | `@Transactional(readOnly = true)` |
| `PaymentMethodReferenceGateway.existsPaymentMethod` | `purchase/` | lectura | `@Transactional(readOnly = true)` |
| `ProductReferenceGateway.existsProduct` | `purchase/` | lectura | `@Transactional(readOnly = true)` |

## Checklist

- [x] T-24-01 Guard test de demarcación escrito **antes** que el código de producción
- [x] T-24-02 RED observado: 4 de 5 aserciones del guard fallan contra el código anterior
- [x] T-24-03 `@Transactional(readOnly = true)` en las 5 consultas de los tres gateways de lectura
  de `shared/`
- [x] T-24-04 `readOnly = true` en `WingestNewContadorJpaRepository.findNumeroById`; las tres
  mutaciones siguen sin `readOnly`
- [x] T-24-05 Los tres gateways de lectura de `shared/` dejan de ser `final` (proxy CGLIB)
- [x] T-24-06 Gramática de casa en las 5 trazas `debug` de los tres gateways
- [x] T-24-07 Gramática de casa en el `log.error` y en el `log.debug` del traductor de excepciones
- [x] T-24-08 GREEN observado: 5 de 5 aserciones del guard en verde
- [x] T-24-09 ADR-057 creada con la matriz, la convención de logging y las alternativas
  descartadas
- [x] T-24-10 Feature document + fila del índice `odd/README.md`

## Acceptance criteria

1. Los tres gateways de lectura de `shared/` declaran `@Transactional(readOnly = true)` en todas sus
   consultas, y el guard test lo verifica por reflexión.
2. `WingestNewContadorJpaRepository.findNumeroById` declara `@Transactional(readOnly = true)` y sus
   tres métodos mutantes no.
3. Ningún `@Transactional` del repositorio declara `rollbackFor`.
4. `grep -rn "log.error\|log.warn" --include="*.java" */src/main/java` → **una** ocurrencia: el
   `log.error` de `WingestSqlExceptionTranslator`, con la excepción como último argumento.
5. Ninguna traza en código de producción mezcla prosa con paréntesis y comas **en la superficie de
   esta tarea**: las 5 trazas de los tres gateways y las 2 del traductor.
6. Ningún mensaje de fallo registra un DTO completo ni un payload crudo; los DTOs que se registran
   siguen pasando por `LogSanitizer`.
7. `./mvnw -pl shared -am test` en verde, `./mvnw -pl shared -am verify` en verde (ITs contra SQL
   Server real) y `./mvnw -q test-compile` sin errores en el reactor completo.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl shared -am test
./mvnw -pl shared -am verify
./mvnw -q test-compile
```

## Progress

- [x] T-24-01 … T-24-10 (ver checklist).

## Evidencia

### RED

El guard test se escribió **antes** que el código de producción. Contra el código anterior
fallaron 4 de sus 5 aserciones, por la razón correcta (falta la anotación, no un error de
compilación):

```
[ERROR] Tests run: 5, Failures: 4, Errors: 0, Skipped: 0
[ERROR]   TransactionalDemarcationGuardTest.categoryGatewayQueriesAreReadOnlyTransactions:44->assertReadOnlyTransaction:78 [WingestCategoryGateway.findByCategoryText must declare a transaction]
[ERROR]   TransactionalDemarcationGuardTest.counterRepositoryReadIsAReadOnlyTransaction:50->assertReadOnlyTransaction:78 [WingestNewContadorJpaRepository.findNumeroById must declare a transaction]
[ERROR]   TransactionalDemarcationGuardTest.paymentMethodGatewayQueriesAreReadOnlyTransactions:35->assertReadOnlyTransaction:78 [WingestPaymentMethodGateway.findByName must declare a transaction]
[ERROR]   TransactionalDemarcationGuardTest.postalCodeGatewayQueriesAreReadOnlyTransactions:26->assertReadOnlyTransaction:78 [WingestPostalCodeGateway.findByCodeContaining must declare a transaction]
```

La quinta aserción (las tres mutaciones del repositorio de contadores **no** son de sólo lectura)
ya pasaba: es la que fija que la corrección no converts las escrituras en lecturas.

### GREEN

```
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0 -- in Transactional demarcation of the shared Wingest adapters
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

### Verificación

```
./mvnw -pl shared -am test     → Tests run: 1118, Failures: 0, Errors: 0 — BUILD SUCCESS
./mvnw -pl shared -am verify   → ITs: Tests run: 52, Failures: 0, Errors: 0 — BUILD SUCCESS
./mvnw -q test-compile         → sin salida, exit 0
```

Como comprobación adicional del punto 3 del Problema (el `final` que impedía el proxy),
`./mvnw -pl app -am test` carga el contexto real de la aplicación con los nueve controllers
publicados: **BUILD SUCCESS**, 98 tests en `app/`, 0 fallos. Si el proxy CGLIB no pudiera
subclasificar las clases, el arranque habría fallado.

### Gramática de logging: antes y después

| Fichero | Antes | Después |
|---|---|---|
| `WingestPostalCodeGateway` | `log.debug("Wingest JDBC containment lookup (codpais={}, postalCode={})", ...)` | `log.debug("findByCodeContaining codpais={} postalCode={}", ...)` |
| `WingestPostalCodeGateway` | `log.debug("Wingest JDBC country-only lookup (codpais={})", ...)` | `log.debug("findByCountry codpais={}", ...)` |
| `WingestPaymentMethodGateway` | `log.debug("Wingest JDBC lookup (des={})", ...)` | `log.debug("findByName des={}", ...)` |
| `WingestPaymentMethodGateway` | `log.debug("Wingest JDBC lookup by code (forpag={})", ...)` | `log.debug("findByCode forpag={}", ...)` |
| `WingestCategoryGateway` | `log.debug("Wingest category lookup (desadi={})", ...)` | `log.debug("findByCategoryText desadi={}", ...)` |
| `WingestSqlExceptionTranslator` | `log.error("Wingest persistence failure: operation={}, category={}, cause={}", ...)` | `log.error("wingestPersistenceFailure operation={} category={} cause={}", ...)` |
| `WingestSqlExceptionTranslator` | `log.debug("No advised transaction status available to mark the transaction rollback-only", ex)` | `log.debug("markRollbackOnly skipped reason=noAdvisedTransactionStatus", ex)` |

En todos los casos se conserva la excepción como **último** argumento del `log.error`.

## Deuda conocida

1. **Trazas en la misma clase de inconsistencia, fuera de la superficie de esta tarea**:
   `shared/.../counter/service/WingestCounterService.java` (5 trazas `debug` con prosa y
   paréntesis: `"Wingest counter row created for {}"`, `"Wingest counter {} advance attempt for
   candidate {} ({} rows updated)"`, …) y el sufijo de prosa de
   `purchase/.../infrastructure/gateway/ProductReferenceGateway.java`
   (`"existsProduct productCode={} rejected by the product sku invariant"`). Quedan listados en
   ADR-057 §6.
2. **Trazas `info` con el valor sin clave**: `auditBatch startDate {} endDate {}` y
   `auditBatch from {} to {}` en los controllers de auditoría de `sales/` y `purchase/` — no son
   prosa con paréntesis, pero no siguen el par `key=value`. Fuera de la superficie.
3. **Sin MDC ni logging estructurado**: la gramática `key=value` es una convención para el ojo y el
   `grep`, no un formato parseable por máquina. Seguimiento en ADR-057 §6.
4. **Guards de demarcación fuera de `shared/`**: el guard vivo sólo alcanza a los adaptadores de
   `shared/`. Los adaptadores de `customer/`, `provider/`, `catalog/`, `sales/` y `purchase/` se
   conformes con la matriz de esta tarea, pero no tienen un guard propio.

## Next step

1. Aplicar la gramática de casa a las trazas restantes de `WingestCounterService` y al sufijo de
   `ProductReferenceGateway` (fuera de la superficie de esta tarea).
2. Decidir si se replica el guard de demarcación en los módulos de negocio.
3. Evaluar la introduction de MDC + encoder estructurado, que es la vía para que el `key=value` sea
   parseable por máquina.

La decisión está en
[ADR-057](../../docs/architecture/adr/ADR-057-demarcacion-transaccional-y-logging-en-los-adaptadores-erp.md).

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
