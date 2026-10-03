package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidPhoneNumberException;

/**
 * Composite value object representing an international phone number as
 * the pair {@code (PhonePrefix, subscriberNumber)}. The {@code country}
 * field that previous versions carried is intentionally absent: the
 * phone's country is implicit in the E.164 prefix
 * ({@code +34} → Spain, {@code +39} → Italy, {@code +351} → Portugal),
 * and the bridge does NOT maintain a country-prefix mapping.
 *
 * <p>
 * <ul>
 *   <li>{@code prefix} &mdash; international dial code, wrapped in
 *       {@link PhonePrefix} for type safety. {@code NULLABLE}: a domestic
 *       phone number has no international prefix; the bridge preserves
 *       what Datom sent. If non-null, the prefix is validated against
 *       {@code ^\+\d{1,4}$} via {@link PhonePrefix#create(String)}.</li>
 *   <li>{@code subscriberNumber} &mdash; the local phone digits,
 *       non-blank. The exact format (digits only, digits + spaces,
 *       digits + dashes) is the adapter's concern; the bridge carries
 *       the value verbatim.</li>
 * </ul>
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String, String)} — validated, for DTO → Domain.
 *       Builds the {@link PhonePrefix} internally (allowing {@code null}
 *       or blank) and rejects a blank {@code subscriberNumber}.</li>
 *   <li>{@link #create(PhonePrefix, String)} — validated, for callers
 *       that have an already-built {@code PhonePrefix}. {@code null}
 *       prefix is preserved.</li>
 *   <li>{@code new PhoneNumber(prefix, subscriberNumber)} — unvalidated,
 *       for Entity → Domain. The canonical constructor accepts any
 *       pair including {@code null} on any field and any prefix
 *       format. See ADR-007.</li>
 * </ul>
 *
 * <h2>Derived view methods</h2>
 *
 * <ul>
 *   <li>{@link #value()} — full international phone, no separator
 *       ({@code "+34981123456"}); falls back to the subscriber number
 *       when no prefix is present, and to {@code ""} when the
 *       subscriber number is null.</li>
 *   <li>{@link #localNumber()} — semantic alias of
 *       {@link #subscriberNumber()} that signals intent at the call
 *       site when the prefix must be dropped on purpose (e.g. for
 *       transportistas that concatenate address + phone in a single
 *       fixed-width field).</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param prefix          international dial code (nullable; verbatim in bypass)
 * @param subscriberNumber local phone digits (verbatim)
 */
public record PhoneNumber(PhonePrefix prefix, String subscriberNumber) {

    public PhoneNumber {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain). Builds the
     * {@link PhonePrefix} internally: a {@code null} or blank
     * {@code prefixString} becomes {@code null}; a non-blank value is
     * validated against {@code ^\+\d{1,4}$}.
     *
     * @param prefixString     international dial code, or {@code null}/blank for domestic
     * @param subscriberNumberString local phone digits (non-null, non-blank)
     * @return a new {@code PhoneNumber}
     * @throws InvalidPhoneNumberException when {@code subscriberNumberString} is
     *         {@code null} or blank
     * @throws com.digalco.erp.shared.domain.exception.InvalidPhonePrefixException
     *         when {@code prefixString} is non-null/non-blank and malformed
     */
    public static PhoneNumber create(String prefixString, String subscriberNumberString) {
        PhonePrefix resolved = null;
        if (prefixString != null && !prefixString.isBlank()) {
            resolved = PhonePrefix.create(prefixString);
        }
        return create(resolved, subscriberNumberString);
    }

    /**
     * Validated creation with a pre-built {@link PhonePrefix}. A
     * {@code null} prefix is preserved (domestic-number mode).
     *
     * @param prefix            international dial code, or {@code null} for domestic
     * @param subscriberNumberString local phone digits (non-null, non-blank)
     * @return a new {@code PhoneNumber}
     * @throws InvalidPhoneNumberException when {@code subscriberNumberString} is
     *         {@code null} or blank
     */
    public static PhoneNumber create(PhonePrefix prefix, String subscriberNumberString) {
        if (subscriberNumberString == null || subscriberNumberString.isBlank()) {
            throw new InvalidPhoneNumberException("subscriberNumber", subscriberNumberString,
                    "must not be blank");
        }
        return new PhoneNumber(prefix, subscriberNumberString);
    }

    /**
     * Compose the full international phone number without separator:
     * {@code "+34" + "981123456" → "+34981123456"}. When {@link #prefix()}
     * is {@code null} (domestic-mode phone) the method returns the
     * {@link #subscriberNumber()} verbatim. When {@link #subscriberNumber()}
     * is {@code null} (only reachable via the bypass canonical constructor)
     * the method returns the empty string so callers always receive a
     * non-null, presentable value.
     *
     * <p>Use this when the full E.164 number is needed for log lines,
     * outbound transportista payloads (e.g. carrier tracking APIs) or
     * any consumer that concatenates the phone with other identifiers.</p>
     *
     * @return the international-formatted phone, or the local number when
     *         no prefix is present, or {@code ""} when the subscriber
     *         number is null
     */
    public String value() {
        if (subscriberNumber == null) {
            return "";
        }
        if (prefix == null) {
            return subscriberNumber;
        }
        return prefix.value() + subscriberNumber;
    }

    /**
     * Local phone number without the international dial prefix.
     * Semantic alias of {@link #subscriberNumber()} that signals intent
     * at the call site: the caller is explicitly asking for "the phone
     * without the country code" (e.g. for transportistas that reject
     * the prefix because they concatenate address + phone in a single
     * fixed-width field).
     *
     * <p>This is a verbatim accessor — it does not transform the
     * subscriber number. Returns {@code null} when the subscriber
     * number is null (only reachable via the bypass canonical
     * constructor).</p>
     *
     * @return the subscriber number verbatim, or {@code null}
     */
    public String localNumber() {
        return subscriberNumber;
    }
}