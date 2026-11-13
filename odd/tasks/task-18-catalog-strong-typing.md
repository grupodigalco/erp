---
id: task-18-catalog-strong-typing
module: catalog
title: "TASK-18: tipado fuerte en catalog y disciplina de construcción por bypass en el camino de lectura"
status: closed
updated: 2026-11-09
rf: RF-6
---

# Tracking: TASK-18 — tipado fuerte en `catalog` y bypass en el camino de lectura

> **Scope:** `catalog/.../domain/entities/Product.java`, `catalog/.../application/mapper/`,
> `catalog/.../infrastructure/erp/wingest/mapper/` y los tests del módulo `catalog`.
> **Reference:** auditoría SOLID & DRY (TASK-18), ADR-007 §3.1/§3.2/§3.3/§3.7, ADR-024,
> la skill `vo-construction` (fila 3 de la tabla de scoring: un agregado construido desde un
> mapper JPA debe usar `new`, no `create`), la skill `tdd-strict` y ADR-030.
> **Out of scope:** `shared/` (los VOs compartidos no se tocan), `sales/` y `purchase/`
> (consumidores de la API pública de `catalog`, sin cambios de contrato).

## Objective

Que el agregado `Product` exponga **tipado fuerte** en todos sus atributos de negocio (o una
exención explícita y vigilada por un test) y que cada camino de construcción use la vía que le
corresponde: **bypass** en la rehidratación desde Wingest (datos ya persistidos, que no pueden
mutar para cumplir una invariante nueva) y **fábrica validada** en la entrada del payload de
Datom.

## Problem

### 1. El camino de lectura re-valida datos ya persistidos

`ProductEntityMapper.toDomain(entity, source)` es la rehidratación del agregado desde la fila
guardada en `articulo` (la fila *recargada* tras el UPSERT y la fila que devuelve el IT). Hoy
construye cada value object con su **fábrica validada**:

```java
// catalog/.../infrastructure/erp/wingest/mapper/ProductEntityMapper.java
return Product.create(
        ProductSku.create(entity.getCodart().trim()),
        ProductName.create(entity.getDes()),
        entity.getComentar(),
        WarrantyDays.create(entity.getDiasgar().intValue()),
        ...);
```

Eso contradice ADR-007 §3.1 y §3.7 y la fila 3 de la tabla de scoring de la skill
`vo-construction` ("Aggregate built via `X.create(...)` from a JPA mapper → the mapper must
instantiate with `new`"). Consecuencia práctica: una fila **legada** que no cumple hoy la
invariante vigente —un `DES` en blanco, un `DIASGAR` fuera del rango actual— hace que **la
lectura entera falle** con una excepción de dominio, cuando la fila era legal cuando se
escribió. El bridge es *stateless* (ADR-001): esa fila no puede corregirse.

### 2. El camino de escritura usa el bypass donde le toca la fábrica validada

`ProductApplicationMapper.intrastatCode(raw)` construye el valor por defecto con el
**constructor canónico**:

```java
// catalog/.../application/mapper/ProductApplicationMapper.java
return new IntrastatCode(IntrastatCode.NO_CUSTOMS);
```

ADR-007 §3.3 es explícito: el mapper **DTO → Dominio** construye los VOs con la **fábrica
validada**; el bypass pertenece al mapper **Entidad → Dominio**. Y el valor por defecto `"1"`
es una partida arancelaria aceptada (`IntrastatCode.create("1")` la devuelve), así que la vía
correcta es `IntrastatCode.create(IntrastatCode.NO_CUSTOMS)`.

### 3. El tipado fuerte de `Product` no está cerrado por ninguna prueba

`Product` envuelve 7 de sus 9 atributos de negocio en valores tipados (`ProductSku`,
`ProductName`, `WarrantyDays`, `Category`, `ProductType`, `IntrastatCode`, `ProductVatType`). Los
únicos `String` crudos son `description` y `notes` — texto libre persistido en `COMENTAR` /
`COMENTAR2` (`varchar(MAX)`) **sin ninguna invariante de negocio**. Envolverlos en un VO sería
exactamente la "fábrica decorativa" que ADR-007 §1 prohíbe: un VO cuya fábrica no valida nada.
La decisión correcta es **mantenerlos como `String`**, pero **vigilada**: hoy nada impide que
alguien reintroduzca un atributo de negocio como `String` crudo.

## Design decisions

1. **El camino de lectura construye por bypass.** `ProductEntityMapper.toDomain(...)` usa
   `new Product(...)`, `new ProductSku(...)`, `new ProductName(...)` y `new WarrantyDays(...)`.
   Los constructores canónicos de esos cuatro tipos son públicos y su cuerpo está vacío
   (verificado), así que el bypass existe y no hay que inventar una tercera vía.

2. **El recorte de `CODART` se queda en el mapper.** `CODART` es la `@Id` de una columna
   `char(N)` y Hibernate prohíbe un `AttributeConverter` sobre el `@Id`; por eso el `trim` de
   `entity.getCodart()` se queda aquí (ADR-007 §3.2: el trimming de columnas de ancho fijo es
   asunto del mapper).

3. **`DES` no se recorta en el mapper.** La columna `DES` **sí** lleva el
   `TrimmedStringConverter` en `ProductEntity`, así que el valor llega recortado desde la
   lectura JPA. (La ruta de escritura tampoco lo necesita: `toEntity` escribe
   `product.name().value()`, y `ProductName.create(...)` ya recorta.)

4. **Las degradaciones lenientes no se tocan.** `intrastatCodeOf(...)` (`IntrastatCode.find`)
   y `vatTypeOf(...)` (`ProductVatTypeColumnTranslator.toDomain`) siguen siendo las que son:
   una fila con una partida arancelaria o un tipo de IVA malformado degrada al valor que
   envió Datom en lugar de romper la lectura (ADR-007 §3.7).

5. **Los atributos sin columna siguen viniendo del agregado origen.** `articulo` no tiene
   columna para `category`, `type` ni `serialTracked` (la categoría se persiste derivada como
   `CODFAM` y `SER`/`MATPRIM` no discriminan los cuatro tipos físicos), así que esos tres
   siguen saliendo de `source`.

6. **El camino de escritura valida.** `ProductApplicationMapper.intrastatCode(raw)` usa
   `IntrastatCode.create(IntrastatCode.NO_CUSTOMS)` para el valor por defecto y
   `IntrastatCode.create(raw)` para cualquier otro valor. **Una partida arancelaria malformada
   sigue siendo rechazada** con `InvalidIntrastatCodeException` (→ 422): la vía validada no se
   relaja en ningún punto.

7. **`description` y `notes` siguen siendo `String`, y queda escrito por qué.** Un VO sobre
   texto libre de `varchar(MAX)` sin invariante sería decorativo (ADR-007 §1). La exención
   queda **fijada por un test**, no por un comentario.

8. **El guard test refleja sobre los componentes del agregado.** `Product` es una `final class`
   con campos `private final`, no un `record`: la reflexión se hace sobre sus campos
   declarados (equivalente a los *record components* de un `record`). El test comprueba que
   (a) ningún componente fuera de `description`/`notes` es un `String` crudo, (b) `description`
   y `notes` son **los únicos** `String` (afirmación cerrada: un `String` nuevo la rompe), y
   (c) cada componente que es un value object expone un **constructor canónico público** —
   la propiedad de la que depende la Parte A.

## Scope (autorizado)

**Se modifican:**
- `catalog/.../infrastructure/erp/wingest/mapper/ProductEntityMapper.java` (bypass en la lectura).
- `catalog/.../application/mapper/ProductApplicationMapper.java` (fábrica validada en la escritura).
- `catalog/src/test/java/com/digalco/erp/catalog/infrastructure/erp/wingest/mapper/ProductEntityMapperTest.java`.
- `catalog/src/test/java/com/digalco/erp/catalog/application/mapper/ProductApplicationMapperTest.java`.
- `catalog/src/test/java/com/digalco/erp/catalog/domain/entities/ProductStrongTypingTest.java` (nuevo).
- `catalog/src/test/java/com/digalco/erp/catalog/architecture/ConstructionPathGuardTest.java` (nuevo).
- `odd/README.md` (fila del índice).

**No se modifican:** `shared/` (los VOs compartidos ya exponen el bypass), `sales/` y
`purchase/` (consumidores de la API pública de `catalog`; el contrato HTTP no cambia).

## Checklist

- [x] T-01 Test RED: la lectura ya no re-valida una fila legada (`DES` en blanco)
- [x] T-02 Test RED: la lectura recorta el `CODART` rellenado con espacios
- [x] T-03 Test RED: la escritura sigue rechazando una partida arancelaria malformada
- [x] T-04 Test RED: el valor por defecto de la partida arancelaria es una partida aceptada
- [x] T-05 Test RED: `Product` no expone ningún atributo de negocio como `String` crudo
- [x] T-06 `ProductEntityMapper.toDomain` construye por bypass (`new`)
- [x] T-07 `ProductApplicationMapper.intrastatCode` construye por fábrica validada
- [x] T-08 Guard test de tipado fuerte en verde
- [x] T-08b Guard test de la vía de construcción (bypass en la lectura, fábrica validada en la escritura)
- [x] T-09 `./mvnw -pl catalog test` en verde
- [x] T-10 `./mvnw -pl sales test` en verde (el test-jar de `catalog` lo consume)
- [x] T-11 Feature document en `status: closed` + índice `odd/README.md` actualizado

## Acceptance criteria

1. `grep -n "create(" catalog/src/main/java/com/digalco/erp/catalog/infrastructure/erp/wingest/mapper/ProductEntityMapper.java`
   → sin resultados: el camino de lectura no llama a ninguna fábrica validada.
2. `grep -n "new IntrastatCode" catalog/src/main/java/com/digalco/erp/catalog/application/mapper/ProductApplicationMapper.java`
   → sin resultados: el camino de escritura no usa el bypass.
3. Un `ProductEntity` con `DES` en blanco se rehidrata sin excepción y devuelve un `Product`.
4. Un `CODART` rellenado con espacios se rehidrata como un `ProductSku` recortado.
5. Un `intrastatCode` malformado en el DTO sigue lanzando `InvalidIntrastatCodeException` (422).
6. `ProductStrongTypingTest` verde: los únicos `String` del agregado son `description` y `notes`,
   y todo value object componente expone constructor canónico público.
7. `./mvnw -pl catalog test` y `./mvnw -pl sales test` en verde, 0 fallos y 0 errores.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl catalog test
./mvnw -pl sales test
```

## Progress

- [x] T-01 … T-11 (todo verde)

## Evidencia

### Ciclo RED (con la implementación anterior revertida a mano)

```
$ ./mvnw -pl catalog test
[ERROR]   ConstructionPathGuardTest.the_dto_to_domain_mapper_never_bypasses_a_value_object:39
[ERROR]   ConstructionPathGuardTest.the_entity_to_domain_mapper_never_calls_a_validated_factory:30
[ERROR]   ProductEntityMapperTest.toDomainLoadsALegacyRowWithABlankName:217 » InvalidName Invalid productName: must be non-blank
[ERROR]   ProductEntityMapperTest.toDomainLoadsALegacyRowWithAWarrantyOutsideTheCurrentRange:229 » InvalidWarrantyDays Invalid warranty days '-5': must be greater than or equal to -1
[ERROR] Tests run: 154, Failures: 2, Errors: 2, Skipped: 0
```

Los cuatro fallos son los que la tarea describe: la lectura re-valida la fila legada, y los dos
caminos de construcción están cruzados.

### Ciclo GREEN

```
$ ./mvnw -pl catalog test
[INFO] Tests run: 154, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS

$ ./mvnw -pl catalog install -DskipTests     # el JAR de catalog en ~/.m2 estaba desfasado (§6.3)
$ ./mvnw -pl sales test
[INFO] Tests run: 803, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

### Capa IT (SQL Server real vía Testcontainers)

```
$ ./mvnw -pl catalog verify
[INFO] Tests run: 154, Failures: 0, Errors: 0, Skipped: 0   (unit + slice)
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0     (WingestCatalogGatewayIT)
[INFO] BUILD SUCCESS
```

### Criterios de aceptación (comprobados sobre el árbol de trabajo)

```
$ grep -n "create(" catalog/src/main/java/com/digalco/erp/catalog/infrastructure/erp/wingest/mapper/ProductEntityMapper.java
(sin resultados)

$ grep -n "new IntrastatCode" catalog/src/main/java/com/digalco/erp/catalog/application/mapper/ProductApplicationMapper.java
(sin resultados)
```

### Delta de contrato

Una fila legada de `articulo` cuyo `DES` está en blanco (o cuyo `DIASGAR` queda fuera del rango
vigente) **antes no cargaba** —la lectura entera fallaba con `InvalidNameException` /
`InvalidWarrantyDaysException`— y **ahora carga**. Es el cambio de comportamiento previsto. El
contrato HTTP de `POST /api/products/sync` **no cambia**: el payload de Datom sigue validado
con las fábricas validadas y una partida arancelaria malformada sigue siendo un 422.

## Next step

1. **Tipar el código de categoría (`CODFAM`).** La categoría viaja hoy como `String` crudo desde
   la columna `CODFAM` de `articulo`, resuelta por el `CategoryCodeResolver` de `shared/`.
   Tiparla es **candidato de seguimiento**, no parte de esta tarea: exige decidir antes dónde
   vive el VO (¿`shared/` por consumo multiple?) y qué invariante tiene el código físico.
2. Revisar si `purchase/` tiene la misma desviación en su camino de lectura
   (`PurchaseNoteEntityMapper`): no se ha tocado en esta tarea.

Sin commit: el trabajo queda en el working tree a la espera de la revisión y de la autorización
explícita del usuario para `git commit` (AGENTS.md §9).
