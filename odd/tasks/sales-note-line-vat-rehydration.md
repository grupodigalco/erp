---
id: sales-note-line-vat-rehydration
module: sales
title: "Rehidratado del IVA de las líneas del albarán con el contexto de cabecera (TPCIVA) y corrección del defecto latente del mapper de DTO"
status: closed
updated: 2026-11-01
rf: RF-7
---

# Feature: sales-note-line-vat-rehydration

## Objective

Corregir la rehidratación fiscal de las líneas del albarán (`albfacli` ↔ `SalesNoteLine`)
para que la línea recupere su **porcentaje real de IVA** en lugar de colapsar siempre a
`VatRate.zero()`, y reparar el defecto latente del mapper de DTO que invoca
`LineTaxInfo.create(null, null)` cuando el DTO no transporta bloque de impuestos.

## Problem

La tabla de líneas (`albfacli`) guarda **la categoría** de IVA (`TIPIVAART`, `char(1)`),
pero **no el porcentaje**: el tipo impositivo vive en la cabecera (`albfacca.TPCIVA1..5`).
El write path ya era correcto (`SalesNoteLinePricingMapper.toEntity` escribe
`line.taxInfo().vatType().code()`), pero el read path colapsaba la tasa:

```java
// SalesNoteLinePricingMapper.toDomainTaxInfo (antes)
public static LineTaxInfo toDomainTaxInfo(SalesNoteLineEntity entity) {
    ProductVatType vatType = ProductVatType.findByCode(entity.getPricing().getTipivaart()).orElse(null);
    return new LineTaxInfo(vatType, VatRate.zero());   // ← siempre 0,00
}
```

Consecuencia: una línea rehidratada desde Wingest pierde su tipo impositivo; cualquier
consumidor del agregado (desglose de IVA, informe, recálculo) lee `0,00 %` en una línea
que en el ERP tiene `21,00 %`. La cabecera sí se rehidrata bien
(`SalesNoteTaxConfigurationMapper.toDomain` reconstruye el `TaxConfiguration` con los
`TPCIVA1..5`), de modo que **el dato needed ya existe**: lo que falta es pasarlo a la
línea.

Aparte, `SalesNoteDtoMapper.taxInfo` (línea 358) hace:

```java
if (dto == null) {
    return LineTaxInfo.create(null, null);   // ← Inválido: la factoría exige vatType
}
```

`LineTaxInfo.create` valida `vatType != null` y lanza `InvalidSalesNoteException("taxInfo.vatType")`:
un error de validación **con el nombre de campo equivocado** (lo que falta es el bloque
completo, no su categoría) y con apariencia de accidente, no de decisión.

## Scope

### In

- `sales/.../mapper/line/SalesNoteLinePricingMapper.java` — `toDomainTaxInfo` recibe el
  `TaxConfiguration` de cabecera y resuelve la tasa efectiva.
- `sales/.../mapper/SalesNoteLineEntityMapper.java` — `toDomain` recibe y propaga el
  `TaxConfiguration` de cabecera.
- `sales/.../application/mapper/SalesNoteDtoMapper.java` — tratamiento explícito de la
  línea sin bloque de impuestos.
- Tests: `SalesNoteLinePricingMapperTest` (nuevo), `SalesNoteLineEntityMapperTest`,
  `SalesNoteDtoMapperTest`.

### Out

- Cambiar el modelo físico de Wingest (`albfacli` no gana columna de tipo impositivo).
- Cambiar la semántica de `TPCIVA1..5` ni el DDL de `albfacca` (riesgo R1 abierto: el
  DDL real no está verificado).
- Modelar la exención en la cabecera (hoy la cabecera no la guarda; el read path usa
  `VatExemption.NONE`).
- El gateway de Wingest (todavía no existe: `SalesNoteLineEntityMapper` sólo lo usan los
  tests).

## Constraints

- **Java 25**, sin Lombok, sin Javadoc (sólo comentarios `//` con un *porqué*).
- **TDD estricto**: test rojo antes del código de producción (skill `tdd-strict`).
- **El VO posee su invariante**; el mapper traduce (skill `vo-construction`).
- Código, identificadores y tests en **inglés** (ADR-024).
- **Sin commits**: el owner es el usuario (AGENTS.md §9).

## Design decisions

1. **La tasa de la línea se resuelve con `TaxConfiguration.rateFor(vatType)`.** Es el
   mismo camino que usa el write path (`SalesNoteTaxConfigurationMapper.toEntity:38`), de
   modo que ida y vuelta son simétricas: la categoría viaja en la línea y el tipo
   impositivo en la cabecera, y la combinación de ambas devuelve la tasa.

2. **`TaxConfiguration` — no un `Map<ProductVatType, VatRate>` — es el parámetro.** Es el
   VO de dominio que la cabecera ya rehidrata (`SalesNoteEntityMapper:84`), y
   `rateFor` ya aplica las reglas del documento (exención → 0, sin tasas → 0). No se
   duplica la política de resolución en el mapper de línea.

3. **Sin categoría o sin tasa conocida → `VatRate.zero()`.** Es el mismo criterio
   leniente que ya aplica el read path (ADR-007): una fila heredada sin `TIPIVAART` o
   una cabecera sin `TPCIVA` para ese tramo no rompen la rehidratación.

4. **La cabecera es un parámetro del `toDomain`, igual que la divisa y el tipo de
   cambio.** La tabla de líneas no lleva esos datos (riesgo R7 ya documentado para el
   tipo de cambio); el llamante —futuro gateway— ya rehidrata la cabecera y puede
   entregarla. Las sobrecargas existentes se conservan y delegan con `TaxConfiguration`
   nulo, que es el caso "sin contexto de cabecera" → tasa 0.

5. **La cabecera no guarda la exención: `rateFor` con `VatExemption.NONE` no altera la
   tasa.** La exención sólo se materializa si el llamante entrega un `TaxConfiguration`
   con `VatExemption.EXEMPT`, que es lo que ocurre si el documento venía exento.

6. **Una línea sin bloque de impuestos es un defecto de payload, no una ausencia
   legítima.** `SalesNoteLineDto.taxInfo` es `@NotNull`, `SalesNoteLine.create` exige un
   `taxInfo` no nulo y `LineTaxInfo.create` exige una categoría no nula. El write path no
   puede saltarse esa invariante (el constructor *bypass* de ADR-007 está reservado al
   read path): una línea sin categoría escribiría `TIPIVAART = ''` en el ERP y
   escondería una clasificación fiscal ausente. Por eso `SalesNoteDtoMapper.taxInfo`
   lanza `InvalidSalesNoteException("lines.taxInfo")`, con el nombre del campo real, en
   lugar de `LineTaxInfo.create(null, null)`.

## Acceptance criteria

- [x] Una línea con `TIPIVAART = "N"` rehidratada con una cabecera cuyo `TPCIVA1 = 21`
      recupera `VatRate` `21,00`.
- [x] Una línea con `TIPIVAART = "R"` rehidratada con la misma cabecera (sin `TPCIVA2`)
      recupera `VatRate.zero()`.
- [x] Una línea con `TIPIVAART` vacío rehidrata una categoría ausente y tasa `0,00`.
- [x] Sin `TaxConfiguration` de cabecera la tasa rehidratada es `0,00`.
- [x] `SalesNoteDtoMapper` con una línea sin bloque de impuestos lanza
      `InvalidSalesNoteException` con el campo `lines.taxInfo`.

## Verification

- `./mvnw -pl sales test` — `Tests run: 477, Failures: 0, Errors: 0, Skipped: 0`,
  `BUILD SUCCESS` (incluye `ApplicationLayerDependencyTest`, 6/6). Verificado dos
  veces: por el escritor y otra vez por el padre sobre el diff final.
- RED observado:
  - `SalesNoteLinePricingMapperTest.line_with_normal_category_rehydrates_the_rate_of_the_normal_tramo`
    → `expected: 21.00 but was: 0.00` (firma nueva con el cuerpo viejo).
  - `SalesNoteLineEntityMapperTest.to_domain_rehydrates_the_vat_rate_from_the_header_tramo`
    → `no suitable method found for toDomain(...,TaxConfiguration)`.
  - `SalesNoteDtoMapperTest.toDomain_rejects_a_line_without_the_tax_block`
    → `expected: "lines.taxInfo" but was: "taxInfo.vatType"`.
- Revisión nativa (RDD activo): el `STATUS` preflight clasificó el candidato como
  `medium` (7 ficheros, 301 líneas) y devolvió el envelope de consentimiento
  `gentle-ai.review-integration.consent/v3`. **Declinado** por instrucción del
  propietario de la tarea: `action: "declined"`, `consent: "declined_this_candidate"`,
  `target_identity` coincidente, sin lineage ni registro creado.

## Progress

- [x] T1 — `SalesNoteLinePricingMapper.toDomainTaxInfo` resuelve la tasa con la cabecera.
- [x] T2 — `SalesNoteLineEntityMapper.toDomain` recibe y propaga el `TaxConfiguration`.
- [x] T3 — `SalesNoteLinePricingMapperTest` (nuevo) + `SalesNoteLineEntityMapperTest`.
- [x] T4 — defecto latente de `SalesNoteDtoMapper.taxInfo` + test en `SalesNoteDtoMapperTest`.
- [x] T5 — verificación con `./mvnw -pl sales test`.

## Pending

- El **gateway de Wingest** todavía no existe: hasta que lo entregue, ninguna
  llamada de producción usa la sobrecarga de 4 argumentos que rehidrata la tasa
  real. El cambio deja el contrato listo, no el consumidor.
- El cambio **queda commiteado por el owner**: `051ea93` — `feat(sales): rehydrate
  line vat rate from header tax configuration and validate dto taxInfo` (7 ficheros,
  +315/-8). Ningún commit lo hizo el agente (AGENTS.md §9).

## Route

**Delegated direct**: un escritor acotado. La implementación toca 3 ficheros de
producción no triviales (`SalesNoteLinePricingMapper`, `SalesNoteLineEntityMapper`,
`SalesNoteDtoMapper`) más sus tests: el *writer trigger* del ODD (≥ 2 ficheros no
triviales) dispara la delegación. La exploración previa (mapeo del IVA de la línea, la
cabecera y el DTO) la hizo el padre y va en el encargo del escritor.
