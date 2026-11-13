# ADR-028: Unificación del mapeo de formas de pago (`FORPAG`) — traductor de condiciones de pago en `shared/` y nombre de dominio desde la descripción del catálogo

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-01 |
| **Alcance** | `shared/` — utilidades de mapeo de condiciones de pago (`infrastructure/erp/wingest/paymentmethods/`): `PaymentConditionsColumnTranslator`, `ErpPaymentMethodGateway.findByCode`, `LocatePaymentMethodUseCase.locateByCode`. Consumidores: `customer/`, `provider/` y `sales/`. Además, `sales/` incorpora su validador de días de pago (§2.5), que cierra la deuda abierta por este ADR. |
| **Modifica** | No modifica ADR-001 a ADR-027, ni el contrato REST con Datom, ni el esquema de Wingest. **Extiende** ADR-021 (utilidades Wingest transversales en `shared/infrastructure/`) y ADR-022 (la forma de pago viaja como `PaymentMethodProjection`), y aplica ADR-023 (la proyección es el contrato de salida de la capacidad). |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) (adaptadores cross-ERP en `shared/`); [ADR-007](./ADR-007-two-path-vo-construction.md) (la ausencia es `null`, nunca un value object vacío); [ADR-021](./ADR-021-shared-wingest-mapping-utilities.md); [ADR-022](./ADR-022-payment-method-reference-projection-to-persistence.md); [ADR-023](./ADR-023-reference-data-projections-in-application-layer.md); [ADR-024](./ADR-024-english-only-codebase-language-convention.md). |
| **Tracking** | [`odd/tasks/payment-method-mapping-unification.md`](../../../odd/tasks/payment-method-mapping-unification.md) |

---

## 1. Contexto

### 1.1 Las columnas de la forma de pago en Wingest

Wingest reparte la forma de pago en **dos sitios distintos**, y confundirlos es
la raíz de los problemas que este ADR resuelve:

| Grupo | Columnas | Dónde vive |
|---|---|---|
| **Catálogo** (tabla `FORPAG`) | `FORPAG` (PK, `char(2)`), `DES` (descripción), `RECIMP` | Tabla de referencia, ya mapeada en `shared/infrastructure/erp/wingest/paymentmethods/` |
| **Condiciones de pago** (cabecera del documento/cliente) | `FORPAG` (FK al catálogo), `NUMPAG`, `PRIPAG`, `ENTPAG`, `DIAPAG1`, `DIAPAG2` | `albfacca` (albarán de venta), `albfacli` (línea), clientes y proveedores |

El catálogo **no** tiene columnas de condiciones: sólo describe *qué* es cada
forma de pago (`FORPAG` → `DES`). Las condiciones (`NUMPAG`, `PRIPAG`,
`ENTPAG`, `DIAPAG1`, `DIAPAG2`) viven en la cabecera, y dependen del tipo de
documento.

El dominio tiene un único modelo para ambas cosas:
`PaymentMethod(paymentMethod, paymentDays, intervalDays, numberOfPayments)`,
donde `paymentMethod` es el **nombre** (`PaymentMethodName`), no el código.

### 1.2 Tres copias de la misma traducción

Cada módulo que escribe una cabecera con forma de pago traía su propia
implementación de la traducción dominio ↔ columnas:

| Copia | Ubicación | Estado antes de este ADR |
|---|---|---|
| `PaymentMethodMapper` + `PaymentDaysColumnTranslator` | `customer/.../mapper/payment/` | Correcta, pero duplicada |
| `ProviderPaymentMethodMapper` + `ProviderPaymentDaysColumnTranslator` | `provider/.../mapper/payment/` | Correcta, pero duplicada (cuerpo idéntico) |
| `SalesNoteCommercialConditionsMapper` (lógica inline) | `sales/.../mapper/commercial/` | Duplicada **y** con un defecto (§1.3) |

El cálculo de `ENTPAG` (`numpag > 1 ? pripag : 0`) estaba **triplicado** y el
round trip de `DIAPAG1`/`DIAPAG2` **cuadruplicado** (dos traductores locales,
la lógica inline de `sales` y el VO `PaymentDays`). Tres copias de la misma
regla de negocio es una invitación a que diverjan, y ya lo habían hecho.

### 1.3 El defecto de `sales`: el código técnico usado como nombre de negocio

`SalesNoteCommercialConditionsMapper.toDomain` construía el value object de
dominio así:

```java
new PaymentMethod(
        PaymentMethodName.create(MappingUtils.nullIfBlank(conditions.getForpag())), // ← el CÓDIGO
        ...
```

El nombre de dominio de la forma de pago era literalmente el código técnico
(`"00"`), donde `customer` y `provider` rehidratan el nombre de negocio
(`"Recibo 30 días"`). El resultado: `sales` devolvía a Datom un identificador
interno de Wingest donde el resto del bridge devuelve el texto del catálogo.

El motivo del defecto es que `albfacca` **no tiene columna `DES`**: la
descripción sólo existe en la tabla de catálogo `FORPAG`. Para obtenerla hay
que resolverla, y `sales` no lo hacía.

### 1.4 El catálogo no se podía consultar por código

`ErpPaymentMethodGateway` sólo exponía `findByName(String)`. Eso cubre el
camino de escritura (Datom manda el nombre, el bridge busca el código), pero
**no** el camino de lectura: una vez escrito, el documento sólo guarda el
código, y sin una búsqueda por código no hay forma de recuperar la
descripción para rehidratar el dominio. `customer` y `provider` lo sorteaban
porque el gateway les pasaba la `PaymentMethodProjection` que ya habían
resuelto en la escritura; en una lectura pura (`findByCode`) el nombre quedaba
como ausencia.

---

## 2. Decisión

### 2.1 Un único traductor de condiciones de pago, a nivel de valor

`shared/infrastructure/erp/wingest/paymentmethods/mapper/PaymentConditionsColumnTranslator`
es **la** implementación de la traducción de las columnas de condiciones:

- `numberOfPaymentsColumn(PaymentMethod)` → `NUMPAG`
- `intervalColumn(PaymentMethod)` → `PRIPAG`
- `entryIntervalColumn(numpag, pripag)` → `ENTPAG`
- `firstPaymentDayColumn(PaymentMethod)` / `secondPaymentDayColumn(PaymentMethod)` → `DIAPAG1` / `DIAPAG2`
- `paymentDays(diapag1, diapag2)` → `PaymentDays` (lectura)

Dos properties definitorias:

1. **Es agnóstico a las entidades.** Opera sobre valores (`PaymentMethod`,
   `int`, `Integer`), nunca sobre `CustomerEntityPaymentMethod`,
   `ProviderEntityPaymentMethod` ni `SalesNoteEntityCommercialConditions`. Cada
   módulo sigue escribiendo sus propias columnas; lo único compartido es el
   cálculo del valor. Esto evita que `shared/` dependa de entidades de
   negocio, que es exactamente lo que ADR-021 prohíbe.
2. **Es simétrico.** La misma regla sirve para escribir y para leer, de modo que
   el round trip no puede derivar.

El guard de "como máximo 2 días de pago" (Wingest sólo tiene `DIAPAG1` y
`DIAPAG2`) vive en el traductor y lanza `IllegalStateException` con el mensaje
`paymentDays.size() > 2 — …`. Es el *backstop*; la validación de negocio que
produce un error 422 vive en el adaptador (como ya hacen
`WingestPaymentDaysValidator` en `customer` y
`WingestProviderPaymentDaysValidator` en `provider`).

### 2.2 El catálogo se busca por código

`ErpPaymentMethodGateway` gana `Optional<PaymentMethodProjection> findByCode(String code)`,
implementado sobre la clave primaria de `PaymentMethodsEntity` (`FORPAG` es el
`@Id`), y `LocatePaymentMethodUseCase` gana `locateByCode(String)` con la
misma forma de resultado que `locate(String)`: `Validation` para entrada vacía,
`NotFound` para el fallo y `Ok` con la proyección para el acierto.

Con esto, **el camino de lectura puede recuperar la descripción**: se lee el
código de la cabecera, se busca la fila del catálogo y se rehidrata el nombre
del dominio con `DES`.

### 2.3 El nombre de dominio viene de la descripción; sin descripción, ausencia

Regla única para los tres módulos, en ambos sentidos:

- **Escritura**: el código se escribe verbatim desde la
  `PaymentMethodProjection.paymentMethodCode()` resuelta por nombre
  (`LocatePaymentMethodUseCase.locate`).
- **Lectura**: el `PaymentMethodName` se construye con
  `projection.description()`, **nunca** con el código. Si no hay proyección, o
  la descripción está en blanco, el nombre es **ausencia** (`null`), no un
  value object vacío ni un código disfrazado (ADR-007).

`customer` y `provider` ya cumplían esta regla; `sales` se corrige.

### 2.4 Se eliminan las copias locales

`PaymentDaysColumnTranslator` (`customer`) y `ProviderPaymentDaysColumnTranslator`
(`provider`) se borran: su comportamiento vive ahora en el traductor compartido
y su cobertura de tests pasa al test del traductor en `shared/`. Los mappers de
cada módulo conservan la escritura de sus propias columnas embebibles.


### 2.5 El validador de días de pago de `sales` (cierra la deuda de §3.2)

`customer` y `provider` validan los días de pago **antes de escribir**, en el
caso de uso, a través de un puerto de aplicación
(`PaymentDaysValidatorPort`) que devuelve `Optional<ValidationError>`: el caso
de uso lo traduce a `Result.Error` y el controlador lo traduce a 422.

`sales` **no puede copiar esa forma**, y el motivo es una regla del propio
módulo: `sales/src/test/java/com/digalco/erp/sales/architecture/ApplicationLayerDependencyTest.java`
(`portViolations`) exige que **toda** interfaz de
`sales/**/application/ports/` se llame `Erp<Capability>Gateway`. Un puerto
`PaymentDaysValidatorPort` en `sales` rompería el build. Además, `sales`
todavía no tiene gateway Wingest, así que no existe el sitio natural donde un
puerto de validación tendría sentido.

Decisión: el validador de `sales` es una **utilidad estática** en
`sales/note/infrastructure/erp/wingest/adapter/WingestSalesNotePaymentDaysValidator`,
y se invoca **en la costura del mapper** que escribe las columnas
(`SalesNoteCommercialConditionsMapper.toEntity`), antes de volcar
`DIAPAG1`/`DIAPAG2`. El efecto observable es el que importa: un albarán con más
de 2 días de pago falla con `SalesNotePaymentDaysExceededException` (un
`DomainException`) y el controlador lo traduce a **422** con
`{"error":"validation"}`, en lugar de alcanzar el backstop
`IllegalStateException` del traductor compartido (error de servidor). No hace
falta tocar el controlador: el `catch (DomainException)` ya existente cubre el
caso.

El backstop del traductor compartido **se conserva**: sigue siendo la última
línea si algún camino futuro escribiera esas columnas sin pasar por el
validador.

| Módulo | Validador | Puerto | Quién lo invoca | Resultado |
|---|---|---|---|---|
| `customer` | `WingestPaymentDaysValidator` (bean) | `PaymentDaysValidatorPort` | caso de uso | `Result.Error` → 422 |
| `provider` | `WingestProviderPaymentDaysValidator` (bean) | `PaymentDaysValidatorPort` | caso de uso | `Result.Error` → 422 |
| `sales` | `WingestSalesNotePaymentDaysValidator` (utilidad estática) | — (regla `Erp*Gateway`) | costura del mapper | `DomainException` → 422 |

---

## 3. Consecuencias

### 3.1 Positivas

- Una sola regla para `ENTPAG`, `NUMPAG`, `PRIPAG` y `DIAPAG1/2`: si cambia,
  cambia en los tres módulos.
- `sales` deja de filtrar un código técnico como si fuera un nombre de
  negocio.
- El camino de lectura de cualquier consumidor puede recuperar la descripción
  (`findByCode`), sin una segunda consulta de ERP en el flujo de escritura
  (ADR-022 se mantiene intacto).
- La cobertura de los traductores locales duplicados no se pierde: se
  traslada al test del traductor compartido.

### 3.2 Coste

- `ErpPaymentMethodGateway` es un puerto con un método más: cualquier
  implementación nueva debe implementarlo (hoy hay una sola,
  `WingestPaymentMethodGateway`).
- ~~`sales` hereda el backstop de 2 días de pago sin el validador de negocio que
  tienen `customer` y `provider`.~~ **Cerrado**: `sales` tiene ya su validador
  de pre-vuelo (§2.5).

### 3.3 Alternativas descartadas

| Alternativa | Por qué se descartó |
|---|---|
| Un mapper de entidad en `shared/` que escriba las columnas | `shared/` no puede depender de las entidades embebibles de `customer`, `provider` o `sales` (ADR-021, ADR-005): `shared` es el módulo base, no puede conocer a sus consumidores. |
| Que el mapper resuelva el código consultando la base de datos | El mapper es una función de traducción pura; meter I/O en él rompe la separación y hace imposible testearlo sin mocks de repositorio. La resolución es una responsabilidad del caso de uso (ADR-013, ADR-014). |
| Usar el código como nombre de dominio cuando no hay catálogo | Es el defecto que este ADR corrige: el código es identidad técnica, el nombre es texto de negocio. Mezclarlos produce respuestas de API con identificadores internos. |
| Un puerto `ErpSalesNotePaymentDaysGateway` en `sales/application/ports/` para inyectar el validador en el caso de uso | Estiraría el sufijo `Gateway` (que la convención reserva para puertas a un ERP) para nombrar una regla de validación, y `sales` aún no tiene gateway al que inyectarlo. La validación vive en la costura del mapper (§2.5). |
| Un `Value Object` nuevo para el par código/descripción | El `PaymentMethodProjection` ya existe y ya es el contrato de salida de la capacidad (ADR-022, ADR-023). Un segundo VO sería duplicación. |

---

## 4. Evidencia

- TDD estricto: RED observado antes de cada GREEN (`cannot find symbol` en el
  traductor compartido y en `findByCode`; `toDomain` con la firma de
  proyección en `sales`).
- Verde final (spot check del padre sobre la suite completa):
  `./mvnw -pl shared,customer,provider,sales test` → `BUILD SUCCESS`,
  `shared` 870, `customer` 545, `provider` 467, `sales` 463,
  `Failures: 0, Errors: 0` en los cuatro módulos.
- Validador de días de pago de `sales` (§2.5): RED observado (`cannot find
  symbol` en `WingestSalesNotePaymentDaysValidator` y en
  `SalesNotePaymentDaysExceededException`) y GREEN final
  `./mvnw -pl sales test` → `BUILD SUCCESS`, `Tests run: 471, Failures: 0,
  Errors: 0`, incluido el guard de arquitectura `ApplicationLayerDependencyTest`
  (6/6).

---

## 5. Enmienda (2026-11-09): la simetría declarada se completa en la lectura

La propiedad 2 de §2.1 —«**Es simétrico.** La misma regla sirve para escribir y para
leer, de modo que el round trip no puede derivar»— estaba **incumplida** para la familia
`NUMPAG` / `PRIPAG`: el traductor declaraba los métodos de escritura
(`numberOfPaymentsColumn(PaymentMethod)`, `intervalColumn(PaymentMethod)`) y la lectura de
los días de pago (`paymentDays(diapag1, diapag2)`), pero **no** la lectura de `NUMPAG` y
`PRIPAG`.

Esa lectura —«una columna `null` o `0` significa "no informado", luego el value object de
dominio es `null` (ausencia), no un valor cero»— estaba escrita, literalmente, en **tres**
mappers de módulo: `customer/…/mapper/payment/PaymentMethodMapper`,
`provider/…/mapper/payment/ProviderPaymentMethodMapper` y
`sales/…/mapper/commercial/SalesNoteCommercialConditionsMapper`. El coste no era
estético: `sales/` no tenía el test del colapso a `null` que los otros dos sí tenían, que
es exactamente el hueco que deja una regla duplicada.

### 5.1 Los métodos canónicos de lectura

`PaymentConditionsColumnTranslator` gana los dos métodos de lectura:

- `intervalDaysColumn(Integer pripag)` → `PRIPAG`, `null` si la columna es `null` o `0`.
- `numberOfPaymentsColumn(Integer numpag)` → `NUMPAG`, `null` si la columna es `null` o `0`.

El tipo de retorno es `Integer` (la ausencia se representa con `null`), igual que ya hace
`paymentDays(Integer, Integer)`. El write path devuelve `int` porque `0` es el default
físico de la columna; el read path devuelve `Integer` porque `null` es la ausencia de
dominio. Los dos sentidos comparten nombre **y** semántica: el mismo valor de columna.

> `numberOfPaymentsColumn` queda, por tanto, **sobrecargado** (`PaymentMethod` para
> escribir, `Integer` para leer). Es intencional: el par escribir/leer de una columna es
> una sola regla. La consecuencia es que una llamada con un `null` literal es ambigua
> para el compilador y exige un cast explícito (`(PaymentMethod) null`).

### 5.2 Los tres mappers delegan

`customer/`, `provider/` y `sales/` delegan en el traductor y desaparece el switch local
`!= null && != 0`. Los value objects (`PaymentIntervalDays`, `NumberOfPayments`) **siguen
validando su invariante** (skill `vo-construction` §2): el traductor traduce, no valida. Un
valor negativo sigue llegando al value object y sigue siendo rechazado por él, igual que
antes.

El comportamiento observable no cambia: `null` → `null`, `0` → `null`, `n` → `n`.

Tracking: [`odd/tasks/task-08-payment-conditions-read-symmetry.md`](../../../odd/tasks/task-08-payment-conditions-read-symmetry.md).
