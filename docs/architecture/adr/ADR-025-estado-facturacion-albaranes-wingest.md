# ADR-025: Determinación del estado de facturación de albaranes de venta en Wingest (`albfacca`)

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-10-30 |
| **Alcance** | `sales/` — subdominio `sales.note` (RF-7): sincronización de albaranes de venta contra Wingest y persistencia de la cabecera en la tabla `albfacca`. |
| **Modifica** | La decisión **D4** y el riesgo **R1** de [`odd/tasks/sales-note-wingest-jpa-repositories.md`](../../../odd/tasks/sales-note-wingest-jpa-repositories.md) (la proyección del estado de facturación usaba `IDVENTA`/`TOTFAC`); el mapa de columnas de [`odd/tasks/sales-note-albfacca-entity.md`](../../../odd/tasks/sales-note-albfacca-entity.md) (nuevo grupo `SalesNoteEntityBilling`). **No modifica** ADR-001 a ADR-024, ni el contrato REST con Datom, ni el esquema de Wingest. |
| **Decisiones relacionadas** | [ADR-001](./ADR-001-patrón-comunicacion-persistencia-bridge-erp.md) §2.2 (bridge stateless, sin estado propio) — ver la nota de §1.5 sobre el alcance; [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-004](./ADR-004-coexistencia-multiples-adaptadores-erp-externo.md) y [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md) (adaptadores por módulo); [ADR-008](./ADR-008-erp-gateway-naming-convention.md) (naming de gateways); [ADR-012](./ADR-012-jpa-upsert-natural-pk.md) (UPSERT sobre clave natural); [ADR-013](./ADR-013-customer-sync-use-case-orchestration.md) y [ADR-014](./ADR-014-provider-sync-use-case-orchestration.md) (orquestación en el caso de uso, gateway como adaptador fino de persistencia); [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md) (ubicación de las proyecciones); [ADR-024](./ADR-024-english-only-codebase-language-convention.md) (idioma del código). |
| **Tracking** | [`odd/tasks/sales-note-wingest-jpa-repositories.md`](../../../odd/tasks/sales-note-wingest-jpa-repositories.md) y [`odd/tasks/sales-note-albfacca-entity.md`](../../../odd/tasks/sales-note-albfacca-entity.md) |

---

## 1. Contexto

### 1.1 Wingest es la fuente de verdad del ciclo de facturación

El bridge ERP no tiene estado propio: no sabe si un albarán está facturado, lo
**lee** del ERP que lo hospeda (ADR-001 §2.2, stateless bridge). En el caso del
albarán de venta, ese ERP es Wingest, y su tabla de cabecera es `albfacca`.

El ciclo de vida del albarán en Wingest es: el documento se da de alta (con su
número de albarán), puede modificarse mientras está pendiente, y en un momento
determinado Wingest le asigna una factura. Esa asignación es la que produce el
estado "facturado", y es la fuente de verdad que el bridge debe leer.

Esto es exactamente lo que exige el SPEC para RF-7:

> 1. WHEN Datom saves or updates a Sales Delivery Note, THE ERP SHALL first
>    validate its state in the External ERP
> 2. THE ERP SHALL return the Delivery Note state in the External ERP
>    (invoiced/not invoiced) and, if invoiced, its current total

El contrato de aplicación ya existe y es correcto
(`ErpSalesNoteGateway.findNoteStatus(...)` →
`ExternalSalesNoteStatus(exists, invoiced, total)`; §1.3 de este ADR explica por
qué estaba mal alimentado).

### 1.2 Qué dice el DDL real de `albfacca`

El DDL real de Wingest expone explícitamente las dos columnas del ciclo de
facturación:

```sql
EJEFAC numeric(2,0) DEFAULT 0 NOT NULL   -- ejercicio de la factura
NUMFAC numeric(7,0) DEFAULT 0 NOT NULL   -- número de la factura
```

Ambas columnas son **contadores de factura asignados por Wingest**, con default
`0` y `NOT NULL`: el `0` no es "sin dato", es el estado inicial de un albarán
nunca facturado. Cuando Wingest factura el albarán, escribe ahí el ejercicio y
el número de la factura emitida.

La pareja `EJEFAC` + `NUMFAC` es, por tanto, la materialización del estado
"facturado / pendiente de facturar" **en la propia cabecera del albarán**. No
hace falta ninguna consulta adicional a otra tabla: el estado está en la fila
que ya se está leyendo.

### 1.3 Por qué `IDVENTA` no representa el estado de facturación

`albfacca` incluye además `IDVENTA`, un **contador interno de alta** que Wingest
utiliza para su trazabilidad interna. No es el número de factura:

- **Se puebla al dar de alta el documento**, antes de que exista ninguna factura.
- **No lo escribe el proceso de facturación**: la facturación escribe
  `EJEFAC`/`NUMFAC`.
- **No se pone a cero al facturar**: un albarán ya facturado conserva su
  `IDVENTA` de alta.

Por tanto `IDVENTA > 0` sólo significa "este documento fue dado de alta con este
contador"; no significa "este documento tiene factura". Los dos conceptos son
independientes, y confundirlos produce exactamente el fallo descrito en §1.4.

> `IDVENTA` permanece mapeada en la entidad por fidelidad al esquema físico, pero
> es **desacoplada por completo** de la determinación del estado de facturación.

### 1.4 El error ya cometido, y por qué importa

La feature anterior
([`sales-note-wingest-jpa-repositories.md`](../../../odd/tasks/sales-note-wingest-jpa-repositories.md),
D4) dedujo que `NUMFAC` **no existía** en `albfacca` —el DDL real no estaba en
el repositorio— y que el estado de facturación sólo se podía leer a través de
`IDVENTA`/`TOTFAC`. La proyección quedó así:

```java
// ANTES — señal de facturación taken de un contador interno de alta.
select new SalesNoteBillingStatus(e.audit.idventa, e.totals.totfac)
```

Con el DDL real a la vista, esa decisión es incorrecta en su premisa y en su
resultado: un albarán recién dado de alta (`IDVENTA = 987`, `NUMFAC = 0`)
aparecía como **facturado** en el bridge, y Datom recibía un error
"already invoiced" para un documento que nadie había facturado. El síntoma es
el inverso del peligroso, pero el defecto es el mismo: un documento pendiente
tratarlo como facturado bloquea sincronizaciones legítimas.

La corrección es también una corrección de la **fuente**: `NUMFAC` es la columna
que el propio ERP usa para decidir si el albarán puede modificarse. Derivar de
ella el estado que el bridge devuelve es la única lectura que no duplica ni
adivina una regla de negocio.

### 1.5 Nota de alcance

Este ADR decide **cómo se determina el estado de facturación dentro de Wingest**.
No decide qué ERP concreto atiende una instalación dada — eso es la coexistencia de
adaptadores por módulo de [ADR-004](./ADR-004-coexistencia-multiples-adaptadores-erp-externo.md)
y el selector único `erp.adapter` de
[ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md). Si un módulo `sales/`
se cablea contra otro ERP, ese ERP expondrá su propio equivalente del estado de
facturación, y el puerto de aplicación
(`ExternalSalesNoteStatus.exists/invoiced/total`) no cambia.

---

## 2. Decisión

### 2.1 La regla de facturación

> **Un albarán de venta está facturado si y solo si `NUMFAC > 0`.**
> Si `NUMFAC == 0`, el albarán está pendiente de facturar.

La regla es simétrica, total y sin casos ambiguos:

| `NUMFAC` | `EJEFAC` | Estado del albarán | `invoiced()` |
|---|---|---|---|
| `0` | `0` | Pendiente de facturar | `false` |
| `> 0` | `> 0` | Facturado (Wingest ya asignó número de factura) | `true` |

`EJEFAC` **no** participa en la decisión: es el contexto de la factura (el
ejercicio en que se emitió), no el estado. Se proyecta para que el consumidor
pueda identificar la factura concreta, pero `invoiced()` depende **sólo** de
`NUMFAC`.

### 2.2 Mapeo obligatorio de `EJEFAC` y `NUMFAC` en la entidad

La cabecera de `albfacca` mapea las dos columnas de facturación en un grupo
`@Embeddable` propio, `SalesNoteEntityBilling`, con los defaults del DDL
sembrados en el constructor (regla D9 de
[`sales-note-albfacca-entity.md`](../../../odd/tasks/sales-note-albfacca-entity.md)):

```java
@Embeddable
public class SalesNoteEntityBilling {

    public SalesNoteEntityBilling() {
        // DDL defaults: EJEFAC and NUMFAC default to 0 (not invoiced).
        this.ejefac = 0;
        this.numfac = 0;
    }

    @Column(name = "EJEFAC", nullable = false, precision = 2, scale = 0)
    private Integer ejefac;

    @Column(name = "NUMFAC", nullable = false, precision = 7, scale = 0)
    private Integer numfac;
}
```

`numeric(2,0)` y `numeric(7,0)` se mapean a `Integer`, por homogeneidad con el
resto de columnas `numeric` de código de Wingest del proyecto (D4 de la feature
de entidad).

El mapeo es **obligatorio**, no opcional: una entidad que no expusiese `NUMFAC`
no podría sostener la regla de §2.1, y el bridge quedaría dependiendo de una
consulta auxiliar o, peor, recurriendo a una heurística.

### 2.3 La proyección transporta el dato, no una interpretación

`SalesNoteBillingStatus` —el record de proyección de
`infrastructure/erp/wingest/repository/`— proyecta `numfac` y `ejefac` **en
bruto** y deriva el estado en un único sitio:

```java
public record SalesNoteBillingStatus(Integer invoiceNumber, Integer invoiceYear, BigDecimal total) {

    public boolean invoiced() {
        return invoiceNumber != null && invoiceNumber > 0;
    }
}
```

La proyección **no** transporta un booleano "facturado" pre-calculado ni una
columna de identificación de factura: transporta el número de factura, que es
el dato. La interpretación vive en `invoiced()`, que es el único punto del
código donde la regla de §2.1 está escrita.

`TOTFAC` se sigue proyectando porque el SPEC exige devolver el total actual
cuando el albarán está facturado (RF-7, criterio 2).

### 2.4 La consulta de estado proyecta la columna real

La proyección del repositorio es una consulta JPQL —una excepción justificada a
D3 de la feature de repositorios, porque una proyección de columnas embebidas no
se puede expresar como consulta derivada— y su expresión es ahora:

```java
@Query("""
        select new com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.SalesNoteBillingStatus(
            e.billing.numfac, e.billing.ejefac, e.totals.totfac)
        from SalesNoteEntity e
        where e.id.can = :can and e.id.ejealb = :ejealb and e.id.numalb = :numalb
        """)
Optional<SalesNoteBillingStatus> findBillingStatusByIdCanAndIdEjealbAndIdNumalb(...);
```

### 2.5 Abort de las operaciones sobre un albarán facturado

En toda operación de sincronización o modificación, si el albarán tiene
`NUMFAC > 0`, la operación **debe abortar** y no alterar el documento.

La regla ya está implementada en la capa de aplicación
(`SyncSalesNoteUseCase.execute` → `SalesNoteAlreadyInvoicedException`), y este
ADR no cambia su forma: lo que cambia es **la fuente de la señal**. El aborto
se decide por `NUMFAC`, no por `IDVENTA`.

El motivo es de integridad, no de estilo: una factura ya emitida es un
documento contable en Wingest. Modificar el albarán que la respalda
desincroniza el documento facturado de su factura. Por eso el abort es
condicional a `NUMFAC > 0` y no a "el albarán tiene cualquier actividad
posterior".

### 2.6 Prohibición de usar `IDVENTA` (u otro contador interno) como señal

**Bajo ninguna circunstancia `IDVENTA` (ni ningún otro contador interno de
alta) puede usarse para determinar si un albarán está facturado.** Con
independencia de quién lo proponga y con independencia de que el resultado
"parezca" equivalente en los datos de prueba.

El motivo es la §1.3: `IDVENTA` y `NUMFAC` responden a preguntas distintas y
se pueblan en momentos distintos del ciclo de vida. Una señal de estado debe
tomarse de la columna que el propio ERP usa para ese estado.

---

## 3. Consecuencias

### 3.1 Positivas

- **El estado que el bridge devuelve es el estado real de Wingest.** No hay
  inferencia: se lee la columna que el ERP escribe al facturar.
- **Desacoplamiento total de los contadores internos.** `IDVENTA` queda como
  columna de auditoría, sin ninguna participación en el estado de facturación.
  El código de negocio no puede alcanzar un contador interno por accidente,
  porque el único camino al estado es `SalesNoteBillingStatus.invoiced()`.
- **La regla de negocio está escrita una sola vez.** Vive en
  `invoiced()`; la entidad, la consulta y los tests no la reinterpretan.
- **Se cierra el riesgo R1** de la feature de repositorios: el DDL real de las
  columnas de facturación está verificado y el mapa de columnas de la entidad
  (103 columnas, 12 ficheros) refleja el esquema real.
- **El contrato de aplicación no cambia.**
  `ExternalSalesNoteStatus(exists, invoiced, total)` y
  `ErpSalesNoteGateway.findNoteStatus(...)` siguen igual: lo que cambia es el
  dato que los alimenta.

### 3.2 Neutras / negativas

- **`SalesNoteBillingStatus` cambia de componentes.** Pasa de
  `(invoiceId, total)` a `(invoiceNumber, invoiceYear, total)`. No había
  consumidores fuera del test de repositorio, así que el radio de impacto real
  es nulo, pero es un cambio de firma en un tipo de infraestructura.
- **El mapeo de la entidad crece en dos columnas.** El esquema de `albfacca`
  queda mapeado con mayor fidelidad (103 columnas en 12 ficheros) y el slice JPA
  genera esas columnas en H2, lo que no prueba nada sobre el DDL real: la
  prueba del DDL real es la lectura del DDL, no el test.
- **La proyección sigue siendo JPQL**, con la excepción ya documentada a D3.
- **Los contadores internos siguen mapeados.** `IDVENTA` permanece en
  `SalesNoteEntityAudit` por fidelidad al esquema. La §2.6 lo prohíbe como
  señal, pero su presencia en la entidad es un recordatorio de que el esquema
  físico se mapea completo, no una invitación a usarlo.

### 3.3 Deuda y seguimiento

- **Pendiente**: el adaptador `WingestSalesNoteGateway` debe alimentar
  `findNoteStatus(...)` con la proyección de §2.4 y traducirla a
  `ExternalSalesNoteStatus`. La regla de abort de §2.5 ya está en la capa de
  aplicación; falta el backing de infraestructura.
- **Pendiente**: verificar contra el DDL real la clave primaria de `albfacca`
  (riesgo R1 de la feature de entidad) y las columnas de `albfacli` (riesgo R2
  de la feature de repositorios). Esta decisión no depende de esas verificaciones.

---

## 4. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| **Derivar el estado de `IDVENTA > 0`** (la decisión D4 anterior) | `IDVENTA` es un contador interno de alta, no un número de factura: se puebla antes de que exista factura y no se pone a cero al facturar. Produce falsos positivos (documento pendiente tratado como facturado) y ataría el bridge a un detalle de implementación interna del ERP. |
| **Consultar la tabla de facturas para saber si el albarán está facturado** | Añade una segunda consulta por cada verificación de estado, en el camino caliente de la sincronización, para obtener un dato que ya está en la cabecera (`albfacca.NUMFAC`). |
| **Derivar el estado de `TOTFAC > 0`** | `TOTFAC` es el importe total facturable del albarán, no un indicador de estado: un albarán pendiente ya tiene total. Además `TOTFAC` es `numeric(19,6)` con decimales, y usarlo como bandera sería una lectura ambigua. |
| **Mapear una columna `FACTURAT` (booleano)** | No existe en el DDL real de `albfacca`. Inventar el mapeo rompería el slice JPA (el esquema lo genera Hibernate desde las entidades) y el contrato con el ERP real. |
| **Exponer `invoiced()` como un booleano pre-calculado en la proyección** | Oculta la regla de negocio en el SQL y la duplica en cada punto donde se proyecte. La regla debe estar escrita una vez, en el dominio de la proyección. |
| **Permitir la sincronización de un albarán facturado** si el total no cambia | El SPEC (§RF-7, nota de "campos modificables de un albarán facturado") deja esa definición **sin resolver**. No se puede decidir por el bridge; hasta que se resuelva, el abort es la conducta segura. |

---

## 5. Trazabilidad

| Comportamiento | Test |
|---|---|
| `NUMFAC == 0` → el albarán no está facturado | `WingestSalesNoteJpaRepositoryTest` (`aNoteWithoutAnInvoiceNumberIsNotInvoiced`) |
| `NUMFAC > 0` → el albarán está facturado, con su número y ejercicio de factura y su total | `WingestSalesNoteJpaRepositoryTest` (`aNoteWithAnInvoiceNumberIsInvoiced`) |
| `IDVENTA > 0` **no** implica facturado (desacoplamiento del contador interno) | `WingestSalesNoteJpaRepositoryTest` (`aLinkedSaleIdAloneDoesNotMakeTheNoteInvoiced`) |
| Un albarán inexistente no tiene estado de facturación | `WingestSalesNoteJpaRepositoryTest` (`anUnknownNoteHasNoBillingStatus`) |
| `EJEFAC`/`NUMFAC` se siembran con el default `0` del DDL | `SalesNoteEntityBillingMappingTest` (`a_note_starts_without_an_invoice`) |
| `EJEFAC`/`NUMFAC` se persisten y se releen | `SalesNoteEntityBillingMappingTest` (`the_billing_columns_round_trip`) |
| La sincronización aborta si el albarán ya está facturado | `SyncSalesNoteUseCaseTest` (`AlreadyInvoiced`) |

---

## 6. Verificación

- [x] `./mvnw -pl sales -am compile` — exit 0.
- [x] `./mvnw -pl sales test` — 328 tests, 0 fallos, 0 errores, 0 omitidos
      (325 antes de la corrección).
- [x] RED observado antes de la implementación: `./mvnw -pl sales -am test-compile`
      falla con `cannot find symbol` para `getBilling()`, `invoiceNumber()` e
      `invoiceYear()`.
- [x] `WingestSalesNoteJpaRepositoryTest` — 7 tests: los tres estados del
      contrato de `ExternalSalesNoteStatus` (inexistente / existente no facturado
      con `NUMFAC = 0` / existente facturado con `NUMFAC = 987` y `EJEFAC = 2026`),
      más la prueba explícita de que `IDVENTA = 987` con `NUMFAC = 0` **no**
      factura el albarán.
- [x] `SalesNoteEntityBillingMappingTest` — 2 tests: defaults `0` en el
      constructor y round-trip de `EJEFAC`/`NUMFAC`.
- [x] Revisión nativa (RDD): el envelope `gentle-ai.review-integration.consent/v3`
      del candidato que incluye este ADR devolvió riesgo `medium` (12 ficheros)
      y el owner **declinó** la revisión. La invocación de decline del
      proveedor se ejecutó una sola vez y se validó (`action: declined`,
      `consent: declined_this_candidate`); el STATUS posterior confirma
      `candidates: []` — sin registro de revisión, sin autoridad consumida y con
      las revisiones futuras activas. Este ADR queda cubierto por la relectura
      estructural, la evidencia de compilación y los tests de slice.
