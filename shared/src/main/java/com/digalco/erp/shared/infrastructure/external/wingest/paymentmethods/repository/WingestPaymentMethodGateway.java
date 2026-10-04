package com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.repository;

import com.digalco.erp.shared.application.ports.ErpPaymentMethodGateway;
import com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.entity.PaymentMethodsEntity;
import com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.mapper.PaymentMethodsEntityMapper;
import com.digalco.erp.shared.infrastructure.external.projection.PaymentMethodProjection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public final class WingestPaymentMethodGateway implements ErpPaymentMethodGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestPaymentMethodGateway.class);

    private final PaymentMethodsJpaRepository repository;

    public WingestPaymentMethodGateway(PaymentMethodsJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<PaymentMethodProjection> findByName(String name) {
        log.debug("Wingest JDBC lookup (des={})", name);
        Optional<PaymentMethodsEntity> hit = repository.findFirstByDesIgnoreCase(name);
        return hit.map(PaymentMethodsEntityMapper::toProjection);
    }
}