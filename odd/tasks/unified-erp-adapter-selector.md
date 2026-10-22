---
id: unified-erp-adapter-selector
module: transversal
title: "Unificar los cuatro selectores de ERP en la propiedad única erp.adapter"
status: closed
updated: 2026-10-21
rf: none
---

# Unified ERP Adapter Selector — feat/unified-erp-adapter-selector

> Feature document para la unificación del selector de ERP Externo: de **4 propiedades** dispersas a **1 sola** (`erp.adapter`).
> Rama: `feat/unified-erp-adapter-selector` (base: `providers_implements` @ `a50818d`).
> Conventional commits · commits por unidad de trabajo · sin push ni PR (decisión del usuario).

---

## Objective

Que **una sola propiedad de configuración** elija el ERP Externo activo para **todos** los módulos.

| Antes (4 selectores) | Después (1 selector) |
|---|---|
| `erp.customer.adapter=wingest` | `erp.adapter=wingest` |
| `erp.provider.adapter=wingest` | *(eliminado)* |
| `erp.shared.postalCodes.adapter=wingest` | *(eliminado)* |
| `erp.shared.paymentMethods.adapter=wingest` | *(eliminado)* |

---

## Problem

**P1 — La elección del ERP Externo está dispersa en 4 propiedades independientes.**
Hoy coinciden por casualidad (`wingest` en las cuatro). Cambiar el ERP exige editar 4 claves en 4 ficheros YAML que pueden vivir en perfiles distintos. Un forgetting en uno de ellos = arranque roto o ERP mixto (Wingest en customer + SQLpyme en provider).

**P2 — La forma de la propiedad está fijada por un ADR para un caso que ya no existe.**
ADR-008 §2.3 fija `erp.<module>.adapter`. ADR-017 §"Deuda técnica" (línea 177) ya lo señala explícitamente:

> *"Cuatro selectores de ERP (`erp.customer.adapter`, `erp.provider.adapter`, `erp.shared.postalCodes.adapter`, `erp.shared.paymentMethods.adapter`). Un ERP activo por despliegue (ADR-004) sugiere **un** interruptor. Unificarlos es un ADR propio."*

Esta feature es ese ADR pendiente.

**P3 — ADR-004 §1 ya dice "Sólo un ERP está activo por despliegue".**
La forma de 4 selectores contradice el modelo de despliegue documentado. El selector único lo hace coherente.

**P4 — `shared/` no es un módulo de negocio.**
`erp.shared.postalCodes.adapter` y `erp.shared.paymentMethods.adapter` colorean `shared/` como si fuera un módulo más. El selector global no.

**P5 — Diagramas y documentación codifican la forma antigua.**
3 SVG + 1 `.excalidraw.md` + ADR-004/005/008/017 + la skill `erp-gateway-naming` + `AGENTS.md` mencionan `erp.<module>.adapter`.

---

## Why

- El bridge es un **puente entre Datom y UN ERP Externo por despliegue** (ADR-004 §1). El interruptor debe reflejar el modelo real: uno.
- Un selector único hace imposible el estado "mitad Wingest, mitad SQLpyme" — la clase de bug más caro de esta arquitectura.
- Reduce 4 claves YAML a 1: menos superficie de configuración, menos forgetting.
- Habilita la selección de adapter vendor-agnóstico (`sqlpyme`) sin tocar Java ni duplicar claves.

---

## Scope

**En scope**:
- `erp.adapter` como selector único en todos los YAML de configuración.
- Los 9 `@ConditionalOnProperty` de `*/src/main/` pasan a `name = "erp.adapter"`.
- Test que fija el contrato del selector (RED → GREEN).
- Diagramas UML (SVG + excalidraw) alineados con la forma nueva.
- ADR-018 (nuevo) + actualización de ADR-004 §2.3, ADR-005 §2.3, ADR-008 §2.3, ADR-017 §deuda técnica.
- Skill `erp-gateway-naming` §4 y su scoring; `AGENTS.md` §8.1 (trigger).

**Out of scope**:
- Renombrado de paquetes/carpetas (`repository/` → `gateway/`) — deuda de ADR-008 §6.
- El adaptador SQLpyme (no existe todavía).
- `openspec/**` — registros históricos de cambios ya cerrados; reescribirlos sería falsear la historia.
- `odd/tasks/**` previos — documentos de features cerradas, igualmente históricos.

---

## Constraints

- Java 25 (`JAVA_HOME=/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home`).
- TDD estricto: el cambio de contrato de configuración necesita un test RED que observe el comportamiento.
- Sin Lombok, sin `@Autowired` en fields, sin jumps de capas.
- Los artefactos técnicos van en **inglés** (comentarios, YAML, ADR nuevo); los ADRs existentes están en español y se mantienen en español.
- No commit sin autorización explícita del usuario.

---

## Tasks

### T1 — Selector único en configuración y código

- [x] T1.1 `app/src/main/resources/application.yml`: sustituir el bloque `erp:` de 4 selectores por `erp:\n  adapter: wingest`.
- [x] T1.2 `customer/src/test/resources/application-test.yml`, `shared/src/test/resources/application-test.yml`, `provider/src/test/resources/application-test.yml`: idem.
- [x] T1.3 Los 9 `@ConditionalOnProperty` de `*/src/main/` → `name = "erp.adapter"`.
  - customer: `WingestCustomerGateway`, `WingestCifValidator`, `WingestPaymentDaysValidator`
  - provider: `WingestProviderGateway`, `WingestProviderCifValidator`, `WingestProviderPaymentDaysValidator`
  - shared: `WingestPostalCodeGateway`, `WingestPostalCodeLookupConfiguration`, `WingestPaymentMethodGateway`
- [x] T1.4 Test RED→GREEN del contrato: `app/src/test/java/com/digalco/erp/app/ErpAdapterSelectorContractTest.java` — 9 casos parametrizados por reflexión sobre `@ConditionalOnProperty` (`name` / `havingValue` / `prefix`) + 1 caso sobre la forma del YAML. **RED observado: 9 fallos de aserción** (`Expecting actual: ["erp.shared.postalCodes.adapter"] to contain exactly: ["erp.adapter"]`) → **GREEN: 10/10**.
- [x] T1.5 `app/src/test/java/com/digalco/erp/app/ErpBridgeApplicationSmokeTest.java`: el mensaje `@Disabled` menciona `erp.customer.adapter` → `erp.adapter`.
- [x] T1.6 Grep de barrido: cero referencias a `erp.customer.adapter`, `erp.provider.adapter`, `erp.shared.postalCodes.adapter`, `erp.shared.paymentMethods.adapter` en `*/src/` y `docs/design/`.
- [x] T1.7 Test de comportamiento (cierra el hueco de T1.4): `app/src/test/java/com/digalco/erp/app/ErpAdapterSelectorWiringTest.java` — `ApplicationContextRunner` con `WingestPostalCodeLookupConfiguration`: `erp.adapter=wingest` → 3 strategy beans; `sqlpyme` → 0; ausente → 0; selector por módulo retirado → 0 (control negativo). 4/4 verde; mordida probada por *mutation check* (`erp.adapter` → `erp.adapterX` ⇒ 1 fallo observado).

### T2 — Diagramas UML

- [x] T2.1 `docs/design/customers/customer-flow-diagram.svg` — 2 ocurrencias (`erp.customer.adapter=wingest`, `erp.customer.adapter`).
- [x] T2.2 `docs/design/customers/sync-customer-usecase-ports.svg` — 3 ocurrencias (`erp.customer.adapter=wingest)`).
- [x] T2.3 `docs/design/shared/locate-postalcode-usecase-ports.svg` — 2 ocurrencias (`erp.shared.postalCodes.adapter=wingest)` como estereotipo + dentro del texto de anotación).
- [x] T2.4 `docs/design/shared/locate-postalcode-usecase-ports.excalidraw.md` — 2 elementos de la escena (`el0502`, `el0598`, campo `text` **y** `originalText`) + 2 líneas de prosa.
- [x] T2.5 Validado: los 3 SVG siguen siendo XML bien formado; la escena excalidraw decodifica (LZ-string `compressToBase64`, 217 elementos — los mismos que en `HEAD`) y no queda ningún nombre legacy.

### T3 — Documentación y ADR

- [x] T3.1 **ADR-018** nuevo: `docs/architecture/adr/ADR-018-selector-unico-de-adaptador-erp.md` — contexto, decisión, consecuencias (positivas/negativas/modo de fallo), alternativas, referencias, cross-references.
- [x] T3.2 ADR-004 §2.3: la selección pasa a `erp.adapter` (referencia a ADR-018) + §2.3-bis con la forma por módulo marcada como *superseded*.
- [x] T3.3 ADR-005 §2.3 (punto 3): el selector de `shared/` pasa a `erp.adapter`; punto 4 marcado como ya aplicado.
- [x] T3.4 ADR-008 §2.3: `erp.<module>.adapter` → `erp.adapter` (supersedido por ADR-018, texto original conservado).
- [x] T3.5 ADR-017 §4.3 "Deuda observada": convertida en tabla `Deuda | Estado | Resuelta en`; la deuda de los 4 selectores queda **RESUELTO** por ADR-018.
- [x] T3.6 Skill `skills/erp-gateway-naming/SKILL.md`: §4 (selector), scoring #4 y #5 (con greps corregidos al árbol real `infrastructure/erp/wingest/`), anti-patrones, ejemplo YAML, §Project Anchors.
- [x] T3.7 `AGENTS.md` §8.1: el trigger de `erp-gateway-naming` pasa a `erp.adapter`; §7 gana la fila de ADR-018.
- [x] T3.8 ADR-013 §2.1/§2.4 y ADR-014 §2.1/§4.1/§4.2: actualizadas las referencias al selector (las describían como estado actual, no como historia).

---

## Acceptance criteria

- [x] `erp.adapter` es la **única** clave de selección de ERP en todo el repo (código, configuración y diagramas).
- [x] Cero referencias a las 4 formas antiguas en `*/src/` y en `docs/design/`.
- [x] `./mvnw -pl app -am test` verde: **1728 tests, 0 fallos, 0 errores, 1 skip** (el skip es el smoke test `@Disabled`, preexistente).
- [x] `./mvnw -pl app -am verify` verde — **con hueco**: la capa Testcontainers (`*IT`) no se ejecutó. Docker no está disponible en el entorno **y** `maven-failsafe-plugin` sólo está declarado en el `<pluginManagement>` del pom raíz, sin binding en ningún módulo ⇒ los 6 `*IT` del repo no corren hoy. Defecto **preexistente**, fuera del alcance de esta feature.
- [x] El test de T1.4 falla si alguien reintroduce un selector por módulo (RED observado: 9 fallos).
- [x] ADR-018 existe y ADR-004/005/008/013/014/017 remiten a él.
- [x] Los 4 diagramas mencionan `erp.adapter` y ninguno menciona las formas antiguas.

> Las formas antiguas siguen siendo greppables en el corpus documental (`ADR-008` §2.3, `ADR-017` §4.3, `ADR-018` §1.1, `odd/tasks/**` cerrados). Es **intencionado**: son el rastro histórico de la decisión, y cada aparición está marcada como *superseded* / *RESUELTO* / cita textual.

---

## Route declaration

| Task | Route | Trigger evidence |
|---|---|---|
| T1 | delegated writer | 13 archivos no triviales (>2) — writer trigger |
| T2 | delegated writer | 4 artefactos de diagrama; SVG no trivial — writer trigger |
| T3 | delegated writer | 7 documentos + ADR nuevo — writer trigger |

Parent: verificación por `./mvnw` (delegado a worker de verificación) + spot check del grep.

---

## Progress

**T1 — Selector único en configuración y código** — completado.
- 4 YAML declaran `erp:\n  adapter: wingest`; `application-test.yml` / `application-dev.yml` / `application-local-test.yml` del módulo `app` sólo llevan `erp.security.*` y no se tocaron.
- 9 `@ConditionalOnProperty` migrados a `name = "erp.adapter"`.
- 2 tests nuevos en `app/`: `ErpAdapterSelectorContractTest` (estructural, 10 casos) y `ErpAdapterSelectorWiringTest` (comportamental, 4 casos con `ApplicationContextRunner`).
- Verificado: `./mvnw -pl app -am test` → 1728 tests, 0 fallos.

**T2 — Diagramas UML** — completado.
- 3 SVG + 1 `.excalidraw.md`. Los SVG cambian una línea por ocurrencia; el `.excalidraw.md` re-codifica el blob base64 completo (churn de 392 líneas) porque LZ-string `compressToBase64` reescribe la carga al cambiar un byte. Verificado por decodificación: 217 elementos antes y después, sólo cambian `el0502` y `el0598`.

**T3 — Documentación y ADR** — completado.
- ADR-018 creado. ADR-004/005/008/013/014/017, la skill `erp-gateway-naming` y `AGENTS.md` actualizados.

**Fuera de alcance, detectado por el verificador (no corregido aquí)**:
- `maven-failsafe-plugin` sin binding ⇒ los 6 `*IT` del repo no se ejecutan en `verify`. Defecto preexistente del pom raíz.

---

## Next step

Feature implementada, verificada y commiteada. Commits (rama `providers_implements`):

| Commit | Unidad de trabajo |
|---|---|
| `b7b0753` | `test(app)` — tests del contrato (RED contra los selectores por módulo) |
| `93ef6e7` | `refactor(app,shared,customer,provider)` — selector único + YAML (GREEN) |
| `996ab2e` | `docs(design)` — 3 SVG + 1 `.excalidraw.md` |
| `49a162c` | `docs(adr)` — ADR-018 + ADR-004/005/008/013/014/017 + skill + `AGENTS.md` |
| `9724fd2` | `docs(odd)` — este documento |

Pendiente (decisiones del usuario, fuera de esta feature):
- **Push / PR**: no ejecutados. La rama `providers_implements` está 5 commits por delante de `a50818d`.
- **Rama propia**: no se creó `feat/unified-erp-adapter-selector`; el commit fue sobre la rama activa porque la autorización cubría el commit, no la creación de rama (`AGENTS.md` §9 la exige explícitamente).
- **Capa IT ausente**: `maven-failsafe-plugin` no está vinculado en ningún módulo ⇒ `./mvnw verify` no ejecuta los 6 `*IT` del repo. Defecto preexistente del pom raíz.
- **Cobertura runtime parcial**: `ErpAdapterSelectorWiringTest` cubre el único `@Configuration` condicional (`WingestPostalCodeLookupConfiguration`); los 8 adaptadores que son `@Component` quedan cubiertos sólo por el test reflectivo del contrato.
