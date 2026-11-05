# ADR-039: La identidad del agregado `SalesNote` es `(exercise, number)`

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-05 |
| **Alcance** | `sales/`: la identidad en memoria del agregado `SalesNote` (`equals`/`hashCode`, `sales/note/domain/entities/SalesNote.java`) y sus tests de igualdad (`SalesNoteTest`). `docs/design/sales/`: las afirmaciones de identidad de `sales-note-domain-design.md` y `sales-note-aggregate-root-spec.md`. Sin cambios en el modelo de datos: `series` (`BillingSeries`), el constructor, el accessor `series()`, el DTO `SalesNoteDto.series` y el mapeo de `SERFAC` (`SalesNoteIdentificationMapper`) siguen intactos. Sin cambios en el contrato HTTP. `shared/`, `customer/`, `provider/`, `catalog/`, `purchasing/` y `app/`: sin cambios. |
| **Modifica** | **Modifica** la identidad declarada en `docs/design/sales/sales-note-domain-design.md` §1.7 y `docs/design/sales/sales-note-aggregate-root-spec.md` §3.1, que la fijaban en la terna `(exercise, series, number)`. **Aplica** ADR-012 (el UPSERT decide insertar o actualizar por clave natural: la clave natural real es `(CAN, EJEALB, NUMALB)`), ADR-025 (§2: `NUMFAC > 0` es la única señal de facturación), ADR-036 (§2.2: la clave natural `(CAN, EJEALB, NUMALB)`; §2.6, ya modificada por ADR-038) y ADR-038 (la excepción de "ya facturado" nombra el albarán con `(exercise, number)`). |
| **Decisiones relacionadas** | [ADR-012](./ADR-012-jpa-upsert-natural-pk.md) (UPSERT por clave natural); [ADR-025](./ADR-025-estado-facturacion-albaranes-wingest.md) §2 (el DDL real de `albfacca`); [ADR-036](./ADR-036-eliminacion-albaran-venta-wingest.md) §2.2 (la clave natural sin `SERFAC`); [ADR-038](./ADR-038-identidad-albaran-excepcion-albaran-facturado.md) (la misma identidad en la excepción); |
| **Tracking** | Sin documento de feature: es una refactorización pequeña y ya entendida, cerrada por este ADR y por los tests que la fijan. |

---

## 1. Contexto

### 1.1 El síntoma: dos identidades para el mismo documento

La identidad del albarán se declaraba en **tres sitios distintos** y no coincidían:

| Eje | Identidad | Origen |
|---|---|---|
| Persistencia / lookup en el ERP | `(CAN='B', EJEALB, NUMALB)` — **sin `SERFAC`** | ADR-036 §2.2; commit `81af560` eliminó el filtro redundante por `SERFAC` de `findNoteStatus`; `ErpSalesNoteGateway.findNoteStatus(Exercise, NoteNumber)` no recibe serie |
| Dominio, en memoria | `(exercise, series, number)` | `SalesNote.equals`/`hashCode`; `docs/design/sales/` §1.7 y §3.1 |
| Contrato HTTP | `(exercise, number)` | `DELETE /api/sales-notes/{exercise}/{number}`; el DTO de sincronización lleva la serie como **dato**, no como clave |

El dominio decía una cosa y la base de datos otra. La consecuencia práctica es
la que describe un agregado con dos definiciones de "el mismo documento": la
misma fila puede estar **presente** para la capa de persistencia y **ausente**
para la de dominio según a quién se pregunte.

### 1.2 Por qué la divergencia era ya inocua en la base de datos

El almacén externo no distingue la serie: la fila de `albfacca` se identifica
por `(CAN, EJEALB, NUMALB)` y `SERFAC` es una **columna normal** de esa fila.
Un albarán rectificativo que comparte ejercicio y número con otro existente
**escribe sobre la misma fila** y actualiza su `SERFAC`. Ese comportamiento
ya era el del sistema: la divergencia estaba en el modelo de dominio, no en la
persistencia.

### 1.3 La justificación heredada

`docs/design/sales/` justificaba la terna como *"el 'Year + Number' de RF-7,
ampliado con la serie para distinguir albaranes normales de rectificativos y de
factura con inversión del sujeto pasivo"*. La justificación era **correcta en
su momento** —cuando la búsqueda en Wingest incluía `SERFAC`— pero dejó de
serlo cuando la clave se cerró sin `SERFAC` (ADR-036 §2.2, commit `81af560`).
Mantener la terna en el dominio era, desde ese momento, una **afirmación
falsa sobre el documento**: el ERP no distingue esos albaranes por la serie.

---

## 2. Decisión

### 2.1 D1 — La identidad del agregado es `(exercise, number)`

`SalesNote.equals()` y `SalesNote.hashCode()` se apoyan **exclusivamente** en
el ejercicio y el número:

```java
@Override
public boolean equals(Object o) {
    return o instanceof SalesNote other
            && Objects.equals(exercise, other.exercise)
            && Objects.equals(number, other.number);
}

@Override
public int hashCode() {
    return Objects.hash(exercise, number);
}
```

La identidad en memoria **coincide ahora** con la identidad real del documento
y con su clave de persistencia.

### 2.2 D2 — La serie sigue siendo un atributo de negocio

`series` **permanece** en el agregado como atributo ordinario: el campo, el
parámetro del constructor canónico, el accessor `series()`, el `toString()` y
el mapeo de `SERFAC` no cambian. Lo que se elimina es su participación en la
**identidad**. Una serie distinta no produce otro documento: produce el mismo
documento con otro contenido.

### 2.3 D3 — La documentación de diseño se alinea

`docs/design/sales/sales-note-domain-design.md` (§1.7 y el índice de tests de
la cabecera) y `docs/design/sales/sales-note-aggregate-root-spec.md` (§0.2,
§3.1 y el índice de tests de la cabecera) dejan de declarar la terna y
adoptan la pareja, con la justificación nueva: **la identidad es la clave real
del ERP externo** `(CAN, EJEALB, NUMALB)` —canal fijo, ejercicio y número— y
la serie de facturación es un atributo ordinario de la fila.

---

## 3. Consecuencias

### 3.1 Una única noción de "el mismo documento"

El dominio, el contrato HTTP y la base de datos coinciden: un albarán es el
mismo documento si y solo si comparte ejercicio y número. No queda ninguna
combinación de capas que responda distinto a "existe".

### 3.2 La consecuencia asumida: un rectificativo con el mismo número sustituye al original

Un albarán rectificativo (`series = RECTIFYING`) que comparte ejercicio y
número con otro existente es **el mismo documento** y lo **sustituye** (su
`SERFAC` pasa a ser `2`; el resto de la fila se sobrescribe). **Esto no es un
comportamiento nuevo**: es el que la capa de persistencia ya tenía desde que
la clave dejó de incluir `SERFAC` (ADR-036 §2.2). Lo que cambia es que el
dominio deja de fingir que distingue ambos documentos.

La consecuencia operativa para Datom es la misma que ya tenía: **no puede
emitir un rectificativo sobre el número de un albarán existente**; debe
emitirlo como un documento nuevo con su propio número, o como una
actualización del existente. La sección de los documentos de diseño que
describe la devolución como "documento nuevo en la serie rectificativa" sigue
vigente y ahora es **exactamente** lo que el modelo exige.

### 3.3 Lo que la igualdad ya no prueba

`equals` ya no afirma que dos albaranes tengan la misma serie. Toda aserción
que dependediera de la igualdad para verificar la serie debe ahora usar el
accessor `series()` explícitamente. En el estado actual del repositorio no
había ninguna: los tests del gateway y del mapper verifican los atributos
(`number()`, `lines()`, `totals()`, `customer()`) de forma explícita, y el
DTO de sincronización es un `record` cuya igualdad sí incluye la serie.

---

## 4. Verificación

| Evidencia | Test |
|---|---|
| Dos albaranes con el mismo ejercicio y número pero **distinta serie** son iguales y comparten `hashCode`, y la serie sigue siendo legible | `SalesNoteTest.two_notes_with_same_exercise_and_number_but_different_series_are_equal` |
| Un albarán con **distinto número** no es igual | `SalesNoteTest.note_with_different_number_is_not_equal` |
| Un albarán con **distinto ejercicio** no es igual | `SalesNoteTest.note_with_different_exercise_is_not_equal` |
| Dos albaranes con la misma clave de negocio son iguales (contenido distinto) | `SalesNoteTest.two_notes_with_same_business_key_are_equal` |
| La serie sigue siendo un atributo del agregado | `SalesNoteTest.create_with_mandatory_sub_value_objects_exposes_them_through_the_accessors` |

Suite ejecutada: `./mvnw -pl sales test` → **676 tests, 0 fallos, 0 errores**.

> Nota de entorno: `./mvnw -pl sales test` resuelve los artefactos de los
> módulos hermanos desde `~/.m2`. Con un `erp-bridge-shared` instalado antes de
> ADR-037 aparecen tres fallos fantasma (la validación de `Exercise` con el
> rango antiguo 1900-2100). Se resuelven con
> `./mvnw install -DskipTests -pl shared,customer,catalog` antes de la suite
> (AGENTS.md §6.3).
