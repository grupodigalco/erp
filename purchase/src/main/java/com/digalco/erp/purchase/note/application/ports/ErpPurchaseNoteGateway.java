package com.digalco.erp.purchase.note.application.ports;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;

public interface ErpPurchaseNoteGateway {

    // True when the note already exists in the external ERP and is already invoiced: the note can no
    // longer be synchronized.
    boolean isAlreadyInvoiced(PurchaseNoteId id);

    // The projection of the payment method travels with the note: the code of the catalogue row
    // is what the ERP column holds, and the name never reaches the persistence layer.
    // The returned note is the state that the external ERP really holds, rehydrated from the
    // rows the write path just persisted: the caller needs the persisted document, not the one
    // it sent.
    PurchaseNote save(PurchaseNote purchaseNote, PaymentMethodProjection paymentMethod);

    // True when the note already exists in the external ERP.
    boolean exists(PurchaseNoteId id);

    // Removes the note from the external ERP: its lines first, then its header.
    void delete(PurchaseNoteId id);
}
