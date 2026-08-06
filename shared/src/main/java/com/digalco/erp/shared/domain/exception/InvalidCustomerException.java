/**
 * Thrown when {@link com.digalco.erp.customer.domain.entities.Customer#create}
 * receives a {@code null} argument for any of its required fields
 * ({@code code}, {@code legalName}, {@code tradeName}, {@code vatNumber},
 * {@code billingType}).
 * <p>
 * Distinct from the individual VO exceptions because the failure happens at
 * the aggregate boundary, after each VO has already been validated. The
 * {@code fieldName} payload identifies which field was rejected.
 */
package com.digalco.erp.shared.domain.exception;

public final class InvalidCustomerException extends DomainException {

    private final String fieldName;

    public InvalidCustomerException(String fieldName) {
        super("Invalid customer: '" + fieldName + "' must not be null");
        this.fieldName = fieldName;
    }

    public String fieldName() {
        return fieldName;
    }
}
