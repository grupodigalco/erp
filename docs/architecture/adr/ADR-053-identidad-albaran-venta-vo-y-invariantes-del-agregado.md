# ADR-053: La identidad del albarán de venta es un VO (`SalesNoteId`) y el agregado protege sus propias invariantes

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-09 |
| **Alcance** | `sales/`: el VO de identidad `sales/note/domain/valueobjects/SalesNoteId.java` (nuevo); el agregado `sales/note/domain/entities/SalesNote.java` (campo de identidad, `equals`/`hashCode`, accessors y la invariante de "al menos una línea"); los puertos `ErpSalesNoteGateway` y `ErpSalesNoteAuditGateway`; los casos de uso `SyncSalesNoteUseCase`, `DeleteSalesNoteUseCase`, `SalesNoteAuditor` y la excepción `SalesNoteAlreadyInvoicedException`; los adaptadores Wingest (`WingestSalesNoteGateway`, `WingestSalesNoteAuditGateway`) y sus mappers (`SalesNoteEntityMapper`, `SalesNoteIdentificationMapper`, `SalesNoteLineIdentificationMapper`); el DTO `SalesNoteDto` (descripción de Swagger del campo `lines`). Sin cambios en el contrato HTTP: los códigos de estado, los códigos de error y los textos de los mensajes de excepción se mantienen idénticos. `shared/`, `customer/`, `provider/`, `catalog/`, `purchase/` y `app/`: sin cambios. |
| **Modifica** | **Modifica** ADR-039 §2.1: la identidad `(exercise, number)` **sigue siendo la misma**, pero deja de ser un par de campos sueltos del agregado y pasa a ser un **VO tipado** (`SalesNoteId`) que es el único campo de identidad y la única vía de acceso a ella. **Modifica** ADR-038: la excepción `SalesNoteAlreadyInvoicedException` sigue nombrando el albarán con su identidad `(exercise, number)` y conservando **un único constructor y un único mensaje**, pero ahora transporta esa identidad como un `SalesNoteId` en lugar de dos parámetros sueltos. **Aplica** ADR-007 §3.1 (los dos caminos de construcción: `create(...)` validado y el constructor canónico de bypass), ADR-012 (el UPSERT decide por clave natural `(CAN, EJEALB, NUMALB)`), ADR-025 (§2: `NUMFAC > 0` es la única señal de facturación), ADR-036 §2.2 (la clave natural sin `SERFAC`), ADR-045 (el lado esperado de la auditoría se construye con los mappers de escritura reales) y ADR-050 (el marcador `MalformedPayloadException` que fija el 400 del contrato de error). |
| **Decisiones relacionadas** | [ADR-007](./ADR-007-two-path-vo-construction.md) (los dos caminos de construcción); [ADR-038](./ADR-038-identidad-albaran-excepcion-albaran-facturado.md) (la identidad en la excepción); [ADR-039](./ADR-039-identidad-agregado-sales-note.md) (la identidad `(exercise, number)`); [ADR-049](./ADR-049-exclusion-del-canal-fisico-del-dominio-del-albaran-de-compra.md) (el canal físico sale del dominio: mismo criterio aplicado aquí a la hora de leer la identidad); |
| **Tracking** | `odd/tasks/task-12-sales-note-aggregate-invariants.md` y `odd/tasks/task-13-sales-note-identity-and-line-invariants.md` (Lote 3 de la auditoría SOLID & DRY, TASK-12 y TASK-13). |

---

## 1. Contexto

### 1.1 El hallazgo de la auditoría y lo que el código realmente dice

El Lote 3 de la auditoría SOLID & DRY (*batch-03-sales-aggregate-invariants*) abrió dos
tareas sobre el agregado `SalesNote`:

| Tarea | Hallazgo literal de la auditoría | Estado real del repositorio |
|---|---|---|
| TASK-12 | "comportamiento anémico"; las validaciones "residen en `SyncSalesNoteUseCase` o están dispersas" | **Parcialmente caduco.** `SalesNote.create(...)` ya era dueño de la jerarquía de líneas (A1–A9), la coherencia de divisas, la coherencia de retenciones, las reglas de pack y la coherencia importes↔líneas. `SyncSalesNoteUseCase` **no** contenía validación de negocio: sus tres guardas son **existencia de referencia contra el ERP externo** (cliente, forma de pago, producto), que por ADR-031/032/033 pertenecen a la capa de aplicación, no al agregado. |
| TASK-13 | la identidad y la vinculación de las líneas "presentan discrepancias con el estándar DDD aplicado en `purchase`" | **Vigente.** `SalesNote` llevaba **dos campos sueltos** (`exercise`, `number`) en lugar de un objeto de identidad, y exponía **dos accessors** (`exercise()`, `number()`) con los que cada capaalcanzaba la identidad a su manera. `purchase` ya tenía el patrón correcto: `PurchaseNoteId` + un único accessor `id()`. |

El punto ciego de la auditoría fue el primero: cuando la observación se escribió, el
agregado ya había enriquecido su fábrica validada. La consecuencia práctica es que
TASK-12 no era un traslado de validaciones, sino el **cierre de un hueco concreto**
que la auditoría sí identificaba bien: **la regla de "al menos una línea"**.

### 1.2 El hueco real: un albarán sin líneas

`purchase` —el módulo hermano, y el estándar DDD que esta tarea toma como
referencia— rechaza en su fábrica validada un albarán sin líneas:

```java
// purchase/.../domain/model/PurchaseNote.java:47-49
if (lines == null || lines.isEmpty()) {
    throw new IllegalArgumentException("a purchase note must have at least one line");
}
```

`sales` no tenía equivalente: `SalesNote.create(...)` convertía una lista de líneas
`null` o vacía en `List.of()` y aceptaba el albarán. El DTO incluso lo **anunciaba**
como lícito: *"Líneas del albarán (puede estar vacía)"*. El resultado era un albarán
sin contenido comercial que el bridge escribía en Wingest como una cabecera sin
filas en `albfacli`.

### 1.3 La divergencia de identidad frente a `purchase`

| | `purchase` (referencia) | `sales` (antes) |
|---|---|---|
| Identidad | `private final PurchaseNoteId id;` | `private final Exercise exercise;` + `private final NoteNumber number;` |
| Acceso | **un** accessor `id()` → `note.id().exercise()` / `note.id().number()` | **dos** accessores `note.exercise()` / `note.number()`, más la variante de par suelto `(Exercise, NoteNumber)` en los puertos |
| `equals`/`hashCode` | se apoyan en `id` | se apoyan en el par con `Objects.equals` |
| Puertos | reciben `PurchaseNoteId` | reciben `(Exercise, NoteNumber)` |

La consecuencia no era cosmética: la identidad del documento —la clave con la que se
busca, se borra y se identifica un albarán— viajaba **descompuesta** por los puertos,
los casos de uso y la excepción, de modo que cada capa podía (y de hecho lo hacía)
recomponerla por su cuenta.

---

## 2. Decisión

### 2.1 D1 — `SalesNoteId` es el VO de identidad del albarán

Nuevo VO en `sales/note/domain/valueobjects/SalesNoteId.java`:

```java
public record SalesNoteId(Exercise exercise, NoteNumber number) {

    public SalesNoteId {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static SalesNoteId create(Exercise exercise, NoteNumber number) { ... }

    public static SalesNoteId create(int exerciseValue, int numberValue) { ... }
}
```

Sigue la convención de los dos caminos de ADR-007 §3.1 y el patrón ya establecido
por `PurchaseNoteId`: el **constructor canónico es el camino de bypass** (cuerpo
vacío) y `create(...)` es el camino validado, que rechaza un ejercicio o un número
nulos. El VO es **neutro de vendor**: no menciona ninguna columna ni ninguna
familia de proveedor.

### 2.2 D2 — El agregado expone **una** identidad

`SalesNote` sustituye los dos campos sueltos por **un** campo de identidad y expone
**un** accessor:

```java
private final SalesNoteId id;

public SalesNoteId id() { return id; }
```

Los accessores `exercise()` y `number()` **se eliminan**: no quedan como delegados
de conveniencia. `equals`/`hashCode` se apoyan en `id` con el estilo tolerante al
`null` de `purchase` (un `id` nulo sólo es posible por el camino de bypass, y nunca
debe provocar un `NullPointerException`).

El conjunto de valores de la identidad **no cambia**: sigue siendo `(exercise,
number)`, exactamente lo que fijó ADR-039. Lo que cambia es su **representación**:
de un par implícito a un objeto.

### 2.3 D3 — El acceso a la identidad es homogéneo

Toda lectura de la identidad pasa por `note.id()`:

| Antes | Ahora |
|---|---|
| `note.exercise()` / `note.number()` | `note.id().exercise()` / `note.id().number()` |
| `findNoteStatus(Exercise, NoteNumber)` | `findNoteStatus(SalesNoteId)` |
| `delete(Exercise, NoteNumber)` | `delete(SalesNoteId)` |
| `findSnapshot(Exercise, NoteNumber)` | `findSnapshot(SalesNoteId)` |
| `DeleteSalesNoteUseCase.execute(Exercise, NoteNumber)` | `execute(SalesNoteId)` |
| `new SalesNoteAlreadyInvoicedException(exercise, number)` | `new SalesNoteAlreadyInvoicedException(id)` |

Los puertos pasan a recibir **la identidad**, no sus componentes: un puerto que
recibe la identidad no puede ser llamado con una clave ajena a ella.

### 2.4 D4 — El agregado exige al menos una línea

`SalesNote.create(...)) rechaza un albarán sin líneas con
`InvalidSalesNoteValueException("lines", "0", "must contain at least one line")`, la
misma familia de excepciones que el agregado ya usaba para el resto de sus
invariantes.

El **constructor canónico de bypass no aplica esta regla**: la rehidratación desde
la fila persistida construye la cabecera **antes** de que sus líneas estén
cargadas, y una nota heredada sin líneas debe seguir siendo legible (ADR-007 §3.1,
ADR-007 §3.7). La regla vive, por tanto, en **un** sitio —la fábrica validada— y no
se duplica ni en el DTO (con `@NotEmpty`), ni en el mapper, ni en el caso de uso.

La consecuencia observable es un **cambio de contrato**: un albarán sin líneas, que
el bridge aceptaba, ahora se rechaza con **400 `validation`** (la familia
`MalformedPayloadException` que fija ADR-050). El DTO `SalesNoteDto` actualiza en
consecuencia su descripción de Swagger: el campo `lines` pasa de *"puede estar
vacía"* a *"obligatorio: al menos una línea"*.

### 2.5 D5 — La colección de líneas es una copia defensiva, no una vista

El agregado y la línea guardan sus colecciones con `List.copyOf(...)`, es decir una
**copia defensiva** inmutable, no una vista `Collections.unmodifiableList` sobre la
lista del llamador. Con una vista, una mutación posterior de la lista de origen
seguiría alterando el agregado: la inmutabilidad sería aparente, no real.

Esta garantía, ya presente en el código, queda ahora **fijada por tests
explícitos**: la mutación de la lista de origen después de construir el agregado no
altera al agregado, y la lista devuelta por `lines()` —y por `serialNumbers()` y
`batches()` de la línea— rechaza cualquier mutación.

### 2.6 D6 — La auditoría hereda las invariantes de la escritura

`AuditSalesNoteUseCase` y `AuditSalesNoteBatchUseCase` construyen el lado esperado
de la comparación con el mismo mapper DTO → dominio validado que la sincronización
(ADR-045: "el lado esperado se construye con los mappers de escritura reales"). En
consecuencia, **heredan todas las invariantes del agregado**: un albarán sin líneas
se rechaza también en la auditoría, con el mismo 400.

Se descartó deliberadamente la alternativa —un camino de mapeo *relaxado* para la
auditoría— porque abriría un **segundo** camino de construcción del mismo agregado y
permitiría auditar documentos que el dominio considera inválidos. Un agregado, una
invariante, un contrato.

### 2.7 D7 — `NoteNumber` conserva su nombre

El VO `NoteNumber` ya es un objeto tipado y neutro de vendor;-renombrarlo a
`SalesNoteNumber` por simetría con `PurchaseNoteNumber` habría tocado unos treinta
ficheros sin ganancia de comportamiento. La simetría de nombres no es un objetivo
arquitectónico; la homogeneidad del **acceso** (D3) sí lo es.

---

## 3. Consecuencias

### 3.1 Lo que se gana

- La identidad del documento es **un objeto**, no un par implícito: no puede
  construirse a medias ni repartirse por los puertos.
- Los puertos que identifican un albarán reciben **la identidad**, lo que hace
  imposible pasarle una clave que no sea la del documento.
- El agregado **protege sus propias invariantes**: la regla de "al menos una línea"
  deja de depender de que nadie se acuerde de aplicarla aguas arriba.
- El modelo de `sales` queda **alineado con `purchase`**, que es el estándar DDD que
  este repositorio ya aplica.

### 3.2 La consecuencia asumida: un cambio de contrato para Datom

Un albarán de venta **sin líneas** que el bridge aceptaba y escribía como cabecera
suelta en Wingest ahora se rechaza con **400 `validation`**. Es la intención de la
invariante, pero es un cambio observable para Datom y así queda documentado.

### 3.3 La consecuencia asumida: la auditoría rechaza lo que la escritura rechaza

Como se explica en D6, la auditoría hereda la invariante. Un Datom que audite un
albarán sin líneas obtiene un 400 en lugar de un informe de discrepancias. Se
considera el comportamiento correcto: un albarán sin líneas no es un documento
comercial válido y, por tanto, no es auditable.

### 3.4 El detalle de los nombres de campo en un rechazo

`SalesNote.create(...)` rechaza ahora una identidad nula con el nombre de campo
`"id"`, y sus componentes nulos con `"id.exercise"` / `"id.number"` (antes:
`"exercise"` / `"number"`). **No es observable por HTTP**: el mapper DTO → dominio
resuelve antes `exercise`, `series` y `number` con `requireInt(...)` y
`enumValue(...)`, de modo que un payload malformado produce exactamente el mismo
400 y el mismo texto que antes. Sólo un llamador Java directo de
`SalesNote.create(...)` ve los nombres nuevos.

El orden de evaluación de esos tres valores se conservó **a propósito**: Java
evalúa los argumentos de izquierda a derecha, así que construir la identidad en
línea habría intercambiado el orden *ejercicio → serie → número* por
*ejercicio → número → serie*, y un payload con dos defectos simultáneos habría
reportado otro campo.

### 3.5 Lo que NO cambia

- El contrato HTTP: mismos códigos de estado, mismos códigos de error, mismos
  textos de mensaje. `SalesNoteAlreadyInvoicedException` conserva **un** constructor
  y **un** mensaje, byte a byte (ADR-038).
- La forma del documento en Wingest: la clave natural sigue siendo
  `(CAN, EJEALB, NUMALB)` y la serie sigue siendo un atributo de la fila, nunca
  parte de la identidad (ADR-025, ADR-036, ADR-039).
- Los contadores: ni `IDVENTA` ni `NUMALB` cambian de familia (ADR-026).

---

## 4. Verificación

| Evidencia | Test |
|---|---|
| La fábrica validada rechaza un albarán sin líneas | `SalesNoteLinesIntegrityTest.a_note_without_lines_is_rejected` |
| La fábrica validada rechaza una lista de líneas nula | `SalesNoteLinesIntegrityTest.a_note_with_a_null_line_list_is_rejected` |
| El constructor de bypass (rehidratación) acepta un albarán sin líneas | `SalesNoteLinesIntegrityTest.the_bypass_constructor_accepts_a_note_without_lines` |
| El mapper DTO → dominio rechaza un albarán sin líneas | `SalesNoteDtoMapperTest.toDomain_rejects_a_note_without_lines` |
| `SalesNoteId.create` rechaza ejercicio y número nulos | `SalesNoteIdTest` |
| Dos albaranes con la misma identidad son iguales y comparten `hashCode` | `SalesNoteTest` (identidad del agregado) |
| La lista de líneas es una copia defensiva y es inmutable | `SalesNoteLinesIntegrityTest` (inmutabilidad) |
| La identidad se lee de forma homogénea en los mappers de infraestructura | `SalesNoteIdentificationMapper`, `SalesNoteLineIdentificationMapper`, `SalesNoteEntityMapper` |

Suite ejecutada:

- `./mvnw test` (reactor completo, 9 módulos) → **BUILD SUCCESS**, 0 fallos, 0 errores.
- `./mvnw -pl sales verify` (ITs contra SQL Server real vía Testcontainers) →
  **795 tests unitarios/slice** + **43 tests de integración**, 0 fallos, 0 errores.

> Nota de entorno: `./mvnw -pl sales` resuelve los artefactos de los módulos
> hermanos desde `~/.m2` (AGENTS.md §6.3). En esta ejecución no hubo staleness y no
> hizo falta `./mvnw install -DskipTests`.
