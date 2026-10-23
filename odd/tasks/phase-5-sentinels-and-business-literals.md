---
id: phase-5-sentinels-and-business-literals
module: transversal
title: "Fase 5 — centinelas del ERP, códigos de agente y literales de negocio"
status: in-progress
updated: 2026-10-23
rf: RF-4, RF-5
---

# Feature: phase-5-sentinels-and-business-literals

## Objective

Cerrar la segunda mitad de la auditoría técnica: (a) la deuda de Fase 4 —
`MappingUtils.nz(...)` fabrica Value Objects con cadenas vacías en el read path
(`TradeName`, `City`, `PostalCode`, `StreetName`, `Province`, `LegalName`); (b) la
contradicción de defaults del código de agente (`CODREP`); (c) los centinelas
mágicos de la entidad JPA (`MANDATOFECFIR = 1900-01-01`, `TARCLI = 6`,
`SERFAC = 1`); y (d) los literales de negocio sueltos (etiquetas de porte
`TIPPOR`, fallbacks de lectura `BillingType.MONTHLY` / `TransportType.PAID`).

## Problem

| # | Incidencia | Síntoma | Ficheros |
|---|---|---|---|
| 38 | Defaults de agente contradictorios | `CustomerEntityCommercial.codrep = 0` vs `AgentColumnTranslator.DEFAULT_CODREP = 4`; mapeos `"digalco" → 102` literales dentro del `switch` | `customer/.../CustomerEntityCommercial`, `customer/.../AgentColumnTranslator` |
| 41 | Centinelas mágicos en la entidad | `LocalDateTime.of(1900, 1, 1, 0, 0)`, `tarcli = 6`, `serfac = 1` escritos a pelo en el constructor | `customer/.../CustomerEntityOthersFields` |
| 47 | Etiquetas de porte cableadas | Textos `TIPPOR` ("Recogerán", "Portes Debidos"…) como cadenas sueltas | `customer/.../TipporColumnResolver` |
| 48 | Fallbacks de negocio inline | `BillingType.MONTHLY` y `TransportType.PAID` hardcodeados dentro de `toDomain(...)` | `customer/.../CommercialMapper`, `provider/.../ProviderCommercialMapper` |
| 45b | Deuda de Fase 4 (nz) | `new City(nz(...))`, `new PostalCode(nz(...))`, `new TradeName(nz(...))` → instancias con `""`, estado que sus propias factorías declaran inválido | `customer/.../IdentificationMapper`, `customer/.../CustomerAddressMapper`, `provider/.../ProviderIdentificationMapper`, `provider/.../ProviderAddressMapper` |

## Scope

### In scope

- `shared/.../infrastructure/erp/mapping/MappingUtils.java` — helper canónico
  `valueObjectOrNull(String, Function<String,T>)`: absence → `null`, texto → factoría
  validada.
- `shared/.../infrastructure/erp/wingest/commercial/` (nuevo) — `TipporColumnLabels`
  (etiquetas `TIPPOR`) y `CommercialReadDefaults` (defaults de lectura).
- `customer/.../wingest/mapper/commercial/WingestAgentCode.java` (nuevo) — fuente
  única de verdad de los códigos de agente y del default `CODREP`.
- `customer/.../wingest/mapper/commercial/AgentColumnTranslator.java` — delega en
  `WingestAgentCode`.
- `customer/.../wingest/entity/CustomerEntityCommercial.java` — default `CODREP`
  desde `WingestAgentCode.NONE.code()`.
- `customer/.../wingest/entity/CustomerEntityOthersFields.java` — centinelas
  extraídos a constantes nombradas.
- `customer/.../wingest/mapper/identification/IdentificationMapper.java` —
  `LegalName` / `TradeName` sin VO vacío.
- `customer/.../wingest/mapper/address/CustomerAddressMapper.java` — `StreetName`,
  `City`, `PostalCode`, `Province` sin VO vacío.
- `customer/.../wingest/mapper/commercial/CommercialMapper.java` — defaults de
  lectura centralizados.
- `customer/.../wingest/mapper/commercial/TipporColumnResolver.java` — etiquetas
  desde `TipporColumnLabels`.
- `customer/.../application/dto/CustomerAddressDto.java`,
  `customer/.../application/dto/CustomerIdentificationDto.java` — proyección
  null-safe (el read path puede devolver ausencia).
- `provider/.../wingest/mapper/identification/ProviderIdentificationMapper.java` —
  `LegalName` sin VO vacío.
- `provider/.../wingest/mapper/address/ProviderAddressMapper.java` — sub-VOs de
  dirección sin VO vacío.
- `provider/.../wingest/mapper/commercial/ProviderCommercialMapper.java` — default
  de `TransportType` centralizado.
- `provider/.../application/dto/ProviderAddressDto.java`,
  `provider/.../application/dto/ProviderIdentificationDto.java` — proyección
  null-safe.
- Tests de los paquetes afectados (`shared/`, `customer/`, `provider/`).

### Out of scope (explícito)

- **No** se tocan columnas, DDL ni el contrato de persistencia con Wingest: la
  escritura (`toEntity`) y los valores que Wingest recibe quedan intactos.
- **No** se altera el dominio compartido (`City`, `PostalCode`, `TradeName`,
  `LegalName`, …): sus invariantes ya son correctas; el defecto estaba en quién
  las invoca.
- **No** se deriva `BillingType` de `TIPFAC` ni `TransportType` de `TIPPOR` en el
  read path: se documenta y centraliza el fallback actual, no se cambia la
  semántica de la respuesta.
- **No** se ejecuta Maven ni suites de test en esta sesión: valida el owner.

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
| T1 | `shared`: `MappingUtils.valueObjectOrNull` + `TipporColumnLabels` + `CommercialReadDefaults` | delegated (writer) | ✅ |
| T2 | `customer`: `WingestAgentCode`, `AgentColumnTranslator`, `CustomerEntityCommercial` | delegated (writer) | ✅ |
| T3 | `customer`: centinelas de `CustomerEntityOthersFields` | delegated (writer) | ✅ |
| T4 | `customer`/`provider`: mappers sin VO vacío (task 1) | delegated (writer) | ✅ |
| T5 | `customer`/`provider`: DTOs null-safe + defaults centralizados (task 4) | delegated (writer) | ✅ |
| T6 | Tests: adaptar los que fijan `""` y cubrir el comportamiento nuevo | delegated (writer) | ✅ |
| T7 | Verificación por el owner (`./mvnw -pl shared,customer,provider verify`) | owner | ⬜ |

## Design decisions

1. **Ausencia = `null`, no instancia vacía.** Una columna nula o en blanco
   produce un componente de dominio `null` (ausente), nunca un VO con `""`. El
   helper canónico es `MappingUtils.valueObjectOrNull(raw, factory)`: normaliza
   con `nullIfBlank` y, sólo si hay texto, delega en la factoría **validada**
   (`City.create`, `TradeName.create`, `LegalName.create`, …). Nunca se invoca
   `create(null)`: esas factorías lanzan `InvalidNameException`.
2. **Las proyecciones DTO pasan a ser null-safe.** `CustomerAddressDto.from`,
   `ProviderAddressDto.from`, `CustomerIdentificationDto.from` y
   `ProviderIdentificationDto.from` deben tolerar sub-VOs ausentes. Sin esto el
   read path —y el post-guardado de `WingestCustomerGateway.save(...)`, que
   relee la fila y la vuelve a mapear— rompería con `NullPointerException`.
3. **La escritura no se toca.** `toEntity` sigue leyendo `address.city().value()`:
   el dominio que llega del DTO de Datom siempre pasa por `Address.create(...)`,
   que valida. Wingest sigue recibiendo exactamente los mismos valores.
4. **Una sola fuente de verdad para `CODREP`.** `WingestAgentCode` (enum) es el
   dueño del default (`NONE = 4`) y del catálogo de agentes
   (`DIGALCO = 102`, `ZOCA = 111`, `DIGAMAC = 107`, `PROST = 103`).
   `AgentColumnTranslator` delega y `CustomerEntityCommercial` usa
   `WingestAgentCode.NONE.code()`: la contradicción 0 vs 4 desaparece. La
   persistencia no cambia: `CommercialMapper.toEntity` siempre escribe el valor
   del traductor, así que el default de la entidad nunca llegaba a Wingest.
5. **Los centinelas se nombran, no se eliminan.** `MANDATOFECFIR = 1900-01-01`
   sigue siendo el valor por defecto que espera el DDL de Wingest, pero pasa a
   una constante `LEGACY_NO_MANDATE_DATE` documentada; igual con
   `DEFAULT_TARCLI = 6` y `DEFAULT_SERFAC = 1`. **No hay traducción a `null`**:
   el dominio no tiene campo de fecha de mandato (ni de tarifa ni de serie de
   facturación), así que el centinela nunca cruza al dominio.
6. **Etiquetas y fallbacks de lectura, centralizados.** `TipporColumnLabels`
   (en `shared/`, ADR-021) es el dueño de los textos `TIPPOR`;
   `CommercialReadDefaults` (en `shared/`) es el dueño de `DEFAULT_BILLING_TYPE`
   (`MONTHLY`) y `DEFAULT_TRANSPORT_TYPE` (`PAID`), con el *porqué* en un
   comentario: el read path no tiene columna origen para esos dos campos.
7. **`toString()` null-safe también para `legalName`.** Con la ausencia
   expresada como `null`, `Customer.toString()` / `Provider.toString()` ya no
   pueden desreferenciar `identification.legalName().value()` a secas (ya lo
   hacían con `tradeName()`). Es el mismo ajuste que la Fase 4 aplicó al
   `tradeName` del proveedor.
8. **La ruta de escritura no se toca.** Todo acceso sin guarda que queda en
   `*/src/main` (`toEntity`, `SyncCustomerUseCaseImpl`,
   `CustomerObsintSerializer`) pertenece a la ruta Datom → dominio → ERP: ahí
   los valores llegan validados por `Address.create(...)` /
   `CustomerIdentification.create(...)`, así que la ausencia no puede llegar.

## Acceptance criteria

| # | Criterio | Evidencia |
|---|---|---|
| 1 | Ningún mapper fabrica VOs con `""` | `grep -rn 'new \(City\|PostalCode\|StreetName\|Province\|TradeName\|LegalName\)(MappingUtils.nz' */src/main` → 0 coincidencias |
| 2 | Toda construcción de VO en el read path pasa por `valueObjectOrNull` | `grep -rn 'MappingUtils.nz' */src/main` → sin usos en construcción de VOs |
| 3 | Una sola fuente de verdad para `CODREP` | `WingestAgentCode` con `NONE(4)`; `CustomerEntityCommercial` y `AgentColumnTranslator` lo referencian |
| 4 | Centinelas con nombre | `LEGACY_NO_MANDATE_DATE`, `DEFAULT_TARCLI`, `DEFAULT_SERFAC` en `CustomerEntityOthersFields` |
| 5 | Etiquetas `TIPPOR` en una sola clase | `TipporColumnLabels` en `shared/`; `TipporColumnResolver` sin literales |
| 6 | Fallbacks de lectura centralizados | `CommercialReadDefaults`; sin `BillingType.MONTHLY` / `TransportType.PAID` inline en los mappers |
| 7 | Sin cambios en la escritura ni en las columnas | `toEntity` sin diff; sin cambios de `@Column` |
| 8 | DTOs null-safe | `CustomerAddressDto.from` / `ProviderAddressDto.from` / `CustomerIdentificationDto.from` sin `.value()` sin guarda |
| 9 | `toString()` sin NPE con `legalName` ausente | `Customer.toString()` / `Provider.toString()` con guarda en `legalName` |

## Checks

- [x] `grep` de construcciones de VOs con `nz(...)` en `*/src/main` → 0 coincidencias.
- [x] `grep` de literales `102|111|107|103` fuera de `WingestAgentCode` → 0.
- [x] `grep` de `LocalDateTime.of(1900` fuera de `CustomerEntityOthersFields` → 0.
- [x] `grep` de `"Recogerán" / "Portes Debidos" / "Portes Pagados" / "Recogen en Agencia"` en `*/src/main` → sólo en `TipporColumnLabels`.
- [x] `grep` de `BillingType.MONTHLY` / `TransportType.PAID` en `*/src/main` → sólo en `CommercialReadDefaults`.
- [x] Revisión del diff: ningún cambio en entidades JPA ni en columnas; `toEntity` intacto.
- [x] Compilación de los source sets de `shared`, `customer` y `provider` (main y test) con `javac` + classpath de `~/.m2` — sin Maven.
- [ ] `./mvnw -pl shared,customer,provider verify` (owner) — pendiente.

## Progress

- 2026-10-23: documento creado antes de la primera escritura.
- 2026-10-23: T1–T6 implementadas (18 ficheros de producción + 2 nuevos en `shared/`
  + 1 enum nuevo en `customer/` + 19 ficheros de test, 3 de ellos nuevos). Sin
  commits: el owner autoriza el commit.
- 2026-10-23: aplicado el ajuste R1 (`toString()` null-safe para `legalName` en
  `Customer` y `Provider`), detectado en la revisión del writer.

## Deuda observada (fuera de alcance)

- `customer/.../ContactMapper.java` y `provider/.../ProviderContactMapper.java`
  siguen construyendo `PhoneNumber`, `Email` y `ContactPersonFirstName` con
  `MappingUtils.nz(...)`: es la misma familia de defecto (VO con `""` que su
  propia factoría declara inválido), pero estos VOs no estaban en el alcance
  enumerado por el owner (`TradeName` / `City` / `PostalCode`) ni en las
  incidencias 38/41/47/48. Candidato a una fase 6.
- `CountryColumnResolver` usa `nz(...)` pero colapsa `""` a `null` acto
  seguido: no fabrica VOs vacíos. `UsupropFormatter` y los gateways usan `nz`
  sobre `String` planos, no sobre VOs.

## Next step

- T1–T6 (implementación + tests) y, si el owner lo autoriza, commit por unidad de
  trabajo (Conventional Commits, sin atribución de IA).

## Relevant files

- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/mapping/MappingUtils.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/commercial/TipporColumnLabels.java` (nuevo)
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/commercial/CommercialReadDefaults.java` (nuevo)
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/commercial/WingestAgentCode.java` (nuevo)
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/commercial/AgentColumnTranslator.java`
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/commercial/CommercialMapper.java`
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/commercial/TipporColumnResolver.java`
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/entity/CustomerEntityCommercial.java`
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/entity/CustomerEntityOthersFields.java`
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/identification/IdentificationMapper.java`
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/address/CustomerAddressMapper.java`
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/identification/ProviderIdentificationMapper.java`
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/address/ProviderAddressMapper.java`
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/commercial/ProviderCommercialMapper.java`
