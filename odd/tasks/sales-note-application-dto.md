---
id: sales-note-application-dto
module: sales
title: "DTOs de entrada y modelos de aplicación del albarán de venta (SalesNoteDto)"
status: closed
updated: 2026-10-29
rf: RF-7
---

# Feature: sales-note-application-dto

## Objective

Crear la **capa de entrada** del subdominio `sales/note`: el DTO que Datom envía por HTTP
para sincronizar un albarán de venta (`SalesNoteDto` y sus sub-records), el modelo que
representa la respuesta de estado del ERP externo (`ExternalSalesNoteStatus`) y la
excepción de aplicación que representa el albarán ya facturado
(`SalesNoteAlreadyInvoicedException`).

## Problem

El dominio de `sales/note` está completo y verificado (ver
[`docs/design/sales/sales-note-domain-design.md`](../../docs/design/sales/sales-note-domain-design.md)):
la cabecera `SalesNote` tiene 15 campos y `SalesNoteLine` modela jerarquía de packs,
valoración comercial, calificación fiscal y trazabilidad. Pero **no existe la capa de
aplicación**: `sales/note/application/` sólo contiene el puerto vacío
`ErpSalesNoteGateway` y directorios vacíos. Sin DTOs no hay contrato HTTP con Datom
(RF-7) ni forma de transportar la foto liquidada del documento.

## Scope

### In

- `sales/.../note/application/dto/` — 23 records de transporte, tipos planos
  (`String`, `BigDecimal`, `Integer`, `LocalDate`, `List`, `CountryDto`), sin Lombok:
  - `SalesNoteDto` — los 15 campos de la cabecera.
  - Cabecera: `SalesNoteDatesDto`, `SalesNoteReferencesDto`, `SalesNoteCustomerDto`,
    `SalesNotePaymentMethodDto`, `SalesNoteTaxConfigurationDto`, `SalesNoteVatRateDto`,
    `SalesNoteWithholdingDto`, `SalesNoteTotalsDto`, `SalesNoteVatBreakdownLineDto`,
    `SalesNoteCurrencyDto`, `SalesNoteObservationsDto`, `SalesNoteShippingDetailsDto`,
    `SalesNoteAddressDto`, `SalesNoteCarrierDto`, `SalesNoteTrackingDto`.
  - Líneas: `SalesNoteLineDto`, `SalesNoteLineHierarchyDto`, `SalesNoteWarrantyDto`,
    `SalesNoteLinePricingDto`, `SalesNoteLineDiscountDto`, `SalesNoteLineTaxInfoDto`,
    `SalesNoteBatchAllocationDto`.
- `sales/.../note/application/usecase/ExternalSalesNoteStatus.java` — respuesta de la
  consulta de estado en el ERP externo (existe / facturado / total).
- `sales/.../note/application/usecase/SalesNoteAlreadyInvoicedException.java` — excepción
  de aplicación que extiende `com.digalco.erp.shared.domain.exception.DomainException`.
- Tests: `SalesNoteDtoTest` (contrato de deserialización del payload), más un test por
  cada modelo de aplicación con comportamiento.

### Out

- El mapeo `DTO → Domain` (`toDomain()` en el DTO o `SalesNoteDtoMapper` en
  `application/mapper/`): es trabajo aparte y exige resolver los códigos de enum del
  contrato (`BillingSeries`, `ProductVatType`) contra los VOs.
- El controller HTTP de `sales/note/infrastructure/http/controller/` y la ampliación del
  puerto `ErpSalesNoteGateway` (hoy vacío): pertenecen a la iteración de infraestructura.
- La persistencia en Wingest y las columnas físicas (§6 del documento de diseño, hoy
  *propuesta*).

## Constraints

- **ADR-024**: identificadores, nombres de clase y comentarios en inglés. Las
  descripciones `@Schema` van en castellano (contrato de usuario para Datom, AGENTS.md §3).
- **Swagger (`swagger-contracts` skill)**: `@Schema(description = ...)` en todo campo cuyo
  nombre no sea evidente; descripciones y ejemplos en castellano.
- **Dominio es dueño de sus invariantes** (AGENTS.md §10): el DTO valida **presencia**
  (`@NotNull`, `@Valid`, `@NotBlank`), nunca reglas de negocio ni longitudes de campo
  (ADR-009: los campos round-trip no se acotan en el DTO).
- **Paquetes existentes sin alterar**: no se crea ni se mueve ningún paquete bajo
  `sales/note/application/`; todo el código nuevo entra en `dto/` y `usecase/`, que ya
  existen.
- **Sin Lombok**, sólo `record`; sin `@Autowired`; sin imports de `infrastructure`.

## Tasks

- [x] T1 — DTO de cabecera `SalesNoteDto` + sus 15 sub-records de cabecera.
- [x] T2 — DTO de líneas `SalesNoteLineDto` + jerarquía, garantía, precio, descuento,
  calificación fiscal y trazabilidad (series y lotes).
- [x] T3 — `ExternalSalesNoteStatus` y `SalesNoteAlreadyInvoicedException`.
- [x] T4 — Tests del contrato de deserialización y de los modelos de aplicación.

## Acceptance criteria

- El payload JSON de Datom se deserializa en `SalesNoteDto` sin pérdida: cabecera (15
  campos), desglose de IVA, líneas con jerarquía y trazabilidad.
- `SalesNoteDto` no depende de `domain/` ni de `infrastructure/`.
- `SalesNoteAlreadyInvoicedException` es una `DomainException` y expone la clave del
  albarán (ejercicio, serie, número).
- `ExternalSalesNoteStatus` distingue "no existe" de "existe y no facturado" de "facturado
  con total".

## Checks

- `./mvnw -pl sales test` (unit + slice; no requiere Docker).
- Guard de arquitectura: `sales/.../architecture/ApplicationLayerDependencyTest`.

## Progress

- 2026-10-29 — T1..T4 completados. 23 records DTO en `application/dto/`, 2 modelos en
  `application/usecase/`, 3 clases de test (7 tests). Ruta: **delegated direct** (un
  escritor acotado); el padre sólo revisó el diff por superficie y ejecutó la suite.
- Verificación: `./mvnw -pl sales test` → `Tests run: 277, Failures: 0, Errors: 0` (el
  padre lo reprodujo). El guard `ApplicationLayerDependencyTest` sigue en verde (6/6): los
  DTOs no importan `domain` ni `infrastructure`.

## Decisiones

- **Los DTOs no traducen al dominio.** No hay `toDomain()` ni `SalesNoteDtoMapper`: la
  traducción de códigos de enum (`series` 1/2/3, `vatType` N/R/S/L/T) a los VOs es una
  pieza de aplicación con reglas propias, no un detalle de transporte.
- **Códigos de enum en el contrato**: donde el dominio define un código estable
  (`BillingSeries.code()`, `ProductVatType.code()`) el payload usa el código; donde no
  (`LineRole`, `WarrantyType`, `TransportType`, `BillingType`, `Currency`) usa el nombre
  del enum.
- **Fechas en `dd-MM-yyyy`** (`Date.FORMAT`), la convención de wire ya usada por
  `customer`/`provider` para `DateTime.FORMAT`.
- **Validación de presencia y escala, nunca de negocio**: los rangos, la no-negatividad y
  la aritmética son invariantes del dominio (AGENTS.md §10).
- **`ExternalSalesNoteStatus` y `SalesNoteAlreadyInvoicedException` viven en
  `application/usecase/`**: `application/dto/` es el transporte HTTP y `application/ports/`
  está reservado a interfaces `Erp*Gateway` (lo exige el guard de arquitectura de
  `sales`), así que `usecase/` es la única hoja existente donde caben sin alterar el
  árbol de paquetes.

## Next step

Mapper `DTO → Domain` (`SalesNoteDtoMapper` en `application/mapper/`) y contrato del
puerto `ErpSalesNoteGateway` con `ExternalSalesNoteStatus`.
