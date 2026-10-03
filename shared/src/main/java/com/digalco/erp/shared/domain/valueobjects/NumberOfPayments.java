package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNumberOfPaymentsException;

/**
 * Total number of payment installments the customer carries on a
 * payment schedule (the "número de vencimientos"). Mirrors Wingest's
 * {@code NUMPAG} column, {@code numeric(3,0)}: the validated factory
 * enforces {@code [1, 999]} so a stray {@code 0} or negative value
 * cannot reach the ERP Externo as a meaningless installment count.
 * <p>
 * Examples (interpreted, per the user's clarification):
 * <ul>
 *   <li>"Recibo 30 días" → {@code 1} (single payment at day 30)</li>
 *   <li>"Recibo 30/60 días" → {@code 2} (two payments: day 30 and day 60)</li>
 * </ul>
 * The wrapper is independent of {@link PaymentIntervalDays} (also
 * optional in the composite): a customer with no installments at all
 * (e.g. "Contado") carries {@code null} on both fields. The two VOs
 * are nullable independently because the domain does not require them
 * to travel together.
 * <p>
 * The domain does <strong>not</strong> compute any payment calendar
 * arithmetic from this VO — that responsibility lives in the external
 * ERP. The bridge simply carries the value.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(int)} — validated, for DTO → Domain. Rejects
 *       values outside {@code [1, 999]}.</li>
 *   <li>{@code new NumberOfPayments(value)} — unvalidated, for
 *       Entity → Domain. The canonical constructor accepts any
 *       {@code int} including {@code 0}, negative, and {@code > 999}.
 *       See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the total number of installments (1..999 in create; verbatim in new)
 */
public record NumberOfPayments(int value) {

    private static final int MIN = 1;
    private static final int MAX = 999;

    public NumberOfPayments {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain).
     *
     * @param value the total number of installments (1..999)
     * @return a new {@code NumberOfPayments}
     * @throws InvalidNumberOfPaymentsException when {@code value} is
     *         outside {@code [1, 999]}
     */
    public static NumberOfPayments create(int value) {
        if (value < MIN || value > MAX) {
            throw new InvalidNumberOfPaymentsException(value);
        }
        return new NumberOfPayments(value);
    }
}
