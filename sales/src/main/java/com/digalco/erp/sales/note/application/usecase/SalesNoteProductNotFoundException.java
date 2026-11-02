package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.shared.domain.exception.DomainException;

import java.util.List;

public final class SalesNoteProductNotFoundException extends DomainException {

    private final List<String> skus;

    public SalesNoteProductNotFoundException(List<String> skus) {
        super("Products " + String.join(", ", skus) + " do not exist in the external ERP");
        this.skus = List.copyOf(skus);
    }

    public List<String> skus() {
        return skus;
    }
}
