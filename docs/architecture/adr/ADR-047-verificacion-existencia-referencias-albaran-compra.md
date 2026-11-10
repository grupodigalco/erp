# ADR-047: Verificación de la existencia de las referencias del albarán de compra en Wingest antes de persistir

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-07 |
| **Alcance** | `provider/` — API pública de existencia del proveedor (`LocateProviderUseCase`, `LocateProviderUseCaseImpl`), nuevo método `ErpProviderGateway.existsByCode(Code)` y su implementación en `WingestProviderGateway` (`proveedo`, `CODPRO`), bean publicado en `ProviderConfiguration`. `purchase/` — tres adaptadores de referencia (`WingestProviderReferenceGateway`, `WingestPaymentMethodReferenceGateway`, `WingestProductReferenceGateway`) y las dependencias Maven `purchase → provider` y `purchase → catalog`. `app/` — `PurchaseModuleWiringTest` certifica que `PurchaseNoteConfiguration`, `SyncPurchaseNoteUseCase` y `PurchaseNoteSyncController` son beans y que el handler `POST /api/purchase-notes/sync` existe. |
| **Modifica** | No modifica ADR-001 a ADR-046, ni el esquema de Wingest, ni las columnas físicas. **Aplica** ADR-005 (patrón de adaptadores cross-ERP: cada capacidad conserva a su dueño), ADR-018 (selector único `erp.adapter`), ADR-028 (el catálogo `forpag` es de `shared/`) y ADR-031/ADR-032/ADR-033 (guard de existencia y consumo de APIs públicas de otros módulos, extendidos del albarán de venta al de compra). |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md); [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md); [ADR-021](./ADR-021-shared-wingest-mapping-utilities.md); [ADR-028](./ADR-028-unificacion-mapeo-formas-pago-wingest.md); [ADR-031](./ADR-031-verificacion-existencia-cliente-antes-de-persistir-albaran.md) (precedente: `sales` consume la API pública de `customer`); [ADR-032](./ADR-032-verificacion-existencia-forma-pago-antes-de-persistir-albaran.md); [ADR-033](./ADR-033-verificacion-existencia-articulo-antes-de-persistir-albaran.md) (precedente: `sales` consume la API pública de `catalog`); |
| **Tracking** | [`odd/tasks/purchase-08-reference-gateways.md`](../../../odd/tasks/purchase-08-reference-gateways.md) |

---

## 1. Contexto

### 1.1 El endpoint dormido

El módulo `purchase` (RF-8, albarán de compra) declara tres puertos de salida
de referencia en `purchase/application/ports/`: `ErpPurchaseProviderReferenceGateway`,
`ErpPurchasePaymentMethodReferenceGateway` y `ErpPurchaseProductReferenceGateway`
(renombrados por ADR-048 §2.6 D6 para eliminar la homonimia con los puertos de
`provider/` y `catalog/`). Los tres existían **sin adaptador**.

`PurchaseNoteConfiguration` está condicionada con `@ConditionalOnBean` de esos
cuatro puertos: sin adaptadores la condición no se cumplía,
`SyncPurchaseNoteUseCase` no se publicaba y `PurchaseNoteSyncController` no se
registraba. El endpoint `POST /api/purchase-notes/sync` estaba **dormido**:
publicado en el contrato Swagger y en el DTO, pero sin handler en el contexto
de Spring.

El caso de uso ya tenía escritos los tres guards
(`SyncPurchaseNoteUseCase.execute`: proveedor → forma de pago → artículo por
línea, después del guard de albarán facturado), pero sin adaptador el guard no
era un guard: era código muerto.

### 1.2 Las tres tablas tienen dueño

| Referencia | Tabla / columna | Dueño | API pública consumida |
|---|---|---|---|
| Proveedor | `proveedo` / `CODPRO` | `provider/` | `LocateProviderUseCase.existsByCode(Code)` (nueva) |
| Forma de pago | `forpag` / `FORPAG` | `shared/` | `LocatePaymentMethodUseCase.locateByCode(String)` (ADR-028) |
| Artículo | `articulo` / `CODART` | `catalog/` | `LocateProductUseCase.existsBySku(ProductSku)` (ADR-033) |

`purchase` **no** mapea ninguna de las tres tablas: no tiene entidad JPA, ni
repositorio, ni duplica el DDL.

### 1.3 `provider` no exponía existencia

`provider` publicaba `ErpProviderGateway.findByCode(Code)`, que carga la fila
entera del proveedor y resuelve además el código postal: demasiado pesado para
un guard de existencia, y sin ninguna forma de consultar "existe" sin hidratar
el agregado. El guard del albarán de compra no tenía, por tanto,
ninguna API pública que consumir.

### 1.4 El precedente que sí hay que imitar

El albarán de venta ya tiene sus tres guards equivalentes: cliente (ADR-031),
forma de pago (ADR-032) y artículos (ADR-033). Los tres consumen **la API
pública de aplicación** del módulo que posee la tabla, nunca su paquete
`infrastructure` ni su puerto. Esta ADR extiende ese patrón al albarán de
compra y añade la pieza que faltaba en `provider`.

---

## 2. Decisión

### 2.1 D1 — `provider` publica la existencia del proveedor

`provider` publica una API pública de aplicación nueva:
`provider/application/usecase/LocateProviderUseCase`, con un único método
`boolean existsByCode(Code code)`.

`LocateProviderUseCaseImpl` delega en el puerto `ErpProviderGateway`, que gana
`boolean existsByCode(Code)`. `WingestProviderGateway` lo resuelve con
`jpaRepository.existsById(code.value())` sobre `proveedo` (`CODPRO`), sin
hidratar el agregado `Provider`. El bean se publica en `ProviderConfiguration`
(`locateProviderUseCase`), que ya estaba condicionada con
`@ConditionalOnBean(ErpProviderGateway.class)`. Es el mismo rol que cumplen
`LocateCustomerUseCase` (ADR-031) y `LocateProductUseCase` (ADR-033): una
capacidad de existencia, sin contenido, expuesta por el módulo dueño.

### 2.2 D2 — `purchase` consume tres APIs públicas

`purchase` implementa sus tres puertos de referencia **delegando en las APIs
públicas** de los módulos dueños, con tres adaptadores `@Component` en
`purchase/infrastructure/erp/wingest/gateway/`:

| Adaptador de `purchase` | Puerto | API pública consumida |
|---|---|---|
| `ProviderReferenceGateway` | `ErpPurchaseProviderReferenceGateway.existsProvider(Code)` | `LocateProviderUseCase.existsByCode(Code)` (`provider/`) |
| `PaymentMethodReferenceGateway` | `ErpPurchasePaymentMethodReferenceGateway.existsPaymentMethod(PaymentMethodCode)` | `LocatePaymentMethodUseCase.locateByCode(String)` (`shared/`) |
| `ProductReferenceGateway` | `ErpPurchaseProductReferenceGateway.existsProduct(String)` | `LocateProductUseCase.existsBySku(ProductSku)` (`catalog/`) |

Los tres adaptadores son **neutrales de vendor** desde ADR-048 §2.1: viven en
`purchase/infrastructure/gateway/` y delegan en la API pública del módulo
dueño; por eso no llevan el prefijo `Wingest`.

La regla queda codificada: **un módulo de negocio consume otro módulo de
negocio únicamente a través de su API pública de aplicación** —un caso de uso
en la capa `application` del dueño—, nunca a través de su paquete
`infrastructure` ni de su puerto `Erp*Gateway`. `purchase` no importa
`provider/infrastructure`, ni `catalog/infrastructure`, ni
`shared/infrastructure`.

### 2.3 D3 — La forma de pago se resuelve por código

`WingestPaymentMethodReferenceGateway` llama a
`LocatePaymentMethodUseCase.locateByCode(code)` y responde `true`
**únicamente** en `Result.Ok`. Cualquier error del catálogo (`NotFound`,
`Validation`, `Technical`) significa lo mismo para este puerto: la forma de
pago no está en el catálogo del ERP externo. El puerto es booleano por
contrato, así que no propaga la taxonomía sellada de `PaymentMethodError`; la
distingue el caso de uso, con `PurchaseNoteSyncError.PaymentMethodNotFound`.

### 2.4 D4 — Un código de artículo que el invariante rechaza es "no existe"

`WingestProductReferenceGateway.existsProduct(String)` construye el
`ProductSku` con `ProductSku.create(...))`. Si el invariante lo rechaza
(`null`, vacío o más de 20 caracteres, `ProductSku.MAX_LENGTH`), el adaptador
responde **`false`** en lugar de lanzar: `CODART` es una columna `char(20)` en
`articulo`, de modo que un código más largo no puede existir allí. La
respuesta correcta es "no existe" (error de negocio del caso de uso), no un
error técnico de la petición.

### 2.5 D5 — Selector único, dependencias Maven y nombre de bean

> **Enmendado por [ADR-048](./ADR-048-desacoplar-adaptadores-referencia-compra-del-selector-vendor.md)**
> §2.1, §2.3 y §2.4: los tres adaptadores de referencia **no** se activan con el
> selector `erp.adapter` (son neutrales de vendor: delegan en la API pública del
> módulo dueño) y el bean cualificado `purchaseWingestProductReferenceGateway`
> deja de existir. La decisión original se conserva aquí como registro
> histórico; el texto vigente es el de ADR-048.

Los tres adaptadores se activan con
`@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`, el
selector global de ADR-018: un futuro adaptador SQLpyme se implementa en el
módulo dueño de cada tabla y no toca `purchase`.

`purchase/pom.xml` declara, en scope `compile`, dependencias de
`erp-bridge-catalog` y `erp-bridge-provider`: el mismo patrón que `sales`,
que depende de `customer` y `catalog` para sus guards (ADR-031, ADR-033). No
hay ciclo: `catalog` y `provider` dependen de `shared`, no de `purchase`.

`catalog` ya publica una clase `WingestProductReferenceGateway` (su propio
puerto de referencia de artículo). El adaptador de `purchase` conserva el
nombre de clase y el paquete, y se anota
`@Component("purchaseWingestProductReferenceGateway")` para no chocar con el
nombre de bean homónimo (`ConflictingBeanDefinitionException`).

### 2.6 D6 — `purchase` no mapea `proveedo`, `forpag` ni `articulo`

`app` comparte **una única** `EntityManagerFactory` con las entidades de todos
los módulos y el perfil de test usa H2 con `ddl-auto: create-drop`. Un mapeo
duplicado de la misma tabla física en `purchase` emitiría DDL duplicado en el
mismo contexto. La consecuencia es que `purchase` no puede leer esas tablas
por sí mismo: su única puerta son las APIs públicas de los dueños.

---

## 3. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| **Mapear `proveedo`, `forpag` y `articulo` en `purchase/`** | Duplica la tabla física, su mapeo JPA y su repositorio en un módulo que no es su dueño (ADR-021) y genera DDL duplicado en el persistence unit único de `app/`. |
| **Consumir los puertos `Erp*Gateway` de los otros módulos** | Un puerto es una puerta a un ERP, no a otro módulo de negocio: ataría `purchase` al detalle de persistencia del dueño. |
| **Reutilizar `ErpProviderGateway.findByCode(Code)`** | Carga la fila completa del proveedor y resuelve el código postal: coste y acoplamiento (`PostalCodeProjection`) innecesarios para un guard. |
| **Mover la existencia del proveedor a `shared/`** | `shared/` queda para lo que consume ≥ 2 módulos de negocio o que ningún módulo posee (AGENTS.md §2, regla de ADR-005); `proveedo` la consume uno solo y su dueño es `provider/`. |

---

## 4. Consecuencias

**Positivas**

- `POST /api/purchase-notes/sync` deja de estar dormido: la configuración, el
  caso de uso y el controlador se instancian en el contexto real de `app`, y
  el test de cableado lo certifica sobre el `RequestMappingHandlerMapping`
  real.
- Los tres guards de existencia son efectivos: un proveedor, una forma de pago
  o un artículo inexistentes abortan la sincronización antes de escribir, con
  el criterio de integridad referencial del albarán de venta (ADR-031,
  ADR-032, ADR-033).
- Cada tabla conserva un único dueño y un único mapeo; `purchase` no hereda
  entidades JPA de `provider`, `shared` ni `catalog`.
- `purchase` sigue siendo agnóstico del ERP: el selector `erp.adapter` se
  resuelve en el lado de cada dueño.

**Negativas / costes**

- **Dos dependencias Maven nuevas en `purchase/pom.xml`**
  (`erp-bridge-catalog` y `erp-bridge-provider`, scope `compile`): `purchase`
  deja de ser compilable sin ellas.
- **`provider` gana una API pública** (`LocateProviderUseCase`) y un método
  nuevo en su puerto (`ErpProviderGateway.existsByCode`): superficie pública
  que queda comprometida para cualquier otro módulo.
- Una consulta de existencia por referencia y albarán sincronizado: una a
  `proveedo`, una a `forpag` y una a `articulo` por línea. Es el mismo coste
  que ya asumen ADR-031 y ADR-033 en el albarán de venta.
- `purchase` depende ahora de tres APIs públicas de otros módulos
  (`provider`, `shared`, `catalog`), cada una con su propio contrato.

---

## 5. Trazabilidad

- Requisito funcional: **RF-8** (`docs/requirements/SPEC.md`).
- Documento de seguimiento:
  [`odd/tasks/purchase-08-reference-gateways.md`](../../../odd/tasks/purchase-08-reference-gateways.md).

| Comportamiento | Test |
|---|---|
| El proveedor existe / no existe en `proveedo` | `WingestProviderReferenceGatewayTest` |
| La forma de pago existe / no existe en `forpag` | `WingestPaymentMethodReferenceGatewayTest` |
| El artículo existe / no existe en `articulo`; un código rechazado por el invariante responde `false` | `WingestProductReferenceGatewayTest` |
| `provider` expone la existencia como API pública | `LocateProviderUseCaseImplTest`, `WingestProviderGatewayTest` |
| Configuración, caso de uso, controlador y handler `POST /api/purchase-notes/sync` en el contexto real de `app` | `PurchaseModuleWiringTest` |
