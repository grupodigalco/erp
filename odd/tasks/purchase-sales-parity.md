---
id: purchase-sales-parity
module: purchase
title: "Paridad estructural y de reglas de negocio entre el albarán de compra y el de venta"
status: closed
updated: 2026-11-13
rf: RF-8
---

# Tracking: paridad del albarán de compra con el de venta (`purchase` ↔ `sales`)

> **Context:** `sales/` y `purchase/` sincronizan albaranes del **mismo** ERP externo, para el
> **mismo** consumidor (Datom), con el **mismo** estilo de contrato. Lo que no comparten es el
> modelo: `sales/` tiene 36 Value Objects y 12 invariantes de agregado; `purchase/` tiene 5 y
> 3. Su cabecera mapea 17 de las 148 columnas de `albfaccp` y su línea 16 de las 66 de
> `albfaclp`, frente a las 103 de 187 y 31 de 95 de sus gemelas `albfacca` / `albfacli`. El
> resultado es un albarán de compra que **no puede expresar** el IVA por línea, el desglose en
> cabecera, la retención, el descuento, los números de serie ni la moneda: Datom no puede
> enviarlo sin perder información. Este task cierra ese desequilibrio.
>
> **Reference:** [ADR-063](../../docs/architecture/adr/ADR-063-paridad-estructural-y-de-reglas-de-negocio-albaran-compra-ventas.md)
> (la decisión y sus siete enmiendas: E1 a E6 enmiendan ADR-049 §2.1, ADR-044 §1.5/§2.2,
> ADR-045 §2.5, ADR-054 §2.3, ADR-053 §1.3 y ADR-046 §2.6; E7 registra el cierre de la
> Fase 2B),
> [ADR-007](../../docs/architecture/adr/ADR-007-two-path-vo-construction.md) (doble vía de
> construcción), [ADR-009](../../docs/architecture/adr/ADR-009-politica-truncado-campos-sync-erp.md)
> (*round-trip* vs derivado), [ADR-026](../../docs/architecture/adr/ADR-026-dualidad-contadores-wingest.md)
> (las dos familias de contadores), [ADR-028](../../docs/architecture/adr/ADR-028-unificacion-mapeo-formas-pago-wingest.md)
> (traductor canónico de condiciones de pago),
> [ADR-030](../../docs/architecture/adr/ADR-030-unificacion-codigo-intrastat-catalog-sales.md)
> (un VO consumido por dos módulos vive en `shared/`),
> [ADR-035](../../docs/architecture/adr/ADR-035-respuesta-sincronizacion-albaran-rehidratado.md)
> (la sincronización responde el documento rehidratado),
> [ADR-037](../../docs/architecture/adr/ADR-037-notacion-ejercicio-fiscal-wingest.md) (el
> ejercicio se normaliza a dos dígitos en la infraestructura),
> [ADR-042](../../docs/architecture/adr/ADR-042-decouple-wire-contracts-from-wingest-physical-codes.md)
> (los códigos físicos viven sólo en el traductor),
> [ADR-058](../../docs/architecture/adr/ADR-058-taxonomia-canonica-de-excepciones-y-contrato-http-global.md)
> (taxonomía canónica de excepciones),
> [ADR-061](../../docs/architecture/adr/ADR-061-contrato-fechas-en-formato-espanol-en-el-borde-rest.md)
> (fechas `dd-MM-yyyy` en el borde REST),
> [ADR-062](../../docs/architecture/adr/ADR-062-contrato-http-canonico-de-auditoria-compartido.md)
> (contrato HTTP canónico de auditoría), skills `clean-architecture`, `vo-construction`,
> `swagger-contracts`, `tdd-strict`, `truncation-policy`, `erp-gateway-naming`.
>
> **Out of scope:** el **motor de auditoría** de `shared/application/audit/` — no se toca; el
> **DDL real de Wingest** — no se toca; los endpoints de **auditoría** y de **borrado** — sus
> rutas y su semántica no cambian (el borrado ya usa la identidad `exercise` + `number`);
> los módulos `customer/`, `provider/`, `catalog/`; el contrato de error — sigue siendo
> `ErrorResponse(error, message)`; los **diagramas SVG** de `docs/design/` — el owner los
> valida (skill `uml-diagrams` §5).

---

## Objective

Que el albarán de **compra** siga **exactamente** las mismas reglas de negocio, los mismos
invariantes y la misma estructura que el albarán de **venta**, en sus tres capas —dominio,
contrato HTTP y adaptador Wingest— con **una única diferencia funcional**: en `purchase` las
líneas son **planas** (no hay packs, ni extensiones, ni líneas padre/hija).

## Problem

1. **El dominio de compra no puede expressar el documento que Datom necesita.** No hay serie
   de facturación, ni régimen fiscal, ni exención de IVA, ni tipos impositivos por línea, ni
   desglose en cabecera, ni retención, ni descuento de línea, ni números de serie, ni moneda
   ni tipo de cambio, ni agente comercial, ni referencias, ni observaciones, ni portes.
2. **El dominio de compra contradice al de venta en reglas elementales.** `MonetaryAmount` no
   tiene divisa; `Quantity` rechaza los negativos y usa 6 decimales frente a los 3 de
   `sales` (ADR-054 §2.3); `PaymentMethodCode` es el código `FORPAG` crudo en lugar del nombre
   de la forma de pago; el idioma de errores es `Result` + error sellado (ADR-044 §2.2) frente
   a la taxonomía canónica de excepciones (ADR-058).
3. **El adaptador escribe constantes donde debería escribir el documento.** `SERFAC = 1`,
   `TANDTO = 0`, `TIPIVAART = ''`, `CANPED = CANSER = cantidad`, `IMPBAS1`/`IMPIVA1` = los
   totales planos, y no se mapean ni la retención, ni los tramos de IVA, ni el grupo `*DIV`,
   ni `SERIE`.
4. **La duplicación es real y va a crecer.** `NoteNumber`/`PurchaseNoteNumber`,
   `Quantity`, `LineNumber`, `BillingSeries` y el traductor de `SERFAC` son conocimiento que
   dos módulos van a tener.
5. **La auditoría de compra audita menos que la de venta**, porque audita el conjunto de
   columnas que el módulo mapeaba cuando se escribió ADR-045 §2.5.

## Scope

**Dentro:**

- `purchase/`: dominio (`domain/model/`, `domain/model/vo/`, `domain/exception/`), aplicación
  (`application/dto/`, `application/mapper/`, `application/usecase/`, `application/error/`),
  HTTP (`infrastructure/http/`) y adaptador Wingest (`infrastructure/erp/wingest/`).
- `shared/`: extracción de `BillingSeries`, `LineNumber`, `Quantity`, `NoteNumber`,
  `LineDescription`, del `BillingSeriesColumnTranslator` y de la correspondencia categoría de
  IVA → tramo; los dos módulos los consumen.
- `sales/`: el ajuste mecánico que exige la extracción a `shared/` (los VOs y el traductor
  cambian de hogar; **el comportamiento no cambia**).
- Documentación: `AGENTS.md` §7, `docs/architecture/adr/`, `odd/README.md`.

**Fuera:**

- El motor de auditoría de `shared/application/audit/` (ADR-045, ADR-062).
- El DDL real de Wingest y los `*IT` que lo fijan.
- Los endpoints de auditoría y de borrado (rutas y semántica).
- Los diagramas SVG de `docs/design/`.
- La **semántica** de `NUMVEN` / `PRIVEN` / `ENTVEN` en `albfaccp`, pendiente de confirmación del
  owner sobre el ERP real (ADR-063 §5.3): el **mapeo** de esas tres columnas está escrito y
  verificado (ADR-063 §5.2), pero el contrato de **petición** sigue **sin** exponer
  `numberOfPayments` y la rehidratación trata el cero como "no informado".

## Task checklist (TDD mode: test first, red → green → refactor)

- [x] **TASK-01**: Fijar la **identidad** de compra (`exercise` + `number`, un único accessor
  `id()`, `equals`/`hashCode` sobre la identidad, invariante de "al menos una línea") y
  confirmar que el **canal `CAN = 'B'`** sólo existe en el adaptador y no aparece en el
  dominio ni en el contrato JSON. Verificar: `./mvnw -pl purchase test`
- [x] **TASK-02**: Extraer a `shared/` los VOs compartidos (`BillingSeries`, `LineNumber`,
  `Quantity`, `NoteNumber`, `LineDescription`) y el `BillingSeriesColumnTranslator`, y
  **retirar** de `purchase` sus duplicados (`MonetaryAmount`, `PaymentMethodCode`,
  `PurchaseNoteNumber`, `Quantity`). Verificar: `./mvnw -pl shared,sales,purchase test`
- [x] **TASK-03**: Incorporar la **serie de facturación** al dominio de compra: atributo
  obligatorio, vocabulario `MAIN` / `RECTIFYING` / `REVERSE_CHARGE`, persistido en `SERFAC`,
  **fuera** de la clave primaria y de la identidad. Verificar:
  `./mvnw -pl purchase test`
- [x] **TASK-04**: Incorporar el **modelo fiscal** de compra con las mismas invariantes que
  `sales`: `TaxConfiguration` (régimen, exención, tipos del documento, retención),
  `LineTaxInfo` por línea, `DocumentTotals` con desglose por categoría de IVA, coherencia
  `total = base + cuota − retención` y coherencia entre el desglose de cabecera y las bases de
  línea. Verificar: `./mvnw -pl purchase test`
- [x] **TASK-05**: Incorporar el **descuento de línea** (`NONE` / `PERCENTAGE_CASCADE` /
  `FIXED_AMOUNT`) con la misma aritmética que `sales` y extender la invariante del signo de
  la cantidad a la serie `RECTIFYING`. Verificar: `./mvnw -pl purchase test`
- [x] **TASK-06**: Sustituir el contrato HTTP de compra por el **mismo JSON que `sales`**:
  `PurchaseNoteDto` con `exercise`, `series`, `number`, `dates`, `references`, `provider`,
  `commercialAgent`, `paymentMethod`, `billingType`, `taxConfiguration`, `totals`,
  `shippingDetails`, `observations`, `currency` y `lines` (con `lineNumber`, `sku`,
  `description`, `weight`, `quantity`, `warranty`, `pricing`, `taxInfo`, `serialNumbers`,
  `batches`, **sin** `hierarchy`), y las divergencias declaradas en ADR-063 §3.3.
  Verificar: `./mvnw -pl purchase test`
- [x] **TASK-07**: Migrar el **idioma de errores** de compra a la taxonomía canónica de
  excepciones (ADR-063 §6 E2) y hacer que la sincronización **responda el albarán rehidratado**
  (ADR-035), como `sales`. Verificar: `./mvnw -pl purchase test`
- [x] **TASK-08**: Ampliar el **adaptador Wingest**: tramos de IVA (`IMPBAS1..5`,
  `IMPIVA1..5`, `TPCIVA1..5`), retención (`TANIRPF`, `IMPBASIRPF`, `IMPIRPF`), `SERFAC`,
  `TANDTO`, `TIPIVAART`, `TIPIVA`, `IVAINC`, grupo `*DIV`, `ULTVAL`, `TRACKING`, `PESO`,
  `VOL`, `CODREP`, `SUPED`, `OBSPED`, `CODTRA`, `TIPPOR`, `IMPPOR`. Verificar:
  `./mvnw -pl purchase verify`
- [x] **TASK-09**: Persistir los **números de serie** de línea en `SERIE` con el mismo formato
  que `sales` (separados por `,`, rehidratación tolerante con `;`), y documentar que los
  **lotes** siguen siendo sólo de dominio, igual que en `sales`. Verificar:
  `./mvnw -pl purchase verify`
- [x] **TASK-10**: Ampliar el **conjunto de columnas comparables** de la auditoría de compra
  (ADR-063 §6 E3) y actualizar `AGENTS.md` §7, `odd/README.md` y los diagramas **de texto** de
  `docs/design/`. Verificar: `./mvnw -pl purchase verify`

## Acceptance criteria

- [x] El dominio de compra tiene **la misma forma** que el de venta salvo la jerarquía de
      líneas, y las **mismas invariantes** (verificadas por tests de dominio).
- [x] El contrato JSON de `POST /api/purchase-notes/sync` tiene **la misma forma** que el de
      `sales`, con las divergencias de ADR-063 §3.3 **declaradas**.
- [x] El adaptador escribe la **serie**, los **tramos de IVA**, la **retención**, el
      **descuento**, la **categoría de IVA** de la línea y los **números de serie**.
- [x] `CAN` **no** aparece en el dominio, en el contrato JSON ni en la auditoría de compra.
- [x] Los VOs compartidos por los dos módulos **viven una vez** en `shared/`.
- [x] Ningún campo *round-trip* se pierde en silencio: cada pérdida es una declaración.
- [x] `./mvnw verify` en verde, con los `*IT` contra SQL Server real.

## Applicable checks (per AGENTS.md §9)

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"

./mvnw -pl shared test
./mvnw -pl sales test
./mvnw -pl purchase test
./mvnw -pl purchase verify   # incluye los *IT contra SQL Server (requiere Docker)
./mvnw verify
```

## Constraints

**DO NOT**

- Modificar el DDL real de Wingest (`purchase/src/test/resources/ddl/`, `sales/src/test/resources/ddl/`).
- Introducir `channel` / `CAN` en el dominio de compra o en su contrato JSON.
- Introducir jerarquía de líneas (packs, extensiones, padre/hija) en compra.
- Mover la serie (`SERFAC`) dentro de la identidad o de la clave primaria.
- Publicar el código físico de la serie (`1`/`2`/`3`) fuera del traductor de `shared/`.
- Introducir `@Autowired`, Lombok, o una referencia a framework en `domain/` (ADR-002 §5.4).
- Crear un puerto en `application/ports/` sin antes definirlo (clean-architecture §3).
- Copiar un VOs de `sales/` en `purchase/` en lugar de extraerlo a `shared/`.
- Silenciar una pérdida de persistencia: cada campo que no se persiste se declara.

**DO**

- Seguir la doble vía de construcción de ADR-007 en todo VO nuevo.
- Mantener la demarcación transaccional en el **adaptador** (ADR-057).
- Usar el `GlobalExceptionHandler` de `shared/` para el mapeo de errores (ADR-058).
- Cargar los skills `clean-architecture`, `vo-construction`, `swagger-contracts`, `tdd-strict` y
  `truncation-policy` antes de escribir código.
- Anotar cada endpoint y DTO nuevo o modificado con Swagger (AGENTS.md §4).

## Progress

- **2026-11-13 — Fase 1 (análisis y arquitectura).** Creado el documento tras la fase de
  análisis y arquitectura de ADR-063: inspección paquete a paquete de `sales/` y `purchase/`,
  inventario de las columnas físicas de `albfaccp` / `albfaclp` contra el DDL real, y revisión
  de los Value Objects de `shared/`. **Ninguna implementación**: la ADR es el primer entregable
  y el código Java sigue intacto.
- **2026-11-13 — Fase 2A (dominio, contrato HTTP y aplicación).** Cerradas TASK-01 a TASK-07:
  identidad tipada `PurchaseNoteId` con un único accessor `id()` y el canal `CAN` confinado al
  adaptador; VOs compartidos extraídos a `shared/` (`BillingSeries`, `LineNumber`, `Quantity`,
  `NoteNumber`, `LineDescription` y `BillingSeriesColumnTranslator`) y duplicados locales de
  `purchase` retirados (`MonetaryAmount`, `PaymentMethodCode`, `PurchaseNoteNumber`,
  `Quantity`); serie de facturación obligatoria y persistida en `SERFAC`; modelo fiscal completo
  (régimen, exención, tipos del documento, retención, desglose por tramos) con las mismas
  invariantes de totales que `sales`; descuento de línea `NONE` / `PERCENTAGE_CASCADE` /
  `FIXED_AMOUNT`; contrato JSON de compra alineado con el de `sales`; y migración del idioma de
  errores a la taxonomía canónica de `shared/domain/exception/` (ADR-058), con la sincronización
  respondiendo el albarán **rehidratado** (ADR-035).
- **2026-11-13 — Fase 2B (adaptador Wingest y auditoría).** Cerradas TASK-08 y TASK-09: tramos
  de IVA, retención, serie, categoría de IVA de línea, números de serie en `SERIE`, portes,
  agente comercial en `CODREP`, grupo `*DIV` y tipo de cambio; ampliación del conjunto de
  columnas comparables de la auditoría. La fase cerró con **tres ajustes** sobre la fotografía de
  la ADR, ya recogidos en §6.7 E7 de ADR-063: (1) `FECPED` lleva la **fecha de pedido** y la
  fecha de entrega **no tiene columna**; (2) `NUMVEN` / `PRIVEN` / `ENTVEN` se escriben **desde
  el VO `PaymentMethod`** (`numberOfPayments` / `intervalDays` / intervalo de entrada), con la
  correspondencia `NUMVEN`↔`NUMPAG`, `PRIVEN`↔`PRIPAG`, `ENTVEN`↔`ENTPAG`; (3) los **límites
  físicos declarados** de `albfaccp` / `albfaclp`: `TIPFAC` no existe (la periodicidad de
  facturación vive en el dominio, viaja en el contrato y se audita, pero no se persiste), la
  fecha de entrega de cabecera no tiene columna, la garantía de línea no tiene columna en
  `albfaclp` y las columnas de lote (`DESLOT` / `CODLOT`) no se mapean.
- **2026-11-13 — Fase 3 (scripts, documentación de diseño y cierre).** Cerrada TASK-10:
  ampliación del conjunto de columnas auditadas (ADR-063 §6.3 E3), catálogos de payloads y
  scripts de prueba en vivo (`scripts/purchase-audit/`, `scripts/seed-and-test-purchase-audit.sh`),
  documentación de diseño y diagramas SVG de `docs/design/purchases/`, y cierre de la
  documentación de arquitectura (ADR-063 con su enmienda E7, enmienda de ADR-044 §6 E1,
  `AGENTS.md` §7 y este documento).

## Verification evidence

- `./mvnw verify` en **verde en todo el reactor**: **3686 tests** en verde.
- **21 tests de integración** (`*IT`) en verde contra **SQL Server real** (Testcontainers,
  ADR-019 y ADR-020: un contenedor para el reactor, una base de datos por módulo).
- Fases **2A** (dominio, contrato HTTP, aplicación) y **2B** (adaptador Wingest, auditoría)
  cerradas; la 2B cerró con los ajustes de `FECPED`, `NUMVEN` / `PRIVEN` / `ENTVEN` y los
  límites físicos declarados de `albfaccp` / `albfaclp` (ADR-063 §6.7 E7).
- Fase **3**: scripts de prueba en vivo, documentación de diseño, catálogos de payloads y
  diagramas SVG.

## Suggested work-unit commit messages (el usuario ejecuta)

```text
refactor(shared): extract BillingSeries, LineNumber, Quantity, NoteNumber and LineDescription to shared
refactor(sales): consume the shared value objects extracted by ADR-063
feat(purchase): add billing series to the purchase note aggregate
feat(purchase): add the tax model and the totals invariants of sales to the purchase note
feat(purchase): add the line discount model of sales to the purchase note
feat(purchase): align the sync HTTP contract with the sales note contract
refactor(purchase): migrate to the canonical exception taxonomy and rehydrate the sync response
feat(purchase): map the VAT brackets, the withholding, the discount and the serial numbers in Wingest
feat(purchase): widen the comparable column set of the purchase note audit
docs(adr): record ADR-063 and its amendments to ADR-044, ADR-045, ADR-046, ADR-049, ADR-053 and ADR-054
docs(adr): close the Phase 2B of ADR-063 (E7) and amend ADR-044 with the canonical exception taxonomy
```

## Next step

Cerrado. No queda ninguna tarea abierta en este documento.

El siguiente paso es del **owner**, y no es de implementación:

1. **Validar el contrato publicado con Datom**: el JSON de la sincronización de compra cambia
   (serie, modelo fiscal, retención, descuentos, moneda, respuesta rehidratada) y necesita
   migración del cliente (ADR-063 §2.6, §7.2).
2. **Confirmar la semántica de `NUMVEN` / `PRIVEN` / `ENTVEN` en el ERP real** (ADR-063 §5.3):
   el mapeo ya está escrito; lo que queda por confirmar es que Wingest lea esas tres columnas
   de `albfaccp` igual que lee `NUMPAG` / `PRIPAG` / `ENTPAG` en `albfacca`. Si la semántica
   difiriese, se corregiría el **traductor**, nunca el dominio.
3. **Verificar sobre datos reales** que `albfaccp` consume `SERFAC`, `TIPIVA`, `TANDTO`,
   `TIPIVAART` y `SERIE` igual que `albfacca` y `albfacli` (ADR-063 §5.3 y §7.3).

## Relevant files

**Decisión y seguimiento**

- `docs/architecture/adr/ADR-063-paridad-estructural-y-de-reglas-de-negocio-albaran-compra-ventas.md`
  — la decisión de paridad y sus siete enmiendas (§6 E1 a §6 E7).
- `docs/architecture/adr/ADR-044-eliminacion-albaran-compra-wingest.md` — §6 E1: la
  enmienda que aplica a `purchase` la taxonomía canónica de excepciones.
- `AGENTS.md` §7 — la entrada del índice de ADRs.
- `odd/README.md` — la entrada de la feature en el índice ODD.

**Implementación (Fases 2A y 2B)**

- `purchase/src/main/java/com/digalco/erp/purchase/domain/model/` — el dominio de la paridad:
  `PurchaseNote`, `PurchaseNoteLine`, `PurchaseNoteId` y los VOs extraídos.
- `purchase/src/main/java/com/digalco/erp/purchase/application/` — comandos, DTOs, mappers,
  puertos y casos de uso (idioma canónico de excepciones).
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http/` — el contrato REST
  alineado con el de `sales`.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/entity/` — las
  entidades JPA contra `albfaccp` / `albfaclp`.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/mapper/` — los
  mappers del adaptador: `dates/`, `commercial/`, `snapshot/` y el resto.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/mapper/dates/PurchaseNoteDatesMapper.java`
  — `FECPED` ↦ fecha de pedido, `FECALB` ↦ fecha de emisión, fecha de entrega ausente.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/mapper/commercial/PurchaseNoteCommercialConditionsMapper.java`
  — `NUMVEN` / `PRIVEN` / `ENTVEN` / `DIAPAG1` / `DIAPAG2` / `CODREP`.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/mapper/snapshot/PurchaseNoteAuditSnapshotMapper.java`
  — el conjunto real de columnas auditadas.
- `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/` — el hogar de los VOs
  compartidos (`billing/`, `line/`, `quantity/`, `fiscal/`, `payment/`).
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/paymentmethods/mapper/PaymentConditionsColumnTranslator.java`
  — el traductor canónico de las condiciones de pago (ADR-028).
- `sales/src/main/java/com/digalco/erp/sales/note/` — la referencia de paridad.

**Documentación de diseño, catálogos y scripts (Fase 3)**

- `docs/design/purchases/purchase-note-domain-design.md` y
  `docs/design/purchases/purchase-note-aggregate-root-spec.md` — el diseño del dominio.
- `docs/design/purchases/purchase-note-postman-payloads.md` y
  `docs/design/purchases/purchase-note-audit-postman-payloads.md` — los catálogos de payloads
  verificados en vivo.
- `docs/design/purchases/purchase-note-overview.svg`, `purchase-note-header.svg`,
  `purchase-note-lines.svg`, `sync-purchase-note-usecase-ports.svg`,
  `audit-purchase-notes-usecase-ports.svg`, `delete-purchase-note-usecase-ports.svg` — los
  diagramas SVG (los valida el owner, skill `uml-diagrams` §5).
- `scripts/seed-and-test-purchase-audit.sh` — el script de prueba en vivo de la auditoría.
- `scripts/purchase-audit/build-payloads.py`, `scripts/purchase-audit/render-report.py` y
  `scripts/purchase-audit/payloads/` — el generador de payloads y el renderizador del informe.
