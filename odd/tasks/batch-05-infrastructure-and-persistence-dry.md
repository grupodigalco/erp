---
id: batch-05-infrastructure-and-persistence-dry
module: transversal
title: "Lote 5 de la auditoría SOLID & DRY: infraestructura y persistencia"
status: closed
updated: 2026-11-10
rf: RF-1, RF-2, RF-3, RF-4, RF-5, RF-6, RF-7, RF-8
---

# Tracking: Lote 5 — Infraestructura y persistencia (TASK-20..TASK-24)

> **Scope:** `shared/infrastructure/erp/wingest/` (mapeo, traducción de errores, contadores),
> los gateways Wingest de `customer`, `provider`, `catalog`, `sales` y `purchase`, los mappers de
> lectura de `sales`, `customer` y `provider`, y el tipado del código de familia (`CODFAM`).
> **Reference:** auditoría SOLID & DRY (TASK-20..24), ADR-007 (doble camino de construcción),
> ADR-021 (utilidades Wingest transversales en `shared/`), ADR-026 (familias de contadores),
> ADR-050 (contrato HTTP de error), ADR-002 §5 (arquitectura limpia), skills `vo-construction`,
> `clean-architecture`, `tdd-strict`, `jpa-repository-conventions`, `erp-gateway-naming`.
> **Out of scope:** el dominio de negocio de cada módulo, el contrato de entrada de Datom
> (excepto el desglose de `technical_error` que ya existe en ADR-050), los adaptadores de SQLpyme
> y la extracción del bloque de reconciliación de líneas duplicado entre `sales` y `purchase`
> (ver "Hallazgos fuera de alcance").

## Objective

Que la capa de infraestructura ERP tenga **una sola voz** en los cuatro planos que este lote
audita: construcción en el camino de lectura, clasificación de fallos SQL, gestión de contadores
y conversión de fechas; y que la demarcación transaccional de los adaptadores sea **homogénea y
observable**.

## Problem

El brief del lote promete cinco remediaciones. La exploración previa (cuatro exploradores de solo
lectura) demuestra que **dos de las cinco premisas ya están resueltas** en el código y que otras
dos estaban **sobredescritas**. El alcance de este lote se ajusta a la evidencia; el ajuste queda
registrado abajo y en el documento de tarea correspondiente.

### TASK-20 — bypass en el camino de lectura y tipado de `CODFAM` (CONFIRMADO)

**Verdadero.** El camino de lectura sigue revalidando datos ya persistidos con fábricas
validadas, contra ADR-007 §3.1 y §3.8 (la fila recargada puede traer centinelas de Wingest que
la fábrica rechazaría). Hay **seis** puntos donde la lectura puede realmente lanzar, no "muchos":

| Punto | VO | Fábrica | Dato legacy que la hace fallar |
|---|---|---|---|
| `sales/.../shipping/SalesNoteShippingMapper.java:164` | `Weight` | `Weight.create` | `PESO` negativo |
| `sales/.../shipping/SalesNoteShippingMapper.java:179` | `Amount` | `Amount.create` | `IMPPOR`/`GASFINDIV` negativo |
| `sales/.../totals/SalesNoteTotalsMapper.java:164` | `Amount` | `Amount.create` | `NETO`/`TOTFAC`/`IMPBAS*`/`IMPIVA*` negativo |
| `sales/.../totals/SalesNoteTotalsMapper.java:131` | `WithholdingRate` | `WithholdingRate.of` | `TANIRPF` negativo o > 100 |
| `sales/.../commercial/SalesNoteCommercialConditionsMapper.java:74,75` | `PaymentIntervalDays`, `NumberOfPayments` | `.create` | `PRIPAG`/`NUMPAG` fuera de 1..999 |
| `customer/.../payment/PaymentMethodMapper.java:42,43` y `provider/.../payment/ProviderPaymentMethodMapper.java:42,43` | ídem | `.create` | ídem |
| `shared/.../paymentmethods/mapper/PaymentConditionsColumnTranslator.java:67` | `PaymentDays` | `PaymentDays.of` | `DIAPAG1/2` fuera de 1..31 o columnas duplicadas |
| `shared/.../erp/mapping/CountryProjectionResolver.java:13` | `CountryCode` | `CountryCode.create` | `CODPAIS` no alfa-2 |

`catalog` ya es la referencia del bypass canónico (`ProductEntityMapper.toDomain` usa `new`), y
**no existe** ningún alias `ofBypass`: el bypass *es* el constructor público `new X(...)`.

**Sobre `CODFAM`:** el brief dice que "carece de tipado fuerte". Es cierto que **no existe ningún
VO** para el código de familia, pero el riesgo de contrato es **cero**: el código nunca cruza el
REST (el campo `ProductDto.category` es texto libre y se resuelve en servidor). El hueco real es
de **propiedad y vocabulario**: `Category` (texto, dominio de `catalog`), `CategoryProjection.code`
(código crudo, aplicación de `shared`) y `familia`/`Family*` (detalle Wingest). La decisión es
dónde vive el tipo.

### TASK-21 — unificación de la traducción de excepciones SQL (SOBREDESCRITO)

**El brief exagera la duplicación.** Hay **tres** puntos de captura de `DataAccessException` en
código principal — `customer`, `provider`, `catalog` — y `sales` y `purchase` **no capturan
nada**: la excepción escapa a Spring y el bridge responde **500**. Los tres son el mismo bloque de
cuatro líneas, sin log, con **tres copias byte a byte** del `TechnicalError` sellado.

El hallazgo de mayor valor no es DRY sino **asimetría**: la misma caída del ERP se responde con
503 en tres módulos y con 500 en dos. Además, `customer`/`provider`/`catalog` capturan la
excepción **dentro** del límite transaccional, de modo que Spring **confirma** (commit) una
transacción que debería deshacer (rollback) — ver TASK-24.

**Deuda ya registrada:** `odd/tasks/audit-finding-9-error-hierarchy-defer.md` aplazó promover
`TechnicalError` a `shared/` con el disparador explícito *"un segundo consumidor de adaptador de
persistencia"*. **El disparador ya se ha disparado** (hay tres).

### TASK-22 — consolidación de la gestión de contadores `newcontador` (YA RESUELTO)

**La premisa no se sostiene.** Existe **una sola** implementación de contadores en todo el
repositorio: `shared/infrastructure/erp/wingest/counter/` (`WingestCounterService` +
`WingestNewContadorJpaRepository` + las claves segregadas de ADR-026). **Ambos** gateways —`sales`
y `purchase`— lo consumen a través de la misma clase concreta. No hay entidad, repositorio,
servicio ni `UPDATE numero = numero + 1` duplicados en ningún módulo. La tabla física es
`newcontador` en los dos casos: `albfacca`/`albfaccp` solo **guardan** el valor asignado.

Lo que sí queda abierto:

1. **La parametrización por tabla y serie ya existe** en las claves (`DomainCounterKey.forSalesNote`
   / `forPurchaseNote`, `TechnicalSequenceKey.forSalesId` / `forPurchaseId`), pero **no** hay una
   segunda tabla de contadores ni requisito documentado para una (`serfac.NUMFAC` es el único
   candidato, sin requisito). No se implementa una abstracción para un caso hipotético.
2. **La garantía de concurrencia no está verificada por ningún test.** ADR-026 §2.5 afirma que
   dos asignaciones concurrentes nunca comparten valor, y el repositorio **no tiene ni un test con
   hilos**. Es la brecha real de este lote.

### TASK-23 — traducción centralizada de fechas Wingest (CONFIRMADO, ACOTADO)

**Real pero pequeño.** No hay una dispersión masiva: hay **cuatro** conversiones de escritura
`LocalDate → LocalDateTime` (`atStartOfDay()` escrito a mano) en tres clases de mapper
(`SalesNoteDatesMapper`, `SalesNoteLineLogisticsMapper`, `PurchaseNoteEntityMapper`), **tres**
proyecciones de lectura `LocalDateTime → LocalDate`, **dos** cálculos de cota exclusiva de rango
(`plusDays(1)`) en los gateways de auditoría y **dos** serializaciones de snapshot. En
`shared/infrastructure/erp/wingest/mapping/` **no hay ninguna utilidad de fecha** (los cinco
ficheros que hay son CIF, usuprop, dirección y contacto).

Dos defectos reales que la consolidación debe cerrar:

- `PurchaseNoteEntityMapper:46,60` llama `note.issueDate().atStartOfDay()` **sin guarda de nulo**
  (hoy inalcanzable desde HTTP porque el comando lo valida antes, pero alcanzable desde cualquier
  otro camino de construcción).
- `endDate.plusDays(1)` **lanza** con `LocalDate.MAX` (9999-12-31), que es un valor que Datom
  puede mandar. No hay guarda de borde de año.

Contrato físico: **todas** las columnas de fecha de Wingest son `datetime` (nunca `date`), y el
guarda `test-support/.../ddl/ColumnContract.java` falla el build si una `datetime` se mapea como
otra cosa. El traductor es, por tanto, un **conversor**, no un `AttributeConverter`.

### TASK-24 — demarcación transaccional y logging (MITAD VERDADERA)

**La mitad del logging es falsa:** el repositorio tiene **cero** `log.error` y **cero** `log.warn`
en código principal y de test. No hay "logs de error poco homogéneos" que homogeneizar: hay
**ausencia total** de logging de fallo. Hoy existen 24 `log.debug` de traza y 9 `log.info` de
request, y **ninguna** excepción se registra con su causa.

**La mitad transaccional es real:** 27 anotaciones `@Transactional`, todas a nivel de método, con
`readOnly=true` en las consultas — salvo **tres** gateways de lectura de `shared/`
(`WingestPostalCodeGateway`, `WingestPaymentMethodGateway`, `WingestCategoryGateway`) que **no
tienen ninguna**. Y la semántica de fallo está partida en dos familias incompatibles: los tres
módulos que capturan `DataAccessException` **confirman** la transacción; `sales`/`purchase` la
deshacen.

## Scope

| Tarea | Superficie | Enrutamiento |
|---|---|---|
| TASK-20 | `sales/.../shipping`, `sales/.../totals`, `sales/.../commercial`, `customer/.../payment`, `provider/.../payment`, `shared/.../paymentmethods`, `shared/.../erp/mapping`, tipado de `CODFAM` | delegado |
| TASK-21 | `shared/application/ports/TechnicalError`, `shared/infrastructure/erp/wingest/error/`, gateways de `customer`/`provider`/`catalog`/`sales`/`purchase`, jerarquías de error y controladores de `sales`/`purchase` | delegado |
| TASK-22 | `shared/.../counter` (solo verificación y test de concurrencia) | delegado |
| TASK-23 | `shared/infrastructure/erp/wingest/mapping/WingestDateTranslator` (nuevo) y mappers de `sales`/`purchase` | delegado |
| TASK-24 | anotaciones transaccionales de los adaptadores de `shared/` y logging de fallo | delegado |

## Checklist

- [x] TASK-20 — bypass en el camino de lectura de los ocho puntos verificados + tipado de `CODFAM` + tests de datos legacy
- [x] TASK-21 — `WingestSqlExceptionTranslator` canónico + `TechnicalError` promovido a `shared/` + 503 real en `sales`/`purchase` + tests
- [x] TASK-22 — verificación de que el contador ya está unificado + IT de concurrencia que demuestra la atomicidad + cierre documentado
- [x] TASK-23 — `WingestDateTranslator` + sustitución de las conversiones ad-hoc + guarda de nulos y de borde de año + tests
- [x] TASK-24 — `readOnly` en las lecturas de `shared/` + convención de logging de fallo con causa + matriz transaccional documentada
- [x] `./mvnw test` en verde en los 9 módulos
- [x] `./mvnw verify` en verde (ITs con SQL Server real vía Testcontainers)
- [x] ADRs creados o amendados
- [x] Lista de commits atómicos preparada (**sin ejecutar**: el owner autoriza)

## Decisiones de alcance

1. **TASK-22 no se reescribe.** No hay duplicación de contadores que unificar. Se verifica, se
   documenta y se cierra el hueco de verificación (concurrencia). Fabricar una abstracción de
   "tabla parametrizada" para un segundo inexistente sería diseño especulativo.
2. **TASK-21 incluye el 503 de `sales`/`purchase`.** El brief pide que los gateways de los cuatro
   módulos deleguen en el traductor; para `sales`/`purchase` eso implica capturar la excepción, lo
   que exige una variante técnica en su jerarquía de errores y un 503 documentado en OpenAPI. Es
   un cambio de contrato visible y por eso se hace **explícitamente**, no de contrabando.
3. **La semántica transaccional de `rollback` se arregla en TASK-21**, no en TASK-24: el marcado
   de rollback-only pertenece al camino que captura la excepción, que es exactamente el que
   introduce el traductor.
4. **El tipado de `CODFAM` no toca el contrato REST.** `ProductDto.category` sigue siendo texto
   libre.

## Hallazgos fuera de alcance

- **Bloque de reconciliación de líneas duplicado** entre `WingestSalesNoteGateway` y
  `WingestPurchaseNoteGateway` (~110 líneas casi idénticas: `reconcileLines`, `indexByLineNumber`,
  `removedLines`, `addedLines`, `reconciledLines`, `reserveLineIds`, `lineEntities`,
  `verifyReconciledLines`). Es la **única** duplicación de persistencia viva que queda tras este
  lote. Extracción: candidata a un lote propio (ADR-029 gobierna la semántica de reconciliación
  y su brecha de 0..N es de riesgo alto; un motor genérico entre dos tipos de línea distintos
  es un coste de complejidad alto).
- **`DomainCounterKey.forCustomer()` / `forProvider()` y `TechnicalSequenceKey.forShippingLineId()`
  / `forRelatedAccount()`** no tienen consumidor en producción (solo test).
- **Divergencia `dd-MM-yyyy` (`@JsonFormat`) vs `dd-MM-uuuu` (formato interno)** en `Date`/`DateTime`:
  inocua con años de 4 cifras, pero conviene unificarla.

## Verification

- `./mvnw test` (unitarios y slices) — los 9 módulos.
- `./mvnw verify` (ITs con SQL Server real vía Testcontainers — requiere Docker).
- TDD estricto por tarea: RED observado antes de cada GREEN, un test por comportamiento.

## Outcome (cierre del lote)

Las cinco tareas quedan cerradas con implementación y tests en verde. El alcance se ajustó a la
evidencia: **TASK-22 no reescribió el componente de contadores** (ya estaba unificado; el
deliverable fue la verificación, con un IT de concurrencia que demuestra la atomicidad que
ADR-026 §2.5 afirmaba sin probar), y **TASK-21 sí amplió el contrato HTTP** (los seis
controllers de `sales` y `purchase` responden ahora 503 con `technical_error`, igual que los
otros tres módulos).

ADRs: **ADR-055** (nuevo, tipado de `CODFAM`), **ADR-056** (nuevo, clasificación canónica de
fallos SQL), **ADR-057** (nuevo, demarcación transaccional y logging), **ADR-007** §8
(enmienda: disciplina de bypass en el camino de lectura), **ADR-021** (enmienda:
`WingestDateTranslator`), **ADR-026** §2.5 (enmienda: atomicidad verificada).

### Verificación

`./mvnw verify` → **BUILD SUCCESS** en los nueve módulos, 1492 tests (0 fallos, 0 errores,
0 saltados) y la capa de integración contra **SQL Server real** (Testcontainers) en verde.

### Deuda que sale del lote (para un lote futuro)

1. **Bloque de reconciliación de líneas duplicado** entre `WingestSalesNoteGateway` y
   `WingestPurchaseNoteGateway` (~110 líneas casi idénticas).
2. **Los gateways de datos de referencia de `shared/`** (códigos postales, formas de pago,
   categorías) siguen propagando la `DataAccessException` cruda: una caída del ERP en una
   consulta de referencia sigue 생산iendo **500** en lugar de 503. Extender el contrato 503
   exige capturar el 503 en los nueve controllers.
3. **Guard de demarcación replicado**: el guard de `shared/` cubre sólo los adaptadores de
   `shared/`; los módulos de negocio no tienen guard equivalente.
4. **MDC + encoder estructurado**: la gramática `key=value` es legible pero no parseable por
   máquina; ése es el siguiente paso natural de la convención de logging.
5. **Divergencia `dd-MM-yyyy` (`@JsonFormat`) vs `dd-MM-uuuu` (formato interno)** en
   `Date`/`DateTime`.

Sin commit: el trabajo queda en el working tree a la espera de la autorización explícita del
usuario para `git commit` (AGENTS.md §9).
