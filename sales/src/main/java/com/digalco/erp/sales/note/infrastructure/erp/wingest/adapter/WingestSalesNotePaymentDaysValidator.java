package com.digalco.erp.sales.note.infrastructure.erp.wingest.adapter;

import com.digalco.erp.sales.note.application.usecase.SalesNotePaymentDaysExceededException;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;

public final class WingestSalesNotePaymentDaysValidator {

    private static final int MAX_DIAPAG_WINGEST = 2;

    private WingestSalesNotePaymentDaysValidator() {
    }

    public static void validate(SalesNote note) {
        int size = paymentDaysCount(note);
        if (size > MAX_DIAPAG_WINGEST) {
            throw new SalesNotePaymentDaysExceededException(size, MAX_DIAPAG_WINGEST);
        }
    }

    private static int paymentDaysCount(SalesNote note) {
        if (note == null) {
            return 0;
        }
        PaymentMethod paymentMethod = note.paymentMethod();
        if (paymentMethod == null || paymentMethod.paymentDays() == null) {
            return 0;
        }
        return paymentMethod.paymentDays().values().size();
    }
}
