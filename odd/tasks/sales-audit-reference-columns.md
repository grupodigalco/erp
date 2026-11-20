---
id: sales-audit-reference-columns
module: sales
title: "Auditar el código postal de envío y la forma de pago del albarán de venta: dos columnas write-only pasan a ser comparables"
status: in-progress
updated: 2026-11-20
rf: RF-7d
---

# Feature: sales-audit-reference-columns

## Objective

La auditoría de consistencia del albarán de venta (`RF-7d`, ADR-040) no detecta
un cambio del código postal de la dirección de envío (`albfacca.CODPOSENV`)
hecho directamente en la base de datos del ERP externo. Este feature incorpora
**dos columnas** que hoy son write-only al conjunto comparable de la cabecera:

- `CODPOSENV` → clave semántica **`DELIVERY_POSTAL_CODE`** (clave **nueva**),
- `FORPAG` → clave semántica **`PAYMENT_METHOD`** (clave **ya existente** en el
  vocabulario compartido, hoy usada sólo por `purchase`).

El lado esperado es el **valor canónico** que el escritor persistiría hoy: el
código postal del catálogo `CODPOS` y el código de la proyección del catálogo de
formas de pago. Ninguna columna se compara contra el texto crudo que envió
Datom.

## Problem

La ceguera está verificada y **no** es un bug del comparador:

- `AuditColumnKey`
  (`shared/src/main/java/com/digalco/erp/shared/application/audit/AuditColumnKey.java`)
  no tiene ninguna clave de código postal, dirección, ciudad ni provincia.
- `SalesNoteAuditSnapshotMapper` construye **ambos** lados de la instantánea (el
  esperado y el real) y su `headerColumns` nunca emite `CODPOSENV` ni `FORPAG`.
  La entidad **sí** carga la columna (`SalesNoteEntityShipping.codposenv`,
  mapeada sobre `albfacca`): no hay carga perezosa ni problema de query;
  simplemente nadie la lee al construir el snapshot.
- `AuditSnapshotComparator` es igualdad de string tras `strip()`, sin listas de
  exclusión ni traductores por columna; `AuditColumnKind` sólo distingue
  `EXACT` de `TRUNCATABLE` y el tipo lo decide el builder del snapshot.

⇒ La ceguera es de **cobertura**, no del motor. El motor de `shared/` **no
cambia**.

El comportamiento actual es, además, el que documentan las ADRs previas —lo que
lo convierte en un defecto de cobertura y no en un descuido— pero ADR-040
contiene una **contradicción interna**: su §2.6 enumera `CODPOSENV` y `FORPAG`
entre las columnas de sólo escritura, mientras que su §2.10 les asigna reglas
de comparación.

La bisagra es ADR-066: desde entonces la columna guarda el **código postal
canónico** del catálogo `CODPOS` (consultable vía `LocatePostalCodeUseCase`) y
no el texto crudo de Datom, de modo que la columna pasó a cumplir las tres
condiciones del criterio de columna auditable de ADR-071 §2.1 D1.

## Why

- Una columna es **auditable** si cumple **las tres** condiciones (ADR-071 D1):
  (a) su valor persistido se deriva de forma determinista del documento de
  Datom o de un catálogo consultable; (b) el ERP externo no la recalcula ni la
  deriva; (c) es reconstruible en el momento de auditar.
- `CODPOSENV` las cumple desde ADR-066; `FORPAG` las cumple porque el auditor
  **ya** resolvía la `PaymentMethodProjection` (`SalesNoteAuditor.java:28`)
  para construir el lado esperado.
- El criterio es **extensible**: no es una lista cerrada de dos nombres.
- Las **43** columnas write-only restantes (`NETO`, `TOTCOS`, `CODZONENV`,
  `TARCLI`, `IDVENTA`, `EJEFAC`, `NUMFAC`, …) **no** entran: Wingest las
  recalcula, luego compararlas mediría la aritmética del ERP externo.
- La simetría con la forma de pago (422 `postal_code_not_found` frente a 422
  `payment_method_not_found`) elimina una asimetría que hoy es accidental.
- `purchase` no se toca: `albfaccp` no tiene columnas de dirección (ADR-063) y
  su `FORPAG` ya era comparable.

## Scope

### In scope

- `shared/src/main/java/com/digalco/erp/shared/application/audit/AuditColumnKey`:
  alta de la clave de cabecera `DELIVERY_POSTAL_CODE` (`PAYMENT_METHOD` ya
  existe: se reutiliza, no se duplica).
- `sales/note/application/usecase/SalesNoteAuditor`: resuelve la
  `PostalCodeProjection` y la propaga al puerto.
- `sales/note/application/ports/ErpSalesNoteAuditGateway`: `expectedSnapshot`
  recibe la `PostalCodeProjection`.
- `sales/note/infrastructure/erp/wingest/gateway/WingestSalesNoteAuditGateway`:
  propaga la proyección al mapper de entidad.
- `sales/note/infrastructure/erp/wingest/mapper/SalesNoteEntityMapper`:
  sobrecarga con proyección para el lado esperado.
- `sales/note/infrastructure/erp/wingest/mapper/snapshot/SalesNoteAuditSnapshotMapper`:
  emite las dos columnas (tipo `EXACT`).
- Tests de los ficheros anteriores.

### Out of scope

- La **rehidratación** de la dirección completa: `albfacca` no tiene columnas
  para calle, piso, ciudad ni provincia (`CODPOSENV` es el único campo de
  dirección que persiste) y el read path sigue devolviendo
  `deliveryAddress == null` (ADR-035, ADR-066 §1.4).
- `purchase` (ADR-063): no hay dirección de envío que auditar.
- Las **43** columnas write-only restantes: no cumplen el criterio de D1.
- El **motor de comparación** de `shared/application/audit/`: no cambia (ni el
  comparador, ni `AuditColumnKind`, ni la gramática del `field`).
- El script `scripts/seed-and-test-sales-audit.sh`: **sigue siendo
  estrictamente de sólo lectura**; la cobertura de la mutación de la base de
  datos vive en el IT.
- El **contrato HTTP**: no cambia de forma; sólo aparece una clave más en el
  `field` de la discrepancia.
- Cualquier **backfill** de las notas históricas (ADR-071 D6).

## Constraints

- Cero imports de framework en `domain/`; cero imports de `infrastructure` en
  `application/` (guardas del build).
- El `application/` de `sales` sólo consume la API pública de `shared`
  (`LocatePostalCodeUseCase`), nunca su paquete `infrastructure`.
- Sin Lombok; `record`/clases explícitas; inyección por constructor.
- La auditoría **no escribe nada**: ni filas, ni contadores, ni secuencias
  técnicas.
- Código y comentarios en **inglés**; documentación en **castellano**.
- Tests con nombre de comportamiento, mocks sólo de dependencias externas
  (puertos), nunca del SUT.
- El lado esperado se construye con los **escritores** del ERP, no con una
  normalización nueva: la comparación sigue siendo exacta.

## Tasks

| ID | Tarea | Estado |
|---|---|---|
| T1 | ADR-071 + enmiendas a ADR-040 y ADR-066 + filas en `AGENTS.md` y `odd/README.md` | ✅ |
| T2 | `AuditColumnKey`: alta de la clave de cabecera `DELIVERY_POSTAL_CODE` (`PAYMENT_METHOD` ya existe y se reutiliza, no se duplica) — RED primero: test que fije el conjunto | ⬜ |
| T3 | `SalesNoteAuditor` resuelve la `PostalCodeProjection` y la propaga; `ErpSalesNoteAuditGateway.expectedSnapshot` la recibe; `SalesNoteEntityMapper` expone la sobrecarga con proyección | ⬜ |
| T4 | `SalesNoteAuditSnapshotMapper` emite las dos columnas (EXACT): el valor canónico esperado y el almacenado | ⬜ |
| T5 | Tests unitarios: mapper del snapshot, auditor (usa el canónico, no el texto crudo), controlador (200 + discrepancia), guard de read-only | ⬜ |
| T6 | IT `WingestSalesNoteAuditGatewayIT`: mutar `CODPOSENV` y `FORPAG` en la BD ⇒ `HEADER_FIELD_MISMATCH`; y CP no resoluble ⇒ 422 `postal_code_not_found` | ⬜ |
| T7 | Verificación: `./mvnw -pl sales test`, `./mvnw -pl sales verify` (requiere Docker), `./mvnw verify` | ⬜ |
| T8 | Cierre documental: estado en README/AGENTS si aplica | ⬜ |

## Acceptance criteria

1. Cambiar `CODPOSENV` en la base de datos ⇒ la auditoría emite un
   `HEADER_FIELD_MISMATCH` con la clave **`DELIVERY_POSTAL_CODE`** y severidad
   **`ERROR`**.
2. Cambiar `FORPAG` en la base de datos ⇒ la auditoría emite una discrepancia
   con la clave **`PAYMENT_METHOD`**.
3. El lado esperado es el **código canónico del catálogo**, no el texto crudo
   que envió Datom (un código postal que canonicalice distinto del enviado no
   produce discrepancia).
4. Un código postal **no resoluble** por el catálogo ⇒ **422
   `postal_code_not_found`**, simétrico con el 422 `payment_method_not_found`.
5. La auditoría **no escribe nada**: ni filas, ni contadores, ni secuencias
   técnicas.
6. `purchase` **no cambia**: ni su auditoría, ni su vocabulario.
7. `./mvnw -pl sales test` en verde.

## Verification

**Pendiente.** No se ha ejecutado **ningún** comando de build ni de tests: la
implementación (T2 a T6) todavía no existe. Los comandos previstos son:

| Comando | Qué verifica | Estado |
|---|---|---|
| `./mvnw -pl sales test` | Tests unitarios y de slice del módulo `sales` (T2 a T5) | ⬜ pendiente |
| `./mvnw -pl sales verify` | Suite completa de `sales` con los IT contra SQL Server real (T6) — requiere Docker | ⬜ pendiente |
| `./mvnw verify` | Reactor completo, incluidos `shared/` (T2) y `app/` | ⬜ pendiente |

Ningún resultado de build o de test se da por válido hasta que estos comandos
se ejecuten y se registren aquí.

## Progress

- **T1 cerrado**: ADR-071 escrita
  (`docs/architecture/adr/ADR-071-columnas-de-referencia-auditables-albaran-venta.md`),
  con las enmiendas E1 a §2.6 y E2 a §2.10 de ADR-040 y E3 a §1.4 de ADR-066,
  más la fila del índice en `AGENTS.md` §7 y la fila del índice en
  `odd/README.md` (`### sales`).
- **T2 a T8 pendientes**: sin implementación, sin tests y sin verificación
  ejecutada.
- El trabajo está **sin commit**, pendiente de autorización del owner.
- La rama actual del repositorio es `docs/presentation-slides` (con cambios de
  documentación sin relación: `docs/design/README.md`, la eliminación de
  `docs/design/shared/locate-postalcode-usecase-ports.excalidraw.md` y ficheros
  no rastreados de `docs/design/`). Hace falta **autorización del owner para
  crear la rama de la feature** antes de commitear, para no arrastrar en el
  commit cambios ajenos a esta feature.

## Next step

**T2**: escribir el test RED que fija el conjunto de claves de cabecera del
vocabulario compartido (incluida `DELIVERY_POSTAL_CODE`) y la emisión de las
dos columnas en el snapshot de auditoría, antes de tocar la producción.
