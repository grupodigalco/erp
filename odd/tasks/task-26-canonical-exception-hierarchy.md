---
id: task-26-canonical-exception-hierarchy
module: transversal
title: "TASK-26: taxonomía canónica de excepciones del bridge"
status: closed
updated: 2026-11-10
rf: RF-1, RF-2, RF-3, RF-4, RF-5, RF-6, RF-7, RF-8
---

# Tracking: TASK-26 — taxonomía canónica de excepciones del bridge

> **Scope:** `shared/domain/exception/`; las excepciones de negocio de `sales/` y `purchase/`; los
> `IllegalArgumentException` crudas del dominio y de la aplicación de `purchase/`.
> **Reference:** auditoría SOLID & DRY (TASK-26),
> [ADR-058](../../docs/architecture/adr/ADR-058-taxonomia-canonica-de-excepciones-y-contrato-http-global.md)
> §2.1 (árbol) y §2.3 (tabla de mapeo), ADR-056 (clasificación canónica de los fallos SQL),
> ADR-050 (contrato HTTP de error y §6 item 1, resuelto por ADR-058), ADR-024 (idioma).
> **Out of scope:** el `@RestControllerAdvice` global (TASK-28/TASK-29), la unificación del idioma
> `Result`/excepción entre módulos y el contrato HTTP observado por los tests, salvo el único
> cambio de status que se documenta abajo.

## Objective

Que **una sola jerarquía de excepciones** gobierne el bridge, con **categorías semánticas**
—400, 404, 409, 422 y 503— y una **garantía estructural** de que un fallo técnico del ERP nunca
pueda degradarse a un error de negocio. En concreto: una jerarquía canónica en
`shared/domain/exception/` con cuatro categorías de error de negocio y una de error técnico,
`ErrorCodeAware` como contrato del código de error estable, y ninguna `IllegalArgumentException`
cruda en el dominio ni en la aplicación.

## Problem

### 1. Cuatro álgebras de error sin relación entre sí

1. `DomainException` (abstracta) → `MalformedPayloadException` (abstracta) en
   `shared/domain/exception/`, con ~35 subclases de valor (`Invalid*Exception`) repartidas por
   `shared/`, `customer/`, `provider/`, `catalog/`, `sales/` y `purchase/`.
2. `TechnicalFailureException`, que **hereda de `RuntimeException`, no de `DomainException`** —
   deliberadamente, para que ningún `catch (DomainException)` de un caso de uso lo degrade a 422.
3. Excepciones de negocio de módulo que heredan de `DomainException` **sin categoría semántica**:
   `SalesNoteAlreadyInvoicedException`, `PurchaseNoteAlreadyInvoicedException` (conflicto de estado
   → 409), `SalesNoteNotFoundException` (documento ausente → 404) y las tres de referencia ausente
   (`customer_not_found`, `payment_method_not_found`, `product_not_found` → 422).
4. `IllegalArgumentException` cruda en el dominio de `purchase/` (`PurchaseNote`,
   `PurchaseNoteId`) y en `AuditPurchaseNoteBatchUseCase`.

El resultado es que cada controller repite su propia escalera de `catch` con la categoría
correcta, y el código de error (`already_invoiced`, `not_found`, `customer_not_found`, …) vive
duplicado en cada controller.

### 2. Una excepción de negocio sin categoría: el "ya facturado"

`SalesNoteAlreadyInvoicedException` y `PurchaseNoteAlreadyInvoicedException` heredan de
`DomainException`, así que cualquier `catch (DomainException)` las convierte en **422**. Semánticamente
son un **conflicto de estado**: el documento existe y no puede modificarse porque ya tiene factura
(ADR-025, ADR-038). El 409 se codifica a mano en cada controller, y la corrección depende de que
la escalera de `catch` tenga el orden correcto.

### 3. `IllegalArgumentException` cruda: un error de programación reportado como payload

`PurchaseNote` y `PurchaseNoteId` lanzan `IllegalArgumentException` cuando se viola un invariante,
y `AuditPurchaseNoteBatchUseCase` la lanza cuando el rango de fechas es inválido. En el borde HTTP,
`PurchaseNoteAuditController` y `PurchaseNoteDeleteController` capturan `IllegalArgumentException`
junto a `MalformedPayloadException` para el 400, de modo que un **error de programación** se reporta
como **payload malformado**. La razón semántica del 400 se pierde.

### 4. `catch (DomainException | IllegalArgumentException)`

`SyncPurchaseNoteUseCase` captura ambas. Con `IllegalArgumentException` cruda en el dominio, esa
captura era necesaria; sin ella, capturar `IllegalArgumentException` degrada un error de
programación a un 422 de negocio.

## Design decisions

1. **Una jerarquía canónica en `shared/domain/exception/`** (ADR-058 §2.1):

```
RuntimeException
├── DomainException (abstract)                → 422 validation
│   ├── MalformedPayloadException (abstract)  → 400 validation
│   ├── NotFoundException (abstract)          → 404 not_found
│   ├── MissingReferenceException (abstract)  → 422 <errorCode>
│   └── ConflictException (abstract)          → 409 <errorCode>
└── TechnicalFailureException                 → 503 technical_error
```

2. **`ErrorCodeAware`** — interfaz plana en `shared/domain/exception/` con un único método
   `String errorCode()`. La implementan `NotFoundException` (código fijo `not_found`),
   `MissingReferenceException` y `ConflictException` (el código entra por constructor). Es el
   contrato que permite al advice global mapear el status sin conocer cada subclase.
3. **`TechnicalFailureException` queda deliberadamente fuera de `DomainException`**: garantiza que
   ningún `catch (DomainException)` degrade un fallo técnico a 422. Es una garantía **estructural**,
   no una convención.
4. **Migraciones de `sales/`:**
   - `SalesNoteAlreadyInvoicedException` → `ConflictException` (`already_invoiced`).
   - `SalesNoteNotFoundException` → `NotFoundException`.
   - `SalesNoteCustomerNotFoundException` → `MissingReferenceException` (`customer_not_found`).
   - `SalesNotePaymentMethodNotFoundException` → `MissingReferenceException`
     (`payment_method_not_found`).
   - `SalesNoteProductNotFoundException` → `MissingReferenceException` (`product_not_found`).
   - `SalesNotePaymentMethodLookupException` → `TechnicalFailureException`.
5. **Migraciones de `purchase/`:** `PurchaseNoteAlreadyInvoicedException` → `ConflictException`
   (`already_invoiced`).
6. **Dos excepciones nuevas en `purchase/`:**
   - `InvalidPurchaseNoteException` (`extends DomainException` → 422) sustituye a los
     `IllegalArgumentException` crudos de `PurchaseNote` y `PurchaseNoteId`.
   - `InvalidAuditBatchRangeException` (`extends MalformedPayloadException` → 400) sustituye a la
     de `AuditPurchaseNoteBatchUseCase`.
   `InvalidPurchaseNoteValueException` (`extends MalformedPayloadException` → 400) ya existía desde
   TASK-11 y se conserva: es la categoría canónica del valor inválido de la nota.
7. **Se retira el `catch (DomainException | IllegalArgumentException)` residual de
   `SyncPurchaseNoteUseCase`**: sin `IllegalArgumentException` cruda que capturar, capturar esa
   excepción degradaba un error de programación a un 422 de negocio.
8. **La tabla de mapeo excepción → status → `error`** es la de ADR-058 §2.3; el advice global que
   la aplica es TASK-28/TASK-29.

## Scope (autorizado)

**Nuevo en `shared/domain/exception/`:** `NotFoundException.java`, `MissingReferenceException.java`,
`ConflictException.java`, `ErrorCodeAware.java`.

**Nuevo en `purchase/`:** `purchase/.../domain/exception/InvalidPurchaseNoteException.java`,
`purchase/.../application/error/InvalidAuditBatchRangeException.java`.

**Modificado:**
- `sales/`: las cinco excepciones migradas y sus consumidores.
- `purchase/`: `PurchaseNoteAlreadyInvoicedException`, `PurchaseNote`, `PurchaseNoteId`,
  `AuditPurchaseNoteBatchUseCase`, `SyncPurchaseNoteUseCase`.
- Los tests correspondientes de `shared/`, `sales/` y `purchase/`.
- `odd/README.md`.

## Checklist

- [x] T-01 Definido el árbol canónico de excepciones (ADR-058 §2.1)
- [x] T-02 `ErrorCodeAware` creado como contrato plano del código de error
- [x] T-03 `NotFoundException` creada (código fijo `not_found`)
- [x] T-04 `MissingReferenceException` creada (código por constructor)
- [x] T-05 `ConflictException` creada (código por constructor)
- [x] T-06 `TechnicalFailureException` verificada **fuera** de `DomainException`
- [x] T-07 `SalesNoteAlreadyInvoicedException` y `PurchaseNoteAlreadyInvoicedException` migradas a
      `ConflictException`
- [x] T-08 `SalesNoteNotFoundException` migrada a `NotFoundException`
- [x] T-09 Las tres excepciones de referencia ausente migradas a `MissingReferenceException`
- [x] T-10 `SalesNotePaymentMethodLookupException` migrada a `TechnicalFailureException`
- [x] T-11 `InvalidPurchaseNoteException` creada y sustituye a los `IllegalArgumentException` de
      `PurchaseNote` y `PurchaseNoteId`
- [x] T-12 `InvalidAuditBatchRangeException` creada y sustituye a la de
      `AuditPurchaseNoteBatchUseCase`
- [x] T-14 Retirado el `catch (DomainException | IllegalArgumentException)` residual de
      `SyncPurchaseNoteUseCase`
- [x] T-15 Test canónico `ExceptionHierarchyTest` con un test por comportamiento (10 tests)
- [x] T-16 ADR-058 redactada
- [x] T-17 Feature document + fila del índice `odd/README.md`
- [x] T-18 `./mvnw test` y `./mvnw verify` en verde en los nueve módulos

## Criterios de aceptación

1. `ls shared/src/main/java/com/digalco/erp/shared/domain/exception/` → contiene
   `DomainException`, `MalformedPayloadException`, `NotFoundException`,
   `MissingReferenceException`, `ConflictException`, `TechnicalFailureException` y
   `ErrorCodeAware`.
2. `grep -n 'extends' shared/src/main/java/com/digalco/erp/shared/domain/exception/*.java` → las
   cuatro categorías de negocio (400 / 404 / 409 / 422) extienden `DomainException`, y
   `NotFoundException`, `MissingReferenceException` y `ConflictException` implementan además
   `ErrorCodeAware`.
3. `grep -n 'extends' shared/src/main/java/com/digalco/erp/shared/domain/exception/TechnicalFailureException.java`
   → extiende `RuntimeException`, **no** `DomainException`.
4. `grep -rn 'new IllegalArgumentException' --include="*.java" purchase/src/main` → **vacío**: no
   queda ninguna `IllegalArgumentException` cruda en el dominio ni en la aplicación de `purchase`.
5. `grep -rn 'catch (DomainException | IllegalArgumentException)' --include="*.java" */src/main`
   → **vacío**.
6. `grep -rn 'class .*AlreadyInvoicedException' --include="*.java" */src/main` → las dos heredan de
   `ConflictException`.
7. `grep -rn 'class .*NotFoundException' --include="*.java" */src/main` → las de documento ausente
   heredan de `NotFoundException`; las de referencia ausente heredan de
   `MissingReferenceException`.
8. `./mvnw -pl shared,sales,purchase test` en verde.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl shared,sales,purchase test
```

```bash
# Comprobaciones de forma
ls shared/src/main/java/com/digalco/erp/shared/domain/exception/
grep -rn 'new IllegalArgumentException' --include="*.java" purchase/src/main
grep -rn 'catch (DomainException | IllegalArgumentException)' --include="*.java" */src/main
```

## Progress

- [x] T-01 … T-18 (ver checklist).

## Evidencia

### RED

El test canónico `shared/src/test/java/com/digalco/erp/shared/domain/exception/ExceptionHierarchyTest.java`
se escribió **antes** que la implementación: **no compilaba**, porque los cuatro tipos nuevos
(`NotFoundException`, `MissingReferenceException`, `ConflictException`, `ErrorCodeAware`) no
existían todavía. Ése es el RED de esta tarea.

### GREEN

```
shared : ExceptionHierarchyTest — 10 tests en verde (un test por comportamiento)
```

Los 10 tests cubren, uno a uno: la taxonomía de las cuatro categorías de negocio, la herencia de
cada una, el código fijo de `NotFoundException`, el código por constructor de
`MissingReferenceException` y `ConflictException`, la conformidad con `ErrorCodeAware`, la
exclusión deliberada de `TechnicalFailureException` de `DomainException`, y la sustitución de las
`IllegalArgumentException` crudas de `purchase/` por las dos excepciones canónicas.

### Comprobaciones

```
./mvnw test    → BUILD SUCCESS, los 9 módulos en verde
./mvnw verify  → BUILD SUCCESS, los 9 módulos en verde, ITs contra SQL Server real (Testcontainers) en verde
                 1416 tests unitarios/slice + 177 tests de integración = 1593 tests, 0 fallos, 0 errores, 0 saltados
```

## Outcome

**Qué se cerró:** `shared/domain/exception/` contiene la jerarquía canónica completa
(`DomainException`, `MalformedPayloadException`, `NotFoundException`, `MissingReferenceException`,
`ConflictException`, `TechnicalFailureException`, `ErrorCodeAware`). Las excepciones de `sales/` y
`purchase/` heredan de las bases canónicas, y las dos excepciones nuevas de `purchase/`
(`InvalidPurchaseNoteException`, `InvalidAuditBatchRangeException`) sustituyen a las
`IllegalArgumentException` crudas. La tabla de mapeo excepción → status → `error` queda fijada en
ADR-058 §2.3.

**Evidencia:** `ExceptionHierarchyTest` — 10 tests, uno por comportamiento (RED: los cuatro tipos
nuevos no existían y el test no compilaba; GREEN: 10/10). `./mvnw test` → BUILD SUCCESS en los
nueve módulos; `./mvnw verify` → BUILD SUCCESS con los IT contra SQL Server real (Testcontainers)
en verde. 1416 tests unitarios/slice + 177 tests de integración = 1593 tests, 0 fallos, 0 errores,
0 saltados.

**Cambios de comportamiento observable — uno solo:**
`SalesNotePaymentMethodLookupException` pasa a ser `TechnicalFailureException`. Antes escapaba a
todos los controllers y devolvía un **500 con cuerpo vacío**, mientras su OpenAPI promete **503
`technical_error`**; ahora responde **503 `technical_error`** con cuerpo `ErrorResponse`. Es el
único cambio de status observable del TASK-26.

El resto del contrato HTTP observado no cambia: mismo estado, mismo `error`, mismo mensaje.

**Deuda que sale del lote para esta tarea:**

1. **Dos idiomas de error conviven**: `customer`, `provider`, `catalog` y parte de `purchase`
   devuelven `Result` con error sellado; `sales` lanza excepciones. La conversión excepción ↔
   `Result` no está unificada. **Sigue vigente.**
2. **`PurchaseNoteSyncError` / `PurchaseNoteDeleteError` duplican los códigos HTTP** que ahora
   calcula el advice global (`already_invoiced`, `not_found`, `provider_not_found`, …). Los
   controllers de `purchase` conservan el mapeo `Result` → HTTP porque ese idioma no es un
   manejador de excepciones. **Sigue vigente.**
3. **El cuerpo de 401** sigue siendo el de Spring Security, no `ErrorResponse`: el advice no
   trata los tipos de Spring Security. **Sigue vigente.**
4. **Los ~35 `Invalid*Exception`** heredan de `DomainException` o de `MalformedPayloadException`
   según el caso; el árbol canónico no las reescribe, sólo les da una categoría estable que el
   advice puede mapear sin conocer cada subclase. **Sigue vigente como trabajo futuro de
   relectura, no bloquea nada.**

Sin commit: el trabajo queda en el working tree a la espera de la autorización explícita del
usuario para `git commit` (AGENTS.md §9).
