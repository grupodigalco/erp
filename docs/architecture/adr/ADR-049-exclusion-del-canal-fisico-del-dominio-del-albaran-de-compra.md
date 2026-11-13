# ADR-049: Exclusión del canal físico `CAN` del dominio del albarán de compra

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-09 |
| **Alcance** | `purchase/` — el VO de dominio `purchase.domain.model.vo.Channel` se elimina; el agregado `PurchaseNote` y los comandos `SyncPurchaseNoteCommand` / `AuditPurchaseNoteCommand` pierden el atributo `channel`. La columna física `CAN` **no cambia**: sigue siendo propiedad del adaptador de Wingest (`PurchaseNoteDefaults.CHANNEL`). |
| **Modifica** | No modifica ADR-001 a ADR-048, ni el esquema de Wingest, ni las columnas físicas, ni el contrato HTTP público de `purchase`. **Enmienda** ADR-009 §2.3 (el dominio no carga con caps ni con artefactos del ERP actual). |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) (capacidades vendor-neutral en `shared/`); [ADR-009](./ADR-009-politica-truncado-campos-sync-erp.md) §2.3, §2.9 (carrier puro en el dominio, cap en el mapper); [ADR-036](./ADR-036-eliminacion-albaran-venta-wingest.md) §2.6 (la clave natural incluye el canal fijo); [ADR-045](./ADR-045-auditoria-consistencia-albaran-compra-wingest.md), [ADR-046](./ADR-046-auditoria-por-lotes-albaran-compra-wingest.md) (el canal es filtro de lectura, no atributo comparado) |
| **Tracking** | [`odd/tasks/task-05-domain-vendor-decoupling.md`](../../../odd/tasks/task-05-domain-vendor-decoupling.md) |
| **Nota (2026-11-09)** | Los comandos `SyncPurchaseNoteCommand` / `AuditPurchaseNoteCommand` que nombra el §Alcance fueron **unificados** después en el command canónico `PurchaseNoteCommand` (auditoría SOLID & DRY, TASK-07). La eliminación del atributo `channel` que este ADR decide sigue vigente y es la que se aplicó. Ver [ADR-007](./ADR-007-two-path-vo-construction.md) §7. |

---

## 1. Contexto

El esquema relacional de Wingest identifica un albarán de compra por la terna
`(CAN, EJEALB, NUMALB)`. `CAN` es el **discriminador de tipo de documento** del ERP: para un
albarán de compra su valor es siempre `'B'`.

El módulo `purchase` modelaba ese discriminador como un concepto de negocio:

- `purchase.domain.model.vo.Channel` — un `record Channel(String value)` con un `MAX_LENGTH = 2`
  (el ancho físico de `CAN char(2)`) y su propia validación de no blanco.
- `PurchaseNote` — el VO estaba en el campo `channel`, en el constructor, en la factoría `create(...)`,
  en el accessor `channel()` y en el `toString()`.
- `SyncPurchaseNoteCommand` y `AuditPurchaseNoteCommand` — ambos llevaban un componente `String channel`
  con una constante `DEFAULT_CHANNEL = "B"` y su normalización (`null`/blanco → `"B"`).
- `PurchaseNoteCommandMapper` — construía el VO del dominio con `Channel.create(command.channel())`.

El resultado es una fuga de infraestructura hacia el dominio en cuatro capas, y un detalle worse
que la propia fuga:

1. **Datom no conoce canales de compra.** El canal es un artefacto del esquema de Wingest; no es un
   atributo del albarán de compra. Para el negocio, el albarán de compra es el albarán de compra.
2. **El valor nunca se leía.** El canal físico lo escriben `PurchaseNoteIdentificationMapper` y
   `PurchaseNoteLineIdentificationMapper` desde `PurchaseNoteDefaults.CHANNEL`, y lo filtran las
   JPQL de `WingestPurchaseNoteJpaRepository` con esa misma constante. El `channel` del agregado era
   un campo *write-only* muerto: el agregado `PurchaseNote` no se rehidrata desde la entidad JPA.
3. **El `channel` nunca viajaba por el contrato HTTP.** Los request DTO (`SyncPurchaseNoteRequest`,
   `AuditPurchaseNoteRequest`) pasaban un `null` explícito al comando. El campo era invisible para
   Datom y para el OpenAPI.
4. **El VO duplicaba un cap físico.** `MAX_LENGTH = 2` era el ancho de `CAN char(2)`: un cap del ERP
   cargado en el dominio, exactamente lo que ADR-009 §2.3 prohíbe.

## 2. Decisión

**El modelo de dominio del albarán de compra no tiene canal.** El discriminador `CAN` es un
detalle del adaptador de Wingest y vive únicamente en la capa de infraestructura:

| Antes | Ahora |
|---|---|
| `purchase.domain.model.vo.Channel` (VO de dominio) | **eliminado** — no se sustituye por otro tipo: nadie lo consumía |
| `PurchaseNote.channel` (campo, constructor, factoría, accessor, `toString`) | **eliminado** |
| `SyncPurchaseNoteCommand.channel` + `DEFAULT_CHANNEL` | **eliminado** |
| `AuditPurchaseNoteCommand.channel` + `DEFAULT_CHANNEL` | **eliminado** |
| `Channel.create(command.channel())` en `PurchaseNoteCommandMapper` | **eliminado** |
| `PurchaseNoteDefaults.CHANNEL = "B"` (infraestructura) | **se mantiene**: es el único dueño del valor |

La propiedad de la columna física queda así:

- **Escritura**: `PurchaseNoteIdentificationMapper` y `PurchaseNoteLineIdentificationMapper` fijan
  `CAN` desde `PurchaseNoteDefaults.CHANNEL` en cada entidad que construyen.
- **Lectura**: los lookups (`findByIdCanAndIdEjealbAndIdNumalb`, `findBillingStatusBy...`,
  `findByIssueDateRange`) filtran por la misma constante.
- **Reporte**: el audit por lotes sigue exponiendo `CAN` en el bloque `unexpectedInErp`
  (`UnexpectedPurchaseNote.CAN`), porque ese bloque **reporta el estado de una fila que el ERP
  tiene**, no un atributo del albarán de compra. No es el dominio: es la foto de la fila ajena.

### 2.1 Principio general

Una columna del ERP Externo que es un **discriminador fijo del tipo de documento**, y no un
atributo del documento de negocio, **no entra en el dominio**. Si el valor no lo decide el negocio
—si es siempre el mismo— es un parámetro del adaptador, no un dato.

El criterio es el mismo que el de ADR-009 §2.3 para los caps: *el dominio no carga con el detalle
físico del ERP actual*. Un cap de longitud (`MAX_LENGTH`) y un discriminador de columna (`CAN`) son
el mismo tipo de fuga, y se corrigen con la misma regla: **el conocimiento físico vive en el
adaptador**.

### 2.2 Consecuencia sobre el contrato público

Ninguna. `channel` nunca fue un campo del contrato HTTP de `purchase`: los request DTO lo pasaban
como `null`. La eliminación es **interna** —dominio, aplicación y mapper— y no altera Swagger,
OpenAPI ni el payload que Datom envía.

## 3. Alternativas consideradas

### 3.1 Alternativa A — Mover `Channel` a infraestructura

Rechazada. Nadie lo consumía: no hay ningún caso de uso, gateway ni test que necesite el canal
como valor. Habría movido código muerto de paquete y además lo habría convertido en un tipo
público del adaptador (`WingestChannel`), que es exactamente el tipo de API que un ERP futuro
(sqlpyme) no comparte.

### 3.2 Alternativa B — Mantener `channel` en el dominio como atributo opcional

Rechazada. Mantendría la fuga con un campo siempre constante. Un atributo que nunca cambia no es
un atributo: es una constante disfrazada de dato, y su presencia en el agregado invita a que
alguien lo use para ramificar lógica de negocio sobre un valor que el negocio no controla.

### 3.3 Alternativa C — Mantener `channel` en los comandos y descartarlo en el mapper

Rechazada. Habría dejado el artefacto en la capa de aplicación, que es la capa que Datom ve. El
comando es el contrato interno con el caso de uso: si el canal no es un dato, no viaja en el
comando.

### 3.4 Alternativa D — Sustituir `Channel` por un `enum` de canales

Rechazada por la misma razón que la anterior, con un riesgo añadido: un `enum` en el dominio
inventaría tipos de documento de Wingest como si fueran concepts de negocio, y cualquier ERP
futuro quedaría atado a esa taxonomía.

## 4. Consecuencias

### 4.1 Positivas

- El dominio del albarán de compra describe el albarán de compra: sin `Channel`, sin cap de `CAN`,
  sin `DEFAULT_CHANNEL` en los comandos.
- La columna `CAN` tiene **un** dueño declarado (`PurchaseNoteDefaults.CHANNEL`) y **un** escritor
  (`PurchaseNoteIdentificationMapper`), igual que antes: el cambio no altera lo que se escribe en
  la base de datos, sólo quién lo decide.
- El contrato HTTP de `purchase` no cambia: cero impacto en Datom.

### 4.2 Negativas (aceptadas)

1. **El nombre de la clave natural sigue mentioning el canal.** La clave natural de la tabla es
   `(CAN, EJEALB, NUMALB)` y los lookups la usan. Es correcto: es la clave física del ERP, y el
   adaptador es quien la compone. Lo que se prohíbe es que el canal viva en el **dominio**.
2. **El audit sigue exponiendo `CAN`.** `UnexpectedPurchaseNote.CAN` es estado del ERP, no del
   documento. Se acepta como excepción consciente y acotada.

## 5. Cross-references

- **ADR-002 §5** — Clean Architecture: la capa de dominio no conoce la capa de infraestructura.
- **ADR-009 §2.3 / §2.9** — el dominio es un carrier puro; el cap físico vive en el mapper. Este
  ADR aplica el mismo criterio al discriminador de columna `CAN`.
- **ADR-036 / ADR-037 / ADR-039** — la identidad del albarán de compra en el ERP es
  `(CAN, EJEALB, NUMALB)` con `CAN` fijo; el dominio sigue identificando la nota por
  `(ejercicio, número)`.
- **ADR-045 / ADR-046** — el canal es filtro de lectura del audit, nunca columna comparada.
- **`AGENTS.md` §7** — las decisiones arquitectónicas se registran en ADR; este ADR registra el
  alcance de la TASK-05 de la auditoría SOLID & DRY.

---

*Fin de ADR-049.*
