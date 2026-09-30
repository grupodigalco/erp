package com.digalco.erp.shared.domain.valueobjects;

/**
 * Optional street-type sigla ({@code "CL"}, {@code "PZ"}, {@code "AV"},
 * etc.) within a postal address. The VO carries the value verbatim;
 * no domain invariants are enforced: {@code null}, blank and any
 * non-blank string are all accepted.
 * <p>
 * The value of having a VO here (vs a raw {@code String}) is type
 * safety in the domain layer: an aggregate cannot accidentally swap
 * {@code streetType} with {@code streetName}. If format validation ever
 * becomes a domain rule (e.g. a closed set of sigla), this is the place
 * to add it.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String)} — for DTO → Domain. Returns
 *       {@code null} when {@code value} is {@code null}; accepts blank
 *       strings without validation.</li>
 *   <li>{@code new StreetType(value)} — for Entity → Domain. The
 *       canonical constructor accepts any value including {@code null}
 *       and blank, wrapping the value in a {@code StreetType} instance
 *       (the wrapper is non-null even when the value is null). See
 *       ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the street-type sigla (verbatim)
 */
public record StreetType(String value) {

    /**
     * Validated creation from external input (DTO → Domain). Returns
     * {@code null} when {@code value} is {@code null}; accepts blank
     * strings without validation.
     *
     * @param value candidate street-type sigla (verbatim, nullable)
     * @return a new {@code StreetType}, or {@code null} when {@code value}
     *         is {@code null}
     */
    public static StreetType create(String value) {
        return value == null ? null : new StreetType(value);
    }
}