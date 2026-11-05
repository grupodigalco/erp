---
id: albfacli-ddl-contract
module: sales
title: "Alinear el mapeo de albfacli con el DDL real de Wingest y vigilarlo con un test de contrato"
status: in-progress
updated: 2026-11-05
rf: RF-7
---

# Feature: albfacli-ddl-contract

## Objective

Que el mapeo JPA de la línea de albarán (`albfacli`) refleje **exactamente** el DDL real de
la tabla en Wingest SQL Server, y que exista un guardián automático que detecte cualquier
divergencia futura entre la entidad y ese DDL.

## Problem

El DDL de `albfacli` **no está en este repo**. En toda la cadena de tests (unit, slice,
IT contra SQL Server con Testcontainers) el esquema lo genera Hibernate a partir de las
propias entidades (`ddl-auto: create-drop`). Consecuencia: **una columna mal nombrada o una
nullability equivocada en la entidad es invisible para toda la suite** —Hibernate crea la
tabla con el nombre y la nullability que la entidad declara, y el test pasa—. El defecto
sólo aflora contra la base real de Wingest, en producción.

Dos defectos confirmados al contrastar la entidad con el DDL real:

| # | Columna | Declarado | DDL real | Efecto en producción |
|---|---|---|---|---|
| D1 | `UBIKA` | `UBIKA` | `UBICA char(20)` | INSERT/SELECT contra la columna inexistente → error de columna no válida |
| D2 | `PREDIV`, `SUBTOTDIV`, `PUNVERDIV` | nullable (implícito) | `NOT NULL DEFAULT 0` | INSERT con NULL explícito → *"Cannot insert the value NULL into column 'PREDIV'"*. El `DEFAULT 0` no ayuda: Hibernate incluye la columna en el INSERT, así que el default nunca se aplica |

D2 es especialmente revelador: la **cabecera** (`SalesNoteEntityForeignCurrency`) ya conoce
la regla —"el DDL de Wingest prohíbe null en estas columnas (NOT NULL DEFAULT 0), así que un
documento sin divisa foreign persiste cero y la divisa del documento es lo que le dice al
lector que el grupo está ausente"— y la **línea** hacía justo lo contrario, con la regla
opuesta documentada en su propio constructor.

## The DDL contract

DDL real de `COPEUR02.dbo.albfacli` (proporcionado por el owner, 2026-11-05). Lo que el
bridge **no** mapea (≈70 columnas: `EJEFAC`, `NUMFAC`, `TANDTO2`, `UNILOT`, `CAJ`,
`NUMORD`, `COSMAN`, `DESLOT`, `FECFAC`, `CODLOT`, `CALIDAD`, `PUNVER`, `VOL`, `NUMBUL`,
`PALETS`, `UNIPAL`, `TANCOM`, `IMPCOM`, `NUMPED`, `LARGO`, `ANCHO`, `ALTO`, `NOIMP`,
`CANORD`, `EJEORD`, `RAIZ`, `PRECOS2`, `IMPARA`, `COMUNICA`, `WEBNUMORD`, `HORA`, `PADRE`,
`COMLIQ`, `CODEANBU`, `ENVIADO`, `UNIPRE`, `PRELOT`, `MODPREDTO`, `CANPEDCLI`,
`EJEPEDCLI`, `IDMOVISTAR`, `EXENIRPF`, `IDTALLERLN`, `SELECTED`, `IDDOCUBI`, `arancel`,
`idexp`, `idproy`, `unidad`, `vendible`, `bonif`, `nostock`, `IPNR`, `plasticpesnr`,
`hscode`, `paisorigen`, `scrap*`, `facvalida`, `anulada`, `suplidos`) **no se toca**: todas
tienen `DEFAULT` en el DDL y el servidor les asigna ese valor. El puente no escribe lo que
no necesita.

Restricciones del DDL que sí afectan a lo mapeado:

- `PK_albfacli PRIMARY KEY (IDRECNO)`, `IDRECNO int IDENTITY(1,1)` → `@GeneratedValue(strategy = IDENTITY)` ✓
- `FK_albfacli_albfacca FOREIGN KEY (CAN,EJEALB,NUMALB) REFERENCES albfacca(CAN,EJEALB,NUMALB) ON DELETE CASCADE` → la clave compuesta del `@ManyToOne` es correcta, y **no** incluye `SERFAC` (cierra el riesgo R1 de `sales-note-albfacli-entity`)
- `FK_albfacli_articulo FOREIGN KEY (CODART) REFERENCES articulo(CODART)` → la línea referencia el artículo
- `uts timestamp NOT NULL` → es `rowversion`, se autogenera; no se mapea
- Collation `Modern_Spanish_CI_AS` → los identificadores de columna no distinguen mayúsculas

## Scope

### In

- `PREDIV`, `SUBTOTDIV`, `PUNVERDIV` mapeadas como `nullable = false` con valor por defecto
  cero, igual que la cabecera.
- El camino de escritura de la línea: una nota en euros persiste cero en las tres columnas
  `*div` (y las limpia en una actualización, que reutiliza la entidad cargada).
- El camino de lectura de la línea: la **divisa del documento** decide qué grupo de
  columnas es el dueño de los importes, no la nulidad de la columna `*div`.
- Un **test de contrato de columnas** que contrasta el mapeo JPA de la línea contra el DDL
  real (nombres, nullability, longitud, precisión y escala).
- El DDL real como fixture en `sales/src/test/resources/ddl/albfacli.sql`.

### Out

- Mapear las ≈70 columnas no mapeadas (el usuario ha fijado explícitamente que no se
  añadan atributos).
- El DDL de `albfacca` (cabecera): sigue sin estar verificado contra el DDL real.
- Cambios en `customer`, `provider`, `catalog` (mismas clases de riesgo, otro DDL).

## Decisions

- **D1 — El DDL real es un fixture del test, no una constante del test.** El fichero
  `albfacli.sql` es la fuente de verdad; el test lo parsea y contrasta contra el mapeo JPA
  por reflexión. Un test con la lista de columnas hardcodeada duplicaría la verdad y
  volvería a fallar en silencio cuando el DDL cambie.
- **D2 — El guardián cubre nombre, nullability y tipo.** Un nombre correcto con la
  nullability equivocada (D2) es tan mortal como un nombre inexistente (D1). El test compara
  las tres dimensiones.
- **D3 — Cero significa "no hay divisa foreign", no "importe cero".** La regla ya existe en
  la cabecera (`SalesNoteForeignCurrencyMapper.toDomainAmount`): para un documento en EUR los
  importes viven en las columnas base (`PREVEN`, `PRECOS`, `SUBTOT`, `NETO`) y las columnas
  `*div` valen cero. La línea aplica la **misma** regla, con el mismo helper: la nulidad
  deja de ser la señal.
- **D4 — La lectura de la línea prefiere la columna `*div` y cae a la columna base.** Una
  fila heredada escrita por una versión anterior del puente puede no tener importe `*div`;
  la lectura no debe perder el importe por ello.
- **D5 — El camino de escritura limpia las columnas `*div` cuando la nota no tiene divisa
  foreign.** Una actualización reutiliza la entidad cargada de la base: sin limpieza
  explícita, una línea que pasó de USD a EUR conservaría los importes viejos. Es el mismo
  motivo por el que la cabecera tiene `updateEntity` → `clearForeignCurrency`.

## Risks

- **R1 — El DDL de `albfacca` sigue sin verificar.** El mismo fallo puede existir en la
  cabecera. La cabecera parece construirse ya con el DDL real a la vista (regla de las
  columnas `*div` ya aplicada), pero no está comprobado. Requiere el DDL de `albfacca`.
- **R2 — El guardián sólo cubre lo que hay DDL.** `albfacca` sigue sin cobertura.
- **R3 — El parseo del DDL es un parser deatios.** Un DDL con una sintaxis no contemplada
  (una columna con `COLLATE` en línea, un `DEFAULT` con paréntesis) podría no parsearse.
  Mitigación: el parser falla ruidosamente si una línea de definición de columna no se
  entiende — nunca la ignora en silencio.

## Task checklist

- [x] T1 — Corregir `UBIKA` → `UBICA` (commit `449ca7e`)
- [x] T2 — Test de contrato de columnas contra el DDL real (RED: falla por `PREDIV`)
- [x] T3 — `PREDIV`/`SUBTOTDIV`/`PUNVERDIV` `nullable = false` + cero por defecto (GREEN)
- [x] T4 — Camino de escritura: cero para una nota sin divisa foreign + limpieza al actualizar
- [x] T5 — Camino de lectura: la divisa del documento decide el grupo de importes
- [x] T6 — Tests de la semántica nueva (lectura y escritura)
- [x] T7 — Verificación y cierre del documento

## Progress

| Task | Commit | Verificación |
|---|---|---|
| T1 | `449ca7e` | `./mvnw -pl sales -am test` → BUILD SUCCESS, 2286 tests, 0 fallos |
| T2–T6 | pendiente | RED: `the DDL declares PREDIV NOT NULL, so the mapping cannot be nullable` → GREEN tras T3 |
| T7 | pendiente | `./mvnw -pl sales -am test` → BUILD SUCCESS, 2295 tests (685 en `sales`, +9), 0 fallos |

## Evidencia

- **RED (T2):** el test de contrato falla contra el código anterior con
  *"the DDL declares PREDIV NOT NULL, so the mapping cannot be nullable"*. El guardián
  detecta el defecto para el que existe.
- **Verificación empírica del guardián:** se revirtió `UBICA` → `UBIKA` a mano y el test
  falló con *"the mapped column UBIKA must exist in the DDL"*. El guardián atrapa el
  defecto D1, no sólo el D2. Se restauró el nombre correcto.
- **Nota de staleness (AGENTS.md §6.3):** la restauración del fichero con `mv` conservó su
  *mtime* original, más antiguo que la clase compilada, y el compilador incremental de
  Maven no recompiló: la suite ejecutó la clase vieja con `UBIKA` y falló. Se resolvió
  tocando el fuente. Es la misma trampa de staleness de §6.3, esta vez por *mtime* y no por
  JAR del repositorio local.

## Follow-ups

- **El guardián de `albfacca` (cabecera) no existe.** El mismo mecanismo (`ddl/*.sql` +
  test de contrato) se puede aplicar a la cabecera en cuanto llegue su DDL real.
- **La FK compuesta no está verificada por el guardián.** El DDL declara
  `FK_albfacli_albfacca (CAN,EJEALB,NUMALB)` y el `@ManyToOne` la reproduce, pero el test
  de contrato sólo contrasta columnas, clave primaria y nullability. Extenderlo a las FK es
  el siguiente paso natural.
- **`customer`, `provider` y `catalog` tienen el mismo riesgo de clase** (mapeo contra un
  DDL externo que no está en el repo). Cada módulo necesita su fixture de DDL.

