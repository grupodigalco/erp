---
id: product-type-english-contract
module: catalog
title: "Contrato de wire del tipo de producto íntegramente en inglés: el token es el nombre de la constante"
status: closed
updated: 2026-11-06
rf: RF-6
---

# Feature: product-type-english-contract

## Objetivo

Unificar `ProductType` 100% en inglés: la constante Java **y** el valor de wire son el
mismo token (`CATALOG`, `SHOWCASE`, `KIT`, `PACK`, `PAVA`, `PROST`, `RESIDUE`,
`SERVICE`, `EXTENSION`, `WARRANTY`). Se elimina el campo `code` y con él la traducción
de español en el dominio.

## Problema

`ProductType` arrastra un decoupled wire value en español (`CATALOGO`, `ESCAPARATE`,
`RESIDUO`, `SERVICIO`, `AMPLIACION`, `GARANTIA`) introducido por ADR-024 §2.3 para poder
renombrar las constantes a inglés **sin tocar el contrato REST con Datom**. La razón
era externa: Datom, según el owner, ya enviaba `"CATALOGO"`.

Hoy esa razón **ha caducado**: Datom no tiene ninguna implementación desplegada, no
envía datos reales y todo se prueba con Postman. El contrato "previo" no existe, así
que el coste de fijarlo en inglés ahora es cero, mientras que el coste de dejarlo en
español es perpetuo: un token en español dentro de un enum cuyo resto está en inglés,
más una tabla de traducción que el dominio tiene que mantener.

## Por qué

- ADR-024 §2.1 ya establece el principio: *el español se queda donde nombra una cosa
  externa*. "CATALOGO" ya no nombra una cosa externa — no hay consumidor externo.
- ADR-024 §5.3 descartó "un enum por cada valor de wire en español" argumentando que
  el patrón `code()` conservaba el dato completo con una sola constante. Con el
  contrato unificado esa objeción desaparece: no hay dos cosas que conservar.
- `ProductType` **no se persiste** en Wingest: `ProductTypeFlagsTranslator` sólo deriva
  `SER`/`MATPRIM` y el tipo no es recuperable del ERP. No hay round-trip físico que
  preservar, sólo el contrato HTTP.

## Alcance

**Dentro**:
- `ProductType`: se elimina el campo `code`; `parse()` resuelve contra el nombre de la
  constante, case-insensitive.
- `ProductApplicationMapper`: emite `type().name()`.
- `ProductDto`: `@Schema` con `example = "CATALOG"` y la lista de valores admitidos.
- Tests y fixtures: `"CATALOGO"` → `"CATALOG"`, `"INVALIDO"` → `"INVALID"`.
- ADR-041 + fila en `AGENTS.md` §7.

**Fuera**:
- `ProductVatType` (`shared/`): su `code` es el valor físico de la columna Wingest
  `TIPIVACL2` (`N`, `R`, `S`, `L`, `T`), no un wire value de Datom. No se toca.
- El histórico de `odd/tasks/*.md` y `ADR-024`: son registros de lo que ocurrió, no
  estado actual. ADR-024 queda enmendado por ADR-041, no reescrito.
- Los mensajes de error user-facing: siguen en español (ADR-024 §2, excepción 1).

## Restricciones

- Sin Spring en los tests de dominio; el enum se prueba en JUnit plano.
- Un test por comportamiento, nombrados por comportamiento (`tdd-strict`).
- Nada de Lombok, records para DTOs, código y comentarios en inglés (ADR-024 §2).
- Sin `@Pattern` con la lista de valores en el DTO: duplicaría el conocimiento del
  enum (opción B descartada en `rf6-product-dto-validation.md`).

## Tareas

- [x] **T1** — `ProductTypeTest`: el contrato inglés pasa a ser el esperado (RED).
- [x] **T2** — `ProductType`: se elimina `code`, `parse()` resuelve por nombre (GREEN).
- [x] **T3** — `ProductApplicationMapper` + `ProductDto`: emisión y documentación en inglés.
- [x] **T4** — Tests y fixtures del módulo `catalog`: `"CATALOGO"` → `"CATALOG"`,
      `"INVALIDO"` → `"INVALID"`.
- [x] **T5** — ADR-041 + `AGENTS.md` §7 + índice de `odd/README.md`.
- [x] **T6** — Verificación: `./mvnw clean test` en verde.

## Criterios de aceptación

- [x] `ProductType` no contiene ningún token en español.
- [x] `ProductType.parse("CATALOG")` resuelve `ProductType.CATALOG`.
- [x] `ProductType.parse("CATALOGO")` lanza `InvalidProductTypeException` (el español
      deja de ser un valor válido).
- [x] `POST /api/products/sync` acepta `"type": "CATALOG"` y responde `"type": "CATALOG"`.
- [x] `POST /api/products/sync` con `"type": "CATALOGO"` responde 422.
- [x] `./mvnw clean test` en verde.

## Progreso

| Tarea | Ruta | Resultado |
|---|---|---|
| T1 | `catalog/.../domain/valueobjects/ProductTypeTest.java` | RED observado: 9 tests, 1 fallo + 3 errores — todos por la razón correcta (el enum resolvía contra el `code` español). |
| T2 | `catalog/.../domain/valueobjects/ProductType.java` | GREEN: se elimina el campo `code`; `findByCode` → `findByValue`, que resuelve contra `name()` case-insensitive. |
| T3 | `catalog/.../application/mapper/ProductApplicationMapper.java`, `catalog/.../application/dto/ProductDto.java` | El DTO emite `type().name()`; el `@Schema` documenta los diez tokens en inglés. |
| T4 | 6 ficheros de test de `catalog/` | `"CATALOGO"` → `"CATALOG"`, `"INVALIDO"` → `"INVALID"` (46 ocurrencias). |
| T5 | `docs/architecture/adr/ADR-041-...md`, `AGENTS.md`, `odd/README.md` | ADR-041 escrito (enmienda ADR-024 §2.3/§3.2); filas de índice actualizadas. |

**Decisión de diseño**: se elimina `code()` en lugar de mantenerlo con valores idénticos
al nombre. Dos campos con el mismo valor serían dos fuentes de verdad que pueden
desincronizarse en silencio; con el token igual al identificador, `name()` es el único
punto de emisión.

**Fuera de alcance, verificado**: `ProductVatType` (`shared/`) conserva su `code` porque
ese valor **es** el contenido físico de la columna Wingest `TIPIVACL2` (`N`, `R`, `S`,
`L`, `T`), no un wire value.

## Verificación

| Comprobación | Resultado |
|---|---|
| `./mvnw -pl catalog -am test -Dtest=ProductTypeTest` (RED) | 9 tests, 1 fallo + 3 errores — el fallo exigía el comportamiento nuevo. |
| `./mvnw -pl catalog -am test` (GREEN) | 139 tests, 0 fallos, 0 errores. |
| `./mvnw clean test` (reactor completo) | **2894 tests, 0 fallos, 0 errores** — `shared` 903, `customer` 547, `provider` 467, `catalog` 139, `sales` 768, `app` 23, `test-support` 47. |
| `./mvnw -pl catalog verify` (ITs contra SQL Server real) | 139 unit/slice + 8 IT, 0 fallos — el contenedor Testcontainers arranca y `articulo` persiste igual. |
| `grep -rn 'CATALOGO\|ESCAPARATE\|AMPLIACION\|RESIDUO\|SERVICIO\|GARANTIA' catalog/src` | 2 hits, ambos en `ProductTypeTest` verificando que `"CATALOGO"` **se rechaza**. |
| `grep -rn 'CATALOGO' --include='*.java'` (reactor) | 0 hits fuera de `catalog/` (`provider` sólo tiene el valor de negocio `"CTA-SERVICIO-B"`). |

## Siguiente paso

- **Unit of work cerrado** en un único commit atómico:
  `feat(catalog): unify the product-type wire contract in English` (autorizado por el
  owner).
- **Para Datom**: el contrato vigente es el de ADR-041. Los payloads de integración y
  Postman que usen `"CATALOGO"` deben pasar a `"CATALOG"`; el token español devuelve
  422.
- **Deuda abierta, fuera de esta unidad**: el guard test de convención de idioma que
  ADR-024 §7 dejó pendiente (ADR-041 §6).

