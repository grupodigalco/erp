---
id: sales-note-payment-method-existence-check
module: sales
title: "Verificación de la existencia de la forma de pago en Wingest antes de persistir un albarán de venta"
status: closed
updated: 2026-11-02
rf: RF-7
---

# Feature: sales-note-payment-method-existence-check

## Objective

Impedir que el bridge persista un albarán de venta cuya forma de pago no
existe en Wingest. La sincronización del albarán (`RF-7`) debe abortar con
**422 `payment_method_not_found`** antes de cualquier escritura en `albfacca` /
`albfacli`.

Decisión de arquitectura: **[ADR-032](../../../docs/architecture/adr/ADR-032-verificacion-existencia-forma-pago-antes-de-persistir-albaran.md)**.

## Problem

- `WingestSalesNoteGateway.resolvePaymentMethod` resuelve el nombre de la
  forma de pago contra el catálogo `forpag` con `.orElse(null)`
  (`sales/.../gateway/WingestSalesNoteGateway.java:225`).
- Un nombre inexistente **no** es un error: es un `forpag` nulo. El albarán se
  persiste en `albfacca` sin código de forma de pago y las líneas se escriben
  en `albfacli` sin ninguna objeción.
- El mismo catálogo ya tiene dueño y contrato: `LocatePaymentMethodUseCase`
  (`shared/application/usecase/`) devuelve un `Result` con
  `PaymentMethodError.NotFound` (ADR-005 / ADR-023), y `customer/` ya lo
  consume en `SyncCustomerUseCaseImpl` con un 422 equivalente.
- El precedente de negocio ya existe en el mismo caso de uso: albarán ya
  facturado → 409 (ADR-025) y cliente inexistente → 422 `customer_not_found`
  (ADR-031). La forma de pago era la única resolución silenciosa que quedaba
  (ADR-031 §1.4 la declaraba fuera de alcance "con su propio ADR").

## Why

- La regla de negocio es explícita: la forma de pago del albarán debe existir
  en el ERP externo; si no, el albarán se rechaza con 422 y no se escribe nada.
- Un albarán con `forpag` vacío no es reparable: la facturación posterior no
  puede inferir las condiciones de cobro que Datom sí conoce.
- El precedente de la regla ya existe dos veces en el mismo caso de uso (409
  por facturación, 422 por cliente). Esta es la tercera y última validación
  pre-persist, y cierra el patrón.
- La proyección ya viaja de la capa de aplicación a la persistencia en
  `customer/` (ADR-022). `sales` hacía su propia consulta en la
  infraestructura, lo que duplicaba la resolución y anulaba el error.

## Scope

**Dentro:**

- `shared/`: reutilización de `LocatePaymentMethodUseCase` (sin cambios de
  contrato; `PaymentMethodError` ya es sellado y exhaustivo).
- `sales/`: regla en `SyncSalesNoteUseCase`,
  `SalesNotePaymentMethodNotFoundException`, mapeo HTTP 422
  `payment_method_not_found` en `SalesNoteSyncController`, y refactor del
  gateway para que reciba la proyección ya resuelta.
- `sales/`: cambio de firma del puerto `ErpSalesNoteGateway` (`create` /
  `update` reciben `PaymentMethodProjection`).
- Tests: unitarios de `SyncSalesNoteUseCase`, contrato HTTP en
  `SalesNoteSyncControllerTest`, IT de MSSQL en `SyncSalesNoteUseCaseIT`, y
  ajuste de los tests del gateway affected por el cambio de firma.
- Docs: ADR-032, `docs/requirements/SPEC.md` (RF-7), `AGENTS.md` §7,
  `README.md` §"Estado" e índice `odd/README.md`.

**Fuera:**

- No se cambia el contrato de `shared/` ni se replica el catálogo `forpag`.
- No se valida el resto de referencias del albarán (agente comercial, cliente
  ya cubierto por ADR-031).
- No se toca el esquema de Wingest ni el contrato REST de Datom más allá del
  nuevo código de error.
- No se cambia la semántica de ADR-028 (`forpag` ausente en una **actualización**
  preserva el código almacenado): esa regla sigue aplicando al albarán que no
  transporta forma de pago, no al nombre inexistente.

## Constraints

- Clean Architecture: la capa `application` no referencia `infrastructure`
  (guard `ApplicationLayerDependencyTest` en `shared`, `customer`, `provider`,
  `catalog`, `sales`).
- `sales` consume `shared` **por su API pública de aplicación**
  (`LocatePaymentMethodUseCase`), nunca por `shared/infrastructure`.
- La proyección de la forma de pago viaja desde la capa de aplicación hasta
  la persistencia (ADR-022): el gateway no consulta el catálogo.
- TDD estricto: un test por comportamiento, RED → GREEN → REFACTOR.
- Sin Lombok; DTOs y VOs como `record`; inyección por constructor; código,
  identificadores, comentarios y nombres de test en inglés.
- ITs: una base de datos por módulo (`erp_bridge_it_sales`) en el único
  contenedor MSSQL (ADR-019/ADR-020).
- `JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`
  (Java 25); los goals con `-pl` resuelven los hermanos desde el repositorio
  local → `install` previo si cambia un módulo del que dependen otros.

## Tasks

- [x] **T1 — Regla en el caso de uso** (comportamiento)
  - [x] T1.1 Test RED: forma de pago inexistente → `SalesNotePaymentMethodNotFoundException` y el gateway **no** se invoca
  - [x] T1.2 Test RED: forma de pago existente → `create`/`update` se invocan con la proyección resuelta
  - [x] T1.3 Test RED: el guard de facturación (409) y el de cliente (422) ganan al de forma de pago (422)
  - [x] T1.4 `SalesNotePaymentMethodNotFoundException extends DomainException`
  - [x] T1.5 `SyncSalesNoteUseCase`: inyecta `LocatePaymentMethodUseCase`; orden facturado (409) → cliente (422) → forma de pago (422) → persistencia
  - [x] T1.6 `SalesNoteConfiguration`: la dependencia se inyecta por parámetro de `@Bean`

- [x] **T2 — Contrato HTTP 422**
  - [x] T2.1 `SalesNoteSyncController`: `catch (SalesNotePaymentMethodNotFoundException)` → 422 `payment_method_not_found`, antes del `catch (DomainException)` genérico
  - [x] T2.2 `@ApiResponse` 422 actualizado (Swagger)
  - [x] T2.3 Test de contrato (`@WebMvcTest`): status 422 + `error = payment_method_not_found`

- [x] **T3 — Refactor del gateway** (infraestructura)
  - [x] T3.1 `ErpSalesNoteGateway.create/update` reciben `PaymentMethodProjection`
  - [x] T3.2 `WingestSalesNoteGateway`: se elimina `resolvePaymentMethod` y la dependencia de `ErpPaymentMethodGateway`
  - [x] T3.3 Tests del gateway ajustados al cambio de firma

- [x] **T4 — IT de la regla contra SQL Server**
  - [x] T4.1 Cableado del IT: `LocatePaymentMethodUseCaseImpl` real sobre `WingestPaymentMethodGateway`
  - [x] T4.2 Caso positivo: forma de pago sembrada en `forpag` → el albarán se persiste
  - [x] T4.3 Caso negativo: forma de pago inexistente → 422 y **cero** filas en `albfacca` y en `albfacli`

- [x] **T5 — Documentación**
  - [x] T5.1 ADR-032
  - [x] T5.2 `docs/requirements/SPEC.md`: criterio de aceptación nuevo en RF-7
  - [x] T5.3 `AGENTS.md` §7: fila ADR-032
  - [x] T5.4 `README.md` §"Estado": RF-7 implementado end-to-end
  - [x] T5.5 `odd/README.md`: fila del índice

## Acceptance criteria

1. Una sincronización de albarán cuya forma de pago no existe en Wingest
   responde **422** con `error = payment_method_not_found` y **no** escribe ni
   cabecera ni líneas.
2. Una sincronización de albarán cuya forma de pago sí existe se comporta
   como hasta ahora (alta o actualización), escribiendo el `forpag` del
   catálogo.
3. Un albarán ya facturado sigue respondiendo **409 `already_invoiced`** y un
   albarán con cliente inexistente **422 `customer_not_found`**, aunque su
   forma de pago tampoco exista (el orden de los guards se mantiene).
4. El gateway de persistencia **no** consulta el catálogo de formas de pago:
   recibe la proyección ya resuelta y validada.
5. `sales` no depende de `shared/infrastructure` desde su capa `application`.

## Applicable checks

| Check | Alcance | Cuándo |
|---|---|---|
| `./mvnw -pl sales -am verify` | Unitarios + IT de MSSQL de `sales` (requiere Docker) | T1, T2, T3, T4, T5 |
| `./mvnw -pl shared -am verify` | El contrato de `shared` no cambia | T5 |
| `./mvnw -pl app -am test` | Contexto único de `app` (wiring + guard de arquitectura) | T5 |
| Guard `ApplicationLayerDependencyTest` | `sales`, `shared` | T1, T5 |

## Progress

Implementación T1 → T4 y documentación T5 completas y verificadas (2026-11-02).
El trabajo está **commiteado** en dos work-units en la rama
`feature/wingest-sales-note-gateway-impl`: `f962774` — `feat(sales): validate
payment method existence in Wingest before persisting sales note (ADR-032)`
(código y tests de `sales/` + el cableado de `app`) — y el commit de
documentación de esta misma feature. Sin push ni PR: la publicación sigue
siendo decisión del propietario (AGENTS.md §9).

### RED observado

1. **Fase de compilación** (la API nueva todavía no existía):

   `./mvnw -pl sales -am test-compile` →
   `cannot find symbol: class SalesNotePaymentMethodNotFoundException`,
   `method create in class WingestSalesNoteGateway cannot be applied to given
   types; required: SalesNote / found: SalesNote, PaymentMethodProjection`.

2. **Fase de comportamiento** (con el esqueleto de producción ya compilando y
   la rama `NotFound` todavía silenciosa), `./mvnw -pl sales -am test` →
   `Tests run: 539, Failures: 3, Errors: 0`:

   - `SyncSalesNoteUseCaseTest.execute_rejects_a_note_whose_payment_method_does_not_exist`
     → `Expecting code to raise a throwable.`
   - `SyncSalesNoteUseCaseTest.execute_never_writes_when_the_payment_method_does_not_exist`
     → `Expecting code to raise a throwable.`
   - `SalesNoteSyncControllerTest.unknownPaymentMethod_returns422WithPaymentMethodNotFound`
     → `JSON path "$.error" expected:<payment_method_not_found> but was:<validation>`

### GREEN observado

- `./mvnw test` → **BUILD SUCCESS**, los 9 módulos del reactor (ERP Bridge
  Parent, Test Support, Shared, Customer, Provider, Catalog, Sales, Purchasing,
  App).
- `./mvnw verify` → **BUILD SUCCESS**, los 9 módulos del reactor, ~55s.
- Módulo `sales`, unitarios y slice: `Tests run: 539, Failures: 0, Errors: 0,
  Skipped: 0`.
- Módulo `sales`, ITs contra SQL Server real (Docker disponible):
  `SyncSalesNoteUseCaseIT` → 4 tests, 0 fallos; `WingestSalesNoteGatewayIT` →
  13 casos de test, 0 fallos.
- Módulo `app`: `Tests run: 19, Failures: 0, Errors: 0, Skipped: 1` — el único
  skip es `ErpBridgeApplicationSmokeTest`, que está `@Disabled` en el código
  fuente (preexistente, no lo causa este cambio).
- ITs del resto de módulos durante el `verify` completo: `shared` (contadores
  11, formas de pago 5, códigos postales 10), `customer` (mapeo de la entidad
  `clientes` 26), `provider` (runtime MSSQL 1, mapeo de la entidad `proveedo`
  24) — todos con 0 fallos.

### El arreglo del test de cableado de `app`

La nueva dependencia (`LocatePaymentMethodUseCase`) rompió el **contexto
parcial** que `app/src/test/java/com/digalco/erp/app/ErpSalesNoteAdapterWiringTest.java`
construye a mano con `ApplicationContextRunner`:

```
UnsatisfiedDependencyException: Error creating bean with name
'syncSalesNoteUseCase' … parameter 3: No qualifying bean of type
'com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase'
```

El contexto real de `app` **sí** publica ese bean (`SharedConfiguration`, bean
`locatePaymentMethodUseCase`): el fallo estaba en el test, no en la
producción. El arreglo fue **cargar la `SharedConfiguration` real** en el
`ApplicationContextRunner` del test, en vez de registrar un mock de
`LocatePaymentMethodUseCase`. La diferencia no es cosmética: mockear la
dependencia habría dejado el **cableado de producción**
`SharedConfiguration → LocatePaymentMethodUseCase → SyncSalesNoteUseCase` sin
cubrir; con la configuración real, ese cableado queda **probado por un test en
verde**.

### Notas de implementación

- `PaymentMethodProjection.paymentMethodCode()` es exactamente el valor de la
  columna `forpag`: `SalesNoteEntityMapper.toEntity(note, projection, idVenta)`
  lo extrae a `forpagCode` y `updateEntity(entity, note, projection)` lo pasa a
  `SalesNoteCommercialConditionsMapper`. Ningún mapper necesitó cambios.
- Con la proyección ausente, `create` escribe `forpag` vacío y `update`
  conserva el código almacenado (ADR-028): la proyección ausente significa
  "el albarán no transporta forma de pago", nunca "el nombre no existe".
- `PaymentMethodError.Technical` se traduce a
  `SalesNotePaymentMethodLookupException` (no es `DomainException`), de modo que
  el `catch (DomainException)` genérico del controlador no la degrada a 422.

## Next step

El trabajo está terminado, verificado y commiteado. La publicación (`git push`
y la apertura del PR) queda pendiente de la **autorización explícita del
propietario** (AGENTS.md §9): el agente no hace `git push` ni `gh pr create`
por su cuenta.

El siguiente trabajo de RF-7 es **RF-7b/7c** (validación y borrado del albarán
de venta), todavía sin implementar.
