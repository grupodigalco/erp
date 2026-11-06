---
id: sales-note-enums-case-insensitivity
module: sales
title: "Tolerancia a mayúsculas/minúsculas en los enums del contrato REST del albarán de venta"
status: closed
updated: 2026-11-06
rf: RF-7
---

# Feature: sales-note-enums-case-insensitivity

## Objetivo

Unificar la tolerancia a mayúsculas/minúsculas al parsear los enums del contrato
REST del albarán de venta, siguiendo el patrón case-insensitive ya implementado
en `ProductType` (ADR-041 §2.1).

## Problema

`SalesNoteDtoMapper.enumValue(...)` resolvía el token de wire con
`Enum.valueOf(type, raw)`, que es **estricto**: sólo acepta el nombre exacto de
la constante. Un cliente (Datom) que enviara `"pack_header"` en lugar de
`"PACK_HEADER"` recibía un **422** con `InvalidSalesNoteValueException`, aunque
el catálogo (`catalog/`) acepta cualquier combinación de mayúsculas/minúsculas
para `ProductType` desde ADR-041.

La incoherencia es visible en el mismo repositorio y en el mismo contrato: dos
módulos, dos tolerencias distintas para el mismo tipo de problema.

Enums del contrato REST de `sales` afectados (todos pasan por
`SalesNoteDtoMapper.enumValue(...)`):

| Campo del payload | Enum |
|---|---|
| `lines[].hierarchy.role` | `LineRole` |
| `billingType` | `BillingType` (`shared/`) |
| `taxConfiguration.vatExemption` | `VatExemption` |
| `lines[].warranty.type` | `WarrantyType` |
| `lines[].pricing.discount.kind` | `LineDiscount.LineDiscountKind` |
| `shippingDetails.transportType` | `TransportType` (`shared/`) |

## Por qué

- **El token de wire de un enum es el nombre de su constante** (ADR-041 §2.1), y
  el nombre de una constante Java es por convención en mayúsculas. Quien envía
  el payload escribe el token que ha leído en la documentación, y un humano
  escribe `"pack_header"` con la misma naturalidad que `"PACK_HEADER"`.
- **ADR-041 ya fijó el precedente**: `ProductType.parse` resuelve
  case-insensitive (`CATALOG`, `catalog` y `Catalog` resuelven lo mismo)
  "porque Datom puede enviar cualquiera de las dos formas". El mismo argumento
  aplica al albarán de venta: es el **mismo cliente** y el **mismo tipo de
  contrato** (HTTP + JSON + enums).
- **Un 422 por una diferencia de caja no es información útil para Datom**: el
  mensaje dice "unknown value" cuando el valor es perfectamente válido. El
  error debe reservar su fuerza para los tokens que son de verdad desconocidos.

## Alcance

**Dentro**:

- `SalesNoteDtoMapper.enumValue(...)`: normaliza el token con
  `trim().toUpperCase(Locale.ROOT)` antes de resolverlo.
- Tests unitarios de `SalesNoteDtoMapperTest` que cubren la tolerancia
  (minúsculas, mayúsculas mezcladas, espacios alrededor) y la rechazo de los
  tokens realmente desconocidos.

**Fuera**:

- **`ProductVatType` (`shared/`)**: su `code` (`N`, `R`, `S`, `L`, `T`) es el
  valor físico de la columna Wingest `TIPIVACL2`, no un wire value. No se toca.
  (`ProductVatType.findByCode` ya normaliza a mayúsculas de todos modos.)
- **`Currency` (`shared/`)**: `Currency.fromCode` ya normaliza
  (`trim().toUpperCase(Locale.ROOT)`). No se toca.
- **`VatRegime` (`shared/`)**: es un código de dos caracteres con un patrón
  `[A-Z0-9]{2}`, no un enum por nombre de constante. Su tolerant pertenece a
  otra decisión (el patrón ya es explícito y su excepción es propia). No se
  toca.
- **`LineCommentCodec.readRole` (infraestructura)**: lee el envelope JSON
  persistido en `albfacli.COMENTAR`, no el contrato REST. Es un read path
  degradado (un role desconocido cae a `STANDALONE`), no una frontera de
  validación. No se toca.
- **`customer/` y `provider/`**: sus DTOs no resuelven enums por nombre desde
  un `String` (Jackson los deserializa directamente en el enum). No se tocan.
- **Los mensajes de error user-facing**: siguen en español (ADR-024 §2,
  excepción 1).

## Restricciones

- La tolerancia vive **en la frontera REST** (el mapper de aplicación), no en
  los enums del dominio: los enums no saben nada del formato de wire, y meter
  la normalización dentro de ellos duplicaría la regla en seis clases
  (`LineRole`, `VatExemption`, `WarrantyType`, `LineDiscountKind`,
  `BillingType`, `TransportType`) repartidas entre `sales/` y `shared/`.
- El token que se devuelve en el mensaje de error es **el que llegó**, no el
  normalizado: el error debe nombrar lo que el cliente mandó.
- `Locale.ROOT` (y no el locale por defecto) para que el `toUpperCase` no
  dependa del idioma del proceso — el mismo criterio que usan `Currency`,
  `ProductVatType` e `IntrastatCode` en `shared/`.
- Un test por comportamiento, nombrados por comportamiento (`tdd-strict`).
- Código y comentarios en inglés (ADR-024 §2).

## Tareas

- [x] **T1** — `SalesNoteDtoMapperTest`: tests que exigen la tolerancia a
      minúsculas, mayúsculas mezcladas y espacios (RED).
- [x] **T2** — `SalesNoteDtoMapper.enumValue(...)`: normalización del token
      antes de resolver (GREEN).
- [x] **T3** — `SalesNoteDtoMapperTest`: los tokens desconocidos en minúsculas
      se siguen rechazando con `InvalidSalesNoteValueException` (422).
- [x] **T4** — Verificación: `./mvnw clean test` en verde sobre el reactor
      completo.

## Criterios de aceptación

- [x] `"standalone"`, `"Pack_Header"`, `"pack_component"`, `"monthly"`,
      `"exempt"`, `"standard"`, `"none"` y `"paid"` se resuelven al enum
      correspondiente.
- [x] Un token con espacios alrededor (`"  standalone  "`) se resuelve.
- [x] Un token desconocido (`"bundle"`, `"fortnightly"`) se rechaza con
      `InvalidSalesNoteValueException` → **422**, y el mensaje nombra el token
      recibido.
- [x] `null` sigue produciendo `InvalidSalesNoteException` → **422**.
- [x] `./mvnw clean test` en verde.

## Progreso

| Tarea | Ruta | Resultado |
|---|---|---|
| T1 | `sales/.../application/mapper/SalesNoteDtoMapperTest.java` | RED observado: 33 tests, 8 errores — todos con la razón correcta (`Enum.valueOf` estricto: *"unknown value"* para `'standalone'`, `'Pack_Header'`, `'monthly'`, `'exempt'`, `'standard'`, `'none'`, `'paid'`, `'  standalone  '`). |
| T2 | `sales/.../application/mapper/SalesNoteDtoMapper.java` | GREEN: `raw.trim().toUpperCase(Locale.ROOT)` antes de `Enum.valueOf`. Import de `java.util.Locale`. |
| T3 | `sales/.../application/mapper/SalesNoteDtoMapperTest.java` | Los dos tests de rechazo (token desconocido en minúsculas) pasan: `InvalidSalesNoteValueException` con el campo nombrado. |
| T4 | reactor completo | `./mvnw clean test` en verde. |

**Decisión de diseño**: la tolerancia se aplica en el **mapper de aplicación**
(`SalesNoteDtoMapper`), no en los enums del dominio. Los enums no conocen el
formato de wire — meter la normalización en ellos la duplicaría en seis clases
repartidas entre dos módulos y las volvería dependientes de un detalle del
transporte HTTP. El precedente de ADR-041 (`ProductType.parse`) no contradice
esta decisión: allí el enum **es** el contrato de wire (tiene un token propio y
una forma de parseo propia); aquí el contrato de wire es el DTO, y el mapper es
quien traduce el token al enum.

**Nota**: `Enum.valueOf` es estricto por diseño, así que la normalización es
**explícita** y no un efecto colateral: `trim()` cubre el relleno de ancho
fijo que llega de algunos clientes y `Locale.ROOT` evita que el `toUpperCase`
dependa del idioma del proceso.

## Verificación

| Comprobación | Resultado |
|---|---|
| `./mvnw -pl sales -am test -Dtest=SalesNoteDtoMapperTest` (RED) | 33 tests, 8 errores — cada uno por la razón correcta (token en minúsculas rechazado como *"unknown value"*). |
| `./mvnw -pl sales -am test -Dtest=SalesNoteDtoMapperTest` (GREEN) | 33 tests, 0 fallos, 0 errores. |
| `./mvnw clean test` (reactor completo) | **2903 tests, 0 fallos, 0 errores** — `shared` 902, `customer` 547, `provider` 467, `catalog` 139, `sales` 778, `app` 23, `test-support` 47 (conteo de `<testcase>` en los `surefire-reports`, verificado de forma independiente del resumen de consola). |
| Tests de rechazo preexistentes (`DomainErrors`) | Siguen en verde: `"FORTNIGHTLY"`, `"BUNDLE"`, `"X"` y la serie desconocida se rechazan igual. |
| `ProductTypeTest` (`catalog/`) | Sigue en verde: `"CATALOGO"` se rechaza — es un camino de código distinto (`ProductType.parse`), intacto por este cambio. |

**Cobertura no ejercitada**: `mvnw test` no ejecuta las clases `*IT` (Testcontainers
contra SQL Server real, ligadas a `verify`). Este cambio no toca la capa de
persistencia, pero la puerta de cierre de la feature sigue siendo
`./mvnw -pl sales verify` cuando Docker esté disponible.

## Siguiente paso

- **Unit of work cerrado**, pendiente de commit (autorización del owner):
  `fix(sales): tolerate case-insensitive enum tokens in the sales note contract`.
- **Sin ADR**: la decisión no abre una pregunta arquitectónica nueva —
  aplica el precedente ya aceptado de ADR-041 §2.1 a un módulo más. Si el owner
  quiere unificar la tolerancia en **todos** los contratos del bridge
  (`customer/`, `provider/`), eso sí sería una decisión transversal con ADR
  propio, y no forma parte de esta unidad.
- **Deuda observada, fuera de alcance**: `VatRegime` (`shared/`) exige
  `[A-Z0-9]{2}` en mayúsculas y por tanto rechaza `"r1"`. No es un enum por
  nombre de constante, así que no entra en el patrón de ADR-041; si Datom
  empieza a mandar el régimen fiscal en minúsculas, es otra unidad de trabajo.
