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
| T2 | `AuditColumnKey`: alta de la clave de cabecera `DELIVERY_POSTAL_CODE` (`PAYMENT_METHOD` ya existe y se reutiliza, no se duplica) — RED primero: test que fije el conjunto | ✅ |
| T3 | `SalesNoteAuditor` resuelve la `PostalCodeProjection` y la propaga; `ErpSalesNoteAuditGateway.expectedSnapshot` la recibe; `SalesNoteEntityMapper` expone la sobrecarga con proyección | ✅ |
| T4 | `SalesNoteAuditSnapshotMapper` emite las dos columnas (EXACT): el valor canónico esperado y el almacenado | ✅ |
| T5 | Tests unitarios: mapper del snapshot ✅, auditor ✅, gateway ✅; **pendiente**: controlador (200 + discrepancia) y guard de read-only | 🔶 |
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

**Ejecutado hasta T4** (el resto sigue pendiente).

| Comando | Qué verifica | Resultado |
|---|---|---|
| `./mvnw -pl shared,sales -am test -Dtest=AuditColumnKeyTest,SalesNoteAuditSnapshotMapperTest` | T2 y T4: la clave nueva del vocabulario y las dos columnas del snapshot | ✅ `AuditColumnKeyTest` 3/0/0 y `SalesNoteAuditSnapshotMapperTest` 19/0/0 — BUILD SUCCESS |
| `./mvnw -pl sales -am test -Dtest=SalesNoteAuditorTest` | T3: el auditor resuelve el código postal y entrega la proyección canónica | ✅ 10/0/0 — BUILD SUCCESS |
| `./mvnw -pl sales -am test -Dtest=WingestSalesNoteAuditGatewayTest,...` | T3/T4: el lado esperado lleva el código canónico y el contrato de 58 columnas | ✅ 57/0/0 — BUILD SUCCESS |
| `./mvnw -pl sales -am test` | Suite completa de `shared/`, `customer/`, `catalog/` y `sales/` | ✅ `sales` 830/0/0, resto SUCCESS — BUILD SUCCESS (29 s) |

**Pendiente**: `./mvnw -pl sales verify` (ITs contra SQL Server real — requiere Docker),
`./mvnw verify` (reactor completo) y el IT de T6.

### Ciclo red → green observado

| Ciclo | RED | GREEN |
|---|---|---|
| T2/T4 | `AuditColumnKeyTest` 3 tests, 1 fallo (la clave `DELIVERY_POSTAL_CODE` no existe); `SalesNoteAuditSnapshotMapperTest` 19 tests, 4 fallos (las dos columnas no se emiten) | ambos en verde tras la clave y las dos emisiones |
| T3 (auditor) | `SalesNoteAuditorTest` 10 tests, 3 fallos: el catálogo no se consulta, la proyección canónica no llega al gateway, el 422 no se lanza | 10/0/0 tras resolver la proyección en el auditor |
| T4 (gateway) | `WingestSalesNoteAuditGatewayTest` 13 tests, 3 fallos: el snapshot esperado lleva `1501` (el valor del payload) en lugar de `15010` (el canónico), y el contrato pedía 56 columnas en lugar de 58 | 13/0/0 tras pasar la proyección al mapper de entidad |

El RED de T3 y T4 exigió el cambio de firma (`expectedSnapshot` y el constructor del
auditor): en Java un cambio de contrato no se puede expresar como fallo de aserción
sin antes fijar la firma. La firma se fijó **sin implementar el comportamiento**, y
los fallos fueron después de aserción, nunca de compilación.

## Progress

- **T1 cerrado**: ADR-071 + enmiendas a ADR-040 (nota de cabecera, §2.6 y §2.10) y
  ADR-066 (nota de cabecera y §1.4), más las filas de `AGENTS.md` §7 y `odd/README.md`.
  Commit `6ed5ab25` en `feature/sales-audit-reference-columns`.
- **T2 cerrado**: `AuditColumnKey` declara `DELIVERY_POSTAL_CODE`; `PAYMENT_METHOD` se
  reutiliza (la usa ya `purchase` para su `FORPAG`).
- **T3 cerrado**: `SalesNoteAuditor` resuelve el código postal de la dirección de envío
  con `SalesNotePostalCodeResolver` y entrega la `PostalCodeProjection` al puerto; el
  puerto y su adaptador Wingest la reciben.
- **T4 cerrado**: `SalesNoteAuditSnapshotMapper` emite las dos columnas con tipo `EXACT`;
  el conjunto comparable de cabecera pasa de 56 a 58 columnas.
- **T5 a medias**: unitarios del mapper del snapshot, del auditor y del gateway en
  verde; faltan el test del controlador y el guard de sólo lectura.
- **T6 y T7 pendientes**: el IT de la mutación en base de datos y la verificación con
  `./mvnw verify`.
- El trabajo de T2 a T4 está **sin commit**, pendiente de autorización del owner.

## Next step

**T5 (resto)**: el test del controlador —`POST /api/sales-notes/audit` con un código
postal que el catálogo no resuelve responde **422 `postal_code_not_found`**— y el guard
de que la auditoría no escribe nada.

**T6**: el IT `WingestSalesNoteAuditGatewayIT` con la mutación en base de datos: cambiar
`CODPOSENV` y `FORPAG` en la fila y esperar el `HEADER_FIELD_MISMATCH`. Es el escenario
que originó la feature.
