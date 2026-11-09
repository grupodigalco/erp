---
id: task-15-customer-provider-gateway-segregation
module: transversal
title: "TASK-15: segregar el puerto de escritura del puerto de lectura de referencia y retirar findByCode muerto"
status: closed
updated: 2026-11-09
rf: RF-4, RF-5
---

# Tracking: TASK-15 — un puerto para escribir, otro para leer referencia

> **Scope:** `customer/.../application/ports/`, `provider/.../application/ports/`, los
> adaptadores Wingest de `customer/` y `provider/`, sus `@Configuration`, y los tests
> afectados.
> **Reference:** auditoría SOLID & DRY (TASK-15), ISP, `clean-architecture` §3 (un puerto
> nombra lo que un caso de uso necesita del mundo exterior), ADR-008 (naming de gateways),
> ADR-051 (nuevo).
> **Out of scope:** `purchase/.../application/ports/ErpProviderReferenceGateway.java`, que
> es **otro** puerto con otro propósito (ver §"Colisión de nombres" más abajo).

## Objective

Que cada puerto exponga **sólo** las operaciones que su consumidor necesita, y que el
adaptador no arrastre dependencias que sólo existían por un método muerto.

## Problem

### 1. `findByCode` no tiene un solo llamador en producción

```java
// customer/.../application/ports/ErpCustomerGateway.java
public interface ErpCustomerGateway {
    Optional<Customer> findByCode(Code code);                        // ← muerto
    Optional<CustomerReferenceProjection> findReferenceByCode(Code code);
    Result<Customer, TechnicalError> save(...);
}
```

| Método | Llamadores en producción | Estado |
|---|---|---|
| `ErpCustomerGateway.findByCode` | **0** | sólo `WingestCustomerGatewayIT` (3 casos) |
| `ErpCustomerReferenceGateway` (customer) | — | **no existe**: `findReferenceByCode` vive en el puerto de escritura |
| `ErpProviderGateway.findByCode` | **0** | sólo `WingestProviderGatewayTest` (3) y `WingestProviderGatewayIT` (5) |
| `ErpProviderGateway.existsByCode` | 1 (`LocateProviderUseCaseImpl`) | vivo |
| `ErpCustomerGateway.findReferenceByCode` | 1 (`LocateCustomerUseCaseImpl`) | vivo |

### 2. El método muerto arrastra una dependencia al adaptador

`findByCode` es el **único** consumidor de `PostalCodeProjectionResolver` en ambos
adaptadores:

```java
// customer/.../WingestCustomerGateway.java
public WingestCustomerGateway(
        PostalCodeProjectionResolver postalCodeProjectionResolver,   // ← sólo la usa findByCode
        WingestCustomerJpaRepository jpaRepository) { ... }
```

`resolveProjection(entity)` / `resolveProjectionForRead(entity)` se llaman **sólo** desde
`findByCode`. `findReferenceByCode`, `existsByCode` y `save` no las usan. Es decir: un
método muerto mantiene vivo un resolvedor de referencia de código postal en el
constructor de un adaptador de escritura.

### 3. El puerto mezcla dos razones de cambio

`ErpCustomerGateway` sirve a dos consumidores con necesidades opuestas:
`SyncCustomerUseCaseImpl` (escribe) y `LocateCustomerUseCaseImpl` (lee una referencia).
Un puerto que nombra las dos operaciones obliga a sus consumidores a depender de las dos:
cualquier cambio en la lectura (p. ej. añadir un campo a la proyección de referencia)
rompe a quien sólo escribe.

## Why

- **ISP**: un puerto debe ser tan pequeño como el consumidor más pequeño que lo usa.
- **SRP**: `ErpCustomerGateway` tiene hoy dos responsabilidades —escribir un cliente y
  leer la referencia de un cliente— y por eso arrastra un resolvedor de códigos postales
  que no necesita para escribir.
- **YAGNI**: `findByCode` es código de producción sin un solo llamador. Su única
  justificación son los tests, y un test no es un caso de uso.

## Design decisions

1. **`ErpCustomerGateway` conserva sólo `save`.** Es el puerto de escritura.

2. **Nuevo `ErpCustomerReferenceGateway`** en `customer/.../application/ports/`:

   ```java
   public interface ErpCustomerReferenceGateway {
       Optional<CustomerReferenceProjection> findReferenceByCode(Code code);
   }
   ```

   Sigue el precedente de `catalog/.../application/ports/ErpProductReferenceGateway.java`
   (puerto de lectura de referencia dentro del módulo dueño).

3. **`ErpProviderGateway` conserva sólo `save`.**

4. **Nuevo `ErpProviderReferenceGateway`** en `provider/.../application/ports/`:

   ```java
   public interface ErpProviderReferenceGateway {
       boolean existsByCode(Code code);
   }
   ```

   > **Desviación respecto al enunciado de la tarea.** El enunciado dice que el puerto de
   > lectura de referencia lleva `findReferenceByCode`. En `provider/` **no existe una
   > proyección de referencia**: la única lectura viva es `existsByCode`, que consume
   > `LocateProviderUseCaseImpl` y que `purchase/` consume a su vez a través de la API
   > pública de `provider/` (ADR-047). Crear una `ProviderReferenceProjection` para poder
   > llamar `findReferenceByCode` sería inventar un contrato que nadie consume. Se conserva
   > la **intención** del enunciado (puerto de lectura de referencia segregado del de
   > escritura) y se le da el método que la lectura viva necesita.
   >
   > **Colisión de nombres (seguimiento conocido).** `purchase/.../application/ports/`
   > ya tiene un `ErpProviderReferenceGateway` — **otro** puerto, con otro propósito: la
   > existencia del proveedor vista desde `purchase/`, que delega en la API pública de
   > `provider/` (ADR-048) y **no** está atado a `erp.adapter`. Los dos viven en paquetes
   > distintos y nada los importa en el mismo fichero, así que no hay conflicto de
   > compilación; pero el nombre duplicado es una trampa de lectura. Renombrar el de
   > `purchase/` queda como seguimiento (§"Next step"), fuera del alcance de esta tarea.

5. **Un adaptador, dos interfaces.** `WingestCustomerGateway implements ErpCustomerGateway,
   ErpCustomerReferenceGateway` y `WingestProviderGateway implements ErpProviderGateway,
   ErpProviderReferenceGateway`. La segregación es del **lado del consumidor**: cada
   caso de uso depende del puerto que necesita, y el adaptador implementa ambos.

6. **`PostalCodeProjectionResolver` desaparece del constructor de los dos adaptadores**,
   junto con `resolveProjection` / `resolveProjectionForRead` y sus imports muertos. El
   constructor queda con el repositorio JPA, que es lo único que los métodos vivos usan.

7. **`LocateCustomerUseCaseImpl` y `LocateProviderUseCaseImpl` dependen del puerto de
   referencia**, y `CustomerConfiguration` / `ProviderConfiguration` lo inyectan.

8. **Los tests que fijaban `findByCode` se borran** (`WingestCustomerGatewayIT`,
   `WingestProviderGatewayTest`, `WingestProviderGatewayIT`). No se reescriben contra
   `findReferenceByCode`: ese método ya tiene cobertura propia en los tests de
   `LocateCustomerUseCaseImpl` y del adaptador, y su semántica es la de una referencia
   ligera, no la de una rehidratación completa.

## Scope (autorizado)

**Nuevo:**
- `customer/.../application/ports/ErpCustomerReferenceGateway.java`
- `provider/.../application/ports/ErpProviderReferenceGateway.java`

**Se modifican:**
- `customer/.../application/ports/ErpCustomerGateway.java` (sólo `save`).
- `provider/.../application/ports/ErpProviderGateway.java` (sólo `save`).
- `customer/.../application/usecase/LocateCustomerUseCaseImpl.java`
- `provider/.../application/usecase/LocateProviderUseCaseImpl.java`
- `customer/.../infrastructure/erp/wingest/adapter/WingestCustomerGateway.java`
- `provider/.../infrastructure/erp/wingest/gateway/WingestProviderGateway.java`
- `customer/.../infrastructure/config/CustomerConfiguration.java`
- `provider/.../infrastructure/config/ProviderConfiguration.java`
- los tests afectados (ITs, tests de adapter, `*TestApplication`, `*ConfigurationGateTest`,
  tests de los casos de uso `Locate*`).
- `docs/architecture/adr/ADR-051-port-segregation-write-and-reference-reads.md` (nuevo).

**No se modifican:** los adaptadores de `purchase/` (consumen la API pública de
`provider/`, cuya firma no cambia), ni `catalog/`.

## Checklist

- [ ] T-01 `ErpCustomerGateway` reducido a `save`
- [ ] T-02 `ErpProviderGateway` reducido a `save`
- [ ] T-03 Nuevo `ErpCustomerReferenceGateway`
- [ ] T-04 Nuevo `ErpProviderReferenceGateway`
- [ ] T-05 `WingestCustomerGateway`: implementa los dos puertos, sin `findByCode` ni resolver
- [ ] T-06 `WingestProviderGateway`: implementa los dos puertos, sin `findByCode` ni resolver
- [ ] T-07 `LocateCustomerUseCaseImpl` / `LocateProviderUseCaseImpl` → puerto de referencia
- [ ] T-08 `CustomerConfiguration` / `ProviderConfiguration` inyectan el puerto nuevo
- [ ] T-09 Tests de `findByCode` borrados; tests de `findReferenceByCode` / `existsByCode` verdes
- [ ] T-10 `*TestApplication` y `*ConfigurationGateTest` con el bean nuevo
- [ ] T-11 Suite completa en verde
- [ ] T-12 ADR-051 creada
- [ ] T-13 Feature document en `status: closed` + índice `odd/README.md` actualizado

## Acceptance criteria

1. `ErpCustomerGateway` y `ErpProviderGateway` declaran **sólo** `save`.
2. `grep -rn "findByCode" customer/src provider/src --include="*.java"` → sin resultados
   (salvo los `findByCode` de `shared/` — `VatRegime`, `ErpPaymentMethodGateway`,
   `ErpPostalCodeGateway` — que son de otros puertos y no se tocan).
3. `grep -rn "PostalCodeProjectionResolver" customer/src/main provider/src/main` → sin
   resultados.
4. `WingestCustomerGateway` y `WingestProviderGateway` implementan los dos puertos.
5. `LocateCustomerUseCaseImpl` depende de `ErpCustomerReferenceGateway`;
   `LocateProviderUseCaseImpl` depende de `ErpProviderReferenceGateway`.
6. `./mvnw test` en verde en los 9 módulos.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw test
```

## Progress

- [x] T-01 `ErpCustomerGateway` reducido a `save`
- [x] T-02 `ErpProviderGateway` reducido a `save`
- [x] T-03 Nuevo `ErpCustomerReferenceGateway`
- [x] T-04 Nuevo `ErpProviderReferenceGateway`
- [x] T-05 `WingestCustomerGateway`: implementa los dos puertos, sin `findByCode` ni resolver
- [x] T-06 `WingestProviderGateway`: implementa los dos puertos, sin `findByCode` ni resolver
- [x] T-07 `LocateCustomerUseCaseImpl` / `LocateProviderUseCaseImpl` → puerto de referencia
- [x] T-08 `CustomerConfiguration` / `ProviderConfiguration` inyectan el puerto nuevo
- [x] T-09 Tests de `findByCode` borrados; tests de `findReferenceByCode` / `existsByCode` verdes
- [x] T-10 `*TestApplication` y `*ConfigurationGateTest` con el bean nuevo
- [x] T-11 Suite completa en verde (`./mvnw test` y `./mvnw verify` con la capa IT)
- [x] T-12 ADR-051 creada
- [x] T-13 Feature document en `status: closed` + índice `odd/README.md` actualizado

## Evidencia

**Criterios de aceptación (comprobados sobre el árbol de trabajo):**

```
$ grep -rn "findByCode" customer/src provider/src --include="*.java"
(sin resultados)

$ grep -rn "PostalCodeProjectionResolver" customer/src/main provider/src/main --include="*.java"
(sin resultados)
```

**Verificación del reactor completo** (`./mvnw test`):

```
test-support 47 | shared 1074 | customer 489 | provider 435 | catalog 142
sales 779 | purchase 183 | app 98
[BUILD SUCCESS] — 3247 tests, 0 fallos, 0 errores
```

**Verificación con la capa IT** (`./mvnw verify`, SQL Server real vía Testcontainers):

```
shared 51 IT | customer 31 IT | provider 30 IT | catalog 8 IT | sales 43 IT | purchase 13 IT
[BUILD SUCCESS] — 176 tests de integración, 0 fallos
```

Los IT de `customer` y `provider` incluyen ahora el caso "reference lookup (`findReferenceByCode`)"
a través del **puerto de referencia**, que es la ruta de producción.

**Desviación documentada respecto al enunciado:** el puerto de lectura de referencia de `provider`
expone `existsByCode`, no `findReferenceByCode` — en `provider` no existe una proyección de
referencia y la única lectura viva es `existsByCode` (decisión 4). El puerto de `customer` sí
expone `findReferenceByCode`.

## Next step

1. **Renombrar el `ErpProviderReferenceGateway` de `purchase/`** para eliminar la homonimia con el
   nuevo puerto de `provider/` (el de `purchase/` no está atado al vendor y delega en la API
   pública del módulo dueño — ADR-048).

La decisión está en
[ADR-051](../../docs/architecture/adr/ADR-051-port-segregation-write-and-reference-reads.md).

Sin commit: el trabajo queda en el working tree a la espera de la revisión y de la
autorización explícita del usuario para `git commit` (AGENTS.md §9).
