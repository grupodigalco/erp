package com.digalco.erp.purchase.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

// The read model of a purchase note the external ERP holds inside a date window. It carries the
// six header columns the batch audit needs and nothing else: the lines are not part of the
// detection of the notes Datom did not send.
public record PurchaseNoteHeader(
        String documentKey,
        String can,
        int ejealb,
        int numalb,
        LocalDate fecalb,
        int codpro,
        BigDecimal totfac) {
}
