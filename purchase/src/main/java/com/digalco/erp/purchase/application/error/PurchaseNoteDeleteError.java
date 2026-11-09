package com.digalco.erp.purchase.application.error;

import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;

public sealed interface PurchaseNoteDeleteError
        permits PurchaseNoteDeleteError.NotFound, PurchaseNoteDeleteError.AlreadyInvoiced {

    record NotFound(PurchaseNoteId id) implements PurchaseNoteDeleteError {
    }

    record AlreadyInvoiced(PurchaseNoteId id) implements PurchaseNoteDeleteError {
    }
}
