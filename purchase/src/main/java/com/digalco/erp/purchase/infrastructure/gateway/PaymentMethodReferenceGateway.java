package com.digalco.erp.purchase.infrastructure.gateway;

import com.digalco.erp.purchase.application.ports.ErpPurchasePaymentMethodReferenceGateway;
import com.digalco.erp.purchase.domain.model.vo.PaymentMethodCode;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.result.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// The payment method reference is resolved through the public application API of the module that
// owns the payment method catalogue, so this adapter never talks to the external ERP and it is
// not bound to the vendor selector: it exists whatever the active adapter is (ADR-048).
@Component
public class PaymentMethodReferenceGateway implements ErpPurchasePaymentMethodReferenceGateway {

    private static final Logger log = LoggerFactory.getLogger(PaymentMethodReferenceGateway.class);

    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase;

    public PaymentMethodReferenceGateway(LocatePaymentMethodUseCase locatePaymentMethodUseCase) {
        this.locatePaymentMethodUseCase = locatePaymentMethodUseCase;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsPaymentMethod(PaymentMethodCode paymentMethodCode) {
        log.debug("existsPaymentMethod paymentMethodCode={}", paymentMethodCode.value());
        Result<PaymentMethodProjection, PaymentMethodError> result =
                locatePaymentMethodUseCase.locateByCode(paymentMethodCode.value());
        // Every error of the capability means the same thing for this port: the payment method is
        // not in the catalogue of the external ERP.
        return result instanceof Result.Ok<?, ?>;
    }
}
