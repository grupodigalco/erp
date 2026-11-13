---
id: batch-06-application-layer-and-exceptions
module: transversal
title: "Lote 6 de la auditoría SOLID & DRY: capa de aplicación y jerarquía de excepciones"
status: closed
updated: 2026-11-10
rf: RF-1, RF-2, RF-3, RF-4, RF-5, RF-6, RF-7, RF-8
---

# Tracking: Lote 6 — Capa de aplicación y jerarquía de excepciones (TASK-25..TASK-29)

> **Scope:** los casos de uso de `customer`, `provider`, `catalog` y `shared`; la taxonomía de
> excepciones de `shared/domain/exception/`; los adaptadores de referencia de `shared/`,
> `catalog/`, `customer/` y `provider/`; y los nueve controllers REST de los módulos de negocio.
> **Reference:** auditoría SOLID & DRY (TASK-25..29), ADR-002 §5 (arquitectura limpia),
> ADR-005 (adaptadores de referencia en `shared/`), ADR-008 (naming de gateways),
> ADR-021 (utilidades Wingest transversales), ADR-031/032/033/047 (API pública de aplicación
> entre módulos), ADR-050 (contrato HTTP de error) y su §6 (item 1 **resuelto** por ADR-058),
> ADR-056 (clasificación canónica de fallos SQL), ADR-057 (demarcación transaccional y logging),
> ADR-058 (taxonomía canónica de excepciones y contrato HTTP global), ADR-059 (convención de casos
> de uso sin interfaces ficticias), skills
> `clean-architecture`, `tdd-strict`, `swagger-contracts`, `vo-construction`,
> `erp-gateway-naming`.
> **Out of scope:** el dominio de negocio de cada módulo, el contrato de entrada de Datom, la
> unificación del idioma `Result`/excepción entre módulos, el bloque de reconciliación de líneas
> duplicado entre `sales` y `purchase`, y el guard de demarcación transaccional replicado
> (deuda que sale del Lote 5).

## Objective

Que **una sola taxonomía de excepciones** gobierne el contrato HTTP de todo el bridge — sin
handlers duplicados por controller — y que la capa de aplicación **no carregue interfaces
ficticias**. En concreto: una jerarquía canónica en `shared/domain/exception/` con cuatro
categorías semánticas (400 / 404 / 409 / 422), un `@RestControllerAdvice` global que las mapea
a `ErrorResponse`, los gateways de referencia del ERP resilientes (503 en vez de 500) y los casos
de uso como clases concretas.

## Problem

### TASK-25 — convención de casos de uso (CONFIRMADO)

`customer`, `provider` y `catalog` declaran cada caso de uso como un par `interfaz + *Impl` de un
solo método. `sales` y `purchase` declaran **clases concretas** (`SyncSalesNoteUseCase`,
`SyncPurchaseNoteUseCase`, …). La mismaCohesión conceptual tiene dos formas distintas según el
módulo, y el nombre `Impl` no aporta información: describe el mecanismo, no el rol.

El análisis de consumidores separa los dos casos:

| Caso de uso | Consumidores | ¿Interfaz necesaria? |
|---|---|---|
| `SyncCustomerUseCase` | solo `CustomerController` (mismo módulo) | **No** |
| `SyncProviderUseCase` | solo `ProviderController` (mismo módulo) | **No** |
| `SyncProductUseCase` | solo `ProductController` (mismo módulo) | **No** |
| `LocateCustomerUseCase` | `sales` (ADR-031) | **Sí** — API pública de aplicación |
| `LocateProviderUseCase` | `purchase` (ADR-047) | **Sí** — API pública de aplicación |
| `LocateProductUseCase` | `purchase` (ADR-033) | **Sí** — API pública de aplicación |
| `LocatePostalCodeUseCase` | `customer`, `provider` | **Sí** — API pública de aplicación |
| `LocatePaymentMethodUseCase` | `customer`, `provider`, `purchase` | **Sí** — API pública de aplicación |

AGENTS.md §2 y ADR-031/032/033/047 obligan a que un módulo de negocio consuma a otro **solo a
través de su API pública de aplicación (una interfaz en su capa `application`)**. Por tanto la
interfaz no se elimina: se elimina la que **no aporta polimorfismo ni frontera de módulo**, y se
retira el sufijo `Impl` de las implementaciones que sobreviven.

### TASK-26 — jerarquía canónica de excepciones (CONFIRMADO)

Hoy conviven cuatro álgebras de error sin relación entre sí:

1. `DomainException` (abstracta) → `MalformedPayloadException` (abstracta) en
   `shared/domain/exception/`, con ~35 subclases de valor (`Invalid*Exception`) repartidas por
   `shared/`, `customer/`, `provider/`, `catalog/`, `sales/` y `purchase/`.
2. `TechnicalFailureException`, que **hereda de `RuntimeException`, no de `DomainException`** —
   deliberadamente, para que ningún `catch (DomainException)` de un caso de uso lo degrade a 422.
3. Excepciones de negocio de módulo que heredan de `DomainException` sin categoría semántica:
   `SalesNoteAlreadyInvoicedException`, `PurchaseNoteAlreadyInvoicedException` (conflicto de
   estado → 409), `SalesNoteNotFoundException` (documento ausente → 404) y las tres de referencia
   ausente (`customer_not_found`, `payment_method_not_found`, `product_not_found` → 422).
4. `IllegalArgumentException` cruda en el dominio de `purchase` (`PurchaseNote`,
   `PurchaseNoteId`) y en `AuditPurchaseNoteBatchUseCase`.

El resultado es que cada controller repite su propio `try/catch` con la escalera de catching
correcta, y el código de error (`already_invoiced`, `not_found`, `customer_not_found`, …) vive
duplicado en cada controller.

### TASK-27 — resiliencia de los puertos de referencia (CONFIRMADO, deuda del Lote 5)

`WingestSqlExceptionTranslator` (ADR-056) es hoy el único clasificador de fallos SQL, pero lo
consumen **solo** los caminos de escritura de `customer`, `provider`, `catalog` y los gateways de
`notes` de `sales`/`purchase`. **Los seis gateways de lectura de referencia** no lo usan:

| Gateway | Módulo | Fallo actual |
|---|---|---|
| `WingestCategoryGateway` | `shared` | `DataAccessException` cruda → **500** |
| `WingestPaymentMethodGateway` | `shared` | `DataAccessException` cruda → **500** |
| `WingestPostalCodeGateway` | `shared` | `DataAccessException` cruda → **500** |
| `WingestProductReferenceGateway` | `catalog` | `DataAccessException` cruda → **500** |
| `WingestCustomerGateway#findReferenceByCode` | `customer` | `DataAccessException` cruda → **500** |
| `WingestProviderGateway#existsByCode` | `provider` | `DataAccessException` cruda → **500** |

Es la deuda nº 2 que el Lote 5 dejó escrita ("una caída del ERP en una consulta de referencia
sigue produciendo 500 en lugar de 503").

### TASK-28 / TASK-29 — `@RestControllerAdvice` global y cierre de ADR-050 §6 (CONFIRMADO)

No existe **ningún** `@ControllerAdvice` ni `@ExceptionHandler` en el repositorio. Cada uno de
los seis controllers de `sales` y `purchase` lleva su propio `try/catch` con la escalera
`AlreadyInvoiced → NotFound → MalformedPayload → TechnicalFailure → DomainException`, y los tres
controllers de `customer`/`provider`/`catalog` mantienen su propia construcción de `ErrorResponse`
para el idioma `Result`.

ADR-050 §6 avisó de que un fallo de `@Valid` (`MethodArgumentNotValidException`) respondía
`ProblemDetail` de Spring en lugar de `ErrorResponse`. Sigue sin resolverse: no hay handler para
esa excepción, así que Spring devuelve su cuerpo por defecto.

Dos defectos concretos que este lote cierra:

- `SalesNotePaymentMethodLookupException` (fallo técnico al leer el catálogo de formas de pago)
  **no lo captura ningún controller**: produce un 500 con cuerpo vacío de Spring, mientras el
  OpenAPI del endpoint promete 503 `technical_error`. La propia clase documenta la intención
  contraria ("it is deliberately not a DomainException: the HTTP edge reports it as a server
  error").
- `PurchaseNoteAuditController` y `PurchaseNoteDeleteController` capturan `IllegalArgumentException`
  junto a `MalformedPayloadException` para el 400, lo que hace que un error de programación
  (argumento inválido) se reporte como **payload malformado**.

## Design

### Jerarquía canónica (TASK-26)

```
RuntimeException
├── DomainException (abstracta)              invariante de negocio          → 422 validation
│   ├── MalformedPayloadException (abstracta) formato / parseo del payload   → 400 validation
│   ├── NotFoundException (abstracta)         el documento pedido no existe  → 404 not_found
│   ├── MissingReferenceException (abstracta) una referencia no existe       → 422 <código>
│   └── ConflictException (abstracta)         conflicto de estado            → 409 <código>
└── TechnicalFailureException                fallo técnico del ERP           → 503 technical_error
```

`MissingReferenceException` y `ConflictException` implementan `ErrorCodeAware` (interfaz plana en
`shared/domain/exception/`) y llevan su código estable (`customer_not_found`,
`already_invoiced`, …) como dato de la excepción. `TechnicalFailureException` **sigue fuera** de
`DomainException` a propósito: es la garantía de que ningún `catch (DomainException)` de un caso
de uso degrada un fallo técnico a 422.

### Advice global (TASK-28/29)

`shared/infrastructure/http/GlobalExceptionHandler` (`@RestControllerAdvice`) mapea:

| Excepción | Estado | `error` |
|---|---|---|
| `MethodArgumentNotValidException` | 400 | `validation` (mensaje con campo y detalle) |
| `HttpMessageNotReadableException` | 400 | `validation` |
| `MalformedPayloadException` | 400 | `validation` |
| `NotFoundException` | 404 | `not_found` |
| `ConflictException` | 409 | el código de la excepción (`already_invoiced`) |
| `MissingReferenceException` | 422 | el código de la excepción (`customer_not_found`, …) |
| `DomainException` | 422 | `validation` |
| `TechnicalFailureException` | 503 | `technical_error` |

Sin handler genérico de `Exception`: un error de programación sigue siendo 500 y una ruta
desconocida sigue siendo 404.

## Scope

| Tarea | Alcance | Ruta |
|---|---|---|
| TASK-25 | `customer`, `provider`, `catalog`, `shared` — casos de uso | delegada directa |
| TASK-26 | `shared/domain/exception/` + excepciones de `sales`/`purchase` + `IllegalArgumentException` crudas | delegada directa |
| TASK-27 | seis gateways de lectura de referencia | delegada directa |
| TASK-28/29 | advice global + seis controllers de `sales`/`purchase` + seis `@WebMvcTest` | delegada directa |
| ADRs y este documento | ADR-050 §6, ADR-058, AGENTS.md §7 | delegada directa |

## Checklist

- [x] **TASK-25** — `SyncCustomerUseCase`, `SyncProviderUseCase` y `SyncProductUseCase` son clases
      concretas; las interfaces `Locate*UseCase` se conservan como API pública de módulo; ninguna
      clase `*Impl` queda en el repositorio.
- [x] **TASK-26** — `shared/domain/exception/` contiene `DomainException`,
      `MalformedPayloadException`, `NotFoundException`, `MissingReferenceException`,
      `ConflictException`, `TechnicalFailureException` y `ErrorCodeAware`; las excepciones de
      `sales` y `purchase` heredan de las bases canónicas; no se lanza ninguna
      `IllegalArgumentException` cruda en el dominio ni en la aplicación de `purchase`.
- [x] **TASK-27** — los seis gateways de referencia traducen `DataAccessException` con
      `WingestSqlExceptionTranslator` y lanzan `TechnicalFailureException`; el camino HTTP
      responde 503 `technical_error`.
- [x] **TASK-28/29** — existe un `@RestControllerAdvice` global; los seis controllers de
      `sales`/`purchase` no tienen `try/catch` de excepciones; los seis `@WebMvcTest` lo importan;
      el contrato HTTP observado por los tests no cambia (mismo estado, mismo `error`, mismo
      mensaje).
- [x] `./mvnw test` en verde en los nueve módulos.
- [x] `./mvnw verify` en verde (ITs contra SQL Server real vía Testcontainers).
- [x] ADR-050 §6 marcado como resuelto; ADR-058 redactado; AGENTS.md §7 con la entrada nueva.
- [x] Lista de commits atómicos preparada, **sin commit**.

## Verification

- `./mvnw test` (unitarios y slices) — los 9 módulos.
- `./mvnw verify` (ITs con SQL Server real vía Testcontainers — requiere Docker).
- TDD estricto por tarea: RED observado antes de cada GREEN, un test por comportamiento.

## Outcome

El Lote 6 queda **cerrado**: las cinco tareas (TASK-25..TASK-29) están implementadas, con tests
en verde, y la documentación de la decisión (ADRs y enmiendas) está redactada.

**Qué se closedó:**

- **TASK-25 — convención de casos de uso.** `SyncCustomerUseCase`, `SyncProviderUseCase` y
  `SyncProductUseCase` son clases concretas (mismo FQCN, los controllers no cambian); las cinco
  interfaces `Locate*UseCase` se conservan como API pública de aplicación; las cinco
  implementaciones se renombraron sin sufijo `Impl` (`CustomerLocator`, `ProviderLocator`,
  `ProductLocator`, `PostalCodeLocator`, `PaymentMethodLocator`). No queda ninguna clase `*Impl`
  en el repositorio.
- **TASK-26 — taxonomía canónica de excepciones.** `shared/domain/exception/` contiene la
  jerarquía completa (`DomainException`, `MalformedPayloadException`, `NotFoundException`,
  `MissingReferenceException`, `ConflictException`, `TechnicalFailureException`, `ErrorCodeAware`).
  Las excepciones de `sales` y `purchase` heredan de las bases canónicas y las dos excepciones
  nuevas de `purchase` (`InvalidPurchaseNoteException`, `InvalidAuditBatchRangeException`)
  sustituyen a las `IllegalArgumentException` crudas.
- **TASK-27 — resiliencia de los puertos de referencia.** Los seis gateways de lectura de
  referencia traducen la `DataAccessException` con `WingestSqlExceptionTranslator` y lanzan
  `TechnicalFailureException`; el camino HTTP responde 503 `technical_error` con la
  clasificación (`integrity_violation` / `timeout` / `connectivity` / `persistence_failure`) y la
  causa raíz en el mensaje.
- **TASK-28 / TASK-29 — advice global.** Existe `shared/infrastructure/http/GlobalExceptionHandler`
  (`@RestControllerAdvice`): los seis controllers de `sales`/`purchase` pierden su escalera de
  `try/catch` de excepciones (los de `sales` pierden también su helper `errorResponse`; los de
  `purchase` lo conservan para el mapeo `Result` → HTTP); los seis `@WebMvcTest` lo importan y los
  tres test-applications de `customer`, `provider` y `catalog` lo escanean. Sin handler genérico de
  `Exception`.

**Evidencia:**

- `./mvnw test` → **BUILD SUCCESS** en los nueve módulos: **1416** tests unitarios y de slice, 0
  fallos, 0 errores, 0 saltados.
- `./mvnw verify` → **BUILD SUCCESS** en los nueve módulos, con la capa de integración contra
  **SQL Server real** (Testcontainers) en verde: **177** tests de integración, 0 fallos, 0 errores,
  0 saltados. Total: **1593 tests**.

**Documentación:**

- **ADR-058** (nuevo) — taxonomía canónica de excepciones y contrato HTTP global.
- **ADR-059** (nuevo) — convención de casos de uso sin interfaces ficticias.
- **ADR-050 §6, item 1 — RESUELTO** por ADR-058: el `@RestControllerAdvice` global ya existe.
- **ADR-056 — enmendada**: el traductor canónico pasa a cubrir también los caminos de **lectura**
  de los gateways de referencia.
- **AGENTS.md**: §2 (la interfaz existe sólo cuando es la API pública de otro módulo), §7 (las
  filas de ADR-058 y ADR-059) y §10 (dos reglas duras nuevas: no lanzar ni capturar
  `RuntimeException`/`IllegalArgumentException` crudas, y no añadir `try/catch` de excepciones en
  un controller).

**Único cambio de status observable del lote:**

1. `SalesNotePaymentMethodLookupException` (que escapaba a todos los controllers) pasa de **500
   sin cuerpo** a **503 `technical_error`** con cuerpo `ErrorResponse` — es el único cambio de
   status del camino de `sales`.
2. Las consultas de referencia rotas (los seis gateways) pasan de **500** a **503
   `technical_error`** con la clasificación en el mensaje.
3. El **400 de `@Valid`** y el de JSON malformado en `customer`/`provider`/`catalog` pasan a
   llevar cuerpo `ErrorResponse` en lugar del `ProblemDetail` por defecto de Spring: el status
   no cambia, el cuerpo sí.

El resto del contrato HTTP observado no cambia (mismo estado, mismo `error`, mismo mensaje).

### Deuda que sale del lote

1. **Dos idiomas de error conviven**: `customer`, `provider`, `catalog` y parte de `purchase`
   devuelven `Result` con error sellado; `sales` lanza excepciones. La conversión
   excepción → `Result` (o al revés) no está unificada. **Sigue vigente.**
2. **`PurchaseNoteSyncError` / `PurchaseNoteDeleteError` duplican los códigos HTTP** que ahora
   calcula el advice (`already_invoiced`, `not_found`, `provider_not_found`, …). Los controllers de
   `purchase` conservan el mapeo `Result` → HTTP porque ese idioma no es un manejador de
   excepciones. **Sigue vigente.**
3. **Guard de demarcación transaccional replicado**: el guard de `shared/` cubre sólo los
   adaptadores de `shared/`. **Sigue vigente** (deuda heredada del Lote 5).
4. El cuerpo de **401** sigue siendo el de Spring Security, no `ErrorResponse`. **Sigue
   vigente:** el advice no trata los tipos de Spring Security.
5. ~~**Captura residual de `IllegalArgumentException`** en `SyncPurchaseNoteUseCase`.~~
   **RESUELTO** al cierre del lote: la captura residual se retiró (ya no queda ninguna
   `IllegalArgumentException` cruda que capturar, y mantenerla degradaba un error de programación
   a un 422 de negocio). La regla dura de AGENTS.md §10 queda así sin excepciones en el dominio y
   en la aplicación de `purchase`.

### Lista de commits atómicos propuesta (NO ejecutados)

Cada commit debe dejar la suite en verde por sí solo. El orden importa: el primero no se puede
partir.

1. `refactor(shared): canonical exception taxonomy and global HTTP error contract` — la jerarquía
   de `shared/domain/exception/`, el advice global, los seis controllers de `sales`/`purchase`, los
   seis `@WebMvcTest` y las migraciones de excepciones de `sales`/`purchase`, más las dos
   excepciones nuevas de `purchase`. **TASK-26 + TASK-28 + TASK-29 van juntos**: el cambio de la
   jerarquía por sí solo rompería el 409 de `already_invoiced`, porque `ConflictException` deja de
   ser un `DomainException` que los controllers capturan como 422 — por eso este commit no se
   puede partir.
2. `fix(gateways): translate reference-read SQL failures into technical failures` — los seis
   gateways de lectura de referencia y sus tests. **TASK-27.**
3. `refactor(customer,provider,catalog,shared): use cases as concrete classes without the Impl
   suffix` — la supresión de las interfaces `Sync*` y el renombrado de las cinco implementaciones
   `Locate*`. **TASK-25.**
4. `docs: ADR-058, ADR-059, ADR-050 amendment and the Lote 6 tracking document`.

Sin commit: el trabajo queda en el working tree a la espera de la autorización explícita del
usuario para `git commit` (AGENTS.md §9).
