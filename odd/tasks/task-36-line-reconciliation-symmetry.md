---
id: task-36-line-reconciliation-symmetry
module: transversal
title: "Reconciliación de líneas: la duplicación entre `sales` y `purchase` se declara deliberada y se protege con un guard"
status: closed
updated: 2026-11-10
rf: RF-7, RF-8
---

# Tracking: TASK-36 — reconciliación de líneas: duplicación deliberada y guard de simetría

> **Context:** `WingestSalesNoteGateway` y `WingestPurchaseNoteGateway` contienen una copia 1:1 del
> bloque de reconciliación de líneas, desplazada exactamente 16 líneas.
> **Reference:** auditoría SOLID & DRY (TASK-36),
> [ADR-029](../../docs/architecture/adr/ADR-029-reserva-bloque-idlinea-reconciliacion-lineas-albaran.md)
> §5.1 E1 (el alcance se amplía a `purchase/` y la duplicación se declara deliberada),
> [ADR-026](../../docs/architecture/adr/ADR-026-dualidad-contadores-wingest.md) (la familia de
> contadores técnicos: `TechnicalSequenceKey.forLineId()`),
> [ADR-057](../../docs/architecture/adr/ADR-057-demarcacion-transaccional-y-logging-en-los-adaptadores-erp.md)
> §2.2 (la demarcación transaccional por método pertenece al adaptador), ADR-049.
> **Out of scope:** la extracción del bloque a `shared/` (que se descarta por escrito), la
> unificación de las entidades de línea de los dos módulos, y la política de claves de línea.

## Objective

Que la duplicación del bloque de reconciliación de líneas sea **deliberada y documentada**, en lugar de un
defecto silencioso. En concreto: ADR-029 amplía su alcance a `purchase/` y declara la duplicación como decisión
consciente, y un **guard de simetría** en `test-support/` falla en el build cuando los dos lados dejan de
coincidir.

## Problem

### 1. Una copia 1:1 sin cobertura documental

El bloque de reconciliación de `WingestSalesNoteGateway` (que arranca en `reconcileLines`, línea
211) y el de `WingestPurchaseNoteGateway` (línea 195) son el mismo código desplazado **16 líneas**.
El servicio de contadores ya estaba unificado (`WingestCounterService.nextLineIds` es una única instancia para
los dos módulos), pero el bloque de reconciliación está tipado contra las entidades de línea de cada módulo.

ADR-029 cubría sólo `sales/`: su tabla de trazabilidad no mencionaba `purchase/`, que implementa las mismas
reglas sin cobertura. El defecto real no era la duplicación: era la **ausencia de trazabilidad**.

### 2. Por qué no se extrae a `shared/`

- Las entidades de línea viven en **módulos, paquetes y tablas distintos** (`albfacli` frente a `albfaclp`) y **no comparten supertipo**.
- Un motor compartido necesitaría un **SPI genérico** que volvería a codificar el conocimiento de `IDRECNO` / `IDLINEA` que la extracción pretende centralizar.
- La demarcación transaccional **por método** pertenece al adaptador (ADR-057 §2.2): un helper compartido la destruiría.

### 3. La duplicación, sin guard, se pudre

Sin protección, la copia puede divergir en silencio: un cambio en `sales` que nadie replica en `purchase` deja dos albaranes con reglas de reconciliación distintas — un fallo de datos difícil de detectar, precisamente porque el código es idéntico en apariencia.

## Scope

| Área tocada | Ruta |
|---|---|
| `test-support/src/main/java/com/digalco/erp/testsupport/architecture/LineReconciliationSymmetryScanner.java` (nuevo) | delegada directa |
| `test-support/src/test/java/com/digalco/erp/testsupport/architecture/LineReconciliationSymmetryScannerTest.java` (nuevo) | delegada directa |
| `ADR-029` §5.1 E1 — alcance, trazabilidad y decisión | delegada directa |
| `WingestSalesNoteGateway` y `WingestPurchaseNoteGateway` | sin cambio de comportamiento (verificado) |
| `shared/` — motor de reconciliación compartido | descartado por escrito (no existe) |

## Checklist

- [x] T-01 Confirmado que los dos bloques son copias 1:1 desplazadas 16 líneas
- [x] T-02 Confirmado que las entidades de línea no comparten supertipo y viven en tablas
      distintas (`albfacli` / `albfaclp`)
- [x] T-03 Decidido **mantener** la duplicación y documentarla como decisión consciente
- [x] T-04 Creado `LineReconciliationSymmetryScanner` en `test-support/`: comprueba que los dos
      gateways declaran los **nueve** helpers de reconciliación
      (`reconcileLines`, `indexByLineNumber`, `removedLines`, `addedLines`, `reconciledLines`,
      `reserveLineIds`, `lineEntities`, `lineNumber`, `verifyReconciledLines`)
- [x] T-05 El scanner comprueba que la reserva del bloque `IDLINEA` pasa por
      `TechnicalSequenceKey.forLineId()` en los dos lados (ADR-026)
- [x] T-06 El scanner comprueba que las líneas eliminadas se borran **una a una**
      (`deleteAll(removed)`, nunca `deleteAllInBatch`) y que las líneas se emparejan por `NUMLIN`
- [x] T-07 Un fichero, un método o una señal ausente es una **violación**, nunca una excepción
- [x] T-08 ADR-029 §5.1 E1 redactada (alcance, trazabilidad y decisión)
- [x] T-09 RED observado: rotando un helper en `sales` y cambiando la clave del contador en
      `purchase`, el guard falla; ambas roturas se revirtieron
- [x] T-10 `./mvnw test` en verde en los nueve módulos

## Verification

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -o -q test
```

→ **BUILD SUCCESS**, **3487 tests**, 0 fallos, 0 errores, 0 saltados, en los nueve módulos (`test-support` 73,
`shared` 1142, `customer` 512, `provider` 482, `catalog` 156, `sales` 822, `purchase` 202, `app` 98).

**RED observado** (deliberadamente, y revertido): al renombrar un helper de un lado y al cambiar
la clave del contador en el otro, el guard `LineReconciliationSymmetryScannerTest` falla con la violación
correspondiente (`verifyReconciledLines` ausente, `TechnicalSequenceKey.forLineId()` distinto). Las dos roturas
se revirtieron y el guard vuelve a estar en verde.

## Outcome

**Qué se cerró:** la duplicación del bloque de reconciliación de líneas entre `sales` y `purchase`
queda **declarada deliberada** y **protegida por un guard**.

**La decisión.** El bloque se conserva duplicado por las tres razones de la sección *Problem* (entidades de línea sin supertipo compartido, SPI genérico que re-codificaría `IDRECNO` / `IDLINEA`, y demarcación transaccional por método del adaptador), todas escritas en ADR-029 §5.1 E1.

**El guard.** `test-support/src/main/java/com/digalco/erp/testsupport/architecture/LineReconciliationSymmetryScanner.java`
es estático y sin efectos: lee los dos gateways y devuelve la lista de violaciones (vacía cuando los dos bloques
concuerdan). Comprueba:

- que **los dos** gateways declaren los **nueve** helpers de reconciliación (`reconcileLines`,
  `indexByLineNumber`, `removedLines`, `addedLines`, `reconciledLines`, `reserveLineIds`,
  `lineEntities`, `lineNumber`, `verifyReconciledLines`), y que ninguno declare un helper que el
  otro no tenga;
- que la reserva del bloque `IDLINEA` pase por `TechnicalSequenceKey.forLineId()` en los dos
  lados (ADR-026);
- que las líneas eliminadas se borren **una a una** (`deleteAll(removed)`) y **nunca** en bloque
  (`deleteAllInBatch`);
- que las líneas se emparejen por `NUMLIN`.

Un fichero ausente, un método ausente o una señal ausente es una **violación**, no una excepción: el guard nunca
falla con un `RuntimeException` no controlado.

Su test, `LineReconciliationSymmetryScannerTest`, cubre seis casos: la simetría real de los dos gateways del repositorio, la clave de contador equivocada, el borrado en bloque, el emparejamiento por `IDLINEA` en vez de `NUMLIN`, un helper ausente y un gateway inexistente.

**Evidencia:** `./mvnw -o -q test` → BUILD SUCCESS, 3487 tests, 0 fallos.

## Deuda

1. **La duplicación sigue existiendo.** Está declarada y protegida, no eliminada: el coste
   (dos copias que mantener) se acepta a cambio de no inventar un SPI genérico. **Decisión
   vigente, no deuda accidental.**
2. **La tabla de trazabilidad de ADR-029** cubre ahora los dos módulos, pero el guard compara la **forma** del bloque, no su **resultado**: una divergencia semántica sutil no la detectaría. **Sigue vigente.**
