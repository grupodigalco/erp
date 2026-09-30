package com.digalco.erp.shared.domain.valueobjects;

/**
 * Optional street number within a postal address. The VO carries the
 * value verbatim — no domain invariants are enforced because the
 * external ERP accepts free-form door numbers ({@code "6"},
 * {@code "12 bis"}, {@code "s/n"}); {@code null}, blank and any
 * non-blank string are all accepted.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String)} — for DTO → Domain. Returns
 *       {@code null} when {@code value} is {@code null}; accepts blank
 *       strings without validation.</li>
 *   <li>{@code new StreetNumber(value)} — for Entity → Domain. The
 *       canonical constructor accepts any value including {@code null}
 *       and blank, wrapping the value in a {@code StreetNumber}
 *       instance. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the street number (verbatim)
 */
public record StreetNumber(String value) {

    /**
     * Validated creation from external input (DTO → Domain). Returns
     * {@code null} when {@code value} is {@code null}; accepts blank
     * strings without validation.
     *
     * @param value candidate street number (verbatim, nullable)
     * @return a new {@code StreetNumber}, or {@code null} when
     *         {@code value} is {@code null}
     */
    public static StreetNumber create(String value) {
        return value == null ? null : new StreetNumber(value);
    }
}