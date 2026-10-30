# Architecture Decision Records

Este directorio contiene los Architecture Decision Records (ADR) del proyecto ERP.

## Índice

| ID | Título | Estado | Fecha | Alcance |
|---|---|---|---|---|
| [ADR-001](./adr/ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) | Patrón de Comunicación y Persistencia del Bridge ERP | Aceptado | 2026-07-30 | RF-1 a RF-8 |
| [ADR-002](./adr/ADR-002-stack-tecnológico.md) | Stack Tecnológico | Aceptado | 2026-07-30 | Stack Java/Spring/Maven/JPA |
| [ADR-003](./adr/ADR-003-customer-construction-strategy.md) | Estrategia de Construcción del Aggregate Customer | Aceptado | 2026-08-06 | RF-4 (sincronización de clientes) |
| [ADR-004](./adr/ADR-004-coexistencia-multiples-adaptadores-erp-externo.md) | Coexistencia de Múltiples Adaptadores al ERP Externo | Aceptado | 2026-09-18 | Adaptadores por módulo (Wingest + SQLpyme) |
| [ADR-005](./adr/ADR-005-cross-erp-lookup-adapter-convention.md) | Cross-ERP Lookup Adapter Convention | Aceptado | 2026-09-21 | `shared/` — adaptadores de lookup cross-module |
| [ADR-006](./adr/ADR-006-open-country-code-in-customer-sync.md) | Open Country Code in Customer Synchronization | Aceptado | 2026-09-23 | RF-4 — VO de país |
| [ADR-007](./adr/ADR-007-two-path-vo-construction.md) | Two-Path Construction for Value Objects and Aggregates | Aceptado | 2026-09-29 | VOs y agregados — construcción validada y bypass |
| [ADR-008](./adr/ADR-008-erp-gateway-naming-convention.md) | Naming Convention for ERP Integration Ports and Adapters | Aceptado | 2026-09-30 | Puertos y adaptadores de integración |
| [ADR-009](./adr/ADR-009-politica-truncado-campos-sync-erp.md) | Field-level Truncation Policy for External ERP Synchronization | Aceptado | 2026-10-01 | Truncado round-trip (422) vs derivado (silencioso) |
| [ADR-010](./adr/ADR-010-mapper-phase-sub-packages.md) | Phase-based sub-packages in the Wingest customer adapter's mapper | Aceptado | 2026-10-04 | `customer/` — subpaquetes del mapper |
| [ADR-011](./adr/ADR-011-country-and-phone-vo-split.md) | Country + PhoneNumber VO Split | Aceptado | 2026-10-02 | Separación de los VO de país y teléfono |
| [ADR-012](./adr/ADR-012-jpa-upsert-natural-pk.md) | UPSERT Semantics for Natural-PK JPA Repositories | Aceptado | 2026-10-05 | Repositorios JPA con clave natural |
| [ADR-013](./adr/ADR-013-customer-sync-use-case-orchestration.md) | Customer Sync Orchestration Lives in the Use Case | Aceptado | 2026-10-06 | RF-4 — orquestación del sync de cliente |
| [ADR-014](./adr/ADR-014-provider-sync-use-case-orchestration.md) | Provider Sync Orchestration Lives in the Use Case | Aceptado | 2026-10-14 | RF-5 — orquestación del sync de proveedor |
| [ADR-015](./adr/ADR-015-usuprop-line3-null-collapse.md) | UsupropFormatter `line3` null-collapse strategy | Aceptado | 2026-10-15 | `customer/` — formato de `usuprop` |
| [ADR-016](./adr/ADR-016-per-country-postal-code-lookup-contract.md) | Per-Country Postal-Code Lookup Contract | Aceptado | 2026-10-20 | Lookup de códigos postales por país |
| [ADR-017](./adr/ADR-017-lookup-codigos-postales-agnostico-del-erp.md) | Lookup de códigos postales agnóstico del ERP Externo | Aceptado | 2026-10-20 | Lookup de códigos postales independiente del ERP |
| [ADR-018](./adr/ADR-018-selector-unico-de-adaptador-erp.md) | Selector único de adaptador del ERP Externo | Aceptado | 2026-10-21 | Selector global `erp.adapter` |
| [ADR-019](./adr/ADR-019-testcontainers-mssql-singleton.md) | Tests de integración contra SQL Server real con Testcontainers (Singleton) | Aceptado | 2026-10-21 | `test-support/` — contenedor MSSQL Singleton |
| [ADR-020](./adr/ADR-020-contenedor-mssql-unico-bd-por-modulo.md) | Un único contenedor MSSQL para todo el reactor, con base de datos por módulo | Aceptado | 2026-10-22 | Aislamiento de datos entre módulos |
| [ADR-021](./adr/ADR-021-shared-wingest-mapping-utilities.md) | Utilidades de mapeo Wingest transversales en `shared/` | Aceptado | 2026-10-23 | Utilidades de mapeo canónicas |
| [ADR-022](./adr/ADR-022-payment-method-reference-projection-to-persistence.md) | La referencia de forma de pago viaja como proyección hasta la capa de persistencia | Aceptado | 2026-10-24 | RF-4 — proyección de forma de pago |
| [ADR-023](./adr/ADR-023-reference-data-projections-in-application-layer.md) | Las proyecciones de datos de referencia viven en la capa `application` de `shared/` | Aceptado | 2026-10-26 | Ubicación de las proyecciones |
| [ADR-024](./adr/ADR-024-english-only-codebase-language-convention.md) | The Codebase Is Written in English | Aceptado | 2026-10-27 | Idioma del codebase |
| [ADR-025](./adr/ADR-025-estado-facturacion-albaranes-wingest.md) | Determinación del estado de facturación de albaranes de venta en Wingest (`albfacca`) | Aceptado | 2026-10-30 | RF-7 — estado de facturación (`NUMFAC`/`EJEFAC`) |

## Convención de nombrado

`ADR-NNN-titulo-corto-en-kebab-case.md`

## Estados

- **Propuesto** — En discusión
- **Aceptado** — Vigente y aplica al proyecto
- **Reemplazado** — Sustituido por otro ADR (se mantiene por trazabilidad)
- **Obsoleto** — Ya no aplica (se mantiene por trazabilidad)

## Trabajo futuro

Cuando los RF-9 en adelante estén maduros, se generarán ADRs adicionales para:
- ~~ADR-002~~: ✅ Stack técnico (Java 25, Spring Boot 4.1, JPA, etc.) — ver archivo
- ~~ADR-003~~: ✅ Estrategia de construcción del aggregate Customer (RF-4) — ver archivo
- ADR-004: Versionado de la API REST
- ADR-00X: Procesamiento de Entregas a Cuenta (RF-9, RF-10)
- ADR-00X: Sincronización masiva y consulta de pendientes (RF-11, RF-12)