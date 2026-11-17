# ADR-068: Consumo directo de la API pública de aplicación — la resolución de referencias del albarán de compra

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-17 |
| **Alcance** | `purchase/`: la resolución de las referencias externas del albarán de compra (proveedor, forma de pago, artículo) pasa de tres puertos `ErpPurchase*ReferenceGateway` y sus tres adaptadores (`purchase/infrastructure/gateway/`) al **consumo directo de la API pública de aplicación** del módulo dueño (`LocateProviderUseCase`, `LocateProductUseCase`) y a un resolver de aplicación (`PurchaseNotePaymentMethodResolver`). Se borran los seis tipos y sus tres tests. `skills/erp-gateway-naming/`: la excepción del "adaptador delegante" (§2.1) se retira y queda sustituida por la regla canónica. `app/`: el test de cableado y el contrato del selector se actualizan. |
| **Modifica** | No modifica ADR-001 a ADR-066. **Enmienda ADR-063** (§2.6: la paridad compra–venta alcanza también la resolución de referencias). **ADR-047 y ADR-048 quedan como registro histórico**: esta ADR retira el tipo de componente que LK-47/048 normative, pero no reescribe su historia. |
| **Decisiones relacionadas** | [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) (cada capacidad conserva a su dueño); [ADR-008](./ADR-008-erp-gateway-naming-convention.md); [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md) (el selector único `erp.adapter`); [ADR-031](./ADR-031-verificacion-existencia-cliente-antes-de-persistir-albaran.md) / [ADR-032](./ADR-032-verificacion-existencia-forma-pago-antes-de-persistir-albaran.md) / [ADR-033](./ADR-033-verificacion-existencia-articulo-antes-de-persistir-albaran.md) (los precedentes de `sales`); [ADR-047](./ADR-047-verificacion-existencia-referencias-albaran-compra.md) §2.2 (la regla); [ADR-048](./ADR-048-desacoplar-adaptadores-referencia-compra-del-selector-vendor.md) (el registro histórico de los adaptadores delegantes); [ADR-057](./ADR-057-demarcacion-transaccional-y-logging-en-los-adaptadores-erp.md) (la demarcación vive en el adaptador); [ADR-059](./ADR-059-convencion-casos-de-uso-sin-interfaces-ficticias.md); [ADR-063](./ADR-063-paridad-estructural-y-de-reglas-de-negocio-albaran-compra-ventas.md) |
| **Tracking** | [`odd/tasks/purchase-canonical-references.md`](../../../odd/tasks/purchase-canonical-references.md) |

---

## 1. Contexto

### 1.1 La regla ya escrita

**ADR-047 §2.2** fija la regla del repositorio:

> un módulo de negocio consume otro módulo de negocio únicamente a través de su **API pública
> de aplicación** —un caso de uso en la capa `application` del dueño—, nunca a través de su
> paquete `infrastructure` ni de su puerto `Erp*Gateway`.

`sales` la cumple con tres llamadas directas (`LocateCustomerUseCase`,
`LocateProductUseCase`) y un resolver en su propia capa de aplicación
(`SalesNotePaymentMethodResolver`); `customer` y `provider` la cumplen con llamadas directas a
`LocatePaymentMethodUseCase` y `LocatePostalCodeUseCase`.

### 1.2 Lo que hacía `purchase`

`purchase` cumplía la regla **y** le ponía encima una fachada propia de seis tipos:

| Tipo de `purchase` | Lo que hacía | Su equivalente en `sales` |
|---|---|---|
| `ErpPurchaseProviderReferenceGateway` + `ProviderReferenceGateway` | `existsProvider(Code)` → `LocateProviderUseCase.existsByCode(Code)` | llamada directa a `LocateCustomerUseCase` |
| `ErpPurchaseProductReferenceGateway` + `ProductReferenceGateway` | `existsProduct(ProductSku)` → `LocateProductUseCase.existsBySku(ProductSku)` | llamada directa a `LocateProductUseCase` |
| `ErpPurchasePaymentMethodReferenceGateway` + `PaymentMethodReferenceGateway` | `resolve(PaymentMethod)` → `LocatePaymentMethodUseCase.locate(name)` + traducción del error sellado | `SalesNotePaymentMethodResolver` |

Los dos primeros eran **passthrough puros**: ni una línea de lógica propia. El tercero
**duplicaba** `SalesNotePaymentMethodResolver` (mismo `switch` sobre `PaymentMethodError`, misma
regla "sin forma de pago → `null`") y sólo cambiaba el nombre de las excepciones.

### 1.3 Por qué existían (historia, no necesidad)

1. Los tres puertos de `purchase` estaban **declarados sin adaptador** (ADR-047 §1.1) y el
   endpoint `POST /api/purchase-notes/sync` estaba **dormido**: sin adaptador, la condición
   `@ConditionalOnBean` de la configuración no se cumplía y el controller no se registraba.
2. ADR-047 §2.2 los rellenó con adaptadores que delegan en las APIs públicas — el camino
   correcto — pero, al hacerlo **sobre un puerto propio**, dejó la duplicación de la puerta.
3. ADR-048 §2.1–§2.4 los movió a `purchase/infrastructure/gateway/` y les quitó el
   `@ConditionalOnProperty(erp.adapter=wingest)` (son neutrales de vendor: no tocan ninguna tabla
   de Wingest); §2.6 D6 renombró los puertos a `ErpPurchase<Capacidad>ReferenceGateway` para
   evitar la homonimia con los adaptadores de referencia de `provider` y `catalog`.

La fachada no aportaba vendor-neutralidad (eso ya lo garantizaba que delegaran en el módulo
dueño) ni traducción del error sellado (que `sales` resuelve en su propia capa de aplicación): sólo
añadía un nombre, una indirección y una duplicación.

### 1.4 El coste de la duplicación

Cada referencia se resolvía por dos caminos distintos según el módulo, y la regla de ADR-047
—que un módulo consume **otro** módulo por su API pública— quedaba violada en apariencia: el
puerto `ErpPurchaseProviderReferenceGateway` **parecía** una puerta a un ERP que no existe. Un
lector no podía saber si `purchase` hablaba con Wingest o con `provider` al mirar el caso de uso.

## 2. Decisión

**`purchase` consume sus referencias externas como los otros tres módulos de negocio**: la API
pública de aplicación del módulo dueño, directamente o a través de un resolver en su propia capa
de aplicación.

### 2.1 El resolver de aplicación

Nuevo `purchase/application/usecase/PurchaseNotePaymentMethodResolver`, **homólogo 1:1** de
`SalesNotePaymentMethodResolver`, con las excepciones de compra:

| Error del catálogo (`PaymentMethodError`) | Excepción | HTTP |
|---|---|---|
| `NotFound` | `PurchaseNotePaymentMethodNotFoundException` | 422 `payment_method_not_found` |
| `Validation` | `InvalidPurchaseNoteValueException` | 422 `validation` |
| `Technical` | `PurchaseNotePaymentMethodLookupException` | 503 `technical_error` |

La guarda de nulo es la de compra (`paymentMethod == null || paymentMethod.paymentMethod() == null`
→ `null`), ligeramente más estricta que la de `sales`. El resolver **no** lleva
`@Transactional`: la demarcación vive en el adaptador del dueño (ADR-057), y la capa de
aplicación no puede importar Spring (guard del build).

### 2.2 Consumo directo

`SyncPurchaseNoteUseCase` recibe `LocateProviderUseCase` y `LocateProductUseCase` (llamadas
directas) y el resolver (para la forma de pago, cuyo error sellado hay que traducir).
`PurchaseNoteAuditor` recibe el mismo resolver, porque la auditoría construye el lado esperado
de la comparación con la misma proyección que usaría el write path.

### 2.3 El bean del resolver

`PurchaseNotePaymentMethodResolver` se publica en una configuración **no condicionada**
(`PurchaseNoteReferenceConfiguration`), sin `@ConditionalOnBean` ni `@ConditionalOnProperty`.
Razón: la capacidad de resolver la forma de pago existe **whatever the active vendor is**
(el invariante que ADR-048 §2.1 defendía), y así las dos configuraciones de `purchase` —la de
sincronización y la de auditoría— la inyectan **sin acoplarse entre sí**. Un bean atado al
selector `erp.adapter` podría hacer desaparecer una capacidad del contexto y llevarse por
delante el endpoint, que es exactamente el defecto OCP que ADR-048 documentó.

### 2.4 Lo que se borra

`ErpPurchaseProviderReferenceGateway`, `ErpPurchasePaymentMethodReferenceGateway`,
`ErpPurchaseProductReferenceGateway`, `ProviderReferenceGateway`,
`PaymentMethodReferenceGateway`, `ProductReferenceGateway` (y el paquete
`purchase/infrastructure/gateway/` completo), más sus tres tests unitarios. La cobertura de la
traducción del error sellado pasa al test del resolver.

### 2.5 Lo que no cambia

- El **orden de guardas**: albarán facturado → proveedor → forma de pago → artículos →
  persistencia.
- Los **status HTTP**: 409 `already_invoiced`, 422 `provider_not_found`, 422
  `payment_method_not_found`, 422 `product_not_found`, 422 `validation`, 503 `technical_error`.
- El **contrato HTTP con Datom**: no se toca ni un nombre de propiedad.
- Las **API públicas de los dueños** (`LocateProviderUseCase`, `LocateProductUseCase`,
  `LocatePaymentMethodUseCase`): no cambian.

## 3. Enmiendas

- **ADR-063 §2.6**: la paridad entre compra y venta alcanza ahora también la **resolución de
  referencias**: `sales` y `purchase` consumen las APIs públicas de sus dueños de la misma
  manera (directa o con un resolver en la capa de aplicación), y `purchase` ya no es el único
  módulo con una fachada de puertos propios.
- **ADR-047 §2.2 / ADR-048**: **no se reescriben**. La regla de ADR-047 §2.2 (consumo por la API
  pública) sigue vigente y es la que esta ADR aplica; ADR-048 queda como el registro histórico
  de los adaptadores delegantes que existieron entre ambas.
- **skill `erp-gateway-naming` §2.1**: la "excepción del adaptador delegante" se retira. En su
  lugar, la regla canónica: *un módulo consume otro módulo por la API pública de su dueño, o a
  través de un resolver en su propia capa de aplicación; no hay puerto ni adaptador propios en
  medio*. El diagnóstico 4 y el §2 de la skill dejan de hablar de "adaptadores delegantes".
- **AGENTS.md §7**: las filas de ADR-047 y ADR-048 secorrigen y se añade la de esta ADR.

## 4. Consecuencias

### Positivas

1. **Seis tipos menos** (tres puertos, tres adaptadores) y una duplicación menos: el mapeo del
   error sellado `PaymentMethodError` tiene **un** punto de traducción por módulo.
2. **`purchase` queda con la misma forma que `sales`, `customer` y `provider`**: la paridad que
   ADR-063 declara es ahora real en la resolución de referencias, no sólo en el contrato HTTP.
3. **La vendor-neutralidad deja de ser una promesa del código**: el dueño publica su adaptador
   detrás del selector y el consumidor sólo ve la API pública. Un cambio de vendor deja de
   tener tres adaptadores que reubicar.
4. **La skill `erp-gateway-naming` pierde su excepción**: la convención de nombres queda sin
   salvedades y sin el prefijo `Erp` aplicado a un puerto que no habla con ningún ERP.

### Negativas

1. **El caso de uso de compra depende de tipos de otros módulos** (`LocateProviderUseCase` de
   `provider`, `LocateProductUseCase` de `catalog`). Es el patrón de `sales` (ADR-031/033), pero
   implica las dependencias Maven `purchase → provider` y `purchase → catalog` (ADR-047 §2.5) y
   una dependencia de compilación cruzada entre módulos de negocio.
2. **El error sellado se traduce en el resolver, no en el owner's API**: `purchase` conoce la
   forma del error `PaymentMethodError` de `shared`. Es el mismo compromiso que asume `sales`.
3. **La configuración del resolver es una clase más** (`PurchaseNoteReferenceConfiguration`): el
   precio de que el bean no dependa del selector y lo compartan las dos configuraciones.

## 5. Alternativas descartadas

1. **Mantener los seis tipos** ("ya funcionan, no se tocan"). Rechazada: duplican lógica que ya
   vive en el dueño y contradicen la regla de ADR-047 §2.2 en la forma.
2. **Dejar el puerto y borrar sólo el adaptador** (el caso de uso dependería del puerto, y el
   puerto se implementaría con una lambda en el cableado). Rechazada: es un estado intermedio
   que no existe en ningún otro módulo y deja un puerto que no habla con ningún ERP.
3. **Mover el resolver a `purchase/infrastructure/`** con un `@Component`, para conservar el
   `@Transactional(readOnly = true)` del adaptador borrado. Rechazada: la demarcación
   transaccional ya la hace el adaptador del dueño (ADR-057), y un resolver en la capa de
   aplicación es lo que hace `sales`.
4. **Atar el bean del resolver al selector `erp.adapter`**. Rechazada: reproduce el defecto que
   ADR-048 documentó (un cambio de vendor haría desaparecer la capacidad del contexto).

## 6. Verificación

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl purchase test     # 397 tests, 0 fallos
./mvnw -pl purchase verify   # 397 tests + 21 ITs contra SQL Server real, 0 fallos
./mvnw test                  # reactor completo (9 módulos), BUILD SUCCESS
```

Criterios de aceptación comprobados:

- `grep -rn "ReferenceGateway" purchase/src app/src` → sólo quedan los adaptadores y puertos
  **de los módulos dueños** (`catalog`'s `WingestProductReferenceGateway`,
  `ErpProductReferenceGateway`; `provider`'s `ErpProviderReferenceGateway`), ninguno de `purchase`.
- `PurchaseNotePaymentMethodResolver` es el único punto donde se traduce `PaymentMethodError` a
  las excepciones HTTP de compra (test propio: `PurchaseNotePaymentMethodResolverTest`).
- Los status HTTP de los guards (422 `provider_not_found` / `payment_method_not_found` /
  `product_not_found`, 503 `technical_error`, 409 `already_invoiced`) no cambian: los tests
  existentes **no se reescribieron sus expectativas**, sólo los mocks.
- `app`: `PurchaseModuleWiringTest` certifica el cableado canónico y
  `ErpAdapterSelectorContractTest` conserva sus otros dos casos.

## 7. Seguimiento

1. **No hay tarea para Datom**: el contrato HTTP no cambia (a diferencia de ADR-067, que sí
   movió el tipo de `carrier.code`).
2. Vigilar la paridad compra–venta en la próxima auditoría SOLID & DRY: `sales` mantiene
   `SalesNotePostalCodeResolver` porque su albarán tiene dirección de envío (ADR-066); `purchase`
   no lo tiene porque `albfaccp` no guarda dirección (ADR-063 §3.3). Esa asimetría es
   **funcional**, no de patrón.
