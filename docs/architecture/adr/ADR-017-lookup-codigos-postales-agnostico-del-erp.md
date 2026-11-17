# ADR-017: Lookup de códigos postales agnóstico del ERP Externo

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-10-20 |
| **Promoción** | Aceptado el 2026-10-20 tras la unificación DRY del read path de códigos postales y del mapeo de errores de sync (rama `refactor/unify-postal-code-read-path`, base `fix/wingest-postal-code-redesign` @ `a0369bc`). Originado en una observación del usuario: el bridge es un puente entre Datom y un ERP Externo que puede cambiar, de modo que localizar un código postal debe ser una capacidad agnóstica del ERP, con una implementación distinta por ERP. Referencia operativa: [`odd/tasks/postal-code-read-path-unification.md`](../../odd/tasks/postal-code-read-path-unification.md). |
| **Alcance** | `shared/` (capacidad genérica de lookup + políticas por país re-escopadas al adaptador Wingest + textos de mensaje de sync) + `customer/` y `provider/` (consumo de la regla de país, read path y mappers de error). |
| **Decisiones relacionadas** | [ADR-004](./ADR-004-coexistencia-multiples-adaptadores-erp-externo.md) (coexistencia de ERPs — un ERP activo por despliegue); [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) (convención de lookup cross-ERP y subárbol de `shared/`); [ADR-008](./ADR-008-erp-gateway-naming-convention.md) (naming `Erp*Gateway` / `<Vendor>*Gateway`; su §2.3 fijó la forma del selector, sustituida por ADR-018); [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md) (**selector global `erp.adapter`** — resuelve la deuda de §4.3 y actualiza el ejemplo de código de §1.2 y §2.4); [ADR-013](./ADR-013-customer-sync-use-case-orchestration.md) y [ADR-014](./ADR-014-provider-sync-use-case-orchestration.md) (orquestación del sync en el use case; §5.4 difiere la promoción de las jerarquías `<Módulo>SyncError` a `shared/`); [ADR-016](./ADR-016-per-country-postal-code-lookup-contract.md) (**este ADR actualiza su §2.4**: el árbol de las strategies por país cambia de `shared/application/strategy/` al subárbol Wingest). |
| **Actualizado** | 2026-11-09 — enmienda: la clasificación de países con política propia pasa a tener una **casa única** (`WingestPostalCodeCountryPolicy`) y las constantes de código de país viven en el value object `CountryCode`. Ver §8.<br>2026-11-16 — enmienda: el predicado `isStrict(CountryCode)` se renombra a `hasOwnPolicy(CountryCode)` (renombre puro, sin cambio de comportamiento). Ver §8.4. |

---

## 1. Contexto

### 1.1 Lo que ya estaba bien

La capacidad de localizar un código postal ya era agnóstica del ERP y del consumidor:

```java
// shared/application/usecase/LocatePostalCodeUseCase.java
Result<PostalCodeProjection, PostalCodeError> locate(Country country, String postalCode);
```

No sabe si quien pregunta es un cliente, un proveedor o un albarán de venta, y no menciona ningún ERP. Ese contrato **no se toca**.

### 1.2 Lo que no lo era

La **política** sí estaba filtrada a la capa genérica. `shared/application/strategy/` contenía las tres estrategias por país (`Spain`, `Portugal`, `OtherCountry`) más el SPI, el template method y la factory. Pero esas tres clases no son una regla de negocio del dominio de códigos postales: son **hechos sobre los datos de Wingest**. El propio ADR-016 §3.1 lo dice sin advertir la consecuencia:

> «La asimetría es deliberada: refleja **la garantía que ofrece cada ERP** sobre sus datos, no una preferencia de estilo.»

Tres consecuencias observadas:

1. **El selector de ERP estaba a medias.** `WingestPostalCodeGateway` es condicional (`erp.adapter=wingest` — la clave vigente desde [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md); en el momento en que se escribió este ADR era `erp.shared.postalCodes.adapter=wingest`), pero `SharedConfiguration` declaraba las strategies **sin condición**. Cambiar esa propiedad no daba otro comportamiento: daba **fallo de arranque** por bean inexistente.
2. **La elección de ERP estaba dispersa en cuatro propiedades** independientes: `erp.customer.adapter`, `erp.provider.adapter`, `erp.shared.postalCodes.adapter` y `erp.shared.paymentMethods.adapter`. Cuatro interruptores que hoy coinciden por casualidad (`wingest`). **Resuelto por [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md)**: los cuatro se unifican en `erp.adapter`.
3. **La regla de derivación de país estaba escrita cuatro veces** (no tres): `customer/…/CountryColumnResolver`, `provider/…/ProviderAddressMapper`, `provider/…/ProviderIdentificationMapper` y `provider/…/WingestProviderGateway`. Cuatro copias de una regla que lee **columnas del esquema de Wingest** (`tipivacl2`, `cif`).

A eso se sumaban dos duplicaciones más: la resolución de la `PostalCodeProjection` en el read path (2 copias) y los textos de mensaje de error de sync (2 copies byte a byte).

### 1.3 Por qué ahora

ADR-004 §1 ya da por hecho que conviven dos ERPs Externos (Wingest y SQLpyme) y que sólo uno está activo por despliegue. Mientras el bridge hable con un solo ERP, la fuga es invisible; en el momento del cambio, la costura que falta es exactamente la que separa «capacidad» de «política de un ERP».

---

## 2. Decisión

### 2.1 Tres capas, dos fronteras

```
shared/
├── application/                                     ← GENÉRICO: capacidad, agnosticismo
│   ├── ports/ErpPostalCodeGateway.java              (puerto al ERP — 2 métodos, sin cambios)
│   ├── strategy/                                    ← GENÉRICO: mecanismo
│   │   ├── PostalCodeLookupStrategy.java            (SPI que implementa el adaptador)
│   │   ├── AbstractPostalCodeLookupStrategy.java    (template method: validar → contención → fallback)
│   │   └── PostalCodeLookupStrategyFactory.java     (dispatch por país)
│   ├── usecase/LocatePostalCodeUseCase(+Impl).java  (capacidad — sin cambios)
│   ├── usecase/PostalCodeProjectionResolver.java    (read path: localiza o no hay nada)
│   ├── mapper/SyncErrorMessages.java                (textos que ve Datom)
│   └── usecase/PostalCodeError.java, PaymentMethodError.java (sin cambios)
└── infrastructure/                                   ← VENDOR: política de un ERP
    └── erp/wingest/
        ├── identification/CountryCodeResolver.java  (regla tipivacl2 + cif → código de país)
        └── postalcodes/
            ├── repository/WingestPostalCodeGateway.java
            ├── strategy/                            ← AHORA AQUÍ
            │   ├── WingestPostalCodeCountryPolicy.java  (clasificación de países)
            │   ├── SpainPostalCodeLookupStrategy.java
            │   ├── PortugalPostalCodeLookupStrategy.java
            │   └── OtherCountryPostalCodeLookupStrategy.java
            └── config/WingestPostalCodeLookupConfiguration.java  (beans condicionales)
```

- **La capacidad** (`LocatePostalCodeUseCase`) y su **read path** (`PostalCodeProjectionResolver`) viven en la capa genérica: no mencionan países ni ERPs.
- **El mecanismo** (SPI, template method, factory) sigue genérico y es reutilizable por cualquier ERP.
- **La política** (qué hace ES, qué hace PT, qué hace el resto; cómo se deriva el país de las columnas de la fila) vive bajo `shared/infrastructure/erp/wingest/`.

### 2.2 La regla de país, en un sitio y con nombre de vendor

```java
// shared/infrastructure/erp/wingest/identification/CountryCodeResolver.java
public static CountryCode resolve(Integer tipivacl2, String cif) {
    if (tipivacl2 == null || tipivacl2 == 1 || tipivacl2 == 4) {
        return CountryCode.SPAIN;
    }
    if (cif == null || cif.length() < 2) {
        return CountryCode.SPAIN;
    }
    return new CountryCode(cif.substring(0, 2));
}
```

`tipivacl2` y `cif` son columnas del esquema de Wingest, y los valores `1`/`4` son **la codificación de Wingest** del régimen de IVA. No es una regla del dominio de códigos postales: es la traducción de un esquema concreto. Por eso vive en el subárbol del vendor y no en `shared/application/` ni en `shared/domain/`.

ADR-005 §"Review criteria" (una capacidad consumida por ≥2 módulos de negocio merece su propio subárbol en `shared/`) justifica el **módulo**; no justifica el carácter genérico del **paquete**. `shared/` tiene dos subárboles con significados distintos: el núcleo genérico (`application/`, `domain/`) y los adaptadores (`infrastructure/erp/<vendor>/`).

### 2.3 El read path, en un sitio

```java
// shared/application/usecase/PostalCodeProjectionResolver.java
public Optional<PostalCodeProjection> resolve(String postalCode, CountryCode countryCode) {
    if (postalCode == null || postalCode.isBlank()) {
        return Optional.empty();
    }
    Result<PostalCodeProjection, PostalCodeError> result =
            locatePostalCodeUseCase.locate(new Country(countryCode, null), postalCode);
    return result instanceof Result.Ok<PostalCodeProjection, PostalCodeError> ok
            ? Optional.of(ok.value())
            : Optional.empty();
}
```

Los dos read paths (customer y provider) hacen ahora exactamente lo mismo: código postal en blanco → sin proyección; si no, localizar; si el lookup falla → sin proyección. El read path **nunca falla por datos de referencia obsoletos** (preservado de ADR-016 §6).

### 2.4 Wiring condicional

Las strategies por país se registran en una `@Configuration` del adaptador, con el mismo selector que el gateway:

```java
@Configuration
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public class WingestPostalCodeLookupConfiguration { … }
```

> **Nota**: la clave del ejemplo cambió. Cuando este ADR se escribió era
> `erp.shared.postalCodes.adapter`; desde
> [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md) el selector es el
> global `erp.adapter`.

`SharedConfiguration` conserva únicamente la factory, el use case, el resolver del read path y el lookup de formas de pago. La factory sigue|genérica: recoge `List<PostalCodeLookupStrategy>` del contexto, así que un ERP futuro aporta sus propias strategies sin tocar la capa genérica.

Cuando no hay ninguna strategy registrada (adaptador desconocido), la factory falla con un mensaje sobre el adaptador ausente en vez de un mensaje sobre el país.

### 2.5 Los textos de mensaje, en un sitio; las jerarquías, en su sitio

`shared/application/mapper/SyncErrorMessages` es la copia única de los dos textos que Datom ve. Cada módulo conserva su `SyncErrorMapper` — idéntico byte a byte salvo `package` e imports — porque traduce al **vocabulario local** (`<Módulo>SyncError` de cada módulo).

Las jerarquías selladas `<Módulo>SyncError` de `customer/` y `provider/` **no se tocan**: ADR-013 §5.4 difiere su promoción a `shared/` hasta que aparezca un tercer consumidor cross-cutting. Ese trigger sigue abierto.

---

## 3. Rationale

### 3.1 Por qué la política es del ERP y no del dominio

«España estricta, Portugal y el resto con fallback» no describe qué es un código postal: describe **cuán completa es la tabla de referencia de cada ERP**. Un ERP con datos de CP completos en todos sus países no necesita el fallback; uno con datos parciales sí. Escribir esa regla en la capa genérica la convierte en una verdad del bridge que es falsa en cuanto cambia el ERP.

### 3.2 Por qué el SPI, el template y la factory se quedan genéricos

El flujo «validar el input → contención → fallback» y el dispatch por país son **mecanismo**, no política: cualquier ERP puede reutilizarlos. Lo que es política es el `fallback` de cada país. Separar las dos cosas permite que SQLpyme reutilice el template, lo ignore, o implemente el SPI directamente — sin que el núcleo deba cambiar.

### 3.3 Por qué el read path no puede «preferir la projection»

El read path necesita el país **antes** de poder buscar: el lookup se scopea por país. El ámbito de búsqueda no puede depender del resultado de la búsqueda. En `provider` la tabla `proveedo` no tiene columnas de país (`ProviderEntityAddress` sólo tiene `CALL1`, `CALL2`, `CODPOS`, `USUPROP`), así que su ámbito de búsqueda es forzosamente la regla del CIF. Donde sí aplica «projection primero» es en el mapeo a dominio (`CountryColumnResolver.resolveCountry`, `ProviderAddressMapper.resolveCountry`, `ProviderIdentificationMapper.resolveCountry`), y ahí ya era `projection ?? fallback` en los tres módulos.

### 3.4 Por qué `PostalCodeProjectionResolver` es una clase y no un método del use case

`LocatePostalCodeUseCase` es un contrato de capacidad: localiza o falla con un error tipado. «Si no hay datos de referencia, no hay proyección» es una **política del lado que lee**, no una variante de la capacidad. Mezclarlas ensuciaría el contrato (`Result` vs. `Optional`) que ADR-016 §6 declara preservado.

---

## 4. Consecuencias

### 4.1 Positivas

- **La costura del ERP existe de verdad**: cambiar `erp.adapter` ya no rompe el arranque — selecciona (o no) un conjunto de policies. Un ERP futuro trae sus propias strategies y su gateway; el núcleo no se toca.
- **Cada regla tiene una casa**: derivación de país, resolución de projection del read path y textos de mensaje tienen una copia cada una, y cada una está en la capa que le corresponde.
- **La política por país es legible en el sitio del adaptador**: quien lea `shared/infrastructure/erp/wingest/postalcodes/strategy/` ve exactamente qué garantiza Wingest sobre sus datos.
- **La cobertura de provider mejora**: la regla de país no tenía ningún test en `provider/`; ahora hay un caso (CIF con prefijo PT → `Country(code="PT")`) que pinea el comportamiento unificado.

### 4.2 Negativas (aceptadas)

1. **La regla de país se prueba en `shared/`, no en el módulo que la consume.** `customer/` y `provider/` delegan; sus tests fijan que la delegación ocurre (que la entidad se lee bien), no la rama de la regla. Es el precio de que la regla sea una sola.
2. **Los `switch` de los `SyncErrorMapper` siguen duplicados** (3 ramas cada uno). Es intencionado: traducen a la jerarquía local, que ADR-013 §5.4 mantiene local. La duplicación *de textos* —la que Datom ve— sí está unificada.
3. **Los tests de `country/` y `provider/` pierden unos casos**: los que probaban la regla han migrado al test del helper compartido. La cobertura equivalente, no idéntica.
4. **El read path de provider ahora tolera un `address` nulo** donde antes habría lanzado `NullPointerException`. `ProviderEntity` inicializa el embeddable en la declaración del campo, así que el caso no se da en producción; es una diferencia de robustez, no de comportamiento observable.
5. **Siguen existiendo cuatro propiedades `erp.*.adapter`.** Ver §4.3. → **RESUELTO por [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md)** (2026-10-21): las cuatro se unifican en `erp.adapter`.

### 4.3 Deuda observada (fuera de alcance)

Registro histórico de deudas. Cada entrada indica su estado actual; las
resueltas **no se borran** (son el rastro de lo que se decidió).

| Deuda | Estado | Resuelta en |
|---|---|---|
| **Cuatro selectores de ERP** (`erp.customer.adapter`, `erp.provider.adapter`, `erp.shared.postalCodes.adapter`, `erp.shared.paymentMethods.adapter`). Un ERP activo por despliegue (ADR-004) sugiere **un** interruptor. Unificarlos es un ADR propio: ADR-008 §2.2 fija la forma `erp.<module>.adapter`, y `shared/` no es un módulo de negocio sino un contenedor de capacidades. | **RESUELTO** | [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md) (2026-10-21) — un selector global `erp.adapter` para todos los módulos y capacidades. |
| **Las rutas del skill `clean-architecture` §5 están desactualizadas**: documenta `shared/infrastructure/external/projection/` y una cascada de 3 pasos; el código usaba `shared/infrastructure/erp/projection/` y el contrato de ADR-016. El skill debe re-verificarse contra los ADRs (AGENTS.md §8.3). | **RESUELTA** | [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md) (2026-10-26) — el skill §5 (núcleo, anti-patrón, árbol de ejemplo, diagnóstico nº 8, tabla de decisión) documenta ya `shared/application/projection/` y el contrato de ADR-016; la banda de paso del skill pasa de "7/7" a "8/8" (la tabla tiene 8 diagnósticos). |
| **Las rutas de adapter en ADR-005 están desactualizadas**: ADR-005 §2.2, §3 y §6 hablan de `shared/infrastructure/external/<erp>/`; el código real usa `shared/infrastructure/erp/<erp>/`. | **ABIERTA** | — |

---

## 5. Alternativas consideradas

### 5.1 Mover también el SPI, el template y la factory al subárbol Wingest

**Rechazada**: el flujo y el dispatch son reutilizables por cualquier ERP. Moverlos convertiría `shared/application/` en un paquete de Wingest, que es exactamente la fuga que este ADR cierra. Con el SPI genérico, un ERP futuro puede aportar sus propias strategies y la factory las recoge sin cambios.

### 5.2 Dejar las strategies donde estaban y añadir sólo un adapter de política

**Rechazada**: habría dejado la política en la capa genérica y añadido indirección sin mover el problema.

### 5.3 Un único `ErpPostalCodeLookupGateway` que implemente el SPI por ERP

**Rechazada**: mezcla dos responsabilidades en un puerto. El puerto `ErpPostalCodeGateway` lee datos de referencia (2 métodos, `Optional`, sin `Result` — ADR-005); la política de lookup es otro nivel. Mantenerlos separados deja que el puerto cambie (p. ej. a una API REST) sin tocar la política.

### 5.4 Promover las jerarquías `<Módulo>SyncError` a `shared/` para eliminar la duplicación de golpe

**Rechazada**: ADR-013 §5.4 difiere explícitamente esa promoción hasta que exista un tercer consumidor cross-cutting. El trigger sigue abierto; este ADR no lo cierra.

### 5.5 Mover la regla `tipivacl2`/`cif` al núcleo genérico de `shared/`

**Rechazada**: el núcleo no puede conocer columnas de un ERP. Cuando llegue SQLpyme, traerá su propia derivación (probablemente de otro tipo de dato) y el núcleo seguirá igual.

---

## 6. Comportamiento preservado

| Comportamiento | Estado |
|---|---|
| Contrato por país (ES estricto / PT y resto con fallback) | preservado (ADR-016 §2.3 intacto) |
| Puerto `ErpPostalCodeGateway` con 2 métodos | preservado |
| `LocatePostalCodeUseCase.locate(Country, String)` | preservado (misma firma, mismo `Result`) |
| Regla de derivación de país (mismos valores para los mismos datos) | preservado (byte a byte) |
| `codpos` persistido = `projection.codpos()` | preservado |
| El read path nunca falla por datos de referencia obsoletos | preservado |
| Los dos textos de mensaje que ve Datom | preservados (mismo string; ahora con una sola copia) |
| Jerarquías `<Módulo>SyncError` de cada módulo | intactas (ADR-013 §5.4) |
| `SharedConfiguration` como punto de wiring de `shared/` | preservado (más una `@Configuration` de vendor) |
| Clave de selección del ERP | **cambiada**: de `erp.shared.postalCodes.adapter` a `erp.adapter` (ADR-018) — es el único cambio observable de este ADR |

---

## 7. Cross-references

- **ADR-004** — coexistencia de ERPs: un ERP activo por despliegue, seleccionado por configuración. Este ADR hace que esa selección tenga efecto real también para el lookup de códigos postales.
- **ADR-005** — convención de lookup cross-ERP: los puertos viven en `shared/application/ports/`, los adaptadores en `shared/infrastructure/erp/<vendor>/`. Este ADR aplica la misma frontera al **tercer** nivel: las políticas por país.
- **ADR-008** — naming `Erp<Capability>Gateway` / `<Vendor><Capability>Gateway` y selector `erp.<module>.adapter` (forma sustituida por ADR-018). `WingestPostalCodeLookupConfiguration` usa `erp.adapter`, el mismo selector que `WingestPostalCodeGateway`.
- **ADR-018** — **selector único de adaptador**: unifica las cuatro propiedades `erp.*.adapter` en `erp.adapter`. Resuelve la deuda de §4.3 y actualiza el ejemplo de §2.4.
- **ADR-016** — **§2.4 queda sustituido**: el árbol de las strategies por país pasa de `shared/application/strategy/` a `shared/infrastructure/erp/wingest/postalcodes/strategy/`. El contrato por país (§2.3), el puerto (§2.1) y el comportamiento del `codpos` persistido (§2.6) no cambian.
- **ADR-013 / ADR-014** — la orquestación del sync sigue en el use case de cada módulo; el lookup es una capacidad de `shared/` que ambos orquestan.
- **AGENTS.md §2.1** — las proyecciones de datos de referencia viven en `infrastructure/`; `PostalCodeProjection` es una de ellas y la consumen tanto la capa genérica como los adaptadores.

---

*Fin de ADR-017. Estado: ACCEPTED.*

---

## 8. Enmienda (2026-11-09): la clasificación de países, en casa única

§3.1 ya-era la **decisión** correcta (la política por país es un hecho sobre los datos de
Wingest, no una verdad del dominio de códigos postales, y por eso vive en el subárbol del
vendor). Lo que faltaba era la **casa única** dentro de ese subárbol: la regla "qué países
tienen política propia" estaba escrita en tres clases del adaptador.

| Clase | Expresión anterior |
|---|---|
| `SpainPostalCodeLookupStrategy` | `"ES".equals(country.code().value())` |
| `PortugalPostalCodeLookupStrategy` | `"PT".equals(country.code().value())` |
| `OtherCountryPostalCodeLookupStrategy` | `!"ES".equals(...) && !"PT".equals(...)` — **lista negativa** |

La lista negativa era la forma de duplicación más frágil: un país con política propia
nuevo obligaba a editar **tres** sitios, y olvidar uno convertía al nuevo país en un
"resto" con fallback al país.

### 8.1 Qué cambia

1. **`CountryCode` gana la constante canónica de Portugal.** El value object del dominio
   compartido ya declaraba `SPAIN = create("ES")`; ahora declara también
   `PORTUGAL = create("PT")`. Los literales `"ES"` y `"PT"` dejan de existir en el
   adaptador y sólo viven en la declaración de las constantes. No se añade ningún método
   de lookup nuevo: `create(...)` ya es la factoría validada y el constructor canónico el
   bypass (ADR-007).

2. **Nace `WingestPostalCodeCountryPolicy`** en
   `shared/infrastructure/erp/wingest/postalcodes/strategy/`, con el conjunto de países con
   política propia (`SPAIN`, `PORTUGAL`) y el predicado `hasOwnPolicy(CountryCode)`.

3. **Las tres strategies consultan la política o su constante canónica**: España y Portugal
   se identifican con `CountryCode.SPAIN` / `CountryCode.PORTUGAL`; el resto se define por
   **exclusión** (`!hasOwnPolicy(...)`), de modo que la lista negativa desaparece.

### 8.2 Precisión de vocabulario

`hasOwnPolicy` significa **"este país tiene política propia de código postal"** (ES y PT);
el resto de países usa la política de fallback al país. **No** significa "este país no hace
fallback": esa asimetría entre ES y PT **no cambia** y sigue viviendo donde ADR-016 §2.3
la|colocó — en el `fallback(...)` de cada strategy (ES devuelve `NotFound` sin fallback; PT
hace fallback al país). La política **clasifica**; no decide el fallback.

### 8.3 Comportamiento preservado

| Comportamiento | Estado |
|---|---|
| ES estricto (sin fallback al país) | preservado |
| PT con fallback al país | preservado |
| Resto de países con fallback al país | preservado |
| `LocatePostalCodeUseCase.locate(Country, String)` | preservado (misma firma, mismo `Result`) |
| Puerto `ErpPostalCodeGateway` con 2 métodos | preservado |

Una única diferencia, de robustez y no de comportamiento observable: un `country.code()`
nulo antes lanzaba `NullPointerException` (al invocar `.value()` sobre `null`) y ahora se
clasifica como "país sin política propia" (fallback). Un país sin código no se puede
resolver en el ERP de todos modos.

### 8.4 Enmienda (2026-11-16): el predicado se renombra a `hasOwnPolicy`

El predicado de `WingestPostalCodeCountryPolicy` pasa de `isStrict(CountryCode)` a
`hasOwnPolicy(CountryCode)`.

**Por qué.** `COUNTRIES_WITH_OWN_POLICY = {ES, PT}` declara qué países **tienen una clase de
strategy propia**, no qué países carecen de fallback. El nombre `isStrict` invitaba a leer lo
contrario —"este país es estricto, luego no hace fallback"—, lectura que contradice el
comportamiento real: PT sí hace fallback al país (ADR-016 §2.3) y la asimetría vive, como
siempre, en el `fallback(...)` de cada strategy. `hasOwnPolicy` dice exactamente lo que el
predicado hace: clasificar.

**Alcance.** Renombre puro, sin cambio de comportamiento: misma firma, misma semántica,
mismo conjunto `COUNTRIES_WITH_OWN_POLICY`, misma tolerancia al `null`. La §8.2 se actualiza
para usar el nombre nuevo conservando su precisión semántica.

Tracking: [`odd/tasks/task-09-postal-code-strict-country-policy.md`](../../../odd/tasks/task-09-postal-code-strict-country-policy.md).
