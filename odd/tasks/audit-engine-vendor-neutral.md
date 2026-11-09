---
id: audit-engine-vendor-neutral
module: transversal
title: "Motor de auditoría vendor-neutral: claves semánticas AuditColumnKey en lugar de columnas físicas"
status: closed
updated: 2026-11-09
rf: RF-7d, RF-8d
---

# audit-engine-vendor-neutral

## Goal

Hacer que el motor de auditoría compartido (`shared/application/audit/`) no hable
en columnas físicas de Wingest. Las columnas comparadas se identifican con una
clave semántica strongly-typed (`AuditColumnKey`) y la traducción al nombre de
la columna física queda confinada en los mappers de infraestructura de cada
módulo (`sales`, `purchase`).

El resultado buscado es que **cambiar de vendor no toque el motor**: ni el
comparador, ni los DTOs de discrepancia, ni el contrato REST.

## Why

- ADR-042 exige que el contrato REST público hable **sólo tokens semánticos en
  inglés** y que los códigos físicos (`CODCLI`, `SERFAC`, `TIPIVAART`) vivan
  exclusivamente en los traductores de infraestructura. Hoy el `field` de una
  discrepancia expone la columna física: `CODCLI`, `lines[3].CANPED`.
- El motor de auditoría de `shared` es la **capa de aplicación compartida**
  entre `sales` (RF-7d) y `purchase` (RF-8d). Quecompare por nombre de columna
  física ata el motor a Wingest y convierte cualquier adapter nuevo en un
  fork del comparador.
- ADR-040 §2.4 compara **columnas**, no agregados de dominio: la granularidad
  no cambia, sólo el **identificador** de la columna pasa a ser semántico.

## Problem

- `AuditSnapshot.columns` y `AuditLineSnapshot.columns` son
  `Map<String, AuditColumn>`: la clave es un `String` libre y el nombre de la
  columna física viaja por el motor.
- `AuditDiscrepancy.field` es un `String` con la columna física (o
  `lines[3].CANPED`), y los DTOs de cada módulo lo copian tal cual al
  contrato HTTP.
- Los mappers de snapshot (`PurchaseNoteAuditSnapshotMapper`,
  `SalesNoteAuditSnapshotMapper`) construyen los mapas con literales
  físicos: `"CODPRO"`, `"TOTFAC"`, `"PRECOS"`, …
- Un `String` libre no puede impedir que un mapper use el nombre de otra tabla
  o que dos módulos usen la misma clave con significados distintos.

## Scope

**Dentro de alcance**

- Nuevo `shared/application/audit/AuditColumnKey`: enum canónico con las
  claves semánticas de cabecera y de línea.
- `AuditSnapshot` / `AuditLineSnapshot`: `Map<AuditColumnKey, AuditColumn>`.
- `AuditDiscrepancy.field`: `AuditColumnKey` (anula cuando la ausencia del
  documento es la discrepancia).
- `AuditSnapshotComparator`: opera sobre `AuditColumnKey`.
- Renderizado del `field` público **en un solo sitio** (motor compartido), con
  el formato vigente `KEY` en cabecera y `lines[N].KEY` en línea.
- Mappers de infraestructura de `sales` y `purchase`: traducción
  física → semántica.
- DTOs de discrepancia de `sales` y `purchase`: `field` con clave semántica y
  `@Schema` actualizado.
- Tests de `shared`, `sales` y `purchase`.
- Enmienda de ADR-040, ADR-042, ADR-045 y ADR-046; actualización del
  documento de payloads de Postman de la auditoría.

**Fuera de alcance**

- `UnexpectedPurchaseNote` (batch de compra): su contrato expone columnas
  físicas (`CAN`, `EJEALB`, `NUMALB`, `FECALB`, `CODPRO`, `TOTFAC`) **por
  decisión de ADR-046 §2.5**, no por herencia del motor. No se toca aquí.
- El conjunto de columnas comparables: sigue siendo el de ADR-040 §2.6 (56 de
  cabecera, 17 de línea en `sales`) y el de compra. La refactorización **no**
  añade ni quita columnas comparadas.
- El `documentKey` y la forma del `field` (`lines[N].KEY`): sólo cambia el
  identificador de la columna, no la gramática del contrato.

## Constraints

- La clave semántica es **vendor-neutral**: el enum **no** menciona nombres de
  columna física. La tabla física → semántica vive en los mappers.
- El motor compartido **no** conoce a Wingest, a `sales` ni a `purchase`.
- Los módulos no importan `infrastructure` desde `application` (ADR-023) y al
 revés (skill `clean-architecture`).
- Código, identificadores, comentarios y tests en inglés (ADR-024).
- Sin Javadoc (AGENTS.md §3); sólo comentarios `//` que expliquen el *porqué*.
- TDD estricto: rojo → verde → refactor (skill `tdd-strict`).

## Tasks

- [x] **T1 — Mapa de claves canónicas.** Decidir el nombre semántico de cada
  columna comparable de cabecera y de línea de `sales` y de `purchase`.
  *Evidencia*: tabla de este documento.
- [x] **T2 — `AuditColumnKey` en `shared`.** Enum canónico, vendor-neutral.
  *Evidencia*: `shared/.../application/audit/AuditColumnKey.java` (76 constantes,
  sin ningún nombre de columna física).
- [x] **T3 — Motor compartido tipado.** `AuditSnapshot`, `AuditLineSnapshot`,
  `AuditDiscrepancy`, `AuditSnapshotComparator` y el renderizado único del
  `field`.
  *Evidencia*: `AuditFieldLabel.of(...)` es el único sitio que compone la
  gramática `KEY` / `lines[N].KEY`.
- [x] **T4 — Mappers de `sales` y `purchase`.** Traducción física → semántica.
  *Evidencia*: 73 columnas mapeadas en `sales` (56+17) y 14 en `purchase`
  (6+8); mismo orden, mismos valores y mismos tipos `EXACT`/`TRUNCATABLE`
  que antes del cambio (verificado contra `HEAD`).
- [x] **T5 — DTOs públicos.** `field` con clave semántica en `sales` y
  `purchase`, con `@Schema` coherente.
  *Evidencia*: `SalesNoteDiscrepancyDto` (`CUSTOMER_CODE`) y `Discrepancy`
  (`TOTAL_AMOUNT`); la forma del JSON no cambia, sólo el valor.
- [x] **T6 — Tests.** `shared`, `sales` y `purchase` en verde.
  *Evidencia*: `./mvnw test` → BUILD SUCCESS (shared 1003, sales 774,
  purchase 171, app 40; 0 fallos). `./mvnw -pl purchase verify` → IT 13 en
  verde; `./mvnw -pl sales verify` → IT 43 en verde.
- [x] **T7 — Documentación.** Enmienda de ADR-040/042/045/046, documento de
  payloads y este feature document.
  *Evidencia*: §6/§7 "Enmiendas" en las cuatro ADR y payloads de Postman
  migrados a claves semánticas.

## Key map (physical → semantic)

Cabecera (`sales`; `purchase` compara un subconjunto de seis: `CODPRO`,
`FORPAG`, `FECALB`, `IMPBAS1`, `IMPIVA1`, `TOTFAC`):

| Physical | Semantic |
|---|---|
| `EJEALB` | `EXERCISE` |
| `CODCLI` | `CUSTOMER_CODE` |
| `CODPRO` | `PROVIDER_CODE` |
| `SERFAC` | `BILLING_SERIES` |
| `FECALB` | `ISSUE_DATE` |
| `FECENT` | `ENTRY_DATE` |
| `FECPED` | `ORDER_DATE` |
| `TIPFAC` | `INVOICE_TYPE` |
| `FORPAG` | `PAYMENT_METHOD` |
| `NUMPAG` | `NUMBER_OF_PAYMENTS` |
| `PRIPAG` | `PAYMENT_PRIORITY` |
| `DIAPAG1` | `FIRST_PAYMENT_DAY` |
| `DIAPAG2` | `SECOND_PAYMENT_DAY` |
| `CODTRA` | `CARRIER_CODE` |
| `TIPPOR` | `SHIPPING_TYPE` |
| `IMPPOR` | `SHIPPING_AMOUNT` |
| `TRACKING` | `TRACKING_NUMBER` |
| `WEBTRACKING` | `WEB_TRACKING_NUMBER` |
| `PESO` | `WEIGHT` |
| `SUPED` | `ORDER_REFERENCE` |
| `OBSERVA` | `PUBLIC_OBSERVATIONS` |
| `OBSINT` | `INTERNAL_OBSERVATIONS` |
| `REGIVA` | `VAT_REGIME` |
| `TPCIVA1..5` | `TAX_RATE_1..5` |
| `CODDIV` | `CURRENCY_CODE` |
| `ULTVAL` | `EXCHANGE_RATE` |
| `IMPBAS1..5` | `TAX_BASE_1..5` |
| `IMPIVA1..5` | `TAX_AMOUNT_1..5` |
| `TANIRPF` | `WITHHOLDING_RATE` |
| `IMPBASIRPF` | `WITHHOLDING_TAX_BASE` |
| `IMPIRPF` | `WITHHOLDING_TAX_AMOUNT` |
| `TOTFAC` | `TOTAL_AMOUNT` |
| `TOTDIV` | `FOREIGN_CURRENCY_TOTAL` |
| `GASFINDIV` | `FOREIGN_CURRENCY_EXPENSE` |
| `IMPIRPFDIV` | `FOREIGN_CURRENCY_WITHHOLDING_TAX_AMOUNT` |
| `IBIRPFDIV` | `FOREIGN_CURRENCY_WITHHOLDING_TAX_BASE` |
| `IMPBAS1DIV..5DIV` | `FOREIGN_CURRENCY_TAX_BASE_1..5` |
| `IMPIVA1DIV..5DIV` | `FOREIGN_CURRENCY_TAX_AMOUNT_1..5` |

Línea (`sales`; `purchase` compara un subconjunto de ocho: `NUMLIN`,
`CODART`, `DESMOD`, `CANPED`, `CANSER`, `PRE`, `PRECOS`, `SUBTOT`):

| Physical | Semantic |
|---|---|
| `NUMLIN` | `LINE_NUMBER` |
| `CODART` | `ARTICLE_CODE` |
| `DESMOD` | `LINE_DESCRIPTION` |
| `COMENTAR` | `LINE_COMMENT` |
| `CANPED` | `ORDERED_QUANTITY` |
| `CANSER` | `SHIPPED_QUANTITY` |
| `PRE` (compra) / `PREVEN` (venta) | `UNIT_PRICE` |
| `PRECOS` | `UNIT_COST` |
| `TANDTO` | `DISCOUNT_PERCENTAGE` |
| `SUBTOT` | `LINE_SUBTOTAL` |
| `NETO` | `LINE_NET_AMOUNT` |
| `TIPIVAART` | `ARTICLE_VAT_TYPE` |
| `FECENT` (línea) | `LINE_ENTRY_DATE` |
| `FECGAR` | `LINE_GUARANTEE_DATE` |
| `PESO` (línea) | `LINE_WEIGHT` |
| `SERIE` | `SERIAL_NUMBERS` |
| `PREDIV` | `FOREIGN_CURRENCY_UNIT_PRICE` |
| `SUBTOTDIV` | `FOREIGN_CURRENCY_SUBTOTAL` |

## Acceptance criteria

- [x] `shared/application/audit` no contiene ninguna columna física de
  Wingest en código ni en literales.
- [x] `AuditSnapshot.columns` y `AuditLineSnapshot.columns` son
  `Map<AuditColumnKey, AuditColumn>`.
- [x] `AuditDiscrepancy.field` es `AuditColumnKey` y nunca una columna
  física.
- [x] El `field` del contrato HTTP es `KEY` en cabecera y `lines[N].KEY` en
  línea, con clave semántica.
- [x] Los mappers de `sales` y `purchase` traducen cada columna física a su
  clave semántica, sin perder ni añadir columnas comparables.
- [x] `./mvnw test` en verde (unitarios y slice; los IT requieren Docker).

## Verification evidence

- `./mvnw -pl shared test` → BUILD SUCCESS, 1003 tests, 0 fallos.
- `./mvnw -pl sales test` → BUILD SUCCESS, 774 tests, 0 fallos.
- `./mvnw -pl purchase test` → BUILD SUCCESS, 171 tests, 0 fallos.
- `./mvnw test` (reactor completo) → BUILD SUCCESS, 0 fallos.
- `./mvnw -pl sales verify` → IT 43 en verde (Docker).
- `./mvnw -pl purchase verify` → IT 13 en verde (Docker).
- Verificación independiente (read-only): sin defectos de código; 5
  inconsistencias documentales corregidas (tabla resumen de Postman, ejemplo
  del `field` en ADR-040, tipos del motor en ADR-045, puntero en ADR-042 y
  estado de este documento).

## Out of scope (recordatorio)

- `UnexpectedPurchaseNote` (batch de compra) conserva sus columnas físicas
  por decisión explícita de ADR-046; el informe de lote habla hoy dos
  vocabularios a propósito.
- El diagrama `docs/design/sales/audit-sales-notes-usecase-ports.svg` sigue
  mostrando `EJEALB`: los diagramas los valida su propietario (AGENTS.md §10).

## Checks

- `./mvnw -pl shared test`
- `./mvnw -pl sales test`
- `./mvnw -pl purchase test`
- `./mvnw test` (suite completa; los `*IT` necesitan Docker)

## Progress

- 2026-11-09 — Feature document creado; mapa de claves canónicas decidido (T1).
- 2026-11-09 — Motor compartido tipado (T2, T3): `AuditColumnKey` (76 claves
  vendor-neutral) y `AuditFieldLabel` como renderizador único del `field`.
- 2026-11-09 — Mappers y DTOs migrados (T4, T5) y tests en verde (T6).
- 2026-11-09 — Enmiendas de ADR-040/042/045/046 y payloads de Postman (T7).
- 2026-11-09 — Verificación independiente sin defectos de código; 5
  inconsistencias documentales corregidas.
