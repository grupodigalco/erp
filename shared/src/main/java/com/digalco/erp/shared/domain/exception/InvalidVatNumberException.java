/**
 * Thrown when {@link com.digalco.erp.shared.domain.valueobjects.VatNumber#of(Country, String)}
 * receives a {@code null} country or {@code null} value. The exception
 * carries no payload; the diagnostic message identifies the offending input
 * shape (per ADR-006 §3.2: the exception exists only to flag caller-side
 * bugs, not data-validation failures).
 */
package com.digalco.erp.shared.domain.exception;

public final class InvalidVatNumberException extends DomainException {

    public InvalidVatNumberException() {
        super("vatNumber es obligatorio: country y value no pueden ser null");
    }
}