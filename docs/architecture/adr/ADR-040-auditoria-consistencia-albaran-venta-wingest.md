# ADR-040: La auditoría de consistencia del albarán de venta entre Datom y Wingest

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-05 |
| **Alcance** | `sales/`: un puerto de auditoría dedicado (`ErpSalesNoteAuditGateway` en `sales/note/application/ports/`), un contrato de instantánea vendor-neutral en la capa de aplicación, un comparador puro, el modelo de discrepancias en `application/dto/`, los casos de uso unitario y por lotes, el adaptador Wingest con una **consulta de rango nueva** por `FECALB`, y dos endpoints HTTP (`POST /api/sales-notes/audit` y `POST /api/sales-notes/audit/batch`). No se añade ningún mapper de relectura nuevo. `shared/`, `customer/`, `provider/`, `catalog/`, `purchasing/` y `app/`: sin cambios de producción. |
| **Modifica** | No modifica ADR-001 a ADR-039. **Aplica** ADR-001 (el bridge es sin estado: lo que sabe de Datom es el payload que Datom envía), ADR-008/ADR-018 (nombre del puerto y del adaptador, selector global `erp.adapter`), ADR-009 (truncado: el lado esperado se compara ya truncado), ADR-023 (una proyección es un contrato de salida de una capacidad y vive en la capa de aplicación), ADR-025 (`EJEFAC`/`NUMFAC` nunca se comparan por igualdad), ADR-026 (`IDVENTA` es una secuencia técnica de Wingest), ADR-028 (`FORPAG` se compara por código; el nombre viene del catálogo), ADR-029 (el emparejamiento de líneas es por `NUMLIN`; `IDLINEA` se reserva en bloque atómico y no es una clave), ADR-034 (`COMENTAR` lleva la jerarquía codificada), ADR-035 (la rehidratación es el camino de lectura de producción) y ADR-037/038/039 (el ejercicio se almacena en dos dígitos; la clave natural es `(CAN, EJEALB, NUMALB)`; `SERFAC` es un atributo, nunca identidad). |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2 (puente sin estado); [ADR-009](./ADR-009-politica-truncado-campos-sync-erp.md) §2 (ida y vuelta frente a campo derivado); [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md) (la proyección es un contrato de salida de capacidad); [ADR-025](./ADR-025-estado-facturacion-albaranes-wingest.md) §2 (el estado de facturación lo pone Wingest); [ADR-029](./ADR-029-reserva-bloque-idlinea-reconciliacion-lineas-albaran.md) (el emparejamiento por `NUMLIN`); [ADR-034](./ADR-034-persistencia-jerarquia-lineas-albaran-comentar.md) (la jerarquía en `COMENTAR`); [ADR-035](./ADR-035-respuesta-sincronizacion-albaran-rehidratado.md) §2 (la rehidratación es read path de producción); [ADR-037](./ADR-037-notacion-ejercicio-fiscal-wingest.md) (el ejercicio en dos dígitos); [ADR-038](./ADR-038-identidad-albaran-excepcion-albaran-facturado.md) y [ADR-039](./ADR-039-identidad-agregado-sales-note.md) (la identidad del albarán); |
| **Enmiendas** | §6 E1 — el `field` de la discrepancia se identifica por **clave semántica** (`AuditColumnKey`), no por el nombre de la columna física; la traducción física vive en los mappers de infraestructura; §6 E2 — `unexpectedInErp` publica un DTO neutral, no una discrepancia. **Enmiendas posteriores**: [ADR-071](./ADR-071-columnas-de-referencia-auditables-albaran-venta.md) §6 E1 (§2.6: `CODPOSENV` y `FORPAG` salen de las columnas de sólo escritura y entran en el conjunto comparable) y §6 E2 (§2.10: la regla de comparación de `CODPOSENV` y la de `FORPAG`). |
| **Tracking** | [`odd/tasks/sales-note-consistency-audit.md`](../../../odd/tasks/sales-note-consistency-audit.md) |
| **Nota (2026-11-20)** | [ADR-071](./ADR-071-columnas-de-referencia-auditables-albaran-venta.md) **amplía el conjunto comparable** de la cabecera del albarán de venta: el código postal de envío (`CODPOSENV`) y la forma de pago (`FORPAG`) **salen de la lista de columnas write-only** y pasan a compararse, con el lado esperado resuelto contra el **valor canónico** (catálogo `CODPOS` para el código postal, código del catálogo de formas de pago para `FORPAG`). El motivo es el criterio de D1: una columna es auditable si su valor persistido se deriva de forma determinista del documento o de un catálogo consultable, el ERP externo no la recalcula y es reconstruible en el momento de auditar. Las **43** columnas write-only restantes siguen ciegas (Wingest las recalcula). Enmienda §2.6 y §2.10. |

---

## 1. Contexto

### 1.1 El hueco del requisito

La especificación tiene tres requisitos cercanos y **ninguno** cubre esta
necesidad:

| Requisito | Qué es | Estado |
|---|---|---|
| `RF-7b` (`docs/requirements/SPEC.md:334-344`) | *Validate Sales Delivery Note Deletion in External ERP*: comprobar si el albarán está facturado antes de borrarlo | **Implementado** dentro de `DeleteSalesNoteUseCase` (commit `9ad22d4`) |
| `RF-9b` (`SPEC.md:404`) / `RF-10b` (`SPEC.md:427`) | *Reconcile (Puntear) On-Account Delivery*: marcar una entrada contable como conciliada | Otro acto de negocio, sin relación con el albarán de venta |
| `RF-7c` (`SPEC.md:346-355`) | *Delete Sales Delivery Note in External ERP* | Implementado (ADR-036) |

`RF-7b` es el requisito que más se le parece —comprueba el estado de un
albarán en Wingest— pero su objeto es la **borrabilidad**, no la
**consistencia**. Por eso la auditoría necesita un requisito propio:
**`RF-7d` — Sales Delivery Note Consistency Audit**.

### 1.2 El puente no guarda estado de Datom

El bridge es **sin estado** (ADR-001): no persiste nada de Datom. Lo único
que sabe de "Datom" es el payload que Datom envía en cada llamada. De ahí se
sigue la forma del contrato:

- El endpoint unitario **no** puede ser `POST /api/sales-notes/{exercise}/{number}/audit`:
  sin el payload no hay contra qué comparar. Tal endpoint sólo podría
  comprobar existencia y estado de facturación — que es exactamente `RF-7b`,
  ya implementado.
- El endpoint unitario recibe, por tanto, el `SalesNoteDto` **completo** de
  Datom en el cuerpo.
- El endpoint por lotes recibe un rango de fechas **y** la lista de notas que
  Datom envió: el rango es lo que permite encontrar las notas que Wingest
  tiene y Datom no.

### 1.3 El techo de relectura

La rehidratación (ADR-035) es el camino de lectura de producción, y es
**lossy**: el agregado rehidratado devuelve `null` —o el valor por defecto
documentado— para todo lo que el ERP no persiste. De las **103** columnas
mapeadas de `albfacca` se rehidratan **58**; de las **31** de `albfacli`, se
rehidratan **19**.

Un diff campo a campo de *todas* las columnas exigiría **nuevos mappers de
relectura** para las 47 columnas de sólo escritura. **Esta ADR no los
añade**: el conjunto comparable es el simétrico actual y su ampliación es
explícitamente fuera de alcance (§2.6).

Además, comparar agregados de dominio produciría falsos positivos
sistemáticos:

- el viaje del dinero (importe de divisa ÷ tipo de cambio → × tipo de cambio)
  no es idempotente a escala 6 (`SalesNoteCurrencyConversion`,
  `sales/.../wingest/mapper/SalesNoteCurrencyConversion.java:16-37`);
- la escala de la columna (6 decimales) no es la escala del dominio
  (2 decimales) en la rehidratación
  (`SalesNoteTotalsMapper.scaledAmount`,
  `sales/.../wingest/mapper/totals/SalesNoteTotalsMapper.java:156-161`).

Por eso la comparación es **a nivel de columna física**, y **ambos lados se
normalizan con las mismas reglas de escritura**.

### 1.4 Dos trampas de vocabulario

Este repositorio ya usa "reconciliación" con dos significados distintos, y
el término "audit" es el que evita la colisión:

| Uso | Significado | Dónde |
|---|---|---|
| `WingestSalesNoteGateway.reconcileLines(...)` | **Upsert de líneas** por `NUMLIN` (ADR-029) | `sales/.../gateway/WingestSalesNoteGateway.java:186` |
| "Reconciliación" en la SPEC | **Punteo** contable | `SPEC.md:404`, `SPEC.md:427` |

⇒ El término de esta feature es **audit / consistency audit**. Ningún
endpoint, clase, código o código de discrepancia de esta feature usa
"reconcile".

---

## 2. Decisión

### 2.1 D1 — Requisito `RF-7d` y terminología "audit"

Se crea el requisito funcional **`RF-7d` — Sales Delivery Note Consistency
Audit** y esta ADR lo registra. Toda la nomenclatura de la feature es
*audit*: `audit`, `consistency audit`, `SalesNoteAudit*`.

*Por qué:* el nombre tiene que ser inequívoco frente a las dos trampas de
§1.4, y el requisito tiene que ser rastreable hasta un número de la SPEC.

### 2.2 D2 — Los dos endpoints, y por qué se rechaza la variante con parámetros de ruta

| Endpoint | Cuerpo | Respuesta |
|---|---|---|
| `POST /api/sales-notes/audit` | `SalesNoteDto` completo de Datom | 200 + informe |
| `POST /api/sales-notes/audit/batch` | `{ from, to, notes: [SalesNoteDto...] }` | 200 + informe |

La variante **`POST /api/sales-notes/{exercise}/{number}/audit` se descarta**:
sin el payload de Datom no hay nada contra qué comparar, y el único
comprobable sería la existencia y el estado de facturación — que es
`RF-7b`, ya implementado.

*Por qué:* el bridge no guarda estado de Datom (§1.2). La auditoría es una
**confrontación** entre lo que Datom cree y lo que Wingest tiene; el lado de
Datom tiene que llegar en la petición.

Los endpoints responden **200** aunque el informe contenga discrepancias: un
informe con discrepancias es un informe correcto. **400/422** se reservan
para un payload inválido.

### 2.3 D3 — Un puerto de auditoría dedicado, no una extensión del puerto CRUD

Se declara **`ErpSalesNoteAuditGateway`** en
`sales/note/application/ports/`, implementado por
**`WingestSalesNoteAuditGateway`** en la infraestructura (con
`@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`).

*Por qué:* `ErpSalesNoteGateway`
(`sales/.../application/ports/ErpSalesNoteGateway.java:11-26`) es el puerto
del CRUD del albarán: estado, alta, actualización y borrado. Una capacidad
de **diagnóstico de sólo lectura** no pertenece ahí: son contratos con
preguntas distintas, y mezclarlos obliga a cada implementador del puerto a
implementar una consulta que no usa. El nombre sigue la convención de
ADR-008 (`Erp<Capability>Gateway` / `<Vendor><Capability>Gateway`).

### 2.4 D4 — La comparación es a nivel de columna física, no de agregado de dominio

El lado **esperado** se construye con los escritores existentes
(`SalesNoteEntityMapper.toEntity(...)`,
`sales/.../wingest/mapper/SalesNoteEntityMapper.java:30-55`, y el equivalente
de línea), de modo que las reglas de truncado, escala y divisa son
**las mismas** que en la escritura real. El lado **real** es la fila
persistida, leída tal cual.

*Por qué:* (§1.3) el agregado rehidratado es *lossy* y el viaje del dinero no
es idempotente. Comparar columnas, con el mismo normalizador a ambos lados,
hace que la diferencia sea **exacta** en lugar de aproximada.

El comparador es una **función pura** (`SalesNoteSnapshotComparator`) sobre
dos instantáneas: agnóstico de ERP, sin Spring y sin base de datos, y por
tanto testeable en milisegundos.

### 2.5 D5 — La instantánea es un contrato vendor-neutral de la capa de aplicación

La instantánea (`SalesNoteAuditSnapshot`, `SalesNoteLineAuditSnapshot`) vive
en la **capa de aplicación**, como `record`, con el valor de cada columna
comparable expresado como `String`.

*Por qué:* sigue el precedente de `ExternalSalesNoteStatus`
(`sales/.../application/usecase/ExternalSalesNoteStatus.java`) y la regla de
ADR-023: una proyección es el **contrato de salida de una capacidad**, no un
artefacto de infraestructura. Si viviera en `infrastructure`, la capa de
aplicación tendría que importarla y el guard `ApplicationLayerDependencyTest`
fallaría.

### 2.6 D6 — El conjunto comparable es el conjunto simétrico (enmendado por ADR-071 §6.1 E1)

**Método de enumeración.** Para cada mapper de cabecera
(`identification/`, `dates/`, `billing/`, `totals/`, `tax/`, `shipping/`,
`commercial/`, `currency/`, `references/`, `audit/`) y de línea
(`identification/`, `item/`, `pricing/`, `logistics/`, `traceability/`,
`headerData/`) se listan las columnas **escritas** (`toEntity` /
`updateEntity` / `writeXxx`) y las **releídas** (`toDomain*`). Una columna es
**comparable** si y sólo si aparece en **ambas** listas.

**Resultado de la enumeración.**

| Tabla | Columnas mapeadas | Conjunto simétrico (escrita ∧ relectura) | **Conjunto comparable de la auditoría** |
|---|---|---|---|
| `albfacca` | 103 | 58 | **58** = (58 simétricas − 2 exclusiones de cabecera) + `CODPOSENV` y `FORPAG` (ADR-071 §6.1 E1) |
| `albfacli` | 31 | 19 | **17** |

**Las cuatro exclusiones (simétrico → comparable).**

| Columna | Motivo |
|---|---|
| `albfacca.NUMALB` | Es parte de la clave natural `(CAN, EJEALB, NUMALB)` (ADR-036/039): identifica la fila, luego **no puede** diferir — la fila se ha buscado por ella. No es un campo comparable, es la identidad. |
| `albfacca.CODREP` | ADR-027: la relectura traduce `null`, `NONE` (4) y **cualquier código desconocido** a la *ausencia* de agente. El código almacenado no es un valor comparable, es una presencia. |
| `albfacli.CODREP` | La línea guarda una **copia desnormalizada** del agente de su cabecera, con la misma lectura degenerada de ADR-027. La cabecera es la autoridad de ese dato. |
| `albfacli.NUMPEDCLI` | La línea guarda una **copia desnormalizada** de `references.customerOrderReference`, cuya relectura de cabecera es `null` por diseño (`SalesNoteReferencesMapper.toDomain`, `sales/.../wingest/mapper/references/SalesNoteReferencesMapper.java:41-49`). No es un campo propio de la nota persistida. |

> **La aritmética del conjunto comparable cambia con ADR-071 §6.1 (E1).**
> `CODPOSENV` y `FORPAG` **no** pertenecen al conjunto simétrico: siguen sin
> relectura en el read path —que continúa devolviendo `deliveryAddress == null`
> (ADR-035, ADR-066 §1.4) y rehidrata el nombre de la forma de pago desde la
> proyección del catálogo, nunca desde la columna (ADR-028)—. Entran por el
> criterio de **columna auditable** de ADR-071 §2.1 D1, no por simetría. La
> identidad "comparable = simétrico − exclusiones" pasa, por tanto, a ser
> "comparable = (simétrico − exclusiones) + 2 (ADR-071 §6.1 E1)".

> **Enmendado por §6.1 (E1):** este conjunto de columnas comparables **no
> cambia**; lo que cambia es **cómo se identifica** la columna en el
> informe: por clave semántica (`AuditColumnKey`), no por nombre de columna
> física. La traducción vive en los mappers de infraestructura.

**Las 58 columnas de cabecera comparables** (56 del conjunto simétrico —58
menos las dos exclusiones de cabecera— más `CODPOSENV` y `FORPAG`, incorporadas
por ADR-071 §6.1 E1).

`EJEALB`, `CODCLI`, `SERFAC`, `FECALB`, `FECENT`, `FECPED`, `TIPFAC`,
`NUMPAG`, `PRIPAG`, `DIAPAG1`, `DIAPAG2`, `CODTRA`, `TIPPOR`, `IMPPOR`,
`TRACKING`, `WEBTRACKING`, `PESO`, `SUPED`, `OBSERVA`, `OBSINT`, `REGIVA`,
`TPCIVA1..5`, `CODDIV`, `ULTVAL`, `IMPBAS1..5`, `IMPIVA1..5`, `TANIRPF`,
`IMPBASIRPF`, `IMPIRPF`, `TOTFAC`, `TOTDIV`, `GASFINDIV`, `IMPIRPFDIV`,
`IBIRPFDIV`, `IMPBAS1DIV..5DIV`, `IMPIVA1DIV..5DIV`, `CODPOSENV`, `FORPAG`.

**Las 17 columnas de línea comparables.**

`NUMLIN`, `CODART`, `DESMOD`, `COMENTAR`, `CANPED`, `PREVEN`, `PRECOS`,
`TANDTO`, `SUBTOT`, `NETO`, `TIPIVAART`, `FECENT`, `FECGAR`, `PESO`, `SERIE`,
`PREDIV`, `SUBTOTDIV`.

**Columnas de sólo escritura, excluidas de la comparación.** 43 columnas de
cabecera —`CAN`, `ENTPAG`, `TARCLI`, `CODZONENV`,
`USUPROP`, `FIRCLI4`, `ULTLIN`, `IVAOBS`, `TPCREC1..5`, `ESIMPBAS1..4`,
`NETO`, `TOTCOS`, `IMPDESPRO`, `IMPREC1..5`, `DESPRODIV`, `IMPPORDIV`,
`PUNVERDIV`, `IMPREC1DIV..5DIV`, `EJEFAC`, `NUMFAC`, `CODUSU`, `USUARIO`,
`CODOPE`, `SEMANA`, `COMUNICA`, `IDVENTA`, `IMPPORMAN`, `WEBNUM`— y 12 de
línea —`CAN`, `EJEALB`, `NUMALB`, `IDRECNO`, `IDLINEA`, `CODCLI`, `CODUSU`,
`CANSER`, `CODALM`, `FECCAD`, `UBICA`, `PUNVERDIV`— no se releen nunca.

> **Enmendado por [ADR-071](./ADR-071-columnas-de-referencia-auditables-albaran-venta.md)
> §6.1 (E1):** `CODPOSENV` (código postal de la dirección de envío) y `FORPAG`
> (código de la forma de pago) **salen** de esta enumeración y **entran** en el
> conjunto comparable de la cabecera, que pasa de **56** a **58** columnas, con
> las claves semánticas `DELIVERY_POSTAL_CODE` y `PAYMENT_METHOD`.
>
> El motivo es que el criterio de enumeración de esta sección —"escrita ∧
> relectura"— no captura la condición real: **una columna es auditable si su
> valor persistido se deriva de forma determinista del documento que envía
> Datom o de un catálogo consultable, el ERP externo no la recalcula ni la
> deriva, y es reconstruible en el momento de auditar** (ADR-071 §2.1 D1).
> `CODPOSENV` cumple las tres condiciones desde ADR-066 —el bridge persiste el
> **código canónico** del catálogo `CODPOS`, y ese catálogo es consultable— y
> `FORPAG` las cumple porque el auditor ya resolvía la proyección de la forma de
> pago para construir el lado esperado. La enumeración pasa a ser de **43**
> columnas write-only de cabecera.
>
> Las **43** columnas write-only restantes siguen ciegas **a propósito**: las
> recalcula o las deriva el ERP externo (`NETO`, `TOTCOS`, `CODZONENV`,
> `TARCLI`, `IDVENTA`, `EJEFAC`, `NUMFAC`, …), de modo que su valor persistido
> no es una función del documento que envía Datom. El criterio de D1 es
> **extensible**: cualquier columna write-only futura que cumpla las tres
> condiciones podrá entrar en el conjunto comparable.

**`NETO` y `TOTCOS` de cabecera: no comparables.** No tienen relectura (el
camino de lectura recalcula la base imponible a partir del desglose de las
líneas, `SalesNoteTotalsMapper.toDomain`, y `TOTCOS` no tiene ninguna fuente
en el dominio). Se **declaran no comparables**; no se recalculan, porque el
cálculo de `NETO` en escritura y el del read path no tienen por qué coincidir
al dígito.

**Ampliar el conjunto está fuera de alcance.** Esta ADR **no** añade mappers
de relectura para las columnas de sólo escritura. Hacerlo sería otra feature.

### 2.7 D7 — El modelo de discrepancias: `record` en `application/dto/`, no `Result<T,E>`

`SalesNoteDiscrepancyDto`:

| Campo | Tipo | Nota |
|---|---|---|
| `documentKey` | `String` | `"2026/000123"` |
| `scope` | `HEADER` \| `LINE` | |
| `lineNumber` | `Integer` | `null` en cabecera |
| `code` | `DiscrepancyCode` | vocabulario cerrado |
| `field` | `String` | `"CUSTOMER_CODE"`, `"lines[3].ORDERED_QUANTITY"` |
| `expectedValue` | `String` | |
| `actualValue` | `String` | |
| `severity` | `ERROR` \| `WARNING` | |

> **Enmendado por §6.1 (E1):** el `field` es hoy la **clave semántica** de la
> columna comparada (`CUSTOMER_CODE`, `lines[3].ORDERED_QUANTITY`), no el
> nombre de la columna física. La forma del campo no cambia.

`DiscrepancyCode` (vocabulario cerrado): `NOTE_MISSING_IN_ERP`,
`NOTE_UNEXPECTED_IN_ERP`, `LINE_MISSING_IN_ERP`, `LINE_UNEXPECTED_IN_ERP`,
`HEADER_FIELD_MISMATCH`, `LINE_FIELD_MISMATCH`.

Severidades: `ERROR` para documentos y líneas ausentes y para importes y
clientes discrepantes; `WARNING` para las diferencias derivadas del
truncado y para las notas de más en el ERP. **`NOTE_UNEXPECTED_IN_ERP` es
`WARNING`**: una nota que Datom no envió puede ser una nota creada en
Wingest por otro canal, no un error del bridge.

*Por qué no `Result<T,E>`:* un informe con discrepancias es un **informe
correcto**. `Result` modelaría "fallo" donde sólo hay "contenido". Además,
`sales` ya tiene su propia convención (excepción → cuerpo `{error, message}`)
y esta feature no la cambia.

### 2.8 D8 — El emparejamiento de líneas es por `NUMLIN`; `IDLINEA` e `IDRECNO` nunca son claves

Las líneas se emparejan por **`NUMLIN`**, la misma regla de ADR-029 que usa
`WingestSalesNoteGateway.reconcileLines(...)`
(`sales/.../gateway/WingestSalesNoteGateway.java:186`).

`IDLINEA` es una **secuencia técnica global** que el servicio de contadores
reserva en bloque atómico (`+N` en un único `UPDATE`, ADR-029): no es
estable entre versiones del documento y no puede ser una clave de
comparación. `IDRECNO` es la clave primaria de la fila (`identity`). Ninguno
de los dos aparece como `field` ni como clave de emparejamiento.

### 2.9 D9 — La consulta de rango: `FECALB` inclusivo y canal fijo `CAN = 'B'`

El endpoint por lotes necesita **una consulta de rango nueva** en
`WingestSalesNoteJpaRepository`, que hoy sólo expone
`findByIdCanAndIdEjealbAndIdNumalb` (`WingestSalesNoteJpaRepository.java:13`)
y `findBillingStatusByIdCanAndIdEjealbAndIdNumalb` (`:25`).

Semántica:

- El rango es **`FECALB` ∈ `[from, to]`, con ambos extremos incluidos** —la
  fecha de emisión del albarán, no su ejercicio.
- El canal es el **fijo** `CAN = 'B'` (`SalesNoteDefaults.CHANNEL`).

*Por qué por fecha y no por ejercicio:* un rango que cruza la frontera de
año se resuelve de forma natural con `FECALB`; por ejercicio haría falta
descomponer el rango en dos tramos, con la ambigüedad de un ejercicio de dos
dígitos (ADR-037) y la de un rango que abarca varios ejercicios.

### 2.10 D10 — Las reglas de comparación que evitan falsos positivos

| Columna | Regla |
|---|---|
| Texto (`SUPED`, `TIPPOR`, `TRACKING`, `WEBTRACKING`, `NUMPEDCLI`, `DESMOD`) | Se compara el valor **ya truncado por el escritor** contra el almacenado. Los topes están en `SalesNoteDefaults` (`sales/.../wingest/mapper/SalesNoteDefaults.java:14-23`): `SUPED` 30, `TIPPOR` 75, `TRACKING` 15, `WEBTRACKING` 50, `NUMPEDCLI` 30, `DESMOD` 50. |
| `CODPOSENV` | **Enmendado por [ADR-071](./ADR-071-columnas-de-referencia-auditables-albaran-venta.md) §6.2 (E2).** Se compara el **código postal canónico del catálogo `CODPOS`** —el mismo valor que el escritor persistiría hoy, resuelto con la política por país de ADR-016/ADR-017— contra el valor almacenado. Tipo **`EXACT`** (severidad `ERROR`): el escritor ya trunca a `CODPOSENV_MAX` (10) y la columna física es `≤ 10`, así que ambos lados llegan truncados y una diferencia es real, no un artefacto de truncado. Si el catálogo **no resuelve** el código postal, la auditoría responde **422 `postal_code_not_found`**, igual que hace con la forma de pago. |
| `DESMOD` | **Inconsistencia preexistente que se deja constancia**: el DDL admite `varchar(100)` (`SalesNoteLineEntityItem.desmod`) y el escritor trunca a 50. No se corrige aquí. |
| Importes | Se comparan a **escala 6 en divisa base**, sin pasar por el viaje del dominio. Escalas: `DecimalScales.COLUMN_SCALE` 6 (la escala física de la columna, `shared/.../domain/valueobjects/money/DecimalScales.java`), `TAX_RATE_SCALE` 3, `WITHHOLDING_RATE_SCALE` 2, `EXCHANGE_RATE_SCALE` 8 (`SalesNoteDefaults.java:29-32`). |
| Fechas (`FECALB`, `FECENT`, `FECPED`, `FECGAR`) | Se comparan como `LocalDate`: el escritor guarda `atStartOfDay()` (`SalesNoteDatesMapper.writeDates`, `sales/.../wingest/mapper/dates/SalesNoteDatesMapper.java:27-42`) y Wingest puede haber tocado la parte de hora. |
| `SERIE` | Se compara como **conjunto**: la lectura acepta `,` y `;` (`SalesNoteLineTraceabilityMapper.SERIAL_SEPARATOR_PATTERN`, `sales/.../wingest/mapper/line/SalesNoteLineTraceabilityMapper.java:25`). |
| `COMENTAR` | Se compara el **envoltorio de jerarquía decodificado**, no el texto bruto (ADR-034, `LineCommentCodec.decode`). |
| `TANDTO` | Sólo se guarda el porcentaje combinado; un descuento `FIXED_AMOUNT` colapsa a 0 (`SalesNoteLinePricingMapper.discountPercentage`, `sales/.../wingest/mapper/line/SalesNoteLinePricingMapper.java:127-140`). Como el lado esperado lo produce el mismo escritor, el valor esperado ya es el 0: **la comparación es exacta**, pero el descuento de Datom **no** es recuperable desde la columna y no se informa. |
| `FORPAG` | **Enmendado por [ADR-071](./ADR-071-columnas-de-referencia-auditables-albaran-venta.md) §6.2 (E2).** Se compara el **código** contra el valor almacenado; el **nombre** viene de la descripción del catálogo (`FORPAG.des` vía `PaymentMethodProjection`), nunca de la columna (ADR-028). Tipo **`EXACT`** (severidad `ERROR`): la columna es `char(2)` y ambos lados llegan ya normalizados. |
| `NETO` / `TOTCOS` (cabecera) | **No comparables** (§2.6). |
| `EJEFAC` / `NUMFAC` | Los pone Wingest al facturar: **nunca** se comparan por igualdad (ADR-025). |
| `CODREP` | No comparable (ADR-027, §2.6). |
| Bloque de auditoría de `albfacca` (`CODUSU`, `USUARIO`, `CODOPE`, `SEMANA`, `COMUNICA`, `IDVENTA`, `IMPPORMAN`, `WEBNUM`) | Sólo escritura: no comparable. |

**Campos de Datom que nunca llegan a Wingest y, por tanto, se descartan de
cualquier comparación.**

| Ámbito | Campos |
|---|---|
| Cabecera | `customer.tradeName`; la dirección de entrega salvo su `postalCode` (sólo se persiste `CODPOSENV`); `shippingDetails.packageCount`; `carrier.name`; `references.customerOrderReference`; `references.webOrderReference` (sólo como `WEBNUM` numérico, y 0 si no es numérico); `taxConfiguration.vatExemption` (`ESIMPBAS*` siempre a `false`); `paymentMethod.paymentMethod` (sólo viaja el código `FORPAG`). |
| Línea | `intrastatCode` (no hay columna arancelaria); `batches`; `warranty.type` (sólo viajan los días); el `taxInfo.vatRate` de la línea (la tabla guarda sólo la **categoría**). |

### 2.11 D11 — El lote reutiliza el caso de uso unitario

Los dos endpoints comparten **un único componente de auditoría por nota**. El
caso de uso por lotes **itera** ese componente y añade **un único paso
propio del lote**: restar el conjunto de claves naturales de Datom del
resultado de la consulta de rango, para emitir `NOTE_UNEXPECTED_IN_ERP`
(`WARNING`) por cada nota que Wingest tiene en el rango y Datom no envió.

*Por qué:* el lote **no** reimplementa la comparación. Dos implementaciones
de la comparación acabarían divergiendo, y el informe por lotes dejaría de
ser la suma de los informes unitarios.

---

## 3. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| **Comparar los agregados de dominio rehidratados** | La rehidratación es *lossy* (`null` para todo lo que el ERP no persiste) y el viaje del dinero (÷ tipo → × tipo) más la diferencia de escala 6dp/2dp producen falsos positivos sistemáticos (§1.3). |
| **El endpoint unitario con parámetros de ruta (`/{exercise}/{number}/audit`)** | Sin el payload de Datom no hay contra qué comparar: sólo se podría comprobar existencia y facturación, que es `RF-7b`, ya implementado (§2.2). |
| **Extender `ErpSalesNoteGateway` en lugar de un puerto dedicado** | Mezclaría el CRUD del albarán con una capacidad de diagnóstico de sólo lectura, con preguntas y readership distintas; cada implementador del puerto cargaría con una consulta que no usa (§2.3). |
| **`Result<T,E>` como portador de las discrepancias** | Un informe con discrepancias es un informe correcto, no una llamada fallida; y `Result` no puede transportar una lista con severidades por campo (§2.7). |
| **Emparejar las líneas por `IDLINEA`** | `IDLINEA` es una secuencia técnica global reservada en bloque atómico (ADR-029): cambia entre versiones del documento y no identifica la línea de negocio. `IDRECNO` es la PK `identity` de la fila (§2.8). |
| **Consultar el rango por ejercicio en lugar de por `FECALB`** | Un rango que cruza la frontera de año exigiría descomponerlo en tramos y arrastraría la ambigüedad del ejercicio de dos dígitos (ADR-037) (§2.9). |
| **Ampliar el conjunto comparable a las columnas de sólo escritura** | Exigiría **nuevos mappers de relectura** —otra feature— y compararía columnas cuyo valor es una constante del bridge (`CODUSU`, `USUARIO`, `SEMANA`, …), que nunca podrían discrepar (§2.6). |
| **Un único endpoint con un parámetro de modo (unitario / lote)** | Dos contratos HTTP con cuerpos distintos se corresponden con dos endpoints; el cuerpo del lote (`{from, to, notes}`) no es un superconjunto del unitario. |

---

## 4. Consecuencias

### Positivas

- Datom obtiene, por primera vez, una **confrontación automática** entre su
  albarán y el de Wingest, sin tocar el ERP.
- El informe es **accionable**: cada discrepancia lleva documento, campo,
  valor esperado, valor real y severidad.
- El comparador es **puro**: se testea sin Spring, sin contenedor y sin
  base de datos, y sin mocks del SUT.
- El conjunto comparable es **explícito y auditable**: cada columna
  excluida está enumerada con su motivo.
- El lote es la **suma** de los informes unitarios más el paso de "notas de
  más", sin una segunda implementación de la comparación.
- La auditoría es **idempotente y de sólo lectura**: no avanza contadores ni
  altera el estado de facturación.

### Negativas / costes

- La auditoría **no ve** las 47 columnas de sólo escritura: un desvío en
  `WEBNUM`, `SEMANA` o `IDVENTA` no se detecta.
- `NETO` y `TOTCOS` de cabecera **no se comparan**: un desvío en el coste
  total persistido no se detecta.
- `TANDTO` **no es reversible**: la columna sólo guarda el porcentaje
  combinado, así que un descuento `FIXED_AMOUNT` de Datom es indistinguible
  de "sin descuento" en la fila persistida.
- `CODREP` **no se compara**: la relectura de ADR-027 colapsa `NONE` y los
  códigos desconocidos a la ausencia de agente, de modo que el código
  almacenado no es un valor comparable.
- La consulta de rango es **una consulta nueva** sobre `albfacca`, con el
  coste correspondiente sobre tablas grandes.
- El contrato unitario **obliga a Datom a enviar el payload completo** en
  cada auditoría: es más tráfico que un endpoint con clave.

### Neutras

- El informe de auditoría es un **200**, incluso con discrepancias: quien
  llama debe leer el cuerpo para saber si hay diferencias.
- El bridge sigue siendo **sin estado**: la auditoría no deja rastro de las
  auditorías realizadas.
- Se introduces un vocabulario nuevo (`audit`) junto al ya existente
  (`reconcile`, punteo, reconciliación de líneas), lo que obliga a cuidar
  la nomenclatura.

---

## 5. Trazabilidad

- Requisito funcional: **`RF-7d`** (nuevo) — *Sales Delivery Note Consistency
  Audit* (`docs/requirements/SPEC.md`).
- Documento de seguimiento:
  [`odd/tasks/sales-note-consistency-audit.md`](../../../odd/tasks/sales-note-consistency-audit.md).

| Decisión | Tarea del documento de seguimiento | ADRs de los que depende |
|---|---|---|
| D1 — `RF-7d` y terminología "audit" | §Scope, §Progress | [ADR-024](./ADR-024-english-only-codebase-language-convention.md) |
| D2 — Los dos endpoints y el rechazo de la variante con ruta | T9 | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md), [ADR-035](./ADR-035-respuesta-sincronizacion-albaran-rehidratado.md) |
| D3 — Puerto de auditoría dedicado | T3, T4.1 | [ADR-008](./ADR-008-erp-gateway-naming-convention.md), [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md), [ADR-002](./ADR-002-stack-tecnológico.md) |
| D4 — Comparación a nivel de columna | T6, T2 | [ADR-009](./ADR-009-politica-truncado-campos-sync-erp.md), [ADR-035](./ADR-035-respuesta-sincronizacion-albaran-rehidratado.md) |
| D5 — Instantánea vendor-neutral en `application/` | T2 | [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md), [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) |
| D6 — Conjunto comparable (56 + 17) | T1 | ADR-009, ADR-025, ADR-027, ADR-028, ADR-037 |
| D7 — Modelo de discrepancias | T5 | [ADR-024](./ADR-024-english-only-codebase-language-convention.md) |
| D8 — Emparejamiento por `NUMLIN` | T6.2 | [ADR-029](./ADR-029-reserva-bloque-idlinea-reconciliacion-lineas-albaran.md), [ADR-026](./ADR-026-dualidad-contadores-wingest.md) |
| D9 — Consulta de rango por `FECALB` | T4.2, T10 | [ADR-037](./ADR-037-notacion-ejercicio-fiscal-wingest.md), [ADR-036](./ADR-036-eliminacion-albaran-venta-wingest.md), [ADR-039](./ADR-039-identidad-agregado-sales-note.md) |
| D10 — Reglas anti-falso-positivo | T6.3, T10.3 | [ADR-009](./ADR-009-politica-truncado-campos-sync-erp.md), [ADR-025](./ADR-025-estado-facturacion-albaranes-wingest.md), [ADR-028](./ADR-028-unificacion-mapeo-formas-pago-wingest.md), [ADR-034](./ADR-034-persistencia-jerarquia-lineas-albaran-comentar.md) |
| D11 — Reutilización del caso de uso unitario | T8 | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) |

| Criterio de aceptación | Test previsto |
|---|---|
| El informe unitario lista las discrepancias de una nota | `AuditSalesNoteUseCaseTest` |
| Una nota ausente en Wingest produce `NOTE_MISSING_IN_ERP` `ERROR` | `AuditSalesNoteUseCaseTest` |
| Una diferencia de cabecera produce un `HEADER_FIELD_MISMATCH` por columna | `SalesNoteSnapshotComparatorTest` |
| Las líneas se emparejan por `NUMLIN` y `IDLINEA`/`IDRECNO` no son claves | `SalesNoteSnapshotComparatorTest` |
| El lote añade `NOTE_UNEXPECTED_IN_ERP` `WARNING` | `AuditSalesNoteBatchUseCaseTest` |
| La consulta de rango es inclusiva y filtra por `CAN = 'B'` | `WingestSalesNoteAuditGatewayIT` |
| Los endpoints devuelven 200 con y sin discrepancias | `SalesNoteAuditControllerTest` |
| Un payload inválido devuelve 400/422 | `SalesNoteAuditControllerTest` |

---

## 6. Enmiendas

### 6.1 E1 — El `field` de la discrepancia se identifica por clave semántica, no por columna física

> **Enmienda:** §2.4 (D4), §2.6 (D6) y §2.7 (D7). **No cambia** el conjunto
> comparable de columnas (56 de cabecera + 17 de línea en `sales`), ni la
> granularidad de la comparación, ni la forma del contrato HTTP.

**Decisión enmendada.** El campo `field` de `SalesNoteDiscrepancyDto` deja de
contener el **nombre de la columna física** de Wingest y pasa a contener la
**clave semántica** de la columna comparada, con la misma gramática:

| Antes (nombre físico) | Ahora (clave semántica) |
|---|---|
| `"CODCLI"` | `"CUSTOMER_CODE"` |
| `"TOTFAC"` | `"TOTAL_AMOUNT"` |
| `"lines[3].CANPED"` | `"lines[3].ORDERED_QUANTITY"` |
| `"lines[3].PREVEN"` | `"lines[3].UNIT_PRICE"` |

**Por qué.** ADR-042 exige que el contrato REST público hable **sólo tokens
semánticos en inglés** y que los códigos físicos vivan exclusivamente en los
traductores de infraestructura. El `field` era la única fuga que quedaba:
exponía `CODCLI` y `lines[3].CANPED` al consumidor (Datom). Con la
enmienda, el contrato HTTP no menciona ninguna columna de ningún ERP.

**Cómo.** La instantánea compartida (`shared/application/audit/`) es
**vendor-neutral** y sus mapas de columnas van tipados por
`AuditColumnKey`:

- `AuditSnapshot.columns` y `AuditLineSnapshot.columns` son
  `Map<AuditColumnKey, AuditColumn>`;
- `AuditDiscrepancy.field` es un `AuditColumnKey` (anulado cuando la
  ausencia del documento es la discrepancia);
- el renderizado del `field` público (`KEY` en cabecera, `lines[N].KEY` en
  línea) vive en **un solo sitio**, `AuditFieldLabel.of(...)`, en el motor
  compartido: ningún módulo reimplementa la gramática.

**Dónde vive la traducción.** El nombre físico de la columna **desaparece de
la clave del mapa**, pero no del adaptador: los mappers de infraestructura
(`sales/.../wingest/mapper/snapshot/SalesNoteAuditSnapshotMapper.java`)
siguen leyendo los getters de la entidad —`getCodcli()`, `getTotfac()`…— y
traducen cada columna física a su clave semántica al construir la
instantánea. Esa es la **única** frontera donde el nombre físico existe, y
pertenece al adaptador Wingest, no al motor.

**Consecuencia para el consumidor.** El `field` del contrato es un cambio
**del valor** (columna física → clave semántica), no de su forma: el JSON
sigue siendo una `String` con `KEY` en cabecera y `lines[N].KEY` en línea.
Datom debe traducir la clave semántica a su propio vocabulario si quiere
mostrar el nombre de la columna; el bridge ya no lo hace por él.

**Alcance.** El motor compartido no menciona ningún nombre de columna
física. `UnexpectedPurchaseNote` (lote de compra) conserva sus columnas
físicas por decisión explícita de ADR-046 §2.5 y **no** entra en esta
enmienda.

### 6.2 E2 — `unexpectedInErp` publica un DTO neutral, no una discrepancia

> **Enmienda:** §2.7 (D7) y §2.11 (D11). **No cambia** el motor de auditoría, el conjunto
> comparable de columnas, la granularidad de la comparación, ni el endpoint
> `POST /api/sales-notes/audit/batch`. **Es un cambio de contrato publicado.**

**Decisión enmendada.** La sección `unexpectedInErp` del informe por lotes deja de reutilizar el
DTO de discrepancia (`SalesNoteDiscrepancyDto`) y publica un DTO propio y **neutral**:
`UnexpectedSalesNote`.

**Por qué.** `SalesNoteDiscrepancyDto` tiene ocho componentes, y en el papel de "hallazgo" cinco
de ellos eran **permanentemente nulos**: `scope`, `lineNumber`, `field`, `expectedValue` y
`actualValue`. El `scope` además valía `"HEADER"`, que no significaba nada en ese contexto. El
consumidor recibía una corriente de `null` y tenía que saber cuáles eransignificantivos.

El DTO nuevo publica **sólo lo que informa**:

| Componente | Tipo | Valor |
|---|---|---|
| `type` | `AuditDiscrepancyCode` | siempre `NOTE_UNEXPECTED_IN_ERP` |
| `documentKey` | `String` | clave natural del albarán que el ERP tiene y Datom no envió |
| `severity` | `AuditDiscrepancySeverity` | siempre `WARNING` |

**Neutralidad.** El DTO **no** publica nombres de columnas físicas de Wingest (`CAN`, `EJEALB`,
`NUMALB`, `FECALB`, `CODPRO`, `TOTFAC`), a diferencia del DTO equivalente de `purchase`
(`UnexpectedPurchaseNote`), que sí lo hace por decisión explícita de ADR-046 §6.2 E2 y ADR-049 y
que **no cambia**: es un contrato ya publicado.

**Consecuencia para el consumidor.** Los elementos de `unexpectedInErp` pierden cinco componentes
siempre nulos y el campo `code` pasa a llamarse `type`. El resto del informe
(`results[]`, `results[].discrepancies[]`, `from`, `to`) no cambia, y
`POST /api/sales-notes/audit` (nota unitaria) tampoco.

**Tracking.** [`odd/tasks/batch-07-final-cleanup-and-residual-debt.md`](../../../odd/tasks/batch-07-final-cleanup-and-residual-debt.md) — TASK-33.
