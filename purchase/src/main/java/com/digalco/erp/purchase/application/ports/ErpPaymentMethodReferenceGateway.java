package com.digalco.erp.purchase.application.ports;

import com.digalco.erp.purchase.domain.model.vo.PaymentMethodCode;

public interface ErpPaymentMethodReferenceGateway {

    boolean existsPaymentMethod(PaymentMethodCode paymentMethodCode);
}
