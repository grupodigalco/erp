package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCountryException;

import java.util.regex.Pattern;

/**
 * ISO 3166-1 alpha-2 country code value object. The compact constructor
 * upper-cases the input and enforces {@code [A-Z]{2}} after normalisation.
 * <p>
 * Numeric codes (e.g. {@code 808}) and three-letter codes (e.g. {@code ESP})
 * are NOT accepted &mdash; the bridge accepts the same shape that Datom sends
 * over the wire and that Wingest stores in {@code poblacio.CODPAIS}
 * (alpha-2 padded to {@code char(3)}). See
 * {@link com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase}
 * for the only consumer that takes {@code Country} as input today.
 * <p>
 * <strong>Pure domain layer</strong>: no Spring, no JPA, no Jakarta
 * annotations. Throws
 * {@link com.digalco.erp.shared.domain.exception.InvalidCountryException} for
 * invariant violations.
 *
 * @param code the country code (non-null, trimmed, upper-case, length = 2, matches {@code [A-Z]{2}})
 */
public record Country(String code) {

    private static final int LENGTH = 2;
    private static final Pattern PATTERN = Pattern.compile("[A-Z]{" + LENGTH + "}");

    public Country {
        if (code == null) {
            throw new InvalidCountryException(null, "must not be null");
        }
        code = code.trim().toUpperCase();
        if (!PATTERN.matcher(code).matches()) {
            throw new InvalidCountryException(code,
                    "must be exactly " + LENGTH + " letters matching [A-Z]{" + LENGTH + "}");
        }
    }

    /**
     * Factory mirroring the canonical record constructor. Reserved as a seam
     * to add normalization or registration logic later without breaking
     * existing call sites.
     *
     * @param code the country code (non-null, trimmed, upper-case, length = 2)
     * @return a new {@code Country}
     * @throws InvalidCountryException if {@code code} violates the alpha-2 invariant
     */
    public static Country create(String code) {
        return new Country(code);
    }
}
