---
id: sales-note-wingest-jpa-repositories
module: sales
title: "Repositorios Spring Data JPA del albarán de venta en Wingest (albfacca + albfacli)"
status: closed
updated: 2026-10-30
rf: RF-7
---

# Feature: sales-note-wingest-jpa-repositories

## Objective

Crear la capa de repositorios Spring Data JPA del albarán de venta en Wingest:
`WingestSalesNoteJpaRepository` (cabecera `albfacca`) y
`WingestSalesNoteLineJpaRepository` (líneas `albfacli`), con las consultas de
lectura por clave natural, la proyección del estado de facturación y el borrado
masivo de líneas, más los tests de slice que las ejecutan contra H2.

## Problem

El modelo de persistencia del albarán ya está completo y revisado: la cabecera
(`sales-note-albfacca-entity`) y las líneas (`sales-note-albfacli-entity`).
Lo que falta es la capa que las **accede**: sin repositorio no hay lectura del
albarán ya sincronizado, ni detección de "facturado" en Wingest, ni borrado de
las líneas que dejan de cuadrar en una rectificación (riesgo R5 de
`sales-note-albfacli-entity`).

El puerto `ErpSalesNoteGateway.findNoteStatus(...)` ya exige ese estado
(`ExternalSalesNoteStatus`: existe / facturado / total), y el caso de uso
`SyncSalesNoteUseCase` aborta con `SalesNoteAlreadyInvoicedException` cuando el
albarán ya está facturado. Sin repositorio, ese contrato no tiene backing.

## Scope

### In

- `WingestSalesNoteJpaRepository` — `JpaRepository<SalesNoteEntity, SalesNoteEntityId>`:
  - lectura por clave natural `(can, ejealb, numalb)`;
  - proyección del estado de facturación por clave natural.
- `WingestSalesNoteLineJpaRepository` — `JpaRepository<SalesNoteLineEntity, Integer>`:
  - listado de líneas por clave de cabecera ordenadas por `numlin`;
  - borrado masivo de líneas por clave de cabecera.
- `SalesNoteBillingStatus` — record de proyección (número de factura + ejercicio de
  factura + total facturado), con `invoiced()` derivado de `NUMFAC > 0`.
- Tests de slice `@DataJpaTest` sobre H2 para las consultas de lectura, la
  proyección y el borrado.

### Out

- `SalesNoteEntityMapper` / `SalesNoteLineEntityMapper` (dominio → entidad).
- El adaptador `WingestSalesNoteGateway` y su camino de escritura.
- Rehidratación entidad → dominio y `DocumentTotals.matches(...)`.
- Cualquier cambio en las entidades `SalesNoteEntity` / `SalesNoteLineEntity` — salvo
  el grupo de facturación `SalesNoteEntityBilling` (`EJEFAC` / `NUMFAC`), añadido el
  2026-10-30 al corregir D4 contra el DDL real de `albfacca`.
- Cableado de datasource de producción para `sales` (AGENTS.md §6.2).

## Constraints

- Misma homogeneidad que `customer` / `provider` / `catalog`: interfaz
  `JpaRepository` sin `@Autowired`, sin `@Version`, sin `@Lock`, sin
  `EntityManager` inyectado (ADR-012, skill `jpa-repository-conventions`).
- Prefijo `Wingest` en el nombre de la clase, igual que
  `WingestCustomerJpaRepository`, `WingestProviderJpaRepository` y
  `WingestProductJpaRepository`.
- English en identificadores, comentarios y tests (ADR-024). La prosa de este
  documento sigue la del módulo `sales`.
- Sin Lombok, sin Javadoc, sin `record` salvo el de proyección.
- Las entidades de persistencia no importan `domain/` ni `application/`
  (ADR-005, ADR-023).
- Sin Mockito: los repositorios se prueban contra la base real del slice.
- Sin commits automáticos: el owner ejecuta el `git commit` tras inspeccionar.

## Design decisions

| # | Decisión | Razonamiento |
|---|---|---|
| D1 | `WingestSalesNoteJpaRepository` / `WingestSalesNoteLineJpaRepository` (prefijo `Wingest`) | El enunciado pedía `SalesNoteJpaRepository` / `SalesNoteLineJpaRepository`, pero los tres módulos que ya tienen repositorio (`customer`, `provider`, `catalog`) llevan el prefijo del vendor: `WingestCustomerJpaRepository`, `WingestProviderJpaRepository`, `WingestProductJpaRepository`. La convención del repo gana sobre el nombre literal del enunciado. |
| D2 | Paquete `com.digalco.erp.sales.note.infrastructure.erp.wingest.repository` | Réplica exacta de `customer/`, `provider/` y `catalog/`: el subpaquete `repository` cuelga de `infrastructure/erp/<vendor>/`. |
| D3 | Lecturas por **consulta derivada** (sin `@Query`) | El repositorio es la única pieza que habla con Wingest y su SQL sale del traductor de Spring Data, no de SQL escrito a mano. Coherente con la regla de "cero SQL en los adaptadores" (REQ-PML-9) y con el hecho de que hoy no hay un solo `@Query` en el código de producción del proyecto. |
| D4 | El estado de facturación se lee de `NUMFAC` (y `EJEFAC`), **nunca** de `IDVENTA` | **Corregido el 2026-10-30** contra el DDL real de `albfacca`, que expone `EJEFAC numeric(2,0) DEFAULT 0 NOT NULL` y `NUMFAC numeric(7,0) DEFAULT 0 NOT NULL`. La regla queda fijada en [ADR-025](../../docs/architecture/adr/ADR-025-estado-facturacion-albaranes-wingest.md). La regla inmutable de Wingest y Datom es: `NUMFAC == 0` → el albarán **no** está facturado; `NUMFAC > 0` → **sí** lo está (Wingest ya asignó número de factura). `IDVENTA` es un identificador de venta vinculada, **no** una señal de facturación, y no puede usarse para derivar `invoiced()`. La versión anterior de esta decisión (leer `IDVENTA`/`TOTFAC`) se apoyaba en que el DDL real no estaba en el repositorio; ese supuesto ya no se sostiene. La proyección sigue siendo una consulta JPQL —una excepción justificada a D3, porque una proyección de columnas embebidas no se puede expresar como consulta derivada—. Ver riesgo R1. |
| D5 | `SalesNoteBillingStatus` es un `record` de infraestructura con `invoiced()` derivado | El "facturado" no es dominio de `SalesNote` (D-R15: el estado remoto es de Wingest), así que la proyección vive en infraestructura y no en el agregado. `Optional.empty()` significa "el albarán no existe en Wingest"; `Optional` presente significa "existe" y `invoiced()` dice si ya está facturado. |
| D6 | Las líneas se listan con `OrderByIdentificationNumlinAsc` y se borran con un `@Modifying` JPQL sobre la clave de cabecera | La cabecera **no** tiene colección `@OneToMany` (D7 de `sales-note-albfacli-entity`): no hay cascada ni `orphan removal`. El borrado de líneas es, por tanto, explícito y manual — exactamente el riesgo R5 de aquella feature — y devuelve el número de filas afectadas para que el gateway sepa si tenía que borrarlas. |
| D7 | El `@Modifying` de borrado **no** lleva `@Transactional` | Las transacciones las abre el gateway (así lo hacen `WingestCustomerGateway`, `WingestProviderGateway` y `WingestCatalogGateway`), no el repositorio. El método documenta que necesita una transacción activa. |
| D8 | Tests de slice `@DataJpaTest` sobre H2 en memoria, no IT sobre MSSQL | El DDL real de `albfacca` / `albfacli` no está en el repositorio: un IT contra SQL Server afirmaría el esquema que genera Hibernate, que es justo lo que hay que verificar aquí —que las consultas derivadas y la proyección se traducen y ejecutan—. Además, `./mvnw -pl sales test` (surefire) no levanta el contenedor de Testcontainers (failsafe corre en `verify`). Precedente: `SalesNoteLineEntityMappingTest`. |
| D9 | `SalesNoteJpaTestConfiguration` en el árbol de test de `sales.note.infrastructure.erp.wingest` | `@DataJpaTest` necesita un `@SpringBootConfiguration`. Se replica el patrón de `provider` (`ProviderJpaTestConfiguration`) para no colisionar con el `SalesNoteTestApplication` del slice web, que vive en otra rama del árbol de paquetes. |

## Column map (as implemented)

| Capacidad | Método | Origen de datos |
|---|---|---|
| Lectura de la cabecera | `findByIdCanAndIdEjealbAndIdNumalb` | `albfacca` por clave natural `(CAN, EJEALB, NUMALB)` |
| Estado de facturación | `findBillingStatusByIdCanAndIdEjealbAndIdNumalb` | `albfacca.NUMFAC` + `albfacca.EJEFAC` + `albfacca.TOTFAC` |
| Listado de líneas | `findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc` | `albfacli` por clave natural, orden `NUMLIN` ascendente |
| Borrado de líneas | `deleteByCanAndEjealbAndNumalb` | `albfacli` por clave natural (JPQL bulk delete) |

## Open risks

- **R1 — columnas del estado de facturación.** **Cerrado el 2026-10-30**: el DDL real de
  `albfacca` expone `EJEFAC numeric(2,0) DEFAULT 0 NOT NULL` y
  `NUMFAC numeric(7,0) DEFAULT 0 NOT NULL`. La proyección usa `NUMFAC` / `EJEFAC`, y
  `invoiced()` se deriva de `NUMFAC > 0`. `IDVENTA` queda mapeado como columna de
  auditoría y es explícitamente **no** una señal de facturación.
- **R2 — nombres de columnas heredados.** Toda `precision` / `scale` / `length`
  procede del mapa de columnas acordado, no de un DDL verificado en este repo.
- **R3 — estrategia de escritura de las líneas.** El repositorio no decide el
  orden de escritura cabecera → líneas ni quién fija `ULTLIN`; eso es del
  mapper y del gateway.

## Task checklist

- [x] T1 — Confirmar la convención de repositorio en `customer` / `provider` /
      `catalog` y la del skill `jpa-repository-conventions`.
- [x] T2 — Escribir el feature document con el mapa de columnas y las decisiones.
- [x] T3 — Test de slice (RED): contexto JPA, lectura por clave natural,
      estado de facturación (facturado / no facturado / inexistente), listado de
      líneas ordenadas y borrado masivo por cabecera.
- [x] T4 — Implementar los dos repositorios y la proyección (GREEN).
- [x] T5 — Compilar `sales` y ejecutar la suite del módulo con el guard de
      arquitectura.

## Acceptance criteria

- Los dos repositorios extendan `JpaRepository` con la clave natural correcta
  (`SalesNoteEntityId` para la cabecera, `Integer` — `IDRECNO` identity — para
  las líneas).
- La lectura por clave natural devuelve la cabecera persistida y vacío para una
  clave desconocida.
- La proyección distingue los tres estados del contrato
  `ExternalSalesNoteStatus`: inexistente, existente no facturado, existente
  facturado con su total.
- El listado de líneas devuelve sólo las líneas de la cabecera consultada y en
  orden ascendente de `numlin`.
- El borrado masivo elimina exactamente las líneas de la cabecera consultada, no
  las de otra, y devuelve el número de filas afectadas.
- `sales` compila y la suite del módulo pasa, incluido
  `ApplicationLayerDependencyTest`.
- El feature document queda `closed` y registrado en el índice `odd/README.md`.

## Applicable checks

- `./mvnw -pl sales -am compile`
- `./mvnw -pl sales test`

## Verification evidence

- `./mvnw -pl sales -am compile` → `BUILD SUCCESS` (exit 0).
- `./mvnw -pl sales test` → `Tests run: 325, Failures: 0, Errors: 0, Skipped: 0`,
  `BUILD SUCCESS`. Incluye `WingestSalesNoteJpaRepositoryTest` (6 tests, 0 fallos),
  `WingestSalesNoteLineJpaRepositoryTest` (5 tests, 0 fallos) y
  `ApplicationLayerDependencyTest` (6 tests, 0 fallos). Antes de este feature la
  suite del módulo tenía 314 tests.
- RED observado antes de la implementación: `./mvnw -pl sales -am test-compile`
  falló con `cannot find symbol` para `WingestSalesNoteJpaRepository`,
  `WingestSalesNoteLineJpaRepository` y `SalesNoteBillingStatus`.
- `WingestSalesNoteJpaRepositoryTest` — el slice JPA arranca con la entidad de
  cabecera y su repositorio; la lectura por clave natural devuelve la nota
  persistida y vacío para una clave desconocida; la proyección distingue los
  tres estados de `ExternalSalesNoteStatus` (inexistente / existente no
  facturado con `IDVENTA = 0` / existente facturado con `IDVENTA = 987` y
  `TOTFAC = 123.45`).
- `WingestSalesNoteLineJpaRepositoryTest` — las líneas se devuelven ordenadas
  por `numlin` ascendente (1, 2, 3), no se mezclan las de otra cabecera, una
  cabecera sin líneas devuelve lista vacía, y el borrado masivo elimina
  exactamente las 2 líneas de la cabecera consultada devolviendo `2`, dejando
  intacta la línea de la otra cabecera; el borrado de una cabecera sin líneas
  devuelve `0`.
- Revisión nativa (RDD): `gentle-ai review mode status` → on (por defecto). El
  preflight devolvió un paso de collect para la selección de untracked; se
  resolvió con `--untracked-scope=select` y la selección provider-bound
  `gentle-ai.review-intended-untracked-selection/v1` (7 rutas + digest de
  inventario). El START devolvió el envelope
  `gentle-ai.review-integration.consent/v3` con riesgo `medium` (8 ficheros /
  486 líneas). El owner **declinó** la revisión para este candidato: se ejecutó
  la invocación de decline del proveedor exactamente una vez y se validó
  (`action: declined`, `consent: declined_this_candidate`, identidad de destino
  idéntica). El STATUS posterior confirma `candidates: []`: no se creó registro
  de revisión ni se consumió autoridad, y las revisiones futuras siguen activas.
  Este candidato queda cubierto por la relectura estructural, la evidencia de
  compilación y los tests de slice.
- 2026-10-30 — Corrección de la lectura de facturación (D4/R1). RED observado:
  `./mvnw -pl sales -am test-compile` falló con `cannot find symbol` para
  `getBilling()`, `invoiceNumber()` e `invoiceYear()`. GREEN: `./mvnw -pl sales -am
  compile` → exit 0; `./mvnw -pl sales test` → `Tests run: 328, Failures: 0, Errors: 0,
  Skipped: 0` (325 antes de la corrección). `WingestSalesNoteJpaRepositoryTest` (7 tests)
  cubre los tres estados: `NUMFAC = 0` → `invoiced()` falso, `IDVENTA = 987` con
  `NUMFAC = 0` → `invoiced()` falso (prueba de que `IDVENTA` no es la señal),
  `NUMFAC = 987` / `EJEFAC = 2026` → `invoiced()` verdadero con el total de `TOTFAC`.
  `SalesNoteEntityBillingMappingTest` (2 tests) verifica los defaults `0` en el
  constructor y el round-trip de `EJEFAC` / `NUMFAC`.
- 2026-10-30 — Revisión nativa (RDD) de este candidato: `gentle-ai review mode status` →
  on (por defecto). El preflight devolvió un paso de collect para la selección de
  untracked; se resolvió con `--untracked-scope=select --intended-untracked=<ruta>… --
  expected-untracked-inventory=<digest>` (2 rutas nuevas). El START devolvió el envelope
  `gentle-ai.review-integration.consent/v3` con riesgo `medium` (9 ficheros / 248 líneas).
  El owner **declinó** la revisión para este candidato: la invocación de decline del
  proveedor se ejecutó exactamente una vez y se validó (`action: declined`, `consent:
  declined_this_candidate`, `target_identity` idéntica a
  `sha256:bae0c780d7c95b3327a4eeb5b223590fb0ba966b8259b5627d0e75d0d5baec20`). El STATUS
  posterior confirma `candidates: []`: no se creó registro de revisión ni se consumió
  autoridad, y las revisiones futuras siguen activas.

## Progress

- 2026-10-30 — T1, T2. Convención confirmada contra `customer` / `provider` /
  `catalog` (prefijo `Wingest`, paquete `.../erp/<vendor>/repository`). Decisión
  clave: la proyección del estado de facturación usa las columnas **mapeadas**
  `IDVENTA` / `TOTFAC`, porque `NUMFAC` / `FACTURAT` no existen en el modelo de
  persistencia y el DDL real no está en el repo (D4, R1).
- 2026-10-30 — T3. Test de slice escrito primero: `test-compile` en RED con
  `cannot find symbol` sobre las tres clases de producción.
- 2026-10-30 — T4. `WingestSalesNoteJpaRepository`,
  `WingestSalesNoteLineJpaRepository` y `SalesNoteBillingStatus` creadas; los
  11 tests de los dos repositorios en verde.
- 2026-10-30 — T5. `./mvnw -pl sales -am compile` PASS (exit 0);
  `./mvnw -pl sales test` PASS (325 tests, 0 fallos).
- 2026-10-30 — Revisión nativa: el owner declinó la revisión de este candidato
  (`medium`, 8 ficheros / 486 líneas). Invocación de decline del proveedor
  ejecutada una sola vez y validada; sin registro de revisión, sin autoridad
  consumida y con las revisiones futuras activas.
- 2026-10-30 — Corrección de D4 contra el DDL real de `albfacca` (`EJEFAC`,
  `NUMFAC`). Se añade `SalesNoteEntityBilling`, `SalesNoteBillingStatus` proyecta
  `numfac` / `ejefac` / `totfac` y `invoiced()` deriva de `numfac > 0`; `IDVENTA`
  deja de intervenir. R1 cerrado. La decisión queda fijada en
  [ADR-025](../../docs/architecture/adr/ADR-025-estado-facturacion-albaranes-wingest.md).

## Decisiones

- El enunciado pedía `SalesNoteJpaRepository` y `SalesNoteLineJpaRepository`: se
  antepone la convención del proyecto (`Wingest*JpaRepository`) porque las
  reglas del repo mandan sobre el nombre literal del enunciado (D1).
- El enunciado ofrecía `findByCanAndEjealbAndNumalb` o el `SalesNoteEntityId`:
  se usan consultas derivadas sobre la clave embebida (`findByIdCanAnd…`), que
  además cubren la proyección, sin `@Query` (D3).
- El enunciado pedía comprobar `numfac > 0` o `facturat == true`: la primera es la
  regla real de Wingest (`NUMFAC numeric(7,0)`, default 0) y se implementa tal cual;
  `FACTURAT` no existe en el DDL y no se mapea. `IDVENTA` queda fuera del cálculo de
  `invoiced()` (D4, R1).

## Next step

- Implementar el mapper entidad ↔ dominio y el adaptador
  `WingestSalesNoteGateway`, con la estrategia de escritura y borrado de líneas
  (R3).
- Verificar el DDL real de `albfacli` y cerrar R2 antes de la primera escritura en
  Wingest (R1 cerrado el 2026-10-30 con el DDL real de `EJEFAC` / `NUMFAC`).
