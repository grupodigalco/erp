# ProviderEntity — Columnas no manipuladas por el bridge

> Análogo a [`customer/docs/customer-entity-non-mapped-columns.md`](../../customer/docs/customer-entity-non-mapped-columns.md).
> Generado tras el cierre de la superficie de entidad de RF-5
> (`odd/tasks/rf5-provider-entity.md` T1..T14 ✅).

## 1. Contexto

El bridge replica datos de Datom al ERP Externo (Wingest).
El mapeo entre el agregado de dominio `Provider` y la entidad JPA
`ProviderEntity` se hace en `ProviderEntityMapper` (siguiente
iteración del RF-5; por ahora la entidad está lista y testeada a
nivel de constructor).

`COPEUR02.dbo.proveedo` declara **67 columnas**. `ProviderEntity`
declara **60 campos Java** distribuidos en un `@Entity` raíz y seis
`@Embeddable`. **59 campos** mapean 1-a-1 a 59 columnas del DDL.
**1 campo Java (`tipfac`) no tiene columna DDL destino** — se
documenta en §5 como phantom.

| Embeddable | Campos | Cobertura DDL |
| --- | --- | --- |
| `ProviderEntity` (raíz) | 1 | `CODPRO` (PK) |
| `ProviderEntityIdentification` | 11 | `NOM`, `CIF`, `TIPODNI`, `TIPIVACL2`, `TIPIVA`, `regiva`, `TANIRPF`, `TANGASFIN`, `IRPFBASTOT`, `GFINBASTOT`, `CODTER` |
| `ProviderEntityCommercial` | 11 | `TIPPOR`, `TANDESPRO`, `TANDESCOM`, `CODPUN`, `ESTISO`, `ENVPED`, `TRANS`, `ACTCOM`, `PUNVER`, `ACREEDOR` + 1 phantom (`tipfac` ⚠️) |
| `ProviderEntityPaymentMethod` | 7 | `FORPAG`, `DIAPAG1`, `DIAPAG2`, `PRIPAG`, `ENTPAG`, `NUMPAG`, `CODDIV` |
| `ProviderEntityContact` | 4 | `TEL1`, `TEL2`, `EMAIL`, `PERCON` |
| `ProviderEntityAddress` | 4 | `CALL1`, `CALL2`, `CODPOS`, `USUPROP` |
| `ProviderEntityOthersFields` | 22 | `OBS`, `AVISO`, `PAGWEB`, `CODIDI`, `CUECON`, `CUECONSER`, `ACC`, `CODEAN`, `CONDENTR`, `HORARIOENT`, `DESOPE`, `BLOQUEAR`, `NOCONTAB`, `OBSOLETO`, `DUAREL`, `IPNR`, `SCRAP`, `PRORRATA`, `MINCOMPRA`, `CODPROFIS`, `TS`, `COMTS` |
| **Total** | **60** | **59 mapeados + 1 phantom** |

## 2. Criterio de exclusión

Una columna del DDL queda fuera de la manipulación del mapper cuando concurren:

1. La columna tiene un `DEFAULT` no-null en el DDL de Wingest.
2. El bridge actual no tiene una fuente en el dominio de Datom que
   justifique sobrescribir el valor por defecto.

En la práctica:

- El campo Java, el getter/setter y la inicialización del constructor
  del `@Embeddable` se mantienen tal cual están hoy.
- El bridge no añade ningún setter en `ProviderEntityMapper` para
  estas columnas.
- Cuando Hibernate inserta una fila, envía el `DEFAULT` del
  constructor (que coincide con el `DEFAULT` del DDL); la DB acepta
  el valor o aplica su propio default si Hibernate lo omite.

## 3. Atributos no manipulados — 8 columnas DDL sin campo Java

Estas columnas viven en `proveedo` pero **no se representan** en
`ProviderEntity`. Cuando llegue una fuente de dominio, se reabre
este apartado.

### 3.1 Región Legado — Teléfono/Fax/Telex (3)

| Atributo | Tipo | DDL default | Notas |
| --- | --- | --- | --- |
| `FAX` | char(20) | `''` | Teléfono-fax genérico, sin fuente en `Contact.phone`. |
| `FAXPED` | char(20) | `''` | Teléfono-fax de pedidos, sin fuente dominio. |
| `TELEX` | char(18) | `''` | Telex legacy (varchar(18)), sin uso moderno. |

> `TEL1` / `TEL2` (char(20)) SÍ están mapeados en
> `ProviderEntityContact` (`getTel1()` / `getTel2()`). El VO `Contact`
> solo trae un `PhoneNumber`, así que `tel2` siempre vale `''`
> (DDL DEFAULT).

### 3.2 Región DB-managed (2)

| Atributo | Tipo | DDL default | Notas |
| --- | --- | --- | --- |
| `IDRECNO` | int IDENTITY(1,1) | n/a | **DB-managed.** La DB asigna el valor. No se mapea en la entidad. |
| `uts` | timestamp | n/a | **DB-managed** rowversion de MSSQL Server; Hibernate la refresca. No se mapea. |

Estos siguen el mismo patrón de `CustomerEntity` (no se exponen como
campos Java; el DB los controla).

### 3.3 Región Auditoría interna (2)

| Atributo | Tipo | DDL default | Notas |
| --- | --- | --- | --- |
| `ENVIADO` | bit | `0` | Flag de "fila ya enviada a otro sistema". Manejado por procesos batch, no por el bridge. |
| `PASSWORD` | nvarchar(15) | `''` | Credencial interna del ERP Externo, nunca se expone a Datom. |

### 3.4 Región Texto libre histórico (1)

| Atributo | Tipo | DDL default | Notas |
| --- | --- | --- | --- |
| `PROC_` | varchar(MAX) | `''` | Campo de texto libre legacy, sin uso actual. |

## 4. Anexo — Columnas con project-default distinto al DDL DEFAULT

Tres columnas del DDL **están mapeadas** en `ProviderEntity` pero el
constructor no respeta el `DEFAULT` del DDL — el bridge sobrescribe
siempre con la regla de proyecto:

| Atributo | DDL DEFAULT | Project default | Origen / Decisión |
| --- | --- | --- | --- |
| `IRPFBASTOT` (numeric(1,0)) | `0` | `1` | T2 — el bridge siempre escribe 1 (proyecto: "aplica a base total"). |
| `GFINBASTOT` (numeric(1,0)) | `0` | `1` | T2 — idem para gastos financieros (decisión del usuario en este RF). |
| `estiso` (char(4)) | `''` | `"0"` | T4 — `String.valueOf(isoStatus.ordinal())`; Datom siempre envía `iso_status` no nulo. |

`CODDIV` (char(3)) usa el sentinel `"   "` (3 espacios) para la moneda
base (EUR) — convención heredada de `CustomerEntityPaymentMethod`.
El `TrimmedStringConverter` trimea el sentinel al leer/escribir
(compartido por referencia desde `customer/.../converter/`).

## 5. Phantom field — `tipfac` sin columna DDL destino (1)

`ProviderEntityCommercial` declara el campo `tipfac: String` con
DDL-DEFAULT vacío, replicando el patrón de `CustomerEntityCommercial`
donde `TIPFAC` codifica `BillingType`. **Pero `proveedo` no tiene
columna `TIPFAC`** (a diferencia de `clientes`, que sí la tiene).

| Atributo Java | DDL destino | Estado |
| --- | --- | --- |
| `ProviderEntityCommercial.tipfac` | _(ninguna — `proveedo` no tiene `TIPFAC`)_ | **Phantom.** El campo existe en Java pero no tiene columna DDL. |

Tres opciones de cierre:

- **(a) Eliminar el campo** de la entidad. ✅ Ejecutado en T14a:
  `ProviderEntityCommercial.tipfac`, getter/setter y aserción de test
  borrados; la entidad pasó de 60 a 59 campos. Con `proveedo` sin
  `TIPFAC` en DDL, no hay cómo sincronizar `BillingType` desde el lado
  bridge. Si Datom llega a emitir `billing_type` para proveedores,
  hará falta migración `ALTER TABLE proveedo ADD TIPFAC ...` **y**
  reintroducir el campo en `ProviderCommercial` + mapper.
- **(b) Mantener como phantom** — el mapper no lo usa; cuando se añada
  `TIPFAC` al DDL, el mapper lo conectará sin tocar la entidad.
  Documentar como "future sync" en §6.
- **(c) Reusar una columna existente** (p. ej. reasignar `TIPPOR`,
  que actualmente codifica `TransportType`) — destructivo, no recomendado
  — la semántica se rompe en ambos lados.

**Pendiente de decisión** del usuario en la review final del RF-5.

> **Actualización post-review**: el usuario eligió **(a) — eliminar el campo**.
> `ProviderEntityCommercial.tipfac`, su getter/setter y la aserción del test
> T4 (`ProviderEntityCommercialTest`) se borraron. La entidad pasa de 60 a
> 59 campos. `ProviderCommercial.billingType()` queda en el VO del
> dominio pero **sin destino de persistencia**; el mapper (RF-5 main
> task, fuera de esta feature) no tendrá dónde escribirlo.
>
> Razón de fondo que dio el usuario: "el tipo de facturación define la
> agrupación de facturas para un cliente (por día, semana, mes). En los
> proveedores no podemos elegir, factura el propio proveedor." —
> `BillingType` no aplica al dominio proveedor; es un concepto de
> cliente y ventas a cliente, no de compras a proveedor.
>
> **Acción de seguimiento recomendada** (no en esta feature): limpiar
> `billingType` del VO `ProviderCommercial` en `provider/domain/` para
> mantener coherencia. Se reabre como RF-5b/5c cuando entre el mapper.
>
> **Actualización 2026-10-14** (este turno, pre-work del reopen RF-5b/5c):
> la acción de seguimiento se ejecutó. `billingType` ya no existe en
> `ProviderCommercial`: el registro pasa de 7 a 6 componentes
> (`providerType`, `isoStatus`, `agent`, `transportType`,
> `shippingService`, `currency`); el `import` de `BillingType` desapareció;
> `ProviderCommercialTest` pierde el lazo `for BillingType` (el test del
> bypass aceptaba cada valor de `BillingType`, ahora solo cubre
> `TransportType`). 33 tests verde en `./mvnw -pl provider test`. El
> reopen RF-5b/5c absorbe ahora la validación + borrado + mapper; este
> cleanup es su primer entregable.

## 6. Candidatos a sincronización futura

Estos atributos están en §3 (no mapeados) o §5 (phantom) pero se
separan aquí porque, por su significado de negocio, es esperable
que el dominio de Datom aporte la fuente en algún momento y el
bridge los termine manipulando. Hasta entonces, siguen con el
`DEFAULT` del DDL o en el estado phantom documentado.

- **`TANIRPF`** — `numeric(5,2) DEFAULT 0`. Provisionalmente se mantiene
  en `0` en `ProviderEntityIdentification`. Pendiente de que el mapper
  conecte `WithholdingRate` (VO ya disponible en `shared/.../tax/`,
  acordado por RF-5; falta la traducción domain → entity).
- **`tipfac` (§5)** — la columna no existe en `proveedo`; pendiente de
  una migración de DDL o de aceptar la pérdida de `BillingType`.
- **`ProviderType.CARRIER`** — la entidad solo distingue `CREDITOR`
  (vía `acreedor=true`); `CARRIER` se mapea a `acreedor=false`
  (lossy, indistinguible de `PROVIDER`). Pendiente de una decisión
  arquitectural: ¿columna nueva, sub-agregado, o se acepta la pérdida?

## 7. Re-aperturas

- ~~**Cuando entre el IT layer (Testcontainers)** — validar que los 60
  nombres de campo Java (todos minúsculas en el default JPA/Hibernate)
  coincidan con la case del DDL mayúscula.~~ ✅ **Cerrado 2026-10-14**
  (adelanto a la iniciativa del IT). Los 59 campos reciben `@Column(name=...)`
  explícito y los 16 `char(N)` reciben además `@Convert(converter = TrimmedStringConverter.class)`.
  Ver [`odd/tasks/rf5-provider-entity.md` §Re-apertura 2026-10-14](../../odd/tasks/rf5-provider-entity.md)
  para el detalle (7 archivos tocados, 59 `@Column` + 16 `@Convert`,
  `./mvnw -pl provider test` → 33 verde). El IT cuando llegue
  **verificará** la unión columna-campo contra MSSQL real; ya no
  tendrá que inventarla.
- **Cuando se añada el mapper** (siguiente task RF-5 main) — el mapper
  confirmará qué columnas escribe y cuáles deja con el `DEFAULT` del
  constructor. Este doc se actualizará con el catálogo real (análogo
  al §2 del doc del customer).
- **Cuando se decida `tipfac`** — ver §5.

## 8. Estado y verificación

- **T1..T14** ✅ en [`odd/tasks/rf5-provider-entity.md`](../../odd/tasks/rf5-provider-entity.md).
- **33 tests passing** en `provider/` (8 tests de entity + 25 VO/OTROS).
- **Sin Lombok, sin `@Version`, sin `@Lock`, sin `@Autowired`** (reglas AGENTS.md §3 + §10).
- **`@Column(name=...)` aplicado en los 59 campos** + `@Convert(...)` en los 16
  `char(N)` (re-apertura 2026-10-14; ver §7 + §Re-apertura 2026-10-14
  en [`odd/tasks/rf5-provider-entity.md`](../../odd/tasks/rf5-provider-entity.md)).
  Cross-check: `grep -rn '@Column' provider/.../wingest/entity/ | wc -l`
  devuelve 59 (1 raíz `CODPRO` + 58 nuevos); `grep -rn '@Convert' | wc -l`
  devuelve 16 (uno por cada `char(N)` del DDL).
