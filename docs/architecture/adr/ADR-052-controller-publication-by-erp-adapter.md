# ADR-052: Los controllers REST se publican por el selector `erp.adapter`, no por la existencia de un bean

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-09 |
| **Alcance** | Los nueve controllers REST de `catalog/`, `customer/`, `provider/`, `sales/` y `purchase/`: `@ConditionalOnBean(<puerto ERP>.class)` → `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`. **No toca** las clases `@Configuration` que publican los casos de uso (`CustomerConfiguration`, `ProviderConfiguration`, `CatalogConfiguration`, `SalesNoteConfiguration`, `PurchaseNoteConfiguration`, `PurchaseNoteDeleteConfiguration`, `PurchaseNoteAuditConfiguration`), que siguen condicionadas por bean. |
| **Modifica** | No modifica ADR-001 a ADR-051. **Enmienda** ADR-018 (un único selector global `erp.adapter` para todos los módulos y capacidades): el selector pasa a gobernar también la **publicación de los endpoints**, no sólo la del adaptador. |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §2.7, §9 (OpenAPI: un endpoint que no se publica no está en el contrato); [ADR-008](./ADR-008-erp-gateway-naming-convention.md); [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md); [ADR-036](./ADR-036-eliminacion-albaran-venta-wingest.md), [ADR-044](./ADR-044-eliminacion-albaran-compra-wingest.md) (los endpoints DELETE); [ADR-050](./ADR-050-http-error-contract-standardization.md) |
| **Tracking** | [`odd/tasks/task-14-controller-property-binding.md`](../../../odd/tasks/task-14-controller-property-binding.md) |

---

## 1. Contexto

Los nueve controllers del bridge se anotaban con `@ConditionalOnBean`, condicionado al puerto ERP
que usan:

```java
@ConditionalOnBean(ErpCustomerGateway.class)   // customer
@ConditionalOnBean(ErpProviderGateway.class)   // provider
@ConditionalOnBean(ErpCatalogGateway.class)    // catalog
@ConditionalOnBean(ErpSalesNoteGateway.class)  // sales (sync + delete)
@ConditionalOnBean(ErpSalesNoteAuditGateway.class)  // sales (audit)
@ConditionalOnBean(ErpPurchaseNoteGateway.class)     // purchase (sync + delete)
@ConditionalOnBean(ErpPurchaseNoteAuditGateway.class) // purchase (audit)
```

`@ConditionalOnBean` se evalúa sobre el **estado actual** del registro de beans. Eso produce tres
defectos:

1. **Borra endpoints en silencio.** Si un bean interno falta —un `@Component` que no se escaneó, un
   `@ConditionalOnProperty` que no casó, un `@ComponentScan` mal escrito— el controller **no se
   registra**. No hay endpoint, no hay error, y el documento OpenAPI que lee Datom pierde la ruta sin
   que nadie se entere. Un bridge que pierde un endpoint en producción es un bridge que Datom no
   puede usar, y el síntoma es un 404 en el cliente de Datom, no un fallo de arranque.
2. **Es dependiente del orden.** La evaluación de `@ConditionalOnBean` ocurre durante el parseo de
   clases de configuración y el escaneo de componentes; el resultado depende de si la definición del
   bean condicionante ya estaba registrada en ese instante. Es una fragilidad conocida de Spring que
   aquí se paga en tiempo de arranque.
3. **Duplica la decisión de vendorización.** ADR-018 ya decidió que el selector global `erp.adapter`
   es la fuente de verdad de qué ERP está conectado, y 16 adaptadores se condicionan con
   `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`. Los controllers
   introducían una **segunda** forma de decidir lo mismo, con otra fuente de verdad.

## 2. Decisión

**Los nueve controllers se publican por el selector global**, igual que los adaptadores:

```java
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
```

Consecuencias:

1. **El fallo de cableado es fail-fast.** El controller se registra siempre que el selector está
   activo. Si le falta su caso de uso, Spring lanza `NoSuchBeanDefinitionException` **al arrancar**.
   Un defecto de wiring se ve en el arranque, no como un endpoint ausente en producción.
2. **Una sola fuente de verdad.** `erp.adapter` decide, y decide lo mismo para adaptadores y para
   endpoints.
3. **El contrato OpenAPI no se degrada en silencio.** Si un controller no se publica, es porque el
   selector no está activo —una decisión explícita de configuración— y no porque un bean interno
   faltara por error.

### 2.1 Lo que esta ADR **no** cambia

Las clases `@Configuration` que publican los casos de uso siguen usando `@ConditionalOnBean`. Su
condición decide **la existencia del caso de uso**, que es una decisión distinta de la publicación
del endpoint. Consecuencia buscada: si el caso de uso no se publica y el controller sí, el arranque
falla —que es el fail-fast de esta ADR—. Migrar también esas clases a `@ConditionalOnProperty` es una
tarea aparte (8 ficheros y 3 tests de gate) y se anota como seguimiento (§6).

### 2.2 El contrato del selector pasa a ser verificable

`app/` ya tenía `ErpAdapterSelectorContractTest`, que por reflexión verifica que cada adaptador
declara `name() == ["erp.adapter"]`, `havingValue() == "wingest"` y `prefix()` vacío. Esta ADR
extiende ese contrato a los **nueve controllers**, y añade un test de contexto que demuestra que
cada controller **está presente** con `erp.adapter=wingest` y **ausente** con otro valor o sin la
propiedad.

La aserción de presencia es la que protege contra la regresión: con `@ConditionalOnBean`, un fallo de
wiring interno producía "endpoint ausente" y ningún test lo detectaba.

## 3. Consecuencias

### Positivas

1. **Un error de cableado rompe el arranque**, con un `NoSuchBeanDefinitionException` accionable, en
   lugar de borrar un endpoint en silencio.
2. **Una sola decisión de vendorización** para adaptadores y endpoints (ADR-018).
3. **El contrato del selector es un test**, no una convención: nueve controllers verificados por
   reflexión y por contexto.
4. **El documento OpenAPI refleja exactamente los endpoints que el bridge sirve** bajo el selector
   activo.

### Negativas

1. **Un `erp.adapter` ausente o mal escrito sigue eliminando los nueve endpoints en silencio** —
   `@ConditionalOnProperty` no casa y el controller no se registra. El fail-fast cubre los errores de
   *wiring*, no los de *configuración del selector*. En `app/` el valor por defecto vive en
   `application.yml` (`erp.adapter: wingest`), así que un despliegue que sobrescriba ese fichero sin
   la propiedad sí puede quedarse sin endpoints.
2. **Los slice tests de módulo tuvieron que sets `erp.adapter=wingest` explícitamente** en las clases
   de test que dependían del controller escaneado, y eliminar el registro manual del controller donde
   coexisted con el escaneo (doble bean ⇒ *ambiguous mapping*).
3. **`@ConditionalOnProperty` sigue siendo una condición**: no es un mecanismo de autodetección del
   ERP. El bridge no "pregunta" qué ERP hay; la configuración lo declara.

## 4. Alternativas descartadas

1. **Dejar `@ConditionalOnBean` y añadir un test que verifique que los endpoints están presentes.**
   El test sólo verifica el caso sano; el defecto de `@ConditionalOnBean` es precisamente que su
   fallo es silencioso **y** dependiente del orden, así que un test puede pasar un día y fallar otro
   tras un cambio de wiring.
2. **`@ConditionalOnProperty` con `matchIfMissing = true`.** Haría que el bridge publicase los
   endpoints aunque no haya ERP configurado: es peor que el silencio, porque daría un 503 por cada
   llamada.
3. **Publicar los controllers sin condición y resolver el ERP en runtime.** Movería el fallo del
   arranque a la primera petición, y obligaría a cada endpoint a manejar el caso "no hay ERP".
4. **`@ConditionalOnExpression` sobre el selector.** Reimplementa a mano lo que
   `@ConditionalOnProperty` ya hace, y pierde la introspección por reflexión que usa el test de
   contrato.
5. **Migrar también las clases `@Configuration` en esta misma ADR.** Habría duplicado el alcance
   (8 ficheros más, 3 tests de gate) sin cambiar el comportamiento observable del bridge: el
   fail-fast ya se consigue con los controllers.

## 5. Verificación

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw test
```

Criterios de aceptación comprobados:

- `grep -rn "@ConditionalOnBean" */src/main/java | grep -i controller` → sin resultados.
- `grep -rn "@ConditionalOnProperty" */src/main/java | grep -i controller` → **9** resultados, todos
  con `name = "erp.adapter"` y `havingValue = "wingest"`.
- `ErpAdapterSelectorContractTest` verifica la condición y la **ausencia** de `@ConditionalOnBean` en
  los nueve controllers.
- `ControllerPublicationByAdapterTest` verifica, por contexto, la presencia con `erp.adapter=wingest`
  y la ausencia con otro valor y sin la propiedad.
- `ControllerPublicationInApplicationContextTest` verifica, en el **contexto real** de la aplicación,
  que los nueve controllers existen **y** tienen su mapeo de endpoint registrado.

## 6. Seguimiento

1. **Migrar las clases `@Configuration` de los casos de uso a `@ConditionalOnProperty`**, para que el
   selector sea la única fuente de verdad del cableado y no sólo de la publicación.
2. **Valorar un valor por defecto explícito o un aviso de arranque** cuando `erp.adapter` no está
   definido, para que un error de configuración no se confunda con "no hay ERP".
3. Revisar si el criterio "fail-fast" debe extenderse a los slice tests de los módulos (un caso de uso
   no publicado que nadie detecta).
