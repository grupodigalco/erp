---
id: task-06-customer-provider-mappers-dry
module: transversal
title: "TASK-06: unificar los 5 pares de formateadores duplicados de customer/ y provider/ en shared/"
status: closed
updated: 2026-11-09
rf: RF-4, RF-5
---

# Tracking: TASK-06 — unificación DRY de los mappers Wingest de `customer/` y `provider/`

> **Scope:** `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/mapping/`,
> `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/`,
> `provider/src/main/java/com/digalco/erp/provider/infrastructure/erp/wingest/mapper/`
> (+ sus tests y los adaptadores que los consumen).
> **Reference:** auditoría SOLID & DRY (TASK-06), ADR-021 §2.1/§2.3/§2.4/§2.5,
> ADR-009 §2.2 (el cap vive en el mapper), skill `truncation-policy` §5 (el cap es por
> tabla, no global).
> **Out of scope:** el contrato HTTP público, `sales/`, `purchase/`, `catalog/`, el dominio
> de `customer/`/`provider/`, y cualquier unificación que exija compartir constantes de
> capacidad física entre módulos.

## Objective

Cerrar la duplicación **accidental** entre los adaptadores de infraestructura Wingest de
`customer/` y `provider/`: cinco pares de clases byte-idénticas (o casi) que implementan dos veces
la misma lógica técnica de formateo de columnas Wingest.

La unificación es de **comportamiento**, no de **capacidad**: la lógica canónica vive una sola
vez en `shared/`, pero cada módulo conserva sus propios caps por tabla (`CIF_MAX`, `CAL1_MAX`,
`PERCON_MAX`, `TEL1_MAX`, `EMAIL_MAX`) y los **pasa por parámetro** a las utilidades canónicas.
Nada de constantes de longitud compartidas en `shared/`.

## Problem

Los dos módulos son adaptadores gemelos por diseño (ADR-004, ADR-008): el contrato de negocio
de un cliente (RF-4) y el de un proveedor (RF-5) son distintos, así que sus mappers, gateways y
entidades JPA están duplicados **a propósito**. Pero dentro de esa duplicación estructural hay
código técnico que no depende del módulo y que está copiado literalmente:

| # | Par duplicado | `customer/` | `provider/` | Divergencia real |
|---|---|---|---|---|
| 1 | Traductor CIF | `mapper/identification/CifColumnTranslator` | `mapper/identification/ProviderCifColumnTranslator` | ninguna (cuerpo byte-idéntico) |
| 2 | Formateador `usuprop` | `mapper/address/CustomerUsupropFormatter` | `mapper/address/ProviderUsupropFormatter` | solo el nombre del parámetro (`cal1` vs `call1`) |
| 3 | Formateador de dirección | `mapper/CustomerAddressFormatter` | `mapper/ProviderAddressFormatter` | solo el nombre de la columna (`cal1` vs `call1`) |
| 4 | Formateador de nombre de contacto | `mapper/contact/ContactNameFormatter` | `mapper/contact/ProviderContactNameFormatter` | ninguna |
| 5 | Mapper de contacto | `mapper/contact/ContactMapper` | `mapper/contact/ProviderContactMapper` | `PERCON_MAX` (50 vs 100), `tel2` (columna propia de `provider/`) |

La divergencia del par 5 es exactamente la que la unificación debe **preservar**: `PERCON` es
`varchar(50)` en la tabla de clientes y `varchar(100)` en la de proveedores. Compartir el cap en
`shared/` sería exactamente el error que la skill `truncation-policy` §5 prohíbe ("el cap es
por-ERP-y-tabla, no un registro global"): cuando llegue SQLpyme con otro cap, un cap global
mentiría sobre las dos tablas.

ADR-021 §2.4 había dejado estos cinco pares **fuera** de la unificación ("su política puede
divergir por módulo") y §3.3 los registraba como "deuda observada". TASK-06 cierra esa deuda
demostrando que la divergencia real se reduce a **capacidades**, que sí son datos de entrada
—no política embebida en el código.

## Why

- Un cambio en la regla de prefijo alpha-2 del CIF exigía tocar dos ficheros y rezar por que no
  se olvidara ninguno. Con dos copias byte-idénticas, la regla puede divergir sin que nada lo
  detecte.
- El truncado de `percon` está duplicado con dos caps distintos: cualquier arreglo al
  `truncate` (p. ej. no truncar por la mitad de un grafo) había que aplicarlo dos veces.
- La skill `truncation-policy` §5 ya exige que el cap viva en el mapper de cada módulo. Hoy el
  cap del CIF vive en un *traductor* (`CifColumnTranslator.CIF_MAX`) que además es duplicado: el
  cap de una tabla физиca está en la clase que traduce la columna, no en el mapper que la
  escribe.

## Design decisions

1. **Paquete destino:** `shared/src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/mapping/`.
   Es hermano de `shared/infrastructure/erp/wingest/<capacidad>/` (ADR-021 §2.1) y hermano de
   `shared/infrastructure/erp/mapping/` (utilidades vendor-agnósticas). Estas cinco clases son
   **formateadores de columnas Wingest**, no contratos de negocio.

2. **Sin constantes de capacidad en `shared/`.** Ninguna clase canónica declara `CIF_MAX`,
   `CAL1_MAX`, `PERCON_MAX`, `TEL1_MAX` o `EMAIL_MAX`. El cap llega como parámetro
   (`int maxLength`) o lo conserva el módulo que escribe la columna.

3. **Sin wrappers por módulo** (precedente ADR-021 §2.3): los mappers de `customer/` y
   `provider/` llaman **directamente** a las clases canónicas de `shared/`. No se crea
   `CustomerCifColumnTranslator` que delegue en `shared/`.

4. **Firma canónica del CIF desacoplada del módulo:** la utilidad recibe el valor del VAT y el
   `CountryCode`, no un `CustomerIdentification`/`ProviderIdentification` (tipos de dominio de
   cada módulo). `shared/` no depende de `customer/` ni de `provider/`.

5. **El `ContactMapper` no se mueve entero a `shared/`**: escribe en entidades JPA que son de
   cada módulo (`CustomerEntityContact` / `ProviderEntityContact`). Lo que sí se unifica es la
   lógica común —el formateo de `tel1`/`email`/`percon` y la reconstrucción del `Contact` VO en
   el read path— en `ContactColumnTranslator`.

6. **Los caps se quedan donde los escribe la columna:**
   - `customer`: `CIF_MAX` → `ColumnResolvers`; `CAL1_MAX` → `CustomerAddressMapper`;
     `TEL1_MAX`/`EMAIL_MAX`/`PERCON_MAX` → `ContactMapper`.
   - `provider`: `CIF_MAX` → `ProviderColumnResolvers`; `CAL1_MAX` → `ProviderAddressMapper`;
     `TEL1_MAX`/`EMAIL_MAX`/`PERCON_MAX` → `ProviderContactMapper`.

## Scope (autorizado)

**Nuevo en `shared/`:**
- `shared/.../infrastructure/erp/wingest/mapping/CifColumnTranslator.java`
- `shared/.../infrastructure/erp/wingest/mapping/UsupropFormatter.java`
- `shared/.../infrastructure/erp/wingest/mapping/AddressFormatter.java`
- `shared/.../infrastructure/erp/wingest/mapping/ContactNameFormatter.java`
- `shared/.../infrastructure/erp/wingest/mapping/ContactColumnTranslator.java`

**Se borran:**
- `customer/.../mapper/identification/CifColumnTranslator.java`
- `customer/.../mapper/CustomerAddressFormatter.java`
- `customer/.../mapper/address/CustomerUsupropFormatter.java`
- `customer/.../mapper/contact/ContactNameFormatter.java`
- `provider/.../mapper/identification/ProviderCifColumnTranslator.java`
- `provider/.../mapper/ProviderAddressFormatter.java`
- `provider/.../mapper/address/ProviderUsupropFormatter.java`
- `provider/.../mapper/contact/ProviderContactNameFormatter.java`
- los tests de módulo de esas clases (migrados a `shared/src/test/`)

**Se modifican:** `customer/.../mapper/ColumnResolvers.java`,
`customer/.../mapper/identification/IdentificationMapper.java`,
`customer/.../mapper/address/CustomerAddressMapper.java`,
`customer/.../mapper/contact/ContactMapper.java`,
`customer/.../mapper/CustomerObsintSerializer.java`,
`provider/.../mapper/ProviderColumnResolvers.java`,
`provider/.../mapper/identification/ProviderIdentificationMapper.java`,
`provider/.../mapper/address/ProviderAddressMapper.java`,
`provider/.../mapper/contact/ProviderContactMapper.java`,
`provider/.../infrastructure/erp/wingest/adapter/WingestProviderCifValidator.java`,
`docs/architecture/adr/ADR-021-shared-wingest-mapping-utilities.md`,
`odd/README.md` (índice).

## Checklist

- [x] T-01 Mapa de los 5 pares duplicados y de sus divergencias reales
- [x] T-02 Feature document + espejo en Engram
- [x] T-03 Clases canónicas en `shared/.../wingest/mapping/` con test propio (RED → GREEN)
- [x] T-04 `customer/` llama a `shared/` y se borran sus 4 clases duplicadas
- [x] T-05 `provider/` llama a `shared/` y se borran sus 4 clases duplicadas
- [x] T-06 Tests de módulo migrados/consolidados en `shared/src/test/`
- [x] T-07 Suites `shared` + `customer` + `provider` + reactor completo en verde
- [x] T-08 ADR-021 §2.4 enmendada + §3.3/§4/§5 actualizados
- [x] T-09 Feature document en `status: closed` + índice `odd/README.md` actualizado

## Acceptance criteria

1. `shared/infrastructure/erp/wingest/mapping/` contiene las 5 utilidades canónicas y **ninguna**
   declara una constante de longitud.
2. Los 8 ficheros duplicados listados en "Se borran" no existen.
3. `customer/` y `provider/` no contienen ninguna otra copia de esa lógica: `grep` de
   `formatStreet`, `usuprop` armado a mano, prefijo alpha-2 del CIF y armado de `percon` sólo
   encuentra la implementación en `shared/`.
4. El cap de cada columna sigue declarándose en el módulo que la escribe y vale lo que valía
   antes (`CIF_MAX` 20 en ambos módulos; `CAL1_MAX` 100 en ambos; `PERCON_MAX` 50 en `customer/`
   y 100 en `provider/`; `TEL1_MAX` 20; `EMAIL_MAX` 100).
5. El comportamiento observable no cambia: los mismos valores de columna para las mismas
   entradas, incluidos los casos límite (prefijo alpha-2 salvo ES, `null` → `""`, truncado en el
   límite exacto, `percon` de lectura que no se descompone).
6. `./mvnw test` en verde en `shared`, `customer`, `provider` y en el reactor completo.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl shared test
./mvnw -pl customer test
./mvnw -pl provider test
./mvnw test
```

## Progress

- **T-03** — Las 5 clases canónicas creadas en `shared/.../wingest/mapping/` con sus 5 tests
  (685 líneas de test). RED observado en cada una (`cannot find symbol` → BUILD FAILURE) antes
  de escribir la implementación; GREEN con 0 fallos.
- **T-04** — `customer/` borró sus 4 clases duplicadas y llama directamente a `shared/`. Los caps
  quedan en `ColumnResolvers.CIF_MAX` (20), `CustomerAddressMapper.CAL1_MAX` (100) y
  `ContactMapper.{TEL1_MAX=20, EMAIL_MAX=100, PERCON_MAX=50}`.
- **T-05** — `provider/` borró sus 4 clases duplicadas y llama directamente a `shared/`. Los caps
  quedan en `ProviderColumnResolvers.CIF_MAX` (20), `ProviderAddressMapper.CALL1_MAX` (100) y
  `ProviderContactMapper.{TEL1_MAX=20, EMAIL_MAX=100, PERCON_MAX=100}`.
- **T-06** — 7 tests de módulo borrados (se migraron a `shared/src/test/`); los 2 tests de
  `ContactMapper` de módulo se conservan porque cubren comportamiento de módulo (sus caps y el
  cableado de su entidad JPA) y ahora fijan el cap del módulo.
- **T-07** — Todas las suites en verde (ver Evidencia).
- **T-08** — ADR-021 §2.4 reenumerada con los 5 pares, §2.4.1/§2.4.2/§2.4.3 añadidos, §3.3
  convertido en "deuda cerrada", §4.4 documenta la alternativa descartada (cap compartido en
  `shared/`), §5Ampliada con las superficies preservadas y §6 con las referencias nuevas.
- **T-09** — Este documento cerrado e indexado en `odd/README.md`.

## Evidencia

Verificación ejecutada por el writer y **repetida por el orquestador** (spot check) con
`JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home`:

| Comando | Resultado observado |
|---|---|
| `./mvnw install -DskipTests` | BUILD SUCCESS |
| `./mvnw -pl shared test` | Tests run: 1051, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS |
| `./mvnw -pl customer test` | Tests run: 483, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS |
| `./mvnw -pl provider test` | Tests run: 432, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS |
| `./mvnw test` (reactor, 9 módulos) | BUILD SUCCESS — todos los módulos SUCCESS |
| `./mvnw verify` (opcional, con Docker) | BUILD SUCCESS — ITs verdes contra SQL Server real |

Criterios de aceptación verificados sobre el árbol:

- `shared/.../wingest/mapping/` contiene las 5 utilidades y **ninguna** declara una constante de
  longitud (`grep -rn "_MAX\|length =" → sin resultados`).
- Los 8 ficheros duplicados existen: ninguno. `grep` de los nombres borrados sobre
  `customer/`, `provider/`, `shared/`, `sales/`, `purchase/`, `catalog/`, `app/` y
  `test-support/` → sin resultados.
- Los caps siguen donde los escribe la columna, con sus valores previos y **sin igualar**
  (`PERCON` 50 en `customer/`, 100 en `provider/`).

## Desviaciones

1. **`git rm` dejó las eliminaciones en el índice.** El worker borró los 15 ficheros con
   `git rm`, que además los *stagea*. El resto de los cambios está sin stagear. No se corrigió
   porque `git reset` es una operación de estado que exige autorización explícita del usuario
   (AGENTS.md §9). Nada está commiteado.
2. **Visibilidad de los caps de contacto.** `TEL1_MAX`/`EMAIL_MAX`/`PERCON_MAX` pasaron de
   `private` a package-private en los dos `ContactMapper` de módulo: los tests de módulo deben
   poder fijar el cap que el módulo posee. El cap sigue declarándose en el mapper (skill
   `truncation-policy` §3).
3. **`CAL2_MAX` → `CALL2_MAX` en `ProviderAddressMapper`.** El nombre viejo era una copia del
   de `customer/` (la columna del proveedor es `CALL2`). El renombrado no cambia el valor
   (100) ni el comportamiento; se hizo para no dejar la clase a medio migrar con un cap nuevo
   `CALL1_MAX` junto a un cap viejo `CAL2_MAX`.
4. **Sin wrapper por módulo.** Conforme al precedente de ADR-021 §2.3, no se creó ninguna clase
   delegadora de una línea: los mappers llaman directamente a `shared/`.
5. **`ContactMapper` (customer) conserva su nombre** sin prefijo, a diferencia de
   `ProviderContactMapper`. Es una inconsistencia de nombres preexistente, fuera del alcance de
   esta tarea.

## Next step

Ninguno para TASK-06. El trabajo queda sin commitear a la espera de autorización explícita del
usuario para `git commit` (AGENTS.md §9). Revisión nativa bajo RDD: ejecutar el STATUS
preflight cuando el usuario pida el commit y la entrega sea un candidato.
