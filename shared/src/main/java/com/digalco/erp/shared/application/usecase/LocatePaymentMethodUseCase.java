package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.infrastructure.external.projection.PaymentMethodProjection;
import com.digalco.erp.shared.result.Result;

public interface LocatePaymentMethodUseCase {

    Result<PaymentMethodProjection, PaymentMethodError> locate(String name);
}