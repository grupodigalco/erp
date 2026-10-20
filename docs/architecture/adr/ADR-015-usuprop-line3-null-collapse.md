# ADR-015: UsupropFormatter `line3` null-collapse strategy

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-10-15 |
| **Promoción** | Aceptado el 2026-10-15 con la limpieza del bug latente en `UsupropFormatter.line3` (provider y customer). Originado por el "Notes for the parent" del writer de Tanda 1 (`feature/provider-mapper-test-organization`), que documentó que `postalCode + " " + city` emitía el literal `"null null"` cuando ambas partes eran `null`. Skills `tdd-strict` (RED-GREEN-REFACTOR) y `clean-architecture` (capa mapper/) guían la implementación. Referencia operativa: [`odd/tasks/provider-usuprop-line3-null-collapse.md`](../../odd/tasks/provider-usuprop-line3-null-collapse.md). |
| **Alcance** | `provider/infrastructure/erp/wingest/mapper/UsupropFormatter.java` y `customer/infrastructure/erp/wingest/mapper/address/UsupropFormatter.java` — el helper privado `line3` que compone el tercer renglón del `usuprop`. |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-007](./ADR-007-two-path-vo-construction.md) (two-path construction, patrón nz que Apply); [ADR-008](./ADR-008-erp-gateway-naming-convention.md) (vendor en el adapter); [ADR-010](./ADR-010-mapper-phase-sub-packages.md) (sub-paquetes por fase). |
| **Actualizado** | Inicial. |

---

## 1. Contexto

`UsupromFormatter.format(legalName, call1, postalCode, city, projection)` produce las cuatro líneas que alimentan la columna `usuprop` en Wingest (`proveedo.usuprop` y `clientes.usuprop`). Las cuatro líneas se unen con `String.join("\n", ...)`. Cada línea pasa por `MappingUtils.nz(...)` antes del join:

```java
// provider/.../mapper/UsupropFormatter.java (también customer/.../mapper/address/UsupropFormatter.java)
public static String format(String legalName,
                            String call1,
                            String postalCode,
                            String city,
                            PostalCodeProjection projection) {
    return String.join("\n",
            MappingUtils.nz(legalName),         // line 1 — nz OK
            MappingUtils.nz(call1),             // line 2 — nz OK
            MappingUtils.nz(line3(postalCode, city)),  // line 3 — nz sobre el resultado, no sobre las partes
            MappingUtils.nz(line4(projection))); // line 4 — nz OK
}

private static String line3(String postalCode, String city) {
    return postalCode + " " + city;            // null + " " + null → "null null"
}
```

El operador `+` con operandos `String` y `null` produce la cadena literal `"null"` para los operandos nulos (no `NPE`, no `""`). Por tanto, `line3(null, null)` devuelve `"null null"`; el `MappingUtils.nz(...)` exterior colapsa a `""` sólo si `line3` devolviera `null`, que **nunca** ocurre aquí. Resultado: la línea 3 del `usuprop` se renderiza como `"null null"` cuando ambos operandos son `null`, mientras las otras 3 líneas se colapsan correctamente a `""`.

### 1.1 Síntomas pre-ADR

- **Emisión del literal `"null null"`** en el `usuprop` cuando el bridge sincroniza un proveedor/cliente cuya dirección tiene `postalCode == null AND city == null` (caso real: dirección sólo con `cal1` y `legalName`, sin población de CP; válido en la API).
- **Falta de simetría con las otras 3 líneas** del formato. Líneas 1, 2 y 4 cada una pasa sus operandos por `nz` antes del join; línea 3 hace un join crudo y luego un `nz` exterior que no protege porque el resultado nunca es `null`.
- **Duplicación entre módulos**: el bug está copiado literal en `provider/.../mapper/UsupropFormatter.java` (línea 22-24) y en `customer/.../mapper/address/UsupropFormatter.java` (línea 23-25). Mismo helper, misma falta de guard, misma consecuencia.

### 1.2 Línea de base (commit `4adc57a` + posteriores, fin de Tanda 3)

| Métrica | Antes |
|---|---|
| Líneas `UsupropFormatter.line3` | 3 (incluye el comentario en el commit message, sin él: 1 efectiva) |
| Guardas de null-safety en `line3` | 0 |
| Tests que cubren `postalCode = null AND city = null` simultáneamente | 0 |
| Test count baseline (provider 503 + customer 612) | 1115 |
| Módulos afectados | 2 (provider, customer) |

### 1.3 Origen del descubrimiento

El writer de Tanda 1 (`feature/provider-mapper-test-organization`) documentó el bug en sus "Notes for the parent":

> The writer discovered a real production behavior: line 3 of the format (`postalCode + " " + city`) does NOT null-collapse the individual parts before concatenation, so null `postalCode` + null `city` produces the literal `"null null"` in the output. I renamed the test that exposed this to one that only validates the documented collapse paths (null call1, null projection) — see `format_null_call1_and_null_projection_collapse_via_nz`. The full null-everything case is left out because it's a documented bug surface, not a clean pin.

El writer aplicó la disciplina `tdd-strict` correctamente: **no pinear un comportamiento buggy como si fuera la verdad**. En su lugar, lo dejó fuera del scope de la tanda (test-only) y lo señaló como bug de producción para una tanda dedicada. Este ADR es esa tanda.

## 2. Decisión

Se adopta la **Opción A — `MappingUtils.nz` por operando** para `line3`. La línea defectuosa:

```java
private static String line3(String postalCode, String city) {
    return postalCode + " " + city;
}
```

se sustituye por:

```java
private static String line3(String postalCode, String city) {
    return MappingUtils.nz(postalCode) + " " + MappingUtils.nz(city);
}
```

Codificada en ambos módulos — `provider/.../mapper/UsupropFormatter.java` y `customer/.../mapper/address/UsupropFormatter.java` — con cambio de **1 línea efectiva** por archivo (la línea interna del método; la firma y los imports quedan idénticos).

### 2.1 Comportamiento tras el fix

| Inputs (`postalCode`, `city`) | Antes | Después |
|---|---|---|
| `("15010", "A Coruña")` | `"15010 A Coruña"` | `"15010 A Coruña"` (sin cambio) |
| `("15010", null)` | `"15010 null"` | `"15010 "` |
| `(null, "A Coruña")` | `"null A Coruña"` | `" A Coruña"` |
| `(null, null)` | `"null null"` ❌ | `" "` ✓ |

El artefacto `" "` cuando ambos son `null` es la consecuencia natural de "concat con separador con cada operando colapsado a `""`" — el mismo patrón que produce `" "` en cualquier `String.join(" ", "", "")` de Java. El `String.join("\n", ...)` exterior lo emite como `"\n \n..."` en el `usuprop` final, **sin la palabra `"null"`** jamás.

### 2.2 Test que pinea el fix

```java
@Test
@DisplayName("Null postalCode + null city → ' ' (single space, via nz per part) — never emits the literal 'null'")
void format_null_postalCode_and_null_city_collapse_via_nz_per_part() {
    String usuprop = UsupropFormatter.format(
            "Acme S.L.",
            "CL Real 6",
            null,
            null,
            SPANISH_PROJECTION);
    assertThat(usuprop)
            .as("line 3 must null-collapse per part (never emit the literal 'null null')")
            .doesNotContain("null")
            .isEqualTo("Acme S.L.\nCL Real 6\n \nA Coruña (España)");
}
```

El test ejerce dos invariantes: (a) el literal `"null"` no aparece nunca en la salida; (b) la composición exacta con línea 3 = `" "` queda pinned para evitar regresiones silenciosas (un futuro "cleanup" que vuelva a hacer `postalCode + " " + city` directo se rompería en la pieza exacta `isEqualTo`).

## 3. Rationale

### 3.1 ¿Por qué Opción A y no Opción B?

Opción B — `return MappingUtils.nz(postalCode + " " + city)` — **no arregla el bug**. El operador `+` con operandos `String` y `null` produce la cadena `"null"` (no `NPE`, no `""`); por tanto `null + " " + null` devuelve la cadena no-nil `"null null"`, sobre la que `MappingUtils.nz(...)` no hace nada (sólo colapsa `null` → `""`). El artefacto `"null null"` se conserva verbatim. Esta opción es **descartada por construcción**, no por preferencia: no funciona.

### 3.2 ¿Por qué Opción A y no Opción C (helper `nzJoin`)?

Opción C añade un helper `MappingUtils.nzJoin(String sep, String... parts)` reusando `Arrays.stream(parts).map(MappingUtils::nz).collect(Collectors.joining(sep))`. La simetría es elegante, pero el coste no se justifica al volumen actual:

- **1 call site por módulo** (2 en total). DRY no aprieta todavía.
- **Cambio de API de `MappingUtils`**: nuevo método público, nueva superficie de test, dos archivos duplicados (uno por módulo). Si el helper se liftase a `shared/`, sería un 3-lugar cambio (test → 3 archivos).
- **No hay un tercer call site previsto** que aproveche el helper. Las otras composiciones del codebase (e.g. `line4`, los translators de CIF, las direcciones) o no son joins con separador, o tienen shape distinto (objetos, no Strings).

El umbral para reabrir Opción C es **3+ call sites** o la aparición de un segundo join con patrón distinto al de `line3`. Mientras tanto, Opción A es la opción más barata y simétrica.

### 3.3 ¿Por qué Opción A y no Opción D (guarda explícita)?

Opción D introduce un `if/else` con 4 ramas:

```java
String p = MappingUtils.nz(postalCode);
String c = MappingUtils.nz(city);
if (p.isEmpty() && c.isEmpty()) return "";
if (p.isEmpty()) return c;
if (c.isEmpty()) return p;
return p + " " + c;
```

Cero espacios huérfanos: cuando ambos son `null`, devuelve `""` (no `" "`). Pero diverge del patrón de las otras 3 líneas:

- Líneas 1, 2 y 4 se tratan como "concat con separador, con `nz` por operando / o por row". No tienen lógica condicional; sólo composición.
- Una guarda explícita de 4 ramas en línea 3 introduce **una regla distinta** (cero espacios) sin que la spec lo pida. Es una "feature" añadida por preferencia, no por requisito.

La Opción D queda en reserva (§5.2 #3): si en una iteración futura la spec exige que línea 3 con ambos operandos `null` colapse a `""` (e.g. para evitar líneas de un solo espacio en `usuprop`), la guarda explícita es trivial de añadir en una sola línea sin tocar `MappingUtils`.

### 3.4 ¿Por qué `nz` por operando y no validación en el llamador?

El llamador (el `WingestProviderGateway` / `WingestCustomerGateway` o el facade `ProviderEntityMapper` / `CustomerEntityMapper`) podría rechazar direcciones con `postalCode = null AND city = null` antes de invocar al formatter. Pero:

- **`Result<T, E>` ya rechaza** los casos de DTO inválido (`PostalCodeError.ValidationError`, `InvalidPostalCode`, etc.). El bug existe precisamente cuando el resultado **es válido** (dirección parcial con sólo `cal1` y `legalName`, sin CP ni ciudad — válido en la API de Datom).
- **El formatter es la última trinchera antes de la columna.** Toda la lógica de "qué poner en cada línea" vive aquí; tener `line3` con null-safety incompleta es una asimetría puntual que se arregla en el sitio correcto.

### 3.5 Duplicación provider ↔ customer

`UsupropFormatter` está duplicado en `provider/` y `customer/` por la misma razón que `MappingUtils` y los translators de identificación/colarejan: cada módulo tiene su adapter Wingest completo (ADR-004, ADR-005, ADR-008). El helper privado `line3` es simétrico en ambos módulos; el fix se aplica simétrico. ADR-008 y ADR-010 ya establecieron el patrón "duplicación en el adapter vendor-específico, sin lift a `shared/`". Esta tanda sigue ese patrón.

## 4. Consecuencias

### 4.1 Positivas

- **Cero literales `"null"` en `usuprop`**, jamás. La columna queda poblada con datos reales o con `""` (vía `nz` exterior) — nunca con la palabra `"null"` que ensucia la lectura y rompe parsers downstream.
- **Simetría con las otras 3 líneas**: `line3` deja de ser la excepción. Las cuatro líneas siguen la regla "operando(s) → `nz` → join". El formatter es trivialmente legible de izquierda a derecha.
- **Mirror automático en customer**: la duplicación del bug (mismo helper, misma falta de guard) se repara en el mismo commit stack. Las dos suites quedan alineadas; el próximo writer que toque `line3` en cualquier módulo verá el patrón ya aplicado.
- **Test que pina el contrato**: el nuevo `format_null_postalCode_and_null_city_collapse_via_nz_per_part` cubre el path completo y resiste un revert silencioso.

### 4.2 Negativas (aceptadas)

1. **Artefacto `" "` cuando ambos operandos son `null`**. Una línea 3 = `" "` se ve en el `usuprop` final como `"\n \n"`. No es elegante pero es **coherente** con el patrón "join con separador con operandos vacíos". Si la spec exige `""` en ese caso, Opción D (§5.2 #3) está lista para una iteración de 4 líneas. Coste: la columna tiene un espacio huérfano en una fila que sólo contiene `legalName + cal1 + (postalCode+city) + (province(country))` colapsados.
2. **Mirror en customer implica 2 commits en lugar de 1**. Los commits separados (`fix(provider)` + `fix(customer)` + `docs(adr)`) preservan la trazabilidad por módulo. Si se fusionan en uno, la historia pierde la pista de cuál era el módulo "primario" del bug y cuál era el mirror.
3. **`MappingUtils` no gana un helper compartido**. Si en una iteración futura aparece un tercer `lineN` con la misma forma, hay que reconsiderar Opción C. La deuda es **pequeña y conocida**.

### 4.3 Neutrales

- **Ningún cambio de schema JPA**, ningún cambio de API pública (`ProviderDto` / `CustomerDto` / `Provider` / `Customer`).
- **Ningún cambio en `MappingUtils`**. La API queda igual; ningún test nuevo para el helper.
- **Ningún cambio en los gateways, use cases, controllers ni DTOs**. Sólo 1 línea de código de producción por módulo.

## 5. Alternativas consideradas

### 5.1 Opción B — `nz` sobre el resultado completo

`return MappingUtils.nz(postalCode + " " + city);`

**Rechazada por construcción (§3.1)**: el operador `+` con operandos `String` no devuelve `null` jamás. `nz("null null")` es `"null null"`. El bug persiste. No es una opción válida.

### 5.2 Opción C — helper `nzJoin(sep, parts...)` en `MappingUtils`

```java
public static String nzJoin(String sep, String... parts) {
    return Arrays.stream(parts)
            .map(MappingUtils::nz)
            .collect(Collectors.joining(sep));
}
```

**Considerada, rechazada por volumen** (§3.2): 2 call sites, 2 archivos duplicados. El umbral para reabrir Opción C es:

- 3+ call sites en un mismo módulo, **o**
- 2+ módulos con ≥ 2 call sites cada uno, **o**
- Aparición de un segundo join con patrón distinto (e.g. separador `", "` con trimming, no String crudo).

### 5.3 Opción D — guarda explícita en `line3`

```java
String p = MappingUtils.nz(postalCode);
String c = MappingUtils.nz(city);
if (p.isEmpty() && c.isEmpty()) return "";
if (p.isEmpty()) return c;
if (c.isEmpty()) return p;
return p + " " + c;
```

**Considerada, rechazada por divergencia** (§3.3): introduce una lógica condicional que las otras 3 líneas no tienen. Sin requisito de spec que lo pida, es over-engineering. Queda como reserva (§5.2 #3): si la spec exige `""` en el caso ambos-`null`, se aplica en una segunda iteración de 4 líneas en `line3` (sin tocar `MappingUtils`).

### 5.4 Dejar el bug como "documentado y fuera de scope"

**Rechazada**: la documentación en "Notes for the parent" del writer de Tanda 1 es **deuda técnica explícita**. Una tanda dedicada la cierra; dejar el literal `"null null"` en producción es deuda que crece con cada sync. ADR-014 §4.5 demostró el principio: las deudas heredadas se cierran cuando hay un disparador claro. Este ADR es ese disparador.

## 6. Disparadores de revisión

- **Reapertura de Opción C (`nzJoin`)**: 3+ call sites de join con null-safety en cualquier módulo. La decisión es local al módulo donde ocurra; si es cross-module, abrir un ADR nuevo (ADR-017 o posterior).
- **Reapertura de Opción D (guarda `""`)**: requisito de spec (RF o RNF nuevo) que la línea 3 con ambos operandos `null` colapse sin espacio huérfano.
- **Reapertura de "lift a `shared/`"**: si provider y customer pasan de "duplicate a `UsupropFormatter`" a "share un `UsupropFormatter` con la columna `usuprop` reutilizada", abrir un ADR nuevo (ADR-017 o posterior) con el análisis de impacto (actualmente no procede — la columna `usuprop` es distinta en Wingest para proveedor vs cliente, e.g. truncado y orden de campos pueden divergir).

## 7. Cross-references

- **ADR-002 §5** — Clean Architecture. El fix vive en `infrastructure/erp/wingest/mapper/` (adapter), respetando la dirección `infrastructure → application → domain`. `domain/` y `application/` siguen siendo framework-free.
- **ADR-007 §3.8** — two-path construction. `MappingUtils.nz` es el análogo para Strings de la "factory validada + bypass canonical" de los VOs: `nz` siempre devuelve String no-`null`; el bypass canónico (`new UsupropFormatter(...)` no aplica aquí — el formatter es utility estática).
- **ADR-008** — naming convention. `Wingest*Gateway` adapters usan `UsupropFormatter` simétrico en provider y customer; el fix respeta la simetría sin necesidad de un vendor distinto.
- **ADR-010** — mapper phase sub-packages. `UsupropFormatter` vive bajo `address/` en customer y bajo `mapper/` (raíz) en provider. ADR-010 §"Customer vs provider path asymmetry" lo autoriza explícitamente; este ADR hereda esa decisión.
- **AGENTS.md §3** — no Lombok, no Javadoc, sealed types for closed hierarchies (no aplica aquí — el helper es `static` en una utility final class). Cumple.
- **`tdd-strict` skill §1** — el fix va precedido de un test rojo observado para la aserción correcta (`doesNotContain("null")` falla porque el código emite `"null null"`).

## 8. Comportamiento preservado

Todos los escenarios pre-ADR siguen pasando con el fix aplicado:

| Test pre-ADR | Resultado post-ADR |
|---|---|
| `format_with_projection_joins_4_lines_with_newline` | verde (todos los operandos populados) |
| `format_without_projection_collapses_line4_to_empty` | verde (postalCode + city populados; sólo line 4 colapsa) |
| `format_null_legal_name_renders_as_empty_string_via_nz` | verde (line 1 colapsa vía `nz`) |
| `format_null_call1_collapses_via_nz` | verde (line 2 colapsa vía `nz`) |
| `format_null_call1_and_null_projection_collapse_via_nz` (provider) | verde (line 2 + line 4 colapsan; line 3 sigue operativa con operandos populados) |

El nuevo test `format_null_postalCode_and_null_city_collapse_via_nz_per_part` es el **único** escenario que pinea el fix; el resto cubre los caminos ya pineados.

## 9. Forma del write path (literal)

```java
// provider/src/main/java/.../wingest/mapper/UsupropFormatter.java
// customer/src/main/java/.../wingest/mapper/address/UsupropFormatter.java
public final class UsupropFormatter {

    private UsupropFormatter() {
    }

    public static String format(String legalName,
                                String call1,
                                String postalCode,
                                String city,
                                PostalCodeProjection projection) {
        return String.join("\n",
                MappingUtils.nz(legalName),
                MappingUtils.nz(call1),
                MappingUtils.nz(line3(postalCode, city)),
                MappingUtils.nz(line4(projection)));
    }

    private static String line3(String postalCode, String city) {
        return MappingUtils.nz(postalCode) + " " + MappingUtils.nz(city);
    }

    private static String line4(PostalCodeProjection projection) {
        if (projection == null) {
            return "";
        }
        return projection.province() + " (" + projection.country() + ")";
    }
}
```

Una línea efectiva cambiada por archivo. Cero imports nuevos. Cero firmas tocadas. Cero APIs públicas afectadas.

---

*Fin de ADR-015. Estado: ACCEPTED.*