---
id: english-unification-tandas-2
module: transversal
title: "Tanda 2 de la unificación de idioma: proyecciones de shared, constantes residuales y metadatos"
status: closed
updated: 2026-10-27
rf: none
---

# Feature: english-unification-tandas-2

## Objective

Continuar la unificación de idioma a inglés iniciada en
`odd/tasks/codebase-language-consistency.md` (ADR-024), cubriendo los puntos que
esa feature dejó explícitamente **fuera de scope** y que el owner ha aprobado
para esta segunda tanda:

1. **Proyecciones transversales de `shared/`** — renombrar los componentes de
   `PostalCodeProjection` y `PaymentMethodProjection` a inglés.
2. **Constantes y flags residuales** — `TipcliColumnResolver`,
   `ProductTypeFlagsTranslator.Flags`, `MssqlSeedScripts`.
3. **Metadatos de build** — traducir las etiquetas `<description>` de los
   `pom.xml` que siguen en español.

## Problem

- `shared/application/projection/` es la API pública cross-module de datos de
  referencia (ADR-005, ADR-022, ADR-023). Sus componentes se llaman `codpos`,
  `forpag`, `des` y `recimp`: nombres físicos de columna Wingest filtrados al
  contrato de aplicación. La convención de ADR-024 («el código se escribe en
  inglés; el español sobrevive solo en mensajes user-facing y en nombres físicos
  de columna») distingue el **nombre físico** del **nombre del componente**;
  una proyección no es infraestructura, así que su vocabulario debe ser inglés.
- `customer/.../TipcliColumnResolver` expone `ACTIVITY_PARTICULARES` y
  `ACTIVITY_DISTRIBUCION`: identificadores de producción en español.
- `catalog/.../ProductTypeFlagsTranslator.Flags(boolean ser, boolean matprim)`
  replica el vocabulario de columna Wingest en un record de infraestructura.
- `test-support/.../MssqlSeedScripts.WINGEST_FAMILIA_SCRIPT` replica el nombre
  de la tabla `familia` en una constante de código.
- Los `<description>` de los nueve `pom.xml` están en español: metadatos de build
  leídos por herramientas, no mensajes de usuario.

## Scope

### In

- `shared/.../application/projection/PostalCodeProjection.java` —
  `String codpos` → `String postalCode` (accessor `postalCode()`).
- `shared/.../application/projection/PaymentMethodProjection.java` —
  `String forpag` → `String paymentMethodCode`, `String des` → `String description`,
  `boolean recimp` → `boolean recalculatePayments`.
- Todos los mappers, gateways, use cases, strategies y tests de `shared/`,
  `customer/` y `provider/` que consumen esas proyecciones.
- `customer/.../commercial/TipcliColumnResolver.java` —
  `ACTIVITY_PARTICULARES` → `ACTIVITY_INDIVIDUALS`,
  `ACTIVITY_DISTRIBUCION` → `ACTIVITY_DISTRIBUTION` (y sus usos/tests).
- `catalog/.../ProductTypeFlagsTranslator.java` — `Flags(boolean ser, boolean matprim)`
  → `Flags(boolean service, boolean rawMaterial)` (y sus usos/tests).
- `test-support/.../MssqlSeedScripts.java` —
  `WINGEST_FAMILIA_SCRIPT` → `WINGEST_FAMILY_SCRIPT`.
- Los `<description>` en español de `pom.xml`, `shared/pom.xml`,
  `customer/pom.xml`, `provider/pom.xml`, `catalog/pom.xml`, `sales/pom.xml`,
  `purchasing/pom.xml`, `app/pom.xml`, `test-support/pom.xml`.
- `skills/clean-architecture/SKILL.md` §5 — el ejemplo trabajado nombra los
  componentes antiguos de las proyecciones.
- Este documento y el índice `odd/README.md`.

### Out (exclusiones explícitas del owner)

- **Entidades JPA de Wingest** — `ProductEntity`, `CustomerEntity`,
  `FamilyEntity`, `PostalCodesEntity`, `PaymentMethodsEntity`,
  `ProviderEntityAddress`, `ProviderEntityPaymentMethod`: ni campos, ni
  getters/setters, ni métodos derivados de Spring Data, ni claves de reflexión
  de los Mothers.
- **Nombres físicos** — anotaciones `@Column(name = "...")` y `@Table(name = "...")`
  intactas.
- **Valores de negocio** — `"Particulares"`, `"Distribución"`, `"España"`, etc.
  son datos de Datom, no prosa.
- **Mensajes user-facing** — payloads 422 y textos de error aimed al consumidor.
- **Documentos ODD históricos cerrados** — no se reescriben (precedente de
  `codebase-language-consistency.md`).
- **Parámetros con código de columna** en utilidades de `shared/`
  (`CountryCodeResolver.resolve(tipivacl2, cif)`,
  `ResidenceTypeColumnCodes.typeOf(tipivacl2)`,
  `TipodniColumnCodes.typeOf(tipodni)`).

## Constraint: el nombre físico no viaja con el identificador

Regla que gobierna toda la feature:

| Categoría | Treatment |
|---|---|
| Nombre físico de columna Wingest (`CODPOS`, `FORPAG`, `RECIMP`, `SER`, `MATPRIM`) | Se conserva en la entidad JPA, en `@Column(name=...)` y en el literal de la columna |
| Componente de proyección (API cross-module) | Se renombra a inglés |
| Valor de dominio Datom ('Particulares', 'Distribución') | Se conserva |
| Prosa española (comentarios, `@DisplayName`, `<description>` de POM) | Se traduce al inglés |

## Tasks

- [x] **T1** — Feature document + espejo Engram (`odd/english-unification-tandas-2/tasks`).
- [x] **T2** — Proyecciones de `shared/`: renombrar componentes y actualizar los 3 módulos.
- [x] **T3** — Constantes residuales: `TipcliColumnResolver`, `ProductTypeFlagsTranslator`, `MssqlSeedScripts`.
- [x] **T4** — `<description>` de los `pom.xml` a inglés.
- [x] **T5** — `skills/clean-architecture/SKILL.md` §5 y `odd/README.md`.
- [x] **T6** — `./mvnw clean verify` en verde sobre el reactor completo (incluye ITs de SQL Server).

### Evidencia por tarea

| Tarea | Qué cambió | Verificación observada |
|---|---|---|
| T1 | Este documento + espejo Engram (`odd/english-unification-tandas-2/tasks`, observación #1008) | — |
| T2 | 2 records de `shared/application/projection/` + 8 clases de producción y 14 tests en `shared/`, `customer/`, `provider/` | RED observado: `cannot find symbol: method forpag() / des() / recimp() / codpos()` tras renombrar los componentes → GREEN: `BUILD SUCCESS` |
| T3 | `TipcliColumnResolver` (2 constantes), `ProductTypeFlagsTranslator.Flags` (2 componentes) + `ProductEntityMapper` + su test, `MssqlSeedScripts` (1 constante) | `grep -E 'ACTIVITY_PARTICULARES\|ACTIVITY_DISTRIBUCION\|WINGEST_FAMILIA_SCRIPT'` → 0 hits; `grep -E '\bser\(\)\|\bmatprim\(\)' catalog` → 0 hits |
| T4 | 9 `pom.xml` (solo `<description>`) | `grep -E '[áéíóúñÁÉÍÓÚÑ¿¡]'` sobre los `<description>` → 0 hits |
| T5 | `skills/clean-architecture/SKILL.md` §5; `odd/README.md` (fila en la tabla `transversal`) | — |
| T6 | — | `./mvnw clean verify` → **BUILD SUCCESS** en 47.9 s: **2108 tests**, 0 fallos, 0 errores, 1 skipped (el `@Disabled` `ErpBridgeApplicationSmokeTest` de `app/`, preexistente) |

### Diff por módulo

| Módulo | Ficheros de producción | Ficheros de test |
|---|---|---|
| `shared/` | 4 | 5 |
| `customer/` | 4 | 4 |
| `provider/` | 4 | 5 |
| `catalog/` | 2 | 1 |
| `test-support/` | 1 | 0 |
| `pom.xml` (raíz + 8 módulos) | 9 | — |
| `skills/clean-architecture/SKILL.md` | 1 | — |

Total: **39 ficheros modificados** (+93 / −93 líneas), más este documento y `odd/README.md`.

## Verification

- [x] `./mvnw clean verify` — **BUILD SUCCESS**, 2108 tests, 0 fallos, 0 errores, 1 skipped
      (pre-existente). Desglose: test-support 21, shared 783, customer 616, provider 518,
      catalog 155, app 15. ITs de SQL Server (Testcontainers) incluidos y en verde:
      `CustomerEntityMappingIT` 26, `ProviderEntityMappingIT` 24, `MssqlRuntimeIT` 1,
      `PostalCodesEntityMappingIT` 10, `WingestCategoryGatewayIT` 5,
      `PaymentMethodsEntityMappingIT` 5, más las clases `@Nested` de
      `WingestCustomerGatewayIT`, `WingestProviderGatewayIT` y `WingestCatalogGatewayIT`.
- [x] `grep -rn --include='*.java' -E '\.(codpos|forpag|des|recimp)\(\)'` sobre `shared/`,
      `customer/`, `provider/` → **0 hits**.
- [x] `grep -rn --include='*.java' -E 'ACTIVITY_PARTICULARES|ACTIVITY_DISTRIBUCION|WINGEST_FAMILIA_SCRIPT'`
      (repo completo) → **0 hits**.
- [x] `grep -rn --include='*.java' -E '\bser\(\)|\bmatprim\(\)'` en `catalog/` → **0 hits**.
- [x] Entidades JPA intactas: `grep -E 'getCodpos\(|getForpag\(|isRecimp\(|setSer\(|setMatprim\('`
      → **53 hits**, los accessors físicos siguen en su sitio.
- [x] Contrato REST intacto: los valores wire (`"CATALOGO"`, `"Particulares"`, `"Distribución"`)
      no se han tocado; solo cambian identificadores Java.
- [x] Sin Lombok, sin Javadoc nuevo, sin cambios de anotaciones `@Column` / `@Table`.

## Revisión nativa (RDD)

| Dato | Valor observado |
|---|---|
| `gentle-ai review mode status` | `on` (decided by default; global y clone-local sin fijar) |
| `gentle-ai review assess --untracked-scope=select ...` | `risk: medium`, `changed_paths: 41`, `changed_lines: 363`, `review_due: false` (`under_budget`) |
| START (v2) | `risk_level: medium`, `changed_files: 41`, `changed_lines: 363`; evidencia: *"not purely passive documentation"* + *"an executable change in app/pom.xml"* |
| Consentimiento | **`declined`** por el owner → `action: "declined"`, `consent: "declined_this_candidate"`, target `sha256:4de36b10…` verificado |
| Efecto | La declinación es **de este candidato**: no se crea registro de revisión, no se quema autoridad y las revisiones futuras siguen activas. La entrega sigue la política ordinaria del repositorio. |

Sin revisión nativa ejecutada, la verificación de este candidato es la del
escritor (RED/GREEN observados) más el spot check del orquestador
(`./mvnw clean verify` en verde sobre el reactor completo).

## Progress

Rama de trabajo: `refactor/shared-projections-and-constants-english`.

**Sin commits** — el owner commitea (AGENTS.md §9 y la instrucción explícita de la
tarea: *NO hagas commit ni push*).

Estado: **cerrada**. El código está implementado y `./mvnw clean verify` pasa en verde
sobre el reactor completo, incluidos los ITs de SQL Server. La revisión nativa de
este candidato fue **declinada** por el owner (declinación de alcance candidato),
así que no existe recibo de revisión: la entrega queda bajo la política ordinaria
del repositorio (commit del owner).

## Next step

1. Owner: revisar el diff y commitear.
2. Owner: decidir la siguiente tanda (parámetros de código de columna en `shared/`,
   mensajes user-facing, guard test anti-español).

## Relevant files

- `shared/.../application/projection/PostalCodeProjection.java` — proyección de códigos postales.
- `shared/.../application/projection/PaymentMethodProjection.java` — proyección de formas de pago.
- `customer/.../commercial/TipcliColumnResolver.java` — constantes de actividad.
- `catalog/.../ProductTypeFlagsTranslator.java` — flags SER/MATPRIM.
- `test-support/.../MssqlSeedScripts.java` — constante del script de seed.
- `docs/architecture/adr/ADR-024-english-only-codebase-language-convention.md` — la convención.
