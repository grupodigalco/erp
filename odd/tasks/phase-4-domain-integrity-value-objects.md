---
id: phase-4-domain-integrity-value-objects
module: transversal
title: "Fase 4 — integridad de dominio: VOs construidos con cadenas vacías y códigos de país sin validar"
status: in-progress
updated: 2026-10-23
rf: RF-4, RF-5
---

# Feature: phase-4-domain-integrity-value-objects

## Objective

Cerrar las incidencias 3, 44 y 45 de la auditoría: la infraestructura (mappers
Wingest) construye Value Objects del dominio con el constructor canónico y
cadenas vacías (`new CustomerTypeName("")`, `new AgentName("")`,
`new TradeName("")`, `new PaymentMethodName("")`), esquivando las invariantes
que las factorías `create(...)`/`of(...)` defienden. Y la construcción del
código de país se salta la normalización (trim + mayúsculas) y la validación de
formato ISO alpha-2 (`[A-Z]{2}`).

## Problem

| # | Incidencia | Síntoma | Ficheros |
|---|---|---|---|
| 45 | VOs con cadenas vacías | VOs en estado inválido (`value() == ""`), prohibidos por sus propias factorías | `customer/.../CommercialMapper`, `customer/.../PaymentMethodMapper`, `provider/.../ProviderCommercialMapper`, `provider/.../ProviderIdentificationMapper`, `provider/.../ProviderPaymentMethodMapper` |
| 44 | `Country` / `CountryCode` sin validar | `new Country(...)` + `new CountryCode(...)` crudos: sin trim, sin mayúsculas, sin validación ISO | `customer/.../CountryColumnResolver`, `provider/.../ProviderIdentificationMapper`, `provider/.../ProviderAddressMapper` |
| 3 | Longitud del código de país cableada | `cif.substring(0, 2)` con el `2` literal en la infraestructura | `shared/.../CountryCodeResolver` |

La lectura del read path (`Entity → Domain`) construye un agregado con el
constructor canónico de bypass (ADR-007 §3.6 / §6): tolerar filas históricas es
correcto, pero el bypass **no** autoriza a fabricar VOs con datos que sus
propias factorías declaran inválidos. La ausencia se representa con `null`, no
con `""`.

## Scope

### In scope

- `shared/.../domain/valueobjects/geography/CountryCode.java` — `LENGTH` pasa a
  `public` (la longitud alpha-2 la fija el dominio, no la infraestructura).
- `shared/.../infrastructure/erp/mapping/MappingUtils.java` — nuevo
  `nullIfBlank(String)`: helper transversal de "ausencia" (ADR-021).
- `shared/.../infrastructure/erp/wingest/identification/CountryCodeResolver.java`
  — prefijo alpha-2 del CIF sin literal `2` + construcción validada.
- `shared/.../infrastructure/erp/projection/CountryProjectionResolver.java` —
  nueva, canónica: `PostalCodeProjection → Country` con código validado.
- `customer/.../mapper/identification/CountryColumnResolver.java` — delega en
  `CountryProjectionResolver`.
- `customer/.../mapper/commercial/CommercialMapper.java` — `customerType`,
  `agent` y `shippingService` sin VOs vacíos.
- `customer/.../mapper/payment/PaymentMethodMapper.java` — `paymentMethod` sin VO vacío.
- `customer/.../domain/entities/Customer.java` — `toString()` null-safe.
- `provider/.../mapper/identification/ProviderIdentificationMapper.java` —
  `tradeName` sin VO vacío + país validado.
- `provider/.../mapper/commercial/ProviderCommercialMapper.java` — `agent` y
  `shippingService` sin VOs vacíos.
- `provider/.../mapper/payment/ProviderPaymentMethodMapper.java` — `paymentMethod` sin VO vacío.
- `provider/.../mapper/address/ProviderAddressMapper.java` — país validado.
- `provider/.../application/dto/ProviderIdentificationDto.java` — `tradeName`
  null-safe en `from(...)`.
- `provider/.../domain/entities/Provider.java` — `toString()` null-safe.
- Tests de los paquetes afectados (`customer/`, `provider/`, `shared/`).

### Out of scope (explícito)

- **No** se tocan columnas ni contratos de persistencia con Wingest: la
  escritura (`toEntity`) queda intacta.
- **No** se altera el dominio compartido (`CustomerTypeName`, `AgentName`,
  `TradeName`, `PaymentMethodName`, `Country`, `CountryCode`): sus invariantes
  ya son correctas; el defecto estaba en quién las invoca.
- **No** se unifican `IdentificationMapper` (customer), `CustomerAddressMapper`
  ni `ProviderAddressMapper` en su construcción de `City` / `PostalCode` /
  `TradeName` con `MappingUtils.nz(...)`: son la misma familia de defecto pero
  quedan fuera de las incidencias 3/44/45 enumeradas por el owner (deuda
  observada, ver "Next step").
- **No** se ejecutan Maven ni suites de test en esta sesión: valida el owner.

## Constraints

- JAVA_HOME: `/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home` (Java 25 LTS).
- Sin Lombok; sin `@Autowired` por campo; sin imports de `org.springframework.*`
  o `jakarta.persistence.*` en `domain/`.
- Los imports de `shared/` van en el bloque `com.digalco.erp.shared.*`.
- Sin Javadoc; sólo comentarios `//` que expliquen un *porqué* no evidente.
- Nada de Maven ni de ejecución de tests en esta sesión.

## Tasks

| ID | Task | Route | Status |
|---|---|---|---|
| T1 | `shared`: `CountryCode.LENGTH` público, `MappingUtils.nullIfBlank`, `CountryCodeResolver` validado, `CountryProjectionResolver` nuevo | delegated (writer) | ✅ |
| T2 | `customer`: `CountryColumnResolver`, `CommercialMapper`, `PaymentMethodMapper`, `Customer.toString` | delegated (writer) | ✅ |
| T3 | `provider`: `ProviderIdentificationMapper`, `ProviderCommercialMapper`, `ProviderPaymentMethodMapper`, `ProviderAddressMapper`, `ProviderIdentificationDto`, `Provider.toString` | delegated (writer) | ✅ |
| T4 | Tests: adaptar los que fijan los placeholders `""` + cobertura del comportamiento nuevo | delegated (writer) | ✅ |
| T5 | Verificación por el owner (`./mvnw -pl shared,customer,provider verify`) | owner | ⏳ |

## Design decisions

1. **Ausencia = `null`, no `""`.** Los VOs con factoría que devuelve `null`
   para entrada `null` (`CustomerTypeName`, `AgentName`, `PaymentMethodName`,
   `ShippingServiceName`) se construyen con `create(null)`; los que rechazan
   `null` (`TradeName`) se dejan en `null` directamente, porque el read path de
   provider no tiene columna de nombre comercial. El DTO de Datom ya proyecta
   `null` en esos campos (`CustomerCommercialDto`, `CustomerPaymentMethodDto`,
   `ProviderCommercialDto`, `ProviderPaymentMethodDto`): el hueco era el mapper.
2. **El nombre del país es opcional; el código no.** `Country.create(code, name)`
   exige nombre no vacío, así que la proyección sin nombre usa el bypass
   `new Country(code, null)` (ADR-007 §1: la vía de bypass existe para la
   ausencia). Con nombre presente se usa la factoría validada.
3. **Un único resolvedor canónico de `PostalCodeProjection → Country`.** La
   construcción estaba triplicada (customer `CountryColumnResolver`, provider
   `ProviderIdentificationMapper`, provider `ProviderAddressMapper`) y las tres
   copias construían el código de país sin validar. `CountryProjectionResolver`
   (en `shared/`, ADR-021) la unifica y la valida.
4. **La longitud alpha-2 la fija el dominio.** `CountryCode.LENGTH` pasa a
   `public` y la infraestructura deja de cablear el `2`.
5. **CIF sin prefijo alpha-2 legible → `ES`.** `CountryCodeResolver` sólo
   extrae el prefijo si son dos letras ASCII; si no, devuelve el valor por
   defecto del resolver (`ES`). Antes se fabricaba un `CountryCode` inválido
   (p. ej. `"12"` a partir de un CIF que empieza por dígitos) que además
   provocaba un recorte de prefijo sin sentido en el CIF.
6. **`toString()` null-safe.** `Customer.toString()` y `Provider.toString()`
   desreferenciaban `paymentMethod.paymentMethod().value()` y
   `identification.tradeName().value()`: con la ausencia ahora expresada como
   `null` desincronizarían con NPE. Se generaliza la guarda `x == null ? null : x.value()`.

## Acceptance criteria

| # | Criterio | Evidencia |
|---|---|---|
| 1 | Ningún mapper construye un VO con `""` | `grep -rn 'new \(CustomerTypeName\|AgentName\|TradeName\|PaymentMethodName\|ShippingServiceName\)(' customer/src provider/src` → 0 coincidencias |
| 2 | Ningún `new CountryCode(` en infraestructura | `grep -rn 'new CountryCode(' */src/main` → 0 coincidencias |
| 3 | El prefijo del CIF no cablea el `2` | `CountryCodeResolver` usa `CountryCode.LENGTH` |
| 4 | El código de país sale normalizado y validado | `CountryCode.create(...)` en `CountryCodeResolver` y `CountryProjectionResolver` |
| 5 | El DTO de Datom no rompe con la ausencia | `ProviderIdentificationDto.from` null-safe; los DTOs comerciales/pago ya lo eran |
| 6 | Tests actualizados que fijaban los placeholders `""` | `customer`/`provider` mapper tests |
| 7 | Sin cambios en la escritura ni en las columnas | `toEntity` sin diff; sin cambios de `@Column` |

## Checks

- [x] `grep` de construcciones con `""` de VOs en `customer/src/main` y `provider/src/main` → 0 coincidencias.
- [x] `grep` de `new CountryCode(` en `*/src/main` → 0 coincidencias fuera de la propia factoría del VO.
- [x] `grep` de `substring(0, 2)` en `*/src/main` → 0 coincidencias de código de país (queda el enmascarado de VAT de `LogSanitizer`, que es otra cosa).
- [x] Imports sin uso en los 14 ficheros de producción tocados → 0.
- [x] Revisión del diff: ningún cambio en entidades JPA ni en columnas; `toEntity` intacto.
- [x] Compilación de los source sets de `shared`, `customer` y `provider` (main y test) con `javac` + classpath de `~/.m2` — sin Maven.
- [ ] `./mvnw -pl shared,customer,provider verify` (owner) — **pendiente**: las aserciones nuevas no se han ejecutado.

## Progress

- 2026-10-23: documento creado en la rama `fix/phase-4-domain-integrity-value-objects` antes de la primera escritura.
- 2026-10-23: T1–T4 implementadas (21 ficheros modificados + 2 nuevos). Sin commits: el owner autoriza el commit.
- 2026-10-23: los comentarios de los ficheros de producción se normalizaron a inglés, que es la convención de `*/src/main` en los tres módulos (los tests sí mezclan español e inglés).

## Next step

- T5 (validación del owner) y, si el owner lo autoriza, commit por unidad de trabajo
  (Conventional Commits, sin atribución de IA).
- Deuda observada fuera de alcance: `customer/.../IdentificationMapper` y los
  mappers de dirección (`CustomerAddressMapper`, `ProviderAddressMapper`)
  construyen `TradeName` / `City` / `PostalCode` con `MappingUtils.nz(...)`,
  que produce el mismo tipo de VO inválido cuando la columna viene vacía.

## Relevant files

- `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/geography/CountryCode.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/mapping/MappingUtils.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/identification/CountryCodeResolver.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/projection/CountryProjectionResolver.java` (nuevo)
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/identification/CountryColumnResolver.java`
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/commercial/CommercialMapper.java`
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/payment/PaymentMethodMapper.java`
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/identification/ProviderIdentificationMapper.java`
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/commercial/ProviderCommercialMapper.java`
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/payment/ProviderPaymentMethodMapper.java`
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/address/ProviderAddressMapper.java`
- `provider/src/main/java/com/digalco/erp/provider/application/dto/ProviderIdentificationDto.java`
