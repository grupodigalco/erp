# ADR-018: Selector único de adaptador del ERP Externo

## Metadata

| Campo | Valor |
|---|---|
| **Estado** | Aceptado |
| **Fecha** | 2026-10-21 |
| **Alcance** | RF-1 a RF-8 (todos los módulos) |
| **Decisiones relacionadas** | [ADR-004](./ADR-004-coexistencia-multiples-adaptadores-erp-externo.md) (coexistencia de ERPs Externos — §1 fija que sólo un ERP está activo por despliegue, lo que este ADR convierte en un interruptor único); [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) (convención de lookup cross-ERP y subárbol de `shared/` — aporta las capacidades cross-module que el selector global también activa); [ADR-008](./ADR-008-erp-gateway-naming-convention.md) (naming `Erp*Gateway` / `<Vendor>*Gateway` — su §2.3 fijó la forma `erp.<module>.adapter` que este ADR sustituye); [ADR-017](./ADR-017-lookup-codigos-postales-agnostico-del-erp.md) (lookup de códigos postales agnóstico del ERP — su §4.3 «Deuda observada» nombraba esta unificación como un ADR pendiente, que este documento cierra). |

---

## 1. Contexto

### 1.1 Cuatro selectores dispersos

Hasta la fecha de este ADR, la elección del ERP Externo se repartía en **cuatro propiedades de configuración independientes**:

| Propiedad | Módulo | Activa |
|---|---|---|
| `erp.customer.adapter` | `customer/` | `WingestCustomerGateway`, `WingestCifValidator`, `WingestPaymentDaysValidator` |
| `erp.provider.adapter` | `provider/` | `WingestProviderGateway`, `WingestProviderCifValidator`, `WingestProviderPaymentDaysValidator` |
| `erp.shared.postalCodes.adapter` | `shared/` | `WingestPostalCodeGateway`, `WingestPostalCodeLookupConfiguration` |
| `erp.shared.paymentMethods.adapter` | `shared/` | `WingestPaymentMethodGateway` |

Cada módulo de negocio tenía **su propio interruptor**, y `shared/` —que no es un módulo de negocio sino un contenedor de capacidades— tenía **dos**.

### 1.2 Los cuatro coincidían por casualidad

Las cuatro propiedades valían `wingest`. Ese acuerdo no lo garantizaba nada: era el resultado de cuatro decisiones de cableado independientes que nadie había sincronizado. Bastaba con que un despliegue, un perfil o un fichero YAML olvidara o cambiara una sola de las cuatro claves para que el resultado fuera:

- **ERP mixto**: Wingest en `customer/` y SQLpyme en `provider/` en el mismo proceso. Es exactamente la clase de bug que ADR-004 §1 prohíbe («Sólo un ERP está activo por despliegue»), y es la más cara posible: dos juegos de datos distintos alimentando el mismo bridge, con fallos sólo visibles en el ERP receptor.
- **Arranque roto**: si la clave no está o vale un vendor desconocido, no hay bean que inyectar y el contexto de Spring falla al startup (`No qualifying bean of type ...`).

Una clave que se olvida no es un incidente de configuración: es un incidente de despliegue.

### 1.3 La forma estaba fijada para un modelo que ya no aplica

ADR-008 §2.3 acortó el selector de `erp.<module>.external.adapter` a `erp.<module>.adapter`. Esa forma fue correcta para el modelo que ADR-004 §2.3 describe: **un ERP activo por despliegue, pero la configuración replicada por módulo**. El nombre de la propiedad heredaba la granularidad del módulo.

ADR-017 §4.3 «Deuda observada» ya lo señaló explícitamente:

> «Cuatro selectores de ERP (`erp.customer.adapter`, `erp.provider.adapter`, `erp.shared.postalCodes.adapter`, `erp.shared.paymentMethods.adapter`). Un ERP activo por despliegue (ADR-004) sugiere **un** interruptor. Unificarlos es un ADR propio: ADR-008 §2.2 fija la forma `erp.<module>.adapter`, y `shared/` no es un módulo de negocio sino un contenedor de capacidades.»

Ese ADR pendiente es el que este documento escribe.

### 1.4 `shared/` no es un módulo de negocio

`erp.shared.postalCodes.adapter` y `erp.shared.paymentMethods.adapter` coloreaban `shared/` como si fuera un módulo más del layout (`customer/`, `provider/`, `catalog/`, `sales/`, `purchasing/`). No lo es: `shared/` es un **contenedor de capacidades** cross-module (lookup de códigos postales, formas de pago, projections de datos de referencia). Sus capacidades las consumen los módulos de negocio; no las consume a nadie.

Un selector por capacidad no tiene un módulo al que colgar la propiedad, y por eso terminó colgado del namespace `erp.shared.*`: una forma de configuración que no corresponde a ningún módulo del dominio.

---

## 2. Decisión

### 2.1 Un selector global

**Una única propiedad** `erp.adapter` selecciona el ERP Externo activo **para todos los módulos y todas las capacidades**:

```yaml
# app/src/main/resources/application.yml
erp:
  adapter: wingest   # o "sqlpyme"
```

Todos los `@ConditionalOnProperty` que activan un adaptador Wingest leen:

```java
@Component
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
class WingestCustomerGateway implements ErpCustomerGateway { … }
```

El valor de la propiedad es la **clave del vendor** (`wingest`, y en el futuro `sqlpyme`), no el nombre de una clase, un perfil de Spring o un módulo.

### 2.2 `shared/` no recibe selector propio

`shared/` **no** tiene propiedad de selección. Sus adaptadores se activan con la misma clave global que los de `customer/` y `provider/`. Esto es coherente con su papel: `shared/` es un contenedor de capacidades, y la pregunta «¿qué ERP activo hay?» tiene una sola respuesta en todo el proceso.

### 2.3 La clave es ortogonal a la capacidad

La propiedad selecciona un **vendor**, no una capacidad. Ninguna clave lleva el nombre de la capacidad (`postalCodes`, `paymentMethods`) ni el del módulo (`customer`, `provider`). Eso mantiene la separación:

- el **vendor** decide *a qué* ERP se habla (`erp.adapter`);
- la **capacidad** decide *de qué* se habla (`ErpPostalCodeGateway`, `ErpPaymentMethodGateway`, `ErpCustomerGateway`) y sigue siendo responsabilidad de los puertos y adaptadores (ADR-008).

### 2.4 Migración

La migración fue un **cambio único, global y sin divergencia por entorno**:

1. Se añadió `erp.adapter` al `application.yml` de `app/` y a los `application-test.yml` de `customer/`, `provider/` y `shared/`.
2. Los **nueve** `@ConditionalOnProperty` de `*/src/main/` pasaron de `erp.<module>.adapter` a `erp.adapter`.
3. Se eliminaron las cuatro claves antiguas de la configuración.

No hay divergencia por entorno: `erp.adapter` es **un interruptor de todo el despliegue**. No existe ningún perfil, fichero o módulo donde el ERP activo difiera del resto.

---

## 3. Consecuencias

### 3.1 Positivas

1. **El estado ERP mixto es imposible por construcción.** Con una sola clave, «Wingest en `customer/` y SQLpyme en `provider/`» deja de ser representable: o la clave es `wingest` y vale para todos, o no lo es y no vale para ninguno.
2. **Una sola clave que cambiar.** Cambiar de ERP es editar un valor en un fichero, no cuatro claves en cuatro ficheros que pueden vivir en perfiles distintos.
3. **`shared/` deja de disfrazarse de módulo.** `erp.shared.*` desaparece del espacio de configuración: la taxonomía de las propiedades refleja el modelo real (un vendor, N módulos, M capacidades).
4. **La clave de vendor queda ortogonal a la capacidad.** `erp.adapter` no dice *qué* se integra; eso lo dicen los puertos. Añadir una capacidad nueva (p. ej. lookup de IVA) no requiere tocar la configuración.

### 3.2 Negativas (aceptadas)

1. **Se pierde la granularidad por módulo.** Si un despliegue futuro necesitase genuinamente ERPs distintos por módulo (p. ej. `customer/` migrado a SQLpyme y `provider/` todavía en Wingest durante una transición), este ADR **debe revisarse**. No es un coste teórico: es la razón por la que la decisión se revisa, y la razón por la que el fail-fast de §3.3 es deseable —prefiere un arranque roto a un despliegue mixto silencioso.
2. **Todos los adaptadores deben coincidir en la clave.** Un adaptador de un vendor nuevo debe existir para **todas** las capacidades que ese vendor soporte, o el contexto no arranca. Es un coste real: un adaptador SQLpyme que sólo cubra `customer/` no es desplegable por sí solo. Es un fail-fast **intencionado**: preferimos que el contexto falle al arrancar a que falte silenciosamente un bean.
3. **Coste de migración único.** El cambio tocó nueve clases Java y cuatro ficheros YAML. Fue mecânico, pero no trivial: exige que el barrido de referencias (`grep`) acompañe siempre al cambio de clave.

### 3.3 Modo de fallo: vendor desconocido

Si `erp.adapter` vale un vendor que no existe (`sqlpyme` antes de que exista el adaptador), **no se cablea ningún adaptador**: no hay bean `ErpCustomerGateway`, ni `ErpProviderGateway`, ni `ErpPostalCodeGateway`, ni `ErpPaymentMethodGateway`, y el contexto de Spring **falla al startup** con un error de bean ausente.

Ese es el comportamiento deseado: es observable, ocurre en el arranque y no en producción, y es la alternativa explícita al estado mixto. Es el mismo modo de fallo que ADR-004 §2.3 ya documentaba para la forma por módulo; lo que cambia es que ahora afecta a **todas** las capacidades a la vez.

---

## 4. Alternativas consideradas

### 4.1 Mantener los cuatro selectores

**Rechazada**: es el estado actual. Coincidían sólo por casualidad (§1.2) y permitían el despliegue mixto que ADR-004 §1 prohíbe.

### 4.2 Mantener selectores por módulo con un valor por defecto compartido (anclas YAML / `spring.config.import`)

**Rechazada**: elimina la *duplicación* del valor, no la *divergencia* posible. Con cuatro claves, un override explícito de `erp.customer.adapter` en un perfil sigue produciendo un ERP mixto. Además, el mecanismo dependería del soporte de anclas YAML del fichero de Spring Boot y no está disponible de forma uniforme en `application.yml` y en ficheros de test por módulo: una sutileza de configuración para conservar un modelo que no aplica.

### 4.3 Un selector único con otra clave (p. ej. `erp.vendor`)

**Rechazada**: `erp.adapter` describe mejor lo que hace la clave —selecciona el adaptador del ERP— y `vendor` introduciría un segundo vocabulario (`adapter` frente a `vendor`) para el mismo concepto. ADR-008 §2.3 ya había abrevado la clave una vez (`external` de más); renombrarla otra vez en el mismo momento en que se unifica habría sido ruido de churn sin ganancia.

### 4.4 Selección por perfil de Spring (`spring.profiles.active=wingest`)

**Rechazada**: mezcla dos responsabilidades. El perfil selecciona un **entorno** (dev, test, prod), no un **vendor**; dos entornos distintos pueden hablar con ERPs distintos. Con perfiles, el vendor quedaría atado al entorno y cambiar de ERP exigiría redefinir la matriz de perfiles. Con una clave propia, el vendor es un parámetro explícito, ortogonal al entorno y sobrescribible por entorno con el mecanismo estándar de Spring (`application-<perfil>.yml`).

### 4.5 Un selector por capacidad con namespace de vendor (p. ej. `erp.wingest.customer`)

**Rechazada**: invierte el modelo. La clave debe valer `wingest` para *activar* los adaptadores de Wingest; si la clave fuese `erp.wingest.customer`, el valor `sqlpyme` no desactivaría nada, y activar un vendor exigiría activar N claves, con el mismo problema de forgetting que hoy.

---

## 5. Referencias

Ficheros con el selector (búsqueda directa del radio de impacto):

**Adaptadores (9 clases Java, todas con `@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")`)**:

- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/adapter/WingestCustomerGateway.java`
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/adapter/WingestCifValidator.java`
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/adapter/WingestPaymentDaysValidator.java`
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/gateway/WingestProviderGateway.java`
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/adapter/WingestProviderCifValidator.java`
- `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/adapter/WingestProviderPaymentDaysValidator.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/postalcodes/repository/WingestPostalCodeGateway.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/postalcodes/config/WingestPostalCodeLookupConfiguration.java`
- `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/paymentmethods/repository/WingestPaymentMethodGateway.java`

**Configuración (4 ficheros YAML que declaran `erp.adapter`)**:

- `app/src/main/resources/application.yml`
- `customer/src/test/resources/application-test.yml`
- `provider/src/test/resources/application-test.yml`
- `shared/src/test/resources/application-test.yml`

---

## 6. Cross-references

- **ADR-004** — coexistencia de ERPs Externos. Su §1 («Sólo un ERP está activo por despliegue») es la premisa que este ADR convierte en configuración; su §2.3 se actualiza para apuntar a la clave global.
- **ADR-005** — convención de lookup cross-ERP. Sus adaptadores en `shared/` dejan de tener selector propio y pasan al global.
- **ADR-008** — naming `Erp<Capability>Gateway` / `<Vendor><Capability>Gateway`. Sigue vigente en su parte de naming; su §2.3 (forma de la propiedad) queda **sustituido** por este ADR.
- **ADR-017** — lookup de códigos postales agnóstico del ERP. Su §4.3 nombra esta unificación como pendiente; queda **resuelto** por este ADR.
- **`skills/erp-gateway-naming/SKILL.md`** — codifica la convención; su §4, su rúbrica de scoring y sus comandos de verificación se alinean con la clave global.
- **`AGENTS.md` §7 / §8.1** — el índice de ADRs y el trigger del skill pasan a referenciar `erp.adapter` y ADR-018.

---

*Fin de ADR-018. Estado: Aceptado.*
