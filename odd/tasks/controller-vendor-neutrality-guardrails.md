---
id: controller-vendor-neutrality-guardrails
module: transversal
title: "Blindaje de la neutralidad de vendor de la capa HTTP: regla de arquitectura automática y barrido documental"
status: closed
updated: 2026-11-17
rf: RF-1, RF-2, RF-3, RF-4, RF-5, RF-6, RF-7, RF-8
---

# Tracking: blindaje de la neutralidad de vendor de la capa HTTP

> **Scope:** la regla de arquitectura automática que impide condicionar un controller por
> `erp.adapter` (suite de arquitectura de `test-support/` + un guard test por módulo + un
> guard dinámico en `app/`), y el barrido documental que deja **ADR-064 como la única
> referencia activa** sobre la publicación de los controllers.
> **Reference:** ADR-064 (los controllers REST son agnósticos al adaptador ERP activo —
> enmienda ADR-052), ADR-018 (selector global único `erp.adapter`), ADR-008 (nombre de los
> gateways), ADR-052 (histórico: publicación por `@ConditionalOnProperty`).
> **Out of scope:** las clases `@Configuration` que publican los casos de uso —siguen con
> `@ConditionalOnBean` (ADR-052 §2.1 / §6.1)— y los adaptadores secundarios de Wingest, que
> **deben** seguir condicionados por `erp.adapter` (ADR-064 §6.1).

## Objective

Que la neutralidad de vendor de la capa HTTP (ADR-064) sea **inalterable desde el build**:
que `./mvnw test` falle si un humano o un agente vuelve a colgar un controller de
`erp.adapter`, y que la documentación vigente describa esa neutralidad y no la de ADR-052.

## Problem

La neutralidad de vendor de la capa HTTP **sí está implementada** (ADR-064 closed), pero
está **blindada de forma débil**:

1. **La única comprobación automática es una lista fija de nueve clases.**
   `app/src/test/java/com/digalco/erp/app/ErpAdapterSelectorContractTest.java` verifica que
   nueve controllers conocidos no declaren `@ConditionalOnProperty` ni `@ConditionalOnBean`
   mediante un `@ValueSource` con los nombres literales. Un controller **nuevo** —el
   décimo— no entra en la lista y **pasa el filtro sin que nadie se entere**. El guard
   protege el pasado, no el futuro.
2. **La comprobación es sólo de anotaciones a nivel de clase.** No cubre una condición a
   nivel de método, ni una referencia al selector por `@Value("${erp.adapter}")`, ni una
   dependencia del controller hacia la infraestructura de adaptadores (`infrastructure.erp`).
3. **El rastro documental de ADR-052 sobrevive en la documentación vigente.** Dos diagramas
   SVG de `sales/` y dos documentos Markdown de `sales/` siguen describiendo los
   controllers como publicados por `@ConditionalOnProperty(name = "erp.adapter")` (ADR-052),
   que es exactamente lo que ADR-064 eliminó.

## Why

- La regla que protege una decisión arquitectónica tiene que **fallar sola** cuando se
  incumple. Una lista de nueve nombres literales es una promesa, no una garantía.
- Un guard que sólo conoce el presente no puede proteger el presente: la próxima capacidad
  que añada un controller nace sin protección.
- La documentación de `docs/design/` es la referencia que leen los agentes antes de tocar
  un controller. Si dice "los controllers se publican con `@ConditionalOnProperty`", el
  siguiente agente **reintroduce** la condición que ADR-064 arrancó.
- La vendorización **sí** es legítima en los adaptadores secundarios (`Wingest*Gateway`,
  validadores, `WingestCounterService`, `WingestPostalCodeLookupConfiguration`). El guard
  debe ser **quirúrgico**: prohibido en la capa HTTP, obligatorio fuera de ella.

## Scope

### Cambios dentro del alcance

- `test-support/`: nuevo `LayerDependencyScanner.controllerVendorConditioning(Path)` +
  sus tests unitarios.
- `catalog/`, `customer/`, `provider/`, `sales/`, `purchase/`, `shared/`: nuevo
  `ControllerVendorNeutralityTest` en `<module>/src/test/java/com/digalco/erp/<module>/architecture/`.
- `app/`: guard dinámico por classpath que cubre **todos** los `@RestController` presentes
  en el classpath de `app` (los nueve de hoy y los que lleguen mañana).
- `docs/design/sales/`: stereotypo de los dos SVG de `audit` y `delete` (§7.4 y los índices
  de ADR de `sales-note-domain-design.md` y `sales-note-aggregate-root-spec.md`).
- `AGENTS.md` §10: regla dura para la capa HTTP.
- `skills/swagger-contracts/SKILL.md`: diagnóstico nuevo para la neutralidad de vendor.

### Fuera del alcance

- Las clases `@Configuration` con `@ConditionalOnBean` que publican los casos de uso.
- Los adaptadores secundarios condicionados por `erp.adapter` (correcto por ADR-064 §6.1).
- Los documentos de `odd/tasks/` **cerrados**: son el registro histórico de cada decisión
  (ADR-052 se tomó, se corrigió, se cerró). Reescribirlos sería falsear la historia. La
  corrección vigente vive en este documento y en `docs/design/`.
- El ADR-052: se **enmienda**, no se borra (ADR-064 §"Modifica" ya lo declara).

## Tasks

- [x] **T-01** Barrido documental completo: `AGENTS.md`, `.agents/`, `docs/`, `odd/`, `skills/`
      y los SVG de `sales/`, `customers/`, `providers/` y `catalog/`.
- [x] **T-02** `LayerDependencyScanner.controllerVendorConditioning(Path)` en `test-support/`.
- [x] **T-03** `ControllerVendorNeutralityTest` en los seis módulos con capa HTTP.
- [x] **T-04** Guard dinámico por classpath en `app/`.
- [x] **T-05** Corrección de los SVG de `sales/` (`audit`, `delete`).
- [x] **T-06** Corrección de `sales-note-domain-design.md` y `sales-note-aggregate-root-spec.md`.
- [x] **T-07** Regla dura en `AGENTS.md` §10 y diagnóstico en `skills/swagger-contracts/`.
- [x] **T-08** Verificación: barrido con `grep`, `./mvnw test` y **prueba derotura** (romper
      un controller a propósito y comprobar que el guard falla).

## Design

### La regla, en una frase

> Un controller no declara ninguna anotación condicional, no menciona `erp.adapter` y no
> importa nada del paquete `infrastructure.erp`.

### Dónde vive la comprobación

El proyecto no usa ArchUnit: su "suite de arquitectura" es el escáner de código fuente
`test-support/src/main/java/com/digalco/erp/testsupport/architecture/LayerDependencyScanner.java`
más un test de arquitectura por módulo (la convención de `ApplicationLayerDependencyTest`).
La nueva comprobación **respeta esa convención**:

| Artefacto | Papel |
|---|---|
| `test-support/.../LayerDependencyScanner.controllerVendorConditioning(Path)` | La regla, **una sola vez**. Escanea los ficheros bajo un segmento de paquete `controller`. |
| `<módulo>/src/test/.../architecture/ControllerVendorNeutralityTest` | El guard thin por módulo: una línea que llama al escáner. |
| `app/src/test/.../ControllerVendorNeutralityTest` | El guard **dinámico** por classpath: descubre todos los `@RestController` del classpath de `app` y los somete a la misma regla. |

**Por qué los dos niveles.** El guard por módulo es robusto y rápido, pero exige que cada
módulo tenga su test —un módulo nuevo nace desprotegido si nadie lo recuerda. El guard
dinámico de `app` (que depende de los seis módulos) cierra ese hueco: un controller
condicionado en cualquier módulo cae en el barrido de `app` aunque su módulo no tenga
guard propio. Son **complementarios**, no duplicados: el de `app` no ve literales ni imports
(el classpath ya no los expone), el de módulo no ve clases de otros módulos.

### Qué cuenta como violación

Sobre el fichero **sin comentarios** (un `erp.adapter` mentioned en un comentario no es
una referencia al selector) y con los **literales intactos** (un `@Value("${erp.adapter}")`
sí es una referencia):

1. Una anotación condicional: `@Conditional`, `@ConditionalOnProperty`,
   `@ConditionalOnBean`, `@ConditionalOnMissingBean`, `@ConditionalOnExpression`, `@Profile`.
2. El literal `erp.adapter`.
3. Una referencia al paquete de adaptadores: `com.digalco.erp.<…>.infrastructure.erp`.

Una violación por línea, con el motivo y el código original, para que el mensaje del fallo
sea accionable sin abrir el fichero.

## Verification

- [x] `LayerDependencyScannerTest`: casos del escáner (RED → GREEN).
- [x] `ControllerVendorNeutralityTest` por módulo: verde sobre el código vigente.
- [x] Guard dinámico de `app`: verde sobre los nueve controllers.
- [x] **Prueba de rotura**: añadir `@ConditionalOnProperty(name = "erp.adapter",
      havingValue = "wingest")` a `SalesNoteSyncController` → el guard de `sales` y el de
      `app` fallan → revertir. Sin esta prueba, un guard verde no demuestra nada.
- [x] `./mvnw test` verde en el reactor.
- [x] Barrido documental final: ninguna mención a `erp.adapter` ni `@ConditionalOnProperty`
      **asociada a un controller** en `AGENTS.md`, `skills/`, `docs/design/` y `odd/`.

## Evidence

### T-02 — el escáner (`test-support/`)

RED observado: `cannot find symbol: method controllerVendorConditioning(java.nio.file.Path)` (2
errores de compilación en `LayerDependencyScannerTest`). GREEN: `LayerDependencyScannerTest` →
**22 tests, 0 fallos** (13 preexistentes + 9 nuevos).

Los 9 casos nuevos: condición por `@ConditionalOnProperty`, condición por `@ConditionalOnBean`,
inyección de `@Value("${erp.adapter}")`, dependencia de `infrastructure.erp`, controller
neutro (no reportado), `erp.adapter` sólo en un comentario (no reportado), **adaptador**
condicionado (no reportado — el guard es quirúrgico), raíz sin controllers (vacío) y raíz
inexistente (falla con mensaje).

### T-03 / T-04 — los guards

| Artefacto | Resultado |
|---|---|
| `ControllerVendorNeutralityTest` (6 módulos) | 1 test por módulo, verde |
| `ControllerVendorNeutralityTest` (`app/`, barrido de todo el reactor) | 1 test, verde |

`app/pom.xml` gana `erp-bridge-test-support` en scope `test` (el mismo que los otros seis
módulos) para poder reutilizar el escáner sin duplicar la regla.

### T-08 — prueba de rotura (la evidencia que importa)

Se inyectó `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")` en
`SalesNoteSyncController` y se ejecutó `./mvnw test`. **Cinco guards independientes
detectaron la rotura**:

| # | Guard | Mensaje |
|---|---|---|
| 1 | `sales` → `ControllerVendorNeutralityTest` | `com/digalco/erp/sales/note/infrastructure/http/controller/SalesNoteSyncController.java:24: declares the conditional annotation @ConditionalOnProperty; references the ERP selector 'erp.adapter'` |
| 2 | `app` → `ControllerVendorNeutralityTest` (barrido) | la misma violación, alcanzada desde el reactor |
| 3 | `app` → `ErpAdapterSelectorContractTest` | el controller **sí** estaba en la lista de nueve |
| 4 | `app` → `ControllerPublicationByAdapterTest` | el controller deja de publicarse sin selector y con otro vendor |
| 5 | `app` → `ControllerPublicationInApplicationContextTest` | — |

El mensaje del guard 1 es accionable sin abrir el fichero: ruta, línea, motivo y el código
original. Después se revirtió la rotura y `./mvnw test` volvió a **BUILD SUCCESS**
(1184 + 515 + 485 + 159 + 821 + 398 + 105 tests, 0 fallos).

> **Los guards 3, 4 y 5 existían antes y detectaron la rotura** — pero sólo porque
> `SalesNoteSyncController` está entre los nueve nombres literales de la lista. Un controller
> **décimo** habría escapado de los tres. Ese es exactamente el hueco que cierran los guards
> 1 y 2.

### Un hallazgo que casi invalida el diseño: el escaneo por classpath no sirve

La primera versión del guard de `app/` descubría los controllers con
`ClassPathScanningCandidateComponentProvider` + `AnnotationTypeFilter(RestController.class)`.
Con el controller roto, el escaneo devolvía **8 controllers en vez de 9**: el controller
condicionado **desaparecía del escaneo**.

Causa: `ClassPathScanningCandidateComponentProvider` lleva un `ConditionEvaluator` y
**evalúa la `@Conditional` antes de devolver el candidato**. El escáner usa un
`StandardEnvironment` desnudo, sin `erp.adapter`, así que `@ConditionalOnProperty(...,
havingValue = "wingest")` no casa y la clase se descarta. Es decir: **el escaneo por classpath
es ciego exactamente a la clase que tiene que cazar**. Por eso el guard final es un barrido
del **código fuente**, no del classpath.

### T-05 / T-06 / T-07 — barrido documental

| Artefacto | Antes | Ahora |
|---|---|---|
| `docs/design/sales/audit-sales-notes-usecase-ports.svg` | `«rest-controller» · @RequestMapping("/api/sales-notes") · erp.adapter=wingest (ADR-052)` | `«rest-controller» · @RequestMapping("/api/sales-notes")` |
| `docs/design/sales/delete-sales-note-usecase-ports.svg` | `«rest-controller» · @RequestMapping("/api/sales-notes") · erp.adapter=wingest` | `«rest-controller» · @RequestMapping("/api/sales-notes")` |
| `docs/design/sales/sales-note-domain-design.md` §7.4 | «Los tres controllers se publican con `@ConditionalOnProperty(...)` (ADR-052)» | ADR-064: agnósticos, cableados por inyección obligatoria |
| `docs/design/sales/sales-note-aggregate-root-spec.md` §7.4 | ídem | ídem |
| Índice de ADR de los dos documentos | ADR-052 «publicación por @ConditionalOnProperty» | ADR-052 «enmendada por ADR-064» + fila ADR-064 |
| `AGENTS.md` §10 | — | regla dura nueva (controller + vendor) |
| `skills/swagger-contracts/SKILL.md` | 6 diagnósticos | 7 diagnósticos + §7 «Vendor neutrality of the HTTP layer» |

`xmllint --noout` exits 0 en los 14 SVG de `sales/`, `purchases/`, `customers/`,
`providers/` y `catalog/`.

### Barrido final

- `grep -rnE '@Conditional|erp\.adapter|infrastructure\.erp' */src/main/java/**/infrastructure/http/controller/` → **vacío**.
- `grep -rn '@ConditionalOnProperty' --include='*.java' */src/main/java | grep -i controller` → **vacío**.
- `grep -rn 'erp\.adapter|ConditionalOnProperty' docs/design/ | grep -i controller` → sólo las dos
  filas de índice de ADR-052 que **declaran** su enmienda por ADR-064.
- `AGENTS.md`, `skills/` y `odd/`: las menciones restantes son (a) la regla de los
  **adaptadores** (`erp-gateway-naming`, `uml-diagrams`), que es correcta por ADR-064 §6.1,
  (b) la regla dura nueva, y (c) los documentos de feature **cerrados**, que son el registro
  histórico de cada decisión y no se reescriben.

## Next Step

Ninguno. La tarea queda cerrada: la regla de arquitectura falla sola cuando un controller se
condiciona por `erp.adapter`, y ADR-064 es la única referencia activa sobre la publicación de
los controllers.
