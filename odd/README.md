# ODD — índice de feature documents

Cada feature document en `odd/tasks/` abre con un bloque de frontmatter YAML que lleva
`id`, `module`, `title`, `status`, `updated` y `rf`.
El vocabulario de `status` es cerrado (`draft`, `in-progress`, `closed`, `deferred`), y este
índice se regenera a partir de ese bloque: la columna `Status` no se deduce de la prosa.

### Esquema del frontmatter

```yaml
---
id: <slug>                     # identificador único; stem del nombre de fichero
module: <shared|customer|provider|catalog|sales|purchase|transversal|docs>   # módulo al que pertenece el cambio
title: "<título de una línea>"  # título entre comillas dobles, siempre
status: <draft|in-progress|closed|deferred>           # vocabulario cerrado de estado
updated: <YYYY-MM-DD>         # última actualización del documento
rf: <RF-n|RF-n, RF-m|none>     # requisitos funcionales cubiertos (entrecomillado si lleva coma)
---
```

- `id` — identificador del feature; coincide con el stem del fichero en `odd/tasks/`.
- `module` — módulo del repositorio al que pertenece el cambio.
- `title` — título de una línea, siempre entre comillas dobles.
- `status` — estado del feature dentro del vocabulario cerrado.
- `updated` — fecha de la última actualización, en formato `YYYY-MM-DD`.
- `rf` — requisitos funcionales cubiertos; `none` cuando el cambio no está atado a un RF.

Los cuatro valores de `status` significan:

- `draft` — documento de plan o propuesta, sin evidencia de implementación.
- `in-progress` — implementado parcialmente, o implementado pero sin cobertura de tests en verde.
- `closed` — implementado en el código Y cubierto por tests que pasan.
- `deferred` — pospuesto explícitamente por el owner.

### shared

| Feature | Link | Module | Status | Updated | RF | Objetivo |
|---|---|---|---|---|---|---|
| extract-shared-cross-module-vos | [extract-shared-cross-module-vos](tasks/extract-shared-cross-module-vos.md) | shared | closed | 2026-10-13 | RF-4, RF-5 | Extract cross-module composite VOs to shared |
| move-shared-vo-tests | [move-shared-vo-tests](tasks/move-shared-vo-tests.md) | shared | closed | 2026-10-11 | none | Move shared-VO invariant tests into shared/ |
| postal-code-lookup-redesign | [postal-code-lookup-redesign](tasks/postal-code-lookup-redesign.md) | shared | closed | 2026-10-20 | RF-4, RF-5 | Postal Code Lookup Redesign — fix/wingest-postal-code-redesign |
| promote-atomic-vos-to-shared | [promote-atomic-vos-to-shared](tasks/promote-atomic-vos-to-shared.md) | shared | closed | 2026-10-28 | none | Promover los VOs atómicos `Exercise`, `ExchangeRate` y `ObservationText` de `sales/` a `shared/domain/valueobjects/` |
| postal-code-read-path-unification | [postal-code-read-path-unification](tasks/postal-code-read-path-unification.md) | shared | closed | 2026-10-20 | RF-4, RF-5 | Postal Code Read-Path Unification + ERP-Scoped Lookup Policy |
| reference-data-projection-application-layer | [reference-data-projection-application-layer](tasks/reference-data-projection-application-layer.md) | shared | closed | 2026-10-26 | RF-4, RF-5 | Reference-data projections en `shared/application/projection/` — eliminar los imports `application` → `infrastructure` |
| refactor-shared-family-to-category | [refactor-shared-family-to-category](tasks/refactor-shared-family-to-category.md) | shared | closed | 2026-10-26 | RF-6 | Renombrar y desacoplar el concepto Family a Category en `shared/` y `catalog/` (lenguaje ubicuo) |
| registration-date-vo | [registration-date-vo](tasks/registration-date-vo.md) | shared | closed | 2026-09-20 | RF-4 | registration-date-vo (layered) |
| shared-domain-restructure | [shared-domain-restructure](tasks/shared-domain-restructure.md) | shared | closed | 2026-10-05 | RF-4, RF-5 | Shared domain restructure — Slice 1 (excepciones mal ubicadas + VOs comunes) |
| vat-regime-vo | [vat-regime-vo](tasks/vat-regime-vo.md) | shared | closed | 2026-09-20 | RF-4 | Extraer VatRegime como VO con la invariante de longitud en código |
| withholding-rate-vo | [withholding-rate-vo](tasks/withholding-rate-vo.md) | shared | closed | 2026-09-20 | RF-4 | Extraer WithholdingRate como VO con invariantes 0–100 y 2 decimales |
| wingest-counter-technical-sequences | [wingest-counter-technical-sequences](tasks/wingest-counter-technical-sequences.md) | shared | closed | 2026-10-31 | none | Asignación atómica de los identificadores técnicos legados de Wingest (`IDVENTA`, `IDCOMPRA`, `IDENVLIN`, `ACUENREL`) — dualidad de contadores (ADR-026) |
| payment-method-description-lookup-trim | [payment-method-description-lookup-trim](tasks/payment-method-description-lookup-trim.md) | shared | closed | 2026-11-03 | RF-4, RF-5, RF-7 | Lookup de forma de pago por descripción inmune al relleno de ancho fijo (`UPPER(TRIM(des)) = UPPER(TRIM(:description))`) y seed de `forpag` normalizado |
| counter-key-type-segregation | [counter-key-type-segregation](tasks/counter-key-type-segregation.md) | shared | closed | 2026-11-09 | none | Segregación por tipos de las dos familias de contadores Wingest (`DomainCounterKey` / `TechnicalSequenceKey`) y selector global `erp.adapter` en `WingestCounterService` — hallazgo #4 de la auditoría SOLID & DRY |
| task-09-postal-code-strict-country-policy | [task-09-postal-code-strict-country-policy](tasks/task-09-postal-code-strict-country-policy.md) | shared | closed | 2026-11-09 | RF-4, RF-5 | Política de países con código postal estricto en casa única: `WingestPostalCodeCountryPolicy` clasifica los países con política propia (ES, PT) y las constantes de código de país viven en el VO `CountryCode` — hallazgo de la auditoría SOLID & DRY (TASK-09, ADR-017 §8) |

### customer

| Feature | Link | Module | Status | Updated | RF | Objetivo |
|---|---|---|---|---|---|---|
| customer-activity-active | [customer-activity-active](tasks/customer-activity-active.md) | customer | closed | 2026-09-20 | RF-4 | Añadir activity y active al flujo de sincronización de clientes |
| customer-application-style-alignment | [customer-application-style-alignment](tasks/customer-application-style-alignment.md) | customer | closed | 2026-10-06 | RF-4 | customer/application/ — sealed-type idiom alignment (audit finding N1) |
| customer-currency | [customer-currency](tasks/customer-currency.md) | customer | draft | 2026-10-03 | RF-4 | Añadir la Currency del cliente hasta la columna CODDIV de Wingest |
| customer-entity-mapper-composition | [customer-entity-mapper-composition](tasks/customer-entity-mapper-composition.md) | customer | closed | 2026-10-04 | RF-4 | Descomponer CustomerEntityMapper en seis sub-mappers y una fachada fina |
| customer-entity-mapper-facade-symmetric-and-srp | [customer-entity-mapper-facade-symmetric-and-srp](tasks/customer-entity-mapper-facade-symmetric-and-srp.md) | customer | closed | 2026-10-05 | RF-4 | CustomerEntityMapper — facade alignment and SRP cleanup (Tarea 4 SOLID-DRY) |
| customer-entity-mapper-javadoc-lean | [customer-entity-mapper-javadoc-lean](tasks/customer-entity-mapper-javadoc-lean.md) | customer | draft | 2026-10-04 | RF-4 | Reducir el Javadoc de CustomerEntityMapper a lo estrictamente necesario |
| customer-entity-others-fields-payment-srp | [customer-entity-others-fields-payment-srp](tasks/customer-entity-others-fields-payment-srp.md) | customer | closed | 2026-10-05 | RF-4 | CustomerEntityOthersFields — SRP: move payment-shape fields to CustomerEntityPaymentMethod (Tarea 5 SOLID-DRY) |
| customer-mapper-refactor | [customer-mapper-refactor](tasks/customer-mapper-refactor.md) | customer | closed | 2026-10-05 | RF-4 | Reparar las capas de CustomerMapper y su frontera DTO-dominio (SOLID/DRY) |
| customer-mapper-test-organization | [customer-mapper-test-organization](tasks/customer-mapper-test-organization.md) | customer | closed | 2026-10-04 | RF-4 | Un test por clase de producción en el paquete mapper/ de customer/ |
| customer-registrationdate-required-and-ts-stamping | [customer-registrationdate-required-and-ts-stamping](tasks/customer-registrationdate-required-and-ts-stamping.md) | customer | draft | 2026-10-03 | RF-4 | Hacer registrationDate obligatorio y estampar TS en cada guardado |
| customer-sync-payment-method-name-projection | [customer-sync-payment-method-name-projection](tasks/customer-sync-payment-method-name-projection.md) | customer | closed | 2026-10-24 | RF-4 | Recuperar el nombre de la forma de pago en la respuesta de sincronización sin segunda consulta al ERP |
| customer-sync-use-case-orchestration | [customer-sync-use-case-orchestration](tasks/customer-sync-use-case-orchestration.md) | customer | draft | 2026-10-06 | RF-4 | Mover la orquestación de negocio del gateway al caso de uso SyncCustomer |
| customer-test-fixtures-dry-refactor | [customer-test-fixtures-dry-refactor](tasks/customer-test-fixtures-dry-refactor.md) | customer | closed | 2026-10-05 | RF-4 | Customer Test Fixtures — DRY refactor (Tarea 9 SOLID-DRY) |
| h3-customer-controller-422 | [h3-customer-controller-422](tasks/h3-customer-controller-422.md) | customer | closed | 2026-10-04 | RF-4 | Verificar que las excepciones de dominio del mapper devuelven HTTP 422 |
| validator-ports-decoupling | [validator-ports-decoupling](tasks/validator-ports-decoupling.md) | customer | closed | 2026-10-06 | RF-4 | Desacoplar CifValidatorPort y PaymentDaysValidatorPort de `CustomerSyncError` |
| wingest-customer-gateway-findbycode-projection-extraction | [wingest-customer-gateway-findbycode-projection-extraction](tasks/wingest-customer-gateway-findbycode-projection-extraction.md) | customer | draft | 2026-10-05 | RF-4 | Extraer la resolución de projection a PostalCodeProjectionResolver (SRP) |
| wingest-customer-gateway-save-refactor | [wingest-customer-gateway-save-refactor](tasks/wingest-customer-gateway-save-refactor.md) | customer | draft | 2026-10-05 | RF-4 | Descomponer save() del gateway en helpers con responsabilidad única (SRP/DRY) |
| wingest-sync-error-mapper-extraction | [wingest-sync-error-mapper-extraction](tasks/wingest-sync-error-mapper-extraction.md) | customer | closed | 2026-10-06 | RF-4 | Extraer el mapeo de errores de lookup a WingestSyncErrorMapper |

### provider

| Feature | Link | Module | Status | Updated | RF | Objetivo |
|---|---|---|---|---|---|---|
| provider-3366-call2-tippor-alignment | [provider-3366-call2-tippor-alignment](tasks/provider-3366-call2-tippor-alignment.md) | provider | closed | 2026-11-08 | RF-5 | CALL2 siempre con la ciudad y TIPPOR con default 'Portes Pagados' en el proveedor canónico 3366 |
| provider-application-style-alignment | [provider-application-style-alignment](tasks/provider-application-style-alignment.md) | provider | closed | 2026-10-15 | RF-5 | provider/application/ — sealed-type idiom alignment (audit finding N1) |
| provider-controller-422-h3 | [provider-controller-422-h3](tasks/provider-controller-422-h3.md) | provider | closed | 2026-10-15 | RF-5 | Verificar que las excepciones de dominio del mapper devuelven HTTP 422 |
| provider-domain-skeleton | [provider-domain-skeleton](tasks/provider-domain-skeleton.md) | provider | closed | 2026-10-13 | RF-5 | Crear el esqueleto de dominio de provider/: entidad y VOs, sin DTOs ni tests |
| provider-entity-others-fields-srp | [provider-entity-others-fields-srp](tasks/provider-entity-others-fields-srp.md) | provider | closed | 2026-10-15 | RF-5 | ProviderEntityOthersFields — SRP audit (Tarea 4 SOLID-DRY) |
| provider-jpa-test-infrastructure | [provider-jpa-test-infrastructure](tasks/provider-jpa-test-infrastructure.md) | provider | draft | 2026-10-15 | RF-5 | IT de round-trip JPA de ProviderEntity con las 59 columnas mapeadas |
| provider-mapper-test-organization | [provider-mapper-test-organization](tasks/provider-mapper-test-organization.md) | provider | closed | 2026-10-15 | RF-5 | Un test por clase de producción en el paquete mapper/ de provider/ |
| provider-sync-use-case-orchestration | [provider-sync-use-case-orchestration](tasks/provider-sync-use-case-orchestration.md) | provider | draft | 2026-10-14 | RF-5 | Mover la orquestación al caso de uso SyncProvider y adelgazar el gateway |
| provider-test | [provider-test](tasks/provider-test.md) | provider | closed | 2026-10-15 | RF-5 | Añadir el test del agregado Provider con sus invariantes de fábrica |
| provider-use-real-fixture-3366 | [provider-use-real-fixture-3366](tasks/provider-use-real-fixture-3366.md) | provider | closed | 2026-11-08 | RF-5 | El proveedor real 3366 (CHG-Meridian AG) como fixture canónico de los tests y fixtures del módulo provider |
| provider-usuprop-line3-null-collapse | [provider-usuprop-line3-null-collapse](tasks/provider-usuprop-line3-null-collapse.md) | provider | closed | 2026-10-15 | RF-5 | Evitar el literal null null en UsupropFormatter.line3 (ADR-015) |
| rf5-provider-entity | [rf5-provider-entity](tasks/rf5-provider-entity.md) | provider | closed | 2026-10-14 | RF-5 | Generar la capa JPA de ProviderEntity y sus seis @Embeddable |
| rf5-provider-entity-mapper | [rf5-provider-entity-mapper](tasks/rf5-provider-entity-mapper.md) | provider | draft | 2026-10-14 | RF-5 | Puente Entity–Domain de Provider: fachada más seis sub-mappers |
| rf5-provider-gateway | [rf5-provider-gateway](tasks/rf5-provider-gateway.md) | provider | closed | 2026-10-22 | RF-5 | Puerto y adaptador ErpProviderGateway con UPSERT y preflight 422 |

### catalog

| Feature | Link | Module | Status | Updated | RF | Objetivo |
|---|---|---|---|---|---|---|
| catalog-module-skeleton | [catalog-module-skeleton](tasks/catalog-module-skeleton.md) | catalog | closed | 2026-10-26 | RF-6 | Esqueleto de `catalog/`: paquetes, POM con dependencias base y configuración de test |
| rf6-product-application | [rf6-product-application](tasks/rf6-product-application.md) | catalog | closed | 2026-10-26 | RF-6 | Capa de aplicación de RF-6: DTO, mapper, puerto y caso de uso de sincronización de productos |
| rf6-product-domain | [rf6-product-domain](tasks/rf6-product-domain.md) | catalog | closed | 2026-10-26 | RF-6 | Modelo de dominio del agregado `Product`: value objects, invariantes y tests unitarios |
| rf6-product-dto-validation | [rf6-product-dto-validation](tasks/rf6-product-dto-validation.md) | catalog | closed | 2026-10-26 | RF-6 | Bean Validation en `ProductDto`: campos obligatorios ausentes → 400, invariantes de dominio → 422 (paridad con `customer`) |
| rf6-product-infrastructure | [rf6-product-infrastructure](tasks/rf6-product-infrastructure.md) | catalog | closed | 2026-10-26 | RF-6 | Capa de infraestructura de RF-6: entidad JPA de `articulo`, resolución de familias en `shared/` y adaptador Wingest de productos |
| rf6-product-web | [rf6-product-web](tasks/rf6-product-web.md) | catalog | closed | 2026-10-26 | RF-6 | Capa HTTP/Web de RF-6: `ProductController`, contrato Swagger y tests de slice para productos |
| product-type-english-contract | [product-type-english-contract](tasks/product-type-english-contract.md) | catalog | closed | 2026-11-06 | RF-6 | Contrato de wire del tipo de producto íntegramente en inglés: el token de wire es el nombre de la constante (ADR-041) |

### sales

| Feature | Link | Module | Status | Updated | RF | Objetivo |
|---|---|---|---|---|---|---|
| sales-scaffold-packages | [sales-scaffold-packages](tasks/sales-scaffold-packages.md) | sales | closed | 2026-10-27 | none | Esqueleto de `sales/`: paquetes espejo de `customer/`, POM con dependencias base, guard de arquitectura y configuración de test |
| sales-restructure-note-invoice | [sales-restructure-note-invoice](tasks/sales-restructure-note-invoice.md) | sales | closed | 2026-10-27 | RF-1, RF-3, RF-7 | Reestructurar `sales/` en subdominios `note` (albaranes) e `invoice` (facturas), cada uno con su árbol Clean Architecture y su puerto `ErpSales*Gateway` |
| sales-note-header-draft | [sales-note-header-draft](tasks/sales-note-header-draft.md) | sales | closed | 2026-10-27 | RF-7 | Boceto iterativo del dominio de `note`: cabecera `SalesNote` y sus value objects (identidad, cliente, configuración fiscal, transporte) + VO monetario `Amount` en `shared/` |
| sales-note-group-header-vos | [sales-note-group-header-vos](tasks/sales-note-group-header-vos.md) | sales | closed | 2026-10-27 | RF-7 | Agrupar la cabecera de `SalesNote` en VOs cohesivos (`DocumentDates`, `References`, `DocumentNotes`): 16 → 12 campos |
| sales-note-commercial-agent | [sales-note-commercial-agent](tasks/sales-note-commercial-agent.md) | sales | closed | 2026-10-29 | RF-7 | Incorporar el agente comercial (`AgentName` de `shared/`) como campo opcional `Optional<AgentName>` en la cabecera del albarán `SalesNote` |
| sales-note-currency-support | [sales-note-currency-support](tasks/sales-note-currency-support.md) | sales | closed | 2026-10-28 | RF-7 | Soporte multimoneda en la cabecera: `ExchangeRate` (tipo de cambio oficial frente al EUR) y `DocumentCurrency`, con invariante de que todos los importes de la cabecera compartan la divisa del documento |
| sales-note-rename-observations | [sales-note-rename-observations](tasks/sales-note-rename-observations.md) | sales | closed | 2026-10-28 | RF-7 | Renombrar el concepto de textos de `SalesNote` a Observaciones: `NoteText` → `ObservationText`, `DocumentNotes` → `DocumentObservations` (`publicObservations` / `internalObservations`) |
| sales-note-lines-hierarchy | [sales-note-lines-hierarchy](tasks/sales-note-lines-hierarchy.md) | sales | closed | 2026-10-28 | RF-7 | Modelo de las líneas del albarán (`SalesNoteLine`): jerarquía plana de packs, ampliaciones de taller y garantías, descuentos en cascada y cuadre de las bases con `DocumentTotals` |
| sales-note-application-dto | [sales-note-application-dto](tasks/sales-note-application-dto.md) | sales | closed | 2026-10-29 | RF-7 | Capa de entrada del albarán: `SalesNoteDto` (15 campos de cabecera) y sus sub-records, `ExternalSalesNoteStatus` y `SalesNoteAlreadyInvoicedException` |
| sales-note-application-ports | [sales-note-application-ports](tasks/sales-note-application-ports.md) | sales | closed | 2026-10-29 | RF-7 | Contrato del puerto de salida `ErpSalesNoteGateway`: estado en el ERP externo, alta y actualización del albarán (RF-7) |
| sales-note-dto-mapper | [sales-note-dto-mapper](tasks/sales-note-dto-mapper.md) | sales | closed | 2026-10-29 | RF-7 | Mapper de aplicación `SalesNoteDtoMapper`: traducción del payload HTTP de Datom al agregado `SalesNote` por factorías de dominio, con sus tests unitarios |
| sales-note-sync-use-case | [sales-note-sync-use-case](tasks/sales-note-sync-use-case.md) | sales | closed | 2026-10-29 | RF-7 | Caso de uso `SyncSalesNoteUseCase`: orquesta la sincronización del albarán (facturado / existe / no existe), devuelve `SalesNoteSyncResult` y se registra por bean de infraestructura |
| sales-note-sync-controller | [sales-note-sync-controller](tasks/sales-note-sync-controller.md) | sales | closed | 2026-10-29 | RF-7 | Adaptador primario HTTP de RF-7: `SalesNoteSyncController` con contrato Swagger, mapeo de excepciones a status HTTP y slice de tests `@WebMvcTest` |
| sales-note-albfacca-entity | [sales-note-albfacca-entity](tasks/sales-note-albfacca-entity.md) | sales | closed | 2026-10-30 | RF-7 | Entidad de persistencia de la cabecera del albarán en Wingest (`albfacca`): 12 clases JPA, 103 columnas mapeadas (incluye `EJEFAC` / `NUMFAC`) y clave natural `(can, ejealb, numalb)` |
| sales-note-albfacli-entity | [sales-note-albfacli-entity](tasks/sales-note-albfacli-entity.md) | sales | closed | 2026-10-29 | RF-7 | Entidad de persistencia de las líneas del albarán en Wingest (`albfacli`): 7 clases JPA, 31 columnas mapeadas, PK `IDRECNO` identity y FK compuesta `(can, ejealb, numalb)` hacia la cabecera |
| albfacli-ddl-contract | [albfacli-ddl-contract](tasks/albfacli-ddl-contract.md) | sales | closed | 2026-11-05 | RF-7 | Alinear el mapeo JPA de `albfacli` con el DDL real de Wingest (`UBICA`, nullability de las columnas `*div`) y vigilarlo con un test de contrato que parsea el DDL |
| albfacca-ddl-contract | [albfacca-ddl-contract](tasks/albfacca-ddl-contract.md) | sales | closed | 2026-11-05 | RF-7 | Alinear el mapeo JPA de `albfacca` (cabecera) con el DDL real de Wingest (`FECALB`, precisión del 5º tramo de IVA) y extraer el test de contrato a `test-support` como herramienta reutilizable |
| sales-note-wingest-jpa-repositories | [sales-note-wingest-jpa-repositories](tasks/sales-note-wingest-jpa-repositories.md) | sales | closed | 2026-10-30 | RF-7 | Repositorios Spring Data JPA del albarán en Wingest: `WingestSalesNoteJpaRepository` (lectura por clave natural + estado de facturación) y `WingestSalesNoteLineJpaRepository` (líneas ordenadas por `numlin` + borrado masivo), con tests de slice |
| sales-note-wingest-entity-mappers | [sales-note-wingest-entity-mappers](tasks/sales-note-wingest-entity-mappers.md) | sales | closed | 2026-10-30 | RF-7 | Mappers de infraestructura del albarán de venta: `SalesNoteEntityMapper` (cabecera `albfacca`) y `SalesNoteLineEntityMapper` (línea `albfacli`), con canal `"B"` como constante fija, correspondencia ordinal de los tramos de IVA y tests unitarios en ambas direcciones |
| commercial-agent-codrep-mapping | [commercial-agent-codrep-mapping](tasks/commercial-agent-codrep-mapping.md) | sales | closed | 2026-11-01 | RF-7 | Resolver el agente comercial contra la columna `CODREP` con el catálogo canónico de `shared/` (ADR-027): el albarán persiste el agente en cabecera y línea y lo rehidrata al leer |
| sales-note-header-update-mutation | [sales-note-header-update-mutation](tasks/sales-note-header-update-mutation.md) | sales | closed | 2026-11-01 | RF-7 | Mutación segura de la cabecera del albarán (`albfacca`) para la operación de actualización: `updateEntity` reescribe el contenido del documento preservando la clave natural, el estado de facturación (`EJEFAC`/`NUMFAC`) e `IDVENTA` |
| sales-note-wingest-gateway | [sales-note-wingest-gateway](tasks/sales-note-wingest-gateway.md) | sales | closed | 2026-11-01 | RF-7 | Adaptador Wingest del albarán de venta (`WingestSalesNoteGateway`): consulta de estado por clave natural completa, alta de cabecera y líneas, y actualización con reescritura de líneas preservando los invariantes de facturación e identidad |
| sales-note-foreign-currency-zero-defaults | [sales-note-foreign-currency-zero-defaults](tasks/sales-note-foreign-currency-zero-defaults.md) | sales | closed | 2026-11-02 | RF-7 | Cierre de R-EMB: las columnas de importe en divisa de `albfacca` (`TOTDIV`, `IMPBAS*DIV`, `IMPIVA*DIV`, `IMPREC*DIV`, …) se persisten con cero y nunca con `null`, el mapper del grupo recrea el grupo ausente y el adaptador retira su guarda defensiva |
| sales-note-counters-header | [sales-note-counters-header](tasks/sales-note-counters-header.md) | sales | closed | 2026-11-02 | RF-7 | Cierre parcial de R-CTR: el alta del albarán de venta asigna `IDVENTA` con `WingestCounterService.nextSalesId` y avanza `NUMALBCLI` con `advanceSalesNote`; `update` conserva el `IDVENTA` persistido (API sustituida por `counter-key-type-segregation`) |
| sales-note-line-reconciliation | [sales-note-line-reconciliation](tasks/sales-note-line-reconciliation.md) | sales | closed | 2026-11-02 | RF-7 | Cierre de R-CTR para las líneas: `IDLINEA` se reserva en bloque atómico (`+N` en un único `UPDATE`) y la actualización reconcilia las líneas por `NUMLIN` en lugar de borrarlas en bloque (ADR-029) |
| sales-note-customer-existence-check | [sales-note-customer-existence-check](tasks/sales-note-customer-existence-check.md) | sales | closed | 2026-11-02 | RF-7 | Verificar que el cliente del albarán existe en Wingest antes de persistir: 422 `customer_not_found` y ningún albarán huérfano (ADR-031) |
| sales-note-payment-method-existence-check | [sales-note-payment-method-existence-check](tasks/sales-note-payment-method-existence-check.md) | sales | closed | 2026-11-02 | RF-7 | Verificar que la forma de pago del albarán existe en Wingest antes de persistir: 422 `payment_method_not_found` y ningún albarán huérfano (ADR-032) |
| sales-note-product-existence-check | [sales-note-product-existence-check](tasks/sales-note-product-existence-check.md) | sales | closed | 2026-11-02 | RF-7 | Verificar que los artículos de las líneas del albarán existen en `articulo` de Wingest antes de persistir: 422 `product_not_found` y ninguna línea huérfana (ADR-033) |
| sales-note-line-hierarchy-integration-tests | [sales-note-line-hierarchy-integration-tests](tasks/sales-note-line-hierarchy-integration-tests.md) | sales | closed | 2026-11-03 | RF-7 | Seed canónico de los doce artículos reales de `articulo` y tests de integración en `WingestSalesNoteGatewayIT` de la jerarquía de líneas (equipo base + ampliación de taller + ampliación de garantía) contra el SQL Server real |
| sales-note-sync-response-dto | [sales-note-sync-response-dto](tasks/sales-note-sync-response-dto.md) | sales | in-progress | 2026-11-04 | RF-7 | `POST /api/sales-notes/sync` responde con el `SalesNoteDto` **rehidratado desde la base de datos** (patrón canónico de `customer`/`provider`): read path de producción en el gateway, mapper inverso y contrato HTTP agnóstico (ADR-035) |
| sales-note-delete | [sales-note-delete](tasks/sales-note-delete.md) | sales | closed | 2026-11-05 | RF-7c | Eliminar el albarán de venta del ERP externo: `DELETE /api/sales-notes/{exercise}/{number}`, guard de facturación revalidado (404 antes que 409) y borrado en cascada de líneas y cabecera (ADR-036) |
| sales-note-exercise-notation | [sales-note-exercise-notation](tasks/sales-note-exercise-notation.md) | sales | closed | 2026-11-05 | RF-7, RF-7c | Aceptar el ejercicio fiscal escrito con dos o cuatro dígitos y normalizarlo a los dos dígitos con que Wingest lo almacena: el VO conserva el valor tal cual y un único punto de la infraestructura convierte en cada lectura y escritura (ADR-037) |
| sales-note-consistency-audit | [sales-note-consistency-audit](tasks/sales-note-consistency-audit.md) | sales | closed | 2026-11-05 | RF-7d | Auditoría de consistencia del albarán de venta entre Datom y Wingest: comparación de columnas comparables y detección de notas y líneas divergentes |
| sales-note-enums-case-insensitivity | [sales-note-enums-case-insensitivity](tasks/sales-note-enums-case-insensitivity.md) | sales | closed | 2026-11-06 | RF-7 | Tolerancia a mayúsculas/minúsculas en los enums del contrato REST del albarán de venta, con el patrón case-insensitive de `ProductType` (ADR-041) |
| task-12-sales-note-aggregate-invariants | [task-12-sales-note-aggregate-invariants](tasks/task-12-sales-note-aggregate-invariants.md) | sales | closed | 2026-11-09 | RF-7 | Encapsular las invariantes del agregado `SalesNote`: un albarán sin líneas se rechaza en la fábrica validada (el bypass de rehidratación los tolera) — Lote 3 de la auditoría SOLID & DRY (TASK-12, ADR-053) |
| task-13-sales-note-identity-and-line-invariants | [task-13-sales-note-identity-and-line-invariants](tasks/task-13-sales-note-identity-and-line-invariants.md) | sales | closed | 2026-11-09 | RF-7 | Consolidar la identidad del albarán de venta en el VO tipado `SalesNoteId` (un solo accessor `id()`, acceso homogéneo en puertos, casos de uso y mappers) y fijar por tests la inmutabilidad de sus líneas — Lote 3 de la auditoría SOLID & DRY (TASK-13, ADR-053) |

### purchase

| Feature | Link | Module | Status | Updated | RF | Objetivo |
|---|---|---|---|---|---|---|
| purchase-sync-usecase-ports | [purchase-sync-usecase-ports](tasks/purchase-sync-usecase-ports.md) | purchase | closed | 2026-11-07 | RF-8 | Capa de aplicación del albarán de compra: comando, error sellado, puertos de salida y caso de uso de sincronización con guards pre-persist |
| purchase-sync-infrastructure-jpa | [purchase-sync-infrastructure-jpa](tasks/purchase-sync-infrastructure-jpa.md) | purchase | closed | 2026-11-07 | RF-8 | Capa de infraestructura JPA del albarán de compra: `albfaccp`/`albfaclp` mapeadas contra el DDL real, `Code(int)` canónico del proveedor, repositorios, mappers y `WingestPurchaseNoteGateway` |
| purchase-sync-persistence-jpa | [purchase-sync-persistence-jpa](tasks/purchase-sync-persistence-jpa.md) | purchase | closed | 2026-11-07 | RF-8 | Especificación técnica de la persistencia del albarán de compra: guard de facturación (`NUMFAC > 0`), asignación de `IDCOMPRA`/`IDLINEA`, serie `SERFAC`, líneas planas sin `COMENTAR` y normalización del ejercicio (ADR-037) |
| purchase-sync-http-endpoint | [purchase-sync-http-endpoint](tasks/purchase-sync-http-endpoint.md) | purchase | closed | 2026-11-07 | RF-8 | Adaptador primario HTTP de RF-8: `POST /api/purchase-notes/sync` con contrato Swagger, DTOs web en `infrastructure/http/dto`, mapeo de `PurchaseNoteSyncError` a status HTTP y slice de tests `@WebMvcTest` |
| purchase-delete-purchase-note | [purchase-delete-purchase-note](tasks/purchase-delete-purchase-note.md) | purchase | closed | 2026-11-07 | RF-8c | Eliminar el albarán de compra del ERP externo: `DELETE /api/purchase-notes/{exercise}/{number}`, guard de facturación revalidado (404 antes que 409) y borrado en cascada de líneas y cabecera (ADR-044) |
| purchase-audit-single-purchase-note | [purchase-audit-single-purchase-note](tasks/purchase-audit-single-purchase-note.md) | purchase | closed | 2026-11-07 | RF-8d | Auditoría unitaria del albarán de compra entre Datom y Wingest: `POST /api/purchase-notes/audit`, motor de auditoría compartido en `shared/application/audit/` y comparación de columnas comparables (ADR-045) |
| purchase-audit-batch-purchase-notes | [purchase-audit-batch-purchase-notes](tasks/purchase-audit-batch-purchase-notes.md) | purchase | closed | 2026-11-07 | RF-8d | Auditoría por lotes de albaranes de compra entre Datom y Wingest: `POST /api/purchase-notes/audit/batch`, sección `unexpectedInErp` (`NOTE_UNEXPECTED_IN_ERP`) y lectura por rango de fechas en `albfaccp` (ADR-046) |
| purchase-wire-module-into-app | [purchase-wire-module-into-app](tasks/purchase-wire-module-into-app.md) | purchase | closed | 2026-11-07 | RF-8, RF-8c, RF-8d | Cablear `purchase` en el ejecutable `app`: dependencia `erp-bridge-purchase` (en vez del artefacto fantasma `erp-bridge-purchasing`), `@EntityScan` y `@EnableJpaRepositories` con los paquetes de compra, y test de cableado en el contexto real |
| purchase-08-reference-gateways | [purchase-08-reference-gateways](tasks/purchase-08-reference-gateways.md) | purchase | closed | 2026-11-07 | RF-8 | Adaptadores de referencia de Wingest del albarán de compra (proveedor, forma de pago, artículo): `purchase` consume las APIs públicas de `provider`, `shared` y `catalog` y el endpoint `POST /api/purchase-notes/sync` deja de estar dormido (ADR-047) |
| purchase-09-sqlserver-integration-tests | [purchase-09-sqlserver-integration-tests](tasks/purchase-09-sqlserver-integration-tests.md) | purchase | closed | 2026-11-08 | RF-8 | Pruebas de integración del ciclo de vida del albarán de compra contra SQL Server real: sync inicial, sync idempotente con reconciliación por `NUMLIN`, guard de facturación, auditoría sin discrepancias falsas y borrado en cascada |
| purchase-reference-gateways-ocp-decoupling | [purchase-reference-gateways-ocp-decoupling](tasks/purchase-reference-gateways-ocp-decoupling.md) | purchase | closed | 2026-11-09 | RF-8 | Desacoplar los adaptadores de referencia del albarán de compra del selector `erp.adapter`: `ProviderReferenceGateway`, `PaymentMethodReferenceGateway` y `ProductReferenceGateway` son neutrales de vendor y viven en `purchase/infrastructure/gateway/` — hallazgo OCP de la auditoría SOLID & DRY (TASK-04, ADR-048) |
| task-05-domain-vendor-decoupling | [task-05-domain-vendor-decoupling](tasks/task-05-domain-vendor-decoupling.md) | purchase | closed | 2026-11-09 | RF-8 | Vendor decoupling del dominio del albarán de compra: el canal físico `CAN` sale del dominio y de los comandos, y el código de forma de pago es un carrier puro cuyo cap (`FORPAG_MAX`) vive en el mapper de Wingest — hallazgo de la auditoría SOLID & DRY (TASK-05, ADR-049) |
| task-07-purchase-payload-command-unification | [task-07-purchase-payload-command-unification](tasks/task-07-purchase-payload-command-unification.md) | purchase | closed | 2026-11-09 | RF-8, RF-8d | Unificar los 4 pares de payloads y commands duplicados del albarán de compra (sync ↔ auditoría) en `PurchaseNoteRequest`/`PurchaseNoteLineRequest` y `PurchaseNoteCommand`/`PurchaseNoteLineCommand`, con la diferencia real —la construcción del agregado— expresada como política explícita `Construction { VALIDATED, BYPASS }` — hallazgo de la auditoría SOLID & DRY (TASK-07, ADR-007 §7) |

### transversal

| Feature | Link | Module | Status | Updated | RF | Objetivo |
|---|---|---|---|---|---|---|
| audit-finding-9-error-hierarchy-defer | [audit-finding-9-error-hierarchy-defer](tasks/audit-finding-9-error-hierarchy-defer.md) | transversal | deferred | 2026-10-06 | none | Audit finding #9 — sealed error hierarchy duplication |
| canonical-test-customer-205 | [canonical-test-customer-205](tasks/canonical-test-customer-205.md) | transversal | closed | 2026-11-02 | RF-7 | Cliente canónico de pruebas 205 (GRUPO DIGALCO): seed en `data.sql` sin calificador de base de datos y fixtures de `sales/` alineados |
| catalog-shared-conventions-refactor | [catalog-shared-conventions-refactor](tasks/catalog-shared-conventions-refactor.md) | transversal | closed | 2026-10-27 | RF-6 | Refactor transversal de catalog: `WarrantyDays` a `shared/`, `ErrorSincronizacion` → `ProductSyncError` y limpieza de comentarios |
| codebase-language-consistency | [codebase-language-consistency](tasks/codebase-language-consistency.md) | transversal | closed | 2026-10-27 | none | Consistencia de idioma del codebase: identificadores y comentarios en inglés (ADR-024) |
| english-unification-tandas-2 | [english-unification-tandas-2](tasks/english-unification-tandas-2.md) | transversal | closed | 2026-10-27 | none | Tanda 2 de la unificación de idioma: proyecciones de `shared/`, constantes residuales y metadatos de build |
| intrastat-code-unification | [intrastat-code-unification](tasks/intrastat-code-unification.md) | transversal | closed | 2026-11-02 | none | Unificar la partida arancelaria / código Intrastat entre `catalog` y `sales`: un único VO en `shared/domain/valueobjects/fiscal/IntrastatCode`, fin de `TariffCode`, campo JSON `intrastatCode` en ambos módulos y lectura leniente en el read path de catálogo |
| intrastat-code-phase3-real-column | [intrastat-code-phase3-real-column](tasks/intrastat-code-phase3-real-column.md) | transversal | deferred | 2026-11-02 | none | Fase 3 diferida — estrechar el invariante de la partida arancelaria al tipo y longitud reales de la columna en Wingest, en cuanto se inspeccione la BD real (ADR-030 §4) |
| payment-method-mapping-unification | [payment-method-mapping-unification](tasks/payment-method-mapping-unification.md) | transversal | closed | 2026-11-01 | RF-4, RF-5, RF-7 | Unificar el mapeo de formas de pago: traductor de condiciones de pago en `shared/`, nombre de dominio desde la descripción del catálogo y validador de días de pago en `sales` (ADR-028) |
| phase-4-domain-integrity-value-objects | [phase-4-domain-integrity-value-objects](tasks/phase-4-domain-integrity-value-objects.md) | transversal | in-progress | 2026-10-23 | RF-4, RF-5 | Fase 4 — integridad de dominio: VOs sin cadenas vacías y códigos de país validados (incidencias 3, 44, 45) |
| product-vat-type | [product-vat-type](tasks/product-vat-type.md) | transversal | closed | 2026-10-27 | RF-6 | Tipo impositivo de IVA de producto (`ProductVatType`) de punta a punta: enum en `shared/`, dominio, aplicación y columna `articulo.TIPIVAART` |
| product-vat-type-english-descriptions | [product-vat-type-english-descriptions](tasks/product-vat-type-english-descriptions.md) | transversal | closed | 2026-11-06 | RF-6 | Eliminar las descripciones en español del enum `ProductVatType` (`shared/`): el accessor `description()` era código muerto; el `code` físico se conserva (ADR-024, ADR-041) |
| phase-5-sentinels-and-business-literals | [phase-5-sentinels-and-business-literals](tasks/phase-5-sentinels-and-business-literals.md) | transversal | in-progress | 2026-10-23 | RF-4, RF-5 | Fase 5 — centinelas del ERP, códigos de agente y literales de negocio (incidencias 38, 41, 47, 48 + deuda nz) |
| phase-6-contact-vos-and-dtos-null-safety | [phase-6-contact-vos-and-dtos-null-safety](tasks/phase-6-contact-vos-and-dtos-null-safety.md) | transversal | in-progress | 2026-10-23 | RF-4, RF-5 | Fase 6 — Contact VOs y DTOs null-safe en customer y provider (cierra la deuda nz de contactos) |
| refactor-phase-3-shared-mappers-cleanup | [refactor-phase-3-shared-mappers-cleanup](tasks/refactor-phase-3-shared-mappers-cleanup.md) | transversal | closed | 2026-10-23 | RF-4, RF-5 | Fase 3 — limpieza DRY de mappers Wingest: utilidades canónicas en shared (ADR-021) |
| seed-real-provider-3366 | [seed-real-provider-3366](tasks/seed-real-provider-3366.md) | transversal | closed | 2026-11-08 | RF-5, RF-8 | Proveedor real 3366 (CHG-Meridian AG) y su población DE-64521 en `data.sql` y en un seed de `test-support` que lo consume el IT de compra |
| test-seed-families-data | [test-seed-families-data](tasks/test-seed-families-data.md) | transversal | closed | 2026-10-26 | RF-6 | Datos semilla reales de COPEUR02.dbo.familia para los ITs de resolución de categoría |
| testcontainers-global-container | [testcontainers-global-container](tasks/testcontainers-global-container.md) | transversal | closed | 2026-10-22 | none | Un único contenedor SQL Server para todo el reactor, una BD por módulo |
| testcontainers-integration-tests | [testcontainers-integration-tests](tasks/testcontainers-integration-tests.md) | transversal | closed | 2026-10-21 | none | Ejecutar los IT contra SQL Server real con Testcontainers (un contenedor) |
| wire-contract-decouple-wingest-codes | [wire-contract-decouple-wingest-codes](tasks/wire-contract-decouple-wingest-codes.md) | transversal | closed | 2026-11-06 | RF-6, RF-7 | Desacoplar el contrato REST de los códigos físicos de Wingest: `ProductVatType` y `BillingSeries` viajan como tokens de dominio en inglés y `TIPIVAART`/`SERFAC` quedan en los traductores de infraestructura (ADR-042) |
| truncation-policy-mssql-reframe | [truncation-policy-mssql-reframe](tasks/truncation-policy-mssql-reframe.md) | transversal | draft | 2026-10-21 | none | Reencuadrar la §6 de truncation-policy según SQL Server real (ADR-019) |
| unified-erp-adapter-selector | [unified-erp-adapter-selector](tasks/unified-erp-adapter-selector.md) | transversal | closed | 2026-10-21 | none | Unificar los cuatro selectores de ERP en la propiedad única erp.adapter |
| vat-regime-and-iso-status-cleanup | [vat-regime-and-iso-status-cleanup](tasks/vat-regime-and-iso-status-cleanup.md) | transversal | closed | 2026-11-06 | RF-4, RF-5 | H5/H6 de la auditoría de enums: `VatRegime` permanece como Value Object (el enum de dominio se difiere hasta que Datom entregue su taxonomía) con un **único** traductor canónico de `REGIVA` en `shared/`, en los tres módulos que la escriben, y `IsoStatus` sin payload `description()` (ADR-043) |
| task-06-customer-provider-mappers-dry | [task-06-customer-provider-mappers-dry](tasks/task-06-customer-provider-mappers-dry.md) | transversal | closed | 2026-11-09 | RF-4, RF-5 | Unificar los 5 pares de formateadores Wingest duplicados entre `customer/` y `provider/` en `shared/infrastructure/erp/wingest/mapping/` (CIF, `usuprop`, dirección, nombre y columnas de contacto); los caps por tabla siguen en el módulo que escribe la columna — hallazgo de la auditoría SOLID & DRY (TASK-06, ADR-021 §2.4) |
| task-08-payment-conditions-read-symmetry | [task-08-payment-conditions-read-symmetry](tasks/task-08-payment-conditions-read-symmetry.md) | transversal | closed | 2026-11-09 | RF-4, RF-5, RF-7 | Completar la simetría declarada de `PaymentConditionsColumnTranslator`: la lectura de `PRIPAG`/`NUMPAG` (`null` o `0` → `null`) vive una sola vez en el traductor canónico y `customer/`, `provider/` y `sales/` delegan — hallazgo de la auditoría SOLID & DRY (TASK-08, ADR-028 §5) |
| task-10-sync-not-found-removal | [task-10-sync-not-found-removal](tasks/task-10-sync-not-found-removal.md) | transversal | closed | 2026-11-09 | RF-4, RF-5, RF-6 | Retirar la variante `NotFound()` que ningún productor construye y el 404 que el bridge nunca emite: los tres endpoints de sincronización (catalog, customer, provider) son upserts, así que su error sellado queda con `ValidationError` y `TechnicalError` y el OpenAPI deja de anunciar un 404 imposible — hallazgo de la auditoría SOLID & DRY (TASK-10, ADR-050) |
| task-11-http-error-contract-standardization | [task-11-http-error-contract-standardization](tasks/task-11-http-error-contract-standardization.md) | transversal | closed | 2026-11-09 | RF-1, RF-2, RF-3, RF-4, RF-5, RF-6, RF-7, RF-8 | Un único cuerpo de error (`ErrorResponse` en `shared/infrastructure/http/`) y una única política de status: el marcador `MalformedPayloadException` hace que un payload malformado sea 400 y un invariante de negocio 422, en los nueve controllers del bridge — hallazgo de la auditoría SOLID & DRY (TASK-11, ADR-050) |
| task-14-controller-property-binding | [task-14-controller-property-binding](tasks/task-14-controller-property-binding.md) | transversal | closed | 2026-11-09 | RF-1, RF-2, RF-3, RF-4, RF-5, RF-6, RF-7, RF-8 | Publicar los nueve controllers REST por `@ConditionalOnProperty(erp.adapter=wingest)` en lugar de `@ConditionalOnBean`: un fallo de cableado rompe el arranque en vez de borrar el endpoint en silencio del OpenAPI — hallazgo de la auditoría SOLID & DRY (TASK-14, ADR-052) |
| task-15-customer-provider-gateway-segregation | [task-15-customer-provider-gateway-segregation](tasks/task-15-customer-provider-gateway-segregation.md) | transversal | closed | 2026-11-09 | RF-4, RF-5 | Segregar en `customer` y `provider` el puerto de escritura (`ErpCustomerGateway`/`ErpProviderGateway`, sólo `save`) del puerto de lectura de referencia (`ErpCustomerReferenceGateway`/`ErpProviderReferenceGateway`), y retirar el `findByCode` muerto con su dependencia `PostalCodeProjectionResolver` — hallazgo de la auditoría SOLID & DRY (TASK-15, ADR-051) |

### docs

| Feature | Link | Module | Status | Updated | RF | Objetivo |
|---|---|---|---|---|---|---|
| agents-md-skill-extraction | [agents-md-skill-extraction](tasks/agents-md-skill-extraction.md) | docs | closed | 2026-10-03 | none | Extraer el contenido operativo duplicado de AGENTS.md a skills |
| docs-sales-note-domain-design | [docs-sales-note-domain-design](tasks/docs-sales-note-domain-design.md) | docs | closed | 2026-10-29 | RF-7 | Documentación exhaustiva del dominio de `SalesNote` (albarán de venta) + tres diagramas UML en SVG (estructural, cabecera, líneas) |
| javadoc-package-info-cleanup | [javadoc-package-info-cleanup](tasks/javadoc-package-info-cleanup.md) | docs | draft | 2026-10-04 | none | Eliminar todo el Javadoc y los package-info.java del proyecto |
| project-state-documentation | [project-state-documentation](tasks/project-state-documentation.md) | docs | closed | 2026-10-22 | none | Reescribir el Estado del README, AGENTS §9 y el índice de ODD |
| standardize-odd-frontmatter | [standardize-odd-frontmatter](tasks/standardize-odd-frontmatter.md) | docs | closed | 2026-10-22 | none | Normalizar el frontmatter YAML de los feature documents de ODD |

### Estado

- `draft` — documento de plan o propuesta, sin evidencia de implementación.
- `in-progress` — implementado parcialmente, o implementado pero sin cobertura de tests en verde.
- `closed` — implementado en el código Y cubierto por tests que pasan.
- `deferred` — pospuesto explícitamente por el owner.

`closed` exige las dos cosas: implementación en el código y tests que pasan.

### Cómo se usa

- Un feature document nuevo va en `odd/tasks/<feature>.md`.
- El topic key del espejo en Engram es `odd/<feature-name>/tasks`.
- Los cambios pequeños y bien entendidos no necesitan documento.
- Cuando añades un documento, actualiza su frontmatter; este índice se regenera desde el frontmatter.
