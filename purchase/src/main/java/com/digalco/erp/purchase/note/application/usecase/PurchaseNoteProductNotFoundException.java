package com.digalco.erp.purchase.note.application.usecase;

import com.digalco.erp.shared.domain.exception.MissingReferenceException;

import java.util.List;

public final class PurchaseNoteProductNotFoundException extends MissingReferenceException {

    private final List<String> skus;

    public PurchaseNoteProductNotFoundException(List<String> skus) {
        super("product_not_found", "Products " + String.join(", ", skus) + " do not exist in the external ERP");
        this.skus = List.copyOf(skus);
    }

    public List<String> skus() {
        return skus;
    }
}
