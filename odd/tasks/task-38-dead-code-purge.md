---
id: task-38-dead-code-purge
module: transversal
title: "Purga de imports, miembros y código muerto residual en los nueve módulos"
status: closed
updated: 2026-11-10
rf: none
---

# Tracking: TASK-38 — purga de código muerto residual en los nueve módulos

> **Context:** después de siete lotes de auditoría, el repositorio acumuló imports sin uso,
> miembros muertos y clases sin consumidor: el residuo que ninguna tarea anterior había tocado.
> **Reference:** auditoría SOLID & DRY (TASK-38),
> [ADR-060](../../docs/architecture/adr/ADR-060-convencion-nombres-mappers-y-traductores.md)
> §2.5 D5 (un método que no es un mapper conserva su nombre), AGENTS.md §3 (sin Lombok, sin
> Javadoc), skills `clean-architecture` y `tdd-strict`.
> **Out of scope:** la reubicación de repositorios, el renombrado de clases o métodos que **sí**
> tienen consumidores, y cualquier cambio de comportamiento.

## Objective

Que el repositorio no arrastre **código muerto**: imports que no se usan, miembros sin punto de llamada y clases
sin consumidor. En concreto: purgar los residuos de los nueve módulos y dejar constancia de lo que se encontró,
incluida la comprobación de que **no** queda ninguna clase muerta ni ninguna constante pública sin uso.

## Problem

El barrido tenía tres capas, cada una con un riesgo distinto:

1. **Imports sin uso** — riesgo nulo, pero ensucian el diff y sugieren dependencias que no existen.
2. **Miembros muertos** — riesgo medio: un método `static` de un *facade* de mapper que ya no
   delega en nadie es exactamente el residuo que deja una secuencia de refactors.
3. **Clases sin consumidor** — riesgo alto: una interfaz de puerto vacía puede parecer "muerto" y
   sin embargo estar **cargando** una regla de arquitectura que un guard del build verifica.

El tercer punto es el que obliga a no borrar a ciegas: el barrido tiene que distinguir "clase sin consumidor" de
"clase cuya ausencia rompe el build".

## Scope

| Área tocada | Ruta |
|---|---|
| Imports sin uso en producción y en tests de los nueve módulos | delegada directa |
| `customer/…/mapper/ColumnResolvers.java` — seis miembros muertos retirados | delegada directa |
| `provider/…/mapper/ProviderColumnResolvers.java` — un miembro muerto retirado | delegada directa |
| Dos helpers privados de test sin uso | delegada directa |
| `customer/src/test/…/entity/CustomerEntityMappingIT.java` — comentario obsoleto actualizado | delegada directa |
| `sales/invoice/application/ports/ErpSalesInvoiceGateway.java` | **restaurada** (ver Outcome) |
| `shared/infrastructure/erp/wingest/` — traductores canónicos | sin cambio (verificado) |

## Checklist

- [x] T-01 Barrido de **imports sin uso** en producción y en tests de los nueve módulos:
      **19 imports** retirados
- [x] T-02 Retirados los **seis** miembros muertos de
      `customer/…/mapper/ColumnResolvers.java`: `resolveTipcli`, `resolveTipivacli`,
      `resolveTaxInvestment` (la copia del predicado), `resolveGroupCode`, `resolveVatRegime` y
      `resolveWithholdings`
- [x] T-03 Retirado `provider/…/mapper/ProviderColumnResolvers.resolveCif`, sin consumidor
- [x] T-04 Retirados **dos** helpers privados de test sin uso
- [x] T-05 Barrido de **clases muertas**: **0** clases sin consumidor
- [x] T-06 Barrido de **constantes públicas sin uso**: **0** constantes `public static final`
      sin uso en todo el repositorio
- [x] T-07 Verificado que `ErpSalesInvoiceGateway` es **load-bearing**: borrarla rompe el build
- [x] T-08 Actualizado el comentario obsoleto de `CustomerEntityMappingIT`, que citaba
      `ColumnResolvers.resolveTipivacli` y `ColumnResolvers.resolveCoddiv`
- [x] T-09 `./mvnw test` en verde en los nueve módulos

## Verification

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -o -q test
```

→ **BUILD SUCCESS**, **3487 tests**, 0 fallos, 0 errores, 0 saltados, en los nueve módulos (`test-support` 73,
`shared` 1142, `customer` 512, `provider` 482, `catalog` 156, `sales` 822, `purchase` 202, `app` 98).

Comprobaciones de forma:

```bash
# el comentario obsoleto ya no cita un método inexistente
grep -rn "resolveTipivacli\|resolveCoddiv" --include="*.java" customer/src/test
# → sin resultados

# la clase load-bearing sigue en su sitio
ls sales/src/main/java/com/digalco/erp/sales/invoice/application/ports/
# → ErpSalesInvoiceGateway.java
```

## Outcome

**Qué se cerró:** el repositorio no arrastra imports sin uso, ni miembros muertos, ni clases
muertas, ni constantes públicas sin usar.

| Categoría | Resultado |
|---|---|
| Imports sin uso (producción y test) | **19** retirados |
| Miembros muertos | **9** retirados (6 en `customer/…/ColumnResolvers.java`, 1 en `provider/…/ProviderColumnResolvers.java`, 2 helpers privados de test) |
| Clases muertas | **0** |
| Constantes públicas sin uso | **0** (barrido de todo `public static final` del repositorio) |

En `customer/…/mapper/ColumnResolvers.java` quedaron vivos exactamente dos overloads:
`toColumn(CustomerIdentification)` (que delega en `CifColumnTranslator`) y `toColumn(Currency)` (que delega en
`OthersMapper`), además de la constante `CIF_MAX`. Los seis miembros retirados eran `resolveTipcli`,
`resolveTipivacli`, `resolveTaxInvestment` (la copia del predicado), `resolveGroupCode`, `resolveVatRegime` y
`resolveWithholdings`. En `provider/…/mapper/ProviderColumnResolvers.java` quedó sólo la constante `CIF_MAX`.

**El falso positivo que casi se cuela.** `sales/invoice/application/ports/ErpSalesInvoiceGateway.java`
parecía una clase muerta: ningún módulo la consume. Al borrarla, **el build rompe**, porque
`sales/src/test/java/com/digalco/erp/sales/architecture/ApplicationLayerDependencyTest.java` afirma que *cada
subdominio de `sales` expone sus puertos ERP* (`every_sales_subdomain_exposes_erp_gateway_ports`): el subdominio
`invoice` se quedaría sin `application/ports/`. La clase se restauró. Es el recordatorio de que "sin consumidor"
no es lo mismo que "sin función": una interfaz de puerto puede estar cargando una **regla de arquitectura**, no
una funcionalidad.

También se actualizó un comentario obsoleto en
`customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/entity/CustomerEntityMappingIT.java`,
que citaba `ColumnResolvers.resolveTipivacli` y `ColumnResolvers.resolveCoddiv` — métodos que ya no existen.

**Evidencia:** `./mvnw -o -q test` → BUILD SUCCESS, 3487 tests, 0 fallos.

## Deuda

1. **La purga no está automatizada.** No hay un guard de imports sin uso ni de miembros muertos: el
   barrido es manual y se ensucia de nuevo con el tiempo. **Sigue vigente.**
2. **`ErpSalesInvoiceGateway` sigue sin consumidor funcional**, sólo sostenida por una regla de
   arquitectura. Es la señal de que el subdominio `invoice` de `sales` todavía no tiene
   funcionalidad propia: no es deuda de este lote, pero es un resto del modelo. **Sigue vigente.**
