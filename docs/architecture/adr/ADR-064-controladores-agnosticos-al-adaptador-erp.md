# ADR-064: Los controllers REST son agnósticos al adaptador ERP activo

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-15 |
| **Alcance** | Los nueve controllers REST de `catalog/`, `customer/`, `provider/`, `sales/` y `purchase/`: pierden `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`. Actualiza los tests de wiring de `app/` (`ErpAdapterSelectorContractTest`, `ControllerPublicationByAdapterTest`, `ControllerPublicationInApplicationContextTest`). **No toca** las clases `@Configuration` que publican los casos de uso (`CustomerConfiguration`, `ProviderConfiguration`, `CatalogConfiguration`, `SalesNoteConfiguration`, `PurchaseNoteConfiguration`, `PurchaseNoteDeleteConfiguration`, `PurchaseNoteAuditConfiguration`), que siguen condicionadas por bean. |
| **Modifica** | No modifica ADR-001 a ADR-063. **Enmienda ADR-052** (los controllers se publican por el selector) y, por extensión, su §2.2 (el contrato del selector deja de abarcar los controllers) y su §5 (criterios de verificación). |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §2.7, §9 (OpenAPI: el contrato refleja lo que el bridge sirve); [ADR-004](./ADR-004-coexistencia-multiples-adaptadores-erp-externo.md) §1, §2.3, §4.1 (vendorización por configuración, no por código); [ADR-008](./ADR-008-erp-gateway-naming-convention.md); [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md); [ADR-052](./ADR-052-controller-publication-by-erp-adapter.md); [ADR-051](./ADR-051-port-segregation-write-and-reference-reads.md); [ADR-059](./ADR-059-convencion-de-casos-de-uso-sin-interfaces-ficticias.md) |
| **Tracking** | [`odd/tasks/controller-vendor-neutrality.md`](../../../odd/tasks/controller-vendor-neutrality.md) |

---

## 1. Contexto

[ADR-052](./ADR-052-controller-publication-by-erp-adapter.md) sustituyó, en los nueve
controllers, la condición `@ConditionalOnBean(<puerto ERP>.class)` por:

```java
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
```

El objetivo de ADR-052 era legítimo y sigue vigente: **que un fallo de cableado reviente
el arranque** en lugar de borrar el endpoint en silencio del OpenAPI que lee Datom. Los
tres defectos que motivaron la decisión —endpoint borrado en silencio, condición dependiente
del orden y duplicación de la fuente de verdad de vendorización— eran reales.

El problema es la **solución**. Para conseguir el fail-fast, ADR-052 ató el borde HTTP a un
literal de vendor. Tres consecuencias no fueron intencionadas:

1. **El endpoint desaparece con el vendor nuevo.** Con `erp.adapter=sqlpyme` y un
   `SqlpymeCustomerGateway` cableado, `CustomerConfiguration` —que se condiciona por
   `@ConditionalOnBean(ErpCustomerGateway.class)`— sí publica `SyncCustomerUseCase`, pero
   `CustomerController` no se registra: la ruta desaparece del documento OpenAPI y Datom
   recibe un 404. La neutralidad de vendor existe en `application/` (los puertos no conocen
   al ERP) y se rompe justo en la frontera HTTP, que es donde no debe romperse.

2. **Cada vendor nuevo obliga a editar nueve controllers.** Es la opposite de lo que
   ADR-004 §4.1 declara como positivo —"cambio de ERP = cambio de config, no de código"— y
   de lo que ADR-018 §3.1.1 asegura —"el estado ERP mixto es imposible por construcción"—:
   con la condición en el controller, el estado mixto no es imposible, sólo está escrito
   nueve veces.

3. **El fail-fast no necesitaba la condición.** ADR-052 §4 descartó la alternativa
   "publicar los controllers sin condición y resolver el ERP en runtime" porque "movería el
   fallo del arranque a la primera petición". Esa alternativa empuja **dos decisiones en un
   solo paquete**: "sin condición" y "resolver en runtime". Desacopladas, la segunda ya es
   la arquitectura vigente —la resolución del ERP ocurre en el arranque, en los adaptadores—
   y la primera no altera el momento del fallo.

La condición, además, es una **segunda fuente de verdad**: ADR-018 §2.3 ya decidió que
`erp.adapter` selecciona un *vendor*, y que "la capacidad decide de qué se habla
(`ErpCustomerGateway`, `ErpProviderGateway`…) y sigue siendo responsabilidad de los puertos
y adaptadores". Un controller no es una capacidad: es el borde HTTP del bridge, y su
contrato con Datom no cambia con el ERP Externo.

## 2. Decisión

**Los nueve controllers REST se publican sin ninguna condición de vendor.** No llevan
`@ConditionalOnProperty`, no llevan `@ConditionalOnBean`, y no importan
`org.springframework.boot.autoconfigure.condition.ConditionalOnProperty`.

```java
@RestController
@RequestMapping("/api/customers")
public class CustomerController { … }
```

La vendorización se queda donde ya estaba: **en los adaptadores secundarios**, que siguen
activándose con `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`.

### 2.1 El fail-fast se conserva: cambia el mecanismo, no el momento

El fail-fast ya no es una propiedad de la anotación del controller, sino una propiedad de
la **cadena de cableado**, y sigue ocurriendo en el arranque:

```
erp.adapter = <vendor sin adaptador cableado>
  → no hay bean ErpCustomerGateway
    → CustomerConfiguration (@ConditionalOnBean) no publica SyncCustomerUseCase
      → CustomerController no puede resolver su dependencia de constructor
        → NoSuchBeanDefinitionException / UnsatisfiedDependencyException al arrancar
```

La diferencia con ADR-052 es que **esta cadena no depende de una lista de vendors**: no
hay que tocar nueve controllers para que el contrato siga siendo cierto cuando llegue el
vendor nuevo. Es la misma propiedad que ADR-018 §3.3 ya exige para los adaptadores
("si `erp.adapter` vale un vendor que no existe, el contexto falla al startup"), extendida
al borde HTTP.

### 2.2 Consecuencia sobre el contrato OpenAPI

El documento OpenAPI que consume Datom deja de depender del valor de `erp.adapter`. Con
un vendor cableado, el contrato es el mismo: los nueve endpoints y sus DTOs no cambian. Lo
único que cambia al cambiar de vendor es la implementación que hay detrás del puerto.

Esto **no** contradice ADR-002 §2.7 / §9 ("un endpoint que no se publica no está en el
contrato"): la condición sigue siendo la de "hay un ERP Externo conectado y cableado", que
es la que decide si el bridge puede atender una petición. Lo que desaparece es la
condición artificial "y ese ERP es *este* vendor".

### 2.3 Lo que esta ADR **no** cambia

- Las clases `@Configuration` que publican los casos de uso **siguen usando
  `@ConditionalOnBean`** (ADR-052 §2.1). La fragilidad de orden que ADR-052 identified en
  ellas sigue abierta y es su seguimiento §6.1, ahora con más urgencia: es el único punto
  donde el cableado depende todavía del estado del registro de beans.
- Los **adaptadores** no cambian. `@ConditionalOnProperty(name = "erp.adapter",
  havingValue = "wingest")` sigue siendo la forma de seleccionar el vendor (ADR-018,
  ADR-008, skill `erp-gateway-naming`).
- `ErpAdapterSelectorContractTest` sigue certificando que **los adaptadores** se ligan al
  selector global único; lo que cambia es su aserción sobre los controllers (§5).

## 3. Consecuencias

### Positivas

1. **El borde HTTP es agnóstico.** El contrato con Datom es el mismo con cualquier ERP
   Externo conectado.
2. **El fail-fast se conserva y se generaliza.** Funciona con cualquier vendor, presente
   o futuro, sin tocar código.
3. **Una sola fuente de verdad.** `erp.adapter` decide en los adaptadores; el controller no
   vuelve a decidir.
4. **OCP restaurado en el borde.** Añadir un vendor es un adaptador nuevo, no nueve
   ediciones de controllers.
5. **El contrato OpenAPI deja de depender de la configuración de vendor.**

### Negativas

1. **El controller se registra siempre que se escanea.** En un contexto donde el caso de
   uso no existe, el endpoint no desaparece en silencio: el arranque falla. Es el
   comportamiento buscado (fail-fast), pero es un cambio observable respecto de ADR-052,
   donde el controller simplemente no se registraba.
2. **La fragilidad de orden de `@ConditionalOnBean` en las `@Configuration` queda
   expuesta.** Sin la condición en el controller, una clase `@Configuration` no publicada
   ya no puede "esconderse": el arranque falla. Es mejor, pero convierte un defecto latente
   en un fallo de arranque — que es exactamente el objetivo.
3. **Los tests de slice de módulo que fijan `erp.adapter=wingest` siguen siendo válidos**
   pero su razón de ser desaparece: la propiedad ya no gobierna la publicación del
   controller. Se pueden limpiar en un cambio posterior.

## 4. Alternativas descartadas

1. **Mantener `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")` en los
   controllers.** Rechazada: rompe la neutralidad del borde HTTP, obliga a editar nueve
   controllers por vendor y contradice ADR-004 §4.1.
2. **Volver a `@ConditionalOnBean(<puerto ERP>.class)` en los controllers.** Rechazada: es
   el defecto que originó ADR-052 —borra el endpoint en silencio y depende del orden.
3. **Controller sin condición pero con dependencia opcional (`ObjectProvider<SyncCustomerUseCase>`),
   resolviendo el vendor en runtime.** Rechazada: rechaza explícitamente el fail-fast
   (ADR-052 §4) y devuelve el fallo al runtime, que es lo que ADR-052 quiso evitar.
4. **Un `Condition` propio ("hay algún adaptador ERP activo").** Rechazada: más ceremonia
   que la Opción A para el mismo efecto. El efecto ya se consigue sin condición alguna,
   porque la ausencia del caso de uso **es** la ausencia del adaptador.
5. **Migrar también las clases `@Configuration` al selector (`@ConditionalOnProperty`) en
   esta misma ADR.** Rechazada por alcance: affectaría a ocho ficheros más y a tres tests de
   gate, y arrastraría el mismo problema de vendorismo a la capa de casos de uso. Queda como
   seguimiento (§6.1).

## 5. Verificación

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw test
```

Criterios de aceptación comprobados:

- `grep -rn "@ConditionalOnProperty" */src/main/java | grep -i controller` → **sin
  resultados**. Ningún controller conoce un vendor.
- `grep -rn "ConditionalOnProperty" */src/main/java | grep -v controller` → los adaptadores
  siguen condicionados por el selector global.
- `ErpAdapterSelectorContractTest` verifica que los nueve controllers **no** declaran
  `@ConditionalOnProperty` ni `@ConditionalOnBean`, y que los adaptadores sí se ligan al
  selector.
- `ControllerPublicationByAdapterTest` verifica, por contexto, que cada controller **se
  publica** con `erp.adapter=wingest`, con `erp.adapter=sqlpyme` y con el selector ausente
  —siempre que su caso de uso exista— y que **el contexto falla** (`NoSuchBeanDefinitionException`)
  cuando el caso de uso no está cableado.
- `ControllerPublicationInApplicationContextTest` verifica, en el contexto real de la
  aplicación, que los nueve controllers existen y tienen su mapeo de endpoint registrado.

## 6. Seguimiento

1. **Migrar las clases `@Configuration` de los casos de uso** a un mecanismo que no dependa
   del orden de registro (heredado de ADR-052 §6.1), de modo que la vendorización del
   cableado quede también en el lado adaptador.
2. Limpiar los tests de slice de módulo que fijan `erp.adapter=wingest` por la razón
   heredada de ADR-052.
3. Valorar un valor por defecto explícito o un aviso de arranque cuando `erp.adapter` no
   está definido (heredado de ADR-052 §6.2).
4. Los documentos de diseño históricos de `sales/` y `purchase/` describen el estado en
   su fecha de redacción y no se reescriben; esta ADR es su referencia vigente.
