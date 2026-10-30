package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.billing;

import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityBilling;

public final class SalesNoteBillingMapper {

    private SalesNoteBillingMapper() {
    }

    public static void toEntity(SalesNoteEntity entity) {
        // A note written by the bridge is never invoiced: only NUMFAC greater than zero means an
        // invoiced document (ADR-025), and IDVENTA is never a billing signal.
        SalesNoteEntityBilling billing = entity.getBilling();
        billing.setEjefac(0);
        billing.setNumfac(0);
    }
}
