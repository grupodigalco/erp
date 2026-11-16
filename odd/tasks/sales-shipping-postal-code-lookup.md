---
id: sales-shipping-postal-code-lookup
module: sales
title: "Verificar y canonicalizar el código postal de la dirección de envío del albarán de venta contra Wingest"
status: closed
updated: 2026-11-16
rf: RF-7
---

# Feature: sales-shipping-postal-code-lookup

## Objective

`POST /api/sales-notes/sync` persiste hoy el código postal de la dirección de
envío (`shippingDetails.deliveryAddress.postalCode`) **verbatim**, sin
consultar el catálogo de códigos postales de Wingest (`CODPOS`). Este feature
resuelve el código postal contra el ERP Externo antes de persistir y escribe en
`albfacca.CODPOSENV` el **código postal canónico de Wingest**
(`PostalCodeProjection.postalCode()`), con el mismo criterio de fallback que
ya usa `customer` en `CustomerAddressMapper`: si no hay proyección, se escribe
el código postal que envió Datom.

## Problem

El flujo actual (`SyncSalesNoteUseCase.execute`) valida tres referencias contra
el ERP Externo —cliente, forma de pago y producto— pero **no** el código postal
de la dirección de envío:

- `SalesNoteShippingMapper.postalCode(ShippingDetails)` lee
  `address.postalCode().value()` del agregado y lo escribe en
  `albfacca.CODPOSENV` (`SalesNoteShippingMapper.java:55,117-124`), truncado a
  10 caracteres (`CODPOSENV_MAX`).
- Ningún punto del flujo consulta `LocatePostalCodeUseCase`: el módulo `sales`
  no lo referencia en `src/main` (sólo un `@MockitoBean
  PostalCodeProjectionResolver` en `SyncSalesNoteUseCaseIT`, necesario por el
  contexto de `customer`).

Consecuencia: `albfacca.CODPOSENV` puede quedar apuntando a un código postal
que no existe en `CODPOS`, y el albarán se persiste sin ninguna de las
referencias que el ERP Externo puede rechazar.

El precedente ya existe en el repositorio: `customer` y `provider` resuelven
el código postal de su dirección de facturación con
`LocatePostalCodeUseCase.locate(country, postalCode)`, traducen `PostalCodeError`
y **pasan la `PostalCodeProjection` al puerto de salida** (ADR-022 para la forma
de pago, ADR-032/ADR-047 para el código postal), y el mapper de infraestructura
escribe `projection.postalCode()` con fallback al valor del dominio
(`CustomerAddressMapper.java:46-49`).

## Why

- El código postal es **referencia externa**, no dato de dominio: su valor
  canónico vive en `CODPOS` y lo posee el ERP Externo (ADR-005, ADR-016,
  ADR-017).
- La política por país ya está implementada y probada en `shared/`:
  coincidencia por contenido (`findByCodeContaining`), España estricta sin
  fallback (`NotFound`), Portugal y resto de países con fallback a la fila del
  país (`fallbackToCountry`).
- El albarán de venta debe aplicar la misma regla de integridad de referencias que
  el cliente, la forma de pago y el producto (ADR-031, ADR-032, ADR-033): si la
  referencia no existe en el ERP Externo, la sincronización se rechaza con 422
  **antes** de escribir.
- El ADR-063 fija la paridad entre compra y venta: `purchase` no tiene dirección
  de envío, así que la decisión afecta sólo a `sales` y debe quedar documentada
  como tal.

## Scope

### In scope

- `sales/note/application/usecase/SalesNotePostalCodeResolver` (nuevo): colaborador
  dedicado, homólogo de `SalesNotePaymentMethodResolver`.
- `SalesNotePostalCodeNotFoundException` (nuevo, 422 `postal_code_not_found`).
- `SalesNotePostalCodeLookupException` (nuevo, 503 `technical_error`).
- Propagación de `PostalCodeProjection` (nulable) por `ErpSalesNoteGateway`,
  `WingestSalesNoteGateway`, `SalesNoteEntityMapper` y `SalesNoteShippingMapper`.
- `SalesNoteConfiguration`: bean del resolver + wiring del caso de uso.
- `SalesNoteSyncController`: `postal_code_not_found` en la descripción del 422.
- Tests: resolver, caso de uso, mapper de envío, gateway, gate de configuración e
  IT contra SQL Server.
- ADR nuevo + referencias cruzadas.

### Out of scope

- La **rehidratación** de la dirección completa: `albfacca` no tiene columnas
  para calle, ciudad ni provincia (`CODPOSENV` es el único campo de dirección
  que persiste). El read path sigue devolviendo `deliveryAddress == null` (ADR-035).
- La auditoría de albaranes: el snapshot de auditoría no incluye el bloque de
  envío, así que `CODPOSENV` no se compara (ADR-040).
- `purchase`: no tiene dirección de envío (ADR-063).

## Constraints

- Cero imports de framework en `domain/`; cero imports de `infrastructure` en
  `application/` (guardas del build).
- Sin Lombok; `record`/clases explícitas; inyección por constructor.
- El `application/` de `sales` sólo puede depender de `shared/application` (API
  pública) y de las APIs públicas de `customer` y `catalog`.
- Nada de lógica duplicada entre `toEntity` y `updateEntity` del mapper de envío
  (DRY): la escritura del código postal vive en un solo sitio.
- Tests con nombre de comportamiento, mocks sólo de dependencias externas.

## Tasks

| ID | Tarea | Estado |
|---|---|---|
| T1 | `SalesNotePostalCodeResolver` + las dos excepciones canónicas | ✅ |
| T2 | Propagación de `PostalCodeProjection` por puerto, gateway y mappers | ✅ |
| T3 | `SyncSalesNoteUseCase` + `SalesNoteConfiguration` + contrato Swagger | ✅ |
| T4 | Tests unitarios (resolver, caso de uso, mapper, gateway, config gate) | ✅ |
| T5 | IT contra SQL Server: 422 en España y `CODPOSENV` canónico persistido | ✅ |
| T6 | ADR nuevo + referencias en ADR-022/ADR-032/ADR-063 + fila en `AGENTS.md` | ✅ |
| T7 | Diagrama `docs/design/sales/sync-sales-note-usecase-ports.svg` (+ `docs/design/README.md`) | ✅ |

## Acceptance criteria

1. Un albarán con un código postal de envío inexistente en `CODPOS` (España)
   se rechaza con **422 `postal_code_not_found`** y **no** escribe nada.
2. Un albarán con un código postal válido persiste en `albfacca.CODPOSENV` el
   **código canónico** de Wingest, no el enviado por Datom.
3. Un albarán **sin** código postal de envío (o sin dirección) persiste
   `CODPOSENV` con el valor por defecto del mapper y no consulta el catálogo.
4. Un fallo técnico del catálogo de códigos postales responde **503
   `technical_error`**, nunca un error de cliente.
5. `x`/`y` de los tests y el diagrama quedan validados (`./mvnw test`,
   `xmllint --noout`).

## Verification

- `./mvnw install -DskipTests` → **BUILD SUCCESS** (todos los módulos).
- `./mvnw -pl sales test` → **820 tests, 0 fallos, 0 errores** → BUILD SUCCESS.
- `./mvnw -pl sales verify` → surefire 820/0/0 + failsafe **46/0/0**
  (`SyncSalesNoteUseCaseIT` 11/0/0 contra SQL Server real, Docker disponible)
  → BUILD SUCCESS.
- `./mvnw verify` (reactor completo) → **BUILD SUCCESS** (incluye el test de
  contexto de `app`).
- `xmllint --noout docs/design/sales/sync-sales-note-usecase-ports.svg` → OK.

### Desviaciones respecto al enunciado inicial

- **El caso `PostalCodeError.Validation` responde HTTP 400, no 422.**
  `InvalidSalesNoteValueException` (la excepción elegida) extiende
  `InvalidValueException → MalformedPayloadException`, y el contrato canónico
  (ADR-050/ADR-058) mapea `MalformedPayloadException` a **400 `validation`**;
  sólo `MissingReferenceException` produce 422 con slug propio. Se conserva el
  tipo de excepción indicado y se documenta el estado real (ADR-066 §2.4). Es
  el mismo tratamiento que ya recibe el `Validation` de la forma de pago
  (ADR-032).
- El puerto `ErpSalesNoteGateway` **no** conserva sobrecargas `default`: la
  proyección ausente se pasa explícitamente como `null`.
- `SalesNotePostalCodeResolver` **no** admite bypass sin catálogo: el
  colaborador es obligatorio (`Objects.requireNonNull`), para que un cableado
  ausente falle al ensamblar y nunca guarde un código postal sin verificar.

## Next step

Feature cerrado. El trabajo está **sin commit** (pendiente de autorización del
owner); cuando se autorice, el candidato de revisión nativa es el commit de
work-unit de esta rama (`fix/sales-shipping-postal-code-lookup`).
