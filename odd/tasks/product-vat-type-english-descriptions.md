---
id: product-vat-type-english-descriptions
module: transversal
title: "Eliminar las descripciones en español del enum ProductVatType (shared)"
status: closed
updated: 2026-11-06
rf: RF-6
---

# Feature: product-vat-type-english-descriptions

## Goal

Eliminar los textos residuales en español del enum de dominio `ProductVatType`
(`shared/`), de modo que el código cumple la convención de idioma inglés del
codebase (ADR-024) sin tocar el contrato físico con Wingest.

## Why

El enum `ProductVatType` (`shared/domain/valueobjects/tax/`) declaraba un campo
`description` con literales en español (`"Reducido"`, `"Super-Reducido"`,
`"Especial"`, `"Super-Reducido-Especial"`). Ese accessor **no lo consume ninguna
lógica de producción**: el único punto de uso era su propio test unitario. Es
código muerto con prosa en español, es decir, una violación directa de ADR-024
(§2: identificadores, comentarios y literales de dominio en inglés).

El campo `code` (`N`, `R`, `S`, `L`, `T`) sí es carga útil: mapea 1:1 contra la
columna física `TIPIVACL2` de Wingest (ADR-041), y la lectura del catálogo y de
las líneas de venta depende de él.

## Scope

| Fichero | Cambio |
|---|---|
| `shared/src/main/java/.../domain/valueobjects/tax/ProductVatType.java` | Se eliminan el campo `description`, el parámetro homónimo del constructor y el accessor `description()`. El campo `code` y su accessor quedan intactos. |
| `shared/src/test/java/.../domain/valueobjects/tax/ProductVatTypeTest.java` | Se elimina el test `description_exposesTheFunctionalLabel`. Las aserciones de `code()`, `fromCode()` y `findByCode()` se mantienen sin cambios. |

### Out of scope

- **`code`**: se conserva por contrato físico con `TIPIVACL2` (ADR-041).
- **`InvalidProductVatTypeException`**: su mensaje es *user-facing* (payload 422
  que consume Datom) y, por tanto, está exento de la regla 1 de ADR-024. Se deja
  intacto para no alterar el contrato de error; los literales que lista son
  etiquetas de negocio, no código.
- **`ProductDto.vatType` (`@Schema(description = ...)`)**: descripción Swagger
  del contrato público, exenta por la misma regla 1.
- **`docs/design/sales/*.svg` y `*.md`**: documentación de diseño propiedad del
  owner; los diagramas se validan a mano y no se auto-verifican (skill
  `uml-diagrams` §5).

## Constraints

- **Java 25**, **sin Lombok**, **inyección por constructor** (AGENTS.md §1, §3).
- **Sin Javadoc**; sólo comentarios `//` con un *porqué* (AGENTS.md §3).
- **TDD estricto**: no aplica — la eliminación de código muerto no introduce
  comportamiento nuevo verificable; el RED sería un error de compilación por
  accessor inexistente, no una aserción. La prueba es la suite completa en verde.
- **ADR-024** — convención de idioma inglés del codebase.
- **ADR-041** — el token de wire del tipo de IVA es el código físico, no un texto.
- **Sin commits**: el owner es el usuario (AGENTS.md §9).

## Tasks

- [x] **T1** — Eliminar `description`, su parámetro de constructor y el accessor
      `description()` de `ProductVatType`.
- [x] **T2** — Adaptar `ProductVatTypeTest` al nuevo diseño.
- [x] **T3** — `./mvnw clean test` en verde sobre el reactor completo.

## Verification

- `./mvnw clean test` — **BUILD SUCCESS**: 2893 tests, 0 fallos, 0 errores,
  0 skipped (test-support 47, shared 902, customer 547, provider 467,
  catalog 139, sales 768, app 23).
- `ProductVatTypeTest` sigue ejecutando 39 invocaciones: sólo se retire el
  método `description_exposesTheFunctionalLabel`.
- `grep -rn "ProductVatType.*description\|\.description()" --include='*.java'`
  → ningún call site residual de `ProductVatType.description()`; los
  `.description()` que quedan pertenecen a `Product`, `BillingSeries`,
  `IsoStatus` y `PaymentMethodProjection`, sin relación con este enum.

## Progress

- [x] T1 — campo, parámetro de constructor y accessor eliminados.
- [x] T2 — test actualizado.
- [x] T3 — reactor completo en verde.

Rama: `fix/product-vat-type-descriptions-english` (desde `sales`).
**Sin commits** — el owner commitea (AGENTS.md §9).

## Route

Tarea pequeña y entendida de antemano: eliminación de código muerto en dos
ficheros ya leídos, sin investigación adicional ni decisión de diseño
pendiente. Ejecución **directa inline**, sin delegar (no se dispara ningún
trigger de delegación: un fichero no trivial de producción, un fichero de test
mecánico).

## Next step

1. Owner: revisar el diff y commitear.
2. Owner (opcional, decisión de contrato): unificar los literales del mensaje de
   `InvalidProductVatTypeException` y de la descripción Swagger de
   `ProductDto.vatType`, que hoy mezclan inglés con etiquetas en español.
