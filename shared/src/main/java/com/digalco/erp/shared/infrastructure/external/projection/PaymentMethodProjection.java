package com.digalco.erp.shared.infrastructure.external.projection;

/**
 * Read-only projection of one {@code forpag} row: Wingest code (char(2)),
 * payment-method name (varchar(100)), imputation flag (bit). Returned by
 * {@code ErpPaymentMethodGateway} adapters when the lookup resolves to
 * a row.
 * <p>
 * Lives in {@code infrastructure/external/projection/}, NOT
 * {@code domain/valueobjects/} &mdash; it is a database projection, not a
 * domain value object. Reference data (postal codes, payment methods, tax
 * tables, exchange rates) does not belong in {@code domain/} because its
 * origin and invariants come from the external ERP, not from the bridge's
 * own business rules. Per AGENTS.md &sect;2.1 (exception clause) and
 * ADR-005 &sect;"Reference-data projections", ports that read external
 * reference data may return projection types like this one. A
 * corresponding use case in {@code application/usecase/} (e.g.
 * {@code LocatePaymentMethodUseCase}) orchestrates any business-level
 * fallback logic on top of the projection.
 * <p>
 * Three components in the documented order (REQ-PML-4 row 1):
 * <ol>
 *   <li>{@code forpag} &mdash; Wingest code (char(2)). Trimmed on read by
 *       the defensive {@code safeTrim} in
 *       {@code PaymentMethodsEntityMapper}; Hibernate's default
 *       {@code StringType} also trims {@code char(N)} on read, giving a
 *       two-layer trim per design &sect;8.2.</li>
 *   <li>{@code des} &mdash; payment-method name (varchar(100)). NOT
 *       trimmed; verbatim copy of the stored value.</li>
 *   <li>{@code recimp} &mdash; imputation flag (boolean).</li>
 * </ol>
 * The component order and types are stable; widening the record later
 * (adding new components for downstream consumers such as provider or
 * sales modules) is a non-breaking change because record components are
 * accessed by name (REQ-PML-4 row 2).
 *
 * @param forpag Wingest payment-method code (non-null, trimmed, length 2)
 * @param des    payment-method name (non-null)
 * @param recimp imputation flag (boolean)
 */
public record PaymentMethodProjection(
        String forpag,
        String des,
        boolean recimp) {
}