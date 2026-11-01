# ADR-027: Resolución del agente comercial contra la columna `CODREP` — catálogo canónico en `shared/` y round trip simétrico

| Campo | Valor |
|---|---|
| **Estado** | ACCEPTED |
| **Fecha** | 2026-11-01 |
| **Alcance** | `shared/` — catálogo de agentes Wingest (`infrastructure/erp/wingest/commercial/`): `WingestAgentCode`, `AgentColumnTranslator`. Consumidores: `customer/` (escritura) y `sales/` (escritura y lectura, cabecera y línea de albarán). |
| **Modifica** | No modifica ADR-001 a ADR-026, ni el contrato REST con Datom, ni el esquema de Wingest. **Extiende** ADR-021 (§"las utilidades de mapeo Wingest transversales viven en `shared/infrastructure/`") aplicándolo al catálogo de agentes. |
| **Decisiones relacionadas** | [ADR-002](./ADR-002-stack-tecnológico.md) §5 (Clean Architecture); [ADR-005](./ADR-005-cross-erp-lookup-adapter-convention.md) (adaptadores cross-ERP en `shared/`); [ADR-007](./ADR-007-two-path-vo-construction.md) (la ausencia es `null`/ausencia, nunca un value object vacío); [ADR-021](./ADR-021-shared-wingest-mapping-utilities.md) (utilidades Wingest transversales en `shared/infrastructure/`); [ADR-024](./ADR-024-english-only-codebase-language-convention.md) (idioma del código). |
| **Tracking** | [`odd/tasks/commercial-agent-codrep-mapping.md`](../../../odd/tasks/commercial-agent-codrep-mapping.md) |

---

## 1. Contexto

### 1.1 La columna `CODREP`

Wingest identifica al representante comercial (el agente) de un cliente o de
un documento mediante una columna numérica `CODREP`. El bridge no guarda el
nombre del agente en su base de datos: lo traduce a código al escribir.

Ese código no es arbitrario: es un **catálogo cerrado** de agentes
conocidos, con un valor por defecto que significa "sin agente".

| Nombre del agente | Código `CODREP` |
|---|---|
| — (sin agente) | `4` |
| Digalco | `102` |
| Prost | `103` |
| Digamac | `107` |
| Zoca | `111` |

El catálogo se compara con el nombre del agente, sin distinguir mayúsculas
y minúsculas; un nombre ausente o desconocido se traduce al valor por
defecto.

### 1.2 El módulo `customer` ya lo resolvía (solo hacia delante)

`customer/` era el único módulo que escribía `CODREP` a partir del agente del
dominio (`CustomerCommercial.agent()`), y lo hacía bien: nombre → código, con
el valor por defecto cuando el nombre no está en el catálogo.

El módulo `sales`, en cambio, escribía una constante fija (`4`) tanto en la
cabecera del albarán como en la línea, y la lectura devolvía siempre el
agente ausente. Consecuencia: el agente comercial que Datom envía en
`commercialAgent` se perdía al escribir y nunca volvía al leer, aunque el
albarán **sí** tiene columna `CODREP` donde guardarlo.

### 1.3 El catálogo no podía quedarse en `customer/`

Para que `sales/` reutilizara el catálogo, la opción naïve habría sido
importar `customer/` desde `sales/`. Eso es una dependencia entre módulos
que no existe y que la arquitectura no admite: `sales/` depende de `shared/`,
no de otros módulos de negocio.

ADR-021 ya resuelve este tipo de caso: las utilidades de mapeo Wingest
transversales (mappings compartidos, códigos de columna, catálogos de códigos) viven
canónicamente en `shared/infrastructure/`. El catálogo de agentes es
exactamente eso.

---

## 2. Decisión

### 2.1 Hogar canónico del catálogo

`WingestAgentCode` y `AgentColumnTranslator` viven en
`shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/commercial/`,
junto a `BillingTypeColumnTranslator` y `CommercialReadDefaults`.

- El **contenido se movió**, no se duplicó: no existe copia del catálogo en
  `customer/`.
- `customer/` cambia solo sus imports: **ningún cambio de comportamiento**.
- El catálogo sigue siendo la **única fuente de verdad** del valor por
  defecto del código (`NONE = 4`).

### 2.2 Resolución simétrica (nombre → código y código → nombre)

La columna `CODREP` se resuelve en las dos direcciones con el mismo catálogo:

| Dirección | Operación | Regla |
|---|---|---|
| Dominio → Entidad | `AgentColumnTranslator.toColumn(AgentName)` | Nombre del catálogo (sin distinguir mayúsculas) → código. Nombre ausente, vacío o desconocido → `NONE` (`4`). |
| Entidad → Dominio | `AgentColumnTranslator.toDomain(Integer)` | Código del catálogo → nombre canónico (`DIGALCO`, `ZOCA`, `DIGAMAC`, `PROST`). `null`, `NONE` (`4`) o código desconocido → ausencia. |

Reglas que gobiernan la resolución inversa:

- **La ausencia no es una excepción ni un value object vacío** (ADR-007): un
  código `null`, el valor por defecto `NONE` o un código que el catálogo no
  conoce producen ausencia (`Optional.empty()`), nunca un nombre vacío.
- **El nombre canónico es el del catálogo**, de modo que el round trip
  `toDomain(toColumn(nombre))` es estable.
- **La lectura no inventa agentes**: un `CODREP` desconocido en el ERP
  (un agente que el catálogo no conoce) se lee como ausencia.

### 2.3 Qué hace `sales/` con esta decisión

- La cabecera del albarán escribe `CODREP` desde `note.commercialAgent()`.
- La línea del albarán escribe `CODREP` con el mismo valor: la línea guarda
  una copia desnormalizada del agente de su cabecera.
- La lectura hidrata el agente del agregado desde el `CODREP` de la cabecera.
- Los valores por defecto de las entidades apuntan a
  `WingestAgentCode.NONE.code()`; no existe ninguna constante de `CODREP`
  suelta en `sales/`.

### 2.4 Qué NO cambia

- La ruta de lectura de `customer/` y de `provider/` sigue devolviendo el
  agente ausente: su lectura no tiene fuente para el **nombre** del agente.
  Este ADR no las toca.
- El módulo `provider/` sigue sin mapear `CODREP`: no tiene columna mapeada.
- El nombre del agente en el contrato HTTP sigue siendo una cadena libre que
  Datom y el ERP Externo deben compartir; el catálogo es la traducción interna
  a la columna `CODREP`.

---

## 3. Consecuencias

**Positivas:**

- Un solo catálogo en el repositorio: el agente que Datom envía al cliente y
  el que envía al albarán se traducen con las mismas reglas.
- El albarán hace round trip: el agente que entra sale.
- Se elimina la divergencia de valores por defecto (`0` en la línea, `4` en la
  cabecera) y la constante `REPRESENTATIVE_CODE` de `sales/`.

**Negativas:**

- El catálogo es una lista cerrada: un agente nuevo exige un cambio de código
  (y una entrada nueva en el enum). Es el precio de traducir a una columna
  numérica sin tabla de agentes en el bridge.
- La lectura depende de que el ERP use los códigos del catálogo: un `CODREP`
  desconocido se lee como ausencia (no como error).

**Neutras:**

- `customer/` no cambia de comportamiento; solo se mueve el catálogo.

---

## 4. Alternativas descartadas

| Alternativa | Por qué se descarta |
|---|---|
| Duplicar el catálogo en `sales/` | Dos fuentes de verdad para el mismo dato; cualquier agente nuevo obliga a tocar dos módulos (viola DRY). |
| Dependencia `sales/` → `customer/` | Acopla dos módulos de negocio que no comparten dominio; la arquitectura no lo admite. |
| Guardar el nombre del agente en texto en la base del bridge | Duplica el dato que ya existe en `CODREP` y exige una columna nueva sin valor para el ERP. |
| Resolver el agente contra la tabla de agentes del ERP Externo | La tabla de agentes no está mapeada en el bridge; el catálogo cerrado es el contrato que ya comparten `customer/` y `sales/`. |
