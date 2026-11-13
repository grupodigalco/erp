---
id: task-10-sync-not-found-removal
module: transversal
title: "TASK-10: retirar la variante NotFound inalcanzable y el 404 falso de los endpoints de sincronización"
status: closed
updated: 2026-11-09
rf: RF-4, RF-5, RF-6
---

# Tracking: TASK-10 — la variante `NotFound` que nadie produce y el 404 que nunca ocurre

> **Scope:** `catalog/.../application/usecase/ProductSyncError.java`,
> `customer/.../application/usecase/CustomerSyncError.java`,
> `provider/.../application/usecase/ProviderSyncError.java`,
> los tres controllers de sincronización (`ProductController`, `CustomerController`,
> `ProviderController`) y sus tests de controller.
> **Reference:** auditoría SOLID & DRY (TASK-10), LSP (una variante que nadie produce no
> pertenece al contrato cerrado), `swagger-contracts` §3 (diagnóstico 3: `@ApiResponses`
> debe declarar *todas* las ramas del `Result<T, E>` — y sólo ésas).
> **Out of scope:** `PurchaseNoteDeleteError.NotFound` y `SalesNoteNotFoundException`, que
> **sí** son alcanzables (404 real de los endpoints DELETE, ADR-036 / ADR-044).

## Objective

Que el contrato público de los tres endpoints de sincronización (catalog, customer,
provider) declare **exactamente** las respuestas que el sistema puede producir.

## Problem

Los tres endpoints de sincronización son **upserts**: la nota no puede "no existir" porque
la fila no puede "no existir" porque se crea. El error sellado lo dice así:

```java
public sealed interface CustomerSyncError
        permits CustomerSyncError.NotFound,
                CustomerSyncError.ValidationError,
                CustomerSyncError.TechnicalError {
    record NotFound() implements CustomerSyncError { }
    ...
}
```

Y, sin embargo:

| # | Hecho | Evidencia |
|---|---|---|
| 1 | **Ningún productor construye `NotFound()`** | `grep "new .*SyncError.NotFound"` sobre `catalog/`, `customer/`, `provider/` → sólo los **tests**. Los producers (`SyncProductUseCaseImpl`, `SyncCustomerUseCaseImpl`, `SyncProviderUseCaseImpl`) sólo emiten `ValidationError` y `TechnicalError`. |
| 2 | Los controllers tienen una **rama defensiva muerta** | `ProductController:66`, `CustomerController:66`, `ProviderController:66` — `case XSyncError.NotFound n -> ResponseEntity.notFound().build();` |
| 3 | OpenAPI **publica un 404 imposible** | `@ApiResponse(responseCode = "404", ...)` en `ProductController:48`, `CustomerController:48`, `ProviderController:48` |

El resultado es un **contrato público que miente**: Datom genera su cliente tipado desde
`/v3/api-docs` y ve un 404 que el bridge nunca emite, y el que emite para un 404 real
(el borrado de albaranes) usa otro cuerpo y otro código de error. El mismo status code,
dos contratos distintos.

Además, la rama muerta devuelve `ResponseEntity.notFound().build()` — **cuerpo vacío** —
mientras que la rama viva de al lado devuelve un mapa `{error, message}`. El 404 falso es
además el único 404 sin cuerpo de todo el bridge.

## Why

- **LSP / dominio cerrado**: un `sealed interface` es la enumeración de los errores que el
  caso de uso puede devolver. Una variante que ningún productor puede construir es ruido
  de contrato: obliga a cada consumidor (controller, test, mapper) a cubrir un caso
  imposible.
- **OpenAPI es un contrato vivo** (`swagger-contracts` §Core Principle). Un 404 publicado
  que nunca ocurre es peor que un 404 no publicado: el cliente de Datom genera una rama
  de reintento para un error que no existe.
- **DRY**: la rama muerta es, por definición, código que nunca se ejecuta y que nadie
  puede probar de verdad (los tests que la cubren construyen el error a mano).

## Design decisions

1. **Se elimina la variante `NotFound()`** de los tres errores sellados, y se retira del
   `permits` la cláusula. Los tres quedan con dos variantes: `ValidationError` y
   `TechnicalError`.

2. **Se elimina la rama muerta del `switch`** de los tres controllers. El `switch` queda
   exhaustivo sobre dos variantes (el compilador lo exige: `sealed` + `switch` con
   expresión).

3. **Se retira el `@ApiResponse(responseCode = "404", ...)`** de los tres endpoints de
   sincronización. Los 404 que quedan en el repositorio son los **reales**:
   `PurchaseNoteDeleteController:53` y `SalesNoteDeleteController:52`.

4. **Se borran los tests que fijaban el 404 falso.** Los tres tests de controller
   (`ProductControllerSyncTest:115`, `CustomerControllerSyncTest:200`,
   `ProviderControllerSyncTest:196`) tienen un caso `@DisplayName("NotFound → 404")` que
   construye la variante a mano. Ese caso desaparece con la variante: un test que
   verifica un estado imposible es un test que ata el contrato a una mentira.

5. **No se toca `PurchaseNoteDeleteError.NotFound` ni `SalesNoteNotFoundException`**: esos
   404 son alcanzables (el albarán no existe en el ERP) y su semántica está fijada por
   ADR-036 §2.6 D6 y ADR-044.

## Scope (autorizado)

**Se modifican:**
- `catalog/.../application/usecase/ProductSyncError.java`
- `customer/.../application/usecase/CustomerSyncError.java`
- `provider/.../application/usecase/ProviderSyncError.java`
- `catalog/.../infrastructure/http/controller/ProductController.java`
- `customer/.../infrastructure/http/controller/CustomerController.java`
- `provider/.../infrastructure/http/controller/ProviderController.java`
- los tres tests de controller de sincronización de catalog, customer y provider.
- `docs/architecture/adr/ADR-050-http-error-contract-standardization.md` (enmienda).

**No se modifican:** los errores sellados de `purchase/`, las excepciones de `sales/`, los
endpoints DELETE, ni los producers de los casos de uso.

## Checklist

- [ ] T-01 Retirar `NotFound()` de los tres errores sellados
- [ ] T-02 Retirar la rama muerta del `switch` de los tres controllers
- [ ] T-03 Retirar el `@ApiResponse(404)` de los tres endpoints de sincronización
- [ ] T-04 Borrar los casos de test del 404 falso
- [ ] T-05 Suites de catalog, customer y provider en verde
- [ ] T-06 ADR-050 enmendada
- [ ] T-07 Feature document en `status: closed` + índice `odd/README.md` actualizado

## Acceptance criteria

1. `grep -rn "NotFound" catalog/src customer/src provider/src --include="*.java"` sobre las
   clases `*SyncError` → sin resultados.
2. `grep -rn 'responseCode = "404"' catalog/src customer/src provider/src` → sin resultados.
3. `grep -rn 'responseCode = "404"' */src/main` → exactamente 2 resultados: los dos
   endpoints DELETE (sales y purchase).
4. Los tres controllers compilan con un `switch` exhaustivo de dos ramas.
5. `./mvnw -pl catalog,customer,provider test` en verde.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl catalog,customer,provider test
```

## Progress

- [x] T-01 Retirada de `NotFound()` de los tres errores sellados (`ProductSyncError`, `CustomerSyncError`, `ProviderSyncError`)
- [x] T-02 Retirada de la rama muerta del `switch` de los tres controllers
- [x] T-03 Retirada del `@ApiResponse(404)` de los tres endpoints de sincronización
- [x] T-04 Borrados los casos de test del 404 falso (`ProductControllerSyncTest`, `CustomerControllerSyncTest`, `ProviderControllerSyncTest`)
- [x] T-05 Suites de catalog, customer y provider en verde
- [x] T-06 ADR-050 creada
- [x] T-07 Feature document en `status: closed` + índice `odd/README.md` actualizado

## Evidencia

**Criterios de aceptación (comprobados sobre el árbol de trabajo):**

```
$ grep -rn "NotFound" catalog/src customer/src provider/src --include="*.java" | grep -i "syncerror"
(sin resultados — los NotFound que quedan son PaymentMethodError.NotFound y
 PostalCodeError.NotFound, de shared/, que son de otro tipo y no se tocan)

$ grep -rn 'responseCode = "404"' catalog/src customer/src provider/src --include="*.java"
(sin resultados)

$ grep -rn 'responseCode = "404"' */src/main --include="*.java"
purchase/.../PurchaseNoteDeleteController.java:53:  @ApiResponse(responseCode = "404", ...)
sales/.../SalesNoteDeleteController.java:51:        @ApiResponse(responseCode = "404", ...)
(exactamente 2: los dos 404 REALES de los endpoints DELETE)
```

**Verificación del reactor completo** (`./mvnw test`):

```
[INFO] Building ERP Bridge Test Support 0.1.0-SNAPSHOT                            [2/9]
[INFO] Tests run: 47, Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Shared 0.1.0-SNAPSHOT                                  [3/9]
[INFO] Tests run: 1074, Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Customer 0.1.0-SNAPSHOT                                [4/9]
[INFO] Tests run: 489, Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Provider 0.1.0-SNAPSHOT                                [5/9]
[INFO] Tests run: 435, Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Catalog 0.1.0-SNAPSHOT                                 [6/9]
[INFO] Tests run: 142, Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Sales 0.1.0-SNAPSHOT                                   [7/9]
[INFO] Tests run: 779, Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Purchase 0.1.0-SNAPSHOT                                [8/9]
[INFO] Tests run: 183, Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge App 0.1.0-SNAPSHOT                                     [9/9]
[INFO] Tests run: 98, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

9 módulos, 3247 tests, 0 fallos, 0 errores.

## Next step

Ninguno para esta tarea. La enmienda de contrato OpenAPI está en
[ADR-050](../../docs/architecture/adr/ADR-050-http-error-contract-standardization.md).

Sin commit: el trabajo queda en el working tree a la espera de la revisión y de la
autorización explícita del usuario para `git commit` (AGENTS.md §9).
