---
id: postal-code-read-path-unification
module: shared
title: "Postal Code Read-Path Unification + ERP-Scoped Lookup Policy"
status: closed
updated: 2026-10-20
rf: "RF-4, RF-5"
---

# Postal Code Read-Path Unification + ERP-Scoped Lookup Policy — refactor/unify-postal-code-read-path

> Feature document para la unificación DRY del read path de códigos postales y del mapeo de errores de sync, más el re-escopado de la política por país al adaptador Wingest.
> Rama: `refactor/unify-postal-code-read-path` (base: `fix/wingest-postal-code-redesign` @ `a0369bc`).
> TDD estricto · conventional commits · commits por unidad de trabajo · sin push ni PR.

---

## Objective

Dejar **una** copia de cada regla y que la capacidad de localizar un código postal sea **agnóstica tanto del ERP Externo como del módulo que pregunta**.

| Regla | Hoy | Objetivo |
|---|---|---|
| Derivar código de país desde columnas Wingest (`tipivacl2`, `cif`) | **4 copias** | 1 helper vendor-scoped |
| Resolver la `PostalCodeProjection` en el read path | **2 copias** | 1 resolver en `shared/application` |
| Textos de mensaje de error de sync | **2 copias** | 1 helper de textos en `shared/application/mapper` |
| Política de lookup por país | `shared/application/strategy/` (capa genérica) | subárbol Wingest (`shared/infrastructure/erp/wingest/…`) |

---

## Problem

**P1 — La regla de derivación de país está escrita 4 veces** (no 3, como decía el encargo original):

1. `customer/…/mapper/identification/CountryColumnResolver.java:12-23` → `CountryCode`
2. `provider/…/mapper/address/ProviderAddressMapper.java:70-78` → `Country` (nombre siempre `null`)
3. `provider/…/mapper/identification/ProviderIdentificationMapper.java:61-69` → `Country` (idéntica a la anterior)
4. `provider/…/gateway/WingestProviderGateway.java:85-93` → `String`

Además hay un delegador sin trabajo propio: `customer/…/mapper/ColumnResolvers.java:33-35` → `CountryColumnResolver.resolveCountryCode`.

**P2 — La resolución de la projection en el read path está escrita 2 veces** con la misma lógica (código postal en blanco → `null`; si no, localizar; si el lookup falla → `null`):

1. `customer/…/mapper/address/PostalCodeProjectionResolver.java:22-33`
2. `provider/…/gateway/WingestProviderGateway.java:73-82`

**P3 — Los textos de mensaje de error de sync están duplicados.** `customer/application/mapper/SyncErrorMapper.java` y `provider/application/mapper/SyncErrorMapper.java` son idénticos salvo `package` + 2 imports. Los dos textos que Datom ve ("ERP Externo no tiene forma de pago '…'", "ERP Externo no tiene códigos postales para el país '…'") están hardcodeados en ambos.

**P4 — La política por país vive en la capa genérica.** `shared/application/strategy/{Spain,Portugal,Other}PostalCodeLookupStrategy` vive en la capa genérica de `shared/`, pero las reglas encode una garantía **de los datos de Wingest** (ADR-016 §3.1: *"la garantía que ofrece cada ERP sobre sus datos"*). Consecuencias:

- Si el ERP activo cambia (ADR-004 ya contempla SQLpyme en paralelo), las reglas de Wingest seguirían aplicándose.
- `SharedConfiguration` declara esas strategies **sin** `@ConditionalOnProperty`, mientras que `WingestPostalCodeGateway` sí es condicional (`erp.shared.postalCodes.adapter=wingest`). Cambiar esa propiedad no da otro comportamiento: da **fallo de arranque** por bean inexistente.
- La elección de ERP está dispersa en **4 propiedades** independientes: `erp.customer.adapter`, `erp.provider.adapter`, `erp.shared.postalCodes.adapter`, `erp.shared.paymentMethods.adapter`.

---

## Why

- El bridge es un **puente entre Datom y un ERP Externo**, no un cliente de Wingest. La capacidad "localizar código postal (país, código) → proyección" es **agnóstica del ERP**; su implementación no lo es.
- La mitad "de quién busca" ya está resuelta por diseño: `LocatePostalCodeUseCase.locate(Country, String)` en `shared/application/usecase/` no sabe si quien llama es un cliente, un proveedor o un albarán. Ese contrato **no se toca**.
- La mitad "de qué ERP" **no** está resuelta: la política por país (ES estricto, PT/Resto con fallback) es una propiedad de los datos de Wingest, no del dominio de códigos postales.
- La regla `tipivacl2`/`cif` → país lee **columnas del esquema de Wingest**; subirla al kernel genérico de `shared/` sería filtrar semántica de vendor al núcleo (ADR-005 §"Review criteria" justifica el módulo `shared/`, no el carácter genérico).
- ADR-004 §1 ya da por hecho que conviven **dos** ERPs Externos y que sólo uno está activo por despliegue.

---

## Scope

**En scope**:

- `shared/` — nuevo helper de derivación de país (subárbol Wingest), nuevo resolver de projection del read path, nuevo helper de textos de error, Strategies por país movidas al subárbol Wingest, wiring condicional.
- `customer/` — 2 métodos eliminados (regla duplicada + delegador), read path rewiring, `SyncErrorMapper` usa el helper de textos.
- `provider/` — 3 copias de la regla unificadas, read path rewiring, `SyncErrorMapper` usa el helper de textos.
- Tests nuevos (RED primero) y actualización de los que pinan las reglas movidas.
- ADR-017 (documenta el re-escopado y **actualiza** ADR-016 §2.4, que fija el árbol `shared/application/strategy/`).

**Out of scope**:

- El contrato por país (ES estricto / PT y resto con fallback) y `ADR-016 §2.3` — **no se toca**.
- El puerto `ErpPostalCodeGateway` (2 métodos) — **no se toca**.
- Las jerarquías selladas `ErrorSincronizacion` de `customer/` y `provider/` — **no se tocan** (ADR-013 §5.4 difiere su promoción a `shared/` hasta que exista un tercer consumidor cross-cutting).
- Los mappers del write path: no se cambia **qué** persisten; sólo se sustituye la regla de país inline por la llamada al helper compartido (mismo comportamiento).
- Unificación de las 4 propiedades `erp.*.adapter` en una sola — deuda observada, no se cierra aquí (ADR-008 §2.2 fija la forma `erp.<module>.adapter`).
- Corrección de las rutas desactualizadas en el skill `clean-architecture` §5 (`infrastructure/external/projection/` vs. el real `shared/infrastructure/erp/projection/`) — deuda observada, documentada en el ADR.
- Push, PR, merge.

---

## Constraints

- TDD estricto: RED → GREEN → REFACTOR, un test por comportamiento. Para código no trivial, el test va primero.
- Cero comentarios en español en el código tocado. Los `@DisplayName` nuevos, en inglés. Un comentario sobrevive sólo si explica un *why* que el código no expresa.
- Sin Lombok, sin `@Autowired` en fields, sin Spring/JPA fuera de `infrastructure/`.
- `Result<T, E>` es un sealed interface sin factories: usar el type witness explícito (`.<Result<X, Y>>map(...)`).
- Nada de `@Component` en `application/`: los beans se declaran en `SharedConfiguration` (o en la `@Configuration` del vendor).
- Verificación: `./mvnw clean install -DskipTests` y después `./mvnw clean test` sobre el **reactor completo** (el build incremental de Maven enmascara roturas entre módulos).

---

## Task list (commits en orden)

| ID | Commit | Contenido | Ruta |
|---|---|---|---|
| T1 | `docs(odd)` | Este feature document | inline (parent) |
| T2 | `refactor(shared,customer,provider)` | **Unificación DRY**: regla de derivación de país → 1 helper vendor-scoped `shared/infrastructure/erp/wingest/identification/CountryCodeResolver` (4 copias → 1); read path → 1 resolver `shared/application/usecase/PostalCodeProjectionResolver` (2 copias → 1); textos de sync → 1 helper `shared/application/mapper/SyncErrorMessages` (2 copias → 1) | inline (parent) — el subagente writer cayó por límite del plan de tokens (§"Desviaciones") |
| T3 | `refactor(shared)` | Políticas por país → `shared/infrastructure/erp/wingest/postalcodes/strategy/` + wiring condicional (`WingestPostalCodeLookupConfiguration`); `SharedConfiguration` sin las strategies | inline (parent) |
| T4 | `docs(adr)` | ADR-017 + fila en la tabla de ADRs de `AGENTS.md` §7 | inline (parent) |

---

## Acceptance criteria

1. La derivación del código de país existe en **un** sitio (`CountryCodeResolver`, subárbol Wingest).
2. La resolución de la projection del read path existe en **un** sitio (`PostalCodeProjectionResolver`, `shared/application`).
3. Los textos de mensaje de sync existen en **un** sitio (`SyncErrorMessages`); las jerarquías `ErrorSincronizacion` de cada módulo intactas.
4. La política por país (ES estricto / PT y resto con fallback) no cambia de comportamiento, pero vive bajo `shared/infrastructure/erp/wingest/postalcodes/strategy/` y se registra con `@ConditionalOnProperty` como el resto de adaptadores Wingest.
5. El contrato por país y el puerto `ErpPostalCodeGateway` intactos.
6. `./mvnw clean test` del reactor completo en verde.
7. Cero comentarios en español en el código tocado.
8. Sin push, sin PR, sin merge.

**Estado**: los 8 criterios cumplidos. Evidencia abajo.

---

## Verification

- `./mvnw clean install -DskipTests` → BUILD SUCCESS (reactor completo).
- `./mvnw clean test` → BUILD SUCCESS (reactor completo).
- `./mvnw -pl shared,customer,provider -am test` tras cada tarea.

| Momento | shared | customer | provider | Resultado |
|---|---|---|---|---|
| Baseline (`a0369bc`) | 595 | 613 | 504 | 0 fallos |
| Tras la regla de país | 603 | 602 | 505 | 0 fallos |
| Tras el read path unificado | 608 | 597 | 505 | 0 fallos |
| Tras los textos compartidos | 610 | 597 | 505 | 0 fallos |
| Tras el re-escopado al vendor (T3) | 611 | 597 | 505 | 0 fallos |
| **Estado del commit T2** | 610 | 597 | 505 | 0 fallos |
| **Estado del commit T3** | 611 | 597 | 505 | 0 fallos |
| **Final (`clean test`)** | **611** | **597** | **505** | **0 fallos** |

Variación de conteo explicada:
- `shared` **+16**: 8 casos de `CountryCodeResolverTest` + 5 de `PostalCodeProjectionResolverTest` + 2 de `SyncErrorMessagesTest` + 1 de la factory con registro vacío.
- `customer` **−16**: 7 casos de la regla movidos a `shared` (en `CustomerEntityMapperTest`) + 4 redundantes de `CountryColumnResolverTest` + 5 de `PostalCodeProjectionResolverTest` (movidos a `shared`).
- `provider` **+1**: caso nuevo que pinea la derivación del país en `ProviderAddressMapperTest` (antes no había cobertura de la regla en `provider/`).

---

## Progress / evidence

- **T2** — tres unificaciones en un commit, porque comparten ficheros (`SharedConfiguration`, los dos ITs) y separarlas obligaría a partir un mismo fichero entre dos commits, rompiendo la propiedad "cada commit compila y sus tests pasan".
  - *Regla de país*: `CountryCodeResolver` nuevo en `shared/infrastructure/erp/wingest/identification/`, con su test (8 casos: `tipivacl2` null/1/4, `cif` null, `cif` corto, prefijos PT/IT/ES). Las 4 copias de la regla pasan a delegar. Se eliminan `ColumnResolvers.resolveCountryCode` (delegador sin trabajo propio) y el método `CountryColumnResolver.resolveCountryCode` conserva su papel de extractor de la entidad. `provider/…/WingestProviderGateway.inferCountryCode` desaparece.
  - *Read path*: `PostalCodeProjectionResolver` nuevo en `shared/application/usecase/` (5 casos). Se elimina `customer/…/mapper/address/PostalCodeProjectionResolver` y su test. Ambos gateways resuelven la projection con el mismo collaborator. Wiring: bean nuevo en `SharedConfiguration`; los dos ITs construyen el gateway con el resolver.
  - *Textos*: `SyncErrorMessages` nuevo en `shared/application/mapper/` (2 casos). Los dos `SyncErrorMapper` quedan byte-idénticos salvo `package` + 2 imports (verificado con `diff`). Los tests que pinan los textos (`SyncErrorMapperTest` de ambos módulos, `SyncCustomerUseCaseImplTest`, `SyncProviderUseCaseImplTest`, `CustomerControllerSyncTest`) siguen en verde sin tocarse.
- **T3** — las 3 strategies por país pasan a `shared/infrastructure/erp/wingest/postalcodes/strategy/` (con sus tests), se registran en `WingestPostalCodeLookupConfiguration` (`@ConditionalOnProperty(erp.shared.postalCodes.adapter=wingest)`) y `SharedConfiguration` pierde los 3 beans. La factory gana un mensaje de error explícito cuando no hay ninguna strategy registrada. Los tres contextos de test que importan `SharedConfiguration` importan también la config de vendor.
- **T4** — ADR-017 + fila en `AGENTS.md` §7.

---

## Desviaciones

- **La delegación al subagente writer falló** (`Token Plan usage limit reached`) a mitad de T2. El padre asume la implementación en línea, con el mismo plan por tarea y la misma disciplina RED → GREEN → REFACTOR. El subagente dejó cambios coherentes y verificables (`CountryCodeResolver` + test, y el lado `customer/` de T2), que se revisaron y continuaron.
- **`ColumnResolvers.resolveCountryCode` no tenía 8 usos**: el mapa inicial situaba 7 asserts en `CustomerEntityMapperTest` que llamaban a la facade; la realidad es que el facade era código muerto (0 llamadores). Se eliminó igualmente por ser un delegador sin trabajo propio.
- **La regla de país estaba escrita 4 veces, no 3**: el mapa inicial omitía `provider/…/ProviderIdentificationMapper.resolveCountry`, que es copia byte a byte de `ProviderAddressMapper.resolveCountry`.
- **El read path de provider ahora tolera un `address` nulo** donde antes habría lanzado `NullPointerException` (`ProviderEntity` inicializa el embeddable en la declaración, así que el caso no se da). Diferencia de robustez, documentada en ADR-017 §4.2.

---

## Notas de diseño

- **Por qué el helper de país NO va a `shared/application/`**: `tipivacl2` y `cif` son columnas del esquema de Wingest y los valores `1`/`4` son la codificación de Wingest del régimen de IVA. Es semántica de vendor. Su home es el subárbol del vendor: `shared/infrastructure/erp/wingest/identification/`. ADR-005 §"Review criteria" (≥2 módulos consumidores → módulo `shared/`) justifica el **módulo**; no justifica el carácter genérico del **paquete**.
- **Por qué la política por país se mueve pero el SPI y el template se quedan**: `PostalCodeLookupStrategy` (SPI), `AbstractPostalCodeLookupStrategy` (template method: validar → contención → fallback) y `PostalCodeLookupStrategyFactory` (dispatch por país) son **mecanismo**, no política: cualquier ERP puede reutilizarlos. Lo que es política —qué hace ES, qué hace PT, qué hace el resto— es dato de Wingest y se va al subárbol Wingest. Un ERP futuro puede reutilizar el template o implementar el SPI directamente.
- **Por qué el read path NO puede "preferir la projection" en provider**: el read path necesita el país **antes** de poder buscar (el lookup se scopea por país), así que el ámbito de búsqueda no puede depender de la projection. En `provider` la tabla `proveedo` no tiene columnas de país (`ProviderEntityAddress` sólo tiene `CALL1`, `CALL2`, `CODPOS`, `USUPROP`), de modo que su ámbito de búsqueda es forzosamente la regla del CIF. Donde sí aplica "projection primero" es en el mapeo a dominio (`ProviderAddressMapper.resolveCountry`, `ProviderIdentificationMapper.resolveCountry`, `CountryColumnResolver.resolveCountry`), y ahí **ya** es `projection ?? fallback` en los tres módulos. La premisa del encargo original ("customer usa la projection y provider siempre el CIF") era inexacta para el read path: ambos derivan el país de búsqueda de la regla del CIF.
- **Por qué los textos van a `shared/` y las jerarquías no**: los textos son la parte que Datom ve y son idénticos byte a byte → una sola copia. Las jerarquías `ErrorSincronizacion` son vocabulario local por diseño (ADR-013 §5.4): el trigger de promoción (un tercer consumidor cross-cutting) sigue abierto. Los `switch` que traducen a la jerarquía local permanecen duplicados **a propósito** y esa duplicación queda documentada aquí y en ADR-017 §4.2.

---

*Fin del documento. Estado: cerrado — 4 commits en `refactor/unify-postal-code-read-path`, sin push ni PR.*
