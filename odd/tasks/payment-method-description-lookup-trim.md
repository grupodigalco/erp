---
id: payment-method-description-lookup-trim
module: shared
title: "Lookup de forma de pago por descripción inmune al relleno de ancho fijo"
status: closed
updated: 2026-11-03
rf: RF-4, RF-5, RF-7
---

# Feature: payment-method-description-lookup-trim

## Goal

Que el lookup de forma de pago por descripción (`forpag.DES`) encuentre la fila
del catálogo **con independencia del relleno de espacios** del volcado de
Wingest, y que el seed `data.sql` quede normalizado igual que los artículos.

## Why

El catálogo `forpag` de Wingest guarda `DES` como `char(N)` de ancho fijo: el
volcado trae la descripción rellenada con espacios hasta 40 posiciones
(`'Recibo a la Vista' + 21 espacios`). La búsqueda por descripción se
resolvía con la consulta derivada `findFirstByDesIgnoreCase`, que genera
`WHERE upper(des) = upper(?)` **sin recortar**:

- **SQL Server** ignora los espacios finales en la comparación → la fila se
  encuentra con el nombre limpio.
- **H2** NO los ignora → la misma fila NO se encuentra.

Consecuencia observada: contra el perfil `test` del módulo `app` (H2 + seed),
`POST /api/sales-notes/sync` respondía **422 `payment_method_not_found`** para
`"paymentMethod": "Recibo a la Vista"`, mientras que el mismo payload contra
MSSQL devolvía 200. El lookup no puede depender de que el motor perdone el
relleno.

El seed tenía además su propia contradicción: el comentario de `data.sql`
explica que los códigos de un solo carácter se guardan **sin** el espacio de
relleno ("the lookup does not trim, so a padded code would never match"), pero
los `INSERT` sí lo traían (`N'E '`, `N'G '`).

## Scope

| Fichero | Cambio |
|---|---|
| `shared/src/main/java/.../paymentmethods/repository/PaymentMethodsJpaRepository.java` | La consulta derivada se sustituye por una JPQL explícita que compara `UPPER(TRIM(f.des)) = UPPER(TRIM(:description))` |
| `shared/src/main/java/.../paymentmethods/repository/WingestPaymentMethodGateway.java` | `findByName` delega en la nueva consulta y toma la primera fila; el adaptador sigue sin componer SQL (REQ-PML-9) |
| `shared/src/test/java/.../paymentmethods/repository/WingestPaymentMethodGatewayTest.java` | Los mocks pasan a la nueva firma del repositorio |
| `shared/src/test/java/.../paymentmethods/repository/PaymentMethodsJpaRepositoryIT.java` **(nuevo)** | IT contra SQL Server real: una fila con `DES` rellenado se encuentra por su descripción recortada |
| `app/src/main/resources/data.sql` | Se recorta el relleno de `DES` de las 40 filas de `forpag` y el de los códigos `E`/`G`; el comentario explica la normalización |
| `app/src/test/java/.../ErpBridgeApplicationSmokeTest.java` | Test end-to-end en H2: el albarán jerárquico con `"paymentMethod": "Recibo a la Vista"` (sin relleno) devuelve 200 `CREATED` |

**Out of scope**: la entidad `PaymentMethodsEntity` **no** cambia. `DES` sigue
sin `@Convert(TrimmedStringConverter)`: REQ-PML-7 exige que la columna `varchar`
devuelva el valor exacto almacenado. La insensibilidad al relleno la aporta
la consulta, no la entidad.

## Constraints

- El `@Query` JPQL vive en el **repositorio**, nunca en el adaptador: es el
  patrón ya establecido (`WingestNewContadorJpaRepository`, ADR-008) y lo exige
  el guard `adapterNeverComposesSql` (REQ-PML-9), que prohíbe `SELECT`, `LIKE`,
  `UPPER(`, `createQuery` y `createNativeQuery` en el código del adaptador.
- El método devuelve una `List` y el adaptador toma la primera fila, para no
  perder la semántica `findFirst` original: una JPQL con retorno `Optional`
  lanza `IncorrectResultSizeDataAccessException` si dos filas comparten
  descripción recortada.
- La comparación sigue siendo **sensible a los acentos** (sólo se recorta y se
  pasa a mayúsculas), como documenta el seed.
- El seed sigue siendo válido en H2 (`MODE=MSSQLServer`) **y** en SQL Server.
- Sin Lombok, sin `new` directo sobre entidades de infraestructura fuera de sus
  fixtures, fixtures en los paquetes de test.

## Tasks

- [x] T1 — Reproducir el fallo: 422 `payment_method_not_found` contra el perfil
  `test` (H2) con `"paymentMethod": "Recibo a la Vista"`, y 200 contra MSSQL.
- [x] T2 — Confirmar la causa: el `DES` sembrado mide 40 caracteres y H2 no
  ignora los espacios finales en la comparación de `VARCHAR` (comprobado con
  `WHERE upper(d) = upper(...)` → 0 filas).
- [x] T3 — JPQL con `TRIM` en `PaymentMethodsJpaRepository`.
- [x] T4 — `WingestPaymentMethodGateway.findByName` delega y toma la primera
  fila, sin componer SQL.
- [x] T5 — Actualizar los mocks de `WingestPaymentMethodGatewayTest`.
- [x] T6 — IT nuevo `PaymentMethodsJpaRepositoryIT` contra SQL Server real.
- [x] T7 — Normalizar las filas de `forpag` de `data.sql` (descripciones y
  códigos `E`/`G`) y corregir el comentario del seed.
- [x] T8 — Test end-to-end en el smoke test de `app/` (H2): el albarán
  jerárquico con la forma de pago limpia devuelve 200 `CREATED`.
- [x] T9 — Verificación: `./mvnw test`, `./mvnw -pl sales verify` y el arranque
  real con el perfil `test` + POST del payload.

## Verification

| Check | Resultado |
|---|---|
| `./mvnw test` (reactor completo) | **BUILD SUCCESS** — 9/9 módulos. `shared` 898, `customer`/`provider`/`catalog`/`sales` 627, `app` 22, 0 fallos |
| `./mvnw -pl sales verify` | **BUILD SUCCESS** — 627 surefire + 25 ITs (SQL Server real), 0 fallos |
| `./mvnw -pl shared verify` | **BUILD SUCCESS** — 898 surefire + 57 ITs; `PaymentMethodsJpaRepositoryIT` 4/4 verde contra SQL Server real |
| `./mvnw -pl app test` | **BUILD SUCCESS** — 22 tests; el smoke test end-to-end (4/4) pasa |
| Guard en rojo (H2) | con el seed relleno y la consulta sin `TRIM`, el test nuevo del smoke test falla: `Status expected:<200> but was:<422>`, body `{"error":"payment_method_not_found",...}` |
| SQL emitido por la JPQL | `upper(trim(pme1_0.des))=upper(trim(?))` |
| POST real contra el perfil `test` con `"paymentMethod": "Recibo a la Vista"` **sin relleno** | **HTTP 200** `{"exercise":2026,"series":1,"number":9001,...,"action":"CREATED"}` (el segundo POST del mismo albarán devuelve `UPDATED`) |
| POST real con el nombre **con** relleno (21 espacios) | **HTTP 200** `UPDATED` — el `TRIM` del parámetro también actúa |
| POST real con el nombre en **minúsculas** | **HTTP 200** `CREATED` — la comparación sigue siendo insensible a la caja |
| Seed normalizado | 42 filas de `forpag`, 0 códigos duplicados, 0 descripciones duplicadas, 0 valores con relleno |

## Next step

Ninguno. El lookup ya es inmune al relleno en cualquier motor y el seed queda
normalizado como el de los artículos.

## Key Learnings

- El mismo `INSERT` produce valores distintos en H2 y en SQL Server cuando la
  columna es de ancho fijo: SQL Server ignora los espacios finales en la
  comparación y H2 no.
- `findFirstByX` de Spring Data es un `LIMIT 1`; su equivalente con `@Query` y
  retorno `Optional` lanza `IncorrectResultSizeDataAccessException` si hay más
  de una fila, así que la semántica "la primera" exige devolver una lista.
