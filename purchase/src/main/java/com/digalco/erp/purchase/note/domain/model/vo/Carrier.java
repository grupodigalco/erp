package com.digalco.erp.purchase.note.domain.model.vo;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;

public record Carrier(Code code, ShippingServiceName name) {

    public Carrier {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static Carrier create(Code code, ShippingServiceName name) {
        if (code == null) {
            throw new InvalidPurchaseNoteException("carrier.code");
        }
        if (name == null) {
            throw new InvalidPurchaseNoteException("carrier.name");
        }
        return new Carrier(code, name);
    }
}
