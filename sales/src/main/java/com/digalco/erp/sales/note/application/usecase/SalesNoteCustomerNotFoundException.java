package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class SalesNoteCustomerNotFoundException extends DomainException {

    private final Integer customerCode;

    public SalesNoteCustomerNotFoundException(Integer customerCode) {
        super("Customer " + customerCode + " does not exist in the external ERP");
        this.customerCode = customerCode;
    }

    public Integer customerCode() {
        return customerCode;
    }
}
