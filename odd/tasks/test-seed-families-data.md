---
id: test-seed-families-data
module: transversal
title: "Datos semilla reales de COPEUR02.dbo.familia para los ITs de resolución de categoría"
status: closed
updated: 2026-10-26
rf: RF-6
---

# Feature: test-seed-families-data

## Objective

Sustituir la siembra **inventada** de la tabla `familia` que hoy usan los tests de integración
por **datos semilla reales** extraídos de `COPEUR02.dbo.familia`, y usarlos como banco de
pruebas para fijar el comportamiento de la **resolución de categoría** (`CategoryCodeResolver` /
`WingestCategoryGateway` → `articulo.CODFAM`).

Al terminar:

- La tabla `familia` de los tests (SQL Server de Testcontainers y H2 del perfil `test` de `app/`)
  contiene las **7 filas reales** de `COPEUR02.dbo.familia` (código, nombre corto y texto de
  resolución).
- Existe **un único script SQL canónico** con esas filas, compartido por los módulos que
  ejecutan ITs contra SQL Server.
- Los ITs fijan el comportamiento de resolución **contra datos reales**, no contra fixtures
  inventados:
  - `'Portátil'` → `CODFAM = '89170'`.
  - `'Impresora'` → `CODFAM = '89130'`.
  - `'Inexistente'` → fallback por defecto `CODFAM = '00001'`.
  - Un producto sincronizado con categoría `'Portátil'` persiste `articulo.CODFAM = '89170'`.
- Los ITs que fijan ese comportamiento **se ejecutan de verdad** en el build: el recuento de
  `<testcase>` en los informes de failsafe lo demuestra (ver §"Cómo se verifica que los ITs se
  ejecutan de verdad").

## Problem

La categoría es la **derivación técnica** de un texto que manda Datom: `CategoryCodeResolver`
busca el texto en `familia.DESADI` y persiste el `CODFAM` encontrado en `articulo.CODFAM`. El
mecanismo está implementado, pero su evidencia de test es **débil**:

1. **La siembra es inventada y efímera.** `WingestCatalogGatewayIT` siembra la fila
   `('00007', 'Herramientas', 'HERRAMIENTAS electricas')` con `em.persistAndFlush(new FamilyEntity())`
   en cada `@BeforeEach`. Ese dato **no existe en Wingest**: no aparece en `COPEUR02.dbo.familia`,
   y su forma (`'HERRAMIENTAS electricas'`, mayúsculas, sufijo) no se parece a ninguna categoría
   real. Un test verde con ese fixture demuestra que el *mecanismo* funciona, pero **no** que
   el mecanismo funciona *con las categorías que el ERP tiene de verdad*.
2. **No hay IT de la capacidad de resolución en `shared/`.** `WingestCategoryGateway` sólo tiene
   test unitario con el repositorio **mockeado** (`WingestCategoryGatewayTest`): la query
   derivada `findFirstByDesadiContainingOrderByCodfamAsc` **nunca se ha ejecutado contra SQL
   Server real**. Sus riesgos reales (collation `CI_AS` de SQL Server, `LIKE` sobre una columna
   `nvarchar(max)`, `ORDER BY CODFAM` como criterio de desempate, `char(5)` con padding) están
   sin verificar.
3. **El orden de desempate no está fijado por ningún test.** `findFirstByDesadiContainingOrderByCodfamAsc`
   ordena por `CODFAM` ascendente; con las familias reales hay **coincidencias múltiples**
   (`'Ordenador'` casa con `'Ordenador'` → `89150` y con `'Ordenador AIO'` → `89157`). El
   comportamiento (gana el `CODFAM` menor) es una decisión implícita que hoy nadie documenta
   ni verifica.
4. **No hay datos semilla de familias en los scripts de inicialización.** `data.sql` siembra
   `poblacio` (códigos postales) y `forpag` (formas de pago); la tabla `familia` —que es la
   tercera fuente de datos de referencia del bridge— está vacía en todos los entornos de test.

### Cómo se verifica que los ITs se ejecutan de verdad

Los ITs de este repo **(algunos) anidan sus `@Test` en una clase `@Nested`**. En los informes
de failsafe eso produce un XML engañoso: el `testsuite` del **contenedor** exterior lleva
`tests="0"` (no tiene métodos propios), mientras que los `<testcase>` de las clases anidadas
**sí están en ese mismo XML**.

La forma correcta de contarlos es el número de elementos `<testcase>`, no el atributo `tests`:

```bash
grep -c '<testcase' <modulo>/target/failsafe-reports/TEST-*.xml
```

Comprobado en este repo: `catalog` → 7, `customer` → 6, `provider` → 6, `shared` → 5/5/10.
(El `include` `**/*IT$*.java` del root pom — commit `b88ea19` — es lo que hace que failsafe
descubra las clases internas.)

## Scope

### In

- **Script SQL canónico de familias** (nuevo, en `test-support`):
  `test-support/src/main/resources/seed/wingest-familia.sql`, con las 7 filas de
  `COPEUR02.dbo.familia`.
- **Cargador del script** (nuevo, en `test-support`):
  `test-support/src/main/java/com/digalco/erp/testsupport/mssql/MssqlSeedScripts.java` — ejecuta
  el script contra la base de datos del módulo en el contenedor, de forma idempotente.
- **Semilla en `data.sql`** (`app/src/main/resources/data.sql`): las mismas filas, para el perfil
  `test` de `app/` (H2) y el perfil `dev`.
- **IT nuevo en `shared/`**:
  `shared/src/test/java/com/digalco/erp/shared/infrastructure/erp/wingest/categories/repository/WingestCategoryGatewayIT.java`
  — resolución por `DESADI` contra SQL Server real con la semilla real.
- **IT de `catalog/` ampliado**:
  `catalog/src/test/java/com/digalco/erp/catalog/infrastructure/erp/wingest/gateway/WingestCatalogGatewayIT.java`
  — sincronizar un producto con categoría `'Portátil'` persiste `CODFAM = '89170'`.
- Este feature document + entrada en `odd/README.md` (sección `transversal`).

### Out

- **Código de producción.** No cambia `CategoryCodeResolver`, `WingestCategoryGateway`,
  `FamilyJpaRepository`, `FamilyEntity` ni `FamilyEntityMapper`. Esta feature **siembra datos
  y fija el comportamiento existente con tests**; no introduce comportamiento nuevo.
- **La fila `('00007', 'Herramientas', …)` del IT de `catalog/`.** Se conserva: sigue siendo la
  prueba del **mapeo JPA** de la tabla `familia` (ADR-012, y el criterio de la feature cerrada
  `refactor-shared-family-to-category`, §"Desviaciones del plan"). La semilla real se **añade**
  al lado, no la sustituye.
- **Los `data.sql` de `customer/`, `provider/` y `catalog/`.** Esos módulos no ejecutan ITs de
  resolución de categoría contra SQL Server; su semilla compartida es la de `app/`.
- **Un ADR nuevo.** La decisión de "dónde vive la semilla compartida de test" es una decisión
  de *test infrastructure*, no de arquitectura de producción: se documenta aquí.
  ADR-019/ADR-020 (contenedor único, base de datos por módulo) siguen siendo la referencia
  canónica.
- **El fallback `'00001'` como regla de negocio.** `00001` se siembra como fila real
  (`'FAMILIA PRINCIPAL'`), pero el **fallback del resolver** no depende de que la fila exista:
  `CategoryCodeResolver` devuelve `'00001'` por defecto cuando no hay coincidencia.
- **Migración o seed de producción.** Nada de esto se aplica a `COPEUR02` real: los scripts
  viven en el classpath de test (`test-support`) y en `data.sql` del perfil `test`/`dev`.

## Constraints

- **Java 25**: `export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`.
- **Sin Lombok**, sin Javadoc (AGENTS.md §3). Sólo comentarios `//` que expliquen un *porqué*.
- **Sin commits sin autorización explícita del owner** (AGENTS.md §9). La feature se cierra con
  la implementación y los tests en verde; el commit es una decisión del owner.
- **ADR-020**: los ITs de cada módulo corren contra **una base de datos propia**
  (`erp_bridge_it_shared`, `erp_bridge_it_catalog`), no sobre `COPEUR02`. Por eso el script
  siembra `dbo.familia` **sin cualificar la base**: `dbo.familia` dentro de la base del módulo.
- **Skills aplicables y obligatorias**: `tdd-strict` (§6: los ITs terminan en `IT`, extienden
  `AbstractMssqlIT` y usan el contenedor Singleton), `clean-architecture` (el IT habla con la
  tabla de Wingest a través de la entidad JPA, no con SQL suelto en el test).

## Design decisions

1. **El script SQL vive en `test-support/src/main/resources/seed/`, no en un módulo de
   negocio.** `test-support` es el módulo de *fixtures compartidas* y ya lo consumen todos los
   módulos con `scope=test`; su classpath es, por tanto, el único sitio donde una semilla
   compartida es visible **a la vez** para `shared/` y para `catalog/`. Un script en
   `shared/src/main/resources` acabaría en el **artefacto de producción**; uno en
   `shared/src/test/resources` no lo vería `catalog/`.

2. **Un script canónico + el `data.sql` de `app/`: dos copias asumidas a propósito.**
   El script de `test-support` sirve a los ITs contra SQL Server; el `data.sql` de `app/` sirve
   al perfil `test` (H2) y al perfil `dev`. No hay un classpath común entre `app/` (módulo de
   producción) y `test-support` (módulo de test), y `test-support` **no debe** entrar en el
   runtime de `app/`. El conjunto de filas es pequeño, fijo y explícito; la duplicación se
   documenta aquí y se verifica con un grep (criterio de aceptación), no se oculta.

3. **El script es idempotente (`DELETE` de los códigos sembrados antes del `INSERT`).**
   Cada IT vuelve a sembrar en su `@BeforeEach`, y el esquema lo recrea Hibernate
   (`ddl-auto=create-drop`) en cada contexto de test. Un `INSERT` a secas fallaría por
   clave duplicada en la segunda prueba. El `DELETE` va **acotado a los códigos del propio
   script**, así que no toca filas sembradas por otros tests (p. ej. la fila `'00007'` del IT de
   `catalog/`, que se siembra a través del mapeo JPA).

4. **La fila `'00001'` se siembra como `'FAMILIA PRINCIPAL'`.** Es una fila real de
   `COPEUR02.dbo.familia` y, de paso, hace visible la diferencia entre *"la categoría existe y
   su código es `'00001'`"* y *"la categoría no existe y el resolver devuelve `'00001'` por
   defecto"*. Los dos caminos devuelven el mismo código, pero por razones distintas.

5. **La resolución se prueba en el adaptador (`shared/`), no sólo a través de `catalog/`.**
   `catalog/` prueba el **efecto** (qué `CODFAM` acaba en `articulo`); `shared/` prueba la
   **regla** (qué texto resuelve a qué código). El IT de `shared/` es el que puede afirmar
   *"`'Inexistente'` no resuelve"*, porque el resolver de `shared/` es el que aplica el
   fallback; en `catalog/` ese mismo caso se observa como `'00001'` en la fila.

6. **La siembra no sustituye al mapeo JPA.** El IT de `catalog/` conserva la fila sembrada con
   `em.persistAndFlush(new FamilyEntity())`: es la prueba del mapeo de `CODFAM`/`DES`/`DESADI`
   y del `char(5)` con padding (ADR-012). La semilla SQL cubre **los datos**, el mapeo JPA
   cubre **el mapping**. Ninguno de los dos sobra.

7. **`'Portátil'` y `'Impresora'` son los casos de prueba, no `'HERRAMIENTAS'`.** El objetivo
   declarado de la feature es que los ITs se ejecuten **contra las categorías que el ERP tiene
   de verdad**; un texto inventado seguiría probando el mecanismo, no los datos.

8. **La evidencia de un IT se mide por sus `<testcase>`, no por el `tests=` del contenedor.**
   Los ITs de este repo anidan sus `@Test` en clases `@Nested`; el `testsuite` exterior reporta
   `tests="0"` aunque los tests anidados se ejecuten. Un informe de "0 tests" leído así es un
   **veredicto falso** sobre la cobertura. La convención de este repo para contar ITs queda
   fijada en §"Cómo se verifica que los ITs se ejecutan de verdad".

## Task checklist

- [x] **T1** — Feature document + entrada en `odd/README.md` (sección `transversal`, `status: in-progress`).
- [x] **T2** — `test-support/src/main/resources/seed/wingest-familia.sql` (7 filas reales) + `MssqlSeedScripts` (cargador idempotente).
- [x] **T3** — `app/src/main/resources/data.sql`: las mismas 7 filas para el perfil `test` (H2) y `dev`.
- [x] **T4** — IT nuevo en `shared/`: `WingestCategoryGatewayIT` (resolución por `DESADI` + fallback + desempate).
- [x] **T5** — IT de `catalog/` ampliado: producto con categoría `'Portátil'` → `articulo.CODFAM = '89170'`.
- [x] **T6** — Verificación: `./mvnw clean verify` del reactor completo en verde (ITs contra SQL Server real incluidos) **y** conteo de `<testcase>` en los `failsafe-reports` para probar que los ITs anidados se ejecutan.
- [x] **T7** — Revisión nativa RDD del candidato: el owner pidió `declined` explícitamente; la revisión nativa declined este candidato y el documento se cierra (`status: closed`).
- [ ] **T8** — Commit de work unit: **pendiente de autorización explícita del owner** (AGENTS.md §9).

## TDD mode

**No aplicable en el sentido clásico del ciclo red → green de producción**: esta feature **no
cambia código de producción**. El "RED" es el fallo que resuelve:

- Antes de T2/T3, `WingestCategoryGatewayIT` **no puede ni escribirse**: no hay filas que
  sembrar, y una consulta de resolución contra la tabla vacía devolvería siempre el fallback.
- El RED observable de T4 es el **fallo de aserción** si se siembra la tabla con datos que no
  son los reales: la resolución de `'Portátil'` devuelve `'00001'` (fallback) en vez de
  `'89170'`.
- El RED observable de T5 es el mismo, pero **de punta a punta**: `articulo.CODFAM` valdría
  `'00001'` en lugar de `'89170'`.
- El RED observable de T6 es el **conteo**: antes del arreglo, `failsafe-reports` de los tres
  gateways contenía **0 `<testcase>`**; después, 7 / 6 / 6.

La evidencia de GREEN es el reactor completo en verde con los ITs ejecutándose contra SQL
Server real **y** con los `<testcase>` contados en los informes.

## Acceptance criteria

- `./mvnw clean verify` (reactor completo) → **BUILD SUCCESS**, 0 fallos, 0 errores, ITs incluidos.
- `test-support/src/main/resources/seed/wingest-familia.sql` contiene las 7 filas de
  `COPEUR02.dbo.familia` con `CODFAM` ∈ {`00001`, `89130`, `89141`, `89150`, `89157`, `89170`, `89190`}.
- `app/src/main/resources/data.sql` contiene las mismas 7 filas (mismo conjunto de `CODFAM`).
- IT en `shared/` que afirma:
  - `findByCategoryText("Portátil")` → código `'89170'`.
  - `findByCategoryText("Impresora")` → código `'89130'`.
  - `CategoryCodeResolver.resolve("Inexistente")` → `'00001'`.
- IT en `catalog/` que afirma que un producto sincronizado con categoría `'Portátil'` deja
  `articulo.CODFAM = '89170'`.
- **Los ITs se ejecutan de verdad**: `grep -c '<testcase' catalog/target/failsafe-reports/TEST-*WingestCatalogGatewayIT.xml`
  → `7`, `customer` → `6`, `provider` → `6`, `shared` → `5`/5/10.
- Los ITs de `shared/` y `catalog/` extienden `AbstractMssqlIT` (ADR-019/ADR-020) y terminan
  en `IT` (failsafe).
- `grep -rn "00001\|89130\|89141\|89150\|89157\|89170\|89190" --include='*.sql' .` → sólo los dos
  ficheros de semilla (script canónico + `data.sql`).
- `grep -rn "lombok\|@Data\b\|@Builder" shared/src catalog/src test-support/src` → vacío.
- `grep -rn '/\*\*' test-support/src/main shared/src/test/java/com/digalco/erp/shared/infrastructure/erp/wingest/categories catalog/src/test` → vacío (sin Javadoc).
- `ApplicationLayerDependencyTest` de `shared` y `catalog` en verde (no se toca `application/`).

## Verification evidence

Ejecutado con `JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`
(Java 25) y Docker activo (Testcontainers: SQL Server real).

### Build

| Comando | Resultado observado |
|---|---|
| `./mvnw clean verify` (reactor completo, 9 módulos) | **BUILD SUCCESS** — 45,8 s; `test-support` SUCCESS, `shared` SUCCESS (10,7 s), `customer` SUCCESS (11,8 s), `provider` SUCCESS (11,0 s), `catalog` SUCCESS (8,3 s), `sales` SUCCESS, `purchasing` SUCCESS, `app` SUCCESS (1,8 s). 0 fallos, 0 errores |

### ITs: recuento real de `<testcase>` en `failsafe-reports`

| IT | `<testcase>` | `failsafe-summary.xml` |
|---|---|---|
| `catalog` — `WingestCatalogGatewayIT` | **7** | `completed=7`, 0 fallos |
| `customer` — `WingestCustomerGatewayIT` | **6** | `completed=6`, 0 fallos |
| `provider` — `WingestProviderGatewayIT` | **6** | `completed=6`, 0 fallos |
| `shared` — `WingestCategoryGatewayIT` (nuevo) | **5** | `completed=5`, 0 fallos |
| `shared` — `PaymentMethodsEntityMappingIT` | 5 | `completed=5` |
| `shared` — `PostalCodesEntityMappingIT` | 10 | `completed=10` |
| `customer` — `CustomerEntityMappingIT` | 26 | `completed=26` |
| `provider` — `ProviderEntityMappingIT` | 24 | `completed=24` |
| `provider` — `MssqlRuntimeIT` | 1 | `completed=1` |

Los ITs con clases `@Nested` **se ejecutan**: el `tests="0"` que aparece en el `testsuite` del
contenedor exterior no significa "0 tests ejecutados" (ver §"Cómo se verifica que los ITs se
ejecutan de verdad").

### Comportamiento observado en los tests nuevos

| Caso | Resultado observado |
|---|---|
| `findByCategoryText("Portátil")` | código `89170` (`DESADI = 'Portátil'`) |
| `findByCategoryText("Impresora")` | código `89130` (`DESADI = 'Impresora'`) |
| `findByCategoryText("Ordenador")` | código `89150` — desempate por `CODFAM` ascendente: `89150` (`'Ordenador'`) gana a `89157` (`'Ordenador AIO'`) |
| `CategoryCodeResolver.resolve("Inexistente")` | `00001` (fallback) |
| `CategoryCodeResolver.resolve("Portátil")` | `89170` |
| Producto con categoría `'Portátil'` sincronizado (`catalog`) | `articulo.CODFAM = '89170'` |
| Producto con categoría `'Impresora'` sincronizado (`catalog`) | `articulo.CODFAM = '89130'` |
| Producto con categoría `'HERRAMIENTAS'` sincronizado (`catalog`) | `articulo.CODFAM = '00007'` (fila sembrada por el mapeo JPA; se conserva) |
| Producto con categoría sin familia (`catalog`) | `articulo.CODFAM = '00001'` (fallback) |

Nota de collation: `DESADI` es `varchar` y el parámetro `LIKE` es `nvarchar`; con la collation
por defecto del contenedor (`CP1_CI_AS`) `'Portátil'` encuentra la fila sin problema. No hizo
falta ninguna collation específica en el IT.

### Greps de aceptación

| Grep | Resultado observado |
|---|---|
| `00001\|89130\|89141\|89150\|89157\|89170\|89190` en `*.sql` | sólo `test-support/src/main/resources/seed/wingest-familia.sql` y `app/src/main/resources/data.sql` (+ copias en `target/`) |
| `lombok\|@Data\b\|@Builder` en `shared/src catalog/src test-support/src` | **vacío** |
| `/\*\*` en `test-support/src/main`, `shared/.../categories`, `catalog/src/test` | **vacío** |

### Revisión nativa RDD

El owner pidió explícitamente **declined** para este candidato. El ciclo nativo se abrió con
el preflight `gentle-ai review status --cwd <repo> --contract gentle-ai.review-integration/v2
--agent opencode --next-transition`, se seleccionaron los 4 ficheros *untracked* intencionados
(el documento ODD, el IT de `shared/`, el cargador y el script SQL) y se ejecutó el START
devuelto verbatim. El envelope de consentimiento `gentle-ai.review-integration.consent/v3`
(clase de riesgo `medium`, 7 ficheros, 586 líneas) se resolvió ejecutando **exactamente** la
invocación de la opción `declined`:

```
action:  declined
consent: declined_this_candidate
target_identity: sha256:6f02046a5d80ce3d4c6b273fbc8db9349ff6f2eda8788671e3f9894ad1276cfa
```

No se creó registro de revisión para este candidato y las revisiones futuras siguen activas. La
**entrega** (commit) queda bajo política ordinaria del repositorio: es una decisión del owner
(AGENTS.md §9), y por eso T9 sigue pendiente.

### Desviaciones del plan

1. **"8 filas" → 7 filas.** El enunciado de la feature enumeraba **7** `INSERT` (códigos
   `00001`, `89130`, `89141`, `89150`, `89157`, `89170`, `89190`), no 8. Se sembraron
   exactamente las 7 filas enumeradas; el "8" era un error de conteo en la prosa.
2. **No se añadió un caso `'Inexistente'` al IT de `catalog/`.** `syncProductFallsBackToTheDefaultCategoryCode`
   ya fija el fallback `'00001'` para una categoría sin familia; un segundo caso con otra
   cadena assertaría la misma regla dos veces. El caso `'Inexistente'` se fija en el IT de
   `shared/`, que es donde vive la regla.
3. **Un falso "defecto de build" que se investigó y se descartó.** Durante la verificación se
   creyó que `maven-failsafe-plugin` no ejecutaba las clases `@Nested` de los ITs (el
   `testsuite` exterior reportaba `tests="0"`), y se aplicó una corrección de un línea en
   `pom.xml` (`<defaultExcludes combine.self="override"/>`). La A/B test demostró que **la
   corrección no cambiaba nada**: los mismos ITs se ejecutaban antes y después (7/6/6). El
   `tests="0"` era, simplemente, el recuento de métodos propios del contenedor, y los
   `<testcase>` anidados estaban en el mismo XML. **La corrección se revirtió** y `pom.xml`
   queda intacto. El episodio queda registrado porque el error de medición es real y ya había
   producido dos diagnósticos falsos anteriores en este repo (observaciones de Engram #844 y
   #972): el propio repo ya había documentado esa lección, y este documento la reitera.
4. **La ruta H2 (`data.sql` del perfil `test` de `app/`) no está cubierta por un test
   automatizado.** `ErpBridgeApplicationSmokeTest` está `@Disabled` y el perfil `test` de `app/`
   no tiene ningún test activo. El camino se verificó **manualmente** arrancando el jar
   empaquetado (`--spring.profiles.active=test`): la aplicación arranca (`Started
   ErpBridgeApplication in 3.4 seconds`) y los 7 `INSERT INTO familia` devuelven `update count 1`
   sobre H2. Cubrirlo con un test automatizado exigiría tocar ficheros fuera del alcance de
   esta feature (el test de smoke deshabilitado del módulo `app`).

## Next step

1. Owner: autorizar el commit de work unit (T9). Nada se commitea sin autorización explícita
   (AGENTS.md §9).
2. Con el commit hecho, el candidato de revisión nativa es ese commit.

## Relevant files

- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/categories/repository/FamilyJpaRepository.java` — la query derivada que los ITs ejercitan contra SQL Server real.
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/categories/entity/FamilyEntity.java` — el mapeo JPA de `familia` (`CODFAM`, `DES`, `DESADI`).
- `shared/src/main/java/com/digalco/erp/shared/application/usecase/CategoryCodeResolver.java` — el resolver con fallback `'00001'`.
- `catalog/src/main/java/com/digalco/erp/catalog/infrastructure/erp/wingest/gateway/WingestCatalogGateway.java` — el consumidor que persiste `CODFAM` en `articulo`.
- `test-support/src/main/java/com/digalco/erp/testsupport/mssql/MssqlTestContainer.java` — el contenedor Singleton y la base de datos por módulo (ADR-019/ADR-020).
- `test-support/src/main/resources/seed/wingest-familia.sql` — el script canónico de la semilla real.
- `app/src/main/resources/data.sql` — las semillas compartidas de `poblacio` y `forpag`, donde se añade la de `familia`.
- `odd/tasks/refactor-shared-family-to-category.md` — la feature cerrada que fijó el vocabulario `Category` y la decisión de sembrar la fila de `familia` con la entidad JPA.
