---
id: sales-note-dto-mapper
module: sales
title: "Mapper de aplicación DTO → dominio del albarán de venta (SalesNoteDtoMapper)"
status: closed
updated: 2026-10-29
rf: RF-7
---

# Feature: sales-note-dto-mapper

## Objective

Implementar el **mapper de aplicación** que traduce el payload HTTP de entrada de Datom
(`SalesNoteDto` y sus 23 sub-records) al agregado de dominio `SalesNote`, con su suite
completa de tests unitarios.

## Problem

La capa de entrada de `sales/note` está completa ([`sales-note-application-dto.md`](sales-note-application-dto.md)):
23 records DTO que transportan la foto liquidada del albarán. El dominio también está
completo y verificado ([`docs/design/sales/sales-note-domain-design.md`](../../docs/design/sales/sales-note-domain-design.md)):
`SalesNote` con sus 15 campos de cabecera y `SalesNoteLine` con jerarquía de packs,
valoración comercial, calificación fiscal y trazabilidad.

Falta **la costura entre ambos**: sin ella el payload de Datom no puede entrar en el
dominio, y el `next step` explícito de `sales-note-application-dto.md` queda pendiente.

El contrato HTTP usa una mezcla de códigos y de nombres de enum (`series` 1/2/3,
`vatType` N/R/S/L/T, `billingType` MONTHLY, `role` STANDALONE…), y cada uno de esos
códigos tiene su propio VO de destino. Esa traducción es una pieza de aplicación con
reglas propias — no un detalle de transporte — y por eso vive en `application/mapper/`
y no en los DTOs.

## Scope

### In

- `sales/.../note/application/mapper/SalesNoteDtoMapper.java` — Java puro: sin
  anotaciones de Spring, sin Lombok, sin dependencias de framework. Un único punto de
  entrada público `toDomain(SalesNoteDto)` y helpers privados por sub-objeto.
- `sales/.../note/application/mapper/SalesNoteDtoMapperTest.java` — tests unitarios
  (JUnit 5 + AssertJ, sin Mockito: no hay colaboradores externos que mockear).

### Out

- El método inverso `toDto(SalesNote)`: los DTOs de `sales/note` son transporte puro
  (sin `from(...)`) y el read path belongs a `infrastructure/` (§6 del documento de
  diseño). Añadirlo aquí duplicaría la traducción en sentido contrario.
- El controller HTTP y el adaptador de persistencia: son la iteración de
  infraestructura (R7 del documento de diseño).
- Cambios en el dominio: las invariantes A1..A12 y D1..D9 ya están implementadas y
  verificadas. Este feature **no las toca**.

## Constraints

- **ADR-007 (doble vía)**: los datos entran desde Datom por HTTP, luego el mapper
  invoca **exclusivamente las factorías de dominio** (`SalesNote.create(...)`,
  `DocumentTotals.create(...)`, `SalesNoteLine.create(...)`, `LineHierarchy.standalone(...)`,
  `LineCommercialPricing.create(...)`, …). Nunca el constructor canónico (bypass), que
  no valida nada (documento de diseño §"Tabla de construcción").
- **El VO es dueño de su invariante** (skill `vo-construction` §2): el mapper traduce y
  compone; no revalida longitudes, rangos ni importes. Los errores del dominio se
  propagan tal cual hacia el borde HTTP.
- **ADR-024**: identificadores, nombres y comentarios en inglés. El mapper no genera
  copy de cara al usuario, así que no hay texto en castellano en su superficie.
- **Sin Javadoc** (AGENTS.md §3): sólo comentarios `//` que expliquen un *por qué*.
- **Guard de arquitectura**: `application/` no puede importar `infrastructure/`
  (`ApplicationLayerDependencyTest`). El mapper sólo importa `domain/` de `sales.note` y
  `shared.domain`.
- **Java puro**: sin `@Component`, sin `@Autowired`, sin inyección. Mismo patrón que
  `CustomerDtoMapper` y `ProviderDtoMapper` (`public final class`, constructor privado,
  métodos `static`).

## Tasks

- [x] T1 — Mapa de traducción DTO → dominio (cabecera, líneas, jerarquía, trazabilidad).
- [x] T2 — `SalesNoteDtoMapper` con las factorías de dominio y sólo ellas.
- [x] T3 — `SalesNoteDtoMapperTest`: cabecera completa, líneas independientes, packs,
      trazabilidad (series y lotes) y propagación de excepciones de dominio.
- [x] T4 — Verificación: `./mvnw -pl sales test` en verde + guard de arquitectura.

## Acceptance criteria

- La cabecera completa se mapea: los 15 campos de `SalesNoteDto` y sus sub-objetos
  (fechas, referencias, cliente, forma de pago, configuración fiscal, totales,
  portes, observaciones, divisa) llegan al agregado con su valor de dominio.
- Las líneas independientes se mapean con su jerarquía, precio, descuento, IVA y
  trazabilidad.
- La jerarquía de packs se mapea: cabecera `PACK_HEADER` sin padre, componentes
  `PACK_COMPONENT` con su padre y su marca de componente principal.
- La trazabilidad se mapea: números de serie (uno por unidad) y lotes (asignaciones que
  cuadran con la cantidad).
- Un DTO inválido produce la **excepción de dominio** correspondiente
  (`InvalidSalesNoteException`, `InvalidSalesNoteValueException`, `InvalidProductVatTypeException`,
  …), no un `NullPointerException` ni un error de traducción.
- El mapper no contiene ninguna llamada a un constructor canónico de VO.
- `ApplicationLayerDependencyTest` sigue en verde.

## Checks

- `./mvnw -pl sales test` (unit + slice; no requiere Docker).
- Inspección: `grep -n "new " sales/src/main/java/com/digalco/erp/sales/note/application/mapper/SalesNoteDtoMapper.java`
  no debe devolver ninguna instanciación de VO de dominio.

## Decisiones

- **El mapper vive en `application/mapper/`, no en los DTOs.** `sales-note-application-dto.md`
  (§Decisiones) fijó que "los DTOs no traducen al dominio"; este feature ejecuta ese
  *next step* sin contradecirlo. La diferencia con `customer`/`provider` (donde el DTO
  expone `toDomain()`) es deliberada: allí el DTO ya era semi-rico y con invariantes
  propias; aquí los DTOs son transporte plano con `@Schema` y `@NotNull`, y la traducción
  a VOs es una pieza de aplicación con reglas propias.
- **Sólo `toDomain(SalesNoteDto)`**: el sentido inverso pertenece al read path de
  `infrastructure/` (documento de diseño §6), no a la aplicación.
- **La divisa del documento se resuelve primero**: todos los importes (cabecera, desglose,
  portes, retención y precios de línea) se construyen con la divisa de
  `DocumentCurrency`, porque el agregado exige que compartan divisa (invariante de
  cabecera) y que ninguna pieza adivine la suya.
- **Ausencia ≠ error en los campos opcionales**: `commercialAgent` en blanco,
  `paymentMethod`, `billingType`, `shippingDetails`, `lines`, `tariffCode`, los tres
  campos de referencia y los dos textos de observación se traducen a `null`/vacío cuando
  no vienen. Es la lectura del contrato (`@Schema` los marca como opcionales), no una
  regla de negocio.
- **`TariffCode` se construye con la factoría estricta**: el dato entra por HTTP y un
  código arancelario inservible es un error del payload, no un dato ausente. El camino
  tolerante (`TariffCode.find`) es del read path.
- **Los números de línea padre se construyen antes de la jerarquía**: un
  `PACK_COMPONENT` sin padre falla en `LineHierarchy.packComponent(...)` con
  `InvalidSalesNoteException("parentLineNumber")`, que es el error de dominio correcto.
- **El mapper no revalida presencia**: los campos `@NotNull` del contrato ya están
  garantizados por la validación de bean del borde HTTP; los escalares boxed que se
  desempaquetan a `int` (`exercise`, `series`, `number`, `customer.code`, `carrier.code`,
  `lineNumber`) lanzan `InvalidSalesNoteException` con el nombre del campo si llegan nulos,
  para que el error sea de dominio y no un `NullPointerException`.
- **Un enum que el dominio no puede resolver se reporta como error de dominio**: los
  enums sin factoría `fromCode` (`BillingType`, `VatExemption`, `WarrantyType`,
  `LineRole`, `TransportType`, `LineDiscountKind`) se resuelven con un helper privado que
  traduce un nombre desconocido a `InvalidSalesNoteValueException(fieldName, value,
  "unknown value")` — la misma forma de error que produce `BillingSeries.fromCode`. Sin
  ese helper, un nombre inválido escaparía como `IllegalArgumentException` del JDK y el
  borde HTTP lo convertiría en un 500 en lugar de un 422.

## Progress

- 2026-10-29 — Ruta: **delegated direct** (un escritor acotado para los dos ficheros no
  triviales: mapper + test). El padre fijó el mapa de traducción, el contrato de
  fixtures que cuadran con las invariantes del agregado, y revisó el diff por
  superficie antes de delegar la ejecución de la suite.
- 2026-10-29 — Revisión del padre sobre el trabajo delegado: el mapper se ajustó en
  tres puntos (divisa nula → `InvalidSalesNoteException("currency")` en lugar de
  `InvalidCurrencyException`; helper `enumValue` para los seis enums sin `fromCode`;
  `Quantity` de línea creada una sola vez y reutilizada por la valoración). Se añadieron
  dos tests (`toDomain_rejects_an_unknown_billing_type`,
  `toDomain_rejects_an_unknown_line_role`) para cubrir el nuevo contrato de error.
- 2026-10-29 — Verificación: `./mvnw -pl sales test` → `Tests run: 293, Failures: 0,
  Errors: 0, Skipped: 0` (el padre lo reprodujo). El guard `ApplicationLayerDependencyTest`
  sigue en verde (6/6): el mapper no importa `infrastructure`.
- 2026-10-29 — Inspección: `grep "new "` sobre el mapper devuelve sólo un
  `LinkedHashMap` del JDK y tres excepciones de dominio; ningún VO ni agregado se
  instancia por constructor canónico (bypass). Cero imports de Spring/framework, cero
  Javadoc, cero Lombok.
- 2026-10-29 — **Sin commit**: el owner revisa el diff antes de commitear.

## Next step

Controller HTTP de `sales/note` (`infrastructure/http/controller/`) que reciba
`SalesNoteDto` y delegue en un caso de uso que use este mapper, y el adaptador de
persistencia en Wingest (documento de diseño §6, R7).
