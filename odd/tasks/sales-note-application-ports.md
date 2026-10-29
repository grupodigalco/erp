---
id: sales-note-application-ports
module: sales
title: "Contrato del puerto de salida ErpSalesNoteGateway para la sincronización de albaranes (RF-7)"
status: closed
updated: 2026-10-29
rf: RF-7
---

# Feature: sales-note-application-ports

## Objective

Definir el **contrato del puerto de salida** `ErpSalesNoteGateway` del subdominio `sales/note`:
la interfaz que la capa de aplicación usa para hablar con el ERP externo (Wingest) sin saber
cómo está implementado. El contrato cubre los tres movimientos del flujo RF-7: **consultar el
estado** del albarán en el ERP externo, **crearlo** si no existe y **actualizarlo** si existe y
aún no está facturado.

## Problem

El dominio de `sales/note` está modelado y verificado, y la capa de entrada ya existe
(`SalesNoteDto`, `ExternalSalesNoteStatus`, `SalesNoteAlreadyInvoicedException` — ver
[`sales-note-application-dto`](sales-note-application-dto.md)), pero el puerto
`ErpSalesNoteGateway` seguía siendo **una interfaz vacía**:

```java
public interface ErpSalesNoteGateway {
}
```

Un puerto vacío no es un contrato: no dice qué puede pedir la aplicación ni qué le devuelve el
ERP externo, y deja la decisión "crear o actualizar" sin dueño. Los puertos equivalentes de
`customer` y `provider` (`ErpCustomerGateway`, `ErpProviderGateway`) sí declaran su superficie,
de modo que el caso de uso se puede escribir y probar contra un doble.

## Scope

### In

- `sales/.../note/application/ports/ErpSalesNoteGateway.java` — contrato del puerto:
  - `Optional<ExternalSalesNoteStatus> findNoteStatus(Exercise exercise, BillingSeries series,
    NoteNumber number)` — estado del albarán en el ERP externo (existe / facturado / total).
  - `void create(SalesNote note)` — alta del albarán cuando no existe en Wingest.
  - `void update(SalesNote note)` — actualización del albarán cuando existe y no está facturado.
- Documento de feature (este) + entrada en el índice `odd/README.md`.

### Out

- El **adaptador** Wingest (`sales/note/infrastructure/erp/wingest/adapter/`): entidad JPA,
  mapper `Domain ↔ Entity`, repositorio y el `WingestSalesNoteGateway` que implementa este
  contrato.
- El **caso de uso** `SyncSalesNoteUseCase` que orquesta RF-7 pasos 1–5, y el mapper
  `DTO → Domain` (`application/mapper/`).
- El **modelo de error** del puerto (ver Decisiones: hoy `void`, sin `Result`): se cierra cuando
  exista el adaptador que tenga que reportar fallos.
- La eliminación de `ExternalSalesNoteStatus.notFound()` y del campo `exists` (ver Decisiones).

## Constraints

- **Java puro en el puerto**: sin anotaciones, sin imports de Spring, JPA, Jakarta ni JDBC.
- **Clean Architecture (AGENTS.md §2, §10)**: el puerto sólo habla con tipos de dominio
  (`SalesNote`, `Exercise`, `BillingSeries`, `NoteNumber`) y con tipos de aplicación
  (`ExternalSalesNoteStatus`). Nunca con `infrastructure`.
- **ADR-024**: identificadores y comentarios en inglés.
- **Sin Javadoc** (AGENTS.md §3): el contrato se explica con nombres auto-documentales; la
  semántica vive en este documento.
- **Guard de arquitectura de `sales`** (`ApplicationLayerDependencyTest`): toda interfaz pública
  en `application/ports/` debe llamarse `Erp*Gateway` y declarar el paquete que corresponde a
  su ruta.
- **Los pasos 1–5 de RF-7 no son dominio** (spec del agregado §1.3): el puerto expone
  operaciones, no decide la acción.

## Tasks

- [x] T1 — Contrato del puerto `ErpSalesNoteGateway`: `findNoteStatus`, `create`, `update`.

## Acceptance criteria

- `ErpSalesNoteGateway` expone exactamente tres operaciones y ninguna importación de framework
  o de `infrastructure`.
- La clave de búsqueda del albarán es la clave natural completa: **ejercicio + serie + número**.
- La semántica de `findNoteStatus` es inequívoca:
  - `Optional.empty()` → el albarán **no existe** en el ERP externo → `create`.
  - `Optional.of(status)` con `status.invoiced() == true` → **facturado** → no se sincroniza
    (`SalesNoteAlreadyInvoicedException`).
  - `Optional.of(status)` con `status.invoiced() == false` → existe y **no está facturado** →
    `update`.
- `create` y `update` reciben el agregado `SalesNote` completo (cabecera + líneas), no un DTO:
  el puerto traduce hacia el ERP externo, no hacia HTTP.
- El guard `ApplicationLayerDependencyTest` sigue en verde.

## Checks

- `./mvnw -pl sales test` (unit + slice; no requiere Docker).
- Guard de arquitectura: `sales/.../architecture/ApplicationLayerDependencyTest`.

## Progress

- 2026-10-29 — T1 completada. `ErpSalesNoteGateway` pasa de interfaz vacía a contrato de tres
  operaciones. Ruta: **direct inline** (un único fichero, ya entendido tras explorar los puertos
  de `customer`/`provider`/`catalog` y el estado del ERP externo); el padre ejecutó la suite
  completa.
- Verificación: `./mvnw -pl sales test` → `Tests run: 277, Failures: 0, Errors: 0` (BUILD
  SUCCESS). El guard `ApplicationLayerDependencyTest` sigue en verde (6/6).
- Nota de cobertura: un puerto no tiene comportamiento propio, así que no hay test
  comportamental que escribir. El check aplicable es el guard, que verifica nombre
  (`Erp*Gateway`), tipo (`interface` público) y paquete del puerto.

## Decisiones

- **`Optional<ExternalSalesNoteStatus>` en lugar de `ExternalSalesNoteStatus` a secas.** El
  `Optional` es la autoridad sobre la **existencia**: vacío significa "no existe en Wingest".
  Así el caso de uso no tiene que interpretar `exists` para decidir entre `create` y `update`.
- **La búsqueda usa la clave natural completa `(ejercicio, serie, número)`.** RF-7 AC3 habla de
  "buscar por Ejercicio + Número", pero la clave natural del albarán en Wingest incluye la serie
  (spec del agregado §6.4) y el dominio la modela con los tres VOs. Buscar por dos de los tres
  dejaría documentos ambiguos entre series.
- **`void` en las escrituras, divergente de `customer`/`provider`.** Sus gateways devuelven
  `Result<T, TechnicalError>`; `sales` no tiene todavía un tipo de error técnico de aplicación
  y el adaptador que debe reportar los fallos **no existe**. Fijar ahora `Result` sería
  inventar un tipo que nadie produce; cambiarlo después, cuando exista el adaptador, es un
  refactor barato porque el contrato está todavía sin consumidores. La convención se reevalúa
  con el adaptador.
- **`ExternalSalesNoteStatus.exists` y `notFound()` quedan redundantes.** Con el `Optional`
  como autoridad, `exists` siempre es `true` cuando el `Optional` está presente y `notFound()`
  no tiene consumidor. No se tocan aquí: el tipo pertenece al ODD de la capa de DTO
  ([`sales-note-application-dto`](sales-note-application-dto.md)) y su limpieza es un cambio
  pequeño y propio.
- **El puerto importa un tipo de `application/usecase/`.** `ExternalSalesNoteStatus` es el
  resultado de la consulta de estado y no un concepto de dominio: modelarlo en `domain`
  metería en el dominio un hecho del ERP externo (el estado de facturación), que la spec del
  agregado §6.4 sitúa fuera del agregado.

## Next step

Adaptador Wingest del albarán: entidad JPA de cabecera y líneas, mapper `Domain ↔ Entity` y
`WingestSalesNoteGateway` implementando este contrato — más el modelo de error de las
escrituras, que esa implementación obliga a decidir.
