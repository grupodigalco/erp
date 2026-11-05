# ADR-038: La identidad del albarán en la excepción de "ya facturado" (sin serie de facturación)

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-05 |
| **Alcance** | `sales/`: la excepción `SalesNoteAlreadyInvoicedException` (`sales/note/application/usecase/`), sus tres puntos de lanzamiento (`SyncSalesNoteUseCase`, `DeleteSalesNoteUseCase` y `WingestSalesNoteGateway.update`/`.delete`) y el texto del mensaje del **409 `already_invoiced`** de `POST /api/sales-notes/sync` y de `DELETE /api/sales-notes/{exercise}/{number}`. Sin cambios en el modelo de dominio: `BillingSeries`, `SalesNote.series()`, el DTO `SalesNoteDto.series` y el mapeo de `SERFAC` siguen intactos. `shared/`, `customer/`, `provider/`, `catalog/`, `purchasing/` y `app/`: sin cambios. |
| **Modifica** | **Modifica** ADR-036 §2.6 (D6 — "La excepción de 'ya facturado' admite la identidad sin serie"): la factoría `forNoteWithoutSeries(...)` y el constructor de tres argumentos `(exercise, series, number)` se eliminan y quedan sustituidos por un único constructor `(exercise, number)`. **Aplica** ADR-025 (§2: `NUMFAC > 0` es la única señal de facturación), ADR-027 (la serie es un atributo de la fila, no de su identidad), ADR-036 (§2.2: la clave natural `(CAN, EJEALB, NUMALB)` y §2.4: el orden del borrado en cascada) y ADR-037 (la forma física del ejercicio, siempre dos dígitos). |
| **Decisiones relacionadas** | [ADR-025](./ADR-025-estado-facturacion-albaranes-wingest.md) §2 (el DDL real de `albfacca`); [ADR-027](./ADR-027-resolucion-agente-comercial-codrep.md) (atributo de la fila ≠ identidad de la fila); [ADR-036](./ADR-036-eliminacion-albaran-venta-wingest.md) §2.2, §2.4 y §2.6 (la identidad natural, el guard defensivo del adaptador y la excepción de "ya facturado"); [ADR-037](./ADR-037-notacion-ejercicio-fiscal-wingest.md) §2 (la forma física del ejercicio); |
| **Tracking** | Sin documento de feature: es una refactorización pequeña y ya entendida, cerrada por este ADR y por los tests que lo fijan. |

---

## 1. Contexto

### 1.1 El síntoma: una excepción con dos identidades

`SalesNoteAlreadyInvoicedException` acumulaba dos formas de nombrar el mismo
albarán:

```java
public SalesNoteAlreadyInvoicedException(Integer exercise, Integer series, Integer number)
public static SalesNoteAlreadyInvoicedException forNoteWithoutSeries(Integer exercise, Integer number)
```

El constructor de tres argumentos producía el mensaje
`Sales note '<ejercicio>/<serie>/<número>' is already invoiced in the external ERP`,
y la factoría producía `Sales note '<ejercicio>/<número>' is already invoiced in
the external ERP`. La razón de la factoría estaba documentada en el propio
código: **el camino de borrado sólo conoce el ejercicio y el número**, así que
no puede nombrar la serie (ADR-036 §2.6).

### 1.2 La serie era un atributo disfrazado de identidad

`SERFAC` es un **dato operativo de facturación** de Wingest (`BillingSeries`:
1 = principal, 2 = rectificativo, 3 = autocargo). No identifica el documento:
la clave natural de `albfacca` es `(CAN, EJEALB, NUMALB)` — el canal fijo `'B'`,
el ejercicio y el número (ADR-036 §2.2). Para quien pide la eliminación, la
serie no le dice nada: lo único que interesa es **si está facturado**, y eso lo
responde `NUMFAC > 0` (ADR-025 §2).

Por eso la excepción tenía un atributo que **no se podía nombrar en uno de sus
dos caminos**, y por eso metía un `Integer` `null` en un campo `series` para el
camino de borrado: `forNoteWithoutSeries(...)` pasaba `null` como serie. Un
campo que es `null` en un camino y un número en el otro no es una identidad:
es un dato que se arrastra.

### 1.3 El accessor `series()` no lo usaba nadie

El método `series()` **no tenía ningún consumidor en producción**. Los dos
controladores que capturan la excepción
(`SalesNoteSyncController`, `SalesNoteDeleteController`) construyen el cuerpo
del error a partir de `e.getMessage()` y del código de error
(`already_invoiced` → **409**); no leen ningún accessor de la excepción. El
único uso del accessor era su propio test unitario.

Lo que sí era observable era **el texto del mensaje**: el 409 del `sync`
arrastraba la serie al cliente (`"2026/1/42"`), mientras que el 409 del
`delete` no la arrastraba (`"2026/42"`). El mismo evento de negocio —el
albarán ya está facturado— se comunicaba con dos identificadores distintos
según el endpoint.

---

## 2. Decisión

### 2.1 D1 — La excepción nombra el albarán con su identidad: ejercicio y número

`SalesNoteAlreadyInvoicedException` queda con **un único constructor** y **sin
serie**:

```java
public SalesNoteAlreadyInvoicedException(Exercise exercise, NoteNumber number)
```

- Los tipos son los **value objects** del dominio (`Exercise`,
  `shared/domain/valueobjects/fiscal/`; `NoteNumber`,
  `sales/note/domain/valueobjects/`), no `Integer` crudos: la excepción
  transporta la identidad del albarán como el dominio la modela.
- Se eliminan el campo `series`, el accessor `series()`, el constructor privado
  de cuatro argumentos y la factoría `forNoteWithoutSeries(...)`.
- El mensaje es **único**:
  `Sales note '<ejercicio>/<número>' is already invoiced in the external ERP`.

### 2.2 D2 — La serie no sale del dominio: sólo sale de esta excepción

`BillingSeries`, `SalesNote.series()`, el campo `series` del `SalesNoteDto` y
el mapeo de `SERFAC` (`SalesNoteIdentificationMapper.setSerfac(...)`) **no se
tocan**. La serie sigue siendo un dato que el bridge escribe y relee de
Wingest; lo que se elimina es su presencia en una excepción que habla de
**identidad**.

### 2.3 D3 — Los tres puntos de lanzamiento se unifican

| Punto | Antes | Ahora |
|---|---|---|
| `SyncSalesNoteUseCase.execute` | `new SalesNoteAlreadyInvoicedException(note.exercise().value(), note.series().code(), note.number().value())` | `new SalesNoteAlreadyInvoicedException(note.exercise(), note.number())` |
| `WingestSalesNoteGateway.update` | `new SalesNoteAlreadyInvoicedException(exercise, note.series().code(), number)` | `new SalesNoteAlreadyInvoicedException(note.exercise(), note.number())` |
| `DeleteSalesNoteUseCase.execute` | `SalesNoteAlreadyInvoicedException.forNoteWithoutSeries(exercise.value(), number.value())` | `new SalesNoteAlreadyInvoicedException(exercise, number)` |
| `WingestSalesNoteGateway.delete` | `SalesNoteAlreadyInvoicedException.forNoteWithoutSeries(exercise.value(), number.value())` | `new SalesNoteAlreadyInvoicedException(exercise, number)` |

Los cuatro caminos (los dos del caso de uso y los dos guards defensivos del
adaptador, ADR-036 §2.4) construyen la misma excepción con la misma
identidad. El guard del adaptador conserva su valor: sigue negándose a
escribir o borrar un documento facturado aunque la validación del caso de uso
haya pasado.

---

## 3. Consecuencias

### 3.1 El 409 del `sync` cambia su texto (único cambio observable)

El cuerpo del error **no cambia de forma**: sigue siendo
`{"error": "already_invoiced", "message": "..."}` con **409**. Lo que cambia es
el texto del mensaje del endpoint de sincronización:

| Endpoint | Antes | Ahora |
|---|---|---|
| `POST /api/sales-notes/sync` | `Sales note '2026/1/42' is already invoiced in the external ERP` | `Sales note '2026/42' is already invoiced in the external ERP` |
| `DELETE /api/sales-notes/{exercise}/{number}` | `Sales note '2026/42' is already invoiced in the external ERP` | *(sin cambio)* |

Es un cambio **deseado**: un mismo evento de negocio se communicate con un
único identificador. El `error` (`already_invoiced`), el status (409) y la
forma del JSON no cambian, así que ningún cliente que consume el código de
error se ve afectado.

### 3.2 Lo que se pierde: la posibilidad de nombrar la serie en el error

Un error ya no dice en qué **serie de facturación** estaba el albarán. Es
correcto: la serie no forma parte de la identidad y quien llama (Datom) no
opera sobre ella. Para el diagnóstico, la serie sigue disponible en los logs
de la infraestructura (`WingestSalesNoteGateway.log.debug("update exercise={}
series={} number={}")`) y en la fila de `albfacca`.

### 3.3 La excepción ya no necesita una forma "sin serie"

La factoría `forNoteWithoutSeries(...)` existía porque el constructor público
tenía una firma de tres `Integer` que el compilador no podía overload-ear con
una de dos. Con una única firma `(Exercise, NoteNumber)` **el problema
desaparece por construcción**: no hay dos formas de construir la excepción, y
por tanto no hay un valor `null` que signifique "no sé la serie".

---

## 4. Verificación

| Evidencia | Test |
|---|---|
| La excepción expone sólo la identidad `(ejercicio, número)` y su mensaje no contiene la serie | `SalesNoteAlreadyInvoicedExceptionTest` (un único test: mensaje `"Sales note '2026/42' is already invoiced in the external ERP"`, `exercise()` = `Exercise.create(2026)`, `number()` = `NoteNumber.create(42)`, `instanceof DomainException`) |
| El caso de uso del `sync` aborta con la excepción de albarán facturado | `SyncSalesNoteUseCaseTest` (`execute_rejects_a_note_that_is_already_invoiced`, mensaje `"2026/42"`) |
| El caso de uso del borrado aborta con la excepción de albarán facturado | `DeleteSalesNoteUseCaseTest` (`AlreadyInvoiced`) |
| El adaptador se niega a escribir un albarán facturado | `WingestSalesNoteGatewayTest` (`update`), `WingestSalesNoteGatewayIT` |
| El adaptador se niega a borrar un albarán facturado | `WingestSalesNoteGatewayTest` (`Delete`), `WingestSalesNoteGatewayIT` (`Delete`) |
| El 409 `already_invoiced` en el `sync` y en el `delete` | `SalesNoteSyncControllerTest`, `SalesNoteDeleteControllerTest` |

Suite ejecutada: `./mvnw -pl sales test` → **674 tests, 0 fallos, 0 errores**.

> Nota de entorno: `./mvnw -pl sales test` resuelve los artefactos de los
> módulos hermanos desde `~/.m2`. Con un `erp-bridge-shared` instalado antes de
> ADR-037 aparecen tres fallos fantasma (la validación de `Exercise` con el
> rango antiguo 1900-2100). Se resuelven con
> `./mvnw install -DskipTests -pl shared,customer,catalog` antes de la suite
> (AGENTS.md §6.3).
