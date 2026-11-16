# ADR-014: Provider Sync Orchestration Lives in the Use Case

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-10-14 |
| **Promoción** | Aceptado el 2026-10-14 con la limpieza de `WingestProviderGateway`. Originado en el follow-up de ADR-013: el patrón "thin persistence adapter + use-case orchestrator" se replica al módulo `provider/` para RF-5 (Provider Synchronization). Skills `clean-architecture` (ports vs adapters) y `tdd-strict` (RED-GREEN-REFACTOR) guían la implementación. Referencia operativa: [`odd/tasks/provider-sync-use-case-orchestration.md`](../../odd/tasks/provider-sync-use-case-orchestration.md) commits 1–6. |
| **Alcance** | `provider/` — el sync de proveedor con el ERP Externo (RF-5). Patrón heredado de ADR-013; cualquier adapter que crezca del mismo modo (`SqlpymeProviderGateway` futuro) hereda este shape sin discusión. |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.2 (stateless bridge, single-caller); [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-008](./ADR-008-erp-gateway-naming-convention.md) (vendor en el adapter); [ADR-009](./ADR-009-politica-truncado-campos-sync-erp.md) §2.2 (validación en adapter, no en mapper); [ADR-012](./ADR-012-jpa-upsert-natural-pk.md) (UPSERT + reload en el gateway); [ADR-013](./ADR-013-customer-sync-use-case-orchestration.md) (precedente de orquestación en el use case). |
| **Actualizado** | Inicial. Diff vs ADR-013 limitado a: (1) shape del `ProviderIdentificationDto` (11 campos, sin `Activity`/`GroupCode`, con `FinancialExpenseRate` reemplazando `WithholdingRate`); (2) shape del `ProviderCommercialDto` (`ProviderType` + `IsoStatus` reemplazando `BillingType` + `CreditRisk`); (3) los mensajes de `WingestProviderCifValidator` y `WingestProviderPaymentDaysValidator` referencian "proveedor" en lugar de "cliente". Sin cambios en la forma del orquestador. Enmendado el 2026-11-16 (ver nota de enmienda abajo): la decisión de fondo —el caso de uso orquesta, el gateway sólo persiste— no cambia. |
| **Enmienda 2026-11-16** | El texto original usa nombres que el código ya no tiene. (1) El caso de uso se llama hoy **`SyncProviderUseCase`** y es una **clase concreta final sin interfaz propia** (ADR-059): no existe `SyncProviderUseCaseImpl`. (2) **`TechnicalError` reside en `shared/application/ports/`** (`TechnicalError.PersistenceFailure`), no en `provider/application/ports/`: es un tipo sellado compartido por `customer/` y `provider/` (ADR-023). (3) En consecuencia, `ErpProviderGateway.save` recibe la **`PaymentMethodProjection`** completa —no un `String forpagCode`— y el nombre de la forma de pago se rehidrata de la proyección (ADR-022). Ninguna de estas tres correcciones altera la regla de orquestación de este ADR. |

---

## 1. Contexto

Antes de este ADR, `WingestProviderGateway.sync(...)` mezclaba las mismas **cuatro responsabilidades** que `WingestCustomerGateway.save(Customer)` mezclaba pre-ADR-013:

1. **Validación round-trip** — cap del CIF (varchar(20) en Wingest `proveedo.cif`) + cap de días de pago (DIAPAG ≤ 2).
2. **Lookup cross-module** — `LocatePaymentMethodUseCase` para resolver el `forpag`, `LocatePostalCodeUseCase` para resolver la proyección de la dirección.
3. **Mapeo de errores** — `PaymentMethodError` / `PostalCodeError` (sealed types de `shared/`) traducidos a `ProviderSyncError` (sealed type de `provider/application/usecase/`) vía `SyncErrorMapper`.
4. **Persistencia** — map a `ProviderEntity`, `jpaRepository.save`, reload por `@Id` (UPSERT, ADR-012), map de vuelta a domain, proyección a DTO.

El `sync` del gateway arrastraba además cuatro dependencias de constructor (`LocatePaymentMethodUseCase`, `LocatePostalCodeUseCase`, `WingestProviderJpaRepository`, mappers inline) y la mitad de los imports de `provider/application/`. Esto violaba SRP a nivel de clase y forzaba al adapter a conocer el vocabulario del use case (`ProviderSyncError`, `ProviderDto`).

### 1.1 Síntomas pre-ADR

- **Tests del gateway cubrían orquestación**, no persistencia. Los 17 escenarios del IT se dividían 4 persistencia / 13 orquestación (validación + lookup + traducción). La cobertura del *puente* quedaba diluida.
- **Cambiar Wingest por Sqlpyme** significaba re-implementar la misma orquestación en `SqlpymeProviderGateway.sync`, con un cap de CIF probablemente distinto y un lookup quizás distinto.
- **El dominio de errores del use case vivía en el adapter**. `ProviderSyncError.ValidationError` se construía dentro del adapter `WingestProviderGateway`, fuera del paquete `application/usecase/`. Un cambio en la jerarquía `ProviderSyncError` obligaba a tocar el adapter.
- **El dominio del proveedor se duplicaba en `provider/infrastructure/erp/wingest/mapper/identification/` y en `provider/application/dto/`**, pero la orquestación seguía en el adapter — no había un único punto de "este es el flujo del sync".

### 1.2 Línea de base (commit `898f016`, último commit pre-ADR)

| Métrica | Antes |
|---|---|
| Líneas `WingestProviderGateway.sync()` | 50+ (con validación + lookup + error mapping) |
| Responsabilidades de `gateway.sync` | 4 (mismas que ADR-013 §1.2) |
| Dependencias del constructor del gateway | 2 (lectura) + 4 (escritura) |
| Tests IT escenarios de orquestación | 13 |
| Tests IT escenarios de persistencia | 4 |

## 2. Decisión

Se adopta la **misma regla que ADR-013 aplicada al módulo provider**: "el gateway es un thin persistence adapter; la orquestación de negocio vive en el use case". Codificada así:

1. **El gateway sólo persiste**. Su `save` recibe las proyecciones que el use case ya resolvió (`forpagCode`, `PostalCodeProjection`), mapea a `ProviderEntity`, llama a `jpaRepository.save`, recarga por `@Id` (UPSERT, ADR-012), y devuelve el `Provider` (dominio) resultante. Nada más.
2. **El use case es el orquestador**. El `SyncProviderUseCaseImpl.execute(dto)` hace, en orden: DTO → dominio, validaciones vendor-specific (CIF + payment-days), lookup de `forpagCode`, lookup condicional de `PostalCodeProjection`, persist vía gateway, dominio → DTO.
3. **Vendor-specific preflight via ports**. Las validaciones que conocen la columna (`varchar(20)`, `DIAPAG ≤ 2`) viven detrás de los ports `CifValidatorPort` y `PaymentDaysValidatorPort`. Cada vendor implementa su variante (`WingestProviderCifValidator`, futura `SqlpymeProviderCifValidator`).
4. **El gateway no conoce `ProviderSyncError`**. Su contrato devuelve `Result<Provider, TechnicalError>`. La traducción a `ProviderSyncError.TechnicalError` la hace el use case. Esto elimina el acoplamiento gateway ↔ use case error type.
5. **`@Transactional` se queda en el gateway.save**. Los lookups son read-only y auto-transaccionales en sus propios use cases (ADR-005 §"Why ports do NOT wrap reference-data reads in `Result<T, E>`"). Sólo la escritura necesita el JPA flush point.
6. **La postal-code lookup se llama siempre que `billingAddress != null`** (decisión Q4, heredada de ADR-013).

### 2.1 Puertos añadidos

| Puerto | Paquete | Implementación |
|---|---|---|
| `CifValidatorPort` | `provider/application/ports/` | `WingestProviderCifValidator` (`@ConditionalOnProperty(name="erp.adapter", havingValue="wingest")`) |
| `PaymentDaysValidatorPort` | `provider/application/ports/` | `WingestProviderPaymentDaysValidator` (idem) |
| `TechnicalError` (sealed) | `provider/application/ports/` | `TechnicalError.PersistenceFailure(message)` |
| `ErpProviderGateway.save` (firma nueva) | `provider/application/ports/` | `WingestProviderGateway.save(Provider, String forpagCode, PostalCodeProjection postalProjection) → Result<Provider, TechnicalError>` |

### 2.2 Responsabilidades movidas (mismo refactor que ADR-013 §2.2)

| Antes (gateway) | Después (use case) |
|---|---|
| Validación CIF > 20 chars | `cifValidator.validate(provider)` |
| Validación paymentDays > 2 | `paymentDaysValidator.validate(provider)` |
| `LocatePaymentMethodUseCase.locate(...)` | `resolvePaymentMethod(provider)` (helper privado del use case) |
| `LocatePostalCodeUseCase.locate(...)` | `resolvePostalCode(provider)` (helper privado del use case, condicional) |
| Mapeo `PaymentMethodError → ProviderSyncError` | `SyncErrorMapper.fromPaymentMethodError(...)` |
| Mapeo `PostalCodeError → ProviderSyncError` | `SyncErrorMapper.fromPostalCodeError(...)` |
| Wrap JPA exceptions a `Result.Error` | El gateway devuelve `Result.Error(PersistenceFailure)`; el use case lo envuelve en `ProviderSyncError.TechnicalError` |

### 2.3 Forma del nuevo write path (literalmente la misma secuencia que ADR-013 §2.3)

```
execute(dto):
  ProviderDtoMapper.toDomain(dto)                          # domain
  cifValidator.validate(provider)                            # port: vendor preflight
  paymentDaysValidator.validate(provider)                  # port: vendor preflight
  LocatePaymentMethodUseCase.locate(name)                 # shared port + use case
  (if billingAddress != null)
    LocatePostalCodeUseCase.locate(country, postalCode)   # shared port + use case
  gateway.save(provider, forpagCode, postalProjection)     # persistence adapter
  ProviderDtoMapper.toDto(saved)                          # domain → DTO
```

El write path es lineal y leíble de arriba abajo: cada línea es una responsabilidad y cada dependencia es un puerto. El único adapter que toca SQL/JPA es el `gateway.save`.

## 3. Diferencias específicas del proveedor vs el espejo customer

La similitud con ADR-013 es deliberada. Las diferencias se reducen al shape del DTO/dominio; la orquestación es **idéntica**.

### 3.1 Identificación: `FinancialExpenseRate` en lugar de `WithholdingRate`

`ProviderIdentificationDto.financialExpenseRate` reemplaza `CustomerIdentificationDto.withholdings`. La diferencia de dominio:

- `WithholdingRate` (% de retención fiscal del cliente) es un VO de `shared/.../tax/`.
- `FinancialExpenseRate` (% de gastos financieros del proveedor) es un VO de `shared/.../tax/`.

Ambos llevan `@Digits(integer = 3, fraction = 2)` en el DTO y `description` en español. Sin cambios en la orquestación: el VO se construye durante `toDomain()`, igual que `WithholdingRate` en el caso del customer.

### 3.2 Identificación: 11 campos (sin `Activity`, sin `GroupCode`)

`ProviderIdentificationDto` tiene 11 campos; el `CustomerIdentificationDto` tiene 13. Los dos campos excluidos:

- **`activity: List<String>`** — el cliente tiene lista de actividades (p.ej. `["Empresa", "Autónomo"]`); el proveedor no. La omisión es **deliberada**, no un olvido: el dominio del proveedor no requiere clasificación de actividad a este nivel; el ERP Externo no la soporta.
- **`groupCode: Integer`** — el cliente pertenece a un grupo contable (>0); el proveedor no. El VO `GroupCode` queda únicamente en `customer/domain/`.

Esto significa: `ProviderDtoMapper.toDomain(...)` no necesita `Activity.create(...)` ni `GroupCode.of(...)`. La línea equivalente del customer:

```java
// customer (ADR-013 §2.3):
Activity activity = Activity.create(dto.activity());
GroupCode groupCode = GroupCode.of(dto.groupCode());
return CustomerIdentification.create(code, country, ..., activity, groupCode);
```

se reduce en provider a:

```java
// provider (ADR-014):
return ProviderIdentification.create(code, country, ..., financialExpenseRate, taxInvestment,
        legalName, tradeName);
```

### 3.3 Commercial: `ProviderType` + `IsoStatus` reemplazan `BillingType` + `CreditRisk`

`ProviderCommercialDto` (6 campos) reemplaza los pares `BillingType` + `String customerType` + `BigDecimal creditRisk` (3 campos +) del customer con `ProviderType` + `IsoStatus` (2 enums tipados). Razones:

- `ProviderType` (PROVIDER, CREDITOR, CARRIER) es cerrado y se traduce en Wingest a una columna `tipopr` con valores cerrados; un enum es la representación correcta.
- `IsoStatus` (NONE, CERTIFICATE_APPROVED, HISTORY_APPROVED, TRIAL_APPROVED, REJECTED_APPROVED, REJECTED) es cerrado y se traduce a una columna `isoest`; un enum es la representación correcta.
- `BillingType` (DAILY, MONTHLY, ...) del customer no aplica al proveedor (los proveedores no tienen ciclo de facturación como los clientes).
- `creditRisk: BigDecimal` del customer no aplica al proveedor.

Los tres campos restantes del commercial (`agent`, `transportType`, `shippingService`, `currency`) se conservan con la misma forma. Sin cambios en la orquestación.

### 3.4 Preflight del CIF: mensaje en español, mismo cap

`WingestProviderCifValidator` reutiliza el MISMO cap (`varchar(20)` en Wingest `proveedo.cif`) y el MISMO formato de mensaje ("El cif del proveedor excede los 20 caracteres del ERP Externo (tiene N). No se puede truncar el identificador fiscal."). La única diferencia con el mensaje del customer es la palabra "proveedor" en lugar de "cliente". El mapping del CIF al cap se delega a `ProviderCifColumnTranslator.CIF_MAX`, ya existente.

### 3.5 Preflight de payment-days: mismo cap

`WingestProviderPaymentDaysValidator` usa el MISMO cap (≤ 2 días) que `WingestPaymentDaysValidator` del customer, con el MISMO formato de mensaje ("Wingest sólo soporta hasta 2 días de pago (proveedor tiene N)"). La razón de negocio del cap es la misma: Wingest sólo expone `diapag1` y `diapag2` (dos columnas).

### 3.6 Forma del `Provider` aggregate y uso del mapper

`Provider.create(...)` (factory, ADR-007) sigue siendo el constructor validado que el mapper usa para DTO → Domain; `new Provider(...)` (bypass, ADR-007 §3.8) lo usa el `WingestProviderEntityMapper` para read path. Sin cambios — el mapper del use case ya estaba alineado.

## 4. Rationale

### 4.1 ¿Por qué replicar ADR-013 en lugar de tratarlo como excepción?

El argumento es la **dirección de la dependencia**:

- **Si el orquestador vive en el gateway**, la dirección es: `infrastructure/gateway → application/usecase → domain`. El gateway necesita conocer `ProviderSyncError` (use-case error type) y `ProviderDto` (DTO). Cambio de vendor (Sqlpyme): se re-implementa la misma orquestación.
- **Si el orquestador vive en el use case**, la dirección es: `application/usecase → infrastructure/gateway/`. El gateway sólo necesita conocer `Provider` (domain) y `forpagCode`/`PostalCodeProjection` (claves externas y proyecciones). Cambio de vendor: nueva implementación del gateway, use case intacto.

La dirección importa porque el **punto de cambio** ya está identificado por la naturaleza del adapter. `WingestProviderGateway` cambia cuando Wingest cambia (nueva columna, nuevo cap, nuevo `tipopr`); nunca cambia cuando Datom añade un campo. Esa es la razón por la que la orquestación debe vivir lo más cerca posible del dominio del problema (use case), no del adaptador (gateway).

### 4.2 ¿Por qué lift de los validadores a ports y no dejarlos en el adapter?

El argumento es la **variación**:

- **`WingestProviderCifValidator`** valida que el CIF cabe en `varchar(20)`.
- **`WingestProviderPaymentDaysValidator`** valida que los días caben en `diapag1`/`diapag2`.

Si se quedan en el adapter, el **gateway** termina llamando `validator.validate(...)`. Esto reintroduce el SRP violation: 4 responsabilidades en `gateway.sync`. Si se lift a ports, el **use case** llama `cifValidator.validate(...)` y el adapter desaparece del flujo de validación. La diferencia es el SRP: una clase, una razón de cambio.

Además, los ports son **vendor-agnostic** en el contrato: `Optional<ValidationError> validate(Provider)`. Un futuro `SqlpymeProviderCifValidator` implementa el mismo port con un cap distinto (`varchar(30)`) y un mensaje distinto, sin que el use case se entere.

### 4.3 ¿Por qué sellada `TechnicalError` mono-caso (igual que ADR-013)?

`TechnicalError.PersistenceFailure(message)` es la única variante. Sellada con un solo permit es igual al patrón de ADR-013 §2.4. La razón: la persistencia sólo puede fallar técnicamente; no hay rama `Validation` ni `NotFound`. Su propósito es desacoplar el gateway del vocabulario del caso de uso (`ProviderSyncError`), no modelar todas las formas de fallo.

### 4.4 ¿Por qué el controller fuera del aggregate, en `infrastructure/http/controller/`?

Regla de capas (ADR-002 §5 + `clean-architecture` skill §1): `infrastructure → application → domain`. El controller es transporte HTTP — sólo puede vivir en `infrastructure/`. La elección de la sub-carpeta `infrastructure/http/controller/` es espejo de `customer/`. Sin variación.

### 4.5 Reapertura del diferimiento ADR-013 §5.4 (cuenta de duplicación de jerarquías de error)

ADR-013 §5.4 diferió la unificación de las cuatro jerarquías selladas hasta que el segundo caller materializara su propia jerarquía. Este ADR-014 cumple el primer trigger del diferimiento: `provider/` materializa su `SyncProviderUseCaseImpl` y su `SyncErrorMapper` con las mismas 6 líneas de `Validation → ValidationError; Technical → TechnicalError`. **No se unifica todavía.**

El segundo trigger previsto es que aparezca un consumidor cross-cutting (HealthIndicator, retry policy compartida) — sigue pendiente. Mientras ninguno de los dos se cumpla, el ADR-013 §5.4 mantiene las cuatro jerarquías como vocabularios locales.

## 5. Consecuencias

### 5.1 Positivas

- **SRP restaurado a nivel de clase** en `provider/`. `WingestProviderGateway` ahora tiene una sola razón de cambio: el esquema JPA de `proveedo` + 11 tablas relacionadas. Cambiar la regla "el CIF no puede pasar de 20 chars" toca el `WingestProviderCifValidator`, no el adapter.
- **Cobertura del IT específica**. El IT pasa de 17 escenarios (13 orquestación + 4 persistencia) a 4 (sólo persistencia). La orquestación se cubre en `SyncProviderUseCaseImplTest` (18 escenarios: happy path, 2 no-billingAddress, 1 DomainException, 4 cif, 3 payment-days, 3 payment-method-lookup, 3 postal-code-lookup, 1 persistence-failure). Cada escenario es un mock setup + 2-4 assertions; corre en milisegundos sin Spring.
- **Hexagonal correcto**. `ErpProviderGateway.save` recibe `String forpagCode` (clave externa) y `PostalCodeProjection postalProjection` (proyección), no `ProviderSyncError` ni `ProviderDto`. Su contrato es vendor-agnostic en el retorno y específico del dominio del proveedor en los inputs.
- **Cambiar de vendor es una sustitución**. Un futuro `SqlpymeProviderGateway` implementa `ErpProviderGateway.save` con su propia traducción a SQL. Si Sqlpyme's CIF es `varchar(30)`, el `SqlpymeProviderCifValidator` valida 30 — el use case sigue llamando `cifValidator.validate(provider)` sin enterarse.
- **El IT se vuelve atómico**. Los 4 escenarios de persistencia son INSERT/UPDATE/FIND_BY_CODE — verifican el contrato JPA, no la lógica. Si falla uno, sabemos exactamente qué vía del esquema JPA está rota.

### 5.2 Negativas (aceptadas)

1. **El constructor del use case pasa de 1 (gateway) a 5 args** (gateway + 2 validadores + 2 lookups). Wiring más verboso en `ProviderConfiguration`. Misma mitigación que ADR-013 §5.2 #1: la firma `SyncProviderUseCaseImpl(gateway, cifValidator, paymentDaysValidator, locatePaymentMethodUseCase, locatePostalCodeUseCase)` se lee como una checklist de lo que necesita el sync — explícita > implícita.
2. **El `gateway.save` ahora atrapa `DataAccessException` para devolver `TechnicalError.PersistenceFailure`**. Antes, una excepción de DB propagaba hasta el controller como 500. Ahora devuelve 503 vía `ProviderSyncError.TechnicalError`. Mismo trade-off que ADR-013 §5.2 #2.
3. **`TechnicalError` queda como sealed interface scoped a `provider/application/ports/`**. Sin tercer consumidor que justifique promoverla a `shared/`. Consistente con el diferimiento de ADR-013 §5.4 — el trigger #1 (provider materializa su jerarquía) ya se cumplió; el trigger #2 (tercer consumidor) sigue abierto.

### 5.3 Neutrales

- **`ProviderSyncError` es específico de provider**, scoped a `provider/application/usecase/`. El uso case del customer tiene el suyo propio. No hay acoplamiento.
- **`SyncErrorMapper` es vendor-agnostic** (mensajes dicen "ERP Externo", no "Wingest"). Idéntico al patrón del customer.

## 6. Alternativas consideradas

### 6.1 Dejar el gateway como orquestador

**Rechazada**: el SRP violation persiste. Vendor coupling del gateway al use case error type (`ProviderSyncError`) y al DTO (`ProviderDto`) obliga a re-implementar la misma orquestación por vendor. La deuda se paga en cada nuevo adapter. (Idéntica a ADR-013 §6.1.)

### 6.2 Mover la validación al mapper (no al port)

**Rechazada**: ADR-009 §2.2 lo prohíbe explícitamente. El mapper es **traducción**, no validación; el dominio lleva el VAT verbatim (ADR-006) y el adapter es el gatekeeper del cap vendor-specific. (Idéntica a ADR-013 §6.2.)

### 6.3 Usar un solo `Validator` con switch interno sobre `Erp*Gateway`

**Rechazada**: invertiría DIP. El use case pediría "valida esto" y el validator decidiría internamente. (Idéntica a ADR-013 §6.3.)

### 6.4 Eliminar la cascada `customer/`/`shared/` y duplicar los lookups en provider

**Considerada, rechazada**: el lookup de `forpag` y de código postal es cross-ERP (Wingest, futuro Sqlpyme, otros), no específico del proveedor. Duplicar movería los lookups a `provider/`, en contra de ADR-005 (cross-ERP lookup convention) y del precedente que `customer/` ya estableció con `shared/`. Los lookups se quedan en `shared/`.

## 7. Cross-references

- **ADR-001 §2.2** — bridge stateless, single-caller. El UPSERT (ADR-012) sigue funcionando con la nueva firma `save(Provider, forpagCode, postalProjection)` del gateway provider.
- **ADR-002 §5** — Clean Architecture. El movimiento refuerza la regla: `provider/application/` no importa `provider/infrastructure/`; el gateway (`infrastructure/erp/wingest/gateway/`) implementa los ports de `provider/application/ports/`.
- **ADR-005** — cross-ERP lookup convention. Los `LocatePaymentMethodUseCase` y `LocatePostalCodeUseCase` siguen en `shared/`; el `SyncProviderUseCaseImpl` los orquesta pero no los redefine.
- **ADR-008** — naming convention. `WingestProviderCifValidator` y `WingestProviderPaymentDaysValidator` siguen el patrón `<Vendor><Capability>` + `@ConditionalOnProperty(name="erp.adapter", havingValue="wingest")` (selector global unificado por ADR-018). `WingestProviderGateway` también.
- **ADR-009 §2.2** — caps en mapper, checks en adapter. Las validaciones viven en los `Wingest*Validator` (adapter layer), no en los mappers; consistente con la política.
- **ADR-012** — UPSERT + reload-after-save. `WingestProviderGateway.save` mantiene el `findById(code).orElseThrow(IllegalStateException)` post-save.
- **ADR-013** — precedente inmediato. Misma forma, mismo orquestador, mismo test split (IT persistencia + use case orquestación). Diferencias: shape del DTO (3.1–3.3), mensajes vendor en español (3.4–3.5), no se unifica la jerarquía de error (§4.5).
- **AGENTS.md §3** — sealed types for closed hierarchies. `TechnicalError` es sealed con un solo permit hoy; la regla admite más cuando el patrón se replique.

## 8. Comportamiento preservado

Cada escenario de los 17 del IT pre-ADR se preserva así:

| IT escenario (pre-ADR) | Capa destino (post-ADR) |
|---|---|
| `persistence/saveInsertsNewProvider` | IT (persistencia) |
| `persistence/saveUpdatesExistingProvider` | IT (persistencia) |
| `persistence/findByCode*` | IT (persistencia) |
| `error handling/rejectsMoreThanTwoPaymentDays` | `SyncProviderUseCaseImplTest` (paymentDays) |
| `error handling/rejectsUnknownPaymentMethod` | `SyncProviderUseCaseImplTest` (paymentMethod lookup) |
| `error handling/rejectsUnknownPostalCode` | `SyncProviderUseCaseImplTest` (postalCode lookup — vía mock 404) |
| `error handling/rejectsBlankPaymentMethodName` | `SyncProviderUseCaseImplTest` (invalidPaymentMethod via DTO) |
| `error handling/rejectsNullPostalCode` | `SyncProviderUseCaseImplTest` (invalidPostalCode via DTO) |
| `Cif length/rejects21CharEsCif` | `SyncProviderUseCaseImplTest` (CIF) |
| `Cif length/rejects21CharComposedCif` | `SyncProviderUseCaseImplTest` (CIF PT compuesto) |
| `Cif length/accepts20CharEsCif` | `SyncProviderUseCaseImplTest` (CIF happy) |
| `Cif length/errorMessageDoesNotEchoRawVat` | `SyncProviderUseCaseImplTest` (PII guard) |
| `lookup error translation/paymentMethod_lookupTechnical_*` | `SyncProviderUseCaseImplTest` (paymentMethod technical) |
| `lookup error translation/paymentMethod_lookupValidation_*` | `SyncProviderUseCaseImplTest` (paymentMethod validation) |
| `lookup error translation/postalCode_lookupValidation_*` | `SyncProviderUseCaseImplTest` (postalCode validation) |
| `lookup error translation/postalCode_lookupTechnical_*` | `SyncProviderUseCaseImplTest` (postalCode technical) |

Cobertura funcional idéntica; capa de test cambia.

## 9. Wiring y ADR en una pasada (commit 6)

ADR-014 cierra el feature con la fase wiring + tests + ADR:

| Pieza nueva | Rol |
|---|---|
| `ProviderController` | `@RestController` `/api/providers/sync`, gated por `@ConditionalOnBean(ErpProviderGateway.class)`. |
| `ProviderConfiguration` | `@Configuration` gated + `@Bean syncProviderUseCase(...)` que monta los 5 args. |
| `ProviderTestApplication` | Test fixture: scan de `provider.infrastructure.http.controller` + `.config` + `shared.infrastructure.security`, mocks para los 5 puertos. |
| `ProviderControllerSyncTest` | 10 escenarios organizados en 6 `@Nested` (happy, error branches, validation boundary, idempotency, CIF length, sanitised logging). |
| `ProviderControllerSecurityTest` | 3 escenarios (valid token 200, no token 401, bad token 401). |
| `SwaggerSecurityTest` | 7 escenarios para `/v3/api-docs` (anon 401, valid basic 200, wrong basic 401, unknown user 401, valid yaml 200, anon returns Basic challenge, API endpoint does not expose Basic challenge). |
| `ProviderConfigurationGateTest` | 7 escenarios (dormant state x 3 + active state x 4) — el `@ConditionalOnBean` no expone el bean si no hay gateway; sí lo expone + registra `ProviderConfiguration` si lo hay. |
| `app/src/main/resources/application.yml` | Clave de activación de `@ConditionalOnProperty` en el gateway y los validadores. Nació como `erp.provider.adapter: wingest` y ADR-018 la unificó en `erp.adapter: wingest`. |

El controller NO queda dentro de `provider/domain/` ni de `provider/application/` — el controller pertenece a `infrastructure/http/controller/` (regla de capas ADR-002 §5). El test fixture mantiene la convención de `customer/.../CustomerTestApplication`.

---

*Fin de ADR-014. Estado: ACCEPTED.*
