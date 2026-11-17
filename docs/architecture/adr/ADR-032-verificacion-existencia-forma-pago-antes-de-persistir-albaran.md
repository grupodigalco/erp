# ADR-032: Verificación de la existencia de la forma de pago en Wingest antes de persistir un albarán de venta

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-02 |
| **Alcance** | `sales/` — regla de negocio en `SyncSalesNoteUseCase`, `SalesNotePaymentMethodNotFoundException` y `SalesNotePaymentMethodLookupException`, mapeo HTTP 422 `payment_method_not_found` en `SalesNoteSyncController`, y firma del puerto `ErpSalesNoteGateway.create` / `update` (`sales/note/application/ports/`). `sales/` — refactor de `WingestSalesNoteGateway`: se elimina la resolución de la forma de pago y la dependencia de `ErpPaymentMethodGateway`. `shared/` — sin cambios: se reutiliza su API pública `LocatePaymentMethodUseCase`. |
| **Modifica** | No modifica ADR-001 a ADR-031, ni el esquema de Wingest, ni las columnas físicas. **Aplica** ADR-005 §6 y ADR-023 (la proyección es el contrato de salida de la capacidad, en la capa `application` del módulo que la posee), ADR-022 (la referencia de forma de pago viaja como proyección hasta la capa de persistencia), ADR-025 (guard de albarán facturado previo a la escritura) y ADR-028 (traducción única de la forma de pago en `shared/`). |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.2 (bridge stateless, single-caller); [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) §6 (criterio de ≥ 2 módulos) y §"Reference-data projections"; [ADR-013](./ADR-013-customer-sync-use-case-orchestration.md) (orquestación en el caso de uso); [ADR-022](./ADR-022-payment-method-reference-projection-to-persistence.md) (la proyección viaja hasta la persistencia); [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md) §2.1; [ADR-025](./ADR-025-estado-facturacion-albaranes-wingest.md) (guard de albarán facturado previo a la escritura); [ADR-028](./ADR-028-unificacion-mapeo-formas-pago-wingest.md) (traductor único y nombre de dominio desde la descripción del catálogo); [ADR-031](./ADR-031-verificacion-existencia-cliente-antes-de-persistir-albaran.md) §1.4 (la forma de pago quedaba fuera de alcance "con su propio ADR"); [ADR-066](./ADR-066-verificacion-canonicalizacion-codigo-postal-envio-albaran-venta.md) (el mismo patrón de guard y de proyección para el código postal de la dirección de envío); |
| **Tracking** | [`odd/tasks/sales-note-payment-method-existence-check.md`](../../../odd/tasks/sales-note-payment-method-existence-check.md) |

---

## 1. Contexto

### 1.1 La regla de negocio

Al sincronizar un albarán de venta (`RF-7`), el bridge debe comprobar que la
forma de pago que transporta la nota **existe en el catálogo `forpag` de
Wingest** antes de persistir la cabecera (`albfacca`) y sus líneas
(`albfacli`).

Si la sincronización de la forma de pago falló en Datom y quedó pendiente, el
albarán llegaría con un nombre de forma de pago que no existe en el ERP
externo: el bridge crearía un albarán **huérfano**, sin código de forma de
pago, que ningún proceso de facturación podría resolver. La regla es de
**integridad referencial**, igual que la del cliente (ADR-031): el fallo debe
abortar la sincronización con **422** y no dejar escritura parcial.

### 1.2 El síntoma: una resolución silenciosa

La resolución de la forma de pago vivía en la **infraestructura**, dentro de
`WingestSalesNoteGateway.resolvePaymentMethod`, invocada tanto en `create`
como en `update`:

```java
return paymentMethodGateway.findByName(name).orElse(null);
```

El `.orElse(null)` convertía "la forma de pago no existe" en "la forma de pago
es `null`". El `.orElse(null)` **no es** un fallo: es la ausencia de un código.
El albarán se persistía en `albfacca` con `forpag` vacío y las líneas se
escribían en `albfacli` sin ninguna objeción. No había 422, ni error, ni
trazabilidad: sólo una fila huérfana.

### 1.3 Por qué la fila huérfana no es recuperable

Un `forpag` vacío no es un dato que el proceso de facturación pueda
reconstruir. Las **condiciones de cobro** (`NUMPAG`, `PRIPAG`, `ENTPAG`,
`DIAPAG1`, `DIAPAG2`) las conoce Datom en el momento de la sincronización, y
el ERP externo no puede inferirlas a posteriori desde un `forpag` vacío: la
información se perdió en el momento de la escritura. A diferencia de un
nombre de agente comercial o de una descripción, la ausencia del código de
forma de pago es **irrecuperable aguas abajo**.

### 1.4 El precedente que sí había que imitar

`shared/` ya era el dueño del catálogo `forpag` y ya publicaba el contrato
adecuado: `LocatePaymentMethodUseCase.locate(name)` devuelve un
`Result<PaymentMethodProjection, PaymentMethodError>` cuyo error sellado
distingue tres casos (`PaymentMethodError.NotFound`, `.Validation` y
`.Technical`). `customer/` ya consumía ese caso de uso en
`SyncCustomerUseCaseImpl` y traducía el `NotFound` a un 422 equivalente.

`sales` **bordeaba** ese contrato: hacía su propia consulta al gateway de
`shared` desde la capa de infraestructura y descartaba el error. La deuda era
explícita: ADR-031 §1.4 identificó la forma de pago como "el precedente que
**NO** hay que imitar" y la declaró fuera de alcance *"con su propio ADR"*.
Esta ADR es ese ADR: la última resolución silenciosa queda cerrada.

---

## 2. Decisión

### 2.1 D1 — La forma de pago se valida en la capa de aplicación

`SyncSalesNoteUseCase` inyecta la **interfaz pública** de `shared`
`com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase` y
resuelve la forma de pago **antes** de persistir, con el mismo patrón que
ADR-031 usa con el cliente: `sales` consume la API pública de `application` de
otro módulo, nunca su paquete `infrastructure`.

La resolución devuelve la `PaymentMethodProjection` completa, que **viaja
desde la capa de aplicación hasta la capa de persistencia** tal y como fija
ADR-022 para `customer/`: el `forpag` que se escribe es
`PaymentMethodProjection.paymentMethodCode()`, sin ninguna traducción
adicional.

### 2.2 D2 — El gateway no consulta el catálogo

`WingestSalesNoteGateway` pierde la dependencia de `ErpPaymentMethodGateway` y
`resolvePaymentMethod` desaparece: el gateway es un *thin persistence adapter*
(ADR-013/ADR-014) y no resuelve referencias. La firma del puerto cambia:

```java
// sales/note/application/ports/ErpSalesNoteGateway.java
void create(SalesNote note, PaymentMethodProjection paymentMethod);

void update(SalesNote note, PaymentMethodProjection paymentMethod);
```

Es exactamente la forma de ADR-022 §2.1, aplicada al albarán de venta. Ningún
mapper necesitó cambios: `SalesNoteEntityMapper.toEntity(note, projection,
idVenta)` y `updateEntity(entity, note, projection)` ya recibían la
proyección; sólo cambia quién la produce.

### 2.3 D3 — Los tres guards pre-persist y su orden

El caso de uso valida en este orden, y **solo después** escribe:

1. **Albarán ya facturado** (ADR-025) → `409 already_invoiced`. Se mantiene
   primero: es un hecho terminal sobre la nota y su comportamiento observable
   no cambia.
2. **Existencia del cliente** (ADR-031) → `422 customer_not_found`.
3. **Existencia de la forma de pago** (esta ADR) → `422
   payment_method_not_found`.
4. `create` / `update` en el ERP externo.

La comprobación aplica **igual en alta y en actualización**: en ambos casos
la nota persistida apuntaría a una forma de pago inexistente.

### 2.4 D4 — Taxonomía del error del catálogo

El error sellado `PaymentMethodError` se traduce **exhaustivamente** en el
caso de uso; cada variante tiene un destino distinto:

| `PaymentMethodError` | Significado | Excepción en `sales` | HTTP |
|---|---|---|---|
| `NotFound(name)` | La forma de pago no existe en el catálogo | `SalesNotePaymentMethodNotFoundException` (extiende `DomainException`) | **422** `payment_method_not_found` |
| `Validation(message)` | El nombre enviado no es una entrada admisible para el catálogo | `InvalidSalesNoteValueException` (extiende `DomainException`) | **422** `validation` |
| `Technical(message)` | El catálogo no se pudo leer: avería del ERP externo | `SalesNotePaymentMethodLookupException` (**no** es `DomainException`) | error de servidor (nunca 422) |

### 2.5 D5 — `Technical` no es una `DomainException`

`SalesNotePaymentMethodLookupException` extiende `RuntimeException` y **no**
`DomainException`, de forma deliberada.

El controlador de `sales` traduce **toda** `DomainException` a
`422 validation`. Si la avería del catálogo se modelara como
`DomainException`, una caída de `forpag` se reportaría a Datom como un error
de cliente: Datom marcaría el albarán como no sincronizable por un motivo
que no es suyo, y el operario buscaría un problema de datos donde hay un
problema de infraestructura.

`customer/` dibuja exactamente la misma distinción: `CustomerSyncError.TechnicalError`
se traduce a **HTTP 503** (`CustomerController`), no a 422. La diferencia es
sólo de transporte: `sales` no tiene todavía un `503` publicado, de modo que
la avería sale como error de servidor por el camino por defecto del
framework, que es el resultado correcto.

### 2.6 D6 — La forma de pago ausente no es un error

La forma de pago es **opcional** en el contrato DTO. Un albarán que no
transporta forma de pago:

- **no** es un error,
- **no** consulta el catálogo (`resolvePaymentMethod` devuelve `null` sin
  llamar a `LocatePaymentMethodUseCase`),
- entrega una **proyección ausente** a la capa de persistencia.

La proyección ausente conserva el significado que le daba ADR-028 §2.3: en
un `create` se escribe un `forpag` vacío; en un `update` **se preserva el
código ya almacenado**. Es decir, la proyección ausente significa "el albarán
no transporta forma de pago", nunca "el nombre no existe". La distinción
entre *ausente* y *no existente* es la diferencia entre un 422 y un
comportamiento válido.

### 2.7 D7 — Contrato HTTP

`SalesNotePaymentMethodNotFoundException` extiende `DomainException` y el
controlador la captura **antes** del `catch (DomainException)` genérico, para
devolver **422** con el código de error **`payment_method_not_found`** — el
mismo patrón que el `409 already_invoiced` y el `422 customer_not_found` ya
existentes. El mensaje de la excepción es
`Payment method '<name>' does not exist in the external ERP`, y el
`@ApiResponse` 422 documenta los tres códigos de rechazo de regla de negocio.

---

## 3. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| **Mantener la resolución en la infraestructura y fallar allí** (precedente de la forma de pago, invertido) | La infraestructura no puede abortar con un 422 de dominio sin duplicar la validación en la capa HTTP; además, un fallo de persistencia en `albfacca`/`albfacli` es un **500**, no un rechazo de negocio: Datom recibiría un error de servidor y el albarán no quedaría marcado como rechazado. La garantía de "no se escribe nada" se cumpliría sólo por accidente (el orden de las escrituras), no por diseño. |
| **Escribir el albarán con `forpag` vacío y que la facturación lo marque más tarde** | Las condiciones de cobro las conoce Datom y no son recuperables desde un `forpag` vacío (§1.3): la información se pierde en el momento de la escritura. El rechazo tardío no es un rechazo: es una corrupción silenciosa. |
| **Validar en el controlador** | La regla pertenece al caso de uso, igual que los guards de facturación (ADR-025) y de cliente (ADR-031). El controlador sólo traduce excepciones; si el guard viviera allí, el IT de `sales` no probaría la regla y `update`/`create` quedarían sin cubrir. |
| **Modelar `Technical` como `DomainException`** | El `catch (DomainException)` genérico lo degradaría a `422 validation`: una avería del ERP externo se reportaría como un error del payload (§2.5). |
| **Caché de la existencia de la forma de pago** | Una forma de pago puede borrarse del catálogo; una caché abriría la puerta al albarán huérfano que la regla quiere impedir. Es el mismo argumento que ADR-031 descarta para el cliente. |
| **Un puerto propio en `sales/` (`LocateSalesPaymentMethodPort`)** | El guard de arquitectura de `sales` exige que toda interfaz de `application/ports/` se llame `Erp*Gateway`, nombre reservado para puertas a un ERP. La capacidad ya tiene dueño y contrato en `shared/` (ADR-005 §6: la consumen `customer/`, `provider/` y `sales/`). |

---

## 4. Consecuencias

**Positivas**

- Ningún albarán huérfano por forma de pago puede persistirse: el 422 corta
  antes de `create`/`update`, y el IT lo comprueba contra MSSQL real (cero
  filas en `albfacca` **y** en `albfacli`).
- `sales` deja de depender de `ErpPaymentMethodGateway`: la resolución del
  catálogo ocurre una sola vez, en la capa que puede rechazar la operación.
- La semántica de ADR-028 se conserva intacta: la proyección ausente sigue
  significando "el albarán no transporta forma de pago".
- El albarán no facturado con forma de pago inválida y el albarán con cliente
  inexistente se rechazan con códigos distintos y accionables.

**Negativas / costes**

- **Cambia la firma de un puerto**: `ErpSalesNoteGateway.create` / `update`
  reciben `PaymentMethodProjection`. El radio de impacto es el módulo `sales/`
  (el puerto tiene una sola implementación, `WingestSalesNoteGateway`) y sus
  tests (tres clases de gateway, el IT del caso de uso y el IT del gateway).
- `sales` consume ahora **dos** APIs públicas de otros módulos:
  `LocateCustomerUseCase` (de `customer/`, ADR-031) y `LocatePaymentMethodUseCase`
  (de `shared/`). Ninguna de las dos es `shared/infrastructure` ni
  `customer/infrastructure`: la regla de dirección de dependencias se
  mantiene.
- Una consulta al catálogo `forpag` por sincronización de albarán que
  transporta forma de pago: el **mismo número** de consultas que antes (la
  hacía el gateway), pero ahora en la capa que puede rechazar la operación. Es
  el mismo coste que ya asume ADR-031 con `clientes`, a cambio de una garantía
  que antes no existía.
- El `app` necesita el bean real `locatePaymentMethodUseCase` de
  `SharedConfiguration`; un contexto de test construido a mano debe
  registrarlo o cargar la configuración real.

---

## 5. Trazabilidad

- Requisito funcional: **RF-7** (`docs/requirements/SPEC.md`), criterio de
  aceptación nuevo: *THE ERP SHALL verify that the payment method of the
  Delivery Note exists in the External ERP before creating or updating it; IF
  the payment method does not exist, THE ERP SHALL return an error with the
  reason and SHALL NOT persist the Delivery Note nor its lines*.
- Documento de seguimiento:
  [`odd/tasks/sales-note-payment-method-existence-check.md`](../../../odd/tasks/sales-note-payment-method-existence-check.md).

| Comportamiento | Test |
|---|---|
| Forma de pago inexistente → se aborta y el gateway no se invoca | `SyncSalesNoteUseCaseTest` (`PaymentMethodExistence`) |
| Forma de pago existente → `create`/`update` reciben la proyección resuelta | `SyncSalesNoteUseCaseTest` (`PaymentMethodExistence`) |
| Orden de los guards (409 → 422 cliente → 422 forma de pago) | `SyncSalesNoteUseCaseTest` (`PaymentMethodExistence`) |
| Contrato HTTP 422 `payment_method_not_found` | `SalesNoteSyncControllerTest` |
| Cero filas en `albfacca` y en `albfacli` con una forma de pago inexistente | `SyncSalesNoteUseCaseIT` |
| `forpag = "00"` persistido con una forma de pago sembrada en el catálogo | `SyncSalesNoteUseCaseIT` |
| El gateway no consulta el catálogo de formas de pago | `WingestSalesNoteGatewayTest`, `WingestSalesNoteGatewaySliceTest`, `WingestSalesNoteGatewayIT` |
