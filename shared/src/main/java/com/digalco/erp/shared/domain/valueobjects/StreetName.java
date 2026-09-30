package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

/**
 * Name of the street ({@code "Río Condomiñas"}, {@code "Mayor"}, etc.)
 * within a postal address. Verbatim from upstream — no
 * {@code trim()}, no normalisation.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String)} — validated, for DTO → Domain.</li>
 *   <li>{@code new StreetName(value)} — unvalidated, for Entity → Domain.
 *       See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the street name (verbatim)
 */
public record StreetName(String value) {

    public StreetName {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain).
     *
     * @param value the street name (verbatim, non-null, non-blank)
     * @return a new {@code StreetName}
     * @throws InvalidNameException when {@code value} is {@code null} or blank
     */
    public static StreetName create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException("streetName");
        }
        return new StreetName(value);
    }
}
