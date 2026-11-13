# ADR-061: Contrato de fechas en formato español (`dd-MM-yyyy`) en el borde REST

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-10 |
| **Alcance** | La serialización de fechas del contrato HTTP de los nueve endpoints del bridge: `shared/infrastructure/http/` (la política), los DTOs de `customer/`, `provider/`, `catalog/`, `sales/` y `purchase/`, y sus tests. **No toca** la conversión de fechas del lado ERP (`WingestDateTranslator`, ADR-021), ni las columnas físicas de Wingest, ni los value objects de dominio, ni el texto de las instantáneas de auditoría. |
| **Modifica** | No modifica ADR-001 a ADR-060. No modifica ADR-021 §2.6 (el traductor canónico de fechas **del lado ERP**). |
| **Decisiones relacionadas** | [ADR-021](./ADR-021-shared-wingest-mapping-utilities.md) §2.6 (`WingestDateTranslator`, lado ERP), [ADR-024](./ADR-024-english-only-codebase-language-convention.md), [ADR-050](./ADR-050-http-error-contract-standardization.md) (contrato HTTP de error), [ADR-058](./ADR-058-taxonomia-canonica-de-excepciones-y-contrato-http-global.md) (el `@RestControllerAdvice` global, precedente de una política HTTP global en `shared/`) |
| **Tracking** | [`odd/tasks/batch-07-final-cleanup-and-residual-debt.md`](../../../odd/tasks/batch-07-final-cleanup-and-residual-debt.md) — TASK-34 |

---

## 1. Contexto

### 1.1 El bridge habla para el mercado español

Este bridge es una integración **exclusiva para el mercado español** entre Datom y el ERP Wingest.
El formato contractual de intercambio de fechas no es una decisión de estilo: es el **formato
canónico del mercado**, y es el que Datom ya produce y consume. Fijar un formato distinto
sería inventar un dialecto que nadie más habla, y obligaría a las dos partes a traducir.

El formato canónico es:

| Tipo | Formato | Ejemplo |
|---|---|---|
| `LocalDate` | `dd-MM-yyyy` | `31-12-2024` |
| `LocalDateTime` | `dd-MM-yyyy HH:mm:ss` | `31-12-2024 15:30:00` |

### 1.2 El bridge hablaba tres convenciones de fecha a la vez

En el mismo contrato REST convivían tres formatos:

| Formato | Dónde | Tipo |
|---|---|---|
| `dd-MM-yyyy` | `sales` `SalesNoteDatesDto.issueDate/deliveryDate/orderDate`, `purchase` `PurchaseNoteRequest.issueDate`, `purchase` `AuditPurchaseNoteBatchRequest.startDate/endDate` | `LocalDate` |
| `dd-MM-yyyy HH:mm:ss` | `customer` `CustomerDto.registrationDate`, `provider` `ProviderDto.registrationDate` | `LocalDateTime` |
| `yyyy-MM-dd` (ISO, por defecto del framework) | las respuestas y peticiones de auditoría de `sales` y `purchase`: `SalesNoteAuditBatchRequestDto.from/to`, `SalesNoteAuditBatchResultDto.from/to`, `BatchAuditResponse.startDate/endDate`, `UnexpectedPurchaseNote.fecalb` | `LocalDate` |

El caso más vírgido era el **mismo endpoint**: `POST /api/purchase-notes/audit/batch` aceptaba
`startDate` en `dd-MM-yyyy` y respondía `startDate` en `yyyy-MM-dd`.

### 1.3 No había ninguna política global

No existía **ninguna** configuración de Jackson en el repositorio: ni `spring.jackson.*` en los
`application.yml`, ni un `ObjectMapper` bean, ni un `Jackson2ObjectMapperBuilderCustomizer`. El
único `ObjectMapper` de producción era una instancia privada de `LogSanitizer`. El formato
efectivo era, por tanto, **el que el framework eligiera por defecto** —y sólo se llegaba a él
porque cada DTO declaraba su propio `@JsonFormat`.

### 1.4 El lado REST no tenía traductor canónico

`WingestDateTranslator` (ADR-021 §2.6) es el traductor canónico de fechas del bridge, pero **sólo
lo usa la infraestructura ERP**: sus nueve puntos de llamada están en `infrastructure/erp/wingest/`.
Ninguna clase de `application/` ni de `infrastructure/http/` lo referencia. Esa es la raíz del
problema: la política de fechas del lado REST no tenía casa.

### 1.5 Y el formato de cable estaba en el dominio

`Date.FORMAT` (`"dd-MM-yyyy"`) y `DateTime.FORMAT` (`"dd-MM-yyyy HH:mm:ss"`) eran constantes
públicas de los **value objects de dominio** de `shared/`, usadas exclusivamente por las ocho
anotaciones `@JsonFormat`. Un VO de dominio no debe saber cómo se serializa por HTTP: el dominio
no tiene formato de cable.

---

## 2. Decisión

### 2.1 D1 — Una sola convención, y es la del mercado español

En todo el contrato REST del bridge:

| Tipo | Formato | Ejemplo |
|---|---|---|
| `LocalDate` | `dd-MM-yyyy` | `31-12-2024` |
| `LocalDateTime` | `dd-MM-yyyy HH:mm:ss` | `31-12-2024 15:30:00` |

La parte sub-segunda se **trunca**: el bridge no transmite precisión que el ERP no conserva.

### 2.2 D2 — La política vive en un único sitio

`shared/infrastructure/http/RestDateSerializationConfiguration` es un `@Configuration` que
registra un `JsonMapperBuilderCustomizer` (Spring Boot 4.1) sobre el `JsonMapper` de Jackson 3
con serializadores y deserializadores explícitos para `LocalDate` y `LocalDateTime`, con los
patrones `dd-MM-uuuu` y `dd-MM-uuuu HH:mm:ss` y `ResolverStyle.STRICT` —los mismos patrones que
usan los value objects de dominio, que así no dicen nada del cable y lo dicen todo del formato.

La política **no depende de un valor por defecto del framework**: el serializador por defecto de
Jackson 3 conserva la fracción de segundo de un `LocalDateTime`, y una política de contrato
publicado no puede depender de ese detalle.

### 2.3 D3 — Ningún DTO declara su propio formato de fecha

Los ocho `@JsonFormat` de fecha de `customer`, `provider`, `sales` y `purchase` se retiran, y con
ellos las constantes `Date.FORMAT` y `DateTime.FORMAT` de los value objects de dominio. El
`FORMATTER` privado de cada VO (`dd-MM-uuuu`) **no cambia**: es el formato **lado ERP**, y el
dominio no participa del contrato HTTP.

### 2.4 D4 — El único cambio de contrato es el de las fechas que no tenían formato

Seis de los ocho campos que declaraban `@JsonFormat` **conservan** el formato que ya tenían
(`dd-MM-yyyy` y `dd-MM-yyyy HH:mm:ss`): para Datom no hay cambio ninguno.

El cambio real está en las fechas que **no** declaraban nada y heredaban el defecto del
framework (ISO `yyyy-MM-dd`): las de los endpoints de auditoría de `sales` y `purchase`.

| Endpoint | Campo | Antes | Ahora |
|---|---|---|---|
| `POST /api/sales-notes/audit/batch` | `from`, `to` (petición y respuesta) | `2026-01-01` | `01-01-2026` |
| `POST /api/purchase-notes/audit/batch` | `startDate`, `endDate` (respuesta) | `2026-03-01` | `01-03-2026` |
| `POST /api/purchase-notes/audit/batch` | `unexpectedInErp[].FECALB` | `2026-03-05` | `05-03-2026` |

Un payload con un formato distinto del canónico se rechaza con **400** (`validation`, cuerpo
`ErrorResponse`), **no se convierte en silencio**: convertirlo sería inventar un valor que el
consumidor no envió.

### 2.5 D5 — El cable y el ERP son dos contratos distintos

El **texto de las instantáneas de auditoría** (`WingestDateTranslator.toSnapshotText`) y los
**valores de las columnas** que el motor de auditoría compara siguen siendo ISO: reflejan el
texto físico de las columnas de Wingest, no el contrato HTTP. Los dos contratos no se mezclan.

### 2.6 D6 — La política está protegida por un guard

`shared/src/test/java/com/digalco/erp/shared/infrastructure/http/RestDateSerializationGuardTest`
falla si vuelve a aparecer un `@JsonFormat` en las fuentes de producción de cualquiera de los
seis módulos, y comprueba contra el `JsonMapper` real de Spring que una `LocalDate` sale como
`31-12-2024`, una `LocalDateTime` como `31-12-2024 15:30:00`, que el formato canónico se **lee**,
y que los formatos ajenos (ISO) se rechazan.

Los `@WebMvcTest` de los cuatro módulos con fechas importan la configuración, de modo que los
slices ejercitan la misma política que la aplicación real.

---

## 3. Consecuencias

### Positivas

- Una sola convención en todo el contrato, y es la que el mercado ya usa: el consumidor no tiene
  que preguntar en qué endpoint está.
- La política tiene una casa y un guard: nadie puede reintroducir un `@JsonFormat` sin romper la
  build.
- El dominio deja de saber de formatos de cable.
- La ruptura de contrato queda acotada a las fechas de los endpoints de auditoría.

### Negativas / costes

- **Rompimiento de contrato con Datom en los endpoints de auditoría**: Datom debe enviar y
  recibir `dd-MM-yyyy` en las fechas del rango y de los hallazgos, donde hasta ahora enviaba y
  recibía ISO. Está anunciado en el README del repositorio.
- El guard test resuelve las raíces de los módulos desde el sistema de ficheros (caminando hacia
  arriba desde `user.dir` hasta encontrar los seis módulos): `shared/` no depende de los módulos
  de negocio, así que no puede alcanzar sus clases en tiempo de compilación.

### Neutras

- El lado ERP (`WingestDateTranslator`) no se toca: sigue siendo el traductor canónico de las
  columnas `datetime` de Wingest (ADR-021 §2.6).
- `sales` arrastra Jackson 2 de forma transitiva por springdoc. La aplicación sirve con Jackson 3;
  un `ObjectMapper` de Jackson 2 creado a mano en un test **no** sigue la política: por eso
  `SalesNoteDtoTest` usa ahora el `JsonMapper` de Jackson 3.

---

## 4. Trazabilidad

| Decisión | Implementación | Test |
|---|---|---|
| D1 — formato español único | `RestDateSerializationConfiguration` | `RestDateSerializationGuardTest` |
| D2 — política en un único sitio | `shared/infrastructure/http/RestDateSerializationConfiguration` | `RestDateSerializationGuardTest`, `app` (`ErpBridgeApplication`) |
| D3 — sin `@JsonFormat` en los DTOs | `CustomerDto`, `ProviderDto`, `SalesNoteDatesDto`, `PurchaseNoteRequest`, `AuditPurchaseNoteBatchRequest`; `Date.FORMAT` y `DateTime.FORMAT` eliminados | `RestDateSerializationGuardTest`, `CustomerControllerSyncTest`, `ProviderControllerSyncTest`, `SalesNoteDtoTest`, `SalesNoteSyncControllerTest`, `SalesNoteAuditControllerTest`, `PurchaseNoteSyncControllerTest`, `PurchaseNoteAuditControllerTest` |
| D4 — cambio de contrato acotado a la auditoría | README del repositorio | `SalesNoteAuditControllerTest`, `PurchaseNoteAuditControllerTest` |
| D5 — cable y ERP son contratos distintos | `WingestDateTranslator` (sin cambios) | `WingestDateTranslatorTest`, `SalesNoteAuditSnapshotMapperTest`, `PurchaseNoteAuditSnapshotMapperTest` |
| D6 — guard de la política | `RestDateSerializationGuardTest` | el propio guard |
