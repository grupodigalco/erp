# ADR-071: Columnas de referencia auditables del albarán de venta: el código postal de envío y la forma de pago

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-20 |
| **Alcance** | `shared/application/audit/`: **una** clave de cabecera nueva en el vocabulario compartido `AuditColumnKey` (`DELIVERY_POSTAL_CODE`) y la **reutilización** de la clave ya existente `PAYMENT_METHOD` (hoy usada sólo por `purchase`) para `FORPAG`. El motor de comparación de `shared/` **no cambia**. `sales/`: el auditor (`SalesNoteAuditor`) resuelve la `PostalCodeProjection` del catálogo de códigos postales, el puerto `ErpSalesNoteAuditGateway` la recibe en `expectedSnapshot`, el mapper de entidad expone la sobrecarga con proyección y `SalesNoteAuditSnapshotMapper` emite las dos columnas comparables. Sin cambios en `purchase/`, `customer/`, `provider/`, `catalog/` ni `app/`. |
| **Modifica** | No modifica ADR-001 a ADR-070. **Enmienda** ADR-040 §2.6 y §2.10 (el conjunto comparable de columnas de cabecera: `CODPOSENV` y `FORPAG` salen de la lista de columnas de sólo escritura) y ADR-066 §1.4 (la auditoría ya no queda fuera del alcance de la canonicalización del código postal de envío). **Aplica** ADR-005 y ADR-023 (la proyección es el contrato de salida de una capacidad y vive en la capa de aplicación), ADR-009 (el truncado se aplica en el escritor), ADR-016/ADR-017 (política de código postal por país), ADR-022 (la referencia canónica viaja como proyección hasta la persistencia), ADR-025 (el estado de facturación lo pone Wingest), ADR-028 (`FORPAG` se compara por código; el nombre viene del catálogo), ADR-035 (la rehidratación es el camino de lectura de producción) y ADR-063 (`purchase` no tiene dirección de envío). |
| **Decisiones relacionadas** | [ADR-022](./ADR-022-payment-method-reference-projection-to-persistence.md) (la proyección viaja hasta la persistencia); [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md); [ADR-025](./ADR-025-estado-facturacion-albaranes-wingest.md) §2 (el estado de facturación lo pone Wingest); [ADR-028](./ADR-028-unificacion-mapeo-formas-pago-wingest.md) (`FORPAG` por código, el nombre del catálogo); [ADR-032](./ADR-032-verificacion-existencia-forma-pago-antes-de-persistir-albaran.md) (422 `payment_method_not_found`); [ADR-035](./ADR-035-respuesta-sincronizacion-albaran-rehidratado.md) (la rehidratación es *lossy*); [ADR-040](./ADR-040-auditoria-consistencia-albaran-venta-wingest.md) §2.6 y §2.10 (el conjunto comparable y sus reglas); [ADR-058](./ADR-058-taxonomia-canonica-de-excepciones-y-contrato-http-global.md) (taxonomía canónica de excepciones); [ADR-063](./ADR-063-paridad-estructural-y-de-reglas-de-negocio-albaran-compra-ventas.md) (`purchase` no tiene dirección de envío); [ADR-066](./ADR-066-verificacion-canonicalizacion-codigo-postal-envio-albaran-venta.md) §1.4 (la auditoría no decidía el código postal) |
| **Enmiendas** | §6 E1 — ADR-040 §2.6: `CODPOSENV` y `FORPAG` salen de la enumeración de columnas de sólo escritura y pasan al conjunto comparable de la cabecera; §6 E2 — ADR-040 §2.10: la regla de comparación de `CODPOSENV` pasa a ser "valor canónico del catálogo, EXACT" y se añade la regla de `FORPAG`; §6 E3 — ADR-066 §1.4: el bullet "no decide la auditoría" queda enmendado: `CODPOSENV` **sí** se compara, contra el código canónico del catálogo. |
| **Tracking** | [`odd/tasks/sales-audit-reference-columns.md`](../../../odd/tasks/sales-audit-reference-columns.md) |

---

## 1. Contexto

### 1.1 El síntoma

La auditoría de consistencia del albarán de venta (`RF-7d`, ADR-040) **no detecta**
un cambio del código postal de la dirección de envío (`albfacca.CODPOSENV`)
hecho directamente en la base de datos del ERP externo. El informe sale limpio
mientras la columna persistida ya no es la que el bridge escribió.

La misma ceguera afecta a la **forma de pago** (`albfacca.FORPAG`): el auditor ya
resuelve la `PaymentMethodProjection` para construir el lado esperado
(`SalesNoteAuditor.java:28`), pero la columna no está en el conjunto comparable,
así que el código de forma de pago persistido **nunca** se compara.

### 1.2 La causa verificada: cobertura, no un bug del comparador

La ceguera **no** está en el motor de comparación:

- `AuditColumnKey`
  (`shared/src/main/java/com/digalco/erp/shared/application/audit/AuditColumnKey.java`)
  no tiene **ninguna** clave de código postal, dirección, ciudad ni provincia:
  su bloque de cabecera tiene 59 claves (de las que `sales` usa 56, ADR-040
  §2.6) y ninguna es la de `CODPOSENV`.
- `SalesNoteAuditSnapshotMapper` construye **ambos** lados de la instantánea (el
  esperado y el real) y su método `headerColumns` **nunca emite** esa columna.
  La entidad **sí** la carga (`SalesNoteEntityShipping.codposenv`, mapeada sobre
  `albfacca`): no hay carga perezosa ni un problema de query; simplemente nadie
  la lee al construir la instantánea.
- `AuditSnapshotComparator` es una igualdad de cadenas tras `strip()`, sin listas
  de exclusión ni traductores por columna; `AuditColumnKind` sólo distingue
  `EXACT` de `TRUNCATABLE` y el tipo lo decide el builder de la instantánea.

⇒ La ceguera es de **cobertura del vocabulario y de la emisión de columnas**, no
un defecto del comparador. El motor compartido **no cambia**.

### 1.3 La coherencia con ADR-040 y ADR-066, y la contradicción interna

El comportamiento actual **es** el que documentan las ADRs previas, y por eso
mismo es un defecto de cobertura y no un descuido:

- **ADR-040 §2.6** enumera `CODPOSENV` y `FORPAG` entre las 45 columnas de
  cabecera de **sólo escritura** excluidas de la comparación.
- **ADR-066 §1.4** dice literalmente: *"No decide la auditoría: el snapshot de
  auditoría no incluye el bloque de envío, así que `CODPOSENV` no se compara
  (ADR-040)"*.

Pero **ADR-040 §2.10** —la tabla de reglas de comparación— **sí** lista
`CODPOSENV` entre los textos truncados comparables (tope 10,
`SalesNoteDefaults.CODPOSENV_MAX`), y **sí** lista `FORPAG` con la regla "se
compara el **código**; el nombre viene de la proyección del catálogo". La
contradicción interna entre §2.6 y §2.10 de la misma ADR es el síntoma
documental del problema: dos secciones del mismo documento afirman cosas
incompatibles sobre la misma columna.

### 1.4 La bisagra: ADR-066 cambió la premisa

Antes de ADR-066, `CODPOSENV` guardaba el valor **crudo** que mandaba Datom. Hoy
el bridge escribe el **código postal canónico** del catálogo `CODPOS` de Wingest
(ADR-066 §2.2: la proyección manda y el valor del dominio es el fallback), y ese
catálogo es **consultable** a través de la API pública
`LocatePostalCodeUseCase` de `shared/`, con la política por país de ADR-016 y
ADR-017.

Es decir: la columna pasó de ser un valor opaco a ser un valor **derivable** de
un catálogo disponible en el momento de auditar. La condición que la excluía
dejó de darse.

### 1.5 El límite físico de la dirección

`albfacca` **no tiene** columnas para calle, piso, ciudad ni provincia:
`CODPOSENV` es el único campo de dirección que persiste (ADR-066 §1.4), y el
read path sigue devolviendo `deliveryAddress == null` (ADR-035). La auditoría no
puede —ni debe— rehidratar la dirección completa: sólo puede confrontar el
único código postal que el ERP externo conserva.

### 1.6 Las 43 columnas write-only restantes

Las demás columnas de sólo escritura (`NETO`, `TOTCOS`, `CODZONENV`, `TARCLI`,
`IDVENTA`, `EJEFAC`, `NUMFAC`, …) siguen ciegas, y **la mayoría no deben
entrar**: Wingest las recalcula o las deriva, así que su valor persistido no es
una función del documento que envía Datom. La comparación de una columna
recalculada no detectaría una desviación del bridge, sino una diferencia de
aritmética interna del ERP externo.

---

## 2. Decisión

### 2.1 D1 — Criterio general: qué es una columna de `albfacca` auditable

Una columna de `albfacca` es **auditable** si y sólo si cumple **las tres**
condiciones:

| | Condición | Por qué |
|---|---|---|
| (a) | Su valor persistido se deriva de forma **determinista** del documento que envía Datom **o** de un catálogo consultable | Sin esa derivación no hay un "lado esperado" que construir: cualquier comparación sería una conjetura |
| (b) | El ERP externo **no** la recalcula ni la deriva | Si Wingest la recalcula, el valor persistido es suyo, no del bridge: compararlo mediría la aritmética de Wingest, no la fidelidad del bridge |
| (c) | Es **reconstruible en el momento de auditar** | El lado esperado se construye en el instante de la auditoría; si el valor no se puede reconstruir entonces, la columna no es comparable |

El criterio es **extensible**: otras columnas de sólo escritura podrán auditarse
en el futuro si cumplen las tres condiciones. No es una lista cerrada de dos
nombres, es una regla.

**Aplicación a las columnas de hoy:**

| Columna | (a) derivable | (b) no recalculada | (c) reconstruible | Veredicto |
|---|---|---|---|---|
| `CODPOSENV` | ✅ desde ADR-066: el código canónico del catálogo `CODPOS` | ✅ | ✅ (`LocatePostalCodeUseCase`) | **Auditable** |
| `FORPAG` | ✅: el código de la `PaymentMethodProjection` | ✅ | ✅ (`SalesNotePaymentMethodResolver`) | **Auditable** |
| `NETO`, `TOTCOS` | ❌ (el read path recalcula la base imponible) | ❌ (Wingest los recalcula) | — | No auditable |
| `CODZONENV`, `TARCLI` | ❌ | ❌ (las deriva Wingest) | — | No auditable |
| `IDVENTA` | ❌ (es una secuencia técnica de Wingest, ADR-026) | ❌ | — | No auditable |
| `EJEFAC`, `NUMFAC` | ❌ (los pone Wingest al facturar, ADR-025) | ❌ | — | No auditable |

### 2.2 D2 — El lado esperado es el valor **canónico**, no el texto crudo de Datom

El lado esperado de `CODPOSENV` **no** es el código postal que envió Datom, sino
`projection.postalCode()` del catálogo `CODPOS`, con la misma política por país
del sync (ADR-016/ADR-017: coincidencia por contenido, España estricta, fallback
por país en PT y el resto).

*Por qué:* es la única definición del valor que **hoy persistiría** el escritor.
La auditoría confronta el estado persistido con el estado que el bridge
produjo; si el esperado fuese el texto crudo, cualquier albarán cuyo catálogo
canonicalice distinto de lo que envió Datom discreparía de forma sistemática y
falsa. La columna almacenada **es** la canónica, luego la canónica es el
esperado.

### 2.3 D3 — Simetría total con la forma de pago: 422 `postal_code_not_found`

Si el catálogo **no resuelve** el código postal, la auditoría responde **422
`postal_code_not_found`**, exactamente igual que ya hace con la forma de pago
(`payment_method_not_found`).

El auditor resuelve el código postal con `SalesNotePostalCodeResolver`
(`sales/note/application/usecase/`), que ya existe (ADR-066 §2.1), con el mismo
patrón que `SalesNotePaymentMethodResolver`: el auditor resuelve **las dos**
referencias antes de construir el lado esperado.

*Por qué:* una auditoría que puede decir "tu forma de pago no existe en el ERP"
y no puede decir "tu código postal no existe en el ERP" es asimétrica por
accidente, no por diseño. La asimetría desaparece cuando ambas columnas
comparten el mismo tratamiento: catálogo consultable → 422 `*_not_found`.

### 2.4 D4 — `FORPAG` entra en la misma feature, con clave `PAYMENT_METHOD`

`FORPAG` se incorpora **en la misma feature** que `CODPOSENV`, con la clave
semántica **`PAYMENT_METHOD`** del vocabulario compartido. La comparación es del
**CÓDIGO**, nunca del nombre: el nombre viene de la descripción del catálogo
(`FORPAG.des`), no de la columna (ADR-028).

*Por qué:* `PAYMENT_METHOD` **ya existe** en `AuditColumnKey` y ya la usa
`purchase` (`PurchaseNoteAuditSnapshotMapper.java:68`) para su `FORPAG`. Es la
misma columna física con el mismo significado: reutilizar la clave mantiene el
vocabulario compartido coherente y hace que las dos auditorías (venta y compra)
expongan el mismo `field` para el mismo dato. No se crea una clave nueva para
el mismo concepto.

### 2.5 D5 — Severidad `EXACT` (discrepancia `ERROR`)

Las dos columnas se declaran **`AuditColumnKind.EXACT`**, no `TRUNCATABLE`.

*Por qué:* el escritor **ya trunca** `CODPOSENV` a `CODPOSENV_MAX` (10) y la
columna física es `≤ 10`, de modo que **ambos lados llegan truncados**: una
discrepancia es real, no un artefacto de truncado. El comparador deriva la
severidad del tipo (`TRUNCATABLE → WARNING`, `EXACT → ERROR`), así que `EXACT`
produce una discrepancia de severidad **`ERROR`** (`HEADER_FIELD_MISMATCH`).

### 2.6 D6 — El ruido del histórico se acepta; no hay backfill

Las notas escritas **antes** de ADR-066 pueden discrepar legítimamente: el
catálogo canonicaliza de forma distinta de lo que quedó almacenado en su día.
Esas diferencias se reportan como **discrepancias legítimas** del informe, con
severidad `ERROR`.

**No se hace backfill** de las filas históricas.

*Por qué:* el backfill exigiría escribir en el ERP externo desde una capacidad
de diagnóstico de sólo lectura, y decidiría —sin dato— qué código "era el
correcto" para una nota cuyo catálogo ha cambiado desde entonces. El ruido es
acotado (sólo las notas anteriores a ADR-066) y es información útil: le dice a
Datom qué notas quedaron con un código postal que el ERP ya no reconoce.

### 2.7 D7 — La auditoría sigue siendo de sólo lectura

La auditoría **no escribe nada**: ni filas, ni contadores, ni secuencias
técnicas. El script `scripts/seed-and-test-sales-audit.sh` permanece
**estrictamente de sólo lectura**, y **no** se le propone mutar la base de datos.

La cobertura de la **mutación** de la base de datos (cambiar `CODPOSENV` o
`FORPAG` en la fila y comprobar que la auditoría lo detecta) vive en el test de
integración `WingestSalesNoteAuditGatewayIT`, que es donde puede mutar sin
convertir un script de apoyo en una herramienta de escritura sobre producción.

### 2.8 D8 — `purchase` no se toca; las claves nuevas son simétricas

`purchase` **no cambia**: `albfaccp` no tiene columnas de dirección (ADR-063),
así que no hay `CODPOSENV` que auditar, y su `FORPAG` **ya** es comparable desde
ADR-063 §6.3 E3. La decisión afecta **sólo** a `sales`.

Las claves que entran en el vocabulario compartido de `shared/application/audit/`
son **simétricas** entre los dos módulos: `PAYMENT_METHOD` es la misma clave
para los dos, y `DELIVERY_POSTAL_CODE` es una clave **nueva** que no colisiona
con ninguna existente (`AuditColumnKey` no tenía ninguna clave de código
postal, dirección, ciudad ni provincia).

---

## 3. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| **Comparar el valor crudo que envía Datom** | El valor persistido es el **canónico** desde ADR-066: comparar el crudo discreparía de forma sistemática y falsa en toda nota cuyo catálogo canonicalice distinto, y no detectaría un desvío real del valor canónico (que es el que importa). |
| **Rehidratar la dirección completa y comparar calle/ciudad/provincia** | `albfacca` no tiene esas columnas (`CODPOSENV` es el único campo de dirección que persiste, ADR-066 §1.4) y el read path sigue devolviendo `deliveryAddress == null` (ADR-035). Rehidratar sería inventar datos que el ERP externo no conserva. |
| **Comparar un hash o una firma del documento** | Ocultaría el valor discrepante en el informe, que es justo lo que hace accionable el informe (Datom necesita saber *qué* y *cuál*). Además, el hash no evita la necesidad de reconstruir el lado esperado. |
| **Ampliar el snapshot a las 45 columnas write-only** | La mayoría **no cumple** las condiciones (b) y (c) de D1: Wingest las recalcula (`NETO`, `TOTCOS`, `EJEFAC`, `NUMFAC`, `IDVENTA`), luego compararlas mediría la aritmética del ERP externo y produciría falsos positivos sistemáticos. |
| **Degradar a `WARNING` cuando el catálogo no resuelve el código postal** | La severidad la decide el **tipo** de la columna (`EXACT → ERROR`), no la resueltud del catálogo. Un catálogo que no resuelve un código postal que el bridge **sí** escribió es una discrepancia real, no una duda: degradarla convertiría un 422 en un aviso silencioso. |
| **Comparar `CODPOSENV` sólo en el lado real (sin(expected))** | El comparador ya exige simetría: una columna presente en un lado y ausente en el otro es una discrepancia `ERROR` por sí misma. Emitir sólo el lado real convertiría una columna comparable en una columna phantom. |
| **Hacer la auditoría mutante (un `UPDATE` para "reparar" la fila)** | La auditoría es de sólo lectura por diseño (ADR-040 §4); una capacidad de diagnóstico que escribe deja de ser un diagnóstico. |

---

## 4. Consecuencias

### Positivas

- La auditoría **deja de ser ciega** ante dos cambios hechos directamente en la
  base de datos que son de los más frecuentes en la operación diaria: el código
  postal de envío y la forma de pago.
- El informe **gana dos claves** del mismo vocabulario que ya usa `purchase`:
  `DELIVERY_POSTAL_CODE` y `PAYMENT_METHOD`.
- El criterio de D1 es **extensible**: cualquier columna write-only futura que
  cumpla las tres condiciones puede entrar sin una nueva ADR de estructura.
- La simetría de D3 elimina la asimetría accidental entre forma de pago y
  código postal: los dos errores de catálogo se expresan igual (422
  `*_not_found`).
- La auditoría **sigue siendo de sólo lectura**: no toca contadores ni filas.

### Negativas / costes

- **Un 422 nuevo en el contrato de auditoría**: un albarán cuyo código postal de
  envío no exista en el catálogo no se puede auditar; responde 422
  `postal_code_not_found` en lugar de un informe. Es el precio de no comparar
  contra un valor inventado.
- **Ruido legítimo en el histórico** (D6): las notas anteriores a ADR-066
  pueden discrepar y se reportan con severidad `ERROR`. Sin backfill, ese ruido
  persiste hasta que Datom re-sincronice esas notas.
- **Una consulta al catálogo `CODPOS` por auditoría** de un albarán con
  dirección de envío: es el mismo coste que ya asume el sync.
- **La firma de un puerto cambia**: `ErpSalesNoteAuditGateway.expectedSnapshot`
  recibe además la `PostalCodeProjection`. El radio de impacto es el módulo
  `sales/` (el puerto tiene una sola implementación) y sus tests.
- El `application/` de `sales` consume **una** API pública más de `shared/`
  (`LocatePostalCodeUseCase`), que ya consumía para el sync (ADR-066): no es
  una dependencia nueva para el módulo.

### Neutras

- El **motor de auditoría de `shared/` no cambia**: ni el comparador, ni
  `AuditColumnKind`, ni la gramática del `field`. Sólo crece el vocabulario de
  claves.
- El **contrato HTTP no cambia de forma**: el `field` sigue siendo una `String`
  con la clave semántica; lo que aparece es **una clave más** en el `field` de
  las discrepancias.
- `purchase` **no cambia**: no hay dirección de envío que auditar y su `FORPAG`
  ya era comparable.
- El script `scripts/seed-and-test-sales-audit.sh` **sigue siendo de sólo
  lectura**.

---

## 5. Trazabilidad

- Requisito funcional: **`RF-7d`** — *Sales Delivery Note Consistency Audit*
  (`docs/requirements/SPEC.md`).
- Documento de seguimiento:
  [`odd/tasks/sales-audit-reference-columns.md`](../../../odd/tasks/sales-audit-reference-columns.md).

| Decisión | Tarea del documento de seguimiento | ADRs de los que depende |
|---|---|---|
| D1 — Criterio general de columna auditable | T1, T2 | [ADR-009](./ADR-009-politica-truncado-campos-sync-erp.md), [ADR-025](./ADR-025-estado-facturacion-albaranes-wingest.md), [ADR-026](./ADR-026-dualidad-contadores-wingest.md) |
| D2 — El lado esperado es el valor canónico | T3, T4 | [ADR-016](./ADR-016-per-country-postal-code-lookup-contract.md), [ADR-017](./ADR-017-lookup-codigos-postales-agnostico-del-erp.md), [ADR-022](./ADR-022-payment-method-reference-projection-to-persistence.md), [ADR-066](./ADR-066-verificacion-canonicalizacion-codigo-postal-envio-albaran-venta.md) |
| D3 — Simetría total con la forma de pago (422) | T3, T6 | [ADR-032](./ADR-032-verificacion-existencia-forma-pago-antes-de-persistir-albaran.md), [ADR-058](./ADR-058-taxonomia-canonica-de-excepciones-y-contrato-http-global.md) |
| D4 — `FORPAG` con clave `PAYMENT_METHOD` | T2, T4 | [ADR-028](./ADR-028-unificacion-mapeo-formas-pago-wingest.md), [ADR-063](./ADR-063-paridad-estructural-y-de-reglas-de-negocio-albaran-compra-ventas.md) |
| D5 — Severidad `EXACT` (`ERROR`) | T4, T5 | [ADR-009](./ADR-009-politica-truncado-campos-sync-erp.md) |
| D6 — Ruido del histórico, sin backfill | T6 | [ADR-066](./ADR-066-verificacion-canonicalizacion-codigo-postal-envio-albaran-venta.md) |
| D7 — La auditoría sigue siendo de sólo lectura | T5, T6 | [ADR-040](./ADR-040-auditoria-consistencia-albaran-venta-wingest.md) |
| D8 — `purchase` no se toca; claves simétricas | T2 | [ADR-063](./ADR-063-paridad-estructural-y-de-reglas-de-negocio-albaran-compra-ventas.md) |

| Criterio de aceptación | Test previsto |
|---|---|
| Cambiar `CODPOSENV` en la BD ⇒ `HEADER_FIELD_MISMATCH` con la clave `DELIVERY_POSTAL_CODE` y severidad `ERROR` | `WingestSalesNoteAuditGatewayIT` |
| Cambiar `FORPAG` en la BD ⇒ discrepancia con la clave `PAYMENT_METHOD` | `WingestSalesNoteAuditGatewayIT` |
| El lado esperado es el código canónico del catálogo, no el texto crudo de Datom | `SalesNoteAuditorTest`, `SalesNoteAuditSnapshotMapperTest` |
| Un código postal no resoluble ⇒ 422 `postal_code_not_found` | `SalesNoteAuditorTest`, `SalesNoteAuditControllerTest` |
| La instantánea emite las dos columnas | `SalesNoteAuditSnapshotMapperTest` |
| La auditoría no escribe nada | `WingestSalesNoteAuditGatewayIT` (guard de sólo lectura) |

---

## 6. Enmiendas a las ADRs anteriores

### 6.1 E1 — ADR-040 §2.6: `CODPOSENV` y `FORPAG` salen de las columnas de sólo escritura

> **Enmienda:** ADR-040 §2.6 (el conjunto comparable de columnas de la
> cabecera: 56 columnas). **No cambia** ADR-040 §2.4 (la comparación es a nivel
> de columna física), §2.5 (la instantánea es un contrato vendor-neutral),
> §2.7 (el modelo de discrepancias), §2.8 (el emparejamiento por `NUMLIN`),
> §2.9 (la consulta de rango) ni §2.11 (el lote reutiliza el caso de uso
> unitario).

**Decisión enmendada.** Las columnas `CODPOSENV` (código postal de la dirección
de envío) y `FORPAG` (código de la forma de pago) **dejan de ser columnas de
sólo escritura** y **entran en el conjunto comparable** de la cabecera del
albarán de venta, con las claves semánticas `DELIVERY_POSTAL_CODE` y
`PAYMENT_METHOD`.

**Por qué.** ADR-040 §2.6 enumeró el conjunto comparable con el criterio
"escrita ∧ relectura", y bajo ese criterio ambas columnas quedaban fuera: no
había relectura. Pero la ausencia de relectura era un **síntoma**, no una
propiedad del dato. Desde ADR-066 el valor persistido en `CODPOSENV` es el
**código canónico del catálogo `CODPOS`**, y ese catálogo es consultable; y
`FORPAG` guarda el código de una proyección que el auditor **ya resolvía** para
construir el lado esperado. Ambas columnas cumplen hoy las tres condiciones de
D1 (derivables, no recalculadas por Wingest, reconstruibles en el momento de
auditar).

**Consecuencia.** El conjunto comparable de cabecera pasa de **56** a **58**
columnas. Las **43** columnas write-only restantes (`CAN`, `ENTPAG`,
`CODZONENV`, `TARCLI`, `USUPROP`, `FIRCLI4`, `ULTLIN`, `IVAOBS`,
`TPCREC1..5`, `ESIMPBAS1..4`, `NETO`, `TOTCOS`, `IMPDESPRO`, `IMPREC1..5`,
`DESPRODIV`, `IMPPORDIV`, `PUNVERDIV`, `IMPREC1DIV..5DIV`, `EJEFAC`, `NUMFAC`,
`CODUSU`, `USUARIO`, `CODOPE`, `SEMANA`, `COMUNICA`, `IDVENTA`, `IMPPORMAN`,
`WEBNUM`) siguen ciegas: **no** cumplen el criterio de D1, porque Wingest las
recalcula o las deriva.

### 6.2 E2 — ADR-040 §2.10: la regla de comparación de `CODPOSENV` y la de `FORPAG`

> **Enmienda:** ADR-040 §2.10 (la tabla de reglas de comparación que evitan
> falsos positivos). **No cambia** el resto de la tabla ni ninguna de las reglas
> de los importes, las fechas, `SERIE`, `COMENTAR`, `TANDTO`, `NETO`/`TOTCOS`,
> `EJEFAC`/`NUMFAC`, `CODREP` o el bloque de auditoría de `albfacca`.

**Decisión enmendada.** La regla de `CODPOSENV` en la tabla de reglas de
comparación pasa de "texto truncado comparable, tope 10" a:

| Columna | Regla |
|---|---|
| `CODPOSENV` | Se compara el **código postal canónico del catálogo `CODPOS`** —el mismo valor que el escritor persistiría hoy, resuelto con la política por país de ADR-016/ADR-017— contra el valor almacenado. Tipo **`EXACT`** (severidad `ERROR`): el escritor ya trunca a `CODPOSENV_MAX` (10) y la columna física es `≤ 10`, así que ambos lados llegan truncados y una diferencia es real, no un artefacto de truncado. Si el catálogo **no resuelve** el código postal, la auditoría responde **422 `postal_code_not_found`**, igual que hace con la forma de pago. |
| `FORPAG` | Se compara el **código** contra el valor almacenado; el **nombre** viene de la descripción del catálogo (`FORPAG.des` vía `PaymentMethodProjection`), nunca de la columna (ADR-028). Tipo **`EXACT`** (severidad `ERROR`): la columna es `char(2)` y ambos lados llegan ya normalizados. |

**Por qué.** La tabla de §2.10 y la enumeración de §2.6 se contradecían: §2.6
declaraba `CODPOSENV` y `FORPAG` de sólo escritura, y §2.10 les asignaba reglas
de comparación. Esta enmienda **cierra la contradicción**: las dos columnas
**entran** en el conjunto comparable (§6.1) y su regla es la que queda escrita
en la tabla.

**Consecuencia.** El `field` de la discrepancia es la clave semántica
(`DELIVERY_POSTAL_CODE`, `PAYMENT_METHOD`), no el nombre físico de la columna
(ADR-040 §6.1 E1). La forma del contrato HTTP no cambia: sólo aparece una
clave más.

### 6.3 E3 — ADR-066 §1.4: la auditoría ya no queda fuera del alcance

> **Enmienda:** ADR-066 §1.4 (el bullet "No decide la auditoría"). **No cambia**
> ADR-066 §1.1 (la regla de negocio del código postal canónico), §1.2 (el
> síntoma del código postal verbatim), §1.3 (el catálogo como fuente de verdad),
> §2.1 a §2.7 (la resolución en la capa de aplicación, la proyección hasta la
> persistencia, los guards, la taxonomía del error, `Technical` y el contrato
> HTTP), ni los demás bullets de §1.4 (la rehidratación de la dirección y la
> paridad con `purchase`).

**Decisión enmendada.** El bullet *"No decide la auditoría: el snapshot de
auditoría no incluye el bloque de envío, así que `CODPOSENV` no se compara
(ADR-040)"* queda **enmendado**: a partir de ADR-071, `CODPOSENV` **sí** se
compara, contra el **código canónico del catálogo** —el mismo valor que
ADR-066 ordena persistir— y no contra el texto que envió Datom.

**Por qué.** ADR-066 cambió la premisa sobre la que se apoyaba la exclusión:
la columna dejó de guardar un valor crudo y pasó a guardar un valor **canónico
derivado de un catálogo consultable**. Con la premisa nueva, el criterio de
D1 se cumple y la columna es auditable. La exclusión ya no era una decisión
sostenida, sino la photographía de un estado anterior del dato.

**Lo que esta enmienda NO cambia.** El otro bullet de §1.4 sigue en pie:
la **rehidratación** de la dirección continúa fuera de alcance (`albfacca` no
tiene columnas para calle, piso, ciudad ni provincia, y el read path sigue
devolviendo `deliveryAddress == null`, ADR-035). La auditoría confronta el
**único** campo de dirección que el ERP externo conserva; no reconstruye la
dirección.
