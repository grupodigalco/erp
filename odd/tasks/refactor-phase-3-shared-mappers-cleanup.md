---
id: refactor-phase-3-shared-mappers-cleanup
module: transversal
title: "Fase 3 — limpieza DRY de mappers Wingest: utilidades canónicas en shared"
status: closed
updated: 2026-10-23
rf: RF-4, RF-5
---

# Feature: refactor-phase-3-shared-mappers-cleanup

## Objective

Resolver de forma quirúrgica las duplicaciones técnicas idénticas detectadas
en la auditoría DRY, consolidando las utilidades Wingest comunes en `shared/`
sin romper el aislamiento de los módulos de negocio (`customer/` y `provider/`
conservan sus DTOs, sus use cases y sus mappers propios).

## Problem

Cuatro incidencias de la auditoría apuntan al mismo patrón: la misma lógica
técnica —no de negocio— vive byte-idéntica en los dos adaptadores Wingest.

| # | Incidencia | Duplicado | Canonical target |
|---|---|---|---|
| 15 | `TrimmedStringConverter` | 3 copias idénticas (customer, provider, shared) | `shared/.../wingest/converter/` |
| 16 | Tabla de códigos de divisa (`coddiv`) | `CurrencyColumnTranslator` (customer) ≡ `ProviderCurrencyColumnTranslator` (provider) | `shared/.../wingest/currency/` |
| 22 | `MappingUtils` (`nz` + `truncate`) | 2 copias idénticas (customer, provider) | `shared/.../erp/mapping/` |
| 26 | `UsupropFormatter` plano de provider | copia huérfana, sin referencias en producción | — (se elimina) |

El patrón "duplicar el adapter vendor-específico" quedó registrado en ADR-015
(§"duplicación en el adapter vendor-específico, sin lift a `shared/`"). Este
feature marca el cambio de criterio para las **utilidades técnicas transversales**
(el contrato de la columna Wingest y los helpers de saneamiento no son política
de negocio por módulo): ADR-021 formaliza el lift a `shared/` manteniendo
intactos los DTOs y los use cases.

## Scope

### In scope

- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/mapping/MappingUtils.java` — nueva, canónica (`truncate`, `nz`).
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/currency/CurrencyColumnCodes.java` — nueva, canónica (tabla `coddiv`: `"   "`/`"002"`/`"003"`).
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/converter/TrimmedStringConverter.java` — ya existía; pasa a ser la única copia.
- Borrado de las copias en `customer/` y `provider/` + actualización de imports.
- Reubicación de los tests canónicos en `shared/src/test/`.
- `docs/architecture/adr/ADR-021-*.md` — nuevo ADR.

### Out of scope (explícito)

- **No** se unifican DTOs ni use cases de negocio: un cliente no es un proveedor.
- **No** se toca el dominio: las utilidades viven en `shared/infrastructure/...` (ADR-002 §5, skill `clean-architecture`).
- **No** se unifican `AddressFormatter`, `CustomerObsintSerializer` ni los translators específicos por módulo (`CifColumnTranslator`, `TipodniColumnResolver`, …) — su contrato es por tabla/columna y por módulo.
- **No** se unifica `UsupropFormatter` (customer) con `ProviderUsupropFormatter` (provider): no estaba en el alcance de la auditoría.

## Constraints

- JAVA_HOME: `/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home` (Java 25 LTS).
- Sin Lombok; sin `@Autowired` por campo; `Result<T,E>` para casos esperados.
- Los imports de `shared/` deben ir en el bloque `com.digalco.erp.shared.*` del fichero.
- Nada de Maven ni de ejecución de tests en esta sesión: la validación la hace el owner en su terminal.

## Tasks

| ID | Task | Route | Status |
|---|---|---|---|
| T1 | Unificar `TrimmedStringConverter` (Incidencia 15) | inline (mecánico, sin diseño pendiente) | ✅ |
| T2 | Centralizar la tabla de divisas (Incidencia 16) | inline (mecánico, sin diseño pendiente) | ✅ |
| T3 | Centralizar `MappingUtils` (Incidencia 22) | inline (mecánico, sin diseño pendiente) | ✅ |
| T4 | Eliminar código muerto en provider (Incidencia 26) | inline (mecánico, sin diseño pendiente) | ✅ |
| T5 | ADR-021 + índice ODD + mirror Engram | inline | ✅ |
| T6 | Verificación por el owner (`./mvnw verify`) | owner | ⏳ |

## Design decisions

1. **Nombre y forma de la tabla de divisas.** Se sigue la convención ya
   existente en `shared/` (`ResidenceTypeColumnCodes`, `TipodniColumnCodes`):
   clase final de constantes con `codeOf(X)` / `typeOf(código)`. Por eso se
   llama `CurrencyColumnCodes` y no `CurrencyColumnTranslator`: la tabla de
   códigos Wingest es un dato, no una traducción por módulo.
2. **Sin wrappers.** Los translators por módulo (`CurrencyColumnTranslator`,
   `ProviderCurrencyColumnTranslator`) se **eliminan** en lugar de convertirse
   en delgados delegadores: un wrapper por módulo reproduce exactamente la
   duplicación que la auditoría quiere cerrar. Los mappers llaman directamente
   a `CurrencyColumnCodes`.
3. **`MappingUtils` en `shared/infrastructure/erp/mapping/`.** Es transversal a
   los dos módulos y no es vendor-específico (helper de strings), por lo que
   vive en `shared/infrastructure/erp/`, hermano de `shared/infrastructure/erp/projection/`.
4. **Tests.** El test canónico de cada utilidad se traslada a `shared/src/test/`.
   Los tests duplicados en `customer/` y `provider/` se eliminan. La cobertura
   de wiring que dependía de clases de módulo (`OthersMapper.resolveCoddiv`)
   se conserva en `customer/` como `OthersMapperCoddivTest`.
5. **Código muerto (T4).** El `UsupropFormatter` plano de `provider/` no lo
   referencia nadie en producción; su test (`mapper/UsupropFormatterTest`) se
   mueve a `mapper/address/ProviderUsupropFormatterTest` para cubrir la clase
   viva (`ProviderUsupropFormatter`), que hasta ahora no tenía test propio.

## Acceptance criteria

| # | Criterio | Evidencia |
|---|---|---|
| 1 | Existe una sola `TrimmedStringConverter` en el repo | `shared/.../wingest/converter/` |
| 2 | Existe una sola tabla de códigos de divisa | `shared/.../wingest/currency/CurrencyColumnCodes.java` |
| 3 | Existe un solo `MappingUtils` | `shared/.../erp/mapping/MappingUtils.java` |
| 4 | `provider/.../mapper/UsupropFormatter.java` (plano) ya no existe | borrado |
| 5 | Ningún DTO ni use case de negocio fusionado | `git diff` no toca `domain/` ni `application/` |
| 6 | Ninguna referencia colgante a las clases eliminadas | `grep` sobre `customer/src`, `provider/src`, `shared/src` → 0 coincidencias |
| 7 | Cobertura de las utilidades canónicas en `shared/src/test/` | `MappingUtilsTest`, `CurrencyColumnCodesTest`, `TrimmedStringConverterTest` (ya existía) |

## Checks

- [x] `grep` de referencias a `customer|provider.infrastructure.erp.wingest.mapper.MappingUtils`, `customer|provider...wingest.converter.TrimmedStringConverter`, `CurrencyColumnTranslator` y `UsupropFormatter` plano → 0 coincidencias en código.
- [x] Cada fichero que usa `MappingUtils` / `CurrencyColumnCodes` / `TrimmedStringConverter` tiene el import correspondiente (verificado por escaneo automático de imports).
- [x] Los imports de `shared/` quedan agrupados en el bloque `com.digalco.erp.shared.*`.
- [x] `./mvnw verify` (owner) — suite completa verde, incluidos los `*IT` con Testcontainers.
- [x] `./mvnw -pl shared,provider,customer test` (owner).

## Progress

- 2026-10-23: T1–T5 implementadas sobre la rama `refactor/phase-3-shared-mappers-cleanup`.
- 2026-10-23: T6 cerrada — el owner compila y valida en su terminal: **todo funcional**. Feature cerrado.
- 2026-10-23: código commiteado por el owner (`ce3ae72` — `refactor(shared): consolidate mapping utilities, currency codes and trim converter (ADR-021)`, merge `489d08b`).

## Next step

Ninguno para este feature. Deuda observada que queda para fases futuras (ADR-021 §3.3):

- `UsupropFormatter` (customer) y `ProviderUsupropFormatter` (provider) siguen siendo implementaciones equivalentes.
- `AddressFormatter` diverge entre los dos módulos (políticas de trim distintas).

## Relevant files

- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/mapping/MappingUtils.java` — nueva, canónica.
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/currency/CurrencyColumnCodes.java` — nueva, canónica.
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/converter/TrimmedStringConverter.java` — canónica (ya existía).
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/erp/mapping/MappingUtilsTest.java` — test canónico.
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/erp/wingest/currency/CurrencyColumnCodesTest.java` — test canónico.
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/others/OthersMapperCoddivTest.java` — wiring `coddiv` conservado en customer.
- `provider/src/test/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/address/ProviderUsupropFormatterTest.java` — test del formatter vivo.
- `docs/architecture/adr/ADR-021-shared-wingest-mapping-utilities.md` — nuevo ADR.
