---
id: rf6-product-domain
module: catalog
title: "Modelo de dominio del agregado Product (RF-6): value objects, invariantes y tests unitarios"
status: closed
updated: 2026-10-26
rf: RF-6
---

# Feature: rf6-product-domain

## Objective

Implementar la **capa de dominio** del módulo `catalog/` para RF-6 (sincronización de
productos): el agregado `Product` y sus value objects, con sus invariantes de negocio
codificadas en Java puro y sus tests unitarios en verde.

**Fuera de alcance:** capa `application/` (DTOs, mappers, caso de uso, puertos),
persistencia JPA, adaptador Wingest, controllers y contrato Swagger. Esta feature deja
el dominio listo; la capa de aplicación llega después.

## Problem

`catalog/` tiene el esqueleto (paquetes, POM, guard de arquitectura) pero **cero dominio**:
el único fichero de producción es el puerto placeholder `ErpCatalogGateway`. Sin un
`Product` con invariantes explícitas, la capa de aplicación de RF-6 tendría que validar
en el DTO o en el caso de uso, contraviniendo AGENTS.md §10 ("Validar un VO en el caso de
uso o el DTO; el VO posee su invariante") y la skill `vo-construction` §2.

Los datos de producto que llegan de Datom traen reglas que no están escritas en ningún
sitio del repositorio: longitud máxima del SKU (20), rango de garantía (-1 = sin
garantía, 1826 = 5 años con día bisiesto), formato del código Intrastat (`1`, `2` u
8 dígitos) y catálogo cerrado de tipos de producto. Esas reglas deben quedar en el
dominio, en un único sitio, verificadas por tests.

## Scope

### In

- `catalog/domain/valueobjects/ProductSku.java` — record, máx. 20 caracteres, no nulo ni
  en blanco.
- `catalog/domain/valueobjects/ProductName.java` — record, no nulo ni en blanco.
- `catalog/domain/valueobjects/WarrantyDays.java` — record `int`, rango `-1..1826`.
- `catalog/domain/valueobjects/Category.java` — record, obligatoria, no nula ni en blanco,
  **sin `.trim()`**.
- `catalog/domain/valueobjects/ProductType.java` — enum cerrado de 10 valores con
  `parse(...)` estático case-insensitive.
- `catalog/domain/valueobjects/IntrastatCode.java` — record, default `'1'` si null/blank,
  válidos `'1'`, `'2'` o `^\d{8}$`.
- `catalog/domain/entities/Product.java` — agregado (final class, no record).
- `catalog/domain/exception/` — `InvalidProductException`, `InvalidProductSkuException`,
  `InvalidWarrantyDaysException`, `InvalidCategoryException`, `InvalidProductTypeException`,
  `InvalidIntrastatCodeException` (todas extienden de `shared.domain.exception.DomainException`).
- Tests unitarios JUnit 5 + AssertJ en `catalog/src/test/java/.../domain/` para cada VO y
  para la construcción del agregado.

### Out

- `application/` (dto, mapper, usecase, ports), `infrastructure/`, `app/`.
- Persistencia JPA / entidades Wingest / repositorios.
- Controllers y Swagger.
- `ProductDescription` como VO: la descripción se modela como `String` opcional en el
  agregado (misma forma que `notes`).

## Constraints

- **Java puro en `domain/`**: sin `org.springframework.*`, sin `jakarta.persistence.*`.
- **Sin Lombok**. Records para VOs; `final class` para el agregado (igual que
  `Provider`).
- **Doble vía de construcción (ADR-007)**: todo VO expone constructor canónico público
  **con cuerpo vacío** (bypass, passthrough) y una factoría `create(...)` validada. El
  agregado `Product` expone constructor canónico público (asignación pura) y
  `Product.create(...)` que valida la composición.
- **El VO posee su invariante**; ni el DTO ni el caso de uso validan.
- **Sin `.trim()`** en los VOs: el trim es responsabilidad del mapper (ADR-007 §3.2).
- **Sin Javadoc**; sólo comentarios `//` que expliquen un *porqué* no evidente
  (AGENTS.md §3).
- **TDD estricto**: test rojo antes del código de producción, un test por comportamiento,
  nombre de test en forma de frase de comportamiento, sin mocks (no hay dependencias
  externas en el dominio).
- **JAVA_HOME** obligatorio: `/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`
  (Java 25 LTS). `java` del sistema es 11 y rompe `--release 25`.
- **Sin commits**: el owner es el usuario (AGENTS.md §9).

## Design decisions

1. **`Product` es `final class`, no record.** Es un agregado, no un valor: lleva
   invariantes de composición y la identidad natural (`sku`). El precedente más cercano
   es `provider/domain/entities/Provider.java`, que es `final class` con `equals`/`hashCode`
   delegando en el identificador natural. Un record con 10 componentes expondría un
   constructor canónico de 10 argumentos y una identidad basada en todos los campos.
2. **`ProductName` reutiliza `shared`'s `InvalidNameException`.** El proyecto ya lo hace en
   `customer/domain/valueobjects/CustomerTypeName.java`. Crear `InvalidProductNameException`
   duplicaría el mensaje y el campo `fieldName` — AGENTS.md §10 prohíbe duplicar lógica
   que debe vivir en un único sitio.
3. **La descripción es un `String` opcional, no un VO.** La descripción es texto libre
   sin invariante más allá de la opcionalidad (`notes` ya se modela así en `Provider` y
   `Customer`). Un VO de un solo campo sin invariante no aporta tipado.
4. **`IntrastatCode` normaliza el default en `create(...)`, no en el constructor
   canónico.** El bypass debe ser passthrough puro (ADR-007 §3.1): `new IntrastatCode(null)`
   devuelve `value() == null`, no `"1"`. El default es una regla de la vía validada
   (DTO → Domain), igual que el trim lo es del mapper.
5. **`WarrantyDays` expone constantes de centinela**, no números mágicos:
   `NO_WARRANTY = -1`, `ZERO = 0`, `MAX_DAYS = 1826`. `1826 = 365 * 5 + 1` (cinco años con
   el día bisiesto). El centinela `-1` significa "no lleva garantía" y no se imprime;
   `0` significa "garantía de cero días" — son **distintos**, así que el VO los distingue
   con `hasWarranty()` (`value >= 0`) e `isWithoutWarranty()` (`value == -1`).
6. **`Category` no hace `.trim()`.** Una categoría `" Electrónica "` es un valor distinto
   de `"Electrónica"`; el trim es del mapper (ADR-007 §3.2). Distinto de `ProductSku`,
   donde el límite es longitud y eltrim cambiaría la longitud efectiva.
7. **`ProductType.parse(...)` lanza excepción ante valor desconocido.** El enum es el
   catálogo cerrado de tipos; un tipo desconocido es un dato corrupto, no un caso de
   negocio esperado. `parse` es case-insensitive porque la columna del ERP puede llegar
   en mayúsculas o minúsculas.
8. **Los VOs de producto se quedan en `catalog/domain/valueobjects/`.** El criterio de
   `shared/` es "consumido por ≥ 2 módulos de negocio" (ADR-005 §6). Hoy `ProductSku` sólo
   lo consume `catalog/`; `sales/` y `purchasing/` todavía no existen. Cuando un segundo
   módulo lo consuma, se relocate — es una mudanza mecánica (imports + tests), no una
   reescritura.

## Task checklist

- [x] **T1** — Feature document + índice ODD.
- [x] **T2** — Excepciones de dominio (`catalog/domain/exception/`).
- [x] **T3** — Value objects (`catalog/domain/valueobjects/`): `ProductSku`, `ProductName`,
  `WarrantyDays`, `Category`, `ProductType`, `IntrastatCode`.
- [x] **T4** — Agregado `Product` (`catalog/domain/entities/Product.java`).
- [x] **T5** — Tests unitarios de los VOs y del agregado.
- [x] **T6** — Verificación: `./mvnw -pl catalog test` en verde + guard de arquitectura.
- [x] **T7** — Revisión nativa RDD: ciclo abierto hasta el gate de consentimiento y cerrado
  por decisión del owner sin conceder consentimiento (ver "Native review" abajo).
- [x] **T8** — Commit de work unit: cerrado por decisión del owner **sin** commit; los
  ficheros quedan en el working tree, pendientes de un commit propio del owner (AGENTS.md §9).

## TDD mode

**Aplicable (estricto).** Todos los VOs y el agregado tienen comportamiento verificable
(construcción validada, límites, formato, default). Secuencia por VO: test rojo →
implementación mínima → refactor. El test rojo debe fallar por aserción, no por error de
compilación: para que la primera compilación del test no rompa, las excepciones de dominio
(T2) y la firma pública del VO se crean **antes** del test rojo, y el cuerpo de producción
se deja vacío o sin la validación hasta ver el rojo.

## Acceptance criteria

- `./mvnw -pl catalog test` → 0 fallos, 0 errores.
- `grep -rn 'org.springframework\|jakarta.persistence' catalog/src/main/java/com/digalco/erp/catalog/domain` → vacío.
- `grep -rn 'lombok\|@Data\|@Builder' catalog/src` → vacío.
- Todo VO con compact constructor **vacío** y una factoría `create(...)` validada.
- `Product` con constructor canónico público sin `require(...)` y `create(...)` con las
  comprobaciones de composición.
- Un test por VO que cubre: camino feliz + rama de error + casos límite + bypass.
- `catalog/src/main/java` sin imports de `infrastructure` (guard existente en verde).

## Verification evidence

```
./mvnw -pl catalog test    → BUILD SUCCESS — Tests run: 57, Failures: 0, Errors: 0, Skipped: 0
                              (Product aggregate 13, ProductSku 8, WarrantyDays 8, IntrastatCode 9,
                               Category 6, ProductName 6, ProductType 6, guard de arquitectura 1)
grep -rn 'org.springframework\|jakarta.persistence' catalog/src/main/java/com/digalco/erp/catalog/domain → vacío
grep -rn 'lombok\|@Data\|@Builder' catalog/src                                                       → vacío
grep -rn 'infrastructure' catalog/src/main/java                                                       → vacío
grep -rn '/\*\*' catalog/src/main/java/com/digalco/erp/catalog/domain                                  → vacío (sin Javadoc)
```

Comando re-ejecutado por el owner (spot check del orquestador) tras el handoff del writer:
`./mvnw -pl catalog test` → **57/57 en verde**.

### TDD evidence (RED observado por el writer)

| VO | Rojo observado | Motivo |
|---|---|---|
| `ProductSku` | 3 fallos | "Expecting code to raise a throwable" (null / blank / >20) |
| `ProductName` | 2 fallos | ídem (null / blank) |
| `WarrantyDays` | 2 fallos | ídem (-2 / 1827) |
| `Category` | 2 fallos | ídem (null / blank) |
| `ProductType` | 5 fallos | `parse` devolvía `null` en vez de lanzar o resolver |
| `IntrastatCode` | 4 fallos | default `'1'` ausente; formatos inválidos no lanzaban |
| `Product` | 7 fallos + 1 error | `create(...)` sin `requireNonNull`; `toString` lanzaba NPE con componentes `null` |

El rojo se observa por **aserción**, no por error de compilación: las 6 excepciones de dominio
y la firma pública de cada VO existen antes del primer test.

### Native review (RDD)

- `gentle-ai review mode status` → **on** (decidido por defecto; sin preferencia global ni
  clone-local fijada).
- `gentle-ai review assess --cwd . --json` → `risk: high`, `review_due: true`,
  `review_due_reason: high_risk` — por ficheros **untracked**, que exigen una declaración
  explícita de alcance.
- STATUS (selectorless, `gentle-ai.review-integration/v2`, agente `opencode`) →
  `collect` con la input `intended_untracked_selection`; se satisfizo con la selección
  explícita de los 21 ficheros untracked de esta feature (20 de código + este documento).
- START (comando devuelto verbatim por STATUS) → `gentle-ai.review-integration.consent/v3`,
  `risk_level: medium`, 22 ficheros / 1110 líneas cambiadas.
- **Estado**: el ciclo de revisión nativa queda **cerrado sin consentimiento**, por decisión
  del owner al cerrar esta feature. El runtime actual no expone la herramienta `question`
  (UI nativa de selección única) que el contrato exige para presentar el envelope de
  consentimiento; sin ella no se puede presentar la elección de forma nativa ni relayarla
  como texto de chat, y no se concedió ni se denegó nada por cuenta propia. **El candidato
  no está revisado**: el mark `[x]` de T7 significa "tarea cerrada por el owner", no
  "revisión aprobada".

## Next step

1. Owner: commit propio de estos ficheros (nada está commiteado; la rama es
   `feature/rf-006-product-domain`).
2. Owner: si quiere la revisión nativa, hay que abrir un candidato revisable (commit) y
   resolver el envelope `consent/v3` — este runtime no puede presentarlo de forma nativa.
3. Capa de aplicación de RF-6: `ProductDto`, mapper DTO → Domain, `ErpCatalogGateway`
   con sus métodos, y `SyncCatalogUseCase`.

## Relevant files

- `catalog/src/main/java/com/digalco/erp/catalog/domain/` — nuevo: VOs, agregado y excepciones.
- `catalog/src/test/java/com/digalco/erp/catalog/domain/` — nuevo: tests unitarios.
- `catalog/src/test/java/com/digalco/erp/catalog/architecture/ApplicationLayerDependencyTest.java` — guard existente, debe seguir en verde.
