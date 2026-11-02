# ADR-033: Verificación de la existencia de los artículos de las líneas de un albarán de venta en Wingest antes de persistir

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-02 |
| **Alcance** | `catalog/` — API pública de aplicación para la existencia de un artículo por `ProductSku` (`LocateProductUseCase`, `LocateProductUseCaseImpl`), puerto `ErpProductReferenceGateway` y adaptador Wingest `WingestProductReferenceGateway` sobre `WingestProductJpaRepository` (`existsById`). `sales/` — regla de negocio en `SyncSalesNoteUseCase`, `SalesNoteProductNotFoundException`, mapeo HTTP 422 `product_not_found` en `SalesNoteSyncController`. `app/` — semilla canónica de los dos artículos (`000100440`, `HP00124`) en `data.sql`. |
| **Modifica** | No modifica ADR-001 a ADR-032, ni el esquema de Wingest, ni las columnas físicas. **Aplica** ADR-005 §6 (la capacidad tiene dueño: `catalog/`, igual que `customer/` es el dueño de `clientes`), ADR-012 (el repositorio de `articulo` es de clave natural `codart`), ADR-025 (guard de albarán facturado previo a la escritura), ADR-031 (precedente: `sales` consume la API pública de `application` de otro módulo de negocio) y ADR-032 (precedente: la forma de pago se valida en la capa de aplicación, no en la infraestructura). |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.2 (bridge stateless, single-caller); [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) §6 (criterio de ≥ 2 módulos) y §"Reference-data projections"; [ADR-012](./ADR-012-jpa-upsert-natural-pk.md) (clave natural `codart`); [ADR-025](./ADR-025-estado-facturacion-albaranes-wingest.md) (guard de albarán facturado previo a la escritura); [ADR-031](./ADR-031-verificacion-existencia-cliente-antes-de-persistir-albaran.md) (precedente del guard de existencia y de la dependencia entre módulos de negocio); [ADR-032](./ADR-032-verificacion-existencia-forma-pago-antes-de-persistir-albaran.md) (precedente del guard de existencia de la forma de pago); [ADR-030](./ADR-030-unificacion-codigo-intrastat-catalog-sales.md) (el artículo es un dato de referencia, no una regla de negocio); |
| **Tracking** | [`odd/tasks/sales-note-product-existence-check.md`](../../../odd/tasks/sales-note-product-existence-check.md) |

---

## 1. Contexto

### 1.1 La regla de negocio

Al sincronizar un albarán de venta (`RF-7`), el bridge debe comprobar que
**todos** los artículos de **todas** las líneas del albarán **existen en la
tabla maestra `articulo` de Wingest** antes de persistir la cabecera
(`albfacca`) y sus líneas (`albfacli`).

Si la sincronización de un artículo falló en Datom y quedó pendiente, el
albarán llegaría con un SKU que no existe en el ERP externo: el bridge
escribiría una línea **huérfana**, con un `CODART` que ninguna ficha de
artículo resuelve. La regla es de **integridad referencial**, igual que la del
cliente (ADR-031) y la de la forma de pago (ADR-032): el fallo debe abortar la
sincronización con **422** y no dejar escritura parcial.

### 1.2 El síntoma: un `CODART` sin ficha

A diferencia del cliente y de la forma de pago, la escritura de la línea no
tenía ninguna objeción: `SalesNoteLineEntityMapper` copiaba el SKU recibido
tal cual a `albfacli.CODART`. Un SKU inexistente no es un dato que Wingest
pueda reconstruir a posteriori — la línea queda apuntando a una ficha que no
está, y ni la valorización ni la facturación pueden resolverla. La ausencia
del artículo es **irrecuperable aguas abajo**.

### 1.3 El dueño del catálogo `articulo`

`articulo` es la tabla maestra de artículos de Wingest y ya tiene dueño,
entidad y contrato en `catalog/`:

- `ProductEntity` → `@Table(name = "articulo")`, clave natural `codart`;
- `WingestProductJpaRepository` → `JpaRepository<ProductEntity, String>`;
- `WingestCatalogGateway` → el adaptador de escritura del catálogo.

El artículo **no** es un dato de referencia transverso como el catálogo
`forpag` de las formas de pago (`shared/`, ADR-005 §6): lo consume un único
módulo de negocio (`sales/`), y su dueño natural es el módulo que posee el
agregado `Product`, `catalog/`. Exactamente el mismo criterio que ADR-031
aplicó con `clientes` y `customer/`.

### 1.4 El precedente que sí había que imitar

`sales` ya consumía la API pública de `application` de otro módulo de
negocio: `LocateCustomerUseCase` de `customer/` (ADR-031). Repetir ese patrón
—depender de la **interfaz pública** del módulo que posee el catálogo— evita
duplicar en `sales/` el mapeo JPA de `articulo` y mantiene la dirección de
dependencias: `sales` → `catalog/application`, nunca `catalog/infrastructure`.

---

## 2. Decisión

### 2.1 D1 — `catalog` publica la existencia del artículo

`catalog/` publica su API pública de aplicación:

```java
// catalog/application/usecase/LocateProductUseCase.java
public interface LocateProductUseCase {
    boolean existsBySku(ProductSku sku);
}
```

`LocateProductUseCaseImpl` delega en el puerto `ErpProductReferenceGateway`
(`catalog/application/ports/`), y `WingestProductReferenceGateway` lo resuelve
con `existsById` sobre `WingestProductJpaRepository`. El bean se publica en
`CatalogReferenceConfiguration` (`catalog/infrastructure/config/`), igual que
`SharedConfiguration` publica `LocatePaymentMethodUseCase`.

### 2.2 D2 — La comprobación es de existencia, no de contenido

`existsBySku` **no** hidrata el agregado `Product`: no devuelve la categoría,
ni el tipo de IVA, ni la garantía, ni la descripción. La regla necesita
resolver la clave natural `codart` y saber si la fila existe; nada más.

Por eso el puerto devuelve un `boolean` y no un `Optional<Product>` ni una
proyección: no hay **contrato de salida** que justifique el patrón de
proyecciones de ADR-005/ADR-023 (a diferencia de `forpag`, cuya descripción
es un dato que el bridge necesita rehidratar). La línea del albarán conserva
el SKU y la descripción que envía Datom.

### 2.3 D3 — Por qué el lookup **no** vive en `shared/`

ADR-005 §6 reserva `shared/` para las capacidades consumidas por **≥ 2
módulos de negocio** o que no pertenecen a ninguno. `articulo` es consumida
hoy por un solo módulo (`sales/`), y su dueño es el módulo que posee el
agregado `Product`: `catalog/`. Replicar el catálogo en `shared/` duplicaría
la entidad JPA, el repositorio y el adaptador, y crearía dos verdades sobre
la misma tabla — el mismo error que ADR-031 cerró para `clientes`.

### 2.4 D4 — Los cuatro guards pre-persist y su orden

El caso de uso valida en este orden, y **solo después** escribe:

1. **Albarán ya facturado** (ADR-025) → `409 already_invoiced`.
2. **Existencia del cliente** (ADR-031) → `422 customer_not_found`.
3. **Existencia de la forma de pago** (ADR-032) → `422
   payment_method_not_found`.
4. **Existencia de los artículos de todas las líneas** (esta ADR) → `422
   `product_not_found`.
5. `create` / `update` en el ERP externo.

El guard de artículos es el **último** porque es el único que no protege un
dato de cabecera: el cliente, la forma de pago y el estado de facturación son
hechos de la cabecera, mientras que el artículo es un dato de cada línea. El
orden preserva además la semántica de rechazo de los anteriores: un albarán
facturado responde 409 aunque sus artículos no existan.

### 2.5 D5 — La comprobación cubre **todas** las líneas

`SyncSalesNoteUseCase.requireExistingProducts` recorre **todas** las líneas
del agregado, resuelve la existencia de cada SKU y reúne los ausentes. Si
alguna línea apunta a un artículo inexistente, la sincronización se aborta
**antes** de cualquier escritura: no se persiste ni la cabecera ni ninguna
línea. No se valida sólo la primera línea.

### 2.6 D6 — Contrato HTTP

`SalesNoteProductNotFoundException` extiende `DomainException` y el
controlador la captura **antes** del `catch (DomainException)` genérico, para
devolver **422** con el código de error **`product_not_found`** — el mismo
patrón que el `409 already_invoiced` y los dos 422 ya existentes. El mensaje
de la excepción enumera los SKU ausentes.

---

## 3. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| **Resolver el artículo dentro de `sales/`, con su propia entidad JPA de `articulo`** | Duplica la tabla maestra, su mapeo y su repositorio en dos módulos. ADR-031 ya estableció el patrón correcto: la API pública del módulo que posee el catálogo. |
| **Mover la búsqueda de `articulo` a `shared/`** | `articulo` la consume un único módulo de negocio y su dueño es `catalog/`. ADR-005 §6 reserva `shared/` para lo que no tiene dueño de negocio o lo consumen ≥ 2 módulos; moverlo crearía dos verdades sobre la misma tabla. |
| **Hidratar el agregado `Product` completo (categoría, IVA, garantía) para validar la línea** | La regla es de existencia. Hidratar el agregadoValidated introduce acoplamiento con reglas que no se aplican (el precio y la descripción de la línea los envía Datom) y un coste de lectura que la regla no necesita. |
| **Rechazar la línea cuyo artículo esté obsoleto (`obsoleto = 1`)** | Un artículo obsoleto **existe**: su venta es legítima y Wingest lo mantiene precisamente por eso. `obsoleto` no es un criterio de rechazo. |
| **Validar el precio o la descripción de la línea contra la ficha del artículo** | Es una regla de coherencia de precio, no de integridad referencial: la decisión de precio es de Datom. Queda fuera del alcance de esta ADR. |
| **Dejar la validación al ERP externo (FK en `albfacli`)** | El ERP externo no es la fuente de la verdad del albarán y el fallo llegaría como error de servidor (500), no como un rechazo de negocio (422) que Datom pueda marcar como "revisar". |

---

## 4. Consecuencias

**Positivas**

- Ninguna línea huérfana puede persistirse: el 422 corta antes de
  `create`/`update`, y el IT lo comprueba contra MSSQL real (cero filas en
  `albfacca` **y** en `albfacli`).
- `sales` no toca la tabla `articulo`: su dependencia con `catalog` es por
  **API pública de aplicación**, igual que con `customer` (ADR-031).
- La comprobación es una lectura de clave primaria por línea: una consulta
  `existsById` por SKU, sin hidratar el artículo.
- El albarán con cliente, forma de pago o artículos inválidos se rechaza con
  códigos distintos y accionables.

**Negativas / costes**

- `sales` consume ahora **tres** APIs públicas de otros módulos:
  `LocateCustomerUseCase` (de `customer/`, ADR-031),
  `LocatePaymentMethodUseCase` (de `shared/`, ADR-032) y
  `LocateProductUseCase` (de `catalog/`, esta ADR).
- `sales/pom.xml` declara una dependencia `compile` de `erp-bridge-catalog`.
  No hay ciclo: `catalog` sólo depende de `shared`.
- Una consulta al catálogo `articulo` por SKU y línea de albarán sincronizado.
  Es el mismo coste que ya asumen ADR-031 con `clientes` y ADR-032 con
  `forpag`, a cambio de una garantía que antes no existía.
- El `app` necesita el bean real `locateProductUseCase` de
  `CatalogReferenceConfiguration`; un contexto de test construido a mano debe
  registrarlo o cargar la configuración real.

---

## 5. Trazabilidad

- Requisito funcional: **RF-7** (`docs/requirements/SPEC.md`), criterio de
  aceptación nuevo: *THE ERP SHALL verify that the product of every Delivery
  Note line exists in the External ERP before creating or updating it; IF a
  product does not exist, THE ERP SHALL return an error with the reason and
  SHALL NOT persist the Delivery Note nor its lines*.
- Documento de seguimiento:
  [`odd/tasks/sales-note-product-existence-check.md`](../../../odd/tasks/sales-note-product-existence-check.md).

| Comportamiento | Test |
|---|---|
| Artículo inexistente → se aborta y el gateway no se invoca | `SyncSalesNoteUseCaseTest` (`ProductExistence`) |
| Artículos existentes → `create`/`update` se invocan | `SyncSalesNoteUseCaseTest` (`ProductExistence`) |
| Orden de los guards (409 → 422 cliente → 422 forma de pago → 422 producto) | `SyncSalesNoteUseCaseTest` (`ProductExistence`) |
| Contrato HTTP 422 `product_not_found` | `SalesNoteSyncControllerTest` |
| Cero filas en `albfacca` y en `albfacli` con un artículo inexistente | `SyncSalesNoteUseCaseIT` |
| Cabecera y línea persistidas con `CODART = 000100440` / `HP00124` | `SyncSalesNoteUseCaseIT` |
| Los dos artículos canónicos son legibles en la aplicación | `ErpBridgeApplicationSmokeTest` |
