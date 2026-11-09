---
id: task-17-domain-purity-guard
module: transversal
title: "TASK-17: guardas de pureza del dominio — el núcleo no depende de ningún framework"
status: closed
updated: 2026-11-09
rf: none
---

# Tracking: TASK-17 — la pureza del dominio, vigilada por el build

> **Scope:** `test-support/.../architecture/` (el escáner compartido y sus tests), los
> guard tests de arquitectura de `shared/`, `customer/`, `provider/`, `catalog/`, `sales/` y
> `purchase/`, la skill `clean-architecture`, `AGENTS.md` §10 y el ADR que posee la
> convención.
> **Reference:** auditoría SOLID & DRY (TASK-17), `clean-architecture` §1/§2, ADR-002 §5
> (Clean Architecture: capas y dependencias).
> **Out of scope:** cualquier cambio de código de producción — el dominio **ya es puro**;
> esta tarea no toca una sola clase de `domain/`.

## Objective

Que la pureza del dominio deje de ser una convención informal y pase a ser **una regla
verificada por el build en los seis módulos de negocio**, con un único escáner reutilizable
y sin copias del patrón de detección.

## Problem

### 1. El dominio ya es puro — el defecto es la AUSENCIA DE UNA GUARDA

La auditoría recorrió los 145 ficheros de `*/src/main/java/**/domain/**` de `shared`,
`sales`, `customer`, `provider`, `catalog` y `purchase`. **No hay ni un solo** import ni
anotación de Jackson, Jakarta/Javax Validation, Spring, JPA/Hibernate o Lombok. La única
anotación presente en todo el dominio es `@Override`.

Es decir: TASK-17 **no es una tarea de remediación sino de endurecimiento de la guarda**.

### 2. Sólo un módulo vigila, y sólo con dos de las siete familias

`purchase/` es el único módulo con una comprobación de pureza de framework, y su regex
privada cubre **2 de las 7 familias** detectadas (`org.springframework.*`,
`jakarta.persistence.*`). Los otros cinco módulos no vigilan nada.

### 3. La regla es más ancha que su propia verificación

El texto de `skills/clean-architecture/SKILL.md` dice que `domain/` es Java puro con
**cero** imports de framework, pero los comandos de verificación de sus filas 1 y 3 sólo
grep-an un subconjunto (`org.springframework|jakarta.persistence` y
`@Entity|@Repository|@RestController`). Una regla que no se verifica no es una regla.

### 4. El patrón de detección está copiado, no compartido

El regex `FRAMEWORK_IMPORT` vive como constante privada dentro de
`purchase/.../architecture/ApplicationLayerDependencyTest.java`, con sus propios helpers
para leer ficheros y extraer paquetes. El escáner reutilizable
(`test-support/.../architecture/LayerDependencyScanner.java`) ya resuelve el mismo problema
para la regla *application → infrastructure*: comentario-y-cadena-consciente, orden
determinista y fallo ruidoso. La regla de pureza de framework debe vivir **ahí**, no
copiada en un módulo.

## Why

- **DRY**: una sola implementación de la detección, consumida por los seis módulos.
- **Single source of truth**: el vocabulario de frameworks prohibidos vive en un único
  sitio; ampliarlo no exige tocar seis módulos.
- **Fail loudly**: si el path escaneado deja de contener ficheros de la capa, la guarda
  falla en lugar de pasar en silencio (un guard que no escanea nada no vigila nada).
- **La regla y su verificación coinciden**: lo que el documento afirma y lo que el build
  comprueba son la misma cosa.

## Design decisions

1. **El escáner compartido es el único dueño de la detección.** Se amplía
   `LayerDependencyScanner` (que ya es el dueño del patrón comentario-y-cadena-consciente,
   del formato de informe `ruta.java:LÍNEA: línea` y del orden determinista) con dos
   capacidades nuevas. **No se toca** `precisionLosingConstructors(Path)`: el cambio es
   puramente aditivo.

2. **Un método general + dos entradas por capa.** El método general recibe el segmento de
   capa y el vocabulario prohibido; las entradas por capa fijan el vocabulario:

   ```java
   layerFrameworkReferences(Path sourceRoot, String layerSegment, List<String> forbiddenPackages)
   domainFrameworkReferences(Path sourceRoot)      // 7 familias
   applicationFrameworkReferences(Path sourceRoot) // 2 familias
   ```

3. **Vocabulario por capa.** El **dominio** prohíbe las 7 familias: `org.springframework.`,
   `jakarta.persistence.`, `jakarta.validation.`, `javax.validation.`,
   `com.fasterxml.jackson.`, `org.hibernate.`, `lombok.`. La **aplicación** conserva el
   vocabulario estrecho de hoy (`org.springframework.` y `jakarta.persistence.`): sus DTOs
   llevan legítimamente las anotaciones de Bean Validation, y endurecer esa capa sería
   una mentira (`clean-architecture` §4 lo dice: validar una request HTTP es un DTO de
   `application/` con anotaciones de Jakarta).

4. **La detección cubre imports, static imports y uso completamente cualificado.** Se
   analiza el código con los comentarios **y los literales de cadena** en blanco, de modo
   que una mención en un comentario o en un texto no se confunde con una referencia real,
   pero un `@org.springframework...` o un tipo sin import sí se detectan.

5. **La capa se detecta por segmento de path**, igual que la detección `application` ya
   existente: `sales/note/domain/...` y `sales/invoice/domain/...` se encuentran sin
   configuración por módulo.

6. **`app/` se queda fuera**: no tiene capa `domain/` ni `application/`; la regla de
   "cero ficheros ⇒ fallo ruidoso" lo rechazaría, y la asimetría es intencionada.

7. **`purchase/` delega.** Se borra el regex `FRAMEWORK_IMPORT` y sus helpers privados, y
   el test llama al escáner compartido: dominio con el vocabulario ancho y aplicación con
   el estrecho. La cobertura se conserva y la copia desaparece.

8. **La regla vive en tres sitios, cada uno con su rol**: el ADR-002 §5 (la verdad
   canónica de la convención), la skill `clean-architecture` (el checklist operativo que
   el agente carga) y `AGENTS.md` §10 (la regla corta en forma de ❌).

## Scope (autorizado)

**Se modifican:**
- `test-support/.../architecture/LayerDependencyScanner.java` (capacidades nuevas, aditivas).
- `test-support/.../architecture/FrameworkReferenceScannerTest.java` (nuevo).
- `shared/.../architecture/DomainFrameworkPurityTest.java` (nuevo).
- `customer/.../architecture/DomainFrameworkPurityTest.java` (nuevo).
- `provider/.../architecture/DomainFrameworkPurityTest.java` (nuevo).
- `catalog/.../architecture/DomainFrameworkPurityTest.java` (nuevo).
- `sales/.../architecture/DomainFrameworkPurityTest.java` (nuevo).
- `purchase/.../architecture/ApplicationLayerDependencyTest.java` (delega en el escáner).
- `skills/clean-architecture/SKILL.md` (filas 1 y 3 de la tabla de scoring).
- `docs/architecture/adr/ADR-002-stack-tecnológico.md` §5 (la regla y su guarda).
- `AGENTS.md` §7 (fila del ADR-002) y §10 (regla dura).
- `odd/tasks/task-17-domain-purity-guard.md` (nuevo) y `odd/README.md` (índice).

**No se modifican:** ninguna clase de producción de `domain/`; ningún `pom.xml` — el
escáner vive en `test-support`, que todos los módulos ya consumen en scope `test`.

## Checklist

- [x] T-01 Test del escáner: import de Jackson en dominio → reportado
- [x] T-02 Test del escáner: import de `jakarta.validation` en dominio → reportado
- [x] T-03 Test del escáner: static import → reportado
- [x] T-04 Test del escáner: uso completamente cualificado sin import → reportado
- [x] T-05 Test del escáner: fichero de dominio limpio → nada reportado
- [x] T-06 Test del escáner: DTO de aplicación con `jakarta.validation` → NO reportado
- [x] T-07 Test del escáner: cero ficheros de dominio ⇒ fallo ruidoso
- [x] T-08 `LayerDependencyScanner`: capacidad de referencias a framework (aditiva)
- [x] T-09 Guard test de dominio en `shared/`
- [x] T-10 Guard test de dominio en `customer/`
- [x] T-11 Guard test de dominio en `provider/`
- [x] T-12 Guard test de dominio en `catalog/`
- [x] T-13 Guard test de dominio en `sales/` (dominio anidado `note/` e `invoice/`)
- [x] T-14 `purchase/` delega en el escáner compartido (regex y helpers borrados)
- [x] T-15 Skill `clean-architecture`: la verificación cubre el vocabulario completo
- [x] T-16 ADR-002 §5: la regla de pureza y su guarda
- [x] T-17 `AGENTS.md` §10: regla dura
- [x] T-18 Suites en verde + evidencia RED/GREEN de que la guarda muerde
- [x] T-19 Feature document en `status: closed` + índice `odd/README.md` actualizado

## Acceptance criteria

1. `LayerDependencyScanner` expone la detección de referencias a framework en el dominio
   (7 familias) y en la aplicación (2 familias).
2. Los seis módulos de negocio tienen un guard test que falla si su `domain/` referencia
   cualquier framework de las 7 familias.
3. `purchase/.../ApplicationLayerDependencyTest` no contiene ningún regex de framework
   propio.
4. El comentario o el literal de cadena que menciona un framework **no** es una
   violación; el uso completamente cualificado **sí** lo es.
5. `./mvnw -pl <módulo> test` en verde en los siete módulos.
6. La skill `clean-architecture` verifica el vocabulario completo, no un subconjunto.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl test-support test
./mvnw -pl shared test
./mvnw -pl customer test
./mvnw -pl provider test
./mvnw -pl catalog test
./mvnw -pl sales test
./mvnw -pl purchase test
```

## Progress

- [x] T-01 Test del escáner: import de Jackson en dominio → reportado
- [x] T-02 Test del escáner: import de `jakarta.validation` en dominio → reportado
- [x] T-03 Test del escáner: static import → reportado
- [x] T-04 Test del escáner: uso completamente cualificado sin import → reportado
- [x] T-05 Test del escáner: fichero de dominio limpio → nada reportado
- [x] T-06 Test del escáner: DTO de aplicación con `jakarta.validation` → NO reportado
- [x] T-07 Test del escáner: cero ficheros de dominio ⇒ fallo ruidoso
- [x] T-08 `LayerDependencyScanner`: capacidad de referencias a framework (aditiva)
- [x] T-09 Guard test de dominio en `shared/`
- [x] T-10 Guard test de dominio en `customer/`
- [x] T-11 Guard test de dominio en `provider/`
- [x] T-12 Guard test de dominio en `catalog/`
- [x] T-13 Guard test de dominio en `sales/` (dominio anidado `note/` e `invoice/`)
- [x] T-14 `purchase/` delega en el escáner compartido (regex y helpers borrados)
- [x] T-15 Skill `clean-architecture`: la verificación cubre el vocabulario completo
- [x] T-16 ADR-002 §5: la regla de pureza y su guarda
- [x] T-17 `AGENTS.md` §10: regla dura
- [x] T-18 Suites en verde + evidencia RED/GREEN de que la guarda muerde
- [x] T-19 Feature document en `status: closed` + índice `odd/README.md` actualizado

## Evidencia

**Criterio 1 — el escáner compartido expone la detección (vocabulario por capa):**

```
LayerDependencyScanner.domainFrameworkReferences(Path)      → 7 familias
LayerDependencyScanner.applicationFrameworkReferences(Path) → 2 familias
LayerDependencyScanner.layerFrameworkReferences(Path, segment, vocabulary)
```

**Criterio 2 — los seis módulos de negocio tienen guard test de dominio:**

```
shared/src/test/java/com/digalco/erp/shared/architecture/DomainFrameworkPurityTest.java
customer/src/test/java/com/digalco/erp/customer/architecture/DomainFrameworkPurityTest.java
provider/src/test/java/com/digalco/erp/provider/architecture/DomainFrameworkPurityTest.java
catalog/src/test/java/com/digalco/erp/catalog/architecture/DomainFrameworkPurityTest.java
sales/src/test/java/com/digalco/erp/sales/architecture/DomainFrameworkPurityTest.java
purchase/.../ApplicationLayerDependencyTest.java  (delegado, sin regex propia)
```

**Criterio 3 — `purchase/` ya no tiene regex de framework propio:**

```
$ grep -rn "FRAMEWORK_IMPORT\|org\\.springframework\|jakarta\\.persistence" purchase/src/test/java/com/digalco/erp/purchase/architecture
(sin resultados)
```

**Criterio 5 — suites en verde:**

```
$ ./mvnw -pl test-support test   → Tests run: 67,  Failures: 0, Errors: 0
$ ./mvnw -pl shared test         → Tests run: 1083, Failures: 0, Errors: 0
$ ./mvnw -pl customer test       → Tests run: 507,  Failures: 0, Errors: 0
$ ./mvnw -pl provider test       → Tests run: 479,  Failures: 0, Errors: 0
$ ./mvnw -pl catalog test        → Tests run: 155,  Failures: 0, Errors: 0
$ ./mvnw -pl sales test          → Tests run: 804,  Failures: 0, Errors: 0
$ ./mvnw -pl purchase test       → Tests run: 190,  Failures: 0, Errors: 0
```

**Evidencia RED/GREEN de que la guarda muerde** (temporal, revertido):

```
# RED — import/uso de framework temporal en un fichero de dominio
$ ./mvnw -pl shared test -Dtest=DomainFrameworkPurityTest
[ERROR] DomainFrameworkPurityTest.domain_layer_does_not_reference_framework_packages
Expecting empty but was: ["com/digalco/erp/shared/domain/valueobjects/money/Amount.java:27:
  return org.springframework.util.StringUtils.trimWhitespace(value.toPlainString());"]
[INFO] BUILD FAILURE

# GREEN — revertido el cambio temporal
$ ./mvnw -pl shared test -Dtest=DomainFrameworkPurityTest
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

**Criterio 4 — comentario y literal no son violaciones; uso cualificado sí** (cubierto por
`FrameworkReferenceScannerTest`, 10 tests).

## Next step

Los seis módulos de negocio quedan vigilados. `app/` sigue sin capa de dominio — si algún
día `app/`strae lógica de negocio, la guarda de `app/` deberá aparecer junto a la regla
que la exige, no antes.

Sin commit: el trabajo queda en el working tree a la espera de la revisión y de la
autorización explícita del usuario para `git commit` (AGENTS.md §9).
