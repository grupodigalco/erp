---
id: purchase-uml-alignment
module: docs
title: "Alinear los diagramas y la documentación de docs/design/purchases/ con el código vigente del módulo purchase"
status: in-progress
updated: 2026-11-16
rf: RF-8
---

# purchase-uml-alignment

## Goal

Dejar los cinco diagramas UML y los cuatro documentos Markdown de
`docs/design/purchases/` fieles al código real del módulo `purchase` (ADR-058, ADR-059,
ADR-063, ADR-064), que quedó desfasado por la paridad venta/compra (ADR-063) y por la
neutralidad de los controllers respecto del adaptador ERP (ADR-064).

## Why

Una lámina que nombra clases inexistentes hace que el lector desconfíe de **todas** las
cajas (skill `uml-diagrams` §2, "Fidelity to the code"). El desfase detectado en esta
rama era de tres clases:

1. **Fantasmas**: `reconstruct(...)` en cinco SVG (el bypass de rehidratación es el
   constructor canónico público, ADR-007) y el vocabulario cerrado `PurchaseNoteSyncError`,
   eliminado por ADR-063 §6.2 E2.
2. **Deriva de ADR**: stereotype `erp.adapter=wingest` en los tres controllers
   (ADR-064 los hace agnósticos) y una taxonomía de excepciones dibujada con
   `code`/`httpStatus()` en lugar de `errorCode()`, y con `InvalidValueException` como
   422 cuando sólo es 400.
3. **Nombres**: `headerRepo`/`lineRepo`, `syncUseCase`, `deleteUseCase`,
   `auditUseCase`/`batchUseCase`, `paymentMethodRef`, `toId()`, `of(String)`,
   `twoDigitCode()`, `existsByIdCanAndIdEjealbAndIdNumalb(...)` — todos inexistentes.

## Problem

El desfase no es cosmético: induce a un agente o a una persona a **propagar controllers
vendorizados que el código ya no tiene** y a buscar un `PurchaseNoteSyncError` que no
existe. El Markdown de `docs/design/purchases/` también documenta ese vocabulario
eliminado.

## Scope

**Dentro de alcance**

- Los 5 SVG de `docs/design/purchases/`: `purchase-note-overview.svg`,
  `purchase-note-header.svg`, `purchase-note-lines.svg`,
  `sync-purchase-note-usecase-ports.svg`, `delete-purchase-note-usecase-ports.svg`,
  `audit-purchase-notes-usecase-ports.svg`.
- Los 4 Markdown de `docs/design/purchases/`: `purchase-note-domain-design.md`,
  `purchase-note-postman-payloads.md`, `purchase-note-audit-postman-payloads.md`,
  `purchase-note-aggregate-root-spec.md`.
- La fila del índice de `docs/design/README.md`, si su descripción cambia.
- La eliminación del `@MockitoBean PostalCodeProjectionResolver` muerto de
  `purchase/src/test/java/com/digalco/erp/purchase/application/PurchaseNoteLifecycleIT.java`.

**Fuera de alcance**

- Ningún cambio de código de producción: ni DTO, ni dominio, ni puerto, ni mapper, ni
  entidad JPA, ni configuración.
- Ningún ADR nuevo: las correcciones son deriva documental, no decisiones
  arquitectónicas — ADR-058, ADR-059, ADR-063 y ADR-064 ya gobiernan el comportamiento
  que los diagramas describen mal.
- La verificación geométrica del render (AGENTS.md §10: el owner valida los diagramas).
- **El código postal en el albarán de compra**: descartado. `albfaccp` no tiene columnas
  de dirección (ADR-063) y ADR-066 §1.4 excluye `purchase` explícitamente. El CP del
  proveedor vive en el maestro `proveedo.CODPOS` y lo valida el módulo `provider`
  (RF-5) vía `LocatePostalCodeUseCase`; `purchase` sólo comprueba la **existencia** del
  proveedor.

## Inventario de discrepancias

### A. Errores que inducen a error (prioridad alta)

| # | Artefacto | Diagrama | Código real | Fuente |
|---|---|---|---|---|
| A1 | 5 SVG | `+ reconstruct(...)` | no existe; el bypass es el constructor canónico público | `PurchaseNote.java:51` |
| A2 | 4 SVG | controller `«rest-controller» · erp.adapter=wingest` | controllers agnósticos, sin `@ConditionalOnProperty` | `PurchaseNoteSyncController.java:24`, ADR-064 |
| A3 | `domain-design.md:733` | "los **cuatro** controllers" | hay **3** controllers | `purchase/infrastructure/http/controller/` |
| A4 | `domain-design.md:718`, `postman-payloads.md:204` | `PurchaseNoteSyncError` | clase eliminada por ADR-063 §6.2 E2 | ADR-063 §6.2 E2 |
| A5 | `delete-...svg` | `NotFoundException - code` / `+ httpStatus()` | `errorCode()`, sin `httpStatus()` | `shared/.../exception/NotFoundException.java:11-14` |
| A6 | `delete-...svg` | `ConflictException - code = "already_invoiced"` (default) | `errorCode` es parámetro de ctor | `shared/.../exception/ConflictException.java:7-10` |
| A7 | `delete-...svg` | `PurchaseNoteNotFoundException - id : PurchaseNoteId` / `+ of(...)`; paquete `purchase.domain` | `Integer exercise, Integer number`, ctor `(Integer,Integer)`, sin `of()`; paquete `purchase.application.usecase` | `PurchaseNoteNotFoundException.java:5-24` |
| A8 | `delete-...svg` | `PurchaseNoteAlreadyInvoicedException + of(PurchaseNoteId)` | ctor `(PurchaseNoteId)`, sin `of()` | `PurchaseNoteAlreadyInvoicedException.java:10` |
| A9 | `delete-...svg` | `InvalidValueException → HTTP 422 / 400` | `extends MalformedPayloadException` → sólo 400 | `shared/.../exception/InvalidValueException.java:3` |
| A10 | `sync-...svg` | `Cap de FORPAG (2) → 400 TooLong` | 422 (`extends DomainException`) | `PurchaseNotePaymentMethodTooLongException.java:9` |
| A11 | `header.svg` | `DocumentObservations - value : String «obligatorio»` | `(ObservationText publicObservations, ObservationText internalObservations)` | `DocumentObservations.java:3-4` |
| A12 | `header.svg` | caja de excepciones "HTTP 400" sin `InvalidObservationTextException` | `extends DomainException` → 422 | `InvalidObservationTextException.java:5` |
| A13 | `delete-...svg` | `Exercise + twoDigitCode()` | no existe; normaliza `PurchaseNoteIdentificationMapper.toStoredExercise` | ADR-037 |

### B. Renombrados

| # | Artefacto | Diagrama | Código real | Fuente |
|---|---|---|---|---|
| B1 | 3 SVG | `headerRepo` / `lineRepo` | `headerRepository` / `lineRepository` | `WingestPurchaseNoteGateway.java:46-47` |
| B2 | `sync-...svg` | `syncUseCase` | `syncPurchaseNoteUseCase` | `PurchaseNoteSyncController.java:30` |
| B3 | `delete-...svg` | `deleteUseCase` | `deletePurchaseNoteUseCase` | `PurchaseNoteDeleteController.java:29` |
| B4 | `audit-...svg` | `auditUseCase` / `batchUseCase` | `auditPurchaseNoteUseCase` / `auditPurchaseNoteBatchUseCase` | `PurchaseNoteAuditController.java:33,35` |
| B5 | `audit-...svg` | `paymentMethodRef : PaymentMethodRefGateway` | `paymentMethodReference : ErpPurchasePaymentMethodReferenceGateway` | `PurchaseNoteAuditor.java:19` |
| B6 | `delete-...svg` | `DeletePurchaseNoteCommand` (caja eliminada) | el artefacto `DeletePurchaseNoteCommand` fue **eliminado** en ADR-069; la caja del command se borró del SVG | `docs/architecture/adr/ADR-069-eliminacion-del-command-de-borrado-del-albaran-de-compra.md`, `docs/design/purchases/delete-purchase-note-usecase-ports.svg` |
| B7 | `audit-...svg` | `AuditUnexpectedNoteDto + of(String)` | `unexpectedInErp(String)` | `shared/.../audit/http/AuditUnexpectedNoteDto.java:23` |

### C. Faltantes

| # | Artefacto | Falta | Fuente |
|---|---|---|---|
| C1 | `audit-...svg` | `AuditResultDto + missingInErp(String)` | `shared/.../audit/http/AuditResultDto.java:30` |
| C2 | `header.svg` | `ShippingDetails + freightVatType() : ProductVatType` | `ShippingDetails.java:34-36` |
| C3 | `header.svg` | `InvalidObservationTextException` en la caja de excepciones | `purchase/domain/exception/` |
| C4 | 4 SVG | nombres de bean de `PurchaseNoteConfiguration`, `PurchaseNoteDeleteConfiguration`, `PurchaseNoteAuditConfiguration` | `infrastructure/config/` |
| C5 | `sync-...svg` | rama de `WingestPurchaseNotePaymentDaysValidator` → 422 | `infrastructure/erp/wingest/adapter/` |
| C6 | `sync-...svg` / `audit-...svg` | `PurchaseNote` dibujado con 10 atributos frente a los 14 reales | `PurchaseNote.java:36-49` |

### D. Sobrantes

| # | Artefacto | Sobra | Fuente |
|---|---|---|---|
| D1 | 5 SVG | `reconstruct(...)` | `PurchaseNote.java:51`, `PurchaseNoteLine.java:36` |
| D2 | `audit-...svg` | `- snapshotMapper` y `- columnCodeMap` como campos | `PurchaseNoteAuditSnapshotMapper.java:27,39` (utilidad estática) |
| D3 | `delete-...svg` | `+ existsByIdCanAndIdEjealbAndIdNumalb(...)` en el repo | `WingestPurchaseNoteJpaRepository.java:15` |
| D4 | `overview.svg`, `header.svg`, `lines.svg`, `sync-...svg` | `PurchaseNoteLine` etiquetada `«entity / record»` | `PurchaseNoteLine.java:23` (clase final) |

### Correcto — no tocar

Tablas `albfaccp` / `albfaclp`; identidad `PurchaseNoteId = (Exercise, NoteNumber)`; los
cinco puertos AR con sus firmas exactas; APIs públicas `LocateProviderUseCase` /
`LocatePaymentMethodUseCase` / `LocateProductUseCase`; motor de auditoría compartido y
DTOs canónicos ADR-062; adaptadores de referencia vendor-neutral (ADR-048); las dos
familias tipadas de contadores (ADR-026); la caja de taxonomía canónica del `sync` SVG;
la ausencia deliberada de `CODPOS`/`LocatePostalCodeUseCase` en compra (ADR-063,
ADR-066 §1.4).

## Task list

- [x] **T0 — Auditoría de fidelidad**: contraste de los 9 artefactos contra el código de
      `purchase/`; inventario A–D (este documento).
- [x] **T1 — SVG**: corrección de los 5 diagramas (A1-A13, B1-B7, C1-C6, D1-D4).
- [x] **T2 — Markdown**: corrección de `purchase-note-domain-design.md` (§1.9, §7.3,
      §7.4), `purchase-note-postman-payloads.md` (§1.4) y verificación de
      `purchase-note-audit-postman-payloads.md` y
      `purchase-note-aggregate-root-spec.md` (§1.7, §1.9); índice de
      `docs/design/README.md`.
- [x] **T3 — Limpieza de test muerto**: eliminado el `@MockitoBean
      PostalCodeProjectionResolver` sin uso de `PurchaseNoteLifecycleIT` (y el
      `import` de `MockitoBean` que queda sin uso, más un `import` duplicado de
      `ErpPurchasePaymentMethodReferenceGateway`).
- [x] **T4 — Verificación**: `xmllint --noout` sobre los 6 SVG, re-extracción de
      etiquetas contra el código, `./mvnw -pl purchase test` y `./mvnw -pl purchase
      verify` (Docker activo).

## Correcciones aplicadas

| Artefacto | Antes | Ahora | Fuente de verdad |
|---|---|---|---|
| 5 SVG | `+ reconstruct(...)` | `+ PurchaseNote(...) : bypass (ADR-007)` | `PurchaseNote.java:51`, `PurchaseNoteLine.java:36` |
| 4 SVG | controller `«rest-controller» · erp.adapter=wingest` | `«rest-controller» · @RequestMapping("/api/purchase-notes")` | `PurchaseNoteSyncController.java:24`, ADR-064 |
| 4 SVG | `- headerRepo` / `- lineRepo` | `- headerRepository` / `- lineRepository` | `WingestPurchaseNoteGateway.java:46-47` |
| 3 SVG | `- syncUseCase` / `- deleteUseCase` / `- auditUseCase` | `- syncPurchaseNoteUseCase` / `- deletePurchaseNoteUseCase` / `- auditPurchaseNoteUseCase` | controllers de `purchase` |
| `audit-...svg` | `- paymentMethodRef : PaymentMethodRefGateway` | `- paymentMethodReference : ErpPurchasePaymentMethodReferenceGateway` | `PurchaseNoteAuditor.java:19` |
| `delete-...svg` | `+ toId()` | caja `DeletePurchaseNoteCommand` **eliminada** (ADR-069) | `docs/architecture/adr/ADR-069-eliminacion-del-command-de-borrado-del-albaran-de-compra.md` |
| `delete-...svg` | `+ twoDigitCode() : String` | `// A 2 dígitos sólo en el adaptador (ADR-037)` | `PurchaseNoteIdentificationMapper` |
| `delete-...svg` | `NotFoundException - code` / `+ httpStatus()` | `+ errorCode() : String = "not_found"` | `shared/.../NotFoundException.java:11-14` |
| `delete-...svg` | `ConflictException - code = "already_invoiced"` | `- errorCode : String` / `+ errorCode() : String` | `shared/.../ConflictException.java:7-10` |
| `delete-...svg` | `PurchaseNoteNotFoundException - id : PurchaseNoteId` / `+ of(...)`; paquete `purchase.domain` | `- exercise : Integer` / `- number : Integer`; paquete `purchase.application.usecase` | `PurchaseNoteNotFoundException.java:5-24` |
| `delete-...svg` | `DomainException / InvalidValueException → 422 / 400` | `DomainException → 422` · `InvalidValueException → 400` | `shared/.../InvalidValueException.java:3` |
| `delete-...svg` | `+ existsByIdCanAndIdEjealbAndIdNumalb(...)` | `+ findByIdCanAndIdEjealbAndIdNumalb(can, ejealb, numalb)` | `WingestPurchaseNoteJpaRepository.java:15` |
| `delete-...svg` | `: BillingStatus` / `List[LineEntity]` | `: PurchaseNoteBillingStatus` / `List[PurchaseNoteLineEntity]` | repositorios |
| `sync-...svg` | `Cap de FORPAG (2) → 400 TooLong` | `→ 422 TooLong` + rama de días de pago (422) | `PurchaseNotePaymentMethodTooLongException.java:9` |
| `sync-...svg` | `Result[Projection, ...]` | `Result[PaymentMethodProjection, ...]` | `LocatePaymentMethodUseCase` |
| `header.svg` | `DocumentObservations - value : String` | `- publicObservations` / `- internalObservations : ObservationText` | `DocumentObservations.java:3-4` |
| `header.svg` | "Excepciones de Validación de Cabecera (HTTP 400)" | "(HTTP 400 / 422)" + `InvalidObservationTextException` | `InvalidObservationTextException.java:5` |
| `header.svg` | — (ausente) | `+ freightVatType() : ProductVatType` | `ShippingDetails.java:34-36` |
| `audit-...svg` | `PurchaseNote` con 10 atributos | 14 atributos, en dos columnas | `PurchaseNote.java:36-49` |
| `audit-...svg` | `- snapshotMapper` / `- columnCodeMap` | caja como `«utility» · static` sin campos | `PurchaseNoteAuditSnapshotMapper.java:27,39` |
| `audit-...svg` | `+ of(String) : AuditUnexpectedNoteDto` | `+ unexpectedInErp(String)` | `AuditUnexpectedNoteDto.java:23` |
| `audit-...svg` | — (ausente) | `+ missingInErp(String) : AuditResultDto` | `AuditResultDto.java:30` |
| 4 SVG | `«entity / record» · PurchaseNoteLine` | `«entity»` | `PurchaseNoteLine.java:23` |
| `domain-design.md` | `PurchaseNoteSyncError` como vocabulario cerrado | §7.3 reescrito: los 422 con código propio los producen las tres `MissingReferenceException` | ADR-063 §6.2 E2 |
| `domain-design.md` | "Los cuatro controllers se publican con `@ConditionalOnProperty`" | §7.4 reescrito: tres controllers agnósticos, cableado por inyección obligatoria (ADR-064) | ADR-064 |
| `domain-design.md` | `InvalidObservationTextException` → `InvalidValueException` → **400** | → `DomainException` → **422** | `InvalidObservationTextException.java:5` |
| `postman-payloads.md` | 422 con código propio por `PurchaseNoteSyncError` | por las tres `MissingReferenceException` | ADR-063 §6.2 E2 |
| `postman-payloads.md` | `DomainException` cubierta por 2 excepciones | por 3 (`InvalidObservationTextException` incluida) | `InvalidObservationTextException.java:5` |
| `aggregate-root-spec.md` | `InvalidObservationTextException` → **400** | → **422** | `InvalidObservationTextException.java:5` |
| `docs/design/README.md` | VOs inexistentes (`PurchaseNoteNumber`, `PaymentMethodCode`, `MonetaryAmount`), `Quantity` de escala 6, invariantes "P1..P13" | VOs reales, escala 3, invariantes A1..A7 / L1..L6 | `domain-design.md` §1.8, §5.1, §5.2 |
| `PurchaseNoteLifecycleIT` | `@MockitoBean PostalCodeProjectionResolver` muerto | eliminado (y su `import` + un `import` duplicado) | slice `@DataJpaTest` sin bean de código postal |

## Checks

- `xmllint --noout` sobre los **6** SVG de `docs/design/purchases/`: sin salida.
- `grep -c "foreignObject\|@import\|woff"` sobre los 6 SVG: **0** en los seis
  (skill `uml-diagrams` §4).
- Re-extracción de las etiquetas `<text>` de los 5 SVG (274 identificadores únicos)
  contra `purchase/src/main` + `shared/src/main`: **0 huérfanos**. El único token sin
  soporte es `OrderByIdentificationNumlinAsc`, que es el final real del método
  `findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc`,
  abreviado con la notación `findBy...` que ya usaban las láminas.
- Comprobación negativa de los 24 fantasmas del inventario (A1-A13, B1-B7, D1-D4):
  **0 ocurrencias** de `reconstruct`, `httpStatus`, `of(String)`, `toId`,
  `twoDigitCode`, `columnCodeMap`, `snapshotMapper`, `headerRepo`, `lineRepo`,
  `syncUseCase`, `deleteUseCase`, `auditUseCase`, `batchUseCase`,
  `PaymentMethodRefGateway`, `PurchaseNoteSyncError` y `entity / record`.
  `erp.adapter=wingest` queda **3** veces, y las tres son correctas: los
  adaptadores `WingestPurchaseNoteGateway` (sync y delete) y
  `WingestPurchaseNoteAuditGateway`, que sí conservan la condición de vendor.
- Verificación de los 28 métodos dibujados contra el código: **todos existen**.
- `./mvnw -pl purchase test`: **399 tests, 0 fallos**.
- `./mvnw -pl purchase verify` (Docker activo, Testcontainers ADR-019): **21 tests
  de integración, 0 fallos**. El contexto del slice `@DataJpaTest` sigue arrancando
  tras retirar el `@MockitoBean` muerto.
- **Pendiente del owner**: validación visual del render y de la legibilidad
  (AGENTS.md §10).

## Progress

- 2026-11-16 — Auditoría de fidelidad (T0): inventario A–D cerrado. Sin cambio de
  código de producción.
- 2026-11-16 — Alcance de código postal **descartado** con el owner: `albfaccp` no
  tiene columnas de dirección (ADR-063) y ADR-066 §1.4 excluye `purchase`. El CP del
  proveedor lo valida el módulo `provider` (RF-5).
- 2026-11-16 — T1 a T4 ejecutados: 5 SVG, 4 Markdown, el índice de
  `docs/design/README.md`, la fila de `odd/README.md`, este documento y la limpieza
  del `@MockitoBean` muerto. Sin commit: pendiente de la validación visual del
  owner sobre los SVG.


## Relevant Files

- `docs/design/purchases/` — los 5 SVG y los 4 Markdown corregidos.
- `docs/design/README.md` — índice de diagramas.
- `purchase/src/main/java/com/digalco/erp/purchase/` — la realidad que los diagramas
  describen.
- `purchase/src/test/java/com/digalco/erp/purchase/application/PurchaseNoteLifecycleIT.java` — limpieza del `@MockitoBean` muerto.
