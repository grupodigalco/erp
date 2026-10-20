# ADR-016: Per-Country Postal-Code Lookup Contract

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-10-20 |
| **Promoción** | Aceptado el 2026-10-20 tras el rediseño del lookup de códigos postales (rama `fix/wingest-postal-code-redesign`, 13 commits). Originado en un defecto detectado en producción por el usuario: al sincronizar un cliente con un código postal inexistente, el bridge guardaba el valor crudo del operador en lugar del verificado — violando el FK de `poblacio` en el ERP Externo. Referencia operativa: [`odd/tasks/postal-code-lookup-redesign.md`](../../odd/tasks/postal-code-lookup-redesign.md). |
| **Alcance** | `shared/` (lookup de códigos postales y su contrato por país) + `customer/` y `provider/` (consumo en el write path y resolución en el read path). El read path unificado de ambos módulos es un follow-up aparte (`odd/tasks/`), no parte de este ADR. |
| **Decisiones relacionadas** | [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) (convención de lookup cross-ERP — este ADR **actualiza** su sección "Postal-code lookup as the canonical example", que describía la cascada de 3 pasos ya eliminada); [ADR-006](./ADR-006-open-country-code-in-customer-sync.md) (country code alpha-2); [ADR-009](./ADR-009-politica-truncado-campos-sync-erp.md) (truncado vs round-trip); [ADR-013](./ADR-013-customer-sync-use-case-orchestration.md) y [ADR-014](./ADR-014-provider-sync-use-case-orchestration.md) (orquestación del sync en el use case). |
| **Actualizado** | Inicial. No hay versión anterior. |

---

## 1. Contexto

### 1.1 El síntoma

El bridge sincroniza clientes y proveedores contra el ERP Externo. En la tabla `poblacio` del ERP Externo viven los códigos postales **junto a** población, provincia y país. La columna `codpos` de la fila de cliente (`cliente`) y de la fila de proveedor (`proveedo`) apunta a esa tabla: **no se puede guardar un código postal que no exista en `poblacio`**.

`AddressMapper.toEntity` (customer) escribía:

```java
w.setCodpos(address.postalCode().value());   // input crudo del operador
```

La `PostalCodeProjection` — que el lookup ya había resuelto contra `poblacio` — se usaba para `pob`, `estado` y `pais` (líneas 43-45) pero **no** para `codpos`. El resultado: la búsqueda en base de datos se hacía, devolvía un `codpos` verificado, y ese valor se descartaba. Se guardaba lo que el operador había tecleado.

Reproducción reportada por el usuario: alta de cliente con `codpos = "41567"` (no existe en España; en `poblacio` está `"E-41567"`). El cliente se guardó con `"41567"` — un valor sin fila en `poblacio`.

El módulo `provider/` no tenía el defecto: `ProviderAddressMapper` ya escribía `projection.codpos()`. Customer era el único desalineado.

### 1.2 Por qué la cascada de 3 pasos nunca abortaba

La cascada vigente era `findByFullCode` → `findByPrefix` (2 dígitos) → `findByCountry`, orquestada en `LocatePostalCodeUseCaseImpl`. El tercer paso —"el primer código postal del país"— **siempre encontraba algo**: `findFirstByCodpaisOrderByCodposAsc("ES")` devuelve fila mientras el país tenga un solo código postal en `poblacio`, y España tiene decenas de miles.

Consecuencia: el paso de error (`PostalCodeError.NotFound`) era prácticamente inalcanzable para cualquier país poblado. El `422` que el bridge documentaba como "código postal no encontrado" no ocurría nunca; en su lugar se guardaba el input crudo. **El fallo no era un caso borde del fallback — era el camino normal.**

### 1.3 La segunda duplicación

`WingestProviderGateway.resolveProjectionForRead` ya resolví­aba la proyección del read path pasando por `LocatePostalCodeUseCase`. `PostalCodeProjectionResolver` (customer) llamaba al puerto directamente con `findByFullCode`. Los dos módulos resolvían lo mismo por rutas distintas.

### 1.4 Línea de base (commit `976a88f`)

| Métrica | Antes |
|---|---|
| Métodos de `ErpPostalCodeGateway` | 3 (`findByFullCode`, `findByPrefix`, `findByCountry`) |
| Pasos del lookup | 3 (exacto → prefijo 2 dígitos → país) |
| Comportamiento por país | ninguno — misma cascada para todos |
| `codpos` persistido | input crudo del operador (customer) / `projection.codpos()` (provider) |
| Ramas de código postal en `poblacio` | `LIKE '41%' OR 'E41%'` — la segunda nunca matcheaba (los CP españoles llevan guion: `E-41567`) |
| Divulgación del error | imposible en la práctica (§1.2) |

## 2. Decisión

### 2.1 El puerto se queda con dos primitivos

```java
public interface ErpPostalCodeGateway {
    Optional<PostalCodeProjection> findByCodeContaining(Country country, String postalCode);
    Optional<PostalCodeProjection> findByCountry(Country country);
}
```

`findByFullCode` y `findByPrefix` se eliminan. Se conservan los dos métodos que **devuelven un `codpos` que existe en `poblacio`**: el primero busca una fila cuyo `codpos` **contenga** el código buscado; el segundo, la primera fila del país. Sin `Result` — ADR-005 §"Why ports do NOT wrap reference-data reads in `Result<T, E>`".

El adapter Wingest mapea el primero al método derivado `findFirstByCodpaisAndCodposContainingOrderByCodposAsc` y el segundo a `findFirstByCodpaisOrderByCodposAsc`. Sin JPQL a mano: la semántica de contención y el orden viven en el nombre del método derivado.

### 2.2 El primer paso es idéntico en todos los países

```
WHERE codpais = :pais
  AND codpos LIKE CONCAT('%', :postalCode, '%')
ORDER BY codpos ASC
LIMIT 1
```

Contención, no igualdad, y el primer resultado por `codpos ASC`. Tres razones:

1. **Sufijos de multi-ciudad.** `poblacio` codifica las poblaciones que comparten código postal como filas distintas: `15690`, `15690/1`, `15690/n`. Un CP exacto no las abarca; la contención sí, y el orden hace que `15690` (la fila "principal") gane a `15690/1`.
2. **Prefijos de país.** España y Francia comparten numeración de 5 dígitos; Wingest los desambigua con prefijos (`E-41567`, `F-75001`). La contención matchea `E-41567` a partir de `41567` sin que el bridge tenga que saber la regla de prefijos.
3. **Orden determinista.** `ORDER BY codpos ASC` garantiza que el mismo input produzca siempre la misma fila.

El bridge **no interpreta** códigos postales: no los valida, no los normaliza, no los transforma. Solo los localiza.

### 2.3 El fallback depende del país

| País | Paso 1 (contención) | Paso 2 (fallback) |
|---|---|---|
| **ES** | `findByCodeContaining` | **Error** — `PostalCodeError.NotFound` |
| **PT** | `findByCodeContaining` | `findByCountry` → primer CP del país |
| **Resto** | `findByCodeContaining` | `findByCountry` → primer CP del país |

España **no** hace fallback a país. Portugal y el resto **sí**.

### 2.4 Las tres estrategias

```
shared/application/strategy/
├── PostalCodeLookupStrategy.java              (interface)
├── AbstractPostalCodeLookupStrategy.java      (template method)
├── SpainPostalCodeLookupStrategy.java
├── PortugalPostalCodeLookupStrategy.java
├── OtherCountryPostalCodeLookupStrategy.java
└── PostalCodeLookupStrategyFactory.java
```

El template method fija el flujo común — validar input → contención → delegar el fallback — y deja el fallback como el único punto de variación:

```java
public final Result<PostalCodeProjection, PostalCodeError> execute(Country country, String postalCode) {
    if (postalCode == null || postalCode.isBlank()) {
        return new Result.Error<>(new PostalCodeError.Validation("postalCode es obligatorio"));
    }
    return gateway.findByCodeContaining(country, postalCode)
            .<Result<PostalCodeProjection, PostalCodeError>>map(p -> new Result.Ok<>(p))
            .orElseGet(() -> fallback(country, postalCode));
}
```

España implementa `fallback` como `Error(NotFound)`. Portugal y Resto lo implementan como `fallbackToCountry(country)`.

La factory selecciona por país mediante `supports(country)`. `Other.supports()` es explícito ("no ES y no PT") en lugar de catch-all, para que el dispatch no dependa del orden de inyección de beans.

### 2.5 Beans declarados en la capa de infraestructura

Las strategies y la factory viven en `application/` y **no llevan anotaciones de Spring**: sólo `infrastructure/` puede importar Spring (ADR-002 §5). Sus beans se declaran en `SharedConfiguration` (`shared/infrastructure/config/`), junto a los del use case. Un `@Component` en `application/` rompería además el wiring de `@DataJpaTest`, cuyo component scan no alcanza `application/`.

### 2.6 El `codpos` persistido viene de la proyección

`AddressMapper.toEntity` (customer) pasa a escribir `projection.codpos()` cuando hay proyección, con el input crudo sólo como fallback defensivo. `ProviderAddressMapper` ya lo hacía. Los dos módulos escriben ahora la misma regla.

### 2.7 El read path reutiliza el mismo lookup

El read path de customer pasa a resolver la proyección por `LocatePostalCodeUseCase` — igual que el de provider — en vez de llamar al puerto con el método exacto. El puerto no recupera `findByFullCode`.

## 3. Rationale

### 3.1 Por qué España es estricto y el resto no

**España** tiene un módulo de códigos postales de pago en el ERP Externo y sus datos se actualizan solos: los códigos deberían existir todos. Un miss significa una anomalía real — un CP mal tecleado, o un hueco de datos en el ERP — y merece salir como error en vez de esconderse. Sustituirlo por "el primer CP de España" asignaría al cliente un código postal que no es el suyo: el `codpos` persistido seguiría siendo un CP válido en `poblacio` (el FK se cumpliría), pero sería **otro** CP, y el IVA se calcularía sobre una provincia que no es la del cliente. Un 422 es más honesto que un dato plausible pero falso.

**Portugal y el resto** hacen fallback al primer CP del país porque la proyección debe traer un `pais` poblado para el cálculo del IVA, y un CP del país sí es un CP válido en `poblacio` — el FK se cumple y el dato de país es correcto. El CP asignado puede no ser el del cliente, pero es un CP real de su país y su provincia no se usa para el IVA en la vía que el bridge necesita.

La asimetría es deliberada: refleja la garantía que ofrece cada ERP sobre sus datos, no una preferencia de estilo.

### 3.2 Por qué contención y no variantes de formato

La primera hipótesis fue buscar por variantes explícitas (`41567`, `E41567`, `E-41567`). Se descartó: la contención cubre esas tres y además los sufijos `/1`, `/n` y cualquier otra forma que Wingest use, sin que el bridge tenga que mantener una lista de formatos por país. El coste es que la búsqueda no puede usar un índice sobre `codpos` — asumido, dado el volumen de `poblacio`.

### 3.3 Por qué el puerto se queda con dos métodos

El bridge sólo necesita **localizar** un código postal para asignarlo a un cliente o proveedor. Ni el write path ni el read path necesitan un lookup de coincidencia exacta: el write path asigna lo que el lookup devuelve, y el read path reconstruye la proyección de la fila ya persistida. Recuperar `findByFullCode` habría significado mantener un tercer método con un consumidor que, además, no puede correcta: un CP guardado que ya no existe en `poblacio` (fichero borrado del ERP) produciría la fila `150101` en lugar de la `15010` — la fila equivocada.

### 3.4 Por qué template method y no interfaz con tres implementaciones

Las tres estrategias comparten el 90% del flujo. Con interfaz pura, ese 90% se triplicaría. El template method deja una sola copia del flujo y reduce cada estrategia a su fallback — la parte que realmente varía.

### 3.5 Por qué el error se traduce a `ValidationError` (422)

`SyncErrorMapper` (idéntico en customer y provider) traduce `PostalCodeError.NotFound` a `ErrorSincronizacion.ValidationError`, que el controller mapea a **422**. Semánticamente es un dato de entrada que contradice un invariante del ERP Externo, no un recurso ausente del bridge: el `codpos` es un recurso de `poblacio`, pero quien lo envía es el caller. La variante `ErrorSincronizacion.NotFound()` existe y no se usa aquí.

## 4. Consecuencias

### 4.1 Positivas

- **El invariante del ERP Externo se cumple**: todo `codpos` persistido existe en `poblacio`.
- **El lookup hace lo que dice**: el valor devuelto por `poblacio` es el que se persiste. La búsqueda dejó de ser decorativa.
- **Un solo sitio donde vive la regla**: paso 1, fallback, y la derivación de la estrategia. Añadir un país es una clase nueva, no un `if` en el use case.
- **Portugal y el resto quedan listos para divergir**: hoy se comportan igual, pero son clases separadas — la divergencia futura de Portugal no toca el resto.
- **El `codpos` es round-trip verificado**: el bridge no manipula códigos postales, los localiza.

### 4.2 Negativas (aceptadas)

1. **España pasa a fallar donde antes guardaba un CP arbitrario.** Un cliente español con un CP que no exista en `poblacio` devolvía 200 con un CP inventado; ahora devuelve 422. Es el comportamiento correcto, pero es un cambio observable para Datom.
2. **El mensaje de error no refleja el criterio real de búsqueda.** Dice *"ERP Externo no tiene códigos postales para el país 'ES'"*, pero la búsqueda es por contención del código dentro de ese país. Refinable a *"no se encontró el código postal 'X' para el país 'ES'"*; no es bloqueante porque el código HTTP y la semántica (`validation`) son correctos.
3. **La contención no es indexable.** `LIKE '%X%'` no puede usar un índice sobre `codpos`. El coste se asume por el volumen de `poblacio` y por la tolerancia a las variantes de formato.
4. **El `codpos` persistido puede no ser el que el operador tecleó** en Portugal y el resto, cuando se resuelve por fallback al país. El CP persistido sigue siendo válido; la correspondencia con la dirección introducida se pierde.
5. **`SyncErrorMapper` sigue duplicado** entre customer y provider (mismo mapeo, mismo mensaje). Diferido por ADR-013 §5.4, que espera un tercer consumidor cross-cutting para promover la jerarquía.

## 5. Alternativas consideradas

### 5.1 Recuperar `findByFullCode` en el puerto

**Rechazada**: mantiene un tercer método para un consumidor que no lo necesita bien. El read path que lo usaba no puede tolerate el desajuste entre "el CP que se busca" y "la fila que contiene ese CP" (fichero borrado en `poblacio` → devuelve la fila `150101`). Alinear el read path con el write path (usar el mismo lookup) resuelve el caso sin ampliar el puerto.

### 5.2 Mantener la cascada de 3 pasos

**Rechazada**: el paso de prefijo (`41%`) y la rama `LIKE 'E41%'` eran código muerto — los códigos españoles llevan guion (`E-41567`), así que `E41%` no matcheaba nunca. La contención cubre el caso real con una sola consulta.

### 5.3 Buscar por variantes de formato (`pc`, `E`+`pc`, `E-`+`pc`)

**Rechazada**: la contención cubre esas variantes y además los sufijos `/1`, `/n`, sin mantener una tabla de formatos por país.

### 5.4 Un único lookup para todos los países (sin estrategias)

**Rechazada**: el comportamiento por país es una regla de negocio (España estricta vs resto con fallback). Sin strategies, esa regla viviría como un `if` sobre el código de país dentro del use case, y Portugal no podría divergir sin tocarlo.

### 5.5 Dejar la cascada como estaba y sólo arreglar el mapper

**Rechazada**: arregla el síntoma (el `codpos` guardado) pero no el alcance real. Con la cascada vigente, España seguiría resolviendo por fallback al país — el `codpos` guardado sería un CP válido pero no el del cliente, y el 422 documentado seguiría sin ocurrir.

## 6. Comportamiento preservado

| Comportamiento | Estado |
|---|---|
| `LocatePostalCodeUseCase` como entry point del write path | preservado (misma firma: `Result<PostalCodeProjection, PostalCodeError>`) |
| `ErpPostalCodeGateway` devuelve `Optional` sin `Result` (ADR-005) | preservado |
| El read path nunca falla por datos de referencia obsoletos | preservado (devuelve `null` → los mappers usan las columnas de la entity) |
| Proveedor: el `codpos` persistido viene de la proyección | preservado |
| `PostalCodeProjection` con 5 campos (`codpos`, `city`, `province`, `country`, `countryCode`) | preservado |
| Proveedor: fallback al país en el read path | preservado (usaba `LocatePostalCodeUseCase` desde el principio) |
| El lookup se invoca sólo si `billingAddress != null` (ADR-013 §2.6) | preservado |

## 7. Cross-references

- **ADR-005** — la sección "Postal-code lookup as the canonical example" describía la cascada de 3 pasos (`findByFullCode` → `findByPrefix` → `findByCountry`) orquestada en el use case. Ese contrato queda sustituido por el de este ADR; la convención de proyección de referencia de datos, el puerto en `shared/application/ports/` y la ausencia de `Result` en el puerto se mantienen.
- **ADR-002 §5** — Clean Architecture: `infrastructure → application → domain`. De ahí que las strategies (en `application/`) no lleven anotaciones de Spring y que sus beans se declaren en `SharedConfiguration`.
- **ADR-006** — el `Country` acepta ISO 3166-1 alpha-2. El dispatch por país de la factory opera sobre `country.code().value()`.
- **ADR-009** — política de truncado: `codpos` no se trunca (la columna es `char(10)` y el valor verificado cabe).
- **ADR-013 / ADR-014** — la orquestación del sync vive en el use case de cada módulo; el lookup es una capacidad de `shared/` que ambos orquestan (ADR-005 §"Cross-module adapter pattern").
- **AGENTS.md §2.1 (exception clause)** — los ports de datos de referencia devuelven proyecciones de `infrastructure/`, no VOs de dominio.
- **SPEC.md** — RF-4 (cliente), RF-5 (proveedor): los consumidores que justifican que el lookup viva en `shared/`.

---

*Fin de ADR-016. Estado: ACCEPTED.*
