---
id: sales-note-sync-controller
module: sales
title: "Adaptador primario HTTP de RF-7: SalesNoteSyncController y su slice de tests MockMvc"
status: closed
updated: 2026-10-29
rf: RF-7
---

# Feature: sales-note-sync-controller

## Objective

Cerrar la **capa web** del subdominio `sales/note`: exponer RF-7 (sincronización del albarán de
venta desde Datom hacia el ERP externo) por HTTP con un `SalesNoteSyncController` en
`com.digalco.erp.sales.note.infrastructure.http.controller`, su contrato Swagger para Datom y su
slice de tests MockMvc (`@WebMvcTest`).

## Problem

`customer`, `provider` y `catalog` tienen cada uno su adaptador primario HTTP
(`infrastructure/http/controller/`) con su contrato Swagger y sus tests de slice. `sales/note`
tiene el dominio, la capa de aplicación y el caso de uso cerrados
([`sales-note-sync-use-case`](sales-note-sync-use-case.md)), pero **cero superficie HTTP**: el
directorio `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/http/controller/` está
vacío (sólo `.gitkeep`). Datom no tiene forma de sincronizar un albarán.

Además hay un **bloqueo de seguridad conocido**: la cadena de
`shared/infrastructure/security/SecurityConfig.java` cierra con `.anyRequest().denyAll()` y sólo
whiteliste `/api/customers/**`, `/api/providers/**` y `/api/products/**`. Un endpoint nuevo bajo
`/api/sales-notes/**` **devolvería 403 en producción** sin tocar esa lista.

## Scope

### In

- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/http/controller/SalesNoteSyncController.java`
  — `@Tag(name = "sales")`, `@RestController`, `@RequestMapping("/api/sales-notes")`,
  `@ConditionalOnBean(ErpSalesNoteGateway.class)`, inyección por constructor de
  `SyncSalesNoteUseCase`, `@PostMapping("/sync")` con `@Valid @RequestBody SalesNoteDto`, log con
  `LogSanitizer.sanitize(dto)`, `@Operation` + `@ApiResponses` (200, 400, 401, 409, 422) y
  **mapeo local de excepciones** a status HTTP (el caso de uso de `sales` lanza, no devuelve
  `Result`).
- `sales/src/main/java/com/digalco/erp/sales/note/application/usecase/SalesNoteSyncResult.java`
  — anotaciones `@Schema` para documentar el cuerpo de respuesta en el contrato OpenAPI.
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/security/SecurityConfig.java`
  — whitelist de `/api/sales-notes/**` con `.authenticated()` (una línea).
- `sales/src/test/java/com/digalco/erp/sales/note/infrastructure/http/controller/`
  — aplicación de test del módulo y `SalesNoteSyncControllerTest` (slice `@WebMvcTest`).
- `odd/README.md` — fila nueva en la sección `sales`.

### Out

- El **adaptador Wingest** del albarán (`sales/note/infrastructure/erp/wingest/adapter/`): sin él
  no existe el bean `ErpSalesNoteGateway`, así que `SalesNoteConfiguration` y el propio controller
  (con `@ConditionalOnBean`) **siguen dormidos**. El endpoint se activará cuando llegue ese
  adaptador.
- `SalesNoteDto` y sus sub-records: ya cerrados en
  [`sales-note-application-dto`](sales-note-application-dto.md). **No se tocan.**
- `SyncSalesNoteUseCase`, `SalesNoteDtoMapper` y el puerto `ErpSalesNoteGateway`: cerrados en
  [`sales-note-sync-use-case`](sales-note-sync-use-case.md). **No se tocan.**
- RF-7b / RF-7c (validación de borrado y borrado del albarán en el ERP externo).
- Refactor de la jerarquía de errores duplicada por módulo
  (`audit-finding-9-error-hierarchy-defer`, estado `deferred`): **no se toca**.
- Un `@RestControllerAdvice` global: el repositorio no tiene ninguno y `sales` expone un único
  endpoint.

## Constraints

- **Java 25** (`JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`).
- **Sin Lombok** (AGENTS.md §3, §10). Records para DTOs.
- **Sin Javadoc**; sólo comentarios `//` que expliquen un *porqué* no evidente.
- **Inyección por constructor**, sin `@Autowired` en campos.
- **Clean Architecture**: el controller vive en `infrastructure/`, puede importar Spring; la capa
  `application` no se toca salvo las anotaciones `@Schema` del resultado.
- **Swagger obligatorio** (skill `swagger-contracts`): `@Tag`, `@Operation`, `@ApiResponses` y
  `@Schema` en el cuerpo de respuesta.
- **TDD estricto** (skill `tdd-strict`): rojo observado por aserción antes del código de
  producción; un test por comportamiento; el SUT (el controller) corre de verdad.
- **Sin commits automáticos** (AGENTS.md §9): el owner decide el commit.
- **Staleness de Maven** (AGENTS.md §6.3): `shared/` cambia, así que hay que instalar el JAR de
  `shared` o usar `-am` antes de `-pl sales`.

## Design decisions

1. **Ruta `/api/sales-notes`, tag `sales`.** Convención de los módulos hermanos:
   `/api/<plural de la entidad>` (`/api/customers`, `/api/providers`, `/api/products`). El `@Tag`
   sigue la convención de **módulo** (`customer`, `provider`, `catalog`, `sales`), igual que en
   `rf6-product-web`: la ruta nombra la entidad, el tag nombra el módulo.
2. **200 con `SalesNoteSyncResult` como cuerpo.** RF-7 AC#4 pide "una respuesta indicando éxito
   con la fecha y hora de sincronización", y `SalesNoteSyncResult` lleva exactamente eso (clave
   natural + `timestamp` + `action`). No es 201: el mismo endpoint crea *o* actualiza (upsert),
   y el resultado dice cuál de las dos ocurrió en `action`.
3. **`SalesNoteAlreadyInvoicedException` → 409 Conflict.** El payload es válido: lo que falla es
   el **estado** del recurso en el ERP externo (ya está facturado, es decir, en conflicto con la
   escritura). 422 queda reservada, como en `customer`/`provider`/`catalog`, a la validación de
   regla de negocio del payload (`{"error":"validation","message":...}`). 409 es la primera opción
   que planteaba el enunciado y la que corresponde al semántica HTTP del caso; queda anotado aquí
   para que el owner lo confirme o lo revierta.
4. **Excepciones de dominio → 422 con el cuerpo `{error, message}` del proyecto.**
   `InvalidSalesNoteException`, `InvalidSalesNoteValueException` y las excepciones de VOs
   compartidos (`shared/domain/exception/DomainException`) llegan del mapper del caso de uso y se
   traducen a 422 con el mismo shape de cuerpo que usan `customer`, `provider` y `catalog`.
5. **Mapeo local de excepciones, sin `Result` y sin `@RestControllerAdvice`.** El caso de uso de
   `sales` devuelve un record propio y **no** envuelve en `Result` (decisión cerrada en
   [`sales-note-sync-use-case`](sales-note-sync-use-case.md): "sin envoltura `Result`"). Por eso el
   controller captura `SalesNoteAlreadyInvoicedException` y `DomainException` y los traduce a
   status HTTP. Es una desviación consciente de la skill `swagger-contracts` §6 (que asume
   `Result<T,E>` + `ResultMapper`): el `ResultMapper` de `shared` no aplica a un caso de uso que
   no devuelve `Result`, y no se inventa un tipo de error en la capa de aplicación.
6. **400 para el payload inválido, sin handler propio.** JSON mal formado
   (`HttpMessageNotReadableException`) y fallo de Bean Validation (`MethodArgumentNotValidException`)
   los resuelve Spring con 400 por defecto. En `sales` el DTO **sí** tiene Bean Validation
   (`@NotNull` en cabecera y sub-records), así que un campo obligatorio ausente es 400 — a
   diferencia de `catalog`, donde el DTO no tiene validación y la invariante la viola el VO
   (422). Queda anotado para que el owner lo tenga presente al comparar contratos entre módulos.
7. **`@ConditionalOnBean(ErpSalesNoteGateway.class)` en el controller**, igual que los hermanos.
   No es opcional: `SyncSalesNoteUseCase` sólo existe si existe el puerto (`SalesNoteConfiguration`
   es condicional), así que sin la condición el arranque de la aplicación fallaría mientras el
   adaptador Wingest no exista.
8. **El slice de test es `@WebMvcTest`**, como pide el enunciado de esta feature, y **no** el
   `@SpringBootTest(classes = ...) + @AutoConfigureMockMvc` de los módulos hermanos. La razón por
   la que `rf6-product-web` documentó la desviación contraria (`@ConditionalOnBean` + orden de
   evaluación de condiciones) se neutraliza aquí registrando el controller como `@Bean` en una
   `@TestConfiguration` importada: el `@Conditional` de la clase **no** se evalúa cuando la
   instancia se crea desde un método `@Bean`, así que el controller queda registrado sin necesitar
   el bean del puerto. La slice sigue siendo pura: sin base de datos, sin Testcontainers.
9. **La slice importa la `SecurityConfig` de `shared`.** Así el slice ejercita el filtro de token
   real y la whitelist nueva (`/api/sales-notes/**`), en lugar de desactivar la seguridad con
   `addFilters = false`. Es el mismo montaje que hacen `CustomerControllerSyncTest` y
   `CustomerControllerSecurityTest` con `com.digalco.erp.shared.infrastructure.security`.
10. **Sin smoke test de `/v3/api-docs`**: exige la aplicación levantada con datasource configurado
    (producción aún no cableada, AGENTS.md §6.2). El contrato Swagger se verifica por código.

## Task checklist

- [x] **T1** — Feature document + índice ODD (`odd/tasks/sales-note-sync-controller.md`,
      `odd/README.md` sección `sales`).
- [x] **T2** — `SecurityConfig`: whitelist de `/api/sales-notes/**` (`.authenticated()`), en
      `shared/`. Una línea.
- [x] **T3** — Tests de slice `@WebMvcTest` del controller (rojo primero): 200 con
      `CREATED`, 200 con `UPDATED`, 409 albarán ya facturado, 422 por invariante de dominio
      violada, 400 por JSON mal formado, 400 por campo obligatorio ausente, 401 sin token.
- [x] **T4** — `SalesNoteSyncController` (verde de T3) + `@Schema` en `SalesNoteSyncResult`.
- [x] **T5** — Regresión: `./mvnw -pl sales -am test` y `./mvnw -pl shared test` en verde.
- [x] **T6** — Revisión del diff por el padre y cierre del documento (evidencia de verificación).

## Acceptance criteria

- `SalesNoteSyncController` en `com.digalco.erp.sales.note.infrastructure.http.controller`, con
  `@Tag(name = "sales")`, `@Operation` y `@ApiResponses` con 200/400/401/409/422.
- Inyección por constructor de `SyncSalesNoteUseCase`; sin `@Autowired`.
- Payload válido → 200 con el cuerpo serializado de `SalesNoteSyncResult`
  (`exercise`, `series`, `number`, `timestamp`, `action`).
- `SalesNoteAlreadyInvoicedException` → 409 con `{"error":"already_invoiced","message":...}`.
- Excepción de dominio → 422 con `{"error":"validation","message":...}`.
- JSON mal formado y campo obligatorio ausente → 400, y el caso de uso **no** se invoca.
- `SecurityConfig` whiteliste `/api/sales-notes/**`.
- `grep -rn 'lombok\|@Data\|@Builder' sales/src` → vacío.
- `grep -rn '/\*\*' sales/src/main/java/com/digalco/erp/sales/note/infrastructure` → vacío.
- `grep -rn 'org.springframework\|jakarta.persistence' sales/src/main/java/com/digalco/erp/sales/note/application` → vacío.
- El guard `ApplicationLayerDependencyTest` de `sales` sigue en verde.

## Applicable checks

- `./mvnw -pl sales -am test` (unit + slice; no requiere Docker).
- `./mvnw -pl shared test`.
- Guard de arquitectura: `sales/.../architecture/ApplicationLayerDependencyTest`.

## Verification evidence

```
./mvnw -pl sales -am test   → Tests run: 313, Failures: 0, Errors: 0, Skipped: 0  (BUILD SUCCESS)
                                reactor: Parent, Test Support, Shared, Sales → todos SUCCESS
./mvnw -pl shared test        → Tests run: 797, Failures: 0, Errors: 0, Skipped: 0  (BUILD SUCCESS)
```

Spot check del padre (mismos comandos, ejecutados de nuevo tras la revisión del diff):
`./mvnw -pl sales -am test` → **313/0** y **BUILD SUCCESS** (11,9 s). El informe de la slice
`sales/target/surefire-reports/TEST-...SalesNoteSyncControllerTest.xml` contiene los 8 casos
nombrados (`createdNote_returns200WithSyncResult`, `updatedNote_returns200WithUpdatedAction`,
`missingToken_returns401`, `invalidValue_returns422NamingTheField`,
`invalidSalesNote_returns422`, `alreadyInvoiced_returns409`,
`malformedJson_returns400WithoutInvokingUseCase`,
`missingMandatoryField_returns400WithoutInvokingUseCase`) con **0** `failure`/`error`.

Higiene:

```
grep -rn 'lombok' sales/src                                                                → vacío
grep -rn '/\*\*' sales/src/main/java/com/digalco/erp/sales/note/infrastructure               → vacío
grep -rn '/\*\*' sales/src/test/java/com/digalco/erp/sales/note/infrastructure               → vacío
grep -rn 'org.springframework\|jakarta.persistence' sales/.../sales/note/application        → vacío
```

### TDD evidence (RED observado por el writer)

| Unidad | Rojo observado | Motivo |
|---|---|---|
| Slice `@WebMvcTest` | `Tests run: 8, Failures: 7, Errors: 0` | los 7 tests nuevos fallaban por aserción: `Status expected:<200/409/422/400> but was:<403>` — `/api/sales-notes/**` caía en `anyRequest().denyAll()` |

El rojo se observa **por aserción**, nunca por error de compilación: la firma pública del
controller se creó antes del primer test. El único test en verde en ese punto fue
`missingToken_returns401` (el `denyAll()` también produce 401 sin token).

### Desviaciones respecto al enunciado original

1. **`SalesNoteTestApplication` escanea `com.digalco.erp.sales.note.application`, no el paquete
   del controller.** Si se escanease el paquete del controller, `WebMvcTypeExcludeFilter` lo
   registraría **una segunda vez** (es un `@Controller`, así que pasa el filtro) junto al `@Bean`
   explícito del `TestConfiguration` → definición duplicada. Excluirlo deja una sola
   registración: el `@Bean`, que ignora el `@ConditionalOnBean` de la clase.
2. **Se importa la `SecurityConfig` de `shared` en la slice** (junto con
   `SwaggerUserDetailsService`), en lugar de desactivar la seguridad con `addFilters = false`.
   Así el slice ejercita el `TokenAuthFilter` real y la whitelist nueva, y el 401 es un hecho
   verificado y no una config de test.
3. **Se importa `io.swagger.v3.oas.annotations.media.Schema` en la capa `application`** (en
   `SalesNoteSyncResult`). Es el mismo SpringDoc que ya usan `SalesNoteDto` y sus sub-records en
   esa capa; el guard `ApplicationLayerDependencyTest` sigue en verde (6/6).
4. **El `@ApiResponses` no declara 500.** Los cinco statuses son los que produce el código: un
   fallo inesperado (excepción del gateway) sale por el 500 por defecto de Spring, sin
   documentar — igual que el `TechnicalError → 503` de los módulos hermanos, que aquí no existe
   porque el caso de uso de `sales` no envuelve en `Result`.

## Progress

- 2026-10-29: documento creado.
- 2026-10-29: T2–T5 implementados (ruta **delegated direct**: un escritor acotado con superficie
  de edición cerrada) y verificados por el padre (`./mvnw -pl sales -am test` → 313/0).
- 2026-10-29: T6 cerrado — revisión del diff completa por el padre; corregido un bloque Javadoc en
  `SalesNoteTestApplication` que violaba AGENTS.md §3 ("no Javadoc"). Sin commit: el árbol de
  trabajo queda con los cambios prepared y el commit es del owner (AGENTS.md §9).

## Next step

1. Owner: commit de work unit en `feature/sales-note-sync-controller` (no se ha hecho ningún
   commit; AGENTS.md §9).
2. Adaptador Wingest del albarán (`sales/note/infrastructure/erp/wingest/adapter/`): hasta que
   exista, el endpoint y el bean del caso de uso siguen dormidos por `@ConditionalOnBean`.
3. Owner: confirmar la decisión 3 (409 para "ya facturado") frente a 422.
4. RF-7b / RF-7c: validación de borrado y borrado del albarán en el ERP externo.

## Relevant files

- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/http/controller/SalesNoteSyncController.java`
  — nuevo: endpoint HTTP de RF-7.
- `sales/src/main/java/com/digalco/erp/sales/note/application/usecase/SalesNoteSyncResult.java`
  — cuerpo de la respuesta 200.
- `sales/src/main/java/com/digalco/erp/sales/note/application/usecase/SyncSalesNoteUseCase.java`
  — caso de uso orquestado por el controller (no se toca).
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/security/SecurityConfig.java`
  — una línea: whitelist de `/api/sales-notes/**`.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/http/controller/CustomerController.java`
  — patrón a espejar (anotaciones, log saneado, cuerpo de error).
