---
id: vat-regime-and-iso-status-cleanup
module: transversal
title: "H5/H6 de la auditoría de enums: `VatRegime` como VO con traductor canónico único en `shared/` y `IsoStatus` sin payload"
status: closed
updated: 2026-11-06
rf: RF-4, RF-5
---

# Feature: vat-regime-and-iso-status-cleanup

## Goal

Cerrar los dos hallazgos H5 y H6 de la auditoría de enums del contrato REST:

- **H6 — `IsoStatus`**: eliminar el accessor `description()`, código muerto sin consumidores de
  producción (el mismo argumento DRY que ADR-042 aplicó a `BillingSeries.description()`).
- **H5 — `VatRegime`**: consolidar en **un único** traductor canónico
  (`shared/infrastructure/erp/wingest/tax/`) la representación física del régimen, hacer que
  el VO normalice el caso del código y que el contrato documentado diga la verdad. La
  conversión a enum de dominio estricto se **difiere** (decisión del owner, §Why): depende de
  la tabla maestra de regímenes de IVA que Datom aún no ha entregado.

## Why

La auditoría de los 20 enums del repo dejó dos hallazgos del mismo tipo que H1/H3 (resueltos en
ADR-042):

- **H6**: `provider/.../domain/valueobjects/IsoStatus.java` es el único enum con payload de
  texto (`NONE("")`, `CERTIFICATE_APPROVED("Approved by certificate/ISO")`, …). Ningún
  consumidor de producción lee `description()`: sólo lo hace su propio test unitario.
- **H5**: `shared/.../domain/valueobjects/tax/VatRegime.java` es un `record` con regex
  `[A-Z0-9]{2}`, no un enum, y su vocabulario real (33 códigos: `R1-R9`, `S1-S9`/`SA-SD`,
  `C1-C6`, `V1-V5`, según el `@Schema` de `CustomerIdentificationDto`) sólo es visible en el
  `switch` de la infraestructura.

### Corrección de premisa: el vocabulario es de Datom, no un detalle del bridge

El `@Schema` del contrato de `customer/` documenta el régimen como dato de **Datom**
("Régimen de IVA del cliente en Datom") y promete un catálogo cerrado con error fuera del mapa.
El `record` no cumple esa promesa: acepta cualquier `[A-Z0-9]{2}`.

### Decisión del owner (2026-11-06): `VatRegime` sigue siendo Value Object

El owner **descarta** convertirlo en enum en esta rama. Sin la tabla maestra de regímenes de
IVA de Wingest/Datom, un enum obligaría a elegir entre dos salidas rotas:

- **Inventar la taxonomía fiscal** (33 tokens en inglés sin tabla maestra) → el contrato
  público quedaría atado a un catálogo fabricado.
- **Colapsar varios códigos en una misma constante** → la columna física `REGIVA` perdería
  fidelidad, porque `IdentificationMapper` escribe el código del régimen *verbatim* y el
  round-trip `REGIVA` ↔ dominio es 1:1.

Por tanto `VatRegime` **permanece como Value Object alfanumérico**, respaldado por el
catálogo maestro de Wingest, hasta que Datom entregue su taxonomía oficial de regímenes
fiscales. Lo que sí se cierra en esta rama:

1. **Un único traductor canónico** para la representación física del régimen
   (`REGIVA` + `TIPIVACLI`/`TIPIVA`), en `shared/infrastructure/` (ADR-021). Hoy el
   conocimiento físico está **duplicado** en dos clases idénticas:
   `customer/.../mapper/identification/VatRegimeColumnTranslator.java` y
   `provider/.../mapper/identification/ProviderVatRegimeColumnTranslator.java`.
2. **Tolerancia a mayúsculas/minúsculas en el VO**, alineada con ADR-041/ADR-042 y con el
   precedente de H4 (`4938e1d`, enums del contrato de `sales/`): el token que Datom envía
   se normaliza a la forma canónica en mayúsculas.
3. **El contrato documentado dice la verdad**: el `@Schema` deja de prometer un catálogo
   cerrado que la infraestructura no impone.

## Scope

### `shared/`

| Fichero | Cambio |
|---|---|
| `shared/.../domain/valueobjects/tax/VatRegime.java` | Deja de validar en mayúsculas estrictas: normaliza el código (trim + mayúsculas) y expone `findByCode(String)` (tolerante, `Optional.empty()`) como hermano de `of(String)` (estricto, lanza `InvalidVatRegimeException`). `of(null)` sigue devolviendo `null` (campo opcional). |
| `shared/.../domain/valueobjects/tax/InvalidVatRegimeException.java` | El mensaje refleja la regla vigente: dos caracteres alfanuméricos, sin distinguir mayúsculas. |
| `shared/.../infrastructure/erp/wingest/tax/VatRegimeColumnTranslator.java` (nuevo) | **Único** propietario de la representación física del régimen: `toVatTypeColumn(VatRegime)` → valor de `TIPIVACLI`/`TIPIVA` (`D`/`E`/`M`), `toRegivaColumn(VatRegime)` → valor de `REGIVA`, `toDomain(String)` → lectura tolerante (ausente, en blanco o no usable → `null`). |
| `shared/src/test/.../domain/valueobjects/tax/VatRegimeTest.java` | Normalización de caso, `findByCode` tolerante y rechazo de lo que no es alfanumérico. |
| `shared/src/test/.../infrastructure/erp/wingest/tax/VatRegimeColumnTranslatorTest.java` (nuevo) | Absorbe los dos tests de los traductores duplicados: proyección a `D`/`E`/`M`, `REGIVA` verbatim, lectura tolerante. |

### `customer/`

| Fichero | Cambio |
|---|---|
| `customer/.../mapper/identification/VatRegimeColumnTranslator.java` | **Se elimina**: su contenido vive ahora en el traductor canónico de `shared/`. |
| `customer/.../mapper/identification/IdentificationMapper.java` | `TIPIVACLI` y `REGIVA` se escriben **sólo** a través del traductor canónico. |
| `customer/.../mapper/ColumnResolvers.java` | Idem: resuelve contra el traductor canónico. |
| `customer/.../application/dto/CustomerIdentificationDto.java` | `@Schema` documenta la regla vigente (código alfanumérico de 2 caracteres, normalizado a mayúsculas) en lugar de un catálogo cerrado que el bridge no impone. |
| `customer/src/test/.../VatRegimeColumnTranslatorTest.java` | **Se elimina** (su cobertura pasa al test del traductor canónico en `shared/`). |
| `customer/src/test/.../domain/valueobjects/CustomerIdentificationTest.java` | El caso de `InvalidVatRegimeException` usa un código realmente mal formado. |
| `customer/src/test/.../http/controller/CustomerControllerSyncTest.java` | El caso 422 usa un código realmente mal formado; se añade el caso tolerante en minúsculas. |
| `customer/src/test/.../application/dto/CustomerIdentificationDtoTest.java` | Caso tolerante: `"r1"` → `VatRegime` canónico `"R1"`. |

### `provider/`

| Fichero | Cambio |
|---|---|
| `provider/.../mapper/identification/ProviderVatRegimeColumnTranslator.java` | **Se elimina**: duplicado del de `customer/`, vive en `shared/`. |
| `provider/.../mapper/identification/ProviderIdentificationMapper.java` | `TIPIVA` y `REGIVA` se escriben **sólo** a través del traductor canónico. |
| `provider/.../domain/valueobjects/IsoStatus.java` | **H6**: sin payload `description`, sin parámetro de constructor y sin accessor `description()`. |
| `provider/.../application/dto/ProviderIdentificationDto.java` | `@Schema` documenta la regla vigente del régimen. |
| `provider/src/test/.../ProviderVatRegimeColumnTranslatorTest.java` | **Se elimina** (cobertura en el test canónico de `shared/`). |
| `provider/src/test/.../domain/valueobjects/IsoStatusTest.java` | Se elimina la aserción de `description()` (H6). |
| `provider/src/test/.../domain/valueobjects/ProviderIdentificationTest.java` | El caso de `InvalidVatRegimeException` usa un código realmente mal formado. |
| `provider/src/test/.../http/controller/ProviderControllerSyncTest.java` | El caso 422 usa un código realmente mal formado; se añade el caso tolerante en minúsculas. |
| `provider/src/test/.../application/dto/ProviderIdentificationDtoTest.java` | Caso tolerante: `"r1"` → `VatRegime` canónico `"R1"`. |

### `sales/`

| Fichero | Cambio |
|---|---|
| `sales/.../mapper/tax/SalesNoteTaxConfigurationMapper.java` | `albfacca.regiva` se escribe y se lee **sólo** a través del traductor canónico. El centinela vacío deja de estar duplicado en el mapper y la rehidratación pasa del camino estricto (`VatRegime.of`, que lanzaba ante un código mal formado) al tolerante (`toDomain`). |
| `sales/src/test/.../mapper/tax/SalesNoteTaxConfigurationMapperTest.java` (nuevo) | Rehidratación de `REGIVA`: canónica, normalizada, ausente, mal formada (degrada, no lanza), entrada de catálogo desconocida (el catálogo es abierto) y los tramos de IVA. |

### Documentación

| Fichero | Cambio |
|---|---|
| `docs/architecture/adr/ADR-043-*.md` (nuevo) | ADR breve: `VatRegime` permanece como VO hasta que Datom entregue su taxonomía; el traductor canónico vive en `shared/` (ADR-021). |
| `AGENTS.md` §7 | Fila del índice de ADRs. |
| `odd/README.md` | Fila del índice de features. |

### Lo que NO cambia

- **La columna `REGIVA`**: sigue guardando el código del régimen verbatim, en `customer/` y en
  `provider/`. No hay pérdida de fidelidad.
- **La proyección `TIPIVACLI`/`TIPIVA`**: los mismos valores `D`/`E`/`M` para los mismos
  códigos.
- **`TipcliColumnResolver`**: sus comparaciones de régimen (`R1`, `R2`) viven en
  infraestructura y no cambian.
- **El dominio**: `VatRegime` no se convierte en enum en esta rama (decisión del owner).

## Constraints

- **Java 25**, sin Lombok, inyección por constructor (AGENTS.md §1, §3).
- **Sin Javadoc**; sólo comentarios `//` con un *porqué* (AGENTS.md §3).
- **TDD estricto**: el RED es el test actualizado a la expectativa nueva; GREEN es la
  implementación; REFACTOR es la limpieza. No se inventa evidencia de RED/GREEN.
- **ADR-021**: las utilidades de mapeo Wingest transversales viven en `shared/infrastructure/`.
- **Guardas de capas**: `application` **no** importa `infrastructure` en ningún módulo.
- **Sin commits**: el owner commitea (AGENTS.md §9).

## Tasks

- [x] **T1** — H6: `IsoStatus` sin payload `description` y test de `provider/` actualizado.
- [x] **T2** — `shared/`: `VatRegime` normaliza el caso y expone `findByCode`;
      `InvalidVatRegimeException` con el mensaje vigente.
- [x] **T3** — `shared/`: traductor canónico `VatRegimeColumnTranslator` + test que absorbe
      los dos tests duplicados.
- [x] **T4** — `customer/`: se elimina el traductor duplicado, los mappers pasan por el
      canónico, `@Schema` y tests actualizados.
- [x] **T5** — `provider/`: se elimina el traductor duplicado, el mapper pasa por el canónico,
      `@Schema` y tests actualizados.
- [x] **T6** — ADR-043 redactada, índice de `AGENTS.md` y de `odd/README.md` actualizados.
- [x] **T7** — `./mvnw clean test` en verde sobre el reactor completo.
- [x] **T8** — `sales/`: `SalesNoteTaxConfigurationMapper` pasa por el traductor canónico
      (escritura y lectura tolerante) + test focalizado del mapper.

## Verification

- `./mvnw clean test` — **BUILD SUCCESS** sobre el reactor completo: test-support 47,
  shared 972, customer 514, provider 433, catalog 140, sales 792, app 23
  (0 fallos, 0 errores, 0 skipped).
- RED observado (`shared/`): tras reescribir los tests, la compilación falla por
  `cannot find symbol: findByCode` y `cannot find symbol: class VatRegimeColumnTranslator`.
- RED observado (`shared/`, centinela vacío): `nullRegime_writesTheEmptySentinel` falla
  (`expected: isEmpty()` / `actual: null`).
- RED observado (`sales/`, lectura tolerante): con la línea anterior
  (`VatRegime.of(configuration.getRegiva())`), `regiva_malformed_degradesToNoRegime` falla con
  `InvalidVatRegime Invalid vatRegime: 'R12' must be null or exactly two alphanumeric
  characters` — es decir, la rehidratación **lanzaba** donde ahora degrada.
- `ApplicationLayerDependencyTest` de `shared/` en verde: la capa `application` no importa
  `infrastructure` (el VO resuelve la normalización; el traductor queda en
  `shared/infrastructure/`).
- `grep -rn "ProviderVatRegimeColumnTranslator" --include="*.java"` → sin hits. Las dos
  clases duplicadas y sus dos tests se han eliminado.
- `grep -rn "description()" provider/src` → sin hits sobre `IsoStatus` (los que quedan son de
  `PaymentMethodProjection`, otro concepto).
- Los documentos de diseño vivos que apuntaban al traductor eliminado
  (`docs/design/sales/sales-note-aggregate-root-spec.md` y
  `docs/design/sales/sales-note-domain-design.md`) se han actualizado al path canónico. Los
  documentos de ODD **cerrados** que citan el path viejo (`odd/tasks/sales-note-header-draft.md`,
  `odd/tasks/rf5-provider-entity-mapper.md`, `odd/tasks/provider-mapper-test-organization.md`)
  se dejan como registro histórico: la decisión que documentan —"el mapeo vive en
  infraestructura, no en el dominio"— sigue vigente.

## Follow-ups

- **H5 en su forma original** (enum de dominio con tokens en inglés) se reabre cuando Datom
  entregue su taxonomía oficial de regímenes fiscales.

## Progress

- 2026-11-06: H6 implementado y verificado en verde
  (`./mvnw -pl provider test -Dtest=IsoStatusTest`).
- 2026-11-06: el owner decide **no** convertir `VatRegime` en enum (falta la tabla maestra de
  regímenes de IVA) y fija el alcance de esta rama: traductor canónico único + tolerancia a
  mayúsculas/minúsculas + contrato documentado.
- 2026-11-06: T2–T5 implementados por un writer acotado (RED observado por error de
  compilación en `shared/`); T6 redactada por el padre (ADR-043 + índices); T7 verificado por
  el padre sobre el reactor completo. **Sin commits** — el owner commitea (AGENTS.md §9).
- 2026-11-06: el owner amplía el alcance a `sales/` para que `shared/infrastructure/` sea el
  único dueño de `REGIVA` en todo el reactor. T8 implementado por el padre (sólo un fichero
  de producción no trivial: el resto son ediciones mecánicas), con RED observado en el camino
  de lectura. `./mvnw clean test` en verde de nuevo (sales 785 → 792).

## Route

Tarea sustancial (2 hallazgos transversales, 24 ficheros de código + 4 de documentación):
**delegated direct** con un writer acotado para la implementación (T2–T5), porque el trabajo
tocaba más de dos ficheros no triviales y habría inflado el contexto del padre. El padre
conserva la decisión de diseño (el owner), la redacción de la ADR-043, los índices, la
verificación (`clean test` sobre el reactor completo) y el cierre del documento. La ampliación
a `sales/` (T8) la hizo el padre en línea: un solo fichero de producción no trivial (el resto
son ediciones mecánicas de una línea), con el contexto ya cargado.

