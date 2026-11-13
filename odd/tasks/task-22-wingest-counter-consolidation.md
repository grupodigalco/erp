---
id: task-22-wingest-counter-consolidation
module: transversal
title: "TASK-22: consolidación de los contadores de Wingest — verificación de la unificación y prueba de atomicidad"
status: closed
updated: 2026-11-10
rf: RF-7, RF-8
---

# Tracking: TASK-22 — consolidación de los contadores de Wingest (verificación + IT de concurrencia)

> **Scope:** el componente de contadores de `shared/` (`infrastructure/erp/wingest/counter/`), sus dos
> consumidores (`sales/` y `purchase/`) y la capa de IT de `shared/`.
> **Reference:** ADR-026 (dualidad de contadores), `odd/tasks/counter-key-type-segregation.md`
> (cerrado el 2026-11-09), `odd/tasks/wingest-counter-technical-sequences.md`, ADR-019 / ADR-020
> (un único contenedor MSSQL, una base de datos por módulo), ADR-012 (exención del repositorio de
> contadores).
> **Out of scope:** el código de producción bajo `shared/src/main` (la unificación ya existe y es
> correcta), la creación de una segunda tabla de contadores (no existe ni se necesita) y cualquier
> abstracción especulativa para una tabla hipotética.

## Objective

Dejar **verificada** —no sólo afirmada— la unificación de los contadores de Wingest en un único
componente compartido, y **demostrar con un test** la afirmación de atomicidad que ADR-026 §2.5
sostiene hoy sin ninguna evidencia de ejecución: dos asignaciones concurrentes sobre la misma clave
nunca comparten valor.

## Problem

### 1. La premisa de la auditoría ya estaba satisfecha

La auditoría SOLID & DRY pidió "consolidar los contadores de Wingest en un único componente, con la
serie y la tabla parametrizadas". La lectura del código demuestra que **esa consolidación ya existe**
y que no hay nada que consolidar:

- Existe **una sola implementación** del contador en todo el repositorio, en
  `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/counter/`:
  `WingestCounterService`, `WingestNewContadorJpaRepository`, `NewContadorEntity`,
  `NewContadorEntityId` y las claves `WingestCounterKey`, `DomainCounterKey`, `TechnicalSequenceKey`.
- `sales` y `purchase` consumen **ese mismo servicio concreto** (`WingestCounterService`), no hay
  entidad, repositorio ni servicio de contadores por módulo.
- No existe ningún `UPDATE numero = numero + 1` fuera del repositorio canónico: los dos únicos
  incrementos (`increment` e `incrementBy`) viven en `WingestNewContadorJpaRepository`.
- La tabla física es **una sola**: `newcontador` (`@Table(name = "newcontador")`), para los dos
  módulos. `albfacca` / `albfaccp` sólo **almacenan** los valores asignados.
- La parametrización por "serie" y "tabla" que pedía la auditoría **ya está en los tipos de clave**:
  `DomainCounterKey.forSalesNote(eje)` / `forPurchaseNote(eje)` / `forCustomer()` / `forProvider()` y
  `TechnicalSequenceKey.forSalesId()` / `forPurchaseId()` / `forShippingLineId()` /
  `forRelatedAccount()` / `forLineId()`.
- Las dos familias de contadores **ya están segregadas por tipos** (ADR-026 §2.4, cerrar el
  2026-11-09 en `odd/tasks/counter-key-type-segregation.md`): `ensureAndAdvance` sólo acepta
  `DomainCounterKey` y `nextValue` / `nextLineIds` sólo aceptan `TechnicalSequenceKey`. Un camino de
  escritura mezclado **no compila**, y el contrato está fijado por
  `shared/src/test/java/com/digalco/erp/shared/infrastructure/erp/wingest/counter/key/WingestCounterKeyTest.java`
  (jerarquía sellada, firmas segregadas por reflexión, y rechazo del elemento de la otra familia).

Por tanto, **no hay un gap de unificación que cerrar**. Inventar una abstracción para una "segunda
tabla de contadores" sería diseño especulativo: no existe una segunda tabla en el código, y no hay
ningún requisito documentado que la pida (`serfac.NUMFAC` es el único candidato teórico, y es una
columna de la cabecera, no un contador).

### 2. El gap real: la afirmación de atomicidad no estaba verificada

ADR-026 §2.5 afirma que "MSSQL serializa las dos actualizaciones sobre la fila y cada una obtiene
un valor distinto". Esa afirmación se apoyaba **únicamente** en la forma de la sentencia
(`SET numero = numero + 1` en un solo `UPDATE`) y **no había ningún test con hilos en todo el
repositorio**. Una regla que nadie verifica es un deseo: la correctitud de la asignación dependía de
un argumento, no de una evidencia ejecutable.

## Scope

- **Verificación (lectura)**: inventario de los puntos de llamada del contador por módulo, confirmación
  de que `sales` y `purchase` comparten el mismo servicio, confirmación de la segregación por tipos y
  de que el camino mezclado no compila.
- **Gap real**: un test de integración de concurrencia en la capa de IT de `shared/` que demuestre que
  dos asignaciones concurrentes desde la misma clave nunca comparten valor.
- **Documentación**: este feature document, la fila del índice `odd/README.md` y la enmienda de
  ADR-026 que deja constancia de que la unificación está completa **y verificada**.

## Design decisions

1. **El IT reutiliza la infraestructura existente**: un único contenedor MSSQL para todo el reactor
   (ADR-019 / ADR-020) y la base de datos `erp_bridge_it_shared` del módulo `shared`. No se crea un
   segundo contenedor ni una segunda base de datos.
2. **La fila del contador se pre-crea en `0`**: así el test ejercita el camino de **incremento** —la
   carrera que ADR-026 §2.5 describe— y no la carrera de "dos `INSERT` concurrentes sobre una fila
   inexistente", que es otra carrera y otro fallo.
3. **Cada hilo corre en su propia transacción**: `WingestCounterService` es `@Transactional` a nivel de
   clase, así que cada hilo worker obtiene su propia transacción. Por eso el test **desactiva la
   transacción de test** (`@Transactional(propagation = Propagation.NOT_SUPPORTED)`): una transacción
   gestionada por el test en torno al métodoaría bloquearía a los hilos worker (o, peor, les
   prestaría la misma conexión y la misma unidad de trabajo, que es justo lo que el test debe evitar).
   Con `NOT_SUPPORTED` la fila pre-creada queda **confirmada** y es visible para los hilos.
4. **La fila se borra al final**: al no haber transacción de test que haga rollback, el test borra
   explícitamente la fila de `IDVENTA` en un `@AfterEach`, de modo que la base de datos del módulo
   queda exactamente como se encontró y no altera los ITs hermanos.
5. **La afirmación es sobre el conjunto, no sobre el orden**: qué hilo gana el bloqueo de fila es
   **no determinista**, así que el test no afirma el orden de los valores, sino el **conjunto** (que es
   determinista: el incremento atómico reparte el bloque consecutivo `1..N`). La invariante que de
   verdad importa —la distinctitud— se afirma de forma explícita y separada.
6. **Timeout acotado y pool liberado**: `@Timeout(60s)` sobre el test, `await` con límite en el latch y
   en cada `Future`, y `shutdownNow()` + `awaitTermination` en el `finally`, de modo que un hilo
   colgado nunca puede dejar el build colgado.
7. **No se toca el código de producción**: el componente ya es correcto y unificado; el gap era de
   **evidencia**, no de implementación.

## Scope (autorizado)

**Nuevo:**
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/erp/wingest/counter/service/WingestCounterConcurrencyIT.java`
- `docs/architecture/adr/ADR-026-dualidad-contadores-wingest.md` (enmienda)
- `odd/tasks/task-22-wingest-counter-consolidation.md` (este documento)

**Se modifica:**
- `odd/README.md` (fila del índice, estado `in-progress`).

**Fuera de la superficie autorizada (no se modifica):**
- `shared/src/main/**` — el componente de contadores ya es correcto y unificado.
- `sales/src/main/**`, `purchase/src/main/**` — los dos gateways ya consumen el mismo servicio.

## Checklist

- [x] T-01 Inventario de los puntos de llamada del contador en `shared/`, `sales/` y `purchase/`
- [x] T-02 Confirmación de que `sales` y `purchase` consumen el **mismo** `WingestCounterService`
- [x] T-03 Confirmación de que no hay una segunda tabla de contadores ni un segundo `+1` en el código
- [x] T-04 Confirmación de la segregación por tipos y de que el camino mezclado no compila
      (`WingestCounterKeyTest`)
- [x] T-05 IT de concurrencia: 8 hilos sobre la misma `TechnicalSequenceKey`, cada uno en su propia
      transacción, con la fila pre-creada
- [x] T-06 Aserciones: valores distintos, bloque consecutivo `1..N` y valor final de la fila
- [x] T-07 RED observado: el mismo arnés contra una asignación **no atómica** (leer-modificar-escribir)
      produce valores duplicados
- [x] T-08 Tres ejecuciones consecutivas del IT en verde (no es flaky)
- [x] T-09 Enmienda de ADR-026 con la unificación verificada y la ausencia de segunda tabla
- [x] T-10 Feature document + fila del índice `odd/README.md`

## Acceptance criteria

1. Existe **exactamente una** implementación de contadores en `shared/infrastructure/erp/wingest/counter/`
   y los dos módulos de negocio la consumen.
2. `grep -rn "numero = numero" --include="*.java" */src/main` → sólo `WingestNewContadorJpaRepository`.
3. `grep -rn "@Table" shared/src/main/java/**/counter/` → sólo `newcontador`.
4. `ensureAndAdvance` sólo acepta `DomainCounterKey`; `nextValue` y `nextLineIds` sólo aceptan
   `TechnicalSequenceKey` (fijado por `WingestCounterKeyTest`).
5. `WingestCounterConcurrencyIT` pasa en verde contra SQL Server real: 8 asignaciones concurrentes
   desde la misma clave producen 8 valores distintos, el conjunto `1..8` y la fila acaba en `8`.
6. El IT es determinista: no depende del orden con el que los hilos ganen el bloqueo de fila.
7. El IT no deja residuos en la base de datos del módulo.
8. ADR-026 registra que la unificación está completa **y verificada**, y que no existe ni se necesita
   una segunda tabla de contadores.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl shared -am test
./mvnw -pl shared -am verify
./mvnw -pl shared -am verify -Dit.test='WingestCounterConcurrencyIT' -DfailIfNoTests=false
```

## Progress

- [x] T-01 … T-10 (ver checklist).

## Evidencia

### Inventario de puntos de llamada del contador (verificación de la unificación)

| Módulo | Fichero | Llamada | Clave / elemento |
|---|---|---|---|
| `shared` | `infrastructure/erp/wingest/counter/service/WingestCounterService.java` | **implementación única**: `ensureAndAdvance`, `nextValue`, `nextLineIds` | — |
| `shared` | `infrastructure/erp/wingest/counter/repository/WingestNewContadorJpaRepository.java` | `advanceIfGreater`, `increment`, `incrementBy`, `findNumeroById` | — |
| `shared` | `infrastructure/erp/wingest/counter/entity/NewContadorEntity.java` | `@Table(name = "newcontador")` | — |
| `sales` | `sales/note/infrastructure/erp/wingest/gateway/WingestSalesNoteGateway.java:86` | `nextValue` | `TechnicalSequenceKey.forSalesId()` → `IDVENTA` |
| `sales` | `sales/note/infrastructure/erp/wingest/gateway/WingestSalesNoteGateway.java:87` | `ensureAndAdvance` | `DomainCounterKey.forSalesNote(eje)` → `NUMALBCLI` |
| `sales` | `sales/note/infrastructure/erp/wingest/gateway/WingestSalesNoteGateway.java:280` | `nextLineIds` | `TechnicalSequenceKey.forLineId()` → `IDLINEA` |
| `purchase` | `purchase/infrastructure/erp/wingest/gateway/WingestPurchaseNoteGateway.java:156` | `nextValue` | `TechnicalSequenceKey.forPurchaseId()` → `IDCOMPRA` |
| `purchase` | `purchase/infrastructure/erp/wingest/gateway/WingestPurchaseNoteGateway.java:157` | `ensureAndAdvance` | `DomainCounterKey.forPurchaseNote(eje)` → `NUMALBPRO` |
| `purchase` | `purchase/infrastructure/erp/wingest/gateway/WingestPurchaseNoteGateway.java:264` | `nextLineIds` | `TechnicalSequenceKey.forLineId()` → `IDLINEA` |

`customer`, `provider` y `catalog` **no** consumen el contador (cero referencias a
`wingest.counter` en sus `src/main`).

### Evidencia RED/GREEN del IT de concurrencia

- **RED (el arnés tiene dientes)**: con el mismo arnés de 8 hilos y la misma clave, pero con una
  asignación **no atómica** (leer `numero` y escribir `numero + 1`, es decir, el leer-modificar-
  escribir que ADR-026 §4 descarta), las ocho asignaciones devuelven `[1, 1, 1, 1, 1, 1, 1, 1]` y la
  aserción de distinctitud **falla**. La prueba se hizo con un fichero temporal de scratch que se
  borró después; **no se modificó el código de producción**.
- **GREEN**: contra la implementación real (`increment` con `SET numero = numero + 1` en una sola
  sentencia), las ocho asignaciones devuelven ocho valores distintos que forman el bloque `1..8`, y
  la fila queda en `8`.

### Verificación

```
./mvnw -pl shared -am test      → BUILD SUCCESS — 1113 tests, 0 fallos, 0 errores
./mvnw -pl shared -am verify    → BUILD SUCCESS — 1113 tests (surefire) + 52 tests (failsafe, IT contra SQL Server real)
```

Las tres ejecuciones consecutivas del IT nuevo:

```
run 1 → Tests run: 1, Failures: 0, Errors: 0 — BUILD SUCCESS
run 2 → Tests run: 1, Failures: 0, Errors: 0 — BUILD SUCCESS
run 3 → Tests run: 1, Failures: 0, Errors: 0 — BUILD SUCCESS
```

### Argumento de determinismo

1. **El orden no se afirma**: qué hilo gana el bloqueo de fila depende del planificador y del orden de
   llegada al servidor, así que el test afirma el **conjunto** de valores y la **distinctitud**, nunca
   el orden.
2. **El conjunto sí es determinista**: el `UPDATE` atómico toma un bloqueo exclusivo de fila que
   MSSQL mantiene hasta el commit de la transacción del hilo. Como la lectura de `NUMERO` ocurre
   **dentro** de esa misma transacción, cada hilo lee exactamente el valor que su propio incremento
   produjo, y ningún otro hilo puede incrementarla antes de que aquél confirme. El resultado es el
   bloque consecutivo `1..N`, sin huecos y sin repeticiones.
3. **El test no depende de la superposición real**: la afirmación es sobre el invariante (nadie
   comparte valor), que se cumple tanto si los 8 hilos se solapan como si se serializan. El `latch`
   sólo maximiza la probabilidad de solapamiento, no la corrección de la aserción.

## Deuda conocida

1. El IT usa la clave `IDVENTA` (`TechnicalSequenceKey.forSalesId()`), que también usan los ITs
   hermanos (`WingestCounterServiceIT`). La fila se borra en el `@AfterEach` precisamente para no
   alterar esos tests, pero un IT futuro que pre-cree esa misma fila **fuera** de una transacción
   gestionada por el test tendría que hacer lo mismo.
2. La exclusividad de la fila depende del bloqueo de fila de SQL Server bajo `READ COMMITTED` (el
   nivel de aislamiento por defecto). El test lo verifica empíricamente contra SQL Server real, no
   contra un emulador en memoria.

## Next step

1. Cerrar el documento como `closed` cuando el owner revise la evidencia y autorice el commit
   (AGENTS.md §9: el agente no commitea sin autorización explícita).
2. Con la unificación verificada, la deuda pendiente de ADR-026 §3.3 (contadores de `catalog/`, que
   aún no existe) deja de tener una前提: el componente compartido ya está listo para consumirse tal
   cual.

Sin commit: el trabajo queda en el working tree a la espera de la revisión y de la autorización
explícita del usuario para `git commit` (AGENTS.md §9).

## Cierre

- **Verificación completa del reactor**: `./mvnw verify` → **BUILD SUCCESS** en los nueve
  módulos (`test-support`, `shared`, `customer`, `provider`, `catalog`, `sales`, `purchase`,
  `app`), 1492 tests en verde (0 fallos, 0 errores, 0 saltados) y la capa de integración contra
  **SQL Server real** (Testcontainers) en verde.
- **Estado**: `closed` — implementado en el código y cubierto por tests que pasan.
- **Commits**: no se ha hecho ningún commit. El trabajo queda en el working tree a la espera de
  la autorización explícita del usuario para `git commit` (AGENTS.md §9).
