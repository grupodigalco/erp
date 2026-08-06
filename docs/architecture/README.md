# Architecture Decision Records

Este directorio contiene los Architecture Decision Records (ADR) del proyecto ERP.

## Índice

| ID | Título | Estado | Fecha | Alcance |
|---|---|---|---|---|
| [ADR-001](./adr/ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) | Patrón de Comunicación y Persistencia del Bridge ERP | Aceptado | 2026-07-30 | RF-1 a RF-8 |
| [ADR-002](./adr/ADR-002-stack-tecnológico.md) | Stack Tecnológico | Aceptado | 2026-07-30 | Stack Java/Spring/Maven/JPA |
| [ADR-003](./adr/ADR-003-estrategia-construccion-customer.md) | Estrategia de Construcción del Aggregate Customer | Aceptado | 2026-08-06 | RF-4 (sincronización de clientes) |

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