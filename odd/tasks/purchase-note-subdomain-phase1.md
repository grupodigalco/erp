---
id: purchase-note-subdomain-phase1
module: purchase
title: "Particionar purchase/ por subdominio (purchase.note + purchase.invoice)"
status: closed
updated: 2026-11-17
phase: "1 de 2 (código) + 2 de 2 (documentación) — cerradas"
rf: RF-8, RF-8c, RF-8d
---

# Feature: purchase-note-subdomain-phase1

## Objetivo

Migrar el módulo `purchase/` del árbol plano (`purchase.{domain,application,infrastructure}`)
a la forma por subdominio (`purchase.note.*`) exigida por ADR-070 §2.4, dejando preparado
el andamiaje `purchase.invoice` para RF-2.

La migración se ejecuta en **dos fases**: la **Fase 1** (código Java, arranque Spring y guards
de arquitectura) y la **Fase 2** (documentación y diagramas UML). Ninguna toca la otra;
la Fase 2 no modifica código Java.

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

### Fase 2 — documentación y diagramas (sin tocar código Java)

- [x] **T10** — Diagramas UML de `docs/design/purchases/*.svg`: títulos de paquete (`pkg-title`)
      y referencias internas migrados a `purchase.note.*`; las 6 pestañas que quedaban
      cerca del borde inclinado se ensancharon para que el título quepa con holgura.
- [x] **T11** — Validación XML de los `.svg` modificados: `xmllint --noout` → 0 en los 6
      (y en el árbol completo de `docs/design/`).
- [x] **T12** — `docs/design/purchases/*.md`: rutas de paquete vigentes migradas y la línea
      `**Módulo**` alineada con el precedente de `sales` (`purchase` — subdominio `note`).
- [x] **T13** — `AGENTS.md`: la convención de paquetes de §3 admite las dos formas; la fila
      de ADR-067 cita `purchase/note/application/dto/`; la fila de ADR-070 refleja la
      ejecución; la regla de §10 sobre `ApplicationLayerDependencyTest` nombra los seis
      módulos y el patrón *subdomain-aware*.
- [x] **T14** — Adenda §8 en ADR-070: la partición de `purchase` está ejecutada (con sus
      dos precisiones: el adelanto respecto a RF-2 y el árbol de hojas propio del módulo).
      **Sin reescribir** §1 a §7.
- [x] **T15** — Índice `odd/README.md`: fila del feature.
- [x] **T16** — Verificación final: `grep` de los paquetes planos en `docs/design/` y
      `AGENTS.md` → vacío.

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


### Diagramas UML (Fase 2)

Los 6 `.svg` de `docs/design/purchases/` se migraron con un cálculo **geométrico**, no a ojo:
el ancho del `pkg-tab` se deriva de la longitud real del título (avance de 7,2 px por carácter
en una cara monoespaciada de 12 px, altura de caja 8,7 px) y se exige una holgura mínima de
**24 px** entre el final del título y el borde inclinado de la pestaña. El método se
calibró contra el diagrama de `sales` que el owner ya había ajustado a mano
(`536d3217`): reproduce su holgura mínima de 20,4 px, así que la métrica es la misma que
usa el ojo del owner.

| Fichero | Pestañas migradas | Pestañas ensanchadas |
|---|---|---|
| `audit-purchase-notes-usecase-ports.svg` | 4 | 1 (`http.controller`: 395 → 400) |
| `delete-purchase-note-usecase-ports.svg` | 5 | 2 (`http.controller`: 815 → 830; `domain.model.vo + shared.domain`: 1605 → 1650) |
| `purchase-note-header.svg` | 3 | 0 |
| `purchase-note-lines.svg` | 3 | 2 (`domain.model.vo + shared (Identificación y Producto)`: 490 → 560; `… (Valoración, Fiscalidad y Trazabilidad)`: 2145 → 2245) |
| `purchase-note-overview.svg` | 1 | 1 (`domain.model + domain.model.vo`: 410 → 505) |
| `sync-purchase-note-usecase-ports.svg` | 5 | 0 |

Tras el ajuste, **las 23 pestañas** del conjunto tienen una holgura de **≥ 24 px** y la más
ajustada queda en 24,4 px. Los estereotipos que también crecieron
(`«exception» · purchase.note.application.usecase`, `«exception» · purchase.note.domain.exception`)
se midieron con las métricas reales de Arial Italic (la pila de fuentes termina en
`Helvetica, Arial, sans-serif`): 227,7 px y 322,8 px dentro de cajas de 335 px y 700 px —
**caben con holgura**.

`docs/design/architecture-overview.svg` **no** se toca: dibuja el módulo a nivel de Maven
(`purchase/` con las capas `infrastructure` / `application` / `domain`), igual que hace con
`sales/`, que ya está particionado. No cita ninguna ruta de paquete.

## Notas

- El guard de `sales` (`ApplicationLayerDependencyTest`) es la referencia del patrón; el de
  `purchase` se diferencia en un punto: el nombre del puerto esperado se **deriva** del
  subdominio (`ErpPurchase<Concepto>*Gateway`), de modo que `note` exige
  `ErpPurchaseNote*Gateway` e `invoice` exige `ErpPurchaseInvoice*Gateway`.
- `purchase.invoice` **no** recibió el puerto placeholder `ErpPurchaseInvoiceGateway`: la Fase 1
  pidió un andamiaje vacío y el guard tolera el scaffold (con su marcador `.gitkeep`) sin
  dar un falso verde. El puerto llega con RF-2, que es cuando el subdominio deja de estar vacío.
- La partición se ejecutó **antes** de que entre RF-2, que ADR-070 §2.3/§2.4 ataba a ese
  mismo cambio. La adenda §8 de ADR-070 deja constancia del adelanto y de por qué no
  contradice la regla: lo que se adelantó es la **estructura**, no la capacidad.
