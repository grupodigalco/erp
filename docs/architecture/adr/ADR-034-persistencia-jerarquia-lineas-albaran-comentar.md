# ADR-034: Persistencia de la jerarquía de líneas de albarán en `albfacli.COMENTAR` y omisión de la Partida Arancelaria

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-03 |
| **Alcance** | `sales/` — persistencia y rehidratación de la jerarquía de líneas del albarán de venta en `albfacli.COMENTAR`: envelope JSON (formato moderno), referencia textual a `CODART` (formato histórico) y el patrón `Strategy` que selecciona entre ambos. Tipos nuevos en `sales/infrastructure/erp/wingest/metadata/` (`LineHierarchyMetadata`, `LineCommentPayload`, `LineCommentCodec`) y en `sales/infrastructure/erp/wingest/mapper/hierarchy/` (interfaz, dos estrategias, factoría y selector). `sales/infrastructure/erp/wingest/mapper/line/SalesNoteLineItemMapper.java` y `.../mapper/SalesNoteLineEntityMapper.java` — escritura y rehidratación de la línea. |
| **Modifica** | No modifica ADR-001 a ADR-033, ni el dominio (`sales/domain/`), ni el esquema relacional de Wingest, ni las columnas físicas de `albfacli`. **Aplica** ADR-007 §3.7 (read path deliberadamente relajado), ADR-009 (el cap de truncado vive en la infraestructura; `COMENTAR` no se trunca), ADR-010 (sub-paquetes por fase bajo `mapper/`), ADR-021 (utilidades de mapeo Wingest canónicas), ADR-025 (guard de albarán facturado previo a la escritura), ADR-026 (familias de contadores: `IDLINEA` es un identificador técnico del bridge) y ADR-029 (reserva de bloque de `IDLINEA` y reconciliación de líneas por `NUMLIN`). |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.2 (bridge stateless, single-caller); [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-007](./ADR-007-two-path-vo-construction.md) §3.7 (read path relajado) y §3.8 (reload tras UPSERT); [ADR-009](./ADR-009-politica-truncado-campos-sync-erp.md) (política de truncado por campo); [ADR-010](./ADR-010-mapper-phase-sub-packages.md) (sub-paquetes de fase bajo `mapper/`); [ADR-012](./ADR-012-jpa-upsert-natural-pk.md) (UPSERT por clave natural); [ADR-024](./ADR-024-english-only-codebase-language-convention.md) (el código es inglés; los Wingest físicos conservan su nombre); [ADR-025](./ADR-025-estado-facturacion-albaranes-wingest.md) (un albarán facturado no se reescribe); [ADR-026](./ADR-026-dualidad-contadores-wingest.md) (`IDLINEA` es un identificador técnico del bridge, no un número de línea); [ADR-029](./ADR-029-reserva-bloque-idlinea-reconciliacion-lineas-albaran.md) (reconciliación de líneas por `NUMLIN`); [ADR-030](./ADR-030-unificacion-codigo-intrastat-catalog-sales.md) (la Partida Arancelaria es un VO unificado en `shared/`); |
| **Tracking** | [`odd/tasks/sales-note-line-hierarchy-persistence.md`](../../../odd/tasks/sales-note-line-hierarchy-persistence.md) (formato moderno) y [`odd/tasks/sales-note-line-hierarchy-legacy-format.md`](../../../odd/tasks/sales-note-line-hierarchy-legacy-format.md) (formato histórico) |

---

## 1. Contexto

### 1.1 La necesidad

El albarán de venta (`RF-7`) no es una lista plana de líneas: una línea puede
ser la **cabecera de un pack** con sus **componentes**, y una línea puede
llevar **extensiones** (ampliación de garantía, ampliación de taller) colgando
de ella. La jerarquía la define Datom y el dominio la valida con rigor
(`SalesNote.requireLineHierarchy`, `requirePacks`, `requirePackHeaderTotals`):
un pack exige ≥ 1 componente, exactamente **un** componente principal, y ese
componente principal debe ser la primera línea del pack; una extensión debe
apuntar a una línea suelta o a un componente de pack; una cabecera de pack
nunca lleva importe propio.

Esa estructura la necesitan la **facturación** y la **impresión
estructurada** aguas abajo. El bridge, hoy, sólo **escribe** albaranes
(ADR-001 §2.2: el ERP Externo no es la fuente de la verdad y no devuelve
albaranes a Datom), pero el read path de líneas debe poder reconstruir el
árbol exacto cuando ese caso de uso llegue.

### 1.2 El síntoma: la jerarquía se validaba y luego se tiraba

`albfacli` tiene 35 columnas mapeadas y **ninguna** de ellas identifica el
tipo de la línea ni referencia a su línea padre. La consecuencia era
literalmente visible en el código: `SalesNoteLineIdentificationMapper`
devolvía siempre

```java
// The line table does not store the role of the line nor its parent, so the read path
// rehydrates a standalone line instead of inventing a hierarchy (ADR-007).
return new LineHierarchy(lineNumber, LineRole.STANDALONE, Optional.empty(), false);
```

Es decir: el dominio validaba la jerarquía con todo rigor, el write path la
descartaba, y el read path rehidrataba **todas** las líneas como sueltas. La
jerarquía no era *round-trippable*. Un albarán con packs, releído, se
convertía en una lista plana sin packs.

### 1.3 La restricción de fondo: el DDL de Wingest no es nuestro

El repositorio **no contiene el DDL de `albfacli`** (ADR-029 §3.3; el mapa de
35 columnas procede de un acuerdo de columnas, no de un DDL verificado). El
esquema pertenece al ERP Externo: el bridge es su **único consumidor JDBC**
(ADR-001) pero no su dueño. Una columna nueva no es una decisión que el
bridge pueda tomar por su cuenta — implicaría un `ALTER TABLE` sobre el
sistema de producción de un tercero.

La decisión, por tanto, tiene que ser: **reutilizar una columna existente**
que admita el dato, sin tocar el esquema.

### 1.4 La colisión: `COMENTAR` ya estaba ocupado

`COMENTAR` (`varchar(MAX)`, en el grupo `SalesNoteLineEntityItem`) era el
**slot de la Partida Arancelaria**: el código Intrastat viajaba ahí como
texto libre (`SalesNoteLineItemMapper.intrastatCode`). Usar la misma columna
para la jerarquía sin más habría destruido el dato, y además arrastraba un
defecto ya documentado: `odd/tasks/intrastat-code-phase3-real-column.md`
(Q2) señalaba que un texto corto como `"PEDIDO 12"` se normalizaba a un
heading arancelario **aceptado**.

### 1.5 Y el formato histórico, que no es JSON

Los registros antiguos de Wingest no tienen envelope: ahí la jerarquía se
expresaba **referenciando el código de artículo**. La línea padre era la que
tenía su `CODART`; la línea hija llevaba en su `COMENTAR` el `CODART` de una
línea **anterior**. Resolver eso es trabajo **entre líneas** (hay que buscar
el padre escaneando las líneas previas), mientras que el envelope moderno se
resuelve **línea a línea**. No es la misma clase de problema y no cabía en
la misma función.

---

## 2. Decisión

### 2.1 D1 — `COMENTAR` es, en exclusiva, el contenedor de la jerarquía

`albfacli.COMENTAR` transporta **sólo** metadatos de jerarquía, en dos
formatos coexistentes:

**Formato moderno (el que escribe el bridge).** Un envelope JSON compacto:

```json
{"role":"PACK_COMPONENT","parentLineNumber":1,"mainComponent":true}
```

| Campo | Tipo | Significado |
|---|---|---|
| `role` | string | nombre del `LineRole`: `STANDALONE`, `PACK_HEADER`, `PACK_COMPONENT`, `WORKSHOP_EXTENSION`, `WARRANTY_EXTENSION` |
| `parentLineNumber` | number \| null | número de la línea padre |
| `mainComponent` | boolean | componente principal de su pack |

El envelope **sólo se escribe cuando la línea aporta información**: una
línea suelta sin padre ni marca de componente principal conserva el texto
vacío que la columna tenía antes. Así la pantalla heredada de Wingest y el
albarán impreso no se llenan de JSON en cada línea ordinaria.

**Formato histórico (sólo lectura).** Una referencia textual: el `COMENTAR`
de la línea hija contiene el `CODART` de una línea anterior. La rehidratación
de este formato va por el patrón **Strategy**:

- `LineHierarchyRehydrationStrategy` — interfaz interna;
- `ModernJsonLineHierarchyStrategy` — envelope moderno, línea a línea;
- `LegacySkuReferenceLineHierarchyStrategy` — formato histórico, entre
  líneas;
- `LineHierarchyRehydrationResolver` — selector.

El selector decide **por albarán**, no por línea: si alguna línea lleva un
envelope, manda la estrategia moderna; si ninguna lo lleva, manda la
histórica. Un envelope se reconoce **por su contrato** (la presencia del
campo `role`), no por "ser un objeto JSON": una fila histórica cuyo texto
sea casualmente un objeto JSON no debe voltear el formato del albarán
entero y destruir la jerarquía del resto de líneas.

La estrategia histórica recorre las líneas en orden de `NUMLIN` y lleva un
registro de los `CODART` ya procesados. Una línea cuyo `COMENTAR` coincide
con el `CODART` de una línea **anterior** es una hija (`WORKSHOP_EXTENSION`);
el `CODART` propio se registra **después** de procesar la línea, de modo que
una fila que lleva su propio código en el comentario nunca se apunta a sí
misma. Toda línea apuntada pasa a ser `PACK_HEADER`.

### 2.2 D2 — Una única implementación de las reglas de coherencia

`LineHierarchyMetadata.coherent(metadata, lineNumber)` es el **único** dueño
de las reglas de jerarquía, y lo usan **el write path y el read path**:

- un rol contenedor (`STANDALONE`, `PACK_HEADER`) no tiene padre ni marca de
  componente principal;
- un rol hijo (`PACK_COMPONENT`, `WORKSHOP_EXTENSION`, `WARRANTY_EXTENSION`)
  siempre tiene padre, y ese padre es **estrictamente menor** que el número
  de su propia línea;
- la marca de componente principal pertenece sólo a un `PACK_COMPONENT`;
- una combinación imposible **degrada** a `STANDALONE` en lugar de fallar.

Aplicarla en ambos lados es lo que garantiza que el bridge **nunca persiste
una jerarquía que él mismo se negaría a rehidratar**. Es la diferencia entre
escribir `{"role":"STANDALONE","parentLineNumber":null,"mainComponent":true}`
—que el read path descartaría— y escribir la forma coherente.

### 2.3 D3 — La Partida Arancelaria se desacopla de `COMENTAR`

**Datom es la única fuente de verdad de la Partida Arancelaria.** Los
albaranes **no viajan de Wingest a Datom**, así que no hace falta
sincronizar la partida arancelaria contra Wingest, y `albfacli` no tiene
ninguna otra columna de aduana.

En consecuencia:

- el envelope JSON **no lleva** campo de Partida Arancelaria;
- **no existe** ningún mapeo bidireccional de la Partida Arancelaria contra
  `COMENTAR`, ni en el write path ni en el read path;
- la línea rehidratada lleva la Partida Arancelaria **ausente**.

El heading sigue llegando de Datom y sigue viviendo en el dominio
(`SalesNoteLine.intrastatCode()`, VO unificado en ADR-030): simplemente se
**descarta en la frontera de persistencia**.

Con esto desaparece también la colisión de §1.4: un `COMENTAR` histórico
que contiene un código de artículo como `"ART-001"` se lee como referencia
SKU y **nunca** como heading arancelario.

### 2.4 D4 — Los precios, costes y descuentos reales se conservan por línea

La jerarquía es un dato **estructural**; el precio es un dato **comercial**.
No se mezclan.

Cada línea conserva en Wingest sus figuras reales, tal y como ya hacía el
`SalesNoteLinePricingMapper` (que esta ADR **no toca**):

| Columna | Contenido |
|---|---|
| `PREVEN` | precio unitario, en moneda base |
| `PRECOS` | coste unitario, en moneda base |
| `SUBTOT` / `NETO` | importe total de la línea, en moneda base |
| `TANDTO` | porcentaje de descuento de la línea |
| `PREDIV` / `SUBTOTDIV` | importes en moneda de documento (sólo cuando el documento no está en EUR) |
| `TIPIVAART` | categoría de IVA de la línea (el tipo lo resuelve la cabecera) |

Esto salvaguarda la **exactitud estadística** en el ERP externo: un artículo
de regalo a precio cero escribe ceros reales, un descuento directo escribe
su importe real, y ninguna línea queda "aplanada" por la decisión de la
jerarquía.

Dos límites de fidelidad que el formato de columna impone, y que quedan
**fijados por test** para que no se confundan con un defecto:

- una **cascada** de porcentajes se guarda como su porcentaje **efectivo**
  (`10 % + 5 %` → `14.50`), de modo que vuelve como un solo paso;
- un descuento de **importe fijo** no tiene porcentaje, así que `TANDTO` se
  escribe como `0.00` (el bridge no inventa una cifra) y vuelve como "sin
  descuento". **El importe real de la línea sí se conserva**.

### 2.5 D5 — El read path es infraestructura relajada

El read path se gobierna por **ADR-007 §3.7**: la rehidratación es un
snapshot, no un dato en el que Datom confíe, y por eso es **deliberadamente
relajada**. Ninguna fila corrupta, heredada, vacía o malformada puede
provocar una excepción: todo degrada a `STANDALONE`.

> **Actualización 2026-11-04 (ADR-035).** El read path **ya tiene un consumidor en
> producción**: `WingestSalesNoteGateway.create` y `update` releen el albarán
> persistido (cabecera + líneas) y lo devuelven rehidratado, y
> `POST /api/sales-notes/sync` responde con el `SalesNoteDto` de ese snapshot.
> La composición de las líneas vive en `SalesNoteEntityMapper.withLines(...)`, que
> usa el constructor *bypass* del agregado porque el snapshot relajado puede no
> cumplir los invariantes del camino validado. La infraestructura entregada aquí
> —el `Strategy`, el selector y el mapeo de lista en
> `SalesNoteLineEntityMapper.toDomain(List<SalesNoteLineEntity>, ...)`— sigue siendo
> la base, y el caso de uso de facturación/impresión seguirá siendo su segundo
> consumidor.

### 2.6 D6 — El dominio no se toca

`sales/domain/` es **exactamente igual** que antes: ni `LineHierarchy`, ni
`LineRole`, ni `SalesNoteLine` cambian. El dominio no sabe que existe
`COMENTAR`, ni que existe JSON, ni que existe Wingest. El envelope, el
codec, las estrategias y el selector viven todos en
`sales/infrastructure/erp/wingest/`, y el VO `LineHierarchy` se construye
con los constructores *bypass* de ADR-007 (compact constructor vacío), que
no validan y no lanzan.

---

## 3. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| **Añadir columnas nuevas a `albfacli`** (tipo de línea, línea padre) | El esquema de Wingest no es del bridge: implicaría un `ALTER TABLE` sobre el ERP de producción de un tercero, fuera del control del repositorio y de su proceso de cambio. |
| **Usar otra columna libre existente** | `DESMOD` es la descripción (y se trunca a 50, ADR-009), `CANPED`/`CANSER` son cantidades, `CODALM` es el almacén. No hay ninguna columna de texto libre apta que no esté ya comprometida con su propósito. |
| **Guardar la jerarquía como un árbol JSON anidado** en el `COMENTAR` de la cabecera | El read path de Wingest es **orientado a fila**: la reconciliación de ADR-029 empareja las líneas por `NUMLIN` y sobrevive línea a línea. Un árbol anidado en la cabecera no sobrevive al alta, la baja o el cambio de una línea suelta, y obligaría a reconstruir el árbol completo en cada escritura. El envelope plano con punteros sí sobrevive. |
| **Reconstruir la jerarquía desde los precios o las cantidades** | Un precio a cero no distingue un artículo de regalo de una extensión sin coste; las cantidades no codifican la pertenencia. No hay información suficiente: hace falta un dato explícito. |
| **Mantener la Partida Arancelaria dentro del envelope** | La obligaba a compartir la columna con la jerarquía y arrastraba la colisión de §1.4 (un texto libre se normaliza a un heading arancelario válido). Con Datom como única fuente de verdad, el heading no necesita persistirse: `albfacli` no tiene columna de aduana. |
| **Seleccionar el formato línea a línea en vez de por albarán** | La estrategia histórica necesita el conjunto de líneas; resolver un albarán mezclando dos formatos daría una jerarquía incoherente según qué línea se mirase. La decisión es del albarán. |
| **Validar la jerarquía rehidratada con elAggregate** | El read path es un snapshot relajado (ADR-007 §3.7). Una cabecera de pack histórica rehidrata como `PACK_HEADER` **con su propio importe**, combinación que `requirePackHeaderTotals` prohíbe: validarla en la lectura haría fallar filas perfectly legítimas. |

---

## 4. Consecuencias

**Positivas**

- La jerarquía de líneas es **round-trippable**: un albarán con packs y
  extensiones releído devuelve el árbol exacto, y esa es la condición para
  la facturación y la impresión estructuradas.
- **No se altera el dominio**: `sales/domain/` queda intacto, y el
  `ApplicationLayerDependencyTest` sigue verificando que la capa de
  aplicación no referencia infraestructura.
- **Compatible hacia atrás con los registros históricos**: las filas que ya
  existían en Wingest se leen con la estrategia histórica, sin migración de
  datos y sin reescribir el ERP externo. Un albarán histórico releído y
  reescrito por el bridge se **actualiza** al formato moderno.
- **Acoplamiento limitado con la base de datos heredada**: la columna usada
  es de texto libre y su semántica es **auto-descriptiva** (el propio
  contenido dice qué formato es), así que no depende de knowledge externo
  para interpretarse, y ninguna otra tabla de Wingest se ve afectada.
- **Las cifras comerciales quedan intactas**: precios, costes y descuentos
  reales por línea, con los límites de fidelidad del §2.4 fijados por test.
- La columna `COMENTAR` deja de ser un "slot" genérico con tres usos
  distintos (nota de Wingest, Partida Arancelaria y jerarquía): pasa a tener
  **un** propósito documentado.

**Negativas / costes**

- `COMENTAR` deja de mostrar el texto que el usuario ve en la pantalla
  heredada de Wingest para las líneas con jerarquía: ve el JSON. Es el coste
  directo de usar el contenedor como portador de metadatos.
- El contenido de la columna deja de ser legible por un humano sin conocer
  el contrato. Mitigado por el formato compacto y por el hecho de que sólo
  las líneas **con** jerarquía lo llevan.
- El read path tiene una dependencia conceptual del formato: si Wingest
  aceptara someday un tercer formato en `COMENTAR`, habría que añadir una
  estrategia más al `Strategy` (y el selector debe reconocer un envelope por
  su campo `role`, no por "parece un objeto JSON").
- `LineCommentCodec` usa **Jackson 3** (`tools.jackson.*`), que llega
  transitivamente por `spring-boot-starter-web`. Es el mismo patrón que ya
  usa `CustomerObsintSerializer` en `customer/`, pero conviene tenerlo
  presente si algún día se endurece la regla de dependencias declaradas.
- La **selección del formato es por albarán**: un albarán con una sola fila
  que contenga un objeto JSON sin campo `role` no se volcaría de formato. La
  detección por contrato (`role`) lo evita, pero es una sutileza que hay
  que conocer.

---

## 5. Riesgo identificado

**El ancho físico real de `albfacli.COMENTAR` en el entorno real de Wingest
sigue sin verificarse.** El mapeo JPA declara `length = 1048576`
(`varchar(MAX)`), pero ese valor procede del **mapa de columnas acordado**,
no de un DDL verificado (ADR-029 §3.3;
`odd/tasks/sales-note-line-hierarchy-persistence.md`, riesgo abierto).

El envelope pesa ~75 caracteres como máximo (73 en el caso más largo, una
extensión), muy por debajo de cualquier ancho
plausible para una columna de texto libre. Si la columna real fuera más
estrecha, SQL Server produciría un **error de truncamiento en la escritura**
—un fallo ruidoso, no una pérdida silenciosa— y la jerarquía de esa línea
se perdería, pero el resto de la fila (precio, coste, cantidad) se habría
escrito o rechazado en la misma operación.

**Acción pendiente antes de producción:** confirmar en la base de datos real
de Wingest el tipo y la longitud de `albfacli.COMENTAR`, con la misma
consulta que ya está preparada en
`odd/tasks/intrastat-code-phase3-real-column.md`.

---

## 6. Trazabilidad

- Requisito funcional: **RF-7** (`docs/requirements/SPEC.md`) — albarán de
  venta con líneas jerárquicas (packs y extensiones). La jerarquía es un
  requisito de **lectura** aguas abajo (facturación, impresión
  estructurada), no del contrato de sincronización actual.
- Documentos de seguimiento:
  [`odd/tasks/sales-note-line-hierarchy-persistence.md`](../../../odd/tasks/sales-note-line-hierarchy-persistence.md)
  (formato moderno) y
  [`odd/tasks/sales-note-line-hierarchy-legacy-format.md`](../../../odd/tasks/sales-note-line-hierarchy-legacy-format.md)
  (formato histórico).
- Commits: `eaac9d6` (formato moderno) y `d531e45` (formato histórico), en
  `feature/wingest-sales-note-gateway-impl`.

| Comportamiento | Test |
|---|---|
| El envelope se escribe con rol, padre y marca de componente principal | `LineCommentCodecTest`, `SalesNoteLineEntityMapperTest` |
| Una línea sin información conserva el texto vacío de la columna | `LineCommentCodecTest`, `LineHierarchyRoundTripTest` |
| La Partida Arancelaria **no** viaja en la columna y la línea rehidratada la lleva ausente | `SalesNoteLineEntityMapperTest`, `LineHierarchyRoundTripTest` |
| Round trip de cada `LineRole` con y sin marca de componente principal | `LineHierarchyRoundTripTest` |
| Una combinación imposible degrada a `STANDALONE` en lugar de fallar | `LineHierarchyRoundTripTest`, `LineCommentCodecTest` |
| Una columna nula, vacía o malformada no lanza | `LineHierarchyRoundTripTest` |
| Una línea sin grupo de item no rompe el read path | `LineHierarchyRoundTripTest` |
| El formato se selecciona por albarán | `LineHierarchyRehydrationResolverTest` |
| Una fila histórica con un objeto JSON sin `role` no volca el formato del albarán | `LineHierarchyRehydrationResolverTest` |
| Padre histórico con `COMENTAR` vacío + hija con `COMENTAR = CODART` | `LegacySkuReferenceLineHierarchyStrategyTest`, `LineHierarchyRoundTripTest` |
| Padre histórico con `COMENTAR = su propio CODART` + hija con `COMENTAR = CODART` | `LegacySkuReferenceLineHierarchyStrategyTest` |
| El `CODART` propio se registra después de procesar la línea (nunca se apunta a sí misma) | `LegacySkuReferenceLineHierarchyStrategyTest` |
| Precio, coste, descuento e importe reales por línea; artículo de regalo a cero | `SalesNoteLineEntityMapperTest` (`RealCommercialFigures`) |
