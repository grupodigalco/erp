---
id: truncation-policy-mssql-reframe
module: transversal
title: "Reencuadrar la §6 de truncation-policy según SQL Server real (ADR-019)"
status: draft
updated: 2026-10-21
rf: none
---

# Feature: reencuadre de skills/truncation-policy §6 al comportamiento real de SQL Server

## Objetivo

Reencuadrar la §6 de la skill `truncation-policy` ("Policy de truncado: el
cap vive en el mapper, no en el dominio"), cuya premisa actual es **falsa**
desde que los tests de integración corren contra SQL Server real (ADR-019).

## Problema

La §6 de `skills/truncation-policy/SKILL.md` razona sobre el motor de test
actual, y su conclusión depende de una premisa que ya no se cumple:

> *"...H2 does not enforce `@Column(length=N)`, which is why you cannot assert
> the DDL error..."*

Esa premisa era cierta cuando los tests de integración corrían contra **H2
en memoria** con `MODE=MSSQLServer`. Desde ADR-019, los `*IT` de `shared/`,
`provider/` y `customer/` corren contra un **SQL Server real** en Docker. Y
SQL Server **sí** hace cumplir `@Column(length=N)`: una cadena más larga que
la columna produce un error de truncado del servidor, no un INSERT silencioso.

Consecuencia: el *argumento* de la §6 (por qué no se puede asertar el error de
DDL, y por qué la garantía real es "el campo truncado no se persiste y la
operación devuelve `Result.Error` con `countCustomerRows == 0`") ya no está
apoyado en su premisa. **La recomendación de fondo sigue siendo correcta** —
de hecho, con motor real se **refuerza**: ahora se puede asertar el error de
DDL directamente contra el servidor.

Además, la skill tiene dos anclas con la premisa antigua:

- `## Project Anchors` → `AGENTS.md §6.2 (MSSQL not yet in…)`: el título de
  §6.2 cambió a *"MSSQL: wired in tests, not yet in production"*, así que la
  cita literal está huérfana.
- `## Scoring` diagnóstico #6 → la tabla de la skill y el `grep` de
  verificación que la acompaña.

Y su `frontmatter` ya se corrigió (la descripción dice "auditing tests that
exercise long values against the SQL Server test container"), pero **el cuerpo
de la skill sigue argumentando sobre H2**.

## Por qué

Una skill es contexto operativo que el agente carga **antes** de decidir. Si
su razonamiento descansa en una premisa que el repositorio ya no cumple, el
agente razona con un motor que no existe y puede:

- recomendar asserts que el motor real no soporta (o al revés, descartar
  asserts que ahora sí son válidos);
- propagar la premisa a ADRs y documentos que se apoyen en la skill.

La premisa "H2 es el motor de test" ya no existe en el repo. Que quede
escrita en una skill es deuda activa, no documentación obsoleta inerte.

## Alcance

| Dentro | Fuera |
|---|---|
| Reescribir la §6 de `skills/truncation-policy/SKILL.md` apoyándose en el comportamiento real de SQL Server | Cambiar la política de truncado (ADR-009) — la política no se toca, cambia su encuadre |
| Actualizar las anclas a `AGENTS.md §6.2` (título nuevo) y añadir ADR-019 | Cambiar la §5 (cap constant location) o la §3 (round-trip vs derived) |
| Ajustar el diagnóstico #6 del `## Scoring` de esa skill y su `grep` de verificación | Cambiar `skills/tdd-strict` (ya actualizada en ADR-019) |
| Regenerar `.atl/skill-registry.md` si cambia el `frontmatter` | Cambios en `src/main` |

## Restricciones

- La **recomendación de fondo no se toca**: el cap sigue viviendo en el mapper,
  no en el dominio, y el comportamiento esperado de un campo round-trip que
  excede el límite del ERP sigue siendo `Result.Error` + verificación de que
  la fila no se persistió. Sólo cambia el *porqué*.
- **No asertar el DDL error por defecto**: asertarlo es ahora *posible*, pero
  acopla el test al motor y al mensaje del servidor. La skill debe distinguir
  qué es una garantía del **bridge** (portable, la que se aserta) de lo que es
  una garantía del **motor** (específica de SQL Server, no se aserta por
  defecto).
- `skills/truncation-policy` conserva su pass band **6/6** y su estructura
  (frontmatter, `## Core Principle`, `## Scoring`, secciones `### N.`,
  `## Project Anchors`).
- `.atl/skill-registry.md` es **auto-generado** (`.gitignore` lo excluye): se
  regenera con `gentle-ai skill-registry refresh --force` si cambia el
  `frontmatter`.

## Tareas

| ID | Task | Estado |
|----|------|--------|
| T1 | Reescribir la §6 de `truncation-policy`: premise → comportamiento real de SQL Server (truncado del servidor vs. garantía portable del bridge) | ⬜ |
| T2 | Actualizar el ancla a `AGENTS.md §6.2` con el título vigente y añadir ADR-019 al `## Project Anchors` | ⬜ |
| T3 | Revisar el diagnóstico #6 del `## Scoring` y su `grep` de verificación: ¿sigue siendo cierto con motor real? | ⬜ |
| T4 | Regenerar `.atl/skill-registry.md` si el `frontmatter` cambió | ⬜ |
| T5 | Verificar el encuadre con `sdd-verify` contra el spec de la skill (`skill_truncation_policy`) | ⬜ |

## Criterios de aceptación

- [ ] La §6 no afirma que el motor de test es H2 ni que SQL Server no hace
      cumplir `@Column(length=N)`.
- [ ] La §6 distingue explícitamente la garantía portable del bridge (la que
      se aserta) de la garantía específica del motor (la que no).
- [ ] El `## Project Anchors` cita `AGENTS.md §6.2` con su título vigente y
      enlaza ADR-019.
- [ ] El pass band sigue siendo **6/6** y la estructura de la skill intacta.
- [ ] `grep -rn "H2" skills/` no devuelve ninguna afirmación falsa.

## Progreso

- [x] Deuda detectada y registrada durante la ejecución de ADR-019 (T7).
- [x] Premisa falsa confirmada: los `*IT` corren contra SQL Server real desde
      ADR-019 (verificado con `MssqlRuntimeIT`).
- [ ] T1–T5 pendientes.

## Próximo paso

T1: reescribir la §6 de `skills/truncation-policy/SKILL.md` con el encuadre
correcto, y cerrar T2–T5 en la misma tarea (son el mismo fichero y su
registro).
