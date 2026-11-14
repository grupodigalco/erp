package com.digalco.erp.purchase.application.ports;

import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;

public interface ErpPurchasePaymentMethodReferenceGateway {

    // The projection of the payment method of the external ERP. An absent payment method means
    // "nothing to resolve", so the projection is null; a payment method that the catalogue does
    // not hold is a missing reference, and a catalogue that cannot be read is a technical failure.
    PaymentMethodProjection resolve(PaymentMethod paymentMethod);
}
