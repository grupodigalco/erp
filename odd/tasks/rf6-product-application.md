---
id: rf6-product-application
module: catalog
title: "Capa de aplicación de RF-6: DTO, mapper, puerto y caso de uso de sincronización de productos"
status: closed
updated: 2026-10-26
rf: RF-6
---

# Feature: rf6-product-application

## Objective

Implementar la **capa de aplicación** del módulo `catalog/` para RF-6 (sincronización de
productos): el DTO de entrada, el mapper DTO → Dominio, el puerto `ErpCatalogGateway` con su
método de sincronización y el caso de uso `SyncProductUseCase`, con sus tests unitarios en
verde.

**Fuera de alcance:** `infrastructure/` (entidades JPA, adaptador Wingest, repositorios),
`app/`, controllers, contrato Swagger de endpoint y persistencia. La capa de aplicación se
entrega sin adaptador: el puerto queda declarado, sin implementación.

## Problem

`catalog/` tiene el dominio completo (`Product` + 6 value objects + 6 excepciones, cerrado en
`rf6-product-domain`) pero **cero capa de aplicación**: `application/dto/`, `application/mapper/`
y `application/usecase/` están vacíos, y el único fichero de producción es el puerto
placeholder `ErpCatalogGateway` (interfaz vacía).

RF-6 necesita un camino de sincronización (crear o actualizar el producto en el ERP Externo,
SPEC RF-6 §"Acceptance Criteria" 1–4) y ese camino no puede empezar en `infrastructure/`: el
bridge es Clean Architecture y `customer/` y `provider/` ya tienen el mismo esqueleto de
aplicación (`dto` + `mapper` + `ports` + `usecase`) con un caso de uso que orquesta y un
puerta que persiste.

El riesgo de este trabajo no es escribir el código: es **no parecerse** a `customer/` y
`provider/`. Si `catalog/application/` usa otros nombres, otros tipos de error o otro contrato
de `Result`, cada consumidor futuro (controller, adaptador, IT) tendrá que recordar tres
convenciones distintas en lugar de una.

## Scope

### In

- `catalog/application/dto/ProductDto.java` — record inmutable con los 10 campos del
  contrato de producto.
- `catalog/application/mapper/ProductApplicationMapper.java` — DTO → `Product` invocando las
  factorías validadas de los value objects, y `Product` → DTO.
- `catalog/application/ports/TechnicalError.java` — sealed interface con
  `PersistenceFailure(String message)`.
- `catalog/application/ports/ErpCatalogGateway.java` — `syncProduct(Product)` →
  `Result<Product, TechnicalError>`.
- `catalog/application/usecase/ErrorSincronizacion.java` — sealed interface con `NotFound`,
  `ValidationError`, `TechnicalError`.
- `catalog/application/usecase/SyncProductUseCase.java` + `SyncProductUseCaseImpl.java`.
- Tests unitarios JUnit 5 + Mockito + AssertJ del mapper y del caso de uso.

### Out

- `infrastructure/`: entidad JPA, `WingestCatalogGateway`, repositorio, configuración.
- Controllers, `@Tag`/`@Operation`, `app/` y el `ResultMapper` de HTTP.
- `@NotNull`/`@Valid` de bean validation en el DTO (la invariante la posee el VO).
- RF-6b (validación de borrado) y RF-6c (borrado): son otro puerto y otro caso de uso.
- Pre-flight de longitudes contra columnas Wingest (`varchar`): no hay entidad ni columnas
  todavía; es trabajo de la capa de infraestructura.

## Constraints

- **Java 25** (`JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`).
- **Sin Spring ni JPA en `application/`**: ni `org.springframework.*`, ni
  `jakarta.persistence.*`. Las anotaciones de OpenAPI (`@Schema`) sí están permitidas —
  son parte del contrato HTTP público, no una dependencia de framework (AGENTS.md §3).
- **Sin Lombok.** Records para DTOs; `record` sellado para jerarquías de error.
- **Inyección por constructor**, sin `@Autowired` en campos.
- **Errores esperados con `Result<T, E>`**; excepciones sólo para lo inesperado.
- **El VO posee su invariante**: el DTO y el caso de uso no validan (AGENTS.md §10).
- **Sin `.trim()` en el mapper DTO → Dominio** (ADR-007 §3.2: el mapper pasa lo que Datom
  envió; el VO normaliza defensivamente donde corresponde).
- **Sin Javadoc**; sólo comentarios `//` que expliquen un *porqué* no evidente.
- **TDD estricto**: test rojo (por aserción, no por error de compilación) antes del código de
  producción, un test por comportamiento.
- **Sin commits**: el owner es el usuario (AGENTS.md §9).

## Design decisions

1. **`Result<ProductDto, ErrorSincronizacion>` en el caso de uso, no `Result<Void, ...>`.**
   `customer` y `provider` devuelven el DTO rehidratado desde el agregado que devolvió el
   gateway (`CustomerDtoMapper.toDto(ok.value())`). Un `Ok(null)` de tipo `Void` pierde la
   información del ERP (p. ej. el nombre de la forma de pago que devolvió el adaptador en
   RF-4) y obliga a que cada consumidor futuro vuelva a consultar. La desviación respecto
   al enunciado inicial es deliberada y sigue el estándar que el propio enunciado invoca
   ("según la convención de Customer / Provider").
2. **`syncProduct(Product)` devuelve `Result<Product, TechnicalError>`, no `Result<Void, ...>`.**
   Mismo motivo que (1), y es la firma exacta del `save(...)` de `ErpCustomerGateway` y
   `ErpProviderGateway`: el adaptador devuelve el agregado persistido, y el caso de uso lo
   rehidrata a DTO. El nombre `syncProduct` (y no `save`) refleja la semántica de RF-6:
   crear o actualizar según exista en el ERP Externo.
3. **El mapper es una clase propia (`ProductApplicationMapper`), no un método `toDomain()`
   en el DTO.** `customer` y `provider` delegan en `dto.toDomain()`; aquí el enunciado pide
   que el mapper invoque las factorías validadas de los VOs y de la entidad. La consecuencia
   es que el DTO de `catalog/` **no** expone `toDomain()`: evitaría tener la frontera
   DTO → Dominio duplicada en dos sitios (una en el DTO, otra en el mapper).
4. **`warrantyDays` null en el DTO → `WarrantyDays.NO_WARRANTY` (-1).** El DTO usa `Integer`
   (nullable) porque Datom puede omitir el campo; `WarrantyDays` usa `int` con centinela
   `-1` = "sin garantía" (`hasWarranty()` / `isWithoutWarranty()` lo distinguen de `0`). El
   mapper es el punto donde la ausencia de información se traduce al centinela del
   dominio, igual que `IntrastatCode.create(null)` traduce la ausencia a `"1"`. No es una
   validación: el VO sigue siendo el dueño del rango válido.
5. **`type` viaja como `String` en el DTO y como `ProductType` (enum) en el dominio.** El
   enum es un catálogo cerrado: `ProductType.parse(...)` es la única forma de entrar, y es
   case-insensitive porque la columna del ERP puede llegar en cualquier caja.
6. **El DTO lleva `@Schema(description = ...)` en español.** Es parte del contrato público
   con Datom (skill `swagger-contracts` §4) y el idioma del contrato es español, como en
   `CustomerDto` y `ProviderDto`. No lleva anotaciones de bean validation: la invariante la
   posee el VO (AGENTS.md §10).
7. **`ErrorSincronizacion` con `NotFound` / `ValidationError` / `TechnicalError`.** Se copia
   el vocabulario de `customer` y `provider` tal cual, para que el mapeo a HTTP en `app/`
   sea uno solo. `NotFound` queda declarado aunque hoy ningún camino lo produzca: RF-6 es
   create-or-update por `sku`, no una búsqueda. Declararlo ahora evita romper el contrato
   sellado más adelante.
8. **El gateway no devuelve `Optional<Product>` / no expone `findByCode`.** A diferencia de
   `customer` y `provider`, el producto se identifica por `sku` y la decisión crear-vs-actualizar
   es del adaptador (UPSERT, ADR-012). Exponer un `findBySku` en el puerto obligaría al caso
   de uso a hacer un read-before-write que el ERP resuelve mejor en una sola operación.

## Task checklist

- [x] **T1** — Feature document + índice ODD (`odd/README.md`, sección `catalog`).
- [x] **T2** — `catalog/application/dto/ProductDto.java` (record con los 10 campos).
- [x] **T3** — `catalog/application/mapper/ProductApplicationMapper.java`.
- [x] **T4** — `catalog/application/ports/TechnicalError.java` y
  `catalog/application/ports/ErpCatalogGateway.java`.
- [x] **T5** — `catalog/application/usecase/ErrorSincronizacion.java`,
  `SyncProductUseCase.java`, `SyncProductUseCaseImpl.java`.
- [x] **T6** — Tests unitarios: `ProductApplicationMapperTest`,
  `SyncProductUseCaseImplTest`.
- [x] **T7** — Verificación: `./mvnw -pl catalog test` en verde + greps de pureza.
- [x] **T8** — Revisión nativa RDD: ciclo abierto hasta el gate de consentimiento y cerrado
  por decisión del owner **sin** conceder consentimiento (ver "Native review" abajo).
- [x] **T9** — Commit de work unit: cerrado por decisión del owner **sin** commit; los
  ficheros quedan en el working tree, pendientes de un commit propio del owner (AGENTS.md §9).

## TDD mode

**Aplicable (estricto).** El mapper y el caso de uso tienen comportamiento verificable
(construcción del agregado, traducción de errores, propagación). Secuencia por unidad:

1. Se crean primero las **firmas públicas** de producción (DTO, mapper, puerto, caso de uso)
   con el cuerpo vacío o sin la lógica, para que la primera compilación del test no rompa y
   el rojo sea **por aserción**, no por error de compilación (mismo criterio que
   `rf6-product-domain`).
2. Test rojo observado (fallo de aserción).
3. Implementación mínima → verde.
4. Refactor con los tests en verde.

## Acceptance criteria

- `./mvnw -pl catalog test` → 0 fallos, 0 errores.
- `grep -rn 'org.springframework\|jakarta.persistence' catalog/src/main/java/com/digalco/erp/catalog/application` → vacío.
- `grep -rn 'lombok\|@Data\|@Builder' catalog/src` → vacío.
- `grep -rn '/\*\*' catalog/src/main/java/com/digalco/erp/catalog/application` → vacío (sin Javadoc).
- Guard de arquitectura `ApplicationLayerDependencyTest` en verde.
- `ProductDto` es un `record` inmutable de 10 componentes, en el orden del contrato.
- El mapper invoca `ProductSku.create`, `ProductName.create`, `WarrantyDays.create`,
  `Category.create`, `ProductType.parse`, `IntrastatCode.create` y `Product.create` — y
  **ninguna otra vía** de construcción del dominio.
- El caso de uso inyecta `ErpCatalogGateway` por constructor y traduce
  `DomainException` → `ErrorSincronizacion.ValidationError`,
  `TechnicalError` → `ErrorSincronizacion.TechnicalError`.
- Tests: éxito, error de dominio (inválido de negocio) y error del gateway, más verificación
  de que el gateway **no** se invoca cuando el mapeo falla.

## Verification evidence

```
./mvnw -pl catalog test    → BUILD SUCCESS — Tests run: 69, Failures: 0, Errors: 0, Skipped: 0
                              (12 nuevos: ProductApplicationMapperTest 7 + SyncProductUseCaseImplTest 5;
                               57 preexistentes: dominio de RF-6 + guard de arquitectura)
grep -rn 'org.springframework\|jakarta.persistence' catalog/src/main/java/com/digalco/erp/catalog/application → vacío
grep -rn 'lombok\|@Data\|@Builder' catalog/src                                                                → vacío
grep -rn '/\*\*' catalog/src/main/java/com/digalco/erp/catalog/application                                     → vacío (sin Javadoc)
grep -rn 'infrastructure' catalog/src/main/java                                                                 → vacío
```

Re-ejecutado por el orquestador como spot check: `./mvnw -pl catalog test` → **69/69 en verde**.

### TDD evidence (RED observado por el writer)

| Unidad | Rojo observado | Motivo |
|---|---|---|
| `ProductApplicationMapperTest` | `Tests run: 7, Failures: 6` | aserciones: `"PROD-0001"` vs `"stub"`, `-1` vs `0`, `KIT` vs `CATALOGO`, "Expecting code to raise a throwable" (tipo desconocido), `null` en la vuelta a DTO |
| `SyncProductUseCaseImplTest` | `Tests run: 5, Failures: 5` | aserciones: DTO `null` en el `Ok`, `Ok` en lugar de `Error` en las tres ramas de error, verificación del gateway incumplida |

El rojo se observa por **aserción**, no por error de compilación: las firmas públicas de
producción se crean antes del primer test.

### Native review (RDD)

- `gentle-ai review mode status` → **on** (decidido por defecto; sin preferencia global ni
  clone-local fijada).
- `gentle-ai review assess --cwd . --json` → `risk: high`, `review_due: true`,
  `review_due_reason: high_risk` — por ficheros **untracked**, que exigen una declaración
  explícita de alcance.
- STATUS (selectorless, `gentle-ai.review-integration/v2`, agente `opencode`) →
  `collect` con la input `intended_untracked_selection`; se satisfizo con la selección
  explícita de los 9 ficheros untracked de esta feature (8 de código + este documento).
- START (comando devuelto verbatim por STATUS) → `gentle-ai.review-integration.consent/v3`,
  `risk_level: medium`, 11 ficheros / 639 líneas cambiadas, lineage
  `review-c1b26e4d65607e16`.
- **Estado**: el ciclo de revisión nativa queda **cerrado sin consentimiento**, por decisión
  del owner al cerrar esta feature. El runtime actual no expone la herramienta `question`
  (UI nativa de selección única) que el contrato exige para presentar el envelope de
  consentimiento; sin ella no se puede presentar la elección de forma nativa ni relayarla
  como texto de chat, y no se concedió ni se denegó nada por cuenta propia. **El candidato
  no está revisado**: el mark `[x]` de T8 significa "tarea cerrada por el owner", no
  "revisión aprobada".
- El árbol congelado por START es anterior a las ediciones de cierre de este documento, así
  que el snapshot del lineage ya no refleja el working tree actual. Es irrelevante porque no
  se llegó a ejecutar ninguna revisión; el candidato sigue sin cubrir por revisión nativa.


## Next step

1. Owner: commit propio de estos ficheros (nada está commiteado; la rama es
   `feature/rf-006-product-application`).
2. Capa de infraestructura de RF-6: entidad JPA de producto, `WingestCatalogGateway`
   (UPSERT por `sku`, ADR-012) y el `ResultMapper` de `app/` con el mapeo de
   `ErrorSincronizacion` a HTTP.
3. Controller `catalog` + contrato Swagger (`@Tag(name = "catalog")`).
4. RF-6b y RF-6c: validación de borrado y borrado en el ERP Externo.

## Relevant files

- `catalog/src/main/java/com/digalco/erp/catalog/domain/` — dominio ya cerrado (VO, entidad,
  excepciones); no se toca en esta feature.
- `catalog/src/main/java/com/digalco/erp/catalog/application/` — nuevo: dto, mapper, ports,
  usecase.
- `catalog/src/test/java/com/digalco/erp/catalog/application/` — nuevo: tests unitarios.
- `provider/src/main/java/com/digalco/erp/provider/application/` — referencia de convención.
