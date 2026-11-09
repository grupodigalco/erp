---
id: purchase-sync-usecase-ports
module: purchase
title: "Capa de aplicación del albarán de compra: comando, errores sellados, puertos y caso de uso de sincronización (RF-8)"
status: closed
updated: 2026-11-07
rf: RF-8
---

# Tracking: capa de aplicación del albarán de compra (RF-8)

> **Scope:** `purchase/src/main/java/com/digalco/erp/purchase/application/`
> **Reference style:** `sales/.../sales/note/application/` (guards pre-persist + `Result<T, E>`)
> **Out of scope:** adaptadores de infraestructura (Wingest/JPA), contrato HTTP y cableado en `app/`.

## Objective

Implementar la capa de aplicación del caso de uso "Sincronizar Albarán de Compra"
(RF-8): el comando de entrada, la jerarquía sellada de errores funcionales, los
puertos de salida y la orquestación con guards pre-persist.

## Problem

El módulo `purchase/` sólo tenía el dominio (Tarea 1, `feature/purchase-01-domain-skeleton`):
el agregado `PurchaseNote`, sus value objects y sus tests. Sin capa de aplicación no
había contrato de entrada, ni forma de modelar los fallos funcionales (409/422) sin
excepciones, ni puertos hacia el ERP externo.

## Why

- El guard pre-persist es la barrera que evita dejar basura en Wingest: un albarán
  facturado (409), o un proveedor / forma de pago / artículo inexistente (422), no
  puede persistirse.
- `Result<T, E>` de `shared/` con un error sellado hace que **la exhaustividad la
  compruebe el compilador**: cada nueva variante de error rompe la llamada que la
  consume si no la trata.
- Los puertos de salida se declaran en la capa de aplicación, no en infraestructura:
  el caso de uso sólo habla el lenguaje del dominio.

## Design decisions

| Decisión | Motivo |
|---|---|
| Puertos en `application/ports/` y nombrados `Erp<Capability>Gateway` (ADR-008) | El puerto es el contrato que el caso de uso ve: `Erp` = ERP externo, `Gateway` = puerta hexagonal. `Repository`, `Query`, `Adapter` y `Port` están prohibidos para puertos hacia el ERP |
| `ErpProviderReferenceGateway`, `ErpPaymentMethodReferenceGateway`, `ErpProductReferenceGateway` | La capacidad es un **concepto de dominio** (`Provider`, `PaymentMethod`, `Product`), no un rol técnico; el calificador `Reference` replica el precedente de `catalog` (`ErpProductReferenceGateway.existsBySku`), que es exactamente el mismo rol: existencia en el ERP |
| `PurchaseNoteSyncError` sellado en `application/error/` con cinco variantes | Exhaustividad en compilación; cada variante lleva el dato que identifica el fallo (`PurchaseNoteId`, `ProviderCode`, `PaymentMethodCode`, `productCode`) |
| `DomainValidationError` envuelve el mensaje del dominio | El dominio lanza `IllegalArgumentException` (invariantes propias) y `DomainException` (VO de `shared/`); ambos son fallos de negocio, no técnico |
| Guards en el orden 409 → 422 → 422 → 422 | El conflicto de facturación es el más restrictivo: si el albarán ya está facturado, no tiene sentido validar ni el proveedor |
| `ProductNotFound` con el primer artículo que no existe (orden de línea) | El mensaje identifica el `CODART` concreto que falló |
| Canal por defecto `"B"` en el comando | Wingest sólo tiene el canal comercial para albaranes de compra: la ausencia de canal no debe fallar la sincronización |
| El comando es un carrier de primitivos; las VO se construyen en el caso de uso | Las invariantes las posee la VO (ADR-007), no el DTO |
| El mapeo comando → dominio vive en el caso de uso | El caso de uso es el orquestador; un mapper aparte no aporta valor con un solo origen y un solo destino |

## Scope (allowed edit surfaces)

- `purchase/src/main/java/com/digalco/erp/purchase/application/dto/SyncPurchaseNoteCommand.java`
- `purchase/src/main/java/com/digalco/erp/purchase/application/dto/SyncPurchaseNoteLineCommand.java`
- `purchase/src/main/java/com/digalco/erp/purchase/application/error/PurchaseNoteSyncError.java`
- `purchase/src/main/java/com/digalco/erp/purchase/application/ports/ErpPurchaseNoteGateway.java`
- `purchase/src/main/java/com/digalco/erp/purchase/application/ports/ErpProviderReferenceGateway.java`
- `purchase/src/main/java/com/digalco/erp/purchase/application/ports/ErpPaymentMethodReferenceGateway.java`
- `purchase/src/main/java/com/digalco/erp/purchase/application/ports/ErpProductReferenceGateway.java`
- `purchase/src/main/java/com/digalco/erp/purchase/application/usecase/SyncPurchaseNoteUseCase.java`
- `purchase/src/test/java/com/digalco/erp/purchase/application/usecase/SyncPurchaseNoteUseCaseTest.java`
- `purchase/src/test/java/com/digalco/erp/purchase/architecture/ApplicationLayerDependencyTest.java`
- `purchase/pom.xml` (dependencias de test: `mockito-core`, `erp-bridge-test-support`)
- `odd/tasks/purchase-sync-usecase-ports.md`, `odd/README.md`

## Plan

### Task 1 — Superficie de API (DTOs, error sellado, puertos)

- [x] `SyncPurchaseNoteCommand` / `SyncPurchaseNoteLineCommand` como `record` inmutables,
      con `List.copyOf` sobre las líneas y canal por defecto `"B"`.
- [x] `PurchaseNoteSyncError` sellado con `AlreadyInvoiced`, `ProviderNotFound`,
      `PaymentMethodNotFound`, `ProductNotFound` y `DomainValidationError`.
- [x] Cuatro puertos de salida en `application/ports/`, nombrados `Erp<Capability>Gateway` (ADR-008).

### Task 2 — Caso de uso (RED → GREEN)

- [x] Test primero: 9 tests de comportamiento (camino feliz, persistencia del agregado,
      canal por defecto, 409, 422 proveedor, 422 forma de pago, 422 artículo, descuadre de
      dominio, ejercicio inválido).
- [x] **RED observado** — `./mvnw clean test -pl purchase` → *Tests run: 32, Failures: 8*;
      los 8 fallos son los nuevos tests y fallan por comportamiento ausente
      (`expected: AlreadyInvoiced[... ] but was: DomainValidationError[message=not implemented yet]`),
      no por error de compilación.
- [x] **GREEN observado** — tras implementar la orquestación: *Tests run: 32, Failures: 0*.

### Task 3 — Alineación con ADR-008 (paquete y nombrado de puertos)

- [x] Puertos movidos a `application/ports/` (convención del repo) y renombrados:
      `PurchaseNoteRepositoryPort` → `ErpPurchaseNoteGateway`, `ProviderValidationPort` →
      `ErpProviderReferenceGateway`, `PaymentMethodValidationPort` →
      `ErpPaymentMethodReferenceGateway`, `ProductValidationPort` → `ErpProductReferenceGateway`.
- [x] Paquete `application/port/out/` eliminado.
- [x] Referencias actualizadas en `SyncPurchaseNoteUseCase` y `SyncPurchaseNoteUseCaseTest`.
- [x] Sin referencias residuales: `grep -rn "port\.out\|ValidationPort\|PurchaseNoteRepositoryPort" purchase/src/` → vacío.

### Task 4 — Guard de arquitectura

- [x] `ApplicationLayerDependencyTest` del módulo `purchase` (obligatorio desde AGENTS.md §10
      para todo módulo con capa `application`): ninguna referencia `application → infrastructure`
      (scanner compartido de `test-support`) y ningún import de Spring/JPA en `domain/` ni en
      `application/`.
- [x] La convención de nombrado de ADR-008 queda **verificada por el build**: todo puerto de
      `application/ports/` debe llamarse `Erp<Capability>Gateway`, con una capacidad que sea un
      concepto de dominio (sin `Repository`, `Query`, `Adapter`, `Service`, `Port`, `Validator`…),
      y su `package` debe coincidir con su ubicación.
- [x] Guard con dientes comprobado: un puerto temporal `ProductValidationPort` hizo fallar el test
      con el mensaje `port ProductValidationPort does not follow the Erp<Capability>Gateway
      convention (ADR-008)`; fichero temporal eliminado tras la comprobación.

### Task 5 — Verificación

- [x] `./mvnw clean test -pl purchase` → **Tests run: 36, Failures: 0, Errors: 0 — BUILD SUCCESS**
      (34 tests de la Tarea 2 + 2 checks nuevos del guard de ADR-008).

## Acceptance criteria

- [x] El comando transporta ejercicio, número, canal, fecha, proveedor, forma de pago,
      importes (base imponible, IVA, total) y líneas inmutables.
- [x] El error sellado tiene exactamente las cinco variantes pedidas y es exhaustivo.
- [x] Los cuatro puertos exponen la firma pedida, sólo dependen del dominio de `purchase` y
      cumplen la convención `Erp<Capability>Gateway` en `application/ports/` (ADR-008).
- [x] La orquestación devuelve `Result<PurchaseNoteId, PurchaseNoteSyncError>` y aplica los
      guards en orden: dominio → 409 → 422 proveedor → 422 forma de pago → 422 artículos → `save`.
- [x] Ningún guard fallido invoca `save` (verificado con `verify(..., never()).save(any())`).
- [x] Tests verdes al 100 %.

## Deviations and open decisions

1. **Nombre del puerto de persistencia — RESUELTO.** `PurchaseNoteRepositoryPort` incumplía
   ADR-008 / la skill `erp-gateway-naming` (`Gateway` obligatorio; `Repository`, `Query`, `Adapter`
   y `Port` prohibidos). Renombrado a `ErpPurchaseNoteGateway` y movido a `application/ports/`.
2. **Paquete de los puertos — RESUELTO.** `application/port/out/` (convención hexagonal) →
   `application/ports/` (convención del repo, usada por `customer`, `provider`, `catalog`, `sales`).
3. **Puertos de validación — RESUELTO.** `*ValidationPort` → `Erp<Capability>ReferenceGateway`.
   Los `*ValidatorPort` de `provider` (`CifValidatorPort`, `PaymentDaysValidatorPort`) validan
   *reglas de negocio* contra el ERP y la auditoría N2 los marcó como «la única excepción» al
   patrón `Erp*Gateway`; los puertos de `purchase` son lookups de existencia puros, exactamente el
   rol de `catalog`'s `ErpProductReferenceGateway.existsBySku`, de ahí el calificador `Reference`.
4. **Nombre simple homónimo.** `purchase`'s `ErpProductReferenceGateway` y `catalog`'s
   `ErpProductReferenceGateway` comparten nombre simple en paquetes distintos. No hay colisión de
   compilación: el consumo de `catalog` desde `purchase` se haría por su API pública de aplicación
   (`LocateProductUseCase`), nunca por su puerto.
5. **`ErpProductReferenceGateway.existsProduct(String)`.** El código de artículo entra como `String`
   crudo: `shared/` no expone todavía un VO de artículo y `catalog/` sólo publica
   `LocateProductUseCase.existsBySku(ProductSku)`. El adaptador de infraestructura decide el mapeo.

## Next steps

- Adaptadores de infraestructura: `WingestPurchaseNoteGateway`, `WingestProviderReferenceGateway`,
  `WingestPaymentMethodReferenceGateway` y `WingestProductReferenceGateway` sobre `albfaccp` /
  `albfaclp`, `provee`/`forpag` y `articulo`.
- ADR propio para el módulo `purchase` (la numeración de ADRs llega a ADR-043): reglas de
  facturación del albarán de compra, precálculo del contador `IDCOMPRA` (ADR-026) y reserva de
  `IDENVLIN` para las líneas.
- Contrato HTTP + Swagger (skill `swagger-contracts`) y cableado del bean en `app/`.

## Relevant Files

- `purchase/src/main/java/com/digalco/erp/purchase/application/usecase/SyncPurchaseNoteUseCase.java` — orquestación con guards pre-persist.
- `purchase/src/main/java/com/digalco/erp/purchase/application/error/PurchaseNoteSyncError.java` — jerarquía sellada de errores.
- `purchase/src/main/java/com/digalco/erp/purchase/application/dto/SyncPurchaseNoteCommand.java` — comando de entrada.
- `purchase/src/main/java/com/digalco/erp/purchase/application/ports/` — puertos de salida `Erp<Capability>Gateway` (ADR-008).
- `purchase/src/test/java/com/digalco/erp/purchase/application/usecase/SyncPurchaseNoteUseCaseTest.java` — 9 tests de comportamiento.
- `purchase/src/test/java/com/digalco/erp/purchase/architecture/ApplicationLayerDependencyTest.java` — guard de arquitectura y de la convención ADR-008.
