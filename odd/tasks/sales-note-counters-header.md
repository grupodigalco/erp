---
id: sales-note-counters-header
module: sales
title: "Consumo de los contadores de Wingest en la cabecera del albarán de venta: IDVENTA asignado y NUMALBCLI avanzado"
status: closed
updated: 2026-11-02
rf: RF-7
---

# Feature: sales-note-counters-header

## Objective

Cerrar **parcialmente** la deuda técnica **R-CTR** de
[`sales-note-wingest-gateway`](sales-note-wingest-gateway.md): el adaptador Wingest del albarán de
venta consume `WingestCounterService` (`shared/infrastructure/erp/wingest/counter/`) para la
**cabecera** (`albfacca`):

- `IDVENTA` — se asigna el correlativo global de venta en el alta (`create`) y se persiste en
  `SalesNoteEntityAudit.idventa`.
- `NUMALBCLI` — se avanza el contador de numeración de albaranes de venta de cliente cuando el
  número que envía Datom supera al último registrado.

`IDLINEA` (líneas) quedaba **fuera de alcance** para una feature posterior: se cerró en
[`sales-note-line-reconciliation`](sales-note-line-reconciliation.md) (2026-11-02, ADR-029).

## Problem

`WingestSalesNoteGateway` escribe la cabecera con `IDVENTA = 0` (constante del mapper de
auditoría) y nunca adelanta el contador `NUMALBCLI` de `newcontador`. Consecuencias:

- El correlativo interno de venta de Wingest no se asigna: cada albarán creado por el bridge
  comparte el mismo `IDVENTA = 0`.
- Wingest puede reutilizar como número de albarán el número que Datom ya usó, porque su contador
  interno `NUMALBCLI` sigue por detrás.

ADR-026 §3.3 deja explícitamente pendiente que los casos de uso que necesiten `IDVENTA` /
`NUMALBCLI` consuman `WingestCounterService`: hasta hoy **ningún módulo lo consume**.

## Why

La doble familia de contadores de ADR-026 sólo tiene valor si alguien la consume. `sales/` es el
primer consumidor real: es el módulo que escribe `albfacca`, y `IDVENTA` / `NUMALBCLI` viven en
esa tabla.

## Scope

### In

- `WingestSalesNoteGateway`: inyectar `WingestCounterService` y consumirlo en `create`.
- `SalesNoteEntityMapper` / `SalesNoteAuditMapper`: el `IDVENTA` asignado por el contador llega al
  bloque de auditoría; deja de ser una constante `0` dentro del mapper.
- Tests unitarios del adaptador (Mockito) y del slice (`@DataJpaTest`).
- `app/src/test/java/com/digalco/erp/app/ErpSalesNoteAdapterWiringTest.java`: el contexto sintético
  del test de cableado construye el adaptador a mano, así que el nuevo colaborador
  (`WingestCounterService`) se registra como bean simulado.
- Documentación: este documento, el índice `odd/README.md`, el riesgo R-CTR de
  `sales-note-wingest-gateway` y la deuda pendiente de ADR-026 §3.3.

### Out

- **`IDLINEA` / `IDENVLIN`**: la numeración de línea es una feature posterior.
  **`IDLINEA` cerrado** en [`sales-note-line-reconciliation`](sales-note-line-reconciliation.md)
  (2026-11-02, ADR-029); `IDENVLIN` sigue pendiente.
- El **modelo de error del puerto** (`R-ERR`): `create`/`update` siguen devolviendo `void`.
- El **DDL real** de `newcontador` y de `albfacca` (R-DDL / R-SER / R-ID heredados).
- Cualquier cambio en `application/`, `domain/` o en el contrato HTTP con Datom.

## Constraints

- **Java 25, Spring Boot 4.1, sin Lombok, sin Javadoc** (AGENTS.md §1, §3).
- **ADR-024**: identificadores, comentarios y tests en inglés.
- **ADR-026**: la familia A (`NUMALBCLI`) se **avanza** (`advanceSalesNote`), nunca se genera; la
  familia B (`IDVENTA`) se **asigna** (`nextSalesId`), nunca se avanza.
- **ADR-025 §2.6**: `IDVENTA` no es señal de facturación; sólo se asigna.
- **Clean Architecture**: el adaptador es `infrastructure` y puede consumir `shared/infrastructure`
  (ADR-005, precedente: `MappingUtils`, `WingestAgentCode`).
- **Atomicidad**: el gateway abre la transacción; el servicio de contadores es `@Transactional`
  (propagación `REQUIRED`), así que las escrituras del contador **se unen** a la transacción del
  gateway: un fallo de la cabecera deshace también el contador.
- **Skill `tdd-strict`**: un test por comportamiento, RED → GREEN → REFACTOR, mocks sólo de
  dependencias externas.

## Design decisions

| # | Decisión | Razonamiento |
|---|---|---|
| D1 | `IDVENTA` se asigna **sólo** en `create`; `update` no pide un identificador nuevo | El identificador pertenece a la fila persistida. `update` opera sobre la cabecera cargada y `SalesNoteAuditMapper.updateEntity` no escribe `IDVENTA`, así que el valor sobrevive intacto (D5 de `sales-note-wingest-gateway`). |
| D2 | El `IDVENTA` se propaga **por el mapper**, no con un `set` posterior en el gateway | El mapper es el dueño del bloque de auditoría: si el gateway escribiera la columna por su cuenta, la columna tendría dos fuentes de verdad (DRY). El mapper exige ahora el identificador como parámetro: la constante `0` desaparece de la ruta de producción. |
| D3 | `NUMALBCLI` se avanza con `advanceSalesNote(ejercicio, número, usuario)` en `create` | Es un contador de dominio de Datom: el bridge nunca genera el número, sólo refleja el de Datom de forma monótona. `advanceIfGreater` ya es idempotente (sólo avanza si el candidato es mayor), por lo que la llamada es segura. |
| D4 | El avance de `NUMALBCLI` ocurre en `create`, no en `update` | `update` sólo se ejecuta sobre una nota que **ya existe** en Wingest: su número ya está cubierto por el contador de Wingest. Además, `update` reescribe el contenido del documento, nunca su número. |
| D5 | Los dos contadores se consumen **antes** de persistir la cabecera | El `UPDATE` masivo de `advanceIfGreater` lleva `clearAutomatically = true`: si se ejecutara con inserts de líneas pendientes en el contexto, el `clear` los descartaría. Adelantarlo deja el contexto limpio antes de construir la cabecera. La atomicidad no depende del orden: todo comparte la transacción del gateway. |
| D6 | El usuario que sella `MODIFICADOPOR` es `SalesNoteDefaults.USER_CODE` (`"TML"`) | Es el mismo código de usuario que la cabecera ya escribe en `CODUSU`/`USUARIO`: la fila del contador queda sellada por el mismo actor que escribe el documento. |
| D7 | El contador se consume a través de la clase concreta `WingestCounterService`, no de un puerto propio | ADR-026 §3.3 lo exige literalmente ("deben llamar a los métodos `next*` de `WingestCounterService`") y evita inventar un puerto que ya tiene dueño canónico en `shared/`. |
| D8 | `IDLINEA` / `IDENVLIN` siguen fuera de alcance | La numeración de línea es un concepto distinto (contador técnico por línea) y exige su propia feature. **`IDLINEA` cerrado** en [`sales-note-line-reconciliation`](sales-note-line-reconciliation.md) (2026-11-02, ADR-029). |

## Column map (as implemented)

| Columna | Origen | Escritura |
|---|---|---|
| `albfacca.IDVENTA` | `WingestCounterService.nextSalesId("TML")` | `create` (nunca `update`) |
| `newcontador.NUMERO` (`IDVENTA`) | asignación atómica del contador | `create` |
| `newcontador.NUMERO` (`NUMALBCLI`) | `WingestCounterService.advanceSalesNote(eje, número, "TML")` | `create` |

## Task checklist

- [x] **T1 — Tests unitarios del adaptador (RED).**
      Extender `WingestSalesNoteGatewayTest` con el servicio de contadores mockeado.
      *AC:* `create` pide el `IDVENTA` y lo escribe en la cabecera; `create` avanza el contador de
      albaranes con el ejercicio y el número de la nota; `update` **no** pide un `IDVENTA` nuevo y
      **no** toca el valor persistido.
- [x] **T2 — El mapper exige el identificador de venta.**
      `SalesNoteAuditMapper.toEntity(entity, note, idVenta)` y `SalesNoteEntityMapper.toEntity(...,
      idVenta)`.
      *AC:* la constante `0` desaparece de la ruta de alta; el test del mapper pasa a afirmar que
      se escribe el identificador recibido.
- [x] **T3 — Integración en `WingestSalesNoteGateway`.**
      Inyección de `WingestCounterService` y consumo en `create`.
      *AC:* los tests de T1 pasan; la cabecera persistida lleva el `IDVENTA` asignado.
- [x] **T4 — Slice del adaptador.**
      `WingestSalesNoteGatewaySliceTest` con el servicio de contadores mockeado (el `newcontador`
      de `shared/` no está en el barrido de entidades del slice de `sales`).
      *AC:* tras `create` la cabecera persistida lleva el `IDVENTA` mockeado; tras `update` la
      fila conserva el suyo.
- [x] **T5 — Documentación.**
      Este documento, `odd/README.md`, R-CTR de `sales-note-wingest-gateway` y ADR-026 §3.3.
- [x] **T6 — Verificación.**
      `./mvnw -pl sales,app test` en verde.

## Applicable checks

- `./mvnw -pl sales test` — unitarios + slice (H2, sin Docker).
- `./mvnw -pl app test` — contrato del selector global y contexto de la aplicación.
- Guard de arquitectura de `sales` (incluido en la suite del módulo).

## Verification evidence

- **T1 — RED observado.** `./mvnw -pl sales test -Dtest=WingestSalesNoteGatewayTest` falla primero
  en `test-compile` (`no suitable method found for toEntity(SalesNote, String, long)` y la
  aridad del constructor del gateway) y, ya existente la superficie de la API, en comportamiento:
  `create_requests_the_sale_identifier_and_writes_it_into_the_header` y
  `create_advances_the_sales_note_counter_with_the_exercise_and_the_number` fallan con
  `Actually, there were zero interactions with this mock`, y
  `toEntity_writes_the_received_sale_identifier` falla con `expected: 12345L but was: 0L`.
  Tras la implementación: `WingestSalesNoteGatewayTest` 15/15, `SalesNoteEntityMapperTest` 92/92 y
  `WingestSalesNoteGatewaySliceTest` 7/7, en verde.
- **T2 — Mapper.** `SalesNoteAuditMapper.toEntity(entity, note, idVenta)` recibe el `idVenta`; las
  tres sobrecargas de `SalesNoteEntityMapper.toEntity` lo exigen. El test
  `toEntity_writes_the_received_sale_identifier` sustituye a `toEntity_writes_zero_idventa`.
- **T3 — Gateway.** `WingestSalesNoteGateway` inyecta `WingestCounterService`; `create` consume
  `nextSalesId("TML")` y `advanceSalesNote(ejercicio, número, "TML")` antes de persistir la
  cabecera; `update` no toca el servicio (`verify(counterService, never())`).
- **T4 — Slice.** `WingestSalesNoteGatewaySliceTest` mockea el servicio de contadores: el
  `newcontador` de `shared/` no pertenece al barrido de entidades del slice de `sales` (`@DataJpaTest`
  barre desde `SalesNoteJpaTestConfiguration`), y la fila real del contador se verifica en
  `shared/` (`WingestCounterServiceIT`).
- **T5 — Documentación.** Este documento, la fila del índice `odd/README.md`, el riesgo R-CTR de
  `sales-note-wingest-gateway` (marcado como cerrado para la cabecera) y la deuda de ADR-026 §3.3.
- **T6 — Verificación.** `./mvnw -pl sales test` → `Tests run: 525, Failures: 0, Errors: 0,
  Skipped: 0` (508 antes de la feature). `./mvnw -pl sales,app test` → `sales` 525 en verde y `app`
  19 en verde con 1 skip (el `ErpBridgeApplicationSmokeTest` preexistente, `@Disabled`). BUILD
  SUCCESS. Revisión nativa respondida `declined` según instrucción del owner.

## Progress

- 2026-11-02 — Feature creada e implementada. `WingestSalesNoteGateway` consume
  `WingestCounterService`: `IDVENTA` se asigna en `create` y `NUMALBCLI` se avanza en `create`.
  `update` conserva el `IDVENTA` persistido. `IDLINEA` quedaba fuera de alcance: se cerró en
  [`sales-note-line-reconciliation`](sales-note-line-reconciliation.md) (2026-11-02, ADR-029).

## Decisions

- **El puerto no cambia.** `create`/`update` siguen devolviendo `void`; el fallo de un contador
  sube como excepción de infraestructura (R-ERR sigue abierta).
- **El mapper exige el `IDVENTA`.** Se elimina la constante `0` de la ruta de alta: el
  identificador asignado por el contador es un dato de entrada del mapper, no un valor por defecto.

## Next step

- Feature posterior: `IDENVLIN` en las líneas del albarán (`IDLINEA` cerrado en
  [`sales-note-line-reconciliation`](sales-note-line-reconciliation.md), 2026-11-02).
- Cerrar R-ERR (modelo de error del puerto) y verificar el DDL real de `albfacca` / `newcontador`
  (R-DDL, R-SER, R-ID).
