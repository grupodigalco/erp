package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidWithholdingRateException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Spanish IRPF retention rate assigned to a customer, expressed as a
 * percentage with currency precision (0..100 %, ≤ 2 decimals).
 * <p>
 * The value, when present, must satisfy:
 * <ul>
 *   <li>{@code 0 ≤ value ≤ 100} — a retention cannot be negative and
 *       cannot exceed 100 % (the customer cannot retain more than the
 *       full amount).</li>
 *   <li>scale ≤ 2 — an IRPF retention of {@code 15.457 %} does not exist;
 *       currency precision is enough.</li>
 * </ul>
 * Stored value is normalised to scale 2 via {@link RoundingMode#HALF_UP}
 * so that {@code WithholdingRate.of("15.5")} and
 * {@code WithholdingRate.of("15.50")} yield equal records.
 *
 * @param value the percentage (nullable, 0..100, ≤ 2 decimals)
 * @throws InvalidWithholdingRateException when {@code value} is non-null
 *         and violates any of the invariants
 */
public record WithholdingRate(BigDecimal value) {

    private static final BigDecimal MIN = BigDecimal.ZERO;
    private static final BigDecimal MAX = new BigDecimal("100.00");
    private static final int SCALE = 2;

    /**
     * Canonical factory. Accepts {@code null} (no retention assigned) or
     * any {@code BigDecimal} in {@code [0, 100]} with at most 2 decimals.
     * The stored value is normalised to scale 2 ({@code HALF_UP}).
     *
     * @param value candidate retention percentage
     * @return a new {@code WithholdingRate} wrapping the normalised value,
     *         or {@code null} when {@code value} is {@code null}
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