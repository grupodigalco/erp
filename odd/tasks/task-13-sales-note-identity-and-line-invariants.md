---
id: task-13-sales-note-identity-and-line-invariants
module: sales
title: "TASK-13: consolidar la identidad del agregado SalesNote en un VO tipado (SalesNoteId) y fijar la inmutabilidad de sus líneas"
status: closed
updated: 2026-11-09
rf: RF-7
---

# Tracking: TASK-13 — la identidad del agregado `SalesNote` y la inmutabilidad de sus líneas

> **Scope:** `sales/.../domain/valueobjects/SalesNoteId.java` (nuevo), `sales/.../domain/entities/SalesNote.java`,
> los puertos `ErpSalesNoteGateway` / `ErpSalesNoteAuditGateway`, los casos de uso y la excepción que
>identifican el albarán, los adaptadores Wingest y sus mappers, y los tests afectados.
> **Reference:** auditoría SOLID & DRY (Lote 3, TASK-13), DDD / Clean Model, ADR-007 (los dos caminos de
> construcción), ADR-038 (la identidad en la excepción de "ya facturado"), ADR-039 (la identidad
> `(exercise, number)`), `vo-construction` §1 y §5, y `purchase/` como estándar de referencia.
> **Out of scope:** las invariantes de negocio del agregado (eso es TASK-12).

## Objective

Que la identidad del albarán de venta sea **un objeto tipado** —no un par implícito— y que el
acceso a ella sea **homogéneo** en toda la base de código, igual que en `purchase`.

## Problem

### 1. `sales` y `purchase` modelaban la identidad de forma distinta

| | `purchase` (referencia) | `sales` (antes) |
|---|---|---|
| Identidad | `private final PurchaseNoteId id;` | `private final Exercise exercise;` + `private final NoteNumber number;` |
| Acceso | **un** accessor `id()` → `note.id().exercise()` / `note.id().number()` | **dos** accessores `note.exercise()` / `note.number()` |
| Puertos | `findNoteStatus(PurchaseNoteId)` | `findNoteStatus(Exercise, NoteNumber)` |
| Excepción | `PurchaseNoteAlreadyInvoicedException` (identidad) | `SalesNoteAlreadyInvoicedException(Exercise, NoteNumber)` |
| `equals`/`hashCode` | se apoyan en `id` | se apoyan en el par con `Objects.equals` |

La identidad del documento —la clave con la que se busca, se borra y se identifica un
albarán— viajaba **descompuesta** por los puertos, los casos de uso y la excepción. Cada capa
podía, y de hecho lo hacía, recomponerla por su cuenta.

### 2. La colección de líneas ya era inmutable, pero el garantía no estaba fijada

`SalesNote.lines` y `SalesNoteLine.serialNumbers` / `batches` ya usaban `List.copyOf(...)`
—copia defensiva, no vista `unmodifiableList`—. La garantía era **real** pero **no estaba
fijada por ningún test**: nadie impedía que una refactorización la degradara a una vista
(mutable a través de la lista de origen) sin que la suite lo notara.

## Solution

### 1. `SalesNoteId`, el VO de identidad

Nuevo VO en `sales/note/domain/valueobjects/SalesNoteId.java`, calcado del patrón de
`PurchaseNoteId`:

```java
public record SalesNoteId(Exercise exercise, NoteNumber number) {

    public SalesNoteId {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static SalesNoteId create(Exercise exercise, NoteNumber number) { ... }
    public static SalesNoteId create(int exerciseValue, int numberValue) { ... }
}
```

- **Constructor canónico vacío** = camino de bypass (ADR-007 §3.1).
- `create(...)` = camino validado: rechaza ejercicio o número nulos.
- Neutro de vendor: no menciona ninguna columna ni familia de proveedor.

### 2. El agregado expone una identidad

`SalesNote` sustituye los dos campos sueltos por **un** campo `private final SalesNoteId id;`
y expone **un** accessor `id()`. Los accessors `exercise()` y `number()` **se eliminan**: no
quedan como delegados de conveniencia. `equals`/`hashCode` se apoyan en `id` con el estilo
tolerante al `null` de `purchase`.

**El conjunto de valores de la identidad no cambia**: sigue siendo `(exercise, number)`, lo
que fijó ADR-039. Cambia su representación: de un par implícito a un objeto.

### 3. Acceso homogéneo a la identidad

| Antes | Ahora |
|---|---|
| `note.exercise()` / `note.number()` | `note.id().exercise()` / `note.id().number()` |
| `findNoteStatus(Exercise, NoteNumber)` | `findNoteStatus(SalesNoteId)` |
| `delete(Exercise, NoteNumber)` | `delete(SalesNoteId)` |
| `findSnapshot(Exercise, NoteNumber)` | `findSnapshot(SalesNoteId)` |
| `DeleteSalesNoteUseCase.execute(Exercise, NoteNumber)` | `execute(SalesNoteId)` |
| `new SalesNoteAlreadyInvoicedException(exercise, number)` | `new SalesNoteAlreadyInvoicedException(id)` |

Los puertos pasan a recibir **la identidad**, no sus componentes: un puerto que recibe la
identidad no puede ser invocado con una clave ajena a ella.

### 4. Los dos caminos se respetan también en la identidad

| Camino | Construcción de la identidad | Por qué |
|---|---|---|
| DTO → dominio (`SalesNoteDtoMapper.toDomain`) | `SalesNoteId.create(...)` — validada | la entrada viene de Datom |
| Entity → dominio (`SalesNoteEntityMapper`) | `new SalesNoteId(...)` — bypass | una fila ya persistida no se revalida (ADR-007 §3.1) |

### 5. La inmutabilidad queda fijada por tests

- **Copia defensiva**: mutar la lista de origen *después* de construir el agregado no altera
  al agregado.
- **Lista inmutable**: `lines()` —y `serialNumbers()` / `batches()` de la línea— rechaza
  cualquier mutación.

Se conserva `List.copyOf(...)` y **no** se sustituye por `Collections.unmodifiableList`: una
vista no es una copia, y con una vista una mutación posterior de la lista de origen seguiría
alterando el agregado.

### 6. `NoteNumber` conserva su nombre

Renombrarlo a `SalesNoteNumber` por simetría con `PurchaseNoteNumber` habría tocado unos
treinta ficheros sin ganancia de comportamiento. La simetría de *nombres* no es un objetivo
arquitectónico; la homogeneidad del *acceso* sí lo es.

## Verification

### RED

```
$ ./mvnw -q -pl sales test-compile
[ERROR] .../SalesNoteIdTest.java:[17,44] cannot find symbol
        symbol:   class SalesNoteId
```

El módulo completo tampoco compilaba contra las nuevas firmas de puerto
(`method findNoteStatus in interface ErpSalesNoteGateway cannot be applied to given types`,
14 ficheros de test): la refactorización no era un no-op.

### GREEN

```
./mvnw -pl sales test    → Tests run: 795, Failures: 0, Errors: 0, Skipped: 0  → BUILD SUCCESS
./mvnw -pl sales verify  → unit/slice 795/0/0 + IT 43/0/0 (SQL Server real)    → BUILD SUCCESS
```

### Triangulación de la identidad

| Eje | Evidencia |
|---|---|
| El VO | `SalesNoteIdTest` — nulo de ejercicio, nulo de número, valores crudos, igualdad / número distinto / ejercicio distinto |
| El agregado | `SalesNoteTest` — misma identidad ⇒ iguales y mismo `hashCode`; número distinto ⇒ distintos; ejercicio distinto ⇒ distintos; **serie distinta ⇒ iguales** (la serie es atributo, no identidad: ADR-039) |
| La rehidratación | `SalesNoteEntityMapperTest` — la identidad construida por bypass desde la fila almacenada |

### Regresión en el reactor completo

```
./mvnw test (9 módulos) → BUILD SUCCESS, 0 fallos, 0 errores
```

## Notes

- **Equivalencia de comportamiento verificada**, no afirmada: ningún código de estado HTTP,
  ningún código de error y ningún texto de mensaje cambió. `SalesNoteAlreadyInvoicedException`
  conserva **un** constructor y **un** mensaje byte a byte (ADR-038), y su test lo comprueba con
  igualdad exacta.
- **Orden de evaluación preservado a propósito.** Java evalúa los argumentos de izquierda a
  derecha: construir la identidad en línea habría intercambiado el orden *ejercicio → serie →
  número* por *ejercicio → número → serie*, y un payload con dos defectos simultáneos habría
  reportado otro campo. El mapper resuelve los tres valores en variables locales para
  conservar el orden original.
- **Nombres de campo en un rechazo.** `SalesNote.create(...)` rechaza ahora una identidad nula
  con `"id"` (antes `"exercise"` / `"number"`). **No es observable por HTTP**: el mapper
  valida antes con `requireInt(...)` / `enumValue(...)`, así que un payload malformado produce
  el mismo 400 y el mismo texto que antes.
- `SalesNoteDto.java` aparece modificado en el diff, pero es el cambio de **TASK-12** (la
  descripción de Swagger del campo `lines`), no de esta tarea.

## Files

### Producción (15)

`SalesNoteId.java` (nuevo), `SalesNote.java`, `SalesNoteDtoMapper.java`,
`ErpSalesNoteGateway.java`, `ErpSalesNoteAuditGateway.java`, `DeleteSalesNoteUseCase.java`,
`SalesNoteAlreadyInvoicedException.java`, `SalesNoteAuditor.java`, `SyncSalesNoteUseCase.java`,
`WingestSalesNoteGateway.java`, `WingestSalesNoteAuditGateway.java`, `SalesNoteEntityMapper.java`,
`SalesNoteIdentificationMapper.java`, `SalesNoteLineIdentificationMapper.java`,
`SalesNoteDeleteController.java`.

### Tests (26)

`SalesNoteIdTest.java` (nuevo), `SalesNoteTest.java`, `SalesNoteLinesIntegrityTest.java`,
`SalesNoteLineTest.java`, `SalesNoteDtoMapperTest.java`,
`AuditSalesNoteBatchUseCaseTest.java`, `AuditSalesNoteUseCaseTest.java`,
`DeleteSalesNoteUseCaseTest.java`, `SalesNoteAlreadyInvoicedExceptionTest.java`,
`SalesNoteAuditorTest.java`, `SalesNoteDtoMother.java`, `SyncSalesNoteUseCaseTest.java`,
`WingestSalesNotePaymentDaysValidatorTest.java`, `SalesNoteMother.java`,
`WingestSalesNoteAuditGatewayIT.java`, `WingestSalesNoteAuditGatewayTest.java`,
`WingestSalesNoteGatewayIT.java`, `WingestSalesNoteGatewayTest.java`,
`LineHierarchyRoundTripTest.java`, `SalesNoteEntityMapperTest.java`,
`SalesNoteLineEntityMapperTest.java`, `SalesNoteCommercialConditionsMapperTest.java`,
`SalesNoteForeignCurrencyMapperTest.java`, `SalesNoteAuditSnapshotMapperTest.java`,
`SalesNoteDeleteControllerTest.java`, `SalesNoteSyncControllerTest.java`.

## Related

- `odd/tasks/task-12-sales-note-aggregate-invariants.md` — TASK-12 (invariantes del agregado).
- `docs/architecture/adr/ADR-053-identidad-albaran-venta-vo-y-invariantes-del-agregado.md` — ADR-053.
