---
id: codebase-language-consistency
module: transversal
title: "Consistencia de idioma del codebase: identificadores y comentarios en inglés"
status: closed
updated: 2026-10-27
rf: none
---

# Feature: codebase-language-consistency

## Objective

Establecer y hacer verificable una convención de idioma única en el codebase: **todo el
código (identificadores, comentarios, tests) en inglés**, con dos excepciones acotadas:

1. Los mensajes dirigidos al usuario final / cliente de la API (payloads de error,
   textos literales, descripciones Swagger/OpenAPI — la spec vive en español).
2. Los nombres físicos de tablas y columnas del ERP legacy Wingest
   (`@Table(name = "articulo")`, `@Column(name = "TIPIVAART")`), que son restricciones
   externas inalterables.

Esta feature ejecuta la primera tanda de un plan de cuatro, aprobado por el owner:

| Tanda | Alcance | Riesgo |
|---|---|---|
| **C1** (esta feature) | Comentarios y `@DisplayName` en tests + nombres de métodos de test + variables locales de test | Bajo |
| **C2** | `ErrorSincronizacion` → `CustomerSyncError` / `ProviderSyncError` | Medio — requiere ADR |
| **C3** | `ProductType`: constantes en inglés + `code` explícito (patrón `ProductVatType`) | Alto — contrato REST con Datom |
| **C4** | `IsoStatus`: literales de `description()` en inglés | Bajo |

## Problem

- El repo mezcla español e inglés sin regla explícita: identificadores de producción en
  español (`ErrorSincronizacion`, `ProductType.CATALOGO`) conviviendo con inglés en el
  mismo paquete.
- AGENTS.md §3 dice *"Naming: domain methods in Spanish when from the SPEC"* — una convención
  que ya no aplica: `docs/requirements/SPEC.md` está escrito en inglés, así que **ningún**
  identificador del repo tiene cobertura SPEC para la exención del español.
- El precedente ya existe y es inconsistente: `catalog/` renombró su jerarquía de errores a
  `ProductSyncError` (`odd/tasks/catalog-shared-conventions-refactor.md`), mientras
  `customer/` y `provider/` conservaron `ErrorSincronizacion`.
- `odd/tasks/audit-finding-9-error-hierarchy-defer.md` difirió explícitamente el rename por
  una razón ("the name is intentional — Spanish for 'sync error'") que el owner ha revertido.
- ~430occurrences de español viven en `@DisplayName` y bloques de comentario de los tests,
  que es donde el coste de lectura se paga de verdad.

## Scope

### In

- `shared/`, `customer/`, `provider/`, `catalog/` — `src/test/java` (comentarios,
  `@DisplayName`, `@ParameterizedTest(name=...)`, nombres de métodos de test, variables
  locales de test).
- `customer/.../usecase/ErrorSincronizacion.java` → `CustomerSyncError.java`.
- `provider/.../usecase/ErrorSincronizacion.java` → `ProviderSyncError.java`.
- `catalog/.../domain/valueobjects/ProductType.java` — constantes en inglés + campo `code`.
- `provider/.../domain/valueobjects/IsoStatus.java` — literales de `description()` en inglés.
- Documentación: `AGENTS.md` (§3 + §7), ADR-024 (nuevo), ADRs que nombran el tipo renombrado,
  skills que lo usan en ejemplos de código, `odd/README.md`, este documento,
  `odd/tasks/audit-finding-9-error-hierarchy-defer.md`, diagramas SVG de `docs/design/`.

### Out

- **Campos de las entidades JPA y su vocabulario Wingest** (`codpos`, `forpag`, `codart`,
  `des`, `recimp`, `tipodni`, `tipivacl2`, `cif`, …), sus accessors, los métodos derivados
  de Spring Data y las claves de reflexión de los Mothers. Decisión del owner: **Opción C**
  (se mantienen) — el mapeo 1:1 con la infraestructura heredada Wingest justifica no tocar
  ~600 puntos de derived-queries y reflection.
- `shared/application/projection/PostalCodeProjection` y `PaymentMethodProjection`
  (componentes `codpos`/`forpag`/`des`/`recimp`): API pública cross-module registrada en
  ADR-022 / ADR-023. Requiere su propia decisión.
- Parámetros con código de columna Wingest en las utilidades de `shared/`
  (`CountryCodeResolver.resolve(tipivacl2, cif)`, `ResidenceTypeColumnCodes.typeOf(tipivacl2)`,
  `TipodniColumnCodes.typeOf(tipodni)`).
- `catalog/.../ProductEntity` (campos `codart`, `des`, `comentar`, `diasgar`, `obsoleto`,
  `eanconten`, `ser`, `matprim`, `codfam`, `tipivaart`) y `ProductTypeFlagsTranslator.Flags`.
- `customer/.../TipcliColumnResolver` (constantes `ACTIVITY_PARTICULARES` /
  `ACTIVITY_DISTRIBUCION`) y `test-support/.../MssqlSeedScripts.WINGEST_FAMILIA_SCRIPT`:
  identificadores de producción en español, pero **fuera de los puntos 2/3/4** que el owner
  aprobó para esta tanda. Pendiente de la siguiente.
- `InvalidCountryException` ("Invalid pais …"): mensaje user-facing → exento por regla 1;
  cambiarlo altera el payload 422 que consume Datom.
- `catalog/pom.xml` y los `pom.xml` de los demás módulos (descripciones en español).
- `openspec/` (historial read-only) y `docs/sdd-*` (informes de verificación históricos).

## Constraint: qué NO se renombra

El identificador `codpos` es el nombre de la **columna física** `CODPOS` de Wingest; no es
una decisión de idioma. Por eso sobrevive en la entidad JPA, en el método derivado de Spring
Data y en la clave de reflexión del Mother — pero **no** como prosa.

Regla aplicada de forma consistente en toda la feature:

| Categoría | Treatment |
|---|---|
| Nombre físico de columna Wingest (`CODPOS`, `FORPAG`, `TIPIVACL2`, `CIF`, …) | Se conserva donde identifica la columna |
| Nombre de región del DDL legacy ("Identificación", "Dirección", "Pago", …) | Se traduce — es prosa, no una restricción |
| Valor de dominio Datom ('Particulares', 'Distribución', 'Recogerán', 'España', …) | Se conserva — es dato de negocio |
| Prosa española (comentarios, `@DisplayName`) | Se traduce al inglés |

## Tasks

- [x] **T1** — Feature document + espejo Engram (`odd/codebase-language-consistency/tasks`).
- [x] **T2** — C3: `ProductType` con constantes en inglés y campo `code` (TDD: RED → GREEN).
- [x] **T3** — C4: `IsoStatus.description()` en inglés.
- [x] **T4** — C2: `ErrorSincronizacion` → `CustomerSyncError` / `ProviderSyncError`.
- [x] **T5** — C1: limpieza de comentarios y `@DisplayName` en los tests de los 4 módulos.
- [x] **T6** — ADR-024 + `AGENTS.md` + ADRs afectados + skills + `odd/README.md` + SVG.
- [x] **T7** — `./mvnw clean verify` en verde sobre el reactor completo.

### Evidencia por tarea

| Tarea | Qué cambió | Verificación observada |
|---|---|---|
| T2 | `catalog/.../ProductType.java` reescrito con campo `code` + `findByCode`; `ProductApplicationMapper.toDto` emite `code()`; `ProductTypeFlagsTranslator` con los casos nuevos | RED observado (7 errores de compilación: `cannot find symbol CATALOG/SHOWCASE/.../code()`) → GREEN (147 tests, 0 fallos) |
| T3 | `provider/.../IsoStatus.java` — 5 literales a inglés | RED observado (`expected "Approved by certificate/ISO" but was "Aprovado por certificado/ISO"`) → GREEN (487 tests, 0 fallos) |
| T4 | `ErrorSincronizacion.java` → `CustomerSyncError.java` / `ProviderSyncError.java` (`git mv`), 16 ficheros Java actualizados | `grep ErrorSincronizacion --include='*.java'` → 0 hits; 584 + 487 tests, 0 fallos |
| T5 | 55 ficheros de test en `shared/`, `customer/`, `provider/`, `catalog/` | 52 + 158 + 40 + 72 = **322 `@DisplayName`** traducidos; ~170 líneas de comentario; 63 métodos de test renombrados; 5 variables locales renombradas |
| T6 | ADR-024 (nuevo), 11 ADRs enmendados, `AGENTS.md` (§3 + §7), 6 skills, 2 SVG, `odd/README.md`, este documento, `odd/tasks/audit-finding-9-error-hierarchy-defer.md` | `grep -rn ErrorSincronizacion skills/ docs/design/` → 0 hits |
| T7 | — | `./mvnw clean verify` → **BUILD SUCCESS**, 2093 tests, 0 fallos, 0 errores, ITs de SQL Server incluidos |

### Diff por módulo

| Módulo | Ficheros de test modificados |
|---|---|
| `shared/` | 12 |
| `customer/` | 25 |
| `provider/` | 13 |
| `catalog/` | 6 |

## Verification

- [x] `./mvnw clean install -DskipTests` — baseline verde antes de tocar nada.
- [x] `./mvnw verify` — baseline verde (486 + 144 + 24 + 31 + 15 tests, 0 fallos).
- [x] `./mvnw clean verify` — **BUILD SUCCESS**: 2093 tests, 0 fallos, 0 errores, 0 skipped
      (21 test-support + 763 shared + 20 customer + 584 customer + 32 provider +
      487 provider + 31 catalog + 147 catalog + 8 app).
- [x] Contrato REST intacto: `ProductControllerSyncTest` sigue afirmar
      `$.type == "CATALOGO"` en las dos direcciones (entrada y respuesta).
- [x] `grep -rn --include='*.java' -E '[áéíóúñÁÉÍÓÚÑüÜ¿¡]'` sobre los 4 módulos: cada hit
      restante es un valor de negocio, un wire value, un nombre de columna o un
      mensaje user-facing.

## Progress

La feature se ejecuta en una sola tanda sobre la rama `audit/codebase-language-consistency`.
**Sin commits** — el owner es quien commitea (AGENTS.md §9).

Estado: **cerrada**. El código está implementado y `./mvnw clean verify` pasa en verde
sobre el reactor completo, incluidos los ITs de SQL Server. El commit lo hace el owner.

## Next step

1. Owner: revisar el diff y commitear.
2. Owner: decidir las tandas fuera de scope (proyecciones de `shared/`, `ProductEntity`,
   `ProductTypeFlagsTranslator`, parámetros de código de columna en `shared/`).
3. Owner: considerar un guard test que detecte identificadores en español (§ Verification).
4. Owner: decidir si los documentos ODD **cerrados** que nombran `ErrorSincronizacion`
   se reescriben. Precedente aplicado: **no** — los documentos cerrados son registros
   históricos de lo que se decidió en su momento (así se dejó `rf6-product-application.md`
   tras el rename de `catalog/`). Los documentos **draft** e **in-progress**, que sí
   describen código por escribir, sí se actualizaron.

## Relevant files

- `catalog/.../domain/valueobjects/ProductType.java` — constantes inglesas + `code`.
- `shared/.../domain/valueobjects/tax/ProductVatType.java` — patrón de referencia para T2.
- `customer/.../application/usecase/CustomerSyncError.java` — jerarquía de errores renombrada.
- `provider/.../application/usecase/ProviderSyncError.java` — jerarquía de errores renombrada.
- `docs/architecture/adr/ADR-024-english-only-codebase-language-convention.md` — la convención.
