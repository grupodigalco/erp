---
id: sales-note-line-hierarchy-integration-tests
module: sales
title: "Seed canónico de artículos y tests de integración de la jerarquía de líneas del albarán"
status: closed
updated: 2026-11-03
rf: RF-7
---

# Feature: sales-note-line-hierarchy-integration-tests

## Goal

Cerrar la fase de integración de la jerarquía de líneas del albarán (ADR-034):

1. **Seed de artículos** — incorporar al catálogo canónico de `articulo` los doce
   artículos reales del volcado de Wingest (equipos, ampliaciones de taller,
   ampliaciones de garantía, accesorios y consumos), con `CODFAM` normalizado
   contra el catálogo `familia` ya sembrado.
2. **Tests de integración** — demostrar en `WingestSalesNoteGatewayIT`, contra
   el SQL Server real de Testcontainers, que un albarán con un equipo base y
   dos ampliaciones (taller y garantía) se persiste con la jerarquía, los
   precios, los costes y los contadores esperados.

## Why

El seed actual de `articulo` sólo conoce dos artículos (`000100440`,
`HP00124`), de modo que la jerarquía de líneas nunca se ha probado contra
referencias reales: los códigos que los tests escriben en `albfacli.CODART`
eran cadenas sintéticas (`SKU-1`, `SKU-2`) que no existen en ningún catálogo.

Además, la persistencia de la jerarquía (ADR-034) sólo está cubierta por tests
unitarios del mapper y del codec. El camino que de verdad importa —el
`COMENTAR` escrito en SQL Server, los contadores reservados en bloque y los
importes de cada línea— no tiene ninguna prueba contra la base de datos real.

## Scope

| Fichero | Cambio |
|---|---|
| `app/src/main/resources/data.sql` | 12 artículos reales en el seed canónico de `articulo`, normalizados (sin calificador de base de datos, sin relleno de ancho fijo, booleanos `0`/`1`) |
| `test-support/src/main/resources/seed/wingest-articulo.sql` | **nuevo** — seed canónico de `articulo` para la suite Testcontainers (misma normalización) |
| `test-support/src/main/java/.../mssql/MssqlSeedScripts.java` | `seedWingestArticles()` — ejecuta el script anterior contra la base de datos del módulo |
| `sales/src/test/java/.../gateway/SalesNoteMother.java` | `aNoteWithAHierarchicalEquipment()` — albarán de 3 líneas con jerarquía + constantes de los artículos reales |
| `sales/src/test/java/.../gateway/WingestSalesNoteGatewayIT.java` | nueva clase anidada `HierarchicalLines` con 4 casos de integración; el `@BeforeEach` siembra el cliente canónico 205, el catálogo `forpag` real (`G0`) y los artículos reales |

**Out of scope**: la rehidratación de la jerarquía desde el formato legado
(`CODART` de referencia) no se toca — ya está cubierta por
`LineHierarchyRoundTripTest` y por los tests de `LegacySkuReferenceLineHierarchyStrategy`.

## Constraints

- **Sin valores ficticios**: cliente 205, forma de pago `G0` (`Recibo a la
  Vista`), tipo de IVA `N` (21 %), serie `MAIN` (1) y los artículos `HP00156`,
  `AMP00014`, `AMP00025`, `TECUSB`, `RATUSB`, `CABVGA18M` son filas reales del
  seed.
- El `INSERT` tiene que ser válido en H2 (`MODE=MSSQLServer`) **y** en SQL
  Server: nada de calificadores `COPEUR02.dbo.`, nada de relleno de ancho fijo
  (H2 conserva los espacios finales y SQL Server los ignora).
- El script de `test-support/` no lleva calificador de base de datos pero sí
  `dbo.`, como `wingest-familia.sql` (la base de datos del módulo es la del
  contenedor, no `COPEUR02`).
- El `DELETE` precede a los `INSERT` del script de `test-support/`: el script
  corre en una conexión propia, fuera de la transacción del test, así que sus
  filas sobreviven a cada test y un `INSERT` a secas reventaría con clave
  duplicada en el segundo test.
- Las aserciones de la fase 2 se hacen con SQL crudo contra el SQL Server real
  (`JdbcTemplate`), no contra el contexto de Hibernate.
- Sin Lombok, sin `new` directo sobre entidades de infraestructura fuera de sus
  fixtures, fixtures en los paquetes de test.

## Tasks

- [x] T1 — Auditar dónde vive el seed de `articulo`: `app/src/main/resources/data.sql`
  (perfil `test` del módulo `app`, H2) y, para la suite Testcontainers, un
  script nuevo en `test-support/src/main/resources/seed/`.
- [x] T2 — Añadir los 12 artículos a `data.sql` con la normalización de la casa
  (sin calificador, sin relleno, `0`/`1`, `CODFAM` del catálogo `familia`).
- [x] T3 — Crear `test-support/src/main/resources/seed/wingest-articulo.sql` con
  el mismo catálogo y `MssqlSeedScripts.seedWingestArticles()`.
- [x] T4 — `SalesNoteMother.aNoteWithAHierarchicalEquipment()`: equipo base
  `HP00156` (1200.00 / 800.00), ampliación de taller `AMP00014` (60.00 / 20.00)
  y ampliación de garantía `AMP00025` (90.00 / 10.00); base imponible 1350.00,
  cuota 283.50, total 1633.50, coste 830.00.
- [x] T5 — `WingestSalesNoteGatewayIT.HierarchicalLines`: cabecera y tres líneas
  persistidas; `COMENTAR` con el envelope JSON (rol, `parentLineNumber`,
  `mainComponent`); precios, costes y subtotales exactos; contadores `IDVENTA`,
  `IDLINEA` y `NUMALBCLI` reservados en bloque.
- [x] T6 — Verificación: `./mvnw -pl sales verify` (requiere Docker) y
  `./mvnw -pl app test` para el seed de `data.sql`.

## Verification

| Check | Resultado |
|---|---|
| `./mvnw -pl sales verify` | **BUILD SUCCESS** — 627 tests (surefire) + 25 ITs (failsafe), 0 fallos. La clase anidada `hierarchical lines` aporta 5/5 verde contra el SQL Server real |
| `./mvnw -pl app test` | **BUILD SUCCESS** — 21 tests, 0 fallos (el smoke test ejecuta `data.sql` contra el H2 `MODE=MSSQLServer`) |
| Seed de `data.sql` ejecutado por H2 | los 12 `INSERT` se ejecutan y `DELL01665.COMENTAR` queda con 2 apóstrofos (`24''`), 107 caracteres y el salto de línea del volcado intacto |
| Seed de `test-support/` ejecutado por SQL Server | `seedWingestArticles()` deja las 14 filas de `dbo.articulo` en `erp_bridge_it_sales`; el IT afirma que `HP00156`, `AMP00014` y `AMP00025` existen de verdad |
| Escapado de apóstrofos del volcado | `''''` produce 2 apóstrofos y `''` produce 1 (comprobado en H2 `MODE=MSSQLServer`): el seed escribe `''''` para reproducir el texto original |
| Contadores tras el alta jerárquica | `newcontador` = `("ZZ",99,"IDVENTA")` → 1, `("ZZ",99,"IDLINEA")` → 3 (un único bloque), `("B",2026,"NUMALBCLI")` → 101 (avanzado, nunca generado) |

## Next step

Ninguno. Las dos fases quedan cerradas: el seed canónico de artículos está en
`app/src/main/resources/data.sql` y en `test-support/src/main/resources/seed/wingest-articulo.sql`,
y la jerarquía de líneas está probada contra el SQL Server real.

## Key Learnings

- El `INSERT` de `articulo` no puede llevar el calificador `COPEUR02.dbo.`:
  `data.sql` corre contra el H2 del perfil `test`, donde ese catálogo no existe.
- El relleno de ancho fijo del volcado de Wingest no es portable entre H2 y
  SQL Server: el mismo `INSERT` deja valores distintos en cada motor.
- El script de `test-support/` se ejecuta en una conexión propia, fuera de la
  transacción del test, así que necesita un `DELETE` previo: sus filas no se
  deshacen al terminar cada test.
- El contador `NUMALBCLI` es la fila `("B", eje, "NUMALBCLI")` de `newcontador`
  que el bridge sólo avanza (nunca genera) con el número que envía Datom.
