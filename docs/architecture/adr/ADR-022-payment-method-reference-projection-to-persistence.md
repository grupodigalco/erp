# ADR-022: La referencia de forma de pago viaja como proyección hasta la capa de persistencia

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-10-24 |
| **Alcance** | `customer/` — el sync de cliente con el ERP Externo (RF-4). |
| **Modifica** | [ADR-013](./ADR-013-customer-sync-use-case-orchestration.md) §2 (decisión 1: *"Su `save` recibe las proyecciones que el use case ya resolvió (`forpagCode`, `PostalCodeProjection`)"*) y §2.1 (firma de `ErpCustomerGateway.save`). No altera el resto de ADR-013: el gateway sigue siendo un thin persistence adapter y el use case sigue siendo el orquestador. |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.2 (stateless bridge, single-caller); [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) (proyecciones de datos de referencia en `shared/`); [ADR-007](./ADR-007-two-path-vo-construction.md) (dos rutas de construcción de VOs); [ADR-012](./ADR-012-jpa-upsert-natural-pk.md) (UPSERT + reload en el gateway); [ADR-021](./ADR-021-shared-wingest-mapping-utilities.md) (`MappingUtils.valueObjectOrNull` — "ausencia es `null`, nunca un value object que sostiene `\"\"`"). |
| **Tracking** | [`odd/tasks/customer-sync-payment-method-name-projection.md`](../../../odd/tasks/customer-sync-payment-method-name-projection.md) |

---

## 1. Contexto

### 1.1 El síntoma

`POST /api/customers/sync` respondía con `paymentMethod.paymentMethod == null`
aunque el Datom enviase un nombre de forma de pago válido.

El nombre de la forma de pago **no vive en la tabla `clientes`**: el
`clientes.FORPAG` es un código de 2 caracteres, y el nombre canónico está en
la tabla de referencia `forpag.DES`. El sync resuelve esa referencia antes de
persistir, vía `LocatePaymentMethodUseCase.locate(name)`, que devuelve
`PaymentMethodProjection(forpag, des, recimp)`:

| Componente | Significado |
|---|---|
| `forpag` | Código de 2 caracteres que se escribe en `clientes.FORPAG`. |
| `des` | Descripción canónica de la forma de pago en el ERP Externo — el nombre. |
| `recimp` | Flag de recálculo de impagos. |

### 1.2 Los dos puntos de pérdida

El flujo de sincronización perdía `des` **dos veces**:

- **Punto A — aplicación.** `SyncCustomerUseCaseImpl.resolvePaymentMethod`
  devolvía `Result<String, CustomerSyncError>`: conservaba sólo
  `ok.value().forpag()`. A partir de esa línea el nombre dejaba de existir en
  memoria.
- **Punto B — infraestructura.** `PaymentMethodMapper.toDomain(CustomerEntityPaymentMethod)`
  fijaba `PaymentMethodName.create(null)` de forma incondicional, con el
  comentario *"the read path has no ERP source for the payment method name"*.
  Esa aserción era cierta para la ruta de lectura, pero se aplicaba también a
  la ruta de escritura, donde la fuente **sí** existía: la proyección recién
  resuelta.

El **punto C** era consecuencia, no causa: `CustomerPaymentMethodDto.from`
proyecta `name == null ? null : name.value()`, así que el `null` del punto B
llegaba intacto al Response DTO.

### 1.3 Por qué no bastaba con "leer el nombre de la tabla"

`clientes` no tiene columna para el nombre, y añadir una es una decisión de
esquema del ERP Externo (que no controla este proyecto), no de un bugfix en el
bridge. La fuente de verdad del nombre es `forpag.DES`.

## 2. Decisión

Se adopta la regla **"la referencia de forma de pago es una proyección de
datos de referencia y viaja desde el caso de uso hasta la capa de
persistencia"**, exactamente igual que ya hacía `PostalCodeProjection`.

1. **`ErpCustomerGateway.save` recibe la proyección completa.**
   `save(Customer, String forpagCode, PostalCodeProjection postalProjection)`
   pasa a ser
   `save(Customer, PaymentMethodProjection paymentMethodProjection, PostalCodeProjection postalProjection)`.
   El parámetro `forpagCode` se **sustituye**, no se añade: el código sigue
   viajando, ahora dentro de la proyección que lo contiene.

2. **El caso de uso conserva la proyección resuelta.** `resolvePaymentMethod`
   pasa a devolver `Result<PaymentMethodProjection, CustomerSyncError>` y
   entrega el valor verbatim al gateway. `LocatePaymentMethodUseCase.locate`
   se sigue invocando **una sola vez** por sincronización, antes de persistir.

3. **El adapter usa la proyección para dos cosas.** Escribe
   `paymentMethodProjection.forpag()` en `clientes.FORPAG` y, tras el reload,
   reconstruye el agregado con el nombre `paymentMethodProjection.des()`.

4. **El mapper materializa el nombre; no lo busca.**
   `PaymentMethodMapper.toDomain(CustomerEntityPaymentMethod pm, String paymentMethodName)`
   usa `MappingUtils.valueObjectOrNull(paymentMethodName, PaymentMethodName::create)`
   (ADR-021): un nombre nulo o en blanco es **ausencia** (`null`), nunca un
   value object que sostiene `""`. El mapper **no** hace I/O.

5. **La ruta de lectura sigue sin referencia resuelta.**
   `findByCode` pasa `null` como proyección: el nombre queda ausente. Un
   `GetCustomerUseCase` futuro resolvería la referencia por código y se la
   entregaría al mapper con la misma firma — el mapper queda desacoplado y
   ambos escenarios conviven sin forzar I/O redundante en la sincronización.

### 2.1 Firma final del puerto

```java
// customer/application/ports/ErpCustomerGateway.java
Result<Customer, TechnicalError> save(
        Customer customer,
        PaymentMethodProjection paymentMethodProjection,
        PostalCodeProjection postalProjection);
```

`PaymentMethodProjection` es un tipo de `shared/application/projection/`
(ubicación fijada por ADR-023; antes `shared/infrastructure/erp/projection/`)
ya usado por la capa de aplicación (`SyncCustomerUseCaseImpl` lo importa) — el
mismo tratamiento que `PostalCodeProjection`. No es una fuga: es la
convención de ADR-005 para datos de referencia.

El patrón se ha extendido a `sales`: el albarán de venta verifica el código
postal de su dirección de envío contra el catálogo `CODPOS` de Wingest y
escribe en `albfacca.CODPOSENV` el **código canónico** de la proyección
(ADR-066), con el mismo criterio de fallback al valor del dominio cuando la
proyección está ausente.

### 2.2 Rutas y presencia del nombre

| Ruta | Proyección entregada | Nombre en el dominio |
|---|---|---|
| `save` (sincronización) | la ya resuelta por `LocatePaymentMethodUseCase` | `projection.des()` |
| `findByCode` (lectura) | `null` | `null` (ausencia) |

## 3. Consecuencias

### 3.1 Positivas

- El Response DTO vuelve a llevar el nombre de la forma de pago, con el valor
  canónico del ERP Externo (no una reconstrucción ni el eco del input).
- **Cero I/O adicional**: la rehidratación es una proyección en memoria de un
  resultado que ya existía. `LocatePaymentMethodUseCase.locate` se invoca una
  sola vez por sincronización.
- El mapper queda **puro** y **desacoplado** del ERP: recibe la referencia ya
  resuelta como parámetro. Un caso de consulta futuro puede inyectar la
  referencia resuelta por código sin tocar el mapper.
- Simetría con el prefijo postal: `PostalCodeProjection` y
  `PaymentMethodProjection` viajan igual por el puerto.

### 3.2 Neutras / negativas

- **La ruta de lectura sigue devolviendo el nombre ausente.** Es
  intencionado: `findByCode` no resuelve la referencia, y un mapper que la
  buscara por su cuenta introduciría I/O oculto en la capa de mapeo.
- **El nombre devuelto es el del ERP, no necesariamente el eco literal del
  input.** La lookup es `findFirstByDesIgnoreCase(name)`, así que `des` puede
  diferir del texto enviado en mayúsculas o acentos. Es el comportamiento
  correcto: el ERP Externo es la fuente de verdad del catálogo.
- **`des` no se recorta.** `DES` es un `varchar(100)` y su valor almacenado es
  parte del dato (misma decisión que `PaymentMethodsEntityMapper`, fijada en
  `PaymentMethodsEntityMapperTest.desIsNotTrimmed`).
- **Una firma del puerto cambió.** ADR-013 §2.1 queda amendizado por este
  ADR. `ErpCustomerGateway` tiene una única implementación
  (`WingestCustomerGateway`), así que el radio de impacto es el módulo
  `customer/`.

## 4. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| **Segunda consulta a Wingest tras el guardado** (leer `forpag.DES` por código) | I/O redundante en el camino caliente de la sincronización para recuperar un dato que ya estaba en memoria. |
| **Persistir el nombre en `clientes`** | `clientes` no tiene columna para él; el esquema es del ERP Externo, que este proyecto no controla. Sería una decisión de esquema, no un bugfix. |
| **Reconstruir el nombre desde el input del DTO** | El input es texto libre del cliente; el ERP Externo es la fuente de verdad del catálogo. El nombre autoritativo es `des`. |
| **Enriquecer el agregado en el caso de uso tras el `save`** | Obliga al agregado a exponer un método de copia (`withPaymentMethod`) y duplica el conocimiento sobre qué campos reconstruir. Deja además el agregado devuelto por el gateway knowingly incompleto. |
| **Que el mapper resuelva la referencia por su cuenta** | Introduce I/O en la capa de mapeo y rompe la regla de ADR-013 (el gateway persiste, el use case orquesta). |

## 5. Trazabilidad

| Comportamiento | Test |
|---|---|
| La proyección se entrega verbatim al gateway | `SyncCustomerUseCaseImplTest` (`PaymentMethodProjectionPropagation`) |
| Una sola lookup de forma de pago por sincronización | `SyncCustomerUseCaseImplTest` (`PaymentMethodProjectionPropagation`) |
| El nombre del ERP llega al Response DTO | `SyncCustomerUseCaseImplTest` (`PaymentMethodProjectionPropagation`) |
| Nombre presente / nulo / en blanco → VO o ausencia | `PaymentMethodMapperTest` (`ToDomainWithName`) |
| La proyección rehidrata el nombre en el agregado | `CustomerEntityMapperTest` (`ReadPathPaymentMethodName`) |
| La ruta de lectura deja el nombre ausente | `WingestCustomerGatewayIT` |
| El agregado recargado tras el guardado lleva el nombre | `WingestCustomerGatewayIT` |
