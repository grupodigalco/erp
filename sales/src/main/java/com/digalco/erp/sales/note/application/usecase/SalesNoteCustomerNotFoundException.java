package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.shared.domain.exception.MissingReferenceException;

public final class SalesNoteCustomerNotFoundException extends MissingReferenceException {

    private final Integer customerCode;

    public SalesNoteCustomerNotFoundException(Integer customerCode) {
        super("customer_not_found", "Customer " + customerCode + " does not exist in the external ERP");
        this.customerCode = customerCode;
    }

    public Integer customerCode() {
        return customerCode;
    }
}
