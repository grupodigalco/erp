---
id: payment-method-mapping-unification
module: transversal
title: "Unificar el mapeo de formas de pago y corregir la lectura de forpag en sales"
status: closed
updated: 2026-11-01
rf: RF-4, RF-5, RF-7
---

# Unificación del mapeo de formas de pago (`PaymentMethod`)

## Objetivo

Una sola implementación, en `shared/`, de la traducción entre el dominio
(`PaymentMethod` y sus VOs) y las columnas Wingest de condiciones de pago
(`forpag`, `numpag`, `pripag`, `entpag`, `diapag1`, `diapag2`), consumida por
`customer`, `provider` y `sales`, y la corrección del defecto por el que `sales`
construía el `PaymentMethodName` del dominio a partir del **código técnico** de
`albfacca.forpag` en lugar de la descripción resuelta del catálogo `FORPAG`.

## Problema

Hoy existen tres copias de la misma lógica de traducción:

| Copia | Ubicación | Formato |
|---|---|---|
| `PaymentMethodMapper` + `PaymentDaysColumnTranslator` | `customer/.../mapper/payment/` | entidad-coupling |
| `ProviderPaymentMethodMapper` + `ProviderPaymentDaysColumnTranslator` | `provider/.../mapper/payment/` | entidad-coupling |
| `SalesNoteCommercialConditionsMapper` (lógica inline) | `sales/.../mapper/commercial/` | entidad-coupling |

El cálculo de `ENTPAG` (`numpag > 1 ? pripag : 0`) está triplicado y el round trip
de `DIAPAG1`/`DIAPAG2` cuadruplicado. Además `sales` arrastra un defecto
funcional: `SalesNoteCommercialConditionsMapper.toDomain` construía el nombre de
dominio con el código de la columna (`"00"` en lugar de `"Recibo 30 días"`), lo que
confunde identidad técnica con texto de negocio.

## Por qué

- ADR-021: las utilidades de mapeo Wingest transversales viven en
  `shared/infrastructure/erp/mapping/`; una regla de traducción usada por tres
  módulos pertenece a `shared/`, no a tres copias locales.
- ADR-022: la forma de pago viaja a la capa de persistencia como
  `PaymentMethodProjection`; el nombre de dominio se rehidrata desde `des`, no
  desde el código.
- ADR-023: la proyección es el contrato de salida de la capacidad, no un
  artefacto de infraestructura.
- SPEC §31: "Formas de pago" debe reutilizar el patrón de proyección de datos de
  referencia cuando aparece un segundo consumidor — `sales` es ese consumidor.

## Alcance

### shared (nuevo / extendido)

- `PaymentConditionsColumnTranslator` (nuevo): traducción **a nivel de valor**
  (sin imports de entidades de ningún módulo) de `numpag`, `pripag`, `entpag`,
  `diapag1`, `diapag2`.
- `ErpPaymentMethodGateway.findByCode(String)`: localizar el catálogo `FORPAG`
  por código, para el camino de lectura.
- `LocatePaymentMethodUseCase.locateByCode(String)`: exponen esa búsqueda desde la
  capa de aplicación.

### customer / provider (refactor sin cambio de comportamiento)

- Consumir el traductor compartido; eliminar los traductores de días locales y
  sus tests (la cobertura pasa al test del traductor compartido).

### sales (corrección)

- `toDomain` deja de derivar el `PaymentMethodName` de `forpag`; lo toma de la
  `PaymentMethodProjection` (descripción) o modela la ausencia con `null`.
- `SalesNoteEntityMapper` propaga la proyección en el camino de lectura.

### Documentación

- ADR-028 con la decisión y el patrón único de formas de pago.

## Fuera de alcance

- La implementación del gateway Wingest de `sales` (no existe todavía): este
  cambio deja el mapper listo para recibir la `PaymentMethodProjection`.
- El validador de "más de 2 días de pago" de `sales` (hoy `customer` y `provider`
  lo validan en el adaptador; `sales` no tiene adaptador todavía). Queda anotado
  como seguimiento en el ADR.

## Criterios de aceptación

- [x] Un único traductor de condiciones de pago en `shared/`, sin imports de
      entidades de `customer`, `provider` ni `sales`.
- [x] `ErpPaymentMethodGateway.findByCode` implementado y probado (hit, miss,
      `DataAccessException`).
- [x] `customer` y `provider` sin duplicación: sus mappers delegan en el
      traductor compartido y sus traductores de días locales desaparecen.
- [x] `sales.toDomain` NUNCA construye `PaymentMethodName` con el código de
      `forpag`; con proyección devuelve la descripción, sin proyección devuelve
      ausencia (`null`).
- [x] TDD estricto: RED observado antes de cada GREEN.
- [x] `./mvnw -pl shared,customer,provider,sales test` en verde.
- [x] ADR-028 registrado + índice `AGENTS.md` §7 y `odd/README.md` actualizados.

## Tareas

| ID | Tarea | Ruta | Estado |
|---|---|---|---|
| T1 | Tests RED del traductor compartido + `findByCode` | shared | ✅ |
| T2 | `PaymentConditionsColumnTranslator` + `findByCode` + `locateByCode` | shared | ✅ |
| T3 | Refactor de `customer` (mapper + borrado del traductor local) | customer | ✅ |
| T4 | Refactor de `provider` (mapper + borrado del traductor local) | provider | ✅ |
| T5 | Corrección de `sales` (`toDomain` + propagación de proyección) | sales | ✅ |
| T6 | ADR-028 + índices | docs | ✅ |
| T7 | Verificación verde de los 4 módulos | transversal | ✅ |
| T8 | Validador de días de pago en `sales` (cierra la deuda de ADR-028 §3.2) | sales | ✅ |

## Decisiones de ruta

- **Delegated direct** (T1–T5): toca más de 2 ficheros no triviales en 4 módulos;
  el trigger de escritor está disparado. Un único escritor secuencial para
  evitar escrituras concurrentes.
- **Inline** (T6): un único fichero markdown nuevo + dos índices.
- **Delegated** (T7): la suite completa de los 4 módulos excede el presupuesto de
  evidencia inline; se delega a un verificador.

## Progreso y evidencias

### Ficheros

**Creados**
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/paymentmethods/mapper/PaymentConditionsColumnTranslator.java`
- `shared/src/test/java/com/digalco/erp/shared/infrastructure/erp/wingest/paymentmethods/mapper/PaymentConditionsColumnTranslatorTest.java`
- `sales/src/test/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/mapper/commercial/SalesNoteCommercialConditionsMapperTest.java`
- `docs/architecture/adr/ADR-028-unificacion-mapeo-formas-pago-wingest.md`

**Modificados**
- `shared/.../application/ports/ErpPaymentMethodGateway.java` (+`findByCode`)
- `shared/.../application/usecase/LocatePaymentMethodUseCase.java` y `LocatePaymentMethodUseCaseImpl.java` (+`locateByCode`)
- `shared/.../paymentmethods/repository/WingestPaymentMethodGateway.java` (`findByCode` sobre la PK `FORPAG`)
- `customer/.../mapper/payment/PaymentMethodMapper.java`, `provider/.../mapper/payment/ProviderPaymentMethodMapper.java` (delegan en el traductor compartido)
- `sales/.../mapper/commercial/SalesNoteCommercialConditionsMapper.java` (nombre desde la proyección; condiciones vía traductor compartido)
- `sales/.../mapper/SalesNoteEntityMapper.java` (+`toEntity(note, projection)` y `toDomain(entity, projection)`)
- tests de `shared` (gateway + use case), `customer`, `provider` y `sales`

**Borrados**
- `customer/.../mapper/payment/PaymentDaysColumnTranslator.java` y su test
- `provider/.../mapper/payment/ProviderPaymentDaysColumnTranslator.java` y su test

### RED (antes de la implementación)

- `./mvnw -pl shared test` → `cannot find symbol: PaymentConditionsColumnTranslator`,
  `cannot find symbol: method findByCode(java.lang.String)`.
- `./mvnw -pl sales test -Dtest=SalesNoteCommercialConditionsMapperTest` →
  `method toDomain ... cannot be applied to given types; required: SalesNoteEntity /
  found: SalesNoteEntity,PaymentMethodProjection`.

### GREEN (spot check del padre)

`./mvnw -pl shared,customer,provider,sales test` → `BUILD SUCCESS` (exit 0),
`shared` 870 · `customer` 545 · `provider` 467 · `sales` 463,
`Failures: 0, Errors: 0` en los cuatro módulos.

### T8 — Validador de días de pago en `sales` (cierra ADR-028 §3.2)

**Creado**
- `sales/src/main/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/adapter/WingestSalesNotePaymentDaysValidator.java`
- `sales/src/main/java/com/digalco/erp/sales/note/application/usecase/SalesNotePaymentDaysExceededException.java`
- `sales/src/test/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/adapter/WingestSalesNotePaymentDaysValidatorTest.java`

**Modificado**
- `sales/.../mapper/commercial/SalesNoteCommercialConditionsMapper.java` (el validador corre antes de escribir `DIAPAG1`/`DIAPAG2`)
- `sales/.../commercial/SalesNoteCommercialConditionsMapperTest.java` y `sales/.../http/controller/SalesNoteSyncControllerTest.java`

**Por qué NO es el espejo de `customer`/`provider`**: `sales/src/test/java/com/digalco/erp/sales/architecture/ApplicationLayerDependencyTest.java`
(`portViolations`) exige que toda interfaz de `sales/**/application/ports/` se
llame `Erp*Gateway`; un `PaymentDaysValidatorPort` rompería el build. El
validador es por tanto una utilidad estática en la costura del mapper, y
lanza `SalesNotePaymentDaysExceededException` (un `DomainException`), que el
`catch (DomainException)` del controlador traduce a **422** sin tocar el
controlador. Detalle en ADR-028 §2.5.

**RED**: `cannot find symbol` en `WingestSalesNotePaymentDaysValidator` y en
`SalesNotePaymentDaysExceededException` (test-compile failure).
**GREEN**: `./mvnw -pl sales test` → `BUILD SUCCESS`, `Tests run: 471,
Failures: 0, Errors: 0` (spot check del padre, exit 0), con el guard de
arquitectura `ApplicationLayerDependencyTest` en 6/6.

### Revisión nativa

Riesgo evaluado `medium` (`review_due_reason: slice_budget_reached`, 1763
líneas). El provider emitió el envelope de consentimiento
`gentle-ai.review-integration.consent/v3` y, **por instrucción explícita del
owner**, se declinó para este candidato (`action: declined`,
`consent: declined_this_candidate`). El decline es **por candidato**: no apaga
el interruptor de RDD y las revisiones futuras siguen activas. Sin commit: el
estado de git es del owner.

El delta de T8 (validador de `sales`: 9 rutas, 268 líneas) se evaluó con
`gentle-ai review assess` → riesgo `medium`, `review_due: false`,
`review_due_reason: under_budget`: el provider **no solicita confirmación**
para este delta, así que no hay envelope que declinar. Queda pendiente en el
slice hasta que un cambio posterior alcance el presupuesto de revisión
(~400 líneas).

## Siguiente paso

Cerrado, incluida la deuda de ADR-028 §3.2 (validador de días de pago en
`sales`). Pendiente para el próximo incremento (no bloqueante): el **gateway
Wingest de `sales`**, que sigue sin existir; cuando aterrice, consumirá el
validador a través de la costura del mapper y resolverá la
`PaymentMethodProjection` por código (`findByCode`).
