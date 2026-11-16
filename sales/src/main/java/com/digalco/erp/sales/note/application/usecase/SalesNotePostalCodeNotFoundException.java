package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.shared.domain.exception.MissingReferenceException;

public final class SalesNotePostalCodeNotFoundException extends MissingReferenceException {

    private final String postalCode;

    private final String countryCode;

    public SalesNotePostalCodeNotFoundException(String postalCode, String countryCode) {
        super("postal_code_not_found",
                "Postal code '" + postalCode + "' does not exist in the external ERP");
        this.postalCode = postalCode;
        this.countryCode = countryCode;
    }

    public String postalCode() {
        return postalCode;
    }

    public String countryCode() {
        return countryCode;
    }
}
