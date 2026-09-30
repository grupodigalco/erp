package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidPaymentDayException;

/**
 * Domain-specific day-of-month within {@code [1, 31]} used by
 * {@link PaymentDays} and any future value object that names a single
 * calendar day inside a month.
 * <p>
 * The wrapper protects the domain from raw {@code Integer}s — a stray
 * {@code 0}, {@code -1}, or {@code 32} cannot travel through the
 * domain as a "day" if it doesn't even clear the validity check at
 * construction time.
 * <p>
 * The domain does <strong>not</strong> compute anything from this VO
 * (no "next payment day" logic — that lives in the external ERP). The
 * bridge simply carries the value.
 * <p>
 * If a future use case needs calendar arithmetic (e.g. roll a
 * {@code 31} forward when the month has only 30 days), that logic
 * belongs in a separate VO such as {@code BusinessDay} or a use case
 * helper — not on this primitive.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #of(int)} — validated, for DTO → Domain. Rejects values
 *       outside {@code [1, 31]}.</li>
 *   <li>{@code new PaymentDay(value)} — unvalidated, for Entity → Domain.
 *       The canonical constructor accepts any {@code int} including
 *       {@code 0}, negative, and {@code > 31}. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the day of the month (1..31 in create; verbatim in new)
 */
public record PaymentDay(int value) {

    private static final int MIN_DAY = 1;
    private static final int MAX_DAY = 31;

    public PaymentDay {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain).
     *
     * @param value the day of the month (1..31)
     * @return a new {@code PaymentDay}
     * @throws InvalidPaymentDayException when {@code value} is outside {@code [1, 31]}
     */
    public static PaymentDay of(int value) {
        if (value < MIN_DAY || value > MAX_DAY) {
            throw new InvalidPaymentDayException(value);
        }
        return new PaymentDay(value);
    }
}