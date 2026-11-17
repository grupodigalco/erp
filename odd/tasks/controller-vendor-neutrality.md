---
id: controller-vendor-neutrality
module: transversal
title: "Volver la neutralidad de vendor a la capa HTTP: los controllers REST se publican sin condición de adaptador"
status: closed
updated: 2026-11-15
rf: RF-1, RF-2, RF-3, RF-4, RF-5, RF-6, RF-7, RF-8
---

# Tracking: neutralidad de vendor en la capa HTTP (enmienda de ADR-052)

> **Scope:** los nueve controllers REST de `catalog/`, `customer/`, `provider/`, `sales/` y
> `purchase/`, los tests de wiring de `app/`, el ADR-064 (nuevo, enmienda de ADR-052), el
> ADR-065 (nuevo, SpringDoc OpenAPI 3.2.0 — hallazgo colateral), el `dependencyManagement`
> del pom raíz y la documentación de diseño afectada.
> **Reference:** ADR-052 (publicación por `erp.adapter` — a enmendar), ADR-018 (selector
> global único), ADR-004 §2.3 / §4.1 (vendorización por configuración, no por código),
> ADR-002 §2.7 / §9 (el OpenAPI refleja lo que el bridge sirve).
> **Out of scope:** las clases `@Configuration` que publican los casos de uso
> (`CustomerConfiguration`, `ProviderConfiguration`, `CatalogConfiguration`,
> `SalesNoteConfiguration`, `PurchaseNoteConfiguration`, `PurchaseNoteDeleteConfiguration`,
> `PurchaseNoteAuditConfiguration`) — siguen con `@ConditionalOnBean` (ADR-052 §2.1 y §6.1).

## Objective

Que la capa HTTP del bridge sea **completamente agnóstica al ERP Externo activo**: el
controller se publica siempre que exista su caso de uso, y el vendor se decide **sólo**
en los adaptadores secundarios.

## Problem

ADR-052 sustituyó `@ConditionalOnBean(<puerto ERP>)` por
`@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")` en los nueve
controllers, persiguiendo un objetivo legítimo —que un fallo de cableado **reviente el
arranque** en lugar de borrar el endpoint en silencio— pero lo resolvió atando el borde
HTTP a un literal de vendor. Consecuencias observadas:

1. **El endpoint desaparece con el vendor nuevo.** Con `erp.adapter=sqlpyme` y un
   `SqlpymeCustomerGateway` existente, `CustomerConfiguration` sí publica
   `SyncCustomerUseCase`, pero el controller no se registra: la ruta desaparece del
   OpenAPI y Datom recibe un 404. La neutralidad vendor se rompe justo en la frontera
   HTTP, que es donde no debe romperse.
2. **OCP roto en el borde.** Cada vendor nuevo obliga a editar nueve controllers.
   Contradice ADR-004 §4.1 ("cambio de ERP = cambio de config, no de código") y
   ADR-018 §3.1.1.
3. **El fail-fast no necesitaba la condición.** Sin condición por vendor, el
   fail-fast es *automático*: si no hay adaptador activo no hay `ErpCustomerGateway`,
   `CustomerConfiguration` (`@ConditionalOnBean`) no publica el caso de uso, y el
   controller falla al arrancar con `NoSuchBeanDefinitionException` al resolver su
   dependencia por constructor.

ADR-052 §4 descartó "publicar los controllers sin condición" empaquetándolo con
"resolver el ERP en runtime". Desacopladas las dos decisiones: "sin condición" +
"resolución en los adaptadores (que ya es como funciona)" = diseño agnóstico con
fail-fast **en el arranque**, no en la primera petición.

## Why

- El contrato HTTP con Datom no debe depender de un valor de configuración de vendor.
- ADR-004 §1 fija que "sólo un ERP está activo por despliegue", no que "el endpoint
  sólo existe para un ERP".
- El fail-fast se conserva íntegro y por un mecanismo más simple (inyección obligatoria
  por constructor).

## Design decisions

1. **Los nueve controllers pierden toda condición de vendor.** Sin
   `@ConditionalOnProperty`, sin `@ConditionalOnBean`, y sin el `import` que queda sin uso.
2. **El fail-fast se documenta como cadena de causalidad**, no como anotación:
   adaptador ausente → puerto ausente → caso de uso no publicado → el controller no
   puede resolver su dependencia → `NoSuchBeanDefinitionException` en el arranque.
3. **La vendorización se queda donde ya estaba**: los adaptadores de `shared/`,
   `customer/`, `provider/`, `catalog/`, `sales/` y `purchase/` siguen con
   `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`.
4. **El contrato por test cambia de forma, no de sustancia**: donde
   `ErpAdapterSelectorContractTest` afirmaba que el controller *declara* la condición,
   ahora afirma que **no** declara ninguna condición de vendor; y donde
   `ControllerPublicationByAdapterTest` afirmaba la *ausencia* del controller con
   `sqlpyme`, ahora afirma la *presencia* con cualquier valor del selector, más un
   caso de fail-fast (contexto fallido sin caso de uso).

## Scope (autorizado)

**Se modifican:**
- los nueve controllers REST (eliminar `@ConditionalOnProperty` y su `import`).
- `app/src/test/java/com/digalco/erp/app/ErpAdapterSelectorContractTest.java`
- `app/src/test/java/com/digalco/erp/app/ControllerPublicationByAdapterTest.java`
- `app/src/test/java/com/digalco/erp/app/ControllerPublicationInApplicationContextTest.java`
- `docs/design/customers/customer-flow-diagram.svg` y los diagramas equivalentes de
  `customer/`, `provider/` y `catalog/` que afirman lo mismo (mismo cambio de texto,
  sin tocar geometría).
- `docs/design/README.md`, `AGENTS.md` (§7, índice de ADRs), `README.md`.
- `docs/architecture/adr/ADR-064-controladores-agnosticos-al-adaptador-erp.md` (nuevo).

**No se tocan:**
- las clases `@Configuration` de los casos de uso.
- los adaptadores y sus condiciones de vendor.
- los documentos de diseño históricos de `sales/` y `purchase/` (point-in-time).

## Checklist

- [x] ADR-064 redactado (enmienda de ADR-052).
- [x] Los nueve controllers sin condición de vendor.
- [x] Tests de `app/` actualizados: presencia agnóstica + fail-fast por falta de caso de uso.
- [x] Diagramas de diseño sin la referencia a `@ConditionalOnProperty(erp.adapter=wingest)`.
- [x] Índice de ADRs (`AGENTS.md` §7) y `README.md` actualizados.
- [x] `./mvnw test` en verde.

## Progress

### 2026-11-15 — Opción A aplicada y cerrada (task closed)

**Estado: `closed`** — implementado en el código **y** cubierto por tests en verde
(`./mvnw test` → BUILD SUCCESS, 3695 tests, 0 fallos, 0 errores). Dos ADR creados:
**ADR-064** (neutralidad de vendor en la capa HTTP) y **ADR-065** (SpringDoc OpenAPI
3.2.0 por compatibilidad con Spring Framework 7).

**Documentación**
- `docs/architecture/adr/ADR-064-controladores-agnosticos-al-adaptador-erp.md` (nuevo) —
  enmienda ADR-052: los nueve controllers son agnósticos al adaptador; el fail-fast lo
  garantiza la inyección obligatoria por constructor del caso de uso.
- `docs/architecture/adr/ADR-065-springdoc-openapi-3-2-0-compatibilidad-spring-framework-7.md`
  (nuevo) — **hallazgo colateral**: `springdoc-openapi 2.6.0` (línea Boot 3.5) invoca
  `new ControllerAdviceBean(Object)`, constructor eliminado en Spring Framework 7.0.8 →
  `/v3/api-docs` devolvía 500. Subida a `3.2.0` (línea Boot 4.1).
- `AGENTS.md` §1 (versión de SpringDoc) y §7 (filas ADR-052/064/065), `README.md`,
  `skills/swagger-contracts/SKILL.md` y `docs/design/README.md` actualizados.

**Código**
- Los nueve controllers pierden `@ConditionalOnProperty` y su `import`. Sin otra mudança.
- `pom.xml`: `<springdoc.version>` `2.6.0` → `3.2.0`.

**Tests (`app/`)**
- `ErpAdapterSelectorContractTest.controllers_are_not_bound_to_the_vendor_selector`: los nueve
  controllers **no** declaran `@ConditionalOnProperty` ni `@ConditionalOnBean`. Las aserciones
  de los adaptadores y del `application.yml` no cambian.
- `ControllerPublicationByAdapterTest`: presencia del controller con `wingest`, con `sqlpyme`
  y con el selector ausente (antes: ausencia con `sqlpyme` y sin selector), más
  `theStartupFailsWhenTheUseCaseIsNotWired` — contexto **fallido** con
  `NoSuchBeanDefinitionException` como causa raíz cuando el caso de uso no está cableado.
- `ControllerPublicationInApplicationContextTest`: se conservan las aserciones de presencia y
  de mapeo de endpoint; sólo se corrigen los mensajes (el selector elige el adaptador, no
  la publicación).

**Diagramas** — sólo texto, sin tocar geometría (`git diff docs/design/*.svg` no muestra
coordenadas): `customers/customer-flow-diagram.svg`, `customers/sync-customer-usecase-ports.svg`,
`providers/provider-flow-diagram.svg`, `providers/sync-provider-usecase-ports.svg`,
`catalog/product-sync-flow-diagram.svg`. Las menciones al **paquete de adaptadores** Wingest
(`@ConditionalOnProperty(erp.adapter=wingest)`) se dejan intactas: siguen siendo ciertas.

**Verificación**
- `./mvnw install -DskipTests` → BUILD SUCCESS (obligatorio: los JARs hermanos se resuelven
  de `~/.m2`, no de `target/classes`).
- `./mvnw test` → **BUILD SUCCESS**, 3695 tests, 0 fallos, 0 errores
  (app 73 · shared 1177 · customer 512 · provider 482 · catalog 156 · sales 792 ·
  purchase 396 · test-support 107).

**Sin commit**: el commit queda a decisión del owner (§9 de AGENTS.md).

## Next steps

1. **Commit pendiente de autorización del owner.** Por la envergadura (22 ficheros
   modificados + 3 nuevos) se proponen dos work units:
   - `refactor(http): make the REST controllers vendor-agnostic` → ADR-064, los nueve
     controllers, los tres tests de `app/` y los diagramas SVG.
   - `build: bump springdoc-openapi to 3.2.0 for Spring Framework 7` → ADR-065, `pom.xml`
     y los ajustes de versión en `AGENTS.md`, `README.md` y `skills/swagger-contracts/`.
   Este documento ODD (`odd/tasks/` + `odd/README.md`) puede ir en cualquiera de los dos,
   o en un tercero de documentación.
2. **Deuda que ADR-064 deja abierta** (no bloquea el cierre): las clases `@Configuration`
   que publican los casos de uso siguen con `@ConditionalOnBean`, que es donde aún vive la
   fragilidad de orden que originó ADR-052 (ADR-052 §6.1 / ADR-064 §6.1).
3. **Integración con Datom**: regenerar el cliente contra el documento OpenAPI servido por
   SpringDoc 3.2.0 y confirmar que el generador no necesita cambios (ADR-065 §6.1). El
   documento que Datom lee hoy devolvía 500, así que no hay contrato previo que preservar.
