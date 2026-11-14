# ADR-044: La eliminación del albarán de compra en Wingest

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-07 |
| **Alcance** | `purchase/` — contrato HTTP de `DELETE /api/purchase-notes/{exercise}/{number}`: nuevo comando `DeletePurchaseNoteCommand` (`purchase/application/dto/`), nuevo error sellado `PurchaseNoteDeleteError` (`purchase/application/error/`), nuevo caso de uso `DeletePurchaseNoteUseCase` (`purchase/application/usecase/`), métodos `exists(PurchaseNoteId)` y `delete(PurchaseNoteId)` en `ErpPurchaseNoteGateway` (`purchase/application/ports/`), implementación de ambos en `WingestPurchaseNoteGateway` (`purchase/infrastructure/erp/wingest/gateway/`), unificación de la regla de facturación en `PurchaseNoteBillingStatus.isInvoicedNumber(...)` (`purchase/infrastructure/erp/wingest/repository/`), bean `deletePurchaseNoteUseCase` (`PurchaseNoteDeleteConfiguration`) y adaptador primario `PurchaseNoteDeleteController` (`purchase/infrastructure/http/controller/`). `shared/`, `customer/`, `provider/`, `catalog/` y `sales/`: sin cambios. |
| **Modifica** | No modifica ADR-001 a ADR-043, ni el dominio (`purchase/domain/`), ni el esquema relacional de Wingest, ni las columnas físicas de `albfaccp` / `albfaclp`. **Aplica** ADR-002 §5 (Clean Architecture), ADR-008/ADR-018 (puertos `Erp*Gateway` y selector único `erp.adapter`), ADR-025 (el albarán facturado no se puede deshacer), ADR-026 (dualidad de contadores: `IDCOMPRA` es un identificador técnico, nunca una señal de facturación) y ADR-037 (notación del ejercicio fiscal). |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.2 (bridge stateless, single-caller); [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-008](./ADR-008-erp-gateway-naming-convention.md) (nombre del puerto y del adaptador); [ADR-012](./ADR-012-jpa-upsert-natural-pk.md) (clave natural y escritura); [ADR-025](./ADR-025-estado-facturacion-albaranes-wingest.md) (el albarán facturado es terminal); [ADR-026](./ADR-026-dualidad-contadores-wingest.md) (`IDCOMPRA` no es un contador de dominio); [ADR-036](./ADR-036-eliminacion-albaran-venta-wingest.md) (la gemela de esta ADR en `sales/`); [ADR-037](./ADR-037-notacion-ejercicio-fiscal-wingest.md) (normalización del ejercicio en la infraestructura); [ADR-058](./ADR-058-taxonomia-canonica-de-excepciones-y-contrato-http-global.md) (taxonomía canónica de excepciones, que acaba de sustituir el idioma de esta ADR — §6 E1); [ADR-063](./ADR-063-paridad-estructural-y-de-reglas-de-negocio-albaran-compra-ventas.md) (la paridad de compra con venta, que riches la taxonomía de excepciones y cuya §6 E2 es la enmienda que da origen a §6 E1 de esta ADR); |
| **Enmiendas** | §6 E1 — ADR-063 §6 E2: `purchase` adopta la taxonomía canónica de excepciones de `shared/domain/exception/` (ADR-058) y deja `Result` + error sellado. |
| **Tracking** | [`odd/tasks/purchase-delete-purchase-note.md`](../../../odd/tasks/purchase-delete-purchase-note.md) |

---

## 1. Contexto

### 1.1 El requisito

`RF-8c` (`docs/requirements/SPEC.md`) pide que el bridge **elimine del ERP externo** el
albarán de compra que Datom ha eliminado. Es la gemela de `RF-7c` (ADR-036) en el
lado de las compras.

### 1.2 El síntoma: el bridge sólo sabe sincronizar

`POST /api/purchase-notes/sync` (RF-8) crea o actualiza un albarán de compra. Un
`sync` con el mismo ejercicio y número **reescribe** el documento: las líneas que
el payload ya no lleva se eliminan, pero la cabecera sobrevive con su `IDCOMPRA`,
su `SERFAC` y su estado de facturación. No existe ninguna operación que retire el
documento del ERP externo, de modo que un albarán de compra que Datom ha dado de
baja queda **huérfano** en Wingest.

### 1.3 La cascada existe en el esquema, pero el orden lo fija el adaptador

El DDL real de Wingest (`test-support/src/main/resources/seed/wingest-schema.sql`)
declara la FK `FK_albfaclp_albfaccp` de `albfaclp` (`CAN`, `EJEALB`, `NUMALB`)
hacia `albfaccp` (`CAN`, `EJEALB`, `NUMALB`) **con `ON DELETE CASCADE`**. La cascada
del esquema es una red de seguridad: no sustituye al borrado ordenado, porque
depende del orden en que Hibernate emita los `DELETE` y no garantiza que el
documento desaparezca completo. El modelo JPA tampoco declara cascada
(`PurchaseNoteEntity` no tiene colección de líneas y la relación de
`PurchaseNoteLineEntity` es de sólo lectura, `insertable = false`,
`updatable = false`), de modo que **el orden lo fija el adaptador**.

### 1.4 El guard de facturación ya existe

`PurchaseNoteBillingStatus` proyecta `NUMFAC` / `EJEFAC` / `TOTFAC`, y
`invoiced()` es cierto **sólo** si `NUMFAC > 0`, igual que en `sales` (ADR-025).
`ErpPurchaseNoteGateway.isAlreadyInvoiced(...)` ya la consume desde RF-8.
`RF-8c` **no necesita ninguna consulta ni ninguna proyección nueva** para decidir
si el albarán puede borrarse.

### 1.5 `purchase` no es `sales`: el idioma del signalling

El módulo `sales` expresa los fallos esperados lanzando excepciones de dominio
(`SalesNoteNotFoundException`, `SalesNoteAlreadyInvoicedException`). El módulo
`purchase` no: su caso de uso de sincronización devuelve
`Result<PurchaseNoteId, PurchaseNoteSyncError>` con un **error sellado**, y el
adaptador HTTP traduce ese error a status HTTP mediante el `ResultMapper` de
`shared`. `RF-8c` hereda el idioma del módulo en el que vive.

> **Enmendado** por ADR-063 §6 E2 — ver §6 E1 de esta ADR: `purchase` adopta la
> taxonomía canónica de excepciones de `shared/domain/exception/` y deja `Result`
> + error sellado.

---

## 2. Decisión

### 2.1 D1 — El endpoint es `DELETE /api/purchase-notes/{exercise}/{number}`

El albarán de compra se identifica por su **clave natural**: el canal `B`, el
ejercicio y el número. La serie de facturación (`SERFAC`) **no** interviene en la
ruta: es un atributo de la fila, no parte de su identidad (misma razón que
ADR-036 §2.2). Por eso el camino tiene **dos** segmentos y no tres.

| Respuesta | Cuándo |
|---|---|
| **204** | El albarán existía y no estaba facturado: se ha eliminado |
| **400** `validation` | El ejercicio o el número no son valores admitidos |
| **401** | Token Bearer ausente o inválido (ruta autenticada por `SecurityConfig`) |
| **404** `not_found` | El albarán no existe en el ERP externo |
| **409** `already_invoiced` | El albarán existe y ya está facturado |
| **422** `validation` | Un `DomainException` del caso de uso que no sea un 404 ni un 409 |

El cuerpo de error es el que ya usa el módulo `purchase`:
`{"error": "<código>", "message": "<mensaje>"}`.

El mensaje del 409 se construye **reutilizando**
`PurchaseNoteAlreadyInvoicedException`, de modo que el texto del 409 de borrado y
el del 409 de sincronización son idénticos (mismo criterio que ADR-038 en
`sales`).

### 2.2 D2 — El idioma del signalling es `Result<Void, PurchaseNoteDeleteError>`

La eliminación **no tiene contenido de retorno**: el camino feliz vale `Void`. El
error es un tipo sellado con dos casos, `NotFound` y `AlreadyInvoiced`, ambos
portando el `PurchaseNoteId` afectado.

Se descarta la alternativa de `sales` (excepciones de dominio) porque el módulo
`purchase` ya fijó el idioma `Result` + error sellado en RF-8, y abrir una segunda
vía de signalling en el mismo módulo obligaría a mantener dos mapeos de errores
HTTP en paralelo. El `ResultMapper` de `shared` —que ya tiene una sobrecarga con
`Supplier` para el cuerpo del camino feliz— sirve el 204 sin cuerpo.

El caso de uso **no** lanza excepciones por los fallos esperados: devuelve
`Result.Error`. La excepción `PurchaseNoteAlreadyInvoicedException` se conserva
únicamente para el guard defensivo del adaptador (§2.5), que es un guard de
integridad y no un resultado de negocio.

> **Enmendado** por ADR-063 §6 E2 — ver §6 E1 de esta ADR: el idioma del
> signalling pasa de `Result` + error sellado a las excepciones canónicas.

### 2.3 D3 — El orden de los guards: 404 antes que 409

`DeletePurchaseNoteUseCase` comprueba **primero** la existencia y **después** el
estado de facturación:

```
gateway.exists(id)
  → falso         ⇒ PurchaseNoteDeleteError.NotFound       ⇒ 404 not_found
gateway.isAlreadyInvoiced(id)
  → verdadero     ⇒ PurchaseNoteDeleteError.AlreadyInvoiced ⇒ 409 already_invoiced
  → falso         ⇒ gateway.delete(id)                      ⇒ 204
```

El orden no es arbitrario: una fila **ausente** no tiene `NUMFAC` que leer, de
modo que `isAlreadyInvoiced` devuelve `false` para ella. Informar como "ya
facturado" de un albarán que no existe sería un hecho falso, y el 404 es la
respuesta honesta. Es el mismo criterio que ADR-036 §2.3, con el mecanismo
invertido: allí el estado venía de una única proyección; aquí la existencia y el
estado son dos consultas distintas.

El caso de uso **no** borra nada cuando cualquiera de los dos guards falla: el
`delete` del puerto no se invoca jamás en el camino de error.

### 2.4 D4 — El borrado es en cascada: líneas → `flush` → cabecera

`WingestPurchaseNoteGateway.delete(...)` borra en este orden:

1. Lee la cabecera (`albfaccp`) por su clave natural; si no existe, no borra
   nada (borrado idempotente).
2. Relee el estado de facturación y se niega a borrar si el albarán ya está
   facturado (§2.5).
3. Lee las líneas de la nota (`albfaclp`) por su clave natural.
4. Si hay líneas, las borra (`deleteAll`) y **vacía la escritura** (`flush`).
5. Borra la cabecera (`albfaccp`).

El `flush` intermedio no es un detalle de estilo: es la **garantía** de que las
filas de línea llegan a la base de datos **antes** de que se intente borrar la
fila de cabecera. Sin él, Hibernate podría emitir el `DELETE` de `albfaccp` antes
que el de `albfaclp` y la FK lo rechazaría. Las dos operaciones ocurren dentro de
la **misma transacción** (`@Transactional` en el adaptador): o se borra todo o no
se borra nada.

La operación es **idempotente**: borrar un albarán que no existe no toca filas ni
lanza excepciones. La política del 404, en cambio, vive en el caso de uso (§2.3),
que es quien conoce el contrato de error de la capacidad.

### 2.5 D5 — El guard de facturación vive en el caso de uso, y el adaptador lleva su propia relectura

La regla —un albarán facturado no se deshace— vive en
`DeletePurchaseNoteUseCase`, que consulta el estado
(`isAlreadyInvoiced`) antes de pedir el borrado. Pero esa consulta y el borrado
**no** son la misma transacción: entre ambas, Wingest puede facturar el albarán.
Por eso `WingestPurchaseNoteGateway.delete(...)` **relee el estado de
facturación dentro de su propia transacción de escritura** y, si `NUMFAC > 0`,
lanza `PurchaseNoteAlreadyInvoicedException` **sin borrar nada**.

Los dos guards **coexisten**: el del caso de uso produce el 409 del contrato HTTP
y el del adaptador impide el borrado por la vía que no pasa por él. El adaptador
lanza la excepción y el controlador la traduce a 409, de modo que **las dos
puertas al 409 devuelven el mismo texto**.

### 2.6 D6 — Una sola definición de "facturado"

La regla "`NUMFAC > 0` significa facturado" vive **exclusivamente** en
`PurchaseNoteBillingStatus`, la proyección que ya existía. La clase expone el
método estático `isInvoicedNumber(Integer)`, que es la **única** comparación
`> 0` sobre un número de factura del módulo `purchase`, y el método de instancia
`invoiced()` delega en él.

**Todos** los lectores de `NUMFAC` pasan por esa definición:

- el guard del caso de uso (`isAlreadyInvoiced`), a través de la proyección
  leída por la clave natural;
- la relectura del adaptador (`delete`), a través de la misma proyección;
- el guard defensivo del `update` del adaptador, que antes comparaba `> 0` en
  línea sobre el campo de la entidad y ahora llama a `isInvoicedNumber`.

El adaptador extrajo además un helper privado `billingStatus(PurchaseNoteId)` que
devuelve la proyección leída por la clave natural, y **las dos** consultas de
estado de facturación —la del caso de uso y la relectura del adaptador— pasan por
ese helper. No hay una segunda proyección, ni una segunda consulta con un `@Query`
propio.

La diferencia con `sales` (que lee el campo de la entidad ya cargada) es
deliberada: la proyección es la **única** fuente de la regla y el helper la
centraliza. El coste es una consulta extra por borrado.

> Nota de alcance: el módulo `sales` conserva **su propia** duplicación (dos
> comparaciones `> 0` en línea junto a `SalesNoteBillingStatus.invoiced()`). Esta
> ADR no lo corrige —`sales/` está fuera de su alcance— y queda como limpieza
> propia.

### 2.7 D7 — La normalización del ejercicio ocurre en un único punto

El VO `Exercise` (en `shared/`) conserva el valor **tal cual**, con dos o con
cuatro dígitos (ADR-037). La conversión a la forma de dos dígitos con que
Wingest almacena el ejercicio fiscal ocurre **sólo** en la infraestructura, en
`PurchaseNoteIdentificationMapper.toStoredExercise(...)` (`valor % 100`).

En el camino de borrado esa normalización se aplica en **las dos** consultas
del adaptador (la de existencia y la de facturación) y en **la** de las líneas,
siempre con el mismo valor. Un ejercicio de cuatro dígitos (`2026`) busca la fila
con `EJEALB = 26`; un ejercicio de dos dígitos (`26`) busca la misma fila. No
hay ninguna consulta de reserva ni ningún fallback: la tabla siempre guarda dos
dígitos.

Un ejercicio **sintácticamente válido** cuya nota no existe es un **404**, nunca
un 400 (ADR-037 §4). Un ejercicio de tres dígitos (ni dos ni cuatro) es un **400**
y el caso de uso **no** se invoca.

### 2.8 D8 — El borrado no toca los contadores

`IDCOMPRA` es un **identificador técnico** de Wingest, no un contador de dominio:
lo asigna el puente con `nextPurchaseId` y no significa nada para Datom
(ADR-026). `NUMALBCLI` y `NUMALBPRO` son contadores de **dominio** propiedad de
Datom, que sólo se avanzan (`ensureAndAdvance` / `advanceIfGreater`).

Eliminar un albarán **no** libera ni avanza ningún contador: ni `IDCOMPRA`, ni
`NUMALBCLI`, ni `NUMALBPRO`, ni el bloque de `IDLINEA`. Los identificadores
técnicos de Wingest no se devuelven al pool, porque ese pool no existe; los
contadores de dominio sólo avanzan.

### 2.9 D9 — Configuración propia, condicionada a un solo puerto

`PurchaseNoteConfiguration` está condicionada a los **cuatro** puertos ERP del
módulo (`ErpPurchaseNoteGateway`, `ErpPurchaseProviderReferenceGateway`,
`ErpPurchasePaymentMethodReferenceGateway`, `ErpPurchaseProductReferenceGateway`;
los tres últimos se renombraron por ADR-048 §2.6 D6), porque los
tres adaptadores de referencia todavía no existen y publicaría el caso de uso de
sincronización en un bean dormido.

El borrado sólo necesita `ErpPurchaseNoteGateway`. Por eso su bean vive en
`PurchaseNoteDeleteConfiguration`, condicionada a **ese único puerto**, y su
controller a la misma condición: el endpoint aparece en cuanto el adaptador
Wingest existe y desaparece cuando falta. Es el mismo criterio que
`SalesNoteConfiguration` en `sales` (ADR-036).

---

## 3. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| **Lanzar excepciones de dominio, como `sales`** | El módulo `purchase` ya fijó el idioma `Result` + error sellado en RF-8. Adoptar excepciones obligaría a mantener dos mapeos de error HTTP en paralelo en el mismo módulo, y el `ResultMapper` de `shared` quedaría sin uso en la ruta de borrado. |
| **Un único método de estado (`findNoteStatus`) como en `sales`** | El puerto de `purchase` ya expone `isAlreadyInvoiced`, que consume la proyección existente. Añadir un método de estado *compuesto* duplicaría ese conocimiento en el puerto y obligaría a la aplicación a interpretarlo, que es exactamente lo que el caso de uso debe decidir por sí mismo. Dos métodos de una sola pregunta cada uno (`exists`, `isAlreadyInvoiced`) dejan la política en la aplicación. |
| **Dejar que la cascada `ON DELETE CASCADE` del DDL resuelva el borrado** | La cascada depende del orden en que Hibernate emita los `DELETE` y no garantiza que el documento desaparezca completo. El borrado ordenado es explícito y determinista; la cascada queda como red de seguridad. |
| **Borrar la cabecera primero y las líneas después** | La FK de `albfaclp` a `albfaccp` lo prohíbe: el primer `DELETE` falla por integridad referencial. |
| **Dejar que la cascada de JPA resuelva el orden** | El modelo no declara cascada: `PurchaseNoteEntity` no tiene colección de líneas y la relación de `PurchaseNoteLineEntity` es de sólo lectura. |
| **Un `DELETE` idempotente que responde 204 aunque el albarán no exista** | Ocultaría el error de Datom: un borrado de un albarán inexistente en Wingest es un **404**, no un éxito silencioso. La idempotencia se conserva **dentro** del adaptador, no en el contrato HTTP. |
| **Devolver 422 en lugar de 409 para el albarán facturado** | El conflicto no es un error de validación del payload, sino un estado del ERP externo: el recurso existe y no puede pasar al estado pedido. `409` es el código correcto, y es el que ya usa RF-8 para el mismo hecho. |
| **Validar el albarán facturado en el controlador** | La regla pertenece al caso de uso: el controlador sólo traduce el resultado del caso de uso a status HTTP. |
| **Devolver 200 con el albarán eliminado rehidratado** | El borrado no tiene contenido: la respuesta es 204 sin cuerpo, igual que en `sales` (ADR-036 §2.1). |

---

## 4. Consecuencias

### Positivas

- **Datom puede propagar su eliminación**: el albarán de compra desaparece de
  Wingest con sus líneas, y no queda ningún documento huérfano.
- **El idioma del módulo es uniforme**: los dos casos de uso de `purchase`
  (sincronizar y eliminar) devuelven `Result` con un error sellado, y el
  adaptador HTTP traduce los dos con el mismo `ResultMapper`.
- **El guard de facturación tiene una sola definición**: la proyección
  `PurchaseNoteBillingStatus` y su `invoiced()` son la única autoridad sobre
  qué es un albarán facturado.
- **El borrado es atómico**: cabecera y líneas se borran en la misma
  transacción, o no se borra ninguna.
- **El endpoint despierta antes que el de sincronización**: al condicionarse a un
  solo puerto, el borrado está disponible en cuanto existe el adaptador Wingest,
  sin esperar a los tres adaptadores de referencia.

### Negativas / costes

- **Una consulta de existencia extra** por cada borrado (`exists`): es el precio
  de un 404 honesto, que exige distinguir "no existe" de "no facturado".
- **Una consulta de facturación extra** por cada borrado: el adapter relee el
  estado dentro de su propia transacción (§2.6), que es el precio de la
  revalidación.
- **El albarán borrado no se puede recuperar**: el bridge no guarda copia de
  ningún documento (ADR-001 §2.2). La re-creación pasa por un nuevo `sync`.
- **Un 409 no es reintentable**: un albarán facturado requiere una
  intervención humana en el ERP externo, no un reintento.
- **El módulo `purchase` sigue sin capa de IT**: la cascada contra SQL Server
  real está verificada por el esquema (`ON DELETE CASCADE` en
  `wingest-schema.sql`) y por el slice JPA (que **sí** genera la FK), pero no
  por un IT end-to-end como el de `sales`.

### Neutras

- La firma de `ErpPurchaseNoteGateway` cambia: toda implementación del puerto
  debe aportar `exists` y `delete`. Hoy hay una sola
  (`WingestPurchaseNoteGateway`).
- El adaptador `delete` **relee** el estado de facturación dentro de su propia
  transacción y se niega a borrar un albarán facturado (§2.5): es una segunda
  lectura de la misma regla que el caso de uso ya aplicó, no un guard nuevo.

---

## 5. Trazabilidad

- Requisito funcional: **RF-8c** (`docs/requirements/SPEC.md`).
- Documento de seguimiento:
  [`odd/tasks/purchase-delete-purchase-note.md`](../../../odd/tasks/purchase-delete-purchase-note.md).

| Comportamiento | Test |
|---|---|
| Albarán existente y no facturado → `gateway.delete` invocado y `Result.Ok` | `DeletePurchaseNoteUseCaseTest` (`ExistingNotInvoiced`) |
| Albarán facturado → `AlreadyInvoiced` y **cero** borrado | `DeletePurchaseNoteUseCaseTest` (`AlreadyInvoiced`) |
| Albarán inexistente → `NotFound` y **cero** borrado | `DeletePurchaseNoteUseCaseTest` (`NotFound`) |
| El guard de facturación no se consulta cuando la nota no existe (el 404 precede al 409) | `DeletePurchaseNoteUseCaseTest` (`NotFound`) |
| La identidad entregada al gateway es la construida con ejercicio y número | `DeletePurchaseNoteUseCaseTest` (`ExistingNotInvoiced`) |
| El adaptador consulta la existencia por la clave natural con el ejercicio de dos dígitos | `WingestPurchaseNoteGatewayTest` (`exists`), `WingestPurchaseNoteGatewaySliceTest` (`exists`) |
| El adaptador borra las líneas, las vacía y **después** borra la cabecera — el orden lo afirma un `InOrder`, no tres `verify` sueltos | `WingestPurchaseNoteGatewayTest` (`delete`), `WingestPurchaseNoteGatewaySliceTest` (`delete`, por la FK que genera el slice) |
| El adaptador no borra nada cuando la nota no existe | `WingestPurchaseNoteGatewayTest` (`delete`) |
| El adaptador se niega a borrar un albarán facturado y no borra ni líneas ni cabecera | `WingestPurchaseNoteGatewayTest` (`delete`), `WingestPurchaseNoteGatewaySliceTest` (`delete`) |
| El borrado no consume ni el identificador de compra, ni el contador de albaranes, ni el bloque de identificadores de línea | `WingestPurchaseNoteGatewayTest` (`delete`) |
| Cabecera y líneas ausentes tras el borrado | `WingestPurchaseNoteGatewaySliceTest` (`delete`) |
| Un albarán facturado conserva su cabecera y sus líneas | `WingestPurchaseNoteGatewaySliceTest` (`delete`) |
| Contrato HTTP 204 / 404 / 409 / 400 / 401 | `PurchaseNoteDeleteControllerTest` |
| Un `DomainException` del caso de uso que no sea un 404 ni un 409 → 422 con `error = validation` | `PurchaseNoteDeleteControllerTest` (`error branches`) |
| La excepción del guard defensivo del adaptador → 409 | `PurchaseNoteDeleteControllerTest` (`error branches`) |
| El ejercicio y el número llegan al caso de uso tal como se escribieron | `PurchaseNoteDeleteControllerTest` (`happy path`) |
| La regla de facturación tiene una única definición y la cumple también el `update` | `WingestPurchaseNoteGatewayTest` (`save`), `WingestPurchaseNoteGatewaySliceTest` (`save`) |

---

## 6. Enmiendas

### 6.1 E1 — ADR-063 §6 E2: `purchase` adopta la taxonomía canónica de excepciones

> **Enmienda:** §1.5 (el idioma del signalling:
> `Result<PurchaseNoteId, PurchaseNoteSyncError>`) y §2.2 D2 (el idioma
> `Result<Void, PurchaseNoteDeleteError>`). **No cambia** §2.1 D1 (la ruta y la tabla
> de respuestas), §2.3 D3 (el orden de los guards 404 → 409 → borrado), §2.4 D4 (el
> borrado en cascada: líneas → `flush` → cabecera), §2.5 D5 (la doble puerta al
> 409), §2.6 D6 (la definición única de "facturado"), §2.7 D7 (la normalización
> del ejercicio), §2.8 D8 (los contadores), §2.9 D9 (la configuración condicionada
> a un solo puerto), ni el cuerpo de error `ErrorResponse(error, message)`.

**Decisión enmendada.** El albarán de compra deja de señalizar con `Result` + error
sellado y pasa a señalizar con la **taxonomía canónica de excepciones** de
`shared/domain/exception/` (ADR-058), exactamente como `sales`:

| Situación | Excepción canónica | HTTP | Código |
|---|---|---|---|
| Ya facturado | `ConflictException` | 409 | `already_invoiced` |
| No existe | `NotFoundException` | 404 | `not_found` |
| Referencia ausente (proveedor, forma de pago, artículo) | `MissingReferenceException` | 422 | código propio |
| Invariante de negocio violada | `DomainException` | 422 | `validation` |
| Payload malformado | `MalformedPayloadException` | 400 | `validation` |
| Fallo técnico del ERP | `TechnicalFailureException` | 503 | `technical_error` |

Los vocabularios sellados `PurchaseNoteSyncError` y `PurchaseNoteDeleteError`
**desaparecen** de la capa de aplicación, y con ellos la escalera de traducción a
HTTP que ADR-050 §6 levantó y que ADR-058 sustituyó por el `GlobalExceptionHandler`
global de `shared/infrastructure/http/`. Los dos casos de uso de `purchase`
—sincronizar y eliminar— dejan de devolver `Result` y lanzan.

**Por qué.** ADR-044 §2.2 justificó el idioma `Result` en "el módulo `purchase` ya
fijó el idioma `Result` + error sellado en RF-8". Eso fue verdad en su momento, pero
dejó a los dos módulos con **dos vocabularios** para el **mismo** evento de
negocio —"el albarán ya está facturado"—, con dos formas de expresarlo y dos
caminos de traducción al HTTP. ADR-058 ya construyó la taxonomía canónica y el
mapeo global; esta enmienda la aplica a `purchase` y elimina la duplicación. Es la
§6 E2 de ADR-063: la paridad entre el albarán de compra y el de venta incluye el
**idioma de los errores**, no sólo la forma del documento.

**Consecuencia.** El **contrato HTTP de error no cambia**: sigue siendo
`ErrorResponse(error, message)`, con los mismos códigos y los mismos status; lo
que cambia es la **expresión interna** del fallo, que pasa a ser una excepción
canónica y a traducirse en el `GlobalExceptionHandler` global, igual que en
`sales`. La **doble puerta al 409** (§2.5) se conserva íntegra: el guard del caso
de uso y el guard defensivo del adaptador siguen produciendo el mismo texto, y el
orden de los guards 404 → 409 → borrado (§2.3) sigue siendo el que se aplica.
