/**
 * Read-only projections of external-ERP reference data (postal codes, payment
 * methods, tax tables, etc.). These types live at the boundary between
 * {@code application/} and {@code infrastructure/external/&lt;erp&gt;/} so
 * ports can return them without dragging JPA entities into the use-case
 * layer.
 *
 * <p>Per AGENTS.md §2.1 (exception clause) and ADR-005 (reference-data
 * projections), ports may return a projection type instead of a domain VO
 * when the operation is a read-only lookup of external reference data. The
 * projection type makes the reference-data origin explicit at the type
 * level; a corresponding use case in {@code application/usecase/} still
 * orchestrates any business-level fallback logic on top of the projection.
 *
 * <p>What stays OUT of this package:
 * <ul>
 *   <li>Aggregate roots and business invariants &mdash; those live in
 *       {@code domain/}.</li>
 *   <li>JPA / JDBC annotations &mdash; those live in
 *       {@code infrastructure/external/&lt;erp&gt;/entity/} or
 *       {@code repository/}.</li>
 *   <li>Transport DTOs (HTTP request / response bodies) &mdash; those live
 *       in {@code application/dto/} of the consuming module.</li>
 * </ul>
 */
package com.digalco.erp.shared.infrastructure.external.projection;
