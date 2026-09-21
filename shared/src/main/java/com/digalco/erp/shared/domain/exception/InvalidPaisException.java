/**
 * Thrown when a {@link com.digalco.erp.shared.domain.valueobjects.Pais}
 * fails structural validation: {@code null} input, trimmed length not equal to
 * {@code 3}, or a non-{@code [A-Z0-9]} character after upper-casing
 * (ISO 3166-1 numeric codes are intentionally accepted).
 */
package com.digalco.erp.shared.domain.exception;

public final class InvalidPaisException extends DomainException {

    private final String value;

    public InvalidPaisException(String value, String reason) {
        super("Invalid pais [" + value + "]: " + reason);
        this.value = value;
    }

    public String value() {
        return value;
    }
}
