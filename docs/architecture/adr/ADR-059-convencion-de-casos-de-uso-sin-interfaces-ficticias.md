# ADR-059: Convención de casos de uso sin interfaces ficticias

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-10 |
| **Alcance** | Los casos de uso de `customer/`, `provider/`, `catalog/` y `shared/` (`SyncCustomerUseCase`, `SyncProviderUseCase`, `SyncProductUseCase` y las cinco implementaciones de las interfaces `Locate*UseCase`), sus `@Configuration` de cableado y sus tests. **No toca** el contrato HTTP, ni las columnas físicas de Wingest, ni la lógica de negocio, ni las interfaces `Locate*UseCase` (que se conservan). |
| **Modifica** | No modifica ADR-001 a ADR-058. |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture; la `application` como API pública), [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) (casa única cross-módulo en `shared/`), [ADR-031](./ADR-031-verificacion-existencia-cliente-antes-de-persistir-albaran.md), [ADR-032](./ADR-032-verificacion-existencia-forma-pago-antes-de-persistir-albaran.md), [ADR-033](./ADR-033-verificacion-existencia-articulo-antes-de-persistir-albaran.md), [ADR-047](./ADR-047-verificacion-existencia-referencias-albaran-compra.md) (la API pública de aplicación entre módulos) |
| **Tracking** | [`odd/tasks/batch-06-application-layer-and-exceptions.md`](../../../odd/tasks/batch-06-application-layer-and-exceptions.md) |

---

## 1. Contexto

### 1.1 Dos formas para la misma cohesión conceptual

`customer/`, `provider/` y `catalog/` declaraban cada caso de uso como un par **interfaz +
implementación** de un solo método:

```java
public interface SyncCustomerUseCase {
    Result<CustomerDto, CustomerSyncError> execute(CustomerCommand command);
}

public class SyncCustomerUseCaseImpl implements SyncCustomerUseCase {
    // ...
}
```

`sales/` y `purchase/` declaraban **clases concretas** (`SyncSalesNoteUseCase`,
`SyncPurchaseNoteUseCase`, …). La misma cohesión conceptual —un caso de uso— tenía dos formas
distintas según el módulo, sin que la diferencia respondiera a ninguna necesidad real.

### 1.2 El sufijo `Impl` describe el mecanismo, no el rol

`SyncCustomerUseCaseImpl` no dice qué hace el tipo: dice que es *la implementación de algo*. El
nombre útil —qué resuelve— es `SyncCustomerUseCase`. El nombre corto de la interfaz debería
describir el **rol**, y el nombre de la clase, en consecuencia.

### 1.3 No todas las interfaces tienen el mismo consumidor

El análisis de consumidores separa los dos casos con claridad:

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

Las tres primeras interfaces no tienen polimorfismo (una única implementación, sin test que la
sustituya) ni frontera de módulo (su consumidor está en el mismo módulo): son **interfaces
ficticias**.

Las cinco `Locate*UseCase` sí cumplen una función: son la **API pública de aplicación** que un
módulo de negocio consume de otro. AGENTS.md §2 y ADR-031/032/033/047 lo obligan: un módulo de
negocio sólo puede depender de otro a través de la interfaz pública de su capa `application`, nunca
por su paquete `infrastructure`.

---

## 2. Decisión

### 2.1 La interfaz existe sólo cuando es la API pública de otro módulo

Una interfaz en la capa `application/` se justifica por **una** de estas dos razones:

1. **Es la API pública que consume otro módulo.** Entonces es una frontera de módulo real, con
   valor arquitectónico propio.
2. **Existe para simplificar un test** (una implementación falsa o un doble). Entonces es una
   herramienta de test legítima, no una frontera.

Si no se cumple ninguna de las dos, el caso de uso es una **clase concreta**. La interfaz no se
elimina de `application/` por principio: se elimina la que no aporta ninguna de las dos cosas.

### 2.2 `SyncCustomerUseCase`, `SyncProviderUseCase` y `SyncProductUseCase` son clases concretas

Las tres interfaces se eliminan y sus implementaciones pasan a ser las clases concretas, con el
**mismo FQCN** que tenía la interfaz (`com.digalco.erp.customer.application.usecase.SyncCustomerUseCase`,
etc.). Los controllers no cambian: imports, tipos inyectados y firmas son idénticos.

### 2.3 Las cinco interfaces `Locate*UseCase` se conservan

`LocateCustomerUseCase`, `LocateProviderUseCase`, `LocateProductUseCase`,
`LocatePostalCodeUseCase` y `LocatePaymentMethodUseCase` siguen siendo interfaces: son la API
pública de aplicación entre módulos de negocio que exigen AGENTS.md §2 y ADR-031/032/033/047.

### 2.4 El sufijo `Impl` se suprime y el nombre describe el rol

Las cinco implementaciones se renombran:

| Antes | Después | Módulo |
|---|---|---|
| `LocateCustomerUseCaseImpl` | `CustomerLocator` | `customer/` |
| `LocateProviderUseCaseImpl` | `ProviderLocator` | `provider/` |
| `LocateProductUseCaseImpl` | `ProductLocator` | `catalog/` |
| `LocatePostalCodeUseCaseImpl` | `PostalCodeLocator` | `shared/` |
| `LocatePaymentMethodUseCaseImpl` | `PaymentMethodLocator` | `shared/` |

El nombre nuevo dice **qué hace el tipo** —localiza un cliente, un proveedor, un producto, un
código postal, una forma de pago— en lugar de repetir el nombre de la interfaz con un sufijo que
sólo denota el mecanismo de construcción.

No queda ninguna clase `*Impl` en el repositorio:

```bash
grep -rn 'class [A-Za-z]*Impl' */src/main   # → sin resultados
```

---

## 3. Consecuencias

### Positivas

1. **Una sola forma de declarar un caso de uso** en todo el bridge: `sales/` y `purchase/` ya
   lo hacían así; ahora también `customer/`, `provider/` y `catalog/`.
2. **El nombre describe el rol**: `CustomerLocator` se lee en el cableado sin necesidad de abrir la
   clase.
3. **Una interfaz menos que mantener**: cada interfaz eliminada es un contrato que nadie puede
   cumprir de otra manera.
4. **El idioma `Result` no cambia**: `SyncCustomerUseCase.execute` sigue devolviendo
   `Result<CustomerDto, CustomerSyncError>`; lo que cambia es la forma del tipo, no su contrato.

### Negativas

1. **El nombre de la clase y el de la interfaz ya no coinciden** (`CustomerLocator` vs
   `LocateCustomerUseCase`), así que el cableado de una dependencia entre módulos muestra dos
   nombres donde antes mostraba uno. Es el precio de que cada nombre diga algo distinto: el
   contrato y el rol.
2. **Los `@Configuration` de cada módulo construyen la clase concreta** (`new SyncCustomerUseCase(...)`,
   `new CustomerLocator(gateway)`), de modo que un test que necesita sustituir el bean nombra la
   implementación cuando Spring debe instanciarla. Antes esa construcción ocurría detrás de la
   interfaz, y el `@MockBean` sustituía la interfaz.
3. **Una interfaz que sólo existe por un test no está prohibida por esta ADR** —sólo se elimina
   la que no aporta ni polimorfismo ni frontera. La disciplina de no crear interfaces ficticias se
   aplica a las nuevas.

---

## 4. Alternativas descartadas

1. **Eliminar también las interfaces `Locate*UseCase` y consumir las clases concretas.** Se
   descartó porque AGENTS.md §2 y ADR-031/032/033/047 obligan a que un módulo de negocio consuma a
   otro **sólo a través de su API pública de aplicación** (una interfaz en su capa `application`),
   nunca por su implementación. Eliminar esas interfaces rompería la frontera de módulo que las
   cuatro ADRs fijaron.
2. **Mantener el sufijo `Impl`.** Se descartó porque describe el **mecanismo** (que este tipo es
   una implementación) y no el **rol** (que este tipo localiza un cliente). Un nombre que no
   aporta información sobre el rol es ruido: dos nombres para un tipo.
3. **Declarar todas las interfaces de casos de uso en `shared/`.** Se descartó porque `shared/` es
   la casa de las capacidades transversales y de los contratos cross-ERP (ADR-005), no de los casos
   de uso de negocio: un caso de uso de `customer` en `shared/` invertiría la dirección de la
   dependencia.

---

## 5. Verificación

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw test
./mvnw verify
```

Criterios de aceptación comprobados:

- `grep -rn 'class [A-Za-z]*Impl' */src/main` → **sin resultados**.
- `grep -rn "interface SyncCustomerUseCase\|interface SyncProviderUseCase\|interface
  SyncProductUseCase" */src/main` → **sin resultados**: los tres casos de uso son clases
  concretas.
- `grep -rn "interface Locate.*UseCase" */src/main` → **cinco** resultados: las cinco interfaces
  `Locate*UseCase` se conservan como API pública de aplicación.
- Los cinco localizadores existen con su nombre nuevo: `CustomerLocator`, `ProviderLocator`,
  `ProductLocator`, `PostalCodeLocator`, `PaymentMethodLocator`.
- `./mvnw test` → **BUILD SUCCESS** en los nueve módulos: 1416 tests unitarios y de slice, 0
  fallos, 0 errores, 0 saltados.
- `./mvnw verify` → **BUILD SUCCESS** en los nueve módulos, con la capa de integración contra
  **SQL Server real** (Testcontainers) en verde: 177 tests de integración, 0 fallos, 0 errores, 0
  saltados. Total: **1593 tests**.

---

## 6. Cross-references

- ADR-002 §5 — Clean Architecture: la `application` es la API pública del módulo.
- ADR-005 — los contratos cross-ERP viven en `shared/`.
- ADR-031, ADR-032, ADR-033, ADR-047 — las cuatro decisiones que fijaron la API pública de
  aplicación entre módulos de negocio.
- `odd/tasks/batch-06-application-layer-and-exceptions.md` — documento de seguimiento del Lote 6.
