# ADR-050: Retirada del 404 imposible de los endpoints de sincronización

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-09 |
| **Alcance** | Los tres errores sellados de sincronización (`ProductSyncError`, `CustomerSyncError`, `ProviderSyncError`), los tres controllers de sincronización (`ProductController`, `CustomerController`, `ProviderController`) y sus tests. **No toca** los endpoints DELETE de `sales/` y `purchase/`, cuyos 404 son reales (ADR-036 §2.6 D6, ADR-044). |
| **Modifica** | No modifica ADR-001 a ADR-049. |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §2.7, §9 (OpenAPI: el contrato no puede anunciar respuestas que el bridge no emite); [ADR-036](./ADR-036-eliminacion-albaran-venta-wingest.md) §2.6 (el 404 del borrado sí es real) |
| **Tracking** | [`odd/tasks/task-10-sync-not-found-removal.md`](../../../odd/tasks/task-10-sync-not-found-removal.md) |

> **Esta ADR se amplía con TASK-11.** El lote 2 de la auditoría SOLID & DRY también
> estandariza el cuerpo de error del bridge (`ErrorResponse`) y la política 400/422. Esa
> parte se añade a esta misma ADR en su commit correspondiente.

---

## 1. Contexto

Los endpoints de sincronización de `catalog`, `customer` y `provider` son **upserts**: la
fila no puede "no existir" porque se crea. Sus errores sellados declaraban, aun así, una
variante `NotFound()` que **ningún productor construía** — sólo los tests, que la fabricaban
a mano:

```java
public sealed interface CustomerSyncError
        permits CustomerSyncError.NotFound,          // ← nadie lo produce
                CustomerSyncError.ValidationError,
                CustomerSyncError.TechnicalError { }
```

Esa variante producía tres consecuencias:

1. Una rama de `switch` muerta en cada controller
   (`case NotFound n -> ResponseEntity.notFound().build();`).
2. Un `@ApiResponse(responseCode = "404", ...)` en el OpenAPI que Datom consume para generar
   su cliente: una rama de reintento para un error que no existe.
3. El único 404 **sin cuerpo** de todo el bridge, en un endpoint que nunca lo emitía.

## 2. Decisión

1. **Se elimina la variante `NotFound()`** de `ProductSyncError`, `CustomerSyncError` y
   `ProviderSyncError`, y se retira del `permits` la cláusula que la declaraba. Quedan dos
   variantes: `ValidationError(String)` y `TechnicalError(String)`.
2. **Se elimina la rama muerta del `switch`** de los tres controllers. El `switch` queda
   exhaustivo sobre dos variantes (el compilador lo exige: `sealed` + `switch` con
   expresión).
3. **Se retira el `@ApiResponse(responseCode = "404", ...)`** de los tres endpoints de
   sincronización. Los 404 que quedan en el repositorio son los **reales**:
   `PurchaseNoteDeleteController` y `SalesNoteDeleteController`.
4. **Se borran los tests que fijaban el 404 falso.** Un test que verifica un estado
   imposible es un test que ata el contrato a una mentira; el hueco lo cubre un caso nuevo
   que afirma que el endpoint de sincronización **nunca** devuelve 404.

## 3. Consecuencias

### Positivas

1. El contrato público declara exactamente las respuestas que el bridge puede producir.
2. El cliente tipado de Datom deja de generar una rama de reintento para un error
   inexistente.
3. Desaparece el único 404 sin cuerpo del bridge.

### Negativas

1. Los tests de controller de los tres módulos cambian: el caso que afirmaba el 404 se
   sustituye por el que afirma el 422 y la ausencia de 404.

## 4. Alternativas descartadas

1. **Dejar `NotFound()` y marcarla como deprecated.** Un `sealed interface` es la
   enumeración de los errores que el caso de uso puede devolver; una variante que nadie
   puede construir obliga a cada consumidor a cubrir un caso imposible.
2. **Sustituirla por un 422 "not found" en el controller.** El 422 ya significa "regla de
   negocio violada"; reutilizarlo para un caso imposible mezcla dos cosas distintas.
3. **Mantener el 404 publicado "por si Datom lo usa".** El OpenAPI describe lo que el
   bridge hace, no lo que el bridge podría llegar a hacer.

## 5. Verificación

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw test
```

Criterios de aceptación comprobados:

- `grep -rn "NotFound" catalog/src customer/src provider/src --include="*.java"` sobre las
  clases `*SyncError` → sin resultados.
- `grep -rn 'responseCode = "404"' */src/main` → exactamente **2** resultados: los dos
  endpoints DELETE (`SalesNoteDeleteController`, `PurchaseNoteDeleteController`).
