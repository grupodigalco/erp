/**
 * Thrown when a {@link com.digalco.erp.customer.domain.valueobjects.Currency}
 * value object is constructed with a value that does not satisfy its
 * invariant: the code (when non-null and non-blank) must match one of
 * the declared ISO 4217 values ({@code "EUR"}, {@code "GBP"},
 * {@code "USD"}, case-insensitive).
 *
 * <p>Mirrors the shape of
 * {@link com.digalco.erp.shared.domain.exception.InvalidVatRegimeException}:
 * the constructor does not carry a field name — the offending value IS
 * the value object itself. Use {@link #value()} to recover the rejected
 * input for diagnostic logging.</p>
 *
 * <p>Extends {@link com.digalco.erp.shared.domain.exception.DomainException}
 * so the use case's existing {@code catch (DomainException)} translates
 * it into a 422 validation failure via
 * {@code ErrorSincronizacion.ValidationError(...)}.</p>
 */
package com.digalco.erp.customer.domain.exception;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidCurrencyException extends DomainException {

    private final String value;

    public InvalidCurrencyException(String value) {
        super("Invalid currency: '" + value
                + "' must be null or one of EUR, GBP, USD (case-insensitive)");
        this.value = value;
    }

    public String value() {
        return value;
    }
}