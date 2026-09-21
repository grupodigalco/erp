package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidPostalCodeException;

/**
 * Postal code value object. Verbatim from the upstream source after a single
 * normalisation step: the compact constructor trims leading/trailing
 * whitespace and enforces a length in {@code [1, 10]} (Wingest {@code CODPOS}
 * is {@code char(10)}; the upper bound matches the column width with margin
 * for the {@code E}-letter prefix variant that dirty data in Wingest stores).
 * <p>
 * Defence in depth: when a {@code PostalCode} constructed by an HTTP caller
 * reaches the use case, the equality comparison is on the canonical (trimmed)
 * form, even if the JPA {@code TrimmedStringConverter} is bypassed.
 * <p>
 * <strong>Pure domain layer</strong>: no Spring, no JPA, no Jakarta
 * annotations. Throws
 * {@link com.digalco.erp.shared.domain.exception.InvalidPostalCodeException}
 * for invariant violations.
 *
 * @param value the postal code (non-null, trimmed, length ∈ [1, 10])
 */
public record PostalCode(String value) {

    private static final int MIN_LENGTH = 1;
    private static final int MAX_LENGTH = 10;

    public PostalCode {
        if (value == null) {
            throw new InvalidPostalCodeException(null, "must not be null");
        }
        value = value.trim();
        if (value.length() < MIN_LENGTH || value.length() > MAX_LENGTH) {
            throw new InvalidPostalCodeException(value,
                    "length must be in [" + MIN_LENGTH + ", " + MAX_LENGTH + "] after trim");
        }
    }
}
