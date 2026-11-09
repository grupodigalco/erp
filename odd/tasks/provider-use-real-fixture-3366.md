---
id: provider-use-real-fixture-3366
module: provider
title: "El proveedor real 3366 (CHG-Meridian AG) como fixture canónico del módulo provider"
status: closed
updated: 2026-11-08
rf: RF-5
---

# Feature: provider-use-real-fixture-3366

## Goal

Que los tests y fixtures del módulo `provider` adopten al proveedor real **3366 /
CHG-Meridian AG** (GROB-GERAU / Hessen / Alemania) como el caso de prueba canónico,
sustituyendo los datos inventados (`EMPRESA TEST S.L.`, `B12345678`, `15010`,
`A Coruña`, `+34 981123456`, `user@example.com`, …) por los datos reales ya
sembrados en `test-support/src/main/resources/seed/wingest-proveedo.sql`.

## Why

El módulo `provider` probaba contra un proveedor ficticio íntegramente español: un
NIF/CIF con prefijo `B`, residencia `SPAIN`, un código postal de 5 dígitos, un
teléfono `+34` y una forma de pago `00`. Eso deja **sin cubrir** el único caso real
no español del proyecto: un proveedor de la UE con CIF comunitario.

El proveedor 3366 ya existe como fila real sembrada (feature `seed-real-provider-3366`),
pero los tests del módulo no la consumían: el `IT` del gateway sembraba su propio
proveedor de prueba y el resto de la suite usaba datos inventados. Además, la fila
real tiene una forma física que los inventados nunca exercise: `CALL2` vacío,
`TIPPOR` vacío, `REGIVA` vacío, `TEL1` sin prefijo internacional y `CODPOS` con
prefijo de país (`DE-64521`).

## Scope

| Fichero | Cambio |
|---|---|
| `provider/src/test/.../testutil/Provider3366.java` | **nuevo** — fixture canónica con las constantes de la fila real y las proyecciones `POPULATION` (`DE-64521`) y `PAYMENT_METHOD` (`XI`) |
| `provider/src/test/.../wingest/testutil/ProviderMother.java` | los defaults pasan a ser el proveedor real 3366; nuevos setters (`withProvince`, `withStreet`, `withContactFirstName`, …) y alias `chgMeridianAg()` |
| `provider/src/test/.../wingest/entity/ProviderEntityMother.java` | los defaults pasan a ser la fila física real sembrada; alias `chgMeridianAg()` |
| `provider/src/test/.../wingest/gateway/WingestProviderGatewayIT.java` | consume el seed real (`MssqlSeedScripts.seedWingestProvider()`),counts acotados por código y 4 tests nuevos sobre la fila real |
| `provider/src/test/.../wingest/mapper/**` (7 ficheros) | asserts alineados con la fixture real + cobertura nueva del prefijo de país del CIF, `TIPODNI`/`TIPIVACL2` de la UE, `USUPROP` de 4 líneas y la fila física |
| `provider/src/test/.../wingest/adapter/**` (2 ficheros) | los casos ES/PT construyen su sujeto explícitamente; se añaden los casos DE |
| `provider/src/test/.../application/dto/**`, `application/mapper`, `application/usecase` | el DTO canónico es el proveedor real; el payload JSON del controlador es el real (sin `streetType`, `streetNumber` ni `phonePrefix`) |
| `provider/src/test/.../domain/entities`, `domain/valueobjects` | el agregado y el VO canónicos son los del proveedor real |

**Out of scope**: ningún cambio de producción (`provider/src/main/java`), ni en
`shared/`, `test-support/`, `app/` u otros módulos. Los seeds no se tocan: la fila
real ya era la fuente de verdad.

## Constraints

- La fixture y `seed/wingest-proveedo.sql` no pueden divergir: la fila sembrada es
  la verdad física y el IT la contrasta columna a columna.
- El CIF físico de un proveedor no español lleva el prefijo de país
  (`ProviderCifColumnTranslator`): el valor de dominio es `146349520` y la columna
  `DE146349520`. El contrato REST viaja **sin** prefijo (ADR-042).
- El seed script corre en su **propia** conexión JDBC, fuera de la transacción del
  test: sus filas sobreviven a cada método de test y el script debe ejecutarse
  **antes** de cualquier escritura JPA (si no, su lectura de `forpag`/`poblacio`
  se queda bloqueada detrás de un insert no confirmado). Es el mismo patrón que
  ya usa `PurchaseNoteLifecycleIT`.
- Un test cuyo sujeto es el comportamiento español (prefijo del CIF ES/PT, `tipodni`
  0..6, `tipivacl2` 1..4, la estrategia de código postal ES) **conserva** sus datos
  españoles, pero los construye explícitamente: ya no se apoyan en los defaults de
  la fixture.
- `ProviderCommercialMapper.toEntity` no admite un servicio de porte `null`, así que
  la fixture de dominio conserva un valor de catálogo (`Portes Pagados`) aunque la
  fila real tenga `TIPPOR` vacío. **Obsoleto**: el `write path` admite hoy el
  servicio de porte ausente y aplica ese mismo default (ver
  [`provider-3366-call2-tippor-alignment`](provider-3366-call2-tippor-alignment.md)).

## Tasks

- [x] T1 — Fixture canónica `Provider3366` con las constantes y las proyecciones
      reales, ligada por comentario al seed script.
- [x] T2 — `ProviderMother`: defaults = proveedor real 3366 (dominio/payload).
- [x] T3 — `ProviderEntityMother`: defaults = fila física real sembrada.
- [x] T4 — Tests de infraestructura (mappers, entity, adapters): asserts alineados
      con la fixture real + cobertura nueva del caso UE.
- [x] T5 — `WingestProviderGatewayIT`: consumo del seed real, counts acotados por
      código y tests nuevos sobre la fila real.
- [x] T6 — Tests de aplicación, dominio y controlador: DTO/VO/payload canónicos
      reales, conservando los casos cuyo sujeto es explícitamente español.
- [x] T7 — Verificación: `./mvnw test -pl provider` y
      `./mvnw verify -pl provider -Dtest=*IT -DfailIfNoSpecifiedTests=false`.

## Verification

| Check | Resultado |
|---|---|
| `./mvnw test -pl provider` | **BUILD SUCCESS** — 459 tests, 0 fallos, 0 errores |
| `./mvnw verify -pl provider "-Dtest=*IT" -DfailIfNoSpecifiedTests=false` | **BUILD SUCCESS** — 35 IT, 0 fallos (10 de `WingestProviderGatewayIT`, 24 de `ProviderEntityMappingIT`, 1 de `MssqlRuntimeIT`) |
| Fila física real | el IT contrasta por JDBC las columnas de `proveedo` 3366 contra `Provider3366`: `CIF 'DE146349520'`, `TIPODNI 1`, `TIPIVACL2 2`, `TIPIVA 'M'`, `REGIVA ''`, `FORPAG 'XI'`, `TEL1 '497515030'`, `CALL2 'GROB-GERAU'`, `CODPOS 'DE-64521'`, `USUPROP` de 4 líneas. (`CALL2` y `TIPPOR` se alinearon después con el `write path`: ver [`provider-3366-call2-tippor-alignment`](provider-3366-call2-tippor-alignment.md)) |
| Aislamiento transaccional | los counts se acotan por `codpro`: la fila sembrada (confirmada fuera de la transacción) no contamina el conteo de las filas que el test revierte |

## Deviations

1. ~~La fila real guarda `CALL2` vacío, así que la ciudad rehidratada es
   **ausente** (`null`)~~ — **resuelto**: la fila canónica 3366 guarda ahora la
   ciudad en `CALL2` (`'GROB-GERAU'`), igual que el `write path` la proyecta, y
   la ciudad rehidratada es presente. Ver
   [`provider-3366-call2-tippor-alignment`](provider-3366-call2-tippor-alignment.md).
2. ~~La fila real guarda `TIPPOR` y `REGIVA` vacíos: el servicio de porte y el
   régimen de IVA rehidratados son ausentes. La fixture de **dominio** no puede
   reproducir el `TIPPOR` vacío (el write path no admite `null`).~~ —
   **resuelto**: `TIPPOR` guarda `'Portes Pagados'` y el write path admite ahora
   un servicio de porte ausente (aplicando ese mismo default). `REGIVA` sigue
   vacío — el régimen de IVA sigue siendo **ausente** por diseño (no es una
   columna con valor por defecto).
3. ~~El `write path` proyecta la ciudad en `CALL2` y el servicio de porte en
   `TIPPOR`, así que una fila 3366 escrita por el bridge difiere de la fila real
   sembrada en esas dos columnas.~~ — **resuelto**: el seed canónico se alinea
   con el `write path` en ambas columnas, de modo que la fila sembrada y la fila
   que el bridge escribe coinciden.

## Follow-up

- ~~Decidir si el `write path` debe dejar `CALL2` vacío cuando la ciudad ya está
  en la fila maestra de `poblacio` (hoy la duplica en la fila de `proveedo`).~~
  — **Cerrado**: la duplicación se mantiene. `CALL2` lleva siempre la ciudad
  (`'GROB-GERAU'`, el mismo `POB` que `poblacio` de `DE-64521`) y el seed
  canónico deja de contradecir al `write path`.
- ~~Evaluar un servicio de porte ausente (`null`) en `ProviderCommercial`, que
  `ProviderCommercialMapper.toEntity` no admite hoy.~~ — **Cerrado**: el
  `write path` admite el servicio de porte ausente y escribe `'Portes Pagados'`
  en `TIPPOR` (nunca nulo ni cadena vacía), mediante
  `ProviderTipporColumnResolver`. El default vive en la capa `infrastructure`
  (la etiqueta es dato físico de Wingest, con dueño en `shared/`), no en el DTO;
  el `read path` no cambia (una fila legacy con `TIPPOR` vacío sigue
  rehidratando `null`).

## Next step

Ninguno. Los cambios quedan **sin commit** en el árbol de trabajo: el commit es
decisión del owner.
