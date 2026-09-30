package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

/**
 * Postal code within a postal address. Verbatim from upstream —
 * no {@code trim()}, no normalisation, no country-specific format check.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String)} — validated, for DTO → Domain.</li>
 *   <li>{@code new PostalCode(value)} — unvalidated, for Entity → Domain.
 *       See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the postal code (verbatim)
 */
public record PostalCode(String value) {

    public PostalCode {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain).
     *
     * @param value the postal code (verbatim, non-null, non-blank)
     * @return a new {@code PostalCode}
     * @throws InvalidNameException when {@code value} is {@code null} or blank
     */
    public static PostalCode create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException("postalCode");
        }
        return new PostalCode(value);
    }
}
