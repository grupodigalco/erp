---
id: customer-entity-mapper-facade-symmetric-and-srp
module: customer
title: "CustomerEntityMapper — facade alignment and SRP cleanup (Tarea 4 SOLID-DRY)"
status: closed
updated: 2026-10-05
rf: RF-4
---

# CustomerEntityMapper — facade alignment and SRP cleanup (Tarea 4 SOLID-DRY)

## Goal

Apply two SOLID-DRY cleanups to `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/CustomerEntityMapper.java`:

1. **Naming symmetry**: rename the facade's `applyXxx` family to `toEntityXxx` so it matches the convention used by the sub-mappers (`IdentificationMapper.toEntity`, `CommercialMapper.toEntity`, etc.).
2. **SRP — single-responsorship**: extract the 9 static `resolveXxx(...)` helpers out of the facade into a new package-private utility class `ColumnResolvers`, leaving the facade focused exclusively on the `toEntity` / `toDomain` delegation.

Pure refactor: no behaviour change. The existing test suite is the safety net.

## Why

- The sub-mapper convention (`IdentificationMapper.toEntity`, `AddressMapper.toEntity`, etc.) already exposes `toEntity` / `toDomain` directly. The facade's `applyXxx` family is the asymmetric survivor from an earlier phase — fixing it removes the only inconsistency.
- The facade has accumulated **two** responsibilities: (a) orchestrate `toEntity` / `toDomain` calls and (b) re-export 9 column-resolver helpers used elsewhere. Mixing them makes the facade's surface hard to scan and conflates orchestration with translation. Extracting the resolvers restores a clean separation: the facade orchestrates, the resolvers translate.
- `WingestCustomerGateway` consumes `resolveCif` and `resolveCountryCode` cross-package; these must remain public. The other 7 resolvers have no callers outside the facade today but are non-trivial translation helpers worth keeping discoverable.

## Scope

### In scope

- Rename 6 facade methods: `applyIdentification`, `applyCommercial`, `applyPaymentMethod`, `applyContact`, `applyAddress`, `applyOthersFields` → `toEntity*`.
- Create `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/ColumnResolvers.java` with the 9 resolvers + `CIF_MAX`.
- Public on `ColumnResolvers` (called cross-package from `WingestCustomerGateway`): `resolveCif`, `resolveCountryCode`, `CIF_MAX`.
- Package-private on `ColumnResolvers` (no callers outside `mapper/`): `resolveTipcli`, `resolveTipivacli`, `resolveTaxInvestment`, `resolveCoddiv`, `resolveGroupCode`, `resolveVatRegime`, `resolveWithholdings`.
- Update all callers in production code (`WingestCustomerGateway`) and tests (`CustomerEntityMapperTest`).
- Remove the now-unused translator imports from the facade.

### Out of scope

- Sub-mapper internals — no change.
- Test documentation comments (e.g. `CustomerEntityMappingIT` lines 79, 358; `CustomerEntityOthersFields` line 20) — stale but not misleading; out of scope.
- DRY removal of the **6 unused `resolveXxx` methods** — kept as part of the extraction per task scope ("extract, not remove"). Flagged for review at the bottom.
- Behaviour changes — none.

## Constraints

- Per AGENTS.md §3: utility classes in this repo follow `final class` + private constructor + `static` methods.
- Per AGENTS.md §10: no Lombok; explicit SLF4J only when logging; constructor injection; no `@Autowired`.
- Per `tdd-strict` skill: this is a refactor — no new failing tests required; the existing test suite IS the safety net. Verification = run `./mvnw -pl customer test` and observe BUILD SUCCESS with the same test count (531).

## Actionable checklist

- [x] **T1** — Baseline: `./mvnw -pl customer test` → 531 tests, 0 failures, BUILD SUCCESS.
- [x] **T2** — Write `ColumnResolvers.java` with the 9 resolvers + `CIF_MAX`, correct visibility.
- [x] **T3** — Rewrite `CustomerEntityMapper.java`: rename `apply*` → `toEntity*`, delete 9 resolvers + `CIF_MAX`, prune unused imports.
- [x] **T4** — Edit `WingestCustomerGateway.java`: `CustomerEntityMapper.resolveCif` / `resolveCountryCode` / `CIF_MAX` → `ColumnResolvers.*`; add import.
- [x] **T5** — Edit `CustomerEntityMapperTest.java`: 6 `apply*` → `toEntity*`; 8 `resolveCif` / 7 `resolveCountryCode` / 1 `resolveCoddiv` / 10 `CIF_MAX` → `ColumnResolvers.*`. Same package as `ColumnResolvers` — no import needed.
- [x] **T6** — Verify: `./mvnw -pl customer test` → 531 tests, 0 failures, BUILD SUCCESS.

## Verification evidence

- **Baseline (pre-refactor)**: `./mvnw -pl customer test` → `Tests run: 531, Failures: 0, Errors: 0, Skipped: 0` → BUILD SUCCESS.
- **Post-refactor**: same run → `Tests run: 531, Failures: 0, Errors: 0, Skipped: 0` → BUILD SUCCESS. Same count → no test dropped, no behaviour change.

> Note on the pre-existing `shared/` failures: `WingestPaymentMethodGatewayTest`, `WingestPostalCodeGatewayTest`, `SharedConfigurationSmokeTest` all reference obsolete reflection paths under `shared/src/main/java/.../infrastructure/external/wingest/...` (the `shared/` module was restructured to `infrastructure/erp/wingest/`). These failures exist on the working tree **before** the refactor and are **outside** the customer module. They are not caused by this task and are not blocking Tarea 4.

## Call-graph before / after

### Before

```text
WingestCustomerGateway.save                       ──┐
                                                    ├──> CustomerEntityMapper.resolveCif        (public)
WingestCustomerGateway.resolvePostalProjection    ──┤
                                                    ├──> CustomerEntityMapper.resolveCountryCode (public)
                                                    ├──> CustomerEntityMapper.CIF_MAX            (public)
                                                    └──> CustomerEntityMapper.toEntity           (delegates to applyXxx)

CustomerEntityMapper (facade)                     ──┐
  ├─ toEntity / toDomain                                    ─> SubMappers.toEntity / .toDomain
  ├─ applyIdentification / applyCommercial / applyPaymentMethod / applyContact / applyAddress / applyOthersFields
  ├─ resolveCif / resolveCountryCode                         ─> public, called by gateway
  └─ resolveTipcli / resolveTipivacli / resolveTaxInvestment
     resolveCoddiv / resolveGroupCode / resolveVatRegime
     resolveWithholdings                                       ─> 7 unused, package-private
```

### After

```text
WingestCustomerGateway.save                       ──┐
                                                    ├──> ColumnResolvers.resolveCif          (public)
WingestCustomerGateway.resolvePostalProjection    ──┤
                                                    ├──> ColumnResolvers.resolveCountryCode (public)
                                                    ├──> ColumnResolvers.CIF_MAX            (public)
                                                    └──> CustomerEntityMapper.toEntity      (delegates to toEntityXxx)

CustomerEntityMapper (facade)                     ──┤
  ├─ toEntity / toDomain                            ─> SubMappers.toEntity / .toDomain
  └─ toEntityIdentification / toEntityCommercial / toEntityPaymentMethod
     toEntityContact / toEntityAddress / toEntityOthersFields

ColumnResolvers (utility)                         ──┐
  ├─ resolveCif / resolveCountryCode / CIF_MAX       ─> public, called by gateway
  └─ resolveTipcli / resolveTipivacli / resolveTaxInvestment
     resolveCoddiv / resolveGroupCode / resolveVatRegime
     resolveWithholdings                              ─> 7 unused, package-private
```

The facade now does ONE thing: orchestration. `ColumnResolvers` owns the column-translation seam.

## Follow-ups (out of scope, flagged for next SOLID-DRY round)

- **Dead resolvers in `ColumnResolvers`**: 6 of the 9 resolvers have **zero** callers anywhere in the codebase: `resolveTipcli`, `resolveTipivacli`, `resolveTaxInvestment`, `resolveGroupCode`, `resolveVatRegime`, `resolveWithholdings`. They are kept under the user-requested "extract" scope. Future cleanup (separate task): each is a candidate for deletion under YAGNI. The argument for keeping them: they preserve the facade's symmetric seam surface; each one is a non-trivial translation helper (none is a one-line forwarder) and dropping them forfeits the discoverability of "where the facade used to surface these". The argument for deletion: no caller, no test, no behavioural binding — pure decoration. **Recommendation: leave to a dedicated YAGNI pass once a caller request arrives.**
- **Stale comment in `CustomerEntityMappingIT.java` line 79** refers to `CustomerEntityMapper.resolveTipivacli` as the writer of `tipivacli`. The actual writer is `IdentificationMapper.toEntity` (which calls `VatRegimeColumnTranslator.toColumn` internally). Doc hygiene, not behaviour.
- **Stale comment in `CustomerEntityOthersFields.java` line 20** says "see `CustomerEntityMapper.resolveCoddiv`". Now lives in `ColumnResolvers`. Doc hygiene.

## Relevant files

- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/CustomerEntityMapper.java` — facade rewritten (renamed 6, removed 9 + `CIF_MAX`, pruned imports).
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/ColumnResolvers.java` — new utility class.
- `customer/src/main/java/com/digalco/erp/customer/infrastructure/erp/wingest/adapter/WingestCustomerGateway.java` — calls updated, 1 new import.
- `customer/src/test/java/com/digalco/erp/customer/infrastructure/erp/wingest/mapper/CustomerEntityMapperTest.java` — 27 references updated (6 renames + 21 method/constant moves).