---
id: phase-6-contact-vos-and-dtos-null-safety
module: transversal
title: "Fase 6 — Contact VOs y DTOs null-safe (customer + provider)"
status: closed
updated: 2026-11-18
rf: RF-4, RF-5
---

# Feature: phase-6-contact-vos-and-dtos-null-safety

> **Fase 6b (2026-11-18)** — nombres de contacto anulables y simétricos.
> Amplía esta misma fase (mismo documento, mismo topic key
> `odd/phase-6-contact-vos-and-dtos-null-safety/tasks`) con el contrato de
> nombres nullable described en la sección
> [«Fase 6b — nombres de contacto anulables»](#fase-6b--nombres-de-contacto-anulables).

## Objective

Cerrar la última deuda de construcción de Value Objects: el saneamiento en el
mapeo de contactos de `customer` y `provider`. `ContactMapper` y
`ProviderContactMapper` siguen construyendo `PhoneNumber`, `Email` y
`ContactPersonFirstName` con `MappingUtils.nz(...)`, lo que instancia VOs con
`""` — un estado que sus propias factorías declaran inválido. La ausencia
debe viajar como `null`, y toda la cadena que la proyecta (DTOs, serialización)
debe tolerarla sin `NullPointerException`.

## Problem

| # | Incidencia | Síntoma | Ficheros |
|---|---|---|---|
| 45c | Deuda de Fase 5 (nz) | `new PhoneNumber(null, nz(tel1))`, `new Email(nz(email))`, `new ContactPersonFirstName(nz(percon))` → instancias con `""` | `customer/.../contact/ContactMapper`, `provider/.../contact/ProviderContactMapper` |
| 45d | Proyección NPE | `CustomerContactDto.from(...)` / `ProviderContactDto.from(...)` desreferencian `contact.phone()`, `contact.email()` y `contact.contactPersonFirstName()` sin guarda | `customer/.../application/dto/CustomerContactDto`, `provider/.../application/dto/ProviderContactDto` |
| 45e | Asimetría de módulo | `ProviderContactMapper.toEntity` guarda `contactPersonLastName == null`; `ContactMapper.toEntity` no | `customer/.../contact/ContactMapper` |

## Scope

### In scope

- `customer/.../wingest/mapper/contact/ContactMapper.java` — `toDomain` construye
  los VOs vía `MappingUtils.valueObjectOrNull(...)`; `toEntity` guarda el `null`
  de `contactPersonLastName` (paridad con `provider`).
- `provider/.../wingest/mapper/contact/ProviderContactMapper.java` — mismo patrón
  exacto que `customer`.
- `customer/.../application/dto/CustomerContactDto.java` — `from(Contact)`
  null-safe.
- `provider/.../application/dto/ProviderContactDto.java` — `from(Contact)`
  null-safe.
- `shared/.../infrastructure/erp/mapping/MappingUtils.java` — sólo el comentario
  del helper, para que describa las dos rutas de construcción (factoría
  validada o constructor bypass) sin cambiar su comportamiento.
- Tests de `customer` y `provider` que fijaban el `""` como resultado.

### Out of scope (explícito)

- **No** se tocan columnas, DDL ni el contrato de persistencia con Wingest: las
  columnas `TEL1` / `TEL2` / `EMAIL` / `PERCON` siguen siendo `NOT NULL` y
  `toEntity` sigue escribiendo los mismos valores.
- **No** cambia la ruta de escritura (DTO → dominio → ERP): los VOs de contacto
  llegan validados por `CustomerContactDto.toDomain()` /
  `ProviderContactDto.toDomain()`, así que la ausencia no puede llegar a
  `toEntity` (mismo criterio que la decisión 8 de Fase 5).
- **No** se endurece la validación del read path: un `EMAIL` legacy mal formado
  o un `TEL1` de más de 15 caracteres siguen cargando verbatim (ADR-007 §3.7).
- **No** se ejecuta Maven ni suites de test en esta sesión: valida el owner.

## Constraints

- JAVA_HOME: `/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home` (Java 25 LTS).
- Sin Lombok; sin `@Autowired` por campo; sin imports de `org.springframework.*`
  o `jakarta.persistence.*` en `domain/`.
- Los imports de `shared/` van en el bloque `com.digalco.erp.shared.*`.
- Sin Javadoc; sólo comentarios `//` que expliquen un *porqué* no evidente.
- Nada de Maven ni de ejecución de tests en esta sesión.

> **Fase 6b**: esta restricción se levanta. El owner autoriza
> `./mvnw -pl shared,customer,provider test` y `./mvnw test` (reactor) como
> verificación, y **sigue sin autorizar ningún commit** (AGENTS.md §9).

## Tasks

| ID | Task | Route | Status |
|---|---|---|---|
| T1 | `customer`/`provider`: mappers de contacto sin VO vacío | delegated (writer) | ✅ |
| T2 | `customer`/`provider`: DTOs null-safe | delegated (writer) | ✅ |
| T2b | customer/provider: guarda nula en la ruta de escritura (toEntity + obsint) | delegated (writer) | ✅ |
| T3 | Tests: adaptar los que fijan `""` y cubrir el comportamiento nuevo | delegated (writer) | ✅ |
| T4 | Compilación `javac` de los source sets tocados (sin Maven) | parent | ✅ |
| T5 | Verificación por el owner (`./mvnw -pl shared,customer,provider verify`) | owner | ✅ |
| T6 | Commit de la fase (Conventional Commits, sin atribución de IA) | owner | ✅ |

### Tasks de la fase 6b

| ID | Task | Route | Status |
|---|---|---|---|
| T7 | `shared/`: simetría de `ContactPersonFirstName` / `ContactPersonLastName` (R1) y `Contact.create` con nombres nulos independientes (R3, decisión 7) | delegated (writer) | ✅ |
| T8 | `shared/`: mapper de aplicación compartido `ContactDtoMapper` con la normalización del borde (R5, R6, decisión 8) | delegated (writer) | ✅ |
| T9 | `shared/`: `ContactNameFormatter` con los cuatro casos de nulidad/blanco (R7) | delegated (writer) | ✅ |
| T10 | `customer/` + `provider/`: DTOs de contacto sin `@NotBlank`, delegando la normalización en el mapper compartido (R4, R5, R6) | delegated (writer) | ✅ |
| T11 | Tests de `shared`, `customer` y `provider` para la fase 6b | delegated (writer) | ✅ |
| T12 | Verificación: `./mvnw -pl shared,customer,provider test` y `./mvnw test` (reactor completo) | parent | ✅ |
| T13 | Commit de la fase 6b (Conventional Commits, sin atribución de IA) | owner | ✅ |
| T14 | Deriva del contrato OpenAPI publicado (D1) + huecos de cobertura H1/H2/H3/H4 + trampa latente en `ProviderMother` (D3) | delegated (writer) | ✅ |
| T15 | Verificador independiente (read-only) sobre el diff de la fase 6b | delegated (verifier) | ✅ |

## Design decisions

1. **Ausencia = `null`, no instancia vacía.** Una columna nula o en blanco
   produce un componente de dominio `null`. El helper canónico es
   `MappingUtils.valueObjectOrNull(raw, factory)`: normaliza con `nullIfBlank` y
   sólo invoca la construcción si hay texto.
2. **El read path construye por la vía bypass, no por la factoría validada.**
   `Email.create(...)` exige la forma `local@dominio.tld` y
   `PhoneNumber.create(...)` exige ≤ 15 caracteres en el suscriptor, mientras
   que `TEL1` es `varchar(20)` y `EMAIL` puede contener valores legacy. Usar
   las factorías validadas convertiría filas históricas en un 500, justo lo que
   ADR-007 §3.7 prohíbe ("una fila legacy debe cargarse y mostrarse tal cual,
   no como un 500"). Por eso `valueObjectOrNull` recibe el constructor canónico
   (`Email::new`, `ContactPersonFirstName::new`, `v -> new PhoneNumber(null, v)`):
   la ausencia se decide en el helper, el texto entra verbatim. El skill
   `vo-construction` (diagnóstico 3) exige exactamente esto: el mapper
   Entity → Domain instancia con `new`, no con `X.create(...)`.
3. **Las proyecciones DTO pasan a ser null-safe.** `CustomerContactDto.from` y
   `ProviderContactDto.from` deben tolerar sub-VOs ausentes. Sin esto, el
   post-guardado de `WingestCustomerGateway.save(...)` / `WingestProviderGateway.save(...)`
   —que relee la fila y la vuelve a mapear— rompería con `NullPointerException`
   al serializar la respuesta.
4. **La escritura no se toca en valores.** `toEntity` sigue escribiendo
   `contact.phone().localNumber()`, `contact.email().value()` y
   `contact.contactPersonFirstName().value()`: el dominio que llega del DTO de
   Datom siempre pasa por `Contact.create(...)` sobre VOs validados. Sólo se
   añade la guarda de `contactPersonLastName` que ya tenía `provider`, para
   simetría entre módulos. En una ronda posterior de endurecimiento (T2b) la
   ruta de escritura se vuelve NPE-free: `toEntity` escribe exactamente los
   mismos valores para un contacto completo, y para un VO ausente escribe el
   default del DDL `''` — las columnas `NOT NULL` nunca reciben `null` y el
   mapper nunca lanza `NullPointerException`. El serializer de `obsint`
   escribe `''` para un VO de contacto ausente.
5. **`PhoneNumber` conserva su `prefix == null`.** El prefijo internacional no
   existe como columna en Wingest (ADR-011 §3.1): sigue cayendo a `null` en el
   read path, ahora dentro de un `PhoneNumber` que puede no existir.

## Fase 6b — nombres de contacto anulables

### Objetivo

Que la **ausencia** de un nombre de contacto se represente siempre con `null`
en el dominio, en los dos módulos que la tienen (`customer/` y `provider/`), y que el
nombre y el apellido sean **simétricos** entre sí y **opcionales** en el
contrato HTTP.

Contexto (medido el 2026-11-18 antes de escribir):

- `ContactPersonFirstName.create` rechazaba `null` **y** blank;
  `ContactPersonLastName.create` rechazaba sólo `null` y **aceptaba** el blank.
  La asimetría obligaba al DTO a inventar un apellido vacío.
- El DTO HTTP exigía `contactPersonFirstName` con `@NotBlank`, así que un
  contacto con sólo apellido (o sin nombres) era un 400.
- `ContactNameFormatter.format(first, last)` devolvía `""` cuando `first` era
  `null`, **descartando** el apellido: un contacto con sólo apellido se
  persistía como `PERCON = ""`.

### Reglas

| # | Regla |
|---|---|
| R1 | `ContactPersonFirstName.create` y `ContactPersonLastName.create` son **estrictamente simétricos**: `value == null \|\| value.isBlank()` → `InvalidNameException("contactPersonFirstName")` / `InvalidNameException("contactPersonLastName")` |
| R2 | El constructor canónico vacío se mantiene intacto como vía bypass del read path (ADR-007 §3.7, §8) |
| R3 | En `Contact`, `contactPersonFirstName` y `contactPersonLastName` pueden ser `null` **independientemente** (sólo nombre, sólo apellido, ambos o ninguno) |
| R4 | El contrato HTTP hace **opcionales** los dos nombres: se retira `@NotBlank` de `contactPersonFirstName` y `contactPersonLastName` no lleva constraint |
| R5 | El borde HTTP normaliza los nombres: `trim()` y, si el resultado es `null`, `""`, `"."` o `"-"`, se pasa como `null` (no se instancia el VO) |
| R6 | Si tras normalizar **todos** los componentes del `Contact` (teléfono, email, nombre, apellido) son `null`, `toDomain()` devuelve `null` (sin contacto) |
| R7 | `ContactNameFormatter.format(first, last)`: ambos presentes → `"<first> <last>"`; sólo `first` → `"<first>"`; sólo `last` → `"<last>"`; ambos ausentes/blancos → `""` |
| R8 | `PERCON` se sigue escribiendo con el default del DDL `''` cuando no hay nombre; las columnas y los caps no cambian (ADR-009, ADR-021) |
| R9 | No se crea `Contact.fullName()` ni se toca `sales/` o `purchase/` (el concepto de contacto no existe en los albaranes) |

### Decisiones de diseño de la fase 6b

6. **La simetría de los VOs es el contrato, no el DTO.** Al dejar de ser
   un valor de nombre válido, `create("")` pasa a ser un error de invariante y
   la ausencia se representa **sólo** con `null`. Un VO que contiene `""` es
   indistinguible de "no informado" y además rompe la escritura (una
   `PERCON = ""` se confunde con "no hay persona de contacto").

7. **`Contact.create` admite nombres nulos pero rechaza un VO con valor
   vacío.** Es la vía validada (DTO → dominio): si un `ContactPersonFirstName`
   presente contiene `""` o `null`, `Contact.create` lanza `InvalidNameException`
   con el nombre del campo. Así la invariante "el dominio nunca lleva un VO con
   string vacío" queda impuestos en el **único** punto que puede imponerla. El
   bypass `new Contact(...)` (read path) no valida nada y carga la fila
   verbatim, como manda ADR-007 §3.7.

8. **La normalización del borde vive en un sitio único.** `customer/` y
   `provider/` tienen DTOs de contacto estructuralmente idénticos, así que la
   normalización no se duplica: se extrae a un mapper de aplicación compartido
   en `shared/application/mapper/` (mismo precedente que `SyncErrorMessages` y
   que la unificación de los formatters de contacto de ADR-021 §2.4). El mapper
   compartido es el único dueño de: el `trim()`, la lista de placeholders
   (`""`, `"."`, `"-"`), la construcción de los sub-VOs y la decisión de
   devolver `null` cuando no queda nada. Los DTOs de cada módulo sólo delegan.

9. **El `trim()` y el `trim()` de los sub-VOs.** El recorte es tarea del mapper
   (ADR-007 §3.2), no del VO: `ContactPersonFirstName.create` guarda el valor
   tal cual tras el recorte que hace el mapper del borde.

10. **El `email` y el `teléfono` no se relajan.** Un email mal formado sigue
    siendo `InvalidEmailException` (422) y un teléfono sin número sigue siendo
    `InvalidPhoneNumberException` (422). Lo único que cambia es que la
    **ausencia** de email o de teléfono pasa a ser `null` en vez de una
    excepción.

11. **`ContactNameFormatter` no recorta.** Compone; el recorte ya está hecho
    en el borde. Lo que hace es tratar el blank como ausencia, de modo que un
    `PERCON` escrito desde un dominio con un VO vacío (sólo posible por bypass)
    nunca produce un espacio suelto.

### Alcance de la fase 6b

**In scope**

- `shared/.../domain/valueobjects/name/ContactPersonFirstName.java`,
  `ContactPersonLastName.java` — simetría R1.
- `shared/.../domain/valueobjects/contact/Contact.java` — R3, decisión 7.
- `shared/.../application/mapper/ContactDtoMapper.java` — **nuevo**, R5, R6.
- `shared/.../infrastructure/erp/wingest/mapping/ContactNameFormatter.java` — R7.
- `customer/.../application/dto/CustomerContactDto.java` — R4, R5, R6 (delegando).
- `provider/.../application/dto/ProviderContactDto.java` — R4, R5, R6 (delegando).
- Tests de `shared`, `customer` y `provider` que cubren lo anterior.

**Out of scope (explícito)**

- `sales/` y `purchase/`: no tienen concepto de contacto (verificado: cero
  coincidencias de `contact`/`PERCON` en sus `src/main` y `src/test`).
- El read path: `ContactColumnTranslator.toDomain` sigue poniendo el `PERCON`
  entero en `contactPersonFirstName` y `null` en el apellido (asimetría
  documentada en ADR-021 §"contacto read").
- Las columnas de Wingest, sus caps (`PERCON_MAX` 50 en `customer/`, 100 en
  `provider/`) y la política de truncado (ADR-009).
- `Contact.fullName()` (R9).

### Acceptance criteria de la fase 6b

| # | Criterio | Evidencia |
|---|---|---|
| 6 | Los dos VOs de nombre rechazan `null` y blank con el mismo criterio | `ContactPersonFirstNameTest`, `ContactPersonLastNameTest`, `ContactNameSymmetryTest` (la simetría se prueba con las MISMAS entradas contra las dos factorías) |
| 7 | `Contact.create` admite nombres nulos independientes y rechaza un VO presente con texto vacío | `ContactTest` (only-first / only-last / both / none + VO presente-y-vacío) |
| 8 | El contrato HTTP hace los dos nombres opcionales | `CustomerContactDtoTest.BeanValidationConstraints` y `ProviderContactDtoTest.BeanValidationConstraints` (conjunto de violaciones vacío con los dos nombres ausentes) |
| 9 | El borde normaliza `null` / `""` / `"."` / `"-"` a ausencia y recorta | `ContactDtoMapperTest` (16 casos de normalización) + `CustomerContactDtoTest` + `ProviderContactDtoTest` |
| 10 | Un contacto completamente vacío no produce un `Contact` vacío | `ContactDtoMapperTest` ("no contact at all") + `CustomerDtoTest` / `ProviderDtoTest` (contacto presente pero vacío → agregado con `contact() == null`) |
| 11 | La concatenación cubre los cuatro casos | `ContactNameFormatterTest` (ambos / sólo nombre / sólo apellido / ninguno + los dos casos de "no recorta") |
| 12 | `PERCON` se escribe con `''` sin nombre y los caps no cambian | `ContactColumnTranslatorTest`, `ContactMapperTest`, `ProviderContactMapperTest` (caps 50 / 100 intactos) |
| 13 | El contrato OpenAPI publicado a Datom no contradice el código | `docs/openapi/customer-sync-openapi.yaml` y `.json`: `CustomerContactDto` sin `required` y sin `minLength` en los dos nombres (verificado con `json.load` y `yaml.safe_load`) |
| 14 | No hay `Contact.fullName()` ni cambios en `sales/` / `purchase/` | `grep -rn "fullName" shared/src customer/src provider/src app/src` → 0; `git status --short sales purchase` → vacío |
| 15 | La suite completa del reactor sigue en verde | `./mvnw test` → BUILD SUCCESS (9 módulos) |

### Checks de la fase 6b

- [x] `./mvnw -pl shared,customer,provider test` → BUILD SUCCESS; shared 1222, customer 538,
      provider 507 tests, 0 failures / 0 errors.
- [x] `./mvnw test` (reactor completo) → BUILD SUCCESS en los 9 módulos
      (parent, test-support, shared, customer, provider, catalog, sales, purchase, app);
      0 failures / 0 errors.
- [x] Guards de arquitectura en verde: `ApplicationLayerDependencyTest` y
      `DomainFrameworkPurityTest` de `shared`, `customer` y `provider` — el
      nuevo `ContactDtoMapper` (capa `application/` de `shared/`) no importa
      ningún paquete de `infrastructure` ni ningún framework.
- [x] Verificador independiente (read-only) sobre el diff: **9/9 reglas HOLDS**
      (R1..R9), sin imports muertos, sin regresión en los demás llamadores
      (`CustomerMother`, `ProviderMother`, `Provider3366`, los mappers de
      contacto y el serializer de `obsint`).
- [x] Deriva D1 corregida: el contrato OpenAPI publicado a Datom ya no declara
      `contactPersonFirstName` como obligatorio ni con `minLength: 1`.
- [x] Huecos H1 (validación Bean del DTO de cliente), H2 (propagación al
      agregado), H3 (simetría de las factorías), H4 (el formateador no recorta)
      y D3 (trampa latente de `ProviderMother`) cerrados con tests.
- [x] `./mvnw -pl shared,customer,provider verify` (con los IT de Testcontainers
      contra SQL Server real) → BUILD SUCCESS: shared 1222 unit + 52 IT,
      customer 538 + 31 IT, provider 507 + 30 IT; 0 failures / 0 errors.

### Hallazgos: cerrados y abiertos

- **D2 — delta del contrato HTTP en `email` y `phoneNumber`: DECIDIDO Y
  CERRADO (2026-11-18).** Antes de esta fase, un `email` o un `phoneNumber`
  ausente en el payload lanzaba `InvalidEmailException` /
  `InvalidPhoneNumberException` (422). Ahora la ausencia es un valor ausente
  (`null`) y el payload se acepta (la columna `NOT NULL` se escribe con `''`),
  mientras que un **formato inválido** sigue siendo 422. El owner ha
  **confirmado explícitamente** que este es el comportamiento requerido: es
  además **imprescindible** para que R6 sea alcanzable (si `email` lanzara,
  nunca habría un contacto completamente vacío).
- **D5 — el read path reinterpreta el apellido como nombre: ABIERTO, fuera de
  alcance.** `ContactColumnTranslator.toDomain` mete el `PERCON` entero en
  `contactPersonFirstName` y deja el apellido en `null`. Con R3 en vigor, un
  contacto con sólo apellido se persiste como `PERCON = "Pérez"` y la
  **respuesta** de la sincronización lo devuelve como
  `contactPersonFirstName = "Pérez"`, `contactPersonLastName = null`.
  Asimetría preexistente y declarada fuera de alcance (ADR-021).
- **D3 — la vía bypass sigue siendo permisiva: ABIERTO,riesgo latente.**
  `new ContactPersonLastName("")` no lanza; sólo `Contact.create` (la vía
  validada) rechaza el VO con texto vacío. Cualquier helper futuro que mezcle
  bypass y `create` puede tropezar con la invariante.

## Acceptance criteria

| # | Criterio | Evidencia |
|---|---|---|
| 1 | Ningún mapper de contacto fabrica VOs con `""` | `grep -rn 'MappingUtils.nz' customer/src/main provider/src/main` → sin usos en construcción de VOs de contacto |
| 2 | Toda construcción de VO de contacto en el read path pasa por `valueObjectOrNull` | `ContactMapper.toDomain` / `ProviderContactMapper.toDomain` |
| 3 | `toDomain` con columnas en blanco devuelve VOs `null` | tests de `ContactMapperTest` / `ProviderContactMapperTest` |
| 4 | Los valores legacy verbatim siguen cargando | test `email carries the persisted value verbatim via bypass canonical` (verde) |
| 5 | DTOs null-safe | `CustomerContactDto.from` / `ProviderContactDto.from` sin `.value()` sin guarda |
| 6 | Sin cambios en la escritura ni en las columnas | `toEntity` sin cambio de valores; sin cambios de `@Column`; la ruta de escritura es NPE-free frente a VOs ausentes (escribe `''`, el default del DDL) y los valores persistidos de un contacto completo no cambian |

## Checks

- [x] `grep` de `MappingUtils.nz` en los mappers de contacto → 0 usos (los restantes
      son `nz` sobre `String` planos en formatters y resolvers de columna).
- [x] `grep` de `new PhoneNumber(null, MappingUtils.nz` / `new Email(MappingUtils.nz` → 0.
- [x] Revisión del diff: ningún cambio en entidades JPA ni en columnas; `toEntity`
      gana guardas nulas (mismos valores para un contacto completo) y el
      serializer de `obsint` escribe `''` para un VO ausente.
- [x] Compilación con `javac` (sin Maven), tras la ronda final: 225 fuentes
      `main` de `shared`+`customer`+`provider` → exit 0; 107 fuentes `test` de
      `customer`+`provider` → exit 0 (sólo el warning `unchecked` preexistente de
      `OthersMapperTest`).
- [ ] `./mvnw -pl shared,customer,provider verify` (owner) — pendiente.

## Progress

- 2026-10-23: documento creado antes de la primera escritura. La deuda que
  esta fase cierra estaba registrada en `odd/tasks/phase-5-sentinels-and-business-literals.md`
  → "Deuda observada (fuera de alcance)".
- 2026-10-23: T1–T3 implementados por el writer. `ContactMapper.toDomain` y
  `ProviderContactMapper.toDomain` construyen los VOs con
  `MappingUtils.valueObjectOrNull(...)` + constructor bypass canónico
  (ADR-007 §3.7); `ContactMapper.toEntity` gana la guarda de
  `contactPersonLastName` (paridad con `provider`); `CustomerContactDto.from` y
  `ProviderContactDto.from` proyectan sub-VOs ausentes a `null`; el comentario de
  `MappingUtils.valueObjectOrNull` describe las dos rutas de construcción. Los
  tests que fijaban `""` se sustituyen por los de ausencia (`null`), y se añade
  la cobertura null-safe de las proyecciones DTO. Compilación `javac` de los
  nueve ficheros tocados: exit 0, sin errores. Sin Maven, sin ejecución de
  suites: valida el owner (T5).
- 2026-10-23: ronda de endurecimiento de la ruta de escritura (T2b).
  `ContactMapper.toEntity` y `ProviderContactMapper.toEntity` guardan los VOs
  ausentes y escriben el default del DDL `''` en `TEL1` / `TEL2` / `EMAIL` /
  `PERCON` (columnas `NOT NULL`), con los mismos valores que antes para un
  contacto completo. `CustomerObsintSerializer.serialize` extrae el teléfono y
  el email del contacto de forma null-safe y escribe `''` cuando el VO está
  ausente, igual que ya hacía con un `contact` nulo. Tests nuevos: `''` en las
  columnas `NOT NULL` con VOs ausentes (customer y provider) y `obsint` con
  `fullname`/`email`/`phone` vacíos. Compilación `javac` de los once ficheros
  tocados: exit 0, sin errores. Sin Maven, sin ejecución de suites.
- 2026-10-23: handoff al owner. La implementación queda cerrada en el lado del
  agente (T1–T4 ✅); pendientes sólo T5 (verificación con Maven) y T6 (commit),
  ambos del owner. El agente no commitea ni ejecuta Maven.
- 2026-11-18: **fase 6b abierta** (rama `refactor/contact-nullable-names`). El
  documento se amplía con las reglas R1..R9 y las decisiones 6..11 antes de la
  primera escritura de código.
- 2026-11-18: T7–T11 implementados por un writer. `ContactPersonLastName.create`
  pasa a ser simétrico con `ContactPersonFirstName.create` (rechaza `null` y
  blank); `Contact.create` admite nombres nulos independientes y rechaza un VO
  presente con texto vacío; nace `shared/application/mapper/ContactDtoMapper.java`
  como único dueño de la normalización del borde (recorte, placeholders `.` y
  `-`, ausencia de email/teléfono y contacto completamente vacío → `null`);
  `ContactNameFormatter.format` cubre los cuatro casos de nulidad; los DTOs de
  cliente y proveedor pierden el `@NotBlank` del nombre y delegan la
  normalización. RED observado antes del GREEN en la suite de `shared`
  (12 fallos, 22 errores).
- 2026-11-18: T12 verificado por el padre — `./mvnw -pl shared,customer,provider
  test` → BUILD SUCCESS (shared 1222, customer 538, provider 507) y `./mvnw test`
  → BUILD SUCCESS en los 9 módulos. Sin IT de Testcontainers (`test`, no `verify`).
- 2026-11-18: T15 verificador independiente (read-only) sobre el diff: 9/9 reglas
  HOLDS con evidencia `file:line`; sin imports muertos ni regresiones en los
  demás llamadores. Reportó un hallazgo **MEDIUM** (D1) y tres huecos de
  cobertura (H1, H2, H3) más una trampa latente (D3).
- 2026-11-18: T14 cierra D1 (el contrato OpenAPI publicado a Datom ya no
  declara `contactPersonFirstName` como obligatorio ni con `minLength: 1`) y los
  huecos H1 (validación Bean del DTO de cliente), H2 (propagación del contacto
  vacío al agregado), H3 (simetría de las dos factorías), H4 (el formateador no
  recorta) y D3 (`ProviderMother` usa la factoría validada). Verificado con
  `json.load` y `yaml.safe_load`: ambos artefactos coinciden y `CustomerDto` /
  `CustomerPaymentMethodDto` quedan intactos.
- 2026-11-18: el owner decide y **confirma D2**: dentro de `contact`, un `email`
  o un `phoneNumber` ausente es un valor ausente (`null`, la columna `NOT NULL`
  se escribe con `''`) y un **formato inválido** sigue siendo 422. Es el
  comportamiento que exige R6.
- 2026-11-18: T5 cerrado de verdad — `./mvnw -pl shared,customer,provider verify`
  ejecutado con Docker: BUILD SUCCESS con los IT de Testcontainers contra
  SQL Server real (shared 1222 unit + 52 IT, customer 538 + 31 IT, provider
  507 + 30 IT; 0 failures / 0 errors).
- 2026-11-18: el owner commitea la producción y el contrato OpenAPI:
  `3b1bd273 refactor(contact): allow nullable contact fields and normalize Datom
  placeholders` (8 ficheros: los 5 de producción + `ContactDtoMapper.java` +
  los 2 artefactos OpenAPI). Quedan para el commit final los 13 ficheros de
  test (11 modificados + 2 nuevos) y los 2 de ODD.
- 2026-11-18: **fase cerrada**. `status: in-progress → closed` en este documento
  y en la fila de `odd/README.md`. T13 se cierra con el commit final de tests y
  ODD (el agente NO commitea, AGENTS.md §9).

## Next step

- **Fase cerrada.** El agente NO commitea (AGENTS.md §9): el owner hace el
  commit final con los 13 ficheros de test y los 2 de ODD (este documento y la
  fila de `odd/README.md`). T13 se cierra con ese mismo commit.
- **Reparto en commits**: ya está hecho — `3b1bd273` lleva la producción y el
  contrato OpenAPI; el commit final lleva los tests y la documentación ODD.
  Ningún commit lleva atribución de IA.
- **Abierto para una fase posterior** (fuera del alcance de esta): D5, el read
  path que reinterpreta el `PERCON` entero como `contactPersonFirstName` y deja
  el apellido en `null` (asimetría preexistente, ADR-021), y D3, la vía bypass
  que sigue siendo permisiva frente a la invariante de `Contact.create`.


## Relevant files

- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/contact/ContactMapper.java`
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/contact/ProviderContactMapper.java`
- `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerContactDto.java`
- `provider/src/main/java/com/digalco/erp/provider/application/dto/ProviderContactDto.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/mapping/MappingUtils.java`

### Ficheros de la fase 6b

- `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/name/ContactPersonLastName.java` — `create` simétrico con el nombre
- `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/contact/Contact.java` — nombres nulos independientes; rechaza el VO presente-y-vacío
- `shared/src/main/java/com/digalco/erp/shared/application/mapper/ContactDtoMapper.java` — **nuevo**: normalización del borde (trim, placeholders, ausencias, contacto vacío → `null`)
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/mapping/ContactNameFormatter.java` — los cuatro casos de nulidad/blanco
- `docs/openapi/customer-sync-openapi.yaml` y `docs/openapi/customer-sync-openapi.json` — contrato publicado a Datom (nombres ya no obligatorios)
- `shared/src/test/java/com/digalco/erp/shared/domain/valueobjects/name/ContactNameSymmetryTest.java` — **nuevo**: simetría de las dos factorías
- `shared/src/test/java/com/digalco/erp/shared/application/mapper/ContactDtoMapperTest.java` — **nuevo**: matriz de normalización del borde
