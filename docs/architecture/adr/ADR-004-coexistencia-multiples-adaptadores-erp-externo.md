# ADR-004: Coexistencia de Múltiples Adaptadores al ERP Externo

## Metadata

| Campo | Valor |
|---|---|
| **Estado** | Aceptado |
| **Fecha** | 2026-09-18 |
| **Alcance** | RF-1 a RF-8 (todos los módulos de negocio) |
| **Decisiones relacionadas** | ADR-001 §2.3 (conectividad con ERP Externo), ADR-001 §7 (criterios de revisión), [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md) (selector único `erp.adapter` — sustituye la forma por módulo de §2.3) |

---

## 1. Contexto

ADR-001 §2.3 asume **un único ERP Externo** (Wingest) accedido vía JDBC contra
Microsoft SQL Server. La realidad operativa es otra:

1. **Wingest** es el ERP Externo actual. Se accede directamente a su base de
   datos MSSQL vía JDBC (sin API REST). Es el caso contemplado por ADR-001.
2. **SQLpyme** es el ERP Externo nuevo, en paralelo a Wingest. Expone una
   **API REST propia** a la que nos conectamos. Es el caso previsto por
   ADR-001 §7.3 ("el ERP Externo pasa a exponer una API REST nativa") pero
   no resuelto arquitectónicamente.

Hoy (septiembre 2026) conviven dos clientes Datom distintos que apuntan a
ERPs Externos distintos: uno sigue contra Wingest, otro migra a SQLpyme.
El bridge debe ser capaz de atender a **ambos** sin reescribir su dominio.

Esto convierte el criterio ADR-001 §7.3 en realidad y obliga a revisar la
arquitectura de adaptadores.

### Restricciones y hechos relevantes

- El bridge es **stateless y multi-tenant lógico**: una sola JVM atiende a
  Datom, pero la elección del ERP Externo destino se hace por
  configuración (no por request).
- Los **puertos de salida** (`ErpCustomerGateway`,
  `ErpProviderGateway`, etc.) son contratos del dominio. **No
  pueden conocer al ERP concreto**.
- Los **adaptadores** implementan esos puertos. Hoy hay uno por ERP Externo
  por módulo.
- Sólo **un ERP está activo por despliegue**. Nunca se mezclan Wingest y
  SQLpyme en el mismo proceso.
- El equipo ya tuvo un placeholder (`StubErpCustomerGateway`) que
  mezclaba concerns de JDBC y de test. Eso se eliminó (commit `b00b6db`)
  y dio lugar a este ADR.

### Opciones consideradas

1. **Un único puerto genérico + N adaptadores intercambiables** (este ADR).
2. **Un puerto por ERP** (`WingestCustomerGateway`, `SqlpymeCustomerGateway`)
   cada uno inyectado condicionalmente.
3. **Strategy pattern dentro del use case**: el use case elige el adapter
   en runtime según un parámetro del DTO.

---

## 2. Decisión

Se adopta la **Opción 1**: un **puerto genérico por agregado** en
`application/ports/`, y **N adaptadores** en `infrastructure/external/<erp>/`
que lo implementan. La selección del adaptador activo se hace por
configuración al startup, nunca por request.

### 2.1. Contratos (puertos)

El dominio declara **un puerto por agregado**, no por ERP. El nombre refleja
el concepto externo, no la tecnología:

```java
// customer/application/ports/ErpCustomerGateway.java
public interface ErpCustomerGateway {
    Optional<Customer> findByCode(Code code);
    Result<CustomerDto, ErrorSincronizacion> save(Customer customer);
}
```

Aplicar la misma convención en los demás módulos:
`ErpProviderGateway`, `ErpProductGateway`,
`ErpSalesDeliveryGateway`, `ErpPurchaseDeliveryGateway`.

### 2.2. Estructura de paquetes por módulo

```
<module>/infrastructure/
├── config/                ← wiring del módulo (Configuration + Bean declarations)
├── external/              ← adaptadores al ERP Externo (este ADR)
│   ├── wingest/           ← JDBC contra MS SQL (Wingest)
│   │   ├── adapter/
│   │   │   └── WingestCustomerGateway.java
│   │   ├── config/
│   │   │   ├── WingestDataSourceConfig.java
│   │   │   └── WingestProperties.java
│   │   └── exception/
│   │       └── WingestDataAccessException.java
│   └── sqlpyme/           ← REST contra la API (SQLpyme)
│       ├── adapter/
│       │   └── SqlpymeCustomerGateway.java
│       ├── client/
│       │   ├── SqlpymeApiClient.java
│       │   └── SqlpymeApiException.java
│       ├── config/
│       │   ├── SqlpymeRestClientConfig.java
│       │   └── SqlpymeProperties.java
│       └── mapper/
│           └── SqlpymeCustomerMapper.java
├── http/
│   └── controller/        ← API inbound del bridge
└── package-info.java
```

Reglas:

- **Cada ERP vive en su propio sub-paquete** (`external/wingest/`,
  `external/sqlpyme/`). El árbol interno es paralelo: `adapter/`, `config/`,
  `exception/`, `mapper/` (donde aplique).
- **`adapter/`** contiene la clase que implementa el puerto del dominio.
- **`config/`** contiene las clases `@Configuration` y las
  `@ConfigurationProperties` del ERP concreto.
- **`exception/`** contiene tipos de error específicos del ERP (traducción
  de excepciones técnicas a `ErrorSincronizacion`).
- **`mapper/`** sólo existe donde haga falta (e.g. SQLpyme con REST casi
  siempre; Wingest con JDBC puede no necesitarlo si el dominio y las
  columnas MS SQL se parecen 1:1).
- **`http/controller/`** es la API **inbound** del bridge (lo que Datom
  consume). No confundir con `external/sqlpyme/client/` que es la API
  **outbound** que el bridge consume.

### 2.3. Selección del adaptador activo

> **Forma vigente**: la selección se hace con **un único selector global**
> `erp.adapter` (ver [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md)).
> La forma por módulo que se muestra más abajo queda **sustituida**; se
> conserva aquí por trazabilidad histórica (ver §2.3-bis).

La elección se hace por **propiedad de configuración**, no por perfil de
Spring ni por `@Primary`:

```yaml
# application.yml
erp:
  adapter: wingest   # o "sqlpyme"
```

Cada adaptador activa su wiring sólo si su vendor está seleccionado:

```java
// WingestDataSourceConfig.java
@Configuration
@ConditionalOnProperty(
    name = "erp.adapter",
    havingValue = "wingest"
)
public class WingestDataSourceConfig { ... }

// SqlpymeRestClientConfig.java
@Configuration
@ConditionalOnProperty(
    name = "erp.adapter",
    havingValue = "sqlpyme"
)
public class SqlpymeRestClientConfig { ... }
```

**Consecuencia**: en cada despliegue hay **exactamente un** bean
`ErpCustomerGateway` activo. Si la propiedad está mal escrita o
falta, el contexto de Spring **falla al startup** con un error claro
(`No qualifying bean of type 'ErpCustomerGateway'`).

### 2.3-bis. Forma por módulo (sustituida por ADR-018)

Históricamente la selección era **por módulo**, con una clave por módulo
(de hecho, cuatro: dos para los módulos de negocio y dos para las
capacidades cross-module de `shared/`).
ADR-008 §2.3 acortó antes la forma `erp.<module>.external.adapter` a
`erp.<module>.adapter`. La forma vigente era:

```yaml
# application.yml
erp:
  customer:
    adapter: wingest   # o "sqlpyme"
```

```java
@ConditionalOnProperty(
    name = "erp.<module>.adapter",
    havingValue = "wingest"
)
```

Esa forma contradecía el modelo de despliegue que este mismo ADR fija en §1
(«Sólo un ERP está activo por despliegue»): cuatro interruptores que sólo
coincidían por casualidad permitían un despliegue mixto (Wingest en
`customer/`, SQLpyme en `provider/`). ADR-018 §"Deuda técnica" en ADR-017 ya
lo señalaba. La decisión vigente —un selector global `erp.adapter` para todos
los módulos y capacidades— está en
[ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md).

### 2.4. Por qué NO un puerto por ERP (Opción 2 rechazada)

Tener `WingestCustomerGateway` y `SqlpymeCustomerGateway` como
contratos separados rompe Clean Architecture: **el dominio sabría qué ERPs
existen**. Cualquier referencia al ERP concreto en `application/` es un
acoplamiento indebido. Los casos de uso (`SyncCustomerUseCaseImpl`)
quedarían atados a un ERP particular.

### 2.5. Por qué NO strategy en el use case (Opción 3 rechazada)

Pasar el ERP como parámetro del DTO o decidirlo por header HTTP significa
que **el dominio conoce al ERP**. Mismo problema que la Opción 2, agravado:
ahora el use case tiene que despachar por tipo, la lógica se ramifica, y
los tests tienen que cubrir todas las combinaciones.

### 2.6. Eliminación del paquete `infrastructure/persistence/`

Antes de este ADR el módulo `customer/` tenía un árbol
`infrastructure/persistence/jpa/{entity,mapper,repository}/` con sólo
`package-info.java` placeholders. Se elimina (commit `d67909f`).

**Justificación**:

- El bridge es stateless (ADR-001 §2.2). No tiene base de datos propia.
- Cualquier artefacto que el bridge deba persistir vive en el ERP Externo
  → está bajo `external/`.
- Si en el futuro aparece un caso que sí requiera BD local (outbox, cache,
  auditoría), se recrea el árbol `infrastructure/persistence/` con un ADR
  propio justificándolo. No se deja pre-creado.

---

## 3. Cambios concretos aplicados

| Acción | Archivo / Carpeta | Commit |
|---|---|---|
| Eliminado | `customer/infrastructure/persistence/StubErpCustomerGateway.java` | `b00b6db` |
| Modificado | `customer/infrastructure/config/CustomerConfiguration.java` (sin `@ConditionalOnBean`, JavaDoc apunta a `external/`) | `b00b6db` |
| Creado | `customer/infrastructure/external/package-info.java` (paquete reservado con la convención) | `b00b6db` |
| Eliminado | `customer/infrastructure/persistence/jpa/{entity,mapper,repository}/package-info.java` | `d67909f` |

Los **adaptadores concretos** (`WingestCustomerGateway`,
`SqlpymeCustomerGateway`, etc.) se implementan en cambios separados
siguiendo el flujo SDD estándar (`/sdd-new <adaptador-wingest>`,
`/sdd-new <adaptador-sqlpyme>`). Este ADR sienta la convención, no los
implementa.

---

## 4. Consecuencias

### 4.1. Positivas

- **Dominio limpio**: `application/` no sabe qué ERPs existen. Mañana se
  añade un tercero (e.g. SAP) sin tocar ni un use case.
- **Selección centralizada**: una sola propiedad (`erp.adapter`, ver ADR-018)
  controla toda la integración. Cambio de ERP = cambio de config, no de
  código.
- **Testabilidad**: cada adaptador se testea en aislamiento con su propio
  harness (Wingest con Testcontainers MSSQL, SQLpyme con WireMock /
  MockServer). Los use cases se testean contra el **puerto**, no contra
  un ERP concreto.
- **Resilience4j por adaptador**: cada `@Configuration` del ERP cablea su
  propio `@CircuitBreaker` y `@Retry`. Las políticas pueden divergir sin
  contaminar al otro ERP.
- **Errores localizados**: `WingestDataAccessException` y
  `SqlpymeApiException` se traducen a `ErrorSincronizacion.TechnicalError`
  dentro del adaptador. El use case nunca ve `SQLException` ni
  `RestClientException`.

### 4.2. Negativas

- **Más carpetas**: cada ERP nuevo añade un sub-paquete entero. Mitigado
  con la convención paralela (`adapter/`, `config/`, `exception/`,
  `mapper/`) que hace predecible el árbol.
- **Configuración obligatoria**: olvidar `erp.adapter`
  rompe el startup. Mitigado con un test de contexto Spring mínimo que
  verifica el wiring en cada CI.
- **Sin runtime swap**: una vez arrancado el bridge, no se puede cambiar
  de ERP sin reiniciar. **Esto es intencional**: el bridge no es un
  router, es un proxy configurado. Si el requisito cambia, se evalúa
  refactor a Opción 3.

---

## 5. Relación con ADR-001

| Sección ADR-001 | Vigente tras este ADR | Notas |
|---|---|---|
| §2.1 (comunicación Datom ↔ bridge, REST síncrona) | ✅ Vigente | Sin cambios |
| §2.2 (bridge stateless) | ✅ Vigente | Reforzada por §2.6 de este ADR |
| §2.3 (conectividad con ERP Externo) | ⚠️ **Sustituida por §2 de este ADR** | Asumía un único ERP via JDBC; ahora hay N ERPs vía N tecnologías |
| §2.4 (modelo `Result<T,E>`) | ✅ Vigente | Sin cambios |
| §2.5 (Resilience4j) | ✅ Vigente | Se aplica por adaptador (§4.1 de este ADR) |
| §7.3 (criterio "ERP Externo expone API REST") | ✅ Vigente, ya consumido | SQLpyme es el caso |
| §7 general | ✅ Vigente | Cualquier nuevo criterio dispara un ADR de revisión |

ADR-001 §2.3 queda **sustituida por la sección 2 de este ADR** para
efectos de arquitectura de adaptadores. El resto de ADR-001 sigue
plenamente vigente.

---

## 6. Criterios de revisión

Este ADR se revalúa — y se reemplaza — cuando:

1. Aparece un **tercer ERP Externo** que no encaje en `external/<erp>/`
   (e.g. un ERP que requiera SOAP, gRPC, o消息队列).
2. Se necesita **selección por request** (Datom elige el ERP en runtime,
   no por configuración). Ahí la Opción 3 (strategy en el use case)
   vuelve a ser viable y probablemente necesaria.
3. **Wingest o SQLpyme cambian de tecnología** (e.g. Wingest expone REST,
   SQLpyme expone JDBC). El sub-paquete conserva su nombre pero el
   contenido cambia; si la inversión es grande, se renombra.

---

## 7. Trabajo fuera de alcance de este ADR

### 7.1. Implementación de los adaptadores

Este ADR **define la convención**, no implementa los adaptadores. Cada
adaptador se aborda como un cambio SDD independiente:

- `/sdd-new wingest-customer-adapter` — JDBC adapter contra MS SQL para
  clientes.
- `/sdd-new sqlpyme-customer-adapter` — REST adapter contra la API para
  clientes.
- Idem para `provider`, `catalog`, `sales`, `purchasing`.

### 7.2. Renombrado del puerto

> **Resuelto por ADR-008** (`docs/architecture/adr/ADR-008-erp-gateway-naming-convention.md`,
> 2026-09-30). El debate sobre el sufijo del puerto (`Repository` vs
> `Gateway`) y el prefijo (`External` vs `Erp`) se cerró a favor de
> `ErpCustomerGateway` (puerto) y `WingestCustomerGateway` (adaptador).
> La sección original que listaba los candidatos queda aquí por
> trazabilidad histórica.

### 7.3. Migración a un único ERP

Si en algún momento Wingest queda deprecado y todos los clientes migran a
SQLpyme, este ADR puede **derogarse** y `external/wingest/` se elimina.
Antes de derogarlo, sin embargo, hay que migrar todos los despliegues.
