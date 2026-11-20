# ADR-066: Verificación y canonicalización del código postal de la dirección de envío del albarán de venta contra el catálogo de Wingest

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-16 |
| **Alcance** | `sales/` — regla de negocio en `SyncSalesNoteUseCase`, colaborador nuevo `SalesNotePostalCodeResolver`, excepciones `SalesNotePostalCodeNotFoundException` (422 `postal_code_not_found`) y `SalesNotePostalCodeLookupException` (503 `technical_error`), propagación de `PostalCodeProjection` por el puerto `ErpSalesNoteGateway.create` / `update`, escritura de `albfacca.CODPOSENV` desde `SalesNoteShippingMapper`, mapeo HTTP 422 en `SalesNoteSyncController` y bean `SalesNotePostalCodeResolver` en `SalesNoteConfiguration`. `shared/` — sin cambios: se reutiliza su API pública `LocatePostalCodeUseCase` y su política por país (ADR-016, ADR-017). |
| **Modifica** | No modifica ADR-001 a ADR-065, ni el esquema de Wingest, ni las columnas físicas. **Aplica** ADR-005 §"Reference-data projections" y ADR-023 (la proyección es el contrato de salida de la capacidad), ADR-016/ADR-017 (política de búsqueda de código postal por país), ADR-022 (la referencia canónica viaja como proyección hasta la capa de persistencia), ADR-032/ADR-031/ADR-033 (guards de existencia de referencias antes de escribir) y ADR-058 (taxonomía canónica de excepciones y contrato HTTP global). |
| **Decisiones relacionadas** | [ADR-016](./ADR-016-per-country-postal-code-lookup-contract.md) (coincidencia por contenido y fallback por país); [ADR-017](./ADR-017-lookup-codigos-postales-agnostico-del-erp.md) (la política de código postal es agnóstica del ERP); [ADR-022](./ADR-022-payment-method-reference-projection-to-persistence.md) (la proyección viaja hasta la persistencia); [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md); [ADR-031](./ADR-031-verificacion-existencia-cliente-antes-de-persistir-albaran.md) (guard de existencia del cliente); [ADR-032](./ADR-032-verificacion-existencia-forma-pago-antes-de-persistir-albaran.md) (guard de existencia de la forma de pago y orden de guards); [ADR-035](./ADR-035-respuesta-sincronizacion-albaran-rehidratado.md) (la respuesta es el albarán rehidratado); [ADR-058](./ADR-058-taxonomia-canonica-de-excepciones-y-contrato-http-global.md) (jerarquía canónica de excepciones); [ADR-063](./ADR-063-paridad-estructural-y-de-reglas-de-negocio-albaran-compra-ventas.md) §"paridad" (`purchase` no tiene dirección de envío). |
| **Tracking** | [`odd/tasks/sales-shipping-postal-code-lookup.md`](../../../odd/tasks/sales-shipping-postal-code-lookup.md) |
| **Nota (2026-11-20)** | [ADR-071](./ADR-071-columnas-de-referencia-auditables-albaran-venta.md) **enmienda el §1.4**: el bullet "No decide la auditoría" deja de ser cierto — `CODPOSENV` **sí** se compara en la auditoría de consistencia del albarán de venta, contra el **código canónico del catálogo `CODPOS`** (el mismo valor que esta ADR ordena persistir), y no contra el texto que envió Datom. El motivo es que la premisa cambió: la columna dejó de guardar un valor crudo y pasó a guardar un valor canónico derivado de un catálogo consultable, que cumple las tres condiciones del criterio de columna auditable de ADR-071 §2.1 D1. Enmienda §1.4. |

---

## 1. Contexto

### 1.1 La regla de negocio

Al sincronizar un albarán de venta (`RF-7`), el bridge debe comprobar que el
código postal de la **dirección de envío** del albarán existe en el catálogo
`CODPOS` de Wingest antes de persistir la cabecera (`albfacca`), y debe
escribir en `albfacca.CODPOSENV` el **código postal canónico** del ERP
externo.

El albarán de venta lleva su propia dirección de envío
(`shippingDetails.deliveryAddress`), que es independiente de la dirección
fiscal del cliente: el cliente se referencia por su código (`CODCLI`) y su
dirección vive en el maestro `clientes`. La dirección de envío es un dato del
documento, no una referencia al maestro del cliente, y por eso tiene su propio
guard.

### 1.2 El síntoma: el código postal se escribía verbatim

`SalesNoteShippingMapper` escribía en `CODPOSENV` el valor que venía del
dominio, sin consultar el catálogo:

```java
target.setCodposenv(MappingUtils.truncate(postalCode(shippingDetails), SalesNoteDefaults.CODPOSENV_MAX));
```

donde `postalCode(shippingDetails)` leía `address.postalCode().value()`. El
módulo `sales` no referenciaba `LocatePostalCodeUseCase` en su código de
producción: era el **único** dato de referencia del albarán que se persistía
sin verificar, frente al cliente (ADR-031), la forma de pago (ADR-032) y los
productos (ADR-033).

### 1.3 Por qué el código postal canónico y no el enviado

`shared/` ya era el dueño del catálogo `CODPOS` y ya publicaba el contrato
adecuado: `LocatePostalCodeUseCase.locate(country, postalCode)` devuelve un
`Result<PostalCodeProjection, PostalCodeError>`, con la política por país de
ADR-016 y ADR-017:

- **Coincidencia por contenido** (`findByCodeContaining`): el catálogo de
  Wingest es el que dice cuál es el código postal real de una locality.
- **España es estricta**: un fallo de búsqueda es `NotFound`, sin sustitución
  por la fila del país (el módulo de códigos postales de Wingest es de pago y
  su cobertura es completa).
- **Portugal y el resto de países** hacen fallback a la fila del país
  (`fallbackToCountry`).

`customer/` y `provider/` ya aplican esa política a su dirección de
facturación y escriben en la persistencia **el código canónico de la
proyección**, con el valor del dominio como fallback cuando no hay
proyección (`CustomerAddressMapper`).

Este ADR aplica a `sales` exactamente el mismo patrón: el valor canónico es
el del ERP externo, y el valor enviado por Datom es sólo la **búsqueda**.

### 1.4 Lo que esta ADR NO decide

- **No** decide la rehidratación de la dirección: `albfacca` no tiene
  columnas para calle, piso, ciudad ni provincia (`CODPOSENV` es el único
  campo de dirección que persiste). El read path sigue devolviendo
  `deliveryAddress == null` (ADR-035), igual que antes de esta ADR.
- **No** decide la auditoría: el snapshot de auditoría no incluye el bloque de
  envío, así que `CODPOSENV` no se compara (ADR-040).
  *(Enmendado por
  [ADR-071](./ADR-071-columnas-de-referencia-auditables-albaran-venta.md)
  §6.3 (E3): desde ADR-071, `CODPOSENV` **sí** se compara en la auditoría de
  consistencia del albarán de venta, con la clave semántica
  `DELIVERY_POSTAL_CODE` y severidad `ERROR`. El lado esperado es el **código
  postal canónico del catálogo `CODPOS`** —el mismo valor que esta ADR ordena
  persistir—, resuelto con la política por país de ADR-016/ADR-017; si el
  catálogo no resuelve el código postal, la auditoría responde **422
  `postal_code_not_found`**. La razón del cambio es que la premisa cambió: la
  columna dejó de guardar un valor crudo y pasó a guardar un valor canónico
  derivado de un catálogo consultable, que cumple las tres condiciones del
  criterio de columna auditable de ADR-071 §2.1 D1. Lo que **sigue** sin
  decidirse es la rehidratación de la dirección completa.)*
- **No** decide nada sobre `purchase`: `albfaccp` no tiene columnas de
  dirección (ADR-063), así que la paridad venta/compra se mantiene justamente
  por la **ausencia** de la regla en compra.

---

## 2. Decisión

### 2.1 D1 — El código postal se valida en la capa de aplicación

`sales` consume la **API pública** de `shared`
`com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase` —nunca su
paquete `infrastructure`— a través de un colaborador dedicado,
`SalesNotePostalCodeResolver` (`sales/note/application/usecase/`), homólogo de
`SalesNotePaymentMethodResolver` (ADR-032).

El resolver encapsula las cuatro decisiones que antes no existían:

| Situación | Resultado |
|---|---|
| Sin dirección de envío | `null` — no se consulta el catálogo |
| Dirección sin código postal | `null` — no se consulta el catálogo |
| Dirección sin código de país | `InvalidSalesNoteValueException` (400 `validation`) — el catálogo se busca por país |
| Código postal desconocido | `SalesNotePostalCodeNotFoundException` (422 `postal_code_not_found`) |
| Código postal no admisible | `InvalidSalesNoteValueException` (400 `validation`) |
| Catálogo no legible | `SalesNotePostalCodeLookupException` (503 `technical_error`) |

El resolver **no** puede degradarse: el catálogo es un colaborador
obligatorio (`Objects.requireNonNull` en el constructor). Una cableación
ausente falla al ensamblar, nunca guarda un código postal sin verificar.

### 2.2 D2 — La proyección viaja hasta la capa de persistencia

La `PostalCodeProjection` —nulable— viaja desde el caso de uso hasta el
adaptador, igual que la `PaymentMethodProjection` en ADR-022:

```java
// sales/note/application/ports/ErpSalesNoteGateway.java
SalesNote create(SalesNote note, PaymentMethodProjection paymentMethod, PostalCodeProjection postalCode);

SalesNote update(SalesNote note, PaymentMethodProjection paymentMethod, PostalCodeProjection postalCode);
```

`WingestSalesNoteGateway` es un *thin persistence adapter* (ADR-013): propaga
la proyección a `SalesNoteEntityMapper`, que la entrega a
`SalesNoteShippingMapper`. **El gateway no consulta el catálogo.**

La decisión de qué código se escribe vive en **un solo sitio**:

```java
// sales/note/infrastructure/erp/wingest/mapper/shipping/SalesNoteShippingMapper.java
private static String postalCode(ShippingDetails shippingDetails, PostalCodeProjection projection) {
    if (projection != null) {
        return projection.postalCode() == null ? "" : projection.postalCode();
    }
    Address address = shippingDetails.deliveryAddress();
    ...
}
```

Es el mismo criterio que `CustomerAddressMapper` (§1.3): **la proyección
manda** y el valor del dominio es el fallback cuando la proyección está
ausente (albarán sin dirección de envío).

### 2.3 D3 — Los guards pre-persist y su orden

El caso de uso valida en este orden, y **sólo después** escribe:

1. **Albarán ya facturado** (ADR-025) → `409 already_invoiced`.
2. **Existencia del cliente** (ADR-031) → `422 customer_not_found`.
3. **Existencia de la forma de pago** (ADR-032) → `422 payment_method_not_found`.
4. **Existencia del código postal de envío** (esta ADR) → `422 postal_code_not_found`.
5. **Existencia de los productos** (ADR-033) → `422 product_not_found`.
6. `create` / `update` en el ERP externo.

La comprobación aplica **igual en alta y en actualización**: en ambos casos la
nota persistida apuntaría a un código postal inexistente.

### 2.4 D4 — Taxonomía del error del catálogo

El error sellado `PostalCodeError` se traduce **exhaustivamente** en el
resolver, y cada variante tiene un destino distinto:

| `PostalCodeError` | Significado | Excepción en `sales` | HTTP |
|---|---|---|---|
| `NotFound` | El código postal no existe en el catálogo del país | `SalesNotePostalCodeNotFoundException` (extiende `MissingReferenceException`) | **422** `postal_code_not_found` |
| `Validation(message)` | El código postal enviado no es una entrada admisible | `InvalidSalesNoteValueException` (extiende `InvalidValueException` → `MalformedPayloadException`) | **400** `validation` |
| `Technical(message)` | El catálogo no se pudo leer: avería del ERP externo | `SalesNotePostalCodeLookupException` (**no** es `DomainException`) | **503** `technical_error` |

### 2.5 D5 — `Technical` no es una `DomainException`

`SalesNotePostalCodeLookupException` extiende `TechnicalFailureException` y
**no** `DomainException`, por el mismo motivo que ADR-032 §2.5: una avería del
catálogo `CODPOS` es un defecto del ERP externo, no del payload. El
`@RestControllerAdvice` global de ADR-058 lo traduce a **503**
`technical_error`; Datom no debe marcar el albarán como no sincronizable por
un motivo que no es suyo.

### 2.6 D6 — La dirección de envío ausente no es un error

El albarán puede no llevar dirección de envío. En ese caso:

- **no** es un error,
- **no** se consulta el catálogo (el resolver devuelve `null`),
- la capa de persistencia escribe el valor por defecto del mapper
  (`CODPOSENV = ""` en un `update` que limpia el bloque de envío, ADR-029 /
  ADR-063).

La proyección ausente significa "el albarán no transporta dirección de
envío", nunca "el código postal no existe". La distinción entre *ausente* y
*no existente* es la diferencia entre un 422 y un comportamiento válido.

### 2.7 D7 — Contrato HTTP

`SalesNotePostalCodeNotFoundException` extiende `MissingReferenceException` y
el `GlobalExceptionHandler` global (ADR-058) lo traduce a **422** con el
código **`postal_code_not_found`**, sin necesidad de un `catch` en el
controlador. El `@ApiResponse` 422 de `SalesNoteSyncController` documenta los
cuatro códigos de rechazo de regla de negocio.

---

## 3. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| **Resolver el código postal dentro de `SalesNoteShippingMapper`** (la infraestructura consulta el catálogo) | El mapper es una traducción puro-dato: si consulta, mezcla dos responsabilidades (SRP) y salta la demarcación de capas (ADR-002 §5). Además, el adaptador no puede abortar con un 422 de dominio sin duplicar la validación en la capa HTTP. |
| **Escribir el código postal tal como lo envía Datom, validando sólo su existencia** | Rompe la paridad con `customer`/`provider`: en PT y en el resto de países el fallback devuelve la fila del país, y la columna `CODPOSENV` guardaría un código que el ERP externo no reconoce como el de la localidad. El catálogo es la fuente de verdad de su propia forma canónica (ADR-016, ADR-017). |
| **Heredar el código postal del cliente (`CODCLI`) a través de `LocateCustomerUseCase`** | La dirección de envío **no** es la dirección fiscal del cliente: es un dato propio del documento. Heredarla cambiaría la semántica del documento y, en la práctica, no podría canonicalizarse sin volver al maestro. |
| **Validar en el controlador** | La regla pertenece al caso de uso, igual que los demás guards (ADR-031, ADR-032, ADR-033). El controlador sólo traduce excepciones. |
| **Cachear la existencia del código postal** | Una fila de `CODPOS` puede cambiar; una caché abriría la puerta al albarán con un código postal que el ERP externo ya no reconoce. Es el mismo argumento que ADR-031 descarta para el cliente. |
| **Un puerto propio en `sales/` (`LocateSalesPostalCodePort`)** | La capacidad ya tiene dueño y contrato en `shared/` (ADR-005 §6: la consumen `customer/`, `provider/` y ahora `sales/`). |

---

## 4. Consecuencias

**Positivas**

- Ningún albarán con un código postal de envío inexistente en el ERP externo
  puede persistirse: el 422 corta antes de `create`/`update`.
- `albfacca.CODPOSENV` guarda el **código canónico** de Wingest, con lo que
  la columna es comparable con el catálogo y con lo que hace `customer` en
  `clientes.CODPOS`.
- `sales` deja de ser el único módulo que persiste una referencia sin
  verificar: los cuatro guards (cliente, forma de pago, código postal,
  producto) son el mismo tipo de regla.
- La política por país (ADR-016, ADR-017) se aplica sin duplicar código:
  `sales` consume la estrategia de `shared`.

**Negativas / costes**

- **Cambia la firma de un puerto**: `ErpSalesNoteGateway.create` / `update`
  reciben `PostalCodeProjection`. El radio de impacto es el módulo `sales/` (el
  puerto tiene una sola implementación) y sus tests.
- Una consulta al catálogo `CODPOS` por sincronización de albarán **con
  dirección de envío**: es el mismo número de consultas que ya asume
  `customer` con `clientes`, a cambio de una garantía que antes no existía.
- `sales` consume ahora **tres** APIs públicas de otros módulos
  (`LocateCustomerUseCase`, `LocateProductUseCase`, `LocatePostalCodeUseCase`).
  Ninguna es un paquete `infrastructure`: la dirección de dependencias se
  mantiene.
- El `app` y los contextos de test necesitan el bean real
  `locatePostalCodeUseCase` de `SharedConfiguration`; un contexto construido a
  mano debe registrarlo.

---

## 5. Trazabilidad

- Requisito funcional: **RF-7** (`docs/requirements/SPEC.md`).
- Documento de seguimiento:
  [`odd/tasks/sales-shipping-postal-code-lookup.md`](../../../odd/tasks/sales-shipping-postal-code-lookup.md).

| Comportamiento | Test |
|---|---|
| Dirección sin código postal → `null`, sin consultar el catálogo | `SalesNotePostalCodeResolverTest` |
| Dirección sin código de país → `InvalidSalesNoteValueException` | `SalesNotePostalCodeResolverTest` |
| Código postal desconocido → `SalesNotePostalCodeNotFoundException` (422) | `SalesNotePostalCodeResolverTest` |
| Catálogo ilegible → `SalesNotePostalCodeLookupException` (503) | `SalesNotePostalCodeResolverTest` |
| El caso de uso entrega la proyección resuelta al gateway | `SyncSalesNoteUseCaseTest` |
| Código postal desconocido → el gateway no se invoca | `SyncSalesNoteUseCaseTest` |
| `CODPOSENV` escribe el código canónico de la proyección | `SalesNoteShippingMapperTest`, `SalesNoteEntityMapperTest` |
| `CODPOSENV` escribe el código del dominio cuando no hay proyección | `SalesNoteShippingMapperTest` |
| Contrato HTTP 422 `postal_code_not_found` | `SalesNoteSyncControllerTest` |
| España: código postal inexistente → 422 y cero filas en `albfacca` | `SyncSalesNoteUseCaseIT` |
| España: código postal existente → `CODPOSENV` con el código canónico | `SyncSalesNoteUseCaseIT` |
| Albarán sin dirección de envío → `CODPOSENV` con el valor por defecto | `SyncSalesNoteUseCaseIT` |
