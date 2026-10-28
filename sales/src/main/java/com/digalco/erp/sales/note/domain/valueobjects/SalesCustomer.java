package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;

public record SalesCustomer(Code code, TradeName tradeName) {

    public SalesCustomer {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static SalesCustomer create(Code code, TradeName tradeName) {
        if (code == null) {
            throw new InvalidSalesNoteException("customer.code");
        }
        if (tradeName == null) {
            throw new InvalidSalesNoteException("customer.tradeName");
        }
        return new SalesCustomer(code, tradeName);
    }
}
