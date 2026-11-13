---
id: task-27-reference-port-resilience
module: transversal
title: "TASK-27: resiliencia de los seis puertos de lectura de referencia"
status: closed
updated: 2026-11-10
rf: RF-1, RF-2, RF-3, RF-4, RF-5, RF-6, RF-7, RF-8
---

# Tracking: TASK-27 — resiliencia de los seis puertos de lectura de referencia

> **Scope:** los seis gateways de **lectura de referencia** de `shared/`, `catalog/`, `customer/` y
> `provider/`; el camino HTTP que los consume.
> **Reference:** auditoría SOLID & DRY (TASK-27),
> [ADR-056](../../docs/architecture/adr/ADR-056-clasificacion-canonica-fallos-sql-wingest.md)
> (clasificador canónico, enmendado para cubrir también los caminos de lectura) y
> [ADR-058](../../docs/architecture/adr/ADR-058-taxonomia-canonica-de-excepciones-y-contrato-http-global.md)
> (`TechnicalFailureException` y su.status 503), ADR-005 (adaptadores de referencia en `shared/`),
> ADR-050 (contrato HTTP de error).
> **Out of scope:** los caminos de escritura (ya cubiertos por TASK-21/ADR-056), el
> `@RestControllerAdvice` global (TASK-28/TASK-29) y los adaptadores neutros de referencia de
> `purchase/`, cuyo `boolean` de existencia absorbe el error técnico.

## Objective

Que **una caída del ERP durante una consulta de referencia** produzca el mismo contrato que el
resto del bridge —**503 `technical_error` con cuerpo `ErrorResponse`**— en lugar del 500 con cuerpo
vacío que devolvía Spring. En concreto: los seis gateways de lectura de referencia capturan la
`DataAccessException`, la clasifican con el traductor canónico y lanzan
`TechnicalFailureException`, y ningún caso de uso degrada ese fallo a un error de negocio.

## Problem

### 1. Seis gateways que propagan la excepción cruda

`WingestSqlExceptionTranslator` (ADR-056) es el único clasificador de fallos SQL del bridge, pero lo
consumían **sólo** los caminos de escritura y los gateways de notas de `sales/`/`purchase/`. Los
seis gateways de **lectura de referencia** no lo usaban:

| Gateway | Módulo | Fallo anterior |
|---|---|---|
| `WingestCategoryGateway` | `shared` | `DataAccessException` cruda → **500** |
| `WingestPaymentMethodGateway` (2 métodos) | `shared` | `DataAccessException` cruda → **500** |
| `WingestPostalCodeGateway` (2 métodos) | `shared` | `DataAccessException` cruda → **500** |
| `WingestProductReferenceGateway` | `catalog` | `DataAccessException` cruda → **500** |
| `WingestCustomerGateway#findReferenceByCode` | `customer` | `DataAccessException` cruda → **500** |
| `WingestProviderGateway#existsByCode` | `provider` | `DataAccessException` cruda → **500** |

Es la deuda nº 2 que el Lote 5 dejó escrita ("una caída del ERP en una consulta de referencia
sigue produciendo 500 en lugar de 503") y que TASK-21 dejó explícitamente como follow-up (T-15).

### 2. Un 500 sin cuerpo no es un contrato

La `DataAccessException` escapa hasta el handler por defecto de Spring, que devuelve un **500 con
cuerpo vacío**. El cliente de Datom recibe un 500 sin `error` ni `message`, sin la clasificación
del fallo y sin la causa raíz: el único rastro posible es el log.

### 3. El riesgo de degradar el fallo técnico a 422

Los casos de uso de `customer`, `provider` y `catalog` capturan `DomainException` para producir un
422 de negocio. Si el fallo técnico se lanzara como una excepción de `DomainException`, esos
`catch` lo convertirían en un 422 `validation` — un error de negocio donde hay un fallo
infraestructura. La jerarquía canónica de TASK-26 lo impide: `TechnicalFailureException` **no**
extiende `DomainException`.

## Design decisions

1. **Cada lectura captura `DataAccessException` y lanza
   `WingestSqlExceptionTranslator.technicalFailure(<operación>, ex)`** — el mismo clasificador
   canónico que ya usan los caminos de escritura, con la misma taxonomía (`integrity_violation`,
   `timeout`, `connectivity`, `persistence_failure`) y el mismo `log.error` con la excepción como
   último argumento (ADR-056, ADR-057).
2. **Clave de operación por lectura**, una por método:

   | Gateway | Método | Clave |
   |---|---|---|
   | `WingestCategoryGateway` | `findByCategoryText` | `category.findByCategoryText` |
   | `WingestPaymentMethodGateway` | `findByName` | `paymentMethod.findByName` |
   | `WingestPaymentMethodGateway` | `findByCode` | `paymentMethod.findByCode` |
   | `WingestPostalCodeGateway` | `findByCodeContaining` | `postalCode.findByCodeContaining` |
   | `WingestPostalCodeGateway` | `findByCountry` | `postalCode.findByCountry` |
   | `WingestProductReferenceGateway` | `existsBySku` | `product.existsBySku` |
   | `WingestCustomerGateway` | `findReferenceByCode` | `customer.findReferenceByCode` |
   | `WingestProviderGateway` | `existsByCode` | `provider.existsByCode` |

3. **El contrato HTTP no cambia de status**: sigue siendo **503** con
   `error = "technical_error"`; lo que cambia es el **cuerpo**, que deja de estar vacío y pasa a
   llevar la clasificación (`integrity_violation` / `timeout` / `connectivity` /
   `persistence_failure`) y la causa raíz en el `message`.
4. **Ningún caso de uso degrada el fallo técnico.** Verificado explícitamente en
   `PaymentMethodLocator`, `PostalCodeLocator`, `CategoryCodeResolver`,
   `PostalCodeProjectionResolver`, `SyncCustomerUseCase`, `SyncProviderUseCase` y
   `SyncProductUseCase`: como `TechnicalFailureException` no es `DomainException`, ninguno de
   sus `catch (DomainException)` la captura.
5. **`WingestCatalogGateway.syncProduct` es un caso especial**: la resolución de categoría corre
   dentro de un `try { … } catch (DataAccessException)`. `TechnicalFailureException` **no** es
   `DataAccessException`, así que escapa intacta hasta el advice — que es el comportamiento
   correcto: el fallo técnico no se reescribe en el gateway de escritura.

## Scope (autorizado)

**Modificado:**
- `shared/.../categories/repository/WingestCategoryGateway.java`
- `shared/.../paymentmethods/repository/WingestPaymentMethodGateway.java`
- `shared/.../postalcodes/repository/WingestPostalCodeGateway.java`
- `catalog/.../WingestProductReferenceGateway.java`
- `customer/.../WingestCustomerGateway.java` (`findReferenceByCode`)
- `provider/.../WingestProviderGateway.java` (`existsByCode`)
- Los tests de gateway y los tests de propagación por módulo de negocio de `shared/`, `catalog/`,
  `customer/`, `provider/`, `sales/` y `purchase/`.
- `odd/README.md`.

## Checklist

- [x] T-01 Identificados los seis gateways de lectura de referencia que propagaban la
      `DataAccessException` cruda
- [x] T-02 Asignada una clave de operación por cada uno de los ocho métodos de lectura
- [x] T-03 `WingestCategoryGateway.findByCategoryText` traduce el fallo a
      `TechnicalFailureException`
- [x] T-04 `WingestPaymentMethodGateway.findByName` y `findByCode` traducen el fallo
- [x] T-05 `WingestPostalCodeGateway.findByCodeContaining` y `findByCountry` traducen el fallo
- [x] T-06 `WingestProductReferenceGateway.existsBySku` traduce el fallo
- [x] T-07 `WingestCustomerGateway.findReferenceByCode` traduce el fallo
- [x] T-08 `WingestProviderGateway.existsByCode` traduce el fallo
- [x] T-09 Verificado que ningún caso de uso degrada la `TechnicalFailureException` a 422
- [x] T-10 Verificado que `TechnicalFailureException` escapa intacta del `catch (DataAccessException)`
      de `WingestCatalogGateway.syncProduct`
- [x] T-11 Un test por gateway (RED: `DataAccessResourceFailureException` cruda; GREEN:
      `TechnicalFailureException` con la etiqueta de clasificación)
- [x] T-12 Dos tests de propagación por módulo de negocio
- [x] T-13 ADR-056 enmendada para cubrir también los caminos de lectura
- [x] T-14 Feature document + fila del índice `odd/README.md`
- [x] T-15 `./mvnw test` y `./mvnw verify` en verde en los nueve módulos

## Criterios de aceptación

1. `grep -rn 'catch (DataAccessException' --include="*.java" shared/src/main catalog/src/main customer/src/main provider/src/main`
   → los ocho métodos de lectura de referencia delegan en
   `WingestSqlExceptionTranslator.technicalFailure(...)` y lanzan `TechnicalFailureException`.
2. `grep -rn 'technicalFailure' --include="*.java" shared/src/main catalog/src/main customer/src/main provider/src/main`
   → ocho resultados, uno por método, con las ocho claves de operación de la tabla.
3. `grep -rn 'class TechnicalFailureException' --include="*.java" shared/src/main` → no extiende
   `DomainException`: ningún `catch (DomainException)` puede capturarla.
4. El camino HTTP de una consulta de referencia rota responde **503** con
   `{"error":"technical_error","message":...}` y el `message` contiene la categoría
   (`integrity_violation` / `timeout` / `connectivity` / `persistence_failure`).
5. `WingestCatalogGateway.syncProduct` no reescribe una `TechnicalFailureException` como
   `DataAccessException`: la excepción escapa intacta.
6. `./mvnw -pl shared,catalog,customer,provider,sales,purchase test` en verde.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl shared,catalog,customer,provider,sales,purchase test
```

```bash
# Comprobaciones de forma
grep -rn 'technicalFailure' --include="*.java" shared/src/main catalog/src/main customer/src/main provider/src/main
grep -rn 'catch (DataAccessException' --include="*.java" shared/src/main catalog/src/main customer/src/main provider/src/main
```

## Progress

- [x] T-01 … T-15 (ver checklist).

## Evidencia

### RED

Un test por gateway, escritos **antes** de la traducción. En RED, la `DataAccessException` cruda
(`DataAccessResourceFailureException`) escapaba del gateway y el test fallaba por la razón
correcta: la excepción observada no era la canónica.

### GREEN

- Un test por gateway: la `DataAccessResourceFailureException` cruda pasa a ser una
  `TechnicalFailureException` **con la etiqueta de clasificación** en el mensaje
  (`connectivity` / `timeout` / `persistence_failure`, según el caso).
- Dos tests de **propagación por módulo de negocio**: el fallo técnico atraviesa los casos de uso
  sin ser degradado a 422.

### Comprobaciones

```
./mvnw test    → BUILD SUCCESS, los 9 módulos en verde
./mvnw verify  → BUILD SUCCESS, los 9 módulos en verde, ITs contra SQL Server real (Testcontainers) en verde
                 1416 tests unitarios/slice + 177 tests de integración = 1593 tests, 0 fallos, 0 errores, 0 saltados
```

## Outcome

**Qué se cerró:** los seis gateways de lectura de referencia (`WingestCategoryGateway`,
`WingestPaymentMethodGateway`, `WingestPostalCodeGateway`, `WingestProductReferenceGateway`,
`WingestCustomerGateway#findReferenceByCode` y `WingestProviderGateway#existsByCode`) capturan la
`DataAccessException` y lanzan `TechnicalFailureException` con la clasificación del traductor
canónico. Ningún caso de uso degrada ese fallo a un error de negocio. Se cierra la deuda nº 2 que
el Lote 5 dejó escrita y el follow-up T-15 de TASK-21.

**Evidencia:** un test por gateway (RED: la `DataAccessResourceFailureException` cruda; GREEN:
`TechnicalFailureException` con la etiqueta de clasificación) y dos tests de propagación por
módulo de negocio. `./mvnw test` → BUILD SUCCESS en los nueve módulos; `./mvnw verify` → BUILD
SUCCESS con los IT contra SQL Server real (Testcontainers) en verde. 1416 tests unitarios/slice +
177 tests de integración = 1593 tests, 0 fallos, 0 errores, 0 saltados.

**Cambios de comportamiento observable:** las consultas de referencia rotas pasan de **500 con
cuerpo vacío** a **503 `technical_error`** con cuerpo `ErrorResponse`, con la clasificación
(`integrity_violation` / `timeout` / `connectivity` / `persistence_failure`) y la causa raíz en el
`message`. El status del contrato no es nuevo en el bridge: es el mismo 503 que ya respondían los
caminos de escritura (ADR-056).

**Deuda que sale del lote para esta tarea:**

1. **Los adaptadores neutros de referencia de `purchase/`** (`ProviderReferenceGateway`,
   `PaymentMethodReferenceGateway`, `ProductReferenceGateway`) delegan en APIs públicas cuyo
   `boolean` de existencia **absorbe** el error técnico: un fallo de SQL se degrada a "no
   encontrado" en lugar de a un 503. **Sigue vigente.**
2. **Dos idiomas de error conviven** (`Result` sellado en `customer`/`provider`/`catalog` frente a
   excepciones en `sales`/`purchase`); la conversión no está unificada. **Sigue vigente.**
3. **`PurchaseNoteSyncError` / `PurchaseNoteDeleteError` duplican los códigos HTTP** que calcula el
   advice global. **Sigue vigente.**

Sin commit: el trabajo queda en el working tree a la espera de la autorización explícita del
usuario para `git commit` (AGENTS.md §9).
