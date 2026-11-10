---
id: task-32-transversal-vo-ownership
module: transversal
title: "`ObservationText` pasa de `shared/` a `sales/`: un VO con un solo consumidor vive en su módulo dueño"
status: closed
updated: 2026-11-10
rf: RF-7
---

# Tracking: TASK-32 — `ObservationText` pasa de `shared/` a `sales/`

> **Context:** `shared/domain/valueobjects/` sostenía un value object con **un solo consumidor**:
> `ObservationText`, usado exclusivamente por `sales/`.
> **Reference:** auditoría SOLID & DRY (TASK-32),
> [ADR-005](../../docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md) §6 (una
> capacidad consumida por ≥ 2 módulos vive en `shared/`),
> [ADR-007](../../docs/architecture/adr/ADR-007-two-path-vo-construction.md) (doble vía de
> construcción), ADR-011 (separación de VOs), skills `clean-architecture` y `vo-construction`.
> **Out of scope:** el resto de candidatos a renombrado o reubicación (`VatRegime` →
> `VatRegimeCode`, `purchase.MonetaryAmount` → `shared.money.Amount`, unificación de los tres VOs
> de "tipo de parte"), que **cambian semántica** o rozan decisiones ya tomadas por el owner; y la
> API pública del VO, que no cambia.

## Objective

Que **`shared/` conserve sólo value objects con más de un consumidor**, y que un VO con un único consumidor viva
en el módulo que lo consume. En concreto: `ObservationText` (y su excepción `InvalidObservationTextException`)
pasan de `shared/domain/valueobjects/text/` a `sales/note/domain/`, sin cambiar ni su API, ni sus invariantes,
ni su construcción de dos vías.

## Problem

### 1. Un VO transversal con un solo consumidor

`ObservationText` fue promovido a `shared/` por el documento `odd/tasks/promote-atomic-vos-to-shared.md`
(2026-10-28), junto con `Exercise` y `ExchangeRate`. La razón era entonces válida para los otros dos —los
consumen `sales` **y** `purchase`—, pero para `ObservationText` no lo era: un barrido de todo el repositorio no
encuentra **ningún** consumidor fuera de `sales/`.

| Tipo | Consumidores | ¿Merece `shared/`? |
|---|---|---|
| `Exercise` | `sales`, `purchase`, `shared` | Sí |
| `ExchangeRate` | `sales`, `purchase` | Sí |
| `ObservationText` | sólo `sales` | **No** |

### 2. Por qué importa

Un VO en `shared/` es un **contrato transversal**: quien lo lee da por hecho que más de un módulo lo consume y
lo mantiene. Cuando en realidad tiene un único dueño, el coste no es técnico —es invisible— pero es real: el
tipo aparece en la documentación de `shared/` y en la superficie pública de un módulo que no lo usa.

La regla de ADR-005 §6 es la que decide: una capacidad consumida por dos o más módulos vive en `shared/`; una
capacidad de un solo módulo vive en ese módulo.

### 3. La excepción también se mueve

`InvalidObservationTextException` es la excepción de dominio que acompaña al invariante del VO. Dejarla en
`shared/domain/exception/` con el VO en `sales/` partiría la invariante de su guardián: el paquete
`shared/…/domain/exception/` es el hogar de la taxonomía canónica de ADR-058, y un VO de `sales/` no debe añadir
una excepción a la taxonomía de otro módulo.

## Scope

| Área tocada | Ruta |
|---|---|
| `shared/domain/valueobjects/text/ObservationText.java` → `sales/note/domain/valueobjects/ObservationText.java` | delegada directa |
| `shared/domain/valueobjects/text/InvalidObservationTextException.java` → `sales/note/domain/exception/InvalidObservationTextException.java` | delegada directa |
| `shared/src/test/…/domain/valueobjects/text/ObservationTextTest.java` → `sales/src/test/…/domain/valueobjects/ObservationTextTest.java` | delegada directa |
| Imports de los ocho ficheros de `sales/` que lo referencian | delegada directa |
| `shared/domain/valueobjects/text/` (paquete vacío) | eliminado |
| API, invariantes y construcción de dos vías del VO | sin cambio (verificado) |

## Checklist

- [x] T-01 Barrido de todo el repositorio: `ObservationText` **sólo** se consume desde `sales/`
- [x] T-02 `ObservationText` movido a `sales/note/domain/valueobjects/ObservationText.java` con
      `git mv`
- [x] T-03 `InvalidObservationTextException` movido a
      `sales/note/domain/exception/InvalidObservationTextException.java` con `git mv`
- [x] T-04 Test unitario `ObservationTextTest` movido con el tipo
- [x] T-05 Imports actualizados en `SalesNoteDtoMapper`, `DocumentObservations`,
      `SalesNoteReferencesMapper` y los tests de `sales/`
- [x] T-06 El paquete `shared/domain/valueobjects/text/` deja de existir
- [x] T-07 Verificado que la API pública, los invariantes y la doble vía de construcción (ADR-007)
      no cambian
- [x] T-08 Verificado que `sales/` no importa el paquete `infrastructure` de ningún módulo
- [x] T-09 `./mvnw test` en verde en los nueve módulos

## Verification

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -o -q test
```

→ **BUILD SUCCESS**, **3480 tests**, 0 fallos, 0 errores, 0 saltados, en los nueve módulos.

Comprobaciones de forma:

```bash
grep -rln "ObservationText" --include="*.java" . | grep -v "/sales/"
# → sin resultados: `sales/` es el único consumidor

ls shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/text
# → el directorio ya no existe
```

## Outcome

**Qué se cerró:** `ObservationText` y su `InvalidObservationTextException` viven ahora en el módulo
que los consume. `shared/domain/valueobjects/text/` ha desaparecido.

| Antes | Después |
|---|---|
| `shared/domain/valueobjects/text/ObservationText.java` | `sales/note/domain/valueobjects/ObservationText.java` |
| `shared/domain/valueobjects/text/InvalidObservationTextException.java` | `sales/note/domain/exception/InvalidObservationTextException.java` |

El movimiento se hizo con `git mv`, de modo que la historia del fichero queda preservada; el test unitario
`ObservationTextTest` se movió con el tipo, al paquete `sales/note/domain/valueobjects/`.

**Lo que NO cambia:** la API pública del VO, sus invariantes y su construcción de dos vías
(ADR-007). `ObservationText` es un VO de texto de observación del albarán de venta: no ganaba nada viviendo en
`shared/`, y la regla de ADR-005 §6 —una capacidad con ≥ 2 consumidores vive en `shared/`— vuelve a cumplirse
sin excepciones.

**Evidencia:** `./mvnw -o -q test` → BUILD SUCCESS, 3480 tests, 0 fallos.

## Deuda

1. **`Exercise` y `ExchangeRate` siguen en `shared/`** porque los consumen `sales` y `purchase`:
   en su caso la colocación es correcta. **No es deuda.**
2. Los **demás candidatos** a reubicación (`VatRegime` → `VatRegimeCode`, `purchase.MonetaryAmount`
   → `shared.money.Amount`, unificación de los tres VOs de "tipo de parte") siguen fuera: cambian
   semántica o rozan decisiones ya tomadas por el owner. **Sigue vigente.**
