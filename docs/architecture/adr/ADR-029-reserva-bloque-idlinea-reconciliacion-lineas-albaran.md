# ADR-029: Reserva en bloque de `IDLINEA` y reconciliación posicional de las líneas de albarán por `NUMLIN`

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-02 |
| **Alcance** | `shared/` — componente de contadores Wingest (`infrastructure/erp/wingest/counter/`): nueva clave `IDLINEA`, `incrementBy` y `nextLineIds`. `sales/` — adaptador Wingest del albarán de venta (`WingestSalesNoteGateway`), mappers de la línea (`SalesNoteLineEntityMapper`, `SalesNoteLineIdentificationMapper`) y repositorio de líneas (`WingestSalesNoteLineJpaRepository`). |
| **Modifica** | **Modifica** ADR-026 §1.1 (la tabla de claves de `newcontador` gana la clave técnica `IDLINEA`) y ADR-026 §3.3 (que dejaba `IDLINEA` fuera de alcance). No modifica ADR-001 a ADR-025, ni el contrato REST con Datom, ni el esquema de Wingest. |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.2 (bridge stateless, single-caller); [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) (adaptadores cross-ERP en `shared/`); [ADR-012](./ADR-012-jpa-upsert-natural-pk.md) (UPSERT sobre clave natural); [ADR-024](./ADR-024-english-only-codebase-language-convention.md) (idioma del código); [ADR-025](./ADR-025-estado-facturacion-albaranes-wingest.md) §2.6 (`IDVENTA` no es señal de facturación); [ADR-026](./ADR-026-dualidad-contadores-wingest.md) (dualidad de contadores). |
| **Tracking** | [`odd/tasks/sales-note-line-reconciliation.md`](../../../odd/tasks/sales-note-line-reconciliation.md) |

---

## 1. Contexto

### 1.1 `IDLINEA` no transportaba información

La tabla `albfacli` (líneas del albarán de venta) tiene dos identificadores: `IDRECNO`, que es
la clave primary `IDENTITY` de la fila, e `IDLINEA`, el **identificador interno de la línea** que
Wingest usa para referenciar una línea entre documentos. Hasta este ADR, el mapper
`SalesNoteLineIdentificationMapper` escribía `IDLINEA = 0` en todas las líneas, con la constante
`LINE_COUNTER` y el comentario de que "la clave primaria es la identidad de la inserción". La
columna, por tanto, no distinguía una línea de otra: cada albarán escribía el mismo valor.

ADR-026 §3.3 dejó `IDLINEA` explícitamente fuera de alcance ("la numeración de línea es una
feature posterior"), y [`sales-note-counters-header`](../../../odd/tasks/sales-note-counters-header.md)
cerró sólo la deuda de la cabecera (`IDVENTA` y `NUMALBCLI`).

### 1.2 La reescritura de líneas era un borrado masivo ciego

La actualización del albarán en Wingest no reconciliaba: borraba **todas** las líneas del
documento (`deleteByCanAndEjealbAndNumalb`) y reinsertaba el conjunto que envía Datom. El borrado
era ciego en dos sentidos:

- Destruía las filas que **sobrevivían** al cambio, con su `IDRECNO` (la `IDENTITY` de la fila) y
  su `IDLINEA` (la identidad de la línea en Wingest). Una rectificación de precio recreaba la
  línea entera y consumía un correlativo nuevo de `IDENTITY`.
- No distinguía las líneas que el documento ya no lleva de las que sólo cambian: todo el
  conjunto se reescribía, y las filas huérfanas dependían de que el borrado masivo acierte.

### 1.3 La reserva por líneas no existía

La familia técnica de contadores de ADR-026 sólo knew reservar **un** identificador por llamada
(`nextValue` → `UPDATE newcontador SET numero = numero + 1`). Reservar los identificadores de las
N líneas de un albarán de uno en uno multiplicaría las escrituras del contador por el número de
líneas, sin ganar nada: el bloque entero se puede tomar con una sola escritura.

---

## 2. Decisión

### 2.1 `IDLINEA` es una clave técnica más de `newcontador`

La clave natural del contador es `("ZZ", 99, "IDLINEA")`, el mismo patrón que las otras
secuencias técnicas internas de ADR-026 (`IDVENTA`, `IDCOMPRA`, `IDENVLIN`, `ACUENREL`): el
número no lo envía Datom, lo asigna el bridge, y por tanto pertenece a la familia B de ADR-026
—**se asigna, nunca se avanza con un número entrante**.

`IDLINEA` es una secuencia global, no por documento: el número de línea (`NUMLIN`) ya es la clave
posicional dentro del albarán, y `IDLINEA` identifica la línea en el conjunto de documentos de
Wingest.

### 2.2 La reserva es un único `UPDATE` (`+N`)

`WingestCounterService.nextLineIds(modifiedBy, count)` reserva un bloque entero con **una sola
escritura atómica**:

```sql
UPDATE newcontador SET numero = numero + :count, modificadopor = :modifiedBy
 WHERE can = 'ZZ' AND eje = 99 AND elemento = 'IDLINEA'
```

El bloque reservado es el tramo consecutive `[valor - count + 1, valor]`, donde `valor` es el
número que queda almacenado. Con `count <= 0` el servicio devuelve una lista vacía **sin tocar la
base de datos**: una reserva de cero líneas no es una reserva.

El servicio devuelve `List<Long>` porque el contador es `numeric(19,0)`; el narrowing al `int` de
la columna `IDLINEA` ocurre en el adaptador, que es quien conoce la columna.

> Atomicidad y lectura: el patrón es el mismo que el de `nextValue` (ADR-026 §2.3) — `UPDATE`
> atómico y lectura posterior del valor almacenado — y hereda su invariante de **caller único**
> (ADR-001 §2.2): el bridge no concurrente sobre el mismo ERP externo.

### 2.3 La reconciliación es posicional, por `NUMLIN`

El número de línea es la clave posicional estable del agregado: `SalesNote` rechaza los números de
línea duplicados y nulos, y es el dato que Datom conoce y que el mapper escribe en `NUMLIN`. La
reconciliación empareja por ese número:

| Situación | Efecto |
|---|---|
| La línea almacenada tiene un `NUMLIN` que la nota ya no trae | La fila **se borra** (por su `IDRECNO`, nunca en bloque) |
| La nota trae un `NUMLIN` que ya está almacenado | La fila **se reescribe** conservando su `IDRECNO` y su `IDLINEA` |
| La nota trae un `NUMLIN` que no está almacenado | La fila **se inserta** con un `IDLINEA` recién reservado |

El bloque de identificadores se pide **una sola vez por actualización**, con el tamaño exacto del
número de líneas nuevas (`K`). Una actualización que sólo modifica líneas no reserva nada: el
contador no se toca.

### 2.4 La fila que sobrevive se reescribe, no se muta

La fila conservada se reconstruye con el mapper (que escribe el contenido completo de la línea) y
se le devuelven los dos identificadores que tenía: `IDRECNO` (la `IDENTITY` de la fila) e
`IDLINEA` (la identidad de la línea). La reescritura conserva así la semántica del borrado +
inserción (una columna que el mapper no escribe vuelve al valor por defecto en lugar de
conservar un valor obsoleto — p. ej. las columnas `*div` de una nota que pasa a euros) y, a la
vez, conserva la identidad de la línea.

`ULTLIN` — el número de líneas del documento — lo sigue escribiendo el mapper de la cabecera a
partir de `note.lines().size()`: el número de líneas del agregado es la única fuente de verdad
(decisión D12 de [`sales-note-wingest-gateway`](../../../odd/tasks/sales-note-wingest-gateway.md)).

---

## 3. Consecuencias

### 3.1 Positivas

- `IDLINEA` deja de ser decorativo: cada línea escrita por el bridge lleva un identificador real
  y correlativo, y Wingest puede referenciar la línea entre documentos.
- Una rectificación **no destruye** la identidad de la línea que rectifica: `IDRECNO` e `IDLINEA`
  sobreviven a la actualización.
- El borrado masivo por `(can, ejealb, numalb)` desaparece del adaptador: las filas que el
  documento ya no lleva se borran una a una y las que quedan no se tocan.
- El contador se escribe una vez por documento, no una vez por línea.

### 3.2 Costes y límites

- El `UPDATE` del contador y la escritura de las líneas viajan en la **misma transacción** (el
  servicio de contadores es `@Transactional` con propagación `REQUIRED`): un fallo de la cabecera
  deshace también la reserva del bloque. No hay identificadores quemados por un fallo.
- La reserva es una lectura-modificación-escritura sobre la fila del contador (el `UPDATE` es
  atómico, la lectura posterior no). Es el mismo límite que `nextValue` y que hereda la
  invariante de caller único de ADR-001 §2.2.
- Las líneas escritas **antes** de este ADR siguen con `IDLINEA = 0`: la reconciliación preserva
  el `IDLINEA` original de cada línea, no lo reasigna. Corregir el histórico es una operación
  de datos, no del bridge.

### 3.3 Lo que este ADR no decide

- El DDL físico real de `newcontador` y de `albfacli` no está en el repositorio (misma
  limitación honesta que ADR-026 §1.1 y ADR-025 §1.4).
- Si `IDLINEA` fuese por documento y no global, la clave del contador sería `(can, eje, IDLINEA)`
  con el ejercicio del albarán: el cambio es una línea, pero el diseño de la reserva en bloque
  no cambia.

---

## 4. Trazabilidad

| Decisión | Implementación | Test |
|---|---|---|
| §2.1 clave `IDLINEA` | `NewContadorEntityId.forLineId()` | `WingestCounterServiceTest`, `WingestCounterServiceIT` |
| §2.2 reserva en bloque | `WingestCounterService.nextLineIds`, `WingestNewContadorJpaRepository.incrementBy` | `WingestCounterServiceTest`, `WingestCounterServiceIT` |
| §2.3 reconciliación por `NUMLIN` | `WingestSalesNoteGateway.reconcileLines` | `WingestSalesNoteGatewayTest`, `WingestSalesNoteGatewaySliceTest` |
| §2.4 reescritura que conserva `IDRECNO` e `IDLINEA` | `WingestSalesNoteGateway.reconciledLines`, `SalesNoteLineEntityMapper.toEntity(line, note, idlinea)` | `WingestSalesNoteGatewayTest`, `WingestSalesNoteGatewaySliceTest` |
