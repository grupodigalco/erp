package com.digalco.erp.purchase.application.ports;

import com.digalco.erp.purchase.domain.model.vo.PaymentMethodCode;

public interface ErpPurchasePaymentMethodReferenceGateway {

    boolean existsPaymentMethod(PaymentMethodCode paymentMethodCode);
}
