package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;

public record Carrier(Code code, ShippingServiceName name) {

    public Carrier {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static Carrier create(Code code, ShippingServiceName name) {
        if (code == null) {
            throw new InvalidSalesNoteException("carrier.code");
        }
        if (name == null) {
            throw new InvalidSalesNoteException("carrier.name");
        }
        return new Carrier(code, name);
    }
}
