# Proposal: `null_values_in_custumer_entity_mapper`

> **Change name**: `null_values_in_custumer_entity_mapper` (typo preserved)
> **Status**: proposed
> **Date**: 2026-10-04
> **Phase**: proposal (entry of SDD pipeline)
> **Topic key (engram)**: `sdd/null_values_in_custumer_entity_mapper/proposal`

## 1. Summary (Spanish)

`CustomerEntityMapper.toDomain` deja hoy tres argumentos del agregado `Customer` hardcodeados a `null` (líneas 58, 59 y 61): `billingAddress`, `contact` y `notes`. El contrato HTTP ya expone esos tres campos como opcionales, por lo que Datom recibe siempre `null` en el read path. Los datos ESTÁN en la entidad JPA — todas las columnas existen (`address.CAL1/CAL2/CODPOS/POB/ESTADO/PAIS/CODPAIS`, `contact.TEL1/EMAIL/PERCON`, `othersFields.OBS`). El cambio añade la dirección inversa del mapeo (tres métodos `static toDomain(...)` / `resolveNotes(...)` en los sub-mappers existentes) y reemplaza los tres `null` literales en `CustomerEntityMapper.toDomain` por las llamadas correspondientes, sin tocar la forma del DTO, sin nuevo ADR, sin heurística de descomposición de `CAL1` / `PERCON`, y aplicando exclusivamente el camino de bypass canónico de ADR-007.

## 2. Why

`CustomerEntityMapper.toDomain` es el método central del read path del bridge (ADR-001 §2.2 — bridge stateless, JDBC contra Wingest). Hoy, cuando Datom consulta un cliente, el campo `billingAddress`, `contact` y `notes` llegan siempre como `null` en el `CustomerDto` HTTP — aunque esos datos viven en la entidad JPA y la sub-mapper `apply` ya los escribió. La consecuencia operacional es directa: la confrontación campo-a-campo que Datom hace antes de facturar (SPEC §"Synchronization Control") no puede detectar diferencias reales en dirección, contacto ni notas, porque la dirección inversa del mapeo no está implementada.

El problema es estrictamente del lado mapper. Los datos están ahí, las sub-mappers ya tienen el patrón inverso (`IdentificationMapper.toDomain`, `CommercialMapper.toDomain`, `PaymentMethodMapper.toDomain`, `OthersMapper.resolveRegistrationDate`). Faltan exactamente tres piezas simétricas: `AddressMapper.toDomain`, `ContactMapper.toDomain`, `OthersMapper.resolveNotes`. El resultado neto: tres líneas de wiring en el orquestador `CustomerEntityMapper.toDomain` reemplazan tres `null` literales. El cambio no toca el contrato REST, no introduce heurísticas de descomposición de `CAL1` (concat de tipo + nombre + número + piso + letra) ni de `PERCON` (concat de nombre + apellido), y reusa la proyección postal ya existente para resolver el país — exactamente como pide RF-4 (sincronización correcta de clientes) y el principio de "read path tolerante" de ADR-007 §3.7.

## 3. Scope

### In Scope

- Añadir `public static CustomerAddress toDomain(CustomerEntity entity, PostalCodeProjection projection)` en `customer/.../infrastructure/external/wingest/mapper/address/AddressMapper.java`.
- Añadir `public static CustomerContact toDomain(CustomerEntityContact contact)` en `customer/.../infrastructure/external/wingest/mapper/contact/ContactMapper.java`.
- Añadir `public static String resolveNotes(CustomerEntityOthersFields others)` en `customer/.../infrastructure/external/wingest/mapper/others/OthersMapper.java`.
- Reemplazar los tres `null` literales de `CustomerEntityMapper.toDomain` (argumentos 4, 5 y 7) por las llamadas a los tres métodos anteriores.
- Cobertura de tests nueva en `customer/src/test/.../CustomerEntityMapperTest.java` siguiendo el patrón `@Nested` ya establecido, en estricto TDD (red → green → refactor, una aserción por comportamiento, mocks sólo para dependencias externas, sin mockear el SUT).
- Reuso de `CountryColumnResolver.resolveCountry(entity, postalProjection)` sin cambios — ya devuelve el `Country` compuesto (alpha-2 + nombre) usando la proyección cuando existe, con fallback a `entity.address.pais` y código `ES` por defecto.
- Reuso del patrón bypass canónico de ADR-007 en todos los sub-VOs construidos (`new X(raw)` — los VOs no se validan en el read path).
- Para `PhoneNumber`: `prefix` queda `null` por diseño (ADR-011 §3.1 — el bridge no mantiene mapeo país-prefijo).
- Para `notes`: `obs = ""` (default DDL) se mapea a `null`, no a `""`, vía blank-check explícito.

### Out of Scope

- Cualquier cambio al `CustomerDto` o a los `*Dto`/`*Request` HTTP (la forma ya expone los campos; el contrato se ensancha naturalmente sin breaking change).
- Cualquier nuevo ADR. ADR-007 (two-path VO construction) y ADR-011 (Country + PhoneNumber split) cubren el cambio.
- Cualquier heurística de descomposición de `CAL1` en sub-VOs (`streetType`, `streetName`, `streetNumber`, `floor`, `apartment`) — el usuario decidió no descomponer; `CAL1` se mapea a `StreetName` (el sub-VO street-side más cercano disponible en `CustomerAddress`); los demás sub-VOs street-side quedan `null`.
- Cualquier heurística de descomposición de `PERCON` en `firstName` + `lastName` — el usuario decidió no descomponer; `PERCON` se mapea entero a `firstName` y `lastName` queda `null`.
- Cualquier mapa inverso `codpais` numérico → alpha-2 — el usuario confirmó que `CODPAIS` siempre vale `0` en Wingest; el código del país viene exclusivamente de la `PostalCodeProjection` vía `CountryColumnResolver.resolveCountry`.
- Cualquier cambio al factory validado `Customer.create(...)` ni a su constructor canónico bypass — el agregado ya tiene ambos caminos y el read path usa el bypass.
- Cualquier cambio a `CustomerEntity`, `CustomerEntityAddress`, `CustomerEntityContact`, `CustomerEntityOthersFields` (las columnas ya están bien).
- Cualquier cambio a `OthersMapper.resolveRegistrationDate` (ya existe y funciona).
- Cualquier cambio a `AddressMapper.apply`, `ContactMapper.apply`, `OthersMapper.apply` (write path intacto).

## 4. Approach

### 4.1 AddressMapper.toDomain

```java
public static CustomerAddress toDomain(CustomerEntity entity, PostalCodeProjection projection) {
    if (entity == null || entity.getAddress() == null) {
        return null;
    }
    CustomerEntityAddress w = entity.getAddress();
    return new CustomerAddress(
        null,                                                          // streetType — CAL1 is one-way concat (user decision 2)
        new StreetName(MappingUtils.nz(w.getCAL1())),                  // streetName — entire CAL1 string
        null,                                                          // streetNumber — derived from CAL1 only
        null,                                                          // floor — derived from CAL1 only
        null,                                                          // apartment — derived from CAL1 only
        new City(MappingUtils.nz(w.getCAL2())),                        // city — CAL2
        new PostalCode(MappingUtils.nz(w.getCODPOS())),                // postalCode — CODPOS
        new Province(projection != null
                ? MappingUtils.nz(projection.province())
                : MappingUtils.nz(w.getESTADO())),                     // province — projection || ESTADO
        CountryColumnResolver.resolveCountry(entity, projection)      // country — reuses existing resolver
    );
}
```

Punto de diseño menor: el usuario mencionó la firma `toDomain(CustomerEntityAddress, PostalCodeProjection)`. La propuesta recomienda pasar el `CustomerEntity` completo (no sólo el embeddable) para que `CountryColumnResolver.resolveCountry(entity, projection)` pueda aplicar su fallback a `entity.address.pais` cuando la proyección está ausente. Es la misma forma que ya usa `IdentificationMapper.toDomain(entity, projection)`; `entity.getAddress()` da el embeddable dentro del cuerpo. El bloque sobre `apply` no cambia.

### 4.2 ContactMapper.toDomain

```java
public static CustomerContact toDomain(CustomerEntityContact w) {
    if (w == null) {
        return null;
    }
    return new CustomerContact(
        new PhoneNumber(null, MappingUtils.nz(w.getTEL1())),          // prefix null per ADR-011 §3.1
        new Email(MappingUtils.nz(w.getEMAIL())),                      // bypass canonical — legacy tolerance
        new ContactPersonFirstName(MappingUtils.nz(w.getPERCON())),    // firstName — entire PERCON (user decision 3)
        null                                                           // lastName — not reconstructed
    );
}
```

### 4.3 OthersMapper.resolveNotes

```java
public static String resolveNotes(CustomerEntityOthersFields others) {
    if (others == null) {
        return null;
    }
    String obs = others.getObs();
    return (obs == null || obs.isBlank()) ? null : obs;                // user decision 4 — explicit blank-check, NOT nz()
}
```

### 4.4 Wiring — CustomerEntityMapper.toDomain

Las tres líneas del orquestador (líneas 58, 59, 61) cambian de `null` literal a la llamada correspondiente:

```java
return new Customer(
    IdentificationMapper.toDomain(entity, postalProjection),
    CommercialMapper.toDomain(entity.getCommercial()),
    PaymentMethodMapper.toDomain(entity.getPaymentMethod()),
    AddressMapper.toDomain(entity, postalProjection),                   // ← was null (L58)
    ContactMapper.toDomain(entity.getContact()),                        // ← was null (L59)
    OthersMapper.resolveRegistrationDate(entity.getOthersFields()),
    OthersMapper.resolveNotes(entity.getOthersFields()),                 // ← was null (L61)
    !entity.getOthersFields().isBloquear());
```

Las llamadas a `AddressMapper.toDomain`, `ContactMapper.toDomain` y `OthersMapper.resolveNotes` ya manejan `null` por sí mismas (entradas `null` → `null` salida, salvo `ContactMapper` que también tolera `null` en `w`).

### 4.5 TDD discipline (red → green → refactor)

Para cada uno de los tres sub-mappers, en el orden de `tdd-strict`:

1. **RED** — agregar un `@Nested ToDomain<Phase>` en `CustomerEntityMapperTest.java` con un test por comportamiento:
   - happy path (entidad con datos completos → VO construido con todos los sub-VOs no-null esperados);
   - `obs = ""` → `notes() == null` (decisión 4);
   - proyección ausente → fallback a `entity.address.estado` para province, fallback a `entity.address.pais` para country name;
   - descomposiciones no intentadas (CAL1 → StreetName only; PERCON → ContactPersonFirstName only; los demás sub-VOs quedan `null`).
2. **GREEN** — implementar el método `toDomain` / `resolveNotes` correspondiente. Sin extras.
3. **REFACTOR** — sólo si la duplicación entre sub-mappers lo pide; los nombres de método son lo bastante simétricos para no necesitar extracción.

## 5. Affected Areas

| Area | Impact | Description |
|------|--------|-------------|
| `customer/.../infrastructure/external/wingest/mapper/address/AddressMapper.java` | Modified | New `static toDomain(CustomerEntity, PostalCodeProjection)` |
| `customer/.../infrastructure/external/wingest/mapper/contact/ContactMapper.java` | Modified | New `static toDomain(CustomerEntityContact)` |
| `customer/.../infrastructure/external/wingest/mapper/others/OthersMapper.java` | Modified | New `static resolveNotes(CustomerEntityOthersFields)` |
| `customer/.../infrastructure/external/wingest/mapper/CustomerEntityMapper.java` | Modified | Replace 3 `null` args in `toDomain` (lines 58, 59, 61) |
| `customer/.../infrastructure/external/wingest/mapper/identification/CountryColumnResolver.java` | Reused as-is | `resolveCountry(entity, projection)` is the country source for the address |
| `customer/src/test/.../CustomerEntityMapperTest.java` | Modified | Add `@Nested ToDomainAddress`, `@Nested ToDomainContact`, `@Nested ToDomainNotes` |
| `customer/domain/valueobjects/CustomerAddress.java` | Reused as-is | Bypass canonical already accepts `null` sub-VOs |
| `customer/domain/valueobjects/CustomerContact.java` | Reused as-is | Bypass canonical already accepts `null` sub-VOs |
| `customer/domain/entities/Customer.java` | Reused as-is | Constructor bypass already accepts any combination |
| `shared/domain/valueobjects/Country.java` | Reused as-is | Bypass canonical already accepts `null` fields |
| `shared/domain/valueobjects/PhoneNumber.java` | Reused as-is | Already has nullable `prefix` (ADR-011 §2.2) |
| `shared/domain/valueobjects/Email.java` | Reused as-is | Bypass canonical for legacy tolerance |
| `shared/domain/valueobjects/{StreetName,City,PostalCode,Province,ContactPersonFirstName}.java` | Reused as-is | Bypass canonical per ADR-007 |

## 6. Decisions taken

1. **`CODPAIS` siempre vale `0` en Wingest — país desde la proyección.** El `Country.code` se resuelve vía `CountryColumnResolver.resolveCountry(entity, postalProjection)`, que ya usa la `PostalCodeProjection` cuando está disponible y cae a `entity.address.pais` (texto) + código `ES` por defecto. No se añade un helper `resolveCountryCode(int codpais)`; la exploración original lo proponía y el usuario lo retiró. Referencia: `explore.md` §"User decisions" punto 1 (líneas 125-133).

2. **`CAL1` no se descompone — se mapea entero a `StreetName`.** `CustomerAddress` no tiene un campo `Street`; el sub-VO street-side disponible más cercano es `StreetName`. `CAL1` → `new StreetName(MappingUtils.nz(entity.getCAL1()))`; `streetType`, `streetNumber`, `floor`, `apartment` quedan `null`. Razón: Wingest no es la fuente de verdad; el bridge nunca escribe de vuelta; descomponer heurísticamente sería con pérdida. Referencia: `explore.md` §"User decisions" punto 2 (líneas 136-144).

3. **`PERCON` no se descompone — se mapea entero a `firstName`.** `firstName = new ContactPersonFirstName(MappingUtils.nz(entity.getPERCON()))`; `lastName = null`. Misma razón que la decisión 2. Referencia: `explore.md` §"User decisions" punto 3 (líneas 147-151).

4. **`obs = ""` → `notes = null` (vía blank-check explícito, NO vía `MappingUtils.nz`).** `OthersMapper.resolveNotes` retorna `others.getObs()` sólo cuando es no-vacío; en otro caso retorna `null`. La diferencia semántica con `nz()` es deliberada: el default DDL `""` significa "no hay notas" en el dominio, no "notas vacías". Referencia: `explore.md` §"User decisions" punto 4 (líneas 154-160).

Decisiones de diseño derivadas (no requieren consulta al usuario):

- **Firma de `AddressMapper.toDomain`:** se recomienda `(CustomerEntity, PostalCodeProjection)` (entidad completa, no sólo el embeddable) para que `CountryColumnResolver.resolveCountry(entity, projection)` pueda aplicar el fallback a `entity.address.pais` cuando la proyección está ausente. Es la misma forma que ya usa `IdentificationMapper.toDomain`. Si el apply-phase prefiere la firma abreviada `(CustomerEntityAddress, PostalCodeProjection)`, el país se vuelve `null` cuando la proyección está ausente y se pierde la asimetría documentada en ADR-011 §5 — no recomendado.
- **Phone prefix siempre `null`:** alineado con ADR-011 §3.1 (el bridge no mantiene mapeo país-prefijo). `TEL1` se mapea verbatim al `subscriberNumber`. Si un día se quiere parsear el `+34 ` prefijo en read, es un nuevo cambio con su propia decisión.
- **Email vía bypass canonical (`new Email(raw)`):** legacy data puede tener formatos no-RFC; el bypass tolera, `Email.create(...)` rechazaría. Consistente con `RegistrationDate` future-timestamp tolerance (ADR-007 §3.7).

## 7. Acceptance criteria

- [ ] `CustomerEntityMapper.toDomain` ya no pasa `null` literal en los argumentos 4 (`billingAddress`), 5 (`contact`) ni 7 (`notes`).
- [ ] Para una entidad con todas las columnas de dirección pobladas (`CAL1`, `CAL2`, `CODPOS`, `ESTADO`, `PAIS`) y con `PostalCodeProjection` presente, `toDomain(...).billingAddress()` retorna no-null, con `streetName.value() == entity.address.CAL1`, `city.value() == entity.address.CAL2`, `postalCode.value() == entity.address.CODPOS`, `province.value() == projection.province()`, `country.code().value() == projection.countryCode()`, `country.name() == projection.country()`, y los sub-VOs `streetType`, `streetNumber`, `floor`, `apartment` todos `null`.
- [ ] Para una entidad con todas las columnas de dirección pobladas pero `PostalCodeProjection` ausente, `toDomain(...).billingAddress()` retorna no-null con `province.value() == entity.address.ESTADO` y `country.name() == entity.address.PAIS`, y `country.code().value() == "ES"` (default del resolver).
- [ ] Para una entidad con todas las columnas de contacto pobladas, `toDomain(...).contact()` retorna no-null, con `phone.prefix() == null`, `phone.subscriberNumber() == entity.contact.TEL1`, `email.value() == entity.contact.EMAIL`, `contactPersonFirstName.value() == entity.contact.PERCON` (cadena entera), `contactPersonLastName() == null`.
- [ ] Para una entidad con `othersFields.OBS = ""` (default DDL), `toDomain(...).notes() == null` (no `""`).
- [ ] Para una entidad con `othersFields.OBS = "Cliente VIP"`, `toDomain(...).notes() == "Cliente VIP"`.
- [ ] Para una entidad con `othersFields.OBS = null` (no debería ocurrir pero la rama debe ser tolerante), `toDomain(...).notes() == null`.
- [ ] Los tests existentes de `CustomerEntityMapperTest` que invocan `toDomain` siguen verdes sin modificación (no regresión en la suite actual — confirmado en `explore.md` §"Risks" punto 1: ningún test pin el `null` actual sobre los tres campos).
- [ ] `./mvnw -pl customer test` pasa completo.
- [ ] `./mvnw -pl customer verify` pasa completo (incluye el `CustomerEntityMappingIT`).
- [ ] **Lean-comment rule (USER REQUIREMENT):** ningún comentario nuevo en el código de producción (los tres sub-mappers + el orquestador) salvo que documente un invariante no obvio del propio código. Los VOs ya existentes conservan su Javadoc actual (no se modifica Javadoc existente; sólo se añade código que se autodocumenta por nombre). Verificación en code review: `git diff --stat` no aumenta líneas en secciones `//` o `/* */` salvo que el revisor apruebe un comentario de invariante.
- [ ] Ningún sub-VO se construye vía `X.create(...)` desde `AddressMapper.toDomain`, `ContactMapper.toDomain` u `OthersMapper.resolveNotes` — sólo bypass canónico (`new X(raw)`). Verificación: `grep -E '\.create\(' AddressMapper.java ContactMapper.java OthersMapper.java` (read path) retorna vacío.
- [ ] Ningún test mockea el SUT (`CustomerEntityMapper`, `AddressMapper`, `ContactMapper`, `OthersMapper`); sólo se mockean dependencias externas (ninguna en este caso — los sub-mappers son utilidades estáticas sin dependencias inyectadas, y los VOs son reales). Verificación: `grep -rn 'mock(' CustomerEntityMapperTest.java` no contiene los nombres de los SUT.

## 8. Risks

- **R1 — ADR drift.** Ningún ADR nuevo. El cambio se ampara bajo ADR-007 §3.7 (read path tolerante, bypass canónico) y ADR-011 §3.1 (prefix nullable, sin mapeo país-prefijo) + §5 (asimetría name/code source). Si en la fase apply alguien intenta añadir validación al canonical constructor, el scoring de `vo-construction` lo bloquea (test #1: two distinct factories, body empty). Probabilidad: baja. Mitigación: scoring del skill al cierre de la fase.

- **R2 — Regresión de tests existentes.** Los tests que asertan `null` sobre los tres campos son del DTO → Domain path (`CustomerMapperTest.java:505-535`), no del Entity → Domain (`CustomerEntityMapperTest`). El exploration lo confirmó con grep. Probabilidad: muy baja. Mitigación: el `./mvnw -pl customer verify` corre los dos archivos completos en el cierre.

- **R3 — Ensanchamiento del contrato REST.** `CustomerDto.billingAddress`, `customerDto.contact`, `customerDto.notes` pasan de "siempre null" a "poblados cuando hay datos". El contrato Swagger no fija nullability (los campos son `@Schema(description = "... opcional...")`) y los DTOs ya tienen la forma. Probabilidad: 0% — no es breaking. Mitigación: nota en la entrada de changelog / release notes para Datom.

- **R4 — Comentarios lean.** El usuario lo marcó como USER REQUIREMENT. Si el apply-phase añade un Javadoc redundante o comentarios narrativos, viola el requisito. Probabilidad: media (es fácil añadir un Javadoc "explicativo" sin pensarlo). Mitigación: criterio de aceptación explícito + code review enfocado en `git diff -- '*.java' | grep -E '^\+.*//' | grep -v 'ADR-007' | grep -v 'ADR-011'`.

- **R5 — Asimetría de firma en `AddressMapper.toDomain`.** La recomendación `(CustomerEntity, PostalCodeProjection)` difiere de la firma abreviada que el usuario mencionó en el brief. Si la fase apply usa la firma abreviada y no encuentra el fallback de país, el comportamiento de test falla. Probabilidad: baja. Mitigación: el apply-phase decide con la propuesta a la vista; el criterio de aceptación lo deja explícito.

## 9. Skill resolution

- **clean-architecture** — loaded via `paths-injected` (read de `skills/clean-architecture/SKILL.md`).
- **vo-construction** — loaded via `paths-injected` (read de `skills/vo-construction/SKILL.md`).
- **tdd-strict** — loaded via `paths-injected` (read de `skills/tdd-strict/SKILL.md`).

Las tres skills fueron leídas en disco desde la raíz del workspace (`/Users/apple/workspace/erp/skills/`), no a través del tool `skill()` (que no lista skills del proyecto en este runtime). Las secciones relevantes se aplicaron tal como están descritas arriba.

## 10. Artifact persisted

- **OpenSpec (authoritative):** `openspec/changes/null_values_in_custumer_entity_mapper/proposal.md` — este documento.
- **Engram (cross-session mirror):** observación guardada bajo el topic key `sdd/null_values_in_custumer_entity_mapper/proposal`, tipo `architecture`, proyecto `erp`, content siguiendo el formato `**What**/**Why**/**Where**/**Learned**`.

## 11. Next step

Listo para `sdd-spec`. La propuesta no tiene preguntas abiertas: las cuatro decisiones del usuario están tomadas y el cambio es no-arquitectónico. La fase de specs debe producir:
- 1 delta spec cubriendo la capacidad `customer-entity-mapper-read-path` (o equivalente), o
- 3 delta specs (uno por sub-mapper: `AddressMapper.toDomain`, `ContactMapper.toDomain`, `OthersMapper.resolveNotes` + wiring en `CustomerEntityMapper`),
con escenarios Given/When/Then que reflejen los criterios de aceptación §7.

El `sdd-apply` ejecutará el ciclo TDD rojo → verde → refactor por sub-mapper, en este orden: `OthersMapper.resolveNotes` (más simple, sin dependencias) → `ContactMapper.toDomain` → `AddressMapper.toDomain` (más complejo, depende de `CountryColumnResolver`) → wiring final en `CustomerEntityMapper.toDomain`.

## 12. Relevant files (for the next phase)

- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapper.java` (L50-63 — el orquestador con los tres `null`).
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/address/AddressMapper.java` (añadir `toDomain`).
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/contact/ContactMapper.java` (añadir `toDomain`).
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/others/OthersMapper.java` (añadir `resolveNotes`).
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/identification/CountryColumnResolver.java` (reusar `resolveCountry` tal cual).
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/mapper/CustomerEntityMapperTest.java` (añadir tres `@Nested` blocks: `ToDomainAddress`, `ToDomainContact`, `ToDomainNotes`).
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/external/wingest/entity/CustomerEntityMappingIT.java` (verificar que no se rompe — solo aserta `registrationDate` en L524 hoy).

## 13. Reference ADRs and skills

- **ADR-007** (`docs/architecture/adr/ADR-007-two-path-vo-construction.md`) — bypass canonical on read path (§3.1, §3.7).
- **ADR-011** (`docs/architecture/adr/ADR-011-country-and-phone-vo-split.md`) — Country as separate VO (§2.3, §5); nullable `PhoneNumber.prefix` (§2.2, §3.1).
- **ADR-009** (`docs/architecture/adr/ADR-009-politica-truncado-campos-sync-erp.md`) — no se introducen nuevos campos round-trip, no aplica.
- **ADR-005** (`docs/architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md`) — `CountryColumnResolver` y `PostalCodeProjection` siguen el patrón cross-ERP.
- **Skill `clean-architecture`** §3 (ports/adapters), §5 (reference-data projections) — la mapper ya está bien ubicada en `infrastructure/`.
- **Skill `vo-construction`** §1 (two-path), §2 (mapper owns trim/normalize, VO owns invariant), §3 (aggregate bypass), §4 (Country + PhoneNumber split).
- **Skill `tdd-strict`** — red → green → refactor; mocks only for external dependencies; one test per behavior named for the behavior.
