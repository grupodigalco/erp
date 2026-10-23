---
id: phase-6-contact-vos-and-dtos-null-safety
module: transversal
title: "Fase 6 — Contact VOs y DTOs null-safe (customer + provider)"
status: in-progress
updated: 2026-10-23
rf: RF-4, RF-5
---

# Feature: phase-6-contact-vos-and-dtos-null-safety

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

## Tasks

| ID | Task | Route | Status |
|---|---|---|---|
| T1 | `customer`/`provider`: mappers de contacto sin VO vacío | delegated (writer) | ✅ |
| T2 | `customer`/`provider`: DTOs null-safe | delegated (writer) | ✅ |
| T2b | customer/provider: guarda nula en la ruta de escritura (toEntity + obsint) | delegated (writer) | ✅ |
| T3 | Tests: adaptar los que fijan `""` y cubrir el comportamiento nuevo | delegated (writer) | ✅ |
| T4 | Compilación `javac` de los source sets tocados (sin Maven) | parent | ✅ |
| T5 | Verificación por el owner (`./mvnw -pl shared,customer,provider verify`) | owner | ⬜ |
| T6 | Commit de la fase (Conventional Commits, sin atribución de IA) | owner | ⬜ |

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

## Next step

- El agente NO commitea (AGENTS.md §9): el owner verifica (`./mvnw -pl shared,customer,provider verify`)
  y hace el commit. Alcance del commit: los 12 ficheros modificados + este documento
  de feature + la fila del índice en `odd/README.md`.
- Al cerrar la fase, `status: in-progress → closed` en este documento y en la fila
  correspondiente de `odd/README.md`.

## Relevant files

- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/contact/ContactMapper.java`
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/contact/ProviderContactMapper.java`
- `customer/src/main/java/com/digalco/erp/customer/application/dto/CustomerContactDto.java`
- `provider/src/main/java/com/digalco/erp/provider/application/dto/ProviderContactDto.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/mapping/MappingUtils.java`
