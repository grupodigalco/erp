# ADR-037: La notación del ejercicio fiscal en Wingest (siempre dos dígitos)

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-05 |
| **Alcance** | `shared/`: la invariante y la factoría validada del VO `Exercise` (`shared/domain/valueobjects/fiscal/`) y la forma física de la clave del contador (`NewContadorEntityId`). `sales/`: la normalización del ejercicio en el punto único de la infraestructura de `sales` (`SalesNoteIdentificationMapper.toStoredExercise(...)`) y su uso en la cabecera, en las líneas y en las tres consultas del adaptador (`WingestSalesNoteGateway`). Sin cambios en el contrato HTTP. `customer/`, `provider/`, `catalog/`, `purchasing/` y `app/`: sin cambios de producción. |
| **Modifica** | No modifica ADR-001 a ADR-036. **Aplica** ADR-007 (las dos vías de construcción: `create(...)` valida, el constructor canónico es el bypass), ADR-009 (el ejercicio es un campo de ida y vuelta: no se trunca, se **normaliza** a la forma física del ERP), ADR-025 (§2: `EJEFAC numeric(2,0)`, la única columna de ejercicio verificada contra el DDL real), ADR-026 (los dos linajes de contadores y la clave física del contador), ADR-035 (la respuesta rehidratada devuelve el estado persistido) y ADR-036 (la clave natural `(CAN, EJEALB, NUMALB)` y el orden del borrado en cascada). |
| **Decisiones relacionadas** | [ADR-007](./ADR-007-two-path-vo-construction.md) §3.1 (las dos vías de construcción); [ADR-009](./ADR-009-politica-truncado-campos-sync-erp.md) §2 (ida y vuelta frente a campo derivado); [ADR-025](./ADR-025-estado-facturacion-albaranes-wingest.md) §2 (el DDL real de `albfacca`); [ADR-026](./ADR-026-dualidad-contadores-wingest.md) (los dos linajes de contadores); [ADR-035](./ADR-035-respuesta-sincronizacion-albaran-rehidratado.md) §2 (la confrontación de campos de la respuesta rehidratada); [ADR-036](./ADR-036-eliminacion-albaran-venta-wingest.md) §2.2 y §2.4 (la clave natural y la cascada del borrado); |
| **Tracking** | [`odd/tasks/sales-note-exercise-notation.md`](../../../odd/tasks/sales-note-exercise-notation.md) |

---

## 1. Contexto

### 1.1 El síntoma: un ejercicio de dos dígitos es un 400

`Exercise.create(...)` (`shared/domain/valueobjects/fiscal/Exercise.java`) sólo
admitía un valor entre 1900 y 2100. Un `DELETE /api/sales-notes/26/42` respondía
**400 `validation`** —*"Invalid exercise '26': must be between 1900 and 2100"*—
**antes de tocar el ERP**, aunque el albarán existiese en Wingest.

El rechazo era una decisión de **rango**, no de **sintaxis**: el dominio
aceptaba cuatro dígitos y rechazaba dos, sin saber nada del ERP externo. La
distinción que faltaba es la de **sintaxis vs. existencia**: un ejercicio bien
formado que no está en el ERP es un **404**, nunca un error de validación.

### 1.2 La representación física del ERP no estaba cerrada en el repositorio

El DDL real de `albfacca` y `albfacli` **no está en este repositorio**, de modo
que la anchura de `EJEALB` era, hasta esta ADR, una inferencia:

| Evidencia | Estado |
|---|---|
| `albfacca.EJEFAC numeric(2,0) DEFAULT 0 NOT NULL` | **Verificado** contra el DDL real de `albfacca` (ADR-025 §2) — la **única** columna de ejercicio verificada |
| Mapa de columnas acordado: `albfacca.EJEALB numeric(2,0)`, `albfacli.EJEALB numeric(2,0)` | **Cerrado por la decisión del propietario** (D0, §2.1): la columna es `numeric(2,0)`, siempre. El DDL físico sigue sin estar en este repositorio (`odd/tasks/sales-note-albfacca-entity.md`, `odd/tasks/sales-note-albfacli-entity.md`) |
| `newcontador.EJE numeric(2,0)` | Acordado (ADR-026) |

Y los ITs **no** podían probarlo: Hibernate **ignora `precision` y `scale` sobre
un `Integer`** (`NewContadorEntityId.eje` los declara y el DDL que generan los
ITs es `int`, no `numeric(2,0)`). El IT de `sales` sólo asserta **nombres** de
columna, nunca tipos.

### 1.3 El riesgo del contrato de ida y vuelta

El bridge escribía el ejercicio **tal cual** lo enviaba Datom
(`SalesNoteIdentificationMapper`, `SalesNoteLineIdentificationMapper`), sin
normalizar ni truncar (ADR-009 §2: el ejercicio es un campo de ida y vuelta).
Con una columna `numeric(2,0)`, escribir 2026 no cabe: **la escritura
sobrepasaba la columna** en cuanto la producción se cablease (AGENTS.md §6.2:
el `spring.datasource.url` de producción todavía no está configurado, así que
el desborde nunca se ha materializado).

---

## 2. Decisión

### 2.1 D0 — Wingest es un sistema externo cerrado: el ejercicio son dos dígitos

**El ERP externo es un sistema cerrado: la columna `EJEALB` es, y será,
`numeric(2,0)`.** El ejercicio fiscal se almacena **siempre con dos dígitos**.

Esta decisión es del **propietario**, y cierra la pregunta que la primera
versión de esta ADR dejaba abierta. En consecuencia:

- **No hay búsqueda de reserva**: el bridge **nunca** intenta "26 y después
  2026". Una consulta es una consulta.
- La normalización ocurre **de camino a la base de datos**, no como una
  estrategia de resolución.

### 2.2 D1 — El VO acepta dos o cuatro dígitos y conserva el valor tal cual

`Exercise.create(...)` acepta un valor escrito **con dos dígitos** (`10..99`) o
**con cuatro** (`1000..9999`) y rechaza cualquier otra cosa —un dígito, tres
dígitos, cinco o más, negativo— con `InvalidExerciseException(value, "must have 2
or 4 digits")`.

El VO **no normaliza**: guarda el valor **verbatim**. No expande `26` a `2026`,
no recorta `2026` a `26`, no lo acota a un rango de años.

> El dominio guarda la notación que recibe de Datom: el VO **no conoce** el ERP
> ni su representación física. La equivalencia entre notaciones **no** es una
> invariante del dominio: es una regla de la infraestructura.

El rango de años desaparece como invariante del dominio porque era una
**suposición sobre el ERP** escondida en un VO que, por definición, es
agnóstico del ERP (ADR-009 §3.2). El VO sigue siendo **agnóstico**: conoce la
*sintaxis* admitida del ejercicio (dos o cuatro dígitos), no la anchura de una
columna concreta.

El bypass canónico sigue **vacío** (ADR-007): la rehidratación
(`SalesNoteIdentificationMapper.toDomainExercise`) lee la fila cruda con
`new Exercise(raw)` y **no revalida**, porque una fila heredada puede traer un
valor que hoy no se admitiría. Esta ADR **no** añade un tercer factoría
(`fromStorage`, `rehydrate`…): las dos vías de ADR-007 se conservan.

### 2.3 D2 — Un único punto de normalización, en la infraestructura de `sales`

La conversión —*el ejercicio como Wingest lo almacena*— tiene **una sola
definición** en el módulo de `sales`:

```java
// sales/.../wingest/mapper/identification/SalesNoteIdentificationMapper.java
public static int toStoredExercise(Exercise exercise) {
    return exercise.value() % 100;
}
```

El mapper de identificación es su casa natural porque **ya** es el dueño de la
clave natural de la fila: escribe `EJEALB` en la cabecera (`toEntity`) y lo
lee en la rehidratación (`toDomainExercise`).

La conversión se aplica en **todos** los puntos en los que el ejercicio llega a
una tabla de Wingest:

| Punto | Fichero |
|---|---|
| La cabecera (`EJEALB`) | `SalesNoteIdentificationMapper.toEntity` |
| La línea (`EJEALB`) | `SalesNoteLineIdentificationMapper.toEntity` |
| La consulta del estado de facturación | `WingestSalesNoteGateway.findNoteStatus` |
| La consulta de la cabecera | `WingestSalesNoteGateway.update` / `delete` / `rehydrate` |
| La consulta de las líneas | `WingestSalesNoteGateway.update` / `delete` / `rehydrate` |

**El SQL consulta siempre a Wingest con sus dos dígitos**: no hay búsquedas de
reserva, no hay notación alternativa, no hay un segundo intento. Una consulta
que no encuentra la fila no encuentra la nota.

El adaptador no conserva la lógica de notación que tenía en la versión
anterior de esta ADR: `exerciseNotations(...)`, `findHeader(...)` y
`findBillingStatus(...)` **desaparecen**. Cada búsqueda es una llamada
única al repositorio.

### 2.4 D3 — La clave del contador usa la misma forma física

La fila `newcontador` de un albarán lleva el **mismo** ejercicio fiscal que el
albarán: si la nota se guarda con el ejercicio `26` y el contador se avanza con
`2026`, el contador lleva la cuenta de una fila a la que no corresponde
ningún albarán.

`NewContadorEntityId.forSalesNote(eje)` y `forPurchaseNote(eje)` —la factoría
de la clave física— **normalizan** el ejercicio a su forma de dos dígitos. La
factoría de la clave es la dueña del formato físico de la clave, igual que el
mapper es el dueño del formato de una columna. Las demás claves del contador
(`forCustomer`, `forProvider`, `forSalesId`, `forPurchaseId`,
`forShippingLineId`, `forRelatedAccount`, `forLineId`) **no** llevan ejercicio
y quedan intactas.

> **Por qué hay dos definiciones y no una.** La conversión de las tablas de
> `albfacca` / `albfacli` vive en la infraestructura de `sales`
> (`SalesNoteIdentificationMapper.toStoredExercise`), y la de la clave del
> contador vive en la factoría de la clave física del contador
> (`NewContadorEntityId`). **No pueden ser la misma**: `shared` es el módulo
> base del reactor y **no puede importar `sales`** (la regla de dependencia
> apunta hacia dentro, ADR-002 §5). Cada módulo es el dueño de la forma
> física de **sus** tablas, y cada uno tiene **una** definición. Lo que no
> existe —y no puede existir— es una tercera copia: el dominio no la tiene
> (D1) y la capa de aplicación tampoco.
>
> Esta duplicación **por módulo** es el diseño del repositorio, no una
> concesión: el cap —o aquí, la forma física— es **por ERP y por tabla**, y
> la duplicación entre módulos es deliberada (ADR-009 §4.2 (1): *"cada módulo
> declara su propia tabla de clasificación… el cap es por ERP+tabla, no
> compartido"*, y el skill `truncation-policy` §5, *"Cross-module duplication is
> the design"*). Centralizar la conversión obligaría a `shared` a depender de
> `sales` y borraría el cap por tabla que el propio ADR-009 defiende.

### 2.5 D4 — El camino de lectura informa de lo que Wingest guarda

El read path **rehidrata lo que hay en la base de datos**: la fila guarda `26`,
así que el `Exercise` rehidratado vale `26`. Y como la respuesta del sync es
la nota rehidratada (ADR-035 §2), **la respuesta a Datom lleva el ejercicio de
dos dígitos**, aunque Datom haya enviado `2026`.

Esto es una **consecuencia explícita**, no un efecto colateral: la respuesta
rehidratada existe para la **confrontación de campos** entre lo que Datom
tiene y lo que Wingest tiene (ADR-035 §2, ADR-007 §3.7). Si la respuesta
devolviera `2026` y la fila guardara `26`, Datom compararía un valor que el
ERP no tiene y no vería una discrepancia que sí existe.

El mismo razonamiento aplica al dominio: el `Exercise` del agregado
rehidratado vale `26`, y por eso la **ida y vuelta** del ejercicio dentro de
Datom tampoco es byte a byte: Datom recibe de vuelta la forma física del ERP.

### 2.6 D5 — El contrato HTTP no cambia

`SalesNoteDeleteController` no cambia: ya traduce
`InvalidExerciseException` → **400 `validation`** y
`SalesNoteNotFoundException` → **404 `not_found`**. Lo que cambia es **qué
valores** llegan a cada rama:

| Ejercicio | Antes | Ahora |
|---|---|---|
| `26` | 400 `validation` | Llega al caso de uso (204 / 404 / 409 según la fila) |
| `2026` | Llega al caso de uso | Llega al caso de uso |
| `1800` | 400 `validation` | Llega al caso de uso (es un ejercicio de cuatro dígitos válido) |
| `123`, `7`, `20260`, `-1` | 400 `validation` | 400 `validation` (sintaxis inválida) |

La distinción queda explícita: **sintaxis inválida → 400**, **sintaxis válida
pero la fila no existe → 404**.

---

## 3. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| **Buscar con las dos notaciones ("26 y después 2026")** | Wingest es un sistema cerrado con **una** representación: la fila con `EJEALB = 2026` **no existe** porque la columna es `numeric(2,0)`. La búsqueda de reserva sería una segunda consulta que siempre falla, y supondría que el ERP puede guardar dos representaciones de la misma cosa. El propietario ha cerrado esta pregunta. |
| **Normalizar el VO a dos dígitos** | El dominio dejaría de ser fiel a la notación de Datom: su valor dejaría de ser el que Datom envió. El VO es agnóstico del ERP: normaliza la **infraestructura**, no el **dominio**. |
| **Normalizar el VO a cuatro dígitos** | El mismo problema en la otra dirección, y además el ERP no guarda cuatro dígitos. |
| **Añadir un tercer factoría (`fromStorage`, `rehydrate`) al VO** | ADR-007 prohíbe un tercer camino de construcción: el constructor canónico **es** el bypass. |
| **Re-validar en el camino de lectura (`toDomainExercise`)** | Re-validar una fila ya persistida rompe la relajación del camino de lectura (ADR-007 §3.7): una fila heredada con un valor que hoy no se admitiría dejaría de poder leerse. |
| **Dejar el ejercicio tal cual y arriesgar el desborde de la columna** | Con `numeric(2,0)`, 2026 no cabe. La escritura dejaría de ser válida en el ERP. |
| **Truncar el ejercicio a dos dígitos en el mapper de la línea y en el de la cabecera, por separado** | Dos definiciones de la misma conversión: una regla que cambia tiene dos sitios donde olvidarse. La conversión tiene **una** casa. |
| **Normalizar en el caso de uso o en el controlador** | El caso de uso no debe conocer la representación física del ERP, y el controlador sólo traduce excepciones. La normalización es una preocupación **del adaptador**, que es quien sabe qué guarda el ERP. |
| **Mover la conversión a `shared` (utilidad compartida) para tener una sola definición en todo el repositorio** | El módulo base no puede ser dueño de una regla de un módulo de negocio sin que `shared` dependa de `sales`. El formato físico de `albfacca` es de `sales`; el de `newcontador` es de `shared`. |

---

## 4. Consecuencias

### Positivas

- **La escritura ya no puede desbordar la columna**: 26 cabe en
  `numeric(2,0)`, 2026 no cabía.
- **Una consulta, una fila**: no hay búsquedas de reserva, no hay un segundo
  intento que enmascare un "no existe".
- **Sintaxis vs. existencia**: un 400 significa "el ejercicio está mal
  escrito" y un 404 significa "el albarán no existe". La distinción es la que
  el operador puede triagear.
- **La nota y su contador comparten el ejercicio**: la fila `newcontador` y la
  fila `albfacca` se corresponden.
- **El dominio sigue agnóstico del ERP**: conoce la sintaxis admitida del
  ejercicio, no la anchura de una columna.

### Negativas / costes

- **La respuesta rehidratada lleva el ejercicio de dos dígitos** aunque Datom
  haya enviado cuatro (D4): el contrato de ida y vuelta del ejercicio cambia
  de forma, no de valor (26 y 2026 son el mismo ejercicio).
- **El dominio pierde la noción de "notación"**: un `Exercise` no dice cómo se
  escribió. Es correcto —el dominio no necesita saberlo—, pero obliga a que
  quien compare el payload de Datom con la respuesta tenga presente la regla.
- **Cada módulo que escriba en Wingest tiene su propia conversión**: `sales`
  para `albfacca` / `albfacli`, `shared` para `newcontador`. El día que
  `purchasing` escriba albaranes de compra, tendrá la suya, en su mapper.

### Neutras

- `Exercise.create(...)` cambia su mensaje de error: *"must have 2 or 4
  digits"* en lugar de *"must be between 1900 and 2100"*.
- La firma de `rehydrate(...)` en `WingestSalesNoteGateway` es
  `(Exercise, NoteNumber, PaymentMethodProjection)`: es un método **privado**,
  y sus dos únicos llamantes (`create` y `update`) ya tienen el VO y el
  `NoteNumber`.

---

## 5. Trazabilidad

- Requisito funcional: **RF-7** y **RF-7c** (`docs/requirements/SPEC.md`).
- Documento de seguimiento:
  [`odd/tasks/sales-note-exercise-notation.md`](../../../odd/tasks/sales-note-exercise-notation.md).

| Criterio de aceptación | Test |
|---|---|
| `Exercise.create(26)` y `Exercise.create(2026)` son válidos y el valor se conserva tal cual | `ExerciseTest` (`create_with_two_digit_year_keeps_the_value_as_it_was_written`, `create_with_four_digit_year_keeps_the_value_as_it_was_written`) |
| `create(123)`, `create(7)`, `create(20260)` y `create(-1)` se rechazan con *"must have 2 or 4 digits"* | `ExerciseTest` (`create_with_one_digit_year_is_rejected`, `create_with_three_digit_year_is_rejected`, `create_with_five_digit_year_is_rejected`, `create_with_negative_year_is_rejected`) |
| El VO **no** lleva lógica de notación del ERP | `ExerciseTest` (el VO sólo expone `value`) |
| La cabecera se persiste con el ejercicio de dos dígitos | `SalesNoteEntityMapperTest` (`toEntity_writes_the_natural_key`), `WingestSalesNoteGatewayTest` (`create_persists_the_two_digit_exercise`) |
| Las líneas se persisten con el ejercicio de dos dígitos | `SalesNoteLineEntityMapperTest` (`to_entity_writes_the_natural_key_of_the_header`), `WingestSalesNoteGatewayTest` (`create_persists_the_two_digit_exercise_in_the_lines`) |
| Las tres consultas del adaptador usan el ejercicio de dos dígitos, con **una** consulta y **sin** búsqueda de reserva | `WingestSalesNoteGatewayTest` (`findNoteStatus_queries_the_two_digit_exercise`, `update_reconciles_the_lines_under_the_two_digit_exercise`, `delete_reads_the_lines_under_the_two_digit_exercise`) |
| El contador se avanza con el ejercicio de dos dígitos | `WingestSalesNoteGatewayTest` (`create_advances_the_counter_with_the_two_digit_exercise`) |
| La clave del contador guarda el ejercicio en su forma de dos dígitos | `NewContadorEntityMappingIT` (`noteCounterKeysStoreTheFiscalExerciseInItsTwoDigitForm`), `WingestCounterServiceIT` (`advanceSalesNoteStoresTheRowUnderTheTwoDigitFiscalExercise`) |
| La fila persistida lleva `EJEALB = 26` en `albfacca` y en `albfacli`, contra SQL Server real | `WingestSalesNoteGatewayIT` (`thePersistedRowsCarryTheTwoDigitExercise`) |
| El albarán se encuentra con el ejercicio de cuatro y con el de dos dígitos | `WingestSalesNoteGatewayIT` (`theNoteIsFoundWithBothDomainExercises`) |
| El borrado quita la cabecera y las líneas, y la nota hermana sobrevive | `WingestSalesNoteGatewayIT` (`deleteRemovesTheHeaderAndTheLinesOfTheNote`), `WingestSalesNoteGatewayTest` (`Delete`) |
| Un ejercicio sintácticamente válido cuyo albarán no existe responde 404 `not_found` | `SalesNoteDeleteControllerTest` (`validExerciseWithAnUnknownNote_returns404`) |
| Un ejercicio mal formado responde 400 `validation` y el caso de uso no se invoca | `SalesNoteDeleteControllerTest` (`malformedExercise_returns400WithoutInvokingUseCase`) |
| Un ejercicio de dos y uno de cuatro dígitos llegan al caso de uso tal como los lleva la ruta | `SalesNoteDeleteControllerTest` (`twoDigitExercise_reachesTheUseCaseAsItWasWritten`, `fourDigitExercise_reachesTheUseCaseAsItWasWritten`) |
| La respuesta rehidratada lleva el ejercicio que el ERP guarda | `SalesNoteEntityMapperTest` (`to_domain_rehydrates_the_identification`), `SyncSalesNoteUseCaseIT` (`executeReturnsTheNoteRehydratedFromThePersistedRows`), `ErpBridgeApplicationSmokeTest` |
