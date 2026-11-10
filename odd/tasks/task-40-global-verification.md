---
id: task-40-global-verification
module: transversal
title: "Verificación global del reactor contra SQL Server real"
status: closed
updated: 2026-11-10
rf: RF-1, RF-2, RF-3, RF-4, RF-5, RF-6, RF-7, RF-8
---

# Tracking: TASK-40 — verificación global del reactor

> **Context:** el Lote 7 toca los nueve módulos del reactor, incluidos los adaptadores de Wingest.
> La tarea final no es un cambio: es la **verificación global** de que todo el conjunto sigue en
> verde, incluidos los tests de integración contra SQL Server real.
> **Reference:** auditoría SOLID & DRY (TASK-40),
> [ADR-019](../../docs/architecture/adr/ADR-019-testcontainers-mssql-singleton.md) (un único
> contenedor SQL Server por reactor),
> [ADR-020](../../docs/architecture/adr/ADR-020-contenedor-mssql-unico-bd-por-modulo.md) (una base
> de datos por módulo, recreada en cada arranque),
> [ADR-002](../../docs/architecture/adr/ADR-002-stack-tecnológico.md) §7 (estrategia de testing),
> AGENTS.md §5 y §6.2 (Testcontainers requiere Docker), skills `tdd-strict`.
> **Out of scope:** el código de producción (el Lote 7 no introduce comportamiento nuevo más allá
> del contrato de fechas) y la preparación del entorno de CI.

## Objective

Que el Lote 7 cierre con **el reactor entero en verde**, no con un módulo en verde. En concreto: `./mvnw test`
(unitarios y slices de los nueve módulos) y `./mvnw verify` (los mismos **más** los tests de integración contra
un SQL Server **real** en Testcontainers), con un único contenedor para todo el reactor y una base de datos por
módulo.

## Problem

Una verificación por módulo no dice nada sobre el conjunto: el Lote 7 renombró puertos (`purchase`), movió un VO
entre módulos (`shared` → `sales`), unificó el contrato de fechas de
**todos** los endpoints, cambió el tipo publicado de `unexpectedInErp` en `sales`, y añadió dos
guards de arquitectura. Todo eso se cruza entre módulos: un `purchase` que compila con un `shared` obsoleto no
se ve hasta que se cablea la aplicación entera.

La capa de integración es la que más aburre: los IT de los nueve módulos corren contra **SQL Server real** en Testcontainers, con un único contenedor para todo el reactor y una base de datos por módulo, recreada en cada arranque (ADR-019/ADR-020). Un contenedor que no arranca es un fallo de infraestructura, no del código: por eso la verificación global tiene que distinguir las dos cosas.

## Scope

| Área tocada | Ruta |
|---|---|
| Los nueve módulos del reactor: `test-support`, `shared`, `customer`, `provider`, `catalog`, `sales`, `purchase`, `app` | verificación (sin cambio) |
| Docker (contenedor SQL Server de Testcontainers) | requisito del entorno |
| `odd/tasks/batch-07-final-cleanup-and-residual-debt.md` — recuento final observado | parent |

## Checklist

- [x] T-01 `./mvnw test` en verde en los nueve módulos: **3487 tests**, 0 fallos, 0 errores,
      0 saltados
- [x] T-02 Recuento por módulo observado: `test-support` 73, `shared` 1142, `customer` 512,
      `provider` 482, `catalog` 156, `sales` 822, `purchase` 202, `app` 98
- [x] T-03 `./mvnw verify` en verde: los mismos tests **más** la capa de integración contra
      **SQL Server real** vía Testcontainers (un contenedor para el reactor, una base de datos por
      módulo — ADR-019/ADR-020; requiere Docker)
- [x] T-04 El recuento final observado del `verify` queda registrado en el documento de lote
- [x] T-05 Los guards de arquitectura del Lote 7 (contrato de fechas y simetría de la
      reconciliación de líneas) corren dentro de la suite y en verde

## Verification

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"

# unitarios y slices de los nueve módulos
./mvnw test

# unitarios, slices e integración contra SQL Server real (requiere Docker)
./mvnw verify
```

Criterio de aceptación: **ambos** comandos terminan en `BUILD SUCCESS` en los nueve módulos, con
**0 fallos, 0 errores y 0 saltados** en la capa de unitarios/slice, y la capa de integración
contra SQL Server real en verde.

Recuento observado de `./mvnw test` tras el Lote 7 (TASK-37, TASK-38 y el guard de simetría incluidos):

| Módulo | Tests |
|---|---|
| `test-support` | 73 |
| `shared` | 1142 |
| `customer` | 512 |
| `provider` | 482 |
| `catalog` | 156 |
| `sales` | 822 |
| `purchase` | 202 |
| `app` | 98 |
| **Total** | **3487** |

→ **BUILD SUCCESS**, 3487 tests, 0 fallos, 0 errores, 0 saltados.

La capa de integración (`./mvnw verify`) corre contra **SQL Server real** vía Testcontainers: un único
contenedor para el reactor y una base de datos por módulo, recreada en cada arranque (ADR-019/ADR-020), lo que
exige Docker disponible.

Recuento observado del `./mvnw verify` (la segunda cifra de cada módulo es la capa de integración):

| Módulo | Unitarios y slices | Integración (SQL Server real) |
|---|---|---|
| `test-support` | 73 | — |
| `shared` | 1142 | 52 |
| `customer` | 512 | 31 |
| `provider` | 482 | 30 |
| `catalog` | 156 | 8 |
| `sales` | 822 | 43 |
| `purchase` | 202 | 13 |
| `app` | 98 | — |
| **Total** | **3487** | **177** |

→ **BUILD SUCCESS** en los nueve módulos: **3664 tests** (3487 + 177), 0 fallos, 0 errores, 0 saltados.

## Outcome

**Qué se cerró:** el Lote 7 se verifica contra el **reactor completo**, no módulo a módulo.

**`./mvnw test`** — unitarios y slices de los nueve módulos: **BUILD SUCCESS**, **3487 tests**,
0 fallos, 0 errores, 0 saltados. Desglose por módulo: `test-support` 73, `shared` 1142,
`customer` 512, `provider` 482, `catalog` 156, `sales` 822, `purchase` 202, `app` 98.

**`./mvnw verify`** — los mismos tests **más** la capa de integración contra **SQL Server real** en Testcontainers: un único contenedor para el reactor, una base de datos por módulo recreada en cada arranque (ADR-019/ADR-020), con Docker disponible. **BUILD SUCCESS** en los nueve módulos: **177 tests de integración** (`shared` 52, `customer` 31, `provider` 30, `catalog` 8, `sales` 43, `purchase` 13), 0 fallos, 0 errores, 0 saltados. **Total del reactor: 3664 tests.**

**Guards incluidos en la suite.** Los dos guards que el Lote 7 añadió corren dentro del reactor y
están en verde:

- `shared/…/http/RestDateSerializationGuardTest.java` — ninguna fuente de producción de los seis
  módulos declara un `@JsonFormat` de fecha, y el mapper gestionado por Spring serializa
  `yyyy-MM-dd` y `yyyy-MM-dd'T'HH:mm:ss`, trunca la parte sub-segundo y rechaza los formatos
  legados.
- `test-support/…/architecture/LineReconciliationSymmetryScannerTest.java` — los dos gateways
  (`sales` y `purchase`) reconcilian sus líneas de la misma manera: los nueve helpers, la misma
  clave de contador (`TechnicalSequenceKey.forLineId()`), el borrado de las líneas sobrantes una a
  una y el emparejamiento por `NUMLIN`.

**Evidencia:** los comandos y el recuento por módulo de arriba.

## Deuda

1. **La capa de integración depende de Docker**: si el contenedor no arranca, el fallo es de entorno y no de código, y el `./mvnw verify` no puede distinguirlo por sí solo. **Limitación del entorno.**
2. **La verificación global no está automatizada en CI**: `./mvnw verify` se ejecuta a mano al
   cierre del lote. **Sigue vigente.**
3. El **recuento del `verify`** (tests de integración) queda en el documento de lote, no en este
   documento, para que una única cifra sea la fuente de verdad del Lote 7. **Por diseño.**
