# ADR-042: El contrato REST habla tokens de dominio; los códigos físicos de Wingest viven en la infraestructura

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-06 |
| **Alcance** | `shared/`: el value object `ProductVatType` (`shared/domain/valueobjects/tax/ProductVatType.java`), el nuevo traductor `ProductVatTypeColumnTranslator` (`shared/infrastructure/erp/wingest/tax/`) y el mensaje de `InvalidProductVatTypeException`. `catalog/`: `ProductDto`, `ProductApplicationMapper`, `ProductEntityMapper`, `ProductEntity`. `sales/`: `BillingSeries`, `SalesNoteDto`, los tres DTO de IVA, `SalesNoteDtoMapper`, `BillingSeriesColumnTranslator`, `SalesNoteIdentificationMapper`, `SalesNoteEntityIdentification`, `SalesNoteLinePricingMapper`, `SalesNoteVatTramos`, `ShippingDetails`, `DocumentVatRates`, `SalesNote`, `WingestSalesNoteGateway`. `app/`: el smoke test de arranque. `customer/`, `provider/`, `purchasing/`, `test-support/`: sin cambios de producción. |
| **Modifica** | **Enmienda** [ADR-024](./ADR-024-english-only-codebase-language-convention.md) **§2.3** (el patrón "separar el wire value del identificador Java" deja de aplicarse a los wire values que no son traducciones: aquí el wire value **es** el identificador) y **§3.2** (el precedente de `catalog/ProductType`, ya desacoplado por ADR-041). **Enmienda** [ADR-041](./ADR-041-product-type-english-wire-contract.md) **§1.3** (que declaraba `ProductVatType` fuera de alcance "porque su `code` es el valor físico de la columna") y **§3.2** (que reservaba la separación código/nombre para "valores físicos de Wingest"). El resto de ADR-024 y ADR-041 sigue vigente. No modifica ADR-001 a ADR-040 ni ADR-041 §2. |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture) y §7 (testing); [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) y [ADR-021](./ADR-021-shared-wingest-mapping-utilities.md) (las utilidades de mapeo Wingest transversales viven canónicamente en `shared/infrastructure/`); [ADR-027](./ADR-027-resolucion-agente-comercial-codrep.md) (**precedente directo**: el catálogo de `CODREP` se traduce en `shared/infrastructure/erp/wingest/commercial/`, no en el dominio); [ADR-028](./ADR-028-unificacion-mapeo-formas-pago-wingest.md) (precedente de traducción en el adaptador); [ADR-041](./ADR-041-product-type-english-wire-contract.md) (el token de wire del tipo de producto es su nombre de constante); [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md) (ninguna capa `application` importa `infrastructure`); |
| **Enmiendas** | §7 E1 — el motor de auditoría compartido entra en el alcance de la regla: el `field` de una discrepancia es un token semántico, nunca una columna física. |
| **Tracking** | [`odd/tasks/wire-contract-decouple-wingest-codes.md`](../../../odd/tasks/wire-contract-decouple-wingest-codes.md) |

---

## 1. Contexto

### 1.1 Los dos hallazgos

La revisión del contrato REST público con Datom dejó dos hallazgos del mismo tipo:

- **H1 — la categoría de IVA**. Los DTO de `catalog/` (`ProductDto`) y de `sales/`
  (`SalesNoteVatRateDto`, `SalesNoteLineTaxInfoDto`, `SalesNoteVatBreakdownLineDto`)
  exponían y parseaban los **códigos físicos** de la columna `TIPIVAART` de Wingest:
  `"N"`, `"R"`, `"S"`, `"L"`, `"T"`. El enum de dominio `ProductVatType` era, a la vez,
  el modelo de dominio y la tabla de traducción física, y su `code()` era el accessor que
  los DTOs emitían.
- **H3 — la serie de facturación**. `BillingSeries` (`sales/.../domain/valueobjects/`)
  era dueño del entero físico de la columna `SERFAC` (`1`, `2`, `3`), y `SalesNoteDto`
  viajaba ese entero por el contrato.

El defecto no era estética: el contrato público del bridge estaba atado al alfabeto del
ERP externo. Un consumidor del REST tenía que saber qué escribe Wingest para hablar con
Datom, y cualquier cambio en la taxonomía del ERP habría roto el contrato de Datom sin
que nadie lo hubiera pedido.

### 1.2 La premisa que estaba mal: `TIPIVACL2` no es la columna de IVA

Ambos hallazgos se enunciaban sobre `TIPIVACL2`. **Es incorrecto**, y la distinción no
es cosmética:

| Columna | Qué guarda | Quién la escribe |
|---|---|---|
| `TIPIVACL2` | **Tipo de residencia** (1=ES, 2=UE, 3=no-UE, 4=Canarias) | `customer/`, `provider/` |
| `TIPIVAART` | **Categoría de IVA** (`char(1)`) | `catalog/` (`articulo`), `sales/` (`albfacli`) |

`TIPIVACL2` no se toca en este ADR. El nombre equivocado ya circulaba por la prosa de
[ADR-041](./ADR-041-product-type-english-wire-contract.md) §1.3 y por las tareas
`product-type-english-contract.md`, `sales-note-enums-case-insensitivity.md` y
`product-vat-type-english-descriptions.md`; este ADR lo deja asentado.

### 1.3 Lo que ADR-041 dejó a propósito

ADR-041 (§1.3) excluyó `ProductVatType` de aquel cambio con una razón explícita: *"su
`code` (`N`, `R`, `S`, `L`, `T`) **no** es un wire value de Datom, es el valor físico de la
columna Wingest `TIPIVAART`"*. Y su §3.2 reservó la separación código/nombre para "valores
físicos de Wingest".

Esa reserva era correcta **en el dominio** —el enum tenía que saber qué escribir en la
columna— pero erró en el punto clave: al dejar el `code` **dentro del enum de dominio**,
y al emitirlo desde los DTOs, convirtió un detalle de infraestructura en el contrato
público. H1 y H3 son ese follow-up: la separación código/nombre no desaparece, **cambia de
capa**.

### 1.4 La decisión de nomenclatura

El enunciado original pedía `STANDARD`, `REDUCED`, `SUPER_REDUCED`, `EXEMPT`,
`SUPER_REDUCED_SPECIAL`. El owner eligió **`SPECIAL`** para el código `L` (opción A), por
tres razones verificables en el repo:

1. `L` es el **tramo 4** de `albfacli` (`SalesNoteVatTramos`): una tarifa especial **con
   base imponible**, no una exención (0%).
2. `EXEMPT` ya estaba ocupado en el dominio de ventas por `VatExemption.EXEMPT`
   (`sales/.../domain/valueobjects/VatExemption.java`), que significa **exención a nivel
   de documento** (régimen fiscal `R3`/`R4`/… → 0%): otro concepto, en el mismo módulo.
   Nombrar `EXEMPT` a una categoría de IVA de producto habría creado una colisión
   semántica dentro del dominio de ventas.
3. `docs/design/sales/sales-note-domain-design.md` §3.6 documentaba `L` = "Especial".

`STANDARD` para `N` es un sinónimo directo de "tarifa general" y no requirió decisión.

## 2. Decisión

**El contrato REST público habla exclusivamente tokens de dominio en inglés semánticos, y
el conocimiento del formato físico de Wingest baja a la capa de infraestructura, a un
traductor por columna.** El token de wire es el **nombre de la constante** del enum de
dominio, igual que en `ProductType` tras ADR-041.

### 2.1 H1 — `ProductVatType` y `TIPIVAART`

**El dominio.** `ProductVatType` pierde el campo `code` y sus accessors `code()`,
`fromCode(String)` y `findByCode(String)`. Sus constantes pasan a ser los tokens
canónicos y el enum expone la resolución del token de wire:

```java
public enum ProductVatType {

    STANDARD,
    REDUCED,
    SUPER_REDUCED,
    SPECIAL,
    SUPER_REDUCED_SPECIAL;

    public static ProductVatType parse(String raw) {
        return findByValue(raw)
                .orElseThrow(() -> new InvalidProductVatTypeException(raw));
    }

    public static Optional<ProductVatType> findByValue(String value) {
        // trim + toUpperCase(Locale.ROOT): el token se resuelve sin distinguir mayúsculas
    }
}
```

`parse` es **estricto** (lanza `InvalidProductVatTypeException` → **422**) y `findByValue`
es **tolerante** (`Optional.empty()`). El parseo sigue siendo tolerante a mayúsculas y
minúsculas, con `trim()`.

**La infraestructura.** El nuevo `ProductVatTypeColumnTranslator`
(`shared/infrastructure/erp/wingest/tax/`) es el **único** propietario de la
correspondencia con `TIPIVAART`:

| `ProductVatType` | `TIPIVAART` |
|---|---|
| `STANDARD` | `N` |
| `REDUCED` | `R` |
| `SUPER_REDUCED` | `S` |
| `SPECIAL` | `L` |
| `SUPER_REDUCED_SPECIAL` | `T` |

`toColumn(ProductVatType)` escribe; `toDomain(String)` lee de forma **tolerante** (nulo,
en blanco o código desconocido → `Optional.empty()`), porque `TIPIVAART` tiene `DEFAULT ''`
en Wingest y las filas escritas antes de que existiera el tipo llevan un valor en blanco
que no es un código válido (ADR-007: la lectura degrada, no falla).

Su ubicación no es arbitraria: es el **precedente de ADR-027**
(`shared/infrastructure/erp/wingest/commercial/AgentColumnTranslator` +
`WingestAgentCode`), y la razón canónica es ADR-021 —las utilidades de mapeo Wingest
transversales a `catalog/` y `sales/` viven en `shared/infrastructure/`.

**Los consumidores.** `catalog/` y `sales/` escriben y leen `TIPIVAART` **sólo** a través
del traductor (`ProductEntityMapper`, `SalesNoteLinePricingMapper`). Los mappers de
aplicación (`ProductApplicationMapper`, `SalesNoteDtoMapper`) resuelven el token con
`ProductVatType.parse(...)` y emiten `vatType().name()`: **no importan `infrastructure`**, y
el guard test `ApplicationLayerDependencyTest` de ambos módulos lo verifica.

### 2.2 H3 — `BillingSeries` y `SERFAC`

**El dominio.** `BillingSeries` pierde el entero físico: sin `code` (y su accessor), sin
`findByCode(int)` y sin `fromCode(int)`. Sus constantes (`MAIN`, `RECTIFYING`,
`REVERSE_CHARGE`) son los tokens de wire. El accessor `description()` **también
desaparece**: no tenía ningún consumidor en producción (sólo su propio test unitario) y,
con el token de wire igual al nombre de la constante, era una segunda fuente de verdad
para el mismo hecho — el mismo argumento DRY que ADR-041 aplicó al borrar `code()` de
`ProductType`.

**La infraestructura.** El nuevo `BillingSeriesColumnTranslator`
(`sales/.../infrastructure/erp/wingest/mapper/billing/`) es el único propietario de la
correspondencia con `SERFAC` (`MAIN`→1, `RECTIFYING`→2, `REVERSE_CHARGE`→3), con lectura
tolerante (`null` o entero desconocido → `Optional.empty()`). `SalesNoteIdentificationMapper`
escribe y lee `SERFAC` **sólo** a través del traductor, conservando el
`orElse(BillingSeries.MAIN)` de la rehidratación, y `SalesNoteEntityIdentification` deja
de hardcodear el `1` por defecto para tomarlo del traductor.

**El contrato.** `SalesNoteDto.series` cambia de `Integer` a `String` y documenta
`MAIN | RECTIFYING | REVERSE_CHARGE`. La entrada se resuelve con el helper genérico
`enumValue(...)` que `SalesNoteDtoMapper` ya usaba para `vatExemption`, `transportType` y
`pricing.discount.kind` —el token de wire es el nombre de la constante, normalizado antes
de resolverse—; la salida emite `series.name()`.

### 2.3 La frontera que queda

```
  Datom ──REST──► application/dto  ──parse──►  domain/valueobject  ──►  infrastructure/mapper ──►  infrastructure/entity
                   (String token)              (semantic enum)                              (TIPIVAART / SERFAC)
                                                ▲
                                                │ el traductor (shared/infrastructure) es el único que conoce el código físico
```

El dominio no conoce ningún código físico. La capa `application` no conoce ningún código
físico y no importa `infrastructure`. La columna física y su alfabeto tienen **un** dueño.

### 2.4 Lo que NO cambia

- **Las columnas**: `articulo.TIPIVAART`, `albfacli.TIPIVAART` y `albfacca.SERFAC` siguen
  guardando exactamente lo que guardaban.
- **Los seeds y el DDL**: `app/src/main/resources/data.sql` y
  `test-support/src/main/resources/seed/wingest-articulo.sql` siguen insertando
  `TIPIVAART = N'N'`; `sales/src/test/resources/ddl/albfacca.sql` sigue declarando
  `SERFAC numeric(2,0)`. Son valores de columna, no valores de wire.
- **La auditoría** (RF-7d): `SalesNoteAuditSnapshotMapper` sigue comparando `TIPIVAART` y
  `SERFAC` crudos, que es exactamente lo que debe comparar un comparador de columnas
  físicas.
  > **Enmendado por §7.1 (E1):** el motor de auditoría es ahora **vendor-neutral**: la
  > columna comparada se identifica por su **clave semántica** (`AuditColumnKey`) y el
  > nombre físico queda confinado al mapper de infraestructura.
- **El tramo fiscal**: `SalesNoteVatTramos` mantiene la numeración 1..5 y su orden.
- **`customer/` y `provider/`**: no consumen `ProductVatType` (verificado). El `SERFAC` de
  `clientes` (`CustomerEntityOthersFields.DEFAULT_SERFAC = 1`) es la serie de facturación
  **del cliente**, un concepto distinto en otro módulo: no se toca.
- **La forma de los errores 4xx/5xx**: un token desconocido sigue siendo **422**, con la
  misma jerarquía de errores (`InvalidProductVatTypeException` para el IVA,
  `InvalidSalesNoteValueException` para la serie).

## 3. Consecuencias

### 3.1 Positivas

- **El contrato REST ya no depende del ERP externo.** Un consumidor del REST de Datom
  necesita un vocabulario de negocio (`STANDARD`, `REDUCED`, `MAIN`), no el alfabeto de
  Wingest.
- **El dominio vuelve a ser agnóstico.** `ProductVatType` y `BillingSeries` describen
  hechos de negocio; el formato externo vive en la capa que debe conocerlo.
- **Un solo dueño por dato físico.** Antes, el código físico estaba en el enum de dominio
  y era leído desde los DTOs por el `application`; ahora está en un traductor, con un
  test que lo cubre.
- **El cambio de taxonomía del ERP deja de ser un cambio de contrato.** Si Wingest
  renumerase `TIPIVAART`, el cambio queda contenido en un traductor.
- **Simetría con el precedente.** El repositorio tiene ya tres tradutores de columna
  (`AgentColumnTranslator`, `PaymentConditionsColumnTranslator`, `VatRegimeColumnTranslator`);
  el de IVA y el de serie completan el patrón en lugar de inventar uno nuevo.

### 3.2 Negativas

- **Los payloads que usaban los códigos físicos dejan de funcionar** (422). Es el coste
  esperado de un contrato sin consumidor desplegado (ADR-041 §1.2 ya lo/setup: Datom no
  tiene implementación en producción y todo el tráfico se prueba con Postman).
- **El enum de dominio ya no se puede usar para escribir en la columna directamente.**
  Quien necesite el valor físico pasa por el traductor. Es intencionado.
- **`BillingSeries` pierde `description()`**, que era un accessor público aunque sin
  consumidores de producción.

### 3.3 Neutras

- La persistencia en Wingest no cambia.
- La forma de los errores 4xx/5xx no cambia.
- `customer/`, `provider/` y `purchasing/` no cambian.

## 4. Alternativas descartadas

### 4.1 Mantener los códigos físicos en el wire

**Descartada.** Es el estado que este ADR elimina: ata el contrato de Datom al ERP
externo y hace que cada cambio de taxonomía en Wingest sea un cambio de contrato.

### 4.2 Dejar el `code` en el enum de dominio y no exponerlo (sólo no emitirlo)

**Descartada por incompleta.** El enum seguiría siendo dueño del formato físico, y
`application` seguiría necesitando `code()` para el camino inverso. El conocimiento del
formato externo se habría quedado a medio camino: en el dominio, que es donde no debe
estar.

### 4.3 Traducir en el borde de entrada (patrón de ADR-028 para las formas de pago)

**Descartada.** El patrón de ADR-028 resuelve el caso "el wire value **no** es el
identificador del dominio" (el código `FORPAG` frente al `PaymentMethodName`). Aquí el
wire value **es** el identificador del dominio: la traducción que hace falta es la del
**valor físico**, y su sitio natural es el adaptador de persistencia, no el borde de
entrada. Traducir en el borde exigiría, además, un `application → infrastructure` import
que el guard test de `catalog/` y `sales/` prohíbe.

### 4.4 `EXEMPT` para el código `L`

**Descartada por el owner** (§1.4): `L` es el tramo 4, una tarifa especial con base
imponible, y `EXEMPT` ya significa otra cosa en el dominio de ventas
(`VatExemption.EXEMPT`).

### 4.5 Un segundo enum con los códigos físicos en `shared/infrastructure/`

**Descartada.** Reintroduciría la duplicación que ADR-041 eliminó al borrar `code()` de
`ProductType`: dos listas de cinco constantes que hay que mantener sincronizadas, sin
ninguna ventaja. El traductor con dos `Map` privados —una por dirección— cumple la misma
función con una sola lista.

## 5. Verificación

- [x] `ProductVatTypeTest` — los cinco tokens por `name()`; `parse` resuelve sin
      distinguir mayúsculas (`"reduced"`, `" REDUCED "`); `parse` lanza
      `InvalidProductVatTypeException` ante `null`, blanco, desconocido y los **códigos
      físicos legacy** (`"N"`, `"R"`, `"S"`, `"L"`, `"T"`); `findByValue` devuelve
      `Optional.empty()` en esos mismos casos.
- [x] `ProductVatTypeColumnTranslatorTest` — ida y vuelta de los cinco tipos, los
      valores físicos exactos, la lectura tolerante (nulo, blanco, desconocido) y el
      `toColumn` de cada constante.
- [x] `BillingSeriesColumnTranslatorTest` — ida y vuelta de las tres series, los enteros
      exactos `1`/`2`/`3` y la lectura tolerante.
- [x] `ProductApplicationMapperTest`, `SalesNoteDtoMapperTest` — el DTO emite el token;
      el token se resuelve sin distinguir mayúsculas; un token desconocido conserva la
      forma de error (`InvalidProductVatTypeException` / `InvalidSalesNoteValueException`).
- [x] `ProductSyncFlowTest` — `"vatType": "N"` (código físico legacy) → **422**.
- [x] `ProductEntityMapperTest`, `SalesNoteLinePricingMapperTest`,
      `WingestCatalogGatewayIT`, `WingestSalesNoteGatewayIT`,
      `SalesNoteEntityMapperTest` — la capa física sigue escribiendo y leyendo `TIPIVAART`
      (`"N"`, `"R"`) y `SERFAC` (`1`, `2`) exactamente igual que antes.
- [x] `./mvnw clean test` — reactor completo en verde: test-support 47, shared 926,
      customer 547, provider 467, catalog 140, sales 785, app 23 (0 fallos, 0 errores,
      0 skipped).
- [x] `./mvnw verify` — reactor completo en verde, incluidos los `*IT` contra SQL Server
      real con Testcontainers (shared 34 IT, customer 31 IT, provider 8 IT, catalog 8 IT,
      sales 43 IT).
- [x] `ApplicationLayerDependencyTest` de `shared/`, `catalog/` y `sales/` — ninguna capa
      `application` referencia un paquete `infrastructure`.
- [x] `grep -rn '"vatType": "(N|R|S|L|T)"\|"series": [0-9]'` sobre `catalog/src` y
      `sales/src` — sin hits.

## 6. Seguimiento

- **`docs/design/sales/sales-note-lines.svg`** todavía dibuja el enum anterior
  (`SPECIAL("L", "Especial")`). Los diagramas de `docs/design/` los valida el owner
  (AGENTS.md §10) y **no se han re-renderizado**: es una tarea del owner, no del puente.
  El `.md` del mismo directorio (§3.6) sí se ha actualizado.
- **Los payloads de Postman** y los documentos de integración que usen `"N"`/`"R"`/`"S"`/
  `"L"`/`"T"` o `"series": 1` deben migrarse a los tokens nuevos antes de que Datom
  empiece a consumir el contrato. **Migrados en este ADR**: los tres payloads del
  script de auditoría (`scripts/sales-audit/payloads/note-910{1,3,5}.json`) y los dos
  documentos de payloads (`docs/design/sales/sales-note-postman-payloads.md` y
  `docs/design/sales/sales-note-audit-postman-payloads.md`), que son la fuente de la que
  el script copia. El generador (`build-payloads.py`) no fijaba ningún código físico, así
  que no ha necesitado cambios.
- **`InvalidProductVatTypeException`**: su mensaje (user-facing, 422) ya lista los tokens
  ingleses. ADR-024 §2 mantiene la excepción de idioma para los mensajes de error, así que
  la prosa puede seguir en español si el owner lo prefiere; hoy el mensaje está en inglés
  porque el resto de la jerarquía de errores del repo lo está.

---

## 7. Enmiendas

### 7.1 E1 — El motor de auditoría también habla tokens semánticos

> **Enmienda:** §2.3 (la frontera que queda) y §2.4 (lo que NO cambia). **No
> cambia** el conjunto de columnas comparadas ni la granularidad de la
> comparación.

**Decisión enmendada.** La regla de esta ADR —*el contrato REST público habla
exclusivamente tokens de dominio en inglés semánticos*— se extiende al
**motor de auditoría compartido** (`shared/application/audit/`), que hasta
ahora era la única excepción: el `field` de una discrepancia exponía el
**nombre de la columna física** de Wingest (`CODCLI`, `lines[3].CANPED`).

| Antes (nombre físico) | Ahora (token semántico) |
|---|---|
| `"CODCLI"` | `"CUSTOMER_CODE"` |
| `"TOTFAC"` | `"TOTAL_AMOUNT"` |
| `"lines[3].CANPED"` | `"lines[3].ORDERED_QUANTITY"` |

**Por qué.** El `field` es parte del contrato REST público de la auditoría
(RF-7d en `sales/`, RF-8d en `purchase/`), y por tanto está sujeto a esta
ADR. Exponer `CODCLI` ataba el contrato de Datom al alfabeto de Wingest
exactamente como lo hacían `TIPIVAART` y `SERFAC`.

**Cómo.** El motor compartido es **vendor-neutral**: sus mapas de columnas
van tipados por `AuditColumnKey` (`AuditSnapshot.columns` y
`AuditLineSnapshot.columns` son `Map<AuditColumnKey, AuditColumn>`), el
`AuditDiscrepancy.field` es un `AuditColumnKey`, y el renderizado del `field`
público (`KEY` en cabecera, `lines[N].KEY` en línea) vive en un solo sitio,
`AuditFieldLabel.of(...)`. El enum `AuditColumnKey` **no menciona** ningún
nombre de columna física.

**Dónde vive la traducción.** El nombre físico de la columna **desaparece
de la clave del mapa**, pero no del adaptador: los mappers de infraestructura
de cada módulo (`sales/.../wingest/mapper/snapshot/SalesNoteAuditSnapshotMapper.java`
y `purchase/.../wingest/mapper/snapshot/PurchaseNoteAuditSnapshotMapper.java`)
siguen leyendo los getters de la entidad y **traducen** cada columna física a
su clave semántica al construir la instantánea. La traducción es del
**adaptador**, nunca del motor: cambiar de ERP no toca el motor.

**Consecuencia para el consumidor.** El `field` del contrato es un cambio
**del valor** (columna física → token semántico), no de su forma: el JSON
sigue siendo una `String` con `KEY` en cabecera y `lines[N].KEY` en línea.

**Alcance.** `UnexpectedPurchaseNote` (lote de compra) conserva sus columnas
físicas por decisión explícita de ADR-046 §2.5 y **no** entra en esta
enmienda.
