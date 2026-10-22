# ADR-020: Un único contenedor MSSQL para todo el reactor, con base de datos por módulo

## Metadata

| Campo | Valor |
|---|---|
| **Estado** | Aceptado |
| **Fecha** | 2026-10-22 |
| **Alcance** | `test-support/`, `shared/`, `provider/`, `customer/`, POM raíz |
| **Modifica** | [ADR-019](./ADR-019-testcontainers-mssql-singleton.md) §2.2 ("un contenedor por módulo") y §2.4 ("base de datos propia") |
| **Decisiones relacionadas** | ADR-019 (Singleton estático por JVM + Testcontainers), ADR-002 §7 (estrategia de testing), ADR-001 §2.2 (instancia única, un solo escritor) |

---

## 1. Contexto

### 1.1 Lo que hace hoy el soporte de test

`test-support/.../MssqlTestContainer.java` es un holder `static` con arranque
diferido: un contenedor por **JVM de test**. Los 7 `*IT.java` del repo
(`shared/` 2, `provider/` 3, `customer/` 2) extienden `AbstractMssqlIT` y
comparten el contenedor **dentro** de su módulo.

### 1.2 Por qué eso son tres contenedores, no uno

Maven ejecuta cada módulo en su **propia JVM** (surefire/failsafe con
`forkCount=1` por defecto; ningún POM del repo lo sobrescribe). Un `static` en
Java no cruza procesos. Resultado medido de `./mvnw verify`: **tres
contenedores** de `mcr.microsoft.com/mssql/server:2022-latest` arrancados
secuencialmente (uno por módulo con IT), cada uno con su arranque de ~30 s en
este host arm64 (emulación amd64).

El ADR-019 §2.2 ya documentaba este salto de granularidad y lo delegaba a dos
mecanismos, ambos **ajenos al repositorio**:

- `withReuse(true)`, que exige `testcontainers.reuse.enable=true` en
  `~/.testcontainers.properties` (preferencia de máquina);
- la URL externa `ERP_TEST_MSSQL_URL`.

En esta máquina no existe `~/.testcontainers.properties`, así que el reuse está
desactivado y el resultado es 3 arranques por build.

### 1.3 Por qué "un contenedor" no basta: el estado de la base de datos

Un contenedor único compartido por los tres módulos significa una instancia
única de SQL Server. Si los tres módulos apuntan a la **misma base de datos**,
el aislamiento de datos entre ellos se pierde: las filas que `shared/` inserta
en `CODPOS` las puede leer `customer/` en su lookup de códigos postales, y un
`PRIMARY KEY` violado por una fila sembrada en una ejecución anterior puede
hacer fallar un IT que hoy pasa.

El aislamiento, por tanto, no se consigue con un contenedor: se consigue con
**una base de datos por módulo dentro de ese contenedor**, y con un **reset de
esa base de datos al inicio de cada módulo**, que garantiza tanto el
aislamiento entre módulos como el aislamiento entre ejecuciones (una base
persistida entre builds arrastraría filas de la ejecución anterior).

---

## 2. Decisión

### 2.1 Un único contenedor para todo el reactor: `withReuse(true)` habilitado desde el repositorio

El soporte de test sigue usando el mismo holder `static`, pero el contenedor
**se reutiliza entre módulos y entre builds** mediante el mecanismo de
*reusable containers* de Testcontainers, que calcula un hash de la
configuración del contenedor (imagen, contraseña, variables de entorno) y
reutiliza la instancia ya arrancada cuando el hash coincide.

Para que el reuse no dependa de la máquina, el **POM raíz** inyecta la
variable de entorno `TESTCONTAINERS_REUSE_ENABLE=true` en la JVM de failsafe
(`<environmentVariables>`). En Testcontainers 1.20.4,
`TestcontainersConfiguration.environmentSupportsReuse()` resuelve el flag desde
la variable de entorno `TESTCONTAINERS_REUSE_ENABLE` o desde
`~/.testcontainers.properties`; **no** lee una system property
(`-Dtestcontainers.reuse.enable=true` no tiene efecto — verificado sobre el
bytecode de `TestcontainersConfiguration` 1.20.4).

Consecuencias asumidas de forma explícita:

- El contenedor **queda vivo entre builds** (Testcontainers no detiene un
  contenedor marcado como reutilizable). Beneficio: el segundo build y
  siguientes no pagan el arranque (~30 s). Coste: hay que limpiarlo a mano —
  `docker rm -f $(docker ps -q --filter label=org.testcontainers.reuse=true)` —
  y queda documentado en el `README`.
- El hash de configuración es idéntico en los tres módulos (misma imagen, misma
  contraseña, mismo `acceptLicense()`), así que los tres apuntan al **mismo**
  contenedor.
- **`./mvnw -T` (build paralelo) no está soportado para la capa IT**: dos
  módulos arrancando a la vez pueden no coordinarse sobre el contenedor
  reutilizable. La capa IT se ejecuta secuencialmente.

### 2.2 Base de datos por módulo, con reset en cada arranque de módulo

El nombre de la base de datos se resuelve en este orden:

1. La system property `erp.test.mssql.database` — **explícita por módulo**,
   fijada en el `<properties>` de cada POM de módulo (`shared`,
   `provider`, `customer`): `erp_bridge_it_shared`,
   `erp_bridge_it_provider`, `erp_bridge_it_customer`.
2. Derivación del **directorio del módulo** a partir de `user.dir` (último
   segmento), como fallback para ejecuciones que no pasan por el POM (IDE,
   `mvn test` con `-Dtest=...`): `erp_bridge_it_<módulo>`.
3. El valor por defecto `erp_bridge_it`.

Al arrancar, el soporte de test **resetea su base de datos**: si existe, la
pasa a `SINGLE_USER` con `ROLLBACK IMMEDIATE` y la elimina; después la vuelve a
crear. El reset ocurre en el arranque de la JVM del módulo, es decir **una vez
por módulo y por build**, antes de que cualquier contexto de Spring levante su
esquema (`ddl-auto: create-drop`).

Esto garantiza:

- **Aislamiento entre módulos**: cada módulo tiene su propia base de datos.
- **Aislamiento entre builds**: la base de datos de un módulo se recrea en cada
  build, así que no hereda filas de la ejecución anterior (esto es lo que
  permite, a su vez, que el contenedor persista entre builds).
- Cada módulo trabaja con el mismo motor y el mismo esquema, sin que el
  estado de uno contamine a otro.

### 2.3 La opción B (instancia externa) se mantiene tal cual

`ERP_TEST_MSSQL_URL` (o la system property `erp.test.mssql.url`) tiene
**prioridad** sobre el contenedor local y **mantiene su comportamiento actual**:
se usa la URL y las credenciales tal cual, sin crear ni resetear bases de
datos. Es el mecanismo para apuntar los tests a una instancia compartida (CI,
`docker-compose.yml`) cuando el equipo lo quiera.

Consecuencia asumida: en modo externo el aislamiento entre módulos depende de
la instancia externa y de la base de datos a la que se apunte, no del soporte
de test.

### 2.4 Dónde vive la lógica

`test-support/` (módulo de soporte de test), no en los módulos de negocio:

| Pieza | Responsabilidad |
|---|---|
| `MssqlDatabaseNames` | Resolver el nombre de la base de datos (propiedad → `user.dir` → default) y sanitizarlo. Sin dependencias de Docker: testeable en unitario. |
| `MssqlAdminGateway` (interfaz) | Abstracción del "administrador" de la instancia MSSQL (¿existe la base de datos? ejecutar SQL). |
| `JdbcMssqlAdminGateway` | Implementación JDBC de la interfaz (se conecta a `master`). |
| `MssqlDatabaseProvisioner` | Reset de la base de datos: `SINGLE_USER` → `DROP` → `CREATE`. Lógica testeable con un doble en memoria. |
| `MssqlTestContainer` | Orquestación: URL externa → contenedor reutilizable → provisionado de la base de datos. |

El soporte de test **no toca** `shared/`, `provider/` ni `customer/` más allá
del POM (una property por módulo).

---

## 3. Consecuencias

### 3.1 Positivas

- **Un solo arranque de SQL Server por build** en lugar de tres: ~60 s
  ahorrados en el primer build y en cada build posterior (con el contenedor
  reutilizable, ~0 s).
- **Aislamiento de datos garantizado** entre `shared`, `provider` y `customer`,
  y también entre ejecuciones.
- La infraestructura de Testcontainers deja de depender de la máquina del
  desarrollador: el flag de reuse lo inyecta el POM raíz.
- El mecanismo de URL externa (opción B) queda intacto.

### 3.2 Negativas

- El contenedor reutilizable **queda vivo** en la máquina del desarrollador
  entre builds: hay que limpiarlo a mano (comando documentado en el `README`).
- `./mvnw -T` (paralelo) no está soportado para la capa IT.
- En modo URL externa el aislamiento entre módulos no lo garantiza el soporte
  de test.
- El reset de la base de datos es una operación con efecto real sobre el
  contenedor compartido: si alguien apunta `erp.test.mssql.database` al
  nombre de una base de datos con datos que le importen, se perderán. Por eso
  el nombre por defecto y los nombres por módulo están prefijados con
  `erp_bridge_it_`.

---

## 4. Alternativas consideradas

| Alternativa | Veredicto |
|---|---|
| Dejar `withReuse(true)` como preferencia de máquina (`~/.testcontainers.properties`) | Descartada: el comportamiento del build depende de una preferencia local no versionada; dos desarrolladores con la misma config obtienen tiempos distintos. |
| Contenedor externo fijo vía `docker-compose.yml` como mecanismo principal | Descartada como mecanismo principal: exige un paso manual antes del build y ata el `verify` a un servicio que hay que levantar y tirar a mano. Se mantiene como opción B. |
| Un contenedor pero **una sola base de datos** para los tres módulos | Descartada: rompe el aislamiento de datos (filas de `shared/` visibles en `customer/`; PK sembradas de una ejecución anterior rompen ITs). |
| Un contenedor por módulo (estado actual) | Descartada: 3 arranques de ~30 s por build, y el objetivo del cambio es justamente eliminarlos. |
| Base de datos por módulo **sin** reset entre builds | Descartada: una base persistente entre builds hereda filas y puede romper aserciones de unicidad (p. ej. `CODPOS` duplicado). El reset es lo que hace segura la persistencia del contenedor. |

---

## 5. Deuda observada

- `skills/tdd-strict/SKILL.md` §5 y `AGENTS.md` §5 describen el patrón IT como
  "un contenedor por módulo Maven"; ambos deben actualizarse a "un contenedor
  por reactor, base de datos por módulo" (ADR-020 §2.1 y §2.2).
- `ADR-019` §2.2 y §2.4 quedan **modificados** por este ADR; el resto de ADR-019
  (imagen, motor real, módulo `test-support`, `ddl-auto`) sigue vigente.
