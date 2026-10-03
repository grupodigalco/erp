package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidPhonePrefixException;

import java.util.regex.Pattern;

/**
 * ITU-T E.164 international dial code value object (leaf).
 *
 * <p>Validates the format {@code ^\+\d{1,4}$} — a leading {@code +}
 * followed by 1 to 4 decimal digits. The bridge does NOT validate the
 * geography implied by the prefix: non-geographic codes ({@code +800} for
 * international toll-free, {@code +808} for personal numbers, etc.) are
 * accepted. See ADR-011.</p>
 *
 * <p>{@code PhonePrefix} is the standalone encoding of "country of a phone"
 * — it is independent of any {@link Country} / {@link CountryCode} VO. A
 * phone with a Spanish prefix carries the country identity implicitly via
 * {@code +34}; the bridge never maintains a country-prefix mapping.</p>
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String)} — validated + normalised, for DTO →
 *       Domain.</li>
 *   <li>{@code new PhonePrefix(value)} — unvalidated, for Entity → Domain.
 *       The canonical constructor is a passthrough: it preserves
 *       {@code value} verbatim. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the dial code (verbatim in bypass; format-validated in create)
 */
public record PhonePrefix(String value) {

    private static final Pattern PATTERN = Pattern.compile("^\\+\\d{1,4}$");

    public PhonePrefix {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain).
     *
     * @param value the dial code matching {@code +<1-4 digits>} (non-null)
     * @return a new {@code PhonePrefix}
     * @throws InvalidPhonePrefixException when {@code value} is null,
     *         blank, or does not match the E.164 format
     */
    public static PhonePrefix create(String value) {
        if (value == null) {
            throw new InvalidPhonePrefixException(null, "must not be null");
        }
        String trimmed = value.trim();
        if (!PATTERN.matcher(trimmed).matches()) {
            throw new InvalidPhonePrefixException(value,
                    "must match +<1-4 digits> (e.g. '+34', '+351')");
        }
        return new PhonePrefix(trimmed);
    }
}