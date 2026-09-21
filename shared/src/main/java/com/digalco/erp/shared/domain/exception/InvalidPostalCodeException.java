/**
 * Thrown when a {@link com.digalco.erp.shared.domain.valueobjects.PostalCode}
 * fails structural validation: {@code null} input, empty string after trim, or
 * trimmed length outside the {@code [1, 10]} range (Wingest {@code CODPOS} is
 * {@code char(10)}; the upper bound matches the column width).
 */
package com.digalco.erp.shared.domain.exception;

public final class InvalidPostalCodeException extends DomainException {

    private final String value;

    public InvalidPostalCodeException(String value, String reason) {
        super("Invalid postal code [" + value + "]: " + reason);
        this.value = value;
    }

    public String value() {
        return value;
    }
}
