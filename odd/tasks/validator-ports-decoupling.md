---
id: validator-ports-decoupling
module: customer
title: "Desacoplar CifValidatorPort y PaymentDaysValidatorPort de ErrorSincronizacion"
status: closed
updated: 2026-10-06
rf: RF-4
---

# validator-ports-decoupling

## Objective

Desacoplar `CifValidatorPort` y `PaymentDaysValidatorPort` del tipo
`ErrorSincronizacion` para honrar ISP/LSP. Los puertos pasan a devolver un
tipo de error de validación propio (`application/ports/ValidationError`),
y el caso de uso (`SyncCustomerUseCaseImpl`) lo mapea a
`ErrorSincronizacion.ValidationError` en la frontera de orquestación.

## Problem (audit finding N2)

- `CifValidatorPort.java:10` y `PaymentDaysValidatorPort.java:10` declaran
  `Optional<ErrorSincronizacion>` como retorno.
- `ErrorSincronizacion` vive en `customer/application/usecase/` (capa de
  presentación/orquestación), no en `customer/application/ports/` (capa de
  contratos). Es una flecha horizontal entre dos paquetes de la misma capa
  `application`, y acopla el puerto al tipo de error del caso de uso.
- Asimetría menor: `TechnicalError` (puerto) expone `message()` a nivel de
  interfaz; `ErrorSincronizacion.TechnicalError` lo declara en un record.

## Why

- **ISP**: un consumidor alternativo de un validador (futuro batch, CLI,
  test) no debería arrastrar el tipo de error de presentación de un caso
  de uso concreto.
- **LSP**: el contrato del puerto es estable; el tipo de error del caso
  de uso es reemplazable (hoy `ErrorSincronizacion`, mañana quizás otro).
- **Consistencia**: el repo ya tiene este patrón — `ErpCustomerGateway`
  devuelve `Result<Customer, TechnicalError>` (puerto) y
  `SyncCustomerUseCaseImpl` lo traduce a `ErrorSincronizacion.TechnicalError`
  (orquestación). Mismo patrón con `SyncErrorMapper.fromPaymentMethodError`
  y `fromPostalCodeError`. Los dos `*ValidatorPort` son la única excepción.

## Scope

In scope:
- Nuevo tipo `customer/application/ports/ValidationError.java` (sealed
  interface, simétrico con `TechnicalError`).
- Cambiar la firma de los dos `*ValidatorPort`.
- Adaptar `WingestCifValidator` y `WingestPaymentDaysValidator`.
- Mapear en `SyncErrorMapper.fromValidationError(...)` y consumir el mapeo
  en `SyncCustomerUseCaseImpl`.
- Actualizar tests de los dos validadores (pasan a `ValidationError`
  port-level) y añadir test de `SyncErrorMapper.fromValidationError`.

Out of scope (no se toca):
- Reglas de validación (CIF_MAX, MAX_DIAPAG_WINGEST) — intactas.
- Mensajes de error didácticos — verbatim.
- Orden de operaciones (preflight antes de lookups) — intacto (ADR-009 §3.4).
- `ErrorSincronizacion` y su jerarquía sellada — intactos (capa presentación).
- API HTTP pública hacia Datom — intacta.
- Tests del use case en su `ErrorSincronizacion` end-to-end — pasan
  sin cambios (la integración se preserva).

## Constraints

- AGENTS.md §3 — records, sin Lombok, sealed types para jerarquías
  cerradas, constructor injection, sin Javadoc.
- `clean-architecture` skill — el nuevo tipo va en `application/ports/`,
  no en `application/usecase/`.
- `truncation-policy` skill — el mensaje "excede los N caracteres..." se
  mantiene verbatim (es la regla de §2.4 de ADR-009).
- `tdd-strict` skill — RED→GREEN por tarea, comportamiento primero.
- Conventional commits, sin "Co-Authored-By".

## Tasks

| # | Task | Status |
|---|------|--------|
| 1 | Crear `ValidationError` port-level + `SyncErrorMapper.fromValidationError` + test | done |
| 2 | `CifValidatorPort` → `Optional<ValidationError>` + adaptar `WingestCifValidator` + tests | done |
| 3 | `PaymentDaysValidatorPort` → `Optional<ValidationError>` + adaptar `WingestPaymentDaysValidator` + tests | done |
| 4 | `SyncCustomerUseCaseImpl` — encadenar validadores vía `SyncErrorMapper.fromValidationError` | done |
| 5 | Verificación completa: `./mvnw -pl customer test` al 100% | done |

## Verification

- `./mvnw -pl customer test` debe pasar al 100% sin warnings de compilación.
- `WingestCifValidatorTest`, `WingestPaymentDaysValidatorTest`,
  `SyncErrorMapperTest`, `SyncCustomerUseCaseImplTest` deben pasar.
- El contrato HTTP de Datom no cambia.

## Next step

Mostrar `git diff` y proponer commit formal (`refactor(customer):` scope).
