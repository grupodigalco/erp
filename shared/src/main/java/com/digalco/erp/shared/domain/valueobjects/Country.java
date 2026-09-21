package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCountryException;

import java.util.regex.Pattern;

/**
 * ISO 3166-1 alpha-3 country code value object, plus the ISO 3166-1 numeric
 * codes (e.g. {@code 808}) &mdash; the compact constructor upper-cases the input
 * and enforces {@code [A-Z0-9]{3}} after the normalisation.
 * <p>
 * Distinct from {@link CountryCode} (the fiscal-validation enum limited to
 * {@code ES} / {@code PT}); {@code Country} is the cross-ERP metadata type that
 * the postal-code lookup and address fields need to carry arbitrary ISO
 * values. They never alias.
 * <p>
 * <strong>Pure domain layer</strong>: no Spring, no JPA, no Jakarta
 * annotations. Throws
 * {@link com.digalco.erp.shared.domain.exception.InvalidCountryException} for
 * invariant violations.
 *
 * @param code the country code (non-null, trimmed, upper-case, length = 3, matches {@code [A-Z0-9]{3}})
 */
public record Country(String code) {

    private static final int LENGTH = 3;
    private static final Pattern PATTERN = Pattern.compile("[A-Z0-9]{" + LENGTH + "}");

    public Country {
        if (code == null) {
            throw new InvalidCountryException(null, "must not be null");
        }
        code = code.trim().toUpperCase();
        if (!PATTERN.matcher(code).matches()) {
            throw new InvalidCountryException(code,
                    "must be exactly " + LENGTH + " chars matching [A-Z0-9]{" + LENGTH + "}");
        }
    }
}
