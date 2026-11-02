---
id: sales-note-wingest-gateway
module: sales
title: "Adaptador Wingest del albarán de venta (WingestSalesNoteGateway): alta, actualización y consulta de estado"
status: closed
updated: 2026-11-01
rf: RF-7
---

# Feature: sales-note-wingest-gateway

## Objective

Implementar el **adaptador Wingest** del puerto `ErpSalesNoteGateway` (`sales/note/application/ports/ErpSalesNoteGateway.java`),
la clase `WingestSalesNoteGateway`, que cierra el camino de escritura RF-7 contra las tablas
`albfacca` (cabecera) y `albfacli` (líneas) del ERP Externo:

- `findNoteStatus(exercise, series, number)` → estado de facturación del albarán en Wingest.
- `create(note)` → alta de cabecera + líneas.
- `update(note)` → mutación de la cabecera existente + reescritura de sus líneas.

Además, **despertar el bean graph**: registrar el adaptador como bean del contexto de Spring y
cablear los repositorios y las entidades de `sales` en la aplicación, de modo que el caso de uso
`SyncSalesNoteUseCase` y el endpoint `POST /api/sales-notes/sync` dejen de estar dormidos.

## Problem

El dominio, los DTO, el mapeador, el caso de uso, el puerto, el controlador HTTP, la entidad de
cabecera, la entidad de líneas, los repositorios y los mappers `Entidad ↔ Dominio` **ya existen**
(`sales-note-application-ports`, `sales-note-sync-use-case`, `sales-note-sync-controller`,
`sales-note-albfacca-entity`, `sales-note-albfacli-entity`, `sales-note-wingest-jpa-repositories`,
`sales-note-wingest-entity-mappers`, `sales-note-header-update-mutation`). Lo que falta es
exactamente el eslabón que escribe: **nadie llama a `gateway.create(...)` / `gateway.update(...)`
porque no existe implementación del puerto**.

El estado actual del bean graph lo confirma:

| Pieza | Estado | Evidencia |
|---|---|---|
| Puerto `ErpSalesNoteGateway` | existe, 3 operaciones | `application/ports/ErpSalesNoteGateway.java` |
| Implementación del puerto | **NO EXISTE** | `grep -rn "implements ErpSalesNoteGateway"` → 0 resultados |
| `SalesNoteConfiguration` | dormido (`@ConditionalOnBean(ErpSalesNoteGateway.class)`) | `infrastructure/config/SalesNoteConfiguration.java:10-12` |
| `SalesNoteSyncController` | dormido (`@ConditionalOnBean(ErpSalesNoteGateway.class)`) | `infrastructure/http/controller/SalesNoteSyncController.java:29-30` |
| Repositorios `albfacca` / `albfacli` | existen, pero **fuera del contexto de la app** | `app/.../ErpBridgeApplication.java:9-20` no lista `sales` en `@EnableJpaRepositories` ni en `@EntityScan` |
| Tablas `albfacca` / `albfacli` | **sin DDL real verificado** | R1/R2/R3 de `sales-note-albfacca-entity` y `sales-note-albfacli-entity` |

## Why

RF-7 dice que Datom sincroniza albaranes de venta contra el ERP Externo y que, si el albarán no
está facturado, se **crea o se actualiza** en el ERP. Hoy el flujo HTTP responde 404 en producción
porque no hay adaptador: `SalesNoteSyncController` está condicionado a un bean que nadie produce.

## Scope

### In

- `sales/note/infrastructure/erp/wingest/gateway/WingestSalesNoteGateway.java` — adaptador del
  puerto, con las tres operaciones y sus invariantes de escritura.
- Un método de lectura nuevo en `WingestSalesNoteJpaRepository`: la proyección del estado de
  facturación **por la clave natural completa** (`can`, `ejealb`, `numalb`, `serfac`).
- Cableado del bean graph:
  - `app/.../ErpBridgeApplication.java`: `sales` en `@EnableJpaRepositories` y en `@EntityScan`.
  - `app/.../ErpAdapterSelectorContractTest.java`: el adaptador nuevo en la lista del contrato del
    selector global.
  - `sales/.../architecture/ApplicationLayerDependencyTest.java`: la hoja `gateway/` en el árbol
    espejado, con el `.gitkeep` correspondiente en `sales/invoice/`.
- Tests: unitarios (mocks de los repositorios y del gateway de formas de pago) y de slice
  (`@DataJpaTest` sobre H2) del adaptador.

### Out

- **Cambiar el contrato del puerto** (`void` → `Result<..., TechnicalError>`): el puerto está
  cerrado y revisado (`sales-note-application-ports`); la deuda del modelo de error queda
  registrada como riesgo R-ERR (ver "Open risks"), no se resuelve en esta feature.
- La **rehidratación completa** del agregado con líneas: el puerto no la pide (sus escrituras son
  `void`).
- **Asignar `IDVENTA`** desde el contador `newcontador` y **avanzar `NUMALBCLI`**: ADR-026 §3.3
  deja pendente el consumo de `WingestCounterService` por `sales/`; ningún módulo lo consume hoy.
  Se documenta como riesgo R-CTR.
- Verificar el **DDL real** de `albfacca` / `albfacli` contra una instalación de Wingest (riesgos
  R1/R2/R3 heredados de las features de entidad).
- Cualquier cambio en `application/`, `domain/` o en el contrato HTTP.

## Constraints

- **Java 25, Spring Boot 4.1, sin Lombok, sin Javadoc** (AGENTS.md §1, §3). Comentarios `//`
  sólo para el *por qué*.
- **ADR-024**: identificadores, comentarios y tests en inglés; el español queda para los mensajes
  de cara a Datom.
- **Clean Architecture** (AGENTS.md §10): el adaptador es `infrastructure`; puede usar
  `domain` y `application`, nunca al revés. El guard `LayerDependencyDependencyTest` de `sales`
  lo verifica.
- **Skill `erp-gateway-naming`**: el adaptador se llama `Wingest<Concepto>Gateway` y se activa con
  `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")` — el selector global
  único (ADR-018). Nunca `@Service`: el precedente del repo es `@Component`.
- **Skill `jpa-repository-conventions` / ADR-012**: la escritura es `save(entity)` sobre clave
  natural no nula (UPSERT); sin `@Version`, sin `@Lock`, sin `EntityManager` inyectado, sin
  `@Modifying` de UPSERT. El *reload* tras el UPSERT verifica que la fila existe.
- **Skill `tdd-strict`**: un test por comportamiento, RED → GREEN → REFACTOR, mocks sólo de
  dependencias externas (repositorios y puertos).
- **Precedente de transacción** (D7 de `sales-note-wingest-jpa-repositories`): el `@Modifying` de
  borrado **no** lleva `@Transactional`; la transacción la abre el gateway.
- Precedente de logging: `private static final Logger log = LoggerFactory.getLogger(...)`, `log.debug`.

## Design decisions

| # | Decisión | Razonamiento |
|---|---|---|
| D1 | El adaptador vive en `...infrastructure.erp.wingest.gateway` y se llama `WingestSalesNoteGateway` | Lo pide el encargo y coincide con `provider` (`.../wingest/gateway/`) y `catalog`. `sales` ya tiene `.../wingest/adapter/` para el validador de días de pago: `gateway/` (adaptador del puerto) y `adapter/` (utilidades del vendor) conviven igual que en `provider`. |
| D2 | El bean es `@Component` + `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")` | Skill `erp-gateway-naming` (diagnóstico #4) y ADR-018: el selector del vendor es **global**. El mismo criterio que `WingestCustomerGateway`, `WingestProviderGateway` y `WingestCatalogGateway`. `ErpAdapterSelectorContractTest` se amplía para incluirlo. |
| D3 | `create` y `update` abren la transacción (`@Transactional`); `findNoteStatus` usa `@Transactional(readOnly = true)` | Precedente de `WingestCustomerGateway` / `WingestProviderGateway`. Necesario porque `deleteByCanAndEjealbAndNumalb` es un `@Modifying` sin `@Transactional` (D7 de la feature de repositorios). |
| D4 | `create` inserta la cabecera con `saveAndFlush` **antes** de `saveAll(líneas)` | `SalesNoteLineEntity.idrecno` es `@GeneratedValue(strategy = IDENTITY)`: Hibernate ejecuta el INSERT de la línea en el `persist` para obtener la clave generada, y esa clave sólo existe si la cabecera ya está insertada (FK `albfacli` → `albfacca`). El flush explícito fija el orden cabecera → líneas sin depender del plan de flush de Hibernate. |
| D5 | `update` muta la cabecera **cargada y gestionada**, no construye una entidad nueva | `SalesNoteEntityMapper.updateEntity(target, note, forpagCode)` muta la entidad existente y, por diseño, **no** escribe `EJEFAC`, `NUMFAC`, `IDVENTA`, `CODCLI` ni `SERFAC` (D2/D3 de `sales-note-header-update-mutation`). Reconstruir la cabecera desde cero perdería el estado de facturación y la identidad. |
| D6 | `update` valida `NUMFAC == 0` sobre la fila cargada y lanza `SalesNoteAlreadyInvoicedException` | La política de actualización lo pide explícitamente y es la revalidación que RF-7c exige antes de mutar: entre `findNoteStatus` y `update` el albarán pudo facturarse en Wingest. Se reutiliza la excepción existente (409 en el controlador) — no se inventa vocabulario de error nuevo. |
| D7 | `findNoteStatus` consulta por la **clave natural completa** (ejercicio, serie, número) mediante una proyección nueva del repositorio | El puerto garantiza que "la clave de búsqueda del albarán es la clave natural completa: ejercicio + serie + número" (`sales-note-application-ports`, criterio de aceptación). La proyección existente `findBillingStatusByIdCanAndIdEjealbAndIdNumalb` filtra sólo por tres columnas. Se **añade** un método (extensión aditiva; no se toca el existente ni su test). |
| D8 | El estado se proyecta como `exists = true`, `invoiced = NUMFAC > 0`, `total = TOTFAC` | Regla fijada en ADR-025 §2.1: "un albarán está facturado si y sólo si `NUMFAC > 0`". `SalesNoteBillingStatus.invoiced()` ya codifica esa regla; `ExternalSalesNoteStatus.exists` es siempre `true` cuando el `Optional` está presente (redundancia ya anotada en la feature del puerto). |
| D9 | El código `forpag` se resuelve en el gateway contra `ErpPaymentMethodGateway.findByName(...)` | El puerto `void create(SalesNote note)` **no** transporta proyección, a diferencia de `ErpCustomerGateway.save(customer, paymentMethodProjection, postalProjection)`. El dominio sólo lleva el **nombre** (`PaymentMethodName`); la columna `FORPAG` necesita el **código** del catálogo `forpag`. La resolución es del adaptador, como el `CategoryCodeResolver` en `WingestCatalogGateway`. |
| D10 | Si la forma de pago no existe en el catálogo, `create` escribe `forpag = ""` y `update` **conserva** el código almacenado | El mapper ya está diseñado para eso: `SalesNoteCommercialConditionsMapper.updateEntity` no borra `FORPAG` cuando el código resuelto viene vacío ("una resolución fallida no es una petición de borrar la forma de pago de la fila", D4 de `sales-note-header-update-mutation`). No se bloquea la sincronización por un dato de catálogo: el puerto no tiene canal de error y el error de "forma de pago no encontrada" ya está resuelto en `customer` con un `Result` que aquí no existe (riesgo R-ERR). |
| D11 | `update` reescribe las líneas por **borrado masivo + inserción**, no por diff | Es la política de borrado explícita de `sales-note-albfacli-entity` (R5) y la única que `WingestSalesNoteLineJpaRepository` soporta (`deleteByCanAndEjealbAndNumalb`). El conjunto insertado es exactamente `note.lines()`. **Superado** por [`sales-note-line-reconciliation`](sales-note-line-reconciliation.md) (2026-11-02, ADR-029): la actualización reconcilia por `NUMLIN` y el borrado masivo desaparece. |
| D12 | `ULTLIN` no lo escribe el gateway: lo escribe `SalesNoteReferencesMapper.writeReferences` a partir de `note.lines().size()` | El mapper ya lo hace en `toEntity` **y** en `updateEntity`. Duplicarlo en el gateway violaría DRY y abriría la puerta a dos fuentes de verdad. El gateway garantiza la **precondición** que lo hace correcto: el conjunto de líneas insertado es `note.lines()`. |
| D13 | `update` verifica tras la reescritura que las líneas en BD son exactamente las esperadas | Detecta una reescritura incompleta (líneas huérfanas o perdidas), que es el riesgo R5 de `sales-note-albfacli-entity`. El coste es una lectura por cabecera (`findByIdentification...OrderByIdentificationNumlinAsc`). |
| D14 | Tras el UPSERT se relee la fila y, si falta, se lanza `IllegalStateException` | Patrón de reload del skill `jpa-repository-conventions` (diagnósticos #3/#4) y de `WingestCustomerGateway`: una fila ausente tras un UPSERT es un bug, nunca un silencio. En `update` la fila ya está cargada; la verificación se concentra en `create`. |
| D15 | El gateway **no** rehidrata el agregado con líneas | El puerto no expone una lectura del documento; `SalesNoteEntityMapper.toDomain` deja `lines` vacío a propósito ("las líneas se rehidratan una a una y las compone el gateway" — comentario hoy inexistente en el flujo porque no hay gateway). Rehidratar sin consumidor es trabajo no solicitado. |
| D16 | El adaptador **no** cambia el `@EmbeddedId` ni el modelo de `albfacca`/`albfacli` | Riesgo R1 heredado: si la clave real de `albfacca` incluye `SERFAC`, el `@EmbeddedId` debe ampliarse antes de la primera escritura real. Ampliarlo sin el DDL verificado sería inventar. |
| D17 | El cableado en `app` añade `sales` a `@EnableJpaRepositories` y `@EntityScan` | Sin esto los repositorios de `sales` no son beans, el adaptador no puede inyectarse y el contexto de la aplicación **no arranca**. Es el coste inevitable de "despertar el bean graph". El riesgo de `ddl-auto: update` sobre el esquema real queda registrado (riesgo R-DDL). |
| D18 | La hoja `gateway/` entra en el árbol espejado del guard de arquitectura | `ApplicationLayerDependencyTest` exige que `note` e `invoice` expongan la misma lista de hojas. Crear `gateway/` sólo en `note` rompería el espejo: se añade la hoja a `EXPECTED_LEAVES` y se crea `sales/invoice/infrastructure/erp/wingest/gateway/.gitkeep`. |

## Column map (as implemented)

Cabecera (`albfacca`) y líneas (`albfacli`) no se tocan: el mapeo ya está cerrado y revisado en
`sales-note-albfacca-entity` (103 columnas) y `sales-note-albfacli-entity` (35 columnas). Lo que
aporta este adaptador es **cuándo** y **en qué orden** se escriben:

| Paso | Operación | Origen |
|---|---|---|
| alta de cabecera | `SalesNoteEntityMapper.toEntity(note, forpagCode)` | `albfacca` completa |
| alta de líneas | `SalesNoteLineEntityMapper.toEntity(line, note)` por línea de `note.lines()` | `albfacli` completa, con el contexto de cabecera (divisa, IVA, fechas, cliente) |
| lectura de estado | `findBillingStatusBy...(can, ejealb, numalb, serfac)` | `NUMFAC` + `EJEFAC` + `TOTFAC` |
| borrado de líneas | `deleteByCanAndEjealbAndNumalb("B", ejealb, numalb)` | todas las líneas de la cabecera |
| `ULTLIN` | `SalesNoteReferencesMapper.writeReferences` → `note.lines().size()` | nº de líneas del agregado |

## Open risks

- **R-ERR — el puerto no puede reportar fallos técnicos.** `create`/`update` devuelven `void`: un
  `DataAccessException` sube hasta el controlador y sale como 500 genérico, sin cuerpo de error.
  El precedente (`customer`, `provider`, `catalog`) usa `Result<T, TechnicalError>` + 503. La
  feature `sales-note-application-ports` dejó explícitamente el modelo de error para cuando
  existiera el adaptador; con el puerto ya cerrado y consumido por `SyncSalesNoteUseCase`, ampliarlo
  es un cambio de contrato de aplicación que excede el alcance de esta feature. **Deuda a cerrar en
  su propia feature.**
- **R-CTR — contadores Wingest sin asignar.** `IDVENTA` se escribe a `0` (mapper de auditoría) y
  `NUMALBCLI` no se avanza. ADR-026 §3.3 deja pendiente que `sales/` consuma
  `WingestCounterService` (`nextSalesId` para `IDVENTA`, `advanceSalesNote` para `NUMALBCLI`).
  Consecuencia: el correlativo interno de venta no se asigna y el contador de numeración de albaranes
  de Wingest no se adelanta al número que envía Datom. Ningún módulo consume hoy el servicio de
  contadores, así que la deuda es transversal, no exclusiva de `sales`.
  **Cabecera cerrada** por
  [`sales-note-counters-header`](sales-note-counters-header.md) (2026-11-02): el alta del albarán
  asigna `IDVENTA` desde `nextSalesId` y avanza `NUMALBCLI` con `advanceSalesNote`; `update`
  conserva el `IDVENTA` persistido. **Líneas cerradas** por
  [`sales-note-line-reconciliation`](sales-note-line-reconciliation.md) (2026-11-02, ADR-029): la
  numeración de línea (`IDLINEA`) se reserva en bloque atómico y la actualización reconcilia las
  líneas por `NUMLIN`. **Pendiente**: el consumo del servicio por `purchasing/` y `catalog/`.
- **R-DDL — `ddl-auto: update` sobre el esquema real.** Al cablear `sales` en `@EntityScan` de la
  aplicación, Hibernate pasa a gestionar `albfacca` y `albfacli` con `ddl-auto: update` (perfil
  `dev` contra MSSQL). El mapa de columnas de esas tablas **no está verificado contra el DDL real**
  (R2/R3 de las features de entidad) y `albfacli` mapea seis columnas `varchar(MAX)` como
  `length = 1048576`. Es el mismo patrón que ya siguen `customer`, `provider` y `catalog`, pero
  sobre tablas cuyo DDL no está verificado: revisar `ddl-auto` antes de apuntar el perfil `dev` a
  una instalación real de Wingest.
- **R-SER — la serie no está en la clave persistida.** La clave natural de `albfacca` es
  `(can, ejealb, numalb)` y `SERFAC` es una columna más (`SalesNoteEntityIdentification.serfac`).
  La lectura por clave completa (D7) detecta el desajuste, pero la **escritura** hace UPSERT sobre
  la clave de tres columnas: un albarán rectificativo que compartiese número con uno normal
  colisionaría. Es el riesgo R1 heredado de `sales-note-albfacca-entity`, y el propio documento
  condiciona la primera escritura real a verificar el DDL. El adaptador no lo agrava ni lo arregla.
- **R-ID — `IDRECNO` se regenera al reescribir las líneas.** `albfacli.IDRECNO` es
  `int IDENTITY` gestionado por la base de datos: el borrado masivo + inserción produce identidades
  nuevas para las líneas. `IDLINEA` lo escribe el mapper siempre a `0` (constante `LINE_COUNTER`) y
  no hay contador interno de línea que preservar. Ninguna tabla mapeada en el bridge referencia
  `albfacli.IDRECNO`, pero **no está verificado contra el DDL real** que ninguna otra tabla de
  Wingest lo referencie. **Cerrado** por
  [`sales-note-line-reconciliation`](sales-note-line-reconciliation.md) (2026-11-02, ADR-029): la
  reconciliación por `NUMLIN` conserva el `IDRECNO` y el `IDLINEA` de las líneas que sobreviven y
  reserva identificadores reales para las nuevas. Sigue pendiente la verificación del DDL real.
- **R-BEAN — `@ConditionalOnBean` fuera de auto-configuración.** `SalesNoteConfiguration` y
  `SalesNoteSyncController` condicionan su registro a la presencia de `ErpSalesNoteGateway`. Ese
  condicional sólo es fiable en auto-configuración; en beans de usuario el resultado depende del
  orden de escaneo. Es el patrón que ya usan `customer` y `provider` (riesgo preexistente,
  no introducido aquí), pero conviene verificarlo con el contexto real de la aplicación.
- **R-EMB — un `@Embedded` con todas sus columnas a `null` vuelve como grupo ausente.** Hibernate
  materializa un `@Embedded` (a diferencia de un `@EmbeddedId`) como `null` cuando todas sus columnas
  vienen a `null`. Una fila de un albarán en EUR tiene el grupo `foreignCurrency` íntegramente vacío,
  así que `entity.getForeignCurrency()` devuelve `null` y
  `SalesNoteForeignCurrencyMapper.clearForeignCurrency` —que no comprueba el grupo— lanza
  `NullPointerException` sobre cualquier fila cargada desde la base de datos. El adaptador lo
  esquiva restaurando el grupo antes de mutar la fila, porque el mapper revisado queda fuera del
  alcance de esta feature. **El defecto real es del mapper** y debe cerrarse en su propia feature:
  `clearForeignCurrency` debe tolerar el grupo ausente. Mientras tanto, el mismo `NPE` alcanzaría a
  cualquier otro consumidor del grupo `foreignCurrency` sobre una fila en EUR.
  **Cerrado** por [`sales-note-foreign-currency-zero-defaults`](sales-note-foreign-currency-zero-defaults.md):
  las columnas `*div` se persisten con cero (`NOT NULL DEFAULT 0` en el DDL de Wingest), el
  mapper del grupo recrea el grupo ausente y el adaptador retira su guarda defensiva.

## Task checklist

- [x] **T1 — Proyección de estado por clave natural completa.**
      Añadir a `WingestSalesNoteJpaRepository` un método de lectura del estado de facturación
      filtrado por `(can, ejealb, numalb, serfac)`, reutilizando el record de proyección
      `SalesNoteBillingStatus` y su regla `invoiced()`.
      *AC:* el método devuelve `Optional<SalesNoteBillingStatus>`; filtrado por serie; un test de
      slice demuestra que una fila con otra `SERFAC` **no** aparece y que `invoiced()` es cierto
      sólo con `NUMFAC > 0`.
- [x] **T2 — Tests unitarios del adaptador (RED).**
      Test unitario sin Spring: repositorios de cabecera y de líneas y `ErpPaymentMethodGateway`
      mockeados; agregado `SalesNote` real construido con un *mother* de test.
      *AC:* casos cubiertos — `findNoteStatus` presente (invoiced/no invoiced) y ausente;
      `create` persiste cabecera y todas las líneas con la clave de cabecera correcta;
      `update` no escribe un albarán facturado (lanza `SalesNoteAlreadyInvoicedException`); `update`
      borra las líneas de la cabecera antes de insertar las nuevas; `update` inserta exactamente
      `note.lines()`; el `forpag` resuelto se escribe y el no resuelto no borra el almacenado.
- [x] **T3 — Implementación de `WingestSalesNoteGateway` (GREEN).**
      Las tres operaciones del puerto, con las invariantes de D3–D15.
      *AC:* los tests de T2 pasan; `update` conserva `NUMFAC`, `EJEFAC`, `IDVENTA`, `CODCLI` y
      `SERFAC` de la fila cargada.
- [x] **T4 — Test de slice del adaptador sobre H2 (`@DataJpaTest`).**
      Adaptador real contra la base de datos real (H2 embebido del módulo `sales`): alta con
      cabecera y líneas, y actualización con reescritura de líneas.
      *AC:* tras `create` la cabecera y las líneas están en BD y la línea resuelve su cabecera por
      la FK compuesta; tras `update` quedan exactamente las líneas nuevas (las viejas no
      sobreviven), `ULTLIN` coincide con el nº de líneas y `NUMFAC`/`EJEFAC`/`IDVENTA` de la fila
      original se conservan.
- [x] **T5 — Cableado del bean graph.**
      `sales` en `@EnableJpaRepositories` y `@EntityScan` de `ErpBridgeApplication`; el adaptador
      nuevo en el `@ValueSource` de `ErpAdapterSelectorContractTest`; hoja `gateway/` en
      `EXPECTED_LEAVES` del guard de `sales` con su `.gitkeep` en `sales/invoice/`.
      *AC:* el contexto de la aplicación arranca con el adaptador como bean (el `ErpSalesNoteGateway`
      resuelve y `SalesNoteConfiguration` publica el `SyncSalesNoteUseCase`); el contrato del
      selector global sigue verde; el guard de arquitectura de `sales` sigue verde.
- [x] **T6 — Verificación y cierre.**
      Suite completa de `sales`, guard de arquitectura, revisión nativa de la rama y cierre del
      documento.
      *AC:* `./mvnw -pl sales test` en verde; revisión nativa ejecutada (respuesta `declined`
      según instrucción del owner); documento de feature en `status: closed` e índice actualizado.

## Applicable checks

- `./mvnw -pl sales test` — unitarios + slice (H2, sin Docker).
- `./mvnw -pl sales -am test` — incluye `shared` y `test-support` por dependencia.
- `./mvnw -pl app test` — contrato del selector global y contexto de la aplicación.
- Guard de arquitectura: `sales/.../architecture/ApplicationLayerDependencyTest` (incluido en la
  suite de `sales`).

## Verification evidence

- **T1 — Proyección por clave natural completa.** `WingestSalesNoteJpaRepository` gana
  `findBillingStatusByIdCanAndIdEjealbAndIdNumalbAndIdentificationSerfac(can, ejealb, numalb, serfac)`
  (extensión aditiva; el método previo y sus tests quedan intactos). Evidencia en
  `WingestSalesNoteJpaRepositoryTest`: `findsTheBillingStatusByTheFullNaturalKey` (presente para
  `serfac = 2`), `aNoteOfAnotherSeriesIsNotProjected` (una fila con `SERFAC = 1` **no** aparece al
  consultar `serfac = 2`) y `theBillingStatusOfTheFullNaturalKeyIsInvoicedWithAPositiveInvoiceNumber`
  (`invoiced()` cierto sólo con `NUMFAC = 987`).
- **T2 — RED observado.** `./mvnw -pl sales test -Dtest=WingestSalesNoteGatewayTest` contra un
  gateway stub: `Tests run: 11, Failures: 1, Errors: 10` — `UnsupportedOperation not implemented yet`
  en las once conductas. Tras T3, la misma clase queda en `Tests run: 11, Failures: 0, Errors: 0`.
  Los once comportamientos exigidos por el AC están cubiertos (estado presente facturado / no
  facturado / ausente, consulta por clave completa, cabecera + todas las líneas, `forpag` resuelto y
  `forpag` no resuelto, `SalesNoteAlreadyInvoicedException` sin escritura, borrado antes de insertar,
  inserción exacta de `note.lines()` y conservación del `forpag` almacenado).
- **T3 — GREEN.** `WingestSalesNoteGateway` en
  `sales/note/infrastructure/erp/wingest/gateway/`, `@Component` + `@ConditionalOnProperty(erp.adapter
  = wingest)`, con las invariantes de D3–D15. El `update` opera sobre la entidad cargada y gestionada,
  de modo que `NUMFAC`, `EJEFAC`, `IDVENTA`, `CODCLI` y `SERFAC` de la fila persistida sobreviven.
- **T4 — Slice sobre H2.** `WingestSalesNoteGatewaySliceTest` (`@DataJpaTest`, perfil `test`): tras
  `create` la cabecera y las dos líneas están en BD y la línea resuelve su cabecera por la FK compuesta
  (`can`/`ejealb`/`numalb`); tras `update` queda exactamente la línea nueva, `ULTLIN == 1` y
  `NUMFAC = 0`, `EJEFAC = 2026`, `IDVENTA = 555` de la fila original se conservan.
- **T5 — Cableado.** `sales` entra en `@EnableJpaRepositories` y en `@EntityScan` de
  `ErpBridgeApplication`; el adaptador entra en el `@ValueSource` de `ErpAdapterSelectorContractTest`
  (11 casos en verde); la hoja `infrastructure/erp/wingest/gateway` entra en `EXPECTED_LEAVES` con su
  `.gitkeep` en `sales/invoice/`. `ErpSalesNoteAdapterWiringTest` prueba que el bean existe con
  `erp.adapter = wingest`, que no existe con otro vendor y que `SalesNoteConfiguration` publica el
  `SyncSalesNoteUseCase`.
- **T6 — Verificación.** `./mvnw -pl sales test` → `Tests run: 508, Failures: 0, Errors: 0,
  Skipped: 0` (incluye el guard de arquitectura de `sales`, 6 tests). `./mvnw -pl sales,app test` →
  `sales` 508 en verde y `app` 19 en verde con 1 skip (el `ErpBridgeApplicationSmokeTest`
  preexistente, `@Disabled`). Revisión nativa ejecutada sobre el candidato
  `sha256:b397c126a4762185e3af6a14b1efdaf23dba2e9f4b8553e50d6480c914db7af3` (13 ficheros, 1091
  líneas, riesgo `medium`): el consent envelope se respondió **`declined`** según instrucción del
  owner, con `action: declined` y `consent: declined_this_candidate` — sin registro de revisión y sin
  tocar el interruptor global de RDD.

## Progress

- 2026-11-01 — T1..T6 planificados. Decisiones clave fijadas: adaptor en `.../wingest/gateway/`
  con el selector global (D1, D2); `create` con `saveAndFlush` de la cabecera antes de las líneas
  por el `IDENTITY` de `IDRECNO` (D4); `update` sobre la entidad cargada, preservando los
  invariantes de facturación e identidad (D5, D6); lectura de estado por la clave natural completa
  (D7, D8); resolución del `forpag` en el adaptador (D9, D10); reescritura de líneas por
  borrado masivo (D11) con `ULTLIN`Delegado al mapper (D12).
- 2026-11-01 — T1..T6 implementados y verificados. El adaptador
  `WingestSalesNoteGateway` vive en `sales/note/infrastructure/erp/wingest/gateway/` y se activa con
  el selector global `erp.adapter = wingest`. `sales` queda cableado en `@EnableJpaRepositories` y
  `@EntityScan`, de modo que el bean graph de RF-7 deja de estar dormido. Suite de `sales` en verde
  (508 tests) y suite de `app` en verde (19 tests). Revisión nativa respondida `declined`.
- 2026-11-01 — Desviación registrada: el adaptador restaura el grupo `@Embedded` `foreignCurrency`
  cuando la fila cargada lo trae nulo (riesgo **R-EMB**). El defecto real está en
  `SalesNoteForeignCurrencyMapper.clearForeignCurrency`, fuera del alcance de esta feature.

## Decisiones

- **El contrato del puerto no se toca.** `void create/update` se mantiene tal cual; el modelo de
  error queda como deuda explícita (R-ERR) en lugar de reescribir un contrato cerrado a mitad de
  camino.
- **El adaptador resuelve el `forpag`.** El puerto de `sales` no transporta proyección (a diferencia
  del de `customer`), así que la resolución del código de la forma de pago es responsabilidad del
  adaptador; si no se resuelve, `update` conserva el código almacenado y `create` lo deja vacío.
- **La serie se lee con la clave completa, pero la escritura no cambia el `@EmbeddedId`.** Ampliar
  la clave persistente exige el DDL real (riesgo R1 heredado).
- **La reescritura de líneas regenera `IDRECNO`.** Consecuencia asumida y registrada (R-ID).
- **El adaptador neutraliza el grupo `foreignCurrency` ausente.** *(Decisión superada el
  2026-11-02: la guarda `ensureForeignCurrencyGroup` se retiró y el defecto se corrigió en
  el mapper, que es el dueño del grupo — ver
  [`sales-note-foreign-currency-zero-defaults`](sales-note-foreign-currency-zero-defaults.md).)*
  El mapper revisado quedaba fuera de alcance, así que el adaptador restauraba el grupo
  antes de mutar la fila en lugar de ampliar la feature para tocarlo. El defecto real quedó
  registrado como R-EMB.

## Next step

- Cerrar R-ERR (modelo de error del puerto) y R-CTR (consumo de `WingestCounterService` por
  `sales/`) en features propias, y verificar el DDL real de `albfacca` / `albfacli` antes de la
  primera escritura contra una instalación de Wingest (R-DDL, R-SER, R-ID).
  - R-CTR: **cabecera cerrada** en
    [`sales-note-counters-header`](sales-note-counters-header.md) (2026-11-02) y **líneas cerradas**
    en [`sales-note-line-reconciliation`](sales-note-line-reconciliation.md) (2026-11-02, ADR-029);
    queda el consumo por `purchasing/` y `catalog/`.
- Cerrar R-EMB: **hecho** en
  [`sales-note-foreign-currency-zero-defaults`](sales-note-foreign-currency-zero-defaults.md)
  (2026-11-02): las columnas `*div` persisten cero, el mapper tolera el grupo ausente y el
  adaptador ya no lleva la guarda `ensureForeignCurrencyGroup`.
