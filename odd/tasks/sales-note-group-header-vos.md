---
id: sales-note-group-header-vos
module: sales
title: "Agrupar la cabecera de SalesNote en VOs cohesivos (DocumentDates, References, DocumentNotes)"
status: closed
updated: 2026-10-27
rf: RF-7
---

# Feature: sales-note-group-header-vos

## Título

Reducir lafanura de la cabecera del albarán de venta: los 16 parámetros de
`SalesNote.create(...)` se comprimen a **12** agrupando los campos relacionados en tres
value objects cohesivos: `DocumentDates`, `References` y `DocumentNotes`.

## Contexto

`odd/tasks/sales-note-header-draft.md` modeló la cabecera `SalesNote` con 16 campos
planos. La firma resultante es inmanejable: 16 argumentos en el constructor canónico y
otros 16 en `create(...)`, de los cuales sólo 6 son obligatorios. El propio documento
deja anotado como follow-up el agrupado.

Tres grupos son evidentes por cohesión:

| Grupo | Campos que agrupa | Regla |
| --- | --- | --- |
| Fechas del documento | `issueDate`, `deliveryDate`, `orderDate` | `orderDate` obligatoria; las otras dos opcionales |
| Referencias | `orderReference`, `customerOrderReference`, `webOrderReference` | las tres opcionales |
| Notas | `publicNotes`, `internalNotes` | ambas opcionales |

### Regla de operación

El versionado lo gestiona el owner por terminal. Este feature **no ejecuta comandos
Git**.

## Decisiones de diseño

- **ADR-007 (dos caminos) en los tres VOs nuevos**: constructor canónico público con
  cuerpo vacío (bypass, hidratación desde ERP) y factoría `create(...)` validada.
- **`DocumentDates` usa el VO `Date` de `shared`, no `LocalDate` en crudo.** En el
  codebase el dominio **nunca** usa tipos JDK de fecha: `Customer` y `Provider`
  tipan sus fechas con `RegistrationDate` y `DateTime` de
  `shared/domain/valueobjects/temporal/`. Introducir `LocalDate` en bruto en un VO de
  dominio sería el único punto del repositorio donde un campo de dominio es un tipo
  JDK sin envoltura, y perdería `Date.formatted()` (formato `dd-MM-uuuu` que consume el
  ERP). El VO `Date` **envuelve** un `LocalDate`: la información es la misma, la
  invariante del repositorio se mantiene. *Si el owner prefiere `LocalDate` en crudo,
  el cambio es local a `DocumentDates` y a sus dos call sites de test.*
- **`References` crece de 2 a 3 referencias.** El boceto previo tenía
  `orderReference` y `externalReference`; la especificación de este feature las
  renombra y separa: `orderReference` (orden de Datom), `customerOrderReference` (orden
  del cliente) y `webOrderReference` (pedido web). Es un cambio semántico, no una
  simple reorganización: `externalReference` desaparece.
- **`empty()` es un valor de negocio, no un alias del bypass.** Devuelve el
  composite "sin referencias" / "sin notas". No es un `fromStorage`/`rehydrate`/
  `unsafe`, que ADR-007 prohíbe: no oculta la ruta de hidratación, expresa un estado
  del dominio. Se devuelve una constante inmutable (los records son inmutables).
- **Los tres composites son obligatorios en `SalesNote.create(...)`.** Por eso existen
  las factorías `empty()`: el agregado nunca expone un `null` donde el lector tendría
  que decidir si "no hay" o "no se sabe". `dates`, `references` y `notes` son
  obligatorios; `paymentMethod`, `billingType`, `shippingDetails` y `currency` siguen
  siendo opcionales.
- **La clave de negocio no cambia**: `exercise` + `series` + `number`. Los tres VOs
  nuevos son parte del *estado* del albarán, no de su identidad.

## Fuera de alcance

- Reglas de orden entre fechas (p. ej. `issueDate` anterior a `orderDate`): no hay
  evidencia de negocio para affirmarlas. Queda como follow-up.
- Líneas del albarán (`SalesNoteLine`).
- DTO, mapper, caso de uso, entidad JPA, adaptador ERP.
- Comandos Git.

## Checklist de tareas

- [x] **T1** — Feature document `odd/tasks/sales-note-group-header-vos.md` creado.
- [x] **T2** — `note/domain/valueobjects/DocumentDates.java`.
- [x] **T3** — `note/domain/valueobjects/References.java` (con `empty()`).
- [x] **T4** — `note/domain/valueobjects/DocumentNotes.java` (con `empty()`).
- [x] **T5** — Refactor de `note/domain/entities/SalesNote.java`: 16 → 12 campos.
- [x] **T6** — Tests nuevos: `DocumentDatesTest`, `ReferencesTest`, `DocumentNotesTest`.
- [x] **T7** — Adaptar `SalesNoteTest` a la nueva firma y a los nuevos composites
      obligatorios.
- [x] **T8** — Verificación: `./mvnw -pl sales test`.
- [x] **T9** — Índice ODD (`odd/README.md`): fila en la sección `sales`.
- [x] **T10** — Cerrar el documento: `status: closed` y checklist completo.

## Criterios de aceptación

- `./mvnw -pl sales test` → BUILD SUCCESS, 0 fallos, 0 errores.
- `SalesNote` tiene exactamente 12 campos y `create(...)` tiene 12 parámetros.
- Los tres VOs nuevos tienen constructor canónico con cuerpo vacío y factoría
  `create(...)` validada.
- `DocumentDates.create(...)` rechaza un `orderDate` nulo.
- `References.empty()` y `DocumentNotes.empty()` devuelven instances sin ninguna
  referencia / nota.
- `SalesNote.create(...)` rechaza `dates`, `references` y `notes` nulos.
- `grep -rn "org.springframework\|jakarta.persistence" sales/src/main/java` → vacío.
- `grep -rn "Lombok\|@Data\|@Builder" sales/src` → vacío.
- El guard `sales_subdomains_do_not_reference_each_other` sigue en verde.

## TDD mode

**Aplicable — TDD estricto.** Hay invariantes verificables: `orderDate` obligatorio
dentro de `DocumentDates`, composites obligatorios en la cabecera, y el comportamiento
de `empty()`. Runner: `./mvnw -pl sales test` (JUnit 5 + AssertJ). Sin mocks: el
dominio es Java puro.

## Estado

**CLOSED** — T2..T10 completados. Verificación en verde.

## Verificación

Ciclo único de verificación (el owner pidió verificación directa con Maven, sin
iteración recursiva):

```
./mvnw -pl sales test   → Tests run: 88, Failures: 0, Errors: 0, Skipped: 0
                          BUILD SUCCESS
```

Desglose: `SalesNoteTest` 12, `DocumentDatesTest` 4, `ReferencesTest` 4,
`DocumentNotesTest` 3 VOs nuevos con 4 test cada uno, `DocumentNotesTest` 4, y el guard
`ApplicationLayerDependencyTest` 6 (preexistente, sigue en verde). El total sube de 74
a 88 tests respecto al boceto previo.

Comprobaciones de aceptación:

```
grep -c "private final" .../note/domain/entities/SalesNote.java   → 12
grep -rn "org.springframework\|jakarta.persistence" sales/src/main/java → vacío
grep -rn "Lombok\|@Data\|@Builder" sales/src                        → vacío
grep -rn "LocalDate" sales/src/main/java                            → vacío
```

## Desviaciones respecto al contrato

1. **Orden de los parámetros de `create(...)`.** Se sigue el orden de los campos
   (idéntico al constructor canónico), que es la enumeración explícita del
   contrato. La lista de campos obligatorios en prosa estaba redactada en otro orden;
   el conjunto de obligatorios y los nombres de campo son los especificados. Si se
   prefiere el orden "obligatorios primero", es un reordenamiento de una línea.
2. `DocumentDates.create` lanza `InvalidSalesNoteException("dates.orderDate")`: el
   nombre de campo es el especificado, y el mensaje contiene `orderDate`.

## Follow-ups

1. **`DocumentDates` no tiene reglas de orden entre fechas.** No hay evidencia de
   negocio para afirmar, por ejemplo, que `issueDate` no puede ser anterior a
   `orderDate`. Si el ERP la aporta, la regla pertenece a `DocumentDates.create(...)`.
2. **`externalReference` desaparece y `References` pasa a 3 campos.** Es un cambio
   semántico, no una reorganización: `orderReference` (orden de Datom),
   `customerOrderReference` (orden del cliente) y `webOrderReference` (pedido web).
   Conviene confirmar el mapeo contra el ERP antes de construir el mapper.
3. **Hidratación de los composites.** El futuro mapper Entity → Domain tendrá que
   hidratar los tres composites por el constructor canónico (bypass), nunca por
   `create(...)` (ADR-007 §3).
4. **La firma de `create(...)` sigue siendo larga (12).** Con las líneas del albarán
   (`SalesNoteLine`) el agregado crecerá; el siguiente natural es un `SalesNoteLines`
   o un `SalesNoteContent` que agrupe líneas y totales, si el volumen lo justifica.

## Próximo paso

Modelar `SalesNoteLine` (importes, IVA por línea, descuento) como siguiente incremento
del agregado `SalesNote`, y el contrato real de `ErpSalesNoteGateway` para RF-7.

## Ficheros relevantes

- `sales/src/main/java/com/digalco/erp/sales/note/domain/entities/SalesNote.java` —
  cabecera del albarán (12 campos tras el refactor).
- `sales/src/main/java/com/digalco/erp/sales/note/domain/valueobjects/` — VOs del
  subdominio `note`.
- `sales/src/test/java/com/digalco/erp/sales/note/domain/` — suite unitaria del
  subdominio.
- `odd/tasks/sales-note-header-draft.md` — boceto previo (cerrado).
