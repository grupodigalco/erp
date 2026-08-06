/**
 * Cross-cutting immutable value objects shared by Customer, Supplier, Sales,
 * Purchasing and any future business module that needs common identifiers,
 * names or tax identifiers.
 * <p>
 * Every type in this sub-package is a {@link java.lang.Record} (or a sealed
 * {@link java.lang.Enum}) — immutable, value-based, no infrastructure
 * dependencies. Structural validation lives ONLY in compact constructors or
 * factory methods; that is the single source of truth for invariant checks.
 * <p>
 * <strong>Pure domain layer</strong>: no Spring, no JPA, no Jakarta
 * annotations, no logging. Transient sync failures are NOT thrown here — use
 * cases handle them and surface them as
 * {@link com.digalco.erp.shared.result.Result#Error}.
 */
package com.digalco.erp.shared.domain.valueobjects;
