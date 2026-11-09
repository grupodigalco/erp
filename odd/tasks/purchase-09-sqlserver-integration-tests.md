---
id: purchase-09-sqlserver-integration-tests
module: purchase
title: "Pruebas de integración SQL Server del ciclo de vida del albarán de compra"
status: closed
updated: 2026-11-08
rf: RF-8
---

# Tracking: pruebas de integración SQL Server del albarán de compra (RF-8)

> **Scope:** `purchase/src/test/java/com/digalco/erp/purchase/application/PurchaseNoteLifecycleIT.java`,
> `purchase/src/test/java/com/digalco/erp/purchase/application/PurchaseNoteUseCaseJpaTestConfiguration.java`,
> `purchase/pom.xml`.
> **Reference style:** `sales/src/test/java/com/digalco/erp/sales/note/infrastructure/erp/wingest/gateway/WingestSalesNoteGatewayIT.java`
> (misma estrategia de base de datos de test: `AbstractMssqlIT` + `@DataJpaTest` + `ddl-auto: create-drop`).

## Objective

Cerrar el módulo `purchase` con una prueba de integración contra **Microsoft SQL Server real** que
recorra el ciclo de vida completo del albarán de compra: sincronización inicial, sincronización
idempotente con reconciliación de líneas por `NUMLIN`, guard de facturación (`NUMFAC > 0`),
auditoría de lectura sin discrepancias falsas y borrado en cascada.

## Problem

El módulo `purchase` tiene cobertura unitaria y de slice (`SyncPurchaseNoteUseCaseTest`,
`WingestPurchaseNoteGatewayTest`, `WingestPurchaseNoteGatewaySliceTest`, controllers), pero **ninguna
prueba corre contra SQL Server**. Toda la capacidad SQL Server del repositorio está en `sales`,
`customer`, `provider`, `catalog` y `shared` (ADR-019, ADR-020). El albarán de compra es el único
documento del ERP que escribe en dos tablas con FK entre ellas (`albfaccp` → `albfaclp`) y que
reserva identificadores técnicos (`IDCOMPRA`, `IDLINEA`) desde `newcontador`: sin una prueba contra
el motor real, la física de esas escrituras no está probada.

## Why

- `create-drop` de Hibernate sobre SQL Server es lo que valida de verdad los `numeric(19,6)`,
  los `IDENTITY` y la FK `albfaclp → albfaccp`; en H2 el dialecto perdona cosas que SQL Server no.
- La reconciliación por `NUMLIN` (ADR-029 para venta, misma mecánica en compra) sólo se demuestra
  contra la base real: la identidad de la fila (`IDRECNO`) y el bloque de identificadores
  (`IDLINEA`) se reservan con un `UPDATE` atómico sobre `newcontador`.
- La auditoría (ADR-045) compara el snapshot esperado —construido con los mappers de escritura—
  con el leído de la tabla: sólo contra SQL Server se detecta una discrepancia falsa por escala o
  por relleno de `char(n)`.

## Design decisions

| Decisión | Motivo |
|---|---|
| **Misma estrategia de base de datos que `sales`**: `extends AbstractMssqlIT` + `@DataJpaTest` + `@AutoConfigureTestDatabase(replace = NONE)` + `@ActiveProfiles("test")` + `ddl-auto: create-drop` | Decisión ya tomada por el owner. El esquema lo genera Hibernate desde el mapeo JPA, sobre la base de datos propia del módulo; no hay scripts DDL manuales ni collations que depurar |
| **No se toca `test-support`**: ni `MssqlSeedScripts` ni nuevos scripts `seed/` | `test-support` ya aporta el contenedor único (ADR-019, ADR-020), el provisionado de una base por módulo y el sembrado del catálogo `articulo` (`MssqlSeedScripts.seedWingestArticles()`), que es justo lo que `sales` consume |
| Base de datos propia `erp_bridge_it_purchase` declarada en `purchase/pom.xml` | Una base por módulo (ADR-020): el módulo `purchase` no puede compartir base con `sales` |
| El IT vive en `com.digalco.erp.purchase.application`, junto a `PurchaseNoteUseCaseJpaTestConfiguration` | Precedente `sales`: `SalesNoteUseCaseJpaTestConfiguration` + `SyncSalesNoteUseCaseIT`. `@DataJpaTest` encuentra el `@SpringBootConfiguration` subiendo por el árbol de paquetes |
| Los casos de uso se declaran como beans de una `@TestConfiguration` anidada, no importando `PurchaseNoteConfiguration` / `PurchaseNoteDeleteConfiguration` / `PurchaseNoteAuditConfiguration` | Esas tres clases están condicionadas con `@ConditionalOnBean`, que sólo es fiable en auto-configuración; en un slice de test se evalúa antes de que existan los beans del gateway y la configuración se descartaría en silencio |
| Los guards de existencia se montan con los adaptadores reales (`WingestProviderReferenceGateway`, `WingestPaymentMethodReferenceGateway`, `WingestProductReferenceGateway`) sobre las APIs públicas de `provider`, `shared` y `catalog` | El IT tiene que probar el camino completo, no un doble. El guard de artículo necesita el catálogo `articulo` sembrado, de ahí `MssqlSeedScripts.seedWingestArticles()` |
| `PostalCodeProjectionResolver` es el único mock (`@MockitoBean`) | Es una dependencia de lectura del `WingestProviderGateway` que este IT no ejercita: el guard sólo necesita `existsByCode` |
| Las aserciones leen las columnas con `JdbcTemplate` en SQL crudo | Es la única forma de comprobar el valor físico (escala, relleno, `IDENTITY`) que queda en la base, no sólo el estado rehidratado por JPA |

## Scope (allowed edit surfaces)

- `purchase/src/test/java/com/digalco/erp/purchase/application/PurchaseNoteLifecycleIT.java` (nuevo)
- `purchase/src/test/java/com/digalco/erp/purchase/application/PurchaseNoteUseCaseJpaTestConfiguration.java` (ya existía sin seguimiento)
- `purchase/pom.xml`

Fuera de scope (y por tanto fuera del diff): `shared/`, `sales/`, `test-support/`,
`purchase/src/main/`.

## Checklist

- [x] T1 — Base de datos propia del módulo declarada en `purchase/pom.xml`.
- [x] T2 — Retirados los scripts DDL manuales (`purchase/src/test/resources/ddl/purchase-support.sql`,
      `test-support/src/main/resources/seed/wingest-purchase-satellites.sql`) y el ensanche de
      `MssqlSeedScripts`: la estrategia es la de `sales`, no DDL a mano.
- [x] T3 — `PurchaseNoteLifecycleIT` con los cinco escenarios del ciclo de vida.
- [x] T4 — `./mvnw verify -pl purchase -Dtest=*IT -DfailIfNoTests=false` en verde.

## Acceptance criteria

1. El sync inicial persiste cabecera y líneas en `albfaccp` / `albfaclp` y reserva `IDCOMPRA` y
   `IDLINEA` desde `newcontador`.
2. Un segundo sync idéntico no duplica filas ni consume identificadores nuevos.
3. Un sync con líneas modificadas reconcilia por `NUMLIN`: la línea que sobrevive conserva
   `IDRECNO` e `IDLINEA`, la línea que desaparece se borra y la línea nueva recibe un
   identificador recién reservado.
4. Con `NUMFAC > 0` en la cabecera, el sync y el borrado se rechazan con el error de
   facturación y la fila sobrevive.
5. La auditoría de un albarán recién sincronizado no reporta ninguna discrepancia, y sí reporta
   una cuando el payload difiere.
6. El borrado elimina la cabecera y todas sus líneas.

## Verification evidence

- `./mvnw clean verify -pl purchase` →
  - surefire (unitarios y slice): `Tests run: 171, Failures: 0, Errors: 0, Skipped: 0`.
  - failsafe (integración contra SQL Server): `Tests run: 13, Failures: 0, Errors: 0, Skipped: 0`.
    - 3 — sincronización inicial (persistencia de cabecera y líneas, contadores `IDCOMPRA`/`IDLINEA`/`NUMALBPRO`, rechazo por proveedor inexistente).
    - 3 — sincronización idempotente y reconciliación por `NUMLIN` (identidad de fila y de línea, línea eliminada, línea añadida, totales de cabecera).
    - 2 — guard de facturación (`NUMFAC > 0` bloquea el sync y el borrado).
    - 2 — auditoría (cero discrepancias sobre el albarán recién puenteado; una discrepancia `TOTFAC` cuando el payload difiere).
    - 2 — borrado en cascada (cabecera y líneas desaparecen) y `NotFound` de una nota inexistente.
    - 1 — el motor es realmente `Microsoft SQL Server`.

## Next steps

- Ninguno pendiente para RF-8. Queda abierto (no cubierto aquí) el IT de lote
  (`AuditPurchaseNoteBatchUseCase`, ADR-046) contra SQL Server.
