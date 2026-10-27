---
id: sales-scaffold-packages
module: sales
title: "Crear el esqueleto de paquetes del módulo sales/ replicando la convención Clean Architecture de customer/"
status: closed
updated: 2026-10-27
rf: none
---

# Feature: sales-scaffold-packages

## Título

Crear el esqueleto de paquetes del módulo `sales/` replicando exactamente la convención
de Clean Architecture ya validada en el módulo de referencia `customer/`.

## Contexto

El módulo `sales/` está declarado en el `pom.xml` raíz (`<module>sales</module>`) y
`app/pom.xml` ya depende de `erp-bridge-sales`, pero `sales/src/` no existía: el módulo
tenía únicamente su `pom.xml` (con una sola dependencia, `erp-bridge-shared`) y un
directorio `target/` vacío. No había árbol de fuentes, ni guard de arquitectura, ni
configuración de test.

Este feature es el análogo directo de `catalog-module-skeleton`
(`odd/tasks/catalog-module-skeleton.md`), que validó la convención para un módulo
nuevo: esqueleto de paquetes + POM con dependencias base + guard de arquitectura +
configuración de test, **sin entidades, sin VOs, sin DTOs, sin casos de uso, sin
adaptadores y sin controladores**.

### Estructura de referencia (`customer/`)

| Capa | Paquetes espejo en `sales/` |
|---|---|
| `domain/` | `entities`, `exception`, `valueobjects` |
| `application/` | `dto`, `mapper`, `ports`, `usecase` |
| `infrastructure/` | `config`, `erp/wingest/{adapter,entity,mapper,repository}`, `http/controller` |
| `src/test/java/` | espejo de `main` + `architecture` |

### Decisiones

- **`adapter/` y no `gateway/` en la ruta del adaptador.** El módulo de referencia
  `customer/` usa `infrastructure/erp/wingest/adapter/`. ADR-008 §6.1 deja el nombre de
  carpeta en `adapter/` de forma explícita ("el nombre de la clase es lo que importa");
  `catalog/` usa `gateway/` por su historia propia. El usuario-fixó `customer/` como
  referencia, así que `sales/` replica `customer/`.
- **Un único puerto placeholder `ErpSalesGateway`.** Es la pieza que hace posible el
  guard de arquitectura: `LayerDependencyScanner` lanza `IllegalStateException` si el
  árbol `src/main/java` no contiene ningún fichero de la capa `application`. Sin un
  fichero en `application/`, el guard no puede existir, y AGENTS.md §10 exige guard
  para todo módulo con capa `application`. El puerto nace **vacío** a propósito: las
  firmas llegarían con RF-1/RF-3/RF-7 y un contrato inventado es deuda, no diseño.
  El nombre sí es estable (ADR-008: `Erp<Capability>Gateway`).
- **Sin sub-paquetes de faceta en `mapper/`.** `customer/` descompone su mapper en
  `address/`, `commercial/`, `contact/`, `identification/`, `others/`, `payment/`
  porque son las facetas del agregado `Customer`. Las facetas del agregado de ventas no
  existen todavía: replicarlas sería inventar estructura.
- **Sin YAML en `sales/src/main/resources/`.** Los perfiles viven sólo en
  `app/src/main/resources/`. Un `application.yml` dentro del JAR de `sales/` competiría
  con el de `app/` en el classpath y Spring Boot resuelve `classpath:/application.yml`
  de forma no determinista.
- **Sin Lombok, `domain/` Java puro** (AGENTS.md §3, §10).

### Fuera de alcance

- Entidades, VOs, DTOs, mappers, casos de uso, adaptadores, controladores.
- `SalesConfiguration` con su `@ConditionalOnProperty(name = "erp.adapter", ...)`.
- Alturas en `ErpBridgeApplication` (`@EnableJpaRepositories` / `@EntityScan`): se
  añaden cuando exista la primera entidad JPA del módulo.
- Tests de integración contra SQL Server (requieren la entidad JPA).

## Checklist de tareas

- [x] **T1** — `odd/tasks/sales-scaffold-packages.md` creado (este documento).
- [x] **T2** — Árbol de paquetes `com.digalco.erp.sales` en `src/main/java` con
  `.gitkeep` en las hojas vacías.
- [x] **T3** — `application/ports/ErpSalesGateway.java` (placeholder, puerto vacío).
- [x] **T4** — `src/main/resources/.gitkeep` (presente y versionado, sin YAML).
- [x] **T5** — `sales/pom.xml`: dependencias base de `customer` + property de base IT
  `erp_bridge_it_sales`.
- [x] **T6** — `src/test/resources/application-test.yml` + `logback-test.xml`.
- [x] **T7** — Árbol de paquetes espejo en `src/test/java` con `.gitkeep` en las hojas
  vacías.
- [x] **T8** — `src/test/java/.../architecture/ApplicationLayerDependencyTest.java`
  (guard de arquitectura del módulo).
- [x] **T9** — Índice ODD (`odd/README.md`): sección `sales` + vocabulario de `module`.
- [x] **T10** — `./mvnw -pl sales test` en verde + `app/` sigue compilando.

## Criterios de aceptación

- `./mvnw -pl sales test` termina con 0 fallos.
- `./mvnw -pl app clean compile` termina con exit 0 (`app` depende de `sales`).
- `find sales/src/main/java -name '*.java'` devuelve exactamente 1 fichero
  (`ErpSalesGateway.java`).
- `grep -rn 'org.springframework\|jakarta.persistence' sales/src/main/java` → vacío.
- `grep -rn 'Lombok\|@Data\|@Builder' sales/src` → vacío.
- `grep -rn 'com.digalco.erp.sales.infrastructure' sales/src/main/java` → vacío
  (el guard de arquitectura pasa).
- `find sales/src/main -name '*.yml' -o -name '*.yaml'` → vacío.
- `ls -a sales/src/main/resources` contiene sólo `.gitkeep`.

## TDD mode

**No aplicable.** No hay comportamiento: no hay entidades, ni casos de uso, ni
adaptadores. El único test es el guard de arquitectura, que verifica una propiedad
estructural del árbol de fuentes y no un comportamiento de negocio.

## Estado

**DONE**

## Verificación

```
./mvnw -pl shared,test-support install -DskipTests -q   → exit 0
./mvnw -pl sales test                                  → Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
                                                         (Running com.digalco.erp.sales.architecture.ApplicationLayerDependencyTest)
./mvnw -pl sales install -DskipTests -q                 → exit 0
./mvnw -pl app clean compile                            → BUILD SUCCESS (2 source files)
```

Comprobaciones de aceptación (todas vacías = correcto):

```
find sales/src/main/java -name '*.java'                    → 1 (sólo ErpSalesGateway.java)
grep -rn 'org.springframework\|jakarta.persistence' sales/src/main/java   → vacío
grep -rn 'Lombok\|@Data\|@Builder' sales/src                → vacío
grep -rn 'com.digalco.erp.sales.infrastructure' sales/src/main/java → vacío
find sales/src/main -name '*.yml' -o -name '*.yaml'         → vacío
ls -a sales/src/main/resources                             → sólo .gitkeep
diff sales/src/test/resources/application-test.yml catalog/src/test/resources/application-test.yml   → exit 0
diff sales/src/test/resources/logback-test.xml catalog/src/test/resources/logback-test.xml          → exit 0
```

Árbol de `sales/src` creado (29 directorios, 27 `.gitkeep` + 2 ficheros Java + 2 recursos de test):

```
sales/src/main/java/com/digalco/erp/sales/
├── application/{dto,mapper,ports,usecase}
├── domain/{entities,exception,valueobjects}
└── infrastructure/
    ├── config/
    ├── erp/wingest/{adapter,entity,mapper,repository}
    └── http/controller/

sales/src/test/java/com/digalco/erp/sales/
├── application/{dto,mapper,ports,usecase}
├── architecture/            → ApplicationLayerDependencyTest.java
├── domain/{entities,exception,valueobjects}
└── infrastructure/
    ├── config/
    ├── erp/wingest/{adapter,entity,mapper,repository,testutil}
    └── http/controller/
```

## Próximo paso

Feature de RF-1/RF-3/RF-7: contrato de `ErpSalesGateway` (búsqueda de facturas y
albaranes) y el primer caso de uso de búsqueda de facturas de venta.

## Ficheros relevantes

- `sales/pom.xml` — dependencias base (espejo de `customer/pom.xml`) + base IT propia.
- `sales/src/main/java/com/digalco/erp/sales/application/ports/ErpSalesGateway.java` —
  puerto placeholder.
- `sales/src/test/java/com/digalco/erp/sales/architecture/ApplicationLayerDependencyTest.java`
  — guard de arquitectura.
- `sales/src/test/resources/application-test.yml` — perfil de test del módulo.
- `sales/src/test/resources/logback-test.xml` — captura de SQL para tests de persistencia.
- `odd/README.md` — índice ODD (sección `sales` + vocabulario de `module`).
