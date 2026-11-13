# ADR-048: Desacoplar los adaptadores de referencia del albarán de compra del selector de vendor

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-09 |
| **Alcance** | `purchase/` — los tres adaptadores de referencia (`ProviderReferenceGateway`, `PaymentMethodReferenceGateway`, `ProductReferenceGateway`) se reubican en `purchase/infrastructure/gateway/` y pierden la condición `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`; `PurchaseNoteConfiguration` y `PurchaseNoteSyncController` condicionan solo con `ErpPurchaseNoteGateway`. Los tres **puertos** de `purchase` se renombran a `ErpPurchase<Capacidad>ReferenceGateway` (§2.6) para eliminar la homonimia con `provider` y `catalog`. `app/` — `PurchaseModuleWiringTest` y `ErpAdapterSelectorContractTest` certifican el nuevo contrato. `skills/` — la skill `erp-gateway-naming` registra la excepción de naming. |
| **Modifica** | **Enmienda ADR-047 §2.5** (D5 — "Selector único, dependencias Maven y nombre de bean"): los tres adaptadores de referencia de `purchase` **no** se activan con el selector `erp.adapter`, y el nombre de bean cualificado `purchaseWingestProductReferenceGateway` deja de existir. No modifica ADR-001 a ADR-047, ni el esquema de Wingest, ni las columnas físicas. **Aplica** ADR-005 (cada capacidad conserva a su dueño), ADR-008 (naming de puertos y adaptadores, con la excepción de §2.5), ADR-018 (selector único `erp.adapter`), ADR-047 (los tres adaptadores delegan en APIs públicas de otros módulos) y el principio OCP. |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md); [ADR-008](./ADR-008-erp-gateway-naming-convention.md); [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md); [ADR-047](./ADR-047-verificacion-existencia-referencias-albaran-compra.md) §2.2, §2.5, §2.6; |
| **Tracking** | [`odd/tasks/purchase-reference-gateways-ocp-decoupling.md`](../../../odd/tasks/purchase-reference-gateways-ocp-decoupling.md) |

---

## 1. Contexto

### 1.1 El defecto OCP

ADR-047 §2.5 decidió que los tres adaptadores de referencia de `purchase`
(`WingestProviderReferenceGateway`, `WingestPaymentMethodReferenceGateway`,
`WingestProductReferenceGateway`) se activaban con
`@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`, y
`PurchaseNoteConfiguration` y `PurchaseNoteSyncController` condicionaban con
`@ConditionalOnBean` de los cuatro puertos de `purchase`.

El problema es que esos tres adaptadores **no hablan con el ERP externo**.
Delegan en la API pública de aplicación del módulo que es dueño de la tabla
(`LocateProviderUseCase` de `provider`, `LocatePaymentMethodUseCase` de
`shared`, `LocateProductUseCase` de `catalog`). El vendor no aparece en su
código: aparece en el módulo dueño, que sí es el que decide qué adaptador de
vendor está activo.

Al atarlos al selector, la condición se cumple por accidente y no por
naturaleza. El día que exista un adaptador SQLpyme (ADR-004 lo anticipa), el
escenario es este:

1. `provider`, `shared` y `catalog` publican sus propios adaptadores
   SQLpyme y, con ellos, sus APIs públicas (`LocateProviderUseCase`,
   `LocatePaymentMethodUseCase`, `LocateProductUseCase`).
2. `purchase` publica su adaptador SQLpyme de `ErpPurchaseNoteGateway`.
3. Los tres adaptadores de referencia de `purchase` **desaparecen**, porque
   su condición `erp.adapter=wingest` ya no se cumple.
4. `PurchaseNoteConfiguration` no se activa, `SyncPurchaseNoteUseCase` no se
   publica, `PurchaseNoteSyncController` no se registra y
   `POST /api/purchase-notes/sync` **desaparece en silencio**: no es un 404 de
   ruta, es un endpoint que ya no está en el contexto.

El endpoint depende de un detalle de configuración de otro módulo. Eso es
exactamente lo que OCP prohíbe: el módulo que consume una capacidad no debería
saber cómo se selecciona el vendor de la tablas que consulta.

### 1.2 Lo que sí es vendor-dependent

No todos los adaptadores de `purchase` tienen el mismo perfil:

| Adaptador | ¿Lee/escribe tablas de Wingest? | ¿Vendor-dependent? |
|---|---|---|
| `WingestPurchaseNoteGateway` | Sí (`albfaccp`, `albfaclp`, `newcontador`) | Sí |
| `WingestPurchaseNoteAuditGateway` | Sí (`albfaccp`, `albfaclp`) | Sí |
| `WingestProviderReferenceGateway` | No (delega en `provider`) | No |
| `WingestPaymentMethodReferenceGateway` | No (delega en `shared`) | No |
| `WingestProductReferenceGateway` | No (delega en `catalog`) | No |

La distinción no es cosmética: es la frontera entre "hablo con el ERP externo"
y "consumo una capacidad de otro módulo".

---

## 2. Decisiones

### 2.1 D1 — Los tres adaptadores de referencia son neutrales de vendor

Se reubican y renombran:

| Antes | Ahora |
|---|---|
| `purchase/infrastructure/erp/wingest/gateway/WingestProviderReferenceGateway` | `purchase/infrastructure/gateway/ProviderReferenceGateway` |
| `purchase/infrastructure/erp/wingest/gateway/WingestPaymentMethodReferenceGateway` | `purchase/infrastructure/gateway/PaymentMethodReferenceGateway` |
| `purchase/infrastructure/erp/wingest/gateway/WingestProductReferenceGateway` | `purchase/infrastructure/gateway/ProductReferenceGateway` |

Los tres son `@Component` **incondicionales**: no declaran
`@ConditionalOnProperty`. El paquete `purchase/infrastructure/gateway/` —fuera
del subárbol `erp/wingest/`— dice en el sitio lo que el código dice: no hay
vendor aquí.

El nombre de la clase ya no lleva el prefijo de vendor porque el adaptador no
habla con un vendor: habla con la API pública de un módulo. El sufijo `Gateway`
se mantiene, y también el prefijo `Erp` de los puertos
(`ErpPurchaseProviderReferenceGateway`,
`ErpPurchasePaymentMethodReferenceGateway`,
`ErpPurchaseProductReferenceGateway`), porque el **puerto** sigue siendo la
puerta a un ERP externo —lo que cambia es quién la implementa y desde dónde
(§2.6).

### 2.2 D2 — Solo los adaptadores que tocan tablas de Wingest conservan el selector

`WingestPurchaseNoteGateway` y `WingestPurchaseNoteAuditGateway` **mantienen**
`@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`: leen y
escriben `albfaccp`, `albfaclp` y `newcontador`, y son el punto donde el
vendor entra en `purchase`. El selector global `erp.adapter` (ADR-018) sigue
siendo **el único** selector del repositorio.

### 2.3 D3 — La condición de la capacidad se reduce al puerto de persistencia

`PurchaseNoteConfiguration` y `PurchaseNoteSyncController` pasan de
`@ConditionalOnBean({ErpPurchaseNoteGateway,
ErpPurchaseProviderReferenceGateway,
ErpPurchasePaymentMethodReferenceGateway,
ErpPurchaseProductReferenceGateway})` a
`@ConditionalOnBean(ErpPurchaseNoteGateway.class)`.

La razón es la misma: los tres puertos de referencia **siempre** tienen
adaptador, así que enumerarlos en la condición no añade información: la
condición real de la capacidad es "existe el adaptador de persistencia del
albarán de compra". Con D1 + D3, un adaptador SQLpyme de
`ErpPurchaseNoteGateway` en `purchase` reactiva la capacidad completa sin
tocar ni el `purchase` ni el `app`.

### 2.4 D4 — La colisión de nombres de bean desaparece

ADR-047 §2.5 resolvió la colisión de nombres con
`@Component("purchaseWingestProductReferenceGateway")`, porque `catalog` publica
una clase `WingestProductReferenceGateway` para su propio puerto de referencia
de artículo.

Con el renombrado, el bean de `purchase` se llama `productReferenceGateway` y
el de `catalog` se sigue llamando `wingestProductReferenceGateway`: no hay
colisión y **no hace falta cualificar el nombre**. El bean cualificado
`purchaseWingestProductReferenceGateway` desaparece del contexto.

### 2.5 D5 — La excepción de naming, y por qué es una excepción de verdad

ADR-008 y la skill `erp-gateway-naming` fijan la convención
`Erp<Capability>Gateway` (puerto) y `<Vendor><Capability>Gateway` (adaptador), y
marcan como anti-patrón un adaptador sin vendor ("the adapter claims to be
vendor-agnostic, which contradicts the whole pattern").

Esa regla tiene un supuesto implícito: **todo adaptador implementa un puerto
hacia el ERP externo**, y por eso necesita un vendor que lo calle. Los tres
adaptadores de referencia de `purchase` no cumplen ese supuesto: no son
adaptadores de vendor, son **delegadores de una capacidad de otro módulo**, y
por diseño no pueden llevar vendor (llevarlo sería mentir sobre lo que hacen:
no son "el adaptador Wingest de la referencia de proveedor", son "la referencia
de proveedor tal como la publica el módulo dueño").

La skill registra la excepción con su criterio y su verificación: un adaptador
que **no** accede a ninguna tabla del ERP externo no se ata al selector, y su
nombre no lleva prefijo de vendor. El guard que lo certifica es
`ErpAdapterSelectorContractTest.purchase_reference_adapters_do_not_bind_to_the_vendor_selector`.

Lo que **no** cambia: los puertos siguen llamándose `Erp<Capability>Gateway`,
el sufijo `Gateway` sigue siendo obligatorio, y el vendor sigue sin aparecer en el puerto.
El módulo dueño conserva su adaptador de vendor: `WingestProviderGateway`,
`WingestPaymentMethodGateway`, `catalog`'s `WingestProductReferenceGateway`.

### 2.6 D6 — Los tres puertos de `purchase` se renombran por capacidad

Los tres puertos de `purchase` compartían **nombre simple** con los puertos de
los módulos dueños: `ErpProviderReferenceGateway` existía en `purchase/` y en
`provider/`, y `ErpProductReferenceGateway` en `purchase/` y en `catalog/`. Dos
interfaces distintas con el mismo nombre simple son un defecto de lectura
aunque compilen: el import deja de ser unívoco y el revisor tiene que
desambiguar a mano.

La desambiguación es **por capacidad**, no eliminando el prefijo `Erp`:

| Antes | Ahora |
|---|---|
| `purchase/application/ports/ErpProviderReferenceGateway` | `purchase/application/ports/ErpPurchaseProviderReferenceGateway` |
| `purchase/application/ports/ErpPaymentMethodReferenceGateway` | `purchase/application/ports/ErpPurchasePaymentMethodReferenceGateway` |
| `purchase/application/ports/ErpProductReferenceGateway` | `purchase/application/ports/ErpPurchaseProductReferenceGateway` |

El prefijo `Erp` se conserva por §2.5 (el puerto sigue siendo la puerta a un
ERP externo) y la forma `Erp<Capability>Gateway` se conserva por ADR-008 §2: lo
que cambia es que `<Capability>` lleva ahora el calificador `Purchase`, que es
lo que hace único el nombre. Los **adaptadores no se renombran**:
`ProviderReferenceGateway`, `PaymentMethodReferenceGateway` y
`ProductReferenceGateway` siguen siendo neutrales de vendor por §2.1, y ningún
puerto queda homónimo con otro módulo.

---

## 3. Consecuencias

### 3.1 Positivas

- El endpoint `POST /api/purchase-notes/sync` deja de depender de la
  configuración de vendor de `provider`, `shared` y `catalog`. Cambiar de
  adaptador no lo hace desaparecer.
- El nombre del adaptador dice lo que hace: `ProviderReferenceGateway` es "la
  referencia de proveedor", no "el adaptador Wingest de la referencia de
  proveedor".
- La frontera vendor/no-vendor queda legible en el árbol de paquetes:
  `purchase/infrastructure/gateway/` (neutral) frente a
  `purchase/infrastructure/erp/wingest/gateway/` (vendor).
- La colisión de nombres de bean con `catalog` deja de existir por diseño y no
  por una cualificación.

### 3.2 Costes

- Los tres adaptadores de referencia se construyen siempre. Si el módulo dueño
  no publica su API pública (porque su adaptador de vendor no está activo), el
  contexto no arranca con un `NoSuchBeanDefinitionException` **explícito** en
  lugar de desaparecer en silencio. Es el mismo contrato que ya respeta el resto
  del bridge: `provider`, `catalog` y `shared` publican sus APIs públicas en
  función de su gateway, y el repositorio despliega con un único vendor
  activo (ADR-004 §1, ADR-018 §3.3).
- El nombre de los adaptadores se aparta del patrón `<Vendor><Capability>Gateway`
  y necesita la excepción explícita de §2.5.

### 3.3 Fuera de alcance

- `sales` tiene los mismos guards (cliente, forma de pago, artículo) con el
  mismo perfil. Su desacoplamiento es el mismo cambio en otro módulo y **no**
  se hace aquí: cada módulo se mueve en su propia rama y su propio ADR.
- `provider`, `catalog` y `shared` no cambian: sus adaptadores de vendor
  siguen atados al selector, que es lo correcto.

---

## 4. Alternativas descartadas

1. **Duplicar los adaptadores por vendor** (`SqlpymeProviderReferenceGateway`,
   `WingestProviderReferenceGateway`): mantiene la condición, pero multiplica
   clases que no contienen código de vendor — delegan en la misma API pública.
   Viola DRY sin ganar nada.
2. **Dejar los adaptadores como estaban y cambiar solo las condiciones de la
   configuración**: el endpoint seguiría desapareciendo, porque
   `ErpPurchaseProviderReferenceGateway` y compañía no se resolverían. El
   síntoma se tapa, la causa sigue.
3. **Mover la verificación de referencias a los módulos dueños** (que
   `provider` exponga "existe un proveedor con estos datos" en el albarán):
   duplica el modelo de la nota en cada módulo dueño y rompe la regla de
   "un módulo de negocio consume otro por su API pública" en el sentido
   inverso. El guard pertenece a quien compone la nota.

---

## 5. Trazabilidad

- Requisito funcional: **RF-8** (`docs/requirements/SPEC.md`).
- Documento de seguimiento:
  [`odd/tasks/purchase-reference-gateways-ocp-decoupling.md`](../../../odd/tasks/purchase-reference-gateways-ocp-decoupling.md).
- Auditoría de origen: hallazgo OCP de la auditoría SOLID & DRY (`TASK-04`).

| Comportamiento | Test |
|---|---|
| El proveedor existe / no existe (guard del albarán de compra) | `ProviderReferenceGatewayTest` |
| La forma de pago existe / no existe | `PaymentMethodReferenceGatewayTest` |
| El artículo existe / no existe; un código rechazado por el invariante responde `false` | `ProductReferenceGatewayTest` |
| Los tres adaptadores de referencia **no** se atan al selector de vendor | `ErpAdapterSelectorContractTest.purchase_reference_adapters_do_not_bind_to_the_vendor_selector` |
| Los dos adaptadores de persistencia y de auditoría **sí** se atan al selector | `ErpAdapterSelectorContractTest.wingest_adapter_binds_to_the_single_global_selector` |
| Los puertos de referencia resuelven al adaptador neutral en el contexto real de `app` | `PurchaseModuleWiringTest.thePurchaseReferencePortsResolveToTheVendorNeutralReferenceAdapters` |
| El endpoint `POST /api/purchase-notes/sync` sigue registrado y publicado | `PurchaseModuleWiringTest` |
| El ciclo de vida completo del albarán de compra contra SQL Server real | `PurchaseNoteLifecycleIT` |
