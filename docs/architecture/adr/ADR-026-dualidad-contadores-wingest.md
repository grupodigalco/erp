# ADR-026: Dualidad de contadores en Wingest — dominio (Datom es el dueño) frente a identificadores técnicos (el Bridge asigna)

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-10-31 |
| **Alcance** | `shared/` — componente de contadores Wingest (`infrastructure/erp/wingest/counter/`): `NewContadorEntity`, `NewContadorEntityId`, `WingestNewContadorJpaRepository` y `WingestCounterService`. Consumidores futuros: `sales/`, `purchasing/`, `catalog/`. |
| **Modifica** | No modifica ADR-001 a ADR-025, ni el contrato REST con Datom, ni el esquema de Wingest. **Acota** la lectura de ADR-012 §2 (el `@Id` natural viene de Datom) para los contadores de dominio, y **acota** el alcance de ADR-025 §2.6 (que prohíbe usar `IDVENTA` como señal de facturación, no su asignación). |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.2 (bridge stateless, single-caller); [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) (adaptadores cross-ERP en `shared/`); [ADR-012](./ADR-012-jpa-upsert-natural-pk.md) (UPSERT sobre clave natural, sin `@Version` ni `@Lock`); [ADR-024](./ADR-024-english-only-codebase-language-convention.md) (idioma del código); [ADR-025](./ADR-025-estado-facturacion-albaranes-wingest.md) §1.3 y §2.6 (`IDVENTA` es un contador interno de alta, jamás señal de facturación). |
| **Tracking** | [`odd/tasks/wingest-counter-technical-sequences.md`](../../../odd/tasks/wingest-counter-technical-sequences.md) |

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
| Escritura en el bridge | `ensureAndAdvance` / `advanceIfGreater` | `nextValue` / `nextSalesId` / … |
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

Para las claves técnicas, el write path es `nextValue(id, modifiedBy)`:

```java
public long nextValue(NewContadorEntityId id, String modifiedBy) {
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

Sobre la superficie pública:

| Método | Clave asignada | Uso |
|---|---|---|
| `nextSalesId(user)` | `IDVENTA` | alta de venta |
| `nextPurchaseId(user)` | `IDCOMPRA` | alta de compra |
| `nextShippingLineId(user)` | `IDENVLIN` | alta de línea de albarán de envío |
| `nextRelatedAccount(user)` | `ACUENREL` | alta de cuenta relacionada |
| `nextValue(id, user)` | la que se le pase | primitiva; la usan los cuatro anteriores |

### 2.4 La clasificación de una clave es explícita y vive en un solo sitio

La frontera entre las dos familias **no se deduce del runtime**: se declara en
las factorías de `NewContadorEntityId`, que son el único sitio donde una
clave se nombra.

```java
// Familia A — dominio: Datom es el dueño.
public static NewContadorEntityId forSalesNote(int eje)   { return new NewContadorEntityId("B", eje, "NUMALBCLI"); }
public static NewContadorEntityId forPurchaseNote(int eje) { return new NewContadorEntityId("B", eje, "NUMALBPRO"); }
public static NewContadorEntityId forCustomer()            { return new NewContadorEntityId("ZZ", 99, "CODCLI"); }
public static NewContadorEntityId forProvider()            { return new NewContadorEntityId("ZZ", 99, "CODPRO"); }

// Familia B — técnicos: los asigna el bridge.
public static NewContadorEntityId forSalesId()             { return new NewContadorEntityId("ZZ", 99, "IDVENTA"); }
public static NewContadorEntityId forPurchaseId()          { return new NewContadorEntityId("ZZ", 99, "IDCOMPRA"); }
public static NewContadorEntityId forShippingLineId()      { return new NewContadorEntityId("ZZ", 99, "IDENVLIN"); }
public static NewContadorEntityId forRelatedAccount()      { return new NewContadorEntityId("ZZ", 99, "ACUENREL"); }
```

Regla de uso que se deriva:

- `ensureAndAdvance` / `advance*` **sólo** con claves de familia A.
- `nextValue` / `next*` **sólo** con claves de familia B.

Los nombres de los métodos de conveniencia (`nextSalesId`, `nextPurchaseId`,
…) hacen que el uso correcto sea el natural y que la clave no viaje por
parámetro en el código de negocio.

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
- **La clasificación es explícita y unívoca**: el nombre de la factoría dice
  a qué familia pertenece la clave, y hay un test parametrizado que verifica
  las ocho factorías contra su triplo `CAN`/`EJE`/`ELEMENTO` esperado.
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
  confundirlas es real y lo mitiga el nombre del método y el comentario de
  clase, no el compilador.
- **`nextValue` no es idempotente** (§2.6): un reintento ciego duplica el
  número. El coste lo pagan los reintentos del lado del consumidor.
- **`newcontador` no tiene DDL real en el repositorio.** El contrato de este
  ADR es el mapeo JPA, no el esquema físico de Wingest. Una divergencia
  entre ambos sólo se detectaría contra una instalación real.

### 3.3 Deuda y seguimiento

- **Pendiente**: los casos de uso de `sales/`, `purchasing/` y `catalog/`
  que necesiten `IDVENTA`, `IDCOMPRA`, `IDENVLIN` o `ACUENREL` deben llamar a
  los métodos `next*` de `WingestCounterService` (o a `nextValue` con la
  factoría correspondiente), **nunca** a `advance*`.
  - **Cerrado (cabecera)**: `sales/` consume el servicio en el alta del albarán
    de venta — `nextSalesId` para `IDVENTA` y `advanceSalesNote` para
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
| `nextSalesId()` crea la clave `IDVENTA` ausente y devuelve 1 | `WingestCounterServiceIT` (`nextSalesIdCreatesTheMissingKeyAndReturnsOne`) |
| Las llamadas consecutivas devuelven 1, 2, 3 | `WingestCounterServiceIT` (`nextSalesIdReturnsConsecutiveNumbersOnRepeatedCalls`) |
| Cada identificador técnico tiene su propia clave | `WingestCounterServiceIT` (`theOtherTechnicalSequencesAllocateOnTheirOwnKeys`) |
| `nextValue()` continúa desde un número avanzado previamente por Datom | `WingestCounterServiceIT` (`nextValueContinuesFromANumberPreviouslyAdvancedByDatom`) |
| La familia A y la familia B conviven sin interferirse | `WingestCounterServiceIT` (`nextSalesIdCoexistsWithTheDatomOwnedCustomerCounter`) |
| La familia A sigue siendo monótona (un número atrasado no degrada el estado) | `WingestCounterServiceIT` (`advanceSalesNoteAdvancesIgnoresOutOfOrderAndAdvancesAgain`) |
| `increment()` sube el contador en uno y sella `MODIFICADOPOR` | `WingestNewContadorJpaRepositoryIT` (`incrementMovesTheCounterForwardByOne`) |
| `increment()` hace flush del `INSERT` pendiente antes del UPDATE en bulk | `WingestNewContadorJpaRepositoryIT` (`incrementFlushesAPendingInsertBeforeTheBulkUpdate`) |
| `increment()` sobre una clave inexistente no toca filas | `WingestNewContadorJpaRepositoryIT` (`incrementUpdatesNoRowWhenTheKeyDoesNotExist`) |
| `findNumeroById()` lee el número almacenado / vacío si la clave no existe | `WingestNewContadorJpaRepositoryIT` (`findNumeroByIdReturnsTheStoredNumber`, `findNumeroByIdReturnsEmptyWhenTheKeyDoesNotExist`) |
| La clave ausente se crea con número 0 antes de incrementar | `WingestCounterServiceTest` (`nextValueCreatesTheMissingRowWithNumberZeroBeforeIncrementingIt`) |
| Un incremento que no toca filas falla ruidosamente | `WingestCounterServiceTest` (`nextValueFailsLoudlyWhenTheIncrementAffectsNoRow`) |
| Un número que no se puede leer tras el incremento falla ruidosamente | `WingestCounterServiceTest` (`nextValueFailsLoudlyWhenTheStoredNumberCannotBeReadBack`) |
| Las ocho factorías de clave resuelven su triplo `CAN`/`EJE`/`ELEMENTO` | `NewContadorEntityMappingIT` (`counterKeyFactoriesResolveExpectedTriples`) |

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

---

*Fin de ADR-026. Estado: ACCEPTED.*
