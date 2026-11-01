package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.ports.ErpPaymentMethodGateway;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.result.Result;

import java.util.Optional;

public final class LocatePaymentMethodUseCaseImpl implements LocatePaymentMethodUseCase {

    private final ErpPaymentMethodGateway gateway;

    public LocatePaymentMethodUseCaseImpl(ErpPaymentMethodGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public Result<PaymentMethodProjection, PaymentMethodError> locate(String name) {
        if (name == null || name.isBlank()) {
            return new Result.Error<>(
                    new PaymentMethodError.Validation("paymentMethod name is required"));
        }

        Optional<PaymentMethodProjection> hit = gateway.findByName(name);

        return hit.<Result<PaymentMethodProjection, PaymentMethodError>>map(Result.Ok::new)
                  .orElseGet(() -> new Result.Error<>(
                          new PaymentMethodError.NotFound(name)));
    }

    @Override
    public Result<PaymentMethodProjection, PaymentMethodError> locateByCode(String code) {
        if (code == null || code.isBlank()) {
            return new Result.Error<>(
                    new PaymentMethodError.Validation("paymentMethod code is required"));
        }

        Optional<PaymentMethodProjection> hit = gateway.findByCode(code);

        return hit.<Result<PaymentMethodProjection, PaymentMethodError>>map(Result.Ok::new)
                  .orElseGet(() -> new Result.Error<>(
                          new PaymentMethodError.NotFound(code)));
    }
}