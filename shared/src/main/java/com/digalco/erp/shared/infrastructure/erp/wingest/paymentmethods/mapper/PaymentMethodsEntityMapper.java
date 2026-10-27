package com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.mapper;

import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity.PaymentMethodsEntity;
import java.util.Objects;

public final class PaymentMethodsEntityMapper {

    private PaymentMethodsEntityMapper() {
    }

    public static PaymentMethodProjection toProjection(PaymentMethodsEntity e) {
        Objects.requireNonNull(e, "PaymentMethodsEntity must not be null");

        String paymentMethodCode = safeTrim(e.getForpag());
        return new PaymentMethodProjection(
                paymentMethodCode,
                e.getDes(),
                e.isRecimp());
    }

    private static String safeTrim(String value) {
        return value == null ? null : value.trim();
    }
}