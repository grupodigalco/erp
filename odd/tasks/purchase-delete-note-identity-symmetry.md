---
id: purchase-delete-note-identity-symmetry
module: purchase
title: "Simetría del borrado de albarán de compra: la identidad tipada directa, sin command"
status: closed
updated: 2026-11-17
rf: RF-8c
---

# Tracking: simetría del flujo de borrado entre compra y venta

> **Scope:** `purchase/src/main/java/com/digalco/erp/purchase/application/dto/`,
> `purchase/src/main/java/com/digalco/erp/purchase/application/usecase/`,
> `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http/controller/`,
> sus tests, `docs/design/purchases/`, `docs/architecture/adr/`, `AGENTS.md` §7.
> **Reference:** ADR-044 (eliminación del albarán de compra), ADR-067 (payload canónico),
> ADR-063 (paridad compra–venta), ADR-053 (identidad tipada del albarán de venta),
> ADR-007 (doble vía de construcción), `sales/note/application/usecase/DeleteSalesNoteUseCase`.
> **Out of scope:** el contrato HTTP publicado con Datom (ruta, status y cuerpo de error),
> el dominio del albarán de compra, el gateway `ErpPurchaseNoteGateway` y sus guardas,
> y la divergencia de lecturas del gateway (`exists` + `isAlreadyInvoiced` frente al
> `findNoteStatus` único de `sales`), que es una decisión propia.

## Objective

Que el borrado del albarán de compra sea **simétrico con el de venta**: el caso de uso
recibe la identidad tipada `PurchaseNoteId` y el controlador la construye directamente,
igual que `DeleteSalesNoteUseCase.execute(SalesNoteId)` y `SalesNoteDeleteController`.

## Problem

`purchase` mantiene un command propio para el borrado que `sales` no tiene:

| | `purchase` (hoy) | `sales` (referencia) |
|---|---|---|
| Caso de uso | `execute(DeletePurchaseNoteCommand)` | `execute(SalesNoteId id)` |
| Entrada del controlador | `new DeletePurchaseNoteCommand(Exercise.create(e), NoteNumber.create(n))` | `SalesNoteId.create(Exercise.create(e), NoteNumber.create(n))` |
| Identidad | `PurchaseNoteId` | `SalesNoteId` |

`DeletePurchaseNoteCommand` (`purchase/application/dto/`) es un **carrier puro sin validación
propia**: sus dos campos son value objects ya validados (`Exercise.create` exige 2 o 4 dígitos,
`NoteNumber.create` exige > 0) y ambos se construyen **en el controlador**, antes que el command;
su único método `id()` sólo reenvuelve esos dos VOs en `PurchaseNoteId.create(...)`, cuya
invariante (no nulo) queda garantizada por construcción. El tipo no aporta ningún campo, ninguna
regla y ningún comportamiento que el constructor directo de `PurchaseNoteId` no exprese mejor.

Es además el **residuo que ADR-067 §6 ya declaró fuera de su alcance** ("sólo queda
`DeletePurchaseNoteCommand`, que es otro flujo"), y contradice la paridad compra–venta que
ADR-063 declara en el resto del módulo.

## Why

- **Paridad (ADR-063 / ADR-053).** La identidad del albarán es un VO tipado en los dos módulos
  (`PurchaseNoteId` / `SalesNoteId`, con la misma forma y los mismos dos overloads `create`).
  El flujo de borrado de compra es el único que la encapsula en un command intermedio.
- **DRY (ADR-060, vocabulario de mappers).** Un tipo que sólo reenvía dos VOs a un tercero es
  ruido de tipo: obliga a leer tres clases para entender qué es la identidad del documento.
- **Sin cambio observable.** La validación ocurre en el mismo sitio, en el mismo orden y con las
  mismas excepciones: el contrato HTTP con Datom (ruta, 204/400/404/409/422/503 y cuerpo
  `ErrorResponse`) queda **intacto**.

## Design decisions

1. **El command se borra; no se deprecia.** `PurchaseNoteId` es ya el tipo de identidad del
   agregado y cumple el papel; mantener los dos sería duplicar la misma verdad.
2. **La construcción se queda en el borde HTTP.** El controlador es quien traduce la ruta
   (`int exercise`, `int number`) a VOs y luego a la identidad — exactamente como en
   `SalesNoteDeleteController`.
3. **Ni el caso de uso ni el dominio cambian de reglas.** El orden de guardas
   (404 antes que 409) y la señal de facturación (`NUMFAC > 0`) no se tocan: esto es un
   refactor de tipos, no de comportamiento.
4. **`PurchaseNoteDeleteConfiguration` no se toca.** Cablea el caso de uso, no el command.
5. **Documentación:** ADR-069 nueva (no adenda de ADR-067, que excluye explícitamente el flujo
   de borrado de su alcance, ni de ADR-063, que excluye los endpoints de borrado). ADR-069
   enmienda ADR-044 §Alcance y ADR-067 §6.

## Task list

- [x] **T1** — Borrar `purchase/application/dto/DeletePurchaseNoteCommand.java`.
- [x] **T2** — `DeletePurchaseNoteUseCase.execute(PurchaseNoteId id)`: eliminar `command.id()`.
- [x] **T3** — `PurchaseNoteDeleteController`: construir `PurchaseNoteId.create(Exercise.create(exercise), NoteNumber.create(number))`.
- [x] **T4** — `DeletePurchaseNoteUseCaseTest`: usar `PurchaseNoteId` directamente.
- [x] **T5** — `PurchaseNoteDeleteControllerTest`: captor y `any(...)` sobre `PurchaseNoteId`.
- [x] **T6** — `PurchaseNoteLifecycleIT`: helper y call sites sobre `PurchaseNoteId`.
- [x] **T7** — `docs/design/purchases/delete-purchase-note-usecase-ports.svg`: eliminar la caja
  `DeletePurchaseNoteCommand` y su arista, actualizar la firma del caso de uso y el comentario
  del controlador, reajustar la geometría del paquete `purchase.application` y validar con
  `xmllint --noout`.
- [x] **T8** — ADR-069 + fila en `AGENTS.md` §7 + referencias en `odd/tasks/purchase-uml-alignment.md`
  + cualquier `.md` de `docs/design/purchases/` que cite el command.
- [x] **T9** — Verificación completa (ver abajo) y cierre del documento.

## Authorized scope

Borrado de un único fichero de producción (`DeletePurchaseNoteCommand.java`) y edición de los
ficheros listados en T2–T8. Ningún cambio de contrato HTTP, de dominio, de gateway, de
persistencia ni de otros módulos.

## Acceptance criteria

- `grep -rn "DeletePurchaseNoteCommand" .` (excluyendo `.git` y `target`) no devuelve ninguna
  referencia **viva** en código ni en tests. Las coincidencias restantes son **registros
  históricos** y están justificadas una a una: §Alcance de ADR-044 (la ADR que creó el command),
  §6 de ADR-067 (el criterio que lo declaraba fuera de alcance), la propia ADR-069, y los
  documentos ODD cerrados que describen la creación del flujo (`purchase-delete-purchase-note.md`,
  `purchase-canonical-dto.md`) más este documento de seguimiento.
- `DeletePurchaseNoteUseCase.execute` recibe `PurchaseNoteId`; el controlador construye la
  identidad con la misma expresión que `SalesNoteDeleteController`.
- El contrato HTTP del borrado de compra no cambia: mismos status, mismo orden de guardas
  (404 antes que 409), mismos mensajes.
- El diagrama `delete-purchase-note-usecase-ports.svg` no dibuja ninguna clase que no exista en
  el código y `xmllint --noout` sale con 0.
- ADR-069 existe, es `ACCEPTED`, enmienda ADR-044 §Alcance y ADR-067 §6, y `AGENTS.md` §7 lo
  indexa.

## Verification

```bash
grep -rn "DeletePurchaseNoteCommand" . --exclude-dir=.git --exclude-dir=target
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl purchase test
./mvnw -pl purchase verify
./mvnw test
xmllint --noout docs/design/purchases/delete-purchase-note-usecase-ports.svg
```

## Progress

- **T1–T6 (código y tests)** — cerrados. `DeletePurchaseNoteCommand.java` borrado;
  `execute(PurchaseNoteId id)`; el controlador construye la identidad en el borde HTTP; los tres
  tests migrados a `PurchaseNoteId` directo. El test *"hands the identity built from the exercise
  and the number to the gateway"* se eliminó: con el VO ya construido hay un único valor posible,
  así que el captor no afirmaba nada.
- **T7 (diagrama)** — cerrado. Caja `DeletePurchaseNoteCommand` y su arista `«usa»` eliminadas;
  firma → `+ execute(PurchaseNoteId id) : void`; comentario del controlador →
  `crea PurchaseNoteId.create(Exercise, NoteNumber)`; `pkg-body` de `purchase.application`
  reajustado de `height="390"` a `height="280"` (borde inferior y=636, 20 px bajo la caja del
  puerto). Ninguna otra coordenada tocada. `xmllint --noout` → 0.
- **T8 (documentación)** — cerrado. ADR-069 creada (enmienda ADR-044 §Alcance y ADR-067 §6);
  fila de ADR-069 en `AGENTS.md` §7; las dos referencias al artefacto eliminado en
  `odd/tasks/purchase-uml-alignment.md` (fila B6 y fila de "Correcciones aplicadas") actualizadas.
- **T9 (verificación)** — cerrado (ver abajo).

## Verification (observada)

| Comando | Resultado |
|---|---|
| `grep -rn "DeletePurchaseNoteCommand" . --exclude-dir=.git --exclude-dir=target` | sólo referencias históricas (ADR-044, ADR-067, ADR-069 y documentos ODD cerrados); **cero** en código y tests |
| `xmllint --noout docs/design/purchases/delete-purchase-note-usecase-ports.svg` | exit 0, sin salida |
| `./mvnw -pl purchase test` | BUILD SUCCESS — 397 tests, 0 fallos, 0 errores |
| `./mvnw -pl purchase verify` | BUILD SUCCESS — 397 unitarios/slice + **21 IT** contra SQL Server real, 0 fallos |
| `./mvnw test` (reactor, 9 módulos) | BUILD SUCCESS — 3748 tests agregados, 0 fallos, 0 errores, 0 saltados |

## Next step

Pendiente **sólo** del owner: la revisión visual de
`docs/design/purchases/delete-purchase-note-usecase-ports.svg` y la autorización del commit
(el cambio queda sin commitear por decisión explícita del owner).
