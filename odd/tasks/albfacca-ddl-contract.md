---
id: albfacca-ddl-contract
module: sales
title: "Alinear el mapeo JPA de albfacca (cabecera) con el DDL real de Wingest y reutilizar el test de contrato"
status: in-progress
updated: 2026-11-05
rf: RF-7
---

# Feature: albfacca-ddl-contract

## Objective

Que el mapeo JPA de la **cabecera** del albarán de venta (tabla `albfacca`) refleje
exactamente el DDL real de la tabla en Wingest SQL Server, y que el test de contrato que ya
vigila las líneas se generalice como una **herramienta reutilizable** para todos los módulos
que mapean tablas de Wingest.

## Problem

`albfacca` es la tabla con más columnas mapeadas del módulo `sales` (81) y, hasta ahora,
**sin ninguna verificación contra el DDL real**. Su esquema —como el de `albfacli`— lo
genera Hibernate a partir de las entidades en toda la cadena de tests, así que un nombre de
columna equivocado o una nullability equivocada son invisibles para la suite completa y sólo
afloran contra la base real de Wingest.

El DDL real de `albfacca` (proporcionado por el owner, 2026-11-05) confirma **tres
discrepancias** en el mapeo:

| # | Columna | Declarado | DDL real | Gravedad |
|---|---|---|---|---|
| H1 | `FISCALB` | `FISCALB` | `FECALB datetime` | **Fatal**: la columna no existe |
| H2 | `TPCIVA5` | `numeric(6,3)` | `numeric(5,3)` | Divergencia de DDL |
| H3 | `TPCREC5` | `numeric(6,3)` | `numeric(5,3)` | Divergencia de DDL |

H1 es la misma clase de defecto que `UBIKA` en las líneas: el enunciado describía la columna
como `FISCALB` y el código reprodujo el nombre descrito en vez del nombre físico.

H2 y H3 no rompen la escritura contra la tabla real (el `precision` del `@Column` sólo
afecta al DDL que genera Hibernate, no al INSERT), pero hacen que el esquema de prueba no
sea el de producción y describan mal la columna.

## The DDL contract

DDL real de `COPEUR02.dbo.albfacca` (owner, 2026-11-05), disponible como fixture en
`sales/src/test/resources/ddl/albfacca.sql`. 186 columnas; el puente mapea 81.

Restricciones del DDL que afectan a lo mapeado:

- `CONSTRAINT PK_albfacca PRIMARY KEY (CAN,EJEALB,NUMALB)` → la clave natural compuesta es
  exactamente la que el `@EmbeddedId` declara (ADR-036, ADR-039) ✓
- `IDRECNO int IDENTITY(1,1)` → **no** forma parte de la clave y el puente **no** lo mapea;
  lo asigna el servidor. `uts timestamp NOT NULL` es `rowversion` y se autogenera.
- `ALTER TABLE ... ADD CONSTRAINT FK_albfacca_serfac FOREIGN KEY (CAN,EJEALB,SERFAC)
  REFERENCES serfac(CAN,EJE,CODSER)` → `SERFAC` está mapeada y participa en una FK ✓
- `TPCIVA1..4` y `TPCREC1..4` son **nullable** (`DEFAULT 0 NULL`) mientras que
  `TPCIVA5`/`TPCREC5` son `NOT NULL`. El mapeo los declara `NOT NULL` en los ocho casos: es
  más estricto que el DDL, y el puente siempre escribe un valor, así que no hay conflicto.
- `TPCIVA5`/`TPCREC5` son `numeric(5,3)` mientras que los otros cuatro tramos son
  `numeric(6,3)`: una inconsistencia del propio esquema de Wingest (el quinto tramo se
  añadió después con una columna más corta).
- Collation `Modern_Spanish_CI_AS` → los identificadores no distinguen mayúsculas (`regiva`,
  `codpaisenv`, `calenv2`, `idventa`…).

Las ≈105 columnas no mapeadas tienen todas `DEFAULT` en el DDL (salvo `IDRECNO`, que es
IDENTITY, y `uts`, que es `rowversion`), así que el servidor las rellena y el puente no
escribe lo que no necesita.

## Scope

### In

- `FISCALB` → `FECALB` en `SalesNoteEntityDates`, con el atributo renombrado a `fecalb`
  para mantener la convención del repositorio (atributo = columna en minúsculas) y evitar
  que alguien "corrija" la columna de vuelta.
- `TPCIVA5` y `TPCREC5`: `precision = 5`.
- El **parser de DDL** extraído a `test-support` como utilidad reutilizable
  (`com.digalco.erp.testsupport.ddl`), con su propio test unitario.
- El **test de contrato de la cabecera** (`SalesNoteHeaderColumnContractTest`), que contrasta
  el mapeo JPA contra el DDL real: nombre, nullability, tipo, longitud, precisión, escala,
  clave primaria compuesta e identidad.
- El test de contrato de las líneas **refactorizado** para consumir la misma herramienta
  (DRY): sus cinco aserciones deben seguir siendo equivalentes.

### Out

- Mapear las ≈105 columnas no mapeadas (decisión del owner: los no mapeados conservan su
  `DEFAULT` del servidor).
- Las FK del DDL (`FK_albfacca_serfac`): quedan fuera del test de contrato, igual que en las
  líneas.
- `customer`, `provider`, `catalog`: el mismo riesgo sigue abierto en ellos; este feature
  deja la herramienta lista, no aplicada.

## Decisions

- **D1 — El parser de DDL vive en `test-support`, no duplicado por módulo.** Es la parte
  difícil y reutilizable: `customer`, `provider` y `catalog` mapean contra tablas de Wingest
  con el mismo riesgo. El parser no depende de JPA (sólo texto); la reflexión sobre la
  entidad sí, y por eso vive junto a la entidad.
- **D2 — La reflexión y las aserciones también se comparten.** `ColumnContract` centraliza
  las tres comprobaciones por columna (existe, nullability, tipo) para que el test de las
  líneas y el de la cabecera no puedan divergir.
- **D3 — La clave primaria se compara como conjunto de columnas, no como lista ordenada.**
  En SQL Server una PK compuesta es un conjunto: el orden de las columnas del `@EmbeddedId`
  no cambia su semántica.
- **D4 — Una columna nullable en el DDL puede mapearse como NOT NULL.** Lo contrario no: una
  columna `NOT NULL` en el DDL mapeada como nullable rompe el INSERT contra la tabla real.
  El test sólo prohíbe esa dirección.
- **D5 — La columna IDENTITY no mapeada es la forma correcta de handling.** Si el DDL
  declara una columna IDENTITY y la entidad la mapea, tiene que declararla con
  `@GeneratedValue(strategy = IDENTITY)`: asignada a mano, el INSERT mandaría un 0 que
  colisionaría en la tabla real.

## Risks

- **R1 — La cabecera tiene 81 columnas mapeadas y el DDL, 186.** Un descuido en el DDL
  fixture (una línea mal transcrita) invalidaría el contrato entero. Mitigación: el fixture
  es copia literal del DDL del owner y el parser falla ruidosamente ante una línea que no
  entienda, nunca la ignora.
- **R2 — El refactor del test de las líneas puede cambiar su comportamiento.** Se exige que
  conserve sus cinco aserciones; se verifica ejecutándolo y repitiendo la comprobación
  empírica (revertir `UBICA` → `UBIKA` y ver que el guardián vuelve a fallar).
- **R3 — `customer`, `provider` y `catalog` siguen sin cobertura.** La herramienta queda
  disponible; aplicarla es trabajo de otro feature.

## Task checklist

- [x] T1 — Extraer el parser de DDL a `test-support` con su test unitario
- [x] T2 — Extraer la reflexión y las aserciones compartidas (`ColumnContract`)
- [x] T3 — Refactorizar el test de contrato de las líneas para consumir la herramienta
- [x] T4 — Test de contrato de la cabecera (RED: falla por `FISCALB`)
- [x] T5 — Corregir `FISCALB` → `FECALB` (atributo `fiscalb` → `fecalb`) (GREEN)
- [x] T6 — Corregir `TPCIVA5`/`TPCREC5` a `precision = 5`
- [x] T7 — Documentación y cierre

## Progress

| Task | Commit | Verificación |
|---|---|---|
| T1–T7 | pendiente | `./mvnw -pl sales -am test` → BUILD SUCCESS, 2285 tests (689 en `sales`, 47 en `test-support`), 0 fallos |

## Evidencia

- **RED (T4):** el test de contrato de la cabecera falla contra el código anterior con
  *"the mapped column FISCALB must exist in the DDL"*.
- **Verificación empírica de los dos guardianes tras el refactor:** se rompieron a la vez
  `FECALB` → `FISCALB` y `UBICA` → `UBIKA`, y cada guardián reportó **su** defecto:
  *"the mapped column FISCALB must exist in the DDL"* (cabecera) y *"the mapped column
  UBIKA must exist in the DDL"* (líneas). Restaurados, la suite vuelve a verde. Un
  guardián que no muerde no vigila nada.
- **Dos desviaciones detectadas y corregidas en la revisión del padre:**
  1. El primer pase introdujo **Javadoc** en las cuatro clases nuevas de `test-support`,
     prohibido por AGENTS.md §3 ("No Javadoc"). Convertido a comentarios `//` que conservan
     el *why*.
  2. El primer pase movió **AssertJ a scope `compile`** en `test-support` para poder
     afirmar desde el `main` del módulo compartido. `ColumnContract` ahora **reporta
     infracciones** (`List<String>`) en vez de afirmarlas: el `main` compartido no depende
     de una librería de aserciones y AssertJ vuelve a `test` scope.

## Follow-ups

- **Las FK del DDL siguen fuera del contrato.** `FK_albfacca_serfac (CAN,EJEALB,SERFAC)` y
  `FK_albfacli_albfacca`/`FK_albfacli_articulo` se declaran en el DDL y el mapeo las
  reproduce, pero ningún test las contrasta.
- **`customer`, `provider` y `catalog` siguen sin cobertura.** La herramienta
  (`com.digalco.erp.testsupport.ddl`) queda lista y reutilizable: cada módulo necesita su
  fixture de DDL y su test de contrato.
- **El parser acepta un subconjunto de los tipos de SQL Server** (`char`, `varchar`,
  `nvarchar`, `numeric`, `decimal`, `int`, `datetime`, `bit`, `timestamp`). Si un DDL
  futuro trae otro tipo, el parser **falla con el nombre de la línea** en vez de ignorarla:
  es el comportamiento correcto, pero exige añadir el tipo cuando aparezca.

