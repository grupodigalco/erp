# Exploration: `vo-split-country-phone` — Split `Country` into `CountryCode` + `Country`; decouple `PhoneNumber` from country

> Status: **ok** (sdd-explore output)
> Change: `vo-split-country-phone`
> Artifact store: openspec (file-based)
> Subsystem: `shared/` (4 VOs new/refactor + 1 exception new), `customer/` (3 DTOs modified + 1 DTO new + field renames + mapper tweaks), `docs/` (ADR-011 new + ADR-006 update)
> TDD mode: ACTIVE (AGENTS.md §5). Red → green → refactor per task.
> Delivery: work-unit commits on a feature branch; **no PR creation** (per AGENTS.md §9).

---

## 1. Architecture Summary

The bridge today carries country information through a single `Country(String code)`
record (alpha-2 per ADR-006) and the phone number carries the country alongside
the prefix:

```
shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/
├── Country.java           record Country(String code)           ← 1 component
├── PhoneNumber.java       record PhoneNumber(Country country,   ← 3 components, redundant
│                              String prefix, String number)        (country + prefix correlate)
└── VatNumber.java         record VatNumber(Country country, String value)
```

This produced **two design smells** that compound:

1. **Country was minimal (ADR-006 §4.2(3))** — but Datom sends the country name
   on the wire and the bridge silently drops it. Round-trip via DTO loses the
   name. To fix, the country needs a name field on the domain side.
2. **PhoneNumber carries the country *and* the dial prefix** — they correlate
   (e.g. ES ↔ +34, IT ↔ +39, FR ↔ +33) but the VO does not enforce it. Worse,
   the field name `country` on `PhoneNumber` shadows the same-named field on
   `Address`, which makes the wire shape `(phoneCountryCode, phonePrefix,
   phoneNumber)` redundant.

The user's redesign splits both axes:

```
shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/
├── CountryCode.java       record CountryCode(String value)                  ← NEW, hoja
├── PhonePrefix.java       record PhonePrefix(String value)                  ← NEW, hoja
├── PhoneNumber.java       record PhoneNumber(PhonePrefix prefix,            ← REFACTOR (pierde Country)
│                              String subscriberNumber)
├── Country.java           record Country(CountryCode code, String name)     ← REFACTOR (2 components)
└── VatNumber.java         record VatNumber(CountryCode code, String value)  ← REFACTOR (CountryCode en lugar de Country)
```

**Six locked decisions** (resolved in the planning conversation, not in code):

| # | Fork | Decision |
|---|---|---|
| 1 | `VatNumber(Country, String)` vs `VatNumber(CountryCode, String)` | **`VatNumber(CountryCode, String)`** — carrier mínimo; el nombre no aporta al port fiscal |
| 2 | `PhoneNumber.prefix` nullability | **Nullable** | si non-null, valida `^\+\d{1,4}$`; si null, OK |
| 3 | Ubicación de `CountryDto` (wire) | **`shared/application/dto/CountryDto.java`** |
| 4 | `phoneCountryCode` en wire | **DROP** — el país del teléfono se infiere del prefijo |
| 5 | Phone DTO shape en `CustomerContactDto` | **Flat** — dos Strings (`phonePrefix`, `phoneNumber`) |
| 6 | Rename `countryCode` → `country` en `CustomerIdentification` y `CustomerAddress` | **RENAME** — el campo era engañoso; ahora es un `Country` (composite) |

Plus one micro-fork resolved by the user: **`CustomerEntityMapper.applyContact` con `prefix == null` → `tel1 = subscriberNumber`** (sin prefijo; `=` terminated). Wingest acepta el número tal cual.

This is a **structural refactor** that supersedes the previous "phone carries country" pattern introduced when `CustomerContact` was extracted. The wire contract with Datom changes (3 DTOs grow by 1-2 fields each, the contact DTO loses `phoneCountryCode`).

---

## 2. Current state — every file that must change

### 2.1 `shared/` (VOs + adapter)

```
shared/src/main/java/com/digalco/erp/shared/
├── domain/
│   ├── exception/
│   │   ├── DomainException.java               (unchanged — sealed parent)
│   │   ├── InvalidCountryException.java       (unchanged — sigue usado por CountryCode)
│   │   ├── InvalidPhoneNumberException.java   (refactor: usado por PhoneNumber.subscriberNumber
│   │   │                                       solamente; PhonePrefix usa su propia excepción)
│   │   └── InvalidPhonePrefixException.java   NEW — extiende DomainException; constructor
│   │                                           (String value, String reason); payload análogo
│   │                                           a InvalidCountryException
│   └── valueobjects/
│       ├── CountryCode.java                   NEW — record CountryCode(String value),
│       │                                       invariante [A-Z]{2}, trim + upper-case en compact
│       │                                       constructor (vacío per ADR-007), factory
│       │                                       CountryCode.create(String), bypass new CountryCode(String)
│       ├── PhonePrefix.java                   NEW — record PhonePrefix(String value),
│       │                                       invariante ^\+\d{1,4}$, factory + bypass
│       ├── Country.java                       REFACTOR — record Country(CountryCode code, String name).
│       │                                       Country.create(String, String) y Country.create(CountryCode, String).
│       │                                       name non-null + non-blank (mismo patrón que
│       │                                       LegalName/TradeName). code() retorna CountryCode.
│       ├── PhoneNumber.java                   REFACTOR — record PhoneNumber(PhonePrefix prefix,
│       │                                       String subscriberNumber). prefix() retorna
│       │                                       PhonePrefix (nullable). prefix puede ser null;
│       │                                       subscriberNumber non-blank.
│       └── VatNumber.java                     REFACTOR — record VatNumber(CountryCode code,
│                                               String value). Sin regex; carrier per ADR-006 §1.4.
│                                               Constructor + factory toma CountryCode, no Country.
├── application/
│   ├── dto/
│   │   └── CountryDto.java                    NEW — record CountryDto(String countryCode,
│   │                                           String name). Co-locado en shared/ porque ≥2
│   │                                           módulos consumirán Country (customer/ ahora,
│   │                                           provider/ y otros en cambios futuros).
│   └── ports/
│       └── ErpPostalCodeGateway.java          (unchanged — sigue tomando Country)
├── infrastructure/
│   ├── external/wingest/
│   │   ├── entity/PostalCodesEntity.java      (unchanged — @Column sigue siendo correcto)
│   │   ├── repository/WingestPostalCodeGateway.java   (sin cambios funcionales; country.code()
│   │   │                                                → country.code().value())
│   │   ├── mapper/PostalCodesEntityMapper.java   (unchanged — projection no cambia)
│   │   └── converter/TrimmedStringConverter.java   (unchanged)
│   ├── projection/PostalCodeProjection.java  (unchanged — countryCode sigue siendo String)
│   └── config/SharedConfiguration.java        (sin cambios funcionales)
```

### 2.2 `customer/` (VOs + DTOs + mapper)

```
customer/src/main/java/com/digalco/erp/customer/
├── domain/
│   ├── entities/Customer.java                 (sin cambios en la firma; los VOs que recibe
│   │                                           cambian de forma pero el constructor aggregate
│   │                                           sigue aceptando CustomerIdentification +
│   │                                           CustomerCommercial + CustomerPaymentMethod +
│   │                                           CustomerAddress + CustomerContact)
│   └── valueobjects/
│       ├── CustomerIdentification.java        REFACTOR — campo countryCode: Country → Country country
│       │                                           (rename + tipo composite). El factory .create()
│       │                                           acepta los nuevos VOs.
│       ├── CustomerAddress.java               REFACTOR — campo countryCode: Country → Country country
│       │                                           (rename + tipo composite). .create() toma (String,
│       │                                           String) para code+name en lugar de un solo String.
│       └── CustomerContact.java               REFACTOR — el campo `phone: PhoneNumber` cambia de
│                                               firma (PhoneNumber ya no lleva country). El factory
│                                               .create() toma (String prefix, String number) en
│                                               lugar de (String phoneCountryCode, String phonePrefix,
│                                               String phoneNumber).
├── application/
│   ├── dto/
│   │   ├── CustomerIdentificationDto.java     REFACTOR — `String countryCode` → `CountryDto country`.
│   │   │                                           El campo del DTO pasa de String a objeto.
│   │   ├── CustomerAddressDto.java            REFACTOR — `String addressCountryCode` →
│   │   │                                           `CountryDto country`.
│   │   └── CustomerContactDto.java            REFACTOR — DROP `String phoneCountryCode`. Quedan
│   │                                           (String phonePrefix, String phoneNumber, String email,
│   │                                           String contactPersonFirstName, String contactPersonLastName).
│   └── usecase/
│       ├── CustomerMapper.java                  REFACTOR — Country.create(...) con code+name; VatNumber.create(countryCode, vat);
│       │                                       PhoneNumber.create(prefix, number) con la nueva firma.
│       │                                       Round-trip inverso en .toDto().
│       ├── SyncCustomerUseCase.java           (unchanged — la firma del aggregate no cambia)
│       ├── SyncCustomerUseCaseImpl.java       (sin cambios funcionales — el aggregate VOs llegan
│       │                                       ya construidos al use case; el cambio es interno
│       │                                       al mapper)
│       └── ErrorSincronizacion.java           (unchanged — sigue sellado)
└── infrastructure/
    ├── external/wingest/
    │   ├── entity/CustomerEntity.java         (unchanged — la entidad NO se toca, confirmado)
    │   ├── entity/CustomerEntityIdentification.java   (unchanged)
    │   ├── entity/CustomerEntityAddress.java  (unchanged)
    │   ├── entity/CustomerEntityContact.java  (unchanged)
    │   ├── mapper/CustomerEntityMapper.java   REFACTOR mínimo — los placeholders de toDomain
    │   │                                       cambian de firma (new Country("ES") →
    │   │                                       new Country(new CountryCode("ES"), null));
    │   │                                       applyContact: contact.phone().prefix() ahora
    │   │                                       es PhonePrefix → .value() para concatenar.
    │   │                                       resolveCif: id.countryCode().code() →
    │   │                                       id.country().code().value().
    │   ├── adapter/WingestCustomerGateway.java REFACTOR mínimo — mensaje de error postal lookup
    │   │                                       usa countryCode().code().value() en lugar de
    │   │                                       countryCode().code().
    │   ├── repository/WingestCustomerJpaRepository.java  (unchanged)
    │   └── converter/TrimmedStringConverter.java        (unchanged)
    ├── http/controller/CustomerController.java (sin cambios funcionales — los DTOs nuevos se
    │                                             serializan igual; Swagger se actualiza por
    │                                             nuevas anotaciones @Schema)
    └── config/CustomerConfiguration.java     (unchanged)
```

### 2.3 `docs/` (ADRs)

```
docs/architecture/adr/
├── ADR-006-open-country-code-in-customer-sync.md   UPDATE — §1.4 cambia VatNumber.of(Country, String)
│                                                        → VatNumber.of(CountryCode, String); §2.1
│                                                        Country ahora tiene 2 componentes; §7 cross-refs
│                                                        añade ADR-011.
└── ADR-011-country-and-phone-vo-split.md            NEW — captura el split. Cubre:
                                                     1. Justificación del split (Country ahora con
                                                        nombre; Phone sin country).
                                                     2. La salida del "phone carries country" pattern
                                                        (introducido en el refactor de CustomerContact).
                                                     3. E.164 puede tener prefijos no-geográficos
                                                        (+800, +808) — el bridge no valida geografía.
                                                     4. VatNumber carrier mínimo (CountryCode, no Country).
                                                     5. Trade-offs: redundancia PhoneNumber.prefix ↔
                                                        Country.name round-trip (sin consumidor operacional).
                                                     6. Cross-refs: ADR-006, ADR-003, ADR-007.
```

---

## 3. Where each new / modified / deleted class lives

### 3.1 `shared/domain/valueobjects/`

| Action | File | Notes |
|---|---|---|
| **NEW** | `CountryCode.java` | `record CountryCode(String value)`. Two-path construction (ADR-007). Valida `[A-Z]{2}` (trim + upper-case). Mensaje: "Invalid country code [<value>]: must be exactly 2 letters matching [A-Z]{2}". |
| **NEW** | `PhonePrefix.java` | `record PhonePrefix(String value)`. Two-path construction. Valida `^\+\d{1,4}$`. Mensaje: "Invalid phone prefix [<value>]: must match +<1-4 digits>". |
| **NEW** | `InvalidPhonePrefixException.java` | Extiende `DomainException`. Constructor `(String value, String reason)`. Payload análogo a `InvalidCountryException`. |
| **REFACTOR** | `Country.java` | `record Country(String code)` → `record Country(CountryCode code, String name)`. `code()` retorna `CountryCode` (no `String`). `name()` retorna `String`. Compact constructor vacío (ADR-007). Dos factories: `Country.create(String code, String name)` y `Country.create(CountryCode code, String name)`. Valida `name` non-null + non-blank. |
| **REFACTOR** | `PhoneNumber.java` | `record PhoneNumber(Country country, String prefix, String number)` → `record PhoneNumber(PhonePrefix prefix, String subscriberNumber)`. `prefix` nullable; `subscriberNumber` non-null + non-blank. Valida `prefix` con regex si non-null. Javadoc reescrito — sin outline del "country" antiguo. |
| **REFACTOR** | `VatNumber.java` | `record VatNumber(Country country, String value)` → `record VatNumber(CountryCode code, String value)`. Carrier per ADR-006 §1.4. Sin regex. Null-args only. El campo `country()` se renombra a `code()`. |
| **UNCHANGED** | `InvalidCountryException.java` | Sigue extendiendo `DomainException`. Usado ahora por `CountryCode.create(...)`. |

### 3.2 `shared/application/`

| Action | File | Notes |
|---|---|---|
| **NEW** | `shared/application/dto/CountryDto.java` | `record CountryDto(String countryCode, String name)`. Anidado en `shared/` porque ≥2 módulos consumirán `Country` (customer/ ahora; provider/ y otros en cambios futuros per ADR-005 §6). `@Schema(description = "...")` para Swagger. |
| **UNCHANGED** | `ErpPostalCodeGateway.java`, `LocatePostalCodeUseCase.java`, `LocatePostalCodeUseCaseImpl.java` | Siguen tomando `Country` (la firma del port no cambia — solo cambia la forma del VO). |

### 3.3 `shared/infrastructure/external/wingest/`

| Action | File | Notes |
|---|---|---|
| **MINIMAL** | `repository/WingestPostalCodeGateway.java` | `country.code()` (String) → `country.code().value()` (CountryCode → String). El cambio es mecánico. Sin nuevos tests. |

### 3.4 `customer/domain/valueobjects/`

| Action | File | Notes |
|---|---|---|
| **REFACTOR** | `CustomerIdentification.java` | Campo `Country countryCode` → `Country country` (rename + tipo sigue siendo `Country`). Factory `.create(...)` toma el nuevo `Country`. El `require(countryCode, "countryCode")` → `require(country, "country")` con mensaje actualizado. |
| **REFACTOR** | `CustomerAddress.java` | Campo `Country countryCode` → `Country country`. Factory `.create(...)` toma (String, String) para code+name en lugar de un String. El Javadoc reescrito — sin outline de "addressCountryCode" antiguo. |
| **REFACTOR** | `CustomerContact.java` | El campo `phone: PhoneNumber` cambia de forma (PhoneNumber pierde country). El factory `.create(...)` toma (String prefix, String number) en lugar de (String phoneCountryCode, String phonePrefix, String phoneNumber). |

### 3.5 `customer/application/dto/`

| Action | File | Notes |
|---|---|---|
| **REFACTOR** | `CustomerIdentificationDto.java` | Campo `String countryCode` → `CountryDto country`. El método `from(CustomerIdentification)` cambia de `id.countryCode().code()` (String) a `CountryDto.from(id.country())` (objeto). |
| **REFACTOR** | `CustomerAddressDto.java` | Campo `String addressCountryCode` → `CountryDto country`. Método `from(CustomerAddress)` análogo. |
| **REFACTOR** | `CustomerContactDto.java` | DROP campo `String phoneCountryCode`. Quedan `String phonePrefix, String phoneNumber, String email, String contactPersonFirstName, String contactPersonLastName`. Método `from(CustomerContact)` adapta la nueva forma de `PhoneNumber`. |

### 3.6 `customer/application/usecase/`

| Action | File | Notes |
|---|---|---|
| **REFACTOR** | `CustomerMapper.java` | `Country.create(idDto.countryCode())` → `Country.create(dto.country.countryCode(), dto.country.name())`. `VatNumber.create(fiscalCountry, idDto.vatNumber())` → `VatNumber.create(fiscalCountry.code(), idDto.vatNumber())`. `PhoneNumber.create(ctDto.phoneCountryCode(), ctDto.phonePrefix(), ctDto.phoneNumber())` → `PhoneNumber.create(ctDto.phonePrefix(), ctDto.phoneNumber())`. El round-trip inverso: `CountryDto.from(id.country())` y `phone.prefix().value()`, `phone.subscriberNumber()`. |

### 3.7 `customer/infrastructure/external/wingest/mapper/`

| Action | File | Notes |
|---|---|---|
| **MINIMAL** | `CustomerEntityMapper.java` | (a) `toDomain` placeholders: `new Country("ES")` → `new Country(new CountryCode("ES"), null)` (bypass acepta nulls). `new VatNumber(new Country("ES"), "00000000X")` → `new VatNumber(new CountryCode("ES"), "00000000X")`. (b) `applyContact`: `contact.phone().prefix() + " " + contact.phone().number()` → `contact.phone().prefix() == null ? contact.phone().subscriberNumber() : contact.phone().prefix().value() + " " + contact.phone().subscriberNumber()`. (c) `resolveCif`: `id.countryCode().code()` → `id.country().code().value()`. |

### 3.8 `customer/infrastructure/external/wingest/adapter/`

| Action | File | Notes |
|---|---|---|
| **MINIMAL** | `WingestCustomerGateway.java` | Mensaje de error postal lookup: `customer.billingAddress().countryCode().code()` → `customer.billingAddress().country().code().value()`. Mecánico. |

---

## 4. Affected Areas — call-site inventory (grep-driven)

### 4.1 `Country` callers (chain changes)

| Region | Hits | Disposition |
|---|---|---|
| `shared/src/main/.../Country.java` | el record + javadoc | **REWRITE** — firma 1-arg → 2-arg |
| `shared/src/main/.../PhoneNumber.java` | import + javadoc + record | **REWRITE** — pierde `Country country` |
| `shared/src/main/.../VatNumber.java` | import + record + javadoc | **REWRITE** — `Country` → `CountryCode` |
| `customer/src/main/.../CustomerIdentification.java` | import + record + factory + require() | **REWRITE** — rename `countryCode` → `country` |
| `customer/src/main/.../CustomerAddress.java` | import + record + factory + require() | **REWRITE** — rename + tipo composite |
| `customer/src/main/.../CustomerContact.java` | import + factory | **REWRITE** — `PhoneNumber` nuevo |
| `shared/src/main/.../PostalCodesEntityMapper.java` | import + javadoc | **UNCHANGED** — la projection no cambia |
| `shared/src/main/.../wingest/repository/WingestPostalCodeGateway.java` | `country.code()` × 6 | **MECHANICAL** — `country.code()` → `country.code().value()` |
| `customer/src/main/.../infrastructure/external/wingest/mapper/CustomerEntityMapper.java` | `new Country("ES")` + `new VatNumber(new Country("ES"), ...)` + `id.countryCode().code()` + `applyContact` chain | **MECHANICAL** — ver §3.7 |
| `customer/src/main/.../infrastructure/external/wingest/adapter/WingestCustomerGateway.java` | mensaje error | **MECHANICAL** — ver §3.8 |

### 4.2 `Country.create(String)` callers (DTO → Domain)

| Region | Hits | Disposition |
|---|---|---|
| `customer/src/main/.../application/usecase/CustomerMapper.java` | `Country.create(idDto.countryCode())` + `Country.create(ctDto.phoneCountryCode())` + `Country.create("ES")` en tests | **REWRITE** — nuevas firmas |
| `customer/src/main/.../application/dto/CustomerIdentificationDto.java` | `from(...)` usa `id.countryCode().code()` | **REWRITE** — `CountryDto.from(...)` |
| `customer/src/main/.../application/dto/CustomerAddressDto.java` | `from(...)` usa `address.countryCode().code()` | **REWRITE** — `CountryDto.from(...)` |
| `customer/src/main/.../application/dto/CustomerContactDto.java` | `from(...)` usa `contact.phone().country().code()` | **REWRITE** — PhoneNumber pierde country |

### 4.3 Test files (heavy — ~25 files)

| File | Disposition |
|---|---|
| `shared/src/test/.../valueobjects/CountryTest.java` | **REWRITE** — test del nuevo `Country(CountryCode, String)`; sube un nested `CountryCode` para los factory-level del nuevo VO; añade cobertura de `name` blank/null y `phonePrefix` null/malformado (estos últimos en `PhonePrefixTest`/`PhoneNumberTest`). |
| `shared/src/test/.../valueobjects/VatNumberTest.java` | **REWRITE** — VatNumber ahora toma CountryCode. Las aserciones de regex siguen DELETED (carrier per ADR-006). Las aserciones de null-args se preservan. ~30 LoC. |
| `shared/src/test/.../valueobjects/PhoneNumberTest.java` | **REWRITE** — PhoneNumber pierde el campo country. Tests de `country + prefix` se eliminan; tests de `prefix + number` se reescriben; cobertura de prefix null. ~50 LoC. |
| `shared/src/test/.../application/usecase/LocatePostalCodeUseCaseImplTest.java` | **MECHANICAL** — `new Country("ES")` → `new Country(new CountryCode("ES"), null)`. ~10 sitios. |
| `shared/src/test/.../infrastructure/external/wingest/postalcodes/repository/WingestPostalCodeGatewayTest.java` | **MECHANICAL** — mismo flip. ~3 sitios. |
| `shared/src/test/.../infrastructure/external/wingest/postalcodes/mapper/PostalCodesEntityMapperTest.java` | **UNCHANGED** — la projection no cambia. |
| `customer/src/test/.../domain/valueobjects/CustomerIdentificationTest.java` | **REWRITE** — `new Country("ES")` → `new Country(new CountryCode("ES"), "España")`. `id.countryCode()` → `id.country()`. ~13 sitios. |
| `customer/src/test/.../domain/valueobjects/CustomerAddressTest.java` | **REWRITE** — análogo. `address.countryCode()` → `address.country()`. ~10 sitios. |
| `customer/src/test/.../domain/valueobjects/CustomerContactTest.java` | **REWRITE** — `PhoneNumber.create(new Country("ES"), "+34", "981123456")` → `PhoneNumber.create("+34", "981123456")`. `contact.phone().country()` → `contact.phone().prefix()` (accesor chain). ~6 sitios. |
| `customer/src/test/.../domain/entities/CustomerTest.java` | **REWRITE** — mismo patrón. ~10 sitios. |
| `customer/src/test/.../application/usecase/CustomerMapperTest.java` | **REWRITE** — `new Country("ES")` → `new Country(new CountryCode("ES"), "España")`. Aserciones de countryCode → country. ~10 sitios. |
| `customer/src/test/.../infrastructure/external/wingest/testutil/CustomerMother.java` | **REWRITE** — múltiples sitios: `Country.create(fiscalCountryCode)` → `Country.create(fiscalCountryCode, "España")` (o con countryName variable); `new Country(billingCountryCode)` → `new Country(new CountryCode(billingCountryCode), null)`; `PhoneNumber.create(...)` con nuevo shape. ~6 sitios. |
| `customer/src/test/.../infrastructure/external/wingest/mapper/CustomerEntityMapperTest.java` | **MECHANICAL** — flip de placeholders. ~5 sitios. |
| `customer/src/test/.../infrastructure/external/wingest/adapter/WingestCustomerGatewayIT.java` | **UNCHANGED** salvo escenarios que verifiquen el mensaje de error postal-lookup (que cambia el chain accessor). |
| `customer/src/test/.../infrastructure/http/controller/CustomerControllerSyncTest.java` | **REWRITE** — JSON payload: `countryCode: "ES"` → `country: { countryCode: "ES", name: "España" }`; DROP `phoneCountryCode` del JSON; añadir `phonePrefix`, `phoneNumber` si no estaban. ~5 sitios. |
| `customer/src/test/.../infrastructure/http/controller/CustomerControllerSecurityTest.java` | **REWRITE** — mismo patrón JSON. ~5 sitios. |

**Total: ~25 test files actualizados; ~150 sitios testados.**

### 4.4 Docs

| File | Disposition |
|---|---|
| `docs/architecture/adr/ADR-006-open-country-code-in-customer-sync.md` | **UPDATE** — §1.4 + §2.1 + §7 cross-refs. ~3 sitios. |
| `docs/architecture/adr/ADR-011-country-and-phone-vo-split.md` | **NEW** — ADR completo (ver §2.3). |
| `openspec/specs/postal-code-lookup/spec.md` | (no se toca — la projection no se modifica; el cambio es interno al VO). |
| `openspec/specs/payment-method-lookup/spec.md` | (no se toca — sin relación con el cambio). |

---

## 5. Risks & Gotchas

### 5.1 R1 — Breaking contract con Datom

**Status**: ACEPTADO, coordinado vía release notes.

El wire DTO cambia:
- `customerIdentificationDto.countryCode: String` → `customerIdentificationDto.country: { countryCode: String, name: String }`
- `customerAddressDto.addressCountryCode: String` → `customerAddressDto.country: { countryCode: String, name: String }`
- `customerContactDto.phoneCountryCode: String` → DROPPED

Datom debe actualizar para incluir `country.name` en cada `country` y dejar de enviar `phoneCountryCode`. La respuesta del bridge hace round-trip de los mismos campos.

**Mitigación**: el cambio se anuncia en release notes; Datom actualiza su caller en sincronía. Si Datom no envía `name`, el bridge devuelve 422 (`InvalidCountryException("country.name")`).

### 5.2 R2 — Country-name o nada por motivos operacionales

**Status**: BAJO.

`Country.name` y `PhonePrefix.value` no se persisten en ninguna columna de la entidad. La entidad `CustomerEntityAddress.pais` (varchar 25) sigue siendo poblada por `PostalCodeProjection.country()` (que viene de Wingest, no del DTO). Hay **dos fuentes de "nombre de país"** coexistiendo:
- `Country.name` (DTO → dominio → respuesta) — controlado por Datom.
- `CustomerEntityAddress.pais` (Wingest) — controlado por Wingest.

Esto puede divergir si Datom envía `"Spain"` y Wingest tiene `"España"`. ADR-011 §5 documenta la asimetría como by-design. Operacionalmente, el operador de Datom ve "Spain" en la respuesta; la DB tiene "España". No es un bug; es una consecuencia de que el bridge es un pipe, no un gatekeeper (ADR-001 §2.2).

### 5.3 R3 — PhonePrefix E.164 admite prefijos no-geográficos

**Status**: BAJO, documentado.

`PhonePrefix` valida `^\+\d{1,4}$`. Esto acepta prefijos geográficos (+34, +33) y no-geográficos (+800 toll-free, +808 personal numbers). El bridge no valida la geografía — el dominio no sabe (ni debe saber) si un prefijo dado corresponde a un país real. ADR-011 §3 lo declara.

### 5.4 R4 — `applyContact` con `prefix == null`

**Status**: BAJO, decisión del usuario.

`CustomerEntityMapper.applyContact` recibe un `PhoneNumber` con `prefix` opcional. Tres opciones posibles; el usuario eligió **(a)**:
- **(a)** `tel1 = subscriberNumber` (sin prefijo) — recomendación del usuario.
- (b) `tel1 = ""` (vacío).
- (c) Error de validación.

Opción (a) preserva lo que Datom envió; Wingest acepta el número tal cual porque `TEL1` es opaco.

**Comportamiento final**:
```java
String tel1 = (contact.phone().prefix() == null)
    ? contact.phone().subscriberNumber()
    : contact.phone().prefix().value() + " " + contact.phone().subscriberNumber();
```

### 5.5 R5 — Cascade de rename `countryCode` → `country` (campo, no tipo)

**Status**: BAJO, mecánico.

`CustomerIdentification.countryCode` y `CustomerAddress.countryCode` (ambos campos, ambos renombrados) — el rename es mecánico pero toca todos los call sites:
- `CustomerMapper.java`: `id.countryCode()` → `id.country()`, `aDto.addressCountryCode()` → `aDto.country()`.
- `WingestCustomerGateway.java`: `customer.billingAddress().countryCode()` → `customer.billingAddress().country()`.
- `CustomerEntityMapper.java`: `id.countryCode().code()` → `id.country().code().value()`.
- `CustomerMother.java`: `id.countryCode()` (si lo hay) → `id.country()`.
- Tests: ~30 sitios con el rename.

**No es una rename IDE-wide porque los campos son específicos** (no hay otros `countryCode` field en el repo), pero el volumen requiere grep sistemático.

### 5.6 R6 — VatNumber pierde trazabilidad del nombre

**Status**: ACEPTADO por el usuario.

VatNumber pasa de `VatNumber(Country country, String value)` a `VatNumber(CountryCode code, String value)`. El nombre del país ya no viaja con el VAT**. ADR-011 §4 documenta:
- **Pro**: VatNumber es carrier per ADR-006 §1.4; el nombre no aporta al port fiscal.
- **Con**: Los logs de error que mostraban `VatNumber(ES, "B12345678")` ahora muestran `VatNumber(CountryCode(ES), "B12345678")` — un nivel más de indirección.

**Mitigación**: el caller (`CustomerIdentification.country()`) sigue llevando el `Country` con nombre. Los logs pueden usar el `Country` del caller si necesitan el nombre.

### 5.7 R7 — Doble fuente de "name" en `CustomerIdentification.country()`

**Status**: BAJO, documentado.

`CustomerIdentification.country` es `Country(CountryCode, name)`. El `name` se usa solo en round-trip vía `CustomerIdentificationDto.country.name`. No hay consumidor operacional que use `name` para escribir en la entidad (la entidad recibe el nombre del país desde la proyección Wingest, no del dominio).

**ADR-011 §5** declara que el `name` es round-trip-only, sin consumidor operacional, para que el próximo agente no añada código fantasma que asuma uso downstream.

---

## 6. Out of Scope (explicit)

- **No se tocan otros módulos** (`provider/`, `catalog/`, `sales/`, `purchasing/`). Ninguno usa `Country` / `PhoneNumber` / `VatNumber` todavía. Cuando se implementen, heredarán los nuevos VOs.
- **No se introduce un nuevo lookup para `pais`** (la tabla maestra de países de Wingest). El `name` y el `phonePrefix` vienen de Datom en el DTO. Si en el futuro Wingest tiene una tabla `pais` con `(code, name, prefix)`, se introduce un nuevo adapter cross-module per ADR-005 §6 — out of scope.
- **No se modifica `CustomerEntity`** ni sus columnas (`pais`, `codpais`, etc.). Confirmado por el usuario.
- **No se modifica `data.sql`** — la postal-code lookup no cambia.
- **No se modifica `CustomerController`** — los DTOs nuevos se serializan via Jackson sin cambios en el código del controller (salvo `@Schema` updates que viven en los DTOs).
- **No se crea `CustomerDto.country`** como wrapper de `CountryDto` (round-trip). Se anida directamente.
- **No se cambia `VatNumber` a un error constante** — sigue siendo carrier, solo cambia el tipo del primer argumento.

---

## 7. Architecture decisions captured (vs ADR-006)

| Concern | Before (ADR-006) | After (ADR-011) |
|---|---|---|
| Country type | `record Country(String code)` | `record Country(CountryCode code, String name)` |
| PhoneNumber carries country? | YES (`record PhoneNumber(Country country, String prefix, String number)`) | NO (`record PhoneNumber(PhonePrefix prefix, String subscriberNumber)`) |
| VatNumber takes | `Country` | `CountryCode` |
| PhonePrefix as separate VO? | NO (string) | YES |
| `name` and `phonePrefix` round-trip? | N/A | YES (DTO only; entity untouched) |

ADR-011 supersedes ADR-006 §1.3 ("Country is intentionally minimal") and §1.4 (VatNumber takes Country). The full ADR is produced in `sdd-propose` phase.

---

## 8. Ready for Proposal

**Status: yes.**

- All 6 forks resolved.
- 1 micro-fork (`applyContact` with prefix=null) resolved.
- Risks cataloged with disposition.
- File-level inventory complete.

**Next phase**: `sdd-propose` (produce `openspec/vo-split-country-phone/proposal.md`).

The proposal will define:
1. Slice ordering (dependency-driven: shared/→customer/→tests→docs).
2. TDD cycle per slice.
3. ADR-011 (NEW) authoring.
4. ADR-006 updates (§1.4, §2.1, §7).
5. ~6-8 slices totaling ~600-900 LoC (still under 400 LoC per work-unit commit if broken into 4 commits).

---

*End of exploration. No code produced. No file outside `openspec/vo-split-country-phone/` and `docs/architecture/adr/ADR-011-*.md` created.*