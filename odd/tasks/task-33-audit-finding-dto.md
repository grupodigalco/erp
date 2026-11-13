---
id: task-33-audit-finding-dto
module: transversal
title: "DTO neutral de hallazgos `unexpectedInErp` en la auditoría de albaranes de venta"
status: closed
updated: 2026-11-10
rf: RF-7
---

# Tracking: TASK-33 — DTO neutral de hallazgos `unexpectedInErp`

> **Context:** la sección `unexpectedInErp` de `POST /api/sales-notes/audit/batch` reutilizaba el
> DTO de **discrepancia** (`SalesNoteDiscrepancyDto`) como elemento de un **hallazgo**, con cinco de
> sus ocho componentes permanentemente nulos.
> **Reference:** auditoría SOLID & DRY (TASK-33),
> [ADR-040](../../docs/architecture/adr/ADR-040-auditoria-consistencia-albaran-venta-wingest.md)
> §6.2 E2 (el DTO neutral del lado de `sales`),
> [ADR-046](../../docs/architecture/adr/ADR-046-auditoria-por-lotes-albaran-compra-wingest.md)
> §6.2 E2 (el DTO de `purchase`, que publica nombres físicos por decisión explícita),
> [ADR-042](../../docs/architecture/adr/ADR-042-decouple-wire-contracts-from-wingest-physical-codes.md)
> (el contrato REST no habla en códigos físicos), ADR-049 (vendor decoupling), skills
> `swagger-contracts` y `clean-architecture`.
> **Out of scope:** el DTO gemelo de `purchase` (`UnexpectedPurchaseNote`), que **no** cambia: ya
> publica sus seis nombres físicos por decisión explícita; y el motor de auditoría compartido de
> `shared/application/audit/`, que no se toca.

## Objective

Que la sección `unexpectedInErp` de la auditoría de `sales` **no reutilice el DTO de discrepancia** para
publicar un hallazgo que no es una discrepancia. En concreto: un DTO dedicado (`UnexpectedSalesNote`) con
exactamente los tres componentes que el hallazgo conoce de verdad — tipo, clave natural y severidad — y sin
ningún nombre de columna física de Wingest.

## Problem

### 1. Una discrepancia reusada como hallazgo

`SalesNoteDiscrepancyDto` describe una **diferencia detectada entre dos documentos**: tiene ocho componentes
(`documentKey`, `scope`, `lineNumber`, `code`, `field`, `expectedValue`, `actualValue`, `severity`). El elemento
de `unexpectedInErp` es otra cosa: una nota que el ERP externo tiene dentro del rango auditado y que Datom **no
envió**. En ese rol el DTO de discrepancia se llenaba así:

| Componente | Valor en `unexpectedInErp` | Problema |
|---|---|---|
| `documentKey` | la clave real | correcto |
| `scope` | `AuditDiscrepancyScope.HEADER` | **engañoso**: no hay ninguna columna comparada |
| `lineNumber` | `null` | muerto |
| `code` | `NOTE_UNEXPECTED_IN_ERP` | correcto |
| `field` | `null` | muerto |
| `expectedValue` | `null` | muerto |
| `actualValue` | `null` | muerto |
| `severity` | `WARNING` | correcto |

Cinco de los ocho componentes eran permanentemente nulos o fijos, y uno de ellos (`scope = "HEADER"`) afirmaba
algo falso: que la nota se había comparado con una cabecera.

### 2. El contrato publicado mentía sobre el tipo

El cliente de Datom recibía una lista de "discrepancias" en la que no había ninguna discrepancia: no se compara columna alguna, no hay valor esperado ni valor actual. La severidad `WARNING` con `code = NOTE_UNEXPECTED_IN_ERP` es el único indicio de que el elemento es otra cosa.

### 3. `purchase` ya tenía el tipo correcto

El gemelo de `purchase` (`UnexpectedPurchaseNote`) publica seis nombres físicos de columna (`CAN`, `EJEALB`, `NUMALB`, `FECALB`, `CODPRO`, `TOTFAC`), lo cual **no** es ideal según ADR-042, pero es un contrato ya publicado y asumido por ADR-046 §6.2 E2 y ADR-049. `sales` no necesita imitarlo: su contrato REST nunca promesa columnas físicas.

## Scope

| Área tocada | Ruta |
|---|---|
| `sales/note/application/dto/UnexpectedSalesNote.java` (nuevo) | delegada directa |
| `sales/note/application/dto/SalesNoteAuditBatchResultDto.java` — tipo de `unexpectedInErp` | delegada directa |
| `sales/note/application/usecase/AuditSalesNoteBatchUseCase.java` — construcción de los hallazgos | delegada directa |
| `sales/…/infrastructure/http/controller/SalesNoteAuditController.java` y sus tests | delegada directa |
| `purchase/…/dto/UnexpectedPurchaseNote.java` | sin cambio (verificado) |
| `shared/application/audit/` | sin cambio (verificado) |

## Checklist

- [x] T-01 Inventariados los ocho componentes de `SalesNoteDiscrepancyDto` y su uso real en
      `unexpectedInErp`
- [x] T-02 Creado `UnexpectedSalesNote` con exactamente tres componentes: `type`
      (`AuditDiscrepancyCode`), `documentKey` (`String`) y `severity` (`AuditDiscrepancySeverity`)
- [x] T-03 `type` es siempre `NOTE_UNEXPECTED_IN_ERP` y `severity` siempre `WARNING`
- [x] T-04 `SalesNoteAuditBatchResultDto.unexpectedInErp` cambia de
      `List<SalesNoteDiscrepancyDto>` a `List<UnexpectedSalesNote>`
- [x] T-05 `AuditSalesNoteBatchUseCase` construye el tipo nuevo (y deja de importar
      `SalesNoteDiscrepancyDto` y `AuditDiscrepancyScope`)
- [x] T-06 El DTO nuevo **no publica ningún nombre de columna física** de Wingest
- [x] T-07 El gemelo de `purchase` (`UnexpectedPurchaseNote`) no se toca
- [x] T-08 Anotaciones `@Schema` actualizadas en el DTO y en el resultado del lote
- [x] T-09 Tests de `sales/` actualizados y en verde
- [x] T-10 ADR-040 §6.2 E2 redactada
- [x] T-11 `./mvnw test` en verde en los nueve módulos

## Verification

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -o -q test
```

→ **BUILD SUCCESS**, **3480 tests**, 0 fallos, 0 errores, 0 saltados, en los nueve módulos.

Comprobaciones de forma:

```bash
grep -rn "CAN\|EJEALB\|NUMALB\|FECALB\|CODPRO\|TOTFAC" \
  sales/src/main/java/com/digalco/erp/sales/note/application/dto/UnexpectedSalesNote.java
# → sin resultados: el DTO de `sales` no publica nombres físicos
```

## Outcome

**Qué se cerró:** `sales` publica un DTO dedicado para los hallazgos de `unexpectedInErp`, sin componentes permanentemente nulos y sin nombres de columna física. El nuevo record `UnexpectedSalesNote` (`sales/note/application/dto/UnexpectedSalesNote.java`) tiene exactamente tres componentes:

| Componente | Tipo | Valor |
|---|---|---|
| `type` | `AuditDiscrepancyCode` | siempre `NOTE_UNEXPECTED_IN_ERP` |
| `documentKey` | `String` | la clave natural del documento auditado |
| `severity` | `AuditDiscrepancySeverity` | siempre `WARNING` |

`SalesNoteAuditBatchResultDto.unexpectedInErp` pasa de `List<SalesNoteDiscrepancyDto>` a `List<UnexpectedSalesNote>`, y `AuditSalesNoteBatchUseCase` construye el tipo nuevo: ya no importa `SalesNoteDiscrepancyDto` ni `AuditDiscrepancyScope`, y ya no rellena `scope = "HEADER"` ni los cuatro componentes nulos.

La decisión quedó escrita en **ADR-040 §6.2 E2**: `unexpectedInErp` publica un DTO neutral, no una discrepancia.

**Cambio de contrato publicado:** `POST /api/sales-notes/audit/batch` cambia el tipo de los
elementos de `unexpectedInErp`. Los elementos **pierden cinco componentes** (siempre nulos o fijos) y el campo
que se llamaba `code` **ahora se llama `type`**. El cliente de Datom debe leer `type` en lugar de `code`.

**Lo que NO cambia:** el gemelo de `purchase` (`UnexpectedPurchaseNote`) conserva sus seis nombres
físicos por decisión explícita de ADR-046 §6.2 E2 y ADR-049; y el motor de auditoría compartido de
`shared/application/audit/` no se toca.

**Evidencia:** `./mvnw -o -q test` → BUILD SUCCESS, 3480 tests, 0 fallos.

## Deuda

1. **`sales` y `purchase` siguen hablando dos dialectos de discrepancia** (`code` frente a `type`)
   en sus endpoints de auditoría: son contratos ya publicados y unificarlos es un lote aparte.
   **Sigue vigente.**
2. **`UnexpectedPurchaseNote` sigue publicando seis nombres físicos de columna** (`CAN`, `EJEALB`,
   `NUMALB`, `FECALB`, `CODPRO`, `TOTFAC`), en contra de ADR-042: es un contrato ya publicado y
   asumido por ADR-046 §6.2 E2 y ADR-049. **Sigue vigente.**
