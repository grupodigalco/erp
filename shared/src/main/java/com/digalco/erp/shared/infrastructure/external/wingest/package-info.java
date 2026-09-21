/**
 * Wingest adapter for cross-module lookup capabilities. First
 * {@code shared/infrastructure/external/<erp>/} subtree in the codebase;
 * mirrors the per-module precedent in ADR-004 §2.2 so the layout stays
 * consistent regardless of which module the subtree lives under.
 * <p>
 * Internal layout:
 * <ul>
 *   <li>{@code converter/} — JPA {@code AttributeConverter}s for
 *       Wingest-specific column quirks (e.g. {@code char(N)} trimming).</li>
 *   <li>{@code entity/} — JPA mirrors of Wingest tables (column names
 *       verbatim from DDL).</li>
 *   <li>{@code mapper/} — pure static methods between entity and domain
 *       types. Spring-free, no Lombok.</li>
 *   <li>{@code repository/} — Spring Data interfaces plus the port
 *       implementation that translates domain calls into Spring Data
 *       queries.</li>
 * </ul>
 */
package com.digalco.erp.shared.infrastructure.external.wingest;
