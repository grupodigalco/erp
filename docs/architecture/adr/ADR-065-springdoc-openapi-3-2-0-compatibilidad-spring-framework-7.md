# ADR-065: Springdoc OpenAPI 3.2.0 — compatibilidad con Spring Framework 7 (Boot 4.1)

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-15 |
| **Alcance** | `springdoc-openapi-starter-webmvc-ui` en el `dependencyManagement` del pom raíz: `2.6.0` → `3.2.0`. Actualiza la versión declarada en `AGENTS.md` §1 y en la skill `swagger-contracts`. |
| **Modifica** | No modifica ADR-001 a ADR-064. **Enmienda ADR-002** (stack tecnológico: la versión de SpringDoc OpenAPI) por su §"Stack". |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) (stack y OpenAPI §2.7 / §9); [ADR-052](./ADR-052-controller-publication-by-erp-adapter.md); [ADR-064](./ADR-064-controladores-agnosticos-al-adaptador-erp.md) |
| **Tracking** | [`odd/tasks/controller-vendor-neutrality.md`](../../../odd/tasks/controller-vendor-neutrality.md) |

---

## 1. Contexto

El repositorio fija **Spring Boot 4.1.0** (Spring Framework **7.0.8**) y, en el mismo
`dependencyManagement`, **SpringDoc OpenAPI 2.6.0**. Las dos versiones no son
compatibles entre sí.

La línea 2.x de SpringDoc está construida sobre **Spring Boot 3.5.x** (Spring Framework 6.x).
Al generar el documento OpenAPI de un endpoint, `GenericResponseService` construye un
`org.springframework.web.method.ControllerAdviceBean` con el constructor de un solo
argumento:

```java
new ControllerAdviceBean(Object)   // springdoc 2.6.0
```

Ese constructor **no existe en Spring Framework 7.0.8** (el que usa Boot 4.1.0), donde
`ControllerAdviceBean` sólo expone `(String, BeanFactory, ControllerAdvice)`. El resultado
es un `NoSuchMethodError` en cada generación del documento:

```
java.lang.NoSuchMethodError: 'void org.springframework.web.method.ControllerAdviceBean.<init>(java.lang.Object)'
  at org.springdoc.core.service.GenericResponseService.getGenericMapResponse(GenericResponseService.java:708)
  at org.springdoc.core.service.GenericResponseService.build(GenericResponseService.java:247)
  at org.springdoc.api.AbstractOpenApiResource.calculatePath(...)
```

### 1.1 Consecuencia: el contrato OpenAPI del bridge estaba roto

El fallo ocurre en cuanto hay **una sola operación** que describir. El bridge publica
nueve controllers (ADR-052/ADR-064), luego **`/api/v1/v3/api-docs` —el documento que Datom
consume para generar su cliente— devolvía 500**, y `/api/v1/v3/api-docs.yaml` con él.

El defecto estaba **enmascarado**: los tests que lo cubrían (`SwaggerSecurityTest` de
`customer/` y de `provider/`) arrancaban su contexto de slice **sin** la propiedad
`erp.adapter`, de modo que —con la condición de vendor de ADR-052— el controller **no se
registraba**, springdoc no tenía ninguna operación que describir y la generación devolvía
un documento vacío en lugar de fallar. El test pasaba, y el endpoint roto en producción no
lo detectaba nadie.

### 1.2 Cómo salió a la luz

[ADR-064](./ADR-064-controladores-agnosticos-al-adaptador-erp.md) elimina la condición de
vendor de los controllers: ahora el controller se registra **siempre**. Al registrarlo, los
contextos de slice de `customer/` y `provider/` pasan a tener operaciones que describir y el
`NoSuchMethodError` salta. El cambio **no caused el defecto: lo destapó** — y al tapar el
defecto, lo convirtió de "endpoint de producción caído en silencio" en "fallo de build
visible".

## 2. Decisión

**SpringDoc OpenAPI pasa de `2.6.0` a `3.2.0`** en el `dependencyManagement` del pom raíz.

```xml
<springdoc.version>3.2.0</springdoc.version>
```

La línea 3.x de SpringDoc es la **línea Spring Boot 4.x**: `3.1.0` se construyó sobre Spring
Boot 4.1.0 y `3.2.0` sobre Spring Boot 4.1.2. Se elige `3.2.0` por ser la última release
de la línea 4.1.x e incorporar las correcciones de seguridad de `swagger-ui` (CVE-2026-75838)
y la actualización de `swagger-core` a 2.2.55.

El `dependencyManagement` del pom raíz sigue siendo el **único** lugar donde se declara una
versión (AGENTS.md §1), y la propiedad `springdoc.version` mantiene el patrón ya
establecido para `mssql-jdbc.version`, `resilience4j.version` y `testcontainers.version`.

### 2.1 Lo que no cambia

- Las **anotaciones** (`@Tag`, `@Operation`, `@ApiResponse`, `@Schema`) viven en
  `swagger-core`, que la línea 3.x también usa (2.2.55). **Ninguna anotación del código
  cambia**, y por tanto el contrato HTTP con Datom no cambia en su forma.
- La **configuración** (`springdoc.swagger-ui.path`, `springdoc.swagger-ui.try-it-out-enabled`,
  `springdoc.api-docs.path`) conserva los mismos nombres de propiedad.
- Los **cuatro endpoints** publicados siguen siendo los mismos (AGENTS.md §4).

## 3. Consecuencias

### Positivas

1. **El contrato OpenAPI del bridge vuelve a funcionar**: `/api/v1/v3/api-docs` y
   `/api/v1/v3/api-docs.yaml` responden 200 con el documento completo.
2. **La línea 2.x de SpringDoc queda descartada** de forma explícita: es la línea de
   Spring Boot 3.5 y no puede volver a subirse con Boot 4.1.
3. Los tests de `SwaggerSecurityTest` de `customer/` y `provider/` pasan a **describir de
   verdad** un documento con operaciones, en lugar de un documento vacío.

### Negativas

1. **Una major de SpringDoc puede cambiar detalles del documento OpenAPI** (nombres de
   esquema, `required`, defaults). El JSON que Datom consume cambia en su forma —que era
   justamente la forma que hoy **no se podía leer**, porque el endpoint devolvía 500—.
   La verificación de Datom contra el documento regenerado es una tarea de integración, no
   de este repositorio.
2. La línea 3.x arrastra `swagger-ui` 5.34.0 y `swagger-core` 2.2.55: son dependencias
   transitivas que suben con la major.

## 4. Alternativas descartadas

1. **Dejar SpringDoc en 2.6.0 y enmascarar el defecto** (por ejemplo, configurando
   `springdoc.api-docs.enabled=false` o excluyendo los controllers del contexto de test).
   Rechazada: apagaría el contrato con Datom y escondería el fallo.
2. **Bajar Spring Boot a la línea 3.5.** Rechazada: es un retroceso de plataforma que
   invalidaría todo el stack del repositorio (Spring Framework 7, `mssql-jdbc` 13.4.0,
   etc.) por una dependencia.
3. **Subir sólo a 2.10.0 (última 2.x).** Rechazada: la línea 2.x está construida sobre
   Spring Boot 3.5.x y mantiene la llamada al constructor eliminado.
4. **Parar el documento OpenAPI en los DTO, evitando `ResponseEntity<?>`.** Rechazada: el
   `NoSuchMethodError` ocurre dentro de SpringDoc al calcular la respuesta genérica, no en
   el código del bridge; tocar el contrato HTTP para esquivar un bug de la librería sería
   un acoplamiento peor.

## 5. Verificación

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw test
```

Criterios de aceptación comprobados:

- `SwaggerSecurityTest.basicAuthWithValidTokenReachesApiDocs` y
  `...ReachesApiDocsYaml` de `customer/` y de `provider/` → en verde (devuelven 200 con el
  documento generado, no una excepción).
- `grep -n "springdoc.version" pom.xml` → `3.2.0`.
- El resto de la suite (`./mvnw test`) en verde.

## 6. Seguimiento

1. **Regenerar el cliente de Datom** contra el documento OpenAPI servido por la versión
   3.2.0 y confirmar que el generador no necesita cambios (tarea de integración, fuera de
   este repositorio).
2. Vigilar la línea 4.2.x de Spring Boot: la major de SpringDoc se mueve con ella.
