package com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.mapper;

import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity.PaymentMethodsEntity;
import com.digalco.erp.shared.infrastructure.erp.projection.PaymentMethodProjection;
import java.util.Objects;

public final class PaymentMethodsEntityMapper {

    private PaymentMethodsEntityMapper() {
    }

    public static PaymentMethodProjection toProjection(PaymentMethodsEntity e) {
        Objects.requireNonNull(e, "PaymentMethodsEntity must not be null");

        String forpag = safeTrim(e.getForpag());
        return new PaymentMethodProjection(
                forpag,
                e.getDes(),
                e.isRecimp());
    }

    private static String safeTrim(String value) {
        return value == null ? null : value.trim();
    }
}