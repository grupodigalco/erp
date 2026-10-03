package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidPaymentIntervalDaysException;

/**
 * Number of days between two consecutive payment installments (the
 * customer's "plazo" between vencimientos). Mirrors Wingest's
 * {@code PRIPAG} column, {@code numeric(3,0)}: the validated factory
 * enforces {@code [1, 999]} so a stray {@code 0} or negative value
 * cannot reach the ERP Externo as a meaningless schedule gap.
 * <p>
 * Examples (interpreted):
 * <ul>
 *   <li>"Recibo 30 días" → {@code 30}</li>
 *   <li>"Recibo 30/60 días" → {@code 30} (the gap between day 30 and
 *       day 60 is 30 days; the second payment is offset by the gap)</li>
 * </ul>
 * The wrapper is independent of {@link NumberOfPayments} (also optional
 * in the composite): a customer with one installment may have no
 * interval gap at all (single payment on day X), and a customer with
 * {@code "Contado"} may carry neither.
 * <p>
 * The domain does <strong>not</strong> compute any calendar arithmetic
 * from this VO — that responsibility lives in the external ERP. The
 * bridge simply carries the value.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(int)} — validated, for DTO → Domain. Rejects
 *       values outside {@code [1, 999]}.</li>
 *   <li>{@code new PaymentIntervalDays(value)} — unvalidated, for
 *       Entity → Domain. The canonical constructor accepts any
 *       {@code int} including {@code 0}, negative, and {@code > 999}.
 *       See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the day gap between installments (1..999 in create; verbatim in new)
 */
public record PaymentIntervalDays(int value) {

    private static final int MIN_DAYS = 1;
    private static final int MAX_DAYS = 999;

    public PaymentIntervalDays {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain).
     *
     * @param value the day gap between installments (1..999)
     * @return a new {@code PaymentIntervalDays}
     * @throws InvalidPaymentIntervalDaysException when {@code value} is
     *         outside {@code [1, 999]}
     */
    public static PaymentIntervalDays create(int value) {
        if (value < MIN_DAYS || value > MAX_DAYS) {
            throw new InvalidPaymentIntervalDaysException(value);
        }
        return new PaymentIntervalDays(value);
    }
}
