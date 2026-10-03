package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCountryException;

import java.util.regex.Pattern;

/**
 * ISO 3166-1 alpha-2 country code value object (leaf). Two-letter codes
 * only — numeric codes ({@code "808"}) and three-letter codes
 * ({@code "ESP"}) are not accepted.
 *
 * <p>This VO is the leaf used by reference-data lookups and by
 * {@link VatNumber} as a minimal country identifier. Composite country
 * information (code + human-readable name) lives in {@link Country}.</p>
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String)} — validated + normalised, for DTO →
 *       Domain. Trims, upper-cases, and rejects malformed input.</li>
 *   <li>{@code new CountryCode(code)} — unvalidated, for Entity → Domain.
 *       The canonical constructor is a passthrough: it preserves
 *       {@code code} verbatim including case, surrounding whitespace
 *       and {@code null}. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the country code (verbatim in bypass; trimmed + upper-cased in create)
 */
public record CountryCode(String value) {

    private static final int LENGTH = 2;
    private static final Pattern PATTERN = Pattern.compile("[A-Z]{" + LENGTH + "}");

    public CountryCode {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain). Trims,
     * upper-cases the input and enforces the alpha-2 invariant
     * {@code [A-Z]{2}}.
     *
     * @param code the country code (case-insensitive, surrounding whitespace allowed)
     * @return a new {@code CountryCode} with the canonical code
     * @throws InvalidCountryException if {@code code} is {@code null} or
     *         violates the alpha-2 invariant after normalisation
     */
    public static CountryCode create(String code) {
        if (code == null) {
            throw new InvalidCountryException(null, "must not be null");
        }
        String normalized = code.trim().toUpperCase();
        if (!PATTERN.matcher(normalized).matches()) {
            throw new InvalidCountryException(normalized,
                    "must be exactly " + LENGTH + " letters matching [A-Z]{" + LENGTH + "}");
        }
        return new CountryCode(normalized);
    }
}