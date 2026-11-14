package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;

public record LineBatchAllocation(BatchNumber batchNumber, Quantity quantity) {

    public LineBatchAllocation {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static LineBatchAllocation create(BatchNumber batchNumber, Quantity quantity) {
        if (batchNumber == null) {
            throw new InvalidSalesNoteException("batchNumber");
        }
        if (quantity == null) {
            throw new InvalidSalesNoteException("quantity");
        }
        // Quantity.create already rejects zero, but the allocation defends its own invariant so a
        // quantity built through the bypass path cannot slip a zero allocation in.
        if (quantity.value().signum() == 0) {
            throw new InvalidSalesNoteValueException("quantity", quantity.value().toPlainString(),
                    "must not be zero");
        }
        return new LineBatchAllocation(batchNumber, quantity);
    }
}
