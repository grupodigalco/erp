# ODD — índice de feature documents

ODD es el flujo de trabajo del repositorio para los cambios sustanciales.
Cada feature se documenta en `odd/tasks/<feature-name>.md` y tiene un espejo en Engram bajo el topic key `odd/<feature-name>/tasks`.
Un documento de feature lleva objetivo, alcance, checklist de tareas con IDs estables, notas de progreso, evidencia de verificación y un siguiente paso.
Este índice es el punto de entrada: una fila por documento, con el estado deducido **del propio documento**.

### shared/

| Feature | Link | Date | Status | Objetivo |
|---|---|---|---|---|
| audit-finding-9-error-hierarchy-defer | [audit-finding-9-error-hierarchy-defer](tasks/audit-finding-9-error-hierarchy-defer.md) | 2026-10-06 | Diferido | Reevaluar el hallazgo #9 de jerarquías de error y diferir su unificación |
| extract-shared-cross-module-vos | [extract-shared-cross-module-vos](tasks/extract-shared-cross-module-vos.md) | 2026-10-13 | Cerrado | Extraer a `shared/` los VOs Address, Contact y PaymentMethod duplicados |
| move-shared-vo-tests | [move-shared-vo-tests](tasks/move-shared-vo-tests.md) | — | — | Mover a `shared/` los cinco tests de invariantes de VOs ya promovidos |
| postal-code-lookup-redesign | [postal-code-lookup-redesign](tasks/postal-code-lookup-redesign.md) | — | Cerrado | Rediseñar el lookup de códigos postales por país y evitar `codpos` inexistentes |
| postal-code-read-path-unification | [postal-code-read-path-unification](tasks/postal-code-read-path-unification.md) | — | Cerrado | Unificar el read path de códigos postales y los textos de error de sync |
| shared-domain-restructure | [shared-domain-restructure](tasks/shared-domain-restructure.md) | 2026-10-05 | Cerrado | Reubicar excepciones de dominio y agrupar los VOs comunes en `shared/` |

### customer/

| Feature | Link | Date | Status | Objetivo |
|---|---|---|---|---|
| customer-activity-active | [customer-activity-active](tasks/customer-activity-active.md) | 2026-09-20 | En curso | Añadir `activity` y `active` al flujo de sincronización de clientes |
| customer-application-style-alignment | [customer-application-style-alignment](tasks/customer-application-style-alignment.md) | — | En curso | Alinear el estilo sealed-type de `customer/application/` con `SyncErrorMapper` |
| customer-currency | [customer-currency](tasks/customer-currency.md) | — | Borrador | Añadir la `Currency` del cliente hasta la columna `CODDIV` de Wingest |
| customer-entity-mapper-composition | [customer-entity-mapper-composition](tasks/customer-entity-mapper-composition.md) | 2026-10-03 | En curso | Descomponer `CustomerEntityMapper` en seis sub-mappers y una fachada fina |
| customer-entity-mapper-facade-symmetric-and-srp | [customer-entity-mapper-facade-symmetric-and-srp](tasks/customer-entity-mapper-facade-symmetric-and-srp.md) | — | — | Renombrar `apply*` a `toEntity*` y extraer los `resolve*` a `ColumnResolvers` |
| customer-entity-mapper-javadoc-lean | [customer-entity-mapper-javadoc-lean](tasks/customer-entity-mapper-javadoc-lean.md) | 2026-10-03 | Borrador | Reducir el Javadoc de `CustomerEntityMapper` a lo estrictamente necesario |
| customer-entity-others-fields-payment-srp | [customer-entity-others-fields-payment-srp](tasks/customer-entity-others-fields-payment-srp.md) | — | Cerrado | Mover 4 columnas de pago de `CustomerEntityOthersFields` a `PaymentMethod` |
| customer-mapper-refactor | [customer-mapper-refactor](tasks/customer-mapper-refactor.md) | 2026-10-05 | En curso | Reparar las capas de `CustomerMapper` y su frontera DTO-dominio (SOLID/DRY) |
| customer-mapper-test-organization | [customer-mapper-test-organization](tasks/customer-mapper-test-organization.md) | 2026-10-04 | En curso | Un test por clase de producción en el paquete `mapper/` de `customer/` |
| customer-registrationdate-required-and-ts-stamping | [customer-registrationdate-required-and-ts-stamping](tasks/customer-registrationdate-required-and-ts-stamping.md) | — | Borrador | Hacer `registrationDate` obligatorio y estampar `TS` en cada guardado |
| customer-sync-use-case-orchestration | [customer-sync-use-case-orchestration](tasks/customer-sync-use-case-orchestration.md) | — | Borrador | Mover la orquestación de negocio del gateway al caso de uso `SyncCustomer` |
| customer-test-fixtures-dry-refactor | [customer-test-fixtures-dry-refactor](tasks/customer-test-fixtures-dry-refactor.md) | — | — | Consolidar los fixtures en `CustomerMother` y eliminar builders duplicados |
| h3-customer-controller-422 | [h3-customer-controller-422](tasks/h3-customer-controller-422.md) | 2026-10-03 | Cerrado | Verificar que las excepciones de dominio del mapper devuelven HTTP 422 |
| registration-date-vo | [registration-date-vo](tasks/registration-date-vo.md) | 2026-09-20 | En curso | VO `RegistrationDate` en capas: `Date`/`DateTime` genéricos en `shared/` + regla de futuro |
| validator-ports-decoupling | [validator-ports-decoupling](tasks/validator-ports-decoupling.md) | — | En curso | Desacoplar `CifValidatorPort` y `PaymentDaysValidatorPort` de `ErrorSincronizacion` |
| vat-regime-vo | [vat-regime-vo](tasks/vat-regime-vo.md) | 2026-09-20 | Cerrado | Extraer `VatRegime` como VO con la invariante de longitud en código |
| wingest-customer-gateway-findbycode-projection-extraction | [wingest-customer-gateway-findbycode-projection-extraction](tasks/wingest-customer-gateway-findbycode-projection-extraction.md) | — | Borrador | Extraer la resolución de projection a `PostalCodeProjectionResolver` (SRP) |
| wingest-customer-gateway-save-refactor | [wingest-customer-gateway-save-refactor](tasks/wingest-customer-gateway-save-refactor.md) | — | Borrador | Descomponer `save()` del gateway en helpers con responsabilidad única (SRP/DRY) |
| wingest-sync-error-mapper-extraction | [wingest-sync-error-mapper-extraction](tasks/wingest-sync-error-mapper-extraction.md) | 2026-10-06 | En curso | Extraer el mapeo de errores de lookup a `WingestSyncErrorMapper` |
| withholding-rate-vo | [withholding-rate-vo](tasks/withholding-rate-vo.md) | 2026-09-20 | En curso | Extraer `WithholdingRate` como VO con invariantes 0–100 y 2 decimales |

### provider/

| Feature | Link | Date | Status | Objetivo |
|---|---|---|---|---|
| provider-application-style-alignment | [provider-application-style-alignment](tasks/provider-application-style-alignment.md) | 2026-10-15 | Cerrado | Auditar el estilo sealed-type de `provider/application/` (hallazgo N1) |
| provider-controller-422-h3 | [provider-controller-422-h3](tasks/provider-controller-422-h3.md) | 2026-10-15 | Cerrado | Verificar que las excepciones de dominio del mapper devuelven HTTP 422 |
| provider-domain-skeleton | [provider-domain-skeleton](tasks/provider-domain-skeleton.md) | — | En curso | Crear el esqueleto de dominio de `provider/`: entidad y VOs, sin DTOs ni tests |
| provider-entity-others-fields-srp | [provider-entity-others-fields-srp](tasks/provider-entity-others-fields-srp.md) | — | Cerrado | Auditar SRP de `ProviderEntityOthersFields` (22 columnas) sin cambios de producción |
| provider-jpa-test-infrastructure | [provider-jpa-test-infrastructure](tasks/provider-jpa-test-infrastructure.md) | — | Borrador | IT de round-trip JPA de `ProviderEntity` con las 59 columnas mapeadas |
| provider-mapper-test-organization | [provider-mapper-test-organization](tasks/provider-mapper-test-organization.md) | — | — | Un test por clase de producción en el paquete `mapper/` de `provider/` |
| provider-sync-use-case-orchestration | [provider-sync-use-case-orchestration](tasks/provider-sync-use-case-orchestration.md) | — | Borrador | Mover la orquestación al caso de uso `SyncProvider` y adelgazar el gateway |
| provider-test | [provider-test](tasks/provider-test.md) | 2026-10-15 | En curso | Añadir el test del agregado `Provider` con sus invariantes de fábrica |
| provider-usuprop-line3-null-collapse | [provider-usuprop-line3-null-collapse](tasks/provider-usuprop-line3-null-collapse.md) | 2026-10-15 | En curso | Evitar el literal `null null` en `UsupropFormatter.line3` (ADR-015) |
| rf5-provider-entity | [rf5-provider-entity](tasks/rf5-provider-entity.md) | 2026-10-13 | Cerrado | Generar la capa JPA de `ProviderEntity` y sus seis `@Embeddable` |
| rf5-provider-entity-mapper | [rf5-provider-entity-mapper](tasks/rf5-provider-entity-mapper.md) | — | Borrador | Puente Entity–Domain de `Provider`: fachada más seis sub-mappers |
| rf5-provider-gateway | [rf5-provider-gateway](tasks/rf5-provider-gateway.md) | — | — | Puerto y adaptador `ErpProviderGateway` con UPSERT y preflight 422 |

### app/ / transversal

| Feature | Link | Date | Status | Objetivo |
|---|---|---|---|---|
| testcontainers-global-container | [testcontainers-global-container](tasks/testcontainers-global-container.md) | — | Cerrado | Un único contenedor SQL Server para todo el reactor, una BD por módulo |
| testcontainers-integration-tests | [testcontainers-integration-tests](tasks/testcontainers-integration-tests.md) | 2026-10-21 | Cerrado | Ejecutar los IT contra SQL Server real con Testcontainers (un contenedor) |
| truncation-policy-mssql-reframe | [truncation-policy-mssql-reframe](tasks/truncation-policy-mssql-reframe.md) | — | Borrador | Reencuadrar la §6 de `truncation-policy` según SQL Server real (ADR-019) |
| unified-erp-adapter-selector | [unified-erp-adapter-selector](tasks/unified-erp-adapter-selector.md) | — | Cerrado | Unificar los cuatro selectores de ERP en la propiedad única `erp.adapter` |

### docs / repo hygiene

| Feature | Link | Date | Status | Objetivo |
|---|---|---|---|---|
| agents-md-skill-extraction | [agents-md-skill-extraction](tasks/agents-md-skill-extraction.md) | — | En curso | Extraer el contenido operativo duplicado de `AGENTS.md` a cinco skills |
| javadoc-package-info-cleanup | [javadoc-package-info-cleanup](tasks/javadoc-package-info-cleanup.md) | 2026-10-04 | Borrador | Eliminar todo el Javadoc y los `package-info.java` del proyecto |
| project-state-documentation | [project-state-documentation](tasks/project-state-documentation.md) | — | En curso | Reescribir el `## Estado` del README, AGENTS §9 y el índice de ODD |

## Estado

- `Cerrado` — el documento declara explícitamente que está cerrado o completado.
- `En curso` — el documento declara trabajo en curso o deja pasos pendientes.
- `Diferido` — el documento declara explícitamente que se difiere.
- `Borrador` — documento de plan o propuesta sin evidencia de implementación.
- `—` — el documento no lleva ningún marcador de estado explícito.

## Cómo se usa

- Un feature document nuevo va en `odd/tasks/<feature-name>.md`; el topic key del espejo en Engram es `odd/<feature-name>/tasks`.
- El documento lleva objetivo, alcance, checklist con IDs estables de tarea, notas de progreso, evidencia de verificación y un siguiente paso.
- Añade su fila a este índice cuando el documento exista, para que el cambio en vuelo sea localizable sin recorrer los ficheros.
- Los cambios pequeños y bien entendidos no necesitan documento: en ese caso no hay nada que crear aquí.
