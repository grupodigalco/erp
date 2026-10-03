# CustomerEntity — Columnas no manipuladas por el bridge

> Documento generado en la revisión de RF-4 (Customer sync foundation) al
> contrastar las 136 columnas de `CustomerEntityOthersFields` contra el DDL
> de Wingest (`clientes`) y el código histórico del proyecto anterior.
>
> **Estado**: pendiente de ejecutar.

## 1. Contexto

El bridge replica datos de Datom al ERP Externo (Wingest). El mapeo
entre el agregado de dominio `Customer` y la entidad JPA
`CustomerEntity` se hace en `CustomerEntityMapper`. De las 163 columnas
que `CustomerEntity` declara hoy, el mapper solo escribe ~21
(Identification, Commercial, PaymentMethod, Contact, Address +
`bloquear`, `obs`, `fecalt`). El resto lo deja con los defaults del
constructor de cada `@Embeddable`.

Este documento deja constancia de qué columnas el bridge **no va a
manipular** mientras el dominio de Datom no aporte una fuente para
sobrescribirlas, y señala un subconjunto de ellas que son candidatas a
sincronizarse en futuras iteraciones.

## 2. Criterio de exclusión

Una columna queda fuera de la manipulación del mapper cuando concurren:

1. La columna tiene un `DEFAULT` no-null en el DDL de Wingest.
2. El código histórico del proyecto anterior asigna ese mismo `DEFAULT`.
3. El bridge actual no tiene una fuente en el dominio de Datom que
   justifique sobrescribir el valor por defecto.

En la práctica:

- El `@Column`, el campo Java, el getter/setter y la inicialización del
  constructor del `@Embeddable` se mantienen tal cual están hoy.
- El bridge no añade ningún setter en `CustomerEntityMapper` para estas
  columnas.
- Cuando Hibernate inserta una fila, envía el `DEFAULT` del constructor
  (que coincide con el `DEFAULT` del DDL); la DB acepta el valor o aplica
  su propio default si Hibernate lo omite.

## 3. Atributos no manipulados (102)

Estos atributos siguen mapeados en `CustomerEntityOthersFields` pero el
bridge no los escribe desde el dominio.

### Región 2 — Identificación / Fiscal (8)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `idtax1` | char(5) | `''` |
| `idtax2` | char(5) | `''` |
| `idtax3` | char(5) | `''` |
| `irpfbastot` | numeric(1,0) | `1` |
| `codact` | char(12) | `''` |
| `codean` | char(13) | `''` |
| `regmerc` | varchar(50) | `''` |
| `actividad` | varchar(75) | `''` |

### Región 3 — Tipo / Clasificación (7)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `actcom` | bit | `0` |
| `grufac` | bit | `0` |
| `enviado` | bit | `0` |
| `especial` | bit | `0` |
| `cliint` | bit | `0` |
| `inpararan` | bit | `0` |
| `punver` | bit | `0` |

### Región 5 — Dirección / Envío (6)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `calenv` | char(100) | `''` |
| `calenv2` | varchar(100) | `''` |
| `codposenv` | char(10) | `''` |
| `pobenv` | varchar(25) | `''` |
| `latitudenv` | char(15) | `''` |
| `longitudenv` | char(15) | `''` |

### Región 6 — Geolocalización (4)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `latitud` | char(15) | `''` |
| `longitud` | char(15) | `''` |
| `ordgeo1` | numeric(19,0) | `0` |
| `ordgeo2` | numeric(19,0) | `0` |

### Región 7 — Teléfono-Fax-Email extra (4)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `tel2` | char(20) | `''` |
| `fax` | char(20) | `''` |
| `faxped` | char(20) | `''` |
| `telex` | char(12) | `''` |

### Región 8 — Persona-Login (3)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `acc` | char(15) | `''` |
| `pwd` | char(8) | `''` |
| `codusu` | char(4) | `''` |

### Región 9 — Representantes extra (4)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `codrep2` | numeric(7,0) | `0` |
| `codrep3` | numeric(7,0) | `0` |
| `codruta` | numeric(4,0) | `0` |
| `recorrido` | numeric(7,0) | `0` |

### Región 10 — Comisiones extra (4)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `tancom` | numeric(5,2) | `0` |
| `tancom2` | numeric(5,2) | `0` |
| `tancom3` | numeric(5,2) | `0` |
| `tangasfin` | numeric(5,2) | `0` |

### Región 11 — Descuentos (8)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `coddesfac` | numeric(3,0) | `0` |
| `coddespro` | numeric(3,0) | `0` |
| `codpreesp` | numeric(3,0) | `0` |
| `codprom` | numeric(3,0) | `0` |
| `promesp` | numeric(1,0) | `0` |
| `tandespro` | numeric(5,2) | `0` |
| `tandesco1` | numeric(6,2) | `0` |
| `tandesco2` | numeric(6,2) | `0` |

### Región 12 — Configuración extra (6)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `copfac` | numeric(2,0) | `0` |
| `copalb` | numeric(2,0) | `0` |
| `canal` | char(2) | `''` |
| `bornoservm` | char(4) | `''` |
| `cuecon` | char(15) | `''` |
| `codzon` | char(5) | `''` |

> **`coddiv`** (char(3), default `''`) **se ha movido de esta lista** al
> mapper de entidad: el bridge lo escribe desde
> `Customer.commercial().currency()` vía
> `CustomerEntityMapper.resolveCoddiv` (consultar la decisión arquitectónica
> en [`odd/tasks/customer-currency.md`](../../odd/tasks/customer-currency.md)).
> Mapping ISO 4217 → Wingest CODDIV: EUR → `'   '` (DDL empty-sentinel para
> la moneda base), USD → `'002'`, GBP → `'003'`. El
> `TrimmedStringConverter` trimea el sentinel de 3 espacios a `''` en la
> capa JPA, así que el round-trip físico de H2 ve `''` para EUR — la
> divergencia conceptual ↔ física está documentada en el javadoc del
> mapper.

### Región 13 — Pago extra (0)

Las tres columnas que esta región aporta (`entpag`, `nopagini1` y
`nopagfin1`) son candidatas a sincronización futura — ver §4.1.
`pripag` y `numpag` ya **no** están en esta región: se migraron a
`CustomerEntityPaymentMethod` junto a `forpag`/`diapag*` y son
pobladas por `CustomerEntityMapper.applyPaymentMethod` desde los
VOs `PaymentIntervalDays` y `NumberOfPayments` del
`CustomerPaymentMethod`.

### Región 14 — Banco (0)

Las nueve columnas de esta región están en el apartado §4.2.

### Región 15 — Crédito extra (0)

Las tres columnas de esta región están en el apartado §4.3.

### Región 16 — Almacén / Origen (3)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `codalm` | char(5) | `''` |
| `origen` | char(4) | `''` |
| `bornoserv` | bit | `0` |

### Región 17 — Web / Portal (3)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `webderech` | numeric(2,0) | `0` |
| `webnivel` | numeric(2,0) | `0` |
| `pagweb` | varchar(100) | `''` |

### Región 18 — Fechas / Auditoría (2)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `tsenvsrv` | datetime | `getdate()` |
| `fecclinac` | datetime | `getdate()` |

### Región 19 — Fechas / Ventas (2)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `priven` | datetime | `'19000101'` |
| `ultven` | datetime | `'19000101'` |

### Región 20 — Libres (4)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `libre2` | varchar(50) | `''` |
| `libre3` | varchar(50) | `''` |
| `libre4` | varchar(50) | `''` |
| `libre5` | varchar(50) | `''` |

### Región 21 — Observaciones (3)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `aviso` | varchar(MAX) | `''` |
| `avisoadm` | varchar(MAX) | `''` |
| `avisopick` | varchar(MAX) | `''` |

### Región 22 — Formatos documentos (4)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `formatofac` | varchar(50) | `''` |
| `formatoalb` | varchar(50) | `''` |
| `formatoped` | varchar(50) | `''` |
| `formatopre` | varchar(50) | `''` |

### Región 23 — Custom-extra (3)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `horarioent` | varchar(50) | `''` |
| `etifrx` | varchar(50) | `''` |
| `emailfac` | varchar(100) | `''` |

### Región 24 — Flags e-factura (13)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `ivaincv` | bit | `0` |
| `facmail` | bit | `0` |
| `forfac` | bit | `0` |
| `facfirdig` | bit | `0` |
| `facturae` | bit | `0` |
| `forint` | bit | `0` |
| `facclifac` | bit | `0` |
| `albmail` | bit | `0` |
| `albnoval` | bit | `0` |
| `entpar` | bit | `0` |
| `scrap` | bit | `0` |
| `packing` | bit | `0` |
| `obsoleto` | bit | `0` |

### Región 25 — Otros (11)

| Atributo | Tipo | DDL default |
| --- | --- | --- |
| `condentr` | char(4) | `''` |
| `margenstock` | numeric(3,0) | `0` |
| `codope` | numeric(7,0) | `0` |
| `codserSeur` | numeric(4,0) | `0` |
| `codproSeur` | numeric(4,0) | `0` |
| `inchscode` | bit | `1` |
| `editable` | bit | `1` |
| `ipnr` | bit | `0` |
| `desope` | varchar(200) | `''` |
| `codclifac` | numeric(7,0) | `0` |
| `siiclasope` | numeric(1,0) | `1` |

## 4. Candidatos a sincronización futura (14)

Estos atributos están en la lista §3 pero se separan aquí porque, por su
significado de negocio, es esperable que el dominio de Datom aporte la
fuente en algún momento y el bridge los termine manipulando. Hasta
entonces, siguen con el `DEFAULT` del DDL.

### 4.1 Calendario de cierres de la empresa (Región 13)

- **`nopagini1`** — `char(5)`, `DEFAULT ''`. Primer día del mes en que
  la empresa está cerrada. Ejemplo: cierre en agosto → `'01/08'`.
- **`nopagfin1`** — `char(5)`, `DEFAULT ''`. Último día del mes en que
  la empresa está cerrada. Ejemplo: cierre en agosto → `'31/08'`.

### 4.2 Datos bancarios (Región 14)

- **`codban`** — `char(13)`, `DEFAULT ''`. Código del banco.
- **`nomban`** — `varchar(50)`, `DEFAULT ''`. Nombre del banco.
- **`calban`** — `varchar(50)`, `DEFAULT ''`. Dirección del banco.
- **`codposban`** — `char(10)`, `DEFAULT ''`. Código postal del banco.
- **`compte`** — `char(20)`, `DEFAULT ''`. Número de cuenta (formato
  Wingest).
- **`iban`** — `varchar(50)`, `DEFAULT ''`. IBAN.
- **`swift`** — `char(11)`, `DEFAULT ''`. SWIFT/BIC.
- **`mandatonum`** — `varchar(50)`, `DEFAULT ''`. Número de mandato de
  adeudo SEPA.
- **`mandatofecfir`** — `datetime`, `DEFAULT '19000101'`. Fecha de
  firma del mandato SEPA.

### 4.3 Crédito (Región 15)

- **`numpolcre`** — `char(15)`, `DEFAULT ''`. Número de póliza de
  crédito.
- **`diascob`** — `numeric(3,0)`, `DEFAULT 0`. Días de cobro.
- **`dudoso`** — `bit`, `DEFAULT 0`. Marca de cliente de cobro dudoso.