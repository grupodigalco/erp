/**
 * Thrown when a {@link com.digalco.erp.customer.domain.valueobjects.VatRegime}
 * value object is constructed with a value that does not satisfy its
 * invariant: the {@code code} (when non-null) must be exactly two alphanumeric
 * uppercase characters ({@code [A-Z0-9]{2}}).
 * <p>
 * The constructor does not carry a field name: the offending value IS the
 * value object itself. Use {@link #value()} to recover the rejected input
 * for diagnostic logging.
 */
package com.digalco.erp.shared.domain.exception;

public final class InvalidVatRegimeException extends DomainException {

    private final String value;

    public InvalidVatRegimeException(String value) {
        super("Invalid vatRegime: '" + value
                + "' must be null or exactly two uppercase alphanumeric characters");
        this.value = value;
    }

    public String value() {
        return value;
    }
}