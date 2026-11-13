---
id: task-31-mapper-naming-convention
module: transversal
title: "Vocabulario canónico de nombres en mappers y traductores"
status: closed
updated: 2026-11-10
rf: RF-1, RF-2, RF-3, RF-4, RF-5, RF-6, RF-7, RF-8
---

# Tracking: TASK-31 — vocabulario canónico de nombres en mappers y traductores

> **Context:** ~106 mappers, traductores y resolvedores de los nueve módulos. El 80 % ya usaba
> `toDomain` / `toEntity` / `toDto`, pero la regla **no estaba escrita en ninguna parte**: era un
> hábito, no una convención.
> **Reference:** auditoría SOLID & DRY (TASK-31),
> [ADR-060](../../docs/architecture/adr/ADR-060-convencion-nombres-mappers-y-traductores.md)
> (nuevo — vocabulario canónico), ADR-008 (naming de gateways), ADR-010 (sub-paquetes de mapper
> por fase), ADR-021 (traductores canónicos de `shared/`), ADR-023 (una proyección no es un tipo
> de dominio), ADR-037 (notación del ejercicio), skills `clean-architecture` y `tdd-strict`.
> **Out of scope:** los **traductores canónicos** de `shared/infrastructure/erp/wingest/`, cuyo
> vocabulario nombra la columna concreta que traduce; los nombres que no son de mapper
> (`resolveTaxInvestment`, un predicado; `toStoredExercise`, la normalización de ADR-037); y el
> comportamiento de cualquier conversión, que no cambia.

## Objective

Que **el nombre de un método de mapper diga su dirección sin abrir el cuerpo**. En concreto: un vocabulario
cerrado y escrito (`toDomain`, `toEntity`, `updateEntity`, `toDto`, `toCommand`, `toProjection`, `toSnapshot`,
`toColumn`) en ADR-060, aplicado a la cola residual de nombres `resolve*`, `lineNumber` y `getTpciva` de
`customer/`, `provider/`, `sales/` y `purchase/`.

## Problem

### 1. La cola residual

De los ~106 mappers del bridge, 87 ya usaban `toDomain` / `toEntity` / `toDto`. Los que quedaban fuera:

| Nombre | Módulos | Qué hacía en realidad |
|---|---|---|
| `resolveCif`, `resolveTipcli`, `resolveCoddiv` | `customer`, `provider` | conversión dominio ↔ columna |
| `resolveRegistrationDate`, `resolveNotes` | `customer`, `provider` | columna → dominio |
| `resolve`, `resolveActivity` | `customer` | conversión dominio ↔ columna |
| `resolveCountry`, `resolveCountryCode` | `customer`, `provider` | columna → dominio |
| `lineNumber` | `sales`, `purchase` | dominio → columna (`NUMLIN`) |
| `getTpciva` | `sales` | lectura de un valor de una entidad |

`resolve*` significa "averiguar el valor", no "convertir el valor": el lector tiene que abrir el cuerpo para
saber en qué dirección convierte. Ése es el defecto.

### 2. Tres familias que NO son desviación

- **`updateEntity`** — la reescritura de una entidad **existente** que conserva su clave natural,
  su estado de facturación y sus identificadores técnicos: es otra operación, con otras invariantes
  (ADR-009, ADR-032, ADR-040).
- **`toProjection`** — la salida a un contrato de **datos de referencia**, que por ADR-023 no es un
  tipo de dominio: `toDomain` mentiria.
- **`toSnapshot`** — la salida a la **instantánea comparable** de la auditoría (ADR-045), que
  tampoco es un tipo de dominio.

### 3. Los traductores canónicos de `shared/` tienen un vocabulario propio

`PaymentConditionsColumnTranslator` expone `numberOfPaymentsColumn`, `intervalDaysColumn`; `VatRegimeColumnTranslator` expone `toVatTypeColumn` y `toRegivaColumn`. Son **más ricos** que `toColumn` a propósito: cada método traduce una columna concreta de Wingest, no "una columna".

## Scope

| Área tocada | Ruta |
|---|---|
| `customer/…/erp/wingest/mapper/` — `ColumnResolvers`, `OthersMapper`, `IdentificationMapper`, `CustomerAddressMapper`, `CommercialMapper`, `TipcliColumnResolver`, `TipporColumnResolver`, `CountryColumnResolver` | delegada directa |
| `provider/…/erp/wingest/mapper/` — `ProviderColumnResolvers`, `ProviderEntityMapper`, `ProviderAddressMapper`, `ProviderIdentificationMapper`, `ProviderOthersMapper` | delegada directa |
| `sales/…/mapper/line/SalesNoteLineIdentificationMapper.java`, `sales/…/mapper/tax/SalesNoteTaxConfigurationMapper.java`, `purchase/…/mapper/line/PurchaseNoteLineIdentificationMapper.java` | delegada directa |
| Tests homónimos de los cuatro módulos; `ADR-060` (nuevo) y la fila de §3 de `AGENTS.md` | delegada directa |
| `shared/infrastructure/erp/wingest/` — traductores canónicos | sin cambio (verificado) |

## Checklist

- [x] T-01 Inventariados los ~106 mappers del bridge y clasificados los 87 que ya seguían la
      convención
- [x] T-02 Redactada ADR-060 con el vocabulario canónico cerrado y su justificación
- [x] T-03 `resolveCif`, `resolveCoddiv`, `resolveTipcli` y `resolve` → `toColumn` (`customer`,
      `provider`, `CommercialMapper`, `TipcliColumnResolver`, `TipporColumnResolver`)
- [x] T-04 `resolveRegistrationDate` → `toDomainRegistrationDate`; `resolveNotes` → `toDomainNotes`
      (`customer` y `provider`)
- [x] T-05 `resolveCountryCode` / `resolveCountry` → `toDomain` (`customer`) y `toDomainCountry`
      (`provider`); `resolveActivity` → `toDomain`
- [x] T-06 `lineNumber` → `toColumnNumber` en los mappers de identificación de línea de `sales` y
      de `purchase` (mapean una línea de **dominio** a la columna `NUMLIN`)
- [x] T-07 `getTpciva` → `toDomainTaxPercentage`
- [x] T-08 Verificado que `updateEntity`, `toProjection`, `toSnapshot`, los traductores canónicos
      de `shared/`, `resolveTaxInvestment` (predicado) y `toStoredExercise` (ADR-037) conservan su
      nombre
- [x] T-09 Actualizados los tests homónimos de los cuatro módulos
- [x] T-10 `AGENTS.md` §3 recoge el vocabulario canónico
- [x] T-11 `./mvnw test` en verde en los nueve módulos

## Verification

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -o -q test
```

→ **BUILD SUCCESS**, **3474 tests**, 0 fallos, 0 errores, 0 saltados, en los nueve módulos.

Comprobación de forma:

```bash
grep -rn "resolveCif\|resolveTipcli\|resolveCoddiv\|resolveRegistrationDate\|resolveNotes\|resolveCountry\|resolveActivity" \
  --include="*.java" customer/src/main provider/src/main sales/src/main purchase/src/main
# → sin resultados: ningún mapper de producción usa ya el verbo `resolve*`
```

## Outcome

**Qué se cerró:** el vocabulario canónico quedó **escrito** en ADR-060 y aplicado a la cola
residual.

| Dirección | Verbo canónico |
|---|---|
| entidad → dominio / DTO → dominio | `toDomain` |
| dominio / aplicación → entidad | `toEntity` |
| reescritura de una entidad existente | `updateEntity` |
| dominio → DTO | `toDto` |
| payload → comando | `toCommand` |
| entidad → proyección de datos de referencia | `toProjection` (ADR-023) |
| entidad → instantánea de auditoría | `toSnapshot` (ADR-045) |
| dominio → columna física | `toColumn` |
| columna física → dominio | `toDomain` |

**Renombrados:** `resolveCif`, `resolveCoddiv`, `resolveTipcli` y `resolve` → `toColumn`;
`resolveRegistrationDate` → `toDomainRegistrationDate`; `resolveNotes` → `toDomainNotes`; `resolveCountryCode` /
`resolveCountry` → `toDomain` (en `customer`) y `toDomainCountry` (en `provider`); `resolveActivity` →
`toDomain`; `lineNumber` → `toColumnNumber` (en `SalesNoteLineIdentificationMapper` y
`PurchaseNoteLineIdentificationMapper`); `getTpciva` → `toDomainTaxPercentage` (en
`SalesNoteTaxConfigurationMapper`).

Los sufijos calificados (`toDomainRegistrationDate`, `toDomainNotes`, `toDomainCountry`, `toColumnNumber`) son
necesarios porque **Java no sobrecarga por tipo de retorno** y varios mappers ya tienen un `toDomain(...)` para
la otra dirección.

**No renombrados, y por qué:** `updateEntity` (operación distinta, ADR-009/032/040), `toProjection`
(ADR-023), `toSnapshot` (ADR-045), `resolveTaxInvestment` (es un predicado, no un mapper), `toStoredExercise` /
`toDomainExercise` (normalización documentada por ADR-037) y todos los traductores canónicos de
`shared/infrastructure/erp/wingest/` (ADR-021/027/028/042/043).

**Miembros muertos retirados** (la copia del *facade* de `customer/…/ColumnResolvers.java` no tenía
punto de llamada; el barrido completo está consolidado en TASK-38): `resolveTipcli`, `resolveTipivacli`,
`resolveTaxInvestment`, `resolveGroupCode`, `resolveVatRegime` y `resolveWithholdings`.

**Evidencia:** `./mvnw -o -q test` → BUILD SUCCESS, 3474 tests, 0 fallos.

## Deuda

1. **`toDomain` y `toColumn` conviven en clases que hacen las dos direcciones**: Java no sobrecarga
   por tipo de retorno, de modo que el nombre canónico necesita sufijos calificados. Es una
   limitación del lenguaje, no un residuo de la convención. **Sigue vigente.**
2. Los **traductores canónicos de `shared/`** siguen con un vocabulario más rico que el canónico:
   es deliberado, pero significa que la convención tiene dos niveles. **Vigente por decisión de
   ADR-060 §2.4 D4.**
