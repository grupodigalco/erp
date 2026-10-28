---
id: sales-note-header-draft
module: sales
title: "Boceto iterativo de la cabecera del albarán de venta (SalesNote) y sus value objects"
status: closed
updated: 2026-10-27
rf: RF-7
---

# Feature: sales-note-header-draft

## Título

Primer boceto iterativo del dominio del **albarán de venta** (`note`): la cabecera
`SalesNote` y sus value objects, modelados en
`com.digalco.erp.sales.note.domain`.

## Contexto

El subdominio `note` de `sales/` existe, pero sólo como esqueleto: un puerto vacío
(`ErpSalesNoteGateway`) y el árbol de paquetes Clean Architecture replicado de
`customer/` (ver `odd/tasks/sales-restructure-note-invoice.md`). **No hay una sola clase
de dominio** en `sales/`.

RF-7 (Sales Delivery Note Synchronization) exige que Datom sincronice albaranes de venta
con el External ERP, buscándolos por **Year + Number**. Eso obliga a modelar, como
mínimo, la identidad del albarán (ejercicio, serie, número), sus fechas, el cliente, la
configuración fiscal y los datos de transporte/logística.

Este feature es un **boceto deliberadamente iterativo**: modela la cabecera con sus
value objects y deja fuera las líneas del albarán, el DTO, el caso de uso, el mapper y
el adaptador. No es un diseño definitivo; es la base sobre la que iterar.

### Regla de operación

El versionado lo gestiona el owner por terminal. Este feature **no ejecuta comandos
Git**. Escribe ficheros en disco y verifica con Maven.

## Propuesta evaluada y ajustes

La propuesta inicial del owner era razonable en su conjunto. Se acepta tras alinearla
con las convenciones reales del codebase:

| Punto de la propuesta | Decisión | Motivo |
| --- | --- | --- |
| `PaymentMethod`, `Address`, `BillingType`, `VatRegime` de `shared` | **Reutilizar** | Ya existen con la invariante resuelta. `VatRegime` es `shared/.../tax/VatRegime` (`[A-Z0-9]{2}`). |
| `TransportType` de `shared` | **Reutilizar** | `shared/.../shipping/TransportType` es exactamente el par "portes pagados / a portes" (`PAID` / `DUE`) que necesita el coste de portes. |
| `ShippingServiceName` de `shared` | **Reutilizar** | Es el nombre del transportista. |
| `Code` de `shared` | **Reutilizar** | Para el código de cliente y el código de transportista (numérico, como en `customer/`). |
| `TradeName` de `shared` | **Reutilizar** | Para el nombre comercial del cliente del albarán. |
| `Date` de `shared` | **Reutilizar** | `issueDate`, `deliveryDate`, `orderDate`. |
| `ProductVatType` de `shared` | **Reutilizar** | Ya modela las categorías `L`, `N`, `R`, `S`, `T` del IVA. Sustituye a las cadenas `'L'`, `'N'`, `'S'` sueltas de la propuesta. |
| `WithholdingRate` de `shared` | **Reutilizar** | Es el porcentaje de IRPF (0–100, 2 decimales). No tiene base ni importe → se encapsulan en un VO propio. |
| Categorías IVA como `'L'`, `'N'` sueltas | **Reemplazar por `ProductVatType`** | Una cadena suelta no valida nada; el enum ya existe con `code()` y `fromCode()`. |
| `BillingSeries` MAIN=1, RECTIFYING=2, REVERSE_CHARGE=3 | **Enum con `code()` + `fromCode()`** | Mismo patrón que `ProductVatType`. |
| "Importe monetario" (coste de portes, base e importe de IRPF) | **VO `Amount` en `shared`** | **No existe ningún VO monetario en el repo** (`Currency` es el único tipo de `shared/.../money/`). Publicarlo en `shared` desde el principio evita el "churn" que el skill `vo-construction` §5 marca como anti-patrón explícito ("definir en un módulo de negocio *porque somos los primeros*"). |
| "Regla de resolución a 0% si el cliente es exento" | **Enum `VatExemption` en `note`** | El mapeo régimen→exento del ERP (`R3`, `R4`, `R5`, `R6`, `R8`, `R9`, `S2`, `S7`, `S8`, `S9`, `SB`, `SC`, `SD`, `V2` → `E`) vive hoy en `provider/.../ProviderVatRegimeColumnTranslator`, es decir en **infraestructura**. Duplicarlo en el dominio sería cablear el dominio al ERP. El dominio recibe la exención **como dato**. |
| `SalesCustomer` local con código + nombre comercial | **Se mantiene** | Desacoplado del agregado `Customer`, tal y como propone el owner. |
| Nombre de la entidad | **`SalesNote`** | La cabecera **es** el albarán: las líneas se añadirán después al mismo agregado. Nombrarla `SalesNoteHeader` obligaría a renombrar al crecer. |

### Decisiones de diseño

- **ADR-007 (dos caminos) en todas partes.** Cada VO y la entidad exponen constructor
  canónico público con cuerpo vacío (bypass, para la hidratación desde ERP) y una
  factoría `create(...)` validada (camino DTO → Domain). Ninguna validación vive en el
  constructor canónico.
- **Excepciones de dominio en `note/domain/exception/`**, no junto al VO. Es la
  convención de `customer/` (`InvalidCustomerException`, `InvalidCreditRiskException`,
  `InvalidGroupCodeException`). Se usan **dos** clases para no multiplicar ficheros:
  - `InvalidSalesNoteException(String fieldName)` — violación de obligatoriedad.
  - `InvalidSalesNoteValueException(String fieldName, String value, String reason)` —
    violación de rango/formato.
- **El dominio es Java puro.** Sin `org.springframework.*`, sin `jakarta.persistence.*`,
  sin Lombok.
- **Identidad de negocio** = `exercise` + `series` + `number` (equivalente al
  "Year+Number" de RF-7). `equals`/`hashCode` se apoyan en esa clave, como en
  `Customer`.
- **`domain/valueobjects/` plano**, replicando `customer/` (el guard de arquitectura de
  `sales/` trata `domain/valueobjects` como hoja).
- **Moneda**: `Amount` lleva su propia `Currency` (de `shared`). El `SalesNote` expone
  además una `Currency` de documento (opcional en este boceto).

### Fuera de alcance

- Líneas del albarán (`SalesNoteLine`) y sus importes.
- DTO, caso de uso, mapper, adaptador ERP, entidad JPA, controlador.
- El contrato real de `ErpSalesNoteGateway` (sigue vacío: inventarlo es deuda).
- Cualquier comando Git.

## Checklist de tareas

- [x] **T1** — Feature document `odd/tasks/sales-note-header-draft.md` creado.
- [x] **T2** — `shared/domain/valueobjects/money/Amount.java` +
      `InvalidAmountException.java` (VO monetario; **única** ampliación de `shared`).
- [x] **T3** — `note/domain/exception/`: `InvalidSalesNoteException`,
      `InvalidSalesNoteValueException`.
- [x] **T4** — VOs de identificación y ciclo de vida: `Exercise`, `BillingSeries`,
      `NoteNumber`, `NoteReference`, `NoteText`.
- [x] **T5** — VO de cliente: `SalesCustomer`.
- [x] **T6** — VOs fiscales: `VatRate`, `DocumentVatRates`, `VatExemption`,
      `Withholding`, `TaxConfiguration`.
- [x] **T7** — VOs de transporte: `Carrier`, `PackageCount`, `Weight`, `Tracking`,
      `ShippingDetails`.
- [x] **T8** — Entidad `note/domain/entities/SalesNote.java`.
- [x] **T9** — Tests unitarios: un test por VO (convención de `customer/`), un test de
      la entidad `SalesNote`, y un test de `Amount` en `shared`.
- [x] **T10** — Verificación: `./mvnw -pl shared install -DskipTests` (para que `sales`
      resuelva el JAR nuevo) + `./mvnw -pl sales test`.
- [x] **T11** — Índice ODD (`odd/README.md`): fila en la sección `sales`.
- [x] **T12** — Cerrar el documento: `status: closed` y checklist completo.

## Criterios de aceptación

- `./mvnw -pl sales test` termina con 0 fallos (ciclo único de verificación).
- `./mvnw -pl shared test` termina con 0 fallos.
- `grep -rn 'org.springframework\|jakarta.persistence' sales/src/main/java` → vacío.
- `grep -rn 'Lombok\|@Data\|@Builder' sales/src shared/src` → vacío.
- Ningún VO del subdominio `note` referencia el subdominio `invoice`
  (guard `sales_subdomains_do_not_reference_each_other`).
- Todo VO con invariante propia tiene constructor canónico con cuerpo vacío y una
  factoría `create(...)` validada (ADR-007).
- La entidad `SalesNote` es `public final class` con constructor canónico público
  (asignación pura) y `create(...)` que sólo exige los sub-VOs obligatorios.

## TDD mode

**Aplicable — TDD estricto.** Hay invariantes de dominio verificables (`Exercise`
fuera de rango, `NoteNumber` no positivo, `BillingSeries` por código, resolución a 0%
del IVA exento, importe de portes con IVA normal, clave de identidad de la entidad). El
runner es `./mvnw -pl sales test` (JUnit 5 + AssertJ). No hay dependencias externas
que mockear: el dominio es Java puro, así que **no se mockea nada**.

## Estado

**CLOSED** — T2..T12 completados. Verificación en verde.

## Verificación

Ciclo único de verificación (el owner pidió un único ciclo, sin iteración recursiva):

```
./mvnw -pl shared install -DskipTests -q   → exit 0
./mvnw -pl shared test                     → Tests run: 768, Failures: 0, Errors: 0, Skipped: 0
                                            BUILD SUCCESS
./mvnw -pl sales test                      → Tests run: 74, Failures: 0, Errors: 0, Skipped: 0
                                            BUILD SUCCESS
```

Desglose de `sales` (74): `SalesNoteTest` 11, `ShippingDetailsTest` 5, `TaxConfigurationTest` 6,
`VatRateTest` 5, `DocumentVatRatesTest` 4, `TrackingTest` 4, `WeightTest` 4, `BillingSeriesTest` 4,
`ExerciseTest` 3, `NoteNumberTest` 3, `NoteReferenceTest` 3, `NoteTextTest` 3, `SalesCustomerTest` 3,
`CarrierTest` 3, `PackageCountTest` 3, `WithholdingTest` 3, `VatExemptionTest` 1,
`ApplicationLayerDependencyTest` 6 (guard preexistente, sigue en verde).

El guard `sales_subdomains_do_not_reference_each_other` sigue en verde: el subdominio
`note` no referencia al subdominio `invoice`.

Comprobaciones de aceptación (todas vacías = correcto):

```
grep -rn "org.springframework\|jakarta.persistence" sales/src/main/java   → vacío
grep -rn "Lombok\|@Data\|@Builder" sales/src shared/src                   → vacío
grep -rn "fromStorage\|rehydrate\|unsafe\|bypass" sales/src/main/java      → vacío
```

### Desviaciones respecto al contrato inicial

- `Exercise.create` compone el mensaje con las constantes `MIN`/`MAX` en lugar del
  literal. El mensaje resultante es idéntico.
- `VatRate.create` y `Weight.create` pasan `value.toPlainString()` como valor de la
  excepción (el parámetro es `String`).
- `ShippingServiceName.create(null)` devuelve `null` en lugar de lanzar, así que
  `Carrier.create` hace su propio null-check del nombre.

## Follow-ups

1. **Consistencia base/importe de IRPF.** `Withholding` no verifica que
   `amount == base * rate%`. Decisión deliberada de boceto: el importe redondeado que
   almacena el ERP puede no coincidir con el cálculo exacto. Dejar la regla fuera del
   VO hasta que exista el dato real.
2. **`DocumentVatRates` en modo bypass puede sostener un `Map` mutable.** Sólo
   `create(...)` devuelve una copia inmutable. Revisar cuando exista el mapper
   Entity → Domain.
3. **Moneda del documento.** `SalesNote.currency` es opcional y `Amount` lleva la suya.
   Cuando existan totales de cabecera, habrá que decidir si la moneda del documento
   manda sobre la de cada importe.
4. **Líneas del albarán.** `SalesNote` es sólo la cabecera; `SalesNoteLine` (importes,
   IVA por línea, descuento) es el siguiente incremento natural del agregado.
5. **Mapeo régimen → exento.** La tabla real (`R3`, `R4`, `R5`, `R6`, `R8`, `R9`, `S2`,
   `S7`, `S8`, `S9`, `SB`, `SC`, `SD`, `V2` → `E`) vive hoy en
   `provider/.../ProviderVatRegimeColumnTranslator`. Cuando `note` necesite derivar la
   exención desde el régimen, el mapeo debe ir al adaptador, no al dominio.

## Próximo paso

Tras el cierre de este boceto: modelar las **líneas** del albarán
(`SalesNoteLine` + importes + IVA por línea) y, en paralelo, el contrato real de
`ErpSalesNoteGateway` para RF-7.

## Ficheros relevantes

- `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/money/Amount.java` —
  VO monetario (valor + `Currency`).
- `sales/src/main/java/com/digalco/erp/sales/note/domain/entities/SalesNote.java` —
  cabecera del albarán.
- `sales/src/main/java/com/digalco/erp/sales/note/domain/valueobjects/` — VOs del
  subdominio `note`.
- `sales/src/main/java/com/digalco/erp/sales/note/domain/exception/` — excepciones de
  dominio de `note`.
