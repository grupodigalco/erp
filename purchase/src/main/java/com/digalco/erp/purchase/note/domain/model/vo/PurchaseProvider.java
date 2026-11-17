package com.digalco.erp.purchase.note.domain.model.vo;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;

public record PurchaseProvider(Code code, TradeName tradeName) {

    public PurchaseProvider {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static PurchaseProvider create(Code code, TradeName tradeName) {
        if (code == null) {
            throw new InvalidPurchaseNoteException("provider.code");
        }
        if (tradeName == null) {
            throw new InvalidPurchaseNoteException("provider.tradeName");
        }
        return new PurchaseProvider(code, tradeName);
    }
}
