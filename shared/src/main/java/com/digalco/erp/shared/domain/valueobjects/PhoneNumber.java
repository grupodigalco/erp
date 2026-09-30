package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidPhoneNumberException;

import java.util.regex.Pattern;

/**
 * Composite value object representing an international phone number as
 * the triple {@code (country, prefix, number)}.
 * <p>
 * <ul>
 *   <li>{@code country} &mdash; alpha-2 ISO code identifying the phone's
 *       country. Re-uses the {@link Country} VO so the alpha-2 invariant
 *       is enforced once. May be different from the billing address
 *       country (an international subsidiary may have a Spanish billing
 *       address and an Italian phone).</li>
 *   <li>{@code prefix} &mdash; international dial code, e.g.
 *       {@code "+34"} for Spain, {@code "+39"} for Italy, {@code "+351"}
 *       for Portugal. Validated as {@code +<1-4 digits>}. The mapping
 *       from country to prefix is <strong>not</strong> enforced here &mdash;
 *       that responsibility belongs to the adapter that talks to the
 *       external ERP.</li>
 *   <li>{@code number} &mdash; the local phone digits, non-blank. The
 *       exact format (digits only, digits + spaces, digits + dashes) is
 *       the adapter's concern; the bridge carries the value verbatim.</li>
 * </ul>
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(Country, String, String)} — validated, for
 *       DTO → Domain. Rejects {@code null} on any field, malformed
 *       prefix, or blank number.</li>
 *   <li>{@code new PhoneNumber(country, prefix, number)} — unvalidated,
 *       for Entity → Domain. The canonical constructor accepts any
 *       triple including {@code null} on any field and any prefix
 *       format. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param country alpha-2 ISO country code of the phone
 * @param prefix  international dial code (verbatim, no format validation in bypass)
 * @param number  local phone digits (verbatim)
 */
public record PhoneNumber(Country country, String prefix, String number) {

    private static final Pattern PREFIX_PATTERN = Pattern.compile("^\\+\\d{1,4}$");

    public PhoneNumber {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain).
     *
     * @param country alpha-2 ISO country code of the phone (non-null)
     * @param prefix  international dial code matching {@code +<1-4 digits>}
     * @param number  local phone digits (non-null, non-blank)
     * @return a new {@code PhoneNumber}
     * @throws InvalidPhoneNumberException when any sub-field violates its invariant
     */
    public static PhoneNumber create(Country country, String prefix, String number) {
        if (country == null) {
            throw new InvalidPhoneNumberException("country", null, "must not be null");
        }
        if (prefix == null) {
            throw new InvalidPhoneNumberException("prefix", null, "must not be null");
        }
        if (!PREFIX_PATTERN.matcher(prefix).matches()) {
            throw new InvalidPhoneNumberException("prefix", prefix,
                    "must match +<1-4 digits> (e.g. '+34', '+351')");
        }
        if (number == null || number.isBlank()) {
            throw new InvalidPhoneNumberException("number", number, "must not be blank");
        }
        return new PhoneNumber(country, prefix, number);
    }
}