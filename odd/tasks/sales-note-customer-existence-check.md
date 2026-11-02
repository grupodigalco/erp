---
id: sales-note-customer-existence-check
module: sales
title: "Verificación de la existencia del cliente en Wingest antes de persistir un albarán de venta"
status: closed
updated: 2026-11-02
rf: RF-7
---

# Feature: sales-note-customer-existence-check

## Objective

Impedir que el bridge persista un albarán de venta cuyo cliente no existe en
Wingest. La sincronización del albarán (`RF-7`) debe abortar con **422**
antes de cualquier escritura en `albfacca` / `albfacli`.

Decisión de arquitectura: **[ADR-031](../../../docs/architecture/adr/ADR-031-verificacion-existencia-cliente-antes-de-persistir-albaran.md)**.

## Problem

- `sales` escribe `CODCLI` en `albfacca` y `albfacli` sin comprobar nada:
  el código viene verbatim de Datom (`SalesNoteIdentificationMapper:28`).
- Si la sincronización de cliente falló en Datom y quedó pendiente, el
  albarán entra con un `CODCLI` inexistente en `clientes` → **albarán
  huérfano** en el ERP externo, que ningún proceso de facturación puede
  resolver.
- No existe hoy ninguna validación de integridad referencial del cliente en
  el camino de escritura del albarán.

## Why

- La regla de negocio es explícita: "el cliente debe existir en Wingest
  antes de persistir el albarán; si no, 422 y nada se escribe".
- El precedente de la regla ya existe en el mismo caso de uso (albarán ya
  facturado → 409, ADR-025): mismo patrón, misma capa, mismo contrato HTTP.
- El precedente que **no** se imita es el de la forma de pago, que hoy se
  resuelve en la infraestructura con `.orElse(null)` y persiste el albarán
  con `forpag` nulo, sin 422.

## Scope

**Dentro:**

- `customer/`: API pública de consulta del cliente
  (`LocateCustomerUseCase`, `CustomerReferenceProjection`,
  `ErpCustomerGateway.findReferenceByCode`) + bean en `CustomerConfiguration`.
- `sales/`: regla en `SyncSalesNoteUseCase`, `SalesNoteCustomerNotFoundException`,
  mapeo HTTP 422 `customer_not_found` en `SalesNoteSyncController`.
- `customer/pom.xml`: publicación del `test-jar`.
- `sales/pom.xml`: dependencia `erp-bridge-customer` (compile) + `test-jar`
  de `customer` (test).
- Tests: unitarios de `customer` y `sales`, IT de MSSQL en ambos módulos,
  test de contrato HTTP.
- Docs: ADR-031, `docs/requirements/SPEC.md` (RF-7), `AGENTS.md` §2/§7,
  skill `clean-architecture` §6.

**Fuera:**

- No se replica el mapeo de `clientes` en `shared/`.
- No se declara un puerto propio en `sales/note/application/ports/`.
- No se valida la forma de pago (problema preexistente y aparte, con su
  propio ADR).
- No se toca el esquema de Wingest ni el contrato REST de Datom más allá del
  nuevo código de error.

## Constraints

- Clean Architecture: la capa `application` no referencia `infrastructure`
  (guard `ApplicationLayerDependencyTest` en `shared`, `customer`, `provider`,
  `catalog`, `sales`).
- Guard de `sales`: toda interfaz de `sales/*/application/ports/` debe ser
  pública y llamarse `Erp*Gateway` → la regla **no** introduce un puerto
  propio en `sales`.
- TDD estricto: un test por comportamiento, RED → GREEN → REFACTOR.
- Sin Lombok; DTOs y VOs como `record`; inyección por constructor; código,
  identificadores, comentarios y nombres de test en inglés.
- ITs: una base de datos por módulo (`erp_bridge_it_sales`,
  `erp_bridge_it_customer`) en un único contenedor MSSQL (ADR-019/ADR-020);
  el DDL lo crea Hibernate (`create-drop`) sobre las entidades escaneadas.
- `JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`
  (Java 25); los goals con `-pl` resuelven los hermanos desde el repositorio
  local → `install` previo si cambia un módulo del que dependen otros.

## Tasks

- [x] **T1 — API de consulta en `customer`** (mecanismo)
  - [x] T1.1 `ErpCustomerGateway.findReferenceByCode(Code)` → `Optional<CustomerReferenceProjection>`
  - [x] T1.2 `CustomerReferenceProjection` en `customer/application/projection/`
  - [x] T1.3 `WingestCustomerGateway.findReferenceByCode` (proyección sin hidratar el agregado)
  - [x] T1.4 `LocateCustomerUseCase` + `LocateCustomerUseCaseImpl` + bean en `CustomerConfiguration`
  - [x] T1.5 Tests unitarios + IT de MSSQL (existe / no existe)

- [x] **T2 — Regla en `sales`** (comportamiento)
  - [x] T2.1 Test RED: cliente inexistente → `SalesNoteCustomerNotFoundException` y el gateway **no** se invoca
  - [x] T2.2 Test RED: cliente existente → `create`/`update` se invocan como hasta ahora
  - [x] T2.3 `SalesNoteCustomerNotFoundException extends DomainException`
  - [x] T2.4 `SyncSalesNoteUseCase`: orden facturado (409) → cliente (422) → persistencia
  - [x] T2.5 `SalesNoteConfiguration`: la dependencia se inyecta por parámetro de `@Bean`

- [x] **T3 — Contrato HTTP 422**
  - [x] T3.1 `SalesNoteSyncController`: `catch (SalesNoteCustomerNotFoundException)` → 422 `customer_not_found`
  - [x] T3.2 `@ApiResponse` 422 actualizado (Swagger)
  - [x] T3.3 Test de contrato (`@WebMvcTest`): status 422 + `error = customer_not_found`

- [x] **T4 — Fixture compartido (`test-jar`)**
  - [x] T4.1 `customer/pom.xml`: goal `test-jar` de `maven-jar-plugin`
  - [x] T4.2 `sales/pom.xml`: dependencia `erp-bridge-customer` (compile) + `test-jar` (test)
  - [x] T4.3 Verificación del contenido del `test-jar` (`jar tf`): sin colisión de recursos `application-test.yml`

- [x] **T5 — IT de la regla en `sales`**
  - [x] T5.1 Cableado del IT: entidades de `customer` + repositorio + beans de `customer` + caso de uso de `sales`
  - [x] T5.2 Caso positivo: cliente sembrado (`CODCLI` del fixture) → el albarán se persiste
  - [x] T5.3 Caso negativo: cliente inexistente → 422 y **cero** filas en `albfacca`

- [x] **T6 — Documentación y verificación**
  - [x] T6.1 `docs/requirements/SPEC.md`: criterio de aceptación nuevo en RF-7
  - [x] T6.2 `AGENTS.md` §2 (mapa de módulos) y §7 (fila ADR-031)
  - [x] T6.3 Skill `clean-architecture` §6: regla de dependencia entre módulos de negocio
  - [x] T6.4 `odd/README.md`: fila del índice
  - [x] T6.5 Verificación completa (`./mvnw -pl customer -am verify`, `./mvnw -pl sales -am verify`, `./mvnw -pl app -am test`)

## Acceptance criteria

1. Una sincronización de albarán cuyo cliente no existe en Wingest responde
   **422** con `error = customer_not_found` y **no** escribe ni cabecera ni
   líneas.
2. Una sincronización de albarán cuyo cliente sí existe se comporta como
   hasta ahora (alta o actualización).
3. Un albarán ya facturado sigue respondiendo **409 `already_invoiced`**,
   aunque su cliente no exista (el guard de facturación va primero).
4. `sales` no depende de `shared/infrastructure` ni de `customer/infrastructure`
   desde su capa `application`.
5. `clientes` conserva un único dueño de mapeo: `customer`.

## Applicable checks

| Check | Alcance | Cuándo |
|---|---|---|
| `./mvnw -pl customer -am verify` | IT de MSSQL de `customer` (requiere Docker) | T1, T5, T6 |
| `./mvnw -pl sales -am verify` | IT de MSSQL de `sales` (requiere Docker) | T2, T3, T5, T6 |
| `./mvnw -pl app -am test` | Contexto único de `app` (persistence unit con todas las entidades) | T6 |
| Guard `ApplicationLayerDependencyTest` | `sales`, `customer` | T2, T6 |

## Progress

Implementado y verificado. Todo el trabajo está en el working tree de la rama
`feature/wingest-sales-note-gateway-impl`; **el commit queda pendiente de
autorización explícita del owner** (AGENTS.md §9).

### T1 — API de consulta en `customer`

- `ErpCustomerGateway.findReferenceByCode(Code)` → `Optional<CustomerReferenceProjection>`;
  `CustomerReferenceProjection(Integer code, String name)` en
  `customer/application/projection/`; `WingestCustomerGateway` proyecta
  `CODCLI` + `NOM` sin hidratar el agregado; `LocateCustomerUseCase` +
  `LocateCustomerUseCaseImpl` + bean en `CustomerConfiguration`.
- Evidencia: `WingestCustomerGatewayIT` → 8 test cases en verde (6 previos +
  2 nuevos de la referencia); `LocateCustomerUseCaseImplTest` → 2/2.
  `./mvnw -pl customer -am verify` → BUILD SUCCESS, ITs 34 completados, 0 fallos.
- `customer/pom.xml` publica el `test-jar` (goal `test-jar` de
  `maven-jar-plugin`) con `application-test.yml` y `logback-test.xml`
  excluidos: verificado con `jar tf` (el test-jar solo lleva clases y
  metadatos de Maven).

### T2–T3 — Regla y contrato HTTP en `sales`

- `SalesNoteCustomerNotFoundException extends DomainException` (código del
  cliente); `SyncSalesNoteUseCase` inyecta `LocateCustomerUseCase` y valida
  **después** del guard de facturación y **antes** de `create`/`update`;
  `SalesNoteConfiguration` inyecta la dependencia como parámetro de `@Bean`;
  el controlador captura la excepción antes del `catch (DomainException)`
  genérico → `422 customer_not_found`.
- RED observado: `Tests run: 10, Failures: 2` ("Expecting code to raise a
  throwable") y, en el test de contrato, `JSON path "$.error"
  expected:<customer_not_found> but was:<validation>`.
- GREEN observado: `SyncSalesNoteUseCaseTest` 10/10 (4 nuevos en
  `CustomerExistence`, incluido el que fija el orden 409 → 422) y
  `SalesNoteSyncControllerTest` 10/10.

### T4–T5 — `test-jar` e IT de la regla

- `sales/pom.xml` declara `erp-bridge-customer` (compile) y su `test-jar`
  (test).
- IT nuevo `SyncSalesNoteUseCaseIT` (MSSQL real): entidades de `customer`
  escaneadas en `erp_bridge_it_sales`, gateway y caso de uso de `customer`
  reales, `PostalCodeProjectionResolver` mockeado (la búsqueda de referencia
  no lo usa).
- RED observado: con la regla retirada, `executeAbortsAndPersistsNothing…`
  fallaba (no excepción, albarán persistido). GREEN: 2/2 — caso positivo
  persiste la cabecera; caso negativo deja `albfacca` en **cero** filas.

### T6 — Documentación y verificación

- ADR-031, criterio 7 en RF-7 de `SPEC.md`, `AGENTS.md` §2 y §7, skill
  `clean-architecture` §6, `README.md` (lista de ADRs) e índice `odd/README.md`.
- Verificación final observada por el orquestador:
  - `./mvnw install -DskipTests` → BUILD SUCCESS (9 módulos).
  - `./mvnw -pl sales -am verify` → BUILD SUCCESS; unitarios 527/0; ITs 15
    completados (13 de `WingestSalesNoteGatewayIT` + 2 del IT nuevo), 0 fallos.
  - `./mvnw -pl app -am test` → BUILD SUCCESS; `app` 19 tests (1 skip
    preexistente: `ErpBridgeApplicationSmokeTest`, deshabilitado de origen);
    guard de arquitectura de `sales` 6/6; wiring de `app` 3/3.
  - ITs: `shared` 53, `customer` 34 — 0 fallos en los tres módulos.

### Pendiente / fuera de alcance

- `README.md` §"Estado" sigue desactualizado para RF-7 ("módulo vacío"):
  es una inconsistencia **preexistente** a este cambio, no la introduce esta
  feature.
- La forma de pago sigue sin validarse en `sales` (silenciosa): problema
  preexistente, fuera de alcance (ver ADR-031 §1.4).

## Next step

Commit del trabajo verificado, previa autorización explícita del owner
(AGENTS.md §9). Rutas: `docs/architecture/adr/ADR-031-*.md`,
`odd/tasks/sales-note-customer-existence-check.md`, `odd/README.md`,
`AGENTS.md`, `README.md`, `docs/requirements/SPEC.md`,
`skills/clean-architecture/SKILL.md`, `customer/**`, `sales/**`,
`app/src/test/java/com/digalco/erp/app/ErpSalesNoteAdapterWiringTest.java`.
