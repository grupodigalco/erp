package com.digalco.erp.purchase.note.application.usecase;

import com.digalco.erp.shared.domain.exception.MissingReferenceException;

public final class PurchaseNoteProviderNotFoundException extends MissingReferenceException {

    private final Integer providerCode;

    public PurchaseNoteProviderNotFoundException(Integer providerCode) {
        super("provider_not_found", "Provider " + providerCode + " does not exist in the external ERP");
        this.providerCode = providerCode;
    }

    public Integer providerCode() {
        return providerCode;
    }
}
