# ADR-051: Segregación de los puertos de escritura y de lectura de referencia en `customer` y `provider`

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-09 |
| **Alcance** | `customer/application/ports/` y `provider/application/ports/`: `ErpCustomerGateway` y `ErpProviderGateway` quedan reducidos a `save`; nacen `ErpCustomerReferenceGateway` y `ErpProviderReferenceGateway`. Los adaptadores Wingest `WingestCustomerGateway` y `WingestProviderGateway` implementan los dos puertos y pierden `findByCode` y la dependencia de `PostalCodeProjectionResolver`. **No toca** las columnas físicas de Wingest, ni el contrato HTTP, ni los adaptadores de referencia de `purchase/`. |
| **Modifica** | No modifica ADR-001 a ADR-050. **Enmienda** ADR-008 (naming de gateways) sólo en cuanto la segregación introduce los puertos `Erp*ReferenceGateway`; y ADR-005 §3, en cuanto el puerto de lectura de referencia se separa del de escritura. |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) §3, §6 (puertos y proyecciones de referencia); [ADR-008](./ADR-008-erp-gateway-naming-convention.md) (naming); [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md) (las proyecciones viven en `application/`); [ADR-047](./ADR-047-verificacion-existencia-referencias-albaran-compra.md) (el albarán de compra consume la API pública de `provider/`); [ADR-050](./ADR-050-http-error-contract-standardization.md) |
| **Tracking** | [`odd/tasks/task-15-customer-provider-gateway-segregation.md`](../../../odd/tasks/task-15-customer-provider-gateway-segregation.md) |

---

## 1. Contexto

`ErpCustomerGateway` y `ErpProviderGateway` eran **puertos gordos**: cada uno servía a dos
consumidores con necesidades opuestas —un caso de uso que escribe y un caso de uso que lee una
referencia— y por eso declaraban operaciones que cada consumidor no necesitaba.

`ErpCustomerGateway`:

```java
public interface ErpCustomerGateway {
    Optional<Customer> findByCode(Code code);                        // ← muerto
    Optional<CustomerReferenceProjection> findReferenceByCode(Code code);
    Result<Customer, TechnicalError> save(...);
}
```

`ErpProviderGateway`:

```java
public interface ErpProviderGateway {
    Optional<Provider> findByCode(Code code);                        // ← muerto
    boolean existsByCode(Code code);
    Result<Provider, TechnicalError> save(...);
}
```

Tres defectos, del más grave al menos:

1. **`findByCode` no tiene un solo llamador en producción.** Ni `SyncCustomerUseCaseImpl` ni
   `LocateCustomerUseCaseImpl` lo usan; igual en `provider`. Sus únicos llamadores eran tres tests
   de integración y tres tests unitarios que fabricaban el método para poder ejercitarlo.
2. **El método muerto arrastraba una dependencia al adaptador.** `findByCode` era el **único**
   consumidor de `PostalCodeProjectionResolver` en `WingestCustomerGateway` y
   `WingestProviderGateway`. Es decir: un método sin callers mantenía vivo un resolvedor de
   referencia de código postal en el constructor de un adaptador de escritura.
3. **El puerto mezclaba dos razones de cambio.** `ErpCustomerGateway` servía a
   `SyncCustomerUseCaseImpl` (escribe) y a `LocateCustomerUseCaseImpl` (lee una referencia). Un
   puerto que nombra las dos operaciones obliga a sus consumidores a depender de las dos.

## 2. Decisión

**Cada puerto expone sólo lo que su consumidor necesita.** En `customer` y en `provider` hay un
puerto de escritura y un puerto de lectura de referencia.

### 2.1 `customer`

| Puerto | Método | Consumidor |
|---|---|---|
| `ErpCustomerGateway` (escritura) | `save(...)` | `SyncCustomerUseCaseImpl` |
| `ErpCustomerReferenceGateway` (lectura de referencia) | `findReferenceByCode(Code)` | `LocateCustomerUseCaseImpl` |

`ErpCustomerReferenceGateway` sigue el precedente de `catalog/application/ports/ErpProductReferenceGateway.java`:
un puerto de lectura de referencia **dentro del módulo dueño**, no en el módulo que consume.

### 2.2 `provider`

| Puerto | Método | Consumidor |
|---|---|---|
| `ErpProviderGateway` (escritura) | `save(...)` | `SyncProviderUseCaseImpl` |
| `ErpProviderReferenceGateway` (lectura de referencia) | `existsByCode(Code)` | `LocateProviderUseCaseImpl` |

> **Por qué `existsByCode` y no `findReferenceByCode`.** En `provider` **no existe una proyección de
> referencia**: la única lectura viva es `existsByCode`, que consume `LocateProviderUseCaseImpl` y que
> `purchase/` consume a su vez a través de la API pública de `provider/` (ADR-047). Crear una
> `ProviderReferenceProjection` para poder llamar `findReferenceByCode` sería inventar un contrato que
> nadie consume. Se conserva la intención —puerto de lectura de referencia segregado del de
> escritura— con el método que la lectura viva necesita.

### 2.3 Un adaptador, dos interfaces

`WingestCustomerGateway implements ErpCustomerGateway, ErpCustomerReferenceGateway` y
`WingestProviderGateway implements ErpProviderGateway, ErpProviderReferenceGateway`. La segregación
es del **lado del consumidor**: cada caso de uso depende del puerto que necesita y el adaptador
implementa ambos. Spring expone el mismo bean bajo los dos tipos de puerto, sin métodos `@Bean`
extra.

### 2.4 `PostalCodeProjectionResolver` sale del constructor

Con `findByCode` retirado, `resolveProjection(...)` / `resolveProjectionForRead(...)` se quedan sin
llamador y `PostalCodeProjectionResolver` deja de ser una dependencia del adaptador de escritura.
Los constructores quedan con el repositorio JPA, que es lo único que los métodos vivos usan.

## 3. Consecuencias

### Positivas

1. **Cada puerto se lee como lo que es**: "escribir" o "leer referencia".
2. **El adaptador pierde una dependencia que no necesita** para escribir.
3. **Un cambio en la lectura (p. ej. un campo nuevo en la proyección de referencia) ya no rompe a
   quien sólo escribe.**
4. **Código de producción muerto eliminado**: `findByCode` y sus tests.

### Negativas

1. **Dos puertos donde había uno.** El número de tipos en `application/ports/` crece; a cambio, cada
   uno tiene un solo consumidor.
2. **Colisión de nombres con `purchase/`.** `purchase/application/ports/ErpProviderReferenceGateway`
   existía desde ADR-047 y era **otro** puerto con otro propósito: la existencia del proveedor vista
   desde `purchase/`, que delega en la API pública de `provider/` y **no** está atado a `erp.adapter`
   (ADR-048). Los dos vivían en paquetes distintos y nada los importaba en el mismo fichero, así que
   no había conflicto de compilación, pero el nombre duplicado era una trampa de lectura.
   **Resuelto** por ADR-048 §2.6 D6 (Lote 7, TASK-30): el puerto de `purchase/` se renombró a
   `ErpPurchaseProviderReferenceGateway`.

## 4. Alternativas descartadas

1. **Dejar `findByCode` "por si acaso".** YAGNI: un método de producción sin callers es código que
   nadie prueba de verdad, y su único efecto es arrastrar dependencias.
2. **Un solo puerto con sub-interfaces (`ErpCustomerGateway extends ErpCustomerReadPort`).** La
   segregación por herencia mantiene el acoplamiento: un consumidor que declare el puerto padre sigue
   viendo los métodos hijos.
3. **Mover `findByCode` a la interfaz base `ErpGateway` de `shared/`.** Un puerto genérico para todo
   el ERP contradice ADR-005 y el naming de ADR-008.
4. **Crear `ProviderReferenceProjection` para unificar con `customer`.** Sería un contrato sin
   consumidor; la simetría con `customer` es estética, no una razón para crear un tipo.
5. **Renombrar ahora el `ErpProviderReferenceGateway` de `purchase/`.** Es un cambio fuera del
   alcance de esta tarea y con su propio impacto en `purchase/`; se anota como seguimiento.
   **Resuelto** por ADR-048 §2.6 D6 (Lote 7, TASK-30).

## 5. Verificación

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw test
```

Criterios de aceptación comprobados:

- `ErpCustomerGateway` y `ErpProviderGateway` declaran **sólo** `save` (fijado por un test de
  reflexión sobre `getDeclaredMethods()`).
- `grep -rn "findByCode" customer/src provider/src --include="*.java"` → sin resultados.
- `grep -rn "PostalCodeProjectionResolver" customer/src provider/src --include="*.java"` → sin
  resultados.
- `WingestCustomerGateway` y `WingestProviderGateway` son asignables a los dos puertos (fijado por
  test).
- `LocateCustomerUseCaseImpl` depende de `ErpCustomerReferenceGateway`;
  `LocateProviderUseCaseImpl` depende de `ErpProviderReferenceGateway`.

## 6. Seguimiento

1. ~~**Renombrar `purchase/application/ports/ErpProviderReferenceGateway`** para eliminar la
   homonimia con el nuevo puerto de `provider/` (el de `purchase/` no está atado al vendor y delega
   en la API pública del módulo dueño).~~ **RESUELTO** por ADR-048 §2.6 D6 (Lote 7, TASK-30): los tres
   puertos de `purchase/` son ahora `ErpPurchaseProviderReferenceGateway`,
   `ErpPurchasePaymentMethodReferenceGateway` y `ErpPurchaseProductReferenceGateway`.
2. Evaluar, cuando `provider` necesite una proyección de referencia real, si `existsByCode` debe
   crecer hacia `findReferenceByCode` —y, en ese caso, dónde vive la proyección (ADR-023).
