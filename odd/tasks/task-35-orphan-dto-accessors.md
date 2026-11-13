---
id: task-35-orphan-dto-accessors
module: transversal
title: "Accessors huérfanos de los DTOs de auditoría: verificación y veredicto"
status: closed
updated: 2026-11-10
rf: RF-7, RF-8
---

# Tracking: TASK-35 — accessors huérfanos de los DTOs de auditoría

> **Context:** hipótesis del Lote 7: tras la unificación de los endpoints de auditoría, quedaban
> atributos **sin uso** en los DTOs de auditoría de `sales` y `purchase`.
> **Reference:** auditoría SOLID & DRY (TASK-35),
> [ADR-046](../../docs/architecture/adr/ADR-046-auditoria-por-lotes-albaran-compra-wingest.md)
> §6.2 E2 (los nombres físicos publicados por `purchase`),
> [ADR-040](../../docs/architecture/adr/ADR-040-auditoria-consistencia-albaran-venta-wingest.md)
> §6.2 E2 (el DTO neutral de `sales`), ADR-023 (una proyección no es un tipo de dominio).
> **Out of scope:** los DTOs que no son de auditoría, la unificación del dialecto `code` vs `type`
> entre los dos módulos, y cualquier cambio de contrato publicado.

## Objective

**Verificar** la hipótesis "hay atributos huérfanos en los DTOs de auditoría" y dejar escrito el
**veredicto**. En concreto: barrer todos los DTOs de auditoría de `sales` y de `purchase`, contar
los accessors sin referencia programática y determinar, para cada uno, si es **código muerto** o si está **vivo
en el cable** porque Jackson lo serializa.

## Problem

La hipótesis venía del Lote 6: al unificar los endpoints de auditoría y crear `UnexpectedPurchaseNote`, el
barrido de referencias mostró DTOs cuyos accessors no aparecían en ninguna llamada. La pregunta que había que
responder con evidencia —no con impresión— es si esos accessors están **muertos** (y por tanto borrables) o si
**están vivos** porque su valor viaja por el cable.

El riesgo de borrarlos sin más era obvio: un accessor de un `record` serializado por Jackson se invoca **de
forma reflectiva**, así que un grep de referencias programáticas lo marca como "sin uso" aunque su valor esté en
la respuesta HTTP.

## Scope

| Área tocada | Ruta |
|---|---|
| DTOs de auditoría de `sales/note/application/dto/` — `SalesNoteAuditBatchResultDto`, `SalesNoteAuditResultDto`, `SalesNoteDiscrepancyDto`, `UnexpectedSalesNote` | barrido (sin cambio) |
| DTOs de auditoría de `purchase/` — `BatchAuditResponse`, `UnexpectedPurchaseNote` y el resto del DTO de auditoría | barrido (sin cambio) |
| `shared/application/audit/` — motor compartido | barrido (sin cambio) |
| Código de producción y de test | barrido (sin cambio) |

## Checklist

- [x] T-01 Enumerados todos los DTOs de auditoría de `sales` y de `purchase`
- [x] T-02 Contadas las referencias programáticas de cada accessor
- [x] T-03 Clasificado cada accessor sin referencia: **código muerto** o **vivo en el cable**
- [x] T-04 Verificado el caso de `BatchAuditResponse.reports()` y
      `BatchAuditResponse.unexpectedInErp()`: cero referencias programáticas, pero son el cuerpo
      HTTP de la respuesta
- [x] T-05 Verificado el caso de `UnexpectedPurchaseNote.can/ejealb/numalb/fecalb/codpro/totfac`:
      cero referencias programáticas, pero se publican como `CAN`, `EJEALB`, `NUMALB`, `FECALB`,
      `CODPRO` y `TOTFAC` (ADR-046 §6.2 E2)
- [x] T-06 Verificado el caso de los accessors usados dentro del **mismo** record
- [x] T-07 **Veredicto: no existe ningún accessor muerto.** No se eliminó nada
- [x] T-08 La hipótesis queda falsificada por escrito

## Verification

Barrido de referencias sobre los DTOs de auditoría de `sales` y `purchase` (accessors con cero llamadas
explícitas, contra el código de producción y de test):

```
BatchAuditResponse.reports()        → 0 referencias programáticas → VIVO-EN-EL-CABLE (cuerpo HTTP)
BatchAuditResponse.unexpectedInErp() → 0 referencias programáticas → VIVO-EN-EL-CABLE (cuerpo HTTP)
UnexpectedPurchaseNote.can           → 0 referencias programáticas → VIVO-EN-EL-CABLE (CAN)
UnexpectedPurchaseNote.ejealb        → 0 referencias programáticas → VIVO-EN-EL-CABLE (EJEALB)
UnexpectedPurchaseNote.numalb        → 0 referencias programáticas → VIVO-EN-EL-CABLE (NUMALB)
UnexpectedPurchaseNote.fecalb        → 0 referencias programáticas → VIVO-EN-EL-CABLE (FECALB)
UnexpectedPurchaseNote.codpro        → 0 referencias programáticas → VIVO-EN-EL-CABLE (CODPRO)
UnexpectedPurchaseNote.totfac        → 0 referencias programáticas → VIVO-EN-EL-CABLE (TOTFAC)
```

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -o -q test
```

→ **BUILD SUCCESS** en los nueve módulos (suite del Lote 7; ver TASK-40 para el recuento consolidado).

## Outcome

**Veredicto: la hipótesis es FALSIFICADA. No existe ningún accessor muerto en los DTOs de
auditoría de `sales` y `purchase`, y no se eliminó nada.**

Cada componente de cada DTO de auditoría con cero referencias programáticas cae en una de estas dos categorías:

1. **VIVO-EN-EL-CABLE** — es un `record` serializado por Jackson: su accessor se invoca de forma
   **reflectiva** y su valor está en la respuesta HTTP. Ejemplos: `BatchAuditResponse.reports()` y
   `BatchAuditResponse.unexpectedInErp()` (el cuerpo del informe del lote), y los seis componentes
   de `UnexpectedPurchaseNote`, que se publican con los nombres físicos `CAN`, `EJEALB`, `NUMALB`,
   `FECALB`, `CODPRO` y `TOTFAC` por decisión de ADR-046 §6.2 E2.
2. **USADO DENTRO DEL PROPIO RECORD** — el accessor se invoca desde otro componente de la misma
   clase.

Lo que **no** se encontró: un accessor al que no llegue ni el cable ni la propia clase.

**Evidencia:** barrido completo de los DTOs de auditoría de los dos módulos; el recuento de la
suite completa del Lote 7 está en TASK-40.

## Deuda

1. **La distinción entre "sin referencia programática" y "código muerto" no está automatizada.**
   El veredicto de este documento es el resultado de un barrido manual: un guard que distinga
   "accessor vivo en el cable" de "accessor muerto" en los records del contrato HTTP daría el
   mismo veredicto de forma continua. **Sigue vigente.**
2. `sales` y `purchase` siguen hablando dos dialectos de discrepancia (`code` frente a `type`).
   **Sigue vigente.**
