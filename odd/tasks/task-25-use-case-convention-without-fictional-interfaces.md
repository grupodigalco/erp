---
id: task-25-use-case-convention-without-fictional-interfaces
module: transversal
title: "TASK-25: convención de casos de uso sin interfaces ficticias"
status: closed
updated: 2026-11-10
rf: RF-1, RF-2, RF-3, RF-4, RF-5, RF-6, RF-7, RF-8
---

# Tracking: TASK-25 — convención de casos de uso sin interfaces ficticias

> **Scope:** los casos de uso de `customer/`, `provider/`, `catalog/` y `shared/`: las tres
> interfaces `Sync*UseCase`, las cinco implementaciones `Locate*UseCaseImpl`, sus `@Configuration`
> de cableado y sus tests.
> **Reference:** auditoría SOLID & DRY (TASK-25),
> [ADR-059](../../docs/architecture/adr/ADR-059-convencion-de-casos-de-uso-sin-interfaces-ficticias.md)
> (decisión), ADR-002 §5, ADR-031/032/033/047 (API pública de aplicación entre módulos),
> AGENTS.md §2.
> **Out of scope:** el contrato HTTP, el dominio, las columnas físicas de Wingest y las cinco
> interfaces `Locate*UseCase`, que se conservan por diseño.

## Objective

Que **la forma de declarar un caso de uso sea una sola** en todo el bridge y que el nombre del
tipo describa **el rol** que ejerce y no el mecanismo con el que se implementa. En concreto: las
tres interfaces `Sync*UseCase` —que no aportan polimorfismo ni frontera de módulo— se eliminan y
sus implementaciones pasan a ser clases concretas con el mismo nombre; las cinco implementaciones
`Locate*UseCaseImpl` se renombran sin el sufijo `Impl`, conservando intactas las interfaces que
son la API pública de aplicación.

## Problem

### 1. Dos formas para la misma cohesión conceptual

`customer/`, `provider/` y `catalog/` declaraban cada caso de uso como un par **interfaz +
implementación** de un solo método (`interface SyncCustomerUseCase` +
`class SyncCustomerUseCaseImpl implements SyncCustomerUseCase`); `sales/` y `purchase/` declaraban
**clases concretas** (`SyncSalesNoteUseCase`, `SyncPurchaseNoteUseCase`, …). La misma cohesión
conceptual tenía dos formas distintas según el módulo, y la diferencia no respondía a ninguna
necesidad real.

### 2. El sufijo `Impl` describe el mecanismo, no el rol

`SyncCustomerUseCaseImpl` no dice qué hace el tipo: dice que es *la implementación de algo*. El
nombre que aporta información es el de la interfaz, `SyncCustomerUseCase`: el nombre corto debe
describir el **rol**, y el de la clase, en consecuencia.

### 3. No todas las interfaces tienen el mismo consumidor

El análisis de consumidores separa los dos casos:

| Caso de uso | Consumidores | ¿Interfaz necesaria? |
|---|---|---|
| `SyncCustomerUseCase` | sólo `CustomerController` (mismo módulo) | **No** |
| `SyncProviderUseCase` | sólo `ProviderController` (mismo módulo) | **No** |
| `SyncProductUseCase` | sólo `ProductController` (mismo módulo) | **No** |
| `LocateCustomerUseCase` | `sales/` (ADR-031) | **Sí** — API pública de aplicación |
| `LocateProviderUseCase` | `purchase/` (ADR-047) | **Sí** — API pública de aplicación |
| `LocateProductUseCase` | `purchase/` (ADR-033) | **Sí** — API pública de aplicación |
| `LocatePostalCodeUseCase` | `customer/`, `provider/` | **Sí** — API pública de aplicación |
| `LocatePaymentMethodUseCase` | `customer/`, `provider/`, `purchase/` | **Sí** — API pública de aplicación |

Las tres primeras no tienen polimorfismo (una única implementación, sin test que la sustituya) ni
frontera de módulo (su consumidor está en el mismo módulo): son **interfaces ficticias**. Las cinco
`Locate*UseCase` sí cumplen una función —son la API pública que un módulo de negocio consume de
otro— y AGENTS.md §2 lo obliga: un módulo sólo depende de otro por la interfaz pública de su
capa `application`, nunca por su paquete `infrastructure`.

## Design decisions

1. **La interfaz existe sólo cuando es la API pública de otro módulo** (o cuando existe para
   simplificar un test con un doble). Si no se cumple ninguna de las dos, el caso de uso es una
   clase concreta. La decisión está en
   [ADR-059](../../docs/architecture/adr/ADR-059-convencion-de-casos-de-uso-sin-interfaces-ficticias.md) §2.
2. **Las tres interfaces `Sync*UseCase` se eliminan** y su implementación pasa a ser la clase
   concreta **con el mismo nombre** (el FQCN que hoy tiene la interfaz), de modo que **los
   controllers no cambian** y el contrato de inyección no cambia.
3. **Las cinco implementaciones `Locate*UseCaseImpl` se renombran sin sufijo `Impl`** a
   `CustomerLocator`, `ProviderLocator`, `ProductLocator`, `PostalCodeLocator` y
   `PaymentMethodLocator`: nombres que dicen el rol (localizar) y no el mecanismo (implementar).
   Las **interfaces** `Locate*UseCase` conservan su nombre y su FQCN.
4. **No queda ninguna clase `*Impl` en el repositorio** tras el cambio.
5. **Mockito 5 (inline mock maker) mockea la clase `final` sin cambios**: los tests que
   sustituyeron la implementación por un doble siguen funcionando sin tocar su configuración.
6. **`SharedConfigurationSmokeTest` afirmaba el nombre simple del bean, no su tipo**: la
   aserción se actualizó en el mismo work unit, porque el nombre del bean cambia al renombrar la
   clase.
7. **Los IT de `sales/` y `purchase/` nombran la implementación concreta en su `@Import`**
   porque Spring necesita instanciar el bean; el **código de producción** entre módulos sigue
   dependiendo **sólo** de las interfaces.

## Scope (autorizado)

**Eliminado:** `customer/.../application/usecase/SyncCustomerUseCase.java` (interfaz),
`provider/.../application/usecase/SyncProviderUseCase.java` (interfaz),
`catalog/.../application/usecase/SyncProductUseCase.java` (interfaz).

**Renombrado (clase concreta, sin sufijo `Impl`):** `LocateCustomerUseCaseImpl` →
`CustomerLocator`, `LocateProviderUseCaseImpl` → `ProviderLocator`, `LocateProductUseCaseImpl` →
`ProductLocator`, `LocatePostalCodeUseCaseImpl` → `PostalCodeLocator`,
`LocatePaymentMethodUseCaseImpl` → `PaymentMethodLocator`.

**Sin cambios (interfaz = API pública de módulo):** `LocateCustomerUseCase`,
`LocateProviderUseCase`, `LocateProductUseCase`, `LocatePostalCodeUseCase`,
`LocatePaymentMethodUseCase`.

**Modificado:** los `@Configuration` de cableado, los controllers consumidores, los tests de
`shared/`, `customer/`, `provider/`, `catalog/`, `sales/` y `purchase/`, y `odd/README.md`.

## Checklist

- [x] T-01 Analizado el consumidor de cada uno de los ocho casos de uso de la capa `application`:
      las tres `Sync*` sólo los consume un controller del propio módulo; las cinco `Locate*` las
      consume **otro** módulo (ADR-031/033/047)
- [x] T-02 Eliminadas las tres interfaces `Sync*UseCase`; sus implementaciones pasan a ser clases
      concretas con el **mismo FQCN** (los controllers no cambian)
- [x] T-03 Renombradas las cinco implementaciones `Locate*` sin sufijo `Impl`
- [x] T-04 Actualizados los `@Configuration` de cableado y el nombre del bean
- [x] T-05 Actualizado `SharedConfigurationSmokeTest` (afirmaba el nombre simple del bean)
- [x] T-06 Actualizados los IT de `sales/` y `purchase/` (`@Import` de la implementación concreta)
- [x] T-07 Verificado que el código de producción entre módulos sigue dependiendo sólo de las
      interfaces `Locate*UseCase`
- [x] T-08 Verificado que no queda ninguna clase `*Impl` en el repositorio
- [x] T-09 ADR-059 redactada
- [x] T-10 Feature document + fila del índice `odd/README.md`
- [x] T-11 `./mvnw test` y `./mvnw verify` en verde en los nueve módulos

## Criterios de aceptación

1. `grep -rn 'class [A-Za-z]*Impl' */src/main` → **vacío** (ninguna clase de producción con sufijo
   `Impl`).
2. `grep -rn 'UseCaseImpl' */src` → **vacío** (ni en producción ni en tests).
3. `grep -rn 'interface SyncCustomerUseCase\|interface SyncProviderUseCase\|interface SyncProductUseCase' --include="*.java" .`
   → **vacío**.
4. `grep -rn 'interface Locate.*UseCase' --include="*.java" */src/main` → **cinco** resultados: las
   interfaces `Locate*UseCase` siguen existiendo.
5. `grep -rn 'class CustomerLocator\|class ProviderLocator\|class ProductLocator\|class PostalCodeLocator\|class PaymentMethodLocator' --include="*.java" */src/main`
   → **cinco** resultados, las cinco implementaciones renombradas.
6. `sales/` y `purchase/` siguen importando `LocateCustomerUseCase`, `LocateProviderUseCase`,
   `LocateProductUseCase` y `LocatePaymentMethodUseCase` —nunca la clase concreta.
7. `./mvnw -pl shared,catalog,customer,provider,sales,purchase,app test` en verde.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl shared,catalog,customer,provider,sales,purchase,app test
```

```bash
# Comprobaciones de forma
grep -rn 'class [A-Za-z]*Impl' */src/main
grep -rn 'UseCaseImpl' */src
grep -rn 'interface Locate.*UseCase' --include="*.java" */src/main
```

## Progress

- [x] T-01 … T-14 (ver checklist).

## Evidencia

### RED

El cambio es un refactor estructural cubierto por el conjunto de tests ya presente (unitarios y
slices de `shared/`, `customer/`, `provider/`, `catalog/`, `sales/` y `purchase/`): al suprimir las
tres interfaces y renombrar las cinco implementaciones, el código de producción y los tests
dejaban de compilar hasta que las referencias se actualizaron.

### GREEN

- `grep -rn 'class [A-Za-z]*Impl' */src/main` → **vacío**.
- `grep -rn 'UseCaseImpl' */src` → **vacío**.
- Mockito 5 (inline mock maker) mockea la clase `final` **sin cambios** en los tests: los dobles
  que sustituyen a la implementación siguen funcionando.
- `SharedConfigurationSmokeTest` afirmaba el **nombre simple** del bean, no su tipo: se actualizó
  en el mismo work unit y sigue en verde.
- Los IT de `sales/` y `purchase/` nombran la **implementación concreta** en su `@Import` porque
  Spring necesita instanciar el bean; el **código de producción** entre módulos sigue dependiendo
  sólo de las interfaces `Locate*UseCase`. Es una asimetría deliberada: el `@Import` es cableado de
  test, no una dependencia de arquitectura.

### Comprobaciones

```
./mvnw test    → BUILD SUCCESS, los 9 módulos en verde
./mvnw verify  → BUILD SUCCESS, los 9 módulos en verde, ITs contra SQL Server real (Testcontainers) en verde
                 1416 tests unitarios/slice + 177 tests de integración = 1593 tests, 0 fallos, 0 errores, 0 saltados
```

## Outcome

**Qué se cerró:** la convención de casos de uso del bridge es una sola. `SyncCustomerUseCase`,
`SyncProviderUseCase` y `SyncProductUseCase` son clases concretas; las cinco implementaciones
`Locate*` se llaman `CustomerLocator`, `ProviderLocator`, `ProductLocator`, `PostalCodeLocator` y
`PaymentMethodLocator`; no queda ninguna clase `*Impl` en el repositorio; las cinco interfaces
`Locate*UseCase` se conservan porque son la API pública que consume otro módulo (ADR-059).

**Evidencia:** `./mvnw test` → BUILD SUCCESS en los nueve módulos; `./mvnw verify` → BUILD SUCCESS
con los IT contra SQL Server real (Testcontainers) en verde. 1416 tests unitarios/slice + 177
tests de integración = 1593 tests, 0 fallos, 0 errores, 0 saltados. `grep -rn 'class
[A-Za-z]*Impl' */src/main` y `grep -rn 'UseCaseImpl' */src` → vacíos.

**Cambios de comportamiento observable:** **ninguno**. La tarea es puramente estructural: el
contrato HTTP, el cuerpo de las respuestas, los códigos de error y los datos persistidos no
cambian; el único cambio visible es el **nombre del tipo** de las cinco implementaciones y la
desaparición de las tres interfaces `Sync*`.

**Deuda que sale del lote para esta tarea:**

1. El idioma de error sigue partido: `customer`, `provider` y `catalog` devuelven `Result` con
   error sellado, mientras `sales` lanza excepciones; la conversión entre ambos no está unificada.
   **Sigue vigente.**
2. `PurchaseNoteSyncError` / `PurchaseNoteDeleteError` duplican los códigos HTTP que calcula el
   advice global. **Sigue vigente.**
3. Los adaptadores neutros de referencia de `purchase/` delegan en APIs públicas cuyo `boolean` de
   existencia **absorbe** el error técnico del módulo dueño. **Sigue vigente.**

Sin commit: el trabajo queda en el working tree a la espera de la autorización explícita del
usuario para `git commit` (AGENTS.md §9).
