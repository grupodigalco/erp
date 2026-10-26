---
id: rf6-product-dto-validation
module: catalog
title: "Homogeneizar el contrato de validación HTTP de RF-6 con el de customer: Bean Validation en ProductDto (400) y dominio (422)"
status: closed
updated: 2026-10-26
rf: RF-6
---

# Feature: rf6-product-dto-validation

## Objective

Añadir Jakarta Bean Validation a `ProductDto` para que una petición con campos
obligatorios **ausentes o vacíos** falle en la **capa web** con **400 Bad
Request** (vía `@Valid @RequestBody`), y reservar el **422 Unprocessable
Entity** para las violaciones de invariantes de negocio que sólo el dominio
conoce. El objetivo es que `catalog` tenga **paridad de contrato HTTP** con
`customer` (RF-4), que ya valida la presencia en el DTO.

## Problem

`ProductDto` (`catalog/src/main/java/com/digalco/erp/catalog/application/dto/ProductDto.java`)
no declara **ninguna** constraint de `jakarta.validation`: sólo `@Schema` en sus
diez campos. La consecuencia es que el contrato 400/422 de `catalog` difiere del
de `customer`:

- `customer` (`CustomerDto`) declara `@NotNull`, `@Valid`, `@NotBlank`,
  `@Pattern`, `@Email` y `@Digits`; un payload incompleto se rechaza en la
  frontera web con **400** y el caso de uso ni se ejecuta.
- `catalog` deserializa el payload sin problema, el value object viola su
  invariante, `SyncProductUseCaseImpl` traduce la `DomainException` a
  `ErrorSincronizacion.ValidationError` y el controller responde **422**.

Esa divergencia ya estaba **anotada y diferida** en
`odd/tasks/rf6-product-web.md` (decisión de diseño 4, líneas 112-121; "Next
step" 2, líneas 281-282): *"Queda anotado aquí para que el owner lo confirme o
lo revierta en una feature aparte"*. Esta feature es esa feature, con la
decisión tomada por el owner.

Además, `catalog` no tiene **ninguna** clase `@RestControllerAdvice` /
`@ExceptionHandler` / `ProblemDetail` (el repo entero tampoco): el 400 lo
produce el `DefaultHandlerExceptionResolver` de Spring ante
`MethodArgumentNotValidException`, y el 422 sólo el `validationErrorResponse(String)`
privado de cada controller (`ProductController.java:71-76`,
`CustomerController.java:71-76`).

## Scope

**In:**

- `catalog/src/main/java/com/digalco/erp/catalog/application/dto/ProductDto.java`
  — constraints `@NotBlank` en `sku`, `name`, `category` y `type`; `@Schema`
  alineado con el nuevo contrato (los campos obligatorios pasan a
  `requiredMode = Schema.RequiredMode.REQUIRED`).
- `catalog/src/test/java/com/digalco/erp/catalog/application/dto/ProductDtoTest.java`
  — nuevo: test unitario de las constraints del DTO con un `Validator` de
  Jakarta (precedente: `provider/.../application/dto/ProviderContactDtoTest.java`).
- `catalog/src/test/java/com/digalco/erp/catalog/infrastructure/http/controller/ProductControllerSyncTest.java`
  — casos 400 por campo obligatorio ausente/vacío, con
  `verify(useCase, never()).execute(...)`.
- `catalog/src/test/java/com/digalco/erp/catalog/infrastructure/http/controller/ProductSyncFlowTest.java`
  — casos 422 de invariante de dominio real (token de `type` inválido, `sku`
  por encima del máximo) que deben **seguir** en 422.
- `odd/tasks/rf6-product-dto-validation.md` — este documento.
- `odd/README.md` — fila nueva en la sección `catalog`.

**Out:**

- `ProductController` — no cambia. Ya usa `@Valid @RequestBody ProductDto`; no
  hace falta ningún advice nuevo para que el 400 ocurra.
- `shared/`, `customer/`, `provider/`, `app/` — sin cambios.
- `catalog/application/mapper/ProductApplicationMapper.java` — sin cambios: el
  mapeo DTO→dominio sigue siendo el dueño de la traducción de invariantes.
- `catalog/domain/valueobjects/` — sin cambios: ninguna invariante se mueve al
  DTO.
- `catalog/pom.xml` — sin cambios: `spring-boot-starter-validation` ya está
  declarado (línea 33).
- Un `@RestControllerAdvice` compartido — fuera de alcance (habría que tocar
  `shared/` y los tres módulos hermanos).
- RF-6b / RF-6c.

## Constraints

- **Java 25** (`JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`).
- **Sin Lombok** (AGENTS.md §3, §10). `ProductDto` sigue siendo un `record`.
- **Sin Javadoc**; sólo comentarios `//` que expliquen un *porqué* no evidente.
- **El VO posee su invariante** (AGENTS.md §10): el DTO no replica reglas de
  negocio.
- **Política de truncado** (ADR-009 / skill `truncation-policy`): el DTO no
  lleva `@Size` sobre campos cuya capacidad es la del ERP Externo; el DTO es
  un contrato con Datom, no con Wingest.
- **TDD estricto** (skill `tdd-strict`): rojo observado por aserción antes del
  código de producción.
- **Sin commits automáticos** (AGENTS.md §9): el owner decide el commit.

## Design decisions

1. **Sólo presencia en el DTO (`@NotBlank` en `sku`, `name`, `category`,
   `type`); todas las reglas de valor siguen en el dominio.** Decisión del
   owner entre dos alternativas sobre qué es "cobertura sintáctica":

   | Alternativa | Contenido | Consecuencia |
   |---|---|---|
   | **A (elegida)** | `@NotBlank` en los cuatro campos obligatorios | ausente/vacío → **400**; token inválido, longitud y rango → **422** |
   | B (descartada) | A + `@Pattern` en `type` (los diez valores del enum) y en `intrastatCode` (`1|2|\d{8}`) | además un token inválido → **400**; duplica en el DTO el conocimiento de `ProductType` e `IntrastatCode` (DRY) |

   El owner eligió **A**: la paridad real con `customer` es *el DTO declara
   presencia y sintaxis genuina, y el dominio conserva sus reglas*. En
   `customer`, un `vatRegime` inválido sigue siendo **422** (lo rechaza la VO
   `VatRegime`, no el DTO) y un `withholdings` fuera de rango también. Lo mismo
   que un `email` malformado, que sí tiene `@Email` en el DTO y por eso es
   **400**: el DTO declara una sintaxis que es intrínseca al formato del dato
   (un email, un teléfono), no el catálogo cerrado de un enum de negocio ni las
   invariantes de rango de un VO.

2. **Ninguna constraint `@Size` en `ProductDto`.** `sku` mapea a `CODART
   varchar(20)` (clave natural, no se trunca: lo rechaza `ProductSku` con
   **422**) y `name` mapea a `DES varchar(100)`, campo **derivado** que el
   mapper trunca en silencio (`ProductEntityMapper`, `DES_MAX = 100`). El
   diagnóstico 4 de la skill `truncation-policy` prohíbe `@Size` en el DTO
   sobre campos con capacidad del ERP Externo; y un `@Size(max = 20)` sobre
   `sku` convertiría un 422 en un 400.

3. **Ninguna constraint sobre `warrantyDays` ni `intrastatCode`.** No son
   campos obligatorios: `warrantyDays` ausente se traduce a
   `WarrantyDays.NO_WARRANTY` (-1) e `intrastatCode` ausente o vacío a
   `IntrastatCode.NO_CUSTOMS` ("1"). Sus rangos (`-1..1826`) y formatos
   (`1`, `2` u ocho dígitos) los poseen sus VOs → **422**.

4. **`category` también es obligatorio.** `Category.create` rechaza `null` y
   blanco, aunque `CategoryCodeResolver` tenga un valor por defecto
   (`"00001"`) para una categoría vacía: la VO rechaza antes de llegar al
   resolver. Con `@NotBlank`, la categoría ausente o vacía pasa a ser **400**.

5. **Divergencia consciente frente a `customer` en el tratamiento del
   vacío.** `CustomerDto` usa `@NotNull` (no `@NotBlank`) en `legalName`, así
   que un `legalName` vacío lo rechaza la VO → **422** (fijado por
   `CustomerControllerSyncTest`, bloque `DomainValidationExceptionsTo422`).
   Aquí el owner ha pedido explícitamente que **ausente y vacío** den **400**
   en `sku` y `name`, de modo que se usa `@NotBlank`. Es una diferencia
   deliberada y documentada: en `catalog` el vacío es un error de forma del
   payload, no una regla de negocio.

6. **No se introduce un `@RestControllerAdvice`.** El 400 lo produce el
   `DefaultHandlerExceptionResolver` de Spring ante
   `MethodArgumentNotValidException`, exactamente igual que en `customer` y
   `provider`. El cuerpo del 400 es, por tanto, el que Spring genera por
   defecto (`{timestamp, status, error, path}`) y **no** el
   `{"error":"validation","message":...}` del 422. Homogeneizar ese body
   exigiría tocar `shared/` y los tres módulos hermanos: fuera de alcance.

7. **El contrato público para Datom cambia en un punto concreto.** Estas
   cuatro peticiones pasan de **422** a **400**:

   | Petición | Antes | Ahora |
   |---|---|---|
   | `sku` ausente (`null`) | 422 | **400** |
   | `sku` vacío o sólo espacios | 422 | **400** |
   | `name` ausente o vacío | 422 | **400** |
   | `category` ausente o vacío | 422 | **400** |
   | `type` ausente o vacío | 422 | **400** |

   Y estas **no cambian** (siguen en 422):

   | Petición | Status |
   |---|---|
   | `type` con un token fuera del enum (`"INVALIDO"`) | 422 |
   | `sku` con más de 20 caracteres | 422 |
   | `warrantyDays` fuera de `-1..1826` | 422 |
   | `intrastatCode` distinto de `1`, `2` u ocho dígitos | 422 |
   | JSON mal formado (`warrantyDays` no numérico) | 400 |

## Task checklist

- [x] **T1** — Feature document (`odd/tasks/rf6-product-dto-validation.md`) y
      fila nueva en `odd/README.md` (sección `catalog`), `status: closed`.
- [x] **T2** — Rojo: tests que fijan el contrato nuevo (`ProductDtoTest` nuevo,
      8 casos 400 en `ProductControllerSyncTest`, 4 casos en `ProductSyncFlowTest`).
- [x] **T3** — Verde: `@NotBlank` en `ProductDto` (`sku`, `name`, `category`,
      `type`) + `@Schema` alineado con `requiredMode = REQUIRED`.
- [x] **T4** — Verde: casos 422 de dominio que deben seguir en 422
      (`type` fuera del enum, `sku` > 20, `warrantyDays` fuera de rango,
      `intrastatCode` inválido).
- [x] **T5** — Verificación: `./mvnw clean verify` en verde en todo el reactor.
- [x] **T6** — Cerrar el documento y el índice (`status: closed`).

## TDD mode

**Aplicable (estricto).** Secuencia por unidad:

1. Test rojo observado **por aserción** (no por error de compilación): los
   tests se escriben contra el DTO actual, que compila sin `@NotBlank`.
2. Implementación mínima (las cuatro anotaciones) → verde.
3. Refactor con los tests en verde (alinear el `@Schema` con el contrato).

## Acceptance criteria

- `ProductDto` declara `@NotBlank` en `sku`, `name`, `category` y `type`, y
  ningún `@Size`, `@Pattern` ni `@Digits`.
- Una petición con cualquiera de esos cuatro campos ausente o vacío →
  **400 Bad Request**, y el caso de uso **no** se invoca.
- Una petición válida → **200 OK** (no hay regresión).
- Una petición con una invariante de dominio sin cobertura sintáctica
  (`type` fuera del enum, `sku` > 20 caracteres, `warrantyDays` fuera de
  rango, `intrastatCode` inválido) → **422 Unprocessable Entity**.
- `./mvnw clean verify` → BUILD SUCCESS en todo el reactor (shared, customer,
  provider, catalog, app).
- `grep -rn 'lombok' catalog/src` → vacío.
- `grep -rn 'org.springframework\|jakarta.persistence' catalog/src/main/java/com/digalco/erp/catalog/application` → vacío.

## Applicable checks

- `./mvnw -pl catalog -am test`
- `./mvnw clean verify` (Docker requerido para los `*IT` de Testcontainers)

## Verification evidence

```
./mvnw -pl catalog -am test   → Tests run: 136, Failures: 0, Errors: 0  (BUILD SUCCESS)
                                  test-support 21 / shared 715 / catalog 136
./mvnw clean verify            → BUILD SUCCESS (reactor completo, 44,5 s)
                                  Parent, Test Support, Shared, Customer, Provider,
                                  Catalog, Sales, Purchasing, App → todos SUCCESS
```

Ambos comandos los ejecutó el writer y los **re-ejecutó el orquestador** como
spot check: `./mvnw clean verify` → **BUILD SUCCESS** (44,5 s) y
`./mvnw -pl catalog -am test` → **136 / 0**.

Higiene:

```
grep -rn 'lombok' catalog/src                                                                → vacío
grep -rn 'org.springframework\|jakarta.persistence' catalog/.../application                     → vacío
grep -n '@Size\|@Pattern\|@Digits\|@Min\|@Max' catalog/.../application/dto/ProductDto.java  → vacío
```

### TDD evidence (RED observado por el writer)

| Unidad | Rojo observado | Motivo |
|---|---|---|
| `ProductDtoTest` (nuevo) | `Tests run: 136, Failures: 21` | 12 fallos: `Expecting HashSet: [] to contain: ["sku"]` (y `["name"]`, `["category"]`, `["type"]`) — null / vacío / sólo espacios por campo |
| `ProductControllerSyncTest` | (en el mismo run) 8 fallos | `Status expected:<400> but was:<200>` — el payload sin campo obligatorio llegaba al caso de uso |
| `ProductSyncFlowTest` | (en el mismo run) 1 fallo | `Status expected:<400> but was:<422>` — la invariante de dominio rechazaba el campo ausente antes de existir la frontera web |

Los 4 casos 422 de dominio del test de flujo ya pasaban en rojo: son las
guardas de "esto NO debe cambiar" (`type` inválido, `sku` > 20,
`warrantyDays` fuera de rango, `intrastatCode` inválido).

El rojo se observa **por aserción**, nunca por error de compilación.

### Desviaciones respecto al enunciado original

1. **Dos casos 422 adicionales en `ProductSyncFlowTest`**
   (`outOfRangeWarrantyDays_returns422FromDomainInvariant` e
   `invalidIntrastatCode_returns422FromDomainInvariant`): los criteria de
   aceptación enumeran esos dos casos como "deben seguir en 422", así que se
   fijaron con test.
2. **Stub `lenient()` en los 8 tests 400 nuevos**: sin él, el
   `@MockitoBean` del caso de uso devuelve `null`, el controller lanza NPE
   dentro de `ResultMapper.toResponse` y el test **erroría** en lugar de
   fallar por aserción; además evita el `UnnecessaryStubbingException` cuando
   la petición se rechaza antes de llegar al caso de uso.
3. **Sin commits**: el agente no hace commits por su cuenta (AGENTS.md §9).

### Native review (RDD)

- `gentle-ai review mode status` → **on** (decided by default).
- `gentle-ai review assess --cwd <repo> --json` → `risk: high`,
  `review_due: true`, `review_due_reason: high_risk` (motivo declarado: hay
  ficheros sin trackear, que exigen una declaración explícita del *untracked
  scope*).
- STATUS negociado (`gentle-ai.review-integration/v2`, `--agent opencode`) →
  transición `collect` (`intended_untracked_selection_required`). La selección
  declarada fue `--untracked-scope=select` con **únicamente**
  `catalog/src/test/java/com/digalco/erp/catalog/application/dto/ProductDtoTest.java`
  (fichero nuevo que forma parte del cambio). Este documento de ODD quedó
  **fuera** del target revisado: es documentación de proceso y se actualiza al
  cerrar la feature, así que incluirlo habría movido el árbol del candidato
  entre la negociación y el cierre.
- START ejecutado con los tokens devueltos verbatim → envelope
  `gentle-ai.review-integration.consent/v3` (`action: consent_required`,
  `blocking: true`, `risk_level: medium`, 5 ficheros / 488 líneas).
- **El owner ha declinado** la revisión de este candidato (`declined`). La
  invocación *provider-owned* del `declined` se ejecutó tal cual (sin
  reconstruirla) y devolvió `action: declined`,
  `consent: declined_this_candidate` y el `target_identity` idéntico al
  envelope (`sha256:8575bb63…`). El STATUS posterior vuelve al estado previo
  al START: **no queda registro de revisión** y las revisiones futuras siguen
  activas.
- Sin revisión, el resultado del ciclo es **informativo**: la entrega sigue
  bajo la política ordinaria del repositorio (commit, push y PR son del owner).

## Progress

- 2026-10-26: documento creado; decisión A tomada por el owner entre las dos
  alternativas de cobertura sintáctica.
- 2026-10-26: T2–T5 implementados y verificados por el writer; spot check del
  orquestador en verde (`./mvnw clean verify` → BUILD SUCCESS).
- 2026-10-26: revisión nativa del candidato **declinada** por el owner; el
  ciclo queda cerrado sin registro de revisión.
- 2026-10-26: T6 cerrado — documento e índice actualizados a `status: closed`.

## Next step

1. Owner: commit de work unit en `feature/rf-006-product-dto-validation` (no
   se ha hecho ningún commit; AGENTS.md §9).
2. Owner: el cambio de contrato público para Datom (cinco casos pasan de 422
   a 400) debe anunciarse a Datom antes del despliegue.
3. Owner: decidir si el cambio de contrato merece una **ADR** (AGENTS.md §7
   exige ADR para una decisión arquitectónica relevante): la decisión 4 de
   `odd/tasks/rf6-product-web.md` queda **resuelta** por esta feature.

## Relevant files

- `catalog/src/main/java/com/digalco/erp/catalog/application/dto/ProductDto.java`
  — DTO de RF-6; recibe las constraints de presencia.
- `catalog/src/main/java/com/digalco/erp/catalog/application/mapper/ProductApplicationMapper.java`
  — traducción DTO→dominio; sigue siendo el punto donde las invariantes se
  convierten en 422.
- `catalog/src/main/java/com/digalco/erp/catalog/infrastructure/http/controller/ProductController.java`
  — contrato HTTP; no se modifica (`@Valid` ya estaba).
- `catalog/src/test/java/com/digalco/erp/catalog/infrastructure/http/controller/ProductControllerSyncTest.java`
  — slice MockMvc con el caso de uso mockeado.
- `catalog/src/test/java/com/digalco/erp/catalog/infrastructure/http/controller/ProductSyncFlowTest.java`
  — flujo real (use case + mapper + VOs) con sólo el gateway mockeado.
- `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerDto.java`
  — referencia de paridad del DTO.
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/http/controller/CustomerControllerSyncTest.java`
  — referencia de paridad de los tests (bloque `DomainValidationExceptionsTo422`).
- `odd/tasks/rf6-product-web.md` — decisión de diseño 4, que esta feature
  resuelve.
