# ADR-046: La auditoría por lotes del albarán de compra entre Datom y Wingest

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-07 |
| **Alcance** | `purchase/`: comando de entrada (`AuditPurchaseNoteBatchCommand`), modelo de lectura de cabecera (`PurchaseNoteHeader`), hallazgo (`UnexpectedPurchaseNote`), informe agregado (`PurchaseNoteBatchAuditReport`), caso de uso (`AuditPurchaseNoteBatchUseCase`), ampliación del puerto de auditoría (`ErpPurchaseNoteAuditGateway.findByDateRange`), proyección JPA de cabecera (`PurchaseNoteHeaderRow`), consulta por rango de fechas (`WingestPurchaseNoteJpaRepository.findByIssueDateRange`), constructor único de la clave de documento (`PurchaseNoteDocumentKeyMapper`), DTOs web (`AuditPurchaseNoteBatchRequest`, `BatchAuditResponse`) y el endpoint `POST /api/purchase-notes/audit/batch`. `shared/`, `sales/`, `customer/`, `provider/`, `catalog/` y `app/`: sin cambios de producción. |
| **Modifica** | No modifica ADR-001 a ADR-045. **Aplica** ADR-001 (el bridge es sin estado: lo que sabe de Datom es el payload que Datom envía), ADR-002 §5 (Clean Architecture), ADR-008/ADR-018 (nombre del puerto y del adaptador, selector global `erp.adapter`), ADR-023 (ninguna capa de aplicación importa `infrastructure`), ADR-026 (`IDCOMPRA` es una secuencia técnica: el lote no reserva contadores), ADR-037 (el ejercicio se almacena en dos dígitos), ADR-039 (la identidad del albarán es `(ejercicio, número)`), ADR-040 (la gemela de esta ADR en `sales/`: el alcance por lotes) y ADR-045 (el motor de auditoría compartido y el alcance unitario de compra). |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2 (puente sin estado); [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md) (la capa de aplicación no importa `infrastructure`); [ADR-026](./ADR-026-dualidad-contadores-wingest.md) (`IDCOMPRA` no es un contador de dominio); [ADR-037](./ADR-037-notacion-ejercicio-fiscal-wingest.md) (el ejercicio en dos dígitos); [ADR-039](./ADR-039-identidad-agregado-sales-note.md) (la identidad es `(ejercicio, número)`); [ADR-040](./ADR-040-auditoria-consistencia-albaran-venta-wingest.md) (el alcance por lotes de `sales/`); [ADR-045](./ADR-045-auditoria-consistencia-albaran-compra-wingest.md) (el motor compartido y el alcance unitario de compra); |
| **Enmiendas** | §6 E1 — el `field` de las discrepancias del lote es una clave semántica; §6 E2 — `unexpectedInErp` conserva sus columnas físicas (decisión propia de esta ADR). |
| **Tracking** | [`odd/tasks/purchase-audit-batch-purchase-notes.md`](../../../odd/tasks/purchase-audit-batch-purchase-notes.md) |

---

## 1. Contexto

### 1.1 El alcance unitario sólo mira un lado

ADR-045 define la auditoría de consistencia del albarán de compra
(`POST /api/purchase-notes/audit`): Datom envía el **payload completo** de un
albarán y el bridge lo compara, columna a columna, contra la fila que
Wingest tiene.

Esa comparación es **unidireccional**: el motor sólo conoce los albaranes que
Datom envía. Si Datom tiene en su base un albarán que **nunca llegó** a
Wingest, ningún informe lo dice. El motivo es estructural: el bridge es
**sin estado** (ADR-001 §2) y no existe un "catálogo de albaranes de Datom"
contra el que comparar.

### 1.2 La pregunta que el unitario no puede responder

Con un **rango de fechas**, la pregunta cambia de forma: en vez de "¿este
albarán diverge?", Datom pregunta "¿qué albaranes de este periodo divergen y
**qué albaranes de este periodo me faltan en el ERP**?". La segunda pregunta
sólo tiene respuesta si el bridge **lista** lo que Wingest tiene en el
periodo y lo **contrasta** con lo que Datom envió.

Es exactamente lo que resolvió `sales/` para el albarán de venta (RF-7d Batch,
ADR-040): el código `NOTE_UNEXPECTED_IN_ERP` ya existe en el vocabulario
compartido (`AuditDiscrepancyCode`) precisamente para no abrir el motor otra
vez cuando llegue.

### 1.3 La gemela de `sales/` no se puede copiar literalmente

`AuditSalesNoteBatchUseCase` (ADR-040 §2.7) resuelve el lote con
`findSnapshotsBetween(from, to)`: el puerto devuelve **instantáneas
completas** (cabecera + líneas) de cada albarán del rango.

En `purchase/` esa estrategia es **innecesaria**: la detección de albaranes
inesperados sólo necesita **identidad y cabeceras**, no líneas. Cargar las
líneas de todos los albaranes del rango multiplicaría el coste de la lectura
sin cambiar una sola decisión del informe.

---

## 2. Decisión

### 2.1 El lote orquesta el auditor; no reimplementa la auditoría

`AuditPurchaseNoteBatchUseCase` **no** compara nada por su cuenta: itera el
`PurchaseNoteAuditor` que ya usa el alcance unitario (ADR-045 §2.4) sobre cada
albarán del payload, y el informe agregado es la **suma** de los informes
individuales.

Consecuencia: el contenido de `reports[]` es exactamente el mismo que el del
endpoint unitario, incluida la discrepancia `NOTE_MISSING_IN_ERP` (`ERROR`)
cuando el albarán no está en Wingest. El motor compartido de
`shared/application/audit/` **no se toca**: el lote lo consume.

### 2.2 El lote añade una sola sección: `unexpectedInErp`

| Sección | Contenido | Origen |
|---|---|---|
| `reports[]` | Un informe por albarán enviado por Datom | `PurchaseNoteAuditor` |
| `unexpectedInErp[]` | Un hallazgo por albarán que Wingest tiene en el rango y Datom no envió | Lectura por rango menos el conjunto auditado |

Cada hallazgo lleva el marcador `type = NOTE_UNEXPECTED_IN_ERP` y los datos de
la fila: `CAN`, `EJEALB`, `NUMALB`, `FECALB`, `CODPRO` y `TOTFAC`.

Es una **advertencia**, no un error: un albarán que Datom no envió puede ser
una edición legítima en Wingest, no un fallo del bridge. El marcador de
severidad es constante en esta sección, así que el informe **no** lo repite
como campo: el tipo ya lo dice.

### 2.3 La comparación es por clave de documento, no por número

Un albarán se identifica por `(ejercicio, número)` (ADR-039): el mismo número
en otro ejercicio es **otro documento**. Por eso el contraste entre el conjunto
auditado y el conjunto del rango se hace sobre la **clave de documento**
(`26/000100`), y no sobre el número.

La clave la construye **el adaptador** (ADR-045 §2.12). Como ahora la
construyen **dos** rutas del mismo adaptador —la instantánea de auditoría y la
lectura por rango—, la regla `%02d/%06d` se **extrae** a un constructor
único, `PurchaseNoteDocumentKeyMapper`. Si las dos rutas formataran la clave
por su cuenta, un cambio futuro en una de ellas rompería el contraste en
silencio.

### 2.4 El puerto de auditoría se amplía; no se crea un tercero

ADR-045 §2.3 decidió que la auditoría tiene un puerto **dedicado**,
`ErpPurchaseNoteAuditGateway`, y que ese puerto no se mezcla con el puerto
CRUD `ErpPurchaseNoteGateway`.

El lote **no** cambia esa decisión: **amplía** el puerto dedicado con una
tercera operación **de sólo lectura**:

```java
List<PurchaseNoteHeader> findByDateRange(LocalDate startDate, LocalDate endDate);
```

Una capacidad de diagnóstico de sólo lectura que lee el mismo ERP y sirve a la
misma operación no justifica un puerto nuevo (ADR-008).

### 2.5 La lectura por rango proyecta cabeceras, no instantáneas

```sql
SELECT e.can, e.ejealb, e.numalb, e.fecalb, e.codpro, e.totfac
FROM albfaccp e
WHERE e.can = 'B' AND e.fecalb >= :from AND e.fecalb < :toExclusive
ORDER BY e.fecalb ASC
```

- **Seis columnas de cabecera y ninguna línea**: la detección de albaranes
  inesperados no las necesita. Es la diferencia de coste frente a la
  estrategia de `sales/` (§1.3).
- El modelo de lectura (`PurchaseNoteHeader`) es un `record` de la **capa de
  aplicación**: la capa de aplicación no importa nunca `infrastructure`
  (ADR-023).
- La proyección JPA (`PurchaseNoteHeaderRow`) es un `record` **distinto** del
  modelo de la aplicación, porque sus tipos (`Integer`, `LocalDateTime`) deben
  coincidir **exactamente** con los atributos de la entidad para que la
  expresión de constructor JPQL resuelva.

### 2.6 El rango es cerrado e inclusivo por día

`FECALB` es un `datetime`. La ventana se consulta **semiabierta**
(`[desde, hasta + 1 día)`) y el adaptador convierte el rango de días en los
dos límites:

```java
headerRepository.findByIssueDateRange(CHANNEL,
        startDate.atStartOfDay(),
        endDate.plusDays(1).atStartOfDay());
```

Así el **último día** del rango entra completo, sin depender de la hora que
Wingest haya escrito en `FECALB`. El canal es `PurchaseNoteDefaults.CHANNEL`
(`"B"`), igual que el resto de lecturas de `albfaccp`.

### 2.7 La semántica HTTP: el rango inválido es un 400

| Situación | Status | Cuerpo |
|---|---|---|
| Payload válido, con o sin discrepancias | **200** | `BatchAuditResponse` |
| JSON malformado o fecha con formato inválido | **400** | Spring (`{error,message}`) |
| Rango invertido (`endDate` anterior a `startDate`) | **400** | `{error: "validation", message}` |
| Payload de albarán malformado (ejercicio, importe, línea) | **400** | `{error: "validation", message}` |
| Regla de negocio violada | **422** | `{error: "validation", message}` |
| Token Bearer ausente o inválido | **401** | — |

El rango invertido se rechaza con `IllegalArgumentException` **antes** de
consultar el ERP: una petición que no se puede responder no debe generar
lectura.

**No** hay 404: un albarán ausente del ERP es un **informe**
(`NOTE_MISSING_IN_ERP`), no un error HTTP (ADR-045 §2.7). El lote tampoco
cambia esa regla.

### 2.8 El lote es de sólo lectura

El lote **no escribe** nada:

- La lectura por rango es un `SELECT`; el método del adaptador es
  `@Transactional(readOnly = true)`.
- **No** se reservan contadores: `IDCOMPRA` e `IDLINEA` son columnas técnicas
  de sólo escritura (ADR-026) y el lote no compara identificadores.
- **No** se toca el estado de facturación (`EJEFAC`, `NUMFAC`, ADR-025).
- Las notas que Datom envía se auditan con el **mismo** camino de sólo lectura
  que el endpoint unitario.

---

## 3. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| **Devolver instantáneas completas del rango** (como `sales/`) | La detección de albaranes inesperados sólo necesita cabeceras; cargar las líneas de cada albarán del rango es un coste sin decisión que lo justifique (§1.3, §2.5). |
| **Un puerto nuevo para la lectura por rango** | Es la misma capacidad de diagnóstico de sólo lectura sobre el mismo ERP; un tercer puerto fragmenta la lectura de auditoría (ADR-008, §2.4). |
| **Reutilizar `ErpPurchaseNoteGateway` (el puerto CRUD)** | Mezcla diagnóstico y escritura en el mismo contrato (ADR-045 §2.3). |
| **Comparar el conjunto auditado y el del rango por número de albarán** | El mismo número en otro ejercicio es otro documento (ADR-039, §2.3). |
| **Formatear la clave de documento en cada ruta del adaptador** | Dos reglas de formato que pueden divergir en silencio (§2.3). |
| **Exponer en el informe los albaranes del rango con una severidad por hallazgo** | La severidad de `NOTE_UNEXPECTED_IN_ERP` es constante: el tipo ya la dice; un campo constante es ruido (§2.2). |
| **Un 404 cuando el albarán no está en el ERP** | El informe de discrepancias es un dato, no un error (ADR-045 §2.7, §2.7). |

---

## 4. Consecuencias

### 4.1 Positivas

- Datom obtiene, en **una llamada**, las dos respuestas que necesita para un
  periodo: qué albaranes divergen y qué albaranes **faltan** en el ERP.
- El motor compartido de `shared/application/audit/` **no se modifica**: el
  lote es una orquestación, no un saber nuevo.
- La lectura por rango es una **proyección de seis columnas**: el coste de la
  detección de albaranes inesperados no depende del número de líneas del
  rango.
- El contrato del alcance unitario **no cambia**: `/api/purchase-notes/audit`
  se comporta exactamente igual que antes.

### 4.2 Negativas y límites

- El informe del lote **repite** el detalle de cada albarán: para un rango
  grande, el payload crece con el número de notas enviadas. Es la consecuencia
  de querer un único informe agregado; el consumidor puede ignorar la sección
  que no necesite.
- Las notas que Datom envía se auditan **aunque su fecha de emisión caiga
  fuera del rango**: el rango gobierna la lectura del ERP (la detección de
  albaranes inesperados), no el alcance de la auditoría individual. Es el
  mismo comportamiento que `sales/` (ADR-040 §2.7).
- La auditoría del módulo de compras **sigue sin IT contra SQL Server real**:
  la lectura por rango está cubierta por un slice JPA sobre H2
  (`WingestPurchaseNoteJpaRepositoryTest`), que prueba la expresión JPQL pero
  no el DDL real de `albfaccp`. La IT de ida y vuelta sigue siendo el paso
  natural siguiente.

---

## 5. Criterios de aceptación

1. `POST /api/purchase-notes/audit/batch` con un rango de fechas y una lista de
   albaranes devuelve **200** con el informe agregado.
2. Cada albarán enviado por Datom produce un informe individual con el mismo
   contenido que el endpoint unitario, incluida `NOTE_MISSING_IN_ERP`.
3. Un albarán que Wingest tiene dentro del rango y Datom no envió aparece en
   `unexpectedInErp` con `type = NOTE_UNEXPECTED_IN_ERP` y sus datos de
   cabecera (`CAN`, `EJEALB`, `NUMALB`, `FECALB`, `CODPRO`, `TOTFAC`).
4. Un albarán que ambos lados tienen **no** aparece en `unexpectedInErp`.
5. El rango es **cerrado e inclusivo**: el último día entra completo; el día
   siguiente, no.
6. Un rango invertido devuelve **400** y **no** se consulta el ERP.
7. La lectura por rango es **de sólo lectura**: ni escrituras, ni contadores,
   ni estado de facturación.
8. El motor de auditoría de `shared/` **no** se modifica.

---

## 6. Enmiendas

### 6.1 E1 — El motor compartido pasa a ser vendor-neutral y la columna se nombra con clave semántica

> **Enmienda:** §2.1 (el lote orquesta el auditor) y §5 (criterio de
> aceptación 8). **No cambia** el alcance del lote, ni la sección
> `unexpectedInErp`, ni la forma del contrato HTTP.

**Decisión enmendada.** El lote hereda del motor compartido la forma del
`field` de una discrepancia, y ese `field` deja de contener el **nombre de la
columna física** de Wingest: ahora es la **clave semántica** de la columna
comparada, con la misma gramática (`KEY` en cabecera, `lines[N].KEY` en
línea).

| Antes (nombre físico) | Ahora (clave semántica) |
|---|---|
| `"TOTFAC"` | `"TOTAL_AMOUNT"` |
| `"CODPRO"` | `"PROVIDER_CODE"` |
| `"lines[1].PRE"` | `"lines[1].UNIT_PRICE"` |

**Por qué.** El motor compartido es **vendor-neutral**: el `field` es parte del
contrato REST público (RF-8d) y, por ADR-042, ese contrato habla **sólo
tokens semánticos en inglés**. Exponer `TOTFAC` ataba el contrato de Datom al
alfabeto de Wingest. El lote no reimplementa nada: hereda la decisión del
motor, como hereda el resto de la auditoría (§2.1).

**Cómo.** Los mapas de columnas del motor van tipados por `AuditColumnKey`,
el `AuditDiscrepancy.field` es un `AuditColumnKey` y el renderizado del
`field` público vive en un solo sitio, `AuditFieldLabel.of(...)`, en el motor
compartido. La traducción de la columna física a la clave semántica la hace
el **adaptador** de cada módulo
(`purchase/.../wingest/mapper/snapshot/PurchaseNoteAuditSnapshotMapper.java`),
no el motor: cambiar de ERP no toca el motor compartido.

**Consecuencia para el consumidor.** El `field` del contrato es un cambio
**del valor** (columna física → clave semántica), no de su forma.

### 6.2 E2 — `unexpectedInErp` conserva sus columnas físicas

> **Enmienda:** §2.5 (la lectura por rango proyecta cabeceras) y §5
> (criterio de aceptación 3). **No cambia** el contenido de la sección
> `unexpectedInErp`.

**Decisión enmendada.** La sección `unexpectedInErp` **mantiene** sus columnas
físicas (`CAN`, `EJEALB`, `NUMALB`, `FECALB`, `CODPRO`, `TOTFAC`).

**Por qué.** No es herencia del motor: es una decisión **propia** de esta ADR
(§2.5). La lectura por rango proyecta **cabeceras**, no instantáneas, y su
proyección es deliberadamente el espejo de la fila de `albfaccp`. La
enmienda E1 afecta al `field` de las **discrepancias**, que lo produce el
motor compartido; no afecta a la **proyección de lectura** de esta ADR, que
es un contrato de lectura de la fila del ERP.

**Alcance.** `UnexpectedPurchaseNote` **no** se toca en la posición vendor-neutral
del motor: sigue exponiendo las columnas físicas del ERP, y su traducción a
un vocabulario de dominio —si algún día se decide— es una feature propia.
