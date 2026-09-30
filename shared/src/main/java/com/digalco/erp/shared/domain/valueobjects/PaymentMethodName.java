package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

/**
 * Free-form name of a payment method ({@code "Recibo 30 días"},
 * {@code "Contado"}, etc.) that the bridge matches verbatim against the
 * external ERP's {@code formas_pago} table. The bridge performs NO lookup
 * or normalisation here — that responsibility belongs to the adapter —
 * but the field, when supplied, must be non-blank so an accidental
 * empty string cannot reach the ERP Externo as a meaningless lookup.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String)} — validated, for DTO → Domain. Returns
 *       {@code null} when {@code value} is {@code null}; rejects blank
 *       values.</li>
 *   <li>{@code new PaymentMethodName(value)} — unvalidated, for
 *       Entity → Domain. The canonical constructor accepts any value
 *       including {@code null} and blank. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the payment-method name (verbatim)
 */
public record PaymentMethodName(String value) {

    /**
     * Validated creation from external input (DTO → Domain). Returns
     * {@code null} when {@code value} is {@code null}; rejects blank
     * values with {@link InvalidNameException} because a blank
     * payment-method name is meaningless to the ERP Externo and almost
     * certainly a caller-side bug.
     *
     * @param value candidate payment-method name (verbatim)
     * @return a new {@code PaymentMethodName}, or {@code null} when
     *         {@code value} is {@code null}
     * @throws InvalidNameException when {@code value} is non-null and blank
     */
    public static PaymentMethodName create(String value) {
        if (value == null) {
            return null;
        }
        if (value.isBlank()) {
            throw new InvalidNameException("paymentMethod");
        }
        return new PaymentMethodName(value);
    }
}
