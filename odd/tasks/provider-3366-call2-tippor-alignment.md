---
id: provider-3366-call2-tippor-alignment
module: provider
title: "Alinear CALL2 y TIPPOR del proveedor canónico 3366 con las reglas de negocio del write path"
status: closed
updated: 2026-11-08
rf: RF-5
---

# Feature: provider-3366-call2-tippor-alignment

## Goal

Que la fila canónica del proveedor **3366 / CHG-Meridian AG** deje de discrepar del
write path del bridge en sus dos columnas de servicio, y que las dos reglas de negocio
que hoy viven dispersas —una como workaround en la fixture, otra como NPE latente en el
write path— queden **escritas como invariantes verificadas**:

1. **`CALL2` contiene siempre la ciudad** (`'GROB-GERAU'`), coincidiendo con el
   `POB` de la población `DE-64521` (`poblacio.pob`).
2. **`TIPPOR` nunca es nulo ni cadena vacía**: si el servicio de porte no viene
   informado o viene vacío, se establece por defecto **`'Portes Pagados'`**.

## Why

El proveedor 3366 se sembró copiando la fila real de Wingest, que guarda `CALL2` y
`TIPPOR` vacías. Pero el bridge **no escribe así**: el write path proyecta la ciudad
en `CALL2` (`ProviderAddressMapper.toEntity`) y el servicio de porte en `TIPPOR`
(`ProviderCommercialMapper.toEntity`). La fila sembrada y la fila que el bridge
escribe discrepan, y esa discrepancia arrastra tres consecuencias:

- El `IT` afirmaba ausencias (`city == null`, `shippingService == null`) que el
  write path nunca produce, de modo que la suite no ejercitaba el contrato real.
- La fixture de dominio (`ProviderMother`) llevaba un valor de catálogo (`Portes
  Pagados`) **por necesidad técnica** —el write path no admitía un servicio de porte
  ausente— y no por decisión de negocio: una excepción a mano en lugar de un
  invariante.
- El write path fallaba con `NullPointerException` si Datom sincronizaba un proveedor
  sin `shippingService` (`commercial.shippingService().value()` sobre un valor nulo).

Este cambio convierte las dos reglas en invariantes verificadas y cierra los dos
follow-ups de [`provider-use-real-fixture-3366`](provider-use-real-fixture-3366.md).

## Scope

| Fichero | Cambio |
|---|---|
| `app/src/main/resources/data.sql` | `INSERT INTO proveedo` (3366): `TIPPOR` → `N'Portes Pagados'`, `CALL2` → `N'GROB-GERAU'` |
| `test-support/src/main/resources/seed/wingest-proveedo.sql` | seed canónico (3366): los mismos dos valores |
| `provider/src/main/.../mapper/commercial/ProviderTipporColumnResolver.java` | **nuevo** — traduce `ShippingServiceName` → valor de la columna `TIPPOR` (verbatim; ausencia o blanco → `Portes Pagados`) |
| `provider/src/main/.../mapper/commercial/ProviderCommercialMapper.java` | el write path de `TIPPOR` pasa por el traductor (deja de desreferenciar un servicio de porte nulo) |
| `provider/src/main/.../application/dto/ProviderCommercialDto.java` | la descripción OpenAPI de `shippingService` refleja el contrato real |
| `provider/src/test/.../testutil/Provider3366.java` | constante de la etiqueta de porte del proveedor canónico |
| `provider/src/test/.../entity/ProviderEntityMother.java` | los defaults reproducen la fila sembrada: `tippor` y `call2` dejan de estar vacíos |
| `provider/src/test/.../testutil/ProviderMother.java` | el default de `shippingService` pasa a ser el valor del proveedor canónico, con el motivo corregido |
| `provider/src/test/.../mapper/commercial/ProviderTipporColumnResolverTest.java` | **nuevo** — tests del invariante de `TIPPOR` (verbatim, ausencia, blanco) |
| `provider/src/test/.../mapper/commercial/ProviderCommercialMapperTest.java` | cobertura del write path con servicio de porte ausente |
| `provider/src/test/.../mapper/ProviderEntityMapperTest.java` | la fixture de entidad afirma la fila sembrada nueva |
| `provider/src/test/.../gateway/WingestProviderGatewayIT.java` | la fila sembrada rehidrata ciudad y servicio de porte; `CALL2` y `TIPPOR` físicos afirmados |
| `provider/src/test/.../application/dto/ProviderCommercialDtoTest.java` | el comentario de la fixture canónica refleja la fila nueva |
| `odd/tasks/provider-use-real-fixture-3366.md` | se cierran los dos follow-ups |
| `odd/README.md` | entrada del índice |

**Out of scope**: ningún cambio en `shared/`, `customer/`, `catalog/`, `sales/`,
`purchase/` ni en el contrato REST de otros módulos. La etiqueta `Portes Pagados`
se reutiliza desde `shared/infrastructure/erp/wingest/commercial/TipporColumnLabels`
(no se duplica el literal). No hay override matrix por `transportType` en
`provider/` (no existe hoy y la regla es un único valor por defecto).

## Constraints

- La columna `TIPPOR` es `varchar(75)` y `CALL2` es `varchar(100)`: los dos valores
  caben sin relleno y sin truncado (`'Portes Pagados'` = 13, `'GROB-GERAU'` = 10).
- `CALL2` duplica la ciudad que ya vive en `poblacio.pob`: es la forma física que
  escribe el bridge (`ProviderAddressMapper.toEntity`), y el seed canónico pasa a
  reflejarla en lugar de contradecirla.
- La etiqueta `Portes Pagados` es dato físico de Wingest → su dueño es
  `shared/infrastructure/erp/wingest/commercial/TipporColumnLabels` (ADR-021); el
  traductor del módulo `provider/` la referencia, no la repite.
- El read path **no** cambia: una fila legacy con `TIPPOR` vacío sigue rehidratando
  `shippingService == null` (ausencia es `null`, nunca un value object vacío —
  ADR-007). El default es una regla de **escritura**.
- Un `shippingService` en blanco en el payload de Datom sigue siendo un nombre
  inválido y se rechaza con 422 (`ShippingServiceName.create`): el invariante de la
  columna no se compra relajando el invariante del VO (ADR-007).
- `provider/` **no** puede importar `shared/infrastructure` desde su capa
  `application/` (guarda `ApplicationLayerDependencyTest`): el default se aplica en
  la capa `infrastructure`.
- El seed de `test-support` corre con el mini-splitting de `MssqlSeedScripts`
  (separa por `;`): ninguna sentencia puede contener `;`.
- Tras tocar el seed: `./mvnw install -DskipTests -pl test-support` es obligatorio
  (AGENTS.md §6.3) — los builds `-pl` resuelven los módulos hermanos desde `~/.m2`.

## Tasks

- [x] T1 — Decidir el diseño: default de `TIPPOR` en la capa `infrastructure`
      (traductor), no en el DTO; `CALL2` refleja la fila que el bridge escribe.
- [x] T2 — Tests primero: el write path con servicio de porte ausente y el
      invariante de `TIPPOR` (verbatim / ausencia / blanco) → **RED** observado.
- [x] T3 — `ProviderTipporColumnResolver` + `ProviderCommercialMapper` → **GREEN**.
- [x] T4 — Seeds (`data.sql` y `wingest-proveedo.sql`): `TIPPOR` y `CALL2` de la fila
      3366.
- [x] T5 — Fixtures y tests de `provider/` alineados con la fila nueva
      (`Provider3366`, `ProviderEntityMother`, `ProviderMother`, mapper tests, IT).
- [x] T6 — Descripción OpenAPI de `shippingService` alineada con el contrato real.
- [x] T7 — Cerrar los dos follow-ups de `provider-use-real-fixture-3366.md` e indexar
      este documento.
- [x] T8 — Verificación: `test-support` reinstalado, `provider` (unit + IT),
      `purchase` y `app` en verde.

## Verification

| Check | Resultado |
|---|---|
| `./mvnw install -DskipTests -pl test-support` | **BUILD SUCCESS** — el seed nuevo queda en el `~/.m2` que consumen `provider` y `purchase` |
| `./mvnw test -pl provider` | **BUILD SUCCESS** — 463 tests, 0 fallos, 0 errores, 0 skipped |
| `./mvnw verify -pl provider -Dtest=*IT -DfailIfNoSpecifiedTests=false` | **BUILD SUCCESS** — 35 IT, 0 fallos, 0 errores (SQL Server real vía Testcontainers) |
| `./mvnw test -pl purchase,app` | **BUILD SUCCESS** — purchase 171 tests y app 35 tests, 0 fallos |
| `./mvnw verify -pl purchase -Dtest=*IT -DfailIfNoSpecifiedTests=false` | **BUILD SUCCESS** — 13 IT de `PurchaseNoteLifecycleIT`, 0 fallos (el IT que resuelve el proveedor 3366 sembrado) |
| Fila física 3366 | el IT afirma por JDBC `CALL2 = 'GROB-GERAU'` y `TIPPOR = 'Portes Pagados'`, y la rehidratación devuelve `city = 'GROB-GERAU'` y `shippingService = 'Portes Pagados'` (antes: `''` y `null`). Sólo el régimen de IVA (`REGIVA`) sigue ausente |
| RED observado | el write path con servicio de porte ausente fallaba con `NullPointerException` en `ProviderCommercialMapper.toEntity` (`commercial.shippingService().value()` sobre un valor nulo); el resolver sin la regla de default fallaba con `expected: "Portes Pagados" but was: null` / `but was: "   "` |
| Cobertura de la regresión | `purchase` y `app` no afirman los valores de `CALL2`/`TIPPOR` (sólo que el seed se aplica limpio): el IT de compra resuelve el proveedor 3366 pero no lee esas dos columnas. Las aserciones a nivel de valor viven todas en `provider/` |

## Deviations

1. El default de `TIPPOR` se aplica en la capa `infrastructure` y no en la
   `application`: la etiqueta es dato físico de Wingest con dueño en `shared/`
   (ADR-021) y la capa `application` no puede importar `infrastructure`
   (guarda `ApplicationLayerDependencyTest`).
2. Un `shippingService` **en blanco** en el payload de Datom se sigue rechazando
   con 422 (invariante del VO `ShippingServiceName`, ADR-007) en lugar de
   convertirse en un default: el invariante "`TIPPOR` nunca vacío" se refiere al
   **valor escrito**; el VO sigue siendo el dueño de su invariante. El traductor
   cubre igualmente el valor en blanco (construido por la vía bypass) por
   robustez.
3. El read path no cambia: una fila legacy con `TIPPOR` vacío rehidrata `null`
   (ausencia es `null`, ADR-007). El default es una regla de **escritura**.
4. El `IT` de `purchase` se ejecutó además de la suite unitaria (`verify -Dtest=*IT`)
   porque consume la misma fila sembrada: confirma que el proveedor 3366 sigue
   resoliéndose tras cambiar `CALL2` y `TIPPOR`.

## Follow-up

- Ninguno. La decisión de diseño queda registrada en
  [`provider-use-real-fixture-3366`](provider-use-real-fixture-3366.md) (follow-ups
  cerrados) y en este documento.

## Next step

Ninguno. Los cambios quedan **sin commit** en el árbol de trabajo: el commit es
decisión del owner.
