---
id: task-23-wingest-date-translator
module: transversal
title: "TASK-23: un único traductor canónico de fechas Wingest"
status: closed
updated: 2026-11-10
rf: RF-7, RF-8
---

# Tracking: TASK-23 — un solo traductor de fechas Wingest

> **Scope:** `shared/infrastructure/erp/wingest/mapping/`, los mappers Wingest de fechas de
> `sales/` y `purchase/`, los gateways de auditoría por rango de ambos módulos y los mappers de
> snapshot de auditoría.
> **Reference:** auditoría SOLID & DRY (TASK-23), ADR-021 (utilidades transversales en `shared/`),
> ADR-040 / ADR-045 / ADR-046 (auditoría de consistencia), ADR-054 (política de escala).
> **Out of scope:** las entidades JPA y sus mapeos de columna, los puertos, las reglas de negocio y
> la validación de la fecha de emisión en el borde HTTP.

## Objective

Que **una sola regla** traduzca una fecha de dominio a la columna `datetime` de Wingest y de vuelta,
en los seis módulos que hoy la escriben a mano, sin cambiar el comportamiento observable.

## Problem

### 1. La conversión está escrita a mano en siete sitios

```java
// sales/.../mapper/dates/SalesNoteDatesMapper.java
target.setFecalb(issueDate.atStartOfDay());
target.setFecent(deliveryDate.atStartOfDay());
target.setFecped(orderDate.atStartOfDay());

// sales/.../mapper/line/SalesNoteLineLogisticsMapper.java
target.setFecent(issueDate.atStartOfDay());
target.setFeccad(issueDate.atStartOfDay());
target.setFecgar(issueDate.plusDays(warrantyDays(line)).atStartOfDay());

// purchase/.../mapper/PurchaseNoteEntityMapper.java
LocalDateTime issueDate = note.issueDate().atStartOfDay();
```

Y en sentido inverso, la proyección `LocalDateTime -> LocalDate` estaba escrita a mano en tres
sitios (`SalesNoteDatesMapper`, `SalesNoteLineLogisticsMapper` y
`WingestPurchaseNoteAuditGateway`).

### 2. No existe ninguna ayuda de fecha en `shared/infrastructure/`

`shared/infrastructure/erp/wingest/mapping/` sólo tenía `ContactColumnTranslator`,
`UsupropFormatter`, `AddressFormatter`, `CifColumnTranslator` y `ContactNameFormatter`: ninguna
ayuda de fecha, y el contrato `datetime` de Wingest no tenía un dueño.

### 3. `PurchaseNoteEntityMapper` hace NPE con una fecha de emisión nula

```java
LocalDateTime issueDate = note.issueDate().atStartOfDay();   // NPE si issueDate es null
```

Hoy es inalcanzable desde HTTP porque el mapper de comandos valida la fecha antes, pero cualquier
otro camino de construcción (el bypass de rehidratación) lo haría fallar. Además, las columnas
`FECALB` y `FECPED` son `nullable = false`: escribir `null` las rompería.

### 4. `to.plusDays(1)` desborda con `LocalDate.MAX`

`WingestSalesNoteAuditGateway` y `WingestPurchaseNoteAuditGateway` calculan el límite superior
exclusivo de la ventana por rango como `to.plusDays(1).atStartOfDay()`. Con `to = 9999-12-31`
—un valor que **Datom** envía en la petición de auditoría por lotes— eso lanza
`DateTimeException` y el endpoint devuelve 500.

## Why

- **DRY**: el contrato `datetime` de Wingest es transversal; una sola copia, en `shared/`.
- **Coherencia**: el `atStartOfDay()` del camino de escritura y el `toLocalDate()` del camino de
  lectura son la misma regla escrita dos veces.
- **Robustez**: un rango de auditoría legítimo (hasta 9999-12-31) no puede tumbar el bridge, y una
  fecha de emisión ausente no puede romper una columna no nulable.

## Design decisions

1. **`shared/infrastructure/erp/wingest/mapping/WingestDateTranslator.java`** es el único dueño de
   la conversión: clase final, constructor privado, métodos estáticos, al estilo de sus hermanos.
2. **La conversión NO es un `AttributeConverter` de JPA**: el contrato `datetime` es una propiedad
   de las tablas de Wingest, no del atributo de la entidad. La guarda de DDL de `test-support`
   (`ColumnContract`) exige que una columna `datetime` se mapee como `LocalDateTime`, así que la
   entidad conserva `LocalDateTime` y la conversión es un helper puro.
3. **Regla de nulabilidad**: toda operación es null-safe — un valor ausente se queda ausente, no
   falla. Los mappers de `sales/` ya saltaban la fecha nula (dejando el valor por defecto de la
   entidad) y `PurchaseNoteEntityMapper` adopta **el mismo** comportamiento: una fecha de emisión
   nula no se escribe y no lanza NPE.
4. **Regla del límite superior exclusivo**: `exclusiveUpperBound(d)` es el inicio del día
   siguiente a `d`. El último día representable (`LocalDate.MAX`) no tiene día siguiente, así que el
   límite es el `LocalDateTime` mayor representable (`LocalDateTime.MAX`): la ventana cubre el día
   entero en lugar de desbordar.
5. **Regla del desbordamiento de los días añadidos** (caso de la garantía de línea):
   `toColumn(d, n)` satura en `LocalDate.MAX` (o `LocalDate.MIN` si `n` es negativo) en lugar de
   lanzar `DateTimeException`.
6. **El texto del snapshot** (`toSnapshotText`) devuelve el texto ISO `yyyy-MM-dd` del día; los
   mappers de snapshot siguen devolviendo la cadena literal `"null"` cuando la columna es nula,
   porque ése es el formato del snapshot de auditoría.

## Scope (autorizado)

**Nuevo:**
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/mapping/WingestDateTranslator.java`
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/erp/wingest/mapping/WingestDateTranslatorTest.java`
- este feature document.

**Se modifican:**
- `sales/.../mapper/dates/SalesNoteDatesMapper.java`, `sales/.../mapper/line/SalesNoteLineLogisticsMapper.java`,
  `sales/.../mapper/snapshot/SalesNoteAuditSnapshotMapper.java`, `sales/.../gateway/WingestSalesNoteAuditGateway.java`.
- `purchase/.../mapper/PurchaseNoteEntityMapper.java`, `purchase/.../mapper/snapshot/PurchaseNoteAuditSnapshotMapper.java`,
  `purchase/.../gateway/WingestPurchaseNoteAuditGateway.java`.
- `sales/src/test/.../SalesNoteEntityMapperTest.java`, `sales/src/test/.../SalesNoteLineEntityMapperTest.java`,
  `sales/src/test/.../WingestSalesNoteAuditGatewayTest.java`.
- `purchase/src/test/.../PurchaseNoteEntityMapperTest.java`, `purchase/src/test/.../WingestPurchaseNoteAuditGatewayTest.java`,
  `purchase/src/test/.../WingestPurchaseNoteJpaRepositoryTest.java`.
- `docs/architecture/adr/ADR-021-shared-wingest-mapping-utilities.md` (enmienda), `odd/README.md`.

## Checklist

- [x] T-01 `WingestDateTranslator` creado en `shared/infrastructure/erp/wingest/mapping/`
- [x] T-02 Test canónico del traductor (RED observado antes de la implementación)
- [x] T-03 Camino de escritura de `sales/` (`SalesNoteDatesMapper`, `SalesNoteLineLogisticsMapper`)
- [x] T-04 Camino de lectura de `sales/` (`SalesNoteDatesMapper`, `SalesNoteLineLogisticsMapper`)
- [x] T-05 Camino de escritura de `purchase/` (`PurchaseNoteEntityMapper`) con guarda de nulo
- [x] T-06 Camino de lectura de `purchase/` (`WingestPurchaseNoteAuditGateway`)
- [x] T-07 Límites superior exclusivos de las ventanas por rango de `sales/` y `purchase/`
- [x] T-08 Serialización de los snapshots de auditoría de `sales/` y `purchase/`
- [x] T-09 Test de regresión del rango `LocalDate.MAX` en los dos gateways de auditoría
- [x] T-10 Test de regresión de la fecha de emisión nula en `PurchaseNoteEntityMapper`
- [x] T-11 Tests existentes reescritos contra el traductor (mismo comportamiento, sin debilitar
  ninguna aserción)
- [x] T-12 ADR-021 enmendada con `WingestDateTranslator`
- [x] T-13 Feature document + índice `odd/README.md`

## Acceptance criteria

1. `grep -rn --include="*.java" "atStartOfDay\|toLocalDate()" sales/src/main purchase/src/main shared/src/main`
   devuelve **sólo** el traductor.
2. `WingestDateTranslator.toColumn(d)` → inicio del día de `d`; `null` → `null`.
3. `WingestDateTranslator.toDomain(c)` → día de `c`; `null` → `null`.
4. `WingestDateTranslator.toColumn(d, 30)` → inicio del día de `d + 30`; con `d = LocalDate.MAX`
   no lanza y devuelve `LocalDate.MAX.atStartOfDay()`.
5. `WingestDateTranslator.exclusiveUpperBound(d)` → inicio del día siguiente; con
   `d = LocalDate.MAX` no lanza y devuelve `LocalDateTime.MAX`; `null` → `null`.
6. `WingestDateTranslator.toSnapshotText(c)` → texto ISO `yyyy-MM-dd`; `null` → `null`.
7. Una fecha de emisión nula en `PurchaseNoteEntityMapper` no lanza NPE y no escribe `null` en
   `FECALB`/`FECPED`.
8. Una auditoría por rango con fin `9999-12-31` no lanza en ninguno de los dos gateways.
9. `grep -rn --include="*.java" "AttributeConverter" sales/src purchase/src shared/src` → sin
   resultados nuevos: la conversión sigue siendo un helper puro, no un converter de JPA.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl shared,sales,purchase -am test
./mvnw -pl shared,sales,purchase -am verify
```

## Progress

- [x] T-01 … T-13 (ver checklist).

## Evidencia

### RED

`WingestDateTranslatorTest` escrito antes de la implementación, contra un traductor vacío:

```
Tests run: 11, Failures: 7, Errors: 0, Skipped: 0
WingestDateTranslatorTest.exclusiveUpperBound_covers_the_whole_last_day:74
  expected: +999999999-12-31T23:59:59.999999999 (java.time.LocalDateTime)
   but was: null
WingestDateTranslatorTest.toColumn_widens_a_date_to_the_start_of_the_day:20
  expected: 2026-03-01T00:00 (java.time.LocalDateTime)
   but was: null
```

### GREEN

`./mvnw -pl shared,sales,purchase -am test` → **BUILD SUCCESS**, 0 fallos, 0 errores en los siete
módulos del reactor.

## Next step

1. Revisar si `customer/` y `provider/` escriben alguna columna `datetime` que deba pasar por el
   traductor (fuera de la superficie de esta tarea).
2. Evaluar si el `LocalDateTime.MAX` como límite exclusivo de un rango deserve una aserción
   propia en el IT de SQL Server real (hoy el valor sólo se comprueba en la capa unitaria).

Sin commit: el trabajo queda en el working tree a la espera de la revisión y de la autorización
explícita del usuario para `git commit` (AGENTS.md §9).

## Cierre

- **Verificación completa del reactor**: `./mvnw verify` → **BUILD SUCCESS** en los nueve
  módulos (`test-support`, `shared`, `customer`, `provider`, `catalog`, `sales`, `purchase`,
  `app`), 1492 tests en verde (0 fallos, 0 errores, 0 saltados) y la capa de integración contra
  **SQL Server real** (Testcontainers) en verde.
- **Estado**: `closed` — implementado en el código y cubierto por tests que pasan.
- **Commits**: no se ha hecho ningún commit. El trabajo queda en el working tree a la espera de
  la autorización explícita del usuario para `git commit` (AGENTS.md §9).
