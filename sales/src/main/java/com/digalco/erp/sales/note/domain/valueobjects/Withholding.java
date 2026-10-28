package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;

public record Withholding(WithholdingRate rate, Amount base, Amount amount) {

    public Withholding {
        // Compact constructor intentionally empty. See ADR-007.
    }

    // base and amount are optional by design; their consistency is not yet a domain rule.
    public static Withholding create(WithholdingRate rate, Amount base, Amount amount) {
        if (rate == null) {
            throw new InvalidSalesNoteException("withholding.rate");
        }
        return new Withholding(rate, base, amount);
    }
}
