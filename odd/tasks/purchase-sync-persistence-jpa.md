---
id: purchase-sync-persistence-jpa
module: purchase
title: "Especificación técnica de la persistencia JPA del albarán de compra: albfaccp/albfaclp, guard de facturación, contadores y series"
status: closed
updated: 2026-11-07
rf: RF-8
---

# Feature: purchase-sync-persistence-jpa

> **Documento:** especificación técnica de la capa de persistencia JPA del albarán de compra
> (`albfaccp` / `albfaclp`) del ERP Externo.
> **Feature document de seguimiento (tareas):**
> [`purchase-sync-infrastructure-jpa`](purchase-sync-infrastructure-jpa.md).
> **DDL físico de referencia:**
> `test-support/src/main/resources/seed/schema-purchase.sql` (copiado sin cambios a
> `purchase/src/test/resources/ddl/albfaccp.sql` y `albfaclp.sql`).

## Objective

Registrar, con la evidencia del código y de los tests, las **decisiones técnicas de la
persistencia** del albarán de compra (RF-8), que son las que gobiernan qué puede y qué no puede
escribirse en Wingest:

1. El **guard de facturación** previo a la escritura: la condición exacta que declara un albarán
   como facturado.
2. La **asignación técnica de los contadores**: el correlativo de compra y la numeración de línea.
3. La **serie de facturación** que el puente escribe por defecto.
4. La **forma plana de las líneas**, sin jerarquías ni columna de comentarios.
5. La **normalización del ejercicio fiscal** al formato de dos dígitos con que Wingest lo almacena.

El documento no describe trabajo pendiente: describe lo que el código **hace hoy** y por qué.

## Problem

El módulo `purchase` nació con el dominio (`purchase-sync-usecase-ports`) y sin capa de
infraestructura: no había entidad, ni repositorio, ni gateway, ni un solo test que comprobara que
el mapeo JPA encaja con el esquema físico de Wingest. Los módulos hermanos ya habían resuelto
esa frontera, y sus reglas no son casualidad: son restricciones del ERP Externo.

Escribir contra `albfaccp` / `albfaclp` sin esas reglas produce tres clases de defecto:

- **Falso positivo de facturación.** `albfaccp` tiene una columna `FACTURAT bit` que *parece* la
  señal de "facturado" y no lo es: el puente nunca la escribe. Consultarla daría un 409 sobre
  notas no facturadas o, peor, dejaría pasar notas facturadas.
- **Contadores de la familia equivocada.** `newcontador` mezcla dos familias (ADR-026): los
  contadores de dominio (`NUMALBPRO`) sólo se **avanzan** y los identificadores técnicos
  (`IDCOMPRA`, `IDLINEA`) se **asignan**. Confundirlas genera colisiones de número o numeraciones
  de línea duplicadas.
- **Normalización del ejercicio en el sitio equivocado.** `EJEALB` es `numeric(2,0)`: escribir
  `2026` no es un error de compilación en Java, es un dato corrupto en Wingest.

## Why

Estas decisiones no son preferencias de estilo: cada una está **fijada por el esquema físico** o
por una regla de negocio del ERP Externo. Documentarlas en un solo sitio evita tres cosas:

- Que el próximo que escriba un mapper de Wingest las redescubra cometiendo errores.
- Que la tabla de "columnas mapeadas" y la de "columnas reales" diverjan sin que nadie lo note.
- Que un revisor pregunte "¿por qué `FACTURAT` no se consulta?" y no encuentre la respuesta.

## Scope

### In

- La regla de facturación previa (`albfaccp.NUMFAC > 0`) y los dos puntos donde se aplica.
- La asignación de `idcompra`, el avance de `NUMALBPRO` y la reserva en bloque de `IDLINEA`.
- El valor por defecto de `SERFAC` y sus consecuencias.
- La forma plana de `albfaclp` y el destino de la descripción (`DESMOD`).
- La normalización del ejercicio y su punto único de conversión.
- El mapa de columnas mapeadas de la cabecera y de la línea, contrastado con el DDL real.

### Out

- El **contrato HTTP** y el cableado en `app/` (RF-8b), que no forman parte de la persistencia.
- El **ADR propio del módulo `purchase`**: estas decisiones están hoy en un feature document; su
  promoción a ADR es una tarea pendiente (ver "Next step").
- El **DDL real de las tablas de referencia** (`proveedo`, `serfac`, `articulo`) y los IT contra
  SQL Server real, que requieren Docker.
- La **jerarquía de líneas** (packs, ampliaciones): el dominio de compra no la tiene.

## Constraints

- **Java 25, Spring Boot 4.1, sin Lombok, sin Javadoc** (AGENTS.md §1, §3).
- **ADR-024**: identificadores, comentarios y tests en inglés; el español queda para los mensajes
  de cara a Datom y para la documentación.
- **ADR-025**: un albarán está facturado **si y sólo si `NUMFAC > 0`**. `IDVENTA` / `IDCOMPRA`
  nunca son señal de facturación.
- **ADR-026**: dos familias de contadores en `newcontador`. Los contadores de dominio
  (`NUMALBCLI`, `NUMALBPRO`, `CODCLI`, `CODPRO`) sólo se **avanzan** (`ensureAndAdvance`); los
  identificadores técnicos (`IDVENTA`, `IDCOMPRA`, `IDENVLIN`, `ACUENREL`, `IDLINEA`) se **asignan**
  (`nextValue` / `next*`). Nunca se mezclan en un camino de escritura.
- **ADR-029**: `IDLINEA` se reserva en **bloque atómico** (`+N` en un único `UPDATE`) y las líneas
  se reconcilian por `NUMLIN`, no se borran en bloque.
- **ADR-037**: el ejercicio se escribe con dos dígitos; la conversión tiene **un único punto** por
  módulo y ADR-037 §2.4 prohíbe expresamente el helper compartido.
- **ADR-012**: la escritura es `save(entity)` sobre clave natural (UPSERT); sin `@Version`, sin
  `@Lock`.
- **Skill `tdd-strict`**: un test por comportamiento, RED → GREEN → REFACTOR.

## Design decisions

| # | Decisión | Razonamiento |
|---|---|---|
| D1 | El albarán de compra está facturado **si y sólo si `albfaccp.NUMFAC > 0`** | Regla de negocio del ERP Externo, fijada por ADR-025 para el albarán de venta y sin excepción para el de compra: `NUMFAC` es el número de factura que cuelga de la fila. `EJEFAC` se proyecta pero no decide. |
| D2 | `FACTURAT` **no se mapea ni se consulta** | Existe en el DDL (`albfaccp.sql:20`) pero es una bandera redundante que mantiene Wingest. El puente nunca la escribe, luego nunca puede ser la señal; mapearla además exigiría un tipo de columna que el slice JPA no necesita. |
| D3 | El estado de facturación se lee de la **cabecera**, por la clave natural `(CAN, EJEALB, NUMALB)` | `albfaclp.NUMFAC` también existe, pero es la referencia de factura **de la línea**: la señal del documento es la de su cabecera. La clave natural excluye la serie, que es un atributo de la fila y no parte de su identidad. |
| D4 | El guard se aplica en **dos puntos**: el pre-persist de la aplicación y la relectura defensiva del camino de escritura | El primero produce el 409 con el modelo de error `Result` (`PurchaseNoteSyncError.AlreadyInvoiced`). El segundo cubre la ventana entre la comprobación y la escritura: si la fila ya está facturada, el adaptador **no escribe nada** y lanza `PurchaseNoteAlreadyInvoicedException`. |
| D5 | `albfaccp.idcompra` se asigna con `nextPurchaseId(user)` | `IDCOMPRA` es un identificador técnico interno de Wingest → familia B de ADR-026: se **asigna** con un `+1` atómico sobre `newcontador` (`("ZZ", 99, "IDCOMPRA")`). El puente lo escribe, Datom no lo envía. |
| D6 | `NUMALBPRO` se avanza con `advancePurchaseNote(eje, num, user)` | Es un contador de **dominio** propiedad de Datom → familia A de ADR-026: sólo se adelanta si el número candidato es estrictamente mayor. La clave es `("B", <ejercicio de 2 dígitos>, "NUMALBPRO")`. |
| D7 | `IDLINEA` se reserva en **un bloque** con `nextLineIds(user, n)` | ADR-029: una única escritura atómica `+N` para todas las líneas nuevas, en lugar de una escritura por línea. El narrowing `Long` → `int` ocurre en el adaptador (`Math::toIntExact`), que es quien conoce el tipo de la columna. |
| D8 | Los contadores se consumen **antes** de construir la cabecera | El avance es un `UPDATE` masivo con `flushAutomatically` / `clearAutomatically`: nada puede estar pendiente en el contexto de persistencia cuando se ejecuta. En la rama de actualización **no** se consume ningún contador de cabecera: `idcompra` y el número pertenecen a la fila persistida. |
| D9 | `SERFAC` se escribe **fijado a `1`** (serie principal) | La cabecera de compra todavía no tiene una VO de serie. El valor `1` es el de la serie principal en Wingest (`BillingSeriesColumnTranslator.MAIN` en `sales`) y es el único que satisface la FK `(CAN,EJEALB,SERFAC) → serfac(CAN,EJE,CODSER)` sin un catálogo de series propio. |
| D10 | La serie **no** forma parte de la identidad de la fila | La PK es `(CAN, EJEALB, NUMALB)`, igual que en `albfacca`: la serie es un atributo operativo de la fila, no su identidad (ADR-036 §2.6, ADR-039). |
| D11 | Las líneas de compra son **planas**: sin jerarquía y sin columna `COMENTAR` | `albfaclp` **no tiene** columna `COMENTAR` (0 ocurrencias en el DDL real), así que el sobretenvelope JSON de jerarquía de ADR-034 no tiene soporte físico en la línea de compra. El dominio tampoco lo tiene: `PurchaseNoteLine` es plana. |
| D12 | La descripción de la línea va a `DESMOD varchar(100)`, truncada | Es la columna de descripción de `albfaclp`. La truncación al límite de la columna es silenciosa y deriva (skill `truncation-policy`): el corte es un dato derivado, no un campo de ida y vuelta que deba dar 422. |
| D13 | La normalización del ejercicio es `value % 100` en **el mapper del módulo**, no en `shared/` | ADR-037 §2.4: *"cada módulo es el dueño de la forma física de sus tablas"*, y §4 anticipa textualmente que el módulo de compras tendría la suya. `shared/` no puede importar `sales`, y la regla es una convención de forma física, no un concepto de negocio compartido. |
| D14 | El VO `Exercise` de `shared/` **no** normaliza | Acepta dos o cuatro dígitos y guarda el valor **verbatim**: el dominio conserva lo que pidió Datom y la conversión ocurre en cada lectura y cada escritura. Un VO que normalizaría impediría distinguir "26" de "2026" en el read path. |

## Decisión 1 — Guard de facturación previo

### Regla

```
albarán de compra facturado  ⟺  albfaccp.NUMFAC > 0
```

### Dónde vive

| Pieza | Ubicación | Papel |
|---|---|---|
| Proyección | `purchase/.../wingest/repository/PurchaseNoteBillingStatus.java:11-15` | `record PurchaseNoteBillingStatus(Integer invoiceNumber, Integer invoiceYear, BigDecimal total)` con `invoiced()` → `invoiceNumber != null && invoiceNumber > 0` |
| Consulta | `purchase/.../wingest/repository/WingestPurchaseNoteJpaRepository.java:18-22` | Proyección JPQL sobre la clave natural: `e.billing.numfac, e.billing.ejefac, e.totals.totfac` filtrada por `e.id.can`, `e.id.ejealb`, `e.id.numalb` |
| Guard 409 | `purchase/.../wingest/gateway/WingestPurchaseNoteGateway.java:55-64` | `isAlreadyInvoiced(PurchaseNoteId)`: una fila ausente **no** es un albarán facturado |
| Relectura defensiva | `purchase/.../wingest/gateway/WingestPurchaseNoteGateway.java:101-104` | Sobre la fila cargada en la rama de actualización: `numfac > 0` → `PurchaseNoteAlreadyInvoicedException`, sin escribir nada |

### Por qué `FACTURAT` no se consulta

`FACTURAT bit DEFAULT 0 NOT NULL` **existe** en el DDL real (`purchase/src/test/resources/ddl/albfaccp.sql:20`,
`test-support/src/main/resources/seed/schema-purchase.sql:15`). Y sin embargo:

```
grep -rn "FACTURAT" purchase/src/   →  0 resultados en Java
```

Tres razones para dejarlo fuera:

1. **Es una bandera que mantiene Wingest, no un dato que envíe el bridge.** El puente no la
   escribe nunca, así que su valor en una fila escrita por nosotros es siempre el `DEFAULT 0`.
   Un guard basado en ella sólo funcionaría por casualidad, y fallaría en el caso que importa:
   una nota facturada **en Wingest** por otro actor.
2. **La señal que sí distingue los dos estados es `NUMFAC`.** `NUMFAC = 0` significa "sin factura";
   `NUMFAC > 0` significa "con número de factura". Es exactamente la regla de ADR-025.
3. **ADR-025 ya cerró el caso**: mapeo de `FACTURAT` → "no". Nota de honestidad: el motivo que
   entonces se escribió ("no existe en el DDL real de `albfacca`") **está desactualizado** — la
   columna sí existe en `albfacca` y en `albfaccp`. La *decisión* no cambia: el criterio correcto
   es que el puente no escribe esa columna, y por eso no puede ser la señal. La premisa del ADR
   debería corregirse en su próxima revisión.

### Qué no decide

- `EJEFAC` — se proyecta (para contexto) pero no participa en la condición.
- `idcompra` (el `IDCOMPRA` de la cabecera) — **nunca** es señal de facturación (ADR-025 §2.6,
  el mismo principio que `IDVENTA` en `sales`).
- `albfaclp.NUMFAC` — referencia de factura **de la línea**, no del documento.

## Decisión 2 — Asignación técnica de contadores

`newcontador` mezcla dos familias (ADR-026) y la compra consume **una de cada**:

| Contador | Familia ADR-026 | API del servicio | Clave `newcontador` | Efecto | Columna de destino |
|---|---|---|---|---|---|
| `IDCOMPRA` | B — técnico de Wingest | `nextPurchaseId("TML")` | `("ZZ", 99, "IDCOMPRA")` | `+1` atómico | `albfaccp.idcompra` |
| `NUMALBPRO` | A — dominio de Datom | `advancePurchaseNote(eje, num, "TML")` | `("B", <2 dígitos>, "NUMALBPRO")` | avanza sólo si es mayor | — (no es una columna) |
| `IDLINEA` | B — técnico de Wingest | `nextLineIds("TML", n)` | `("ZZ", 99, "IDLINEA")` | `+N` en un único `UPDATE` | `albfaclp.IDLINEA` |

### Reglas de uso

- **La familia A nunca se genera.** El puente no inventa un número de albarán: adelanta el contador
  al número que envía Datom, y sólo si es mayor. La numeración de albaranes de compra la posee
  Datom.
- **La familia B se asigna siempre.** Ni `IDCOMPRA` ni `IDLINEA` los envía nadie: el puente los
  reparte con una operación atómica cada uno, de modo que dos asignaciones simultáneas no puedan
  compartir valor.
- **El orden importa.** Los contadores se consumen **antes** de construir la cabecera: el avance es
  un `UPDATE` masivo con `flushAutomatically` / `clearAutomatically`, y nada puede estar pendiente
  en el contexto de persistencia cuando se ejecuta (`WingestPurchaseNoteGateway.java:81-98`).
- **La actualización no consume contadores de cabecera.** En la rama de actualización se reserva
  `IDLINEA` **sólo para las líneas añadidas**; `idcompra` y `NUMALBPRO` pertenecen a la fila
  persistida y no se tocan (`WingestPurchaseNoteGateway.java:100-116`).
- **El narrowing es explícito.** `nextLineIds` devuelve `List<Long>` (el contador es
  `numeric(19,0)`) y la columna `IDLINEA` es `int`: el adaptador estrecha con `Math::toIntExact`,
  que falla en voz alta ante un contador corrupto en lugar de truncar en silencio
  (`WingestPurchaseNoteGateway.java:190-194`).

## Decisión 3 — Series: `SERFAC` fijado a `1`

- **Columna:** `albfaccp.SERFAC numeric(2,0) DEFAULT 0 NOT NULL`.
- **FK:** `(CAN, EJEALB, SERFAC) → serfac(CAN, EJE, CODSER)`. El canal y el ejercicio de la fila
  deben existir en el catálogo de series.
- **Valor escrito:** `1`, la serie principal, por `PurchaseNoteDefaults.SERFAC_MAIN`
  (`mapper/PurchaseNoteDefaults.java:18`), escrito en
  `mapper/identification/PurchaseNoteIdentificationMapper.java:28`.
- **No es identidad:** la PK de `albfaccp` es `(CAN, EJEALB, NUMALB)`. La serie es un atributo
  operativo de la fila (ADR-036 §2.6, ADR-039) y por eso el guard de facturación y la búsqueda
  por clave natural **no** la filtran.

**Por qué `1` y no otra cosa:** el módulo de compra todavía no tiene una VO de serie en su
dominio. El valor `1` es el que `sales` usa para `BillingSeries.MAIN`
(`sales/.../mapper/billing/BillingSeriesColumnTranslator.java`), y es el único que el bridge puede
escribir sin un catálogo de series propio. Cuando la compra necesite series rectificativas o de
autofacturación, el valor debe pasar a ser el resultado de un traductor propio (el patrón de
ADR-042: el token semántico en el dominio, el código físico en el traductor de infraestructura).

## Decisión 4 — Líneas planas, sin jerarquías ni `COMENTAR`

### El hecho físico

```
grep -c "COMENTAR" purchase/src/test/resources/ddl/albfaclp.sql   →  0
```

`albfaclp` **no tiene** columna de comentarios. En `albfacli` (venta) sí la hay, y es donde ADR-034
encapsula la jerarquía de packs y ampliaciones como un sobretenvelope JSON. En compra ese soporte
físico **no existe**.

### Consecuencias

- El dominio de compra es coherente con el esquema: `PurchaseNoteLine` es plana
  (`lineNumber`, `productCode`, `quantity`, `unitPrice`, `taxableAmount`, `description`). No hay
  `LineRole`, ni línea padre, ni componente principal.
- **No hay envelope que codificar ni decodificar**: nada que escribir en una columna que no existe.
- **La descripción va a `DESMOD varchar(100)`**, truncada al límite de la columna con
  `MappingUtils.truncate` (`mapper/line/PurchaseNoteLineItemMapper.java:22`,
  `PurchaseNoteDefaults.DESMOD_MAX = 100`). Es un campo derivado: el corte no invalida el
  albarán, a diferencia de los campos de ida y vuelta (CIF, IBAN), que sí darían 422.
- **La posición es la identidad de la línea.** `NUMLIN` es la clave con la que el adaptador
  reconcilia: la línea que sobrevive se **reescribe** conservando `IDRECNO` **e** `IDLINEA`, la
  que desaparece se borra por su propia identidad de fila, y la que se añade toma un
  `IDLINEA` recién reservado (ADR-029).

## Decisión 5 — Normalización del ejercicio fiscal

### Regla

```java
public static int toStoredExercise(Exercise exercise) {
    return exercise.value() % 100;
}
```

`purchase/.../wingest/mapper/identification/PurchaseNoteIdentificationMapper.java:35-37`.

### Por qué vive en el módulo y no en `shared/`

ADR-037 §2.4 lo exige de forma explícita: *"cada módulo es el dueño de la forma física de **sus**
tablas"*. El apartado §4 anticipa el caso de compras: *"El día que `purchasing` escriba albaranes de
compra, tendrá la suya, en su mapper."* La conversión no es un concepto de negocio compartido sino
la forma física de una columna concreta (`EJEALB numeric(2,0)` en `albfaccp` y `albfaclp`).

Hay exactamente **dos** sitios `% 100` en todo el repositorio: el de `sales` y el de `purchase`. El
tercero, `shared/.../counter/entity/NewContadorEntityId.java`, no es una excepción: es la forma
física de la columna `newcontador.EJE`, que es de otro módulo y de otro dueño.

### Dónde se aplica

| Punto | Ubicación |
|---|---|
| Escritura de `EJEALB` en la cabecera | `PurchaseNoteIdentificationMapper.toEntity` |
| Escritura de `EJEALB` en la línea | `PurchaseNoteLineIdentificationMapper.toEntity` |
| Lectura del estado de facturación | `WingestPurchaseNoteGateway.isAlreadyInvoiced` |
| Búsqueda de la fila por clave natural | `WingestPurchaseNoteGateway.save` (ambas ramas) |
| Lectura de las líneas por clave natural | `reconcileLines` y `verifyReconciledLines` |

**Toda** lectura y **toda** escritura del albarán pasa por la conversión. Un ejercicio de cuatro
dígitos (`2026`) se guarda como `26` y se busca como `26`; uno de dos dígitos (`26`) se guarda y se
busca igual.

### El dominio no normaliza

`shared/.../fiscal/Exercise.java` acepta dos o cuatro dígitos y guarda el valor **verbatim**
(`create` valida el rango; el constructor canónico no normaliza). El read path usa el constructor
de evasión `new Exercise(raw)`, porque una fila heredada puede traer un ejercicio fuera del rango
validado y la rehidratación no debe fallar por eso (ADR-007).

## Column map (as implemented)

### Cabecera `albfaccp` — 16 columnas mapeadas

PK `(CAN, EJEALB, NUMALB)`; `IDRECNO int IDENTITY` **fuera** de la PK y **no** mapeado.

| Columna | Tipo físico | Java | Origen del valor |
|---|---|---|---|
| `CAN` | `char(2)` | `String` | regla de integración `"B"` |
| `EJEALB` | `numeric(2,0)` | `Integer` | `toStoredExercise(exercise)` |
| `NUMALB` | `numeric(7,0)` | `Integer` | `note.id().number()` |
| `CODPRO` | `numeric(7,0)` | `Integer` | `note.providerCode().value()` — `Code(int)` de `shared` |
| `SERFAC` | `numeric(2,0)` | `Integer` | `PurchaseNoteDefaults.SERFAC_MAIN` (= `1`) |
| `EJEFAC` | `numeric(2,0)` | `Integer` | `0` — el puente nunca factura |
| `NUMFAC` | `numeric(7,0)` | `Integer` | `0` — **señal del guard** |
| `idcompra` | `numeric(18,0)` | `Long` | `nextPurchaseId()` |
| `CODUSU` | `char(4)` | `String` | constante `"TML"` |
| `COMUNICA` | `char(1)` | `String` | constante `"0"` |
| `SEMANA` | `numeric(2,0)` | `Integer` | `0` |
| `FECALB` | `datetime` | `LocalDateTime` | `note.issueDate()` a inicio del día |
| `FECPED` | `datetime` | `LocalDateTime` | `note.issueDate()` a inicio del día |
| `FORPAG` | `char(2)` | `String` | `note.paymentMethodCode().value()` |
| `TOTFAC` | `numeric(19,6)` | `BigDecimal` | `note.totalAmount()` |
| `IMPBAS1` | `numeric(19,6)` | `BigDecimal` | `note.taxableBase()` |
| `IMPIVA1` | `numeric(19,6)` | `BigDecimal` | `note.vatAmount()` |

### Línea `albfaclp` — 16 columnas mapeadas

PK `IDRECNO int IDENTITY`; FK `(CAN,EJEALB,NUMALB) → albfaccp` con `ON DELETE CASCADE`.

| Columna | Tipo físico | Java | Origen del valor |
|---|---|---|---|
| `IDRECNO` | `int IDENTITY` | `Integer` | `@Id @GeneratedValue(IDENTITY)` — la asigna el servidor |
| `CAN` | `char(2)` | `String` | regla de integración `"B"` |
| `EJEALB` | `numeric(2,0)` | `Integer` | `toStoredExercise(exercise)` |
| `NUMALB` | `numeric(7,0)` | `Integer` | `note.id().number()` |
| `NUMLIN` | `int` | `Integer` | `line.lineNumber()` — clave de reconciliación |
| `IDLINEA` | `int` | `Integer` | bloque reservado por `nextLineIds()` |
| `CODART` | `char(20)` | `String` | `line.productCode()` — FK `articulo` |
| `DESMOD` | `varchar(100)` | `String` | `line.description()`, truncada a 100 |
| `CANPED` | `numeric(19,6)` | `BigDecimal` | `line.quantity()` |
| `CANSER` | `numeric(19,6)` | `BigDecimal` | `line.quantity()` |
| `CODALM` | `char(5)` | `String` | `""` — el dominio no transporta almacén |
| `PRE` | `numeric(19,6)` | `BigDecimal` | `line.unitPrice()` |
| `PRECOS` | `numeric(19,6)` | `BigDecimal` | `line.unitPrice()` |
| `SUBTOT` | `numeric(19,6)` | `BigDecimal` | `line.taxableAmount()` |
| `TANDTO` | `numeric(6,2)` | `BigDecimal` | `0` — el dominio no transporta descuento |
| `TIPIVAART` | `char(1)` | `String` | `""` — el dominio no transporta tipo de IVA |

### Columnas del DDL que el bridge **no** mapea

No es un descuido: `albfaccp` y `albfaclp` declaran muchas columnas `NOT NULL` con `DEFAULT`, y
**el servidor las rellena**. El puente mapea el subconjunto que necesita; el resto lo pone el
`DEFAULT` de la columna. El test de contrato DDL lo verifica en ambas direcciones: toda columna
**mapeada** existe en el DDL y coincide en tipo, longitud, precisión, escala y nulabilidad.

Entre las no mapeadas están `FACTURAT` (decisión D2) y `CODCLI` de la cabecera de compra (columna de
cliente en un albarán de compra, sin FK y con `DEFAULT 0`: Datom no la aporta todavía).

## Open risks

- **R-SER — la serie por defecto depende de un catálogo que no está en el repo.** `SERFAC = 1` sólo
  es válido si el catálogo `serfac` tiene la fila `(CAN='B', EJE=<ejercicio>, CODSER=1)`. Ni
  `serfac` ni `proveedo` tienen DDL en el repositorio, así que la FK no se puede validar en local.
  Un valor distinto, o una serie que el catálogo no tenga, produce un fallo de integridad en el
  INSERT, no un 422. Cierre: el DDL real de `serfac` y `proveedo`, y el seed correspondiente para
  los IT.
- **R-JER — la jerarquía de líneas no es representable en compra.** `albfaclp` no tiene `COMENTAR`.
  Hoy no es un hueco funcional (el dominio de compra es plano), pero cualquier requisito futuro de
  packs o ampliaciones necesita una columna nueva o una decisión explícita de que Wingest no las
  soporta en compra. Cierre: requisito de negocio + ADR.
- **R-DDL — las FK de referencia no son verificables localmente.** `CODPRO` → `proveedo(CODPRO)` y
  `CODART` → `articulo(CODART)`. `articulo` sí tiene seed (`seed/wingest-articulo.sql`); las otras
  dos no, y la infraestructura de IT sólo ejecuta `wingest-familia.sql` y `wingest-articulo.sql`.
  Cierre: seeds de `proveedo` y `serfac`, y un IT contra SQL Server real.
- **R-ADR — estas decisiones no están promovidas a ADR.** ADR-025, ADR-026, ADR-029 y ADR-037
  cubren el *qué*, pero no el *cómo de compra*: la tabla concreta, las columnas concretas y el
  contrato DDL de `albfaccp`/`albfaclp`. Cierre: ADR propio del módulo `purchase`.
- **R-READ — la rehidratación no está expuesta.** El puerto `ErpPurchaseNoteGateway.save` devuelve
  `void`, así que la persistencia no devuelve el estado rehidratado (ADR-035). Los lectores
  `toDomain*` existen y están probados a nivel de mapper, pero ningún camino de producción los
  consume todavía. Cierre: el contrato HTTP de RF-8b.

## Applicable checks

- `./mvnw clean test -pl purchase` — unitarios + slice (`@DataJpaTest` sobre H2, sin Docker).
- `./mvnw test` — reactor completo, para detectar el efecto en los módulos hermanos.
- `./mvnw -pl purchase verify` — añade los IT contra SQL Server real (requiere Docker).
- Guard de arquitectura: `purchase/.../architecture/ApplicationLayerDependencyTest`.
- Contrato DDL: `PurchaseNoteHeaderColumnContractTest` y `PurchaseNoteLineColumnContractTest`.

## Verification evidence

- **Guard de facturación.** `PurchaseNoteBillingStatus.invoiced()` es cierto con `NUMFAC > 0` y
  falso con `NUMFAC = 0`; `isAlreadyInvoiced` devuelve `false` para una fila ausente. El slice test
  sobre H2 comprueba que la proyección JPQL devuelve el estado real de la fila, y que una fila con
  `NUMFAC > 0` hace que `save` **no** escriba (la fila conserva su número de factura).
- **Contadores.** El test unitario verifica con `InOrder` que `nextPurchaseId("TML")` se llama
  antes que `advancePurchaseNote(26, 100, "TML")`, que el `idcompra` escrito es el valor devuelto,
  y que `nextLineIds("TML", n)` se invoca **una sola vez** con el número de líneas. En la rama de
  actualización, el test verifica que **no** se consume ningún contador de cabecera y que el
  bloque reservado cubre exactamente las líneas añadidas.
- **Serie.** El test unitario comprueba que la cabecera persistida lleva `SERFAC = 1`.
- **Líneas planas.** El slice test comprueba que las líneas se persisten con su `NUMLIN`, su
  `CODART`, su `DESMOD` y sus importes; y que en la actualización la línea que sobrevive conserva
  `IDRECNO` e `IDLINEA` mientras la añadida recibe un `IDLINEA` nuevo.
- **Ejercicio.** El test unitario verifica que la consulta se hace con el ejercicio de **dos
  dígitos** (`26`) y **nunca** con el de cuatro (`2026`); el slice test comprueba que la fila
  persistida guarda `EJEALB = 26` en cabecera y en líneas.
- **Contrato DDL.** `PurchaseNoteHeaderColumnContractTest` (5 tests) y
  `PurchaseNoteLineColumnContractTest` (4 tests): `missingColumns`, `nullabilityViolations` y
  `typeViolations` vacíos para ambas tablas; la PK de la entidad es la PK compuesta del DDL; la
  columna IDENTITY la asigna el servidor. El contrato **tiene dientes**: una mutación deliberada de
  `TOTFAC` a `precision=12, scale=3` produce la violación
  *"TOTFAC is numeric(19,6) in the DDL, but the mapping declares precision=12, scale=3"*.
- **Verificación completa.** `./mvnw clean test -pl purchase` → `Tests run: 71, Failures: 0,
  Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Reactor completo `./mvnw test` → 9 módulos `SUCCESS`,
  `BUILD SUCCESS`.

## Progress

- 2026-11-07 — Decisiones tomadas durante la implementación de la capa de persistencia de compra
  (feature document de seguimiento: `purchase-sync-infrastructure-jpa`), verificadas contra el DDL
  físico y recogidas aquí como especificación.
- 2026-11-07 — D1/D2 fijados: el guard es `NUMFAC > 0` y `FACTURAT` no se consulta pese a existir en
  el DDL. Detectado que el motivo escrito en ADR-025 ("no existe en el DDL real") está
  desactualizado respecto al seed, y anotado como deuda de revisión del ADR.
- 2026-11-07 — D5/D6/D7 aplicados: `idcompra` por `nextPurchaseId`, `NUMALBPRO` por
  `advancePurchaseNote`, `IDLINEA` por reserva en bloque con `nextLineIds`.
- 2026-11-07 — D9: `SERFAC = 1` como valor por defecto, con R-SER abierta por la ausencia del
  catálogo `serfac` en el repositorio.
- 2026-11-07 — D11 verificada contra el DDL: `albfaclp` no tiene columna `COMENTAR`, luego la
  jerarquía de ADR-034 no aplica a compra y las líneas son planas.
- 2026-11-07 — D13: `toStoredExercise` propio del módulo, con el precedente textual de ADR-037
  §4 y los dos únicos sitios `% 100` del repositorio.
- 2026-11-07 — Cierre del documento: la capa de persistencia está implementada y verificada en
  verde; las deudas abiertas (R-SER, R-JER, R-DDL, R-ADR, R-READ) quedan registradas con su
  criterio de cierre.

## Next step

- Promover a **ADR propio del módulo `purchase`** el contrato de persistencia: tabla, columnas
  mapeadas, regla de facturación, asignación de `IDCOMPRA` / `IDLINEA`, valor de `SERFAC` y
  ausencia de `COMENTAR`. Es la deuda R-ADR y la satisface AGENTS.md §7 ("si una decisión
  arquitectónica no está en un ADR y es relevante, propón un ADR nuevo").
- Cerrar **R-SER** y **R-DDL** con el DDL real de `serfac` y `proveedo` y sus seeds, que es lo que
  desbloquea los IT contra SQL Server real de la compra.
- Cerrar **R-READ** con el contrato HTTP de RF-8b, que devolverá el albarán rehidratado desde la
  base de datos (ADR-035) y consumirá los lectores `toDomain*` que hoy están dormidos.
