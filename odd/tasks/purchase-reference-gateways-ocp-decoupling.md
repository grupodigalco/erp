---
id: purchase-reference-gateways-ocp-decoupling
module: purchase
title: "Adaptadores de referencia del albarán de compra neutrales de vendor: desacoplamiento OCP del selector erp.adapter"
status: closed
updated: 2026-11-09
rf: RF-8
---

# Tracking: adaptadores de referencia del albarán de compra neutrales de vendor (TASK-04)

> **Scope:** `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/gateway/` (nuevo),
> `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/gateway/` (los dos
> adaptadores de vendor se quedan), `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/config/`,
> `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http/controller/`,
> `purchase/src/test/`, `app/src/test/`, `docs/architecture/adr/ADR-048-*.md`,
> `skills/erp-gateway-naming/SKILL.md`.
> **Reference style:** `odd/tasks/purchase-08-reference-gateways.md` (los tres adaptadores que
> este documento desacopla), `odd/tasks/counter-key-type-segregation.md` (hallazgo #4 de la misma
> auditoría SOLID & DRY).

## Objective

Desacoplar los tres adaptadores de referencia inter-modulares de `purchase` del selector global
`erp.adapter` y del naming de vendor, para que el endpoint `POST /api/purchase-notes/sync` no
desaparezca en silencio cuando cambie el adaptador activo.

## Problem

`purchase-08-reference-gateways.md` (ADR-047 §2.5) dejó los tres adaptadores de referencia
(`WingestProviderReferenceGateway`, `WingestPaymentMethodReferenceGateway`,
`WingestProductReferenceGateway`) atados a `@ConditionalOnProperty(name = "erp.adapter",
havingValue = "wingest")`.

El defecto es que **esos adaptadores no hablan con el ERP externo**: delegan en la API pública de
aplicación del módulo que es dueño de la tabla (`LocateProviderUseCase` de `provider`,
`LocatePaymentMethodUseCase` de `shared`, `LocateProductUseCase` de `catalog`). Su vendor no está
en su código: está en el módulo dueño.

Con la condición en su sitio, el día que exista un adaptador SQLpyme (ADR-004 lo anticipa):

1. `provider`, `shared` y `catalog` publican sus APIs públicas con su propio adaptador de vendor.
2. `purchase` publica su adaptador SQLpyme de `ErpPurchaseNoteGateway`.
3. Los tres adaptadores de referencia de `purchase` **desaparecen** (su condición ya no se cumple).
4. `PurchaseNoteConfiguration` no se activa → `SyncPurchaseNoteUseCase` no se publica →
   `PurchaseNoteSyncController` no se registra → **`POST /api/purchase-notes/sync` desaparece**.

El endpoint depende de un detalle de configuración de otro módulo: eso es exactamente lo que OCP
prohíbe (abierto/cerrado a la extensión, cerrado a la modificación).

## Why

- **El defecto es silencioso.** No es un 404 de ruta ni un error de arranque: el endpoint simplemente
  no está en el contexto, y el contrato Swagger sigue publicándolo.
- **La frontera vendor/no-vendor es objective, no estética.** Solo `WingestPurchaseNoteGateway` y
  `WingestPurchaseNoteAuditGateway` tocan `albfaccp`, `albfaclp` y `newcontador`. Los otros tres
  no tocan ninguna tabla del ERP externo.
- **La colisión de nombres de bean era el síntoma.** ADR-047 §2.5 tuvo que cualificar el bean
  `purchaseWingestProductReferenceGateway` para no chocar con el `WingestProductReferenceGateway` de
  `catalog`: el nombre de vendor era el que provocaba la colisión, no el paquete.

## Design decisions

| Decisión | Motivo |
|---|---|
| Los tres adaptadores se reubican en `purchase/infrastructure/gateway/` (fuera del subárbol `erp/wingest/`) | El paquete dice en el sitio lo que el código dice: aquí no hay vendor. `purchase/infrastructure/erp/wingest/gateway/` queda para los adaptadores que sí hablan con Wingest |
| `WingestProviderReferenceGateway` → `ProviderReferenceGateway`, `WingestPaymentMethodReferenceGateway` → `PaymentMethodReferenceGateway`, `WingestProductReferenceGateway` → `ProductReferenceGateway` | Un adaptador que no accede a ninguna tabla del ERP externo no lleva prefijo de vendor: el nombre debe describir lo que hace, no un vendor que no aparece en su código (ADR-048 §2.5, excepción registrada en la skill `erp-gateway-naming`) |
| Los tres son `@Component` **incondicionales** | Son la puerta de entrada a una capacidad de otro módulo, no al ERP externo. Su Availability depende de que el módulo dueño publique su API pública, que es la regla del repositorio |
| `WingestPurchaseNoteGateway` y `WingestPurchaseNoteAuditGateway` **mantienen** `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")` | Son el punto donde el vendor entra en `purchase`: leen y escriben tablas de Wingest (ADR-048 §2.2) |
| `PurchaseNoteConfiguration` y `PurchaseNoteSyncController` condicionan solo con `@ConditionalOnBean(ErpPurchaseNoteGateway.class)` | Los tres puertos de referencia siempre tienen adaptador: enumerarlos en la condición no añade información. La condición real de la capacidad es "existe el adaptador de persistencia del albarán de compra" (ADR-048 §2.3) |
| El bean cualificado `purchaseWingestProductReferenceGateway` desaparece | El bean de `purchase` pasa a llamarse `productReferenceGateway` y el de `catalog` sigue siendo `wingestProductReferenceGateway`: no hay homónimo que cualificar (ADR-048 §2.4) |
| Los puertos no se renombran (`ErpProviderReferenceGateway`, `ErpPaymentMethodReferenceGateway`, `ErpProductReferenceGateway`) | El puerto sigue siendo la puerta a un ERP externo; lo que cambia es quién lo implementa y desde dónde. El prefijo `Erp` y el sufijo `Gateway` se mantienen (ADR-008) |
| Se añade `ErpAdapterSelectorContractTest.purchase_reference_adapters_do_not_bind_to_the_vendor_selector` | Sin un guard, la condición puede volver colarse sin que nadie lo note: el defecto que se corrige es invisible en la suite |

## Scope (allowed edit surfaces)

- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/gateway/ProviderReferenceGateway.java`
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/gateway/PaymentMethodReferenceGateway.java`
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/gateway/ProductReferenceGateway.java`
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/gateway/WingestProviderReferenceGateway.java` (eliminado)
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/gateway/WingestPaymentMethodReferenceGateway.java` (eliminado)
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/gateway/WingestProductReferenceGateway.java` (eliminado)
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/config/PurchaseNoteConfiguration.java`
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http/controller/PurchaseNoteSyncController.java`
- `purchase/src/test/java/com/digalco/erp/purchase/infrastructure/gateway/`
- `purchase/src/test/java/com/digalco/erp/purchase/infrastructure/erp/wingest/gateway/`
- `purchase/src/test/java/com/digalco/erp/purchase/application/PurchaseNoteLifecycleIT.java`
- `app/src/test/java/com/digalco/erp/app/PurchaseModuleWiringTest.java`
- `app/src/test/java/com/digalco/erp/app/ErpAdapterSelectorContractTest.java`
- `docs/architecture/adr/ADR-047-verificacion-existencia-referencias-albaran-compra.md`
- `docs/architecture/adr/ADR-048-desacoplar-adaptadores-referencia-compra-del-selector-vendor.md`
- `skills/erp-gateway-naming/SKILL.md`
- `AGENTS.md`, `odd/README.md`, `odd/tasks/purchase-reference-gateways-ocp-decoupling.md`

## Plan

### Task 1 — Reubicar y renombrar los tres adaptadores (RED → GREEN)

- [x] `ProviderReferenceGateway`, `PaymentMethodReferenceGateway`, `ProductReferenceGateway` en
      `purchase/infrastructure/gateway/`, `@Component` sin `@ConditionalOnProperty`.
- [x] Los `Wingest*ReferenceGateway` de `purchase/infrastructure/erp/wingest/gateway/` eliminados.

### Task 2 — Ajustar el cableado

- [x] `PurchaseNoteConfiguration` y `PurchaseNoteSyncController` condicionan solo con
      `ErpPurchaseNoteGateway`.
- [x] `WingestPurchaseNoteGateway` y `WingestPurchaseNoteAuditGateway` conservan el selector.

### Task 3 — Adaptar la suite

- [x] Tests unitarios movidos y renombrados (`ProviderReferenceGatewayTest`,
      `PaymentMethodReferenceGatewayTest`, `ProductReferenceGatewayTest`).
- [x] `PurchaseNoteLifecycleIT` importa los adaptadores neutrales.
- [x] `PurchaseModuleWiringTest` resuelve los puertos contra los adaptadores neutrales.
- [x] `ErpAdapterSelectorContractTest` certifica que los tres **no** se atan al selector.

### Task 4 — Verificación

- [x] `./mvnw test` → verde — 3155 tests, 0 fallos, 0 errores, 0 skipped (9 módulos).
- [x] `./mvnw verify` → verde — 184 tests de integración contra SQL Server real
      (Testcontainers), incluidos `PurchaseNoteLifecycleIT` (13/13) y `SyncSalesNoteUseCaseIT` (8/8).

## Acceptance criteria

- [x] Los tres adaptadores de referencia viven en `purchase/infrastructure/gateway/` y no declaran
      `@ConditionalOnProperty`.
- [x] Sus nombres no contienen el token de vendor.
- [x] `WingestPurchaseNoteGateway` y `WingestPurchaseNoteAuditGateway` conservan
      `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`.
- [x] `PurchaseNoteConfiguration` y `PurchaseNoteSyncController` se activan con
      `@ConditionalOnBean(ErpPurchaseNoteGateway.class)`.
- [x] No hay colisión de nombres de bean (`productReferenceGateway` vs
      `wingestProductReferenceGateway`).
- [x] `POST /api/purchase-notes/sync` sigue publicado y registrado en el contexto real de `app`.
- [x] Un guard certifica que los tres adaptadores neutrales no se atan al selector de vendor.
- [x] Verificación exigida en verde (unit/slice e integración).

## Deviations and open decisions

1. **Se amplía el alcance de la condición de la configuración.** La tarea pedía "actualizar
   `PurchaseNoteConfiguration.java` y `PurchaseNoteSyncController.java` si registran o referencian
   explícitamente clases/beans antiguos". No registraban beans antiguos, pero sí enumeraban los tres
   puertos de referencia en su `@ConditionalOnBean`. Mantenerlos habría dejado una condición que
   dice "esta capacidad depende de tres beans que siempre existen": se reducen a
   `ErpPurchaseNoteGateway`, que es la condición real. Es la parte del cambio que cierra el
   defecto OCP, no un retoque.
2. **Excepción al naming de ADR-008.** La skill `erp-gateway-naming` marca como anti-patrón un
   adaptador sin vendor. Aquí se registra una excepción acotada (un adaptador que no accede a
   ninguna tabla del ERP externo no lleva vendor), con su criterio y su guard. La skill se actualiza
   con la excepción; los puertos no cambian.
3. **`sales` no se toca.** Sus guards (cliente, forma de pago, artículo) tienen el mismo perfil y
   el mismo defecto. Es el mismo cambio en otro módulo: rama, ADR y documento propios.
4. **Coste asumido.** Los tres adaptadores se construyen siempre; si el módulo dueño no publica su
   API pública, el arranque falla con un `NoSuchBeanDefinitionException` **explícito** en lugar de
   desaparecer en silencio. Es el contrato que ya respeta el resto del bridge (un solo vendor
   activo por despliegue, ADR-004 §1, ADR-018 §3.3).

## Next steps

- Desacoplar los guards de `sales` con el mismo patrón, en su propia rama y su propio ADR.

## Relevant Files

- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/gateway/` — los tres adaptadores de referencia neutrales de vendor.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/gateway/` — los dos adaptadores que sí hablan con Wingest.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/config/PurchaseNoteConfiguration.java` — condición reducida a `ErpPurchaseNoteGateway`.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http/controller/PurchaseNoteSyncController.java` — misma condición.
- `app/src/test/java/com/digalco/erp/app/ErpAdapterSelectorContractTest.java` — guard del contrato OCP.
- `app/src/test/java/com/digalco/erp/app/PurchaseModuleWiringTest.java` — cableado en el contexto real.
- `docs/architecture/adr/ADR-048-desacoplar-adaptadores-referencia-compra-del-selector-vendor.md` — la decisión.
