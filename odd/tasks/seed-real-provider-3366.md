---
id: seed-real-provider-3366
module: transversal
title: "Proveedor real 3366 (CHG-Meridian AG) y su población en los seeds de datos"
status: closed
updated: 2026-11-08
rf: RF-5, RF-8
---

# Feature: seed-real-provider-3366

## Goal

Incorporar el proveedor real **3366 / CHG-Meridian AG / DE146349520** (Grob-Gerau,
Hessen, Alemania) y su población **DE-64521 / GROB-GERAU** a los scripts de carga
de datos iniciales del proyecto:

- `app/src/main/resources/data.sql` — seed del perfil `test` (H2 `MODE=MSSQLServer`),
  **sin calificador de base de datos**;
- `test-support/src/main/resources/seed/` — seeds SQL que alimentan los IT contra
  SQL Server real (Testcontainers), para que el proveedor real esté disponible de
  forma homogénea en cualquier módulo.

## Why

El puente no tiene ninguna fila real de `proveedo` en ningún seed: el único
proveedor de las pruebas es un "Proveedor de prueba" sembrado por JPA dentro de la
transacción del test (`purchase`), que no existe en ningún ERP y no ejercita ningún
camino de datos reales. El catálogo `articulo` ya tiene su seed canónico real
(`wingest-articulo.sql`, `data.sql`); el catálogo de proveedores — que es el otro
catálogo maestro que el bridge resuelve por código — no lo tiene.

El proveedor 3366 es además el primer caso real **fuera de España** del proyecto:
fuerza a sembrar una población con `CODPAIS` no europeo, una forma de pago de
transferencia internacional (`XI`) y una dirección en `Hessen`.

## Scope

| Fichero | Cambio |
|---|---|
| `app/src/main/resources/data.sql` | `INSERT INTO poblacio` de `DE-64521` + `INSERT INTO proveedo` del proveedor 3366 (59 columnas, sin calificador) |
| `test-support/src/main/resources/seed/wingest-proveedo.sql` | seed canónico del proveedor 3366 y de sus datos maestros (`forpag` `XI`, `poblacio` `DE-64521`), protegido por `OBJECT_ID` para que cada base de datos de módulo solo ejecute lo que tiene |
| `test-support/src/main/java/.../MssqlSeedScripts.java` | `seedWingestProvider()` — punto de entrada del seed nuevo, junto a `seedWingestArticles()` |
| `purchase/src/test/java/.../PurchaseNoteLifecycleIT.java` | el IT consume el proveedor real 3366 del seed en vez del proveedor de prueba sembrado por JPA |

**Out of scope**: ningún cambio de mapeo, de contrato REST ni de dominio. Los IT de
`provider/` no consumen el seed nuevo: `WingestProviderGatewayIT` afirma el número
de filas de `proveedo` y una fila sembrada por script (que vive fuera de la
transacción del test) rompería esa aserción.

## Constraints

- `data.sql` corre contra el H2 `MODE=MSSQLServer` del perfil `test`: nada de
  calificador `COPEUR02.` (el catálogo no existe en H2), nada de sintaxis
  específica de un motor.
- Los booleanos se escriben como `0`/`1` (SQL Server `BIT` rechaza `TRUE`/`FALSE`).
- El seed de `test-support` se ejecuta con el mini-splitting de `MssqlSeedScripts`
  (separa por `;` y quita las líneas que empiezan por `--`): ninguna sentencia
  puede contener un `;` ni una línea que empiece por `--`.
- Orden de integridad referencial: `forpag` (`XI`) → `poblacio` (`DE-64521`) →
  `proveedo` (3366).
- Los valores físicos son los que escribe el propio puente:
  - `CIF` lleva el prefijo de país para un proveedor no español
    (`ProviderCifColumnTranslator`): `DE` + `146349520`.
  - `TIPIVACL2` = 2 (residencia UE) para un proveedor alemán.
  - `TIPIVA` = `M` (tipo de IVA por defecto de un proveedor sin régimen) y
    `REGIVA` = `''` (régimen ausente).
  - `ESTISO` = `0` (`IsoStatus.NONE`), `ACREEDOR` = 0 (`PROVIDER`).
  - `IRPFBASTOT` = `GFINBASTOT` = 1 (regla de proyecto que el puente siempre escribe).
  - `CODDIV` = `'   '` (centinela EUR de Wingest).
  - `USUPROP` con el mismo formato que `ProviderUsupropFormatter` produce.

## Tasks

- [x] T1 — Auditar el mapeo JPA de `proveedo` (59 columnas repartidas entre
  `ProviderEntity` y sus seis `@Embeddable`) y contrastarlo con la lista de
  columnas del `INSERT`: coincidencia exacta (verificado por `diff` sobre los
  nombres de columna).
- [x] T2 — `data.sql`: fila de `poblacio` (`DE-64521`) y fila de `proveedo` (3366)
  sin calificador de base de datos.
- [x] T3 — `test-support`: `seed/wingest-proveedo.sql` + `MssqlSeedScripts.seedWingestProvider()`.
- [x] T4 — `PurchaseNoteLifecycleIT`: el proveedor del albarán de compra es el 3366 real.
- [x] T5 — Verificación: `./mvnw test -pl provider,purchase` (requiere Docker) y
  `./mvnw test -pl app` (el smoke test es el único que ejecuta `data.sql`).

## Verification

| Check | Resultado |
|---|---|
| `./mvnw test -pl provider,purchase` | **BUILD SUCCESS** — provider 437 tests, purchase 171 tests, 0 fallos |
| `./mvnw verify -pl provider,purchase` | **BUILD SUCCESS** — provider 437 unit + **31 IT**, purchase 171 unit + **13 IT** (incluye `PurchaseNoteLifecycleIT`, que ahora resuelve el proveedor 3366 sembrado por script), 0 fallos |
| `./mvnw test -pl app` | **BUILD SUCCESS** — 35 tests, 0 fallos. El smoke test arranca el contexto con el perfil de test (H2 `MODE=MSSQLServer`) y ejecuta `data.sql`: el `INSERT INTO proveedo` de 59 columnas carga sin error |
| Columnas del `INSERT` vs. mapeo JPA | `diff` exacto: 59 columnas / 59 valores en los dos ficheros, sin omisiones ni duplicados |
| Sentencias del seed de `test-support` | 5 sentencias tras el mini-splitting de `MssqlSeedScripts` (forpag, poblacio delete, poblacio insert, proveedo delete, proveedo insert) |

## Deviations

1. El `INSERT` especificado traía **58 valores para 59 columnas** (faltaba un `0` en el
   último grupo). Lo detectó SQL Server al ejecutar el seed real — el H2 lo habría
   rechazado igual. Corregido en los dos ficheros y verificado por conteo.
2. El orden dentro de `@BeforeEach` de `PurchaseNoteLifecycleIT` se invirtió: los scripts
   se ejecutan **antes** del `persistAndFlush` de `forpag`. Con el `INSERT` de JPA
   primero, el `SELECT ... FROM dbo.forpag WHERE FORPAG = N'XI'` del script (en su
   propia conexión) se quedaba bloqueado por la fila `C1` sin confirmar: el seek por
   una clave ausente toma un *range lock* anclado en la fila no confirmada. El IT se
   colgaba indefinidamente.

## Follow-up

- `MssqlSeedScripts` no tiene guardas de idempotencia por tabla: cada script debe
  seguir el patrón `DELETE` acotado + `INSERT`. Queda documentado en la cabecera de
  `wingest-proveedo.sql`.
- `./mvnw install -DskipTests -pl test-support` es obligatorio después de tocar un
  script de seed: los builds `-pl` resuelven los módulos hermanos desde `~/.m2`
  (AGENTS.md §6.3), así que el módulo dependiente ejecutaría el script anterior.

## Next step

Ninguno. Los cambios quedan **sin commit** en el árbol de trabajo: el commit es
decisión del owner.
