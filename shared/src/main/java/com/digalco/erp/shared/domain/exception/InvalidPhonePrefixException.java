/**
 * Thrown when a {@link com.digalco.erp.shared.domain.valueobjects.PhonePrefix}
 * fails structural validation: {@code null} input, malformed format (must
 * match {@code ^\+\d{1,4}$}), or empty string after normalisation.
 *
 * <p>The bridge does NOT validate the geography implied by an E.164 prefix —
 * non-geographic codes ({@code +800}, {@code +808}) are accepted. See
 * ADR-011.</p>
 */
package com.digalco.erp.shared.domain.exception;

public final class InvalidPhonePrefixException extends DomainException {

    private final String value;

    public InvalidPhonePrefixException(String value, String reason) {
        super("Invalid phone prefix [" + value + "]: " + reason);
        this.value = value;
    }

    public String value() {
        return value;
    }
}