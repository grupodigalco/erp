# ADR-030: Unificación del código Intrastat / partida arancelaria entre catálogo y ventas

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-02 |
| **Alcance** | `shared/domain/valueobjects/fiscal/` — nuevo `IntrastatCode` e `InvalidIntrastatCodeException` (propietario único del invariante). Consumidores: `catalog/` (agregado `Product`, `ProductApplicationMapper`, `ProductEntityMapper`) y `sales/` (agregado `SalesNoteLine`, `SalesNoteLineDto`, `SalesNoteDtoMapper`, `SalesNoteLineItemMapper`). |
| **Modifica** | No modifica ADR-001 a ADR-029, ni el esquema de Wingest, ni las columnas físicas. **Extiende** ADR-007 §3.1 (tercer camino de construcción leniente) y aplica ADR-005 §6 y ADR-024 §3. |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.2 (bridge stateless); [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) §6 (criterio de ≥ 2 módulos); [ADR-007](./ADR-007-two-path-vo-construction.md) (construcción en dos caminos, §3.1/§3.2/§3.7); [ADR-024](./ADR-024-english-only-codebase-language-convention.md) (idioma del código). |
| **Tracking** | [`odd/tasks/intrastat-code-unification.md`](../../../odd/tasks/intrastat-code-unification.md) |

---

## 1. Contexto

### 1.1 Un atributo de negocio, dos módulos

La **partida arancelaria** — Datom la llama *código Intrastat* — es **un único
atributo de negocio** que viaja en dos sitios: el producto (`catalog`) y la
línea del albarán de venta (`sales`). El operador resuelve el `'2'` (*A
revisar*) de un producto genérico a la partida real de 8 dígitos antes de
facturar, de modo que la línea acaba llevando la misma partida que lleva el
producto. No son dos atributos: es el mismo, observado desde dos módulos.

### 1.2 Dos clases, dos invariantes, un desacuerdo

El atributo estaba modelado dos veces, con clases disjuntas e invariantes
incompatibles:

| Módulo | Clase | Invariante | Camino leniente | Accesor |
|---|---|---|---|---|
| `catalog` | `catalog.domain.valueobjects.IntrastatCode` | `'1'` / `'2'` / exactamente 8 dígitos; `null`/blanco → `'1'` | ❌ ninguno | `value()` |
| `sales` | `sales.note.domain.valueobjects.TariffCode` | alfanumérico ≤ 12, saneado; `null` → excepción | ✅ `find(...)` → `Optional` | `code()` |

Las dos clases **ya discrepaban sobre la misma entrada**: `catalog` aceptaba
`null` (y lo convertía en `'1'`) mientras `sales` lo rechazaba con un 422;
`catalog` aceptaba sólo 8 dígitos mientras `sales` aceptaba `"847130"` (6
dígitos) y `"8412A"`. Un mismo valor significaba dos cosas distintas según el
módulo que lo recibía.

### 1.3 El defecto latente de `catalog` en el camino de lectura

`ProductEntityMapper` construía el value object con la **fábrica estricta**
sobre una columna declarada `length = 13` (`articulo.EANCONTEN`). Una fila
legacy, o una fila rellenada con espacios por un `char(13)`, lanzaba
`InvalidIntrastatCodeException` en el camino de lectura y se surfaba como un
**500**. `sales` ya había resuelto el mismo problema con su camino leniente
(`SalesNoteLineItemMapper`).

### 1.4 El nombre estaba en disputa

`IntrastatCode` frente a `TariffCode`: la decisión no era una moneda al aire
(§2.1).

---

## 2. Decisión

### 2.1 El nombre es `IntrastatCode`

Cuatro argumentos, cada uno con su evidencia:

1. **El contrato de Datom ya dice `intrastatCode`.** `ProductDto.intrastatCode`
   es el nombre del campo en el contrato de producto; mantenerlo evita
   traducir el mismo concepto dos veces en la frontera.
2. **Los centinelas son semántica de estadísticas Intrastat, no de una
   partida genérica.** `'1'` (*Sin aduana*) y `'2'` (*A revisar / No
   aplicable*) describen el papel del código en la declaración Intrastat, no
   el arancel de una partida.
3. **"Tariff" ya está ocupado en este repo con OTRO significado.** `TARCLI`
   es el **porcentaje de la tarifa de cliente** (`albfacca` /
   `SalesNoteEntityCommercialConditions`, clientes / `CustomerEntityOthersFields`,
   `DEFAULT_TARCLI = 6`). Un `TariffCode` al lado de `TARCLI` es una
   colisión esperando a ocurrir.
4. **La nomenclatura EUR.1 Intrastat ES la partida de 8 dígitos.** La
   nomenclatura de la UE aplicada a las estadísticas Intrastat es la de la
   CN/TARIC, y sus partidas se expresan en 8 dígitos: un atributo, un nombre.

El término de negocio *partida arancelaria* se conserva **sólo** en la
descripción Swagger en español dirigida a Datom (ADR-024 §3): hoy
`SalesNoteLineDto.intrastatCode` se documenta como *"Código Intrastat /
partida arancelaria (opcional)"*.

### 2.2 La ubicación es `shared/domain/valueobjects/fiscal/`

El valor lo consumen **dos módulos de negocio**, así que la regla lo coloca en
`shared/`: AGENTS.md §2, ADR-005 §6 (la capacidad se comparte cuando la
consumen ≥ 2 módulos de negocio) y la skill `vo-construction` §5 /
diagnóstico #6. Precedentes: `odd/tasks/promote-atomic-vos-to-shared.md`
promovió `Exercise` a `shared/.../fiscal/`, y
`odd/tasks/extract-shared-cross-module-vos.md` hizo lo mismo con `Address` /
`Contact` / `PaymentMethod`.

Por qué `fiscal/` y **no** `tax/`: el paquete `tax/` es el del IVA
(`ProductVatType`, `VatRegime`, `WithholdingRate`, `FinancialExpenseRate`); un
arancel aduanero no es un impuesto sobre el valor añadido. Por qué **no** un
paquete nuevo `customs/`: el paquete `fiscal/` ya existe y ya es el hogar de
los VOs fiscales transversales. La excepción vive junto al VO, en el mismo
paquete, siguiendo a `InvalidExerciseException`.

### 2.3 La construcción: los tres caminos de ADR-007

Este ADR **cierra un hueco de ADR-007 §3.1**, que dice *"there is no third
method"*. La lectura correcta de esa frase es *"no third **alias** factory"*
(`fromStorage` / `rehydrate` / `unsafe`), **no** una prohibición de un camino
leniente que devuelva `Optional`: `ProductVatType.findByCode`
(`shared/domain/valueobjects/tax/ProductVatType.java`) ya lleva ese mismo
comentario *"Lenient path (ADR-007)"* y ya establece la lectura.

| Camino | Firma | Comportamiento | Quién lo usa |
|---|---|---|---|
| **Fábrica validada** | `create(String)` | Valida el invariante; lanza `InvalidIntrastatCodeException` | Mapper DTO → Domain (`SalesNoteDtoMapper`, `ProductApplicationMapper`) |
| **Camino leniente** | `find(String)` → `Optional` | Nunca lanza; un valor inutilizable es **ausencia** | Mapper Entity → Domain (`ProductEntityMapper`, `SalesNoteLineItemMapper`) |
| **Constructor canónico de bypass** | `new IntrastatCode(value)` | Cuerpo vacío, sin validación ni normalización | Mapper Entity → Domain y la política de default del mapper |

**Por qué el camino leniente es legítimo.** El bridge es *stateless*
(ADR-001 §2.2): no tiene esquema propio y su único estado persistente es el
ERP externo, que es histórico. Las filas históricas no pueden mutarse para
satisfacer un invariante nuevo, y una lectura **jamás debe devolver un 500**
por datos que eran legales cuando se escribieron. Es exactamente el
razonamiento de ADR-007 §3.7.

### 2.4 El invariante: el conjunto aceptado

| Forma | Ejemplo | `catalog` antes | `sales` antes | Unificado |
|---|---|---|---|---|
| Centinela "sin aduana" | `"1"` | ✅ | ✅ | ✅ |
| Centinela "a revisar" | `"2"` | ✅ | ✅ | ✅ |
| Partida estándar de 8 dígitos | `"12345678"` | ✅ | ✅ | ✅ |
| Alfanumérico ≤ 12 con al menos un dígito | `"847130"`, `"8412A"` | ❌ | ✅ | ✅ (**ampliación** para `catalog`) |
| Alfanumérico sin ningún dígito | `"ABC"` | ❌ | ✅ | ❌ (**restricción** para `sales`) |
| No alfanumérico | `"84/12"` | ❌ | ❌ | ❌ |
| Más de 12 caracteres | 13+ | ❌ | ❌ | ❌ |
| `null` / blanco | `null` | → `'1'` | 422 | 422 (el default `'1'` se muda al mapper) |

El techo `MAX_LENGTH = 12` es **PROVISIONAL**: pendiente de contrastar con la
columna física real de Wingest (§4).

La **normalización** (trim, mayúsculas, y eliminación de espacios, puntos y
guiones) vive en la fábrica del VO y reproduce **exactamente** el antiguo
`TariffCode.sanitise`: `" 84.12-a "` → `"8412A"`, y un valor heredado de 6
dígitos como `"847130"` se escribe tal cual en `albfacli.COMENTAR`.

El conjunto aceptado es la **unión** de los dos conjuntos anteriores, y es
deliberado: estrecharlo a la regla de 8 dígitos es un **cambio de contrato
con Datom**, explícitamente diferido a la Fase 3 (§4). La unión sólo
amplía para `catalog` (dirección segura en un bridge stateless: nunca
rechaza un valor que Datom ya envía) y sólo restringe para `sales` en el
caso `"ABC"`, un código sin dígitos que **ningún** fixture, documento o test
del repo envía nunca.

Regla ASCII: las letras son `'A'..'Z'` y los dígitos `'0'..'9'` por
comprobación explícita de rango, **no** con `Character.isLetterOrDigit` /
`Character.isDigit`, que son sensibles a Unicode y aceptarían dígitos
arábico-indostanos como partida.

### 2.5 El default es política del mapper, no invariante del VO

El comportamiento `null`/blanco → `'1'` (*Sin aduana*) **sale** del value
object y entra en `ProductApplicationMapper`, conforme a ADR-007 §3.2: el
mapper posee la normalización y la política de mapeo; el VO posee el
invariante. El sentinel se construye con el constructor de bypass, y
**cualquier valor no blanco pasa por la fábrica estricta**: por eso una
partida malformada sigue produciendo un 422.

`find(...)` **no** se usó para decidir el default a propósito: tragar en
silencio una partida malformada convertiría un 422 en un 200.

### 2.6 El contrato JSON

`SalesNoteLineDto.tariffCode` → `SalesNoteLineDto.intrastatCode`, **sin alias
legacy** (decisión del propietario, 2026-11-02). El accessor de dominio
`SalesNoteLine.tariffCode()` → `intrastatCode()`, y el accessor del value
object `code()` → `value()`.

> **Aviso para el cliente de Datom.** Un cliente que siga enviando
> `tariffCode` verá el campo **ignorado**: Spring Boot no falla por
> propiedades desconocidas por defecto, y la línea llegará **sin partida**.
> El cliente de Datom debe actualizarse en el mismo despliegue.

### 2.7 El camino de lectura de `catalog`

`ProductEntityMapper` usa ahora

```java
IntrastatCode.find(entity.getEanconten()).orElse(source.intrastatCode())
```

en línea con el hermano `ProductVatType.findByCode(entity.getTipivaart())
.orElse(source.vatType())` del mismo mapper. Una `EANCONTEN` malformada o
legacy **degrada** a la partida que envió Datom en vez de tumbar la lectura
entera: el 500 latente de §1.3 desaparece.

---

## 3. Consecuencias

### 3.1 Positivas

- Un invariante, un nombre, un sitio donde cambiarlo.
- El 500 de `catalog` sobre filas legacy desaparece.
- Los dos módulos ya no pueden discrepar sobre la misma entrada.
- La regla de ≥ 2 consumidores se respeta **sin** una dependencia
  `sales → catalog`: la herencia línea←producto sigue siendo de Datom.

### 3.2 Costes

- El conjunto aceptado es **temporalmente más ancho** para `catalog` (un
  producto puede llevar `"847130"`) y **más estrecho** para `sales`
  (`"ABC"` es ahora un 422; ningún fixture, documento o test lo envía nunca).
- El tipo de excepción del camino 422 de `sales` pasa de
  `InvalidSalesNoteValueException` a `InvalidIntrastatCodeException`: el
  **texto** del mensaje 422 cambia, el **status** no (el controlador traduce
  cualquier `DomainException` a 422).
- `albfacli.COMENTAR` sigue siendo una columna de **texto libre** usada como
  hueco aduanero, así que un texto corto como `"PEDIDO 12"` se normaliza a
  una partida aceptable. Es un riesgo **preexistente** de esa columna, no
  introducido aquí.

### 3.3 Neutras

- Las columnas físicas no se tocan: `articulo.EANCONTEN` y
  `albfacli.COMENTAR`.
- Sin cambios de `pom.xml`: `catalog` y `sales` ya dependían de
  `erp-bridge-shared`.
- La herencia línea←producto no cambia: `sales` no depende de `catalog`.

---

## 4. Ítems abiertos — la Fase 3 diferida

- El repo **no contiene DDL** del ERP externo Wingest
  (`odd/tasks/sales-note-albfacli-entity.md:106`,
  `odd/tasks/sales-note-wingest-gateway.md:45`, ADR-029:141), así que el tipo
  y la longitud físicos de la columna **no se han podido verificar** desde el
  repositorio. Toda longitud citada en este ADR procede de una anotación
  JPA, es decir, de la *creencia* del bridge, no de la verdad del ERP.
- Para contrastarlo contra la base de datos viva: `INFORMATION_SCHEMA.COLUMNS`
  de `articulo` (`EANCONTEN` y cualquier columna `INTRAS%` / `CLASFISC` /
  `ARANCEL%`) y de `albfacli` (`COMENTAR` y cualquier columna aduanera).
- Dos preguntas abiertas:
  1. `articulo.EANCONTEN` está declarada `length = 13` y su nombre suena a
     "EAN de contenedor", pero una partida de 8 dígitos no llena 13
     caracteres: hay que averiguar si la columna guarda nativamente un EAN de
     contenedor de 13 dígitos (en cuyo caso el bridge está escribiendo en
     una columna de negocio ajena) o si es un `char(13)` con relleno usado
     como hueco aduanero.
  2. Si `albfacli` tiene una columna aduanera sin mapear: el mapa de 35
     columnas de `odd/tasks/sales-note-albfacli-entity.md` **no** es un DDL
     verificado.
- Cuando llegue esa evidencia: estrechar el conjunto aceptado a la forma
  real, retirar el techo provisional `MAX_LENGTH = 12` y cerrar la etiqueta
  *provisional* en los documentos de diseño de `sales`
  ([`sales-note-domain-design.md`](../../design/sales/sales-note-domain-design.md)).

---

## 5. Verificación

```
./mvnw -pl shared,catalog,sales test
  shared  : Tests run: 898, Failures: 0, Errors: 0, Skipped: 0
  catalog : Tests run: 134, Failures: 0, Errors: 0, Skipped: 0
  sales   : Tests run: 522, Failures: 0, Errors: 0, Skipped: 0
  BUILD SUCCESS
```

Comprobación residual:

```
grep -rn "TariffCode\|tariffCode" catalog sales shared app docs --include=*.java --include=*.md --include=*.svg
→ sin salida
```

---

## 6. Referencias

- [ADR-001 — Patrón de comunicación y persistencia](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.2 — el bridge es stateless.
- [ADR-005 — Convención de adaptadores cross-ERP](./ADR-005-cross-erp-lookup-adapter-convention.md) §6 — criterio de ≥ 2 módulos de negocio.
- [ADR-007 — Two-path construction](./ADR-007-two-path-vo-construction.md) §3.1 (los dos caminos), §3.2 (la normalización es del mapper), §3.7 (relajación en el camino de lectura).
- [ADR-024 — The Codebase Is Written in English](./ADR-024-english-only-codebase-language-convention.md) §3 — el español sólo en los mensajes de usuario y en los nombres físicos de Wingest.
- [SPEC.md](../../requirements/SPEC.md) — requisitos numerados que gobiernan los casos de uso.
- [`odd/tasks/intrastat-code-unification.md`](../../../odd/tasks/intrastat-code-unification.md) — documento de feature de este cambio.
