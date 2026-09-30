package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCountryException;

import java.util.regex.Pattern;

/**
 * ISO 3166-1 alpha-2 country code value object. The static factory
 * upper-cases the input and enforces {@code [A-Z]{2}} after normalisation.
 *
 * <p>The canonical constructor is a passthrough: it does NOT trim,
 * does NOT upper-case, does NOT validate. The Entity → Domain mapper
 * is responsible for any {@code char(N)} → trimmed string conversion
 * before calling {@code new Country(rawTrimmedCode)}.</p>
 *
 * <p>Numeric codes (e.g. {@code 808}) and three-letter codes (e.g. {@code ESP})
 * are NOT accepted via {@link #create(String)} — the bridge accepts the same
 * shape that Datom sends over the wire and that Wingest stores in
 * {@code poblacio.CODPAIS} (alpha-2 padded to {@code char(3)}). See
 * {@link com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase}
 * for the only consumer that takes {@code Country} as input today.</p>
 *
 * <strong>Pure domain layer</strong>: no Spring, no JPA, no Jakarta
 * annotations. Throws
 * {@link com.digalco.erp.shared.domain.exception.InvalidCountryException} for
 * invariant violations of the validated path.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String)} — validated + normalised, for DTO →
 *       Domain. Trims, upper-cases, and rejects malformed input.</li>
 *   <li>{@code new Country(code)} — unvalidated, for Entity → Domain.
 *       The canonical constructor is a passthrough: it preserves
 *       {@code code} verbatim including case, surrounding whitespace
 *       and {@code null}. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param code the country code (verbatim in bypass; trimmed + upper-cased in create)
 */
public record Country(String code) {

    private static final int LENGTH = 2;
    private static final Pattern PATTERN = Pattern.compile("[A-Z]{" + LENGTH + "}");

    public Country {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain). Trims,
     * upper-cases the input and enforces the alpha-2 invariant
     * {@code [A-Z]{2}}.
     *
     * @param code the country code (case-insensitive, surrounding whitespace allowed)
     * @return a new {@code Country} with the canonical code
     * @throws InvalidCountryException if {@code code} is {@code null} or
     *         violates the alpha-2 invariant after normalisation
     */
    public static Country create(String code) {
        if (code == null) {
            throw new InvalidCountryException(null, "must not be null");
        }
        String normalized = code.trim().toUpperCase();
        if (!PATTERN.matcher(normalized).matches()) {
            throw new InvalidCountryException(normalized,
                    "must be exactly " + LENGTH + " letters matching [A-Z]{" + LENGTH + "}");
        }
        return new Country(normalized);
    }
}