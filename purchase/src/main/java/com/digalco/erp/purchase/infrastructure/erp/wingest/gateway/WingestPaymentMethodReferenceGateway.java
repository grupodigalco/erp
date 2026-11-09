package com.digalco.erp.purchase.infrastructure.erp.wingest.gateway;

import com.digalco.erp.purchase.application.ports.ErpPaymentMethodReferenceGateway;
import com.digalco.erp.purchase.domain.model.vo.PaymentMethodCode;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.result.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public class WingestPaymentMethodReferenceGateway implements ErpPaymentMethodReferenceGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestPaymentMethodReferenceGateway.class);

    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase;

    public WingestPaymentMethodReferenceGateway(LocatePaymentMethodUseCase locatePaymentMethodUseCase) {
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
