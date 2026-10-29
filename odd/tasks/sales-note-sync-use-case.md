---
id: sales-note-sync-use-case
module: sales
title: "Caso de uso de sincronización del albarán de venta (SyncSalesNoteUseCase) — RF-7"
status: closed
updated: 2026-10-29
rf: RF-7
---

# Feature: sales-note-sync-use-case

## Objective

Cerrar la lógica de la **capa de aplicación** del subdominio `sales/note`: el caso de uso
`SyncSalesNoteUseCase` orquesta RF-7 (sincronizar un albarán de venta desde Datom hacia el ERP
externo) y devuelve un resultado de sincronización con la clave natural del documento, el
momento de la operación y la acción realizada (`CREATED` / `UPDATED`).

## Problem

La capa de aplicación de `sales/note` tenía todas las piezas del contrato pero **nadie las
orquestaba**:

- `SalesNoteDto` + `SalesNoteDtoMapper` traducen el payload de Datom al agregado `SalesNote`
  ([`sales-note-application-dto`](sales-note-application-dto.md),
  [`sales-note-dto-mapper`](sales-note-dto-mapper.md));
- `ErpSalesNoteGateway` expone el estado en el ERP externo y las dos escrituras
  ([`sales-note-application-ports`](sales-note-application-ports.md));
- `ExternalSalesNoteStatus` y `SalesNoteAlreadyInvoicedException` modelan la respuesta del ERP y
  el caso "ya facturado" ([`sales-note-application-dto`](sales-note-application-dto.md)).

Pero **faltaba la decisión**: ¿alta o actualización? Nadie decidía, y por tanto RF-7 no tenía
comportamiento verificable. Este documento cierra esa pieza.

## Scope

### In

- `sales/.../note/application/usecase/SyncSalesNoteUseCase.java` — caso de uso, Java puro, sin
  anotaciones de Spring, con **inyección estricta por constructor** de `ErpSalesNoteGateway` y
  `SalesNoteDtoMapper`.
- `sales/.../note/application/usecase/SalesNoteSyncResult.java` — resultado de la
  sincronización: clave natural (`exercise`, `series`, `number`), `Instant timestamp` y acción
  (`Action.CREATED` / `Action.UPDATED`).
- `sales/.../note/infrastructure/config/SalesNoteConfiguration.java` — registro del bean por
  convención del proyecto (`@Configuration` + `@ConditionalOnBean(ErpSalesNoteGateway.class)` +
  `@Bean`), nunca `@Service` sobre el caso de uso.
- `sales/.../note/application/mapper/SalesNoteDtoMapper.java` — el mapper pasa de utilidad
  estática a **colaborador instanciable** (`toDomain` deja de ser `static`), para que el caso de
  uso lo reciba por constructor.
- Tests: `SyncSalesNoteUseCaseTest` (unitario, 6 tests) y `SalesNoteConfigurationGateTest`
  (estado dormido / activo del bean).
- Documento de feature (este) + entrada en el índice `odd/README.md`.

### Out

- El **adaptador Wingest** del albarán (`sales/note/infrastructure/erp/wingest/adapter/`): entidad
  JPA, mapper `Domain ↔ Entity`, repositorio y el `WingestSalesNoteGateway` que implementa
  `ErpSalesNoteGateway`. El bean del caso de uso **queda dormido** hasta que exista ese adaptador.
- El **controller HTTP** de `sales/note/infrastructure/http/controller/` y el contrato Swagger
  con Datom.
- El **modelo de error de las escrituras**: `create`/`update` son `void` en este módulo (decisión
  tomada en [`sales-note-application-ports`](sales-note-application-ports.md)); se reevalúa con el
  adaptador.
- La limpieza de `ExternalSalesNoteStatus.exists` y de `notFound()`, redundantes desde que el
  `Optional` es la autoridad sobre la existencia.

## Constraints

- **Clean Architecture (AGENTS.md §2, §10)**: la capa `application` no importa `infrastructure`,
  no usa `jakarta.persistence.*` ni anotaciones de Spring. Lo verifica el guard
  `ApplicationLayerDependencyTest`.
- **Java puro**: sin Lombok, sin `@Service`, sin `@Autowired`, sin Javadoc. Registros
  (`record`) para el resultado.
- **ADR-024**: identificadores y comentarios en inglés.
- **TDD estricto** (skill `tdd-strict`): RED → GREEN → REFACTOR, un test por comportamiento, y
  sólo dobles para las dependencias externas (aquí, el puerto `ErpSalesNoteGateway`).
- **Dominio es dueño de sus invariantes**: el caso de uso no valida nada; el fallo del mapper se
  propaga sin traducir.
- **No tocar `pom.xml`** (AGENTS.md §10): Mockito y AssertJ ya entran por
  `spring-boot-starter-test`.

## Tasks

- [x] T1 — `SalesNoteDtoMapper` como colaborador instanciable (`toDomain` deja de ser `static`).
- [x] T2 — `SalesNoteSyncResult` con clave natural, timestamp y acción.
- [x] T3 — `SyncSalesNoteUseCase` con los tres caminos de RF-7 (facturado / existe / no existe).
- [x] T4 — `SyncSalesNoteUseCaseTest`: los 4 caminos críticos.
- [x] T5 — `SalesNoteConfiguration` + `SalesNoteConfigurationGateTest`.

## Acceptance criteria

- El caso de uso vive en `com.digalco.erp.sales.note.application.usecase`, es Java puro y
  recibe sus dos dependencias (`ErpSalesNoteGateway`, `SalesNoteDtoMapper`) por constructor.
- Albarán **facturado** en el ERP externo → `SalesNoteAlreadyInvoicedException` con la clave
  natural, y **ni** `update` **ni** `create` llegan a ejecutarse.
- Albarán **existente y no facturado** → `gateway.update(note)`.
- Albarán **inexistente** (`findNoteStatus` devuelve `Optional.empty()`) → `gateway.create(note)`.
- Fallo de validación de dominio en el mapper → la excepción se propaga y el gateway **no** recibe
  ninguna interacción.
- El resultado devuelto lleva la clave natural del documento, un `Instant` de marca de tiempo y
  la acción `CREATED` o `UPDATED`.
- El bean se registra por configuración de infraestructura (convención de `customer`/`provider`),
  no por anotación sobre el caso de uso.
- El guard `ApplicationLayerDependencyTest` sigue en verde.

## Checks

- `./mvnw -pl sales test` (unit + slice; no requiere Docker).
- Guard de arquitectura: `sales/.../architecture/ApplicationLayerDependencyTest`.

## Progress

- 2026-10-29 — T1..T5 completadas. Ruta: **delegated direct** (un escritor acotado con superficie
  de edición cerrada); el padre revisó el diff completo y reprodujo la suite.
- TDD: RED observado en dos pasos — primero error de compilación (`cannot find symbol:
  SyncSalesNoteUseCase`), y después RED a nivel de aserción (`Tests run: 6, Failures: 3,
  Errors: 3`) con esqueletos que lanzaban `UnsupportedOperationException`. El refactor de T1 se
  probó verde antes y después (`Tests run: 16, Failures: 0, Errors: 0`).
- Verificación del padre: `./mvnw -pl sales test` → `Tests run: 305, Failures: 0, Errors: 0,
  Skipped: 0` (BUILD SUCCESS). El guard `ApplicationLayerDependencyTest` sigue en verde (6/6).
- Nota de cobertura: el caso de uso se prueba con un `SalesNoteDtoMapper` **real** (no mock) para
  que la ruta de fallo de dominio sea comportamiento auténtico y no un stub; el doble es sólo el
  puerto `ErpSalesNoteGateway`.

## Decisiones

- **El `Optional` de `findNoteStatus` es la autoridad sobre la existencia.** `Optional.empty()` →
  no existe → `create`; `Optional.of(status)` con `status.invoiced()` → facturado → abortar; con
  `status.invoiced()` falso → existe → `update`. No se consulta `status.exists()`, que quedó
  redundante en [`sales-note-application-ports`](sales-note-application-ports.md).
- **El acceso al flag es `status.invoiced()`, no `isInvoiced()`.** `ExternalSalesNoteStatus` ya
  expone `invoiced()` como accessor del record; añadir un `isInvoiced()` gemelo sería duplicar la
  misma fuente de verdad (DRY) por una diferencia de nombre sin valor semántico.
- **El mapper pasa de `static` a instancia.** Es el precio de la inyección por constructor que
  pide la convención del módulo: una utilidad estática con constructor privado no se puede
  inyectar. `customer` y `provider` hacen lo contrario (llaman al mapper estático desde el caso
  de uso); aquí se elige el seam inyectable porque el caso de uso es el consumidor natural del
  mapper y así queda testeable con un doble en el futuro. La API pública del mapper cambia de
  forma (`SalesNoteDtoMapper.toDomain(dto)` → `new SalesNoteDtoMapper().toDomain(dto)`); no hay
  ningún otro consumidor en el repositorio.
- **Sin envoltura `Result`.** El puerto de `sales` escribe en `void` (a diferencia de
  `customer`/`provider`, que devuelven `Result<T, TechnicalError>`); envolver la lectura del
  resultado en un `Result` sin un tipo de error que nadie produce sería inventar contrato.
- **El caso de uso devuelve un record propio en lugar de un `Result`.** El resultado es un hecho
  de negocio ("qué se ha sincronizado y cuándo"), no un error: modelarlo como `Result` obligaría a
  un tipo de error vacío.
- **El timestamp se toma con `Instant.now()` dentro del caso de uso.** Inyectar un `Clock` sería
  una tercera dependencia, y la directiva de construcción del módulo es estricta en dos
  dependencias; el test sólo comprueba que no es nulo.
- **`SalesNoteSyncResult.Action` es un enum anidado.** Mantiene la acción pegada al resultado sin
  abrir otro fichero de nivel superior para un tipo de dos valores.

## Next step

Adaptador Wingest del albarán (`sales/note/infrastructure/erp/wingest/adapter/`): entidad JPA de
cabecera y líneas, mapper `Domain ↔ Entity` y `WingestSalesNoteGateway` implementando
`ErpSalesNoteGateway` — con el modelo de error de las escrituras que esa implementación obliga a
decidir. Después, el controller HTTP con su contrato Swagger.
