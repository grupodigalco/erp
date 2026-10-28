---
id: sales-note-rename-observations
module: sales
title: "Renombrar el concepto de notas/textos de SalesNote a Observaciones (ObservationText, DocumentObservations)"
status: closed
updated: 2026-10-28
rf: RF-7
---

# Feature: sales-note-rename-observations

## Título

Eliminar la colisión semántica del término "Note" en el subdominio `sales/note`:
`SalesNote` (agregado), `NoteNumber` (identificador) y `NoteText` / `DocumentNotes`
(texto de observaciones) comparten el mismo lexema. El concepto de **comentarios y
textos** pasa a llamarse **Observaciones**: `ObservationText` y `DocumentObservations`.

## Contexto

En `sales/src/main/java/com/digalco/erp/sales/note/domain/` el término "Note" designa
tres cosas distintas:

| Uso actual | Significado | Renombrado a |
| --- | --- | --- |
| `SalesNote` | el agregado (albarán de venta) | sin cambio |
| `NoteNumber`, `NoteReference` | identificadores del documento | sin cambio |
| `NoteText` | texto de observación | `ObservationText` |
| `DocumentNotes` | agrupación de observaciones del documento | `DocumentObservations` |

Un lector que encuentra `DocumentNotes` dentro de `sales.note.domain` lee "notas del
documento" y no sabe si son identificadores o textos libres. El término "observación"
(visible al cliente / imprimible, frente a uso operativo interno) describe el
contenido real del valor y elimina la ambigüedad.

### Regla de operación

El versionado lo gestiona el owner por terminal. Este feature **no ejecuta comandos
Git**.

## Decisiones de diseño

- **Renombrado puro, sin cambio de comportamiento.** `NoteText` → `ObservationText` y
  `DocumentNotes` → `DocumentObservations` conservan invariante, rutas de construcción
  y forma. Es un cambio de vocabulario del dominio, no de contrato.
- **ADR-007 (dos caminos) intacto.** `ObservationText` mantiene el constructor canónico
  público con cuerpo vacío (bypass) y la factoría `create(...)` validada.
  `DocumentObservations` mantiene el constructor canónico vacío, `create(...)` y
  `empty()`.
- **Los componentes del composite también se renombran.** `publicNotes` /
  `internalNotes` → `publicObservations` / `internalObservations`. Renombrar sólo el
  tipo dejaría el lexema "note" dentro del composite, que es justo lo que se quiere
  eliminar.
- **El campo del agregado pasa de `notes` a `observations`.** `SalesNote.notes()` →
  `SalesNote.observations()`. El nombre de campo en el error de nullness sigue la
  convención del dominio inglés (`observations`).
- **El nombre de campo del error de `ObservationText.create(...)` pasa de `note` a
  `observation`**, para que el mensaje de dominio no vuelva a introducir el lexema
  ambiguo.
- **`SalesNote` conserva 12 campos y 12 parámetros** en `create(...)`: el cambio es de
  nombre, no de forma. La clave de negocio (`exercise` + `series` + `number`) no se toca.

## Fuera de alcance

- Renombrar `SalesNote`, `NoteNumber`, `NoteReference` o el paquete `sales.note`: el
  agregado y sus identificadores son "nota de venta" en el sentido del ERP, no
  "observación". La ambigüedad está en el subconjunto de textos, no en el agregado.
- DTO, mapper, caso de uso, entidad JPA, adaptador ERP: no existen todavía para
  `SalesNote` (sólo `ErpSalesNoteGateway` está declarado).
- Comandos Git.

## Checklist de tareas

- [x] **T1** — Feature document `odd/tasks/sales-note-rename-observations.md` creado.
- [x] **T2** — `note/domain/valueobjects/ObservationText.java` creado; `NoteText.java`
      eliminado.
- [x] **T3** — `note/domain/valueobjects/DocumentObservations.java` creado (componentes
      `publicObservations` / `internalObservations`, `create(...)`, `empty()`);
      `DocumentNotes.java` eliminado.
- [x] **T4** — Refactor de `note/domain/entities/SalesNote.java`: `DocumentNotes notes`
      → `DocumentObservations observations`, getter `observations()`.
- [x] **T5** — `ObservationTextTest` (adaptado de `NoteTextTest`).
- [x] **T6** — `DocumentObservationsTest` (adaptado de `DocumentNotesTest`).
- [x] **T7** — `SalesNoteTest` adaptado a los nuevos tipos y al getter `observations()`.
- [x] **T8** — Verificación: `./mvnw -pl sales test`.
- [x] **T9** — Índice ODD (`odd/README.md`): fila en la sección `sales`.
- [x] **T10** — Cerrar el documento: `status: closed` y checklist completo.

## Criterios de aceptación

- `./mvnw -pl sales test` → BUILD SUCCESS, 0 fallos, 0 errores.
- No existe ningún `NoteText.java` ni `DocumentNotes.java` en `sales/src`.
- `grep -rn "NoteText\|DocumentNotes" sales/src` → vacío.
- `ObservationText` y `DocumentObservations` conservan constructor canónico vacío,
  `create(...)` y (en el segundo) `empty()`.
- `SalesNote.observations()` devuelve el composite renombrado; `SalesNote.create(...)`
  rechaza un composite nulo con el nombre de campo `observations`.
- `grep -rn "org.springframework\|jakarta.persistence" sales/src/main/java` → vacío.
- `grep -rn "Lombok\|@Data\|@Builder" sales/src` → vacío.

## TDD mode

**No aplicable como desarrollo — aplicable como verificación.** El cambio es un
renombrado puro: no introduce comportamiento nuevo, no hay invariante nuevo que
pueda fallar en RED. Los tests existentes se adaptan de forma mecánica (mismos
comportamientos observados, nuevos nombres). Runner: `./mvnw -pl sales test`
(JUnit 5 + AssertJ). Sin mocks: el dominio es Java puro.

## Estado

**CLOSED** — T2..T10 completados. Verificación en verde.

## Verificación

Ciclo único de verificación (el owner pidió verificación directa con Maven, sin
iteración recursiva):

```
./mvnw -pl sales test   → Tests run: 123, Failures: 0, Errors: 0, Skipped: 0
                          BUILD SUCCESS
```

Comprobaciones de aceptación:

```
grep -rn "NoteText\|DocumentNotes" sales/src   → vacío
grep -rn "org.springframework\|jakarta.persistence" sales/src/main/java → vacío
grep -rn "Lombok\|@Data\|@Builder" sales/src → vacío
```

## Follow-ups

1. **El mismo lexema "Note" sigue en `SalesNote`, `NoteNumber` y `NoteReference`.**
   Es intencional: en el ERP una "nota de venta" es la factura, y sus identificadores
   son números de nota. Si el ERP renombra el documento, habría que revisar la
   terminología completa del subdominio en un feature aparte.
2. **El mapper Entity → Domain it'll have to hydrate `DocumentObservations` via the
   canonical constructor** (bypass), never via `create(...)` (ADR-007 §3). Pendiente de
   existir.
3. **Los documentos históricos ODD siguen nombrando los tipos antiguos.**
   `odd/tasks/sales-note-group-header-vos.md` y `odd/tasks/sales-note-header-draft.md`
   hablan de `DocumentNotes` / `NoteText`. No se reescriben: son registro histórico de
   lo que se hizo en su momento. Si el índice ODD se regenera desde el frontmatter,
   la fila de `sales-note-group-header-vos` seguirá citando `DocumentNotes` — es
   correcto como descripción de aquel feature.

## Ficheros relevantes

- `sales/src/main/java/com/digalco/erp/sales/note/domain/valueobjects/` — VOs del
  subdominio `note`.
- `sales/src/main/java/com/digalco/erp/sales/note/domain/entities/SalesNote.java` —
  cabecera del albarán.
- `sales/src/test/java/com/digalco/erp/sales/note/domain/` — suite unitaria del
  subdominio.
- `odd/tasks/sales-note-group-header-vos.md` — feature previo que creó
  `DocumentNotes` (cerrado).
