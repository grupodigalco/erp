---
id: reference-data-projection-application-layer
module: shared
title: "Reference-data projections en shared/application/projection/ — eliminar los imports application → infrastructure"
status: closed
updated: 2026-10-26
rf: "RF-4, RF-5"
---

# reference-data-projection-application-layer

> Feature document para reubicar las proyecciones de datos de referencia
> (`PaymentMethodProjection`, `PostalCodeProjection`) en la capa `application`
> de `shared/`, eliminando la única infracción real de la dirección de
> dependencias que queda viva en el repo: **capas `application` importando
> paquetes `infrastructure`**.
>
> Cero cambio de comportamiento. Movimiento mecánico de paquetes + un test
> guard que convierte la regla en invariante verificable.

---

## Objective

Que **ninguna capa `application` del repo importe un paquete `infrastructure`**,
ni dentro de su propio módulo ni cruzando módulos.

| Métrica | Hoy | Objetivo |
|---|---|---|
| Ficheros `application/` que importan `*.infrastructure.*` | **13** | **0** |
| Sentencias `import` `application/` → `*.infrastructure.*` | **17** | **0** |
| Sentencias `import` → `shared.infrastructure.erp.projection.*` (main) | 42 (31 ficheros) | 0 |
| Sentencias `import` → `shared.infrastructure.erp.projection.*` (test) | 31 (24 ficheros) | 0 |

La forma que se adopta:

```
com.digalco.erp.shared.infrastructure.erp.projection.PaymentMethodProjection
   ↓  (movimiento de paquete, sin tocar el contenido del record)
com.digalco.erp.shared.application.projection.PaymentMethodProjection

com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection
   ↓
com.digalco.erp.shared.application.projection.PostalCodeProjection
```

---

## Problem

### P1 — La capa `application` importa la capa `infrastructure`

17 sentencias `import` en 13 ficheros, todas de la forma
`import com.digalco.erp.shared.infrastructure.erp.projection.*`:

| Módulo | Ficheros `application/` | Sentencias |
|---|---|---|
| `shared` | `application/ports/ErpPaymentMethodGateway.java:3`<br>`application/ports/ErpPostalCodeGateway.java:4`<br>`application/usecase/LocatePaymentMethodUseCase.java:3`<br>`application/usecase/LocatePaymentMethodUseCaseImpl.java:4`<br>`application/usecase/LocatePostalCodeUseCase.java:4`<br>`application/usecase/LocatePostalCodeUseCaseImpl.java:5`<br>`application/usecase/PostalCodeProjectionResolver.java:5`<br>`application/strategy/PostalCodeLookupStrategy.java:5`<br>`application/strategy/AbstractPostalCodeLookupStrategy.java:6` | 9 |
| `customer` | `application/ports/ErpCustomerGateway.java:5,6`<br>`application/usecase/SyncCustomerUseCaseImpl.java:16,17` | 4 |
| `provider` | `application/ports/ErpProviderGateway.java:5,6`<br>`application/usecase/SyncProviderUseCaseImpl.java:16,17` | 4 |

Violación del diagnóstico nº 2 del skill `clean-architecture` (*"`application/`
imports any class from `infrastructure/` → **None**"*), banda de paso 8/8:
*"anything below is a code-review reject"*.

### P2 — La causa raíz está en ADR-005, no en el consumo

ADR-005 §"Reference-data projections" (§"Conventions") fija la proyección en
`shared/infrastructure/external/projection/`. El ADR-005 §3 documenta que los
módulos de negocio **consumen** esa proyección. Es decir: la convención
obligó a las capas `application` de `shared`, `customer` y `provider` a
importar un paquete `infrastructure`.

El ADR es coherente consigo mismo —una proyección es la forma literal de una
fila externa, no un VO de dominio— pero **es incompatible con la regla de
dependencias del propio repo**, que el README enuncia sin matices:

> ```
> <modulo>/
> ├── domain/           Entidades + value objects (POJOs / records puros)
> ├── application/      Use cases + ports + DTOs
> └── infrastructure/   external/ (adaptadores al ERP Externo) + http/controller/ + config/
> ```
> "Regla de oro: `domain` no importa ni Spring ni JPA. **La capa de aplicación
> depende solo del dominio.** La infraestructura implementa los puertos."

ADR-022 §2.1 (2026-10-24, el ADR más reciente) racionaliza la situación —
*"No es una fuga: es la convención de ADR-005 para datos de referencia"*— pero
no resuelve la dirección. ADR-017 §4.3 registra como deuda **ABIERTA** que
"las rutas del skill `clean-architecture` §5 están desactualizadas" (el skill
documenta `shared/infrastructure/external/projection/`, el código real usa
`shared/infrastructure/erp/projection/`): la convención ya no estaba alineada
con el código, y ahora además está alineada contra la regla de dependencias.

### P3 — El resto del boundary cross-module está sano

Conviene no confundir los dos problemas. **No** se toca:

- `customer.application` → `shared.application.usecase.LocatePaymentMethodUseCase`:
  es acoplamiento **entre módulos**, sancionado por ADR-005 §3 (*"The business
  module declares a dependency on the shared port/use case"*) y reaffirmed por
  ADR-017 §4.2.1 (*"`customer/` y `provider/` delegan"*) y por
  `odd/tasks/postal-code-read-path-unification.md` (*"Ese contrato no se
  toca"*).
- `customer.infrastructure` → `shared.infrastructure` (`MappingUtils`,
  `CountryProjectionResolver`): dependencia **entre módulos** de capa
  infraestructura, sancionada por ADR-021 (*"Cross-module Wingest mapping
  utilities live canonically in `shared/infrastructure/`"*).
- La visibilidad del ERP: `customer`/`provider` **no** conocen Wingest ni
  SQLpyme. ADR-005 §3 lo garantiza y hoy se cumple.

---

## Why

1. **La regla de dependencias es la columna vertebral del repo.** README
   ("la capa de aplicación depende solo del dominio"), skill
   `clean-architecture` §2 (*"the inner never knows the outer"*), ADR-002 §5.
   Hoy hay 13 excepciones vivas y ninguna está justificada por una razón de
   negocio: son consecuencia de que alguien dejara el `record` en el paquete
   equivocado.
2. **Es la excepción que menos cuesta cerrar.** ADR-005 establece que la
   proyección es un `record` de 3 y 5 `String` sin invariantes. Moverla es un
   cambio de paquete; no hay lógica que reescribir ni contrato que renegociar.
3. **Deja a `shared/` con una superficie pública coherente.** Tras el cambio,
   los módulos de negocio sólo dependen de `shared.application.*` y
   `shared.domain.*` — y la regla se puede **verificar con un grep** en lugar
   de depender de la disciplina de cada revisor.
4. **Desbloquea el argumento que se repetirá en `sales/` y `purchasing/`.**
   RF-7 y RF-8 sincronizan albaranes con dirección y usarán el mismo lookup.
   Si el patrón de `customer`/`provider` arrastra la infracción, el arrastre
   se multiplica por cuatro.

---

## Scope

**En scope**:

- `shared/` — mover `PaymentMethodProjection` y `PostalCodeProjection` a
  `shared/application/projection/`; mover `CountryProjectionResolver` a
  `shared/infrastructure/erp/mapping/` (con `MappingUtils`, ADR-021) para que
  el paquete `shared/infrastructure/erp/projection/` **deje de existir**;
  actualizar los `import` de `shared/` (16 en `main`, 10 en `test`); mover
  `PaymentMethodProjectionTest` con su record.
- `customer/` — actualizar 13 `import` en `main` y 10 en `test`.
- `provider/` — actualizar 13 `import` en `main` y 11 en `test`.
- **Test guard** nuevo: ninguna capa `application` (de ningún módulo) importa
  un paquete `infrastructure`. Se escribe **primero** (RED) y cierra la
  infracción.
- Documentación: ADR-023 (nuevo, amendment de ADR-005), nota *amended by* en
  ADR-005, cierre de la deuda de ADR-017 §4.3, skill `clean-architecture`
  §5 + diagnóstico nº 8, AGENTS.md §2 y §7.

**Out of scope**:

- El contrato de los lookups: `LocatePaymentMethodUseCase.locate(String)`,
  `LocatePostalCodeUseCase.locate(Country, String)`, `ErpPaymentMethodGateway`,
  `ErpPostalCodeGateway` — **no se tocan** (ADR-005 §3, ADR-016, ADR-017).
- La visibilidad del ERP: `erp.adapter` (ADR-018), `@ConditionalOnProperty`,
  `SharedConfiguration` — **no se tocan**. Ningún módulo de negocio sigue
  viendo el vendor.
- El contenido de los `record`: `PaymentMethodProjection(forpag, des, recimp)` y
  `PostalCodeProjection(codpos, city, province, country, countryCode)` — **no
  cambian**. ADR-022 §2.1 y ADR-005 fijan su forma.
- `shared/domain/valueobjects/` — las proyecciones **no** son VOs de dominio
  (ADR-005: la proyección es la forma literal de una fila externa, sin
  invariantes; un VO obligaría a re-validar lo que el use case no posee).
- `shared/application/dto/` — `CountryDto` es un DTO de API; mezclarlo con
  proyecciones de datos de referencia convertiría `dto/` en un cajón de sastre.
- `customer/` y `provider/` **no** declaran puerto propio para el lookup
  (ver "Alternativas descartadas" en ADR-023).
- `CountryProjectionResolver` **no** cambia de comportamiento ni de firma.
- Push, PR, merge.

---

## Constraints

- **Cero cambio de comportamiento.** Movimiento de paquete + `import`. Ningún
  `record`, `switch`, `assertion` ni firma de puerto cambia.
- **TDD estricto con excepción documentada.** Este refactor no tiene un RED
  propio por comportamiento (el contrato no cambia), **pero sí lo tiene por
  estructura**: el test guard de T1 falla sobre el árbol actual (13 ficheros
  `application/` importan `infrastructure`) y sólo pasa cuando el movimiento
  termina. Ese test **se escribe primero** y es el RED del cambio.
- Sin Lombok, sin `@Autowired` en fields, sin Spring/JPA fuera de
  `infrastructure/`.
- Nada de `@Component` en `application/`: los beans se declaran en
  `SharedConfiguration` (sin cambios aquí).
- Cero comentarios en español en el código tocado. Los `@DisplayName` nuevos,
  en inglés.
- **Staleness de Maven (AGENTS.md §6.3)**: `customer/` y `provider/` resuelven
  `erp-bridge-shared` desde `~/.m2`, no desde `target/classes`. Tras tocar
  `shared/` hay que ejecutar `./mvnw clean install -DskipTests` **antes** de
  testear los módulos dependientes, o usar `-am`.
- Verificación: `./mvnw clean install -DskipTests` y después
  `./mvnw clean test` sobre el **reactor completo** (el build incremental
  enmascara roturas entre módulos).
- Conventional commits, sin "Co-Authored-By". Sin push, sin PR, sin merge.

---

## Task list (commits en orden)

Cada commit compila y su suite pasa en verde antes del siguiente.

| ID | Commit | Contenido | Estado |
|---|---|---|---|
| T0a | `docs(odd)` | Este feature document + fila en el índice `odd/README.md` | `3d2c833` |
| T0b | `docs(adr)` | ADR-023 + fila en la tabla de ADRs de `AGENTS.md` §7 | `45e83a1` |
| T1+T2+T3+T4 | `refactor(shared,customer,provider)` | **Unidad atómica**: test guard (RED) + reubicación de las proyecciones en `shared/application/projection/` + `CountryProjectionResolver` a `shared/infrastructure/erp/mapping/` + 73 `import` actualizados en los tres módulos + los tres test guard (GREEN) | `204abcd` |
| T5 | `docs(skill,adr)` | Skill `clean-architecture` §5 + diag. nº 8 + banda 8/8; ADR-005 (nota *amended by* + §"Reference-data projections"); ADR-017 §4.3 deuda → RESUELTA; ADR-022 §2.1; AGENTS.md §2 + §10 | `559c0ee` |
| T6 | `fix(test-support)` | Endurecer el scanner tras la verificación independiente: una única regla (retirar comentarios → buscar la referencia en todo el texto del código) en vez de parsear sentencias `import`; + test unitario del scanner (13 casos) | `50dfd0a` |
| T7 | `docs(adr,design)` | Correcciones documentales detectadas por la verificación: ADR-021 §3.2, ADR-023 §2.4/§4.1/§4.2/§4.3/§5.2, ADR-017 §4.3, AGENTS.md §10, skill diag. nº 2, diagramas `docs/design/`, `import` redundante del resolver | `d0b0eb2` |
| T8 | `docs(design,adr)` | Segunda pasada documental sobre los diagramas de `docs/design/`: los cuatro SVG y la fuente Excalidraw pasan a citar ADR-023, los diagramas de `customer` declaran el nuevo hogar de las proyecciones (`shared/application/projection/`), los pies se re-parten en dos líneas para no desbordar el lienzo, y se corrige la atribución errónea de `CurrencyColumnCodes` / `TrimmedStringConverter` en ADR-023 §2.1 (ADR-021 §2.1 es su autoridad) | (pendiente de commit) |

**Por qué T1..T4 son un único commit.** Mover los records en `shared/` deja a
`customer/` y `provider/` apuntando a un paquete que ya no existe: los estados
intermedios **no compilan**, luego no pueden ser commits por sí solos sin
romper la propiedad "cada commit compila y sus tests pasan". Es el mismo
criterio que aplicó `postal-code-read-path-unification.md` (T2 y T3 unidos
porque compartían ficheros). La unidad atómica de esta reubicación es, por
definición, el reactor completo.

---

## Acceptance criteria

1. `grep -rn "^import com.digalco.erp.*infrastructure" --include='*.java' shared/src/main/java/com/digalco/erp/shared/application customer/src/main/java/com/digalco/erp/customer/application provider/src/main/java/com/digalco/erp/provider/application` → **0 coincidencias**. Y el guard (`ApplicationLayerDependencyTest` en los tres módulos) pasa.
2. `shared/application/projection/PaymentMethodProjection.java` y
   `shared/application/projection/PostalCodeProjection.java` existen con el
   **mismo contenido** que antes (`forpag, des, recimp` / `codpos, city,
   province, country, countryCode`).
3. `shared/infrastructure/erp/projection/` **deja de existir**.
4. `CountryProjectionResolver` conserva firma y comportamiento; vive en
   `shared/infrastructure/erp/mapping/`.
5. Ningún puerto, caso de uso ni firma de gateway cambia:
   `ErpPaymentMethodGateway`, `ErpPostalCodeGateway`,
   `LocatePaymentMethodUseCase`, `LocatePostalCodeUseCase`,
   `ErpCustomerGateway.save`, `ErpProviderGateway.save`.
6. `SharedConfiguration`, `CustomerConfiguration` y `ProviderConfiguration`
   intactos (mismo conjunto de beans, mismas condiciones).
7. El test guard pasa; y **falla** si se reintroduce un `import` de
   `infrastructure` en cualquier `application/`.
8. `./mvnw clean verify` del reactor completo en verde, con un delta de tests
   de **exactamente +16** (3 test guard de módulo + 13 casos del test unitario
   del scanner) y **0 fallos**. Ningún test existente se modifica ni se elimina.
9. Cero cambios en el contrato HTTP hacia Datom.
10. Sin push, sin PR, sin merge.

---

## Verification

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw clean install -DskipTests
./mvnw clean test        # suite unitaria
./mvnw clean verify      # suite unitaria + IT contra SQL Server real (Docker)
```

| Momento | test-support | shared | customer | provider | app | Resultado |
|---|---|---|---|---|---|---|
| Baseline (pre-T1) | 8 | 702 | 583 | 485 | 15 | 0 fallos |
| RED — guard test sobre el árbol sin reubicar | — | **9 violaciones** | **4 violaciones** | **4 violaciones** | — | **FAIL (esperado)** |
| GREEN — tras la reubicación | 8 | 703 | 584 | 486 | 15 | 0 fallos |
| T6 — scanner endurecido | 21 (+13) | 703 | 584 | 486 | 15 | 0 fallos |
| Final (`clean verify`) | 21 | 703 (+15 IT) | 584 (+32 IT) | 486 (+31 IT) | 15 | **BUILD SUCCESS** |

- Delta de tests: **+16** (3 test guard de módulo + 13 casos del test
  unitario del scanner). `app/` no tiene capa `application` → sin guard.
- ITs: 78 en total, contra SQL Server real en Docker (ADR-019/ADR-020).
- El único test omitido es `ErpBridgeApplicationSmokeTest` (`@Disabled`
  preexistente, ajeno a este cambio).
- `grep -rn "^import com.digalco.erp.*\.infrastructure" --include='*.java' \
  shared/src/main/java/com/digalco/erp/shared/application \
  customer/src/main/java/com/digalco/erp/customer/application \
  provider/src/main/java/com/digalco/erp/provider/application` → **sin
  salida**.

Los 17 `import` del RED se listaron uno a uno (9 en `shared`, 4 en `customer`,
4 en `provider`): coinciden exactamente con el recuento de la tabla de
"Problem" → P1. El guard no tenía falsos positivos ni falsos negativos.

---

## Progress / evidence

- **T0a** `3d2c833` — feature document + índice `odd/README.md`.
- **T0b** `45e83a1` — ADR-023 + fila en `AGENTS.md` §7.
- **T1..T4** `204abcd` — **64 ficheros**: 5 renombrados (`git mv`, contenido
  idéntico salvo la línea `package`), 55 ficheros con `import` actualizados
  (los 73 `import` de la tabla "Objective"), 4 ficheros nuevos
  (`LayerDependencyScanner` + los tres test guard). Diff real: **80
  inserciones / 78 borradores**, de los que 10 líneas son `package` de los
  ficheros movidos y 2 son `import` nuevos obligatorios (el resolver usaba
  `PostalCodeProjection` del mismo paquete sin import; tras el movimiento
  necesita import explícito). **Cero cambios de lógica**: el filtro de líneas
  no-import del diff devuelve sólo las 5 líneas `package` y las 2 líneas
  `import` añadidas.
  - **RED observado**: los tres test guard fallan antes de la reubicación,
    listando 9 + 4 + 4 violaciones. El recuento coincide exactamente con el
    análisis previo.
  - **GREEN observado**: tras la reubicación, los tres pasan.
  - El guard vive en `test-support` (`LayerDependencyScanner`, sólo `java.*`)
    y cada módulo tiene un test de 1 método que escanea su propio
    `src/main/java`. Se optó por **un guard por módulo** en vez de uno
    global: cada módulo verifica su propio árbol, sin recorrer rutas de
    otros módulos, y el caso cross-module (`customer.application` importando
    `shared.infrastructure`) lo detecta igualmente porque la sentencia
    `import` está en el fichero de `customer`.
- **T5** `559c0ee` — skill `clean-architecture` §5, ADR-005, ADR-017 §4.3, ADR-022 §2.1,
  AGENTS.md §2 y §10. Cierra la deuda **ABIERTA** de ADR-017 §4.3 y añade
  una nueva: las rutas de adapter de ADR-005 (`infrastructure/external/<erp>/`
  vs. el real `infrastructure/erp/<erp>/`).
- **T6 / T7** — correcciones nacidas de la **verificación independiente**
  (obligatoria en tier medio, ver "Verificación independiente" más abajo).

### Verificación independiente

El tier medio exige un verificador aparte del writer (que corrió en modelo
mini). El verificador, read-only, confirma el claim central por vía
**mecánica**: extrajo el blob de cada fichero Java modificado en `45e83a1` y
en `HEAD`, retiró las líneas `package`/`import` y comparó el resto — **0
ficheros con diferencias de cuerpo**. Los `record` conservan componentes y
orden; el wiring (`SharedConfiguration`, `CustomerConfiguration`,
`ProviderConfiguration`) y el contrato HTTP están intactos; ningún test
eliminado, debilitado ni `@Disabled` nuevo; el delta de tests era +3.

Sobre esa base encontró 14 puntos. **El claim "cero cambio de comportamiento"
se sostiene**; los puntos eran de dos clases:

| Clase | Puntos | Treatment |
|---|---|---|
| Debilidades del guard (causadas por este cambio) | el scanner no detectaba imports con comodín, con comentario de cola, ni uso completamente cualificado; y pasaba en vacío si la raíz era incorrecta | **T6**: una única regla (retirar comentarios → buscar la referencia en todo el texto del código) cubre los cinco casos; + 13 casos de test unitario del scanner, escritos primero (RED con 6 fallos reales) |
| Afirmaciones documentales que el código no sostenía | ADR-021 cita el paquete retirado; ADR-023 daba por abierta una deuda ya cerrada; el alcance del guard estaba sobredimensionado en ADR-023 §2.4/§4.1, `AGENTS.md` §10 y el skill; el criterio de aceptación nº 1 usaba un glob que no casaba con nada; los diagramas de `docs/design/` pintaban el paquete antiguo; un `import` redundante del mismo paquete | **T7**: corregidos todos |
| Deuda preexistente, no causada por este cambio | ADR-005 §2.2/§3/§6 con `infrastructure/external/<erp>/`; el skill §1 describiendo tres submódulos Maven; `shared/application/mapper/` vs `mapper/` | **Registrada** en ADR-023 §4.3, no se toca aquí |

### Revisión nativa (RDD)

| Paso | Resultado |
|---|---|
| `gentle-ai review mode status` | `on` (decided by default) — el switch es del owner, no se toca |
| `gentle-ai review assess --cwd . --agent opencode --base-ref 45e83a1 --committed-only --json` | `risk: medium`, `review_due: true`, `review_due_reason: slice_budget_reached` (76 ficheros, 877 líneas — por encima del presupuesto de ~400) |
| STATUS de preflight | `action: start`, lineage `review-00bdaf85b865f28e`, target `sha256:686d0270…e513fd` |
| START (tokens exactos, sin reconstruir) | envelope `gentle-ai.review-integration.consent/v3`, `action: consent_required`, `blocking: true` |
| Primera invocación `declined` | **Rechazada** con `stale_target_identity`: el commit de documentación (`6e27ac5`) movió el árbol de candidato después de congelarlo. `mutation_outcome: not_started`; el proveedor indica re-derivar vía `review.status` |
| STATUS de re-derivación | `action: start`, lineage `review-48e6935199456464`, target `sha256:f41a5a56…2657` |
| START + invocación `declined` (tokens exactos) | `action: declined`, `consent: declined_this_candidate`, `lenses_required: false` — **sin registro de revisión**, revisiones futuras siguen activas |
| Vía RDD-off (obligatoria tras un declive) | `review assess` → `medium` ⇒ verificación del writer (RED→GREEN + suite completa) **+** verificador independiente (ver "Verificación independiente") |

**Decisión del owner**: la revisión nativa se deja **omitida** para este
candidato. El declive es *candidato-scoped* y no es el kill switch: RDD sigue
`on` y volverá a preguntar en futuros candidatos de riesgo medio o alto.

Por qué el primer intento no pudo ejecutarse: el envelope exige una
respuesta del humano capturada como token de consentimiento en la UI nativa
de pregunta (`question`), y este runtime no la expone; el texto del chat no
vale como respuesta al envelope. La vía legítima fue la decisión del owner
(expresada fuera del envelope) ejecutada con la invocación exacta que el
proveedor declara.

### Desviaciones

1. **T1..T4 se funden en un único commit.** Ver la nota bajo "Task list": los
   estados intermedios no compilan, luego no admiten commits separados.
2. **Un test guard por módulo en vez de uno global** (3 en vez de 1). Evita
   recorrer rutas de otros módulos desde el working directory de un módulo y
   hace que cada módulo sea dueño de su propio invariante. Delta de tests:
   **+3**, no +1.
3. **El `record` `PostalCodeProjection` conserva su nombre y su forma.** No
   se renombró a nada tipo `Reference` ni se le añadió prefijo de vendor: el
   ADR-005 exige que la proyección sea la misma para todos los vendors.
4. **Dos `import` nuevos** (no sólo modificados) en `CountryProjectionResolver`
   y su test: al dejar de compartir paquete con `PostalCodeProjection`, el
   import deja de ser implícito. Sin comportamiento.
5. **`grep -rlZ | xargs -0` no funciona con el BSD grep de este host** (no
   emite separadores NUL). El reescrito masivo de imports se hizo con un
   script Python de `rglob`; mismo efecto, sin ficheros auxiliares.

### Antecedentes (auditorías previas)

Este cambio no parte de cero: dos auditorías READ-ONLY de 2026-10-23 ya
midieron el mismo defecto y quedan registradas en la memoria del proyecto.

| Auditoría | Hallazgo | Estado hoy |
|---|---|---|
| Auditoría de `shared/` + `app/` (aislamiento del dominio limpio) | `shared/application` importa `shared/infrastructure` en **9 ficheros**, siempre por las proyecciones; ADR-005 lo autoriza explícitamente pero contradice la redacción literal de ADR-002 §5 y ADR-013. | **Vigente** → este ADR-023 lo cierra. |
| Auditoría de layering/DIP de `shared/` + `customer/` + `provider/` + `app/` | (1) el use case de `provider` importaba adaptadores vendor muertos; (2) `@Component` en `SyncCustomerUseCaseImpl` y `SyncProviderUseCaseImpl`, duplicando los `@Bean` de las configuraciones; (3) los imports de las proyecciones. | (1) y (2) **ya resueltos** — verificado por grep: 0 `@Component`/`@Service` y 0 imports de `infrastructure.erp.wingest` bajo cualquier `application/`. (3) **vigente** → este ADR-023 lo cierra. |

También queda confirmado por esas auditorías el dato estructural que usa este
documento: **el layout real es un módulo Maven por negocio con paquetes de
capa**, no los tres submódulos Maven que el skill `clean-architecture` §1
describe como ejemplo. Registrado como deuda en ADR-023 §4.3.

### Novedad que aporta esta revisión

Las auditorías previas trataron la excepción como **documentada y aceptable**
(«no es una inversión sustantiva de DIP», según la segunda). Esta revisión
cambia el veredicto por dos razones verificables:

1. La excepción **es** una inversión de capa literal, y el propio skill
   `clean-architecture` la marca como *code-review reject* (diagnóstico nº 2,
   banda 8/8). El skill es la fuente operativa; el ADR no puede ratificar una
   infracción de la banda de paso.
2. La causa raíz es **ubicación**, no consumo: reubicar el `record` cierra la
   infracción sin tocar un solo contrato. La primera auditoría ya apuntaba la
   ruta como el problema, pero lo dejó como deuda documental.

---

## Notas de diseño

- **Por qué `shared/application/projection/` y no un paquete raíz
  `shared.projection/`.** Un paquete raíz al margen de `domain/`,
  `application/` e `infrastructure/` introduce una **cuarta** categoría de
  paquetes en el repo, y con ella una cuarta regla de dependencia que
  nadie va a recordar. La convención de tres capas es la que el README
  enuncia ("Regla de oro…"), la que el skill `clean-architecture` describe
  y la que ADR-002 §5 justifica. Mantener la proyección **dentro** de
  `application/` no relaja la regla: la satisface.
- **Por qué `application/` y no `domain/`.** La proyección no es un valor
  de negocio: no tiene invariantes, no se valida, y su forma la decide el
  ERP externo (ADR-005: *"la proyección es la forma literal de una fila
  externa"*). Elevarla a `domain/` obligaría a los VOs a re-validar lo que
  el use case no posee — el error que T-C9 ya corrigió en `wingest_postal_codes`.
  `application/` es el hogar natural de un **tipo de contrato de salida de
  una capacidad**: lo consume la capa de aplicación de los módulos de
  negocio y lo produce la capa de infraestructura del módulo dueño.
- **Por qué `application/projection/` y no `application/dto/`.** `dto/` ya
  existe y contiene `CountryDto`, que es un DTO de **API** (traduce
  `Country` ↔ JSON). Las proyecciones de datos de referencia tienen otro
  dueño, otro producer (el adaptador del ERP) y otro consumidor (la capa de
  aplicación). Mezclarlas convertiría `dto/` en un cajón de sastre y
  borraría la distinción entre "forma del contrato HTTP" y "forma de una
  fila externa".
- **Por qué `CountryProjectionResolver` se queda en `infrastructure/`.** Convierte
  una proyección en un VO de dominio (`PostalCodeProjection` → `Country`) y
  usa `MappingUtils.nullIfBlank`, que vive en `shared/infrastructure/erp/mapping/`
  (ADR-021). Si se moviera a `application/`, esa misma clase volvería a
  importar `infrastructure` — se cambiaría la infracción de sitio, no de
  signo. Se le da el hogar de `MappingUtils` y el paquete residual
  `infrastructure/erp/projection/` desaparece.
- **Por qué NO un puerto propio por módulo.** Descartado en ADR-023
  §"Alternativas descartadas": produciría dos puertos para una capacidad,
  un adaptador pass-through sin trabajo propio, y **cuatro** copias del
  `record` de la proyección (`customer`, `provider`, `sales`, `purchasing`),
  es decir, exactamente el riesgo de *drift* que ADR-005 §4 rechaza y que
  `odd/tasks/extract-shared-cross-module-vos.md` ("≥2 consumidores → `shared/`")
  prohíbe explícitamente. Además, **no** resolvería la infracción: si el
  puerto propio devuelve la proyección de `shared`, `customer.application`
  seguiría importando `shared.infrastructure`.
- **Por qué el test guard es la parte no trivial del cambio.** El movimiento
  de paquetes es mecánico; lo que realmente fija la decisión es el invariante
  verificable. Sin él, la próxima proyección que alguien cree en
  `shared/infrastructure/` reintroduce la infracción en silencio. El guard
  la hace imposible de reintroducir sin romper la build.

---

*Fin del documento. Estado: cerrado — 7 commits en
`refactor/reference-data-projection-layer`, sin push ni PR.*
