# ADR-057: Demarcación transaccional homogénea y convención de logging en los adaptadores ERP

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-09 |
| **Alcance** | Los adaptadores Wingest de `shared/`, `customer/`, `provider/`, `catalog/`, `sales/` y `purchase/` (la demarcación transaccional y las trazas de log de la capa `infrastructure/`), el guard test `shared/src/test/java/com/digalco/erp/shared/infrastructure/erp/wingest/demarcation/TransactionalDemarcationGuardTest.java` (nuevo), y `WingestSqlExceptionTranslator` (el log de fallo). **No toca** el contrato HTTP de error (ADR-050), ni las columnas físicas de Wingest, ni la lógica de negocio, ni la semántica de rollback ya propiedad de ADR-056. |
| **Modifica** | No modifica ADR-001 a ADR-056. Enmienda ADR-056 §2.4 (la forma del mensaje del `log.error`) y ADR-056 §2.5 (la demarcación pasa a ser una regla explícita del adaptador). |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture: la capa `application/` no depende del framework), [ADR-021](./ADR-021-shared-wingest-mapping-utilities.md) §2.1 (utilidades técnicas transversales en `shared/`), [ADR-050](./ADR-050-http-error-contract-standardization.md) §4 (el `@RestControllerAdvice` global queda fuera de alcance), [ADR-056](./ADR-056-clasificacion-canonica-fallos-sql-wingest.md) §2.4, §2.5 (clasificación canónica y rollback-only) |
| **Tracking** | [`odd/tasks/task-24-transactional-demarcation-and-logging.md`](../../../odd/tasks/task-24-transactional-demarcation-and-logging.md) |

---

## 1. Contexto

### 1.1 La demarcación transaccional era casi homogénea, con cuatro huecos

El bridge tiene 27 anotaciones `@Transactional` en código de producción, todas a nivel de método,
todas con la propagación por defecto (`REQUIRED`) y **ninguna** con `rollbackFor`. La regla de
hecho era ya homogénea: **lectura → `@Transactional(readOnly = true)`; escritura compuesta →
`@Transactional`**. Los pathways de escritura (`WingestCustomerGateway.save`,
`WingestProviderGateway.save`, `WingestCatalogGateway.syncProduct`,
`WingestSalesNoteGateway.create/update/delete`, `WingestPurchaseNoteGateway.save/delete`) y los
gateways de auditoría (`@Transactional(readOnly = true)`) la cumplían.

Los huecos eran cuatro:

| Hueco | Qué le faltaba |
|---|---|
| `WingestPostalCodeGateway` (2 consultas) | ninguna anotación |
| `WingestPaymentMethodGateway` (2 consultas) | ninguna anotación |
| `WingestCategoryGateway` (1 consulta) | ninguna anotación |
| `WingestNewContadorJpaRepository.findNumeroById` | sin `readOnly = true` (sus tres métodos mutantes sí la traían, correctamente) |

El efecto no era cosmético: una consulta de referencia sin demarcación se ejecuta fuera de
transacción (Spring Data abre y cierra su propia transacción), de modo que la lectura no participa
del contexto transaccional de la petición que la origina.

### 1.2 Un `final` impedía que la demarcación se aplicara

Los tres gateways de lectura de `shared/` eran `public final class`. Spring aplica la demarcación
por proxy (CGLIB, `spring.aop.proxy-target-class=true` por defecto en Spring Boot) y **CGLIB no
puede subclasificar una clase `final`**: la anotación habría sido decorativa. Las clases quedan, por
tanto, **no `final`** —igual que los demás gateways del bridge—, y el motivo queda escrito en el
código.

### 1.3 Dos gramáticas de log convivían

El repositorio tiene ~24 trazas `debug` y ~9 `info` de petición, y **ningún** `log.warn` ni
`log.error` antes de este lote. Pero las trazas seguían **dos gramáticas distintas**:

```java
// gramática de casa: pares key={} separados por espacios
log.debug("findReferenceByCode code={}", code.value());
log.debug("syncProduct sku={}", product.sku().value());
log.info("sync {}", LogSanitizer.sanitize(dto));

// gramática de prosa: paréntesis y comas
log.debug("Wingest JDBC containment lookup (codpais={}, postalCode={})", codpais, postalCode);
log.debug("Wingest category lookup (desadi={})", categoryText);
```

Con dos gramáticas, un operador no puede filtrar el log por operación sin conocer la clase que
lo escribió, y ninguna herramienta puede parsear una línea de forma uniforme.

### 1.4 El fallo no era observable

Hasta TASK-21 (ADR-056) no existía **ningún** `log.error` en el código de producción: un fallo de
persistencia se traducía en un `Result.Error` y moría ahí, sin rastro. ADR-056 centralizó el
`log.error` en `WingestSqlExceptionTranslator`, pero lo escribió en la gramática de prosa:

```java
log.error("Wingest persistence failure: operation={}, category={}, cause={}",
        operation, category.label(), causeMessage, ex);
```

### 1.5 No hay infraestructura de logging estructurado

No hay `@ControllerAdvice`, ni MDC, ni encoder de logging estructurado. `LogSanitizer` enmascara
PII en el JSON de los DTO que registran los nueve controllers, y es el único mecanismo de
protección de PII del repositorio.

---

## 2. Decisión

### 2.1 La demarcación transaccional vive en el ADAPTADOR

La demarcación se declara **siempre en la capa `infrastructure/`**, nunca en la capa
`application/` ni en el caso de uso.

**Por qué en el adaptador.** `@Transactional` es una anotación del framework (Spring). La capa
`application/` no puede depender del framework: ADR-002 §5 fija que la `application/` sólo depende
del `domain/`, y la guarda `ApplicationLayerDependencyTest` falla el build si una capa de
aplicación referencia un paquete de infraestructura. Poner la demarcación en el caso de uso
obligaría a los VOs de dominio y a los DTOs de aplicación a hablar de transacciones, y haría que
el puerto (el contrato de negocio) dejara de ser agnóstico respecto del mecanismo de persistencia.
El puerto sigue siendo "dame el cliente con este código"; quién abre la transacción es una
decisión del adaptador.

### 2.2 La matriz de demarcación

| Adaptador | Módulo | Tipo | Anotación |
|---|---|---|---|
| `WingestPostalCodeGateway` | `shared/` | lectura | `@Transactional(readOnly = true)` (por método) |
| `WingestPaymentMethodGateway` | `shared/` | lectura | `@Transactional(readOnly = true)` (por método) |
| `WingestCategoryGateway` | `shared/` | lectura | `@Transactional(readOnly = true)` (por método) |
| `WingestNewContadorJpaRepository.findNumeroById` | `shared/` | lectura | `@Transactional(readOnly = true)` |
| `WingestNewContadorJpaRepository.advanceIfGreater / increment / incrementBy` | `shared/` | escritura | `@Transactional` (lectura-escritura) |
| `WingestCounterService` | `shared/` | escritura compuesta | `@Transactional` (a nivel de clase) |
| `WingestCustomerGateway.findReferenceByCode` | `customer/` | lectura | `@Transactional(readOnly = true)` |
| `WingestCustomerGateway.save` | `customer/` | escritura compuesta | `@Transactional` |
| `WingestProviderGateway.existsByCode` | `provider/` | lectura | `@Transactional(readOnly = true)` |
| `WingestProviderGateway.save` | `provider/` | escritura compuesta | `@Transactional` |
| `WingestCatalogGateway.syncProduct` | `catalog/` | escritura compuesta | `@Transactional` |
| `WingestProductReferenceGateway.existsBySku` | `catalog/` | lectura | `@Transactional(readOnly = true)` |
| `WingestSalesNoteGateway.findNoteStatus` | `sales/` | lectura | `@Transactional(readOnly = true)` |
| `WingestSalesNoteGateway.create / update / delete` | `sales/` | escritura compuesta | `@Transactional` |
| `WingestSalesNoteAuditGateway.expectedSnapshot / findSnapshot / findSnapshotsBetween` | `sales/` | lectura | `@Transactional(readOnly = true)` |
| `WingestPurchaseNoteGateway.isAlreadyInvoiced / exists` | `purchase/` | lectura | `@Transactional(readOnly = true)` |
| `WingestPurchaseNoteGateway.save / delete` | `purchase/` | escritura compuesta | `@Transactional` |
| `WingestPurchaseNoteAuditGateway.expectedSnapshot / findSnapshot / findByDateRange` | `purchase/` | lectura | `@Transactional(readOnly = true)` |
| `ProviderReferenceGateway.existsProvider` | `purchase/` | lectura | `@Transactional(readOnly = true)` |
| `PaymentMethodReferenceGateway.existsPaymentMethod` | `purchase/` | lectura | `@Transactional(readOnly = true)` |
| `ProductReferenceGateway.existsProduct` | `purchase/` | lectura | `@Transactional(readOnly = true)` |

Reglas de la matriz:

1. **Lectura** (consulta pura de referencia o de estado) → `@Transactional(readOnly = true)`.
2. **Escritura compuesta** (UPSERT, alta, actualización, borrado en cascada, avance de contador) →
   `@Transactional` con la propagación por defecto (`REQUIRED`), sin `readOnly`.
3. La demarcación se aplica **por método** cuando el adaptador mezcla lectura y escritura
   (`WingestCustomerGateway`, `WingestProviderGateway`, `WingestSalesNoteGateway`,
   `WingestPurchaseNoteGateway`) y **a nivel de clase** cuando todas las operaciones del adaptador
   son del mismo tipo (`WingestCounterService`).
4. Un gateway **no** es `final` cuando lleva demarcación: el proxy de Spring es CGLIB y CGLIB no
   puede subclasificar una clase `final`.
5. Un método **no** lleva `readOnly = true` si muta filas.

### 2.3 El guard test que fija la demarcación

Una regla que nadie verifica es un deseo. El guard test
`shared/src/test/java/com/digalco/erp/shared/infrastructure/erp/wingest/demarcation/TransactionalDemarcationGuardTest.java`
comprueba **por reflexión**:

- que los tres gateways de lectura de `shared/` declaren **exactamente** sus métodos públicos
  esperados (una consulta nueva sin anotar rompe el build) y que cada uno lleve
  `@Transactional(readOnly = true)`;
- que `WingestNewContadorJpaRepository.findNumeroById` lleve `@Transactional(readOnly = true)`;
- que sus tres métodos mutantes **no** sean de sólo lectura.

El guard vive en `shared/` porque los tres gateways y el repositorio de contadores son de
`shared/`; el mismo patrón puede replicarse en `test-support/` si los módulos de negocio
necesitan fijar sus propios adaptadores.

### 2.4 Un fallo capturado marca la transacción como rollback-only, y no se declara `rollbackFor`

El rollback de un fallo de persistencia ya lo posee ADR-056 §2.5: `WingestSqlExceptionTranslator`
marca la transacción capturada como **rollback-only** (`TransactionAspectSupport
.currentTransactionStatus().setRollbackOnly()`), de modo que una escritura parcial nunca se
confirma.

**No se declara `rollbackFor` en ningún sitio**, y no se añadirá: todos los fallos esperados del
bridge son **unchecked** (`DataAccessException` y sus subtipos, `DomainException` y sus subtipos,
`TechnicalFailureException`), y Spring ya revierte la transacción ante una excepción unchecked. Un
`rollbackFor` sólo sería necesario para.checked exceptions, y el bridge no captura ninguna: el
`rollbackFor = Exception.class` sería un ruido que además debilita la señal (una excepción
checked de bajo nivel dejaría de revertirse sola).

### 2.5 La convención de logging

Una sola gramática para todo el repositorio:

| Nivel | Cuándo | Regla |
|---|---|---|
| `debug` | la traza de **una** operación | mensaje = `<operación> key={} key={}` |
| `info` | **una** petición (entrada de un endpoint) | mensaje = `<operación> key={} key={}` |
| `error` | **un** fallo | mensaje = `<operación> key={} key={}` + la excepción como **último** argumento |

La gramática del mensaje es una y sola:

```text
<operación> key={} key={}
```

- **`<operación>`** es el nombre de la operación (el método), sin prefijo de vendor ni de clase:
  `findByCodeContaining`, `syncProduct`, `wingestPersistenceFailure`.
- Los pares son **`key=value` separados por un espacio**: sin prefijo de prosa, sin paréntesis y
  sin comas entre los pares.
- Un `error` **debe** llevar la excepción como último argumento, para que la traza llegue al log.
- Un mensaje de fallo **debe** nombrar la operación, la categoría del fallo y la causa.

Ejemplos:

```java
log.debug("findByCodeContaining codpais={} postalCode={}", codpais, postalCode);
log.info("sync {}", LogSanitizer.sanitize(dto));
log.error("wingestPersistenceFailure operation={} category={} cause={}",
        operation, category.label(), causeMessage, ex);
```

### 2.6 El log de fallo está centralizado

El único `log.error` del bridge es el de `WingestSqlExceptionTranslator.handle(...)` (ADR-056
§2.2): es el único punto donde se conoce la taxonomía del fallo, y por tanto el único punto donde
se puede nombrar la **categoría**. Ningún adaptador escribe su propio `log.error` de persistencia:
captura la excepción y delega en el traductor.

### 2.7 La regla de PII

La convención **no introduce PII**:

- un DTO que se registra pasa por `LogSanitizer` (`shared/infrastructure/util/LogSanitizer.java`),
  que enmascara los campos personales antes de serializar;
- un mensaje de fallo **nunca** registra un DTO completo ni un payload crudo: nombra la operación,
  la categoría y la causa (el mensaje de la causa más específica de SQL, que es un texto técnico del
  servidor, no un dato del cliente);
- las claves que se registran en las trazas de lectura de `shared/` son **códigos de negocio**
  (`codpais`, `forpag`, `desadi`), nunca nombres, direcciones o identificadores fiscales.

---

## 3. Consecuencias

### Positivas

1. **La demarcación es homogénea y verificable**: la matriz de §2.2 no depende de la memoria de
   quien escribe, y el guard test la fija en el build.
2. **Las lecturas de referencia participan de la transacción** de la petición que las origina.
3. **Un solo formato de log**: una línea se parsea sin conocer la clase que la escribió.
4. **El fallo es observable y accionable**: `error` nombra operación, categoría y causa, y lleva la
   traza.
5. **Ninguna PII nueva**: la regla de `LogSanitizer` se mantiene y se hace explícita.

### Negativas

1. **Tres clases han dejado de ser `final`**: es el precio de que la demarcación sea real y no
   decorativa (CGLIB no puede subclasificar una clase `final`).
2. **La convención no es una herramientas**: no hay MDC ni logging estructurado, así que el
   `key=value` es una convención para el ojo y el `grep`, no un formato parseable por máquina. Se
   deja como seguimiento (§6).
3. **La gramática de prosa sigue viva fuera de la superficie de esta tarea**: las trazas de
   `WingestCounterService` (`shared/.../counter/service/`) y el sufijo de prosa de
   `purchase/.../gateway/ProductReferenceGateway` quedan pendientes (§6).

---

## 4. Alternativas descartadas

1. **Un `@RestControllerAdvice` global.** Se descartó ya en ADR-050 §4.1: los contextos de test de
   módulo escanean sólo su propio paquete, de modo que un advice global se aplicaría en
   producción (`app/`) y no en los slice tests, introduciendo una divergencia entre el contexto de
   test y el de producción. Sigue **fuera de alcance**: no es un problema de demarcación
   transaccional ni de formato de log.
2. **Bloques `catch` por adaptador.** Descartados: ADR-056 §2.6 ya decidió que los tres gateways
   delegan en un clasificador canónico. Un `catch` por adaptador duplicaría la clasificación del
   fallo y multiplicaría los `log.error`, que es exactamente lo que esta ADR centraliza (§2.6).
3. **Declarar `rollbackFor = Exception.class` en todas las demarcaciones.** Descartado: todos los
   fallos esperados son unchecked y Spring ya revierte ante ellos (§2.4); la declaración sería ruido
   y ocultaría la regla real.
4. **Poner la demarcación en la capa `application/` o en el caso de uso.** Descartado: ADR-002 §5
   prohíbe que la capa de aplicación dependa del framework, y la demarcación es una decisión del
   adaptador (§2.1).
5. **Un MDC por petición (`requestId`, `operation`).** Descartado **ahora**: no hay encoder de
   logging estructurado en el repositorio (§1.5), así que el MDC no se vería en la salida; y su
   ciclo de vida en un servicio stateless con un solo caller (ADR-001 §2.2) es trivial. Se deja
   como seguimiento (§6).
6. **Dejar los gateways `final` y aceptar una demarcación decorativa.** Descartado: una anotación
   que Spring no puede aplicar es peor que no tenerla, porque aparenta una garantía que no existe
   (§1.2).

---

## 5. Verificación

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl shared -am test
./mvnw -pl shared -am verify
./mvnw -q test-compile
```

Criterios de aceptación comprobados:

- El guard test `TransactionalDemarcationGuardTest` falla (4 de 5 aserciones) contra el código
  anterior a esta ADR y pasa (5 de 5) contra el código actual.
- `./mvnw -pl shared -am test` → 1118 tests, 0 fallos.
- `./mvnw -pl shared -am verify` → 52 ITs contra SQL Server real, 0 fallos.
- `./mvnw -q test-compile` sobre el reactor completo → sin errores.
- `grep -rn "log.error\|log.warn" --include="*.java" */src/main/java` → **una** ocurrencia: el
  `log.error` de `WingestSqlExceptionTranslator`, con la excepción como último argumento.
- `grep -rn "rollbackFor" --include="*.java" */src/main/java` → sin resultados.

---

## 6. Seguimiento

1. **Aplicar la gramática de casa a las trazas restantes en la misma clase de inconsistencia**:
   las de `shared/.../counter/service/WingestCounterService.java` (prosa con paréntesis y sin
   `key=value`) y el sufijo de prosa de
   `purchase/.../infrastructure/gateway/ProductReferenceGateway.java`. Fuera de la superficie de
   TASK-24.
2. **MDC + encoder estructurado**: dar a la convención `key=value` una salida parseable por
   máquina. Requiere una decisión sobre el encoder de logging, que es transversal a todo el
   bridge.
3. **Guards de demarcación en los módulos de negocio**: replicar el patrón del guard de `shared/`
   si `customer/`, `provider/`, `catalog/`, `sales/` o `purchase/` quieren fijar sus propios
   adaptadores (el guard de `shared/` sólo alcanza a los adaptadores de `shared/`).

---

## 7. Cross-references

- ADR-002 §5 — Clean Architecture: la demarcación transaccional es una preocupación de
  `infrastructure/`; la `application/` no depende del framework.
- ADR-021 §2.1 — las utilidades técnicas transversales (como la convención de logging) viven en
  `shared/`.
- ADR-050 §4 — el `@RestControllerAdvice` global queda fuera de alcance por la divergencia entre
  el contexto de test de módulo y el de producción.
- ADR-056 §2.2, §2.4, §2.5 — el clasificador canónico de fallos SQL, el único `log.error` con
  causa y el marcado rollback-only de la transacción capturada.
- `odd/tasks/task-24-transactional-demarcation-and-logging.md` — feature document de TASK-24.
