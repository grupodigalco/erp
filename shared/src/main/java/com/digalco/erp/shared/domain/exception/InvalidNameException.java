/**
 * Thrown when a name-style value object
 * ({@link com.digalco.erp.shared.domain.valueobjects.LegalName} or
 * {@link com.digalco.erp.shared.domain.valueobjects.TradeName}) is constructed
 * with a {@code null} or blank value.
 * <p>
 * The {@code fieldName} payload identifies which attribute failed (e.g.
 * {@code "legalName"} or {@code "tradeName"}) so the caller can render a
 * targeted error message without parsing the exception text.
 */
package com.digalco.erp.shared.domain.exception;

public final class InvalidNameException extends DomainException {

    private final String fieldName;

    public InvalidNameException(String fieldName) {
        super("Invalid " + fieldName + ": must be non-blank");
        this.fieldName = fieldName;
    }

    public String fieldName() {
        return fieldName;
    }
}
