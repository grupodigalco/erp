package com.digalco.erp.purchase.application.ports;

import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;

public interface ErpPurchaseNoteGateway {

    // True when the note already exists in the external ERP and is already invoiced: the note can no
    // longer be synchronized.
    boolean isAlreadyInvoiced(PurchaseNoteId id);

    void save(PurchaseNote purchaseNote);
}
