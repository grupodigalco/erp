package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

/**
 * City / población name ({@code "A Coruña"}, {@code "Madrid"}, etc.) within
 * a postal address. Verbatim from upstream — no {@code trim()}, no
 * normalisation.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String)} — validated, for DTO → Domain. Throws
 *       {@link InvalidNameException} on {@code null} or blank.</li>
 *   <li>{@code new City(value)} — unvalidated, for Entity → Domain.
 *       Legacy rows that pre-date the non-blank rule must still load;
 *       this seam is what makes that possible. The canonical
 *       constructor is intentionally empty.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO. See ADR-007.</p>
 *
 * @param value the city name (verbatim)
 */
public record City(String value) {

    public City {
        // Compact constructor intentionally empty.
        //
        // Validation is the responsibility of create(). Direct
        // construction via `new City(value)` is the bypass used by
        // Entity → Domain mappers reading historical rows from the
        // ERP Externo. Trimming/normalisation, if needed at read time,
        // is the mapper's job (see ADR-007 §3.2).
    }

    /**
     * Validated creation from external input (DTO → Domain).
     *
     * @param value the city name (verbatim, non-null, non-blank)
     * @return a new {@code City}
     * @throws InvalidNameException when {@code value} is {@code null} or blank
     */
    public static City create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException("city");
        }
        return new City(value);
    }
}
