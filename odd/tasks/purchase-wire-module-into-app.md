---
id: purchase-wire-module-into-app
module: purchase
title: "Cablear el módulo purchase en el ejecutable app: artefacto canónico, escaneo de beans, @EntityScan y @EnableJpaRepositories"
status: closed
updated: 2026-11-07
rf: RF-8, RF-8c, RF-8d
---

# Feature: purchase-wire-module-into-app

## Objective

Cerrar el follow-up de integración del módulo `purchase` en el ejecutable `app`, que estaba
declarado como paso pendiente en
[`purchase-delete-purchase-note`](purchase-delete-purchase-note.md) §"Next steps" (3).

El objetivo tiene dos caras inseparables:

1. **La dependencia Maven correcta.** `app/pom.xml` declaraba `erp-bridge-purchasing`, un artefacto
   que **no existe** en este repositorio: el artefacto real del módulo es `erp-bridge-purchase`
   (`purchase/pom.xml:13`). La dependencia se resolvía contra un JAR obsoleto que seguía en la caché
   local de Maven, de modo que la aplicación arrancaba sin el módulo `purchase` y sin warns de
   nada.
2. **El escaneo de Spring.** `ErpBridgeApplication` declaraba `@EntityScan` y `@EnableJpaRepositories`
   con los paquetes de `shared`, `customer`, `provider`, `catalog` y `sales`, pero **no** con los de
   `purchase`. Aunque la dependencia hubiera sido correcta, las entidades `PurchaseNoteEntity` /
   `PurchaseNoteLineEntity` y los repositorios `WingestPurchaseNoteJpaRepository` /
   `WingestPurchaseNoteLineJpaRepository` no se habrían registrado en runtime.

## Problem

La aplicación `app` es el **único** punto de agregación y arranque del monolito modular: su clase
principal `ErpBridgeApplication` es la que decide qué beans, qué entidades JPA y qué repositorios
existen en el contexto global.

El módulo `purchase` está completo a nivel de módulo (dominio, aplicación, infraestructura JPA,
adaptadores Wingest y adaptadores primarios HTTP), pero **no estaba cableado en `app`**:

- `app/pom.xml:45` declaraba `erp-bridge-purchasing`, un artefacto fantasma.
- `ErpBridgeApplication` no incluía los paquetes de `purchase` en `@EntityScan` ni en
  `@EnableJpaRepositories`.

El resultado era silencioso y peligroso: la aplicación arrancaba igual, `/actuator/health`
respondía `up`, y sólo faltaban las rutas de compra. Peor: la dependencia fantasma se resolvía
desde `~/.m2/repository/com/digalco/erp/erp-bridge-purchasing/`, un JAR obsoleto instalado por
algún estado anterior del repositorio, así que un `mvn install` podía dejar el artefacto fantasma
en la caché y enmascarar el error indefinidamente.

## Scope

### In

- `app/pom.xml` — dependencia `erp-bridge-purchasing` → `erp-bridge-purchase`.
- `app/src/main/java/com/digalco/erp/app/ErpBridgeApplication.java` — paquetes de `purchase`
  añadidos a `@EnableJpaRepositories` y a `@EntityScan`.
- `app/src/test/java/com/digalco/erp/app/PurchaseModuleWiringTest.java` — nuevo: verificación del
  cableado en el contexto real de la aplicación.
- `app/src/test/java/com/digalco/erp/app/ErpAdapterSelectorContractTest.java` — los dos adaptadores
  Wingest de `purchase` entran en el contrato del selector global `erp.adapter`.
- `odd/tasks/purchase-wire-module-into-app.md` — este documento.
- `odd/README.md` — fila nueva en la sección `purchase`.
- `odd/tasks/purchase-delete-purchase-note.md` — el paso pendiente (3) pasa a cerrado.

### Out

- **Los adaptadores de referencia del módulo `purchase`** (`ErpProviderReferenceGateway`,
  `ErpPaymentMethodReferenceGateway`, `ErpProductReferenceGateway`): siguen sin adaptador, así que
  `PurchaseNoteConfiguration` y `PurchaseNoteSyncController` **continúan dormidos** por su
  `@ConditionalOnBean`. `POST /api/purchase-notes/sync` sigue sin estar publicado. Es un follow-up
  propio, no de cableado.
- **La capa de IT de `purchase`** contra SQL Server real (Testcontainers): no es necesaria para
  cerrar el cableado; el contexto de `app` se verifica contra H2.
- **Cualquier `commit`**: el owner decide (AGENTS.md §9) y el enunciado de la sesión lo prohíbe
  explícitamente. El trabajo queda verificado en el working tree.
- **`SecurityConfig`**: `/api/purchase-notes/**` ya estaba autorizado.

## Constraints

- **Java 25** (`JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`, symlink
  `opt`).
- **Sin Lombok** (AGENTS.md §3, §10).
- **Sin Javadoc**; sólo comentarios `//` que expliquen un *porqué* no evidente.
- **Inyección por constructor**, sin `@Autowired` en campos.
- **TDD estricto** (skill `tdd-strict`): un test por comportamiento, el SUT corre de verdad.
- **Selector único de ERP** (ADR-018): `erp.adapter` es la única propiedad; los adaptadores de
  `purchase` ya la respetan (`@ConditionalOnProperty(name = "erp.adapter", havingValue =
  "wingest")`).
- **Patrón de los módulos ya cableados** (`sales`, `customer`, `provider`, `catalog`): los paquetes
  de `purchase` se añaden a los mismos arrays, en la misma posición relativa.

## Design decisions

1. **Se sigue el patrón literal de `sales`.** `sales` aporta
   `com.digalco.erp.sales.note.infrastructure.erp.wingest.repository` y
   `...entity`; `purchase` aporta `com.digalco.erp.purchase.infrastructure.erp.wingest.repository` y
   `...entity`. No se inventa un agrupador ni se usa un comodín: los arrays enumeran, módulo a
   módulo, los paquetes de persistencia.
2. **No se toca `scanBasePackages`.** Ya es `com.digalco.erp`, que cubre `com.digalco.erp.purchase`
   entero: los `@Component`, `@RestController` y `@Configuration` de `purchase` ya entraban en el
   escaneo. Lo que faltaba eran las dos listas explícitas de persistencia, porque Spring Boot no las
   deduce del escaneo de componentes.
3. **El test de cableado es un `@SpringBootTest` del módulo `app`, no un `ApplicationContextRunner`.**
   El contexto real es lo que hay que verificar: un `ApplicationContextRunner` con configuraciones a
   mano no probaría ni el `@EntityScan` ni el `@EnableJpaRepositories`. Además cubre el hueco que
   el verificador de [`purchase-delete-purchase-note`](purchase-delete-purchase-note.md) señaló como
   hallazgo menor: "el cableado condicional no lo ejercita ningún test".
4. **El test afirma la presencia de los beans, no su ausencia condicional.** La ausencia de
   `PurchaseNoteSyncController` es intencionada (los adaptadores de referencia no existen) y no debe
   become un test rojo cuando se implementen: por eso el test no afirma que el controller de
   sincronización falte.
5. **Los adaptadores de `purchase` entran en `ErpAdapterSelectorContractTest`.** Ese test es el que
   blinda la convención de ADR-018 (una sola propiedad global, sin prefijos por módulo). Los dos
   gateways Wingest de `purchase` la cumplen; dejarlos fuera era un agujero en el contrato.
6. **Se elimina el artefacto fantasma de la caché local.** `~/.m2/repository/com/digalco/erp/
   erp-bridge-purchasing/` se borró: sin esta limpieza, un `mvn install` sobre un estado anterior
   del repositorio podía volver a enmascarar el problema.

## Task checklist

- [x] **T1** — Sustituir `erp-bridge-purchasing` por `erp-bridge-purchase` en `app/pom.xml` y
      verificar que no queda ninguna referencia residual a `purchasing` en el reactor.
- [x] **T2** — Añadir los paquetes de `purchase` a `@EnableJpaRepositories` y a `@EntityScan` de
      `ErpBridgeApplication`, con el mismo patrón que `sales`.
- [x] **T3** — Test de cableado en `app` (`PurchaseModuleWiringTest`): repositorios registrados,
      entidades mapeadas, gateways bean, casos de uso publicados y controllers registrados.
- [x] **T4** — Añadir los dos adaptadores Wingest de `purchase` al contrato del selector global.
- [x] **T5** — Verificación: `./mvnw clean test -pl app -am` en verde sobre el reactor completo.
- [x] **T6** — Documentación: este documento, fila en el índice ODD y cierre del paso pendiente en
      `purchase-delete-purchase-note.md`.

## Acceptance criteria

- [x] `app/pom.xml` declara `com.digalco.erp:erp-bridge-purchase` y **no** declara
      `erp-bridge-purchasing`.
- [x] `grep -rn "purchasing" --include=pom.xml .` no devuelve ninguna dependencia (sólo queda la
      mención histórica en documentos, que no es una dependencia).
- [x] `ErpBridgeApplication` incluye
      `com.digalco.erp.purchase.infrastructure.erp.wingest.repository` en `@EnableJpaRepositories` y
      `com.digalco.erp.purchase.infrastructure.erp.wingest.entity` en `@EntityScan`.
- [x] El contexto de `app` registra `WingestPurchaseNoteJpaRepository` y
      `WingestPurchaseNoteLineJpaRepository`.
- [x] El metamodelo de JPA del contexto de `app` contiene `PurchaseNoteEntity` y
      `PurchaseNoteLineEntity` (tablas `albfaccp` y `albfaclp`).
- [x] El contexto de `app` publica `DeletePurchaseNoteUseCase`, `PurchaseNoteAuditor`,
      `AuditPurchaseNoteUseCase` y `AuditPurchaseNoteBatchUseCase`.
- [x] El contexto de `app` registra `PurchaseNoteDeleteController` y `PurchaseNoteAuditController`.
- [x] Los dos gateways Wingest de `purchase` cumplen el contrato del selector global `erp.adapter`.
- [x] `./mvnw clean test -pl app -am` → `BUILD SUCCESS`, sin fallos ni errores.

## Applicable checks

- `./mvnw clean test -pl app -am` (unit + slice + contexto de `app`; no requiere Docker).

## Verification evidence

```
./mvnw clean test -pl app -am  →  BUILD SUCCESS  (47.2 s)

ERP Bridge Parent .................................. SUCCESS
ERP Bridge Test Support ............................ SUCCESS
ERP Bridge Shared .................................. SUCCESS
ERP Bridge Customer ................................ SUCCESS
ERP Bridge Provider ............................... SUCCESS
ERP Bridge Catalog ................................. SUCCESS
ERP Bridge Sales ................................... SUCCESS
ERP Bridge Purchase ................................ SUCCESS
ERP Bridge App ..................................... SUCCESS
```

Resultados por módulo (contador de `surefire`):

| Módulo | Tests | Fallos | Errores |
|---|---|---|---|
| `app` | 30 | 0 | 0 |
| `purchase` | 162 | 0 | 0 |

Desglose de `app`:

| Clase | Tests |
|---|---|
| `ErpBridgeApplicationSmokeTest` | 4 |
| `ErpAdapterSelectorWiringTest` | 4 |
| `ErpAdapterSelectorContractTest` | 13 |
| `ErpSalesNoteAdapterWiringTest` | 4 |
| `PurchaseModuleWiringTest` | 5 |
| **Total** | **30** |

### El contexto levanta las tablas de compra

Salida del DDL de Hibernate en el test de contexto (`spring.jpa.hibernate.ddl-auto: create-drop`):

```
create table albfaccp (...)
create table albfaclp (...)
alter table if exists albfaclp
   add constraint FKlyfed94j5te7ab2yiq0afd1r4
   foreign key (can, ejealb, numalb)
   references albfaccp
```

Es la prueba de que el `@EntityScan` cubre `purchase`: sin él, Hibernate no habría generado
`albfaccp` ni `albfaclp` ni su FK.

### El rojo observado

El rojo se obtuvo **revirtiendo el cambio a propósito** y ejecutando el test, no por aserción
teórica. Son dos rojos independientes, uno por cada mitad del defecto:

**1. Sin el `@EnableJpaRepositories` / `@EntityScan` de `purchase`** (la dependencia Maven ya
corregida), el contexto de `app` **no arranca**:

```
UnsatisfiedDependencyException: Error creating bean with name 'wingestPurchaseNoteAuditGateway'
  ... Unsatisfied dependency expressed through constructor parameter 0:
  No qualifying bean of type '...WingestPurchaseNoteJpaRepository' available

[ERROR] Tests run: 5, Failures: 0, Errors: 5, Skipped: 0
[INFO] BUILD FAILURE
```

Es decir: sin el escaneo de repositorios, el `@Component` del gateway Wingest de compra no tiene su
dependencia y **la aplicación completa se cae**, no sólo la parte de compra.

**2. Con la dependencia `erp-bridge-purchasing` en `app/pom.xml`** (y el artefacto fantasma ya
eliminado de la caché local), el reactor ni siquiera compila:

```
[ERROR] Failed to execute goal on project erp-bridge-app: Could not resolve dependencies
        for project com.digalco.erp:erp-bridge-app:jar:0.1.0-SNAPSHOT
[ERROR] dependency: com.digalco.erp:erp-bridge-purchasing:jar:0.1.0-SNAPSHOT (compile)
[ERROR]   Could not find artifact com.digalco.erp:erp-bridge-purchasing:jar:0.1.0-SNAPSHOT
```

El artefacto fantasma sólo se resolvía porque un JAR obsoleto seguía en
`~/.m2/repository/com/digalco/erp/erp-bridge-purchasing/`; borrado, el fallo es ruidoso.

### Higiene

```
grep -rn "purchasing" --include=pom.xml .   →  vacío
grep -rn "lombok" app/src                   →  vacío
grep -rn '/\*\*' app/src/main               →  vacío
```

## Deviations and open decisions

1. **Sin commit.** El enunciado de la sesión lo prohíbe explícitamente y el owner decide (AGENTS.md
   §9): el trabajo queda íntegro en el working tree, verificado con el build completo.
2. **`POST /api/purchase-notes/sync` sigue sin estar publicado.** No es un fallo de cableado: los
   tres adaptadores de referencia (`ErpProviderReferenceGateway`,
   `ErpPaymentMethodReferenceGateway`, `ErpProductReferenceGateway`) no tienen implementación, así que
   `PurchaseNoteConfiguration` y `PurchaseNoteSyncController` no se activan. El cableado de `app`
   deja el módulo listo para que despierten cuando lleguen.
3. **`@ConditionalOnBean` a nivel de clase en las configuraciones de `purchase`.** Es un patrón
   frágil (el orden de evaluación depende del escaneo de componentes), y es la razón por la que el
   cableado de `purchase` no estaba cubierto por tests antes de este documento. Hoy funciona y queda
   verificado por `PurchaseModuleWiringTest`, pero migrar la condición a los métodos `@Bean` sería
   una mejora propia.
4. **Se borró el artefacto fantasma de `~/.m2`.** Es estado local, no versionado: un clon nuevo
   no lo tenía y por eso el fallo era silencioso en lugar de ruidoso.

## Next steps

1. Adaptadores de referencia del módulo `purchase`, que despiertan `POST /api/purchase-notes/sync`.
2. Capa de IT de `purchase` contra SQL Server real (Testcontainers).
3. Migrar los `@ConditionalOnBean` de nivel de clase de las configuraciones de `purchase` a nivel
   de método `@Bean`, para que el orden de evaluación deje de importar.

## Relevant files

- `app/pom.xml` — dependencia canónica `erp-bridge-purchase` (línea 45).
- `app/src/main/java/com/digalco/erp/app/ErpBridgeApplication.java` — `@EnableJpaRepositories` y
  `@EntityScan` con los paquetes de `purchase`.
- `app/src/test/java/com/digalco/erp/app/PurchaseModuleWiringTest.java` — nuevo: verificación del
  cableado en el contexto real.
- `app/src/test/java/com/digalco/erp/app/ErpAdapterSelectorContractTest.java` — los adaptadores
  Wingest de `purchase` en el contrato del selector global.
- `purchase/pom.xml` — `artifactId` canónico `erp-bridge-purchase` (línea 13).
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/repository/` — los dos
  repositorios JPA que ahora se registran en `app`.
- `purchase/src/main/java/com/digalco/erp/purchase/infrastructure/erp/wingest/entity/` — las dos
  entidades JPA que ahora se mapean en `app`.
