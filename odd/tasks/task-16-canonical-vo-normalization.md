---
id: task-16-canonical-vo-normalization
module: transversal
title: "TASK-16: normalización canónica de Strings y nulos en los Value Objects de dominio"
status: closed
updated: 2026-11-09
rf: RF-4, RF-5, RF-6
---

# Tracking: TASK-16 — normalización canónica de Strings y nulos en los VOs de dominio

> **Scope:** los value objects de `catalog/`, `customer/` y `provider/`, las entidades
> `Customer` y `Provider`, los DTO de aplicación de `customer/` y `provider/`, el caso de uso
> de sincronización de `provider/` y su controller, y los tests afectados.
> **Reference:** auditoría SOLID & DRY (TASK-16), ADR-007 (doble vía de construcción),
> ADR-050 (contrato HTTP 400/422), la skill `vo-construction` y la skill `tdd-strict`.
> **Out of scope:** el trimming de las columnas `char(N)` de Wingest, que sigue siendo
> responsabilidad de los mappers (ADR-007 §3.2); los VOs de `shared/`, `sales/` y `purchase/`.

## Objective

Que todo VO de dominio que envuelve un `String` normalice de forma defensiva en su fábrica
validada (`create(...)`), rechace `null`/blank con una excepción **semántica** de dominio (nunca
un `NullPointerException`/`IllegalArgumentException` crudo), y que el constructor canónico siga
siendo un passthrough vacío (sin validación ni normalización).

## Problem

### 1. Fábricas decorativas: `create(...)` que no validan nada

`CustomerCommercial.create(...)` y `ProviderCommercial.create(...)` no tienen ni una sola
comprobación. Son las dos rutas por las que el payload de Datom entra al dominio, de modo que un
campo obligatorio ausente llega al mapper de Wingest y revienta allí:

```java
// customer/.../infrastructure/erp/wingest/mapper/commercial/CommercialMapper.java
w.setTipfac(BillingTypeColumnTranslator.toColumn(commercial.billingType()));  // switch sobre null → NPE
w.setRiecon(commercial.creditRisk().amount());                                // desreferencia null → NPE
```

```java
// provider/.../infrastructure/erp/wingest/mapper/commercial/ProviderCommercialMapper.java
w.setEstiso(ProviderIsoStatusColumnTranslator.toColumn(commercial.isoStatus())); // switch sobre null → NPE
```

El `NullPointerException` escapa del caso de uso (que sólo captura `DomainException`) y llega al
controller como un **500**, no como el 422 que el contrato HTTP promete.

### 2. `Activity` pierde el orden de inserción que él mismo establish

```java
Set<String> checked = new LinkedHashSet<>(activities.size());
...
return new Activity(Set.copyOf(checked));   // Set.copyOf() NO conserva el orden
```

`Set.copyOf` devuelve un conjunto inmutable **sin orden garantizado**: el `LinkedHashSet` que se
construyó justo antes se tira. `CustomerIdentificationDto.from(...)` proyecta
`List.copyOf(id.activity().values())`, de modo que la lista de actividades que Datom recibe en la
respuesta tiene un orden no determinista.

### 3. `CreditRisk` compara por escala, no por valor

La fábrica normaliza a escala 2, pero el bypass (`new CreditRisk(...)`, la vía de rehidratación
desde Wingest) **no** normaliza. `BigDecimal.equals` es sensible a la escala, así que
`new CreditRisk(new BigDecimal("1500.5"))` no es igual a `CreditRisk.create(new BigDecimal("1500.50"))`
aunque representen el mismo importe. `purchase/.../MonetaryAmount` ya resuelve esto con
`compareTo` + `stripTrailingZeros()`.

### 4. `Customer` y `Provider` desreferencian una identificación que puede ser `null`

`equals`, `hashCode` y `toString` hacen `identification.code()` sin guarda. El constructor de
bypass (ADR-007 §3.1) tolera sub-VOs `null`, de modo que una instancia rehidratada sin
identificación lanza `NullPointerException` al compararse o al imprimirse. `catalog`'s
`Product.toString` ya es null-safe y sirve de referencia.

### 5. Un `country` nulo produce un 500

`CustomerIdentificationDto.toDomain()` y `CustomerAddressDto.toDomain()` hacen
`country.countryCode()` sin guarda. Un payload con `"country": null` produce un
`NullPointerException` → **500**, cuando el payload está mal formado y por ADR-050 §2.1 debe ser un
**400**.

### 6. Los enums de `provider` no tienen fábrica ni excepción de dominio

`ProviderType` e `IsoStatus` son enums planos: no hay `parse`, ni `findByValue`, ni excepción de
dominio. Un token desconocido revienta dentro de Jackson (`HttpMessageNotReadableException`), con
un 400 cuyo cuerpo es el `ProblemDetail` por defecto de Spring, no el `ErrorResponse` canónico.
`catalog`'s `ProductType` ya tiene el patrón correcto (`parse`/`findByValue` +
`InvalidProductTypeException`).

### 7. Fábricas con el nombre equivocado

`GroupCode.of(...)`, `Activity.of(...)` y `CreditRisk.of(...)` no siguen el nombre `create(...)` que
fijan ADR-007 y la skill `vo-construction`.

## Decisions

1. **La normalización vive en la fábrica validada.** El constructor canónico no recorta ni
   normaliza nunca (ADR-007 §3.2). La regla canónica es
   `raw == null ? null : raw.trim()` y, después, el rechazo del blank.

2. **El trimming de las columnas `char(N)` de Wingest no se mueve a los VOs.** Sigue en los
   mappers (ADR-007 §3.2).

3. **`Activity` conserva el orden de primera aparición** y almacena un conjunto inmutable y
   **ordenado** (`Collections.unmodifiableSet(new LinkedHashSet<>(...))`), no `Set.copyOf`.

4. **`CreditRisk` (y `ProviderType`/`IsoStatus`) usan igualdad numérica**, con `compareTo` y
   `hashCode` sobre `stripTrailingZeros()`, como `purchase/.../MonetaryAmount`.

5. **`CustomerCommercial.create(...)` exige los campos sin default en el ERP Externo**: `billingType`
   (columna `TIPFAC`), `creditRisk` (columna `RIECON`) y `currency` (columna `CODDIV`). Lanza
   `InvalidCustomerException` con el nombre del campo, igual que `CustomerIdentification.create`.

6. **`ProviderCommercial.create(...)` exige `isoStatus` (columna `ESTISO`) y `currency`
   (columna `CODDIV`)**. Lanza `InvalidProviderException` con el nombre del campo.

7. **`ProviderType` e `IsoStatus` siguen el patrón de `catalog`'s `ProductType`**: `parse(raw)`
   estricto y `findByValue(raw)` leniente, ambos con `trim()` + `toUpperCase(Locale.ROOT)`, y sus
   excepciones propias `InvalidProviderTypeException` / `InvalidIsoStatusException`, que extienden
   `MalformedPayloadException` (un token desconocido es un payload **malformado** → 400, ADR-050).

8. **`ProviderCommercialDto` lleva `providerType` e `isoStatus` como `String`** y los parsea en
   `toDomain()` con la fábrica de dominio. `from(commercial)` sigue emitiendo el **nombre de la
   constante**, así que la forma del JSON no cambia.

9. **El caso de uso de `provider` distingue `MalformedPayloadException` (400) de `DomainException`
   (422)**, y el controller mapea la nueva variante `ProviderSyncError.MalformedPayload` a un 400
   con el cuerpo `ErrorResponse` canónico. El status que Datom observa **no cambia** (hoy ya es
   400 por Jackson); lo que cambia es el cuerpo.

10. **`country` es obligatorio en el borde HTTP**: `@NotNull` en `CustomerIdentificationDto` y en
    `CustomerAddressDto`. El dominio sigue sin dependencias de framework; la guarda defensiva del
    `toDomain()` lanza `InvalidCustomerException` en vez de un NPE.

## Scope (autorizado)

**Se modifican:**

- `catalog/.../domain/valueobjects/Category.java`, `ProductName.java`
- `customer/.../domain/valueobjects/Activity.java`, `CreditRisk.java`, `CustomerCommercial.java`,
  `CustomerTypeName.java`, `GroupCode.java`
- `customer/.../domain/entities/Customer.java`
- `customer/.../application/dto/CustomerIdentificationDto.java`, `CustomerAddressDto.java`
- `provider/.../domain/valueobjects/ProviderType.java`, `IsoStatus.java`, `ProviderCommercial.java`
- `provider/.../domain/exception/InvalidProviderTypeException.java` (nuevo),
  `InvalidIsoStatusException.java` (nuevo)
- `provider/.../domain/entities/Provider.java`
- `provider/.../application/dto/ProviderCommercialDto.java`
- `provider/.../application/usecase/ProviderSyncError.java`, `SyncProviderUseCaseImpl.java`
- `provider/.../infrastructure/http/controller/ProviderController.java`
- los tests de los paquetes autorizados.

**Ampliación posterior (seguimiento del owner):** se autorizaron también
`customer/.../infrastructure/**` (el mapper `TipcliColumnResolver`), `customer/src/test/java/**` y
`provider/src/test/java/**` para **retirar los alias** `of(...)` y el constructor de compatibilidad
de `ProviderCommercialDto`, migrando sus puntos de llamada a las APIs canónicas.

**No se modifican:** `shared/`, `sales/`, `purchase/` ni `app/`.

## Checklist

- [ ] T-01 `Category.create` recorta y sigue rechazando null/blank
- [ ] T-02 `ProductName.create` recorta y sigue rechazando null/blank
- [ ] T-03 `CustomerTypeName.create` recorta y conserva la tolerancia a `null`
- [ ] T-04 `Activity.create` recorta, deduplica y conserva el orden de inserción
- [ ] T-05 `CustomerCommercial.create` exige `billingType`, `creditRisk` y `currency`
- [ ] T-06 `CreditRisk.create` con igualdad numérica y bypass sin normalizar
- [ ] T-07 `GroupCode.create` (antes `of`)
- [ ] T-08 `Customer.equals`/`hashCode`/`toString` null-safe
- [ ] T-09 `country` obligatorio (`@NotNull`) y `toDomain()` defensivo en los DTO de `customer`
- [ ] T-10 `ProviderType.parse` / `findByValue` + `InvalidProviderTypeException`
- [ ] T-11 `IsoStatus.parse` / `findByValue` + `InvalidIsoStatusException`
- [ ] T-12 `ProviderCommercial.create` exige `isoStatus` y `currency`
- [ ] T-13 `Provider.equals`/`hashCode`/`toString` null-safe
- [ ] T-14 `ProviderCommercialDto` con tokens `String` y parseo en el dominio
- [ ] T-15 `ProviderSyncError.MalformedPayload` → 400 con `ErrorResponse`
- [ ] T-16 Tests de los tres módulos en verde
- [ ] T-17 Alias `of(...)` de `Activity`, `CreditRisk` y `GroupCode` **retirados** y puntos de
  llamada migrados a `create(...)`
- [ ] T-18 Constructor de compatibilidad de `ProviderCommercialDto` **retirado** y puntos de
  llamada migrados al constructor `String`

## Acceptance criteria

1. `Category.create(" Electrónica ").value()` es `"Electrónica"`; el constructor canónico
   `new Category(" Electrónica ").value()` conserva los espacios.
2. `Activity.create(...)` recorta, deduplica y devuelve un `Set` **ordenado**.
3. `CreditRisk.create(new BigDecimal("1500.50"))` es igual a `new CreditRisk(new BigDecimal("1500.5"))`.
4. `CustomerCommercial.create(...)` con `currency == null` lanza `InvalidCustomerException("currency")`;
   `ProviderCommercial.create(...)` con `isoStatus == null` lanza `InvalidProviderException("isoStatus")`.
5. `new Customer(null, ...).toString()` no lanza; tampoco `equals` ni `hashCode`. Idem `Provider`.
6. `ProviderType.parse("provider")` devuelve `ProviderType.PROVIDER`;
   `ProviderType.parse("XYZ")` lanza `InvalidProviderTypeException`; `findByValue("XYZ")` devuelve vacío.
7. Un `providerType` desconocido produce **400** con el cuerpo `{"error":"validation", ...}`;
   un `isoStatus` desconocido, **400**; un payload válido, **200**.
8. Un `country` nulo en el payload de cliente se rechaza con **400** en el borde `@Valid`.
9. `./mvnw -pl catalog test`, `./mvnw -pl customer test` y `./mvnw -pl provider test` en verde.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl catalog test
./mvnw -pl customer test
./mvnw -pl provider test
```

## Progress

- [x] T-01 `Category.create` recorta y sigue rechazando null/blank
- [x] T-02 `ProductName.create` recorta y sigue rechazando null/blank
- [x] T-03 `CustomerTypeName.create` recorta y conserva la tolerancia a `null`
- [x] T-04 `Activity.create` recorta, deduplica y conserva el orden de inserción
- [x] T-05 `CustomerCommercial.create` exige `billingType`, `creditRisk` y `currency`
- [x] T-06 `CreditRisk.create` con igualdad numérica y bypass sin normalizar
- [x] T-07 `GroupCode.create` (antes `of`)
- [x] T-08 `Customer.equals`/`hashCode`/`toString` null-safe
- [x] T-09 `country` obligatorio (`@NotNull`) y `toDomain()` defensivo en los DTO de `customer`
- [x] T-10 `ProviderType.parse` / `findByValue` + `InvalidProviderTypeException`
- [x] T-11 `IsoStatus.parse` / `findByValue` + `InvalidIsoStatusException`
- [x] T-12 `ProviderCommercial.create` exige `isoStatus` y `currency`
- [x] T-13 `Provider.equals`/`hashCode`/`toString` null-safe
- [x] T-14 `ProviderCommercialDto` con tokens `String` y parseo en el dominio
- [x] T-15 `ProviderSyncError.MalformedPayload` → 400 con `ErrorResponse`
- [x] T-16 Tests de los tres módulos en verde
- [x] T-17 Alias `of(...)` de `Activity`, `CreditRisk` y `GroupCode` **retirados** y puntos de
  llamada migrados a `create(...)` (10 ficheros de `customer/`: 1 de producción + 9 de test)
- [x] T-18 Constructor de compatibilidad de `ProviderCommercialDto` **retirado** y punto de llamada
  migrado al constructor `String` (`ProviderDtoMapperTest`)

## Evidencia

### Campos exigidos por las fábricas decorativas

| VO | Campo exigido | Evidencia (columna de Wingest y mapper) |
|---|---|---|
| `CustomerCommercial` | `billingType` | `TIPFAC` (`nullable = false`) — `BillingTypeColumnTranslator.toColumn(...)` hace `switch` sobre el enum: un `null` revienta con NPE. Sin default en el camino de escritura. |
| `CustomerCommercial` | `creditRisk` | `RIECON` (`nullable = false`) — `CommercialMapper.toEntity` hace `commercial.creditRisk().amount()`: un `null` revienta con NPE. Sin default en el camino de escritura. |
| `CustomerCommercial` | `currency` | `CODDIV` — el DTO siempre resuelve la divisa (`null` → `EUR`), de modo que un `null` aquí es un error de programación, no una variante de negocio. Mandato explícito del owner. |
| `ProviderCommercial` | `isoStatus` | `ESTISO` (`NOT NULL`) — `ProviderIsoStatusColumnTranslator.toColumn(...)` hace `switch` sobre el enum: un `null` revienta con NPE. Sin default en el camino de escritura. |
| `ProviderCommercial` | `currency` | `CODDIV` — misma razón que en `customer`. |

Los campos **con** default en el ERP Externo siguen siendo opcionales: `customerType` (`TIPCLI`, derivado
de la actividad y del régimen de IVA), `agent` (`CODREP` = `NONE`), `transportType` y `shippingService`
(`TIPPOR` = `Portes Pagados`), y `providerType` (`ACREEDOR` = `false` ↔ `PROVIDER`).

### Status HTTP verificados

| Escenario | Status | Cuerpo | Test |
|---|---|---|---|
| `providerType` desconocido | **400** | `{"error":"validation","message":"Invalid providerType 'XYZ': unknown provider type"}` | `ProviderControllerTokenFlowTest.unknownProviderType_returns400` |
| `isoStatus` desconocido | **400** | `{"error":"validation","message":"Invalid isoStatus 'FOO': unknown iso status"}` | `ProviderControllerTokenFlowTest.unknownIsoStatus_returns400` |
| Payload de proveedor válido | **200** | el DTO rehidratado (`commercial.providerType = "PROVIDER"`, `commercial.isoStatus = "NONE"`) | `ProviderControllerTokenFlowTest.validPayload_returns200` |
| `country` nulo (fiscal o de dirección) | **400** | el `ProblemDetail` por defecto de Spring (el 400 de `@Valid`) | `CustomerCountryPresenceTest` (violación Bean Validation en `identification.country` / `billingAddress.country`) + verificación HTTP puntual sobre `CustomerControllerSyncTest` |

### Comandos

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl catalog test    # 145 tests, 0 fallos, 0 errores
./mvnw -pl customer test   # 506 tests, 0 fallos, 0 errores
./mvnw -pl provider test   # 478 tests, 0 fallos, 0 errores
./mvnw test                # reactor completo: 3326 tests, BUILD SUCCESS
```

### Ciclo TDD

- **catalog** — RED: `CategoryTest.create_trims_surrounding_spaces` y
  `ProductNameTest.create_trims_surrounding_spaces` fallaron (`expected "Router" but was " Router "`).
- **customer** — RED: 12 fallos + 4 errores (recorte de `Activity`, orden de inserción, igualdad numérica
  de `CreditRisk`, invariantes de `CustomerCommercial`, `country` obligatorio y null-safety de `Customer`).
- **provider** — RED verificado por mutación: al revertir el `parse` de `ProviderType`, las `require` de
  `ProviderCommercial`, la guarda null-safe de `Provider.equals` y el mapeo a 400 del controller,
  fallaron 6 tests + 3 errores.

## Desviaciones y deuda

1. **Alias `of(...)` en `Activity`, `CreditRisk` y `GroupCode` — RETIRADOS.** Una ampliación de las
   superficies autorizadas permitió migrar los diez ficheros que los usaban (uno de producción y nueve
   de test). Los tres value objects quedan con **una sola** fábrica validada, `create(...)`, y el
   constructor canónico como bypass (ADR-007 §3.1).
2. **Constructor de compatibilidad de `ProviderCommercialDto` — RETIRADO.** El record queda con un
   único constructor (los tokens como `String`); `ProviderDtoMapperTest` se migró al constructor
   `String`. La forma del JSON no cambia: `from(commercial)` sigue emitiendo el nombre de la constante.
3. **Test HTTP del `country` nulo en `customer`.** El directorio
   `customer/src/test/java/com/digalco/erp/customer/infrastructure/http/controller/` sigue fuera de las
   superficies autorizadas: el test permanente vive en `application/dto` (validación Bean Validation) y el
   status HTTP se verificó de forma puntual sobre el test de controller existente (400), sin dejar
   cambios en ese fichero.

### Puntos de llamada migrados

| Fichero | Llamadas migradas a `create(...)` |
|---|---|
| `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/commercial/TipcliColumnResolver.java` | `Activity.create(...)` × 6 |
| `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/identification/IdentificationMapperTest.java` | `Activity.create(...)` / `GroupCode.create(...)` × 5 |
| `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/identification/GroupCodeColumnTranslatorTest.java` | `GroupCode.create(...)` × 4 |
| `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/commercial/CommercialMapperTest.java` | `CreditRisk.create(...)` / `Activity.create(...)` × 4 |
| `customer/src/test/java/com/digalco/erp/customer/infrastructure/http/controller/CustomerControllerSyncTest.java` | `GroupCode.create(...)` / `CreditRisk.create(...)` × 2 (comentarios) |
| `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/testutil/CustomerMother.java` | `Activity.create(...)` / `CreditRisk.create(...)` × 2 |
| `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/commercial/TipcliColumnResolverTest.java` | `Activity.create(...)` × 1 |
| `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/address/CustomerAddressMapperTest.java` | `Activity.create(...)` × 1 |
| `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/CustomerObsintSerializerTest.java` | `Activity.create(...)` × 1 |
| `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/CustomerEntityMapperTest.java` | `Activity.create(...)` × 1 |
| `provider/src/test/java/com/digalco/erp/provider/application/mapper/ProviderDtoMapperTest.java` | `new ProviderCommercialDto("PROVIDER", "NONE", ...)` × 1 |

Barrido de todo el repositorio (los nueve módulos, incluidos `shared`, `sales`, `purchase` y `app`):

```
$ grep -rn "Activity\.of(\|CreditRisk\.of(\|GroupCode\.of(" --include="*.java" . | grep -v /target/
(sin resultados)
```

## Next step

1. Añadir el test HTTP del `country` nulo en
   `customer/src/test/java/com/digalco/erp/customer/infrastructure/http/controller/CustomerControllerSyncTest.java`.
2. Revisar con Datom el nuevo status 400 del payload de proveedor con token desconocido (el status no
   cambia; cambia el cuerpo, que pasa de `ProblemDetail` a `ErrorResponse`).

Sin commit: el trabajo queda en el working tree a la espera de la revisión y de la autorización explícita
del usuario para `git commit` (AGENTS.md §9).

