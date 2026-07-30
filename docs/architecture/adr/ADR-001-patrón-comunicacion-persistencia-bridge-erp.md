# ADR-001: Patrón de Comunicación y Persistencia del Bridge ERP

## Metadata

| Campo | Valor |
|---|---|
| **Estado** | Aceptado |
| **Fecha** | 2026-07-30 |
| **Alcance** | RF-1 a RF-8 (ver §[Trabajo futuro](#8-trabajo-fuera-de-alcance-de-este-adr)) |
| **Decisiones relacionadas** | Ninguna aún (ADR-002 cubrirá el stack técnico detallado) |

---

## 1. Contexto

El proyecto ERP es un servicio **bridge** que actúa como puente unidireccional entre dos sistemas:

- **Datom** (ERP interno): fuente de verdad. Gestiona clientes, proveedores, productos, albaranes de venta y compra, entregas a cuenta. Único consumidor del bridge.
- **ERP Externo**: sistema de facturación, recibos y contabilidad. No expone API REST; **se accede únicamente vía persistencia directa en Microsoft SQL Server** (JDBC).

### Restricciones y hechos relevantes

- **Datom es el único cliente** del bridge y reside en el mismo dominio de red → no se requiere autenticación entre Datom ↔ bridge.
- **Datom gestiona localmente el estado de cada sincronización** (`Pendiente`, `Pendiente Validación`, `Error`, `Sincronizado`) en su propia base de datos, actualizándolo a partir de la respuesta del bridge.
- El **ERP Externo no expone API REST**; toda interacción con él es **escritura o lectura JDBC** sobre su instancia de SQL Server.
- Volumen medio esperado: **100 – 5.000 sincronizaciones/día**.
- Requisitos no funcionales relevantes:
  - **RNF-1**: latencia `<1s` en sincronización, `<2s` en búsqueda, `<5s` en PDF, 30 ops concurrentes sin degradación.
  - **RNF-2**: disponibilidad `99.5%` mensual, recuperación `<30 min` ante caída.

### Requisitos funcionales en alcance (RF-1 a RF-8)

| RF | Descripción |
|---|---|
| RF-1, RF-2 | Búsqueda de facturas de venta y de compra |
| RF-3 | Solicitar PDFs de facturas de venta |
| RF-4, RF-4b, RF-4c | Sincronización, validación y eliminación de clientes |
| RF-5, RF-5b, RF-5c | Sincronización, validación y eliminación de proveedores |
| RF-6, RF-6b, RF-6c | Sincronización, validación y eliminación de productos |
| RF-7, RF-7b, RF-7c | Sincronización, validación y eliminación de albaranes de venta |
| RF-8, RF-8b, RF-8c | Sincronización, validación y eliminación de albaranes de compra |

---

## 2. Decisión

### 2.1. Comunicación Datom ↔ Bridge

**API REST síncrona.** Cada llamada de Datom espera una respuesta del bridge en la misma transacción lógica. El bridge no publica eventos hacia Datom ni acepta eventos de Datom.

### 2.2. Naturaleza del Bridge

**Bridge sin estado (stateless), sin base de datos propia.** Entre llamadas el bridge no retiene información; toda la "historia" de sincronización es propiedad de Datom.

### 2.3. Conectividad con el ERP Externo

**Una única conexión JDBC al ERP Externo** mediante `mssql-jdbc` 12.x (compatible con SQL Server 2022 y Java 25).

### 2.4. Modelo de respuesta: `Result<T, E>`

Toda operación devuelve un tipo `Result<T, ErrorSincronizacion>` con tres variantes:

| Variante | Significado | Acción esperada en Datom |
|---|---|---|
| `OK(datos)` | Operación exitosa | Actualizar estado local a `Sincronizado` con fecha/hora |
| `ErrorValidacion(motivo)` | Datos inconsistentes (ej. forma de pago no encontrada) | Estado `Pendiente Validación` con motivo |
| `ErrorTecnico(motivo)` | Fallo del ERP Externo (timeout, caída, etc.) | Estado `Error` con motivo |

### 2.5. Resiliencia en la capa de persistencia

La capa de infraestructura del bridge aplica **Resilience4j**:

- **Reintentos con backoff exponencial** ante errores técnicos del ERP Externo.
- **Circuit Breaker** sobre las llamadas al ERP Externo.
- Si el circuit breaker se abre o los reintentos se agotan → responder `ErrorTecnico("ERP_NO_DISPONIBLE")`. **Datom** registra estado `Error` y decide cuándo reintentar (RF-11 será el punto de reintento masivo cuando entre en alcance).

### 2.6. Alcance de las operaciones soportadas

El bridge cubre en este ADR:

- **Escrituras** (sincronización/validación/eliminación): RF-4 a RF-8.
- **Lecturas** (búsquedas y PDFs): RF-1, RF-2, RF-3.

---

## 3. Estructura del Proyecto

### 3.1. Multi-módulo Maven

```
erp/
├── shared/         Utilidades comunes (Result, errores, mappers)
├── customer/       RF-4, RF-4b, RF-4c
├── provider/       RF-5, RF-5b, RF-5c
├── catalog/        RF-6, RF-6b, RF-6c  [productos]
├── sales/          RF-1, RF-3, RF-7, RF-7b, RF-7c
└── purchasing/     RF-2, RF-8, RF-8b, RF-8c
```

> **Nota**: la especificación detallada de versiones (Java 25, Spring Boot 4.x, plugins Maven) se cubrirá en el **ADR-002** una vez se valide el bootstrap.

### 3.2. Estructura interna por módulo (Clean Architecture)

Cada módulo sigue la misma estructura de paquetes:

```
<módulo>/
├── domain/
│   ├── entities/              Entidades de negocio puras
│   └── value-objects/         Value Objects inmutables
├── application/
│   ├── use-cases/             Casos de uso (orquestación)
│   ├── ports/                 Interfaces (entrada/salida)
│   └── dto/                   DTOs de entrada y salida
└── infrastructure/
    ├── adapters/              Implementaciones JDBC contra ERP Externo
    ├── http/
    │   └── controllers/       Controllers REST
    └── config/                Configuración Spring + Resilience4j
```

**Reglas de dependencia**:

- `domain` no conoce a nadie.
- `application` depende solo de `domain`.
- `infrastructure` implementa los `ports` de `application` y traduce DTOs ↔ entidades.
- Las dependencias entre módulos se resuelven vía Maven (`shared` es la única dependencia transversal).

---

## 4. Estrategia de Implementación (enfoque aprendizaje)

El proyecto se aborda en **fases incrementales** para aprender el proceso con complejidad mínima:

### Fase 0 — Bootstrap (estructura, sin lógica)

- Crear proyecto Maven multi-módulo con los 6 módulos (`shared` + los 5 de negocio).
- Cada módulo con la estructura de paquetes `domain/`, `application/`, `infrastructure/` y archivos vacíos (`module-info.java` o `package-info.java`).
- Configuración base de Spring Boot: la aplicación arranca y expone `/actuator/health`.
- **Objetivo pedagógico**: validar el multi-módulo Maven, las dependencias entre módulos, el classpath y el arranque limpio.

### Fase 1 — End-to-end con un módulo (`customer`)

- Implementar **RF-4, RF-4b, RF-4c** completos.
- Aquí se valida el patrón completo:
  - Entity (`Cliente`) y value objects.
  - Use case (`SincronizarCliente`, `ValidarEliminacionCliente`, `EliminarCliente`).
  - Port (`ClienteExternoRepository`).
  - Adapter JDBC contra ERP Externo.
  - Controller REST.
  - `Result<T, ErrorSincronizacion>`.
  - Configuración Resilience4j.
- Tests de integración con Testcontainers (SQL Server) o H2 en modo compatible.
- **Objetivo pedagógico**: dominar el flujo completo antes de replicar.

### Fase 2 — Replicación del patrón

- `provider` (RF-5), `catalog` (RF-6), `sales` (RF-7), `purchasing` (RF-8).
- Estructura idéntica a `customer`; cambian entidades, mapeos, casos de uso.
- **Objetivo pedagógico**: confirmar que el patrón escala y detectar qué partes del esqueleto deben abstraerse a `shared`.

### Fase 3 — Endpoints de lectura y PDFs

- Implementar RF-1, RF-2, RF-3.
- Naturaleza distinta: **lecturas** contra ERP Externo y composición de PDFs.
- Reutilizar adaptadores JDBC de los módulos previos (sin acoplamiento cross-module indebido).
- **Objetivo pedagógico**: aplicar el patrón al lado de lectura, no solo al de escritura.

---

## 5. Consecuencias

### 5.1. Positivas

- **Simplicidad operativa**: bridge stateless, sin cola, sin worker, sin BD propia. Una JVM y una conexión JDBC.
- **Sin nueva infraestructura**: no se introduce broker de eventos (Kafka/RabbitMQ), ni base de datos intermedia.
- **Datom conserva su contrato**: ninguna ruptura en el lado de Datom; sigue siendo request/response.
- **Testabilidad alta**: tests de integración con H2 en modo compatible o Testcontainers sin estado de aplicación que resetear.
- **Migración futura menos costosa**: si en el futuro se necesita outbox, se introduce como adapter interno sin romper el contrato de los casos de uso.
- **Coste de entrada bajo**: nuevos desarrolladores entienden la arquitectura leyendo un solo ADR.
- **Alineado con RNF-1 y RNF-2**: la simplicidad del flujo facilita cumplir latencias y disponibilidad objetivo.

### 5.2. Negativas

- **Caída del ERP Externo impacta en línea**: Datom experimenta el fallo. Mitigado con Resilience4j (retries + circuit breaker), pero el control último del reintento queda en Datom.
- **Acoplamiento al esquema SQL Server del ERP Externo**: cambios de esquema en el ERP Externo requieren redeploy del bridge.
- **Sin "replay" tras crash prolongado**: al ser stateless, si el bridge se reinicia no hay operaciones "en vuelo" que recuperar — la responsabilidad es de Datom.
- **RF-11 y RF-12 pendientes**: cuando se definan, si requieren procesado en el bridge (no solo proxy/lectura), este ADR deberá revisarse (ver §[7](#7-criterios-de-revisión)).
- **Sin abstracción de proveedor externo todavía**: si el ERP Externo cambiase de SQL Server a API REST, los adapters JDBC deben reescribirse (mitigable vía un port bien diseñado).

---

## 6. Alternativas Consideradas

### Alternativa B — REST síncrona + Outbox interno en SQL Server

**Rechazada.** El estado de sincronización es propiedad de Datom; replicarlo en el bridge introduce doble fuente de verdad sin valor añadido al volumen actual. Además, añadiría una base de datos propia al bridge, rompiendo la decisión de "una sola conexión JDBC al ERP Externo".

### Alternativa C — Outbox + Broker de eventos (Kafka / RabbitMQ)

**Rechazada** porque:

- Introduce infraestructura pesada (broker) para un único productor en el mismo dominio.
- Cambia el contrato Datom ↔ bridge de síncrono a asíncrono, rompiendo RF-1..RF-8 que esperan respuesta inmediata.
- El SLA objetivo (99.5%) y el volumen (100–5k/día) no la justifican.

### Alternativa D — Polling del bridge contra Datom para sincronizar estados

**Rechazada.** Rompe la unidireccionalidad (Datom → bridge) y crea acoplamiento bidireccional innecesario. Datom ya es fuente de verdad de sus estados.

### Alternativa E — Sincronización bidireccional (Datom ↔ bridge ↔ ERP Externo con callbacks)

**Rechazada** por el mismo motivo: Datom nunca debe ser receptor pasivo de eventos del bridge (lo dice explícitamente el SPEC).

---

## 7. Criterios de Revisión

Este ADR debe reevaluarse — y eventualmente reemplazarse por uno nuevo — cuando se cumpla **cualquiera** de las siguientes condiciones:

1. **Volumen sostenido > 5.000 sincronizaciones/día.** Empezar a planificar capacidad (workers paralelos, sharding de base de datos).
2. **SLA de disponibilidad exigido sube a >99.9% (tres nueves)** para RF-4..RF-8. Resilience4j puede no ser suficiente.
3. **El ERP Externo pasa a exponer una API REST nativa.** Replantear el adapter JDBC; posiblemente Convivencia con API REST.
4. **Aparición de un segundo consumidor** distinto a Datom que necesite los mismos datos.
5. **Solicitud formal de asincronía** desde Datom para no bloquear al operario en operaciones >3s.
6. **RF-11 o RF-12 se confirman como operaciones que el bridge debe procesar** (no solo proxy/lectura), abriendo la necesidad de un outbox interno.

En cualquiera de estos casos se emite un **ADR-00X de revisión** que revoque y sustituya este, dejando este archivo por trazabilidad histórica.

---

## 8. Trabajo fuera de alcance de este ADR

### 8.1. Requisitos funcionales diferidos

- **RF-9 / RF-9b**: Sincronización de Entregas a Cuenta de Ventas.
- **RF-10 / RF-10b**: Sincronización de Entregas a Cuenta de Compras.
- **RF-11**: Sincronización Masiva de Registros Pendientes.
- **RF-12**: Consulta de Registros No Sincronizados.

Estos requisitos están en **modo borrador** en el SPEC y serán analizados en una iteración posterior. Cuando se trabajen, se emitirá un ADR-00X que cubra los nuevos patrones necesarios (probablemente entrega a cuenta se incorpore a los módulos `sales` y `purchasing`).

### 8.2. Decisiones a tomar en ADRs futuros

- **ADR-002**: Stack técnico detallado (versiones exactas de Java 25, Spring Boot 4.x, plugins Maven, gestor de dependencias, gestor de tests).
- **ADR-003**: Versionado y contratos de la API REST (URL prefix `/v1/...`, estrategia de versionado, política de deprecación).
- **ADR-00X (cuando se aborden los RF diferidos)**: Procesamiento de Entregas a Cuenta y/o Sincronización Masiva.

### 8.3. Nota de interpretación sobre RF-11 y RF-12

El SPEC literal menciona RF-11 ("sincronización masiva de pendientes") y RF-12 ("consulta de pendientes") como operaciones del bridge. Dado que en este ADR se ha decidido que **el estado de sincronización vive en Datom**, la interpretación provisional coherente con la arquitectura es:

- **RF-11**: reconciliación. Datom solicita al bridge los registros del ERP Externo por rango de fechas; Datom compara localmente y actualiza sus estados. **No hay procesamiento batch en el bridge.**
- **RF-12**: Datom consulta **su propia base de datos**; el bridge no participa.

Esta interpretación queda **abierta** y debe revisarse si las partes interesadas confirman otro alcance.