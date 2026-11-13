---
id: counter-key-type-segregation
module: shared
title: "Segregación por tipos de las dos familias de contadores Wingest (dominio vs. secuencias técnicas)"
status: closed
updated: 2026-11-09
rf: none
---

# counter-key-type-segregation

## Goal

Cerrar el hallazgo #4 de la auditoría SOLID & DRY: `WingestCounterService`
carece del selector global `erp.adapter` y mezcla las dos familias de
contadores de ADR-026 sobre el mismo tipo (`NewContadorEntityId`), de modo que
un contador de dominio puede usarse en un método de incremento técnico.

El resultado buscado es que **el error sea imposible en compilación**: la clave
de dominio sólo se puede pasar a `ensureAndAdvance` y la clave técnica sólo a
`nextValue` / `nextLineIds`.

## Why

- ADR-026 define dos familias con reglas opuestas:
  - **Contadores de dominio** (`NUMALBCLI`, `NUMALBPRO`, `CODCLI`, `CODPRO`):
    Datom es el dueño del número; el Bridge sólo avanza cuando el número
    entrante es estrictamente mayor.
  - **Secuencias técnicas** (`IDVENTA`, `IDCOMPRA`, `IDENVLIN`, `ACUENREL`,
    `IDLINEA`): nadie envía el número; el Bridge lo asigna con un `+1` atómico.
- Con un único tipo de clave, `ensureAndAdvance` y `nextValue` son
  intercambiables. El propio IT del servicio violaba la regla
  (`ensureAndAdvance` sobre `IDVENTA` y luego `nextValue` sobre la misma clave).
- El componente además no estaba condicionado al selector global
  `erp.adapter`, a diferencia del resto de adaptadores Wingest (ADR-018):
  cambiar de vendor dejaba el contador vivo contra la base equivocada.

## Problem

- `ensureAndAdvance(NewContadorEntityId, long, String)` y
  `nextValue(NewContadorEntityId, String)` comparten el mismo tipo de
  parámetro: la familia no es verificable por el compilador.
- `nextLineIds(String, int)` fija `IDLINEA` por dentro: la clave no aparece en
  la firma.
- `WingestCounterService` es un `@Component` sin `@ConditionalOnProperty`.
- Ocho métodos de conveniencia (`advanceSalesNote`, `advancePurchaseNote`,
  `advanceCustomer`, `advanceProvider`, `nextSalesId`, `nextPurchaseId`,
  `nextShippingLineId`, `nextRelatedAccount`) reproducen la ambigüedad en la
  superficie pública, y cuatro de ellos no tienen ningún llamador.

## Scope

**Dentro de alcance**

- Nuevo paquete `shared/.../wingest/counter/key/` con la jerarquía sellada:
  `WingestCounterKey` (sealed) → `DomainCounterKey`, `TechnicalSequenceKey`.
- `NewContadorEntityId` deja de ser la fábrica semántica: pasa a ser la clave
  física pura (`can`, `eje`, `elemento`).
- `WingestCounterService`: `@ConditionalOnProperty(name = "erp.adapter",
  havingValue = "wingest")` y tres firmas segregadas por familia.
- Adaptación de llamadores: gateways de `sales/` y `purchase/`, sus tests
  unitarios, slice e IT, y el contrato del selector global en `app/`.
- ADR-026 (enmienda) y fila de `AGENTS.md` §2.

**Fuera de alcance**

- El contrato REST con Datom: ningún campo nuevo cruza el boundary.
- El DDL físico real de `newcontador`.
- El motor de auditoría (hallazgo #2), que es otro TASK de la misma auditoría.

## Design

```
WingestCounterKey (sealed interface)
├── DomainCounterKey      → NUMALBCLI, NUMALBPRO, CODCLI, CODPRO
└── TechnicalSequenceKey  → IDVENTA, IDCOMPRA, IDENVLIN, ACUENREL, IDLINEA
```

Firmas del servicio:

```java
void   ensureAndAdvance(DomainCounterKey key, long candidateNumber, String modifiedBy)
long   nextValue(TechnicalSequenceKey key, String modifiedBy)
List<Long> nextLineIds(TechnicalSequenceKey key, int count, String modifiedBy)
```

Los constructores canónicos de las dos implementaciones validan el elemento:
una clave sólo puede nacer con un elemento de su propia familia, se construya
desde donde se construya.

## Tasks

- [x] **T1** — RED: test de contrato que exige la jerarquía sellada, las
      firmas segregadas y las factorías por familia.
- [x] **T2** — `WingestCounterKey`, `DomainCounterKey`,
      `TechnicalSequenceKey`.
- [x] **T3** — `NewContadorEntityId` queda como clave física pura.
- [x] **T4** — `WingestCounterService`: selector global + tres firmas
      segregadas; se retiran los ocho métodos de conveniencia.
- [x] **T5** — Llamadores de `sales/` y `purchase/` adaptados.
- [x] **T6** — Tests de `shared/`, `sales/`, `purchase/` y `app/` adaptados.
- [x] **T7** — Enmienda de ADR-026 y alineación de `AGENTS.md` §2.
- [x] **T8** — `./mvnw verify` del reactor completo en verde.

## Acceptance

- `ensureAndAdvance(DomainCounterKey, ...)` no compila con una
  `TechnicalSequenceKey`, y `nextValue` / `nextLineIds` no compilan con una
  `DomainCounterKey`.
- `WingestCounterService` sólo se registra con `erp.adapter=wingest`.
- La suite completa (`./mvnw verify`, ITs contra SQL Server real vía
  Testcontainers) queda en verde.

## Verification evidence

- **RED** (con la implementación de §2.4 revertida y el contrato nuevo en
  pie): `WingestCounterKeyTest` → `Tests run: 10, Failures: 1, Errors: 3`
  con `NoSuchMethodException` para
  `ensureAndAdvance(DomainCounterKey, long, String)`,
  `nextValue(TechnicalSequenceKey, String)` y
  `nextLineIds(TechnicalSequenceKey, int, String)`; y los tests de llamadores
  fallan en compilación con `incompatible types: DomainCounterKey cannot be
  converted to NewContadorEntityId`. El error de compilación **es** la prueba
  de la segregación.
- **GREEN** `./mvnw -pl shared test -Dtest=WingestCounterKeyTest` →
  `Tests run: 10, Failures: 0, Errors: 0`.
- `./mvnw -pl shared -am verify` → **BUILD SUCCESS**: 1000 tests de surefire,
  51 de failsafe (IT contra SQL Server real vía Testcontainers).
- `./mvnw -pl sales,purchase -am verify` → **BUILD SUCCESS** (unit + IT).
- `./mvnw -pl app -am test` → **BUILD SUCCESS**: 40 tests, incluido
  `ErpAdapterSelectorContractTest` (14) con `WingestCounterService` en la
  lista del contrato del selector global.
- `./mvnw verify` (reactor completo) → **BUILD SUCCESS**, 3 min 22 s: los
  nueve módulos en verde, 0 fallos, 0 errores.

## Notes

- El IT `nextValueContinuesFromANumberPreviouslyAdvancedByDatom` demostraba la
  mezcla de familias sobre la misma clave física: se reescribe
  (`domainCounterAndTechnicalSequenceAreIndependentRows`) porque esa
  combinación ya no es expresable.
- `advanceCustomer` / `advanceProvider` no tienen llamador: la familia de
  dominio conserva esas factorías en `DomainCounterKey`, pero el servicio deja
  de exponer métodos de conveniencia sin uso.
- **Constructor canónico público, no package-private**: JLS 8.10.4 exige que
  el constructor canónico de un `record` tenga al menos la visibilidad del
  `record`, y los registros deben ser públicos porque `sales/` y `purchase/`
  los construyen a través de la frontera de módulo. La protección equivalente
  la aporta la validación del elemento en el constructor: una clave sólo
  puede nacer con un elemento de su propia familia.
- `nextLineIds` ya no está atado a `IDLINEA` (la clave entra en la firma): un
  llamador podría reservar un bloque sobre otra secuencia técnica. Los
  llamadores actuales pasan `TechnicalSequenceKey.forLineId()`.
- `@ConditionalOnProperty` sobre el servicio: los IT de `shared/`, `sales/` y
  `purchase/` lo traen con `@Import(WingestCounterService.class)`, de modo que
  su condición no se evalúa en esos contextos de slice. El enforcement real
  del selector vive en el contexto de `app/` y en el contrato
  `ErpAdapterSelectorContractTest`.
