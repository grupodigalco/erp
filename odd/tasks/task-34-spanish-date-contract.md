---
id: task-34-spanish-date-contract
module: transversal
title: "Contrato de fechas en formato español (`dd-MM-yyyy`) único en el borde REST"
status: closed
updated: 2026-11-10
rf: RF-1, RF-2, RF-3, RF-4, RF-5, RF-6, RF-7, RF-8
---

# Tracking: TASK-34 — contrato de fechas en formato español único en el borde REST

> **Context:** el bridge es una integración **exclusiva para el mercado español** entre Datom y el
> ERP Wingest. El formato contractual de intercambio de fechas no es una decisión de estilo: es el
> **formato canónico del mercado**, y es el que Datom ya produce y consume. Este task fija ese
> formato en **un único sitio** y lo hace cumplir por la build.
>
> **Reference:** [ADR-061](../../docs/architecture/adr/ADR-061-contrato-fechas-en-formato-espanol-en-el-borde-rest.md)
> (la decisión), [ADR-021](../../docs/architecture/adr/ADR-021-shared-wingest-mapping-utilities.md)
> §2.6 (`WingestDateTranslator`, el traductor canónico **del lado ERP**, que no se toca),
> [ADR-050](../../docs/architecture/adr/ADR-050-http-error-contract-standardization.md) (contrato
> HTTP de error), [ADR-058](../../docs/architecture/adr/ADR-058-taxonomia-canonica-de-excepciones-y-contrato-http-global.md)
> (precedente de una política HTTP global en `shared/`), skills `swagger-contracts`, `tdd-strict`.
>
> **Out of scope:** el lado ERP del bridge (las columnas `datetime` de Wingest y el texto de las
> instantáneas de auditoría), los value objects de dominio (que conservan su `FORMATTER` privado) y
> el contrato de los endpoints que ya hablaban formato español.

## Objective

Que **todo el contrato REST del bridge hable un único formato de fecha**, y que ese formato sea el
**canónico del mercado español**: `dd-MM-yyyy` para una `LocalDate` y `dd-MM-yyyy HH:mm:ss` para
una `LocalDateTime`. La política vive en un único sitio, ningún DTO declara su propio formato, y
un guard test impide que vuelva a haberlo.

## Problem

### Tres convenciones de fecha convivían en el mismo contrato

| Formato | Dónde | Tipo |
|---|---|---|
| `dd-MM-yyyy` | `sales` `SalesNoteDatesDto.issueDate/deliveryDate/orderDate`, `purchase` `PurchaseNoteRequest.issueDate`, `purchase` `AuditPurchaseNoteBatchRequest.startDate/endDate` | `LocalDate` |
| `dd-MM-yyyy HH:mm:ss` | `customer` `CustomerDto.registrationDate`, `provider` `ProviderDto.registrationDate` | `LocalDateTime` |
| `yyyy-MM-dd` (ISO, por defecto del framework) | las peticiones y respuestas de auditoría de `sales` y `purchase` | `LocalDate` |

El caso más vírgido era el **mismo endpoint**: `POST /api/purchase-notes/audit/batch` aceptaba
`startDate` en `dd-MM-yyyy` y respondía `startDate` en `yyyy-MM-dd`.

### No había ninguna política global

No existía ninguna configuración de Jackson en el repositorio: ni `spring.jackson.*` en los
`application.yml`, ni un `ObjectMapper` bean, ni un `Jackson2ObjectMapperBuilderCustomizer`. El
único `ObjectMapper` de producción era una instancia privada de `LogSanitizer`. El formato
efectivo era el que el framework eligiera por defecto, y sólo se llegaba a él porque cada DTO
declaraba su propio `@JsonFormat`.

### El lado REST no tenía traductor canónico

`WingestDateTranslator` (ADR-021 §2.6) sólo lo usa la infraestructura ERP: sus nueve puntos de
llamada están en `infrastructure/erp/wingest/`. Ninguna clase de `application/` ni de
`infrastructure/http/` lo referencia. Ésa es la raíz del problema.

### Y el formato de cable estaba en el dominio

`Date.FORMAT` y `DateTime.FORMAT` eran constantes públicas de los **value objects de dominio** de
`shared/`, usadas sólo por las ocho anotaciones `@JsonFormat`. Un VO de dominio no debe saber
cómo se serializa por HTTP.

## Scope

| Área tocada | Ruta |
|---|---|
| `shared/infrastructure/http/RestDateSerializationConfiguration` — la política | parent |
| `shared/src/test/.../http/RestDateSerializationGuardTest` — el guard | parent |
| DTOs de `customer`, `provider`, `sales` y `purchase` — ejemplos y descripciones `@Schema` | delegada directa |
| Tests de `customer`, `provider`, `sales` y `purchase` — payloads y aserciones | delegada directa |
| ADR-061 (nueva) y las filas del índice, `AGENTS.md` y `README.md` | parent |

## Checklist

- [x] T-01 Existe `RestDateSerializationConfiguration` con una política única: `dd-MM-uuuu` y
      `dd-MM-uuuu HH:mm:ss` con `ResolverStyle.STRICT`, serializadores **y** deserializadores
      explícitos
- [x] T-02 Retirados los ocho `@JsonFormat` de fecha de `customer`, `provider`, `sales` y
      `purchase`, y con ellos las constantes `Date.FORMAT` y `DateTime.FORMAT` de los VOs de
      dominio
- [x] T-03 Los cuatro `@WebMvcTest` con fechas importan la configuración, de modo que los slices
      ejercitan la política real
- [x] T-04 Guard test: falla si vuelve a aparecer un `@JsonFormat` en las fuentes de producción
      de los seis módulos
- [x] T-05 Guard test: comprueba contra el `JsonMapper` real de Spring que `31-12-2024` sale,
      que `31-12-2024 15:30:00` sale, que el canónico se lee y que los formatos ajenos se
      rechazan
- [x] T-06 Actualizados los ejemplos y las descripciones `@Schema` de los diez DTOs afectados
- [x] T-07 Actualizados los payloads y las aserciones de los nueve ficheros de test afectados
- [x] T-08 ADR-061 redactada con la decisión canónica del proyecto
- [x] T-09 Aviso del cambio de contrato publicado en el `README.md`
- [x] T-10 `./mvnw test` en verde en los nueve módulos

## Verification

- `./mvnw -o test` → **BUILD SUCCESS** en los nueve módulos.
- Guard test: 6 tests en verde (`RestDateSerializationGuardTest`).
- `grep -rn "2026-01-01\|2026-01-31\|2026-03-01\|2026-03-05\|2026-03-31\|2026-01-10\|2026-01-15\|2026-01-20\|2024-01-15T09:30:00" --include="*.java" customer provider sales purchase`
  → los únicos restos son valores **del lado ERP** (el texto de las instantáneas de auditoría, que
  refleja las columnas físicas de Wingest) y el payload deliberadamente rechazado por el test de
  formato no canónico.

## Outcome

**Qué se cerró:** el borde REST del bridge habla **una sola** convención de fecha, y es la del
mercado español.

**La política.** `shared/infrastructure/http/RestDateSerializationConfiguration` es un
`@Configuration` que registra un `JsonMapperBuilderCustomizer` (Spring Boot 4.1) sobre el
`JsonMapper` de Jackson 3, con serializadores y deserializadores explícitos para `LocalDate`
(`dd-MM-uuuu`) y `LocalDateTime` (`dd-MM-uuuu HH:mm:ss`), ambos con `ResolverStyle.STRICT` — los
mismos patrones que usan los VOs de dominio, que así no dicen nada del cable y lo dicen todo del
formato. La política **no depende de un valor por defecto del framework**: el serializador por
defecto de Jackson 3 conserva la fracción de segundo de un `LocalDateTime`.

**El guard.** `RestDateSerializationGuardTest` (6 tests) falla si un `@JsonFormat` reaparece en
las fuentes de producción de cualquiera de los seis módulos, y comprueba contra el mapper real de
Spring que una `LocalDate` sale como `31-12-2024`, una `LocalDateTime` como `31-12-2024 15:30:00`,
que el canónico se lee y que los formatos ajenos (ISO) se rechazan.

**Los ocho `@JsonFormat` y las dos constantes de dominio** se retiraron. El `FORMATTER` privado de
cada VO (`dd-MM-uuuu`) **no cambia**: es el formato del lado ERP.

**Los ejemplos OpenAPI** de los diez DTOs afectados muestran ahora el formato canónico.

**Lo que NO cambia:** el texto de las instantáneas de auditoría
(`WingestDateTranslator.toSnapshotText`) y los valores de las columnas que el motor de auditoría
compara siguen siendo ISO: reflejan el texto físico de las columnas de Wingest, no el contrato
HTTP. El cable y el ERP son dos contratos distintos (ADR-061 §2.5).

**Cambio de contrato publicado (rompe con Datom, y sólo en las fechas de auditoría):** los seis de
los ocho campos que ya declaraban `@JsonFormat` **conservan** el formato que tenían, así que para
Datom no hay cambio ninguno. El cambio real está en las fechas que no declaraban nada y
heredaban el defecto del framework (ISO): las de los endpoints de auditoría.

| Endpoint | Campo | Antes | Ahora |
|---|---|---|---|
| `POST /api/sales-notes/audit/batch` | `from`, `to` (petición y respuesta) | `2026-01-01` | `01-01-2026` |
| `POST /api/purchase-notes/audit/batch` | `startDate`, `endDate` (respuesta) | `2026-03-01` | `01-03-2026` |
| `POST /api/purchase-notes/audit/batch` | `unexpectedInErp[].FECALB` | `2026-03-05` | `05-03-2026` |

Un payload con un formato distinto del canónico se rechaza con **400** (`validation`); nunca se
convierte en silencio.

## Deuda

1. **La migración del cliente Datom** en las fechas de los endpoints de auditoría es trabajo de
   Datom, no del bridge: el bridge ya responde 400 a los payloads con otro formato. El aviso está
   publicado en el README raíz (TASK-39). **Pendiente del consumidor.**
2. El guard test resuelve las raíces de los módulos desde el sistema de ficheros (caminando hacia
   arriba desde `user.dir` hasta encontrar los seis módulos): `shared/` no depende de los módulos
   de negocio, así que no puede alcanzar sus clases en tiempo de compilación.
3. `sales` arrastra Jackson 2 de forma transitiva por springdoc: el bridge sirve con Jackson 3.
   Un `ObjectMapper` de Jackson 2 creado a mano en un test **no** sigue la política; el único caso
   (`SalesNoteDtoTest`) se corrigió, pero la dependencia sigue ahí.
