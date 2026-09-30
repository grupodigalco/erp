/**
 * Immutable value objects for the customer aggregate: identifiers such as
 * {@code CustomerCode}, tax identifiers, contact data, etc.
 * <p>
 * Encapsulated as records. No infrastructure dependencies.
 *
 * <h2>Two construction paths (ADR-007)</h2>
 *
 * Every value object in this package — and the {@code Customer} aggregate
 * itself — exposes <strong>exactly two</strong> construction entry points:
 *
 * <ol>
 *   <li>The canonical constructor (e.g. {@code new CustomerAddress(...)}
 *       or {@code new Customer(...)}). It is intentionally empty: no
 *       validation, no normalisation. It accepts any combination of
 *       arguments, including {@code null} on every field, and stores
 *       them verbatim. Use this path from the Entity → Domain mapper
 *       only.</li>
 *   <li>The static {@code create(...)} factory. It performs every
 *       aggregate-level invariant (e.g. {@code require()} on mandatory
 *       composite VOs in {@code CustomerIdentification},
 *       {@code CustomerPaymentMethod}, {@code CustomerAddress}, the
 *       {@code Customer} aggregate) and throws the VO-specific
 *       {@code DomainException} subclass on failure. Use this path from
 *       the DTO → Domain mapper.</li>
 * </ol>
 *
 * <p>Composite VOs ({@code CustomerAddress}, {@code CustomerIdentification},
 * {@code CustomerCommercial}, {@code CustomerContact},
 * {@code CustomerPaymentMethod}) have a {@code create(...)} factory that
 * accepts raw strings and builds sub-VOs via their own validated
 * factories. The canonical constructor accepts already-built sub-VOs;
 * the Entity → Domain mapper is responsible for assembling them via
 * {@code new SubVO(raw)}.</p>
 *
 * <p><strong>Only mappers may instantiate a VO or the aggregate.</strong>
 * Any other call site is a code smell.</p>
 */
package com.digalco.erp.customer.domain.valueobjects;