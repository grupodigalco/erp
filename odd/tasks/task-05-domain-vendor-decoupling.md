---
id: task-05-domain-vendor-decoupling
module: purchase
title: "TASK-05: desacoplar el canal fisico CAN y el cap de FORPAG del dominio del albaran de compra"
status: closed
updated: 2026-11-09
rf: RF-8
---

# Tracking: TASK-05 — vendor decoupling del dominio del albarán de compra

> **Scope:** `purchase/src/main/java/com/digalco/erp/purchase/domain/`, `purchase/src/main/java/com/digalco/erp/purchase/application/`, `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/`
> **Reference style:** auditoría SOLID & DRY (TASK-05), `sales/.../sales/note/infrastructure/erp/wingest/mapper/SalesNoteDefaults.java` (cap de columna como constante del mapper)
> **Out of scope:** contrato HTTP público de `purchase` (el campo `channel` nunca viajaba por el cable), tabla `albfaccp`/`albfaclp`, cableado en `app/`, ADR propio de `purchase`.

## Objective

Cerrar dos fugas de infraestructura hacia el dominio del albarán de compra:

1. `Channel` — un VO que representa la columna física `CAN` del ERP Externo — sale del dominio,
   del agregado `PurchaseNote` y de los comandos de aplicación. El valor `CAN = 'B'` queda
   confinado en el adaptador de Wingest, que ya es su único dueño.
2. `PaymentMethodCode` deja de cargar el cap físico de `albfaccp.FORPAG` (`char(2)`). El dominio
   queda como carrier puro y el cap + su guarda pasan al mapper de infraestructura.

## Problem

- `purchase/domain/model/vo/Channel.java` modela un artefacto técnico del esquema relacional de
  Wingest. Datom no conoce canales de compra: la columna vale siempre `'B'`. El VO además
  duplicaba el cap físico (`MAX_LENGTH = 2`) de la columna `CAN char(2)`.
- `Channel` estaba en el agregado `PurchaseNote` (campo, constructor, factoría `create`, accessor
  y `toString`), en `SyncPurchaseNoteCommand`, en `AuditPurchaseNoteCommand` y en
  `PurchaseNoteCommandMapper`. Ninguno de esos caminos lo leía: el valor físico lo asigna
  `PurchaseNoteIdentificationMapper` desde `PurchaseNoteDefaults.CHANNEL`, y las lecturas filtran
  por esa misma constante. El campo era peso muerto con apariencia de concepto de negocio.
- `purchase/domain/model/vo/PaymentMethodCode.java` validaba `MAX_LENGTH = 2`, que es el ancho de
  la columna `albfaccp.FORPAG char(2)`. Eso contradice ADR-009 §2.3 ("Dominio: carrier puros, sin
  length check"): el dominio queda atado al ERP actual, igual que ADR-006 deshizo para `VatNumber`.

## Why

- Un VO de dominio que representa una columna física es una fuga que se propaga: cada comando,
  cada DTO y cada test arrastran el detalle técnico. El canal no es un atributo del albarán de
  compra; es un discriminador de tipo de documento de Wingest.
- El cap de longitud en el dominio es exactamente el fallo que ADR-009 §5.4 deja escrito:
  "cargar el dominio con un `MAX_LENGTH = 20` ata el dominio a Wingest". El cap pertenece al
  mapper (que espeja el `@Column(length=N)`) y la guarda al adaptador (§2.2, §3.3).
- `FORPAG` es un campo **round-trip** (§2.1 de ADR-009): la forma de pago viaja impresa en la
  factura que produce Wingest. Un código truncado cambiaría la forma de pago de un documento
  legal, así que el exceso se rechaza con 422, nunca se trunca.

## Design decisions

| Decisión | Motivo |
|---|---|
| `Channel` eliminado, no movido a infraestructura | Nadie lo consumía: el canal físico lo escriben `PurchaseNoteIdentificationMapper` / `PurchaseNoteLineIdentificationMapper` y lo filtran las JPQL del repositorio, ambos desde `PurchaseNoteDefaults.CHANNEL` |
| El campo `channel` desaparece de `SyncPurchaseNoteCommand` y `AuditPurchaseNoteCommand` | No viajaba por el contrato HTTP: los request DTO pasaban `null` explícito. El cambio es interno, sin impacto en Swagger ni en Datom |
| `PaymentMethodCode` conserva la validación de no nulo/no blanco/trim y pierde `MAX_LENGTH` | ADR-009 §2.3: el carrier del dominio no conoce caps del ERP |
| `FORPAG_MAX = 2` en `PurchaseNoteEntityMapper` | ADR-009 §2.2.1: el cap vive en el mapper, que espeja el `@Column(length=2)` de `PurchaseNoteEntityCommercialConditions.FORPAG` |
| La guarda vive en el mapper pero la invoca el adaptador, antes del persist | ADR-009 §2.2.3 + §3.3: el mapper es un proyector puro; el adaptador es quien enforce el cap. La excepción la lanza el mapper (`requireForpagCapacity`) y la consume el `WingestPurchaseNoteGateway` |
| `requireForpagCapacity` **no** se usa en `toEntity`/`updateEntity` | El lado *esperado* del audit se construye con los writers reales (`WingestPurchaseNoteAuditGateway.expectedSnapshot`); si la proyección lanzara, un código sobredimensionado rompería el audit en vez de reportarse como discrepancia |
| `PaymentMethodCodeTooLongException extends DomainException`, en `purchase/application/error/` | El controlador del sync mapea `DomainException` → 422 `validation` (mismo camino que `PurchaseNoteAlreadyInvoicedException` → 409). Vive en la capa de aplicación porque es el contrato de error de la capacidad, no una invariante del dominio |
| El mensaje no hace eco del valor crudo | ADR-009 §2.4: sólo el conteo, por RGPD |

## Scope (autorizado)

- `purchase/src/main/java/com/digalco/erp/purchase/domain/model/vo/Channel.java` — **eliminar**
- `purchase/src/main/java/com/digalco/erp/purchase/domain/model/vo/PaymentMethodCode.java`
- `purchase/src/main/java/com/digalco/erp/purchase/domain/model/PurchaseNote.java`
- `purchase/src/main/java/com/digalco/erp/purchase/application/error/PaymentMethodCodeTooLongException.java` — **nuevo**
- `purchase/src/main/java/com/digalco/erp/purchase/application/dto/SyncPurchaseNoteCommand.java`
- `purchase/src/main/java/com/digalco/erp/purchase/application/dto/AuditPurchaseNoteCommand.java`
- `purchase/src/main/java/com/digalco/erp/purchase/application/mapper/PurchaseNoteCommandMapper.java`
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http/dto/SyncPurchaseNoteRequest.java`
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http/dto/AuditPurchaseNoteRequest.java`
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/mapper/PurchaseNoteEntityMapper.java`
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/gateway/WingestPurchaseNoteGateway.java`
- Tests de `purchase/src/test/**` que referencien `Channel` o el campo `channel` de los comandos
- `docs/architecture/adr/ADR-009-politica-truncado-campos-sync-erp.md` (enmienda §2.9)
- `docs/architecture/adr/ADR-049-*.md` (nuevo: exclusión del canal físico del dominio)
- `odd/README.md` (índice)

Fuera de scope: `sales/`, `customer/`, `provider/`, `catalog/`, `shared/`, el contrato HTTP de
`purchase` y cualquier cambio en `app/`.

## Checklist

- [x] **T1 — Red (test first).** `PaymentMethodCode.create("ABC")` rechazado por el dominio
      (`payment method code must have at most 2 characters: ABC`) y `save(...)` del gateway sin
      excepción observados en rojo antes de la implementación.
- [x] **T2 — Dominio.** `Channel` eliminado; `PurchaseNote` sin `channel`; `PaymentMethodCode` sin
      `MAX_LENGTH`; `PaymentMethodCodeTooLongException` nueva en `purchase/application/error/`.
- [x] **T3 — Aplicación.** `SyncPurchaseNoteCommand` y `AuditPurchaseNoteCommand` sin `channel` ni
      `DEFAULT_CHANNEL`; `PurchaseNoteCommandMapper` sin `Channel.create`.
- [x] **T4 — Infraestructura.** `FORPAG_MAX` + `requireForpagCapacity` en
      `PurchaseNoteEntityMapper`; `WingestPurchaseNoteGateway.save(...)` invoca la guarda como
      primera operación, antes del lookup y del consumo de contadores.
- [x] **T5 — Tests.** Fixtures, mothers, unitarios e IT actualizados; suite en verde.
- [x] **T6 — Documentación.** Enmienda de ADR-009 (§2.9) y ADR-049; índice de `odd/README.md` y
      tabla de ADRs de `AGENTS.md` actualizados; cierre de este documento.

## Acceptance criteria

1. [x] `grep -rn "Channel" purchase/src` no devuelve ninguna coincidencia en el código de producción
   (el VO de dominio deja de existir).
2. [x] `PaymentMethodCode` no contiene ninguna constante de longitud.
3. [x] Un código de forma de pago de más de 2 caracteres produce un 422 `validation` en el sync, sin
   escribir filas.
4. [x] `purchase` no declara ningún cap físico de Wingest en `domain/` ni en `application/`.
5. [x] `./mvnw -pl purchase -am verify` en verde; `./mvnw test` en verde.

## Checks

- `./mvnw -pl purchase -am verify` — unitarios + slice + IT de Testcontainers del módulo.
- `./mvnw test` — suite completa del reactor.
- `grep -rn "Channel" purchase/src` — sin fugas.
- `grep -rn "MAX_LENGTH" purchase/src/main/java/com/digalco/erp/purchase/domain` — sin fugas.

## Progress

- 2026-11-09 — Auditoría TASK-05 recibida. Exploración completa del módulo (`Channel` en 9 puntos
  de código de producción y 6 de test; `MAX_LENGTH` en `PaymentMethodCode`). Decisiones de diseño
  fijadas. Feature document creado antes de la primera escritura de código.
- 2026-11-09 — T1–T5 implementados (writer acotado) con TDD estricto: RED observado en el test de
  dominio (el código largo era rechazado) y en el test del gateway (`save` no lanzaba). T6 cerrada
  con la enmienda de ADR-009 §2.9, el ADR-049 y los índices.
- 2026-11-09 — Verificación final sobre el árbol definitivo (incluye el refactor DRY de
  `PurchaseNoteMother` y el comentario de `ErpPurchaseNoteAuditGateway`): `purchase` 174 tests +
  13 IT en verde, reactor completo en verde.

## Evidencia

| Check | Resultado |
|---|---|
| `./mvnw -pl purchase -am verify` | BUILD SUCCESS — `purchase` surefire 174/0/0/0, failsafe 13/0/0/0 (SQL Server Testcontainers) |
| `./mvnw test` | BUILD SUCCESS — 9 módulos del reactor en SUCCESS (0 fallos, 0 errores) |
| `grep -rn "Channel" purchase/src` | sin salida (0 coincidencias) |
| `grep -rn "MAX_LENGTH" purchase/src/main/java/com/digalco/erp/purchase/domain` | sin salida (0 coincidencias) |
| RED (dominio) | `payment_method_code_longer_than_two_characters_is_accepted` → `IllegalArgumentException: payment method code must have at most 2 characters: ABC` |
| RED (gateway) | `save_of_a_note_with_an_oversized_payment_method_code_fails_and_writes_nothing` → `Expecting code to raise a throwable` |
| Commit | el work-unit commit de este documento: `refactor(purchase): decouple domain from Wingest CAN channel and FORPAG column capacity` (29 archivos, +460 / −131). El hash queda en el historial de git: un commit no puede contener su propio hash |

## Desviaciones

1. El guard se llama `requireForpagCapacity` (no `resolveForpag`) y devuelve `void`: el valor
   proyectado lo sigue escribiendo `toEntity`/`updateEntity`, que deben permanecer proyectores
   puros (§3.3 de ADR-009).
2. `PaymentMethodCodeTooLongException` vive en `purchase/application/error/`, no en
   `domain/model/vo/`: es el contrato de error de la capacidad, no una invariante del dominio.
3. El RED del guard del mapper fue un error de compilación (API nueva): el RED a nivel de aserción
   se obtuvo por la entrada pública preexistente, `WingestPurchaseNoteGateway.save(...)`.
4. Test extra: `PurchaseNoteSyncControllerTest.anOversizedPaymentMethodCode_returns422WithValidation`
   fija el criterio de aceptación 3 en el borde HTTP.

## Next step

Cerrado. Ninguna tarea pendiente en este documento.
