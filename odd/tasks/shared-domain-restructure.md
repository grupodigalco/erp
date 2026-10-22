---
id: shared-domain-restructure
module: shared
title: "Shared domain restructure — Slice 1 (excepciones mal ubicadas + VOs comunes)"
status: closed
updated: 2026-10-05
rf: "RF-4, RF-5"
---

# Shared domain restructure — Slice 1 (excepciones mal ubicadas + VOs comunes)

> Estado: **slice 1 + 2a + 2b cerrados — refactor completo** · Inicio: 2026-10-05 · Rama: feature/shared-domain-restructure
>
> **Nota**: el guardado en Engram (mem_save/mem_session_summary) falló durante esta sesión por "multiple active runtime sessions" — los datos del refactor viven en este feature doc y en git; la persistencia cross-session se resolverá en la siguiente sesión.

## Cierre del refactor (resumen final)

Estado final de los paquetes:

```
shared/domain/
├── exception/
│   └── DomainException.java              ← base de toda la jerarquía, único habitante
└── valueobjects/
    ├── contact/        (Email, PhoneNumber, PhonePrefix)
    ├── address/        (StreetType, StreetName, StreetNumber, Floor, Apartment, ResidenceType, City, PostalCode, Province)
    ├── geography/      (Country, CountryCode)
    ├── identity/       (Code, IdentificationType, VatNumber)
    ├── temporal/       (Date, DateTime, RegistrationDate)
    ├── name/           (LegalName, TradeName, AgentName, ContactPersonFirstName, ContactPersonLastName)
    ├── person/         (PersonType)
    ├── payment/        (BillingType, PaymentMethodName, PaymentDay, PaymentDays, PaymentIntervalDays, NumberOfPayments)
    ├── shipping/       (TransportType, ShippingServiceName)
    └── tax/            (VatRegime, WithholdingRate)
```

Todos los `Invalid<X>Exception` co-localizados con su VO en el mismo sub-paquete (regla del slice 1).

## Verificación final

- `./mvnw -pl shared -am compile` → green
- `./mvnw -pl shared test` → 509/514 pass; 5 errores pre-existentes documentados en AGENTS.md §6.2 (path hardcodeado a `infrastructure/external/wingest/...` post-ADR-004, gateways diferidos)
- `./mvnw -pl shared install -Dmaven.test.skip=true` → green
- `./mvnw -pl customer -am compile` → green
- `./mvnw -pl customer test` → **531/531 pass, 0 failures** (spot check independiente del orchestrator)
- `./mvnw -pl app -am compile` → green (todos los módulos)

## Tareas totales

| Slice | Archivos movidos | Archivos con imports actualizados | Comentarios |
|---|---|---|---|
| 1 | 11 (8 producción + 3 tests) | 27 (11 prod + 16 test) | Creó `temporal/`, `tax/`, movió 2 excepciones a `customer/domain/exception/` |
| 2a | 11 (excepciones) | 53 (consumer files) | Creó `payment/`, `contact/`, `geography/`, `name/`, `identity/` (albergando las excepciones) |
| 2b | 33 VOs + 16-27 tests + 9 paquetes nuevos | ~75 (29 production + 39 test en customer; 14 production + 12 test en shared) + 7 FQ en customer | Misma estructura final mostrada arriba |

## Objetivo

Reestructurar `shared.domain.{valueobjects,exception}` agrupando por concepto de uso, con la excepción de cada VO co-localizada en el mismo sub-paquete.

## Por qué

- 35 VOs + 18 excepciones en sacos planos. Imposible navegar sin grep.
- Alinear con el patrón `customer.domain.valueobjects` (CustomerAddress agrupa las partes de dirección, etc.).
- Tres excepciones estaban en `shared.domain.exception` con su VO en `customer.domain.valueobjects` (InvalidRegistrationDate, InvalidVatRegime, InvalidWithholdingRate, InvalidGroupCode, InvalidCustomer) — sitio equivocado.
- Crear el concepto de "tax/" para VOs fiscales (régimen + retención) que estaban huérfanos en `payment/`.

## Slice 2 (próximo) — cerrar la reestructuración del resto de shared domain

Slice 2 se divide en dos para mantener el bucle de verificación corto:

### Slice 2a — mover las 11 excepciones restantes de `shared.domain.exception` a sub-paquetes their VOs

| Source | Destination |
|---|---|
| `shared/.../exception/InvalidPaymentDayException.java` | `shared/.../valueobjects/payment/InvalidPaymentDayException.java` |
| `shared/.../exception/InvalidPaymentIntervalDaysException.java` | `shared/.../valueobjects/payment/InvalidPaymentIntervalDaysException.java` |
| `shared/.../exception/InvalidNumberOfPaymentsException.java` | `shared/.../valueobjects/payment/InvalidNumberOfPaymentsException.java` |
| `shared/.../exception/InvalidPaymentDaysException.java` | `shared/.../valueobjects/payment/InvalidPaymentDaysException.java` |
| `shared/.../exception/InvalidPhonePrefixException.java` | `shared/.../valueobjects/contact/InvalidPhonePrefixException.java` |
| `shared/.../exception/InvalidPhoneNumberException.java` | `shared/.../valueobjects/contact/InvalidPhoneNumberException.java` |
| `shared/.../exception/InvalidEmailException.java` | `shared/.../valueobjects/contact/InvalidEmailException.java` |
| `shared/.../exception/InvalidCountryException.java` | `shared/.../valueobjects/geography/InvalidCountryException.java` |
| `shared/.../exception/InvalidNameException.java` | `shared/.../valueobjects/name/InvalidNameException.java` |
| `shared/.../exception/InvalidCodeException.java` | `shared/.../valueobjects/identity/InvalidCodeException.java` |
| `shared/.../exception/InvalidVatNumberException.java` | `shared/.../valueobjects/identity/InvalidVatNumberException.java` |

`DomainException` se queda en `shared/domain/exception/` (único habitante).

### Slice 2b — mover los 34 VOs restantes de `shared.domain.valueobjects` a sub-paquetes por concepto

| Sub-paquete | VOs |
|---|---|
| `contact/` | PhoneNumber, PhonePrefix, Email |
| `address/` | StreetType, StreetName, StreetNumber, Floor, ResidenceType, Apartment, City, PostalCode, Province |
| `geography/` | Country, CountryCode |
| `identity/` | Code, IdentificationType, VatNumber |
| `temporal/` | Date, DateTime |
| `name/` | LegalName, TradeName, AgentName, ContactPersonFirstName, ContactPersonLastName |
| `person/` | PersonType |
| `payment/` | BillingType, PaymentMethodName, PaymentDay, PaymentDays, PaymentIntervalDays, NumberOfPayments |
| `shipping/` | TransportType, ShippingServiceName |

Cada VO se mueve junto con su test (los tests de VOs viven en `shared/src/test/.../valueobjects/`).

## Slice 1 — decisiones ya tomadas con el usuario

| Movimiento | Origen | Destino |
|---|---|---|
| VO + excp | `customer/.../valueobjects/RegistrationDate.java` | `shared/.../valueobjects/temporal/RegistrationDate.java` |
| Excepción | `shared/.../exception/InvalidRegistrationDateException.java` | `shared/.../valueobjects/temporal/InvalidRegistrationDateException.java` |
| VO + excp | `customer/.../valueobjects/VatRegime.java` | `shared/.../valueobjects/tax/VatRegime.java` |
| Excepción | `shared/.../exception/InvalidVatRegimeException.java` | `shared/.../valueobjects/tax/InvalidVatRegimeException.java` |
| VO + excp | `shared/.../valueobjects/WithholdingRate.java` | `shared/.../valueobjects/tax/WithholdingRate.java` |
| Excepción | `shared/.../exception/InvalidWithholdingRateException.java` | `shared/.../valueobjects/tax/InvalidWithholdingRateException.java` |
| Excepción | `shared/.../exception/InvalidCustomerException.java` | `customer/.../domain/exception/InvalidCustomerException.java` |
| Excepción | `shared/.../exception/InvalidGroupCodeException.java` | `customer/.../domain/exception/InvalidGroupCodeException.java` |
| Test move | `customer/.../test/valueobjects/RegistrationDateTest.java` | `shared/.../test/valueobjects/temporal/RegistrationDateTest.java` |
| Test move | `customer/.../test/valueobjects/VatRegimeTest.java` | `shared/.../test/valueobjects/tax/VatRegimeTest.java` |
| Test move | `shared/.../test/valueobjects/WithholdingRateTest.java` | `shared/.../test/valueobjects/tax/WithholdingRateTest.java` |

## Paquetes a crear

- `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/temporal/` (nuevo)
- `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/tax/` (nuevo)
- `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/temporal/` (nuevo)
- `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/tax/` (nuevo)
- `customer/src/main/java/com/digalco/erp/customer/domain/exception/` **ya existe** (con InvalidCreditRisk, InvalidCurrency)

## Imports a actualizar (catálogo)

### Producción (customer)

- `domain/entities/Customer.java`: RegistrationDate path; InvalidCustomerException → customer
- `domain/valueobjects/CustomerAddress.java`: InvalidCustomerException → customer
- `domain/valueobjects/CustomerPaymentMethod.java`: InvalidCustomerException → customer
- `domain/valueobjects/CustomerIdentification.java`: InvalidCustomerException → customer; WithholdingRate path; VatRegime path
- `domain/valueobjects/GroupCode.java`: InvalidGroupCodeException → customer
- `infrastructure/erp/wingest/mapper/identification/VatRegimeColumnTranslator.java`: VatRegime path
- `infrastructure/erp/wingest/mapper/identification/WithholdingRateColumnTranslator.java`: WithholdingRate path
- `infrastructure/erp/wingest/mapper/CustomerEntityMapper.java`: VatRegime path; WithholdingRate path
- `infrastructure/erp/wingest/mapper/others/OthersMapper.java`: RegistrationDate path
- `application/dto/CustomerDto.java`: RegistrationDate path
- `application/dto/CustomerIdentificationDto.java`: VatRegime path; WithholdingRate path

### Tests (customer)

- `domain/entities/CustomerTest.java`: los 4 imports + 2 fully-qualified `RegistrationDate` (L667-668)
- `domain/valueobjects/CustomerPaymentMethodTest.java`: InvalidCustomerException → customer
- `domain/valueobjects/CustomerIdentificationTest.java`: los 5 imports
- `domain/valueobjects/GroupCodeTest.java`: InvalidGroupCodeException → customer
- `application/dto/CustomerDtoTest.java`: InvalidRegistrationDateException → shared/temporal
- `infrastructure/erp/wingest/mapper/CustomerEntityMapperTest.java`: VatRegime path; WithholdingRate path; FQ RegistrationDate
- `infrastructure/erp/wingest/mapper/CustomerObsintSerializerTest.java`: VatRegime path; WithholdingRate path
- `infrastructure/erp/wingest/mapper/identification/IdentificationMapperTest.java`: VatRegime path; WithholdingRate path
- `infrastructure/erp/wingest/mapper/identification/CifColumnTranslatorTest.java`: VatRegime path; WithholdingRate path
- `infrastructure/erp/wingest/mapper/identification/WithholdingRateColumnTranslatorTest.java`: WithholdingRate path
- `infrastructure/erp/wingest/mapper/identification/VatRegimeColumnTranslatorTest.java`: VatRegime path
- `infrastructure/erp/wingest/mapper/address/AddressMapperTest.java`: VatRegime path; WithholdingRate path
- `infrastructure/erp/wingest/mapper/commercial/TipcliColumnResolverTest.java`: VatRegime path; WithholdingRate path
- `infrastructure/erp/wingest/mapper/commercial/CommercialMapperTest.java`: VatRegime path; WithholdingRate path
- `infrastructure/erp/wingest/mapper/others/OthersMapperTest.java`: RegistrationDate path; WithholdingRate path; FQ VatRegime (L554)
- `infrastructure/erp/wingest/testutil/CustomerMother.java`: los 3 imports

## Constraints

- ADR-007 + ADR-011: VO construction sigue siendo `of(...)` o `create(...)` validada + bare `new X(...)` solo desde factories. NO renombrar factories.
- Sin Lombok, records, no Javadoc, no `@Autowired`.
- `VatRegime.of(null)` devuelve `null` (no lanza) — preservar semántica, no "limpiarlo".
- `RegistrationDate.of(null)` lanza `InvalidRegistrationDateException(..., "required")` — preservar.
- `WithholdingRate.of(null)` devuelve `null` (no lanza) — preservar.
- Tests TDD: rojo actual es el `RegistrationDate`/`VatRegime`/`WithholdingRate` tests viviendo en `customer` con import a `customer.domain.valueobjects.VatRegime` — al mover VO a shared, los tests se mueven con él.
- El agente NO commitea. Mover archivos vía `mv` (filesystem). El usuario decide `git add` y `git commit`.
- JAVA_HOME: `/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home` (exportar antes de `mvn`).

## Verificación obligatoria (delegated writer corre y reporta)

1. `./mvnw -pl customer -am compile` → green
2. `./mvnw -pl shared -am compile` → green
3. `./mvnw -pl customer test` → todos los tests pasan (incluidos los movidos a shared)
4. `./mvnw -pl shared test` → todos los tests pasan
5. `./mvnw -pl app -am compile` → green (sanidad cross-module)

## Próximos slices (NO en este batch)

- Slice 2: agrupar los 35 VOs restantes de shared en sub-paquetes por concepto (contact/, address/, geography/, identity/, name/, person/, payment/, shipping/) y mover excepciones co-localizadas.
- Slice 3 (si aplica): eliminar `shared/domain/exception/` cuando quede vacío (solo `DomainException`).