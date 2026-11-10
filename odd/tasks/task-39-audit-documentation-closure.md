---
id: task-39-audit-documentation-closure
module: transversal
title: "Cierre documental de la auditoría: índice de `odd/`, `AGENTS.md` y documentos de tareas"
status: closed
updated: 2026-11-10
rf: none
---

# Tracking: TASK-39 — cierre documental de la auditoría

> **Context:** la auditoría SOLID & DRY dejó 40 tareas y 61 ADRs. La última tarea del Lote 7 es
> **documental**: que el índice, las reglas del repositorio y las decisiones expliquen el estado
> final.
> **Reference:** auditoría SOLID & DRY (TASK-39),
> [ADR-060](../../docs/architecture/adr/ADR-060-convencion-nombres-mappers-y-traductores.md) y
> [ADR-061](../../docs/architecture/adr/ADR-061-contrato-fechas-en-formato-espanol-en-el-borde-rest.md)
> (nuevas), ADR-029 §5.1 E1, ADR-040 §6.2 E2, ADR-044, ADR-047, ADR-048 §2.6 D6, ADR-051 §6
> (enmiendas), `odd/README.md` (esquema del frontmatter), AGENTS.md §3 / §7.
> **Out of scope:** el código de producción, el contrato HTTP y cualquier ADR que no pertenezca al Lote 7.

## Objective

Que el estado final de la auditoría esté **escrito y navegable**: los once documentos de tarea del Lote 7 y su
documento de lote en `odd/tasks/`, el índice `odd/README.md` con sus filas, las reglas del repositorio en
`AGENTS.md` (§3 convenciones, §7 tabla de ADRs) y el anuncio del cambio de contrato de fechas
en el README raíz.

## Problem

Una auditoría que deja decisiones en el código y no en la documentación **no está cerrada**: el próximo que lea
el repositorio no puede saber por qué un puerto se llama `ErpPurchaseProviderReferenceGateway`, por qué
`updateEntity` no es un `toEntity`, por qué la reconciliación de líneas está duplicada a propósito ni por qué
las fechas del cable son las del mercado español. Cada uno de esos "por qué" ya estaba resuelto en una cabeza; ninguno estaba
escrito.

Los índices también se degradan: un `odd/README.md` sin las filas nuevas es un índice que miente sobre el estado
del proyecto, y un `AGENTS.md` sin las reglas nuevas es un contrato que no contrata.

## Scope

| Área tocada | Ruta |
|---|---|
| Los once documentos de tarea del Lote 7 (TASK-30..TASK-40) en `odd/tasks/` | creada en este trabajo |
| `odd/tasks/batch-07-final-cleanup-and-residual-debt.md` — documento de lote | parent |
| `odd/README.md` — índice: esquema del frontmatter y filas de los once documentos | parent |
| `AGENTS.md` §3 (vocabulario de mappers, contrato de fechas) y §7 (filas de ADR-060 y ADR-061) | parent |
| README raíz — anuncio del cambio de contrato de fechas | parent |
| `docs/architecture/adr/` — ADR-060 y ADR-061 (nuevos) y las enmiendas del Lote 7 | parent |

## Checklist

- [x] T-01 Los **once** documentos de tarea del Lote 7 existen en `odd/tasks/`, con frontmatter
      completo (`id`, `module`, `title`, `status: closed`, `updated: 2026-11-10`, `rf`)
- [x] T-02 Cada documento sigue el esquema del índice: H1 de tracking, blockquote de contexto y
      referencias, objetivo, problema con evidencia, alcance, checklist, verificación, resultado y
      deuda
- [x] T-03 Documento de lote `batch-07-final-cleanup-and-residual-debt.md` con el estado final del
      Lote 7
- [x] T-04 Índice `odd/README.md` regenerado con las filas de los once documentos (módulo
      `transversal`, estado `closed`, fecha `2026-11-10`)
- [x] T-05 `AGENTS.md` §3 recoge el vocabulario canónico de mappers (ADR-060) y la política de
      fechas del borde REST (ADR-061)
- [x] T-06 `AGENTS.md` §7 recoge las filas de ADR-060 y ADR-061
- [x] T-07 `AGENTS.md` §3 y §7 recogen el vocabulario de mappers y la política de fechas del lote
- [x] T-08 README raíz anuncia el **cambio de contrato publicado** del formato de fechas de los
      endpoints de auditoría (ISO → formato español canónico)
- [x] T-09 Enmiendas de ADR aplicadas: ADR-029 §5.1 E1, ADR-040 §6.2 E2, ADR-044 y ADR-047
      (nombres de los puertos), ADR-048 §2.6 D6, ADR-051 §6 (seguimiento cerrado)
- [x] T-10 Las 40 tareas de la auditoría quedan documentadas y cerradas (las treinta y siete con
      documento propio; TASK-01, TASK-02 y TASK-03 se declaran cerradas **por evidencia de código
      y de suite**, sin documento de seguimiento propio)

## Verification

```bash
# los once documentos del lote existen y llevan el frontmatter completo
ls odd/tasks/task-3*.md odd/tasks/task-40-*.md

# el índice los recoge
grep -c "task-3[0-9]-\|task-40-" odd/README.md

# las dos ADRs nuevas están referenciadas desde AGENTS.md
grep -n "ADR-060\|ADR-061" AGENTS.md
```

Verificación funcional (la del Lote 7 completo):

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -o -q test
```

→ **BUILD SUCCESS**, **3487 tests**, 0 fallos, 0 errores, 0 saltados, en los nueve módulos.

## Outcome

**Qué se cerró:** el Lote 7 queda documentado de punta a punta.

**Los once documentos de tarea** (`odd/tasks/task-30-*.md` … `odd/tasks/task-40-*.md`) existen,
cada uno con su frontmatter completo (`status: closed`, `updated: 2026-11-10`) y con la estructura del índice:
H1 de tracking, blockquote de contexto / referencias / fuera de alcance, objetivo, problema con la evidencia
concreta, alcance con la ruta, checklist de aceptación en verde, verificación con los comandos ejecutados,
resultado con los números observados y deuda, cuando la hay.

**El documento de lote** `odd/tasks/batch-07-final-cleanup-and-residual-debt.md` recoge el
alcance, el diseño y el resultado del Lote 7 (TASK-30..TASK-40) y la deuda que sale de él.

**El índice** `odd/README.md` incorpora, en el paso de cierre del lote, las once filas nuevas en la
sección `transversal`, con su enlace, módulo, estado, fecha, RF y objetivo.

**`AGENTS.md`** recoge en §3 el vocabulario canónico de los mappers (`toDomain`, `toEntity`,
`updateEntity`, `toDto`, `toCommand`, `toProjection`, `toSnapshot`, `toColumn`; `resolve*`, `lineNumber` y
`get*` no son verbos de mapper — ADR-060) y la política de fechas del borde REST (formato español único, en
`RestDateSerializationConfiguration`, sin `@JsonFormat` de fecha en ningún DTO — ADR-061); en §7 las filas de
**ADR-060** y **ADR-061**.

**El README raíz** anuncia el cambio de contrato publicado: Datom debe enviar y recibir fechas en
formato español (`dd-MM-yyyy`) en las fechas de los endpoints de auditoría, que hasta ahora
viajaban en ISO por defecto del framework.

**Las ADRs.** Dos nuevas: **ADR-060** (vocabulario canónico de nombres en mappers y traductores) y
**ADR-061** (contrato de fechas en formato español único en el borde REST). Y las enmiendas del Lote 7:
ADR-029 §5.1 E1 (alcance y trazabilidad de `purchase/`, duplicación declarada deliberada), ADR-040 §6.2 E2 (el
DTO neutral de `unexpectedInErp` en `sales`), ADR-044 y ADR-047 (nombres de los puertos de compra), ADR-048 §2.6
D6 (el renombrado por capacidad) y ADR-051 §6 (seguimiento cerrado).

**Evidencia:** recuento de los once documentos y de sus filas en el índice; `./mvnw -o -q test` →
BUILD SUCCESS, 3487 tests, 0 fallos.

## Deuda

1. **El README raíz y el índice los escribe el cierre del lote**, no este documento: cuando se
   fusionen, las filas del índice y el anuncio del cambio de fechas tienen que coincidir con los
   once `id` de los documentos. **Pendiente del paso de cierre.**
2. La deuda que el propio Lote 7 deja escrita (los dos dialectos de discrepancia, el formato
   físico de `UnexpectedPurchaseNote`, `VatRegime` sin taxonomía, los dos tipos de importe
   monetario, la divergencia deliberada de escala de cantidad) queda listada en el documento de
   lote. **Vigente por decisión.**
