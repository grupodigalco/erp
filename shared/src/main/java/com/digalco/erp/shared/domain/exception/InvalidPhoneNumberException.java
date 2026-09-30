package com.digalco.erp.shared.domain.exception;

import com.digalco.erp.shared.domain.exception.DomainException;

/**
 * Thrown when a {@link com.digalco.erp.shared.domain.valueobjects.PhoneNumber}
 * value object is constructed with values that do not satisfy its
 * invariants: the {@code country} must be a valid alpha-2
 * {@link com.digalco.erp.shared.domain.valueobjects Country}, the
 * {@code prefix} must be non-null and match {@code +<1-4 digits>}, and
 * the {@code number} must be non-null and non-blank.
 * <p>
 * The {@code field} payload identifies which sub-component failed
 * ({@code "country"}, {@code "prefix"} or {@code "number"}) so the
 * caller can render a targeted error message without parsing the
 * exception text. The {@code value} carries the rejected input for
 * diagnostic logging (and is {@code null} when the field itself was
 * {@code null}).
 */
public final class InvalidPhoneNumberException extends DomainException {

    private final String field;
    private final String value;
    private final String reason;

    public InvalidPhoneNumberException(String field, String value, String reason) {
        super("Invalid phone number (" + field + "='" + value + "'): " + reason);
        this.field = field;
        this.value = value;
        this.reason = reason;
    }

    public String field() {
        return field;
    }

    public String value() {
        return value;
    }

    public String reason() {
        return reason;
    }
}
