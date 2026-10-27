---
id: catalog-shared-conventions-refactor
module: transversal
title: "Refactor transversal de catalog: WarrantyDays a shared, ErrorSincronizacion a ProductSyncError y limpieza de comentarios"
status: closed
updated: 2026-10-27
rf: RF-6
---

# Feature: catalog-shared-conventions-refactor

## Objective

Refactor transversal sobre `catalog/` (y `shared/`) para cerrar tres deudas de convención
del repositorio:

1. Mover el value object `WarrantyDays` (y su excepción `InvalidWarrantyDaysException`)
   desde `catalog/domain/` a `shared/domain/valueobjects/temporal/`, con su suite de tests.
2. Renombrar la jerarquía sellada `ErrorSincronizacion` de `catalog/` a `ProductSyncError`
   (convención estricta de nombres en inglés; AGENTS.md §3).
3. Eliminar comentarios superfluos / redundantes / de estilo "ruido" en `catalog/` y en los
   ficheros de `shared/` afectados por el movimiento.

Sin commits: el owner es el usuario (AGENTS.md §9).

## Problem

- `WarrantyDays` es hoy un VO de un solo consumidor (`catalog/`), pero la garantía es un
  dato transversal: `sales/` y `purchasing/` la necesitarán. La skill `vo-construction` §5
  (criterio ADR-005 §6, "consumido por ≥ 2 módulos").place el VO en `shared/`, que ya
  aloja VOs de producto como `ProductVatType` (`shared/domain/valueobjects/tax/`).
  Esto **revierte** la decisión 8 de `odd/tasks/rf6-product-domain.md` ("los VOs de
  producto se quedan en `catalog/` hasta que un segundo módulo los consuma"), por
  instrucción explícita del owner.
- `ErrorSincronizacion` rompe la convención de nombres en inglés del proyecto. `customer/`
  y `provider/` tienen su propio `ErrorSincronizacion` (decisión diferida en
  `odd/tasks/audit-finding-9-error-hierarchy-defer.md`); **esta feature sólo toca
  `catalog/`**, tal y como pide el owner.
- El módulo `catalog/` arrastra comentarios de estilo "ruido" (banners de sección en
  tests) que contradicen AGENTS.md §3 ("el código debe ser autoexplicativo mediante
  nombres claros").

## Scope

### In

- `shared/domain/valueobjects/temporal/WarrantyDays.java` (nuevo, desde `catalog/`).
- `shared/domain/valueobjects/temporal/InvalidWarrantyDaysException.java` (nuevo).
- `shared/src/test/.../domain/valueobjects/temporal/WarrantyDaysTest.java` (nuevo).
- Borrado de `catalog/domain/valueobjects/WarrantyDays.java`,
  `catalog/domain/exception/InvalidWarrantyDaysException.java` y
  `catalog/src/test/.../domain/valueobjects/WarrantyDaysTest.java`.
- `catalog/application/usecase/ErrorSincronizacion.java` → `ProductSyncError.java`.
- Actualización de imports/referencias en `catalog/` (main + test).
- `docs/design/catalog/*.svg`: texto `ErrorSincronizacion` → `ProductSyncError`.
- Limpieza de comentarios en `catalog/` (main + test).

### Out

- `customer/` y `provider/` (su `ErrorSincronizacion` sigue intacto).
- `shared/domain/valueobjects/` — no se toca ningún VO existente.
- Cambios de comportamiento: refactor puro, cero cambios semánticos.
- ADR nuevo (la decisión dePromover `WarrantyDays` a `shared/` la registra el owner).

## Constraints

- **Java 25**; `JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`.
- **Sin Lombok**; records para VOs.
- **Doble vía de construcción (ADR-007)**: el compacto constructor público de
  `WarrantyDays` sigue con cuerpo vacío + comentario de referencia a ADR-007.
- **Java puro en `domain/`**: `shared/domain/` no importa nada de Spring ni de `catalog/`.
- **Sin Javadoc**; sólo comentarios `//` con un *porqué* real (AGENTS.md §3).
- **TDD**: refactor puro sin comportamiento nuevo → no hay RED que observar; la red de
  seguridad es la suite existente (`WarrantyDaysTest` movida, tests de catálogo) que debe
  seguir en verde tras cada movimiento.
- **Sin comandos git** que muten el índice o el historial (`git add`, `git commit`,
  `git push` prohibidos). Mover ficheros con `mv` del sistema, no con `git mv`.
- **Sin commits**.

## Design decisions

1. **`WarrantyDays` vive en `shared/domain/valueobjects/temporal/`.** Es una duración en
   días: `temporal/` ya agrupa los VOs de tiempo (`Date`, `DateTime`,
   `RegistrationDate`). `InvalidWarrantyDaysException` va al mismo paquete, como hacen
   `InvalidPaymentDaysException` (junto a `PaymentDays`) e `InvalidVatRegimeException`.
2. **La excepción cambia de superpaquete, no de jerarquía.** Sigue extendiendo
   `shared.domain.exception.DomainException`; sólo cambia su `package`.
3. **`ProductSyncError` se queda en `catalog/application/usecase/`.** El rename es
   nominal: cambiar el paquete sería una mudanza de capa sin petición y sin beneficio.
   `catalog/application/ports/TechnicalError` (puerto) NO se toca: convive con
   `ProductSyncError.TechnicalError` (error de aplicación) y ambos se nombran por
  -qualified references donde coexisten.
4. **Los comentarios de "porqué" se conservan.** Se eliminan sólo los comentarios que
   repiten lo que el código ya dice (banners `// --- DTO fixtures ---`, cabeceras de
   getters/constructores, "// Maps DTO to domain", "// Validates field"). Se conservan
   los que explican una restricción externa: ADR-007, Hibernate (`@Id` sin converter),
   columnas `char(N)` de Wingest, sanitización de PII, flags de tipo de producto.

## Task checklist

- [x] **T1** — Feature document + índice ODD.
- [x] **T2** — Mover `WarrantyDays` + `InvalidWarrantyDaysException` + `WarrantyDaysTest` a
      `shared/domain/valueobjects/temporal/`.
- [x] **T3** — Actualizar imports/referencias en `catalog/` (main + test).
- [x] **T4** — Renombrar `ErrorSincronizacion` → `ProductSyncError` en `catalog/`.
- [x] **T5** — Actualizar los SVG de `docs/design/catalog/`.
- [x] **T6** — Limpieza de comentarios en `catalog/` y en los ficheros de `shared/` afectados.
- [x] **T7** — Verificación: `./mvnw clean test` en el reactor completo en verde.

## TDD mode

**Excepción justificada: refactor puro.** No se introduce comportamiento nuevo, así que
no existe un RED que observar; la prueba de caracterización es la suite existente, que
debe permanecer verde tras cada movimiento. El único RED posible sería un fallo de
compilación por imports, que es exactamente lo que la verificación debe capturar.

## Acceptance criteria

- `grep -rn 'WarrantyDays' catalog/src` → sin imports del VO en `catalog/` (sólo usos con
  import de `shared`).
- `grep -rn 'ErrorSincronizacion' catalog/src docs/design/catalog` → vacío.
- `grep -rn 'com.digalco.erp.catalog.domain.valueobjects.WarrantyDays\|com.digalco.erp.catalog.domain.exception.InvalidWarrantyDaysException' .` → vacío.
- `shared/src/main/java/com/digalco/erp/shared/domain/` sin imports de Spring/JPA/`catalog`.
- `./mvnw clean test` → BUILD SUCCESS, 0 fallos, 0 errores.

## Verification evidence

```
./mvnw clean test (reactor completo) → BUILD SUCCESS — 27.9s
  ERP Bridge Test Support  Tests run:  21, Failures: 0, Errors: 0, Skipped: 0
  ERP Bridge Shared         Tests run: 763, Failures: 0, Errors: 0, Skipped: 0
  ERP Bridge Customer       Tests run: 584, Failures: 0, Errors: 0, Skipped: 0
  ERP Bridge Provider       Tests run: 486, Failures: 0, Errors: 0, Skipped: 0
  ERP Bridge Catalog        Tests run: 144, Failures: 0, Errors: 0, Skipped: 0
  ERP Bridge App            Tests run:  15, Failures: 0, Errors: 0, Skipped: 1
  → 2013 tests, 0 fallos, 0 errores (el skip de app/ es preexistente)

./mvnw -pl shared,catalog -am test  → BUILD SUCCESS (13.2s; reactor: evita el JAR obsoleto de ~/.m2, AGENTS.md §6.3)
./mvnw -pl shared,catalog -am verify → BUILD SUCCESS (22.5s; ITs de Testcontainers en verde: WingestCatalogGatewayIT 8/8)

grep -rn 'ErrorSincronizacion' catalog/src docs/design/catalog                                       → vacío
grep -rn 'catalog.domain.valueobjects.WarrantyDays|catalog.domain.exception.InvalidWarrantyDaysException' --include='*.java' . → vacío
grep -rn 'org.springframework|jakarta.persistence|com.digalco.erp.catalog' shared/.../valueobjects/temporal → vacío
grep -rn '/\*\*' catalog/src/main/java shared/.../valueobjects/temporal                              → vacío (sin Javadoc)
```

Spot check del orquestador: segunda ejecución de `./mvnw clean test` sobre el árbol ya
modificado → mismo resultado (BUILD SUCCESS, 2013 tests, 0 fallos, 0 errores).

### Nota sobre `grep '@Data'`

El chequeo `grep -rn 'lombok|@Data|@Builder'` produce un **falso positivo** sobre
`@DataJpaTest` (anotación de slice de Spring Boot) en `WingestCatalogGatewayIT`. No es
Lombok y es preexistente.

### Revisión nativa (RDD)

- `gentle-ai review mode status` → **on** (decidido por defecto; sin preferencia global ni
  clone-local fijada).
- STATUS (selectorless, `gentle-ai.review-integration/v2`, agente `opencode`) →
  `collect` con la input `intended_untracked_selection` (5 ficheros nuevos: `ProductSyncError`,
  los dos VOs en `shared/`, su test y este documento).
- START (comando devuelto verbatim por STATUS, lineage `review-0bd21ecd9b3e0cb7`) →
  `gentle-ai.review-integration.consent/v3`, `risk_level: medium`, 23 ficheros / 557 líneas.
- **Estado**: el candidato **no está revisado**. Este runtime no expone la herramienta
  `question` (UI nativa de selección única) que el contrato exige para presentar el
  envelope de consentimiento; sin ella no se puede presentar la elección de forma nativa
  ni relayarla como texto de chat, y no se concedió ni se denegó nada por cuenta propia.
  El lineage queda abierto para que el owner lo retome con su propia invocación.

## Next step

1. Owner: commit de los cambios (nada commiteado por decisión explícita).
2. Owner (opcional): revisar el candidato nativo pendiente — lineage
   `review-0bd21ecd9b3e0cb7`, target `sha256:e95a4a15b32c2e17433abcc5377d11218946a1f9ff41b257aff4619083f10867`
   — ejecutando la invocación `granted` o `declined` del envelope de consentimiento.
2. Owner: decidir si la promoción de `WarrantyDays` a `shared/` requiere un ADR propio
   (revierte la decisión 8 de `odd/tasks/rf6-product-domain.md`).
3. Owner (opcional): extender el mismo rename a `customer/` y `provider/`
   (`ErrorSincronizacion` → `CustomerSyncError` / `ProviderSyncError`), que hoy está
   diferido en `odd/tasks/audit-finding-9-error-hierarchy-defer.md`.

## Relevant files

- `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/temporal/` — destino del VO.
- `catalog/src/main/java/com/digalco/erp/catalog/application/usecase/` — `ProductSyncError`.
- `docs/design/catalog/` — diagramas SVG con el nombre del tipo de error.
