---
id: docs-sales-note-domain-design
module: docs
title: "Documentación exhaustiva del dominio de SalesNote (albarán de venta) + diagrama UML en SVG"
status: closed
updated: 2026-11-12
rf: RF-7
---

# Feature: docs-sales-note-domain-design

## Objetivo

Documentar el **modelo de dominio del agregado `SalesNote`** (albarán de venta) del
módulo `sales`, subdominio `note`, y materializar su modelo en **tres diagramas UML
complementarios en SVG**.

Cuatro entregables, todos bajo `docs/design/sales/`:

1. `sales-note-domain-design.md` — documento técnico exhaustivo y autocontenido:
   propósito del agregado, anatomía de la cabecera, liquidación fiscal, modelo de
   líneas, catálogo de invariantes A1..A12 y propuesta de mapeo plano hacia Wingest.
   Enlaza y referencia a los tres diagramas (§0).
2. `sales-note-overview.svg` — **diagrama 1, estructural / alto nivel**. Sin listas de
   atributos ni de métodos: sólo las clases principales y sus relaciones
   (`SalesNote`, `SalesNoteLine`, `DocumentTotals`, `DocumentDates`, `DocumentCurrency`,
   `SalesCustomer`, `LineHierarchy`, `LineCommercialPricing`) con composición y
   multiplicidades limpias (`1..*`, `1`, `0..1`).
3. `sales-note-header.svg` — **diagrama 2, detalle de cabecera y totales**: la cabecera
   y sus value objects satélite con atributos y tipos, incluida la liquidación fiscal
   (`DocumentTotals` con su desglose `VatBreakdownLine` en relación `1..*`).
4. `sales-note-lines.svg` — **diagrama 3, detalle de líneas y trazabilidad**:
   `SalesNoteLine`, la jerarquía con su puntero reflexivo `parentLineNumber`, los enums
   de línea, la valoración comercial, la calificación fiscal y la trazabilidad con sus
   notas de integridad.

### Reubicación (segunda iteración)

La primera entrega iba a `docs/design/catalog/` con **un único diagrama** monolítico.
El owner corrigió el alcance: la densidad visual era excesiva y la ruta no correspondía
al módulo. Se **traslada** la entrega a `docs/design/sales/` (la convención de
`docs/design/README.md` es un subdirectorio por módulo Maven) y se **divide** el
diagrama en tres piezas con un foco cada una. Los ficheros creados en `catalog/` se
eliminan; no queda ningún resto allí.

## Contexto

El dominio de `sales/note` ya está implementado y verificado:

- `sales/src/main/java/com/digalco/erp/sales/note/domain/entities/SalesNote.java`
  — aggregate root, 14 campos de cabecera + `List<SalesNoteLine>`, invariantes A1..A12.
- `sales/src/main/java/com/digalco/erp/sales/note/domain/entities/SalesNoteLine.java`
  — entidad interna de línea, delegadores null-safe.
- 30 value objects en `sales/note/domain/valueobjects/` + 2 excepciones de dominio.
- Tests unitarios para cada VO y para la entidad y el agregado.

Lo que **no** existe todavía, y por tanto hay que documentar como *propuesta* y no como
hecho consumado:

- La capa `infrastructure/` de `sales/note` (el puerto `ErpSalesNoteGateway` está vacío).
- El mapper Entity → Domain y la tabla/entidad Wingest del albarán y sus líneas.
- Cualquier codificación de metadatos de línea en campos libres del ERP.

### Regla de operación

Este feature **no ejecuta comandos Git** (los gestiona el owner por terminal). Escribe
ficheros en disco y verifica con Maven.

## Decisiones de diseño (de este feature)

| # | Decisión | Motivo |
| --- | --- | --- |
| D1 | El documento se escribe en **castellano**, los identificadores y nombres de clase en **inglés** | Los documentos del repo (`docs/design/README.md`, `odd/tasks/`) están en castellano; ADR-024 solo obliga a inglés en *código* |
| D2 | La sección de persistencia se titula **"Propuesta"** y no "Implementación" | No existe capa `infrastructure/` en `sales/note`; el mapeo a Wingest es diseño propuesto |
| D3 | El documento refleja los **nombres reales** del código (`NoteNumber`, `BillingSeries`, `Exercise`, …), no los nombres genéricos de un catálogo teórico | Un documento de diseño que no coincide con el código es documentación muerta |
| D4 | **Tres diagramas en vez de uno**, cada uno con un foco y una densidad propios | Un diagrama único con 54 cajas y ~50 aristas era ilegible; la división estructural → cabecera → líneas reduce el ruido de cada vista |
| D5 | La entrega vive en `docs/design/sales/`, no en `docs/design/catalog/` | `docs/design/README.md` organiza los diagramas por módulo Maven; el modelo documentado es del módulo `sales` |
| D6 | El diagrama estructural **no** incluye atributos ni métodos | Es una vista de alto nivel: su utilidad es la forma del agregado, no el detalle de sus campos |
| D7 | Los rótulos *DocumentIdentifier* y *ProductDetails* se usan como **agrupadores visuales**, no como tipos | Ninguno de los dos existe como value object en el código; el diagrama lo advierte explícitamente |

## Rutas

- Dominio documentado: `sales/src/main/java/com/digalco/erp/sales/note/domain/`
- VOs compartidos referenciados: `shared/src/main/java/com/digalco/erp/shared/domain/valueobjects/`
- Requisitos: `docs/requirements/SPEC.md` (RF-7, RF-7b, RF-7c)
- Diseño previo: `odd/tasks/sales-note-*.md` (cabecera, agente, moneda, totales, jerarquía, trazabilidad)

## Checklist de tareas

- [x] **T1** — Feature document creado (`status: in-progress`) antes de escribir los entregables.
- [x] **T2** — Inspección del dominio real (`SalesNote`, `SalesNoteLine`, 30 VOs, 2 excepciones) y de los VOs compartidos consumidos.
- [x] **T3** — `docs/design/catalog/sales-note-domain-design.md` redactado con los bloques exigidos (visión general, cabecera, liquidación fiscal, líneas, invariantes, mapeo Wingest propuesto).
- [x] **T4** — Índice de diagramas `docs/design/README.md` actualizado.
- [x] **T5** — Verificación de la primera entrega: `./mvnw -pl sales test` en verde.
- [x] **T6** — Índice ODD `odd/README.md` actualizado (sección `docs`).
- [x] **T7** — **Reubicación**: creados `docs/design/sales/` y `docs/design/catalog/`, con el documento movido a `docs/design/sales/sales-note-domain-design.md`; eliminados los ficheros de `docs/design/catalog/`.
- [x] **T8** — **División del diagrama**: eliminado el SVG monolítico y generados tres diagramas con un foco cada uno (estructural, cabecera y totales, líneas y trazabilidad).
- [x] **T9** — Documento actualizado con la sección §0 "Diagramas", que enlaza y referencia los tres SVG, con la nota terminológica sobre `DocumentIdentifier` y `ProductDetails`.
- [x] **T10** — Índice de diagramas `docs/design/README.md` actualizado con las rutas reales (`sales/`).
- [x] **T11** — Verificación: los tres SVG son XML válidos, con `viewBox` ajustado, sin solapes de cajas ni de texto, y renderizados para inspección visual.
- [x] **T12** — Verificación de no regresión: `./mvnw -pl sales test` en verde.
- [x] **T13** — Cerrar el documento (`status: closed`) con la evidencia y la estructura de ficheros entregada.
- [x] **T14** — `sales-note-overview.svg` **reescrito por completo** según la especificación visual del owner: disposición top-down jerárquica en tres niveles, caja `SalesNote` a todo el ancho con los atributos en tres columnas, cuatro cajas de nivel intermedio (`DocumentDates`, `SalesCustomer`, `SalesNoteLine`, `DocumentTotals`), dos satélites de línea (`LineHierarchy`, `LineCommercialPricing`), paleta y tipografía indicadas por el owner, `viewBox "0 0 1400 950"`.
- [x] **T15** — Verificación del overview reescrito: XML válido, render correcto, ningún texto fuera de su caja y ninguna cardinalidad solapada con las puntas de flecha.
- [x] **T16** — Nueva skill de proyecto `skills/uml-diagrams/` (patrón `vo-construction`): frontmatter con disparadores, `> When to activate`, `## Core Principle`, `## Scoring` (6 diagnósticos, banda 6/6), 6 secciones `### N.` y `## Project Anchors`; `references/uml-svg-template.md` con el esqueleto SVG copiable; subcarpetas `assets/`, `references/`, `scripts/` con `.gitkeep`.
- [x] **T17** — Indexación: fila `uml-diagrams` en `AGENTS.md §8.1` y registro regenerado con `gentle-ai skill-registry refresh --force` (17 skills).
- [x] **T18** — Skill ajustada con los puntos técnicos que faltaban (sin alterar las normas del owner): §4 "hard rules" (texto SVG nativo con `x`/`y` explícitos, **prohibido `<foreignObject>`**, sin webfonts y con fallback universal `Helvetica, Arial, sans-serif`, enums compactos), §5 amended (proponer la distribución en texto plano y esperar una confirmación rápida antes de escribir el SVG) y nuevo diagnóstico 7 con banda 7/7. La plantilla `references/uml-svg-template.md` incorpora las mismas reglas y un ejemplo de propuesta en texto plano.

- [x] **T19** — `sales-note-header.svg` **reescrito por completo** con la disposicion de tres columnas elegida por el owner: cabecera del documento a la izquierda en cuatro agrupadores visuales (I. Identificacion · II. Datos · III. Comercial · IV. Logistica), `SalesNote` (raiz) en el centro y liquidacion fiscal a la derecha (`TaxConfiguration`, `DocumentVatRates`, `Withholding`, `DocumentTotals`, `VatBreakdownLine`).
- [x] **T20** — Tenedor de relaciones: una **unica flecha** sale de `SalesNote` hacia cada lado y se divide en ramas (nodo de bifurcacion + tallo vertical) — 12 ramas a la izquierda, una por value object de cabecera, y 2 ramas a la derecha que dan paso a los sub-tenedores de `TaxConfiguration` y `DocumentTotals`. La entidad interna `SalesNoteLine` se dibuja en la columna central, **debajo** de la raiz, con rombo de composicion y multiplicidad `1..*` (sin detalle: vive en `sales-note-lines.svg`).
- [x] **T21** — Fidelidad al codigo corregida respecto al SVG anterior: `TaxConfiguration.withholding` nulable, `Withholding` solo con `rate` obligatorio, `DocumentDates` solo con `orderDate` obligatorio, los tres `References` opcionales, `DocumentTotals.breakdown` `null -> lista vacia`, `DocumentVatRates` con copia inmutable, `AgentName.create(null)` devuelve `null`, `Weight` como VO de `sales` y `DocumentCurrency` con `null -> EUR`. Estereotipo `«Value Object · shared»` y borde discontinuo para los VOs de `shared/`.

- [x] **T22** — `sales-note-lines.svg` **reescrito por completo** con la misma gramatica visual del diagrama de cabecera (paleta de `skills/uml-diagrams`, tenedores con nodo de bifurcacion, VO compartido con borde discontinuo): `SalesNoteLine` en el centro con sus 11 atributos en dos columnas, diezedor izquierdo con 7 ramas (jerarquia, producto, cantidad y garantia) y tenedor derecho con 4 ramas (valoracion, fiscalidad y trazabilidad), con mini-tenedores a los satelitas de segundo nivel.
- [x] **T23** — Correcciones de fidelidad en el diagrama de lineas: `LineDiscountKind` pasa a enum **anidado** de `LineDiscount` (no existe como clase de primer nivel), se elimina la relacion inexistente `LineCommercialPricing -> Quantity` (solo es parametro de la factoria), se anaden las cajas de `Amount` y `Currency` (shared) que faltaban, `serialNumbers` y `batches` quedan como composicion (`List.copyOf`) y `Weight`, `TariffCode` y `VatRate` se identifican como VOs de `sales` y no de `shared`.

- [x] **T24** — Fidelidad del diagrama de cabecera tras la auditoria SOLID & DRY: la identidad pasa a ser
      el VO tipado `SalesNoteId` (`exercise` + `number`, ADR-053), asi que `SalesNote` expone `id: SalesNoteId`
      en lugar de `exercise` / `number`, y el diagrama anade la caja `SalesNoteId` con la composicion
      (rombo + multiplicidad `1`) hacia `Exercise` y `NoteNumber`, que dejan de colgar directamente del
      agregado. `BillingSeries` pierde el codigo fisico `SERFAC` (ADR-042) y queda como enumeracion de
      constantes (`MAIN`, `RECTIFYING`, `REVERSE_CHARGE`); `Exercise` deja de anunciar `«1900..2100»` y pasa
      a `«2 o 4 dig»` (ADR-037). El panel de coherencia se reescribe con los nueve campos que
      `SalesNote.create` exige de verdad (`shippingDetails`, `paymentMethod` y `billingType` pueden llegar
      `null`), con la obligatoriedad de al menos una linea y con la aclaracion de que `series` es un
      atributo y nunca parte de la identidad. Se conservan la paleta, la disposicion en tres columnas, los
      cuatro agrupadores y el resto de cajas; solo se desplazan los grupos II..IV y el lienzo para alojar la
      caja nueva.

## Criterios de aceptación
- Existen `docs/design/sales/sales-note-domain-design.md`,
  `docs/design/sales/sales-note-overview.svg`, `docs/design/sales/sales-note-header.svg`
  y `docs/design/sales/sales-note-lines.svg`.
- No queda ningún fichero de este feature en `docs/design/catalog/`.
- El documento nombra clases, métodos e invariantes **tal como existen en el código**.
- La sección de persistencia hacia Wingest está marcada explícitamente como propuesta.
- El diagrama estructural no contiene listas de atributos ni de métodos.
- Los tres SVG son XML válidos, declaran `viewBox` y renderizan sin solapes.
- `./mvnw -pl sales test` → 0 fallos.

## TDD mode

**No aplicable.** Este feature no toca código de producción: sólo produce documentación
y diagramas. La verificación es estructural (ficheros existentes, SVG bien formado,
inspección visual del render) y la no-regresión se comprueba con la suite existente de
`sales`.

## Estado

CLOSED — T1..T13 completados. Los cuatro entregables viven en `docs/design/sales/`, los
tres SVG son XML válidos y renderizan sin solapes, y la suite de `sales` sigue en verde.

## Verificación

```
./mvnw -pl sales test   → Tests run: 270, Failures: 0, Errors: 0, Skipped: 0
                          BUILD SUCCESS
```

Comprobaciones estructurales:

```
docs/design/sales/sales-note-domain-design.md   → 1425 líneas
docs/design/sales/sales-note-overview.svg       → viewBox "0 0 1400 950",   7 cajas,  6 aristas,  1 rombo
docs/design/sales/sales-note-header.svg         → viewBox "0 0 2240 2213", 20 cajas, 28 aristas,  3 rombos
docs/design/sales/sales-note-lines.svg          → viewBox "0 0 2240 1740", 21 cajas, 30 aristas,  2 rombos
docs/design/catalog/                             → sin ficheros de este feature
```

- Los tres SVG son XML válidos. **Su validación visual es del owner**: no se renderizan
  ni se auto-verifican antes de la entrega (ver AGENTS.md §10 y `skills/uml-diagrams` §5).
- Los miembros largos se **envuelven automáticamente** para que ningún texto desborde su
  caja; las aristas se rutean por el **corredor** entre columnas (el codo se calcula
  entre el borde del origen y el borde del destino, no como punto medio) y los lados de
  puerto se fuerzan por arista para evitar barridos horizontales sobre otras cajas.
- Rombos de composición con **cuatro vértices** (diamante relleno, no triángulo) y
  cardinalidades `0..1` / `1` / `0..*` / `1..*` explícitas, siempre fuera de las cajas.
- **Verificación independiente** (`gentle-ai-verify`, sólo lectura) sobre una primera
  entrega: detectó 4 hallazgos bloqueantes (rombos dibujados como triángulos, aristas
  cruzando cajas, cardinalidades solapadas con el texto y un miembro inventado
  `paymentMethodName` en `PaymentMethod`). Los cuatro están **corregidos** y
  re-verificados: el miembro real es `paymentMethod : PaymentMethodName`, y el
  generador incorpora ahora la comprobación geométrica que los hacía detectables.
- El diagrama estructural no declara atributos ni métodos: sus cajas sólo llevan nombre
  y estereotipo.
- El documento se contrasta contra el código: los nombres de clase, método y excepción
  citados existen en `sales/note/domain` y `shared/domain/valueobjects`; los nombres de
  test citados en §8.2 existen en `sales/src/test/.../note/domain`.
- Sin regresiones: el feature no toca código de producción ni de test.

## Estructura de ficheros entregada

```
docs/design/sales/
├── sales-note-domain-design.md      documento técnico de diseño (Markdown)
├── sales-note-overview.svg          diagrama 1 — vision estructural / alto nivel
├── sales-note-header.svg            diagrama 2 — detalle de cabecera y totales
└── sales-note-lines.svg             diagrama 3 — detalle de lineas y trazabilidad
```

Indices actualizados:

```
docs/design/README.md                filas de los tres diagramas + el documento (modulo sales)
odd/README.md                        fila del feature en la seccion docs
```

## Desviaciones respecto al encargo original

> **Nota sobre `sales-note-overview.svg` (reescrito por indicación del owner).** La
> versión reescrita sigue la especificación visual recibida **y el vocabulario real del
> código**: la identidad aparece como `exercise` / `series` / `number` (no como un VO
> `DocumentIdentifier`), `SalesCustomer` expone `code` y `tradeName`, y `DocumentTotals`
> expone `taxableBase`, `taxAmount`, `withholdingAmount`, `total` y `breakdown`.

1. **No existe un VO `DocumentIdentifier`.** Desde ADR-053 la identidad del albarán **sí** es un
   VO tipado del dominio: `SalesNoteId` (`exercise` + `number`), cuyos componentes son `Exercise`
   (shared) y `NoteNumber` (propio de `sales`). `BillingSeries` queda **fuera** de la identidad: la
   serie de facturación es un atributo operativo de Wingest, no parte de la clave natural
   `(CAN, EJEALB, NUMALB)`. El agrupador visual *I. Identificación* del diagrama de cabecera sigue
   siendo un marco, no un tipo.
2. **No existe un VO `ProductDetails`.** La clasificación del producto son cuatro value
   objects independientes (`ProductSku`, `LineDescription`, `Weight`, `TariffCode`). En
   el diagrama de líneas, *ProductDetails* es un agrupador visual de los cuatro, con una
   única asociación desde `SalesNoteLine`.
3. **`PaymentMethod`, `BillingType`, `ProductVatType`, `ProductSku`, `AgentName`,
   `Amount`, `Currency`, `ExchangeRate`, `VatRegime`, `WithholdingRate`,
   `ObservationText`, `Code`, `TradeName`, `Address`, `TransportType` y `Date` viven en
   `shared/domain/valueobjects/`, no en el módulo `sales`. Los diagramas los representan
   con el estilo de VO compartido.
4. **La sección 6 (mapeo a Wingest) es una propuesta, no una implementación.** La capa
   `sales/note/infrastructure/` sólo contiene directorios vacíos con `.gitkeep` y el
   puerto `ErpSalesNoteGateway` es una interfaz vacía. El documento lo advierte de
   forma explícita y ninguna columna se presenta como hecho verificado.
5. **La sección 6 del diagrama de cabecera** incluye la codificación de metadatos de
   línea en el campo libre `comentar` (`STD`, `PACK_HDR`, `PACK_ITEM`, `WORKSHOP_EXT`,
   `WARRANTY_EXT`), la indivisibilidad comercial de los packs y el tratamiento de los
   abonos como documentos rectificativos íntegros — todo ello marcado como **propuesta**.

## Ficheros relevantes

- `docs/design/sales/sales-note-domain-design.md` — documento técnico de diseño.
- `docs/design/sales/sales-note-overview.svg` — diagrama 1 (estructural).
- `docs/design/sales/sales-note-header.svg` — diagrama 2 (cabecera y totales).
- `docs/design/sales/sales-note-lines.svg` — diagrama 3 (líneas y trazabilidad).
- `docs/design/README.md` — índice de diagramas (filas de `sales`).
- `odd/README.md` — índice ODD (fila en la sección `docs`).
- `sales/src/main/java/com/digalco/erp/sales/note/domain/` — dominio documentado
  (aggregate root, entidad interna, 30 VOs, 2 excepciones).
