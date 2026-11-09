---
id: purchase-sync-infrastructure-jpa
module: purchase
title: "Infraestructura JPA (Wingest) del albarán de compra: albfaccp/albfaclp, code canónico del proveedor y gateway (RF-8)"
status: closed
updated: 2026-11-07
rf: RF-8
---

# Tracking: infraestructura JPA del albarán de compra (RF-8)

> **Scope:** `purchase/src/main/java/com/digalco/erp/purchase/domain/`, `purchase/src/main/java/com/digalco/erp/purchase/application/`, `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/`
> **Reference style:** `sales/.../sales/note/infrastructure/erp/wingest/` (entidades por grupos `@Embedded`, contrato DDL, gateway con reconciliación de líneas)
> **Physical schema:** `test-support/src/main/resources/seed/schema-purchase.sql` (`albfaccp`, `albfaclp`)
> **Out of scope:** contrato HTTP + Swagger, cableado en `app/`, ADR propio del módulo, `albfaclp` sin columna `COMENTAR` (ADR-034 sin soporte físico en compra).

## Objective

Cerrar la brecha entre la capa de aplicación de RF-8 (ya implementada) y Wingest:

1. Sustituir el VO local `ProviderCode` (un `String`) por el VO canónico `shared` `Code(int)`,
   que es la forma que `CODPRO numeric(7,0)` exige y la que usan `customer` y `provider`.
2. Mapear la cabecera `albfaccp` y las líneas `albfaclp` como entidades JPA verificadas contra
   el DDL físico.
3. Implementar `WingestPurchaseNoteGateway` con el guard de facturación (`NUMFAC > 0`), el
   contador `IDCOMPRA` y la reserva de bloque `IDLINEA`.

## Problem

- `purchase.domain.model.vo.ProviderCode` es un `record ProviderCode(String value)`. La columna
  física `albfaccp.CODPRO` es `numeric(7,0)` con FK a `proveedo(CODPRO)`. No existe ninguna
  conversión texto→numérico en el repo, y `customer`/`provider` ya usan el `Code(int)` de `shared`.
  El VO actual no tiene ningún precedente físico que lo respalde.
- El módulo `purchase` no tiene capa de infraestructura: no hay entidad, ni repositorio, ni
  gateway, ni mappers. El caso de uso `SyncPurchaseNoteUseCase` ya llama a
  `ErpPurchaseNoteGateway.isAlreadyInvoiced(...)` y `.save(...)`, pero no hay implementación.
- El DDL físico de compra no está verificado por ningún test: `test-support` ya trae el
  verificador (`DdlTable` + `ColumnContract`), y `sales` lo usa contra
  `sales/src/test/resources/ddl/{albfacca,albfacli}.sql`. Compra debe tener el suyo.

## Why

- Un `String` en `CODPRO numeric(7,0)` no compila en el mapeo JPA y, en producción, dejaría la
  cabecera con el `DEFAULT 0` del DDL, que viola la FK a `proveedo`. El error sale en runtime, no
  en compilación: exactamente el tipo de defecto que el contrato DDL previene.
- El guard de facturación es la barrera que evita sincronizar un albarán ya facturado (409). En
  Wingest la señal es `NUMFAC > 0` **y nada más** (ADR-025). `FACTURAT` existe físicamente en
  `albfaccp` pero es una bandera redundante que mantiene Wingest y que el puente nunca escribe:
  mapearla o consultarla sería un error de criterio.
- `IDCOMPRA` e `IDLINEA` son identificadores técnicos de Wingest: los asigna el puente con un
  `+1`/`+N` atómico (ADR-026). `NUMALBPRO` es un contador de dominio: sólo se avanza.

## Design decisions

| Decisión | Motivo |
|---|---|
| `ProviderCode` local eliminado; se usa `shared.domain.valueobjects.identity.Code(int)` | `CODPRO numeric(7,0)`; `customer` y `provider` ya usan `Code(int)`; DRY (ADR-007: la invariante la posee la VO) |
| `SyncPurchaseNoteCommand.providerCode` pasa de `String` a `int` | El DTO es carrier de primitivos y la VO se construye en el caso de uso, igual que `sales` (el código de cliente viaja como `Integer` y se convierte con `Code.create`) |
| `PurchaseNoteSyncError.ProviderNotFound` y `ErpProviderReferenceGateway.existsProvider` llevan `Code` | El dato del error identifica el fallo con la misma VO del dominio |
| Guard de facturación = `albfaccp.NUMFAC > 0`, leído de la **cabecera** | ADR-025: "un albarán está facturado si y sólo si `NUMFAC > 0`". `EJEFAC` se proyecta pero no decide; `IDCOMPRA` nunca es señal |
| `FACTURAT` **no** se mapea ni se consulta | Existe en el DDL pero es una bandera que mantiene Wingest y que el puente nunca escribe; ADR-025 ya rechazó mapearla. El resto de columnas `NOT NULL` con `DEFAULT` las rellena el servidor |
| `SERFAC` = `1` (serie principal) por defecto | La cabecera de compra no tiene todavía una VO de serie; `1` es el valor de la serie principal en Wingest (`BillingSeriesColumnTranslator.MAIN`) y cumple la FK `(CAN,EJEALB,SERFAC)` |
| `idcompra` se asigna con `counterService.nextPurchaseId(user)` | `IDCOMPRA` es identificador técnico de Wingest → familia `next*` (`+1` atómico), nunca `advance*` (ADR-026) |
| `NUMALBPRO` se avanza con `counterService.advancePurchaseNote(eje, num, user)` | Contador de dominio propiedad de Datom: sólo se avanza si es mayor (ADR-026) |
| `IDLINEA` se reserva en bloque con `counterService.nextLineIds(user, count)` | ADR-029: un único `UPDATE` con `+N` para todas las líneas nuevas del albarán |
| `PurchaseNoteId` es `(Exercise, PurchaseNoteNumber)`: el guard consulta el canal por defecto `"B"` | `PurchaseNoteId` no lleva canal y Wingest sólo tiene el canal comercial para albaranes de compra; el canal por defecto ya está fijado en `SyncPurchaseNoteCommand.DEFAULT_CHANNEL` |
| El canal lo escribe la **regla** (`PurchaseNoteDefaults.CHANNEL`), no el valor del dominio | La escritura y la búsqueda deben coincidir, y el canal forma parte de la FK `(CAN,EJEALB,SERFAC) → serfac(CAN,EJE,CODSER)`: un canal libre rompería la FK. `sales` hace lo mismo (`SalesNoteDefaults.CHANNEL`) |
| Las líneas se reconcilian por `NUMLIN` (superviviente conserva `IDRECNO` e `IDLINEA`) | ADR-029, replicado de `sales` |
| `albfaclp` no tiene columna `COMENTAR` | La jerarquía de packs/extensiones (ADR-034) no tiene soporte físico en la línea de compra; las líneas de compra son planas |
| `TIPIVAART`, `CODALM`, `NUMPED`, `CODREP`, `regiva` no se mapean | El dominio de compra no transporta esos datos; se dejan al `DEFAULT` del servidor |

## Physical schema (verified against `schema-purchase.sql`)

### `albfaccp` — PK `(CAN, EJEALB, NUMALB)`; `IDRECNO int IDENTITY` **fuera** de la PK

| Columna | Tipo físico | Java mapeada | Origen |
|---|---|---|---|
| `CAN` | `char(2)` | `String` | canal del albarán (`"B"`) |
| `EJEALB` | `numeric(2,0)` | `Integer` | `toStoredExercise(exercise)` (ADR-037) |
| `NUMALB` | `numeric(7,0)` | `Integer` | número del albarán |
| `CODPRO` | `numeric(7,0)` | `Integer` | `providerCode().value()` — FK `proveedo` |
| `SERFAC` | `numeric(2,0)` | `Integer` | `1` (serie principal) — FK `serfac` |
| `EJEFAC` | `numeric(2,0)` | `Integer` | `0` (no facturado) |
| `NUMFAC` | `numeric(7,0)` | `Integer` | `0` (no facturado) — **señal del guard** |
| `idcompra` | `numeric(18,0)` | `Long` | `nextPurchaseId()` |
| `CODUSU` | `char(4)` | `String` | constante de usuario |
| `COMUNICA` | `char(1)` | `String` | constante `"0"` |
| `SEMANA` | `numeric(2,0)` | `Integer` | `0` |
| `FECALB` | `datetime` | `LocalDateTime` | `issueDate()` a inicio del día |
| `FECPED` | `datetime` | `LocalDateTime` | `issueDate()` a inicio del día |
| `FORPAG` | `char(2)` | `String` | `paymentMethodCode().value()` |
| `TOTFAC` | `numeric(19,6)` | `BigDecimal` | `totalAmount()` |
| `IMPBAS1` | `numeric(19,6)` | `BigDecimal` | `taxableBase()` |
| `IMPIVA1` | `numeric(19,6)` | `BigDecimal` | `vatAmount()` |

### `albfaclp` — PK `(IDRECNO int IDENTITY)`; FK `(CAN,EJEALB,NUMALB)` → cabecera `ON DELETE CASCADE`

| Columna | Tipo físico | Java mapeada | Origen |
|---|---|---|---|
| `IDRECNO` | `int IDENTITY` | `Integer` | `@Id @GeneratedValue(IDENTITY)` |
| `CAN` | `char(2)` | `String` | canal |
| `EJEALB` | `numeric(2,0)` | `Integer` | `toStoredExercise(exercise)` |
| `NUMALB` | `numeric(7,0)` | `Integer` | número del albarán |
| `NUMLIN` | `int` | `Integer` | `lineNumber()` — clave de reconciliación |
| `IDLINEA` | `int` | `Integer` | bloque reservado por `nextLineIds()` |
| `CODART` | `char(20)` | `String` | `productCode()` — FK `articulo` |
| `DESMOD` | `varchar(100)` | `String` | `description()` (truncado a 100) |
| `CANPED` | `numeric(19,6)` | `BigDecimal` | `quantity()` |
| `CANSER` | `numeric(19,6)` | `BigDecimal` | `quantity()` |
| `CODALM` | `char(5)` | `String` | `""` (el dominio no transporta almacén) |
| `PRE` | `numeric(19,6)` | `BigDecimal` | `unitPrice()` |
| `PRECOS` | `numeric(19,6)` | `BigDecimal` | `unitPrice()` |
| `TANDTO` | `numeric(6,2)` | `BigDecimal` | `0` (sin descuento en el dominio) |
| `SUBTOT` | `numeric(19,6)` | `BigDecimal` | `taxableAmount()` |
| `TIPIVAART` | `char(1)` | `String` | `""` (el dominio no transporta tipo de IVA) |

## Scope (allowed edit surfaces)

- `purchase/src/main/java/com/digalco/erp/purchase/domain/model/PurchaseNote.java`
- `purchase/src/main/java/com/digalco/erp/purchase/domain/model/vo/ProviderCode.java` (borrar)
- `purchase/src/main/java/com/digalco/erp/purchase/application/dto/SyncPurchaseNoteCommand.java`
- `purchase/src/main/java/com/digalco/erp/purchase/application/error/PurchaseNoteSyncError.java`
- `purchase/src/main/java/com/digalco/erp/purchase/application/ports/ErpProviderReferenceGateway.java`
- `purchase/src/main/java/com/digalco/erp/purchase/application/usecase/SyncPurchaseNoteUseCase.java`
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/` (nuevo)
- `purchase/src/test/java/com/digalco/erp/purchase/` (ajustes y nuevos tests)
- `purchase/src/test/resources/ddl/` (nuevo)
- `purchase/pom.xml` (dependencias de infraestructura)

## Tasks

### T1 — Dominio: `ProviderCode` → `Code(int)` canónico

- [x] `ProviderCode` local eliminado.
- [x] `PurchaseNote` usa `Code` en el campo `providerCode`.
- [x] `SyncPurchaseNoteCommand.providerCode` es `int`.
- [x] `PurchaseNoteSyncError.ProviderNotFound(Code providerCode)`.
- [x] `ErpProviderReferenceGateway.existsProvider(Code providerCode)`.
- [x] `SyncPurchaseNoteUseCase` construye `Code.create(command.providerCode())`.
- [x] Tests afectados en verde (`PurchaseNoteTest`, `SyncPurchaseNoteUseCaseTest`).

### T2 — Entidades JPA + contrato DDL

- [x] `purchase/src/test/resources/ddl/albfaccp.sql` y `albfaclp.sql` (bloques `CREATE TABLE` del seed, con la cabecera comentada del estilo de `sales`).
- [x] `PurchaseNoteEntity` (`@EmbeddedId` + grupos `@Embedded`), `PurchaseNoteEntityId`, y los grupos por familia de columnas.
- [x] `PurchaseNoteLineEntity` (`@Id @GeneratedValue(IDENTITY)` sobre `IDRECNO` + grupos `@Embedded`).
- [x] `PurchaseNoteHeaderColumnContractTest` y `PurchaseNoteLineColumnContractTest` contra el DDL real.

### T3 — Mappers, repositorios y gateway

- [x] `PurchaseNoteDefaults`, `PurchaseNoteIdentificationMapper` (con `toStoredExercise`, ADR-037), `PurchaseNoteLineIdentificationMapper`, `PurchaseNoteLineItemMapper`, `PurchaseNoteLinePricingMapper`.
- [x] `PurchaseNoteEntityMapper`, `PurchaseNoteLineEntityMapper`.
- [x] `WingestPurchaseNoteJpaRepository` (con la proyección JPQL del estado de facturación), `WingestPurchaseNoteLineJpaRepository`, `PurchaseNoteBillingStatus`.
- [x] `WingestPurchaseNoteGateway implements ErpPurchaseNoteGateway` con guard `NUMFAC > 0`, `nextPurchaseId()`, `advancePurchaseNote()`, `nextLineIds()` y reconciliación por `NUMLIN`.
- [x] Test del gateway en verde (17 unitarios con dobles + 7 de slice `@DataJpaTest` sobre H2).

## Verification

- `./mvnw clean test -pl purchase` → `Tests run: 71, Failures: 0, Errors: 0, Skipped: 0` + `BUILD SUCCESS`.
- Reactor completo `./mvnw test` → 9 módulos `SUCCESS`, `BUILD SUCCESS`.
- Test TDD por tarea: RED observado antes de la implementación, GREEN después.

## Progress log

- 2026-11-07 — Feature document creado.
- 2026-11-07 — T1 cerrada. `ProviderCode` eliminado; `Code(int)` de `shared` propagado al dominio, al DTO, al error sellado y al puerto. RED observado: `Result.Ok` en vez de `Result.Error` con un código de proveedor no positivo. GREEN: 38 tests.
- 2026-11-07 — T2 cerrada. Ficheros DDL copiados **literalmente** del seed (verificado por comparación byte a byte). RED observado: `cannot find symbol` en los dos contract tests. GREEN: 9 contract tests. Mutación de prueba (`TOTFAC` a `precision=12, scale=3`) → violación detectada y restaurada: el contrato tiene dientes.
- 2026-11-07 — T3 cerrada. Mappers, repositorios, gateway y sus tests. RED observado: `cannot find symbol` en gateway, repositorios y excepción. GREEN: 71 tests.
- 2026-11-07 — Revisión del padre sobre el trabajo delegado: dos correcciones aplicadas. (1) Los importes de la línea se escriben con la escala de la columna (`numeric(19,6)` → 6 decimales), como hace `sales`; el mapper delegaba la escala del dominio (2). El canal lo escribe la regla `PurchaseNoteDefaults.CHANNEL` y no el valor del dominio: la escritura y la búsqueda deben coincidir y el canal forma parte de la FK a `serfac`.

## Deviations registradas

- `PurchaseNoteLineIdentificationMapper` / `PurchaseNoteIdentificationMapper` no aplican `@Convert(TrimmedStringConverter)` sobre `CAN`: la especificación de JPA lo prohíbe en un `@EmbeddedId` y `sales` hace lo mismo.
- `PurchaseNoteEntityMapper.toDomain` y los lectores `toDomain*` quedan dormidos: el puerto `ErpPurchaseNoteGateway.save` devuelve `void`, así que no hay read-back. Son la base del rehidratado cuando el contrato HTTP (RF-8) devuelva el albarán persistido (ADR-035).

## Next step

Contrato HTTP + Swagger del endpoint de sincronización y cableado en `app/` (fuera de este documento), más el ADR propio del módulo `purchase` (facturación, `IDCOMPRA`, reserva `IDLINEA`, `CODPRO`, `SERFAC`).

