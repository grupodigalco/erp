---
id: sales-restructure-note-invoice
module: sales
title: "Reestructurar sales/ en subdominios note (albaranes) e invoice (facturas)"
status: closed
updated: 2026-10-27
rf: RF-1, RF-3, RF-7
---

# Feature: sales-restructure-note-invoice

## Estado

**CLOSED**

## Context

El módulo `sales/` nació como un esqueleto plano, con la estructura Clean Architecture
replicada de `customer/` y `provider/` directamente bajo `com.digalco.erp.sales`:

```
com.digalco.erp.sales
├── domain/{entities,exception,valueobjects}
├── application/{dto,mapper,ports,usecase}
└── infrastructure/{config,erp/wingest/{adapter,entity,mapper,repository},http/controller}
```

Ese modelo funciona para módulos con **una sola capacidad** (cliente, proveedor,
producto). `sales/` no es ese caso: el módulo cubre **dos conceptos de negocio
distintos** que comparten ERP, tablas y consumidor:

- **albarán de venta** (`note`) — la nota de entrega/albarán que Datom consulta y
  que se sincroniza hacia el External ERP;
- **factura de venta** (`invoice`) — la factura, que tiene su propio ciclo de vida
  (emisión, cobro, rectificación) y no es un "caso más" del albarán.

Un árbol plano obliga a que las dos capacidades convivan en los mismos paquetes
`domain/entities/`, `application/usecase/` e `infrastructure/erp/wingest/`, con lo que
el nombre de cada clase tiene que llevar el sufijo del subdominio a propósito
(`SalesNoteEntity` vs `SalesInvoiceEntity`) y no queda ninguna frontera que impida que
el caso de uso de facturas importe el mapper de albaranes.

La reestructuración objetivo es **subdominio primero**: cada concepto es un paquete
raíz dentro del módulo, y dentro de él se repite la arquitectura hexagonal completa.
Es la variante de *package-by-feature* aplicada a un monolito modular, y encaja con
el ADR-005 (capacidades con contrato propio) y con la regla de AGENTS.md §10 de que
cada capability exponga su resultado al exterior.

### Estructura objetivo

```
com.digalco.erp.sales
├── note/
│   ├── domain/{entities,exception,valueobjects}
│   ├── application/{dto,mapper,ports,usecase}
│   └── infrastructure
│       ├── config
│       ├── erp/wingest/{adapter,entity,mapper,repository}
│       └── http/controller
└── invoice/
    ├── domain/{entities,exception,valueobjects}
    ├── application/{dto,mapper,ports,usecase}
    └── infrastructure
        ├── config
        ├── erp/wingest/{adapter,entity,mapper,repository}
        └── http/controller
```

### Decisiones de naming (ADR-008)

ADR-008 fija `Erp<Capability>Gateway` para los puertos y `<Vendor><Capability>Gateway`
para los adaptadores, donde *capability* es el concepto de dominio. Al bajar el
concepto al nivel de subdominio, la capability de un puerto pasa a ser el par
`Sales + Note` / `Sales + Invoice`:

| Antes                                | Después                                  |
| ------------------------------------ | ---------------------------------------- |
| `sales/application/ports/ErpSalesGateway` | `sales/note/application/ports/ErpSalesNoteGateway`    |
| —                                    | `sales/invoice/application/ports/ErpSalesInvoiceGateway` |

## Task checklist

- [x] **T1** — Crear el feature document `odd/tasks/sales-restructure-note-invoice.md`.
- [x] **T2** — Mover el árbol de `sales/src/main/java/.../sales/{domain,application,infrastructure}`
      bajo `.../sales/note/`.
- [x] **T3** — Renombrar y mover el puerto `ErpSalesGateway` →
      `note/application/ports/ErpSalesNoteGateway.java`.
- [x] **T4** — Crear el árbol espejo `.../sales/invoice/` (main) con las mismas hojas.
- [x] **T5** — Crear el puerto placeholder `invoice/application/ports/ErpSalesInvoiceGateway.java`
      (necesario para que `LayerDependencyScanner` encuentre ficheros de la capa
      `application` y el guard de arquitectura no degrade).
- [x] **T6** — Replicar la estructura espejo de tests bajo `note/` e `invoice/`.
- [x] **T7** — Mantener/adaptar `architecture/ApplicationLayerDependencyTest.java` para
      verificar las capas bajo los nuevos paquetes.
- [x] **T8** — `.gitkeep` en cada hoja terminal vacía.
- [x] **T9** — Validar: `./mvnw -pl app clean compile` y `./mvnw -pl sales test`.
- [x] **T10** — Índice ODD (`odd/README.md`): fila en la sección `sales`.
- [x] **T11** — Cerrar el documento: marcar todas las casillas y `status: closed`.

## Constraints

- **Sin lógica de negocio.** Sólo se mueve estructura de paquetes y se crean puertos
  placeholder vacíos, igual que se hizo con `catalog/` (ver
  `odd/tasks/catalog-module-skeleton.md`).
- **Sin comandos Git.** El versionado lo gestiona el owner por terminal; este feature
  sólo escribe ficheros en disco.
- **Sin Lombok** (AGENTS.md §3 y §10).
- **`domain/` es Java puro.** Sin `org.springframework.*` ni `jakarta.persistence.*`.
- **Sin YAML en `sales/src/main/resources/`.** Los perfiles viven sólo en `app/`.
- **Sin tocar `app/`** más allá de la compilación: nadie fuera de `sales/` referencia
  los paquetes de `sales` (verificado por grep sobre `app/`, `shared/`, `customer/`,
  `provider/`, `catalog/`, `purchasing/` y `test-support/`).

## Acceptance criteria

- `find sales/src/main/java -name '*.java'` devuelve exactamente 2 ficheros:
  `ErpSalesNoteGateway.java` y `ErpSalesInvoiceGateway.java`.
- Ambos ficheros viven bajo un segmento `application/`, de modo que
  `LayerDependencyScanner` los encuentra y el guard de arquitectura sigue activo.
- No queda ningún fichero bajo `sales/src/main/java/com/digalco/erp/sales/{domain,application,infrastructure}`
  a nivel de módulo (sólo `note/` e `invoice/`).
- `grep -rn 'org.springframework\|jakarta.persistence' sales/src/main/java` → vacío.
- `grep -rn 'Lombok\|@Data\|@Builder' sales/src` → vacío.
- Cada hoja terminal vacía contiene `.gitkeep`.
- `./mvnw -pl app clean compile` → BUILD SUCCESS.
- `./mvnw -pl sales test` → Tests run: 6, Failures: 0, Errors: 0, Skipped: 0.
- El guard de arquitectura **falla de verdad** ante cada modo de fallo, y **no falla**
  ante la evolución legítima del diseño. Mutaciones ejecutadas contra el árbol real
  (cada una revertida después) y mensajes **literales** del guard entregado:

  | Mutación | Resultado observado |
  |---|---|
  | Puerto de `invoice` eliminado | FAILURE (1) → `invoice: application/ports declares no port source` |
  | Puerto renombrado a `CustomerGateway` (sin prefijo `Erp`) | FAILURE (1) → `CustomerGateway does not follow the Erp*Gateway port naming convention` |
  | `package` del puerto cambiado al de otro subdominio | FAILURE (2) → `references package of subdomain note` + `package com.digalco.erp.sales.note.application.ports does not match its location com.digalco.erp.sales.invoice.application.ports` |
  | Subdominio `invoice` eliminado entero | FAILURE (1) → `invoice: missing subdomain directory` |
  | Import cruzado `invoice` → `note` (referencia real al puerto de `note`) | FAILURE (1) → `references package of subdomain note` |
  | Import **wildcard** de otro subdominio (`...note.application.ports.*`) | FAILURE (1) → `references package of subdomain note` |
  | Nombre **fully-qualified** de otro subdominio en el cuerpo del puerto | FAILURE (1) → `references package of subdomain note` |
  | `.gitkeep` borrado de una hoja terminal | FAILURE (1) → `note: empty domain/entities/ package without .gitkeep` |
  | Puerto declarado package-private | FAILURE (1) → `declares no public interface named ErpSalesInvoiceGateway` |
  | Raíz de fuentes ausente (árbol roto) | FAILURE (2 + 1 error) → `src/main/java/com/digalco/erp/sales` + `note: missing subdomain directory` |
  | **Segundo puerto legítimo** (`ErpSalesInvoiceQueryGateway`) | **PASS** → `Tests run: 6, Failures: 0` |
  | **Puerto con modificador extra** (`public abstract interface`) | **PASS** → `Tests run: 6, Failures: 0` |
  | **Interfaz auxiliar package-private** junto a la interfaz del puerto | **PASS** → `Tests run: 6, Failures: 0` |
  | **Constante de texto que menciona el paquete de otro subdominio** | **PASS** → `Tests run: 6, Failures: 0` |
  | **`package-info.java` en el directorio de puertos** | **PASS** → `Tests run: 6, Failures: 0` |
  | Literal con `//` (URL) seguido de una referencia a `note` | FAILURE (1) → `references package of subdomain note` |
  | **Puerto con anotación** (`@Deprecated public interface`) | **PASS** → `Tests run: 6, Failures: 0` |

  El guard no es vacuo en ningún sentido: falla ante la pérdida de estructura y ante
  la violation de la frontera entre subdominios, y no falla ante la evolución legítima.

## TDD mode

**No aplicable.** No hay comportamiento: no hay entidades, ni casos de uso, ni
adaptadores. El único test es el guard de arquitectura, que verifica una propiedad
estructural del árbol de fuentes y no un comportamiento de negocio.

## Verification evidence

```
./mvnw -pl sales test          → BUILD SUCCESS
                                Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
                                (Running com.digalco.erp.sales.architecture.ApplicationLayerDependencyTest)
                                línea de compilación del propio módulo sales:
                                "Compiling 2 source files with javac [debug parameters release 25] to target/classes"
                                "Compiling 1 source file with javac [debug parameters release 25] to target/test-classes"
./mvnw -pl sales install -DskipTests -q   → exit 0 (instala el JAR nuevo en ~/.m2)
./mvnw -pl app clean compile   → BUILD SUCCESS
                                línea de compilación del módulo app (NO del test de sales):
                                "Compiling 2 source files with javac [debug parameters release 25] to target/classes"
```

Las dos citas de `javac` se atribuyen a su comando: la de `sales test` sale de la fase
`compile`/`testCompile` del propio módulo `sales`, y la de `app clean compile` de la
fase `compile` de `app`. No se mezclan salidas de dos builds distintos en el mismo
bloque.

Nota sobre `app compile`: `app` resuelve `erp-bridge-sales` desde `~/.m2/repository`, no
desde `sales/target/classes` (AGENTS.md §6.3). Se instaló `sales` **antes** del
`clean compile` para que `app` compilase contra el JAR con los paquetes nuevos y no
contra el JAR vacío de antes. `app` no referencia ningún tipo de `sales` (verificado por
grep), así que la compilación no prueba los reubicados: la prueba real es el
`./mvnw -pl sales test` de arriba.

Comprobaciones adicionales (todas vacías = correcto):

```
find sales/src/main/java -name '*.java'                 → 2 (ErpSalesNoteGateway, ErpSalesInvoiceGateway)
ls sales/src/main/java/com/digalco/erp/sales            → note, invoice (sin restos a nivel de módulo)
grep -rn 'org.springframework|jakarta.persistence' sales/src --include='*.java'  → vacío
grep -rn 'Lombok|@Data|@Builder' sales/src              → vacío
grep -rn 'erp.sales.application|erp.sales.domain|erp.sales.infrastructure|ErpSalesGateway' sales/src --include='*.java' → vacío
grep -rn 'erp.[a-z]*.adapter' sales/src                 → vacío (sólo el selector global erp.adapter)
find sales/src -type d -empty                            → vacío (cada hoja terminal tiene .gitkeep)
find sales/src/main/resources -type f                    → sólo .gitkeep (sin YAML)
```

## Design decisions (documentadas aquí)

- **El guard de arquitectura se queda a nivel de módulo, no se duplica por subdominio.**
  `LayerDependencyScanner.applicationReferencesToInfrastructure(src/main/java)` ya recorre
  todo el árbol y detecta cualquier segmento `application/`, así que un único guard en
  `sales/architecture/` cubre `note/` e `invoice/` a la vez. Duplicarlo por subdominio
  habría sido redundancia, no defense in depth.
- **Los subdominios se derivan del sistema de ficheros, no de una lista fija.** Un
  subdominio es cualquier directorio bajo `com/digalco/erp/sales/` que contenga la capa
  `application/`. Así, un subdominio nuevo queda cubierto por el guard sin tocar el test,
  y una carpeta suelta que no sea subdominio (un bootstrap, un adaptador compartido) no
  dispara falsos positivos. La lista **obligatoria** (`note`, `invoice`) se afirma además
  de forma explícita, para que el guard no pueda quedarse vacío.
- **El guard afirma los invariantes estructurales, no sólo la ausencia de violaciones.**
  Seis invariantes, en seis tests:
  0. `module_source_roots_are_present` — las dos raíces del módulo existen. Sin este
     test, un árbol de fuentes ausente o mal enrutado dejaba tres guards **en verde por
     vacío**: no había subdominios que violate y, por tanto, ninguna violación.
  1. `application_layer_does_not_reference_infrastructure_packages` — la regla de
     dependencias (AGENTS.md §10),delegada al `LayerDependencyScanner` heredado.
  2. `required_sales_subdomains_expose_the_mirrored_leaf_tree` — `note` e `invoice`
     existen y exponen **el árbol espejo completo** (las 13 hojas: `domain/{entities,
     exception,valueobjects}`, `application/{dto,mapper,ports,usecase}`,
     `infrastructure/{config,erp/wingest/{adapter,entity,mapper,repository},
     http/controller}`). Sin este test, borrar el subdominio `invoice/` entero — o una
     hoja concreta — no rompería el build: `LayerDependencyScanner` seguiría viendo
     ficheros de `note/application/` y el hueco quedaría sin cubrir en silencio.
  3. `every_sales_subdomain_exposes_erp_gateway_ports` — cada subdominio expone **al
     menos un** puerto en `application/ports/`, y cada puerto: (a) declara el paquete
     que corresponde a su ubicación, (b) declara una interfaz **pública** de primer nivel
     cuyo nombre coincide con el nombre del fichero, (c) sigue la convención
     `Erp*Gateway` (ADR-008). Un `package-info.java` no es un puerto y se ignora.
  4. `sales_subdomains_do_not_reference_each_other` — **la frontera que motiva esta
     reestructuración**: ningún fichero de un subdominio puede referenciar el paquete de
     otro. Es el invariante que `LayerDependencyScanner` no cubre (sólo vigila
     `application → infrastructure`). El escaneo cubre **cualquier forma** de
     referencia al paquete de otro subdominio (import normal, wildcard, estático o
     nombre fully-qualified en el código), sobre el texto del fichero **sin comentarios
     ni literales de texto**, y sólo marca como violación si el segmento referenciado es
     **realmente** un subdominio: un paquete compartido futuro bajo `sales/` no
     rompe el build, y una constante que sólo menciona el paquete de otro subdominio
     tampoco.
  5. `module_level_flat_layer_packages_are_absent` — no vuelve el árbol plano
     (`sales/domain/`, `sales/application/`, `sales/infrastructure/`), **ni en el árbol
     de test**.
- **Un subdominio es un directorio con capa `application/`, y esa regla es única.** El
  mismo criterio se usa en los tres sitios que necesitan saber qué es un subdominio
  (puertos, aislamiento y árbol espejo): un paquete futuro que sólo lleve
  infraestructura (un bootstrap o un adaptador compartido) no es un subdominio y no debe
  disparar el requisito de puerto.
- **El guard exige "al menos un" puerto, no "exactamente uno".** El próximo paso del
  módulo (RF-1/RF-3/RF-7) va a necesitar más de un puerto por subdominio (consulta vs.
  comando). Un guard que exigiera exactamente uno habría roto el build el día que
  llegara el segundo puerto, con un mensaje que parecería una violación de la arquitectura
  en lugar de la evolución natural del diseño.
- **El guard no se casa con la forma sintáctica de la declaración.** La búsqueda de la
  interfaz del puerto no exige la forma literal `public interface`: acepta
  `public abstract interface` o cualquier otro modificador legal, y sólo exige que el
  fichero declare una interfaz **con el mismo nombre que el fichero**. Una interfaz
  auxiliar package-private en el mismo fichero tampoco es un falso positivo.
- **Los puertos nacen vacíos a propósito.** Declarar métodos exigiría inventar el contrato
  de RF-1/RF-3/RF-7 (qué se busca por albarán, qué por factura, qué se actualiza y qué
  proyección devuelve). Un contrato inventado es deuda, no diseño. Los nombres quedan
  fijados ahora porque el nombre del puerto sí es una decisión estable (ADR-008).
- **Sin commits.** El versionado lo gestiona el owner por terminal; este feature sólo
  escribe ficheros en disco.

## Native review (RDD)

El review switch de receipt-driven development está `on` (por defecto, sin decisión
explícita). El candidato se revisó con el ciclo nativo. **Todos los ciclos terminaron en
aprobación** (riesgo `medium`, lente única `review-reliability`), y en todos ellos los
hallazgos fueron advertencias: **ninguno bloqueante**. Aun así, los que eran reales se
corrigieron, y el último ciclo es el que corresponde a los bytes entregados:

- **Candidato 1** — lineage `review-95415aed0b79860f` → **approved**, 3 advertencias.
  Recibo quemado (`gentle-ai.review-acknowledged/v1`, `authority: burned`).
- **Candidato 2** — lineage `review-b1417a4ac1853a94` → **approved**, 6 advertencias.
  Recibo quemado.
- **Candidato 3** — lineage `review-74bcd71f1ae61b6d` → **approved**, 7 advertencias.
  Recibo quemado.
- **Candidato 4** — lineage `review-87595c3b40945531` → **approved**, 7 advertencias.
  Recibo quemado.
- **Candidato 5** — lineage `review-7621c18ce9b9e187` → **approved**, 7 advertencias.
  Recibo quemado.
- **Candidato 6** — lineage `review-a71f5e403e2c5783` → **approved**, 6 advertencias.
  Recibo quemado.
- **Candidato 7** — lineage `review-86342e72f1af90cb` → **approved**, 7 advertencias.
  Recibo quemado.
- **Candidato 8** — ciclo nativo final sobre el árbol ya corregido: es el recibo que
  describe los bytes entregados.

Los 43 hallazgos de los siete primeros ciclos (3 + 6 + 7 + 7 + 7 + 6 + 7) se resolvieron
así:

  | Hallazgo | Ciclo | Resolución |
  |---|---|---|
  | `R3-hardcoded-subdomain-list` — lista de subdominios fijada en el test: un subdominio nuevo quedaba sin cubrir | 1 | Los subdominios se derivan del sistema de ficheros (ver diseño) |
  | `R3-port-structure-unasserted` — nada afirmaba que existieran los puertos ni que el árbol plano siguiera ausente | 1 | Tests nuevos: puertos `Erp*Gateway` por subdominio y ausencia de los paquetes planos |
  | `R3-verification-evidence-misattributed` — las citas de `javac` no distinguían el comando al que pertenecían | 1 | Cada cita se atribuye a su build (`sales test` vs `app clean compile`) y se reproduce literal |
  | `R3-subdomain-set-can-be-empty` — sin subdominios, el guard pasaba en vacío | 2 | `required_sales_subdomains_expose_the_three_layers` afirma `note` e `invoice` explícitamente |
  | `R3-erp-prefix-not-actually-enforced` — el patrón aceptaba cualquier interfaz terminada en `Gateway` | 2 | Se exige el prefijo `Erp` **y** el sufijo `Gateway` (ADR-008) |
  | `R3-port-package-and-filename-unasserted` — no se comprobaba el paquete ni el nombre del fichero | 2 | Cada puerto debe declarar el paquete de su ubicación y una interfaz con el nombre del fichero |
  | `R3-flat-layer-guard-covers-main-tree-only` — el árbol de test no estaba cubierto | 2 | La comprobación de paquetes planos se hace sobre `src/main/java` **y** `src/test/java` |
  | `R3-single-port-count-is-brittle` — exigir exactamente un puerto rompería el build al llegar el segundo | 2 | El guard exige **al menos un** puerto `Erp*Gateway` por subdominio |
  | `R3-relative-workdir-dependency` — rutas relativas al working directory | 2 | **No se corrige**: convención heredada del guard base (`Path.of("src/main/java")`), no introducida por este cambio |
  | `R3-documented-mutation-evidence-mismatch` — la tabla de evidencia describía mensajes que el guard final no emite | 3 | La tabla se remidió **contra el guard final** y cita los mensajes literales (ver Acceptance criteria) |
  | `R3-subdomain-derivation-false-positive` — un paquete sólo-infraestructura se clasificaba como subdominio | 3 | Un subdominio es un directorio con capa `application/` |
  | `R3-port-shape-regex-false-positive` — sólo se aceptaba `public interface` literal | 3 | La búsqueda acepta cualquier modificador legal y exige que el nombre de la interfaz sea el del fichero |
  | `R3-port-name-acceptance-unasserted` — los nombres de puerto y el conteo no estaban afirmados | 3 | La interfaz del puerto debe llamarse como su fichero y seguir `Erp*Gateway` |
  | `R3-no-cross-subdomain-isolation-guard` — nada impedía que `note` importase `invoice` | 3 | **Test nuevo** `sales_subdomains_do_not_reference_each_other`: la frontera entre subdominios queda verificada |
  | `R3-native-review-summary-count-inconsistent` — el resumen de revisión no cuadraba con su propia tabla | 3 | Este recuento se rehízo con las cifras exactas de cada ciclo |
  | `R3-working-directory-dependence` — los tests nuevos heredan la dependencia del working directory | 3 | **No se corrige**: misma convención que el guard base; el radio de impacto pasa de 1 a 4 aserciones |
  | `R3-verification-count-stale` — el bloque de evidencia decía 4 tests y el guard entregado tenía 5 | 4 | El bloque de evidencia se corrigió (el recuento vigente está en Verification evidence: hoy son 6) |
  | `R3-inconsistent-subdomain-derivation` — dos reglas distintas de "subdominio" en el mismo fichero | 4 | Regla única: un directorio con capa `application/` es un subdominio, en los tres sitios |
  | `R3-unused-prefix-constant` — `SALES_PACKAGE_PREFIX` declarado y no usado | 4 | El patrón se construye con la constante, que ya no puede derivar del texto |
  | `R3-port-shape-text-match` — la búsqueda de la interfaz aceptaba el token `interface` en un comentario | 4 | El patrón exige el tipo declarado al inicio de línea, con modificadores opcionales |
  | `R3-cross-subdomain-text-scan` — el escaneo de aislamiento leía el texto crudo y podía marcar un comentario o un literal | 4 | El escaneo sólo lee declaraciones `package`/`import` |
  | `R3-leaf-mirror-unasserted` — el árbol espejo de hojas no estaba afirmado por ningún test | 4 | `required_sales_subdomains_expose_the_mirrored_leaf_tree` afirma las 13 hojas de cada subdominio |
  | `R3-workdir-dependence-widened` — la dependencia del working directory pasa de 1 a 5 aserciones | 4 | **No se corrige**: es la convención heredada del guard base; queda documentada como follow-up |
  | `R3-isolation-guard-misses-wildcard-imports` — el escaneo no detectaba `import ...*` | 5 | El escaneo cubre cualquier forma de referencia al paquete de otro subdominio, incluido el wildcard |
  | `R3-referenced-segment-not-validated-against-subdomains` — un paquete futuro bajo `sales/` se marcaría como violación | 5 | Sólo se considera violación si el segmento referenciado **es** un subdominio existente |
  | `R3-isolation-scan-covers-declarations-only` — un nombre fully-qualified en el cuerpo no se detectaba | 5 | El escaneo cubre todo el texto del fichero (con comentarios eliminados) |
  | `R3-leaf-gitkeep-criterion-unasserted` — nada afirmaba el `.gitkeep` de las hojas vacías | 5 | La comprobación de hojas exige `.gitkeep` cuando la hoja no tiene código |
  | `R3-port-interface-validated-by-name-only` — una interfaz package-private o anidada satisfacía el invariante | 5 | El puerto debe ser una interfaz **pública** de primer nivel con el nombre del fichero |
  | `R3-missing-root-surfaces-as-opaque-error` — un árbol roto daba una excepción opaca | 5 | Un raíz ausente produce un mensaje de aserción claro, no una excepción de I/O |
  | `R3-module-roots-resolved-against-working-directory` — las rutas dependen del working directory | 5 | **No se corrige**: convención heredada del guard base; queda documentada como follow-up |
  | `R3-guard-vacuous-pass` — con la raíz ausente, tres guards pasaban en verde por vacío | 6 | **Test nuevo** `module_source_roots_are_present`: si la raíz falta, la suite está en rojo |
  | `R3-isolation-scan-string-literal` — un literal de texto que menciona otro paquete se marcaba como dependencia | 6 | El escaneo descarta también los literales de texto y de carácter |
  | `R3-ports-dir-non-port-file` — un `package-info.java` en `ports/` se marcaba como puerto inválido | 6 | `package-info.java` se ignora: no es un puerto |
  | `R3-isolation-exempt-owners` — un paquete a nivel de módulo no está sujeto a la frontera | 6 | **Follow-up**: la frontera se define entre subdominios; un paquete de módulo común es un caso distinto |
  | `R3-mirror-tree-hardcoded-subdomains` — el árbol espejo se afirma sólo para `note` e `invoice` | 6 | **Follow-up**: la lista de subdominios es explícita a propósito; el conjunto derivado cubre el resto |
  | `R3-expected-package-main-root-assumption` — el paquete esperado se deriva sólo de la raíz `main` | 6 | **Follow-up**: el validador de puertos se aplica hoy sólo al árbol `main` |
  | `R3-isolation-scan-defeated-by-literal` — un literal con `//` desbalanceaba el escáner y ocultaba referencias posteriores | 7 | **Escáner de una sola pasada**: comentarios y literales se eliminan en el mismo recorrido, sin depender del orden |
  | `R3-doc-subdomain-rule-contradicts-code` — el documento definía el subdominio con las tres capas, el código sólo con `application/` | 7 | El documento se corrige: un subdominio es un directorio con capa `application/` |
  | `R3-review-cycle-count-inconsistent` — el texto decía un número de ciclos que no cuadraba con su propia lista | 7 | El texto ya no fija un número: dice "todos los ciclos" y el total se deriva de la tabla |
  | `R3-port-interface-detection-anchor` — una anotación antes de `public` impedía reconocer el puerto | 7 | El patrón admite anotaciones y sigue exigiendo tipo de primer nivel |
  | `R3-port-validator-main-root-only` — el validador de puertos está atado a la raíz `main` | 7 | **Follow-up** (ver Follow-ups pendientes) |
  | `R3-isolation-exempt-module-level-packages` — un paquete a nivel de módulo puede referenciar cualquier subdominio | 7 | **Follow-up** (ver Follow-ups pendientes) |
  | `R3-working-directory-dependence-widened` — las seis aserciones dependen del working directory | 7 | **Follow-up** (ver Follow-ups pendientes) |

## Follow-ups pendientes

Tres advertencias del ciclo nativo se dejan **deliberadamente** abiertas: son mejoras de
precisión sobre un guard que hoy protege un esqueleto vacío, y cada una tiene un coste
o un riesgo propio. Se listan aquí para que no se pierdan:

1. **Dependencia del working directory.** Las seis aserciones resuelven las raíces del
   módulo contra `src/main/java` y `src/test/java` relativos al directorio de trabajo. Es
   la convención heredada del guard base (`LayerDependencyScanner` la usa igual) y
   `module_source_roots_are_present` convierte un working directory equivocado en un
   build **rojo** en vez de un verde por vacío. Anclaje futuro: `System.getProperty
   ("user.dir")` o la propiedad `basedir` de Maven.
2. **Paquetes a nivel de módulo exentos de la frontera.** La regla de aislamiento se
   aplica entre subdominios. Un paquete compartido bajo `com.digalco.erp.sales/` (por
   ejemplo una fachada común) podría referenciar `note` e `invoice` sin fallar el guard.
   Requiere decidir antes qué papel tienen esos paquetes.
3. **Validador de puertos atado a la raíz `main`.** `expectedPackageOf` relativiza
   contra `src/main/java`, así que el validador no se puede aplicar al árbol de test sin
   una aserción legible. Hoy no hace falta: no hay puertos en el árbol de test.

## Next step

Implementar el dominio de `note` (entidad + VOs) y el contrato de
`ErpSalesNoteGateway`; en paralelo, el mismo arranque para `invoice`.

## Relevant files

- `sales/src/main/java/com/digalco/erp/sales/note/application/ports/ErpSalesNoteGateway.java` — puerto placeholder de albaranes.
- `sales/src/main/java/com/digalco/erp/sales/invoice/application/ports/ErpSalesInvoiceGateway.java` — puerto placeholder de facturas.
- `sales/src/test/java/com/digalco/erp/sales/architecture/ApplicationLayerDependencyTest.java` — guard de arquitectura del módulo.
- `odd/README.md` — índice ODD (sección `sales`).
