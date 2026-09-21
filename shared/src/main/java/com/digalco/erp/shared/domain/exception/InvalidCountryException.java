/**
 * Thrown when a {@link com.digalco.erp.shared.domain.valueobjects.Country}
 * fails structural validation: {@code null} input, trimmed length not equal to
 * {@code 3}, or a non-{@code [A-Z0-9]} character after upper-casing
 * (ISO 3166-1 numeric codes are intentionally accepted).
 */
package com.digalco.erp.shared.domain.exception;

public final class InvalidCountryException extends DomainException {

    private final String value;

    public InvalidCountryException(String value, String reason) {
        super("Invalid pais [" + value + "]: " + reason);
        this.value = value;
    }

    public String value() {
        return value;
    }
}
