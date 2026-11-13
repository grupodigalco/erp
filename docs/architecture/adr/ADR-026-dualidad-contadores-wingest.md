# ADR-026: Dualidad de contadores en Wingest — dominio (Datom es el dueño) frente a identificadores técnicos (el Bridge asigna)

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED (enmendado el 2026-11-09: §2.4, segregación por tipos de las dos familias; §2.5, verificación de la atomicidad por IT de concurrencia) |
| **Fecha** | 2026-10-31 |
| **Alcance** | `shared/` — componente de contadores Wingest (`infrastructure/erp/wingest/counter/`): `NewContadorEntity`, `NewContadorEntityId`, `WingestNewContadorJpaRepository` y `WingestCounterService`. Consumidores futuros: `sales/`, `purchasing/`, `catalog/`. |
| **Modifica** | No modifica ADR-001 a ADR-025, ni el contrato REST con Datom, ni el esquema de Wingest. **Acota** la lectura de ADR-012 §2 (el `@Id` natural viene de Datom) para los contadores de dominio, y **acota** el alcance de ADR-025 §2.6 (que prohíbe usar `IDVENTA` como señal de facturación, no su asignación). |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.2 (bridge stateless, single-caller); [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) (adaptadores cross-ERP en `shared/`); [ADR-012](./ADR-012-jpa-upsert-natural-pk.md) (UPSERT sobre clave natural, sin `@Version` ni `@Lock`); [ADR-024](./ADR-024-english-only-codebase-language-convention.md) (idioma del código); [ADR-025](./ADR-025-estado-facturacion-albaranes-wingest.md) §1.3 y §2.6 (`IDVENTA` es un contador interno de alta, jamás señal de facturación). |
| **Tracking** | [`odd/tasks/wingest-counter-technical-sequences.md`](../../../odd/tasks/wingest-counter-technical-sequences.md) · [`odd/tasks/counter-key-type-segregation.md`](../../../odd/tasks/counter-key-type-segregation.md) (enmienda: segregación por tipos, §2.4) · [`odd/tasks/task-22-wingest-counter-consolidation.md`](../../../odd/tasks/task-22-wingest-counter-consolidation.md) (verificación: unificación confirmada + IT de concurrencia, §2.5) |

---

## 1. Contexto

### 1.1 La tabla `newcontador`: una fila por clave, un número por fila

Wingest mantiene la tabla `newcontador`, mapeada en `shared/` como
`NewContadorEntity`. Su clave natural es compuesta (`CAN`, `EJE`,
`ELEMENTO`) y su payload es un único número (`NUMERO`) más el sello de quien
lo modificó por última vez (`MODIFICADOPOR`). Semánticamente es un **mapa
clave → contador**: cada fila es una secuencia con su propio valor actual.

Las claves que hoy se materializan son de dos naturalezas opuestas:

| Clave (`ELEMENTO`) | Familia | Dueño del número |
|---|---|---|
| `NUMALBCLI`, `NUMALBPRO` | Número de albarán (ventas / compras) | **Datom** |
| `CODCLI`, `CODPRO` | Código de cliente / proveedor | **Datom** |
| `IDVENTA` | Identificador interno de alta de venta | **Wingest** (técnico) |
| `IDCOMPRA` | Identificador interno de alta de compra | **Wingest** (técnico) |
| `IDENVLIN` | Identificador interno de línea de albarán de envío | **Wingest** (técnico) |
| `ACUENREL` | Identificador interno de cuenta relacionada | **Wingest** (técnico) |

> Nota de honestidad: el DDL físico real de `newcontador` **no está en el
> repositorio** — igual que ocurrió con `albfacca` (ADR-025 §1.4). Lo que el
> repositorio afirma es el mapeo JPA de las columnas, y eso es lo que este ADR
> usa como contrato.

### 1.2 Lo que se decidió antes: el Bridge nunca genera un número

El componente de contadores nació con una regla inequívoca y correcta para su
objetivo: **Datom es el dueño del número**. El bridge no sabe qué número
tocará; lo **recibe**. Por eso el único write path que existía era
`ensureAndAdvance` / `advanceIfGreater`:

```java
// ANTES — sincronización monótona: el bridge nunca genera, nunca retrocede.
if (repository.findById(id).isEmpty()) {
    repository.save(new NewContadorEntity(id, 0L, modifiedBy));
}
int updated = repository.advanceIfGreater(id, candidateNumber, modifiedBy);
```

`advanceIfGreater` es un UPDATE condicional (`WHERE c.numero < :candidateNumber`)
que sólo mueve el contador **hacia delante** y sólo cuando el número entrante
es estrictamente mayor. Consecuencias: un número atrasado o duplicado no
degrada el estado, y el bridge jamás inventa un valor de negocio.

Esta regla está en la raíz de ADR-001 §2.2 (el bridge no retiene estado; toda
la historia de la sincronización es propiedad de Datom) y de ADR-012 (el `@Id`
natural y el número natural **vienen de Datom**).

### 1.3 El hueco: Wingest exige contadores que Datom no puede enviar

Wingest, sin embargo, exige que algunas filas existan **antes** de poder
aceptar el documento de negocio, y para esas filas necesita un **contador
correlativo interno**: un número consecutivo que el ERP usa para su trazabilidad
y para referenciar el documento dentro de sus propias tablas.

Esos números **no existen en el modelo de dominio de Datom**:

- Datom no los envía: no los conoce, no los calcula, no los compara.
- Datom no puede inventarlos: un identificador correlativo sólo tiene sentido
  si **quien lo consume** (la tabla interna de Wingest) lo reconoce, y para eso
  tiene que ser consecutivo respecto de los anteriores.
- No son "números de negocio" con los que Datom pueda entrar en conflicto: no
  hay dos verdades que reconciliar.

Son, exactamente, **identificadores técnicos legados de Wingest**: la clase de
dato que el ERP necesita para su bookkeeping interno y que no cruza el contrato
con el sistema upstream.

El caso paradigmático es `IDVENTA`. ADR-025 §1.3 ya lo describe: un contador
interno de alta que Wingest puebla al dar de alta el documento, que no lo
escribe el proceso de facturación, y que no se pone a cero al facturar. Es un
contador **de uso interno de Wingest**, no un número de factura.

### 1.4 El conflicto y su coste

Las dos reglas anteriores no pueden convivir sin matiz:

- "El bridge nunca genera secuencias" — para los contadores de dominio, es
  correcta y se mantiene íntegra.
- "Wingest exige contadores correlativos que nadie más puede generar" — para
  los identificadores técnicos, **no hay alternativa**: si el bridge no los
  asigna, la fila no se puede crear.

Mantener la prohibición literal tenía dos salidas, y las dos son malas:

1. **No crear la fila** → el documento de negocio no se puede dar de alta en
   Wingest.
2. **Crearla con un número fijo o derivado** (por ejemplo, `1`, o el hash del
   código) → se rompe la correlatividad que el ERP espera, y dos documentos
   distintos pueden acabar con el mismo identificador.

La regla original era, por tanto, **demasiado amplia**: daba por hecho que
todo contador de `newcontador` es un número de negocio propiedad de Datom, y
hay al menos cuatro claves que no lo son.

### 1.5 Nota de alcance

Este ADR decide **quién asigna cada número de `newcontador`**. No decide:

- qué ERP concreto atiende una instalación (ADR-004, ADR-018): un ERP distinto
  expondrá su propio juego de contadores y, si no los tiene, esta regla no le
  aplica;
- qué módulo consume cada identificador técnico (eso es de los casos de uso de
  `sales/`, `purchasing/` y `catalog/`);
- ni cambia el contrato REST con Datom: ningún campo nuevo cruza el boundary.

---

## 2. Decisión

### 2.1 Dos familias, dos reglas, una tabla

`newcontador` aloja **dos familias de contadores** que no se mezclan:

| | **Familia A — contadores de dominio** | **Familia B — identificadores técnicos legados** |
|---|---|---|
| Claves | `NUMALBCLI`, `NUMALBPRO`, `CODCLI`, `CODPRO` | `IDVENTA`, `IDCOMPRA`, `IDENVLIN`, `ACUENREL` |
| El número es… | un dato **de negocio** | un dato **técnico** |
| ¿Quién lo conoce? | Datom — es suyas | sólo Wingest — no cruza el contrato |
| **Dueño del número** | **Datom, en exclusiva** | **Wingest**; el Bridge actúa como asignador |
| Escritura en el bridge | `ensureAndAdvance(DomainCounterKey, …)` | `nextValue(TechnicalSequenceKey, …)` / `nextLineIds(TechnicalSequenceKey, …)` |
| Semántica | **monótona**: `SET numero = :candidateNumber WHERE numero < :candidateNumber` | **incremental**: `SET numero = numero + 1` |
| ¿El bridge genera el número? | **Nunca** | **Sí** — es su responsabilidad |
| ¿Puede retroceder? | **No** (una fila nunca baja) | No (el `+1` sólo sube) |
| ¿El número se compara con el de Datom? | Sí — es la reconciliación | No — no hay dos verdades |

**La regla general**: si el número **significa algo para el dominio** de
Datom, Datom lo posee y el bridge sólo lo refleja (monótonamente). Si el
número **sólo significa algo para la bookkeeping interna de Wingest**, Wingest
lo posee y el bridge se limita a asignar el siguiente correlativo.

### 2.2 Familia A — los contadores de dominio no cambian

La regla de §1.2 se mantiene **literalmente** para los contadores de dominio:

- `ensureAndAdvance(id, candidateNumber, modifiedBy)` sigue siendo el único
  write path.
- `advanceIfGreater` sigue siendo un UPDATE condicional que sólo aplica un
  número **estrictamente mayor** que el almacenado.
- La fila se crea en `0` cuando no existe, y el avance se aplica en la misma
  transacción (el lector nunca observa el `0` intermedio).
- El bridge **nunca** hace `numero + 1` sobre estas claves, ni siquiera
  "para probar".

Lo único que cambia respecto a §1.2 es la **justificación**: ya no es "el
bridge no genera nada" en general, sino "el bridge no genera nada **que sea de
Datom**".

### 2.3 Familia B — el Bridge asigna la secuencia técnica, atómicamente

Para las claves técnicas, el write path es `nextValue(key, modifiedBy)`:

```java
public long nextValue(TechnicalSequenceKey key, String modifiedBy) {
    NewContadorEntityId id = key.id();
    if (repository.findById(id).isEmpty()) {
        repository.save(new NewContadorEntity(id, 0L, modifiedBy));
    }
    int updated = repository.increment(id, modifiedBy);
    if (updated == 0) {
        throw new IllegalStateException(...);
    }
    return repository.findNumeroById(id).orElseThrow(...);
}
```

El Repository expone la primitiva atómica:

```java
@Transactional
@Modifying(clearAutomatically = true, flushAutomatically = true)
@Query("""
        UPDATE NewContadorEntity c
        SET c.numero = c.numero + 1, c.modificadoPor = :modifiedBy
        WHERE c.id = :id
        """)
int increment(@Param("id") NewContadorEntityId id, @Param("modifiedBy") String modifiedBy);
```

Y la lectura directa de la columna, sin materializar la entidad:

```java
@Query("SELECT c.numero FROM NewContadorEntity c WHERE c.id = :id")
Optional<Long> findNumeroById(@Param("id") NewContadorEntityId id);
```

Sobre la superficie pública (enmienda del 2026-11-09, §2.4): los métodos de
conveniencia se retiraron y la clave viaja en la firma. La equivalencia queda
así:

| Método | Clave asignada | Uso |
|---|---|---|
| `nextValue(TechnicalSequenceKey.forSalesId(), user)` | `IDVENTA` | alta de venta |
| `nextValue(TechnicalSequenceKey.forPurchaseId(), user)` | `IDCOMPRA` | alta de compra |
| `nextValue(TechnicalSequenceKey.forShippingLineId(), user)` | `IDENVLIN` | alta de línea de albarán de envío |
| `nextValue(TechnicalSequenceKey.forRelatedAccount(), user)` | `ACUENREL` | alta de cuenta relacionada |
| `nextLineIds(TechnicalSequenceKey.forLineId(), count, user)` | `IDLINEA` | reserva de un bloque de líneas |
| `ensureAndAdvance(DomainCounterKey.forSalesNote(eje), n, user)` | `NUMALBCLI` | avance del contador de albarán de venta |
| `ensureAndAdvance(DomainCounterKey.forPurchaseNote(eje), n, user)` | `NUMALBPRO` | avance del contador de albarán de compra |
| `ensureAndAdvance(DomainCounterKey.forCustomer(), n, user)` | `CODCLI` | avance del contador de cliente |
| `ensureAndAdvance(DomainCounterKey.forProvider(), n, user)` | `CODPRO` | avance del contador de proveedor |

### 2.4 La clasificación de una clave es un **tipo**, no una convención

> **Enmienda del 2026-11-09.** La versión original de este §2.4 declaraba la
> frontera entre las dos familias en las factorías de `NewContadorEntityId`, y
> la señalaba como una regla de uso ("`ensureAndAdvance` sólo con claves de
> familia A"). Esa regla la cumplía el revisor, no el compilador: las dos
> familias compartían tipo (`NewContadorEntityId`), de modo que una clave de
> dominio podía pasarse a un método de incremento técnico sin ninguna
> resistencia del lenguaje. La enmienda mueve la clasificación al **sistema de
> tipos**.

La frontera entre las dos familias se codifica ahora en una **jerarquía sellada**
en `shared/infrastructure/erp/wingest/counter/key/`:

```java
public sealed interface WingestCounterKey permits DomainCounterKey, TechnicalSequenceKey {
    NewContadorEntityId id();
}
```

| Tipo | Familia | Elementos |
|---|---|---|
| `DomainCounterKey` | A — dominio (Datom es el dueño) | `NUMALBCLI`, `NUMALBPRO`, `CODCLI`, `CODPRO` |
| `TechnicalSequenceKey` | B — secuencias técnicas (Wingest es el dueño) | `IDVENTA`, `IDCOMPRA`, `IDENVLIN`, `ACUENREL`, `IDLINEA` |

Y la superficie del servicio se segrega por familia:

```java
void        ensureAndAdvance(DomainCounterKey key, long candidateNumber, String modifiedBy);
long        nextValue(TechnicalSequenceKey key, String modifiedBy);
List<Long>  nextLineIds(TechnicalSequenceKey key, int count, String modifiedBy);
```

Consecuencias:

- **La mezcla de familias es un error de compilación**, no una sorpresa de
  runtime: `nextValue(DomainCounterKey, …)` no compila.
- **Los nombres de los elementos viven sólo en las clases de clave**,
  `DomainCounterKey` y `TechnicalSequenceKey`; `NewContadorEntityId` queda como
  clave física pura (`CAN`, `EJE`, `ELEMENTO`), sin semántica de familia.
- **El constructor canónico de cada clave valida la familia** del elemento: un
  `DomainCounterKey` con un elemento técnico (o al revés) se rechaza con
  `IllegalArgumentException` nombrando el elemento infractor.
- **Los métodos de conveniencia se retiran** (`advanceSalesNote`,
  `advancePurchaseNote`, `advanceCustomer`, `advanceProvider`, `nextSalesId`,
  `nextPurchaseId`, `nextShippingLineId`, `nextRelatedAccount`): cada uno fijaba
  una clave por su cuenta y reintroducía la ambigüedad en la superficie
  pública. La semántica por clave queda en las factorías
  (`DomainCounterKey.forSalesNote(eje)`, `TechnicalSequenceKey.forSalesId()`, …)
  y el llamador compone la clave explícitamente.
- `nextLineIds` deja de fijar `IDLINEA` por dentro: la clave entra en la firma.

> **Por qué no un constructor package-private.** La primera versión de esta
> enmienda preveía constructores no públicos para impedir construir una clave
> arbitraria desde fuera del paquete `key`. Es imposible en un `record`: JLS
> 8.10.4 exige que el constructor canónico tenga al menos la visibilidad del
> `record`, y los registros deben ser públicos porque `sales/` y `purchase/`
> los construyen a través de la frontera de módulo. La protección equivalente
> la aporta la **validación del elemento** en el constructor: una clave sólo
> puede nacer con un elemento de su propia familia.

Regla de uso que se deriva:

- `ensureAndAdvance` **sólo** con `DomainCounterKey`.
- `nextValue` / `nextLineIds` **sólo** con `TechnicalSequenceKey`.

### 2.5 Por qué un UPDATE atómico y no leer-modificar-escribir

La asignación **debe** ser un `UPDATE ... SET numero = numero + 1` atómico, no
un `SELECT numero` seguido de un `SET numero = :valor`. La razón es concreta:

**Dos albaranes de venta sincronizados a la vez necesitan dos `IDVENTA`
distintos.** Es el mismo caller (Datom), pero son dos peticiones concurrentes
sobre **la misma clave técnica**. Con leer-modificar-escribir, ambas leen `41`
y ambas escriben `42`: el segundo albarán recibe un `IDVENTA` que ya tiene el
primero. Con el `+1` en una sola sentencia, MSSQL serializa las dos
actualizaciones sobre la fila y cada una obtiene un valor distinto.

Esto **no contradice** el invariante single-caller de ADR-001 §2.2 (que sigue
siendo la garantía primaria de que no hay dos escritores sobre el *mismo
documento*): aquí la contención no está en el documento, está en la **clave de
secuencia**, que es por definición compartida. El `+1` atómico es la
protección correcta para ese caso concreto, y es más barata que un
`@Lock(PESSIMISTIC_WRITE)` (ADR-012 §2.3 lo rechaza por latencia y
deadlocks) o que un `@Version` (que además no serviría: el conflicto no es de
versionado de la fila, es de dos transacciones que leen y escriben el mismo
valor).

El `MODIFICADOPOR` se sella en la misma sentencia, de modo que la fila siempre
registra quién consumió el último valor.

> **Enmienda del 2026-11-09 — la afirmación está verificada.** Hasta la fecha, la
> atomicidad de §2.5 se sostenía **únicamente** en la forma de la sentencia: no
> existía ningún test con hilos en el repositorio que la ejecutara. Hoy la
> afirmación está **verificada empíricamente** por
> `WingestCounterConcurrencyIT` (`shared/`), contra SQL Server real: ocho hilos
> asignan simultáneamente desde la **misma** `TechnicalSequenceKey`, cada uno en
> su propia transacción, y los ocho valores devueltos son **distintos** y forman
> el bloque consecutivo `1..8`, con la fila acabando en `8`.
>
> La prueba tiene dientes: el mismo arnés aplicado a una asignación **no
> atómica** (leer-modificar-escribir, la variante descartada en §4) devuelve
> `[1, 1, 1, 1, 1, 1, 1, 1]`. El detalle del diseño (fila pre-creada,
> `NOT_SUPPORTED` para que cada hilo tenga su propia transacción, aserción
> sobre el **conjunto** y no sobre el orden) está en
> [`odd/tasks/task-22-wingest-counter-consolidation.md`](../../../odd/tasks/task-22-wingest-counter-consolidation.md).
>
> **La unificación es completa y no hay una segunda tabla de contadores.**
> Verificado sobre el código: existe **una sola** implementación del contador en
> `shared/infrastructure/erp/wingest/counter/` (entidad, repositorio, servicio y
> tipos de clave), `sales` y `purchase` consumen **ese mismo** servicio concreto,
> y la tabla física es **una sola** (`newcontador`) para los dos módulos: las
> cabeceras `albfacca` / `albfaccp` sólo **almacenan** los valores asignados.
> La parametrización por serie y tabla que se pidió para "consolidar" ya está en
> los tipos de clave (`DomainCounterKey.forSalesNote(eje)` /
> `forPurchaseNote(eje)`, `TechnicalSequenceKey.forSalesId()` /
> `forPurchaseId()` / `forShippingLineId()` / `forRelatedAccount()` /
> `forLineId()`), y las dos familias siguen segregadas por tipos (§2.4), de modo
> que un camino de escritura mezclado **no compila**.
>
> **No existe una segunda tabla de contadores, y hoy no se necesita ninguna.**
> No hay ningún requisito documentado que la pida: el único candidato teórico
> (`serfac.NUMFAC`) es una columna de la cabecera, no un contador. Por eso este
> ADR **no** introduce una abstracción parametrizada por tabla: sería diseño
> especulativo sobre una tabla hipotética. Si algún día Wingest exigiera una
> segunda tabla de contadores, la forma correcta sería entonces sí una abstracción — y
> sería una **decisión nueva**, mediante una enmienda, no una generalización
> preventiva de este ADR.

### 2.6 `nextValue` no es idempotente, y eso es lo correcto

Cada llamada a `nextValue` **consume** un número. Dos llamadas consumen dos.
Esto es intencionado y es lo que exige el contrato: cada llamada corresponde a
un documento nuevo en Wingest, y un documento que no llega a crearse en
Wingest deja un hueco en la secuencia — hueco que Wingest tolera porque la
correlatividad de `newcontador` es una consecutively *por clave*, no una
numeración sin huecos.

Consecuencia operativa: **no se reintenta a ciegas** un `nextValue` cuyo
resultado no se pudo confirmar. Un reintento asigna un segundo número. La
idempotencia, si se necesita, tiene quevivir en la capa de aplicación
(la clave natural del documento), no en el contador.

### 2.7 La fila se crea en 0 y se incrementa dentro de la misma transacción

Cuando la clave aún no existe, `nextValue` la crea con `numero = 0` y la
incrementa a continuación, dentro de la misma transacción (la clase
`WingestCounterService` es `@Transactional`). La fila **nunca** queda en `0`
visible para otro lector: el `INSERT` y el `UPDATE` se confirman o se
deshacen juntos.

El `flushAutomatically = true` del `@Modifying` es lo que hace posible el
`INSERT` pendiente + `UPDATE` en bulk: sin él, el `UPDATE` no vería la fila
recién insertada y devolvería 0 filas.

### 2.8 Lo que este ADR no toca

- **ADR-025 §2.6 sigue vigente**: `IDVENTA` **no** es una señal de
  facturación. Este ADR decide **quién asigna** ese número, no **qué
  significa**. La regla de facturación sigue siendo `NUMFAC > 0`.
- **ADR-012 sigue vigente** para las entidades de negocio: `@Id` natural
  desde Datom, `save()` como UPSERT, sin `@Version` ni `@Lock`. La excepción
  es `increment`, que no es un UPSERT sino un UPDATE incremental sobre una
  fila **de contador**, y que está justificado por §2.5.
- **El contrato REST con Datom no cambia**: ningún campo nuevo, ninguna
  semántica nueva para Datom.

---

## 3. Consecuencias

### 3.1 Positivas

- **La regla original queda intacta donde importa.** Los contadores de
  dominio siguen siendo de Datom, siguen siendo monótonos y el bridge sigue
  sin generar ni un solo número de negocio.
- **Wingest puede recibir sus contadores correlativos** sin que Datom tenga
  que conocer un concepto que no es suyo.
- **La asignación es segura con concurrencia real** sobre la misma clave
  (§2.5), que es el caso que de verdad ocurre.
- **La clasificación es explícita y unívoca**: el tipo de la clave dice a qué
  familia pertenece, y el contrato (`WingestCounterKeyTest`) verifica la
  jerarquía sellada, las firmas segregadas del servicio y el triplo
  `CAN`/`EJE`/`ELEMENTO` de cada factoría.
- **La mezcla de familias ya no es representable**: es un error de compilación
  (§2.4).
- **El hueco numérico es inocuo**: una secuencia correlativa puede tener
  huecos; lo que no puede es repetir valores.

### 3.2 Negativas / aceptadas

- **El Bridge deja de ser "sólo reflector" en una esquina.** Hay un write
  path que **origina** un dato. Es una excepción acotada a cuatro claves
  técnicas, pero es una excepción real al espíritu de ADR-001 §2.2 y por eso
  está escrita en un ADR y no en un comentario de código.
- **Dos semánticas de escritura conviven en el mismo repositorio.**
  `advanceIfGreater` (condicional, monótona) e `increment` (incondicional,
  relativa) conviven en `WingestNewContadorJpaRepository`. El riesgo de
  confundirlas lo acota ahora el **compilador**: cada semántica tiene su tipo
  de clave (§2.4). Lo que sigue siendo cierto es que ambas primitivas viven
  en el mismo repositorio, y el comentario de clase es lo que explica por qué
  conviven.
- **`nextValue` no es idempotente** (§2.6): un reintento ciego duplica el
  número. El coste lo pagan los reintentos del lado del consumidor.
- **`newcontador` no tiene DDL real en el repositorio.** El contrato de este
  ADR es el mapeo JPA, no el esquema físico de Wingest. Una divergencia
  entre ambos sólo se detectaría contra una instalación real.

### 3.3 Deuda y seguimiento

- **Pendiente**: los casos de uso de `sales/`, `purchasing/` y `catalog/`
  que necesiten `IDVENTA`, `IDCOMPRA`, `IDENVLIN` o `ACUENREL` deben llamar a
  `nextValue` con una `TechnicalSequenceKey`, **nunca** a `ensureAndAdvance`.
  - **Cerrado (cabecera)**: `sales/` consume el servicio en el alta del albarán
    de venta — `nextValue(TechnicalSequenceKey.forSalesId(), …)` para `IDVENTA`
    y `ensureAndAdvance(DomainCounterKey.forSalesNote(eje), …)` para
    `NUMALBCLI` (ADR-026, feature `sales-note-counters-header`). Siguen
    pendientes `IDENVLIN` (líneas del albarán) y los contadores de
    `purchasing/` y `catalog/`.
- **Pendiente**: verificar contra el DDL real de `newcontador` los tipos y
  longitudes de `CAN`/`EJE`/`ELEMENTO` y el comportamiento de `NUMERO` ante
  un `numeric(19,0)`. Esta decisión no depende de esa verificación.
- **Pendiente**: evaluar si `ACUENREL` (cuenta relacionada) necesita una
  clave por cliente/proveedor y no una clave global. El modelo actual —
  `CAN = "ZZ"`, `EJE = 99` — asume una única secuencia por elemento.

---

## 4. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| **Que Datom envíe también los identificadores técnicos** (`IDVENTA`, `IDCOMPRA`, …) | Contradice el modelo de dominio de Datom: no tiene ni tiene por qué tener un correlativo interno de Wingest. Además rompe la correlatividad, que sólo tiene sentido respecto de los valores ya consumidos en Wingest. |
| **Que el propio Wingest asigne el contador** (trigger o stored procedure) | El bridge escribe en Wingest por JDBC contra el esquema del cliente; no hay una capa de base de datos Wingest que pueda correr la lógica de asignación. Además, la tabla se persiste desde el lado del bridge, no desde una aplicación Wingest. |
| **Leer-modificar-escribir** (`SELECT numero` → `SET numero = :n+1`) | Race condition real entre dos albaranes concurrentes sobre la misma clave: ambos leerían el mismo valor y ambos escribirían el mismo siguiente (ver §2.5). |
| **`MAX(numerero) + 1` sobre el conjunto de filas** | No es atómico, es más caro (escaneo), y mezcla claves distintas: `MAX` sobre `IDVENTA` no dice nada sobre `IDCOMPRA`. |
| **`@Version` (optimistic locking)** en `NewContadorEntity` | El conflicto no es de versionado de la fila: dos transacciones leen el mismo valor y escriben el siguiente. `@Version` detectaría el conflicto y obligaría a un retry, que es exactamente el pathway que §2.6 prohíbe (reintentar consume otro número). Además ADR-012 lo rechaza. |
| **`@Lock(PESSIMISTIC_WRITE)` sobre el `findById`** | Serializaría la lectura de la fila para forzar el incremento; funciona, pero con locks mantenidos y riesgo de deadlock, para resolver un problema que el `UPDATE` atómico resuelve en una sentencia. ADR-012 §2.3. |
| **Una secuencia de base de datos (`IDENTITY`/`SEQUENCE`) en `newcontador`** | El esquema es de Wingest, no del bridge: el bridge no crea ni altera objetos de esquema en la base del cliente. |
| **Reutilizar `advanceIfGreater` para las claves técnicas**, llamándolo con `numero + 1` calculado en el bridge | Devuelve el valor que el bridge ya tenía en memoria, no el que quedó en la fila; y el "número siguiente" deja de estar bajo el control de la base de datos. Se pierde la atomicidad del §2.5. |
| **Extender la regla original a todo `newcontador`** ("el bridge nunca genera secuencias") | Es la opción que se está reemplazando: sin asignación, las filas técnicas no se pueden crear (§1.4). |
| **Usar `IDVENTA` como señal de anything más** (por ejemplo, de facturación) | Prohibido por ADR-025 §2.6 y ajeno a este ADR: aquí se decide **quién asigna** el número, no **qué significa**. |

---

## 5. Trazabilidad

| Comportamiento | Test |
|---|---|
| `nextValue()` crea la clave `IDVENTA` ausente y devuelve 1 | `WingestCounterServiceIT` (`nextValueCreatesTheMissingKeyAndReturnsOne`) |
| Las llamadas consecutivas devuelven 1, 2, 3 | `WingestCounterServiceIT` (`nextValueReturnsConsecutiveNumbersOnRepeatedCalls`) |
| Cada identificador técnico tiene su propia clave | `WingestCounterServiceIT` (`theOtherTechnicalSequencesAllocateOnTheirOwnKeys`) |
| Un contador de dominio y una secuencia técnica son filas independientes | `WingestCounterServiceIT` (`domainCounterAndTechnicalSequenceAreIndependentRows`) |
| La familia A y la familia B conviven sin interferirse | `WingestCounterServiceIT` (`technicalSequenceCoexistsWithTheDatomOwnedCustomerCounter`) |
| La familia A sigue siendo monótona (un número atrasado no degrada el estado) | `WingestCounterServiceIT` (`ensureAndAdvanceAdvancesIgnoresOutOfOrderAndAdvancesAgain`) |
| La jerarquía de claves es sellada y permite exactamente las dos familias | `WingestCounterKeyTest` (`counterKeyHierarchyIsSealedWithTheTwoCounterFamilies`) |
| `ensureAndAdvance()` sólo acepta una clave de dominio | `WingestCounterKeyTest` (`ensureAndAdvanceOnlyAcceptsADomainCounterKey`) |
| `nextValue()` sólo acepta una clave de secuencia técnica | `WingestCounterKeyTest` (`nextValueOnlyAcceptsATechnicalSequenceKey`) |
| `nextLineIds()` sólo acepta una clave de secuencia técnica | `WingestCounterKeyTest` (`nextLineIdsOnlyAcceptsATechnicalSequenceKey`) |
| El servicio expone sólo los tres métodos segregados por familia | `WingestCounterKeyTest` (`counterServiceExposesOnlyTheThreeFamilySegregatedMethods`) |
| Cada factoría resuelve su triplo `CAN`/`EJE`/`ELEMENTO` | `WingestCounterKeyTest` (`domainFactoriesResolveToTheirExpectedPhysicalRows`, `technicalFactoriesResolveToTheirExpectedPhysicalRows`) |
| Una clave rechaza el elemento de la otra familia | `WingestCounterKeyTest` (`domainCounterKeyRejectsATechnicalElement`, `technicalSequenceKeyRejectsADomainElement`) |
| `increment()` sube el contador en uno y sella `MODIFICADOPOR` | `WingestNewContadorJpaRepositoryIT` (`incrementMovesTheCounterForwardByOne`) |
| `increment()` hace flush del `INSERT` pendiente antes del UPDATE en bulk | `WingestNewContadorJpaRepositoryIT` (`incrementFlushesAPendingInsertBeforeTheBulkUpdate`) |
| `increment()` sobre una clave inexistente no toca filas | `WingestNewContadorJpaRepositoryIT` (`incrementUpdatesNoRowWhenTheKeyDoesNotExist`) |
| `findNumeroById()` lee el número almacenado / vacío si la clave no existe | `WingestNewContadorJpaRepositoryIT` (`findNumeroByIdReturnsTheStoredNumber`, `findNumeroByIdReturnsEmptyWhenTheKeyDoesNotExist`) |
| La clave ausente se crea con número 0 antes de incrementar | `WingestCounterServiceTest` (`nextValueCreatesTheMissingRowWithNumberZeroBeforeIncrementingIt`) |
| Un incremento que no toca filas falla ruidosamente | `WingestCounterServiceTest` (`nextValueFailsLoudlyWhenTheIncrementAffectsNoRow`) |
| Un número que no se puede leer tras el incremento falla ruidosamente | `WingestCounterServiceTest` (`nextValueFailsLoudlyWhenTheStoredNumberCannotBeReadBack`) |
| El servicio de contadores se liga al selector global `erp.adapter=wingest` | `ErpAdapterSelectorContractTest` (app) |
| Dos asignaciones concurrentes desde la misma clave nunca comparten valor (§2.5) | `WingestCounterConcurrencyIT` (`concurrentAllocationsFromTheSameKeyNeverShareAValue`) |

---

## 6. Verificación

- [x] RED observado antes de la implementación: `./mvnw -pl shared -am -DskipTests
      install` falla con `cannot find symbol` para `increment(...)`,
      `findNumeroById(...)`, `nextValue(...)` y `nextSalesId(...)`.
- [x] `./mvnw -pl shared verify` — **BUILD SUCCESS**: 185 tests de surefire
      (unit + slice) y 50 tests de failsafe (IT contra SQL Server real vía
      Testcontainers, ADR-019/ADR-020), 0 fallos, 0 errores, 0 omitidos.
- [x] `WingestCounterServiceIT` — 8 tests (3 previos + 5 nuevos).
- [x] `WingestNewContadorJpaRepositoryIT` — 10 tests (5 previos + 5 nuevos).
- [x] `WingestCounterServiceTest` — 4 tests nuevos (unit, Mockito).
- [x] `./mvnw verify` (reactor completo) — **BUILD SUCCESS**: los nueve módulos
      del reactor en verde (`shared`, `customer`, `provider`, `catalog`,
      `sales`, `purchasing`, `app`, `test-support`, `parent`).
- [x] Deuda ajena cerrada: el test roto de `sales/`
      (`SalesNoteEntityMapperTest.toEntity_writes_the_operator_code`, que
      seguía esperando `21` tras el cambio del default `OPERATOR_CODE` a `0`
      en `01fdd45`) está corregido y el reactor completo pasa en verde.
- [x] Revisión nativa (RDD): no procede — el cambio **no está commiteado**
      todavía y, por tanto, no hay candidato que revisar.

### 6.1 Enmienda del 2026-11-09 — segregación por tipos (§2.4)

- [x] RED observado: con el contrato nuevo (`WingestCounterKeyTest`) y la
      implementación de §2.4 revertida, la compilación falla con
      `NoSuchMethodException` para
      `ensureAndAdvance(DomainCounterKey, long, String)`,
      `nextValue(TechnicalSequenceKey, String)` y
      `nextLineIds(TechnicalSequenceKey, int, String)`, y los tests de
      llamadores fallan con `incompatible types: DomainCounterKey cannot be
      converted to NewContadorEntityId` — el propio error de compilación es la
      prueba de la segregación.
- [x] `./mvnw -pl shared -am verify` — **BUILD SUCCESS**: 1000 tests de
      surefire y 51 de failsafe (IT contra SQL Server real vía Testcontainers),
      0 fallos, 0 errores.
- [x] `./mvnw -pl sales,purchase -am verify` — **BUILD SUCCESS**: `sales` y
      `purchase` en verde (unit + IT contra SQL Server real).
- [x] `./mvnw -pl app -am test` — **BUILD SUCCESS**: 40 tests, incluido
      `ErpAdapterSelectorContractTest` (14), que ahora cubre también
      `WingestCounterService` en el contrato del selector global.
- [x] `./mvnw verify` (reactor completo) — **BUILD SUCCESS**: los nueve
      módulos del reactor en verde, 3 min 22 s.
- [ ] Revisión nativa (RDD): no procede — el cambio **no está commiteado**
  todavía y, por tanto, no hay candidato que revisar.

### 6.2 Enmienda del 2026-11-09 — verificación de la unificación y de la atomicidad (§2.5)

- [x] **Unificación verificada por lectura**: una sola implementación del contador en
  `shared/infrastructure/erp/wingest/counter/`; `sales` y `purchase` consumen el **mismo**
  `WingestCounterService`; `grep` de `numero = numero` en `*/src/main` → sólo
  `WingestNewContadorJpaRepository`; `grep` de `@Table` en el paquete del contador → sólo
  `newcontador`.
- [x] **RED observado** (el arnés tiene dientes): con el mismo arnés de 8 hilos, una asignación
  **no atómica** (leer-modificar-escribir) devuelve `[1, 1, 1, 1, 1, 1, 1, 1]` y la aserción de
  distinctitud falla. La prueba se hizo con un fichero temporal de scratch, borrado después; **no se
  modificó el código de producción**.
- [x] **GREEN**: `WingestCounterConcurrencyIT` pasa contra SQL Server real — 8 valores distintos,
  bloque consecutivo `1..8`, fila en `8`.
- [x] `./mvnw -pl shared -am test` — **BUILD SUCCESS**: 1113 tests, 0 fallos, 0 errores.
- [x] `./mvnw -pl shared -am verify` — **BUILD SUCCESS**: 1113 tests de surefire y 52 de failsafe
      (IT contra SQL Server real vía Testcontainers), 0 fallos, 0 errores.
- [x] Tres ejecuciones consecutivas de `WingestCounterConcurrencyIT` — **BUILD SUCCESS** las tres
      (0 fallos, 0 errores): el test no es flaky.
- [ ] Revisión nativa (RDD): no procede — el cambio **no está commiteado**
  todavía y, por tanto, no hay candidato que revisar.

---

*Fin de ADR-026. Estado: ACCEPTED.*
