# ADR-023: Las proyecciones de datos de referencia viven en la capa `application` de `shared/`

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-10-26 |
| **Alcance** | `shared/`, `customer/`, `provider/` — RF-4, RF-5 (y el precedente que fija para RF-7 / RF-8) |
| **Modifica** | [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) §"Reference-data projections" (la ruta de las proyecciones) y §3 (la lista de tipos que ve un módulo de negocio); [ADR-022](./ADR-022-payment-method-reference-projection-to-persistence.md) §2.1 (la ruta citada). **No toca** ADR-005 §3 en lo que respeta al contrato del lookup, ni ADR-016, ni ADR-017 §4.1/§4.2. |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture: `infrastructure → application → domain`); [ADR-004](./ADR-004-coexistencia-multiples-adaptadores-erp-externo.md) §2.4 (los puertos no conocen el ERP) y §2.6; [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) §3 y §4; [ADR-008](./ADR-008-erp-gateway-naming-convention.md) (naming de puertos y adaptadores); [ADR-016](./ADR-016-per-country-postal-code-lookup-contract.md); [ADR-017](./ADR-017-lookup-codigos-postales-agnostico-del-erp.md) §4.3 (deuda **ABIERTA** que este ADR cierra); [ADR-021](./ADR-021-shared-wingest-mapping-utilities.md); [ADR-022](./ADR-022-payment-method-reference-projection-to-persistence.md) |
| **Tracking** | [`odd/tasks/reference-data-projection-application-layer.md`](../../../odd/tasks/reference-data-projection-application-layer.md) |

---

## 1. Contexto

### 1.1 El síntoma

Hay 13 ficheros de capa `application` en el repo que importan paquetes
`infrastructure` — 17 sentencias `import`:

| Módulo | Ficheros `application/` | Sentencias |
|---|---|---|
| `shared` | `application/ports/ErpPaymentMethodGateway.java`, `application/ports/ErpPostalCodeGateway.java`, `application/usecase/LocatePaymentMethodUseCase.java`, `application/usecase/LocatePaymentMethodUseCaseImpl.java`, `application/usecase/LocatePostalCodeUseCase.java`, `application/usecase/LocatePostalCodeUseCaseImpl.java`, `application/usecase/PostalCodeProjectionResolver.java`, `application/strategy/PostalCodeLookupStrategy.java`, `application/strategy/AbstractPostalCodeLookupStrategy.java` | 9 |
| `customer` | `application/ports/ErpCustomerGateway.java`, `application/usecase/SyncCustomerUseCaseImpl.java` | 4 |
| `provider` | `application/ports/ErpProviderGateway.java`, `application/usecase/SyncProviderUseCaseImpl.java` | 4 |

Todas tienen la misma forma:
`import com.digalco.erp.shared.infrastructure.erp.projection.{PaymentMethodProjection, PostalCodeProjection};`

Esto viola el diagnóstico nº 2 del skill `clean-architecture` (*"`application/`
imports any class from `infrastructure/` → **None**"*), cuya banda de paso es
8/8 y para el que *"anything below is a code-review reject"*.

### 1.2 La causa raíz

**No es un error de consumo: es un error de ubicación.** ADR-005 §"Reference-data
projections" (§"Conventions") sitúa las proyecciones en
`shared/infrastructure/external/projection/`, y el mismo ADR (§3) documenta que
los módulos de negocio las consumen. La convención, por tanto, obligaba a las
capas `application` de `shared`, `customer` y `provider` a importar un paquete
`infrastructure`.

ADR-005 es coherente en lo que afirma —una proyección de datos de referencia
es la forma literal de una fila del ERP externo, no un valor de negocio— pero
choca con la regla de dependencias que el repo enuncia sin matices:

> `domain/` no importa ni Spring ni JPA. **La capa de aplicación depende solo
> del dominio.** La infraestructura implementa los puertos.
> — `README.md`, "Estructura de módulos"

ADR-022 §2.1 (2026-10-24) racionaliza la situación —*"No es una fuga: es la
convención de ADR-005 para datos de referencia"*— sin resolver la dirección.
ADR-017 §4.3 registra, además, una deuda **ABIERTA** desde hace semanas: las
rutas del skill `clean-architecture` §5 ya no coincidían con el código real
(`shared/infrastructure/external/projection/` vs.
`shared/infrastructure/erp/projection/`). La convención ya no estaba alineada
con el código, y ahora está además alineada **contra** la regla.

### 1.3 Lo que no está roto (y este ADR no toca)

Conviene separar dos Boundary distintos, porque confundirlos lleva a
"soluciones" que empeoran el sistema:

| Boundary | Estado | Autoridad |
|---|---|---|
| `customer.application` → `shared.application.usecase.LocatePaymentMethodUseCase` | **Correcto y deliberado.** Es acoplamiento *entre módulos*, no una inversión de capa. | ADR-005 §3; ADR-017 §4.2.1 (*"`customer/` y `provider/` delegan"*); `odd/tasks/postal-code-read-path-unification.md` (*"Ese contrato no se toca"*) |
| `customer.infrastructure` → `shared.infrastructure` (`MappingUtils`, `CountryProjectionResolver`) | **Correcto.** Dependencia *entre módulos* de capa infraestructura. | ADR-021 |
| Visibilidad del ERP | **Correcto.** `customer` y `provider` no conocen Wingest ni SQLpyme; la elección es `erp.adapter` (ADR-018) y vive entera en `shared/`. | ADR-004 §2.3-bis, ADR-018, ADR-005 §3 |
| `application/` → `infrastructure/` | **Violada.** 13 ficheros. | Este ADR |

---

## 2. Decisión

Se adopta la regla:

> **Una proyección de datos de referencia es un tipo de contrato de salida de
> una capacidad, no un artefacto de infraestructura. Su capa es `application`,
> en el módulo que posee la capacidad.**

Concretamente:

### 2.1 Las proyecciones se reubican en `shared/application/projection/`

```
shared/src/main/java/com/digalco/erp/shared/
├── application/
│   ├── projection/                       ← NUEVO
│   │   ├── PaymentMethodProjection.java  (record forpag, des, recimp)
│   │   └── PostalCodeProjection.java     (record codpos, city, province, country, countryCode)
│   ├── ports/
│   │   ├── ErpPaymentMethodGateway.java  → Optional<PaymentMethodProjection>   (application → application ✔)
│   │   └── ErpPostalCodeGateway.java     → Optional<PostalCodeProjection>      (application → application ✔)
│   ├── usecase/                         ← Locate{PostalCode,PaymentMethod}UseCase
│   └── strategy/                        ← PostalCodeLookupStrategy y familia
└── infrastructure/
    └── erp/
        ├── mapping/                      ← MappingUtils, CountryProjectionResolver
        └── wingest/…                     ← adaptadores (WingestPaymentMethodGateway, WingestPostalCodeGateway, mappers)
```

**El contenido de los `record` no cambia.** Ni un campo, ni un nombre, ni un
orden. Es un cambio de paquete.

> **Nota de alcance del árbol.** El árbol de arriba se limita a lo que este ADR
> reubica; no es un exhaustivo de `shared/infrastructure/`. Las utilidades
> transversales de ADR-021 siguen ADR-021 §2.1, que es su autoridad canónica:
> `MappingUtils` en `shared/infrastructure/erp/mapping/`,
> `CurrencyColumnCodes` en `shared/infrastructure/erp/wingest/currency/` y
> `TrimmedStringConverter` en `shared/infrastructure/erp/wingest/converter/`.
> Una versión anterior de este árbol las atribuía a `mapping/`, que no es su
> ubicación real; ADR-005 §"Conventions" y el skill `clean-architecture` §5 ya
> mostraban la forma correcta.

### 2.2 `CountryProjectionResolver` se reubica en `shared/infrastructure/erp/mapping/`

Es el único resto del paquete `shared/infrastructure/erp/projection/`. Convierte
una proyección en un VO de dominio (`PostalCodeProjection` → `Country`) y usa
`MappingUtils.nullIfBlank`, que ADR-021 sitúa canónicamente en
`shared/infrastructure/`. Si se moviera a `application/`, esa misma clase
volvería a importar `infrastructure`: se cambiaría la infracción de sitio, no
de signo. Se le da el hogar de `MappingUtils` y el paquete
`shared/infrastructure/erp/projection/` **deja de existir**.

### 2.3 El contrato no se toca

Ninguno de estos elementos cambia de firma, de nombre, de package ni de
comportamiento:

- `ErpPaymentMethodGateway.findByName(String)` → `Optional<PaymentMethodProjection>`
- `ErpPostalCodeGateway` (2 métodos, ADR-016)
- `LocatePaymentMethodUseCase.locate(String)` → `Result<PaymentMethodProjection, PaymentMethodError>`
- `LocatePostalCodeUseCase.locate(Country, String)` → `Result<PostalCodeProjection, PostalCodeError>`
- `ErpCustomerGateway.save(Customer, PaymentMethodProjection, PostalCodeProjection)` (ADR-022 §2.1)
- `ErpProviderGateway.save(Provider, PaymentMethodProjection, PostalCodeProjection)`
- `SharedConfiguration`, `CustomerConfiguration`, `ProviderConfiguration` —
  mismo conjunto de beans, mismas condiciones `@ConditionalOnProperty`.

**La proyección viaja en dos direcciones, y ADR-005 sólo cubría una.** La
redacción de ADR-005 §"Reference-data projections" describe la proyección como
**tipo de retorno** de los puertos de lectura (`ErpPaymentMethodGateway`,
`ErpPostalCodeGateway`). ADR-022 §2.1 introdujo el segundo uso: la proyección
como **parámetro de entrada** de los puertos de escritura
(`ErpCustomerGateway.save`, `ErpProviderGateway.save`) — el use case resuelve la
referencia y se la entrega verbatim al gateway. Ese uso no estaba cubierto por
el texto de ADR-005. Este ADR cubre **ambos** sentidos: la reubicación es
independiente de la dirección en que la proyección viaje, y el hecho de que
cruce la frontera hacia la capa de persistencia no cambia su naturaleza — es
un **contrato de salida de la capacidad**, que el gateway de escritura consume
como entrada.

### 2.4 La regla se vuelve verificable

Se incorpora un **test guard**: ninguna capa `application` **de producción**
puede referenciar un paquete `infrastructure`. El test se escribe primero
(falla sobre el árbol actual: 13 ficheros, 17 sentencias) y sólo pasa cuando
la reubicación termina.

El guard es `LayerDependencyScanner` (en `test-support`, sin dependencias
fuera de `java.*`) más un test de un método por módulo con capa
`application` (`shared`, `customer`, `provider`). Escanea el `src/main/java`
del módulo y **falla en voz alta** si el árbol no contiene ninguna capa
`application` (una pasada vacía es peor que un fallo). Detecta cualquier
referencia al paquete `infrastructure` —imports simples, estáticos, con
comentario de cola, comodín (`…infrastructure.*`), y uso completamente
cualificado en línea—, no sólo las sentencias `import`. Los comentarios se
retiran antes de comparar, así que una mención en prosa no produce falsos
positivos.

Alcance exacto: la capa `application` de **producción** de los tres módulos
que la tienen. La capa `application` de los **tests** queda fuera del guard
**por diseño**: los dobles de test de `customer` y `provider` importan
adaptadores a propósito (mocks de `WingestCustomerGateway`), y los módulos
`catalog`, `sales` y `purchasing` están vacíos todavía. Cuando un módulo
nuevo tenga capa `application`, necesita su propio test guard.

Con esto, la convención deja de depender de la disciplina del revisor y pasa a
ser una puerta de calidad de la build. Es el mismo patrón que ya existe en
`WingestPaymentMethodGatewayTest#adapterNeverComposesSql` (lectura del fuente
por ruta), extendido a la regla de dirección.

### 2.5 Se cierra la deuda de ADR-017 §4.3

ADR-017 §4.3 registraba como **ABIERTA** que "las rutas del skill
`clean-architecture` §5 están desactualizadas". Este ADR las fija en la ruta
nueva y cierra esa entrada.

---

## 3. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| **Puerto propio por módulo + adaptador secundario en `infrastructure/`** (p. ej. `customer/application/ports/PaymentMethodLookupPort` + `customer/infrastructure/…/SharedPaymentMethodLookupAdapter` que delegue en el use case de `shared`) | Produce **dos** puertos para una capacidad (el del módulo + `ErpPaymentMethodGateway`) y un **adaptador pass-through** sin trabajo propio. Obliga a duplicar el `record` de la proyección en cada módulo consumidor — `customer`, `provider`, y pronto `sales` y `purchasing` — que es exactamente el riesgo de *drift* que ADR-005 §4 rechaza ("cuatro copias divergentes de la misma cascada") y que `odd/tasks/extract-shared-cross-module-vos.md` prohíbe explícitamente ("cualquier VO consumido por ≥2 módulos vive en `shared/`"). Y, sobre todo, **no resuelve la infracción**: si el puerto propio devuelve la proyección de `shared`, `customer.application` sigue importando `shared.infrastructure`. Para que resolviera, habría que duplicar además el `record`. |
| **Paquete raíz neutro `shared.projection/`** (fuera de `domain/`, `application/` e `infrastructure/`) | Introduce una **cuarta** categoría de paquetes en el repo y, con ella, una cuarta regla de dependencia que nadie recuerda. La convención de tres capas es la que el README enuncia, la que el skill `clean-architecture` describe y la que ADR-002 §5 justifica. La proyección puede vivir en `application/` **sin relajar** la regla: la satisface. |
| **`shared/domain/valueobjects/`** | Una proyección de datos de referencia no es un valor de negocio: no tiene invariantes, no se valida, y su forma la decide el ERP externo. Elevarla a VO obligaría a los value objects a re-validar lo que el use case no posee — el error que T-C9 ya corrigió en `wingest_postal_codes`. ADR-005 §"Reference-data projections" mantiene este argumento, y este ADR lo confirma: **no cambia de capa respecto a la de infrastructure, cambia de capa respecto a la de application.** |
| **`shared/application/dto/`** (junto a `CountryDto`) | `dto/` contiene DTOs de **API** (`CountryDto` traduce `Country` ↔ JSON). Las proyecciones de datos de referencia tienen otro productor (el adaptador del ERP), otro consumidor (la capa de aplicación) y otro ciclo de vida. Mezclarlas convierte `dto/` en un cajón de sastre y borra la distinción entre "forma del contrato HTTP" y "forma de una fila externa". |
| **No hacer nada (ratificar la excepción de ADR-005 en el `application/` de los módulos de negocio)** | Deja viva la única infracción de la banda 8/8 del skill `clean-architecture`, con 13 excepciones y sin una razón de negocio detrás: la causa es la ubicación del `record`, no el consumo. Y fija el precedente justo antes de que RF-7 y RF-8 repliquen el patrón en `sales/` y `purchasing/`. |
| **Mover el lookup completo (`LocatePaymentMethodUseCase` y compañía) al `domain/` de `shared/`** | Un caso de uso con `Result<T, E>` y lookups sobre ERP externo no es dominio: es orchestration de una capacidad de infraestructura. Además, §1.3 deja claro que ese contrato está bien donde está y no se toca. |

---

## 4. Consecuencias

### 4.1 Positivas

- **La regla de dependencias queda sin excepciones en la producción**: 0
  ficheros `application/` de `src/main/java` referencian `infrastructure`
  (hoy: 13 ficheros, 17 sentencias).
- **La superficie pública de `shared/` para los módulos de negocio queda
  cohesionada**: sólo `shared.application.*` y `shared.domain.*`. La
  dependencia `customer` → `shared` deja de ser "un módulo que usa el otro" y
  pasa a ser "un módulo que consume un contrato publicado".
- **El defecto era de bajo coste y alto rendimiento**: un movimiento de
  paquete y 73 sentencias `import` (42 en `main`, 31 en `test`) cierran una
  infracción de la que el README, el skill y ADR-002 describen la regla.
- **Se cierra una deuda registrada** (ADR-017 §4.3, ABIERTA desde 2026-10-20).
- **El invariante queda verificado por la build**, no por la memoria del
  revisor (ADR-004 §4.1 lo llama "test de contexto Spring mínimo"; aquí es un
  test de regla arquitectónica, con el mismo propósito).
- **Precedente limpio para `sales/` y `purchasing/`**: cuando RF-7 y RF-8
  consuman el lookup, nacen con el patrón correcto.

### 4.2 Neutras / negativas (aceptadas)

1. **El paquete `shared/application/projection/` es nuevo.** Un `sub-package`
   más que aprender. Se compensa con un nombre explícito: una proyección no es
   un DTO de API ni un VO de dominio, y el nombre lo dice.
2. **El paquete `shared/infrastructure/erp/projection/` desaparece.** Cualquier
   referencia por ruta a ese path (p. ej. en un test que lea el fuente por
   ruta) hay que actualizarla. Verificado: los dos únicos tests que leen
   fuente por ruta (`WingestPaymentMethodGatewayTest:109`,
   `WingestPostalCodeGatewayTest:94`) apuntan a sus propios adaptadores, no a
   las proyecciones → **no se rompen**.
3. **ADR-005 se modifica.** Es un ADR `ACCEPTED`; la modificación se registra
   de forma explícita y trazable: nota *Amended by* en su cabecera y texto
   nuevo en §"Reference-data projections", al estilo de cómo ADR-005 ya
   registra la enmienda de ADR-016.
4. **El cambio es transversal a tres módulos.** 55 ficheros (31 en `main`, 24
   en `test`) tocados, casi todos por una línea de `import`. La ventaja es que
   cada commit sigue compilando y en verde por separado, y el reactor
   completo se verifica en cada tarea.
5. **La proyección ahora convive con `Result` y `Error` en la misma capa.**
   Es correcto: los tres son contratos de salida de una capacidad, no
   artefactos de persistencia.

### 4.3 Deuda observada (fuera de alcance)

| Deuda | Estado | Se resolverá en |
|---|---|---|
| El skill `clean-architecture` tiene una inconsistencia interna: la cabecera decía *"Pass band: 7/7"* y la tabla tiene 8 diagnósticos, con un pie que decía *"Pass band: 8/8"*. | **RESUELTA** | Corregido en la tarea de documentación de este cambio (T5): cabecera y pie dicen 8/8. |
| El skill `clean-architecture` §1 y su ejemplo describen `customer/` como tres submódulos Maven (`customer-domain`, `customer-application`, `customer-infrastructure`); la realidad es **un** módulo Maven con tres paquetes de capa. | **ABIERTA** | Fuera de alcance: es una corrección del skill, no de la dirección de dependencias. Se registra aquí. |
| `shared/application/mapping/` no existe como paquete; `SyncErrorMessages` vive en `shared/application/mapper/` (singular), mientras el nombre del skill usa `mapper/`. | **ABIERTA** | Fuera de alcance: nomenclatura menor, sin efecto arquitectónico. |
| `customer.infrastructure` → `shared.infrastructure` (`CountryProjectionResolver`, `MappingUtils`) sigue siendo una dependencia cross-module de capa infraestructura. | **ACEPTADA** | Consistente con ADR-021; la capa de cada módulo apunta hacia dentro y el boundary entre módulos de negocio y `shared/` es explícito. |

---

## 5. Trazabilidad

### 5.1 Mapa del cambio

| Fichero | Acción |
|---|---|
| `shared/application/projection/PaymentMethodProjection.java` | **nuevo** (contenido idéntico al anterior) |
| `shared/application/projection/PostalCodeProjection.java` | **nuevo** (contenido idéntico al anterior) |
| `shared/infrastructure/erp/projection/PaymentMethodProjection.java` | eliminado (movido) |
| `shared/infrastructure/erp/projection/PostalCodeProjection.java` | eliminado (movido) |
| `shared/infrastructure/erp/projection/CountryProjectionResolver.java` | movido a `shared/infrastructure/erp/mapping/` |
| `shared/application/ports/ErpPaymentMethodGateway.java` | `import` actualizado |
| `shared/application/ports/ErpPostalCodeGateway.java` | `import` actualizado |
| `shared/application/usecase/LocatePaymentMethodUseCase{,Impl}.java` | `import` actualizado |
| `shared/application/usecase/LocatePostalCodeUseCase{,Impl}.java` | `import` actualizado |
| `shared/application/usecase/PostalCodeProjectionResolver.java` | `import` actualizado |
| `shared/application/strategy/{PostalCodeLookupStrategy,AbstractPostalCodeLookupStrategy}.java` | `import` actualizado |
| `shared/infrastructure/erp/wingest/paymentmethods/**` (gateway, mapper, entity) | `import` actualizado |
| `shared/infrastructure/erp/wingest/postalcodes/**` (gateway, mapper, entity, strategies) | `import` actualizado |
| `customer/application/ports/ErpCustomerGateway.java` | `import` actualizado |
| `customer/application/usecase/SyncCustomerUseCaseImpl.java` | `import` actualizado |
| `customer/infrastructure/erp/wingest/**` (gateway, mappers) | `import` actualizado |
| `provider/application/ports/ErpProviderGateway.java` | `import` actualizado |
| `provider/application/usecase/SyncProviderUseCaseImpl.java` | `import` actualizado |
| `provider/infrastructure/erp/wingest/**` (gateway, mappers) | `import` actualizado |
| `shared/src/test/.../shared/infrastructure/erp/projection/PaymentMethodProjectionTest.java` | movido a `shared/src/test/.../shared/application/projection/` |
| `shared/src/test/.../shared/infrastructure/erp/projection/CountryProjectionResolverTest.java` | movido a `shared/src/test/.../shared/infrastructure/erp/mapping/` |
| test guard de dirección de dependencias | **nuevo** (RED en T1 → GREEN en T4) |
| `docs/architecture/adr/ADR-005-…md` | nota *Amended by* + §"Reference-data projections" |
| `docs/architecture/adr/ADR-017-…md` | §4.3 deuda → RESUELTA |
| `docs/architecture/adr/ADR-022-…md` | §2.1: ruta citada actualizada |
| `skills/clean-architecture/SKILL.md` | §5, diagnóstico nº 8, banda 8/8, referencias `AGENTS.md §2.1` (hoy inexistente) |
| `AGENTS.md` | §2 (ubicación de la convención) + §7 (fila de ADR-023) |
| `odd/README.md` | fila del feature document |

### 5.2 Verificación

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"

# 1. La infracción, antes y después
grep -rn "^import com.digalco.erp.*\.infrastructure" --include='*.java' \
  */src/main/java/*/*/*/*/application | wc -l     # antes: 17 sentencias → después: 0

# 2. El guard, que es la fuente de verdad de la regla
./mvnw -pl shared,customer,provider -am test -Dtest=ApplicationLayerDependencyTest \
  -Dsurefire.failIfNoSpecifiedTests=false

# 3. Reactor completo (el build incremental enmascara roturas entre módulos)
./mvnw clean install -DskipTests
./mvnw clean test
```

> **Staleness (AGENTS.md §6.3)**: `customer/` y `provider/` resuelven
> `erp-bridge-shared` desde `~/.m2/repository`, no desde `target/classes`.
> Tras tocar `shared/` hay que ejecutar `./mvnw clean install -DskipTests`
> **antes** de testear los módulos dependientes, o usar `-am`.

---

## 6. Criterios de revisión

Este ADR se reevalúa —y se reemplaza— cuando:

1. Aparece un ERP Externo adicional (SQLpyme) cuya proyección **no** sea
   vendor-agnostic. Hoy la proyección es la misma para todos los vendors
   (ADR-005: *"both adapters return the SAME projection"*), que es la
   condición que hace que un tipo compartido en `application/` sea correcto.
   Si un vendor exigiera su propia forma, la proyección pasaría a ser
   **por vendor** y volvería al subárbol `infrastructure/erp/<vendor>/` —
   y entonces el contrato de salida de la capacidad se redefiniría (p. ej. un
   puerto que devuelva un tipo propio del módulo de negocio).
2. Una capacidad transversal necesita **más de un tipo de contrato** de salida
   (p. ej. una proyección de Postal Code y otra de Payment Method con
   invariantes propias). Entonces habría que decidir si el paquete
   `application/projection/` se subdivide por capacidad.
3. Se decide que `shared/` se parte en varios módulos Maven (hoy es uno), lo
   que cambiaría el modelo de dependencias entre módulos y, con él, la
   fijación de qué es "transversal".

---

*Fin del ADR. ACCEPTED el 2026-10-26. Implementación en curso en
`odd/tasks/reference-data-projection-application-layer.md`.*
