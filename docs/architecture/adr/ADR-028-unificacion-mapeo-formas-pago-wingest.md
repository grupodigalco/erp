# ADR-028: Unificación del mapeo de formas de pago (`FORPAG`) — traductor de condiciones de pago en `shared/` y nombre de dominio desde la descripción del catálogo

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-01 |
| **Alcance** | `shared/` — utilidades de mapeo de condiciones de pago (`infrastructure/erp/wingest/paymentmethods/`): `PaymentConditionsColumnTranslator`, `ErpPaymentMethodGateway.findByCode`, `LocatePaymentMethodUseCase.locateByCode`. Consumidores: `customer/`, `provider/` y `sales/`. |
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
- `sales` hereda el backstop de 2 días de pago sin el validador de negocio que
  tienen `customer` y `provider`. **Pendiente**: cuando exista el gateway
  Wingest de `sales`, hay que añadir el validador de pre-vuelo equivalente
  (`WingestSalesNotePaymentDaysValidator`), para que el exceso de días se
  reporte como error de validación y no como excepción de mapeo.

### 3.3 Alternativas descartadas

| Alternativa | Por qué se descartó |
|---|---|
| Un mapper de entidad en `shared/` que escriba las columnas | `shared/` no puede depender de las entidades embebibles de `customer`, `provider` o `sales` (ADR-021, ADR-005): `shared` es el módulo base, no puede conocer a sus consumidores. |
| Que el mapper resuelva el código consultando la base de datos | El mapper es una función de traducción pura; meter I/O en él rompe la separación y hace imposible testearlo sin mocks de repositorio. La resolución es una responsabilidad del caso de uso (ADR-013, ADR-014). |
| Usar el código como nombre de dominio cuando no hay catálogo | Es el defecto que este ADR corrige: el código es identidad técnica, el nombre es texto de negocio. Mezclarlos produce respuestas de API con identificadores internos. |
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
