package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidWithholdingRateException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Spanish IRPF retention rate assigned to a customer, expressed as a
 * percentage with currency precision (0..100 %, ≤ 2 decimals).
 * <p>
 * When validated via {@link #of(BigDecimal)} the value must satisfy:
 * <ul>
 *   <li>{@code 0 ≤ value ≤ 100} — a retention cannot be negative and
 *       cannot exceed 100 % (the customer cannot retain more than the
 *       full amount).</li>
 *   <li>scale ≤ 2 — an IRPF retention of {@code 15.457 %} does not exist;
 *       currency precision is enough.</li>
 * </ul>
 * The validated factory stores the value normalised to scale 2 via
 * {@link RoundingMode#HALF_UP} so that {@code of("15.5")} and
 * {@code of("15.50")} yield equal records.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #of(BigDecimal)} — validated + normalised, for DTO →
 *       Domain. Accepts {@code null} (returns {@code null}). Rejects
 *       negative, {@code > 100}, and scale {@code > 2}.</li>
 *   <li>{@code new WithholdingRate(value)} — unvalidated, for Entity →
 *       Domain. The canonical constructor accepts any
 *       {@code BigDecimal} including {@code null}, negative,
 *       {@code > 100}, and arbitrary scale. No normalisation. See
 *       ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the percentage (verbatim in bypass; normalised to scale 2 in of())
 */
public record WithholdingRate(BigDecimal value) {

    private static final BigDecimal MIN = BigDecimal.ZERO;
    private static final BigDecimal MAX = new BigDecimal("100.00");
    private static final int SCALE = 2;

    /**
     * Validated + normalised creation from external input (DTO → Domain).
     *
     * @param value candidate retention percentage
     * @return a new {@code WithholdingRate} wrapping the normalised
     *         value, or {@code null} when {@code value} is {@code null}
     * @throws InvalidWithholdingRateException when {@code value} is
     *         non-null and violates the invariants
     */
    public static WithholdingRate of(BigDecimal value) {
        if (value == null) {
            return null;
        }
        if (value.signum() < 0) {
            throw new InvalidWithholdingRateException(value, "negative");
        }
        if (value.compareTo(MAX) > 0) {
            throw new InvalidWithholdingRateException(value, "above 100");
        }
        if (value.scale() > SCALE) {
            throw new InvalidWithholdingRateException(value, "more than 2 decimals");
        }
        return new WithholdingRate(value.setScale(SCALE, RoundingMode.HALF_UP));
    }
}