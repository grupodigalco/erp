package com.digalco.erp.purchase.infrastructure.erp.wingest.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// The projection of the six header columns the batch audit reads. The Integer and LocalDateTime
// types match the types of the JPQL constructor expression exactly.
public record PurchaseNoteHeaderRow(
        String can,
        Integer ejealb,
        Integer numalb,
        LocalDateTime fecalb,
        Integer codpro,
        BigDecimal totfac) {
}
