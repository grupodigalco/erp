/**
 * Cross-cutting immutable value objects shared by Customer, Supplier, Sales,
 * Purchasing and any future business module that needs common identifiers,
 * names or tax identifiers.
 * <p>
 * Every type in this sub-package is a {@link java.lang.Record} (or a sealed
 * {@link java.lang.Enum}) — immutable, value-based, no infrastructure
 * dependencies.
 *
 * <h2>Two construction paths (ADR-007)</h2>
 *
 * Every value object in this package exposes <strong>exactly two</strong>
 * construction entry points:
 *
 * <ol>
 *   <li>The canonical record constructor, e.g. {@code new City(value)}.
 *       It is intentionally empty: no validation, no normalisation,
 *       no trim, no case change. It accepts any value, including
 *       {@code null} and blank strings, and stores it verbatim. Use
 *       this path from the Entity → Domain mapper only.</li>
 *   <li>The static {@code create(...)} (or {@code of(...)} for the
 *       value-object-shaped date/time wrappers and {@code PaymentDays})
 *       factory. It performs every structural invariant of the VO and
 *       throws the VO-specific {@code DomainException} subclass on
 *       failure. Use this path from the DTO → Domain mapper.</li>
 * </ol>
 *
 * <p><strong>Only mappers may instantiate a VO.</strong> Any other call
 * site is a code smell and should be flagged in code review. The
 * canonical constructor being {@code public} is not an invitation to
 * instantiate from controllers, use cases, or services.</p>
 *
 * <p>The ADR documents the rationale (business rules evolve; legacy
 * rows that pre-date a new rule must still load) and the trade-off
 * (a {@code Customer} instance built via the bypass path may carry
 * null sub-VOs — downstream code that doesn't null-check will NPE,
 * which is the documented loud signal of intentional relaxation).</p>
 *
 * <p>Pure domain layer: no Spring, no JPA, no Jakarta annotations, no
 * logging. Transient sync failures are NOT thrown here — use cases
 * handle them and surface them as
 * {@link com.digalco.erp.shared.result.Result#Error}.</p>
 */
package com.digalco.erp.shared.domain.valueobjects;