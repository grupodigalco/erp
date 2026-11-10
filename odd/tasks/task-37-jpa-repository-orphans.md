---
id: task-37-jpa-repository-orphans
module: transversal
title: "Barrido de los repositorios JPA: ningún método huérfano tras la segregación de puertos"
status: closed
updated: 2026-11-10
rf: RF-1, RF-4, RF-5, RF-6, RF-7, RF-8
---

# Tracking: TASK-37 — barrido de los repositorios JPA

> **Context:** la segregación de puertos de ADR-051 (los puertos de escritura exponen sólo `save`)
> y el desacoplamiento de ADR-048 (los adaptadores de referencia de `purchase` nunca tocan un
> repositorio) **podrían** haber dejado métodos de repositorio sin ningún punto de llamada.
> **Reference:** auditoría SOLID & DRY (TASK-37),
> [ADR-051](../../docs/architecture/adr/ADR-051-port-segregation-write-and-reference-reads.md)
> §6 (seguimiento: cerrado por este barrido),
> [ADR-048](../../docs/architecture/adr/ADR-048-desacoplar-adaptadores-referencia-compra-del-selector-vendor.md)
> §2.5 (los adaptadores de referencia de `purchase` delegan en la API pública del módulo dueño),
> [ADR-012](../../docs/architecture/adr/ADR-012-jpa-upsert-natural-pk.md) (UPSERT por clave
> natural), skills `jpa-repository-conventions` y `clean-architecture`.
> **Out of scope:** añadir métodos a los repositorios, cambiar el esquema de Wingest y cualquier
> cambio de comportamiento de la persistencia.

## Objective

**Verificar** que la segregación de puertos no dejó métodos de repositorio JPA huérfanos, y dejar
constancia del barrido. En concreto: enumerar los repositorios del repositorio, contar sus métodos declarados y
comprobar, uno a uno, que cada método tiene un punto de llamada en el código de producción (`src/main`).

## Problem

La hipótesis del Lote 7 era que la reducción de los puertos a `save` (ADR-051) y la rereescritura de los
adaptadores de referencia de `purchase` (ADR-048) habrían dejado **métodos de repositorio sin consumidor**:
código muerto que la herramienta de análisis no ve porque sigue compilando y que un barrido por grep tampoco ve,
porque Spring Data genera la implementación.

Un método de repositorio no aparece en ninguna llamada si su único "consumidor" es el framework: es el patrón
clásico de la deuda silenciosa en Spring Data.

## Scope

| Área tocada | Ruta |
|---|---|
| Los 11 repositorios JPA de `shared/`, `customer/`, `provider/`, `catalog/`, `sales/` y `purchase/` | barrido (sin cambio) |
| El código de producción de los seis módulos (`src/main`) | barrido (sin cambio) |
| `ADR-051` §6 — el seguimiento queda cerrado | delegada directa |

## Checklist

- [x] T-01 Enumerados los **11** repositorios JPA del repositorio
- [x] T-02 Contados los **16** métodos declarados entre los once repositorios
- [x] T-03 Verificado, método a método, que los **16** tienen un punto de llamada en `src/main`
- [x] T-04 Verificado que `WingestCustomerJpaRepository`, `WingestProviderJpaRepository` y
      `WingestProductJpaRepository` **no declaran ningún método propio** (sólo el `save` /
      `findById` / `existsById` heredados de `JpaRepository`)
- [x] T-05 Verificado que los adaptadores de referencia de `purchase` no tocan ningún repositorio
- [x] T-06 **Veredicto: cero métodos huérfanos.** No hay cambio de código
- [x] T-07 ADR-051 §6 — el seguimiento de la homonimia y del barrido queda cerrado

## Verification

Barrido de los repositorios y de sus métodos declarados:

```bash
find . -name "*JpaRepository.java" -not -path "*/target/*"
```

| Repositorio | Módulo | Métodos declarados |
|---|---|---|
| `WingestSalesNoteJpaRepository` | `sales` | 3 (`findByIdCanAndIdEjealbAndIdNumalb`, `findBillingStatusBy…`, `findByIssueDateRange`) |
| `WingestSalesNoteLineJpaRepository` | `sales` | 1 (`findByIdentificationCanAnd…OrderByIdentificationNumlinAsc`) |
| `WingestPurchaseNoteJpaRepository` | `purchase` | 3 (`findByIdCanAndIdEjealbAndIdNumalb`, `findBillingStatusBy…`, `findByIssueDateRange`) |
| `WingestPurchaseNoteLineJpaRepository` | `purchase` | 1 (`findByIdentificationCanAnd…OrderByIdentificationNumlinAsc`) |
| `WingestNewContadorJpaRepository` | `shared` | 4 (`advanceIfGreater`, `increment`, `incrementBy`, `findNumeroById`) |
| `PostalCodesJpaRepository` | `shared` | 2 (`findFirstByCodpaisAndCodposContaining…`, `findFirstByCodpaisOrderByCodposAsc`) |
| `PaymentMethodsJpaRepository` | `shared` | 1 (`findAllByTrimmedDesIgnoreCase`) |
| `FamilyJpaRepository` | `shared` | 1 (`findFirstByDesadiContainingOrderByCodfamAsc`) |
| `WingestCustomerJpaRepository` | `customer` | 0 (sólo los heredados) |
| `WingestProviderJpaRepository` | `provider` | 0 (sólo los heredados) |
| `WingestProductJpaRepository` | `catalog` | 0 (sólo los heredados) |
| **Total** | | **16** |

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -o -q test
```

→ **BUILD SUCCESS**, **3487 tests**, 0 fallos, 0 errores, 0 saltados, en los nueve módulos.

## Outcome

**Veredicto: no existe ningún método de repositorio JPA huérfano.** Los 11 repositorios declaran
16 métodos y **los 16 tienen punto de llamada en el código de producción** (`src/main`). Cero
métodos muertos.

Tres repositorios no declaran ningún método propio: `WingestCustomerJpaRepository`,
`WingestProviderJpaRepository` y `WingestProductJpaRepository` exponen únicamente lo que heredan de
`JpaRepository` (`save`, `findById`, `existsById`). Es la consecuencia directa de ADR-051: tras la segregación,
el puerto de escritura expone sólo `save` y la lectura de referencia vive en un puerto aparte
(`ErpCustomerReferenceGateway`, `ErpProviderReferenceGateway`).

Los adaptadores de referencia de `purchase` (`ProviderReferenceGateway`, `PaymentMethodReferenceGateway`,
`ProductReferenceGateway`) **no tocan ningún repositorio**: delegan en la API pública de aplicación del módulo
dueño (`LocateProviderUseCase`, `LocatePaymentMethodUseCase`, `LocateProductUseCase`), tal como fija ADR-048
§2.5.

**No hubo ningún cambio de código**: esta tarea es un barrido con veredicto, y el seguimiento que
ADR-051 §6 dejó abierto (la homonimia de puertos) lo cerró TASK-30.

**Evidencia:** recuento de los 11 repositorios y de sus 16 métodos, con punto de llamada verificado
en `src/main` para cada uno; `./mvnw -o -q test` → BUILD SUCCESS, 3487 tests, 0 fallos.

## Deuda

1. **El barrido es manual.** No hay un guard que vuelva a comprobar, en cada build, que todo
   método de repositorio tenga un punto de llamada: un método nuevo sin consumidor volvería a
   colarse sin que nada lo detecte. **Sigue vigente.**
2. **El barrido no cubre los repositorios que sólo heredan** (`WingestCustomerJpaRepository`,
   `WingestProviderJpaRepository`, `WingestProductJpaRepository`): no declaran método propio, así
   que no hay nada que purgar, pero su existencia (frente a un `EntityManager` directo) es una
   convención que sólo fija ADR-012 y el naming de repositorios. **Sin cambio propuesto.**
