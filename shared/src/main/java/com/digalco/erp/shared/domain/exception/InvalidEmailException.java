package com.digalco.erp.shared.domain.exception;

import com.digalco.erp.shared.domain.exception.DomainException;

/**
 * Thrown when a {@link com.digalco.erp.shared.domain.valueobjects.Email}
 * value object is constructed with a value that does not satisfy its
 * invariants: the {@code value} must be non-null, non-blank and match
 * a basic {@code local@domain.tld} shape.
 * <p>
 * The {@code reason} payload identifies which invariant failed
 * ({@code "null"}, {@code "blank"} or {@code "format"}) so the caller
 * can render a targeted error message without parsing the exception
 * text. The {@code value} carries the rejected input for diagnostic
 * logging (and is {@code null} for the {@code "null"} reason).
 */
public final class InvalidEmailException extends DomainException {

    private final String value;
    private final String reason;

    public InvalidEmailException(String value, String reason) {
        super("Invalid email '" + value + "': " + reason);
        this.value = value;
        this.reason = reason;
    }

    public String value() {
        return value;
    }

    public String reason() {
        return reason;
    }
}
