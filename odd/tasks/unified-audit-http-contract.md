---
id: unified-audit-http-contract
module: transversal
title: "Contrato HTTP canónico compartido de la auditoría de albaranes (`sales` y `purchase`)"
status: closed
updated: 2026-11-13
rf: RF-7d, RF-8d
---

# Tracking: contrato HTTP canónico de la auditoría (`sales` ↔ `purchase`)

> **Context:** el **motor** de la auditoría de albaranes ya era uno desde ADR-045
> (`shared/application/audit/`): el mismo comparador, los mismos vocabularios cerrados y la
> misma gramática de `field` semántico. Lo que **no** era uno era el **cable**: `sales` y
> `purchase` exponían el mismo informe con **distinto JSON**, y el propio catálogo de payloads
> de compra tenía una sección entera —"Las diferencias de contrato con la auditoría de
> ventas"— que documentaba la divergencia en lugar de resolverla. Este task cierra esa
> divergencia: un solo contrato HTTP, definido una vez en `shared/`, y sin columnas físicas de
> Wingest en el informe.
>
> **Reference:** [ADR-062](../../docs/architecture/adr/ADR-062-contrato-http-canonico-de-auditoria-compartido.md)
> (la decisión y sus enmiendas a ADR-040, ADR-045, ADR-046 y ADR-049),
> [ADR-045](../../docs/architecture/adr/ADR-045-auditoria-consistencia-albaran-compra-wingest.md)
> §2.1 (el motor compartido), [ADR-046](../../docs/architecture/adr/ADR-046-auditoria-por-lotes-albaran-compra-wingest.md)
> §6.2 E2 (enmienda **sin efecto**: `unexpectedInErp` ya no expone columnas físicas),
> [ADR-023](../../docs/architecture/adr/ADR-023-reference-data-projections-in-application-layer.md)
> (un *output contract* compartido vive en la capa de aplicación de `shared/`),
> [ADR-042](../../docs/architecture/adr/ADR-042-decouple-wire-contracts-from-wingest-physical-codes.md)
> §7 E1 (el `field` semántico, ya vendor-neutral), [ADR-061](../../docs/architecture/adr/ADR-061-contrato-fechas-en-formato-espanol-en-el-borde-rest.md)
> (fechas `dd-MM-yyyy` en el borde REST), skills `clean-architecture`, `swagger-contracts`,
> `tdd-strict`.
>
> **Out of scope:** el **motor** de comparación (`shared/application/audit/`: comparador,
> vocabularios cerrados, `AuditSnapshot`, `AuditFieldLabel`) — **no se toca**; los status HTTP
> de la auditoría — **no cambian**; el contrato de los endpoints de sincronización y de borrado;
> los adaptadores Wingest de lectura, salvo el estrechamiento de la proyección por rango.

---

## Objective

Que los **cuatro** endpoints de auditoría del bridge (`/api/sales-notes/audit`,
`/api/sales-notes/audit/batch`, `/api/purchase-notes/audit`,
`/api/purchase-notes/audit/batch`) expongan **exactamente el mismo contrato JSON**, definido
**una sola vez** en `shared/application/audit/http/`, y que ese contrato **no exponga columnas
físicas de Wingest**.

## Problem

### Nueve tipos de DTO para el mismo informe

| | `sales` | `purchase` |
|---|---|---|
| Rango del lote | `from` / `to` | `startDate` / `endDate` |
| Lista de informes del lote | `results` | `reports` |
| Código de la discrepancia | `code` | `type` |
| `documentKey` en cada discrepancia | sí | no |
| `unexpectedInErp` | `type`, `documentKey`, `severity` | `type`, `documentKey` **+ 6 columnas físicas** |
| DTOs | 4 | 5 |

Nueve tipos —cuatro en `sales`, cinco en `purchase`— para el mismo informe. El motor era
común; la forma de la respuesta no.

### El coste no es cosmético: el consumidor

El bridge tiene **una sola familia de endpoints de auditoría** y **un solo consumidor**: Datom.
Quien consume los dos tiene que mantener **dos** clientes y **dos** parsers para leer el mismo
informe. Y cuando la diferencia es el nombre de una propiedad (`type` frente a `code`), el error
**no lo detecta el compilador**: es un `null` silencioso en el cliente.

### Una fuga de vocabulario físico en el informe

`purchase` publicaba seis columnas de la fila `albfaccp` de Wingest (`CAN`, `EJEALB`, `NUMALB`,
`FECALB`, `CODPRO`, `TOTFAC`) dentro de `unexpectedInErp`, mientras `sales` publicaba tres
campos. ADR-042 §7 E1 ya había extendido la regla del `field` semántico al motor de auditoría,
pero esa sección quedaba fuera de ella por decisión propia de ADR-046 §6.2 E2.

### Y el hueco arquitectónico

Copiar el JSON de `sales` en `purchase` habría producido **dos** DTOs con el mismo cuerpo. El
precedente correcto ya existía (ADR-023): un *output contract* consumido por dos módulos vive
**una vez** en `shared/`.

## Scope

| Área tocada | Ruta |
|---|---|
| Contrato canónico nuevo (4 DTOs) | `shared/application/audit/http/` |
| `springdoc` sin versión, para el `@Schema` del contrato compartido | `shared/pom.xml` |
| `sales/`: borrado de sus 4 DTOs de auditoría y consumo del contrato canónico | `sales/note/application/{dto,usecase}/`, `sales/note/infrastructure/http/controller/` |
| `purchase/`: borrado de sus 7 DTOs/modelos de auditoría y consumo del contrato canónico | `purchase/application/{dto,usecase,ports}/`, `purchase/infrastructure/{http,erp/wingest}/` |
| Tests de contrato y de unit/slice de `sales/` y `purchase/` | `sales/src/test/`, `purchase/src/test/` |
| Scripts de la auditoría de compra (payloads, renderer y aserciones) | `scripts/purchase-audit/`, `scripts/seed-and-test-purchase-audit.sh` |
| ADR-062 (nueva) y el índice de `odd/` | `docs/architecture/adr/`, `odd/README.md` |
| Catálogo de payloads de auditoría de compra (contrato unificado, respuestas y **verificado en vivo**) | `docs/design/purchases/purchase-note-audit-postman-payloads.md` |
| Diagramas de auditoría de los dos módulos (nombres de los DTOs canónicos; layout, paleta y coordenadas **intactos**) | `docs/design/purchases/audit-purchase-notes-usecase-ports.svg`, `docs/design/sales/audit-sales-notes-usecase-ports.svg` |
| Referencias a los DTOs de auditoría y al ADR-062 | `docs/design/purchases/purchase-note-domain-design.md`, `docs/design/sales/sales-note-domain-design.md`, `docs/design/sales/sales-note-aggregate-root-spec.md`, `docs/design/README.md` |
| Índice de ADRs de `AGENTS.md` §7 (fila de ADR-062) | `AGENTS.md` |

## Checklist

- [x] T-01 Los cuatro DTOs canónicos (`AuditDiscrepancyDto`, `AuditResultDto`,
      `AuditUnexpectedNoteDto`, `AuditBatchResultDto`) en `shared/application/audit/http/`, con
      `@Schema` en cada componente
- [x] T-02 `AuditResultDto.missingInErp(...)`: la construcción de `NOTE_MISSING_IN_ERP` deja de
      estar duplicada en los dos auditores
- [x] T-03 `sales/`: borrados `SalesNoteAuditResultDto`, `SalesNoteAuditBatchResultDto`,
      `SalesNoteDiscrepancyDto` y `UnexpectedSalesNote`; los casos de uso y el controller
      consumen el contrato canónico
- [x] T-04 **El JSON de `sales` no se mueve**: las aserciones del test de contrato de `sales/`
      se ejecutan **sin tocar** y siguen en verde
- [x] T-05 `purchase/`: borrados `PurchaseNoteAuditReport`, `PurchaseNoteBatchAuditReport`,
      `Discrepancy`, `UnexpectedPurchaseNote` y `BatchAuditResponse`
- [x] T-06 `purchase/`: el request del lote pasa a `{from, to, notes}` y el comando y el puerto
      siguen ese vocabulario
- [x] T-07 **Cierre de la fuga**: `unexpectedInErp` publica `type`, `documentKey` y `severity`;
      el puerto devuelve `List<String> findDocumentKeysByDateRange(from, to)` y la proyección
      JPA se estrecha a `PurchaseNoteDocumentKeyRow(ejealb, numalb)` — las columnas físicas
      **dejan de leerse**
- [x] T-08 Tests de `purchase/` actualizados al contrato canónico, incluida la aserción de que
      las columnas físicas **no** aparecen
- [x] T-09 Scripts de la auditoría de compra alineados (`from`/`to`, `results`, `code`,
      `documentKey`, `severity`) y con comprobación explícita del contrato y de la severidad
      `WARNING`
- [x] T-10 Verificación en vivo contra la aplicación desplegada (Docker, perfil `dev`,
      `http://localhost:8085`): siembra y las seis auditorías en verde
- [x] T-11 ADR-062 redactada con las enmiendas a ADR-040, ADR-045, ADR-046 y ADR-049
- [x] T-12 Documentación técnica al día: catálogo de payloads de compra, diagramas de auditoría
      de los dos módulos, documentos de dominio de `sales` y `purchase` e índice de diagramas
- [x] T-13 Cierre de la deuda documental: fila de ADR-062 en el índice de `AGENTS.md` §7 y
      referencias a los DTOs canónicos en `sales-note-aggregate-root-spec.md` (0 deuda abierta
      salvo la migración del cliente Datom y la validación visual de los diagramas, que es del
      owner)

## Verification

- `./mvnw install -DskipTests` → **BUILD SUCCESS** en los nueve módulos.
- `./mvnw test -pl shared,sales,purchase` → **BUILD SUCCESS**: `shared` 1145 tests, `sales` 822,
  `purchase` 202; **0 fallos, 0 errores** en los tres.
- TDD: RED observado antes de implementar (el test de contrato de `purchase/` fallaba con
  `No value at JSON path "$.discrepancies[0].code"`, con el lote en `400` en vez de `200` y con
  el `technical_error` en `400` en vez de `503`); GREEN tras la implementación compartida.
- **Verificado en vivo** (2026-11-13, Docker local, perfil `dev`, `http://localhost:8085`, SQL
  Server real):
  - `scripts/seed-and-test-purchase-audit.sh` → siembra de `42`, `43` y `44` con **200** y las
    seis auditorías en verde; el hallazgo `NOTE_UNEXPECTED_IN_ERP` sale con `severity = WARNING`.
  - `scripts/seed-and-test-sales-audit.sh` → en verde contra el **mismo** despliegue, con informes
    de **forma idéntica** a los de compra: la prueba de que el contrato es uno solo.

## Outcome

**Qué se cerró:** el contrato HTTP de la auditoría es **uno**, y lo es **por construcción**: los
dos módulos devuelven los mismos tipos, no dos tipos con el mismo cuerpo.

**El contrato.** `shared/application/audit/http/` define los cuatro DTOs
(`AuditDiscrepancyDto`, `AuditResultDto`, `AuditUnexpectedNoteDto`, `AuditBatchResultDto`) y los
dos módulos los producen en su propia capa de aplicación. El andamiaje del lote —`{from, to,
notes}` y `{from, to, results, unexpectedInErp}`— es **idéntico**; el payload de `notes` es el
DTO de albarán de cada módulo, porque ése es el del endpoint de sincronización.

**El JSON de `sales` no se movió.** Los componentes se trasladaron en el **mismo orden** y un
`record` de Java fija el orden de las propiedades del JSON: las aserciones del test de contrato de
`sales/` se ejecutan sin modificar y siguen en verde. Para Datom, el albarán de venta **no
requiere migración**.

**La fuga se cierra en el origen.** El puerto de auditoría de compra devuelve
`List<String> findDocumentKeysByDateRange(from, to)` y la proyección JPQL sólo lee `ejealb` y
`numalb`: las columnas físicas de `albfaccp` **dejan de leerse**, así que no hay forma de que
vuelvan a filtrarse al contrato. El hallazgo `NOTE_UNEXPECTED_IN_ERP` publica `type`,
`documentKey` y `severity` (`WARNING`).

**Lo que sí rompe.** El contrato de `purchase` cambia en seis puntos (rango de petición y de
respuesta, `results`, `code`, `documentKey` de la discrepancia y forma de `unexpectedInErp`): es
un cambio publicado y **necesita migración del cliente Datom**, como el de las fechas de
ADR-061 §2.4.

## Deuda

1. **La migración del cliente Datom** para el contrato de auditoría de compra es trabajo de
   Datom, no del bridge: el bridge ya responde con el contrato canónico. **Pendiente del
   consumidor.**
2. `shared/` arrastra la dependencia de `springdoc-openapi-starter-webmvc-ui` (sin versión) para
   poder llevar `@Schema` en el contrato compartido: es el coste de que la documentación del
   contrato **no** pueda vivir en el módulo, porque hay dos.
3. Los dos diagramas SVG de auditoría se han editado **sólo en el texto** (los nombres de los
   DTOs y de los métodos del puerto): el layout, la paleta y las coordenadas quedan **intactos**.
   Su validación visual es del **owner** (skill `uml-diagrams` §5, AGENTS.md §10): el agente no
   renderiza ni comprueba geometría.
