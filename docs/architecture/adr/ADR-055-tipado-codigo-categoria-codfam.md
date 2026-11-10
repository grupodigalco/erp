# ADR-055: Tipado del código de categoría `CODFAM` (`CategoryCode`)

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-09 |
| **Alcance** | `shared/domain/valueobjects/category/` — nuevo `CategoryCode` e `InvalidCategoryCodeException` (propietario único del invariante). Consumidores: `shared/` (`CategoryProjection`, `CategoryCodeResolver`, `FamilyEntityMapper`) y `catalog/` (`ProductEntityMapper`, `WingestCatalogGateway`). |
| **Modifica** | No modifica ADR-001 a ADR-054, ni el esquema de Wingest, ni las columnas físicas (`familia.CODFAM`, `articulo.CODFAM`). **Extiende** ADR-007 §3.1 (los dos caminos de construcción) y aplica ADR-023 (las proyecciones viven en la capa de aplicación) y ADR-030 (precedente del VO de negocio compartido). |
| **Decisiones relacionadas** | [ADR-007](./ADR-007-two-path-vo-construction.md) (construcción en dos caminos, §3.1/§3.2/§3.7); [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md) (las proyecciones de datos de referencia viven en `application/projection/`); [ADR-030](./ADR-030-unificacion-codigo-intrastat-catalog-sales.md) (precedente: un código de negocio compartido entre módulos es un VO tipado en `shared/domain/valueobjects/`); [ADR-024](./ADR-024-english-only-codebase-language-convention.md) (idioma del código). |
| **Tracking** | [`odd/tasks/task-20-read-path-bypass-and-category-code.md`](../../../odd/tasks/task-20-read-path-bypass-and-category-code.md) (T-18, Parte B) |

---

## 1. Contexto

### 1.1 Qué es `CODFAM`

`CODFAM` es el código de **familia / categoría** de Wingest: es la clave primaria de
la tabla `familia` y una columna `char(5)` de `articulo`. El catálogo de `familia`
guarda, por cada código, la descripción (`des`) y el texto de categoría con el que
Datom envía el producto (`desadi`).

El bridge **no** recibe el código de Datom: `ProductDto.category` es texto libre y
el bridge lo resuelve en servidor contra el catálogo de `familia`. El código, por
tanto, **nunca cruza el contrato REST**: es un detalle interno del bridge y del
ERP externo.

### 1.2 El defecto: una `String` cruda cruzando la capa de aplicación

Antes de este ADR, el código de categoría era una `String` sin tipo en las cuatro
capas:

| Capa | Antes |
|---|---|
| `shared/application/projection/CategoryProjection` | `record CategoryProjection(String code, String name, String description)` |
| `shared/application/usecase/CategoryCodeResolver` | `public static final String DEFAULT_CATEGORY_CODE = "00001"` y `String resolve(String categoryText)` |
| `shared/infrastructure/.../FamilyEntityMapper` | `new CategoryProjection(codfam, ...)` |
| `catalog/infrastructure/.../ProductEntityMapper` | `toEntity(Product product, String codfam)` |

Consecuencias del `String` crudo:

1. **Ninguna invariante.** Nada impedía escribir un código vacío, un código de
   40 caracteres o un código con espacios en una columna `char(5)`: el error
   aparecería como un 500 del ERP externo, no como un error del bridge.
2. **El tipo no decía qué era.** `String codfam` es indistinguible de
   `String sku` o de    `String desadi` en la firma del mapper; el compilador no
   avisaba de que se estaba truncando un catálogo a un código.
3. **La duplicación del invariante físico.** La longitud `5` vive en la
   anotación JPA de `articulo.CODFAM` y en la del `familia.CODFAM`, sin ningún
   tipo que la proteja: el valor fácil de cambiar es el que no está tipado.

### 1.3 El camino de escritura y el de lectura

Los dos caminos no se comportan igual, y el tipo debe reflejarlos:

- **Escritura** (`catalog` → `articulo.CODFAM`): el valor sale de un catálogo
  consultado en Wingest y se persiste. Aquí el invariante debe **rechazar**.
- **Lectura** (`familia.CODFAM` → `CategoryProjection`): la fila ya está
  persistida. El bridge es *stateless* (ADR-001 §2.2), así que una fila legada
  no puede corregirse para satisfacer un invariante nuevo: aquí el bypass debe
  **aceptar**.

---

## 2. Decisión

### 2.1 El tipo es un value object: `CategoryCode`

`CODFAM` es **un atributo de negocio con identidad**, no un dato de referencia
externo: es la clave del catálogo de familias, la que el bridge escribe en
`articulo` y la que devuelve en la proyección. Se modela, por tanto, como un VO
de dominio (skill `clean-architecture` §5, criterio de proyección) y **no** como
una `String`.

### 2.2 La ubicación es `shared/domain/valueobjects/category/`

El valor lo consumen **dos módulos**: `shared/` (que resuelve y proyecta el
código) y `catalog/` (que lo persiste). La regla de ≥ 2 consumidores lo coloca
en `shared/`: AGENTS.md §2, ADR-005 §6 y la skill `vo-construction` §5 /
diagnóstico #6. Precedente directo: ADR-030 (§2.2) hizo lo mismo con
`IntrastatCode`, un código de negocio compartido entre `catalog` y `sales`.

Por qué un paquete nuevo `category/` y no `fiscal/` o `text/`: `fiscal/` es el
hogar de los VOs fiscales (IVA, regímenes, retenciones, Intrastat) y `text/` el
de los textos libres; un **código de catálogo de familias** no es ninguna de las
dos cosas, y el paquete `category/` deja el sitio visible para los VOs futuros
de la familia de producto.

### 2.3 La construcción: los dos caminos de ADR-007

| Camino | Firma | Comportamiento | Quién lo usa |
|---|---|---|---|
| **Fábrica validada** | `create(String)` | Valida el invariante; lanza `InvalidCategoryCodeException` | Construcción del valor por defecto y de cualquier código nuevo |
| **Constructor canónico de bypass** | `new CategoryCode(value)` | Cuerpo vacío, sin validación ni normalización | `FamilyEntityMapper` (Entidad → Proyección): la fila ya está persistida |

No hay un tercer camino (`fromStorage` / `rehydrate`): ADR-007 §3.1 y §3.7. El
constructor canónico **es** el camino leniente.

### 2.4 El invariante: la clave del catálogo `familia` en un `char(5)`

`CategoryCode.create(...)` rechaza:

| Regla | Motivo |
|---|---|
| `null` o blanco | Un código vacío no identifica ninguna familia: la fila escrita sería ilegible |
| Más de 5 caracteres | `CODFAM` es la clave primaria de `familia` y una columna `char(5)` de `articulo`: un código más largo no existe en el catálogo y no cabe en la columna |

El invariante es **deliberadamente mínimo**: no se exige un patrón numérico
(`\d{5}`) porque el catálogo real de Wingest mezcla claves numéricas
(`89170`) con claves alfanuméricas, y estrecharlo rechazaría familias que
existen. La longitud viene del **almacén físico**, no de una convención de
naming.

La **normalización** (el `trim` del `char(5)` relleno con espacios) sigue
siendo del mapper, conforme a ADR-007 §3.2: `FamilyEntityMapper` recorta el
valor persistido **antes** de construir el VO, y el bypass no normaliza.

### 2.5 La proyección lleva el tipo, no la `String`

`CategoryProjection.code` pasa de `String` a `CategoryCode`:

```java
public record CategoryProjection(
        CategoryCode code,
        String name,
        String description) {
}
```

Esto **no** contradice ADR-023: la proyección sigue viviendo en
`shared/application/projection/` porque es el contrato de salida de la
capacidad; lo que cambia es que su componente de código es ahora un VO de
dominio, igual que lo es `Country` en otras proyecciones del puente. La capa
de aplicación puede (y debe) referenciar el dominio; lo que ADR-023 prohíbe es
que la aplicación importe `infrastructure`.

### 2.6 El resolver devuelve el tipo

`CategoryCodeResolver.resolve(...)` devuelve `CategoryCode` y su constante
pasa a ser del mismo tipo:

```java
public static final CategoryCode DEFAULT_CATEGORY_CODE = CategoryCode.create("00001");
```

La **semántica no cambia**: texto en blanco o `null` → código por defecto sin
consultar el catálogo; sin coincidencia → código por defecto; con coincidencia
→ el código de la familia encontrada.

### 2.7 La escritura: la entidad conserva la `String`

`ProductEntity.codfam` **sigue siendo un `String`**: es un artefacto de
persistencia y una columna JPA de longitud fija no admite un VO sin un
`AttributeConverter` (y el bridge no introduce convertidores). Lo que cambia es
el **único punto de escritura**:

```java
public static ProductEntity toEntity(Product product, CategoryCode categoryCode) {
    ...
    entity.setCodfam(categoryCode.value());
```

`WingestCatalogGateway` resuelve el código, lo recibe ya tipado y lo pasa al
mapper. A partir de ahí, la `String` cruda **no vuelve a cruzar la capa de
aplicación**.

### 2.8 El contrato HTTP no cambia

`ProductDto.category` sigue siendo texto libre enviado por Datom y resuelto en
servidor. **Ninguna** anotación Swagger, ningún nombre de campo JSON y ninguna
validación de payload cambia. Este ADR es un cambio **interno**: el mismo
producto con la misma categoría sigue produciendo la misma fila en `articulo`.

---

## 3. Consecuencias

### 3.1 Positivas

- El invariante del código físico (`char(5)`, no vacío) tiene **un solo sitio**
  donde cambiar: `CategoryCode.create(...)`.
- La firma `toEntity(Product, CategoryCode)` deja de ser ambigua: el compilador
  obliga a que quien persiste la categoría tenga un código tipado.
- La proyección de la capacidad de categorías es **tan tipada** como el resto
  del dominio, sin moverla de capa.

### 3.2 Costes

- `CategoryCodeResolver.resolve(...)` cambia su tipo de retorno: los
  consumidores leen `.value()` para obtener la `String`. Los tests afectados
  son los de `shared/` y `catalog/` (ningún otro módulo usa esta capacidad).
- `CategoryProjection.code` cambia su tipo: el mismo.
- El mensaje de la excepción de dominio es nuevo
  (`Invalid category code '…': …`), pero **ningún endpoint lo expone**: el
  código nunca viene de Datom, así que no hay 422 nuevo.

### 3.3 Neutras

- Las columnas físicas no se tocan: `familia.CODFAM` y `articulo.CODFAM`.
- Sin cambios de `pom.xml`: `catalog` ya dependía de `erp-bridge-shared`.
- Sin convertidor JPA: `ProductEntity.codfam` sigue siendo un `String`.
- El contrato REST, sus anotaciones Swagger y sus nombres de campo JSON
  quedan **intactos**.

---

## 4. Alternativas rechazadas

### 4.1 Dejar el `String` crudo en la proyección

Descartada. Es el estado actual: `CategoryProjection(String code, …)` no
expresa qué es el código, no tiene invariante y deja que un valor inválido
llegue a la columna `char(5)`. Además, una vez que la proyección está en la
capa de aplicación (ADR-023), el coste de convertirla a un tipo tipado es
mayor que el de haberlo hecho desde el principio: la frontera del dominio ya
está cruzando la aplicación.

### 4.2 Un traductor propiedad del vendor en `shared/infrastructure/erp/wingest/categories/`

Descartada por la **regla de dirección de dependencias**: `CategoryProjection`
vive en `shared/application/projection/` y el resolver vive en
`shared/application/usecase/`. Si el tipo del código fuera un traductor del
adaptador Wingest, la capa de aplicación tendría que importar
`infrastructure`, que es exactamente lo que ADR-023 cerró (y lo que el guard
`ApplicationLayerDependencyTest` hace fallar en el build). Un traductor
`WingestCategoryCodeTranslator` sólo sería aceptable si el tipo **no** cruzara
la frontera de la aplicación, es decir, si la aplicación no nombrara el código.

### 4.3 Un VO en `catalog/domain/valueobjects/`

Descartada: el valor lo consume también `shared/`, y un VO de negocio
compartido entre módulos que viva en un módulo de negocio crea una dependencia
invertida (ADR-005 §6, ADR-030 §2.2). `shared/domain/valueobjects/category/` es
el sitio canónico.

### 4.4 Un `AttributeConverter` JPA para `ProductEntity.codfam`

Descartada por simplicidad y por alcance: la entidad puede seguir siendo un
artefacto de persistencia con un `String`, y el `char(5)` real se rellena con
espacios por el propio SQL Server. Introducir un convertidor añadiría una
dependencia de `domain` en `infrastructure` que no aporta nada al contrato.

---

## 5. Verificación

```
./mvnw -pl shared,catalog -am test
  shared  : Tests run: …, Failures: 0, Errors: 0, Skipped: 0
  catalog : Tests run: 155, Failures: 0, Errors: 0, Skipped: 0
  BUILD SUCCESS

./mvnw -pl shared,catalog -am verify
  (ITs contra SQL Server real: el CODFAM escrito en `articulo` es el código resuelto)
  BUILD SUCCESS
```

Comprobación residual:

```
grep -rn "String codfam\|CategoryProjection(String code" shared catalog
→ sin resultados
```

---

## 6. Referencias

- [ADR-001 — Patrón de comunicación y persistencia](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.2 — el bridge es stateless: una fila legada no puede corregirse.
- [ADR-005 — Convención de adaptadores cross-ERP](./ADR-005-cross-erp-lookup-adapter-convention.md) §6 — criterio de ≥ 2 módulos de negocio.
- [ADR-007 — Two-path construction](./ADR-007-two-path-vo-construction.md) §3.1 (los dos caminos), §3.2 (la normalización es del mapper), §3.7 (relajación en el camino de lectura).
- [ADR-023 — Proyecciones de datos de referencia en la capa de aplicación](./ADR-023-reference-data-projections-in-application-layer.md) — la proyección sigue en `application/projection/`.
- [ADR-024 — The Codebase Is Written in English](./ADR-024-english-only-codebase-language-convention.md) §3 — el español sólo en los mensajes de usuario y en los nombres físicos de Wingest.
- [ADR-030 — Unificación del código Intrastat](./ADR-030-unificacion-codigo-intrastat-catalog-sales.md) §2.2 — precedente: un código de negocio compartido es un VO en `shared/domain/valueobjects/`.
- [`odd/tasks/task-20-read-path-bypass-and-category-code.md`](../../../odd/tasks/task-20-read-path-bypass-and-category-code.md) — documento de feature de este cambio (T-18).
