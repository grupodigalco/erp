---
id: reference-data-projection-application-layer
module: shared
title: "Reference-data projections en shared/application/projection/ — eliminar los imports application → infrastructure"
status: draft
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

| ID | Commit | Contenido | Ruta |
|---|---|---|---|
| T0 | `docs(odd,adr)` | Este feature document + ADR-023 + fila en la tabla de ADRs de `AGENTS.md` §7 + fila en el índice `odd/README.md` | inline (parent) |
| T1 | `test(shared)` | **RED**: test guard de dirección de dependencias (falla hoy) | — |
| T2 | `refactor(shared)` | **GREEN**: mover los 2 records a `shared/application/projection/`, `CountryProjectionResolver` a `shared/infrastructure/erp/mapping/`, actualizar los 26 `import` de `shared/` | — |
| T3 | `refactor(customer)` | Actualizar 23 `import` (13 `main` + 10 `test`) | — |
| T4 | `refactor(provider)` | Actualizar 24 `import` (13 `main` + 11 `test`) | — |
| T5 | `docs(skill,adr)` | Skill `clean-architecture` §5 + diag. nº 8 + referencia `AGENTS.md §2.1` (hoy inexistente); ADR-005 nota *amended by* + §"Reference-data projections"; ADR-017 §4.3 deuda → RESUELTA; AGENTS.md §2 | inline (parent) |

Cada commit compila y su suite pasa en verde antes del siguiente.

---

## Acceptance criteria

1. `grep -rn "^import com.digalco.erp.*infrastructure" --include='*.java' */src/main/java/*/application` → **0 coincidencias**.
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
7. El test guard de T1 pasa; y **falla** si se reintroduce un `import` de
   `infrastructure` en cualquier `application/`.
8. `./mvnw clean test` del reactor completo en verde, con un delta de tests
   de **exactamente +1** (el test guard) y **0 fallos**. Ningún test existente
   se modifica ni se elimina.
9. Cero cambios en el contrato HTTP hacia Datom.
10. Sin push, sin PR, sin merge.

---

## Verification

*Pendiente de ejecución.* El baseline se captura antes de T1:

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw clean install -DskipTests
./mvnw clean test
```

| Momento | shared | customer | provider | Resultado |
|---|---|---|---|---|
| Baseline (pre-T1) | _pendiente_ | _pendiente_ | _pendiente_ | _pendiente_ |
| Tras T2 (`shared` en verde) | | | | |
| Tras T3 (`customer` en verde) | | | | |
| Tras T4 (`provider` en verde) | | | | |
| Final (`clean test`) | | | | |

Criterio de aceptación numérico: el delta del total de tests debe ser
**exactamente +1** (el test guard) y **0 fallos**.

---

## Progress / evidence

- **T0** — feature document + ADR-023 + índices (fila en `AGENTS.md` §7, fila
  en `odd/README.md`). Sin verificación todavía: no se ha tocado código.
- **T1..T5** — pendientes.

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

*Fin del documento. Estado: draft — plan aprobado, implementación pendiente.*
