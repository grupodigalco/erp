package com.digalco.erp.shared.domain.valueobjects;

/**
 * Optional floor / planta ({@code "4º"}, {@code "1º"}, etc.) within a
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
 *   <li>{@code new Floor(value)} — for Entity → Domain. The canonical
 *       constructor accepts any value including {@code null} and blank,
 *       wrapping the value in a {@code Floor} instance. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the floor (verbatim)
 */
public record Floor(String value) {

    /**
     * Validated creation from external input (DTO → Domain). Returns
     * {@code null} when {@code value} is {@code null}; accepts blank
     * strings without validation.
     *
     * @param value candidate floor (verbatim, nullable)
     * @return a new {@code Floor}, or {@code null} when {@code value}
     *         is {@code null}
     */
    public static Floor create(String value) {
        return value == null ? null : new Floor(value);
    }
}