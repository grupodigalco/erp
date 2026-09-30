package com.digalco.erp.shared.domain.valueobjects;

/**
 * Optional apartment / letra ({@code "A"}, {@code "E"}, etc.) within a
 * postal address. The VO carries the value verbatim — no domain
 * invariants are enforced; {@code null}, blank and any non-blank string
 * are all accepted.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String)} — for DTO → Domain. Returns
 *       {@code null} when {@code value} is {@code null}; accepts blank
 *       strings without validation.</li>
 *   <li>{@code new Apartment(value)} — for Entity → Domain. The
 *       canonical constructor accepts any value including {@code null}
 *       and blank, wrapping the value in an {@code Apartment} instance.
 *       See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the apartment (verbatim)
 */
public record Apartment(String value) {

    /**
     * Validated creation from external input (DTO → Domain). Returns
     * {@code null} when {@code value} is {@code null}; accepts blank
     * strings without validation.
     *
     * @param value candidate apartment (verbatim, nullable)
     * @return a new {@code Apartment}, or {@code null} when {@code value}
     *         is {@code null}
     */
    public static Apartment create(String value) {
        return value == null ? null : new Apartment(value);
    }
}