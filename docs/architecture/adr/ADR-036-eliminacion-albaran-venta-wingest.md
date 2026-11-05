# ADR-036: La eliminación del albarán de venta en Wingest

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-05 |
| **Alcance** | `sales/` — contrato HTTP de `DELETE /api/sales-notes/{exercise}/{number}`: nuevo caso de uso `DeleteSalesNoteUseCase` (`sales/note/application/usecase/`), nueva excepción `SalesNoteNotFoundException`, factoría `SalesNoteAlreadyInvoicedException.forNoteWithoutSeries(...)`, método `ErpSalesNoteGateway.delete(Exercise, NoteNumber)` (`sales/note/application/ports/`) e implementación `WingestSalesNoteGateway.delete(...)` (`sales/note/infrastructure/erp/wingest/gateway/`), bean `deleteSalesNoteUseCase` (`SalesNoteConfiguration`) y adaptador primario `SalesNoteDeleteController` (`sales/note/infrastructure/http/controller/`). `shared/`, `customer/`, `provider/`, `catalog/` y `purchasing/`: sin cambios. |
| **Modifica** | No modifica ADR-001 a ADR-035, ni el dominio (`sales/domain/`), ni el esquema relacional de Wingest, ni las columnas físicas de `albfacca` / `albfacli`. **Aplica** ADR-002 §5 (Clean Architecture), ADR-008/ADR-018 (puertos `Erp*Gateway` y selector único `erp.adapter`), ADR-012 (semántica de `save()`; la eliminación no escribe), ADR-025 (el albarán facturado no se puede deshacer) y ADR-029 (reconciliación de líneas por `NUMLIN`). |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.2 (bridge stateless, single-caller); [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-008](./ADR-008-erp-gateway-naming-convention.md) (nombre del puerto y del adaptador); [ADR-012](./ADR-012-jpa-upsert-natural-pk.md) (clave natural y escritura); [ADR-025](./ADR-025-estado-facturacion-albaranes-wingest.md) (el albarán facturado es terminal); [ADR-029](./ADR-029-reserva-bloque-idlinea-reconciliacion-lineas-albaran.md) (identidad de las líneas); [ADR-035](./ADR-035-respuesta-sincronizacion-albaran-rehidratado.md) (misma clave natural `(CAN, EJEALB, NUMALB)`, la serie es un atributo); |
| **Tracking** | [`odd/tasks/sales-note-delete.md`](../../../odd/tasks/sales-note-delete.md) |

---

## 1. Contexto

### 1.1 El requisito

`RF-7c` (`docs/requirements/SPEC.md`) pide que el bridge **elimine del ERP externo** el
albarán de venta que Datom ha eliminado. Es la **primera eliminación del bridge**: hasta
aquí el único borrado de filas era el de las líneas dentro de la reconciliación de
ADR-029, que es una operación de reconciliación y no una eliminación de documento.

### 1.2 El síntoma: el bridge sólo sabe sincronizar

`POST /api/sales-notes/sync` (RF-7) crea o actualiza un albarán. Cuando Datom
elimina el albarán, el bridge no tiene ninguna operación que lo refleje: el
albarán queda **huérfano** en Wingest, con su cabecera en `albfacca` y sus
líneas en `albfacli`, y la facturación de Wingest lo sigue viendo como un
documento vivo.

### 1.3 La cascada no existe en el modelo JPA

`SalesNoteEntity` (`albfacca`) no declara ninguna colección, y `SalesNoteLineEntity`
(`albfacli`) apunta a la cabecera con un `@ManyToOne` de sólo lectura
(`insertable = false, updatable = false`). No hay cascada de JPA que resuelva el
borrado: el orden lo fija el adaptador.

En SQL Server, sin embargo, **sí** existe una FK real de `albfacli` a `ALBFACCA`
(la comprueba el IT `Schema` de `WingestSalesNoteGatewayIT`). Borrar la cabecera
antes que las líneas es un **error de integridad referencial**, no una cuestión de
estilo.

### 1.4 El guard de facturación ya existe

`findNoteStatus` proyecta `NUMFAC` / `EJEFAC` / `TOTFAC`, y `invoiced()` es cierto
**sólo** si `NUMFAC > 0` (ADR-025). La comprobación vive en el caso de uso
(`SyncSalesNoteUseCase`), y los adaptadores `update` y `delete` la revalidan
dentro de su propia transacción como guarda defensiva. `RF-7c` reutiliza
exactamente esa proyección: no hace falta ninguna consulta nueva para decidir
si el albarán puede borrarse.

### 1.5 `RF-7b` es indicativa

La especificación (`docs/requirements/SPEC.md:344`) pide **revalidar** el estado
antes de borrar, porque entre la validación y el borrado el albarán puede haber
sido facturado. `RF-7b` (validación previa, fuera del alcance de esta ADR) queda
**indicativa**: la revalidación en el momento del borrado **reduce** la ventana
de carrera, pero **no la cierra**. La relectura de `NUMFAC` del adaptador es un
`SELECT` sin `@Lock` ni pista de aislamiento, bajo el nivel por defecto
(READ COMMITTED), de modo que queda una ventana residual: una factura confirmada
entre ese `SELECT` y el `DELETE` todavía puede pasar inadvertida. Cerrarla
exigiría un bloqueo explícito (`@Lock` o `WITH (UPDLOCK)`), que queda **fuera
del alcance** de esta ADR.

---

## 2. Decisión

### 2.1 D1 — El endpoint es `DELETE /api/sales-notes/{exercise}/{number}`

El albarán se identifica por su **clave natural**, que es lo único que Datom
conserva tras eliminar el documento. La serie de facturación **no** interviene en
la ruta: es un atributo de la fila (ADR-025, ADR-035 §2.3), no parte de su
identidad. Por eso el camino tiene **dos** segmentos y no tres.

| Respuesta | Cuándo |
|---|---|
| **204** | El albarán existía y no estaba facturado: se ha eliminado |
| **400** `validation` | El ejercicio o el número no son valores admitidos |
| **401** | Token Bearer ausente o inválido (ruta autenticada por `SecurityConfig`) |
| **404** `not_found` | El albarán no existe en el ERP externo |
| **409** `already_invoiced` | El albarán existe y ya está facturado |
| **422** `validation` | Un `DomainException` del caso de uso que no sea un 404 ni un 409 |

El cuerpo de error es el que ya usa el módulo `sales`: `{"error": "<código>",
"message": "<mensaje>"}`. `sales` no usa `Result<T, E>` (a diferencia de
`customer`, `provider` y `catalog`): esta ADR mantiene la convención del módulo.

### 2.2 D2 — La clave natural no incluye la serie

La clave natural de la fila es `(CAN = 'B', EJEALB, NUMALB)`. La serie (`SERFAC`)
es una columna más de `albfacca` y **no** filtra ni la búsqueda del estado ni el
borrado. La razón es la misma que en ADR-035 §2.3: la numeración de albaranes es
correlativa y única dentro del canal y el ejercicio, de modo que esa terna
identifica la fila de forma unívoca.

### 2.3 D3 — El orden de los guards: 404 antes que 409

`DeleteSalesNoteUseCase` comprueba **primero** la existencia y **después** el
estado de facturación:

```
findNoteStatus(exercise, number)
  → vacío            ⇒ SalesNoteNotFoundException            ⇒ 404 not_found
  → invoiced()       ⇒ SalesNoteAlreadyInvoicedException      ⇒ 409 already_invoiced
  → otro caso        ⇒ gateway.delete(exercise, number)       ⇒ 204
```

El orden no es arbitrario: un albarán que **no existe** no puede estar facturado,
de modo que informarlo como "ya facturado" sería un hecho falso. Y un albarán
facturado que **no existe** no se puede borrar: el 404 es la respuesta honesta.
El guard de facturación se evalúa **siempre contra el estado actual** del ERP
externo, que es lo que exige la revalidación de §1.5.

### 2.4 D4 — El borrado es en cascada: líneas → `flush` → cabecera

`WingestSalesNoteGateway.delete(...)` borra en este orden:

1. Lee la cabecera (`albfacca`) por su clave natural; si no existe, no borra
   nada (borrado idempotente).
2. Relee el estado de facturación de esa cabecera y se niega a borrar si el
   albarán ya está facturado (§2.5).
3. Lee las líneas de la nota (`albfacli`) por su clave natural.
4. Si hay líneas, las borra (`deleteAll`) y **vacía la escritura** (`flush`).
5. Borra la cabecera (`albfacca`).

El `flush` intermedio no es un detalle de estilo: es la **garantía** de que las filas de
línea llegan a la base de datos **antes** de que se intente borrar la fila de
cabecera. Sin él, Hibernate podría emitir el `DELETE` de `albfacca` antes que el
de `albfacli` y la FK lo rechazaría. Las dos operaciones ocurren dentro de la
**misma transacción** (`@Transactional` en el adaptador): o se borra todo o no se
borra nada.

La operación es **idempotente**: borrar un albarán que no existe no toca filas ni
lanza excepciones.

### 2.5 D5 — El guard de facturación vive en el caso de uso, y el adaptador lleva su propia relectura

La regla —un albarán facturado no se deshace— vive en
`DeleteSalesNoteUseCase`, que consulta el estado (`findNoteStatus`) antes de
pedir el borrado. Pero esa consulta y el borrado **no** son la misma
transacción: entre ambas, Wingest puede facturar el albarán. Por eso
`WingestSalesNoteGateway.delete(...)` **relee el `NUMFAC` dentro de su propia
transacción de escritura** y, si es mayor que cero, lanza
`SalesNoteAlreadyInvoicedException` **sin borrar nada**.

Es exactamente el mismo guard defensivo que el que ya luce `update` en el
mismo adaptador (ADR-036 §2.4): el caso de uso decide, y el adaptador se
niega a destruir un documento facturado aunque la validación haya pasado. Los
dos guards **coexisten**: el del caso de uso produce el 409 del contrato HTTP
y el del adaptador impide el borrado por la vía que no pasa por él.

El IT verifica el comportamiento **a nivel de caso de uso y a nivel de
adaptador** sobre SQL Server real: un albarán con `NUMFAC > 0` conserva su
cabecera y sus líneas, tanto si se pide el borrado por el caso de uso como si
se pide directamente al adaptador.

### 2.6 D6 — La excepción de "ya facturado" admite la identidad sin serie

`SalesNoteAlreadyInvoicedException` conserva su constructor de tres argumentos
`(exercise, series, number)` —el del sync, que conoce la serie que viaja en el
payload— y añade la factoría `forNoteWithoutSeries(exercise, number)`, que
produce el mensaje `Sales note '<exercise>/<number>' is already invoiced in the
external ERP`. El motivo es §2.2: en el camino de borrado la serie no se conoce
y no se puede nombrar.

Un **factoría estática** y no un segundo constructor: dos constructores de dos
argumentos `Integer` serían ambiguos para el compilador, y el constructor público
de tres argumentos debe conservar su firma (hay un test que la fija).

### 2.7 D7 — `RF-7b` sigue siendo indicativa

Esta ADR **no** implementa `RF-7b` (validación previa de Datom antes de
solicitar el borrado). La revalidación del momento del borrado **reduce** la
ventana de carrera que `RF-7b` quería evitar, pero **no la cierra**: como la
relectura de `NUMFAC` es un `SELECT` sin `@Lock` ni pista de aislamiento (READ
COMMITTED por defecto), una factura confirmada entre ese `SELECT` y el `DELETE`
sigue siendo posible. Cerrar esa ventana residual exigiría un bloqueo explícito,
que queda **fuera del alcance** de esta ADR. La validación en Datom seguirá
siendo indicativa hasta que se implemente por su cuenta.

---

## 3. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| **Borrar la cabecera y las líneas con una consulta masiva `@Modifying`** | El guard de arquitectura de `sales` y el skill `jpa-repository-conventions` prohíben las consultas masivas salvo el repositorio de contadores (ADR-026). Además, una consulta masiva no respeta el orden `albfacli → ALBFACCA` de la FK: el `DELETE` de la cabecera fallaría. |
| **Borrar la cabecera primero y las líneas después** | La FK de `albfacli` a `ALBFACCA` lo prohíbe: el primer `DELETE` falla por integridad referencial. |
| **Dejar que la cascada de JPA resuelva el orden** | El modelo no declara cascada: `SalesNoteEntity` no tiene colección de líneas y la relación de `SalesNoteLineEntity` es de sólo lectura. La cascada sería un accidente del orden de emisión de los `DELETE`. |
| **Un único `DELETE` en el lado del ERP (stored procedure)** | El bridge es agnóstico del ERP (ADR-004, ADR-018): un procedure es un concepto de Wingest que no puede viajar en el puerto `ErpSalesNoteGateway`. El otro adaptador (SQLpyme) tendría que resolver la cascada por su cuenta. |
| **Guardar la factura: permitir borrar un albarán facturado** | Destruiría el estado de la factura ya emitida (ADR-025). El 409 es la traducción directa del criterio de aceptación de `RF-7c`. |
| **Un `DELETE` idempotente que responde 204 aunque el albarán no exista** | Ocultaría el error de Datom: un borrado de un albarán inexistente en Wingest es un **404**, no un éxito silencioso. La idempotencia se conserva **dentro** del adaptador (borrar dos veces no es un error), no en el contrato HTTP. |
| **Devolver 422 en lugar de 409 para el albarán facturado** | El conflicto no es un error de validación del payload, sino un estado del ERP externo: el recurso existe y no puede pasar al estado pedido. `409` es el código correcto, y es el que ya usa `RF-7` para el mismo hecho. |
| **Validar el albarán facturado en el controlador** | La regla pertenece al caso de uso: el controlador sólo traduce excepciones. Si el guard viviera allí, el IT contra SQL Server no probaría la regla. |

---

## 4. Consecuencias

### Positivas

- **Datom puede propagar su eliminación**: el albarán desaparece de Wingest con
  sus líneas, y no queda ningún documento huérfano.
- **La primera eliminación del bridge fija la convención** que RF-4c, RF-5c y
  RF-6c deberán seguir: endpoint `DELETE` con la clave natural, guard de
  facturación revalidado, orden de borrado en cascada y códigos de error.
- **La serie no contamina el contrato**: el endpoint es idéntico al de
  cualquier otro albarán, y el borrado localiza la fila por su clave natural
  real.
- **El borrado es atómico**: cabecera y líneas se borran en la misma
  transacción, o no se borra ninguna.

### Negativas / costes

- **Una consulta de estado extra** por cada borrado (`findNoteStatus`): es el
  precio de la revalidación que exige `RF-7c`, y es la misma proyección que
  consume el sync.
- **El albarán borrado no se puede recuperar**: el bridge no guarda copia de
  ningún documento (ADR-001 §2.2). La re-creación pasa por un nuevo `sync`.
- **El endpoint no acepta la serie**: si Datom necesita borrar un albarán cuyo
  ejercicio y número colisionen con otro canal, el contrato actual no lo
  permite. No es un caso real: la numeración es correlativa dentro del canal.
- **Un 409 no es reintentable**: un albarán facturado requiere una
  intervención humana en el ERP externo, no un reintento.

### Neutras

- La firma de `ErpSalesNoteGateway` cambia: toda implementación del puerto debe
  aportar `delete`. Hoy hay una sola (`WingestSalesNoteGateway`).
- El adaptador `delete` **relee** el estado de facturación dentro de su propia
  transacción y se niega a borrar un albarán facturado (§2.5): es una segunda
  lectura de la misma regla que el caso de uso ya aplicó, no un guard nuevo.

---

## 5. Trazabilidad

- Requisito funcional: **RF-7c** (`docs/requirements/SPEC.md`).
- Documento de seguimiento:
  [`odd/tasks/sales-note-delete.md`](../../../odd/tasks/sales-note-delete.md).

| Comportamiento | Test |
|---|---|
| Albarán existente y no facturado → `gateway.delete` invocado | `DeleteSalesNoteUseCaseTest` (`ExistingNotInvoiced`) |
| Albarán facturado → 409 y **cero** borrado | `DeleteSalesNoteUseCaseTest` (`AlreadyInvoiced`) |
| Albarán inexistente → 404 y **cero** borrado | `DeleteSalesNoteUseCaseTest` (`NotFound`) |
| El caso de uso informa de un albarán inexistente como *no encontrado* y de uno facturado como *facturado* | `DeleteSalesNoteUseCaseTest` (`NotFound`, `AlreadyInvoiced`). El **orden** entre ambos guards no es observable por los tests: un albarán inexistente implica "no facturado", de modo que una implementación invertida también los pasaría |
| El adaptador se niega a borrar un albarán facturado y no borra ni líneas ni cabecera | `WingestSalesNoteGatewayTest` (`Delete`), `WingestSalesNoteGatewayIT` (`Delete`) |
| Contrato HTTP 204 / 409 / 404 / 400 / 401 / 422 | `SalesNoteDeleteControllerTest` |
| Un `DomainException` del caso de uso que no sea un 404 ni un 409 → 422 con `error = validation` | `SalesNoteDeleteControllerTest` (`error branches`) |
| El ejercicio y el número llegan al caso de uso en el orden de la ruta | `SalesNoteDeleteControllerTest` (`happy path`) |
| El mensaje sin serie de la excepción de albarán facturado | `SalesNoteAlreadyInvoicedExceptionTest` |
| El borrado quita exactamente las líneas de la nota y después la cabecera | `WingestSalesNoteGatewayTest` (`Delete`) |
| El borrado de un albarán inexistente no toca nada | `WingestSalesNoteGatewayTest` (`Delete`), `WingestSalesNoteGatewayIT` (`Delete`) |
| Cabecera y líneas ausentes tras el borrado, contra SQL Server real | `WingestSalesNoteGatewayIT` (`Delete`) |
| El borrado de una nota no toca la nota hermana (cabecera y líneas) | `WingestSalesNoteGatewayIT` (`Delete`) |
| Un albarán facturado conserva su cabecera y sus líneas | `WingestSalesNoteGatewayIT` (`Delete`) |
