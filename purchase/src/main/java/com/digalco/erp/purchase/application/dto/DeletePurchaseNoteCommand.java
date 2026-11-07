package com.digalco.erp.purchase.application.dto;

import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteNumber;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;

public record DeletePurchaseNoteCommand(Exercise exercise, PurchaseNoteNumber number) {

    public PurchaseNoteId id() {
        return PurchaseNoteId.create(exercise, number);
    }
}
