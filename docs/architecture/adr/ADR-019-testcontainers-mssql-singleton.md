# ADR-019: Tests de integración contra SQL Server real con Testcontainers (Singleton)

## Metadata

| Campo | Valor |
|---|---|
| **Estado** | Aceptado |
| **Fecha** | 2026-10-21 |
| **Alcance** | `shared/`, `provider/`, `customer/` (todos los tests de integración del proyecto) |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §7 (estrategia de testing — fijó Testcontainers como stack previsto, pero su §7.3 "no H2 para adapter tests" fue reinterpretado por una decisión posterior del SDD `customer_entity` que elegía H2 para todo; este ADR cierra esa reinterpretación); [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) (el ERP Externo es MSSQL — este ADR alinea el entorno de test con el de producción) |

---

## 1. Contexto

### 1.1 Los tests de integración no probaban el motor de destino

Los tests de integración (`*IT.java`) validaban el mapeo JPA contra el ERP
Externo (Wingest), que es **Microsoft SQL Server**. La suite se ejecutaba contra
**H2 en memoria** con `MODE=MSSQLServer`.

`MODE=MSSQLServer` es una **emulación de compatibilidad**, no SQL Server. La
emulación cubre un subconjunto: tipos, some collations y códigos de error. No
cubre el resto, y el resto es exactamente lo que un mapeo contra Wingest puede
romper.

### 1.2 Los tests de integración no se ejecutaban

`maven-failsafe-plugin` estaba declarado sólo en `<pluginManagement>` y el POM
raíz no tenía sección `<build><plugins>`. `spring-boot-dependencies` se
importa como **BOM**, no como parent, así que no aplicaba la activación por
defecto de failsafe. Surefire —activo por defecto— excluye `**/*IT.java`.

Resultado: `./mvnw verify` ejecutaba **cero** tests de integración. Los seis
`*IT.java` del repositorio eran código muerto: nadie había visto fallar
ninguno, porque ninguno se ejecutaba.

Esta decisión cubre también ese hueco: fijar la ejecución de `*IT` es parte
del mismo problema que el motor de base de datos.

### 1.3 Coste de un contenedor por clase

Testcontainers levanta un contenedor por clase de test por defecto. Con la
imagen oficial `mcr.microsoft.com/mssql/server` (~1.5 GB, ~30 s de arranque en
este host) y seis clases distribuidas en tres módulos, el coste sería de
varios minutos por ejecución de suite, sin Benefit.

---

## 2. Decisión

### 2.1 Motor: SQL Server real en Docker

Los tests de integración se ejecutan contra una instancia real de **Microsoft
SQL Server** en Docker, imagen oficial `mcr.microsoft.com/mssql/server:2022-latest`.

La imagen es **amd64-only** también en su tag `2025-latest` (verificado con
`docker manifest inspect --verbose`), por lo que en Apple Silicon corre
emulada. La nota de `docker-compose.yml` que afirma que esta imagen *"se rompe
con segfault bajo emulación QEMU en Apple Silicon"* **no se reproduce** con
`2022-latest`: el arranque bajo emulación se completó correctamente en este
host. Esa nota se acota a partir de ahora a las tags no verificadas.

El dialecto Hibernate es el que resuelve el propio motor (`SQLServerDialect`),
no uno fijado a mano.

### 2.2 Patrón Singleton: un contenedor, exposición por `@DynamicPropertySource`

El soporte de test arranca el contenedor de forma **estática y diferida** (un
único `static` por JVM de test) y expone su URL y credenciales mediante
`@DynamicPropertySource`, de modo que **la suite completa comparte el mismo
contenedor** en lugar de uno por clase.

Dos saltos de granularidad, resueltos explícitamente:

- **Dentro de un módulo**: Maven ejecuta cada módulo en su propia JVM, así que
  el `static` singleton equivale a **un contenedor por módulo**, no uno por
  suite global. Ése es el salto que evita el coste de §1.3.
- **Entre módulos**: el mismo contenedor se comparte mediante
  `withReuse(true)` (Testcontainers calcula un hash de la configuración y
  reutiliza la instancia ya arrancada) y/o mediante una URL externa
  proporciona por variable de entorno, que tiene prioridad sobre el
  arranque local. `withReuse(true)` exige `testcontainers.reuse.enable=true` en
  `~/.testcontainers.properties` — es una preferencia de la máquina, no del
  repositorio, y se documenta en el `README`.

### 2.3 Ubicación del soporte de test: módulo `test-support`

El soporte de test vive en un **módulo Maven propio** (`test-support`), que
`shared/`, `provider/` y `customer/` consumen en scope `test`.

Alternativas descartadas:

| Alternativa | Por qué se descarta |
|---|---|
| Duplicar el holder en cada módulo | Tres contenedores, DRY roto — y el repo ya arrastra duplicación previa (`SqlCapture` está triplicado byte a byte). |
| Publicar el `test-jar` de `shared` | Ata el soporte de test al módulo de dominio y mezcla fixtures de `shared` con los de los demás. El repo **no tiene hoy ningún artefacto `test-jar`** (0 coincidencias en los ocho POM), así que esta vía además introduce `maven-jar-plugin` y `type=test-jar` en varios POM. |

El módulo `test-support` no se empaqueta en la distribución de la aplicación:
es dependencia de `test` en todas partes.

### 2.4 Base de datos propia

El contenedor arranca en `master`, que **no es un destino válido** para
`ddl-auto`. El soporte de test crea una base de datos dedicada en el arranque y
expone la URL con `databaseName=<db>`.

### 2.5 Dependencias

El módulo `test-support` incorpora `org.testcontainers:testcontainers`,
`org.testcontainers:mssqlserver` y `com.microsoft.sqlserver:mssql-jdbc` en
scope `test`.

`org.testcontainers:mssqlserver` es una dependencia **nueva** y su versión se
gestiona en el `<dependencyManagement>` del POM raíz, como el resto del stack
de test (`AGENTS.md §1`). Este ADR es la justificación que `AGENTS.md §10`
exige para esa modificación.

`mssql-jdbc` **ya** estaba en el `<dependencyManagement>` raíz
(`13.4.0.jre11`); sólo faltaba declararlo en los módulos que ejecutan tests
de integración (antes sólo lo tenía `app/`, en scope `runtime`).

---

## 3. Consecuencias

### 3.1 Positivas

- Los tests de integración miden el motor real de Wingest, no una emulación.
- Los seis `*IT.java` pasan a ejecutarse de verdad: `./mvnw verify` deja de
  ser un verde vacío.
- El coste de arranque es **uno por módulo**, no uno por clase.
- La suite de test y el stack de dev (`docker-compose.yml`) hablan el mismo
  motor.

### 3.2 Negativas

- Los tests de integración pasan a **requerir Docker**. El entorno de CI debe
  tenerlo.
- El arranque del contenedor añade ~30 s (imagen ya descargada) al primer
  módulo de cada ejecución.
- H2 deja de ser el motor de los tests de integración: la semántica real de
  SQL Server puede **desplazar aserciones** que estaban fijadas contra H2
  (collation, tipos de excepción ante violación de `NOT NULL`, SQL emitido).
  Esas aserciones se re-fijan contra el motor real, que es el objetivo.
- H2 permanece en `app/` (smoke test) hasta que se decida su destino.

---

## 4. Deuda observada

1. `skills/tdd-strict/SKILL.md` §5 y su diagnóstico #6 exigen `@Container` /
   `@Testcontainers` en los tests de integración. El patrón Singleton de este
   ADR **no usa `@Container`** (el contenedor se inicia estáticamente, no por
   el extension model de JUnit), así que ese diagnóstico debe reconocer
   ambos patrones o el score miente sobre esta suite.
2. `docker-compose.yml` mantiene la nota sobre `mssql/server` y emulación; se
   acota (§2.1).
3. `AGENTS.md §6.2` dice que *"MSSQL not yet wired in production"* — el
   datasource de producción sigue sin configurarse, pero **el entorno de test
   ya es MSSQL real**. La nota debe distinguir ambas cosas.
4. El ADR-002 §7.3 ("no H2 para adapter tests") queda **restaurado** por este
   ADR: la decisión del SDD `customer_entity` que eligió H2 para todo, y que
   sólo justificaba "H2 es suficiente *para ese cambio*", pasa a ser la
   excepción acotada al alcance de aquel cambio.
5. La §6 de `skills/truncation-policy` sigue argumentando sobre la premisa
   "H2 no hace cumplir `@Column(length=N)`", que era cierta con el motor
   anterior y **ya no lo es**: SQL Server real sí la hace cumplir. La
   recomendación de fondo de esa §6 (el cap vive en el mapper; un campo
   round-trip que excede el límite del ERP produce `Result.Error` y la fila no
   se persiste) se mantiene y se refuerza, pero su *premise* hay que
   reencuadrarla. Tarea registrada en
   [`odd/tasks/truncation-policy-mssql-reframe.md`](../../../odd/tasks/truncation-policy-mssql-reframe.md).

---

## 5. Alternativas considered

| Alternativa | Veredicto |
|---|---|
| Mantener H2 y aceptarlo como emulación suficiente | Descartada: el riesgo del cambio no está en el mapeo que H2 ya cubría, sino en el que H2 emula de forma incorrecta. |
| `tc.sqlserver` / `databasecontainers/mssql` | Descartada: el requisito es la imagen oficial de Microsoft. |
| `mcr.microsoft.com/azure-sql-edge` (ARM64 nativo, ya usado en `docker-compose.yml`) | Descartada por requisito explícito; se deja como fallback documentado si la emulación deja de ser viable. |
| Un contenedor por clase (`@Container` estándar) | Descartada: multiplica el coste (§1.3). |
| Un servicio MSSQL externo fijo (docker-compose) en lugar de Testcontainers | Descartada para el desarrollo local: Testcontainers da aislamiento y limpieza; la variante de URL externa queda como **opción** dentro del patrón Singleton (§2.2). |
