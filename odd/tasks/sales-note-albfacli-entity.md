---
id: sales-note-albfacli-entity
module: sales
title: "Entidad de persistencia de las líneas del albarán de venta en Wingest (tabla albfacli)"
status: closed
updated: 2026-10-29
rf: RF-7
---

# Feature: sales-note-albfacli-entity

## Objective

Crear el modelo de persistencia JPA de las **líneas** del albarán de venta en Wingest
(tabla `albfacli`) en el módulo `sales`, hermano de la cabecera ya modelada
(`sales-note-albfacca-entity`, tabla `albfacca`), para que el mapper y el adaptador
posteriores puedan escribir el albarán completo, cabecera y líneas, a partir del agregado
de dominio `sales.note`.

## Problem

El dominio `sales.note` ya tiene el agregado completo —`SalesNote` con su
`List<SalesNoteLine>`—, los DTOs de entrada, el mapper de aplicación, el caso de uso y el
puerto `ErpSalesNoteGateway`. En infraestructura, sólo existe la cabecera: no hay ninguna
clase que pueda representar una fila de `albfacli`.

Sin entidad de líneas no hay forma de persistir el detalle del albarán, y sin detalle el
albarán persistido no representa lo que Datom envía.

## Scope

### In

- `SalesNoteLineEntity` (`@Entity`, `@Table(name = "albfacli")`) con clave primaria
  `IDRECNO` (IDENTITY) y seis grupos `@Embeddable`.
- La vinculación con la cabecera `SalesNoteEntity` a través de la clave foránea natural
  compuesta `(can, ejealb, numalb)`.
- Un test de mapeo JPA que arranca un `SessionFactory` y comprueba que la línea resuelve
  su cabecera a través de esa clave compuesta.

### Out

- `SalesNoteLineEntityMapper` (dominio → entidad), `JpaRepository`, gateway y
  rehidratación (entidad → dominio).
- Cualquier cambio de DDL y cualquier cableado de datasource de producción para `sales`.
- Una colección `@OneToMany` en `SalesNoteEntity` (ver D7).

## Constraints

- Mapeo homogéneo con `SalesNoteEntity*` (misma feature `sales-note-albfacca-entity`):
  POJO JPA mutable, sin Lombok, sin `record`, sin `RowMapper`, sin Javadoc (ADR-024).
- Sin `@Version`, sin `@Lock`, sin `@Autowired` (ADR-012).
- `TrimmedStringConverter` es canónico en `shared/`; no se crea ninguna copia local
  (ADR-021).
- Los defaults del DDL se siembran en el constructor: el puente escribe valores
  explícitos y el default de la base de datos sólo sirve a los clientes nativos de Wingest.
- Las entidades de persistencia no importan `domain/` ni `application/` (ADR-005,
  ADR-023).
- La clave primaria de la línea es un IDENTITY propio: la escritura de la cabecera y la
  de las líneas son operaciones independientes y la línea no puede depender de un
  `@EmbeddedId` compuesto.

## Design decisions

| # | Decisión | Razonamiento |
|---|---|---|
| D1 | `SalesNoteLineEntity` en `com.digalco.erp.sales.note.infrastructure.erp.wingest.entity` | Mismo paquete que la cabecera y que el resto de entidades Wingest del proyecto (ADR-008, ADR-005). |
| D2 | POJO JPA con getters/setters y seis grupos `@Embeddable` | Réplica exacta de `SalesNoteEntity*`: una entidad JPA necesita constructor sin argumentos y setters, luego un `record` es imposible (misma razón que D2 de la cabecera). |
| D3 | Clave primaria `IDRECNO` con `@GeneratedValue(strategy = GenerationType.IDENTITY)` | La tabla tiene identity en base de datos y la línea no se identifica por la clave natural del documento: dos líneas comparten `(can, ejealb, numalb)`. El `@EmbeddedId` de la cabecera no aplica aquí. |
| D4 | La FK `(can, ejealb, numalb)` se modela **como columnas escribibles** en el grupo `identification`, no como `@MapsId` | La cabecera se persiste con su propia clave natural (UPSERT por clave natural, ADR-012) y la línea se inserta después. Que la FK la escriba la propia línea —y no la asociación— evita depender de que la cabecera esté gestionada en la misma transacción y deja el modelo de escritura explícito. |
| D5 | `@ManyToOne` **de sólo lectura** hacia `SalesNoteEntity` con tres `@JoinColumn(insertable = false, updatable = false)` | Expresa la vinculación con la cabecera sin duplicar la propiedad de las columnas FK (D4). Los `referencedColumnName` apuntan a las columnas del `@EmbeddedId SalesNoteEntityId` de la cabecera (`CAN`, `EJEALB`, `NUMALB`). Verificado por test: la línea recargada resuelve su cabecera. |
| D6 | `numeric(7,0)` → `Integer`, `numeric(2,0)` → `Integer`, `int` → `Integer`, `numeric(19,6)` / `numeric(6,2)` → `BigDecimal` con `precision`/`scale` exactas, fechas → `LocalDateTime` | Misma homogeneidad que `CustomerEntity*` / `ProviderEntity*` / `SalesNoteEntity*` (D4, D5, D10 de la cabecera). El enunciado tipaba `ejealb`/`numalb`/`numlin`/`idlinea` como `int`: se usa el wrapper `Integer`, que es lo que hace el resto del proyecto para que la columna pueda ser nula en la base de datos sin romper el mapeo. |
| D7 | **No** se añade `@OneToMany` en `SalesNoteEntity` | La cabecera es una entidad cerrada y revisada (`sales-note-albfacca-entity`) que hoy no tiene ninguna colección. Añadir una colección vacía, sin `cascade` ni estrategia de carga decidida, sería un agregado a medio construir: el día que exista mapper y repositorio, la colección tiene que definirse con la estrategia de borrado de líneas (orphan removal) y la política de cascada. La vinculación inversa se deja para esa feature. |
| D8 | `char(N)` con `@Convert(TrimmedStringConverter.class)`; `varchar` / `varchar(MAX)` sin converter; `varchar(MAX)` → `length = 1048576` | Mismo reparto que el resto de entidades Wingest (ADR-021, D6 de la cabecera). |
| D9 | Test de mapeo sobre **H2 en memoria** (bootstrap nativo de Hibernate), no un IT sobre MSSQL | El DDL real de `albfacli` no está en el repositorio, así que un IT contra SQL Server no puede afirmar el esquema real: sólo afirmaría el esquema que genera Hibernate, que es justo lo que se quiere comprobar aquí —que el mapeo es válido y que la FK compuesta resuelve—. El test cuesta segundos y no necesita Docker, a diferencia del IT (ADR-019, ADR-020). |
| D10 | Los tres importes en divisa (`PREDIV`, `SUBTOTDIV`, `PUNVERDIV`) son `nullable` y se dejan en `null` | Misma regla que D8 de la cabecera: `null` = "este documento no va en divisa extranjera". No se inventa un importe. |
| D11 | Los defaults del DDL se siembran en el constructor sin argumentos | Misma regla que D9 de la cabecera. `can` = `"B"`, `codusu` = `"TML"`, `codart` = `"000100440"`, `ubica` = `"0"`. |

## Column map (as implemented)

Agrupación → clase:

1. Identificación y claves → `SalesNoteLineEntityIdentification` (`can` char(2) = "B",
   `ejealb` numeric(2,0), `numalb` numeric(7,0) —FK a la cabecera—, `numlin` int,
   `idlinea` int).
2. Datos heredados / desnormalizados de cabecera → `SalesNoteLineEntityHeaderData`
   (`codcli` numeric(7,0), `codusu` char(4) = "TML", `numpedcli` varchar(30),
   `codrep` numeric(7,0)).
3. Artículo y cantidades → `SalesNoteLineEntityItem` (`codart` char(20) = "000100440",
   `desmod` varchar(100), `comentar` varchar(MAX), `canped` numeric(19,6),
   `canser` numeric(19,6), `codalm` char(5)).
4. Precios, descuentos e impuestos → `SalesNoteLineEntityPricing` (`preven` numeric(19,6),
   `precos` numeric(19,6), `tandto` numeric(6,2), `subtot` numeric(19,6),
   `neto` numeric(19,6), `tipivaart` char(1)).
5. Logística, fechas y garantía → `SalesNoteLineEntityLogistics` (`fecent`, `feccad`,
   `fecgar` datetime, `ubica` char(20) = "0", `peso` numeric(19,6)).
6. Trazabilidad y divisa → `SalesNoteLineEntityTraceability` (`serie` varchar(MAX),
   `prediv` numeric(19,6), `subtotdiv` numeric(19,6), `punverdiv` numeric(19,6) — las tres
   últimas `NOT NULL DEFAULT 0` en el DDL real).

Total: **30 columnas mapeadas** en 7 ficheros (1 entidad + 6 embeddables), más la
columna de clave primaria `IDRECNO` (31 en total). Verificado contra el DDL real en
[`albfacli-ddl-contract`](albfacli-ddl-contract.md).

## Open risks

- **R1 — forma real de la clave y de la FK. CERRADO (2026-11-05).** El DDL real confirma
  `PK_albfacli PRIMARY KEY (IDRECNO)` con `IDRECNO int IDENTITY(1,1)` y
  `FK_albfacli_albfacca FOREIGN KEY (CAN,EJEALB,NUMALB) REFERENCES albfacca(CAN,EJEALB,NUMALB)`.
  La FK **no** incluye `serfac`: la vinculación con la cabecera es exactamente la que el
  `@ManyToOne` ya declara.
- **R2 — nombres de columna heredados del enunciado. CERRADO (2026-11-05).** `CODUSU` y
  `UBICA` son los nombres reales de la tabla; `UBIKA` era una errata del enunciado que el
  código había reproducido fielmente. Corregido en el commit `449ca7e`.
- **R3 — columnas sin verificar. CERRADO para `albfacli` (2026-11-05).** El DDL real está
  disponible como fixture (`sales/src/test/resources/ddl/albfacli.sql`) y un test de
  contrato contrasta el mapeo JPA contra él (nombre, nullability, tipo, longitud,
  precisión y escala). Las ≈70 columnas no mapeadas tienen todas `DEFAULT` en el DDL, así
  que el servidor las rellena y el puente no escribe lo que no necesita.
- **R4 — estrategia de escritura de las líneas.** Con D4/D5, la asociación es de sólo
  lectura: el mapper debe escribir `can`/`ejealb`/`numalb` en la propia línea. El
  `SalesNoteLineEntityMapper` que lo haga todavía no existe.
- **R5 — borrado de líneas.** Una rectificación de albarán que cambie el número de líneas
  deja filas huérfanas en `albfacli` si no se borran explícitamente. La política de
  borrado (orphan removal vs. borrado explícito por conjunto) es responsabilidad de la
  feature del gateway.

## Task checklist

- [x] T1 — Confirmar la convención de entidad Wingest en `sales-note-albfacca-entity`,
      `customer` y `provider`, y localizar el DDL disponible (ninguno).
- [x] T2 — Escribir el feature document con el mapa de columnas y las decisiones.
- [x] T3 — Implementar `SalesNoteLineEntity` + 6 grupos `@Embeddable` con la vinculación
      `@ManyToOne` a la cabecera.
- [x] T4 — Test de mapeo JPA: arranque del `SessionFactory`, persistencia de cabecera y
      línea, y resolución de la FK compuesta en la recarga.
- [x] T5 — Compilar `sales` y ejecutar la suite del módulo con el guard de arquitectura.

## Acceptance criteria

- Las 34 columnas del mapa acordado (35 con `IDRECNO`) están mapeadas con su tipo,
  `precision`, `scale` o `length` exactos, verificados por relectura del diff.
- La entidad es homogénea con `SalesNoteEntity*`: mismo estilo de clase, mismos
  defaults en constructor, mismo reparto de converters.
- La línea resuelve su cabecera por la clave natural compuesta, verificado por test
  observable.
- `sales` compila y la suite del módulo pasa, incluido
  `ApplicationLayerDependencyTest`.
- El feature document queda `closed` y registrado en el índice `odd/README.md`.

## Applicable checks

- `./mvnw -pl sales -am compile`
- `./mvnw -pl sales test`

## Verification evidence

- `./mvnw -pl sales -am clean compile` → `BUILD SUCCESS` (exit 0), reactor
  `ERP Bridge Sales SUCCESS` (observado por el padre sobre el árbol limpio).
- `./mvnw -pl sales test` → `Tests run: 314, Failures: 0, Errors: 0, Skipped: 0`,
  `BUILD SUCCESS`. Incluye `SalesNoteLineEntityMappingTest` (1 test, 0 fallos) y
  `ApplicationLayerDependencyTest` (6 tests, 0 fallos).
- `SalesNoteLineEntityMappingTest` → el `SessionFactory` arranca con las dos entidades
  (`hbm2ddl create-drop` sobre H2), la cabecera y la línea se persisten, y la línea
  recargada resuelve `getNote()` con `can=B`, `ejealb=2026`, `numalb=42`: la FK compuesta
  resuelve contra el `@EmbeddedId` de la cabecera.
- Relectura del diff: 35 anotaciones `@Column` repartidas en 7 ficheros; sólo las tres
  columnas de divisa omiten `nullable = false`.
- Revisión nativa (RDD): `gentle-ai review mode status` → on (por defecto). El preflight
  devolvió un paso de collect para la selección de untracked; se resolvió con
  `--untracked-scope=select` y la selección provider-bound
  `gentle-ai.review-intended-untracked-selection/v1` (9 rutas + digest de inventario). El
  START devolvió el envelope `gentle-ai.review-integration.consent/v3` con riesgo
  `medium` (10 ficheros / 668 líneas). El owner **declinó** la revisión para este
  candidato: se ejecutó la invocación de decline del proveedor exactamente una vez y se
  validó (`action: declined`, `consent: declined_this_candidate`, identidad de destino
  idéntica). El STATUS posterior confirma `candidates: []`: no se creó registro de
  revisión ni se consumió autoridad, y las revisiones futuras siguen activas. Este
  candidato queda cubierto por la relectura estructural, la evidencia de compilación y el
  test de mapeo JPA.

## Progress

- 2026-10-29 — T1, T2. Convención confirmada contra `SalesNoteEntity*` (feature
  `sales-note-albfacca-entity`). Decisión clave: la FK `(can, ejealb, numalb)` se modela
  como columnas escribibles + `@ManyToOne` de sólo lectura, para no atar la escritura de
  la línea al estado de la cabecera en la transacción.
- 2026-10-29 — T3. 7 ficheros creados en
  `sales/.../infrastructure/erp/wingest/entity/`, 35 columnas verificadas contra el mapa
  acordado. `SalesNoteEntity` no se ha tocado.
- 2026-10-29 — T4, T5. Test de mapeo JPA añadido y en verde; `./mvnw -pl sales -am clean
  compile` PASS (exit 0); `./mvnw -pl sales test` PASS (314 tests, 0 fallos).
- 2026-10-29 — Revisión nativa: el owner declinó la revisión de este candidato
  (`medium`, 10 ficheros / 668 líneas). Invocación de decline del proveedor ejecutada una
  sola vez y validada; sin registro de revisión, sin autoridad consumida y con las
  revisiones futuras activas.

## Decisiones

- El enunciado tipaba `ejealb`, `numalb`, `numlin` e `idlinea` como `int` primitivo: se
  usa `Integer` por homogeneidad con el resto del proyecto, que mapea todas las columnas
  numéricas con wrappers (D6).
- El enunciado ofrecía "relación bidireccional o la vinculación adecuada": se eligió la
  vinculación de una sola dirección (línea → cabecera) porque la cabecera es una entidad
  ya cerrada y revisada sin ninguna colección, y una colección inversa sin estrategia de
  cascada ni de borrado sería un agregado a medio construir (D7). La política concreta
  depende del gateway, que es quien escribe.
- El enunciado situaba la entidad en `...infrastructure.persistence.wingest`: se aplica
  `...infrastructure.erp.wingest.entity`, igual que la cabecera y que el resto de
  adaptadores Wingest (D1).
- Se añade un test de mapeo sobre H2 en lugar de un IT sobre MSSQL: el DDL real no está
  en el repositorio, así que el IT no aportaría cobertura adicional sobre el esquema,
  sólo coste (D9).

## Next step

- Implementar `SalesNoteLineEntityMapper` (dominio → entidad) y el `JpaRepository` de
  `albfacli`, junto con la estrategia de escritura/borrado de líneas (R4, R5), que quedan
  fuera del alcance de este feature.
- Verificar el DDL real de `albfacli` y cerrar los riesgos R1, R2 y R3 antes de la
  primera escritura en Wingest.
