package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

/**
 * Trade / commercial name of a business entity. Verbatim
 * from the upstream source — no {@code trim()}, no normalization.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String)} — validated, for DTO → Domain.</li>
 *   <li>{@code new TradeName(value)} — unvalidated, for Entity → Domain.
 *       See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the trade name (verbatim)
 */
public record TradeName(String value) {

    public TradeName {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain).
     *
     * @param value the trade name (verbatim, non-null, non-blank)
     * @return a new {@code TradeName}
     * @throws InvalidNameException if {@code value} is {@code null} or blank
     */
    public static TradeName create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException("tradeName");
        }
        return new TradeName(value);
    }
}
