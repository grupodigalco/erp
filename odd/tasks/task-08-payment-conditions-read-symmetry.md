---
id: task-08-payment-conditions-read-symmetry
module: transversal
title: "TASK-08: completar la simetría de PaymentConditionsColumnTranslator en la lectura de PRIPAG y NUMPAG"
status: closed
updated: 2026-11-09
rf: RF-4, RF-5, RF-7
---

# Tracking: TASK-08 — simetría de lectura de las condiciones de pago (`PRIPAG` / `NUMPAG`)

> **Scope:** `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/paymentmethods/mapper/PaymentConditionsColumnTranslator.java`
> (+ su test), `customer/.../mapper/payment/PaymentMethodMapper.java`,
> `provider/.../mapper/payment/ProviderPaymentMethodMapper.java`,
> `sales/.../mapper/commercial/SalesNoteCommercialConditionsMapper.java`
> (+ sus tests).
> **Reference:** auditoría SOLID & DRY (TASK-08), ADR-028 §2.1 (el traductor único y simétrico
> de las condiciones de pago).
> **Out of scope:** el dominio de la forma de pago (`shared/domain/valueobjects/payment/`), la
> tabla `forpag`, el write path (ya delega) y cualquier otro módulo.

## Objective

Cerrar la última asimetría de **ADR-028 §2.1**: `PaymentConditionsColumnTranslator` es
declarado como la **única** implementación simétrica de las columnas de condiciones de pago
de Wingest (`NUMPAG`, `PRIPAG`, `ENTPAG`, `DIAPAG1`, `DIAPAG2`), pero su simetría sólo
cubre la familia `DIAPAG1`/`DIAPAG2`. La regla de lectura de `PRIPAG` y `NUMPAG` vive
triplicada en tres módulos.

## Problem

La regla de lectura es: **una columna `null` o `0` significa "no informado"** → el value
object de dominio es `null` (ausencia), no un valor cero.

Está escrita, literalmente, en tres mappers:

| # | Módulo | Ubicación | Expresión actual |
|---|---|---|---|
| 1 | `customer/` | `mapper/payment/PaymentMethodMapper.java` | `(pm.getPripag() != null && pm.getPripag() != 0) ? PaymentIntervalDays.create(pm.getPripag()) : null` |
| 2 | `provider/` | `mapper/payment/ProviderPaymentMethodMapper.java` | idem (byte-idéntico, incluso el nombre del receptor `pm`) |
| 3 | `sales/` | `mapper/commercial/SalesNoteCommercialConditionsMapper.java` | idem (con el receptor `conditions` y el ternario partido en dos líneas) |

Los tres mappers **sí** delegan ya el write path y la lectura de `DIAPAG1`/`DIAPAG2` en el
traductor canónico (`PaymentConditionsColumnTranslator.paymentDays(...)`). Falta el
eslabón de lectura de `PRIPAG`/`NUMPAG`.

## Why

- La regla está en un sitio por módulo, pero **es una regla del ERP**: es el dato físico de
  Wingest (`0` = "sin installment configurado") y su significado no pertenece a
  `customer/`, `provider/` ni `sales/`.
- El bug de la asimetría ya se materializó una vez: `sales/` **no tiene** el test del
  colapso a `null` que `customer/` y `provider/` sí tienen (sólo cubre el caso presente).
  Con la regla en un sitio, el test del traductor la cubre una vez para los tres módulos.
- Un cambio en la interpretación de `0` (por ejemplo, si el ERP empezara a distinguir
  "0 installments" de "sin installments") exige hoy tres ediciones coordinadas.

## Design decisions

1. **La regla de lectura vive en el traductor canónico**, como dos métodos estáticos que
   devuelven el valor **de columna** o `null`:

   ```java
   public static Integer intervalDaysColumn(Integer pripag)   // null si pripag es null o 0
   public static Integer numberOfPaymentsColumn(Integer numpag) // null si numpag es null o 0
   ```

   El tipo de retorno es `Integer` (no `int`) porque en el read path la ausencia se
   representa con `null`, igual que ya hace `paymentDays(Integer, Integer)`.

2. **Sobrecarga con el write path, no método nuevo.** El traductor ya expone
   `numberOfPaymentsColumn(PaymentMethod)` e `intervalColumn(PaymentMethod)` para el write
   path. Los nuevos métodos overloadan el primero y son **simétricos** con él: el write path
   devuelve `0` (el default físico de la columna) y el read path devuelve `null` (la
   ausencia de dominio).

   > **Consecuencia:** la llamada `numberOfPaymentsColumn(null)` de
   > `PaymentConditionsColumnTranslatorTest` queda **ambigua** para el compilador (hay dos
   > overloads aplicables). Se resuelve con una cast explícita
   > `numberOfPaymentsColumn((PaymentMethod) null)` en ese test — una línea, sólo de test,
   > que hace explícita la intención. Ningún código de producción llama a ese overload con
   > un `null` literal.

3. **Los tres mappers delegan y desaparece el switch/default duplicado.** Cada mapper pasa
   a:

   ```java
   Integer intervalDays = PaymentConditionsColumnTranslator.intervalDaysColumn(pm.getPripag());
   Integer numberOfPayments = PaymentConditionsColumnTranslator.numberOfPaymentsColumn(pm.getNumpag());
   ```

   y conserva la construcción del value object (`PaymentIntervalDays.create(...)`,
   `NumberOfPayments.create(...)`) **sólo** cuando el valor no es `null`. Los value objects
   siguen siendo los que validan su invariante (skill `vo-construction` §2): el traductor
   **traduce**, no valida.

4. **Sin cambio de comportamiento observable.** `null` → `null`, `0` → `null`, `n` → `n`.
   Un valor negativo sigue llegando al value object y sigue siendo rechazado por él, igual
   que hoy. La única diferencia es de *ubicación* del código.

5. **El test del traductor es el que fija la regla.** Se añade una sección `ReadSide` al
   `PaymentConditionsColumnTranslatorTest` con los casos `null`, `0` y valor presente, para
   las dos columnas. Los tests de módulo que fijaban la regla (`PaymentMethodMapperTest` de
   `customer/`, `ProviderPaymentMethodMapperTest` de `provider/`) **se conservan**: siguen
   fijando que el módulo delega y produce la ausencia correcta.

## Scope (autorizado)

**Se modifican:**
- `shared/.../wingest/paymentmethods/mapper/PaymentConditionsColumnTranslator.java`
  (nuevos `intervalDaysColumn(Integer)` y `numberOfPaymentsColumn(Integer)`).
- `shared/src/test/.../PaymentConditionsColumnTranslatorTest.java` (nueva sección de
  lectura; cast explícito en la llamada ambigua).
- `customer/.../mapper/payment/PaymentMethodMapper.java`
- `provider/.../mapper/payment/ProviderPaymentMethodMapper.java`
- `sales/.../mapper/commercial/SalesNoteCommercialConditionsMapper.java`
- `docs/architecture/adr/ADR-028-unificacion-mapeo-formas-pago-wingest.md` (enmienda:
  la simetría declarada se completa).

**No se modifican:** los value objects, la entidad JPA, el write path, `forpag`.

## Checklist

- [ ] T-01 Mapa de las 3 copias de la regla de lectura
- [ ] T-02 Feature document + espejo en Engram
- [ ] T-03 Métodos canónicos de lectura en el traductor + test (RED → GREEN)
- [ ] T-04 `customer/` delega
- [ ] T-05 `provider/` delega
- [ ] T-06 `sales/` delega
- [ ] T-07 Suites `shared` + `customer` + `provider` + `sales` en verde
- [ ] T-08 ADR-028 enmendada
- [ ] T-09 Feature document en `status: closed` + índice `odd/README.md` actualizado

## Acceptance criteria

1. `PaymentConditionsColumnTranslator` expone `intervalDaysColumn(Integer)` y
   `numberOfPaymentsColumn(Integer)`, con `null` para `null` y para `0`.
2. `grep` de `getPripag() != 0` y de `getNumpag() != 0` sobre `customer/`, `provider/` y
   `sales/` → sin resultados. La regla de lectura existe **sólo** en el traductor.
3. El comportamiento observable no cambia: los mismos valores de dominio para las mismas
   columnas, incluidos los casos límite (`null` → `null`, `0` → `null`, `n` → `n`, negativo →
   rechazo del value object).
4. El write path no cambia.
5. `./mvnw -pl shared,customer,provider,sales test` en verde.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl shared,customer,provider,sales test
```

## Progress

- [x] T-01 Mapa de las 3 copias de la regla de lectura — confirmado: los tres mappers
  (customer, provider, sales) tenían el ternario `!= null && != 0` literal.
- [x] T-02 Feature document + espejo en Engram — este documento.
- [x] T-03 Métodos canónicos de lectura en el traductor + test (RED → GREEN).
- [x] T-04 `customer/` delega.
- [x] T-05 `provider/` delega.
- [x] T-06 `sales/` delega.
- [x] T-07 Suites `shared` + `customer` + `provider` + `sales` en verde.
- [x] T-08 ADR-028 enmendada (§5: la simetría declarada se completa en la lectura de `PRIPAG`/`NUMPAG`) —
  la enmienda la hizo el orquestador, fuera de la superficie de edición de esta tarea.
- [x] T-09 Feature document en `status: closed` + índice `odd/README.md` actualizado —cerrado por el
  orquestador tras la verificación del reactor completo.

## Evidencia

### RED (test primero)

`./mvnw -pl shared test -Dtest=PaymentConditionsColumnTranslatorTest` antes de
implementar:

```
[ERROR] ...PaymentConditionsColumnTranslatorTest.java:[186,57] cannot find symbol
  symbol:   method intervalDaysColumn(<nulltype>)
[ERROR] ...PaymentConditionsColumnTranslatorTest.java:[192,57] cannot find symbol
  symbol:   method intervalDaysColumn(int)
[INFO] 8 errors
[INFO] BUILD FAILURE
```

### GREEN

Después de añadir `intervalDaysColumn(Integer)` y `numberOfPaymentsColumn(Integer)` al
traductor:

```
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0 -- in intervalDaysColumn / numberOfPaymentsColumn: the PRIPAG and NUMPAG columns back into the domain
[INFO] Tests run: 28, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

### Verificación completa (JAVA_HOME = openjdk 25)

- `./mvnw install -DskipTests`: BUILD SUCCESS (reactor completo, 9 módulos).
- `./mvnw -pl shared test`: **Tests run: 1059, Failures: 0, Errors: 0, Skipped: 0** — BUILD SUCCESS.
- `./mvnw -pl customer test`: **Tests run: 486, Failures: 0, Errors: 0, Skipped: 0** — BUILD SUCCESS.
- `./mvnw -pl provider test`: **Tests run: 435, Failures: 0, Errors: 0, Skipped: 0** — BUILD SUCCESS.
- `./mvnw -pl sales test`: **Tests run: 778, Failures: 0, Errors: 0, Skipped: 0** — BUILD SUCCESS.

### Criterios de aceptación

- `grep -rn "getPripag() != 0\|getNumpag() != 0" customer/src provider/src sales/src` → **sin
  resultados** (exit 1): la regla de lectura existe sólo en el traductor canónico.
- `intervalDaysColumn(null)` → `null`; `(0)` → `null`; `(30)` → `30`.
  `numberOfPaymentsColumn((Integer) null)` → `null`; `((Integer) 0)` → `null`;
  `((Integer) 2)` → `2`. Fijado por 8 tests nuevos en la sección `ReadSide` del test del
  traductor.
- Comportamiento por módulo (ausente / cero / positivo / negativo) fijado por tests nuevos:
  - `customer/`: columna `null` → intervalo ausente; `pripag`/`numpag` negativos →
    `InvalidPaymentIntervalDaysException` / `InvalidNumberOfPaymentsException`.
  - `provider/`: ídem (ausente + negativos).
  - `sales/`: `pripag = 0` → intervalo ausente, `numpag = 0` → número de pagos ausente
    (el gap que `sales/` tenía), y los negativos → rechazo del value object.
- Write path intacto: `numberOfPaymentsColumn(PaymentMethod)`, `intervalColumn(PaymentMethod)`,
  `entryIntervalColumn(...)`, `firstPaymentDayColumn(...)` y `secondPaymentDayColumn(...)` no se
  tocaron; ningún call site de producción cambió.

### Desviaciones

1. La llamada ambigua `numberOfPaymentsColumn(null)` del test existente se resolvió con
   `numberOfPaymentsColumn((PaymentMethod) null)`, tal y como anticipaba el documento.
2. El caso negativo de `NUMPAG` se escribió como
   `numberOfPaymentsColumn(Integer.valueOf(-5))`: la forma `(Integer) -5` la parsea javac
   como la expresión `((Integer) -5)` (error "cannot find symbol: variable Integer"), no
   como un cast.
3. La enmienda de ADR-028 (T-08) **no** se ha hecho: el ADR no está en la superficie de
   edición autorizada.


### Verificación final del orquestador (reactor completo)

```
$ ./mvnw test
[INFO] Building ERP Bridge Parent 0.1.0-SNAPSHOT                                  [1/9]
[INFO] Building ERP Bridge Test Support 0.1.0-SNAPSHOT                            [2/9]
[INFO] Tests run: 47,  Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Shared 0.1.0-SNAPSHOT                                  [3/9]
[INFO] Tests run: 1069, Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Customer 0.1.0-SNAPSHOT                                [4/9]
[INFO] Tests run: 486,  Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Provider 0.1.0-SNAPSHOT                                [5/9]
[INFO] Tests run: 435,  Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Catalog 0.1.0-SNAPSHOT                                 [6/9]
[INFO] Tests run: 140,  Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Sales 0.1.0-SNAPSHOT                                   [7/9]
[INFO] Tests run: 778,  Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge Purchase 0.1.0-SNAPSHOT                                [8/9]
[INFO] Tests run: 180,  Failures: 0, Errors: 0, Skipped: 0
[INFO] Building ERP Bridge App 0.1.0-SNAPSHOT                                     [9/9]
[INFO] Tests run: 43,  Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

9 módulos, 3178 tests, 0 fallos, 0 errores.

## Next step

Enmienda de ADR-028 §2.1 (completar la simetría declarada del traductor) y cierre del
feature document por el orquestador.

Sin commit: el trabajo queda en el working tree a la espera de la revisión y de la
autorización explícita del usuario para `git commit` (AGENTS.md §9).
