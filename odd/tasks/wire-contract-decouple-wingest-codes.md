---
id: wire-contract-decouple-wingest-codes
module: transversal
title: "Desacoplar el contrato REST de los códigos físicos de Wingest (TIPIVAART y SERFAC)"
status: closed
updated: 2026-11-06
rf: RF-6, RF-7
---

# Feature: wire-contract-decouple-wingest-codes

## Goal

Que el contrato REST público con Datom hable **sólo** en tokens de dominio en inglés
semánticos, y que los códigos físicos de las columnas de Wingest (`TIPIVAART`, `SERFAC`)
vivan exclusivamente en los traductores de la capa de infraestructura.

## Why

Dos hallazgos de la revisión del contrato de wire:

- **H1 — `ProductVatType`**: los DTOs de `catalog/` (`ProductDto`) y de `sales/`
  (`SalesNoteVatRateDto`, `SalesNoteLineTaxInfoDto`, `SalesNoteVatBreakdownLineDto`) exponen
  y parsean los códigos físicos de Wingest (`"N"`, `"R"`, `"S"`, `"L"`, `"T"`). El contrato
  público habla el alfabeto del ERP externo, no el del dominio.
- **H3 — `BillingSeries`**: los DTOs y mappers de `sales/` viajan la serie como entero
  físico (`1`, `2`, `3`), que es el valor de la columna `SERFAC`.

Ambos son el mismo defecto: la frontera REST está atada al formato físico del ERP externo.
ADR-041 ya resolvió el caso gemelo del tipo de producto (token de wire = nombre de la
constante, en inglés) y dejó explícitamente `ProductVatType` fuera de aquel cambio
"porque su `code` es el valor físico de la columna". H1 y H3 son ese follow-up.

### Corrección de premisa: la columna física

El enunciado original de los hallazgos nombraba `TIPIVACL2`. **Es incorrecto.**
`TIPIVACL2` es la columna de **tipo de residencia** (1=ES, 2=UE, 3=no-UE, 4=Canarias),
escrita por `customer/` y `provider/` a través de
`shared/.../wingest/identification/ResidenceTypeColumnCodes.java`, y **no se toca**.

La columna de IVA es **`TIPIVAART`** (`char(1)`):

| Tabla | Módulo | Columna |
|---|---|---|
| `articulo` | `catalog/` | `articulo.TIPIVAART` |
| `albfacli` | `sales/` | `albfacli.TIPIVAART` |

La prosa de ADR-041 y de las tareas `product-type-english-contract.md`,
`sales-note-enums-case-insensitivity.md` y `product-vat-type-english-descriptions.md`
arrastra el nombre equivocado; ADR-042 lo corrige.

### Decisión de nomenclatura (owner, 2026-11-06)

Los tokens canónicos son `STANDARD`, `REDUCED`, `SUPER_REDUCED`, `SPECIAL`,
`SUPER_REDUCED_SPECIAL`. El owner eligió **opción A** (`SPECIAL` para el código `L`) frente
a la alternativa `EXEMPT` del enunciado original, porque:

- `L` es el **tramo 4** de `albfacli` — una tarifa especial **con base imponible**, no una
  exención (0%).
- `EXEMPT` ya está ocupado en el dominio de ventas por `VatExemption.EXEMPT`
  (`sales/.../domain/valueobjects/VatExemption.java`), que significa **exención a nivel de
  documento** (régimen `R3`/`R4`/… → 0%): otro concepto, en el mismo módulo.
- `docs/design/sales/sales-note-domain-design.md` §3.6 documenta `L` = "Especial".

`STANDARD` para `N` es un sinónimo directo de "tarifa general" y no requiere decisión.

## Scope

### `shared/`

| Fichero | Cambio |
|---|---|
| `shared/.../domain/valueobjects/tax/ProductVatType.java` | Se elimina el campo `code` (`N`/`R`/`S`/`L`/`T`) y sus accessors `code()`, `fromCode(String)` y `findByCode(String)`. Las constantes pasan a ser `STANDARD`, `REDUCED`, `SUPER_REDUCED`, `SPECIAL`, `SUPER_REDUCED_SPECIAL`. Se añaden `parse(String)` (estricto, lanza `InvalidProductVatTypeException`) y `findByValue(String)` (tolerante, `Optional.empty()`), con el mismo molde que `ProductType` (ADR-041). |
| `shared/.../infrastructure/erp/wingest/tax/ProductVatTypeColumnTranslator.java` (nuevo) | Único propietario de la correspondencia `ProductVatType` ↔ `TIPIVAART`. `toColumn(...)` escribe el código físico; `toDomain(...)` lee de forma tolerante (código en blanco o desconocido → `Optional.empty()`). Precedente: `shared/.../wingest/commercial/AgentColumnTranslator.java` (ADR-027). |
| `shared/src/test/.../tax/ProductVatTypeTest.java` | Se reescribe para el contrato nuevo. |
| `shared/src/test/.../wingest/tax/ProductVatTypeColumnTranslatorTest.java` (nuevo) | Ida y vuelta física ↔ dominio, incluida la lectura tolerante. |

### `catalog/`

| Fichero | Cambio |
|---|---|
| `catalog/.../application/dto/ProductDto.java` | `@Schema` documenta los tokens ingleses; `example = "STANDARD"`. |
| `catalog/.../application/mapper/ProductApplicationMapper.java` | Entrada: `ProductVatType.parse(dto.vatType())`. Salida: `product.vatType().name()`. Sin import de `infrastructure` (guard `ApplicationLayerDependencyTest`). |
| `catalog/.../infrastructure/erp/wingest/mapper/ProductEntityMapper.java` | `TIPIVAART` se escribe y se lee **sólo** a través de `ProductVatTypeColumnTranslator`. |
| `catalog/.../infrastructure/erp/wingest/entity/ProductEntity.java` | El comentario de la columna deja de listar los códigos físicos como si fueran el contrato. |

### `sales/`

| Fichero | Cambio |
|---|---|
| `sales/.../domain/valueobjects/BillingSeries.java` | Se elimina `code()` (el entero de `SERFAC`) y `findByCode(int)`/`fromCode(int)`. El token de wire es el nombre de la constante. `description()` se elimina: sin consumidores de producción, duplica el token (mismo argumento DRY que ADR-041 aplicó a `code()`). |
| `sales/.../application/dto/SalesNoteDto.java` | `series` pasa de `Integer` a `String`; `@Schema` documenta `MAIN \| RECTIFYING \| REVERSE_CHARGE`. |
| `sales/.../application/dto/SalesNoteVatRateDto.java`, `SalesNoteVatBreakdownLineDto.java`, `SalesNoteLineTaxInfoDto.java` | `@Schema` documenta los tokens ingleses del IVA; `example = "STANDARD"`. |
| `sales/.../application/mapper/SalesNoteDtoMapper.java` | Entrada: `enumValue(BillingSeries.class, dto.series(), "series")` y `ProductVatType.parse(dto.vatType())`. Salida: `series.name()` y `vatType().name()`. |
| `sales/.../infrastructure/erp/wingest/mapper/billing/BillingSeriesColumnTranslator.java` (nuevo) | Único propietario de `BillingSeries` ↔ `SERFAC` (1/2/3). |
| `sales/.../infrastructure/erp/wingest/mapper/identification/SalesNoteIdentificationMapper.java` | `SERFAC` se escribe y se lee **sólo** a través del traductor. |
| `sales/.../infrastructure/erp/wingest/entity/SalesNoteEntityIdentification.java` | El valor por defecto de `serfac` deja de estar hardcodeado (`1`) y pasa por el traductor. |
| `sales/.../infrastructure/erp/wingest/mapper/line/SalesNoteLinePricingMapper.java` | `TIPIVAART` se escribe y se lee **sólo** a través del traductor compartido. |
| `sales/.../infrastructure/erp/wingest/mapper/SalesNoteVatTramos.java` | Renombra la constante `NORMAL` → `STANDARD`. |
| `sales/.../domain/valueobjects/ShippingDetails.java` | Renombra la constante `NORMAL` → `STANDARD`. |

### Tests y fixtures

- `catalog/`: `ProductApplicationMapperTest`, `ProductDtoTest`, `ProductEntityMapperTest`,
  `ProductControllerSyncTest`, `ProductControllerSecurityTest`, `ProductSyncFlowTest`,
  `SyncProductUseCaseImplTest`, `ProductMother`, `ProductEntityMother`,
  `WingestCatalogGatewayIT`.
- `sales/`: `BillingSeriesTest`, `SalesNoteDtoTest`, `SalesNoteDtoMapperTest`,
  `SalesNoteDtoMother`, `SalesNoteSyncControllerTest`, `SalesNoteAuditControllerTest`,
  `SyncSalesNoteUseCaseTest`, `SyncSalesNoteUseCaseIT`, `SalesNoteEntityMapperTest`,
  `WingestSalesNoteGatewayIT`, `SalesNoteLineEntityMapperTest`,
  `SalesNoteLinePricingMapperTest`, `SalesNoteMother`, `SalesNoteTest`,
  `SalesNoteLinesIntegrityTest`, `SalesNoteSnapshotComparatorTest`,
  `SalesNoteAuditSnapshotMapperTest`.

### Lo que NO cambia

- **Los valores físicos de columna en SQL y fixtures**: `app/src/main/resources/data.sql` y
  `test-support/src/main/resources/seed/wingest-articulo.sql` siguen insertando
  `TIPIVAART = N'N'`; `sales/src/test/resources/ddl/albfacca.sql` sigue declarando
  `SERFAC numeric(2,0)`. Son valores de columna, no valores de wire.
- **Los payloads ejecutables y de manual testing sí cambian**, porque son valores de wire:
  `scripts/sales-audit/payloads/note-910{1,3,5}.json`,
  `docs/design/sales/sales-note-postman-payloads.md` y
  `docs/design/sales/sales-note-audit-postman-payloads.md`.
- **La auditoría** (`SalesNoteAuditSnapshotMapper`): compara `TIPIVAART` y `SERFAC` crudos.
- **`customer/` y `provider/`**: no consumen `ProductVatType` (verificado por grep). El
  `SERFAC` de `clientes` (`CustomerEntityOthersFields.DEFAULT_SERFAC = 1`) es la serie de
  facturación **del cliente**, un concepto distinto, en otro módulo: no se toca.
- **El diagrama** `docs/design/sales/sales-note-lines.svg`: los diagramas de `docs/design/`
  los valida el owner (AGENTS.md §10); se deja constancia del desfase en el ADR.

## Constraints

- **Java 25**, sin Lombok, inyección por constructor (AGENTS.md §1, §3).
- **Sin Javadoc**; sólo comentarios `//` con un *porqué* (AGENTS.md §3).
- **TDD estricto**: el RED es el test actualizado a la expectativa nueva; GREEN es la
  implementación; REFACTOR es la limpieza. No se inventa evidencia de RED/GREEN.
- **ADR-021 / ADR-027**: el traductor de columnas físicas vive en `infrastructure/`.
- **Guardas de capas**: `application` **no** importa `infrastructure` en ningún módulo.
- **Sin commits**: el owner commitea (AGENTS.md §9).

## Tasks

- [x] **T1** — Red/Green en `shared/`: `ProductVatType` pierde el código físico y gana
      `parse`/`findByValue`; nuevo `ProductVatTypeColumnTranslator` con sus tests.
- [x] **T2** — `catalog/`: DTO, mapper de aplicación, mapper de entidad y sus tests.
- [x] **T3** — `sales/` H1: los tres DTO de IVA, `SalesNoteDtoMapper` (ida y vuelta del
      IVA), `SalesNoteLinePricingMapper` y sus tests.
- [x] **T4** — `sales/` H3: `BillingSeries`, `SalesNoteDto.series`, `SalesNoteDtoMapper`
      (serie), `BillingSeriesColumnTranslator`, `SalesNoteIdentificationMapper`,
      `SalesNoteEntityIdentification` y sus tests.
- [x] **T5** — `docs/design/sales/sales-note-domain-design.md` §3.6 actualizado al diseño
      nuevo.
- [x] **T6** — ADR-042 redactada y registrada en el índice de `AGENTS.md`.
- [x] **T7** — `./mvnw clean test` en verde sobre el reactor completo.

## Verification

- `./mvnw clean test` — **BUILD SUCCESS** sobre el reactor completo: test-support 47,
  shared 926, customer 547, provider 467, catalog 140, sales 785, app 23
  (0 fallos, 0 errores, 0 skipped).
- `./mvnw verify` — **BUILD SUCCESS**, incluidos los `*IT` contra SQL Server real con
  Testcontainers (shared 34 IT, customer 31 IT, provider 8 IT, catalog 8 IT, sales 43 IT).
- RED observado (shared): tras reescribir los tests, `./mvnw clean test` falla por
  compilación (`cannot find symbol: STANDARD`, `cannot find symbol: method parse`).
- RED observado (sales): tras el cambio de `shared/`, `sales/` deja de compilar
  (`cannot find symbol: method code()` en `BillingSeries`).
- `ApplicationLayerDependencyTest` de `shared/`, `catalog/` y `sales/` en verde: ninguna
  capa `application` importa `infrastructure` (los mappers de aplicación resuelven el
  token con `ProductVatType.parse`, que vive en el dominio).
- `grep -rn '"vatType": "(N|R|S|L|T)"\|"series": [0-9]'` sobre `catalog/src` y `sales/src`
  → **sin hits**. Los valores físicos que quedan (`TIPIVAART = N'N'` en `data.sql` y en
  `test-support/.../wingest-articulo.sql`, `SERFAC numeric(2,0)` en el DDL, y las
  aserciones JPA de `ProductEntityMapperTest`, `SalesNoteEntityMapperTest`,
  `WingestCatalogGatewayIT` y `WingestSalesNoteGatewayIT`) son **valores de columna**, no
  valores de wire, y no cambian.
- 61 ficheros modificados, +387 / −415 (el diff es netamente negativo: el código físico
  sale del dominio).

## Deviaciones respecto al enunciado original

1. **La columna es `TIPIVAART`, no `TIPIVACL2`** (§Why). `TIPIVACL2` es el tipo de
   residencia y no se ha tocado.
2. **`EXEMPT` → `SPECIAL`** para el código `L`, por decisión del owner (2026-11-06): `L`
   es el tramo 4 (tarifa especial con base imponible) y `EXEMPT` ya lo ocupaba
   `VatExemption.EXEMPT` en el dominio de ventas.
3. **Tres ficheros fuera de la superficie prevista** necesariamente cambian, porque quitar
   un código físico de un enum de dominio rompe sus consumidores en otras capas:
   `sales/.../domain/entities/SalesNote.java` (`toString()`), `sales/.../gateway/WingestSalesNoteGateway.java`
   (dos `log.debug` que registraban el entero físico) y
   `app/src/test/.../ErpBridgeApplicationSmokeTest.java` (construye el `SalesNoteDto`
   programáticamente).
4. **`BillingSeries.description()` se elimina**: no tenía consumidores de producción y,
   con el token de wire igual al nombre de la constante, duplicaba la misma información.

## Progress

- 2026-11-06: mapa de alcance levantado (read-only). Corrección de la premisa de columna:
  `TIPIVAART`, no `TIPIVACL2`. Decisión de nomenclatura tomada por el owner: `SPECIAL`
  para el código `L`.
- 2026-11-06: T1–T2 (`shared/` + `catalog/`) implementados por un writer acotado.
- 2026-11-06: T3–T4 (`sales/`) implementados por un segundo writer acotado.
- 2026-11-06: T5–T7 (documentación y verificación) completados. **Sin commits** — el
  owner commitea (AGENTS.md §9).

## Route

Tarea sustancial (2 hallazgos transversales, 61 ficheros): **delegated direct** con dos
writers acotados y secuenciales (`shared/`+`catalog/`, luego `sales/`), porque el trabajo
prepara una escritura en más de dos ficheros no triviales y habría inflado el contexto
del padre. El padre conserva la decisión de diseño, las tres correcciones fuera de
superficie, la verificación (`clean test` + `verify`) y la documentación.
