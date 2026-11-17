# ADR-069: Eliminación del command de borrado del albarán de compra — la identidad tipada directa

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-17 |
| **Alcance** | `purchase/`: el flujo de borrado del albarán de compra (`DELETE /api/purchase-notes/{exercise}/{number}`) deja de usar el command `DeletePurchaseNoteCommand` (`purchase/application/dto/`) y consume la identidad tipada `PurchaseNoteId` directamente: `DeletePurchaseNoteUseCase.execute(PurchaseNoteId id)` y `PurchaseNoteDeleteController` construyendo la identidad en el borde HTTP. Se borra un único fichero de producción y se actualizan sus tres referencias en tests. `docs/design/purchases/delete-purchase-note-usecase-ports.svg`: se elimina la caja del command y su arista, se actualizan la firma del caso de uso y el comentario del controlador, y se reajusta la geometría del paquete `purchase.application`. `AGENTS.md §7`: se añade la fila de esta ADR. `odd/tasks/purchase-uml-alignment.md`: se corrigen las dos referencias al artefacto eliminado. El **contrato HTTP con Datom no cambia**: ni ruta, ni status, ni mensajes, ni orden de guardas. |
| **Modifica** | No modifica ADR-001 a ADR-068. **Enmienda ADR-044 §Alcance** (retira de su alcance el command `DeletePurchaseNoteCommand`) y **ADR-067 §6** (retira la observación que lo declaraba fuera de alcance). **ADR-044 y ADR-067 no se reescriben**: quedan como registro histórico de la creación del flujo de borrado y del payload canónico, respectivamente. |
| **Decisiones relacionadas** | [ADR-007](./ADR-007-two-path-vo-construction.md) (la doble vía de construcción de los VOs); [ADR-025](./ADR-025-estado-facturacion-albaranes-wingest.md) (la señal de facturación `NUMFAC > 0`); [ADR-044](./ADR-044-eliminacion-albaran-compra-wingest.md) (el flujo de borrado); [ADR-053](./ADR-053-identidad-albaran-venta-vo-y-invariantes-del-agregado.md) (la identidad tipada del albarán de venta, el patrón que `purchase` replica); [ADR-060](./ADR-060-convencion-nombres-mappers-y-traductores.md) (vocabulario canónico: un tipo que sólo reenvía es ruido de tipo); [ADR-063](./ADR-063-paridad-estructural-y-de-reglas-de-negocio-albaran-compra-ventas.md) (la paridad compra–venta); [ADR-067](./ADR-067-payload-canonico-albaran-compra-dto-unico.md) (el payload canónico) |
| **Enmiendas** | [ADR-044](./ADR-044-eliminacion-albaran-compra-wingest.md) §Alcance; [ADR-067](./ADR-067-payload-canonico-albaran-compra-dto-unico.md) §6. Ninguna de las dos se reescribe: ambas quedan como registro histórico. Detalle en §3. |
| **Tracking** | [`odd/tasks/purchase-delete-note-identity-symmetry.md`](../../../odd/tasks/purchase-delete-note-identity-symmetry.md) |

---

## 1. Contexto

### 1.1 La referencia: `sales`

En `sales`, el borrado del albarán no tiene **ningún** command de entrada:

```java
public final class DeleteSalesNoteUseCase {

    public void execute(SalesNoteId id) { ... }
}
```

(Una clase concreta, no una interfaz: ADR-059 — la interfaz en la capa `application/` existe sólo
cuando es la API pública que consume otro módulo, y aquí no la consume nadie.)

`SalesNoteDeleteController` construye la identidad en el **borde HTTP**, con la misma
expresión que usa el resto de los controladores de `sales`:

```java
deleteSalesNoteUseCase.execute(SalesNoteId.create(Exercise.create(exercise), NoteNumber.create(number)));
```

La identidad del documento es un **value object tipado** (`SalesNoteId`), y el caso de uso lo
recibe tal cual: no hay ningún tipo intermedio entre la ruta y la identidad.

### 1.2 Lo que hacía `purchase`

`purchase` mantenía, en el mismo flujo, un command propio:

- `DeletePurchaseNoteCommand` (`purchase/application/dto/`), creado por **ADR-044 §Alcance**
  ("nuevo comando `DeletePurchaseNoteCommand` (`purchase/application/dto/`)").
- `DeletePurchaseNoteUseCase.execute(DeletePurchaseNoteCommand)`.
- `PurchaseNoteDeleteController` construyendo el command con
  `new DeletePurchaseNoteCommand(Exercise.create(exercise), NoteNumber.create(number))`.

Es decir: `purchase` era el **único** módulo con un command de borrado, y el único flujo de
borrado del bridge que no consumía la identidad tipada directamente.

### 1.3 Por qué el command no aportaba nada

Las **tres** validaciones reales del flujo ocurren **antes** de que exista el command, en el
borde HTTP:

| Validación | Dónde vive | Qué garantiza |
|---|---|---|
| `Exercise.create(int)` | `shared/domain/valueobjects/fiscal/` | 2 o 4 dígitos |
| `NoteNumber.create(int)` | `shared/domain/valueobjects/fiscal/` | valor > 0 |
| `PurchaseNoteId.create(Exercise, NoteNumber)` | `purchase/domain/model/vo/` | no nulo |

Las tres se ejecutan en el controlador, al traducir los `int` de la ruta. El command se
construye **después**, con dos VOs ya validados, y su único método —`id()`— no hace más que
reenviarlos a `PurchaseNoteId.create(...)`, cuya invariante de no-nulo queda garantizada por
construcción. El tipo no aportaba ningún campo, ninguna regla y ningún comportamiento que el
constructor directo de `PurchaseNoteId` no expresase mejor: era **ruido de tipo**.

### 1.4 El coste

1. **ADR-067 §6 ya lo había declarado fuera de alcance**: el criterio de aceptación de la
   consolidación del payload canónico (`grep -rn "PurchaseNoteRequest\|PurchaseNoteCommand\b\|…"`
   en `purchase/src`) terminó con la observación *"sólo queda `DeletePurchaseNoteCommand`, que
   es otro flujo"*. El command era, explícitamente, un residuo que aquella ADR no tocaba.
2. **Rompía la paridad compra–venta de ADR-063** en el único punto donde `purchase` aún se
   diferenciaba de `sales`: la paridad declarada en ADR-063 §2.6 (resolución de referencias,
   completada por ADR-068) y en §3 (modelo fiscal) no alcanzaba el flujo de borrado.
3. **Obligaba a leer tres clases** para entender qué es la identidad del documento: el
   controlador, el command y la identidad.

## 2. Decisión

El borrado del albarán de compra consume la **identidad tipada** directamente, como el de venta.

### 2.1 El caso de uso

```java
public final class DeletePurchaseNoteUseCase {

    public void execute(PurchaseNoteId id) { ... }
}
```

El caso de uso recibe la identidad del documento. La invariante de `PurchaseNoteId` la posee el
VO (ADR-007), no el caso de uso.

### 2.2 La construcción de la identidad

`PurchaseNoteDeleteController` construye la identidad en el borde HTTP, **simétrico con
`SalesNoteDeleteController`**:

```java
deletePurchaseNoteUseCase.execute(PurchaseNoteId.create(Exercise.create(exercise), NoteNumber.create(number)));
```

La traducción de los tipos de la ruta a VOs ocurre donde ocurre: en el adaptador de entrada.

### 2.3 Lo que se borra

- El fichero `purchase/src/main/java/com/digalco/erp/purchase/application/dto/DeletePurchaseNoteCommand.java`.
- Sus tres referencias en tests: `DeletePurchaseNoteUseCaseTest`,
  `PurchaseNoteDeleteControllerTest` y `PurchaseNoteLifecycleIT` (los tres pasan a usar
  `PurchaseNoteId` directamente).

### 2.4 Lo que NO cambia

- El **contrato HTTP con Datom**: la ruta `DELETE /api/purchase-notes/{exercise}/{number}`, los
  status 204 / 400 / 401 / 404 / 409 / 422 / 503 y el cuerpo de error `ErrorResponse`
  (`shared/infrastructure/http/`).
- El **orden de guardas**: 404 (`not_found`) antes que 409 (`already_invoiced`).
- La **señal de facturación**: `NUMFAC > 0` (ADR-025). `PurchaseNoteAlreadyInvoicedException`
  sigue construyéndose con la identidad tipada.
- El **gateway** `ErpPurchaseNoteGateway` y sus métodos (`exists`, `isAlreadyInvoiced`,
  `delete`): no se toca su firma ni su implementación.
- **`PurchaseNoteDeleteConfiguration`**: cablea el caso de uso, no el command; no cambia.
- El **dominio**: `PurchaseNoteId`, `Exercise` y `NoteNumber` no cambian.

## 3. Enmiendas

- **ADR-044 §Alcance**: el alcance original enumeraba entre lo que la ADR creaba el "nuevo
  comando `DeletePurchaseNoteCommand` (`purchase/application/dto/`)". Esa parte queda **retirada**
  por esta ADR: el command ya no existe. **ADR-044 no se reescribe** — queda como el registro
  histórico de la creación del flujo de borrado del albarán de compra (RF-8c), tal como se hizo
  con ADR-045 y ADR-063 respecto de ADR-067.
- **ADR-067 §6**: el criterio de aceptación que recogía
  `grep -rn "PurchaseNoteRequest\|PurchaseNoteCommand\b\|PurchaseNoteCommandMapper\|PurchaseNoteLineRequest" purchase/src`
  con la observación *"sólo queda `DeletePurchaseNoteCommand`, que es otro flujo"* queda
  **obsoleto**: ya no queda ningún command de borrado. **ADR-067 no se reescribe** — su §6 se
  conserva como el criterio de aceptación que llevó a la consolidación del payload canónico, con
  la salvedad de que la exclusión del flujo de borrado ha dejado de ser necesaria.
- Esta ADR **no** es una adenda de ADR-067 ni de ADR-063, y no pretende completar ninguna de las
  dos: su alcance es el **tipo de entrada del flujo de borrado**, un flujo que ambas excluyen
  explícitamente de su alcance (ver §5). Lo que hace es **enmendar** dos puntos concretos
  (§Alcance de ADR-044 y §6 de ADR-067) y **registrar** una decisión nueva por sí misma.
- **AGENTS.md §7**: se añade la fila de esta ADR a la tabla de ADRs vigentes.
- **Documentación de diseño**: `docs/design/purchases/delete-purchase-note-usecase-ports.svg`
  deja de dibujar el command (la caja y su arista se eliminan) y las dos referencias al
  artefacto en `odd/tasks/purchase-uml-alignment.md` se corrigen.

## 4. Consecuencias

### Positivas

1. **La paridad compra–venta es real también en el borrado**: los dos módulos consumen la
   identidad tipada (`PurchaseNoteId` / `SalesNoteId`) y la construyen en el borde HTTP. ADR-063
   deja de tener la excepción que lo rompía.
2. **Un tipo menos**: `purchase/application/dto/` se queda sin el command del borrado, y con él
   desaparece la indirección que obligaba a leer tres clases para entender la identidad.
3. **Nada que reescribir en `sales`**: la simetría es por construcción, no por convención
   documentada.
4. **El residuo de ADR-067 §6 desaparece**: el único command de borrado que quedaba en el
   módulo era también el único que impedía que el criterio de aceptación de ADR-067 quedara
   limpio.

### Negativas

1. **Cambio de firma pública de un caso de uso**: `DeletePurchaseNoteUseCase.execute` cambia de
   parámetro. No hay ningún consumidor fuera de `purchase` — el tipo no era una API pública de
   hecho — pero el cambio es visible para quien use el caso de uso desde su propio módulo.
2. **La construcción de la identidad baja al controlador**: el controlador pasa a conocer
   `PurchaseNoteId` y sus dos VOs. Es exactamente lo que ya hacía `SalesNoteDeleteController`, y
   el coste es explícito en el borde HTTP en lugar de estar escondido en un command.
3. **Un fichero menos que un constructor**: el command era, de hecho, el sitio donde se
   expresaba la construcción de la identidad. Su eliminación deja esa construcción repartida
   entre el controlador y la llamada al caso de uso; el código es más corto, pero la
  responsabilidad queda en el adaptador de entrada.

## 5. Alternativas descartadas

1. **Adenda a ADR-067**. Rechazada: el §Alcance de ADR-067 es el **payload canónico del
   sync y de la auditoría**, y su §6 excluye explícitamente el flujo de borrado ("sólo queda
   `DeletePurchaseNoteCommand`, que es otro flujo"). Una adenda contradiría el propio enunciado
   de alcance de la ADR que enmienda, y mezclaría dos decisiones —la forma del payload y la
   forma de la entrada del borrado— que no comparten motivo.
2. **Adenda a ADR-063**. Rechazada: el §Alcance de ADR-063 excluye explícitamente "los
   endpoints de auditoría ni de borrado". Su objeto es la paridad estructural y de reglas de
   negocio del **contenido** de los albaranes, no la firma de entrada del endpoint de borrado.
3. **Mantener el command como API pública**. Rechazada: nadie fuera de `purchase` lo consume
   (`grep` sobre `purchase/src`, `shared/src`, `catalog/src`, `provider/src` y `customer/src` no
   devuelve ningún uso). No hay ningún contrato que preservar, ni cliente, ni módulo dependant.
4. **Mover la construcción de la identidad al caso de uso** (que el command se quede, y sea el
   caso de uso quien construya `PurchaseNoteId` a partir de sus dos VOs). Rechazada: devolvería
   el command por la puerta de atrás —el tipo seguiría existiendo, sólo cambiaría de signo— y
   además situaría la construcción de la identidad fuera del borde HTTP, que es donde se
   traducen los tipos de la ruta (`int` → VOs → identidad). La identidad se construye donde se
   traducen los tipos, no un nivel más adentro.
5. **Cambiar el command por otro command** (por simetría formal con otros flujos). Rechazada:
   el problema no es el nombre del tipo sino su existencia: un command sin validación propia
   no aporta nada sobre la identidad tipada que ya existe.
6. **Fuera de alcance, explícitamente: la divergencia de lecturas del gateway.** `purchase`
   llama a `exists` + `isAlreadyInvoiced` (dos llamadas al ERP) mientras `sales` llama a
   `findNoteStatus` (una). **Esta ADR no lo toca**: es una decisión propia sobre el gateway y su
   número de consultas, no sobre el tipo de entrada del caso de uso. Queda dicho aquí para que
   nadie lo lea como una consecuencia de este cambio.

## 6. Verificación

Comandos de aceptación:

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
grep -rn "DeletePurchaseNoteCommand" . --exclude-dir=.git --exclude-dir=target
./mvnw -pl purchase test     # 397 tests, 0 fallos
./mvnw -pl purchase verify   # 397 tests + 21 ITs contra SQL Server real, 0 fallos
./mvnw test                  # reactor completo (9 módulos), BUILD SUCCESS
xmllint --noout docs/design/purchases/delete-purchase-note-usecase-ports.svg
```

Criterios de aceptación:

- `grep -rn "DeletePurchaseNoteCommand" . --exclude-dir=.git --exclude-dir=target` → sólo
  quedan **referencias históricas**: el §Alcance de ADR-044, el §6 de ADR-067, esta ADR y los
  documentos ODD cerrados que describen la creación del flujo
  (`odd/tasks/purchase-delete-purchase-note.md`, `odd/tasks/purchase-canonical-dto.md`) más el
  documento de seguimiento de esta decisión. **Ninguna referencia viva en código ni en tests.**
- `./mvnw -pl purchase test` → BUILD SUCCESS, 397 tests, 0 fallos.
- `./mvnw -pl purchase verify` → BUILD SUCCESS: 397 tests unitarios/slice + **21 IT** contra el
  contenedor SQL Server real (`mcr.microsoft.com/mssql/server:2022-latest`), 0 fallos.
- `./mvnw test` (reactor, 9 módulos) → BUILD SUCCESS: 3748 tests agregados
  (`test-support` 82 · `shared` 1184 · `customer` 515 · `provider` 485 · `catalog` 159 ·
  `sales` 821 · `purchase` 397 · `app` 105), 0 fallos, 0 errores, 0 saltados.
- `xmllint --noout docs/design/purchases/delete-purchase-note-usecase-ports.svg` → 0 (sin
  salida). El diagrama ya no dibuja ninguna clase que no exista en el código.

## 7. Seguimiento

1. **No hay tarea para Datom**: el contrato HTTP no cambia —ni ruta, ni status, ni cuerpo de
   error, ni mensajes— a diferencia de ADR-067, que sí movió el tipo de `carrier.code`.
2. **Pendiente del owner**: la validación visual del diagrama
   `docs/design/purchases/delete-purchase-note-usecase-ports.svg` tras el borrado de la caja
   del command y el reajuste del paquete `purchase.application` (AGENTS.md §10).
3. **Vigilar la paridad compra–venta** en la próxima auditoría SOLID & DRY: el único punto
   conocido que sigue divergiendo es la **divergencia de lecturas del gateway**
   (`exists` + `isAlreadyInvoiced` frente al `findNoteStatus` único de `sales`), que esta ADR
   deja explícitamente fuera de su alcance (§5.6).
