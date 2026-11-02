---
id: canonical-test-customer-205
module: transversal
title: "Cliente canónico de pruebas 205 (GRUPO DIGALCO) en data.sql y en los fixtures de sales"
status: closed
updated: 2026-11-02
rf: RF-7
---

# Feature: canonical-test-customer-205

## Goal

Convertir el cliente real **205 / 32659953E / GRUPO DIGALCO** en el cliente
canónico de pruebas del proyecto:

- su fila de seed vive en `app/src/main/resources/data.sql` **sin calificador de
  base de datos**, ejecutable contra cualquier `DataSource` (H2 en local y
  MSSQL en Testcontainers);
- los fixtures y los IT de `sales/` usan ese mismo cliente (código 205) en vez
  del código arbitrario 42;
- el IT de sincronización de albaranes demuestra las dos caras de la regla de
  existencia del cliente (ADR-031): persistencia en `albfacca` **y** `albfacli`
  con cliente 205, y rechazo 422 `customer_not_found` sin filas huérfanas.

## Why

El `INSERT` que se añadió a `data.sql` con el calificador `COPEUR02.dbo.`
rompe el arranque local de la aplicación: `data.sql` se ejecuta contra el H2
`MODE=MSSQLServer` de `application-test.yml`, donde el catálogo `COPEUR02` no
existe (SQL Server responde `Invalid object name 'COPEUR02.dbo.clientes'`).
Además, el volcado de Wingest es de ancho fijo (`char`) y su relleno no es
portable: SQL Server ignora los espacios finales y H2 los conserva, así que el
mismo `INSERT` deja un NIF y un teléfono distintos en cada motor.

Mientras tanto, los IT de `sales/` seguían usando el cliente 42, que no
existe en ningún seed: el IT sembraba su propio cliente y no probaba que el
cliente canónico esté disponible para el resto de la suite.

## Scope

| Fichero | Cambio |
|---|---|
| `app/src/main/resources/data.sql` | `INSERT INTO clientes (...)` sin calificador; valores alineados con las longitudes de `CustomerEntity`; comentario sobre `forpag`/`SERFAC` |
| `customer/src/test/java/.../CustomerEntityMother.java` | `theCanonicalCustomer()` — el cliente 205 como fixture compartido |
| `sales/src/test/java/.../gateway/SalesNoteMother.java` | código de cliente 205 y nombre comercial `GRUPO DIGALCO` |
| `sales/src/test/java/.../usecase/SalesNoteDtoMother.java` | `aNoteDtoWithOneLine(...)` — un albarán con línea, para poder afirmar sobre `albfacli` |
| `sales/src/test/java/.../usecase/SyncSalesNoteUseCaseIT.java` | caso positivo (205 → `albfacca` + `albfacli`) y caso negativo (999999 → 422, cero filas huérfanas) |
| `app/src/test/java/.../ErpBridgeApplicationSmokeTest.java` | el smoke test deja de estar `@Disabled`: arranca el contexto con el perfil de test y comprueba que la fila 205 sembrada por `data.sql` es legible |

**Out of scope**: el seed de `data.sql` no se carga en los IT (el esquema de los
IT lo crea Hibernate con `ddl-auto: create-drop`), así que el cliente canónico
llega al IT por la fixture JPA, no por SQL.

## Constraints

- El `INSERT` tiene que ser válido en H2 (modo `MSSQLServer`) **y** en SQL
  Server: nada de sintaxis específica de un motor, nada de calificadores de
  base de datos.
- Los booleanos se escriben como `0`/`1` (SQL Server `BIT` rechaza `TRUE`/
  `FALSE`).
- Los valores de texto van sin el relleno del volcado: el relleno no es
  portable entre motores y rompe las comparaciones de código postal.
- Sin Lombok, sin `new` directo sobre entidades, fixtures en los paquetes de test.

## Tasks

- [x] T1 — Auditar `data.sql`: columnas del `INSERT` vs. mapeo de
  `CustomerEntity` (59 columnas, nombres idénticos) y longitudes declaradas.
- [x] T2 — Quitar el calificador `COPEUR02.dbo.` y ajustar los valores con
  relleno de ancho fijo (`CODPOS`, `ESTADO`, `PAIS`, `POB`, `CALBAN`,
  `CODPOSBAN`, `NOMBAN`, `IBAN`, `MANDATONUM`, `NUMPOLCRE`, `CODTER`, `LIBRE1`,
  `OBSINT`, `CIF`, `TEL1`, `CODBAN`, `REGIVA`, `TIPCLI`). Se conservan los
  centinelas de Wingest que sí son valores (`CODDIV` = tres espacios,
  `NOPAGINI1`/`NOPAGFIN1` = cinco espacios).
- [x] T3 — Verificar la integridad referencial del seed: `FORPAG = 'G0'` está
  dada de alta en el catálogo `forpag` del propio `data.sql`; `SERFAC = 1` no
  necesita fila maestra porque el puente no tiene tabla de series
  (`BillingSeries` es un enum del dominio).
- [x] T4 — Fixture del cliente canónico 205 en el test-jar de `customer/`
  (`CustomerEntityMother.theCanonicalCustomer()`).
- [x] T5 — Alineación de `SalesNoteMother` con el cliente canónico
  (`CUSTOMER_CODE = CustomerEntityMother.CANONICAL_CUSTOMER_CODE`, nombre
  comercial `GRUPO DIGALCO`).
- [x] T6 — `SalesNoteDtoMother.aNoteDtoWithOneLine(...)` para poder afirmar
  sobre `albfacli` (base 100.00, cuota 21.00, total 121.00 — los totales que
  el agregado exige para esa línea).
- [x] T7 — IT de `sales/`: caso positivo y caso negativo sobre el cliente
  canónico.
- [x] T8 — Verificación: `./mvnw -pl sales verify` (requiere
  `./mvnw -pl customer install -DskipTests` para publicar el test-jar,
  AGENTS.md §6.3).
- [x] T9 — Habilitar el smoke test de `app/`: el contexto arranca con el perfil
  de test (H2) y el test comprueba que la fila 205 del seed es legible. El
  guard se verificó en rojo reintroduciendo el calificador `COPEUR02.dbo.`: el
  contexto ya no arranca y los dos tests fallan.

## Verification

| Check | Resultado |
|---|---|
| `./mvnw -pl sales verify` | **BUILD SUCCESS** — 539 tests (surefire) + 17 ITs (failsafe), 0 fallos. `SyncSalesNoteUseCaseIT`: 4/4 verde |
| `./mvnw -pl customer verify` | **BUILD SUCCESS** — 547 tests + 34 ITs, 0 fallos |
| `./mvnw -pl app test` | **BUILD SUCCESS** — 20 tests, 0 skipped (con el smoke test habilitado) |
| Guard del seed en rojo | reintroduciendo `COPEUR02.dbo.`: `Failed to execute SQL script statement #78 of file [data.sql]` → el contexto no arranca, 2 errores, **BUILD FAILURE** |
| Arranque real con `data.sql` (H2 `MODE=MSSQLServer`) | `./mvnw -pl app spring-boot:run` → `Started ErpBridgeApplication in 3.745 seconds`, sin errores de script |
| Lectura de la fila sembrada en H2 | `codcli=205 \| nom=MARTÍNEZ LÓPEZ, TOMÁS \| nomcom=GRUPO DIGALCO \| cif=32659953E \| tel1=604038234 \| forpag=G0 \| serfac=1 \| codpos=15690` |
| El mismo `INSERT` en SQL Server 2022 real | ejecutado sin error contra `clientes` con los tipos del mapeo JPA **y** con FK a `forpag`; fila leída idéntica |
| El `INSERT` con el calificador anterior | `Invalid object name 'COPEUR02.dbo.clientes'` (SQL Server) — el motivo del arreglo |

## Follow-up

- Ninguno: el seed de `data.sql` queda protegido por el smoke test de `app/`,
  que es la única prueba que lo ejecuta. El motivo del `@Disabled` anterior
  (ADR-004 §2.3, «no adapter exists yet») está obsoleto: hoy `erp.adapter`
  vale `wingest` y el contexto arranca con los adaptadores Wingest.

## Next step

Ninguno. Los dos work-unit commits (`test(fixtures)` y `test(app)`) cierran el
feature.

