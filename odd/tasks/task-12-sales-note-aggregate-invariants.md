---
id: task-12-sales-note-aggregate-invariants
module: sales
title: "TASK-12: encapsular las invariantes del agregado SalesNote — el albarán sin líneas se rechaza en el dominio"
status: closed
updated: 2026-11-09
rf: RF-7
---

# Tracking: TASK-12 — las invariantes del agregado `SalesNote`

> **Scope:** `sales/.../domain/entities/SalesNote.java`, `sales/.../application/dto/SalesNoteDto.java`,
> `sales/.../infrastructure/erp/wingest/gateway/WingestSalesNoteGateway.java` y los tests afectados.
> **Reference:** auditoría SOLID & DRY (Lote 3, TASK-12), DDD / SRP, ADR-007 (los dos caminos de
> construcción), ADR-050 (el contrato de error HTTP), `vo-construction` §3 (los agregados siguen la
> misma forma que los VOs), `purchase/` como estándar DDD de referencia.
> **Out of scope:** la identidad del agregado (`exercise()`/`number()`, `equals`/`hashCode`) — eso es
> TASK-13, documento aparte.

## Objective

Que el agregado `SalesNote` sea el dueño de sus invariantes de negocio y que el caso de uso
`SyncSalesNoteUseCase` sea un orquestador puro.

## Problem

### 1. El hallazgo de la auditoría era en parte caduco

La auditoría describía un agregado anémico cuyas validaciones residían en
`SyncSalesNoteUseCase`. La inspección del código mostró otra cosa:

| Invariante | Dónde vive realmente (antes de esta tarea) |
|---|---|
| Jerarquía de líneas A1–A9 (packs, ampliaciones, padre) | `SalesNote.requireLineHierarchy` — **ya en el agregado** |
| Coherencia de divisa (cabecera, líneas, retenciones) | `SalesNote.requireTotalsCurrency` / `requireLineCurrencies` — **ya en el agregado** |
| Coherencia de retenciones (totales ↔ configuración fiscal) | `SalesNote.requireWithholdingCoherence` — **ya en el agregado** |
| Importes declarados ↔ suma de las líneas | `SalesNote.requireTotalsCoherence` — **ya en el agregado** |
| Cabecera de pack con total distinto de cero | `SalesNote.requirePackHeaderTotals` — **ya en el agregado** |
| Reglas de trazabilidad (series ↔ lotes, cantidad) | `SalesNoteLine.create` — **ya en la línea** |

Y `SyncSalesNoteUseCase` **no** contenía validación de negocio: sus tres guardas son
guardas de **existencia de referencia contra el ERP externo** (cliente → ADR-031, forma de
pago → ADR-032, producto → ADR-033), que por construcción pertenecen a la capa de
aplicación, no al agregado. **Moverlas al dominio habría sido un error**: el agregado no
puede preguntar al ERP externo por la existencia de otro agregado.

**Conclusión:** no había validaciones que trasladar. El trabajo real era cerrar el único
hueco que la auditoría sí acertaba.

### 2. El hueco real: un albarán sin líneas se aceptaba

`purchase` —el estándar DDD de referencia del repositorio— rechaza en su fábrica validada un
albarán sin líneas:

```java
// purchase/.../domain/model/PurchaseNote.java:47-49
if (lines == null || lines.isEmpty()) {
    throw new IllegalArgumentException("a purchase note must have at least one line");
}
```

`sales` no tenía equivalente. `SalesNote.create(...)` convertía una lista de líneas `null` o
vacía en `List.of()` y aceptaba el albarán. El propio DTO lo anunciaba como lícito
(*"Líneas del albarán (puede estar vacía)"*), y el gateway escribía la cabecera en Wingest
sin ninguna fila en `albfacli`.

Un albarán sin contenido comercial no es un documento: es una fila de cabecera huérfana.

## Solution

### 1. La invariante vive en la fábrica validada del agregado

Un único helper privado en `SalesNote`:

```java
// A sales note without lines carries no commercial content, so the write path rejects it.
// The bypass constructor keeps tolerating an empty line list, because the rehydration path
// builds the header before its lines are loaded.
private static void requireAtLeastOneLine(List<SalesNoteLine> lines) {
    if (lines.isEmpty()) {
        throw new InvalidSalesNoteValueException("lines", "0", "must contain at least one line");
    }
}
```

- Vive **sólo** en `create(...)`. El constructor canónico de bypass (ADR-007 §3.1) **no**
  la aplica: la rehidratación construye la cabecera antes de que sus líneas estén cargadas,
  y una nota heredada sin líneas debe seguir siendo legible.
- **No** se duplica en el DTO (nada de `@NotEmpty`), ni en el mapper, ni en el caso de uso
  (skill `vo-construction` §2: la invariante es de la VO/agregado, no del contrato ni del
  traductor).
- Reutiliza la familia de excepciones que el agregado ya usaba para el resto de sus
  invariantes: `InvalidSalesNoteValueException`, que hereda de `MalformedPayloadException`
  → **400 `validation`** (ADR-050).

### 2. El contrato HTTP se alinea

`SalesNoteDto.lines` pasa de *"puede estar vacía"* a *"obligatorio: al menos una línea; un
albarán sin líneas se rechaza"*. Sin anotación de bean validation: la regla es una
invariante de negocio, no una restricción de forma del payload.

### 3. Limpieza DRY en el adaptador

Con la invariante en pie, dos ramas defensivas del gateway eran código muerto:

```java
// antes
List<Integer> lineIds = note.lines().isEmpty() ? List.of() : reserveLineIds(note.lines().size());
...
if (!lines.isEmpty()) { lineRepository.saveAll(lines); }

// después
List<Integer> lineIds = reserveLineIds(note.lines().size());
...
lineRepository.saveAll(lines);
```

El camino de **reconciliación** (`reconcileLines`) **no** se tocó: su guarda `added.isEmpty()`
es sobre las líneas *añadidas* por el albarán, no sobre el número de líneas del albarán, y
sigue siendo alcanzable. Tampoco se tocó la guarda de `delete(...)`, porque una nota
heredada en Wingest puede legítimamente no tener líneas.

## Verification

### RED (antes de la implementación)

```
SalesNoteDtoMapperTest.toDomain_rejects_a_note_without_lines          — Expecting code to raise a throwable.
SalesNoteLinesIntegrityTest.a_note_without_lines_is_rejected          — expected: "lines" but was: "taxableBase"
SalesNoteLinesIntegrityTest.a_note_with_a_null_line_list_is_rejected — expected: "lines" but was: "taxableBase"
Tests run: 57, Failures: 3, Errors: 0  → BUILD FAILURE
```

El motivo del fallo previo (`taxableBase`) demuestra que el agregado **no** tenía regla de
líneas: la coherencia de totales fallaba antes, en el VO, sin llegar a la invariante nueva.

### GREEN

```
./mvnw -pl sales test → Tests run: 795, Failures: 0, Errors: 0, Skipped: 0  → BUILD SUCCESS
./mvnw -pl sales verify → unit/slice 795/0/0 + IT 43/0/0 (SQL Server real)    → BUILD SUCCESS
```

### Regresión en el reactor completo

```
./mvnw test (9 módulos) → BUILD SUCCESS, 0 fallos, 0 errores
```

## Collateral: fixtures compartidos

La invariante se aplica en el camino DTO → dominio, que es también el camino de los tests
de `SyncSalesNoteUseCase`, `AuditSalesNoteUseCase`, `AuditSalesNoteBatchUseCase` y
`SalesNoteAuditor`. Cuatro clases fallaron (44 errores) porque cuatro fixtures compartidos
construían un DTO **sin líneas**:

| Fixture | Corrección |
|---|---|
| `SalesNoteDtoMother.aNoteDto(...)`, `.aNoteDtoWithoutPaymentMethod(...)`, `.aNoteDtoWithPaymentMethod(...)` | una línea coherente (base 100.00 / cuota 21.00 / total 121.00, una línea STANDARD de 100.00) |
| `AuditSalesNoteBatchUseCaseTest.noteDto(int)` | la misma línea coherente |

Al reparar los fixtures, **ninguna expectativa de auditoría hubo que reescribir**: las dos
caras de la comparación de auditoría salen del `ErpSalesNoteAuditGateway` simulado, así que
el conjunto de discrepancias no depende de las líneas del DTO. Se comprobó expectativa por
expectativa antes de tocar nada.

De paso se eliminó la triplicación del literal de totales en `SalesNoteDtoMother` (helper
`totalsWithOneLine()`).

## Notes

- **Consecuencia para Datom:** un albarán sin líneas, que el bridge aceptaba, ahora se rechaza
  con **400 `validation`**. Es un cambio de contrato observable; queda documentado en ADR-053.
- **La auditoría hereda la invariante.** `AuditSalesNoteUseCase` y `AuditSalesNoteBatchUseCase`
  construyen el lado esperado con el mismo mapper validado (ADR-045), así que un albarán sin
  líneas se rechaza también en la auditoría. Se descartó deliberadamente un camino de mapeo
  *relaxado* para la auditoría: abriría un segundo camino de construcción del mismo agregado y
  permitiría auditar documentos que el dominio considera inválidos. **Un agregado, una
  invariante, un contrato.**
- `SalesNoteTest` no necesitó cambios: las reglas de agregado sobre líneas viven en
  `SalesNoteLinesIntegrityTest`, que es su casa natural.

## Files

| Fichero | Cambio |
|---|---|
| `sales/.../domain/entities/SalesNote.java` | invariante `requireAtLeastOneLine` en la fábrica validada |
| `sales/.../application/dto/SalesNoteDto.java` | descripción de Swagger del campo `lines` |
| `sales/.../infrastructure/erp/wingest/gateway/WingestSalesNoteGateway.java` | dos ramas muertas retiradas |
| `sales/.../domain/entities/SalesNoteLinesIntegrityTest.java` | 3 tests nuevos (rechazo sin líneas, rechazo con lista nula, bypass que las tolera) |
| `sales/.../application/mapper/SalesNoteDtoMapperTest.java` | 1 test nuevo + 1 reescrito |
| `sales/.../application/usecase/SalesNoteDtoMother.java` | fixtures coherentes + helper `totalsWithOneLine()` |
| `sales/.../application/usecase/AuditSalesNoteBatchUseCaseTest.java` | fixture coherente |

## Related

- `odd/tasks/task-13-sales-note-identity-and-line-invariants.md` — TASK-13 (identidad).
- `docs/architecture/adr/ADR-053-identidad-albaran-venta-vo-y-invariantes-del-agregado.md` — ADR-053.
