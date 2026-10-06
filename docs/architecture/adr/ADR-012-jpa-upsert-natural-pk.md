# ADR-012: UPSERT Semantics for Natural-PK JPA Repositories

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-10-05 |
| **Promoción** | Aceptado el 2026-10-06 sin change dedicado. Originado en la limpieza de comments de `WingestCustomerGateway` (rationale migrado a este ADR). Skill `jpa-repository-conventions` codifica la regla transversal. |
| **Alcance** | Repositorios JPA del bridge con `@Id` no-null + identificador natural externo (Datom `code`). Implementación de referencia: `customer/infrastructure/erp/wingest/repository/WingestCustomerJpaRepository.java` (7 líneas) + `WingestCustomerGateway.save()` |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.2 (stateless, single-caller), [ADR-007](./ADR-007-two-path-vo-construction.md) §3.8 (reload-after-UPSERT), [ADR-009](./ADR-009-politica-truncado-campos-sync-erp.md) §2.2 (mapper caps + adapter checks) |

---

## 1. Contexto

El bridge persiste en el ERP Externo (Wingest, pronto SQLpyme) usando
Spring Data JPA. El `@Id` de las entity classes (`CustomerEntity`,
próximamente `ProviderEntity`) **no** es un surrogate autoincremental:
es el **identificador natural externo** que viene de Datom (`Integer
code` en `CustomerEntity`).

Esto significa que `JpaRepository.save(entity)` con `@Id` no-null
delega en `EntityManager.merge(entity)` → **UPSERT** (UPDATE si la fila
existe, INSERT si no).

Al mismo tiempo, el bridge es **stateless** y de **single-caller**
(ADR-001 §2.2): solo Datom le habla. Esto es un invariante
arquitectónico, no una condición del runtime.

Surgen tres preguntas:

1. ¿Cómo se evita una carrera UPSERT-vs-UPDATE entre dos peticiones
   simultáneas del mismo cliente?
2. ¿Se necesita `@Version` (optimistic locking) o `@Lock(PESSIMISTIC_*)`?
3. ¿Quién es responsable de detectar el caso "INSERT y UPDATE
   concurrentes" si el invariante single-caller se rompe?

## 2. Decisión

1. **`JpaRepository.save(entity)` es la única operación de escritura**.
   No se escriben queries UPSERT. No se usa `EntityManager`
   directamente. El UPSERT viene gratis con `save()` + `@Id` no-null.
2. **No se usa `@Version`**. Sin optimistic locking. La protección
   contra carreras viene del invariante single-caller (§3), no del
   framework.
3. **No se usa `@Lock(PESSIMISTIC_*)`**. Sin `SELECT ... FOR UPDATE`.
4. **El invariante single-caller es arquitectónico, no técnico**. Lo
   sostiene ADR-001 §2.2. Si en el futuro aterriza un segundo caller,
   este ADR se revisa y se añaden las protecciones técnicas que el
   nuevo escenario exija.
5. **El write path siempre recarga tras el save** (reload-after-UPSERT,
   ADR-007 §3.8). El reload emite el `findById(code)` que, dado el
   UPSERT previo, **siempre debe devolver la fila** — `orElseThrow`
   defensivo contra bugs de driver/transacción/triggers.

## 3. Justificación

### 3.1 Por qué `save()` da UPSERT sin escribir SQL

`SimpleJpaRepository.save()` inspecciona el `@Id`:

- `null` → `em.persist(entity)` (INSERT).
- no-null → `em.merge(entity)` (SELECT-by-PK + UPDATE/INSERT).

Como nuestro `@Id` es el `code` natural de Datom y **siempre viene
relleno** (Datom no envía clientes sin `code`), siempre se delega en
`merge`. UPSERT idiomático, portable H2 ↔ MSSQL, sin SQL nativo.

### 3.2 Por qué el invariante single-caller basta como protección

El bridge tiene **un único caller**: Datom. Datom gestiona su propia
concurrencia en su UI / cola de eventos. El bridge no recibe dos
requests simultáneos del mismo `code` desde dos canales.

La única carrera posible: dos `POST /api/v1/customers` con el mismo
`code` entrando en dos threads del bridge al mismo tiempo.
Mitigación: la transacción `@Transactional` + el UPSERT atómico del
driver MSSQL hacen que uno gane (INSERT o UPDATE) y el otro se aplique
como UPDATE redundante con el mismo resultado. Sin corrupción, "ganador
y perdedor" benigno.

Si el invariante se rompe (segundo writer), la protección adecuada es
`@Version`. Pero añadirlo **hoy**, sin segundo writer, es
over-engineering: añade columna `version`, `OptimisticLockException`
a traducir, ruta de retry — sin resolver un problema real.

### 3.3 Por qué no se usa `@Lock(PESSIMISTIC_*)`

`SELECT ... FOR UPDATE` serializa transacciones al nivel de fila. Útil
cuando hay contención real. Aquí no la hay (single-caller). Su coste
(locks mantenidos, riesgo de deadlocks, latencia por espera) no se
justifica.

### 3.4 Por qué el reload es defensivo pero obligatorio

`save()` retorna la entity que se pasó, no la fila DB. Defaults del
DDL (`DEFAULT GETDATE()` para `updated_at`) los aplica el INSERT en la
DB, no `merge` en memoria. El reload lee lo que **realmente** quedó.
Si la fila no existe tras un UPSERT, es bug del driver / transacción /
trigger, no del flujo — `orElseThrow(IllegalStateException)` lo surface
como crash visible.

## 4. Consecuencias

### 4.1 Positivas

- **Código mínimo**. `WingestCustomerJpaRepository` son 7 líneas: una
  `interface extends JpaRepository<CustomerEntity, Integer>`. Sin
  `@Query`, sin `@Modifying`, sin `EntityManager` inyectado.
- **Portable H2 (test) ↔ MSSQL (prod)**. UPSERT vía JPA estándar, no
  SQL dialect-specific.
- **Coste cero en el caso normal**. Sin columna `version`, sin locks
  sostenidos, sin retries. Transacción = INSERT/UPDATE simple.
- **Recarga audit-friendly**. El reload tras save captura defaults /
  triggers del DDL, lo que Datom espera.

### 4.2 Negativas (aceptadas)

1. **Si el invariante single-caller se rompe, no hay salvaguarda
   técnica**. Un segundo writer concurrente produce "last write wins"
   silencioso: el UPSERT final lleva los datos del último request, sin
   indicación de que se perdió un cambio previo. Se controla por
   arquitectura (revisión de ADR-001 si se añade un segundo caller),
   no por código.

2. **`save()` con `@Id` no-null hace SELECT + INSERT/UPDATE, no
   INSERT/UPDATE directo**. Diferencia: una SELECT extra por save.
   Negligible a la escala del bridge (RF-4: miles de clientes). Si
   llega un caso de batch masivo, se evalúa `INSERT ... ON DUPLICATE
   KEY UPDATE` nativo de MSSQL — fuera del scope actual.

3. **El reload añade una segunda query por save**. Coste: una SELECT
   extra por sync. Beneficio: DTO refleja lo que realmente está en
   Wingest. Trade-off aceptado.

## 5. Alternativas consideradas

### 5.1 `@Version` (optimistic locking)

Añadir `private long version` con `@Version`. Spring JPA lanza
`OptimisticLockingFailureException` si la fila se modifica entre load
y save.

**Rechazada**: añade columna, excepción a traducir, ruta de retry — sin
resolver problema real (single-caller). Si aparece segundo writer, se
introduce revisando este ADR.

### 5.2 `@Lock(PESSIMISTIC_WRITE)` en el `findById` del write path

`SELECT ... FOR UPDATE` antes del `save()`.

**Rechazada**: no hay contención que serializar. Lock mantenido durante
la transacción añade latencia sin beneficio.

### 5.3 UPSERT nativo (`INSERT ... ON DUPLICATE KEY UPDATE`)

Query SQL nativo de MSSQL para UPSERT en una sola sentencia.

**Rechazada**:

- Pierde portabilidad H2 ↔ MSSQL (los tests IT no podrían usar la
  misma query).
- Hibernate/JPA ya da UPSERT vía `save()` + `@Id` no-null, sin perder
  features (cascadas, converters, `@PrePersist`/`@PreUpdate` futuros).
- Coste de una SELECT extra del UPSERT JPA es negligible a la escala
  del bridge.

### 5.4 `existsById` + `save`

```java
if (jpaRepository.existsById(code)) {
    jpaRepository.save(entity);   // → UPDATE
} else {
    jpaRepository.save(entity);   // → INSERT
}
```

**Rechazada**: `existsById` + `save` es **doble query** (SELECT exists
+ SELECT del merge). El UPSERT simple de `save()` ya hace eso en una
sola llamada al `merge`.

## 6. Cross-references

- **ADR-001 §2.2** — bridge stateless, single-caller. El invariante
  que hace este ADR seguro.
- **ADR-007 §3.8** — reload-after-UPSERT. La consecuencia operativa:
  tras el UPSERT, el adapter recarga para proyectar al DTO lo que
  realmente quedó.
- **ADR-009 §2.2** — caps en mapper, checks en adapter. El UPSERT
  ocurre **después** de las validaciones round-trip y de los lookups
  cross-module. Forma del write path:
  `validateCif → validatePaymentDays → resolvePaymentMethod →
  resolvePostalCode → map → UPSERT → reload → DTO`.
- **AGENTS.md §1** — Spring Data JPA gestionado en el root pom, sin
  versiones hardcoded en módulos.
- **AGENTS.md §10** — clean architecture layering: repositorios en
  `infrastructure/erp/<vendor>/repository/`, adapters del port
  `<Vendor><Module>Gateway`.

---

*Fin de ADR-012. Estado: ACCEPTED.*