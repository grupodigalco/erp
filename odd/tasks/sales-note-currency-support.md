---
id: sales-note-currency-support
module: sales
title: "Soporte multimoneda y tipo de cambio oficial en la cabecera de SalesNote"
status: closed
updated: 2026-10-28
rf: RF-7
---

# Feature: sales-note-currency-support

## Título

Incorporar en la cabecera del albarán de venta el **soporte multimoneda** y el **tipo de
cambio oficial frente al Euro**, garantizando por invariante que **todos los importes
del documento compartan la moneda de la cabecera**.

## Contexto

`odd/tasks/sales-note-group-header-vos.md` dejó la cabecera en 12 campos, uno de ellos
un `Currency currency` (el enum de `shared`) **opcional** y sin ninguna relación con los
importes del documento. Hoy la cabecera contiene tres importes:

| Importe | Dónde vive |
| --- | --- |
| Coste de portes | `ShippingDetails.freightCost` |
| Base de la retención | `TaxConfiguration.withholding().base` |
| Importe de la retención | `TaxConfiguration.withholding().amount` |

Nada impide hoy que un albarán en euros arrastre un coste de portes en dólares. Eso es
un defecto de integridad: un documento con importes en dos divisas no se puede sumar.

Además, el albarán necesita el **tipo de cambio oficial frente al Euro** para que Datom
pueda reexpresar el documento en una moneda única aunque las líneas se denominen en
otra. El tipo de cambio es un **dato de cabecera**, no una conversión aplicada a los
importes.

### Regla de operación

El versionado lo gestiona el owner por terminal. Este feature **no ejecuta comandos
Git**.

## Decisiones de diseño

- **`DocumentCurrency` sustituye a `Currency currency` en la cabecera.** El campo se
  mantiene en la **misma posición** (el último de los 12) y la cabecera conserva las
  12 dimensiones: no se puede tener a la vez `Currency currency` y
  `DocumentCurrency currency` (mismo nombre de accessor). El accessor pasa a devolver
  el composite.
- **`DocumentCurrency` es obligatorio en `SalesNote.create(...)`.** Una divisa de
  documento no es información opcional: un albarán siempre está denominado. El valor
  "por defecto" (EUR, ratio 1) se expresa de forma explícita con
  `DocumentCurrency.euro()`, no con un default oculto dentro del agregado. El default
  del divisor vive en `DocumentCurrency.create(null, rate)`, que resuelve la divisa
  nula a EUR **antes** de resolver el tipo de cambio.
- **`Amount` de `shared` no se toca.** El soporte multimoneda no requiere cambiar el
  VO monetario: `Amount` ya lleva su `Currency`. Lo que hace falta es un **invariante
  de agregación**, no más tipos.
- **El invariante de coherencia vive en el agregado, no en los VOs.** `ShippingDetails`
  y `Withholding` no conocen la divisa del documento: no pueden opinar sobre ella. El
  agregador es quien conoce la composición completa y, por tanto, quien puede exigir
  coherencia. `SalesNote.create(...)` es el punto de entrada (ADR-007: el constructor
  canónico es bypass y no valida).
- **La coherencia se expresa con un predicado reutilizable en `DocumentCurrency`.**
  `DocumentCurrency.matches(Amount)` responde "¿este importe es de la divisa del
  documento?". Así el mismo predicado servirá para las líneas del albarán, que
  introducirán sus propios importes, sin duplicar la regla.
- **`ExchangeRate` normaliza quitando los ceros sobrantes.** Sin normalizar, el rate
  `1.00` y el rate `1.0` serían **distintos** (`BigDecimal.equals` compara escala), y
  `ExchangeRate.ONE` (que es exactamente `BigDecimal.ONE`, como pide la
  especificación) no sería igual a `create(new BigDecimal("1.00"))`. La normalización
  hace que ambas cosas sean la misma tasa, y de paso da una representación canónica
  al VO.
- **El tipo de cambio NO tiene techo de escala.** El dinero se limita a 2 decimales
  (`WithholdingRate`, `CreditRisk`, `Amount`); un tipo de cambio necesita más
  precisión (`1,08735`). Limitarlo a 2 decimales sería un error de modelado.
- **`ExchangeRate.ONE` es constante e inmutable.** Los records son inmutables, así que
  compartir la instancia es seguro.
- **`forCurrency` con divisa nula lanza excepción.** "Si la moneda es EUR, devuelve
  siempre `ONE`; si no es EUR, exige rate válido" no dice qué hacer con `null`, y
  `null` no es una divisa. `DocumentCurrency.create` resuelve el `null` a EUR **antes**
  de llamar a `forCurrency`, así que la ruta de uso real nunca llega ahí.

## Fuera de alcance

- Conversión de importes entre divisas: el tipo de cambio es un dato de cabecera, no
  una operación sobre los importes. Todos los importes del documento están ya en la
  divisa de la cabecera.
- Redondeo del tipo de cambio al aplicarlo en la moneda del documento.
- Validación cruzada contra la tabla de tipos de cambio oficiales del ERP.
- Líneas del albarán (`SalesNoteLine`) y sus importes.
- DTO, mapper, caso de uso, entidad JPA, adaptador ERP.
- Comandos Git.

## Checklist de tareas

- [x] **T1** — Feature document `odd/tasks/sales-note-currency-support.md` creado.
- [x] **T2** — `note/domain/valueobjects/ExchangeRate.java` (`ONE`, `create`,
      `forCurrency`).
- [x] **T3** — `note/domain/valueobjects/DocumentCurrency.java` (`euro()`, `create`,
      `matches`).
- [x] **T4** — `SalesNote`: sustituir `Currency currency` por `DocumentCurrency
      currency` y exigirla en `create(...)`.
- [x] **T5** — Invariante de coherencia de divisa en `SalesNote.create(...)` sobre los
      tres importes de la cabecera, con `InvalidSalesNoteValueException`.
- [x] **T6** — Tests nuevos: `ExchangeRateTest`, `DocumentCurrencyTest`.
- [x] **T7** — Tests en `SalesNoteTest`: EUR por defecto, divisa extranjera con ratio, y
      rechazo de importes en divisa ajena.
- [x] **T8** — Verificación: `./mvnw -pl sales test`.
- [x] **T9** — Índice ODD (`odd/README.md`): fila en la sección `sales`.
- [x] **T10** — Cerrar el documento: `status: closed` y checklist completo.

## Criterios de aceptación

- `./mvnw -pl sales test` → BUILD SUCCESS, 0 fallos, 0 errores.
- `Amount` de `shared` **no ha sido modificado**.
- `ExchangeRate.ONE.rate()` es exactamente `BigDecimal.ONE`.
- `ExchangeRate.create` rechaza `null`, `0` y los negativos.
- `ExchangeRate.forCurrency(EUR, ...)` devuelve `ONE` siempre, incluso con `rate` nulo
  o con un ratio distinto de 1.
- `ExchangeRate.forCurrency(USD|GBP, ratio)` devuelve el ratio informado.
- `DocumentCurrency.euro()` → `EUR` + `ONE`.
- `DocumentCurrency.create(null, ...)` → `EUR` + `ONE`.
- `DocumentCurrency.create(USD, 1.1)` → `USD` + ratio `1.1`.
- `SalesNote.create` exige un `DocumentCurrency` no nulo.
- `SalesNote.create` rechaza con `InvalidSalesNoteValueException` un `freightCost`, un
  `withholding.base` o un `withholding.amount` en divisa distinta de la del documento.
- `SalesNote` conserva 12 campos.
- `grep -rn "org.springframework\|jakarta.persistence" sales/src/main/java` → vacío.
- `grep -rn "Lombok\|@Data\|@Builder" sales/src` → vacío.
- El guard `sales_subdomains_do_not_reference_each_other` sigue en verde.

## TDD mode

**Aplicable — TDD estricto.** Invariantes verificables: ratio estrictamente positivo,
resolución automática de EUR, coherencia de divisa entre cabecera e importes, y
normalización del ratio. Runner: `./mvnw -pl sales test` (JUnit 5 + AssertJ). Sin mocks:
el dominio es Java puro.

## Estado

**CLOSED** — T2..T10 completados. Verificación en verde.

## Verificación

Ciclo único de verificación (el owner pidió sólo la suite de tests, sin iteración
recursiva):

```
./mvnw -pl sales test   → Tests run: 123, Failures: 0, Errors: 0, Skipped: 0
                          BUILD SUCCESS
```

El total sube de 88 a 123 tests. Reparto: `ExchangeRateTest` 15, `DocumentCurrencyTest`
12, `SalesNoteTest` 21, y el guard `ApplicationLayerDependencyTest` 6 (preexistente, en
verde).

Comprobaciones de aceptación:

```
grep -c "private final" .../note/domain/entities/SalesNote.java   → 12
grep -rn "org.springframework\|jakarta.persistence" sales/src/main/java → vacío
grep -rn "Lombok\|@Data\|@Builder" sales/src                        → vacío
```

`shared/.../money/Amount.java` **no ha sido modificado**: el soporte multimoneda se
resuelve con un invariante de agregación, no con un cambio del VO monetario.

## Desviaciones respecto al contrato

Ninguna en el código entregado. El worker siguió una **fase roja en dos cortes** para
respetar el TDD estricto (el skill prohíbe que el rojo sea un error de compilación): un
primer corte naive sin validación/normalización/regla EUR, y un `SalesNote` sin
invariante. Rojo observado:

```
VO cut:            Tests run: 27, Failures: 15, Errors: 0
Aggregate cut:     SalesNoteTest — Tests run: 21, Failures: 3, Errors: 0
                    ("Expecting code to raise a throwable": el invariante aún no existía)
```

## Follow-ups

1. **ADR pendiente.** El invariante de coherencia de divisa del agregado y la regla
   "el euro es la moneda de referencia" son decisiones arquitectónicas que no están en
   `docs/architecture/adr/`. AGENTS.md §7 pide proponer un ADR cuando la decisión es
   relevante y no está documentada. **No se ha escrito** (quedaba fuera del alcance
   autorizado): la propuesta es un ADR-025 "divisa del documento del albarán de venta".
2. **El tipo de cambio no tiene propietario de persistencia.** `ExchangeRate` no tiene
   todavía entidad JPA ni mapper: cuando exista el mapper Entity → Domain deberá
   hidratar `DocumentCurrency` por el constructor canónico (bypass), nunca por
   `create(...)` (ADR-007 §3).
3. **El tipo de cambio oficial no se valida contra ninguna tabla.** El ratio llega del
   ERP/Datom y el dominio sólo garantiza que sea estrictamente positivo. Validarlo
   contra la tabla oficial de tipos de cambio pertenece al adaptador, no al dominio.
4. **Líneas del albarán.** `DocumentCurrency.matches(Amount)` está preparado para
   extender la coherencia de divisa a los importes de las líneas, que es el siguiente
   incremento del agregado.

## Próximo paso

Modelar `SalesNoteLine` (importes, IVA por línea, descuento) reutilizando
`DocumentCurrency.matches(Amount)` para extender la coherencia de divisa a las líneas.

## Ficheros relevantes

- `sales/src/main/java/com/digalco/erp/sales/note/domain/entities/SalesNote.java` —
  cabecera con `DocumentCurrency` y el invariante de coherencia.
- `sales/src/main/java/com/digalco/erp/sales/note/domain/valueobjects/ExchangeRate.java` —
  tipo de cambio oficial frente al Euro.
- `sales/src/main/java/com/digalco/erp/sales/note/domain/valueobjects/DocumentCurrency.java` —
  divisa del documento + su tipo de cambio.
- `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/money/Amount.java` —
  VO monetario **sin cambios**.
- `odd/tasks/sales-note-group-header-vos.md` — refactor previo (cerrado).
