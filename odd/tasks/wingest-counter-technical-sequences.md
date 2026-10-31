---
id: wingest-counter-technical-sequences
module: shared
title: "Asignación atómica de los identificadores técnicos legados de Wingest (IDVENTA, IDCOMPRA, IDENVLIN, ACUENREL)"
status: closed
updated: 2026-10-31
rf: none
---

# wingest-counter-technical-sequences

## Goal

Permitir que el Bridge asigne los **contadores correlativos internos de
Wingest** (`IDVENTA`, `IDCOMPRA`, `IDENVLIN`, `ACUENREL`) de forma atómica,
sin tocar la regla vigente para los contadores de dominio: Datom es el único
dueño de `NUMALBCLI`, `NUMALBPRO`, `CODCLI` y `CODPRO`, y el Bridge sólo los
refleja monótonamente.

La decisión queda escrita en
[ADR-026](../../docs/architecture/adr/ADR-026-dualidad-contadores-wingest.md).

## Why

La regla original del componente de contadores —«el Bridge nunca genera
secuencias y nunca hace `numero + 1`»— era correcta para los contadores de
negocio, pero demasiado amplia: las cuatro claves técnicas **no son números de
Datom** (Datom no las envía, no las conoce y no puede inventarlas: un
correlativo sólo tiene sentido respecto de los valores ya consumidos en
Wingest) y sin ellas la fila de `newcontador` no se puede crear.

El coste de mantener la prohibición literal era que esas filas no se podían
dar de alta, o se creaban con un número fijo que rompía la correlatividad y
podía colisionar.

## Problem

- `WingestNewContadorJpaRepository` sólo sabía **avanzar** un contador
  (`advanceIfGreater`: UPDATE condicional `WHERE numero < :candidateNumber`).
  No existía ninguna primitiva **incremental**.
- `WingestCounterService` exponía `ensureAndAdvance` + cuatro conveniencia
  (`advanceSalesNote`, `advancePurchaseNote`, `advanceCustomer`,
  `advanceProvider`). Ninguna asignaba un valor.
- El comentario de clase afirmaba la prohibición sin matiz, y quedaría falso
  en cuanto existiese la asignación técnica.

## Scope

**Dentro de alcance**

- `WingestNewContadorJpaRepository`: `increment(id, modifiedBy)` (UPDATE
  atómico `numero = numero + 1`) y `findNumeroById(id)` (lectura directa de la
  columna).
- `WingestCounterService`: `nextValue(id, modifiedBy)` + las cuatro
  conveniencia `nextSalesId`, `nextPurchaseId`, `nextShippingLineId`,
  `nextRelatedAccount`.
- Tests: `WingestCounterServiceIT` (+5), `WingestNewContadorJpaRepositoryIT`
  (+5) y un `WingestCounterServiceTest` unitario nuevo (+4) para las ramas de
  error.
- Documentación: ADR-026, fila en `AGENTS.md` §7 y exención explícita en el
  skill `jpa-repository-conventions`.

**Fuera de alcance**

- Los casos de uso de `sales/`, `purchasing/` y `catalog/` que consuman estos
  identificadores (deuda §3.3 del ADR).
- Verificar el DDL físico real de `newcontador` (no está en el repositorio).
- Cambiar el contrato REST con Datom: ningún campo nuevo cruza el boundary.

## Tasks

- [x] **T1** — RED: tests que exigen `increment`, `findNumeroById`,
      `nextValue` y `nextSalesId` antes de que exista el código.
      Observado: `cannot find symbol` en `test-compile`.
- [x] **T2** — `increment` + `findNumeroById` en el repository, con
      `@Modifying(clearAutomatically = true, flushAutomatically = true)` y
      `@Transactional` (paridad con `advanceIfGreater`: un `@Query` +
      `@Modifying` no es transaccional por defecto en Spring Data).
- [x] **T3** — `nextValue` en el servicio: crear la fila en 0 si falta →
      `increment` → leer con `findNumeroById`. Falla ruidosamente
      (`IllegalStateException`) si el incremento no toca filas o si el número
      no se puede leer.
- [x] **T4** — Las cuatro conveniencia `next*`, una por clave técnica.
- [x] **T5** — Comentario de clase del servicio reescrito: dos familias de
      contadores en la misma tabla, cada una con su regla.
- [x] **T6** — ADR-026 redactado (dualidad de contadores, atómica de la
      asignación, `nextValue` no idempotente, alternativas descartadas).
- [x] **T7** — Alineación documental: fila en `AGENTS.md` §7, exención en el
      skill `jpa-repository-conventions`, índice de `odd/README.md`.
- [x] **T8** — `./mvnw -pl shared verify` en verde.

## Acceptance

- `./mvnw -pl shared verify` → BUILD SUCCESS, 0 fallos, 0 errores.
- `nextSalesId()` sobre la clave `IDVENTA` ausente devuelve `1`; las
  llamadas siguientes devuelven `2`, `3`, …
- `nextValue()` sobre una clave avanzada previamente por Datom continúa desde
  ese valor (`500` → `501`).
- La familia A (dominio) sigue siendo monótona: un número atrasado no degrada
  el estado; un número avanzado por Datom no se ve afectado por las
  asignaciones técnicas.
- `increment()` sobre una clave inexistente no toca filas.

## Verification evidence

- `./mvnw -pl shared -am -DskipTests install` → **BUILD SUCCESS** (el RED
  previo había fallado con `cannot find symbol` para `increment`,
  `findNumeroById`, `nextValue` y `nextSalesId`).
- `./mvnw -pl shared verify` → **BUILD SUCCESS**.
  - surefire: **185 tests**, 0 fallos, 0 errores, 0 omitidos (incluye
    `WingestCounterServiceTest`, 4 tests nuevos).
  - failsafe (IT contra SQL Server real vía Testcontainers): **50 tests**, 0
    fallos, 0 errores, 0 omitidos.
    - `WingestCounterServiceIT`: 8 tests (3 previos + 5 nuevos).
    - `WingestNewContadorJpaRepositoryIT`: 10 tests (5 previos + 5 nuevos).
- `./mvnw verify` (reactor completo) → **BUILD SUCCESS** en los nueve módulos
  del reactor. Durante la primera pasada fallaba `sales/` con un test roto
  **preexistente y ajeno a este cambio**:
  `SalesNoteEntityMapperTest.toEntity_writes_the_operator_code` (esperaba `21`,
  obtenía `0`), reproducido sobre el árbol base **sin** estos cambios
  (`git stash push -u` + `./mvnw -pl sales test`): el mismo fallo. La causa era
  el commit `01fdd45 fix(sales): update OPERATOR_CODE default to 0 in
  SalesNoteDefaults`, que dejó el test desalineado con el default.
  Corregido en el mismo lote: la aserción ahora se apoya en
  `SalesNoteDefaults.OPERATOR_CODE` y además fija el valor con `isZero()`, de
  modo que ni el mapper ni el default pueden volver a divergir en silencio.
- Revisión nativa (RDD): no procede — el cambio no está commiteado, luego no
  hay candidato que revisar.

## Notes

- `increment` necesita `flushAutomatically = true`: la fila se crea con
  `repository.save()` (merge → `INSERT` pendiente) y el UPDATE en bulk tiene
  que verla. `clearAutomatically = true` desengancha la entidad fusionada
  después del UPDATE.
- `nextValue` **no es idempotente**: cada llamada consume un número. Un
  reintento a ciegas asigna un segundo valor. La idempotencia, si hace falta,
  vive en la capa de aplicación.
- La contensión real está **en la clave de secuencia**, no en el documento:
  dos albaranes concurrentes necesitan dos `IDVENTA` distintos. Es lo que
  justifica el `+1` atómico frente a leer-modificar-escribir.
