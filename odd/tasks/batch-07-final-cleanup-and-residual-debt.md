---
id: batch-07-final-cleanup-and-residual-debt
module: transversal
title: "Lote 7 de la auditoría SOLID & DRY: cierre final y deuda residual (TASK-30..TASK-40)"
status: closed
updated: 2026-11-10
rf: RF-1, RF-2, RF-3, RF-4, RF-5, RF-6, RF-7, RF-8
---

# Tracking: Lote 7 — Cierre final de la auditoría SOLID & DRY (TASK-30..TASK-40)

> **Scope:** homonimias de puertos (`purchase` vs `provider`), convención de nombres de mappers,
> coherencia de los VOs transversales, DTOs de auditoría y serialización de fechas en el contrato
> REST, reconciliación de líneas, repositorios JPA, purga de código muerto y cierre documental.
> **Reference:** auditoría SOLID & DRY (TASK-30..40), ADR-005 (adaptadores de referencia en
> `shared/`), ADR-008 (naming de gateways), ADR-010 (sub-paquetes de mapper), ADR-021 (utilidades
> Wingest transversales), ADR-023 (proyecciones de datos de referencia), ADR-029 (reserva de bloque
> `IDLINEA` y reconciliación de líneas), ADR-045/ADR-046 (auditoría de albaranes), ADR-048
> (desacoplar los adaptadores de referencia de compra del selector de vendor), ADR-050 (contrato
> HTTP de error), ADR-051 (segregación de puertos de escritura y lectura), ADR-058/ADR-059,
> skills `clean-architecture`, `erp-gateway-naming`, `tdd-strict`, `swagger-contracts`,
> `vo-construction`, `jpa-repository-conventions`.
> **Out of scope:** el dominio de negocio de cada módulo, el modelo de datos de Wingest, la
> unificación del idioma `Result`/excepción entre módulos (deuda heredada del Lote 6) y la
> numeración de la secuela de la auditoría.

## Objective

Cerrar la auditoría SOLID & DRY. El Lote 7 no introduce comportamiento de negocio: **elimina
ambigüedad de nombres, homonimias y deuda residual**, **unifica el contrato de serialización de
fechas** y **deja la documentación y el índice de `odd/` al día** con las 40 tareas de la
auditoría.

Tres decisiones guían el lote:

1. **Ambigüedad primero.** Un nombre que significa dos cosas en dos módulos es un defecto de
   lectura aunque compile: `ErpProviderReferenceGateway` existe en `provider/` y en `purchase/`.
2. **El contrato publicado se cambia sólo con ADR.** El lote unifica la serialización de fechas
   (TASK-34), que es un **cambio de contrato con Datom**: se documenta en ADR-061 y se anuncia en
   el README.
3. **La duplicación deliberada se formaliza.** El bloque de reconciliación de líneas se conserva
   duplicado (riesgo relacional alto) pero **documentado en ADR-029** y **protegido por tests
   simétricos** — no se extrae a `shared/`.

## Problem

### TASK-30 — homonimia de puertos (CONFIRMADO)

Dos interfaces distintas comparten el mismo nombre simple:

| Nombre simple | Módulo | Semántica |
|---|---|---|
| `ErpProviderReferenceGateway` | `provider` | `existsByCode(Code)` — lee la tabla de proveedores de Wingest |
| `ErpProviderReferenceGateway` | `purchase` | `existsProvider(Code)` — delega en `LocateProviderUseCase` de `provider` |

El mismo defecto, con menor riesgo, se repite con `ErpProductReferenceGateway`
(`catalog` vs `purchase`). La homonimia ya estaba anotada como deuda en ADR-051 §6 y en
`odd/tasks/task-15`. ADR-048 §2.5 manda conservar el prefijo `Erp` en el puerto de compra
(el puerto sigue siendo "la puerta" al ERP externo) mientras el adaptador queda neutral de vendor;
por tanto el nombre se desambigua por **capacidad**, no eliminándose el prefijo.

### TASK-31 — convención de nombres de mappers (PARCIALMENTE CONFIRMADO)

87 de los 106 mappers del repositorio ya usan `toDomain` / `toEntity` / `toDto`. La cola
residual son nombres `resolve*`, `lineNumber` y `getTpciva` en mappers de `customer`, `provider`,
`sales` y `purchase`. Los nombres `updateEntity` (10 clases) y `toProjection` / `toSnapshot`
(5 clases) **no** son desviaciones: designan operaciones distintas (reescritura de una entidad
existente; salida a un contrato que no es un tipo de dominio, ADR-023/ADR-045) y están citados en
ADR-009, ADR-032 y ADR-040.

### TASK-32 — coherencia de los VOs transversales (PARCIALMENTE CONFIRMADO)

`shared/domain/valueobjects/` sostiene un VO con un solo consumidor: `ObservationText`, usado
exclusivamente por `sales/`. La regla de ADR-005 §6 (una capacidad consumida por ≥ 2 módulos vive
en `shared/`) no se cumple. El resto de candidatos a renombrado (`VatRegime` → `VatRegimeCode`,
`purchase.MonetaryAmount` → `shared.money.Amount`, unificar los tres VOs de "tipo de parte")
**cambian semántica o rozan decisiones ya tomadas por el owner** y quedan fuera de este lote.

### TASK-33/34/35 — DTOs de auditoría, fechas y atributos huérfanos (CONFIRMADO)

El bridge habla **tres convenciones de fecha simultáneas** en el mismo contrato REST:
`dd-MM-yyyy` (petición de compra, fechas del albarán de venta), `dd-MM-yyyy HH:mm:ss`
(`registrationDate` de cliente y proveedor) e ISO `yyyy-MM-dd` (peticiones y respuestas de
auditoría, por defecto del framework). No hay
**ninguna** configuración global de Jackson: el único `ObjectMapper` de producción es el
privado de `LogSanitizer`. `WingestDateTranslator` (ADR-021) sólo se usa del lado ERP: el lado
REST no tiene traductor canónico, y esa es la raíz de la divergencia.

En los DTOs de auditoría: `sales` reutiliza `SalesNoteDiscrepancyDto` como elemento de
`unexpectedInErp`, de modo que **cinco de sus ocho componentes son siempre `null`**; `purchase`
tiene un DTO dedicado (`UnexpectedPurchaseNote`) que publica seis nombres físicos de columna
(`CAN`, `EJEALB`, `NUMALB`, `FECALB`, `CODPRO`, `TOTFAC`) por decisión explícita de ADR-046 §6.2
E2 y ADR-049.

Sobre atributos huérfanos: **ningún accessor de un DTO de auditoría es realmente muerto** — los
únicos con cero referencias programáticas son los de records serializados por Jackson, y sus
valores están en el cable. La purga real de código muerto es la de TASK-38.

### TASK-36 — reconciliación de líneas (CONFIRMADO: duplicación deliberada)

`WingestSalesNoteGateway` (bloque desde `reconcileLines`, línea 211) y `WingestPurchaseNoteGateway`
(bloque desde `reconcileLines`, línea 195) son **copias 1:1 con un desplazamiento de exactamente
16 líneas**. El servicio de contadores ya está unificado
(`WingestCounterService.nextLineIds` es una única instancia para los dos módulos), pero el bloque
de reconciliación está tipado contra las entidades de línea de cada módulo, que viven en paquetes
distintos, en tablas distintas (`albfacli` / `albfaclp`) y **no comparten supertipo**. Extraerlo a
`shared/` obligaría a inventar un SPI genérico que volvería a codificar el conocimiento de
`IDLINEA`/`IDRECNO` que la extracción pretende centralizar, y rompería la demarcación
transaccional por método de ADR-057 §2.2. **El defecto real es de cobertura documental**:
ADR-029 §Alcance y su tabla de trazabilidad cubren sólo `sales/`, mientras `purchase/` implementa
las mismas reglas sin cobertura.

### TASK-37 — repositorios JPA huérfanos (CONFIRMADO: no hay ninguno)

Los 11 repositorios JPA del repositorio declaran 16 métodos y **los 16 tienen punto de llamada en
producción**. ADR-051 y ADR-048 no dejaron métodos muertos: los puertos de escritura exponen sólo
`save`, las lecturas de referencia viven en puertos separados, y los adaptadores de referencia de
`purchase` nunca tocan un repositorio.

### TASK-38/39/40 — purga, cierre y verificación

Purga de imports, constantes y código muerto residuales en los nueve módulos; cierre del índice
`odd/README.md`, de `AGENTS.md` y de los documentos de `odd/tasks/`; y verificación global del
reactor contra SQL Server real.

## Design

### TASK-30 — nombre unívoco por capacidad

| Antes | Después |
|---|---|
| `purchase…ports.ErpProviderReferenceGateway` | `purchase…ports.ErpPurchaseProviderReferenceGateway` |
| `purchase…ports.ErpPaymentMethodReferenceGateway` | `purchase…ports.ErpPurchasePaymentMethodReferenceGateway` |
| `purchase…ports.ErpProductReferenceGateway` | `purchase…ports.ErpPurchaseProductReferenceGateway` |

El prefijo `Erp` se conserva (ADR-048 §2.5), la forma `Erp<Capacidad>Gateway` se conserva
(ADR-008 §2) y la homonimia desaparece. Los **adaptadores** no se renombran: `ProviderReferenceGateway`,
`PaymentMethodReferenceGateway` y `ProductReferenceGateway` son neutrales de vendor por ADR-048 §2.1.

### TASK-31 — vocabulario canónico de mappers

| Dirección | Nombre canónico |
|---|---|
| entidad → dominio | `toDomain` |
| dominio/aplicación → entidad | `toEntity` |
| entidad existente → reescritura | `updateEntity` |
| DTO → dominio | `toDomain` |
| dominio → DTO | `toDto` |
| payload → comando | `toCommand` |
| entidad → proyección de datos de referencia | `toProjection` (ADR-023) |
| entidad → snapshot de auditoría | `toSnapshot` (ADR-045) |
| dominio → columna física | `toColumn` |
| columna física → dominio | `toDomain` |

`resolve*`, `lineNumber` y `getTpciva` dejan de ser nombres de mapper y pasan a `toColumn` /
`toDomain`. Los traductores canónicos de `shared/` (ADR-021, ADR-027, ADR-028, ADR-042, ADR-043)
**no se renombran**: su vocabulario es más rico a propósito (`toVatTypeColumn`, `toRegivaColumn`,
`numberOfPaymentsColumn`, `intervalDaysColumn`).

### TASK-34 — una sola convención de fecha en el contrato REST

Un `JsonMapperBuilderCustomizer` (`shared/infrastructure/http/`) fija **el formato canónico del
mercado español** para todo el bridge: `dd-MM-yyyy` (`LocalDate`) y `dd-MM-yyyy HH:mm:ss`
(`LocalDateTime`). Este bridge es una integración exclusiva para el mercado español entre Datom
y Wingest: el formato contractual de intercambio de fechas es el del mercado, no un dialecto
propio. Los ocho `@JsonFormat` de fecha que se repartían entre `customer`, `provider`, `sales` y
`purchase` se retiran: la política vive en un único sitio y el contrato queda homogéneo.

**El cambio de contrato con Datom queda acotado** a las fechas de los endpoints de auditoría, que
hasta ahora viajaban en ISO por defecto del framework; los seis campos que ya declaraban
`@JsonFormat` conservan el formato que tenían. Se documenta en ADR-061 §2.4.

### TASK-36 — duplicación formalizada, no extraída

ADR-029 se amplía para cubrir `purchase/` y su tabla de trazabilidad, y un guard test simétrico
comprueba que los dos módulos siguen upholding las mismas cuatro behaviours (reserva en bloque,
supervivencia de la identidad, borrado sólo de lo que sobra, cero reserva sin añadidos).

## Scope

| Tarea | Alcance | Ruta |
|---|---|---|
| TASK-30 | tres puertos de `purchase` + adaptadores + cableado + tests + ADR-048 | delegada directa |
| TASK-31 | mappers de `customer`, `provider`, `sales`, `purchase` + tests | delegada directa |
| TASK-32 | `ObservationText` (`shared/` → `sales/`) + tests | delegada directa |
| TASK-33/34/35 | configuración Jackson + DTOs de auditoría de `sales` + tests | delegada directa |
| TASK-36 | ADR-029 (enmienda) + guard test simétrico | delegada directa |
| TASK-37 | sin cambio de código (evidencia de barrido) | parent |
| TASK-38 | purga de imports/constantes/código muerto en los 9 módulos | delegada directa |
| TASK-39/40 | ADRs, `odd/README.md`, `AGENTS.md`, documentos de tareas, `verify` | parent + delegada |

## Checklist

- [x] **TASK-30** — no queda ningún nombre simple de puerto repetido entre módulos; los tres
      puertos de `purchase` se llaman `ErpPurchase<Capacidad>ReferenceGateway`.
- [x] **TASK-31** — ningún mapper usa `resolve*`, `lineNumber` ni `getTpciva`; el vocabulario
      canónico queda escrito en ADR-060 y en `AGENTS.md` §3.
- [x] **TASK-32** — `ObservationText` vive en `sales/`; `shared/` conserva sólo VOs con ≥ 2
      consumidores.
- [x] **TASK-33** — `sales` publica un DTO dedicado para `unexpectedInErp` (sin componentes
      permanentemente nulos).
- [x] **TASK-34** — todo el contrato REST serializa fechas en el formato canónico del mercado
      español (`dd-MM-yyyy`, `dd-MM-yyyy HH:mm:ss`); no queda ningún `@JsonFormat` de fecha en el
      código de producción.
- [x] **TASK-35** — verificado: no hay accessors muertos en los DTOs de auditoría (los de los
      records serializados por Jackson están vivos por contrato).
- [x] **TASK-36** — ADR-029 cubre `purchase/` y un guard test simétrico fija los cuatro
      behaviours en los dos módulos.
- [x] **TASK-37** — barrido de los 11 repositorios JPA: 16 métodos declarados, 16 con punto de
      llamada; ninguno huérfano.
- [x] **TASK-38** — purga de imports, constantes y código muerto aplicada.
- [x] **TASK-39** — `odd/README.md`, `AGENTS.md` y los documentos de `odd/tasks/` actualizados;
      las 40 tareas de la auditoría quedan cerradas.
- [x] **TASK-40** — `./mvnw test` en verde en los nueve módulos y `./mvnw verify` en verde con
      los ITs contra SQL Server real.
- [x] Lista de commits atómicos preparada, **sin commit**.

## Verification

- `./mvnw test` (unitarios y slices) — los 9 módulos.
- `./mvnw verify` (ITs con SQL Server real vía Testcontainers — requiere Docker).
- TDD estricto por tarea: RED observado antes de cada GREEN, un test por comportamiento. En las
  tareas de renombrado puro (TASK-30, TASK-31) no hay comportamiento nuevo que observar en RED: la
  suite previa en verde es la red de seguridad y la suite posterior en verde es la prueba.

### Resultado observado

`./mvnw -o verify` → **BUILD SUCCESS** en los nueve módulos, con la capa de integración contra
**SQL Server real** (Testcontainers, un contenedor para todo el reactor y una base de datos por
módulo — ADR-019/ADR-020) en verde:

| Módulo | Unitarios y slices | Integración (SQL Server real) |
|---|---|---|
| `test-support` | 73 | — |
| `shared` | 1142 | 52 |
| `customer` | 512 | 31 |
| `provider` | 482 | 30 |
| `catalog` | 156 | 8 |
| `sales` | 822 | 43 |
| `purchase` | 202 | 13 |
| `app` | 98 | — |
| **Total** | **3487** | **177** |

**3664 tests, 0 fallos, 0 errores, 0 saltados.**

## Outcome

El Lote 7 queda **cerrado**: las once tareas (TASK-30..TASK-40) están implementadas o
verificadas, con la suite en verde, y la documentación de la decisión redactada.

**Qué se closedó:**

- **TASK-30 — homonimia de puertos.** Los tres puertos de referencia de `purchase` se renombraron
  por capacidad: `ErpPurchaseProviderReferenceGateway`,
  `ErpPurchasePaymentMethodReferenceGateway` y `ErpPurchaseProductReferenceGateway`. Se conserva el
  prefijo `Erp` (ADR-048 §2.5) y la forma `Erp<Capacidad>Gateway` (ADR-008 §2); lo que cambia es
  que la capacidad lleva ahora el calificador `Purchase`, que es lo que hace único el nombre. Los
  **adaptadores** no se renombran: `ProviderReferenceGateway`, `PaymentMethodReferenceGateway` y
  `ProductReferenceGateway` siguen siendo neutrales de vendor (ADR-048 §2.1). Los puertos de
  `provider/` y `catalog/` no se tocaron. Documentado en ADR-048 §2.6 D6.
- **TASK-31 — vocabulario canónico de mappers.** ADR-060 fija el vocabulario (`toDomain`,
  `toEntity`, `updateEntity`, `toDto`, `toCommand`, `toProjection`, `toSnapshot`, `toColumn`) y
  retira `resolve*`, `lineNumber` y `get*` de los mappers. `updateEntity`, `toProjection` y
  `toSnapshot` **no** son desviaciones: designan operaciones distintas. Los traductores canónicos
  de `shared/` (ADR-021/027/028/042/043) quedan intocables.
- **TASK-32 — `ObservationText` a `sales/`.** El VO y su excepción pasan de
  `shared/domain/valueobjects/text/` a `sales/note/domain/valueobjects/` y
  `sales/note/domain/exception/`: un valor con un solo consumidor vive en su módulo dueño
  (ADR-005 §6). Invariante y construcción de dos vías intactas.
- **TASK-33 — DTO neutral de hallazgos.** `sales` publica `UnexpectedSalesNote` (`type`,
  `documentKey`, `severity`) en lugar de reutilizar el DTO de discrepancia, que dejaba cinco
  componentes permanentemente nulos. El contrato de `purchase` no cambia: `UnexpectedPurchaseNote`
  conserva sus seis nombres físicos de columna por ADR-046 §6.2 E2 y ADR-049.
- **TASK-34 — contrato de fechas en formato español.** `shared/infrastructure/http/RestDateSerializationConfiguration`
  es la política única (un `JsonMapperBuilderCustomizer` de Spring Boot 4.1 sobre el `JsonMapper` de
  Jackson 3, con `dd-MM-uuuu` y `dd-MM-uuuu HH:mm:ss` en `ResolverStyle.STRICT`); los ocho
  `@JsonFormat` de fecha y las constantes `Date.FORMAT` / `DateTime.FORMAT` de los VOs de dominio
  se retiran; un guard test prohíbe que vuelva a aparecer cualquiera. El texto de las
  instantáneas de auditoría sigue siendo ISO: refleja las columnas físicas de Wingest, no el
  contrato HTTP (ADR-061 §2.5).
- **TASK-35 — accessors huérfanos: la hipótesis queda falsada.** No hay ninguno: los
  accessors con cero referencias programáticas están vivos en el cable, porque Jackson los invoca
  por reflexión al serializar el record.
- **TASK-36 — reconciliación de líneas.** La duplicación se declara **deliberada** (las entidades
  de línea viven en módulos y tablas distintos, sin supertipo común) y se protege con un guard de
  simetría en `test-support/`. ADR-029 §5.1 E1 amplía su alcance y trazabilidad a `purchase/`.
- **TASK-37 — repositorios JPA.** 11 repositorios, 16 métodos declarados, 16 con punto de llamada
  en producción: **cero huérfanos**. ADR-051 y ADR-048 no dejaron deuda.
- **TASK-38 — purga de código muerto.** 19 imports sin uso y 9 miembros muertos retirados en los
  nueve módulos; 0 clases muertas y 0 constantes públicas sin uso. Un candidato a clase muerta
  (`ErpSalesInvoiceGateway`) resultó **load-bearing** —borrarlo rompe
  `ApplicationLayerDependencyTest`— y se restauró.
- **TASK-39 — cierre documental.** Nuevos ADR-060 y ADR-061; enmiendas en ADR-029 (§5.1 E1),
  ADR-040 (§6.2 E2), ADR-047, ADR-044, ADR-048 (§2.6 D6) y ADR-051 (§6, seguimiento cerrado);
  `AGENTS.md` §3 y §7; el índice `odd/README.md`; y once documentos de tarea nuevos
  (TASK-30..TASK-40) más este documento de lote.
- **TASK-40 — verificación global.** `BUILD SUCCESS` en los nueve módulos, con los ITs contra
  SQL Server real: **3487 tests unitarios y de slice + 177 de integración = 3664**, con 0 fallos,
  0 errores y 0 saltados.

**Cambios de contrato publicados (los tiene que migrar Datom):**

1. **Fechas de los endpoints de auditoría** (ADR-061). El rango de fechas de
   `POST /api/sales-notes/audit/batch` (`from`, `to`) y de `POST /api/purchase-notes/audit/batch`
   (`startDate`, `endDate` y `unexpectedInErp[].FECALB`) viajaban en ISO por defecto del
   framework; ahora viajan en el **formato español canónico** (`dd-MM-yyyy`). El resto del
   contrato REST no cambia: la fecha de alta del cliente y del proveedor, las fechas del albarán
   de venta y la fecha de emisión del albarán de compra ya viajaban en formato español. Un payload
   con un formato distinto del canónico se rechaza con **400**; no se convierte en silencio.
2. **`unexpectedInErp` de `POST /api/sales-notes/audit/batch`** (ADR-040 §6.2 E2). Cada elemento
   pasa de ser una discrepancia con cinco componentes nulos a ser un hallazgo con `type`,
   `documentKey` y `severity`.

Ambos están anunciados en el `README.md` del repositorio.

### Cobertura de las 40 tareas de la auditoría

| Tarea | Documento de seguimiento | Estado |
|---|---|---|
| TASK-01, TASK-02, TASK-03 | — (sin documento de seguimiento propio: la auditoría se numeró después de su ejecución) | cerrado en el código y en la suite |
| TASK-04 | [`purchase-reference-gateways-ocp-decoupling`](purchase-reference-gateways-ocp-decoupling.md) | closed |
| TASK-05 | [`task-05-domain-vendor-decoupling`](task-05-domain-vendor-decoupling.md) | closed |
| TASK-06 | [`task-06-customer-provider-mappers-dry`](task-06-customer-provider-mappers-dry.md) | closed |
| TASK-07 | [`task-07-purchase-payload-command-unification`](task-07-purchase-payload-command-unification.md) | closed |
| TASK-08 | [`task-08-payment-conditions-read-symmetry`](task-08-payment-conditions-read-symmetry.md) | closed |
| TASK-09 | [`task-09-postal-code-strict-country-policy`](task-09-postal-code-strict-country-policy.md) | closed |
| TASK-10 | [`task-10-sync-not-found-removal`](task-10-sync-not-found-removal.md) | closed |
| TASK-11 | [`task-11-http-error-contract-standardization`](task-11-http-error-contract-standardization.md) | closed |
| TASK-12 | [`task-12-sales-note-aggregate-invariants`](task-12-sales-note-aggregate-invariants.md) | closed |
| TASK-13 | [`task-13-sales-note-identity-and-line-invariants`](task-13-sales-note-identity-and-line-invariants.md) | closed |
| TASK-14 | [`task-14-controller-property-binding`](task-14-controller-property-binding.md) | closed |
| TASK-15 | [`task-15-customer-provider-gateway-segregation`](task-15-customer-provider-gateway-segregation.md) | closed |
| TASK-16 | [`task-16-canonical-vo-normalization`](task-16-canonical-vo-normalization.md) | closed |
| TASK-17 | [`task-17-domain-purity-guard`](task-17-domain-purity-guard.md) | closed |
| TASK-18 | [`task-18-catalog-strong-typing`](task-18-catalog-strong-typing.md) | closed |
| TASK-19 | [`task-19-monetary-scale-and-rounding-policy`](task-19-monetary-scale-and-rounding-policy.md) | closed |
| TASK-20 | [`task-20-read-path-bypass-and-category-code`](task-20-read-path-bypass-and-category-code.md) | closed |
| TASK-21 | [`task-21-wingest-sql-exception-translator`](task-21-wingest-sql-exception-translator.md) | closed |
| TASK-22 | [`task-22-wingest-counter-consolidation`](task-22-wingest-counter-consolidation.md) | closed |
| TASK-23 | [`task-23-wingest-date-translator`](task-23-wingest-date-translator.md) | closed |
| TASK-24 | [`task-24-transactional-demarcation-and-logging`](task-24-transactional-demarcation-and-logging.md) | closed |
| TASK-25 | [`task-25-use-case-convention-without-fictional-interfaces`](task-25-use-case-convention-without-fictional-interfaces.md) | closed |
| TASK-26 | [`task-26-canonical-exception-hierarchy`](task-26-canonical-exception-hierarchy.md) | closed |
| TASK-27 | [`task-27-reference-port-resilience`](task-27-reference-port-resilience.md) | closed |
| TASK-28, TASK-29 | [`task-28-global-rest-controller-advice`](task-28-global-rest-controller-advice.md) | closed |
| TASK-30 | [`task-30-port-homonym-resolution`](task-30-port-homonym-resolution.md) | closed |
| TASK-31 | [`task-31-mapper-naming-convention`](task-31-mapper-naming-convention.md) | closed |
| TASK-32 | [`task-32-transversal-vo-ownership`](task-32-transversal-vo-ownership.md) | closed |
| TASK-33 | [`task-33-audit-finding-dto`](task-33-audit-finding-dto.md) | closed |
| TASK-34 | [`task-34-spanish-date-contract`](task-34-spanish-date-contract.md) | closed |
| TASK-35 | [`task-35-orphan-dto-accessors`](task-35-orphan-dto-accessors.md) | closed |
| TASK-36 | [`task-36-line-reconciliation-symmetry`](task-36-line-reconciliation-symmetry.md) | closed |
| TASK-37 | [`task-37-jpa-repository-orphans`](task-37-jpa-repository-orphans.md) | closed |
| TASK-38 | [`task-38-dead-code-purge`](task-38-dead-code-purge.md) | closed |
| TASK-39 | [`task-39-audit-documentation-closure`](task-39-audit-documentation-closure.md) | closed |
| TASK-40 | [`task-40-global-verification`](task-40-global-verification.md) | closed |

**Nota honesta sobre TASK-01..TASK-03.** No existe en el repositorio ningún documento de
seguimiento para ellas: la auditoría se numeró después de que su trabajo ya está en el
código. Su estado se afirma **por evidencia de código y de suite**, no por documento. Si el owner
recuerda qué fueron, el hueco se cierra con tres documentos retroactivos de una página.

### Lista de commits atómicos propuesta (NO ejecutados)

Cada commit debe dejar la suite en verde por sí solo. El orden importa: el primero no se puede
partir.

1. `refactor(purchase): disambiguate the reference ports by capability` — el renombrado de los tres
   puertos de `purchase` (`ErpPurchase*ReferenceGateway`), sus adaptadores, el cableado y sus
   tests; más la enmienda de ADR-048 §2.6 D6 y la corrección de los nombres en ADR-047 y ADR-044.
   **TASK-30.**
2. `refactor(customer,provider,sales,purchase): canonical mapper vocabulary` — el renombrado de
   `resolve*`, `lineNumber` y `getTpciva` a `toColumn` / `toDomain*` en los mappers de los cuatro
   módulos, con sus tests; más el ADR-060 y la fila de `AGENTS.md` §3. **TASK-31.**
3. `refactor(sales): move ObservationText into its owner module` — el VO y su excepción de
   `shared/` a `sales/`, con sus imports y su test. **TASK-32.**
4. `feat(sales): neutral DTO for the unexpected notes of the batch audit` — `UnexpectedSalesNote`,
   el nuevo tipo de `unexpectedInErp`, el caso de uso, el contrato OpenAPI y sus tests; más la
   enmienda de ADR-040 §6.2 E2. **TASK-33.**
5. `feat(shared): one Spanish date contract on the REST boundary` — la configuración de
   serialización, la retirada de los ocho `@JsonFormat` y de las constantes `Date.FORMAT` /
   `DateTime.FORMAT`, el guard test, los tests de los cuatro módulos y el ADR-061; más el aviso
   de ruptura de contrato en el `README.md`. **TASK-34.**
6. `test(shared): pin the symmetry of the line reconciliation between sales and purchase` — el
   escáner y su test en `test-support/`, y la enmienda de ADR-029 §5.1 E1. **TASK-36.**
7. `refactor: purge dead imports and dead members across the nine modules` — las 28 eliminaciones
   de TASK-38. **TASK-38.**
8. `docs: ADR-060, ADR-061, the Lote 7 tracking document and the eleven task documents` — más el
   índice `odd/README.md`, `AGENTS.md` §3 y §7, el README del repositorio y las enmiendas de ADR-040,
   ADR-047, ADR-044 y ADR-051. **TASK-39 + TASK-40.**

Sin commit: el trabajo queda en el working tree a la espera de la autorización explícita del
usuario para `git commit` (AGENTS.md §9).

## Deuda que sale del lote

1. `VatRegime` sigue siendo un VO alfanumérico con componente `code` (ADR-043) hasta que Datom
   entregue la taxonomía del régimen de IVA.
2. `purchase.MonetaryAmount` y `shared.money.Amount` siguen siendo dos tipos para el mismo
   concepto monetario (ADR-054); unificarlos toca la regla de no-negativos.
3. `Quantity` sigue existiendo en `sales` (escala 3) y en `purchase` (escala 6): divergencia
   deliberada del owner (ADR-054).
4. Los tres VOs de "tipo de parte" (`PersonType`, `ProviderType`, `CustomerTypeName`) siguen
   siendo tres vocabularios.
5. `updateEntity` sigue siendo el nombre de la reescritura de una entidad existente (ADR-009,
   ADR-032, ADR-040): es una operación distinta de `toEntity`, no una desviación.
6. `CHANNEL = "B"` y `USER_CODE = "TML"` siguen duplicados entre `SalesNoteDefaults` y
   `PurchaseNoteDefaults`: ADR-049 §4 asigna el canal al adaptador de cada módulo.
7. `UnexpectedPurchaseNote` sigue publicando seis nombres físicos de columna (ADR-046 §6.2 E2,
   ADR-049): es un contrato ya publicado.
8. `sales` y `purchase` siguen hablando dos dialectos de discrepancia (`code` vs `type`) en sus
   endpoints de auditoría: son contratos publicados y unificarlos es un lote aparte. La sección
   `unexpectedInErp` de `sales` ya usa `type` (como `purchase`), de modo que la divergencia queda
   dentro de `sales`: `results[].discrepancies[].code` frente a `unexpectedInErp[].type`.
9. `sales` arrastra Jackson 2 de forma transitiva por springdoc: el bridge sirve con Jackson 3.
   Un `ObjectMapper` de Jackson 2 creado a mano en un test **no** sigue la política de fechas; el
   único caso (`SalesNoteDtoTest`) se corrigió, pero la dependencia sigue ahí.
10. El bloque de reconciliación de líneas sigue duplicado entre `sales` y `purchase`: la decisión
    es deliberada y está protegida por un guard (ADR-029 §5.1 E1), pero sigue siendo ~110 líneas
    en dos sitios. Se revisará cuando aparezca un tercer módulo de albarán.
11. TASK-01, TASK-02 y TASK-03 no tienen documento de seguimiento en `odd/tasks/`.
