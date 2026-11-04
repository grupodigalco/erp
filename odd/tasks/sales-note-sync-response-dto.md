---
id: sales-note-sync-response-dto
module: sales
title: "La sincronización de albaranes de venta responde con el albarán rehidratado"
status: in-progress
updated: 2026-11-04
rf: RF-7
---

# Sales note sync — respuesta DTO rehidratada

## Objetivo

`POST /api/sales-notes/sync` devuelve el `SalesNoteDto` **rehidratado desde la base de datos**
—el estado realmente asentado en el ERP externo— en lugar de la respuesta técnica mínima
`SalesNoteSyncResult(exercise, series, number, timestamp, action)`.

Alinea el módulo `sales` con el patrón canónico de `customer` y `provider`:
`save → findById → toDomain(reloaded) → toDto → HTTP 200 con el DTO`.

## Problema

`SalesNoteSyncController` devuelve `SalesNoteSyncResult`: una respuesta técnica que no permite a
Datom verificar **qué se asentó realmente** en el ERP externo. Datom es la única fuente de verdad
de los datos, pero hoy el bridge le devuelve una confirmación ciega.

## Por qué

- **Coherencia**: `customer`, `provider` y `catalog` devuelven el DTO de negocio rehidratado. `sales`
  es el único módulo que devuelve un record técnico.
- **Verificación de campo**: Datom puede confrontar lo enviado contra lo asentado (líneas, jerarquía,
  precios, bases imponibles y totales), que es exactamente el propósito de ADR-007 §3.7.
- **Read path**: ADR-034 §2.5 (D5) declara que el read path de líneas **todavía no tiene consumidor en
  producción** y que se entrega como *infraestructura preparada* para el caso de uso de
  facturación/impresión. Esta feature le da el primer consumidor real.
- **Agnosticismo**: el contrato HTTP y el DTO **no** exponen conceptos de Wingest (`IDVENTA`,
  `IDLINEA`, `NUMFAC`). El DTO es el mismo que ya viaja en la request.

## Decisiones de diseño

| # | Decisión | Motivo |
|---|---|---|
| D1 | El gateway devuelve el agregado **rehidratado**: `create`/`update` pasan a devolver `SalesNote` | Es exactamente el `save → findById → toDomain(reloaded)` de los módulos hermanos (ADR-007 §3.8, ADR-012 §3.4). Evita un método de lectura adicional en el port. |
| D2 | El read path se apoya en `findByIdCanAndIdEjealbAndIdNumalb` (el finder **existente**, sin serie) | La clave natural de la fila en Wingest es `(CAN, EJEALB, NUMALB)`; `SERFAC` es atributo, no identidad. El write path (`create`/`update`) ya localiza por esa clave: la recarga debe usar la **misma** clave que la escritura. No hace falta método de repositorio nuevo. |
| D3 | La composición cabecera+líneas vive en `SalesNoteEntityMapper.withLines(header, lines)` | `SalesNoteEntityMapper.toDomain` deja `lines` vacío a propósito (ADR-034 §2.5). La composición usa el constructor público *bypass* del agregado (ADR-007 §3.1), porque el snapshot rehidratado es deliberadamente relajado y puede violar invariantes del camino validado (p. ej. cabecera de pack con importe propio). |
| D4 | Las líneas se rehidratan con la moneda, el tipo de cambio y la configuración fiscal **de la cabecera** | `albfacli` no guarda moneda, ni tipo de cambio, ni porcentaje de IVA: sin el contexto de cabecera la línea vuelve con `VatRate.zero()`. |
| D5 | El caso de uso devuelve `SalesNoteDto`; el controlador responde `200` con el DTO | Idéntico a `SyncCustomerUseCaseImpl` / `CustomerController`. `SalesNoteSyncResult` queda sin uso y se elimina. |
| D6 | Un único record DTO para request y response | Patrón canónico de los módulos hermanos. La validación Bean (`@NotNull`, `@NotBlank`) describe el **request**: no se ejecuta sobre la response. |
| D7 | El read path es un *snapshot* deliberadamente relajado (ADR-007 §3.7) | Ninguna fila corrupta, heredada o malformada puede provocar una excepción: todo degrada a `STANDALONE`. |

## Alcance autorizado

### Dentro

- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/gateway/WingestSalesNoteGateway.java`
- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/mapper/SalesNoteEntityMapper.java`
- `sales/src/main/java/com/digalco/erp/sales/note/application/mapper/SalesNoteDtoMapper.java`
- `sales/src/main/java/com/digalco/erp/sales/note/application/ports/ErpSalesNoteGateway.java`
- `sales/src/main/java/com/digalco/erp/sales/note/application/usecase/SyncSalesNoteUseCase.java`
- `sales/src/main/java/com/digalco/erp/sales/note/application/usecase/SalesNoteSyncResult.java` (eliminación)
- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/http/controller/SalesNoteSyncController.java`
- Tests correspondientes en `sales/src/test/**` y `app/src/test/**` (el smoke test de `app/` afirma el
  body rehidratado del endpoint real)

### Fuera (no autorizado en esta feature)

- `shared/`, `customer/`, `provider/`, `catalog/` — no se tocan.
- El esquema relacional de Wingest (ningún `ALTER TABLE`).
- Corregir la divergencia serie/clave natural (`findNoteStatus` filtra por `SERFAC`, el write path no) —
  es un defecto **preexistente** y fuera de alcance.
- Cualquier concepto de Wingest en el contrato HTTP.

## Tareas

- [ ] **T1 — Read path del gateway.** `WingestSalesNoteGateway.create/update` devuelven el `SalesNote`
  rehidratado: escritura → flush → recarga de cabecera → recarga de líneas → composición.
  `SalesNoteEntityMapper.withLines(header, lines)`.
  *Verificación*: `WingestSalesNoteGatewayIT`, `WingestSalesNoteGatewaySliceTest`,
  `WingestSalesNoteGatewayTest`.
- [ ] **T2 — Mapper inverso.** `SalesNoteDtoMapper.toDto(SalesNote)` mapea los 15 campos del agregado
  a los 23 records DTO (líneas, jerarquía, precios, totales, fechas, envío, retenciones).
  *Verificación*: `SalesNoteDtoMapperTest` (round-trip + casos nulos).
- [ ] **T3 — Caso de uso y controlador.** `SyncSalesNoteUseCase.execute` devuelve `SalesNoteDto`;
  `SalesNoteSyncController` responde `200` con el `SalesNoteDto`. Eliminar `SalesNoteSyncResult`.
  Actualizar Swagger (`@ApiResponse` 200). *Verificación*: `SyncSalesNoteUseCaseTest`,
  `SyncSalesNoteUseCaseIT`, `SalesNoteSyncControllerTest`.
- [ ] **T4 — Integración y smoke.** Ajustar `WingestSalesNoteGatewayIT`, el test del controlador y
  `app/src/test/**` para el body nuevo.
- [ ] **T5 — Verificación.** `./mvnw -pl sales test` y `./mvnw -pl sales verify`.
- [ ] **T6 — Documentación de la pérdida de información.** Registrar en este documento y en el ADR los
  campos que el ERP legacy no conserva (tabla abajo) y actualizar ADR-034 §2.5.

## Criterios de aceptación

1. `POST /api/sales-notes/sync` responde `200` con un body `SalesNoteDto` (misma forma que la request).
2. El body refleja el estado **persistido**, no la request: se lee de la base de datos tras la escritura.
3. Las líneas del body reflejan la jerarquía persistida en `COMENTAR` (ADR-034) y los importes reales.
4. Totales, bases imponibles y desglose de IVA coinciden con lo enviado (es el objetivo de Datom).
5. Ningún concepto de Wingest aparece en el body (`idVenta`, `idLinea`, `numfac`).
6. El read path nunca lanza una excepción por una fila corrupta o heredada: degrada a `STANDALONE`.
7. `./mvnw -pl sales test` y `./mvnw -pl sales verify` en verde.

## Campos NO rehidratables (limitación del ERP legacy)

El snapshot rehidratado **no** es idéntico a la request en estos campos. No es un defecto del bridge:
son columnas que `albfacca` / `albfacli` no tienen.

| Campo del DTO | Valor rehidratado | Por qué |
|---|---|---|
| `customer.tradeName` | `null` | La cabecera guarda sólo `CODCLI`; no hay columna de nombre comercial. |
| `references.customerOrderReference` | `null` | No se persiste en la cabecera. |
| `references.webOrderReference` | `null` | `WEBNUM` es numérico: el texto original se pierde. |
| `shippingDetails.deliveryAddress` | `null` | La cabecera no tiene columnas de dirección de entrega. |
| `shippingDetails.packageCount` | `null` | La cabecera no tiene columna de bultos. |
| `taxConfiguration.vatExemption` | `"NONE"` siempre | `SalesNoteTaxConfigurationMapper` lo fija; no hay columna de exención. |
| `lines[].intrastatCode` | `null` | `albfacli` no tiene columna de aduana (ADR-030): Datom es la única fuente de verdad. |
| `lines[].batches` | `[]` | No hay columna de lote. |
| `lines[].warranty.type` | `"NONE"` o `"STANDARD"` | Wingest guarda sólo los días de garantía (`FECGAR` − `FECENT`). |
| `lines[].pricing.discount.kind` | `"PERCENTAGE_CASCADE"` o `"NONE"` | `TANDTO` colapsa el descuento de importe fijo a cero. |
| `paymentMethod.paymentMethod` (nombre) | descripción del catálogo | Correcto: se rehidrata de la projection (ADR-028), no del código `FORPAG`. |

**Consecuencia de contrato**: `SalesNoteCustomerDto.tradeName` y
`SalesNoteShippingDetailsDto.deliveryAddress` están marcados `@NotNull`. La validación Bean sólo
afecta al request (`@Valid @RequestBody`), no a la response, así que el body puede llevar `null`
donde el request exigía valor. El esquema OpenAPI los describe como obligatorios: hay que
documentarlo explícitamente (T6) para no engañar al consumidor.

## Checks aplicables

- TDD estricto (`skills/tdd-strict`): red → green → refactor, un test por comportamiento, mocks
  sólo de puertos externos.
- Convenciones JPA (`skills/jpa-repository-conventions`): reload-after-UPSERT, `orElseThrow`,
  reutilización de la projection, sin `@Version` / `@Lock`.
- Contratos Swagger (`skills/swagger-contracts`): anotaciones actualizadas en el controlador y los DTO.
- Arquitectura limpia (`skills/clean-architecture`): la capa `application` no importa `infrastructure`.
- `ApplicationLayerDependencyTest` (`sales/src/test/.../architecture/`) debe seguir en verde.

## Progreso

| Tarea | Estado | Evidencia |
|---|---|---|
| T1 Read path del gateway | ✅ | `WingestSalesNoteGateway.create/update` devuelven el `SalesNote` rehidratado; `SalesNoteEntityMapper.withLines(...)` compone cabecera + líneas con el constructor *bypass*. |
| T2 Mapper inverso | ✅ | `SalesNoteDtoMapper.toDto(SalesNote)` mapea los 15 campos del agregado y los 23 sub-records, tolerante a ausencias. |
| T3 Caso de uso y controlador | ✅ | `SyncSalesNoteUseCase.execute` devuelve `SalesNoteDto`; el controlador responde `200` con el DTO; `SalesNoteSyncResult` eliminado. |
| T4 Integración y smoke | ✅ | `WingestSalesNoteGatewayIT`, `WingestSalesNoteGatewaySliceTest`, `SalesNoteSyncControllerTest`, `SyncSalesNoteUseCaseIT` y `app/ErpBridgeApplicationSmokeTest` actualizados. |
| T5 Verificación | ✅ | Ver abajo. |
| T6 Documentación | ✅ | ADR-035 creado; ADR-034 §2.5 actualizado (el read path ya tiene consumidor en producción); `docs/design/sales/sales-note-postman-payloads.md` §1.3 reescrito. |
| — Commits | ⏸️ | **Pendiente de revisión.** No se ha hecho ningún commit. |

## Evidencia de verificación

| Comando | Resultado observado |
|---|---|
| `./mvnw -pl sales test` | `Tests run: 648, Failures: 0, Errors: 0, Skipped: 0` — BUILD SUCCESS |
| `./mvnw -pl sales verify` | surefire `648/0/0` + failsafe `Tests run: 29, Failures: 0, Errors: 0` (SQL Server real) — BUILD SUCCESS |
| `./mvnw -pl sales,app test` | `sales` 648/0/0 + `app` 22/0/0 — BUILD SUCCESS |
| `./mvnw -pl sales test -Dtest=ApplicationLayerDependencyTest` | `Tests run: 6, Failures: 0, Errors: 0` — el guard de Clean Architecture sigue en verde |
| Docker | Disponible (Server 29.8.0): la capa IT se ejecutó contra el contenedor SQL Server real, nada quedó omitido |

**RED → GREEN observado por tarea** (evidencia del escritor acotado):

- T1 — RED: `WingestSalesNoteGatewayTest.create_returns_the_rehydrated_note` y
  `update_returns_the_rehydrated_note` → `Expecting actual not to be null` (2 fallos, 0 errores).
  GREEN: `Tests run: 21, Failures: 0, Errors: 0`.
- T2 — RED: `SalesNoteDtoMapperTest` → 6 errores
  (`NullPointerException: Cannot invoke "SalesNoteDto.exercise()" because "dto" is null`).
  GREEN: `Tests run: 23, Failures: 0, Errors: 0`.
- T3 — RED: `SyncSalesNoteUseCaseTest` y `SalesNoteSyncControllerTest` → 3 errores por `null`.
  GREEN: `Tests run: 38, Failures: 0, Errors: 0`.

## Ficheros modificados

Producción (7):

- `sales/.../application/ports/ErpSalesNoteGateway.java` — los mutadores devuelven `SalesNote`.
- `sales/.../application/usecase/SyncSalesNoteUseCase.java` — devuelve `SalesNoteDto`.
- `sales/.../application/usecase/SalesNoteSyncResult.java` — **eliminado**.
- `sales/.../application/mapper/SalesNoteDtoMapper.java` — `toDto(SalesNote)`.
- `sales/.../infrastructure/erp/wingest/mapper/SalesNoteEntityMapper.java` — `withLines(...)`.
- `sales/.../infrastructure/erp/wingest/gateway/WingestSalesNoteGateway.java` — flush → reload → rehidratación.
- `sales/.../infrastructure/http/controller/SalesNoteSyncController.java` — 200 con el DTO; Swagger actualizado.

Tests (9 en `sales/`, 1 en `app/`).

Documentación (5): este documento, `odd/README.md`, `AGENTS.md` §7, ADR-035 (nuevo), ADR-034 §2.5 y
`docs/design/sales/sales-note-postman-payloads.md` §1.3.

## Next step

1. **Revisión del usuario** del diff (sin commits todavía).
2. **Decidir la estrategia de entrega**: el cambio suma ~880 líneas authored (por encima del
   presupuesto de ~400). Estrategia por defecto `ask-on-risk`: confirmar si va en una sola PR o
   encadenada (`stacked-to-main` / `feature-branch-chain`) y, en su caso, el corte de commits.
3. **Commits work-unit** (conConventional Commits y scope por módulo), uno por tarea cerrada, con
   tests y docs en el mismo commit.
4. **ADR-035**: pasó a `ACCEPTED` en el propio documento; falta decidir si se abre PR con la
   feature o si se levanta por separado.

## Notas y desviaciones

- **Divergencia serie / clave natural (preexistente, no corregida)**: `findNoteStatus` filtra por
  `SERFAC` (`findBillingStatusByIdCanAndIdEjealbAndIdNumalbAndIdentificationSerfac`) mientras que el
  write path localiza la fila **sin** serie. El read path usa la misma clave que la escritura, que
  es lo correcto para recargar lo que se acaba de escribir. La divergencia está documentada en
  ADR-035 §2.3 y queda fuera de alcance.
- **`SalesNoteSyncResult` eliminado**: era código muerto tras T3. **Pierde información**: la
  respuesta ya no distingue `CREATED` de `UPDATED`. Es la consecuencia directa del patrón canónico
  (`customer` y `provider` tampoco exponen la acción) y está documentada en ADR-035 §4.
- **El `app/` quedó brevemente fuera del brief del escritor** (mi error de scoping: la tarea 4 del
  enunciado sí lo incluía). El fallo se detectó y se corrigió a mano: el smoke test afirmaba
  `$.action`, que ya no existe.
