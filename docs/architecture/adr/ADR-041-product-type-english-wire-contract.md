# ADR-041: El contrato de wire del tipo de producto es íntegramente en inglés

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-06 |
| **Alcance** | `catalog/`: el value object `ProductType` (`catalog/domain/valueobjects/ProductType.java`), el mapper de aplicación `ProductApplicationMapper` (`catalog/application/mapper/`), el DTO `ProductDto` (`catalog/application/dto/`) y sus tests. `shared/`, `customer/`, `provider/`, `sales/`, `purchasing/`, `app/` y `test-support/`: sin cambios de producción. |
| **Modifica** | **Enmienda** [ADR-024](./ADR-024-english-only-codebase-language-convention.md) **§2.3** (separar el wire value del identificador Java) y **§3.2** (`catalog/ProductType`), y **corrige** la fila *"Wire value de Datom"* de su **§2.1** (la frontera entre "prosa" y "restricción") y su **§6** (verificación). El resto de ADR-024 (excepciones de idioma, nombres físicos de columnas Wingest, mensajes user-facing, jerarquías de error renombradas, limpieza de tests) **sigue vigente**. No modifica ADR-001 a ADR-040. |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture) y §7 (testing); [ADR-007](./ADR-007-two-path-vo-construction.md) (dos caminos de construcción de VOs); [ADR-024](./ADR-024-english-only-codebase-language-convention.md) §2 (el código se escribe en inglés); [ADR-028](./ADR-028-unificacion-mapeo-formas-pago-wingest.md) (precedente contrario: la traducción del wire value vive en el adaptador, no en el dominio); [ADR-030](./ADR-030-unificacion-codigo-intrastat-catalog-sales.md) (un atributo de negocio, un value object, un solo JSON field); |
| **Tracking** | [`odd/tasks/product-type-english-contract.md`](../../../odd/tasks/product-type-english-contract.md) |

---

## 1. Contexto

### 1.1 El estado que ADR-024 dejó a propósito

ADR-024 §2.3 introdujo el patrón "el enum separa el código del nombre":

```java
public enum ProductType {
    CATALOG("CATALOGO"),        // identificador inglés, código de wire en español
    SHOWCASE("ESCAPARATE"),
    ...
    RESIDUE("RESIDUO"),
    SERVICE("SERVICIO"),
    EXTENSION("AMPLIACION"),
    WARRANTY("GARANTIA");
}
```

El motivo estaba declarado en ADR-024 §1.3: *"El contrato REST con Datom. Datom manda y
recibe `"CATALOGO"` como valor de `type`. Ese valor no cambia: es un wire value, no un
identificador Java."* Y en §5.3 se descartaba explícitamente la alternativa de un enum por
valor de wire, porque el patrón `code()` *"conserva el dato completo con una sola
constante"*.

Es decir: **el español del wire value no era una preferencia estética, era una
restricción externa** que el puente tenía que absorber para poder renombrar sus
identificadores a inglés sin romper a Datom.

### 1.2 La restricción ha caducado

Hoy el owner ha confirmado que **Datom no tiene ninguna implementación desplegada, no
envía datos reales y no existe ningún contrato previo que pueda romperse**: todo el
tráfico contra el bridge se está probando con Postman. La razón de §1.3 ya no existe.

Las consecuencias de ese hecho son tres:

1. **No hay consumidor que migre el cambio.** Unificar el token ahora no rompe nada;
   hacerlo más adelante, con Datom en desarrollo, sí.
2. **No hay round-trip físico que preservar.** El tipo de producto **no se persiste** en
   Wingest: `ProductTypeFlagsTranslator` (`catalog/infrastructure/erp/wingest/mapper/`)
   sólo deriva los flags `SER`/`MATPRIM`, y el `ProductType` no es recuperable del ERP
   (ADR-024 §5.3 lo dice: *"la columna `articulo` no guarda el tipo de producto"*). Lo
   único que existe es el contrato HTTP.
3. **El coste de mantenerlo es perpetuo.** Un token en español dentro de un enum cuyo
   resto está en inglés, más una tabla de traducción que el dominio tiene que
   mantener y que un guard test tendría que excepcionar (ADR-024 §7).

### 1.3 Lo que NO se toca

- **`ProductVatType` (`shared/`)**: su `code` (`N`, `R`, `S`, `L`, `T`) **no** es un wire
  value de Datom, es el valor físico de la columna Wingest `TIPIVACL2`. Sigue siendo un
  `code` y sigue entrando por la columna.
- **Los mensajes de error user-facing**: siguen en español (ADR-024 §2, excepción 1).
- **La taxonomía de Wingest**: `SER`/`MATPRIM`, `TIPIVAART`, `CODFAM` — sin cambios.
- **ADR-024 y los documentos históricos de `odd/tasks/`**: son registros de lo que
  ocurrió, no estado actual. Este ADR los enmenda, no los reescribe.

## 2. Decisión

**El contrato de wire del tipo de producto es íntegramente en inglés, y el token de
wire es el nombre de la constante.** `ProductType` deja de separar código de nombre:
no hay campo `code`, no hay tabla de traducción y no hay nada que traducir.

```java
public enum ProductType {
    CATALOG,
    SHOWCASE,
    KIT,
    PACK,
    PAVA,
    PROST,
    RESIDUE,
    SERVICE,
    EXTENSION,
    WARRANTY;
}
```

El token de wire de cada tipo es, por tanto, `CATALOG`, `SHOWCASE`, `KIT`, `PACK`,
`PAVA`, `PROST`, `RESIDUE`, `SERVICE`, `EXTENSION` y `WARRANTY`.

### 2.1 Entrada y salida

- **Entrada**: `ProductType.parse(raw)` resuelve contra el **nombre de la constante**,
  case-insensitive (`CATALOG`, `catalog` y `Catalog` resuelven lo mismo). Un valor
  desconocido lanza `InvalidProductTypeException` → **422**.
- **Salida**: `ProductApplicationMapper.toDto(...)` emite `product.type().name()`, es
  decir, el token en inglés canónico (mayúsculas).
- **Los tokens legacy en español dejan de ser válidos**: `parse("CATALOGO")` lanza
  `InvalidProductTypeException` → **422** con el mensaje *"Invalid product type
  'CATALOGO': unknown product type"*.

### 2.2 El `code()` desaparece

El accessor `code()` se elimina del API público de `ProductType`: con el token de wire
igual al identificador Java, un campo `code` sería una segunda fuente de verdad con el
mismo valor, y una futura edición de una de las dos desincronizaría el contrato sin
que nada lo detectara (DRY). El único punto de emisión es `name()`.

El lookup pasa de `findByCode(String)` a `findByValue(String)`: el nombre ya no es "el
nombre" frente a "el código", es el valor y el nombre a la vez. Se conserva la
tolerancia de mayúsculas/minúsculas que ADR-024 §2.3 justificaba para Datom.

### 2.3 La frontera se mantiene donde sí hay frontera

Este ADR **no** cambia dónde vive el conocimiento del formato externo. El tipo sigue
siendo un value object de dominio con su invariante (`parse` rechaza lo que no es un
tipo válido) y el DTO sigue llevando un `String` (ADR-024 §2.3 y el precedente de
`ProductVatType`). Lo que cambia es el **idioma** del token, no su ubicación.

La alternativa "mover la traducción al adaptador de entrada" (el patrón de ADR-028 para
los métodos de pago) **queda descartada aquí**: sin traducción que hacer, un traductor
en el borde sería un indirección vacía.

## 3. Consecuencias

### 3.1 Positivas

- **Un solo idioma en el contrato y en el dominio.** El enum se lee como el contrato
  que Datom va a consumir.
- **Una sola fuente de verdad.** El token de wire es el identificador Java; no puede
  desincronizarse.
- **El error es explícito y temprano.** Datom recibe un 422 con el token recibido en el
  mensaje, no un valor silenciosamente mal interpretado.
- **El contrato queda fijado antes de que Datom empiece a desarrollar**, que es
  exactamente la ventana en la que un cambio de contrato es gratis.

### 3.2 Negativas

- **Los payloads Postman y los documentos de integración que usen `"CATALOGO"` dejan de
  funcionar** (422). Es el coste esperado de un contrato sin consumidor.
- **La convención de ADR-024 §2.3 queda con un único caso de uso en el repo**
  (`ProductVatType`), y ese caso es el del *valor físico de columna*, no el del *wire
  value*. La separación código/nombre **se mantiene como patrón sólo para valores
  físicos de Wingest**, no para wire values: un wire value en inglés no necesita
  traducción, y uno en español que no se puede cambiar ya no existe.

### 3.3 Neutras

- La persistencia en Wingest no cambia: sólo `SER`/`MATPRIM` se derivan del tipo.
- La forma de los errores 4xx/5xx no cambia.
- `shared/`, `customer/`, `provider/`, `sales/`, `purchasing/` y `app/` no cambian.

## 4. Alternativas descartadas

### 4.1 Mantener el español (la decisión de ADR-024 §2.3)

**Descartada** por la caducidad de su premisa (§1.2). Mantenerla costaría un token
ajeno al resto del código y una tabla de traducción permanente a cambio de
proteger a un consumidor que no existe.

### 4.2 Aceptar ambos idiomas (español + inglés)

**Descartada.** Aceptar los dos tokens duplica el dominio del contrato: cada tipo
tendría dos formas válidas y la respuesta tendría que elegir una. Sin un canal de
negociación no hay forma de saber cuál espera el cliente: uno que mande `"CATALOGO"` y
espere `"CATALOG"` en la respuesta se interpretaría en silencio de forma incorrecta. Con
un contrato aún sin definir, la alternativa correcta es **un único vocabulario**, no
dos.

### 4.3 Aceptar ambos sólo durante una ventana de transición

**Descartada por falta de necesidad.** Una ventana de dual-lectura tiene sentido cuando
hay un cliente en producción que migrar. Aquí no hay cliente: la ventana sería un
estado transitorio que nadie atraviesa, y cada día que dure es un día más de contrato
ambiguo.

### 4.4 Mover el `code` al adaptador de entrada (patrón ADR-028)

**Descartada** por §2.3: sin traducción que hacer, el traductor sería una indirección
vacía. El patrón de ADR-028 sigue siendo el correcto cuando hay un valor de wire
**distinto** del identificador del dominio — que es el caso de `ProductVatType`, no el
de `ProductType`.

## 5. Verificación

- [x] `ProductTypeTest` — 9 tests: los diez tokens ingleses por `name()`, `parse`
      resuelve por nombre (`CATALOG`, `showcase`), `null`/blank/desconocido lanzan
      `InvalidProductTypeException`, el token legacy `"CATALOGO"` es rechazado, y
      round-trip de los diez constantes.
- [x] `ProductApplicationMapperTest` — el DTO emite `"CATALOG"`.
- [x] `ProductControllerSyncTest` / `ProductSyncFlowTest` — `"type": "CATALOG"` entra y
      sale; `"CATALOGO"` sale con 422.
- [x] `./mvnw clean test` — reactor completo en verde.
- [x] `grep -rn 'CATALOGO\|ESCAPARATE\|AMPLIACION\|RESIDUO\|SERVICIO\|GARANTIA'`
      sobre `catalog/src` — sin hits salvo el test que **verifica** que `"CATALOGO"` es
      inválido.

## 6. Seguimiento

- El guard test de convención de idioma que ADR-024 §7 dejó pendiente **no necesita**
  excepcionar los wire values de `catalog/`: el único token español que queda en el
  código es un literal de test que comprueba su propio rechazo.
