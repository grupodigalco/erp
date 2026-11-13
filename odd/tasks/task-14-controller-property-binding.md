---
id: task-14-controller-property-binding
module: transversal
title: "TASK-14: publicar los controllers REST por erp.adapter (fail-fast) en lugar de @ConditionalOnBean"
status: closed
updated: 2026-11-09
rf: RF-1, RF-2, RF-3, RF-4, RF-5, RF-6, RF-7, RF-8
---

# Tracking: TASK-14 — los endpoints se publican por `erp.adapter`, no por la existencia de un bean

> **Scope:** los nueve controllers REST de `catalog/`, `customer/`, `provider/`, `sales/` y
> `purchase/`, y los tests de wiring de `app/`.
> **Reference:** auditoría SOLID & DRY (TASK-14), OCP / ISP, ADR-018 (un único selector
> global `erp.adapter` para todos los módulos y capacidades), ADR-052 (nuevo).
> **Out of scope:** las clases `@Configuration` que publican los casos de uso
> (`CustomerConfiguration`, `ProviderConfiguration`, `CatalogConfiguration`,
> `SalesNoteConfiguration`, `PurchaseNoteConfiguration`, `PurchaseNoteDeleteConfiguration`,
> `PurchaseNoteAuditConfiguration`): siguen condicionadas por bean. La tarea afecta a la
> **publicación de los endpoints**, no al cableado de los casos de uso.

## Objective

Que la presencia de un endpoint REST en el bridge dependa de **una sola decisión
explícita** —qué adaptador de ERP está activo— y que un error de cableado **reviente el
arranque** en lugar de borrar el endpoint en silencio.

## Problem

Los nueve controllers se anotan con `@ConditionalOnBean(<puerto>.class)`:

| Controller | Condición actual |
|---|---|
| `catalog/.../ProductController.java:29` | `@ConditionalOnBean(ErpCatalogGateway.class)` |
| `customer/.../CustomerController.java:29` | `@ConditionalOnBean(ErpCustomerGateway.class)` |
| `provider/.../ProviderController.java:29` | `@ConditionalOnBean(ErpProviderGateway.class)` |
| `sales/.../SalesNoteSyncController.java:33` | `@ConditionalOnBean(ErpSalesNoteGateway.class)` |
| `sales/.../SalesNoteDeleteController.java:32` | `@ConditionalOnBean(ErpSalesNoteGateway.class)` |
| `sales/.../SalesNoteAuditController.java:36` | `@ConditionalOnBean(ErpSalesNoteAuditGateway.class)` |
| `purchase/.../PurchaseNoteSyncController.java:34` | `@ConditionalOnBean(ErpPurchaseNoteGateway.class)` |
| `purchase/.../PurchaseNoteDeleteController.java:33` | `@ConditionalOnBean(ErpPurchaseNoteGateway.class)` |
| `purchase/.../PurchaseNoteAuditController.java:36` | `@ConditionalOnBean(ErpPurchaseNoteAuditGateway.class)` |

Tres defectos:

1. **Borra endpoints en silencio.** `@ConditionalOnBean` se evalúa sobre el *estado actual*
   del registro de beans. Si un bean interno falta (un `@Component` que no se escaneó, un
   `@ConditionalOnProperty` que no casó, un typo en un `@ComponentScan`), el controller
   **no se registra**: no hay endpoint, no hay error, y el OpenAPI de Datom pierde la
   ruta sin que nadie se entere. Un bridge que pierde un endpoint en producción es un
   bridge que Datom no puede usar.

2. **Es dependiente del orden.** La evaluación de `@ConditionalOnBean` en una clase
   `@Configuration` ocurre durante el parseo de clases de configuración; en un
   `@Component` depende del orden de escaneo. Es una fragilidad conocida de Spring que aquí
   se paga en tiempo de arranque, no en tiempo de compilación.

3. **Duplica la decisión de vendorización.** El selector global `erp.adapter` ya decide
   qué adaptador está activo (ADR-018): 16 adaptadores se condicionan con
   `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`. Los controllers
   introducen una **segunda** forma de decidir lo mismo, y con una fuente de verdad
   distinta.

## Why

- **Fail-fast**: si el wiring está roto, el arranque debe fallar con
  `NoSuchBeanDefinitionException`, que es un error accionable, y no producir una
  aplicación que arranca "sana" y a la que le faltan tres endpoints.
- **Una sola fuente de verdad**: `erp.adapter` es la decisión explícita de qué ERP está
  conectado. Los controllers deben depender de ella, no de la existencia accidental de un
  bean.
- **OCP**: cambiar de adaptador (`wingest` → `sqlpyme`) no debe requerir tocar los
  controllers.

## Design decisions

1. **Los nueve controllers pasan a `@ConditionalOnProperty`.**

   ```java
   @ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
   ```

   Sustituye a `@ConditionalOnBean(...)` y el `import` de
   `org.springframework.boot.autoconfigure.condition.ConditionalOnBean` desaparece (junto
   con el `import` del puerto, que queda sin uso).

2. **El fail-fast es la consecuencia, no unExtra.** Con la condición atada a la
   propiedad, el controller se registra siempre que `erp.adapter=wingest`. Si le falta
   su caso de uso, Spring lanza `NoSuchBeanDefinitionException` al arrancar. Ese es
   exactamente el comportamiento pedido: el defecto se ve en el arranque.

3. **Los `@Configuration` que publican los casos de uso no se tocan.** Su
   `@ConditionalOnBean` sigue gating la *existencia del caso de uso*, que es una
   decisión distinta de la *publicación del endpoint*. Si el caso de uso no se publica y
   el controller sí, el arranque falla — que es el fail-fast buscado. Cambiar también
   esas clases es una tarea aparte (afecta a 8 ficheros más y a tres tests de gate) y se
   deja anotada como seguimiento.

4. **El contrato del selector se hace verificable por test.** `app/` ya tiene
   `ErpAdapterSelectorContractTest`, que por reflexión verifica que cada adaptador
   declara `name() == ["erp.adapter"]`, `havingValue() == "wingest"` y `prefix()` vacío.
   Se **extiende con los nueve controllers**: el contrato deja de ser "los adaptadores
   usan el selector" y pasa a ser "el selector gobierna también la publicación de los
   endpoints".

5. **Se añade un test de contexto** que verifica que un controller **está presente**
   cuando `erp.adapter=wingest` y **ausente** cuando el selector no casa, de modo que
   quede demostrado que un retroceso a `@ConditionalOnBean` (que borra el endpoint en
   silencio) rompe el build.

   > **Riesgo que este test cubre explícitamente**: con `@ConditionalOnBean`, un fallo de
   > wiring interno producía "endpoint ausente" y ningún test lo detectaba. El test nuevo
   > afirma la **presencia** del endpoint cuando la propiedad está activa, que es
   > imposible de satisfacer con `@ConditionalOnBean`.

## Scope (autorizado)

**Se modifican:**
- los nueve controllers REST listados arriba.
- `app/src/test/java/com/digalco/erp/app/...ErpAdapterSelectorContractTest.java`
  (extender el `@ValueSource` con los nueve controllers).
- `app/src/test/java/com/digalco/erp/app/...` — test de contexto nuevo o ajustado que
  cubra la presencia/ausencia de los controllers por selector.
- `docs/architecture/adr/ADR-052-controller-publication-by-erp-adapter.md` (nuevo).

**No se modifican:** las clases `@Configuration` de los módulos, los adaptadores Wingest
(ya están condicionados por `erp.adapter`), ni los `@ValueSource` de los adaptadores.

## Checklist

- [ ] T-01 Los nueve controllers pasan a `@ConditionalOnProperty`
- [ ] T-02 Imports muertos eliminados (`ConditionalOnBean`, puerto)
- [ ] T-03 `ErpAdapterSelectorContractTest` cubre los nueve controllers
- [ ] T-04 Test de contexto: presente con `erp.adapter=wingest`, ausente sin él
- [ ] T-05 El arranque del `app` sigue levantándose (`PurchaseModuleWiringTest`)
- [ ] T-06 Suite completa en verde
- [ ] T-07 ADR-052 creada
- [ ] T-08 Feature document en `status: closed` + índice `odd/README.md` actualizado

## Acceptance criteria

1. `grep -rn "@ConditionalOnBean" */src/main/java --include="*.java"` → **cero** resultados
   en controllers; sólo quedan los de las clases `@Configuration` (fuera de alcance).
2. `grep -rn "@ConditionalOnProperty" */src/main/java/**/controller/*.java` → 9 resultados,
   todos con `name = "erp.adapter"` y `havingValue = "wingest"`.
3. `ErpAdapterSelectorContractTest` verifica la condición de los nueve controllers.
4. Con `erp.adapter=wingest` el contexto de `app` arranca y los nueve controllers están
   registrados; con otro valor, no lo están.
5. `./mvnw test` en verde en los 9 módulos.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw test
```

## Progress

- [x] T-01 Los nueve controllers pasan a `@ConditionalOnProperty`
- [x] T-02 Imports muertos eliminados (`ConditionalOnBean`, puerto ERP)
- [x] T-03 `ErpAdapterSelectorContractTest` cubre los nueve controllers (y exige la **ausencia** de `@ConditionalOnBean`)
- [x] T-04 `ControllerPublicationByAdapterTest` (contexto): presente con `erp.adapter=wingest`, ausente con otro valor y sin la propiedad
- [x] T-05 `ControllerPublicationInApplicationContextTest` (contexto real): los nueve beans y sus mapeos de endpoint existen
- [x] T-06 Suite completa en verde (`./mvnw test` y `./mvnw verify` con la capa IT)
- [x] T-07 ADR-052 creada
- [x] T-08 Feature document en `status: closed` + índice `odd/README.md` actualizado

## Evidencia

**Criterios de aceptación (comprobados sobre el árbol de trabajo):**

```
$ grep -rn "@ConditionalOnBean" */src/main/java --include="*.java" | grep -i controller
(sin resultados)

$ grep -rn "@ConditionalOnProperty" */src/main/java --include="*.java" | grep -i controller
catalog/.../ProductController.java:29:@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
customer/.../CustomerController.java:29:@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
provider/.../ProviderController.java:29:@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
purchase/.../PurchaseNoteAuditController.java:33:@ConditionalOnProperty(...)
purchase/.../PurchaseNoteDeleteController.java:32:@ConditionalOnProperty(...)
purchase/.../PurchaseNoteSyncController.java:34:@ConditionalOnProperty(...)
sales/.../SalesNoteAuditController.java:34:@ConditionalOnProperty(...)
sales/.../SalesNoteDeleteController.java:30:@ConditionalOnProperty(...)
sales/.../SalesNoteSyncController.java:33:@ConditionalOnProperty(...)
(9 resultados, todos con name = "erp.adapter" y havingValue = "wingest")
```

**Verificación del reactor completo** (`./mvnw test`):

```
test-support 47 | shared 1074 | customer 489 | provider 435 | catalog 142
sales 779 | purchase 183 | app 98
[BUILD SUCCESS] — 3247 tests, 0 fallos, 0 errores
```

El módulo `app` pasa de 43 a 98 tests: los 55 nuevos son el contrato por reflexión (9 controllers),
el test de contexto (27 ejecuciones = 9 × 3) y la prueba en el contexto real de la aplicación.

**Consecuencia documentada:** un `erp.adapter` ausente o mal escrito sigue eliminando los nueve
endpoints **en silencio** — el fail-fast cubre los errores de *wiring* (falta un bean interno), no
los de *configuración del selector*. Queda anotado en ADR-052 §3.

## Next step

1. **Migrar las clases `@Configuration` de los casos de uso a `@ConditionalOnProperty`**, para que el
   selector sea la única fuente de verdad del cableado (fuera de alcance por decisión 3).
2. **Valorar un valor por defecto explícito o un aviso de arranque** cuando `erp.adapter` no esté
   definido.

La decisión está en
[ADR-052](../../docs/architecture/adr/ADR-052-controller-publication-by-erp-adapter.md).

Sin commit: el trabajo queda en el working tree a la espera de la revisión y de la
autorización explícita del usuario para `git commit` (AGENTS.md §9).
