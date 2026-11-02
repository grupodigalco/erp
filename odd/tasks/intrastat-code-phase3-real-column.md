---
id: intrastat-code-phase3-real-column
module: transversal
title: "Narrow the Intrastat heading invariant to the real Wingest column"
status: deferred
updated: 2026-11-02
rf: none
---

# Narrow the Intrastat heading invariant to the real Wingest column

> Deferred by the owner on 2026-11-02. Blocked on the physical schema of the
> target column in the live Wingest database. See
> [`intrastat-code-unification`](intrastat-code-unification.md) (ADR-030 §4).

## Goal

`shared/domain/valueobjects/fiscal/IntrastatCode` currently accepts a
**provisional** union of the two former modules' sets — uppercase ASCII
alphanumeric, 1 to 12 characters, at least one digit, plus the `'1'` / `'2'`
sentinels. Once the real column is known, the accepted set must be narrowed to
the real shape and the `MAX_LENGTH = 12` ceiling must be replaced by the
verified one.

## Why it is deferred

The repository carries **no DDL for the external Wingest ERP**. Every column
length the bridge knows comes from a JPA annotation — i.e. from the bridge's
belief, not from the ERP's truth:

- `odd/tasks/sales-note-albfacli-entity.md:106` — *"El DDL de `albfacli` no está en este repo."*
- `odd/tasks/sales-note-albfacli-entity.md:113` — *"columnas sin verificar… procede del mapa de columnas acordado, no de un DDL verificado"*.
- `odd/tasks/sales-note-wingest-gateway.md:45` — *"Tablas `albfacca` / `albfacli` | **sin DDL real verificado**"*.
- `ADR-029:141` — *"El DDL físico real de `newcontador` y de `albfacli` no está en el repositorio"*.

Narrowing a customs invariant from a guess would be worse than carrying the
guess explicitly: a heading rejected by the bridge is a line that cannot be
invoiced.

## The two open questions

**Q1 — `articulo.EANCONTEN`.** Declared `@Column(name = "EANCONTEN", length = 13,
nullable = false)`. The name reads *"EAN de contenedor"* and an 8-digit heading
does not fill a 13-character column. Two mutually exclusive hypotheses:

- (A) a `char(13)` with padding — the 5 spare characters are filler and the
  bridge's use of the column as the customs slot is correct;
- (B) a native 13-digit container EAN — **the bridge is writing into a foreign
  business column** and every consumer of that column sees 8-digit garbage.

**Q2 — `albfacli.COMENTAR`.** Declared `varchar(MAX)` (JPA `length =
1048576`). It is a **free-text** column reused as the customs slot, and the
≤ 12 ceiling was documented as provisional in the design docs. Whether
`albfacli` has an unmapped customs column is unknown: the 35-column map in
`odd/tasks/sales-note-albfacli-entity.md` is explicitly not a verified DDL.

## Scope (when unblocked)

- Query the live database for the real columns and lengths.
- Narrow `IntrastatCode.isAccepted(...)` to the verified shape.
- Replace `MAX_LENGTH = 12` with the verified ceiling, or remove it.
- Drop the *provisional* label in `docs/design/sales/sales-note-domain-design.md`,
  `docs/design/sales/sales-note-aggregate-root-spec.md` and ADR-030 §2.4.
- If Q1 turns out to be hypothesis (B): change the physical slot, which is a
  **new** decision with its own ADR and a data-migration concern for the rows
  already written.
- If `albfacli` has a real customs column: stop overloading `COMENTAR` — a short
  free text such as `"PEDIDO 12"` currently normalises to an accepted heading.
  That risk is pre-existing, not introduced by ADR-030.

## Evidence to gather

```sql
SELECT TABLE_NAME, COLUMN_NAME, DATA_TYPE, CHARACTER_MAXIMUM_LENGTH, IS_NULLABLE
FROM INFORMATION_SCHEMA.COLUMNS
WHERE (TABLE_NAME = 'articulo'
       AND (COLUMN_NAME LIKE '%INTRAS%' OR COLUMN_NAME LIKE '%CLASFISC%'
            OR COLUMN_NAME LIKE '%ARANCEL%' OR COLUMN_NAME = 'EANCONTEN'))
   OR (TABLE_NAME = 'albfacli'
       AND (COLUMN_NAME LIKE '%INTRAS%' OR COLUMN_NAME LIKE '%CLASFISC%'
            OR COLUMN_NAME LIKE '%ARANCEL%' OR COLUMN_NAME LIKE '%TARIF%'
            OR COLUMN_NAME = 'COMENTAR'));
```

Plus a functional probe that settles Q1 vs (A)/(B): read the existing
`articulo` rows and look at the distribution of `EANCONTEN` — 8-digit values
(padded) point to hypothesis (A); 13-digit values point to hypothesis (B).

Plus a question to the Wingest schema owner: what does `articulo.EANCONTEN`
natively mean, and does `albfacli` carry a customs column that the bridge has
not mapped?

## Acceptance criteria

- [ ] The physical column, type and length of the customs slot are evidenced
      from the live database, not from an annotation.
- [ ] `IntrastatCode`'s accepted set matches the verified shape exactly.
- [ ] No *provisional* label remains on the ceiling in the design docs or in
      ADR-030.
- [ ] The behaviour deltas recorded in ADR-030 §3.2 are either confirmed
      intentional or reverted.
- [ ] `./mvnw -pl shared,catalog,sales test` is green.

## Checks

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
./mvnw -pl shared,catalog,sales test
```
