---
id: purchase-canonical-dto
module: purchase
title: "Unificar el payload del albarán de compra en un único DTO canónico (PurchaseNoteDto)"
status: closed
updated: 2026-11-17
rf: RF-8, RF-8d
---

# Tracking: unificación del payload del albarán de compra en un único DTO canónico

> **Scope:** `purchase/src/main/java/com/digalco/erp/purchase/application/dto/`,
> `purchase/src/main/java/com/digalco/erp/purchase/application/mapper/`,
> `purchase/src/main/java/com/digalco/erp/purchase/application/usecase/`,
> `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/http/` (+ sus tests),
> `docs/architecture/adr/`, `docs/design/purchases/`.
> **Reference:** ADR-063 (paridad compra–venta), ADR-035 (respuesta rehidratada),
> ADR-007 §7 (doble vía de construcción), ADR-045 §2.10 (auditoría con bypass),
> ADR-050/ADR-058 (contrato HTTP canónico), ADR-060 (vocabulario de mappers),
> `odd/tasks/task-07-purchase-payload-command-unification.md` (unificación Sync/Audit).
> **Out of scope:** el JSON publicado con Datom (nombres de propiedad y reglas de validación),
> el dominio del albarán de compra (`domain/`), el motor de auditoría de `shared/application/audit/`,
> los endpoints de borrado y por lotes más allá del tipo de sus notas.

## Objective

Que el albarán de compra tenga **un solo tipo de payload**, `PurchaseNoteDto`
(`purchase.application.dto`), con el patrón exacto de `SalesNoteDto` (`sales`): el mismo tipo
es el cuerpo de la petición de sincronización y de auditoría **y** el cuerpo de la respuesta
rehidratada, y un solo mapper bidireccional lo traduce.

## Problem

`purchase` es el único módulo del bridge con **tres** tipos para el mismo documento:

| Tipo | Paquete | Papel |
|---|---|---|
| `PurchaseNoteRequest` (+ `PurchaseNoteLineRequest`) | `purchase/infrastructure/http/dto/` | petición HTTP (validación + Swagger) |
| `PurchaseNoteCommand` | `purchase/application/dto/` | payload de entrada ya traducido |
| `PurchaseNoteDto` | `purchase/application/dto/` | respuesta rehidratada |

`SalesNoteDto` (`sales/note/application/dto/`) resuelve el mismo problema con **un** tipo y
**un** mapper (`SalesNoteDtoMapper.toDomain` / `toDto`); `customer` y `provider` usan
`CustomerDto` y `ProviderDto` igual. El coste de la escalera de compra es triple: cada campo
nuevo hay que añadirlo en tres sitios (tres veces el nombre de la propiedad JSON, tres veces
la regla de validación, tres veces la traducción), y basta con olvidar uno para que la
sincronización, la auditoría y la respuesta diverjan en silencio.

## Why

- **Paridad (ADR-063).** ADR-063 declara la paridad estructural entre compra y venta. La
  frontera HTTP de compra la rompe: `sales` expone su DTO de aplicación en el cable,
  `purchase` expone un DTO de infraestructura con un command intermedio.
- **DRY (TASK-07 y TASK-31 de la auditoría SOLID & DRY).** TASK-07 ya cerró la duplicación
  * Sync ↔ Audit; esta tarea cierra la duplicación * HTTP ↔ aplicación ↔ respuesta.
- **Una sola dirección de traducción.** Con un tipo, el mapper tiene dos métodos
  (`toDomain`, `toDto`) y no tres traducciones que mantener sincronizadas.

## Design decisions

1. **Un tipo canónico: `PurchaseNoteDto`** en `purchase.application.dto`, con los registros
   anidados dentro (como hoy), que incorpora **las anotaciones de validación declarativa**
   (`@NotNull`, `@NotBlank`, `@Valid`) y los `@Schema` que hoy viven en `PurchaseNoteRequest`.
   Los **nombres de propiedad JSON no cambian** y las **reglas de validación HTTP no cambian**
   (un payload inválido sigue siendo 400 por `MethodArgumentNotValidException`).

2. **El tipo sirve en las dos direcciones.** Como en `sales`, el mismo record es el
   `@Valid @RequestBody` de `/sync` y `/audit` y la respuesta 200 rehidratada. Los campos que
   el read path rehidrata como ausentes (`warrantyDays`, `batches`, `numberOfPayments`,
   `provider.tradeName`) siguen siendo opcionales en la petición y `null`/vacíos en la
   respuesta: las restricciones sólo se evalúan cuando el tipo entra por `@Valid`.

3. **`shippingDetails.carrier.code` se unifica como `Integer`** (paridad con
   `SalesNoteCarrierDto.code`). El contrato publicado lo documenta como *texto* en la petición
   y *entero* en la respuesta; con un tipo único no caben las dos formas, y se elige la del
   read path. Jackson 3 mantiene la coerción de escalares (`MapperFeature
   .ALLOW_COERCION_OF_SCALARS` activo), así que el payload actual de Datom (`"code": "7"`)
   sigue deserializando igual. El texto de `docs/design/purchases/purchase-note-postman-payloads.md`
   §2.1 se actualiza con esta decisión.

4. **`paymentMethod.numberOfPayments` se publica pero no se escribe.** El campo existe en el
   DTO único porque la respuesta lo rehidrata (ADR-063 §3.3: la columna de compra es `NUMVEN`,
   con la semántica pendiente de confirmación del owner, §5.3). El **camino de escritura lo
   ignora**, igual que hoy: el `PurchaseNoteRequest` actual no podía enviarlo.

5. **Un solo mapper: `PurchaseNoteDtoMapper`** (`purchase.application.mapper`) con
   `toDomain(PurchaseNoteDto, Construction)` y `toDto(PurchaseNote)`. El enum
   `Construction { VALIDATED, BYPASS }` (ADR-007 §7) **se conserva**: el sync valida y la
   auditoría construye por bypass. `PurchaseNoteCommandMapper` se borra; su lógica se traslada
   al mapper canónico, leyendo ahora los campos nullable del DTO (guardas explícitas con
   `InvalidPurchaseNoteException` en lugar de NPE).

6. **La política la declara el caso de uso dueño del flujo**, como hoy:
   `SyncPurchaseNoteUseCase` → `VALIDATED`; `AuditPurchaseNoteUseCase` y
   `AuditPurchaseNoteBatchUseCase` → `BYPASS`.

7. **El mapper es un bean de la capacidad**, como en `sales`
   (`SalesNoteConfiguration.salesNoteDtoMapper()`): se inyecta en los tres casos de uso.

## Scope (autorizado)

**Nuevo / reescrito en `purchase/`:**
- `purchase/.../application/dto/PurchaseNoteDto.java` (canónico, con validación + `@Schema`)
- `purchase/.../application/mapper/PurchaseNoteDtoMapper.java` (canónico, con `Construction`)
- `purchase/.../application/dto/AuditPurchaseNoteBatchCommand.java` (`notes: List<PurchaseNoteDto>`)
- `purchase/.../application/usecase/SyncPurchaseNoteUseCase.java`
- `purchase/.../application/usecase/AuditPurchaseNoteUseCase.java`
- `purchase/.../application/usecase/AuditPurchaseNoteBatchUseCase.java`
- `purchase/.../infrastructure/http/controller/PurchaseNoteSyncController.java`
- `purchase/.../infrastructure/http/controller/PurchaseNoteAuditController.java`
- `purchase/.../infrastructure/http/dto/AuditPurchaseNoteBatchRequest.java`
- `purchase/.../infrastructure/config/PurchaseNoteAuditConfiguration.java`

**Se borran:**
- `purchase/.../application/dto/PurchaseNoteCommand.java`
- `purchase/.../application/mapper/PurchaseNoteCommandMapper.java`
- `purchase/.../infrastructure/http/dto/PurchaseNoteRequest.java`
- `purchase/.../infrastructure/http/dto/PurchaseNoteLineRequest.java`

**Documentación:**
- `docs/architecture/adr/ADR-067-*.md` (nuevo) + notas en ADR-045 y ADR-063
- `docs/design/purchases/*.md` y `*.svg` que citen los tipos borrados

## Checklist

- [x] T-01 DTO canónico `PurchaseNoteDto` con validación + `@Schema` (mismos nombres JSON)
- [x] T-02 Mapper canónico `PurchaseNoteDtoMapper` con `Construction { VALIDATED, BYPASS }`
- [x] T-03 Casos de uso y controllers migrados al DTO único
- [x] T-04 Borrado de `PurchaseNoteRequest`, `PurchaseNoteLineRequest`, `PurchaseNoteCommand`,
      `PurchaseNoteCommandMapper`
- [x] T-05 Tests de `purchase/` migrados (unitarios, slice e IT)
- [x] T-06 ADR-067 + notas en ADR-045/ADR-063 (y ajustes de referencia en ADR-007, ADR-061, ADR-062)
- [x] T-07 `docs/design/purchases/` actualizado (md + svg) y `docs/design/README.md`
- [x] T-08 Verificación: `./mvnw -pl purchase test` y `./mvnw -pl purchase verify`

## Acceptance criteria

1. `grep -rn "PurchaseNoteRequest\|PurchaseNoteCommand\|PurchaseNoteCommandMapper\|PurchaseNoteLineRequest"`
   sobre `purchase/src` → sin resultados.
2. El JSON de la petición y de la respuesta conserva **los mismos nombres de propiedad** y las
   **mismas reglas de validación** que antes del cambio (400 `validation` para el payload
   inválido, 422/409/404/503 intactos).
3. `PurchaseNoteDtoMapper` expone exactamente `toDomain(PurchaseNoteDto, Construction)` y
   `toDto(PurchaseNote)`, y el enum `Construction` conserva `VALIDATED` y `BYPASS`.
4. La auditoría sigue construyendo el agregado por bypass (una base imponible inconsistente se
   **reporta**, no se rechaza) y el sync sigue rechazándola (422 `validation`).
5. `./mvnw -pl purchase test` en verde; `./mvnw -pl purchase verify` en verde (requiere Docker).
6. Sin commit: el trabajo queda en el working tree a la espera de la autorización explícita del
   usuario (AGENTS.md §9).

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl purchase test
./mvnw -pl purchase verify
```

## Progress

- [x] T-00 Mapeo de los tres tipos y de sus consumidores; decisión de unificación tomada.
- [x] T-01 `PurchaseNoteDto` canónico: anotaciones de validación del `PurchaseNoteRequest`
      incorporadas, `@Schema` conservados, `carrier.code` unificado como `Integer`.
- [x] T-02 `PurchaseNoteDtoMapper` canónico: `toDomain(dto, Construction)` + `toDto(note)`; el
      `Construction` de ADR-007 §7 se conserva y el write path ignora `numberOfPayments`.
- [x] T-03 `SyncPurchaseNoteUseCase`, `AuditPurchaseNoteUseCase` y `AuditPurchaseNoteBatchUseCase`
      reciben `PurchaseNoteDto`; los controllers de sync y audit lo reciben por `@Valid`; el
      mapper es un bean de la capacidad inyectado en los tres casos de uso.
- [x] T-04 Los cuatro tipos borrados; `grep` sin resultados en `purchase/src` (sólo queda
      `DeletePurchaseNoteCommand`, que es otro flujo).
- [x] T-05 Tests migrados: `PurchaseNoteDtoFixtures` (antes `PurchaseNoteCommandFixtures`),
      `PurchaseNoteCommandMapperTest` fusionado en `PurchaseNoteDtoMapperTest`, y migrados los
      casos de uso, el ciclo de vida y los tres controllers. Dos tests de regresión nuevos:
      el código de transportista enviado **como texto** no se rechaza con 400, y el write path
      ignora `paymentMethod.numberOfPayments`.
- [x] T-06 [ADR-067](../../docs/architecture/adr/ADR-067-payload-canonico-albaran-compra-dto-unico.md)
      creado; notas de enmienda en ADR-045 y ADR-063; referencias al nombre del tipo ajustadas
      en ADR-007 (§7), ADR-061 y ADR-062.
- [x] T-07 `docs/design/purchases/` actualizado: los cuatro `.md` y los dos `.svg` de los
      use cases (sync y audit), con los dos cajas de mapper fusionadas en una sola.
- [x] T-08 Verificación en verde (evidencia abajo).

## Evidencia

**Verificación (observada por el orquestador):**

```
$ ./mvnw -pl purchase test
[INFO] Tests run: 402, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS

$ ./mvnw -pl purchase verify
[INFO] Tests run: 402, Failures: 0, Errors: 0, Skipped: 0
[INFO] Tests run: 21, Failures: 0, Errors: 0, Skipped: 0     (ITs contra SQL Server real)
[INFO] BUILD SUCCESS

$ ./mvnw test                    (reactor completo, 9 módulos)
[INFO] BUILD SUCCESS
```

**Criterios de aceptación comprobados:**

```
$ grep -rn "PurchaseNoteRequest\|PurchaseNoteCommandMapper\|PurchaseNoteLineRequest" purchase/src
exit=1   (sin resultados)

$ grep -rn "PurchaseNoteCommand\b" purchase/src
→ sólo DeletePurchaseNoteCommand (flujo de borrado, fuera de alcance)

$ xmllint --noout docs/design/purchases/sync-purchase-note-usecase-ports.svg \
                      docs/design/purchases/audit-purchase-notes-usecase-ports.svg
exit=0
```

**Comportamiento observable preservado:**

- El sync sigue rechazando con 422 `validation` una base imponible que no cuadra con la suma de
  las líneas; la auditoría sigue tolerándola y la **reporta** como discrepancia (`BYPASS`).
- Un payload malformado sigue siendo 400 por `MethodArgumentNotValidException`: las reglas de
  validación del `PurchaseNoteRequest` están ahora en el DTO canónico, sin cambios.
- La respuesta de la sincronización conserva los mismos nombres de propiedad; el único cambio
  de **tipo** es `shippingDetails.carrier.code`, que pasa a entero (el texto que envía Datom
  sigue aceptándose por la coerción de Jackson 3).

## Next step

Revisión del owner y, con su autorización explícita, el commit del trabajo (AGENTS.md §9: el
agente no hace commit por su cuenta). Queda pendiente la **regeneración del cliente de Datom**
contra el documento OpenAPI nuevo (el tipo de `carrier.code` y la propiedad opcional
`numberOfPayments`), que es una tarea de integración fuera de este repositorio.

Sin commit: el trabajo queda en el working tree a la espera de revisión y de la autorización
explícita del usuario para `git commit` (AGENTS.md §9).
