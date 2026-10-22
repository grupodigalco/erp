---
id: provider-entity-others-fields-srp
module: provider
title: "ProviderEntityOthersFields — SRP audit (Tarea 4 SOLID-DRY)"
status: closed
updated: 2026-10-15
rf: RF-5
---

# ProviderEntityOthersFields — SRP audit (Tarea 4 SOLID-DRY)

## Goal

Run the same SRP audit that customer applied in
`customer-entity-others-fields-payment-srp.md` (which closed by moving
4 payment-shape columns — `CODDIV`, `ENTPAG`, `NOPAGINI1`,
`NOPAGFIN1` — from `CustomerEntityOthersFields` to
`CustomerEntityPaymentMethod`) against
`ProviderEntityOthersFields` (22 columns) in the provider module.

The audit asks: which columns belong in concept to a different
`@Embeddable` (e.g. `ProviderEntityPaymentMethod`,
`ProviderEntityAddress`, `ProviderEntityStatus`)? Move the ones whose
home is unambiguous; document the ones that pre-date the audit and
should be deferred.

## Observation (the audit found nothing to move)

`ProviderEntityOthersFields` is **already in the post-audit shape.**
The provider module was authored after the customer SRP audit closed
(commits `8d8a1a2`–`e1c87a0`), so the SRP discipline was inherited.
Specifically:

```text
$ grep -l 'CODDIV\|ENTPAG\|nopagini1\|nopagfin1' \
      provider/src/main/java/.../entity/

provider/src/main/java/.../entity/ProviderEntityPaymentMethod.java
  (no longer in ProviderEntityOthersFields)
```

- `CODDIV` lives in `ProviderEntityPaymentMethod.coddiv`.
- `ENTPAG` lives in `ProviderEntityPaymentMethod.entpag`.
- `NOPAGINI1` and `NOPAGFIN1` do not exist in the provider DDL at
  all (they are columns of the `clientes` table in Wingest, not
  `proveedo`).

`ProviderCurrencyColumnTranslator` is the sole place that translates
the `Currency` ↔ `CODDIV` mapping; the root mapper
(`ProviderEntityMapper.toDomain`) is the sole place that reads
`CODDIV` from `paymentMethod` and passes the resolved `Currency` into
`ProviderCommercialMapper.toDomain(...)` — exactly the SRP discipline
the customer audit established (single source of truth, no
`if/else` chains inlined in the read path).

## Audit checklist

| # | Check | Observed | Outcome |
|---|-------|----------|---------|
| 1 | `CODDIV` lives in `ProviderEntityPaymentMethod` (not others) | yes — `entity/payment/ProviderEntityPaymentMethod.java:44` (`@Column(name = "CODDIV", nullable = false, length = 3)`) | ✅ already aligned |
| 2 | `ENTPAG` lives in `ProviderEntityPaymentMethod` (not others) | yes — `entity/payment/ProviderEntityPaymentMethod.java:37` (`@Column(name = "ENTPAG", nullable = false, precision = 3, scale = 0)`) | ✅ already aligned |
| 3 | `nopagini1` / `nopagfin1` exist anywhere | not in the DDL — these columns are customer-only | ✅ N/A |
| 4 | `Currency ↔ wingestCode` mapping has exactly one source of truth | `ProviderCurrencyColumnTranslator` (one file, two methods: `toColumn(Currency)` + `toDomain(String)`) | ✅ |
| 5 | No `if/else` chain inlined in `ProviderEntityMapper` for the coddiv mapping | yes — only calls `ProviderCurrencyColumnTranslator.toDomain(...)` and `ProviderCurrencyColumnTranslator.toColumn(currency)` is reached only through `ProviderPaymentMethodMapper.toEntity(...)` | ✅ |
| 6 | `ProviderCommercialMapper.toDomain` signature is `(commercial, currency)` | yes — receives `Currency` as a caller parameter; does not read `getPaymentMethod().getCoddiv()` | ✅ |
| 7 | `ProviderEntityMapper.toDomain` is the only place that crosses the embeddable boundary for coddiv | yes — line 42–43 reads `entity.getPaymentMethod().getCoddiv()` and dispatches the `Currency` to `ProviderCommercialMapper.toDomain(...)` | ✅ |
| 8 | `ProviderOthersMapper.toEntity` writes only the truly "others" projection (timestamps + active + notes) — no payment-shape columns leaked | writes: `ts`, `comts`, `bloquear`, `obs` (4 of 22) | ✅ |
| 9 | `numpag`/`pripag`/`diapag1`/`diapag2` live in `ProviderEntityPaymentMethod` | yes — all 7 columns of the embeddable are payment-shaped | ✅ |

### What `ProviderEntityOthersFields` actually contains (22 columns)

For transparency, the audit enumerates the 22 columns and their
categorisation (none of which triggered a move in this tanda):

| Column | DDL type | Conceptual group | Currently used by the bridge? |
|--------|----------|------------------|-------------------------------|
| `OBS` | varchar(1048576) | Free-text notes → maps to `Provider.notes()` | yes (`ProviderOthersMapper.resolveNotes`) |
| `AVISO` | varchar(1048576) | Free-text warning | no — default `""`, native Wingest UI |
| `PAGWEB` | varchar(100) | URL (www.foo.com) | no — native |
| `CODIDI` | varchar(3) | Language code (ISO 639-3?) | no — native |
| `CUECON` | varchar(15) | Bank account (concatenated) | no — native |
| `CUECONSER` | varchar(15) | Bank account serial | no — native |
| `ACC` | varchar(15) | Acreedor? (unclear from name) | no — native |
| `CODEAN` | varchar(13) | EAN-13 | no — native |
| `CONDENTR` | varchar(4) | Delivery condition code | no — native |
| `HORARIOENT` | varchar(50) | Delivery hours (free text) | no — native |
| `DESOPE` | varchar(200) | Operation description | no — native |
| `BLOQUEAR` | bit | Block flag → `!Provider.active()` | yes (`ProviderOthersMapper.toEntity`) |
| `NOCONTAB` | bit | No-accounting flag | no — native |
| `OBSOLETO` | bit | Obsolete flag | no — native |
| `DUAREL` | bit | Duration-real flag | no — native |
| `IPNR` | bit | IPNR flag (Spanish tax-withholding concept) | no — native |
| `SCRAP` | bit | Scrap flag | no — native |
| `PRORRATA` | bit | Pro-rata flag | no — native |
| `MINCOMPRA` | decimal(18,6) | Minimum purchase amount | no — native |
| `CODPROFIS` | decimal(18,0) | Professional tax code | no — native |
| `TS` | datetime | Audit timestamp | yes (every UPSERT, stamping pattern) |
| `COMTS` | datetime | Audit timestamp (`@UpdateTimestamp`) | yes (every UPSERT, stamping pattern) |

Bridge writes 4 of 22: `TS`, `COMTS`, `BLOQUEAR`, `OBS`. Same ratio as
customer's 24-remaining-fields bin (4 of 24 by design — the customer
precedent kept them in `Others` after the audit).

The other 18 fields are operational data of the native Wingest client
(admin tool, direct SQL) that the bridge does not own. Mirrors the
customer precedent: customer's post-audit `CustomerEntityOthersFields`
still carries 24 fields, of which the bridge writes 4 (`OBS`,
`BLOQUEAR`, `TS`, `COMTS`-equivalent; the rest are native-only).

## Why the deeper decomposition is deferred

The 22 fields could be further decomposed into:

- `ProviderEntityAudit` (TS, COMTS) — minor (2 fields, both used by
  the bridge; same shape as customer's `OBS`/`TS` pair).
- `ProviderEntityStatus` (BLOQUEAR, NOCONTAB, OBSOLETO, IPNR, SCRAP,
  PRORRATA, DUAREL) — operational flags governed by native Wingest
  admin; not driven by `Provider`.
- `ProviderEntityBanking` (CUECON, CUECONSER) — bank-account
  projection; not modelled in `domain/`.
- A "delivery conditions" cluster (CONDENTR, HORARIOENT, DESOPE) —
  could fold into `ProviderEntityAddress` but the bridge never writes
  them, so the move is documentation-only.

None of those moves carry domain value today: the bridge does not own
the data, the VOs do not exist, and the existing `register*` /
`@Embeddable` machinery would need new VOs the domain does not need.
Customer chose the same conservative line ("Out of scope: dividing
the remaining 24 columns into further embeddables (Region 4, Region
8, Region 14, etc.). That decomposition is deferred.").

Escalating to a deeper move would mean Outcome C (escalate to a new
tanda). The trigger is the same as customer's: a new `domain/` VO
appears that maps to one of those field clusters. Today none does.

## Outcome

**A — no movement required.** The provider already applies the SRP
discipline that customer landed on. The 4 fields bridge-touches
(`OBS`, `BLOQUEAR`, `TS`, `COMTS`) are conceptually consistent with
the customer precedent ("free-text notes + supplier-status binary +
audit timestamps"). The remaining 18 columns are out of bridge scope.

**`ProviderCurrencyColumnTranslator` is the canonical
`Currency ↔ wingestCode` source of truth**, mirroring
`CurrencyColumnTranslator` in customer.

`ProviderEntityMapper.toDomain` orchestrates the cross-embeddable
read of `paymentMethod.coddiv → commercial.currency` — mirroring
`CustomerEntityMapper` after T14..T17 of the customer audit. No
copy-paste anywhere else.

## Tasks

- [x] **T1** Audit — listed 22 columns, identified conceptual
       groupings, confirmed `CODDIV` / `ENTPAG` / `numpag` already
       live in `ProviderEntityPaymentMethod`.
- [x] **T2** Audit — confirmed `ProviderCurrencyColumnTranslator` is
       the unique source of truth for the `Currency ↔ CODDIV` mapping.
- [x] **T3** Audit — confirmed `ProviderEntityMapper.toDomain` is the
       sole place that crosses the embeddable boundary for `coddiv`.
- [x] **T4** `./mvnw -pl provider test` — green (503 tests, 0
       failures, BUILD SUCCESS).
- [x] **T5** Documentation commit (this file only; no production
       change). User owns commit decision.

## Acceptance criteria

- [x] `ProviderEntityPaymentMethod` declares `CODDIV` and `ENTPAG`
      with the same JPA annotations as customer.
- [x] `ProviderEntityOthersFields` does NOT declare `CODDIV` or
      `ENTPAG`.
- [x] `ProviderCurrencyColumnTranslator` is the unique place that
      knows the `Currency ↔ wingestCode` mapping.
- [x] `ProviderCommercialMapper.toDomain(commercial, currency)` does
      NOT read `getPaymentMethod().getCoddiv()` itself — the
      root mapper does.
- [x] `ProviderOthersMapper.toEntity` writes only `TS`, `COMTS`,
      `BLOQUEAR`, `OBS`. No payment-shape leak.
- [x] `./mvnw -pl provider test` green (no production change → same
      count).
- [x] No state-changing git operations performed (user owns commits).

## Relevant Files (audit-only — no edits)

- `provider/src/main/java/.../entity/ProviderEntityOthersFields.java` —
  audited, 22 fields, 4 written by bridge.
- `provider/src/main/java/.../entity/ProviderEntityPaymentMethod.java` —
  audited, 7 fields, all payment-shaped (FORPAG, DIAPAG1, DIAPAG2,
  PRIPAG, ENTPAG, NUMPAG, CODDIV).
- `provider/src/main/java/.../mapper/payment/ProviderPaymentMethodMapper.java` —
  audited, writes 6 of the 7 payment fields + `CODDIV` via
  `ProviderCurrencyColumnTranslator.toColumn(currency)`.
- `provider/src/main/java/.../mapper/payment/ProviderCurrencyColumnTranslator.java` —
  audited, sole source of truth for `Currency ↔ CODDIV`.
- `provider/src/main/java/.../mapper/ProviderEntityMapper.java` —
  audited, sole orchestrator that crosses the `paymentMethod`
  ↔ `commercial` embeddable boundary.
- `provider/src/main/java/.../mapper/others/ProviderOthersMapper.java` —
  audited, writes timestamps + BLOQUEAR + OBS only.
- `provider/src/test/java/.../mapper/payment/ProviderCurrencyColumnTranslatorTest.java` —
  audited, exists, verifies both `toColumn` and `toDomain` directions.
- `customer/.../customer-entity-others-fields-payment-srp.md` —
  reference precedent.

## Status

`completed` — audit concluded that the provider is already in the
post-audit shape. Zero production changes; documentation commit only.
