# ADR-031: Verificación de la existencia del cliente en Wingest antes de persistir un albarán de venta

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-02 |
| **Alcance** | `customer/` — API pública de consulta del cliente (`LocateCustomerUseCase`, `CustomerReferenceProjection`, `ErpCustomerGateway.findReferenceByCode`) y bean de `CustomerConfiguration`. `sales/` — regla de negocio en `SyncSalesNoteUseCase`, `SalesNoteCustomerNotFoundException` y su mapeo HTTP 422 en `SalesNoteSyncController`. `sales/pom.xml` y `customer/pom.xml` — dependencia Maven `sales → customer` y publicación del `test-jar` de `customer`. |
| **Modifica** | No modifica ADR-001 a ADR-030, ni el esquema de Wingest, ni las columnas físicas. **Aplica** ADR-005 §6 (umbral de ≥ 2 módulos), ADR-013/ADR-014 (orquestación en el caso de uso), ADR-023 §2.1 (una proyección es un contrato de salida en la capa `application` del módulo que posee la capacidad) y ADR-025 (orden de las validaciones previas a la persistencia). |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.2 (bridge stateless, single-caller); [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) §6 (criterio de ≥ 2 módulos) y §"Reference-data projections"; [ADR-013](./ADR-013-customer-sync-use-case-orchestration.md) (orquestación en el caso de uso); [ADR-014](./ADR-014-provider-sync-use-case-orchestration.md) (mismo patrón aplicado a RF-5); [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md) (selector único `erp.adapter`); [ADR-021](./ADR-021-shared-wingest-mapping-utilities.md) (un único dueño por concepto/tabla); [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md) §2.1; [ADR-025](./ADR-025-estado-facturacion-albaranes-wingest.md) (guard de albarán facturado previo a la escritura); [ADR-028](./ADR-028-unificacion-mapeo-formas-pago-wingest.md) (precedente de lookup en `shared/`); |
| **Tracking** | [`odd/tasks/sales-note-customer-existence-check.md`](../../../odd/tasks/sales-note-customer-existence-check.md) |

---

## 1. Contexto

### 1.1 La regla de negocio

Al sincronizar un albarán de venta (`RF-7`), el bridge debe comprobar que el
cliente al que apunta el albarán (`CODCLI`) **existe en Wingest** antes de
persistir la cabecera (`albfacca`) y sus líneas (`albfacli`).

Si la sincronización de cliente falló en Datom y quedó pendiente, el albarán
llegaría con un `CODCLI` que no existe en `clientes`: el bridge crearía un
albarán **huérfano** en el ERP externo, que ningún proceso de facturación
podría resolver. La regla es de **integridad referencial**: el fallo debe
abortar la sincronización con **422** y no dejar escritura parcial.

### 1.2 La tabla `clientes` ya tiene dueño

`clientes` está mapeada por el módulo `customer`
(`CustomerEntity` + seis embebidos, ~60 columnas `NOT NULL`). El módulo
`provider` es el dueño de `proveedo`, su tabla espejo. `shared/` es el dueño
de las tablas de **referencia** del ERP (`forpag`, `poblacio`, `familia`) y de
los catálogos técnicos (`newcontador`, `CODREP`, `CODDIV`).

Esa distribución respeta la convención de **un único dueño por tabla
física** (ADR-021) y el criterio de ADR-005 §6: una capacidad sube a
`shared/` cuando la consumen **≥ 2 módulos de negocio**; el default es
per-módulo.

### 1.3 Por qué la consulta no puede quedarse en `shared`

La capacidad "existe el cliente `CODCLI` en Wingest" la consumirá **un solo
módulo de negocio**: `sales`. No alcanza el umbral de ADR-005 §6. Ycopiar el
mapeo de `clientes` dentro de `shared/` rompería la convención de dueño único
de la tabla física, con un coste técnico concreto: `app/` levanta **un único
persistence unit** con las entidades de todos los módulos
(`ErpBridgeApplication`) y el perfil `test` usa H2 con
`ddl-auto: create-drop`, de modo que una segunda entidad sobre `clientes`
produciría un doble `CREATE TABLE` en el mismo contexto.

### 1.4 El precedente que NO hay que imitar: la forma de pago

Hoy el lookup de forma de pago en `sales` **no valida nada**: ocurre en la
infraestructura (`WingestSalesNoteGateway.resolvePaymentMethod`, invocado en
`create` y `update`), consulta el puerto de `shared` `ErpPaymentMethodGateway`
y devuelve `.orElse(null)`. Si la forma de pago no existe en `forpag`, el
albarán **se persiste igual** con `forpag` nulo: no hay 422 ni error.

El `LocatePaymentMethodUseCase` de `shared/` — que sí devuelve
`Result<…, PaymentMethodError.NotFound>` — existe, pero solo lo consume
`customer/`. `sales` lo bordea.

El precedente que sí hay que imitar es el del **albarán ya facturado**
(ADR-025): una validación previa a la escritura, ejecutada **en el caso de
uso**, que lanza una excepción de dominio y que el controlador traduce a un
código HTTP propio.

---

## 2. Decisión

### 2.1 D1 — `sales` consume la API pública de `customer` (variante "1b")

`sales` declara una **dependencia Maven** `compile` sobre
`erp-bridge-customer` y el caso de uso de sincronización del albarán inyecta
**directamente la interfaz** `com.digalco.erp.customer.application.usecase.LocateCustomerUseCase`.

Es la primera vez que un módulo de negocio depende de otro módulo de negocio
en este repositorio. El precedente más cercano es la dependencia ya
blindicada en ADR-023 §2.1: `customer.application → shared.application.usecase.LocatePaymentMethodUseCase`
— *"acoplamiento entre módulos, no una inversión de capa"*.

**No** se declara un puerto propio en `sales/note/application/ports/`: el
guard de arquitectura de `sales`
(`sales/src/test/java/.../architecture/ApplicationLayerDependencyTest.java`)
exige que **toda** interfaz de ese paquete sea pública y se llame
`Erp*Gateway`, nombre que no describe una consulta a un ERP ajeno al módulo
sino una consulta a otro módulo de negocio.

### 2.2 D2 — El mecanismo vive en `customer`, la regla vive en `sales`

| Pieza | Módulo | Contenido |
|---|---|---|
| `ErpCustomerGateway.findReferenceByCode(Code)` | `customer/application/ports/` | Puerto de salida; devuelve `Optional<CustomerReferenceProjection>` |
| `WingestCustomerGateway.findReferenceByCode(Code)` | `customer/infrastructure/erp/wingest/adapter/` | Adaptador: `jpaRepository.findById(code)` proyectado a `CustomerReferenceProjection` (código + nombre `NOM`), **sin** hidratar el agregado `Customer` |
| `CustomerReferenceProjection` | `customer/application/projection/` | `record` — contrato de salida de la capacidad, en la capa `application` del módulo que la posee (ADR-023 §2.1) |
| `LocateCustomerUseCase` / `LocateCustomerUseCaseImpl` | `customer/application/usecase/` | Interfaz + implementación, con el patrón `LocatePaymentMethodUseCase` |
| Regla, orden y excepción | `sales/note/application/usecase/` | `SyncSalesNoteUseCase` + `SalesNoteCustomerNotFoundException` |

`customer` conserva el **dueño de la tabla** y del concepto; `sales` conserva
la **decisión de negocio**. `sales` sigue sin hablar con el ERP: el selector
`erp.adapter` (ADR-018) se resuelve en el lado `customer`, de modo que un
adaptador SQLpyme futuro no toca `sales`.

### 2.3 D3 — Orden de validación

El caso de uso valida en este orden, y **solo después** escribe:

1. **Albarán ya facturado** (ADR-025) → `409 already_invoiced`. Se mantiene
   primero: es un hecho terminal sobre la nota y su comportamiento observable
   no cambia.
2. **Existencia del cliente** (esta ADR) → `422 customer_not_found`.
3. `create` / `update` en el ERP externo.

La comprobación aplica **igual en alta y en actualización**: en ambos casos
la nota persistida apuntaría a un cliente inexistente.

### 2.4 D4 — Contrato HTTP

`SalesNoteCustomerNotFoundException` extiende `DomainException` y el
controlador la captura **antes** del `catch (DomainException)` genérico, para
devolver `422` con el código de error **`customer_not_found`** — el mismo
patrón que el `409 already_invoiced` ya existente. El `catch` genérico
sigue reservando `422 validation` para el resto de fallos de regla de negocio.

### 2.5 D5 — Fixture compartido mediante `test-jar` de `customer`

El IT de `sales` necesita una fila válida de `clientes`. `clientes` tiene ~60
columnas `NOT NULL`: un `INSERT` a mano es inviable y duplicar el builder del
cliente en `sales` duplicaría conocimiento de otro módulo.

`customer` publica su artefacto de test con el goal `test-jar` de
`maven-jar-plugin`, y `sales` lo consume en scope `test`. Así hay **una única
fuente de verdad** para "qué es un cliente Wingest válido"
(`CustomerEntityMother`), reutilizable por `provider/` y `purchasing/`.

---

## 3. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| **Lookup en `shared/`** (Enfoque 2, variante ADR-005) | No alcanza el umbral de ADR-005 §6 (un solo consumidor). Duplica el mapeo de `clientes` → doble `CREATE TABLE` en el persistence unit único de `app/` (perfil `test`, `ddl-auto: create-drop`) y dos dueños de la misma tabla física. |
| **Contrato en `shared/` + implementación en `customer/`** | Evita el mapeo duplicado, pero contradice ADR-005 (el adaptador de un ERP vive en `shared/infrastructure/erp/<erp>/`) y deja una capacidad de un solo consumidor con el contrato en el módulo equivocado. Exige enmienda de ADR-005, no solo un ADR nuevo. |
| **Puerto propio en `sales/` (`LocateSalesCustomerPort`)** | El guard de arquitectura de `sales` exige el patrón `Erp*Gateway` para toda interfaz de `application/ports/`; el nombre propuesto rompe el build. |
| **Validación en la infraestructura** (precedente de la forma de pago) | La infraestructura no puede abortar con un 422 de dominio sin duplicar la validación en la capa HTTP; el caso de uso es el dueño de la orquestación (ADR-013/ADR-014) y ya valida el estado de facturación ahí. |
| **Caché de la existencia del cliente** | Un cliente puede borrarse en Wingest; una caché abriría la puerta al albarán huérfano que la regla quiere impedir. |

---

## 4. Consecuencias

**Positivas**

- Ningún albarán huérfano puede persistirse: el 422 corta antes de
  `create`/`update`.
- La tabla `clientes` conserva un único dueño y un único mapeo.
- `sales` sigue siendo agnóstico al ERP; el adaptador futuro (SQLpyme)
  se implementa en `customer`.
- El IT de `customer` prueba el mecanismo contra MSSQL real y el IT de
  `sales` prueba la regla; cada uno prueba lo que le corresponde.

**Negativas / costes**

- **Primera dependencia entre módulos de negocio** del repositorio
  (`sales → customer`). Documentada en AGENTS.md §2 y en el skill
  `clean-architecture` §6.
- El IT de `sales` que cubre la regla necesita las entidades de `customer`
  en su base de datos (`erp_bridge_it_sales`) y, por tanto, el `test-jar`.
- Una consulta extra a `clientes` por cada sincronización de albarán.
- `sales` deja de ser compilable sin `customer`: la dependencia es real y
  debe permanecer explícita en `sales/pom.xml`.

---

## 5. Trazabilidad

- Requisito funcional: **RF-7** (`docs/requirements/SPEC.md`), criterio de
  aceptación nuevo: *THE ERP SHALL verify that the customer of the Delivery
  Note exists in the External ERP before creating or updating it; IF the
  customer does not exist, THE ERP SHALL return an error with the reason and
  SHALL NOT persist the Delivery Note*.
- Documento de seguimiento:
  [`odd/tasks/sales-note-customer-existence-check.md`](../../../odd/tasks/sales-note-customer-existence-check.md).
