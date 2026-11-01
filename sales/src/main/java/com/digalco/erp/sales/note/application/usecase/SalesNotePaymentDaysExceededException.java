package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class SalesNotePaymentDaysExceededException extends DomainException {

    private final int days;

    private final int maxDays;

    public SalesNotePaymentDaysExceededException(int days, int maxDays) {
        super("Wingest sólo soporta hasta " + maxDays + " días de pago (albarán tiene " + days + ")");
        this.days = days;
        this.maxDays = maxDays;
    }

    public int days() {
        return days;
    }

    public int maxDays() {
        return maxDays;
    }
}
