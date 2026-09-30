package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.customer.domain.exception.InvalidCreditRiskException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Authorised credit limit for a customer, expressed in euros with
 * currency precision (≥ 0, ≤ 2 decimals).
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #of(BigDecimal)} — validated + normalised, for DTO →
 *       Domain. Accepts {@code null} (returns {@code null}). Rejects
 *       negative and scale {@code > 2}. Stored value normalised to
 *       scale 2 (HALF_UP).</li>
 *   <li>{@code new CreditRisk(amount)} — unvalidated, for Entity →
 *       Domain. The canonical constructor accepts any {@code BigDecimal}
 *       including {@code null}, negative, and arbitrary scale. No
 *       normalisation. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param amount the credit limit in euros (verbatim in bypass; normalised to scale 2 in of())
 */
public record CreditRisk(BigDecimal amount) {

    private static final int SCALE = 2;

    /**
     * Validated + normalised creation from external input (DTO → Domain).
     *
     * @param amount candidate credit limit in euros
     * @return a new {@code CreditRisk} wrapping the normalised amount,
     *         or {@code null} when {@code amount} is {@code null}
     * @throws InvalidCreditRiskException when {@code amount} is non-null
     *         and violates the invariants
     */
    public static CreditRisk of(BigDecimal amount) {
        if (amount == null) {
            return null;
        }
        if (amount.signum() < 0) {
            throw new InvalidCreditRiskException(amount, "negative");
        }
        if (amount.scale() > SCALE) {
            throw new InvalidCreditRiskException(amount, "scale");
        }
        return new CreditRisk(amount.setScale(SCALE, RoundingMode.HALF_UP));
    }
}