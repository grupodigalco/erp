---
id: purchase-canonical-references
module: purchase
title: "Alinear la resolución de referencias del albarán de compra con el patrón canónico"
status: closed
updated: 2026-11-17
rf: RF-8, RF-8d
---

# Tracking: resolución de referencias del albarán de compra alineada con el patrón canónico

> **Scope:** `purchase/src/main/java/com/digalco/erp/purchase/application/usecase/`,
> `purchase/src/main/java/com/digalco/erp/purchase/application/ports/`,
> `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/gateway/`,
> `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/config/`,
> `purchase/src/test/**`, `app/src/test/**`, `skills/erp-gateway-naming/SKILL.md`,
> `docs/architecture/adr/`, `docs/design/purchases/`.
> **Reference:** ADR-047 §2.2 (la regla: un módulo consume otro módulo **únicamente** a través
> de su API pública de aplicación), ADR-048 (los adaptadores neutros de vendor, ya sin objeto),
> ADR-063 (paridad compra–venta), ADR-031/032/033 (los precedentes de `sales`),
> ADR-059 (casos de uso sin interfaces ficticias), ADR-057 (demarcación transaccional en el
> adaptador), `odd/tasks/purchase-canonical-dto.md` (payload canónico).
> **Out of scope:** el contrato HTTP con Datom (no cambia), el dominio del albarán de compra,
> el motor de auditoría de `shared/application/audit/`, y las APIs públicas de `provider/`,
> `catalog/` y `shared/` (no cambian).

## Objective

Que `purchase` resuelva sus referencias externas (proveedor, forma de pago, artículo) **igual
que `sales`, `customer` y `provider`**: consumiendo la **API pública de aplicación** del módulo
dueño, sin una capa propia de puertos y adaptadores intermedia.

## Problem

`purchase` es el único módulo del bridge que pone una fachada de puertos propios sobre APIs
públicas que ya consume:

| Tipo (compra) | Delega en | Equivalente en `sales` |
|---|---|---|
| `ErpPurchaseProviderReferenceGateway` + `ProviderReferenceGateway` | `LocateProviderUseCase.existsByCode` | `LocateCustomerUseCase`, **directo** en el caso de uso |
| `ErpPurchaseProductReferenceGateway` + `ProductReferenceGateway` | `LocateProductUseCase.existsBySku` | `LocateProductUseCase`, **directo** en el caso de uso |
| `ErpPurchasePaymentMethodReferenceGateway` + `PaymentMethodReferenceGateway` | `LocatePaymentMethodUseCase.locate` | `SalesNotePaymentMethodResolver` (clase en `application/usecase/`) |

Los dos primeros son **passthrough puros** (cero lógica propia). El tercero **duplica**
`SalesNotePaymentMethodResolver` línea a línea (mismo `switch` sobre `PaymentMethodError`, misma
regla "sin forma de pago → `null`") y sólo cambia el nombre de las excepciones. Los seis tipos
existen por historia (ADR-047 §1.1: los puertos estaban declarados **sin adaptador** y el
endpoint dormido), no por una necesidad funcional.

## Design decisions

1. **Un resolver de aplicación, homólogo a `SalesNotePaymentMethodResolver`**:
   `PurchaseNotePaymentMethodResolver` (`purchase/application/usecase/`), que recibe
   `LocatePaymentMethodUseCase` y conserva **exactamente** la lógica y el mapeo de errores
   actuales: `null` o `paymentMethod.paymentMethod() == null` → `null`; `NotFound` → 422
   `payment_method_not_found`; `Validation` → 422 `validation`; `Technical` → 503.
2. **Consumo directo de las APIs públicas**: `SyncPurchaseNoteUseCase` recibe
   `LocateProviderUseCase` y `LocateProductUseCase`; `PurchaseNoteAuditor` recibe el resolver.
   Se borran los tres puertos `ErpPurchase*ReferenceGateway` y los tres adaptadores
   `purchase/infrastructure/gateway/`.
3. **El bean `purchaseNotePaymentMethodResolver`** se publica en una configuración **no
   condicionada** (`PurchaseNoteReferenceConfiguration`), igual que los adaptadores `@Component`
   que sustituye: la capacidad de resolver referencias existe **whatever the active vendor**
   (el invariante de ADR-048 §2.1), y las dos configuraciones de `purchase` (sync y auditoría)
   la inyectan sin acoplarse entre sí.
4. **Orden de guardas intacto**: albarán facturado → proveedor → forma de pago → artículos →
   persistencia. Ninguna referencia se consulta antes de lo que se consultaba antes.
5. **El comportamiento HTTP no cambia**: 422 `provider_not_found`, 422 `payment_method_not_found`,
   422 `product_not_found`, 422 `validation` y 503 `technical_error` siguen igual.
6. **La excepción de naming de la skill `erp-gateway-naming` se limpia**: el ejemplo de
   adaptador delegante era `purchase`; la regla general se conserva como norma de la regla del
   *consumo directo* (ADR-068).

## Scope (autorizado)

**Nuevo en `purchase/`:**
- `purchase/.../application/usecase/PurchaseNotePaymentMethodResolver.java`
- `purchase/.../infrastructure/config/PurchaseNoteReferenceConfiguration.java`

**Se borran:**
- `purchase/.../application/ports/ErpPurchaseProviderReferenceGateway.java`
- `purchase/.../application/ports/ErpPurchasePaymentMethodReferenceGateway.java`
- `purchase/.../application/ports/ErpPurchaseProductReferenceGateway.java`
- `purchase/.../infrastructure/gateway/ProviderReferenceGateway.java`
- `purchase/.../infrastructure/gateway/PaymentMethodReferenceGateway.java`
- `purchase/.../infrastructure/gateway/ProductReferenceGateway.java`
- `purchase/src/test/.../infrastructure/gateway/{ProviderReferenceGatewayTest,PaymentMethodReferenceGatewayTest,ProductReferenceGatewayTest}.java`

**Se modifican:**
- `purchase/.../application/usecase/SyncPurchaseNoteUseCase.java`
- `purchase/.../application/usecase/PurchaseNoteAuditor.java`
- `purchase/.../infrastructure/config/PurchaseNoteConfiguration.java`
- `purchase/.../infrastructure/config/PurchaseNoteAuditConfiguration.java`
- `purchase/src/test/.../application/usecase/SyncPurchaseNoteUseCaseTest.java`
- `purchase/src/test/.../application/usecase/AuditPurchaseNoteUseCaseTest.java`
- `purchase/src/test/.../application/usecase/AuditPurchaseNoteBatchUseCaseTest.java`
- `purchase/src/test/.../application/PurchaseNoteLifecycleIT.java`
- `purchase/src/test/.../infrastructure/http/controller/PurchaseNoteTechnicalFailureTest.java`
- `app/src/test/.../PurchaseModuleWiringTest.java` y `app/src/test/.../ErpAdapterSelectorContractTest.java`
- `skills/erp-gateway-naming/SKILL.md`
- `docs/architecture/adr/ADR-068-*.md` (nuevo) + nota en ADR-063
- `docs/design/purchases/*.md` y `docs/design/purchases/*.svg`

## Checklist

- [x] T-01 `PurchaseNotePaymentMethodResolver` (1:1 con `SalesNotePaymentMethodResolver`)
- [x] T-02 Borrado de los 3 puertos + los 3 adaptadores + sus 3 tests
- [x] T-03 `SyncPurchaseNoteUseCase`, `PurchaseNoteAuditor` y las 2 configuraciones migrados
- [x] T-04 Tests de `purchase/` migrados (mocks) + `app/` (cableado y contrato del selector)
- [x] T-05 Skill `erp-gateway-naming`: limpieza de la excepción de naming
- [x] T-06 ADR-068 + nota en ADR-063 + filas de AGENTS.md §7
- [x] T-07 `docs/design/purchases/` actualizado (md + svg, simétrico con `sales`)
- [x] T-08 Verificación: `./mvnw -pl purchase test`, `./mvnw -pl purchase verify`, `./mvnw test`

## Progress

- [x] T-00 Mapeo de los seis tipos redundantes, sus consumidores y el patrón canónico de los
      otros tres módulos; decisión tomada.
- [x] T-01 `PurchaseNotePaymentMethodResolver` creado, con la guarda de nulo de compra y el
      mapeo de `PaymentMethodError` intacto (NotFound → 422 `payment_method_not_found`,
      Validation → 422 `validation`, Technical → 503 `technical_error`).
- [x] T-02 Borrados los 3 puertos, los 3 adaptadores (el paquete `purchase/infrastructure/gateway/`
      desaparece) y sus 3 tests; la cobertura de la traducción del error sellado pasa al test
      del resolver (`PurchaseNotePaymentMethodResolverTest`, 6 casos).
- [x] T-03 `SyncPurchaseNoteUseCase` consume `LocateProviderUseCase` y `LocateProductUseCase`
      directamente; `PurchaseNoteAuditor` consume el resolver; `PurchaseNoteConfiguration` y
      `PurchaseNoteAuditConfiguration` cablean los nuevos colaboradores; el bean del resolver se
      publica en `PurchaseNoteReferenceConfiguration` (no condicionada).
- [x] T-04 Mocks migrados en los 5 ficheros de test de `purchase` **sin reescribir sus
      expectativas**; `app/PurchaseModuleWiringTest` certifica el cableado canónico y
      `app/ErpAdapterSelectorContractTest` pierde el caso de los adaptadores borrados.
- [x] T-05 Skill `erp-gateway-naming`: diagnóstico 4 y §2.1 reescritos (la excepción del
      adaptador delegante se retira y se sustituye por la regla canónica), §2 y §4 ajustados.
- [x] T-06 [ADR-068](../../docs/architecture/adr/ADR-068-consumo-directo-de-la-api-publica-de-aplicacion.md)
      creado; nota en ADR-063; filas de AGENTS.md §7 actualizadas (ADR-047, ADR-048 y las nuevas
      ADR-067 y ADR-068).
- [x] T-07 `docs/design/purchases/` actualizado: los dos `.svg` (sync y audit) redibujados con
      el patrón canónico, simétricos con los de `sales`, y los dos `.md` con los colaboradores
      nuevos.
- [x] T-08 Verificación en verde (evidencia abajo).

## Evidencia

**Verificación (observada por el orquestador):**

```
$ ./mvnw -pl purchase test
[INFO] Tests run: 397, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS

$ ./mvnw -pl purchase verify
[INFO] Tests run: 397, Failures: 0, Errors: 0, Skipped: 0
[INFO] Tests run: 21, Failures: 0, Errors: 0, Skipped: 0     (ITs contra SQL Server real)
[INFO] BUILD SUCCESS

$ ./mvnw test              (reactor completo, 9 módulos)
test-support 73 · shared 1183 · customer 514 · provider 484 · catalog 158 · sales 820 ·
purchase 397 · app 104  →  0 fallos, 0 errores  →  BUILD SUCCESS
```

**Criterios de aceptación comprobados:**

```
$ grep -rn "ReferenceGateway" purchase/src app/src
→ sólo los puertos/adaptadores de los módulos DUEÑOS (catalog, provider); ninguno de purchase

$ grep -rn "ReferenceGateway" docs/design/purchases/ docs/design/README.md
→ sólo las dos filas de customer y provider (sus puertos siguen existiendo)

$ xmllint --noout docs/design/purchases/sync-purchase-note-usecase-ports.svg \
                      docs/design/purchases/audit-purchase-notes-usecase-ports.svg
exit=0
```

**Comportamiento observable preservado:** el orden de guardas (facturado → proveedor → forma de
pago → artículos → persistencia) y los status HTTP (409 `already_invoiced`, 422
`provider_not_found`, 422 `payment_method_not_found`, 422 `product_not_found`, 422
`validation`, 503 `technical_error`) no cambian: los tests existentes sólo cambiaron de mock.

## Next step

Revisión del owner y, con su autorización explícita, el commit del trabajo (AGENTS.md §9: el
agente no hace commit por su cuenta). No hay tarea de integración para Datom: **el contrato
HTTP no cambia**.

Sin commit: el trabajo queda en el working tree a la espera de revisión y de la autorización
explícita del usuario para `git commit` (AGENTS.md §9).
