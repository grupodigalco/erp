/**
 * Wingest adapter for cross-module lookup capabilities. First
 * {@code shared/infrastructure/external/<erp>/} subtree in the codebase;
 * mirrors the per-module precedent in ADR-004 §2.2 so the layout stays
 * consistent regardless of which module the subtree lives under.
 * <p>
 * Each capability (postal codes, payment methods, future lookup tables)
 * lives in its own sub-package that mirrors the same internal layout:
 * <ul>
 *   <li>{@code <capability>/entity/} &mdash; JPA mirrors of the Wingest
 *       tables for that capability (column names verbatim from DDL).</li>
 *   <li>{@code <capability>/mapper/} &mdash; pure static methods between
 *       entity and projection types. Spring-free, no Lombok.</li>
 *   <li>{@code <capability>/repository/} &mdash; Spring Data interfaces
 *       plus the {@code @Component} port implementation that translates
 *       domain calls into Spring Data queries.</li>
 * </ul>
 *
 * <p>Shared across capabilities (used by every entity): the
 * {@code converter/} package &mdash; JPA {@code AttributeConverter}s for
 * Wingest-specific column quirks (e.g. {@code char(N)} trimming).
 *
 * <p>Currently-shipped capabilities:
 * <ul>
 *   <li>{@code paymentmethods/} &mdash; the {@code forpag} table
 *       (payment-method lookup, REQ-PML-*).</li>
 *   <li>{@code postalcodes/} &mdash; the {@code poblacio} table
 *       (postal-code cascading lookup, REQ-PCL-*).</li>
 * </ul>
 */
package com.digalco.erp.shared.infrastructure.external.wingest;
