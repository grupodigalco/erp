# ADR-070: Estructura de paquetes por subdominio en los módulos multi-agregado

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-17 |
| **Alcance** | `sales/`, `purchase/`, `customer/`, `provider/`, `catalog/`: la convención de paquetes internos de un módulo de negocio. Se fija el **árbol plano** (`com.digalco.erp.<módulo>.<capa>`) para un módulo de una sola capacidad (`customer`, `provider`, `catalog`, y `purchase` mientras tanto) y la **partición por subdominio** (`com.digalco.erp.<módulo>.<subdominio>.<capa>`) en cuanto un módulo incorpore un segundo concepto de negocio con capa `application/` propia (`sales.note` + `sales.invoice`). Se fija además el **disparador obligatorio de `purchase`**: en el mismo cambio en que entre RF-2 (`purchase.invoice`), `purchase.*` migra atómicamente a `purchase.note.*`, actualizando `app/ErpBridgeApplication.java` y convirtiendo `purchase/architecture/ApplicationLayerDependencyTest` al patrón *subdomain-aware* de `sales`, sin estados híbridos. **El contrato HTTP con Datom no cambia**: ni ruta, ni status, ni cuerpo de error, ni mensajes. |
| **Modifica** | No modifica ADR-001 a ADR-069. **Enmienda ADR-002 §4.2** (el árbol interno por módulo admite la partición por subdominio) y **ADR-002 §6** (la convención de paquetes admite el nivel de subdominio). **ADR-002 no se reescribe**: queda como registro histórico de la convención original. |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) (§5 arquitectura limpia, §6 convenciones de código); [ADR-004](./ADR-004-coexistencia-multiples-adaptadores-erp-externo.md) §2.2 (estructura de paquetes por módulo); [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) (capacidades con contrato propio); [ADR-008](./ADR-008-erp-gateway-naming-convention.md) (nomenclatura de puertos `Erp<Capability>Gateway`); [ADR-018](./ADR-018-selector-unico-de-adaptador-erp.md) (selector único `erp.adapter`); [ADR-025](./ADR-025-estado-facturacion-albaranes-wingest.md) (`sales.note` como subdominio nombrado); [ADR-045](./ADR-045-auditoria-consistencia-albaran-compra-wingest.md) y [ADR-046](./ADR-046-auditoria-por-lotes-albaran-compra-wingest.md) (motor de auditoría compartido); [ADR-063](./ADR-063-paridad-estructural-y-de-reglas-de-negocio-albaran-compra-ventas.md) (paridad compra–venta); [ADR-064](./ADR-064-controladores-agnosticos-al-adaptador-erp.md) (controladores agnósticos al adaptador) |
| **Enmiendas** | [ADR-002](./ADR-002-stack-tecnológico.md) §4.2 y §6. Ninguna de las dos se reescribe: quedan como registro histórico. Detalle en §3. |
| **Tracking** | Precedente de creación: [`odd/tasks/sales-restructure-note-invoice.md`](../../../odd/tasks/sales-restructure-note-invoice.md) (cerrado). La migración de `purchase` a `purchase.note.*` se ejecutó en [`odd/tasks/purchase-note-subdomain-phase1.md`](../../../odd/tasks/purchase-note-subdomain-phase1.md) — **ver §8 (adenda)**. |

---

## 1. Contexto

### 1.1 Los dos árboles que conviven hoy

El repositorio tiene hoy **dos** formas de organizar los paquetes internos de un módulo de
negocio, y ninguna de las dos está escrita en un ADR:

| Módulo | Conceptos de negocio | Forma | Paquete raíz de la capa `application` |
|---|---|---|---|
| `customer` | cliente | plana | `com.digalco.erp.customer.application` |
| `provider` | proveedor | plana | `com.digalco.erp.provider.application` |
| `catalog` | producto | plana | `com.digalco.erp.catalog.application` |
| `purchase` | albarán de compra | plana | `com.digalco.erp.purchase.application` |
| `sales` | albarán de venta **+** factura de venta | **por subdominio** | `com.digalco.erp.sales.note.application` + `com.digalco.erp.sales.invoice.application` |

La asimetría no es un descuido de estilo: es el rastro de **un commit** (§1.2) y **una
laguna de gobernanza** (§1.3).

### 1.2 Por qué `sales` se partió

`sales/` no se partió por una regla aplicada al repositorio, sino porque el módulo cubre
**dos conceptos de negocio distintos** que comparten ERP, tablas y consumidor:

- **albarán de venta** (`note`) — la nota de entrega que Datom consulta y sincroniza;
- **factura de venta** (`invoice`) — la factura, con su propio ciclo de vida (emisión, cobro,
  rectificación), que no es "un caso más" del albarán.

El commit `1858cf71` (*"feat(sales): restructure into note and invoice subdomains with
architecture guards"*, 2026-10-27) lo hizo **cuando `sales/` estaba vacío**: era un esqueleto
de 2 ficheros. El argumento, textual del documento de tarea que lo dirigió:

> "Un árbol plano obliga a que las dos capacidades convivan en los mismos paquetes
> `domain/entities/`, `application/usecase/` e `infrastructure/erp/wingest/`, con lo que el
> nombre de cada clase tiene que llevar el sufijo del subdominio a propósito
> (`SalesNoteEntity` vs `SalesInvoiceEntity`) y no queda ninguna frontera que impida que el
> caso de uso de facturas importe el mapper de albaranes."

Ese diagnóstico es correcto y generalizable. Lo que **no** se hizo fue convertirlo en una
regla del repositorio.

Hoy `sales/invoice/` es todavía un **andamiaje**: un único fichero,
`ErpSalesInvoiceGateway.java`, una interfaz **vacía**, más las hojas vacías con `.gitkeep`.
El subdominio `note` se implementó después (137 ficheros de producción).

### 1.3 La convención nunca fue ratificada

[ADR-002](./ADR-002-stack-tecnológico.md) §6 fija, en su primera viñeta:

> "**Packages**: `com.empresa.erp.<módulo>.<capa>`"

Eso es, literalmente, el árbol **plano**. Y ADR-002 §4.2 dibuja el mismo árbol sin nivel de
subdominio. Por tanto `com.digalco.erp.sales.note.domain` **contradice** la convención
declarada en ADR-002 — y no existe ningún ADR que registre esa desviación: vive sólo en el
documento de tarea de ODD.

AGENTS.md §7 lo dice sin rodeos:

> "**Rule:** if an architectural decision is not in an ADR and is relevant, propose a new ADR.
> Don't decide on the fly."

Una convención de estructura de paquetes que decide dónde vive cada clase, que un módulo la
siga y otro no, y que no está en un ADR, es exactamente el caso que esa regla cubre. Esta
ADR es esa propuesta.

### 1.4 Lo que esta ADR **no** decide

Conviene aislar el alcance, porque hay dos ADRs que se citan a menudo y que **no** gobiernan
esta materia:

- **ADR-005** trata de los *cross-ERP lookup adapters* de `shared/` (el lookup de códigos
  postales). Su única afirmación estructural es que su sub-árbol refleja "one-to-one" el
  layout de ADR-004 §2.2. No dice nada sobre cómo se particiona un módulo de negocio con
  varios agregados.
- **ADR-063** trata de la **paridad de modelo de dominio** entre el albarán de compra y el
  de venta (identidad `exercise`+`number`, serie `SERFAC`, canal `CAN` sólo en el adaptador,
  modelo fiscal). No menciona paquetes: su objeto es el contenido del dominio, no su
  ubicación.

Esta ADR no modifica ni el modelo de dominio ni los contratos de puerto de ADR-063.

### 1.5 El punto técnico que hace el cambio barato: el scanner es agnóstico al nivel

`LayerDependencyScanner` (`test-support/`) detecta la capa de un fichero por **segmento de
ruta**, no por ruta completa:

```java
private static boolean isInLayer(Path root, Path file, String layerSegment) {
    for (Path segment : root.relativize(file)) {
        if (layerSegment.equals(segment.toString())) {
            return true;
        }
    }
    return false;
}
```

Y el patrón de referencia a infraestructura acepta cualquier profundidad:

```java
Pattern.compile("(?<![\\w.])com\\.digalco\\.erp\\.(?:[A-Za-z0-9_]+\\.)+infrastructure\\b")
```

Consecuencia: **una migración a `purchase.note.*` no requiere ningún cambio en el scanner**.
Los guardas genéricos (`domainFrameworkReferences`, `applicationFrameworkReferences`,
`applicationReferencesToInfrastructure`, `controllerVendorConditioning`) siguen protegiendo
el árbol migrado sin tocar una línea.

Lo que **no** es agnóstico son los guardas **específicos de módulo**, que hoy llevan rutas
absolutas hardcodeadas. Ahí está el trabajo real (§2.4).

---

## 2. Decisión

### 2.1 Árbol plano — la forma por defecto

Un módulo con **una sola capacidad** de negocio mantiene el árbol plano:

```
com.digalco.erp.<módulo>
├── domain/
├── application/
└── infrastructure/
```

Es el caso de `customer`, `provider`, `catalog` y —**mientras tanto**— de `purchase`.

### 2.2 Partición por subdominio — la forma multi-concepto

En cuanto un módulo incorpore un **segundo concepto de negocio con capa `application/` propia**,
el módulo se parte por subdominio:

```
com.digalco.erp.<módulo>
├── <subdominio-1>/
│   ├── domain/
│   ├── application/
│   └── infrastructure/
└── <subdominio-2>/
    ├── domain/
    ├── application/
    └── infrastructure/
```

Cuatro reglas fijan la forma:

| Regla | Contenido |
|---|---|
| **Qué es un subdominio** | Un directorio bajo `com/digalco/erp/<módulo>/` que **contiene una capa `application/`**. Es la única definición, y se usa igual en los tres sitios que la necesitan (puertos, aislamiento y árbol espejo). Un paquete sólo-infraestructura **no** es un subdominio. |
| **Cómo se nombra** | El concepto de negocio, en minúsculas y singular: `note`, `invoice`. |
| **Cómo se nombran los puertos** | `Erp<Módulo><Concepto>Gateway` (ADR-008): `ErpSalesNoteGateway`, `ErpSalesInvoiceGateway`, `ErpPurchaseNoteGateway`, `ErpPurchaseInvoiceGateway`. El subdominio baja un nivel, la capability del puerto conserva su nombre canónico. |
| **Qué debe exponer cada subdominio** | El **árbol hexagonal completo** (`domain/`, `application/`, `infrastructure/`) con sus hojas, y **al menos un** puerto `Erp*Gateway` en `application/ports/`. El árbol de hojas es **propio de cada módulo**: el de `sales` tiene `domain/entities/` + `domain/valueobjects/`, el de `purchase` tiene `domain/model/` + `domain/model/vo/` y además `infrastructure/http/dto/`. Esta ADR **no** renombra las hojas de `purchase`; eso sería otra decisión. |

### 2.3 El disparador

El cambio de forma no es discrecional ni depende del tamaño del módulo. Se dispara **una
sola vez**, por este hecho objetivo:

> **Un módulo adopta la partición por subdominio en el mismo cambio en que incorpora un
> segundo concepto de negocio con capa `application/` propia.**

No hay umbral de ficheros, ni de clases, ni de "tamaño aparente". La condición es que
exista un segundo concepto con su propia capa de aplicación — porque es exactamente lo que
§1.2 demuestra que produce el problema: clases de dos capacidades conviviendo en los mismos
paquetes, con el nombre del concepto colado en el nombre de la clase para poder
distinguirlas, y **sin ninguna frontera que impida el import cruzado**.

### 2.4 El disparador obligatorio de `purchase`

`purchase` **tiene** un segundo concepto previsto: **RF-2 — Search Purchase Invoices**
(`docs/requirements/SPEC.md`), que aterrizará como `purchase.invoice`. Por §2.3, `purchase`
migrará a la forma por subdominio.

Para que la migración **no** se abra en tres piezas, esta ADR la fija como **atómica** y
**acotada**:

**En el mismo cambio en que entre RF-2 (`purchase.invoice`):**

1. `purchase.*` migra a `purchase.note.*` — el árbol entero, de producción y de test.
2. Se actualizan los **literales de paquete** de `app/src/main/java/com/digalco/erp/app/ErpBridgeApplication.java`:
   `@EnableJpaRepositories(basePackages = …)` y `@EntityScan(basePackages = …)` pasan a
   `com.digalco.erp.purchase.note.infrastructure.erp.wingest.repository` y
   `com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity`.
   ⚠️ **Son strings**: un descuido **compila** y rompe el arranque en runtime, con los
   repositorios y las entidades de compra desaparecidos en silencio. Es el fallo más
   peligroso de la migración y por eso se nombra explícitamente.
3. `purchase/architecture/ApplicationLayerDependencyTest` se convierte al patrón
   *subdomain-aware* de `sales/src/test/java/com/digalco/erp/sales/architecture/ApplicationLayerDependencyTest.java`,
   que afirma: las raíces del módulo existen; la capa `application` no referencia
   `infrastructure`; los subdominios **obligatorios** exponen el árbol espejo completo; cada
   subdominio expone al menos un puerto `Erp*Gateway` cuyo paquete y nombre coincidan con su
   ubicación; los subdominios **no se referencian entre sí**; y los paquetes planos de nivel
   de módulo **no existen** — en el árbol de `main` **y** en el de `test`.
4. **No hay estados híbridos.** Un módulo no puede tener a la vez la capa plana a nivel de
   módulo y un subdominio (`purchase/{domain,application,infrastructure}` junto a
   `purchase/invoice/…`). El híbrido es exactamente el estado que el guard de `sales`
   (`module_level_flat_layer_packages_are_absent`) prohíbe, y es el peor de los dos mundos:
   ni la simplicidad del árbol plano ni la frontera entre conceptos.

**Por qué atómico y no en dos pasos.** El estado intermedio (plano + `purchase/invoice/`) es
precisamente el híbrido del punto 4. Y los literales de §2.4.2 obligan a que el árbol JPA
de compra se mueva entero: no se puede tener `purchase.note.infrastructure.erp.wingest.entity`
en el `@EntityScan` y `purchase.domain.model` en el `domain/`.

**Por qué ahora y no antes.** Migrar `purchase` **antes** de que exista `purchase.invoice`
sería un refactor de 161 ficheros (103 de producción + 58 de test), 556 imports del propio
módulo, 36 referencias en `app/src/test`, 12 ADRs y 4 documentos de `docs/design/` — con
**cero ganancia funcional**: `LayerDependencyScanner` no lo exige (§1.5), ningún ADR lo
exige, y `purchase` tiene hoy un solo concepto vivo. El coste en ficheros es el mismo
después; sólo cambia en que después llega acompañado de la funcionalidad que lo justifica.

### 2.5 Lo que NO cambia

- **El contrato HTTP con Datom**: ni rutas, ni status, ni cuerpos de error, ni mensajes.
  El nombre del paquete no viaja en el JSON.
- **La Clean Architecture por capas**: `domain/` sigue sin conocer a nadie, `application/`
  sigue sin conocer `infrastructure/`, `infrastructure/` sigue implementando los puertos.
  La partición por subdominio es **ortogonal** a la separación por capas: el subdominio
  agrupa las tres, no las sustituye.
- **El selector único `erp.adapter`** (ADR-018) y el **cableado agnóstico al adaptador**
  (ADR-064): la vendorización sigue viviendo en los adaptadores secundarios.
- **La Pureza del dominio** (ADR-002 §5.4): sin framework en `domain/`, ni antes ni después.
- **El nombre de las clases**: los VOs y entidades ya se llaman `PurchaseNote*` / `SalesNote*`.
  Con la partición, el prefijo deja de ser la **única** señal del concepto — el subdominio
  pasa a serlo también. Los nombres **no se renuevan** por el hecho de mover el paquete.
- **Los ADRs ya escritos**: `sales/note/…` y `purchase/…` quedan como registro histórico de
  lo que se movió y cuándo. Sólo los ADRs **nuevos** usan la ruta vigente.

---

## 3. Enmiendas

### 3.1 ADR-002 §6 (Convenciones de Código)

**Texto original** (se conserva como registro histórico):

> "**Packages**: `com.empresa.erp.<módulo>.<capa>` (minúsculas, singular en
> `domain/entities/Cliente.java`, plural en colecciones si aplica)."

**Enmienda**: la convención de paquetes admite **dos** formas, elegidas por la forma del
módulo (§2.1, §2.2):

| Forma | Regla | Paquete |
|---|---|---|
| Plana | Módulo de una sola capacidad | `com.digalco.erp.<módulo>.<capa>` |
| Por subdominio | Módulo con ≥ 2 conceptos de negocio con capa `application/` propia | `com.digalco.erp.<módulo>.<subdominio>.<capa>` |

La convención de **minúsculas**, singular en `domain/entities/` y plural en las colecciones
**no cambia**, y sigue aplicando a las hojas de cada capa dentro de su subdominio.

### 3.2 ADR-002 §4.2 (Estructura interna por módulo)

**Texto original** (se conserva como registro histórico): el árbol por módulo dibujado en
§4.2, con `domain/`, `application/` e `infrastructure/` **directly** bajo
`com.empresa.erp.<módulo>/`.

**Enmienda**: ese árbol es la forma **plana** (§2.1). La forma por subdominio (§2.2) antepone
un nivel de concepto de negocio, y cada subdominio repite el árbol completo de §4.2.

### 3.3 Lo que no se enmenda

Ninguna otra ADR se modifica. En particular:

- **ADR-005** y **ADR-063** quedan intactos: no trataban de la estructura de paquetes de un
  módulo de negocio (§1.4).
- **ADR-004 §2.2** queda intacto: su layout de sub-paquetes por ERP (`external/<erp>/…`)
  sigue vigente dentro de `infrastructure/`; la partición por subdominio es un nivel **por
  encima** de `infrastructure/`, no un sustituto de aquélla.

---

## 4. Consecuencias

### Positivas

- **Una convención, no dos.** Todo módulo del repositorio queda cubierto por una de las dos
  formas de §2, y la elección entre ellas es una **función del número de conceptos de
  negocio**, no de una preferencia del autor de cada módulo.
- **La convención queda ratificada.** ADR-002 §6 deja de contradecir el código real, y la
  desviación de `sales` deja de ser una excepción no documentada.
- **El nombre del concepto deja de estar dentro del nombre de la clase.** Con la
  partición, `SalesNoteEntity` y `SalesInvoiceEntity` conviven en paquetes distintos sin
  que el prefijo tenga que hacer el trabajo de desambiguar.
- **Una frontera que el build puede defender.** El guard *subdomain-aware* de `sales` afirma
  que ningún subdominio referencia el paquete de otro — algo que el `LayerDependencyScanner`
  genérico **no** cubre (sólo vigila `application → infrastructure`). Con la convención
  ratificada, esa frontera deja de ser un artefacto local de `sales`.
- **El disparador de `purchase` queda escrito antes de necesitarlo.** Cuando llegue RF-2,
  la migración tiene un checklist (§2.4) y no se improvisa.

### Negativas

- **Coste de la migración de `purchase`.** 161 ficheros movidos, 556 imports, 36 referencias
  en `app/src/test`, literales de paquete en `ErpBridgeApplication`, 12 ADRs y 4 documentos
  de `docs/design/` que citan la ruta vigente. Es un cambio grande, sin ganancia funcional
  inmediata, y por eso §2.4 lo ata a RF-2 en lugar de hacerlo ya.
- **Un guard más complejo por módulo multi-concepto.** El guard *subdomain-aware* de `sales`
  son 285 líneas, frente a las 102 del guard plano de `purchase`. Es el precio de afirmar la
  estructura y la frontera entre subdominios, y no es opcional: un guard que sólo escanea
  `purchase/application/ports` **pasa en verde por vacío** en cuanto el directorio se mueve,
  y deja de proteger la convención de nombres de puerto (ADR-008) sin dar ningún error.
- **Dos rutas de lectura para un módulo.** Un puerto de `sales.note` se llama
  `ErpSalesNoteGateway` y vive en `sales.note.application.ports`; uno de `purchase` se
  llamará `ErpPurchaseNoteGateway` y vivirá en `purchase.note.application.ports`. La
  redundancia es deliberada: el nombre del puerto es estable aunque el subdominio se mueva.
- **Los ADRs nuevos citan rutas con un nivel más.** Quien lea un ADR viejo (`purchase/…`)
  y uno nuevo (`purchase/note/…`) necesita saber que es la misma cosa. §2.5 lo resuelve
  („quedan como registro histórico"), pero es una lectura extra.

---

## 5. Alternativas descartadas

- **Particionar ahora todos los módulos por subdominio, incluido `purchase` sin segundo
  concepto.** Descartada: crea un subdominio `purchase.note` con un solo concepto y un
  `purchase.invoice` vacío — el mismo esqueleto que hoy vive en `sales/invoice/`, pero
  repetido en cuatro módulos. La convención perdería su criterio (§2.3) y el coste sería
  161 ficheros por módulo sin ninguna frontera que lo justifique.
- **Deshacer la partición de `sales` y volver al árbol plano.** Descartada: `sales` **sí**
  tiene dos conceptos, y el argumento de §1.2 (frontera real entre la factura y el albarán)
  sigue vigente. El problema nunca fue la partición, fue que la partición no estaba ratificada.
- **Mantener el árbol plano a nivel de módulo y colgar los subdominios al lado**
  (`purchase/{domain,application,infrastructure}` + `purchase/invoice/…`). Descartada: es el
  **estado híbrido** que §2.4.4 prohíbe. Mezcla dos convenciones en el mismo módulo y deja
  la capa `application` partida en dos niveles sin regla que explique cuál es cuál.
- **Colocar el subdominio bajo la capa** (`purchase/application/note/…`). Descartada: rompe
  la lectura por capas que `LayerDependencyScanner` y los guardas de `sales` asumen
  (el subdominio contiene las tres capas, no vive dentro de una).
- **No fijar el disparador de `purchase` y esperar a RF-2 para decidir.** Descartada: sin
  este ADR, la decisión se tomaría dentro del cambio de RF-2, bajo presión de entrega, y
  con la tentación de partirla en dos pasos. Fijarla ahora es exactamente el trabajo de un
  ADR: decidir la regla **antes** de que la regla sea urgente.
- **Hacer que `LayerDependencyScanner` hardcodee la forma por subdominio.** Descartada: el
  scanner es **agnóstico por diseño** (§1.5) y cubre los dos árboles con el mismo código. La
  especificidad de cada módulo vive en su guard propio, que es donde puede evolucionar sin
  afectar a los otros cinco módulos.

---

## 6. Verificación

Esta ADR **no mueve código Java**: fija una convención y un disparador futuro. La
verificación es **estructural** y **documental**:

- `grep -rnE "com\.digalco\.erp\.sales\.(domain|application|infrastructure)" --include="*.java" .`
  → **vacío**: no queda ningún fichero de `sales` en la forma plana (§2.2).
- `ls sales/src/main/java/com/digalco/erp/sales/` → `note` `invoice`, y **nada más**: no
  existe `sales/domain/`, `sales/application/` ni `sales/infrastructure/` a nivel de módulo
  (§2.4.4).
- `grep -rn "com\.digalco\.erp\.purchase\.note" --include="*.java" .` → **vacío** en el
  estado actual: `purchase` sigue en la forma plana, y la migración se dispara con RF-2
  (§2.4).
- `xmllint --noout docs/design/sales/audit-sales-notes-usecase-ports.svg` → 0 (sin salida):
  el diagrama de `sales.note` sigue siendo XML bien formado tras el reajuste de las pestañas
  de paquete.
- `grep -n "ADR-070" AGENTS.md` → la fila de §7 de AGENTS.md referencia esta ADR.
- La convención de nombres de puerto se sostiene: `grep -rn "interface Erp" --include="*.java" sales/`
  → `ErpSalesNoteGateway`, `ErpSalesNoteAuditGateway` y `ErpSalesInvoiceGateway`, los tres
  `Erp*Gateway` (ADR-008).

El build no se toca —esta ADR no mueve código Java—, pero los dos módulos afectados por la
convención se ejecutan para confirmar que el estado es verde:

```
./mvnw -pl sales,purchase test   → BUILD SUCCESS
                                   sales:    Tests run: 821, Failures: 0, Errors: 0, Skipped: 0
                                   purchase: Tests run: 397, Failures: 0, Errors: 0, Skipped: 0
```

---

## 7. Seguimiento

1. **Pendiente del owner**: la validación visual del diagrama
   `docs/design/sales/audit-sales-notes-usecase-ports.svg` tras el acortamiento de los
   títulos de las tres pestañas largas y el reajuste de su ancho (AGENTS.md §10 — los
   diagramas de `docs/design/` los valida el owner; el agente no los renderiza ni los
   comprueba geométricamente).
2. **Cuando entre RF-2**: la migración de `purchase` a `purchase.note.*` sigue el checklist
   de    §2.4 — árbol de `main` y de `test`, literales de `ErpBridgeApplication`, guard
   *subdomain-aware*, sin estado híbrido — en un único cambio, con su propio documento de
   tarea de ODD.
3. **Vigilar la paridad compra–venta**: `purchase` usa `domain/model/` + `domain/model/vo/`
   y `sales` usa `domain/entities/` + `domain/valueobjects/`. Esta ADR **no** lo resuelve
   (§2.2, tabla de reglas). Si algún día se decide unificar los nombres de las hojas de
   `domain/`, es **otra** decisión, con su propio ADR.
4. **No se renuevan los ADRs históricos**: `sales/note/…` y `purchase/…` siguen siendo
   válidos como registro de lo que se movió y cuándo (§2.5).

---

## 8. Adenda (2026-11-17): la partición de `purchase` ya está ejecutada

> Esta adenda **no reescribe** §1 a §7: quedan como registro histórico de la decisión y de
> su razonamiento. Sólo **añade** el estado factual posterior a la ejecución.

### 8.1 Qué se ejecutó

El checklist de **§2.4** se ejecutó **completo**, en un único cambio
(`8679ad68`, rama `refactor/purchase-note-subdomain`):

| Punto de §2.4 | Estado | Evidencia |
|---|---|---|
| §2.4.1 — `purchase.*` → `purchase.note.*`, árbol de `main` **y** de `test` | **Hecho** | 103 ficheros de producción + 55 de test movidos con `git mv` (historial preservado); comparación byte a byte contra `HEAD` con sólo el renombrado de paquete: **0 divergencias** |
| §2.4.2 — literales de `@EnableJpaRepositories` y `@EntityScan` | **Hecho** | `app/.../ErpBridgeApplication.java` → `com.digalco.erp.purchase.note.infrastructure.erp.wingest.{repository,entity}` |
| §2.4.3 — guard *subdomain-aware* de `purchase` | **Hecho** | `purchase/architecture/ApplicationLayerDependencyTest` reescrito al patrón de `sales`: subdominios derivados del filesystem, `note` e `invoice` obligatorios, árbol espejo de hojas, aislamiento entre subdominios, ausencia de capas planas en la raíz del módulo y convención de nombres de puertos |
| §2.4.4 — sin estado híbrido | **Hecho** | `purchase/{domain,application,infrastructure}` ya no existen ni en `main` ni en `test`; el guard lo verifica en cada build |

Se añade además el **andamiaje** `purchase.invoice` (árbol de hojas vacío con `.gitkeep`,
sin lógica de negocio), que es el andamiaje que `sales.invoice` ya tenía.

### 8.2 Dos precisiones sobre la ejecución

1. **El disparador se adelanta a RF-2.** §2.3 y §2.4 ataban la partición al mismo cambio en
   que entra RF-2 (`purchase.invoice`, la búsqueda de facturas de compra). La ejecución se
  adelantó: la estructura (`purchase.note` + `purchase.invoice`) está lista y verificada, y
   RF-2 aterrizará **dentro** de `purchase.invoice` sin tocar el árbol. La regla de §2.3
   sigue vigente —no hay `purchase.invoice` con capa `application/` propia sin que la
   capacidad tenga un concepto de negocio que lo justifique—; lo que se adelantó es la
   **estructura**, no la capacidad.

2. **El árbol de hojas de `purchase.invoice` es el de `purchase`, no el de `sales`.**
   §2.2 fija que "el árbol de hojas es propio de cada módulo": `purchase` usa
   `domain/model/` + `domain/model/vo/` y además `infrastructure/http/dto/`, mientras que
   `sales` usa `domain/entities/` + `domain/valueobjects/`. El andamiaje de
   `purchase.invoice` replica las hojas **de `purchase`**, para que el módulo no acabe con
   dos convenciones de hojas dentro de sí. El guard *subdomain-aware* exige el mismo árbol
   espejo en los dos subdominios del módulo.

### 8.3 Consecuencia sobre §2.5 y sobre §6

- Las secciones §1 a §7 **no se reescriben** (§2.5): las rutas `purchase/…` que citan
  siguen siendo válidas como registro histórico de lo que se movió y cuándo.
- El **estado vigente** de las rutas se documenta en `AGENTS.md` (§2 y §7), en
  `docs/design/purchases/*.md` y en los diagramas de `docs/design/purchases/*.svg`, que
  citan ya `purchase.note.*`.
- La verificación estructural de §6 se ejecuta sobre el árbol migrado: `grep` de los
  paquetes planos → vacío; `./mvnw -pl purchase test` → 400 tests; `./mvnw -pl purchase
  verify` → 400 unitarios + 21 IT contra SQL Server real; `./mvnw test` (reactor) → verde.

### 8.4 Seguimiento tras la adenda

- **RF-2** (`purchase.invoice`, búsqueda de facturas de compra) se implementa **dentro** del
  subdominio ya creado: `purchase.invoice.domain.model`, `purchase.invoice.application.ports`
  (con `ErpPurchaseInvoiceGateway`, ADR-008) y `purchase.invoice.infrastructure`. El guard
  *subdomain-aware* de §2.4.3 valida la forma del subdominio en cuanto deje de ser un
  andamiaje: el nombre del puerto esperado se deriva del subdominio, así que `invoice`
  exigirá `ErpPurchaseInvoice*Gateway`.
- El **documento de tarea** de esta ejecución es
  [`odd/tasks/purchase-note-subdomain-phase1.md`](../../../odd/tasks/purchase-note-subdomain-phase1.md).

