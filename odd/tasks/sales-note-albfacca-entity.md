---
id: sales-note-albfacca-entity
module: sales
title: "Entidad de persistencia de la cabecera del albarán de venta en Wingest (tabla albfacca)"
status: closed
updated: 2026-10-30
rf: RF-7
---

# Feature: sales-note-albfacca-entity

## Objective

Crear el modelo de persistencia JPA de la cabecera del albarán de venta en Wingest
(tabla `albfacca`) en el módulo `sales`, para que el mapper y el adaptador posteriores
puedan escribir la cabecera del albarán a partir del agregado de dominio `sales.note`.

## Problem

El módulo `sales.note` ya tiene dominio, DTOs y puerto de salida (`ErpSalesNoteGateway`),
pero no tiene modelo de persistencia en Wingest: el paquete
`sales/note/infrastructure/erp/wingest/{entity,mapper,adapter,repository}` sólo contiene
placeholders `.gitkeep`. Sin una entidad de cabecera no hay forma de persistir el albarán
en Wingest.

`customer` y `provider` ya tienen una forma probada para las entidades Wingest (POJO JPA +
grupos `@Embeddable` + UPSERT por clave natural), y la cabecera del albarán debe ser
homogénea con ellas para que las convenciones compartidas (columnas `char` recortadas,
centinela de divisa, defaults del DDL sembrados en el constructor) apliquen sin cambios.

## Scope

### In

- `SalesNoteEntity` (`@Entity`, `@Table(name = "albfacca")`) con sus grupos
  `@Embeddable` y su clave natural `@EmbeddedId`.
- Únicamente los atributos que el código actual manipula o que necesitan un default
  específico, agrupados según el mapa de columnas acordado.

### Out

- `SalesNoteEntityMapper` (dominio → entidad), gateway y `JpaRepository`.
- Entidad de líneas (`albalb`) y rehidratación de la cabecera (entidad → dominio).
- Cualquier cambio de DDL y cualquier cableado de datasource de producción para `sales`.

## Constraints

- Mapeo homogeneo con `CustomerEntity*` / `ProviderEntity*`: POJO JPA mutable, sin
  Lombok, sin `record`, sin `RowMapper`, sin Javadoc (ADR-024).
- Sin `@Version`, sin `@Lock`, sin `@Autowired` (ADR-012).
- `TrimmedStringConverter` y `CurrencyColumnCodes` son canónicos en `shared/`; no se crea
  ninguna copia local en `sales` (ADR-021).
- Los defaults del DDL se siembran en el constructor: el puente escribe valores
  explícitos y el default de la base de datos sólo sirve a los clientes nativos de
  Wingest.
- Las entidades de persistencia no importan `domain/` ni `application/`; la traducción
  vive en el mapper (ADR-005, ADR-023).

## Design decisions

| # | Decisión | Razonamiento |
|---|---|---|
| D1 | Paquete `com.digalco.erp.sales.note.infrastructure.erp.wingest.entity` | El enunciado pedía `...infrastructure.persistence.wingest`, pero la convención del proyecto (ADR-008, ADR-005) y el scaffold ya creado (`sales/note/infrastructure/erp/wingest/entity/`) usan `infrastructure.erp.wingest.<sub>`. Gana la convención canónica. |
| D2 | POJO JPA con getters/setters — **no** `record`, **no** `RowMapper` | `CustomerEntity*` / `ProviderEntity*` son entidades JPA mutables (sin Lombok, sin records) divididas en grupos `@Embeddable`. Una entidad JPA necesita constructor sin argumentos y setters, luego un `record` es imposible aquí. |
| D3 | `@EmbeddedId` sobre `(can, ejealb, numalb)` | El enunciado define ese triple como la clave natural de la cabecera. `JpaRepository.save()` con id no nulo es un UPSERT (ADR-012), así que ese id es la clave de escritura. `serfac` (serie) queda como columna normal: la identidad del dominio `(ejercicio, serie, número)` implica que un albarán rectificativo no debe pisar a uno normal con el mismo número — véase el riesgo R1. |
| D4 | Códigos `numeric(7,0)` mapeados a `Integer` | Homogeneidad con `CustomerEntity.codcli` / `ProviderEntity.codpro`, que mapean `numeric(7,0)` a `Integer`. El enunciado pedía `long`; `numeric(7,0)` cabe en `Integer` y el proyecto nunca ensancha ese tipo. `numeric(18,0)` / `numeric(19,0)` → `Long`. |
| D5 | Columnas de fecha mapeadas a `LocalDateTime` | Las columnas de fecha de Wingest se mapean como `LocalDateTime` en `customer` y `provider`. El dominio transporta `LocalDate`; el mapper ensanchará a inicio del día. `LocalDate` rompería una columna `datetime`. |
| D6 | Códigos `char(N)` con `@Convert(TrimmedStringConverter.class)`; el texto `varchar`/`varchar(MAX)` sin converter | Mismo reparto que en `CustomerEntity*` (ADR-021: el converter vive canónicamente en `shared/infrastructure`). `varchar(MAX)` → `length = 1048576`. |
| D7 | Default de `coddiv` = `CurrencyColumnCodes.EMPTY_SENTINEL` (`"   "`) | Constante compartida canónica (ADR-021). No se permite un traductor de `coddiv` local de `sales`. EUR es el centinela en blanco; `002` = USD, `003` = GBP. |
| D8 | Las columnas de importe en divisa son `nullable = true` y se dejan en `null` cuando la divisa es EUR | El enunciado indica que los importes `*div` sólo existen cuando aplica una divisa distinta del euro. `null` = "no aplica / no se escribe en este documento". Todas las demás columnas mapeadas son `nullable = false`, como en el resto del proyecto. |
| D9 | Los defaults del DDL se siembran en el constructor sin argumentos, nunca se dejan a la base de datos | Misma regla que `CustomerEntity*` / `ProviderEntity*`. |
| D10 | Las columnas `BigDecimal` declaran la `precision`/`scale` exactas del DDL | Fidelidad: la entidad nunca redondea; la columna de la base de datos y la escala declarada coinciden (`numeric(19,6)` importes, `numeric(6,3)` tipos de IVA, `numeric(5,2)` IRPF, `numeric(19,8)` tipo de cambio). |

## Column map (as implemented)

Agrupación → clase:

1. Clave natural → `SalesNoteEntityId` (`can` char(2) = "B", `ejealb` numeric(2,0),
   `numalb` numeric(7,0)).
2. Identificación → `SalesNoteEntityIdentification` (`codcli`, `serfac`).
3. Facturación → `SalesNoteEntityBilling` (`ejefac`, `numfac`) — el estado de
   facturación de Wingest: `NUMFAC = 0` → albarán **no** facturado;
   `NUMFAC > 0` → albarán **sí** facturado (`EJEFAC` es el ejercicio de la
   factura). Columnas verificadas contra el DDL real de `albfacca`:
   `EJEFAC numeric(2,0) DEFAULT 0 NOT NULL`,
   `NUMFAC numeric(7,0) DEFAULT 0 NOT NULL`. Regla fijada en
   [ADR-025](../../docs/architecture/adr/ADR-025-estado-facturacion-albaranes-wingest.md).
4. Auditoría / operador / flags de sistema → `SalesNoteEntityAudit` (`codusu`, `usuario`,
   `codope`, `semana`, `comunica`, `idventa`, `impporman`, `webnum`).
5. Fechas del documento → `SalesNoteEntityDates` (`fecalb`, `fecent`, `fecped`).
6. Condiciones comerciales / pago / tienda → `SalesNoteEntityCommercialConditions`
   (`forpag`, `tipfac`, `numpag`, `pripag`, `entpag`, `diapag1`, `diapag2`,
   `tarcli`, `codrep`).
7. Envíos / logística / dirección → `SalesNoteEntityShipping` (`codposenv`,
   `codzonenv`, `usuprop`, `fircli4`, `codtra`, `tippor`, `imppor`, `tracking`,
   `webtracking`, `peso`).
8. Referencias / observaciones → `SalesNoteEntityReferences` (`suped`, `observa`,
   `obsint`, `ultlin`).
9. Configuración fiscal / divisa → `SalesNoteEntityTaxConfiguration` (`regiva`,
   `ivaobs`, `tpciva1..5`, `tpcrec1..5`, `esimpbas1..4`, `coddiv`, `ultval`).
10. Totales → `SalesNoteEntityTotals` (`neto`, `totcos`, `impdespro`, `impbas1..5`,
    `impiva1..5`, `imprec1..5`, `tanirpf`, `impbasirpf`, `impirpf`, `totfac`).
11. Importes en divisa → `SalesNoteEntityForeignCurrency` (`totdiv`, `desprodiv`,
    `gasfindiv`, `imppordiv`, `punverdiv`, `impirpfdiv`, `ibirpfdiv`,
    `impbas1..5div`, `impiva1..5div`, `imprec1..5div`) — todas nullable.

Total: **103 columnas mapeadas** en 12 ficheros.

`IDVENTA` sigue mapeado como columna de auditoría (`SalesNoteEntityAudit`), pero
**no** es una señal de facturación: sólo `NUMFAC` lo es.

## Open risks

- **R1 — forma de la clave primaria. CERRADO (2026-11-05).** El DDL real declara
  `CONSTRAINT PK_albfacca PRIMARY KEY (CAN,EJEALB,NUMALB)`: la clave es exactamente la
  clave natural que el `@EmbeddedId` ya declaraba, **sin** la serie (`serfac`). El
  albarán rectificativo que comparte número con uno normal no colisiona. La serie es una
  columna normal y participa en `FK_albfacca_serfac (CAN,EJEALB,SERFAC)`. Verificado por
  `SalesNoteHeaderColumnContractTest`.
- **R2 — defaults de auditoría.** `codusu`/`usuario` = `"TML"`, `comunica` = `"0"`,
  `impporman` = `true`, `codope` = `21` y `codrep` = `4` proceden del enunciado, no de un
  documento de este repo. Se siembran en el constructor y son el único sitio donde están
  definidos.
- **R3 — tramos de IVA.** El dominio modela el IVA como `Map<ProductVatType, VatRate>`
  (categorías `N/R/S/L/T`), nunca como tramos numerados. El mapeo categoría → tramo no
  está definido en ningún sitio; lo resolverá el mapper.
- **R4 — fallback de `codope`.** `21` es el valor por defecto cuando falta el código de
  operador; el dominio del albarán todavía no transporta ese concepto, así que el mapper
  tendrá que obtenerlo fuera del agregado.
- **R5 — tipos de columna sin verificar. CERRADO para `albfacca` (2026-11-05).** El DDL
  real está disponible como fixture (`sales/src/test/resources/ddl/albfacca.sql`) y
  `SalesNoteHeaderColumnContractTest` contrasta el mapeo JPA contra él (nombre,
  nullability, tipo, longitud, precisión y escala, clave primaria e identidad). La
  verificación detectó y corrigió tres discrepancias: `FISCALB` no existe (es `FECALB`),
  y `TPCIVA5`/`TPCREC5` son `numeric(5,3)`, no `numeric(6,3)`.

## Task checklist

- [x] T1 — Mapear las convenciones de entidad Wingest en `customer`/`provider` y las
      fuentes del dominio `sales.note`.
- [x] T2 — Escribir el feature document con el mapa de columnas y las decisiones.
- [x] T3 — Implementar `SalesNoteEntity` + `SalesNoteEntityId` + 9 grupos `@Embeddable`.
- [x] T4 — Compilar `sales` y ejecutar el guard de arquitectura del módulo.
- [x] T5 — Evaluación de riesgo nativa y cierre del feature document.

## Acceptance criteria

- Las 103 columnas del mapa acordado están mapeadas con su tipo, `precision`, `scale` o
  `length` exactos, verificados por relectura del diff.
- La entidad es homogénea con `CustomerEntity*` / `ProviderEntity*`: mismo estilo de
  clase, mismos defaults en constructor, mismo reparto de converters.
- `sales` compila y el guard `ApplicationLayerDependencyTest` pasa.
- El feature document queda `closed` y registrado en el índice `odd/README.md`.

## Applicable checks

- `./mvnw -pl sales -am compile`
- `./mvnw -pl sales test -Dtest=ApplicationLayerDependencyTest`

## Verification evidence

- `./mvnw -pl sales -am compile` → exit 0 (observado por el writer y re-observado por el
  padre).
- `./mvnw -pl sales test -Dtest=ApplicationLayerDependencyTest` → `Tests run: 6, Failures: 0,
  Errors: 0, Skipped: 0` (idempotente, re-observado por el padre).
- Relectura del diff: 101 anotaciones `@Column` repartidas en 11 ficheros; sólo las 22
  columnas de `SalesNoteEntityForeignCurrency` omiten `nullable = false`.
- Revisión nativa (RDD): el candidato se congeló con riesgo `medium` (12 ficheros / 1078
  líneas). La captura del lens `review-reliability` fue rechazada dos veces por el
  transporte de Go (`opencode_reviewer_result_refused`) — el agente gestionado del lens
  sigue emitiendo el sobre `compact-v2` legacy mientras que el contrato de captura
  admite `reviewer/v1`. No hubo veredicto, ni aprobación, ni autoridad consumida; el
  owner decidió continuar sin reportar el defecto del proveedor y la invocación de
  "saltar" emitida por el proveedor se ejecutó una única vez y se validó
  (`action: declined`, `consent: declined_this_candidate`, target idéntico). Este
  candidato queda por tanto cubierto sólo por la relectura estructural del padre más la
  evidencia de compilación y del guard de arquitectura.

## Progress

- 2026-10-29 — T1, T2. Convención confirmada: POJO JPA + grupos `@Embeddable`,
  `Integer` para `numeric(7,0)`, `LocalDateTime` para columnas de fecha,
  `TrimmedStringConverter` para `char(N)`, defaults del DDL sembrados en el constructor.
- 2026-10-29 — T3, T4. 11 ficheros creados en
  `sales/.../infrastructure/erp/wingest/entity/`, 101 columnas verificadas contra el mapa
  acordado. `./mvnw -pl sales -am compile` PASS (exit 0);
  `./mvnw -pl sales test -Dtest=ApplicationLayerDependencyTest` PASS (6 tests, 0 fallos).
- 2026-10-29 — Revisión nativa: `gentle-ai review mode status` → on (por defecto). El
  preflight devolvió un paso de collect para la selección de untracked; se resolvió con
  `--untracked-scope=select --intended-untracked=<ruta>... --expected-untracked-inventory=<digest>`.
  START devolvió el envelope `gentle-ai.review-integration.consent/v3` (riesgo `medium`,
  12 ficheros / 1078 líneas). El candidato se congeló como
  `sha256:303ef12b26049df0b4836a87ba0ba0fd06abf68969c9635ac3234fcf1363a9c8`, lineage
  `review-ddd46df2f085903f`. La captura del lens fue rechazada dos veces; el owner
  decidió continuar sin reportar el defecto y se ejecutó la invocación de decline del
  proveedor (validada). Sin registro de revisión y con las revisiones futuras activas.
- 2026-10-29 — Eliminado el placeholder `entity/.gitkeep`, obsoleto ahora que el paquete
  tiene fuentes reales (igual que `customer`/`provider`).
- 2026-10-30 — Corrección del DDL de facturación: el DDL real de `albfacca` expone
  `EJEFAC numeric(2,0) DEFAULT 0 NOT NULL` y `NUMFAC numeric(7,0) DEFAULT 0 NOT NULL`.
  Se añade el grupo `SalesNoteEntityBilling` (`ejefac`, `numfac`) como fuente única de la
  verdad de facturación: `NUMFAC = 0` → no facturado, `NUMFAC > 0` → facturado. `IDVENTA`
  permanece mapeado como columna de auditoría y deja de ser una señal de facturación
  (D4 de `sales-note-wingest-jpa-repositories`, cerrada).

## Decisiones

- El enunciado pedía `com.digalco.erp.sales.note.infrastructure.persistence.wingest`; se
  aplica `...infrastructure.erp.wingest.entity` por convención del proyecto y por el
  scaffold ya existente (D1). La diferencia se documenta aquí para que la decisión sea
  revertible si el owner lo prefiere así.
- El enunciado pedía `long` para los códigos `numeric(7,0)`; se usa `Integer` por
  homogeneidad con el resto de adaptadores Wingest y porque el rango lo permite (D4).
- El enunciado dejaba el tipo de las fechas a criterio (`LocalDate` / `LocalDateTime`); se
  elige `LocalDateTime` porque es como se mapean las columnas de fecha en `customer` y
  `provider` (D5).
- Los importes en divisa se modelan como columnas nullable en lugar de un grupo de ceros:
  `null` significa "sin divisa extranjera en este documento" y es el único estado que no
  inventa un importe (D8).

## Next step

- Verificar el DDL real de `albfacca` y cerrar el riesgo R1 (forma de la clave primaria)
  antes de la primera escritura en Wingest.
- Implementar `SalesNoteEntityMapper` (dominio → entidad) y el `JpaRepository` de
  `albfacca`, que quedan fuera del alcance de este feature.
