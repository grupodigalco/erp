package com.digalco.erp.purchase.note.infrastructure.erp.wingest.adapter;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNotePaymentDaysTooManyException;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;

public final class WingestPurchaseNotePaymentDaysValidator {

    private static final int MAX_DIAPAG_WINGEST = 2;

    private WingestPurchaseNotePaymentDaysValidator() {
    }

    public static void validate(PurchaseNote note) {
        int size = paymentDaysCount(note);
        if (size > MAX_DIAPAG_WINGEST) {
            throw new PurchaseNotePaymentDaysTooManyException(MAX_DIAPAG_WINGEST, size);
        }
    }

    private static int paymentDaysCount(PurchaseNote note) {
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
