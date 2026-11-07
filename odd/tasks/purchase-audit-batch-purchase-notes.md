---
id: purchase-audit-batch-purchase-notes
module: purchase
title: "Auditoría por lotes de albaranes de compra entre Datom y Wingest (RF-8d Batch)"
status: closed
updated: 2026-11-07
rf: RF-8d
---

# Feature: purchase-audit-batch-purchase-notes

## Objective

Extender la auditoría de consistencia del albarán de compra (RF-8d, ADR-045)
con un **alcance por lotes**: un único endpoint que audita varios albaranes de
compra contra Wingest y, además, detecta los albaranes que Wingest tiene en
el rango de fechas y Datom **no** envió.

- **Alcance** (el único de esta feature):
  `POST /api/purchase-notes/audit/batch` — el cuerpo es un rango de fechas de
  emisión (cerrado e inclusivo) y la lista de albaranes que Datom ha enviado.

Decisión de arquitectura: **[ADR-046](../../docs/architecture/adr/ADR-046-auditoria-por-lotes-albaran-compra-wingest.md)**,
que se apoya en ADR-045 (motor de auditoría compartido) y en ADR-040 (la
gemela de `sales/`).

## Problem

- **RF-8d sólo cubre el albarán unitario.** `SPEC.md:392-406` define la
  comparación columna a columna de *un* albarán. No dice nada del caso en que
  Datom tiene **muchos** albaranes del mismo periodo y necesita saber, de una
  pasada, cuáles divergen y **qué albaranes le faltan** en Wingest.
- **La detección es unidireccional en el alcance unitario.** Un albarán que
  Datom no envió **no aparece** en ningún informe: el motor sólo sabe de las
  notas que Datom envía (ADR-045 §1.2 — el bridge es sin estado). Esa
  asimetría es exactamente la que el lote corrige: con un rango de fechas, el
  bridge puede **listar lo que Wingest tiene** y contrastarlo con lo que Datom
  envió.
- **La gemela de `sales/` ya resolvió esto** (RF-7d Batch, ADR-040): un
  `AuditSalesNoteBatchUseCase` que itera el auditor por nota y añade la sección
  `unexpectedInErp` con el código `NOTE_UNEXPECTED_IN_ERP`, cuyo valor ya existe
  en el vocabulario compartido (`AuditDiscrepancyCode`).
- **El módulo de compras no tiene rehidratación de producción**: la
  instantánea esperada se construye con los escritores reales
  (ADR-045 §2.4), así que una nota sincronizada por el bridge se audita con
  cero discrepancias por construcción.

## Why

- Datom necesita **una llamada** que le diga, para un periodo cerrado, qué
  albaranes divergen y qué albaranes **faltan** en el ERP externo. Con el
  alcance unitario, la segunda pregunta no tiene respuesta.
- El lote es **de sólo lectura**: no escribe filas, no avanza contadores
  (`IDCOMPRA`, `IDLINEA`) y no toca el estado de facturación (ADR-045 §2.11).
- El informe agregado es un **éxito**, no un fallo: el endpoint responde
  **200** aunque el lote contenga discrepancias y aunque falten albaranes.
- La lista de cabeceras del rango se lee con una **proyección de sólo
  lectura**: seis columnas de `albfaccp`, sin cargar líneas ni materializar
  agregados.

## Scope

**Dentro:**

- `purchase/application/dto/`: `AuditPurchaseNoteBatchCommand`,
  `PurchaseNoteHeader` (modelo de lectura de cabecera devuelto por el puerto),
  `UnexpectedPurchaseNote` y `PurchaseNoteBatchAuditReport`.
- `purchase/application/ports/`: ampliar `ErpPurchaseNoteAuditGateway` con
  `findByDateRange(LocalDate startDate, LocalDate endDate)`.
- `purchase/application/usecase/`: `AuditPurchaseNoteBatchUseCase`.
- `purchase/infrastructure/erp/wingest/`: `PurchaseNoteHeaderRow` (proyección
  JPA), consulta por rango de fechas en `WingestPurchaseNoteJpaRepository`,
  `PurchaseNoteDocumentKeyMapper` (constructor **único** de la clave de
  documento) y `WingestPurchaseNoteAuditGateway.findByDateRange(...)`.
- `purchase/infrastructure/http/`: `AuditPurchaseNoteBatchRequest`,
  `BatchAuditResponse` y `POST /api/purchase-notes/audit/batch` en
  `PurchaseNoteAuditController`.
- `purchase/infrastructure/config/`: bean del caso de uso por lotes.
- Tests: unitarios del caso de uso, unitarios del adaptador, slice JPA de la
  consulta por rango y slice `@WebMvcTest` del endpoint.
- Docs: ADR-046, `odd/README.md`, fila de ADR-046 en `AGENTS.md` §7.

**Fuera:**

- **No** se cambia el contrato del endpoint unitario `/api/purchase-notes/audit`.
- **No** se rehidrata el agregado de compra ni se compara el dominio (ADR-045
  §3).
- **No** se escribe nada en Wingest ni se reservan contadores.
- **No** se introduce `Result<T,E>` en `purchase`: el informe es un dato.
- **No** se toca `RF-8`, `RF-8b`, `RF-8c` ni el motor compartido de
  `shared/application/audit/` (sólo se **consume**).
- **No** se toca `shared/`, `sales/`, `app/` ni el esquema de Wingest.

## Constraints

- Clean Architecture estricta: `application` **no** importa `infrastructure`
  (guard `ApplicationLayerDependencyTest` de `purchase`).
- El puerto de auditoría sigue siendo **dedicado** (`ErpPurchaseNoteAuditGateway`,
  ADR-045 §2.3): se amplía, no se sustituye.
- La clave de documento la construye **el adaptador** (ADR-045 §2.12): por eso
  la regla `%02d/%06d` se extrae a un mapper único
  (`PurchaseNoteDocumentKeyMapper`) que usan **tanto** el productor de
  instantáneas como la lectura por rango.
- La ventana de fechas es **cerrada e inclusiva** sobre `FECALB` (que es
  `datetime`): el rango se consulta como semiabierto
  `[from, end + 1 día)` para que el último día entre completo.
- TDD estricto: un test por comportamiento, RED → GREEN → REFACTOR.
- Sin Lombok; `record`es inmutables; inyección por constructor; código,
  identificadores, comentarios y nombres de test en inglés; sin Javadoc.
- Swagger obligatorio (`swagger-contracts`); fechas en el formato del módulo
  (`dd-MM-yyyy`, `shared/domain/valueobjects/temporal/Date.FORMAT`).
- **Sin commits**: los cambios quedan verificados en el working tree.

## Diseño

### 1. El lote, paso a paso

```
AuditPurchaseNoteBatchCommand(startDate, endDate, notes)
        │
        ▼
AuditPurchaseNoteBatchUseCase
        │  1. valida el rango (endDate < startDate ⇒ IllegalArgumentException ⇒ 400)
        │  2. audita cada nota con PurchaseNoteAuditor (mismo motor que el endpoint unitario)
        │  3. lista las cabeceras que Wingest tiene en el rango (findByDateRange)
        │  4. resta: las claves auditadas de las cabeceras del rango
        ▼
PurchaseNoteBatchAuditReport(startDate, endDate, reports, unexpectedInErp)
```

- **Paso 2** reutiliza `PurchaseNoteAuditor` y
  `PurchaseNoteCommandMapper.toDomain(AuditPurchaseNoteCommand)`: el lote no
  reimplementa la auditoría, la **orquesta**. Un albarán ausente de Wingest
  produce `NOTE_MISSING_IN_ERP` en su informe individual, igual que en el
  endpoint unitario.
- **Paso 4** compara **claves de documento**, no números: el mismo número en
  otro ejercicio es otro documento. La clave la construyen los dos lados con
  el mismo adaptador (`%02d/%06d` sobre el ejercicio **almacenado**).

### 2. La sección `unexpectedInErp`

Cada albarán que Wingest tiene en el rango y Datom no envió se reporta con:

| Dato | Origen |
|---|---|
| `type` | Siempre `NOTE_UNEXPECTED_IN_ERP` |
| `documentKey` | `CAN/EJEALB/NUMALB` en la forma `26/000100` |
| `CAN`, `EJEALB`, `NUMALB` | Identidad de la fila en `albfaccp` |
| `FECALB` | Fecha de emisión de la fila |
| `CODPRO` | Código de proveedor |
| `TOTFAC` | Importe total |

Es una **advertencia** (`WARNING`), no un error: un albarán que Datom no envió
puede ser una edición legítima en Wingest, no un fallo del bridge (mismo
razonamiento que ADR-040 §2.7).

### 3. La lectura por rango en Wingest

```sql
SELECT e.can, e.ejealb, e.numalb, e.fecalb, e.codpro, e.totfac
FROM albfaccp e
WHERE e.can = 'B' AND e.fecalb >= :from AND e.fecalb < :toExclusive
ORDER BY e.fecalb ASC
```

- Proyección de **seis columnas de cabecera**, sin líneas: la detección de
  albaranes inesperados no necesita las líneas.
- `from = startDate.atStartOfDay()`, `toExclusive = endDate.plusDays(1).atStartOfDay()`:
  ventana **cerrada e inclusiva por día**.
- El canal es `PurchaseNoteDefaults.CHANNEL` (`"B"`), igual que el resto de
  lecturas de `albfaccp`.
- La consulta es de **sólo lectura**: no `UPDATE`, no `INSERT`, no `DELETE`, ni
  contadores.

### 4. Semántica HTTP

| Situación | Status | Cuerpo |
|---|---|---|
| Payload válido, con o sin discrepancias | **200** | `BatchAuditResponse` |
| JSON malformado o fecha con formato inválido | **400** | Spring (`{error,message}`) |
| Rango invertido (`endDate` anterior a `startDate`) | **400** | `{error: "validation", message}` |
| Payload de albarán malformado (ejercicio, importe, línea) | **400** | `{error: "validation", message}` |
| Regla de negocio violada | **422** | `{error: "validation", message}` |
| Token Bearer ausente o inválido | **401** | — |

**No** hay 404: un albarán ausente del ERP es un **informe**
(`NOTE_MISSING_IN_ERP`), no un error HTTP (ADR-045 §2.7).

## Tasks

- [x] **T1 — Capa de aplicación**
  - [x] T1.1 `AuditPurchaseNoteBatchCommand`
  - [x] T1.2 `PurchaseNoteHeader` (modelo de lectura devuelto por el puerto)
  - [x] T1.3 `UnexpectedPurchaseNote` + `PurchaseNoteBatchAuditReport`
  - [x] T1.4 `ErpPurchaseNoteAuditGateway.findByDateRange(...)`
  - [x] T1.5 `AuditPurchaseNoteBatchUseCase`

- [x] **T2 — Infraestructura**
  - [x] T2.1 `PurchaseNoteHeaderRow` (proyección JPA)
  - [x] T2.2 `WingestPurchaseNoteJpaRepository.findByIssueDateRange(...)`
  - [x] T2.3 `PurchaseNoteDocumentKeyMapper` (clave de documento, regla única)
  - [x] T2.4 `WingestPurchaseNoteAuditGateway.findByDateRange(...)`
  - [x] T2.5 Bean del caso de uso por lotes en `PurchaseNoteAuditConfiguration`

- [x] **T3 — Capa HTTP**
  - [x] T3.1 `AuditPurchaseNoteBatchRequest`
  - [x] T3.2 `BatchAuditResponse`
  - [x] T3.3 `POST /api/purchase-notes/audit/batch` con contrato Swagger

- [x] **T4 — Tests**
  - [x] T4.1 `AuditPurchaseNoteBatchUseCaseTest` (lote coherente, lote con
        discrepancias y ausencias, lote con albaranes inesperados, rango
        invertido)
  - [x] T4.2 Tests del adaptador (`findByDateRange`)
  - [x] T4.3 Slice JPA de la consulta por rango
  - [x] T4.4 Slice `@WebMvcTest` del endpoint batch

- [x] **T5 — Documentación**
  - [x] T5.1 ADR-046
  - [x] T5.2 `AGENTS.md` §7: fila ADR-046
  - [x] T5.3 `odd/README.md`: fila del índice

## Acceptance criteria

1. `POST /api/purchase-notes/audit/batch` con un rango y una lista de albaranes
   devuelve **200** con el informe agregado.
2. Cada albarán enviado por Datom produce un informe individual con el mismo
   contenido que el endpoint unitario (incluida `NOTE_MISSING_IN_ERP`).
3. Un albarán que Wingest tiene en el rango y Datom no envió aparece en
   `unexpectedInErp` con `type = NOTE_UNEXPECTED_IN_ERP` y sus datos de
   cabecera (`CAN`, `EJEALB`, `NUMALB`, `FECALB`, `CODPRO`, `TOTFAC`).
4. Un albarán que ambos tienen **no** aparece en `unexpectedInErp`.
5. El rango es **cerrado e inclusivo**: un albarán del último día entra; uno
   del día siguiente, no.
6. Un rango invertido (`endDate` anterior a `startDate`) devuelve **400** y
   **no** se consulta el ERP.
7. La lectura por rango es **de sólo lectura**: ni escrituras, ni contadores.
8. El motor de auditoría de `shared/` **no** se modifica: el lote lo consume.

## Applicable checks

| Check | Alcance | Cuándo |
|---|---|---|
| `./mvnw clean test -pl purchase -am` | Unitarios + slice de `purchase` y `shared` (sin Docker) | T1..T4 |
| Guard `ApplicationLayerDependencyTest` | `purchase` | T1 |

## Progress

- **Exploración** hecha en el orquestador (sólo lectura): mapa de `purchase/`
  (aplicación, infraestructura JPA, HTTP, configuración y estilo de tests),
  mapa de la gemela `sales/` (RF-7d Batch, ADR-040) y contraste con
  ADR-001/008/018/023/025/026/029/037/038/039/040/045.
- **Ruta de implementación**: **delegated direct** — un escritor para las tres
  capas de `purchase/` y sus tests; la documentación la escribe el orquestador.
- **Decisiones de diseño**:
  - El puerto de auditoría se **amplía** (`findByDateRange`) en lugar de crear
    un tercer puerto: la lectura por rango pertenece a la misma capacidad de
    diagnóstico de sólo lectura (ADR-045 §2.3).
  - La lectura por rango devuelve **cabeceras**, no instantáneas: la detección
    de albaranes inesperados no necesita líneas, y cargar las líneas de cada
    albarán del rango sería un coste innecesario.
  - La regla de la clave de documento se **extrae** a
    `PurchaseNoteDocumentKeyMapper`, porque ahora la construyen dos rutas del
    adaptador (la instantánea y el rango) y deben coincidir siempre.

- **Implementada** (2026-11-07), ruta delegada (**delegated direct**): nueve
  ficheros nuevos de producción (comando de lote, modelo de lectura de
  cabecera, hallazgo, informe agregado, caso de uso, proyección JPA,
  constructor de la clave de documento y los dos DTOs web) y cinco
  modificados (puerto, configuración, adaptador, productor de instantáneas,
  repositorio y controlador); tres ficheros de test nuevos (caso de uso,
  repositorio JPA y extensión del slice HTTP).

  **TDD**: RED observado (7/7 en rojo con el caso de uso sin implementar) →
  GREEN (7/7) tras la implementación.

  **Línea base**: `purchase` con **145** casos en verde. **GREEN**: **162**
  casos en verde (`145` → `162`, +17: 7 del caso de uso por lotes, 3 del
  slice JPA del rango, 4 del slice HTTP del endpoint batch, 3 del adaptador).

  **Verificación observada** (2026-11-07, por el orquestador):

  ```
  $ ./mvnw clean test -pl purchase -am
  [INFO] Tests run: 47, Failures: 0, Errors: 0, Skipped: 0    (test-support)
  [INFO] Tests run: 990, Failures: 0, Errors: 0, Skipped: 0   (shared)
  [INFO] Tests run: 162, Failures: 0, Errors: 0, Skipped: 0   (purchase)
  [INFO] ERP Bridge Purchase ................................ SUCCESS
  [INFO] BUILD SUCCESS
  ```

- **Sin commits**: por la regla del encargo, los cambios quedan verificados
  en el working tree.

## Next step

Feature **cerrada** (`status: closed`): T1..T5 implementadas y verificadas —
162 casos en `purchase`, 990 en `shared` y 47 en `test-support`, todos en
verde, sin commits.

Queda pendiente la **revisión del owner** de la feature, y el paso natural
siguiente —igual que en la feature unitaria—: la **IT de ida y vuelta contra
SQL Server real** (una nota escrita por el bridge, auditada en lote con cero
discrepancias), que demostraría en el DDL real de `albfaccp` la simetría de
la normalización y la ventana inclusiva del rango.
