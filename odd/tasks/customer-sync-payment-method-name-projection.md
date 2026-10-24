---
id: customer-sync-payment-method-name-projection
module: customer
title: "Recuperar el nombre de la forma de pago en la respuesta de sincronización sin segunda consulta al ERP"
status: closed
updated: 2026-10-24
rf: RF-4
---

# Feature: customer-sync-payment-method-name-projection

## Objective

`POST /api/customers/sync` responde hoy con `paymentMethod.paymentMethod == null`
aunque el cliente haya enviado un nombre de forma de pago válido. La causa es
que el nombre canónico de la forma de pago vive en la tabla de referencia
`forpag.DES` y se pierde en dos puntos del flujo de sincronización.

Este feature devuelve el nombre de la forma de pago en la respuesta **sin
una segunda consulta al ERP Externo**: se reutiliza la proyección que el caso
de uso ya resolvió antes de persistir.

## Problem

`SyncCustomerUseCaseImpl.execute` resuelve la forma de pago con
`LocatePaymentMethodUseCase.locate(name)`, que devuelve
`PaymentMethodProjection(forpag, des, recimp)`:

- `forpag` — el código de 2 caracteres que se escribe en `clientes.FORPAG`.
- `des` — la descripción canónica de la forma de pago en el ERP Externo (el
  nombre que el Dato de Datom envía en `paymentMethod.paymentMethod`).

El flujo actual descarta `des` en el **punto A** y lo vuelve a descartar en el
**punto B**:

- **Punto A — aplicación.** `SyncCustomerUseCaseImpl.resolvePaymentMethod`
  devuelve `Result<String, ErrorSincronizacion>`: conserva sólo
  `ok.value().forpag()`. A partir de ahí el nombre no existe en memoria.
- **Punto B — infraestructura.** `PaymentMethodMapper.toDomain(CustomerEntityPaymentMethod)`
  fija `PaymentMethodName.create(null)` de forma incondicional, con el
  comentario *"the read path has no ERP source for the payment method name"*.

**Punto C — DTO.** `CustomerPaymentMethodDto.from` proyecta
`name == null ? null : name.value()`, así que el `null` del punto B llega tal
cual al `Response DTO`.

Consecuencia: el `clientes.FORPAG` se persiste correctamente, pero el
agregado de dominio reconstruido tras el reload no puede rehidratar el
nombre, porque la tabla `clientes` no tiene columna para él.

## Why

- El nombre de la forma de pago **es parte del contrato HTTP** de la
  respuesta (`CustomerPaymentMethodDto.paymentMethod` es `@NotBlank` en la
  entrada y se documenta como *"Nombre exacto de la forma de pago tal como
  aparece en la tabla del ERP Externo"*).
- El ERP Externo es la fuente de verdad del nombre; reintroducirlo requiere
  resolver la referencia, no inventarlo.
- Una segunda consulta a Wingest tras el guardado sería I/O redundante: la
  proyección ya está en memoria cuando se persiste.

## Scope

| # | Tarea | Estado |
|---|---|---|
| T1 | `ErpCustomerGateway.save` recibe la `PaymentMethodProjection` completa en lugar de sólo el `forpagCode` | ✅ |
| T2 | `SyncCustomerUseCaseImpl` conserva la proyección resuelta y la entrega al gateway | ✅ |
| T3 | `PaymentMethodMapper.toDomain` acepta el nombre y lo materializa vía `MappingUtils.valueObjectOrNull` | ✅ |
| T4 | `CustomerEntityMapper.toDomain` recibe la proyección (nullable) y extrae `des` | ✅ |
| T5 | `WingestCustomerGateway` propaga la proyección en `save`; `findByCode` la deja `null` | ✅ |
| T6 | Tests unitarios (red → verde) del mapeo y de la propagación | ✅ |
| T7 | ADR-022 que amendiza ADR-013 §"El gateway sólo persiste" | ✅ |

**Out of scope**

- Un `GetCustomerUseCase` de consulta. El mapper queda desacoplado para
  soportarlo (acepta la referencia ya resuelta como parámetro, no hace I/O),
  pero no se crea el caso de uso en este feature.
- Persistir el nombre en `clientes`. La tabla no tiene columna para él y
  añadir una es una decisión de esquema del ERP Externo, no de este bugfix.
- Cambiar `PaymentMethodsEntityMapper.toProjection`: `des` **no** se recorta
  (decisión vigente, ver `PaymentMethodsEntityMapperTest.desIsNotTrimmed`).

## Design

### Principio

La referencia de forma de pago es una **proyección de datos de referencia**
—justo como `PostalCodeProjection`— y viaja desde el caso de uso hasta la
capa de persistencia. El gateway la usa para (a) escribir el código `FORPAG` y
(b) rehidratar el nombre en el agregado de dominio que devuelve tras el
reload.

### Firma del puerto

```java
// customer/application/ports/ErpCustomerGateway.java
Result<Customer, TechnicalError> save(
        Customer customer,
        PaymentMethodProjection paymentMethodProjection,
        PostalCodeProjection postalProjection);
```

Sustituye a `save(Customer, String forpagCode, PostalCodeProjection)`.
`PaymentMethodProjection` es un tipo de `shared` ya usado en la capa de
aplicación (`SyncCustomerUseCaseImpl` ya lo importa) — mismo patrón que
`PostalCodeProjection`.

### Rehidratación del nombre

```java
// customer/infrastructure/erp/wingest/mapper/payment/PaymentMethodMapper.java
public static PaymentMethod toDomain(CustomerEntityPaymentMethod pm, String paymentMethodName) {
    return new PaymentMethod(
            MappingUtils.valueObjectOrNull(paymentMethodName, PaymentMethodName::create),
            PaymentDaysColumnTranslator.toDomain(pm),
            ...);
}
```

`MappingUtils.valueObjectOrNull` (canónico en `shared/infrastructure/erp/mapping/`)
ya codifica la política del repo: *ausencia es `null`, nunca un value object
que sostiene `""`*. Un `des` nulo o en blanco ⇒ nombre ausente.

### Rutas

| Ruta | Proyección | Nombre en el dominio |
|---|---|---|
| `save` (sincronización) | la ya resuelta por `LocatePaymentMethodUseCase` | `projection.des()` |
| `findByCode` (lectura) | `null` | `null` (ausencia — sin I/O en el mapper) |

Un `GetCustomerUseCase` futuro resolvería la referencia por código y se la
pasaría al mapper igual que hace `save`. El mapper **no** consulta el ERP.

### I/O

`LocatePaymentMethodUseCase.locate` se invoca **una sola vez** por
sincronización, en el caso de uso, antes de persistir. La rehidratación del
nombre es una proyección en memoria de ese resultado.

## Constraints

- Java 25, sin Lombok, `record` para DTOs/VO, inyección por constructor.
- `domain/` no importa `org.springframework.*` ni `jakarta.persistence.*`.
- Sin Javadoc (salvo anotaciones OpenAPI del contrato HTTP).
- Nada de I/O en los mappers.
- Nada de `@Autowired` en campos.
- TDD estricto: un test por comportamiento, rojo → verde → refactor.

## Acceptance criteria

- [x] `POST /api/customers/sync` responde con `paymentMethod.paymentMethod`
      igual al `des` de la forma de pago resuelta en el ERP.
- [x] `LocatePaymentMethodUseCase.locate` se invoca exactamente una vez por
      sincronización.
- [x] `findByCode` sigue devolviendo el nombre ausente (`null`).
- [x] `./mvnw -pl customer verify` en verde (requiere Docker para los IT).

## Verification

```
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl customer verify
```

## Progress

### 2026-10-24 — implementación (T1–T6)

**Producción**

- `ErpCustomerGateway.save` ahora recibe la `PaymentMethodProjection` completa
  (sustituye al `String forpagCode`).
- `SyncCustomerUseCaseImpl.resolvePaymentMethod` devuelve la proyección
  verbatim; `execute` la entrega al gateway. `locate(...)` se sigue invocando
  **una sola vez** por sincronización.
- `PaymentMethodMapper.toDomain(pm, paymentMethodName)` materializa el nombre
  vía `MappingUtils.valueObjectOrNull` (ausencia ⇒ `null`).
- `CustomerEntityMapper.toDomain(entity, paymentMethodProjection, postalProjection)`
  extrae `des` de la proyección (nullable) y lo pasa al mapper de pago.
- `WingestCustomerGateway.save` propaga la proyección; `findByCode` la deja
  `null` (el nombre queda ausente en la lectura).

**Tests (TDD estricto)**

- RED-1 (compilación): las llamadas nuevas a `toDomain`/`save` no existían →
  errores de compilación en `customer/src/test`.
- RED-2 (aserciones): con el mapeo todavía sin materializar el nombre,
  fallan exactamente los dos tests que exigen la rehidratación
  (`PaymentMethodMapperTest.toDomain_with_supplied_name_materialises_the_name_verbatim`,
  `CustomerEntityMapperTest.toDomain_with_projection_carries_the_erp_payment_method_name`).
- GREEN: `./mvnw -pl customer test` → 583 tests, 0 fallos.
- `./mvnw -pl customer verify` → 583 unit/slice + 32 IT, 0 fallos (Docker
  disponible; el contenedor MSSQL.singleton arrancó con normalidad).

**Pendiente**

- Ninguno.

### 2026-10-24 — documentación (T7)

- `docs/architecture/adr/ADR-022-payment-method-reference-projection-to-persistence.md`
  creado: amendiza ADR-013 §2 / §2.1 (la firma de `ErpCustomerGateway.save`),
  fija las dos rutas (escritura con proyección / lectura sin referencia) y
  documenta las alternativas descartadas.
- `AGENTS.md` §7: fila de ADR-022 añadida al índice.
- `odd/README.md`: fila del feature añadida al índice de `customer/`.

## Next step

Ninguno — feature cerrado. La entrega (commit, push, PR) sigue siendo una
decisión del owner bajo la política ordinaria del repositorio.
