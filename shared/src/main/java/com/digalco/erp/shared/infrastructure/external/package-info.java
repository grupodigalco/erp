/**
 * Adapters to external systems: one sub-package per external system (e.g.
 * {@code wingest/}, {@code sqlpyme/}). Each sub-package follows the same
 * internal layout so the codebase stays consistent across ERPs:
 * {@code converter/}, {@code entity/}, {@code mapper/}, {@code repository/},
 * {@code config/}.
 * <p>
 * Per ADR-005 §2: the port lives in {@code application.ports/}; this
 * package implements it. Adapters are swappable — selecting between them
 * is the deferred {@code @ConditionalOnProperty} concern owned by the
 * production-wiring follow-up change.
 */
package com.digalco.erp.shared.infrastructure.external;
