---
id: purchase-08-reference-gateways
module: purchase
title: "Adaptadores de referencia de Wingest del albarán de compra: proveedor, forma de pago y artículo"
status: closed
updated: 2026-11-07
rf: RF-8
---

# Tracking: adaptadores de referencia de Wingest del albarán de compra (RF-8)

> **Scope:** `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/gateway/`,
> `provider/src/main/java/com/digalco/erp/provider/application/` (API pública de existencia) y
> `app/src/test/java/com/digalco/erp/app/PurchaseModuleWiringTest.java`.
> **Reference style:** `catalog/.../WingestProductReferenceGateway` (existencia por SKU) y
> `sales/.../SyncSalesNoteUseCase` (guards pre-persist que consumen APIs públicas de otros módulos).

## Objective

Despertar `POST /api/purchase-notes/sync`: implementar los tres adaptadores de referencia que
existen en `purchase/application/ports/` (`ErpProviderReferenceGateway`,
`ErpPaymentMethodReferenceGateway`, `ErpProductReferenceGateway`) para que
`PurchaseNoteConfiguration`, `SyncPurchaseNoteUseCase` y `PurchaseNoteSyncController` se
instancien en el contexto de Spring.

## Problem

`PurchaseNoteConfiguration` y `PurchaseNoteSyncController` están condicionados con
`@ConditionalOnBean({ErpPurchaseNoteGateway, ErpProviderReferenceGateway,
ErpPaymentMethodReferenceGateway, ErpProductReferenceGateway})`. Los tres puertos de referencia
**no tienen adaptador**: sin ellos, la configuración no se activa, el caso de uso no se publica y
el endpoint de sincronización de compra está dormido (no responde 404 de ruta, no publica handler).
`purchase-sync-usecase-ports.md` (§Next steps) dejó esta pieza planificada pero no implementada.

## Why

- Un guard que no tiene adaptador no es un guard: es código muerto. El endpoint existe en el
  contrato Swagger y en el DTO, pero nadie lo puede llamar.
- Los tres guards de existencia (proveedor, forma de pago, artículo) son la barrera que evita
  dejar un albarán de compra con referencias huérfanas en Wingest (mismo criterio que ADR-031,
  ADR-032 y ADR-033 en el albarán de venta).

## Design decisions

| Decisión | Motivo |
|---|---|
| Cada adaptador **delega en la API pública de aplicación** del módulo que es dueño de la tabla, y no replica el mapeo JPA | `purchase` no puede importar el `infrastructure` de `catalog`, `provider` ni `shared` (AGENTS.md §2). `purchase-sync-usecase-ports.md` §4 ya lo fijó: el consumo de `catalog` desde `purchase` se hace por `LocateProductUseCase`, nunca por su puerto |
| Artículo → `catalog`'s `LocateProductUseCase.existsBySku(ProductSku)` | `articulo` y su clave `CODART` ya están mapeados en `catalog` (ADR-033). `purchase` no duplica ni la entidad ni la tabla |
| Forma de pago → `shared`'s `LocatePaymentMethodUseCase.locateByCode(code)` | El catálogo `forpag` vive en `shared` (ADR-028) y su API pública ya resuelve por código |
| Proveedor → nueva API pública `provider`'s `LocateProviderUseCase.existsByCode(Code)` sobre `proveedo` | `provider` no exponía existencia, sólo `findByCode` (que carga la fila entera y resuelve el código postal: caro para un guard). Se le añade un método de existencia al gateway (`ErpProviderGateway.existsByCode`) y se publica como caso de uso, con el mismo patrón que `customer` (`LocateCustomerUseCase`) y `catalog` (`LocateProductUseCase`) |
| `purchase` declara dependencia Maven de `catalog` y `provider` (compile scope) | Precedente de `sales`, que depende de `customer` y `catalog` para sus guards (ADR-031, ADR-033) |
| Los tres adaptadores son `@Component` + `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")` | ADR-018: un único selector global de adaptador ERP |
| `existsProduct(String)` traduce a `ProductSku` y un código inválido (>20 caracteres) responde `false` | `CODART` es `char(20)` en Wingest: un código más largo no puede existir, luego la respuesta correcta es "no existe" (422 `product_not_found`), no una excepción |
| El nombre de los adaptadores sigue el plan de `purchase-sync-usecase-ports.md` | `WingestProviderReferenceGateway`, `WingestPaymentMethodReferenceGateway`, `WingestProductReferenceGateway` |

## Scope (allowed edit surfaces)

- `provider/src/main/java/com/digalco/erp/provider/application/ports/ErpProviderGateway.java`
- `provider/src/main/java/com/digalco/erp/provider/application/usecase/LocateProviderUseCase.java`
- `provider/src/main/java/com/digalco/erp/provider/application/usecase/LocateProviderUseCaseImpl.java`
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderGateway.java`
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/config/ProviderConfiguration.java`
- `provider/src/test/java/com/digalco/erp/provider/application/usecase/LocateProviderUseCaseImplTest.java`
- `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderGatewayTest.java`
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/gateway/WingestProviderReferenceGateway.java`
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/gateway/WingestPaymentMethodReferenceGateway.java`
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/gateway/WingestProductReferenceGateway.java`
- `purchase/src/test/java/com/digalco/erp/purchase/infrastructure/erp/wingest/gateway/`
- `purchase/pom.xml`
- `app/src/test/java/com/digalco/erp/app/PurchaseModuleWiringTest.java`
- `docs/architecture/adr/ADR-047-*.md`
- `AGENTS.md`, `odd/README.md`, `odd/tasks/purchase-08-reference-gateways.md`

## Plan

### Task 1 — API pública de existencia en `provider` (RED → GREEN)

- [x] `ErpProviderGateway.existsByCode(Code)` + `WingestProviderGateway` (existencia por `existsById`).
- [x] `LocateProviderUseCase` / `LocateProviderUseCaseImpl` + bean en `ProviderConfiguration`.

### Task 2 — Los tres adaptadores de referencia en `purchase` (RED → GREEN)

- [x] `WingestProviderReferenceGateway` → `LocateProviderUseCase`.
- [x] `WingestPaymentMethodReferenceGateway` → `LocatePaymentMethodUseCase`.
- [x] `WingestProductReferenceGateway` → `LocateProductUseCase`.
- [x] Dependencias Maven `erp-bridge-catalog` y `erp-bridge-provider` en `purchase/pom.xml`.

### Task 3 — El endpoint deja de estar dormido

- [x] `PurchaseModuleWiringTest` (en `app/`) certifica `PurchaseNoteConfiguration`,
      `SyncPurchaseNoteUseCase`, `PurchaseNoteSyncController` y el handler `POST /api/purchase-notes/sync`.

### Task 4 — Verificación

- [x] `./mvnw clean test -pl provider` → verde — `Tests run: 437, Failures: 0, Errors: 0`.
- [x] `./mvnw clean test -pl purchase` → verde — `Tests run: 171, Failures: 0, Errors: 0`.
- [x] `./mvnw clean test -pl app -am` → verde — BUILD SUCCESS, todos los módulos SUCCESS.

## Acceptance criteria

- [x] Los tres puertos de referencia tienen un adaptador `@Component` con
      `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`.
- [x] `PurchaseNoteConfiguration` se activa y `SyncPurchaseNoteUseCase` se publica.
- [x] `PurchaseNoteSyncController` se registra y el handler `POST /api/purchase-notes/sync` existe
      en el `RequestMappingHandlerMapping` del contexto real de `app`.
- [x] Cada adaptador tiene test unitario (un test por comportamiento).
- [x] `provider` expone la existencia de proveedor como API pública de aplicación.
- [x] Verificación exigida en verde.

## Deviations and open decisions

1. **`provider` gana una API pública.** `purchase` no puede leer `proveedo` por sí mismo (su
   `infrastructure` es taboo) y `provider` no exponía existencia. Se le añade
   `LocateProviderUseCase`, con el mismo rol que `LocateCustomerUseCase` (ADR-031) y
   `LocateProductUseCase` (ADR-033).
2. **Sin entidades nuevas.** No se mapea `proveedo`, `forpag` ni `articulo` en `purchase`: el
   contexto de `app` comparte una única `EntityManagerFactory` y un mapeo duplicado de la misma
   tabla física generaría DDL duplicado en el perfil de test (H2 `create-drop`).
3. **Nombre homónimo.** `ErpProviderGateway` existe en `provider` y `purchase` con paquetes
   distintos; el consumo de `provider` desde `purchase` se hace por `LocateProviderUseCase`,
   nunca por su puerto (mismo criterio que `catalog`/`purchase` en ADR-033).
4. **Nombre de bean cualificado para el adaptador de artículo.** `catalog` ya publica una clase
   `WingestProductReferenceGateway` (su propio puerto de referencia de artículo). El adaptador de
   `purchase` conserva el nombre de clase y el paquete, pero se anota
   `@Component("purchaseWingestProductReferenceGateway")`: sin la cualificación, Spring lanzaría
   `ConflictingBeanDefinitionException` por el nombre de bean homónimo.

## Next steps

- Ninguno para RF-8: el endpoint de sincronización de compra queda operativo.

## Relevant Files

- `purchase/src/main/java/com/digalco/erp/purchase/application/ports/` — puertos de referencia, ya con adaptador Wingest.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/config/PurchaseNoteConfiguration.java` — condición `@ConditionalOnBean` que ahora sí se cumple.
- `provider/src/main/java/com/digalco/erp/provider/application/ports/ErpProviderGateway.java` — gateway de proveedor (gana `existsByCode`).
- `app/src/test/java/com/digalco/erp/app/PurchaseModuleWiringTest.java` — prueba de cableado en el contexto real.
