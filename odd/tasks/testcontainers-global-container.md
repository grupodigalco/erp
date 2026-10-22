---
id: testcontainers-global-container
module: transversal
title: "Un único contenedor SQL Server para todo el reactor, una BD por módulo"
status: closed
updated: 2026-10-22
rf: none
---

# Feature: testcontainers-global-container

## Objetivo

Que `./mvnw verify` levante **un único contenedor SQL Server para todo el
reactor** (no uno por módulo Maven), manteniendo **aislamiento de datos
completo** entre `shared`, `provider` y `customer` — y también entre
ejecuciones — sin penalizar el tiempo de arranque.

Contrato definido en **[ADR-020](../docs/architecture/adr/ADR-020-contenedor-mssql-unico-bd-por-modulo.md)**,
que modifica el §2.2 y §2.4 de ADR-019.

## Problema

Hoy (`MssqlTestContainer` con holder `static`):

- El singleton es **por JVM de test**, y Maven ejecuta cada módulo en su propia
  JVM → **3 contenedores** (uno por módulo con IT), cada uno con ~30 s de
  arranque en este host arm64.
- El único mecanismo cross-módulo (`withReuse(true)`) dependía de
  `~/.testcontainers.properties`, una preferencia de **máquina**, no del
  repositorio → en esta máquina está desactivado.
- Compartir una base de datos entre módulos (lo que haría posible un contenedor
  único) rompe el aislamiento de datos: filas de `shared/` visibles en el
  lookup de `customer/`, y PK sembradas en una ejecución anterior rompiendo
  ITs que hoy pasan.

## Por qué

1. **Coste de build**: 3 arranques de SQL Server (~90 s) frente a 1.
2. **Reproducibilidad**: el comportamiento del build no debe depender de una
   preferencia local no versionada.
3. **Aislamiento**: un contenedor compartido sólo es aceptable si cada módulo
   tiene su propia base de datos, recreada en cada ejecución.

## Alcance

| Dentro | Fuera |
|---|---|
| `test-support/`: resolución del nombre de BD por módulo, reset de la BD, reutilización del contenedor habilitada desde el POM raíz | Cambios en `src/main` de los módulos de negocio |
| POM raíz: `TESTCONTAINERS_REUSE_ENABLE=true` + `erp.test.mssql.database` para failsafe | Cambiar la URL externa (`ERP_TEST_MSSQL_URL`) — se mantiene tal cual |
| POM de `shared/`, `provider/`, `customer/`: property con el nombre de su BD | Migrar `app/` (sigue con H2) |
| ADR-020 + actualización de `AGENTS.md`, `README.md` y `skills/tdd-strict` | Reescribir artefactos históricos de `openspec/` |

## Restricciones

- **JAVA_HOME**: Java 25 (`/opt/homebrew/Cellar/openjdk/25.0.2/...`).
- **No tocar `<dependencyManagement>` del root pom** sin ADR (§10). Sólo se
  añaden dependencias en scope `test` al POM de `test-support`, con versiones
  ya gestionadas en el root (`junit-jupiter`, `assertj-core`).
- **Strict TDD**: RED → GREEN → REFACTOR; el RED debe fallar por **aserción**,
  no por error de compilación (`tdd-strict` §1).
- **No Lombok**, sin Javadoc, `record` para DTOs, artefactos técnicos en
  inglés.
- **Sin commits ni ramas automáticas**: el repositorio exige autorización
  explícita del usuario para `git commit` y para cualquier operación de rama
  (`AGENTS.md` §9).
- **`./mvnw -T` no soportado** para la capa IT (dos módulos arrancando a la vez
  pueden no coordinarse sobre el contenedor reutilizable).

## Decisiones de diseño

Ver ADR-020 §2. Resumen operativo:

- **D1** — Un contenedor para todo el reactor vía `withReuse(true)`, con el
  flag inyectado por el POM raíz (`<environmentVariables>` con
  `TESTCONTAINERS_REUSE_ENABLE=true`); no se usa system property porque
  Testcontainers 1.20.4 no la lee para este flag.
- **D2** — Base de datos por módulo: `erp_bridge_it_<módulo>`, resuelta por la
  property `erp.test.mssql.database` (explícita en el POM de cada módulo) con
  fallback al directorio del módulo (`user.dir`) y default `erp_bridge_it`.
- **D3** — Reset de la base de datos al arranque de cada módulo
  (`SINGLE_USER` → `DROP` → `CREATE`): aísla módulos y ejecuciones.
- **D4** — La URL externa (`ERP_TEST_MSSQL_URL` / `erp.test.mssql.url`) tiene
  prioridad y **mantiene su comportamiento actual**: URL y credenciales tal
  cual, sin provisionar bases de datos.
- **D5** — Toda la lógica nueva vive en `test-support/` y es testeable en
  unitario sin Docker (resolución de nombres + provisionado con doble).

## Tareas

| ID | Task | Estado |
|----|------|--------|
| T1 | RED — tests unitarios en `test-support/`: resolución del nombre de BD (propiedad / `user.dir` / default / saneado) y provisionado (reset con doble en memoria) | ✅ |
| T2 | GREEN — `MssqlDatabaseNames`, `MssqlAdminGateway`, `JdbcMssqlAdminGateway`, `MssqlDatabaseProvisioner` | ✅ |
| T3 | GREEN — `MssqlTestContainer` integrado: URL externa primero; si no, contenedor reutilizable + reset de la BD del módulo | ✅ |
| T4 | POM raíz: `TESTCONTAINERS_REUSE_ENABLE=true` + `erp.test.mssql.database` para failsafe; POM de `shared/`, `provider/`, `customer/` con su nombre de BD | ✅ |
| T5 | ADR-020 + actualización de `AGENTS.md` (§2, §5, §6.2, §7, §8.1), `README.md` (requisitos, comandos, convenciones) y `skills/tdd-strict/SKILL.md` §5 + anclas | ✅ |
| T6 | Verificación: `./mvnw verify` con **un** contenedor en `docker ps`, las tres BDs creadas y aisladas, suite verde | ✅ |

## Criterios de aceptación

- [x] `./mvnw verify` levanta **un** contenedor SQL Server para todo el reactor
      (verificado con `docker ps` durante la suite).
- [x] El segundo `./mvnw verify` **no** arranca un contenedor nuevo (el
      reutilizable sigue en pie).
- [x] `shared`, `provider` y `customer` usan **bases de datos distintas**
      (`erp_bridge_it_shared`, `erp_bridge_it_provider`, `erp_bridge_it_customer`),
      verificable con `SELECT name FROM sys.databases` sobre la instancia.
- [x] La base de datos de un módulo se **recrea** en cada build: no hay
      herencia de filas entre ejecuciones.
- [x] `ERP_TEST_MSSQL_URL` sigue teniendo prioridad y sin cambios de
      comportamiento.
- [x] La suite completa (`./mvnw verify`) queda **verde**.
- [x] Tests unitarios nuevos en rojo → verde, con cobertura de la rama de
      error (fallo de provisioning propagado).

## Verificación

- `./mvnw verify` (raíz) → **BUILD SUCCESS**, 44,9 s (primer build, contenedor
  recién arrancado).
- `docker ps --filter ancestor=mcr.microsoft.com/mssql/server:2022-latest`
  con muestreo cada 3 s durante toda la suite → **nunca más de 1 contenedor**
  en pie (4 muestras a 0 al inicio, 50 muestras a 1).
- Segundo `./mvnw verify` → **31,2 s** y **el mismo contenedor** (`c3c6f459aff3`
  antes y después): no se arranca nada nuevo.
- `SELECT name FROM sys.databases WHERE name LIKE 'erp_bridge_it%'` sobre el
  contenedor → `erp_bridge_it_customer`, `erp_bridge_it_provider`,
  `erp_bridge_it_shared`.
- `./mvnw -pl test-support test` → 8 tests verdes (5 de resolución de nombre,
  3 de provisionado).
- RED observado (8 fallos por aserción con cuerpos placeholder), no por error
  de compilación (`tdd-strict` §1).

## Notas de implementación

- `MssqlTestContainer` envuelve el `SQLException` del provisionado en
  `IllegalStateException`, conservando el comportamiento del antiguo
  `createDatabaseIfAbsent`; el provisionador propaga la excepción sin
  envolver.
- El `<configuration>` de failsafe vive en el `<build><plugins>` del POM raíz,
  así que aplica a todos los módulos; los módulos sin IT simplemente no lo
  usan.

## Revisión nativa (RDD)

RDD está activo (`gentle-ai review mode status` → `on`, decided by default). El
ciclo nativo llegó al paso de **consentimiento** y se quedó ahí:

- `gentle-ai review assess` → `risk: high` (`unassessable` por ficheros sin
  seguimiento), `review_due: true`.
- `gentle-ai review status --next-transition` → binding de lineage
  `review-353376bcde7304fd`, target
  `sha256:17c6c8eefdf8d3f3b7a6418920282ff8d55d6952521e289817a09828e1090537`,
  17 ficheros / 716 líneas, `risk_level: medium`.
- `gentle-ai review start --consent=relay` → envelope
  `gentle-ai.review-integration.consent/v3` con dos opciones (**Revisar este
  cambio** / **Omitir por ahora**).

**Resultado: revisión omitida para este candidato** (decisión del usuario).
La primera invocación de `declined` fue rechazada con `stale_target_identity`
—el documento de feature se había editado después de emitir el consentimiento,
así que el snapshot ya no coincidía—, se re-derivó la transición con
`review status` y se aplicó la invocación exacta de `declined` sobre el
binding fresco (`review-e7a6e30144234a0d`, target
`sha256:53c4a2cf0167c2a8f18a5a835de6468feb96db7fa4e0c86f99f2f19b49a7cc03`).
Validado: `action: declined`, `consent: declined_this_candidate`, identidad de
target coincidente.

El decline es **de candidato**: no desactiva RDD (que sigue activo) ni deja
constancia de revisión. La entrega la decide la política ordinaria del
repositorio.

## Próximo paso

Ninguno para este encargo. Deuda registrada:

- El contenedor reutilizable **queda vivo** entre builds: la limpieza es
  manual (`docker rm -f $(docker ps -q --filter label=org.testcontainers.reuse=true)`)
  y está documentada en el `README`.
- `./mvnw -T` (build paralelo) no está soportado para la capa IT.
- En modo URL externa (`ERP_TEST_MSSQL_URL`) el aislamiento entre módulos no lo
  garantiza el soporte de test: depende de la instancia externa.
