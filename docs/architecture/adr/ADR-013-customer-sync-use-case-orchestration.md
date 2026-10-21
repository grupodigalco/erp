# ADR-013: Customer Sync Orchestration Lives in the Use Case

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-10-06 |
| **Promoción** | Aceptado el 2026-10-06 con la limpieza de `WingestCustomerGateway`. Originado en el audit que detectó 4 responsabilidades en `gateway.save` y la observación de que el gateway estaba acoplando concerns del use case (validación + lookup + error mapping) con concerns de persistencia. Skills `clean-architecture` (ports vs adapters) y `tdd-strict` (RED-GREEN-REFACTOR) guían la implementación. |
| **Alcance** | `customer/` — el sync de cliente con el ERP Externo (RF-1, RF-3). El patrón es transversal: cualquier adapter que crezca del mismo modo (próximo `SqlpymeCustomerGateway`, `ProviderEntity` mapper, etc.) hereda este shape sin discusión. |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.2 (stateless bridge, single-caller); [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-008](./ADR-008-erp-gateway-naming-convention.md) (vendor en el adapter); [ADR-009](./ADR-009-politica-truncado-campos-sync-erp.md) §2.2 (validación en adapter, no en mapper); [ADR-012](./ADR-012-jpa-upsert-natural-pk.md) (UPSERT + reload en el gateway). |
| **Actualizado** | §5.3 + §5.4 (2026-10-06) — Audit pass 4, hallazgo #9: re-evaluación de la duplicación estructural de las 4 jerarquías selladas de error. Decisión: diferir la unificación hasta la materialización del segundo consumidor (`provider/`). Sin cambios destructivos en las APIs públicas de los casos de uso. Tracking: `odd/tasks/audit-finding-9-error-hierarchy-defer.md`. |

---

## 1. Contexto

Antes de este ADR, `WingestCustomerGateway.save(Customer)` mezclaba **cuatro responsabilidades** en un único método de 75 líneas:

1. **Validación round-trip** — cap del CIF (varchar(20) en Wingest) + cap de días de pago (DIAPAG ≤ 2).
2. **Lookup cross-module** — `LocatePaymentMethodUseCase` para resolver el `forpag`, `LocatePostalCodeUseCase` para resolver la proyección de la dirección.
3. **Mapeo de errores** — `PaymentMethodError` / `PostalCodeError` (sealed types de `shared/`) traducidos a `ErrorSincronizacion` (sealed type de `customer/application/usecase/`) vía `SyncErrorMapper`.
4. **Persistencia** — map a `CustomerEntity`, `jpaRepository.save`, reload por `@Id`, map de vuelta a domain, proyección a DTO.

El método `save` del gateway arrastraba además cuatro dependencias de constructor (`LocatePaymentMethodUseCase`, `LocatePostalCodeUseCase`, `ErpPostalCodeGateway`, `WingestCustomerJpaRepository`) y la mitad de los imports de `customer/application/`. Esto violaba SRP a nivel de clase y al mismo tiempo forzaba al adapter a conocer el vocabulario del use case (`ErrorSincronizacion`, `CustomerDto`).

### 1.1 Síntomas

- **Tests del gateway cubrían orquestación**, no persistencia. Los 17 escenarios del IT se dividían 4 persistencia / 13 orquestación (validación + lookup + traducción). La cobertura del *puente* quedaba diluida.
- **Cambiar Wingest por Sqlpyme** significaba re-implementar la misma orquestación en `SqlpymeCustomerGateway.save`, con un cap de CIF probablemente distinto y un lookup quizás distinto.
- **El dominio de errores del use case vivía en el adapter**. `ErrorSincronizacion.ValidationError` se construía en `WingestCustomerGateway.java:109` y `WingestCustomerGateway.java:124`, fuera del paquete `application/usecase/`. Un cambio en la jerarquía `ErrorSincronizacion` obligaba a tocar el adapter.

### 1.2 Línea de base (commit `d7e2691`)

| Métrica | Antes |
|---|---|
| Líneas `WingestCustomerGateway.java` | 174 |
| Líneas `WingestCustomerGateway.save()` | 35 |
| Responsabilidades de `gateway.save` | 4 |
| Dependencias del constructor del gateway | 4 |
| Tests IT escenarios de orquestación | 13 |
| Tests IT escenarios de persistencia | 4 |

## 2. Decisión

Se adopta la regla **"el gateway es un thin persistence adapter; la orquestación de negocio vive en el use case"**, codificada así:

1. **El gateway sólo persiste**. Su `save` recibe las proyecciones que el use case ya resolvió (`forpagCode`, `PostalCodeProjection`), mapea a `CustomerEntity`, llama a `jpaRepository.save`, recarga por `@Id`, y devuelve el `Customer` (dominio) resultante. Nada más.
2. **El use case es el orquestador**. El `SyncCustomerUseCaseImpl.execute(dto)` hace, en orden: DTO → dominio, validaciones vendor-specific (CIF + payment-days), lookup de `forpagCode`, lookup condicional de `PostalCodeProjection`, persist vía gateway, dominio → DTO.
3. **Vendor-specific preflight via ports**. Las validaciones que conocen la columna (`varchar(20)`, `DIAPAG ≤ 2`) viven detrás de los ports `CifValidatorPort` y `PaymentDaysValidatorPort`. Cada vendor implementa su variante (`WingestCifValidator`, futura `SqlpymeCifValidator`).
4. **El gateway no conoce `ErrorSincronizacion`**. Su contrato devuelve `Result<Customer, TechnicalError>`. La traducción a `ErrorSincronizacion.TechnicalError` la hace el use case. Esto elimina el acoplamiento gateway ↔ use case error type.
5. **`@Transactional` se queda en el gateway.save**. Los lookups son read-only y auto-transaccionales en sus propios use cases (ADR-005 §"Why ports do NOT wrap reference-data reads in `Result<T, E>`"). Sólo la escritura necesita el JPA flush point.
6. **La postal-code lookup se llama siempre que `billingAddress != null`** (decisión Q4). YAGNI para una futura excepción; el cascade actual colapsa naturalmente si el adapter devuelve `Optional.empty()`.

### 2.1 Puertos añadidos

| Puerto | Paquete | Implementaciones |
|---|---|---|
| `CifValidatorPort` | `customer/application/ports/` | `WingestCifValidator` (`@ConditionalOnProperty(name="erp.adapter", havingValue="wingest")`) |
| `PaymentDaysValidatorPort` | `customer/application/ports/` | `WingestPaymentDaysValidator` (idem) |
| `TechnicalError` (sealed) | `customer/application/ports/` | `TechnicalError.PersistenceFailure(message)` |
| `ErpCustomerGateway.save` (firma nueva) | `customer/application/ports/` | `WingestCustomerGateway.save(Customer, String forpagCode, PostalCodeProjection postalProjection) → Result<Customer, TechnicalError>` |

### 2.2 Responsabilidades movidas

| Antes (gateway) | Después (use case) |
|---|---|
| Validación CIF > 20 chars | `cifValidator.validate(customer)` |
| Validación paymentDays > 2 | `paymentDaysValidator.validate(customer)` |
| `LocatePaymentMethodUseCase.locate(...)` | `resolvePaymentMethod(customer)` (helper privado) |
| `LocatePostalCodeUseCase.locate(...)` | `resolvePostalCode(customer)` (helper privado, condicional) |
| Mapeo `PaymentMethodError → ErrorSincronizacion` | `SyncErrorMapper.fromPaymentMethodError(...)` |
| Mapeo `PostalCodeError → ErrorSincronizacion` | `SyncErrorMapper.fromPostalCodeError(...)` |
| Wrap JPA exceptions a `Result.Error` | El gateway devuelve `Result.Error(PersistenceFailure)`; el use case lo envuelve en `ErrorSincronizacion.TechnicalError` |

### 2.3 Forma del nuevo write path

```
execute(dto):
  CustomerDtoMapper.toDomain(dto)                          # domain
  cifValidator.validate(customer)                            # port: vendor preflight
  paymentDaysValidator.validate(customer)                  # port: vendor preflight
  LocatePaymentMethodUseCase.locate(name)                 # shared port + use case
  (if billingAddress != null)
    LocatePostalCodeUseCase.locate(country, postalCode)   # shared port + use case
  gateway.save(customer, forpagCode, postalProjection)     # persistence adapter
  CustomerDtoMapper.toDto(saved)                          # domain → DTO
```

El write path es lineal y leíble de arriba abajo: cada línea es una responsabilidad y cada dependencia es un puerto. El único adapter que toca SQL/JPA es el `gateway.save`.

## 5. Consecuencias

### 5.1 Positivas

- **SRP restaurado a nivel de clase**. `WingestCustomerGateway` ahora tiene una sola razón de cambio: el esquema JPA de `customer`. Cambiar la regla "el CIF no puede pasar de 20 chars" toca el `WingestCifValidator`, no el adapter.
- **Cobertura del IT específica**. El IT pasa de 17 escenarios (13 orquestación + 4 persistencia) a 4 (sólo persistencia). La orquestación se cubre en `SyncCustomerUseCaseImplTest` (18 escenarios: happy path, invalid name, 4 cif, 3 payment-days, 3 payment-method-lookup, 3 postal-code, 1 no-billingAddress-skips-postal, 1 persistence-failure, 1 invalidName). Cada escenario es un mock setup + 2-4 assertions; corre en milisegundos sin Spring.
- **Hexagonal correcto**. `ErpCustomerGateway.save` recibe `String forpagCode` (clave externa) y `PostalCodeProjection postalProjection` (proyección de datos de referencia), no `ErrorSincronizacion` ni `CustomerDto`. Su contrato es vendor-agnostic en el retorno y específico del dominio del cliente en los inputs.
- **Cambiar de vendor es una sustitución**. Un futuro `SqlpymeCustomerGateway` implementa `ErpCustomerGateway.save` con su propia traducción a SQL; la orquestación del use case es la misma. Si Sqlpyme's CIF es `varchar(30)`, el `SqlpymeCifValidator` valida 30 — el use case sigue llamando `cifValidator.validate(customer)` sin enterarse.
- **El IT se vuelve atómico**. Los 4 escenarios de persistencia son INSERT/UPDATE/FIND_BY_CODE/EMPTY — verifican el contrato JPA, no la lógica. Si falla uno, sabemos exactamente qué vía del esquema JPA está rota.

### 5.2 Negativas (aceptadas)

1. **El constructor del use case pasa de 1 a 5 args**. Wiring más verboso en `CustomerConfiguration`. Mitigación: la firma `SyncCustomerUseCaseImpl(gateway, cifValidator, paymentDaysValidator, locatePaymentMethodUseCase, locatePostalCodeUseCase)` se lee como una checklist de lo que necesita el sync — explícita > implícita.
2. **El `gateway.save` ahora atrapa `DataAccessException` para devolver `TechnicalError.PersistenceFailure`**. Antes, una excepción de DB propagaba hasta el controller como 500. Ahora devuelve 503 vía `ErrorSincronizacion.TechnicalError`. Trade-off aceptado: el caller HTTP sabe distinguir "Wingest está caído" (503) de "Datom envió basura" (422). Si una `DataAccessException` escapa (driver bug), sigue siendo un 500 visible.
3. **`WingestCustomerGateway` queda con 2 args en el constructor**, no 1 como sugería el ODD inicial. La razón: `findByCode` necesita `ErpPostalCodeGateway` para resolver la postal projection en read path (vía `PostalCodeProjectionResolver`). Quitar esa dependencia requiere refactorizar el read path, fuera de este ADR. El slimming es de 174 → 71 líneas (−60%), que cumple el objetivo arquitectónico.

### 5.3 Neutrales

- **`TechnicalError` queda como sealed interface scoped a `customer/application/ports/`**. Si el patrón se replica (próximo `ProviderEntity` save), se promociona a `shared/`. Mientras sea un solo caller, vive localmente.
- **`SyncErrorMapper` ya era vendor-agnostic** (mensajes dicen "ERP Externo", no "Wingest"). Tasks 1-3 lo dejaron en `customer/application/mapper/`, posición final.

### 5.4 Audit pass 4 — hallazgo #9: re-evaluación de la jerarquía de errores (2026-10-06)

**Hallazgo:** "Duplicación estructural de tipos de error entre `shared` y `customer`". Las cuatro jerarquías selladas vigentes declaran variantes con forma idéntica `NotFound` + `Validation(String)` + `Technical(String)`:

| Jerarquía | Capa | Permits del paquete |
|-----------|------|---------------------|
| `shared/.../usecase/PostalCodeError` | lookup use case | `NotFound()`, `Validation(String)`, `Technical(String)` |
| `shared/.../usecase/PaymentMethodError` | lookup use case | **`NotFound(String name)`**, `Validation(String)`, `Technical(String)` |
| `customer/.../usecase/ErrorSincronizacion` | sync use case | `NotFound()`, `ValidationError(String)`, `TechnicalError(String)` |
| `customer/.../ports/TechnicalError` | persistence port | (sólo) `PersistenceFailure(String message)` |

**Análisis estructural (por qué NO son estructuralmente idénticas):**

1. **`PaymentMethodError.NotFound(String name)` lleva payload** que `SyncErrorMapper.fromPaymentMethodError` consume para construir `"ERP Externo no tiene forma de pago '" + name + "'"`. La información de observabilidad depende del payload.
2. **`PostalCodeError.NotFound()` es parameterless** porque el contexto que construye el mensaje (`country.code()`) vive en el caller, no en el error.
3. **`ErrorSincronizacion.NotFound()` es una rama defensiva** que la orquestación del sync nunca produce (el mapper traduce `*Error.NotFound` → `ErrorSincronizacion.ValidationError`, no a `NotFound`); sólo la consume el switch HTTP → 404 del controller.
4. **`TechnicalError.PersistenceFailure` es mono-caso**: la persistencia sólo puede fallar técnicamente; no hay rama `Validation` ni `NotFound`. Su propósito (ADR-013 §2.4) es desacoplar el gateway del vocabulario de error del caso de uso.

**Por qué diferir la unificación ahora:**

- **Sin consumidor polimórfico.** Ningún componente necesita tratar la unión de las cuatro jerarquías: el controller sólo despacha sobre `ErrorSincronizacion`, el use case sólo sobre `PaymentMethodError`/`PostalCodeError`, el gateway sólo sobre `TechnicalError`. Un padre compartido `IntegrationError` o `ModuleError<NF>` no tiene quien lo desambigue — es peso muerto.
- **Rompe la exhaustividad sellada.** Una unificación con `IntegrationError permits PostalCodeError, PaymentMethodError, ErrorSincronizacion, TechnicalError` forzaría a cada `switch` del proyecto a manejar 4 sub-hierarquías para mantener la garantía del compilador. Una unificación con `ModuleError<NF>` propagaría el parámetro `NF` por cada `Result<T, E>` y rompería los switches ya compilados (`CustomerController.toHttpResponse`, `SyncCustomerUseCaseImpl.resolve*`, `SyncErrorMapper`).
- **Pérdida de información en `PaymentMethodError.NotFound`.** Aplanar a `NotFound()` perdería el nombre de la forma de pago del mensaje de error (regresión de observabilidad + violación de AGENTS.md §10 DRY: el mensaje se reconstruye en el mapper a partir del payload). Alternativas (`Optional<String>` asimétrico, `Void` con `null`, `Record<>` con `Object`) son todas peores que el estado actual.
- **El DRY win real es local y pequeño.** El cuerpo compartido `Validation → ValidationError(message); Technical → TechnicalError(message)` aparece 6 líneas en `SyncErrorMapper` (3 × 2 métodos). El análisis de `odd/tasks/wingest-customer-gateway-save-refactor.md §R4` ya evaluó esto y lo aceptó como "natural unit of DRY at this granularity".
- **Trigger explícito del diferimiento (ADR-013 §5.3).** El segundo caller previsto es la materialización de `provider/`: cuando `SyncProviderUseCaseImpl` (RF-5) necesite su propia jerarquía de error de orquestación **o** cuando sus lookups (`LocateProviderPostalCodeUseCase` / `LocateProviderPaymentMethodUseCase`) necesiten tipos de error específicos del dominio del proveedor, ese es el momento natural para diseñar la promoción a `shared/`. Mientras tanto, mover prematuramente a `shared/` acoplaría las cuatro jerarquías sin un consumidor que justifique el cambio.

**Decisión:** diferir la unificación. Mantener las cuatro jerarquías selladas en sus paquetes actuales. Sin cambios en código Java en este pase. El hallazgo queda registrado formalmente en `odd/tasks/audit-finding-9-error-hierarchy-defer.md` con el trigger, las condiciones de re-evaluación, y el plan de promoción.

**Acciones derivadas (no destructivas):**

- [x] Ningún cambio en `shared/.../usecase/PostalCodeError.java` — la jerarquía queda tal cual.
- [x] Ningún cambio en `shared/.../usecase/PaymentMethodError.java` — `NotFound(String name)` preserva payload.
- [x] Ningún cambio en `customer/.../usecase/ErrorSincronizacion.java` — API pública del caso de uso intacta.
- [x] Ningún cambio en `customer/.../ports/TechnicalError.java` — sigue scoped a su único caller.
- [ ] **Follow-up separado (no en este ADR)**: la rama `ErrorSincronizacion.NotFound()` es dead branch en producción (sólo la consume el switch HTTP defensivo del controller). Su eventual remoción requiere decisión de producto (¿el endpoint `/sync` debe poder devolver 404 directo, o todos los "no encontrado" se traducen a 422 vía `ValidationError`?). Registrar como `odd/tasks/error-sincronizacion-notfound-dead-branch.md` cuando se aborde.

**Reapertura:** este ADR se reabre cuando se cumpla **cualquiera** de los disparadores siguientes:

1. `provider/` (RF-5) materializa su `SyncProviderUseCaseImpl` y se observa que su `SyncErrorMapper` replica las mismas 6 líneas de `Validation → ValidationError; Technical → TechnicalError` con un tercer argumento contextual (`providerNumber`, `providerPostalCode`, etc.).
2. Un tercer caso de uso (`catalog/`, `sales/`, `purchasing/`) necesita su propia jerarquía de error de orquestación con la misma forma.
3. Aparece un consumidor cross-cutting que necesita tratar la unión (e.g. un `HealthIndicator` que reporta fallos de lookup + persistencia con un solo mapa HTTP).

Mientras ninguno de los tres se cumpla, las cuatro jerarquías selladas permanecen como vocabularios locales de su caso de uso respectivo.

## 6. Alternativas consideradas

### 6.1 Dejar el gateway como orquestador

**Rechazada**: el SRP violation persiste. Vendor coupling del gateway al use case error type (`ErrorSincronizacion`) y al DTO (`CustomerDto`) obliga a re-implementar la misma orquestación por vendor. La deuda se paga en cada nuevo adapter.

### 6.2 Mover la validación al mapper (no al port)

**Rechazada**: ADR-009 §2.2 lo prohíbe explícitamente. El mapper es **traducción**, no validación; el dominio lleva el VAT verbatim (ADR-006) y el adapter es el gatekeeper del cap vendor-specific. Mover la validación al mapper invertiría la dirección del acoplamiento: el mapper sabría del cap, el adapter no.

### 6.3 Usar un solo `Validator` con switch interno sobre `Erp*Gateway`

**Rechazada**: invertiría DIP. El use case pediría "valida esto" y el validator decidiría internamente. Pierde testabilidad (mockear el validator es más claro que mockear el switch), y los tests del IT pasan de 17 a 1 (un test de switch).

### 6.4 Dejar `findByCode` con `ErpPostalCodeGateway` o eliminarlo del constructor

**Considerada, trade-off**: el read path necesita resolver la postal projection para `findByCode`. Sin `ErpPostalCodeGateway`, el read path devolvería `Customer` con `null` en el campo de provincia/ciudad derivada de la projection. Aceptable: `findByCode` ya no es el happy path principal del sync (el flujo es write). Pero el refactor del read path queda fuera de scope — este ADR sólo slimpea el write path.

## 7. Cross-references

- **ADR-001 §2.2** — bridge stateless, single-caller. El UPSERT (ADR-012) sigue funcionando con la nueva firma: `save(Customer, forpagCode, postalProjection)` mapea a `CustomerEntity` y persiste; el reload sigue ahí.
- **ADR-002 §5** — Clean Architecture. El movimiento refuerza la regla: `application/` no importa `infrastructure/`; el gateway (`infrastructure/`) implementa los ports de `application/ports/`.
- **ADR-005** — cross-module lookup convention. Los `LocatePaymentMethodUseCase` y `LocatePostalCodeUseCase` siguen en `shared/`; el `SyncCustomerUseCaseImpl` los orquesta pero no los redefine.
- **ADR-008** — naming convention. `WingestCifValidator` y `WingestPaymentDaysValidator` siguen el patrón `<Vendor><Capability>` + `@ConditionalOnProperty(name="erp.adapter", havingValue="wingest")` (selector global unificado por ADR-018).
- **ADR-009 §2.2** — caps en mapper, checks en adapter. Las validaciones viven en los `Wingest*Validator` (adapter layer), no en los mappers; consistente con la política.
- **ADR-012** — UPSERT + reload-after-save. `WingestCustomerGateway.save` mantiene el `findById(code).orElseThrow(IllegalStateException)` post-save.
- **AGENTS.md §3** — sealed types for closed hierarchies. `TechnicalError` es sealed con un solo permit hoy; la regla admite más cuando el patrón se replique.

## 8. Comportamiento preservado

Cada escenario de los 17 del IT `d7e2691` se preserva así:

| IT escenario (pre-ADR) | Capa destino (post-ADR) |
|---|---|
| `persistence/saveInsertsNewCustomer` | IT (persistencia) |
| `persistence/saveUpdatesExistingCustomer` | IT (persistencia) |
| `persistence/findByCode*` | IT (persistencia) |
| `error handling/rejectsMoreThanTwoPaymentDays` | `SyncCustomerUseCaseImplTest` (paymentDays) |
| `error handling/rejectsUnknownPaymentMethod` | `SyncCustomerUseCaseImplTest` (paymentMethod lookup) |
| `error handling/rejectsUnknownPostalCode` | `SyncCustomerUseCaseImplTest` (postalCode lookup — vía mock 404) |
| `error handling/rejectsBlankPaymentMethodName` | `SyncCustomerUseCaseImplTest` (invalidPaymentMethod via DTO) |
| `error handling/rejectsNullPostalCode` | `SyncCustomerUseCaseImplTest` (invalidPostalCode via DTO) |
| `Cif length/rejects21CharEsCif` | `SyncCustomerUseCaseImplTest` (CIF) |
| `Cif length/rejects21CharComposedCif` | `SyncCustomerUseCaseImplTest` (CIF PT compuesto) |
| `Cif length/accepts20CharEsCif` | `SyncCustomerUseCaseImplTest` (CIF happy) |
| `Cif length/errorMessageDoesNotEchoRawVat` | `SyncCustomerUseCaseImplTest` (PII guard) |
| `lookup error translation/paymentMethod_lookupTechnical_*` | `SyncCustomerUseCaseImplTest` (paymentMethod technical) |
| `lookup error translation/paymentMethod_lookupValidation_*` | `SyncCustomerUseCaseImplTest` (paymentMethod validation) |
| `lookup error translation/postalCode_lookupValidation_*` | `SyncCustomerUseCaseImplTest` (postalCode validation) |
| `lookup error translation/postalCode_lookupTechnical_*` | `SyncCustomerUseCaseImplTest` (postalCode technical) |

Cobertura funcional idéntica; capa de test cambia.

---

*Fin de ADR-013. Estado: ACCEPTED.*