---
id: task-09-postal-code-strict-country-policy
module: shared
title: "TASK-09: centralizar en shared/ la política de países con código postal estricto"
status: closed
updated: 2026-11-09
rf: RF-4, RF-5
---

# Tracking: TASK-09 — política de países con código postal estricto en "casa única"

> **Scope:** `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/geography/CountryCode.java`,
> `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/postalcodes/strategy/`
> (+ sus tests), `docs/architecture/adr/ADR-017-lookup-codigos-postales-agnostico-del-erp.md`.
> **Reference:** auditoría SOLID & DRY (TASK-09), ADR-017 §2.2/§3.1 (la política por país vive
> en el subárbol del vendor), ADR-016 §2.3 (ES estricto / PT y resto con fallback).
> **Out of scope:** el puerto `ErpPostalCodeGateway`, la factory genérica de strategies, el
> read path del lookup y cualquier otro módulo.

## Objective

Que la regla "qué países tienen política propia de código postal" tenga **una sola casa**,
en vez de tres literales `"ES"`/`"PT"` repartidos por las strategies del adaptador Wingest.

## Problem

La clasificación de países está dispersa en tres clases del adaptador:

| # | Clase | Expresión actual | Problema |
|---|---|---|---|
| 1 | `SpainPostalCodeLookupStrategy` | `"ES".equals(country.code().value())` | literal crudo |
| 2 | `PortugalPostalCodeLookupStrategy` | `"PT".equals(country.code().value())` | literal crudo |
| 3 | `OtherCountryPostalCodeLookupStrategy` | `!"ES".equals(...) && !"PT".equals(...)` | **lista negativa**: un país estricto nuevo obliga a editar esta clase Y las dos anteriores |

Además, `CountryCode` (el value object del dominio compartido) declara **una sola**
constante —`SPAIN = create("ES")`— y ninguna para Portugal, así que los literales `"ES"` y
`"PT"` no tienen dónde vivir.

`CountryCode` es un `record` validado (ADR-006 borró el enum; ADR-007 aplica la construcción
de dos vías: `create(...)` valida, el constructor canónico es el bypass). Sus constantes se
declaran con `create(...)`.

## Why

- La lista negativa de `OtherCountryPostalCodeLookupStrategy` es la forma de duplicación más
  frágil: añadir un país con política propia obliga a recordar **tres** sitios.
- El dominio compartido ya tiene el value object del código de país con una constante
  canónica para España; el literal `"PT"` en la infraestructura es la misma información
  escrita en otro idioma y otro sitio.
- ADR-017 §3.1 sitúa la política por país en el subárbol del vendor (correcto: es un hecho
  sobre los datos de Wingest, no sobre el dominio de códigos postales). Lo que falta es la
  **casa única** dentro de ese subárbol.

## Design decisions

1. **`CountryCode` gana la constante canónica de Portugal**, junto a la de España:

   ```java
   public static final CountryCode SPAIN = create("ES");
   public static final CountryCode PORTUGAL = create("PT");
   ```

   `CountryCode` no gana ningún método de lookup nuevo: `create(...)` ya es la factoría
   validada y el constructor canónico el bypass (ADR-007). No se introduce un `findByCode`
   (a diferencia de `VatRegime`, ADR-043) porque nadie lo necesita.

2. **La política vive en una clase nueva** —
   `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/postalcodes/strategy/WingestPostalCodeCountryPolicy.java`
   — con el conjunto de países con política propia y un predicado:

   ```java
   public final class WingestPostalCodeCountryPolicy {
       private static final Set<CountryCode> COUNTRIES_WITH_OWN_POLICY =
               Set.of(CountryCode.SPAIN, CountryCode.PORTUGAL);

       public static boolean isStrict(CountryCode countryCode) {
           return countryCode != null && COUNTRIES_WITH_OWN_POLICY.contains(countryCode);
       }
   }
   ```

   - `isStrict` significa **"este país tiene política propia de código postal"**: ES y PT
     tienen strategy propia; el resto usa la de fallback al país.
   - **La asimetría de fallback entre ES y PT NO cambia de sitio**: ES sigue devolviendo
     `NotFound` sin fallback y PT sigue haciendo fallback al país (ADR-016 §2.3). Esa
     asimetría vive en el `fallback(...)` de cada strategy, que es donde ya vive hoy.
     La política **clasifica**, no decide el fallback.

   > **Precisión de vocabulario.** ADR-016/ADR-017 usan "estricto" para el caso de España
   > ("ES estricto: un fallo de contención no se sustituye por una fila arbitraria"). El
   > predicado de la política usa "estricto" en el sentido de **"política propia"** (el
   > conjunto ES + PT que el enunciado de la tarea nombra). La enmienda a ADR-017 deja esta
   > distinción explícita para que nadie lea `isStrict(PT) == true` como "Portugal no hace
   > fallback".

3. **Las tres strategies consultan la política o su constante canónica:**
   - `SpainPostalCodeLookupStrategy.supports` → `CountryCode.SPAIN.equals(country.code())`.
   - `PortugalPostalCodeLookupStrategy.supports` → `CountryCode.PORTUGAL.equals(country.code())`.
   - `OtherCountryPostalCodeLookupStrategy.supports` →
     `!WingestPostalCodeCountryPolicy.isStrict(country.code())`.

   La lista negativa desaparece: el "resto" se define por **exclusión de la política**, no
   por una enumeración de literales.

4. **Comparación por value object, no por string.** `CountryCode.SPAIN.equals(code)` compara
   el value object completo; el comportamiento observable es idéntico al
   `"ES".equals(code.value())` (el `record` compara por `value()`, y `value()` es el string
   normalizado). La única diferencia observable: un `country.code()` nulo deja de lanzar
   `NullPointerException` y se clasifica como "no estricto" (fallback). Es una diferencia de
   robustez, no de comportamiento observable (un país sin código no se puede resolver en el
   ERP).

5. **Los tests de las tres strategies se conservan** y siguen fijando el mismo
   comportamiento (ES estricto sin fallback, PT con fallback, resto con fallback). Se
   **añaden**:
   - un test del predicado de la política (ES → estricto, PT → estricto, FR/DE → no
     estricto, `null` → no estricto);
   - un test de la constante `CountryCode.PORTUGAL` en `CountryCodeTest`.

## Scope (autorizado)

**Nuevo en `shared/`:**
- `shared/.../infrastructure/erp/wingest/postalcodes/strategy/WingestPostalCodeCountryPolicy.java`

**Se modifican:**
- `shared/.../domain/valueobjects/geography/CountryCode.java` (constante `PORTUGAL`).
- `shared/.../infrastructure/erp/wingest/postalcodes/strategy/SpainPostalCodeLookupStrategy.java`
- `shared/.../infrastructure/erp/wingest/postalcodes/strategy/PortugalPostalCodeLookupStrategy.java`
- `shared/.../infrastructure/erp/wingest/postalcodes/strategy/OtherCountryPostalCodeLookupStrategy.java`
- los tests de `shared/` de las tres strategies, de `CountryCode` y (nuevo) de la política.
- `docs/architecture/adr/ADR-017-lookup-codigos-postales-agnostico-del-erp.md` (enmienda).

**No se modifican:** el SPI, el template method, la factory, el wiring condicional, el puerto
ni el read path.

## Checklist

- [ ] T-01 Mapa de las 3 strategies y de sus literales
- [ ] T-02 Feature document + espejo en Engram
- [ ] T-03 `CountryCode.PORTUGAL` + test (RED → GREEN)
- [ ] T-04 `WingestPostalCodeCountryPolicy` + test (RED → GREEN)
- [ ] T-05 Las 3 strategies delegan en la política / en las constantes
- [ ] T-06 Tests de las strategies en verde
- [ ] T-07 Suite `shared` en verde
- [ ] T-08 ADR-017 enmendada
- [ ] T-09 Feature document en `status: closed` + índice `odd/README.md` actualizado

## Acceptance criteria

1. `grep` de `"ES"` y `"PT"` sobre `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/postalcodes/` → sin resultados. Los literales no aparecen en el adaptador.
2. `grep` de `"ES"` y `"PT"` sobre `shared/src/main/` → sólo la declaración de las constantes en `CountryCode`.
3. `OtherCountryPostalCodeLookupStrategy` no contiene ninguna lista negativa de países.
4. `WingestPostalCodeCountryPolicy.isStrict` devuelve `true` para ES y PT, `false` para
   cualquier otro país y para `null`.
5. El comportamiento observable no cambia: ES sin fallback (NotFound), PT con fallback al
   país, resto con fallback al país.
6. `./mvnw -pl shared test` en verde.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl shared test
```

## Progress

- [x] T-01 Mapa de las 3 strategies y de sus literales
- [x] T-02 Feature document + espejo en Engram (espejo realizado por el orquestador, topic `odd/task-09-postal-code-strict-country-policy/tasks`)
- [x] T-03 `CountryCode.PORTUGAL` + test (RED → GREEN)
- [x] T-04 `WingestPostalCodeCountryPolicy` + test (RED → GREEN)
- [x] T-05 Las 3 strategies delegan en la política / en las constantes
- [x] T-06 Tests de las strategies en verde
- [x] T-07 Suite `shared` en verde
- [x] T-08 ADR-017 enmendada (§8: la clasificación de países en casa única, con la precisión de vocabulario) —
  la enmienda la hizo el orquestador, fuera de la superficie de edición de esta tarea
- [x] T-09 Feature document en `status: closed` + índice `odd/README.md` actualizado —cerrado por el
  orquestador tras la verificación del reactor completo

## Evidencia

**RED** (`./mvnw -pl shared test`, antes de implementar):

```
[ERROR] CountryCodeTest.java:[162,35] cannot find symbol
[ERROR]   symbol:   variable PORTUGAL
[ERROR]   location: class com.digalco.erp.shared.domain.valueobjects.geography.CountryCode
[ERROR] WingestPostalCodeCountryPolicyTest.java:[15,20] cannot find symbol
[ERROR]   symbol:   variable WingestPostalCodeCountryPolicy
[ERROR] 8 errors
[INFO] BUILD FAILURE
```

**GREEN** (`./mvnw -pl shared test`):

```
[INFO] Tests run: 1069, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

**Criterios de aceptación:**

```
$ grep -rn '"ES"\|"PT"' shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/postalcodes/
(sin resultados)

$ grep -rn '"ES"\|"PT"' shared/src/main/java/
shared/.../domain/valueobjects/geography/CountryCode.java:11:    public static final CountryCode SPAIN = create("ES");
shared/.../domain/valueobjects/geography/CountryCode.java:12:    public static final CountryCode PORTUGAL = create("PT");

$ grep -n 'ES\|PT' shared/.../postalcodes/strategy/OtherCountryPostalCodeLookupStrategy.java
(sin resultados — la lista negativa desapareció)
```

Comportamiento observable sin cambios, fijado por los tests de las tres strategies (sin modificar
sus aserciones): ES → contención y `NotFound` sin `findByCountry`; PT → fallback a
`findByCountry`; resto → fallback a `findByCountry`.

Tests añadidos: `WingestPostalCodeCountryPolicyTest` (ES/PT estrictos, FR/DE no estrictos,
`null` no estricto) y `CountryCodeTest` (constante `PORTUGAL`). A los tests de las tres
strategies se añadió un caso cada uno para el país sin código (`null`): antes lanzaba
`NullPointerException`; ahora ES/PT devuelven `false` y el resto `true` (diferencia de
robustez documentada, no de comportamiento observable).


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

Enmienda de ADR-017 (§2.2 y el árbol de §2.1: la casa única de la regla) y cierre del
documento por el orquestador.

Sin commit: el trabajo queda en el working tree a la espera de la revisión y de la
autorización explícita del usuario para `git commit` (AGENTS.md §9).
