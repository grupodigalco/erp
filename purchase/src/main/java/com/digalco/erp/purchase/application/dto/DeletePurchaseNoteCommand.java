package com.digalco.erp.purchase.application.dto;

import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;

public record DeletePurchaseNoteCommand(Exercise exercise, NoteNumber number) {

    public PurchaseNoteId id() {
        return PurchaseNoteId.create(exercise, number);
    }
}
