package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.billing;

import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntityBilling;

public final class PurchaseNoteBillingMapper {

    private PurchaseNoteBillingMapper() {
    }

    public static void toEntity(PurchaseNoteEntity entity) {
        // A note written by the bridge is never invoiced: only NUMFAC greater than zero means an
        // invoiced document (ADR-025).
        PurchaseNoteEntityBilling billing = entity.getBilling();
        billing.setEjefac(0);
        billing.setNumfac(0);
    }
}
