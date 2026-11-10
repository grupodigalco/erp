---
id: task-30-port-homonym-resolution
module: transversal
title: "Homonimia de puertos resuelta: los tres puertos de referencia de `purchase` se renombran por capacidad"
status: closed
updated: 2026-11-10
rf: RF-8
---

# Tracking: TASK-30 — homonimia de puertos resuelta

> **Context:** tres puertos de `purchase/application/ports/` compartían su nombre simple con el
> puerto equivalente del módulo dueño de la capacidad (`provider/`, `catalog/`). El nombre simple
> repetido en dos módulos es un defecto de lectura aunque compile.
> **Reference:** auditoría SOLID & DRY (TASK-30),
> [ADR-048](../../docs/architecture/adr/ADR-048-desacoplar-adaptadores-referencia-compra-del-selector-vendor.md)
> §2.6 D6 (el renombrado por capacidad) y §2.5 (el prefijo `Erp` se conserva),
> [ADR-008](../../docs/architecture/adr/ADR-008-erp-gateway-naming-convention.md) §2 (forma
> `Erp<Capacidad>Gateway`),
> [ADR-051](../../docs/architecture/adr/ADR-051-port-segregation-write-and-reference-reads.md) §6
> (seguimiento), skills `erp-gateway-naming` y `clean-architecture`.
> **Out of scope:** los **adaptadores** de `purchase/infrastructure/gateway/`, que son neutrales de
> vendor por ADR-048 §2.1 y conservan su nombre; los puertos de `provider/`, `catalog/` y
> `customer/`, que no se tocan; y la unificación del dialecto de discrepancias `code` vs `type`
> entre `sales` y `purchase` (deuda heredada del Lote 7).

## Objective

Que **ningún nombre simple de puerto quede repetido entre módulos**. En concreto: los tres puertos de referencia
de `purchase` se llaman `ErpPurchase<Capacidad>ReferenceGateway`, de modo que un lector que abre `provider/` o
`catalog/` y ve `ErpProviderReferenceGateway` o `ErpProductReferenceGateway` sabe, sin ambigüedad, que **no** es
el mismo contrato que el de `purchase/`.

## Problem

### 1. Dos interfaces distintas, el mismo nombre

| Nombre simple | Módulo | Semántica |
|---|---|---|
| `ErpProviderReferenceGateway` | `provider` | `existsByCode(Code)` — lee la tabla de proveedores de Wingest |
| `ErpProviderReferenceGateway` | `purchase` | `existsProvider(Code)` — delega en `LocateProviderUseCase` de `provider` |
| `ErpProductReferenceGateway` | `catalog` | `existsBySku(...)` — lee la tabla de artículos de Wingest |
| `ErpProductReferenceGateway` | `purchase` | `existsProduct(...)` — delega en `LocateProductUseCase` de `catalog` |

`ErpPaymentMethodReferenceGateway` no tenía homónimo: `shared/` expone `ErpPaymentMethodGateway`, no
`ErpPaymentMethodReferenceGateway`. Aun así se renombró, porque el objetivo no era sólo eliminar la homonimia
sino que **los tres puertos de `purchase` compartan una forma**: el calificador `Purchase` dice a qué capacidad
pertenece cada contrato.

### 2. Por qué no se eliminó el prefijo `Erp`

ADR-048 §2.5 manda que el **puerto** de `purchase` conserve el prefijo `Erp`: sigue siendo la puerta al ERP externo, aunque su **adaptador** sea neutral de vendor. Eliminar el prefijo habría movido la frontera de vendor al puerto, que es justo lo que ADR-048 §2.1 evita. La desambiguación se hace **añadiendo** el calificador de capacidad, no quitando el prefijo.

### 3. La lectura del código de cableado

En `PurchaseNoteConfiguration` los tres parámetros del bean se llamaban `providerValidation`, `paymentMethodValidation` y `productValidation`: describían la **finalidad** (una validación) y no el **contrato** que inyectaban. Con el renombrado pasan a `providerReference`, `paymentMethodReference` y `productReference`.

## Scope

| Área tocada | Ruta |
|---|---|
| `purchase/application/ports/` — tres puertos renombrados con `git mv` (historia preservada) | delegada directa |
| `purchase/infrastructure/config/PurchaseNoteConfiguration.java` — imports y parámetros del bean | delegada directa |
| `purchase/application/usecase/SyncPurchaseNoteUseCase.java` y los tres adaptadores de `purchase/infrastructure/gateway/` — tipos inyectados | delegada directa |
| Tests de `purchase/` que nombran los puertos | delegada directa |
| `ADR-048` §2.6 D6 | delegada directa |
| Puertos de `provider/`, `catalog/` y `customer/` | sin cambio (verificado) |
| Adaptadores de `purchase/infrastructure/gateway/` | sin cambio (verificado) |

## Checklist

- [x] T-01 Identificadas las dos homonimias reales (`ErpProviderReferenceGateway`,
      `ErpProductReferenceGateway`) y el tercer puerto que se renombra por uniformidad
- [x] T-02 `ErpProviderReferenceGateway` → `ErpPurchaseProviderReferenceGateway` (con `git mv`)
- [x] T-03 `ErpPaymentMethodReferenceGateway` → `ErpPurchasePaymentMethodReferenceGateway`
- [x] T-04 `ErpProductReferenceGateway` → `ErpPurchaseProductReferenceGateway`
- [x] T-05 Los tres adaptadores (`ProviderReferenceGateway`, `PaymentMethodReferenceGateway`,
      `ProductReferenceGateway`) conservan su nombre: son neutrales de vendor (ADR-048 §2.1)
- [x] T-06 Los puertos de `provider/`, `catalog/` y `customer/` no se tocan
- [x] T-07 Renombrados los parámetros del bean de `PurchaseNoteConfiguration`
      (`providerValidation` → `providerReference`, y análogos)
- [x] T-08 Actualizados los imports y las firmas del caso de uso y de los tres adaptadores
- [x] T-09 ADR-048 §2.6 D6 redactada con la decisión y su justificación
- [x] T-10 Tests de `purchase/` actualizados y en verde
- [x] T-11 `./mvnw test` en verde en los nueve módulos

## Verification

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -o -q test
```

→ **BUILD SUCCESS**, **3474 tests**, 0 fallos, 0 errores, 0 saltados, en los nueve módulos.

Comprobaciones de forma:

```bash
find . -name "Erp*ReferenceGateway.java" -not -path "*/target/*"
# → catalog/…/ErpProductReferenceGateway, customer/…/ErpCustomerReferenceGateway,
#   provider/…/ErpProviderReferenceGateway,
#   purchase/…/ErpPurchasePaymentMethodReferenceGateway,
#   purchase/…/ErpPurchaseProductReferenceGateway,
#   purchase/…/ErpPurchaseProviderReferenceGateway
```

## Outcome

**Qué se cerró:** los tres puertos de referencia de `purchase` se renombran por capacidad y
ningún nombre simple de puerto queda repetido entre módulos.

| Antes | Después |
|---|---|
| `purchase…ports.ErpProviderReferenceGateway` | `purchase…ports.ErpPurchaseProviderReferenceGateway` |
| `purchase…ports.ErpPaymentMethodReferenceGateway` | `purchase…ports.ErpPurchasePaymentMethodReferenceGateway` |
| `purchase…ports.ErpProductReferenceGateway` | `purchase…ports.ErpPurchaseProductReferenceGateway` |

El prefijo `Erp` se conserva (ADR-048 §2.5) y la forma `Erp<Capacidad>Gateway` se conserva (ADR-008 §2): lo que
cambia es que la capacidad lleva ahora el calificador `Purchase`, y eso es lo que hace único el nombre. El renombrado se hizo con `git mv`, de modo que la historia del fichero se conserva.

Los **adaptadores** no se renombraron: `ProviderReferenceGateway`, `PaymentMethodReferenceGateway` y
`ProductReferenceGateway` siguen siendo neutrales de vendor (ADR-048 §2.1). Los puertos de `provider/`,
`catalog/` y `customer/` tampoco se tocaron.

En el cableado, los parámetros del bean de `PurchaseNoteConfiguration` pasaron de `providerValidation` /
`paymentMethodValidation` / `productValidation` a `providerReference` / `paymentMethodReference` /
`productReference`.

La decisión quedó escrita en **ADR-048 §2.6 D6**: "Los tres puertos de `purchase` se renombran por capacidad".

**Evidencia:** `./mvnw -o -q test` → BUILD SUCCESS, 3474 tests, 0 fallos.

## Deuda

1. **`sales` y `purchase` siguen hablando dos dialectos de discrepancia** (`code` frente a `type`) en sus endpoints de auditoría: son contratos ya publicados y unificarlos es un lote aparte. **Sigue vigente.**
2. **El caso de uso de compra sigue llamándose `SyncPurchaseNoteUseCase`** mientras sus pares de `customer`, `provider` y `catalog` son clases concretas sin sufijo `Impl` (ADR-059): esa unificación no entró en este lote. **Sigue vigente.**
