/**
 * Adapters to external systems plus the vendor-agnostic projection types
 * they return. Two top-level sub-package shapes:
 *
 * <ul>
 *   <li>{@code projection/} &mdash; vendor-agnostic read-only projections
 *       of external reference data (postal codes, payment methods, tax
 *       tables, etc.). Both wingest and a future sqlpyme adapter return
 *       the same projection types, so the projections live as peers of
 *       the ERP sub-packages, NOT inside any single one of them. Per
 *       AGENTS.md &sect;2.1 (exception clause) and ADR-005
 *       ("Reference-data projections"): ports may return these projection
 *       types directly via {@code Optional<Projection>}; the
 *       {@code application/usecase/} layer orchestrates business-level
 *       fallback logic on top of them.</li>
* <li>{@code wingest/}, {@code sqlpyme/} (future) &mdash; one
 *       sub-package per external system. Each mirrors the same internal
 *       layout so the codebase stays consistent across ERPs:
 *       {@code converter/}, {@code <capability>/entity/},
 *       {@code <capability>/mapper/}, {@code <capability>/gateway/},
 *       {@code config/}.</li>
 * </ul>
 *
 * <p>Per ADR-005 &sect;2: the port lives in
 * {@code application.ports/}; this package implements it. Adapters are
 * swappable &mdash; selecting between them is the deferred
 * {@code @ConditionalOnProperty} concern owned by the production-wiring
 * follow-up change.
 */
package com.digalco.erp.shared.infrastructure.external;
