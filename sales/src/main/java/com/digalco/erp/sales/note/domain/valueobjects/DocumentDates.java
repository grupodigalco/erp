package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;

public record DocumentDates(Date issueDate, Date deliveryDate, Date orderDate) {

    public DocumentDates {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static DocumentDates create(Date issueDate, Date deliveryDate, Date orderDate) {
        if (orderDate == null) {
            throw new InvalidSalesNoteException("dates.orderDate");
        }
        return new DocumentDates(issueDate, deliveryDate, orderDate);
    }
}
