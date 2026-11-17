---
id: purchase-note-subdomain-phase1
module: purchase
title: "Particionar purchase/ por subdominio (purchase.note) — Fase 1: código, arranque y guards"
status: open
updated: 2026-11-17
phase: 1 of 2
rf: RF-8, RF-8c, RF-8d
---

# Feature: purchase-note-subdomain-phase1

## Objetivo

Migrar el módulo `purchase/` del árbol plano (`purchase.{domain,application,infrastructure}`)
a la forma por subdominio (`purchase.note.*`) exigida por ADR-070 §2.4, dejando preparado
el andamiaje `purchase.invoice` para RF-2.

**Esta es la Fase 1**: código Java, arranque Spring y guards de arquitectura. **No** toca
`docs/` ni los `.svg` de `docs/design/` (esas referencias se actualizan en la Fase 2).

## Contexto

ADR-070 fija la convención de paquetes por subdominio para los módulos con más de un
concepto de negocio. `sales/` ya la aplica (`sales.note` + `sales.invoice`); `purchase/`
sigue en el árbol plano. ADR-070 §2.4 ata la migración de `purchase` a la entrada de RF-2
(`purchase.invoice`) y la hace **atómica**: sin estado híbrido.

Esta fase ejecuta la parte estructural de esa migración y deja el subdominio `invoice`
scaffoldeado, sin lógica de negocio.

## Decisiones

| Decisión | Contenido | Origen |
|---|---|---|
| Forma del módulo | `purchase.note.*` + `purchase.invoice.*` (andamiaje) | ADR-070 §2.2, §2.3 |
| Hojas de `domain/` | Se mantiene `domain/model/` + `domain/model/vo/` — **no** se renombra a `domain/entities/` | ADR-070 §2.2 (el árbol de hojas es propio de cada módulo) |
| Hojas de `invoice` | `invoice/` replica el árbol de hojas **de `purchase`** (no el de `sales`), para que el módulo no tenga dos convenciones de hojas | ADR-070 §2.2 |
| Puertos | `purchase.note` conserva `ErpPurchaseNoteGateway` / `ErpPurchaseNoteAuditGateway`; `purchase.invoice` recibe `ErpPurchaseInvoiceGateway` (interfaz vacía, sin lógica) | ADR-008, ADR-070 §2.2, precedente `ErpSalesInvoiceGateway` |
| Contrato HTTP | No cambia: ni ruta, ni status, ni cuerpo de error | ADR-070 §2.5 |
| Controladores | Ni `@ConditionalOnProperty` ni lógica nueva | ADR-064 |
| Sin clases `*Command` | Ninguna clase nueva de comandos | ADR-067, ADR-069 |

## Task checklist

- [x] **T1** — Feature document `odd/tasks/purchase-note-subdomain-phase1.md`.
- [x] **T2** — Mover el árbol de producción `purchase/{domain,application,infrastructure}`
      → `purchase/note/{...}` (`git mv`, historial preservado).
- [x] **T3** — Mover el árbol de test `purchase/{application,domain,infrastructure}`
      → `purchase/note/{...}`.
- [x] **T4** — Reescribir `package` e `import` de `com.digalco.erp.purchase.{domain,application,infrastructure}`
      a `com.digalco.erp.purchase.note.{...}` en `purchase/`, `app/` y `test-support/`.
- [x] **T5** — Actualizar los literales de `@EnableJpaRepositories` y `@EntityScan` en
      `app/.../ErpBridgeApplication.java` a
      `com.digalco.erp.purchase.note.infrastructure.erp.wingest.{repository,entity}`.
- [x] **T6** — `PrecisionGuardTest` → `purchase/note/domain`.
- [x] **T7** — `ApplicationLayerDependencyTest` de `purchase` → patrón *subdomain-aware* de `sales`:
      subdominios derivados del filesystem, `note` e `invoice` obligatorios, sin capas planas
      en la raíz del módulo, aislamiento entre subdominios y convención de nombres de puertos.
- [x] **T8** — Andamiaje `purchase.invoice` (main + test) replicando la estructura de
      `sales.invoice` con `.gitkeep` en cada hoja vacía.
- [x] **T9** — Verificación: `grep` de paquetes planos, `./mvnw -pl purchase test`,
      `./mvnw -pl purchase verify` (ITs contra SQL Server real) y `./mvnw test` en el reactor.

## Fuera de alcance (Fase 2)

- Actualización de las rutas citadas en `docs/` (12 ADRs) y en `docs/design/*.svg`.
- Índice `odd/README.md` (se actualiza al cerrar la feature, con la Fase 2).

## Verificación

- `grep -rnE "com\.digalco\.erp\.purchase\.(domain|application|infrastructure)" --include="*.java" .` → **vacío**.
- `./mvnw -pl purchase test` → **BUILD SUCCESS**, Tests run: 400, Failures: 0, Errors: 0, Skipped: 0.
- `./mvnw -pl purchase verify` → **BUILD SUCCESS**, unitarios 400 + ITs 21 contra SQL Server real
  (Testcontainers): Tests run: 21, Failures: 0, Errors: 0, Skipped: 0.
- `./mvnw test` (reactor completo, 9 módulos) → **BUILD SUCCESS**, 48 s.

### Equivalencia del contenido movido

Los 103 ficheros de producción y los 55 de test movidos se compararon **byte a byte** contra
`HEAD`, aplicando sólo el renombrado de paquete: **0 divergencias**. La migración es un
movimiento puro de estructura; ningún nombre de clase ni de hoja cambió.

### Mutaciones ejecutadas contra el guard (cada una revertida después)

| Mutación | Resultado observado |
|---|---|
| Puerto renombrado a `ErpNoteGateway` (rompe la convención) | FAILURE (1) → `ErpNoteGateway does not follow the ErpPurchaseNote*Gateway port naming convention of the subdomain note` |
| Capa plana reintroducida en la raíz del módulo (`purchase/application/`) | FAILURE (1) → `src/main/java/com/digalco/erp/purchase/application` |
| `.gitkeep` borrado de una hoja del scaffold `invoice` | FAILURE (2) → `invoice: empty application/ports/ package without .gitkeep` + `invoice: application/ports declares no port source and no .gitkeep` |
| Hoja del scaffold `invoice` eliminada (`invoice/domain/model/`) | FAILURE (1) → `invoice: missing domain/model/ package` |
| Import cruzado `note` → `invoice` | FAILURE (1) → `ErpPurchaseNoteGateway.java: references package of subdomain invoice` |
| Literal de `@EntityScan`/`@EnableJpaRepositories` devuelto al paquete plano | FAILURE (10) en `PurchaseModuleWiringTest` → contexto Spring sin repositorios ni entidades de compra (falla **en runtime**, no compila) |

### Nota de entorno (AGENTS.md §6.3)

`./mvnw -pl app test` aislado resuelve los JAR hermanos desde `~/.m2`, no desde `target/classes`.
Con el JAR de `purchase` aún obsoleto en el repositorio local, los tests de `app` fallan con
`No qualifying bean of type '...WingestPurchaseNoteJpaRepository'`. **No es un defecto del
cambio**: el reactor (`./mvnw test`) resuelve los hermanos desde el build y pasa. Con
`./mvnw install -DskipTests` previo, `./mvnw -pl app test` también pasa (92 tests).


## Notas

- El guard de `sales` (`ApplicationLayerDependencyTest`) es la referencia del patrón; el de
  `purchase` se diferencia en un punto: el nombre del puerto esperado se **deriva** del
  subdominio (`ErpPurchase<Concepto>*Gateway`), de modo que `note` exige
  `ErpPurchaseNote*Gateway` e `invoice` exige `ErpPurchaseInvoice*Gateway`.
