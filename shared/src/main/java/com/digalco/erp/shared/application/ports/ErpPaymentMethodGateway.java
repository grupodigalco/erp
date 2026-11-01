package com.digalco.erp.shared.application.ports;

import com.digalco.erp.shared.application.projection.PaymentMethodProjection;

import java.util.Optional;

public interface ErpPaymentMethodGateway {

    Optional<PaymentMethodProjection> findByName(String name);

    Optional<PaymentMethodProjection> findByCode(String code);
}