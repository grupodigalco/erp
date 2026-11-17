# ADR-067: Payload canónico del albarán de compra — un único `PurchaseNoteDto`

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-17 |
| **Alcance** | `purchase/`: el payload del albarán de compra pasa de **tres** tipos (`PurchaseNoteRequest` + `PurchaseNoteLineRequest` en `infrastructure/http/dto/`, `PurchaseNoteCommand` en `application/dto/`, `PurchaseNoteDto` en `application/dto/`) a **uno** (`PurchaseNoteDto`), con un único mapper (`PurchaseNoteDtoMapper`) y los casos de uso y controllers de sincronización y auditoría recibiendo y devolviendo ese tipo. |
| **Modifica** | No modifica ADR-001 a ADR-066. **Enmienda ADR-045** (§2.10 y su nota: el comando canónico pasa a ser el DTO canónico) y **ADR-063** (§3.3: la divergencia del contrato de petición de compra). |
| **Decisiones relacionadas** | [ADR-007](./ADR-007-two-path-vo-construction.md) (§7, doble vía de construcción); [ADR-035](./ADR-035-respuesta-sincronizacion-albaran-rehidratado.md) (respuesta rehidratada); [ADR-045](./ADR-045-auditoria-consistencia-albaran-compra-wingest.md); [ADR-050](./ADR-050-http-error-contract-standardization.md); [ADR-058](./ADR-058-taxonomia-canonica-de-excepciones-y-contrato-http-global.md); [ADR-060](./ADR-060-convencion-nombres-mappers-y-traductores.md); [ADR-061](./ADR-061-contrato-fechas-en-formato-espanol-en-el-borde-rest.md); [ADR-063](./ADR-063-paridad-estructural-y-de-reglas-de-negocio-albaran-compra-ventas.md) |
| **Tracking** | [`odd/tasks/purchase-canonical-dto.md`](../../../odd/tasks/purchase-canonical-dto.md) |

---

## 1. Contexto

`purchase` era el **único** módulo del bridge con tres tipos para el mismo documento:

| Tipo | Paquete | Papel |
|---|---|---|
| `PurchaseNoteRequest` (+ `PurchaseNoteLineRequest`) | `purchase/infrastructure/http/dto/` | petición HTTP: validación declarativa + Swagger |
| `PurchaseNoteCommand` | `purchase/application/dto/` | payload de entrada ya traducido a la capa de aplicación |
| `PurchaseNoteDto` | `purchase/application/dto/` | respuesta rehidratada del albarán |

Los otros tres módulos de negocio resuelven lo mismo con **un** tipo: `SalesNoteDto`
(`sales/note/application/dto/`, ADR-063 y ADR-035) es a la vez el cuerpo de la petición de
sincronización y de auditoría y la respuesta rehidratada, y `CustomerDto` / `ProviderDto`
(`customer/`, `provider/`) son el cuerpo de entrada y de salida de su endpoint.

La duplicación de compra era **accidental y heredada**: `odd/tasks/task-07-purchase-payload-command-unification.md`
(TASK-07 de la auditoría SOLID & DRY) ya había cerrado la duplicación *sync ↔ auditoría*
(los pares `SyncPurchaseNote*` / `AuditPurchaseNote*`), pero dejó viva la escalera
*HTTP → aplicación → respuesta*: tres tipos con la misma forma de campo, tres traducciones
(`Request.toCommand()`, `PurchaseNoteCommandMapper.toDomain`, `PurchaseNoteDtoMapper.toDto`) y
tres sitios donde añadir un campo nuevo.

El coste no era teórico: cada campo nuevo del contrato con Datom había que replicarlo en los
tres tipos (mismo nombre de propiedad JSON, misma regla de validación, misma traducción), y
bastaba con olvidar uno para que la sincronización, la auditoría y la respuesta divergieran en
silencio. La paridad estructural que **ADR-063** declara entre compra y venta quedaba rota
justo en la frontera HTTP.

### 1.1 Las dos divergencias que el tipo único tiene que resolver

Al dejar de existir un tipo de petición y uno de respuesta, dos campos que hoy viajan con
formas **distintas según la dirección** tienen que elegir una:

1. **`shippingDetails.carrier.code`** — el contrato publicado lo documenta como **texto** en la
   petición (`"7"`) y **entero** en la respuesta (`7`); `sales` usa entero en las dos
   direcciones (`SalesNoteCarrierDto.code`).
2. **`paymentMethod.numberOfPayments`** — el contrato de **petición** de compra no lo publica
   (ADR-063 §3.3: la columna de compra es `NUMVEN`, no `NUMPAG`, y su semántica está pendiente
   de confirmación del owner, ADR-063 §5.3), pero la **respuesta** sí lo rehidrata.

## 2. Decisión

**El albarán de compra tiene un único tipo de payload: `PurchaseNoteDto`**, en
`com.digalco.erp.purchase.application.dto`, con el patrón exacto de `SalesNoteDto`.

### 2.1 El tipo canónico

`PurchaseNoteDto` incorpora **las anotaciones de validación declarativa** (`@NotNull`,
`@NotBlank`, `@Valid`) que vivían en `PurchaseNoteRequest`, junto con los `@Schema` que ya
tenía. El mismo record es:

- el `@Valid @RequestBody` de `POST /api/purchase-notes/sync` y de `POST /api/purchase-notes/audit`,
- el elemento de `notes` en `POST /api/purchase-notes/audit/batch`,
- el cuerpo de la respuesta 200 de la sincronización (el albarán rehidratado, ADR-035).

Las restricciones sólo se evalúan cuando el tipo entra por `@Valid`: los campos que el read
path rehidrata como ausentes (`warrantyDays`, `batches`, `numberOfPayments`,
`provider.tradeName`) siguen siendo opcionales en la petición y `null` / vacíos en la
respuesta. Las anotaciones de Bean Validation en la capa de aplicación están permitidas por
el guard del build (`LayerDependencyScanner.APPLICATION_FRAMEWORK_PACKAGES` sólo prohíbe
`org.springframework.` y `jakarta.persistence.`).

### 2.2 El mapper canónico

`PurchaseNoteDtoMapper` (`purchase/application/mapper/`) es el **único** mapper del albarán:

- `toDomain(PurchaseNoteDto dto, Construction construction)` — el agregado, por la vía validada
  o por bypass;
- `toDto(PurchaseNote note)` — el albarán rehidratado.

El enum `Construction { VALIDATED, BYPASS }` **se conserva** (ADR-007 §7): la sincronización
rechaza un albarán cuyos invariantes no se cumplen (422 `validation`) y la auditoría **reporta**
esa misma discrepancia en lugar de rechazar el payload. La política la declara el caso de uso
dueño del flujo, como antes: `SyncPurchaseNoteUseCase` → `VALIDATED`;
`AuditPurchaseNoteUseCase` y `AuditPurchaseNoteBatchUseCase` → `BYPASS`.

El mapper es un bean de la capacidad (como `SalesNoteDtoMapper` en `sales`) y lo inyectan los
tres casos de uso.

Como el DTO expone `Integer` en lugar de los primitivos del command, el mapper **guarda los
nulos explícitamente** con `InvalidPurchaseNoteException` (payload malformado, 400) en lugar de
dejar un `NullPointerException`.

### 2.3 Las dos divergencias, resueltas

1. **`shippingDetails.carrier.code` pasa a ser `Integer`** (paridad con `SalesNoteCarrierDto`).
   El JSON de Datom **no cambia**: Jackson 3 mantiene la coerción de escalares activa por
   defecto (`MapperFeature.ALLOW_COERCION_OF_SCALARS`), así que el payload actual `"code": "7"`
   se deserializa igual. Lo que cambia es el **esquema OpenAPI** de esa propiedad (de `string` a
   `integer`) y el tipo del valor en la respuesta, que ya era entero.
2. **`paymentMethod.numberOfPayments` se publica como propiedad opcional de la petición, pero el
   camino de escritura la ignora**: el dominio se construye con `numberOfPayments == null`, que es
   exactamente el comportamiento actual (el `PurchaseNoteRequest` anterior no podía enviarlo).
   El campo existe en el DTO porque la respuesta lo rehidrata (ADR-063 §3.3 y §5.3).

### 2.4 Lo que se borra

`PurchaseNoteRequest`, `PurchaseNoteLineRequest`, `PurchaseNoteCommand` y
`PurchaseNoteCommandMapper` desaparecen. No hay command intermedio: el DTO es el contrato.

## 3. Enmiendas

- **ADR-045 §2.10 y su nota (2026-11-09)**: el "command canónico" que aquella nota nombraba
  (`PurchaseNoteCommand`) ya no existe; el payload canónico es ahora `PurchaseNoteDto`, y la
  doble vía de construcción sigue expresándose con `PurchaseNoteDtoMapper.Construction`.
- **ADR-063 §3.3**: la fila *"El contrato de **petición** de `paymentMethod` **no** lleva
  `numberOfPayments`"* se sustituye por la regla vigente: el DTO único publica el campo como
  opcional y el camino de escritura lo ignora (§5.3 mantiene la semántica de `NUMVEN` pendiente).
  La paridad compra–venta que ADR-063 declara queda ahora también en la frontera HTTP: un
  tipo, un mapper, dos direcciones.

## 4. Consecuencias

### Positivas

1. **Un solo tipo y un solo mapper** para el albarán de compra: añadir un campo al contrato con
   Datom es una edición en un sitio, no en tres.
2. **La paridad compra–venta de ADR-063 es real en la frontera HTTP**, no sólo en el dominio:
   `purchase` y `sales` exponen el mismo patrón (DTO de aplicación en el cable, mapper
   bidireccional, caso de uso dueño del flujo).
3. **El contrato JSON no cambia** en nombres de propiedad ni en reglas de validación: un payload
   inválido sigue siendo 400, y 409 / 404 / 422 / 503 no se mueven.
4. La escalera de traducción desaparece: no hay una copia de la forma del payload en la capa de
   aplicación que pueda divergir de la del cable.

### Negativas

1. **El tipo de `shippingDetails.carrier.code` en la petición pasa a ser entero** en el esquema
   OpenAPI. El payload real de Datom sigue funcionando (coerción de Jackson), pero el cliente
   generado a partir del documento OpenAPI verá `integer` donde antes veía `string`: hay que
   regenerar el cliente y confirmar que la comparación con el contrato publicado no rompe.
2. El DTO de aplicación **carga** las anotaciones de validación y de OpenAPI. Es el precio de
   la paridad con `sales` (que ya lo paga) y lo permite el guard del build.
3. `numberOfPayments` es una propiedad que la petición acepta y el write path descarta. Es
   deliberado (ADR-063 §5.3) y está documentado en el propio mapper, pero es una asimetría que
   un lector tiene que conocer.

## 5. Alternativas descartadas

1. **Mantener los tres tipos** (`Request` + `Command` + `Dto`). Rechazada: es el estado que
   esta ADR elimina; la duplicación accidental es exactamente el tipo de deuda que TASK-07 ya
   destapó en el par sync/auditoría.
2. **Mover el DTO de respuesta a `infrastructure/http/dto/`** para no mezclar wire y aplicación.
   Rechazada: rompe la paridad con `sales`, `customer` y `provider`, que exponen su DTO de
   aplicación en el cable, y no aporta nada: el mapper sigue siendo el traductor.
3. **Mantener `carrier.code` como texto** y cambiar la respuesta a texto. Rechazada: el entero es
   la forma publicada de la respuesta y la de `sales`; cambiarlo rompe al consumidor que ya
   parsea la respuesta.
4. **Publicar `numberOfPayments` en el write path** (paridad plena con `sales`). Rechazada: la
   semántica de `NUMVEN` sigue pendiente de confirmación del owner (ADR-063 §5.3); escribir una
   columna sin semántica confirmada es un cambio de comportamiento, no un refactor.

## 6. Verificación

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl purchase test     # 402 tests, 0 fallos
./mvnw -pl purchase verify   # 402 tests + 21 ITs contra SQL Server real, 0 fallos
```

Criterios de aceptación comprobados:

- `grep -rn "PurchaseNoteRequest\|PurchaseNoteCommand\b\|PurchaseNoteCommandMapper\|PurchaseNoteLineRequest" purchase/src`
  → sin resultados (sólo queda `DeletePurchaseNoteCommand`, que es otro flujo).
- `PurchaseNoteDtoMapper` expone exactamente `toDomain(PurchaseNoteDto, Construction)` y
  `toDto(PurchaseNote)`, con `Construction { VALIDATED, BYPASS }`.
- El sync sigue rechazando (422 `validation`) una base imponible que no cuadra con la suma de las
  líneas; la auditoría sigue **reportándola** como discrepancia.
- La suite de `purchase/` en verde: 402 tests unitarios/slice y 21 tests de integración contra
  el contenedor SQL Server real.

## 7. Seguimiento

1. **Regenerar el cliente de Datom** contra el documento OpenAPI nuevo y confirmar que el
   `carrier.code` entero y la propiedad opcional `numberOfPayments` no rompen la comparación con
   el contrato publicado (tarea de integración, fuera de este repositorio).
2. Cuando el owner confirme la semántica de `NUMVEN` (ADR-063 §5.3), revisar si el write path
   debe publicar `numberOfPayments` y cerrar la asimetría de §4.3.
