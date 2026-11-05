---
id: sales-note-consistency-audit
module: sales
title: "Auditoría de consistencia del albarán de venta entre Datom y Wingest (RF-7d)"
status: closed
updated: 2026-11-05
rf: RF-7d
---

# Feature: sales-note-consistency-audit

## Objective

Auditar el albarán de venta que Datom tiene contra el albarán de venta que
Wingest tiene, y devolver la lista de discrepancias detectadas. Dos alcances:

- **Unitario**: `POST /api/sales-notes/audit` — el cuerpo es el `SalesNoteDto`
  **completo** que Datom envía.
- **Por lotes**: `POST /api/sales-notes/audit/batch` — el cuerpo es
  `{ from, to, notes: [SalesNoteDto...] }`: un rango de fechas y la lista de
  notas que Datom envió.

La auditoría compara **columnas físicas**, no agregados de dominio: el lado
esperado se construye con las mismas reglas de escritura (`toEntity`) y el
lado real se lee de la fila persistida tal cual. El conjunto comparable es el
**conjunto simétrico** de `albfacca` (56 columnas) y de `albfacli` (17
columnas): las columnas que tienen **a la vez** mapeo de escritura y mapeo de
relectura.

Decisión de arquitectura: **[ADR-040](../../docs/architecture/adr/ADR-040-auditoria-consistencia-albaran-venta-wingest.md)**.

## Problem

- **No hay ningún requisito que cubra esta auditoría.** `RF-7b`
  (`docs/requirements/SPEC.md:334`) valida si un albarán se puede borrar —
  está implementada dentro de `DeleteSalesNoteUseCase` (commit `9ad22d4`) y
  sólo comprueba el estado de facturación. `RF-9b` (`SPEC.md:404`) y
  `RF-10b` (`SPEC.md:427`) son el **punteo** de una entrega a cuenta: otro
  acto de negocio por completo. Ningún RF vigente confronta el albarán de
  Datom contra el de Wingest campo a campo.
- **El bridge es sin estado** (ADR-001): no guarda nada de Datom. Lo que sabe
  de "Datom" es exactamente el payload que Datom envía. Por eso el endpoint
  unitario **recibe el payload**: sin él no hay contra qué comparar.
- **El techo de relectura es real.** De las 103 columnas mapeadas de
  `albfacca` sólo 58 se rehidratan, y de las 31 de `albfacli` sólo 19. Un
  diff campo a campo de *todas* las columnas exigiría **nuevos mappers de
  relectura**, y esta feature **no** los añade.
- **La rehidratación es_lossy_**: el agregado rehidratado devuelve `null` (o
  el valor por defecto documentado) para todo lo que el ERP no persiste, y el
  viaje del dinero (divisa base ÷ tipo → × tipo) más la diferencia de escala
  6dp/2dp producirían falsos positivos sistemáticos.

### Dos trampas de vocabulario

- `WingestSalesNoteGateway.reconcileLines()`
  (`sales/.../gateway/WingestSalesNoteGateway.java:186`) y
  `odd/tasks/sales-note-line-reconciliation.md` hablan del **upsert de
  líneas** de ADR-029, **no** de una auditoría.
- "Reconciliación" en esta SPEC significa **punteo**
  (`SPEC.md:404`, `SPEC.md:427`).

⇒ La terminología de esta feature es **audit / consistency audit**, nunca
"reconcile".

## Why

- Datom necesita saber si el ERP externo diverge del dato que él cree
  haber enviado: sin esa señal, una divergencia sólo aparece cuando alguien
  concilia a mano o cuando el ERP falla en silencio.
- La auditoría es **de sólo lectura**: no escribe en Wingest, no altera
  contadores y no toca el estado de facturación.
- El informe de discrepancias es un **éxito**, no un fallo: quien llama quiere
  la lista. Por eso los endpoints responden **200** aunque haya
  discrepancias, y sólo 400/422 cuando el payload es inválido.
- Fijar el conjunto comparable **y** las reglas de comparación evita el
  falso positivo como producto secundario: un informe lleno de ruido no se
  usa.

## Scope

**Dentro:**

- `sales/note/application/ports/`: puerto dedicado
  `ErpSalesNoteAuditGateway` (no se extiende `ErpSalesNoteGateway`).
- `sales/note/application/`: contrato de la instantánea (snapshot), modelo de
  discrepancias (`application/dto/`), comparador puro
  `SalesNoteSnapshotComparator`, caso de uso unitario y caso de uso por
  lotes.
- `sales/note/infrastructure/erp/wingest/`: adaptador de auditoría
  (`WingestSalesNoteAuditGateway`), **consulta de rango nueva** por `FECALB`
  en `WingestSalesNoteJpaRepository` y lectura de instantáneas de cabecera y
  líneas.
- `sales/note/infrastructure/http/controller/`: `SalesNoteAuditController`
  con los dos endpoints y su contrato Swagger.
- Tests: unitarios del comparador y de los casos de uso, slice
  `@WebMvcTest` del controlador, IT de MSSQL de la consulta de rango y de la
  lectura de instantáneas.
- Docs: ADR-040, `AGENTS.md` §7, `README.md` §"Estado", índice
  `odd/README.md`.

**Fuera:**

- **No** se añade ningún mapper de relectura nuevo: el conjunto comparable es
  el simétrico actual (56 + 17). Ampliarlo es explícitamente fuera de
  alcance.
- **No** se compara el agregado de dominio rehidratado (ver ADR-040 §3).
- **No** se compara `EJEFAC` ni `NUMFAC` por igualdad (ADR-025): los pone
  Wingest al facturar.
- **No** se toca `RF-7b`, `RF-7c` ni el endpoint de borrado.
- **No** se introduce `Result<T,E>` en `sales`: el informe de discrepancias es
  un dato, no un error.
- **No** se toca el esquema de Wingest ni el de Datom.

## Constraints

- Clean Architecture estricta: `domain` sin Spring ni JPA; la capa
  `application` no referencia `infrastructure` (guard
  `ApplicationLayerDependencyTest`); `app/` no conoce negocio.
- El puerto nuevo se llama `Erp<Capability>Gateway` y el adaptador
  `<Vendor><Capability>Gateway` (`erp-gateway-naming`), con
  `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`.
- TDD estricto: un test por comportamiento, RED → GREEN → REFACTOR.
- Sin Lombok; DTOs y VOs como `record`; inyección por constructor; código,
  identificadores, comentarios y nombres de test en inglés; sin Javadoc.
- La clave natural de la nota es `(CAN, EJEALB, NUMALB)`; el ejercicio se
  almacena en **dos dígitos** (`SalesNoteIdentificationMapper.toStoredExercise`,
  ADR-037); `SERFAC` es un **atributo**, nunca identidad (ADR-038/039).
- El canal es `CAN = "B"` (`SalesNoteDefaults.CHANNEL`).
- Swagger obligatorio en todo endpoint (`swagger-contracts`).
- ITs: una base de datos por módulo (`erp_bridge_it_sales`) en el único
  contenedor MSSQL (ADR-019/ADR-020); requiere Docker.
- `JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`
  (Java 25); los goals con `-pl` resuelven los hermanos desde el repositorio
  local, por lo que se usa `-am` (reactor) en lugar de `-pl` aislado.

## Tasks

- [x] **T1 — Extracción del conjunto comparable** (análisis, con evidencia)
  - [x] T1.1 Enumerar, mapper a mapper, las columnas **escritas**
        (`toEntity` / `updateEntity` / `writeXxx`) y las **releídas**
        (`toDomain*`) de `albfacca` y de `albfacli`
  - [x] T1.2 Declarar el conjunto **simétrico**: 58 columnas de cabecera y
        19 de línea (de 103 y 31 mapeadas)
  - [x] T1.3 Aplicar las exclusiones de ADR-040 §2.6 → **56 + 17**, y
        documentar cada exclusión con su razón
  - [x] T1.4 Contrastar el resultado con la lista de calibración: los 42
        nombres explícitos de cabecera + las 14 columnas `*DIV` = 56, y las 17
        de línea coinciden exactamente

  **Evidencia (2026-11-05)**: el test del productor
  (`SalesNoteAuditSnapshotMapperTest`) fija **exactamente** las 56 columnas
  de cabecera y las 17 de línea, en el orden de ADR-040 §2.6, con su
  getter, su escala y su `AuditColumnKind`. Las cuatro exclusiones de §2.6
  (`NUMALB`, `CODREP` de cabecera, `CODREP` y `NUMPEDCLI` de línea) están
  ausentes. La verificación independiente cotejó cada columna contra las
  entidades y contra el DDL real: ni una columna ausente, de más, duplicada
  ni leída del getter equivocado.

- [x] **T2 — Contrato de la instantánea** (capa de aplicación)
  - [x] T2.1 `SalesNoteAuditSnapshot` (cabecera) y `SalesNoteLineAuditSnapshot`
        (línea): `record` vendor-neutral, con el valor de cada columna
        comparable como `String`
  - [x] T2.2 Sigue el precedente de `ExternalSalesNoteStatus`
        (`sales/.../application/usecase/ExternalSalesNoteStatus.java`): es un
        **contrato de salida de una capacidad**, no un artefacto de
        infraestructura (ADR-023)
  - [x] T2.3 La instantánea **no** importa nada de `infrastructure`

- [x] **T3 — Puerto de auditoría** (capa de aplicación)
  - [x] T3.1 `ErpSalesNoteAuditGateway` en
        `sales/note/application/ports/`: leer la instantánea de una nota y
        listar las notas del rango
  - [x] T3.2 **No** se extiende `ErpSalesNoteGateway`
        (`sales/.../application/ports/ErpSalesNoteGateway.java`): una
        capacidad de diagnóstico de sólo lectura no engorda el puerto CRUD

  El puerto tiene tres operaciones: `expectedSnapshot(note, paymentMethod)`,
  `findSnapshot(exercise, number)` y `findSnapshotsBetween(from, to)`. La
  primera devuelve la instantánea **esperada**, construida por el adaptador
  con las reglas de escritura del ERP externo: la comparación sólo es exacta
  si ambas caras se normalizan igual, y esas reglas son del ERP, no de la
  capa de aplicación.

- [x] **T4 — Adaptador Wingest** (infraestructura)
  - [x] T4.1 `WingestSalesNoteAuditGateway` con
        `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`
  - [x] T4.2 **Consulta de rango nueva** en `WingestSalesNoteJpaRepository`:
        `FECALB` en `[from, to]` **inclusive** y canal fijo `CAN = 'B'`
        (hoy el repositorio sólo expone
        `findByIdCanAndIdEjealbAndIdNumalb` (`WingestSalesNoteJpaRepository.java:13`)
        y `findBillingStatusByIdCanAndIdEjealbAndIdNumalb` (`:25`))
  - [x] T4.3 Lectura de la instantánea de cabecera y de líneas (filas en
        crudo, sin rehidratar el agregado)
  - [x] T4.4 El lado esperado se construye **reutilizando** los escritores
        existentes: `SalesNoteEntityMapper.toEntity(...)`
        (`sales/.../wingest/mapper/SalesNoteEntityMapper.java:30-55`) y
        `SalesNoteLineEntityMapper`, para no duplicar las reglas de
        truncado, escala y divisa

  **Decisiones tomadas al implementar T4** (2026-11-05):

  - **Un solo productor, dos entradas**:
    `SalesNoteAuditSnapshotMapper.toSnapshot(entity, lines)` construye la
    instantánea **tanto del lado esperado como del real**. El lado esperado
    se obtiene construyendo la entidad con los escritores existentes
    (`SalesNoteEntityMapper.toEntity` / `SalesNoteLineEntityMapper.toEntity`)
    y pasándola por el mismo productor. Así las dos caras se normalizan
    igual y la comparación es **exacta**, no aproximada.
  - **El productor es el único punto de normalización**: escala 6 para
    importes, 3 para los tipos de IVA, 2 para el tipo de retención, 8 para
    el tipo de cambio, `LocalDate` para las fechas, conjunto ordenado para
    `SERIE` y envoltorio decodificado para `COMENTAR`.
  - **T1 queda cerrada con evidencia**: el test del productor fija
    **exactamente** las 56 columnas de cabecera y las 17 de línea, en el
    orden de ADR-040 §2.6, con su getter, su escala y su
    `AuditColumnKind`. Las cuatro exclusiones de §2.6 (`NUMALB`, `CODREP`
    de cabecera, `CODREP` y `NUMPEDCLI` de línea) están ausentes.
  - **Clave de documento**: `%02d/%06d` con el ejercicio **almacenado**
    (dos dígitos, ADR-037), p. ej. `26/000123`. Es la única forma que
    ambas caras y la resta de claves del lote pueden compartir.
  - **La auditoría no reserva contadores**: `IDVENTA` e `IDLINEA` son
    columnas de sólo escritura y técnicos, así que el lado esperado usa
    valores de relleno (`0` / `0L`). El adaptador no depende del servicio
    de contadores.
  - **La consulta de rango es semiabierta**: `fecalb >= from` y
    `fecalb < to + 1 día`, que hace inclusivo **todo** el último día. Filtra
    por **fecha**, no por ejercicio, así que un rango que cruza la frontera
    de año funciona (ADR-040 §2.9).
  - **Beans protegidos**: `salesNoteAuditor` y `auditSalesNoteUseCase` se
    declaran con `@ConditionalOnBean(ErpSalesNoteAuditGateway.class)`, de
    modo que un despliegue sin ese adaptador sigue arrancando.

  **`COMENTAR` y las filas heredadas — resuelto (2026-11-05).** Una fila
  escrita antes de la jerarquía (ADR-034) guarda en `COMENTAR` la
  referencia `CODART` del padre, no el envoltorio moderno. El productor
  decodifica el envoltorio cuando lo hay y, si no, cae al texto bruto: una
  fila heredada comparada con una jerarquía moderna produce un
  `LINE_FIELD_MISMATCH` que es un **falso positivo** (la jerarquía sí está,
  en otro formato). La estrategia heredada de ADR-034 resuelve la jerarquía
  **entre líneas**, y el productor trabaja por línea.

  **Decisión del owner**: `COMENTAR` se degrada a `TRUNCATABLE`, de modo que
  la diferencia se informa como `WARNING` y no como `ERROR`. Se conserva la
  detección —el envoltorio decodificado sigue comparándose, y dos
  codificaciones de la misma jerarquía siguen dando igual— y se elimina el
  ruido de nivel error. La columna es, con las de tope de longitud, una de
  las cinco `TRUNCATABLE` del conjunto comparable.

- [x] **T5 — Modelo de discrepancias** (capa de aplicación)
  - [x] T5.1 `SalesNoteDiscrepancyDto` en `application/dto/`: `documentKey`,
        `scope` (HEADER | LINE), `lineNumber`, `code`, `field`,
        `expectedValue`, `actualValue`, `severity`
  - [x] T5.2 `DiscrepancyCode` (vocabulario cerrado): `NOTE_MISSING_IN_ERP`,
        `NOTE_UNEXPECTED_IN_ERP`, `LINE_MISSING_IN_ERP`,
        `LINE_UNEXPECTED_IN_ERP`, `HEADER_FIELD_MISMATCH`,
        `LINE_FIELD_MISMATCH`
  - [x] T5.3 `Severity`: `ERROR` para documentos y líneas ausentes y para
        importes y clientes discrepantes; `WARNING` para diferencias
        derivadas del truncado y para notas de más en el ERP
        (`NOTE_UNEXPECTED_IN_ERP` es `WARNING`)
  - [x] T5.4 `expectedValue` y `actualValue` son `String`
  - [x] T5.5 **No** es un `Result<T,E>`: un informe con discrepancias es un
        informe correcto

- [x] **T6 — Comparador puro** (capa de aplicación)
  - [x] T6.1 `SalesNoteSnapshotComparator`: función pura sobre dos
        instantáneas, **agnóstico de ERP**, sin Spring ni base de datos
  - [x] T6.2 Emparejamiento de líneas por **`NUMLIN`** (la regla de ADR-029,
        la misma que usa `reconcileLines`); **`IDLINEA` e `IDRECNO` nunca
        son claves de comparación** (`IDLINEA` es una secuencia técnica global
        reservada en bloque, ADR-029)
  - [x] T6.3 Reglas anti-falso-positivo: texto ya truncado por el escritor,
        importes a escala 6 en divisa base, fechas como `LocalDate`, `SERIE`
        como **conjunto**, `COMENTAR` como **envoltorio decodificado**
        (ADR-034), `FORPAG` por **código** (ADR-028); `NETO` y `TOTCOS` de
        cabecera **no comparables** (ADR-040 §2.6). `TANDTO` **sí** es
        comparable: el lado esperado lo produce el mismo escritor, de modo que
        un `FIXED_AMOUNT` colapsa a 0 en ambos lados y la comparación es
        exacta — lo que no se recupera es el descuento de Datom, no el valor
        (ADR-040 §2.10)
  - [x] T6.4 Test unitario exhaustivo del comparador (sin contenedor)

  **Decisiones tomadas al implementar T2/T5/T6** (2026-11-05):

  - **Ubicación**: la instantánea (`SalesNoteAuditSnapshot`,
    `SalesNoteLineAuditSnapshot`, `SalesNoteAuditColumn`, `AuditColumnKind`) y
    el comparador viven en `sales/note/application/usecase/`, junto a
    `ExternalSalesNoteStatus`, el precedente que cita ADR-040 §2.5. No se crea
    una hoja nueva: el árbol `note` / `invoice` debe seguir simétrico.
  - **Severidad por columna**: la instantánea lleva el `AuditColumnKind` de
    cada columna (`EXACT` / `TRUNCATABLE`) y el comparador lo traduce a
    severidad (`EXACT` → `ERROR`, `TRUNCATABLE` → `WARNING`). El comparador
    no conoce ningún nombre de columna de Wingest: sigue siendo agnóstico.
    Una columna **ausente** en el lado real es `ERROR` en cualquier caso
    (ausencia estructural, no artefacto de truncado).
  - **`LINE_UNEXPECTED_IN_ERP` es `WARNING`**, por el mismo motivo que
    `NOTE_UNEXPECTED_IN_ERP` (ADR-040 §2.7): una línea que Datom no envió
    puede ser una edición legítima en Wingest, no un error del bridge.
  - **`compare` es `static`**: un constructor privado —el estilo de la casa
    para una utilidad pura— hace inalcanzable un método de instancia.
  - **Los valores se normalizan en el productor**, no en el comparador
    (importes a escala 6, fechas como `LocalDate`, `SERIE` como conjunto,
    `COMENTAR` decodificado, texto ya truncado). El comparador sólo aplica
    `strip()`, porque SQL Server rellena con espacios las columnas `char(n)`
    y el lado real viene de la base de datos mientras el esperado viene del
    escritor en memoria.
  - `NOTE_MISSING_IN_ERP` y `NOTE_UNEXPECTED_IN_ERP` **no** los emite el
    comparador: son las comprobaciones estructurales de nivel nota, que
    pertenecen a los casos de uso (T7 y T8).

- [x] **T7 — Caso de uso unitario** (capa de aplicación)
  - [x] T7.1 `AuditSalesNoteUseCase`: compara una nota de Datom contra la
        instantánea de Wingest y devuelve el informe
  - [x] T7.2 Detecta `NOTE_MISSING_IN_ERP` (`ERROR`) cuando la nota no está
        en Wingest
  - [x] T7.3 Detecta `HEADER_FIELD_MISMATCH` y las tres clases de
        discrepancia de línea (`LINE_MISSING_IN_ERP`, `LINE_UNEXPECTED_IN_ERP`,
        `LINE_FIELD_MISMATCH`)

  **Decisiones tomadas al implementar T3/T7** (2026-11-05):

  - **Componente por nota**: `SalesNoteAuditor` (ADR-040 §2.11 D11) es el
    único sitio que sabe auditar una nota. Lo usan tanto el caso de uso
    unitario como el por lotes (T8). `AuditSalesNoteUseCase` sólo mapea el
    DTO y delega.
  - **El auditor nunca construye una clave de documento**: la toma siempre
    de la instantánea esperada, que construye el adaptador. La capa de
    aplicación **no puede** normalizar el ejercicio a la forma de dos
    dígitos que Wingest almacena: ese punto de normalización es único y
    vive en la infraestructura (ADR-037).
  - **La instantánea esperada se construye ANTES de consultar la real**,
    porque la clave vive en ella. Consecuencia asumida: el auditor resuelve
    la forma de pago antes de saber si la nota existe, así que una nota
    **ausente** en Wingest con una forma de pago desconocida produce el
    error de catálogo en lugar del informe `NOTE_MISSING_IN_ERP`. Es
    coherente con el sync (misma regla de precedencia de errores) y queda
    anotado como NIT en la verificación.
  - **`SalesNoteAuditResultDto` no lleva un flag `consistent`**: una lista
    de discrepancias vacía **es** la respuesta, y un booleano derivado sería
    estado redundante.
  - **Extracción DRY de la forma de pago**: la resolución del método de
    pago que vivía en dos métodos privados de `SyncSalesNoteUseCase` pasa a
    `SalesNotePaymentMethodResolver`, compartido por el sync y la auditoría.
    La extracción es **conservadora**: mismo `switch`, mismos tres tipos de
    excepción, mismos argumentos y **el mismo punto de la secuencia** de
    validación (guarda de facturación → cliente → forma de pago →
    productos), con lo que la precedencia de errores no cambia. Los 26 tests
    existentes del sync siguen verdes sin tocar una sola aserción.
  - **Cableado**: `SalesNoteConfiguration` declara el bean del resolver
    únicamente. Los beans de `SalesNoteAuditor` y `AuditSalesNoteUseCase`
    **no** se declaran todavía: su puerto no tiene adaptador, y declararlos
    rompería el contexto de Spring por falta de un bean calificador. Ese
    cableado pertenece a T4.

- [x] **T8 — Caso de uso por lotes** (capa de aplicación)
  - [x] T8.1 `AuditSalesNoteBatchUseCase`: **itera** el componente de nota
        de T7 y **no** reimplementa la comparación
  - [x] T8.2 **Un único paso propio del lote**: restar el conjunto de claves
        naturales de Datom del resultado de la consulta de rango, para
        emitir `NOTE_UNEXPECTED_IN_ERP` (`WARNING`)

  **Decisiones (2026-11-05)**: el rango invertido (`from` posterior a `to`)
  es un defecto del payload y se rechaza con `InvalidSalesNoteValueException`
  **antes** de consultar el ERP. La resta de claves compara la clave
  **completa** (ejercicio + número) tal como la construye el adaptador: el
  lote nunca reconstruye ni normaliza una clave.

- [x] **T9 — Contrato HTTP** (transporte)
  - [x] T9.1 `SalesNoteAuditController`:
        `POST /api/sales-notes/audit` y `POST /api/sales-notes/audit/batch`
  - [x] T9.2 **200** con el informe aunque haya discrepancias; 400/422 sólo
        para payload inválido
  - [x] T9.3 Anotaciones Swagger (`@Tag`, `@Operation`, `@ApiResponses`,
        `@Schema`)
  - [x] T9.4 Test de contrato (`@WebMvcTest`): 200 con y sin discrepancias,
        400, 422, 401

  **Decisiones (2026-11-05)**: el módulo `sales` **no** adopta el
  `Result<T,E>` de `customer`/`provider`/`catalog`: los errores de dominio
  se traducen al cuerpo `{error, message}` del módulo (ADR-040 §2.2). **No
  hay 404**: una nota ausente del ERP es un **informe**
  (`NOTE_MISSING_IN_ERP`), no un error HTTP. El mapeo de un payload inválido
  **espeja el del endpoint de sincronización** (422). El contrato no lleva
  flag `consistent` ni contador de resumen: una lista de discrepancias vacía
  *es* la respuesta.

  **Hallazgo del productor de OpenAPI**: un controlador que devuelve
  `ResponseEntity<?>` hace que springdoc publique el cuerpo como
  `type: object` **y omita los DTO del informe** de `/v3/api-docs`. Con
  `content = @Content(schema = @Schema(implementation = ...))` en las
  respuestas 200, los DTO del informe y las tres enumeraciones pasan a
  publicarse como esquemas con nombre. Limitación de la herramienta:
  springdoc 2.6 **no** renderiza la descripción por constante de una
  enumeración —OpenAPI 3.0 no tiene esa ranura—, así que las seis
  descripciones de `DiscrepancyCode` quedan como contrato de código fuente
  que ningún cliente generado puede leer.

- [x] **T10 — IT contra SQL Server** (persistencia real)
  - [x] T10.1 La consulta de rango devuelve sólo las notas del canal `B` y
        del rango, con los límites **inclusivos**
  - [x] T10.2 Un rango que cruza la frontera de año se resuelve por
        `FECALB`, no por ejercicio
  - [x] T10.3 La instantánea leída de SQL Server coincide con la que
        construye el escritor para la misma nota

  **Evidencia (2026-11-05)**: `WingestSalesNoteAuditGatewayIT`, 7 casos
  contra SQL Server real. El caso central es el **ida y vuelta completo**:
  una nota escrita por el bridge (con líneas) produce un informe con
  **cero** discrepancias, porque el lado esperado y el real salen del mismo
  productor. Un hallazgo de esa IT: en una nota en euros el lado escrito
  lleva el centinela de divisa `"   "` (`CODDIV`, `char(3)`) y el lado leído
  lo trae recortado (`""`); es el relleno de `char(n)` que el comparador
  neutraliza con `strip()`, y por eso la igualdad literal de las dos
  instantáneas se afirma sobre una nota en divisa distinta de la divisa
  base.

- [x] **T11 — Cableado y documentación**
  - [x] T11.1 Beans de los casos de uso en `SalesNoteConfiguration`
  - [x] T11.2 ADR-040
  - [x] T11.3 `AGENTS.md` §7: fila ADR-040
  - [x] T11.4 `README.md` §"Estado"
  - [x] T11.5 `odd/README.md`: fila del índice

  **Nota (2026-11-05)**: la tabla de ADR de `AGENTS.md` §7 está escrita en
  **inglés** en sus cuarenta filas, así que la fila de ADR-040 se escribe
  en inglés para no ser la única en español.

## Acceptance criteria

1. `POST /api/sales-notes/audit` con el `SalesNoteDto` completo de Datom
   devuelve **200** con un informe de discrepancias.
2. Una nota presente en Datom y **ausente** en Wingest produce
   `NOTE_MISSING_IN_ERP` con severidad `ERROR`.
3. Una nota presente en ambos con columnas de cabecera distintas produce un
   `HEADER_FIELD_MISMATCH` **por columna**, con `field`, `expectedValue` y
   `actualValue`.
4. Las líneas se emparejan por `NUMLIN`: una línea de Datom ausente en
   Wingest produce `LINE_MISSING_IN_ERP`; una línea de Wingest que Datom no
   envió produce `LINE_UNEXPECTED_IN_ERP`; y una línea emparejada con
   columnas distintas produce `LINE_FIELD_MISMATCH`.
5. `IDLINEA` e `IDRECNO` **nunca** aparecen como `field` ni como clave de
   emparejamiento.
6. `POST /api/sales-notes/audit/batch` devuelve **200** con el informe
   agregado, e incluye `NOTE_UNEXPECTED_IN_ERP` (`WARNING`) por cada nota
   que Wingest tiene en el rango y Datom no envió.
7. Un payload inválido devuelve **400** o **422** y **no** se consulta el
   ERP.
8. Sólo se comparan columnas del **conjunto comparable** (56 de cabecera, 17
   de línea): ninguna columna de sólo escritura aparece en el informe.
9. La auditoría **no escribe** en Wingest: no toca contadores, ni el estado
   de facturación, ni las filas.

## Applicable checks

| Check | Alcance | Cuándo |
|---|---|---|
| `./mvnw -pl sales -am test` | Unitarios + slice de `sales` (sin Docker) | T1..T3, T5..T9 |
| `./mvnw -pl sales -am verify` | + IT de MSSQL de `sales` (requiere Docker) | T4, T10 |
| `./mvnw -pl app -am test` | Contexto único de `app` (wiring + guard de arquitectura) | T11 |
| Guard `ApplicationLayerDependencyTest` | `sales` | T2, T3, T6, T11 |

## Progress

- **Exploración** hecha en el orquestador (sólo lectura): mapa de
  `sales/note/infrastructure/erp/wingest/mapper/` (cabecera y línea),
  enumeración de columnas escritas y releídas, y contraste con los
  precedentes ADR-009, ADR-023, ADR-025, ADR-028, ADR-029, ADR-034,
  ADR-035, ADR-037, ADR-038/039.
- **Diseño decidido con el owner** el 2026-11-05: requisito nuevo `RF-7d`,
  terminología "audit", forma de los dos endpoints, conjunto comparable,
  tipificación de los valores, severidades, modelo de discrepancias, puerto
  dedicado, comparador puro, emparejamiento por `NUMLIN` y semántica de la
  consulta de rango.
- **Ruta de implementación**: **delegated direct** — un único escritor para
  el código, los tests y la documentación; la exploración y el diseño
  entraron desde el orquestador.
- **Conjunto comparable**: **56 columnas de cabecera (`albfacca`) y 17 de
  línea (`albfacli`)**. El conjunto **simétrico** crudo es de 58 y 19; las
  cuatro columnas de diferencia están excluidas de forma explícita por
  ADR-040 §2.6 (`NUMALB` y `CODREP` de cabecera; `CODREP` y `NUMPEDCLI` de
  línea).
- **T2, T5 y T6 implementadas** (2026-11-05), ruta delegada
  (**delegated direct**, un escritor para el núcleo puro). Diez ficheros
  nuevos: el contrato de la instantánea, el modelo de discrepancias y el
  comparador, más su test unitario. Sin tocar infraestructura, puertos, casos
  de uso ni controladores.

  **Línea base antes de los cambios**

  ```
  $ ./mvnw -pl sales -am test
  [INFO] Tests run: 689, Failures: 0, Errors: 0, Skipped: 0
  [INFO] BUILD SUCCESS
  ```

  **RED observado** (fase de compilación: el test se escribió antes que los
  tipos de producción)

  ```
  $ ./mvnw -pl sales -am test -Dtest=SalesNoteSnapshotComparatorTest \
        -DfailIfNoTests=false -Dsurefire.failIfNoSpecifiedTests=false
  [ERROR] COMPILATION ERROR :
  [ERROR] .../SalesNoteSnapshotComparatorTest.java:[6,50] cannot find symbol
    symbol:   class DiscrepancyCode
    location: package com.digalco.erp.sales.note.application.dto
  [ERROR] .../SalesNoteSnapshotComparatorTest.java:[21,19] cannot find symbol
    symbol:   class SalesNoteSnapshotComparator
  [ERROR] .../SalesNoteSnapshotComparatorTest.java:[238,32] cannot find symbol
    symbol:   class SalesNoteAuditColumn
  ```

  **GREEN observado**

  ```
  $ ./mvnw -pl sales -am test -Dtest=SalesNoteSnapshotComparatorTest \
        -DfailIfNoTests=false -Dsurefire.failIfNoSpecifiedTests=false
  [INFO] Tests run: 13, Failures: 0, Errors: 0, Skipped: 0
  [INFO] BUILD SUCCESS

  $ ./mvnw -pl sales -am test
  [INFO] Running com.digalco.erp.sales.architecture.ApplicationLayerDependencyTest
  [INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
  [INFO] Tests run: 702, Failures: 0, Errors: 0, Skipped: 0
  [INFO] BUILD SUCCESS
  ```

  `sales` pasa de **689** a **702** casos: exactamente los 13 tests nuevos.
  El guard de arquitectura sigue en verde.

  **Verificación independiente** (2026-11-05, `gentle-ai-verify`, sólo
  lectura): veredicto **PASS WITH FINDINGS**. Sin BLOCKER ni MAJOR. Se
  comprobó la conformidad con la especificación (los 13 comportamientos, el
  orden de emisión, el emparejamiento por `NUMLIN`, la neutralidad de
  proveedor — cero nombres de columna de Wingest en el comparador — y el
  guard de arquitectura) mediante 11 mutaciones dirigidas del fichero de
  producción, cada una revertida y verificada por `sha256` y `cmp`.

  Dos hallazgos MINOR de cobertura, ya cerrados:

  - **MINOR-1**: el invariante "los valores informados van normalizados"
    estaba implementado pero **sin ningún test que lo fijara**: la mutación
    que reintroducía el valor crudo dejaba la suite en verde. Es
    precisamente el defecto que el propio escritor había corregido en
    REFACTOR, así que podía regresar en silencio.
  - **MINOR-2**: las reglas de columna a nivel de línea (ausente, sólo en
    el lado real y `TRUNCATABLE` → `WARNING`) estaban implementadas pero
    tampoco fijadas.

  Cinco tests nuevos cierran ambos huecos: `sales` pasa de **702** a
  **707**.

  **RED de los tests de cobertura** (mutación reintroducida a propósito en
  la rama de "columna ausente en el lado real", que informed el valor crudo):

  ```
  [ERROR] Tests run: 18, Failures: 1, Errors: 0, Skipped: 0
  [ERROR]   SalesNoteSnapshotComparatorTest.absent_header_column_reports_the_normalized_expected_value:247
  [INFO] BUILD FAILURE
  ```

  El fichero de producción se restauró byte a byte (`sha256`
  `4aafadc642b86c15904dfa3fbd5fea95ae7e5a605309e587eaa04c43d59bc605`, el
  mismo que antes de la mutación) y la suite quedó en **707 / 0 / 0 / 0**,
  `BUILD SUCCESS`.

  **Pendiente para T4** (anotado por la verificación): la severidad se
  deriva **sólo** del `AuditColumnKind` de la columna **esperada**, así que
  el productor debe marcar `EXACT` los importes y el cliente y `TRUNCATABLE`
  sólo las columnas con tope de longitud; el comparador confía además en que
  el productor ya normalizó escala, fechas, `SERIE` y `COMENTAR`. Esa es la
  lista de producers-side que T4 debe respetar.

  **Comprobación de mordida**: se invirtió temporalmente el valor esperado en
  el test `exact_header_column_difference_is_reported_as_an_error`
  (`ERROR` → `WARNING`) y se observó el fallo real

  ```
  [ERROR] Tests run: 13, Failures: 1, Errors: 0, Skipped: 0
  [ERROR]   SalesNoteSnapshotComparatorTest.exact_header_column_difference_is_reported_as_an_error:109
  Expecting actual:
    [ERROR]
  to contain exactly (and in same order):
    [WARNING]
  but some elements were not found:
    [WARNING]
  and others were not expected:
    [ERROR]
  ```

  restaurando después el fichero de test. La aserción muerde.

  En la fase REFACTOR se detectó y corrigió un defecto propio: la rama de
  "columna ausente en el lado real" informaba el valor **crudo** en vez del
  normalizado.

- **T3 y T7 implementadas** (2026-11-05), ruta delegada (**delegated
  direct**). Ocho ficheros nuevos y tres modificados: el puerto de auditoría,
  el modelo de resultado, el resolver compartido de forma de pago, el
  componente de auditoría por nota, el caso de uso unitario y sus tres
  tests; más el `SyncSalesNoteUseCase`, su test y el cableado.

  **Línea base**: `sales` con **707** casos en verde. **GREEN**: **724**
  casos en verde (`707` → `721` con la implementación, `721` → `724` con
  las correcciones de la verificación). `app` con **23** casos en verde: el
  contexto de Spring sigue arrancando.

  **RED observado** por clase (fase de compilación: el test se escribió
  antes que el tipo de producción):

  ```
  $ ./mvnw -pl sales -am test -Dtest=SalesNotePaymentMethodResolverTest ...
  [ERROR] .../SalesNotePaymentMethodResolverTest.java:[32,19] cannot find symbol
    symbol:   class SalesNotePaymentMethodResolver
  [INFO] BUILD FAILURE

  $ ./mvnw -pl sales -am test -Dtest=SalesNoteAuditorTest ...
  [ERROR] .../SalesNoteAuditorTest.java:[15,52] cannot find symbol
    symbol:   class ErpSalesNoteAuditGateway
    location: package com.digalco.erp.sales.note.application.ports
  [INFO] BUILD FAILURE

  $ ./mvnw -pl sales -am test -Dtest=AuditSalesNoteUseCaseTest ...
  [ERROR] .../AuditSalesNoteUseCaseTest.java:[31,19] cannot find symbol
    symbol:   class AuditSalesNoteUseCase
  [INFO] BUILD FAILURE
  ```

  **Verificación independiente** (2026-11-05, `gentle-ai-verify`, sólo
  lectura): veredicto **PASS WITH FINDINGS**. Sin defecto de producción: la
  extracción del sync es **conservadora** (mismo `switch`, mismas
  excepciones, mismo punto en la secuencia de validación; 26 tests del sync
  antes y después, sin una sola aserción alterada) y el contexto de `app`
  sigue verde.

  Dos hallazgos, ambos cerrados:

  - **MAJOR-1**: `AuditSalesNoteUseCaseTest` mockeaba el colaborador final
    `SalesNoteAuditor`, lo que viola `tdd-strict` §4 (los mocks son para
    puertos y colaboradores externos) y dejaba **estructuralmente
    inobservables** las dos filas de aceptación que ADR-040 §5 asigna a ese
    test. Rehecho con un `SalesNoteAuditor` **real** sobre el puerto
    `ErpSalesNoteAuditGateway` mockeado: el test ahora recorre el camino
    unitario completo y las dos filas de la ADR son observables.
  - **MINOR-1**: el invariante "`expectedValue` y `actualValue` son `null`"
    en `NOTE_MISSING_IN_ERP` no estaba fijado (una mutación que los
    poblaba dejaba la suite verde). Los dos extractores añadidos al tuple.

  **RED de las correcciones** (mutaciones reintroducidas a propósito,
  revertidas byte a byte con `sha256` + `cmp`):

  ```
  [ERROR] Tests run: 6, Failures: 1, Errors: 0, Skipped: 0
  Expecting actual:
    [("2026/000042", NOTE_MISSING_IN_ERP, HEADER, null, null, "PROBE", "PROBE", ERROR)]
  and others were not expected:
  [INFO] BUILD FAILURE

  AuditSalesNoteUseCaseTest.execute_reports_a_note_absent_from_the_external_erp -- <<< FAILURE!
  Expecting actual:
    []
  to contain exactly (and in same order):
    [("2026/000042", NOTE_MISSING_IN_ERP, HEADER, null, null, null, null, ERROR)]
  [INFO] BUILD FAILURE
  ```

  `SalesNoteAuditor.java` restaurado con `sha256`
  `8f7c0dcfc2f8e28386c04d6cb807ee2695f54a1672697eb22fa3773bb387837c`, el
  mismo valor previo a las mutaciones.

- **T4 implementada** (2026-11-05), ruta delegada (**delegated direct**).
  Cuatro ficheros nuevos (el productor de instantáneas, el adaptador Wingest
  y sus dos tests) y dos modificados (la consulta de rango y el cableado).

  **Línea base**: `sales` con **724** casos. **GREEN**: **748** casos
  (`724` → `748`, +24). `app` con **23** casos. `verify` con **36** ITs
  contra SQL Server real.

  **Verificación independiente** (2026-11-05, `gentle-ai-verify`, sólo
  lectura): veredicto **PASS WITH FINDINGS**. **Ningún defecto en el
  productor**: las 56 + 17 columnas están presentes, en el orden de
  ADR-040 §2.6, con el getter correcto (cotejado con las entidades y con el
  DDL real), la escala correcta y el `kind` correcto; las cuatro exclusiones
  están ausentes; el lado esperado pasa por los escritores; no se reserva
  ningún contador; `findSnapshot` nunca filtra por `SERFAC`; la consulta
  filtra por fecha y canal. Diez mutaciones dirigidas del fichero de
  producción, cada una revertida y verificada por `sha256` + `cmp`.

  - **BLOCKER-1 — resuelto**: `./mvnw -pl sales -am verify` fallaba con 8
    errores de IT: `SyncSalesNoteUseCaseIT` importaba `SyncSalesNoteUseCase`
    pero **no** el bean `SalesNotePaymentMethodResolver` que el caso de uso
    exige desde la extracción DRY de T7 → `NoSuchBeanDefinitionException`.
    Corregido añadiendo el resolver al `@Import` de la IT. `verify` queda
    en **36 ITs / 0 fallos** contra SQL Server real.
  - **MINOR-1**: el límite inclusivo por día de la **consulta** JPQL no está
    fijado por ningún test unitario (el repositorio se mockea): cambiar
    `< :toExclusive` por `<= :toExclusive` deja la suite verde. El lado
    **quien llama** sí está fijado. Lo cubre la IT de T10, que sigue
    pendiente.
  - **MINOR-2**: nada afirma que los beans de auditoría se publiquen
    cuando el adaptador **sí** está. El guard se verificó fuera del
    repositorio (el contexto publica los tres beans), pero queda sin test
    en la suite.
  - **MINOR-3**: el falso positivo de `COMENTAR` con filas heredadas, queda
    documentado como limitación conocida más arriba.

- **T8, T9, T10 y T11 implementadas** (2026-11-05), ruta delegada
  (**delegated direct**). Ocho ficheros nuevos (los dos DTO del lote, el
  caso de uso por lotes, el controlador, sus dos tests y la IT contra SQL
  Server) y ocho modificados (las cinco anotaciones `@Schema` de los DTO
  del informe, el cableado, `AGENTS.md` y `README.md`).

  **Línea base**: `sales` con **748** casos. **GREEN**: **768** casos
  unitarios (748 → 766 con T8/T9, 766 → 768 con los dos tests de la
  resta de claves). `verify`: **43** ITs de `sales` contra SQL Server real
  (36 → 43, +7 de la nueva IT). `app` con **23** casos.

  **Verificación independiente** (2026-11-05, `gentle-ai-verify`):
  veredicto **PASS WITH FINDINGS**. Sin defecto de producción: el lote
  **itera** el componente de nota y no reimplementa la comparación, el
  rango invertido se rechaza antes de consultar el ERP, los dos endpoints
  devuelven **200** aunque haya discrepancias, no hay 404 en el contrato y
  el mapeo espeja el del endpoint de sincronización.

  - **MAJOR-1 — cerrado**: la comparación por **clave completa** no estaba
    fijada por ningún test: sustituirla por una comparación "sólo por
    número" dejaba los 766 tests en verde. Se añadieron dos tests —"otra
    fecha de ejercicio distinto con el mismo número" y "lista de notas
    vacía"— y la mutación ahora
    **falla**:
    ```
    [ERROR] Tests run: 9, Failures: 1, Errors: 0, Skipped: 0
    [ERROR]   AuditSalesNoteBatchUseCaseTest.execute_reports_a_note_of_another_exercise_as_unexpected_even_when_the_number_is_the_same:207
    [INFO] BUILD FAILURE
    ```
    El fichero de producción se restauró byte a byte (`sha256`
    `0b88754f56a986a6bc4e4f2222b170fc97391370c2d91f94876ac464e5c8c5e0`).
  - **MINOR-1**: el campo `notes` del DTO del lote no lleva `example`. Se
    acepta: una lista de DTOs complejos no gana nada con un ejemplo, y la
    descripción —que es lo que la skill `swagger-contracts` exige— sí está.
  - **MINOR-2**: el límite inclusivo por día de la **consulta** JPQL no
    está fijado por un test unitario (el repositorio se mockea). **Cerrado
    por T10**: la IT contra SQL Server real afirma que la nota del primer
    día y la del último día entran y la de fuera no.
  - **MINOR-3**: nada afirmaba que los beans de auditoría se publiquen
    cuando el adaptador **sí** está. La IT de T10 los exercise contra
    SQL Server real.

- **Nota sobre la clave de documento**: ADR-040 §2.7 ilustra la clave con
  `"2026/000123"` (ejercicio de cuatro dígitos). La forma que pueden
  compartir **ambas** caras de una comparación es la que el ERP almacena
  (ejercicio de dos dígitos, ADR-037), porque la resta de conjuntos del
  endpoint por lotes (T8) compara claves construidas por el adaptador. La
  forma implementada es **`%02d/%06d`** (p. ej. `26/000123`): el adaptador
  la construye desde la identidad de la fila y **ni el auditor ni el
  comparador la construyen nunca**. Es una errata menor del ejemplo de
  ADR-040 §2.7, cuya *forma* (`<ejercicio>/<número>`) sí se respeta.

## Next step

Feature **cerrada** (`status: closed`): T1..T11 implementadas y verificadas
— 768 casos unitarios y 43 ITs contra SQL Server real en verde, más el
contexto de `app`. Los dos endpoints (`POST /api/sales-notes/audit` y
`POST /api/sales-notes/audit/batch`) están publicados y documentados en
OpenAPI, y la IT demuestra el **ida y vuelta completo**: una nota escrita
por el bridge se audita con cero discrepancias.

Queda pendiente la **revisión del owner** de la feature y de la errata
menor de ADR-040 §2.7 (el ejemplo de la clave de documento con ejercicio de
cuatro dígitos frente a la forma implementada de dos dígitos), que queda
registrada en este documento.
