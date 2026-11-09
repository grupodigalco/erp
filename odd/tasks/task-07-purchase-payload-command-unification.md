---
id: task-07-purchase-payload-command-unification
module: purchase
title: "TASK-07: unificar los payloads y commands duplicados de sync y auditoría del albarán de compra"
status: closed
updated: 2026-11-09
rf: RF-8, RF-8d
---

# Tracking: TASK-07 — unificación de payloads y commands del albarán de compra (sync ↔ auditoría)

> **Scope:** `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http/dto/`,
> `purchase/src/main/java/com/digalco/erp/purchase/application/dto/`,
> `purchase/src/main/java/com/digalco/erp/purchase/application/mapper/`,
> `purchase/src/main/java/com/digalco/erp/purchase/application/usecase/`
> (+ sus tests).
> **Reference:** auditoría SOLID & DRY (TASK-07), ADR-007 (las dos vías de construcción),
> ADR-045 §2.10 (el agregado se construye con bypass en la auditoría), ADR-035 (patrón de
> rehidratado canónico).
> **Out of scope:** el contrato REST de Datom (mismos campos, misma forma), la lógica de
> auditoría (`shared/application/audit/`), el read path del ERP, y el agregado `PurchaseNote`
> (su invariante no cambia).

## Objective

Cerrar la duplicación **accidental** entre el flujo de **sincronización** y el flujo de
**auditoría** del albarán de compra: cuatro pares de records byte-idénticos y un mapper con
dos ramas de construcción del mismo agregado.

La diferencia real entre ambos flujos es **una sola decisión**: cómo se construye el
agregado `PurchaseNote`. El sync lo construye con la factoría validada (una base imponible
que no cuadra con la suma de las líneas es un payload a rechazar); la auditoría lo construye
con el bypass canónico (esa misma discrepancia es un hecho a **reportar**, no a rechazar).
Esa decisión pasa a ser explícita y viaja como parámetro; los payloads dejan de estar
duplicados.

## Problem

Cuatro pares de records, con la **misma forma de campo** y la **misma lógica de mapeo**:

| # | Par duplicado | DTO HTTP | Command de aplicación | Diferencia real |
|---|---|---|---|---|
| 1 | Cabecera | `SyncPurchaseNoteRequest` / `AuditPurchaseNoteRequest` | `SyncPurchaseNoteCommand` / `AuditPurchaseNoteCommand` | sólo el nombre del tipo y la descripción `@Schema` del record |
| 2 | Línea | `SyncPurchaseNoteLineRequest` / `AuditPurchaseNoteLineRequest` | `SyncPurchaseNoteLineCommand` / `AuditPurchaseNoteLineCommand` | sólo el nombre del tipo y la descripción `@Schema` del record |

Y en `PurchaseNoteCommandMapper`, dos overloads privados de `toDomain(line)` con cuerpo
**byte-idéntico**, más dos ramas de `toDomain(command)` que sólo difieren en la construcción
del agregado.

La duplicación no es estructural ni intencionada: `sales/` ya resolvió el mismo problema
con un único `SalesNoteDto` compartido por el sync y la auditoría. En `purchase/` la
separación nació de una extracción DRY del mapper de sync
(`odd/tasks/purchase-audit-single-purchase-note.md`), que arrastró los DTOs con ella.

## Why

- Ocho tipos para dos payloads: cada cambio de contrato (un campo nuevo, una regla de
  validación) hay que replicarlo en el par Sync/Audit, y basta con olvidar uno para que
  sync y auditoría diverjan en silencio.
- El nombre del tipo (`Sync*` vs `Audit*`) **codifica el flujo**, no el contenido: el
  contenido es el mismo albarán de compra. El flujo es un **uso** del payload, no su
  identidad.
- La diferencia de construcción estaba escondida en **dos overloads** del mismo método
  (`toDomain(SyncPurchaseNoteCommand)` vs `toDomain(AuditPurchaseNoteCommand)`), lo que
  hace que leer el mapper no diga qué regla aplica cada flujo.

## Design decisions

1. **Un DTO HTTP canónico y un command canónico.** `PurchaseNoteRequest` /
   `PurchaseNoteLineRequest` (HTTP) y `PurchaseNoteCommand` /
   `PurchaseNoteLineCommand` (aplicación). Los 8 tipos duplicados se borran.

2. **La política de construcción es explícita y viaja como parámetro.** El mapper expone
   `PurchaseNoteCommandMapper.toDomain(command, Construction)` con
   `Construction { VALIDATED, BYPASS }`:
   - `VALIDATED` → `PurchaseNote.create(...)` (factoría validada, ADR-007 §3.1).
   - `BYPASS` → `new PurchaseNote(...)` (**constructor canónico de bypass**, ADR-007 §3.1).

   > **Corrección de una premisa del enunciado de la tarea.** El enunciado pedía
   > `PurchaseNote.ofBypass(...)`. **Ese método no existe y no se crea**: ADR-007 §3.1 y la
   > skill `vo-construction` §1 prohíben explícitamente un *tercer* camino de construcción
   > ("❌ A third factory like `X.fromStorage(...)`, `X.rehydrate(...)`, `X.unsafe(...)`, or
   > `X.bypass(...)` — the canonical constructor IS the bypass; adding aliases is
   > over-decoration"). El bypass es el constructor público vacío del agregado, que ya es
   > lo que usa la auditoría hoy (ADR-045 §2.10).

3. **La política la declara el use case que es dueño del flujo.** `SyncPurchaseNoteUseCase`
   pasa `VALIDATED`; `AuditPurchaseNoteUseCase` y `AuditPurchaseNoteBatchUseCase` pasan
   `BYPASS`. No se deduce del tipo del command (que ya no distingue el flujo) ni se oculta
   dentro del mapper.

4. **La guarda de `issueDate` nulo se mantiene y unifica su mensaje.** Hoy la auditoría la
   lanza a mano (`"purchase note issueDate must not be null"`) y el sync la lanza
   `PurchaseNote.create(...)` con **el mismo texto**. La guarda sube al mapper, antes del
   `switch`, y conserva el texto: el status HTTP observable no cambia (sync → 422
   `validation` vía `PurchaseNoteSyncError.DomainValidationError`; auditoría → 400
   `validation`).

5. **La diferencia de `PurchaseNote.create` que la auditoría tolera se preserva tal cual:**
   - `create` rechaza `lines` vacío y base imponible ≠ suma de las líneas → el sync
     devuelve 422 `validation`.
   - el bypass las tolera → la auditoría las reporta como discrepancia.
   No se toca `PurchaseNote` ni sus invariantes.

6. **Los `@Schema` se unifican en una sola descripción.** El record canónico lleva
   `"Datos del albarán de compra"`; la descripción específica de cada endpoint sigue
   viviendo en el `@Operation` del controller, que es donde el consumidor la lee. El
   `example` de `subtotal` se unifica en `"10.00"`.

7. **El contrato REST no cambia:** mismos campos, mismos nombres, mismos tipos, mismas
   validaciones `@NotNull`/`@Valid`/`@JsonFormat`. Sólo cambia la documentación OpenAPI
   generada (descripción del record y un `example`).

## Scope (autorizado)

**Nuevo en `purchase/`:**
- `purchase/.../infrastructure/http/dto/PurchaseNoteRequest.java`
- `purchase/.../infrastructure/http/dto/PurchaseNoteLineRequest.java`
- `purchase/.../application/dto/PurchaseNoteCommand.java`
- `purchase/.../application/dto/PurchaseNoteLineCommand.java`

**Se borran:**
- `purchase/.../infrastructure/http/dto/SyncPurchaseNoteRequest.java`
- `purchase/.../infrastructure/http/dto/SyncPurchaseNoteLineRequest.java`
- `purchase/.../infrastructure/http/dto/AuditPurchaseNoteRequest.java`
- `purchase/.../infrastructure/http/dto/AuditPurchaseNoteLineRequest.java`
- `purchase/.../application/dto/SyncPurchaseNoteCommand.java`
- `purchase/.../application/dto/SyncPurchaseNoteLineCommand.java`
- `purchase/.../application/dto/AuditPurchaseNoteCommand.java`
- `purchase/.../application/dto/AuditPurchaseNoteLineCommand.java`

**Se modifican:**
- `purchase/.../application/mapper/PurchaseNoteCommandMapper.java` (política `Construction`,
  un único `toDomain(line)`).
- `purchase/.../application/usecase/SyncPurchaseNoteUseCase.java`
- `purchase/.../application/usecase/AuditPurchaseNoteUseCase.java`
- `purchase/.../application/usecase/AuditPurchaseNoteBatchUseCase.java`
- `purchase/.../application/dto/AuditPurchaseNoteBatchCommand.java` (`notes` →
  `List<PurchaseNoteCommand>`).
- `purchase/.../infrastructure/http/dto/AuditPurchaseNoteBatchRequest.java` (`notes` →
  `List<PurchaseNoteRequest>`).
- `purchase/.../infrastructure/http/controller/PurchaseNoteSyncController.java`
- `purchase/.../infrastructure/http/controller/PurchaseNoteAuditController.java`
- los tests de `purchase/` que referencien los 8 tipos borrados.

## Checklist

- [ ] T-01 Mapeo de los 8 tipos duplicados y de sus consumidores
- [ ] T-02 Feature document + espejo en Engram
- [ ] T-03 DTOs y commands canónicos (RED → GREEN sobre los tests existentes migrados)
- [ ] T-04 `PurchaseNoteCommandMapper` con la política `Construction` explícita
- [ ] T-05 Use cases: sync `VALIDATED`, auditoría y batch `BYPASS`
- [ ] T-06 Controllers y DTO batch migrados
- [ ] T-07 Tests de `purchase/` migrados y en verde
- [ ] T-08 Feature document en `status: closed` + índice `odd/README.md` actualizado

## Acceptance criteria

1. Los 8 ficheros borrados no existen; `grep` de `SyncPurchaseNoteCommand`,
   `AuditPurchaseNoteCommand`, `SyncPurchaseNoteLineCommand`, `AuditPurchaseNoteLineCommand`,
   `SyncPurchaseNoteRequest`, `AuditPurchaseNoteRequest`, `SyncPurchaseNoteLineRequest` y
   `AuditPurchaseNoteLineRequest` sobre `purchase/` → sin resultados.
2. Quedan exactamente 4 tipos de payload: `PurchaseNoteRequest`, `PurchaseNoteLineRequest`,
   `PurchaseNoteCommand`, `PurchaseNoteLineCommand`.
3. `PurchaseNoteCommandMapper` tiene **una** firma `toDomain(PurchaseNoteCommand, Construction)`
   y **un** `toDomain(line)` privado.
4. `PurchaseNote` se construye con `create(...)` en el sync y con `new PurchaseNote(...)` en
   la auditoría (bypass canónico, ADR-007). No existe ningún `ofBypass` en el repositorio.
5. Comportamiento observable idéntico: mismo status HTTP, mismo `error`, mismo `message`
   (incluido `"purchase note issueDate must not be null"`), mismo cuerpo de respuesta.
6. El contrato REST con Datom no cambia (mismos campos y validaciones).
7. `./mvnw -pl purchase test` en verde.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl purchase test
```

## Progress

- [x] T-01 Mapeo de los 8 tipos duplicados y de sus consumidores — los 8 tipos sólo se usaban
  dentro de `purchase/` (nada fuera del módulo los referencia).
- [x] T-02 Feature document + espejo en Engram
- [x] T-03 DTOs y commands canónicos (`PurchaseNoteRequest`, `PurchaseNoteLineRequest`,
  `PurchaseNoteCommand`, `PurchaseNoteLineCommand`); los 8 duplicados borrados.
- [x] T-04 `PurchaseNoteCommandMapper` con `Construction { VALIDATED, BYPASS }` y un único
  `toDomain(line)` privado.
- [x] T-05 Use cases: sync `VALIDATED`, auditoría y batch `BYPASS`.
- [x] T-06 Controllers y DTO batch migrados (`AuditPurchaseNoteBatchRequest.notes` →
  `List<PurchaseNoteRequest>`, `AuditPurchaseNoteBatchCommand.notes` →
  `List<PurchaseNoteCommand>`).
- [x] T-07 Tests de `purchase/` migrados y en verde (180 tests, con los 3 tests de orden de excepciones).
- [x] T-08 Feature document en `status: closed` + índice `odd/README.md` actualizado —cerrado por el
  orquestador tras la verificación del reactor completo.

## Evidencia

**RED (tests migrados antes que la producción):**

```
./mvnw -pl purchase test-compile
[ERROR] .../PurchaseNoteSyncControllerTest.java:[108,57] cannot find symbol
[ERROR]   symbol:   class PurchaseNoteCommand
[ERROR] .../PurchaseNoteSyncControllerTest.java:[282,50] cannot find symbol
[ERROR]   symbol:   class PurchaseNoteCommand
[ERROR] -> [Help 1] ... MojoFailureException
```

**GREEN:**

```
./mvnw -pl purchase test
[INFO] Tests run: 174, Failures: 0, Errors: 0, Skipped: 0   (tras la migración)
[INFO] BUILD SUCCESS
```

**GREEN final (con el test nuevo del mapper):**

```
./mvnw -pl purchase test
[INFO] Tests run: 177, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

**Compilación de todo el reactor (ningún módulo fuera de `purchase/` usaba los tipos borrados):**

```
./mvnw -q -DskipTests compile
compile exit=0
```

**Criterios de aceptación verificados:**

```
$ grep -rn 'SyncPurchaseNoteCommand\|AuditPurchaseNoteCommand\|SyncPurchaseNoteLineCommand\|\
AuditPurchaseNoteLineCommand\|SyncPurchaseNoteRequest\|AuditPurchaseNoteRequest\|\
SyncPurchaseNoteLineRequest\|AuditPurchaseNoteLineRequest' purchase/src
exit=1   (sin resultados)

$ grep -rn --include='*.java' 'ofBypass' .          (sin resultados)

$ grep -n 'toDomain' .../application/mapper/PurchaseNoteCommandMapper.java
29:    public static PurchaseNote toDomain(PurchaseNoteCommand command, Construction construction) {
42:                    command.lines().stream().map(PurchaseNoteCommandMapper::toDomain).toList());
51:                    command.lines().stream().map(PurchaseNoteCommandMapper::toDomain).toList());
57:    private static PurchaseNoteLine toDomain(PurchaseNoteLineCommand line) {
```

Tipos de payload que quedan: `PurchaseNoteRequest`, `PurchaseNoteLineRequest` (HTTP) y
`PurchaseNoteCommand`, `PurchaseNoteLineCommand` (aplicación).

**Comportamiento observable preservado:**

- El sync sigue rechazando con 422 `validation` una base imponible que no cuadra con la suma de
  las líneas (`SyncPurchaseNoteUseCaseTest`, caso `commandWithTaxableBase(99.00)`).
- La auditoría sigue tolerando esa misma discrepancia y la reporta
  (`AuditPurchaseNoteUseCaseTest`, caso `execute_audits_an_inconsistent_taxable_base_instead_of_rejecting_it`).
- La auditoría sigue devolviendo 400 `validation` con `{error, message}` para un payload
  malformado (`PurchaseNoteAuditControllerTest`).
- El texto `"purchase note issueDate must not be null"` se conserva en ambas ramas: la guarda
  está izada al mapper, antes del `switch`, y el mensaje coincide con el que lanzaba
  `PurchaseNote.create`.
- Contrato REST con Datom sin cambios: mismos nombres de campo, mismos tipos y mismas
  validaciones `@NotNull`/`@Valid`/`@JsonFormat`.


### Verificación final del orquestador (reactor completo)

```
$ ./mvnw test
[INFO] Building ERP Bridge Parent 0.1.0-SNAPSHOT                                  [1/9]
[INFO] Building ERP Bridge Test Support 0.1.0-SNAPSHOT                            [2/9]
[INFO] Tests run: 47,  Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Shared 0.1.0-SNAPSHOT                                  [3/9]
[INFO] Tests run: 1069, Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Customer 0.1.0-SNAPSHOT                                [4/9]
[INFO] Tests run: 486,  Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Provider 0.1.0-SNAPSHOT                                [5/9]
[INFO] Tests run: 435,  Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Catalog 0.1.0-SNAPSHOT                                 [6/9]
[INFO] Tests run: 140,  Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Sales 0.1.0-SNAPSHOT                                   [7/9]
[INFO] Tests run: 778,  Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Purchase 0.1.0-SNAPSHOT                                [8/9]
[INFO] Tests run: 180,  Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge App 0.1.0-SNAPSHOT                                     [9/9]
[INFO] Tests run: 43,  Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

9 módulos, 3178 tests, 0 fallos, 0 errores.

## Next step

Cerrar T-08 (feature document a `status: closed` e índice `odd/README.md`) y revisar si el ADR
de auditoría por lotes (ADR-046) necesita una nota sobre el tipo canónico del payload.

Sin commit: el trabajo queda en el working tree a la espera de la revisión y de la
autorización explícita del usuario para `git commit` (AGENTS.md §9).
