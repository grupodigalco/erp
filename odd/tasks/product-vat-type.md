---
id: product-vat-type
module: transversal
title: "Tipo impositivo de IVA de producto (ProductVatType) de punta a punta en la sincronización de productos"
status: closed
updated: 2026-10-27
rf: RF-6
---

# Feature: product-vat-type

## Objective

Añadir el **tipo impositivo de IVA del producto** (`ProductVatType`) a toda la cadena de
sincronización de productos (RF-6):

- `shared/` — enum transversal `ProductVatType` con los códigos de Wingest
  (`N`, `R`, `S`, `L`, `T`) y su excepción de dominio.
- `catalog/domain/` — el agregado `Product` exige el tipo de IVA.
- `catalog/application/` — `ProductDto` declara el campo `vatType` y el mapper lo traduce.
- `catalog/infrastructure/` — la columna real `articulo.TIPIVAART` (`char(1) NOT NULL
  DEFAULT ''`) se mapea en `ProductEntity` y `ProductEntityMapper`.

## Problem

`articulo` tiene una columna `TIPIVAART` (`char(1) COLLATE Modern_Spanish_CI_AS
DEFAULT '' NOT NULL`) que hoy el bridge no escribe: el producto sincronizado nace en
Wingest sin tipo de IVA y Datom no puede comparar su valor con el del ERP Externo
(RF-6 exige que el producto quede sincronizado, no sólo creado).

El tipo de IVA es un valor **cerrado y compartido**: el mismo catálogo de tipos
(normal, reducido, super-reducido, especial, super-reducido especial) aplica a
artículos, líneas de venta y de compra. Por eso el enum vive en `shared/` y no en
`catalog/`: `sales/` y `purchasing/` lo reutilizarán (criterio de ≥ 2 consumidores de
ADR-005 §6).

## Scope

### In

- `shared/domain/valueobjects/tax/ProductVatType.java` — enum con `code()`,
  `description()`, `fromCode(String)` (estricto) y `findByCode(String)` (leniente).
- `shared/domain/valueobjects/tax/InvalidProductVatTypeException.java` — `DomainException`.
- `shared/.../tax/ProductVatTypeTest.java` — suite unitaria exhaustiva.
- `catalog/domain/entities/Product.java` — atributo obligatorio `vatType` + accessor.
- `catalog/application/dto/ProductDto.java` — campo `String vatType` con `@NotBlank`.
- `catalog/application/mapper/ProductApplicationMapper.java` — `toDomain` / `toDto`.
- `catalog/infrastructure/erp/wingest/entity/ProductEntity.java` — columna `TIPIVAART`.
- `catalog/infrastructure/erp/wingest/mapper/ProductEntityMapper.java` — ida y vuelta.
- Tests: `ProductTest`, `ProductDtoTest`, `ProductApplicationMapperTest`,
  `ProductEntityMapperTest`, `ProductMother`, `WingestCatalogGatewayIT`,
  `SyncProductUseCaseImplTest`, `ProductControllerSyncTest`, `ProductSyncFlowTest`,
  `ProductControllerSecurityTest`.

### Out

- El valor por defecto de negocio cuando Datom no manda `vatType`: el campo es
  **obligatorio** (400 si falta), no opcional con default.
- La reescritura de filas heredadas de Wingest con `TIPIVAART = ''`: la lectura las
  tolera (ver decisión 5), la escritura siempre lleva un código válido.
- `sales/` y `purchasing/`: todavía no consumen el tipo de IVA.

## Constraints

- **Java 25**, **sin Lombok**, **inyección por constructor** (AGENTS.md §1, §3).
- **Sin Javadoc**; sólo comentarios `//` con un *porqué* (AGENTS.md §3).
- **TDD estricto**: test rojo antes del código de producción (skill `tdd-strict`).
- **El VO posee su invariante**; el mapper traduce (skill `vo-construction`).
- **Contrato Swagger completo** en el campo nuevo del DTO (skill `swagger-contracts`).
- **Sin commits**: el owner es el usuario (AGENTS.md §9).

## Design decisions

1. **El enum vive en `shared/domain/valueobjects/tax/`, no en la raíz de
   `valueobjects/`.** La raíz de `shared/domain/valueobjects/` sólo contiene
   subpaquetes por capacidad (`address`, `tax`, `money`, …) y el subpaquete `tax` ya
   agrupa los VOs fiscales (`VatRegime`, `WithholdingRate`, `FinancialExpenseRate`).
   Un enum suelto en la raíz rompería la convención del árbol.

2. **Dos caminos de construcción, como el resto de VOs (ADR-007).**
   `fromCode(String)` es estricto y lanza `InvalidProductVatTypeException` (camino de
   escritura: DTO → dominio). `findByCode(String)` es leniente y devuelve `Optional`
   (camino de lectura: entidad → dominio). Un enum no necesita un constructor
   *bypass* porque sus instancias son finitas y conocidas.

3. **El tipo de IVA es obligatorio en todas partes.** En `catalog/` el producto no
   puede existir sin tipo de IVA: Datom siempre lo manda, el bridge lo exige en el
   DTO (`@NotBlank` → 400) y en el dominio (`Product.create` → `InvalidProductException`).
   El valor por defecto `N` (normal) se aplica **sólo** en los fixtures de test.

4. **El código es el valor persistido, no el `name()` del enum.** `articulo.TIPIVAART`
   guarda un único carácter (`N`, `R`, `S`, `L`, `T`); el `name()` de Java
   (`SUPER_REDUCED`) no cabe en la columna. El mapper escribe `vatType().code()`.

5. **La lectura tolera el `TIPIVAART` vacío de las filas heredadas.** La columna tiene
   `DEFAULT ''`, así que las filas escritas antes de este cambio guardan una cadena
   vacía, que no es un código válido. Si el mapper revalidara con `fromCode`, la
   sincronización de un producto heredado fallaría con un 500. Por eso el mapper
   entidad → dominio usa `findByCode(...)` y, si la fila no trae un código usable,
   conserva el tipo de IVA que envió Datom.

6. **El nombre del campo en el contrato HTTP es `vatType`.** El DTO expone el código
   (`"N"`), no el nombre del enum: es lo que Datom envía y lo que el ERP Externo
   entiende. El accessor del dominio es `vatType()` y su tipo es `ProductVatType`.

## Acceptance criteria

- [x] `ProductVatType.fromCode` resuelve los cinco códigos, ignora mayúsculas y
      espacios, y lanza `InvalidProductVatTypeException` ante `null`, vacío o código
      desconocido.
- [x] `Product.create(...)` con `vatType` nulo lanza `InvalidProductException`.
- [x] `ProductDto.vatType` ausente o vacío → 400 en el controller.
- [x] `ProductDto.vatType` con código desconocido → 422 (invariante del VO).
- [x] `articulo.TIPIVAART` se escribe con el código del producto.
- [x] La lectura de una fila con `TIPIVAART` vacío no rompe la sincronización.

## Verification

- `./mvnw -pl shared,catalog test` — `shared` 755 tests y `catalog` 152 tests, todos en
  verde (0 fallos, 0 errores).
- `./mvnw -pl shared,catalog verify` — IT de `catalog` contra SQL Server real
  (Testcontainers): 8 tests en verde, con `tipivaart` escrito y releído en `articulo`.
- `./mvnw test` (reactor completo) — 1998 tests en verde, `BUILD SUCCESS`.
- RED observado: la suite `ProductVatTypeTest` falló (29 fallos) contra una
  implementación stub antes de existir `fromCode` / `findByCode`. En el resto de capas
  el test depende de la firma nueva (`Product.create`, `new ProductDto(...)`), así que
  su RED fue de compilación y no de aserción.

## Progress

- [x] T1 — enum `ProductVatType` + excepción + suite unitaria en `shared/`.
- [x] T2 — `Product` (dominio) con `vatType` obligatorio.
- [x] T3 — `ProductDto` + `ProductApplicationMapper` (aplicación).
- [x] T4 — `ProductEntity` (`TIPIVAART`) + `ProductEntityMapper` (infraestructura).
- [x] T5 — fixtures, payloads y tests de controller.

## Route

Tarea pequeña y entendida de antemano (un campo nuevo que atraviesa cuatro capas ya
construidas): ejecución **directa inline**, sin delegar. No hay evidencia que mapear
más allá de los ficheros ya leídos, ni más de un fichero no trivial escrito a la vez
por capa.
