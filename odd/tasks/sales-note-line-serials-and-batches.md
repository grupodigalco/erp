---
id: sales-note-line-serials-and-batches
module: sales
title: "Trazabilidad en la línea de nota de venta: números de serie y asignaciones de lote"
status: closed
updated: 2026-10-29
rf: RF-7
---

# Feature: sales-note-line-serials-and-batches

## Objective

Incorporar soporte de trazabilidad en la línea de nota de venta: números de
serie (`SerialNumber`) por unidad y asignaciones de lote (`LineBatchAllocation`)
por línea, con sus invariantes de dominio respetadas en la factoría validada
`SalesNoteLine.create(...)`.

## Problem

`SalesNoteLine` sólo modela cantidad y precio. Una línea que necesita
trazabilidad unitaria (números de serie) o trazabilidad por lote (asignaciones
de lote) no tiene dónde declararla: la información se pierde en el puente o se
mezcla en la descripción de la línea (texto libre, sin invariantes).

Sin invariantes, un producto traza o no traza y no hay forma de expresar:

- que una línea **no** lleva seriales **y** lotes a la vez (exclusión mutua);
- que una línea con cantidad N exige exactamente N seriales;
- que la suma de las cantidades asignadas a lotes debe cuadrar exactamente con
  la cantidad de la línea (mismo signo, mismo valor);
- que sólo `STANDALONE` y `PACK_COMPONENT` son roles trazables.

## Scope

### In scope

- `sales/.../note/domain/valueobjects/SerialNumber.java` (nuevo) — VO `String value`;
  `create(...)` rechaza nulo, vacío y cualquier espacio en blanco.
- `sales/.../note/domain/valueobjects/BatchNumber.java` (nuevo) — VO `String value`;
  `create(...)` rechaza nulo, vacío y cualquier espacio en blanco.
- `sales/.../note/domain/valueobjects/LineBatchAllocation.java` (nuevo) — VO
  `(BatchNumber batchNumber, Quantity quantity)`; constructor canónico con cuerpo
  vacío (ADR-007); `create(...)` rechaza nulos y cantidad cero.
- `sales/.../note/domain/entities/SalesNoteLine.java` — colecciones inmutables
  `serialNumbers` y `batches`, invariantes de trazabilidad en `create(...)`,
  métodos delegados `hasSerialNumbers()`, `hasBatches()`, `isTracked()`.
- Call sites de creación de `SalesNoteLine` en el módulo `sales` (tests y
  factorías auxiliares) — adapted a la nueva firma.
- Tests unitarios: `SerialNumberTest`, `BatchNumberTest`,
  `LineBatchAllocationTest` y suite de trazabilidad de `SalesNoteLine`.

### Out of scope (explícito)

- **No** se toca la persistencia: ni entidad JPA, ni columnas, ni DDL, ni mapper
  `Entity → Domain` de la nota de venta.
- **No** se toca el contrato HTTP: ni DTO, ni controller, ni anotaciones
  Swagger. La trazabilidad entra por el dominio; su proyección REST es otro
  cambio.
- **No** se toca el agregado `SalesNote` ni sus reglas de coherencia de totales.
- **No** se modification el `shared/` (estos VOs son de un solo módulo de negocio).
- **No** se ejecuta Git bajo ninguna circunstancia (gestión externa por terminal).

## Constraints

- ADR-007: toda VO expone dos caminos — constructor canónico con **cuerpo vacío**
  (bypass de persistencia) y factoría estática `create(...)` estrictamente
  validada.
- ADR-024: identificadores, comentarios y nombres de test en **inglés**. El
  español sólo se permite en mensajes de cara al usuario final, y aquí no hay
  API expuesta.
- Sin Lombok. Sin Javadoc. Sin imports de Spring / JPA en `domain/`.
- Los errores de invariante usan `InvalidSalesNoteException` (campo nulo) e
  `InvalidSalesNoteValueException` (valor inválido), ya existentes en el módulo.
- No se permite elipsis: cada invariante vive en el dominio, no en el test ni
  en el use case.

## Tasks

- [x] T1 — `SerialNumber` VO con invariantes de valor no vacío y sin espacios.
- [x] T2 — `BatchNumber` VO con invariantes de valor no vacío y sin espacios.
- [x] T3 — `LineBatchAllocation` VO (bypass + `create(...)` validado).
- [x] T4 — `SalesNoteLine`: colecciones inmutables, invariantes de trazabilidad
      y métodos delegados.
- [x] T5 — Adaptación de los call sites de creación de `SalesNoteLine` en `sales`.
- [x] T6 — Tests de las tres VOs nuevas.
- [x] T7 — Suite de trazabilidad de `SalesNoteLine` (casos válidos y rechazos).
- [x] T8 — Verificación `./mvnw -pl sales test` en verde.

## Acceptance criteria

- [x] `SerialNumber.create(...)` rechaza `null`, `""` y cualquier valor con
      espacio en blanco (al principio, en medio o al final).
- [x] `BatchNumber.create(...)` rechaza `null`, `""` y cualquier valor con
      espacio en blanco (al principio, en medio o al final).
- [x] `LineBatchAllocation.create(...)` rechaza `batchNumber` nulo, `quantity`
      nula y `quantity` cero.
- [x] `SalesNoteLine.create(...)` normaliza listas nulas a `List.of()` y protege
      las no vacías con `List.copyOf(...)`.
- [x] Una línea no puede tener seriales y lotes simultáneamente.
- [x] `PACK_HEADER`, `WORKSHOP_EXTENSION` y `WARRANTY_EXTENSION` no pueden
      llevar seriales ni lotes.
- [x] Sin seriales duplicados; `serialNumbers.size() == abs(quantity)`.
- [x] Sin lotes duplicados; la suma algebraica de las cantidades de lote es
      exactamente igual a la cantidad de la línea (mismo signo).
- [x] `hasSerialNumbers()`, `hasBatches()` e `isTracked()` reflejan el estado
      real de la línea.
- [x] `./mvnw -pl sales test` compila y pasa al 100 %.

## Progress

- **T1 → T3** — `SerialNumber`, `BatchNumber` y `LineBatchAllocation`
  creados con la doble vía de ADR-007 (constructor canónico con cuerpo vacío +
  factoría `create(...)` validada). RED observado: 24 tests en rojo tras
  retirar temporalmente la validación de las tres VOs.
- **T4** — `SalesNoteLine` gana las colecciones inmutables `serialNumbers` y
  `batches` (normalizadas a `List.of()` y copiadas con `List.copyOf(...)` en
  el constructor canónico) y las invariantes de trazabilidad en `create(...)`:
  exclusión mutua, restricción de rol (`STANDALONE` / `PACK_COMPONENT`),
  unicidad de seriales, `serialNumbers.size() == abs(quantity)` (con
  `intValueExact()` protegido frente a `ArithmeticException`), unicidad de
  lotes y suma algebraica exacta de las cantidades de lote.
- **T5** — Call sites adaptados (todos en `sales/src/test`): no hay call site
  de `SalesNoteLine.create(...)` ni de `new SalesNoteLine(...)` en
  `sales/src/main` fuera de la propia clase.
- **T6 / T7** — 7 tests de `SerialNumber`, 7 de `BatchNumber`, 4 de
  `LineBatchAllocation` y 14 de trazabilidad de `SalesNoteLine`
  (`SalesNoteLineTraceabilityTest`), un test por comportamiento.
- **T8** — GREEN: `./mvnw -pl sales test` → **Tests run: 270, Failures: 0,
  Errors: 0, Skipped: 0 — BUILD SUCCESS**. La suite de trazabilidad se
  completó con los seis rechazos por rol (seriales y lotes para
  `PACK_HEADER`, `WORKSHOP_EXTENSION` y `WARRANTY_EXTENSION`); el test de
  arquitectura `ApplicationLayerDependencyTest` sigue en verde.

## Next step

Trazabilidad implementada en el dominio. Pendiente (cambio aparte, fuera de
este documento): proyección REST de la trazabilidad (DTO + controller +
Swagger) y persistencia de las colecciones en la nota de venta.
