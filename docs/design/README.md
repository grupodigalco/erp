# ERP Bridge — Visión general

Documento de incorporación para programadores que entran al proyecto por primera vez. Para decisiones formales y "por qué" consulta los ADRs en `docs/architecture/adr/`. Para el "cómo se hace" concreto, las skills en `skills/<nombre>/SKILL.md`.

---

## 1. Motivo

`erp-bridge` es un **puente stateless** entre dos sistemas ERP:

- **Datom** — ERP interno. Fuente de verdad operativa (clientes, ventas, compras).
- **External ERP** — ERP externo de facturación y contabilidad.

El puente **no tiene lógica de negocio propia**: solo mantiene ambos sistemas sincronizados. Recibe peticiones REST desde Datom y, contra el External ERP, **es el único consumidor directo** (vía JDBC). No tiene base de datos propia: cada llamada es una operación contra el ERP externo, sin estado intermedio.

Contrato funcional completo en `docs/requirements/SPEC.md` (RF-1 a RF-8).

---

## 2. Estructura — Monolito modular

Un único proceso desplegable (`app/`) que contiene cinco módulos de negocio y tres de soporte. Cada módulo **se compila como artefacto Maven independiente** dentro del mismo repositorio y aplica Clean Architecture por dentro.

```
erp-bridge-parent
├── app/          # Arranque Spring Boot (@EntityScan, @EnableJpaRepositories) y perfiles por entorno
├── shared/       # Result<T,E>, errores base, VOs compartidos, motor de auditoría y adaptadores ERP transversales (ADR-005)
├── test-support/ # Testcontainers: un contenedor MSSQL Singleton y una base de datos por módulo (ADR-019/020)
├── customer/     # RF-4   clientes — sincronización con ERP externo
├── provider/     # RF-5   proveedores
├── catalog/      # RF-6   productos
├── sales/        # RF-1, RF-3, RF-7   ventas — albarán de venta: sync, borrado y auditoría
└── purchase/     # RF-2, RF-8        compras — albarán de compra: sync, borrado y auditoría
```

Reglas que aplican a todo el árbol:

- `app/` **solo arranca y cablea** la aplicación. No conoce reglas de negocio: los `@RestController` viven en el `infrastructure` de cada módulo de negocio.
- Las dependencias entre módulos de negocio van por **objetos de valor compartidos** (`shared/domain/valueobjects/*`) o por la **API pública de aplicación** del módulo dueño (`LocateCustomerUseCase`, `LocateProductUseCase`, `LocatePaymentMethodUseCase` — ADR-031/032/033/047). Un módulo nunca importa el `infrastructure` de otro.
- Los **objetos de valor** consumidos por dos o más módulos viven en `shared/`. Los que solo usa un módulo, viven en ese módulo.

---

## 3. Arquitectura — Clean Architecture por módulo

Dentro de cada módulo las capas son cuatro y el sentido de las dependencias siempre apunta **hacia el dominio**:

```
                      ┌──────────────────────────────┐
                      │  domain                      │   ← negocio puro, sin framework
                      │  (VOs, agregados, errores)   │
                      └──────────────▲───────────────┘
                                     │ depende de
                      ┌──────────────┴───────────────┐
                      │  application                 │   ← casos de uso + puertos
                      │  (orquesta, sin framework)   │
                      └──────────────▲───────────────┘
                                     │ implementado por
                      ┌──────────────┴───────────────┐
                      │  infrastructure              │   ← JPA, JDBC, REST externo, mappers
                      │  (adaptadores)               │
                      └──────────────▲───────────────┘
                                     │ consumido solo por
                       ┌──────────────┴───────────────┐
                       │  app                         │   ← arranque y cableado de beans
                       └──────────────────────────────┘
```

> `shared/infrastructure/` es la tercera capa transversal: contiene el contrato HTTP global (handler de errores, serialización de fechas, seguridad) y los adaptadores ERP comunes.

Lo que conviene memorizar el primer día:

- **Inversión de dependencias estricta.** El dominio no importa nada de Spring ni de Jakarta. Si ves `org.springframework.*` o `jakarta.persistence.*` en `domain/`, es un bug.
- **Puertos = interfaces en `application/ports/`.** Adaptadores = implementaciones en `infrastructure/`. Nunca al revés. Detalle en `skills/clean-architecture/SKILL.md`.
- **`Result<T, E>` para errores esperados**; excepciones solo para errores de marco no recuperables.
- **Value Objects con invariante propio.** Construcción validada (`Country.of("ES")`), nunca `new Country("ES")` desde fuera del VO.
- **Sin Lombok.** Records para DTOs y VOs.
- **Inyección por constructor**, nunca `@Autowired` sobre campos.

---

## 4. Diagramas

Los diagramas se organizan **por módulo Maven**, en un subdirectorio dedicado a cada módulo: `shared/`, `catalog/`, `sales/`, `customers/`, `providers/` y `purchases/` (los tres últimos en plural).

| Módulo | Fichero | Qué muestra |
|---|---|---|
| *(arquitectura)* | [`architecture-overview.svg`](architecture-overview.svg) | Vista de alto nivel del monolito modular: los cinco módulos de negocio (`customer/`, `provider/`, `catalog/`, `sales/`, `purchase/`), el kernel `shared/`, la infraestructura de test `test-support/`, el entry point `app/` y los dos sistemas externos (Datom y el ERP Externo), más el zoom in de las macro-capas de Clean Architecture y la taxonomía de errores HTTP. |
| `customer` | [`customers/customer-flow-diagram.svg`](customers/customer-flow-diagram.svg) | **Flujo de sincronización de cliente (RF-4) exclusivamente** — diagrama de clases con swimlanes: presentación → aplicación → dominio → persistencia. Cubre únicamente `SyncCustomerUseCase`: `CustomerController` agnóstico al adaptador ERP activo (ADR-064), `SyncCustomerUseCase` como clase concreta sin interfaz (ADR-059), `ErpCustomerGateway` como puerto de solo escritura (ADR-051), el agregado `Customer` (pure Java) y el adaptador Wingest (`clientes`) con el traductor SQL canónico y los mappers por bloque (ADR-060). No incluye el flujo de referencia (`LocateCustomerUseCase` / `ErpCustomerReferenceGateway`), que atiende las consultas de `sales/` (ADR-031). |
| `customer` | [`customers/sync-customer-usecase-ports.svg`](customers/sync-customer-usecase-ports.svg) | `SyncCustomerUseCase` — Puertos y adaptadores (RF-4): el `CustomerController` agnóstico al adaptador ERP activo (ADR-064), el caso de uso como clase final sin interfaz propia (ADR-059), sus 5 puertos de salida (`ErpCustomerGateway` de solo escritura, ADR-051; `CifValidatorPort`; `PaymentDaysValidatorPort`; y las API públicas `LocatePaymentMethodUseCase` / `LocatePostalCodeUseCase` del módulo `shared`), los adaptadores Wingest de `customer` y los localizadores y gateways de lectura de `shared`. |
| `provider` | [`providers/provider-flow-diagram.svg`](providers/provider-flow-diagram.svg) | **Flujo de sincronización de proveedor (RF-5) exclusivamente** — diagrama de clases con swimlanes: presentación → aplicación → dominio → persistencia. Cubre únicamente `SyncProviderUseCase`: `ProviderController` agnóstico al adaptador ERP activo (ADR-064), `SyncProviderUseCase` como clase concreta sin interfaz (ADR-059) con la orquestación en el caso de uso y el gateway sólo persistiendo (ADR-014), `ErpProviderGateway` como puerto de solo escritura (ADR-051), el agregado `Provider` (pure Java) con sus value objects `ProviderIdentification` / `ProviderCommercial` y los enums `ProviderType` / `IsoStatus`, y el adaptador Wingest (tabla `proveedo`, clave `CODPRO`) con el mapper por bloques (ADR-060). No incluye el flujo de referencia (`LocateProviderUseCase` / `ErpProviderReferenceGateway`), que atiende las consultas de `purchase` (ADR-047) y sólo se menciona como nota informativa dentro de `WingestProviderGateway`. |
| `provider` | [`providers/sync-provider-usecase-ports.svg`](providers/sync-provider-usecase-ports.svg) | `SyncProviderUseCase` — Puertos y adaptadores (RF-5): el `ProviderController` agnóstico al adaptador ERP activo (ADR-064), el caso de uso como clase final sin interfaz propia (ADR-059), sus 5 puertos de salida con **separación estricta de paquetes** — `provider.application` (el caso de uso), `provider.application.ports` (`ErpProviderGateway` de solo escritura, ADR-051; `CifValidatorPort`; `PaymentDaysValidatorPort`) y `shared.application` (las API públicas `LocatePaymentMethodUseCase` / `LocatePostalCodeUseCase`, los localizadores `PaymentMethodLocator` / `PostalCodeLocator`, la factoría `PostalCodeLookupStrategyFactory` y los puertos `ErpPaymentMethodGateway` / `ErpPostalCodeGateway`) —, los adaptadores Wingest de `provider` (gateway, validador de CIF, validador de días de pago) y los gateways de lectura de `shared` activados por `erp.adapter=wingest`. |
| `shared` | [`shared/locate-postalcode-usecase-ports.svg`](shared/locate-postalcode-usecase-ports.svg) | `LocatePostalCodeUseCase` — Ports & Adapters con despacho por país (Strategy + Template Method, ADR-016 / ADR-017): el **lado consumidor** (`customer`, `provider` y el resolver de lectura de `shared`), el **núcleo agnóstico de ERP** (`PostalCodeLocator`, `PostalCodeLookupStrategyFactory`, `AbstractPostalCodeLookupStrategy` y el puerto `ErpPostalCodeGateway`) y la **política del adaptador Wingest** (`WingestPostalCodeLookupConfiguration`, las tres estrategias ES · PT · resto con su despacho por país, `WingestPostalCodeGateway`, `PostalCodesJpaRepository` y la entidad `PostalCodesEntity` sobre la tabla `poblacio`). |
| `shared` | [`shared/locate-postalcode-usecase-ports.excalidraw.md`](shared/locate-postalcode-usecase-ports.excalidraw.md) | El mismo diagrama en **formato Excalidraw** (plugin Excalidraw de Obsidian; se abre con "Switch to EXCALIDRAW VIEW"). |
| `catalog` | [`catalog/product-sync-flow-diagram.svg`](catalog/product-sync-flow-diagram.svg) | Flujo de sincronización de producto (RF-6) — diagrama de clases con swimlanes: presentación → aplicación → dominio → persistencia. `SyncProductUseCase` como clase concreta (ADR-059), el puerto `ErpCatalogGateway`, el agregado `Product` con sus VOs (incluido `ProductVatType`) y el adaptador Wingest (`articulo`), con la resolución de familia `CODFAM` vía `CategoryCodeResolver` (ADR-055) y el IVA físico en `TIPIVAART` (ADR-042). |
| `catalog` | `catalog/sync-product-usecase-ports.svg` — **no está en disco** (eliminado en `a4fd4982`; pendiente de regenerar) | `SyncProductUseCase` — Puertos & Adaptadores: driving adapter, driving port, `ProductApplicationMapper`, puerto de salida `ErpCatalogGateway` y sus adaptadores Wingest (gateway, entity mapper, repositorio JPA). De `catalog` solo consta hoy en disco el diagrama de flujo ([`catalog/product-sync-flow-diagram.svg`](catalog/product-sync-flow-diagram.svg)). |
| `sales` | [`sales/sales-note-domain-design.md`](sales/sales-note-domain-design.md) | Diseño del dominio del albarán de venta (`SalesNote`): aggregate root, `SalesNoteLine`, value objects de cabecera y de línea, liquidación fiscal, invariantes A1..A14, persistencia real en Wingest (`albfacca` / `albfacli`) y contrato HTTP. |
| `sales` | [`sales/sales-note-aggregate-root-spec.md`](sales/sales-note-aggregate-root-spec.md) | Especificación técnica normativa de la **raíz del agregado** `SalesNote`: identidad natural (`SalesNoteId`, ADR-053), ciclo de vida y estados (D-R15), consolidación fiscal y cuadre A1..A14, invariantes de agregación sobre las líneas, persistencia real y algoritmo de construcción. Decisiones cerradas D-R15 (ciclo de vida fuera del dominio) y D-R16 (dirección de facturación fuera de `sales/note`). |
| `sales` | [`sales/sales-note-postman-payloads.md`](sales/sales-note-postman-payloads.md) | Catálogo de payloads JSON **verificados** contra `POST /api/sales-notes/sync`: los cinco `LineRole` de la jerarquía de líneas con datos reales del seed, las invariantes que el agregado rechaza y qué se persiste en `albfacli.COMENTAR`. |
| `sales` | [`sales/sync-sales-note-usecase-ports.svg`](sales/sync-sales-note-usecase-ports.svg) | `SyncSalesNoteUseCase` — Puertos y Adaptadores: adaptador de entrada (`SalesNoteSyncController`), el caso de uso, sus colaboradores de aplicación (`SalesNoteDtoMapper`, `SalesNotePaymentMethodResolver`, `SalesNotePostalCodeResolver` — ADR-066), los puertos de salida (`ErpSalesNoteGateway`, `LocateCustomerUseCase`, `LocateProductUseCase`, `LocatePaymentMethodUseCase`, `LocatePostalCodeUseCase`), la raíz del agregado `SalesNote` con su identidad tipada `SalesNoteId` (ADR-053) y los adaptadores Wingest (`albfacca` / `albfacli` / contadores). |
| `sales` | [`sales/delete-sales-note-usecase-ports.svg`](sales/delete-sales-note-usecase-ports.svg) | `DeleteSalesNoteUseCase` — Ports & Adapters: driving adapter (`SalesNoteDeleteController`), el caso de uso, el puerto `ErpSalesNoteGateway`, los value objects de identidad (`SalesNoteId` como VO tipado, `Exercise` y `NoteNumber`, ambos compartidos de `shared/`) y el adaptador Wingest con el borrado en cascada de `albfacli` → `albfacca`. |
| `sales` | [`sales/audit-sales-notes-usecase-ports.svg`](sales/audit-sales-notes-usecase-ports.svg) | `AuditSalesNoteUseCase` / `AuditSalesNoteBatchUseCase` (RF-7d, ADR-040; batch ADR-046) — Ports & Adapters: driving adapter (`SalesNoteAuditController`), el auditor, el puerto de auditoría `ErpSalesNoteAuditGateway` y su adaptador Wingest de solo lectura, con el **motor de auditoría compartido de `shared`** (`AuditSnapshot`, `AuditSnapshotComparator`, ADR-045) como capa de aplicación aparte y el **contrato HTTP canónico** (`AuditResultDto`, `AuditBatchResultDto`, ADR-062) compartido con `purchase`. |
| `sales` | [`sales/sales-note-audit-postman-payloads.md`](sales/sales-note-audit-postman-payloads.md) | Catálogo de payloads **verificados en vivo** contra `POST /api/sales-notes/audit` y `POST /api/sales-notes/audit/batch` (RF-7d, ADR-040; batch ADR-046): auditoría unitaria (idéntica, con discrepancia de cabecera, con discrepancia de línea y con `NOTE_MISSING_IN_ERP`) y por lotes (camino feliz y lote mutado con `NOTE_UNEXPECTED_IN_ERP`), con el **motor de auditoría compartido de `shared`** (ADR-045), el **contrato HTTP canónico compartido con `purchase`** (ADR-062) y la tabla de status HTTP de error. |
| `sales` | [`sales/sales-note-overview.svg`](sales/sales-note-overview.svg) | Visión estructural del agregado `SalesNote`: raíz, entidad interna `SalesNoteLine` y value objects estructurantes —la identidad `SalesNoteId` (`exercise` + `number`, ADR-053), `DocumentDates`, `SalesCustomer`, `DocumentTotals`, `LineHierarchy` y `LineCommercialPricing`—, con composición y multiplicidades. Atributos y tipos de cada caja, sin métodos. |
| `sales` | [`sales/sales-note-header.svg`](sales/sales-note-header.svg) | Detalle de la cabecera del albarán en tres columnas: cabecera del documento (I. Identificación · II. Datos · III. Comercial · IV. Logística), raíz `SalesNote` en el centro y liquidación fiscal a la derecha (`TaxConfiguration`, `DocumentVatRates`, `Withholding`, `DocumentTotals`, `VatBreakdownLine`), más la entidad interna `SalesNoteLine` bajo la raíz, con atributos y tipos reales. La identidad es el VO tipado `SalesNoteId` (`exercise` + `number`), que compone `Exercise` y `NoteNumber` (ADR-053). |
| `sales` | [`sales/sales-note-lines.svg`](sales/sales-note-lines.svg) | Detalle de `SalesNoteLine`: sus 11 atributos, la jerarquía (`LineHierarchy`, `LineNumber`, `LineRole`), el producto y la cantidad (`ProductSku`, `LineDescription`, `Weight`, `IntrastatCode`, `Quantity`, `WarrantyCoverage` con su enum `WarrantyType`), la valoración y fiscalidad (`LineCommercialPricing`, `LineDiscount` con su enum anidado `LineDiscountKind`, `LineTaxInfo`, `ProductVatType`, `VatRate`) y la trazabilidad (`SerialNumber`, `LineBatchAllocation`, `BatchNumber`), con las reglas de integridad de cada bloque y las invariantes de agregación sobre las líneas (A1–A12). Los VOs extraídos a `shared/` por ADR-063 (`LineNumber`, `LineDescription`, `Quantity`, `NoteNumber`, `BillingSeries`) se dibujan con trazo discontinuo. |
| `purchase` | [`purchases/purchase-note-domain-design.md`](purchases/purchase-note-domain-design.md) | Diseño del dominio del albarán de compra (`PurchaseNote`): aggregate root, `PurchaseNoteLine`, los value objects propios del módulo (`PurchaseNoteId`, `PurchaseProvider`, `DocumentDates`, `DocumentTotals`, `ShippingDetails`, `TaxConfiguration`) y los compartidos de `shared/` (`Exercise`, `NoteNumber`, `Quantity` de escala 3, `Amount` de escala 2), política de escalas compartida (`DecimalScales`, ADR-054), invariantes A1..A7 de cabecera y L1..L6 de línea, persistencia **real** en Wingest (`albfaccp` / `albfaclp`, contadores `IDCOMPRA` / `NUMALBPRO` / `IDLINEA`, reconciliación de líneas) y contrato HTTP de `sync` / `delete` / `audit`. |
| `purchase` | [`purchases/purchase-note-aggregate-root-spec.md`](purchases/purchase-note-aggregate-root-spec.md) | Especificación técnica normativa de la **raíz del agregado** `PurchaseNote`: identidad natural tipada (`PurchaseNoteId`), estados y ciclo de vida (D-P15: el estado de facturación vive en infraestructura, no en el dominio), liquidación económica de custodia (A1: la base imponible es la suma de las líneas), invariantes de agregación sobre las líneas, persistencia y mapeo bidireccional Datom ↔ Wingest y algoritmo de construcción validada / bypass (ADR-007). Decisiones cerradas D-P15 (estado de facturación fuera del dominio) y D-P16 (canal físico `CAN` fuera del dominio, ADR-049). |
| `purchase` | [`purchases/purchase-note-postman-payloads.md`](purchases/purchase-note-postman-payloads.md) | Catálogo de payloads JSON contra `POST /api/purchase-notes/sync` y `DELETE /api/purchase-notes/{exercise}/{number}`: alta, UPSERT y borrado con **datos reales del seed** (proveedor `3366`, forma de pago `XI`, artículos del catálogo), las guardas de referencia (`provider_not_found`, `payment_method_not_found`, `product_not_found`), la invariante de cuadre de la base imponible, el cap de `FORPAG` (2 caracteres), el truncado de `DESMOD` (100 caracteres) y qué se persiste en `albfaccp` / `albfaclp` con los contadores `IDCOMPRA` / `NUMALBPRO` / `IDLINEA`. |
| `purchase` | [`purchases/purchase-note-audit-postman-payloads.md`](purchases/purchase-note-audit-postman-payloads.md) | Catálogo de payloads JSON contra `POST /api/purchase-notes/audit` y `POST /api/purchase-notes/audit/batch` (RF-8d, ADR-045/ADR-046/ADR-062): auditoría unitaria (idéntica, con discrepancia de cabecera, con discrepancia de línea y con `NOTE_MISSING_IN_ERP`) y por lotes (camino feliz y lote mutado con `NOTE_UNEXPECTED_IN_ERP`), con el **contrato HTTP canónico y compartido con `sales`** (`from`/`to`/`results`, `code` + `documentKey` en la discrepancia, `unexpectedInErp` con `type`/`documentKey`/`severity` y sin columnas físicas de Wingest) y la tabla de status HTTP de error. |
| `purchase` | [`purchases/purchase-note-overview.svg`](purchases/purchase-note-overview.svg) | Visión estructural del agregado `PurchaseNote` tras ADR-063: raíz, entidad interna `PurchaseNoteLine` (**plana**: sin jerarquía, sin packs, sin extensiones) y value objects estructurantes —la identidad `PurchaseNoteId` (`Exercise` + `NoteNumber`, ambos compartidos de `shared/`), `DocumentDates`, `PurchaseProvider` y `DocumentTotals`—, con composición y multiplicidades. Los VOs compartidos de `shared/` se dibujan con trazo discontinuo y los propios del módulo `purchase` con trazo continuo. Atributos y tipos de cada caja, con la doble vía de construcción del agregado (`create` validada y constructor canónico de bypass, ADR-007). |
| `purchase` | [`purchases/purchase-note-header.svg`](purchases/purchase-note-header.svg) | Detalle de la cabecera del albarán de compra en tres columnas: los value objects de cabecera a la izquierda (`PurchaseNoteId`, `Exercise`, `NoteNumber`, `BillingSeries`, `DocumentDates`, `References`, `PurchaseProvider`, `DocumentCurrency`, `PaymentMethod`, `BillingType`, `AgentName`, `DocumentObservations`, `ShippingDetails`), la raíz `PurchaseNote` en el centro con la entidad interna `PurchaseNoteLine` debajo, y la liquidación fiscal a la derecha (`TaxConfiguration`, `DocumentVatRates`, `Withholding`, `DocumentTotals`, `VatBreakdownLine`), más las excepciones de validación de cabecera. La identidad es el VO tipado `PurchaseNoteId`, que compone `Exercise` y `NoteNumber` (compartidos de `shared/`); la serie `BillingSeries` es un atributo del documento, nunca parte de la identidad (ADR-053, ADR-063). |
| `purchase` | [`purchases/purchase-note-lines.svg`](purchases/purchase-note-lines.svg) | Detalle de `PurchaseNoteLine`: sus 10 atributos (número de línea, SKU, descripción, peso, cantidad, garantía, valoración, fiscalidad, números de serie y lotes), la valoración comercial (`LineCommercialPricing`, `LineDiscount` con su enum anidado `LineDiscountKind`), la calificación fiscal (`LineTaxInfo`, `ProductVatType`, `VatRate`) y la trazabilidad (`SerialNumber`, `LineBatchAllocation`, `BatchNumber`), con las reglas de integridad de cada bloque. La línea de compra es **plana**: no hay jerarquía, ni packs, ni extensiones (ADR-063); los VOs extraídos a `shared/` (`LineNumber`, `ProductSku`, `LineDescription`, `Quantity`, `WarrantyDays`) se dibujan con trazo discontinuo. |
| `purchase` | [`purchases/sync-purchase-note-usecase-ports.svg`](purchases/sync-purchase-note-usecase-ports.svg) | `SyncPurchaseNoteUseCase` — Puertos y Adaptadores: adaptador de entrada (`PurchaseNoteSyncController`), el caso de uso con sus 5 dependencias (`ErpPurchaseNoteGateway`, `LocateProviderUseCase` y `LocateProductUseCase` —las APIs públicas de sus módulos dueños—, el resolver de forma de pago `PurchaseNotePaymentMethodResolver` y `PurchaseNoteDtoMapper`; ADR-068, sin puertos de referencia propios), el payload canónico único `PurchaseNoteDto` y el mapper de la capacidad `PurchaseNoteDtoMapper` con sus dos vías de construcción (`VALIDATED` / `BYPASS`, ADR-067), la **taxonomía canónica de excepciones** de `shared/domain/exception` (ADR-058) en lugar de un vocabulario cerrado, la raíz del agregado `PurchaseNote` con su identidad tipada `PurchaseNoteId` y sus 14 atributos, y los adaptadores Wingest (`albfaccp` / `albfaclp` / contadores `IDCOMPRA` y `NUMALBPRO`). |
| `purchase` | [`purchases/delete-purchase-note-usecase-ports.svg`](purchases/delete-purchase-note-usecase-ports.svg) | `DeletePurchaseNoteUseCase` — Ports & Adapters: driving adapter (`PurchaseNoteDeleteController`), el caso de uso y sus tres guardas, el puerto `ErpPurchaseNoteGateway`, la **taxonomía canónica de excepciones** (`NotFoundException` → 404, `ConflictException` → 409 `already_invoiced`) en lugar de un vocabulario cerrado, los value objects de identidad (`PurchaseNoteId` como VO tipado, con `Exercise` y `NoteNumber` compartidos de `shared/`) y el adaptador Wingest con el borrado en cascada de `albfaclp` → `albfaccp`. |
| `purchase` | [`purchases/audit-purchase-notes-usecase-ports.svg`](purchases/audit-purchase-notes-usecase-ports.svg) | `AuditPurchaseNoteUseCase` / `AuditPurchaseNoteBatchUseCase` (RF-8d, ADR-045; batch ADR-046) — Ports & Adapters: driving adapter (`PurchaseNoteAuditController`), el auditor `PurchaseNoteAuditor` (con el resolver de forma de pago `PurchaseNotePaymentMethodResolver` y la taxonomía canónica de excepciones de ADR-058), el puerto de auditoría `ErpPurchaseNoteAuditGateway` (`expectedSnapshot`, `findSnapshot`, `findDocumentKeysByDateRange`, que devuelve sólo claves naturales) y su adaptador Wingest de solo lectura, con el **motor de auditoría compartido de `shared`** (`AuditSnapshot`, `AuditSnapshotComparator`, ADR-045) como capa de aplicación aparte y el **contrato HTTP canónico** (`AuditResultDto`, `AuditDiscrepancyDto`, `AuditBatchResultDto`, `AuditUnexpectedNoteDto`, ADR-062) compartido con `sales`. |

### Qué formato usar

- **`.excalidraw.md`** → formato de **trabajo**. Se edita visualmente con el plugin Excalidraw de Obsidian (⋯ → *Switch to EXCALIDRAW VIEW*). Es texto plano: cabe en un diff de git.
- **`.svg`** → formato de **archivo**. Versión vectorial ya maquetada, lista para documentación, wikis o informes. No se edita a mano.

Cuando los dos existen para el mismo diagrama, el `.excalidraw.md` es la fuente de trabajo y el `.svg` es la versión congelada.

Formato: SVG editable a mano, con el mismo vocabulario visual (cajas flotantes por capa,
«realize» en triángulo hueco, dependencias en línea discontinua, herencia hacia arriba).

---

## 5. Mazo de presentación (`Slices.pptx`)

| Fichero | Qué es |
|---|---|
| [`Slices.pptx`](Slices.pptx) | Mazo de presentación del proyecto en formato 16:9. |

---

## Ruta de lectura recomendada para el día 1

1. Este archivo (5 min).
2. `docs/architecture/adr/ADR-002-stack-tecnológico.md` — qué stack y por qué (10 min).
3. `docs/architecture/adr/ADR-001-patrón-comunicacion-persistencia-bridge-erp.md` — por qué sync REST + JDBC stateless (5 min).
4. Cargar la skill `clean-architecture` antes de tocar código de cualquier módulo.
5. Elegir un módulo, leer su `Skill` correspondiente (`vo-construction`, `jpa-repository-conventions`, `truncation-policy`, etc.) y abrir un test existente como referencia.