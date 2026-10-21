# ADR-008: Naming Convention for ERP Integration Ports and Adapters

## Metadata

| Campo | Valor |
|---|---|
| **Estado** | Aceptado |
| **Fecha** | 2026-09-30 |
| **Alcance** | RF-1 a RF-8 (todos los módulos de negocio) + cross-module (`shared/`) |
| **Decisiones relacionadas** | ADR-004 §7.2 (deuda cerrada), ADR-005 (convención cross-module), ADR-001 §2.3, [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md) (selector global `erp.adapter` — sustituye la forma de la clave fijada en §2.3) |

---

## 1. Contexto

ADR-004 §7.2 cerró el debate sobre el renombrado del puerto `ExternalCustomerRepository` como una **decisión diferida** ("no urge; se discute cuando se aborde el primer adaptador real"). El primer adaptador real (`WingestCustomerGateway`, antes `WingestCustomerRepository`) ya está implementado en la rama actual y la deuda toca ahora.

Mientras tanto, en `shared/` se introdujo un **tercer estilo** de nombres (`ExternalPostalCodeQuery` + `WingestPostCodeQueryAdapter`) con la lógica de "Query" porque las dos lookups son proyecciones de datos de referencia, no agregados. Esa convención cohabita con la del puerto de customer (`External*Repository` + `Wingest*Repository`) sin haber sido reconciliada.

El debate que aquí se cierra tiene tres dimensiones:

1. **Semántica del sufijo**. `Repository` en DDD/Clean Architecture es un concepto de **dominio** que abstrae persistencia de agregados. Estos puertos son **puertas hacia un ERP externo**; nunca persistimos nada del bridge, sólo sincronizamos hacia un sistema que es la fuente de verdad. `Repository` miente aquí. `Gateway` es el término hexagonal canónico para "puerta hacia un sistema externo".
2. **Prefijo del puerto**. `External` aporta sólo si la oposición dentro/fuera la marca una capa. Aquí ya estamos bajo `infrastructure/external/`; el prefijo en el nombre del puerto es ruido. `Erp` es directo.
3. **Prefijo del adaptador**. `Wingest` y `Sqlpyme` viven en el paquete y se repiten en la clase; el vendor es **parte** del nombre del adaptador. No se duplica como prefijo del puerto.

## 2. Decisión

Se adopta la convención **`Erp<Capability>Gateway`** para puertos y **`<Vendor><Capability>Gateway`** para adaptadores, en todo el repo:

| Tipo | Patrón | Ejemplos |
|---|---|---|
| Puerto | `Erp<Capability>Gateway` | `ErpCustomerGateway`, `ErpPostalCodeGateway`, `ErpPaymentMethodGateway` |
| Adaptador | `<Vendor><Capability>Gateway` | `WingestCustomerGateway`, `WingestPostalCodeGateway`, `WingestPaymentMethodGateway` |

Donde:

- **`<Capability>`** es el concepto de dominio que el puerto expone (`Customer`, `PostalCode`, `PaymentMethod`). No es el nombre técnico (`Query`, `Repository`, `Adapter`) — ésos son detalles de implementación.
- **`<Vendor>`** es el ERP concreto que el adaptador implementa (`Wingest`, `Sqlpyme`). Vive sólo en el nombre del adaptador; el puerto es vendor-agnostic.
- **Paquete físico**: `infrastructure/external/<vendor>/<capability>/gateway/` (sustituye a `repository/` como carpeta, aunque el contenido físico del paquete puede conservarse para minimizar el churn — ver §6).

### 2.1. Aplicación a `shared/`

Los dos puertos cross-module (`ExternalPostalCodeQuery` y `ExternalPaymentMethodQuery`) y sus adaptadores Wingest se renombran al mismo patrón. La forma física del paquete `repository/` puede conservarse (§6) porque la carpeta es un detalle de implementación — el nombre de la clase es lo que el lector ve en los imports.

### 2.2. Sustituye a la §7.2 de ADR-004

ADR-004 §7.2 ("Renombrado del puerto — **no urge**") queda **resuelta** por este ADR. El primer adaptador real ya está en producción; el renombrado se aborda ahora.

### 2.3. Nombre de la propiedad de selección del adaptador

> **Sustituido en cuanto a la forma de la clave por
> [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md)**: la forma
> `erp.<module>.adapter` queda reemplazada por el selector global único
> `erp.adapter` (una sola clave para todos los módulos y todas las
> capacidades). El texto original de esta sección se conserva por
> trazabilidad histórica.

`erp.<module>.external.adapter` se acorta a `erp.<module>.adapter` (ejemplo: `erp.customer.adapter=wingest`). La preposición `external` ya se sobreentiende por estar bajo `infrastructure/external/`.

**Estado vigente (ADR-018)**: la propiedad se llama `erp.adapter` y su
valor es la clave del vendor (`wingest`, `sqlpyme`). Este ADR sigue
vigente en lo que le corresponde —la **convención de nombres** de puertos y
adaptadores (`Erp<Capability>Gateway` / `<Vendor><Capability>Gateway`)—;
lo que cambia es únicamente la **clave de configuración** que el wiring
consulta. ADR-018 §3.2 recoge el coste de esa decisión (se pierde la
granularidad por módulo) y su modo de fallo (vendor desconocido ⇒ el
contexto no arranca).

## 3. Consecuencias

### 3.1. Positivas

- **Lectura honesta**: `WingestCustomerGateway implements ErpCustomerGateway` comunica exactamente qué hace la clase — integra un caso de uso de customer con un ERP externo (Wingest). `WingestCustomerRepository implements ExternalCustomerRepository` sugería erróneamente que estamos persistiendo un agregado de dominio.
- **Hexagonal correcto**: el vocabulario `Gateway` es estándar en arquitectura hexagonal para designar puertos hacia sistemas externos (Alistair Cockburn, Vaughn Vernon). El repo deja de inventar términos.
- **Una sola convención en todo el repo**: tras este ADR, `customer/`, `provider/`, `catalog/`, `sales/`, `purchasing/` y `shared/` comparten el mismo patrón. Un módulo nuevo hereda el patrón y no se discute.
- **Diff revisable**: el renombrado es mecánico — un IDE lo aplica en segundos. La revisión de este cambio valida que NO se haya escapado una referencia a los nombres viejos.

### 3.2. Negativas

- **Más churn del ya realizado**: este ADR fuerza un segundo pase de renombrado sobre `shared/` (que ya había elegido `Query`/`QueryAdapter`). El coste es ~24 archivos tocados; mitigado por la verificación mecánica (`grep` + `mvn test`).
- **Nombre de paquete físico**: la carpeta `repository/` no cambia (sólo el contenido se renombra). Si en el futuro alguien migra la carpeta a `gateway/`, debe coordinar con los tests que abren el `.java` por ruta (`adapterNeverComposesSql` en `WingestPostalCodeGatewayTest`). Se documenta en §6.

## 4. Cambios concretos

| Acción | Archivo |
|---|---|
| Renombrado | `customer/application/ports/ExternalCustomerRepository.java` → `ErpCustomerGateway.java` |
| Renombrado | `customer/infrastructure/external/wingest/adapter/WingestCustomerRepository.java` → `WingestCustomerGateway.java` |
| Renombrado | `shared/application/ports/ExternalPostalCodeQuery.java` → `ErpPostalCodeGateway.java` |
| Renombrado | `shared/application/ports/ExternalPaymentMethodQuery.java` → `ErpPaymentMethodGateway.java` |
| Renombrado | `shared/infrastructure/external/wingest/postalcodes/repository/WingestPostCodeQueryAdapter.java` → `WingestPostalCodeGateway.java` |
| Renombrado | `shared/infrastructure/external/wingest/paymentmethods/repository/WingestPaymentMethodQueryAdapter.java` → `WingestPaymentMethodGateway.java` |
| Renombrado | `shared/src/test/.../WingestPostCodeQueryAdapterTest.java` → `WingestPostalCodeGatewayTest.java` |
| Renombrado | `shared/src/test/.../WingestPaymentMethodQueryAdapterTest.java` → `WingestPaymentMethodGatewayTest.java` |
| Editado | ~16 archivos de referencias (imports, javadoc, `@ConditionalOnBean`, mocks, reflexiones en tests) |
| Editado | `app/src/main/resources/application.yml`: `erp.customer.external.adapter` → `erp.customer.adapter` |
| Editado | `customer/src/main/java/.../infrastructure/external/wingest/adapter/WingestCustomerGateway.java`: `@ConditionalOnProperty(name = "erp.customer.adapter", ...)` |
| Actualizado | ADR-004 §1, §2.1, §2.3, §3, §7.2 (deuda cerrada), ADR-005 (nombres de los puertos cross-module), ADR-007 §"out-of-scope" |

> **Nota posterior (ADR-018, 2026-10-21)**: las dos filas que citan la clave
> `erp.customer.adapter` describen lo que se hizo **en este cambio**. La
> clave vigente es `erp.adapter` (ADR-018 §2.1); el histórico se conserva
> sin reescribir.

## 5. Criterios de revisión

Este ADR se revalúa — y se reemplaza — cuando:

1. Aparece un cuarto ERP Externo que no encaje en `<Vendor><Capability>Gateway` (poco probable; el patrón es composicional).
2. La distinción entre "puerta a ERP" y "puerta a otro tipo de sistema externo" (HTTP API de un tercero, queue) exige un nombre distinto (e.g. `*HttpGateway` vs `*ErpGateway`). En ese caso se introduce un sufijo específico y se ramifica el patrón.
3. El equipo decide mover `Gateway` al nombre del paquete físico (`infrastructure/external/<erp>/<capability>/gateway/`), momento en que se sincroniza este ADR y se documenta el grep-test que evita regresiones.

## 6. Trabajo fuera de alcance

### 6.1. Renombrado del paquete físico

Las clases viven hoy bajo `infrastructure/external/wingest/<capability>/repository/`. Tras este ADR, las clases se llaman `*Gateway`, pero la carpeta conserva el nombre `repository/`. Renombrar la carpeta es un cambio separado que **afecta a tests de reflexión** que abren el `.java` por ruta (e.g. `WingestPostalCodeGatewayTest#adapterNeverComposesSql` lee `repository/WingestPostalCodeGateway.java`). Se decide cuando se aborde el siguiente cambio que toque ese árbol de paquetes.

### 6.2. Sustituir `External*Repository` por `Erp*Repository`

Variante rechazada (en discusión interna antes de fijar este ADR): mantener el sufijo `Repository` y cambiar sólo el prefijo. Rechazada porque `Repository` sigue mintiendo sobre el rol del puerto (ver §1 punto 1). Hexagonal distingue explícitamente `Repository` (persistencia de agregado de dominio) de `Gateway` (integración externa).

### 6.3. Adaptar docs históricos

Los `sdd-archive-*.md`, `sdd-verify-*.md` y `sdd-verification-*.md` que mencionan los nombres viejos NO se tocan en este commit — son snapshots de cambios cerrados y la verdad histórica del repo debe preservarse (mismo principio que ADR-004 §3 sobre commits anteriores). El renombrado se documenta en el propio ADR-008; los lectores futuros que necesiten seguir el rastro histórico pueden usar `git log --follow` para ver la evolución de cada archivo.

---

## 7. Relación con ADRs previos

| ADR | Vigente tras este | Notas |
|---|---|---|
| ADR-001 §2.3 | ✅ Vigente | Sin cambios |
| ADR-002 | ✅ vigentes | Sin cambios estructurales; los ejemplos sueltos en §6 ("Repositórios JPA: sufijo `JpaRepository`") siguen siendo correctos porque `JpaRepository` es el Spring Data, no el puerto |
| ADR-003 | ✅ Vigente | Sin cambios |
| ADR-004 | ✅ Vigente, **§7.2 cerrada** | §2.1, §2.3, §3, §4 actualizadas con los nombres nuevos; §7.2 marcada como resuelta |
| ADR-005 | ✅ Vigente, **nombres actualizados** | `ExternalPostalCodeQuery` → `ErpPostalCodeGateway`; `WingestPostCodeQueryAdapter` → `WingestPostalCodeGateway`; idem para payment methods |
| ADR-006 | ✅ Vigente | Sin cambios |
| ADR-007 | ✅ Vigente, **referencia actualizada** | línea 182 ("`WingestCustomerRepository.findByCode` real implementation") → "`WingestCustomerGateway.findByCode`" |
| ADR-018 | ✅ Vigente, **§2.3 sustituido** | La forma de la clave pasa de `erp.<module>.adapter` al selector global `erp.adapter`; la convención de nombres de este ADR no cambia |